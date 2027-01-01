package io.github.pixelsuite;

import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;

final class FeedBar {
    private FeedBar() {}
    private static final String CONTROLLER = "com.android.systemui.statusbar.phone.LightBarControllerImpl"; private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static WeakReference<Object> sBar = new WeakReference<Object>(null); private static Method sUpdate, sArea, sDark; private static Field sRegions;
    private static volatile int sFrom, sTo, sWide = 1; private static volatile boolean sOnLock, sBehind; private static int sSaid = -1; private static boolean sParts, sHomeDark;

    static void install(ClassLoader cl) {
        try {
            Class<?> c = Xp.findClass(CONTROLLER, cl); sRegions = c.getDeclaredField("mAppearanceRegions"); sRegions.setAccessible(true); for (Method m : c.getDeclaredMethods()) if (m.getName().equals("updateStatus") && m.getParameterTypes().length == 1) sUpdate = m;
            if (sUpdate == null) throw new NoSuchMethodException("updateStatus"); sUpdate.setAccessible(true);
            if (Xp.hookAllConstructors(c, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { for (Object a : p.args) if (a instanceof Integer && (Integer) a != 0) return; sBar = new WeakReference<Object>(p.thisObject); } }).isEmpty()) throw new NoSuchMethodException("its constructor");
            for (Method m : c.getDeclaredMethods()) if (m.getName().equals("onStatusBarAppearanceChanged")) Xp.deoptimize(m);
            Xp.hookMethod(sUpdate, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
                if (p.thisObject != sBar.get()) return; if (sWhite) { try { sWasWhite = true; area(p.thisObject, null); dark(p.thisObject, false); p.setResult(null); } catch (Throwable t) { Health.problem("PixelDesk", "Status bar", "Its icons may be hard to see over the Workspace: " + t); } return; }
                if (!on()) return;
                try { if (paint(p.thisObject, (Object[]) p.args[0])) p.setResult(null); } catch (Throwable t) { Health.problem("SideFeed", "Status bar", "Its icons couldn't take the feed's color: " + t); }
            } }); Health.solved("SideFeed", "Status bar");
        } catch (Throwable t) { Health.problem("SideFeed", "Status bar", "The status bar's colors weren't found: " + t); }
    }

    static void cover(float at, int side, int width, boolean lock) {
        int edge = Math.round(Math.max(0, Math.min(1, at)) * width), from = side > 0 ? edge : 0, to = side > 0 ? width : width - edge, step = Math.max(1, width / 48), said = at >= 1 ? -1 : at <= 0 ? 0 : 1 + edge / step; if (lock) said += 1000;
        sFrom = from; sTo = at >= 1 ? from : to; sWide = width; sOnLock = lock; if (said == sSaid) return; sSaid = said; turn(); if (at <= 0) check();
    }
    private static boolean google() { return !sOnLock && !sBehind && sTo > sFrom; }
    private static boolean on() { return sWidgets != null || !(sOnLock || sBehind || sTo <= sFrom); }

    private static final String ASK = "io.github.roviandev.pixelsuite.WIDGETS_BAR"; private static volatile int[] sWidgets;
    private static final Runnable REST = new Runnable() { @Override public void run() { sWidgets = null; sParts = false; turn(); } };
    private static volatile int sCaller = -1; private static final android.os.Binder HERE = new android.os.Binder() {
        @Override protected boolean onTransact(int code, android.os.Parcel in, android.os.Parcel out, int flags) throws android.os.RemoteException {
            if (code != 1) return super.onTransact(code, in, out, flags); if (getCallingUid() != sCaller) return true; int[] w = new int[5]; in.readIntArray(w); int rest = in.readInt();
            MAIN.removeCallbacks(REST); sWidgets = w; turn(); if (rest == 1) MAIN.postDelayed(REST, 320); return true;
        }
    };
    static void serve(final android.content.Context c) {
        try {
            android.content.BroadcastReceiver.class.getMethod("getSentFromPackage"); android.content.BroadcastReceiver r = new android.content.BroadcastReceiver() { @Override public void onReceive(android.content.Context x, android.content.Intent i) {
                try {
                    String from = (String) android.content.BroadcastReceiver.class.getMethod("getSentFromPackage").invoke(this); int uid = (Integer) android.content.BroadcastReceiver.class.getMethod("getSentFromUid").invoke(this); if (from == null || !from.equals(home(c))) return;
                    android.os.IBinder link = i.getExtras() == null ? null : i.getExtras().getBinder("link"); if (link == null) return; sCaller = uid; link.linkToDeath(new android.os.IBinder.DeathRecipient() { @Override public void binderDied() { MAIN.post(REST); } }, 0);
                    android.os.Parcel p = android.os.Parcel.obtain(); try { p.writeStrongBinder(HERE); link.transact(1, p, null, android.os.IBinder.FLAG_ONEWAY); } finally { p.recycle(); } Health.solved("WidgetPanel", "Status bar");
                } catch (Throwable t) { Health.problem("WidgetPanel", "Status bar", "Its icons change halfway instead of where the feed is: " + t); }
            } };
            android.content.Context.class.getMethod("registerReceiver", android.content.BroadcastReceiver.class, android.content.IntentFilter.class, int.class).invoke(c, r, new android.content.IntentFilter(ASK), 2);
        } catch (Throwable t) { Health.problem("WidgetPanel", "Status bar", "Its icons change halfway instead of where the feed is: " + t); }
    }
    private static String home(android.content.Context c) { android.content.pm.ResolveInfo r = c.getPackageManager().resolveActivity(new android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_HOME), 0); return r == null || r.activityInfo == null ? null : r.activityInfo.packageName; }

    static final class Widgets {
        private static volatile android.os.IBinder sBarLink; private static android.content.Context sApp; private static int sTries, sTold = Integer.MIN_VALUE; private static long sAskedAt = -10000;
        private static final android.os.Binder ME = new android.os.Binder() {
            @Override protected boolean onTransact(int code, android.os.Parcel in, android.os.Parcel out, int flags) throws android.os.RemoteException {
                if (code != 1) return super.onTransact(code, in, out, flags); final android.os.IBinder b = in.readStrongBinder(); if (b == null) return true;
                b.linkToDeath(new DeathRecipient() { @Override public void binderDied() { if (sBarLink == b) sBarLink = null; sTries = 0; MAIN.postDelayed(AGAIN, 3000); } }, 0); sTold = Integer.MIN_VALUE; sBarLink = b; MAIN.removeCallbacks(AGAIN); return true;
            }
        };
        private static final Runnable AGAIN = new Runnable() { @Override public void run() { if (sBarLink == null && sApp != null) { sAskedAt = -10000; ask(sApp); } } };
        static void ask(android.content.Context c) {
            if (sBarLink != null) return; long now = android.os.SystemClock.uptimeMillis(); if (now - sAskedAt < 2000) return; sAskedAt = now; sApp = c.getApplicationContext(); android.os.Bundle b = new android.os.Bundle(); b.putBinder("link", ME);
            FeedLinks.sendAsMe(sApp, new android.content.Intent(ASK).setPackage("com.android.systemui").addFlags(android.content.Intent.FLAG_RECEIVER_FOREGROUND).putExtras(b)); MAIN.removeCallbacks(AGAIN); if (++sTries < 12) MAIN.postDelayed(AGAIN, 3000);
        }
        static boolean ready() { return sBarLink != null; }

        private static float sWas; private static long sWasAt;
        static void cover(float open, boolean right, int width, boolean feed, boolean home) {
            android.os.IBinder b = sBarLink; if (b == null || width <= 0) return; long now = System.nanoTime(); float ms = (now - sWasAt) / 1e6f, ahead = ms > 2 && ms < 40 && open > 0 && open < 1 ? (open - sWas) / ms * 12 : 0; if (ms > 2) { sWas = open; sWasAt = now; }
            int seen = Math.round(Math.max(0, Math.min(1, open + ahead)) * width), step = Math.max(1, width / 48), said = (open <= 0 ? -1 : open >= 1 ? 1000 : seen / step) * 4 + (feed ? 2 : 0) + (home ? 1 : 0); if (said == sTold) return; sTold = said;
            android.os.Parcel p = android.os.Parcel.obtain(); try { p.writeIntArray(new int[]{right ? width - seen : 0, right ? width : seen, width, feed ? 1 : 0, home ? 1 : 0}); p.writeInt(open <= 0 || open >= 1 ? 1 : 0); b.transact(1, p, null, android.os.IBinder.FLAG_ONEWAY); } catch (Throwable t) { sBarLink = null; } finally { p.recycle(); }
        }
    }

    private static volatile boolean sWhite; private static boolean sWasWhite;
    static void white(boolean on) { if (on == sWhite) return; sWhite = on; turn(); }
    static void behind(boolean app) { if (app == sBehind) return; sBehind = app; MAIN.post(TURN); if (!app) check(); }
    static void turn() { MAIN.removeCallbacks(TURN); MAIN.post(TURN); }
    private static final Runnable TURN = new Runnable() { @Override public void run() {
        try {
            Object c = sBar.get(); if (c == null || sUpdate == null) return; if (sWasWhite && !sWhite) { sWasWhite = false; boolean home = false; Object[] all = (Object[]) sRegions.get(c); if (all != null) for (Object r : all) if ((((Number) Xp.callMethod(r, "getAppearance")).intValue() & 8) != 0) home = true; dark(c, home); } if (sParts && !on()) { sParts = false; dark(c, sHomeDark); } sUpdate.invoke(c, sRegions.get(c));
        } catch (Throwable t) { Health.problem("SideFeed", "Status bar", "Its icons couldn't follow the feed: " + t); }
    } };
    private static boolean paint(Object c, Object[] regions) throws Throwable {
        int mode = ((Number) Xp.getObjectField(c, "mStatusBarMode")).intValue(); if (mode == 1) return false; int[] w = google() ? null : sWidgets; boolean feed = w != null ? w[3] == 1 : SideFeed.light(), home = false; int first = w != null ? w[0] : sFrom, last = w != null ? w[1] : sTo, wide = w != null ? w[2] : sWide;
        if (w != null) home = w[4] == 1; else if (mode == 0 || mode == 6) for (Object r : regions) if ((((Number) Xp.callMethod(r, "getAppearance")).intValue() & 8) != 0) home = true; sHomeDark = home; boolean all = first <= 0 && last >= wide;
        if (all || home == feed || last <= first) { sParts = false; area(c, null); dark(c, all ? feed : home); return true; }
        int from = feed ? first : first <= 0 ? last : 0, to = feed ? last : first <= 0 ? wide : first; ArrayList<Rect> black = new ArrayList<Rect>(); black.add(new Rect(from, 0, to, 400)); sParts = true; area(c, black); dark(c, true); return true;
    }

    private static Field sAreas; private static boolean sAreasSaid;
    private static void fresh(Object d) { try { if (sAreas == null) { sAreas = d.getClass().getDeclaredField("mTintAreas"); sAreas.setAccessible(true); } sAreas.set(d, new ArrayList<Object>((java.util.Collection<?>) sAreas.get(d))); if (!sAreasSaid) { sAreasSaid = true; Health.solved("SideFeed", "Status bar icons"); } } catch (Throwable t) { if (!sAreasSaid) { sAreasSaid = true; Health.problem("SideFeed", "Status bar icons", "The clock and signal may keep the wrong color over the feed: " + t); } } }
    private static Method find(Object on, String name) throws NoSuchMethodException { for (Class<?> k = on.getClass(); k != null; k = k.getSuperclass()) for (Method m : k.getDeclaredMethods()) if (m.getName().equals(name) && m.getParameterTypes().length > 0 && !java.lang.reflect.Modifier.isAbstract(m.getModifiers())) { m.setAccessible(true); return m; } throw new NoSuchMethodException(name); }
    private static void area(Object c, ArrayList<Rect> black) throws Throwable { Object d = Xp.getObjectField(c, "mStatusBarIconController"); fresh(d); if (sArea == null) sArea = find(d, "setIconsDarkArea"); sArea.invoke(d, new Object[]{black}); }

    private static boolean sLastSaid;
    private static void last(Object t) {
        try { Object fade = Xp.getObjectField(t, "mTintAnimator"); if (fade instanceof android.animation.Animator && ((android.animation.Animator) fade).isStarted()) ((android.animation.Animator) fade).cancel(); if (Boolean.TRUE.equals(Xp.getObjectField(t, "mTintChangePending"))) Xp.setObjectField(t, "mTintChangePending", false); }
        catch (Throwable x) { if (!sLastSaid) { sLastSaid = true; Health.problem("SideFeed", "Status bar icons", "The clock and signal may keep the wrong color over the feed: " + x); } }
    }

    private static int sWrong; private static final Runnable CHECK = new Runnable() { @Override public void run() {
        Object c = sBar.get(); if (c == null || sWidgets != null || sWhite || !on() || sFrom > 0 || sTo < sWide) return;
        try {
            int mode = ((Number) Xp.getObjectField(c, "mStatusBarMode")).intValue(); if (mode == 1) return; float want = SideFeed.light() ? 1 : 0, now = ((Number) Xp.getObjectField(Xp.getObjectField(Xp.getObjectField(c, "mStatusBarIconController"), "mTransitionsController"), "mDarkIntensity")).floatValue(); if (Math.abs(want - now) < 0.1f) { if (sWrong > 0) Health.solved("SideFeed", "Icon color"); sWrong = 0; return; }
            if (++sWrong == 3) Health.problem("SideFeed", "Icon color", "The clock and signal had the wrong color over the feed again and again"); turn(); if (sWrong < 4) MAIN.postDelayed(this, 500);
        } catch (Throwable x) { Health.problem("SideFeed", "Icon color", "Can't tell whether the clock and signal can be read over the feed: " + x); }
    } };
    private static void check() { MAIN.removeCallbacks(CHECK); MAIN.postDelayed(CHECK, 700); }
    private static void dark(Object c, boolean dark) throws Throwable {
        Object t = Xp.getObjectField(Xp.getObjectField(c, "mStatusBarIconController"), "mTransitionsController"); last(t); if (sDark == null) sDark = find(t, "setIconsDark"); Class<?>[] types = sDark.getParameterTypes(); Object[] a = new Object[types.length]; for (int i = 0; i < a.length; i++) a[i] = i == 0 ? dark : Boolean.FALSE; sDark.invoke(t, a);
    }
}
