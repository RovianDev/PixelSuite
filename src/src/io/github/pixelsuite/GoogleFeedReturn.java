package io.github.pixelsuite;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

final class GoogleFeedReturn {
    private GoogleFeedReturn() {}

        private static volatile long sShownAt = -1;
    private static float sX0, sY0; private static long sT0; private static boolean sArmed; private static float sFar;

    private static boolean feed(Object a) { return a != null && a.getClass().getName().endsWith("MinusOneActivity"); }

    static void install() {
        try {
            Xp.hookAllMethods(Activity.class, "onResume", new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) { if (feed(p.thisObject)) sShownAt = SystemClock.uptimeMillis(); }
            });
            Xp.hookAllMethods(Activity.class, "onWindowFocusChanged", new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    if (feed(p.thisObject) && p.args.length == 1 && Boolean.TRUE.equals(p.args[0])) sShownAt = SystemClock.uptimeMillis();
                }
            });
            Xp.hookAllMethods(Activity.class, "dispatchTouchEvent", new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) {
                    try {
                        if (!feed(p.thisObject) || p.args.length != 1 || !(p.args[0] instanceof MotionEvent) || !GoogleFeedGate.on()) return;
                        MotionEvent e = (MotionEvent) p.args[0];
                        final Activity a = (Activity) p.thisObject;
                        switch (e.getActionMasked()) {
                            case MotionEvent.ACTION_DOWN: {
                                sArmed = true; sFar = 0;
                                sX0 = e.getRawX(); sY0 = e.getRawY(); sT0 = e.getEventTime();
                                break;
                            }
                            case MotionEvent.ACTION_CANCEL:

                                sShownAt = SystemClock.uptimeMillis();
                                sArmed = false;
                                break;
                            case MotionEvent.ACTION_POINTER_DOWN:
                                sArmed = false;
                                break;
                            case MotionEvent.ACTION_MOVE:
                            case MotionEvent.ACTION_UP: {
                                if (!sArmed) break;
                                boolean up = e.getActionMasked() == MotionEvent.ACTION_UP;
                                View decor = decor(a);
                                float w = decor == null || decor.getWidth() == 0 ? a.getResources().getDisplayMetrics().widthPixels : decor.getWidth();
                                int side = decor != null && rtl(decor) ? -1 : 1;

                                if ((e.getRawX() - sX0) * side > 0) { sX0 = e.getRawX(); sY0 = e.getRawY(); sT0 = e.getEventTime(); sFar = 0; }
                                float dx = (e.getRawX() - sX0) * side, dy = Math.abs(e.getRawY() - sY0);
                                if (dx < sFar) sFar = dx;

                                if (!up) break;
                                sArmed = false;
                                float need = Math.max(36 * a.getResources().getDisplayMetrics().density, w * 0.08f);
                                if (dx > -need || Math.abs(dx) < 1.5f * dy || dx > 0.7f * sFar) break;

                                View row = decor != null ? scrollsSideways(decor, (int) sX0, (int) sY0) : null;
                                if (row != null) { android.util.Log.w("PixelSuite", "feed return: left to " + row.getClass().getName() + " (it scrolls sideways)"); break; }
                                final long after = SystemClock.uptimeMillis() - sShownAt;
                                final String when = up ? "at lift" : "mid-swipe";

                                try {
                                    Intent ask = new Intent(GoogleFeedSwipe.CLOSE).setPackage("com.google.android.apps.nexuslauncher").putExtra("t", SystemClock.uptimeMillis());
                                    Class<?> bo = Class.forName("android.app.BroadcastOptions");
                                    Object o = bo.getMethod("makeBasic").invoke(null);
                                    bo.getMethod("setShareIdentityEnabled", boolean.class).invoke(o, true);
                                    android.content.Context.class.getMethod("sendBroadcast", Intent.class, String.class, android.os.Bundle.class).invoke(a, ask, null, bo.getMethod("toBundle").invoke(o));
                                    android.util.Log.w("PixelSuite", "feed return: the feed didn't take the swipe home " + after + " ms after it opened (" + when + "); asked Pixel launcher to close it");
                                } catch (Throwable t) { android.util.Log.w("PixelSuite", "feed return: couldn't ask Pixel launcher: " + t); }
                                break;
                            }
                        }
                    } catch (Throwable ignored) { }
                }
            });
        } catch (Throwable ignored) { }
    }

    private static View decor(Activity a) { return a.getWindow() == null ? null : a.getWindow().getDecorView(); }

    private static boolean rtl(View v) { return v.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL; }

    private static View scrollsSideways(View v, int x, int y) {
        if (v.getVisibility() != View.VISIBLE) return null;
        Rect r = new Rect();
        if (!v.getGlobalVisibleRect(r) || !r.contains(x, y)) return null;
        if (v.canScrollHorizontally(1) || v.canScrollHorizontally(-1)) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = g.getChildCount() - 1; i >= 0; i--) { View hit = scrollsSideways(g.getChildAt(i), x, y); if (hit != null) return hit; }
        }
        return null;
    }
}
