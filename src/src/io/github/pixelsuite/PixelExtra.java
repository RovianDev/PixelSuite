package io.github.pixelsuite;

import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Region;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.SweepGradient;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

final class PixelExtra {
    private PixelExtra() {}
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    static final TimeInterpolator BLOOM = new TimeInterpolator() { @Override public float getInterpolation(float x) { return x >= 1 ? 1 : PixelScene.Stage.bloom(x); } };
    private static float density() { return PixelKit.sContext.getResources().getDisplayMetrics().density; }

    static final String SIDES = PixelKit.PREFIX + "side_space"; private static final String BAR = "com.android.systemui.statusbar.phone.PhoneStatusBarView";
    static float side() { int n = PixelKit.value(SIDES); return n == 1 ? -7 : n == 2 ? 8 : n == 3 ? 16 : 0; }
    static void sides(PixelKit.Kit k) {
        k.after(BAR, "updateSafeInsets", 0, new PixelKit.Call() { @Override public void run(Xp.Param p) { View v = (View) p.thisObject; int more = Math.round(side() * density()); v.setPadding(Math.max(0, v.getPaddingLeft() + more), v.getPaddingTop(), Math.max(0, v.getPaddingRight() + more), v.getPaddingBottom()); } });
    }
    static final Runnable SIDES_CHANGED = new Guarded() { @Override void go() { for (View root : PixelBar.roots()) for (View v : PixelBar.find(root, BAR, new ArrayList<View>())) { Xp.callMethod(v, "updateSafeInsets"); v.requestLayout(); } } };

    static final String BARROOT = "com.android.systemui.statusbar.pipeline.shared.ui.composable.StatusBarRootKt"; private static final ThreadLocal<Boolean> sInBar = new ThreadLocal<Boolean>();
    static void battery(PixelKit.Kit k) {
        k.open(BARROOT, "SystemStatusIconsContainer");
        k.hook(BARROOT, "SystemStatusIconsContainer", -1, new PixelKit.Call() { @Override public void run(Xp.Param p) { sInBar.set(true); } }, new PixelKit.Call() { @Override public void run(Xp.Param p) { sInBar.remove(); } });
        k.before("com.android.systemui.statusbar.pipeline.battery.ui.composable.UnifiedBatteryKt", "UnifiedBattery", 7, new PixelKit.Call() { @Override public void run(Xp.Param p) { if (sInBar.get() != null) p.setResult(null); } });
    }

    static final String STYLE = PixelKit.PREFIX + "battery_style"; private static Object sShade; private static Cell sCell; private static int sLevel = 100, sPlugged;
    static void style(PixelKit.Kit k) throws Throwable {
        battery(k); k.cls("com.android.systemui.statusbar.phone.domain.interactor.IsAreaDark").getMethod("isDarkTheme", android.graphics.Rect.class);
        k.before(BARROOT, "SystemStatusIconsContainer", -1, new PixelKit.Call() { @Override public void run(Xp.Param p) { sShade = p.args[1]; if (sCell != null) sCell.postInvalidate(); } });
        k.after(BAR, "updateSafeInsets", 0, new PixelKit.Call() { @Override public void run(Xp.Param p) { View v = (View) p.thisObject; boolean rtl = v.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL; v.setPadding(v.getPaddingLeft() + (rtl ? room() : 0), v.getPaddingTop(), v.getPaddingRight() + (rtl ? 0 : room()), v.getPaddingBottom()); } });
        k.after(BAR, "onAttachedToWindow", 0, new PixelKit.Call() { @Override public void run(Xp.Param p) { final ViewGroup bar = (ViewGroup) p.thisObject; MAIN.post(new Guarded() { @Override void go() { cell(bar); } }); } });
        if (k.place) MAIN.post(STYLE_CHANGED);
    }
    private static final int[] ROOMS = {0, 22, 59, 42}; private static int room() { int n = PixelKit.value(STYLE); return n < 1 || n > 3 ? 0 : Math.round(ROOMS[n] * density()); }
    private static final android.content.BroadcastReceiver POWER = new android.content.BroadcastReceiver() { @Override public void onReceive(Context c, android.content.Intent i) { sLevel = 100 * i.getIntExtra("level", 100) / Math.max(1, i.getIntExtra("scale", 100)); sPlugged = i.getIntExtra("plugged", 0); if (sCell != null) sCell.invalidate(); } }; private static boolean sPower;
    static final Runnable STYLE_CHANGED = new Guarded() { @Override void go() {
        boolean want = PixelKit.value(STYLE) != 0; if (want != sPower) { sPower = want; if (want) PixelKit.sContext.registerReceiver(POWER, new android.content.IntentFilter(android.content.Intent.ACTION_BATTERY_CHANGED)); else PixelKit.sContext.unregisterReceiver(POWER); }
        if (sCell != null) { ViewGroup up = (ViewGroup) sCell.getParent(); if (up != null) up.removeView(sCell); sCell = null; } if (want) for (View root : PixelBar.roots()) for (View v : PixelBar.find(root, BAR, new ArrayList<View>())) cell((ViewGroup) v); SIDES_CHANGED.run(); PixelBar.REDRAW.run();
    } };

    private static boolean sLockScreen; static void lockScreen(final boolean on) { if (on == sLockScreen) return; sLockScreen = on; MAIN.post(new Guarded() { @Override void go() { if (sCell == null) return; sCell.setVisibility(sLockScreen ? View.INVISIBLE : View.VISIBLE); if (sLockScreen) MAIN.postDelayed(new Guarded() { @Override void go() { if (sCell == null || !sLockScreen) return; if (sCell.isShown()) Health.problem(PixelKit.HEALTH + "battery_style", "Lock screen", "Your battery style is drawn over Android's own battery on the lock screen"); else Health.solved(PixelKit.HEALTH + "battery_style", "Lock screen"); } }, 900); } }); }
    private static void cell(ViewGroup bar) {
        if (room() == 0 || bar.getDisplay() == null || bar.getDisplay().getDisplayId() != 0) return; if (sCell != null) { ViewGroup up = (ViewGroup) sCell.getParent(); if (up == bar) return; if (up != null) up.removeView(sCell); }
        sCell = new Cell(bar.getContext()); bar.setClipToPadding(false); FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(room(), -1, sCell.rtl(bar) ? Gravity.LEFT : Gravity.RIGHT); sCell.setTranslationX(sCell.rtl(bar) ? -room() : room()); sCell.setVisibility(sLockScreen ? View.INVISIBLE : View.VISIBLE); bar.addView(sCell, at);
    }
    private static final class Cell extends View {
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), words = new Paint(Paint.ANTI_ALIAS_FLAG); private final RectF r = new RectF(); private final int[] at = new int[2]; private final android.graphics.Rect where = new android.graphics.Rect(); private final float d;
        Cell(Context c) { super(c); d = c.getResources().getDisplayMetrics().density; line.setStyle(Paint.Style.STROKE); line.setStrokeCap(Paint.Cap.ROUND); words.setTypeface(I18n.medium()); words.setTextSize(13.5f * d); words.setFontFeatureSettings("tnum"); }
        boolean rtl(View bar) { return bar.getLayoutDirection() == LAYOUT_DIRECTION_RTL; }
        @Override protected void onDraw(Canvas c) {
            int n = PixelKit.value(STYLE), ink = 0xffffffff; float w = getWidth(), cy = getHeight() / 2f, x = getTranslationX() < 0 ? 1.5f * d : 6 * d; getLocationOnScreen(at); where.set(at[0], at[1], at[0] + getWidth(), at[1] + getHeight());
            if (sShade != null) try { ink = Boolean.TRUE.equals(Xp.callMethod(sShade, "isDarkTheme", where)) ? 0xffffffff : 0xff000000; } catch (Throwable t) { Health.problem(PixelKit.HEALTH + "battery_style", "Color", String.valueOf(t)); }
            int full = sPlugged != 0 ? 0xff34c759 : sLevel <= 20 ? 0xffff453a : ink;
            if (n != 3) { float q = 6.6f * d; r.set(x, cy - q, x + 2 * q, cy + q); line.setStrokeWidth(2.7f * d); line.setColor(ink & 0xffffff | 0x4d000000); c.drawOval(r, line); line.setColor(full); c.drawArc(r, -90, 3.6f * sLevel, false, line); if (sPlugged != 0) { words.setColor(full); PixelIsland.bolt(c, r.centerX(), cy, 9.5f * d, words); } x += 2 * q + 5 * d; }
            if (n != 1) { words.setColor(n == 3 && full != ink ? full : ink); c.drawText(sLevel + "%", x, cy - (words.ascent() + words.descent()) / 2, words); }
        }
    }

    static final String TINT = PixelKit.PREFIX + "tile_color";
    static void tint(PixelKit.Kit k) {
        k.field("com.android.systemui.qs.panels.ui.viewmodel.TileUiState", "visualState"); for (String f : new String[]{"background", "icon", "iconBackground", "label", "secondaryLabel"}) k.field("com.android.systemui.qs.panels.ui.compose.infinitegrid.TileColors", f);
        k.after(PixelMore.TILES, "getColorForState", 4, new PixelKit.Call() { @Override public void run(Xp.Param p) throws Throwable {
            int n = PixelKit.value(TINT); if (n == 0 || p.getResult() == null || p.args[0] == null || ((Number) Xp.getObjectField(p.args[0], "visualState")).intValue() != 2) return;
            Object c = PixelBar.copy(p.getResult()); long color = (ColorNames.color(n) & 0xffffffffL) << 32, on = (ColorNames.on(ColorNames.color(n)) & 0xffffffffL) << 32; boolean whole = Xp.getObjectField(c, "background").equals(Xp.getObjectField(c, "iconBackground"));
            Xp.setObjectField(c, "iconBackground", color); Xp.setObjectField(c, "icon", on); if (whole) { Xp.setObjectField(c, "background", color); Xp.setObjectField(c, "label", on); Xp.setObjectField(c, "secondaryLabel", on); } p.setResult(c);
        } });

        final String bright = "com.android.systemui.brightness.ui.compose.BrightnessSliderKt"; slider(k, TINT, bright, "BrightnessSlider", bright, "BrightnessSliderContent", SLIDERS, "getDefaults");
    }

    static final String VOLUME = PixelKit.PREFIX + "volume_color"; static final int[] EDGES = {0, 3, 0xff4c8df6, 0xff34a853, 0xff9b72f2, 0xfff06292, 0xffff8f3f, 0xffea4335, 0xff26b5b5, 0xfffbbc04};
    private static final String SLIDERS = "com.android.systemui.common.shared.colors.SystemUISliderColors";
    static void volumeColor(PixelKit.Kit k) {
        slider(k, VOLUME, "com.android.systemui.volume.panel.component.volume.ui.composable.VolumeSliderKt", "VolumeSlider", null, null, SLIDERS, "getDefaults");
        slider(k, VOLUME, "com.android.systemui.volume.dialog.sliders.ui.VolumeDialogSliderViewBinderKt", "VolumeDialogSlider", null, null, "androidx.compose.material3.SliderDefaults", "colors-q0g_0yA");

        final String panel = "com.android.systemui.volume.panel.component.volume.ui.composable."; slider(k, VOLUME, null, null, null, null, panel + "VolumeSliderColors", "getDefaults");
        k.open(panel + "ColumnVolumeSlidersKt", "ColumnVolumeSliders"); for (String part : new String[]{"ColumnVolumeSlidersKt$$ExternalSyntheticLambda15", "GridVolumeSlidersKt$$ExternalSyntheticLambda3"}) try { k.open(panel + part, "invoke"); } catch (IllegalStateException other) { Health.trace("PixelExtra", "volume panel: " + other.getMessage()); }
        ringer(k);
    }

    private static void ringer(PixelKit.Kit k) {
        final String binder = "com.android.systemui.volume.dialog.ringer.ui.binder.VolumeDialogRingerViewBinder"; final Class<?> look = k.cls("com.android.systemui.volume.dialog.ringer.ui.viewmodel.RingerButtonUiModel"); for (String f : new String[]{"tintColor", "backgroundColor", "cornerRadius"}) k.field(look.getName(), f);
        final PixelKit.Call first = new PixelKit.Call() { @Override public void run(Xp.Param p) throws Throwable {
            int n = PixelKit.value(VOLUME); if (n == 0) return; int c = ColorNames.color(n);
            for (int i = 0; i < p.args.length; i++) if (look.isInstance(p.args[i])) { p.args[i] = Xp.newInstance(look, ColorNames.on(c), c, Xp.getObjectField(p.args[i], "cornerRadius")); return; }
        } };
        java.lang.reflect.Constructor<?>[] all = k.cls(binder + "$bind$3").getDeclaredConstructors(); if (all.length == 0) throw new IllegalStateException("the ringer button changed"); boolean ordered = false;
        for (java.lang.reflect.Constructor<?> c : all) { int looks = 0; for (Class<?> a : c.getParameterTypes()) if (a == look) looks++; if (looks != 2) continue; ordered = true; if (k.place) Xp.hookMethod(c, new PixelKit.Hook(k.option, first, null)); } if (!ordered) throw new IllegalStateException("the ringer button's looks changed");
        k.after(binder, "bindDrawerButton", 6, new PixelKit.Call() { @Override public void run(Xp.Param p) {
            int n = PixelKit.value(VOLUME); if (n == 0 || !Boolean.TRUE.equals(p.args[4]) || !(p.args[0] instanceof android.widget.ImageButton)) return; android.widget.ImageButton b = (android.widget.ImageButton) p.args[0]; if (Boolean.TRUE.equals(p.args[5])) return;
            int c = ColorNames.color(n); android.graphics.drawable.Drawable whole = b.getBackground(), back = whole; if (back == null) return; back = back.mutate(); if (back instanceof android.graphics.drawable.DrawableWrapper && ((android.graphics.drawable.DrawableWrapper) back).getDrawable() != null) back = ((android.graphics.drawable.DrawableWrapper) back).getDrawable().mutate(); if (back instanceof android.graphics.drawable.GradientDrawable) ((android.graphics.drawable.GradientDrawable) back).setColor(c); else back.setTint(c); b.setColorFilter(ColorNames.on(c));
        } });
    }
    private static void slider(PixelKit.Kit k, final String key, String in, String name, String in2, String name2, String from, String colors) {
        for (String f : new String[]{"thumbColor", "activeTrackColor", "activeTickColor"}) k.field("androidx.compose.material3.SliderColors", f);
        final int[] depth = {0}; PixelKit.Call open = new PixelKit.Call() { @Override public void run(Xp.Param p) { if (Looper.myLooper() == Looper.getMainLooper()) depth[0]++; } }, shut = new PixelKit.Call() { @Override public void run(Xp.Param p) { if (depth[0] > 0 && Looper.myLooper() == Looper.getMainLooper()) depth[0]--; } };
        if (in != null) for (Method m : k.methods(k.cls(in), name, -1)) k.on(m, open, shut); final boolean always = in == null; if (in2 != null) for (Method m : k.methods(k.cls(in2), name2, -1)) k.on(m, open, shut);
        for (Method m : k.methods(k.cls(from), colors, -1)) k.on(m, null, new PixelKit.Call() { @Override public void run(Xp.Param p) throws Throwable {
            int n = PixelKit.value(key); if (!always && depth[0] <= 0 || n == 0 || p.getResult() == null || Looper.myLooper() != Looper.getMainLooper()) return; int c = ColorNames.color(n); Object made = PixelBar.copy(p.getResult()); long color = (c & 0xffffffffL) << 32;
            Xp.setObjectField(made, "thumbColor", color); Xp.setObjectField(made, "activeTrackColor", color); Xp.setObjectField(made, "activeTickColor", (ColorNames.on(c) & 0xffffffffL) << 32); p.setResult(made);
        } });
    }

    static final String BACK = PixelKit.PREFIX + "back_area", QUIET = PixelKit.PREFIX + "back_quiet"; private static final String GESTURE = "com.android.systemui.navigationbar.gestural.EdgeBackGestureHandler", ARROW = "com.android.systemui.navigationbar.gestural.BackPanelController";
    private static final Map<View, Boolean> sArrows = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<View, Boolean>());
    interface Limit { float of(MotionEvent e, float tall); }
    static void backArea(PixelKit.Kit k) { backLimit(k, new Limit() { @Override public float of(MotionEvent e, float tall) { float at = e.getY() / tall; int n = PixelKit.value(BACK); return (n == 1 ? at < 1 / 3f : n == 2 ? at < 0.5f : n == 3 ? at > 2 / 3f : n == 4 && at > 0.5f) ? tall * 2 : 0; } }); }

    static void backLimit(PixelKit.Kit k, final Limit limit) {
        k.field(GESTURE, "mBottomGestureHeight"); k.field(GESTURE, "mDisplaySize"); final ThreadLocal<Float> was = new ThreadLocal<Float>(); int found = 0;
        for (int i = 0; i < 60; i++) {
            Class<?> c; try { c = Class.forName(GESTURE + "$$ExternalSyntheticLambda" + i, false, k.cl); } catch (Throwable none) { continue; } java.lang.reflect.Field self = null; for (java.lang.reflect.Field f : c.getDeclaredFields()) if (f.getType().getName().equals(GESTURE)) self = f;
            for (Method m : c.getDeclaredMethods()) if (self != null && m.getName().matches("invoke|accept") && m.getParameterTypes().length == 1 && m.getParameterTypes()[0] == Object.class) { found++; self.setAccessible(true); final java.lang.reflect.Field owner = self; k.on(m, new PixelKit.Call() { @Override public void run(Xp.Param p) throws Throwable {
                if (!(p.args[0] instanceof MotionEvent) || ((MotionEvent) p.args[0]).getActionMasked() != MotionEvent.ACTION_DOWN) return; Object h = owner.get(p.thisObject); float tall = ((android.graphics.Point) Xp.getObjectField(h, "mDisplaySize")).y; if (tall <= 0) return; float want = limit.of((MotionEvent) p.args[0], tall), now = ((Number) Xp.getObjectField(h, "mBottomGestureHeight")).floatValue();
                if (want > now) { was.set(now); Xp.setObjectField(h, "mBottomGestureHeight", want); }
            } }, new PixelKit.Call() { @Override public void run(Xp.Param p) throws Throwable { Float back = was.get(); if (back != null) { was.remove(); Xp.setObjectField(owner.get(p.thisObject), "mBottomGestureHeight", back); } } }); }
        }
        if (found == 0) throw new IllegalStateException("EdgeBackGestureHandler has no touch listener");
    }
    static void backQuiet(PixelKit.Kit k) { k.before(ARROW, "onMotionEvent", 1, new PixelKit.Call() { @Override public void run(Xp.Param p) { View v = (View) Xp.getObjectField(p.thisObject, "mView"); if (v != null && sArrows.put(v, true) == null) v.setHapticFeedbackEnabled(false); } }); }
    static final Runnable QUIET_CHANGED = new Guarded() { @Override void go() { if (PixelKit.value(QUIET) == 0) { for (View v : new ArrayList<View>(sArrows.keySet())) v.setHapticFeedbackEnabled(true); sArrows.clear(); } } };

    static void record(PixelKit.Kit k) { final String flow = "com.android.systemui.screenrecord.data.repository.ScreenRecordingServiceRepositoryKt$countDownFlow$1"; k.field(flow, "$duration"); k.before(flow, "create", 2, new PixelKit.Call() { @Override public void run(Xp.Param p) { Xp.setObjectField(p.thisObject, "$duration", 0L); } }); k.before(flow, "invoke", 2, new PixelKit.Call() { @Override public void run(Xp.Param p) { Xp.setObjectField(p.thisObject, "$duration", 0L); } }); }

    static final String EDGE = PixelKit.PREFIX + "edge_light"; private static View sEdge;
    static void edge(PixelKit.Kit k) {
        final String entry = "com.android.systemui.statusbar.notification.headsup.HeadsUpManagerImpl$HeadsUpEntry"; k.field(entry, "mEntry");
        k.after(entry, "updateEntry", 2, new PixelKit.Call() { @Override public void run(Xp.Param p) {
            if (!"init".equals(p.args[0])) return; String key = String.valueOf(Xp.callMethod(Xp.getObjectField(p.thisObject, "mEntry"), "getKey")); final String[] part = key.split("\\|"); final String app = part.length > 1 ? part[1] : null;
            Bg.handler().post(new Guarded() { @Override void go() { int n = PixelKit.value(EDGE); final int color = n < 0 ? ColorNames.color(n) : n > 1 && n <= ColorNames.COLORS.length ? ColorNames.COLORS[n - 1] : colorOf(app); MAIN.post(new Guarded() { @Override void go() throws Throwable { light(color); } }); } });
        } });
    }
    private static int colorOf(String app) {
        try { Drawable d = PixelKit.sContext.getPackageManager().getApplicationIcon(app); Bitmap b = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888); d.setBounds(0, 0, 24, 24); d.draw(new Canvas(b)); return colorOf(b); } catch (Throwable t) { return 0xff4c8df6; }
    }
    static int colorOf(Bitmap from) {
        try {
            Bitmap b = from.getWidth() == 24 && from.getHeight() == 24 ? from : Bitmap.createScaledBitmap(from, 24, 24, true); float[] hsv = new float[3], best = {0, 0, 0}; double[] weight = new double[12]; float[][] sum = new float[12][3];
            for (int i = 0; i < 576; i++) { int c = b.getPixel(i % 24, i / 24); if (Color.alpha(c) < 200) continue; Color.colorToHSV(c, hsv); if (hsv[1] < 0.25f || hsv[2] < 0.25f) continue; int s = (int) (hsv[0] / 30) % 12; double w = hsv[1] * hsv[2]; weight[s] += w; for (int j = 0; j < 3; j++) sum[s][j] += hsv[j] * w; }
            int top = 0; for (int i = 1; i < 12; i++) if (weight[i] > weight[top]) top = i; if (weight[top] < 4) return 0xffffffff; for (int j = 0; j < 3; j++) best[j] = (float) (sum[top][j] / weight[top]); best[1] = Math.max(best[1], 0.55f); best[2] = Math.max(best[2], 0.9f); return Color.HSVToColor(best);
        } catch (Throwable t) { return 0xff4c8df6; }
    }
    static void light(int color) throws Throwable {
        Context c = PixelKit.sContext; if (sEdge != null || !((PowerManager) c.getSystemService(Context.POWER_SERVICE)).isInteractive()) return; final WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, -1, 2038, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        Xp.callMethod(p, "setTrustedOverlay"); Xp.callMethod(p, "setFitInsetsTypes", 0); p.layoutInDisplayCutoutMode = 3; p.setTitle("PixelSuiteEdge"); p.packageName = c.getPackageName(); Xp.setObjectField(p, "privateFlags", ((Number) Xp.getObjectField(p, "privateFlags")).intValue() | 16);
        final Edge v = new Edge(c, color); sEdge = v; wm.addView(v, p); ValueAnimator a = ValueAnimator.ofFloat(0, 1); a.setDuration(2600); a.setInterpolator(null);
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(ValueAnimator now) { v.at = now.getAnimatedFraction(); v.invalidate(); } });
        a.addListener(new android.animation.AnimatorListenerAdapter() { @Override public void onAnimationEnd(android.animation.Animator now) { sEdge = null; try { wm.removeViewImmediate(v); } catch (Throwable t) { Health.caught(t); } } }); a.start();
    }
    private static final class Edge extends View {
        final int color; float at; private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG); private final RectF r = new RectF(); private final Matrix turn = new Matrix(); private SweepGradient sweep; private float round; private final float d;
        Edge(Context c, int color) { super(c); this.color = color; d = c.getResources().getDisplayMetrics().density; paint.setStyle(Paint.Style.STROKE); int id = c.getResources().getIdentifier("rounded_corner_radius", "dimen", "android"); round = id == 0 ? 0 : c.getResources().getDimension(id); if (round <= 0) round = 48 * d; }
        @Override protected void onSizeChanged(int w, int h, int ow, int oh) { int clear = color & 0xffffff; sweep = new SweepGradient(w / 2f, h / 2f, new int[]{clear, color, 0xffffffff, color, clear, color, 0xffffffff, color, clear}, new float[]{0, 0.12f, 0.2f, 0.28f, 0.5f, 0.62f, 0.7f, 0.78f, 1}); }
        @Override protected void onDraw(Canvas c) {
            if (sweep == null) return; float fade = Math.min(1, at / 0.14f) * Math.min(1, (1 - at) / 0.3f); turn.setRotate(at * 420, getWidth() / 2f, getHeight() / 2f); sweep.setLocalMatrix(turn); paint.setShader(sweep);
            for (int i = 0; i < 6; i++) { float w = (3 + i * i * 1.1f) * d; paint.setStrokeWidth(w); paint.setAlpha(Math.round(255 * fade * (i == 0 ? 1 : 0.34f / i))); r.set(w * 0.3f, w * 0.3f, getWidth() - w * 0.3f, getHeight() - w * 0.3f); c.drawRoundRect(r, round, round, paint); }
        }
    }

    static final String VOLUMES = "pixelsuite_app_volumes", PLAYING = "pixelsuite_app_playing", EACH = PixelKit.PREFIX + "app_volume", SHOW = "io.github.roviandev.pixelsuite.VOLUMES"; private static final String MON = "com.android.server.audio.PlaybackActivityMonitor";
    private static Object sPlayers; private static Handler sSound; private static volatile Map<String, Integer> sLevels = new LinkedHashMap<String, Integer>();
    static Map<String, Integer> levels(Context c) {
        LinkedHashMap<String, Integer> m = new LinkedHashMap<String, Integer>(); String s = Settings.Secure.getString(c.getContentResolver(), VOLUMES); if (s != null) for (String one : s.split(",")) { int i = one.indexOf('='); if (i > 0) try { m.put(one.substring(0, i), Math.max(0, Math.min(100, Integer.parseInt(one.substring(i + 1))))); } catch (NumberFormatException bad) { } } return m;
    }
    static void volumes(PixelKit.Kit k) throws Throwable {
        k.field(MON, "mPlayers"); k.field(MON, "mPlayerLock"); Class<?> conf = Class.forName("android.media.AudioPlaybackConfiguration"); final Method uid = conf.getMethod("getClientUid"), proxy = conf.getMethod("getPlayerProxy"), state = conf.getMethod("getPlayerState"); final Method set = proxy.getReturnType().getMethod("setVolume", float.class);
        if (k.place && sSound == null) { HandlerThread t = new HandlerThread("PixelSuiteVolumes"); t.start(); sSound = new Handler(t.getLooper()); PixelKit.sContext.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(VOLUMES), false, new ContentObserver(sSound) { @Override public void onChange(boolean self) { APPLY.run(); } }); sApply = new Apply(uid, proxy, state, set); sSound.postDelayed(APPLY, 400); }
        k.after(MON, "playerEvent", 4, new PixelKit.Call() { @Override public void run(Xp.Param p) { sPlayers = p.thisObject; int what = (Integer) p.args[1]; if (what < 1 || what > 6) return; sSound.removeCallbacks(APPLY); sSound.postDelayed(APPLY, what == 2 ? 0 : 250); } });
    }
    private static Apply sApply;
    static final Runnable APPLY = new Guarded() { @Override void go() throws Throwable { if (sApply != null) sApply.go(); } };
    private static final class Apply {
        final Method uid, proxy, state, set; private final Map<Integer, Integer> done = new LinkedHashMap<Integer, Integer>(); private String told = "";
        Apply(Method uid, Method proxy, Method state, Method set) { this.uid = uid; this.proxy = proxy; this.state = state; this.set = set; }
        void go() throws Throwable {
            Object monitor = sPlayers; if (monitor == null) try { monitor = sPlayers = Xp.getObjectField(Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "audio"), "mPlaybackMonitor"); } catch (Throwable t) { Health.caught(t); } if (monitor == null) return; long who = android.os.Binder.clearCallingIdentity();
            try {
                Map<?, ?> players; synchronized (Xp.getObjectField(monitor, "mPlayerLock")) { players = new LinkedHashMap<Object, Object>((Map<?, ?>) Xp.getObjectField(monitor, "mPlayers")); }
                Context c = PixelKit.sContext; PackageManager pm = c.getPackageManager(); sLevels = PixelKit.value(EACH) == 0 ? new LinkedHashMap<String, Integer>() : levels(c); LinkedHashSet<String> now = new LinkedHashSet<String>(); done.keySet().retainAll(players.keySet());
                for (Map.Entry<?, ?> e : players.entrySet()) {
                    int u = (Integer) uid.invoke(e.getValue()); if (u % 100000 < 10000) continue; String[] apps = pm.getPackagesForUid(u); if (apps == null || apps.length == 0) continue; String app = apps[0]; Integer want = null; for (String a : apps) if (sLevels.containsKey(a)) { app = a; want = sLevels.get(a); }
                    boolean started = (Integer) state.invoke(e.getValue()) == 2; if (started) now.add(app); Integer had = done.get(e.getKey()); int to = want == null ? 100 : want; if (to == (had == null ? 100 : had) && !(started && to != 100)) continue;
                    Object player = proxy.invoke(e.getValue()); if (player != null) try { float v = to / 100f; set.invoke(player, v * v); done.put((Integer) e.getKey(), to); } catch (Throwable gone) { Health.caught(gone); }
                }
                String names = android.text.TextUtils.join(",", now); if (!names.equals(told)) { told = names; Settings.Secure.putString(c.getContentResolver(), PLAYING, names); }
            } finally { android.os.Binder.restoreCallingIdentity(who); }
        }
    }

    static void mixer(ClassLoader cl) {
        final String dialog = "com.android.systemui.volume.dialog.VolumeDialog"; Always.hook("kit_app_volume", "Slider button", cl, dialog, "onCreate", 1, null, new PixelKit.Call() { @Override public void run(final Xp.Param p) {
            final Context c = PixelKit.sContext; if (Settings.Secure.getInt(c.getContentResolver(), EACH, 0) == 0) return; final android.app.Dialog d = (android.app.Dialog) p.thisObject; List<View> found = PixelBar.find(d.getWindow().getDecorView(), "com.android.systemui.volume.CaptionsToggleImageButton", new ArrayList<View>());
            if (found.isEmpty()) throw new IllegalStateException("The slider's buttons weren't found"); ViewGroup row = (ViewGroup) found.get(0).getParent(); ImageView like = null; for (int i = 0; i < row.getChildCount(); i++) if (row.getChildAt(i) instanceof ImageView && row.getChildAt(i) != found.get(0)) like = (ImageView) row.getChildAt(i); if (like == null) throw new IllegalStateException("The slider's settings button wasn't found");
            ImageView b = new ImageView(like.getContext()); final int ink = like.getImageTintList() == null ? 0xffffffff : like.getImageTintList().getDefaultColor(); b.setImageDrawable(new Mixer(ink)); b.setScaleType(ImageView.ScaleType.CENTER); b.setContentDescription(I18n.t("App volume")); Drawable back = like.getBackground(); if (back != null && back.getConstantState() != null) b.setBackground(back.getConstantState().newDrawable(like.getResources()).mutate());
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(like.getLayoutParams().width, like.getLayoutParams().height); if (like.getLayoutParams() instanceof LinearLayout.LayoutParams) at.gravity = ((LinearLayout.LayoutParams) like.getLayoutParams()).gravity; row.addView(b, 0, at);
            b.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { try { Xp.callMethod(Xp.getObjectField(d, "visibilityInteractor"), "dismissDialog", 1); } catch (Throwable t) { Health.caught(t); d.dismiss(); } panel(); } }); try { touchable(d.getWindow().getDecorView(), b); } catch (Throwable t) { Health.problem("kit_app_volume", "Slider button touch", String.valueOf(t)); } Health.solved("kit_app_volume", "Slider button");
        } });
    }

    private static void touchable(View root, final View b) throws Throwable {
        Class<?> way = Class.forName("android.view.ViewTreeObserver$OnComputeInternalInsetsListener"); Object listen = java.lang.reflect.Proxy.newProxyInstance(way.getClassLoader(), new Class<?>[]{way}, new java.lang.reflect.InvocationHandler() { @Override public Object invoke(Object self, java.lang.reflect.Method m, Object[] a) {
            if ("equals".equals(m.getName())) return self == a[0]; if ("hashCode".equals(m.getName())) return System.identityHashCode(self); if ("toString".equals(m.getName())) return "PixelSuiteMixer";
            try { if (!b.isShown() || b.getWidth() == 0) return null; int[] at = new int[2]; b.getLocationInWindow(at); Xp.callMethod(a[0], "setTouchableInsets", 3); ((Region) Xp.getObjectField(a[0], "touchableRegion")).op(at[0], at[1], at[0] + b.getWidth(), at[1] + b.getHeight(), Region.Op.UNION); } catch (Throwable t) { Health.problem("kit_app_volume", "Slider button touch", String.valueOf(t)); }
            return null;
        } });
        Xp.callMethod(root.getViewTreeObserver(), "addOnComputeInternalInsetsListener", listen);
    }
    private static final class Mixer extends Drawable {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final float d = PixelKit.sContext.getResources().getDisplayMetrics().density; Mixer(int ink) { p.setColor(ink); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeWidth(2 * d); }
        @Override public int getIntrinsicWidth() { return Math.round(24 * d); } @Override public int getIntrinsicHeight() { return Math.round(24 * d); }
        @Override public void draw(Canvas c) { float x = getBounds().left, y = getBounds().top, w = getBounds().width(), h = getBounds().height(), k = w / 24f; float[] at = {9, 15, 7}; for (int i = 0; i < 3; i++) { float cx = x + (5.5f + i * 6.5f) * k; c.drawLine(cx, y + 3.5f * k, cx, y + h - 3.5f * k, p); c.drawCircle(cx, y + at[i] * k, 2.9f * k, p); } }
        @Override public void setAlpha(int a) { p.setAlpha(a); } @Override public void setColorFilter(android.graphics.ColorFilter f) { p.setColorFilter(f); } @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    private static Panel sPanel;
    static void panel() { MAIN.post(new Guarded() { @Override void go() throws Throwable { if (sPanel != null) return; android.content.ContentResolver r = PixelKit.sContext.getContentResolver(); if (Settings.Secure.getInt(r, EACH, 0) == 0) Settings.Secure.putInt(r, EACH, 1); Panel v = new Panel(PixelKit.sContext); v.open(); } }); }
    private static final class Panel extends FrameLayout {
        private final WindowManager wm; private final LinearLayout card; private final float d; private final LinkedHashMap<String, Integer> levels = new LinkedHashMap<String, Integer>(); private boolean closing;
        Panel(Context c) {
            super(c); wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE); d = c.getResources().getDisplayMetrics().density; setBackgroundColor(0x73000000); setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { close(); } });
            boolean dark = (c.getResources().getConfiguration().uiMode & 0x30) == 0x20; int ink = dark ? 0xffffffff : 0xff1b1c20; card = new LinearLayout(c); card.setOrientation(LinearLayout.VERTICAL); card.setClickable(true); GradientDrawable g = new GradientDrawable(); g.setColor(dark ? 0xff17181c : 0xfff7f7f9); g.setCornerRadius(30 * d); card.setBackground(g); int in = px(20); card.setPadding(in, px(18), in, px(20)); if (I18n.rtl()) card.setLayoutDirection(LAYOUT_DIRECTION_RTL);
            TextView head = text(I18n.t("App volume"), 18, ink, true); card.addView(head); levels.putAll(levels(c)); LinkedHashSet<String> show = new LinkedHashSet<String>(); String now = Settings.Secure.getString(c.getContentResolver(), PLAYING); if (now != null) for (String a : now.split(",")) if (!a.isEmpty()) show.add(a); for (String a : levels.keySet()) if (levels.get(a) != 100) show.add(a);
            int n = 0; for (String a : show) { if (++n > 7) break; row(a, ink); } if (n == 0) { TextView none = text(I18n.t("Play something first. Every app with sound shows up here."), 14, (ink & 0xffffff) | 0xb3000000, false); none.setPadding(0, px(8), 0, 0); card.addView(none); }
            LayoutParams at = new LayoutParams(-1, -2, Gravity.BOTTOM); at.leftMargin = at.rightMargin = px(14); at.bottomMargin = px(36); addView(card, at);
        }
        private int px(float v) { return Math.round(v * d); }
        private TextView text(String s, float size, int color, boolean bold) { TextView t = new TextView(getContext()); t.setText(s); t.setTextSize(size); t.setTextColor(color); t.setSingleLine(false); if (bold) t.setTypeface(I18n.medium()); return t; }
        private void row(final String app, int ink) {
            PackageManager pm = getContext().getPackageManager(); String name; Drawable icon; try { name = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(app, 0))); icon = pm.getApplicationIcon(app); } catch (Throwable gone) { return; }
            LinearLayout line = new LinearLayout(getContext()); line.setGravity(Gravity.CENTER_VERTICAL); line.setPadding(0, px(16), 0, 0); ImageView i = new ImageView(getContext()); i.setImageDrawable(icon); line.addView(i, new LinearLayout.LayoutParams(px(38), px(38)));
            LinearLayout side = new LinearLayout(getContext()); side.setOrientation(LinearLayout.VERTICAL); LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(0, -2, 1); at.setMarginStart(px(14)); line.addView(side, at); LinearLayout top = new LinearLayout(getContext()); TextView title = text(name, 14, ink, false); title.setSingleLine(); title.setEllipsize(android.text.TextUtils.TruncateAt.END); top.addView(title, new LinearLayout.LayoutParams(0, -2, 1)); Integer level = levels.get(app); int start = level == null ? 100 : level; final TextView much = text(start + "%", 13, (ink & 0xffffff) | 0xb3000000, false); top.addView(much); side.addView(top);
            Bar bar = new Bar(getContext(), start, name) { @Override void moved(int to, boolean end) { much.setText(to + "%"); if (to == 100) levels.remove(app); else levels.put(app, to); if (end || System.nanoTime() - saved > 90000000L) save(); } }; LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(-1, px(30)); b.topMargin = px(6); side.addView(bar, b); card.addView(line);
        }
        private long saved;
        private void save() { saved = System.nanoTime(); StringBuilder s = new StringBuilder(); for (Map.Entry<String, Integer> e : levels.entrySet()) s.append(s.length() == 0 ? "" : ",").append(e.getKey()).append('=').append(e.getValue()); final String all = s.toString(); Bg.handler().post(new Guarded() { @Override void go() { Settings.Secure.putString(getContext().getContentResolver(), VOLUMES, all); } }); }
        void open() throws Throwable {
            WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, -1, 2038, WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT); Xp.callMethod(p, "setTrustedOverlay"); Xp.callMethod(p, "setFitInsetsTypes", 0); p.layoutInDisplayCutoutMode = 3; PixelCrop.smooth(p); p.setTitle("PixelSuiteVolumes"); p.packageName = getContext().getPackageName(); Xp.setObjectField(p, "privateFlags", ((Number) Xp.getObjectField(p, "privateFlags")).intValue() | 16);
            setFocusableInTouchMode(true); wm.addView(this, p); sPanel = this; requestFocus(); setAlpha(0); animate().alpha(1).setDuration(160).start(); card.setTranslationY(140 * d); card.setScaleX(0.92f); card.setScaleY(0.92f); card.animate().translationY(0).scaleX(1).scaleY(1).setDuration(520).setInterpolator(BLOOM).start(); Health.solved(PixelKit.HEALTH + "app_volume", "Panel");
        }
        @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) { if (e.getKeyCode() == android.view.KeyEvent.KEYCODE_BACK) { if (e.getAction() == android.view.KeyEvent.ACTION_UP) close(); return true; } return super.dispatchKeyEvent(e); }
        @Override public void onWindowFocusChanged(boolean has) { super.onWindowFocusChanged(has); if (!has && isAttachedToWindow() && getAlpha() == 1) close(); }
        void close() { if (closing) return; closing = true; card.animate().translationY(120 * d).setDuration(180).setInterpolator(new android.view.animation.AccelerateInterpolator()).start(); animate().alpha(0).setDuration(180).withEndAction(new Runnable() { @Override public void run() { sPanel = null; try { wm.removeViewImmediate(Panel.this); } catch (Throwable t) { Health.caught(t); } } }).start(); }
    }
    private abstract static class Bar extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG); private final RectF r = new RectF(); private final android.graphics.Path path = new android.graphics.Path(); private int level; private float from, x;
        Bar(Context c, int level, String name) { super(c); this.level = level; setContentDescription(name); }
        abstract void moved(int to, boolean end);
        private int dip(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
        @Override protected void onDraw(Canvas c) { float h = getHeight(), w = getWidth(), k = h * 0.36f; r.set(0, 0, w, h); path.reset(); path.addRoundRect(r, k, k, android.graphics.Path.Direction.CW); c.save(); c.clipPath(path); c.drawColor(0x3380868b); paint.setColor(0xff4c8df6); boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL; float to = w * level / 100f; c.drawRect(rtl ? w - to : 0, 0, rtl ? w : to, h, paint); c.restore(); }
        @Override public boolean onTouchEvent(MotionEvent e) {
            boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL; int what = e.getActionMasked(); if (what == MotionEvent.ACTION_DOWN) { x = e.getX(); from = level; getParent().requestDisallowInterceptTouchEvent(true); }
            float to = Math.abs(e.getX() - x) < dip(4) && what != MotionEvent.ACTION_MOVE ? 100f * (rtl ? getWidth() - e.getX() : e.getX()) / getWidth() : from + 100f * (e.getX() - x) * (rtl ? -1 : 1) / getWidth(); if (what == MotionEvent.ACTION_DOWN) return true; int next = Math.max(0, Math.min(100, Math.round(to))); boolean end = what == MotionEvent.ACTION_UP || what == MotionEvent.ACTION_CANCEL;
            if (next != level || end) { level = next; invalidate(); moved(next, end); } return true;
        }
    }
}
