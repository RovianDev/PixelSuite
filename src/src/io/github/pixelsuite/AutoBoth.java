package io.github.pixelsuite;

import android.content.Context;
import android.provider.Settings;
import android.util.Log;

import java.lang.reflect.Field;

final class AutoBoth {
    private AutoBoth() {}
    static final String HEALTH = "AutoBoth"; private static final String TAG = "AutoBoth", NATIVE = "NativeDisplay:";
    private static Field sWanted, sOptions; private static Context sContext;

    static void start(Context c, ClassLoader cl) {
        sContext = c;
        try {
            Class<?> starter = Class.forName("com.android.server.wm.ActivityStarter", false, cl), screen = Class.forName("com.android.server.wm.DisplayContent", false, cl); sWanted = field(starter, "mPreferredTaskDisplayArea"); sOptions = field(starter, "mOptions");
            int n = Xp.hookAllMethods(starter, "resolveReusableTask", new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) {
                if (p.getResult() == null) return; try { own(p); } catch (Throwable t) { Health.problem(HEALTH, "Together", "An app you open on your phone leaves your car's screen: " + t); }
            } }).size();
            n = n == 0 ? 0 : Xp.hookAllMethods(starter, "deliverToCurrentTopIfNeeded", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
                if (p.args[0] == null) return; try { if (elsewhere(p.thisObject, p.args[0])) p.setResult(0); } catch (Throwable t) { Health.problem(HEALTH, "Together", "An app that's open in your car doesn't open on your phone: " + t); }
            } }).size();
            if (n == 0) throw new IllegalStateException("apps start another way");
            int from = 0; for (String who : new String[]{"LaunchParamsUtil", "TaskLaunchParamsModifier"}) try { Class<?> at = Class.forName("com.android.server.wm." + who, false, cl); if (!has(at, "getFallbackDisplayAreaForActivity")) continue; from += Xp.hookAllMethods(at, "getFallbackDisplayAreaForActivity", new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) {
                if (p.getResult() == null) return; try { phone(p); } catch (Throwable t) { Health.problem(HEALTH, "Notifications", "A notification can open its app on your car's screen: " + t); }
            } }).size(); } catch (ClassNotFoundException ignored) { }
            if (from == 0) Health.problem(HEALTH, "Notifications", "A notification can open its app on your car's screen: this Android changed"); else Health.solved(HEALTH, "Notifications");
            int m = Xp.hookAllMethods(screen, "canShowTasksInHostDeviceRecents", new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) {
                if (Boolean.FALSE.equals(p.getResult())) return; try { if (car(p.thisObject) && on()) p.setResult(false); } catch (Throwable t) { Health.problem(HEALTH, "Recents", "Clearing your phone's recent apps closes the ones in your car: " + t); }
            } }).size();
            if (m == 0) Health.problem(HEALTH, "Recents", "Clearing your phone's recent apps closes the ones in your car: this Android changed"); else Health.solved(HEALTH, "Recents");
            note(cl);

            if (Xp.hookAllMethods(Class.forName("com.android.server.UiModeManagerService$LocalService", false, cl), "setDisplayUiMode", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
                try { android.view.Display d = ((android.hardware.display.DisplayManager) sContext.getSystemService(Context.DISPLAY_SERVICE)).getDisplay((Integer) p.args[0]); if (d != null && d.getName().startsWith(NATIVE) && on()) { p.args[1] = (Integer) p.args[1] & ~48; Health.solved(HEALTH, "Look"); } } catch (Throwable t) { Health.problem(HEALTH, "Look", "An app in your car isn't as light or dark as on your phone: " + t); }
            } }).isEmpty()) Health.problem(HEALTH, "Look", "An app in your car isn't as light or dark as on your phone: this Android changed");
            Health.placed(); Health.solved(HEALTH, "Together");
        } catch (Throwable t) { Health.problem(HEALTH, "Together", "An app you open on your phone leaves your car's screen: this Android changed: " + t); }
    }

    private static void note(ClassLoader cl) {
        final String bad = "Android's note about full screen can cover an app in your car: "; int n = 0;
        try { n += Xp.hookAllMethods(Class.forName("com.android.server.wm.ImmersiveModeConfirmation", false, cl), "immersiveModeChangedLw", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
            try { if (theirs(((android.view.Display) Xp.callMethod(Xp.getObjectField(p.thisObject, "mContext"), "getDisplay")))) { p.setResult(null); Health.solved(HEALTH, "Note"); } } catch (Throwable t) { Health.problem(HEALTH, "Note", bad + t); }
        } }).size(); } catch (ClassNotFoundException ignored) { }
        try { Class<?> bar = Class.forName("com.android.server.statusbar.StatusBarManagerInternal", false, cl); for (int i = 1; i < 12; i++) { Class<?> own; try { own = Class.forName("com.android.server.statusbar.StatusBarManagerService$" + i, false, cl); } catch (ClassNotFoundException e) { continue; }
            if (bar.isAssignableFrom(own)) n += Xp.hookAllMethods(own, "immersiveModeChanged", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
                try { int at = (Integer) p.args[0]; if (at != 0 && theirs(((android.hardware.display.DisplayManager) sContext.getSystemService(Context.DISPLAY_SERVICE)).getDisplay(at))) { p.setResult(null); Health.solved(HEALTH, "Note"); } } catch (Throwable t) { Health.problem(HEALTH, "Note", bad + t); }
            } }).size(); } } catch (ClassNotFoundException ignored) { }
        if (n == 0) Health.problem(HEALTH, "Note", bad + "this Android changed"); else Health.solved(HEALTH, "Note");
    }
    private static boolean theirs(android.view.Display d) { return d != null && d.getDisplayId() != 0 && d.getName().startsWith(NATIVE); }
    private static boolean has(Class<?> c, String name) { for (java.lang.reflect.Method m : c.getDeclaredMethods()) if (m.getName().equals(name)) return true; return false; }
    private static boolean on() { return Settings.Secure.getInt(sContext.getContentResolver(), AutoAny.KEY, 0) == 1; }

    private static void own(Xp.Param p) throws Exception {
        Object o = sOptions.get(p.thisObject); if (o != null && (Integer) Xp.callMethod(o, "getLaunchTaskId") != -1) return;
        if (elsewhere(p.thisObject, p.getResult())) { p.setResult(null); Health.solved(HEALTH, "Together"); }
    }

    private static boolean elsewhere(Object starter, Object task) throws Exception {
        Object there = Xp.callMethod(task, "getDisplayContent"), area = sWanted.get(starter), here = area == null ? null : Xp.callMethod(area, "getDisplayContent"); if (there == null || here == null || there == here) return false;
        return (car(there) || car(here)) && on();
    }

    private static void phone(Xp.Param p) {
        Object there = Xp.callMethod(p.getResult(), "getDisplayContent"); if (there == null || !car(there) || !on()) return; Object activity = null, root = null;
        for (Object a : p.args) { if (a == null) continue; String type = a.getClass().getName(); if (type.endsWith(".ActivityRecord")) activity = a; else if (type.endsWith(".ActivityTaskSupervisor")) root = Xp.getObjectField(a, "mRootWindowContainer"); }
        if (root == null) root = Xp.getObjectField(Xp.getObjectField(there, "mWmService"), "mRoot");
        if (activity != null && ((Integer) Xp.getObjectField(activity, "launchedFromUid")).equals(Xp.callMethod(activity, "getUid")) && !front(root, Xp.getObjectField(activity, "packageName"))) { Health.solved(HEALTH, "Next page"); return; }
        p.setResult(Xp.callMethod(root, "getDefaultTaskDisplayArea"));
    }

    private static boolean front(Object root, Object app) {
        final java.util.ArrayList<Object> all = new java.util.ArrayList<Object>(); java.util.function.Consumer<Object> each = all::add; Xp.callMethod(root, "forAllActivities", each);
        for (Object a : all) if (app.equals(Xp.getObjectField(a, "packageName")) && "RESUMED".equals(String.valueOf(Xp.callMethod(a, "getState"))) && Integer.valueOf(0).equals(Xp.callMethod(Xp.callMethod(a, "getDisplayContent"), "getDisplayId"))) return true;
        return false;
    }

    static boolean car(Object display) { try { return String.valueOf(Xp.getObjectField(Xp.callMethod(display, "getDisplayInfo"), "name")).startsWith(NATIVE); } catch (Throwable t) { return false; } }
    private static Field field(Class<?> c, String name) throws NoSuchFieldException { for (; c != null; c = c.getSuperclass()) try { Field f = c.getDeclaredField(name); f.setAccessible(true); return f; } catch (NoSuchFieldException ignored) { } throw new NoSuchFieldException(name); }
}
