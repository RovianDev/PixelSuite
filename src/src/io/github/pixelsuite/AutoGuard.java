package io.github.pixelsuite;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.List;

final class AutoGuard {
    private AutoGuard() {}
    static final String HEALTH = "AutoGuard"; private static final String TAG = "AutoGuard";
    private static final Handler MAIN = new Handler(Looper.getMainLooper()); private static final java.util.concurrent.ConcurrentHashMap<String, Boolean> sRan = new java.util.concurrent.ConcurrentHashMap<String, Boolean>(); private static boolean sBar;

    static void ran(String what) { sRan.put(what, true); }

    static void crashes(final Context c, final String app, final String process) {
        try {
            Object am = c.getSystemService(Context.ACTIVITY_SERVICE); List<?> all = (List<?>) am.getClass().getMethod("getHistoricalProcessExitReasons", String.class, int.class, int.class).invoke(am, null, 0, 16);
            SharedPreferences kept = c.getSharedPreferences("suite_guard", Context.MODE_PRIVATE); long seen = kept.getLong("seen|" + process, 0), newest = seen; Object worst = null; int n = 0;
            for (Object x : all) {
                if (!process.equals(x.getClass().getMethod("getProcessName").invoke(x))) continue; long at = (Long) x.getClass().getMethod("getTimestamp").invoke(x); if (at <= seen) break; newest = Math.max(newest, at); int why = (Integer) x.getClass().getMethod("getReason").invoke(x);
                if (why != 4 && why != 5 && why != 6) continue; n++; if (worst == null) worst = x;
            }
            if (newest != seen) kept.edit().putLong("seen|" + process, newest).apply(); if (seen == 0) return;
            if (worst == null) { Health.solved(HEALTH, "Crash"); return; }
            int why = (Integer) worst.getClass().getMethod("getReason").invoke(worst); String text = String.valueOf(worst.getClass().getMethod("getDescription").invoke(worst)), line = trace(worst); boolean ours = line.contains("pixelsuite") || text.contains("pixelsuite");
            Health.problem(HEALTH, "Crash", app + (why == 6 ? " hung" : " crashed") + (n > 1 ? " " + n + " times" : "") + (ours ? ", in a part of this app" : "") + ": " + text + (line.isEmpty() ? "" : " | " + line));
        } catch (Throwable t) { Log.w(TAG, "crashes: " + t); }
    }
    private static String trace(Object exit) {
        StringBuilder out = new StringBuilder();
        try (InputStream in = (InputStream) exit.getClass().getMethod("getTraceInputStream").invoke(exit)) { if (in == null) return ""; BufferedReader r = new BufferedReader(new InputStreamReader(in)); boolean main = false; int lines = 0; for (String l; (l = r.readLine()) != null && lines < 6; ) { if (l.startsWith("\"main\"")) { main = true; continue; } if (main && l.trim().startsWith("at ")) { out.append(lines++ == 0 ? "" : " < ").append(l.trim().substring(3)); } else if (main && l.isEmpty()) break; } } catch (Throwable ignored) { }
        return out.toString();
    }

    static void start(final Context c) {
        updated(c);
        try { if (Xp.hookAllMethods(android.app.Service.class, "attach", new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { if (p.thisObject.getClass().getName().endsWith(".LauncherCarAppService")) list(c); } }).isEmpty()) throw new IllegalStateException("services start another way"); }
        catch (Throwable t) { Health.problem(HEALTH, "List", "The car's app list isn't watched: " + t); }
    }

    static void car(final Context c) {
        if (sBar) return; sBar = true;
        MAIN.postDelayed(() -> {
            boolean any = PixelKit.value(AutoAny.KEY) != 0; StringBuilder silent = new StringBuilder();
            for (String[] part : new String[][]{{any ? "Apps" : null, "your phone's apps in the list"}, {AutoPins.wanted() ? "Pins" : null, "your pinned apps"}}) if (part[0] != null && !sRan.containsKey(part[0])) silent.append(silent.length() == 0 ? "" : ", ").append(part[1]);
            if (silent.length() == 0) { Health.solved(HEALTH, "Silent"); fine(c); } else Health.problem(HEALTH, "Silent", "With a car connected, these never ran: " + silent + ". Android Auto was " + version(c) + ", the last one where all of it worked was " + c.getSharedPreferences("suite_guard", Context.MODE_PRIVATE).getString("fine", "none yet"));
        }, 30000);
    }

    static void list(final Context c) { MAIN.postDelayed(() -> { if (PixelKit.value(AutoAny.KEY) == 0) return; if (sRan.containsKey("List")) Health.solved(HEALTH, "List"); else Health.problem(HEALTH, "List", "The car's app list opened, but its tabs weren't put in your order. Android Auto is " + version(c)); }, 4000); }

    private static void updated(final Context c) {
        try {
            String now = version(c), fine = c.getSharedPreferences("suite_guard", Context.MODE_PRIVATE).getString("fine", null), let = android.provider.Settings.Secure.getString(c.getContentResolver(), StoreBackup.ALLOW_KEY); if (fine == null || now.equals(fine)) { Health.solved(HEALTH, "Version"); return; }
            if (let != null && let.startsWith(c.getPackageName() + ":") || !StoreBlocker.blocked(c.getContentResolver()).contains(c.getPackageName())) return;
            Health.problem(HEALTH, "Version", "Android Auto was updated from " + fine + " to " + now + ", although its updates are blocked. This goes away once everything has run with it in your car");
        } catch (Throwable t) { Log.w(TAG, "version: " + t); }
    }
    private static void fine(Context c) { Health.solved(HEALTH, "Version"); SharedPreferences s = c.getSharedPreferences("suite_guard", Context.MODE_PRIVATE); String now = version(c); if (!now.equals(s.getString("fine", null))) s.edit().putString("fine", now).apply(); }
    private static String version(Context c) { try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (Throwable t) { return "?"; } }
}
