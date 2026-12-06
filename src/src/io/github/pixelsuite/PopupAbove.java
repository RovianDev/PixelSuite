package io.github.pixelsuite;

import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

final class PopupAbove {
    private PopupAbove() {}

    private static boolean tighten(ViewGroup popup) throws Exception {
        View layer = (View) popup.getParent(); if (layer == null) return false;
        Rect target = new Rect();
        Xp.callMethod(popup, "getTargetObjectLocation", target);
        int top = 0; try { Rect insets = (Rect) Xp.callMethod(layer, "getInsets"); top = insets.top; } catch (Throwable ignored) { }
        popup.measure(0, 0);
        int extra = 0;
        try { extra += ((Number) Xp.callMethod(popup, "getExtraVerticalOffset")).intValue(); } catch (Throwable ignored) { }
        try { extra += ((Number) Xp.getObjectField(popup, "mArrowHeight")).intValue() + ((Number) Xp.getObjectField(popup, "mArrowOffsetVertical")).intValue(); } catch (Throwable ignored) { }
        try {
            int visible = 0; for (int i = 0; i < popup.getChildCount(); i++) if (popup.getChildAt(i).getVisibility() == View.VISIBLE) visible++;
            extra += Math.max(0, visible - 1) * ((Number) Xp.getObjectField(popup, "mChildContainerMargin")).intValue();
        } catch (Throwable ignored) { }
        int needed = popup.getMeasuredHeight() + extra;
        int room = target.top - layer.getTop() - top - 2;
        if (needed <= room) return false;
        int rows = DrawerPopupLayout.countRows(popup);
        if (rows <= 0) return false;
        int current = rowHeight(popup);
        if (current <= 0) return false;
        float d = popup.getResources().getDisplayMetrics().density;
        int fit = Math.max(Math.round(38 * d), current - (int) Math.ceil((needed - room) / (double) rows));
        if (fit >= current) return false;
        DrawerPopupLayout.fitRows(popup, fit);
        popup.requestLayout();
        return true;
    }
    private static int rowHeight(View v) {
        if (LauncherFeatures.type("shortcuts.DeepShortcutView").isInstance(v)) return v.getVisibility() == View.GONE ? 0 : v.getMeasuredHeight();
        int best = 0;
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) best = Math.max(best, rowHeight(g.getChildAt(i))); }
        return best;
    }

    private static java.lang.reflect.Method orientMethod; private static boolean orientLooked;
    static boolean orient(Object popup) {
        try {
            if (!orientLooked) {
                orientLooked = true;
                java.lang.reflect.Method best = null;
                for (Class<?> k = popup.getClass(); k != null && k != View.class && best == null; k = k.getSuperclass())
                    for (java.lang.reflect.Method m : k.getDeclaredMethods()) {

                        if (!m.getName().equals("orientAboutObject") && !m.getName().startsWith("orientAboutObject$")) continue;
                        boolean ok = true; for (Class<?> t : m.getParameterTypes()) if (t != boolean.class && t != int.class) ok = false;
                        if (ok && (best == null || m.getParameterTypes().length < best.getParameterTypes().length)) best = m;
                    }
                if (best != null) best.setAccessible(true);
                orientMethod = best;
                if (best == null) Health.problem("PopupAbove", "launcher placing not found", "the launcher's orientAboutObject wasn't found; a hold menu can't be placed again after it changes size");
            }
            if (orientMethod == null) return false;
            Object[] args = new Object[orientMethod.getParameterTypes().length];
            Class<?>[] types = orientMethod.getParameterTypes();
            for (int i = 0; i < args.length; i++) args[i] = types[i] == int.class ? (Object) Integer.valueOf(0) : Boolean.TRUE;
            orientMethod.invoke(popup, args);
            return true;
        } catch (Throwable t) { Health.caught(t); return false; }
    }

    static void clearOtherMargin(ViewGroup popup) {
        try { if (Xp.getAdditionalInstanceField(popup, "pixelsuite_above_y") != null) { Xp.setAdditionalInstanceField(popup, "pixelsuite_above_y", null); popup.setTranslationY(0f); } } catch (Throwable ignored) { }
        int gravity = ((Number) Xp.getObjectField(popup, "mGravity")).intValue();
        boolean centred = (gravity & 0x70) == 16;
        boolean above = Boolean.TRUE.equals(Xp.getObjectField(popup, "mIsAboveIcon"));
        clear(popup.getLayoutParams(), above, centred);
        try { View arrow = (View) Xp.getObjectField(popup, "mArrow"); if (arrow != null) clear(arrow.getLayoutParams(), above, centred); } catch (Throwable ignored) { }
    }
    private static void clear(ViewGroup.LayoutParams lp, boolean above, boolean centred) {
        if (!(lp instanceof FrameLayout.LayoutParams)) return;
        FrameLayout.LayoutParams f = (FrameLayout.LayoutParams) lp;
        if (centred || above) f.topMargin = 0;
        if (centred || !above) f.bottomMargin = 0;
    }

    private static boolean launcherFits(ViewGroup popup, Rect target, int top, int limit) {
        int gravity = ((Number) Xp.getObjectField(popup, "mGravity")).intValue();
        if ((gravity & 0x70) == 16) return false;
        int h = popup.getMeasuredHeight();
        boolean above = Boolean.TRUE.equals(Xp.getObjectField(popup, "mIsAboveIcon"));
        return above ? target.top - h >= top - 1 : target.bottom + h <= limit + 1;
    }

    static void place(ViewGroup popup) throws Exception {
        if (!LauncherFeatures.type("popup.PopupContainer").isInstance(popup)) return;
        if (!orient(popup)) return;
        Rect target = new Rect();
        Xp.callMethod(popup, "getTargetObjectLocation", target);
        View layer = (View) popup.getParent(); if (layer == null) return;
        int top = 0, bottom = 0; try { Rect insets = (Rect) Xp.callMethod(layer, "getInsets"); top = insets.top; bottom = insets.bottom; } catch (Throwable error) { Health.caught(error); }
        int limit = layer.getHeight() - bottom;

        if (launcherFits(popup, target, top, limit)) return;
        if (tighten(popup)) {
            orient(popup);
            if (launcherFits(popup, target, top, limit)) return;
        }
        int h = popup.getMeasuredHeight();
        int gap = Math.round(8 * popup.getResources().getDisplayMetrics().density);
        boolean below = target.top - gap - h < top && limit > 0 && target.bottom + gap + h <= limit;
        int y = below ? target.bottom + gap : Math.max(top, target.top - gap - h);
        Xp.setObjectField(popup, "mGravity", 0);
        ViewGroup.LayoutParams lp = popup.getLayoutParams();
        if (lp instanceof FrameLayout.LayoutParams) { ((FrameLayout.LayoutParams) lp).gravity = 48; ((FrameLayout.LayoutParams) lp).topMargin = y; ((FrameLayout.LayoutParams) lp).bottomMargin = 0; popup.setLayoutParams(lp); }

        Xp.setAdditionalInstanceField(popup, "pixelsuite_above_y", below ? new int[]{y} : new int[]{target.top - gap, top});
        popup.setTranslationY(popup.isLaidOut() ? y - popup.getTop() : 0f);
        Health.trace("PopupAbove", "menu: placed by Pixel Suite " + (below ? "under" : "above") + " its icon, y " + y + ", height " + h + ", icon " + target.top + "-" + target.bottom + ", screen " + top + "-" + limit);
        if (Xp.getAdditionalInstanceField(popup, "pixelsuite_above_watch") == null) {
            Xp.setAdditionalInstanceField(popup, "pixelsuite_above_watch", Boolean.TRUE);
            popup.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                @Override public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                    try {
                        if (MenuSection.holds(v)) return;
                        Object want = Xp.getAdditionalInstanceField(v, "pixelsuite_above_y");
                        if (!(want instanceof int[])) return;
                        int[] k = (int[]) want;
                        float shift = (k.length == 1 ? k[0] : Math.max(k[1], k[0] - (b - t))) - t;
                        if (v.getTranslationY() != shift) v.setTranslationY(shift);
                    } catch (Throwable error) { Health.caught(error); }
                }
            });
        }
        Xp.setObjectField(popup, "mIsAboveIcon", below ? Boolean.FALSE : Boolean.TRUE);
        try { final View arrow = (View) Xp.getObjectField(popup, "mArrow"); if (arrow != null) popup.post(new Runnable() { public void run() { arrow.setVisibility(View.INVISIBLE); } }); } catch (Throwable error) { Health.caught(error); }
    }

    static boolean ours(Object popup) {
        try { return Xp.getAdditionalInstanceField(popup, "pixelsuite_above_y") != null; } catch (Throwable error) { return false; }
    }

    static void settle(final ViewGroup popup) {
        try {
            if (!LauncherFeatures.type("popup.PopupContainer").isInstance(popup)) return;
            if (Xp.getAdditionalInstanceField(popup, "pixelsuite_settle") != null) return;
            final long start = android.os.SystemClock.uptimeMillis();
            final int[] runs = {0};
            Xp.setAdditionalInstanceField(popup, "pixelsuite_settle", Boolean.TRUE);
            popup.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                @Override public void onLayoutChange(final View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                    try {
                        if (android.os.SystemClock.uptimeMillis() - start > 700 || runs[0] >= 3 || (b - t) == (ob - ot) || !(v.getParent() instanceof View)) return;
                        if (MenuSection.holds(v)) return;
                        View layer = (View) v.getParent();
                        int top = 0, bottom = 0; try { Rect insets = (Rect) Xp.callMethod(layer, "getInsets"); top = insets.top; bottom = insets.bottom; } catch (Throwable error) { Health.caught(error); }
                        float mt = t + v.getTranslationY(), mb = b + v.getTranslationY();
                        if (mt >= top - 1 && mb <= layer.getHeight() - bottom + 1) return;
                        runs[0]++;
                        final String was = Math.round(mt) + "-" + Math.round(mb);
                        v.post(new Runnable() { public void run() {
                            try {
                                if (!v.isAttachedToWindow()) return;
                                place((ViewGroup) v); v.requestLayout();
                                Health.trace("PopupAbove", "menu: grew off the screen while opening (" + was + "), placed again");
                            } catch (Throwable error) { Health.caught(error); }
                        } });
                    } catch (Throwable error) { Health.caught(error); }
                }
            });
        } catch (Throwable error) { Health.caught(error); }
    }
}
