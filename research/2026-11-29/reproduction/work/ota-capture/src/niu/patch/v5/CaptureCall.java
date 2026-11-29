package niu.patch.v5;
import java.io.*;
import okhttp3.*;
import okio.Timeout;

/** Performs the original request once, archives its body, and preserves NIU decoding. */
public final class CaptureCall implements Call {
    private final Call delegate;
    private final String context;
    static final int MAX_BODY = 4 * 1024 * 1024;
    CaptureCall(Call delegate) { this(delegate, null); }
    CaptureCall(Call delegate, String context) { this.delegate = delegate; this.context = context; }
    private Response capture(Response response) throws IOException {
        PatchHooks.clear();
        ResponseBody body = response.body();
        if (body == null) return response;
        byte[] bytes;
        try (InputStream in = body.byteStream(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192]; int n;
            while ((n = in.read(buffer)) != -1) {
                if (out.size() + n > MAX_BODY) throw new IOException("OTA-Antwort groesser als 4 MiB; Angebot gesperrt");
                out.write(buffer, 0, n);
            }
            bytes = out.toByteArray();
        } finally { body.close(); }
        CaptureArchive store = PatchState.archive();
        if (store != null) try {
            String endpoint = response.request().url().newBuilder().query(null).fragment(null).build().toString();
            CaptureArchive.Entry entry = store.begin(endpoint, response.code(), String.valueOf(body.contentType()), bytes);
            PatchHooks.pending(entry); store.context(entry, context);
        } catch (Exception error) { store.failed("HTTP-Aufnahme", error); }
        return response.newBuilder().body(ResponseBody.create(body.contentType(), bytes)).build();
    }
    @Override public Request request() { return delegate.request(); }
    @Override public Response execute() throws IOException { return capture(delegate.execute()); }
    @Override public void enqueue(final Callback callback) {
        delegate.enqueue(new Callback() {
            @Override public void onFailure(Call call, IOException error) {
                if (PatchState.archive() != null) PatchState.archive().failed("Serverabfrage", error);
                PatchHooks.clear(); callback.onFailure(CaptureCall.this, error);
            }
            @Override public void onResponse(Call call, Response response) throws IOException {
                final Response copy;
                try { copy = capture(response); }
                catch (IOException error) { response.close(); callback.onFailure(CaptureCall.this, error); return; }
                try { callback.onResponse(CaptureCall.this, copy); }
                finally { PatchHooks.clear(); }
            }
        });
    }
    @Override public void cancel() { delegate.cancel(); }
    @Override public boolean isExecuted() { return delegate.isExecuted(); }
    @Override public boolean isCanceled() { return delegate.isCanceled(); }
    @Override public Timeout timeout() { return delegate.timeout(); }
    @Override public Call clone() { return new CaptureCall(delegate.clone(), context); }
}
