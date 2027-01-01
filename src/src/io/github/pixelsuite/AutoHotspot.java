package io.github.pixelsuite;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.Cursor;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.util.Log;

import java.lang.reflect.Proxy;
import java.util.concurrent.Executor;

final class AutoHotspot {
    private AutoHotspot() {}
    static final String KEY = "pixelsuite_x_auto_hotspot", HEALTH = "kit_auto_hotspot";
    private static final String TAG = "AutoHotspot", SAID = "androidx.car.app.connection.action.CAR_CONNECTION_UPDATED", AP = "android.net.wifi.WIFI_AP_STATE_CHANGED", COLUMN = "CarConnectionState";
    private static final Uri ASK = Uri.parse("content://androidx.car.app.connection"); private static final int PROJECTION = 2, OFF = 11, ON = 13, STARTING = 12, WIFI = 0; private static final long GONE = 12000;
    private static Handler sWork; private static volatile boolean sCar, sMine; private static boolean sHere; private static int sTries;
    private static final Runnable LOOK = AutoHotspot::look, START = AutoHotspot::start, STOP = AutoHotspot::stop;

    static void system(final PixelKit.Kit k) throws Throwable {
        Class.forName("android.net.TetheringManager"); if (!k.place || sHere) return; sHere = true; final Context c = PixelKit.sContext;
        HandlerThread t = new HandlerThread(TAG); t.start(); sWork = new Handler(t.getLooper());
        c.registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { if (AP.equals(i.getAction())) { if (i.getIntExtra("wifi_state", 0) == OFF && sMine && sCar) { sMine = false; } } else { sWork.removeCallbacks(LOOK); sWork.postDelayed(LOOK, 300); } } }, new IntentFilter(SAID) {{ addAction(AP); }}, null, sWork, 2);
        sWork.postDelayed(LOOK, 3000);
    }

    static boolean car() { return sCar || sMine; }

    static void changed() { if (sWork == null) return; sWork.removeCallbacks(LOOK); sWork.postDelayed(() -> { if (PixelKit.value(KEY) == 0) { sCar = false; sWork.removeCallbacks(START); sWork.removeCallbacks(STOP); stop(); } else { sCar = false; look(); } }, 100); }

    private static void look() {
        if (PixelKit.value(KEY) == 0) return; Context c = PixelKit.sContext; boolean car = false;
        try (Cursor q = c.getContentResolver().query(ASK, new String[]{COLUMN}, null, null, null)) { if (q != null && q.moveToNext()) { int at = q.getColumnIndex(COLUMN); car = at >= 0 && q.getInt(at) == PROJECTION; } else if (q == null) return; }
        catch (Throwable t) { Health.problem(HEALTH, "Car", "Android Auto doesn't say whether a car is connected: " + t); return; }
        Health.solved(HEALTH, "Car"); if (car == sCar) return; sCar = car;
        sWork.removeCallbacks(START); sWork.removeCallbacks(STOP); sTries = 0; if (car) sWork.postDelayed(START, 1500); else sWork.postDelayed(STOP, GONE);
    }
    private static int state() { try { return (Integer) WifiManager.class.getMethod("getWifiApState").invoke(PixelKit.sContext.getSystemService(Context.WIFI_SERVICE)); } catch (Throwable t) { return -1; } }

    private static void start() {
        if (!sCar) return; int now = state(); if (now == ON || now == STARTING) { return; }
        try {
            Context c = PixelKit.sContext; WifiManager w = (WifiManager) c.getSystemService(Context.WIFI_SERVICE);
            if (!Boolean.TRUE.equals(WifiManager.class.getMethod("isStaApConcurrencySupported").invoke(w)) && w.isWifiEnabled() && w.getConnectionInfo() != null && w.getConnectionInfo().getNetworkId() != -1) { Health.problem(HEALTH, "Hotspot", "This phone can't have a hotspot while it's connected to Wi-Fi"); return; }
            Object net = c.getSystemService("tethering"); Class<?> manager = Class.forName("android.net.TetheringManager"), back = Class.forName("android.net.TetheringManager$StartTetheringCallback"), ask = Class.forName("android.net.TetheringManager$TetheringRequest"), make = Class.forName("android.net.TetheringManager$TetheringRequest$Builder");
            Object b = make.getConstructor(int.class).newInstance(WIFI); try { b = make.getMethod("setShouldShowEntitlementUi", boolean.class).invoke(b, false); } catch (NoSuchMethodException ignored) { }
            Object heard = Proxy.newProxyInstance(back.getClassLoader(), new Class<?>[]{back}, (self, m, a) -> {
                String n = m.getName(); if (n.equals("hashCode")) return System.identityHashCode(self); if (n.equals("equals")) return self == a[0]; if (n.equals("toString")) return TAG;
                if (n.equals("onTetheringStarted")) { sMine = true; Health.solved(HEALTH, "Hotspot"); if (!sCar) stop(); }
                else if (n.equals("onTetheringFailed")) { Log.w(TAG, "failed: " + a[0]); if (sCar && ++sTries < 4) sWork.postDelayed(START, 4000L * sTries); else if (sCar) Health.problem(HEALTH, "Hotspot", "Android didn't turn the hotspot on (" + a[0] + ")"); }
                return null;
            });
            manager.getMethod("startTethering", ask, Executor.class, back).invoke(net, make.getMethod("build").invoke(b), (Executor) sWork::post, heard);
        } catch (Throwable t) { Health.problem(HEALTH, "Hotspot", "The hotspot couldn't be turned on: " + (t.getCause() == null ? t : t.getCause())); }
    }
    private static void stop() {
        if (sCar || !sMine) return; sMine = false;
        try { Class.forName("android.net.TetheringManager").getMethod("stopTethering", int.class).invoke(PixelKit.sContext.getSystemService("tethering"), WIFI); Health.solved(HEALTH, "Off"); }
        catch (Throwable t) { Health.problem(HEALTH, "Off", "The hotspot stayed on after your car was gone: " + (t.getCause() == null ? t : t.getCause())); }
    }
}
