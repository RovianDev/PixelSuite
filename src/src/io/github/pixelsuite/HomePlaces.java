package io.github.pixelsuite;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.database.ContentObserver;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Base64;
import android.view.View;
import android.view.ViewGroup;

import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.List;

final class HomePlaces {
    private HomePlaces() {}
    static final String KEY = "pixelsuite_home_back"; private static final String ID = "HomePlaces", DB = "/data/data/com.google.android.apps.nexuslauncher/databases";
    private static final int HOME = -100, DOCK = -101;

    static String now(Context c, String... apps) {
        File f = new File(c.getCacheDir(), "home-places.db"); StringBuilder out = new StringBuilder();
        try {
            List<String> raw = Root.global("f=$(ls -t " + DB + "/launcher*.db 2>/dev/null | head -1); [ -n \"$f\" ] && base64 -w 0 \"$f\"; echo");
            if (raw == null || raw.isEmpty() || raw.get(0).isEmpty()) { return ""; }
            FileOutputStream o = new FileOutputStream(f); try { o.write(Base64.decode(raw.get(0), Base64.DEFAULT)); } finally { o.close(); }
            SQLiteDatabase db = SQLiteDatabase.openDatabase(f.getPath(), null, SQLiteDatabase.OPEN_READONLY | SQLiteDatabase.NO_LOCALIZED_COLLATORS);
            try {
                Cursor q = db.rawQuery("SELECT intent, container, screen, cellX, cellY FROM favorites WHERE itemType=0", null);
                try { while (q.moveToNext()) { String intent = q.getString(0); if (intent != null) for (String app : apps) if (intent.contains("component=" + app + "/")) out.append(out.length() == 0 ? "" : ";").append(app).append(',').append(q.getInt(1)).append(',').append(q.getInt(2)).append(',').append(q.getInt(3)).append(',').append(q.getInt(4)); } } finally { q.close(); }
            } finally { db.close(); }
            Health.solved(ID, "Read");
        } catch (Throwable t) { Health.problem(ID, "Read", "The places of your Pixel Suite apps on the home screen couldn't be read: " + t); }
        finally { SQLiteDatabase.deleteDatabase(f); }
        return out.toString();
    }
    static void back(String places) { if (places != null && places.matches("[A-Za-z0-9._,;-]+")) Root.run("settings put secure " + KEY + " '" + System.currentTimeMillis() + "|" + places + "'"); }

    private static final Handler MAIN = new Handler(Looper.getMainLooper()); private static boolean sWatched; private static int sTries;
    private static final Runnable LOOK = new Runnable() { @Override public void run() { try { look(); } catch (Throwable t) { Health.problem(ID, "Back", "Your Pixel Suite apps' icons didn't come back to the home screen: " + t); } } };
    static void watch(Context a) {
        if (!sWatched) { sWatched = true; a.getApplicationContext().getContentResolver().registerContentObserver(Settings.Secure.getUriFor(KEY), false, new ContentObserver(MAIN) { @Override public void onChange(boolean self, Uri uri) { sTries = 0; MAIN.removeCallbacks(LOOK); MAIN.postDelayed(LOOK, 1500); } }); }
        sTries = 0; MAIN.removeCallbacks(LOOK); MAIN.postDelayed(LOOK, 6000);
    }

    private static void look() throws Exception {
        final Activity a = LauncherFeatures.activity.get(); if (a == null) return;
        final String all = Settings.Secure.getString(a.getContentResolver(), KEY); int bar = all == null ? -1 : all.indexOf('|'); if (bar < 0) return;
        final android.content.SharedPreferences kept = a.getSharedPreferences("pixelsuite_home", 0); if (all.equals(kept.getString("done", null))) return;
        List<Object> apps = LauncherFeatures.apps(); final List<String[]> todo = new ArrayList<String[]>(); final List<Object> found = new ArrayList<Object>();
        for (String one : all.substring(bar + 1).split(";")) {
            String[] p = one.split(","); if (p.length != 5) continue; Object app = null;
            for (Object x : apps) { ComponentName n = (ComponentName) LauncherFeatures.call(x, "getTargetComponent"); if (n != null && n.getPackageName().equals(p[0])) { app = x; break; } }
            if (app == null) { if (sTries++ < 60) MAIN.postDelayed(LOOK, 2000); return; }
            todo.add(p); found.add(app);
        }
        kept.edit().putString("done", all).apply();
        Object writer = LauncherFeatures.call(a, "getModelWriter"); final List<String[]> put = new ArrayList<String[]>();
        for (int i = 0; i < todo.size(); i++) {
            String[] p = todo.get(i); int in = Integer.parseInt(p[1]), screen = Integer.parseInt(p[2]), x = Integer.parseInt(p[3]), y = Integer.parseInt(p[4]);
            if (in != HOME && in != DOCK && !folder(a, in)) { continue; }
            if ((in == HOME || in == DOCK) && at(a, in, screen, x, y) != null) { continue; }
            Object item = LauncherFeatures.workspaceItem(found.get(i), a); if (in == DOCK) try { LauncherFeatures.set(item, "rank", screen); } catch (Throwable ignored) { }
            LauncherFeatures.call(writer, "addItemToDatabase", item, in, screen, x, y); put.add(p);
        }
        if (put.isEmpty()) return;
        MAIN.postDelayed(() -> { try { LauncherFeatures.call(LauncherFeatures.get(a, "mModel"), "forceReload", "pixelsuite apps are back"); } catch (Throwable t) { Health.problem(ID, "Back", "The home screen didn't show them: " + t); } }, 700);
        MAIN.postDelayed(() -> { try {
            Activity b = LauncherFeatures.activity.get(); if (b == null) return; int gone = 0;
            for (String[] p : put) { int in = Integer.parseInt(p[1]); if (in != HOME && in != DOCK) continue; Object info = at(b, in, Integer.parseInt(p[2]), Integer.parseInt(p[3]), Integer.parseInt(p[4])); ComponentName n = info == null ? null : (ComponentName) LauncherFeatures.call(info, "getTargetComponent"); if (n == null || !n.getPackageName().equals(p[0])) gone++; }
            if (gone == 0) Health.solved(ID, "Back"); else Health.problem(ID, "Back", gone + " of your Pixel Suite apps' icons didn't come back to the home screen");
        } catch (Throwable t) { Health.trace(ID, "after: " + t); } }, 9000);
    }

    private static void items(ViewGroup page, List<Object> out) { try { ViewGroup cells = (ViewGroup) LauncherFeatures.get(page, "mShortcutsAndWidgets"); for (int i = 0; i < cells.getChildCount(); i++) { Object tag = cells.getChildAt(i).getTag(); if (tag != null) out.add(tag); } } catch (Throwable ignored) { } }
    private static List<Object> all(Activity a) {
        List<Object> out = new ArrayList<Object>(); ViewGroup pages = (ViewGroup) LauncherFeatures.get(a, "mWorkspace"); for (int i = 0; i < pages.getChildCount(); i++) { View v = pages.getChildAt(i); if (v instanceof ViewGroup) items((ViewGroup) v, out); }
        View dock; try { dock = (View) LauncherFeatures.get(a, "mHotseat"); } catch (Throwable older) { dock = (View) LauncherFeatures.call(a, "getHotseat"); } if (dock instanceof ViewGroup) items((ViewGroup) dock, out); return out;
    }
    private static int number(Object info, String name) { try { return ((Number) LauncherFeatures.get(info, name)).intValue(); } catch (Throwable t) { return -1; } }
    private static boolean folder(Activity a, int id) { for (Object info : all(a)) if (number(info, "id") == id) return true; return false; }

    private static Object at(Activity a, int in, int screen, int x, int y) {
        for (Object info : all(a)) {
            if (number(info, "container") != in) continue; if (in == DOCK) { if (number(info, "screenId") == screen) return info; continue; }
            int l = number(info, "cellX"), t = number(info, "cellY"); if (number(info, "screenId") == screen && x >= l && x < l + Math.max(1, number(info, "spanX")) && y >= t && y < t + Math.max(1, number(info, "spanY"))) return info;
        }
        return null;
    }
}
