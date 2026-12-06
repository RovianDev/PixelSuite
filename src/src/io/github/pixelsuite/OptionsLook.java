package io.github.pixelsuite;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

final class OptionsLook {
    private OptionsLook() {}

    private static volatile long expectedAt;
    private static WeakReference<View> window = new WeakReference<View>(null);
    private static final List<Object> handles = new ArrayList<Object>();
    private static boolean inFrame;
    private static int found;
    private static float foundRadius;
    private static GlassRim rim; private static int rimMode = -1;

    static void expected() { expectedAt = android.os.SystemClock.uptimeMillis(); }

    static void install() {
        try {
            Class<?> wmg = Class.forName("android.view.WindowManagerGlobal");
            Xp.hookAllMethods(wmg, "addView", new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    try {
                        long at = expectedAt;
                        if (at == 0 || android.os.SystemClock.uptimeMillis() - at > 2000 || p.args.length == 0 || !(p.args[0] instanceof View)) return;
                        expectedAt = 0;
                        attach((View) p.args[0]);
                    } catch (Throwable t) { Health.caught(t); }
                }
            });
        } catch (Throwable t) { Health.fail(t); }

        try {
            Class<?> k = Class.forName("com.android.launcher3.touch.WorkspaceTouchListener", false, LauncherFeatures.loader);
            for (java.lang.reflect.Method m : k.getDeclaredMethods()) if (m.getName().equals("onLongPress")) Xp.hookMethod(m, new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) { expected(); }
            });
        } catch (Throwable notHere) { Health.trace("OptionsLook", "home menu: no long-press listener in this launcher (" + notHere.getClass().getSimpleName() + ")"); }
    }

    private static synchronized void attach(final View root) {

        try { android.app.Activity a = LauncherFeatures.activity.get(); if (a != null && a.getWindow() != null && a.getWindow().peekDecorView() == root) return; } catch (Throwable ignored) { }
        detach();
        final Context c = root.getContext();
        root.postDelayed(new Runnable() { @Override public void run() { if (window.get() == root) { Health.trace("OptionsLook", "home menu: window still open after a minute, look hooks removed"); detach(); } } }, 60000);
        window = new WeakReference<View>(root);
        found = 0; foundRadius = 0f;
        try {
            handles.addAll(Xp.hookAllMethods(Class.forName("android.view.ViewRootImpl"), "performDraw", new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) {
                    try { View w = window.get(); inFrame = w != null && Xp.callMethod(p.thisObject, "getView") == w; } catch (Throwable t) { inFrame = false; }
                }
                @Override protected void afterHookedMethod(Xp.Param p) { inFrame = false; }
            }));
            for (String name : new String[]{"android.graphics.BaseRecordingCanvas", "android.graphics.Canvas"}) {
                try {
                    Class<?> k = Class.forName(name);
                    try { add(k.getDeclaredMethod("drawRoundRect", float.class, float.class, float.class, float.class, float.class, float.class, Paint.class), new Fill(0)); } catch (NoSuchMethodException ignored) { }
                    try { add(k.getDeclaredMethod("drawRoundRect", RectF.class, float.class, float.class, Paint.class), new Fill(1)); } catch (NoSuchMethodException ignored) { }
                    try { add(k.getDeclaredMethod("drawRect", float.class, float.class, float.class, float.class, Paint.class), new Fill(2)); } catch (NoSuchMethodException ignored) { }
                } catch (ClassNotFoundException ignored) { }
            }
        } catch (Throwable t) { Health.caught(t); }
        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { }
            @Override public void onViewDetachedFromWindow(View v) { v.removeOnAttachStateChangeListener(this); if (window.get() == v) detach(); }
        });
        root.postDelayed(new Runnable() { @Override public void run() { if (window.get() == root && !root.isAttachedToWindow()) detach(); } }, 4000);
        root.postDelayed(new Runnable() { @Override public void run() {
            try {
                if (window.get() != root || !root.isAttachedToWindow()) return;
                View panel = panel(root);
                if (panel == null) { Health.trace("OptionsLook", "home menu: no menu panel found in the window that opened, look left as it is"); return; }
                Health.trace("OptionsLook", "home menu: panel " + panel.getWidth() + "x" + panel.getHeight() + ", painted " + found + " time(s), " + LookCheck.look(c));
                float d = c.getResources().getDisplayMetrics().density;
                LookCheck.surface(panel, 6 * d, panel.getHeight() / 2f, FrostedSurface.holdMenuColor(c), "OptionsLook", "Home screen menu");
            } catch (Throwable t) { Health.caught(t); }
        } }, 650);
    }

    private static void add(java.lang.reflect.Method m, Xp.Callback cb) { Object h = Xp.hookMethod(m, cb); if (h != null) handles.add(h); }

    private static synchronized void detach() {
        for (Object h : handles) try { if (h instanceof io.github.libxposed.api.XposedInterface.HookHandle) ((io.github.libxposed.api.XposedInterface.HookHandle) h).unhook(); } catch (Throwable ignored) { }
        handles.clear();
        window = new WeakReference<View>(null);
        inFrame = false;
    }

    private static View panel(View v) {
        if (v.getVisibility() == View.VISIBLE && v.getWidth() > 0 && v.getClass().getName().contains("ComposeView")) return v;
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { View hit = panel(g.getChildAt(i)); if (hit != null) return hit; } }
        return null;
    }

    static int tone(Context c) {
        if (SuperDark.inEffect(c)) return FrostedSurface.SUPER_DARK_MENU;
        if (SurfaceStyle.get(c) == SurfaceStyle.FROSTED && FrostedSurface.blurEnabled(c)) return FrostedSurface.colors(c)[0];
        return FrostedSurface.holdMenuColor(c);
    }

    private static final class Fill extends Xp.Callback {
        final int kind;
        Fill(int kind) { this.kind = kind; }
        private final ThreadLocal<Object[]> changed = new ThreadLocal<Object[]>();

        @Override protected void beforeHookedMethod(Xp.Param p) {
            if (!inFrame) return;
            try {
                View root = window.get(); if (root == null) return;
                View panel = panel(root); if (panel == null) return;
                Paint paint = (Paint) p.args[kind == 1 ? 3 : kind == 0 ? 6 : 4];
                if (paint == null || paint.getStyle() != Paint.Style.FILL || paint.getShader() != null || (paint.getColor() >>> 24) < 0x20) return;
                float l, t, r, b, rx = 0f;
                if (kind == 1) { RectF box = (RectF) p.args[0]; if (box == null) return; l = box.left; t = box.top; r = box.right; b = box.bottom; rx = (Float) p.args[1]; }
                else { l = (Float) p.args[0]; t = (Float) p.args[1]; r = (Float) p.args[2]; b = (Float) p.args[3]; if (kind == 0) rx = (Float) p.args[4]; }
                float w = r - l, h = b - t, pw = panel.getWidth(), ph = panel.getHeight();
                if (pw <= 0 || ph <= 0 || w < pw * 0.8f || w > pw + 4 || h < ph * 0.6f || h > ph + 4) return;
                Context c = root.getContext();
                if (rx > 0f) foundRadius = rx;
                int was = paint.getColor(), now = tone(c);
                found++;
                if (was != now) paint.setColor(now);
                changed.set(new Object[]{paint, was, new float[]{l, t, r, b, rx > 0f ? rx : foundRadius > 0f ? foundRadius : 28f * c.getResources().getDisplayMetrics().density}});
            } catch (Throwable t) { Health.caught(t); }
        }

        @Override protected void afterHookedMethod(Xp.Param p) {
            Object[] ch = changed.get();
            if (ch == null) return;
            changed.remove();
            try { ((Paint) ch[0]).setColor((Integer) ch[1]); } catch (Throwable ignored) { }
            try {
                View root = window.get(); if (root == null) return;
                Context c = root.getContext();
                float[] k = (float[]) ch[2];
                Canvas canvas = (Canvas) p.thisObject;
                float rad = Math.min(k[4], Math.min(k[2] - k[0], k[3] - k[1]) / 2f);
                if (SuperDark.inEffect(c)) { DarkChips.drawRim(canvas, k[0], k[1], k[2], k[3], rad, 255); return; }
                int mode = GlassRim.mode(c);
                if (mode == GlassRim.NONE) return;
                if (rim == null || rimMode != mode) { rim = new GlassRim(rad, 1.5f * c.getResources().getDisplayMetrics().density, mode == GlassRim.DARK); rimMode = mode; }
                rim.draw(canvas, k[0], k[1], k[2], k[3], rad, 255);
            } catch (Throwable t) { Health.caught(t); }
        }
    }
}
