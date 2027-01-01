package io.github.pixelsuite;

import android.app.Activity;
import android.app.Application;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.DisplayMetrics;
import android.view.Display;
import java.util.ArrayList;
import java.util.WeakHashMap;

final class MapsNight {
    private MapsNight() {}
    private static final String TAG = "MapsNight", LINE = "Day and night"; private static final int SETTLE = 250;
    private static final class Page { int turn, made; boolean shown; } private static final WeakHashMap<Activity, Page> sPages = new WeakHashMap<Activity, Page>();
    private static final Handler MAIN = new Handler(Looper.getMainLooper()); private static final Runnable TURN = new Guarded() { @Override void go() { turn(); } }; private static volatile int sNight, sTurns; private static long sLast;

    static void start(Application app) {
        try {

            Xp.hookMethod(Resources.class.getDeclaredMethod("updateConfiguration", Configuration.class, DisplayMetrics.class), new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { Configuration k = (Configuration) p.args[0]; if (k == null || (k.uiMode & Configuration.UI_MODE_TYPE_MASK) != Configuration.UI_MODE_TYPE_CAR) return; int night = k.uiMode & Configuration.UI_MODE_NIGHT_MASK; if (night == 0 || night == sNight) return; sNight = night; sTurns++; MAIN.removeCallbacks(TURN); MAIN.postDelayed(TURN, SETTLE); } });
            app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
                @Override public void onActivityCreated(Activity a, Bundle b) { Page x = new Page(); x.turn = sTurns; x.made = a.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK; sPages.put(a, x);  }
                @Override public void onActivityStarted(Activity a) { Page x = sPages.get(a); if (x == null) return; x.shown = true; if (x.turn != sTurns) MAIN.post(TURN); }
                @Override public void onActivityStopped(Activity a) { Page x = sPages.get(a); if (x != null) x.shown = false; }
                @Override public void onActivityDestroyed(Activity a) { sPages.remove(a); }
                @Override public void onActivityResumed(Activity a) { } @Override public void onActivityPaused(Activity a) { } @Override public void onActivitySaveInstanceState(Activity a, Bundle b) { }
            });
            Health.placed();
        } catch (Throwable t) { bad(t); }
    }
    private static void turn() {
        long now = SystemClock.uptimeMillis(); if (now - sLast < 1500) { MAIN.removeCallbacks(TURN); MAIN.postDelayed(TURN, 1500 - now + sLast); return; }
        try { for (Activity a : new ArrayList<Activity>(sPages.keySet())) {
            Page x = sPages.get(a); if (x == null || x.turn == sTurns || a.isFinishing() || a.isDestroyed()) continue; Display d = a.getWindowManager().getDefaultDisplay(); if (d == null || d.getDisplayId() == Display.DEFAULT_DISPLAY) continue;
            if (x.turn == 0 && sTurns == 1 && x.made == sNight) { x.turn = sTurns; continue; } if (!x.shown) continue; if (guiding(a)) { MAIN.removeCallbacks(TURN); MAIN.postDelayed(TURN, 3000); return; }
            x.turn = sTurns; sLast = now; a.recreate(); Health.solved(AutoMaps.HEALTH, LINE);
        } } catch (Throwable t) { bad(t); }
    }

    private static boolean guiding(Activity a) { return (a.getWindow().getAttributes().flags & android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) != 0; }
    private static void bad(Throwable t) { Health.problem(AutoMaps.HEALTH, LINE, "Maps in your car keeps its day or night colors until you open it again: " + t); }
}
