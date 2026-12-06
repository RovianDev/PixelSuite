package io.github.pixelsuite;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

final class StoreUpdates {
    private StoreUpdates() {}

    static final class Available {
        final long code; final String name;
        Available(long code, String name) { this.code = code; this.name = name; }
    }

    private static final String DB = "/data/data/" + StoreBlocker.PLAY + "/databases/localappstate.db";

    static Map<String, Available> read(Context c, Collection<String> packages) {
        Map<String, Available> out = new HashMap<String, Available>();
        if (packages.isEmpty()) return out;
        File dir = new File(c.getCacheDir(), "ps-play");
        String d = dir.getAbsolutePath();

        int rows = 0, parsed = 0;
        try {
            if (!copy(dir)) { Health.problem("StoreUpdates", "update list not read", "Play Store's list of available updates couldn't be copied (" + copied + ")"); return out; }
            SQLiteDatabase db = SQLiteDatabase.openDatabase(d + "/s.db", null, SQLiteDatabase.OPEN_READWRITE);
            try {
                StringBuilder q = new StringBuilder();
                String[] args = new String[packages.size()];
                int i = 0;
                for (String p : packages) { q.append(i == 0 ? "?" : ",?"); args[i++] = p; }
                Cursor cur = db.rawQuery("SELECT package_name, app_details FROM appstate WHERE package_name IN (" + q + ")", args);
                try {
                    while (cur.moveToNext()) {
                        rows++;
                        byte[] b = cur.isNull(1) ? null : cur.getBlob(1);
                        Available a = b == null ? null : details(b);
                        if (a != null) { parsed++; out.put(cur.getString(0), a); }
                    }
                } finally { cur.close(); }
            } finally { db.close(); }
            StringBuilder some = new StringBuilder(); int n = 0;
            for (Map.Entry<String, Available> e : out.entrySet()) {
                if (n++ >= 6) break;
                long have = -1; try { have = ((Number) android.content.pm.PackageInfo.class.getMethod("getLongVersionCode").invoke(c.getPackageManager().getPackageInfo(e.getKey(), 0))).longValue(); } catch (Throwable gone) { }
                some.append(' ').append(e.getKey()).append(" installed ").append(have).append(" Play ").append(e.getValue().code).append(e.getValue().name == null ? "" : " (" + e.getValue().name + ")").append(';');
            }
            Health.trace("StoreUpdates", "updates: copied " + copied + "; asked for " + packages.size() + " apps, Play has " + rows + " of them, version read for " + parsed + ";" + some);
            if (rows == 0) Health.problem("StoreUpdates", "update list not read", "Play Store's list has none of the " + packages.size() + " protected apps (copied " + copied + ")");
            else if (parsed == 0) Health.problem("StoreUpdates", "update list not read", "Play Store's list has " + rows + " protected apps but no version could be read from any of them");
        } catch (Throwable t) {
            Health.problem("StoreUpdates", "update list not read", "Play Store's list of available updates couldn't be opened: " + t);
            Health.caught(t);
        } finally {
            File[] left = dir.listFiles();
            if (left != null) for (File f : left) f.delete();
            dir.delete();
        }
        return out;
    }

    private static String copied = "nothing";

    private static final String[][] WAYS = {
        {"mirror", "cat '/data_mirror/data_ce/null/0/" + StoreBlocker.PLAY + "/databases/localappstate.db%s'"},
        {"init view", "nsenter -t 1 -m -- cat '" + DB + "%s'"},
        {"plain", "cat '" + DB + "%s'"},
    };
    private static long pull(String command, File to, StringBuilder error) {
        Process p = null; long n = 0;
        try {
            p = Runtime.getRuntime().exec(new String[]{"su", "-c", command});
            java.io.InputStream in = p.getInputStream();
            java.io.FileOutputStream o = new java.io.FileOutputStream(to);
            try { byte[] buf = new byte[1 << 16]; for (int k; (k = in.read(buf)) > 0; ) { o.write(buf, 0, k); n += k; } } finally { o.close(); }
            try { java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(p.getErrorStream())); String line = r.readLine(); if (line != null && error.length() < 300) error.append(line.trim()).append("; "); } catch (Throwable unread) { }
            p.waitFor(15, java.util.concurrent.TimeUnit.SECONDS);
        } catch (Throwable t) {
            Health.caught(t); if (error.length() < 300) error.append(t).append("; ");
        } finally { if (p != null) p.destroy(); }
        if (n == 0) to.delete();
        return n;
    }
    private static boolean copy(File dir) {
        File[] old = dir.listFiles();
        if (old != null) for (File f : old) f.delete();
        if (!dir.isDirectory() && !dir.mkdirs()) { copied = "no folder"; return false; }
        StringBuilder said = new StringBuilder(), errors = new StringBuilder();
        for (String[] way : WAYS) {
            long n = pull(String.format(way[1], ""), new File(dir, "s.db"), errors);
            said.append(way[0]).append(": db ").append(n).append(" bytes");
            if (n == 0) { said.append("; "); continue; }
            for (String x : new String[]{"-wal", "-shm"}) said.append(' ').append(x.substring(1)).append(' ').append(pull(String.format(way[1], x) + " 2>/dev/null", new File(dir, "s.db" + x), new StringBuilder())).append(" bytes");
            copied = said.toString();
            return true;
        }
        copied = said + "errors: " + errors;
        return false;
    }

    private static Available details(byte[] b) {
        int[] pos = {0};
        while (pos[0] < b.length) {
            long key = varint(b, pos);
            if (key < 0) return null;
            int field = (int) (key >>> 3), type = (int) (key & 7);
            if (field == 17 && type == 2) {
                int len = (int) varint(b, pos);
                if (len < 0 || pos[0] + len > b.length) return null;
                return inner(b, pos[0], pos[0] + len);
            }
            if (!skip(b, pos, type)) return null;
        }
        return null;
    }

    private static Available inner(byte[] b, int from, int to) {
        int[] pos = {from};
        long code = -1;
        String name = null;
        while (pos[0] < to) {
            long key = varint(b, pos);
            if (key < 0) break;
            int field = (int) (key >>> 3), type = (int) (key & 7);
            if (field == 2 && type == 0) { code = varint(b, pos); continue; }
            if (type == 2) {
                int len = (int) varint(b, pos);
                if (len < 0 || pos[0] + len > to) break;
                if (name == null && len > 0 && len <= 40) {
                    String s = new String(b, pos[0], len, StandardCharsets.UTF_8);
                    if (s.matches("\\d+(\\.\\d+){1,4}")) name = s;
                }
                pos[0] += len;
                continue;
            }
            if (!skip(b, pos, type)) break;
        }
        return code > 0 ? new Available(code, name) : null;
    }

    private static long varint(byte[] b, int[] pos) {
        long v = 0;
        for (int shift = 0; shift < 64 && pos[0] < b.length; shift += 7) {
            int x = b[pos[0]++] & 0xff;
            v |= (long) (x & 0x7f) << shift;
            if ((x & 0x80) == 0) return v;
        }
        return -1;
    }

    private static boolean skip(byte[] b, int[] pos, int type) {
        switch (type) {
            case 0: return varint(b, pos) >= 0;
            case 1: pos[0] += 8; return pos[0] <= b.length;
            case 2: { long len = varint(b, pos); if (len < 0 || pos[0] + len > b.length) return false; pos[0] += (int) len; return true; }
            case 5: pos[0] += 4; return pos[0] <= b.length;
            default: return false;
        }
    }
}
