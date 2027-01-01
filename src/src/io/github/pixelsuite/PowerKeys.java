package io.github.pixelsuite;

import android.content.Context;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.KeyEvent;

import java.lang.reflect.Field;

final class PowerKeys {
    private PowerKeys() {}
    private static final String ME = "PowerKeys", PWM = "com.android.server.policy.PhoneWindowManager", RULE = PWM + "$PowerKeyRule", ONE = "com.android.server.policy.SingleKeyGestureDetector";
    private static volatile int sDouble = 2; static volatile long sLaunched; private static Context sContext; private static Field sOwner; private static int sSeen;

    static void start(final Context c, ClassLoader cl) {
        if (sContext != null) return; sContext = c; read();
        c.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(Feature.FLASHLIGHT), false, new ContentObserver(new Handler(Looper.getMainLooper())) { @Override public void onChange(boolean self) { read(); } });

        Always.hook(ME, "Two presses", cl, PWM, "getMaxMultiPressPowerCount", 0, null, new PixelKit.Call() { @Override public void run(Xp.Param p) { if (waits()) p.setResult(Math.max(2, (Integer) p.getResult())); } });
        Always.hook(ME, "Key up", cl, RULE, "onKeyUp", 2, new PixelKit.Call() { @Override public void run(Xp.Param p) { if (waits()) p.setResult(null); } }, null);
        Always.hook(ME, "One press", cl, RULE, "onPress", 2, new PixelKit.Call() { @Override public void run(Xp.Param p) throws Throwable {
            if (!waits()) return; Object pwm = owner(p.thisObject); if (!Xp.getBooleanField(pwm, "mShouldEarlyShortPressOnPower")) return; Xp.callMethod(pwm, "powerPress", p.args[0], 1, p.args[1]); p.setResult(null);
        } }, null);
        Always.hook(ME, "Press", cl, PWM, "powerPress", 3, new PixelKit.Call() { @Override public void run(Xp.Param p) {
            int count = (Integer) p.args[1]; if (TouchLock.ended()) { p.setResult(null); return; } if (count == 2 && shortcut() && SystemClock.uptimeMillis() - sLaunched > 900) late();
        } }, null);
        Always.hook(ME, "Keys", cl, PWM, "interceptKeyBeforeQueueing", 2, new PixelKit.Call() { @Override public void run(Xp.Param p) { if (p.args[0] instanceof KeyEvent && TouchLock.key((KeyEvent) p.args[0])) p.setResult(0); } }, null);
        Always.open(ME, cl, RULE, "getMaxMultiPressCount"); Always.open(ME, cl, RULE, "onKeyGesture"); Always.open(ME, cl, RULE, "onMultiPress"); Always.open(ME, cl, ONE, "interceptKeyUp"); Always.open(ME, cl, ONE, "interceptKeyDown");
    }
    private static void read() { try { String v = Settings.Secure.getString(sContext.getContentResolver(), Feature.FLASHLIGHT); sDouble = v == null || v.isEmpty() ? 2 : Integer.parseInt(v); } catch (Throwable t) { sDouble = 2; } }
    private static boolean shortcut() { return sDouble != 2; }
    private static boolean waits() { return shortcut() || TouchLock.twice(); }
    private static Object owner(Object rule) throws Throwable {
        if (sOwner == null) { for (Field f : rule.getClass().getDeclaredFields()) if (f.getType().getName().equals(PWM)) { f.setAccessible(true); sOwner = f; } if (sOwner == null) throw new NoSuchFieldException("PowerKeyRule has no owner"); } return sOwner.get(rule);
    }

    private static void late() {
        try {
            Object g = Front.service("com.android.server.GestureLauncherService"); if (g == null || ((Number) Xp.getObjectField(g, "mPowerButtonConsecutiveTaps")).intValue() != 1) return; sLaunched = SystemClock.uptimeMillis();
            if (sDouble == 3) Xp.callMethod(g, "handleWalletGesture"); else Xp.callMethod(g, "handleCameraGesture", true, 1); Health.solved(ME, "Late press");
        } catch (Throwable t) { Health.problem(ME, "Late press", String.valueOf(t)); }
    }
}
