package niu.patch.v5;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.zip.*;
import org.json.*;

/** Private, local archive. Never fetches URLs and never stores request headers. */
public final class CaptureArchive {
    private final File root;
    private volatile String status = "Noch keine originale OTA-Antwort erfasst.";
    public CaptureArchive(File root) {
        this.root = root;
        if (entries().length > 0) status = "Vorhandene Aufnahmen geladen. Erfassung ist aktiv.";
    }
    public static final class Entry {
        final File directory;
        Entry(File directory) { this.directory = directory; }
    }
    private static void write(File file, byte[] bytes) throws IOException {
        try (FileOutputStream out = new FileOutputStream(file)) {
            out.write(bytes); out.getFD().sync();
        }
    }
    private static void text(File file, String value) throws IOException {
        write(file, value.getBytes(StandardCharsets.UTF_8));
    }
    public synchronized Entry begin(String endpoint, int code, String contentType, byte[] raw) throws Exception {
        if (!root.isDirectory() && !root.mkdirs()) throw new IOException("Archivverzeichnis nicht verfügbar");
        String id = new SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.ROOT).format(new Date()) + "-" + UUID.randomUUID().toString().substring(0, 8);
        File directory = new File(root, id);
        if (!directory.mkdir()) throw new IOException("Aufnahmeverzeichnis nicht verfügbar");
        Entry entry = new Entry(directory);
        // Persist the body before parsing or changing anything supplied to the NIU UI.
        write(new File(directory, "http-response-body.bin"), raw);
        JSONObject meta = new JSONObject();
        meta.put("format", "niu-ota-capture-1");
        meta.put("captured_at_utc", utc());
        meta.put("endpoint", endpoint);
        meta.put("http_status", code);
        meta.put("content_type", contentType);
        meta.put("body_bytes", raw.length);
        meta.put("body_sha256", sha256(raw));
        meta.put("firmware_download_started", false);
        meta.put("firmware_install_started", false);
        meta.put("body_note", "OkHttp response body before NIU decoding; HTTP transport decompression may already have occurred.");
        text(new File(directory, "metadata.json"), meta.toString(2));
        status = "HTTP-Antwort gespeichert (HTTP " + code + ").";
        return entry;
    }
    public synchronized void finish(Entry entry, String decoded) throws Exception {
        text(new File(entry.directory, "decoded-response.json"), decoded == null ? "" : decoded);
        LinkedHashSet<String> urls = new LinkedHashSet<>();
        JSONObject summary = new JSONObject();
        try {
            JSONTokener tokener = new JSONTokener(decoded == null ? "" : decoded);
            Object parsed = tokener.nextValue();
            if (!(parsed instanceof JSONObject) || tokener.nextClean() != 0) throw new JSONException("Keine vollständige OTA-JSON-Antwort");
            collectUrls(parsed, urls);
            summary.put("valid_json", true);
            if (parsed instanceof JSONObject) {
                JSONObject object = (JSONObject) parsed;
                summary.put("server_status", object.opt("status"));
                JSONObject data = object.optJSONObject("data");
                JSONArray items = data == null ? null : data.optJSONArray("items");
                JSONArray versions = new JSONArray();
                if (items != null) for (int i = 0; i < items.length(); i++) {
                    JSONObject item = items.optJSONObject(i); if (item == null) continue;
                    JSONObject version = new JSONObject();
                    for (String key : new String[]{"devicetype", "hasnew", "version", "soft_version", "url", "size", "date", "trans_encryption", "project_id", "md5"})
                        if (item.has(key)) version.put(key, item.opt(key));
                    versions.put(version);
                }
                summary.put("items", versions);
            }
        } catch (Exception error) {
            summary.put("valid_json", false);
            summary.put("parse_error", error.getClass().getSimpleName());
        }
        JSONArray array = new JSONArray(); StringBuilder lines = new StringBuilder();
        for (String url : urls) { array.put(url); lines.append(url).append('\n'); }
        summary.put("download_links", array);
        text(new File(entry.directory, "download-links.txt"), lines.toString());
        text(new File(entry.directory, "summary.json"), summary.toString(2));
        status = "Originale Antwort gespeichert · " + urls.size() + " Link(s). Updateangebot für die App gesperrt.";
    }
    public synchronized void context(Entry entry, String context) throws Exception {
        if (context != null) text(new File(entry.directory, "request-context.json"), new JSONObject(context).toString(2));
    }
    private static void collectUrls(Object value, Set<String> urls) throws JSONException {
        if (value instanceof JSONObject) {
            JSONObject object = (JSONObject) value;
            Iterator<String> keys = object.keys();
            while (keys.hasNext()) collectUrls(object.opt(keys.next()), urls);
        } else if (value instanceof JSONArray) {
            JSONArray array = (JSONArray) value;
            for (int i = 0; i < array.length(); i++) collectUrls(array.opt(i), urls);
        } else if (value instanceof String) {
            String string = (String) value;
            if (string.startsWith("https://") || string.startsWith("http://")) urls.add(string);
        }
    }
    public synchronized File[] entries() {
        File[] files = root.listFiles(File::isDirectory);
        if (files == null) return new File[0];
        Arrays.sort(files, (a, b) -> b.getName().compareTo(a.getName())); return files;
    }
    public String status() { return status; }
    public void failed(String operation, Exception error) {
        status = operation + " fehlgeschlagen: " + error.getClass().getSimpleName() + ". Updateangebot bleibt gesperrt.";
    }
    public synchronized String latest(String filename) throws IOException {
        File[] entries = entries(); if (entries.length == 0) return "";
        File file = new File(entries[0], filename);
        return file.isFile() ? new String(java.nio.file.Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8) : "";
    }
    public synchronized void saveHardwareAudit(String json) throws Exception {
        if(!root.isDirectory()&&!root.mkdirs())throw new IOException("Archivverzeichnis nicht verfügbar");
        text(new File(root,"hardware-cache-audit.json"),json);
    }
    public synchronized String hardwareAudit() throws IOException {
        File file=new File(root,"hardware-cache-audit.json");
        return file.isFile()?new String(java.nio.file.Files.readAllBytes(file.toPath()),StandardCharsets.UTF_8):"";
    }
    public synchronized void export(OutputStream output) throws Exception {
        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            zip.putNextEntry(new ZipEntry("README.txt"));
            zip.write(("NIU OTA Capture 5.12.2\nOriginale Serverantworten, lokal erfasst.\n"
                + "http-response-body.bin: HTTP-Antwortbody vor NIU-Dekodierung (nach moeglicher HTTP-Dekomprimierung).\n"
                + "decoded-response.json: Unveraenderter Text nach der originalen NIU-Dekodierung.\n"
                + "summary.json und download-links.txt: Abgeleitete Lesefassung und Links; keine Links wurden heruntergeladen.\n"
                + "Keine Anfrageheader, Passwoerter oder Anmeldetoken werden vom Capture-Code exportiert.\n"
                + "Die originalen Antworten und URLs koennen dennoch Fahrzeugkennungen oder signierte Links enthalten.\n"
                + "Ein leeres Updateangebot in der App ist in dieser Capture-Variante beabsichtigt.\n").getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            File audit=new File(root,"hardware-cache-audit.json");
            if(audit.isFile()) {
                zip.putNextEntry(new ZipEntry("hardware-cache-audit.json"));
                zip.write(java.nio.file.Files.readAllBytes(audit.toPath()));zip.closeEntry();
            }
            for (File entry : entries()) for (String name : new String[]{"metadata.json", "request-context.json", "http-response-body.bin", "decoded-response.json", "summary.json", "download-links.txt"}) {
                File file = new File(entry, name); if (!file.isFile()) continue;
                zip.putNextEntry(new ZipEntry(entry.getName() + "/" + name));
                try (InputStream in = new FileInputStream(file)) {
                    byte[] buffer = new byte[8192]; int n;
                    while ((n = in.read(buffer)) != -1) zip.write(buffer, 0, n);
                }
                zip.closeEntry();
            }
        }
    }
    private static String utc() {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.ROOT);
        format.setTimeZone(TimeZone.getTimeZone("UTC")); return format.format(new Date());
    }
    private static String sha256(byte[] bytes) throws Exception {
        StringBuilder result = new StringBuilder();
        for (byte b : MessageDigest.getInstance("SHA-256").digest(bytes)) result.append(String.format(Locale.ROOT, "%02x", b & 255));
        return result.toString();
    }
}
