package io.github.pixelsuite;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.IntentSender;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;

final class FeedLinks {
    private FeedLinks() {}
    static final String SHARES = "com.android.intentresolver", BACK = "io.github.roviandev.pixelsuite.FEED_BACK", LOOK = "io.github.roviandev.pixelsuite.FEED_LOOK", START = "io.github.roviandev.pixelsuite.FEED_START", WAITS = "io.github.roviandev.pixelsuite.FEED_WAITS", OPEN = "pixelsuite_google_feed_lock_open"; private static final String UI = "com.android.systemui";
    private static final ThreadLocal<Boolean> INSIDE = new ThreadLocal<Boolean>(); private static final ThreadLocal<Object[]> SEEN = new ThreadLocal<Object[]>(); private static int sNext = 7360; private static long sLast; private static String sLastPkg; private static long sTapped; private static String sTappedWhat;

    static void install(ClassLoader cl) {
        FeedCards.install(cl); look();
        try {
            int n = 0; Xp.Callback starts = new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
                if (p.args == null || p.args.length == 0 || p.args[0] == null || Boolean.TRUE.equals(INSIDE.get())) return; Context c = context(p.thisObject); if (c == null || !waiting(c)) return;
                Object first = p.args[0]; if (first instanceof Intent[]) first = ((Intent[]) first).length == 0 ? null : ((Intent[]) first)[((Intent[]) first).length - 1];
                Object[] seen = SEEN.get(); long at = SystemClock.uptimeMillis(); int how = first instanceof Intent ? ((Intent) first).getFlags() : 0; if (seen != null && seen[0] == first && (Integer) seen[1] == how && at - (Long) seen[2] < 40) return; SEEN.set(new Object[]{first, how, at});
                if (first instanceof Intent && give(c, (Intent) first, null, null) || first instanceof IntentSender && give(c, null, null, (IntentSender) first)) p.setResult(null);
            } };
            Class<?> impl = Xp.findClass("android.app.ContextImpl", cl); for (String name : new String[]{"startActivity", "startActivityAsUser", "startActivities", "startActivitiesAsUser", "startIntentSender"}) n += Xp.hookAllMethods(impl, name, starts).size();
            n += Xp.hookAllMethods(PendingIntent.class, "sendAndReturnResult", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
                if (Boolean.TRUE.equals(INSIDE.get())) return; Context c = context(null); if (c == null || !waiting(c)) return; PendingIntent pi = (PendingIntent) p.thisObject;
                try { if (Boolean.TRUE.equals(PendingIntent.class.getMethod("isActivity").invoke(pi)) && give(c, null, pi, null)) p.setResult(0); } catch (Throwable t) { Health.problem("SideFeed", "Links", "Couldn't hand a story to the lock screen: " + t); }
            } }).size(); if (n < 6) throw new NoSuchMethodException("only " + n + " ways to open something"); Health.solved("SideFeed", "Links");
        } catch (Throwable t) { Health.problem("SideFeed", "Links", "Stories may not open from the lock screen: " + t); }
    }

    private static void look() {
        try {
            final Class<?> root = Class.forName("android.view.ViewRootImpl"); final java.lang.reflect.Field attrs = root.getDeclaredField("mWindowAttributes"); attrs.setAccessible(true);
            if (Xp.hookAllMethods(root, "relayoutWindow", new Xp.Callback() {
                private java.lang.ref.WeakReference<Object> of = new java.lang.ref.WeakReference<Object>(null); private int said = -1;
                @Override protected void afterHookedMethod(Xp.Param p) {
                    try {
                        android.view.WindowManager.LayoutParams lp = (android.view.WindowManager.LayoutParams) attrs.get(p.thisObject); if (lp == null || !UI.equals(lp.packageName)) return;
                        int light = (((Number) Xp.getObjectField(Xp.getObjectField(lp, "insetsFlags"), "appearance")).intValue() & 8) != 0 ? 1 : 0; if (light == said && of.get() == p.thisObject) return; said = light; of = new java.lang.ref.WeakReference<Object>(p.thisObject);
                        Context c = context(null); if (c == null) { said = -1; return; } sFeed = new java.lang.ref.WeakReference<Object>(p.thisObject); back(c); sendAsMe(c, new Intent(LOOK).setPackage(UI).addFlags(Intent.FLAG_RECEIVER_FOREGROUND).putExtra("light", light == 1));
                    } catch (Throwable t) { Health.problem("SideFeed", "Colors", "The feed's own colors can't be read: " + t); }
                }
            }).isEmpty()) throw new NoSuchMethodException("relayoutWindow");
        } catch (Throwable t) { Health.problem("SideFeed", "Colors", "The feed's own colors can't be read: " + t); }
    }

    private static java.lang.ref.WeakReference<Object> sFeed = new java.lang.ref.WeakReference<Object>(null); private static boolean sBack;
    static Object feed() { return sFeed.get(); }
    private static void back(Context c) {
        if (sBack) return; sBack = true; FeedCards.listen(c);
        Xp.callMethod(c.getApplicationContext(), "registerReceiver", new android.content.BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) {
            boolean done = false; Object feed = sFeed.get();
            if (feed != null) try {
                Object all = Class.forName("android.view.WindowManagerGlobal").getMethod("getInstance").invoke(null), mine = ((android.view.WindowManager.LayoutParams) Xp.getObjectField(feed, "mWindowAttributes")).token, main = Xp.getObjectField(feed, "mView"); java.util.List<?> views, params; synchronized (Xp.getObjectField(all, "mLock")) { views = new java.util.ArrayList<Object>((java.util.List<?>) Xp.getObjectField(all, "mViews")); params = new java.util.ArrayList<Object>((java.util.List<?>) Xp.getObjectField(all, "mParams")); }
                for (int n = views.size() - 1; n >= 0 && !done; n--) {
                    android.view.View v = (android.view.View) views.get(n); if (v == main || mine == null || ((android.view.WindowManager.LayoutParams) params.get(n)).token != mine || v.getVisibility() != android.view.View.VISIBLE || !v.isAttachedToWindow()) continue;
                    Object root = Xp.callMethod(v, "getViewRootImpl"), d = root == null ? null : Xp.callMethod(root, "getOnBackInvokedDispatcher"), top = d == null ? null : Xp.callMethod(d, "getTopCallback"); if (top != null) { Xp.callMethod(top, "onBackInvoked"); done = true; break; }
                    long at = SystemClock.uptimeMillis(); boolean a = v.dispatchKeyEvent(new android.view.KeyEvent(at, at, android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.KEYCODE_BACK, 0)), b = v.dispatchKeyEvent(new android.view.KeyEvent(at, at + 1, android.view.KeyEvent.ACTION_UP, android.view.KeyEvent.KEYCODE_BACK, 0)); done = a || b;
                }
            } catch (Throwable t) { Health.problem("SideFeed", "Back", "Back closes the whole feed instead of its menu: " + t); }
            if (isOrderedBroadcast()) setResultCode(done ? 1 : 0);
        } }, new android.content.IntentFilter(BACK), FeedHome.GUARD, null, 2);
    }
    private static Context context(Object from) { if (from instanceof Context) return (Context) from; try { return (Context) Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null); } catch (Throwable t) { return null; } }
    static boolean waiting(Context c) { try { return Settings.Secure.getInt(c.getContentResolver(), OPEN, 0) == 1 && ((android.app.KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE)).isKeyguardLocked(); } catch (Throwable t) { return false; } }
    private static boolean give(Context c, Intent intent, PendingIntent pending, IntentSender sender) {
        INSIDE.set(true);
        try {
            String pkg = pending != null ? pending.getCreatorPackage() : sender != null ? sender.getCreatorPackage() : null; boolean web = false; Intent look = intent;
            if (look == null && pending != null) try { look = (Intent) PendingIntent.class.getMethod("getIntent").invoke(pending); } catch (Throwable hidden) { }
            if (look != null) {
                String scheme = look.getData() == null ? null : look.getData().getScheme(); web = scheme != null && scheme.startsWith("http");
                if (look.getComponent() != null) pkg = look.getComponent().getPackageName(); else if (look.getPackage() != null) pkg = look.getPackage(); else { android.content.pm.ResolveInfo r = c.getPackageManager().resolveActivity(look, 0); if (r != null && r.activityInfo != null) pkg = r.activityInfo.packageName;

                    if (web && (SHARES.equals(pkg) || "android".equals(pkg))) { String to = whose(c, look); if (to != null) { pkg = to; if (intent != null) intent.setPackage(to); Health.solved("SideFeed", "Links of an app"); } else Health.problem("SideFeed", "Links of an app", "Stories that an app can open too ask you to unlock first"); } }
            }

            if (look != null && (look.getFlags() & 0x400) != 0 && (pkg == null || "android".equals(pkg) || browser(c, pkg))) return false;

            boolean ask = !SideFeed.links(c) || SideFeed.GOOGLE.equals(pkg) && look != null && !web; for (String always : WidgetPanel.LOCK_ALWAYS_ASK) if (always.equals(pkg)) ask = true; if (SHARES.equals(pkg) || look != null && Intent.ACTION_CHOOSER.equals(look.getAction())) ask = true;
            if (!ask) { String what = look == null ? String.valueOf(pkg) : look.getDataString() + "/" + pkg + "/" + (look.getFlags() & 0x400); long at = SystemClock.uptimeMillis(); if (at - sTapped < 900 && what.equals(sTappedWhat)) return true; sTapped = at; sTappedWhat = what; return false; }
            if (intent != null) pending = PendingIntent.getActivity(c, sNext = sNext >= 7379 ? 7360 : sNext + 1, new Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_CANCEL_CURRENT);
            long now = SystemClock.uptimeMillis(); if (now - sLast < 700 && String.valueOf(pkg).equals(sLastPkg)) return true;
            Intent out = new Intent(START).setPackage(UI).addFlags(Intent.FLAG_RECEIVER_FOREGROUND).putExtra("pkg", pkg).putExtra("web", web); if (pending != null) out.putExtra("pending", pending); else out.putExtra("sender", sender);
            sendAsMe(c, out); sLast = now; sLastPkg = String.valueOf(pkg); return true;
        } catch (Throwable t) { Health.problem("SideFeed", "Links", "Couldn't hand a story to the lock screen: " + t); return false; } finally { INSIDE.remove(); }
    }

    private static String whose(Context c, Intent look) {
        String app = null; int apps = 0; for (android.content.pm.ResolveInfo r : c.getPackageManager().queryIntentActivities(look, 0x10000)) { String of = r.activityInfo == null ? null : r.activityInfo.packageName; if (of == null || of.equals(app) || of.equals(SideFeed.GOOGLE) || browser(c, of)) continue; app = of; apps++; }
        if (apps == 1) return app; android.content.pm.ResolveInfo web = c.getPackageManager().resolveActivity(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.example.com")).addCategory(Intent.CATEGORY_BROWSABLE), 0x10000);
        String of = web == null || web.activityInfo == null ? null : web.activityInfo.packageName; return of == null || SHARES.equals(of) || "android".equals(of) ? null : of;
    }
    private static boolean browser(Context c, String pkg) {
        for (android.content.pm.ResolveInfo r : c.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_VIEW, android.net.Uri.parse("http:")).addCategory(Intent.CATEGORY_BROWSABLE), 0x20000)) if (r.activityInfo != null && pkg.equals(r.activityInfo.packageName)) return true;
        return false;
    }

    static void sendAsMe(Context c, Intent out) {
        try {
            Class<?> k = Class.forName("android.app.BroadcastOptions"); Object o = k.getMethod("makeBasic").invoke(null); k.getMethod("setShareIdentityEnabled", boolean.class).invoke(o, true);
            Context.class.getMethod("sendBroadcast", Intent.class, String.class, Bundle.class).invoke(c, out, null, (Bundle) k.getMethod("toBundle").invoke(o));
        } catch (Throwable t) { Health.problem("SideFeed", "Messages", String.valueOf(t)); }
    }
}
