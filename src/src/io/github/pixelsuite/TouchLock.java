package io.github.pixelsuite;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.hardware.input.InputManager;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.AudioPlaybackConfiguration;
import android.os.Binder;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.InputDevice;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

final class TouchLock {
    private TouchLock() {}
    static final String KEY = PixelKit.PREFIX + "touch_lock", NOW = "pixelsuite_touch_lock_now", CALLS = "pixelsuite_touch_lock_calls", AWAKE = "pixelsuite_awake_now";
    private static Handler sHandler; private static Context sContext; private static final ArrayList<Integer> sOff = new ArrayList<Integer>(); private static boolean sLocked; private static PowerManager.WakeLock sStay, sAwake; private static long sAt;

    static void start(final Context c) {
        if (sHandler != null) return;
        HandlerThread t = new HandlerThread("PixelSuiteTouch"); t.start(); sHandler = new Handler(t.getLooper()); sContext = c;
        put(NOW, 0); put(AWAKE, 0);
        ContentObserver watch = new ContentObserver(sHandler) { @Override public void onChange(boolean self) { sync(); } };
        c.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(NOW), false, watch);
        c.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(AWAKE), false, watch);
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        c.registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { if (sLocked && (way("touch_power") || !any())) { put(NOW, 0); sync(); } if (get(AWAKE) == 1) { put(AWAKE, 0); sync(); } } }, f, null, sHandler);
        ((AudioManager) c.getSystemService(Context.AUDIO_SERVICE)).registerAudioPlaybackCallback(new AudioManager.AudioPlaybackCallback() {
            @Override public void onPlaybackConfigChanged(List<AudioPlaybackConfiguration> all) {
                try { ringing(all); } catch (Throwable t) { Health.problem("kit_touch_lock", "Calls", String.valueOf(t)); }
            }
            private void ringing(List<AudioPlaybackConfiguration> all) {
                if (!sLocked || android.os.SystemClock.uptimeMillis() - sAt < 800) return;
                for (AudioPlaybackConfiguration a : all) { int use = a.getAudioAttributes().getUsage(); if (use == AudioAttributes.USAGE_ALARM || use == AudioAttributes.USAGE_NOTIFICATION_RINGTONE && get(CALLS, 1) == 1) { put(NOW, 0); sync(); return; } }
            }
        }, sHandler);
    }

    static final Runnable KEYS = new Runnable() { @Override public void run() { } };
    private static int sLast, sEat; private static long sLastAt; private static volatile long sEndedAt = -10000;
    private static boolean way(String name) { return PixelKit.value(PixelKit.PREFIX + name) != 0; }
    private static boolean any() { return way("touch_power") || way("touch_power_twice") || way("touch_up_twice") || way("touch_down_twice"); }
    static boolean holds() { return sLocked; }
    static boolean ended() { return android.os.SystemClock.uptimeMillis() - sEndedAt < 900; }
    static boolean twice() { return sLocked && way("touch_power_twice"); }
    static boolean key(android.view.KeyEvent e) {
        int k = e.getKeyCode(); if (e.getAction() == android.view.KeyEvent.ACTION_UP) { if (k != sEat) return false; sEat = 0; return true; }
        if (k == sEat && e.getRepeatCount() > 0) { if (!sLater) return true; sHandler.removeCallbacks(ONE); sLater = false; sEat = 0; return false; }
        if (!sLocked || e.getAction() != android.view.KeyEvent.ACTION_DOWN || e.getRepeatCount() > 0) return false; boolean again = sLast == k && e.getEventTime() - sLastAt <= 450; sLast = k; sLastAt = e.getEventTime();
        if (k == android.view.KeyEvent.KEYCODE_POWER) { if (way("touch_power") || !any() || again && way("touch_power_twice")) end(); }
        else if (k == android.view.KeyEvent.KEYCODE_VOLUME_UP && way("touch_up_twice") || k == android.view.KeyEvent.KEYCODE_VOLUME_DOWN && way("touch_down_twice")) {
            sEat = k; sHandler.removeCallbacks(ONE); if (again) { sLater = false; end(); } else { sLater = true; sStep = k == android.view.KeyEvent.KEYCODE_VOLUME_UP ? 1 : -1; sHandler.postDelayed(ONE, 460); } return true;
        }
        return false;
    }

    private static volatile boolean sLater; private static int sStep;
    private static final Runnable ONE = new Guarded() { @Override void go() { if (!sLater) return; sLater = false; ((AudioManager) sContext.getSystemService(Context.AUDIO_SERVICE)).adjustSuggestedStreamVolume(sStep, AudioManager.USE_DEFAULT_STREAM_TYPE, AudioManager.FLAG_SHOW_UI); } };
    private static void end() { sEndedAt = android.os.SystemClock.uptimeMillis(); sHandler.postAtFrontOfQueue(new Guarded() { @Override void go() { put(NOW, 0); sync(); } }); }
    private static int get(String key) { return get(key, 0); }
    private static int get(String key, int or) { return Settings.Secure.getInt(sContext.getContentResolver(), key, or); }
    private static void put(String key, int v) { long id = Binder.clearCallingIdentity(); try { if (get(key) != v) Settings.Secure.putInt(sContext.getContentResolver(), key, v); } catch (Throwable t) { Health.caught(t); } finally { Binder.restoreCallingIdentity(id); } }

    private static void sync() {
        try {
            boolean want = get(NOW) == 1 && PixelKit.value(KEY) != 0;
            if (want && !sLocked) lock(); else if (!want && sLocked) unlock();
            boolean awake = get(AWAKE) == 1; if (sAwake == null) sAwake = lock("PixelSuite:awake");
            if (awake && !sAwake.isHeld()) sAwake.acquire(); else if (!awake && sAwake.isHeld()) sAwake.release();
        } catch (Throwable t) { Health.problem("kit_touch_lock", "Switch", String.valueOf(t)); }
    }
    @SuppressWarnings("deprecation") private static PowerManager.WakeLock lock(String tag) { PowerManager.WakeLock w = ((PowerManager) sContext.getSystemService(Context.POWER_SERVICE)).newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK, tag); w.setReferenceCounted(false); return w; }

    private static void lock() {
        InputManager im = (InputManager) sContext.getSystemService(Context.INPUT_SERVICE); sOff.clear();
        for (int id : im.getInputDeviceIds()) {
            InputDevice d = im.getInputDevice(id); if (d == null || d.isVirtual() || !d.supportsSource(InputDevice.SOURCE_TOUCHSCREEN) || Boolean.TRUE.equals(external(d))) continue;
            Xp.callMethod(im, "disableInputDevice", id); sOff.add(id);
        }
        if (sOff.isEmpty()) { put(NOW, 0); Health.problem("kit_touch_lock", "Touch screen", "The touch screen wasn't found"); return; }
        Health.solved("kit_touch_lock", "Touch screen"); sLocked = true; sAt = android.os.SystemClock.uptimeMillis();
        if (sStay == null) sStay = lock("PixelSuite:touchlock"); sStay.acquire();
        say(way("touch_power") || !any() ? "Touch is locked. Press the power button to unlock it" : way("touch_power_twice") ? "Touch is locked. Press the power button twice to unlock it" : way("touch_up_twice") ? "Touch is locked. Press volume up twice to unlock it" : "Touch is locked. Press volume down twice to unlock it");
    }
    private static Boolean external(InputDevice d) { try { return (Boolean) Xp.callMethod(d, "isExternal"); } catch (Throwable t) { return false; } }
    private static void unlock() {
        InputManager im = (InputManager) sContext.getSystemService(Context.INPUT_SERVICE); Throwable bad = null;
        for (int id : sOff) try { Xp.callMethod(im, "enableInputDevice", id); } catch (Throwable t) { bad = t; }
        sOff.clear(); sLocked = false; if (sStay != null && sStay.isHeld()) sStay.release();
        if (bad != null) Health.problem("kit_touch_lock", "Unlock", String.valueOf(bad));
        say("Touch works again");
    }
    private static void say(final String text) { Handler ui = new Handler(android.os.Looper.getMainLooper()); ui.post(new Guarded() { @Override void go() { try { Toast.makeText(sContext, I18n.cs(text), Toast.LENGTH_LONG).show(); } catch (Throwable t) { Health.caught(t); } } }); }

    static void check(PixelKit.Kit k) { k.methods(k.cls("com.android.server.input.InputManagerService"), "disableInputDevice", 1); k.methods(k.cls("com.android.server.input.InputManagerService"), "enableInputDevice", 1); }
}
