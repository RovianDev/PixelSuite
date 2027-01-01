package io.github.pixelsuite;

import android.animation.ValueAnimator;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SweepGradient;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

final class ColorSheet extends SpringScroll {
    interface Done { void picked(String value); }
    static final String OWN = "Pick your own color";
    private static final int[] RAINBOW = {0xffff0000, 0xffffff00, 0xff00ff00, 0xff00ffff, 0xff0000ff, 0xffff00ff, 0xffff0000};
    private final LinearLayout list; private final int ink, sub, accent; private final float d; private final Done done;
    private final FrameLayout panel; private final Wheel wheel; private final Light light; private final Dot now; private final EditText code; private final EditText[] rgb = new EditText[3];
    private final float[] hsv = {214, 0.69f, 0.96f}; private boolean writing, open; private ValueAnimator moving;

    ColorSheet(Context c, String current, String[] labels, String[] values, int[] colors, int ink, int sub, int accent, Done done) {
        super(c); this.ink = ink; this.sub = sub; this.accent = accent; this.done = done; d = c.getResources().getDisplayMetrics().density;
        setVerticalScrollBarEnabled(false); setOverScrollMode(OVER_SCROLL_NEVER); setLayoutDirection(I18n.rtl() ? LAYOUT_DIRECTION_RTL : LAYOUT_DIRECTION_LTR);
        list = new LinearLayout(c); list.setOrientation(LinearLayout.VERTICAL); list.setPadding(0, px(4), 0, px(8)); addView(list, new LayoutParams(-1, -2));
        final int own = current != null && current.startsWith("#") ? ColorNames.parse(current) : 0; if (own != 0) Color.colorToHSV(own, hsv);
        int at = values == null ? -1 : java.util.Arrays.asList(values).indexOf(current == null || current.isEmpty() ? values[0] : current); if (at < 0 && own == 0) at = 0;
        panel = new FrameLayout(c); wheel = new Wheel(c); light = new Light(c); now = new Dot(c, 0, false); code = field(c, 7); build(c);
        if (labels == null) list.addView(panel, new LinearLayout.LayoutParams(-1, -2));
        for (int i = 0; labels != null && i < labels.length; i++) {
            final String value = values[i]; row(c, labels[i], colors[i], i == at, false, new OnClickListener() { @Override public void onClick(View v) { v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); ColorSheet.this.done.picked(value); } });
            if (i == 0) { row(c, I18n.t(OWN), own, own != 0, true, new OnClickListener() { @Override public void onClick(View v) { v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); toggle(); } }); list.addView(panel, new LinearLayout.LayoutParams(-1, 0)); panel.setVisibility(GONE); }
        }
        show(true, true);
    }

    static ColorSheet wheel(Context c, int now, int ink, int sub, int accent, Done done) { return new ColorSheet(c, ColorNames.hex(now), null, null, null, ink, sub, accent, done); }
    private int px(float v) { return Math.round(v * d); }
    private TextView text(Context c, String s, float size, int color, boolean bold) { TextView t = new TextView(c); t.setText(s); t.setTextSize(size); t.setTextColor(color); if (bold) t.setTypeface(I18n.medium()); return t; }

    private void row(Context c, String label, int color, boolean on, boolean own, OnClickListener tap) {
        LinearLayout r = new LinearLayout(c); r.setGravity(Gravity.CENTER_VERTICAL); r.setPadding(px(24), px(9), px(24), px(9)); r.setMinimumHeight(px(52)); r.setClickable(true); r.setFocusable(true); r.setOnClickListener(tap); r.setContentDescription(label);
        r.setBackground(new RippleDrawable(ColorStateList.valueOf(accent & 0xffffff | 0x26000000), null, new android.graphics.drawable.ColorDrawable(-1)));
        r.addView(new Dot(c, own ? 1 : color, own), new LinearLayout.LayoutParams(px(30), px(30)));
        TextView t = text(c, label, 16, on ? accent : ink, on); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1); lp.setMarginStart(px(18)); r.addView(t, lp);
        if (own && color != 0) { TextView h = text(c, ColorNames.hex(color), 14, sub, false); h.setTextDirection(TEXT_DIRECTION_LTR); r.addView(h); Dot is = new Dot(c, color, false); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(px(20), px(20)); p.setMarginStart(px(8)); r.addView(is, p); }
        else if (on) { View tick = new Tick(c, accent); r.addView(tick, new LinearLayout.LayoutParams(px(22), px(22))); }
        list.addView(r, new LinearLayout.LayoutParams(-1, -2));
    }

    private EditText field(Context c, int most) {
        EditText e = new EditText(c); e.setSingleLine(true); e.setTextColor(ink); e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16); e.setTextDirection(TEXT_DIRECTION_LTR); e.setGravity(Gravity.CENTER); e.setSelectAllOnFocus(true); e.setImeOptions(EditorInfo.IME_ACTION_DONE); e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(most)});
        GradientDrawable g = new GradientDrawable(); g.setCornerRadius(px(14)); g.setColor(ink & 0xffffff | 0x14000000); e.setBackground(g); e.setPadding(px(8), px(10), px(8), px(10)); return e;
    }
    private void build(Context c) {
        LinearLayout in = new LinearLayout(c); in.setOrientation(LinearLayout.VERTICAL); in.setGravity(Gravity.CENTER_HORIZONTAL); in.setPadding(px(20), px(6), px(20), px(14)); panel.addView(in, new FrameLayout.LayoutParams(-1, -2)); panel.setClipChildren(true);
        in.addView(wheel, new LinearLayout.LayoutParams(px(228), px(228)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, px(38)); lp.topMargin = px(12); in.addView(light, lp);
        LinearLayout line = new LinearLayout(c); line.setGravity(Gravity.CENTER_VERTICAL); line.setLayoutDirection(LAYOUT_DIRECTION_LTR); lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = px(14); in.addView(line, lp);
        line.addView(now, new LinearLayout.LayoutParams(px(42), px(42))); code.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); code.setContentDescription(I18n.t("Color code"));
        lp = new LinearLayout.LayoutParams(0, -2, 1); lp.leftMargin = px(12); line.addView(code, lp);
        lp = new LinearLayout.LayoutParams(-2, -2); lp.leftMargin = px(10); line.addView(button(c, "Copy", false, new OnClickListener() { @Override public void onClick(View v) {
            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); ((ClipboardManager) getContext().getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Color", ColorNames.hex(color()))); flash((TextView) v);
        } }), lp);
        LinearLayout nums = new LinearLayout(c); nums.setLayoutDirection(LAYOUT_DIRECTION_LTR); nums.setGravity(Gravity.CENTER_VERTICAL); lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = px(10); in.addView(nums, lp);
        String[] names = {"R", "G", "B"};
        for (int i = 0; i < 3; i++) {
            TextView n = text(c, names[i], 14, sub, true); LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2); if (i > 0) p.leftMargin = px(12); nums.addView(n, p);
            rgb[i] = field(c, 3); rgb[i].setInputType(InputType.TYPE_CLASS_NUMBER); rgb[i].setContentDescription(I18n.t(i == 0 ? "Red" : i == 1 ? "Green" : "Blue")); p = new LinearLayout.LayoutParams(0, -2, 1); p.leftMargin = px(6); nums.addView(rgb[i], p);
            rgb[i].addTextChangedListener(new Typed() { @Override void typed(String s) { int[] v = new int[3]; try { for (int j = 0; j < 3; j++) { v[j] = Integer.parseInt(rgb[j].getText().toString()); if (v[j] > 255) return; } } catch (NumberFormatException half) { return; } Color.colorToHSV(Color.rgb(v[0], v[1], v[2]), hsv); show(true, false); } });
        }
        code.addTextChangedListener(new Typed() { @Override void typed(String s) { String h = s.trim(); if (h.startsWith("#")) h = h.substring(1); if (h.length() != 6 || !h.matches("[0-9a-fA-F]{6}")) return; Color.colorToHSV(ColorNames.parse(h), hsv); show(false, true); } });
        lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = px(14); in.addView(button(c, "Use this color", true, new OnClickListener() { @Override public void onClick(View v) { v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); done.picked(ColorNames.hex(color())); } }), lp);
    }
    private abstract class Typed implements TextWatcher {
        abstract void typed(String s);
        @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { } @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
        @Override public void afterTextChanged(Editable e) { if (!writing) typed(e.toString()); }
    }
    private TextView button(Context c, String label, boolean full, OnClickListener tap) {
        TextView b = text(c, I18n.t(label), 15, full ? ColorNames.on(accent) : accent, true); b.setGravity(Gravity.CENTER); b.setPadding(px(18), px(12), px(18), px(12)); b.setSingleLine(true);
        GradientDrawable g = new GradientDrawable(); g.setCornerRadius(px(22)); g.setColor(full ? accent : accent & 0xffffff | 0x24000000); GradientDrawable mask = new GradientDrawable(); mask.setCornerRadius(px(22)); mask.setColor(-1); b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33808080), g, mask)); b.setOnClickListener(tap); return b;
    }
    private void flash(final TextView b) { b.setText(I18n.t("Copied")); b.animate().scaleX(1.08f).scaleY(1.08f).setDuration(120).withEndAction(new Runnable() { @Override public void run() { b.animate().scaleX(1).scaleY(1).setDuration(320).setInterpolator(new android.view.animation.OvershootInterpolator(2.4f)).start(); } }).start(); b.postDelayed(new Runnable() { @Override public void run() { b.setText(I18n.t("Copy")); } }, 1400); }
    private int color() { return Color.HSVToColor(hsv); }
    private void show(boolean text, boolean numbers) {
        int c = color(); now.set(c); wheel.invalidate(); light.invalidate(); writing = true;
        if (text && !code.isFocused() || text && !ColorNames.hex(c).equalsIgnoreCase(code.getText().toString())) code.setText(ColorNames.hex(c));
        if (numbers) { int[] v = {Color.red(c), Color.green(c), Color.blue(c)}; for (int i = 0; i < 3; i++) if (!String.valueOf(v[i]).equals(rgb[i].getText().toString())) rgb[i].setText(String.valueOf(v[i])); }
        writing = false;
    }

    private void toggle() {
        open = !open; if (moving != null) moving.cancel(); final int from = panel.getHeight(); final View in = panel.getChildAt(0);
        in.measure(MeasureSpec.makeMeasureSpec(list.getWidth(), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)); final int to = open ? in.getMeasuredHeight() : 0; panel.setVisibility(VISIBLE); in.setPivotX(list.getWidth() / 2f); in.setPivotY(0);
        moving = ValueAnimator.ofFloat(0, 1); moving.setDuration(open ? 460 : 280); moving.setInterpolator(open ? new PathInterpolator(0.2f, 0.9f, 0.25f, 1f) : new PathInterpolator(0.3f, 0f, 0.8f, 0.3f));
        moving.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(ValueAnimator a) {
            float k = (Float) a.getAnimatedValue(), shown = open ? k : 1 - k; panel.getLayoutParams().height = Math.round(from + (to - from) * k); panel.requestLayout(); in.setAlpha(Math.max(0, Math.min(1, shown * 1.4f - 0.2f))); in.setScaleX(0.86f + 0.14f * shown); in.setScaleY(0.86f + 0.14f * shown);
        } });
        moving.addListener(new android.animation.AnimatorListenerAdapter() { @Override public void onAnimationEnd(android.animation.Animator a) { if (!open) panel.setVisibility(GONE); else { panel.getLayoutParams().height = -2; panel.requestLayout(); } } }); moving.start();
        if (open) postDelayed(new Runnable() { @Override public void run() { smoothScrollTo(0, 0); } }, 60);
    }

    private static final class Tick extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final Path path = new Path();
        Tick(Context c, int color) { super(c); p.setStyle(Paint.Style.STROKE); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); p.setColor(color); p.setStrokeWidth(2.4f * c.getResources().getDisplayMetrics().density); }
        @Override protected void onDraw(Canvas c) { float w = getWidth(), h = getHeight(); path.rewind(); path.moveTo(w * 0.2f, h * 0.53f); path.lineTo(w * 0.42f, h * 0.74f); path.lineTo(w * 0.82f, h * 0.28f); c.drawPath(path, p); }
    }
    static final class Dot extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private int color; private final boolean rainbow; private final float d;
        Dot(Context c, int color, boolean rainbow) { super(c); this.color = color; this.rainbow = rainbow; d = c.getResources().getDisplayMetrics().density; }
        void set(int c) { color = c; invalidate(); }
        @Override protected void onDraw(Canvas c) {
            float x = getWidth() / 2f, y = getHeight() / 2f, r = Math.min(x, y) - d; p.setShader(null); p.setStyle(Paint.Style.FILL);
            if (rainbow) { p.setShader(new SweepGradient(x, y, RAINBOW, null)); c.drawCircle(x, y, r, p); p.setShader(new RadialGradient(x, y, r, 0xffffffff, 0x00ffffff, Shader.TileMode.CLAMP)); c.drawCircle(x, y, r, p); p.setShader(null); return; }
            if (color == 3) { int[] three = {0xff4c8df6, 0xffea4335, 0xfffbbc04}; for (int i = 0; i < 3; i++) { p.setColor(three[i]); c.drawArc(x - r, y - r, x + r, y + r, -90 + i * 120, 120, true, p); } }
            else if (color == 0) { p.setColor(0xffd9dbe6); c.drawArc(x - r, y - r, x + r, y + r, 90, 180, true, p); p.setColor(0xff3a3c46); c.drawArc(x - r, y - r, x + r, y + r, -90, 180, true, p); }
            else { p.setColor(color); c.drawCircle(x, y, r, p); }
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(0x33808080); c.drawCircle(x, y, r, p);
        }
    }
    private final class Wheel extends View {
        private final Paint hue = new Paint(Paint.ANTI_ALIAS_FLAG), white = new Paint(Paint.ANTI_ALIAS_FLAG), dark = new Paint(Paint.ANTI_ALIAS_FLAG), thumb = new Paint(Paint.ANTI_ALIAS_FLAG); private float press; private int step = -1;
        Wheel(Context c) { super(c); setContentDescription(I18n.t("Color wheel")); }
        private float round() { return Math.min(getWidth(), getHeight()) / 2f - 14 * d; }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { hue.setShader(new SweepGradient(w / 2f, h / 2f, RAINBOW, null)); white.setShader(new RadialGradient(w / 2f, h / 2f, Math.max(1, round()), 0xffffffff, 0x00ffffff, Shader.TileMode.CLAMP)); }
        @Override protected void onDraw(Canvas c) {
            float x = getWidth() / 2f, y = getHeight() / 2f, r = round(); c.drawCircle(x, y, r, hue); c.drawCircle(x, y, r, white); dark.setColor(Math.round(255 * (1 - hsv[2])) << 24); c.drawCircle(x, y, r, dark);
            double a = Math.toRadians(hsv[0]); float tx = x + (float) Math.cos(a) * r * hsv[1], ty = y + (float) Math.sin(a) * r * hsv[1], big = (11 + 6 * press) * d;
            thumb.setStyle(Paint.Style.FILL); thumb.setColor(0x40000000); c.drawCircle(tx, ty + d, big + 2.5f * d, thumb); thumb.setColor(0xffffffff); c.drawCircle(tx, ty, big + 1.5f * d, thumb); thumb.setColor(color()); c.drawCircle(tx, ty, big - 1.5f * d, thumb);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            int what = e.getActionMasked(); if (what == MotionEvent.ACTION_DOWN) { float dx = e.getX() - getWidth() / 2f, dy = e.getY() - getHeight() / 2f; if (Math.hypot(dx, dy) > round() + 18 * d) return false; ColorSheet.this.requestDisallowInterceptTouchEvent(true); getParent().requestDisallowInterceptTouchEvent(true); spring(1); quiet(); }
            if (what == MotionEvent.ACTION_UP || what == MotionEvent.ACTION_CANCEL) { spring(0); return true; }
            float dx = e.getX() - getWidth() / 2f, dy = e.getY() - getHeight() / 2f; hsv[0] = (float) ((Math.toDegrees(Math.atan2(dy, dx)) + 360) % 360); hsv[1] = Math.min(1, (float) Math.hypot(dx, dy) / Math.max(1, round())); if (hsv[2] < 0.05f) hsv[2] = 1;
            int s = (int) (hsv[0] / 30); if (s != step) { if (step >= 0) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); step = s; } show(true, true); return true;
        }
        private void spring(float to) { ValueAnimator a = ValueAnimator.ofFloat(press, to); a.setDuration(260); a.setInterpolator(new android.view.animation.OvershootInterpolator(2f)); a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(ValueAnimator v) { press = (Float) v.getAnimatedValue(); invalidate(); } }); a.start(); }
    }
    private void quiet() { View f = findFocus(); if (f instanceof EditText) { f.clearFocus(); ((android.view.inputmethod.InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(getWindowToken(), 0); } }
    private final class Light extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), t = new Paint(Paint.ANTI_ALIAS_FLAG); private final RectF r = new RectF();
        Light(Context c) { super(c); setContentDescription(I18n.t("Brightness")); }
        @Override protected void onDraw(Canvas c) {
            float in = 14 * d, h = 14 * d, y = getHeight() / 2f; int full = Color.HSVToColor(new float[]{hsv[0], hsv[1], 1}); p.setShader(new LinearGradient(in, 0, getWidth() - in, 0, 0xff000000, full, Shader.TileMode.CLAMP)); r.set(in - h / 2, y - h / 2, getWidth() - in + h / 2, y + h / 2); c.drawRoundRect(r, h / 2, h / 2, p);
            float x = in + (getWidth() - 2 * in) * hsv[2]; t.setColor(0x40000000); c.drawCircle(x, y + d, 13.5f * d, t); t.setColor(0xffffffff); c.drawCircle(x, y, 12.5f * d, t); t.setColor(color()); c.drawCircle(x, y, 9.5f * d, t);
        }
        @Override public boolean onTouchEvent(MotionEvent e) { if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { ColorSheet.this.requestDisallowInterceptTouchEvent(true); getParent().requestDisallowInterceptTouchEvent(true); quiet(); } float in = 14 * d; hsv[2] = Math.max(0, Math.min(1, (e.getX() - in) / Math.max(1, getWidth() - 2 * in))); show(true, true); return true; }
    }
}
