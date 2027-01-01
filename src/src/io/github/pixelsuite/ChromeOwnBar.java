package io.github.pixelsuite;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

final class ChromeOwnBar {
    private ChromeOwnBar() {}
    private static final String HEALTH = "ChromeOwnBar", PART = "One bar", SWITCH = "AndroidBottomBar", TWO = "Chrome shows its own bar above Chrome+'s"; private static boolean sDone;

    static void install(ClassLoader l) {
        if (sDone) return; sDone = true;
        try {
            final Context c = context(); if (c == null) throw new IllegalStateException("no context"); DexLook.prepare(c, SWITCH); Class<?> all = DexLook.owner(c, l, SWITCH); if (all == null) return;
            Object found = null; for (Field f : all.getDeclaredFields()) { if (!Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) continue; f.setAccessible(true); Object o = f.get(null); if (o != null && named(o)) { found = o; break; } } if (found == null) throw new IllegalStateException("its switch isn't there");
            final Object flag = found; int n = 0; for (Class<?> k = flag.getClass(); k != null && k != Object.class; k = k.getSuperclass()) for (Method m : k.getDeclaredMethods()) if (!Modifier.isStatic(m.getModifiers()) && !Modifier.isAbstract(m.getModifiers()) && m.getReturnType() == boolean.class && m.getParameterTypes().length == 0) { n++;
                Xp.hookMethod(m, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { if (p.thisObject == flag && ChromeLayout.enabled(c)) p.setResult(false); } }); }
            if (n == 0) throw new IllegalStateException("its switch changed");
        } catch (Throwable t) { Health.problem(HEALTH, PART, TWO + ": this Chrome changed: " + t); }
    }

    private static boolean named(Object o) throws Exception {
        boolean it = false, more = false; for (Class<?> k = o.getClass(); k != null && k != Object.class; k = k.getSuperclass()) for (Field f : k.getDeclaredFields()) { if (f.getType() != String.class || Modifier.isStatic(f.getModifiers())) continue; f.setAccessible(true); Object v = f.get(o); if (SWITCH.equals(v)) it = true; else if (v != null && v.toString().indexOf('_') > 0) more = true; } return it && !more;
    }
    private static Context context() throws Exception {
        Class<?> at = Class.forName("android.app.ActivityThread"); Context c = (Context) at.getMethod("currentApplication").invoke(null); if (c != null) return c;
        Object now = at.getMethod("currentActivityThread").invoke(null); return ((Context) at.getMethod("getSystemContext").invoke(now)).createPackageContext("com.android.chrome", 0);
    }

    static void look(final View toolbar) {
        new Handler(Looper.getMainLooper()).postDelayed(() -> { try { Context c = toolbar.getContext(); if (!toolbar.isAttachedToWindow() || !ChromeLayout.enabled(c)) return; int id = c.getResources().getIdentifier("bottom_bar_container", "id", c.getPackageName()); View own = id == 0 ? null : toolbar.getRootView().findViewById(id); if (own != null && own.isShown() && own.getHeight() > 0) Health.problem(HEALTH, PART, TWO); else Health.solved(HEALTH, PART); } catch (Throwable t) { Health.caught(t); } }, 5000);
    }
}
