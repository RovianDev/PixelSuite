package io.github.pixelsuite;

import android.content.Context;
import android.graphics.PorterDuff;
import android.hardware.display.DisplayManager;
import android.view.Display;
import java.lang.reflect.Method;

final class AutoStart {
    private AutoStart() {}
    private static final String TAG = "AutoStart", LINE = "No empty page", PLAYER = "com.android.wm.shell.transition.Transitions$TransitionPlayerImpl", TASKS = "com.android.wm.shell.ShellTaskOrganizer";

    static void install(ClassLoader cl) {
        int n = 0;
        for (String name : new String[]{PLAYER, TASKS}) try { n += Xp.hookAllMethods(Class.forName(name, false, cl), "addStartingWindow", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { if (p.args.length > 0 && p.args[0] != null && car(p.args[0])) p.setResult(null); } }).size(); } catch (Throwable other) { Health.trace(TAG, name + ": " + other); }
        if (n == 0) bad(new NoSuchMethodException("addStartingWindow"));
    }

    private static boolean car(Object info) {
        try {
            int screen = (Integer) Xp.getObjectField(Xp.getObjectField(info, "taskInfo"), "displayId"); if (screen <= Display.DEFAULT_DISPLAY || Xp.getObjectField(info, "taskSnapshot") != null) return false; Context c = Health.app(); if (c == null || android.provider.Settings.Secure.getInt(c.getContentResolver(), AutoAny.KEY, 0) == 0) return false;
            Display d = ((DisplayManager) c.getSystemService(Context.DISPLAY_SERVICE)).getDisplay(screen); if (d != null && !AutoAny.CAR.equals(Xp.callMethod(d, "getOwnerPackageName"))) return false;
            Health.solved(AutoAny.HEALTH, LINE); return true;
        } catch (Throwable t) { bad(t); return false; }
    }

    private static final String PAGE = "Color of the page", BACK = "setBackgroundColors darkBackgroundColor: %08X lightBackgroundColor: %08X", LIST = "Update surface colors to dark theme %08X and light theme %08X"; private static volatile int[] sBack, sList; private static volatile Object sWindows; private static volatile Method sNow;
    static void car(Context c, ClassLoader cl) throws Exception {
        int n = 0; for (final boolean list : new boolean[]{false, true}) for (Method m : DexLook.methods(c, cl, list ? LIST : BACK)) { Class<?>[] a = m.getParameterTypes(); if (a.length != 2 || a[0] != int.class || a[1] != int.class) continue; n++; Xp.hookMethod(m, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { int[] both = {(Integer) p.args[0], (Integer) p.args[1]}; if (list) sList = both; else { sBack = both; sWindows = p.thisObject; sNow = null; } } }); }
        if (n < 2) throw new NoSuchMethodException("its colors aren't there");
        int k = 0; for (Class<?> q = android.graphics.Canvas.class; q != null && q != Object.class; q = q.getSuperclass()) for (Method m : q.getDeclaredMethods()) if (m.getName().equals("drawColor") && m.getParameterTypes().length == 2 && m.getParameterTypes()[0] == int.class && m.getParameterTypes()[1] == PorterDuff.Mode.class && q == android.graphics.Canvas.class) { k++; Xp.hookMethod(m, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
            int[] back = sBack, list = sList; int is = (Integer) p.args[0]; if (back == null || list == null || p.args[1] != PorterDuff.Mode.SRC || is >>> 24 != 255 || list[0] >>> 24 != 255 || list[1] >>> 24 != 255) return;
            int at = is == back[0] ? 0 : is == back[1] ? 1 : is == 0xFF000000 ? now() : -1; if (at < 0) return; p.args[0] = list[at]; Health.solved(AutoAny.HEALTH, PAGE);
        } }); }
        if (k == 0) throw new NoSuchMethodException("drawColor"); Health.placed();
    }

    private static int now() {
        try {
            int[] back = sBack; Object w = sWindows; if (w == null) return -1; for (java.lang.reflect.Field f : w.getClass().getDeclaredFields()) { if (!java.util.concurrent.atomic.AtomicReference.class.isAssignableFrom(f.getType())) continue; f.setAccessible(true); Object o = ((java.util.concurrent.atomic.AtomicReference<?>) f.get(w)).get(); if (o == null) continue;
                Method m = sNow; if (m == null) for (Method x : o.getClass().getDeclaredMethods()) if (x.getReturnType() == int.class && x.getParameterTypes().length == 0 && !java.lang.reflect.Modifier.isStatic(x.getModifiers())) { x.setAccessible(true); int v = (Integer) x.invoke(o); if (v == back[0] || v == back[1]) { m = sNow = x; break; } }
                if (m != null) return (Integer) m.invoke(o) == back[0] ? 0 : 1; }
        } catch (Throwable t) { Health.trace(TAG, "day or night: " + t); } return -1;
    }
    private static void bad(Throwable t) { Health.problem(AutoAny.HEALTH, LINE, "An empty gray page flashes before an app opens in your car: " + t); }
}
