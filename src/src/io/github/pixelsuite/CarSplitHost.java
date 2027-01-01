package io.github.pixelsuite;

import android.app.ActivityOptions;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Rect;
import android.os.Binder;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Parcel;
import android.provider.Settings;
import android.util.Log;
import android.util.SparseArray;
import android.view.SurfaceControl;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

final class CarSplitHost {
    private CarSplitHost() {}
    static final int OPEN = 20, PLACE = 21, STATE = 22, AGAIN = 23, CLOSE = 24, FITS = 25, ADD = 26, BRING = 27, TAPPED = 28, DISCARD = 29, GONE = 1; private static final int BESIDE = 6;
    private static final String TAG = "CarSplitHost", HEALTH = AutoPairs.HEALTH;
    private static final class Pane { String app = ""; IBinder cookie; final ArrayList<Object> tasks = new ArrayList<Object>(); final Rect at = new Rect(); boolean asked;   float sx = 1, sy = 1; Object top() { return tasks.isEmpty() ? null : tasks.get(tasks.size() - 1); } }
    private static final class Split { int display; IBinder who; float round; final Pane[] panes = {new Pane(), new Pane()}; }
    private static final SparseArray<Split> sSplits = new SparseArray<Split>(); private static volatile boolean sAny; private static Object sWindows, sLock, sAtm; private static Handler sWork; private static Context sContext;

    static void start(final Context c, final ClassLoader cl) {
        sContext = c;
        try {
            HandlerThread t = new HandlerThread(TAG); t.start(); sWork = new Handler(t.getLooper()); String wm = "com.android.server.wm."; Class<?> area = Class.forName(wm + "TaskDisplayArea", false, cl), screen = Class.forName(wm + "DisplayContent", false, cl), task = Class.forName(wm + "Task", false, cl), starter = Class.forName(wm + "ActivityStarter", false, cl);
            Xp.Callback beside = new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { if (sAny && Boolean.FALSE.equals(p.getResult()) && Integer.valueOf(BESIDE).equals(p.args[0]) && split(p.thisObject) != null) p.setResult(true); } };
            int n = Xp.hookAllMethods(area, "isValidWindowingMode", beside).size(), m = Xp.hookAllMethods(screen, "isWindowingModeSupported", beside).size();
            int k = Xp.hookAllMethods(task, "removeImmediately", new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { if (sAny) gone(p.thisObject); } }).size();
            int b = Xp.hookAllMethods(task, "moveTaskToBack", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { if (!sAny) return; final Object it = root(p.args.length > 0 && task.isInstance(p.args[0]) ? p.args[0] : p.thisObject); if (whose(it) != null) { p.setResult(false); sWork.post(() -> remove(it)); } } }).size();
            int s = Xp.hookAllMethods(starter, "startActivityInner", new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { if (sAny) try { adopt(p.thisObject); } catch (Throwable x) { Health.problem(HEALTH, "Half", "What an app opens covers both halves: " + x); } } }).size();
            if (n == 0 || m == 0 || k == 0 || s == 0) throw new IllegalStateException("windows changed (" + n + m + k + b + s + ")"); if (b == 0) Health.problem(HEALTH, "Back", "Back doesn't close one half"); else Health.solved(HEALTH, "Back");

            try {
                int w = Xp.hookAllMethods(task, "adjustForMinimalTaskDimensions", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { if (sAny) try { if (split(p.thisObject) != null) p.setResult(null); } catch (Throwable x) { Health.problem(HEALTH, "Width", "An app can be wider than its half of your car's screen: " + x); } } }).size();
                Xp.deoptimizeAll(task, "resolveOverrideConfiguration"); if (w == 0) throw new NoSuchMethodException("adjustForMinimalTaskDimensions"); Health.solved(HEALTH, "Width");
            } catch (Throwable x) { Health.problem(HEALTH, "Width", "An app can be wider than its half of your car's screen: " + x); }
            try { if (Xp.hookAllMethods(Class.forName(wm + "Transition", false, cl), "finishTransition", new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { if (sAny) for (long wait : new long[]{0, 60, 400}) sWork.postDelayed(CarSplitHost::again, wait); } }).isEmpty()) throw new NoSuchMethodException("finishTransition"); Health.solved(HEALTH, "Sharp"); }
            catch (Throwable x) { Health.problem(HEALTH, "Sharp", "YouTube can be too small for its half of your car's screen: " + x); }

            try {
                String audio = "com.android.server.audio."; Class<?> asks = Class.forName(audio + "FocusRequester", false, cl);
                int f = Xp.hookAllMethods(asks, "handleFocusLossFromGain", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { if (sAny && p.args.length > 1 && p.args[1] != null) try { if (together(String.valueOf(Xp.getObjectField(p.thisObject, "mPackageName")), String.valueOf(Xp.getObjectField(p.args[1], "mPackageName")))) { p.setResult(false); Health.solved(HEALTH, "Both play"); } } catch (Throwable x) { Health.problem(HEALTH, "Both play", "Two videos side by side in your car don't play at the same time: " + x); } } }).size();
                Class<?> stack = Class.forName(audio + "MediaFocusControl", false, cl); Xp.deoptimizeAll(stack, "propagateFocusLossFromGain_syncAf"); Xp.deoptimizeAll(stack, "requestAudioFocus"); if (f == 0) throw new NoSuchMethodException("handleFocusLossFromGain");
            } catch (Throwable x) { Health.problem(HEALTH, "Both play", "Two videos side by side in your car don't play at the same time: " + x); }

            int l = Xp.hookAllMethods(Class.forName(wm + "WindowState", false, cl), "setForceHideNonSystemOverlayWindowIfNeeded", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { if (!Boolean.TRUE.equals(p.args[0])) return; try { Object who = Xp.callMethod(p.thisObject, "getOwningPackage"); if ((AutoPairs.SELF.equals(who) || AutoAny.CAR.equals(who)) && AutoBoth.car(Xp.callMethod(p.thisObject, "getDisplayContent"))) p.args[0] = false;   } catch (Throwable x) { Health.problem(HEALTH, "Locked", "The divider between two apps goes away while your phone is locked: " + x); } } }).size();
            if (l == 0) Health.problem(HEALTH, "Locked", "The divider between two apps goes away while your phone is locked: this Android changed"); else Health.solved(HEALTH, "Locked");
            c.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(AutoPairs.KEY), false, new android.database.ContentObserver(sWork) { @Override public void onChange(boolean self) { entries(); } }); sWork.postDelayed(CarSplitHost::entries, 21000);
            Health.placed();
        } catch (Throwable t) { Health.problem(HEALTH, "System", "Split screen in your car can't start: this Android changed: " + t); }
    }

    private static boolean together(String a, String b) {
        if (a.equals(b)) return false; boolean both = false; synchronized (sSplits) { for (int i = 0; i < sSplits.size() && !both; i++) { Split s = sSplits.valueAt(i); Pane x = s.panes[0], y = s.panes[1]; both = !x.tasks.isEmpty() && !y.tasks.isEmpty() && (x.app.equals(a) && y.app.equals(b) || x.app.equals(b) && y.app.equals(a)); } }
        return both && !music(a) && !music(b);
    }
    private static boolean music(String app) { try { return sContext.getPackageManager().getApplicationInfo(app, 0).category == android.content.pm.ApplicationInfo.CATEGORY_AUDIO; } catch (Throwable t) { return false; } }

    private static void entries() {
        try {
            List<AutoPairs.Pair> all = AutoPairs.read(sContext); PackageManager pm = sContext.getPackageManager();
            for (int i = 1; i <= AutoPairs.MOST; i++) { int want = AutoPairs.by(all, i) != null ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED : PackageManager.COMPONENT_ENABLED_STATE_DEFAULT; ComponentName c = AutoPairs.alias(i); if (pm.getComponentEnabledSetting(c) != want) pm.setComponentEnabledSetting(c, want, PackageManager.DONT_KILL_APP); }
            Health.solved(HEALTH, "Entries");
        } catch (Throwable t) { Health.problem(HEALTH, "Entries", "Your two-app shortcuts aren't in your car's app list: " + t); }
    }
    private static synchronized boolean discard(int id,String first,String second) {
        if (sContext==null || id<1 || id>AutoPairs.MOST) return false;
        ArrayList<AutoPairs.Pair> all=AutoPairs.read(sContext);
        AutoPairs.Pair p=AutoPairs.by(all,id);
        if (p==null || !p.a.equals(first) || !p.b.equals(second)) return false;
        android.content.ContentResolver cr=sContext.getContentResolver();
        ArrayList<String> order=AutoOrder.read(sContext,AutoOrder.MINE);
        java.util.List<String> pins=AutoPins.list(sContext);
        all.remove(p);
        if (!Settings.Secure.putString(cr,AutoPairs.KEY,all.isEmpty()?null:AutoPairs.join(all))) return false;
        if (order.remove(p.key())) Settings.Secure.putString(cr,AutoOrder.MINE,order.isEmpty()?null:AutoOrder.join(order));
        if (pins!=null && pins.remove(AutoPins.PHONE_APP+p.key())) Settings.Secure.putString(cr,AutoPins.KEY,pins.isEmpty()?"-":AutoOrder.join(pins));
        return true;
    }
    private static synchronized int add(String a, String b) {
        ArrayList<AutoPairs.Pair> all = AutoPairs.read(sContext); for (AutoPairs.Pair p : all) if (p.a.equals(a) && p.b.equals(b) || p.a.equals(b) && p.b.equals(a)) return p.id; AutoPairs.Pair p = new AutoPairs.Pair(); p.id = AutoPairs.free(all); if (p.id == 0 || a == null || b == null || a.isEmpty() || b.isEmpty()) return 0;
        p.a = a; p.b = b; all.add(p); Settings.Secure.putString(sContext.getContentResolver(), AutoPairs.KEY, AutoPairs.join(all));
        ArrayList<String> mine = AutoOrder.read(sContext, AutoOrder.MINE); int at = mine.indexOf(b); if (at < 0) at = mine.indexOf(a); if (at >= 0) { mine.remove(p.key()); mine.add(at, p.key()); Settings.Secure.putString(sContext.getContentResolver(), AutoOrder.MINE, AutoOrder.join(mine)); } return p.id;
    }

    static void on(Object windows, int what, Parcel in, Parcel out) throws Throwable {
        if (sWindows == null) { sWindows = windows; sLock = Xp.getObjectField(windows, "mGlobalLock"); sAtm = Xp.getObjectField(windows, "mAtmService"); }
        if (what == DISCARD) {
            boolean ok=discard(in.readInt(),in.readString(),in.readString());
            if(out!=null) out.writeInt(ok?1:0);
            return;
        }
        if (what == ADD) { int id = add(in.readString(), in.readString()); if (out != null) out.writeInt(id); return; }
        if (what == TAPPED) { sTapped = in.readString(); sTappedAt = android.os.SystemClock.uptimeMillis(); return; }
        final int display = in.readInt(); if (display <= 0) return; if (what == BRING) { String app = in.readString(); boolean tapped = app != null && app.equals(sTapped) && android.os.SystemClock.uptimeMillis() - sTappedAt < 8000; if (tapped) sTapped = null; boolean came = tapped ? comes(app, display) : bring(app, display, null, null); if (out != null) out.writeInt(came ? 1 : 0); return; }
        if (what == OPEN) {
            close(display); final Split s = new Split(); s.display = display; s.who = in.readStrongBinder(); s.round = in.readFloat(); allow();
            for (Pane p : s.panes) { p.app = in.readString(); p.at.set(in.readInt(), in.readInt(), in.readInt(), in.readInt()); } synchronized (sSplits) { sSplits.put(display, s); sAny = true; } listen();
            if (s.who != null) s.who.linkToDeath(() -> close(display, s), 0); for (Pane p : s.panes) launch(s, p); return;
        }
        Split s; synchronized (sSplits) { s = sSplits.get(display); }
        if (s == null) { if (what == STATE && out != null) { out.writeInt(0); out.writeInt(0); } return; }
        if (what == PLACE) { int[] v = new int[8]; for (int i = 0; i < 8; i++) v[i] = in.readInt(); synchronized (sSplits) { if (in.readInt() == 1) { Pane x = s.panes[0]; s.panes[0] = s.panes[1]; s.panes[1] = x; } for (int i = 0; i < 2; i++) s.panes[i].at.set(v[i * 4], v[i * 4 + 1], v[i * 4 + 2], v[i * 4 + 3]); } place(s); }
        else if (what == STATE && out != null) for (Pane p : s.panes) out.writeInt(state(s, p));
        else if (what == AGAIN) { Pane p = s.panes[in.readInt() == 0 ? 0 : 1]; if (p.tasks.isEmpty()) launch(s, p); }
        else if (what == CLOSE) close(display);
    }

    private static void allow() { try { int uid = sContext.getPackageManager().getPackageUid(AutoPairs.SELF, 0); Object ops = sContext.getSystemService(Context.APP_OPS_SERVICE); if ((Integer) Xp.callMethod(ops, "checkOpNoThrow", "android:system_alert_window", uid, AutoPairs.SELF) != 0) Xp.callMethod(ops, "setMode", "android:system_alert_window", uid, AutoPairs.SELF, 0); } catch (Throwable t) { Health.problem(HEALTH, "Divider", "The divider between two apps in your car doesn't show: " + t); } }

    private static void launch(Split s, Pane p) {
        if (bring(p.app, s.display, s, p)) return;
        try {
            Intent i = sContext.getPackageManager().getLaunchIntentForPackage(p.app); if (i == null) throw new IllegalStateException(p.app + " isn't there anymore"); i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK); p.cookie = new Binder(); p.asked = true;
            ActivityOptions o = ActivityOptions.makeBasic(); o.setLaunchDisplayId(s.display); o.setLaunchBounds(new Rect(p.at)); Xp.callMethod(o, "setLaunchWindowingMode", BESIDE); sharp(s, p); o.setLaunchBounds(bounds(p)); Xp.callMethod(o, "setLaunchCookie", p.cookie); sContext.startActivity(i, o.toBundle());
        } catch (Throwable t) { Health.problem(HEALTH, "Open", "An app didn't open in its half of your car's screen: " + t); p.asked = false; tell(s, p); }
    }
    private static Object root(Object task) { Object r = task == null ? null : Xp.callMethod(task, "getRootTask"); return r == null ? task : r; }
    private static Split split(Object where) { Object d = where; if (!d.getClass().getName().endsWith("DisplayContent")) d = Xp.callMethod(where, "getDisplayContent"); if (d == null) return null; int id = (Integer) Xp.callMethod(d, "getDisplayId"); synchronized (sSplits) { return sSplits.get(id); } }
    private static Pane whose(Object task) { synchronized (sSplits) { for (int i = 0; i < sSplits.size(); i++) for (Pane p : sSplits.valueAt(i).panes) if (p.tasks.contains(task)) return p; } return null; }

    private static void adopt(Object starter) {
        Object a = Xp.getObjectField(starter, "mStartActivity"); if (a == null) return; Object t = Xp.callMethod(a, "getTask"); if (t == null) return; final Split s = split(t); if (s == null) return; final Object it = root(t); if (whose(it) != null || AutoPairs.SELF.equals(Xp.getObjectField(a, "packageName"))) return;
        Object cookie = Xp.getObjectField(a, "mLaunchCookie"), from = Xp.getObjectField(starter, "mSourceRecord"), source = from == null ? null : Xp.callMethod(from, "getTask"); Pane home = null;
        for (Pane p : s.panes) if (cookie != null && cookie == p.cookie) home = p; if (home == null && source != null) home = whose(root(source)); String app = String.valueOf(Xp.getObjectField(a, "packageName")); if (home == null) for (Pane p : s.panes) if (p.app.equals(app)) home = p; if (home == null) home = s.panes[1].tasks.isEmpty() ? s.panes[0] : s.panes[1];
        synchronized (sSplits) { home.tasks.add(it); home.asked = false; } sWork.post(() -> place(s)); for (long wait : new long[]{700, 1500}) sWork.postDelayed(() -> dress(s), wait);
    }
    private static void gone(Object task) {
        synchronized (sSplits) { for (int i = 0; i < sSplits.size(); i++) { final Split s = sSplits.valueAt(i); for (final Pane p : s.panes) if (p.tasks.remove(task) && p.tasks.isEmpty()) sWork.postDelayed(() -> { if (p.tasks.isEmpty() && !p.asked) tell(s, p); }, 250); } }
    }
    private static void tell(Split s, Pane p) { if (s.who == null) return; Parcel in = Parcel.obtain(); try { in.writeInt(p == s.panes[0] ? 0 : 1); s.who.transact(GONE, in, null, IBinder.FLAG_ONEWAY); } catch (Throwable ignored) { } finally { in.recycle(); } }
    private static void remove(Object task) { try { Xp.callMethod(sAtm, "removeTask", Xp.getObjectField(task, "mTaskId")); } catch (Throwable t) { Log.w(TAG, "remove: " + t); } }

    private static volatile java.util.Set<String> sPlays = new java.util.HashSet<String>(); private static boolean sListens;
    private static void listen() {
        if (sListens) return; sListens = true;
        try { android.media.session.MediaSessionManager m = (android.media.session.MediaSessionManager) sContext.getSystemService(Context.MEDIA_SESSION_SERVICE); m.addOnActiveSessionsChangedListener(CarSplitHost::players, null, sWork); players(m.getActiveSessions(null)); }
        catch (Throwable t) { sListens = false; Health.problem(HEALTH, "One window", "A video can stop when you open its app alone instead of in a pair: " + t); }
    }
    private static void players(List<android.media.session.MediaController> now) { java.util.HashSet<String> all = new java.util.HashSet<String>(); if (now != null) for (android.media.session.MediaController c : now) all.add(c.getPackageName()); sPlays = all; if (sAny) for (String app : all) single(app); }

    private static ArrayList<Object> windows(String app) {
        final ArrayList<Object> all = new ArrayList<Object>(), out = new ArrayList<Object>(); java.util.function.Consumer<Object> each = all::add; if (sLock == null) return out;
        synchronized (sLock) { Xp.callMethod(Xp.getObjectField(sAtm, "mRootWindowContainer"), "forAllActivities", each); for (Object a : all) { if (!app.equals(Xp.getObjectField(a, "packageName")) || Boolean.TRUE.equals(Xp.getObjectField(a, "finishing")) || !AutoBoth.car(Xp.callMethod(a, "getDisplayContent"))) continue; Object t = Xp.callMethod(a, "getTask"); if (t == null) continue; t = root(t); if (out.contains(t)) continue; if ("RESUMED".equals(String.valueOf(Xp.callMethod(a, "getState")))) out.add(0, t); else out.add(t); } } return out;
    }
    private static int screen(Object task) { Object d = Xp.callMethod(task, "getDisplayContent"); return d == null ? -1 : (Integer) Xp.callMethod(d, "getDisplayId"); }

    private static void single(String app) {
        long id = Binder.clearCallingIdentity(); try { if (AutoPairs.SELF.equals(app)) return; ArrayList<Object> all = windows(app); for (int i = 1; i < all.size(); i++) { remove(all.get(i)); } } catch (Throwable t) { Health.problem(HEALTH, "One window", "A video can stop when you open its app alone instead of in a pair: " + t); } finally { Binder.restoreCallingIdentity(id); }
    }

    private static boolean bring(String app, int display, Split s, Pane to) {
        if (!sAny || app == null || !sPlays.contains(app)) return false;
        try {
            Object task = null; for (Object t : windows(app)) if (screen(t) != display) { task = t; break; } if (task == null) return false; final Object it = task; final int number = (Integer) Xp.getObjectField(it, "mTaskId");
            synchronized (sSplits) { for (int i = 0; i < sSplits.size(); i++) { final Split was = sSplits.valueAt(i); for (final Pane p : was.panes) if (p.tasks.remove(it) && p.tasks.isEmpty()) sWork.postDelayed(() -> { if (p.tasks.isEmpty() && !p.asked) tell(was, p); }, 250); } if (to != null) { to.tasks.add(it); to.asked = false; } }
            if (to == null) plain(it); Xp.callMethod(sAtm, "moveRootTaskToDisplay", number, display);
            if (to != null) { place(s); for (long wait : new long[]{250, 700, 1500}) sWork.postDelayed(() -> dress(s), wait); } else { bare(it); sWork.postDelayed(() -> bare(it), 700); }
            sWork.postDelayed(() -> { if (screen(it) == display || screen(it) == -1) Health.solved(HEALTH, "One window"); else Health.problem(HEALTH, "One window", "A video doesn't come along when you open its app alone instead of in a pair"); }, 1500); return true;
        } catch (Throwable t) { Health.problem(HEALTH, "One window", "A video can stop when you open its app alone instead of in a pair: " + t); return false; }
    }

    private static String sTapped; private static long sTappedAt;
    private static boolean comes(final String app, final int display) {
        if (app == null || AutoPairs.SELF.equals(app)) return false;
        try {
            Object best = null; long when = -1; final ArrayList<Object> all = new ArrayList<Object>(); java.util.function.Consumer<Object> each = all::add;
            synchronized (sLock) { Xp.callMethod(Xp.getObjectField(sAtm, "mRootWindowContainer"), "forAllActivities", each); for (Object a : all) { if (!app.equals(Xp.getObjectField(a, "packageName")) || Boolean.TRUE.equals(Xp.getObjectField(a, "finishing"))) continue; Object t = Xp.callMethod(a, "getTask"); if (t == null) continue; t = root(t); long at = ((Number) Xp.getObjectField(t, "lastActiveTime")).longValue(); if (at > when) { when = at; best = t; } } }
            if (best == null || screen(best) == display) return false; final Object it = best; boolean car = AutoBoth.car(Xp.callMethod(it, "getDisplayContent")); final int from = screen(it);
            synchronized (sSplits) { for (int i = 0; i < sSplits.size(); i++) { final Split was = sSplits.valueAt(i); for (final Pane p : was.panes) if (p.tasks.remove(it) && p.tasks.isEmpty()) sWork.postDelayed(() -> { if (p.tasks.isEmpty() && !p.asked) tell(was, p); }, 250); } }
            if (car) plain(it); Xp.callMethod(sAtm, "moveRootTaskToDisplay", Xp.getObjectField(it, "mTaskId"), display); if (car) { bare(it); sWork.postDelayed(() -> bare(it), 700); }
            sWork.postDelayed(() -> { if (screen(it) == display || screen(it) == -1) Health.solved(HEALTH, "Tapped"); else Health.problem(HEALTH, "Tapped", "A video you tap in your car doesn't come to the car's screen"); if (screen(it) == display) single(app); }, 1700); return true;
        } catch (Throwable t) { Health.problem(HEALTH, "Tapped", "A video you tap in your car starts from the app's first page: " + t); return false; }
    }

    private static void plain(Object task) throws Exception { Object t = Xp.newInstance(Class.forName("android.window.WindowContainerTransaction")); synchronized (sLock) { Object token = Xp.callMethod(Xp.getObjectField(task, "mRemoteToken"), "toWindowContainerToken"); Xp.callMethod(t, "setWindowingMode", token, 0); Xp.callMethod(t, "setBounds", token, new Rect()); fine(t, token, 0); letters(task, false); } Xp.callMethod(Xp.getObjectField(sAtm, "mWindowOrganizerController"), "applyTransaction", t); }
    private static void bare(Object task) {
        if (whose(task) != null) return; try { SurfaceControl.Transaction t = new SurfaceControl.Transaction(); Class<?> c = SurfaceControl.Transaction.class; synchronized (sLock) { SurfaceControl k = (SurfaceControl) Xp.callMethod(task, "getSurfaceControl"); if (k == null || !Boolean.TRUE.equals(Xp.callMethod(k, "isValid"))) return; Rect r = (Rect) Xp.callMethod(task, "getBounds"); c.getMethod("setPosition", SurfaceControl.class, float.class, float.class).invoke(t, k, 0f, 0f); matrix(t, k, 1, 1); calm(t, k, false); c.getMethod("setWindowCrop", SurfaceControl.class, int.class, int.class).invoke(t, k, r.width(), r.height()); c.getMethod("setCornerRadius", SurfaceControl.class, float.class).invoke(t, k, 0f); } t.apply(); }
        catch (Throwable x) { Health.problem(HEALTH, "Corners", "An app keeps the round corners of its half: " + x); }
    }

    static final int THREE = 1050, TWO = 700, ONE = 360;
    private static float share(Split s, Pane p) { Rect a = s.panes[0].at, b = s.panes[1].at; return Math.abs(a.top - b.top) < 4 ? p.at.width() / (float) Math.max(1, a.width() + b.width()) : 1; }

    private static boolean three(Split s, Pane p) { return share(s, p) > .47f; }
    private static int dots(Split s, Pane p) {
        if (!p.app.endsWith("android.youtube") || p.at.width() < 50) return 0; float share = share(s, p);
        return Math.max(40, (int) Math.floor(wide(p) * 160f / (three(s, p) ? THREE : share < .31f ? ONE : TWO)));
    }

    private static final String FIT = "pixelsuite_tube_fits"; private static volatile String sFits; private static volatile boolean sFitsNow; private static long sFitAsked;
    static void fits(final String app) { sFitsNow = true; if (app.equals(sFits)) return; sFits = app; if (sWork != null) sWork.post(() -> { try { Settings.Global.putString(sContext.getContentResolver(), FIT, app); } catch (Throwable t) { Health.caught(t); } all(); }); }
    private static boolean sure(String app) {
        if (!TubeShorts.APP.equals(app)) return false; if (sFits == null) { String was = Settings.Global.getString(sContext.getContentResolver(), FIT); sFits = was == null ? "" : was; } if (!app.equals(sFits)) return false;
        if (!sFitsNow && sFitAsked == 0) { sFitAsked = android.os.SystemClock.uptimeMillis(); sWork.postDelayed(() -> { sFitAsked = 0; if (sFitsNow || sContext.getSystemService(android.app.ActivityManager.class) == null) return; sFits = ""; Settings.Global.putString(sContext.getContentResolver(), FIT, null); Health.trace(TAG, "YouTube runs without Pixel Suite: it's drawn as usual"); all(); }, 9000); }
        return true;
    }
    private static void all() { ArrayList<Split> all = new ArrayList<Split>(); synchronized (sSplits) { for (int i = 0; i < sSplits.size(); i++) all.add(sSplits.valueAt(i)); } for (Split s : all) place(s); }
    private static void sharp(Split s, Pane p) {
        p.sx = p.sy = 1; if (!sure(p.app) || sLock == null) return; try { Object content; synchronized (sLock) { content = Xp.callMethod(Xp.getObjectField(sAtm, "mRootWindowContainer"), "getDisplayContent", s.display); } if (content == null) return; float[] k = CarScale.times(content); p.sx = k[0]; p.sy = k[1]; }
        catch (Throwable t) { Health.problem(HEALTH, "Sharp", "YouTube's texts are hard to read beside another app in your car: " + t); }
    }

    private static float left(Pane p) { return p.sx == 1 ? p.at.left : (float) Math.ceil(p.at.left / p.sx - .01f) * p.sx; }
    private static float top(Pane p) { return p.sy == 1 ? p.at.top : (float) Math.ceil(p.at.top / p.sy - .01f) * p.sy; }
    private static int wide(Pane p) { return p.sx == 1 ? p.at.width() : Math.max(1, (int) Math.floor((p.at.right - left(p)) / p.sx + .01f)); }
    private static int high(Pane p) { return p.sy == 1 ? p.at.height() : Math.max(1, (int) Math.floor((p.at.bottom - top(p)) / p.sy + .01f)); }
    private static Rect bounds(Pane p) { if (p.sx == 1 && p.sy == 1) return new Rect(p.at); int l = Math.round(left(p)), t = Math.round(top(p)); return new Rect(l, t, l + wide(p), t + high(p)); }

    private static final float CAR = 60; private static java.lang.reflect.Method sRate, sFirst;
    private static void calm(SurfaceControl.Transaction t, SurfaceControl k, boolean on) {
        try {
            if (sRate == null) { sFirst = SurfaceControl.Transaction.class.getMethod("setFrameRateSelectionStrategy", SurfaceControl.class, int.class); sRate = SurfaceControl.Transaction.class.getMethod("setFrameRate", SurfaceControl.class, float.class, int.class); }
            sRate.invoke(t, k, on ? CAR : 0f, on ? 100 : 0); sFirst.invoke(t, k, on ? 1 : 0); if (on) Health.solved(HEALTH, "Steady scrolling");
        } catch (Throwable x) { Health.problem(HEALTH, "Steady scrolling", "YouTube draws more than your car can show and stutters: " + (x.getCause() == null ? x : x.getCause())); }
    }

    private static final float LETTERS = 1.25f;
    private static void letters(Object task, boolean on) {
        try { android.content.res.Configuration was = (android.content.res.Configuration) Xp.callMethod(task, "getRequestedOverrideConfiguration"); float base = android.content.res.Resources.getSystem().getConfiguration().fontScale, want = on ? Math.round((base <= 0 ? 1 : base) * LETTERS * 100) / 100f : 0; if (Math.abs(was.fontScale - want) < .001f) return; android.content.res.Configuration now = new android.content.res.Configuration(was); now.fontScale = want; Xp.callMethod(task, "onRequestedOverrideConfigurationChanged", now); Health.solved(HEALTH, "Letters"); }
        catch (Throwable t) { Health.problem(HEALTH, "Letters", "YouTube's texts are small beside another app in your car: " + t); }
    }
    private static void fine(Object t, Object token, int dpi) { try { Xp.callMethod(t, "setDensityDpi", token, dpi); if (dpi > 0) Health.solved(HEALTH, "Three videos"); } catch (Throwable x) { if (dpi > 0) Health.problem(HEALTH, "Three videos", "YouTube shows fewer than three videos in a row in split view: " + x); } }

    private static void place(Split s) {
        long id = Binder.clearCallingIdentity();
        try {
            Object t = Xp.newInstance(Class.forName("android.window.WindowContainerTransaction")); boolean any = false;
            for (Pane p : s.panes) sharp(s, p);
            synchronized (sLock) { for (Pane p : s.panes) for (Object task : p.tasks) { Object key = Xp.getObjectField(task, "mRemoteToken"); if (key == null) continue; if (p.app.endsWith("android.youtube")) letters(task, true); Object token = Xp.callMethod(key, "toWindowContainerToken"); Xp.callMethod(t, "setWindowingMode", token, BESIDE); Xp.callMethod(t, "setBounds", token, bounds(p)); fine(t, token, dots(s, p)); any = true; } }
            if (any) Xp.callMethod(Xp.getObjectField(sAtm, "mWindowOrganizerController"), "applyTransaction", t); dress(s); Health.solved(HEALTH, "Places");
        } catch (Throwable x) { Health.problem(HEALTH, "Places", "Two apps in your car don't stand side by side: " + x); } finally { Binder.restoreCallingIdentity(id); }
    }

    private static void order(Split s, SurfaceControl.Transaction t, Class<?> c) throws Exception {
        Object one = s.panes[0].top() != null ? s.panes[0].top() : s.panes[1].top(), area = one == null ? null : Xp.callMethod(one, "getParent"); if (area == null) return; int n = (Integer) Xp.callMethod(area, "getChildCount"), page = -1, low = Integer.MAX_VALUE;
        for (int i = 0; i < n; i++) { Object child = Xp.callMethod(area, "getChildAt", i); boolean half = whose(child) != null; if (half) low = Math.min(low, i); else page = i; SurfaceControl k = (SurfaceControl) Xp.callMethod(child, "getSurfaceControl"); if (k != null && Boolean.TRUE.equals(Xp.callMethod(k, "isValid"))) c.getMethod("setLayer", SurfaceControl.class, int.class).invoke(t, k, half ? i : 0); }
        if (low == Integer.MAX_VALUE || page < 0) return; if (page < low) Health.solved(HEALTH, "Pile"); else { Health.problem(HEALTH, "Pile", "An app in your car's split screen lies behind the pair's own page"); }
    }
    private static java.lang.reflect.Method sMatrix;
    private static void matrix(SurfaceControl.Transaction t, SurfaceControl k, float x, float y) throws Exception { if (sMatrix == null) sMatrix = SurfaceControl.Transaction.class.getMethod("setMatrix", SurfaceControl.class, float.class, float.class, float.class, float.class); sMatrix.invoke(t, k, x, 0f, 0f, y); }

    private static void again() { ArrayList<Split> all = new ArrayList<Split>(); synchronized (sSplits) { for (int i = 0; i < sSplits.size(); i++) all.add(sSplits.valueAt(i)); } for (Split s : all) if (s.panes[0].sx != 1 || s.panes[1].sx != 1) dress(s); }

    private static void dress(Split s) {
        try { SurfaceControl.Transaction t = new SurfaceControl.Transaction(); Class<?> c = SurfaceControl.Transaction.class; synchronized (sLock) { for (Pane p : s.panes) for (Object task : p.tasks) { SurfaceControl k = (SurfaceControl) Xp.callMethod(task, "getSurfaceControl"); if (k == null || !Boolean.TRUE.equals(Xp.callMethod(k, "isValid"))) continue; c.getMethod("setPosition", SurfaceControl.class, float.class, float.class).invoke(t, k, left(p), top(p)); matrix(t, k, p.sx, p.sy); if (p.app.endsWith("android.youtube")) calm(t, k, true); c.getMethod("setWindowCrop", SurfaceControl.class, int.class, int.class).invoke(t, k, wide(p), high(p)); c.getMethod("setCornerRadius", SurfaceControl.class, float.class).invoke(t, k, s.round / p.sx); if (p.sx != 1) Health.solved(HEALTH, "Sharp"); } order(s, t, c); } t.apply(); }
        catch (Throwable x) { Health.problem(HEALTH, "Corners", "The two halves have no round corners: " + x); }
    }

    private static int state(Split s, Pane p) {
        Object task = p.top(); if (task == null) return p.asked ? 1 : 0; Object a; boolean drawn;
        synchronized (sLock) { a = Xp.callMethod(task, "getTopNonFinishingActivity"); if (a == null) return 1; drawn = Boolean.TRUE.equals(Xp.callMethod(a, "isReportedDrawn")); if (!drawn) try { a = Xp.callMethod(task, "getActivityBelow", a); drawn = a != null && Boolean.TRUE.equals(Xp.callMethod(a, "isReportedDrawn")); } catch (Throwable older) { Health.caught(older); } }   if (drawn) dress(s); return drawn ? 2 : 1;
    }
    private static void close(int display) { Split s; synchronized (sSplits) { s = sSplits.get(display); } if (s != null) close(display, s); }
    private static void close(int display, Split s) {
        ArrayList<Object> all = new ArrayList<Object>(); synchronized (sSplits) { if (sSplits.get(display) != s) return; sSplits.remove(display); sAny = sSplits.size() > 0; for (Pane p : s.panes) { all.addAll(p.tasks); p.tasks.clear(); } }
        long id = Binder.clearCallingIdentity(); try { for (Object t : all) remove(t); } finally { Binder.restoreCallingIdentity(id); }
    }
}
