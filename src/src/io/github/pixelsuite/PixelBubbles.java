package io.github.pixelsuite;

import android.app.ActivityManager;
import android.app.KeyguardManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ResolveInfo;
import android.os.Binder;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;

import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.List;
import java.util.concurrent.Executor;

final class PixelBubbles {
    private PixelBubbles() {}
    static final String APPS = PixelKit.PREFIX + "bubble_apps", OPEN = "io.github.roviandev.pixelsuite.BUBBLE_OPEN", NOW = "io.github.roviandev.pixelsuite.BUBBLE_NOW", UI = "com.android.systemui";
    private static final String GUARD = "android.permission.STATUS_BAR_SERVICE", STARTER = "com.android.server.wm.ActivityStarter", CONTROLLER = "com.android.wm.shell.bubbles.BubbleController", ENTRY = "com.android.wm.shell.shared.bubbles.logging.EntryPoint";
    private static final int GRANTS = Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION;

    static void route(PixelKit.Kit k, final int kind) {
        k.field(STARTER, "mRequest"); for (String f : new String[]{"intent", "callingPackage", "callingUid", "realCallingUid", "requestCode", "resultTo", "userId", "inTask"}) k.field(STARTER + "$Request", f);
        k.before(STARTER, "execute", 0, new PixelKit.Call() { @Override public void run(Xp.Param p) throws Throwable { if (taken(Xp.getObjectField(p.thisObject, "mRequest"), kind)) p.setResult(102); } });
    }
    private static boolean taken(Object r, int kind) throws Throwable {
        Intent i = (Intent) Xp.getObjectField(r, "intent"); String from = (String) Xp.getObjectField(r, "callingPackage"); final Context c = PixelKit.sContext;
        if (i == null || from == null || UI.equals(from) || Xp.getObjectField(r, "inTask") != null || ((Number) Xp.getObjectField(r, "requestCode")).intValue() >= 0 && Xp.getObjectField(r, "resultTo") != null || ((Number) Xp.getObjectField(r, "userId")).intValue() != 0) return false;
        String action = i.getAction(), to = i.getComponent() != null ? i.getComponent().getPackageName() : i.getPackage(); boolean web = Intent.ACTION_VIEW.equals(action) && i.getData() != null && String.valueOf(i.getData().getScheme()).startsWith("http");
        if (kind == 0 ? to == null || !PixelKit.apps(APPS).contains(to) || !Intent.ACTION_MAIN.equals(action) : kind == 1 ? !web || i.hasExtra("android.support.customtabs.extra.SESSION") : !(Intent.ACTION_SEND.equals(action) || Intent.ACTION_SEND_MULTIPLE.equals(action)) || i.getComponent() == null) return false;
        int uid = ((Number) Xp.getObjectField(r, "callingUid")).intValue(); long me = Binder.clearCallingIdentity();
        try {
            if (((KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE)).isKeyguardLocked()) return false;
            if (kind == 1 && i.getComponent() == null) { ResolveInfo one = c.getPackageManager().resolveActivity(i, android.content.pm.PackageManager.MATCH_DEFAULT_ONLY); to = one == null || one.activityInfo == null ? null : one.activityInfo.packageName; }
            if (to == null || to.equals(from) || to.equals("android") || to.contains("intentresolver")) return false;
            final Intent go = new Intent(i).setPackage(to); if (go.getComponent() == null && kind != 1) return false;
            if ((go.getFlags() & GRANTS) != 0) {
                Class<?> grants = Class.forName("com.android.server.uri.UriGrantsManagerInternal", false, PixelKit.loader()); Object service = Class.forName("com.android.server.LocalServices", false, PixelKit.loader()).getMethod("getService", Class.class).invoke(null, grants);
                Object needed = Xp.callMethod(service, "checkGrantUriPermissionFromIntent", go, uid, to, 0); if (needed != null) for (Method m : grants.getMethods()) if (m.getName().equals("grantUriPermissionUncheckedFromIntent") && m.getParameterTypes().length == 2) m.invoke(service, needed, null);
                go.setFlags(go.getFlags() & ~GRANTS);
            }
            c.sendBroadcastAsUser(new Intent(OPEN).setPackage(UI).addFlags(Intent.FLAG_RECEIVER_FOREGROUND).putExtra("open", go), UserHandle.getUserHandleForUid(0));
            return true;
        } finally { Binder.restoreCallingIdentity(me); }
    }

    private static WeakReference<Object> sController = new WeakReference<Object>(null); private static ClassLoader sLoader;
    static void early(ClassLoader cl) {
        sLoader = cl;
        try {
            if (Xp.hookAllConstructors(Class.forName(CONTROLLER, false, cl), new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { sController = new WeakReference<Object>(p.thisObject); } }).isEmpty()) throw new NoSuchMethodException(CONTROLLER);
            show(Intent.class); show(ActivityManager.RunningTaskInfo.class);
        } catch (Throwable t) { Health.problem("PixelBubbles", "Start", String.valueOf(t)); }
    }
    static void ui(final Context c) {
        new Handler(Looper.getMainLooper()).postDelayed(new Guarded() { @Override void go() {
            IntentFilter f = new IntentFilter(OPEN); f.addAction(NOW); f.addAction(PixelDesk.OPEN); f.addAction(PixelExtra.SHOW); f.addAction(PixelCrop.SHOW);
            BroadcastReceiver r = new BroadcastReceiver() { @Override public void onReceive(Context x, final Intent i) { new Guarded() { @Override void go() throws Throwable { if (PixelDesk.OPEN.equals(i.getAction())) PixelDesk.open();
                else if (PixelExtra.SHOW.equals(i.getAction())) PixelExtra.panel(); else if (PixelCrop.SHOW.equals(i.getAction())) PixelCrop.open(i.getExtras()); else if (OPEN.equals(i.getAction())) open((Intent) i.getParcelableExtra("open")); else now(); } }.run(); } };
            Xp.callMethod(c, "registerReceiver", r, f, GUARD, new Handler(Looper.getMainLooper()), 2);
            if (sController.get() == null) Health.problem("PixelBubbles", "Bubbles", "Android's bubbles weren't found"); else { Health.solved("PixelBubbles", "Bubbles"); PixelDesk.tidy(c); }
        } }, 3000);
    }
    static Object controller() { return sController.get(); }
    private static Method show(Class<?> first) throws Throwable {
        for (Method m : Class.forName(CONTROLLER, false, sLoader).getDeclaredMethods()) if (m.getName().equals("expandStackAndSelectBubble") && m.getParameterTypes().length >= 3 && m.getParameterTypes()[0] == first) { m.setAccessible(true); return m; }
        throw new NoSuchMethodException("expandStackAndSelectBubble " + first.getSimpleName());
    }
    private static void bubble(final Object what, final Intent instead) throws Throwable {
        final Object c = sController.get(); final Method m = show(what instanceof Intent ? Intent.class : ActivityManager.RunningTaskInfo.class); final Object entry = Class.forName(ENTRY, false, sLoader).getMethod("valueOf", String.class).invoke(null, "APP_HANDLE_MENU");
        if (c == null) { if (instead != null) PixelKit.sContext.startActivity(instead.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); throw new IllegalStateException("The bubbles weren't found"); }
        ((Executor) Xp.getObjectField(c, "mMainExecutor")).execute(new Guarded() { @Override void go() throws Throwable {
            try { if (what instanceof Intent) m.invoke(c, what, android.os.Process.myUserHandle(), entry, null); else m.invoke(c, what, null, entry); Health.solved("PixelBubbles", "Open"); }
            catch (Throwable t) { Health.problem("PixelBubbles", "Open", String.valueOf(t.getCause() == null ? t : t.getCause())); if (instead != null) PixelKit.sContext.startActivity(instead.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        } });
    }
    private static void open(Intent i) throws Throwable { if (i != null) bubble(i, i); }
    private static void now() throws Throwable {
        List<?> tasks = ((ActivityManager) PixelKit.sContext.getSystemService(Context.ACTIVITY_SERVICE)).getRunningTasks(1); if (tasks.isEmpty()) return;
        ActivityManager.RunningTaskInfo t = (ActivityManager.RunningTaskInfo) tasks.get(0); if (!Integer.valueOf(1).equals(Xp.callMethod(t, "getActivityType"))) return; bubble(t, null);
    }
}
