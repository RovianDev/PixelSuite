package io.github.pixelsuite;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Choreographer;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewTreeObserver;

import java.util.ArrayList;
import java.util.List;

abstract class CarPage extends android.widget.FrameLayout implements Choreographer.FrameCallback {
    static final float HEAD = 46, CELL = 92, ROW = 62; static final int COLUMNS = 5;
    final CarStudio.Page page; final int text, soft, accent, card; final float d; final Handler main = new Handler(Looper.getMainLooper()); List<CarStudio.App> phone = new ArrayList<CarStudio.App>();
    final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); final TextPaint ink = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG); final RectF r = new RectF(); private final Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL), plain = Typeface.create("sans-serif", Typeface.NORMAL);
    private final ArrayList<CarStudio.Go> springs = new ArrayList<CarStudio.Go>(); final CarStudio.Go press = spring(0, 800, 48); Object pressed; private boolean running, attached; private long last; private float downX, downY, high; private boolean tapping; final Rect seen = new Rect();

    CarPage(Context c, CarStudio.Page page, int text, int soft, int accent, int card, String says) { super(c); setWillNotDraw(false); this.page = page; this.text = text; this.soft = soft; this.accent = accent; this.card = card; d = getResources().getDisplayMetrics().density; line.setStyle(Paint.Style.STROKE); line.setStrokeCap(Paint.Cap.ROUND); line.setStrokeJoin(Paint.Join.ROUND); setClickable(true); setContentDescription(I18n.cs(says)); }

    static View rest(android.view.ViewGroup in) { View v = new View(in.getContext()); v.setFocusable(true); v.setFocusableInTouchMode(true); v.setDefaultFocusHighlightEnabled(false); v.setRevealOnFocusHint(false); v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); in.addView(v, new android.widget.FrameLayout.LayoutParams(1, 1)); return v; }
    final CarStudio.Go spring(float v, float k, float c) { CarStudio.Go g = new CarStudio.Go(v, k, c); springs.add(g); return g; }

    abstract float high(); abstract void paint(Canvas c, float w);   abstract Object at(float x, float y); abstract void tap(Object what); abstract void load(); void frame() { }   boolean step(float dt) { return false; } void still() { } String id() { return "CarStudio"; }
    void apps() { List<CarStudio.App> p = CarStudio.phoneApps(); if (p != null) phone = new ArrayList<CarStudio.App>(p); load(); requestLayout(); kick(); }

    @Override protected void onMeasure(int w, int h) { high = high(); setMeasuredDimension(MeasureSpec.getSize(w), Math.round(high)); }
    private final ViewTreeObserver.OnScrollChangedListener scrolled = this::invalidate;
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); attached = true; getViewTreeObserver().addOnScrollChangedListener(scrolled); apps(); }
    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); attached = running = false; Choreographer.getInstance().removeFrameCallback(this); getViewTreeObserver().removeOnScrollChangedListener(scrolled); main.removeCallbacksAndMessages(null); }
    final void kick() { invalidate(); if (!attached || running) return; if (!AppMotion.enabled(getContext())) { for (CarStudio.Go g : springs) g.snap(g.to); still(); frame(); if (high() != high) requestLayout(); return; } running = true; last = 0; Choreographer.getInstance().postFrameCallback(this); }
    @Override public void doFrame(long now) { if (!running) return; float dt = last == 0 ? .008f : Math.min(.04f, (now - last) / 1e9f); last = now; boolean moves = false; for (CarStudio.Go g : springs) moves |= g.step(dt, .003f); moves |= step(dt); frame(); if (Math.abs(high() - high) >= 1) requestLayout(); invalidate(); if (moves) Choreographer.getInstance().postFrameCallback(this); else running = false; }
    @Override protected void onDraw(Canvas c) { try { if (getLocalVisibleRect(seen)) paint(c, getWidth()); } catch (Throwable t) { Health.problem(id(), getClass().getSimpleName(), String.valueOf(t)); } }

    static int fade(int color, float a) { return (color & 0xFFFFFF) | Math.round((color >>> 24) * Math.max(0, Math.min(1, a))) << 24; }
    static boolean light(int c) { return Color.red(c) * .3f + Color.green(c) * .59f + Color.blue(c) * .11f > 140; }
    static int blend(int a, int b, float p) { int o = 0; for (int s = 0; s < 32; s += 8) o |= Math.round(((a >>> s) & 255) + (((b >>> s) & 255) - ((a >>> s) & 255)) * Math.max(0, Math.min(1, p))) << s; return o; }
    void write(Canvas c, CharSequence s, float x, float y, float size, int color, boolean strong, Paint.Align align) { ink.setTypeface(strong ? medium : plain); ink.setTextSize(size * d); ink.setColor(color); ink.setTextAlign(align); c.drawText(String.valueOf(s), x, y + size * d * .36f, ink); }
    float wide(CharSequence s, float size, boolean strong) { ink.setTypeface(strong ? medium : plain); ink.setTextSize(size * d); return ink.measureText(String.valueOf(s)); }
    String cut(String s, float size, float room) { ink.setTypeface(plain); ink.setTextSize(size * d); return String.valueOf(TextUtils.ellipsize(s, ink, room, TextUtils.TruncateAt.END)); }
    void title(Canvas c, String s, float y) { write(c, I18n.cs(s), 18 * d, y, 14, accent, true, Paint.Align.LEFT); }
    void card(Canvas c, float t, float b) { if (b - t < 1) return; fill.setColor(card); r.set(0, t, getWidth(), b); float q = Math.min(26 * d, (b - t) / 2); c.drawRoundRect(r, q, q, fill); }
    void icon(Canvas c, CarStudio.App a, float x, float y, float size, float alpha) {
        if (alpha <= .01f || a == null) return; if (a.pic == null) { CarStudio.picture(getContext(), a, Math.round(46 * d), main, this::invalidate); fill.setColor(fade(0x26808890, alpha)); c.drawCircle(x, y, size / 2, fill); return; }
        image.setAlpha(Math.round(255 * Math.min(1, alpha))); r.set(x - size / 2, y - size / 2, x + size / 2, y + size / 2); c.drawBitmap(a.pic, null, r, image); line.setStrokeWidth(size * .018f); line.setColor(fade(0x4D808890, alpha)); c.drawCircle(x, y, size / 2 - size * .009f, line);
    }
    void check(Canvas c, float x, float y, float s) { if (s <= .4f) return; fill.setColor(card); c.drawCircle(x, y, s + 2 * d, fill); fill.setColor(accent); c.drawCircle(x, y, s, fill); line.setColor(light(accent) ? 0xFF111214 : 0xFFFFFFFF); line.setStrokeWidth(s * .19f); c.drawLine(x - s * .4f, y, x - s * .08f, y + s * .34f, line); c.drawLine(x - s * .08f, y + s * .34f, x + s * .44f, y - s * .3f, line); }
    void dashes(Canvas c, float x, float y, float s, int color) { line.setColor(color); line.setStrokeWidth(1.6f * d); line.setPathEffect(new DashPathEffect(new float[]{5 * d, 4.5f * d}, 0)); c.drawCircle(x, y, s, line); line.setPathEffect(null); line.setStrokeWidth(2.2f * d); c.drawLine(x - 7 * d, y, x + 7 * d, y, line); c.drawLine(x, y - 7 * d, x, y + 7 * d, line); }

    float pick(Canvas c, String[] words, float right, float y, float where, float a) {
        float[] w = new float[words.length]; float all = 6 * d; for (int i = 0; i < w.length; i++) { w[i] = wide(I18n.cs(words[i]), 13, true) + 24 * d; all += w[i]; } float l = right - all, x = l + 3 * d; fill.setColor(fade(text, .08f * a)); r.set(l, y - 17 * d, right, y + 17 * d); c.drawRoundRect(r, 17 * d, 17 * d, fill);
        int one = Math.max(0, Math.min(w.length - 1, (int) Math.floor(where))), two = Math.min(w.length - 1, one + 1); float p = Math.max(0, Math.min(1, where - one)), x1 = x, x2; for (int i = 0; i < one; i++) x1 += w[i]; x2 = x1 + (two > one ? w[one] : 0); float pl = x1 + (x2 - x1) * p, pw = w[one] + (w[two] - w[one]) * p; fill.setColor(fade(accent, a)); r.set(pl, y - 14 * d, pl + pw, y + 14 * d); c.drawRoundRect(r, 14 * d, 14 * d, fill);
        int on = light(accent) ? 0xFF111214 : 0xFFFFFFFF; for (int i = 0; i < w.length; i++) { float near = Math.max(0, 1 - Math.abs(where - i)); write(c, I18n.cs(words[i]), x + w[i] / 2, y, 13, fade(blend(soft, on, near), a), true, Paint.Align.CENTER); x += w[i]; } return l;
    }
    int picked(String[] words, float right, float x) { float all = 6 * d; float[] w = new float[words.length]; for (int i = 0; i < w.length; i++) { w[i] = wide(I18n.cs(words[i]), 13, true) + 24 * d; all += w[i]; } float l = right - all + 3 * d; for (int i = 0; i < w.length; i++) { if (x < l + w[i]) return x < l - 8 * d ? -1 : i; l += w[i]; } return x < right + 8 * d ? w.length - 1 : -1; }
    void toggle(Canvas c, float right, float y, float on, float a) { float w = 50 * d, h = 30 * d; r.set(right - w, y - h / 2, right, y + h / 2); fill.setColor(fade(blend(blend(card, text, .16f), accent, on), a)); c.drawRoundRect(r, h / 2, h / 2, fill); fill.setColor(fade(blend(blend(card, text, .6f), light(accent) ? 0xFF111214 : 0xFFFFFFFF, on), a)); c.drawCircle(right - w + h / 2 + (w - h) * on, y, (8 + 3 * Math.max(0, Math.min(1.2f, on))) * d, fill); }

    static final class Cell { final int grid, index; Cell(int grid, int index) { this.grid = grid; this.index = index; } @Override public boolean equals(Object o) { return o instanceof Cell && ((Cell) o).grid == grid && ((Cell) o).index == index; } @Override public int hashCode() { return grid * 1000 + index; } }
    float gridHigh(int n) { return ((n + COLUMNS - 1) / COLUMNS * CELL + 22) * d; }
    float cellX(int i) { return getWidth() / (float) COLUMNS * (i % COLUMNS + .5f); } float cellY(float top, int i) { return top + (10 + i / COLUMNS * CELL + 32) * d; }
    boolean shown(float y) { return y > seen.top - 70 * d && y < seen.bottom + 60 * d; }
    int cell(float x, float y, float top, int n) { if (y < top || y > top + gridHigh(n) || n == 0) return -1; int i = (int) Math.floor((y - top - 6 * d) / (CELL * d)) * COLUMNS + Math.max(0, Math.min(COLUMNS - 1, (int) (x / (getWidth() / (float) COLUMNS)))); return i < 0 || i >= n ? -1 : i; }
    void app(Canvas c, CarStudio.App a, String name, float x, float y, float size, Object what, int color) { float down = what.equals(pressed) ? press.v : 0; icon(c, a, x, y, size * d * (1 - .1f * down), 1); write(c, cut(name, 11.5f, getWidth() / (float) COLUMNS - 8 * d), x, y + 36 * d, 11.5f, color, false, Paint.Align.CENTER); }

    float tapX; void click() { playSoundEffect(android.view.SoundEffectConstants.CLICK); performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); }
    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY(); switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: downX = x; downY = y; tapping = true; pressed = at(x, y); if (pressed != null) { press.to = 1; kick(); } return true;
            case MotionEvent.ACTION_MOVE: if (tapping && Math.hypot(x - downX, y - downY) > ViewConfiguration.get(getContext()).getScaledTouchSlop()) { tapping = false; press.to = 0; kick(); } return true;
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL: press.to = 0; if (tapping && e.getActionMasked() == MotionEvent.ACTION_UP && pressed != null) { tapX = x; tap(pressed); } tapping = false; kick(); return true;
        } return super.onTouchEvent(e);
    }

    void save(final String command, final String what, final Runnable failed) { page.run(() -> { final boolean ok = Root.run(command) != null; main.post(() -> { if (ok) Health.solved(id(), what); else { Health.problem(id(), what, "What you change on this page isn't saved"); page.say("Couldn't save. Check root access and try again."); failed.run(); } }); }); }
}
