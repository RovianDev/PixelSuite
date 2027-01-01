package io.github.pixelsuite;

import android.view.SurfaceControl;

import java.util.List;

final class AutoPip {
    private AutoPip() {}
    static final String KEY = "Small window"; private static final String TAG = "AutoPip";
    static void ui(ClassLoader cl) {
        try {
            int n = Xp.hookAllMethods(Class.forName("com.android.wm.shell.pip2.phone.PipTransition", false, cl), "startAnimation", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
                try { if (p.args.length < 3 || !(p.args[2] instanceof SurfaceControl.Transaction) || !away(p.args[1])) return; ((SurfaceControl.Transaction) p.args[2]).apply(); Health.solved(AutoAny.HEALTH, KEY); }
                catch (Throwable t) { Health.problem(AutoAny.HEALTH, KEY, "Your car's screen can stay white when you open a video that plays in a small window on your phone: " + t); }
            } }).size(); if (n == 0) throw new NoSuchMethodException("startAnimation"); Health.placed();
        } catch (Throwable t) { Health.problem(AutoAny.HEALTH, KEY, "Your car's screen can stay white when you open a video that plays in a small window on your phone: this Android changed: " + t); }
    }

    private static boolean away(Object info) { for (Object c : (List<?>) Xp.callMethod(info, "getChanges")) if ((Integer) Xp.callMethod(c, "getEndDisplayId") > 0) return true; return false; }
}
