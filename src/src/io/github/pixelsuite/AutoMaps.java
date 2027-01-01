package io.github.pixelsuite;

import android.app.Activity;
import android.content.Context;
import android.provider.Settings;
import android.view.Display;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

final class AutoMaps {
    private AutoMaps() {}
    static final String KEY = "pixelsuite_x_auto_maps", HEALTH = "kit_auto_maps", APP = "com.google.android.apps.maps"; private static final String TAG = "AutoMaps", MAP = "The map stays", WHAT = "constructionParams", STATE = "CONNECTED_AND_DISPLAY_ACTIVE", USUAL = "CONNECTED";
    private static final ThreadLocal<Boolean> sHere = new ThreadLocal<Boolean>();

    static boolean wanted(Context c) { try { return "1".equals(Settings.Secure.getString(c.getContentResolver(), AutoAny.KEY)) && c.getPackageManager().getApplicationInfo(APP, 0).enabled; } catch (Throwable absent) { return false; } }

    private static void sizes() {
        try {
            final android.util.SparseArray<android.util.DisplayMetrics> good = new android.util.SparseArray<android.util.DisplayMetrics>(); int n = 0;
            for (Method m : Class.forName("android.app.ResourcesManager").getDeclaredMethods()) if (m.getReturnType() == android.util.DisplayMetrics.class && m.getParameterTypes().length > 0 && m.getParameterTypes()[0] == int.class) { n++; Xp.hookMethod(m, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) {
                android.util.DisplayMetrics now = (android.util.DisplayMetrics) p.getResult(); if (now == null) return; int id = (Integer) p.args[0]; synchronized (good) {
                    if (now.widthPixels > 0 && now.heightPixels > 0) { if (id == 0 && good.indexOfKey(0) >= 0) return; android.util.DisplayMetrics k = good.get(id); if (k == null) good.put(id, k = new android.util.DisplayMetrics()); k.setTo(now); return; }
                    android.util.DisplayMetrics was = good.get(id); if (was == null) was = good.get(0); if (was == null) return; now.setTo(was); Health.solved(HEALTH, "Car leaves"); } } }); }
            if (n == 0) throw new NoSuchMethodException("getDisplayMetrics");
        } catch (Throwable t) { Health.problem(HEALTH, "Car leaves", "Maps can close when your car disconnects: this Android changed: " + t); }
    }
    static void started(final Context c, final ClassLoader cl) { if (wanted(c)) sizes(); if (wanted(c) && c.getApplicationContext() instanceof android.app.Application) MapsNight.start((android.app.Application) c.getApplicationContext()); new Thread(() -> { try { if (wanted(c)) find(c, cl); } catch (Throwable t) { Health.problem(HEALTH, MAP, "Next to another app in your car, Maps shows a list of turns instead of the map: this Maps changed: " + t.getMessage()); } }, TAG).start(); }

    private static void find(Context c, ClassLoader cl) throws Exception {
        DexLook.prepare(c, WHAT, STATE); Class<?> state = DexLook.owner(c, cl, STATE); if (state == null) throw new IllegalStateException("it has no car state"); Object usual = null;
        for (Method m : state.getDeclaredMethods()) if (Modifier.isStatic(m.getModifiers()) && m.getParameterTypes().length == 0 && m.getReturnType().isArray() && m.getReturnType().getComponentType() == state) { m.setAccessible(true); for (Object o : (Object[]) m.invoke(null)) if (USUAL.equals(o instanceof Enum ? ((Enum<?>) o).name() : String.valueOf(o))) usual = o; }
        if (usual == null) for (Field f : state.getDeclaredFields()) if (Modifier.isStatic(f.getModifiers()) && f.getType() == state) { f.setAccessible(true); Object o = f.get(null); if (o != null && USUAL.equals(o instanceof Enum ? ((Enum<?>) o).name() : String.valueOf(o))) usual = o; }
        if (usual == null) throw new IllegalStateException("its car states have other names"); final Object plain = usual; int n = 0;
        for (Method open : DexLook.methods(c, cl, WHAT)) {
            if (Modifier.isStatic(open.getModifiers()) || open.getReturnType() != void.class || open.getParameterTypes().length != 1) continue; Class<?> owner = open.getDeclaringClass(); Method ask = null; Field screen = null;
            for (Field f : owner.getDeclaredFields()) { if (f.getType().isPrimitive() || Modifier.isStatic(f.getModifiers())) continue; if (Activity.class.isAssignableFrom(f.getType())) screen = f; for (Method m : f.getType().getDeclaredMethods()) if (m.getReturnType() == state && m.getParameterTypes().length == 0 && !Modifier.isStatic(m.getModifiers())) ask = m; }
            if (ask == null || screen == null) continue; n++; screen.setAccessible(true); final Field at = screen; Xp.deoptimize(open);
            Xp.hookMethod(ask, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { if (Boolean.TRUE.equals(sHere.get()) && p.getResult() != plain) { p.setResult(plain); Health.solved(HEALTH, MAP); } } });
            Xp.hookMethod(open, new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) throws Throwable { boolean car = car((Activity) at.get(p.thisObject)); sHere.set(car); }
                @Override protected void afterHookedMethod(Xp.Param p) { sHere.set(false); }
            });
        }
        if (n == 0) throw new IllegalStateException("its navigation opens another way"); Health.solved(HEALTH, "Place");
    }

    private static boolean car(Activity a) { if (a == null) return false; Display d = a.getWindowManager().getDefaultDisplay(); return d != null && d.getDisplayId() != Display.DEFAULT_DISPLAY; }
}
