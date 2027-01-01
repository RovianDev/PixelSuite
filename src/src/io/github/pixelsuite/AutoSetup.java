package io.github.pixelsuite;

import android.content.Context;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import java.lang.ref.WeakReference;
import java.util.List;

final class AutoSetup {
    private AutoSetup() {}
    static final String[][] ROWS = {
            {"Android Auto", "LSPosed asks you once. Tap Approve."},
            {"Contacts and calls for the Google app", "So you can say \"Call\" and a name to Gemini."},
            {"Hotspot", "Only with Hotspot in your car."},
            {"YouTube", "Only with No junk on YouTube. Supports both YouTube & Morphe YouTube."},
            {"Google Maps", "So it keeps its map next to another app."}};

    static final int[] STATE = new int[ROWS.length]; static volatile boolean sApp = true, sWaits;
    private static final Handler MAIN = new Handler(Looper.getMainLooper()); private static WeakReference<Runnable> sShow; private static Runnable sKeep; private static ContentObserver sOn; private static Context sContext;

    static void watch(Context c, Runnable show) {
        sContext = c.getApplicationContext(); sKeep = show; sShow = new WeakReference<Runnable>(show); look();
        if (sOn == null) { sOn = new ContentObserver(MAIN) { @Override public void onChange(boolean self, android.net.Uri uri) { String key = uri == null ? null : uri.getLastPathSegment(); if (key != null && (AutoAny.owns(key) || AutoLook.KEY.equals(key))) look(); } }; sContext.getContentResolver().registerContentObserver(Settings.Secure.CONTENT_URI, true, sOn); }
    }
    static void leave(Runnable show) { if (sKeep == show) sKeep = null; }
    static void look() { MAIN.removeCallbacks(LOOK); MAIN.postDelayed(LOOK, 150); }
    private static final Runnable LOOK = () -> { final Context c = sContext; if (c != null) new Thread(() -> read(c), "AutoSetup").start(); };
    private static boolean on(Context c, String key) { String v = Settings.Secure.getString(c.getContentResolver(), key); return v != null && !v.isEmpty() && !"0".equals(v) && !"null".equals(v); }

    private static synchronized void read(Context c) {
        try {
            boolean any = AutoCall.wanted(c), there = false, enabled = false; try { enabled = c.getPackageManager().getApplicationInfo(AutoAny.CAR, 0).enabled; there = true; } catch (Throwable absent) { }
            if (there && !enabled && any) { Root.run("pm enable " + AutoAny.CAR); enabled = c.getPackageManager().getApplicationInfo(AutoAny.CAR, 0).enabled; if (enabled) Health.solved("CarStudio", "Setup"); else Health.problem("CarStudio", "Setup", "Android Auto is turned off and can't be turned on"); }
            List<String> have = PixelScope.have(); boolean car = have == null || have.contains(AutoAny.CAR), tube = have == null || have.contains(TubeShorts.APP), shorts = on(c, TubeShorts.KEY), maps = AutoMaps.wanted(c), let = have == null || have.contains(AutoMaps.APP);
            sApp = there; sWaits = there && (any && !car || maps && !let || shorts && !tube && !TubeShorts.patched());
            STATE[0] = !any ? 3 : there && enabled && car ? 1 : 2; STATE[1] = !any ? 3 : AutoCall.allowed(c) ? 1 : 2; STATE[2] = on(c, AutoHotspot.KEY) ? 1 : 3; STATE[3] = !shorts ? 3 : tube || TubeShorts.patched() ? 1 : 2; STATE[4] = !maps ? 3 : let ? 1 : 2;
        } catch (Throwable t) { Health.problem("CarStudio", "Setup", "The page can't tell what's turned on: " + t); }
        MAIN.post(() -> { Runnable r = sShow == null ? null : sShow.get(); if (r != null && r == sKeep) r.run(); });
    }
}
