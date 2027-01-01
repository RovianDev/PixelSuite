package io.github.pixelsuite;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;

final class MenuGlass {
    private MenuGlass() {}
    private static final String ID = "FolderOptions";

    static int solid(View folder) {
        try {
            Object d = LauncherFeatures.get(folder, "mBackground");
            if (LauncherFeatures.frosted() && d instanceof BackdropSurface) { BackdropSurface b = (BackdropSurface) d; return b.allowed && !b.failed ? 0 : b.openColor | 0xff000000; }
            int color = 0; try { color = ((Number) LauncherFeatures.call(folder, "getBackgroundColor")).intValue(); } catch (Throwable older) { }
            if (color == 0 && d instanceof BackdropSurface) color = ((BackdropSurface) d).solid;
            else if (color == 0 && d instanceof GradientDrawable) { Object list = Xp.callMethod(d, "getColor"); color = list == null ? 0 : ((Number) Xp.callMethod(list, "getDefaultColor")).intValue(); if (color == 0) { int[] two = (int[]) Xp.callMethod(d, "getColors"); if (two != null && two.length > 0) color = two[two.length - 1]; } }
            return (color >>> 24) < 0x80 ? 0 : color;
        } catch (Throwable t) { Health.caught(t); return 0; }
    }

    static void put(MenuWindow window, View menu, View folder, int x, int y, int wide, int tall, float round, float from) {
        final Context c = menu.getContext(); int color = solid(folder); boolean glass = color == 0 && !SuperDark.inEffect(c) && FrostedSurface.blurEnabled(c); if (color == 0 && !glass) color = FrostedSurface.menuColor(c);
        View own = surface(window, menu, folder, color, x, y, wide, tall, round, false); window.come(menu, own, from, 0); check(menu, folder, own, color); if (own != null && color == 0) flash(own);
    }

    static View hold(MenuWindow window, View menu, View icon, int x, int y, int wide, int tall, boolean up, float from) {
        final Context c = menu.getContext(); boolean glass = !SuperDark.inEffect(c) && FrostedSurface.blurEnabled(c); View own = surface(window, menu, icon, glass ? 0 : FrostedSurface.holdMenuColor(c), x, y, wide, tall, 24, up); window.atBottom = up; window.come(menu, own, from, up ? tall : 0); return own;
    }

    private static View surface(final MenuWindow window, final View menu, View beside, int color, int x, int y, int wide, int tall, float round, final boolean up) {
        View glass = null; final Context c = menu.getContext();
        try { glass = glass(beside, color, x, y, wide, tall, Math.min(tall, height(menu)), round, up); Health.solved(ID, "Menu surface"); } catch (Throwable t) { Health.problem(ID, "Menu surface", "The menu of a folder looks different from the menu of an app: " + t); }
        if (glass == null) { if (color == 0) FrostedSurface.popupWindow(menu, round); else { GradientDrawable d = new GradientDrawable(); d.setColor(color | 0xff000000); d.setCornerRadius(FrostedSurface.dp(c, round)); menu.setBackground(GlassRim.over(c, d, FrostedSurface.dp(c, round))); } return null; }
        GradientDrawable clear = new GradientDrawable(); clear.setColor(Color.TRANSPARENT); clear.setCornerRadius(FrostedSurface.dp(c, round)); menu.setBackground(clear); menu.setElevation(0); final View own = glass; final int bottom = tall;
        menu.addOnLayoutChangeListener(new View.OnLayoutChangeListener() { @Override public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
            int now = b - t; if (now <= 0 || own.getHeight() == now) return; ViewGroup.LayoutParams p = own.getLayoutParams(); int by = p.height - now; p.height = now; try { if (up) LauncherFeatures.set(p, "y", ((Number) LauncherFeatures.get(p, "y")).intValue() + by); } catch (Throwable x) { Health.caught(x); }
            if (own.getHeight() > 0) { if (up) own.setTop(own.getBottom() - now); else own.setBottom(own.getTop() + now); own.invalidateOutline(); window.moved(); } own.requestLayout();
        } });
        return own;
    }

    private static int height(View menu) { View card = menu instanceof ViewGroup && ((ViewGroup) menu).getChildCount() > 0 ? ((ViewGroup) menu).getChildAt(0) : null; if (!(card instanceof ViewGroup)) return Integer.MAX_VALUE; ViewGroup g = (ViewGroup) card; int h = g.getPaddingTop() + g.getPaddingBottom(); for (int i = 0; i < g.getChildCount(); i++) h += Math.max(0, g.getChildAt(i).getLayoutParams().height); return h; }
    private static View glass(View beside, int color, int x, int y, final int wide, int room, final int tall, final float round, boolean up) throws Throwable {
        ViewGroup layer = BackdropSurface.dragLayerOf(beside); if (layer == null) return null; final Context c = beside.getContext(); final float r = FrostedSurface.dp(c, round); final boolean dark = FrostedSurface.dark(c);
        View v = new View(c); v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); v.setClickable(false);
        if ((color >>> 24) != 0xff) { BackdropSurface s = new BackdropSurface(c, round); if (color != 0) s.like(color); if (!s.allowed) return null; s.alone(v); s.bind(v); v.setBackground(s); } else { GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(r); v.setBackground(GlassRim.over(c, d, FrostedSurface.dp(c, round))); }
        v.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View w, Outline o) { o.setRoundRect(0, 0, w.getWidth(), w.getHeight(), r); o.setAlpha(dark ? 0.5f : 0.34f); } }); v.setElevation(FrostedSurface.dp(c, 10));
        int[] at = new int[2]; layer.getLocationOnScreen(at); Object p = LauncherFeatures.call(layer, "generateLayoutParams", new android.widget.FrameLayout.LayoutParams(wide, tall)); LauncherFeatures.set(p, "customPosition", true); LauncherFeatures.set(p, "ignoreInsets", true); LauncherFeatures.set(p, "x", x - at[0]); LauncherFeatures.set(p, "y", y - at[1] + (up ? room - tall : 0));
        layer.addView(v, (ViewGroup.LayoutParams) p); return v;
    }

    private static void flash(final View own) {
        final int[] early = {-1}; own.postDelayed(new Runnable() { @Override public void run() { early[0] = 0; LookCheck.panel(own, new LookCheck.Panel() { @Override public void got(int lum, int n, int c) { early[0] = lum; } }); } }, 45);
        own.postDelayed(new Runnable() { @Override public void run() { if (own.isAttachedToWindow() && own.getAlpha() > 0.99f) LookCheck.panel(own, new LookCheck.Panel() { @Override public void got(int lum, int n, int c) { if (lum < 110 || early[0] < 0) return; if (early[0] < lum / 2) Health.problem(ID, "Dark flash", "Menus flash dark as they open (" + early[0] + " instead of " + lum + ")"); else Health.solved(ID, "Dark flash"); } }); } }, 620);
    }

    private static String its(View folder) { try { Object d = LauncherFeatures.get(folder, "mBackground"); return d instanceof BackdropSurface ? ((BackdropSurface) d).look() : ""; } catch (Throwable t) { return ""; } }
    private static int off; private static int far(int a, int b) { return Math.abs((a >> 16 & 255) - (b >> 16 & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255)) + Math.abs((a & 255) - (b & 255)); }
    private static void check(final View menu, final View folder, final View glass, final int color) {
        folder.postDelayed(new Runnable() { @Override public void run() { try {
            if (!menu.isAttachedToWindow() || !folder.isAttachedToWindow()) return; final View see = glass == null ? menu : glass; final Context c = folder.getContext(); final int[] one = new int[2], two = new int[2]; folder.getLocationInWindow(one); see.getLocationInWindow(two);

            final float edge = FrostedSurface.dp(c, 7); final int[] seen = new int[3], left = {3};
            LookCheck.settled(see, edge, see.getHeight() / 2f, new LookCheck.Got() { @Override public void got(final int mine) { for (int i = 0; i < 3; i++) { final int at = i; LookCheck.settled(folder, edge, Math.max(edge * 3, Math.min(folder.getHeight() - edge * 3, folder.getHeight() * (at + 1) / 4f)), new LookCheck.Got() { @Override public void got(int its) {
                seen[at] = its; if (--left[0] > 0) return; int best = seen[0]; for (int one : seen) if (far(one, mine) < far(best, mine)) best = one;
                boolean same = LookCheck.near(best, mine, glass == null && SuperDark.inEffect(c) ? 6 : 14); if (same) { off = 0; Health.solved(ID, "Menu color"); } else if (++off == 2) Health.problem(ID, "Menu color", "The menu of a folder is " + LookCheck.hex(mine) + " and the folder " + LookCheck.hex(best) + " (" + LookCheck.look(c) + ")");
            } }); } } });
        } catch (Throwable t) { Health.caught(t); } } }, 420);
    }
}
