package io.github.pixelsuite;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Map;
import java.util.TreeMap;

public final class HealthReceiver extends BroadcastReceiver {
    static final String PREFS = "ps_health";
    private static final int MAX_CRASHES = 30;

    private static Runnable sLearn;
    private static void save(SharedPreferences.Editor e) { if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) e.apply(); else e.commit(); }
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE); }

    @Override public void onReceive(Context c, Intent i) {
        try {
            if (!Health.ACTION.equals(i.getAction())) return;
            String from = null;
            try { from = (String) BroadcastReceiver.class.getMethod("getSentFromPackage").invoke(this); } catch (Throwable ignored) { }
            String process = i.getStringExtra("process"), pkg = i.getStringExtra("pkg");
            if (from == null || process == null || pkg == null || process.length() > 120) { dropped(from, process, pkg, "missing sender"); return; }
            if (!from.equals(pkg) || !(process.equals(pkg) || process.startsWith(pkg + ":") || ("android".equals(pkg) && "android".equals(process)))) { dropped(from, process, pkg, "sender doesn't match"); return; }

            final boolean answer = isOrderedBroadcast(); final PendingResult rest = goAsync(); final Context app = c.getApplicationContext(); final Intent report = i;
            Bg.handler().post(new Runnable() { @Override public void run() { try { store(app, report); if (answer) rest.setResultCode(1); } catch (Throwable t) { android.util.Log.w("PixelSuite-health", "Couldn't store a Health report", t); } finally { rest.finish(); } Bg.handler().removeCallbacks(sLearn); sLearn = new Runnable() { @Override public void run() { HealthPage.learn(app); AutoFast.compile(app); } }; Bg.handler().postDelayed(sLearn, 5000); } });
        } catch (Throwable t) { android.util.Log.w("PixelSuite-health", "Couldn't store a Health report", t); }
    }

    static void store(Context c, Intent i) {
            String process = i.getStringExtra("process"), pkg = i.getStringExtra("pkg");
            if (process == null || pkg == null) return;
            String vname = clean(i.getStringExtra("vname"), 60), build = clean(i.getStringExtra("build"), 60);
            SharedPreferences.Editor e = prefs(c).edit();
            ArrayList<String> rows = i.getStringArrayListExtra("rows");
            if (rows != null) {
                StringBuilder b = new StringBuilder();
                b.append(pkg).append('|').append(i.getLongExtra("version", 0)).append('|').append(vname).append('|').append(build).append('|').append(System.currentTimeMillis());
                int n = 0;
                for (String r : rows) { if (n++ >= 400) break; b.append('\n').append(clean(r, 7000)); }
                e.putString("p:" + process, b.toString());
                keepChecks(c, e, process, rows);
            }
            ArrayList<String> traces = i.getStringArrayListExtra("traces");
            if (traces != null && !traces.isEmpty()) {
                String had = prefs(c).getString("t:" + process, "");
                ArrayList<String> lines = new ArrayList<String>();
                if (had.length() > 0) for (String l : had.split("\n")) lines.add(l);
                for (String t : traces) lines.add(clean(t, 1600));
                int first = Math.max(0, lines.size() - 500);
                StringBuilder b = new StringBuilder();
                for (int k = first; k < lines.size(); k++) b.append(k > first ? "\n" : "").append(lines.get(k));
                e.putString("t:" + process, b.toString());
            }
            ArrayList<String> crashes = i.getStringArrayListExtra("crashes");
            if (crashes != null) for (String cr : crashes) saveCrash(c, e, process, pkg, vname, cr);
            save(e);
            if (crashes != null) trim(c);
    }

    private static void dropped(String from, String process, String pkg, String why) {
        try { android.util.Log.w("PixelSuite-health", "Health report dropped (" + why + "): from=" + from + " process=" + process + " pkg=" + pkg); } catch (Throwable ignored) { }
    }

    static void keepChecks(Context c, SharedPreferences.Editor e, String process, ArrayList<String> rows) {
        try {
            java.util.LinkedHashMap<String, String[]> kept = new java.util.LinkedHashMap<String, String[]>();
            String had = prefs(c).getString("k:" + process, "");
            if (had.length() > 0) for (String l : had.split("\n")) { String[] p = l.split("\t", 6); if (p.length == 6) kept.put(p[0] + "\t" + p[1], p); }
            boolean changed = false;
            for (String r : rows) {
                String[] p = clean(r, 7000).split("\t", 5);
                if (p.length == 3 && "S".equals(p[0])) { if (kept.remove(p[1] + "\t" + p[2]) != null) changed = true; continue; }
                if (p.length < 5 || !"E".equals(p[0]) || !p[4].startsWith("check: ")) continue;
                String rest = p[4].substring(7); int at = rest.indexOf(": ");
                String key = at > 0 ? rest.substring(0, at) : rest;
                String[] old = kept.get(p[1] + "\t" + key);
                long last; int n; try { last = Long.parseLong(p[3]); n = Integer.parseInt(p[2]); } catch (Throwable t) { continue; }

                if (old == null) { kept.put(p[1] + "\t" + key, new String[]{p[1], key, String.valueOf(n), p[3], p[2], p[4]}); changed = true; continue; }
                long oldLast = 0; int total = 0, seen = 0; try { oldLast = Long.parseLong(old[3]); total = Integer.parseInt(old[2]); seen = Integer.parseInt(old[4]); } catch (Throwable ignored) { }
                if (last <= oldLast) continue;
                int add = n > seen ? n - seen : n;
                old[2] = String.valueOf(total + add); old[3] = p[3]; old[4] = p[2]; old[5] = p[4]; changed = true;
            }
            if (!changed) return;
            ArrayList<String[]> all = new ArrayList<String[]>(kept.values());
            StringBuilder b = new StringBuilder();
            for (int i = Math.max(0, all.size() - 40); i < all.size(); i++) { String[] p = all.get(i); b.append(b.length() > 0 ? "\n" : "").append(p[0]).append('\t').append(p[1]).append('\t').append(p[2]).append('\t').append(p[3]).append('\t').append(p[4]).append('\t').append(p[5]); }
            e.putString("k:" + process, b.toString());
        } catch (Throwable ignored) { }
    }

    static void saveCrash(Context c, SharedPreferences.Editor e, String process, String pkg, String vname, String line) {
        String[] p = line.split("\t", 4);
        if (p.length < 4) return;
        long t; try { t = Long.parseLong(p[1]); } catch (Throwable x) { t = System.currentTimeMillis(); }
        String text = p[3].length() > 8000 ? p[3].substring(0, 8000) : p[3];
        e.putString("c:" + t + ":" + process, pkg + "|" + vname + "|" + clean(p[0], 80) + "|" + clean(p[2], 80) + "\n" + text);
    }

    static void saveOwnCrash(Context c, String line) {
        try {
            String vname = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
            SharedPreferences.Editor e = prefs(c).edit();
            saveCrash(c, e, c.getPackageName(), c.getPackageName(), vname == null ? "" : vname, line);
            e.commit();
            trim(c);
        } catch (Throwable ignored) { }
    }

    private static void trim(Context c) {
        TreeMap<String, String> all = new TreeMap<String, String>();
        for (Map.Entry<String, ?> x : prefs(c).getAll().entrySet()) if (x.getKey().startsWith("c:")) all.put(x.getKey(), "");
        if (all.size() <= MAX_CRASHES) return;
        ArrayList<Long> times = new ArrayList<Long>();
        SharedPreferences.Editor e = prefs(c).edit();
        java.util.List<String> keys = new ArrayList<String>(all.keySet());
        java.util.Collections.sort(keys, new java.util.Comparator<String>() { @Override public int compare(String a, String b) { return Long.compare(time(a), time(b)); } });
        for (int k = 0; k < keys.size() - MAX_CRASHES; k++) e.remove(keys.get(k));
        save(e);
    }

    static long time(String key) { try { return Long.parseLong(key.split(":")[1]); } catch (Throwable t) { return 0; } }

    private static String clean(String s, int max) {
        if (s == null) return "";
        s = s.replace('\n', '\u001f').replace('\r', ' ');
        return s.length() > max ? s.substring(0, max) : s;
    }

    static Map<String, String> all(Context c) {
        TreeMap<String, String> out = new TreeMap<String, String>();
        for (Map.Entry<String, ?> e : prefs(c).getAll().entrySet()) if (e.getValue() instanceof String) out.put(e.getKey(), (String) e.getValue());
        return out;
    }

    public static final class Dump extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            try {
                String r = HealthPage.report(c);

                try { java.io.File d = new java.io.File(c.getCacheDir(), "reports"); d.mkdirs(); java.io.FileOutputStream o = new java.io.FileOutputStream(new java.io.File(d, "health-dump.txt")); o.write(r.getBytes("UTF-8")); o.close(); } catch (Throwable ignored) { }
                android.util.Log.w("PixelSuite-health", "FILE " + new java.io.File(new java.io.File(c.getCacheDir(), "reports"), "health-dump.txt").getAbsolutePath());
                android.util.Log.w("PixelSuite-health", "BEGIN");
                for (String line : r.split("\n")) {
                    for (int k = 0; k < line.length() || k == 0; k += 3000) android.util.Log.w("PixelSuite-health", "| " + line.substring(k, Math.min(line.length(), k + 3000)));
                }
                android.util.Log.w("PixelSuite-health", "END");
            } catch (Throwable ignored) { }
        }
    }

    public static final class Mark extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            try { HealthPage.markGood(c); android.util.Log.w("PixelSuite-health", "marked as good"); } catch (Throwable ignored) { }
        }
    }
}
