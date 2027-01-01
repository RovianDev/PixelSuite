package io.github.pixelsuite;

import android.content.Context;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.Looper;
import java.lang.ref.WeakReference;
import java.util.concurrent.Executor;

final class CarGone {
    private CarGone() {}
    private static final String PART = "Phone's keys after the car"; private static WeakReference<Object> sFocus;

    static void install(ClassLoader cl) {
        try {
            Class<?> moves = Class.forName("com.android.wm.shell.transition.Transitions", false, cl); final java.lang.reflect.Field at = moves.getDeclaredField("mFocusTransitionObserver"); at.setAccessible(true); at.getType().getDeclaredField("mFocusedDisplayId"); at.getType().getDeclaredMethod("updateFocusedDisplay", int.class);

            Xp.Callback once = new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { if (sWatching) return; try { Object focus = at.get(p.thisObject); if (focus == null) return; sFocus = new WeakReference<Object>(focus); watch(); } catch (Throwable t) { sWatching = true; Health.problem(AutoAny.HEALTH, PART, "The Recents key may do nothing after you leave the car: " + t); } } };
            int n = 0; for (String name : new String[]{"dispatchReady", "onTransitionReady", "processReadyQueue", "onFinish"}) n += Xp.hookAllMethods(moves, name, once).size(); if (n == 0) throw new NoSuchMethodException("dispatchReady");
        } catch (Throwable t) { Health.problem(AutoAny.HEALTH, PART, "The Recents key may do nothing after you leave the car: " + t); }
    }
    private static boolean sWatching;
    private static void watch() {
        if (sWatching) return; Context c = Health.app(); if (c == null) return; sWatching = true;
        final DisplayManager screens = (DisplayManager) c.getSystemService(Context.DISPLAY_SERVICE); final Handler main = new Handler(Looper.getMainLooper());
        screens.registerDisplayListener(new DisplayManager.DisplayListener() {
            @Override public void onDisplayAdded(int id) { } @Override public void onDisplayChanged(int id) { }
            @Override public void onDisplayRemoved(int id) { for (int in : new int[]{600, 1500, 3000, 6000}) main.postDelayed(new Guarded() { @Override void go() { home(screens); } }, in); }
        }, main); Health.solved(AutoAny.HEALTH, PART);
    }
    private static void home(DisplayManager screens) {
        final Object focus = sFocus == null ? null : sFocus.get(); if (focus == null) return;
        try {
            final int at = (Integer) Xp.getObjectField(focus, "mFocusedDisplayId"); if (at <= 0 || screens.getDisplay(at) != null) return;
            ((Executor) Xp.getObjectField(Xp.getObjectField(focus, "mDisplayController"), "mMainExecutor")).execute(() -> {
                try { if ((Integer) Xp.getObjectField(focus, "mFocusedDisplayId") == at) Xp.callMethod(focus, "updateFocusedDisplay", 0); Health.solved(AutoAny.HEALTH, PART); }
                catch (Throwable t) { Health.problem(AutoAny.HEALTH, PART, "The Recents key may do nothing after you leave the car: " + t); }
            });
        } catch (Throwable t) { Health.problem(AutoAny.HEALTH, PART, "The Recents key may do nothing after you leave the car: " + t); }
    }
}
