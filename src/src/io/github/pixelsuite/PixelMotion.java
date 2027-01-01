package io.github.pixelsuite;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.TriggerEvent;
import android.hardware.TriggerEventListener;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.PowerManager;
import android.os.SystemClock;

final class PixelMotion {
    private PixelMotion() {}
    static final String SHAKE = PixelKit.PREFIX + "shake_light", TWIST = PixelKit.PREFIX + "twist_camera", LEVEL = PixelKit.PREFIX + "motion_level";
    private static final long OPEN_MS = 8000, LONGEST_MS = 90000;
    private static Handler sHandler; private static SensorManager sSensors; private static Context sContext; private static PowerManager.WakeLock sHold;
    private static boolean sScreen, sFast, sTurn, sGate; private static long sUntil, sSince; private static Sensor sWrist;
    private static final Shake SHAKES = new Shake(); private static final Twist TWISTS = new Twist();

    static void start(Context c) {
        if (sHandler != null) return;
        HandlerThread t = new HandlerThread("PixelSuiteMotion"); t.start(); sHandler = new Handler(t.getLooper()); sContext = c;
        sSensors = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE); PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
        sHold = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "PixelSuite:motion"); sHold.setReferenceCounted(false); sScreen = pm.isInteractive();
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF); f.addAction(Intent.ACTION_SCREEN_ON); f.setPriority(IntentFilter.SYSTEM_HIGH_PRIORITY);
        c.registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { sScreen = Intent.ACTION_SCREEN_ON.equals(i.getAction()); if (!sScreen) { sSince = SystemClock.elapsedRealtime(); sUntil = sSince + OPEN_MS; } sync(); } }, f, null, sHandler);
        sHandler.post(SYNC);
    }
    private static final Runnable SYNC = new Guarded() { @Override void go() { sync(); } };
    static final Runnable CHANGED = new Guarded() { @Override void go() { if (sHandler != null) sHandler.post(SYNC); } };

    private static void sync() {
        try {
            sHandler.removeCallbacks(SYNC);
            boolean shake = PixelKit.value(SHAKE) != 0, twist = PixelKit.value(TWIST) != 0; long left = sUntil - SystemClock.elapsedRealtime(); boolean open = sScreen || left > 0;
            fast(shake && open); turn(twist && open); wrist(twist);
            gate((shake || twist) && !sScreen);
            if (!sScreen && open && (shake || twist)) { sHold.acquire(left + 500); sHandler.postDelayed(SYNC, left + 50); } else if (sHold.isHeld()) sHold.release();
        } catch (Throwable t) { Health.problem(PixelKit.value(SHAKE) != 0 ? "kit_shake_light" : "kit_twist_camera", "Sensors", String.valueOf(t)); }
    }
    private static void fast(boolean want) {
        if (want == sFast) return;
        if (want) { Sensor s = sSensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER); if (s == null || !sSensors.registerListener(LISTEN, s, 10000, sHandler)) { Health.problem("kit_shake_light", "Sensor", "The motion sensor didn't start"); return; } SHAKES.clear(); sHeard = 0; Health.solved("kit_shake_light", "Sensor"); sHandler.postDelayed(HEARD, 3000); }
        else sSensors.unregisterListener(LISTEN, sSensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER));
        sFast = want;
    }
    private static int sHeard;
    private static final Runnable HEARD = new Guarded() { @Override void go() { if (!sFast || !sScreen) return; if (sHeard < 20) Health.problem("kit_shake_light", "Silent", "The motion sensor started but only " + sHeard + " readings came in 3 seconds"); else Health.solved("kit_shake_light", "Silent"); } };
    private static void turn(boolean want) {
        if (want == sTurn) return;
        if (want) { Sensor s = sSensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE); if (s == null || !sSensors.registerListener(LISTEN, s, 10000, sHandler)) { Health.problem("kit_twist_camera", "Sensor", "The turning sensor didn't start"); return; } TWISTS.clear(); Health.solved("kit_twist_camera", "Sensor"); }
        else sSensors.unregisterListener(LISTEN, sSensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE));
        sTurn = want;
    }
    private static void wrist(boolean want) {
        if (want == (sWrist != null)) return;
        if (!want) { sSensors.unregisterListener(LISTEN, sWrist); sWrist = null; return; }
        for (Sensor s : sSensors.getSensorList(Sensor.TYPE_ALL)) if ("com.google.sensor.double_twist".equals(s.getStringType()) && s.isWakeUpSensor() && sSensors.registerListener(LISTEN, s, SensorManager.SENSOR_DELAY_NORMAL, sHandler)) { sWrist = s; return; }
    }

    private static void gate(boolean want) {
        if (want == sGate) return;
        sGate = want; int n = 0;
        for (int type : new int[]{22, 25, 17}) {
            Sensor s = sSensors.getDefaultSensor(type, true); if (s == null) s = sSensors.getDefaultSensor(type); if (s == null || !s.isWakeUpSensor()) continue;
            n++;
            if (s.getReportingMode() == Sensor.REPORTING_MODE_ONE_SHOT) { if (want) sSensors.requestTriggerSensor(ONCE, s); else sSensors.cancelTriggerSensor(ONCE, s); }
            else if (want) sSensors.registerListener(LISTEN, s, SensorManager.SENSOR_DELAY_NORMAL, sHandler); else sSensors.unregisterListener(LISTEN, s);
        }
        if (want && n == 0) Health.problem("kit_shake_light", "Screen off", "No low-power motion sensor: the gesture works only while the screen is on");
    }
    private static void opened() { if (sScreen) return; long now = SystemClock.elapsedRealtime(); if (now > sUntil) sSince = now; sUntil = now + OPEN_MS; sync(); }
    private static void moving() { long now = SystemClock.elapsedRealtime(); if (sScreen || sUntil - now > OPEN_MS / 2 || now - sSince > LONGEST_MS) return; sUntil = now + OPEN_MS; sync(); }
    private static final TriggerEventListener ONCE = new TriggerEventListener() { @Override public void onTrigger(final TriggerEvent e) { sHandler.post(new Guarded() { @Override void go() { opened(); if (sGate) sSensors.requestTriggerSensor(ONCE, e.sensor); } }); } };
    private static final SensorEventListener LISTEN = new SensorEventListener() {
        @Override public void onAccuracyChanged(Sensor s, int a) { }
        @Override public void onSensorChanged(SensorEvent e) {
            int type = e.sensor.getType();
            if (type == Sensor.TYPE_ACCELEROMETER) { sHeard++; if (SHAKES.add(e.timestamp / 1000000L, e.values[0], e.values[1], e.values[2], level() * (sScreen ? 1f : 1.2f))) act(SHAKE); else if (SHAKES.force > 4f) moving(); }
            else if (type == Sensor.TYPE_GYROSCOPE) { if (TWISTS.add(e.timestamp / 1000000L, e.values[0], e.values[1], e.values[2], level())) twisted(); else if (Math.abs(e.values[1]) > 2f) moving(); }
            else if (sWrist != null && type == sWrist.getType()) twisted();
            else opened();
        }
    };
    private static long sTwisted;
    private static void twisted() { long now = SystemClock.elapsedRealtime(); if (now - sTwisted < 1200) return; sTwisted = now; act(TWIST); }
    static float level() { int v = PixelKit.value(LEVEL); return v == 1 ? 0.7f : v == 2 ? 1.45f : 1f; }

    static final class Shake {
        private static final float START = 10f, NEXT = 5f; private static final long LONGEST = 430;
        private float gx, gy, gz, ux, uy, uz, peak; private long last, turned; private int strokes; private boolean on; float force;
        void clear() { last = 0; on = false; strokes = 0; force = 0; }
        boolean add(long t, float x, float y, float z, float k) {
            if (last == 0 || t - last > 400 || t < last) { gx = x; gy = y; gz = z; last = t; on = false; force = 0; return false; }
            float a = Math.min(1f, (t - last) / (on ? 1400f : 260f)); last = t; gx += (x - gx) * a; gy += (y - gy) * a; gz += (z - gz) * a;
            float dx = x - gx, dy = y - gy, dz = z - gz; force = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (on && t - turned > LONGEST) on = false;
            if (!on) { if (force < START * k) return false; on = true; strokes = 1; turned = t; aim(dx, dy, dz); return false; }
            float along = dx * ux + dy * uy + dz * uz;
            if (along > peak) { if (strokes == 1) aim(dx, dy, dz); else peak = along; turned = t; return false; }
            if (-along < Math.max(NEXT * k, peak * 0.3f)) return false;
            aim(dx, dy, dz); turned = t; strokes++;
            if (strokes < 4) return false;
            strokes = 0; return true;
        }
        private void aim(float x, float y, float z) { float f = Math.max(0.001f, (float) Math.sqrt(x * x + y * y + z * z)); ux = x / f; uy = y / f; uz = z / f; peak = f; }
    }
    static final class Twist {
        private long first, turn; private int count, sign;
        void clear() { count = 0; }
        boolean add(long t, float x, float y, float z, float k) {
            if (count > 0 && t - turn > 560) count = 0;
            float want = (count == 0 ? 3.6f : 2.4f) * k; if (Math.abs(y) < want || Math.abs(y) < 1.15f * Math.max(Math.abs(x), Math.abs(z))) return false;
            int s = y > 0 ? 1 : -1; if (count > 0 && s == sign) { turn = t; return false; }
            if (count == 0) first = t; sign = s; turn = t; count++;
            if (t - first > 2200) { count = 1; first = t; return false; }
            if (count < 4) return false;
            count = 0; return true;
        }
    }

    static int sUsed;
    private static void act(final String key) {
        final int what = PixelKit.value(key); if (what == 0) return; final boolean shake = SHAKE.equals(key);
        if (sScreen) { run(what, shake); return; }
        uncovered(new Guarded() { @Override void go() throws Throwable { PixelMotion.run(what, shake); } });
    }
    static void run(int what, boolean shake) {
        String part = shake ? "kit_shake_light" : "kit_twist_camera"; sUsed++;
        try { if (what == (shake ? 1 : 2)) light(); else Front.toggle(sContext, what == 3, part); } catch (Throwable t) { Health.problem(part, "Open", String.valueOf(t)); }
    }
    static void light() { Haptics.click(sContext); Torch.toggle(sContext, null); }

    private static void uncovered(final Runnable go) {
        final Sensor s = sSensors.getDefaultSensor(Sensor.TYPE_PROXIMITY, true); if (s == null) { go.run(); return; }
        final boolean[] done = new boolean[1];
        final SensorEventListener near = new SensorEventListener() {
            @Override public void onAccuracyChanged(Sensor x, int a) { }
            @Override public void onSensorChanged(SensorEvent e) { if (done[0]) return; done[0] = true; sSensors.unregisterListener(this); if (e.values[0] >= Math.min(5f, s.getMaximumRange())) go.run(); }
        };
        if (!sSensors.registerListener(near, s, 0, sHandler)) { go.run(); return; }
        sHandler.postDelayed(new Guarded() { @Override void go() { if (done[0]) return; done[0] = true; sSensors.unregisterListener(near); go.run(); } }, 350);
    }
}
