package io.github.pixelsuite;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

final class DexLook {
    private DexLook() {}

    static List<Method> methods(Context c, ClassLoader cl, String... texts) throws Exception {
        ArrayList<Method> out = new ArrayList<Method>();
        for (String m : lines(c, texts).split("\n")) if (!(m = m.trim()).isEmpty() && m.indexOf("#<") < 0) try { out.add(method(cl, m)); } catch (Throwable t) { throw new IllegalStateException("'" + m + "' " + t); }
        return out;
    }

    static Class<?> owner(Context c, ClassLoader cl, String text) throws Exception { for (String m : lines(c, text).split("\n")) if (!(m = m.trim()).isEmpty()) return type(cl, m.substring(0, m.indexOf('#'))); return null; }

    static Class<?> maker(Context c, ClassLoader cl, String text) throws Exception { for (String m : lines(c, text).split("\n")) if (m.contains("#<init>")) return type(cl, m.trim().substring(0, m.trim().indexOf('#'))); return null; }

    private static String mark(PackageInfo p) { return p.getLongVersionCode() + "/" + p.lastUpdateTime + "/" + new java.io.File(p.applicationInfo.sourceDir).length() + "/"; }
    private static String lines(Context c, String... texts) throws Exception {
        PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
        String key = mark(p) + String.join("|", texts);
        SharedPreferences kept = c.getSharedPreferences("suite_dex", Context.MODE_PRIVATE);
        String found = kept.getString(key, null);
        if (found == null) {
            StringBuilder s = new StringBuilder();
            ArrayList<String> files = new ArrayList<String>();
            files.add(p.applicationInfo.sourceDir);
            if (p.applicationInfo.splitSourceDirs != null) files.addAll(java.util.Arrays.asList(p.applicationInfo.splitSourceDirs));
            for (String file : files) {
                ZipFile z = new ZipFile(file);
                try {
                    for (int i = 1; ; i++) {
                        ZipEntry e = z.getEntry(i == 1 ? "classes.dex" : "classes" + i + ".dex");
                        if (e == null) break;
                        InputStream in = z.getInputStream(e);
                        byte[] b = new byte[(int) e.getSize()]; int at = 0;
                        try { for (int n; at < b.length && (n = in.read(b, at, b.length - at)) > 0; ) at += n; } finally { in.close(); }
                        for (String m : new Dex(b).using(texts)) s.append(m).append('\n');
                    }
                } finally { z.close(); }
            }
            found = s.toString().trim();
            SharedPreferences.Editor edit = kept.edit();
            for (String old : kept.getAll().keySet()) if (!old.startsWith(mark(p))) edit.remove(old);
            edit.putString(key, found).apply();
        }
        return found;
    }

    static void prepare(Context c, String... texts) throws Exception {
        PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0); String version = mark(p);
        SharedPreferences kept = c.getSharedPreferences("suite_dex", Context.MODE_PRIVATE); ArrayList<String> open = new ArrayList<String>(); for (String t : texts) if (!kept.contains(version + t)) open.add(t); if (open.isEmpty()) return;
        String[] left = open.toArray(new String[0]); StringBuilder[] out = new StringBuilder[left.length]; for (int i = 0; i < out.length; i++) out[i] = new StringBuilder();
        ZipFile z = new ZipFile(p.applicationInfo.sourceDir);
        try {
            for (int i = 1; ; i++) {
                ZipEntry e = z.getEntry(i == 1 ? "classes.dex" : "classes" + i + ".dex"); if (e == null) break;
                InputStream in = z.getInputStream(e); byte[] b = new byte[(int) e.getSize()]; int at = 0; try { for (int n; at < b.length && (n = in.read(b, at, b.length - at)) > 0; ) at += n; } finally { in.close(); }
                new Dex(b).each(left, out, true);
            }
        } finally { z.close(); }
        SharedPreferences.Editor edit = kept.edit(); for (String old : kept.getAll().keySet()) if (!old.startsWith(version)) edit.remove(old); for (int i = 0; i < left.length; i++) edit.putString(version + left[i], once(out[i].toString())); edit.apply();
    }

    private static String once(String lines) { return String.join("\n", new java.util.LinkedHashSet<String>(java.util.Arrays.asList(lines.trim().split("\n")))); }

    static java.util.Map<String, List<Method>> each(Context c, ClassLoader cl, String... texts) throws Exception {
        PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
        String version = mark(p);
        SharedPreferences kept = c.getSharedPreferences("suite_dex", Context.MODE_PRIVATE);
        java.util.Map<String, String> found = new java.util.HashMap<String, String>(); ArrayList<String> open = new ArrayList<String>();
        for (String t : texts) { String f = kept.getString(version + "one|" + t, null); if (f == null) open.add(t); else found.put(t, f); }
        if (!open.isEmpty()) {
            String[] left = open.toArray(new String[0]); StringBuilder[] out = new StringBuilder[left.length]; for (int i = 0; i < out.length; i++) out[i] = new StringBuilder();
            ZipFile z = new ZipFile(p.applicationInfo.sourceDir);
            try {
                for (int i = 1; ; i++) {
                    ZipEntry e = z.getEntry(i == 1 ? "classes.dex" : "classes" + i + ".dex");
                    if (e == null) break;
                    InputStream in = z.getInputStream(e); byte[] b = new byte[(int) e.getSize()]; int at = 0;
                    try { for (int n; at < b.length && (n = in.read(b, at, b.length - at)) > 0; ) at += n; } finally { in.close(); }
                    new Dex(b).each(left, out);
                    boolean all = true; for (StringBuilder o : out) if (o.length() == 0) all = false;
                    if (all) break;
                }
            } finally { z.close(); }
            SharedPreferences.Editor edit = kept.edit();
            for (String old : kept.getAll().keySet()) if (!old.startsWith(version)) edit.remove(old);
            for (int i = 0; i < left.length; i++) { found.put(left[i], out[i].toString().trim()); edit.putString(version + "one|" + left[i], out[i].toString().trim()); }
            edit.apply();
        }
        java.util.Map<String, List<Method>> all = new java.util.HashMap<String, List<Method>>();
        for (String t : texts) { ArrayList<Method> m = new ArrayList<Method>(); for (String one : found.get(t).split("\n")) if (!(one = one.trim()).isEmpty() && one.indexOf("#<") < 0) m.add(method(cl, one)); all.put(t, m); }
        return all;
    }

    static Class<?> home(Context c, ClassLoader cl, String text) throws Exception {
        each(c, cl, text); PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
        for (String one : c.getSharedPreferences("suite_dex", Context.MODE_PRIVATE).getString(mark(p) + "one|" + text, "").split("\n"))
            if (one.contains("#<clinit>")) return type(cl, one.trim().substring(0, one.trim().indexOf('#')));
        return null;
    }

    static Class<?> made(Context c, ClassLoader cl, String text, List<Method> by) throws Exception {
        PackageInfo p = c.getPackageManager().getPackageInfo(c.getPackageName(), 0); String version = mark(p), first = ""; for (String m : lines(c, text).split("\n")) if (first.isEmpty()) first = m.trim(); if (first.isEmpty()) return null; String what = first.substring(0, first.indexOf('#'));
        SharedPreferences kept = c.getSharedPreferences("suite_dex", Context.MODE_PRIVATE); String found = kept.getString(version + "made|" + text, null);
        if (found == null) {
            StringBuilder s = new StringBuilder(); ZipFile z = new ZipFile(p.applicationInfo.sourceDir);
            try {
                for (int i = 1; ; i++) {
                    ZipEntry e = z.getEntry(i == 1 ? "classes.dex" : "classes" + i + ".dex"); if (e == null) break;
                    InputStream in = z.getInputStream(e); byte[] b = new byte[(int) e.getSize()]; int at = 0; try { for (int n; at < b.length && (n = in.read(b, at, b.length - at)) > 0; ) at += n; } finally { in.close(); }
                    for (String m : new Dex(b).making(what)) s.append(m).append('\n');
                }
            } finally { z.close(); }
            found = once(s.toString()); kept.edit().putString(version + "made|" + text, found).apply();
        }
        for (String m : found.split("\n")) if (!(m = m.trim()).isEmpty() && m.indexOf("#<") < 0) by.add(method(cl, m)); return type(cl, what);
    }

    private static Method method(ClassLoader cl, String text) throws Exception {
        int hash = text.indexOf('#'), open = text.indexOf('(', hash);
        ArrayList<Class<?>> args = new ArrayList<Class<?>>();
        for (int i = open + 1; text.charAt(i) != ')'; ) {
            int from = i; while (text.charAt(i) == '[') i++;
            i = text.charAt(i) == 'L' ? text.indexOf(';', i) + 1 : i + 1;
            args.add(type(cl, text.substring(from, i)));
        }
        Method m = type(cl, text.substring(0, hash)).getDeclaredMethod(text.substring(hash + 1, open), args.toArray(new Class<?>[0]));
        m.setAccessible(true);
        return m;
    }
    private static Class<?> type(ClassLoader cl, String d) throws Exception {
        switch (d.charAt(0)) {
            case 'I': return int.class; case 'Z': return boolean.class; case 'J': return long.class; case 'F': return float.class;
            case 'D': return double.class; case 'B': return byte.class; case 'C': return char.class; case 'S': return short.class;
            case 'L': return Class.forName(d.substring(1, d.length() - 1).replace('/', '.'), false, cl);
            default: return Class.forName(d.replace('/', '.'), false, cl);
        }
    }

    static final class Dex {
        private final byte[] b;
        private final int strings, types, protos, methods, classes, classCount, stringCount;
        private int at;
        Dex(byte[] b) {
            this.b = b;
            stringCount = i32(56); strings = i32(60); types = i32(68); protos = i32(76); methods = i32(92); classCount = i32(96); classes = i32(100);
        }

        List<String> using(String... texts) {
            ArrayList<String> out = new ArrayList<String>();
            int[] want = new int[texts.length];
            for (int t = 0; t < texts.length; t++) { want[t] = index(texts[t]); if (want[t] < 0) return out; }
            for (int k = 0; k < classCount; k++) {
                int data = i32(classes + k * 32 + 24);
                if (data == 0) continue;
                at = data;
                int fields = uleb(), more = uleb(), direct = uleb(), virtual = uleb();
                for (int i = 0; i < fields + more; i++) { uleb(); uleb(); }
                for (int part = 0; part < 2; part++) for (int i = 0, id = 0, n = part == 0 ? direct : virtual; i < n; i++) {
                    id += uleb(); uleb(); int code = uleb();
                    if (code != 0 && uses(code, want)) { int here = at; out.add(name(id)); at = here; }
                }
            }
            return out;
        }

        List<String> making(String what) {
            ArrayList<String> out = new ArrayList<String>(); java.util.HashSet<Integer> makes = new java.util.HashSet<Integer>(); int count = i32(88);
            for (int m = 0; m < count; m++) if (string(i32(methods + m * 8 + 4)).equals("<init>") && type(u16(methods + m * 8)).equals(what)) makes.add(m); if (makes.isEmpty()) return out;
            for (int k = 0; k < classCount; k++) {
                int data = i32(classes + k * 32 + 24); if (data == 0) continue; at = data; int fields = uleb(), more = uleb(), direct = uleb(), virtual = uleb(); for (int i = 0; i < fields + more; i++) { uleb(); uleb(); }
                for (int part = 0; part < 2; part++) for (int i = 0, id = 0, n = part == 0 ? direct : virtual; i < n; i++) {
                    id += uleb(); uleb(); int code = uleb(); if (code == 0) continue; int len = i32(code + 12); boolean yes = false;
                    for (int j = 0, from = code + 16; j < len && !yes; ) {
                        int p = from + j * 2, op = b[p] & 255, h = b[p + 1] & 255; if (op == 0 && h == 1) { j += u16(p + 2) * 2 + 4; continue; } if (op == 0 && h == 2) { j += u16(p + 2) * 4 + 2; continue; } if (op == 0 && h == 3) { j += (u16(p + 2) * i32(p + 4) + 1) / 2 + 4; continue; }
                        if ((op == 0x70 || op == 0x76) && makes.contains(u16(p + 2))) yes = true; j += SIZE[op];
                    }
                    if (yes) { int here = at; out.add(name(id)); at = here; }
                }
            }
            return out;
        }

        void each(String[] texts, StringBuilder[] out) { each(texts, out, false); }
        void each(String[] texts, StringBuilder[] out, boolean any) {
            java.util.HashMap<Integer, Integer> want = new java.util.HashMap<Integer, Integer>(); int low = Integer.MAX_VALUE, high = -1;
            for (int t = 0; t < texts.length; t++) { int s = sorted(texts[t]); if (s >= 0) { want.put(s, t); low = Math.min(low, s); high = Math.max(high, s); } }
            if (want.isEmpty()) return;
            for (int k = 0; k < classCount; k++) {
                int data = i32(classes + k * 32 + 24);
                if (data == 0) continue;
                at = data;
                int fields = uleb(), more = uleb(), direct = uleb(), virtual = uleb();
                for (int i = 0; i < fields + more; i++) { uleb(); uleb(); }
                for (int part = 0; part < 2; part++) for (int i = 0, id = 0, n = part == 0 ? direct : virtual; i < n; i++) {
                    id += uleb(); uleb(); int code = uleb();
                    if (code == 0 || !any && i32(protos + u16(methods + id * 8 + 2) * 12 + 8) != 0) continue;
                    int len = i32(code + 12);
                    for (int j = 0, from = code + 16; j < len; ) {
                        int p = from + j * 2, op = b[p] & 255, h = b[p + 1] & 255;
                        if (op == 0 && h == 1) { j += u16(p + 2) * 2 + 4; continue; }
                        if (op == 0 && h == 2) { j += u16(p + 2) * 4 + 2; continue; }
                        if (op == 0 && h == 3) { j += (u16(p + 2) * i32(p + 4) + 1) / 2 + 4; continue; }
                        if (op == 0x1a || op == 0x1b) { int s = op == 0x1a ? u16(p + 2) : i32(p + 2); Integer t = s < low || s > high ? null : want.get(s); if (t != null) { int here = at; out[t].append(name(id)).append('\n'); at = here; } }
                        j += SIZE[op];
                    }
                }
            }
        }

        private int sorted(String text) {
            byte[] w = text.getBytes(StandardCharsets.UTF_8); int lo = 0, hi = stringCount - 1;
            while (lo <= hi) {
                int mid = (lo + hi) >>> 1; at = i32(strings + mid * 4); uleb(); int k = 0, d;
                while (true) { int x = b[at + k] & 255, y = k < w.length ? w[k] & 255 : 0; d = x - y; if (d != 0 || x == 0) break; k++; }
                if (d == 0) return mid; if (d < 0) lo = mid + 1; else hi = mid - 1;
            }
            return -1;
        }

        private boolean uses(int code, int[] want) {
            int n = i32(code + 12), left = want.length; boolean[] seen = new boolean[want.length];
            for (int i = 0, from = code + 16; i < n; ) {
                int p = from + i * 2, op = b[p] & 255, high = b[p + 1] & 255;
                if (op == 0 && high == 1) { i += u16(p + 2) * 2 + 4; continue; }
                if (op == 0 && high == 2) { i += u16(p + 2) * 4 + 2; continue; }
                if (op == 0 && high == 3) { i += (u16(p + 2) * i32(p + 4) + 1) / 2 + 4; continue; }
                if (op == 0x1a || op == 0x1b) {
                    int s = op == 0x1a ? u16(p + 2) : i32(p + 2);
                    for (int t = 0; t < want.length; t++) if (s == want[t] && !seen[t]) { seen[t] = true; if (--left == 0) return true; }
                }
                i += SIZE[op];
            }
            return false;
        }

        private String name(int id) {
            int m = methods + id * 8, proto = protos + u16(m + 2) * 12, list = i32(proto + 8);
            StringBuilder s = new StringBuilder(type(u16(m))).append('#').append(string(i32(m + 4))).append('(');
            if (list != 0) for (int i = 0; i < i32(list); i++) s.append(type(u16(list + 4 + i * 2)));
            return s.append(')').toString();
        }
        private String type(int i) { return string(i32(types + i * 4)); }
        private String string(int i) { at = i32(strings + i * 4); uleb(); int e = at; while (b[e] != 0) e++; return new String(b, at, e - at, StandardCharsets.UTF_8); }
        private int index(String text) {
            byte[] w = text.getBytes(StandardCharsets.UTF_8);
            for (int i = 0; i < stringCount; i++) {
                at = i32(strings + i * 4);
                if (uleb() != w.length || b[at + w.length] != 0) continue;
                int k = 0; while (k < w.length && b[at + k] == w[k]) k++;
                if (k == w.length) return i;
            }
            return -1;
        }
        private int uleb() { int v = 0; for (int shift = 0; ; shift += 7) { int x = b[at++]; v |= (x & 127) << shift; if (x >= 0) return v; } }
        private int u16(int p) { return b[p] & 255 | (b[p + 1] & 255) << 8; }
        private int i32(int p) { return u16(p) | u16(p + 2) << 16; }

        private static final byte[] SIZE = new byte[256];
        static {
            for (int op = 0; op < 256; op++) {
                int n = 2;
                if (op == 0 || op == 1 || op == 4 || op == 7 || op >= 0xa && op <= 0x12 || op == 0x1d || op == 0x1e || op == 0x21 || op == 0x27 || op == 0x28 || op >= 0x3e && op <= 0x43 || op == 0x73 || op >= 0x79 && op <= 0x8f || op >= 0xb0 && op <= 0xcf) n = 1;
                else if (op == 3 || op == 6 || op == 9 || op == 0x14 || op == 0x17 || op == 0x1b || op >= 0x24 && op <= 0x26 || op >= 0x2a && op <= 0x2c || op >= 0x6e && op <= 0x78 || op == 0xfc || op == 0xfd) n = 3;
                else if (op == 0x18) n = 5;
                else if (op == 0xfa || op == 0xfb) n = 4;
                SIZE[op] = (byte) n;
            }
        }
    }
}
