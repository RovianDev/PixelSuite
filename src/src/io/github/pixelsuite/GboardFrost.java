package io.github.pixelsuite;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.widget.ImageView;

import java.util.Map;
import java.util.WeakHashMap;

final class GboardFrost {
    private GboardFrost() { }
    static final String KEY = "pixelsuite_gboard_frost";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final OwnMap<View, Glass> GLASS = new OwnMap<View, Glass>();
    private static final Map<Drawable, Boolean> CLEARED = new WeakHashMap<Drawable, Boolean>();
    private static final Map<Drawable, Boolean> IGNORES = new WeakHashMap<Drawable, Boolean>();
    private static boolean sInstalled;

    static synchronized void install() {
        if (sInstalled) return;
        sInstalled = true;
        try {
            Xp.hookAllMethods(Window.class, "setNavigationBarColor", new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) {
                    if (p.args.length == 1 && p.args[0] instanceof Integer && ((Integer) p.args[0]) != 0 && ours((Window) p.thisObject)) p.args[0] = 0;
                }
            });
        } catch (Throwable t) { }
        Xp.hookAllMethods(InputMethodService.class, "hideWindow", new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) {
                try {
                    android.app.Dialog dg = ((InputMethodService) p.thisObject).getWindow();
                    View dec = dg == null || dg.getWindow() == null ? null : dg.getWindow().peekDecorView();
                    Glass g; synchronized (GLASS) { g = dec == null ? null : GLASS.get(dec); }
                    if (g != null) g.hiding();
                } catch (Throwable ignored) { }
            }
        });

        for (final String m : new String[] { "requestHideSelf", "onFinishInputView", "onWindowHidden", "onStartInputView" }) Xp.hookAllMethods(InputMethodService.class, m, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { sign((InputMethodService) p.thisObject, m, !m.equals("onStartInputView")); } });
        try { Class<?> impl = Class.forName("android.inputmethodservice.InputMethodService$InputMethodImpl"); for (final java.lang.reflect.Method m : impl.getDeclaredMethods()) if (m.getName().contains("SoftInput")) Xp.hookAllMethods(impl, m.getName(), new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { try { sign((InputMethodService) Xp.getObjectField(p.thisObject, "this$0"), m.getName(), m.getName().startsWith("hide")); } catch (Throwable t) { Health.caught(t); } } }); } catch (Throwable t) { Health.caught(t); }
        Xp.hookAllMethods(InputMethodService.class, "showWindow", new Xp.Callback() {
            @Override protected void afterHookedMethod(Xp.Param p) {
                final InputMethodService ims = (InputMethodService) p.thisObject;
                try { if (android.os.Looper.myLooper() == Looper.getMainLooper()) apply(ims); } catch (Throwable t) { }
                MAIN.post(new Runnable() { public void run() { try { apply(ims); } catch (Throwable t) { } } });
            }
        });
    }

    private static final String LEAVES = "io.github.roviandev.KEYBOARD_LEAVES"; private static boolean sListens;
    private static void listen(final InputMethodService ims) {
        if (sListens) return; sListens = true;
        try {
            android.os.HandlerThread beside = new android.os.HandlerThread("KeyboardStill"); beside.start();
            Context.class.getMethod("registerReceiver", android.content.BroadcastReceiver.class, android.content.IntentFilter.class, String.class, Handler.class, int.class).invoke(ims.getApplicationContext(), new android.content.BroadcastReceiver() { @Override public void onReceive(Context c, android.content.Intent i) {
                KeyStill s = KeyStill.of(i); long at = i.getLongExtra("at", 0); if (i.getBooleanExtra("later", false)) { sSettled = s; sSettledAt = at; } else { if (i.getBooleanExtra("away", false)) sLeaving = s; else sComing = s; sStillAt = at; } MAIN.postAtFrontOfQueue(new Runnable() { public void run() { synchronized (OPEN) { for (Glass g : OPEN.keySet()) { g.invalidateSelf(); g.decor.invalidate(); } } } }); } }, new android.content.IntentFilter(STILL), "android.permission.INJECT_EVENTS", new Handler(beside.getLooper()), 2);
        } catch (Throwable t) { Health.problem("GboardFrost", "Glass at once", "The frosted keyboard shows a plain color for a moment when it opens: " + t); }
        try { Context.class.getMethod("registerReceiver", android.content.BroadcastReceiver.class, android.content.IntentFilter.class, String.class, Handler.class, int.class).invoke(ims.getApplicationContext(), new android.content.BroadcastReceiver() { @Override public void onReceive(Context c, android.content.Intent i) { boolean away = i.getBooleanExtra("away", true); java.util.ArrayList<Glass> all; synchronized (OPEN) { all = new java.util.ArrayList<Glass>(OPEN.keySet()); } if (i.getBooleanExtra("covered", false)) { covered(all); return; } sCovered = 0; for (Glass g : all) if (away) g.hiding(); else g.showing(); } }, new android.content.IntentFilter(LEAVES), "android.permission.INJECT_EVENTS", MAIN, 2); }
        catch (Throwable t) { Health.problem("GboardFrost", "SteadyColor", "The keyboard's color jumps when it closes: " + t); }
    }

    private static long sCovered;
    private static void covered(final java.util.ArrayList<Glass> all) {
        final long at = sCovered = android.os.SystemClock.uptimeMillis(); final java.util.ArrayList<Glass> went = new java.util.ArrayList<Glass>();
        for (Glass g : all) if (!g.hidden) { g.hiding(); went.add(g); }
        if (went.isEmpty()) return;
        MAIN.postDelayed(new Runnable() { public void run() { if (sCovered == at) for (Glass g : went) if (g.hidden) g.showing(); } }, 700);
    }
    private static final Map<Glass, Boolean> OPEN = new WeakHashMap<Glass, Boolean>();

    static void system(final Context c, ClassLoader cl) {
        pages(c, cl);
        try {
            if (Xp.hookAllMethods(Xp.findClass("com.android.server.wm.WindowState", cl), "setRequestedVisibleTypes", new Xp.Callback() {
                private int types(Object w) { try { return (Integer) Xp.callMethod(w, "getRequestedVisibleTypes"); } catch (Throwable t) { return -1; } }
                @Override protected void beforeHookedMethod(Xp.Param p) { sWas.set(types(p.thisObject)); }
                @Override protected void afterHookedMethod(Xp.Param p) { Integer was = sWas.get(); int now = types(p.thisObject); if (was == null || was == -1 || now == -1 || ((was ^ now) & 8) == 0) return; final boolean away = (now & 8) == 0; try { still(c, Xp.callMethod(p.thisObject, "getDisplayContent"), away); } catch (Throwable t) { Health.caught(t); } new Handler(Looper.getMainLooper()).post(new Runnable() { public void run() { tell(c, away); } }); }
            }).isEmpty()) throw new NoSuchMethodException("setRequestedVisibleTypes");
        } catch (Throwable t) { Health.problem("GboardFrost", "SteadyColor", "The keyboard's color jumps when it closes: " + t); }
    }
    static void pages(final Context c, ClassLoader cl) {
        try {
            if (Xp.hookAllMethods(Xp.findClass("com.android.server.wm.TransitionController", cl), "requestStartTransition", new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) {
                    try { Object d = Xp.callMethod(Xp.getObjectField(Xp.getObjectField(p.thisObject, "mAtm"), "mRootWindowContainer"), "getDefaultDisplay"), ime; try { ime = Xp.getObjectField(d, "mImeWindow"); } catch (Throwable older) { ime = Xp.getObjectField(d, "mInputMethodWindow"); } if (ime == null || !Boolean.TRUE.equals(Xp.callMethod(ime, "isVisible"))) return; still(c, d, true); }
                    catch (Throwable t) { Health.problem("GboardFrost", "Pages", "The frosted keyboard turns gray when another page opens: " + t); return; }
                    new Handler(Looper.getMainLooper()).postAtFrontOfQueue(new Runnable() { public void run() { tell(c, true, true); } }); Health.solved("GboardFrost", "Pages");
                }
            }).isEmpty()) throw new NoSuchMethodException("requestStartTransition");
        } catch (Throwable t) { Health.problem("GboardFrost", "Pages", "The frosted keyboard turns gray when another page opens: " + t); }
    }

    private static void still(final Context c, Object display, boolean away) {
        KeyStill.take(c, display, away, Math.round(90 * c.getResources().getDisplayMetrics().density), new KeyStill.Send() { @Override public void send(android.content.Intent i) throws Throwable {
            i.setAction(STILL).setPackage("com.google.android.inputmethod.latin").addFlags(0x50000000); Context.class.getMethod("sendBroadcastAsUser", android.content.Intent.class, android.os.UserHandle.class).invoke(c, i, android.os.UserHandle.class.getField("CURRENT").get(null)); } });
    }
    private static final String STILL = "io.github.roviandev.KEYBOARD_STILL"; private static volatile KeyStill sComing, sLeaving, sSettled; private static volatile long sStillAt, sSettledAt;
    private static final ThreadLocal<Integer> sWas = new ThreadLocal<Integer>();
    private static void tell(Context c, boolean away) { tell(c, away, false); }
    private static void tell(Context c, boolean away, boolean covered) {
        try { if (android.provider.Settings.Secure.getInt(c.getContentResolver(), KEY, 0) != 1) return; android.content.Intent i = new android.content.Intent(LEAVES).setPackage("com.google.android.inputmethod.latin").addFlags(0x50000000).putExtra("away", away).putExtra("covered", covered); Context.class.getMethod("sendBroadcastAsUser", android.content.Intent.class, android.os.UserHandle.class).invoke(c, i, android.os.UserHandle.class.getField("CURRENT").get(null)); }
        catch (Throwable t) { Health.caught(t); }
    }

    private static void sign(InputMethodService ims, String what, boolean away) {
        try { android.app.Dialog dg = ims.getWindow(); View dec = dg == null || dg.getWindow() == null ? null : dg.getWindow().peekDecorView(); Glass g; synchronized (GLASS) { g = dec == null ? null : GLASS.get(dec); } if (g == null) return; sCovered = 0; Health.trace("GboardFrost", what); final Glass one = g; if (Looper.myLooper() == Looper.getMainLooper()) { if (away) one.hiding(); else one.showing(); } else MAIN.post(new Runnable() { public void run() { if (away) one.hiding(); else one.showing(); } }); } catch (Throwable t) { Health.caught(t); }
    }

    private static boolean ours(Window w) {
        try { View d = w.peekDecorView(); if (d == null) return false; synchronized (GLASS) { return GLASS.containsKey(d); } } catch (Throwable t) { return false; }
    }

    private static boolean wanted() {
        try { return !GboardMain.off() && GboardPlus.opt(KEY) && android.os.Build.VERSION.SDK_INT >= 31; } catch (Throwable t) { return false; }
    }

    static void apply(InputMethodService ims) {
        if (!wanted()) return;
        android.app.Dialog dialog = ims.getWindow();
        Window w = dialog == null ? null : dialog.getWindow();
        if (w == null) return;
        final View decor = w.getDecorView();
        Glass g;
        synchronized (GLASS) { g = GLASS.get(decor); }
        if (g == null) {
            g = new Glass(ims, decor);
            synchronized (GLASS) { GLASS.put(decor, g); }
            listen(ims);
            try { w.setFormat(PixelFormat.TRANSLUCENT); } catch (Throwable ignored) { }
            try { w.setNavigationBarColor(Color.TRANSPARENT); } catch (Throwable ignored) { }
            try { Window.class.getMethod("setNavigationBarContrastEnforced", boolean.class).invoke(w, false); } catch (Throwable ignored) { }
            w.setBackgroundDrawable(g);
            final Glass fg = g;
            decor.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
                public boolean onPreDraw() { try { fg.follow(); } catch (Throwable ignored) { } return true; }
            });
            decor.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
                public void onGlobalLayout() { try { fg.clearLayers(); } catch (Throwable ignored) { } }
            });
            g.clearLayers();
        } else g.clearLayers();
        g.showing();
        g.follow();
    }

    static boolean on(View v) {
        try { View root = v.getRootView(); synchronized (GLASS) { return GLASS.containsKey(root); } } catch (Throwable t) { return false; }
    }

    private static final Map<Paint, float[]> GLASS_KEYS = new WeakHashMap<Paint, float[]>();
    static volatile int sGlassKeys;
    static void glassKey(Canvas c, RectF r, float radius, float d, boolean dark, boolean function, boolean pressed, Paint face, Paint shade) {
        int top, bottom;
        if (dark) {
            if (pressed) { top = 0x66FFFFFF; bottom = 0x57FFFFFF; }
            else if (function) { top = 0x21FFFFFF; bottom = 0x17FFFFFF; }
            else { top = 0x45FFFFFF; bottom = 0x33FFFFFF; }
        } else {
            if (pressed) { top = function ? 0xE6FFFFFF : 0x8CFFFFFF; bottom = function ? 0xD9FFFFFF : 0x7AFFFFFF; }
            else if (function) { top = 0x66FFFFFF; bottom = 0x4DFFFFFF; }
            else { top = 0xEBFFFFFF; bottom = 0xBFFFFFFF; }
        }
        float[] k;
        synchronized (GLASS_KEYS) { k = GLASS_KEYS.get(face); }
        if (k == null || k[0] != r.top || k[1] != r.bottom || k[2] != top || k[3] != bottom) {
            face.setShader(new android.graphics.LinearGradient(0, r.top, 0, r.bottom, top, bottom, android.graphics.Shader.TileMode.CLAMP));
            face.setDither(true);
            synchronized (GLASS_KEYS) { GLASS_KEYS.put(face, new float[] { r.top, r.bottom, top, bottom }); }
        }
        if (!dark) {
            shade.setShader(null);
            shade.setColor(0x24000000);
            c.drawRoundRect(r.left, r.top + 1f * d, r.right, r.bottom + 1f * d, radius, radius, shade);
        }
        face.setColor(0xFFFFFFFF);
        c.drawRoundRect(r, radius, radius, face);
        shade.setShader(null);
        shade.setStyle(Paint.Style.STROKE);
        shade.setStrokeWidth(0.8f * d);
        shade.setColor(dark ? 0x26FFFFFF : 0x80FFFFFF);
        float in = 0.4f * d;
        c.drawRoundRect(r.left + in, r.top + in, r.right - in, r.bottom - in, radius - in, radius - in, shade);
        shade.setStyle(Paint.Style.FILL);
        sGlassKeys++;
    }

    static View panel(View decor) {
        View holder = find(decor, "keyboard_holder");
        if (holder == null || !(holder.getParent() instanceof View)) return null;
        View lin = (View) holder.getParent();
        if (lin.getParent() instanceof View && ((View) lin.getParent()).getHeight() < decor.getHeight() * 0.9f) return (View) lin.getParent();
        return lin;
    }

    private static View find(View v, String idName) {
        if (v.getId() != View.NO_ID) {
            try { if (idName.equals(v.getResources().getResourceEntryName(v.getId()))) return v; } catch (Throwable ignored) { }
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) { View f = find(g.getChildAt(i), idName); if (f != null) return f; }
        }
        return null;
    }

    private static View findClass(View v, String simpleName) {
        if (v.getClass().getName().endsWith(simpleName)) return v;
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { View f = findClass(g.getChildAt(i), simpleName); if (f != null) return f; } }
        return null;
    }

    private static String idName(View v) {
        if (v.getId() == View.NO_ID) return "-";
        try { return v.getResources().getResourceEntryName(v.getId()); } catch (Throwable t) { return "#" + Integer.toHexString(v.getId()); }
    }

    static Drawable roundPress(Context c, int ink, final float share) {
        Drawable mask = new Drawable() {
            final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override public void draw(Canvas k) {
                android.graphics.Rect b = getBounds();
                p.setColor(0xff000000);
                k.drawCircle(b.exactCenterX(), b.exactCenterY(), Math.min(Math.min(b.width(), b.height()) * share, Math.min(b.width(), b.height()) / 2f - 2), p);
            }
            @Override public void setAlpha(int a) { }
            @Override public void setColorFilter(ColorFilter f) { }
            @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
        };
        return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf((ink & 0x00ffffff) | 0x3d000000), null, mask);
    }

    static final class PillPress extends android.graphics.drawable.RippleDrawable {
        PillPress(int ink) { super(android.content.res.ColorStateList.valueOf(ink), null, new PillMask()); }
    }
    static final class PillMask extends Drawable {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF box = new RectF();
        @Override public void draw(Canvas k) {
            Rect b = getBounds();
            if (b.isEmpty()) return;
            box.set(b);
            float r = Math.min(b.width(), b.height()) / 2f;
            p.setColor(0xff000000);
            k.drawRoundRect(box, r, r, p);
        }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
    static volatile int sPills;

    static int pressInk(View v) {
        boolean night = (v.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        return night ? 0x33ffffff : 0x29000000;
    }

    static boolean pills(View item) {
        if (!(item instanceof ViewGroup)) return false;
        ViewGroup g = (ViewGroup) item;
        boolean kept = false;
        for (int i = 0; i < g.getChildCount(); i++) {
            View c = g.getChildAt(i);
            Drawable bg = c.getBackground();
            if (bg instanceof android.graphics.drawable.StateListDrawable && !(bg instanceof PillPress)) {
                c.setBackground(new PillPress(pressInk(c)));
                sPills++;
            }
            if (c.getBackground() instanceof PillPress) {
                kept = true;
                if (!c.isPressed()) for (int st : c.getBackground().getState())
                    if (st == android.R.attr.state_pressed) { Health.problem("GboardFrost", "ToolbarShadeStuck", "A toolbar button's press shade stayed on after the tap"); break; }
            }
            if (c instanceof ViewGroup && pills(c)) kept = true;
        }
        return kept;
    }

    static final class Glass extends Drawable {
        final InputMethodService ims; final View decor; final Context c;
        final float d;
        boolean superDark, dark;
        int tone;
        final Paint solid = new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF shape = new RectF();
        float radius; boolean openBottom;
        Drawable blur; boolean blurTried;
        GlassRim rim;
        final int[] at = new int[2], decorAt = new int[2];
        private long shownAt = android.os.SystemClock.uptimeMillis();
        private boolean hidden = true;
        private int lastColor;
        static final long HOLD = 560, FADE = 320, AWAY = 16, WAIT = 48;
        void showing() {
            if (hidden) { glassFrom = android.os.SystemClock.uptimeMillis() - hidAt < AWAY ? glassNow : 0f; shownAt = android.os.SystemClock.uptimeMillis(); fadeAt = 0; hidden = false; } invalidateSelf(); decor.invalidate();
            MAIN.postDelayed(new Runnable() { public void run() {
                try {
                    if (hidden || superDark || sGlassKeys > 0) return;
                    if (android.provider.Settings.Secure.getInt(decor.getContext().getContentResolver(), "pixelsuite_gboard_ios_keys", 0) != 1) return;
                    Health.problem("GboardFrost", "GlassKeys", "The keys on the frosted keyboard aren't drawn as glass");
                } catch (Throwable ignored) { }
            }}, 3000);
        }
        void hiding() { if (!hidden) { glassFrom = glassNow; hidAt = android.os.SystemClock.uptimeMillis(); hidden = true; } invalidateSelf(); decor.invalidate(); }

        private float glassFrom, glassNow; private long hidAt;
        private final int[] onScreen = new int[2];

        private KeyStill still() {
            if (ims == null) return null; KeyStill in = sComing, out = sLeaving; if (kept != null) { if (in == null || in == kept) return kept; kept = null; }
            return hidden ? out != null && out.at >= hidAt - 250 ? out : null : in != null && in.at >= shownAt - 3000 ? in : null;
        }

        private KeyStill kept;
        private long fadeAt;

        private long starts(long now) {
            if (fadeAt != 0 || now - shownAt < HOLD - 40) return fadeAt; KeyStill s = still(), l = sSettled;
            if (s != null && sSettledAt >= s.at) { if (l != null && l.flat && s.differs(l.plain, Math.round(shape.top))) { kept = s; Health.solved("GboardFrost", "SteadyColor"); return 0; } }
            else if (s != null && now - shownAt < HOLD + 240) return 0;
            return now - shownAt < HOLD ? 0 : (fadeAt = now);
        }

        private boolean waits(long now) { return hidden && now - hidAt < WAIT && still() == null && sStillAt < hidAt - 250 && glassFrom > 0f; }
        float seeThrough() {
            long now = android.os.SystemClock.uptimeMillis(), t = hidden ? now - hidAt + 8 : 0; if (!hidden) { long from = starts(now); t = from == 0 ? 0 : now - from; } if (kept != null) return glassNow = 0f; if (waits(now)) return glassNow = glassFrom; float f = Math.max(0f, Math.min(1f, t / (float) (hidden ? AWAY : FADE))); f = f * f * (3f - 2f * f);
            glassNow = hidden ? glassFrom * (1f - f) : glassFrom + (1f - glassFrom) * f; return glassNow;
        }
        boolean changing() { if (kept != null) return false; return (hidden ? glassNow > 0f : glassNow < 1f); }
        int toneNow(float k) {
            int a = Color.alpha(tone);
            return (tone & 0xffffff) | (Math.round(255 + (a - 255) * k) << 24);
        }
        private long lastClear; private int reclears;

        Glass(InputMethodService ims, View decor) {
            synchronized (OPEN) { OPEN.put(this, Boolean.TRUE); } this.ims = ims; this.decor = decor; c = ims;
            d = c.getResources().getDisplayMetrics().density;
            look(SuperDark.inEffect(c));
        }

        private long lookAt; private boolean sdNow;
        void checkLook() {
            long now = android.os.SystemClock.uptimeMillis();
            if (lookAt == 0 || now - lookAt >= 500) { lookAt = now; sdNow = SuperDark.inEffect(c); }
            boolean sd = sdNow;
            boolean dk = sd || FrostedSurface.dark(c);
            if (sd == superDark && dk == dark) return;
            look(sd);
            lastColor = 0;
            if (blur != null) { try { Xp.callMethod(blur, "setColor", tone); } catch (Throwable ignored) { } }
            invalidateSelf(); decor.invalidate();
        }

        private void look(boolean sd) {
            superDark = sd;
            dark = superDark || FrostedSurface.dark(c);
            int base = superDark ? Color.BLACK : dark ? LauncherFeatures.surface(c, "system_surface_container_high_dark", 0xff303137)
                    : FrostedSurface.composite(FrostedSurface.resourceColor(c, "blur_shade_panel_fg", 0x66dedee8), FrostedSurface.resourceColor(c, "blur_shade_panel_bg", 0x66f9f9fe));
            int density = tune("pixelsuite_gboard_frost_alpha", superDark ? 0xe0 : dark ? 0xd8 : 0xb8);
            tone = (base & 0xffffff) | (density << 24);
            rim = new GlassRim(24 * d, Math.max(1f, 1.5f * d), dark);
            rim.context = c;
        }

        boolean blurAllowed() {
            try { Object wm = c.getSystemService(Context.WINDOW_SERVICE); return Boolean.TRUE.equals(wm.getClass().getMethod("isCrossWindowBlurEnabled").invoke(wm)); }
            catch (Throwable t) { return true; }
        }

        void makeBlur() {
            if (blurTried) return;
            blurTried = true;
            try {
                Object root = Xp.callMethod(decor, "getViewRootImpl");
                Drawable b = (Drawable) Xp.callMethod(root, "createBackgroundBlurDrawable");
                Xp.callMethod(b, "setBlurRadius", Math.max(0, Math.round(tune("pixelsuite_gboard_frost_radius_dp", 90) * d)));
                Xp.callMethod(b, "setColor", tone);
                blur = b;
            } catch (Throwable t) { blur = null; }
        }

        private java.lang.ref.WeakReference<View> panelRef = new java.lang.ref.WeakReference<View>(null);
        View panel() {
            View p = panelRef.get();
            if (p == null || !p.isAttachedToWindow() || p.getRootView() != decor.getRootView()) { p = GboardFrost.panel(decor); panelRef = new java.lang.ref.WeakReference<View>(p); }
            return p;
        }

        private java.lang.ref.WeakReference<View> navRef = new java.lang.ref.WeakReference<View>(null);
        private java.lang.ref.WeakReference<View> barRef = new java.lang.ref.WeakReference<View>(null);
        void clearBar() {
            View bar = barRef.get();
            if (bar == null || bar.getParent() == null) { bar = decor.findViewById(android.R.id.navigationBarBackground); barRef = new java.lang.ref.WeakReference<View>(bar); }
            if (bar == null) return;
            Drawable bg = bar.getBackground();
            if (bg instanceof ColorDrawable) {
                int col = ((ColorDrawable) bg).getColor();
                if (Color.alpha(col) != 0) {
                    ((ColorDrawable) bg).setColor(Color.TRANSPARENT);
                }
            } else if (bg != null && bar.getAlpha() != 0f) {
                bar.setAlpha(0f);
            }
        }

        private final Map<View, Boolean> cut = new WeakHashMap<View, Boolean>();
        void cutStrip(View panel, boolean open) {
            java.util.ArrayList<View> chain = new java.util.ArrayList<View>();
            boolean area = false;
            for (android.view.ViewParent p = panel.getParent(); p instanceof View && p != decor && chain.size() < 4; p = p.getParent()) {
                View v = (View) p;
                chain.add(v);
                if ("inputArea".equals(idName(v))) { area = true; break; }
            }
            if (!area) while (chain.size() > 1) chain.remove(chain.size() - 1);
            int[] pl = new int[2], vl = new int[2];
            panel.getLocationInWindow(pl);
            int panelBottom = pl[1] + panel.getHeight();
            for (View v : chain) {
                Rect want = null;
                if (open && wanted()) {
                    v.getLocationInWindow(vl);
                    int b = panelBottom - vl[1];
                    if (b > 0 && b < v.getHeight()) want = new Rect(0, 0, v.getWidth(), b);
                }
                Rect now = v.getClipBounds();
                if (want == null) {
                    if (now != null && cut.containsKey(v)) { v.setClipBounds(null); cut.remove(v); }
                    continue;
                }
                if (!want.equals(now)) {
                    v.setClipBounds(want);
                    cut.put(v, Boolean.TRUE);
                }
            }
        }

        void clearNav() {
            try { clearBar(); } catch (Throwable ignored) { }
            View nav = navRef.get();
            if (nav == null || !nav.isAttachedToWindow()) { nav = findClass(decor, "NavigationBarFrame"); navRef = new java.lang.ref.WeakReference<View>(nav); }
            if (nav == null) return;
            clearTree(nav);
        }
        private void clearTree(View v) {
            Drawable bg = v.getBackground();
            if (bg != null && !Boolean.TRUE.equals(CLEARED.get(bg))) {
                try { Drawable m = bg.mutate(); m.setAlpha(0); CLEARED.put(m, Boolean.TRUE); } catch (Throwable ignored) { }
            }
            if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { View ch = g.getChildAt(i); if (!(ch instanceof android.widget.ImageView) && ch.getWidth() >= v.getWidth() * 0.85f) clearTree(ch); } }
        }

        void follow() {
            try { clearNav(); } catch (Throwable ignored) { }
            View panel = panel();
            if (panel == null || panel.getWidth() <= 0) return;
            long now = android.os.SystemClock.uptimeMillis();
            if (now - lastClear > 250) { lastClear = now; try { clearLayers(); } catch (Throwable ignored) { } }
            panel.getLocationInWindow(at); decor.getLocationInWindow(decorAt);
            float x = at[0] - decorAt[0], y = at[1] - decorAt[1];
            Rect r = new Rect(0, 0, panel.getWidth(), panel.getHeight());
            float rad = 0;
            boolean open = true;
            try {
                if (panel.getClipToOutline() && panel.getOutlineProvider() != null) {
                    Outline o = new Outline();
                    panel.getOutlineProvider().getOutline(panel, o);
                    Rect or = new Rect();
                    if (Boolean.TRUE.equals(Outline.class.getMethod("getRect", Rect.class).invoke(o, or))) { r.set(or); rad = (Float) Outline.class.getMethod("getRadius").invoke(o); }
                }
            } catch (Throwable ignored) { }
            open = r.bottom >= panel.getHeight();
            try { cutStrip(panel, open); } catch (Throwable ignored) { }
            float top = y + r.top, bottom = open ? decor.getHeight() : y + Math.min(r.bottom, panel.getHeight());
            RectF want = new RectF(x + r.left, top, x + r.right, bottom);
            if (!want.equals(shape) || rad != radius || open != openBottom) {
                shape.set(want); radius = rad; openBottom = open;
                setBoundsFromShape();
                invalidateSelf();
                decor.invalidate();
                if (reclears < 3) { reclears++; MAIN.postDelayed(new Runnable() { public void run() { try { clearLayers(); } catch (Throwable ignored) { } } }, 700); }
            }
        }

        void setBoundsFromShape() {
            if (blur == null) return;
            blur.setBounds(Math.round(shape.left), Math.round(shape.top), Math.round(shape.right), Math.round(shape.bottom));
            float r = radius, b = openBottom ? 0 : radius;
            try { Xp.callMethod(blur, "setCornerRadius", r, r, b, b); }
            catch (Throwable t) { try { Xp.callMethod(blur, "setCornerRadius", r); } catch (Throwable ignored) { } }
        }

        @Override public void draw(Canvas canvas) {
            if (shape.isEmpty()) return;
            boolean blurOn = blurAllowed();
            if (blurOn) { makeBlur(); if (blur != null && blur.getBounds().isEmpty()) setBoundsFromShape(); }
            try { checkLook(); } catch (Throwable ignored) { }
            float k = seeThrough();
            if (changing()) { if (!hidden && android.os.SystemClock.uptimeMillis() - shownAt < HOLD - 20) decor.postInvalidateDelayed(40); else decor.postInvalidateOnAnimation(); }
            if (blurOn && blur != null) {
                KeyStill s = still(); int col = s != null ? tone : toneNow(k);
                if (col != lastColor) { lastColor = col; try { Xp.callMethod(blur, "setColor", col); if (k == 1f) Health.solved("GboardFrost", "SteadyColor"); } catch (Throwable t) { Health.problem("GboardFrost", "SteadyColor", "The keyboard's color jumps while it opens or closes: " + t); } }
                blur.draw(canvas);
                if (s != null && k < 1f) { float b = openBottom ? 0 : radius; android.graphics.Path p = new android.graphics.Path(); p.addRoundRect(shape, new float[] { radius, radius, radius, radius, b, b, b, b }, android.graphics.Path.Direction.CW); decor.getLocationOnScreen(onScreen); s.draw(canvas, p, tone, 1f - k, onScreen[0], onScreen[1]); if (!hidden) Health.solved("GboardFrost", "Glass at once"); }
            }
            else {
                solid.setColor(tone | 0xff000000);
                float b = openBottom ? 0 : radius;
                android.graphics.Path p = new android.graphics.Path();
                p.addRoundRect(shape, new float[] { radius, radius, radius, radius, b, b, b, b }, android.graphics.Path.Direction.CW);
                canvas.drawPath(p, solid);
            }
            sheen(canvas);
            float extra = openBottom ? radius + 8 * d : 0;
            rim.draw(canvas, shape.left, shape.top, shape.right, shape.bottom + extra, radius, 255);
        }

        private final Paint sheenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float sheenTop = -1, sheenH = -1; private int sheenA = -1;
        static volatile String sSheenInfo = "";
        private void sheen(Canvas canvas) {
            if (superDark) return;
            int a = tune("pixelsuite_gboard_frost_sheen", dark ? 0x14 : 0x30);
            if (a <= 0) return;
            float h = Math.min(shape.height(), 140 * d);
            if (sheenTop != shape.top || sheenH != h || sheenA != a) {
                sheenTop = shape.top; sheenH = h; sheenA = a;
                int bh = Math.max(2, Math.round(h)), bw = 96;
                int[] px = new int[bw * bh];
                java.util.Random rnd = new java.util.Random(0x5eed);
                for (int y = 0; y < bh; y++) {
                    float t = 1f - y / (float) (bh - 1);
                    float v = a * t * t * (3 - 2 * t);
                    int lo = (int) v; float f = v - lo;
                    for (int x = 0; x < bw; x++) {
                        int al = lo + (rnd.nextFloat() < f ? 1 : 0);
                        px[y * bw + x] = (al << 24) | 0xffffff;
                    }
                }
                float worst = 0, prev = -1;
                for (int y = 0; y < bh; y++) {
                    long sum = 0; for (int x = 0; x < bw; x++) sum += px[y * bw + x] >>> 24;
                    float mean = sum / (float) bw;
                    if (prev >= 0) worst = Math.max(worst, Math.abs(mean - prev) - a * 3f / bh);
                    prev = mean;
                }
                if (worst > 1.5f) io.github.pixelsuite.Health.problem("GboardFrost", "SmoothLight", "The keyboard's top light shows steps (" + worst + ")");
                android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(px, bw, bh, android.graphics.Bitmap.Config.ARGB_8888);
                android.graphics.BitmapShader sh = new android.graphics.BitmapShader(bmp, android.graphics.Shader.TileMode.REPEAT, android.graphics.Shader.TileMode.CLAMP);
                android.graphics.Matrix m = new android.graphics.Matrix(); m.setTranslate(0, shape.top); sh.setLocalMatrix(m);
                sheenPaint.setShader(sh);
                sSheenInfo = "grain " + bw + "x" + bh + " a=" + a;

            }
            float b = openBottom ? 0 : radius;
            android.graphics.Path p = new android.graphics.Path();
            p.addRoundRect(shape, new float[] { radius, radius, radius, radius, b, b, b, b }, android.graphics.Path.Direction.CW);
            canvas.save(); canvas.clipRect(shape.left, shape.top, shape.right, shape.top + h);
            canvas.drawPath(p, sheenPaint);
            canvas.restore();
        }

        private int tune(String key, int fallback) {
            try { String v = android.provider.Settings.Global.getString(c.getContentResolver(), key); if (v != null && !v.isEmpty()) return Integer.decode(v.trim()); } catch (Throwable ignored) { }
            return fallback;
        }

        void clearLayers() {
            View panel = panel();
            if (panel == null || panel.getWidth() <= 0) return;
            walk(decor, Math.round(panel.getWidth() * 0.85f), false);
        }

        private void walk(View v, int wide, boolean inList) {
            String cls = v.getClass().getName();
            Drawable bg = v.getBackground();
            boolean nav = cls.endsWith("NavigationBarFrame");
            boolean big = !inList && v.getWidth() >= wide && v.getHeight() >= Math.round(8 * d);
            boolean key = cls.contains("SoftKeyView") || cls.endsWith("KeyView");
            if (bg != null && bg != this && (nav || (big && !key))) {
                boolean shows = bg instanceof ColorDrawable ? Color.alpha(((ColorDrawable) bg).getColor()) != 0 : safeAlpha(bg) != 0 && !Boolean.TRUE.equals(IGNORES.get(bg));
                if (!Boolean.TRUE.equals(CLEARED.get(bg)) || shows) {
                    try { Drawable m = bg.mutate(); m.setAlpha(0); if (m instanceof ColorDrawable) ((ColorDrawable) m).setColor(Color.TRANSPARENT); else if (safeAlpha(m) != 0) IGNORES.put(m, Boolean.TRUE); CLEARED.put(m, Boolean.TRUE); } catch (Throwable ignored) { }
                }
            }
            if (big && !key && v != decor) {
                float z = v.getZ();
                if (z > 0.01f && shadowOn(v)) noShadow(v);
            }
            if (v instanceof ImageView && big && !key) {
                ImageView iv = (ImageView) v;
                if (iv.getDrawable() != null && iv.getImageAlpha() != 0) iv.setImageAlpha(0);
            }
            if (key && cls.endsWith("AccessPointsBarItemSoftKeyView") && !pills(v) && v.getWidth() > 0)
                Health.problem("GboardFrost", "ToolbarShade", "A toolbar button's press shade can't be kept inside it");
            if (key) return;
            if (v instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) v;
                boolean list = inList || isList(v);
                for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), wide, list);
            }
        }

        private static boolean isList(View v) {
            if (v instanceof android.widget.AbsListView || v instanceof android.widget.ScrollView) return true;
            for (Class<?> k = v.getClass(); k != null && k != View.class; k = k.getSuperclass()) if (k.getName().endsWith("RecyclerView")) return true;
            return false;
        }

        private static boolean shadowOn(View v) {
            try {
                int a = (Integer) View.class.getMethod("getOutlineAmbientShadowColor").invoke(v);
                int s = (Integer) View.class.getMethod("getOutlineSpotShadowColor").invoke(v);
                return Color.alpha(a) != 0 || Color.alpha(s) != 0;
            } catch (Throwable t) { return v.getElevation() != 0f || v.getTranslationZ() != 0f; }
        }
        private static void noShadow(View v) {
            try {
                View.class.getMethod("setOutlineAmbientShadowColor", int.class).invoke(v, Color.TRANSPARENT);
                View.class.getMethod("setOutlineSpotShadowColor", int.class).invoke(v, Color.TRANSPARENT);
            } catch (Throwable t) { v.setElevation(0f); v.setTranslationZ(0f); }
        }

        private static int safeAlpha(Drawable d) { try { return d.getAlpha(); } catch (Throwable t) { return -1; } }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
