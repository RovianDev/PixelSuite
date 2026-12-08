package io.github.pixelsuite;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

final class CtsWatch {
    private CtsWatch() {}

    private static final String CTS = "ContextualSearchEntrypoint";
    private static final long LIMIT_MS = 2000, STEP_MS = 250, SAMPLE_GAP_MS = 500, GIVE_UP_MS = 120000, DUMP_QUIET_MS = 5 * 60 * 1000;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile boolean sOn;
    private static volatile long sPongAt;
    private static volatile Thread sThread;
    private static long sDumpAt;
    private static final Runnable PONG = new Runnable() {
        @Override public void run() { sPongAt = SystemClock.uptimeMillis(); }
    };

    static void install() {
        Xp.hookAllMethods(Activity.class, "onResume", new Xp.Callback() {
            @Override protected void afterHookedMethod(Xp.Param p) {
                if (p.thisObject != null && p.thisObject.getClass().getName().endsWith(CTS)) start();
            }
        });
        Xp.hookAllMethods(Activity.class, "onPause", new Xp.Callback() {
            @Override protected void afterHookedMethod(Xp.Param p) {
                if (p.thisObject != null && p.thisObject.getClass().getName().endsWith(CTS)) sOn = false;
            }
        });
    }

    private static synchronized void start() {
        sOn = true;
        Thread t = sThread;
        if (t != null && t.isAlive()) return;
        t = new Thread(new Runnable() {
            @Override public void run() {
                try { loop(); } catch (Throwable ignored) { } finally { sThread = null; if (sOn) start(); }
            }
        }, "PixelSuiteCtsWatch");
        t.setDaemon(true);
        sThread = t;
        t.start();
    }

    private static void loop() throws InterruptedException {
        while (sOn) {
            long sent = SystemClock.uptimeMillis();
            sPongAt = 0;
            MAIN.post(PONG);
            while (sPongAt == 0 && SystemClock.uptimeMillis() - sent < LIMIT_MS) Thread.sleep(50);
            if (sPongAt == 0) stuck(sent);
            Thread.sleep(STEP_MS);
        }
    }

    private static void stuck(long sent) throws InterruptedException {
        Thread main = Looper.getMainLooper().getThread();
        java.util.List<String> samples = new java.util.ArrayList<String>();
        int ours = -1;
        boolean dumped = false;
        for (int i = 1; i <= 3 && sPongAt == 0; i++) {
            StackTraceElement[] st = main.getStackTrace();
            int top = pixelSuiteFrame(st);
            if (top >= 0 && (ours < 0 || top < ours)) ours = top;
            samples.add("sample " + i + " at " + (SystemClock.uptimeMillis() - sent) + " ms: " + frames(st, 25));
            if (i == 1) dumped = dump();
            if (i < 3) Thread.sleep(SAMPLE_GAP_MS);
        }
        while (sPongAt == 0 && SystemClock.uptimeMillis() - sent < GIVE_UP_MS) Thread.sleep(100);
        long answered = sPongAt;
        String took = answered == 0 ? "over " + (GIVE_UP_MS / 1000) + " s (still stuck)" : String.format(java.util.Locale.ROOT, "%.1f s", (answered - sent) / 1000f);
        String code = ours < 0 ? "no Pixel Suite code on its stack" : ours <= 2 ? "Pixel Suite code was running (top of the stack)" : "Pixel Suite code on its stack, " + ours + " frames below the top";
        Health.problem("CtsWatch", "Circle to Search froze", "Circle to Search (Google app " + version() + ") didn't respond for " + took + "; " + code
                + (dumped ? "; a dump of every thread is in anr.txt" : ""));
        Health.trace("CtsWatch", "Circle to Search froze for " + took + " (Google app " + version() + "), " + code + ", main thread:");
        for (String one : samples) Health.trace("CtsWatch", one);
    }

    private static int pixelSuiteFrame(StackTraceElement[] st) {
        for (int i = 0; i < st.length; i++) {
            String k = st[i].getClassName();
            if (k.startsWith("io.github.pixelsuite.") && !k.startsWith("io.github.pixelsuite.Xp")) return i;
        }
        return -1;
    }

    private static String frames(StackTraceElement[] st, int max) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < st.length && i < max; i++) {
            if (i > 0) b.append(" < ");
            b.append(st[i].getClassName()).append('.').append(st[i].getMethodName());
        }
        if (st.length > max) b.append(" < … (").append(st.length - max).append(" more)");
        return b.toString();
    }

    private static boolean dump() {
        long now = SystemClock.uptimeMillis();
        if (sDumpAt != 0 && now - sDumpAt < DUMP_QUIET_MS) return false;
        sDumpAt = now;
        try {
            android.os.Process.sendSignal(android.os.Process.myPid(), android.os.Process.SIGNAL_QUIT);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static String version() {
        try {
            android.content.Context c = Health.app();
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "?";
        }
    }
}
