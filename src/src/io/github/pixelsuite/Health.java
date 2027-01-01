package io.github.pixelsuite;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

final class Health {
    private Health() {}

    static final String ACTION = "io.github.pixelsuite.HEALTH";
    static final String APP = "io.github.roviandev.pixelsuite", RECEIVER = "io.github.pixelsuite.HealthReceiver";
    private static final int MAX_MISS = 150, MAX_ERR = 40, KIT = 800;
    private static final Object LOCK = new Object();
    private static final Map<String, String> sMiss = new LinkedHashMap<String, String>();
    private static final Map<String, int[]> sPlaced = new LinkedHashMap<String, int[]>();
    private static final Map<String, Object[]> sErr = new LinkedHashMap<String, Object[]>();
    private static final ArrayList<String> sTrace = new ArrayList<String>();
    private static final int MAX_TRACE = 300;

    static void trace(String feature, String text) {
        try { android.util.Log.w("PixelSuite", feature + ": " + text); } catch (Throwable ignored) { }
        try {
            synchronized (LOCK) {
                if (sTrace.size() >= MAX_TRACE) sTrace.remove(0);
                sTrace.add(System.currentTimeMillis() + "\t" + feature + "\t" + (text.length() > 1500 ? text.substring(0, 1500) : text).replace('\n', ' '));
            }
            kick(); soon();
        } catch (Throwable ignored) { }
    }
    private static boolean sDirty, sStarted, sQueued, sWatching;
    private static Handler sMain;

    private static final int MAX_HANDLED = 24;
    private static int sHandled, sCaughtN;
    private static long sCaughtAt;

    static void problem(String feature, String key, String text) {
        try {
            if (feature == null || key == null) return;
            String t = text == null ? "" : text.length() > 900 ? text.substring(0, 900) : text;
            int n;
            synchronized (LOCK) {
                String k = feature + "|check|" + key; sSolved.remove(feature + "\t" + key);
                Object[] e = sErr.get(k);
                if (e == null) { if (sErr.size() >= MAX_ERR + MAX_HANDLED) return; sErr.put(k, e = new Object[]{feature, 0, 0L, ""}); }
                e[1] = n = (Integer) e[1] + 1; e[2] = System.currentTimeMillis(); e[3] = "check: " + key + ": " + t;
                sDirty = true;
            }
            if (n == 1 || n % 20 == 0) trace(feature, "CHECK FAILED (" + n + ") " + key + ": " + t);
            else { kick(); soon(); }
        } catch (Throwable ignored) { }
    }

    static void solved(String feature, String key) {
        synchronized (LOCK) { boolean had = sErr.remove(feature + "|check|" + key) != null; if (!sSolved.add(feature + "\t" + key) && !had) return; sDirty = true; }
        kick(); soon();
    }
    private static final java.util.LinkedHashSet<String> sSolved = new java.util.LinkedHashSet<String>();

    static void caught(Throwable t) {
        try {
            if (t == null) return;
            long now = android.os.SystemClock.uptimeMillis();
            synchronized (LOCK) {
                if (now - sCaughtAt > 1000) { sCaughtAt = now; sCaughtN = 0; }
                if (++sCaughtN > 12) return;
            }

            Throwable r = root(t); String msg = String.valueOf(t.getMessage());
            if (r instanceof ClassNotFoundException || msg.startsWith("class not found: ") || String.valueOf(r.getMessage()).startsWith("class not found: ")) return;
            String f = feature(t.getStackTrace()); if (f == null) f = feature();
            String key = f + "|handled|" + signature(t);
            boolean first = false;
            synchronized (LOCK) {
                Object[] e = sErr.get(key);
                if (e == null) {
                    if (sHandled >= MAX_HANDLED) return;
                    sHandled++; first = true;
                    sErr.put(key, e = new Object[]{f, 0, 0L, "handled: " + describe(t, 8)});
                }
                e[1] = (Integer) e[1] + 1; e[2] = System.currentTimeMillis();
                sDirty = true;
            }
            if (first) { try { android.util.Log.w("PixelSuite", f + ": handled " + t); } catch (Throwable ignored) { } kick(); soon(); }
        } catch (Throwable ignored) { }
    }

    static void placed() {
        String f = feature();
        synchronized (LOCK) { int[] n = sPlaced.get(f); if (n == null) sPlaced.put(f, n = new int[1]); n[0]++; sDirty = true; }
        kick();
    }

    static void miss(Class<?> clazz, String name) {
        String target = (clazz == null ? "(class not found)" : clazz.getName()) + "#" + name;
        String f = feature();
        synchronized (LOCK) {
            if (sMiss.size() >= MAX_MISS) return;
            String k = f + "\t" + target;
            if (sMiss.containsKey(k)) return;
            sMiss.put(k, clazz == null ? "" : methods(clazz, name));
            sDirty = true;
        }
        kick();
    }

    static void unsupported(String what) {
        String f = feature();
        synchronized (LOCK) {
            if (sMiss.size() >= MAX_MISS) return;
            String k = f + "\t" + what.replace('\t', ' ').replace('\n', ' ');
            if (sMiss.containsKey(k)) return;
            sMiss.put(k, "");
            sDirty = true;
        }
        kick();
    }

    static void fail(Throwable t) {
        String f = feature(t.getStackTrace());
        if (f == null) f = feature();

        Throwable r = root(t);
        String m = String.valueOf(t.getMessage());
        String cls = null;
        if (m.startsWith("class not found: ")) cls = m.substring("class not found: ".length()).trim();
        else if (r instanceof ClassNotFoundException) cls = String.valueOf(r.getMessage()).trim();
        if (cls != null && cls.length() > 0 && cls.length() < 200) {
            synchronized (LOCK) {
                String k = f + "\t" + cls + " (class not found)";
                if (sMiss.size() < MAX_MISS && !sMiss.containsKey(k)) { sMiss.put(k, ""); sDirty = true; }
            }
            kick();
            return;
        }
        record(f, "setup", t);
    }

    static void error(Object callback, Throwable t) {
        String f = callback == null ? null : name(callback.getClass().getName());
        record(f == null ? "?" : f, "error", t);
    }

    private static void record(String feature, String kind, Throwable t) {
        String key = feature + "|" + kind + "|" + signature(t);
        synchronized (LOCK) {
            Object[] e = sErr.get(key);
            if (e == null) { if (sErr.size() >= MAX_ERR + MAX_HANDLED) return; sErr.put(key, e = new Object[]{feature, 0, 0L, kind + ": " + describe(t, 14)}); }
            e[1] = (Integer) e[1] + 1; e[2] = System.currentTimeMillis();
            sDirty = true;
        }
        kick(); soon();
    }

    static void watchCrashes() {
        synchronized (LOCK) { if (sWatching) return; sWatching = true; }
        try {
            final Thread.UncaughtExceptionHandler before = Thread.getDefaultUncaughtExceptionHandler();
            Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
                @Override public void uncaughtException(Thread th, Throwable t) {
                    try {
                        if (ours(t)) {
                            String f = feature(root(t).getStackTrace()); if (f == null) f = feature(t.getStackTrace());
                            String line = (f == null ? "?" : f) + "\t" + System.currentTimeMillis() + "\t" + th.getName() + "\t" + describe(t, 30);
                            Context c = app();
                            if (c != null && APP.equals(c.getPackageName())) HealthReceiver.saveOwnCrash(c, line);
                            else if (c != null) {
                                try { FileOutputStream o = new FileOutputStream(new File(c.getFilesDir(), "pixelsuite-crash.txt"), true); o.write((line.replace('\n', '\u001f') + "\n").getBytes("UTF-8")); o.close(); } catch (Throwable ignored) { }
                            }
                            synchronized (LOCK) { sCrashNow = line; sDirty = true; }
                            send();
                        }
                    } catch (Throwable ignored) { }
                    if (before != null) before.uncaughtException(th, t);
                }
            });
        } catch (Throwable ignored) { }
        kick();
    }
    private static String sCrashNow;

    private static boolean ours(Throwable t) {
        for (Throwable x = t; x != null; x = x.getCause()) for (StackTraceElement e : x.getStackTrace()) if (e.getClassName().startsWith("io.github.pixelsuite.")) return true;
        return false;
    }

    private static Throwable root(Throwable t) { while (t.getCause() != null && t.getCause() != t) t = t.getCause(); return t; }

    private static String signature(Throwable t) {
        Throwable r = root(t);
        StringBuilder b = new StringBuilder(r.getClass().getName());
        int n = 0;
        for (StackTraceElement e : r.getStackTrace()) if (e.getClassName().startsWith("io.github.pixelsuite.")) { b.append('@').append(e.getClassName()).append(':').append(e.getLineNumber()); if (++n >= 2) break; }
        return b.toString();
    }

    static String describe(Throwable t, int lines) {
        StringBuilder b = new StringBuilder();
        int depth = 0;
        for (Throwable x = t; x != null && depth < 4; x = x.getCause(), depth++) {
            if (depth > 0) b.append("\nCaused by: ");
            b.append(x.getClass().getName());
            String m = clean(x.getMessage());
            if (m.length() > 0) b.append(": ").append(m);
            int n = 0;
            for (StackTraceElement e : x.getStackTrace()) {
                boolean mine = e.getClassName().startsWith("io.github.pixelsuite.");
                if (n >= lines && !mine) continue;
                b.append("\n  at ").append(e.getClassName()).append('.').append(e.getMethodName()).append(':').append(e.getLineNumber());
                n++;
                if (n > lines + 20) break;
            }
            if (x.getCause() == x) break;
        }
        return b.length() > 6000 ? b.substring(0, 6000) : b.toString();
    }

    static String cleanLine(String s) {
        if (s == null) return "";
        String c = s.length() > 600 ? s.substring(0, 600) : s;
        return c.replaceAll("[\\w.+-]+@[\\w-]+\\.[\\w.]+", "<email>")
                .replaceAll("(?i)\\b(https?|content|file)://\\S+", "<link>")
                .replaceAll("/(storage|sdcard|data/media)/\\S+", "/<path>")
                .replaceAll("(?<![\\d:.T-])\\+?\\d(?:[ ()]?\\d|-(?!\\d{2}T)\\d){7,}(?![\\d:])", "<number>");
    }

    static String clean(String s) {
        if (s == null) return "";
        s = s.replaceAll("[\\w.+-]+@[\\w-]+\\.[\\w.]+", "<email>")
             .replaceAll("(?i)\\b(https?|content|file)://\\S+", "<link>")
             .replaceAll("/(storage|sdcard|data/media)/\\S+", "/<path>")
             .replaceAll("\\+?\\d[\\d ()-]{5,}\\d", "<number>");
        return s.length() > 240 ? s.substring(0, 240) + "…" : s;
    }

    private static String feature() { String now = PixelKit.sNow.get(); if (now != null) return now; String f = feature(new Throwable().getStackTrace()); return f == null ? "?" : f; }

    private static String feature(StackTraceElement[] st) {
        for (StackTraceElement e : st) { String n = name(e.getClassName()); if (n != null) return n; }
        return null;
    }

    private static String name(String c) {
        if (!c.startsWith("io.github.pixelsuite.")) return null;
        c = c.substring("io.github.pixelsuite.".length());
        int d = c.indexOf('$'); if (d > 0) c = c.substring(0, d);
        if (c.equals("Health") || c.equals("Xp") || c.equals("Safe") || c.equals("Module")) return null;
        return c;
    }

    private static String methods(Class<?> c, String wanted) {
        try {
            ArrayList<String> near = new ArrayList<String>(), rest = new ArrayList<String>();
            String w = wanted.toLowerCase();
            for (Method m : c.getDeclaredMethods()) {
                StringBuilder b = new StringBuilder(m.getName()).append('(');
                Class<?>[] p = m.getParameterTypes();
                for (int i = 0; i < p.length; i++) { if (i > 0) b.append(','); b.append(p[i].getSimpleName()); }
                b.append(')');
                String n = m.getName().toLowerCase();
                boolean close = n.contains(w) || w.contains(n) || (w.length() > 4 && n.length() > 4 && n.regionMatches(0, w, 0, 4));
                (close ? near : rest).add(b.toString());
            }
            StringBuilder out = new StringBuilder();
            int n = 0;
            for (String s : near) { if (n++ >= 30) break; out.append(out.length() > 0 ? " " : "").append(s); }
            for (String s : rest) { if (n++ >= 30) break; out.append(out.length() > 0 ? " " : "").append(s); }
            return out.length() > KIT ? out.substring(0, KIT) : out.toString();
        } catch (Throwable t) { return ""; }
    }

    private static Handler main() { if (sMain == null) sMain = new Handler(Looper.getMainLooper()); return sMain; }

    private static void kick() {
        synchronized (LOCK) { if (sStarted) return; sStarted = true; }
        try {
            for (long d : new long[] {6000, 30000, 120000}) main().postDelayed(new Runnable() { @Override public void run() { send(); } }, d);
            main().postDelayed(new Runnable() { @Override public void run() { pendingCrashes(); } }, 8000);
        } catch (Throwable ignored) { }
    }

    private static void soon() {
        synchronized (LOCK) { if (sQueued) return; sQueued = true; }
        try { main().postDelayed(new Runnable() { @Override public void run() { synchronized (LOCK) { sQueued = false; } send(); } }, 10000); } catch (Throwable ignored) { }
    }

    private static void pendingCrashes() {
        try {
            Context c = app();
            if (c == null || APP.equals(c.getPackageName())) return;
            File f = new File(c.getFilesDir(), "pixelsuite-crash.txt");
            if (!f.exists()) return;
            byte[] b = new byte[(int) Math.min(f.length(), 64000)];
            FileInputStream in = new FileInputStream(f); int n = in.read(b); in.close();
            String text = new String(b, 0, Math.max(0, n), "UTF-8");
            ArrayList<String> crashes = new ArrayList<String>();
            for (String l : text.split("\n")) if (l.length() > 0) crashes.add(l.replace('\u001f', '\n'));
            if (crash(c, crashes)) f.delete();
        } catch (Throwable ignored) { }
    }

    static Context app() {
        try {
            Class<?> at = Class.forName("android.app.ActivityThread");
            Context c = (Context) at.getMethod("currentApplication").invoke(null);
            if (c == null) { Object thread = at.getMethod("currentActivityThread").invoke(null); c = (Context) at.getMethod("getSystemContext").invoke(thread); }
            return c;
        } catch (Throwable t) { return null; }
    }

    private static String process(Context c) {
        if ("android".equals(c.getPackageName())) return "android";
        try { return (String) Class.forName("android.app.ActivityThread").getMethod("currentProcessName").invoke(null); } catch (Throwable t) { return c.getPackageName(); }
    }

    private static boolean crash(Context c, ArrayList<String> crashes) {
        try {
            Intent i = base(c).putStringArrayListExtra("crashes", crashes);
            deliver(c, i);
            return true;
        } catch (Throwable t) { return false; }
    }

    private static Intent base(Context c) {
        long version = 0;
        try { version = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode; } catch (Throwable ignored) { }
        String vname = "";
        try { vname = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (Throwable ignored) { }
        return new Intent(ACTION).setComponent(new ComponentName(APP, RECEIVER)).addFlags(0x20  )
                .putExtra("process", process(c)).putExtra("pkg", c.getPackageName()).putExtra("version", version).putExtra("vname", vname == null ? "" : vname)
                .putExtra("build", Build.ID);
    }

    private static void deliver(Context c, Intent i) throws Throwable {
        try {
            Class<?> bo = Class.forName("android.app.BroadcastOptions");
            Object o = bo.getMethod("makeBasic").invoke(null);
            bo.getMethod("setShareIdentityEnabled", boolean.class).invoke(o, true);
            Context.class.getMethod("sendBroadcast", Intent.class, String.class, android.os.Bundle.class).invoke(c, i, null, bo.getMethod("toBundle").invoke(o));
        } catch (Throwable t) { c.sendBroadcast(i); }
    }

    private static int sUnanswered;
    private static boolean sGaveUp, sRetryQueued, sWaitingStart;

    private static void retry() {
        long wait;
        synchronized (LOCK) {
            if (sRetryQueued) return;
            if (sUnanswered >= 9) {
                if (!sGaveUp) { sGaveUp = true; try { android.util.Log.w("PixelSuite", "Health: Pixel Suite didn't answer 9 reports; waiting for the next change"); } catch (Throwable ignored) { } }
                return;
            }
            wait = Math.min(600000L, 20000L << Math.min(5, sUnanswered++));
            sRetryQueued = true;
        }
        try { main().postDelayed(new Runnable() { @Override public void run() { synchronized (LOCK) { sRetryQueued = false; } send(); } }, wait); }
        catch (Throwable ignored) { synchronized (LOCK) { sRetryQueued = false; } }
    }

    private static void afterStart() {
        synchronized (LOCK) { if (sWaitingStart) return; sWaitingStart = true; }
        try { main().postDelayed(new Runnable() { @Override public void run() { synchronized (LOCK) { sWaitingStart = false; } send(); } }, 15000); }
        catch (Throwable ignored) { synchronized (LOCK) { sWaitingStart = false; } }
    }

    private static boolean started(Context c) {
        if (!"android".equals(c.getPackageName())) return true;
        try { return "1".equals(Class.forName("android.os.SystemProperties").getMethod("get", String.class).invoke(null, "sys.boot_completed")); }
        catch (Throwable t) { return true; }
    }

    private static void deliverAnswered(Context c, Intent i, final boolean rows, final ArrayList<String> traces, final String crash) throws Throwable {
        if (APP.equals(c.getPackageName())) { HealthReceiver.store(c, i); return; }
        android.os.Bundle options = null;
        try {
            Class<?> bo = Class.forName("android.app.BroadcastOptions");
            Object o = bo.getMethod("makeBasic").invoke(null);
            bo.getMethod("setShareIdentityEnabled", boolean.class).invoke(o, true);
            options = (android.os.Bundle) bo.getMethod("toBundle").invoke(o);
        } catch (Throwable ignored) { }
        android.content.BroadcastReceiver answer = new android.content.BroadcastReceiver() {
            @Override public void onReceive(Context x, Intent r) {
                if (getResultCode() == 1) { synchronized (LOCK) { sUnanswered = 0; sGaveUp = false; } return; }
                synchronized (LOCK) {
                    if (rows) sDirty = true;
                    if (crash != null && sCrashNow == null) sCrashNow = crash;
                    if (traces != null) { sTrace.addAll(0, traces); while (sTrace.size() > MAX_TRACE) sTrace.remove(0); }
                }
                retry();
            }
        };
        Method ordered;
        try {
            ordered = Context.class.getMethod("sendOrderedBroadcast", Intent.class, String.class, android.os.Bundle.class,
                    android.content.BroadcastReceiver.class, Handler.class, int.class, String.class, android.os.Bundle.class);
        } catch (NoSuchMethodException e) { deliver(c, i); return; }
        ordered.invoke(c, i, null, options, answer, main(), 0, null, null);
    }

    private static void send() {
        try {
            Context c = app();
            if (c == null) return;
            if (!started(c)) { afterStart(); return; }
            ArrayList<String> rows = new ArrayList<String>(); String crashNow;
            ArrayList<String> traces = null;
            synchronized (LOCK) {
                if (!sTrace.isEmpty()) { traces = new ArrayList<String>(sTrace); sTrace.clear(); }
                if (!sDirty && traces == null) return;
                if (!sDirty) {
                    Intent ti = base(c).putStringArrayListExtra("traces", traces);
                    final ArrayList<String> back = traces;
                    try { deliverAnswered(c, ti, false, back, null); } catch (Throwable t) { sTrace.addAll(0, back); retry(); }
                    return;
                }
                sDirty = false; crashNow = sCrashNow; sCrashNow = null;
                for (Map.Entry<String, int[]> e : sPlaced.entrySet()) { rows.add("O\t" + e.getKey() + "\t" + e.getValue()[0]); }
                for (Map.Entry<String, String> e : sMiss.entrySet()) rows.add("M\t" + e.getKey() + "\t" + e.getValue());
                for (String e : sSolved) rows.add("S\t" + e);
                for (Object[] e : sErr.values()) rows.add("E\t" + e[0] + "\t" + e[1] + "\t" + e[2] + "\t" + ((String) e[3]).replace('\n', '\u001f'));
            }
            Intent i = base(c).putStringArrayListExtra("rows", rows);
            if (traces != null) i.putStringArrayListExtra("traces", traces);
            if (crashNow != null) { ArrayList<String> cr = new ArrayList<String>(); cr.add(crashNow); i.putStringArrayListExtra("crashes", cr); }
            deliverAnswered(c, i, true, traces, crashNow);
        } catch (Throwable ignored) { synchronized (LOCK) { sDirty = true; } retry(); }
    }
}
