package niu.patch.v5;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import java.util.zip.*;
import okhttp3.*;
import org.json.*;

public final class CaptureTests {
    static int assertions;
    static void check(boolean value, String message) { assertions++; if (!value) throw new AssertionError(message); }
    static final String ENDPOINT="https://app-api-fk.niu.com/v5/ota/checkupdate";
    static final String LINK="https://firmware.invalid/300p.bin?signature=test%2Bvalue";
    static final String ORIGINAL="{\n  \"status\":0, \"data\":{\"items\":[{\"devicetype\":\"FOC\",\"hasnew\":true,\"version\":\"TEST-300P\",\"url\":\""+LINK+"\",\"size\":123}]}\n}";
    static Request request(String url) { return new Request.Builder().url(url).header("token","SECRET-MUST-NOT-BE-ARCHIVED")
        .post(RequestBody.create(MediaType.parse("application/json"),"{\"sn\":\"PRIVATE-SERIAL\"}")).build(); }
    static OkHttpClient client(String body, int status, AtomicInteger count) {
        return new OkHttpClient.Builder().addInterceptor(chain -> {
            count.incrementAndGet();
            check(chain.request().url().encodedPath().equals("/v5/ota/checkupdate"),"No firmware request allowed");
            check("SECRET-MUST-NOT-BE-ARCHIVED".equals(chain.request().header("token")),"Authentication preserved");
            return new Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(status).message("test")
                .body(ResponseBody.create(MediaType.parse("application/json; charset=utf-8"),body)).build();
        }).build();
    }
    static void reset() throws Exception { PatchHooks.clear(); PatchState.store=new CaptureArchive(Files.createTempDirectory("niu-ota-contract-").toFile()); }
    static void executeAndParse(String body,int code) throws Exception {
        AtomicInteger calls=new AtomicInteger();
        Call call=PatchHooks.newCall(client(body,code,calls),request(ENDPOINT+"?transient=value"));
        check(call instanceof CaptureCall,"OTA is captured");
        try(Response response=call.execute()) {
            String decoded=response.body().string(); check(body.equals(decoded),"Original body unchanged before NIU decoder");
            String replacement=PatchHooks.responseForParser(decoded,ENDPOINT);
            check(new JSONObject(replacement).getJSONObject("data").getJSONArray("items").length()==0,"No update reaches parser");
        }
        check(calls.get()==1,"Exactly one original request; no firmware fetch");
    }
    public static void main(String[] args) throws Exception {
        reset(); executeAndParse(ORIGINAL,200);
        check(ORIGINAL.equals(PatchState.store.latest("decoded-response.json")),"Decoded text exact, including whitespace");
        File dir=PatchState.store.entries()[0];
        check(Arrays.equals(Files.readAllBytes(new File(dir,"http-response-body.bin").toPath()),ORIGINAL.getBytes(StandardCharsets.UTF_8)),"HTTP body byte exact");
        check(PatchState.store.latest("download-links.txt").equals(LINK+"\n"),"Signed URL preserved exactly");
        String meta=PatchState.store.latest("metadata.json");
        check(!meta.contains("SECRET")&&!meta.contains("PRIVATE-SERIAL")&&!meta.contains("transient=value"),"No request secrets or query archived");
        check(new JSONObject(meta).getInt("http_status")==200,"HTTP metadata preserved");
        check(!new JSONObject(meta).getBoolean("firmware_install_started"),"No install recorded");
        ByteArrayOutputStream exported=new ByteArrayOutputStream(); PatchState.store.export(exported);
        Set<String> names=new HashSet<>(); boolean exact=false;
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(exported.toByteArray()))) {
            ZipEntry entry;
            while((entry=zip.getNextEntry())!=null) {
                names.add(entry.getName()); byte[] content=zip.readAllBytes();
                if(entry.getName().endsWith("/decoded-response.json")) exact=Arrays.equals(content,ORIGINAL.getBytes(StandardCharsets.UTF_8));
                check(!new String(content,StandardCharsets.UTF_8).contains("SECRET-MUST-NOT-BE-ARCHIVED"),"ZIP excludes request token");
            }
        }
        check(names.size()==6&&exact,"ZIP exports all five record files plus readme");
        executeAndParse("{\"status\":0,\"data\":{\"items\":[]}}",200);
        check(PatchState.store.entries().length==2,"No-update response stored separately");
        executeAndParse("<html>error</html>",503);
        check(!new JSONObject(PatchState.store.latest("summary.json")).getBoolean("valid_json"),"Malformed response saved and blocked");
        String normal="{\"status\":0,\"data\":{\"profile\":true}}";
        check(normal==PatchHooks.responseForParser(normal,"https://app-api-fk.niu.com/v5/user/profile"),"Unrelated response untouched");
        check(!PatchHooks.isCheck(ENDPOINT+"-fake"),"Exact path matching");
        check(PatchHooks.isCheck("v5/ota/checkupdate"),"Relative parser path supported");
        reset();
        PatchState.store=new CaptureArchive(new File(Files.createTempFile("niu-not-directory-",".tmp").toFile(),"archive"));
        check(PatchHooks.EMPTY.equals(PatchHooks.responseForParser(ORIGINAL,ENDPOINT)),"Storage failure stays closed");
        reset(); AtomicInteger calls=new AtomicInteger(); CountDownLatch latch=new CountDownLatch(1); AtomicReference<Throwable> failure=new AtomicReference<>();
        PatchHooks.newCall(client(ORIGINAL,200,calls),request(ENDPOINT)).enqueue(new Callback() {
            public void onFailure(Call call,IOException error) { failure.set(error); latch.countDown(); }
            public void onResponse(Call call,Response response) throws IOException {
                try(Response close=response) {
                    check(PatchHooks.EMPTY.equals(PatchHooks.responseForParser(response.body().string(),ENDPOINT)),"Async path blocks offers");
                } catch(Throwable error) { failure.set(error); } finally { latch.countDown(); }
            }
        });
        check(latch.await(10,TimeUnit.SECONDS)&&failure.get()==null,"Async callback succeeds");
        check(PatchState.store.entries().length==1&&calls.get()==1,"Async response correlated to one raw record");
        reset(); calls=new AtomicInteger();
        PatchHooks.probeContext("{\"source\":\"manual_server_check_with_user_screenshot_versions\",\"bluetooth_used\":false}");
        Call manual=PatchHooks.newCall(client(ORIGINAL,200,calls),request(ENDPOINT));
        PatchHooks.clearProbeContext();
        try(Response response=manual.clone().execute()) { PatchHooks.responseForParser(response.body().string(),ENDPOINT); }
        JSONObject context=new JSONObject(PatchState.store.latest("request-context.json"));
        check(!context.getBoolean("bluetooth_used"),"Manual probe provenance survives cloned call");
        check(context.getString("source").equals("manual_server_check_with_user_screenshot_versions"),"Manual screenshot data distinct from live vehicle query");
        exported=new ByteArrayOutputStream();PatchState.store.export(exported);
        boolean hasContext=false;
        try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(exported.toByteArray()))) {
            ZipEntry entry;while((entry=zip.getNextEntry())!=null)if(entry.getName().endsWith("/request-context.json"))hasContext=true;
        }
        check(hasContext,"ZIP includes manual probe provenance");
        reset(); calls=new AtomicInteger();
        String oversized=String.join("",Collections.nCopies(CaptureCall.MAX_BODY+1,"x"));
        try { PatchHooks.newCall(client(oversized,200,calls),request(ENDPOINT)).execute(); throw new AssertionError("Oversized response accepted"); }
        catch(IOException expected) { check(true,"Oversized body rejected"); }
        check(PatchState.store.entries().length==0,"No partial oversized capture reported complete");
        System.out.println("PASS: "+assertions+" contract assertions; original response and links preserved; no-update/errors/storage failure/async/ZIP/size bounds verified.");
        System.exit(0);
    }
}
