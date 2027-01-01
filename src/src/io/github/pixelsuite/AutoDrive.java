package io.github.pixelsuite;

import android.content.ComponentName;

import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

final class AutoDrive {
    private AutoDrive() {}
    static final String KEY = "pixelsuite_x_auto_drive", HEALTH = "kit_auto_drive";

    private static final class App { final WeakReference<Object> o; final boolean born; App(Object o, boolean born) { this.o = new WeakReference<Object>(o); this.born = born; } }
    private static final List<App> sApps = new ArrayList<App>();
    private static final List<Field> sMay = new ArrayList<Field>();
    private static Field sField;

    static void hook(final PixelKit.Kit k) throws Throwable {
        if (!k.place) return;
        String text = "ProjectionApp(appKey="; List<Method> found = DexLook.each(PixelKit.sContext, k.cl, text).get(text); int n = 0;
        if (found.isEmpty()) throw new IllegalStateException("not found");
        for (Constructor<?> c : found.get(0).getDeclaringClass().getDeclaredConstructors()) {
            Class<?>[] a = c.getParameterTypes(); if (a.length != 5 || a[0].isPrimitive() || a[0] == ComponentName.class || a[2] != boolean.class || a[3] != boolean.class || a[4] != boolean.class) continue; n++;
            Xp.hookMethod(c, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) {
              synchronized (AutoDrive.class) {
                try {
                    if (sField == null && sMay.isEmpty()) for (Field f : p.thisObject.getClass().getDeclaredFields()) if (f.getType() == boolean.class) { f.setAccessible(true); sMay.add(f); }
                    boolean born = false, fresh = false;
                    if (sField == null) {
                        Object said = p.args[2];
                        for (Field f : new ArrayList<Field>(sMay)) if (!java.util.Objects.equals(said, f.get(p.thisObject))) sMay.remove(f);
                        if (sMay.size() == 1) { sField = sMay.get(0); fresh = true; } else if (sMay.isEmpty()) throw new IllegalStateException("changed");
                        if (sField != null) born = (Boolean) sField.get(p.thisObject);
                    } else born = (Boolean) sField.get(p.thisObject);
                    boolean known = sField != null;
                    sApps.add(new App(p.thisObject, known ? born : (Boolean) p.args[2]));
                    if (known) {
                        if (fresh) live();
                        else if (PixelKit.value(KEY) != 0) sField.set(p.thisObject, Boolean.FALSE);
                    }
                } catch (Throwable t) { Health.problem(HEALTH, "Open while driving", "Apps on the car's screen close when you drive: " + t); }
              }
            } });
        }
        if (n == 0) throw new IllegalStateException("changed");
    }

    static synchronized void live() {
        if (sField == null || sApps.isEmpty()) return;
        boolean on = PixelKit.value(KEY) != 0;
        for (int i = sApps.size() - 1; i >= 0; i--) {
            App a = sApps.get(i); Object o = a.o.get();
            if (o == null) { sApps.remove(i); continue; }
            try { sField.set(o, on ? Boolean.FALSE : (a.born ? Boolean.TRUE : Boolean.FALSE)); } catch (Throwable ignored) { }
        }
    }

    static synchronized void driving() { live(); }
}
