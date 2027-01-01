package io.github.pixelsuite;

import android.app.KeyguardManager;
import android.content.Context;
import android.database.ContentObserver;
import android.media.AudioManager;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.PowerManager;
import android.os.SystemClock;
import android.os.Vibrator;
import android.provider.Settings;
import android.telecom.TelecomManager;
import android.view.Display;
import android.view.KeyEvent;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;

final class VolumeCamera {
    static final String KEY_LAUNCH_AT = "voldowncam_launch_at";

    static final String KEY_ACTION = "pixelsuite_voldown_action";

    private VolumeCamera() {}

    private static final String PWM = "com.android.server.policy.PhoneWindowManager";
    static final int SOURCE_POWER_DOUBLE_TAP = 1;
    private static final int WAKE_REASON_CAMERA_LAUNCH = 5;
    private static final long DOUBLE_PRESS_MS = 400L;
    private static final long WAKE_FALLBACK_MS = 600L;
    private static final long LOCK_WAIT_MS = 2500L, LOCK_POLL_MS = 50L;
    private static final int RESULT_CONSUMED = 0;

    private static ClassLoader sClassLoader;
    private static volatile boolean sInitDone;
    private static volatile boolean sEnabled = true, sTorch;

    private static long sLastDown;
    private static boolean sConsumingPress;

    static void installSystem(ClassLoader cl) {
        sClassLoader = cl;
        try {
            Class<?> pwm = Xp.findClass(PWM, cl);
            Xp.hookAllMethods(pwm, "interceptKeyBeforeQueueing", new Xp.Callback() {
                @Override
                protected void beforeHookedMethod(Xp.Param param) {
                    if (param.args.length == 0 || !(param.args[0] instanceof KeyEvent)) return;
                    KeyEvent ev = (KeyEvent) param.args[0];
                    if (ev.getKeyCode() != KeyEvent.KEYCODE_VOLUME_DOWN || TouchLock.holds()) return;
                    try {
                        if (onVolumeDown(param.thisObject, ev)) param.setResult(RESULT_CONSUMED);
                    } catch (Throwable t) {
                    }
                }
            });
        } catch (Throwable t) {
        }
    }

    private static boolean onVolumeDown(Object pwm, KeyEvent ev) {
        final Context ctx = context(pwm);
        if (ctx == null) return false;
        ensureInit(ctx);
        if (!sEnabled) {
            sConsumingPress = false;
            sLastDown = 0;
            return false;
        }

        if (ev.getAction() == KeyEvent.ACTION_DOWN && ev.getRepeatCount() == 0) {

            String why = blocked(ctx);
            sConsumingPress = why == null;
            long t = ev.getEventTime();
            if (!sConsumingPress) {
                if (!"screen on".equals(why)) trace("press ignored: " + why + (sLastDown != 0 ? " (" + (t - sLastDown) + " ms after the last press)" : ""));
                sLastDown = 0;
                return false;
            }
            if (sLastDown != 0 && t - sLastDown <= DOUBLE_PRESS_MS) {
                trace("double press (" + (t - sLastDown) + " ms): " + (sTorch ? "flashlight" : "camera"));
                sLastDown = 0;
                if (sTorch) toggleTorch(ctx); else launchCamera(pwm, ctx);
            } else {
                trace(sLastDown != 0 ? "press " + (t - sLastDown) + " ms after the last one: too slow (limit " + DOUBLE_PRESS_MS + " ms), counts as a first press" : "first press");
                sLastDown = t;
            }
            return true;
        }
        return sConsumingPress;
    }

    private static String blocked(Context ctx) {
        try {
            PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            if (pm == null) return "no power service";
            if (pm.isInteractive()) return "screen on";

            KeyguardManager km = (KeyguardManager) ctx.getSystemService(Context.KEYGUARD_SERVICE);
            if (km == null || !km.isKeyguardLocked()) return "not locked yet";

            AudioManager am = (AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (am != null && mediaPlaying(ctx, am)) return "media playing";
            return inCall(ctx, am) ? "in a call" : null;
        } catch (Throwable t) {
            return "error " + t;
        }
    }

    private static void trace(String s) { Health.trace("VolumeCamera", "vcam " + s); }

    private static boolean mediaPlaying(Context ctx, AudioManager am) {
        if (!am.isMusicActive()) return false;
        try {
            MediaSessionManager msm =
                    (MediaSessionManager) ctx.getSystemService(Context.MEDIA_SESSION_SERVICE);
            List<MediaController> sessions = msm == null ? null : msm.getActiveSessions(null);
            if (sessions != null && !sessions.isEmpty()) {
                for (MediaController c : sessions) {
                    PlaybackState st = c.getPlaybackState();
                    int state = st == null ? PlaybackState.STATE_NONE : st.getState();
                    if (state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING
                            || state == PlaybackState.STATE_FAST_FORWARDING
                            || state == PlaybackState.STATE_REWINDING) {
                        return true;
                    }
                }

                return false;
            }
        } catch (Throwable t) {
        }

        return true;
    }

    private static boolean inCall(Context ctx, AudioManager am) {
        try {
            TelecomManager tm = (TelecomManager) ctx.getSystemService(Context.TELECOM_SERVICE);
            if (tm != null && tm.isInCall()) return true;
        } catch (Throwable t) {
        }
        if (am == null) return false;
        int mode = am.getMode();
        if (mode == AudioManager.MODE_NORMAL) return false;
        if (mode != AudioManager.MODE_IN_COMMUNICATION) return true;
        try {
            Object recording = AudioManager.class.getMethod("getActiveRecordingConfigurations").invoke(am);
            return recording instanceof List && !((List<?>) recording).isEmpty();
        } catch (Throwable t) {
            return true;
        }
    }

    private static void toggleTorch(final Context ctx) {
        Torch.toggle(ctx, new Runnable() {
            @Override
            public void run() {
                Haptics.click(ctx);
            }
        });
    }

    static void wakeFor(Context ctx) { wake(ctx); }
    static void open(final Object pwm, final Context ctx) {
        Bg.handler().post(new Runnable() { @Override public void run() {
            boolean locked = false;
            try { locked = ((KeyguardManager) ctx.getSystemService(Context.KEYGUARD_SERVICE)).isKeyguardLocked(); } catch (Throwable ignored) { }
            if (pwm != null && locked) { openAwake(ctx, pwm, true); return; }
            wake(ctx);
            try {
                android.content.Intent i = new android.content.Intent("android.media.action.STILL_IMAGE_CAMERA").setPackage(PixelCamera.PACKAGE);
                if (i.resolveActivity(ctx.getPackageManager()) == null) i.setPackage(null);
                Context.class.getMethod("startActivityAsUser", android.content.Intent.class, android.os.UserHandle.class).invoke(ctx, i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK), android.os.UserHandle.class.getField("CURRENT").get(null));
            } catch (Throwable t) { trace("camera failed: " + t); startCamera(ctx); }
        } });
    }

    private static void launchCamera(Object pwm, final Context ctx) {
        Bg.handler().post(new Runnable() {
            @Override
            public void run() {
                Haptics.click(ctx);
            }
        });
        final Object policy = pwm;
        Bg.handler().post(new Runnable() {
            @Override
            public void run() {
                final KeyguardManager km = (KeyguardManager) ctx.getSystemService(Context.KEYGUARD_SERVICE);
                boolean secure = false, locked = false;
                try { secure = km != null && km.isDeviceSecure(); locked = km != null && km.isDeviceLocked(); } catch (Throwable ignored) { }
                trace("launch: secure " + secure + ", locked " + locked);
                if (!secure) { startCamera(ctx); return; }
                if (locked) { openAwake(ctx, policy, true); return; }
                if (!lockNow(policy)) { trace("launch stopped: couldn't lock first"); Health.problem("VolumeCamera", "camera not opened", "the phone could not be locked before opening the camera, so the camera was not opened"); return; }
                final long until = SystemClock.uptimeMillis() + LOCK_WAIT_MS;
                Bg.handler().postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        boolean now = false;
                        try { now = km.isDeviceLocked(); } catch (Throwable ignored) { }
                        if (now) { trace("locked, opening the camera"); openAwake(ctx, policy, true); return; }
                        if (SystemClock.uptimeMillis() < until) Bg.handler().postDelayed(this, LOCK_POLL_MS);
                        else trace("launch stopped: still not locked after " + LOCK_WAIT_MS + " ms");
                    }
                }, LOCK_POLL_MS);
            }
        });
    }

    private static boolean lockNow(Object pwm) {
        for (Class<?> k = pwm.getClass(); k != null; k = k.getSuperclass()) {
            for (Method m : k.getDeclaredMethods()) {
                if (!m.getName().equals("lockNow") || m.getParameterTypes().length != 1) continue;
                try {
                    m.setAccessible(true);
                    m.invoke(pwm, new Object[]{null});
                    return true;
                } catch (Throwable t) {
                    return false;
                }
            }
        }
        return false;
    }

    private static void startCamera(final Context ctx) {
        try {
            Settings.Global.putLong(ctx.getContentResolver(), KEY_LAUNCH_AT,
                    SystemClock.uptimeMillis());
        } catch (Throwable t) {
        }

        try {
            Class<?> local = Xp.findClass("com.android.server.LocalServices", sClassLoader);
            Class<?> sbmi = Xp.findClass(
                    "com.android.server.statusbar.StatusBarManagerInternal", sClassLoader);
            Object sbm = Xp.callStaticMethod(local, "getService", sbmi);
            if (sbm != null) {
                Xp.callMethod(sbm, "onCameraLaunchGestureDetected",
                        SOURCE_POWER_DOUBLE_TAP);
            } else trace("camera: no status bar service");
        } catch (Throwable t) {
            trace("camera failed: " + t);
        }

        wakeIfStillAsleep(ctx);
    }

    private static final long AWAKE_WAIT_MS = 600L, AWAKE_POLL_MS = 25L, AWAKE_BLIND_MS = 250L, RECOVER_SLEEP_MS = 700L;

    private static void openAwake(final Context ctx, final Object pwm, final boolean check) {
        wake(ctx);
        final long start = SystemClock.uptimeMillis();
        Bg.handler().postDelayed(new Runnable() {
            @Override public void run() {
                long waited = SystemClock.uptimeMillis() - start;
                int s = awake(ctx);
                if (s == 1) trace("screen awake, lock screen out of always-on after " + waited + " ms: opening the camera");
                else if (s == -1 && waited >= AWAKE_BLIND_MS) trace("screen awake after " + waited + " ms (always-on state not readable): opening the camera");
                else if (waited >= AWAKE_WAIT_MS) trace("still " + (s == 0 ? "asleep or on always-on" : "unknown") + " after " + waited + " ms: opening the camera anyway");
                else { wake(ctx); Bg.handler().postDelayed(this, AWAKE_POLL_MS); return; }
                startSecureCamera(ctx, pwm, check);
            }
        }, AWAKE_POLL_MS);
    }

    private static void wake(Context ctx) {
        try {
            PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            if (pm == null || pm.isInteractive()) return;
            PowerManager.class.getMethod("wakeUp", long.class, int.class, String.class)
                    .invoke(pm, SystemClock.uptimeMillis(), WAKE_REASON_CAMERA_LAUNCH, "io.github.pixelsuite:VOLUME_CAMERA");
        } catch (Throwable ignored) { }
    }

    private static void sleep(Context ctx) {
        try {
            PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            PowerManager.class.getMethod("goToSleep", long.class, int.class, int.class).invoke(pm, SystemClock.uptimeMillis(), 4, 0);
        } catch (Throwable t) { trace("screen off failed: " + t); }
    }

    private static int awake(Context ctx) {
        try {
            PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            if (pm == null || !pm.isInteractive()) return 0;
        } catch (Throwable t) { return -1; }
        Boolean aod = aodShowing();
        return aod == null ? -1 : aod ? 0 : 1;
    }

    private static Object sKeyguardController;
    private static Method sAodShowing;
    private static boolean sAodFailed;

    private static Boolean aodShowing() {
        if (sAodFailed) return null;
        try {
            if (sAodShowing == null) {
                Object atms = Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "activity_task");
                Object kc = null;
                for (Class<?> k = atms.getClass(); k != null && kc == null; k = k.getSuperclass()) {
                    try { java.lang.reflect.Field f = k.getDeclaredField("mKeyguardController"); f.setAccessible(true); kc = f.get(atms); } catch (NoSuchFieldException none) { }
                }
                Method m = kc.getClass().getDeclaredMethod("isAodShowing", int.class);
                m.setAccessible(true);
                sKeyguardController = kc;
                sAodShowing = m;
            }
            return (Boolean) sAodShowing.invoke(sKeyguardController, Display.DEFAULT_DISPLAY);
        } catch (Throwable t) {
            sAodFailed = true;
            trace("always-on state not readable: " + t);
            return null;
        }
    }

    private static void startSecureCamera(final Context ctx, final Object pwm, final boolean check) {
        startSecureCamera(ctx);
        if (!check || pwm == null) return;
        Bg.handler().postDelayed(new Runnable() {
            @Override public void run() {
                try {
                    PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
                    KeyguardManager km = (KeyguardManager) ctx.getSystemService(Context.KEYGUARD_SERVICE);
                    if (pm == null || !pm.isInteractive()) { trace("check: screen off, nothing to do"); return; }
                    if (km == null || !km.isKeyguardLocked()) { trace("check: lock screen gone, camera shown"); return; }
                    Object occ = Xp.callMethod(pwm, "isKeyguardOccluded");

                    if (Boolean.TRUE.equals(occ)) { trace("check: camera shown over the lock screen"); return; }

                    trace("check: camera hidden behind the lock screen, turning the screen off and on once");
                    sleep(ctx);
                    Bg.handler().postDelayed(new Runnable() { @Override public void run() { openAwake(ctx, pwm, false); } }, RECOVER_SLEEP_MS);

                    Bg.handler().postDelayed(new Runnable() { @Override public void run() {
                        try {
                            PowerManager pm2 = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
                            KeyguardManager km2 = (KeyguardManager) ctx.getSystemService(Context.KEYGUARD_SERVICE);
                            if (pm2 == null || !pm2.isInteractive() || km2 == null || !km2.isKeyguardLocked()) return;
                            if (Boolean.TRUE.equals(Xp.callMethod(pwm, "isKeyguardOccluded"))) { trace("check: camera shown after the screen went off and on"); return; }
                            Health.problem("VolumeCamera", "camera stayed hidden", "the camera was opened by the volume-down double press but was still behind the lock screen after the screen was turned off and on again");
                        } catch (Throwable t) { trace("second check failed: " + t); }
                    } }, RECOVER_SLEEP_MS + AWAKE_WAIT_MS + 1500);
                } catch (Throwable t) { trace("check failed: " + t); }
            }
        }, 1000);
    }

    private static void startSecureCamera(final Context ctx) {
        try {
            android.content.Intent i = new android.content.Intent("android.media.action.STILL_IMAGE_CAMERA_SECURE");
            android.content.pm.ActivityInfo ai = secureCamera(ctx, i);
            if (ai == null) { trace("secure camera: no camera app found"); Health.problem("VolumeCamera", "camera not opened", "no camera app answered the lock screen camera request"); return; }
            i.setClassName(ai.packageName, ai.name);
            i.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK | android.content.Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
            Object current = android.os.UserHandle.class.getField("CURRENT").get(null);
            Context.class.getMethod("startActivityAsUser", android.content.Intent.class, android.os.UserHandle.class).invoke(ctx, i, current);
        } catch (Throwable t) {
            trace("secure camera failed: " + t);
            Health.problem("VolumeCamera", "camera not opened", "the lock screen camera could not be started: " + t);
            return;
        }
        try {
            PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
            if (pm != null && !pm.isInteractive()) {
                PowerManager.class.getMethod("wakeUp", long.class, int.class, String.class)
                        .invoke(pm, SystemClock.uptimeMillis(), WAKE_REASON_CAMERA_LAUNCH,
                                "io.github.pixelsuite:VOLUME_CAMERA");
            }
        } catch (Throwable t) {
        }
    }

    private static android.content.pm.ActivityInfo secureCamera(Context ctx, android.content.Intent i) {
        List<android.content.pm.ResolveInfo> all = ctx.getPackageManager().queryIntentActivities(i, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY);
        if (all == null || all.isEmpty()) return null;
        android.content.pm.ActivityInfo system = null, first = null;
        for (android.content.pm.ResolveInfo r : all) {
            android.content.pm.ActivityInfo a = r.activityInfo;
            if (a == null || "android".equals(a.packageName)) continue;
            if ("com.google.android.GoogleCamera".equals(a.packageName)) return a;
            if (first == null) first = a;
            if (system == null && a.applicationInfo != null && (a.applicationInfo.flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0) system = a;
        }
        return system != null ? system : first;
    }

    private static void wakeIfStillAsleep(final Context ctx) {
        Bg.handler().postDelayed(new Runnable() {
            @Override
            public void run() {
                try {
                    PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
                    if (pm == null || pm.isInteractive()) return;
                    PowerManager.class.getMethod("wakeUp", long.class, int.class, String.class)
                            .invoke(pm, SystemClock.uptimeMillis(), WAKE_REASON_CAMERA_LAUNCH,
                                    "io.github.pixelsuite:VOLUME_CAMERA");
                } catch (Throwable t) {
                }
            }
        }, WAKE_FALLBACK_MS);
    }

    private static void ensureInit(final Context ctx) {
        if (sInitDone) return;
        synchronized (VolumeCamera.class) {
            if (sInitDone) return;
            try {
                read(ctx);
                ContentObserver o = new ContentObserver(Bg.handler()) {
                    @Override
                    public void onChange(boolean selfChange) {
                        read(ctx);
                    }
                };
                ctx.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(Feature.VOLDOWN_CAMERA), false, o);
                ctx.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(KEY_ACTION), false, o);
                sInitDone = true;
            } catch (Throwable t) {
            }
        }
    }

    static boolean isEnabled(Context ctx) {
        return !"off".equals(action(ctx));
    }

    private static void read(Context ctx) {
        String a = action(ctx);
        sEnabled = !"off".equals(a);
        sTorch = "flashlight".equals(a);
    }

    static String action(Context ctx) {
        String a = null;
        try { a = Settings.Secure.getString(ctx.getContentResolver(), KEY_ACTION); } catch (Throwable ignored) { }
        boolean on = Feature.on(ctx, Feature.VOLDOWN_CAMERA);
        if (!on) return "off";
        return "flashlight".equals(a) ? "flashlight" : "camera";
    }

    private static Context context(Object pwm) {
        try {
            Object c = Xp.getObjectField(pwm, "mContext");
            if (c instanceof Context) return (Context) c;
        } catch (Throwable ignored) { }
        return null;
    }

    private static final String CALLBACKS =
            "com.android.systemui.statusbar.phone.CentralSurfacesCommandQueueCallbacks";
    private static final long MARK_WINDOW_MS = 3000L;

    private static volatile boolean sSuppress;

    static void installSystemUi(ClassLoader cl) {
        final Class<?> callbacks;
        try {
            callbacks = Xp.findClass(CALLBACKS, cl);
        } catch (Throwable t) {
            return;
        }
        try {
            Xp.hookAllMethods(callbacks, "onCameraLaunchGestureDetected",
                    new Xp.Callback() {
                        @Override
                        protected void beforeHookedMethod(Xp.Param param) {
                            sSuppress = isOurLaunch(param.thisObject);
                        }

                        @Override
                        protected void afterHookedMethod(Xp.Param param) {
                            sSuppress = false;
                        }
                    });

            Xp.Callback skipWhileSuppressed = new Xp.Callback() {
                @Override
                protected void beforeHookedMethod(Xp.Param param) {
                    if (sSuppress) param.setResult(null);
                }
            };
            Xp.hookAllMethods(callbacks, "vibrateForCameraGesture", skipWhileSuppressed);
            for (Method m : Vibrator.class.getDeclaredMethods()) {
                if (m.getName().equals("vibrate") && !Modifier.isAbstract(m.getModifiers())) {
                    Xp.hookMethod(m, skipWhileSuppressed);
                }
            }
        } catch (Throwable t) {
        }
    }

    private static boolean isOurLaunch(Object callbacks) {
        try {
            Context ctx = (Context) Xp.getObjectField(callbacks, "mContext");
            long at = Settings.Global.getLong(ctx.getContentResolver(), KEY_LAUNCH_AT, 0L);
            long age = SystemClock.uptimeMillis() - at;
            return at > 0 && age >= 0 && age <= MARK_WINDOW_MS;
        } catch (Throwable t) {
            return false;
        }
    }
}
