package io.github.pixelsuite;

import android.bluetooth.BluetoothAdapter;
import android.net.wifi.WifiManager;
import android.provider.Settings;

final class PixelReal {
    private PixelReal() {}
    private static final String WIFI = "com.android.systemui.statusbar.pipeline.wifi.data.repository.prod.WifiRepositoryImpl", TILE = "com.android.systemui.qs.tiles.BluetoothTile", AUTO = "pixelsuite_bt_auto_on";

    @SuppressWarnings("deprecation") static void wifi(PixelKit.Kit k) {
        k.field(WIFI, "wifiManager"); k.methods(k.cls(WIFI), "cancelOptimisticToggleTimeoutJobs", 0);
        k.before(WIFI, "pauseWifi", 0, new PixelKit.Call() { @Override public void run(Xp.Param p) {
            Xp.callMethod(p.thisObject, "cancelOptimisticToggleTimeoutJobs"); WifiManager w = (WifiManager) Xp.getObjectField(p.thisObject, "wifiManager"); if (!w.setWifiEnabled(false)) { Health.problem("kit_wifi_real", "Switch", "Android refused to turn Wi-Fi off"); return; } Health.solved("kit_wifi_real", "Switch"); p.setResult(null);
        } });
    }

    static void bluetooth(PixelKit.Kit k) {
        k.field("com.android.systemui.plugins.qs.QSTile$BooleanState", "value"); k.field("com.android.systemui.qs.tileimpl.QSTileImpl", "mState");
        k.before(TILE, "toggleBluetooth", 0, new PixelKit.Call() { @Override public void run(Xp.Param p) {
            boolean on = Xp.getBooleanField(Xp.getObjectField(p.thisObject, "mState"), "value"); final BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter(); if (a == null) return;
            android.content.ContentResolver r = PixelKit.sContext.getContentResolver();
            if (on) { if (Integer.valueOf(1).equals(ask(a, "isAutoOnSupported")) || Boolean.TRUE.equals(ask(a, "isAutoOnSupported"))) if (Boolean.TRUE.equals(ask(a, "isAutoOnEnabled"))) { Xp.callMethod(a, "setAutoOnEnabled", false); Settings.Secure.putInt(r, AUTO, 1); } Health.solved("kit_bt_real", "Switch"); }
            else if (Settings.Secure.getInt(r, AUTO, 0) == 1) { Settings.Secure.putInt(r, AUTO, 0); Bg.handler().postDelayed(new Guarded() { @Override void go() { Xp.callMethod(a, "setAutoOnEnabled", true); } }, 4000); }
        } });
    }

    static final Runnable BT_CHANGED = new Guarded() { @Override void go() {
        android.content.ContentResolver r = PixelKit.sContext.getContentResolver(); BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        if (a == null || PixelKit.value(PixelKit.PREFIX + "bt_real") != 0 || Settings.Secure.getInt(r, AUTO, 0) != 1) return;
        Settings.Secure.putInt(r, AUTO, 0); Xp.callMethod(a, "setAutoOnEnabled", true);
    } };
    private static Object ask(BluetoothAdapter a, String what) { try { return Xp.callMethod(a, what); } catch (Throwable t) { return null; } }
}
