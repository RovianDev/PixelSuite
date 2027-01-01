package io.github.pixelsuite;

import android.content.Context;
import android.content.Intent;
import android.content.res.Resources;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewOutlineProvider;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

final class PixelScene extends View implements Choreographer.FrameCallback {
    interface Values { boolean on(String key); }
    interface Scene { void draw(Stage s); }

    private static final class Entry {
        final String key, title; final float length; final Scene scene;
        Entry(String key, String title, float length, Scene scene) { this.key = key; this.title = title; this.length = length; this.scene = scene; }
    }
    private final LinkedHashMap<String, Entry> mScenes = new LinkedHashMap<String, Entry>();
    private final ArrayList<String> mOrder = new ArrayList<String>();
    private final Values mValues;
    private final Stage mStage;
    private final float mHeight;
    private int mAt; private float mTime; private long mLast; private boolean mRunning, mPicked;
    private float mSwap = 1f; private int mFrom = -1; private float mFromTime;
    private static java.lang.ref.WeakReference<PixelScene> sShown = new java.lang.ref.WeakReference<PixelScene>(null);

        static PixelScene create(Context c, String page, Values values) {
        PixelScene v = new PixelScene(c, page, values);
        return v.mOrder.isEmpty() ? null : v;
    }

    private PixelScene(Context c, String page, Values values) {
        super(c);
        mValues = values;
        mHeight = 236;
        mStage = new Stage(c, this);
        PixelScenes.fill(this, page);
        final float r = 30 * c.getResources().getDisplayMetrics().density;
        setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r); } });
        setClipToOutline(true);
        setClickable(true);
        setContentDescription(I18n.cs("Preview"));
        sShown = new java.lang.ref.WeakReference<PixelScene>(this);
    }
    void add(String key, String title, float seconds, Scene s) { mScenes.put(key, new Entry(key, title, seconds, s)); mOrder.add(key); }

    static void live(String key) {
        CarStudio.live(key);
        if (key.startsWith(PixelKit.PREFIX + "desk_grip_")) { PixelScene now = sShown.get(); android.content.ContentResolver r = now == null ? null : now.getContext().getContentResolver(); key = r != null && !key.equals(DeskArea.GRIP_AT) && android.provider.Settings.Secure.getInt(r, DeskArea.GRIPS, 0) == 0 && android.provider.Settings.Secure.getInt(r, DeskArea.ARCS, 0) != 0 ? DeskArea.ARCS : DeskArea.GRIPS; }
        PixelScene v = sShown.get();
        if (v == null || !v.mScenes.containsKey(key)) return;
        int i = v.mOrder.indexOf(key);
        v.mPicked = true;
        if (i == v.mAt) { v.mTime = 0; } else v.go(i);
        if (!v.mRunning) { v.mTime = v.still(); v.invalidate(); }
    }

    private int next() { int i = (mAt + 1) % mOrder.size(); return mOrder.size() > 1 && (mOrder.get(i).equals(DeskArea.GRIPS) || mOrder.get(i).equals(DeskArea.ARCS)) && !mValues.on(mOrder.get(i)) ? (i + 1) % mOrder.size() : i; }
    private void go(int i) { mFrom = mAt; mFromTime = mTime; mAt = i; mTime = 0; mSwap = 0f; }
    private float still() { return mScenes.get(mOrder.get(mAt)).length * 0.62f; }

    @Override protected void onMeasure(int w, int h) {
        int width = MeasureSpec.getSize(w);
        setMeasuredDimension(width, Math.round(width * mHeight / Stage.W));
    }
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); sShown = new java.lang.ref.WeakReference<PixelScene>(this); resume(); }
    @Override protected void onDetachedFromWindow() { mRunning = false; Choreographer.getInstance().removeFrameCallback(this); super.onDetachedFromWindow(); mStage.release(); }
    @Override protected void onWindowVisibilityChanged(int v) { super.onWindowVisibilityChanged(v); if (v == VISIBLE) resume(); else { mRunning = false; } }
    private void resume() {
        if (!isAttachedToWindow() || getWindowVisibility() != VISIBLE) return;
        if (!AppMotion.enabled(getContext())) { mTime = still(); mSwap = 1; invalidate(); return; }
        if (mRunning) return;
        mRunning = true; mLast = 0; Choreographer.getInstance().postFrameCallback(this);
    }
    @Override public void doFrame(long now) {
        if (!mRunning) return;
        Choreographer.getInstance().postFrameCallback(this);
        float dt = mLast == 0 ? 0 : Math.min(0.05f, (now - mLast) / 1e9f); mLast = now;
        if (!getLocalVisibleRect(mVisible) || mVisible.height() < 40) return;
        mTime += dt;
        if (mSwap < 1) mSwap = Math.min(1, mSwap + dt / 0.42f);
        Entry e = mScenes.get(mOrder.get(mAt));
        if (mTime > e.length) {
            if (mPicked || mOrder.size() == 1) { mTime = 0; if (mPicked && ++mLoops >= 3) { mPicked = false; mLoops = 0; } }
            else go(next());
        }
        invalidate();
    }
    private int mLoops;
    private final android.graphics.Rect mVisible = new android.graphics.Rect();

    @Override public boolean performClick() { super.performClick(); mPicked = false; go(next()); return true; }

    @Override protected void onDraw(Canvas canvas) {
        float u = getWidth() / Stage.W;
        canvas.save(); canvas.scale(u, u);
        mStage.c = canvas; mStage.H = mHeight; mStage.u = u;
        if (mSwap < 1 && mFrom >= 0) {
            float p = Stage.bloom(mSwap);
            scene(mFrom, mFromTime, 1f, 1f);
            canvas.saveLayerAlpha(0, 0, Stage.W, mHeight, Math.round(255 * Math.min(1, mSwap * 2.2f)));
            float k = 0.90f + 0.10f * p;
            canvas.scale(k, k, Stage.W / 2, mHeight / 2);
            scene(mAt, mTime, p, Math.min(1, mSwap * 2.2f));
            canvas.restore();
        } else scene(mAt, mTime, 1f, 1f);
        mStage.rim(0, 0, Stage.W, mHeight, 30 * getResources().getDisplayMetrics().density / u, 0x33808088);
        canvas.restore();
    }
    private void scene(int i, float time, float p, float alpha) {
        Entry e = mScenes.get(mOrder.get(i));
        mStage.t = time; mStage.on = mValues.on(e.key); mStage.values = mValues; mStage.length = e.length;
        int save = mStage.c.save();
        try { e.scene.draw(mStage); } catch (Throwable t) { Health.problem("PixelScene", e.key, String.valueOf(t)); }
        mStage.c.restoreToCount(save);
        mStage.caption(I18n.t(e.title), mStage.on);
    }

        static final class Stage {
        static final float W = 393;
        final Context context; final View view; Canvas c; float t, H, u, length; boolean on; Values values;
        final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG), image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        final RectF r = new RectF(); final Path path = new Path();
        private final Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL), bold = Typeface.create(Typeface.DEFAULT, 700, false), light = Typeface.create(Typeface.DEFAULT, 400, false);
        private Bitmap wall, blurred; private boolean wallAsked; private int[] tint;
        private final HashMap<String, Drawable> icons = new HashMap<String, Drawable>();
                final String time, date;

        Stage(Context context, View view) {
            this.context = context; this.view = view; Locale l = context.getResources().getConfiguration().getLocales().get(0);
            time = new SimpleDateFormat(android.text.format.DateFormat.is24HourFormat(context) ? "H:mm" : "h:mm", l).format(new Date()); date = new SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(l, "EEEMMMd"), l).format(new Date());
        }
        Bitmap wall() { return wall; }
                void icon(String app, float x, float y, float size) { icon(app, x, y, size, 1); }
        void icon(String app, float x, float y, float size, float a) {
            if (a <= 0) return;
            if (!icons.containsKey(app)) { Drawable d = null; try { d = small(app); } catch (Throwable ignored) { } icons.put(app, d); }
            Drawable d = icons.get(app); if (d == null) return;
            c.save(); c.translate(x - size / 2, y - size / 2); c.scale(size / 168f, size / 168f); d.setBounds(0, 0, 168, 168); d.setAlpha(Math.round(255 * Math.min(1, a))); d.draw(c); c.restore();
        }
                private static final Keep<String, Bitmap> SMALL = new Keep<String, Bitmap>(48);
        private Drawable small(String app) throws Exception {
            Bitmap b; synchronized (SMALL) { b = SMALL.get(app); }
            if (b == null) {
                Drawable d = context.getPackageManager().getApplicationIcon(app).mutate(); b = Bitmap.createBitmap(168, 168, Bitmap.Config.ARGB_8888); d.setBounds(0, 0, 168, 168); d.draw(new Canvas(b));
                synchronized (SMALL) { SMALL.put(app, b); }
            }
            Drawable out = new android.graphics.drawable.BitmapDrawable(context.getResources(), b); out.setFilterBitmap(true); return out;
        }
        private static Bitmap sWall, sSoft; private static int sStamp;
        static void forget() { synchronized (SMALL) { SMALL.clear(); sWall = sSoft = null; } }
        void release() { wall = null; blurred = null; wallAsked = false; tint = null; icons.clear(); }
                static float bloom(float x) { if (x <= 0) return 0; if (x >= 1) return 1; double d = Math.exp(-6.2 * x); return (float) (1 - d * (Math.cos(7.4 * x) + 0.55 * Math.sin(7.4 * x))) ; }
        float in(float at) { return in(at, 0.55f); }
        float in(float at, float seconds) { return bloom((t - at) / seconds); }
        float out(float at) { return 1 - in(at); }
                float during(float from, float to) { return Math.max(0, in(from) - in(to)); }
        float smooth(float from, float to) { float x = Math.max(0, Math.min(1, (t - from) / (to - from))); return x * x * (3 - 2 * x); }
        static float mix(float a, float b, float p) { return a + (b - a) * p; }
        static int alpha(int color, float a) { return (color & 0xFFFFFF) | (Math.round((color >>> 24) * Math.max(0, Math.min(1, a))) << 24); }
        void wallpaper(float dim) {
            if (!wallAsked) { wallAsked = true; final int h = Math.round(H); loadWall(h); }
            if (wall != null) { image.setAlpha(255); r.set(0, 0, W, H); c.drawBitmap(wall, null, r, image); }
            else { if (tint == null) tint = OwnWall.colors(context); fill.setShader(new LinearGradient(0, 0, W, H, tint[0], tint[1], Shader.TileMode.CLAMP)); c.drawRect(0, 0, W, H, fill); fill.setShader(null); }
            if (dim > 0) { fill.setColor(alpha(0xFF000000, dim)); c.drawRect(0, 0, W, H, fill); }
        }
                void glass(float amount) {
            if (blurred != null) { image.setAlpha(Math.round(255 * Math.min(1, amount))); r.set(0, 0, W, H); c.drawBitmap(blurred, null, r, image); image.setAlpha(255); }
            fill.setColor(alpha(0xFF101114, 0.55f * Math.min(1, amount))); c.drawRect(0, 0, W, H, fill);
        }
        private void loadWall(final int h) {
            final int stamp = OwnWall.stamp(context);
            synchronized (SMALL) {
                if (stamp != sStamp) { sStamp = stamp; sWall = sSoft = null; }
                if (sWall != null && sWall.getHeight() == h * 2) { wall = sWall; blurred = sSoft; return; }
            }
            new Thread(new Runnable() { @Override public void run() {
                try {
                    float phone = W * 2 * context.getResources().getDisplayMetrics().heightPixels / context.getResources().getDisplayMetrics().widthPixels;
                    final Bitmap sharp = OwnWall.picture(context, false, Math.round(W * 2), h * 2, phone); if (sharp == null) return;
                    final Bitmap small = Bitmap.createScaledBitmap(sharp, 24, Math.max(4, 24 * h / (int) W), true), soft = Bitmap.createScaledBitmap(small, 196, 196 * h / (int) W, true);
                    synchronized (SMALL) { if (stamp == sStamp) { sWall = sharp; sSoft = soft; } }
                    view.post(new Runnable() { @Override public void run() { wall = sharp; blurred = soft; view.invalidate(); } });
                } catch (Throwable t) { Health.caught(t); }
            } }, "Pixel Suite preview").start();
        }
                void system(String names, float x, float y, float size, int color) {
            Drawable d = find(names); if (d == null) return;
            draw(d, x, y, size, color);
        }
        boolean has(String names) { return find(names) != null; }
        private Drawable find(String names) {
            if (icons.containsKey(names)) return icons.get(names);
            Drawable d = null;
            for (String n : names.split("\\|")) if (d == null) try {
                int id = context.getResources().getIdentifier("ic_ps_x_" + n, "drawable", context.getPackageName()); if (id != 0) d = context.getResources().getDrawable(id, context.getTheme()).mutate();
            } catch (Throwable ignored) { }
            icons.put(names, d);
            return d;
        }
        private void draw(Drawable d, float x, float y, float size, int color) {
            float w = d.getIntrinsicWidth(), h = d.getIntrinsicHeight(); if (w <= 0 || h <= 0) { w = h = 1; }
            float k = size / h;
            c.save(); c.translate(x - w * k / 2, y - size / 2); c.scale(k, k);
            d.setBounds(0, 0, Math.round(w), Math.round(h));
            if (color != 0) { d.setTint(0xFF000000 | color); d.setAlpha(color >>> 24); }
            d.draw(c); c.restore();
        }
        float width(String names, float size) { Drawable d = find(names); return d == null || d.getIntrinsicHeight() <= 0 ? size : size * d.getIntrinsicWidth() / d.getIntrinsicHeight(); }

        private String[] apps;
                void app(int i, float x, float y, float size, float a) {
            if (apps == null) apps = own();
            Drawable d = icons.get("app" + i);
            if (d == null && !icons.containsKey("app" + i)) {
                try { d = small(apps[i % apps.length]); } catch (Throwable t) { d = null; }
                icons.put("app" + i, d);
            }
            if (d == null || a <= 0) return;
            c.save(); c.translate(x - size / 2, y - size / 2); c.scale(size / 168f, size / 168f);
            d.setBounds(0, 0, 168, 168); d.setAlpha(Math.round(255 * Math.min(1, a))); d.draw(c); c.restore();
        }
        private final HashMap<Integer, String> names = new HashMap<Integer, String>();
        String appName(int i) {
            String n = names.get(i); if (n != null) return n; if (apps == null) apps = own();
            try { n = String.valueOf(context.getPackageManager().getApplicationLabel(context.getPackageManager().getApplicationInfo(apps[i % apps.length], 0))); } catch (Throwable t) { n = ""; }
            names.put(i, n); return n;
        }
        private String[] own() {
            Intent[] ask = {new Intent(Intent.ACTION_DIAL), new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")), new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
                    new Intent("android.media.action.STILL_IMAGE_CAMERA"), new Intent(Intent.ACTION_VIEW).setType("image/*"), null, null, new Intent(android.provider.Settings.ACTION_SETTINGS)};
            String[] fallback = {"com.google.android.dialer", "com.google.android.apps.messaging", "com.android.chrome", "com.android.camera", "com.google.android.apps.photos", "com.google.android.youtube", "com.android.vending", "com.android.settings"};
            String[] found = new String[ask.length];
            for (int i = 0; i < ask.length; i++) {
                String p = null;
                if (ask[i] != null) try { p = context.getPackageManager().resolveActivity(ask[i], 0x10000).activityInfo.packageName; } catch (Throwable ignored) { }
                found[i] = p == null || "android".equals(p) || p.contains("resolver") ? fallback[i] : p;
            }
            return found;
        }
        void box(float x, float y, float w, float h, float radius, int color) { fill.setColor(color); r.set(x, y, x + w, y + h); c.drawRoundRect(r, radius, radius, fill); }
        void rim(float x, float y, float w, float h, float radius, int color) { fill.setStyle(Paint.Style.STROKE); fill.setStrokeWidth(1); fill.setColor(color); r.set(x + .5f, y + .5f, x + w - .5f, y + h - .5f); c.drawRoundRect(r, radius, radius, fill); fill.setStyle(Paint.Style.FILL); }
        void dot(float x, float y, float radius, int color) { fill.setColor(color); c.drawCircle(x, y, radius, fill); }
        void ring(float x, float y, float radius, float width, int color) { fill.setStyle(Paint.Style.STROKE); fill.setStrokeWidth(width); fill.setColor(color); c.drawCircle(x, y, radius, fill); fill.setStyle(Paint.Style.FILL); }
                void write(String s, float x, float y, float size, int color, int weight, int align) {
            s = I18n.t(s);
            text.setTypeface(weight >= 700 ? bold : weight >= 500 ? medium : light); text.setTextSize(size); text.setColor(color);
            text.setTextAlign(align == 0 ? Paint.Align.LEFT : align == 1 ? Paint.Align.CENTER : Paint.Align.RIGHT);
            c.drawText(s, x, y - (text.ascent() + text.descent()) / 2, text);
        }
        float measure(String s, float size, int weight) { text.setTypeface(weight >= 700 ? bold : weight >= 500 ? medium : light); text.setTextSize(size); return text.measureText(s); }
                void tap(float x, float y, float at) {
            float d = t - at; if (d < -0.25f || d > 0.6f) return;
            float show = d < 0 ? 1 + d / 0.25f : 1 - Math.max(0, d - 0.15f) / 0.45f;
            dot(x, y, 15 - (d > 0 && d < 0.14f ? 3 : 0), alpha(0x99FFFFFF, show));
            if (d > 0) ring(x, y, 15 + 34 * (float) Math.sqrt(Math.min(1, d / 0.6f)), 2, alpha(0xCCFFFFFF, 1 - d / 0.6f));
        }
        void finger(float x, float y, float a) { dot(x, y, 15, alpha(0x99FFFFFF, a)); ring(x, y, 15, 1.2f, alpha(0xCCFFFFFF, a)); }
                void toast(String s, float y, float p) {
            if (p <= 0.01f) return;
            float w = measure(s, 13.5f, 400) + 40, k = 0.7f + 0.3f * p;
            c.save(); c.scale(k, k, W / 2, y); box(W / 2 - w / 2, y - 21, w, 42, 21, alpha(0xF2333338, p)); write(s, W / 2, y, 13.5f, alpha(0xFFFFFFFF, p), 400, 1); c.restore();
        }
                void card(float x, float y, float w, float h, int app, String title, String line, float a) {
            if (a <= 0.01f) return;
            box(x, y, w, h, 22, alpha(0xD92A2B30, a)); rim(x, y, w, h, 22, alpha(0x26FFFFFF, a));
            app(app, x + 32, y + h / 2, 36, a);
            write(title, x + 60, y + h / 2 - 10, 14.5f, alpha(0xFFFFFFFF, a), 500, 0); write(line, x + 60, y + h / 2 + 10, 13, alpha(0xB3FFFFFF, a), 400, 0);
        }
                void statusBar(float y, float a, boolean clock, float[] spotX, String spot) {
            int white = alpha(0xFFFFFFFF, a); if (clock) write(time, 34, y, 15, white, 600, 0);
            float x = W - 30; box(x - 25, y - 6.5f, 23, 13, 4.4f, alpha(0x73FFFFFF, a)); c.save(); c.clipRect(x - 25, y - 7, x - 25 + 23 * 0.72f, y + 7); box(x - 25, y - 6.5f, 23, 13, 4.4f, white); c.restore(); box(x - 1.3f, y - 2.4f, 1.8f, 4.8f, 0.9f, alpha(0x73FFFFFF, a)); write("72", x - 13.6f, y, 10.4f, alpha(0xFF101114, a), 700, 1); x -= 31;
            for (String[] i : ICONS) {
                String key = PixelKit.PREFIX + i[0]; boolean daily = i[0].equals("icon_wifi") || i[0].equals("icon_mobile"); if (!key.equals(playing) && !daily) continue;
                float p = live(key, 1); if (p <= 0.02f) { if (key.equals(spot)) spotX[0] = x; continue; }
                float w = 14.5f; c.save(); c.scale(p, p, x - w / 2, y); if (i[0].equals("icon_mobile")) bars(x - 0.5f, y, alpha(white, p), 3); else system(i[1], x - w / 2, y, 15, alpha(white, p)); c.restore();
                if (key.equals(spot)) spotX[0] = x - w / 2; x -= (w + 4) * p;
            }
        }
        private static boolean spot(String key, String wanted) { return key.equals(wanted); }
                float live(String key, float shown) { boolean hide = values.on(key); return key.equals(playing) ? (hide ? shown * Math.max(0, 1 - in(1.3f)) : shown) : hide ? 0 : shown; }
        String playing;
        private String operator; String operator() { if (operator == null) { try { operator = ((android.telephony.TelephonyManager) context.getSystemService(Context.TELEPHONY_SERVICE)).getNetworkOperatorName(); } catch (Throwable t) { Health.caught(t); } if (operator == null || operator.isEmpty()) operator = "Pixel"; } return operator; }
                int tone(String key) { int n = number(key, 1), c = ColorNames.color(n); return c == 0 ? ColorNames.COLORS[1] : c; }
                int number(String key, int fallback) {
            long now = android.os.SystemClock.uptimeMillis();
            if (!key.equals(numberKey) || now - numberAt > 400) { numberKey = key; numberAt = now; try { String v = android.provider.Settings.Secure.getString(context.getContentResolver(), key); number = v == null || v.isEmpty() ? 0 : v.startsWith("#") ? ColorNames.parse(v) : Integer.parseInt(v); } catch (Throwable t) { number = 0; } }
            return number == 0 ? fallback : number;
        }
        private String numberKey; private long numberAt; private int number;
        void bars(float x, float y, int color, int full) { for (int i = 0; i < 4; i++) { float h = 4 + i * 2.7f; box(x - 15 + i * 3.9f, y + 6 - h, 2.8f, h, 1.2f, i < full ? color : alpha(color, .35f)); } }
        void bolt(float x, float y, float h, int color) { path.reset(); float k = h / 12; path.moveTo(x + 1.6f * k, y - 6 * k); path.lineTo(x - 4 * k, y + 1 * k); path.lineTo(x - .4f * k, y + 1 * k); path.lineTo(x - 1.4f * k, y + 6 * k); path.lineTo(x + 4 * k, y - 1.4f * k); path.lineTo(x + .4f * k, y - 1.4f * k); path.close(); fill.setColor(color); c.drawPath(path, fill); }
        static final String[][] ICONS = {{"icon_mobile", ""}, {"icon_wifi", "icon_wifi"}, {"icon_bluetooth", "icon_bluetooth"}, {"icon_airplane", "icon_airplane"}, {"icon_vpn", "icon_vpn"}, {"icon_hotspot", "icon_hotspot"}, {"icon_zen", "icon_zen"}, {"icon_volume", "icon_volume"}, {"icon_saver", "icon_saver"}, {"icon_headset", "icon_headset"}, {"icon_display", "icon_devices"}, {"icon_work", "icon_work"}};
        void caption(String title, boolean on) {
            float w = measure(title, 13, 500) + 46;
            box(W / 2 - w / 2, H - 38, w, 27, 13.5f, 0xB3141416); rim(W / 2 - w / 2, H - 38, w, 27, 13.5f, 0x1FFFFFFF);
            dot(W / 2 - w / 2 + 16, H - 24.5f, 4, on ? 0xFF4C8DF6 : 0xFF77777C);
            write(title, W / 2 + 8, H - 24.5f, 13, 0xFFFFFFFF, 500, 1);
        }
    }
}
