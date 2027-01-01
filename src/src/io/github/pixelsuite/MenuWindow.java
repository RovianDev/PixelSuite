package io.github.pixelsuite;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.TimeInterpolator;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.PopupWindow;

final class MenuWindow extends PopupWindow {
    private static final TimeInterpolator IN = new PathInterpolator(0.05f, 0.7f, 0.1f, 1f), BACK = new PathInterpolator(0.3f, 0f, 0.33f, 1f), OUT = new PathInterpolator(0.3f, 0f, 0.8f, 0.15f), EVEN = new LinearInterpolator();
    private final View content; private View glass, menu; private AnimatorSet moves; private boolean leaving; private float px, py; Runnable onLeave;
    MenuWindow(View root, int width, boolean focusable) { super(root, width, -2, focusable); content = root; setBackgroundDrawable(new ColorDrawable(0)); setOutsideTouchable(true); setInputMethodMode(INPUT_METHOD_NOT_NEEDED); setAnimationStyle(0); setClippingEnabled(true); }

    void come(View menu, View surface, float x, float y) {
        this.menu = menu; glass = surface; px = x; py = y; pivots(); content.addOnLayoutChangeListener(new View.OnLayoutChangeListener() { @Override public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) { pivots(); } });
        moves = new AnimatorSet(); AnimatorSet.Builder all = null; for (View v : views()) { v.setAlpha(0); v.setScaleX(0.5f); v.setScaleY(0.5f); for (Animator a : new Animator[]{one(v, View.ALPHA, 0, 83, EVEN, 0, 1), one(v, View.SCALE_X, 0, 200, IN, 0.5f, 1.02f), one(v, View.SCALE_Y, 0, 200, IN, 0.5f, 1.02f), one(v, View.SCALE_X, 200, 200, BACK, 1.02f, 1), one(v, View.SCALE_Y, 200, 200, BACK, 1.02f, 1)}) if (all == null) all = moves.play(a); else all.with(a); } moves.start();
    }
    private View[] views() { return glass == null ? new View[]{content} : new View[]{content, glass}; }
    private void pivots() { content.setPivotX(px); content.setPivotY(py); if (glass != null) { glass.setPivotX(px); glass.setPivotY(atBottom ? glass.getHeight() > 0 ? glass.getHeight() : glass.getLayoutParams().height : 0); } }
    boolean atBottom;
    void moved() { pivots(); }
    private static ObjectAnimator one(View v, android.util.Property<View, Float> what, int wait, int ms, TimeInterpolator how, float from, float to) { ObjectAnimator a = ObjectAnimator.ofFloat(v, what, from, to); a.setStartDelay(wait); a.setDuration(ms); a.setInterpolator(how); return a; }

    @Override public void dismiss() {
        if (leaving) return; if (!isShowing() || menu == null || !content.isAttachedToWindow()) { gone(); return; } leaving = true; if (onLeave != null) { Runnable r = onLeave; onLeave = null; r.run(); }
        try { setTouchable(false); setFocusable(false); setOutsideTouchable(false); update(); } catch (Throwable t) { Health.caught(t); }
        if (moves != null) moves.cancel(); moves = new AnimatorSet(); AnimatorSet.Builder all = null; for (View v : views()) for (Animator a : new Animator[]{one(v, View.SCALE_X, 0, 233, OUT, v.getScaleX(), 0.5f), one(v, View.SCALE_Y, 0, 233, OUT, v.getScaleY(), 0.5f), one(v, View.ALPHA, 150, 83, EVEN, v.getAlpha(), 0)}) if (all == null) all = moves.play(a); else all.with(a);
        moves.addListener(new AnimatorListenerAdapter() { @Override public void onAnimationEnd(Animator a) { gone(); } }); moves.start();
    }
    private void gone() { leaving = true; View g = glass; glass = null; if (g != null && g.getParent() instanceof ViewGroup) ((ViewGroup) g.getParent()).removeView(g); try { super.dismiss(); } catch (Throwable t) { Health.caught(t); } }
}
