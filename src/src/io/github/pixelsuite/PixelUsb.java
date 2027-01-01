package io.github.pixelsuite;

import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

final class PixelUsb {
    private PixelUsb() {}

    static final String SHARE = PixelKit.PREFIX + "hotspot_usb", WHERE = PixelKit.HEALTH + "hotspot_usb", ADD = "io.github.pixelsuite.action.USB_FILES";
    private static final String MANAGER = "com.android.server.usb.UsbDeviceManager", APP = "io.github.roviandev.pixelsuite";
    private static final long ADB = 1, MTP = 4, RNDIS = 32, NCM = 1024, PLAIN = ADB | MTP | RNDIS | NCM;
    private static final int AP_OFF = 11, AP_ON = 13;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile boolean sHotspot; private static boolean sWatching; private static volatile long sShare;

    static void install(PixelKit.Kit k) throws Throwable {
        k.field(MANAGER, "sUsbOperationCount"); k.field(MANAGER + "$UsbHandler", "mConfigured"); k.methods(k.cls(MANAGER), "setCurrentFunctions", 2); k.methods(k.cls(MANAGER), "getCurrentFunctions", 0);
        k.before(MANAGER + "$UsbHandlerHal", "setEnabledFunctions", 3, new PixelKit.Call() { @Override public void run(Xp.Param p) { long was = (Long) p.args[0]; if (active() && (was & ~PLAIN) == 0 && (was & tether()) == 0) p.args[0] = was & ADB | tether(); } });
        k.hook(MANAGER + "$UsbHandler", "updateUsbStateBroadcastIfNeeded", 1, new PixelKit.Call() { @Override public void run(Xp.Param p) { if (both(p)) p.args[0] = (Long) p.args[0] | MTP; } }, new PixelKit.Call() { @Override public void run(Xp.Param p) { if (both(p) && Xp.getBooleanField(p.thisObject, "mConfigured")) files(1200); } });
        k.after(MANAGER + "$UsbHandler", "isUsbDataTransferActive", 1, new PixelKit.Call() { @Override public void run(Xp.Param p) { if (both(p)) p.setResult(true); } });
        if (k.place) MAIN.post(CHANGED);
    }

    private static boolean both(Xp.Param p) { return active() && !locked() && ((Long) p.args[0] & tether()) != 0; }
    private static boolean active() { return sHotspot && PixelKit.value(SHARE) != 0 && !AutoHotspot.car(); }
    private static boolean locked() { return ((KeyguardManager) PixelKit.sContext.getSystemService(Context.KEYGUARD_SERVICE)).isKeyguardLocked(); }
    private static long tether() {
        if (sShare != 0) return sShare;
        try { for (String s : (String[]) Xp.callMethod(PixelKit.sContext.getSystemService("tethering"), "getTetherableUsbRegexs")) if (s.contains("ncm")) return sShare = NCM; return sShare = RNDIS; } catch (Throwable t) { Health.problem(WHERE, "Tethering", String.valueOf(t)); return NCM; }
    }

    private static Object manager() throws Throwable { return Xp.getObjectField(Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "usb"), "mDeviceManager"); }
    private static void set(long functions) throws Throwable { Object m = manager(); java.lang.reflect.Field f = m.getClass().getDeclaredField("sUsbOperationCount"); f.setAccessible(true); Xp.callMethod(m, "setCurrentFunctions", functions, ((AtomicInteger) f.get(null)).incrementAndGet()); }
    private static long current() throws Throwable { return ((Number) Xp.callMethod(manager(), "getCurrentFunctions")).longValue(); }

    static final Runnable CHANGED = new Guarded() { @Override void go() throws Throwable {
        boolean want = PixelKit.value(SHARE) != 0; if (want == sWatching) return; Context c = PixelKit.sContext;
        if (want) { IntentFilter f = new IntentFilter("android.net.wifi.WIFI_AP_STATE_CHANGED"); f.addAction(Intent.ACTION_USER_PRESENT); c.registerReceiver(EVENTS, f, null, MAIN); sWatching = true; sHotspot = (Integer) Xp.callMethod(c.getSystemService(Context.WIFI_SERVICE), "getWifiApState") == AP_ON; if (sHotspot) share(); }
        else { c.unregisterReceiver(EVENTS); sWatching = false; if (sHotspot) back(); sHotspot = false; }
    } };
    private static final BroadcastReceiver EVENTS = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) {
        try {
            if (Intent.ACTION_USER_PRESENT.equals(i.getAction())) { if (active() && (current() & tether()) != 0) files(600); return; }
            int s = i.getIntExtra("wifi_state", 0); if (s == AP_ON && !sHotspot) { sHotspot = true; share(); } else if (s == AP_OFF && sHotspot) { sHotspot = false; back(); }
        } catch (Throwable t) { Health.problem(WHERE, "Hotspot", String.valueOf(t)); }
    } };

    private static void share() throws Throwable {
        if (!active()) return; long now = current(); if ((now & ~PLAIN) != 0) return; if ((now & tether()) == 0) set(tether()); else if (!locked()) files(600);
        MAIN.postDelayed(new Guarded() { @Override void go() throws Throwable { if (!active()) return; long got = current(); if ((got & ~PLAIN) == 0 && (got & tether()) == 0) Health.problem(WHERE, "Cable", "USB tethering didn't stay on with the hotspot (" + got + ")"); else Health.solved(WHERE, "Cable"); } }, 6000);
    }
    private static void back() throws Throwable { long now = current(); if ((now & (RNDIS | NCM)) != 0 && (now & ~PLAIN) == 0) set(locked() ? 0 : MTP); }

    private static void files(long wait) { MAIN.removeCallbacks(FILES); MAIN.postDelayed(FILES, wait); }
    private static final Runnable FILES = new Guarded() { @Override void go() {
        if (!active() || locked()) return; Intent i = new Intent(ADD).setComponent(new ComponentName(APP, "io.github.pixelsuite.PixelUsb$Root")); i.addFlags(Intent.FLAG_RECEIVER_FOREGROUND | Intent.FLAG_INCLUDE_STOPPED_PACKAGES); PixelKit.sContext.sendBroadcastAsUser(i, android.os.UserHandle.getUserHandleForUid(0));
    } };

    public static final class Root extends BroadcastReceiver {
        static final String STEP = "G=/config/usb_gadget/g1; C=$G/configs/b.1; F=\"$(ls -l $C)\"\n"
                + "case \"$F\" in *functions/ffs.mtp*) echo already; exit 0;; *functions/ncm*|*rndis*) ;; *) echo not sharing; exit 0;; esac\n"
                + "U=$(getprop sys.usb.controller); [ -z \"$U\" ] && U=$(ls /sys/class/udc | head -1)\n"
                + "H=$(pidof android.hardware.usb-service android.hardware.usb.gadget-service)\n"
                + "[ -n \"$H\" ] && { setsid sh -c \"sleep 8; kill -CONT $H\" </dev/null >/dev/null 2>&1 & kill -STOP $H; }\n"
                + "echo \"\" > $G/UDC; sleep 0.2; ln -s $G/functions/ffs.mtp $C/function8\n"
                + "case \"$F\" in *functions/ffs.adb*) ;; *) [ \"$(settings get global adb_enabled)\" = 1 ] && ln -s $G/functions/ffs.adb $C/function9;; esac\n"
                + "echo \"$U\" > $G/UDC || { rm $C/function8; echo \"$U\" > $G/UDC; echo failed; }\n"
                + "[ -n \"$H\" ] && kill -CONT $H; [ -n \"$(cat $G/UDC)\" ] && echo done\n";
        @Override public void onReceive(final Context c, Intent i) {
            final PendingResult wait = goAsync();
            new Thread(new Runnable() { @Override public void run() {
                try { List<String> said = io.github.pixelsuite.Root.run(STEP); if (said == null || said.contains("failed") || said.isEmpty()) Health.problem(WHERE, "Files", "Files couldn't be added next to tethering: " + said); else Health.solved(WHERE, "Files"); }
                catch (Throwable t) { Health.problem(WHERE, "Files", String.valueOf(t)); }
                finally { wait.finish(); }
            } }, "PixelSuiteUsb").start();
        }
    }
}
