package io.github.pixelsuite;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.ViewConfiguration;

import java.lang.ref.WeakReference;
import java.lang.reflect.Proxy;

final class FeedHome {
    private FeedHome() {}
    static final String SCENE = "io.github.roviandev.pixelsuite.HOME_SCENE", GUARD = "android.permission.STATUS_BAR_SERVICE"; private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static WeakReference<Activity> sLauncher = new WeakReference<Activity>(null); private static WeakReference<Object> sOwn = new WeakReference<Object>(null); private static Class<?> sFloating, sFlying; private static Object sNormal; private static final String AFTER = "Right after an app";
    static volatile boolean sOn; private static boolean sWatching, sFeed, sBusy; private static int sPage = -2, sPages; private static long sSentAt; private static Object sBack;

    static void install(ClassLoader cl) throws Throwable {
        Class<?> launcher = cl.loadClass("com.android.launcher3.Launcher"); sFloating = cl.loadClass("com.android.launcher3.AbstractFloatingView"); sNormal = PixelBar.field(cl.loadClass("com.android.launcher3.LauncherState"), "NORMAL").get(null);

        try { sFlying = cl.loadClass("com.android.launcher3.views.ListenerView"); } catch (ClassNotFoundException t) { Health.problem("SideFeed", AFTER, "The first swipe right after you leave an app may not open the feed: " + t); }
        int n = Xp.hookAllMethods(launcher, "setLauncherOverlay", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
            if (p.args.length != 1) return; watch((Activity) p.thisObject); if (p.args[0] != null) sOwn = new WeakReference<Object>(p.args[0]); if (sOn) p.args[0] = null;
        } }).size();
        n += Xp.hookAllMethods(cl.loadClass("com.android.launcher3.views.BaseDragLayer"), "dispatchTouchEvent", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
            if (!sOn || p.args.length != 1 || !(p.args[0] instanceof MotionEvent)) return; MotionEvent e = (MotionEvent) p.args[0]; int a = e.getActionMasked(); if (a == MotionEvent.ACTION_DOWN) { tell(true); MAIN.postDelayed(TELL, ViewConfiguration.getLongPressTimeout() + 60); } else if (a == MotionEvent.ACTION_UP) { MAIN.removeCallbacks(TELL); MAIN.postDelayed(TELL, 60); MAIN.postDelayed(TELL, 420); }
            try { follow(e, a); } catch (Throwable t) { sFree = false; Health.caught(t); }
        } }).size();
        Xp.Callback after = new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { if (p.thisObject instanceof Activity && p.method.getName().equals("onResume")) { watch((Activity) p.thisObject); MAIN.removeCallbacks(CHECK); MAIN.postDelayed(CHECK, 250); } if (sOn) { MAIN.removeCallbacks(TELL); MAIN.post(TELL); } } };
        Xp.hookAllMethods(launcher, "onResume", after); Xp.hookAllMethods(cl.loadClass("com.android.launcher3.Workspace"), "onPageEndTransition", after); Class<?> states = cl.loadClass("com.android.launcher3.statemanager.StateManager"); Xp.hookAllMethods(states, "onStateTransitionEnd", after);
        if (Xp.hookAllMethods(states, "onStateTransitionStart", after).isEmpty()) Health.problem("SideFeed", AFTER, "The first swipe right after you leave an app may not open the feed"); else if (sFlying != null) Health.solved("SideFeed", AFTER);
        Xp.hookAllMethods(launcher, "onNewIntent", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { if (sFeed) close(false); } });
        if (n < 2) Health.problem("SideFeed", "Home screen", "The launcher changed: its pages can't be followed"); else Health.solved("SideFeed", "Home screen");
    }
    private static final Runnable TELL = new Guarded() { @Override void go() { tell(false); } };

    private static float sX, sY; private static long sDownAt; private static boolean sFree, sMoved;
    private static void follow(MotionEvent e, int a) {
        if (a == MotionEvent.ACTION_DOWN) { sX = e.getRawX(); sY = e.getRawY(); sDownAt = e.getEventTime(); sMoved = false; sFree = !sBusy && !sFeed && !PixelDesk.homeCorner(e); return; }
        if (!sFree) return; if (a == MotionEvent.ACTION_CANCEL || a == MotionEvent.ACTION_POINTER_DOWN) { sFree = false; return; } final Activity on = sLauncher.get(); if (on == null) return; float d = on.getResources().getDisplayMetrics().density, dx = e.getRawX() - sX, dy = e.getRawY() - sY;
        if (!sMoved && Math.hypot(dx, dy) > 8 * d) { sMoved = true; if (e.getEventTime() - sDownAt > ViewConfiguration.getLongPressTimeout() * 0.72f) { sFree = false; return; } }
        if (a != MotionEvent.ACTION_UP) return; sFree = false; final int toward = dx < 0 ? 1 : -1; if (Math.abs(dx) < 56 * d || Math.abs(dx) < Math.abs(dy) * 1.8f || toward != SideFeed.side(on, false)) return;
        MAIN.postDelayed(new Guarded() { @Override void go() { if (sFeed || !sOn || !on.hasWindowFocus()) return; tell(false); if (!sBusy && SideFeed.atEdge(on, toward, sPage, sPages)) send(on, sBusy, sPage, sPages, toward); } }, 70);
    }
    private static boolean covered(Activity a) { Object top = Xp.callStaticMethod(sFloating, "getTopOpenView", a); return top != null && (sFlying == null || !sFlying.isInstance(top)); }

    static void over(final android.view.View window) {
        soon(); if (window == null) return; window.addOnAttachStateChangeListener(new android.view.View.OnAttachStateChangeListener() { @Override public void onViewAttachedToWindow(android.view.View v) { soon(); } @Override public void onViewDetachedFromWindow(android.view.View v) { v.removeOnAttachStateChangeListener(this); soon(); } });
    }
    static void soon() { if (sOn) { MAIN.removeCallbacks(TELL); MAIN.post(TELL); } }
    private static void watch(final Activity a) {
        if (sLauncher.get() != a) { sLauncher = new WeakReference<Activity>(a); sBack = null; } if (sWatching) return; sWatching = true; final Context c = a.getApplicationContext(); sOn = wanted(c);
        ContentObserver o = new ContentObserver(MAIN) { @Override public void onChange(boolean self) { MAIN.removeCallbacks(CHECK); CHECK.run(); MAIN.postDelayed(CHECK, 3600); } };
        for (String k : new String[]{SideFeed.KEY_HOME, WidgetPanel.KEY, WidgetPanel.NO_GOOGLE_KEY, PatronGate.KEY}) c.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(k), false, o);
        BroadcastReceiver r = new BroadcastReceiver() { @Override public void onReceive(Context x, final Intent i) { new Guarded() { @Override void go() { sFeed = i.getBooleanExtra("open", false); back(sFeed); } }.run(); } };
        Xp.callMethod(c, "registerReceiver", r, new IntentFilter(SideFeed.MOVED), GUARD, MAIN, 2); MAIN.postDelayed(TELL, 500);
    }
    private static final Runnable CHECK = new Guarded() { @Override void go() { Activity a = sLauncher.get(); if (a != null && sWatching) set(wanted(a.getApplicationContext())); } };
    private static boolean wanted(Context c) { return SideFeed.home(c) && PatronGate.ok(c); }

    private static void set(boolean on) {
        if (on == sOn) return; sOn = on; Activity a = sLauncher.get(); if (a == null) return; Object own = sOwn.get(); if (on || own != null) Xp.callMethod(a, "setLauncherOverlay", on ? (Object) null : own); sPage = -2; tell(false);
    }
    private static void tell(boolean touch) {
        Activity a = sLauncher.get(); if (a == null || !sOn) return; Object pages = Xp.getObjectField(a, "mWorkspace"); int page = ((Number) Xp.callMethod(pages, "getNextPage")).intValue(), count = ((Number) Xp.callMethod(pages, "getPageCount")).intValue();
        boolean busy = Xp.getObjectField(Xp.getObjectField(a, "mStateManager"), "mState") != sNormal || covered(a) || WidgetPanel.panelInUse() || SearchHearts.open() || SearchOverlay.showing() || SearchEditor.showing(); long now = SystemClock.uptimeMillis();
        if (busy == sBusy && page == sPage && count == sPages && now - sSentAt < (touch ? 5000 : 60000)) return; sBusy = busy; sPage = page; sPages = count; sSentAt = now;
        send(a, busy, page, count, 0);
    }
    private static void send(Activity a, boolean busy, int page, int count, int missed) { Intent i = new Intent(SCENE).setPackage("com.android.systemui").addFlags(Intent.FLAG_RECEIVER_FOREGROUND).putExtra("busy", busy).putExtra("page", page).putExtra("pages", count); if (missed != 0) i.putExtra("missed", missed); FeedLinks.sendAsMe(a, i); }
    private static void close(boolean back) { Activity a = sLauncher.get(); if (a != null) FeedLinks.sendAsMe(a, new Intent(SideFeed.CLOSE).setPackage("com.android.systemui").addFlags(Intent.FLAG_RECEIVER_FOREGROUND).putExtra("back", back)); }

    private static void back(boolean on) {
        Activity a = sLauncher.get(); if (a == null || on == (sBack != null)) return;
        try {
            Object d = Activity.class.getMethod("getOnBackInvokedDispatcher").invoke(a); Class<?> type = Class.forName("android.window.OnBackInvokedCallback");
            if (on) {
                sBack = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (self, m, args) -> { if (m.getDeclaringClass() == Object.class) return m.getName().equals("equals") ? (Object) (self == args[0]) : m.getName().equals("hashCode") ? (Object) System.identityHashCode(self) : "PixelSuiteFeed"; if ("onBackInvoked".equals(m.getName())) MAIN.post(new Guarded() { @Override void go() { close(true); } }); return null; });
                d.getClass().getMethod("registerOnBackInvokedCallback", int.class, type).invoke(d, 1000001, sBack);
            } else { Object was = sBack; sBack = null; d.getClass().getMethod("unregisterOnBackInvokedCallback", type).invoke(d, was); }
        } catch (Throwable t) { Health.problem("SideFeed", "Back", String.valueOf(t)); }
    }
}
