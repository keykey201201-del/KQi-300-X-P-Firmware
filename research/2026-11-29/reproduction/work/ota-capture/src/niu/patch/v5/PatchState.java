package niu.patch.v5;
import android.content.Context;
import java.io.File;

public final class PatchState {
    private static volatile CaptureArchive archive;
    public static synchronized void init(Context context) {
        if (archive == null) archive = new CaptureArchive(new File(context.getApplicationContext().getFilesDir(), "ota-original-captures"));
    }
    public static CaptureArchive archive() { return archive; }
    private PatchState() { }
}
