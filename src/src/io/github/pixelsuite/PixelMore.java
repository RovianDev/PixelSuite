package io.github.pixelsuite;

import android.animation.ValueAnimator;
import android.app.Notification;
import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.view.ViewOutlineProvider;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

final class PixelMore {
    private PixelMore() {}
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static String id(String name) { return PixelKit.HEALTH + name; }

    static final String LINE = PixelKit.PREFIX + "line_size", COLOR = PixelKit.PREFIX + "line_color";
    private static final String HANDLE = "com.android.launcher3.taskbar.StashedHandleView";
    static void line(PixelKit.Kit k) {
        k.field(HANDLE, "mStashedHandleLightColor"); k.field(HANDLE, "mStashedHandleDarkColor"); k.field(HANDLE, "mIsRegionDark"); k.field(HANDLE, "mColorChangeAnim");
        k.after(HANDLE, "updateHandleColor", 2, new PixelKit.Call() { @Override public void run(Xp.Param p) { color((View) p.thisObject); } });
        if (k.place) MAIN.post(LINE_CHANGED);
    }
    static final Runnable LINE_CHANGED = new Guarded() { @Override void go() { attached(NavButtons.handle()); } };
    static void attached(final View h) {
        if (h == null) return;
        ViewOutlineProvider now = h.getOutlineProvider();
        if (PixelKit.value(LINE) != 0 && !(now instanceof Shape)) h.setOutlineProvider(new Shape(now));
        else if (PixelKit.value(LINE) == 0 && now instanceof Shape) h.setOutlineProvider(((Shape) now).was);
        h.invalidateOutline(); color(h);
    }
    private static boolean sColored;
    private static void color(View h) {
        int want = PixelKit.value(COLOR); if (want == 0 && !sColored || NavButtons.lineHidden) return;
        sColored = want != 0; Object anim = Xp.getObjectField(h, "mColorChangeAnim"); if (anim instanceof android.animation.Animator) ((android.animation.Animator) anim).cancel();
        Object dark = Xp.getObjectField(h, "mIsRegionDark"); h.setBackgroundColor(want != 0 ? ColorNames.color(want) : ((Number) Xp.getObjectField(h, Boolean.FALSE.equals(dark) ? "mStashedHandleDarkColor" : "mStashedHandleLightColor")).intValue());
    }
    private static final class Shape extends ViewOutlineProvider {
        final ViewOutlineProvider was; Shape(ViewOutlineProvider was) { this.was = was; }
        @Override public void getOutline(View v, Outline o) {
            was.getOutline(v, o); int how = PixelKit.value(LINE); Rect r = new Rect(); if (how == 0 || !o.getRect(r) || r.isEmpty()) return;
            float w = how == 1 ? 0.62f : how == 2 ? 1.4f : 1f, h = how == 3 ? 0.5f : how == 4 ? 1.7f : 1f; int x = Math.round(r.width() * w / 2f), tall = Math.max(2, Math.round(r.height() * h)), top = Math.round(r.exactCenterY() - tall / 2f);
            o.setRoundRect(r.centerX() - x, top, r.centerX() + x, top + tall, tall / 2f);
        }
    }

    private static final String BRIGHT = "com.android.systemui.brightness.ui.compose.BrightnessSliderKt", VOLUME = "com.android.systemui.volume.ui.compose.slider.SliderKt";
    private static Method sWith, sState; private static Class<?> sFn; private static Object sUnit;
    static void sliders(PixelKit.Kit k) throws Throwable {
        Method with = k.methods(k.cls("androidx.compose.ui.draw.DrawModifierKt"), "drawWithContent", 2).get(0); Class<?> fn = k.cls("kotlin.jvm.functions.Function1"); Object unit = PixelBar.field(k.cls("kotlin.Unit"), "INSTANCE").get(null);
        Method state = null; for (Class<?> c = k.cls("androidx.compose.runtime.SnapshotStateKt|androidx.compose.runtime.SnapshotStateKt__SnapshotStateKt"); c != null && state == null; c = c.getSuperclass()) for (Method m : c.getDeclaredMethods()) if (m.getName().equals("mutableStateOf$default") && m.getParameterTypes().length == 4) state = m; if (state == null) throw new IllegalStateException("mutableStateOf is gone"); state.setAccessible(true);
        k.field("androidx.compose.ui.graphics.AndroidCanvas", "internalCanvas"); if (k.place) { sState = state; with.setAccessible(true); sWith = with; sFn = fn; sUnit = unit; }
        k.open(BRIGHT, "BrightnessSlider"); k.open("com.android.systemui.volume.dialog.sliders.ui.VolumeDialogSliderViewBinderKt", "VolumeDialogSlider");
        k.before(BRIGHT, "BrightnessSliderContent", -1, new PixelKit.Call() { @Override public void run(Xp.Param p) throws Throwable { percent(p, 0, 2, 3, false); } });
        k.before(VOLUME, "Slider", 20, new PixelKit.Call() { @Override public void run(Xp.Param p) throws Throwable { percent(p, 0, 1, 6, true); } });
        if (k.place) MAIN.post(PixelBar.REDRAW);
    }
    private static void percent(Xp.Param p, int value, int range, int modifier, boolean up) throws Throwable {
        if (p.args[modifier] == null || PixelKit.value(PixelKit.PREFIX + "slider_pct") == 0) return;
        float from = ((Number) Xp.callMethod(p.args[range], "getStart")).floatValue(), to = ((Number) Xp.callMethod(p.args[range], "getEndInclusive")).floatValue(), now = (Float) p.args[value];
        if (to <= from) return; float part = Math.max(0, Math.min(1, (now - from) / (to - from))); Object who = null;
        for (Object a : p.args) if (a != null && a.getClass().getName().endsWith("MutableInteractionSourceImpl")) who = a; Glide g;
        if (who != null) synchronized (sGlides) { g = sGlides.get(who); if (g == null) sGlides.put(who, g = new Glide(up)); }
        else { String name = String.valueOf(up); for (Object a : p.args) if (a != null) { String n = a.getClass().getName(); if (n.endsWith("AccessibilityParams")) try { name += Xp.getObjectField(a, "contentDescription"); } catch (Throwable other) { name += "?"; } else if (n.endsWith("ComposerImpl") || n.endsWith("GapComposer")) try { name += System.identityHashCode(a) + ":" + Xp.callMethod(a, "getCompositeKeyHashCode"); } catch (Throwable older) { name += System.identityHashCode(a); } } synchronized (sNamed) { g = sNamed.get(name); if (g == null) sNamed.put(name, g = new Glide(up)); } }
        p.args[modifier] = sWith.invoke(null, p.args[modifier], draw(part, g));
    }
    private static final Map<Object, Glide> sGlides = new WeakHashMap<Object, Glide>(); private static final java.util.LinkedHashMap<String, Glide> sNamed = new java.util.LinkedHashMap<String, Glide>(16, 0.75f, true) { @Override protected boolean removeEldestEntry(Map.Entry<String, Glide> e) { return size() > 24; } };

    private static final class Wheel {
        private final android.util.SparseIntArray faces = new android.util.SparseIntArray(); private final float k; private int to; float p, v;
        Wheel(float k) { this.k = k; faces.put(0, 0); }
        void set(int digit) { faces.clear(); faces.put(0, digit); to = 0; p = v = 0; }
        void roll(int digit, boolean more) {
            if (faces.get(to, -1) == digit) return; for (int near = (int) Math.floor(p); near <= (int) Math.ceil(p); near++) if (faces.get(near, -1) == digit) { to = near; return; }
            int next = more ? (int) Math.ceil(p - 0.08f) + 1 : (int) Math.floor(p + 0.08f) - 1; faces.put(next, digit); to = next;
            for (int i = faces.size() - 1; i >= 0; i--) if (Math.abs(faces.keyAt(i) - p) > 4) faces.removeAt(i);
        }
        void step(float dt) { v += (k * (to - p) - 2 * (float) Math.sqrt(k) * v) * dt; p += v * dt; }
        boolean still() { return Math.abs(to - p) < 0.003f && Math.abs(v) < 0.03f; }
        void rest() { if (to != 0) set(faces.get(to, 0)); }
        int face(int at) { return faces.get(at, -1); }
    }

    private static final class Glide implements android.view.Choreographer.FrameCallback {
        final boolean volume; boolean up; private final Object state; private float tick; private boolean first = true, running; private long last; int side = -1;
        float aim; private int goal; private long taken, moved, late, second; private int turns; private static final long EVERY = 250, STOPS = 80;  final Wheel[] wheels = {new Wheel(110), new Wheel(130), new Wheel(150)}; final float[] hop = new float[4], hopSpeed = new float[4], room = new float[2], roomSpeed = new float[2];
        Glide(boolean up) throws Throwable { this.up = volume = up; state = sState.invoke(null, 0f, null, 2, null); }
        void watch() { Xp.callMethod(state, "getValue"); }
        void to(float value, int next) {
            if (Math.round(value) != Math.round(aim)) moved = System.nanoTime() / 1000000; aim = value; side = next; if (first || !ValueAnimator.areAnimatorsEnabled()) { first = false; settle(); return; }
            if (!running && !still()) { running = true; last = 0; android.view.Choreographer.getInstance().postFrameCallback(this); }
        }
        private float room(int i) { return goal >= (i == 0 ? 100 : 10) ? 1 : 0; }
        private static int digit(int of, int i) { return of / (i == 0 ? 100 : i == 1 ? 10 : 1) % 10; }
        private void take(long now) {
            int next = Math.round(aim); long since = now - taken; if (next == goal || since < 110 || since < EVERY && now - moved < STOPS) return;
            boolean more = next > goal; goal = next; taken = now; late = 0; if (now - second > 1000) { second = now; turns = 0; } if (++turns == 11) Health.problem(id("slider_pct"), "Pace", "the number changes more than 10 times a second");
            for (int i = 0; i < 3; i++) { boolean seen = i == 2 || room(i) > 0; if (seen && i < 2 && room[i] < 0.05f) wheels[i].set(digit(goal, i)); else if (seen) wheels[i].roll(digit(goal, i), more); }
        }
        private void settle() { goal = Math.round(aim); for (int i = 0; i < 3; i++) if (i == 2 || room(i) > 0) wheels[i].set(digit(goal, i)); for (int i = 0; i < 4; i++) { hop[i] = side; hopSpeed[i] = 0; } for (int i = 0; i < 2; i++) { room[i] = room(i); roomSpeed[i] = 0; } }
        private boolean still() { if (goal != Math.round(aim)) return false; for (Wheel w : wheels) if (!w.still()) return false; for (int i = 0; i < 4; i++) if (Math.abs(hop[i] - side) > 0.001f || Math.abs(hopSpeed[i]) > 0.01f) return false; for (int i = 0; i < 2; i++) if (Math.abs(room[i] - room(i)) > 0.002f || Math.abs(roomSpeed[i]) > 0.02f) return false; return true; }
        @Override public void doFrame(long now) {
            float dt = last == 0 ? 1 / 120f : Math.min(0.034f, (now - last) / 1e9f) / 4; if (last == 0) dt /= 4; last = now; long ms = now / 1000000; take(ms); if (goal == Math.round(aim)) late = 0; else if (late == 0) late = ms; else if (ms - late > 900) { late = ms; Health.problem(id("slider_pct"), "Behind", "the number stays at " + goal + " while the slider is at " + Math.round(aim)); }
            for (int s = 0; s < 4; s++) {
                for (Wheel w : wheels) w.step(dt);

                for (int i = 0; i < 4; i++) { float k = 190 - 34 * (up ? i : side == 1 ? 3 - i : i); hopSpeed[i] += (k * (side - hop[i]) - 1.62f * (float) Math.sqrt(k) * hopSpeed[i]) * dt; hop[i] += hopSpeed[i] * dt; }
                for (int i = 0; i < 2; i++) { roomSpeed[i] += (170 * (room(i) - room[i]) - 26 * roomSpeed[i]) * dt; room[i] += roomSpeed[i] * dt; }
            }
            for (Wheel w : wheels) if (w.still()) w.rest(); if (still()) { for (int i = 0; i < 3; i++) if ((i == 2 || room(i) > 0) && wheels[i].face(0) != digit(goal, i)) Health.problem(id("slider_pct"), "Digits", "digit " + i + " of " + goal + " rolled to " + wheels[i].face(0)); settle(); running = false; } else android.view.Choreographer.getInstance().postFrameCallback(this);
            try { Xp.callMethod(state, "setValue", ++tick); } catch (Throwable t) { running = false; android.view.Choreographer.getInstance().removeFrameCallback(this); Health.problem(id("slider_pct"), "Move", String.valueOf(t)); }
        }
    }
    private static final Paint sText = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static int blend(int a, int b, float t) { return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * t), Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * t), Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t)); }
    private static Object draw(final float part, final Glide g) {
        return Proxy.newProxyInstance(sFn.getClassLoader(), new Class<?>[]{sFn}, new InvocationHandler() { @Override public Object invoke(Object proxy, Method m, Object[] a) {
            if (m.getDeclaringClass() == Object.class) return m.getName().equals("equals") ? (Object) (proxy == a[0]) : m.getName().equals("hashCode") ? (Object) System.identityHashCode(proxy) : "PixelMore" + part;
            Xp.callMethod(a[0], "drawContent");
            try {
                if (PixelKit.value(PixelKit.PREFIX + "slider_pct") == 0) return sUnit;
                Object context = Xp.callMethod(a[0], "getDrawContext"); Canvas c = (Canvas) Xp.getObjectField(Xp.callMethod(context, "getCanvas"), "internalCanvas"); long size = (Long) Xp.callMethod(context, "getSize-NH-jbRc"); float w = Float.intBitsToFloat((int) (size >> 32)), h = Float.intBitsToFloat((int) size);
                g.up = h > w;
                boolean night = (PixelKit.sContext.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES, rtl = !g.up && "Rtl".equals(String.valueOf(Xp.callMethod(a[0], "getLayoutDirection")));
                float d = PixelKit.sContext.getResources().getDisplayMetrics().density;
                sText.setTypeface(Typeface.create("google-sans-text", Typeface.BOLD)); sText.setFontFeatureSettings("tnum"); sText.setTextAlign(Paint.Align.CENTER); sText.setTextSize((g.up ? 11.5f : g.volume ? 13f : 14f) * d);
                float digit = sText.measureText("0"), sign = sText.measureText("%"), tall = sText.descent() - sText.ascent(), full = part * 100, shown = Math.round(full), wide = digit * (shown >= 100 ? 3 : shown >= 10 ? 2 : 1) + sign, in, out, thumb; int side = g.side;
                if (g.up) { thumb = h * (1 - part); in = h - 52 * d; out = Math.max(tall, thumb - 52 * d); side = side == 1 ? thumb < in - tall / 2 - 16 * d ? 0 : 1 : thumb < in - tall / 2 - 10 * d ? 0 : 1; }
                else { thumb = w * part; in = 14 * d + wide / 2; out = thumb + 14 * d + wide / 2; side = side == 1 ? thumb > in + wide / 2 + 18 * d ? 0 : 1 : thumb > in + wide / 2 + 12 * d ? 0 : 1; }
                g.watch(); g.to(shown, side);
                int tint = ColorNames.color(PixelKit.value(g.volume ? PixelExtra.VOLUME : PixelExtra.TINT)), filled = tint != 0 ? ColorNames.on(tint) : night ? 0xff1d1b20 : 0xffffffff, empty = night ? 0xffe6e1e9 : 0xff1d1b20;
                float a0 = Math.max(0, Math.min(1, g.room[0])), a1 = Math.max(0, Math.min(1, g.room[1])), now = digit * (1 + a0 + a1) + sign, at = -now / 2, line = tall * 0.92f, base = -(sText.ascent() + sText.descent()) / 2f; if (!g.up) { in += (now - wide) / 2; out += (now - wide) / 2; }
                for (int i = 0; i < 4; i++) {
                    float space = i == 0 ? a0 : i == 1 ? a1 : 1, cell = (i == 3 ? sign : digit) * space, along = in + (out - in) * g.hop[i], x, y, past; if (space < 0.01f) continue;
                    if (g.up) { x = w / 2f + at + cell / 2; y = along; past = thumb - y; } else { x = (rtl ? w - along : along) + at + cell / 2; y = h / 2f; past = rtl ? w - thumb - x : x - thumb; } at += cell;
                    float over = Math.min(1, Math.abs(past) / (13 * d)), grow = 0.72f + 0.28f * over; sText.setColor(blend(filled, empty, Math.max(0, Math.min(1, 0.5f + past / (12 * d))))); float solid = 255 * space * (0.25f + 0.75f * over);
                    c.save(); c.scale(grow * (0.6f + 0.4f * space), grow * (0.6f + 0.4f * space), x, y);
                    if (i == 3) { sText.setAlpha(Math.round(solid)); c.drawText("%", x, y + base, sText); }
                    else { float p = g.wheels[i].p, low = (float) Math.floor(p + 0.0005f), f = Math.max(0, p - low); for (int s = 0; s < 2; s++) { float off = s - f, seen = 1 - Math.min(1, Math.abs(off)); int face = g.wheels[i].face((int) low + s); if (seen < 0.02f || face < 0) continue; sText.setAlpha(Math.round(solid * (float) Math.pow(seen, 1.35))); c.drawText(String.valueOf(face), x, y + base + off * line, sText); } }
                    c.restore();
                }
            } catch (Throwable t) { Health.problem(id("slider_pct"), "Draw", String.valueOf(t)); }
            return sUnit;
        } });
    }

    static final String TILES = "com.android.systemui.qs.panels.ui.compose.infinitegrid.TileDefaults";
    static void shape(PixelKit.Kit k) {
        k.after(TILES, "tileRadius-ccRj1GA", 3, new PixelKit.Call() { @Override public void run(Xp.Param p) { int how = PixelKit.value(PixelKit.PREFIX + "tile_shape"); p.setResult(how == 1 ? 20f : how == 2 ? 10f : 100f); } });
        k.open(TILES, "animateTileShapeAsState");
    }

    private static final String MEDIA = "com.android.systemui.media.remedia.ui.compose.MediaKt";
    static void wave(PixelKit.Kit k) {
        for (Method m : k.methods(k.cls(MEDIA), "SeekBarTrack-XTfNENU", 10)) if (m.getParameterTypes()[1] != boolean.class || m.getParameterTypes()[9] != int.class) throw new IllegalStateException("SeekBarTrack changed");
        k.before(MEDIA, "SeekBarTrack-XTfNENU", 10, new PixelKit.Call() { @Override public void run(Xp.Param p) { p.args[1] = false; p.args[9] = (Integer) p.args[9] & ~0x70; } });
    }
    static void output(PixelKit.Kit k) {
        k.field("com.android.systemui.media.remedia.ui.viewmodel.MediaDeviceChipViewModel", "text");
        k.before(MEDIA, "DeviceChip", 5, new PixelKit.Call() { @Override public void run(Xp.Param p) { if (p.args[0] != null) Xp.setObjectField(p.args[0], "text", null); p.args[4] = (Integer) p.args[4] & ~0xe; } });
    }

    private static final Map<Object, Object[]> sSignals = Collections.synchronizedMap(new WeakHashMap<Object, Object[]>());
    static final String SIGNAL = "com.android.systemui.statusbar.pipeline.mobile.ui.compose.MobileIconKt";
    static void signal(PixelKit.Kit k, final boolean roam) throws Throwable {
        final String state = "com.android.systemui.statusbar.pipeline.mobile.ui.viewmodel.MobileIconStateImpl", part = roam ? "roaming$delegate" : "networkTypeIcon$delegate"; k.field(state, part);
        k.open(SIGNAL + "$$ExternalSyntheticLambda0", "invoke"); k.open(SIGNAL + "$$ExternalSyntheticLambda4", "invoke");
        for (Method m : k.methods(k.cls(SIGNAL), "MobileIcon", 4)) if (m.getParameterTypes()[1].getName().endsWith("CellularTypeIconModel")) k.on(m, new PixelKit.Call() { @Override public void run(Xp.Param p) throws Throwable {
            Object own = p.args[0]; if (own == null) return; Object[] made = sSignals.get(own); if (made == null) { for (Object[] m : new ArrayList<Object[]>(sSignals.values())) if (m[0] == own || m[1] == own || m[2] == own) return; sSignals.put(own, made = new Object[3]); }
            boolean label = PixelKit.value(PixelKit.PREFIX + "sig_label") != 0, roaming = PixelKit.value(PixelKit.PREFIX + "sig_roam") != 0; int at = label && roaming ? 2 : roaming ? 1 : 0;
            if (made[at] == null) { Object n = PixelBar.copy(own); if (label) empty(n, "networkTypeIcon$delegate", null); if (roaming) empty(n, "roaming$delegate", Boolean.FALSE); made[at] = n; }
            p.args[0] = made[at];
        } }, null);
    }
    private static void empty(Object state, String part, Object value) throws Throwable {
        Object box = PixelBar.copy(Xp.getObjectField(state, part)); Xp.setObjectField(box, "$internalState", PixelBar.state(value)); Xp.setObjectField(state, part, box);
    }

    static final String LOCKBAR = "com.android.systemui.keyguard.ui.composable.elements.StatusBarElementProvider";
    static void lockBar(PixelKit.Kit k) {
        final Method alpha = k.methods(k.cls("androidx.compose.ui.draw.AlphaKt"), "alpha", 2).get(0); alpha.setAccessible(true); k.open(LOCKBAR + "$StatusBarElement", "LockscreenElement");
        k.before(LOCKBAR, "StatusBar", 6, new PixelKit.Call() { @Override public void run(Xp.Param p) throws Throwable { if (p.args[3] != null) p.args[3] = alpha.invoke(null, p.args[3], 0f); } });
    }
    static void hint(PixelKit.Kit k) {
        k.before("com.android.systemui.statusbar.KeyguardIndicationController", "showActionToUnlock", 0, new PixelKit.Call() { @Override public void run(Xp.Param p) { if (!Boolean.TRUE.equals(Xp.callMethod(Xp.getObjectField(p.thisObject, "mStatusBarKeyguardViewManager"), "isBouncerShowing"))) p.setResult(null); } });
        k.before("com.android.systemui.keyguard.KeyguardIndicationRotateTextViewController", "updateIndication", 3, new PixelKit.Call() { @Override public void run(Xp.Param p) { int type = (Integer) p.args[0]; if (type == 7 || type >= 17 && type <= 19) { Xp.callMethod(p.thisObject, "hideIndication", type); p.setResult(null); } } });
    }

    static void lowBattery(PixelKit.Kit k) {
        k.before("android.app.NotificationManager", "notifyAsUser", 4, new PixelKit.Call() { @Override public void run(Xp.Param p) { if ("low_battery".equals(p.args[0]) && p.args[2] instanceof Notification) p.setResult(null); } });
    }
    static final String BATTERY = PixelKit.PREFIX + "battery_line"; private static final String BAR = "com.android.systemui.statusbar.phone.PhoneStatusBarView";
    private static final Map<View, BatteryLine> sLines = new WeakHashMap<View, BatteryLine>(); private static boolean sBattery; private static int sLevel = 100; private static boolean sPlugged;
    static void battery(PixelKit.Kit k) throws Throwable {
        PixelBar.clock(k); k.methods(k.cls(BAR), "onAttachedToWindow", 0); if (!k.place) return;
        k.after(BAR, "onAttachedToWindow", 0, new PixelKit.Call() { @Override public void run(Xp.Param p) { MAIN.post(BATTERY_CHANGED); } }); MAIN.post(BATTERY_CHANGED);
    }
    static void color() { for (BatteryLine l : new ArrayList<BatteryLine>(sLines.values())) if (l != null) l.invalidateSelf(); }
    static final Runnable BATTERY_CHANGED = new Guarded() { @Override void go() {
        int how = PixelKit.value(BATTERY), n = 0;
        if (!sBattery && how != 0) { sBattery = true; PixelKit.sContext.registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) {
            int top = Math.max(1, i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)), level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / top; boolean in = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0; if (level == sLevel && in == sPlugged) return; sLevel = level; sPlugged = in; color();
        } }, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)); }
        for (View root : PixelBar.roots()) for (final View bar : PixelBar.find(root, BAR, new ArrayList<View>())) {
            n++; BatteryLine l = sLines.get(bar);
            if (how == 0) { if (l != null) { bar.getOverlay().remove(l); sLines.remove(bar); } continue; }
            if (l == null) { l = new BatteryLine(); sLines.put(bar, l); bar.getOverlay().add(l); }
            l.setBounds(0, 0, bar.getResources().getDisplayMetrics().widthPixels, Math.round((how == 2 ? 4f : 2f) * bar.getResources().getDisplayMetrics().density)); l.invalidateSelf();
        }
        if (how != 0 && n == 0) Health.problem(id("battery_line"), "Place", "The status bar wasn't found"); else Health.solved(id("battery_line"), "Place");
    } };
    private static final class BatteryLine extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG); private final RectF at = new RectF();
        @Override public void draw(Canvas c) {
            Rect b = getBounds(); paint.setColor(sPlugged ? 0xff34c759 : sLevel <= 15 ? 0xffff3b30 : sLevel <= 30 ? 0xffff9f0a : PixelBar.SpeedText.now());
            at.set(b.left - b.height(), b.top, b.left + b.width() * sLevel / 100f, b.bottom); c.drawRoundRect(at, b.height() / 2f, b.height() / 2f, paint);
        }
        @Override public void setAlpha(int a) { } @Override public void setColorFilter(ColorFilter f) { } @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    static void cut(PixelKit.Kit k) {
        k.after("com.android.systemui.screenshot.ImageCaptureImpl", "captureDisplay", 3, new PixelKit.Call() { @Override public void run(Xp.Param p) {
            if (!(p.getResult() instanceof Bitmap) || p.args[2] != null) return; Bitmap b = (Bitmap) p.getResult(); if (!Integer.valueOf(0).equals(p.args[0]) || b.getWidth() > b.getHeight()) return;
            Object in = Xp.callMethod(Xp.callMethod(PixelKit.sContext.getSystemService(Context.WINDOW_SERVICE), "getMaximumWindowMetrics"), "getWindowInsets"); int bar = 1, top = ((Number) Xp.getObjectField(Xp.callMethod(in, "getInsetsIgnoringVisibility", bar), "top")).intValue();
            if (!Boolean.TRUE.equals(Xp.callMethod(in, "isVisible", bar)) || top <= 0 || top > b.getHeight() / 6) return; p.setResult(Bitmap.createBitmap(b, 0, top, b.getWidth(), b.getHeight() - top));
        } });
    }

    static final String DNS = PixelKit.PREFIX + "dns_vpn"; private static final String BEFORE = "pixelsuite_dns_before", MODE = "private_dns_mode"; private static Handler sNet; private static final java.util.Set<Network> sVpns = Collections.synchronizedSet(new java.util.HashSet<Network>());
    static void start(final Context c) {
        if (sNet != null) return; HandlerThread t = new HandlerThread("PixelSuiteNet"); t.start(); sNet = new Handler(t.getLooper());
        ((ConnectivityManager) c.getSystemService(Context.CONNECTIVITY_SERVICE)).registerNetworkCallback(new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_VPN).removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(), new ConnectivityManager.NetworkCallback() {
            @Override public void onAvailable(Network n) { sVpns.add(n); DNS_CHANGED.run(); } @Override public void onLost(Network n) { sVpns.remove(n); DNS_CHANGED.run(); }
        }, sNet); sNet.postDelayed(DNS_CHANGED, 5000);
    }
    static final Runnable DNS_CHANGED = new Guarded() { @Override void go() {
        long who = android.os.Binder.clearCallingIdentity();
        try {
            ContentResolver r = PixelKit.sContext.getContentResolver(); String was = Settings.Secure.getString(r, BEFORE), now = Settings.Global.getString(r, MODE); boolean want = PixelKit.value(DNS) != 0 && !sVpns.isEmpty();
            if (want && (was == null || was.isEmpty()) && !"off".equals(now)) { Settings.Secure.putString(r, BEFORE, now == null ? "opportunistic" : now); Settings.Global.putString(r, MODE, "off"); }
            else if (!want && was != null && !was.isEmpty()) { if ("off".equals(now)) Settings.Global.putString(r, MODE, was); Settings.Secure.putString(r, BEFORE, ""); }
        } catch (Throwable t) { Health.problem(id("dns_vpn"), "Switch", String.valueOf(t)); } finally { android.os.Binder.restoreCallingIdentity(who); }
    } };
}
