package io.github.pixelsuite;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.view.Display;
import android.view.PixelCopy;
import android.view.View;
import android.view.WindowInsets;
import android.view.animation.PathInterpolator;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.WeakHashMap;

final class AutoRail {
    private AutoRail() {}
    private static final String TAG = "AutoLook", HEALTH = AutoLook.HEALTH, KEY = "Bar icons";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final WeakHashMap<View, Bar> sBars = new WeakHashMap<View, Bar>();

    private static final WeakHashMap<View, Long> sBehind = new WeakHashMap<View, Long>();
    private static final Runnable LOOK = AutoRail::look;
    private static boolean sAsked, sDisplays; private static long sLast; private static int sTurn, sGap = 90;

    static void hook(final PixelKit.Kit k) {
        k.after("com.google.android.apps.auto.components.system.statusbar.GhTextClock", "onAttachedToWindow", 0, p -> { final View clock = (View) p.thisObject; clock.post(() -> bar(clock)); });
        k.after("android.view.WindowManagerGlobal", "addView", -1, p -> { final View v = (View) p.args[0]; if (Looper.myLooper() == Looper.getMainLooper()) v.post(() -> window(v)); });
    }

    private static void bar(View clock) {
        View root = clock.getRootView();
        if (part(root, "rail") == null) return;
        if (!sBars.containsKey(root)) {
            sBars.put(root, new Bar(root));
            root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View v) { }
                @Override public void onViewDetachedFromWindow(View v) { sBars.remove(v); }
            });
            root.getViewTreeObserver().addOnGlobalLayoutListener(AutoRail::phone); final Bar mine = sBars.get(root); root.getViewTreeObserver().addOnDrawListener(() -> mine.drawn = android.os.SystemClock.uptimeMillis());
            StringBuilder missing = new StringBuilder();
            for (String id : new String[]{"icon_row", "clock", "assistant_icon", "launcher_and_dashboard_icon"}) if (part(root, id) == null) missing.append(missing.length() == 0 ? "" : ", ").append(id);
            if (missing.length() == 0) Health.solved(HEALTH, KEY); else Health.problem(HEALTH, KEY, "Not found in the bar: " + missing);
            if (AutoLook.sPanel) Health.solved(HEALTH, "Widgets"); else Health.problem(HEALTH, "Widgets", "The side panel with the widgets wasn't ready before the car connected: widgets only show from the second connection on");
            if (!sDisplays) {
                sDisplays = true;
                ((android.hardware.display.DisplayManager) root.getContext().getSystemService(Context.DISPLAY_SERVICE)).registerDisplayListener(new android.hardware.display.DisplayManager.DisplayListener() {
                    @Override public void onDisplayAdded(int id) { }
                    @Override public void onDisplayRemoved(int id) { soon(0); }
                    @Override public void onDisplayChanged(int id) { soon(0); }
                }, MAIN);
            }
        }
        AutoPeek.listen(root.getContext()); AutoGuard.car(root.getContext()); side(root); soon(0);
    }

    private static void side(final View root) { root.post(() -> { try { if (root.getWidth() == 0) return; sLow = root.getWidth() > root.getHeight();
        seat = root.getContext().getSharedPreferences("carservice", 0).getString("driver_position_setting_key", "");
        sRight = driverRight(sRight); PixelKit.sContext.getSharedPreferences("suite_car", Context.MODE_PRIVATE).edit().putString("bar", sLow ? "bottom" : "side").apply(); } catch (Throwable t) { Health.problem(HEALTH, KEY, String.valueOf(t)); } }); }
    private static boolean sLow;

    static int tall() { int t = 0; for (Bar b : new ArrayList<Bar>(sBars.values())) if (b.root.isAttachedToWindow() && !sLow) t = Math.max(t, b.root.getHeight()); return t; }
    private static byte[] sApp; private static int[] sSize; private static boolean sRight;
    private static String seat = "";
    private static Boolean drawerRight;
    static void drawerSide(boolean right) {
        drawerRight = right;
        sRight = driverRight(right);
    }
    static boolean driverRight(boolean fallback) {
        if ("RIGHT".equals(seat)) return true;
        if ("LEFT".equals(seat)) return false;
        return drawerRight != null ? drawerRight : fallback;
    }

    static void app(byte[] rows, int[] size) { sApp = rows; sSize = size; soon(0); }

    private static Strip under() {
        Strip s = new Strip(AutoPeek.ROWS); java.util.Arrays.fill(s.solid, 1); if (sOver || sApp == null) return s;
        int first = 0, last = 1, side = sLow ? 2 : sRight ? 1 : 0; double size = sSize == null || sSize.length < 2 ? 0 : sSize[sLow ? 1 : 0]; if (size <= 0) size = 1280; int[] w = new int[2]; float from = Float.MAX_VALUE, to = 0;
        for (Bar b : sBars.values()) if (b.root.isAttachedToWindow()) for (String id : new String[]{"native_app_back_icon", "native_app_exit_icon"}) { View v = part(b.root, id); if (v == null || !v.isShown() || v.getWidth() == 0) continue; v.getLocationInWindow(w); int near = sLow ? b.root.getHeight() - w[1] - v.getHeight() : sRight ? b.root.getWidth() - w[0] - v.getWidth() : w[0]; from = Math.min(from, near); to = Math.max(to, near + (sLow ? v.getHeight() : v.getWidth())); }
        if (from < to) { first = (int) Math.max(0, Math.min(AutoPeek.COLS - 1, Math.floor(from * AutoPeek.FINE / size))); last = (int) Math.max(first + 1, Math.min(AutoPeek.COLS, Math.ceil(to * AutoPeek.FINE / size))); }
        for (int y = 0; y < s.light.length; y++) { double sum = 0; for (int c = first; c < last; c++) { double v = (sApp[(side * AutoPeek.ROWS + y) * AutoPeek.COLS + c] & 255) / 255.0; sum += v * v; } s.light[y] = sum / (last - first); } return s;
    }

    private static boolean phone(View root) { View v = part(root, "native_app_exit_icon"); return v != null && v.isShown(); }
    private static boolean sPhone; private static long sPhoneSince;
    private static void phone() { boolean now = false; for (Bar b : sBars.values()) now |= b.root.isAttachedToWindow() && phone(b.root); if (now == sPhone) return; sPhone = now; sPhoneSince = android.os.SystemClock.uptimeMillis(); soon(0); if (now) { anew(); MAIN.removeCallbacks(CLEAR); MAIN.postDelayed(CLEAR, 3600); } }

    static Boolean there() { Boolean all = null; for (Bar b : sBars.values()) if (b.root.isAttachedToWindow()) all = (all == null || all) && b.root.getWindowVisibility() == View.VISIBLE && phone(b.root); return all == null && sBars.isEmpty() ? null : Boolean.TRUE.equals(all); }
    private static final Runnable CLEAR = AutoRail::clear;

    private static void clear() {
        if (!sPhone || android.os.SystemClock.uptimeMillis() - sPhoneSince < 2400) return; for (final Bar b : new ArrayList<Bar>(sBars.values())) { if (!b.root.isAttachedToWindow() || !phone(b.root)) continue; final View dots = part(b.root, "native_app_exit_icon"); if (dots.getWidth() < 8) continue; int[] at = new int[2]; dots.getLocationInWindow(at); final Bitmap small = Bitmap.createBitmap(dots.getWidth(), dots.getHeight(), Bitmap.Config.ARGB_8888);
            try {
                Class<?> builder = Class.forName("android.view.PixelCopy$Request$Builder"), request = Class.forName("android.view.PixelCopy$Request"); Object q = builder.getMethod("ofWindow", View.class).invoke(null, b.root); builder.getMethod("setSourceRect", Rect.class).invoke(q, new Rect(at[0], at[1], at[0] + dots.getWidth(), at[1] + dots.getHeight())); builder.getMethod("setDestinationBitmap", Bitmap.class).invoke(q, small);
                java.util.concurrent.Executor main = MAIN::post; java.util.function.Consumer<Object> done = r -> { try { int st = (Integer) r.getClass().getMethod("getStatus").invoke(r); if (st != PixelCopy.SUCCESS) { return; } int solid = 0, right = 0; for (int y = 0; y < small.getHeight(); y++) for (int x = 0; x < small.getWidth(); x++) { int c = small.getPixel(x, y); if (Color.alpha(c) < 240) continue; solid++; double l = light(c); if (b.dots.state == End.WHITE ? l > .85 : l < .1) right++; }
                    double behind = 0; int rows = 0; Strip now = under(); for (int y = at[1] * now.light.length / Math.max(1, b.root.getHeight()); !sLow && y <= Math.min(now.light.length - 1, (at[1] + dots.getHeight()) * now.light.length / Math.max(1, b.root.getHeight())); y++) { behind += now.light[y]; rows++; } double apart = rows == 0 || solid < 12 ? 21 : apart(b.dots.state == End.WHITE ? 1 : .01, behind / rows);
                    if (apart >= 3) Health.solved(HEALTH, "Readable icons"); else Health.problem(HEALTH, "Readable icons", "Over a phone app in your car, the back button and the dots have the color of what's behind them (contrast " + Math.round(apart * 10) / 10.0 + ")");
                    if (solid > 12 && right > solid * .6 && b.dots.sure() && b.back.sure()) Health.solved(HEALTH, "Solid icons"); else Health.problem(HEALTH, "Solid icons", "Over a phone app in your car, the back button and the dots are faded (" + right + " of " + solid + ")"); } catch (Throwable t) { Health.trace(TAG, "solid: " + t); } finally { small.recycle(); } };
                PixelCopy.class.getMethod("request", request, java.util.concurrent.Executor.class, java.util.function.Consumer.class).invoke(null, builder.getMethod("build").invoke(q), main, done);
            } catch (Throwable t) { small.recycle(); Health.trace(TAG, "solid: " + t); }
        }
    }
    private static boolean sOver;

    static void over(final boolean on) { MAIN.post(() -> { if (sOver == on) return; sOver = on; for (Bar b : new ArrayList<Bar>(sBars.values())) if (b.root.isAttachedToWindow()) plates(b.root); soon(0); anew(); }); }
    private static void plates(View root) {
        for (String id : new String[]{"native_app_back_icon", "native_app_exit_icon"}) { View v = part(root, id); if (v == null || !(v.getParent() instanceof View)) continue; View box = (View) v.getParent(); boolean there = box.getBackground() instanceof Plate; if (!there && !sOver) continue; if (!there) box.setBackground(new Plate(box.getBackground(), root.getResources().getDisplayMetrics().density)); ((Plate) box.getBackground()).to(box, sOver); }
    }
    private static final class Plate extends android.graphics.drawable.Drawable {
        final android.graphics.drawable.Drawable under; private final float d; private float q; private boolean on; private ValueAnimator run; private final android.graphics.Paint fill = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG), rim = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        Plate(android.graphics.drawable.Drawable under, float d) { this.under = under; this.d = d; rim.setStyle(android.graphics.Paint.Style.STROKE); rim.setStrokeWidth(Math.max(1, d)); }

        void to(final View box, final boolean want) {
            if (want == on) return; on = want; if (run != null) run.cancel(); run = ValueAnimator.ofFloat(q, want ? 1 : 0); run.setDuration(want ? 300 : 180); run.setInterpolator(new PathInterpolator(.2f, 0, 0, 1)); run.addUpdateListener(a -> { q = (Float) a.getAnimatedValue(); invalidateSelf(); });
            run.addListener(new android.animation.AnimatorListenerAdapter() { @Override public void onAnimationEnd(android.animation.Animator a) { q = on ? 1 : 0; invalidateSelf(); if (!on && box.getBackground() == Plate.this) box.setBackground(under); anew(); } }); run.start();
        }
        @Override public void draw(android.graphics.Canvas c) { if (under != null) { under.setBounds(getBounds()); under.draw(c); } if (q < .01f) return; Rect b = getBounds(); float r = Math.min(b.width(), b.height()) * .44f * (.6f + .4f * q); fill.setColor(Math.round(0xB8 * q) << 24 | 0x15161A); rim.setColor(Math.round(0x2E * q) << 24 | 0xFFFFFF); c.drawCircle(b.exactCenterX(), b.exactCenterY(), r, fill); c.drawCircle(b.exactCenterX(), b.exactCenterY(), r - d / 2, rim); }
        @Override public void setAlpha(int a) { } @Override public void setColorFilter(android.graphics.ColorFilter f) { } @Override public int getOpacity() { return android.graphics.PixelFormat.TRANSLUCENT; }
    }
    private static View part(View root, String id) { int i = root.getResources().getIdentifier(id, "id", AutoAny.CAR); return i == 0 ? null : root.findViewById(i); }
    private static String title(View v) { return v.getLayoutParams() instanceof android.view.WindowManager.LayoutParams ? String.valueOf(((android.view.WindowManager.LayoutParams) v.getLayoutParams()).getTitle()) : ""; }
    private static boolean over(View v) { return "GhNotificationCenter".equals(title(v)); }

    private static void window(final View v) {
        Display d = v.getDisplay();
        if (d == null || d.getDisplayId() == Display.DEFAULT_DISPLAY || sBehind.containsKey(v) || !(over(v) || d.getName().startsWith(AutoAny.CAR + "/"))) return;
        sBehind.put(v, 0L);
        v.getViewTreeObserver().addOnDrawListener(() -> soon(30));
        v.getViewTreeObserver().addOnGlobalLayoutListener(() -> soon(0));
        v.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View x) { }
            @Override public void onViewDetachedFromWindow(View x) { sBehind.remove(v); soon(0); }
        });
        soon(0);
    }

    static void start(Context c, ClassLoader cl) {
        try {
            int n = 0; for (java.lang.reflect.Method m : DexLook.methods(c, cl, "setSystemBarsVisible(%s)")) { if (m.getReturnType() != void.class || m.getParameterTypes().length != 1 || m.getParameterTypes()[0] != boolean.class) continue; n++; Xp.hookMethod(m, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { if (Boolean.TRUE.equals(p.args[0])) MAIN.post(AutoRail::back); } }); }
            if (n == 0) throw new IllegalStateException("not found");
        } catch (Throwable t) { Health.problem(HEALTH, "Comes back", "After a video in full screen, your car's bar can stay away: this Android Auto changed: " + t.getMessage()); }
    }

    private static void anew() { MAIN.removeCallbacks(ANEW); for (long wait : new long[]{0, 40, 120, 300, 700, 1500, 3000}) MAIN.postDelayed(ANEW, wait); }
    private static int sLate;
    private static long sBack;
    private static final Runnable ANEW = () -> { for (Bar b : new ArrayList<Bar>(sBars.values())) if (b.root.isAttachedToWindow()) { b.root.invalidate(); for (String id : new String[]{"native_app_back_icon", "native_app_exit_icon"}) { View v = part(b.root, id); if (v == null || !v.isShown()) continue; whole(v, b.root); v.invalidate(); } } };

    private static void whole(View v, View root) { for (Object x = v; x instanceof View; x = ((View) x).getParent()) { View w = (View) x; if (w.getAlpha() > 0 && w.getAlpha() < 1 && w.getAnimation() == null) w.setAlpha(1); if (w == root) return; } }
    private static final Runnable DREW = () -> { for (Bar b : new ArrayList<Bar>(sBars.values())) if (b.root.isAttachedToWindow() && b.root.isShown()) { if (b.drawn >= sBack) Health.solved(HEALTH, "Comes back"); else if (sLate++ < 4) { anew(); MAIN.removeCallbacks(AutoRail.DREW); MAIN.postDelayed(AutoRail.DREW, 3400); return; } else if (b.root.getDisplay() != null && b.root.getDisplay().getState() == Display.STATE_ON) Health.problem(HEALTH, "Comes back", "After a video in full screen, your car's bar can stay away"); } };
    private static void back() { sLate = 0; sBack = android.os.SystemClock.uptimeMillis(); MAIN.removeCallbacks(ANEW); MAIN.removeCallbacks(DREW); for (long wait : new long[]{0, 60, 180, 400, 900, 1800}) MAIN.postDelayed(ANEW, wait); MAIN.postDelayed(DREW, 2400); }

    private static void soon(long wait) {
        if (sBars.isEmpty() || sAsked && wait != 0) return;
        MAIN.removeCallbacks(LOOK); sAsked = true;
        MAIN.postDelayed(LOOK, wait == 0 ? 0 : Math.max(wait, sLast + sGap - android.os.SystemClock.uptimeMillis()));
    }
    private static boolean seen(View v) { Display d = v.getDisplay(); return v.isAttachedToWindow() && v.isShown() && v.getWindowVisibility() == View.VISIBLE && d != null && d.getState() != Display.STATE_OFF; }
    private static void look() {
        sAsked = false; sLast = android.os.SystemClock.uptimeMillis(); final int turn = ++sTurn;
        Bitmap small = null;
        try {
            int wide = 0; for (Bar b : sBars.values()) if (b.root.isAttachedToWindow()) wide = Math.max(wide, sLow ? b.root.getHeight() : b.root.getWidth());
            if (wide == 0) return;
            if (sPhone) { sGap = 90; all(sApp == null && !sOver ? null : under()); return; }
            View top = null; long when = -1;
            for (java.util.Map.Entry<View, Long> e : sBehind.entrySet()) {
                View v = e.getKey();
                if (!seen(v)) { e.setValue(0L); continue; }
                if (e.getValue() == 0) e.setValue(sLast);
                long at = e.getValue() + (over(v) ? 1L << 50 : 0);
                if (at > when && (sLow ? v.getHeight() : v.getWidth()) > wide * 2 && v.getHeight() > 0) { top = v; when = at; }
            }
            if (top == null) { all(null); return; }
            sGap = sLast - (when & (1L << 50) - 1) < 2000 ? 90 : 400;
            final View v = top; WindowInsets in = v.getRootWindowInsets(); int left = in == null ? 0 : in.getSystemWindowInsetLeft(), right = in == null ? 0 : in.getSystemWindowInsetRight();
            sRight = driverRight(right == left ? sRight : right > left); Rect strip = sLow ? new Rect(0, v.getHeight() - wide, v.getWidth(), v.getHeight()) : sRight ? new Rect(v.getWidth() - wide, 0, v.getWidth(), v.getHeight()) : new Rect(0, 0, wide, v.getHeight());
            final Bitmap copy = small = Bitmap.createBitmap(Math.max(1, strip.width() / 6), Math.max(1, strip.height() / 6), Bitmap.Config.ARGB_8888);
            Class<?> builder = Class.forName("android.view.PixelCopy$Request$Builder"), request = Class.forName("android.view.PixelCopy$Request");
            Object b = builder.getMethod("ofWindow", View.class).invoke(null, v);
            builder.getMethod("setSourceRect", Rect.class).invoke(b, strip); builder.getMethod("setDestinationBitmap", Bitmap.class).invoke(b, copy);
            java.util.concurrent.Executor main = MAIN::post;
            java.util.function.Consumer<Object> done = r -> {
                try {
                    int status = (Integer) r.getClass().getMethod("getStatus").invoke(r);
                    if (status == PixelCopy.SUCCESS && turn == sTurn && seen(v)) all(new Strip(copy));
                } catch (Throwable t) { Health.problem(HEALTH, KEY, String.valueOf(t)); } finally { copy.recycle(); }
            };
            PixelCopy.class.getMethod("request", request, java.util.concurrent.Executor.class, java.util.function.Consumer.class).invoke(null, builder.getMethod("build").invoke(b), main, done);
            small = null;
        } catch (java.lang.reflect.InvocationTargetException e) { if (small != null) small.recycle();
        } catch (Throwable t) { if (small != null) small.recycle(); Health.problem(HEALTH, KEY, String.valueOf(t)); }
    }
    private static void all(Strip behind) { for (Bar b : new ArrayList<Bar>(sBars.values())) if (b.root.isAttachedToWindow()) b.follow(behind); }

    private static final class Strip {
        final double[] light, solid;
        Strip(int rows) { light = new double[rows]; solid = new double[rows]; }
        Strip(Bitmap b) { this(sLow ? b.getWidth() : b.getHeight()); int w = sLow ? b.getHeight() : b.getWidth(); for (int y = 0; y < light.length; y++) for (int x = 0; x < w; x++) { int c = sLow ? b.getPixel(y, x) : b.getPixel(x, y); light[y] += light(c) / w; solid[y] += Color.alpha(c) / 255.0 / w; } }
    }

    static double light(int c) { return .2126 * line(Color.red(c)) + .7152 * line(Color.green(c)) + .0722 * line(Color.blue(c)); }
    private static double line(int v) { double x = v / 255.0; return x <= .04045 ? x / 12.92 : Math.pow((x + .055) / 1.055, 2.4); }
    private static double apart(double a, double b) { return (Math.max(a, b) + .05) / (Math.min(a, b) + .05); }

    private static final class Bar {
        long drawn; final View root; final End top = new End("icon_row", "clock", "dnd_icon"), bottom = new End("assistant_icon", "launcher_and_dashboard_icon"), back = new End("native_app_back_icon"), dots = new End("native_app_exit_icon");
        Bar(View root) { this.root = root; }
        void follow(Strip behind) {
            plates(root);
            View clock = part(root, "clock"); boolean night = (root.getResources().getConfiguration().uiMode & 0x30) == 0x20;
            double icons = clock instanceof TextView ? light(((TextView) clock).getCurrentTextColor() | 0xff000000) : night ? 1 : 0;
            top.follow(root, behind, icons); bottom.follow(root, behind, icons); back.follow(root, behind, icons); dots.follow(root, behind, icons);
        }
    }

    private static final class End {
        private static final int PLAIN = 0, WHITE = 1, DARK = 2;
        private final String[] ids; private View[] parts = {}; private float[][] now, from, to; private int state = PLAIN; private boolean light; private ValueAnimator run;
        End(String... ids) { this.ids = ids; now = same(); }
        private float[][] same() { float[][] m = new float[ids.length][]; for (int i = 0; i < m.length; i++) m[i] = plain(); return m; }
        void follow(View root, Strip behind, double icons) {
            View[] all = new View[ids.length]; for (int i = 0; i < ids.length; i++) all[i] = part(root, ids[i]);
            if (!java.util.Arrays.equals(all, parts)) { parts = all; if (state != PLAIN || run != null) paint(); }
            int want = PLAIN;
            if (behind != null) {
                int from = Integer.MAX_VALUE, to = 0; int[] w = new int[2];
                for (View p : parts) if (p != null && p.isShown() && p.getHeight() > 0) { p.getLocationInWindow(w); int at0 = sLow ? w[0] : w[1]; from = Math.min(from, at0); to = Math.max(to, at0 + (sLow ? p.getWidth() : p.getHeight())); }
                if (from >= to) return;
                int tall = Math.max(1, sLow ? root.getWidth() : root.getHeight()), rows = behind.light.length, y0 = Math.max(0, Math.min(rows - 1, from * rows / tall)), y1 = Math.min(rows, Math.max(y0 + 1, to * rows / tall)), n = y1 - y0; double sum = 0, solid = 0;
                for (int y = y0; y < y1; y++) { sum += behind.light[y]; solid += behind.solid[y]; }
                if (n == 0 || solid / n < .9) return;
                double back = sum / n, white = apart(1, back) * (state == WHITE ? 1.2 : 1), dark = apart(0, back) * (state == DARK || state == PLAIN && icons < .5 ? 1.2 : 1);
                want = white >= dark ? WHITE : icons < .5 ? PLAIN : DARK;
            }
            if (want == state && (want == PLAIN || light == icons >= .5)) return;
            state = want; light = icons >= .5; if (run != null) run.cancel(); from = now; to = new float[ids.length][]; for (int i = 0; i < to.length; i++) to[i] = look(ids[i]);
            if (ids[0].startsWith("native_")) { now = to; run = null; paint(); anew(); return; }
            run = ValueAnimator.ofFloat(0, 1); run.setDuration(want == PLAIN ? 200 : 240); run.setInterpolator(new PathInterpolator(.2f, 0, 0, 1));
            run.addUpdateListener(a -> { float t = (Float) a.getAnimatedValue(); float[][] m = new float[ids.length][20]; for (int i = 0; i < m.length; i++) for (int x = 0; x < 20; x++) m[i][x] = from[i][x] + (to[i][x] - from[i][x]) * t; now = m; paint(); }); run.start();
        }

        boolean sure() { return state != PLAIN || !light; }
        private static float[] plain() { float[] m = new float[20]; m[0] = m[6] = m[12] = m[18] = 1; return m; }

        private static float[] turned(float more) { float[] r = {-.574f, 1.43f, .144f, .426f, .43f, .144f, .426f, 1.43f, -.856f}, m = new float[20]; for (int y = 0; y < 3; y++) { for (int x = 0; x < 3; x++) m[y * 5 + x] = -r[y * 3 + x] * more; m[y * 5 + 4] = 255 * more; } m[18] = 1; return m; }

        private static float[] solid(int level) { float[] m = new float[20]; m[4] = m[9] = m[14] = level; m[18] = 1.9f; return m; }
        private static float[] brighter(float more) { float[] m = plain(); m[0] = m[6] = m[12] = more; return m; }
        private float[] look(String id) {
            if (state == PLAIN) return plain(); boolean turn = state == WHITE ? !light : light;
            if (id.equals("assistant_icon")) return turn ? turned(1) : plain();
            if (id.equals("icon_row") || id.equals("dnd_icon")) return turn ? turned(state == WHITE ? 1.3f : 1) : brighter(1.2f);
            return solid(state == WHITE ? 255 : 0x1b);
        }
        private void paint() {
            try {
                Class<?> type = Class.forName("android.graphics.RenderEffect");
                for (int i = 0; i < parts.length; i++) { if (parts[i] == null) continue; Object effect = java.util.Arrays.equals(now[i], plain()) ? null : type.getMethod("createColorFilterEffect", android.graphics.ColorFilter.class).invoke(null, new ColorMatrixColorFilter(new ColorMatrix(now[i]))); View.class.getMethod("setRenderEffect", type).invoke(parts[i], effect); }
            } catch (Throwable e) { Health.problem(HEALTH, KEY, String.valueOf(e)); }
        }
    }
}
