package io.github.pixelsuite;

import android.app.AlarmManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;
import android.os.Binder;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.KeyEvent;

final class PixelIdle {
    private PixelIdle() {}
    static final String BT = PixelKit.PREFIX + "bt_off", WIFI = PixelKit.PREFIX + "wifi_off", SPOT = PixelKit.PREFIX + "hotspot_off";
    private static Context sContext; private static Handler sHandler; private static final long[] sSince = new long[3]; private static boolean sSet;

    static void start(Context c) {
        if (sHandler != null) return;
        HandlerThread t = new HandlerThread("PixelSuiteIdle"); t.start(); sHandler = new Handler(t.getLooper()); sContext = c;
        IntentFilter f = new IntentFilter("android.bluetooth.adapter.action.STATE_CHANGED"); f.addAction("android.bluetooth.adapter.action.CONNECTION_STATE_CHANGED"); f.addAction("android.net.wifi.WIFI_STATE_CHANGED"); f.addAction("android.net.wifi.STATE_CHANGE"); f.addAction("android.net.wifi.WIFI_AP_STATE_CHANGED"); f.addAction(Intent.ACTION_SCREEN_OFF);
        c.registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { CHECK.run(); } }, f, null, sHandler);
        sHandler.postDelayed(CHECK, 30000);
    }
    static final Runnable CHANGED = new Guarded() { @Override void go() { if (sHandler != null) sHandler.post(CHECK); } };
    private static final AlarmManager.OnAlarmListener ALARM = new AlarmManager.OnAlarmListener() { @Override public void onAlarm() { sSet = false; CHECK.run(); } };
    private static final Runnable CHECK = new Guarded() { @Override void go() throws Throwable {
        never(); long now = SystemClock.elapsedRealtime(), next = Long.MAX_VALUE; String[] keys = {BT, WIFI, SPOT};
        for (int i = 0; i < 3; i++) {
            int minutes = PixelKit.value(keys[i]); if (minutes <= 0 || !idle(i)) { sSince[i] = 0; continue; }
            if (sSince[i] == 0) sSince[i] = now;
            long left = sSince[i] + minutes * 60000L - now;
            if (left <= 0) { sSince[i] = 0; off(i); } else next = Math.min(next, left);
        }
        AlarmManager am = (AlarmManager) sContext.getSystemService(Context.ALARM_SERVICE); if (sSet) { am.cancel(ALARM); sSet = false; }
        if (next != Long.MAX_VALUE) { sSet = true; am.setWindow(AlarmManager.ELAPSED_REALTIME, now + next + 1000, 60000, "PixelSuite:idle", ALARM, sHandler); }
    } };

    private static final String AUTO = "pixelsuite_hotspot_auto_was"; private static int sNever = -1;
    private static void never() {
        int want = PixelKit.value(SPOT) == -1 ? 1 : 0; android.content.ContentResolver r = sContext.getContentResolver(); boolean ours = android.provider.Settings.Secure.getInt(r, AUTO, 0) == 1; if (want == 0 && !ours) { sNever = 0; return; }
        long id = Binder.clearCallingIdentity();
        try {
            Object w = sContext.getSystemService(Context.WIFI_SERVICE), now = Xp.callMethod(w, "getSoftApConfiguration"); if (now == null) return; boolean auto = Boolean.TRUE.equals(Xp.callMethod(now, "isAutoShutdownEnabled"));
            if (want == 1 ? auto : !auto) {
                Object b = Xp.newInstance(Class.forName("android.net.wifi.SoftApConfiguration$Builder"), now); Xp.callMethod(b, "setAutoShutdownEnabled", want == 0);
                if (!Boolean.TRUE.equals(Xp.callMethod(w, "setSoftApConfiguration", Xp.callMethod(b, "build")))) throw new IllegalStateException("Android refused it"); if (want == 1) android.provider.Settings.Secure.putInt(r, AUTO, 1);
            }
            if (want == 0) android.provider.Settings.Secure.putInt(r, AUTO, 0); if (sNever != want) { sNever = want; Health.solved("kit_hotspot_off", "Never"); }
        } catch (Throwable t) { Health.problem("kit_hotspot_off", "Never", "The hotspot may still turn off when nobody is connected: " + t); } finally { Binder.restoreCallingIdentity(id); }
    }
    private static boolean idle(int what) throws Throwable {
        if (what == 0) { Object a = Xp.callMethod(sContext.getSystemService(Context.BLUETOOTH_SERVICE), "getAdapter"); return a != null && Boolean.TRUE.equals(Xp.callMethod(a, "isEnabled")) && Integer.valueOf(0).equals(Xp.callMethod(a, "getConnectionState")); }
        android.net.wifi.WifiManager w = (android.net.wifi.WifiManager) sContext.getSystemService(Context.WIFI_SERVICE);
        if (what == 1) { if (!w.isWifiEnabled()) return false; android.net.wifi.WifiInfo i = w.getConnectionInfo(); return i == null || i.getNetworkId() == -1; }
        if (!Integer.valueOf(13).equals(Xp.callMethod(w, "getWifiApState"))) { sGuests = 0; return false; }
        guests(w); return sGuests == 0;
    }
    private static volatile int sGuests; private static Object sWatch;
    private static void guests(android.net.wifi.WifiManager w) throws Throwable {
        if (sWatch != null) return;
        Class<?> call = Class.forName("android.net.wifi.WifiManager$SoftApCallback");
        sWatch = java.lang.reflect.Proxy.newProxyInstance(call.getClassLoader(), new Class<?>[]{call}, new java.lang.reflect.InvocationHandler() { @Override public Object invoke(Object proxy, java.lang.reflect.Method m, Object[] a) {
            if (m.getDeclaringClass() == Object.class) return m.getName().equals("equals") ? (Object) (proxy == a[0]) : m.getName().equals("hashCode") ? (Object) System.identityHashCode(proxy) : "PixelIdle";
            if (m.getName().equals("onConnectedClientsChanged")) { Object last = a[a.length - 1]; if (last instanceof java.util.List) { sGuests = ((java.util.List<?>) last).size(); sHandler.post(CHECK); } }
            return null;
        } });
        java.util.concurrent.Executor e = new java.util.concurrent.Executor() { @Override public void execute(Runnable r) { sHandler.post(r); } };
        android.net.wifi.WifiManager.class.getMethod("registerSoftApCallback", java.util.concurrent.Executor.class, call).invoke(w, e, sWatch);
    }
    private static void off(int what) throws Throwable {
        long id = Binder.clearCallingIdentity();
        try {
            if (what == 0) Xp.callMethod(Xp.callMethod(sContext.getSystemService(Context.BLUETOOTH_SERVICE), "getAdapter"), "disable");
            else if (what == 1) ((android.net.wifi.WifiManager) sContext.getSystemService(Context.WIFI_SERVICE)).setWifiEnabled(false);
            else Xp.callMethod(sContext.getSystemService("tethering"), "stopTethering", 0);
        } finally { Binder.restoreCallingIdentity(id); }
    }

    private static int sKey; private static boolean sDone;
    static void skip(PixelKit.Kit k) {
        k.before("com.android.server.policy.PhoneWindowManager", "interceptKeyBeforeQueueing", 2, new PixelKit.Call() { @Override public void run(Xp.Param p) {
            if (!(p.args[0] instanceof KeyEvent)) return;
            KeyEvent e = (KeyEvent) p.args[0]; int code = e.getKeyCode(); if (code != KeyEvent.KEYCODE_VOLUME_UP && code != KeyEvent.KEYCODE_VOLUME_DOWN || sHandler == null) return;
            if (e.getAction() == KeyEvent.ACTION_DOWN) {
                if (sKey == code) { p.setResult(0); return; }
                AudioManager am = (AudioManager) sContext.getSystemService(Context.AUDIO_SERVICE);
                if (e.getRepeatCount() != 0 || am.getMode() != AudioManager.MODE_NORMAL || !am.isMusicActive() || ((PowerManager) sContext.getSystemService(Context.POWER_SERVICE)).isInteractive()) return;
                sKey = code; sDone = false; sHandler.postDelayed(LONG, 480); p.setResult(0);
            } else if (e.getAction() == KeyEvent.ACTION_UP && sKey == code) {
                sKey = 0; sHandler.removeCallbacks(LONG); p.setResult(0); if (sDone) return;
                final int way = code == KeyEvent.KEYCODE_VOLUME_UP ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER;
                sHandler.post(new Guarded() { @Override void go() { ((AudioManager) sContext.getSystemService(Context.AUDIO_SERVICE)).adjustStreamVolume(AudioManager.STREAM_MUSIC, way, 0); } });
            }
        } });
    }
    private static final Runnable LONG = new Guarded() { @Override void go() {
        int code = sKey == KeyEvent.KEYCODE_VOLUME_UP ? KeyEvent.KEYCODE_MEDIA_NEXT : KeyEvent.KEYCODE_MEDIA_PREVIOUS; if (sKey == 0) return;
        sDone = true; long t = SystemClock.uptimeMillis(); AudioManager am = (AudioManager) sContext.getSystemService(Context.AUDIO_SERVICE);
        am.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0)); am.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, code, 0)); Haptics.tick(sContext);
    } };
}
