package io.github.pixelsuite;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowManager;

import java.lang.reflect.Method;
import java.util.List;

final class AppBars {
    private AppBars() {}
    private static final int LIGHT = 0x2000 | 0x10;

    static void like(Activity page, Window menu) {
        if (page == null || menu == null || page.getWindow() == null) return;
        try { if (clear(menu.getAttributes())) menu.clearFlags(DIM); set(menu.getDecorView(), asked(page.getWindow().getDecorView())); watch(page); } catch (Throwable t) { Health.problem("AppBars", "Status bar in menus", "The icons may turn white while a menu is open: " + t); }
    }
    private static final int DIM = WindowManager.LayoutParams.FLAG_DIM_BEHIND;
    private static boolean clear(WindowManager.LayoutParams lp) { return (lp.flags & DIM) != 0 && lp.dimAmount <= 0.001f; }
    private static int asked(View decor) { return decor.getSystemUiVisibility() & LIGHT; }
    private static void set(View decor, int want) {
        int now = decor.getSystemUiVisibility(); if ((now & LIGHT) != want) decor.setSystemUiVisibility(now & ~LIGHT | want);
        try {

            Object c = View.class.getMethod("getWindowInsetsController").invoke(decor); if (c == null) return;
            int bars = ((want & 0x2000) != 0 ? 8 : 0) | ((want & 0x10) != 0 ? 16 : 0);
            Method m = Class.forName("android.view.WindowInsetsController").getMethod("setSystemBarsAppearance", int.class, int.class);
            m.invoke(c, bars, 8 | 16);
        } catch (Throwable old) { }
    }

    private static final java.util.Map<View, Boolean> WATCHED = new java.util.WeakHashMap<View, Boolean>();

    private static void watch(final Activity page) {
        final View decor = page.getWindow().getDecorView(); if (WATCHED.put(decor, true) != null) return;
        final java.lang.ref.WeakReference<Activity> of = new java.lang.ref.WeakReference<Activity>(page);
        decor.getViewTreeObserver().addOnWindowFocusChangeListener(new ViewTreeObserver.OnWindowFocusChangeListener() { @Override public void onWindowFocusChanged(boolean focus) {
            final Activity a = of.get(); if (focus || a == null) return;
            over(a, false); new Handler(Looper.getMainLooper()).postDelayed(new Runnable() { @Override public void run() { if (!a.isFinishing() && !a.isDestroyed()) over(a, true); } }, 700);
        } });
    }
    static void page(Activity a) { try { watch(a); } catch (Throwable t) { Health.problem("AppBars", "Status bar in menus", "The page couldn't be watched: " + t); } }
    private static boolean sSaid;
    private static void over(Activity a, boolean check) {
        try {
            View page = a.getWindow().getDecorView(); int want = asked(page); android.os.IBinder token = a.getWindow().getAttributes().token;
            for (Object o : (List<?>) Class.forName("android.view.inspector.WindowInspector").getMethod("getGlobalWindowViews").invoke(null)) {
                View v = (View) o; if (v == page || !(v.getLayoutParams() instanceof WindowManager.LayoutParams)) continue;
                WindowManager.LayoutParams lp = (WindowManager.LayoutParams) v.getLayoutParams();
                if ((lp.flags & WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0 || lp.type != WindowManager.LayoutParams.TYPE_APPLICATION || lp.token == null || lp.token != token) continue;
                boolean dim = clear(lp); if (!dim && (v.getSystemUiVisibility() & LIGHT) == want) continue;
                if (check && !sSaid) { sSaid = true; Health.problem("AppBars", "Status bar in menus", "A menu didn't take the page's status bar colors"); }
                set(v, want); if (dim) { lp.flags &= ~DIM; a.getWindowManager().updateViewLayout(v, lp); }
            }
        } catch (Throwable t) { if (!sSaid) { sSaid = true; Health.problem("AppBars", "Status bar in menus", "The open menus couldn't be read: " + t); } }
    }
}
