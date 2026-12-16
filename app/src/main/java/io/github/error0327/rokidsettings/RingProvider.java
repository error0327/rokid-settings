package io.github.error0327.rokidsettings;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Parcel;

/** Owner ADB shell handshake. No settings can be changed through this provider. */
public final class RingProvider extends ContentProvider {
    static final String AUTHORITY = "io.github.error0327.rokidsettings.ring";
    private static final int SHELL_UID = 2000;

    private final Binder channel = new Binder() {
        @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) {
            if (code != FIRST_CALL_TRANSACTION || Binder.getCallingUid() != SHELL_UID || reply == null)
                return false;
            RingPointer pointer = SettingsNavigationService.activePointer();
            int state = data.readInt();
            reply.writeInt(pointer == null ? -1 : pointer.report(state, data.readBoolean()));
            reply.writeBoolean(pointer != null && pointer.keepActive());
            return true;
        }
    };

    @Override public Bundle call(String method, String arg, Bundle extras) {
        if (Binder.getCallingUid() != SHELL_UID)
            throw new SecurityException("ADB shell only");
        if ("recover".equals(method)) {
            if (new MouseSettings(getContext()).keepActive()) {
                long identity = Binder.clearCallingIdentity();
                try {
                    TouchpadAccess.ensureEnabled(getContext());
                } finally {
                    Binder.restoreCallingIdentity(identity);
                }
            }
        } else if (!"connect".equals(method)) {
            throw new IllegalArgumentException("Unknown method");
        }
        Bundle result = new Bundle();
        result.putBinder("pointer", channel);
        result.putInt("pid", android.os.Process.myPid());
        return result;
    }

    @Override public boolean onCreate() { return true; }
    @Override public Cursor query(Uri uri, String[] fields, String where, String[] args, String order) { return null; }
    @Override public String getType(Uri uri) { return null; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String where, String[] args) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String where, String[] args) { return 0; }
}
