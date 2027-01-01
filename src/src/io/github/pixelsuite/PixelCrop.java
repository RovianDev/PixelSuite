package io.github.pixelsuite;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.ClipData;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

final class PixelCrop {
    private PixelCrop() {}
    static final String TITLE = "PixelSuiteCrop", KEY = PixelKit.PREFIX + "hold_crop", AUTO = PixelKit.PREFIX + "hold_crop_auto", DRAG = PixelKit.PREFIX + "hold_crop_drag", SHOW = "io.github.roviandev.pixelsuite.CROP"; private static final String HEALTH = "kit_hold_crop", FILES = "com.android.systemui.fileprovider";
    private static final Handler MAIN = new Handler(Looper.getMainLooper()); private static Sheet sSheet; private static Card sCard; private static long sAsked;
    static final Runnable CHANGED = new Guarded() { @Override void go() { if (PixelKit.value(KEY) == 0 && sSheet != null) sSheet.close(); } };

    static void install(PixelKit.Kit k) { Class<?> c = k.cls(CAPTURE); k.methods(c, "createSyncCaptureListener", 0); k.cls(c.getName() + "$CaptureArgs$Builder"); k.methods(k.cls("android.view.IWindowManager$Stub$Proxy"), "captureDisplay", 3); k.methods(k.cls("android.hardware.input.InputManager"), "pilferPointers", 1); }
    private static final String CAPTURE = "android.window.ScreenCaptureInternal|android.window.ScreenCapture";

    static Object screen() throws Throwable {
        Class<?> c = null; for (String n : CAPTURE.split("\\|")) try { c = Class.forName(n); break; } catch (ClassNotFoundException none) { } if (c == null) throw new ClassNotFoundException(CAPTURE);
        Object b = Class.forName(c.getName() + "$CaptureArgs$Builder").getConstructor().newInstance(), args = Xp.callMethod(b, "build"), wait = Xp.callStaticMethod(c, "createSyncCaptureListener"), wm = Xp.callStaticMethod(Class.forName("android.view.WindowManagerGlobal"), "getWindowManagerService");
        Xp.callMethod(wm, "captureDisplay", 0, args, wait); return Xp.callMethod(wait, "getBuffer");
    }
    private static Bitmap shot() throws Throwable { Object buffer = screen(); return buffer == null ? null : (Bitmap) Xp.callMethod(buffer, "asBitmap"); }

    private static final class Fingers extends android.os.Binder {
        final float[] from = new float[4], box = new float[4]; boolean up, told; volatile boolean got; private boolean posted; Sheet sheet;
        private final Runnable go = new Guarded() { @Override void go() { boolean u; synchronized (Fingers.this) { posted = false; u = up; } if (sheet != null) sheet.fingers(from, box, u); } };
        @Override protected boolean onTransact(int code, android.os.Parcel in, android.os.Parcel out, int flags) throws android.os.RemoteException {
            if (code != 1) return super.onTransact(code, in, out, flags); synchronized (this) { in.readFloatArray(from); in.readFloatArray(box); up = in.readInt() == 1; got = true; if (!posted) { posted = true; MAIN.post(go); } } return true;
        }
        void ask(android.os.IBinder link) { android.os.Parcel p = android.os.Parcel.obtain(); try { p.writeStrongBinder(this); link.transact(1, p, null, android.os.IBinder.FLAG_ONEWAY); Health.solved(HEALTH, "Drag"); } catch (Throwable t) { Health.problem(HEALTH, "Drag", "The area doesn't follow the three fingers: " + t); } finally { p.recycle(); } }
        synchronized boolean held() { return got && !up; }
    }

    static void open(android.os.Bundle with) {
        if (PixelKit.value(KEY) == 0 || sSheet != null || android.os.SystemClock.uptimeMillis() - sAsked < 700) return; sAsked = android.os.SystemClock.uptimeMillis(); if (sCard != null) sCard.gone();
        final android.os.IBinder link = with == null || PixelKit.value(DRAG) == 0 ? null : with.getBinder(ThreeFinger.LINK); final Fingers three = link == null ? null : new Fingers(); if (three != null) three.ask(link);
        Bg.handler().post(new Guarded() { @Override void go() throws Throwable {
            final Bitmap b = shot(); if (b == null) { Health.problem(HEALTH, "Picture", "Android didn't give a picture of the screen"); return; } Health.solved(HEALTH, "Picture");
            MAIN.post(new Guarded() { @Override void go() { if (sSheet == null) { sSheet = new Sheet(PixelKit.sContext, b, three); sSheet.show(); } } });
        } });
    }
    private static boolean sMine; static boolean showing() { return sSheet != null; }
    private static WindowManager wm(Context c) { return (WindowManager) c.getSystemService(Context.WINDOW_SERVICE); }
    private static WindowManager.LayoutParams window(int w, int h, boolean keys, String title) {
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h, 2036, WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED | (keys ? 0 : WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL), PixelFormat.TRANSLUCENT);
        Xp.callMethod(p, "setTrustedOverlay"); Xp.callMethod(p, "setFitInsetsTypes", 0); p.layoutInDisplayCutoutMode = 3; p.setTitle(title); smooth(p); return p;
    }

    static void smooth(WindowManager.LayoutParams p) { if (android.os.Build.VERSION.SDK_INT >= 35) try { Xp.callMethod(p, "setFrameRatePowerSavingsBalanced", false); } catch (Throwable t) { Health.caught(t); } }
    private static float limit(float v, float a, float b) { return Math.max(a, Math.min(b, v)); }

    private static final int FINEST = 2;

    private static final class Sheet extends FrameLayout {
        private final Bitmap shot; private final float d; private final RectF r = new RectF(), was = new RectF(), draw = new RectF(); private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), picture = new Paint(Paint.FILTER_BITMAP_FLAG); private final LinearLayout bar; private final TextView hint;
        private float dim, veil = 1, grid, open, left = -1, flash; private int grab; private float dx, dy; private boolean chosen, closing, ready, drag, once; private ValueAnimator guide, clock, enter, settle; private Fingers three;
        Sheet(Context c, Bitmap shot, Fingers three) {
            super(c); this.shot = shot; this.three = three; once = three != null && three.held(); d = c.getResources().getDisplayMetrics().density; setWillNotDraw(false); setFocusableInTouchMode(true); setLayoutDirection(LAYOUT_DIRECTION_LTR);
            hint = text(c, I18n.t(once ? "Drag your fingers up or down" : "Draw the area with your finger"), 15); hint.setPadding(px(20), px(12), px(20), px(12)); hint.setBackground(pill(24)); FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER); addView(hint, lp);
            bar = new LinearLayout(c); bar.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL); bar.setBaselineAligned(false); bar.setPadding(px(10), px(8), px(10), px(8)); bar.setBackground(pill(30)); bar.setVisibility(INVISIBLE); if (I18n.rtl()) bar.setLayoutDirection(LAYOUT_DIRECTION_RTL);
            String[] names = {"Cancel", "Save", "Share", "Share without saving"}; for (int i = 0; i < 4; i++) { final int what = i; View b = button(c, names[i], i); b.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { v.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); if (what == 0) close(); else take(what); } }); bar.addView(b, new LinearLayout.LayoutParams(px(84), -2)); }
            addView(bar, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.LEFT));
        }
        private int px(float v) { return Math.round(v * d); }
        private GradientDrawable pill(float round) { GradientDrawable g = new GradientDrawable(); g.setColor(0xF21F2027); g.setCornerRadius(px(round)); g.setStroke(Math.max(1, px(0.7f)), 0x2EFFFFFF); return g; }
        private TextView text(Context c, String s, float size) { TextView t = new TextView(c); t.setText(s); t.setTextColor(0xffffffff); t.setTextSize(size); t.setTypeface(I18n.medium()); t.setGravity(Gravity.CENTER); return t; }
        private View button(Context c, String name, int what) {
            LinearLayout b = new LinearLayout(c); b.setOrientation(LinearLayout.VERTICAL); b.setGravity(Gravity.CENTER_HORIZONTAL); b.setPadding(px(4), px(6), px(4), px(6)); Glyph g = new Glyph(c, what); b.addView(g, new LinearLayout.LayoutParams(px(44), px(44))); TextView t = text(c, I18n.t(name), 11.5f); t.setPadding(0, px(5), 0, 0); t.setMaxLines(2); b.addView(t, new LinearLayout.LayoutParams(-1, -2)); b.setContentDescription(I18n.t(name)); b.setClickable(true); return b;
        }
        void show() { WindowManager.LayoutParams lp = window(-1, -1, true, TITLE); try { java.lang.reflect.Field f = WindowManager.LayoutParams.class.getField("privateFlags"); f.setInt(lp, f.getInt(lp) | 0x20); } catch (Throwable t) { Health.caught(t); } wm(getContext()).addView(this, lp); requestFocus(); performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); if (three != null) three.sheet = this; }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
            if (ow != 0 && (ow != w || oh != h)) { gone(); return; } full(r); if (once) { band(three.from, three.from, r); hint.setTranslationY(r.centerY() > h / 2f ? -h * 0.32f : h * 0.32f); } hint.setAlpha(0); hint.setScaleX(0.3f); hint.setScaleY(0.2f); hint.animate().alpha(1).scaleX(1).scaleY(1).setStartDelay(140).setDuration(460).setInterpolator(new OvershootInterpolator(1.5f)).start();
            enter = ValueAnimator.ofFloat(0, 1); enter.setDuration(520); enter.setInterpolator(null); final PathInterpolator soft = new PathInterpolator(0.2f, 0.9f, 0.2f, 1f); final OvershootInterpolator bloom = new OvershootInterpolator(1.1f);
            enter.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(ValueAnimator a) { float t = a.getAnimatedFraction(); dim = soft.getInterpolation(t); open = bloom.getInterpolation(t); invalidate(); } }); enter.addListener(new AnimatorListenerAdapter() { @Override public void onAnimationEnd(Animator a) { ready = true; open = 1; } }); enter.start();
        }
        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(); draw.set(0, 0, w, h); c.drawBitmap(shot, null, draw, picture); draw.set(r); if (open != 1) { float cx = r.centerX(), cy = r.centerY(), k = 0.55f + 0.45f * open; draw.set(cx - r.width() / 2 * k, cy - r.height() / 2 * k, cx + r.width() / 2 * k, cy + r.height() / 2 * k); }
            p.setStyle(Paint.Style.FILL); p.setColor(Math.round(160 * dim) << 24); c.drawRect(0, 0, w, draw.top, p); c.drawRect(0, draw.bottom, w, h, p); c.drawRect(0, draw.top, draw.left, draw.bottom, p); c.drawRect(draw.right, draw.top, w, draw.bottom, p);
            if (veil > 0) { p.setColor(Math.round(120 * dim * veil) << 24); c.drawRect(draw, p); } if (flash > 0) { p.setColor(Math.round(200 * flash) << 24 | 0xffffff); c.drawRect(draw, p); }
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(d); p.setColor(Math.round(120 * dim) << 24 | 0xffffff); c.drawRect(draw, p);
            if (grid > 0.01f) { p.setColor(Math.round(110 * grid) << 24 | 0xffffff); for (int i = 1; i < 3; i++) { float x = draw.left + draw.width() * i / 3, y = draw.top + draw.height() * i / 3; c.drawLine(x, draw.top, x, draw.bottom, p); c.drawLine(draw.left, y, draw.right, y, p); } }
            p.setStrokeWidth(4 * d); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); p.setColor(Math.round(255 * dim) << 24 | 0xffffff); float l = Math.min(26 * d, Math.min(draw.width(), draw.height()) / 3), o = (Math.min(draw.width(), draw.height()) < 30 * d ? 3.5f : 1.5f) * d;
            for (int i = 0; i < 4; i++) { float x = i % 2 == 0 ? draw.left - o : draw.right + o, y = i < 2 ? draw.top - o : draw.bottom + o, sx = i % 2 == 0 ? 1 : -1, sy = i < 2 ? 1 : -1; c.drawLine(x, y, x + sx * l, y, p); c.drawLine(x, y, x, y + sy * l, p); }
            if (draw.width() > 120 * d) for (int i = 0; i < 2; i++) { float y = i == 0 ? draw.top - o : draw.bottom + o; c.drawLine(draw.centerX() - 9 * d, y, draw.centerX() + 9 * d, y, p); } if (draw.height() > 120 * d) for (int i = 0; i < 2; i++) { float x = i == 0 ? draw.left - o : draw.right + o; c.drawLine(x, draw.centerY() - 9 * d, x, draw.centerY() + 9 * d, p); }
            if (left >= 0) { float cx = r.centerX(), cy = r.centerY(), q = 25 * d; if (cy < q + 40 * d) cy = q + 40 * d; if (cy > h - q - 40 * d) cy = h - q - 40 * d; p.setStyle(Paint.Style.FILL); p.setColor(0x99000000); c.drawCircle(cx, cy, q + 7 * d, p); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4 * d); p.setColor(0x40ffffff); c.drawCircle(cx, cy, q, p); p.setColor(0xffffffff); c.drawArc(cx - q, cy - q, cx + q, cy + q, -90, 360 * left, false, p); }
            if (grid > 0.01f && chosen) { String s = Math.round(r.width()) + " \u00d7 " + Math.round(r.height()); p.setStyle(Paint.Style.FILL); p.setTextSize(13 * d); p.setTextAlign(Paint.Align.CENTER); p.setTypeface(I18n.medium()); float tw = p.measureText(s) / 2 + 12 * d, y = r.top > 56 * d ? r.top - 26 * d : r.top + 28 * d; p.setColor(Math.round(200 * grid) << 24 | 0x1f2027); c.drawRoundRect(r.centerX() - tw, y - 14 * d, r.centerX() + tw, y + 14 * d, 14 * d, 14 * d, p); p.setColor(Math.round(255 * grid) << 24 | 0xffffff); c.drawText(s, r.centerX(), y - (p.ascent() + p.descent()) / 2, p); }
        }
        private void guide(final float to) { if (guide != null) guide.cancel(); guide = ValueAnimator.ofFloat(grid, to); guide.setDuration(220); guide.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(ValueAnimator a) { grid = (Float) a.getAnimatedValue(); if (chosen) veil = Math.min(veil, 1 - a.getAnimatedFraction()); invalidate(); } }); guide.start(); }
        private void full(RectF o) { o.set(px(18), px(46), getWidth() - px(18), getHeight() - px(46)); }

        private void band(float[] a, float[] b, RectF o) {
            float h = getHeight(), near = 18 * d, y = middle(a), to = middle(b); float up = Math.min(y, to), low = Math.max(y, to); if (up < near) up = 0; if (low > h - near) low = h; if (low - up < FINEST) { up = Math.max(0, (up + low) / 2 - FINEST / 2f); low = up + FINEST; } o.set(0, up, getWidth(), low);
        }
        private float middle(float[] box) { return (box[1] + box[3]) / 2; }
        void fingers(float[] from, float[] box, boolean up) {
            if (!once || closing || getWidth() == 0) return;
            if (!drag && Math.abs(middle(box) - middle(from)) > 5 * d) { drag = chosen = true; veil = 0; quiet(); guide(1); }
            if (drag) { band(from, box, r); invalidate(); }
            if (!up) return; once = false; three.sheet = null;
            if (drag) { guide(0); if (PixelKit.value(AUTO) != 0) take(1); else bar(true); return; }

            final RectF a = new RectF(r), b = new RectF(); full(b); hint.setText(I18n.t("Draw the area with your finger")); hint.animate().translationY(0).setStartDelay(0).setDuration(380).setInterpolator(new OvershootInterpolator(1.2f)).start();
            settle = ValueAnimator.ofFloat(0, 1); settle.setDuration(380); settle.setInterpolator(new PathInterpolator(0.2f, 0.9f, 0.2f, 1f)); settle.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(ValueAnimator v) { float t = (Float) v.getAnimatedValue(); r.set(a.left + (b.left - a.left) * t, a.top + (b.top - a.top) * t, a.right + (b.right - a.right) * t, a.bottom + (b.bottom - a.bottom) * t); invalidate(); } }); settle.start();
        }
        private void quiet() { if (hint.getVisibility() != VISIBLE) return; hint.animate().cancel(); hint.animate().alpha(0).scaleX(0.3f).scaleY(0.2f).setStartDelay(0).setDuration(170).withEndAction(new Runnable() { @Override public void run() { hint.setVisibility(GONE); } }).start(); }
        private int at(float x, float y) {
            float near = 34 * d; boolean l = Math.abs(x - r.left) < near, t = Math.abs(y - r.top) < near, rr = Math.abs(x - r.right) < near, b = Math.abs(y - r.bottom) < near, inX = x > r.left - near && x < r.right + near, inY = y > r.top - near && y < r.bottom + near;
            if (l && rr) if (Math.abs(x - r.left) <= Math.abs(x - r.right)) rr = false; else l = false; if (t && b) if (Math.abs(y - r.top) <= Math.abs(y - r.bottom)) b = false; else t = false;
            int g = 0; if (inY) g |= l ? 1 : rr ? 4 : 0; if (inX) g |= t ? 2 : b ? 8 : 0; if (g != 0) return g; return chosen && r.contains(x, y) ? 16 : 32;
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (closing || !ready || once) return true; float x = e.getX(), y = e.getY(), least = FINEST; int what = e.getActionMasked();
            if (what == MotionEvent.ACTION_DOWN) { stop(); if (settle != null) settle.end(); grab = at(x, y); was.set(r); dx = x; dy = y; bar(false); quiet(); if (grab != 32) chosen = true; guide(1); return true; }
            if (grab == 0) return true;
            if (what == MotionEvent.ACTION_MOVE) {
                float w = getWidth(), h = getHeight();
                if (grab == 32) { if (Math.hypot(x - dx, y - dy) > 10 * d || chosen && r.left == dx) { chosen = true; veil = 0; r.set(limit(Math.min(dx, x), 0, w), limit(Math.min(dy, y), 0, h), limit(Math.max(dx, x), 0, w), limit(Math.max(dy, y), 0, h)); } }
                else if (grab == 16) { float mx = limit(x - dx, -was.left, w - was.right), my = limit(y - dy, -was.top, h - was.bottom); r.set(was.left + mx, was.top + my, was.right + mx, was.bottom + my); }
                else { r.set(was); if ((grab & 1) != 0) r.left = limit(was.left + x - dx, 0, r.right - least); if ((grab & 4) != 0) r.right = limit(was.right + x - dx, r.left + least, w); if ((grab & 2) != 0) r.top = limit(was.top + y - dy, 0, r.bottom - least); if ((grab & 8) != 0) r.bottom = limit(was.bottom + y - dy, r.top + least, h); }
                if (grab != 16) { float snap = 7 * d; if (r.left < snap) r.left = 0; if (r.top < snap) r.top = 0; if (r.right > w - snap) r.right = w; if (r.bottom > h - snap) r.bottom = h; }
                invalidate(); return true;
            }
            if (what == MotionEvent.ACTION_UP || what == MotionEvent.ACTION_CANCEL) { grab = 0; if (r.width() < least || r.height() < least) r.set(was); guide(0); invalidate(); if (chosen) { if (PixelKit.value(AUTO) != 0) count(); else bar(true); } else if (what == MotionEvent.ACTION_UP) { chosen = true; bar(true); guide(0); } }
            return true;
        }

        private void count() {
            stop(); clock = ValueAnimator.ofFloat(1, 0); clock.setDuration(1500); clock.setInterpolator(null); clock.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(ValueAnimator a) { left = 1 - a.getAnimatedFraction(); invalidate(); } });
            clock.addListener(new AnimatorListenerAdapter() { boolean off; @Override public void onAnimationCancel(Animator a) { off = true; } @Override public void onAnimationEnd(Animator a) { left = -1; if (!off) take(1); } }); clock.start();
        }
        private void stop() { if (clock != null) { ValueAnimator c = clock; clock = null; c.cancel(); } left = -1; invalidate(); }
        private void bar(boolean on) {
            bar.animate().cancel(); if (!on) { if (bar.getVisibility() == VISIBLE) bar.animate().alpha(0).scaleX(0.5f).scaleY(0.4f).setStartDelay(0).setDuration(150).withEndAction(new Runnable() { @Override public void run() { bar.setVisibility(INVISIBLE); } }).start(); return; }
            int w = bar.getWidth(), h = bar.getHeight(); boolean below = r.bottom + h + 34 * d < getHeight(), above = r.top - h - 44 * d > 0; float x = limit(r.centerX() - w / 2f, px(12), getWidth() - w - px(12)), y = below ? r.bottom + 16 * d : above ? r.top - h - 16 * d : r.bottom - h - 20 * d; if (y + h > getHeight() - 30 * d) y = getHeight() - h - 30 * d;
            bar.setX(x); bar.setY(y); bar.setPivotX(limit(r.centerX() - x, 0, w)); bar.setPivotY(below ? 0 : h); bar.setVisibility(VISIBLE); bar.setAlpha(0); bar.setScaleX(0.3f); bar.setScaleY(0.2f); bar.animate().alpha(1).scaleX(1).scaleY(1).setDuration(430).setInterpolator(new OvershootInterpolator(1.4f)).withEndAction(null).start();
            for (int i = 0; i < bar.getChildCount(); i++) { View v = bar.getChildAt(i); v.setAlpha(0); v.setTranslationY(10 * d); v.animate().alpha(1).translationY(0).setStartDelay(70 + i * 40).setDuration(300).setInterpolator(new PathInterpolator(0.2f, 0.9f, 0.2f, 1f)).start(); }
        }

        @Override public boolean dispatchTouchEvent(MotionEvent e) { int what = e.getActionMasked(); if (what == MotionEvent.ACTION_DOWN || what == MotionEvent.ACTION_POINTER_DOWN) mine(); return super.dispatchTouchEvent(e); }
        private void mine() {
            try { Xp.callMethod(getContext().getSystemService(Context.INPUT_SERVICE), "pilferPointers", Xp.callMethod(Xp.callMethod(this, "getViewRootImpl"), "getInputToken")); if (!sMine) { sMine = true; Health.solved(HEALTH, "Edges"); } }
            catch (Throwable t) { Health.problem(HEALTH, "Edges", "Swipes from the edges may still go back or open something while you crop: " + t); }
        }
        @Override protected void onLayout(boolean changed, int l, int t, int right, int b) {
            super.onLayout(changed, l, t, right, b); if (changed) try { View.class.getMethod("setSystemGestureExclusionRects", java.util.List.class).invoke(this, java.util.Collections.singletonList(new android.graphics.Rect(0, 0, right - l, b - t))); } catch (Throwable x) { Health.caught(x); }
        }
        @Override public boolean dispatchKeyEvent(KeyEvent e) { if (e.getKeyCode() == KeyEvent.KEYCODE_BACK) { if (e.getAction() == KeyEvent.ACTION_UP) close(); return true; } return super.dispatchKeyEvent(e); }
        @Override public void onScreenStateChanged(int state) { if (state == SCREEN_STATE_OFF) gone(); }

        void close() {
            if (closing) return; closing = true; stop(); bar(false); hint.animate().cancel(); hint.animate().alpha(0).scaleX(0.3f).scaleY(0.2f).setStartDelay(0).setDuration(160).start(); if (enter != null) enter.cancel(); final float from = dim; ValueAnimator a = ValueAnimator.ofFloat(0, 1); a.setDuration(260); a.setInterpolator(new PathInterpolator(0.3f, 0f, 0.8f, 0.4f));
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(ValueAnimator v) { float t = (Float) v.getAnimatedValue(); dim = from * (1 - t); open = 1 - 0.5f * t; invalidate(); } }); a.addListener(new AnimatorListenerAdapter() { @Override public void onAnimationEnd(Animator v) { gone(); } }); a.start();
        }
        void gone() { stop(); if (three != null) three.sheet = null; if (settle != null) settle.cancel(); if (enter != null) enter.cancel(); if (guide != null) guide.cancel(); if (sSheet == this) sSheet = null; closing = true; try { wm(getContext()).removeViewImmediate(this); } catch (Throwable none) { } }

        private void take(final int what) {
            if (closing) return; closing = true; bar(false); performHapticFeedback(16); final float kx = shot.getWidth() / (float) getWidth(), ky = shot.getHeight() / (float) getHeight(); final Rect cut = new Rect(Math.round(r.left * kx), Math.round(r.top * ky), Math.round(r.right * kx), Math.round(r.bottom * ky)); cut.left = Math.max(0, Math.min(cut.left, shot.getWidth() - 1)); cut.top = Math.max(0, Math.min(cut.top, shot.getHeight() - 1)); cut.right = Math.max(cut.left + 1, Math.min(cut.right, shot.getWidth())); cut.bottom = Math.max(cut.top + 1, Math.min(cut.bottom, shot.getHeight())); if (cut.height() <= FINEST || cut.width() <= FINEST) Health.solved(HEALTH, "Smallest area");
            Bg.handler().post(new Guarded() { @Override void go() {
                Bitmap soft = shot.copy(Bitmap.Config.ARGB_8888, false); final Bitmap b = Bitmap.createBitmap(soft, cut.left, cut.top, cut.width(), cut.height()); Uri made = null; try { made = what == 3 ? keep(b) : save(b); Health.solved(HEALTH, "Save"); } catch (Throwable t) { Health.problem(HEALTH, "Save", String.valueOf(t)); } final Uri uri = made;
                MAIN.post(new Guarded() { @Override void go() { if (uri == null) { AppToast.makeText(getContext(), I18n.cs("The picture couldn't be saved"), 0).show(); gone(); return; } if (what == 1) fly(b, uri); else { gone(); share(uri); } } });
            } });
            ValueAnimator a = ValueAnimator.ofFloat(1, 0); a.setDuration(320); a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(ValueAnimator v) { flash = 0.8f * (Float) v.getAnimatedValue(); invalidate(); } }); a.start();
        }
        private void fly(final Bitmap b, final Uri uri) {
            final Card card = new Card(getContext(), b, uri); final float[] to = card.place(getWidth(), getHeight()); final ImageView v = new ImageView(getContext()); v.setImageBitmap(b); v.setScaleType(ImageView.ScaleType.CENTER_CROP); final int w = Math.round(r.width()), h = Math.round(r.height()); addView(v, new FrameLayout.LayoutParams(w, h, Gravity.TOP | Gravity.LEFT)); v.setX(r.left); v.setY(r.top); v.setPivotX(0); v.setPivotY(0);
            final float sx = to[2] / w, sy = to[3] / h, from = dim, fx = r.left, fy = r.top; ValueAnimator a = ValueAnimator.ofFloat(0, 1); a.setDuration(460); a.setInterpolator(new PathInterpolator(0.3f, 0f, 0.1f, 1f)); draw.setEmpty();
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(ValueAnimator n) { float t = (Float) n.getAnimatedValue(); v.setX(fx + (to[0] - fx) * t); v.setY(fy + (to[1] - fy) * t); v.setScaleX(1 + (sx - 1) * t); v.setScaleY(1 + (sy - 1) * t); dim = from * (1 - t); invalidate(); } });
            a.addListener(new AnimatorListenerAdapter() { @Override public void onAnimationEnd(Animator n) { card.show(); post(new Runnable() { @Override public void run() { gone(); } }); } }); a.start();
        }
    }

    private static final class Card extends LinearLayout {
        private final Uri uri; private final float d; private final int w, h; private WindowManager.LayoutParams at; private boolean out; private final Runnable end = new Runnable() { @Override public void run() { close(); } }; private float downX;
        Card(Context c, Bitmap b, final Uri uri) {
            super(c); this.uri = uri; d = c.getResources().getDisplayMetrics().density; float k = Math.min(116 * d / b.getWidth(), 168 * d / b.getHeight()); w = Math.max(Math.round(48 * d), Math.round(b.getWidth() * k)); h = Math.max(Math.round(48 * d), Math.round(b.getHeight() * k)); setGravity(Gravity.BOTTOM); setLayoutDirection(LAYOUT_DIRECTION_LTR); setPadding(px(8), px(8), px(8), px(8)); setClipToPadding(false); setClipChildren(false);
            ImageView v = new ImageView(c); v.setImageBitmap(b); v.setScaleType(ImageView.ScaleType.CENTER_CROP); final float round = 14 * d; v.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View x, Outline o) { o.setRoundRect(0, 0, x.getWidth(), x.getHeight(), round); } }); v.setClipToOutline(true); GradientDrawable line = new GradientDrawable(); line.setCornerRadius(round); line.setStroke(px(2), 0xffffffff); v.setForeground(line); v.setElevation(6 * d); v.setContentDescription(I18n.t("Open picture")); addView(v, new LayoutParams(w, h));
            v.setOnClickListener(new OnClickListener() { @Override public void onClick(View x) { go(new Intent(Intent.ACTION_VIEW).setDataAndType(uri, "image/png")); } });
            LinearLayout side = new LinearLayout(c); side.setPadding(px(6), px(4), px(6), px(4)); GradientDrawable g = new GradientDrawable(); g.setColor(0xF21F2027); g.setCornerRadius(px(28)); side.setBackground(g); String[] names = {"Share", "Edit", "Delete"}; int[] glyphs = {2, 4, 5};
            for (int i = 0; i < 3; i++) { final int what = i; Glyph b2 = new Glyph(c, glyphs[i]); b2.setContentDescription(I18n.t(names[i])); b2.setOnClickListener(new OnClickListener() { @Override public void onClick(View x) {
                x.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); if (what == 0) { close(); share(uri); } else if (what == 1) go(new Intent(Intent.ACTION_EDIT).setDataAndType(uri, "image/png").addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION)); else { close(); Bg.handler().post(new Guarded() { @Override void go() { getContext().getContentResolver().delete(uri, null, null); } }); }
            } }); LayoutParams p = new LayoutParams(px(44), px(44)); if (i > 0) p.leftMargin = px(4); side.addView(b2, p); }
            LayoutParams p = new LayoutParams(-2, -2); p.leftMargin = px(10); addView(side, p);
        }
        private int px(float v) { return Math.round(v * d); }
        float[] place(int sw, int sh) { return new float[]{px(14) + px(8), sh - px(44) - px(8) - h, w, h}; }
        void show() {
            if (sCard != null) sCard.gone(); sCard = this; at = window(-2, -2, false, "PixelSuiteCropCard"); at.gravity = Gravity.BOTTOM | Gravity.LEFT; at.x = px(14); at.y = px(44); at.windowAnimations = 0; wm(getContext()).addView(this, at);
            View side = getChildAt(1); side.setPivotX(0); side.setPivotY(px(26)); side.setAlpha(0); side.setScaleX(0.3f); side.setScaleY(0.2f); side.animate().alpha(1).scaleX(1).scaleY(1).setStartDelay(60).setDuration(430).setInterpolator(new OvershootInterpolator(1.4f)).start(); postDelayed(end, 5000);
        }
        @Override public boolean onInterceptTouchEvent(MotionEvent e) { if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { downX = e.getRawX(); removeCallbacks(end); postDelayed(end, 5000); } return e.getActionMasked() == MotionEvent.ACTION_MOVE && Math.abs(e.getRawX() - downX) > 14 * d; }
        @Override public boolean onTouchEvent(MotionEvent e) { float x = Math.min(0, e.getRawX() - downX); if (e.getActionMasked() == MotionEvent.ACTION_MOVE) { setTranslationX(x); setAlpha(1 + x / (260 * d)); } else if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) { if (x < -60 * d) close(); else animate().translationX(0).alpha(1).setDuration(260).setInterpolator(new OvershootInterpolator(1.4f)).start(); } return true; }
        private void go(Intent i) { close(); start(i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)); }
        void close() { if (out) return; out = true; removeCallbacks(end); setPivotX(0); setPivotY(getHeight()); animate().cancel(); animate().alpha(0).scaleX(0.3f).scaleY(0.2f).setStartDelay(0).setDuration(200).setInterpolator(new PathInterpolator(0.4f, 0f, 1f, 1f)).withEndAction(new Runnable() { @Override public void run() { gone(); } }).start(); }
        void gone() { removeCallbacks(end); if (sCard == this) sCard = null; try { wm(getContext()).removeViewImmediate(this); } catch (Throwable none) { } }
    }

    private static String name() { return "Screenshot_" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date()) + ".png"; }
    private static Uri save(Bitmap b) throws Throwable {
        ContentResolver r = PixelKit.sContext.getContentResolver(); ContentValues v = new ContentValues(); v.put(MediaStore.MediaColumns.DISPLAY_NAME, name()); v.put(MediaStore.MediaColumns.MIME_TYPE, "image/png"); v.put("relative_path", "Pictures/Screenshots"); v.put("is_pending", 1); v.put(MediaStore.MediaColumns.WIDTH, b.getWidth()); v.put(MediaStore.MediaColumns.HEIGHT, b.getHeight());
        Uri u = r.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v); if (u == null) throw new IllegalStateException("The media store refused the picture");
        try { try (OutputStream o = r.openOutputStream(u)) { if (!b.compress(Bitmap.CompressFormat.PNG, 100, o)) throw new IllegalStateException("The picture couldn't be written"); } v.clear(); v.put("is_pending", 0); r.update(u, v, null, null); return u; } catch (Throwable t) { r.delete(u, null, null); throw t; }
    }
    private static Uri keep(Bitmap b) throws Throwable {
        File dir = new File(PixelKit.sContext.getCacheDir(), "leak"); dir.mkdirs(); File[] old = dir.listFiles(); if (old != null) for (File f : old) if (f.getName().startsWith("Screenshot_") && System.currentTimeMillis() - f.lastModified() > 3600000L) f.delete();
        File f = new File(dir, name()); try (FileOutputStream o = new FileOutputStream(f)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); } return Uri.parse("content://" + FILES + "/leak/" + f.getName());
    }
    private static void share(Uri u) { Intent i = new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION); i.setClipData(ClipData.newRawUri("", u)); start(Intent.createChooser(i, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)); }
    private static void start(Intent i) {
        Context c = PixelKit.sContext; i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try { if (((android.app.KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE)).isKeyguardLocked()) { Object s = WidgetPanel.Lock.starter(c.getClassLoader()); if (s != null) for (java.lang.reflect.Method m : s.getClass().getMethods()) if (m.getName().equals("postStartActivityDismissingKeyguard") && m.getParameterTypes().length == 2 && m.getParameterTypes()[0] == Intent.class) { m.setAccessible(true); m.invoke(s, i, 0); return; } } c.startActivity(i); }
        catch (Throwable t) { Health.problem(HEALTH, "Share", String.valueOf(t)); }
    }

    static final class Glyph extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final Path path = new Path(); private final int what; private final float d;
        Glyph(Context c, int what) { super(c); this.what = what; d = c.getResources().getDisplayMetrics().density; p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); }
        private void line(Canvas c, float... v) { path.rewind(); path.moveTo(v[0], v[1]); for (int i = 2; i < v.length; i += 2) path.lineTo(v[i], v[i + 1]); c.drawPath(path, p); }
        @Override protected void onDraw(Canvas c) {
            float s = Math.min(getWidth(), getHeight()); p.setStyle(Paint.Style.FILL); p.setColor(what == 1 ? 0xff4c8df6 : what == 5 ? 0x33ff6b60 : 0x24ffffff); c.drawCircle(getWidth() / 2f, getHeight() / 2f, s / 2, p);
            c.save(); c.translate(getWidth() / 2f - s * 0.27f, getHeight() / 2f - s * 0.27f); c.scale(s * 0.54f / 24, s * 0.54f / 24); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.2f); p.setColor(what == 5 ? 0xffff8a80 : 0xffffffff);
            if (what == 0) { line(c, 6, 6, 18, 18); line(c, 18, 6, 6, 18); }
            else if (what == 1) { line(c, 12, 3, 12, 14.5f); line(c, 7, 10, 12, 15, 17, 10); line(c, 4, 16.5f, 4, 20.5f, 20, 20.5f, 20, 16.5f); }
            else if (what == 2 || what == 3) { p.setStyle(Paint.Style.FILL); c.drawCircle(18, 5, 2.9f, p); c.drawCircle(6, 12, 2.9f, p); c.drawCircle(18, 19, 2.9f, p); p.setStyle(Paint.Style.STROKE); line(c, 18, 5, 6, 12, 18, 19); if (what == 3) { p.setStrokeWidth(6); p.setColor(0xff34353c); line(c, 3, 3, 21, 21); p.setStrokeWidth(2.2f); p.setColor(0xffffffff); line(c, 3, 3, 21, 21); } }
            else if (what == 4) { line(c, 4, 20, 5, 15.5f, 16, 4.5f, 19.5f, 8, 8.5f, 19, 4, 20); line(c, 13.5f, 7, 17, 10.5f); }
            else { line(c, 4, 6.5f, 20, 6.5f); line(c, 9, 6.5f, 9.5f, 3.5f, 14.5f, 3.5f, 15, 6.5f); line(c, 6, 6.5f, 7, 20.5f, 17, 20.5f, 18, 6.5f); line(c, 10.2f, 10.5f, 10.4f, 17); line(c, 13.8f, 10.5f, 13.6f, 17); }
            c.restore();
        }
        @Override public boolean onTouchEvent(MotionEvent e) { if (isClickable()) { if (e.getActionMasked() == MotionEvent.ACTION_DOWN) animate().scaleX(0.88f).scaleY(0.88f).setDuration(90).start(); else if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) animate().scaleX(1).scaleY(1).setDuration(300).setInterpolator(new OvershootInterpolator(2.5f)).start(); } return super.onTouchEvent(e); }
    }
}
