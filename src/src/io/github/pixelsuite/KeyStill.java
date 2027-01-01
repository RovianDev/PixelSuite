package io.github.pixelsuite;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.Shader;
import android.os.Handler;
import android.os.HandlerThread;
import android.view.SurfaceControl;

final class KeyStill {
    static final String EXTRA = "still"; private static final int CELL = 40; private static final float SCALE = .125f;
    final long at; final boolean away;   final boolean flat; final int plain; private final int[] page; private final int wide, high; private int tone; private Bitmap toned; private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG); private BitmapShader shader; private final Matrix place = new Matrix();

    private KeyStill(int[] page, int wide, int high, long at, boolean away, boolean flat, int plain) { this.flat = flat; this.plain = plain; this.page = page; this.wide = wide; this.high = high; this.at = at; this.away = away; }

    static KeyStill of(Intent i) {
        int[] p = i.getIntArrayExtra(EXTRA); int w = i.getIntExtra("wide", 0), h = i.getIntExtra("high", 0); if (p == null || w <= 0 || h <= 0 || p.length != w * h) return null;
        return new KeyStill(p, w, h, i.getLongExtra("at", 0), i.getBooleanExtra("away", false), i.getBooleanExtra("flat", false), i.getIntExtra("plain", 0));
    }

    boolean differs(int color, int from) {
        long r = 0, g = 0, b = 0; int n = 0; for (int y = Math.max(0, Math.min(high - 1, from / CELL)); y < high; y++) for (int x = 0; x < wide; x++) { int p = page[y * wide + x]; r += p >> 16 & 255; g += p >> 8 & 255; b += p & 255; n++; }
        return Math.abs(r / n - (color >> 16 & 255)) + Math.abs(g / n - (color >> 8 & 255)) + Math.abs(b / n - (color & 255)) > 12;
    }
    void draw(Canvas c, Path shape, int color, float alpha, int left, int top) {
        if (toned == null || tone != color) {
            tone = color; int a = color >>> 24, r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255; int[] out = new int[page.length];
            for (int i = 0; i < out.length; i++) { int p = page[i]; out[i] = 0xff000000 | (r * a + (p >> 16 & 255) * (255 - a) + 127) / 255 << 16 | (g * a + (p >> 8 & 255) * (255 - a) + 127) / 255 << 8 | (b * a + (p & 255) * (255 - a) + 127) / 255; }
            toned = Bitmap.createBitmap(out, wide, high, Bitmap.Config.ARGB_8888); shader = new BitmapShader(toned, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); paint.setShader(shader);
        }
        place.setScale(CELL, CELL); place.postTranslate(-left, -top); shader.setLocalMatrix(place); paint.setAlpha(Math.round(255 * Math.max(0, Math.min(1, alpha)))); c.drawPath(shape, paint);
    }

    private static Handler sWork;
    private static synchronized Handler work() { if (sWork == null) { HandlerThread t = new HandlerThread("KeyboardStill", -8); t.start(); sWork = new Handler(t.getLooper()); } return sWork; }
    interface Send { void send(Intent i) throws Throwable; }

    static void take(final Context c, final Object display, final boolean away, final int blur, final Send to) {
        final int turn = ++sTurn; take(c, display, away, blur, to, false, turn); if (!away) take(c, display, false, blur, to, true, turn);
    }
    private static volatile int sTurn; private static final long ROOM = 480;
    private static void take(final Context c, final Object display, final boolean away, final int blur, final Send to, final boolean later, final int turn) {
        final long at = android.os.SystemClock.uptimeMillis(); final SurfaceControl all, keys; final Rect size;
        try {
            if (!Integer.valueOf(0).equals(Xp.callMethod(display, "getDisplayId"))) return; all = (SurfaceControl) Xp.callMethod(display, "getSurfaceControl"); keys = (SurfaceControl) Xp.callMethod(keyboard(display), "getSurfaceControl"); size = new Rect((Rect) Xp.callMethod(display, "getBounds"));
            if (all == null || keys == null) throw new IllegalStateException("no layers");
        } catch (Throwable t) { bad(t); return; }
        work().postDelayed(new Runnable() { @Override public void run() {
            if (later && turn != sTurn) return; Bitmap hard = null, soft = null; Object buffer = null;
            try {
                if (android.provider.Settings.Secure.getInt(c.getContentResolver(), GboardFrost.KEY, 0) != 1) return;
                Class<?> k = null; for (String n : new String[]{"android.window.ScreenCaptureInternal", "android.window.ScreenCapture"}) if (k == null) try { k = Class.forName(n); } catch (ClassNotFoundException other) { k = null; } if (k == null) throw new ClassNotFoundException("ScreenCapture");
                Object ask = Class.forName(k.getName() + "$LayerCaptureArgs$Builder").getConstructor(SurfaceControl.class).newInstance(all); Xp.callMethod(ask, "setSourceCrop", size); Xp.callMethod(ask, "setFrameScale", SCALE); Xp.callMethod(ask, "setExcludeLayers", (Object) new SurfaceControl[]{keys});
                Object shot = Xp.callStaticMethod(k, "captureLayers", Xp.callMethod(ask, "build")); if (shot == null) throw new IllegalStateException("no picture"); buffer = Xp.callMethod(shot, "getHardwareBuffer");
                Intent i = new Intent().putExtra("away", away).putExtra("at", at).putExtra("later", later);
                if (!Boolean.TRUE.equals(Xp.callMethod(shot, "containsSecureLayers"))) {
                    hard = (Bitmap) Xp.callMethod(shot, "asBitmap"); soft = hard.copy(Bitmap.Config.ARGB_8888, false); int sw = soft.getWidth(), sh = soft.getHeight(); int[] px = new int[sw * sh]; soft.getPixels(px, 0, sw, 0, 0, sw, sh);
                    int cell = Math.round(CELL * SCALE), w = (sw + cell - 1) / cell, h = (sh + cell - 1) / cell; i.putExtra(EXTRA, blurred(px, sw, sh, cell, w, h, blur / (float) CELL)).putExtra("wide", w).putExtra("high", h);
                    if (later) { int y0 = Math.round(sh * .66f), y1 = Math.round(sh * .95f), one = px[y0 * sw + sw / 2], off = 0, n = 0; for (int y = y0; y < y1; y += 2) for (int x = 1; x < sw - 1; x += 2) { int v = px[y * sw + x]; n++; if (Math.abs((v >> 16 & 255) - (one >> 16 & 255)) + Math.abs((v >> 8 & 255) - (one >> 8 & 255)) + Math.abs((v & 255) - (one & 255)) > 18) off++; } i.putExtra("flat", off * 50 < n).putExtra("plain", one); }
                }
                to.send(i); Health.solved("GboardFrost", "Glass at once");
            } catch (Throwable t) { bad(t); }
            finally { if (hard != null) hard.recycle(); if (soft != null) soft.recycle(); if (buffer != null) try { ((android.hardware.HardwareBuffer) buffer).close(); } catch (Throwable t) { Health.caught(t); } }
        } }, later ? ROOM : 0);
    }

    private static Object keyboard(Object display) throws Throwable {
        for (Class<?> k = display.getClass(); k != null; k = k.getSuperclass()) for (java.lang.reflect.Field f : k.getDeclaredFields()) if (f.getType().getName().endsWith("ImeContainer")) { f.setAccessible(true); Object o = f.get(display); if (o != null) return o; }
        return Xp.callMethod(display, "getImeContainer");
    }
    private static void bad(Throwable t) { Health.problem("GboardFrost", "Glass at once", "The frosted keyboard shows a plain color for a moment when it opens: " + (t.getCause() == null ? t : t.getCause())); }

    static int[] blurred(int[] px, int sw, int sh, int cell, int w, int h, float sigma) {
        float[] a = new float[w * h * 3], b = new float[w * h * 3];
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) {
            int r = 0, g = 0, l = 0, n = 0; for (int v = y * cell; v < Math.min(sh, (y + 1) * cell); v++) for (int u = x * cell; u < Math.min(sw, (x + 1) * cell); u++) { int p = px[v * sw + u]; r += p >> 16 & 255; g += p >> 8 & 255; l += p & 255; n++; }
            int o = (y * w + x) * 3; a[o] = r / (float) n; a[o + 1] = g / (float) n; a[o + 2] = l / (float) n;
        }
        int reach = Math.max(1, (int) Math.ceil(sigma * 2.6f)); float[] k = new float[reach * 2 + 1]; float sum = 0; for (int i = -reach; i <= reach; i++) sum += k[i + reach] = (float) Math.exp(-i * i / (2 * sigma * sigma)); for (int i = 0; i < k.length; i++) k[i] /= sum;
        for (int turn = 0; turn < 2; turn++) {
            for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) for (int q = 0; q < 3; q++) { float s = 0; for (int i = -reach; i <= reach; i++) { int u = turn == 0 ? Math.max(0, Math.min(w - 1, x + i)) : x, v = turn == 0 ? y : Math.max(0, Math.min(h - 1, y + i)); s += k[i + reach] * a[(v * w + u) * 3 + q]; } b[(y * w + x) * 3 + q] = s; }
            float[] t = a; a = b; b = t;
        }
        int[] out = new int[w * h]; for (int i = 0; i < out.length; i++) out[i] = 0xff000000 | Math.round(a[i * 3]) << 16 | Math.round(a[i * 3 + 1]) << 8 | Math.round(a[i * 3 + 2]); return out;
    }
}
