package io.github.pixelsuite;

import android.app.Activity;
import android.view.View;
import android.view.ViewGroup;

final class HeldIcon {
    private HeldIcon() {}

    static void lift(final Object popup) {
        try {
            final View menu = (View) popup;
            for (final int delay : new int[]{0, 60, 160, 320}) menu.postDelayed(new Runnable() { @Override public void run() {
                try {
                    if (!(menu.getParent() instanceof ViewGroup)) return;
                    ViewGroup layer = (ViewGroup) menu.getParent();
                    for (int i = 0; i < layer.getChildCount(); i++) {
                        View c = layer.getChildAt(i);
                        if (!BackdropSurface.isDragView(c)) continue;
                        android.graphics.Rect a = new android.graphics.Rect(), b = new android.graphics.Rect();
                        c.getHitRect(a); menu.getHitRect(b);
                        if (!android.graphics.Rect.intersects(a, b) || c.getZ() > menu.getZ()) continue;
                        c.setOutlineProvider(null);
                        c.setTranslationZ(menu.getZ() - c.getElevation() + 1f);
                    }
                } catch (Throwable ignored) { }
            } }, delay);
        } catch (Throwable ignored) { }
    }

    static void closed(final Object popup) {
        try {
            final Activity a = LauncherFeatures.activity.get();
            if (a == null) return;
            final Object info = LauncherFeatures.get(popup, "itemInfo");
            final ViewGroup layer = (ViewGroup) LauncherFeatures.call(a, "getDragLayer");
            layer.postDelayed(new Runnable() { @Override public void run() {
                try {
                    boolean dragging = false;
                    try { dragging = Boolean.TRUE.equals(LauncherFeatures.call(LauncherFeatures.get(a, "mDragController"), "isDragging")); } catch (Throwable ignored) { }
                    View folder = null;
                    for (int i = layer.getChildCount() - 1; i >= 0; i--) { View c = layer.getChildAt(i); if (LauncherFeatures.type("folder.Folder").isInstance(c) && c.isShown()) { folder = c; break; } }
                    View icon = folder == null ? null : find(folder, info);
                    if (!dragging && icon != null && icon.getVisibility() != View.VISIBLE) icon.setVisibility(View.VISIBLE);
                } catch (Throwable ignored) { }
            } }, 120);
        } catch (Throwable ignored) { }
    }

    private static View find(View v, Object info) {
        if (v.getTag() == info) return v;
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { View hit = find(g.getChildAt(i), info); if (hit != null) return hit; } }
        return null;
    }
}
