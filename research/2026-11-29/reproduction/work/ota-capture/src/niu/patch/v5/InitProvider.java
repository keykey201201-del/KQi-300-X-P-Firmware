package niu.patch.v5;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
public final class InitProvider extends ContentProvider {
    @Override public boolean onCreate() { PatchState.init(getContext()); return true; }
    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { throw new UnsupportedOperationException(); }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
}
