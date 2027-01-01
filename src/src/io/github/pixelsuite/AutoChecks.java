package io.github.pixelsuite;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.drawable.GradientDrawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.View;
import android.view.animation.PathInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

final class AutoChecks extends LinearLayout {
    private final Mark[] marks = new Mark[AutoSetup.ROWS.length]; private final TextView[] names = new TextView[marks.length]; private final int[] last = new int[marks.length]; private final int ink, soft, accent;

    AutoChecks(Context c, int ink, int soft, int accent) {
        super(c); this.ink = ink; this.soft = soft; this.accent = accent; setOrientation(VERTICAL); setPadding(dp(18), dp(16), dp(18), dp(6));
        GradientDrawable line = new GradientDrawable(); line.setCornerRadius(dp(24)); line.setColor(0); line.setStroke(Math.max(1, dp(1)), soft & 0xffffff | 0x33000000); setBackground(line);
        TextView lead = words("Nothing to set here. These turn on by themselves when an option above needs them.", 14, soft); lead.setPadding(0, 0, 0, dp(14)); addView(lead);
        for (int i = 0; i < marks.length; i++) {
            LinearLayout row = new LinearLayout(c); LinearLayout text = new LinearLayout(c); text.setOrientation(VERTICAL);
            marks[i] = new Mark(c); LayoutParams at = new LayoutParams(dp(18), dp(18)); at.topMargin = dp(2); at.setMarginEnd(dp(14)); row.addView(marks[i], at);
            names[i] = words("", 15, ink); text.addView(names[i]); TextView why = words(AutoSetup.ROWS[i][1], 13, soft); why.setPadding(0, dp(2), 0, dp(14)); text.addView(why);
            row.addView(text, new LayoutParams(0, -2, 1)); addView(row, new LayoutParams(-1, -2)); show(i, 0);
        }
    }
    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private TextView words(String t, int size, int color) { TextView v = new TextView(getContext()); v.setText(I18n.cs(t)); v.setTextSize(size); v.setTextColor(color); v.setLineSpacing(dp(2), 1); return v; }

    void show(int i, int state) {
        String word = state == 1 ? "On" : state == 2 ? "Waiting for you" : state == 3 ? "Not needed now" : null; SpannableStringBuilder s = new SpannableStringBuilder(I18n.cs(AutoSetup.ROWS[i][0]));
        if (word != null) { int from = s.length(); s.append("  ·  ").append(I18n.cs(word)); s.setSpan(new ForegroundColorSpan(state == 3 ? soft : accent), from, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); }
        names[i].setText(s); names[i].setTextColor(state == 3 ? soft : ink); marks[i].to(state, last[i] != 0); last[i] = state;
    }
    int shown(int i) { return last[i]; }

    private final class Mark extends View {
        private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG); private final Path check = new Path(), part = new Path(); private final PathMeasure length = new PathMeasure(); private final float[] now = new float[4], from = new float[4]; private int state; private ValueAnimator move, breath; private float in;
        Mark(Context c) { super(c); pen.setStrokeCap(Paint.Cap.ROUND); pen.setStrokeJoin(Paint.Join.ROUND); now[3] = 1; }
        void to(int next, boolean animate) {
            state = next; if (move != null) move.cancel(); breathe();
            if (!animate || !isLaidOut() || !AppMotion.enabled(getContext())) { for (int i = 0; i < 4; i++) now[i] = i == kind() ? 1 : 0; invalidate(); return; }
            System.arraycopy(now, 0, from, 0, 4); move = ValueAnimator.ofFloat(0, 1); move.setDuration(460); move.setInterpolator(new PathInterpolator(.2f, 0f, 0f, 1f));
            move.addUpdateListener(a -> { float t = (Float) a.getAnimatedValue(); for (int i = 0; i < 4; i++) now[i] = from[i] + ((i == kind() ? 1 : 0) - from[i]) * t; invalidate(); }); move.start();
        }
        private int kind() { return state == 0 || state == 3 ? 3 : state; }
        private void breathe() {
            boolean on = state == 2 && isAttachedToWindow() && AppMotion.enabled(getContext()); if (!on) { if (breath != null) breath.cancel(); breath = null; in = 0; return; } if (breath != null) return;
            breath = ValueAnimator.ofFloat(0, 1); breath.setDuration(900); breath.setRepeatMode(ValueAnimator.REVERSE); breath.setRepeatCount(ValueAnimator.INFINITE); breath.addUpdateListener(a -> { in = (Float) a.getAnimatedValue(); invalidate(); }); breath.start();
        }
        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); breathe(); }
        @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); if (breath != null) breath.cancel(); breath = null; if (move != null) move.cancel(); }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), m = w / 2, line = w * .1f, ring = Math.max(now[1], now[2]); pen.setStyle(Paint.Style.STROKE); pen.setStrokeWidth(line);
            if (ring > 0) { pen.setColor(accent); pen.setAlpha(Math.round(255 * ring)); c.drawCircle(m, m, (m - line / 2) * (.7f + .3f * ring), pen); }
            if (now[1] > 0) { check.rewind(); check.moveTo(w * .3f, w * .52f); check.lineTo(w * .44f, w * .66f); check.lineTo(w * .7f, w * .37f); length.setPath(check, false); part.rewind(); length.getSegment(0, length.getLength() * now[1], part, true); pen.setAlpha(255); c.drawPath(part, pen); }
            if (now[2] > 0) { pen.setStyle(Paint.Style.FILL); pen.setAlpha(Math.round(255 * now[2])); c.drawCircle(m, m, w * (.13f + .06f * in) * now[2], pen); }
            if (now[3] > 0) { pen.setStyle(Paint.Style.STROKE); pen.setColor(soft); pen.setAlpha(Math.round(150 * now[3])); float half = w * .22f * now[3]; c.drawLine(m - half, m, m + half, m, pen); }
        }
    }
}
