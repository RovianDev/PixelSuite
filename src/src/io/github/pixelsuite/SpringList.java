package io.github.pixelsuite;

import android.content.Context;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.ListView;

final class SpringList extends ListView implements SpringEnd.Host {
    private final SpringEnd end = new SpringEnd(this, this); private final int slop, slow, quick; private boolean kept, own, side, touching; private float downX, downY, lastY; private int finger, seenAt = -1, seenTop; private long seen; private float going; private VelocityTracker speed;
    SpringList(Context c) { super(c); ViewConfiguration v = ViewConfiguration.get(c); slop = v.getScaledTouchSlop(); slow = v.getScaledMinimumFlingVelocity(); quick = v.getScaledMaximumFlingVelocity(); setOverScrollMode(OVER_SCROLL_NEVER); }
    @Override public void lifted(float by) { invalidate(); }
    @Override protected void dispatchDraw(Canvas c) { float by = end.lift(); if (by == 0) { super.dispatchDraw(c); return; } int s = c.save(); c.translate(0, -by); super.dispatchDraw(c); c.restoreToCount(s); }
    @Override public void requestDisallowInterceptTouchEvent(boolean keep) { if (keep) kept = true; super.requestDisallowInterceptTouchEvent(keep); }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        int k = e.getActionMasked(); if (k == MotionEvent.ACTION_DOWN) { touching = true; boolean caught = end.lift() != 0; end.hold(); kept = side = false; own = caught; downX = e.getX(); downY = lastY = e.getY(); finger = e.getPointerId(0); if (speed == null) speed = VelocityTracker.obtain(); else speed.clear(); if (caught) { speed.addMovement(e); return true; } }
        if (speed != null) speed.addMovement(e); int i = e.findPointerIndex(finger);
        if (k == MotionEvent.ACTION_MOVE && !kept && i >= 0) {
            float y = e.getY(i), dy = lastY - y; lastY = y;
            if (!own && !side && Math.max(Math.abs(y - downY), Math.abs(e.getX(i) - downX)) > slop) { if (Math.abs(y - downY) < Math.abs(e.getX(i) - downX)) side = true; else if (dy != 0 && !canScrollVertically(dy > 0 ? 1 : -1)) { own = true; MotionEvent off = MotionEvent.obtain(e); off.setAction(MotionEvent.ACTION_CANCEL); super.dispatchTouchEvent(off); off.recycle(); if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true); } }
            if (own) { float rest = end.take(dy); if (rest != 0) { if (canScrollVertically(rest > 0 ? 1 : -1) && !end.pulled()) scrollListBy(Math.round(rest)); else end.add(rest); } return true; }
        }
        boolean mine = own, done = mine || super.dispatchTouchEvent(e);
        if (k == MotionEvent.ACTION_UP || k == MotionEvent.ACTION_CANCEL) {
            touching = own = false; if (end.lift() != 0) end.release(0); else if (mine && k == MotionEvent.ACTION_UP && speed != null) { speed.computeCurrentVelocity(1000, quick); float v = speed.getYVelocity(finger); if (Math.abs(v) > slow) fling(-Math.round(v)); }
            if (speed != null) { speed.recycle(); speed = null; }
        }
        return done;
    }

    @Override protected void onScrollChanged(int l, int t, int ol, int ot) {
        super.onScrollChanged(l, t, ol, ot); if (end == null || getChildCount() == 0) return; int at = getFirstVisiblePosition(), top = getChildAt(0).getTop(); long now = System.nanoTime();
        int moved = 0; boolean known = false; if (seenAt >= 0) for (int i = 0; i < 2 && !known; i++) { int j = seenAt - at; if (j >= 0 && j < getChildCount()) { moved = seenTop - getChildAt(j).getTop(); known = true; } }
        float dt = (now - seen) / 1e9f; if (known && dt > .001f && dt < .1f) { float v = moved / dt; if (moved != 0) { if (!touching && !canScrollVertically(v > 0 ? 1 : -1)) end.arrive(Math.abs(going) > Math.abs(v) && going * v > 0 ? going : v); going = v; } } else if (dt >= .1f) going = 0;
        seenAt = at; seenTop = top; seen = now;
    }
    @Override protected void onDetachedFromWindow() { end.end(); super.onDetachedFromWindow(); }
}
