package io.github.pixelsuite;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.ScrollView;

class SpringScroll extends ScrollView implements SpringEnd.Host {
    final SpringEnd end = new SpringEnd(this, this); private final int slop; private boolean fits, kept, own, side; private float downX, downY, lastY; private int finger;
    SpringScroll(Context c) { super(c); slop = ViewConfiguration.get(c).getScaledTouchSlop(); setOverScrollMode(OVER_SCROLL_NEVER); }

    SpringScroll always() { fits = true; return this; }
    private int range() { View v = getChildCount() > 0 ? getChildAt(0) : null; return v == null ? 0 : Math.max(0, v.getHeight() - (getHeight() - getPaddingTop() - getPaddingBottom())); }
    @Override public void lifted(float by) { if (getChildCount() > 0) getChildAt(0).setTranslationY(-by); }

    @Override protected boolean overScrollBy(int dx, int dy, int x, int y, int rx, int ry, int mx, int my, boolean touch) {
        if (ry > 0 && !own) {
            if (touch) { dy = Math.round(end.take(dy)); int over = y + dy - ry, under = y + dy; if (over > 0) { end.add(over); dy -= over; } else if (under < 0) { end.add(under); dy -= under; } }
            else { int over = y + dy - ry, under = y + dy; if (over > 0) { if (y < ry) end.arrive(dy * hertz()); dy -= over; } else if (under < 0) { if (y > 0) end.arrive(dy * hertz()); dy -= under; } }
        }
        return super.overScrollBy(dx, dy, x, y, rx, ry, mx, my, touch);
    }
    private float hertz() { float hz = 60; try { if (getDisplay() != null) hz = Math.max(30, getDisplay().getRefreshRate()); } catch (Throwable odd) { } return hz; }

    @Override public void requestDisallowInterceptTouchEvent(boolean keep) { if (keep) kept = true; super.requestDisallowInterceptTouchEvent(keep); }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        int k = e.getActionMasked(); if (k == MotionEvent.ACTION_DOWN) { end.hold(); kept = own = side = false; downX = e.getX(); downY = lastY = e.getY(); finger = e.getPointerId(0); }
        boolean done;
        if (fits && range() == 0 && !kept && k == MotionEvent.ACTION_MOVE && e.findPointerIndex(finger) >= 0) {
            int i = e.findPointerIndex(finger); float y = e.getY(i), dy = lastY - y; lastY = y; if (!own && !side && Math.max(Math.abs(y - downY), Math.abs(e.getX(i) - downX)) > slop) { if (Math.abs(y - downY) > Math.abs(e.getX(i) - downX)) { own = true; MotionEvent off = MotionEvent.obtain(e); off.setAction(MotionEvent.ACTION_CANCEL); super.dispatchTouchEvent(off); off.recycle(); if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true); } else side = true; }
            if (own) { float rest = end.take(dy); if (rest != 0) end.add(rest); return true; }
        }
        if (own) done = true; else done = super.dispatchTouchEvent(e);
        if (k == MotionEvent.ACTION_UP || k == MotionEvent.ACTION_CANCEL) { own = false; if (end.lift() != 0) end.release(0); } return done;
    }
    @Override protected void onDetachedFromWindow() { end.end(); super.onDetachedFromWindow(); }
}
