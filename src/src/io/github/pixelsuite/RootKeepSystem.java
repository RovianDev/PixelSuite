package io.github.pixelsuite;

import android.content.Context;
import android.os.SystemClock;
import android.provider.Settings;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;

final class RootKeepSystem {
    private RootKeepSystem() {}

    private static final String STATE = RootKeep.STATE_DIR + "/state";
    private static volatile Context sContext;

    static void installSystem(ClassLoader cl) {
        try {
            Xp.hookAllMethods(Xp.findClass("com.android.server.am.ActivityManagerService", cl), "systemReady", new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    try { sContext = (Context) Xp.getObjectField(p.thisObject, "mContext"); } catch (Throwable ignored) { }
                }
            });
        } catch (Throwable t) { Health.caught(t); }
        Class<?> binder = null;
        try { binder = Xp.findClass("com.android.server.power.PowerManagerService$BinderService", cl); } catch (Throwable ignored) { }
        if (binder == null) { Health.miss(null, "com.android.server.power.PowerManagerService$BinderService"); return; }
        int n = 0;
        try {
            n = Xp.hookAllMethods(binder, "reboot", new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) {
                    try { hold(); } catch (Throwable t) { Health.caught(t); }
                }
            }).size();
        } catch (Throwable t) { Health.caught(t); }
        if (n == 0) Health.miss(binder, "reboot"); else Health.placed();
    }

    private static boolean on() {
        Context c = sContext;
        if (c == null) return false;
        try { return Settings.Secure.getInt(c.getContentResolver(), RootKeep.KEY, 0) == 1; } catch (Throwable t) { return false; }
    }

    private static boolean working() {
        File f = new File(STATE);
        if (!f.isFile()) return false;
        String result = "", job = ""; long time = 0;
        try (BufferedReader r = new BufferedReader(new FileReader(f))) {
            for (String l; (l = r.readLine()) != null; ) {
                if (l.startsWith("result=")) result = l.substring(7).trim();
                else if (l.startsWith("job=")) job = l.substring(4).trim();
                else if (l.startsWith("time=")) try { time = Long.parseLong(l.substring(5).trim()); } catch (Throwable ignored) { }
            }
        } catch (Throwable t) { return false; }
        if (!"running".equals(result)) return false;
        if (!("post".equals(job) || "pre".equals(job) || "abort".equals(job) || "selftest".equals(job))) return false;
        return System.currentTimeMillis() / 1000 - time < 120;
    }

    private static void hold() {
        if (!on() || !working()) return;
        long start = SystemClock.uptimeMillis();
        Health.trace("RootKeepSystem", "restart asked while the update helper is working: waiting for it");
        while (working() && SystemClock.uptimeMillis() - start < 60000) {
            try { Thread.sleep(250); } catch (InterruptedException e) { break; }
        }
        long waited = SystemClock.uptimeMillis() - start;
        if (working()) Health.problem("RootKeepSystem", "restart wait", "The update helper was still working after 60 s; the restart went ahead");
    }
}
