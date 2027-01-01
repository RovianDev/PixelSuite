package io.github.pixelsuite;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

final class BloomCard {
    private final FrameLayout root;
    private final LinearLayout card;
    private final TextView title, message;
    private final Bar bar;
    private boolean closing;
    private final long born = android.os.SystemClock.uptimeMillis();

    private BloomCard(Activity a, Drawable icon, CharSequence t, CharSequence m) {
        float d = a.getResources().getDisplayMetrics().density;
        boolean night = FrostedSurface.dark(a);
        boolean black = AppSurfaces.active(a);
        int ink = color(a, night ? "system_on_surface_dark" : "system_on_surface_light", night ? 0xFFE6E1E5 : 0xFF1D1B20);
        int sub = color(a, night ? "system_on_surface_variant_dark" : "system_on_surface_variant_light", night ? 0xFFCAC4D0 : 0xFF49454F);
        int accent = color(a, night ? "system_primary_dark" : "system_primary_light", night ? 0xFFD0BCFF : 0xFF6750A4);

        Window w = a.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.setDimAmount(0f);
        a.overridePendingTransition(0, 0);

        root = new FrameLayout(a);
        root.setBackgroundColor(Color.argb(Math.round(255 * (black ? SuperDarkPalette.DIM : 0.4f)), 0, 0, 0));
        root.setAlpha(0f);

        card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = Math.round(24 * d);
        card.setPadding(pad, pad, pad, Math.round(26 * d));
        card.setBackground(AppSurfaces.dialog(a, 30));
        card.setElevation(black ? 0 : 10 * d);
        card.setLayoutDirection(I18n.rtl() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);

        if (icon != null) {
            ImageView iv = new ImageView(a);
            iv.setImageDrawable(icon);
            int s = Math.round(56 * d);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(s, s);
            lp.bottomMargin = Math.round(14 * d);
            card.addView(iv, lp);
        }
        title = new TextView(a);
        title.setText(t);
        title.setTextColor(ink);
        title.setTextSize(18);
        title.setTypeface(I18n.medium());
        title.setGravity(Gravity.CENTER);
        title.setMaxLines(2);
        card.addView(title, new LinearLayout.LayoutParams(-1, -2));

        message = new TextView(a);
        message.setText(m);
        message.setTextColor(sub);
        message.setTextSize(14);
        message.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, -2);
        mp.topMargin = Math.round(6 * d);
        card.addView(message, mp);

        bar = new Bar(a, (sub & 0x00FFFFFF) | 0x33000000, accent);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, Math.round(6 * d));
        bp.topMargin = Math.round(20 * d);
        card.addView(bar, bp);

        int width = Math.min(Math.round(320 * d), a.getResources().getDisplayMetrics().widthPixels - Math.round(48 * d));
        root.addView(card, new FrameLayout.LayoutParams(width, -2, Gravity.CENTER));
        a.setContentView(root, new ViewGroup.LayoutParams(-1, -1));

        card.setVisibility(View.INVISIBLE);
        root.post(() -> {
            root.animate().alpha(1f).setDuration(220).setInterpolator(new DecelerateInterpolator(1.6f)).start();
            card.setVisibility(View.VISIBLE);
            SearchOverlay.bloomIn(card);
            check(a, night, black);
        });
    }

    private void check(Activity a, boolean night, boolean black) {
        try {
            int want = black ? SuperDarkPalette.BACKGROUND : AppSurfaces.normalCard(a);
            int lum = (Color.red(want) * 299 + Color.green(want) * 587 + Color.blue(want) * 114) / 1000;
            int ink = title.getCurrentTextColor();
            int inkLum = (Color.red(ink) * 299 + Color.green(ink) * 587 + Color.blue(ink) * 114) / 1000;
            if (Math.abs(lum - inkLum) < 90) Health.problem("BloomCard", "card text hard to read", "the card's text and its surface are too close (" + (black ? "Super Dark" : night ? "dark" : "light") + ", surface style " + SurfaceStyle.NAMES[SurfaceStyle.get(a)] + ")");
            if (night != (lum < 128)) Health.problem("BloomCard", "card surface wrong theme", "the card's surface doesn't follow the " + (night ? "dark" : "light") + " theme");
        } catch (Throwable t) { Health.caught(t); }
    }

    private static int color(Activity a, String name, int fallback) {
        try {
            int id = a.getResources().getIdentifier(name, "color", "android");
            if (id != 0) return a.getResources().getColor(id, a.getTheme());
        } catch (Throwable ignored) { }
        return fallback;
    }

    static BloomCard show(Activity a, Drawable icon, CharSequence title, CharSequence message) {
        return new BloomCard(a, icon, title, message);
    }

    void setMessage(CharSequence m) { message.setText(m); }

    void setProgress(int permille) { bar.to(Math.max(0, Math.min(1000, permille)) / 1000f); }

    void dismiss(final Runnable end) {
        if (closing) return;
        long left = born + 760 - android.os.SystemClock.uptimeMillis();
        if (left > 0) { root.postDelayed(() -> dismiss(end), left); return; }
        closing = true;
        root.animate().cancel();
        root.animate().alpha(0f).setStartDelay(60).setDuration(200).start();
        SearchOverlay.bloomOut(card, () -> { if (end != null) end.run(); });
    }

    static void finishQuietly(Activity a) {
        a.finish();
        a.overridePendingTransition(0, 0);
    }

    private static final class Bar extends View {
        private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private float shown, target;
        private ValueAnimator glide;

        Bar(Activity a, int trackColor, int fillColor) {
            super(a);
            track.setColor(trackColor);
            fill.setColor(fillColor);
        }

        void to(float v) {
            if (v <= target && v != 0) return;
            target = v;
            if (glide != null) glide.cancel();
            glide = ValueAnimator.ofFloat(shown, v);
            glide.setDuration(260);
            glide.setInterpolator(new DecelerateInterpolator(1.8f));
            glide.addUpdateListener(an -> { shown = (Float) an.getAnimatedValue(); invalidate(); });
            glide.start();
        }

        @Override protected void onDraw(Canvas c) {
            float h = getHeight(), rad = h / 2f;
            boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
            r.set(0, 0, getWidth(), h);
            c.drawRoundRect(r, rad, rad, track);
            if (shown > 0) {
                float wide = Math.max(h, getWidth() * shown);
                if (rtl) r.set(getWidth() - wide, 0, getWidth(), h); else r.set(0, 0, wide, h);
                c.drawRoundRect(r, rad, rad, fill);
            }
        }
    }
}
