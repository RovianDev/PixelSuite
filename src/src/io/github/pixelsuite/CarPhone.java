package io.github.pixelsuite;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.RectF;
import android.hardware.display.DisplayManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.view.Display;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SurfaceControl;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

import java.lang.reflect.Method;

public final class CarPhone extends Activity implements SurfaceHolder.Callback, DisplayManager.DisplayListener {
    private static final int BACK = 0, HOME = 1, RECENTS = 2, TURN = 3;
    private final Handler main = new Handler(Looper.getMainLooper());
    private SurfaceView view; private Frame frame; private SurfaceControl phone; private DisplayManager displays; private IBinder system;
    private final RectF at = new RectF(); private final Rect safe = new Rect(); private int w, h; private float scale = 1, shown; private boolean on, holding; private ValueAnimator bloom;
    private final Runnable stay = new Runnable() { @Override public void run() { say(CarPhoneHost.STAY, 0, null, null); main.postDelayed(this, 20000); } };

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        if (display() == Display.DEFAULT_DISPLAY) { AppToast.makeText(this, I18n.cs("Open My phone on your car's screen."), 1).show(); finish(); return; }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); getWindow().getDecorView().setBackgroundColor(0xff000000);
        displays = (DisplayManager) getSystemService(Context.DISPLAY_SERVICE);
        FrameLayout all = new FrameLayout(this); view = new SurfaceView(this); view.getHolder().addCallback(this); all.addView(view, new FrameLayout.LayoutParams(-1, -1)); frame = new Frame(this); all.addView(frame, new FrameLayout.LayoutParams(-1, -1));
        setContentView(all);
        all.setOnApplyWindowInsetsListener((v, i) -> { safe.set(i.getSystemWindowInsetLeft(), i.getSystemWindowInsetTop(), i.getSystemWindowInsetRight(), i.getSystemWindowInsetBottom()); place(); return i; });
    }
    @SuppressWarnings("deprecation") private int display() { return getWindowManager().getDefaultDisplay().getDisplayId(); }
    @Override protected void onStart() { super.onStart(); if (displays == null) return; displays.registerDisplayListener(this, main); on = true; ask(); }
    @Override protected void onStop() { super.onStop(); if (displays == null) return; on = false; displays.unregisterDisplayListener(this); main.removeCallbacks(stay); drop(); say(CarPhoneHost.CLOSE, 0, null, null); }

    @Override public void surfaceCreated(SurfaceHolder s) { ask(); }
    @Override public void surfaceChanged(SurfaceHolder s, int format, int width, int height) { place(); }
    @Override public void surfaceDestroyed(SurfaceHolder s) { drop(); }
    private void ask() {
        if (!on || phone != null || view == null || !view.getHolder().getSurface().isValid()) return;
        Parcel out = Parcel.obtain();
        try {
            if (!say(CarPhoneHost.OPEN, 0, null, out) || out.dataAvail() < 4 || out.readInt() != 1) { frame.quiet = true; frame.invalidate(); return; }
            phone = SurfaceControl.CREATOR.createFromParcel(out); frame.quiet = false; main.removeCallbacks(stay); main.postDelayed(stay, 20000);
            SurfaceControl.Transaction t = new SurfaceControl.Transaction(); t.reparent(phone, (SurfaceControl) SurfaceView.class.getMethod("getSurfaceControl").invoke(view)); t.setLayer(phone, 1); methods(); sAlpha.invoke(t, phone, 0f); t.setVisibility(phone, true); t.apply(); w = 0; place(); bloom(0.92f);
        } catch (Throwable x) { frame.quiet = true; frame.invalidate(); Health.caught(x); } finally { out.recycle(); }
    }
    private void drop() { if (bloom != null) bloom.cancel(); if (phone == null) return; try { SurfaceControl.Transaction t = new SurfaceControl.Transaction(); t.reparent(phone, null); t.apply(); phone.release(); } catch (Throwable x) { Health.caught(x); } phone = null; }

    @SuppressWarnings("deprecation") private void place() {
        if (frame == null || frame.getWidth() == 0 || displays == null) return;
        Display d = displays.getDisplay(Display.DEFAULT_DISPLAY); if (d == null) return; Point p = new Point(); d.getRealSize(p); boolean turned = w != 0 && (p.x != w || p.y != h); w = p.x; h = p.y;
        float gap = dp(10), side = dp(64), fw = frame.getWidth(), fh = frame.getHeight(), left = safe.left + gap, top = safe.top + gap, right = fw - safe.right - gap, bottom = fh - safe.bottom - gap;
        boolean under = Math.min((right - left) / w, (bottom - top - side) / h) > Math.min((right - left - side) / w, (bottom - top) / h); if (under) bottom -= side; else right -= side;
        scale = Math.min((right - left) / w, (bottom - top) / h); float pw = w * scale, ph = h * scale, x = left + (right - left - pw) / 2, y = top + (bottom - top - ph) / 2; if (h > w && !under) x = Math.max(left, Math.min(x, (fw - pw) / 2)); at.set(x, y, x + pw, y + ph);
        if (under) frame.below((left + right) / 2, Math.min(at.bottom + dp(12), bottom + dp(4)), right - left); else frame.sides(Math.min(at.right + dp(14), fw - safe.right - dp(60)), top, bottom); draw(1, shown); frame.invalidate(); if (turned) bloom(0.95f);
    }
    private static Method sPlace, sScale, sCrop, sAlpha;
    private static void methods() throws Exception { if (sPlace != null) return; Class<?> t = SurfaceControl.Transaction.class; sAlpha = t.getMethod("setAlpha", SurfaceControl.class, float.class); sScale = t.getMethod("setScale", SurfaceControl.class, float.class, float.class); sCrop = t.getMethod("setCrop", SurfaceControl.class, Rect.class); sPlace = t.getMethod("setPosition", SurfaceControl.class, float.class, float.class); }
    private void draw(float size, float alpha) {
        if (phone == null || w == 0) return;
        try {
            methods();
            float k = scale * size; SurfaceControl.Transaction t = new SurfaceControl.Transaction(); sCrop.invoke(t, phone, new Rect(0, 0, w, h)); sScale.invoke(t, phone, k, k); sPlace.invoke(t, phone, at.centerX() - w * k / 2, at.centerY() - h * k / 2); sAlpha.invoke(t, phone, alpha); t.apply();
            frame.hole(size);
        } catch (Throwable x) { Health.caught(x); }
    }
    private void bloom(final float from) {
        if (bloom != null) bloom.cancel(); bloom = ValueAnimator.ofFloat(0, 1); bloom.setDuration(320); bloom.setInterpolator(new PathInterpolator(.2f, 0, 0, 1));
        bloom.addUpdateListener(a -> { float f = (Float) a.getAnimatedValue(); shown = Math.min(1, f * 1.6f); draw(from + (1 - from) * f, shown); }); bloom.start();
    }
    @Override public void onDisplayAdded(int id) { } @Override public void onDisplayRemoved(int id) { } @Override public void onDisplayChanged(int id) { if (id == Display.DEFAULT_DISPLAY) place(); }
    private float dp(float v) { return v * getResources().getDisplayMetrics().density; }

    private boolean say(int what, int value, MotionEvent e, Parcel out) {
        Parcel in = Parcel.obtain();
        try {
            if (system == null) system = (IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "window");
            in.writeInt(what); if (e != null) e.writeToParcel(in, 0); else in.writeInt(value); return system.transact(CarPhoneHost.ASK, in, out, out == null ? IBinder.FLAG_ONEWAY : 0);
        } catch (Throwable x) { Health.caught(x); return false; } finally { in.recycle(); }
    }

    private void send(MotionEvent e) {
        int n = e.getPointerCount(); MotionEvent.PointerProperties[] who = new MotionEvent.PointerProperties[n]; MotionEvent.PointerCoords[] where = new MotionEvent.PointerCoords[n];
        for (int i = 0; i < n; i++) { who[i] = new MotionEvent.PointerProperties(); e.getPointerProperties(i, who[i]); who[i].toolType = MotionEvent.TOOL_TYPE_FINGER; where[i] = new MotionEvent.PointerCoords(); }
        MotionEvent to = null;
        for (int past = 0; past <= e.getHistorySize(); past++) {
            boolean last = past == e.getHistorySize(); long time = last ? e.getEventTime() : e.getHistoricalEventTime(past);
            for (int i = 0; i < n; i++) { float x = last ? e.getX(i) : e.getHistoricalX(i, past), y = last ? e.getY(i) : e.getHistoricalY(i, past); where[i].clear(); where[i].x = Math.max(0, Math.min(w - 1, (x - at.left) / scale)); where[i].y = Math.max(0, Math.min(h - 1, (y - at.top) / scale)); where[i].pressure = 1; where[i].size = 0.05f; }
            if (to == null) to = MotionEvent.obtain(e.getDownTime(), time, e.getAction(), n, who, where, 0, 0, 1, 1, 0, 0, android.view.InputDevice.SOURCE_TOUCHSCREEN, 0); else to.addBatch(time, where, 0);
        }
        say(CarPhoneHost.TOUCH, 0, to, null); to.recycle();
    }

    private final class Frame extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG); private final Path around = new Path(), glyph = new Path(); private final RectF hole = new RectF();
        private final float[][] spot = new float[4][2]; private final float[] press = new float[4]; private int held = -1; private float size = 1; boolean quiet; private final String[] names = {"Back", "Home", "Recents", "Turn"};
        Frame(Context c) { super(c); line.setStyle(Paint.Style.STROKE); line.setStrokeCap(Paint.Cap.ROUND); line.setStrokeJoin(Paint.Join.ROUND); line.setColor(0xffffffff); }
        void hole(float size) { this.size = size; invalidate(); }
        void sides(float x, float top, float bottom) { float step = Math.min(dp(66), (bottom - top) / 4), y = (top + bottom) / 2 - step * 1.5f; for (int i = 0; i < 4; i++) { spot[i][0] = x + dp(25); spot[i][1] = y + i * step; } }
        void below(float x, float y, float wide) { float step = Math.min(dp(74), wide / 4); for (int i = 0; i < 4; i++) { spot[i][0] = x + (i - 1.5f) * step; spot[i][1] = y + dp(25); } }
        @Override protected void onSizeChanged(int a, int b, int c, int d) { place(); }
        @Override protected void onDraw(Canvas c) {
            hole.set(at); hole.inset(at.width() * (1 - size) / 2, at.height() * (1 - size) / 2); float round = Math.min(hole.width(), hole.height()) * 0.1f;
            around.rewind(); around.setFillType(Path.FillType.EVEN_ODD); around.addRect(0, 0, getWidth(), getHeight(), Path.Direction.CW); if (!hole.isEmpty() && !quiet) around.addRoundRect(hole, round, round, Path.Direction.CW); paint.setColor(0xff000000); c.drawPath(around, paint);
            if (!hole.isEmpty() && !quiet) { line.setStrokeWidth(dp(1.4f)); line.setColor(0x33ffffff); c.drawRoundRect(hole, round, round, line); line.setColor(0xffffffff); }
            if (quiet) { paint.setColor(0xffc7cad1); paint.setTextSize(dp(17)); paint.setTextAlign(Paint.Align.CENTER); c.drawText(I18n.cs("Turn on My phone in Pixel Suite.").toString(), getWidth() / 2f, getHeight() / 2f, paint); return; }
            for (int i = 0; i < 4; i++) button(c, i);
        }
        private void button(Canvas c, int i) {
            float x = spot[i][0], y = spot[i][1], k = 1 - 0.1f * press[i], u = dp(1) * k; paint.setColor(Math.round(34 + 44 * press[i]) << 24 | 0xffffff); c.drawCircle(x, y, 25 * u, paint); line.setStrokeWidth(2.1f * u); glyph.rewind();
            if (i == BACK) { glyph.moveTo(x + 3.5f * u, y - 7.5f * u); glyph.lineTo(x - 4 * u, y); glyph.lineTo(x + 3.5f * u, y + 7.5f * u); }
            else if (i == HOME) { glyph.moveTo(x - 8 * u, y - 0.5f * u); glyph.lineTo(x, y - 7.5f * u); glyph.lineTo(x + 8 * u, y - 0.5f * u); glyph.moveTo(x - 5.8f * u, y - 2.2f * u); glyph.lineTo(x - 5.8f * u, y + 7 * u); glyph.lineTo(x + 5.8f * u, y + 7 * u); glyph.lineTo(x + 5.8f * u, y - 2.2f * u); }
            else if (i == RECENTS) { glyph.addRoundRect(x - 7.5f * u, y - 4 * u, x + 3.5f * u, y + 8 * u, 2.6f * u, 2.6f * u, Path.Direction.CW); glyph.moveTo(x - 3.5f * u, y - 7.6f * u); glyph.lineTo(x + 4.6f * u, y - 7.6f * u); glyph.quadTo(x + 7.4f * u, y - 7.6f * u, x + 7.4f * u, y - 4.8f * u); glyph.lineTo(x + 7.4f * u, y + 4.2f * u); }
            else {
                c.save(); c.rotate(-45, x, y); glyph.addRoundRect(x - 4.1f * u, y - 7.4f * u, x + 4.1f * u, y + 7.4f * u, 2 * u, 2 * u, Path.Direction.CW); c.drawPath(glyph, line); c.restore(); glyph.rewind(); float r = 11.2f * u;
                for (int side = 0; side < 2; side++) { float a = side * 180 - 62; glyph.addArc(x - r, y - r, x + r, y + r, a, 58); double end = Math.toRadians(a + 58); float ex = x + r * (float) Math.cos(end), ey = y + r * (float) Math.sin(end), f = side == 0 ? 1 : -1; glyph.moveTo(ex - 3.4f * u, ey - 2.2f * f * u); glyph.lineTo(ex, ey + 0.8f * f * u); glyph.lineTo(ex + 3.2f * u, ey - 2.6f * f * u); }
            }
            c.drawPath(glyph, line);
        }
        private void press(final int i, float to) { ValueAnimator a = ValueAnimator.ofFloat(press[i], to); a.setDuration(to > 0 ? 90 : 220); a.addUpdateListener(v -> { press[i] = (Float) v.getAnimatedValue(); invalidate(); }); a.start(); }
        private int under(float x, float y) { for (int i = 0; i < 4; i++) if (Math.hypot(x - spot[i][0], y - spot[i][1]) < dp(32)) return i; return -1; }
        @Override public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                if (quiet || phone == null) return true; held = -1; float edge = dp(22);
                holding = e.getX() > at.left - edge && e.getX() < at.right + Math.min(edge, dp(8)) && e.getY() > at.top - edge && e.getY() < at.bottom + edge;
                if (!holding) { held = under(e.getX(), e.getY()); if (held >= 0) press(held, 1); } else requestUnbufferedDispatch(e);
            }
            if (holding) { send(e); if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) holding = false; return true; }
            if (held >= 0 && (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL)) { press(held, 0); if (a == MotionEvent.ACTION_UP && under(e.getX(), e.getY()) == held) { playSoundEffect(android.view.SoundEffectConstants.CLICK); if (held == TURN) say(CarPhoneHost.TURN, 0, null, null); else say(CarPhoneHost.BUTTON, held == BACK ? KeyEvent.KEYCODE_BACK : held == HOME ? KeyEvent.KEYCODE_HOME : KeyEvent.KEYCODE_APP_SWITCH, null, null); announceForAccessibility(names[held]); } held = -1; }
            return true;
        }
    }
}
