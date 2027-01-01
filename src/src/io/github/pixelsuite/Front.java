package io.github.pixelsuite;

import android.app.ActivityManager;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.os.Binder;
import android.os.PowerManager;
import android.os.SystemClock;

import java.util.List;

final class Front {
    private Front() {}
    private static final String WALLET = "com.google.android.apps.walletnfcrel", PHOTOS = "com.google.android.apps.photos";
    private static int sTask = -1, sKind; private static long sAt; private static boolean sSwiped;

    static void toggle(final Context c, final boolean wallet, final String part) {
        Bg.handler().post(new Guarded() { @Override void go() {
            long who = Binder.clearCallingIdentity();
            try {
                ActivityManager.RunningTaskInfo top = top(c); int kind = wallet ? 2 : 1;
                if (top != null && ours(top, kind) && !hidden(c)) { if (kind == 1 && filming(c)) return; Haptics.click(c); close(c, part, 0); return; }
                if (SystemClock.uptimeMillis() - sAt < 900) return;
                sAt = SystemClock.uptimeMillis(); sKind = kind; sSwiped = wallet && locked(c) && !((KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE)).isKeyguardSecure(); int before = top == null ? -1 : id(top); sTask = -1; Haptics.click(c);
                if (wallet) wallet(c); else VolumeCamera.open(policy(), c);
                remember(c, before, part, 0);
            } catch (Throwable t) { Health.problem(part, "Open", String.valueOf(t)); } finally { Binder.restoreCallingIdentity(who); }
        } });
    }
    @SuppressWarnings("deprecation") private static ActivityManager.RunningTaskInfo top(Context c) {
        List<ActivityManager.RunningTaskInfo> all = ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getRunningTasks(1); return all == null || all.isEmpty() ? null : all.get(0);
    }
    private static int id(Object task) { return ((Number) Xp.getObjectField(task, "taskId")).intValue(); }
    private static boolean ours(ActivityManager.RunningTaskInfo t, int kind) {
        if (sKind == kind && id(t) == sTask) return true; String app = t.topActivity == null ? "" : t.topActivity.getPackageName();
        return kind == 1 ? PixelCamera.PACKAGE.equals(app) : WALLET.equals(app) || t.topActivity != null && t.topActivity.getClassName().contains("tapandpay");
    }
    static boolean locked(Context c) { return ((KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE)).isKeyguardLocked(); }
    private static boolean awake(Context c) { return ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).isInteractive(); }
    private static boolean hidden(Context c) { return !awake(c) || locked(c) && !Boolean.TRUE.equals(Xp.callMethod(policy(), "isKeyguardOccluded")); }
    private static boolean filming(Context c) {
        try {
            int uid = c.getPackageManager().getApplicationInfo(PixelCamera.PACKAGE, 0).uid;
            for (Object r : (List<?>) AudioManager.class.getMethod("getActiveRecordingConfigurations").invoke(c.getSystemService(Context.AUDIO_SERVICE))) if (Integer.valueOf(uid).equals(Xp.callMethod(r, "getClientUid"))) return true;
        } catch (Throwable t) { Health.caught(t); }
        return false;
    }
    private static void remember(final Context c, final int before, final String part, final int tries) {
        Bg.handler().postDelayed(new Guarded() { @Override void go() {
            long who = Binder.clearCallingIdentity();
            try {
                ActivityManager.RunningTaskInfo t = top(c); if (t != null && !hidden(c) && (id(t) != before || ours(t, sKind))) { sTask = id(t); Health.solved(part, "Opened"); return; }
                if (tries < 12) remember(c, before, part, tries + 1); else if (awake(c)) Health.problem(part, "Opened", (sKind == 2 ? "Wallet" : "The camera") + " didn't show up within 4 seconds");
            } finally { Binder.restoreCallingIdentity(who); }
        } }, 330);
    }
    private static void close(final Context c, final String part, final int n) {
        final ActivityManager.RunningTaskInfo t = top(c); if (t == null) return; final boolean locked = locked(c); back(id(t)); sTask = -1; final int kind = sKind;
        if (sSwiped && !locked) { sSwiped = false; Xp.callMethod(policy(), "lockNow", (Object) null); Health.solved(part, "Close"); return; }
        Bg.handler().postDelayed(new Guarded() { @Override void go() {
            long who = Binder.clearCallingIdentity();
            try {
                ActivityManager.RunningTaskInfo now = top(c); boolean still = now != null && !hidden(c) && (id(now) == id(t) || locked && locked(c) || ours(now, kind) || locked && now.topActivity != null && PHOTOS.equals(now.topActivity.getPackageName()));
                if (!still) { Health.solved(part, "Close"); return; }
                if (n < 3) close(c, part, n + 1); else Health.problem(part, "Close", now.topActivity + " stayed open");
            } finally { Binder.restoreCallingIdentity(who); }
        } }, 520);
    }
    static void back(int id) {
        Object atms = Xp.callStaticMethod(find("android.os.ServiceManager"), "getService", "activity_task"), lock = Xp.getObjectField(atms, "mGlobalLock");
        synchronized (lock) {
            Object task = Xp.callMethod(Xp.getObjectField(atms, "mRootWindowContainer"), "anyTaskForId", id); if (task == null) return;
            Xp.callMethod(Xp.callMethod(task, "getRootTask"), "moveTaskToBack", task);
        }
    }
    private static Class<?> find(String name) { return Xp.findClass(name, PixelKit.loader()); }
    static Object service(String name) { return Xp.callStaticMethod(find("com.android.server.LocalServices"), "getService", find(name)); }
    static Object policy() { return service("com.android.server.policy.WindowManagerPolicy"); }

    private static void wallet(final Context c) throws Throwable {
        if (!awake(c)) { VolumeCamera.wakeFor(c); SystemClock.sleep(220); }
        Object bar = service("com.android.server.statusbar.StatusBarManagerInternal");
        if (locked(c) && bar != null) { Xp.callMethod(bar, "onWalletLaunchGestureDetected"); return; }
        Intent i = c.getPackageManager().getLaunchIntentForPackage(WALLET);
        if (i == null) { if (bar != null) Xp.callMethod(bar, "onWalletLaunchGestureDetected"); return; }
        Xp.callMethod(c, "startActivityAsUser", i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), Class.forName("android.os.UserHandle").getField("CURRENT").get(null));
    }
    static void check(PixelKit.Kit k) {
        k.methods(k.cls("com.android.server.wm.Task"), "moveTaskToBack", 1); k.methods(k.cls("com.android.server.wm.RootWindowContainer"), "anyTaskForId", 1); k.field("com.android.server.wm.ActivityTaskManagerService", "mRootWindowContainer"); k.field("com.android.server.wm.ActivityTaskManagerService", "mGlobalLock");
        k.methods(k.cls("com.android.server.policy.PhoneWindowManager"), "isKeyguardOccluded", 0); try { k.cls("com.android.server.statusbar.StatusBarManagerInternal").getMethod("onWalletLaunchGestureDetected"); } catch (NoSuchMethodException gone) { throw new IllegalStateException("StatusBarManagerInternal#onWalletLaunchGestureDetected not found"); }
    }
}
