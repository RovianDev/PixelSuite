package io.github.pixelsuite;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.view.PixelCopy;
import android.view.Surface;
import android.view.View;

final class LookCheck {
    private LookCheck() {}

    interface Got { void got(int argb); }
    private static java.lang.reflect.Method request;

    static final int BLUR_OFF = 0, STOCK = 1, FROSTED = 2;

    static String look(Context c) {
        String theme = SuperDark.inEffect(c) ? "Super Dark" : FrostedSurface.dark(c) ? "Dark" : "Light";
        int s = SurfaceStyle.get(c);
        return theme + ", " + (s >= 0 && s < SurfaceStyle.NAMES.length ? SurfaceStyle.NAMES[s] : "style " + s);
    }

    static boolean solid(Context c) {
        return SuperDark.inEffect(c) || SurfaceStyle.get(c) != SurfaceStyle.FROSTED || !FrostedSurface.blurEnabled(c);
    }

    static boolean near(int a, int b, int tolerance) {
        return Math.abs(((a >> 16) & 0xff) - ((b >> 16) & 0xff)) <= tolerance && Math.abs(((a >> 8) & 0xff) - ((b >> 8) & 0xff)) <= tolerance && Math.abs((a & 0xff) - (b & 0xff)) <= tolerance;
    }

    static String hex(int argb) { return String.format("#%06X", argb & 0xffffff) + ((argb >>> 24) == 0xff ? "" : " at " + Math.round((argb >>> 24) * 100f / 255f) + "%"); }

    static void pixel(final View v, float x, float y, final Got got) {
        try {
            if (android.os.Build.VERSION.SDK_INT < 26 || v == null || !v.isAttachedToWindow() || v.getWidth() <= 0) return;
            Object root = Xp.callMethod(v, "getViewRootImpl");
            if (root == null) return;
            Object sf = Xp.getObjectField(root, "mSurface");
            if (!(sf instanceof Surface) || !((Surface) sf).isValid()) return;
            int[] at = new int[2];
            v.getLocationInWindow(at);
            int ox = 0, oy = 0;
            try { Object lp = Xp.getObjectField(root, "mWindowAttributes"); Rect in = (Rect) Xp.getObjectField(lp, "surfaceInsets"); if (in != null) { ox = in.left; oy = in.top; } } catch (Throwable ignored) { }
            int px = Math.round(at[0] + x) + ox, py = Math.round(at[1] + y) + oy;
            if (px < 1 || py < 1) return;
            final Bitmap b = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
            PixelCopy.OnPixelCopyFinishedListener done = new PixelCopy.OnPixelCopyFinishedListener() {
                @Override public void onPixelCopyFinished(int result) {
                    try { if (result == PixelCopy.SUCCESS) got.got(b.getPixel(0, 0)); }
                    catch (Throwable t) { Health.caught(t); }
                    finally { try { b.recycle(); } catch (Throwable ignored) { } }
                }
            };
            if (request == null) request = PixelCopy.class.getMethod("request", Surface.class, Rect.class, Bitmap.class, PixelCopy.OnPixelCopyFinishedListener.class, Handler.class);
            request.invoke(null, sf, new Rect(px - 1, py - 1, px + 2, py + 2), b, done, new Handler(Looper.getMainLooper()));
        } catch (Throwable t) { Health.caught(t); }
    }

    interface Panel { void got(int lum, int samples, int argb); }

    static void panel(final View v, final Panel got) {
        try {
            if (android.os.Build.VERSION.SDK_INT < 26 || v == null || !v.isAttachedToWindow() || v.getWidth() <= 0 || v.getHeight() <= 0) return;
            Object root = Xp.callMethod(v, "getViewRootImpl");
            if (root == null) return;
            Object sf = Xp.getObjectField(root, "mSurface");
            if (!(sf instanceof Surface) || !((Surface) sf).isValid()) return;
            int[] at = new int[2];
            v.getLocationInWindow(at);
            int ox = 0, oy = 0;
            try { Object lp = Xp.getObjectField(root, "mWindowAttributes"); Rect in = (Rect) Xp.getObjectField(lp, "surfaceInsets"); if (in != null) { ox = in.left; oy = in.top; } } catch (Throwable ignored) { }
            Rect src = new Rect(at[0] + ox, at[1] + oy, at[0] + ox + v.getWidth(), at[1] + oy + v.getHeight());
            if (src.left < 0 || src.top < 0) return;
            final int bw = Math.max(8, v.getWidth() / 12), bh = Math.max(8, v.getHeight() / 12);
            final Bitmap b = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888);
            PixelCopy.OnPixelCopyFinishedListener done = new PixelCopy.OnPixelCopyFinishedListener() {
                @Override public void onPixelCopyFinished(int result) {
                    try {
                        if (result != PixelCopy.SUCCESS) return;
                        int[] px = new int[bw * bh];
                        b.getPixels(px, 0, bw, 0, 0, bw, bh);
                        long[] keyed = new long[px.length]; int n = 0;
                        for (int c : px) {
                            if ((c >>> 24) < 0x80) continue;
                            int lum = (((c >> 16) & 0xff) * 299 + ((c >> 8) & 0xff) * 587 + (c & 0xff) * 114) / 1000;
                            keyed[n++] = ((long) lum << 32) | (c & 0xffffffffL);
                        }
                        if (n < 8) return;
                        java.util.Arrays.sort(keyed, 0, n);
                        long mid = keyed[n / 2];
                        got.got((int) (mid >>> 32), n, (int) mid);
                    }
                    catch (Throwable t) { Health.caught(t); }
                    finally { try { b.recycle(); } catch (Throwable ignored) { } }
                }
            };
            if (request == null) request = PixelCopy.class.getMethod("request", Surface.class, Rect.class, Bitmap.class, PixelCopy.OnPixelCopyFinishedListener.class, Handler.class);
            request.invoke(null, sf, src, b, done, new Handler(Looper.getMainLooper()));
        } catch (Throwable t) { Health.caught(t); }
    }

    static void settledPanel(final View v, final Panel got) {
        panel(v, new Panel() { @Override public void got(final int first, int n1, int c1) {
            v.postDelayed(new Runnable() { @Override public void run() {
                panel(v, new Panel() { @Override public void got(int second, int n2, int c2) {
                    if (Math.abs(first - second) <= 12) got.got(second, n2, c2);
                } });
            } }, 180);
        } });
    }

    static void settled(final View v, final float x, final float y, final Got got) {
        pixel(v, x, y, new Got() { @Override public void got(final int first) {
            v.postDelayed(new Runnable() { @Override public void run() {
                pixel(v, x, y, new Got() { @Override public void got(int second) {
                    if (near(first, second, 3) && Math.abs((first >>> 24) - (second >>> 24)) <= 6) got.got(second);
                } });
            } }, 180);
        } });
    }

    static void surface(final View v, float x, float y, final int expected, final String feature, final String what) {
        final Context c = v.getContext();
        final String look = look(c);
        final boolean flat = solid(c);
        settled(v, x, y, new Got() { @Override public void got(int argb) {
            if ((argb >>> 24) < 0x28) Health.problem(feature, what + " not painted", what + " has no background on screen (" + look + ")");
            else if (flat && expected != 0 && !near(argb, expected, 16)) Health.problem(feature, what + " colour", what + " is " + hex(argb) + " on screen, " + hex(expected) + " expected (" + look + ")");
        } });
    }
}
