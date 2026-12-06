package io.github.pixelsuite;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.TextView;

final class GoogleFeedFirstFrame {
    private GoogleFeedFirstFrame() {}

    private static final long MAX_WAIT = 400, FADE = 110, COPY_EVERY = 24;
    private static final int START = 120;

    private static final int COVER = 0xff22242a;
    private static final int SCALE = 6;
    private static final float TOP = 0.18f, BOTTOM = 0.80f;
    private static int sMissInARow;

    private static boolean feed(Object a) { return a != null && a.getClass().getName().endsWith("MinusOneActivity"); }

    static void install() {
        Xp.hookAllMethods(Activity.class, "onCreate", new Xp.Callback() {
            @Override protected void afterHookedMethod(Xp.Param p) {
                try { if (feed(p.thisObject) && GoogleFeedGate.on()) watch((Activity) p.thisObject); } catch (Throwable error) { Health.caught(error); }
            }
        });
    }

    private static void watch(final Activity a) {
        if (a.getWindow() == null) return;
        final View decor = a.getWindow().getDecorView();
        if ((a.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK) != android.content.res.Configuration.UI_MODE_NIGHT_YES) return;
        final Cover cover = new Cover();
        decor.getOverlay().add(cover);
        final ViewTreeObserver.OnPreDrawListener l = new ViewTreeObserver.OnPreDrawListener() {
            long first = -1, lastCopy = -1, spent; int frames, looks; boolean done, laterPosted;
            @Override public boolean onPreDraw() {
                if (done) return true;
                long now = SystemClock.uptimeMillis();
                cover.setBounds(0, 0, decor.getWidth(), decor.getHeight());
                if (first < 0) {
                    first = now;

                    decor.postDelayed(new Runnable() { public void run() {
                        if (done) return;
                        decor.invalidate();
                        decor.postDelayed(new Runnable() { public void run() {
                            if (done) return;
                            done = true; lift(decor, cover);
                            Health.trace("GoogleFeedFirstFrame", "feed first frame: shown by the safety timer (the page didn't redraw)");
                        } }, 120);
                    } }, MAX_WAIT + 16);
                }
                frames++;
                String why = null;
                try {
                    long t0 = SystemClock.uptimeMillis();
                    int seen = cards(decor, now - lastCopy >= COPY_EVERY);
                    if (seen != NOT_LOOKED) { looks++; if (seen == COPY_EMPTY || seen == COPY_CARDS) lastCopy = now; }
                    spent += SystemClock.uptimeMillis() - t0;
                    if (seen == CARDS || seen == COPY_CARDS) why = seen == CARDS ? "cards on the page" : "cards in the copy";
                    else if (now - first >= MAX_WAIT) why = "none found in " + MAX_WAIT + " ms";
                    else if (seen == NOT_LOOKED && !laterPosted) {

                        laterPosted = true;
                        decor.postOnAnimationDelayed(new Runnable() { public void run() { laterPosted = false; decor.invalidate(); } }, COPY_EVERY);
                    }
                } catch (Throwable error) { why = "couldn't look (" + error.getClass().getSimpleName() + ")"; Health.caught(error); }
                if (why == null) return true;
                done = true;
                final long waited = now - first; final int f = frames, n = looks; final long cost = spent; final String reason = why;
                decor.post(new Runnable() { public void run() { try { decor.getViewTreeObserver().removeOnPreDrawListener(listener(decor)); } catch (Throwable ignored) { } } });
                if (f == 1 && !reason.startsWith("none") && !reason.startsWith("couldn't")) {
                    lift(decor, cover);
                    Health.trace("GoogleFeedFirstFrame", "feed first frame: cards already there (" + reason + "), shown at once, no cover");
                    sMissInARow = 0;
                    return true;
                }

                cover.setAlpha(START);
                ValueAnimator out = ValueAnimator.ofInt(START, 0);
                out.setDuration(FADE); out.setInterpolator(new DecelerateInterpolator(2f));
                out.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { public void onAnimationUpdate(ValueAnimator v) { cover.setAlpha((Integer) v.getAnimatedValue()); decor.invalidate(); } });
                out.addListener(new android.animation.AnimatorListenerAdapter() { @Override public void onAnimationEnd(android.animation.Animator x) { lift(decor, cover); } });
                out.start();
                Health.trace("GoogleFeedFirstFrame", "feed first frame: cover lifted from frame " + f + ", " + waited + " ms after the first, " + reason + " (" + n + " looks taking " + cost + " ms)");
                if (reason.startsWith("none")) {

                    decor.postDelayed(new Runnable() { public void run() {
                        try {
                            int later = cards(decor, true);
                            boolean there = later == CARDS || later == COPY_CARDS;
                            Health.trace("GoogleFeedFirstFrame", "feed first frame: 0.6 s later the cards are " + (there ? "there" : "still not found"));
                            if (there && ++sMissInARow >= 3) Health.problem("GoogleFeedFirstFrame", "feed shown before its cards", "the Google feed's cover lifted on an empty page " + sMissInARow + " times in a row: its cards weren't recognised within " + MAX_WAIT + " ms");
                        } catch (Throwable error) { Health.caught(error); }
                    } }, 600);
                } else sMissInARow = 0;
                return true;
            }
        };
        Xp.setAdditionalInstanceField(decor, "pixelsuite_feed_first", l);
        decor.getViewTreeObserver().addOnPreDrawListener(l);
    }

    private static final class Cover extends android.graphics.drawable.Drawable {
        private int alpha = 255;
        @Override public void draw(Canvas c) { if (alpha > 0) c.drawARGB(alpha, (COVER >> 16) & 0xff, (COVER >> 8) & 0xff, COVER & 0xff); }
        @Override public void setAlpha(int a) { if (a != alpha) { alpha = a; invalidateSelf(); } }
        @Override public int getAlpha() { return alpha; }
        @Override public void setColorFilter(android.graphics.ColorFilter f) { }
        @Override public int getOpacity() { return alpha == 255 ? android.graphics.PixelFormat.OPAQUE : android.graphics.PixelFormat.TRANSLUCENT; }
    }

    private static void lift(View decor, android.graphics.drawable.Drawable cover) {
        try { decor.getOverlay().remove(cover); } catch (Throwable ignored) { }
        decor.invalidate();
    }

    private static ViewTreeObserver.OnPreDrawListener listener(View decor) {
        return (ViewTreeObserver.OnPreDrawListener) Xp.getAdditionalInstanceField(decor, "pixelsuite_feed_first");
    }

    private static final int EMPTY = 0, CARDS = 1, NOT_LOOKED = 2, COPY_EMPTY = 3, COPY_CARDS = 4;

    private static int cards(View decor, boolean copyAllowed) {
        int h = decor.getHeight(), w = decor.getWidth();
        if (w <= 0 || h <= 0) return EMPTY;
        Rect area = new Rect(0, Math.round(h * TOP), w, Math.round(h * BOTTOM));
        int[] at = new int[2]; decor.getLocationOnScreen(at); area.offset(at[0], at[1]);
        boolean[] opaque = new boolean[1];
        if (content(decor, area, new Rect(), opaque)) return CARDS;
        if (!opaque[0]) return EMPTY;
        return copyAllowed ? (copy(decor) ? COPY_CARDS : COPY_EMPTY) : NOT_LOOKED;
    }

    private static boolean content(View v, Rect area, Rect r, boolean[] bigSelfDrawn) {
        if (v.getVisibility() != View.VISIBLE || v.getAlpha() <= 0f && v.getParent() instanceof View) return false;
        if (!v.getGlobalVisibleRect(r)) return false;
        int[] at = new int[2]; v.getLocationOnScreen(at);
        Rect box = new Rect(at[0], at[1], at[0] + v.getWidth(), at[1] + v.getHeight());
        if (!Rect.intersects(box, area)) return false;
        if (v instanceof TextView) { CharSequence t = ((TextView) v).getText(); return t != null && t.toString().trim().length() > 1 && box.top >= area.top; }
        if (v instanceof ImageView) { android.graphics.drawable.Drawable d = ((ImageView) v).getDrawable(); return d != null && !(d instanceof android.graphics.drawable.ColorDrawable) && box.top >= area.top && box.width() > area.width() / 4; }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            if (g.getChildCount() == 0 && box.height() > area.height() / 2 && !g.getClass().getName().startsWith("android.")) bigSelfDrawn[0] = true;
            for (int i = 0; i < g.getChildCount(); i++) if (content(g.getChildAt(i), area, r, bigSelfDrawn)) return true;
            return false;
        }
        if (box.height() > area.height() / 2 && !v.getClass().getName().startsWith("android.")) bigSelfDrawn[0] = true;
        return false;
    }

    private static boolean copy(View decor) {
        int w = decor.getWidth() / SCALE, h = decor.getHeight() / SCALE;
        if (w < 8 || h < 8) return false;
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        try {
            Canvas c = new Canvas(bm);
            c.scale(1f / SCALE, 1f / SCALE);
            c.clipRect(0, decor.getHeight() * TOP, decor.getWidth(), decor.getHeight() * BOTTOM);
            try { decor.draw(c); }
            catch (IllegalArgumentException hardwarePicture) { return true; }
            int top = Math.round(h * TOP), bottom = Math.round(h * BOTTOM), rows = bottom - top;
            if (rows <= 0) return false;
            int[] px = new int[w * rows];
            bm.getPixels(px, 0, w, 0, top, w, rows);
            int[] hist = new int[256];
            for (int p : px) hist[lum(p)]++;
            int half = px.length / 2, acc = 0, median = 0;
            for (int i = 0; i < 256; i++) { acc += hist[i]; if (acc >= half) { median = i; break; } }
            int differ = 0;
            for (int i = 0; i < 256; i++) if (Math.abs(i - median) > 32) differ += hist[i];
            return differ * 200 > px.length;
        } finally { bm.recycle(); }
    }

    private static int lum(int p) { return (((p >> 16) & 0xff) * 3 + ((p >> 8) & 0xff) * 6 + (p & 0xff)) / 10; }
}
