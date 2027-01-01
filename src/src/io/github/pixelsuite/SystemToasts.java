package io.github.pixelsuite;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import java.lang.reflect.Field;

final class SystemToasts {
    private SystemToasts() {}

    static final String KEY = "pixelsuite_toast_position";
    static final int TOP = 0, MIDDLE = 1, BOTTOM = 2;

    static int position(View v) {
        try {
            String value = android.provider.Settings.Secure.getString(v.getContext().getContentResolver(), KEY);
            if ("middle".equals(value)) return MIDDLE;
            if ("bottom".equals(value)) return BOTTOM;
        } catch (Throwable ignored) { }
        return TOP;
    }
    static int gravity(int where) { return where == MIDDLE ? Gravity.CENTER : Gravity.TOP | Gravity.CENTER_HORIZONTAL; }
    static int offset(View v, int where) { return where == MIDDLE ? 0 : TOP_DP(v); }

    static int TOP_DP(View v) { return dp(v, 98) - statusBar(v) - dp(v, 22); }

    static void install(ClassLoader cl) { install(); }

    private static Class<?> sPresenterClass;
    private static Field sParams, sManager;
    private static synchronized boolean fields(Class<?> presenter) {
        if (sPresenterClass == presenter) return sParams != null && sManager != null;
        sPresenterClass = presenter; sParams = null; sManager = null;
        for (Class<?> c = presenter; c != null && (sParams == null || sManager == null); c = c.getSuperclass())
            for (Field f : c.getDeclaredFields()) {
                if (sParams == null && f.getType() == android.view.WindowManager.LayoutParams.class) { f.setAccessible(true); sParams = f; }
                else if (sManager == null && android.view.WindowManager.class.isAssignableFrom(f.getType())) { f.setAccessible(true); sManager = f; }
            }
        return sParams != null && sManager != null;
    }

    static void install() {
        try {
            Class<?> presenter = Class.forName("android.widget.ToastPresenter");
            Xp.hookAllMethods(presenter, "show", new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) {
                    try {
                        int view = -1;
                        for (int i = 0; i < p.args.length; i++) if (p.args[i] instanceof View) { view = i; break; }
                        if (view < 0) return;
                        int ints = 0, gravity = -1, y = -1;
                        for (int i = view + 1; i < p.args.length; i++) {
                            if (!(p.args[i] instanceof Integer)) continue;
                            ints++;
                            if (ints == 2) gravity = i; else if (ints == 4) { y = i; break; }
                        }
                        View v = (View) p.args[view];
                        frost(v);
                        if (gravity < 0 || y < 0) return;
                        int where = position(v);
                        if (where == BOTTOM) return;
                        p.args[gravity] = gravity(where);
                        p.args[y] = offset(v, where);
                    } catch (Throwable ignored) { }
                }
                @Override protected void afterHookedMethod(Xp.Param p) {
                    try {
                        View v = null; for (Object a : p.args) if (a instanceof View) { v = (View) a; break; }
                        if (v == null || !v.isAttachedToWindow() || !fields(p.thisObject.getClass())) return;
                        android.view.WindowManager.LayoutParams lp = (android.view.WindowManager.LayoutParams) sParams.get(p.thisObject);
                        Object wm = sManager.get(p.thisObject);
                        if (lp == null || wm == null) return;
                        int where = position(v);
                        if (where == BOTTOM) return;
                        int g = gravity(where), y = offset(v, where);
                        if (lp.gravity == g && lp.y == y) return;
                        lp.gravity = g; lp.y = y;
                        ((android.view.WindowManager) wm).updateViewLayout(v, lp);
                    } catch (Throwable error) { Health.caught(error); }
                }
            });
        } catch (Throwable error) { Health.caught(error); }
    }

    static void frost(View v) {
        if (!SurfaceStyle.restyled(v.getContext())) return;
        android.widget.TextView msg = message(v);
        if (msg != null && msg.getTag(0x7f5c0001) == null) {
            final android.widget.TextView t = msg; t.setTag(0x7f5c0001, Boolean.TRUE);
            t.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() {
                @Override public boolean onPreDraw() {
                    if (t.getLayout() == null) return true;
                    t.getViewTreeObserver().removeOnPreDrawListener(this);
                    if (t.getLineCount() < 2) return true;
                    t.setGravity(android.view.Gravity.CENTER); t.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
                    return false;
                }
            });
        }
        View pill = pill(v);
        if (pill == null || pill.getBackground() instanceof PillFrost) return;
        pill.setPaddingRelative(dp(v, 16), dp(v, 10), dp(v, 16), dp(v, 10));
        PillFrost.apply(pill, v, false);
        for (View at = pill; at != null; at = at != v && at.getParent() instanceof View ? (View) at.getParent() : null) clean(at);
    }

    static void clean(final View pill) {
        final float[] was = {-1};
        final android.view.ViewOutlineProvider base = pill.getOutlineProvider() == null ? android.view.ViewOutlineProvider.BACKGROUND : pill.getOutlineProvider();
        final android.view.ViewOutlineProvider mine = new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View at, android.graphics.Outline o) { base.getOutline(at, o); o.setAlpha(o.getAlpha() * shade(at)); }
        };
        pill.setOutlineProvider(mine);
        final android.view.ViewTreeObserver.OnPreDrawListener each = () -> {
            float now = shade(pill); if (now == was[0]) return true; was[0] = now; pill.invalidateOutline();
            if (pill.getOutlineProvider() == mine) Health.solved("SystemToasts", "One color"); else Health.problem("SystemToasts", "One color", "A toast looks gray for a moment while it comes in");
            return true;
        };
        View.OnAttachStateChangeListener on = new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View at) { pill.getViewTreeObserver().addOnPreDrawListener(each); }
            @Override public void onViewDetachedFromWindow(View at) { pill.getViewTreeObserver().removeOnPreDrawListener(each); }
        };
        pill.addOnAttachStateChangeListener(on); if (pill.isAttachedToWindow()) on.onViewAttachedToWindow(pill);
    }
    private static float shade(View at) {
        float a = 1; for (View v = at; v != null; v = v.getParent() instanceof View ? (View) v.getParent() : null) a *= v.getAlpha();
        return Math.max(0, Math.min(1, (a - .8f) / .2f));
    }

    static View pill(View v) {
        android.widget.TextView text = message(v);
        if (text != null) {
            for (View at = text; at != null; at = at != v && at.getParent() instanceof View ? (View) at.getParent() : null)
                if (shows(at.getBackground())) return at;
        }
        return first(v);
    }

    static View first(View v) {
        if (v.getBackground() != null) return v;
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { View f = first(g.getChildAt(i)); if (f != null) return f; } }
        return null;
    }

    static android.widget.TextView message(View v) {
        if (v instanceof android.widget.TextView && ((android.widget.TextView) v).getText() != null && ((android.widget.TextView) v).getText().length() > 0) return (android.widget.TextView) v;
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { android.widget.TextView t = message(g.getChildAt(i)); if (t != null) return t; } }
        return null;
    }

    static boolean shows(android.graphics.drawable.Drawable d) {
        if (d == null) return false;
        if (d instanceof android.graphics.drawable.ColorDrawable) return (((android.graphics.drawable.ColorDrawable) d).getColor() >>> 24) != 0;
        return true;
    }

    static int statusBar(View v) {
        int id = v.getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id == 0 ? dp(v, 32) : v.getResources().getDimensionPixelSize(id);
    }
    static int dp(View v, float d) { return Math.round(d * v.getResources().getDisplayMetrics().density); }
}
