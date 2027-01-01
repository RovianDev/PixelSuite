package io.github.pixelsuite;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.CornerPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

final class RiskAsk {
      private static final int RED = 0xffff0000; private static final long WAIT = 5000;
    private static RiskAsk sOpen;
    private final Activity activity; private final Dialog window; private final FrameLayout root; private final LinearLayout card; private final Sign sign; private final Yes yes; private final Runnable agreed; private final boolean dark; private final int ink, soft;
    private long since; private boolean ready, closing; private int second = -1;

    static void show(Activity a, View from, int ink, int soft, boolean dark, String title, String text, Runnable yes) {
        if (sOpen != null && sOpen.window.isShowing()) return;
        try { sOpen = new RiskAsk(a, from, ink, soft, dark, title, text, yes); Health.solved("CarStudio", "Warning"); }
        catch (Throwable t) { sOpen = null; Health.problem("CarStudio", "Warning", "The question before Video while driving doesn't open, so it stays off: " + t); }
    }

    private RiskAsk(Activity a, View from, int ink, int soft, boolean dark, String title, String text, Runnable agreed) {
        activity = a; this.agreed = agreed; this.dark = dark; this.ink = ink; this.soft = soft;
        window = new Dialog(a, android.R.style.Theme_Translucent_NoTitleBar) { @Override public void onBackPressed() { close(false); } };
        root = new FrameLayout(a); root.setBackgroundColor(AppSurfaces.active(a) ? 0xb8000000 : 0x8c000000); root.setPadding(dp(20), dp(40), dp(20), dp(40)); root.setClickable(true); root.setOnClickListener(v -> close(false)); root.setLayoutDirection(I18n.rtl() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        card = new LinearLayout(a); card.setOrientation(LinearLayout.VERTICAL); card.setGravity(Gravity.CENTER_HORIZONTAL); card.setPadding(dp(22), dp(24), dp(22), dp(22)); card.setBackground(AppSurfaces.dialog(a, 32)); card.setElevation(AppSurfaces.active(a) ? 0 : dp(10)); card.setClickable(true);
        sign = new Sign(a); card.addView(sign, new LinearLayout.LayoutParams(dp(88), dp(88)));
        TextView head = words(title, 21, ink); head.setTypeface(I18n.medium()); head.setGravity(Gravity.CENTER); LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(-1, -2); at.topMargin = dp(16); card.addView(head, at);
        LinearLayout read = new LinearLayout(a); read.setOrientation(LinearLayout.VERTICAL); TextView body = words(text, 15, soft); body.setGravity(Gravity.CENTER); read.addView(body, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout box = new LinearLayout(a); box.setOrientation(LinearLayout.VERTICAL); box.setPadding(dp(16), dp(13), dp(16), dp(14)); GradientDrawable back = new GradientDrawable(); back.setCornerRadius(dp(20)); back.setColor(dark ? 0x2eff0000 : 0x17ff0000); back.setStroke(dp(1.5f), RED); box.setBackground(back);
        TextView own = words("Use it at your own risk", 16, dark ? 0xffff5a5a : 0xffc40000); own.setTypeface(I18n.medium()); own.setGravity(Gravity.CENTER); box.addView(own, new LinearLayout.LayoutParams(-1, -2));
        TextView law = words("RovianDev isn't responsible for any damage, accident or fine it may cause. If you turn it on, you're responsible.", 14, ink); law.setGravity(Gravity.CENTER); at = new LinearLayout.LayoutParams(-1, -2); at.topMargin = dp(4); box.addView(law, at);
        at = new LinearLayout.LayoutParams(-1, -2); at.topMargin = dp(16); read.addView(box, at);
        ScrollView more = new SpringScroll(a); more.setVerticalScrollBarEnabled(false); more.addView(read); at = new LinearLayout.LayoutParams(-1, -2, 1); at.topMargin = dp(8); card.addView(more, at);
        LinearLayout pair = new LinearLayout(a); TextView no = words("No", 17, ink); no.setTypeface(I18n.medium()); no.setGravity(Gravity.CENTER); GradientDrawable pill = new GradientDrawable(); pill.setCornerRadius(dp(27)); pill.setColor(ink & 0xffffff | (dark ? 0x26000000 : 0x18000000)); no.setBackground(new RippleDrawable(ColorStateList.valueOf(ink & 0xffffff | 0x33000000), pill, null)); no.setClickable(true); no.setOnClickListener(v -> { v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); close(false); });
        yes = new Yes(a); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(0, dp(54), 1), r = new LinearLayout.LayoutParams(0, dp(54), 1); r.setMarginStart(dp(10)); pair.addView(no, l); pair.addView(yes, r); at = new LinearLayout.LayoutParams(-1, -2); at.topMargin = dp(20); card.addView(pair, at);
        root.addView(card, new FrameLayout.LayoutParams(Math.min(dp(360), a.getResources().getDisplayMetrics().widthPixels - dp(40)), -2, Gravity.CENTER));

        window.setContentView(root, new ViewGroup.LayoutParams(-1, -1)); Window w = window.getWindow(); w.setBackgroundDrawable(new ColorDrawable(0)); w.setLayout(-1, -1); w.setWindowAnimations(0); w.setDimAmount(0); bars(w);
        final int[] spot = new int[2]; from.getLocationOnScreen(spot); spot[0] += from.getWidth() / 2; spot[1] += from.getHeight() / 2; final boolean move = AppMotion.enabled(a); if (move) { root.getBackground().setAlpha(0); card.setVisibility(View.INVISIBLE); }

        final View page = a.getWindow().getDecorView(); page.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() { public void onViewAttachedToWindow(View v) { } public void onViewDetachedFromWindow(View v) { page.removeOnAttachStateChangeListener(this); gone(); } });
        window.show(); since = SystemClock.uptimeMillis();
        root.post(() -> {
            int[] at2 = new int[2]; card.getLocationOnScreen(at2); card.setPivotX(Math.max(0, Math.min(card.getWidth(), spot[0] - at2[0]))); card.setPivotY(Math.max(0, Math.min(card.getHeight(), spot[1] - at2[1])));
            since = SystemClock.uptimeMillis() + (move ? 350 : 0); card.setVisibility(View.VISIBLE); if (!move) return;
            View all = window.getWindow().getDecorView(); if (root.getHeight() < all.getRootView().getHeight() || at2[1] < 0) Health.problem("CarStudio", "Warning", "The question doesn't cover the whole screen"); fade(root.getBackground().getAlpha(), AppSurfaces.active(activity) ? 0xb8 : 0x8c, 260); SearchOverlay.bloomIn(card); sign.swing();
        });
    }

    private void bars(Window w) {
        w.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS | WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION); w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS); w.setStatusBarColor(0); w.setNavigationBarColor(0);
        WindowManager.LayoutParams p = w.getAttributes(); p.layoutInDisplayCutoutMode = 3; w.setAttributes(p);
        for (String m : new String[]{"setStatusBarContrastEnforced", "setNavigationBarContrastEnforced"}) try { Window.class.getMethod(m, boolean.class).invoke(w, false); } catch (Throwable older) { }
        int page = activity.getWindow().getDecorView().getSystemUiVisibility() & (View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        w.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION | page);
    }
    private int dp(float v) { return Math.round(v * activity.getResources().getDisplayMetrics().density); }
    private TextView words(String t, int size, int color) { TextView v = new TextView(activity); v.setText(I18n.cs(t)); v.setTextSize(size); v.setTextColor(color); v.setLineSpacing(dp(2), 1); return v; }
    private void fade(int from, int to, int time) { android.animation.ValueAnimator f = android.animation.ValueAnimator.ofInt(from, to); f.setDuration(time); f.setInterpolator(new DecelerateInterpolator(1.6f)); f.addUpdateListener(v -> root.setBackgroundColor((Integer) v.getAnimatedValue() << 24)); f.start(); }

    private float passed() {
        float p = Math.max(0, Math.min(1, (SystemClock.uptimeMillis() - since) / (float) WAIT)); int left = (int) Math.ceil((1 - p) * WAIT / 1000f);
        if (left != second && !closing) { if (second > 0 && left > 0) yes.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); second = left; yes.setContentDescription(left > 0 ? I18n.t("Yes") + " " + left : I18n.t("Yes")); }
        if (p == 1 && !ready && !closing) { ready = true; yes.performHapticFeedback(16); if (AppMotion.enabled(activity)) yes.post(() -> yes.animate().scaleX(1.06f).scaleY(1.06f).setDuration(120).withEndAction(() -> yes.animate().scaleX(1).scaleY(1).setDuration(460).setInterpolator(new OvershootInterpolator(2.6f)).withEndAction(null).start()).start()); }
        return p;
    }
    private void close(final boolean on) {
        if (closing) return; closing = true; Runnable end = () -> { gone(); if (on) agreed.run(); };
        if (!AppMotion.enabled(activity)) { end.run(); return; } int now = AppSurfaces.active(activity) ? 0xb8 : 0x8c; fade(now, 0, 220); SearchOverlay.bloomOut(card, end);
    }
    private void gone() { closing = true; if (sOpen == this) sOpen = null; try { if (window.isShowing()) window.dismiss(); } catch (Throwable late) { Health.caught(late); } }

    private final class Yes extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG); private final RectF all = new RectF(); private final Path shape = new Path(); private final String word = I18n.t("Yes");
        Yes(Context c) {
            super(c); text.setTypeface(I18n.medium()); text.setTextSize(17 * getResources().getDisplayMetrics().scaledDensity); setClickable(true); setFocusable(true); setContentDescription(word);
            setOnClickListener(v -> { if (ready) { v.performHapticFeedback(16); close(true); return; } v.performHapticFeedback(17); if (AppMotion.enabled(getContext())) { v.animate().cancel(); android.animation.ObjectAnimator no = android.animation.ObjectAnimator.ofFloat(v, "translationX", 0, dp(5), -dp(4), dp(3), -dp(2), 0); no.setDuration(340); no.start(); } });
        }
        @Override protected void onDraw(Canvas c) {
            float p = passed(), w = getWidth(), h = getHeight(), edge = w * p; boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL; all.set(0, 0, w, h); shape.rewind(); shape.addRoundRect(all, h / 2, h / 2, Path.Direction.CW); c.save(); c.clipPath(shape);
            c.drawColor(dark ? 0x38ff0000 : 0x24ff0000); fill.setColor(RED); if (rtl) c.drawRect(w - edge, 0, w, h, fill); else c.drawRect(0, 0, edge, h, fill);
            c.save(); if (rtl) c.clipRect(w - edge, 0, w, h); else c.clipRect(0, 0, edge, h); label(c, p, w, h, 0xffffffff); c.restore(); c.save(); if (rtl) c.clipRect(0, 0, w - edge, h); else c.clipRect(edge, 0, w, h); label(c, p, w, h, dark ? 0xffff8a8a : 0xffb00000); c.restore(); c.restore();
            if (p < 1 && !closing) postInvalidateOnAnimation();
        }
        private void label(Canvas c, float p, float w, float h, int color) {
            float s = (1 - p) * WAIT / 1000f; int n = (int) Math.ceil(s); float in = Math.min(1, (n - s) / .24f); if (n == WAIT / 1000) in = 1; in = 1 - (1 - in) * (1 - in); float base = h / 2 - (text.ascent() + text.descent()) / 2, word1 = text.measureText(word), gap = dp(9), num = text.measureText("0"), out = Math.max(0, Math.min(1, s / .3f)), wide = word1 + (gap + num) * out, x = (w - wide) / 2; boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
            text.setColor(color); c.drawText(word, rtl ? x + (gap + num) * out : x, base, text); if (n < 1) return; float at = rtl ? x : x + word1 + gap; int a = color >>> 24;
            text.setAlpha(Math.round(a * in * out)); c.drawText(String.valueOf(n), at, base + (1 - in) * h * .28f, text); if (in < 1 && n < WAIT / 1000) { text.setAlpha(Math.round(a * (1 - in))); c.drawText(String.valueOf(n + 1), at, base - in * h * .28f, text); }
        }
    }

    private final class Sign extends View {
        private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG); private final Path shape = new Path(); private final RectF ring = new RectF(); private float tilt;
        Sign(Context c) { super(c); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
        void swing() { android.animation.ValueAnimator s = android.animation.ValueAnimator.ofFloat(0, -11, 9, -6, 4, -2, 0); s.setStartDelay(420); s.setDuration(820); s.addUpdateListener(v -> { tilt = (Float) v.getAnimatedValue(); invalidate(); }); s.start(); }
        @Override protected void onDraw(Canvas c) {
            float p = passed(), w = getWidth(), m = w / 2, line = w * .055f; pen.setPathEffect(null); pen.setStyle(Paint.Style.FILL); pen.setColor(dark ? 0x26ff0000 : 0x14ff0000); c.drawCircle(m, m, m, pen);
            pen.setStyle(Paint.Style.STROKE); pen.setStrokeCap(Paint.Cap.ROUND); pen.setStrokeWidth(line); pen.setColor(0x33ff0000); c.drawCircle(m, m, m - line / 2, pen); ring.set(line / 2, line / 2, w - line / 2, w - line / 2); pen.setColor(RED); if (p < 1) c.drawArc(ring, -90, 360 * (1 - p), false, pen);
            c.save(); c.rotate(tilt, m, w * .3f); shape.rewind(); shape.moveTo(m, w * .235f); shape.lineTo(w * .775f, w * .7f); shape.lineTo(w * .225f, w * .7f); shape.close(); pen.setStyle(Paint.Style.FILL); pen.setPathEffect(new CornerPathEffect(w * .08f)); c.drawPath(shape, pen);
            pen.setPathEffect(null); pen.setColor(0xffffffff); c.drawRoundRect(m - w * .026f, w * .385f, m + w * .026f, w * .535f, w * .026f, w * .026f, pen); c.drawCircle(m, w * .605f, w * .032f, pen); c.restore(); if (p < 1 && !closing) postInvalidateOnAnimation();
        }
    }
}
