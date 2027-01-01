package io.github.pixelsuite;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.View;

final class OpacitySlider extends View implements Choreographer.FrameCallback {
    interface Listener { void changed(int percent); }
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int accent, rail;
    private final float d;
    private Listener listener;
    private float value = 1f, at = 1f, atV, grab, grabV;
    private boolean dragging, ticking;
    private long last;
    private int told = -1;

    OpacitySlider(Context c, int accent, int rail) {
        super(c);
        this.accent = accent; this.rail = rail; d = c.getResources().getDisplayMetrics().density;
        setFocusable(true);
    }

    private float mark = -1;
    private boolean onMark;
    void mark(int percent) { mark = Math.max(1, Math.min(100, percent)) / 100f; invalidate(); }
    void listen(Listener l) { listener = l; }
    boolean held() { return dragging; }
    int percent() { return Math.max(1, Math.min(100, Math.round(value * 100))); }

    void show(int percent, boolean glide) {
        if (dragging) return;
        float v = Math.max(1, Math.min(100, percent)) / 100f;
        told = Math.round(v * 100);
        value = v;
        if (!glide) { at = v; atV = 0; invalidate(); } else tick();
    }

    boolean plain;
    private float left() { return getPaddingLeft() + (plain ? 24 : 44) * d; }
    private float right() { return getWidth() - getPaddingRight() - 24 * d; }

    private void put(float x) {
        if (watch != null) watch.run();
        value = Math.max(.01f, Math.min(1f, (x - left()) / Math.max(1f, right() - left())));
        boolean hit = mark > 0 && Math.abs(value - mark) < .025f;
        if (hit) value = mark;
        if (hit && !onMark) performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
        onMark = hit;
        tick();
    }

    private void tell() {
        int now = Math.max(1, Math.min(100, Math.round(at * 100)));
        if (now == told) return;
        told = now;
        if (listener != null) listener.changed(now);
    }

    private boolean locked;
    Runnable refused, watch;

    private float dim = 1f;
    private android.animation.ValueAnimator dimming;

    void lock(boolean on, boolean gradual) {
        locked = on;
        if (dimming != null) dimming.cancel();
        float to = on ? 0.4f : 1f;
        if (!gradual) { dim = to; invalidate(); return; }
        dimming = android.animation.ValueAnimator.ofFloat(dim, to);
        dimming.setDuration(380);
        dimming.addUpdateListener(a -> { dim = (Float) a.getAnimatedValue(); invalidate(); });
        dimming.start();
    }

    @Override public void draw(Canvas c) {
        if (dim >= 0.995f) { super.draw(c); return; }
        int layer = c.saveLayerAlpha(0, 0, getWidth(), getHeight(), Math.round(255 * dim));
        super.draw(c);
        c.restoreToCount(layer);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (locked) {
            if (a == MotionEvent.ACTION_DOWN) { performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK); if (refused != null) refused.run(); }
            return true;
        }

        if (a == MotionEvent.ACTION_DOWN) { downX = e.getX(); downY = e.getY(); waiting = true; dragging = false; postDelayed(hold, 110); }
        else if (a == MotionEvent.ACTION_MOVE) {
            if (waiting) { float dx = Math.abs(e.getX() - downX), dy = Math.abs(e.getY() - downY); if (dy > 6 * d && dy > dx) { waiting = false; removeCallbacks(hold); } else if (dx > 4 * d) take(); }
            if (dragging) put(e.getX());
        } else if (a == MotionEvent.ACTION_UP) { removeCallbacks(hold); if (waiting) { take(); put(e.getX()); } waiting = false; dragging = false; tick(); }
        else if (a == MotionEvent.ACTION_CANCEL) { removeCallbacks(hold); waiting = false; dragging = false; tick(); }
        return true;
    }

    private float downX, downY; private boolean waiting;
    private final Runnable hold = new Runnable() { @Override public void run() { if (waiting) { take(); put(downX); } } };
    private void take() { removeCallbacks(hold); waiting = false; dragging = true; if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true); }
    private void tick() { if (ticking) return; ticking = true; last = 0; Choreographer.getInstance().postFrameCallback(this); }

    private static float[] spring(float x, float v, float to, float k, float zeta, float dt) {
        float c = 2 * zeta * (float) Math.sqrt(k);
        int steps = Math.max(1, Math.round(dt / .004f)); float h = dt / steps;
        for (int i = 0; i < steps; i++) { float a = -k * (x - to) - c * v; v += a * h; x += v * h; }
        return new float[]{x, v};
    }

    @Override public void doFrame(long nanos) {
        float dt = last == 0 ? 1 / 60f : Math.min(.05f, (nanos - last) / 1e9f); last = nanos;
        float grabTo = dragging ? 1 : 0;
        float[] r = spring(at, atV, value, 900, 1f, dt); at = Math.max(.01f, Math.min(1f, r[0])); atV = r[1];
        r = spring(grab, grabV, grabTo, 700, .7f, dt); grab = r[0]; grabV = r[1];
        boolean rest = Math.abs(at - value) < .0015f && Math.abs(atV) < .01f && Math.abs(grab - grabTo) < .002f && Math.abs(grabV) < .01f;
        if (rest) { at = value; atV = 0; grab = grabTo; grabV = 0; }
        if (dragging || told != Math.round(value * 100)) tell();
        invalidate();
        if (rest) { ticking = false; return; }
        Choreographer.getInstance().postFrameCallback(this);
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow(); Choreographer.getInstance().removeFrameCallback(this); ticking = false; dragging = false;
    }

    @Override protected void onDraw(Canvas c) {
        float cy = getHeight() / 2f, left = left(), right = right(), x = left + (right - left) * at;
        if (mark > 0) {
            float mx = left + (right - left) * mark;
            paint.setShadowLayer(0, 0, 0, 0);
            paint.setStyle(Paint.Style.FILL); paint.setColor(accent); paint.setAlpha(150);
            c.drawRoundRect(mx - 1.5f * d, cy + 11 * d, mx + 1.5f * d, cy + 17 * d, 1.5f * d, 1.5f * d, paint);
            paint.setAlpha(255);
        }

        float rr = 8 * d, rx = getPaddingLeft() + 12 * d;
        paint.setShadowLayer(0, 0, 0, 0);
        paint.setColor(accent); paint.setStyle(Paint.Style.FILL); paint.setAlpha(Math.round(255 * at));
        if (!plain) c.drawCircle(rx, cy, rr, paint);
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(1.8f * d); paint.setAlpha(255);
        if (!plain) c.drawCircle(rx, cy, rr, paint);

        float h = 3 * d + 1.2f * d * grab;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(rail);
        c.drawRoundRect(left, cy - h, right, cy + h, h, h, paint);
        paint.setColor(accent);
        c.drawRoundRect(left, cy - h, x, cy + h, h, h, paint);

        float r = 10 * d * (1 + .22f * grab);
        if (grab > 0.01f) { paint.setAlpha(Math.round(40 * grab)); c.drawCircle(x, cy, r + 9 * d * grab, paint); paint.setAlpha(255); }
        paint.setShadowLayer(4 * d, 0, 1.5f * d, 0x40000000);
        c.drawCircle(x, cy, r, paint);
        paint.clearShadowLayer();
    }
}
