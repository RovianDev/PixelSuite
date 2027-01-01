package io.github.pixelsuite;

import android.appwidget.AppWidgetHostView;
import android.appwidget.AppWidgetProviderInfo;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.ApplicationInfo;
import android.content.res.Configuration;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.widget.RemoteViews;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

final class WidgetKeep {
    private WidgetKeep() {}
    static final String KEY = PixelKit.PREFIX + "widgets_fresh"; private static final String ID = PixelKit.HEALTH + "widgets_fresh", SERVICE = "com.android.server.appwidget.AppWidgetServiceImpl", ASK = "android.appwidget.action.APPWIDGET_UPDATE";
    private static final class Job { String app; final Map<ComponentName, int[]> widgets = new LinkedHashMap<ComponentName, int[]>(); Set<Integer> before = new HashSet<Integer>(); boolean fresh; }

    private static Handler sWork; private static Context sContext; private static int sNight; private static boolean sWhileOff; private static List<Job> sJobs = new ArrayList<Job>(); private static long sBegan, sCheckedAt; private static final Map<Integer, Long> sDrawn = new HashMap<Integer, Long>();
    private static boolean on() { return PixelKit.value(KEY) != 0; }
    static void install(PixelKit.Kit k) throws Throwable {
        k.field(SERVICE, "mWidgets"); k.field(SERVICE, "mLock");
        k.before(SERVICE, "updateAppWidgetIds", 4, new PixelKit.Call() { @Override public void run(Xp.Param p) { if (!(p.args[1] instanceof int[]) || p.args[2] == null) return; long now = SystemClock.uptimeMillis(); synchronized (sDrawn) { for (int id : (int[]) p.args[1]) sDrawn.put(id, now); } } });
    }
    static synchronized void start(Context c) {
        if (sWork != null) return; sContext = c; HandlerThread t = new HandlerThread("PixelSuiteWidgets"); t.start(); sWork = new Handler(t.getLooper());
        sWork.post(new Guarded() { @Override void go() throws Throwable {
            sNight = night(); IntentFilter f = new IntentFilter(Intent.ACTION_CONFIGURATION_CHANGED); f.addAction(Intent.ACTION_SCREEN_ON); f.addAction(Intent.ACTION_USER_UNLOCKED);
            sContext.registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) {
                try {
                    if (Intent.ACTION_USER_UNLOCKED.equals(i.getAction())) { soon(); return; }
                    if (Intent.ACTION_SCREEN_ON.equals(i.getAction())) { if (sWhileOff) { sWhileOff = false; if (on()) sWork.postDelayed(new Runnable() { @Override public void run() { begin("screen on"); } }, 400); } else if (SystemClock.elapsedRealtime() - sCheckedAt > 300000L) check("screen on"); return; }
                    int now = night(); if (now == sNight) return; sNight = now; if (on()) begin(now == Configuration.UI_MODE_NIGHT_YES ? "dark" : "light");
                } catch (Throwable e) { broken(e); }
            } }, f, null, sWork); soon();
        } });
    }
    static final Runnable CHANGED = new Runnable() { @Override public void run() { if (sWork != null) sWork.postDelayed(new Runnable() { @Override public void run() { check("turned on"); } }, 500); } };
    private static void broken(Throwable t) { Health.problem(ID, "Light and dark", "Widgets may keep the old look after dark mode changes: " + t); }
    private static Object activities() throws Exception { return Class.forName("android.app.ActivityManager").getMethod("getService").invoke(null); }
    private static int night() { Configuration c = null; try { Object am = activities(); c = (Configuration) am.getClass().getMethod("getConfiguration").invoke(am); } catch (Throwable t) { Health.caught(t); } return (c != null ? c : sContext.getResources().getConfiguration()).uiMode & Configuration.UI_MODE_NIGHT_MASK; }
    private interface Each { void widget(ComponentName app, int uid, int id, boolean empty); }
    private static int each(Each e) throws Throwable {
        Object service = Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "appwidget"); if (service == null) throw new IllegalStateException("no widget service"); int all = 0;
        synchronized (Xp.getObjectField(service, "mLock")) { for (Object w : new ArrayList<Object>((Collection<?>) Xp.getObjectField(service, "mWidgets"))) {
            Object provider = Xp.getObjectField(w, "provider"), host = Xp.getObjectField(w, "host"); if (provider == null || host == null || Xp.getBooleanField(provider, "zombie") || Xp.getBooleanField(host, "zombie")) continue; Object id = Xp.getObjectField(provider, "id"); int uid = (Integer) Xp.getObjectField(id, "uid"); if (uid / 100000 != 0) continue;
            all++; e.widget((ComponentName) Xp.getObjectField(id, "componentName"), uid, (Integer) Xp.getObjectField(w, "appWidgetId"), Xp.getObjectField(w, "views") == null);
        } } return all;
    }
    private static int[] ids(List<Integer> l) { int[] a = new int[l.size()]; for (int i = 0; i < a.length; i++) a[i] = l.get(i); return a; }

    private static void begin(String why) {
        for (Runnable r : new Runnable[]{ASKING, DECIDING, RESULT}) sWork.removeCallbacks(r); sBegan = SystemClock.uptimeMillis(); sJobs = new ArrayList<Job>(); PowerManager pm = (PowerManager) sContext.getSystemService(Context.POWER_SERVICE); if (pm != null && !pm.isInteractive()) sWhileOff = true;
        try {
            final LinkedHashMap<ComponentName, ArrayList<Integer>> ids = new LinkedHashMap<ComponentName, ArrayList<Integer>>(); int all = each(new Each() { @Override public void widget(ComponentName app, int uid, int id, boolean empty) { ArrayList<Integer> l = ids.get(app); if (l == null) ids.put(app, l = new ArrayList<Integer>()); l.add(id); } });
            LinkedHashMap<String, Job> jobs = new LinkedHashMap<String, Job>(); for (Map.Entry<ComponentName, ArrayList<Integer>> e : ids.entrySet()) { String app = e.getKey().getPackageName(); Job j = jobs.get(app); if (j == null) { jobs.put(app, j = new Job()); j.app = app; j.before = running(app); } j.widgets.put(e.getKey(), ids(e.getValue())); }
            sJobs = new ArrayList<Job>(jobs.values()); Health.solved(ID, "Light and dark");
        } catch (Throwable t) { broken(t); return; }
        if (sJobs.isEmpty()) return; sWork.postDelayed(ASKING, 150); sWork.postDelayed(DECIDING, 1300); sWork.postDelayed(ASKING, 2500); sWork.postDelayed(ASKING, 6000); sWork.postDelayed(RESULT, 12000);
    }
    private static final Runnable ASKING = new Runnable() { @Override public void run() { for (Job j : sJobs) ask(j); } };
    private static final Runnable DECIDING = new Runnable() { @Override public void run() {
        for (Job j : sJobs) try {
            if (j.before.isEmpty()) continue; boolean same = false; for (Integer pid : running(j.app)) if (j.before.contains(pid)) same = true; if (!same || state(j.app) < 7 || !yours(j.app)) continue;
            restart(j.app); j.fresh = true; Thread.sleep(80); ask(j);
        } catch (Throwable t) { Health.trace(ID, j.app + ": " + t); }
    } };
    private static final Runnable RESULT = new Runnable() { @Override public void run() {
        int drew = 0; StringBuilder done = new StringBuilder(), not = new StringBuilder();
        for (Job j : sJobs) { long at = 0; synchronized (sDrawn) { for (int[] ids : j.widgets.values()) for (int id : ids) { Long d = sDrawn.get(id); if (d != null && d > at) at = d; } } if (at >= sBegan) { drew++; done.append(' ').append(j.app).append(j.fresh ? " (fresh) " : " ").append(at - sBegan).append(" ms,"); } else not.append(' ').append(j.app); }
        if (drew == 0 && !sJobs.isEmpty()) Health.problem(ID, "Redraw", "No app drew its widgets again after dark mode changed:" + not); else Health.solved(ID, "Redraw");
    } };
    private static void ask(Job j) { for (Map.Entry<ComponentName, int[]> e : j.widgets.entrySet()) ask(e.getKey(), e.getValue()); }
    private static void ask(ComponentName app, int[] ids) { try { Context.class.getMethod("sendBroadcastAsUser", Intent.class, android.os.UserHandle.class).invoke(sContext, new Intent(ASK).setComponent(app).putExtra("appWidgetIds", ids).addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES | Intent.FLAG_RECEIVER_FOREGROUND), android.os.Process.myUserHandle()); } catch (Throwable t) { Health.problem(ID, "Asking", "A widget's app couldn't be asked to draw again: " + t); } }
    private static boolean yours(String app) { if (app.startsWith("com.google.") || app.equals("com.android.chrome") || app.equals("io.github.roviandev.pixelsuite")) return false; try { return (sContext.getPackageManager().getApplicationInfo(app, 0).flags & (ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP | ApplicationInfo.FLAG_PERSISTENT)) == 0; } catch (Throwable gone) { return false; } }
    private static Set<Integer> running(String app) { Set<Integer> out = new HashSet<Integer>(); try { int uid = sContext.getPackageManager().getApplicationInfo(app, 0).uid; List<android.app.ActivityManager.RunningAppProcessInfo> l = ((android.app.ActivityManager) sContext.getSystemService(Context.ACTIVITY_SERVICE)).getRunningAppProcesses(); if (l != null) for (android.app.ActivityManager.RunningAppProcessInfo i : l) if (i.uid == uid && i.pid > 0) out.add(i.pid); } catch (Throwable gone) { return out; } return out; }
    private static int state(String app) { try { int uid = sContext.getPackageManager().getApplicationInfo(app, 0).uid; Object am = activities(); for (Method m : am.getClass().getMethods()) if (m.getName().equals("getUidProcessState") && m.getParameterTypes().length == 2) return (Integer) m.invoke(am, uid, "android"); } catch (Throwable t) { Health.caught(t); } return -1; }

    private static void restart(String app) throws Exception { Object am = activities(); for (String name : new String[]{"stopAppForUser", "killBackgroundProcesses"}) for (Method m : am.getClass().getMethods()) { Class<?>[] t = m.getParameterTypes(); if (m.getName().equals(name) && t.length == 2 && t[0] == String.class) { m.invoke(am, app, 0); return; } } }

    private static final Map<ComponentName, int[]> sAsked = new HashMap<ComponentName, int[]>(); private static final Map<ComponentName, Long> sAskedAt = new HashMap<ComponentName, Long>();
    private static void soon() { for (long at : new long[]{15000, 35000, 75000, 180000, 420000}) sWork.postDelayed(new Runnable() { @Override public void run() { check("start"); } }, at); }
    private static void check(String why) {
        sCheckedAt = SystemClock.elapsedRealtime(); if (!on()) return;
        try {
            final LinkedHashMap<ComponentName, ArrayList<Integer>> none = new LinkedHashMap<ComponentName, ArrayList<Integer>>(); each(new Each() { @Override public void widget(ComponentName app, int uid, int id, boolean empty) { if (!empty) return; ArrayList<Integer> l = none.get(app); if (l == null) none.put(app, l = new ArrayList<Integer>()); l.add(id); } });
            sAsked.keySet().retainAll(none.keySet()); long now = SystemClock.elapsedRealtime();
            for (Map.Entry<ComponentName, ArrayList<Integer>> e : none.entrySet()) { int[] times = sAsked.get(e.getKey()); if (times == null) sAsked.put(e.getKey(), times = new int[1]); Long at = sAskedAt.get(e.getKey()); if (times[0] >= 5 && at != null && now - at < 3600000L || at != null && now - at < 9000L) continue; times[0]++; sAskedAt.put(e.getKey(), now); ask(e.getKey(), ids(e.getValue())); Health.trace(ID, why + ": " + e.getKey().getPackageName() + " had nothing for " + e.getValue().size() + " widgets, asked again (" + times[0] + ")"); }
            Health.solved(ID, "Empty widgets");
        } catch (Throwable t) { Health.problem(ID, "Empty widgets", "Empty widgets aren't asked again: " + t); }
    }

    private static final Map<AppWidgetHostView, Boolean> sFull = new WeakHashMap<AppWidgetHostView, Boolean>(); private static Handler sReader;
    private static boolean on(Context c) { try { return Settings.Secure.getInt(c.getContentResolver(), KEY, 0) == 1; } catch (Throwable t) { return false; } }
    static void hosts() {
        try {
            int n = Xp.hookAllMethods(AppWidgetHostView.class, "updateAppWidget", new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) {
                    if (p.args[0] != null || Looper.myLooper() != Looper.getMainLooper()) return; final AppWidgetHostView v = (AppWidgetHostView) p.thisObject; if (!sFull.containsKey(v) || v.getChildCount() == 0 || !on(v.getContext())) return;
                    p.setResult(null); try { Xp.callMethod(v.getChildAt(0), "setTagInternal", android.R.id.widget_frame, -1); } catch (Throwable t) { Health.caught(t); }
                }
                @Override protected void afterHookedMethod(Xp.Param p) { if (p.args[0] != null) sFull.put((AppWidgetHostView) p.thisObject, true); }
            }).size();
            n += Xp.hookAllMethods(AppWidgetHostView.class, "setAppWidget", new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { final AppWidgetHostView v = (AppWidgetHostView) p.thisObject; v.postDelayed(new Runnable() { @Override public void run() { look(v, 0); } }, 9000); } }).size();
            if (n < 2) throw new NoSuchMethodException("updateAppWidget"); Health.solved(ID, "Content");
        } catch (Throwable t) { Health.problem(ID, "Content", "Widgets may turn empty while their app is updated: " + t); }
    }
    private static String app(AppWidgetHostView v) { AppWidgetProviderInfo i = v.getAppWidgetInfo(); return i == null || i.provider == null ? "?" : i.provider.getPackageName(); }
    private static boolean empty(AppWidgetHostView v) { try { Object mode = Xp.getObjectField(v, "mViewMode"); if (mode instanceof Integer && (Integer) mode == 3) return true; } catch (Throwable t) { Health.caught(t); } return v.getChildCount() == 0; }

    private static void look(final AppWidgetHostView v, final int times) {
        if (!v.isAttachedToWindow() || !on(v.getContext())) return; if (!empty(v)) { Health.solved(ID, "Filled"); return; }
        if (sReader == null) { HandlerThread t = new HandlerThread("PixelSuiteWidgetRead"); t.start(); sReader = new Handler(t.getLooper()); } final Context c = v.getContext().getApplicationContext(); final int id = v.getAppWidgetId();
        sReader.post(new Guarded() { @Override void go() throws Throwable {
            Object binder = Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "appwidget"), service = Class.forName("com.android.internal.appwidget.IAppWidgetService$Stub").getMethod("asInterface", android.os.IBinder.class).invoke(null, binder); final RemoteViews stored = (RemoteViews) service.getClass().getMethod("getAppWidgetViews", String.class, int.class).invoke(service, c.getPackageName(), id);
            v.post(new Runnable() { @Override public void run() { if (stored == null) { if (times < 4) v.postDelayed(new Runnable() { @Override public void run() { look(v, times + 1); } }, 30000); return; } if (!empty(v)) return; try { v.updateAppWidget(stored); if (!empty(v)) Health.solved(ID, "Filled"); else if (times < 4) v.postDelayed(new Runnable() { @Override public void run() { look(v, times + 1); } }, 8000);   else Health.problem(ID, "Filled", "The widget of " + app(v) + " is empty although Android has its content"); } catch (Throwable t) { Health.problem(ID, "Filled", "The widget of " + app(v) + " couldn't be filled: " + t); } } });
        } });
    }
}
