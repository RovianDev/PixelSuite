package io.github.pixelsuite;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

final class MenuCheck {
    private MenuCheck() {}

    static List<View> single(Object popup, List<View> rows) {
        ArrayList<View> out = new ArrayList<View>();
        try {
            HashSet<String> seen = new HashSet<String>();
            for (View row : rows) {
                Object tag = row.getTag();
                String title = title(row);
                if ((tag instanceof String && !seen.add("tag:" + tag)) || (title != null && !seen.add(title))) {
                    Health.problem("MenuSection", "rows listed twice", "\"" + title + "\" (" + tag + ") came twice for one menu; one was left out");
                    continue;
                }
                out.add(row);
            }
            Object legacy = null;
            try { legacy = LauncherFeatures.get(popup, "systemShortcutContainer"); } catch (Throwable ignored) { }
            if (legacy instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) legacy;
                ArrayList<View> twice = new ArrayList<View>();
                for (int i = 0; i < g.getChildCount(); i++) {
                    View v = g.getChildAt(i); Object t = v.getTag();
                    if (t instanceof String && ((String) t).startsWith("pixelsuite_") && !rows.contains(v) && seen.contains("tag:" + t)) twice.add(v);
                }
                if (!twice.isEmpty()) {
                    for (View v : twice) g.removeView(v);
                    Health.problem("MenuSection", "rows listed twice", twice.size() + " of Pixel Suite's rows were also in the launcher's own row list (old menu path); those copies were removed");
                }
            }
            return out;
        } catch (Throwable t) { Health.caught(t); return rows; }
    }

    static String title(View row) {
        try { Object t = LauncherFeatures.get(row, "mBubbleText"); if (t instanceof TextView) return ((TextView) t).getText().toString(); } catch (Throwable ignored) { }
        return null;
    }

    static String textOverIcon(View row) {
        try {
            Object t = LauncherFeatures.get(row, "mBubbleText"), i = LauncherFeatures.get(row, "mIconView");
            if (!(t instanceof TextView) || !(i instanceof View)) return null;
            TextView label = (TextView) t; View icon = (View) i;
            if (label.getWidth() <= 0 || icon.getWidth() <= 0 || icon.getVisibility() != View.VISIBLE || label.getLayout() == null || label.getLayout().getLineCount() == 0) return null;
            float base = label.getLeft() + label.getTotalPaddingLeft() - label.getScrollX();
            float x0 = base + label.getLayout().getLineLeft(0), x1 = base + label.getLayout().getLineRight(0);
            if (x1 - x0 < 1f) return null;
            if (x0 < icon.getRight() - 1 && x1 > icon.getLeft() + 1) return "\"" + label.getText() + "\": text " + Math.round(x0) + "-" + Math.round(x1) + " over icon " + icon.getLeft() + "-" + icon.getRight();
        } catch (Throwable ignored) { }
        return null;
    }

    static void later(final Object popup, final MenuSection.Section s, final String when) {
        try {
            final View menu = (View) popup;
            Object pending = Xp.getAdditionalInstanceField(popup, "pixelsuite_menu_check");
            if (pending instanceof Runnable) menu.removeCallbacks((Runnable) pending);
            final int[] tries = {0};
            Runnable r = new Runnable() { @Override public void run() {
                try {
                    if (!menu.isAttachedToWindow() || !s.isAttachedToWindow()) return;
                    boolean moving = s.busy() || menu.getAlpha() < 0.99f || Math.abs(menu.getScaleX() - 1f) > 0.01f || Math.abs(menu.getScaleY() - 1f) > 0.01f;
                    try { moving |= ((Number) View.class.getMethod("getTransitionAlpha").invoke(menu)).floatValue() < 0.99f; } catch (Throwable ignored) { }
                    if (moving) { if (++tries[0] <= 3) menu.postDelayed(this, 260); return; }
                    check((ViewGroup) menu, s, when);
                } catch (Throwable t) { Health.caught(t); }
            } };
            Xp.setAdditionalInstanceField(popup, "pixelsuite_menu_check", r);
            menu.postDelayed(r, 520);
        } catch (Throwable t) { Health.caught(t); }
    }

    private static void check(final ViewGroup menu, final MenuSection.Section s, String when) {
        final Context c = menu.getContext();
        final boolean one = ComposeMenu.onePanel();
        final String look = LookCheck.look(c) + (one ? ", One panel" : "") + ", " + when;
        float d = c.getResources().getDisplayMetrics().density;

        String why = s.overflow(0);
        if (why != null) {
            String where = ""; boolean couldFit = true;
            try {
                ViewGroup layer = (ViewGroup) menu.getParent();
                android.graphics.Rect in = (android.graphics.Rect) Xp.callMethod(layer, "getInsets");
                android.graphics.Rect icon = DrawerPopupLayout.iconRect(menu, layer);
                couldFit = menu.getHeight() <= layer.getHeight() - in.top - in.bottom;
                where = "; menu " + Math.round(menu.getTop() + menu.getTranslationY()) + "-" + Math.round(menu.getBottom() + menu.getTranslationY()) + ", screen " + in.top + "-" + (layer.getHeight() - in.bottom) + (icon == null ? "" : ", icon " + icon.top + "-" + icon.bottom);
            } catch (Throwable ignored) { }

            if (couldFit) Health.problem("MenuSection", "menu " + why, "the menu " + why + where + " (" + look + ")");
            else Health.trace("MenuSection", "menu: taller than the screen" + where + " (" + look + ")");
        }

        HashSet<String> titles = new HashSet<String>();
        for (int i = 0; i < s.body.getChildCount(); i++) {
            View row = s.body.getChildAt(i);
            String t = title(row);
            if (t != null && !titles.add(t)) Health.problem("MenuSection", "rows listed twice", "\"" + t + "\" is in the Pixel Suite section twice (" + look + ")");
            if (s.open) { String over = textOverIcon(row); if (over != null) Health.problem("MenuSection", "row text over its icon", over + (row.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL ? ", right-to-left" : "") + " (" + look + ")"); }
        }
        try {
            Object listed = Xp.getAdditionalInstanceField(menu, "pixelsuite_compose_labels");
            if (listed instanceof java.util.Set) for (String t : titles) if (((java.util.Set<?>) listed).contains(t)) Health.problem("MenuSection", "rows listed twice", "\"" + t + "\" is in the Pixel Suite section and in the launcher's list (" + look + ")");
        } catch (Throwable ignored) { }

        final float x = 6 * d, y = 26 * d;
        final int want = FrostedSurface.holdMenuColor(c);
        final boolean flat = LookCheck.solid(c);
        LookCheck.settled(s, x, y, new LookCheck.Got() { @Override public void got(final int section) {
            if (!s.isAttachedToWindow()) return;
            if ((section >>> 24) < 0x28) { Health.problem("MenuSection", "section not painted", "the Pixel Suite section has no card on screen: its rows are drawn over what is behind the menu (" + look + ")"); return; }
            if (flat && !LookCheck.near(section, want, 16)) Health.problem("MenuSection", "section colour", "the Pixel Suite section is " + LookCheck.hex(section) + " on screen, " + LookCheck.hex(want) + " expected (" + look + ")");
            if (one || !flat) return;

            View card = null;
            for (int i = 0; i < menu.getChildCount(); i++) { View v = menu.getChildAt(i); if (v != s && v.getVisibility() == View.VISIBLE && v.getHeight() >= 52 * c.getResources().getDisplayMetrics().density && v.getClass().getName().contains("ComposeView")) { card = v; break; } }
            if (card == null) return;
            LookCheck.settled(card, x, y, new LookCheck.Got() { @Override public void got(int stock) {

                if ((stock >>> 24) >= 0xC0 && (section >>> 24) >= 0xC0 && !LookCheck.near(section, stock, 18)) Health.problem("ComposeMenu", "cards in two colours", "one menu, two card colours: Pixel Suite section " + LookCheck.hex(section) + ", launcher card " + LookCheck.hex(stock) + " (" + look + ")");
            } });
        } });
    }
}
