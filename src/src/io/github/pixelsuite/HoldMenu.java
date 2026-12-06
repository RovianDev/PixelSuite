package io.github.pixelsuite;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;

import java.util.List;

final class HoldMenu {
    private HoldMenu() { }

    static final String KEPT = "pixelsuite_hold_menu_seeded";
    static final String[] KEYS = { LauncherFeatures.CLEAR_BADGE_MENU, LauncherFeatures.FORCE_STOP_MENU,
            LauncherFeatures.FOLDER_RENAME_MENU, LauncherFeatures.FOLDER_SORT_MENU, HomeOptions.SETTINGS_KEY };

    static final String LOOK_APPLIED = "pixelsuite_menu_look_applied";
    static void applyLook() {
        try {
            if ("1".equals(get(LOOK_APPLIED))) return;
            List<String> done = Root.run("settings put secure " + MenuSection.KEY + " 1; settings delete secure pixelsuite_menu_stock_arrows; settings delete secure pixelsuite_menu_section_both; settings delete secure pixelsuite_menu_one_panel; settings put secure " + LOOK_APPLIED + " 1");
            if (done == null) { Health.trace("HoldMenu", "hold menu: couldn't turn the Pixel Suite section on yet (no root), next time"); return; }
            Health.trace("HoldMenu", "hold menu: Pixel Suite section turned on (once, for everyone)");
        } catch (Throwable t) { Health.caught(t); }
    }

    static void keep(Context c, boolean updated) {
        applyLook();
        try {
            if ("1".equals(get(KEPT))) return;
            if (!updated) {
                PackageInfo me = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
                updated = me.lastUpdateTime > me.firstInstallTime;
            }
            if (updated) for (String key : KEYS) {
                String v = get(key);
                if (v == null) return;
                if (v.length() == 0 || "null".equals(v)) {
                    if (Root.run("settings put secure " + key + " 1") == null) return;
                }
            }
            Root.run("settings put secure " + KEPT + " 1");
        } catch (Throwable ignored) { }
    }

    private static String get(String key) {
        List<String> got = Root.run("settings get secure " + key);
        if (got == null) return null;
        return got.isEmpty() ? "" : got.get(0).trim();
    }

    public static final class Updated extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            if (intent == null || !Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) return;
            final Context app = context.getApplicationContext();
            final PendingResult pending = goAsync();
            new Thread(new Runnable() { public void run() {
                try { keep(app, true); } finally { pending.finish(); }
            }}).start();
        }
    }
}
