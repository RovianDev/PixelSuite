package io.github.pixelsuite;

import android.content.Context;
import android.os.SystemClock;

import java.lang.ref.WeakReference;
import java.lang.reflect.Method;

final class AutoStill {
    private AutoStill() {}
    private static final String HEALTH = AutoFast.HEALTH, TAG = "AutoStill", RESTS = "Card rests", KEPT = "androidx.compose.runtime.ParcelableSnapshotMutableState", COLORS = "PagerIndicatorColors(indicatorTint="; private static final int TURNS = 16, SOON = 120;

    private static final class Spot {
        WeakReference<Object> of; Object now, stood; final Object[] lately = new Object[4]; long at; int turns, next; boolean known;
        boolean had(Object v) { for (Object x : lately) if (v.equals(x)) return true; return false; }
        void put(Object v) { if (!had(now)) lately[next++ & 3] = now; now = v; }
    }
    private static final Spot[] sSpots = new Spot[64]; private static volatile boolean sSaid; private static long sSince; private static int sLate;

    static void start(Context c, ClassLoader cl) {
        if (PixelKit.value(AutoAny.KEY) == 0) return;
        try {
            Method set = null; for (Class<?> k = Class.forName(KEPT, false, cl); k != null && k != Object.class && set == null; k = k.getSuperclass()) for (Method m : k.getDeclaredMethods()) if (m.getReturnType() == void.class && m.getParameterTypes().length == 1 && m.getParameterTypes()[0] == Object.class && !m.isBridge()) set = m;
            java.util.ArrayList<Method> pages = new java.util.ArrayList<Method>(); final Class<?> colors = DexLook.made(c, cl, COLORS, pages); if (set == null || colors == null || pages.isEmpty()) throw new NoSuchMethodException("its colors aren't there"); set.setAccessible(true);
            Xp.hookMethod(set, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { Object v = p.args[0]; if (v != null && v.getClass() == colors && turns(p.thisObject, v)) p.setResult(null); } });
            for (Method m : pages) Xp.deoptimize(m);
            Health.placed();
        } catch (Throwable t) { Health.trace(TAG, "the card's colors: " + t.getMessage()); }
        busy();
    }

    private static long sWork, sWhen; private static int sMinutes;
    private static void busy() { new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() { @Override public void run() {
        long work = android.os.Debug.threadCpuTimeNanos() / 1000000, now = SystemClock.uptimeMillis(); boolean first = sWhen == 0; int part = first ? 0 : (int) (100 * (work - sWork) / Math.max(1, now - sWhen)); sWork = work; sWhen = now;
        if (part > 40) { if (++sMinutes >= 3) Health.problem(HEALTH, BUSY, "Android Auto keeps your phone busy: " + part + " % of a processor core, only to draw your car's screen"); } else if (!first) { if (sMinutes > 0 || !sCalm) Health.solved(HEALTH, BUSY); sCalm = true; sMinutes = 0; }
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(this, 60000);
    } }, 60000); }
    private static final String BUSY = "Works little"; private static boolean sCalm;

    private static boolean turns(Object place, Object v) {
        synchronized (sSpots) {
            int i = System.identityHashCode(place) & 63; Spot s = sSpots[i]; long now = SystemClock.uptimeMillis();
            if (s == null || s.of.get() != place) { if (s != null && s.turns > 2 && now - s.at < 1000 && s.of.get() != null) return false; s = sSpots[i] = new Spot(); s.of = new WeakReference<Object>(place); s.now = v; s.at = now; return false; }
            if (v.equals(s.now)) return false; boolean soon = now - s.at < SOON; s.at = now; if (!soon) { s.stood = s.now; s.turns = 0; java.util.Arrays.fill(s.lately, null); } else if (s.had(v)) s.turns++; else s.turns = 0;
            if (s.turns >= (s.known ? 2 : TURNS)) { late(now); s.known = true; Object stays = v.equals(s.stood) ? v : s.now; if (stays == s.now) return true; }
            s.put(v); return false;
        }
    }

    private static void late(long now) {
        if (now - sSince > 10000) { sSince = now; sLate = 0; } if (++sLate == 300) Health.problem(HEALTH, RESTS, "The card next to the map keeps your phone busy although nothing on it changes"); else if (!sSaid && sLate == 1) { sSaid = true; Health.solved(HEALTH, RESTS); }
    }
}
