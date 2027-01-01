package io.github.pixelsuite;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Region;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

final class DeskGrip extends View {
    private static final Handler MAIN = new Handler(Looper.getMainLooper()); private static final DeskGrip[] sOn = new DeskGrip[4]; private static volatile int sOut = -2; private static final float WIDE = 46, MORE = 40, ROOM = 34;
    private final int side; private final boolean arc; private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG); private final float d; private float press, pull, clear, len0, len1, bend; private ValueAnimator move; private boolean under; private float low; private final RectF idle = new RectF(), lit = new RectF(), box = new RectF(); private final Region mine = new Region();
    private DeskGrip(Context c, int side, boolean arc) { super(c); this.side = side; this.arc = arc; d = c.getResources().getDisplayMetrics().density; paint.setStrokeCap(Paint.Cap.ROUND); paint.setStrokeJoin(Paint.Join.ROUND); }

    static int index(int side, boolean arc) { return (side < 0 ? 0 : 1) + (arc ? 2 : 0); }
    static int ink(Context c) { try { return c.getColor(c.getResources().getIdentifier("system_accent1_200", "color", "android")) | 0xff000000; } catch (Throwable t) { return 0xffb9c6ff; } }
    static int lit(Context c) { return blend(ink(c), 0xffffffff, 0.45f); }
    private static int blend(int a, int b, float t) { int c = 0xff; for (int s = 16; s >= 0; s -= 8) c = c << 8 | Math.round(((a >> s) & 255) + (((b >> s) & 255) - ((a >> s) & 255)) * t); return c; }
    static void sync() { MAIN.post(new Guarded() { @Override void go() { for (int i = 0; i < 4; i++) one(i); } }); }
    private static void one(int n) {
        final int side = n % 2 == 0 ? -1 : 1; boolean arc = n > 1; Context c = PixelKit.sContext; WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE); DeskArea a = PixelDesk.area(); DeskGrip now = sOn[n];
        if (arc ? !a.arced(side) : !a.gripped(side)) { if (now != null) { sOn[n] = null; final DeskGrip old = now; if (old.move != null) old.move.cancel(); old.gone(old.animate().alpha(0)).setDuration(180).withEndAction(new Runnable() { @Override public void run() { try { ((WindowManager) old.getContext().getSystemService(Context.WINDOW_SERVICE)).removeViewImmediate(old); } catch (Throwable t) { Health.caught(t); } } }).start(); } return; }
        android.util.DisplayMetrics m = new android.util.DisplayMetrics(); wm.getDefaultDisplay().getRealMetrics(m); float d = m.density, w = m.widthPixels, h = m.heightPixels; boolean fresh = now == null; if (fresh) now = new DeskGrip(c, side, arc); int wide, tall, y; RectF g = null, l = null;
        if (arc) { now.len0 = a.curve(d, 0); now.len1 = a.curve(d, 1); now.bend = DeskArea.bend(d); wide = tall = Math.round(DeskArea.room(6 * d, now.bend, now.len1) + ROOM * d); y = m.heightPixels - tall; now.low = h; } else { g = a.grip(side, w, h, d); l = a.lit(side, w, h, d); tall = Math.round(l.height() + 2 * MORE * d); wide = Math.round(WIDE * d); y = Math.round(l.centerY() - tall / 2f); now.low = l.bottom; }
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(wide, tall, 2038, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        Xp.callMethod(p, "setTrustedOverlay"); Xp.callMethod(p, "setFitInsetsTypes", 0); p.setTitle("PixelSuiteDeskGrip"); PixelCrop.smooth(p); p.packageName = c.getPackageName(); p.windowAnimations = 0; p.layoutInDisplayCutoutMode = 3; Xp.setObjectField(p, "privateFlags", ((Number) Xp.getObjectField(p, "privateFlags")).intValue() | 16 | 64); p.gravity = Gravity.TOP | Gravity.LEFT; p.x = side < 0 ? m.widthPixels - wide : 0; p.y = y;
        a.holds(side, arc, w, h, d, now.mine); now.mine.translate(-p.x, -p.y); if (!arc) { now.idle.set(g); now.idle.offset(-p.x, -p.y); now.lit.set(l); now.lit.offset(-p.x, -p.y); } now.clear = 1 - 0.85f * a.clear; now.invalidate(); now.requestLayout();
        try { if (fresh) { now.touches(); sOn[n] = now; now.setAlpha(0); wm.addView(now, p); now.aside(1); now.under = sKeys > 0 && now.low > h - sKeys; now.animate().alpha(now.seen()).translationX(0).translationY(0).setDuration(420).setInterpolator(PixelDesk.BLOOM).start(); } else wm.updateViewLayout(now, p); Health.solved(DeskFly.ID, "Draggers"); } catch (Throwable t) { sOn[n] = null; Health.problem(DeskFly.ID, "Draggers", "The Workspace's draggers can't be shown: " + t); }
    }

    private void touches() {
        try {
            final Class<?> type = Class.forName("android.view.ViewTreeObserver$OnComputeInternalInsetsListener"); Xp.callMethod(getViewTreeObserver(), "addOnComputeInternalInsetsListener", Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, new InvocationHandler() { @Override public Object invoke(Object self, Method m, Object[] a) {
                if (m.getDeclaringClass() == Object.class) return m.getName().equals("equals") ? (Object) (self == a[0]) : m.getName().equals("hashCode") ? (Object) System.identityHashCode(self) : "dragger";
                Xp.callMethod(a[0], "setTouchableInsets", 3); Region r = (Region) Xp.getObjectField(a[0], "touchableRegion"); if (under || sOut != -2) r.setEmpty(); else r.set(mine); return null;
            } })); Health.solved(DeskFly.ID, "Dragger keeps its touches");
        } catch (Throwable t) { mine.setEmpty(); Health.problem(DeskFly.ID, "Dragger keeps its touches", "What's under a dragger moves with it: " + t); }
    }
    @Override public boolean onTouchEvent(MotionEvent e) { return true; }
    private void aside(float t) { setTranslationX(-side * 10 * d * t); setTranslationY(arc ? 10 * d * t : 0); }
    private android.view.ViewPropertyAnimator gone(android.view.ViewPropertyAnimator a) { return a.translationX(-side * 10 * d).translationY(arc ? 10 * d : 0); }

    static void hold(final int side, final boolean arc, final boolean on) { MAIN.postAtFrontOfQueue(new Guarded() { @Override void go() { DeskGrip v = sOn[index(side, arc)]; if (v == null) { if (on) Health.problem(DeskFly.ID, "Dragger lights up", "The dragger you touched isn't there"); return; } if (on) Health.solved(DeskFly.ID, "Dragger lights up"); v.light(on ? 1 : 0); } }); }
    static void pull(final int side, final boolean arc, final float in, final float up) { MAIN.post(new Runnable() { @Override public void run() { DeskGrip v = sOn[index(side, arc)]; if (v == null) return; v.pull = Math.max(0, Math.min(6, arc ? Math.max(in, up) * 0.8f : in)); v.invalidate(); } }); }
    private void light(float to) {
        if (move != null) move.cancel(); final float from = press, off = to == 0 ? pull : 0; if (to > 0) pull = 0; ValueAnimator a = ValueAnimator.ofFloat(0, 1); move = a; a.setDuration(to > 0 ? 150 : 480); a.setInterpolator(to > 0 ? new android.view.animation.DecelerateInterpolator() : PixelDesk.BLOOM); final float end = to;
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(ValueAnimator x) { float t = (Float) x.getAnimatedValue(); press = from + (end - from) * t; if (end == 0) pull = off * (1 - t); invalidate(); } }); a.start();
    }

    static void away(final int n) { MAIN.postAtFrontOfQueue(new Guarded() { @Override void go() {
        sOut = n; for (int i = 0; i < 4; i++) { DeskGrip v = sOn[i]; if (v == null) continue; v.requestLayout(); v.animate().cancel(); if (v.move != null) v.move.cancel();
            if (i == n && !v.arc) { v.pull = v.press = 0; v.aside(0); v.setAlpha(0); v.invalidate(); } else if (i == n) v.animate().alpha(0).translationX(v.side * 11 * v.d).translationY(-11 * v.d).setDuration(190).setInterpolator(new android.view.animation.PathInterpolator(0.3f, 0, 0.7f, 1)).start(); else v.gone(v.animate().alpha(0)).setDuration(150).setInterpolator(new android.view.animation.AccelerateInterpolator()).start(); }
    } }); }

    static void turned(final int n) { MAIN.post(new Runnable() { @Override public void run() { if (sOut != -2) sOut = n; } }); }

    static void back() { MAIN.postAtFrontOfQueue(new Guarded() { @Override void go() {
        int n = sOut; if (n == -2) return; sOut = -2; for (int i = 0; i < 4; i++) { DeskGrip v = sOn[i]; if (v == null) continue; v.requestLayout(); v.animate().cancel(); if (v.move != null) v.move.cancel(); v.pull = 0;
            if (i == n) { v.press = 1; v.aside(0); v.invalidate(); v.animate().alpha(v.seen()).setDuration(v.arc ? 130 : 70).setInterpolator(new android.view.animation.DecelerateInterpolator()).start(); }
            else { v.press = 0; v.invalidate(); v.setAlpha(0); v.aside(1); v.animate().alpha(v.seen()).translationX(0).translationY(0).setDuration(420).setInterpolator(PixelDesk.BLOOM).start(); } }
        Health.solved(DeskFly.ID, "Dragger comes back");
    } }); }
    private float seen() { return sOut == -2 && !under ? 1 : 0; }

    private static int sKeys;
    static void keys(int high) {
        if (high == sKeys) return; sKeys = high; android.util.DisplayMetrics m = new android.util.DisplayMetrics(); ((WindowManager) PixelKit.sContext.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(m);
        for (DeskGrip v : sOn) { if (v == null) continue; boolean under = high > 0 && v.low > m.heightPixels - high; if (under == v.under) continue; v.under = under; v.requestLayout(); if (sOut != -2) continue; v.animate().cancel(); if (under) v.gone(v.animate().alpha(0)).setDuration(170).setInterpolator(new android.view.animation.AccelerateInterpolator()).start(); else v.animate().alpha(1).translationX(0).translationY(0).setDuration(420).setInterpolator(PixelDesk.BLOOM).start(); }
        Health.solved(DeskFly.ID, "Draggers and keyboard");
    }
    static void calm() { MAIN.post(new Guarded() { @Override void go() { for (DeskGrip v : sOn) if (v != null && v.press > 0.01f) v.light(0); } }); }

    private static float mix(float a, float b, float t) { return a + (b - a) * t; }
    @Override protected void onDraw(Canvas c) {
        float on = Math.max(0, press), glow = Math.min(1, on), a = Math.min(1, clear + (1 - clear) * glow); int ink = ink(getContext()), face = blend(ink, 0xffffffff, 0.45f * glow); if (arc) { bent(c, on, glow, a, ink, face); return; }
        box.set(mix(idle.left, lit.left, press), mix(idle.top, lit.top, press), mix(idle.right, lit.right, press), mix(idle.bottom, lit.bottom, press)); box.offset(side * pull * d, 0); if (box.width() < 2) return; float round = box.width() / 2;
        paint.setStyle(Paint.Style.FILL); if (glow > 0.01f) { paint.setColor(ink); paint.setAlpha(Math.round(255 * glow)); paint.setShadowLayer(16 * d * glow, 0, 0, Math.round(230 * glow) << 24 | ink & 0xffffff); c.drawRoundRect(box, round, round, paint); paint.clearShadowLayer(); }
        paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(d); paint.setColor(0xff000000); paint.setAlpha(Math.round(0x38 * a * (1 - glow))); c.drawRoundRect(box, round, round, paint); paint.setStyle(Paint.Style.FILL); paint.setColor(face); paint.setAlpha(Math.round(255 * a)); c.drawRoundRect(box, round, round, paint);
        if (glow > 0.05f) { paint.setColor(0xff30333a); paint.setAlpha(Math.round(190 * glow)); float x = box.centerX(), y = box.centerY(), dot = 1.5f * d; for (int i = -1; i < 2; i++) c.drawCircle(x, y + i * 7 * d, dot, paint); }
    }
    private void bent(Canvas c, float on, float glow, float a, int ink, int face) {
        float w = getWidth(), h = getHeight(), wide = mix(5, 11, on) * d, in = mix(6, 9.5f, on) * d, off = pull * 0.7f * d; Path p = DeskArea.arc(side, w, h, in, bend, mix(len0, len1, on)); c.save(); c.translate(side * off, -off); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(wide);
        if (glow > 0.01f) { paint.setColor(ink); paint.setAlpha(Math.round(255 * glow)); paint.setShadowLayer(16 * d * glow, 0, 0, Math.round(230 * glow) << 24 | ink & 0xffffff); c.drawPath(p, paint); paint.clearShadowLayer(); }
        paint.setStrokeWidth(wide + 2 * d); paint.setColor(0xff000000); paint.setAlpha(Math.round(0x30 * a * (1 - glow))); if (a >= 0.99f) c.drawPath(p, paint); paint.setStrokeWidth(wide); paint.setColor(face); paint.setAlpha(Math.round(255 * a)); c.drawPath(p, paint);
        if (glow > 0.05f) { paint.setStyle(Paint.Style.FILL); paint.setColor(0xff30333a); paint.setAlpha(Math.round(190 * glow)); float q = bend - in, x = side < 0 ? w - bend : bend, y = h - bend; for (int i = -1; i < 2; i++) { double t = Math.PI / 4 + i * 7 * d / q; c.drawCircle(x - side * q * (float) Math.cos(t), y + q * (float) Math.sin(t), 1.5f * d, paint); } }
        c.restore();
    }
    @Override protected void onConfigurationChanged(Configuration n) { super.onConfigurationChanged(n); sync(); }
}
