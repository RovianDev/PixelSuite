package io.github.pixelsuite;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

final class HeartbeatDrawable extends Drawable {
    private final Drawable heart;
    private final Paint faint = new Paint(Paint.ANTI_ALIAS_FLAG), bright = new Paint(Paint.ANTI_ALIAS_FLAG), dot = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path line = new Path(), seg = new Path();
    private final PathMeasure measure = new PathMeasure();
    private float length, phase = -1f, pulse;
    private final Paint badge = new Paint(Paint.ANTI_ALIAS_FLAG), glow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect heartBounds = new Rect();
    private float cx, cy, radius;

    HeartbeatDrawable(Drawable heart) {
        this.heart = heart;
        for (Paint p : new Paint[] {faint, bright}) { p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); p.setColor(0xFFE2367C); }
        faint.setAlpha(80);
        dot.setColor(0xFFE2367C);
    }

    void phase(float t) { phase = t; invalidateSelf(); }

    void pulse(float s) { pulse = s; }

    @Override protected void onBoundsChange(Rect b) {

        cx = b.exactCenterX(); cy = b.exactCenterY(); radius = b.width() * 22f / 56f;
        badge.setShader(new android.graphics.LinearGradient(cx - radius, cy - radius, cx + radius, cy + radius, new int[] {0xFFFF5C8A, 0xFFE2367C, 0xFF9B4DFF}, null, android.graphics.Shader.TileMode.CLAMP));
        int hs = Math.round(radius * 2 * 0.56f);
        heartBounds.set(Math.round(cx - hs / 2f), Math.round(cy - hs / 2f + radius * 0.05f), Math.round(cx + hs / 2f), Math.round(cy + hs / 2f + radius * 0.05f));
        heart.setBounds(heartBounds);
        b = heartBounds;
        float s = b.width() / 24f, x = b.left, y = b.top;
        line.reset();
        line.moveTo(x + 4.6f * s, y + 11.2f * s);
        line.lineTo(x + 7.7f * s, y + 11.2f * s);
        line.lineTo(x + 9.3f * s, y + 8.1f * s);
        line.lineTo(x + 12.0f * s, y + 14.3f * s);
        line.lineTo(x + 13.8f * s, y + 10.7f * s);
        line.lineTo(x + 19.4f * s, y + 10.7f * s);
        measure.setPath(line, false);
        length = measure.getLength();
        faint.setStrokeWidth(1.7f * s); bright.setStrokeWidth(1.9f * s);
    }

    @Override public void draw(Canvas c) {
        float lift = Math.min(1f, pulse / 0.16f);
        float outer = Math.min(getBounds().width() / 2f, radius * (1.18f + 0.1f * lift));
        glow.setShader(new android.graphics.RadialGradient(cx, cy + radius * 0.06f, outer, new int[] {(Math.round(110 + 110 * lift) << 24) | 0xFF3D7F, 0x00FF3D7F}, new float[] {0.62f, 1f}, android.graphics.Shader.TileMode.CLAMP));
        c.drawCircle(cx, cy + radius * 0.06f, outer, glow);
        int save = c.save();
        c.scale(1f + pulse, 1f + pulse, cx, cy);
        c.drawCircle(cx, cy, radius, badge);
        heart.draw(c);
        if (phase < 0) { bright.setAlpha(255); c.drawPath(line, bright); c.restoreToCount(save); return; }
        c.drawPath(line, faint);

        float head = (phase + 0.15f) % 1f / 0.6f;
        if (head > 1.45f) { c.restoreToCount(save); return; }
        float tail = 0.45f;
        int steps = 6;
        for (int i = 0; i < steps; i++) {
            float a = head - tail * (i + 1) / steps, z = head - tail * i / steps;
            float from = Math.max(0f, a), to = Math.min(1f, z);
            if (to <= from) continue;
            seg.reset();
            measure.getSegment(from * length, to * length, seg, true);
            bright.setAlpha((int) (255 * (1f - i / (float) steps)));
            c.drawPath(seg, bright);
        }
        if (head <= 1f) {
            float[] pos = new float[2];
            measure.getPosTan(head * length, pos, null);
            c.drawCircle(pos[0], pos[1], bright.getStrokeWidth() * 0.9f, dot);
        }
        c.restoreToCount(save);
    }

    @Override public void setAlpha(int a) { heart.setAlpha(a); }
    @Override public void setColorFilter(ColorFilter f) { }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    @Override public int getIntrinsicWidth() { return -1; }
    @Override public int getIntrinsicHeight() { return -1; }
}
