package io.github.pixelsuite;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.os.UserManager;
import android.util.Log;

final class GboardFreshStart {
    private GboardFreshStart() {}
    private static final String TAG = "PixelSuite-gboard";
    private static boolean installed;
    private static volatile boolean sShowing;


    static void install() {
        if (installed) return;
        installed = true;
        try {
            int n = Xp.hookAllMethods(android.inputmethodservice.InputMethodService.class, "onCreate", new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    if (p.thisObject instanceof Context) check(((Context) p.thisObject).getApplicationContext() != null ? ((Context) p.thisObject).getApplicationContext() : (Context) p.thisObject);
                }
            }).size();
            if (n == 0) Health.problem("GboardFreshStart", "GboardFreshStart", "Couldn't check whether Gboard started before the first unlock (no keyboard service to watch)");
        } catch (Throwable t) { Health.problem("GboardFreshStart", "GboardFreshStart", "Couldn't watch the keyboard service: " + t); }
    }

    private static boolean checked;

    private static void check(final Context c) {
        if (checked) return;
        checked = true;
        try {
            UserManager um = c.getSystemService(UserManager.class);
            if (um == null || um.isUserUnlocked()) { return; }
            Health.trace("GboardFreshStart", "Gboard started before the first unlock: it restarts after unlocking so Gboard+ loads in full");
            try {
                Xp.hookAllMethods(android.inputmethodservice.InputMethodService.class, "onWindowShown", new Xp.Callback() {
                    @Override protected void afterHookedMethod(Xp.Param p) { sShowing = true; }
                });
                Xp.hookAllMethods(android.inputmethodservice.InputMethodService.class, "onWindowHidden", new Xp.Callback() {
                    @Override protected void afterHookedMethod(Xp.Param p) { sShowing = false; }
                });
            } catch (Throwable t) { Log.w(TAG, "window state", t); }
            final Handler h = new Handler(Looper.getMainLooper());
            c.registerReceiver(new BroadcastReceiver() {
                @Override public void onReceive(Context x, Intent i) {
                    try { c.unregisterReceiver(this); } catch (Throwable ignored) { }
                    restartWhenHidden(h, 0);
                }
            }, new IntentFilter(Intent.ACTION_USER_UNLOCKED));
            if (um.isUserUnlocked()) restartWhenHidden(h, 0);
        } catch (Throwable t) {
            Log.w(TAG, "fresh start", t);
            Health.problem("GboardFreshStart", "GboardFreshStart", "Couldn't restart Gboard after the first unlock (Gboard+ may stay off until Gboard restarts): " + t);
        }
    }

    private static void restartWhenHidden(final Handler h, final int tries) {
        h.postDelayed(() -> {
            if (sShowing && tries < 120) { restartWhenHidden(h, tries + 1); return; }
            Health.trace("GboardFreshStart", "Gboard restarted after the first unlock so Gboard+ loads in full");
            h.postDelayed(() -> android.os.Process.killProcess(android.os.Process.myPid()), 1500);
        }, tries == 0 ? 2000 : 5000);
    }
}
