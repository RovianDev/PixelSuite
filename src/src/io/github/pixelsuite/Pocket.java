package io.github.pixelsuite;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

final class Pocket extends FrameLayout {
    private static final float REST = .4f;

    String key; private View above; private Runnable tell; private boolean rests;

    Pocket(Context c) { super(c); setClipChildren(true); setClipToPadding(true); }
    void needs(String option, View row, Runnable say) { key = option; above = row; tell = say; }
    boolean resting() { return rests; }

    void rest(boolean on, boolean move) {
        View in = getChildAt(0); if (key == null || in == null || rests == on && in.getAlpha() == (on ? REST : 1f)) return;
        rests = on; in.setImportantForAccessibility(on ? IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS : IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        if (on) setOnClickListener(v -> { nudge(); tell.run(); }); else setOnClickListener(null); setClickable(on);
        in.animate().cancel(); if (!move || !isLaidOut() || !AppMotion.enabled(getContext())) { in.setAlpha(on ? REST : 1f); return; }
        in.animate().alpha(on ? REST : 1f).setDuration(on ? 220 : 380).setInterpolator(new PathInterpolator(.2f, 0f, 0f, 1f)).start();
    }

    private void nudge() {
        final View v = above; if (v == null || !AppMotion.enabled(getContext())) return; v.animate().cancel();
        v.animate().scaleX(1.025f).scaleY(1.025f).setDuration(130).setInterpolator(new PathInterpolator(.2f, 0f, 0f, 1f)).withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(420).setInterpolator(new android.view.animation.OvershootInterpolator(2.2f)).withEndAction(null).start()).start();
    }
    @Override public boolean onInterceptTouchEvent(MotionEvent e) { return rests; }
}
