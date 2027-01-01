package io.github.pixelsuite;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Binder;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcel;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SurfaceControl;

import java.util.Arrays;

final class CarPhoneHost {
    private CarPhoneHost() {}
    static final int ASK = 0x48584350, OPEN = 1, TOUCH = 2, BUTTON = 3, TURN = 4, STAY = 5, CLOSE = 6; static final String HEALTH = "kit_auto_phone";
    private static final long REST = 45000;
    private static volatile int sFriend = -1;
    private static PowerManager.WakeLock sAwake; private static Object sWindows; private static boolean sTurned, sWasFrozen; private static int sWas;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Runnable GONE = () -> { try { close(); } catch (Throwable t) { Health.problem(HEALTH, "Close", String.valueOf(t)); } };

    static void system(final PixelKit.Kit k) {
        if (k.place) MAIN.postDelayed(CarPhoneHost::entry, 20000);
        k.methods(k.cls("com.android.server.wm.WindowManagerService"), "onTransact", 4);
    }

    static void listen(ClassLoader cl) {
        try {
            if (Xp.hookAllMethods(Class.forName("com.android.server.wm.WindowManagerService", false, cl), "onTransact", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) throws Throwable { answer(p); } }).isEmpty()) throw new NoSuchMethodException("onTransact"); Health.solved(AutoPairs.HEALTH, "Listens");
        } catch (Throwable t) { Health.problem(AutoPairs.HEALTH, "Listens", "Two apps side by side and the live card don't open in your car: this Android changed: " + t); }
    }
    private static void answer(Xp.Param p) throws Throwable {
        if (!Integer.valueOf(ASK).equals(p.args[0])) return;
        p.setResult(true); Parcel in = (Parcel) p.args[1], out = (Parcel) p.args[2]; int uid = Binder.getCallingUid(); long id = Binder.clearCallingIdentity();
        try {
            Context c = PixelKit.sContext;
            int what = in.readInt(); if (uid != sFriend) { String[] who = c.getPackageManager().getPackagesForUid(uid); if (who == null) return; if (Arrays.asList(who).contains("io.github.roviandev.pixelsuite")) sFriend = uid; else if (what == CarSplitHost.FITS && Arrays.asList(who).contains(TubeShorts.APP)) { CarSplitHost.fits(TubeShorts.APP); return; } else if (what == CarTypeHost.SAVE_KEY && Arrays.asList(who).contains(CarBoardLangs.GBOARD_PKG)) {   } else if (!Arrays.asList(who).contains(AutoAny.CAR) || what != CarSplitHost.DISCARD && what != CarSplitHost.ADD && what != CarSplitHost.BRING && what != CarSplitHost.TAPPED && what < CarCardHost.OPEN) return; }
            sWindows = p.thisObject; if (what < CarSplitHost.OPEN && what != CLOSE && PixelKit.value(AutoAny.PHONE) == 0) return;
            if (what >= CarTypeHost.OPEN) CarTypeHost.on(p.thisObject, c, uid, what, in, out);
            else if (what >= CarCardHost.OPEN) CarCardHost.on(c, what, in, out);
            else if (what >= CarSplitHost.OPEN) CarSplitHost.on(p.thisObject, what, in, out);
            else if (what == TOUCH) touch(c, in);
            else if (what == BUTTON) button(c, in.readInt());
            else if (what == TURN) turn(c);
            else if (what == STAY) stay(c, false);
            else if (what == CLOSE) { MAIN.removeCallbacks(GONE); close(); }
            else if (what == OPEN && out != null) {
                SurfaceControl s = SurfaceControl.class.getConstructor().newInstance(); boolean ok = Boolean.TRUE.equals(Xp.callMethod(p.thisObject, "mirrorDisplay", 0, s)) && Boolean.TRUE.equals(Xp.callMethod(s, "isValid"));
                out.writeInt(ok ? 1 : 0); if (ok) { s.writeToParcel(out, 0); s.release(); stay(c, true); Health.solved(HEALTH, "Picture"); } else Health.problem(HEALTH, "Picture", "Android didn't give the phone's picture");
            }
        } finally { Binder.restoreCallingIdentity(id); }
    }

    static void entry() {
        try {
            int want = PixelKit.value(AutoAny.PHONE) != 0 ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DEFAULT; PackageManager pm = PixelKit.sContext.getPackageManager(); ComponentName me = new ComponentName("io.github.roviandev.pixelsuite", "io.github.pixelsuite.CarPhone");
            if (pm.getComponentEnabledSetting(me) != want) pm.setComponentEnabledSetting(me, want, PackageManager.DONT_KILL_APP);
            Health.solved(HEALTH, "Entry");
        } catch (Throwable t) { Health.problem(HEALTH, "Entry", "My phone isn't in your car's app list: " + t); }
    }
    private static void touch(Context c, Parcel in) {
        MotionEvent e = MotionEvent.CREATOR.createFromParcel(in); e.setSource(InputDevice.SOURCE_TOUCHSCREEN); Xp.callMethod(e, "setDisplayId", 0);
        if (Boolean.TRUE.equals(Xp.callMethod(c.getSystemService(Context.INPUT_SERVICE), "injectInputEvent", e, 0))) Health.solved(HEALTH, "Touch"); else if (e.getActionMasked() == MotionEvent.ACTION_DOWN) Health.problem(HEALTH, "Touch", "The phone doesn't take touches from the car");
        e.recycle();
    }

    private static void button(final Context c, final int key) {
        if (key != KeyEvent.KEYCODE_BACK && key != KeyEvent.KEYCODE_HOME && key != KeyEvent.KEYCODE_APP_SWITCH) return;
        try { Object tasks = Class.forName("android.app.ActivityTaskManager").getMethod("getService").invoke(null); Xp.callMethod(tasks, "focusTopTask", 0); Health.solved(HEALTH, "Buttons"); } catch (Throwable t) { Health.problem(HEALTH, "Buttons", "Home may leave the phone's app drawer open: " + t); }
        MAIN.postDelayed(() -> { long now = SystemClock.uptimeMillis(); for (int a = 0; a < 2; a++) { KeyEvent e = new KeyEvent(now, now + a * 30, a, key, 0, 0, -1, 0, KeyEvent.FLAG_FROM_SYSTEM, InputDevice.SOURCE_KEYBOARD); Xp.callMethod(e, "setDisplayId", 0); Xp.callMethod(c.getSystemService(Context.INPUT_SERVICE), "injectInputEvent", e, 0); } }, 60);
    }

    private static synchronized void turn(Context c) {
        if (!sTurned) {
            sWasFrozen = Boolean.TRUE.equals(Xp.callMethod(sWindows, "isDisplayRotationFrozen", 0)); sWas = android.provider.Settings.System.getInt(c.getContentResolver(), "user_rotation", 0);
            frozen(1); sTurned = true; Health.solved(HEALTH, "Turn");
        } else upright();
    }
    private static void frozen(int to) { for (java.lang.reflect.Method m : sWindows.getClass().getDeclaredMethods()) if (m.getName().equals("freezeDisplayRotation")) { try { m.setAccessible(true); if (m.getParameterTypes().length == 3) m.invoke(sWindows, 0, to, "PixelSuite"); else m.invoke(sWindows, 0, to); return; } catch (Throwable t) { Health.problem(HEALTH, "Turn", String.valueOf(t)); return; } } Health.problem(HEALTH, "Turn", "The phone can't be turned from the car"); }
    private static synchronized void upright() {
        if (!sTurned) return; sTurned = false; frozen(sWas); if (sWasFrozen) return;
        for (java.lang.reflect.Method m : sWindows.getClass().getDeclaredMethods()) if (m.getName().equals("thawDisplayRotation")) try { m.setAccessible(true); if (m.getParameterTypes().length == 2) m.invoke(sWindows, 0, "PixelSuite"); else m.invoke(sWindows, 0); return; } catch (Throwable t) { Health.problem(HEALTH, "Turn", String.valueOf(t)); return; }
    }

    @SuppressWarnings("deprecation") private static synchronized void stay(Context c, boolean wake) {
        MAIN.removeCallbacks(GONE); MAIN.postDelayed(GONE, REST);
        if (wake && sAwake != null) { if (sAwake.isHeld()) sAwake.release(); sAwake = null; }
        if (sAwake == null) { sAwake = ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).newWakeLock(PowerManager.SCREEN_DIM_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP, "PixelSuite:CarPhone"); sAwake.setReferenceCounted(false); }
        sAwake.acquire(REST);
    }

    static boolean shown() { PowerManager.WakeLock w = sAwake; return w != null && w.isHeld(); }
    private static synchronized void close() { if (sAwake != null && sAwake.isHeld()) sAwake.release(); sAwake = null; upright(); }
}
