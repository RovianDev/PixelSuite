package io.github.pixelsuite;

import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Process;
import android.util.Log;

final class AutoCall {
    private AutoCall() {}
    static final String KEY = "pixelsuite_x_auto_call", HEALTH = "kit_auto_call", GOOGLE = "com.google.android.googlequicksearchbox"; private static final String GAVE = "pixelsuite_x_auto_call_gave"; private static final String TAG = "AutoCall";
    private static final String[] NEEDS = {"android.permission.READ_CONTACTS", "android.permission.CALL_PHONE", "android.permission.READ_PHONE_STATE"}; private static Handler sWork; private static int sTries;

    private static final String[] WITH = {AutoLook.KEY, AutoAny.KEY, AutoHotspot.KEY, AutoPins.KEY, AutoPairs.KEY, AutoCard.KEY, AutoAny.HIDE, AutoAny.PHONE};
    static boolean wanted(Context c) { for (String key : WITH) { String v = android.provider.Settings.Secure.getString(c.getContentResolver(), key); if (v != null && !v.isEmpty() && !"0".equals(v) && !"null".equals(v)) return true; } return false; }
    static boolean allowed(Context c) { for (String need : NEEDS) if (c.getPackageManager().checkPermission(need, GOOGLE) != PackageManager.PERMISSION_GRANTED) return false; return true; }
    private static final Runnable LOOK = () -> { if (wanted(PixelKit.sContext)) check(); else back(); };
    static void system(final PixelKit.Kit k) {
        if (!k.place || sWork != null) return; HandlerThread t = new HandlerThread(TAG); t.start(); sWork = new Handler(t.getLooper()); again(5000);
        android.database.ContentObserver o = new android.database.ContentObserver(sWork) { @Override public void onChange(boolean self) { again(300); } }; for (String key : WITH) PixelKit.sContext.getContentResolver().registerContentObserver(android.provider.Settings.Secure.getUriFor(key), false, o);
    }
    private static void again(long wait) { sWork.removeCallbacks(LOOK); sWork.postDelayed(LOOK, wait); }

    private static void check() {
        try {
            Context c = PixelKit.sContext; PackageManager pm = c.getPackageManager(); android.os.UserHandle me = Process.myUserHandle(); if (!((android.os.UserManager) c.getSystemService(Context.USER_SERVICE)).isUserUnlocked()) { again(20000); return; } String missing = "", gave = android.provider.Settings.Secure.getString(c.getContentResolver(), GAVE); if (gave == null) gave = "";
            for (String need : NEEDS) { if (pm.checkPermission(need, GOOGLE) != PackageManager.PERMISSION_GRANTED) { PackageManager.class.getMethod("grantRuntimePermission", String.class, String.class, android.os.UserHandle.class).invoke(pm, GOOGLE, need, me); gave += (gave.isEmpty() ? "" : ",") + need; android.provider.Settings.Secure.putString(c.getContentResolver(), GAVE, gave); } if (pm.checkPermission(need, GOOGLE) != PackageManager.PERMISSION_GRANTED) missing += " " + need.substring(need.lastIndexOf('.') + 1); }
            if (missing.isEmpty()) Health.solved(HEALTH, "Allowed"); else Health.problem(HEALTH, "Allowed", "Gemini may not:" + missing);
            android.telecom.TelecomManager phone = (android.telecom.TelecomManager) c.getSystemService(Context.TELECOM_SERVICE); String dialer = phone == null ? null : phone.getDefaultDialerPackage(); boolean calls = dialer != null && pm.resolveActivity(new android.content.Intent(android.content.Intent.ACTION_DIAL).setPackage(dialer), 0) != null;
            if (calls) { sTries = 0; Health.solved(HEALTH, "Your dialer"); } else if (sTries++ < 20) { again(30000); return; } else Health.problem(HEALTH, "Your dialer", "There's no phone app that calls: choose one in Settings, Default apps"); again(6 * 3600000L);
        } catch (Throwable t) { Health.problem(HEALTH, "Allowed", "Gemini can't call for you: " + (t.getCause() == null ? t : t.getCause())); }
    }

    private static void back() { try { PackageManager pm = PixelKit.sContext.getPackageManager(); String gave = android.provider.Settings.Secure.getString(PixelKit.sContext.getContentResolver(), GAVE); if (gave == null || gave.isEmpty()) return; for (String need : gave.split(",")) if (!need.isEmpty() && pm.checkPermission(need, GOOGLE) == PackageManager.PERMISSION_GRANTED) PackageManager.class.getMethod("revokeRuntimePermission", String.class, String.class, android.os.UserHandle.class).invoke(pm, GOOGLE, need, Process.myUserHandle()); android.provider.Settings.Secure.putString(PixelKit.sContext.getContentResolver(), GAVE, ""); } catch (Throwable t) { Log.w(TAG, "back: " + t); } }
}
