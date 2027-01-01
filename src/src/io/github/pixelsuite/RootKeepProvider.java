package io.github.pixelsuite;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;

public final class RootKeepProvider extends ContentProvider {
    static final String AUTHORITY = "io.github.roviandev.pixelsuite.rootkeep"; private static long sTestAt;
    @Override public boolean onCreate() { return true; }

    private boolean allowed() { int uid = Binder.getCallingUid(); if (uid == android.os.Process.myUid()) return true; String[] who = getContext().getPackageManager().getPackagesForUid(uid); if (who != null) for (String p : who) if ("com.android.systemui".equals(p)) return true; return false; }
    @Override public Bundle call(String what, String arg, Bundle extras) {
        if (!allowed()) throw new SecurityException("not for this app"); final Context c = getContext(); long id = Binder.clearCallingIdentity();
        try {
            if ("test".equals(what)) { long now = android.os.SystemClock.uptimeMillis(); if (now - sTestAt > 3000) { sTestAt = now; RootKeep.test(); } }
            String problem = null; if ("set".equals(what)) { if ("1".equals(arg)) { problem = RootKeep.turnOn(c); if (problem == null) RootKeep.prepare(); } else RootKeep.turnOff(c); }
            Bundle b = RootKeep.bundle(RootKeep.fresh(c)); if (problem != null) b.putString("problem", I18n.t(problem)); return b;
        } catch (Throwable t) { Health.caught(t); return null; } finally { Binder.restoreCallingIdentity(id); }
    }
    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
