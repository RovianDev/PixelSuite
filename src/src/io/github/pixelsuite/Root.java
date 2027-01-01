package io.github.pixelsuite;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

final class Root {
    private Root() {}

    private static final java.util.ArrayDeque<Shell> FREE = new java.util.ArrayDeque<Shell>(); private static final java.util.concurrent.atomic.AtomicLong MARK = new java.util.concurrent.atomic.AtomicLong(System.nanoTime());
    private static final class Shell {
        final Process process; final java.io.OutputStream in; final BufferedReader out; boolean used;
        Shell() throws java.io.IOException { process = new ProcessBuilder("su").redirectErrorStream(true).start(); in = process.getOutputStream(); out = new BufferedReader(new InputStreamReader(process.getInputStream())); }
        boolean alive() { try { process.exitValue(); return false; } catch (IllegalThreadStateException running) { return true; } }
        List<String> run(String command) throws java.io.IOException {
            String mark = "__pixelsuite_" + MARK.incrementAndGet(); in.write(("sh -c '" + command.replace("'", "'\\''") + "' </dev/null 2>/dev/null; printf '\\n%s %s\\n' " + mark + " $?\n").getBytes("UTF-8")); in.flush(); List<String> got = new ArrayList<String>();
            for (String line; (line = out.readLine()) != null; ) { if (line.startsWith(mark)) { used = true; if (!got.isEmpty() && got.get(got.size() - 1).isEmpty()) got.remove(got.size() - 1); return "0".equals(line.substring(mark.length()).trim()) ? got : null; } got.add(line.trim()); }
            throw new java.io.EOFException("the root shell ended");
        }
        void end() { try { in.close(); } catch (Throwable ignored) { } process.destroy(); }
    }
    static List<String> run(String command) {
        Shell s = null;
        try {
            synchronized (FREE) { while (s == null && !FREE.isEmpty()) { s = FREE.pollLast(); if (!s.alive()) { s.end(); s = null; } } }
            if (s == null) s = new Shell();
            List<String> out = s.run(command); synchronized (FREE) { if (FREE.size() < 2) { FREE.addLast(s); return out; } } s.end(); return out;
        } catch (Throwable t) { boolean used = s != null && s.used; if (s != null) s.end(); return used ? null : once(command); }
    }

    private static List<String> once(String command) {
        Process p = null;
        try {
            p = Runtime.getRuntime().exec(new String[]{"su", "-c", command});
            List<String> out = new ArrayList<String>();
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            for (String line; (line = r.readLine()) != null; ) out.add(line.trim());
            if (!p.waitFor(15, TimeUnit.SECONDS)) return null;
            return p.exitValue() == 0 ? out : null;
        } catch (Throwable t) {
            return null;
        } finally {
            if (p != null) p.destroy();
        }
    }

    private static Boolean initView;

    static List<String> global(String command) {
        if (initView == null) initView = run("nsenter -t 1 -m -- /system/bin/true") != null;
        if (!initView) return run(command);
        return run("nsenter -t 1 -m -- /system/bin/sh -c '" + command.replace("'", "'\\''") + "'");
    }
    static boolean globalView() { if (initView == null) global("true"); return Boolean.TRUE.equals(initView); }

    static int[] direct(android.content.ContentResolver r, String[] keys) {
        int[] values = new int[keys.length];
        for (int i = 0; i < keys.length; i++) {
            String v; try { v = android.provider.Settings.Secure.getString(r, keys[i]); } catch (Throwable hidden) { return null; }
            try { values[i] = Integer.parseInt(v == null ? "null" : v.trim()); } catch (NumberFormatException e) { values[i] = Feature.defaultFor(keys[i]); }
        }
        return values;
    }

    static int[] readSecure(android.content.ContentResolver r, String[] keys) { if (run("true") == null) return null; int[] now = direct(r, keys); return now != null ? now : readSecure(keys); }
    static int[] readSecure(String[] keys) {
        StringBuilder cmd = new StringBuilder();
        for (String k : keys) cmd.append("settings get secure ").append(k).append(';');
        List<String> out = run(cmd.toString());
        if (out == null || out.size() < keys.length) return null;
        int[] values = new int[keys.length];
        for (int i = 0; i < keys.length; i++) {
            try {
                values[i] = Integer.parseInt(out.get(i));
            } catch (NumberFormatException e) {
                values[i] = Feature.defaultFor(keys[i]);
            }
        }
        return values;
    }
}
