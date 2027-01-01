package io.github.pixelsuite;

import android.app.AlarmManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.TrafficStats;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

final class PixelBar {
    private PixelBar() {}
    static final String DATE = PixelKit.PREFIX + "clock_date", POWER = PixelKit.PREFIX + "clock_power", SIZE = PixelKit.PREFIX + "clock_size", BOLD = PixelKit.PREFIX + "clock_bold",
            SPEED = PixelKit.PREFIX + "speed", SLOW = PixelKit.PREFIX + "speed_slow", ALARM = PixelKit.PREFIX + "alarm_soon", COUNT = PixelKit.PREFIX + "notif_icons";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static Object sTick; private static Method sGet, sSet; private static int sTurn; private static volatile long sTurned;
    static synchronized void ready(ClassLoader cl) throws Throwable {
        if (sTick != null) return;
        for (Method m : Class.forName("androidx.compose.runtime.SnapshotStateKt", false, cl).getDeclaredMethods())
            if (m.getName().equals("mutableStateOf$default")) { m.setAccessible(true); sTick = m.invoke(null, Integer.valueOf(0), null, 2, null); }
        if (sTick == null) throw new NoSuchMethodException("mutableStateOf");
        sGet = Class.forName("androidx.compose.runtime.State", false, cl).getMethod("getValue");
        sSet = Class.forName("androidx.compose.runtime.MutableState", false, cl).getMethod("setValue", Object.class);
    }
    static Object state(Object value) throws Throwable {
        for (Method m : Class.forName("androidx.compose.runtime.SnapshotStateKt", false, sTick.getClass().getClassLoader()).getDeclaredMethods()) if (m.getName().equals("mutableStateOf$default")) { m.setAccessible(true); return m.invoke(null, value, null, 2, null); }
        throw new NoSuchMethodException("mutableStateOf");
    }
    static void read() { try { if (sTick != null) sGet.invoke(sTick); } catch (Throwable t) { Health.caught(t); } }
    static final Runnable REDRAW = new Guarded() { @Override void go() {
        if (Looper.myLooper() != Looper.getMainLooper()) { MAIN.post(this); return; }
        try { sTurned = PixelKit.now(); if (sTick != null) sSet.invoke(sTick, Integer.valueOf(++sTurn)); } catch (Throwable t) { Health.problem("PixelBar", "Redraw", String.valueOf(t)); }
    } };

    private static final String CLOCK = "com.android.systemui.clock.ui.composable.ClockKt", TEXT = "androidx.compose.material3.TextKt",
            START = "com.android.systemui.statusbar.pipeline.shared.ui.composable.StatusBarRootKt$addStartSideComposable$composeView$1$2$3$1$2";
    private static final Map<Object, Boolean> sClocks = Collections.synchronizedMap(new WeakHashMap<Object, Boolean>());
    private static final ThreadLocal<Boolean> sIn = new ThreadLocal<Boolean>();
    private static boolean sWatched;

    static void clock(PixelKit.Kit k) throws Throwable {
        k.cls("androidx.compose.runtime.SnapshotStateKt"); k.field(START, "$clockViewModel");
        k.methods(k.cls(CLOCK), "Clock-sW7UJKQ", 6); k.methods(k.cls(TEXT), "Text-Nvy7gAk", -1); k.field("androidx.compose.ui.text.TextStyle", "spanStyle");
        if (!k.place) return;
        ready(k.cl);
        watchClock(k.cl);
    }
    static final String[][] READERS = {{"com.android.systemui.statusbar.systemstatusicons.ui.viewmodel.SystemStatusIconsViewModelImpl$$ExternalSyntheticLambda0", "invoke"},
            {"com.android.systemui.shade.ui.ShadeColors", "shadePanel"}, {"androidx.compose.ui.res.PrimitiveResources_androidKt", "integerResource"}, {PixelMore.TILES, "animateTileShapeAsState"}, {PixelMore.TILES, "getColorForState"}, {PixelExtra.BARROOT, "SystemStatusIconsContainer"}, {PixelMore.LOCKBAR, "StatusBar"}, {PixelMore.SIGNAL, "MobileIcon"},
            {"com.android.systemui.media.remedia.ui.viewmodel.MediaViewModel$cards$2$1$1", "getNavigation"}, {"com.android.systemui.brightness.ui.compose.BrightnessSliderKt", "BrightnessSliderContent"}, {"com.android.systemui.development.ui.viewmodel.BuildNumberViewModel", "getBuildNumber-d_AyZTo"}};
    static void track(ClassLoader cl) throws Throwable {
        ready(cl);
        for (String[] r : new String[][]{{"com.android.systemui.qs.panels.ui.compose.infinitegrid.TileKt", "Tile"}, {PixelMore.LOCKBAR + "$StatusBarElement", "LockscreenElement"}, {PixelMore.SIGNAL + "$$ExternalSyntheticLambda0", "invoke"}, {PixelMore.SIGNAL + "$$ExternalSyntheticLambda4", "invoke"}, {"com.android.systemui.brightness.ui.compose.BrightnessSliderKt", "BrightnessSlider"}}) try {
            for (Method m : Class.forName(r[0], false, cl).getDeclaredMethods()) if (m.getName().equals(r[1])) Xp.deoptimize(m);
        } catch (Throwable t) { Health.problem("PixelBar", r[1], "Changes show only after a restart: " + t); }
        for (String c : new String[]{"com.android.systemui.common.ui.WindowContextConfigurationControllerImpl", "com.android.systemui.statusbar.phone.ConfigurationControllerImpl"}) try {
            Xp.hookAllMethods(Class.forName(c, false, cl), "addCallback", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { sConfigs.put(p.thisObject, true); } });
        } catch (Throwable t) { Health.problem("PixelBar", "Screen changes", String.valueOf(t)); }
        for (final String[] r : READERS) try {
            if (Xp.hookAllMethods(Class.forName(r[0], false, cl), r[1], new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { read(); int last = p.args.length - 1; if (last > 0 && r[1].equals("SystemStatusIconsContainer") && p.args[last] instanceof Integer && PixelKit.now() - sTurned < 1500) p.args[last] = ((Integer) p.args[last]) | 1; } }).isEmpty()) throw new NoSuchMethodException(r[1]);
        } catch (Throwable t) { Health.problem("PixelBar", r[1], "Changes show only after a restart: " + t); }
        Xp.hookAllMethods(Class.forName(START, false, cl), "invoke", new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) { try { Object vm = Xp.getObjectField(p.thisObject, "$clockViewModel"); if (vm != null) sClocks.put(vm, true); } catch (Throwable t) { Health.problem("PixelBar", "Clock", String.valueOf(t)); } }
        });
    }
    private static final Map<Object, Boolean> sConfigs = Collections.synchronizedMap(new WeakHashMap<Object, Boolean>());
    static final Runnable REREAD = new Guarded() { @Override void go() {
        for (Object c : new ArrayList<Object>(sConfigs.keySet())) Xp.callMethod(c, "onConfigurationChanged", PixelKit.sContext.getResources().getConfiguration());
        REDRAW.run();
    } };
    static final Runnable NUDGE = new Guarded() { @Override void go() throws Throwable {
        for (Object vm : new ArrayList<Object>(sClocks.keySet())) {
            Object state = Xp.getObjectField(Xp.getObjectField(vm, "clockTexts$delegate"), "$internalState"), now = sGet.invoke(state), next = copy(now); String s = String.valueOf(Xp.getObjectField(now, "clockText"));
            Xp.setObjectField(next, "clockText", s.endsWith("\u200b") ? s.substring(0, s.length() - 1) : s + "\u200b"); sSet.invoke(state, next);
        }
    } };
    static synchronized void watchClock(ClassLoader cl) throws Throwable {
        if (sWatched) return;
        sWatched = true;
        for (Method m : Class.forName(CLOCK, false, cl).getDeclaredMethods()) if (m.getName().equals("Clock-sW7UJKQ")) Xp.deoptimize(m);
        Xp.deoptimizeAll(Class.forName(START, false, cl), "invoke");
        Xp.hookAllMethods(Class.forName(CLOCK, false, cl), "Clock-sW7UJKQ", new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) {
                if (p.args.length == 6 && p.args[0] != null && sClocks.containsKey(p.args[0])) { sIn.set(true); if (p.args[1] instanceof Long) SpeedText.color((Long) p.args[1]); }
            }
            @Override protected void afterHookedMethod(Xp.Param p) { sIn.remove(); }
        });
        Xp.hookAllMethods(Class.forName(TEXT, false, cl), "Text-Nvy7gAk", new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) {
                if (sIn.get() == null) return;
                sIn.remove();
                try { read(); text(p); } catch (Throwable t) { Health.problem("PixelBar", "Clock text", String.valueOf(t)); }
            }
        });
        MAIN.post(NUDGE);
        MAIN.postDelayed(new Guarded() { @Override void go() { if (sClocks.isEmpty()) Health.problem("PixelBar", "Clock", "The status bar's clock wasn't found"); else Health.solved("PixelBar", "Clock"); } }, 20000);
        PowerText.watch();
    }
    private static void text(Xp.Param p) throws Throwable {
        int date = PixelKit.value(DATE), power = PixelKit.value(POWER), size = PixelKit.value(SIZE); boolean bold = PixelKit.value(BOLD) != 0;
        if (p.args[0] instanceof String && (date != 0 || power != 0)) {
            String s = (String) p.args[0], w = power == 0 ? null : PowerText.now(power);
            String[] more = {join(day(date), w), join(day(Math.min(date, 1)), w), join("", w), ""};
            for (String m : more) if (m.isEmpty() || fits(s, m, size, bold)) { s += m; break; }
            p.args[0] = s;
        }
        if (size == 0 && !bold) return;
        for (int i = 0; i < p.args.length; i++) if (p.args[i] != null && p.args[i].getClass().getName().equals("androidx.compose.ui.text.TextStyle")) {
            Object style = copy(p.args[i]), span = copy(Xp.getObjectField(style, "spanStyle"));
            if (bold) Xp.setObjectField(span, "fontWeight", Xp.newInstance(Class.forName("androidx.compose.ui.text.font.FontWeight", false, style.getClass().getClassLoader()), 800));
            if (size != 0) {
                Field f = field(span.getClass(), "fontSize"); long had = f.getLong(span); float now = Float.intBitsToFloat((int) had);
                float want = (now > 0 ? now : 14f) * (size == 1 ? 0.88f : size == 2 ? 1.12f : 1.24f);
                f.setLong(span, (had & 0xffffffff00000000L) | (Float.floatToRawIntBits(want) & 0xffffffffL));
            }
            Xp.setObjectField(style, "spanStyle", span);
            p.args[i] = style;
        }
    }
    private static String join(String a, String b) { return (a.isEmpty() ? "" : "  " + a) + (b == null || b.isEmpty() ? "" : "  " + b); }
    private static String day(int kind) {
        Locale l = PixelKit.sContext.getResources().getConfiguration().getLocales().get(0);
        return kind <= 0 ? "" : new SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(l, kind == 1 ? "EEE" : kind == 2 ? "MMMd" : "EEEMMMd"), l).format(new Date());
    }
    private static final android.graphics.Paint sMeasure = new android.graphics.Paint();
    private static boolean fits(String time, String more, int size, boolean bold) {
        android.util.DisplayMetrics d = PixelKit.sContext.getResources().getDisplayMetrics(); if (d.widthPixels > d.heightPixels) return true;
        sMeasure.setTypeface(android.graphics.Typeface.create(android.graphics.Typeface.create("google-sans-text", 0), bold ? 800 : 500, false));
        sMeasure.setTextSize(14f * d.scaledDensity * (size == 1 ? 0.88f : size == 2 ? 1.12f : size == 3 ? 1.24f : 1f));
        return sMeasure.measureText(time.replace("\u200b", "") + more) <= hole(d) - (31 + PixelExtra.side()) * d.density - 6 * d.density;
    }
    private static int sHole;
    private static int hole(android.util.DisplayMetrics d) {
        if (sHole > 0) return sHole;
        int end = d.widthPixels / 2 - Math.round(18 * d.density);
        try { for (View v : roots()) { android.view.WindowInsets in = v.getRootWindowInsets(); android.view.DisplayCutout c = in == null ? null : in.getDisplayCutout(); if (c != null) for (android.graphics.Rect r : c.getBoundingRects()) if (r.left > d.widthPixels / 4 && r.right < d.widthPixels * 3 / 4) { sHole = end = r.left; break; } } } catch (Throwable t) { Health.caught(t); }
        return end;
    }
    private static Object sUnsafe; private static Method sMake;
    static Object copy(Object o) throws Throwable {
        if (sUnsafe == null) { Class<?> u = Class.forName("sun.misc.Unsafe"); Field f = u.getDeclaredField("theUnsafe"); f.setAccessible(true); sMake = u.getMethod("allocateInstance", Class.class); sUnsafe = f.get(null); }
        Object n = sMake.invoke(sUnsafe, o.getClass());
        for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) for (Field f : c.getDeclaredFields()) { if (Modifier.isStatic(f.getModifiers())) continue; f.setAccessible(true); f.set(n, f.get(o)); }
        return n;
    }
    static Field field(Class<?> c, String name) throws NoSuchFieldException {
        for (; c != null; c = c.getSuperclass()) try { Field f = c.getDeclaredField(name); f.setAccessible(true); return f; } catch (NoSuchFieldException up) { }
        throw new NoSuchFieldException(name);
    }

    static final class PowerText {
        private static boolean sOn; private static String sLast = "";
        static double watts(Context c, Intent b) {
            double amps = Math.abs((double) ((BatteryManager) c.getSystemService(Context.BATTERY_SERVICE)).getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)) / 1e6;
            return amps * (b == null ? 0 : b.getIntExtra("voltage", 0)) / 1000.0;
        }
        static Intent battery(Context c) { return c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)); }
        static String heat(Intent b) { return Math.round(b.getIntExtra("temperature", 0) / 10f) + "°C"; }
        static String now(int kind) {
            Context c = PixelKit.sContext; if (c == null) return null;
            Intent b = battery(c); if (b == null) return null;
            double now = watts(c, b); String w = String.format(Locale.US, now < 10 ? "%.1f W" : "%.0f W", now);
            return kind == 1 ? w : kind == 2 ? heat(b) : w + "  " + heat(b);
        }
        private static final Runnable STEP = new Guarded() { @Override void go() {
            Context c = PixelKit.sContext; int kind = PixelKit.value(POWER);
            if (c == null || kind == 0) { sOn = false; return; }
            if (((PowerManager) c.getSystemService(Context.POWER_SERVICE)).isInteractive()) { String s = String.valueOf(now(kind)); if (!s.equals(sLast)) { sLast = s; REDRAW.run(); } }
            MAIN.postDelayed(this, 4000);
        } };
        static void watch() { if (sOn || PixelKit.value(POWER) == 0) return; sOn = true; MAIN.postDelayed(STEP, 300); }
    }
    static final Runnable CLOCK_CHANGED = new Guarded() { @Override void go() { PowerText.watch(); REDRAW.run(); NUDGE.run(); } };

    private static final String ICONS = "com.android.systemui.statusbar.systemstatusicons.ui.viewmodel.SystemStatusIconsViewModelImpl$$ExternalSyntheticLambda0";
    interface Stay { boolean keep(Object icon, String slot); }
    static void icons(PixelKit.Kit k, final Stay keep) throws Throwable {
        k.cls("androidx.compose.runtime.SnapshotStateKt"); k.methods(k.cls("com.android.systemui.statusbar.systemstatusicons.wifi.ui.viewmodel.WifiIconViewModel"), "getSlotName", 0);
        for (Method m : k.methods(k.cls(ICONS), "invoke", 0)) {
            if (!k.place) return;
            ready(k.cl);
            k.on(m, null, new PixelKit.Call() { @Override public void run(Xp.Param p) throws Throwable { filter(p, keep); } });
        }
    }
    static PixelKit.Install hide(final String... slots) {
        return new PixelKit.Install() { @Override public void run(PixelKit.Kit k) throws Throwable {
            icons(k, new Stay() { @Override public boolean keep(Object icon, String slot) { for (String s : slots) if (s.equals(slot)) return false; return true; } });
        } };
    }
    private static void filter(Xp.Param p, Stay keep) throws Throwable {
        if (!(p.getResult() instanceof List)) return;
        List<?> all = (List<?>) p.getResult(); ArrayList<Object> left = new ArrayList<Object>(all.size());
        for (Object o : all) if (o == null || keep.keep(o, String.valueOf(Xp.callMethod(o, "getSlotName")))) left.add(o);
        if (left.size() != all.size()) p.setResult(left);
    }
    static void alarm(PixelKit.Kit k) throws Throwable {
        icons(k, new Stay() { @Override public boolean keep(Object icon, String slot) {
            if (!"alarm_clock".equals(slot)) return true;
            AlarmManager.AlarmClockInfo next = ((AlarmManager) PixelKit.sContext.getSystemService(Context.ALARM_SERVICE)).getNextAlarmClock();
            return next == null || next.getTriggerTime() - System.currentTimeMillis() <= PixelKit.value(ALARM) * 3600000L;
        } });
        if (k.place && !sAlarmOn) { sAlarmOn = true; MAIN.postDelayed(ALARM_STEP, 60000); }
    }
    private static boolean sAlarmOn;
    private static final Runnable ALARM_STEP = new Guarded() { @Override void go() { if (PixelKit.value(ALARM) == 0) { sAlarmOn = false; return; } REDRAW.run(); MAIN.postDelayed(this, 300000); } };
    static final Runnable ALARM_CHANGED = new Guarded() { @Override void go() { if (!sAlarmOn && PixelKit.value(ALARM) != 0) { sAlarmOn = true; MAIN.postDelayed(ALARM_STEP, 60000); } REDRAW.run(); } };

    static final class SpeedText {
        private static final Map<TextView, Boolean> sAll = new WeakHashMap<TextView, Boolean>();
        private static long sDown = -1, sUp = -1, sAt; private static boolean sRuns; private static int sColor = 0xffffffff;
        static void color(long c) { int v = argb(c); if (v == 0 || v == sColor) return; sColor = v; for (TextView t : new ArrayList<TextView>(sAll.keySet())) if (t != null) t.setTextColor(v); PixelMore.color(); }
        static int now() { return sColor; }
        private static int argb(long c) { return (c & 63L) == 0 ? (int) (c >>> 32) : 0; }
        static void install(final PixelKit.Kit k) throws Throwable {
            clock(k);
            k.methods(k.cls("com.android.systemui.statusbar.phone.PhoneStatusBarView"), "onAttachedToWindow", 0);
            if (!k.place) return;
            k.after("com.android.systemui.statusbar.phone.PhoneStatusBarView", "onAttachedToWindow", 0, new PixelKit.Call() { @Override public void run(final Xp.Param p) { ((View) p.thisObject).post(new Guarded() { @Override void go() { CHANGED.run(); } }); } });
            MAIN.post(CHANGED);
        }
        static final Runnable CHANGED = new Guarded() { @Override void go() {
            boolean on = PixelKit.value(SPEED) != 0;
            for (TextView t : new ArrayList<TextView>(sAll.keySet())) if (t != null && !on) t.setVisibility(View.GONE);
            if (!on) return;
            int n = 0;
            for (View root : roots()) for (View bar : find(root, "com.android.systemui.statusbar.phone.PhoneStatusBarView", new ArrayList<View>())) if (add(bar)) n++;
            if (n == 0) { Health.problem(PixelKit.health(PixelKit.get(SPEED)), "Place", "The status bar has no place for the network speed"); return; }
            Health.solved(PixelKit.health(PixelKit.get(SPEED)), "Place");
            if (sLastRx >= 0) print(PixelKit.value(SPEED), sLastRx, sLastTx); if (!sRuns) { sRuns = true; MAIN.post(STEP); }
        } };
        private static boolean add(View bar) {
            int id = bar.getResources().getIdentifier("status_bar_end_side_content", "id", "com.android.systemui"); View end = id == 0 ? null : bar.findViewById(id);
            if (!(end instanceof LinearLayout)) return false;
            for (TextView t : sAll.keySet()) if (t != null && t.getParent() == end) return true;
            TextView t = new TextView(bar.getContext()); t.setTag("pixelsuite.speed"); t.setGravity(Gravity.CENTER_VERTICAL | Gravity.END); t.setIncludeFontPadding(false); t.setTextColor(sColor);
            t.setTypeface(android.graphics.Typeface.create("google-sans-text", android.graphics.Typeface.BOLD)); t.setVisibility(View.GONE);
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(-2, -1); float d = bar.getResources().getDisplayMetrics().density; at.setMarginEnd(Math.round(5 * d)); at.gravity = Gravity.CENTER_VERTICAL;
            ((LinearLayout) end).addView(t, 0, at); sAll.put(t, true); return true;
        }
        private static final Runnable STEP = new Guarded() { @Override void go() {
            int how = PixelKit.value(SPEED); Context c = PixelKit.sContext;
            if (how == 0 || c == null) { sRuns = false; return; }
            if (((PowerManager) c.getSystemService(Context.POWER_SERVICE)).isInteractive()) show(how); else sDown = -1;
            MAIN.postDelayed(this, 2000);
        } };
        private static void show(int how) {
            long down = TrafficStats.getTotalRxBytes(), up = TrafficStats.getTotalTxBytes(), at = SystemClock.elapsedRealtime();
            if (sDown < 0 || at <= sAt) { sDown = down; sUp = up; sAt = at; return; }
            double s = (at - sAt) / 1000.0; long rx = Math.max(0, Math.round((down - sDown) / s)), tx = Math.max(0, Math.round((up - sUp) / s)); sDown = down; sUp = up; sAt = at;
            sLastRx = rx; sLastTx = tx; print(how, rx, tx);
        }
        private static long sLastRx = -1, sLastTx;
        private static void print(int how, long rx, long tx) {
            boolean quiet = Math.max(rx, tx) < PixelKit.value(SLOW) * 1024L;
            for (TextView t : new ArrayList<TextView>(sAll.keySet())) {
                if (t == null) continue;
                String text = how == 1 ? size(rx + tx) : size(tx) + " ↑\n" + size(rx) + " ↓";
                t.setVisibility(quiet ? View.GONE : View.VISIBLE); if (quiet) continue;
                t.setTextSize(TypedValue.COMPLEX_UNIT_DIP, how == 1 ? 11.5f : 8f); t.setLineSpacing(0, how == 1 ? 1f : 0.94f); if (!text.contentEquals(t.getText())) t.setText(text);
            }
        }
        static String size(long b) { return b < 1000 * 1024L ? (b < 1024 * 10 && b > 0 ? String.format(Locale.US, "%.1f", b / 1024f) : String.valueOf(b / 1024)) + " KB/s" : String.format(Locale.US, "%.1f MB/s", b / 1048576f); }
    }

    static List<View> roots() {
        ArrayList<View> out = new ArrayList<View>();
        try {
            Class<?> g = Class.forName("android.view.WindowManagerGlobal"); Object wm = g.getMethod("getInstance").invoke(null); Field f = g.getDeclaredField("mViews"); f.setAccessible(true);
            for (Object v : new ArrayList<Object>((List<?>) f.get(wm))) out.add((View) v);
        } catch (Throwable t) { Health.caught(t); }
        return out;
    }
    static List<View> find(View v, String cls, List<View> out) {
        if (v.getClass().getName().equals(cls)) out.add(v);
        else if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) find(((ViewGroup) v).getChildAt(i), cls, out);
        return out;
    }

    private static final String SHELF = "com.android.systemui.statusbar.phone.NotificationIconContainer";
    static void count(PixelKit.Kit k) throws Throwable {
        k.field(SHELF, "mMaxIcons");
        PixelKit.Call set = new PixelKit.Call() { @Override public void run(Xp.Param p) {
            View v = (View) p.thisObject; if (v.getId() == View.NO_ID || !"notificationIcons".equals(v.getResources().getResourceEntryName(v.getId()))) return;
            Integer had = (Integer) Xp.getObjectField(v, "mMaxIcons"); int want = PixelKit.value(COUNT); want = want == 9 ? 0 : want;
            if (had != null && had != Integer.MAX_VALUE && had != want) { if (!sHad.containsKey(v)) sHad.put(v, had); Xp.setObjectField(v, "mMaxIcons", want); }
        } };
        k.before(SHELF, "onMeasure", 2, set); k.before(SHELF, "calculateIconXTranslations", 0, set);
    }
    private static final Map<View, Integer> sHad = new WeakHashMap<View, Integer>();
    static final Runnable COUNT_CHANGED = new Guarded() { @Override void go() {
        for (View r : roots()) for (View v : find(r, SHELF, new ArrayList<View>())) { Integer had = sHad.get(v); if (had != null && PixelKit.value(COUNT) == 0) { Xp.setObjectField(v, "mMaxIcons", had); sHad.remove(v); } v.requestLayout(); v.invalidate(); }
    } };

    static void touches(PixelKit.Kit k, final boolean sleep) {
        k.before("com.android.systemui.statusbar.phone.PhoneStatusBarView", "dispatchTouchEvent", 1, new PixelKit.Call() { @Override public void run(Xp.Param p) {
            View v = (View) p.thisObject; MotionEvent e = (MotionEvent) p.args[0];
            if (sleep) TAPS.touch(v, e); else if (Slide.touch(v, e)) p.setResult(true);
        } });
    }
    static final Taps TAPS = new Taps();
    static final class Taps {
        private long down, up; private float x, y, lastX, lastY; private boolean moved;
        void touch(View v, MotionEvent e) {
            int slop = ViewConfiguration.get(v.getContext()).getScaledTouchSlop();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: down = e.getEventTime(); x = e.getRawX(); y = e.getRawY(); moved = false; break;
                case MotionEvent.ACTION_POINTER_DOWN: moved = true; break;
                case MotionEvent.ACTION_MOVE: if (Math.abs(e.getRawX() - x) > slop || Math.abs(e.getRawY() - y) > slop) moved = true; break;
                case MotionEvent.ACTION_CANCEL: up = 0; break;
                case MotionEvent.ACTION_UP:
                    if (moved || e.getEventTime() - down > 250) { up = 0; break; }
                    if (up != 0 && down - up < 300 && Math.abs(x - lastX) < slop * 6 && Math.abs(y - lastY) < slop * 6) { up = 0; sleep(v.getContext()); }
                    else { up = e.getEventTime(); lastX = x; lastY = y; }
                    break;
                default:
            }
        }
    }

    static void sleep(Context c) {
        Xp.callMethod(c.getSystemService(Context.POWER_SERVICE), "goToSleep", SystemClock.uptimeMillis(), 4, 0);
        try { Xp.callMethod(Xp.callStaticMethod(Class.forName("android.view.WindowManagerGlobal"), "getWindowManagerService"), "lockNow", (Object) null); Health.solved("kit_bar_sleep", "Lock"); } catch (Throwable t) { Health.problem("kit_bar_sleep", "Lock", String.valueOf(t)); }
    }

    static final class Slide {
        private static float sX, sY, sFrom, sNow; private static boolean sOn, sNo;
        static boolean touch(View v, MotionEvent e) {
            Context c = v.getContext(); int slop = ViewConfiguration.get(c).getScaledTouchSlop();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: sX = e.getRawX(); sY = e.getRawY(); sOn = false; sNo = ((android.app.KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE)).isKeyguardLocked(); return false;
                case MotionEvent.ACTION_POINTER_DOWN: sNo = true; return sOn;
                case MotionEvent.ACTION_MOVE:
                    if (sNo) return sOn;
                    float dx = e.getRawX() - sX, dy = Math.abs(e.getRawY() - sY);
                    if (!sOn) {
                        if (dy > slop * 0.6f) { sNo = true; return false; }
                        if (Math.abs(dx) < slop * 0.5f || dy > Math.abs(dx) / 2) return false;
                        sOn = true; sFrom = gamma(brightness(c)); sX = e.getRawX(); v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
                        if (v.getParent() != null) v.getParent().requestDisallowInterceptTouchEvent(true);
                        return true;
                    }
                    float width = v.getWidth() > 0 ? v.getWidth() : c.getResources().getDisplayMetrics().widthPixels;
                    sNow = Math.max(0, Math.min(1, sFrom + dx / width * 1.15f)); set(c, sNow, false); return true;
                case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL: if (!sOn) return false; sOn = false; set(c, sNow, true); return true;
                default: return sOn;
            }
        }
        private static float brightness(Context c) {
            Object info = Xp.callMethod(display(c), "getBrightnessInfo");
            try { return ((Number) Xp.getObjectField(info, "brightness")).floatValue(); } catch (Throwable t) { return ((Number) Xp.callMethod(c.getSystemService(Context.DISPLAY_SERVICE), "getBrightness", display(c).getDisplayId())).floatValue(); }
        }
        private static android.view.Display display(Context c) { return ((android.hardware.display.DisplayManager) c.getSystemService(Context.DISPLAY_SERVICE)).getDisplay(0); }
        private static void set(Context c, float g, boolean keep) {
            float low = 0, high = 1; try { Object info = Xp.callMethod(display(c), "getBrightnessInfo"); low = ((Number) Xp.getObjectField(info, "brightnessMinimum")).floatValue(); high = ((Number) Xp.getObjectField(info, "brightnessMaximum")).floatValue(); } catch (Throwable t) { Health.caught(t); }
            float b = Math.max(low, Math.min(high, linear(g))); Object dm = c.getSystemService(Context.DISPLAY_SERVICE);
            Xp.callMethod(dm, "setTemporaryBrightness", 0, b); if (keep) Xp.callMethod(dm, "setBrightness", 0, b);
        }
        private static float linear(float v) { double n = v <= 0.5 ? v * v / 0.25 : Math.exp((v - 0.55991073) / 0.17883277) + 0.28466892; return (float) Math.max(0, Math.min(1, n / 12)); }
        private static float gamma(float b) { double n = b * 12; return (float) (n <= 1 ? Math.sqrt(n) * 0.5 : 0.17883277 * Math.log(n - 0.28466892) + 0.55991073); }
    }
}
