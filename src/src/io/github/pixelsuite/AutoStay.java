package io.github.pixelsuite;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import java.lang.reflect.Method;

final class AutoStay {
    private AutoStay() {}
    static final String KEY = "pixelsuite_x_auto_stay", HEALTH = "kit_auto_stay"; private static final String TAG = "AutoStay", HIDES = "setSystemBarsVisible(%s)", OVER = "setSystemBarsOverlayVisible(%b)";
    private static final Handler MAIN = new Handler(Looper.getMainLooper()); private static Method sBars; private static Object sWho; private static boolean sGone;

    static void start(Context c, ClassLoader cl) {
        try {
            int n = 0; for (final String text : new String[]{HIDES, OVER}) for (Method m : DexLook.methods(c, cl, text)) {
                if (m.getReturnType() != void.class || m.getParameterTypes().length != 1 || m.getParameterTypes()[0] != boolean.class) continue; if (text.equals(HIDES)) { n++; sBars = m; m.setAccessible(true); }
                Xp.hookMethod(m, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
                    boolean show = Boolean.TRUE.equals(p.args[0]); if (text.equals(HIDES)) { sWho = p.thisObject; sGone = !show; AutoRail.over(sGone && PixelKit.value(KEY) != 0); } if (show || PixelKit.value(KEY) == 0) return;
                    p.setResult(null); if (text.equals(HIDES)) { MAIN.removeCallbacks(SEEN); MAIN.postDelayed(SEEN, 1600); }
                } });
            }
            if (n == 0) throw new IllegalStateException("not found"); Health.placed();
        } catch (Throwable t) { Health.problem(HEALTH, "Stays", "In full screen the back button and the dots go away in your car: this Android Auto changed: " + t.getMessage()); }
    }
    private static final Runnable SEEN = () -> { if (PixelKit.value(KEY) == 0) return; Boolean there = AutoRail.there(); if (there == null) return; if (there) Health.solved(HEALTH, "Stays"); else Health.problem(HEALTH, "Stays", "In full screen the back button and the dots went away in your car"); };

    static void live() { MAIN.post(() -> { if (sBars == null || sWho == null || !sGone) return; try { boolean stay = PixelKit.value(KEY) != 0; sBars.invoke(sWho, stay); sGone = true; AutoRail.over(stay); } catch (Throwable t) { Health.trace(TAG, "live: " + t); } }); }
}
