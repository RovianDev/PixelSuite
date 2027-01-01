package io.github.pixelsuite;

import android.view.View;
import android.view.animation.PathInterpolator;

import java.lang.ref.WeakReference;
import java.util.ArrayList;

final class AutoBackKey {
    private AutoBackKey() {}
    static final String KEY = "pixelsuite_x_auto_back", HEALTH = "kit_auto_back";
    private static boolean sGlides; private static final ArrayList<WeakReference<View>> sBars = new ArrayList<WeakReference<View>>();

    static void hook(final PixelKit.Kit k) throws Throwable {
        k.after("com.google.android.apps.auto.components.system.statusbar.GhTextClock", "onAttachedToWindow", 0, p -> { final View clock = (View) p.thisObject; clock.post(() -> bar(clock.getRootView())); });
    }
    private static View box(View root, String id) { int i = root.getResources().getIdentifier(id, "id", AutoAny.CAR); View v = i == 0 ? null : root.findViewById(i); return v == null || !(v.getParent() instanceof View) ? null : (View) v.getParent(); }
    private static void bar(View root) {
        for (int i = sBars.size() - 1; i >= 0; i--) { View v = sBars.get(i).get(); if (v == root) return; if (v == null || !v.isAttachedToWindow()) sBars.remove(i); }
        View back = box(root, "native_app_back_icon"), dots = box(root, "native_app_exit_icon"); if (back == null || dots == null) { if (box(root, "launcher_and_dashboard_icon") != null) Health.problem(HEALTH, "Place", "The back button isn't above the dots: this Android Auto changed"); return; }
        sBars.add(new WeakReference<View>(root)); View.OnLayoutChangeListener moved = (v, l, t, r, b, l2, t2, r2, b2) -> { if (l != l2 || t != t2 || r != r2 || b != b2) place(root, false); }; back.addOnLayoutChangeListener(moved); dots.addOnLayoutChangeListener(moved); root.getViewTreeObserver().addOnGlobalLayoutListener(() -> place(root, false));   place(root, false);
    }

    static void live() { for (WeakReference<View> w : sBars) { View v = w.get(); if (v != null && v.isAttachedToWindow()) v.post(() -> place(v, true)); } }
    private static void place(View root, boolean glide) {
        View back = box(root, "native_app_back_icon"), dots = box(root, "native_app_exit_icon"); if (back == null || dots == null || back.getHeight() == 0 || dots.getHeight() == 0) return;
        float x = 0, y = 0; boolean on = PixelKit.value(KEY) != 0; if (on) { if (root.getHeight() >= root.getWidth()) y = dots.getTop() - back.getHeight() - back.getTop(); else x = dots.getLeft() - back.getWidth() - back.getLeft(); }
        if (back.getTranslationX() == x && back.getTranslationY() == y || sGlides && back.isShown()) return; back.animate().cancel(); if (glide && back.isShown()) back.animate().translationX(x).translationY(y).setDuration(420).setInterpolator(new PathInterpolator(.2f, 0, 0, 1)).withStartAction(() -> sGlides = true).withEndAction(() -> { sGlides = false; place(root, false); }).start(); else { back.setTranslationX(x); back.setTranslationY(y); }
        if (on) Health.solved(HEALTH, "Place");
    }
}
