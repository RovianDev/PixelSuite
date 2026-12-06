package io.github.pixelsuite;

import android.graphics.Matrix;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewTreeObserver;
import java.lang.ref.WeakReference;

final class MenuGlide implements ViewTreeObserver.OnPreDrawListener {
    private static final float JUMP_DP = 9f;
    private static final long GLIDE = 260, SETTLE = 380;
    private static int sFailed;
    private static java.lang.reflect.Method sSet;

    private static void draw(View v, Matrix m) throws Exception {
        if (sSet == null) sSet = View.class.getMethod("setAnimationMatrix", Matrix.class);
        sSet.invoke(v, m);
    }

    private final WeakReference<View> ref;
    private final long since = SystemClock.uptimeMillis();
    private final Matrix matrix = new Matrix();
    private ViewTreeObserver observer;
    private float lastX = Float.NaN, lastY, lastB, fromX, fromY;
    private long at;
    private boolean gliding, stopped, seenOpen;
    private int jumps;

    private MenuGlide(View popup) { ref = new WeakReference<View>(popup); }

    static void watch(View popup) {
        try {
            if (popup == null || Xp.getAdditionalInstanceField(popup, "pixelsuite_glide") != null) return;
            MenuGlide g = new MenuGlide(popup);
            Xp.setAdditionalInstanceField(popup, "pixelsuite_glide", g);
            popup.getViewTreeObserver().addOnPreDrawListener(g);

            popup.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                @Override public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) { MenuSection.hold(v); }
            });
        } catch (Throwable t) { Health.caught(t); }
    }

    @Override public boolean onPreDraw() {
        if (stopped) return true;
        View v = ref.get();
        try {
            long now = SystemClock.uptimeMillis();

            if (v == null || !v.isAttachedToWindow()) { stop(v); return true; }
            if (!seenOpen && v.getAlpha() >= 0.98f && now - since > 150) seenOpen = true;
            if (seenOpen && closing(v)) { stop(v); return true; }
            if (observer == null) observer = v.getViewTreeObserver();
            MenuSection.hold(v);
            float x = v.getX(), y = v.getY(), b = y + v.getHeight();
            if (!Float.isNaN(lastX) && now - since > SETTLE) {

                float dTop = y - lastY, dBottom = b - lastB;
                float dx = x - lastX, dy = Math.signum(dTop) == Math.signum(dBottom) ? (Math.abs(dTop) < Math.abs(dBottom) ? dTop : dBottom) : 0f, jump = JUMP_DP * v.getResources().getDisplayMetrics().density;
                if (Math.abs(dx) > jump || Math.abs(dy) > jump) {
                    float k = left(now);
                    fromX = fromX * k - dx; fromY = fromY * k - dy; at = now; gliding = true; jumps++;
                    Health.trace("MenuSection", "menu: the open menu's place jumped " + Math.round(dx) + ", " + Math.round(dy) + " px in one frame"
                            + (MenuSection.switching() ? " while the Pixel Suite section switched" : "") + " (now at " + Math.round(x) + ", " + Math.round(y)
                            + ", " + v.getWidth() + "x" + v.getHeight() + ", top " + v.getTop() + ", ty " + Math.round(v.getTranslationY())
                            + (PopupAbove.ours(v) ? ", placed by Pixel Suite" : "") + "); glided instead (" + jumps + " in this menu)");
                }
            }
            lastX = x; lastY = y; lastB = b;
            if (gliding) {
                float k = left(now);
                if (k <= 0f) { gliding = false; fromX = fromY = 0f; draw(v, null); }
                else { matrix.setTranslate(fromX * k, fromY * k); draw(v, matrix); v.postInvalidateOnAnimation(); }
            }
        } catch (Throwable t) {
            stop(v);
            sFailed++;
            Health.problem("MenuSection", "menu jumped while open", "an open hold menu was moved in one frame and Pixel Suite couldn't make it glide: " + t);
        }
        return true;
    }

    private float left(long now) {
        if (!gliding) return 0f;
        float t = (now - at) / (float) GLIDE;
        if (t >= 1f) return 0f;
        return (float) Math.pow(1f - t, 2.2);
    }

    private static boolean closing(View v) {
        try { Object open = LauncherFeatures.get(v, "mIsOpen"); if (open instanceof Boolean) return !(Boolean) open; } catch (Throwable ignored) { }
        return v.getAlpha() < 0.5f;
    }

    private void stop(View v) {
        stopped = true;
        try { if (v != null && gliding) draw(v, null); } catch (Throwable ignored) { }
        gliding = false;
        try { if (observer != null && observer.isAlive()) observer.removeOnPreDrawListener(this); else if (v != null) v.getViewTreeObserver().removeOnPreDrawListener(this); } catch (Throwable ignored) { }
    }
}
