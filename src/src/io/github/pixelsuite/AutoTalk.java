package io.github.pixelsuite;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

final class AutoTalk {
    private AutoTalk() {}
    private static final String HEALTH = AutoOrder.HEALTH, PART = "Phone swipe", OFF = "Swiping between Favorites, Recents and Contacts in your car doesn't work: "; private static final Handler MAIN = new Handler(Looper.getMainLooper()); private static WeakReference<Page> sPage;

    static void start(Context c, ClassLoader cl) {
        try { if (Xp.hookAllMethods(Class.forName("android.view.WindowManagerGlobal"), "addView", new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { for (long wait : new long[]{250, 700, 1500, 3200}) MAIN.postDelayed(AutoTalk::put, wait); } }).isEmpty()) throw new NoSuchMethodException("addView"); }
        catch (Throwable t) { Health.problem(HEALTH, PART, OFF + t); }
    }
    private static void put() {
        try {
            Page is = sPage == null ? null : sPage.get(); if (is != null && is.isAttachedToWindow() && is.list.isAttachedToWindow()) return; if (is != null && is.getParent() instanceof ViewGroup) ((ViewGroup) is.getParent()).removeView(is);
            Object g = Class.forName("android.view.WindowManagerGlobal").getMethod("getInstance").invoke(null); int box = 0, tag = 0;
            for (Object v : new ArrayList<Object>((List<?>) Xp.getObjectField(g, "mViews"))) {
                if (!(v instanceof ViewGroup)) continue; ViewGroup root = (ViewGroup) v; if (box == 0) { box = root.getResources().getIdentifier("template_container", "id", AutoAny.CAR); tag = root.getResources().getIdentifier("fragment_container_view_tag", "id", AutoAny.CAR); if (box == 0 || tag == 0) return; }
                View list = root.findViewById(box); ViewGroup all = root.findViewById(android.R.id.content); if (list == null || all == null || all.getChildCount() == 0) continue; boolean ours = false; for (View x = list; !ours && x != null; x = x.getParent() instanceof View ? (View) x.getParent() : null) { Object t = x.getTag(tag); ours = t != null && String.valueOf(t).contains("PhoneCarAppService"); } if (!ours) continue;
                Page p = new Page(all.getContext(), all.getChildAt(0), list); all.addView(p, new ViewGroup.LayoutParams(-1, -1)); sPage = new WeakReference<Page>(p); p.postDelayed(p.swipe::check, 1500); return;
            }
        } catch (Throwable t) { Health.problem(HEALTH, PART, OFF + t); }
    }

    static final class Page extends View {
        final View below, list; final AutoSwipe swipe; private float x, y;
        Page(Context c, View below, View list) { super(c); this.below = below; this.list = list; swipe = new AutoSwipe(this, below, list, true); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS); setFocusable(false); }
        private void pass(MotionEvent e) { MotionEvent o = MotionEvent.obtain(e); o.offsetLocation(getLeft() - below.getLeft(), getTop() - below.getTop()); below.dispatchTouchEvent(o); o.recycle(); }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { x = e.getX(); y = e.getY(); if (!list.isAttachedToWindow()) MAIN.postDelayed(AutoTalk::put, 60); }
            if (!swipe.touch(e, () -> { long now = SystemClock.uptimeMillis(); MotionEvent stop = MotionEvent.obtain(now, now, MotionEvent.ACTION_CANCEL, x, y, 0); pass(stop); stop.recycle(); })) pass(e); return true;
        }
        @Override protected void onDraw(android.graphics.Canvas c) { swipe.draw(c); }
        @Override protected void onDetachedFromWindow() { swipe.gone(); super.onDetachedFromWindow(); }
    }
}
