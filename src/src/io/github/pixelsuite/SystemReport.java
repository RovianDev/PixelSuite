package io.github.pixelsuite;

import android.content.Context;
import android.os.SystemClock;

final class SystemReport {
    private SystemReport() {}

    static void check(Context c) {
        try {
            long up = SystemClock.elapsedRealtime();
            if (up < 15 * 60 * 1000L) return;
            String stored = HealthReceiver.prefs(c).getString("p:android", "");
            long at = 0;
            if (!stored.isEmpty()) {
                String head = stored.split("\n", 2)[0];
                try { at = Long.parseLong(head.substring(head.lastIndexOf('|') + 1)); } catch (Throwable ignored) { }
            }
            long boot = System.currentTimeMillis() - up;
            if (at >= boot - 60000L) { Health.placed(); return; }
            Health.problem("SystemReport", "none since start", "The system process hasn't reported to the Health check since the phone started (" + (up / 60000L) + " min ago), so problems in system features wouldn't show here");
        } catch (Throwable t) { Health.caught(t); }
    }
}
