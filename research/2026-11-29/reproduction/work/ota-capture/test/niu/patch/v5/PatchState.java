package niu.patch.v5;
/** Host test adapter; never included in the APK. */
public final class PatchState {
    static CaptureArchive store;
    public static CaptureArchive archive() { return store; }
}
