package io.github.pixelsuite;

import android.content.Context;
import android.hardware.display.DisplayManager;
import android.os.IBinder;
import android.os.PowerManager;
import android.view.Display;

final class AutoQuiet {
    private AutoQuiet() {}
    private static final String HEALTH = "AutoBoth", PART = "No vibration", CAR = "com.google.android.projection.gearhead";
    private static final int ALARM = 17, RING = 33, NOTE = 49, HARDWARE = 50, REQUEST = 65;
    private static volatile Context sContext; private static Object sWindows; private static volatile int sQuiet;

    static void start(Context c, ClassLoader cl) {
        try {
            sContext = c; Class<?> k = Xp.findClass("com.android.server.vibrator.VibratorManagerService", cl); int n = 0; if (k == null) throw new ClassNotFoundException("VibratorManagerService");
            for (String m : new String[] { "vibrate", "performHapticFeedback", "performHapticFeedbackForInputDevice" }) {
                final boolean feedback = !m.equals("vibrate");
                n += Xp.hookAllMethods(k, m, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
                    try { if (fromCar(p.args, feedback)) { p.setResult(null); if (sQuiet++ == 0) Health.solved(HEALTH, PART); } } catch (Throwable t) { Health.problem(HEALTH, PART, "Your phone may vibrate for what you do on your car's screen: " + t); }
                } }).size();
            }
            if (n < 2) throw new NoSuchMethodException("vibrate");
        } catch (Throwable t) { Health.problem(HEALTH, PART, "Your phone may vibrate for what you do on your car's screen: " + t); }
    }

    private static boolean fromCar(Object[] args, boolean feedback) throws Exception {
        if (!PixelKit.sMember) return false; String who = null; Object attrs = null, effect = null;
        for (Object a : args) { if (a == null) continue; if (who == null && a instanceof String) who = (String) a; String n = a.getClass().getName(); if (n.equals("android.os.VibrationAttributes")) attrs = a; else if (n.startsWith("android.os.CombinedVibration")) effect = a; }
        if (!feedback) {
            int use = attrs == null ? 0 : (Integer) Xp.callMethod(attrs, "getUsage"); if (use == ALARM || use == RING || use == NOTE || use == REQUEST || use == HARDWARE) return false;

            if (use == 0 && effect != null) { long ms = ((Number) Xp.callMethod(effect, "getDuration")).longValue(); if (ms < 0 || ms > 1000) return false; }
        }
        if (!connected()) return false;
        if (CAR.equals(who) || CarPhoneHost.shown()) return true;
        if (sWindows == null) sWindows = Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "window");
        int top = ((Number) Xp.getObjectField(Xp.getObjectField(sWindows, "mRoot"), "mTopFocusedDisplayId")).intValue(); if (top > 0 && car(top)) return true;
        return !((PowerManager) sContext.getSystemService(Context.POWER_SERVICE)).isInteractive();
    }
    private static Display[] all() { return ((DisplayManager) sContext.getSystemService(Context.DISPLAY_SERVICE)).getDisplays("android.hardware.display.category.ALL_INCLUDING_DISABLED"); }
    private static boolean mine(Display d) { if (d.getDisplayId() == 0) return false; if (d.getName().startsWith("NativeDisplay:")) return true; try { return CAR.equals(Xp.callMethod(d, "getOwnerPackageName")); } catch (Throwable older) { return false; } }
    private static boolean connected() { for (Display d : all()) if (mine(d)) return true; return false; }
    private static boolean car(int id) { for (Display d : all()) if (d.getDisplayId() == id) return mine(d); return false; }
}
