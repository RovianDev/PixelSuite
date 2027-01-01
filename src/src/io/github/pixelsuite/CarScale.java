package io.github.pixelsuite;

import android.content.Context;
import android.content.res.Resources;
import android.provider.Settings;
import android.view.WindowManager;

final class CarScale {
    private CarScale() {}
    private static final String HEALTH = AutoAny.HEALTH, PART = "Same sizes", BAD = "Some apps draw texts too large for their places in your car: "; private static final int LONGEST = 4300, KEYBOARD = 2011;
    private static Context sContext; private static volatile boolean sOn; private static android.os.Handler sWork;

    static void start(Context c, ClassLoader cl) {
        sContext = c; android.os.HandlerThread w = new android.os.HandlerThread("CarScale"); w.start(); final android.os.Handler work = sWork = new android.os.Handler(w.getLooper()); final Runnable read = () -> { try { sOn = Settings.Secure.getInt(sContext.getContentResolver(), AutoAny.KEY, 0) == 1; } catch (Throwable t) { Health.caught(t); } };
        work.post(() -> { read.run(); try { sContext.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(AutoAny.KEY), false, new android.database.ContentObserver(work) { @Override public void onChange(boolean self) { read.run(); } }); } catch (Throwable t) { Health.caught(t); } }); work.postDelayed(read, 22000);
        try {
            String wm = "com.android.server.wm."; Class<?> screen = Class.forName(wm + "DisplayContent", false, cl), policy = Class.forName(wm + "DisplayPolicy", false, cl);
            int first = Xp.hookAllMethods(screen, "initializeDisplayBaseInfo", new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { try { first(p.thisObject); } catch (Throwable t) { Health.problem(HEALTH, PART, BAD + t); } } }).size();
            int next = Xp.hookAllMethods(screen, "updateBaseDisplayMetricsIfNeeded", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { try { if (p.args.length == 1 && p.args[0] != null) { Object made = fine(p.args[0]); if (made != null) { p.args[0] = made; again(p.thisObject); } } } catch (Throwable t) { Health.problem(HEALTH, PART, BAD + t); } } }).size();
            int bars = Xp.hookAllMethods(policy, "adjustWindowParamsLw", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { try { strip(p.thisObject, p.args); } catch (Throwable t) { Health.problem(HEALTH, "Room for the bar", "An app lies under your car's own buttons: " + t); } } }).size();

            int says = Xp.hookAllMethods(Class.forName(wm + "WindowState", false, cl), "setRequestedSize", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { if (!sOn) return; try { WindowManager.LayoutParams w = (WindowManager.LayoutParams) Xp.getObjectField(p.thisObject, "mAttrs"); if (!bar(w) || w.width <= 0 && w.height <= 0 || !AutoBoth.car(Xp.callMethod(p.thisObject, "getDisplayContent"))) return; if (w.width > 0) p.args[0] = w.width; if (w.height > 0) p.args[1] = w.height; Health.solved(HEALTH, "Room for the bar"); } catch (Throwable t) { Health.problem(HEALTH, "Room for the bar", "An app lies under your car's own buttons: " + t); } } }).size();
            Xp.deoptimizeAll(screen, "initializeDisplayBaseInfo"); if (first == 0 || next == 0 || bars == 0 || says == 0) throw new IllegalStateException("screens changed (" + first + ", " + next + ", " + bars + ", " + says + ")");
        } catch (Throwable t) { Health.problem(HEALTH, PART, BAD + "this Android changed: " + t); }
    }
    private static final String KIND = "android.view.DisplayInfo";
    private static int whole(Object i, String part) { return ((Number) Xp.getObjectField(i, part)).intValue(); }
    private static float part(Object i, String part) { return ((Number) Xp.getObjectField(i, part)).floatValue(); }
    private static int times(Object i, String part, float k) { int v = Math.round(whole(i, part) * k); Xp.setObjectField(i, part, v); return v; }

    private static float by(Object i) {
        Object name = Xp.getObjectField(i, "name"); String n = name == null ? "" : name.toString(); if (!sOn || !n.startsWith("NativeDisplay:") || n.endsWith("/" + AutoCard.SCREEN + "}") || n.startsWith("NativeDisplay:ComponentInfo{com.google.android.youtube/")) return 1; int dpi = whole(i, "logicalDensityDpi"); if (dpi <= 0) return 1;
        float k = Resources.getSystem().getConfiguration().densityDpi / (float) dpi; k = Math.min(k, LONGEST / (float) Math.max(1, Math.max(whole(i, "logicalWidth"), whole(i, "logicalHeight")))); return Math.abs(k - 1) > .002f ? k : 1;
    }

    static float[] times(Object content) {
        try {
            Object raw = Class.forName(KIND).getConstructor().newInstance(); Xp.callMethod(Xp.getObjectField(Xp.getObjectField(content, "mWmService"), "mDisplayManagerInternal"), "getNonOverrideDisplayInfo", Xp.callMethod(content, "getDisplayId"), raw); if (by(raw) <= 1) return new float[]{1, 1};
            Object now = Xp.getObjectField(content, "mDisplayInfo"); float x = whole(now, "logicalWidth") / (float) whole(raw, "logicalWidth"), y = whole(now, "logicalHeight") / (float) whole(raw, "logicalHeight"); return x > 1.01f && x < 6 && Math.abs(x - y) < .05f ? new float[]{x, y} : new float[]{1, 1};
        } catch (Throwable t) { Health.problem(HEALTH, "Sharp video app", "YouTube's texts are hard to read beside another app in your car: " + t); return new float[]{1, 1}; }
    }
    private static Object fine(Object from) throws Exception { float k = by(from); if (k == 1) return null; Object i = from.getClass().getConstructor(from.getClass()).newInstance(from); size(i, k); return i; }
    private static void size(Object i, float k) {
        int w = times(i, "logicalWidth", k), h = times(i, "logicalHeight", k); Xp.setObjectField(i, "appWidth", w); Xp.setObjectField(i, "appHeight", h); times(i, "logicalDensityDpi", k); Xp.setObjectField(i, "physicalXDpi", part(i, "physicalXDpi") * k); Xp.setObjectField(i, "physicalYDpi", part(i, "physicalYDpi") * k);
    }

    private static void first(Object content) throws Throwable {
        Object i = Xp.getObjectField(content, "mDisplayInfo"); float k = by(i); if (k == 1) return; size(i, k); int w = whole(i, "logicalWidth"), h = whole(i, "logicalHeight"), d = whole(i, "logicalDensityDpi"); float x = part(i, "physicalXDpi"), y = part(i, "physicalYDpi");
        Xp.callMethod(content, "updateBaseDisplayMetrics", w, h, d, x, y);
        Xp.setObjectField(content, "mInitialDisplayWidth", w); Xp.setObjectField(content, "mInitialDisplayHeight", h); Xp.setObjectField(content, "mInitialDisplayDensity", d); Xp.setObjectField(content, "mInitialPhysicalXDpi", x); Xp.setObjectField(content, "mInitialPhysicalYDpi", y);
        again(content); Health.solved(HEALTH, PART);
    }

    private static void again(Object content) {
        try { final Object screens = Xp.getObjectField(Xp.getObjectField(content, "mWmService"), "mDisplayManagerInternal"); final int id = (Integer) Xp.callMethod(content, "getDisplayId"); if (id == 0 || sWork == null) return; Integer key = Integer.valueOf(id); synchronized (sSent) { long now = android.os.SystemClock.uptimeMillis(); if (now - sSent.get(id, -9999L) < 400) return; sSent.put(id, now); } sWork.removeCallbacksAndMessages(key); for (int after : new int[]{250, 900, 2600}) sWork.postAtTime(() -> tell(screens, id), key, android.os.SystemClock.uptimeMillis() + after); }
        catch (Throwable t) { Health.problem(HEALTH, FITS, LARGE + t); }
    }
    private static final String FITS = "Fits the car's screen", LARGE = "An app can open far too large in your car: "; private static final android.util.LongSparseArray<Long> sSent = new android.util.LongSparseArray<Long>();
    private static void tell(Object screens, int id) {
        try {
            Object all = null; for (Class<?> c = screens.getClass(); c != null && all == null; c = c.getSuperclass()) for (java.lang.reflect.Field f : c.getDeclaredFields()) if (f.getType().getName().endsWith(".DisplayManagerService")) { f.setAccessible(true); all = f.get(screens); } if (all == null) throw new IllegalStateException("no list of screens");
            synchronized (Xp.getObjectField(all, "mSyncRoot")) {
                Object screen = Xp.callMethod(Xp.getObjectField(all, "mLogicalDisplayMapper"), "getDisplayLocked", id); if (screen == null) return; Object device = Xp.callMethod(screen, "getPrimaryDisplayDeviceLocked"); if (device == null) return;
                android.graphics.Rect known = (android.graphics.Rect) Xp.getObjectField(device, "mCurrentLayerStackRect"); if (known == null || known.isEmpty()) return; known.setEmpty(); Xp.callMethod(all, "scheduleTraversalLocked", false);
            }
            Health.solved(HEALTH, FITS);
        } catch (Throwable t) { Health.problem(HEALTH, FITS, LARGE + t); }
    }

    private static boolean bar(WindowManager.LayoutParams w) { if (w.type < 2000 || w.type == KEYBOARD) return false; Object room = Xp.getObjectField(w, "providedInsets"); return room instanceof Object[] && ((Object[]) room).length > 0; }

    private static void strip(Object policy, Object[] a) throws Throwable {
        WindowManager.LayoutParams w = null; for (Object x : a) if (x instanceof WindowManager.LayoutParams) w = (WindowManager.LayoutParams) x; if (w == null || !bar(w) || w.width <= 0 && w.height <= 0) return;
        Object content = Xp.getObjectField(policy, "mDisplayContent"); if (Integer.valueOf(0).equals(Xp.callMethod(content, "getDisplayId"))) return;
        Object raw = Class.forName(KIND).getConstructor().newInstance(); Xp.callMethod(Xp.getObjectField(Xp.getObjectField(content, "mWmService"), "mDisplayManagerInternal"), "getNonOverrideDisplayInfo", Xp.callMethod(content, "getDisplayId"), raw); float k = by(raw); if (k == 1) return;
        if (w.width > 0) w.width = Math.round(w.width * k); if (w.height > 0) w.height = Math.round(w.height * k); if (w.x > 0) w.x = Math.round(w.x * k); if (w.y > 0) w.y = Math.round(w.y * k);
    }
}
