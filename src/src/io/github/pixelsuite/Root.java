package io.github.pixelsuite;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

final class Root {

    private Root() {}

    static List<String> run(String command) {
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
