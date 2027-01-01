package io.github.pixelsuite;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.hardware.HardwareBuffer;
import android.os.Handler;
import android.view.SurfaceControl;
import android.view.animation.PathInterpolator;

final class FeedPage {
    private FeedPage() {}
    private static final int NONE = 0, WAITS = 1, READY = 2, HELD = 3, LEAVES = 4, HOLD_MS = 320, UNUSED_MS = 2500; private static final String BLACK = "The page turns black for a moment when you leave a story: ";
    private static int sState; private static SurfaceControl sLayer; private static HardwareBuffer sBuffer; private static ValueAnimator sMove; private static boolean sWanted, sFinger; private static Handler sOn; private static int sTurn;
    private static float sX, sY, sK = 1, sA = 1, sR;

    static void take(final Handler on) {
        if (sState == LEAVES || sState == HELD) return; free(); sOn = on; sState = WAITS; final int turn = ++sTurn; on.postDelayed(UNUSED, UNUSED_MS);
        Bg.handler().post(new Runnable() { @Override public void run() {
            Object got = null; try { got = PixelCrop.screen(); } catch (Throwable t) { Health.problem("SideFeed", "Page", BLACK + t); }
            final Object shot = got; on.post(new Guarded() { @Override void go() throws Throwable { ready(shot, turn); } });
        } });
    }
    private static void ready(Object shot, int turn) throws Throwable {
        HardwareBuffer b = shot == null ? null : (HardwareBuffer) Xp.callMethod(shot, "getHardwareBuffer"); if (b == null) { if (turn == sTurn) sState = NONE; return; }
        if (turn != sTurn || sState != WAITS) { b.close(); return; }
        SurfaceControl s = null; try {
            Object make = Class.forName("android.view.SurfaceControl$Builder").getConstructor().newInstance(); Xp.callMethod(make, "setName", "PixelSideFeed page"); Xp.callMethod(make, "setBLASTLayer"); Xp.callMethod(make, "setHidden", true); Xp.callMethod(make, "setParent", SideFeed.top()); s = (SurfaceControl) Xp.callMethod(make, "build");
            SurfaceControl.Transaction t = new SurfaceControl.Transaction(); Xp.callMethod(t, "setBuffer", s, b); Object space = Xp.callMethod(shot, "getColorSpace"); if (space != null) Xp.callMethod(t, "setColorSpace", s, space); DeskFly.Layers.layer(t, s, 1000); DeskFly.Layers.crop(t, s, 0, 0, b.getWidth(), b.getHeight()); t.apply(); t.close();
        } catch (Throwable t) { b.close(); if (s != null) s.release(); sState = NONE; Health.problem("SideFeed", "Page", BLACK + t); return; }
        sLayer = s; sBuffer = b; sState = READY; if (sWanted) hold(sFinger);
    }
    private static final Runnable UNUSED = new Guarded() { @Override void go() { if (sState == WAITS || sState == READY) free(); } };

    static void hold(boolean finger) {
        sFinger = finger; if (sState == WAITS) { sWanted = true; return; } if (sState != READY) return; sState = HELD; sOn.removeCallbacks(UNUSED);
        draw(true); if (!finger) { sOn.removeCallbacks(STAYS); sOn.postDelayed(STAYS, HOLD_MS); }
    }
    static void released() { sFinger = false; if (sState == HELD) { sOn.removeCallbacks(STAYS); sOn.postDelayed(STAYS, HOLD_MS); } }
    static boolean held() { return sState == HELD; }
    static boolean waits() { return sState == READY || sState == WAITS; }

    static void drag(float dx, float dy, float width, float height) {
        float p = Math.max(0, Math.min(1, -dy / (height * 0.55f))); sK = 1 - 0.44f * p; sX = (width - width * sK) / 2 + dx * 0.6f * Math.min(1, p * 4); sY = Math.max(0, height + Math.min(0, dy) * 0.5f - height * sK); sR = 44 * SideFeed.density(); if (sState == HELD) draw(false);
    }

    private static final Runnable STAYS = new Guarded() { @Override void go() { if (sState == HELD) { sState = LEAVES; animate(sX, sY, sK, 0, 100, null); } } };

    static void leave() {
        if (sState != HELD) return; sOn.removeCallbacks(STAYS); sState = LEAVES; float w = sBuffer.getWidth(), h = sBuffer.getHeight(), k = sK * (sK > 0.99f ? 0.84f : 0.72f); sR = 44 * SideFeed.density(); animate(sX + w * (sK - k) / 2, sY + h * (sK - k) * (sK > 0.99f ? 0.5f : 0.3f), k, 0, 300, null); Health.solved("SideFeed", "Page");
    }

    static void back(Runnable then) { if (sState != HELD) { free(); then.run(); return; } sState = LEAVES; animate(0, 0, 1, 1, 260, then); }

    private static void animate(final float x, final float y, final float k, final float a, long ms, final Runnable then) {
        final float x0 = sX, y0 = sY, k0 = sK, a0 = sA; final ValueAnimator m = ValueAnimator.ofFloat(0, 1); sMove = m; m.setDuration(ms); m.setInterpolator(new PathInterpolator(0.3f, 0f, 0.2f, 1f));
        m.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(ValueAnimator v) { if (sMove != m) return; float p = (Float) v.getAnimatedValue(); sX = x0 + (x - x0) * p; sY = y0 + (y - y0) * p; sK = k0 + (k - k0) * p; sA = a0 + (a - a0) * p; draw(false); } });
        m.addListener(new AnimatorListenerAdapter() { @Override public void onAnimationEnd(Animator z) { if (sMove != m) return; if (then != null) then.run(); free(); } }); m.start();
    }
    private static void draw(boolean first) {
        SurfaceControl s = sLayer; if (s == null) return;
        try {
            SurfaceControl.Transaction t = new SurfaceControl.Transaction(); DeskFly.Layers.scale(t, s, sK); DeskFly.Layers.place(t, s, sX, sY); DeskFly.Layers.round(t, s, sK > 0.999f ? 0 : sR); DeskFly.Layers.alpha(t, s, sA); if (first) { DeskFly.Layers.fast(t, s, true); DeskFly.Layers.show(t, s, true); } else DeskFly.Layers.vsync(t); t.apply(); t.close();
        } catch (Throwable t) { Health.problem("SideFeed", "Page", BLACK + t); }
    }
    static void free() {
        sTurn++; ValueAnimator m = sMove; sMove = null; if (m != null) m.cancel(); if (sOn != null) { sOn.removeCallbacks(STAYS); sOn.removeCallbacks(UNUSED); } SurfaceControl s = sLayer; HardwareBuffer b = sBuffer; sLayer = null; sBuffer = null; sState = NONE; sWanted = sFinger = false; sX = sY = sR = 0; sK = sA = 1;
        if (s != null) try { SurfaceControl.Transaction t = new SurfaceControl.Transaction(); DeskFly.Layers.remove(t, s); t.apply(); t.close(); s.release(); } catch (Throwable t) { Health.caught(t); } if (b != null) b.close();
    }
}
