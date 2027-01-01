package io.github.pixelsuite;

import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;

final class UpgradePill extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), t = new Paint(Paint.ANTI_ALIAS_FLAG); private final RectF r = new RectF(); private final Path arrow = new Path(); private final Matrix turn = new Matrix(); private final float d; private final String title, more;
    private LinearGradient flow, light; private float made, time, press; private long beat; private boolean down;
    UpgradePill(Context c, String more) { super(c); d = getResources().getDisplayMetrics().density; title = I18n.t("Upgrade to yearly"); this.more = more; t.setTypeface(I18n.medium()); setClickable(true); setFocusable(true); setDefaultFocusHighlightEnabled(false); setContentDescription(title + ", " + more); JoinBloom.swift(this); }
    @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), Math.round(68 * d)); }
    @Override public boolean onTouchEvent(MotionEvent e) { int k = e.getActionMasked(); if (k == MotionEvent.ACTION_DOWN) down = true; else if (k == MotionEvent.ACTION_UP || k == MotionEvent.ACTION_CANCEL) down = false; invalidate(); return super.onTouchEvent(e); }
    @Override public void onVisibilityAggregated(boolean seen) { super.onVisibilityAggregated(seen); if (seen) invalidate(); }
    private void say(Canvas c, String s, float x, float y, float size, int color, float room) { t.setTextSize(size * getResources().getDisplayMetrics().scaledDensity); t.setColor(color); float w = t.measureText(s); if (w > room) t.setTextSize(t.getTextSize() * room / w); c.drawText(s, x, y, t); }
    @Override protected void onDraw(Canvas c) {
        boolean moves = PatronPaper.motion(getContext()), rtl = I18n.rtl(); long at = android.view.animation.AnimationUtils.currentAnimationTimeMillis(); float dt = beat == 0 ? 0 : Math.min(50, Math.max(0, at - beat)) / 1000f; beat = at; if (moves) time += dt; press += ((down ? 1 : 0) - press) * Math.min(1, dt * 22);
        float w = getWidth(), h = getHeight(), k = h / 2, s = 1 - .035f * press; int save = c.save(); c.scale(s, s, w / 2, h / 2); r.set(0, 0, w, h);
        if (made != w) { made = w; flow = new LinearGradient(0, 0, w * 1.5f, h, new int[]{0xff6a3dff, 0xffc037e8, 0xffff4d8d, 0xffff8a3d, 0xffff4d8d, 0xffc037e8, 0xff6a3dff}, null, Shader.TileMode.REPEAT); light = new LinearGradient(-w * .14f, 0, w * .14f, h * .4f, new int[]{0x00ffffff, 0x59ffffff, 0x00ffffff}, null, Shader.TileMode.CLAMP); }
        p.setColor(0xff000000); turn.setTranslate(time * w * .16f, 0); flow.setLocalMatrix(turn); p.setShader(flow); c.drawRoundRect(r, k, k, p); float run = time % 3.2f / 1.1f; if (moves && run < 1) { float e = 1 - (1 - run) * (1 - run); turn.setTranslate(-w * .3f + e * w * 1.6f, 0); light.setLocalMatrix(turn); p.setShader(light); c.drawRoundRect(r, k, k, p); } p.setShader(null);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.3f * d); p.setColor(isFocused() && !isInTouchMode() ? 0xffffffff : 0x66ffffff); r.inset(.65f * d, .65f * d); c.drawRoundRect(r, k, k, p); p.setStyle(Paint.Style.FILL);
        float ring = 21 * d, cx = rtl ? w - k : k, cy = h / 2; p.setColor(0xffffffff); c.drawCircle(cx, cy, ring, p); arrows(c, cx, cy, ring, moves); t.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT); float x = rtl ? w - k - ring - 14 * d : k + ring + 14 * d, room = w - k - ring - 36 * d; say(c, title, x, h * .46f, 16.5f, 0xffffffff, room); say(c, more, x, h * .75f, 13.5f, 0xf2ffffff, room); c.restoreToCount(save);
        if (moves || Math.abs(press - (down ? 1 : 0)) > .01f) postInvalidateOnAnimation();
    }

    private void arrows(Canvas c, float cx, float cy, float ring, boolean moves) {
        float turnTime = time % 2.6f, go = moves ? Math.max(0, Math.min(1, (turnTime - 1.7f) / .9f)) : 0; go = go * go * (3 - 2 * go); int save = c.save(); arrow.rewind(); arrow.addCircle(cx, cy, ring, Path.Direction.CW); c.clipPath(arrow); p.setColor(0xffd5207a); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3 * d); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND);
        for (int i = 0; i < 2; i++) { float y = cy - go * ring * 2 + i * ring * 2, a = 8.5f * d; arrow.rewind(); arrow.moveTo(cx, y + a); arrow.lineTo(cx, y - a); arrow.moveTo(cx - a * .78f, y - a * .22f); arrow.lineTo(cx, y - a); arrow.lineTo(cx + a * .78f, y - a * .22f); c.drawPath(arrow, p); }
        p.setStyle(Paint.Style.FILL); c.restoreToCount(save);
    }
}
