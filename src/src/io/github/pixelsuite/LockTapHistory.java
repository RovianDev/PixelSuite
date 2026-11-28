package io.github.pixelsuite;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.ViewConfiguration;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Set;

final class LockTapHistory {
    private LockTapHistory() { }

    private static final long GAP = 400L, TAP_MAX = 400L, WAIT_MAX = 1500L;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static long gDown, gEnd;
    private static float gX, gY, gMove;
    private static boolean gTap;
    private static Waiting sWait;
    private static boolean sReplay;
    private static float sSlop = -1f, sNear = -1f;
    private static long sOnAt;
    private static boolean sOn;

    static void install(ClassLoader cl) {
        Class<?> data = Xp.findClass("com.android.systemui.classifier.FalsingDataProvider", cl);
        Class<?> history = Xp.findClass("com.android.systemui.classifier.HistoryTracker", cl);
        if (data == null || history == null) return;
        Set<Object> seen = Xp.hookAllMethods(data, "onMotionEvent", new Xp.Callback() {
            @Override protected void afterHookedMethod(Xp.Param p) {
                try { if (p.args.length == 1 && p.args[0] instanceof MotionEvent) track((MotionEvent) p.args[0]); } catch (Throwable ignored) { }
            }
        });
        if (seen.isEmpty()) return;
        Xp.hookAllMethods(history, "addResults", new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) {
                if (sReplay) return;
                try { if (decide(p)) p.setResult(null); } catch (Throwable ignored) { }
            }
        });
    }

    private static void track(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                gDown = e.getEventTime(); gEnd = 0; gX = e.getRawX(); gY = e.getRawY(); gMove = 0f; gTap = true;
                Waiting w = sWait;
                if (w != null && gDown - w.up >= 0 && gDown - w.up <= GAP) w.held = true;
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
                gTap = false;
                break;
            case MotionEvent.ACTION_MOVE:
                gMove = Math.max(gMove, Math.max(Math.abs(e.getRawX() - gX), Math.abs(e.getRawY() - gY)));
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                gEnd = e.getEventTime();
                break;
            default:
                break;
        }
    }

    private static boolean decide(Xp.Param p) {
        Waiting w = sWait;
        if (p.args.length != 2 || !(p.args[0] instanceof Collection) || !(p.args[1] instanceof Long) || !(p.method instanceof Method)) {
            if (w != null) { sWait = null; MAIN.removeCallbacks(w); replay(w); }
            return false;
        }
        Context c = context();
        long end = (Long) p.args[1];
        boolean tap = gTap && gEnd == end && end - gDown >= 0 && end - gDown <= TAP_MAX && gMove <= slop(c);
        boolean pairs = tap && w != null && gDown - w.up >= 0 && gDown - w.up <= GAP && near(c, w.x, w.y, gX, gY);
        if (w != null) {
            sWait = null;
            MAIN.removeCallbacks(w);
            if (!pairs) replay(w);
        }
        boolean unused = unclassified((Collection<?>) p.args[0]);
        if (pairs) return unused;
        if (!tap || !unused || !on(c)) return false;
        Waiting n = new Waiting(p.thisObject, (Method) p.method, p.args.clone(), end, gX, gY);
        sWait = n;
        MAIN.postDelayed(n, GAP + 20L);
        return true;
    }

    private static boolean unclassified(Collection<?> results) {
        try {
            if (results.size() != 1) return false;
            Object r = results.iterator().next();
            return Boolean.TRUE.equals(Xp.callMethod(r, "isFalse")) && "unclassified".equals(Xp.callMethod(r, "getReason"));
        } catch (Throwable t) {
            return false;
        }
    }

    private static void replay(Waiting w) {
        sReplay = true;
        try {
            w.method.setAccessible(true);
            w.method.invoke(w.tracker, w.args);
        } catch (Throwable ignored) {
        } finally {
            sReplay = false;
        }
    }

    private static final class Waiting implements Runnable {
        final Object tracker; final Method method; final Object[] args; final long up; final float x, y;
        boolean held;

        Waiting(Object tracker, Method method, Object[] args, long up, float x, float y) {
            this.tracker = tracker; this.method = method; this.args = args; this.up = up; this.x = x; this.y = y;
        }

        @Override public void run() {
            if (sWait != this) return;
            long left = up + WAIT_MAX - SystemClock.uptimeMillis();
            if (held && left > 0) { MAIN.postDelayed(this, left); return; }
            sWait = null;
            replay(this);
        }
    }

    private static boolean on(Context c) {
        long now = SystemClock.uptimeMillis();
        if (sOnAt == 0 || now - sOnAt > 1000L) {
            sOnAt = now;
            sOn = c != null && Feature.on(c, Feature.TAP_CHECK);
        }
        return sOn;
    }

    private static float slop(Context c) {
        if (sSlop < 0f) {
            try { sSlop = 2f * ViewConfiguration.get(c).getScaledTouchSlop(); } catch (Throwable t) { sSlop = 48f; }
        }
        return sSlop;
    }

    private static boolean near(Context c, float ax, float ay, float bx, float by) {
        if (sNear < 0f) {
            try { sNear = ViewConfiguration.get(c).getScaledDoubleTapSlop(); } catch (Throwable t) { sNear = 300f; }
        }
        float dx = ax - bx, dy = ay - by;
        return dx * dx + dy * dy <= sNear * sNear;
    }

    private static Context context() {
        try {
            return (Context) Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null);
        } catch (Throwable t) {
            return null;
        }
    }
}
