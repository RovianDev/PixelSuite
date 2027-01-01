package io.github.pixelsuite;

import android.app.ActivityManager;
import android.content.Context;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;

final class DeskBack {
    private DeskBack() {}
    static final String PART = "One back swipe", RIGHT = "Back in the right app"; private static final String SHELL = "com.android.wm.shell.back.BackAnimationController", ID = "PixelDesk"; private static final int CALLBACK = 4, MOST = 6;
    private static volatile int sTaps; private static volatile long sAt; private static float sX, sY; private static boolean sTap; private static Rect sIn;

    static void fresh() { sTaps = 0; }

    static boolean just() { return sAt != 0 && SystemClock.uptimeMillis() - sAt < 1100; }

    static void touch(MotionEvent e, PixelDesk d, float slop) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: sX = e.getRawX(); sY = e.getRawY(); sIn = d.bounds(); sTap = sIn != null && sIn.contains(Math.round(sX), Math.round(sY)); return;
            case MotionEvent.ACTION_POINTER_DOWN: case MotionEvent.ACTION_CANCEL: sTap = false; return;
            case MotionEvent.ACTION_MOVE: if (Math.hypot(e.getRawX() - sX, e.getRawY() - sY) > slop) sTap = false; return;
            case MotionEvent.ACTION_UP: if (sTap && sTaps < MOST) sTaps++; sTap = false; return;
            default:
        }
    }

    static void hook(ClassLoader cl) {
        try {
            if (Xp.hookAllMethods(Class.forName(SHELL, false, cl), "invokeOrCancelBack", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { try { swiped(p.thisObject, p.args[0]); } catch (Throwable t) { Health.problem(ID, PART, "Leaving the Workspace may take more than one back swipe: " + t); } } }).isEmpty()) throw new NoSuchMethodException("invokeOrCancelBack");
            Health.solved(ID, PART);
        } catch (Throwable t) { Health.problem(ID, PART, "Leaving the Workspace may take more than one back swipe: " + t); }
    }
    private static void swiped(final Object shell, Object swipe) throws Throwable {
        final PixelDesk d = PixelDesk.active(); if (d == null || !Boolean.TRUE.equals(Xp.callMethod(swipe, "getTriggerBack"))) return; Object info = Xp.getObjectField(shell, "mBackNavigationInfo"); if (info == null || Boolean.TRUE.equals(Xp.getObjectField(shell, "mRealCallbackInvoked"))) return;
        sAt = SystemClock.uptimeMillis(); int large = d.large(); if (large <= 0 || d.busy()) return;
        boolean wrong = d.elsewhere(large), stays = !Integer.valueOf(CALLBACK).equals(Xp.callMethod(info, "getType")) || sTaps > 0 || deep(d.getContext(), large);
        if (stays && !wrong) { if (sTaps > 0) sTaps--; return; }
        Xp.callMethod(swipe, "setTriggerBack", false);
        if (!stays) { Health.solved(ID, PART); d.leaves(); return; }
        if (sTaps > 0) sTaps--; Health.trace(ID, "the back swipe was on its way to a small app, the large one gets it"); d.refocus(); new Handler(Looper.myLooper()).postDelayed(new Guarded() { @Override void go() { if (PixelDesk.active() != d) return; Xp.callMethod(shell, "injectBackKey", 0); Health.solved(ID, RIGHT); } }, 90);
    }

    private static boolean deep(Context c, int task) { for (ActivityManager.RunningTaskInfo t : ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getRunningTasks(20)) if (t.id == task) return t.numActivities > 1; return false; }
}
