package io.github.pixelsuite;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;

final class LockAwake {
    private LockAwake() {}
    private static final int EVERY = 1000, STEP = 4000, LOCK_TIME = 10000; private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile long sTouched = -100000, sTold = -100000; private static volatile boolean sGoogle, sGoing; private static volatile Context sContext;

    static void touched(Context c) { if (c == null) return; sContext = c; long now = SystemClock.uptimeMillis(); sTouched = now; if (now - sTold >= EVERY) tell(now); }
    static void google(Context c, boolean open) { sGoogle = open; went(c, open); }
    static void widgets(Context c) { went(c, true); }
    private static boolean widgets() { try { return WidgetPanel.Lock.feedShowing() && !WidgetPanel.Lock.feedLeaving() && ((android.app.KeyguardManager) sContext.getSystemService(Context.KEYGUARD_SERVICE)).isKeyguardLocked(); } catch (Throwable t) { return false; } }
    private static void went(Context c, boolean open) { if (!open || c == null) return; touched(c); if (sGoing) return; sGoing = true; MAIN.postDelayed(HOLD, STEP); }
    private static final Runnable HOLD = new Guarded() { @Override void go() {
        if (!sGoogle && !widgets() || !((PowerManager) sContext.getSystemService(Context.POWER_SERVICE)).isInteractive()) { sGoing = false; return; }
        long now = SystemClock.uptimeMillis(); if (now - sTouched < stays() - LOCK_TIME) tell(now); MAIN.postDelayed(this, STEP);
    } };
    private static long stays() { return Math.max(LOCK_TIME, Settings.System.getLong(sContext.getContentResolver(), "screen_off_timeout", 30000)); }
    private static void tell(long now) {
        sTold = now; try { PowerManager.class.getMethod("userActivity", long.class, int.class, int.class).invoke(sContext.getSystemService(Context.POWER_SERVICE), now, 2, 0); }
        catch (Throwable t) { Health.problem("SideFeed", "Stays on", "The screen may turn off while you use a feed on the lock screen: " + (t.getCause() != null ? t.getCause() : t)); }
    }

    static void off(Context c) {
        if (sContext == null) return; boolean open = sGoogle || widgets(); sGoogle = false; if (!open) return; long idle = SystemClock.uptimeMillis() - sTouched;
        try { if (!Integer.valueOf(2).equals(PowerManager.class.getMethod("getLastSleepReason").invoke(c.getSystemService(Context.POWER_SERVICE)))) return; } catch (Throwable t) { Health.caught(t); return; }
        if (idle < stays() - LOCK_TIME) Health.problem("SideFeed", "Stays on", "The screen turned off " + idle / 1000 + " s after your last touch in a feed on the lock screen, although it's set to " + stays() / 1000 + " s"); else Health.solved("SideFeed", "Stays on");
    }
}
