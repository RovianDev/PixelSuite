package io.github.pixelsuite;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.graphics.PixelFormat;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.util.Log;
import android.view.Choreographer;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SurfaceControl;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.FrameLayout;

import java.lang.reflect.Method;

final class SideFeed {
    private SideFeed() {}
    static final String TITLE = "PixelSideFeed", KEY_HOME = "pixelsuite_google_feed", KEY_LOCK = "pixelsuite_google_feed_lock",
            SIDE_HOME = "pixelsuite_google_feed_side", SIDE_LOCK = "pixelsuite_google_feed_lock_side", LINKS = "pixelsuite_google_feed_links", CLOSE = "io.github.roviandev.pixelsuite.FEED_CLOSE", MOVED = "io.github.roviandev.pixelsuite.FEED_MOVED";
    private static final String UI = "com.android.systemui";

    static boolean home(Context c) { int own = get(c, KEY_HOME, -1); return own >= 0 ? own == 1 : widgets(c, false) && WidgetPanel.keepGoogle(c); }
    static boolean lock(Context c) { return get(c, KEY_LOCK, 0) == 1; }
    static boolean links(Context c) { return get(c, LINKS, 1) == 1; }
    private static boolean widgets(Context c, boolean lock) { return get(c, lock ? WidgetPanel.LOCK_KEY : WidgetPanel.KEY, 0) == 1; }
    private static int get(Context c, String key, int or) { try { return android.provider.Settings.Secure.getInt(c.getContentResolver(), key, or); } catch (Throwable t) { return or; } }
    static int side(Context c, boolean lock) {
        if (widgets(c, lock)) return (lock ? WidgetPanel.lockRight(c) : WidgetPanel.homeRight(c)) ? -1 : 1;
        return get(c, lock ? SIDE_LOCK : SIDE_HOME, 0) == 1 ? 1 : -1;
    }
    private static String sNoted; private static long sNotedAt = -100000;

    private static void note(String s) { long now = android.os.SystemClock.uptimeMillis(); synchronized (SideFeed.class) { if (s.equals(sNoted) && now - sNotedAt < 60000) return; sNoted = s; sNotedAt = now; } Health.trace("SideFeed", s); }

    static final String GOOGLE = "com.google.android.googlequicksearchbox";
    private static final int ASK_DRAWN = 0x48584651, ASK_SURFACE = 0x48584644, TELL_OPEN = 0x48584645, ASK_TOP = 0x48584647, SEND_BACK = 0x48584648, ASK_OVER = 0x4858464A, ASK_PAGE = 0x4858464D, TELL_RAISE = 0x4858464E, GONE = 4, BACK = 1, ENDS = 2, HOLDS = 3, LOCK_WINDOW = 2040;
    private static final String OVERLAY = "com.google.android.libraries.launcherclient.ILauncherOverlay", CALLBACK = OVERLAY + "Callback";

    private static volatile IBinder sHostToken, sBack, sReader; private static volatile int sHostUid = -1; private static volatile boolean sBackLock;

    static boolean openOverLock() { IBinder b = sBack; return sBackLock && b != null && b.isBinderAlive(); }

    static void storyEnds() { story(ENDS); }
    private static void story(int what) { IBinder b = sReader; if (b == null) return; Parcel d = Parcel.obtain(); try { b.transact(what, d, null, IBinder.FLAG_ONEWAY); } catch (Throwable gone) { sReader = null; } finally { d.recycle(); } }

    static void installSystem(final ClassLoader cl) {
        Class<?> wms = Xp.findClass("com.android.server.wm.WindowManagerService", cl);
        int n = Xp.hookAllMethods(wms, "addWindow", new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) {
                WindowManager.LayoutParams lp = attrs(p); if (lp == null) return;
                if (TITLE.contentEquals(lp.getTitle()) && lp.packageName != null && lp.packageName.equals(UI)) { sHostToken = client(p); sHostUid = Binder.getCallingUid(); return; }
                if (lp.token != null && lp.token == sHostToken) {
                    if (lp.type < 1000) lp.type = WindowManager.LayoutParams.TYPE_APPLICATION_PANEL;
                    lp.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
                }
            }
        }).size();
        Xp.hookAllMethods(wms, "relayoutWindow", new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) {
                WindowManager.LayoutParams lp = attrs(p);
                if (lp == null || lp.token == null || lp.token != sHostToken || TITLE.contentEquals(lp.getTitle())) return;
                if (lp.type < 1000) lp.type = WindowManager.LayoutParams.TYPE_APPLICATION_PANEL;
                lp.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE;
            }
        });
        n += Xp.hookAllMethods(wms, "onTransact", new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) {
                if (!(p.args[0] instanceof Integer)) return;
                int code = (Integer) p.args[0];
                if (code != ASK_DRAWN && code != ASK_SURFACE && code != TELL_OPEN && code != ASK_TOP && code != SEND_BACK && code != ASK_OVER && code != ASK_PAGE && code != TELL_RAISE) return;
                if (code == TELL_RAISE) { p.setResult(true); if (Binder.getCallingUid() == sHostUid) raise(p.thisObject); return; }
                if (code == ASK_PAGE) { p.setResult(true); Parcel out = (Parcel) p.args[2]; boolean mine = Binder.getCallingUid() == sHostUid; if (mine) sWatcher = ((Parcel) p.args[1]).readStrongBinder(); if (out != null) out.writeInt(mine ? there(p.thisObject) : -1); return; }
                if (code == ASK_DRAWN) {
                    p.setResult(true);
                    Parcel answer = (Parcel) p.args[2];
                    if (answer != null) answer.writeInt(Binder.getCallingUid() == sHostUid ? storyWindow(p.thisObject) : -1);
                    return;
                }
                if (code == ASK_OVER) { p.setResult(true); Parcel d = (Parcel) p.args[1], out = (Parcel) p.args[2]; int x = d.readInt(), y = d.readInt(); if (out != null) { out.writeString(Binder.getCallingUid() == sHostUid ? over(p.thisObject, x, y) : null); out.writeInt(there(p.thisObject)); } return; }
                if (code == TELL_OPEN) {
                    p.setResult(true);
                    if (Binder.getCallingUid() != sHostUid) return;
                    Parcel d = (Parcel) p.args[1]; int how = d.readInt(); IBinder ui = how > 0 ? d.readStrongBinder() : null; sBackLock = how == 2; LockOpen.feed(how == 3 ? 0 : how); sBack = how == 3 ? null : ui; sReader = how == 3 ? ui : null;
                    return;
                }
                if (code == SEND_BACK) { p.setResult(true); if (Binder.getCallingUid() == sHostUid) LockOpen.sendBack(); return; }
                Parcel reply = (Parcel) p.args[2];
                if (code == ASK_TOP) {
                    p.setResult(true); boolean tasks = ((Parcel) p.args[1]).readInt() == 1; if (Binder.getCallingUid() != sHostUid || reply == null) return; SurfaceControl top = null;
                    try { Object all = Xp.getObjectField(p.thisObject, "mRoot"); top = (SurfaceControl) (tasks ? Xp.callMethod(Xp.callMethod(all, "getDefaultTaskDisplayArea"), "getSurfaceControl") : Xp.callMethod(Xp.callMethod(all, "getDefaultDisplay"), "getOverlayLayer")); top = SurfaceControl.class.getConstructor(SurfaceControl.class, String.class).newInstance(top, TITLE + " top"); } catch (Throwable t) { top = null; Health.problem("SideFeed", "Page", "The page turns black for a moment when you leave a story: " + t); }
                    reply.writeInt(top == null ? 0 : 1); if (top != null) top.writeToParcel(reply, 0); return;
                }
                boolean lock = ((Parcel) p.args[1]).readInt() == 1;
                p.setResult(true);
                if (Binder.getCallingUid() != sHostUid || reply == null) return;
                SurfaceControl s, home;
                synchronized (Xp.getObjectField(p.thisObject, "mGlobalLock")) { s = surface(p.thisObject); home = s == null ? null : lock ? lockSurface(p.thisObject) : homeSurface(p.thisObject); }
                if (home != null) try {

                    SurfaceControl.Transaction t = new SurfaceControl.Transaction();
                    SurfaceControl.Transaction.class.getMethod("setRelativeLayer", SurfaceControl.class, SurfaceControl.class, int.class).invoke(t, s, home, 1);
                    t.apply(); t.close();
                } catch (Throwable t) { Health.problem("SideFeed", "Layer", String.valueOf(t)); }
                reply.writeInt(s == null ? 0 : home == null ? 1 : 2);
                if (s != null) s.writeToParcel(reply, 0);
                if (home != null) home.writeToParcel(reply, 0);
            }
        }).size();

        watchPage(cl);
        int back = Xp.hookAllMethods(Xp.findClass("com.android.server.wm.InputManagerCallback", cl), "interceptKeyBeforeDispatching", new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) throws Throwable {
                IBinder feed = sBack; if (sReader != null && p.args.length > 1 && p.args[1] instanceof KeyEvent && ((KeyEvent) p.args[1]).getKeyCode() == KeyEvent.KEYCODE_BACK && ((KeyEvent) p.args[1]).getAction() == KeyEvent.ACTION_DOWN && ((KeyEvent) p.args[1]).getRepeatCount() == 0) story(HOLDS);
                if (feed == null || p.args.length < 2 || !(p.args[1] instanceof KeyEvent)) return;
                KeyEvent e = (KeyEvent) p.args[1];
                if (e.getKeyCode() != KeyEvent.KEYCODE_BACK || !feed.isBinderAlive()) return;
                Object wms = Xp.getObjectField(p.thisObject, "mService"), window;
                synchronized (Xp.getObjectField(wms, "mGlobalLock")) { window = ((java.util.Map<?, ?>) Xp.getObjectField(wms, "mInputToWindowMap")).get(p.args[0]); }
                if (window != null && !sBackLock && e.getAction() == KeyEvent.ACTION_DOWN && e.getRepeatCount() == 0 && Integer.valueOf(1).equals(Xp.callMethod(window, "getActivityType"))) { Parcel d = Parcel.obtain(); try { feed.transact(HOLDS, d, null, IBinder.FLAG_ONEWAY); } finally { d.recycle(); } }
                if (window == null || (sBackLock ? ((WindowManager.LayoutParams) Xp.getObjectField(window, "mAttrs")).type != 2040 : !Integer.valueOf(2).equals(Xp.callMethod(window, "getActivityType")))) return;
                if (e.getAction() == KeyEvent.ACTION_UP && !e.isCanceled()) { Parcel d = Parcel.obtain(); try { feed.transact(BACK, d, null, IBinder.FLAG_ONEWAY); } finally { d.recycle(); } }
                p.setResult(true);
            }
        }).size();

        int keep = Xp.hookAllMethods(Xp.findClass("com.android.server.wm.WindowState", cl), "canBeHiddenByKeyguard", new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) {
                IBinder host = sHostToken; if (host == null) return;
                WindowManager.LayoutParams a = (WindowManager.LayoutParams) Xp.getObjectField(p.thisObject, "mAttrs");
                if (a != null && (a.token == host || a.type == 2038 && TITLE.contentEquals(a.getTitle()))) p.setResult(false);
            }
        }).size();
        if (Xp.hookAllMethods(Xp.findClass("com.android.server.wm.ActivityStartController", cl), "startHomeActivity", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { if (sReader != null) storyEnds(); } }).isEmpty()) Health.problem("SideFeed", "Story closes", "Going home from a story on the lock screen may flash");

        if (Xp.hookAllMethods(Xp.findClass("com.android.server.wm.BackNavigationController", cl), "startBackNavigation", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {

            Class<?>[] kinds = ((Method) p.method).getParameterTypes(); for (int i = 0; i < kinds.length; i++) if (p.args[i] == null && kinds[i].getName().equals("android.window.BackAnimationAdapter")) { note("a back swipe before its animations were ready"); p.setResult(null); return; }
            IBinder b = sBack; if (b == null || sBackLock || !b.isBinderAlive()) return; for (Object a : p.args) if (a != null && a.getClass().getName().equals("android.window.BackAnimationAdapter")) try { Xp.callMethod(a, "updateSupportedAnimators", new java.util.ArrayList<Integer>()); Health.solved("SideFeed", "Return"); } catch (Throwable t) { Health.problem("SideFeed", "Return", "Swiping back from a story on the home screen may close the feed: " + t); } } }).isEmpty()) Health.problem("SideFeed", "Return", "Swiping back from a story on the home screen may close the feed");
        if (keep == 0) Health.problem("SideFeed", "Lock screen", "The feed can't be shown on the lock screen");
        if (back == 0) Health.problem("SideFeed", "Back", "The Back key can't close the feed");
        if (n < 2) Health.problem("SideFeed", "Window", "Android's window code changed: the feed can't be placed");
    }

    private static Method sWindows, sRegion; private static Object sFinder; private static int sLookX, sLookY; private static String sFound;
    static Method find(Class<?> of, String name, Class<?>... types) throws NoSuchMethodException { for (Class<?> k = of; k != null; k = k.getSuperclass()) try { Method m = k.getDeclaredMethod(name, types); m.setAccessible(true); return m; } catch (NoSuchMethodException next) { } throw new NoSuchMethodException(name); }

    private static final String GUEST = "assistant ";

    private static String guest(Object wms) {
        IBinder host = sHostToken; int tall = 0;
        for (Object w : ((java.util.Map<?, ?>) Xp.getObjectField(wms, "mWindowMap")).values()) {
            WindowManager.LayoutParams a = (WindowManager.LayoutParams) Xp.getObjectField(w, "mAttrs"); if (a == null || a.type > 2999 || a.token != null && a.token == host || (a.flags & WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0) continue;
            if (a.type != 2031 && a.type != 2033) {
                if (a.type > 99 || !GOOGLE.equals(a.packageName) && !Integer.valueOf(4).equals(Xp.callMethod(w, "getActivityType"))) continue; Object page = Xp.getObjectField(w, "mActivityRecord"); if (page == null || Boolean.TRUE.equals(Xp.callMethod(page, "occludesParent"))) continue;
            }
            if (!Boolean.TRUE.equals(Xp.callMethod(w, "isVisible")) || Boolean.TRUE.equals(Xp.getObjectField(w, "mAnimatingExit"))) continue;
            android.graphics.Rect f = (android.graphics.Rect) Xp.callMethod(w, "getFrame"); if (tall == 0) tall = ((android.graphics.Rect) Xp.callMethod(Xp.callMethod(w, "getDisplayContent"), "getBounds")).height(); if (f.height() < tall / 2) continue;
            return a.packageName + " " + a.getTitle();
        }
        return null;
    }

    private static String over(final Object wms, int x, int y) {
        long id = Binder.clearCallingIdentity();
        try {
            synchronized (Xp.getObjectField(wms, "mGlobalLock")) {
                try { String g = guest(wms); if (g != null) return GUEST + g; } catch (Throwable t) { Health.problem("SideFeed", "Assistant", "A back swipe over Gemini or Circle to Search may open a feed: " + t); }
                Object display = Xp.callMethod(Xp.getObjectField(wms, "mRoot"), "getDefaultDisplay");
                if (sWindows == null) {
                    ClassLoader cl = wms.getClass().getClassLoader(); Class<?> asks = Class.forName("com.android.internal.util.ToBooleanFunction", false, cl);
                    sFinder = java.lang.reflect.Proxy.newProxyInstance(cl, new Class<?>[]{asks}, new java.lang.reflect.InvocationHandler() { @Override public Object invoke(Object me, Method m, Object[] a) throws Throwable {
                        if (m.getName().equals("apply")) return hit(a[0]); return m.getName().equals("hashCode") ? (Object) 7 : m.getName().equals("equals") ? (Object) (me == a[0]) : "windows"; } });
                    sWindows = find(display.getClass(), "forAllWindows", asks, boolean.class);
                }
                sLookX = x; sLookY = y; sFound = null; sWindows.invoke(display, sFinder, true); if (sFound == null || !sFound.startsWith(VIDEO)) { String v = video(display, x, y); if (v != null) sFound = v; } return sFound;
            }
        } catch (Throwable t) { Health.problem("SideFeed", "Small windows", "A swipe on a floating window may move the feed: " + (t.getCause() != null ? t.getCause() : t)); return null; }
        finally { Binder.restoreCallingIdentity(id); }
    }
    private static final String VIDEO = "small window ";

    private static String video(Object display, int x, int y) {
        try { Object task = Xp.callMethod(Xp.callMethod(display, "getDefaultTaskDisplayArea"), "getRootPinnedTask"); Health.solved("SideFeed", "Video window"); if (task == null || !Boolean.TRUE.equals(Xp.callMethod(task, "isVisible"))) return null; android.graphics.Rect f = new android.graphics.Rect((android.graphics.Rect) Xp.callMethod(task, "getBounds")); f.inset(-36, -36); return f.contains(x, y) ? VIDEO + "of a video" : null; }
        catch (Throwable t) { Health.problem("SideFeed", "Video window", "Moving a small video window may open a feed: " + (t.getCause() != null ? t.getCause() : t)); return null; }
    }

    private static boolean hit(Object w) throws Throwable {
        WindowManager.LayoutParams a = (WindowManager.LayoutParams) Xp.getObjectField(w, "mAttrs");
        if (a.type == LOCK_WINDOW && openOverLock()) { sFound = null; return true; }
        if ((a.flags & WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0 || a.token != null && a.token == sHostToken || TITLE.contentEquals(a.getTitle()) || !Boolean.TRUE.equals(Xp.callMethod(w, "isVisible"))) return false;
        if (sRegion == null) sRegion = find(w.getClass(), "getTouchableRegion", android.graphics.Region.class);
        android.graphics.Region r = new android.graphics.Region(); sRegion.invoke(w, r);

        int mode = (Integer) Xp.callMethod(w, "getWindowingMode"); boolean small = mode == 2 || mode == 5; if (small && !r.contains(sLookX, sLookY)) return false;
        if (!r.contains(sLookX, sLookY) && (a.flags & (WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL)) != 0) return false;
        String title = String.valueOf(a.getTitle()); sFound = small ? VIDEO + a.packageName : a.type < 1000 ? null : a.packageName + " " + title; return true;
    }

    private static volatile IBinder sWatcher;
    private static void watchPage(ClassLoader cl) {
        if (Xp.hookAllMethods(Xp.findClass("com.android.server.wm.WindowState", cl), "removeImmediately", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
            IBinder host = sHostToken, tell = sWatcher; if (host == null || tell == null) return; WindowManager.LayoutParams a = (WindowManager.LayoutParams) Xp.getObjectField(p.thisObject, "mAttrs"); if (a == null || a.token != host || !theirs(a)) return;
            Parcel d = Parcel.obtain(); try { tell.transact(GONE, d, null, IBinder.FLAG_ONEWAY); } catch (Throwable dead) { sWatcher = null; } finally { d.recycle(); }
        } }).isEmpty()) Health.problem("SideFeed", "Page watch", "It takes longer to notice when Google's page goes away: Android's window code changed");
    }

    private static boolean theirs(WindowManager.LayoutParams a) { String title = String.valueOf(a.getTitle()); return !title.startsWith(TITLE) || title.endsWith(" Google"); }

    private static int there(Object wms) {
        IBinder host = sHostToken; if (host == null) return -1;
        try {
            synchronized (Xp.getObjectField(wms, "mGlobalLock")) {
                for (Object w : ((java.util.Map<?, ?>) Xp.getObjectField(wms, "mWindowMap")).values()) {
                    WindowManager.LayoutParams a = (WindowManager.LayoutParams) Xp.getObjectField(w, "mAttrs"); if (a == null || a.token != host) continue;
                    if (theirs(a) && !leaving(w)) return 1;
                }
            }
            return 0;
        } catch (Throwable t) { Health.problem("SideFeed", "Page check", "Nobody notices when Google's page is missing from its feed: " + t); return -1; }
    }

    private static java.lang.reflect.Field[] sLeaving;
    private static boolean leaving(Object w) throws Throwable {
        if (sLeaving == null) { java.util.ArrayList<java.lang.reflect.Field> all = new java.util.ArrayList<java.lang.reflect.Field>(); for (String n : new String[]{"mWindowRemovalAllowed", "mRemoveOnExit", "mRemoved"}) for (Class<?> k = w.getClass(); k != null; k = k.getSuperclass()) try { java.lang.reflect.Field f = k.getDeclaredField(n); f.setAccessible(true); all.add(f); break; } catch (NoSuchFieldException next) { } sLeaving = all.toArray(new java.lang.reflect.Field[0]); }
        for (java.lang.reflect.Field f : sLeaving) if (f.getBoolean(w)) return true; return false;
    }
    private static volatile int sThere = -1; private static boolean sGuest, sVideo;
    private static boolean onSmallWindow(float x, float y) {
        Parcel d = Parcel.obtain(), r = Parcel.obtain();
        try {
            d.writeInt(Math.round(x)); d.writeInt(Math.round(y)); ((IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "window")).transact(ASK_OVER, d, r, 0);
            String w = r.dataAvail() > 0 ? r.readString() : null; sThere = r.dataAvail() > 0 ? r.readInt() : -1; sGuest = w != null && w.startsWith(GUEST); sVideo = w != null && w.startsWith(VIDEO); if (sGuest) Health.solved("SideFeed", "Assistant"); return w != null;
        } catch (Throwable t) { Health.problem("SideFeed", "Small windows", "A swipe on a floating window may move the feed: " + t); return false; } finally { d.recycle(); r.recycle(); }
    }

    private static boolean onVideo(float x, float y) { return onSmallWindow(x, y) && sVideo; }
    private static WindowManager.LayoutParams attrs(Xp.Param p) { for (Object a : p.args) if (a instanceof WindowManager.LayoutParams) return (WindowManager.LayoutParams) a; return null; }
    private static IBinder client(Xp.Param p) { for (Object a : p.args) if (a instanceof android.os.IInterface && a.getClass().getName().contains("IWindow$")) return ((android.os.IInterface) a).asBinder(); return null; }

    private static SurfaceControl surface(Object wms) {
        try {
            Object map = Xp.getObjectField(wms, "mWindowMap");
            Object state = ((java.util.Map<?, ?>) map).get(sHostToken);
            if (state == null) return null;
            SurfaceControl s = (SurfaceControl) Xp.callMethod(state, "getSurfaceControl");
            return SurfaceControl.class.getConstructor(SurfaceControl.class, String.class).newInstance(s, TITLE);
        } catch (Throwable t) { Health.problem("SideFeed", "Surface", String.valueOf(t)); return null; }
    }

    private static SurfaceControl lockSurface(Object wms) {
        try {
            for (Object w : ((java.util.Map<?, ?>) Xp.getObjectField(wms, "mWindowMap")).values()) {
                WindowManager.LayoutParams a = (WindowManager.LayoutParams) Xp.getObjectField(w, "mAttrs");
                if (a == null || a.type != LOCK_WINDOW) continue;
                SurfaceControl s = (SurfaceControl) Xp.callMethod(w, "getSurfaceControl");
                return SurfaceControl.class.getConstructor(SurfaceControl.class, String.class).newInstance(s, TITLE + " lock");
            }
            throw new IllegalStateException("no lock screen window");
        } catch (Throwable t) { Health.problem("SideFeed", "Lock screen", "The lock screen's surface wasn't found: " + t); return null; }
    }

    private static final String FLIES = "Icons over the feed"; private static SurfaceControl sLifted; private static long sLiftedAt; private static java.util.List<Object> sFlying;
    private static java.util.List<Object> flying(Object wms) {
        Object all = Xp.callMethod(Xp.getObjectField(wms, "mAtmService"), "getTransitionController"); java.util.ArrayList<Object> out = new java.util.ArrayList<Object>((java.util.List<?>) Xp.getObjectField(all, "mPlayingTransitions")); Object next = Xp.getObjectField(all, "mCollectingTransition"); if (next != null) out.add(next); return out;
    }
    private static void relative(SurfaceControl.Transaction t, SurfaceControl s, SurfaceControl to, int z) throws Throwable { SurfaceControl.Transaction.class.getMethod("setRelativeLayer", SurfaceControl.class, SurfaceControl.class, int.class).invoke(t, s, to, z); }
    private static void raise(final Object wms) {
        long id = Binder.clearCallingIdentity();
        try {
            synchronized (Xp.getObjectField(wms, "mGlobalLock")) {
                java.util.List<Object> now = flying(wms); if (now.isEmpty()) return; lower(wms); Object window = null;
                window = ((java.util.Map<?, ?>) Xp.getObjectField(wms, "mWindowMap")).get(sHostToken);
                SurfaceControl s = window == null ? null : (SurfaceControl) Xp.callMethod(window, "getSurfaceControl"); if (s == null || !Boolean.TRUE.equals(Xp.callMethod(s, "isValid"))) throw new IllegalStateException("no window of the feed");
                SurfaceControl over = (SurfaceControl) Xp.callMethod(Xp.callMethod(Xp.getObjectField(wms, "mRoot"), "getDefaultTaskDisplayArea"), "getSurfaceControl");
                SurfaceControl.Transaction t = new SurfaceControl.Transaction(); relative(t, s, over, 1000000); t.apply(); t.close();
                sLifted = s; sLiftedAt = android.os.SystemClock.uptimeMillis(); sFlying = now; final SurfaceControl mine = s;
                final Handler h = (Handler) Xp.getObjectField(wms, "mH"); h.postDelayed(new Runnable() { @Override public void run() {
                    try { synchronized (Xp.getObjectField(wms, "mGlobalLock")) {
                        if (sLifted != mine) return; java.util.List<Object> still = flying(wms); boolean other = !sFlying.containsAll(still); long after = android.os.SystemClock.uptimeMillis() - sLiftedAt;
                        if (!still.isEmpty() && !other && after < 3000) { h.postDelayed(this, 24); return; }
                        lower(wms); if (!other) Health.solved("SideFeed", FLIES);
                    } } catch (Throwable t) { Health.problem("SideFeed", FLIES, "What you open from the feed may stay behind it: " + t); }
                } }, 24);
            }
        } catch (Throwable t) { Health.problem("SideFeed", FLIES, "The icon of an app you just closed may lie over the feed: " + t); } finally { Binder.restoreCallingIdentity(id); }
    }

    private static void lower(Object wms) throws Throwable {
        SurfaceControl s = sLifted; if (s == null) return; sLifted = null; sFlying = null; if (!Boolean.TRUE.equals(Xp.callMethod(s, "isValid"))) return; SurfaceControl home = homeSurface(wms);
        SurfaceControl.Transaction t = new SurfaceControl.Transaction(); if (home != null) relative(t, s, home, 1); t.apply(); t.close();
    }

    private static void raise() { Parcel d = Parcel.obtain(); try { ((IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "window")).transact(TELL_RAISE, d, null, IBinder.FLAG_ONEWAY); } catch (Throwable t) { Health.problem("SideFeed", FLIES, "The icon of an app you just closed may lie over the feed: " + t); } finally { d.recycle(); } }

    private static SurfaceControl homeSurface(Object wms) {
        try {
            Object area = Xp.callMethod(Xp.getObjectField(wms, "mRoot"), "getDefaultTaskDisplayArea");
            Object task = Xp.callMethod(area, "getRootHomeTask");
            SurfaceControl s = (SurfaceControl) Xp.callMethod(task, "getSurfaceControl");
            return SurfaceControl.class.getConstructor(SurfaceControl.class, String.class).newInstance(s, TITLE + " home");
        } catch (Throwable t) { Health.problem("SideFeed", "Layer", "The home screen's surface wasn't found: " + t); return null; }
    }

    private static Context sContext; private static Handler sMain, sFast;
    private static Host sHost; private static IBinder sOverlay; private static boolean sBinding, sAttached; private static volatile boolean sReady;
    private static volatile SurfaceControl sSurface, sHome;

    private static volatile boolean sBusy;

    static void installSystemUi(ClassLoader cl) {
        if (Xp.hookAllMethods(Xp.findClass("com.android.systemui.shared.system.TaskStackChangeListeners$Impl", cl), "onTaskStackChanged", new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { if (sMain != null && Slide.sOpen) { sMain.removeCallbacks(TOP); sMain.post(TOP); } } }).isEmpty()) Health.problem("SideFeed", "Apps", "Opened apps can't be followed");
        Xp.hookAllMethods(android.app.Instrumentation.class, "callApplicationOnCreate", new Xp.Callback() {
            @Override protected void afterHookedMethod(final Xp.Param p) {
                if (sContext != null || !(p.args[0] instanceof Context)) return;
                sContext = (Context) p.args[0]; sMain = new Handler(Looper.getMainLooper());
                HandlerThread fast = new HandlerThread("PixelSuiteFeed", android.os.Process.THREAD_PRIORITY_URGENT_DISPLAY); fast.start(); sFast = new Handler(fast.getLooper());
                sMain.postDelayed(new Runnable() { @Override public void run() { new Guarded() { @Override void go() { watch(); } }.run(); } }, 3000);
            }
        });
    }

    private static boolean sShadesSaid;
    private static boolean shades() {
        if (WidgetPanel.Lock.shadeExpansion() > 0.02f) return true;
        try {

            Object g = Class.forName("android.view.WindowManagerGlobal").getMethod("getInstance").invoke(null); int seen = 0; java.util.ArrayList<Object> all;
            synchronized (Xp.getObjectField(g, "mLock")) { all = new java.util.ArrayList<Object>((java.util.Collection<?>) Xp.getObjectField(g, "mViews")); }
            for (Object v : all) {
                String name = v.getClass().getSimpleName(); if (!name.contains("NotificationShadeWindow") && !name.contains("SceneWindowRoot") && !name.contains("WindowRootView")) continue;
                seen++; if (((View) v).getVisibility() == View.VISIBLE) return true;
            }
            if (seen > 0) return false;
            throw new IllegalStateException("no window of theirs");
        } catch (Throwable t) { if (!sShadesSaid) { sShadesSaid = true; Health.problem("SideFeed", "Panels", "Can't tell whether Quick settings is open, so swipes on it may move the feed: " + t); } return false; }
    }

    static volatile boolean sHomeGoogle, sLockGoogle;

    private static volatile boolean sLock;

    private static volatile int sPage = -1, sPages = 1;

    static void returning(ClassLoader cl) {
        try {
            Class<?> c = Xp.findClass("com.android.wm.shell.transition.RemoteTransitionHandler", cl);

            for (final String name : new String[]{"startAnimation"}) if (Xp.hookAllMethods(c, name, new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) {
                    if (!Slide.sOpen || sLock) return;
                    Object info = null; for (Object a : p.args) if (a != null && a.getClass().getName().equals("android.window.TransitionInfo")) info = a; if (info == null) return;
                    try {
                        nameless(info);
                    } catch (Throwable t) { Health.problem("SideFeed", "Return", "Going back to the feed: " + t); }
                }
            }).size() == 0) throw new NoSuchMethodException(name);
        } catch (Throwable t) { Health.problem("SideFeed", "Return", "The animation back to the feed wasn't found: " + t); }
    }
    private static final int OPENS = 1, CLOSES = 2, TO_FRONT = 3, TO_BACK = 4;
    private static boolean nameless(Object info) throws Throwable {
        java.util.List<?> changes = (java.util.List<?>) Xp.callMethod(info, "getChanges"); boolean home = false; Object closing = null; android.app.ActivityManager.RunningTaskInfo from = null;
        for (Object c : changes) {
            android.app.ActivityManager.RunningTaskInfo t = (android.app.ActivityManager.RunningTaskInfo) Xp.callMethod(c, "getTaskInfo"); if (t == null) continue;
            int mode = (Integer) Xp.callMethod(c, "getMode"); boolean isHome = Integer.valueOf(2).equals(Xp.callMethod(t, "getActivityType"));
            if (isHome) home |= mode != CLOSES && mode != TO_BACK; else if (mode == CLOSES || mode == TO_BACK) { closing = c; from = t; } else if (mode == OPENS || mode == TO_FRONT) return false;
        }
        if (!home || closing == null) return false;
        Parcel p = Parcel.obtain(); android.app.ActivityManager.RunningTaskInfo t;
        try { from.writeToParcel(p, 0); p.setDataPosition(0); t = android.app.ActivityManager.RunningTaskInfo.CREATOR.createFromParcel(p); } finally { p.recycle(); }
        android.content.ComponentName none = new android.content.ComponentName("io.github.roviandev.pixelsuite.feed", "Link");
        for (String f : new String[]{"baseActivity", "topActivity", "origActivity", "realActivity"}) try { Xp.setObjectField(t, f, none); } catch (Throwable gone) { }
        try { Intent base = new Intent((Intent) Xp.getObjectField(t, "baseIntent")); base.setComponent(none); base.setPackage(null); Xp.setObjectField(t, "baseIntent", base); } catch (Throwable gone) { }
        try { android.content.pm.ActivityInfo top = (android.content.pm.ActivityInfo) Xp.getObjectField(t, "topActivityInfo"); if (top != null) { top.packageName = none.getPackageName(); top.name = none.getClassName(); } } catch (Throwable gone) { }
        Xp.callMethod(closing, "setTaskInfo", t); return true;
    }
    private static boolean atEdge(int toward) { return atEdge(sContext, toward, sPage, sPages); }
    static boolean atEdge(Context c, int toward, int page, int pages) { boolean last = toward == 1 != WidgetPanel.rtlOf(c); return pages <= 1 || page < 0 || (last ? page >= pages - 1 : page <= 0); }
    private static boolean sMember; private static long sMemberAt = -1;

    private static boolean member() {
        long now = android.os.SystemClock.uptimeMillis(); if (sMemberAt >= 0 && now - sMemberAt < 60000L && sMember) return true;
        try { sMember = PatronGate.ok(sContext); } catch (Throwable t) { sMember = false; } sMemberAt = now; return sMember;
    }
    private static void load() { boolean home = home(sContext), lock = lock(sContext), member = (home || lock) && member(); sHomeGoogle = home && member; sLockGoogle = lock && member; }

    private static int side(boolean lock) { return side(sContext, lock); }
    private static boolean locked() { try { return ((android.app.KeyguardManager) sContext.getSystemService(Context.KEYGUARD_SERVICE)).isKeyguardLocked(); } catch (Throwable t) { return false; } }

    private static void watch() {
        android.content.IntentFilter f = new android.content.IntentFilter(FeedHome.SCENE);
        f.addAction(Intent.ACTION_SCREEN_OFF); f.addAction(Intent.ACTION_SCREEN_ON); f.addAction(Intent.ACTION_USER_PRESENT); f.addAction(Intent.ACTION_CLOSE_SYSTEM_DIALOGS); f.addAction(FeedLinks.LOOK); f.addAction(FeedLinks.START); f.addAction(FeedLinks.WAITS); f.addAction(CLOSE);
        android.content.BroadcastReceiver r = new android.content.BroadcastReceiver() {
            @Override public void onReceive(final Context c, final Intent i) { new Guarded() { @Override void go() throws Throwable { got(String.valueOf(i.getAction()), i); } }.run(); }
            private String from() { try { return (String) android.content.BroadcastReceiver.class.getMethod("getSentFromPackage").invoke(this); } catch (Throwable t) { return null; } }
            private void got(String a, Intent i) throws Throwable {
                if (FeedHome.SCENE.equals(a)) {
                    if (!launcher().equals(from())) return; boolean busy = i.getBooleanExtra("busy", false); sBusy = busy; sPage = i.getIntExtra("page", -1); sPages = Math.max(1, i.getIntExtra("pages", 1)); if (i.hasExtra("missed")) { missed(i.getIntExtra("missed", 0), sPage, sPages); return; }
                    if (busy && Slide.sOpen && !sLock && homeOnTop() && android.os.SystemClock.uptimeMillis() - sHomeSince > 1000) Slide.settle(false, 0);
                    Health.solved("SideFeed", "Home screen");
                } else if (CLOSE.equals(a)) { if (launcher().equals(from()) && Slide.sOpen) { if (i.getBooleanExtra("back", false)) back(); else Slide.settle(false, 0); } }
                else if (FeedLinks.LOOK.equals(a)) { if (GOOGLE.equals(from())) looks(i.getBooleanExtra("light", true) ? 1 : 0); }
                else if (FeedLinks.START.equals(a)) { if (GOOGLE.equals(from())) story(i); }
                else if (FeedLinks.WAITS.equals(a)) { if ("android".equals(from())) unlockFirst(); }
                else if (Intent.ACTION_SCREEN_ON.equals(a)) pageSoon(250);
                else if (Intent.ACTION_SCREEN_OFF.equals(a)) { LockAwake.off(sContext); sAsking = 0; if (Slide.sOpen || sStory != NO) close(); if (sLockGoogle) place(true); }
                else if (Intent.ACTION_USER_PRESENT.equals(a)) { pageSoon(900); boolean had = sHomeGoogle || sLockGoogle; load(); if (had != (sHomeGoogle || sLockGoogle)) apply(); if (sLock) { if (Slide.sOpen || sStory != NO) close(); place(false); } }
                else if ("homekey".equals(i.getStringExtra("reason")) && Slide.sOpen) { if (sLock || homeOnTop()) Slide.settle(false, 0); else close(); }
            }
        };
        try { Context.class.getMethod("registerReceiver", android.content.BroadcastReceiver.class, android.content.IntentFilter.class, int.class).invoke(sContext, r, f, 2); }
        catch (Throwable t) { Health.problem("SideFeed", "Home state", String.valueOf(t)); }
        for (String key : new String[]{KEY_HOME, KEY_LOCK, SIDE_HOME, SIDE_LOCK, WidgetPanel.KEY, WidgetPanel.SIDE_KEY, WidgetPanel.NO_GOOGLE_KEY, WidgetPanel.LOCK_KEY, WidgetPanel.LOCK_SIDE_KEY, "pixelsuite_patreon", PatronGate.KEY})
            sContext.getContentResolver().registerContentObserver(android.provider.Settings.Secure.getUriFor(key), false, new android.database.ContentObserver(sMain) { @Override public void onChange(boolean self) { changed(); } });
        if (get(sContext, FeedLinks.OPEN, 0) == 1) { sMarked = true; mark(false); }
        apply();
    }

    private static void changed() { boolean home = sHomeGoogle, lock = sLockGoogle; int side = side(false) * 3 + side(true); sMemberAt = -1; load(); if (home != sHomeGoogle || lock != sLockGoogle || side != sSides) apply(); sMain.removeCallbacks(AGAIN); sMain.postDelayed(AGAIN, 3600); }
    private static int sSides = 99; private static final Runnable AGAIN = new Guarded() { @Override void go() { boolean home = sHomeGoogle, lock = sLockGoogle; sMemberAt = -1; load(); if (home != sHomeGoogle || lock != sLockGoogle) { apply(); } } };

    private static int sMissed;
    private static void missed(final int toward, final int page, final int pages) {
        if (Slide.sOpen || Slide.moving() || locked() || toward != side(false)) return; final String why = Gesture.sWhy == null ? "no touch came" : Gesture.sWhy; if ("held".equals(why)) return;
        sMemberAt = -1; load(); if (!sHomeGoogle) return; sBusy = false; sPage = page; sPages = Math.max(1, pages); sMissed++; Health.trace("SideFeed", "a swipe wasn't taken: " + why + ", ready " + sReady + ", host " + (sHost != null) + ", put right (" + sMissed + ")");
        if (sMissed >= 3) Health.problem("SideFeed", "Missed swipe", "Swipes for the Google feed aren't taken, it opens a moment later: " + why);
        if (sHost == null || !sHost.isAttachedToWindow()) { if (sHost != null) stop(); start(); } Gesture.restart(); if (!sReady && sHost != null) { if (sOverlay == null) { if (sLink != null) { try { sContext.unbindService(sLink); } catch (Throwable none) { } sLink = null; } sBinding = false; sBindTries = 0; bind(); } else attach(); }
        sMain.post(new Guarded() { private int tries; @Override void go() {
            if (Slide.sOpen || locked()) return; if (!sReady && sPhoto == null) { if (++tries < 60) sMain.postDelayed(this, 50); else Health.problem("SideFeed", "Missed swipe", "Google's feed didn't come for a swipe: " + why); return; }
            if (tries > 0 && !homeOnTop()) return; place(false); state(true); Slide.settle(true, 0);
        } });
    }

    private static View sBar;
    private static void bar(boolean on) {
        final WindowManager wm = (WindowManager) sContext.getSystemService(Context.WINDOW_SERVICE);
        try {
            if (!on) { if (sBar != null) { View v = sBar; sBar = null; wm.removeViewImmediate(v); } return; }
            if (sBar != null || sHost == null || sHost.getWindowToken() == null) return;
            final float slop = ViewConfiguration.get(sContext).getScaledTouchSlop();
            View v = new View(sContext) {
                private float y; private boolean gone;
                @Override public boolean onTouchEvent(MotionEvent e) {
                    if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { y = e.getRawY(); gone = false; }
                    else if (!gone && y - e.getRawY() > slop) { gone = true; Slide.settle(false, 0); }
                    return true;
                }
            };
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, Math.round(22 * sContext.getResources().getDisplayMetrics().density), WindowManager.LayoutParams.TYPE_APPLICATION_SUB_PANEL,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
            lp.token = sHost.getWindowToken(); lp.gravity = 80; lp.layoutInDisplayCutoutMode = 3; lp.setTitle("PixelSideFeed bar"); lp.packageName = sContext.getPackageName();
            try { WindowManager.LayoutParams.class.getMethod("setFitInsetsTypes", int.class).invoke(lp, 0); } catch (Throwable ignored) { }
            wm.addView(v, lp); sBar = v;
        } catch (Throwable t) { Health.problem("SideFeed", "Home swipe", "The Home swipe can't close the feed: " + t); }
    }

    private static final Runnable TOP = new Runnable() { @Override public void run() { if (Slide.sOpen && !sLock) { boolean top = homeOnTop(); FeedBar.behind(!top); state(top); if (top && !sHomeTop) { sHomeSince = android.os.SystemClock.uptimeMillis(); sFast.post(new Guarded() { @Override void go() { if (!FeedPage.held()) return; over(true); FeedPage.leave(); sMain.removeCallbacks(ON_LOCK); sMain.postDelayed(ON_LOCK, 700); } }); } sHomeTop = top; } } };
    private static boolean sHomeTop = true; private static long sHomeSince = -10000;
    static float density() { return sContext.getResources().getDisplayMetrics().density; }
    static void close() { sStory = NO; cancelOpening(); sFast.post(new Runnable() { @Override public void run() { FeedPage.free(); } }); Slide.park(); Slide.solid(); sMain.post(new Runnable() { @Override public void run() { tell(false); state(false); cover(false); } }); }
    private static void apply() {
        load(); sSides = side(false) * 3 + side(true);
        if (sHomeGoogle || sLockGoogle) start(); else stop();
        if (Slide.sOpen) close();
        if (sHost != null && sSurface != null) place(locked() && sLockGoogle);
        if (sHost != null && (sReady || sPhoto != null)) Gesture.start(); else if (sHost == null) Gesture.stop();
    }

    private static void back() {
        if (!Slide.sOpen) return; if (!sReady) { Slide.settle(false, 0); return; }
        sContext.sendOrderedBroadcast(new Intent(FeedLinks.BACK).setPackage(GOOGLE).addFlags(Intent.FLAG_RECEIVER_FOREGROUND), null, new android.content.BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { if (getResultCode() != 1 && Slide.sOpen) Slide.settle(false, 0); } }, sMain, 0, null, null);
    }
    static void place(boolean lock) {
        if (sHost == null || sHost.getWindowToken() == null) return;
        sOver = false; sLock = lock; SurfaceControl s = askSurface(lock); if (s != null) sSurface = s;
        Slide.sSide = side(lock); Slide.park();
    }

    static SurfaceControl surface() { return sSurface; }

    private static volatile boolean sCovered; static boolean holdsFingerprint() { return sCovered; }
    private static void cover(boolean on) { sCovered = on; try { WidgetPanel.Lock.fingerprintPause(on); strip(on); } catch (Throwable t) { Health.problem("SideFeed", "Lock screen", String.valueOf(t)); } }
    private static final Runnable NO_ANSWER = new Runnable() { @Override public void run() { if (sAnswered != sAsked) Health.problem("SideFeed", "Lock swipe", "A swipe on the lock screen got no answer, so the feed may need several swipes"); else Health.solved("SideFeed", "Lock swipe"); } };

    private static final Runnable BOTH = new Runnable() { @Override public void run() { if (!sLock || !Slide.sOpen) return; if (WidgetPanel.Lock.feedShowing() && !WidgetPanel.Lock.feedLeaving()) Health.problem("SideFeed", "Both feeds", "The Google feed opened on top of the widgets on the lock screen"); else Health.solved("SideFeed", "Both feeds"); } };
    private static String widgets() { return WidgetPanel.Lock.feedShowing() && !WidgetPanel.Lock.feedLeaving() ? "the widgets are open" : WidgetPanel.Lock.occluded ? "an app is in front" : bouncer() ? "PIN screen" : null; }

    private static int sLeft; private static volatile String sLockBusy; private static volatile int sAsked, sAnswered;
    private static void lockTouch(final float x, final float y) {
        final int ask = ++sAsked; final boolean held = WidgetPanel.Lock.feedHeld(); sLockBusy = held ? null : widgets();
        if (sLockBusy != null) { sAnswered = ask; return; }
        sMain.removeCallbacks(NO_ANSWER); sMain.postDelayed(NO_ANSWER, 900);
        sMain.post(new Guarded() { private int tries; @Override void go() {
            if (sAsked != ask) return; if (held) { if (WidgetPanel.Lock.feedHeld() && ++tries < 8) { sMain.postDelayed(this, 6); return; } String now = widgets(); if (now != null) { sLockBusy = now; sAnswered = ask; return; } }
            boolean on = false; MotionEvent e = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, x, y, 0); try { for (View root : PixelBar.roots()) if (root.getClass().getSimpleName().contains("WindowRoot") || root.getClass().getSimpleName().contains("NotificationShadeWindow")) on |= PixelShade.onNotification(root, e); } finally { e.recycle(); if (sAsked == ask) { if (on) { sLockBusy = "a notification"; sLeft++; if (sLeft == 4) Health.problem("SideFeed", "Hidden notifications", "Four swipes in a row were left to a notification, so the feed may not open below your notifications"); } else if (sLockBusy == null) sLeft = 0; sAnswered = ask; } }
        } });
    }
    private static boolean up() { try { return Xp.getBooleanField(WidgetPanel.Lock.updateMonitor, "mPrimaryBouncerFullyShown"); } catch (Throwable t) { return bouncer(); } }
    private static boolean bouncer() { Object m = WidgetPanel.Lock.updateMonitor; if (m == null) return false; for (String f : new String[]{"mPrimaryBouncerIsOrWillBeShowing", "mPrimaryBouncerFullyShown", "mAlternateBouncerShowing"}) try { if (Xp.getBooleanField(m, f)) return true; } catch (Throwable none) { } return finger(); }

    private static boolean finger() {
        try {
            Object all = Class.forName("android.view.WindowManagerGlobal").getMethod("getInstance").invoke(null); synchronized (Xp.getObjectField(all, "mLock")) { java.util.List<?> views = (java.util.List<?>) Xp.getObjectField(all, "mViews"), params = (java.util.List<?>) Xp.getObjectField(all, "mParams");
                for (int i = 0; i < views.size() && i < params.size(); i++) { WindowManager.LayoutParams lp = (WindowManager.LayoutParams) params.get(i); String title = String.valueOf(lp.getTitle()); View v = (View) views.get(i); if ((title.contains("AlternateBouncer") || title.contains("DeviceEntryView")) && v.getVisibility() == View.VISIBLE && v.isAttachedToWindow() && (lp.flags & WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) == 0) return true; } }
        } catch (Throwable t) { Health.caught(t); } return false;
    }

    static boolean keepsEdges() {
        try {
            if (sHost == null || !sHomeGoogle && !sLockGoogle) return false; if (locked()) return Slide.sOpen && sLock && lockPlain();
            return sHomeGoogle && homeOnTop() && !shades() && !PixelDesk.holds() && !PixelCrop.showing() && (Slide.sOpen || Slide.sRunning || !sBusy);
        } catch (Throwable t) { Health.problem("SideFeed", "Edges", "The back swipe shows up on the home screen: " + t); return false; }
    }
    private static boolean lockPlain() { try { return ((android.os.PowerManager) sContext.getSystemService(Context.POWER_SERVICE)).isInteractive() && locked() && !WidgetPanel.Lock.occluded && WidgetPanel.Lock.shadeExpansion() < 0.02f; } catch (Throwable t) { return false; } }

    private static View sStrip;
    private static void strip(boolean on) {
        final WindowManager wm = (WindowManager) sContext.getSystemService(Context.WINDOW_SERVICE);
        if (!on) { if (sStrip != null) { View v = sStrip; sStrip = null; try { wm.removeViewImmediate(v); } catch (Throwable none) { } } return; }
        if (sStrip != null || sHost == null || sHost.getWindowToken() == null) return; final float d = sContext.getResources().getDisplayMetrics().density; int id = sContext.getResources().getIdentifier("status_bar_height", "dimen", "android"), tall = Math.max(Math.round(24 * d), id == 0 ? 0 : sContext.getResources().getDimensionPixelSize(id));
        View v = new View(sContext) {
            private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(android.graphics.Canvas c) {
                int ink = light() ? 0xff1b1c20 : 0xffffffff; float in = 28 * d, y = getHeight() / 2f; p.setStyle(android.graphics.Paint.Style.FILL); p.setColor(ink); p.setTypeface(android.graphics.Typeface.create("google-sans-text", android.graphics.Typeface.BOLD)); p.setTextSize(14 * d); float base = y - (p.ascent() + p.descent()) / 2;
                p.setTextAlign(android.graphics.Paint.Align.LEFT); c.drawText(android.text.format.DateFormat.getTimeFormat(getContext()).format(new java.util.Date()), in, base, p); int level = ((android.os.BatteryManager) getContext().getSystemService(Context.BATTERY_SERVICE)).getIntProperty(4); p.setTextAlign(android.graphics.Paint.Align.RIGHT); c.drawText(level + "%", getWidth() - in, base, p); postInvalidateDelayed(5000);
            }
        };
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, tall, WindowManager.LayoutParams.TYPE_APPLICATION_SUB_PANEL, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
        lp.token = sHost.getWindowToken(); lp.gravity = 48; lp.layoutInDisplayCutoutMode = 3; lp.setTitle("PixelSideFeed time"); lp.packageName = sContext.getPackageName(); try { WindowManager.LayoutParams.class.getMethod("setFitInsetsTypes", int.class).invoke(lp, 0); } catch (Throwable ignored) { }
        wm.addView(v, lp); sStrip = v;
    }

    private static int sAsking; private static boolean sAskSeen;

    private static void melt() {
        sCovered = false; WidgetPanel.Lock.fingerprintPause(false);
        sMain.postDelayed(new Guarded() { private int tries; @Override void go() {
            if (!Slide.sOpen) return; if (!up() && ++tries < 40) { sMain.postDelayed(this, 16); return; }
            if (sStrip != null) sStrip.animate().alpha(0).setStartDelay(60).setDuration(170); Slide.fade(0, 60, 190, new Guarded() { @Override void go() { Slide.park(); tell(false); state(false); strip(false); Slide.solid(); } });
        } }, 90);
    }
    private static void asking() { sAsking = 80; sAskSeen = false; sMain.removeCallbacks(ASKING); sMain.postDelayed(ASKING, 300); }
    private static final Runnable ASKING = new Guarded() { @Override void go() {
        if (sAsking == 0 || !locked()) { sAsking = 0; return; } boolean now = bouncer(); if (now) { if (!sAskSeen) Health.solved("SideFeed", "Unlock"); sAskSeen = true; sMain.postDelayed(this, 50); return; } if (!sAskSeen) { if (--sAsking > 60) sMain.postDelayed(this, 120); else { sAsking = 0; if (((android.os.PowerManager) sContext.getSystemService(Context.POWER_SERVICE)).isInteractive()) Health.problem("SideFeed", "Unlock", "The unlock screen didn't come for something you tapped in the feed"); } return; }
        sAsking = 0; if (Slide.sOpen || sStory != NO || !lockPlain() || WidgetPanel.Lock.feedShowing()) return; note("not unlocked, back to the feed"); place(true); Slide.appear(); tell(true); state(true); cover(true); if (sStrip != null) { sStrip.setAlpha(0); sStrip.animate().alpha(1).setDuration(170); }
    } };

    private static void story(Intent i) throws Throwable {
        final android.app.PendingIntent pi = i.getParcelableExtra("pending"); final android.content.IntentSender sender = i.getParcelableExtra("sender"); if (pi == null && sender == null) return;
        if (!locked()) { send(pi, sender); return; }
        melt(); asking();
        Object s = WidgetPanel.Lock.starter(sContext.getClassLoader()); if (s != null && pi != null) for (Method m : s.getClass().getMethods()) if (m.getName().equals("postStartActivityDismissingKeyguard") && m.getParameterTypes().length == 1 && m.getParameterTypes()[0] == android.app.PendingIntent.class) { m.setAccessible(true); m.invoke(s, pi); return; }
        send(pi, sender);
    }

    private static void unlockFirst() throws Throwable {
        if (!locked() || !sLock || sStory == NO && (!Slide.sOpen || android.os.SystemClock.uptimeMillis() - Gesture.sTouched > 4000)) return; if (sStory != NO) { sStory = NO; cancelOpening(); sMain.removeCallbacks(WATCH_STORY); sMain.removeCallbacks(STAYS); } if (Slide.sOpen) melt(); else cover(false); asking();
        Object s = WidgetPanel.Lock.starter(sContext.getClassLoader()); Runnable none = new Runnable() { @Override public void run() { } };
        if (s != null) for (Method m : s.getClass().getMethods()) if (m.getName().equals("executeRunnableDismissingKeyguard") && m.getParameterTypes().length == 5) { m.setAccessible(true); m.invoke(s, none, null, false, true, false); return; }
        Health.problem("SideFeed", "Links", "The unlock screen can't be shown for a story");
    }

    private static volatile int sStory; private static final int NO = 0, OPENING = 1, AWAY = 2, COMES = 3;
    private static volatile Opening sOpening;
    private static int storyWindow(Object wm) {
        SurfaceControl layer = null;
        android.graphics.Rect crop = null;
        try {
            synchronized (Xp.getObjectField(wm, "mGlobalLock")) {
                Object display = Xp.callMethod(Xp.getObjectField(wm, "mRoot"), "getDefaultDisplay");
                Object win = Xp.getObjectField(display, "mCurrentFocus");
                if (win == null) return 0;
                Object app = Xp.getObjectField(win, "mActivityRecord");
                if (app == null || ((WindowManager.LayoutParams) Xp.getObjectField(win, "mAttrs")).type == 3) return 0;
                if (!Boolean.TRUE.equals(Xp.callMethod(win, "isDrawn")) || !Boolean.TRUE.equals(Xp.callMethod(app, "isVisibleRequested"))) return 0;
                if (Boolean.TRUE.equals(Xp.callMethod(app, "inTransition"))) return 1;
                WindowManager.LayoutParams attrs = (WindowManager.LayoutParams) Xp.getObjectField(win, "mAttrs");
                if ((attrs.flags & WindowManager.LayoutParams.FLAG_SECURE) != 0 || !String.valueOf(attrs.getTitle()).contains("CustomTabActivity")) return 2;
                android.graphics.Rect frame = (android.graphics.Rect) Xp.callMethod(win, "getFrame");
                int w = frame.width(), h = frame.height();
                if (w < 64 || h < 128) return 0;
                crop = new android.graphics.Rect(w/10, h/5, w*9/10, h*4/5);
                layer = SurfaceControl.class.getConstructor(SurfaceControl.class, String.class).newInstance(Xp.callMethod(win, "getSurfaceControl"), TITLE + " ready");
            }
            return painted(layer, crop);
        } catch (Throwable t) { return -1; }
        finally { if (layer != null) layer.release(); }
    }
    private static int painted(SurfaceControl layer, android.graphics.Rect crop) {
        android.graphics.Bitmap hard = null, soft = null;
        android.hardware.HardwareBuffer buffer = null;
        long identity = Binder.clearCallingIdentity();
        try {
            Class<?> k;
            try { k = Class.forName("android.window.ScreenCaptureInternal"); }
            catch (ClassNotFoundException old) { k = Class.forName("android.window.ScreenCapture"); }
            Object b = Class.forName(k.getName() + "$LayerCaptureArgs$Builder").getConstructor(SurfaceControl.class).newInstance(layer);
            Xp.callMethod(b, "setSourceCrop", crop);
            Xp.callMethod(b, "setFrameScale", 0.0625f);
            Object shot = Xp.callStaticMethod(k, "captureLayers", Xp.callMethod(b, "build"));
            if (shot == null) return -1;
            buffer = (android.hardware.HardwareBuffer) Xp.callMethod(shot, "getHardwareBuffer");
            hard = (android.graphics.Bitmap) Xp.callMethod(shot, "asBitmap");
            if (hard == null) return -1;
            soft = hard.copy(android.graphics.Bitmap.Config.ARGB_8888, false);
            int width = soft.getWidth(), height = soft.getHeight(), count = 0;
            int first = soft.getPixel(0, 0);
            for (int y = 0; y < height; y++) for (int x = 0; x < width; x++) {
                int c = soft.getPixel(x, y);
                if (Math.abs((c & 255) - (first & 255)) + Math.abs((c >> 8 & 255) - (first >> 8 & 255)) + Math.abs((c >> 16 & 255) - (first >> 16 & 255)) > 40 && ++count > width*height/50) return 3;
            }
            return 4;
        } catch (Throwable t) { return -1; }
        finally {
            Binder.restoreCallingIdentity(identity);
            if (soft != null) soft.recycle();
            if (hard != null) hard.recycle();
            if (buffer != null) buffer.close();
        }
    }
    private static final class Opening extends Guarded {
        final long began = android.os.SystemClock.uptimeMillis();
        boolean raised;
        boolean current() { return sOpening == this && sStory == OPENING && sLock && Slide.sOpen; }
        @Override void go() {
            if (!current()) return;
            if (!raised) { raised = true; over(false); }
            int state = -1;
            Parcel d = Parcel.obtain(), r = Parcel.obtain();
            try {
                IBinder wm = (IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "window");
                if (wm.transact(ASK_DRAWN, d, r, 0) && r.dataAvail() >= 4) state = r.readInt();
            } catch (Throwable ignored) {} finally { d.recycle(); r.recycle(); }
            long elapsed = android.os.SystemClock.uptimeMillis() - began;
            if (!current()) return;
            if (((state != 2 && state != 3) || !WidgetPanel.Lock.occluded) && elapsed < (state < 0 ? 1200 : 5000)) {
                sFast.postDelayed(this, state == 4 ? 90 : elapsed < 600 ? 32 : 100);
                return;
            }
            final boolean ready = (state == 2 || state == 3) && sOver && WidgetPanel.Lock.occluded;
            note("story window " + state + " after " + elapsed + " ms, covered " + sOver);
            sMain.post(() -> {
                if (!current()) return;
                if (!locked() || !WidgetPanel.Lock.occluded) { LEAVES.run(); return; }
                if (!ready) Health.problem("SideFeed", "Story opening", "The story did not report a ready window on the lock screen");
                if (sStrip != null) sStrip.animate().alpha(0).setStartDelay(0).setDuration(145);
                Slide.fade(0, 0, 145, new Guarded() { @Override void go() {
                    if (!Opening.this.current()) return;
                    if (ready && sOver) Health.solved("SideFeed", "Story opening");
                    sOpening = null; sStory = AWAY; Slide.park(); tell(false); state(false); strip(false);
                    sFast.post(() -> sMain.post(() -> { if (sStory == AWAY && sLock) ON_LOCK.run(); }));
                } });
            });
        }
    }
    private static void cancelOpening() {
        Opening was = sOpening; sOpening = null;
        if (was == null) return;
        sFast.removeCallbacks(was);
        sFast.post(() -> sMain.post(() -> { if (sOpening == null && sLock && sStory == NO) ON_LOCK.run(); }));
    }
    static void keyguard(ClassLoader cl) {
        try {
            if (Xp.hookAllMethods(Xp.findClass("com.android.wm.shell.keyguard.KeyguardTransitionHandler", cl), "startAnimation", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
                try { for (Object a : p.args) if (a != null && a.getClass().getName().equals("android.window.TransitionInfo")) { int f = ((Number) Xp.callMethod(a, "getFlags")).intValue(); if ((f & 4096) != 0) sMain.post(COVERS); else if ((f & 8192) != 0) sMain.post(LEAVES); return; } } catch (Throwable t) { Health.problem("SideFeed", "Stories", String.valueOf(t)); }
            } }).isEmpty()) throw new NoSuchMethodException("startAnimation"); Health.solved("SideFeed", "Stories");
            if (Xp.hookAllMethods(Class.forName("android.window.IOnBackInvokedCallback$Stub$Proxy"), "onBackInvoked", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { if ((sStory == AWAY || Slide.sOpen && !sLock) && sFast != null) sFast.postAtFrontOfQueue(new Guarded() { @Override void go() { FeedPage.hold(false); } }); } }).isEmpty()) Health.problem("SideFeed", "Page", "The page turns black for a moment when you swipe back from a story");
        } catch (Throwable t) { Health.problem("SideFeed", "Stories", "Stories on the lock screen open and close without a smooth change: " + t); }
    }
    private static final Runnable COVERS = new Guarded() { @Override void go() {
        if (!sLock || !Slide.sOpen || sStory != NO) return; if (android.os.SystemClock.uptimeMillis() - Gesture.sTouched > 6000) { note("something else covers the lock screen"); close(); return; }
        sStory = OPENING;
        sMain.removeCallbacks(ON_LOCK);
        final Opening next = new Opening();
        sOpening = next;
        sFast.post(next);
        sMain.removeCallbacks(WATCH_STORY); sMain.postDelayed(WATCH_STORY, 900);
    } };
    private static final Runnable LEAVES = new Guarded() { @Override void go() {
        if (sStory == NO) return; int was = sStory; sStory = NO; cancelOpening(); sMain.removeCallbacks(WATCH_STORY); if (was == OPENING) { Slide.fade(1, 0, 120, null); if (sStrip != null) sStrip.animate().alpha(1).setStartDelay(0).setDuration(120); return; }
        if (!((android.os.PowerManager) sContext.getSystemService(Context.POWER_SERVICE)).isInteractive() || !locked()) { Slide.solid(); return; }
        if (was != COMES) { place(true); Slide.comes(); } sMain.removeCallbacks(ON_LOCK); sMain.postDelayed(ON_LOCK, 700); tell(true); state(true); cover(true); if (sStrip != null) { sStrip.setAlpha(0); sStrip.animate().alpha(1).setDuration(170); }
    } };
    private static final Runnable ENDING = new Guarded() { @Override void go() {
        if (sStory != AWAY || !sLock || !locked() || !((android.os.PowerManager) sContext.getSystemService(Context.POWER_SERVICE)).isInteractive()) return; sStory = COMES; Slide.comes(); sMain.removeCallbacks(STAYS); sMain.postDelayed(STAYS, 900);
    } };

    private static final Runnable STAYS = new Guarded() { @Override void go() { if (sStory != COMES || !WidgetPanel.Lock.occluded) return; sStory = AWAY; Slide.fade(0, 0, 150, new Guarded() { @Override void go() { if (sStory == AWAY) { Slide.park(); ON_LOCK.run(); } } }); } };
    private static final Runnable WATCH_STORY = new Guarded() { @Override void go() {
        if (sStory == NO) return; if (!locked()) { sStory = NO; cancelOpening(); if (sLock) close(); Slide.solid(); return; }
        if (!WidgetPanel.Lock.occluded) { LEAVES.run(); return; } sMain.postDelayed(this, 300);
    } };
    private static void send(android.app.PendingIntent pi, android.content.IntentSender sender) throws Throwable {
        android.app.ActivityOptions o = android.app.ActivityOptions.makeBasic(); try { android.app.ActivityOptions.class.getMethod("setPendingIntentBackgroundActivityStartMode", int.class).invoke(o, 1); } catch (Throwable old) { }
        if (pi != null) pi.send(sContext, 0, null, null, null, null, o.toBundle()); else sContext.startIntentSender(sender, null, 0, 0, 0, o.toBundle());
    }

    private static void start() {
        if (sHost != null) return;
        try {
            sHost = new Host(sContext);
            WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1, 2038, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                    | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT);
            lp.setTitle(TITLE); lp.packageName = sContext.getPackageName(); lp.layoutInDisplayCutoutMode = 3; lp.gravity = 51;
            try { WindowManager.LayoutParams.class.getMethod("setFitInsetsTypes", int.class).invoke(lp, 0); } catch (Throwable ignored) { }
            try { java.lang.reflect.Field f = WindowManager.LayoutParams.class.getField("privateFlags"); f.setInt(lp, f.getInt(lp) | 0x20000000 | 0x40); } catch (Throwable ignored) { }
            ((WindowManager) sContext.getSystemService(Context.WINDOW_SERVICE)).addView(sHost, lp);
        } catch (Throwable t) { sHost = null; Health.problem("SideFeed", "Host", String.valueOf(t)); }
    }
    private static void stop() {
        if (sHost == null) return;
        Gesture.stop(); strip(false); final View old = sPhoto; sPhoto = null; if (old != null) try { ((WindowManager) sContext.getSystemService(Context.WINDOW_SERVICE)).removeViewImmediate(old); } catch (Throwable ignored) { }
        Bg.handler().post(new Runnable() { @Override public void run() { FeedPhoto.forget(sContext); } });
        bar(false); call(5, d -> d.writeInt(0));
        try { ((WindowManager) sContext.getSystemService(Context.WINDOW_SERVICE)).removeViewImmediate(sHost); } catch (Throwable ignored) { }
        try { if (sLink != null) sContext.unbindService(sLink); } catch (Throwable ignored) { }
        sHost = null; sOverlay = null; sLink = null; sAttached = false; sReady = false; sSurface = null; sHome = null; sLook = -1;
    }

    static final class Host extends FrameLayout {

        Host(Context c) { super(c); android.content.res.Configuration now = c.getResources().getConfiguration(); mMode = now.uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK; mWide = now.screenWidthDp * 1000 + now.densityDpi; }
        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            post(new Runnable() { @Override public void run() { place(locked() && sLockGoogle); bind(); } });
        }
        private int mMode, mWide;
        @Override protected void onConfigurationChanged(android.content.res.Configuration c) {
            super.onConfigurationChanged(c);
            int mode = c.uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK, wide = c.screenWidthDp * 1000 + c.densityDpi;
            if (mode == mMode && wide == mWide) return;
            mMode = mode; mWide = wide; Slide.sWidth = 0; sRemade = 0;

            close(); sReady = false; photo(false); renew(400);
        }
    }

    private static SurfaceControl askSurface(boolean lock) {
        Parcel d = Parcel.obtain(), r = Parcel.obtain();
        try {
            IBinder wm = (IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "window");
            d.writeInt(lock ? 1 : 0);
            wm.transact(ASK_SURFACE, d, r, 0);
            int got = r.readInt(); if (got == 0) throw new IllegalStateException("no surface");
            SurfaceControl mine = SurfaceControl.CREATOR.createFromParcel(r);
            sHome = got == 2 ? SurfaceControl.CREATOR.createFromParcel(r) : null;
            return mine;
        } catch (Throwable t) { Health.problem("SideFeed", "Surface", "Couldn't get the feed's surface: " + t); return null; }
        finally { d.recycle(); r.recycle(); }
    }

    private static SurfaceControl sTop, sTasks; private static volatile boolean sOver;

    private static void over(boolean tasks) {
        SurfaceControl s = sSurface; if (s == null || sOver) return;
        try { SurfaceControl.Transaction t = new SurfaceControl.Transaction(); SurfaceControl.Transaction.class.getMethod("setRelativeLayer", SurfaceControl.class, SurfaceControl.class, int.class).invoke(t, s, tasks ? place(sTasks, 1) : top(), tasks ? 1000000 : -1); t.apply(); t.close(); sOver = true; } catch (Throwable t) { Health.problem("SideFeed", "Page", "The feed isn't behind a story when you leave it: " + t); }
    }
    private static final Runnable ON_LOCK = new Guarded() { @Override void go() { if (!sOver) return; sOver = false; SurfaceControl s = sHost == null ? null : askSurface(sLock); if (s != null) sSurface = s; } };
    private static void sendBack() { Parcel d = Parcel.obtain(); try { ((IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "window")).transact(SEND_BACK, d, null, IBinder.FLAG_ONEWAY); } catch (Throwable t) { Health.problem("SideFeed", "Story closes", "The home swipe can't close a story: " + t); } finally { d.recycle(); } }
    static SurfaceControl top() throws Throwable { return sTop = place(sTop, 0); }

    private static SurfaceControl place(SurfaceControl had, int which) throws Throwable {
        if (had != null && DeskFly.Layers.valid(had)) return had; Parcel d = Parcel.obtain(), r = Parcel.obtain();
        try { d.writeInt(which); ((IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "window")).transact(ASK_TOP, d, r, 0); if (r.readInt() != 1) throw new IllegalStateException("no place for the picture"); SurfaceControl s = SurfaceControl.CREATOR.createFromParcel(r); if (which == 1) sTasks = s; return s; } finally { d.recycle(); r.recycle(); }
    }

    private static boolean homeStory() { return Slide.sOpen && !sLock && !homeOnTop(); }
    private static ServiceConnection sLink;

    private static boolean unlocked() { try { return ((android.os.UserManager) sContext.getSystemService(Context.USER_SERVICE)).isUserUnlocked(); } catch (Throwable t) { return true; } }
    private static int sBindTries;
    private static void bindLater() {
        final long wait = !unlocked() ? 2000 : sBindTries < 5 ? 3000 : 60000; if (unlocked()) sBindTries++;
        sMain.postDelayed(new Runnable() { @Override public void run() { if (sHost != null) bind(); } }, wait);
    }
    private static void bind() {
        if (sBinding || sOverlay != null) return;
        if (!unlocked()) { bindLater(); return; }
        if (!sReady) photo(true); sBinding = true;
        Intent i = new Intent("com.android.launcher3.WINDOW_OVERLAY").setPackage(GOOGLE)
                .setData(Uri.parse("app://" + sContext.getPackageName() + ":" + android.os.Process.myUid()).buildUpon().appendQueryParameter("v", "7").appendQueryParameter("cv", "9").build());
        sLink = new ServiceConnection() {
            @Override public void onServiceConnected(ComponentName n, IBinder b) { if (sLink != this) return; sBinding = false; sBindTries = 0; sOverlay = b; attach(); }
            @Override public void onServiceDisconnected(ComponentName n) { if (sLink == this) lost(); }
            @Override public void onBindingDied(ComponentName n) { if (sLink == this) lost(); }
        };
        try {
            if (!sContext.bindService(i, sLink, Context.BIND_AUTO_CREATE | Context.BIND_IMPORTANT | Context.BIND_ABOVE_CLIENT)) { sBinding = false; if (sBindTries == 5) Health.problem("SideFeed", "Google", "Google's app didn't offer its feed"); try { sContext.unbindService(sLink); } catch (Throwable ignored) { } sLink = null; bindLater(); }
        } catch (Throwable t) { sBinding = false; Health.problem("SideFeed", "Google", "Couldn't reach Google's feed: " + t); }
    }

    private static long sLostAt; private static int sLost;
    private static void lost() {
        ServiceConnection was = sLink; sLink = null; sOverlay = null; sAttached = false; sReady = false; sBinding = false; sMain.removeCallbacks(LOADED); sMain.removeCallbacks(SILENCE); note("Google's feed gone"); try { if (was != null) sContext.unbindService(was); } catch (Throwable ignored) { }
        photo(true); if (sPhoto == null && !FeedPhoto.has(sContext, phoneLight())) { boolean had = Slide.sOpen; if (had) close(); else Slide.park(); }
        long now = android.os.SystemClock.uptimeMillis(); if (now - sLostAt > 60000) sLost = 0; sLostAt = now; sLost++; sMain.removeCallbacks(SLOW); sMain.postDelayed(SLOW, 45000);
        sMain.postDelayed(new Runnable() { @Override public void run() { if (sHost != null) bind(); } }, sLost <= 3 ? 20 : sLost <= 6 ? 3000 : 60000);
    }
    private static final Runnable SLOW = new Runnable() { @Override public void run() { if (sHost != null && !sReady && sLost <= 6 && unlocked()) Health.problem("SideFeed", "Ready", "Google's feed didn't come back after its app was closed"); } };

    private static volatile View sPhoto; private static volatile boolean sScrolled; private static long sPhotoAt = -1;
    private static void photo(boolean on) {
        final WindowManager wm = (WindowManager) sContext.getSystemService(Context.WINDOW_SERVICE);
        if (!on) { final View v = sPhoto; if (v == null) return; sPhoto = null; v.animate().alpha(0).setDuration(Slide.sOpen ? 220 : 0).withEndAction(new Runnable() { @Override public void run() { try { wm.removeViewImmediate(v); } catch (Throwable none) { } } }).start(); return; }
        if (sPhoto != null || sHost == null || !unlocked()) return; final boolean light = phoneLight();
        Bg.handler().post(new Guarded() { @Override void go() {
            final android.graphics.Bitmap b = FeedPhoto.load(sContext, light); if (b == null) return;
            sMain.post(new Guarded() { @Override void go() {
                if (sPhoto != null || sReady || sHost == null || sHost.getWindowToken() == null) return;
                View v = new View(sContext) {
                    private final android.graphics.Paint p = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG);
                    @Override protected void onDraw(android.graphics.Canvas c) { c.drawBitmap(b, null, new android.graphics.Rect(0, 0, getWidth(), getHeight()), p); }
                    @Override public boolean onTouchEvent(MotionEvent e) { if (sReady) photo(false); return true; }
                };
                WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_APPLICATION_SUB_PANEL, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT);
                lp.token = sHost.getWindowToken(); lp.gravity = 51; lp.layoutInDisplayCutoutMode = 3; lp.setTitle("PixelSideFeed picture"); lp.packageName = sContext.getPackageName(); try { WindowManager.LayoutParams.class.getMethod("setFitInsetsTypes", int.class).invoke(lp, 0); } catch (Throwable ignored) { }
                wm.addView(v, lp); sPhoto = v; sLook = light ? 1 : 0; FeedBar.turn(); if (Slide.sOpen) { bar(false); bar(true); if (sLock) { strip(false); strip(true); } } Gesture.start();
            } });
        } });
    }

    private static void picture() {
        long now = android.os.SystemClock.uptimeMillis(); final SurfaceControl s = sSurface; if (s == null || !sReady || sPhoto != null || sScrolled || Slide.sOpen || sPhotoAt >= 0 && now - sPhotoAt < 15 * 60000L) return; final boolean light = light();
        if (light != phoneLight()) return; sPhotoAt = now; Bg.handler().post(new Guarded() { @Override void go() { if (!FeedPhoto.take(sContext, s, Slide.width(), height(), light)) sPhotoAt = -1; } });
    }
    private static final Runnable LOADED = new Runnable() { @Override public void run() { photo(false); } };
    private static final Runnable REST = new Runnable() { @Override public void run() { if (sReady && !Slide.sOpen && !Slide.moving()) { picture(); sMain.postDelayed(new Runnable() { @Override public void run() { if (!Slide.sOpen && !Slide.moving()) state(false); } }, 500); } } };

    private static volatile int sTurn; private static final Runnable ATTACH = new Guarded() { @Override void go() { attach(); } };
    private static void renew(long wait) {
        sTurn++; sReady = false; sMain.removeCallbacks(LOADED); sMain.removeCallbacks(SILENCE); photo(true); if (sAttached) { sAttached = false; call(5, d -> d.writeInt(1)); }
        sMain.removeCallbacks(ATTACH); sMain.postDelayed(ATTACH, wait);
    }
    private static final Runnable SILENCE = new Guarded() { @Override void go() { if (!sReady && sAttached && sHost != null && unlocked()) gone("because Google didn't answer"); } };
    private static int askPage() {
        Parcel d = Parcel.obtain(), r = Parcel.obtain();
        try { d.writeStrongBinder(sBackKey); ((IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "window")).transact(ASK_PAGE, d, r, 0); return r.dataAvail() > 0 ? r.readInt() : -1; }
        catch (Throwable t) { Health.problem("SideFeed", "Page check", "Nobody notices when Google's page is missing from its feed: " + t); return -1; } finally { d.recycle(); r.recycle(); }
    }
    private static final Runnable PAGE = new Guarded() { @Override void go() { page(Slide.sOpen ? "while it was open" : "while it was closed"); } }, LATER = new Guarded() { @Override void go() { page("a few seconds after it was loaded"); } };
    private static void pageSoon(long ms) { sMain.removeCallbacks(PAGE); sMain.postDelayed(PAGE, ms); }
    private static void page(final String when) {
        if (!sReady || sHost == null) return; final int turn = sTurn;
        Bg.handler().post(new Guarded() { @Override void go() { final int there = askPage(); if (there < 0) return; Health.solved("SideFeed", "Page check"); sMain.post(new Guarded() { @Override void go() {
            if (turn != sTurn || !sReady) return; if (there == 0) { gone(when); return; } if (sGone > 0) { } sGone = 0; Health.solved("SideFeed", "Page missing");
        } }); } });
    }
    private static int sGone; private static long sGoneAt = -60000;

    private static void gone(String when) {
        long now = android.os.SystemClock.uptimeMillis(); if (sGone >= 6 && now - sGoneAt < 60000) { if (sPhoto == null && Slide.sOpen) Slide.settle(false, 0); return; } sGoneAt = now; sGone++;
        note("Google's page is missing " + when + ", asked for again (" + sGone + ")"); Health.trace("SideFeed", "Google's page was missing " + when + ", asked for again (" + sGone + ")");
        Health.problem("SideFeed", "Page missing", "Google's feed opened empty: its page was missing " + when + (sGone > 1 ? " and didn't come back after " + sGone + " tries" : ""));
        if (sGone % 2 == 1) renew(300); else relink();
    }
    private static void relink() {
        sTurn++; sMain.removeCallbacks(ATTACH); sMain.removeCallbacks(LOADED); sMain.removeCallbacks(SILENCE); call(5, d -> d.writeInt(0)); ServiceConnection was = sLink; sLink = null; sOverlay = null; sAttached = false; sReady = false; sBinding = false; sBindTries = 0; photo(true);
        try { if (was != null) sContext.unbindService(was); } catch (Throwable ignored) { } sMain.postDelayed(new Guarded() { @Override void go() { if (sHost != null) bind(); } }, 400);
    }

    private static long sBlankAt = -60000;
    static void blank() {
        sMain.post(new Guarded() { @Override void go() {
            if (!shows()) return; final int turn = sTurn; Bg.handler().post(new Guarded() { @Override void go() { final int there = askPage(); sMain.post(new Guarded() { @Override void go() {
                if (turn != sTurn || !shows()) return; if (there == 0) { gone("while it was open"); return; } long now = android.os.SystemClock.uptimeMillis(); if (now - sBlankAt < 60000) return; sBlankAt = now;
                note("the open feed has nothing on it, asked for again"); Health.problem("SideFeed", "Empty page", "Google's feed was open with nothing on it, it was loaded again"); renew(300);
            } }); } });
        } });
    }

    private static void attach() {
        if (sOverlay == null || sHost == null || sHost.getWindowToken() == null) return; if (sAttached) { note("asked for again too early"); renew(300); return; } sMain.removeCallbacks(ATTACH); final int turn = ++sTurn;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-1, -1, WindowManager.LayoutParams.TYPE_APPLICATION, WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED | 0x80000000, PixelFormat.TRANSLUCENT);
        lp.token = sHost.getWindowToken(); lp.layoutInDisplayCutoutMode = 3; lp.packageName = sContext.getPackageName(); lp.setTitle("PixelSideFeed Google");
        final Bundle b = new Bundle();
        b.putParcelable("layout_params", lp);
        b.putParcelable("configuration", new android.content.res.Configuration(sContext.getResources().getConfiguration()));
        b.putInt("client_options", 7);
        sAttached = call(14, d -> { d.writeInt(1); b.writeToParcel(d, 0); d.writeStrongBinder(new Answers(turn)); });
        call(16, d -> d.writeInt(3));
        note("asked for the window: " + sAttached); sMain.removeCallbacks(SILENCE); sMain.postDelayed(SILENCE, 25000);
    }
    private static final class Answers extends Binder {
        private final int turn; Answers(int turn) { this.turn = turn; }
        @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) {
            if (code == INTERFACE_TRANSACTION) { if (reply != null) reply.writeString(CALLBACK); return true; }
            try {
                data.enforceInterface(CALLBACK); if (turn != sTurn) return true;
                if (code == 1) { float f = data.readFloat(); if (f == 1f && !sReady) sMain.post(new Guarded() { @Override void go() { if (turn == sTurn && !sReady) ready(); } }); else if (f < 1f && sReady) sMain.post(new Runnable() { @Override public void run() { again(); } }); }
                else if (code == 2) { final int s = data.readInt(); if ((s & 1) != 0) sMain.post(new Runnable() { @Override public void run() { call(9, d -> d.writeInt(0)); } }); }
            } catch (Throwable t) { Log.w("PixelSuite", "side feed callback " + code, t); }
            return true;
        }
    }

    private static volatile int sLook = -1; private static int sRemade; private static boolean sLookSaid;

    static boolean light() { int l = sLook; return l < 0 ? phoneLight() : l == 1; }
    private static boolean phoneLight() { return (android.content.res.Resources.getSystem().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK) != android.content.res.Configuration.UI_MODE_NIGHT_YES; }

    private static void looks(int l) {
        if (l == sLook) return; sLook = l; FeedBar.turn();
        if (sReady) { sMain.removeCallbacks(CHECK); sMain.postDelayed(CHECK, 700); }
    }
    private static final Runnable SILENT = new Runnable() { @Override public void run() { if (sReady && sLook < 0 && !sLookSaid) { sLookSaid = true; Health.problem("SideFeed", "Status bar", "The feed doesn't say whether it's light or dark, so the icons follow the phone's dark mode"); } } };

    private static final Runnable CHECK = new Runnable() { @Override public void run() {
        if (!sReady || sHost == null) return;
        if (sLook < 0 || light() == phoneLight()) { sRemade = 0; return; }
        if (Slide.sOpen) { sMain.postDelayed(this, 3000); return; }
        if (sRemade >= 3) return; sRemade++;
        note("the feed kept its old colors, made again (" + sRemade + ")"); Health.trace("SideFeed", "the feed kept its old colors after dark mode changed, made again (" + sRemade + ")");
        renew(400 + 800L * sRemade);
    } };
    private static void ready() { sReady = true; sMain.removeCallbacks(CHECK); sMain.postDelayed(CHECK, 700); sMain.removeCallbacks(SILENT); sMain.postDelayed(SILENT, 15000); sMain.removeCallbacks(SILENCE); pageSoon(600); sMain.removeCallbacks(LATER); sMain.postDelayed(LATER, 8000); sMain.post(new Runnable() { @Override public void run() {
        Gesture.start(); Health.solved("SideFeed", "Ready"); sMain.removeCallbacks(SLOW); sScrolled = false; sPhotoAt = -1; state(true);
        sMain.removeCallbacks(REST); sMain.postDelayed(REST, 7000); sMain.removeCallbacks(LOADED); sMain.postDelayed(LOADED, 1500);
    } }); }

    private static long sAgainAt;
    private static void again() { long now = android.os.SystemClock.uptimeMillis(); if (now - sAgainAt < 400) return; sAgainAt = now; sMain.postDelayed(new Runnable() { @Override public void run() { call(9, d -> d.writeInt(0)); } }, 60); }

    static void state(final boolean on) { call(16, d -> d.writeInt(on ? 3 : 0)); call(on ? 8 : 7, null); FeedCards.seen(sContext, on); if (on && Slide.sOpen && sSurface != null) FeedCards.look(sContext, sSurface, Slide.width(), height(), false); }
    static boolean shows() { return Slide.sOpen && !Slide.moving() && sReady && sPhoto == null; }

    private interface Writer { void write(Parcel d); }
    private static boolean call(int code, Writer w) {
        IBinder b = sOverlay; if (b == null) return false;
        Parcel d = Parcel.obtain();
        try { d.writeInterfaceToken(OVERLAY); if (w != null) w.write(d); return b.transact(code, d, null, IBinder.FLAG_ONEWAY); }
        catch (Throwable t) { Log.w("PixelSuite", "side feed feed call " + code, t); return false; } finally { d.recycle(); }
    }

    static final class Slide implements Choreographer.FrameCallback {
        static volatile boolean sOpen; static volatile int sSide = 1; private static float sAt = 1, sVelocity, sTo = 1; private static boolean sRunning; private static long sLast; private static int sWidth;
        private static final Slide FRAME = new Slide(); private static SurfaceControl.Transaction sMove;
        static int width() { if (sWidth == 0) { android.graphics.Point p = new android.graphics.Point(); ((WindowManager) sContext.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealSize(p); sWidth = p.x; } return sWidth; }
        static boolean moving() { return sRunning || sAt > 0 && sAt < 1; }

        private static float sShown = 1; private static android.animation.ValueAnimator sFade; private static Method sAlpha;
        private static void shown(float v) { sShown = v; SurfaceControl s = sSurface; if (s == null) return; try { if (sAlpha == null) sAlpha = SurfaceControl.Transaction.class.getMethod("setAlpha", SurfaceControl.class, float.class); SurfaceControl.Transaction t = new SurfaceControl.Transaction(); sAlpha.invoke(t, s, v); t.apply(); t.close(); } catch (Throwable t) { Health.problem("SideFeed", "Stories", String.valueOf(t)); } }
        static void solid() { sFast.post(new Runnable() { @Override public void run() { if (sFade != null) { sFade.cancel(); sFade = null; } if (sShown != 1) shown(1); } }); }
        static void fade(final float to, final long wait, final long ms, final Runnable end) { sFast.post(new Runnable() { @Override public void run() {
            if (sFade != null) sFade.cancel(); final android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(sShown, to); sFade = a; a.setStartDelay(wait); a.setDuration(ms); a.setInterpolator(to > 0 ? new android.view.animation.PathInterpolator(0.1f, 0.6f, 0.2f, 1f) : new android.view.animation.PathInterpolator(0.3f, 0f, 0.2f, 1f));
            a.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(android.animation.ValueAnimator v) { shown((Float) v.getAnimatedValue()); } });
            a.addListener(new android.animation.AnimatorListenerAdapter() { boolean off; @Override public void onAnimationCancel(android.animation.Animator x) { off = true; } @Override public void onAnimationEnd(android.animation.Animator x) { if (sFade == a) sFade = null; if (off) return; shown(to); if (end != null) sMain.post(end); } }); a.start();
        } }); }
        static void park() { sFast.post(new Runnable() { @Override public void run() { sRunning = false; sAt = 1; sTo = 1; sOpen = false; put(); fast(false); FeedBar.behind(false); } }); }
        static void show() { sFast.post(new Runnable() { @Override public void run() { sRunning = false; sAt = 0; sTo = 0; sOpen = true; put(); } }); }

        static void comes() { sFast.post(new Runnable() { @Override public void run() { over(false); } }); show(); sFast.post(new Runnable() { @Override public void run() { if (FeedPage.waits()) FeedPage.hold(false); if (FeedPage.held()) { if (sFade != null) { sFade.cancel(); sFade = null; } shown(1); FeedPage.leave(); } else fade(1, 0, 150, null); } }); }
        static void appear() { sFast.post(new Runnable() { @Override public void run() { if (sFade != null) { sFade.cancel(); sFade = null; } shown(0); } }); show(); fade(1, 0, 200, null); }

        static void under() { over(false); sRunning = false; sAt = 0; sTo = 0; if (sFade != null) { sFade.cancel(); sFade = null; } shown(1); put(); }
        static void drag(final float at) { sRunning = false; sAt = Math.max(0, Math.min(1, at)); fast(true); put(); }

        private static boolean sFastRate, sRateSaid; private static Method sRate; private static int sHigh, sNone;
        private static void fast(boolean on) {
            SurfaceControl s = sSurface; if (on == sFastRate || s == null) return; sFastRate = on;
            try {
                if (sRate == null) { Class<?> k = android.view.Surface.class; sHigh = k.getField("FRAME_RATE_CATEGORY_HIGH").getInt(null); sNone = k.getField("FRAME_RATE_CATEGORY_DEFAULT").getInt(null); sRate = SurfaceControl.Transaction.class.getMethod("setFrameRateCategory", SurfaceControl.class, int.class, boolean.class); }
                SurfaceControl.Transaction t = new SurfaceControl.Transaction(); sRate.invoke(t, s, on ? sHigh : sNone, false); Xp.callMethod(t, "setFrameRateSelectionStrategy", s, on ? 1 : 0); t.apply(); t.close(); if (on && !sRateSaid) { sRateSaid = true; Health.solved("SideFeed", "Smooth"); }
            } catch (Throwable t) { if (!sRateSaid) { sRateSaid = true; Health.problem("SideFeed", "Smooth", "The slide may run at a lower refresh rate: " + t); } }
        }
        private static Method sId, sLine; private static boolean sLineSaid;

        private static void onFrame(SurfaceControl.Transaction t) {
            try {
                if (sId == null) { sId = Choreographer.class.getMethod("getVsyncId"); sLine = SurfaceControl.Transaction.class.getMethod("setFrameTimelineVsync", long.class); }
                long id = (Long) sId.invoke(Choreographer.getInstance()); if (id > 0) sLine.invoke(t, id);
            } catch (Throwable e) { if (!sLineSaid) { sLineSaid = true; Health.caught(e); } }
        }
        static void settle(final boolean open, final float velocity) {
            sFast.post(new Runnable() { @Override public void run() {
                if (open != sOpen) { sOpen = open; FeedBar.behind(false); sMain.post(new Runnable() { @Override public void run() { tell(open); if (open) state(true); if (sLock) cover(open); } }); }
                fast(true); sTo = open ? 0 : 1; sVelocity = velocity * sSide / width(); sLast = 0;
                if (!sRunning) { sRunning = true; Choreographer.getInstance().postFrameCallback(FRAME); }
            } });
        }
        @Override public void doFrame(long now) {
            if (!sRunning) return;
            boolean first = sLast == 0; float dt = first ? 1 / 120f : Math.min(0.032f, (now - sLast) / 1e9f); sLast = now;
            for (int i = 0; i < 4; i++) { float h = dt / 4, force = 340 * (sTo - sAt) - 34 * sVelocity; sVelocity += force * h; sAt += sVelocity * h; }
            if (Math.abs(sTo - sAt) < 0.0006f && Math.abs(sVelocity) < 0.02f) { sAt = sTo; sRunning = false; }
            sInFrame = true; try { put(); } finally { sInFrame = false; } if (!sRunning) fast(false); pace(now, first, !sRunning);
            if (sRunning) Choreographer.getInstance().postFrameCallback(this);
            else if (sAt == 1) sMain.post(new Runnable() { @Override public void run() { if (!sOpen) { state(false); picture(); } } });
        }
        private static void put() {
            SurfaceControl s = sSurface; if (s == null) return;
            try {
                if (sMove == null) sMove = new SurfaceControl.Transaction();

                float at = Math.max(0, sAt); int w = width(); FeedBar.cover(at, sSide, w, sLock);
                float x = sSide * (at >= 1 ? w + 1 : at * w); position(sMove, s, x);
                SurfaceControl home = sHome;
                if (home != null) {

                    float p = at <= 0 || at >= 1 ? 0 : 1 - at;
                    position(sMove, home, -0.24f * w * p * sSide);
                }
                if (sInFrame) onFrame(sMove); sMove.apply();
            } catch (Throwable t) { Health.problem("SideFeed", "Slide", String.valueOf(t)); }
        }
        static boolean sInFrame;

        private static long sFirst; private static int sFrames, sSlow;
        private static void pace(long now, boolean first, boolean last) {
            if (first) { sFirst = now; sFrames = 0; return; } sFrames++; if (!last || sFrames < 10) return; int fps = Math.round(sFrames * 1e9f / Math.max(1, now - sFirst));
            if (fps >= 80) { if (sSlow >= 3) Health.solved("SideFeed", "Frame rate"); sSlow = 0; return; } if (++sSlow < 3) return;
            try {
                android.os.PowerManager p = (android.os.PowerManager) sContext.getSystemService(Context.POWER_SERVICE); float best = 0; for (android.view.Display.Mode m : ((WindowManager) sContext.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getSupportedModes()) best = Math.max(best, m.getRefreshRate());
                if (best > 100 && !p.isPowerSaveMode() && ((Number) Xp.callMethod(p, "getCurrentThermalStatus")).intValue() < 2 && android.provider.Settings.System.getFloat(sContext.getContentResolver(), "peak_refresh_rate", best) > 100) Health.problem("SideFeed", "Frame rate", "The feed slides at " + fps + " fps on a " + Math.round(best) + " Hz screen");
            } catch (Throwable t) { Health.caught(t); }
        }
        private static Method sPosition;
        static void position(SurfaceControl.Transaction t, SurfaceControl s, float x) throws Throwable {
            if (sPosition == null) sPosition = SurfaceControl.Transaction.class.getMethod("setPosition", SurfaceControl.class, float.class, float.class);
            sPosition.invoke(t, s, x, 0f);
        }
    }

    private static volatile boolean sMarked;
    private static void mark(final boolean on) {
        if (on == sMarked) return; sMarked = on;
        sFast.post(new Runnable() { @Override public void run() { try { android.provider.Settings.Secure.putInt(sContext.getContentResolver(), FeedLinks.OPEN, on ? 1 : 0); } catch (Throwable t) { Health.problem("SideFeed", "Links", "Stories may not open from the lock screen: " + t); } } });
    }
    private static final Binder sBackKey = new Binder() {
        @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) { if (Binder.getCallingUid() != 1000) return false; if (code == GONE) { sMain.post(new Guarded() { @Override void go() { if (sReady) pageSoon(Slide.sOpen ? 250 : 700); } }); return true; } if (code == BACK && Slide.sOpen) { sMain.post(new Guarded() { @Override void go() { back(); } }); return true; } if (code == ENDS) { sMain.postAtFrontOfQueue(ENDING); return true; } if (code == HOLDS) { sFast.post(new Guarded() { @Override void go() { if (sStory == AWAY || homeStory()) { FeedPage.take(sFast); FeedPage.hold(false); } } }); return true; } return false; }
    };
    private static void tell(boolean open) {
        if (open) page("when it opened"); LockAwake.google(sContext, open && sLock); if (open && !sLock) { sMissed = 0; Health.solved("SideFeed", "Missed swipe"); } sHomeTop = true; if (open && sLock) { sMain.removeCallbacks(BOTH); sMain.postDelayed(BOTH, 900); }
        bar(open); mark(open && sLock); try { sContext.sendBroadcast(new Intent(MOVED).setPackage(launcher()).addFlags(Intent.FLAG_RECEIVER_FOREGROUND).putExtra("open", open && !sLock)); } catch (Throwable t) { Health.problem("SideFeed", "Home state", String.valueOf(t)); }
        Parcel d = Parcel.obtain();
        try {
            IBinder wm = (IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "window");
            int how = open ? sLock ? 2 : 1 : sStory == AWAY ? 3 : 0; d.writeInt(how); if (how > 0) d.writeStrongBinder(sBackKey);
            wm.transact(TELL_OPEN, d, null, IBinder.FLAG_ONEWAY);
        } catch (Throwable t) { Health.problem("SideFeed", "Back", String.valueOf(t)); } finally { d.recycle(); }
    }

    static final class Gesture extends android.view.InputEventReceiver {
        private static Object sMonitor; private static Gesture sSelf;
        private final int slop; static volatile long sTouched; private float x0, y0, from; private int leaving; private boolean lifted, armed, taken, dead, bar, open, locked, edge, back, moved; private long downAt; static volatile String sWhy; private VelocityTracker speed;
        private Gesture(android.view.InputChannel c, Looper l) { super(c, l); slop = ViewConfiguration.get(sContext).getScaledTouchSlop(); }
        static void restart() { stop(); start(); }
        static void start() {
            sFast.post(new Runnable() { @Override public void run() {
                if (sSelf != null) return;
                try {
                    Object im = sContext.getSystemService(Context.INPUT_SERVICE);
                    sMonitor = im.getClass().getMethod("monitorGestureInput", String.class, int.class).invoke(im, "PixelSuiteFeed", 0);
                    sSelf = new Gesture((android.view.InputChannel) sMonitor.getClass().getMethod("getInputChannel").invoke(sMonitor), Looper.myLooper());
                } catch (Throwable t) { Health.problem("SideFeed", "Swipe", "Couldn't watch swipes: " + t); }
            } });
        }
        static void stop() {
            sFast.post(new Runnable() { @Override public void run() {
                try { if (sSelf != null) sSelf.dispose(); if (sMonitor != null) sMonitor.getClass().getMethod("dispose").invoke(sMonitor); } catch (Throwable ignored) { }
                sSelf = null; sMonitor = null;
            } });
        }
        private static void pilfer() throws Throwable { sMonitor.getClass().getMethod("pilferPointers").invoke(sMonitor); }

        private boolean asked; private static Method sRead;
        public void onBatchedInputEventPending(int source) {
            if (asked) return; asked = true;
            Choreographer.getInstance().postFrameCallback(new Choreographer.FrameCallback() { @Override public void doFrame(long now) {
                asked = false; if (sSelf != Gesture.this) return; Slide.sInFrame = true;
                try { read(now); } finally { Slide.sInFrame = false; }
            } });
        }
        private void read(long now) {
            try { if (sRead == null) sRead = android.view.InputEventReceiver.class.getMethod("consumeBatchedInputEvents", long.class); sRead.invoke(this, now); }
            catch (Throwable t) { Health.problem("SideFeed", "Smooth", "The feed can't follow your finger frame by frame: " + t); }
        }
        @Override public void onInputEvent(android.view.InputEvent e) {
            try { if (e instanceof MotionEvent) touch((MotionEvent) e); } catch (Throwable t) { Health.problem("SideFeed", "Swipe", String.valueOf(t)); } finally { finishInputEvent(e, true); }
        }

        private void flicked(MotionEvent e) {
            float dx = e.getRawX() - x0; speed.addMovement(e); speed.computeCurrentVelocity(1000); final float v = speed.getXVelocity(); final int ask = sAsked, toward = dx < 0 ? 1 : -1;
            if (Math.abs(dx) < slop * 2 || Math.abs(dx) < Math.abs(e.getRawY() - y0) * 1.2f || Math.abs(v) < 700 || toward != side(true)) return;
            sMain.postDelayed(new Guarded() { private int tries; @Override void go() {
                if (sAsked != ask || !locked() || Slide.sOpen) return; if (sAnswered != ask) { if (++tries < 12) sMain.postDelayed(this, 8); return; } if (sLockBusy != null) { note("left alone, " + sLockBusy); return; }
                if (!sLock || Slide.sSide != toward) place(true); state(true); cover(true); Slide.settle(true, v);
            } }, 4);
        }

        private static final String SOON = "Right after an app"; private static final int TIME = 1200; private long rose = -10000; private boolean rising, late; private float gap; private int landed;
        private boolean soon() { return android.os.SystemClock.uptimeMillis() - rose < TIME && sHomeGoogle && y0 < height() - 34 * density() && !homeOnTop() && !assistant(); }

        private long lookedAt; private boolean assistant() { long now = android.os.SystemClock.uptimeMillis(); if (now - lookedAt < 32) return sGuest; lookedAt = now; onSmallWindow(x0, y0); return sGuest; }
        private void soonAfter(MotionEvent e) {
            final float dx = e.getRawX() - x0, dy = e.getRawY() - y0; speed.addMovement(e); speed.computeCurrentVelocity(1000); final float v = speed.getXVelocity(); final int toward = dx < 0 ? 1 : -1, ask = landed; final long at = android.os.SystemClock.uptimeMillis();
            if (toward != side(false) || Math.abs(dx) < slop * 2 || Math.abs(dx) < Math.abs(dy) * 1.2f || (Math.abs(v) > 700 ? v * dx < 0 : Math.abs(dx) < Slide.width() * 0.5f)) return;
            sFast.post(new Guarded() { @Override void go() {
                long after = android.os.SystemClock.uptimeMillis() - at; if (ask != landed || Slide.sOpen || sSelf != Gesture.this) return; if (after > 700) { return; }
                if (!homeOnTop() || sBusy) { if (assistant()) { return; } sFast.postDelayed(this, 8); return; }
                if (locked() || shades() || !atEdge(toward) || !sReady && sPhoto == null) return;
                if (sLock || Slide.sSide != toward) place(false); raise(); sMain.post(new Runnable() { @Override public void run() { state(true); } }); Slide.settle(true, v);
                sMain.postDelayed(new Guarded() { @Override void go() { if (Slide.sOpen || !homeOnTop()) Health.solved("SideFeed", SOON); else Health.problem("SideFeed", SOON, "A swipe right after you closed an app didn't open the feed"); } }, 400);
            } });
        }
        private void touch(MotionEvent e) throws Throwable {
            int act = e.getActionMasked(); if (act == MotionEvent.ACTION_DOWN) { landed++; rising = !Slide.sOpen && e.getRawY() > height() - 34 * density(); }
            else if (rising && (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL)) { rising = false; float up = y0 - e.getRawY(); if (up >= Math.abs(e.getRawX() - x0) && !(e.getEventTime() - downAt > 300 && up < 3 * slop)) rose = android.os.SystemClock.uptimeMillis(); }
            switch (act) {
                case MotionEvent.ACTION_DOWN:
                    x0 = e.getRawX(); y0 = e.getRawY(); taken = false; dead = false; back = false; moved = false; late = false; gap = 0; downAt = e.getEventTime(); sWhy = "not decided"; edge = Slide.sOpen && sLock && (x0 < 24 * density() || x0 > Slide.width() - 24 * density()); open = Slide.sOpen; from = Slide.sAt; locked = locked();
                    if (open) { sTouched = android.os.SystemClock.uptimeMillis(); armed = sLock ? lockPlain() : homeOnTop(); }
                    else if (locked) { armed = sLockGoogle && (sReady || sPhoto != null) && lockPlain(); if (armed) lockTouch(x0, y0); }
                    else { armed = sHomeGoogle && homeOnTop(); if (!armed && !locked && soon()) armed = late = true; }
                    if (armed && (PixelCrop.showing() || !locked && (shades() || PixelDesk.holds() || PixelDesk.corner(x0, y0)))) armed = false;
                    if (!armed && !locked) { sWhy = "not armed: on " + sHomeGoogle + " home " + homeOnTop() + " open " + open + " shade " + shades() + " cropping " + PixelCrop.showing() + " workspace " + PixelDesk.holds() + " corner " + PixelDesk.corner(x0, y0); if (homeOnTop()) note(sWhy); } if (locked && open) LockAwake.touched(sContext); bar = open && armed && y0 > height() - 30 * sContext.getResources().getDisplayMetrics().density;
                    leaving = 0; lifted = false; if (locked && sStory == AWAY) { float d = density(); leaving = y0 > height() - 32 * d ? 2 : x0 < 40 * d || x0 > Slide.width() - 40 * d ? 1 : 0; if (leaving != 0) FeedPage.take(sFast); } else if (!locked && open && !armed && (x0 < 40 * density() || x0 > Slide.width() - 40 * density())) { leaving = 1; FeedPage.take(sFast); }
                    speed = VelocityTracker.obtain(); speed.addMovement(e); break;
                case MotionEvent.ACTION_POINTER_DOWN: if (!taken) { dead = true; sWhy = "two fingers"; } break;
                case MotionEvent.ACTION_MOVE:
                    if (leaving == 2) {
                        float ux = e.getRawX() - x0, uy = e.getRawY() - y0; speed.addMovement(e);
                        if (!lifted) { if (Math.abs(ux) > slop && Math.abs(ux) > -uy) { leaving = 0; FeedPage.free(); return; } if (-uy < slop) return; lifted = true; pilfer(); FeedPage.hold(true); Slide.under(); }
                        FeedPage.drag(ux, uy + slop, Slide.width(), height()); return;
                    }
                    if (locked && (open || taken)) LockAwake.touched(sContext);
                    if (!armed || dead) return;
                    speed.addMovement(e);
                    float dx = e.getRawX() - x0, dy = e.getRawY() - y0;
                    if (bar) return;
                    if (!taken) {

                        if (!moved && Math.hypot(dx, dy) > slop) { moved = true; if (!open && e.getEventTime() - downAt > ViewConfiguration.getLongPressTimeout() * (locked ? 0.95f : 0.72f)) { dead = true; sWhy = "held"; note("left alone, the finger was held"); return; } }
                        if (Math.abs(dy) > slop && Math.abs(dy) > Math.abs(dx)) { if (open) sScrolled = true; dead = true; sWhy = "up or down"; return; }

                        if (Math.abs(dx) < (open ? slop * 0.8f : slop) || Math.abs(dx) < Math.abs(dy) * 1.2f) return;
                        if (late) { if (!homeOnTop()) { if (assistant()) { late = armed = false; dead = true; } return; } late = false; gap = dx - Math.signum(dx) * slop; }
                        if (locked && !open && sAnswered != sAsked) return;
                        if (locked && !open && sLockBusy != null || !locked && !open && sBusy) { sWhy = locked ? sLockBusy : "the home screen was busy"; note("left alone, " + sWhy); dead = true; return; }
                        if (!locked && (open ? onVideo(x0, y0) : onSmallWindow(x0, y0))) { dead = true; sWhy = "small window"; return; }
                        int toward = dx < 0 ? 1 : -1;
                        if (open) { if (toward == Slide.sSide) { if (!edge) { pilfer(); dead = true; return; }
                            taken = back = true; pilfer(); return; } }
                        else {
                            if (!sReady && sPhoto == null || toward != side(locked)) { dead = true; sWhy = toward != side(locked) ? "the other way" : "Google's feed wasn't there"; return; }
                            if (!locked && !atEdge(toward)) { sWhy = "page " + sPage + " of " + sPages; note("left alone, " + sWhy); dead = true; return; }
                            if (sLock != locked || Slide.sSide != toward) place(locked);
                        }
                        if (!locked && shades()) { sWhy = "the shade was open"; note("left alone, " + sWhy); dead = true; return; }

                        if (!open && !locked && sReady && sThere == 0) { sReady = false; sMain.post(new Guarded() { @Override void go() { gone("when you swiped"); } }); }
                        if (gap != 0) Health.solved("SideFeed", SOON); taken = true; sWhy = "taken"; x0 += Math.signum(dx) * slop + gap; from = open || Slide.sSide == toward && sLock == locked ? Slide.sAt : 1;
                        if (!locked && !open) raise();
                        pilfer();
                        if (!open) sMain.post(new Runnable() { @Override public void run() { state(true); if (sLock) cover(true); } });
                        dx = e.getRawX() - x0;
                    }
                    if (back) return; if (gap != 0) { float more = Math.abs(gap) < 1 ? gap : gap * 0.2f; x0 -= more; gap -= more; dx = e.getRawX() - x0; }
                    Slide.drag(from + dx * Slide.sSide / Slide.width());
                    break;
                case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                    if (leaving == 2 && lifted) {
                        speed.addMovement(e); speed.computeCurrentVelocity(1000); float v = speed.getYVelocity() / density(), far = (y0 - e.getRawY()) / height(); boolean go = e.getActionMasked() == MotionEvent.ACTION_UP && (Math.abs(v) > 350 ? v < 0 : far > 0.14f);
                        if (go) { FeedPage.released(); sMain.post(ENDING); sendBack(); } else FeedPage.back(new Runnable() { @Override public void run() { if (sStory == AWAY) { Slide.park(); sMain.post(ON_LOCK); } } });
                    } else if (leaving == 2) FeedPage.free();
                    lifted = false; leaving = 0;
                    if (back) { if (e.getActionMasked() == MotionEvent.ACTION_UP && Math.abs(e.getRawX() - x0) > 32 * density()) sMain.post(new Guarded() { @Override void go() { SideFeed.back(); } }); }
                    else if (taken) {
                        speed.addMovement(e); speed.computeCurrentVelocity(1000); float v = speed.getXVelocity();
                        boolean open = e.getActionMasked() == MotionEvent.ACTION_CANCEL ? Slide.sOpen : Math.abs(v) > 700 ? v * Slide.sSide < 0 : Slide.sAt < 0.5f;
                        Slide.settle(open, v); if (!open && sLock) sMain.post(new Runnable() { @Override public void run() { cover(false); } });
                    }
                    else if (late && armed && !dead && act == MotionEvent.ACTION_UP && speed != null) soonAfter(e);
                    else if (armed && !dead && locked && !open && sAnswered != sAsked && e.getActionMasked() == MotionEvent.ACTION_UP && speed != null) flicked(e);
                    if (speed != null) { speed.recycle(); speed = null; } armed = false; break;
                default:
            }
        }
    }

    private static int sHeight;
    private static int height() { if (sHeight == 0) { android.graphics.Point p = new android.graphics.Point(); ((WindowManager) sContext.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealSize(p); sHeight = p.y; } return sHeight; }
    private static String sLauncher;

    private static String launcher() {
        if (sLauncher != null) return sLauncher; String home = null; try { home = sContext.getPackageManager().resolveActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0).activityInfo.packageName; } catch (Throwable t) { Health.caught(t); }
        if (home == null || home.equals("android") || home.equals("com.android.settings")) return "com.google.android.apps.nexuslauncher"; return sLauncher = home;
    }

    static boolean homeOnTop() {
        try {
            if (((android.app.KeyguardManager) sContext.getSystemService(Context.KEYGUARD_SERVICE)).isKeyguardLocked()) return false;
            java.util.List<android.app.ActivityManager.RunningTaskInfo> t = ((android.app.ActivityManager) sContext.getSystemService(Context.ACTIVITY_SERVICE)).getRunningTasks(1);
            return !t.isEmpty() && t.get(0).topActivity != null && launcher().equals(t.get(0).topActivity.getPackageName());
        } catch (Throwable t) { return false; }
    }
}
