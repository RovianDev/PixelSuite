package io.github.pixelsuite;

import android.app.KeyguardManager;
import android.content.Context;
import android.os.SystemClock;
import android.view.View;

import java.lang.reflect.Field;

final class LockChipTap {
    private LockChipTap() { }

    private static final long GAP = 400L;
    static final String OPEN_AT_KEY = "pixelsuite_chip_open_at";
    private static Field sInfo, sClick;

    static void installSystemUi(ClassLoader cl) {
        Class<?> util = Xp.findClass("com.google.android.systemui.smartspace.BcSmartSpaceUtil", cl);
        if (util == null) return;
        Xp.Callback wrap = new Xp.Callback() {
            @Override protected void afterHookedMethod(Xp.Param p) {
                try {
                    if (p.args.length == 0 || !(p.args[0] instanceof View)) return;
                    View v = (View) p.args[0];
                    View.OnClickListener now = listener(v);
                    if (now == null || now instanceof Later) return;
                    v.setOnClickListener(new Later(now));
                    View.OnTouchListener touch = touchListener(v);
                    if (!(touch instanceof Watch)) v.setOnTouchListener(new Watch(touch));
                } catch (Throwable ignored) { }
            }
        };
        Xp.hookAllMethods(util, "setOnClickListener", wrap);
        Xp.hookAllMethods(util, "setOnClickListener$1", wrap);
    }

    private static View.OnClickListener listener(View v) throws Exception {
        if (sInfo == null) { sInfo = View.class.getDeclaredField("mListenerInfo"); sInfo.setAccessible(true); }
        Object info = sInfo.get(v);
        if (info == null) return null;
        if (sClick == null) { sClick = info.getClass().getDeclaredField("mOnClickListener"); sClick.setAccessible(true); }
        return (View.OnClickListener) sClick.get(info);
    }

    private static Field sTouch;

    private static View.OnTouchListener touchListener(View v) throws Exception {
        if (sInfo == null) { sInfo = View.class.getDeclaredField("mListenerInfo"); sInfo.setAccessible(true); }
        Object info = sInfo.get(v);
        if (info == null) return null;
        if (sTouch == null) { sTouch = info.getClass().getDeclaredField("mOnTouchListener"); sTouch.setAccessible(true); }
        return (View.OnTouchListener) sTouch.get(info);
    }

    private static volatile long sDownAt;
    private static volatile boolean sDownAsleep;

    private static boolean startedAsleep(Context c) {
        return sDownAsleep && SystemClock.uptimeMillis() - sDownAt <= 1500L && Feature.on(c, Feature.TAP_CHECK);
    }

    private static final class Watch implements View.OnTouchListener {
        final View.OnTouchListener real;

        Watch(View.OnTouchListener real) { this.real = real; }

        @Override public boolean onTouch(View v, android.view.MotionEvent e) {
            if (e.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
                sDownAt = e.getEventTime();
                boolean asleep = false;
                try {
                    android.os.PowerManager pm = (android.os.PowerManager) v.getContext().getSystemService(Context.POWER_SERVICE);
                    asleep = pm != null && !pm.isInteractive();
                } catch (Throwable ignored) { }
                sDownAsleep = asleep;
            }
            return real != null && real.onTouch(v, e);
        }
    }

    private static boolean dozing(Context c) {
        try {
            if (!Feature.on(c, Feature.TAP_CHECK)) return false;
            android.os.PowerManager pm = (android.os.PowerManager) c.getSystemService(Context.POWER_SERVICE);
            return pm != null && !pm.isInteractive();
        } catch (Throwable t) {
            return false;
        }
    }

    private static volatile int sOffs;
    private static boolean sWatching;

    private static void watchOff(Context c) {
        if (sWatching) return;
        sWatching = true;
        try {
            android.content.BroadcastReceiver r = new android.content.BroadcastReceiver() {
                @Override public void onReceive(Context x, android.content.Intent i) { sOffs++; }
            };
            android.content.IntentFilter f = new android.content.IntentFilter(android.content.Intent.ACTION_SCREEN_OFF);
            Context app = c.getApplicationContext() != null ? c.getApplicationContext() : c;
            try {
                Context.class.getMethod("registerReceiver", android.content.BroadcastReceiver.class, android.content.IntentFilter.class, int.class).invoke(app, r, f, 2);
            } catch (NoSuchMethodException e) {
                app.registerReceiver(r, f);
            }
        } catch (Throwable ignored) { }
    }

    private static boolean needsPin(Context c) {
        try {
            KeyguardManager k = (KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE);
            return k != null && k.isDeviceLocked();
        } catch (Throwable t) {
            return true;
        }
    }

    private static boolean waiting(Context c) {
        try {
            if (!Feature.on(c, Feature.TAP_CHECK) || Feature.on(c, Feature.LOCK_SHORTCUTS)) return false;
            KeyguardManager k = (KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE);
            return k != null && k.isKeyguardLocked();
        } catch (Throwable t) {
            return false;
        }
    }

    private static final class Later implements View.OnClickListener {
        final View.OnClickListener real;
        Runnable pending;
        long at;

        Later(View.OnClickListener real) { this.real = real; }

        @Override public void onClick(final View v) {
            if (dozing(v.getContext()) || startedAsleep(v.getContext())) { if (pending != null) { v.removeCallbacks(pending); pending = null; } return; }
            if (!waiting(v.getContext())) { real.onClick(v); return; }
            if (needsPin(v.getContext())) { if (pending != null) { v.removeCallbacks(pending); pending = null; } return; }
            watchOff(v.getContext());
            long now = SystemClock.uptimeMillis();
            if (pending != null && now - at <= GAP) {
                v.removeCallbacks(pending);
                pending = null;
                return;
            }
            at = now;
            final int offs = sOffs;
            final Runnable run = new Runnable() {
                @Override public void run() {
                    if (pending != this) return;
                    pending = null;
                    if (sOffs != offs || dozing(v.getContext()) || needsPin(v.getContext())) return;
                    try { android.provider.Settings.Global.putLong(v.getContext().getContentResolver(), OPEN_AT_KEY, SystemClock.uptimeMillis()); } catch (Throwable ignored) { }
                    try { real.onClick(v); } catch (Throwable ignored) { }
                }
            };
            pending = run;
            v.postDelayed(run, GAP);
        }
    }
}
