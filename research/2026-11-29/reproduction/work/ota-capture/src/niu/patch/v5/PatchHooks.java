package niu.patch.v5;
import java.net.URI;
import okhttp3.*;

public final class PatchHooks {
    static final String EMPTY = "{\"status\":0,\"data\":{\"items\":[],\"updateid\":\"\"}}";
    private static final ThreadLocal<CaptureArchive.Entry> pending = new ThreadLocal<>();
    private static final ThreadLocal<String> probe = new ThreadLocal<>();
    private static final ThreadLocal<String> observed = new ThreadLocal<>();
    private static final java.util.concurrent.ConcurrentHashMap<String,String> readContexts = new java.util.concurrent.ConcurrentHashMap<>();
    static void probeContext(String context) { probe.set(context); }
    static void clearProbeContext() { probe.remove(); }
    public static boolean isCheck(String url) {
        if (url == null) return false;
        try {
            URI uri = new URI(url); String path = uri.getPath();
            return "/v5/ota/checkupdate".equals(path) || "v5/ota/checkupdate".equals(path);
        } catch (Exception ignored) { return false; }
    }
    static String readPath(String url) {
        try {String path=new URI(url).getPath();return path.startsWith("/")?path.substring(1):path;}catch(Exception error){return "";}
    }
    public static boolean isReadCapture(String url) {
        return java.util.Arrays.asList("v5/ota/checkupdate","v5/ota/has_upgrade","v5/ota/check","v5/ota/logs","v5/ota/getupdatelogs","v5/ota/limit").contains(readPath(url));
    }
    static void expectRead(String url,String context) {
        if(!isReadCapture(url))throw new IllegalArgumentException("Nur lesende OTA-Endpunkte erlaubt");
        readContexts.put(readPath(url),context);probeContext(context);
    }
    // Keep the existing hook ABI; requests and the user's authentication remain unchanged.
    public static void beforePost(String url, String plainJson) {
        // Observe the original request only. Manual test profiles must never replace real readings.
        if(!isCheck(url))return;
        if(probe.get()!=null) {
            try {
                org.json.JSONObject context=new org.json.JSONObject(probe.get());
                context.put("plaintext_request_sn_present",new org.json.JSONObject(plainJson).has("sn"));
                probe.set(context.toString());
            }catch(Exception ignored){}
            return;
        }
        try {
            org.json.JSONObject request=new org.json.JSONObject(plainJson);
            String sn=request.optString("sn","");if(sn.isEmpty())return;
            HardwareFields fields=new HardwareFields();fields.scan(plainJson,"original_ota_request",sn);
            org.json.JSONObject audit=fields.result();
            StringBuilder hash=new StringBuilder();
            for(byte b:java.security.MessageDigest.getInstance("SHA-256").digest(sn.getBytes("UTF-8")))hash.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
            audit.put("format","niu-hardware-observed-request-1");
            audit.put("source","observed_original_authenticated_ota_request");
            audit.put("inspected_at_epoch_ms",System.currentTimeMillis());
            audit.put("vehicle_sn_suffix",sn.substring(Math.max(0,sn.length()-4)));
            audit.put("vehicle_sn_sha256",hash.toString());
            audit.put("request_modified",false);
            audit.put("scope_note","Allowlisted component versions and identifiers from the original app OTA check; no request credentials, no firmware transfer.");
            CaptureArchive store=PatchState.archive();if(store!=null)store.saveHardwareAudit(audit.toString(2));
            observed.set(audit.toString());
        }catch(Exception error){CaptureArchive store=PatchState.archive();if(store!=null)store.failed("OTA-Hardwareaufnahme",error);}
    }
    public static Call newCall(OkHttpClient client, Request request) {
        Call call = client.newCall(request);
        if (!isReadCapture(request.url().toString())) return call;
        String context = probe.get(); if(context==null)context=observed.get();if(context==null)context=readContexts.get(readPath(request.url().toString()));probe.remove();observed.remove();
        return new CaptureCall(call, context);
    }
    static void pending(CaptureArchive.Entry entry) { pending.set(entry); }
    static void clear() { pending.remove(); }
    /** Called after NIU decoding but before the real app parses any update items. */
    public static String responseForParser(String response, String path) {
        if (!isReadCapture(path)) return response;
        CaptureArchive store = PatchState.archive();
        try {
            if (store != null) {
                CaptureArchive.Entry entry = pending.get();
                // Also preserve parser input if an alternate transport bypasses the OkHttp hook.
                if (entry == null) {
                    entry = store.begin(path.split("[?#]",2)[0], 0, "parser-only; HTTP body unavailable", new byte[0]);
                    store.context(entry,readContexts.get(readPath(path)));
                }
                store.finish(entry, response);
            }
        } catch (Exception error) { if (store != null) store.failed("Speichern", error); }
        finally { pending.remove();readContexts.remove(readPath(path)); }
        // Fail closed, including malformed responses and storage failures.
        return isCheck(path)||readPath(path).equals("v5/ota/has_upgrade")||readPath(path).equals("v5/ota/check")?EMPTY:response;
    }
    private PatchHooks() { }
}
