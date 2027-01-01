package io.github.pixelsuite;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.Process;
import android.os.SystemClock;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

final class AutoFast {
    private AutoFast() {}
    static final String HEALTH = "AutoFast"; private static final String TAG = "AutoFast", RAW = "Raw list of native apps found: %s", ITEM = "Version name for component %s is null", LIST = "App list", STILL = "Stands still", COMPILED = "Compiled", ICON = "androidx.car.app.model.CarIcon";
    private static final Handler MAIN = new Handler(Looper.getMainLooper()); private static Handler sWork; private static Context sContext;

    private static final class Found { Object token, filter; String kind; Object list; }
    private static final class Icon { int size, dpi; boolean lively; Object icon; }
    private static final ArrayList<Found> sFound = new ArrayList<Found>(); private static final HashMap<Object, Object> sItems = new HashMap<Object, Object>(); private static final HashMap<Object, Icon> sIcons = new HashMap<Object, Icon>();
    private static Method sAll, sMake, sPaint; private static Field sApp; private static volatile boolean sWarming; private static WeakReference<Object> sToken; private static int sTurn, sSize, sDpi, sTid;

    static void start(final Context c, final ClassLoader cl) {
        if (PixelKit.value(AutoAny.KEY) == 0) return; sContext = c;
        try {
            HandlerThread t = new HandlerThread(TAG, Process.THREAD_PRIORITY_BACKGROUND); t.start(); sWork = new Handler(t.getLooper()); sTid = t.getThreadId(); DexLook.prepare(c, RAW, ITEM); Method raw = null;
            for (Method m : DexLook.methods(c, cl, RAW)) if (List.class.isAssignableFrom(m.getReturnType()) && Modifier.isStatic(m.getModifiers()) && m.getParameterTypes().length == 3) raw = m; if (raw == null) throw new IllegalStateException("its search changed");
            for (Method m : raw.getDeclaringClass().getDeclaredMethods()) if (Modifier.isStatic(m.getModifiers()) && m.getParameterTypes().length == 1 && m.getParameterTypes()[0] == raw.getParameterTypes()[0] && List.class.isAssignableFrom(m.getReturnType())) sAll = m;
            for (Method m : DexLook.methods(c, cl, ITEM)) if (Modifier.isStatic(m.getModifiers()) && m.getParameterTypes().length == 1 && m.getReturnType() == m.getDeclaringClass()) sMake = m; if (sAll == null || sMake == null) throw new IllegalStateException("its entries changed (" + (sAll != null) + ", " + (sMake != null) + ")");
            for (Class<?> k = sMake.getReturnType(); k != null && sPaint == null; k = k.getSuperclass()) { for (Method m : k.getDeclaredMethods()) { Class<?>[] a = m.getParameterTypes(); if (a.length == 3 && a[0] == Context.class && a[1] == int.class && a[2] == boolean.class && m.getReturnType().getName().equals(ICON)) sPaint = m; } if (sPaint != null) for (Field f : k.getDeclaredFields()) if (f.getType() == sMake.getParameterTypes()[0]) { f.setAccessible(true); sApp = f; } }
            if (sPaint == null || sApp == null) throw new IllegalStateException("its icons changed"); sAll.setAccessible(true); sMake.setAccessible(true); sPaint.setAccessible(true); SharedPreferences s = c.getSharedPreferences("suite_car", Context.MODE_PRIVATE); sSize = s.getInt("icon", 0); sDpi = s.getInt("dpi", 0);
            Xp.hookMethod(raw, new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) { if (sWarming && Looper.myLooper() == Looper.getMainLooper()) settle(); Object known = known(p.args); if (known != null) p.setResult(known); }
                @Override protected void afterHookedMethod(Xp.Param p) { keep(p.args, p.getResult()); }
            });
            Xp.hookMethod(sMake, new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) { if (p.args[0] == null) return; Object x; synchronized (sItems) { x = sItems.get(p.args[0]); } if (x != null) p.setResult(x); }
                @Override protected void afterHookedMethod(Xp.Param p) { if (p.args[0] == null || p.getResult() == null) return; synchronized (sItems) { sItems.put(p.args[0], p.getResult()); } }
            });
            Xp.hookMethod(sPaint, new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) throws Throwable { Object app = sApp.get(p.thisObject); Icon i; synchronized (sIcons) { i = sIcons.get(app); } if (i != null && i.icon != null && i.size == (Integer) p.args[1] && i.lively == (Boolean) p.args[2] && i.dpi == dpi(p.args[0])) p.setResult(i.icon); }
                @Override protected void afterHookedMethod(Xp.Param p) throws Throwable { painted(sApp.get(p.thisObject), (Context) p.args[0], (Integer) p.args[1], (Boolean) p.args[2], p.getResult()); }
            });
            IntentFilter f = new IntentFilter(); for (String a : new String[]{Intent.ACTION_PACKAGE_ADDED, Intent.ACTION_PACKAGE_REMOVED, Intent.ACTION_PACKAGE_CHANGED, Intent.ACTION_PACKAGE_REPLACED}) f.addAction(a); f.addDataScheme("package");
            c.registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { String app = i.getData() == null ? null : i.getData().getSchemeSpecificPart(); if (app != null) sWork.post(() -> moved(app, Intent.ACTION_PACKAGE_CHANGED.equals(i.getAction()))); } }, f, null, MAIN, 2);
            final DisplayManager screens = (DisplayManager) c.getSystemService(Context.DISPLAY_SERVICE); MAIN.post(() -> { screens.registerDisplayListener(new DisplayManager.DisplayListener() { @Override public void onDisplayAdded(int id) { car(there(screens)); } @Override public void onDisplayRemoved(int id) { car(there(screens)); } @Override public void onDisplayChanged(int id) { } }, MAIN); car(there(screens)); });
        } catch (Throwable t) { Health.problem(HEALTH, LIST, "All apps opens slowly in your car: this Android Auto changed: " + t.getMessage()); }
    }

    private static boolean there(DisplayManager m) { for (android.view.Display d : m.getDisplays()) if ("GhFacetBar".equals(d.getName())) return true; return false; }
    private static int dpi(Object c) { return ((Context) c).getResources().getDisplayMetrics().densityDpi; }

    private static Object known(Object[] a) { if (a[0] == null) return null; synchronized (sFound) { for (Found f : sFound) if ((f.token == a[0] || f.token.equals(a[0])) && java.util.Objects.equals(f.filter, a[1]) && f.kind.equals(kind(a[2]))) return f.list; } return null; }
    private static String kind(Object apps) { return apps instanceof java.util.Collection ? ((java.util.Collection<?>) apps).size() + "/" + apps.hashCode() : "-"; }
    private static void keep(Object[] a, Object list) {
        if (a[0] == null || !(list instanceof List) || ((List<?>) list).isEmpty()) return; Object old = sToken == null ? null : sToken.get(); boolean fresh = old == null || old != a[0] && !old.equals(a[0]);
        synchronized (sFound) { if (fresh) sFound.clear(); for (Found f : sFound) if (f.list == list) return; Found f = new Found(); f.token = a[0]; f.filter = a[1]; f.kind = kind(a[2]); f.list = list; sFound.add(f); while (sFound.size() > 6) sFound.remove(0); }
        if (fresh) { sToken = new WeakReference<Object>(a[0]); soon(2600); }
    }

    static void stale() { synchronized (sFound) { sFound.clear(); } if (sToken != null && sToken.get() != null) soon(3000); }

    private static void moved(String app, boolean part) {
        if (sToken == null || sToken.get() == null) return; boolean had = false; synchronized (sItems) { for (Object k : sItems.keySet()) if (app.equals(whose(k))) had = true; } if (part && !app.equals(AutoPairs.SELF) && had == (sContext.getPackageManager().getLaunchIntentForPackage(app) != null)) return;
        synchronized (sItems) { java.util.Iterator<Object> i = sItems.keySet().iterator(); while (i.hasNext()) if (app.equals(whose(i.next()))) i.remove(); } synchronized (sIcons) { java.util.Iterator<Object> i = sIcons.keySet().iterator(); while (i.hasNext()) if (app.equals(whose(i.next()))) i.remove(); } stale();
    }

    static void changed() { String app = AutoPairs.SELF; synchronized (sItems) { java.util.Iterator<Object> i = sItems.keySet().iterator(); while (i.hasNext()) if (app.equals(whose(i.next()))) i.remove(); } synchronized (sIcons) { java.util.Iterator<Object> i = sIcons.keySet().iterator(); while (i.hasNext()) if (app.equals(whose(i.next()))) i.remove(); } }
    private static String whose(Object app) { try { for (Field f : app.getClass().getDeclaredFields()) { if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) continue; f.setAccessible(true); android.content.ComponentName c = AutoAny.component(f.get(app)); if (c != null) return c.getPackageName(); } } catch (Throwable ignored) { } return null; }

    static void clear() { sTurn++; synchronized (sFound) { sFound.clear(); } synchronized (sItems) { sItems.clear(); } synchronized (sIcons) { sIcons.clear(); } sToken = null; }

    private static void painted(Object app, Context c, int size, boolean lively, Object icon) {
        if (icon == null || app == null) return; int dpi = dpi(c); Icon i = new Icon(); i.size = size; i.dpi = dpi; i.lively = lively; i.icon = icon; synchronized (sIcons) { if (sIcons.size() > 700) sIcons.clear(); sIcons.put(app, i); }
        if (Thread.currentThread() == sWork.getLooper().getThread() || size == sSize && dpi == sDpi) return; sSize = size; sDpi = dpi; sContext.getSharedPreferences("suite_car", Context.MODE_PRIVATE).edit().putInt("icon", size).putInt("dpi", dpi).apply(); soon(300);
    }

    private static final Runnable WARM = AutoFast::warm;
    private static void soon(long in) { if (sWork == null) return; sWork.removeCallbacks(WARM); sWork.postDelayed(WARM, in); }

    private static void settle() { try { Process.setThreadPriority(sTid, Process.THREAD_PRIORITY_DISPLAY); } catch (Throwable ignored) { } long until = SystemClock.uptimeMillis() + 2000; synchronized (WARM) { while (sWarming && SystemClock.uptimeMillis() < until) try { WARM.wait(200); } catch (InterruptedException e) { return; } } }
    private static boolean sAgain;
    private static void warm() {
        Object token = sToken == null ? null : sToken.get(); if (token == null || !sCar) return; final int turn = sTurn; int n = 0;
        try {
            List<?> all; sWarming = true; try { all = (List<?>) sAll.invoke(null, token); } finally { synchronized (WARM) { sWarming = false; WARM.notifyAll(); } Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND); }
            if (all == null || all.isEmpty()) return; Context as = null; if (sSize > 0 && sDpi > 0) { Configuration k = new Configuration(sContext.getResources().getConfiguration()); k.densityDpi = sDpi; as = sContext.createConfigurationContext(k); }
            for (Object app : all) { if (turn != sTurn) return; Object item = sMake.invoke(null, app); n++; if (as != null && item != null) sPaint.invoke(item, as, sSize, true); if (n % 12 == 0) SystemClock.sleep(16); }
            sAgain = false; if (as != null) Health.solved(HEALTH, LIST);
        } catch (Throwable e) { while (e.getCause() != null) e = e.getCause(); if (turn != sTurn || !sCar) return; if (!sAgain) { sAgain = true; soon(4000); return; }   Health.problem(HEALTH, LIST, "All apps opens slowly in your car: it couldn't be prepared: " + e); }
    }

    private static Thread sWatch; private static volatile long sAsked, sHeard; private static volatile boolean sCar; private static final int LOOKS = 1500, LONG = 3000;

    static void car(boolean there) {
        if (sCar == there) return; sCar = there; if (there && sToken != null && sToken.get() != null) soon(2600); if (!there) { MAIN.postDelayed(() -> { if (!sCar) clear(); }, 8000); return; } if (sWatch != null && sWatch.isAlive()) return;
        sWatch = new Thread(AutoFast::watch, "CarWatch"); sWatch.setDaemon(true); sWatch.setPriority(Thread.MIN_PRIORITY); sWatch.start();
    }

    private static void watch() {
        final Thread main = Looper.getMainLooper().getThread(); HashMap<String, Integer> where = new HashMap<String, Integer>(); long from = SystemClock.uptimeMillis(); boolean fine = false; sAsked = sHeard = from;
        while (sCar) {
            if (sHeard >= sAsked) { sAsked = SystemClock.uptimeMillis(); final long asked = sAsked; MAIN.post(() -> sHeard = Math.max(asked, SystemClock.uptimeMillis())); } SystemClock.sleep(where.isEmpty() ? LOOKS : 250);
            long still = SystemClock.uptimeMillis() - sAsked; boolean stuck = sHeard < sAsked;
            if (stuck && still >= LOOKS - 50) { String at = place(main.getStackTrace()); Integer n = where.get(at); where.put(at, n == null ? 1 : n + 1); }
            else if (!where.isEmpty()) { long took = sHeard - sAsked; String most = ""; int n = 0; for (java.util.Map.Entry<String, Integer> e : where.entrySet()) if (e.getValue() > n) { n = e.getValue(); most = e.getKey(); } where.clear(); Health.trace(TAG, "the car's screen stood still for " + took + " ms: " + most); if (took >= LONG) { fine = true; Health.problem(HEALTH, STILL, "Your car's screen stood still for " + Math.round(took / 100f) / 10f + " seconds: " + most); } }
            if (!fine && SystemClock.uptimeMillis() - from > 60000) { fine = true; Health.solved(HEALTH, STILL); }
        }
    }

    private static String place(StackTraceElement[] all) { StringBuilder s = new StringBuilder(); int n = 0; for (StackTraceElement e : all) { String c = e.getClassName(); if (n == 0 && (c.startsWith("java.") || c.startsWith("jdk.") || c.startsWith("dalvik.") || c.startsWith("libcore.") || c.startsWith("sun."))) continue; if (n++ > 0) s.append(" < "); s.append(c.substring(c.lastIndexOf('.') + 1)).append('.').append(e.getMethodName()); if (n == 9) break; } return s.toString(); }

    static void compile(final Context c) {
        new Thread(() -> { try {
            if (!Feature.on(c, AutoAny.KEY) && !Feature.on(c, AutoLook.KEY)) return; String version; try { android.content.pm.PackageInfo i = c.getPackageManager().getPackageInfo(AutoAny.CAR, 0); version = i.getLongVersionCode() + "/" + i.lastUpdateTime; } catch (Throwable none) { return; }
            SharedPreferences s = c.getSharedPreferences("suite_guard", Context.MODE_PRIVATE); if (version.equals(s.getString("compiled", null)) && System.currentTimeMillis() - s.getLong("compiledLook", 0) < 86400000L) return;
            String look = "dumpsys package dexopt | grep -A6 '\\[" + AutoAny.CAR + "\\]' | grep -m1 -oE 'status=[a-z-]*'", is = String.join("", nothing(Root.global(look)));
            if (is.isEmpty()) return; boolean raw = is.contains("verify") || is.contains("run-from-apk") || is.contains("extract") || is.contains("quicken") || is.contains("assume");
            if (raw) { Root.global("if dumpsys activity services " + AutoAny.CAR + " | grep -q GhLifetimeService; then true; else cmd package compile -m speed-profile -f " + AutoAny.CAR + " >/dev/null 2>&1; fi"); is = String.join("", nothing(Root.global(look))); raw = is.contains("verify"); if (raw) return; }
            s.edit().putString("compiled", version).putLong("compiledLook", System.currentTimeMillis()).apply(); Health.solved(HEALTH, COMPILED);
        } catch (Throwable t) { Health.problem(HEALTH, COMPILED, "Android Auto runs slower than it could: its code couldn't be compiled: " + t); } }, "AutoFast").start();
    }
    private static List<String> nothing(List<String> l) { return l == null ? new ArrayList<String>() : l; }
}
