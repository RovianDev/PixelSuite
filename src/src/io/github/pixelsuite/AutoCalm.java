package io.github.pixelsuite;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.display.DisplayManager;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.PowerManager;
import android.util.SparseArray;
import android.view.Display;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

final class AutoCalm {
    private AutoCalm() {}
    static final String HEALTH = "AutoCalm"; private static final String TAG = "AutoCalm", CLOCK = "Clock", STUCK = "Stuck", SLOT = "PRIORITY_SYNCHRONIZED_RENDER_FRAME_RATE"; private static final float RATE = 60;
    private static Handler sWork; private static Context sContext; private static Object sVotes, sVote; private static Method sSet; private static int sSlot = -1; private static volatile boolean sOn; private static volatile boolean sCar; private static long sNudged;

    static void start(final Context c, final ClassLoader cl) {
        sContext = c; HandlerThread t = new HandlerThread(TAG); t.start(); sWork = new Handler(t.getLooper());
        sWork.postDelayed(new Guarded() { @Override void go() { ready(cl); } }, 15000);
        try {
            int n = Xp.hookAllMethods(Class.forName("com.android.server.wm.BLASTSyncEngine$SyncGroup$1CommitCallback", false, cl), "run", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { sWork.post(AutoCalm::stuck); } }).size(); if (n == 0) throw new NoSuchMethodException("run"); Health.placed();
        } catch (Throwable x) { Health.trace(TAG, "windows that get stuck aren't noticed: " + x); }
        try {
            if (Xp.hookAllMethods(Class.forName("com.android.server.wm.DisplayContent", false, cl), "applySurfaceChangesTransaction", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
                if (!sCar) return; try { if (!Boolean.TRUE.equals(Xp.callMethod(p.thisObject, "isLayoutNeeded")) || !AutoAny.CAR.equals(Xp.getObjectField(Xp.callMethod(p.thisObject, "getDisplayInfo"), "ownerPackageName"))) return; final java.util.HashSet<Integer> now = new java.util.HashSet<Integer>(); java.util.function.Consumer<Object> each = w -> now.add((Integer) Xp.callMethod(w, "getOwningUid")); Xp.callMethod(p.thisObject, "forAllWindows", each, true); if (!sFree.containsAll(now)) sWork.post(() -> { for (int uid : now) free(uid); }); } catch (Throwable x) { Health.trace(TAG, "apps: " + x); }
            } }).isEmpty()) throw new NoSuchMethodException("applySurfaceChangesTransaction"); Health.placed();
        } catch (Throwable x) { Health.trace(TAG, "apps in the car: " + x); }
        early(cl); waits(cl);
    }

    private static void early(ClassLoader cl) {
        try {
            if (Xp.hookAllMethods(Class.forName("com.android.server.power.Notifier", false, cl), "onGroupWakefulnessChangeStarted", new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { if (sCar) for (int in : new int[]{60, 700}) sWork.postDelayed(AutoCalm::check, in); } }).isEmpty()) throw new NoSuchMethodException("onGroupWakefulnessChangeStarted"); Health.placed();
        } catch (Throwable x) { Health.trace(TAG, "the screen going off is noticed later: " + x); }
    }

    private static final String WAITS = "No waiting";
    private static void waits(ClassLoader cl) {
        try {
            if (Xp.hookAllMethods(Class.forName("com.android.server.wm.TransitionController", false, cl), "moveToCollecting", new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { if (!sCar) return; Object change = p.args[0]; for (int in : new int[]{330, 900}) sWork.postDelayed(() -> answer(p.thisObject, change), in); } }).isEmpty()) throw new NoSuchMethodException("moveToCollecting"); Health.placed();
        } catch (Throwable x) { Health.problem(HEALTH, WAITS, "The next app in your car can take five seconds to show: this Android changed: " + x.getMessage()); }
    }
    private static void answer(Object all, Object change) {
        try {
            synchronized (Xp.getObjectField(Xp.getObjectField(all, "mAtm"), "mGlobalLock")) {
                if (Xp.callMethod(all, "getCollectingTransition") != change || Boolean.TRUE.equals(Xp.callMethod(change, "allReady"))) return; Object track; try { track = Xp.getObjectField(change, "mReadyTrackerOld"); } catch (Throwable older) { track = Xp.getObjectField(change, "mReadyTracker"); }
                java.util.Map<?, ?> who = (java.util.Map<?, ?>) Xp.getObjectField(track, "mReadyGroups"); java.util.ArrayList<Object> car = new java.util.ArrayList<Object>(); for (java.util.Map.Entry<?, ?> e : who.entrySet()) if (!Boolean.TRUE.equals(e.getValue()) && e.getKey() != null) { Object screen = Xp.callMethod(e.getKey(), "getDisplayContent"); if (screen != null && !Integer.valueOf(Display.DEFAULT_DISPLAY).equals(Xp.callMethod(screen, "getDisplayId"))) car.add(e.getKey()); }
                for (Object x : car) Xp.callMethod(change, "setReady", x, true); if (car.isEmpty()) return; boolean now = Boolean.TRUE.equals(Xp.callMethod(change, "allReady"));
            } Health.solved(HEALTH, WAITS);
        } catch (Throwable t) { Health.problem(HEALTH, WAITS, "The next app in your car can take five seconds to show: " + t); }
    }

    private static final String FREE = "Nobody held back"; private static final int RATE_OF_APP = 1039; private static final java.util.Set<Integer> sFree = java.util.Collections.synchronizedSet(new java.util.HashSet<Integer>()); private static IBinder sScreens;
    private static void free(int uid) { if (!sCar || uid < 10000 || !sFree.add(uid)) return; rate(uid, 120); }
    private static void rate(int uid, float to) {
        try {
            if (sScreens == null || !sScreens.isBinderAlive()) sScreens = (IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "SurfaceFlinger"); android.os.Parcel in = android.os.Parcel.obtain(), out = android.os.Parcel.obtain();
            try { in.writeInterfaceToken("android.ui.ISurfaceComposer"); in.writeInt(uid); in.writeFloat(to); if (!sScreens.transact(RATE_OF_APP, in, out, 0)) throw new IllegalStateException("it doesn't answer"); } finally { in.recycle(); out.recycle(); } if (to > 0) Health.solved(HEALTH, FREE);
        } catch (Throwable t) { Health.problem(HEALTH, FREE, "Your car's screen can stay white for a while when you come back to an app: " + t); }
    }
    private static void everyone(boolean on) {
        if (!on) { Integer[] all = sFree.toArray(new Integer[0]); sFree.clear(); for (int uid : all) rate(uid, 0); return; } for (String app : new String[]{"com.android.systemui", AutoAny.CAR, AutoPairs.SELF}) try { free(sContext.getPackageManager().getApplicationInfo(app, 0).uid); } catch (Throwable t) { Health.trace(TAG, app + ": " + t); }
    }
    private static void ready(ClassLoader cl) {
        try {
            IBinder b = (IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "display"); Object service = null; for (Field f : b.getClass().getDeclaredFields()) if (f.getType().getName().endsWith(".DisplayManagerService")) { f.setAccessible(true); service = f.get(b); }
            sVotes = Xp.getObjectField(Xp.getObjectField(service, "mDisplayModeDirector"), "mVotesStorage"); Class<?> vote = Class.forName("com.android.server.display.mode.Vote", false, sVotes.getClass().getClassLoader()); Method name = vote.getDeclaredMethod("priorityToString", int.class), make = vote.getDeclaredMethod("forRenderFrameRates", float.class, float.class); name.setAccessible(true); make.setAccessible(true);
            for (int i = 0; i < 40; i++) if (SLOT.equals(name.invoke(null, i))) sSlot = i; sVote = make.invoke(null, 0f, RATE); sSet = sVotes.getClass().getDeclaredMethod("updateVote", int.class, int.class, vote); sSet.setAccessible(true); if (sSlot < 0) throw new IllegalStateException("no place for it");
            IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF); f.addAction(Intent.ACTION_SCREEN_ON); f.setPriority(IntentFilter.SYSTEM_HIGH_PRIORITY); sContext.registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { check(); } }, f, null, sWork);
            ((DisplayManager) sContext.getSystemService(Context.DISPLAY_SERVICE)).registerDisplayListener(new DisplayManager.DisplayListener() { @Override public void onDisplayAdded(int id) { check(); } @Override public void onDisplayRemoved(int id) { check(); } @Override public void onDisplayChanged(int id) { if (id == Display.DEFAULT_DISPLAY) check(); } }, sWork); check(); Health.solved(HEALTH, CLOCK);
        } catch (Throwable t) { Health.problem(HEALTH, CLOCK, "Your car's screen can turn white while your phone's screen is off: this Android changed: " + t); }
    }

    private static boolean car() { for (Display d : ((DisplayManager) sContext.getSystemService(Context.DISPLAY_SERVICE)).getDisplays("android.hardware.display.category.ALL_INCLUDING_DISABLED")) if (mine(d)) return true; for (Display d : ((DisplayManager) sContext.getSystemService(Context.DISPLAY_SERVICE)).getDisplays()) if (mine(d)) return true; return false; }
    private static boolean mine(Display d) { try { return d.getDisplayId() != Display.DEFAULT_DISPLAY && AutoAny.CAR.equals(Display.class.getMethod("getOwnerPackageName").invoke(d)); } catch (Throwable t) { return false; } }
    private static void check() { boolean car = PixelKit.sMember && car(), want = car && !((PowerManager) sContext.getSystemService(Context.POWER_SERVICE)).isInteractive(); if (car && !sCar) Health.solved(HEALTH, STUCK); boolean came = car != sCar; sCar = car; if (came) everyone(car); if (want == sOn) return; set(want); }
    private static void set(boolean on) {
        try { sSet.invoke(sVotes, Display.DEFAULT_DISPLAY, sSlot, on ? sVote : null); sOn = on; if (!on) return; Object there = ((SparseArray<?>) Xp.callMethod(sVotes, "getVotes", Display.DEFAULT_DISPLAY)).get(sSlot); if (there == null) throw new IllegalStateException("it didn't stay"); Health.solved(HEALTH, CLOCK); }
        catch (Throwable t) { Health.problem(HEALTH, CLOCK, "Your car's screen can turn white while your phone's screen is off: " + t); }
    }

    private static void stuck() {
        if (sSet == null || !car()) return; long now = android.os.SystemClock.uptimeMillis(); boolean dark = !((PowerManager) sContext.getSystemService(Context.POWER_SERVICE)).isInteractive(); if (now - sNudged < 3000) return; boolean twice = now - sNudged < 20000; sNudged = now;
        if (!twice) Health.trace(TAG, "a change didn't report back, the clock is set anew"); else Health.problem(HEALTH, STUCK, "Something on your car's screen didn't open or move for a moment" + (dark ? " while your phone's screen was off" : "")); if (!sOn) return; set(false); sWork.postDelayed(AutoCalm::check, 250);
    }
}
