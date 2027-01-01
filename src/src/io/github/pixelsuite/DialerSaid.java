package io.github.pixelsuite;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Process;

public final class DialerSaid extends ContentProvider {
    private static final String DIALER = "io.github.roviandev.phone";
    @Override public boolean onCreate() { return true; }
    private static boolean trusted(Context c) {
        try { int uid = Binder.getCallingUid(); PackageManager pm = c.getPackageManager(); if (pm.checkSignatures(uid, Process.myUid()) != PackageManager.SIGNATURE_MATCH) return false; String[] names = pm.getPackagesForUid(uid); if (names != null) for (String n : names) if (DIALER.equals(n)) return true; } catch (Throwable t) { Health.caught(t); } return false;
    }
    @Override public Bundle call(String method, String arg, Bundle in) {
        Bundle out = new Bundle(); Context c = getContext(); if (c == null || in == null || !"said".equals(method) || !trusted(c)) return out; long id = Binder.clearCallingIdentity();
        try {
            String part = in.getString("part"), text = in.getString("text", ""), bad = in.getString("bad"), feature = !"library".equals(in.getString("about")) ? "WaRecord" : "Two lines".equals(part) ? "DialerLines" : "Gallery".equals(part) ? "DialerGallery" : "Playing".equals(part) ? "DialerPlay" : "Sound".equals(part) ? "DialerSound" : "Screen".equals(part) ? "DialerScreen" : "Names".equals(part) ? "DialerNames" : "DialerLibrary", key = "WaRecord".equals(feature) ? "Recording" : "Watch".equals(part) || "Two lines".equals(part) || "Gallery".equals(part) || "Playing".equals(part) || "Sound".equals(part) || "Screen".equals(part) || "Names".equals(part) ? part : "Folder";
            if (bad == null || bad.isEmpty()) { Health.solved(feature, key); Health.trace(feature, text); } else Health.problem(feature, key, bad + " (" + text + ")"); out.putBoolean("ok", true);
        } catch (Throwable t) { Health.caught(t); } finally { Binder.restoreCallingIdentity(id); }
        return out;
    }
    @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String order) { return null; }
    @Override public String getType(Uri uri) { return null; }
    @Override public Uri insert(Uri uri, ContentValues values) { return null; }
    @Override public int delete(Uri uri, String selection, String[] args) { return 0; }
    @Override public int update(Uri uri, ContentValues values, String selection, String[] args) { return 0; }
}
