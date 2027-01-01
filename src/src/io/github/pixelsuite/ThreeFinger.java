package io.github.pixelsuite;

import android.content.Context;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.view.Display;
import android.view.InputChannel;
import android.view.InputEvent;
import android.view.InputEventReceiver;
import android.view.MotionEvent;

import java.lang.reflect.Method;

import io.github.libxposed.api.XposedInterface;

final class ThreeFinger {
    private ThreeFinger() {}

    private static final String PWM = "com.android.server.policy.PhoneWindowManager";
    private static final String LISTENER =
            "com.android.server.wm.SystemGesturesPointerEventListener";

    private static final int FINGERS = 3;
    private static final long SWIPE_TIMEOUT_MS = 1500L;
    private static final long COOLDOWN_MS = 1200L;
    private static final float DISTANCE_FRACTION = 0.06f;
    private static final float MIN_DISTANCE_DP = 48f;
    private static final float EACH_FRACTION = 0.35f;
    private static final float VERTICAL_RATIO = 1.2f;

    private static final int TAKE_SCREENSHOT_FULLSCREEN = 1;
    private static final int SCREENSHOT_VENDOR_GESTURE = 6;

    private static ClassLoader sClassLoader;
    private static volatile boolean sEnabled = true;
    private static volatile boolean sInitDone;
    private static volatile boolean sMonitorActive;
    private static volatile boolean sUseFallback;
    private static volatile Object sFallbackHook;
    private static HandlerThread sThread;

    private static Context sContext;
    private static Object sScreenshotHelper;
    private static Handler sWorker;
    private static float sMinDistancePx;

    private static Object sInputMonitor;
    private static InputChannel sInputChannel;
    private static Receiver sReceiver;

    static void installSystem(ClassLoader cl) {
        sClassLoader = cl;
        try {
            Xp.hookAllMethods(Xp.findClass(PWM, cl), "systemBooted",
                    new Xp.Callback() {
                        @Override
                        protected void afterHookedMethod(Xp.Param param) {
                            Context ctx = null;
                            try {
                                ctx = (Context) Xp.getObjectField(
                                        param.thisObject, "mContext");
                            } catch (Throwable ignored) { }
                            init(ctx);
                        }
                    });

            installFallback();
        } catch (Throwable t) {
        }
        cropAlone(cl);
    }

    private static void cropAlone(ClassLoader cl) {
        String missing = null;
        try {
            Class<?> policy = Xp.findClass("com.android.server.wm.DisplayPolicy", cl); policy.getDeclaredField("mFocusedWindow");
            if (Xp.hookAllMethods(policy, "requestTransientBars", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
                if (!sHold) return;
                try {
                    Object window = Xp.getObjectField(p.thisObject, "mFocusedWindow"); if (window == null) return;
                    if (PixelCrop.TITLE.contentEquals(((android.view.WindowManager.LayoutParams) Xp.getObjectField(window, "mAttrs")).getTitle())) p.setResult(null);
                } catch (Throwable t) { Health.problem("kit_hold_crop", "Top edge", "Notifications may still open while you crop: " + t); }
            } }).size() == 0) missing = "requestTransientBars";
        } catch (Throwable t) { missing = String.valueOf(t); }
        if (missing == null) Health.solved("kit_hold_crop", "Top edge"); else Health.problem("kit_hold_crop", "Top edge", "Notifications may still open while you crop, this part of Android changed: " + missing);
    }

    private static synchronized void installFallback() {
        if (sFallbackHook != null) return;
        try {
            for (Object h : Xp.hookAllMethods(Xp.findClass(LISTENER, sClassLoader),
                    "onPointerEvent", new Xp.Callback() {
                        @Override
                        protected void afterHookedMethod(Xp.Param param) {
                            if (sMonitorActive) return;
                            if (param.args.length == 0
                                    || !(param.args[0] instanceof MotionEvent)) {
                                return;
                            }
                            if (!sInitDone) init(systemContext());
                            if (!sUseFallback || sMonitorActive) return;
                            try {
                                Detector.FALLBACK.onTouch((MotionEvent) param.args[0], false);
                            } catch (Throwable t) {
                            }
                        }
                    })) {
                sFallbackHook = h;
            }
        } catch (Throwable t) {
        }
    }

    private static synchronized void removeFallback() {
        Object h = sFallbackHook;
        if (h == null) return;
        sFallbackHook = null;
        try {
            if (h instanceof XposedInterface.HookHandle) ((XposedInterface.HookHandle) h).unhook();
        } catch (Throwable t) {
        }
    }

    private static synchronized void init(Context ctx) {
        if (sInitDone || ctx == null) return;
        try {
            sContext = ctx;
            DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
            float byFraction = dm.heightPixels * DISTANCE_FRACTION;
            float byDp = MIN_DISTANCE_DP * dm.density;
            sMinDistancePx = Math.max(byDp, Math.min(byFraction, dm.heightPixels * 0.12f));

            sScreenshotHelper = Xp.findClass(
                    "com.android.internal.util.ScreenshotHelper", sClassLoader)
                    .getConstructor(Context.class).newInstance(ctx);

            HandlerThread t = new HandlerThread("3FingerShot");
            t.start();
            sThread = t;
            sWorker = new Handler(t.getLooper());

            sEnabled = isEnabled(ctx);
            ctx.getContentResolver().registerContentObserver(
                    Settings.Secure.getUriFor(Feature.THREE_FINGER), false,
                    new ContentObserver(sWorker) {
                        @Override
                        public void onChange(boolean selfChange) {
                            sEnabled = isEnabled(sContext);
                            updateMonitor();
                        }
                    });
            sHold = hold(ctx);
            ctx.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(PixelCrop.KEY), false, new ContentObserver(sWorker) {
                @Override public void onChange(boolean selfChange) { sHold = hold(sContext); updateMonitor(); }
            });
            sInitDone = true;

            sWorker.post(new Runnable() {
                @Override
                public void run() {
                    updateMonitor();
                }
            });
        } catch (Throwable t) {
        }
    }

    private static volatile boolean sHold;
    private static final long HOLD_MS = 700L; private static final float HOLD_DP = 18f;
    private static boolean hold(Context c) { return Settings.Secure.getInt(c.getContentResolver(), PixelCrop.KEY, 0) == 1; }
    private static void crop() {
        long id = android.os.Binder.clearCallingIdentity();
        try { sContext.sendBroadcastAsUser(new android.content.Intent(PixelCrop.SHOW).setPackage("com.android.systemui").putExtras(link()).addFlags(android.content.Intent.FLAG_RECEIVER_FOREGROUND), android.os.UserHandle.getUserHandleForUid(0)); Health.solved("kit_hold_crop", "Hold"); }
        catch (Throwable t) { Health.problem("kit_hold_crop", "Hold", String.valueOf(t)); } finally { android.os.Binder.restoreCallingIdentity(id); }
    }

    static final String LINK = "link"; private static IBinder sSink; private static final float[] sFrom = new float[4], sBox = new float[4]; private static boolean sUp; private static final android.os.Binder sLink = new android.os.Binder() {
        @Override protected boolean onTransact(int code, android.os.Parcel in, android.os.Parcel out, int flags) throws android.os.RemoteException { if (code != 1) return super.onTransact(code, in, out, flags); IBinder b = in.readStrongBinder(); synchronized (sFrom) { sSink = b; tell(); } return true; }
    };
    private static android.os.Bundle link() { android.os.Bundle b = new android.os.Bundle(); b.putBinder(LINK, sLink); return b; }
    private static void tell() {
        IBinder to = sSink; if (to == null) return; android.os.Parcel p = android.os.Parcel.obtain();
        try { p.writeFloatArray(sFrom); p.writeFloatArray(sBox); p.writeInt(sUp ? 1 : 0); to.transact(1, p, null, IBinder.FLAG_ONEWAY); } catch (Throwable t) { sSink = null; Health.problem("kit_hold_crop", "Drag", "The area doesn't follow the three fingers: " + t); } finally { p.recycle(); }
    }
    private static void track(MotionEvent e, boolean first, boolean up) {
        synchronized (sFrom) {
            if (!up || first) { float l = Float.MAX_VALUE, t = l, r = -l, b = -l; for (int i = 0; i < e.getPointerCount(); i++) { l = Math.min(l, e.getX(i)); r = Math.max(r, e.getX(i)); t = Math.min(t, e.getY(i)); b = Math.max(b, e.getY(i)); } sBox[0] = l; sBox[1] = t; sBox[2] = r; sBox[3] = b; }
            if (first) { System.arraycopy(sBox, 0, sFrom, 0, 4); sSink = null; } sUp = up; if (!first) tell(); if (up) sSink = null;
        }
    }

    private static void updateMonitor() {
        if (sEnabled || sHold) {
            if (!sMonitorActive) createMonitor(sContext, sThread);
            if (sMonitorActive) {
                sUseFallback = false;
                removeFallback();
            } else {
                sUseFallback = true;
                installFallback();
            }
        } else {
            disposeMonitor();
            sUseFallback = false;
            removeFallback();
        }
    }

    private static void createMonitor(Context ctx, HandlerThread thread) {
        Object monitor = null;
        try {
            Object im = ctx.getSystemService(Context.INPUT_SERVICE);
            monitor = Xp.callMethod(im, "monitorGestureInput",
                    "ThreeFingerScreenshot", Display.DEFAULT_DISPLAY);
            InputChannel channel = (InputChannel) Xp.callMethod(monitor, "getInputChannel");
            Receiver receiver = new Receiver(channel, thread);
            sInputMonitor = monitor;
            sInputChannel = channel;
            sReceiver = receiver;
            sMonitorActive = true;
        } catch (Throwable t) {
            sMonitorActive = false;
            if (monitor != null) {
                try {
                    Xp.callMethod(monitor, "dispose");
                } catch (Throwable ignored) { }
            }
        }
    }

    private static void disposeMonitor() {
        if (!sMonitorActive) return;
        sMonitorActive = false;
        Object monitor = sInputMonitor;
        Receiver receiver = sReceiver;
        sInputMonitor = null;
        sInputChannel = null;
        sReceiver = null;
        Detector.MONITOR.reset();
        try {
            if (receiver != null) receiver.dispose();
        } catch (Throwable ignored) { }
        try {
            if (monitor != null) Xp.callMethod(monitor, "dispose");
        } catch (Throwable t) {
        }
    }

    static void pilfer() {
        InputChannel channel = sInputChannel;
        Object monitor = sInputMonitor;
        if (channel == null || monitor == null) return;
        try {
            IBinder token = channel.getToken();
            Object im = sContext.getSystemService(Context.INPUT_SERVICE);
            Xp.callMethod(im, "pilferPointers", token);
            return;
        } catch (Throwable ignored) { }
        try {
            Xp.callMethod(monitor, "pilferPointers");
        } catch (Throwable t) {
        }
    }

    private static final class Receiver extends InputEventReceiver {
        Receiver(InputChannel channel, HandlerThread thread) {
            super(channel, thread.getLooper());
        }

        @Override
        public void onInputEvent(InputEvent event) {
            try {
                if (event instanceof MotionEvent) {
                    Detector.MONITOR.onTouch((MotionEvent) event, true);
                }
            } catch (Throwable t) {
            } finally {
                finishInputEvent(event, false);
            }
        }
    }

    private static final class Detector {
        static final Detector MONITOR = new Detector();
        static final Detector FALLBACK = new Detector();

        private static final int MAX = 12;
        private final int[] mId = new int[MAX];
        private final float[] mDownX = new float[MAX];
        private final float[] mDownY = new float[MAX];
        private int mCount;
        private long mThreeAt;
        private boolean mPilfered;
        private boolean mFired;
        private long mLastShotAt;

        void onTouch(MotionEvent ev, boolean canPilfer) {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    reset();
                    capture(ev, ev.getActionIndex());
                    break;

                case MotionEvent.ACTION_POINTER_DOWN:
                    capture(ev, ev.getActionIndex());
                    if (ev.getPointerCount() == FINGERS && mThreeAt == 0) {
                        mThreeAt = ev.getEventTime();
                        if (canPilfer && (sEnabled || sHold) && !mPilfered) {
                            mPilfered = true;
                            pilfer();
                        }
                        if (sHold) { if (mLast != null) mLast.recycle(); mLast = MotionEvent.obtain(ev); sWorker.removeCallbacks(mHeld); sWorker.postDelayed(mHeld, HOLD_MS); }
                    } else sWorker.removeCallbacks(mHeld);
                    mFingers = ev.getPointerCount();
                    break;

                case MotionEvent.ACTION_POINTER_UP:
                    sWorker.removeCallbacks(mHeld);
                    if (mAreas) { mAreas = false; track(ev, false, true); }
                    break;

                case MotionEvent.ACTION_MOVE:
                    if (mAreas) { if (ev.getPointerCount() == FINGERS) track(ev, false, false); break; }
                    if (sHold && mThreeAt != 0 && !mFired && moved(ev)) sWorker.removeCallbacks(mHeld);
                    if (sEnabled && !mFired && mThreeAt != 0
                            && ev.getPointerCount() == FINGERS) {
                        detect(ev);
                    }
                    break;

                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (mAreas) { mAreas = false; track(ev, false, true); }
                    reset();
                    break;
            }
        }

        private void detect(MotionEvent ev) {
            long now = ev.getEventTime();
            if (now - mThreeAt > SWIPE_TIMEOUT_MS) return;
            float sumY = 0, sumX = 0;
            for (int p = 0; p < FINGERS; p++) {
                int slot = indexOf(ev.getPointerId(p));
                if (slot < 0) return;
                float dy = ev.getY(p) - mDownY[slot];
                float dx = Math.abs(ev.getX(p) - mDownX[slot]);
                if (dy < sMinDistancePx * EACH_FRACTION) return;
                sumY += dy; sumX += dx;
            }
            float dy = sumY / FINGERS, dx = sumX / FINGERS;
            if (dy < sMinDistancePx) return;
            if (dy < dx * VERTICAL_RATIO) return;
            mFired = true;
            if (now - mLastShotAt < COOLDOWN_MS) return;
            mLastShotAt = now;
            takeScreenshot();
        }

        private int mFingers; private boolean mAreas; private MotionEvent mLast;
        private final Runnable mHeld = new Runnable() { @Override public void run() { if (mFired || mThreeAt == 0 || mFingers != FINGERS || !sHold) return; mFired = true; if (mLast != null) { mAreas = true; track(mLast, true, false); mLast.recycle(); mLast = null; } crop(); } };
        private boolean moved(MotionEvent ev) {
            float far = HOLD_DP * sContext.getResources().getDisplayMetrics().density;
            for (int i = 0; i < ev.getPointerCount(); i++) { int slot = indexOf(ev.getPointerId(i)); if (slot >= 0 && Math.hypot(ev.getX(i) - mDownX[slot], ev.getY(i) - mDownY[slot]) > far) return true; }
            return false;
        }

        private void reset() {
            sWorker.removeCallbacks(mHeld); mAreas = false; if (mLast != null) { mLast.recycle(); mLast = null; }
            mCount = 0;
            mThreeAt = 0;
            mPilfered = false;
            mFired = false;
        }

        private void capture(MotionEvent ev, int index) {
            if (mCount >= MAX) return;
            int id = ev.getPointerId(index);
            if (indexOf(id) >= 0) return;
            mId[mCount] = id;
            mDownX[mCount] = ev.getX(index);
            mDownY[mCount] = ev.getY(index);
            mCount++;
        }

        private int indexOf(int id) {
            for (int i = 0; i < mCount; i++) if (mId[i] == id) return i;
            return -1;
        }
    }

    static void screenshot(Context ctx) {
        init(ctx);
        takeScreenshot();
    }

    private static void takeScreenshot() {
        final Object helper = sScreenshotHelper;
        final Handler h = sWorker;
        if (helper == null || h == null) {
            return;
        }
        h.post(new Runnable() {
            @Override
            public void run() {
                try {
                    Class<?> consumer = Class.forName("java.util.function.Consumer");
                    Object request = buildRequest();
                    if (request != null) {
                        helper.getClass().getMethod("takeScreenshot",
                                request.getClass(), Handler.class, consumer)
                                .invoke(helper, request, h, null);
                        return;
                    }
                    helper.getClass().getMethod("takeScreenshot",
                            int.class, int.class, Handler.class, consumer)
                            .invoke(helper, TAKE_SCREENSHOT_FULLSCREEN, SCREENSHOT_VENDOR_GESTURE,
                                    h, null);
                } catch (Throwable t) {
                }
            }
        });
    }

    private static Object buildRequest() {
        try {
            Class<?> builderCls = Xp.findClass(
                    "com.android.internal.util.ScreenshotRequest$Builder", sClassLoader);
            Object builder = builderCls.getConstructor(int.class, int.class)
                    .newInstance(TAKE_SCREENSHOT_FULLSCREEN, SCREENSHOT_VENDOR_GESTURE);
            Method build = builderCls.getMethod("build");
            return build.invoke(builder);
        } catch (Throwable t) {
            return null;
        }
    }

    private static Context systemContext() {
        try {
            Class<?> at = Xp.findClass("android.app.ActivityThread", sClassLoader);
            Object thread = Xp.callStaticMethod(at, "currentActivityThread");
            Object ctx = Xp.callMethod(thread, "getSystemContext");
            if (ctx instanceof Context) return (Context) ctx;
        } catch (Throwable ignored) { }
        return null;
    }

    static boolean isEnabled(Context ctx) {
        return Feature.on(ctx, Feature.THREE_FINGER);
    }
}
