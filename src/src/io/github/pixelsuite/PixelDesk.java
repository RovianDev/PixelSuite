package io.github.pixelsuite;

import android.animation.TimeInterpolator;
import android.app.ActivityManager;
import android.app.ActivityOptions;
import android.app.KeyguardManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Region;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.provider.Settings;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.InputChannel;
import android.view.InputEvent;
import android.view.InputEventReceiver;
import android.view.MotionEvent;
import android.view.SurfaceControl;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.Executor;

final class PixelDesk extends FrameLayout {
    static final String KEY = PixelKit.PREFIX + "desk", OPEN = "io.github.roviandev.pixelsuite.DESK_OPEN";
    private static final String VIEW = "com.android.wm.shell.taskview.TaskView", CONTROL = "com.android.wm.shell.taskview.TaskViewTaskController", MOVES = "com.android.wm.shell.taskview.TaskViewTransitions", ID = PixelKit.HEALTH + "desk";
    private static final int PLACES = 4, FULL = 0, INSIDE = 6; private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static PixelDesk sDesk; private static ClassLoader sLoader; private static boolean sHooked;
    static final TimeInterpolator BLOOM = new TimeInterpolator() { @Override public float getInterpolation(float x) { if (x >= 1) return 1; double a = 6.7, b = 6.4; return (float) (1 - Math.exp(-a * x) * (Math.cos(b * x) + a / b * Math.sin(b * x))); } };

    static void install(PixelKit.Kit k) throws Throwable {
        k.cls(VIEW); k.cls(CONTROL); k.methods(k.cls(MOVES), "setTaskBounds", 2); k.methods(k.cls(CONTROL), "prepareOpen", 2); k.methods(k.cls(CONTROL), "performRelease", 0); k.methods(k.cls(MOVES), "startActivity", 5); k.methods(k.cls(MOVES), "startTaskView", 3); k.methods(k.cls(MOVES), "prepareActivityOptions", 3); k.methods(k.cls("com.android.wm.shell.ShellTaskOrganizer"), "addListenerForTaskId", 2); k.field("com.android.wm.shell.ShellTaskOrganizer", "mTasks"); k.methods(k.cls(MOVES), "unregisterTaskView", 1); k.field(MOVES, "mTransitions"); k.methods(k.cls("com.android.wm.shell.transition.Transitions"), "startTransition", 3);
        k.field("com.android.wm.shell.bubbles.BubbleController", "mTaskViewController"); k.field("com.android.wm.shell.bubbles.BubbleController", "mTaskOrganizer"); k.cls("com.android.wm.shell.taskview.TaskView$Listener");
        edges(k);
        if (!k.place) return;
        sLoader = k.cl; hook(); DeskFly.sHost = HOST;
        CHANGED.run(); keys(k.cl); hands().post(new Guarded() { @Override void go() { DeskSets.settle(PixelKit.sContext); } });

        MAIN.postDelayed(new Guarded() { @Override void go() { if (new DeskArea(VALUES).same(area())) Health.solved(ID, "Your settings"); else { Health.problem(ID, "Your settings", "The Workspace started without your draggers. They're read again now"); CHANGED.run(); }
            if (DeskSets.settled(PixelKit.sContext)) Health.solved(ID, "Curves instead of corners"); else Health.problem(ID, "Curves instead of corners", "The corner that opened the Workspace couldn't be saved as a curve"); } }, 4000);
    }

    private static volatile boolean sKeysUp; private static int sKeysAsked; private static final Runnable KEYS = new Guarded() { @Override void go() { MAIN.removeCallbacks(this); DeskGrip.keys(sKeysUp ? keyboard() : 0); if (sKeysUp && sKeysAsked++ < 6) MAIN.postDelayed(this, 60); } };
    private static void keys(ClassLoader cl) {
        try { if (Xp.hookAllMethods(Class.forName("com.android.systemui.statusbar.CommandQueue", false, cl), "setImeWindowStatus", new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { Integer how = null; for (int i = 1; i < p.args.length && how == null; i++) if (p.args[i] instanceof Integer) how = (Integer) p.args[i]; if (how == null) return; boolean up = (how & 2) != 0; if (up == sKeysUp && !up) return; sKeysUp = up; sKeysAsked = 0; MAIN.removeCallbacks(KEYS); MAIN.post(KEYS); } }).isEmpty()) throw new NoSuchMethodException("setImeWindowStatus"); }
        catch (Throwable t) { Health.problem(ID, "Draggers and keyboard", "The Workspace's draggers stay over the keyboard: " + t); }
    }
    private static synchronized void hook() throws Throwable {
        if (sHooked) return; sHooked = true; DeskBack.hook(sLoader);
        try { bars(); } catch (Throwable t) { Health.problem(ID, "Status bar", "The status bar may change its color for a moment when the Workspace closes: " + t); }

        Class<?> shell = Class.forName("com.android.wm.shell.ShellTaskOrganizer", false, sLoader);
        if (Xp.hookAllMethods(shell, "addStartingWindow", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { if (sDesk != null) try { SPLASH.add((Integer) Xp.getObjectField(Xp.getObjectField(p.args[0], "taskInfo"), "taskId")); } catch (Throwable t) { Health.caught(t); } } }).isEmpty()
            | Xp.hookAllMethods(shell, "removeStartingWindow", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { if (!SPLASH.isEmpty()) try { final Integer id = (Integer) Xp.getObjectField(p.args[0], "taskId"); MAIN.postDelayed(new Runnable() { @Override public void run() { SPLASH.remove(id); } }, 380); } catch (Throwable t) { Health.caught(t); } } }).isEmpty()) Health.problem(ID, "Start screens", "An app that has to start shows its start screen in the Workspace for a moment"); else Health.solved(ID, "Start screens");
        if (Xp.hookAllMethods(Class.forName("com.android.systemui.shared.system.TaskStackChangeListeners$Impl", false, sLoader), "onTaskStackChanged", new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { if (sDesk != null) tasks(); } }).isEmpty()) Health.problem(ID, "Other apps", "The Workspace can't tell when something else opens");

        Xp.hookAllMethods(Class.forName(MOVES, false, sLoader), "mergeAnimation", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { try {
            for (Object change : (List<?>) Xp.callMethod(p.args[1], "getChanges")) { Object task = Xp.callMethod(change, "getTaskInfo"), view = task == null ? null : Xp.callMethod(p.thisObject, "findTaskView", task); if (view == null) continue; Object surface = Xp.getObjectField(view, "mSurfaceControl"); if (surface == null || !Boolean.TRUE.equals(Xp.callMethod(surface, "isValid"))) { p.setResult(null); return; } }
        } catch (Throwable t) { Health.problem(ID, "Turning", String.valueOf(t)); } } });
        Xp.hookAllMethods(Class.forName(MOVES, false, sLoader), "setTaskBounds", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { PixelDesk d = sDesk; if (d != null && p.args.length == 2 && d.owns(p.args[0])) p.args[1] = d.bounds(); } });
        Xp.hookAllMethods(Class.forName(CONTROL, false, sLoader), "prepareOpen", new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { PixelDesk d = sDesk; if (d != null && p.getResult() instanceof Rect && d.owns(p.thisObject)) p.setResult(d.bounds()); } });
    }

    static final String ON = "pixelsuite_desk_on"; private static Handler sHands; private static Object sMonitor; private static Corner sCorner; private static volatile DeskFly sFly;
    private static final DeskFly.Host HOST = new DeskFly.Host() { @Override public void landed(DeskFly f, int where) throws Throwable { PixelDesk.landed(f, where); } @Override public Handler hands() { return PixelDesk.hands(); } };
    private static synchronized Handler hands() { if (sHands == null) { android.os.HandlerThread t = new android.os.HandlerThread("PixelSuiteDesk", -8); t.start(); sHands = new Handler(t.getLooper()); } return sHands; }
    private static volatile DeskArea sArea; private static final DeskArea.Reader VALUES = new DeskArea.Reader() { @Override public int of(String key, int first) { PixelKit.Option o = PixelKit.get(key); return o == null ? first : PixelKit.value(key); } };
    static DeskArea area() { DeskArea a = sArea; return a == null ? sArea = new DeskArea(VALUES) : a; }
    static final Runnable CHANGED = new Runnable() { @Override public void run() { sArea = new DeskArea(VALUES); DeskGrip.sync(); WATCH.run(); } };
    static final Runnable WATCH = new Guarded() { @Override void go() { hands().post(new Guarded() { @Override void go() throws Throwable {
        boolean want = !area().none() || sDesk != null || sFly != null; if (want == (sCorner != null)) return;
        if (!want) { sCorner.dispose(); Xp.callMethod(sMonitor, "dispose"); sCorner = null; sMonitor = null; return; }
        watchTouches();
    } }); } };
    private static volatile int sWide, sTall; private static volatile float sDense; private static long sSizedAt;
    private static void size() { long now = SystemClock.uptimeMillis(); if (sWide != 0 && now - sSizedAt < 400) return; sSizedAt = now; android.util.DisplayMetrics m = new android.util.DisplayMetrics(); ((WindowManager) PixelKit.sContext.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(m); sDense = m.density; sWide = m.widthPixels; sTall = m.heightPixels; }
    private static int zone(float x, float y) { if (PixelKit.value(KEY) == 0) return 0; size(); return area().zone(x, y, sWide, sTall, sDense); }

    static boolean corner(float x, float y) { int z = Math.abs(zone(x, y)); return z == DeskArea.CORNER || z >= DeskArea.GRIP; }
    static boolean showing() { return sDesk != null || sFly != null; }

    static boolean holds() { PixelDesk d = sDesk; return d != null ? !d.freed : sFly != null; }

    private static final class Corner extends InputEventReceiver {
        private static final int NONE = 0, LOOK = 1, PULL = 2, HOME = 3, HOLD = 4, ASK = 5, SHUT = 6; private float x, y; private int side, mode, zone; private long at; private boolean bar; private String why; private android.view.VelocityTracker speed; private DeskFly fly;
        Corner(InputChannel c, Looper l) { super(c, l); }
        @Override public void onInputEvent(InputEvent e) { try { if (e instanceof MotionEvent) touch((MotionEvent) e); } catch (Throwable t) { mode = NONE; Health.problem(ID, "Corner", String.valueOf(t)); } finally { finishInputEvent(e, true); } }
        private void pilfer() { Xp.callMethod(sMonitor, "pilferPointers"); }
        private void touch(MotionEvent e) throws Throwable {
            float px = e.getRawX(), py = e.getRawY(); final PixelDesk over = sDesk; if (over != null && !over.closing) DeskBack.touch(e, over, 12 * sDense);
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    size(); mode = NONE; flung = false; why = null; x = px; y = py; at = e.getEventTime(); if (speed != null) speed.recycle(); speed = android.view.VelocityTracker.obtain(); follow(e); final DeskFly now = sFly; bar = y > sTall - 34 * sDense;
                    if (now != null && !now.leaving) { zone = 0; if (!now.open) return; int z = zone(x, y); side = z < 0 ? -1 : 1; if (closes(z, now)) { why = blocked(Math.abs(z) >= DeskArea.GRIP); if (why == null) { zone = z; mode = ASK; } } if (bar) { fly = now; pilfer(); if (mode != ASK) mode = HOME; } return; } if (now == null && sDesk == null && sMarked) mark(false);
                    zone = zone(x, y); side = zone < 0 ? -1 : 1; boolean grip = Math.abs(zone) >= DeskArea.GRIP, arc = Math.abs(zone) == DeskArea.ARC; if (zone == 0) return; why = blocked(grip); if (why != null) return; sWant = DeskSets.from(PixelKit.sContext, DeskSets.place(side, grip && !arc, arc)); if (SystemClock.uptimeMillis() - sNextAt > 1500 || sNextSet != sWant) Bg.handler().post(NEXT);
                    if (grip) { mode = HOLD; pilfer(); DeskGrip.hold(side, arc, true); Haptics.tick(PixelKit.sContext); } else mode = LOOK; return;
                case MotionEvent.ACTION_POINTER_DOWN: if (mode == LOOK) { mode = NONE; why = "two fingers"; } else if (mode == ASK) mode = bar ? HOME : NONE; return;
                case MotionEvent.ACTION_MOVE:
                    if (mode == NONE) return; follow(e); float in = (px - x) * side / sDense, up = (y - py) / sDense;
                    if (mode == ASK) {
                        int says = e.getEventTime() - at > 1500 && Math.hypot(in, up) < 20 ? 2 : area().closes(zone, in, up, bar); if (says == 2) { mode = bar ? HOME : NONE; return; } if (says == 0) return;
                        if (!bar) pilfer(); if (!folds()) { mode = NONE; return; } mode = SHUT; fly.shut(px, py); Haptics.tick(PixelKit.sContext); return;
                    }
                    if (mode == SHUT) { fly.shut(px, py); return; }
                    if (mode == LOOK) {
                        if (e.getEventTime() - at > 1500 && Math.hypot(in, up) < 20) { mode = NONE; why = "it rested"; return; } int says = area().decide(zone, in, up, bar);
                        if (says == 1) { pilfer(); mode = PULL; begin(px, py); Haptics.tick(PixelKit.sContext); } else if (says == 2) { mode = NONE; why = "its direction, " + Math.round(in) + " in and " + Math.round(up) + " up"; }
                    } else if (mode == HOLD) { boolean bent = Math.abs(zone) == DeskArea.ARC; if (bent ? Math.max(in, up) > 7 : in > 5) { mode = PULL; begin(px, py); } else DeskGrip.pull(side, bent, in, up); }
                    else if (mode == PULL) { if (fly == null) { wx = px; wy = py; } else fly.pull(px, py); } else if (up > 5 || fly.held) { if (!fly.held) rises(); fly.lift(px - x, y - py); }
                    return;
                case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                    int was = mode; mode = NONE; boolean gone = e.getActionMasked() == MotionEvent.ACTION_CANCEL; speed.computeCurrentVelocity(1000); float vx = speed.getXVelocity(), vy = speed.getYVelocity(), inwards = vx * side / sDense, upwards = -vy / sDense, wide = (px - x) * side / sDense, high = (y - py) / sDense;
                    if (was == LOOK) { if (gone) why = "another swipe took it after " + (e.getEventTime() - at) + " ms"; else if (area().flick(zone, wide, high, inwards, upwards, bar)) { zone = side * DeskArea.CORNER; open(side, false, false); Haptics.tick(PixelKit.sContext); return; } else if (Math.hypot(wide, high) >= 7) why = "it was short, " + Math.round(wide) + " in and " + Math.round(high) + " up"; }
                    if (was == ASK) { if (!gone && area().shuts(zone, wide, high, inwards, upwards, bar) && folds()) { Haptics.tick(PixelKit.sContext); folded(); } fly = null; return; }
                    if (was == SHUT) { boolean edge = Math.abs(zone) == DeskArea.GRIP, stays = gone || wide < 24 && Math.hypot(wide, high) < 34 && Math.hypot(inwards, upwards) < 180 || -inwards > 350 || !edge && -upwards > 350; if (gone) shoved(); if (stays) unfolds(); else folded(); fly = null; return; }
                    if (was == NONE || was == LOOK) { if (why != null && zone != 0) unused(why, gone, wide, high); return; } final DeskFly f = fly; fly = null;
                    if (was == HOLD) { boolean bent = Math.abs(zone) == DeskArea.ARC; if (gone || Math.hypot(px - x, py - y) > 14 * sDense) DeskGrip.hold(side, bent, false); else open(side, !bent, bent); }
                    else if (was == PULL) { boolean grip2 = Math.abs(zone) == DeskArea.GRIP, shut = gone || wide < 24 && Math.hypot(wide, high) < 34 && Math.hypot(inwards, upwards) < 180 || -inwards > 350 || !grip2 && -upwards > 350; if (f == null) flung = !shut; else f.fly(shut ? DeskFly.CORNER : DeskFly.OPEN); if (!shut) used(); }
                    else if (f.held) { float rise = y - py; if (!gone && (rise > 90 * sDense && vy < 250 * sDense || rise > 14 * sDense && vy < -380 * sDense)) { f.leaving = true; f.fly(DeskFly.AWAY); final PixelDesk d = sDesk; if (d != null) MAIN.postAtFrontOfQueue(new Guarded() { @Override void go() { d.fold(true); } }); } else unfolds(f); }
                    return;
                default:
            }
        }

        private boolean folds() {
            final DeskFly f = sFly; if (f == null || f.leaving) return false; fly = f; boolean edge = Math.abs(zone) == DeskArea.GRIP, arc = Math.abs(zone) == DeskArea.ARC; if (f.side != side || f.grip != edge || f.arc != arc) f.into(make(side, edge, arc)); f.there(false);
            MAIN.postAtFrontOfQueue(new Guarded() { @Override void go() { PixelDesk d = sDesk; if (d != null && d.fly == f) d.fold(false); else f.there(true); } }); return true;
        }
        private void folded() { final DeskFly f = fly; if (f.leaving) return; sShoved = 0; f.fly(DeskFly.FOLD); MAIN.postAtFrontOfQueue(new Guarded() { @Override void go() { PixelDesk d = sDesk; if (d != null && d.fly == f) d.fold(true); } }); Health.solved(ID, "Closing swipe"); }

        private void rises() { final DeskFly f = fly; f.there(false); MAIN.postAtFrontOfQueue(new Guarded() { @Override void go() { PixelDesk d = sDesk; if (d != null && d.fly == f) d.fold(false); else f.there(true); } }); }
        private void unfolds() { unfolds(fly); }
        private void unfolds(final DeskFly f) { if (f.leaving) return; f.fly(DeskFly.OPEN); MAIN.post(new Guarded() { @Override void go() throws Throwable { PixelDesk d = sDesk; if (d != null && d.fly == f) d.unfold(); } }); }
        private int sShoved; private void shoved() { if (++sShoved >= 3) Health.problem(ID, "Closing swipe", "Another swipe takes the one that closes the Workspace"); }

        private String blocked(boolean grip) {
            if (PixelCrop.showing()) return "you were cropping"; if (TouchLock.holds()) return "touch was locked"; if (locked()) return "the phone was locked"; if (keyboard() > 0 && (grip ? y > sTall - keyboard() : !bar)) return "the keyboard was open"; return null;
        }

        private boolean flung; private float wx, wy; private long since;
        private void begin(float px, float py) {
            if (sFly == null && sDesk == null) { fly = make(side, Math.abs(zone) == DeskArea.GRIP, Math.abs(zone) == DeskArea.ARC); fly.pull(px, py); start(fly); return; }
            fly = null; wx = px; wy = py; since = SystemClock.uptimeMillis(); WAITS.run();
        }
        private final Runnable WAITS = new Runnable() { @Override public void run() {
            hands().removeCallbacks(this); if (mode != PULL && !flung) return; long waited = SystemClock.uptimeMillis() - since;
            if (sFly == null && sDesk == null) { fly = make(side, Math.abs(zone) == DeskArea.GRIP, Math.abs(zone) == DeskArea.ARC); fly.pull(wx, wy); start(fly); if (flung) { flung = false; DeskFly f = fly; fly = null; f.fly(DeskFly.OPEN); } Health.solved(ID, "Again at once"); return; }
            if (sFly != null && !sFly.leaving) { flung = false; mode = NONE; return; } if (waited > 160) hurry(); if (waited > 2200) { flung = false; mode = NONE; Health.problem(ID, "Again at once", "The Workspace didn't open again: the last one was still there"); clear(); return; } hands().postDelayed(this, 8);
        } };
        void open(int side, boolean grip, boolean arc) {
            this.side = side; zone = side * (grip ? DeskArea.GRIP : arc ? DeskArea.ARC : DeskArea.CORNER); if (sFly == null && sDesk == null) { DeskFly tap = make(side, grip, arc); start(tap); tap.fly(DeskFly.OPEN); used(); return; }
            fly = null; float far = 60 * sDense; wx = side < 0 ? sWide - far : far; wy = grip ? area().grip(side, sWide, sTall, sDense).centerY() : sTall - far; flung = true; since = SystemClock.uptimeMillis(); WAITS.run();
        }
        private void follow(MotionEvent e) { MotionEvent raw = MotionEvent.obtain(e); raw.setLocation(e.getRawX(), e.getRawY()); speed.addMovement(raw); raw.recycle(); }
    }
    private static boolean closes(int zone, DeskFly f) { int z = Math.abs(zone); return z != 0 && (z != DeskArea.GRIP || f.grip && f.side == (zone < 0 ? -1 : 1)); }

    private static volatile Runnable sLast; private static void hurry() { Runnable last = sLast; if (last == null) return; sLast = null; MAIN.postAtFrontOfQueue(last); }

    private static void clear() { MAIN.post(new Guarded() { @Override void go() { PixelDesk d = sDesk; DeskFly f = sFly; Health.trace("PixelDesk", "an old Workspace was still there (" + (d != null) + ", " + (f != null) + "), put away"); if (d != null) try { if (d.begun) d.leave(null); } catch (Throwable t) { Health.caught(t); } if (d != null) d.end(); if (f != null && sFly == f) free(f); } }); }

    private static int sUnused; private static String sWhyNot; private static long sUnusedAt = -100000, sUsedAt = -100000;
    private static void used() { sUsedAt = SystemClock.uptimeMillis(); sUnused = sMissed = 0; Health.solved(ID, "Corner swipes"); Health.solved(ID, "Missed swipe"); }
    private static void unused(String why, boolean gone, float in, float up) {
        if (Math.hypot(in, up) < 9 && !gone) return; long now = SystemClock.uptimeMillis(); sWhyNot = why; sUnusedAt = now; Health.trace("PixelDesk", "a swipe from the corner didn't open it: " + why + " (" + Math.round(in) + " in, " + Math.round(up) + " up)");
        if (gone && in > 8 && ++sUnused >= 3) Health.problem(ID, "Corner swipes", "Swipes from the corner don't open the Workspace: " + why);
    }

    static final String MISSED = "io.github.roviandev.pixelsuite.DESK_MISSED"; private static int sMissed;
    private static void watchMissed(final Context c) {
        BroadcastReceiver r = new BroadcastReceiver() { @Override public void onReceive(Context x, final Intent i) { String from = null; try { from = (String) BroadcastReceiver.class.getMethod("getSentFromPackage").invoke(this); } catch (Throwable t) { Health.caught(t); } if (PixelKitList.HOME.equals(from)) missed(i.getIntExtra("side", -1)); } };
        try { Xp.callMethod(c, "registerReceiver", r, new IntentFilter(MISSED), null, MAIN, 2); } catch (Throwable t) { Health.problem(ID, "Missed swipe", "A swipe that got lost isn't noticed: " + t); }
    }
    private static void missed(final int side) { hands().post(new Guarded() { @Override void go() throws Throwable {
        long now = SystemClock.uptimeMillis(); String why = now - sUnusedAt < 400 ? sWhyNot : "no touch came"; if (PixelKit.value(KEY) == 0 || locked() || TouchLock.holds() || PixelCrop.showing() || now - sUsedAt < 500 || sFly != null && sFly.open && !sFly.leaving || why.equals("the keyboard was open") && keyboard() > 0) return;
        size(); sMissed++; Health.trace("PixelDesk", "a swipe from the corner got lost: " + why + ", put right (" + sMissed + ")"); if (sMissed >= 3) Health.problem(ID, "Missed swipe", "Swipes from the corner get lost, the Workspace opens a moment later: " + why);
        if (sCorner != null) { sCorner.dispose(); Xp.callMethod(sMonitor, "dispose"); sCorner = null; sMonitor = null; } watchTouches(); if (sCorner != null) sCorner.open(side, false, false);
    } }); }
    private static void watchTouches() throws Throwable { sMonitor = Xp.callMethod(PixelKit.sContext.getSystemService(Context.INPUT_SERVICE), "monitorGestureInput", "PixelSuiteDesk", 0); sCorner = new Corner((InputChannel) Xp.callMethod(sMonitor, "getInputChannel"), Looper.myLooper()); Health.solved(ID, "Corner"); }

    private static DeskFly make(int side, boolean grip, boolean arc) {
        size(); float w = sWide, h = sTall, d = sDense; DeskArea a = area(); Rect[] spots = slots(sWide, sTall, d); float[] rounds = new float[5]; for (int i = 0; i < 5; i++) rounds[i] = (i == 0 ? 24 : 18) * d;
        android.graphics.RectF from = grip ? a.lit(side, w, h, d) : arc ? a.bud(side, w, h, d) : side < 0 ? new android.graphics.RectF(w + 6 * d, h + 6 * d, w + 62 * d, h + 62 * d) : new android.graphics.RectF(-62 * d, h + 6 * d, -6 * d, h + 62 * d);
        DeskFly f = new DeskFly(side, from, grip || arc ? from.width() / 2 : 18 * d, grip || arc ? DeskGrip.lit(PixelKit.sContext) : DeskGrip.ink(PixelKit.sContext), grip, 1, w, h, d, spots, rounds).from(arc); f.set = DeskSets.from(PixelKit.sContext, DeskSets.place(side, grip, arc)); return f;
    }

    private static final String GESTURE = "com.android.systemui.navigationbar.gestural.EdgeBackGestureHandler"; private static final DeskArea.Wait BACK = new DeskArea.Wait() { @Override DeskArea area() { return PixelKit.value(KEY) == 0 ? null : PixelDesk.area(); } @Override float[] screen() { size(); return new float[]{sWide, sTall, sDense}; } @Override boolean busy() { return showing() || keyboard() > 0; } @Override boolean open() { DeskFly f = sFly; return f != null && f.open && !f.leaving; } @Override boolean mine(float x, float y, boolean free) { DeskFly f = sFly; if (f != null && f.open && !f.leaving) return !locked() && closes(zone(x, y), f) && keyboard() == 0; if (f != null && !f.leaving || f == null && sDesk != null) return false; int keys = keyboard(); return !locked() && (keys == 0 || y < sTall - keys); } };
    private static void edges(PixelKit.Kit k) {
        int found = 0;
        for (int i = 0; i < 60; i++) {
            Class<?> c; try { c = Class.forName(GESTURE + "$$ExternalSyntheticLambda" + i, false, k.cl); } catch (Throwable none) { continue; } boolean mine = false; for (java.lang.reflect.Field f : c.getDeclaredFields()) if (f.getType().getName().equals(GESTURE)) mine = true;
            for (Method m : c.getDeclaredMethods()) if (mine && m.getName().matches("invoke|accept") && m.getParameterTypes().length == 1 && m.getParameterTypes()[0] == Object.class) { found++; BACK.hook(m, k); }
        }
        if (found == 0) throw new IllegalStateException("EdgeBackGestureHandler has no touch listener");
    }

    private static boolean sTypingSaid;
    private static boolean typing() { return keyboard() > 0; }

    private static int keyboard() { try { Object m = Xp.callMethod(PixelKit.sContext.getSystemService(Context.WINDOW_SERVICE), "getCurrentWindowMetrics"), in = Xp.callMethod(m, "getWindowInsets"); if (!Boolean.TRUE.equals(Xp.callMethod(in, "isVisible", 8))) return 0; Object n = Xp.callMethod(in, "getInsets", 8); return Math.max(1, ((Number) Xp.getObjectField(n, "bottom")).intValue()); } catch (Throwable t) { if (!sTypingSaid) { sTypingSaid = true; Health.caught(t); } return 0; } }
    private static boolean locked() { return ((KeyguardManager) PixelKit.sContext.getSystemService(Context.KEYGUARD_SERVICE)).isKeyguardLocked(); }

    private static void landed(DeskFly f, int where) throws Throwable {
        final PixelDesk d = sDesk; if (f != sFly || d == null) { if (f == sFly && where != DeskFly.OPEN) free(f); return; }
        if (where == DeskFly.OPEN) d.begin(); else if (where == DeskFly.CORNER) d.end(); else if (where == DeskFly.AWAY || where == DeskFly.FOLD || where == DeskFly.GONE) d.left(null); else { DeskGrip.back(); d.left(null); }
    }
    private static void free(DeskFly f) { DeskGrip.back(); DeskGrip.calm(); f.end(); if (sFly == f) sFly = null; if (sFly == null) mark(false); WATCH.run(); }

    private static Handler sTeller; private static volatile boolean sMarked;
    private static synchronized Handler teller() { if (sTeller == null) { android.os.HandlerThread t = new android.os.HandlerThread("PixelSuiteDeskTell", -4); t.start(); sTeller = new Handler(t.getLooper()); } return sTeller; }
    private static void mark(final boolean on) { sMarked = on; teller().post(new Runnable() { @Override public void run() { try { Settings.Secure.putInt(PixelKit.sContext.getContentResolver(), ON, sMarked ? 1 : 0); } catch (Throwable t) { Health.problem(ID, "Home swipe", String.valueOf(t)); } } }); }

    private static volatile DeskArea sHomeArea; private static volatile boolean sOn; private static volatile Context sHome; private static volatile float[] sHomeSize;
    private static float[] homeSize() { float[] s = sHomeSize; return s == null ? homeMeasure() : s; }
    private static float[] homeMeasure() { android.util.DisplayMetrics m = new android.util.DisplayMetrics(); ((WindowManager) sHome.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(m); return sHomeSize = new float[]{m.widthPixels, m.heightPixels, m.density}; }
    private static int homeZone(MotionEvent e) { DeskArea a = sHomeArea; if (sHome == null || a == null || a.none()) return 0; if (e.getActionMasked() == MotionEvent.ACTION_DOWN) sHomeSize = null; float[] s = homeSize(); return Math.abs(a.zone(e.getRawX(), e.getRawY(), s[0], s[1], s[2])); }
    static boolean homeCorner(MotionEvent e) { int z = homeZone(e); return z == DeskArea.CORNER || z >= DeskArea.GRIP; }
    private static final DeskArea.Wait HOME = new DeskArea.Wait() { @Override DeskArea area() { return sHomeArea; } @Override float[] screen() { return homeSize(); } @Override boolean busy() { sHomeSize = null; return sOn; } @Override boolean takes(int zone) { return zone == DeskArea.CORNER || zone == DeskArea.BOTTOM || zone >= DeskArea.GRIP; } @Override void missed(int side) { FeedLinks.sendAsMe(sHome, new Intent(MISSED).setPackage("com.android.systemui").addFlags(Intent.FLAG_RECEIVER_FOREGROUND).putExtra("side", side)); } };
    static void launcher(final Context c, ClassLoader cl) {
        sHome = c; final Runnable read = new Runnable() { @Override public void run() { final android.content.ContentResolver r = c.getContentResolver(); try { sHomeArea = new DeskArea(new DeskArea.Reader() { @Override public int of(String key, int first) { return Settings.Secure.getInt(r, key, first); } }); sOn = sHomeArea.how != 0 && Settings.Secure.getInt(r, ON, 0) == 1; } catch (Throwable t) { sHomeArea = null; sOn = false; } } };
        for (final String name : new String[]{"touchInAssistantRegion", "isInSwipeUpTouchRegion"}) try { final boolean helper = name.startsWith("touch");
            if (Xp.hookAllMethods(Class.forName("com.android.quickstep.RotationTouchHelper", false, cl), name, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) {
                if (Boolean.TRUE.equals(p.getResult()) && p.args.length > 0 && p.args[0] instanceof MotionEvent && (sOn || helper && homeZone((MotionEvent) p.args[0]) != 0)) p.setResult(false);
            } }).isEmpty()) throw new NoSuchMethodException(name); else Health.solved("PixelDesk", "Assistant corner " + name);
        } catch (Throwable t) { Health.problem("PixelDesk", "Assistant corner " + name, "The launcher keeps the corners the Workspace needs: " + t); }
        try {
            Method in = null; for (String n : new String[]{"com.android.quickstep.TouchInteractionHandler", "com.android.quickstep.TouchInteractionService"}) if (in == null) try { for (Method m : Class.forName(n, false, cl).getDeclaredMethods()) if (m.getName().equals("onInputEvent") && m.getParameterTypes().length == 1 && m.getParameterTypes()[0] == InputEvent.class) in = m; } catch (ClassNotFoundException older) { continue; }
            if (in == null) throw new NoSuchMethodException("onInputEvent"); HOME.hook(in, null); Health.solved("PixelDesk", "Home swipe");
        } catch (Throwable t) { Health.problem("PixelDesk", "Home swipe", "The swipe home and the Workspace's swipe get in each other's way: " + t); }
        read.run(); android.database.ContentObserver o = new android.database.ContentObserver(new Handler(Looper.getMainLooper())) { @Override public void onChange(boolean self) { read.run(); } }; for (String k : DeskArea.KEYS) c.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(k), false, o); c.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(ON), false, o);
    }

    static void anew(final Context c, final ClassLoader cl) {
        final boolean[] there = {false}; final Runnable read = new Guarded() { @Override void go() {
            if (there[0] || Settings.Secure.getInt(c.getContentResolver(), KEY, 0) == 0) return; there[0] = true;
            try {
                int n = 0; for (String name : new String[]{"ActivityRecord", "AppCompatRecreateOnConfigChangePolicy"}) { Class<?> k; try { k = Class.forName("com.android.server.wm." + name, false, cl); } catch (ClassNotFoundException other) { continue; }
                    boolean has = false; for (Method m : k.getDeclaredMethods()) has |= m.getName().equals("shouldRelaunchLocked"); if (!has) continue;
                    n += Xp.hookAllMethods(k, "shouldRelaunchLocked", new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) {
                        if (!Boolean.FALSE.equals(p.getResult()) || p.args.length < 2 || !(p.args[1] instanceof Configuration)) return; Object app = p.thisObject.getClass().getName().endsWith("ActivityRecord") ? p.thisObject : Xp.getObjectField(p.thisObject, "mActivityRecord");
                        if (!Integer.valueOf(INSIDE).equals(Xp.callMethod(Xp.getObjectField(p.args[1], "windowConfiguration"), "getWindowingMode")) || Integer.valueOf(INSIDE).equals(Xp.callMethod(app, "getWindowingMode"))) return; int how = ((Number) Xp.getObjectField(Xp.getObjectField(app, "info"), "resizeMode")).intValue(); if (how > 0 && how < 5) return;
                        p.setResult(true); Health.solved(ID, "Full size again");
                    } }).size(); }

                int m = Xp.hookAllMethods(Class.forName("com.android.server.wm.ActivityRecord", false, cl), "getConfigurationChanges", new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) {
                    if (!Integer.valueOf(0).equals(p.getResult()) || p.args.length < 1 || !(p.args[0] instanceof Configuration) || !Integer.valueOf(INSIDE).equals(Xp.callMethod(Xp.getObjectField(p.args[0], "windowConfiguration"), "getWindowingMode")) || Integer.valueOf(INSIDE).equals(Xp.callMethod(p.thisObject, "getWindowingMode"))) return;
                    int how = ((Number) Xp.getObjectField(Xp.getObjectField(p.thisObject, "info"), "resizeMode")).intValue(); if (how > 0 && how < 5) return; p.setResult(android.content.pm.ActivityInfo.CONFIG_SCREEN_SIZE);
                } }).size(); if (m == 0) throw new NoSuchMethodException("getConfigurationChanges");
                if (n == 0) throw new NoSuchMethodException("shouldRelaunchLocked"); Health.solved(ID, "Full size again");
            } catch (Throwable t) { Health.problem(ID, "Full size again", "Parts of some apps keep their small size after the Workspace: " + t); }
        } }; read.run();
        c.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(KEY), false, new android.database.ContentObserver(new Handler(Looper.getMainLooper())) { @Override public void onChange(boolean self) { read.run(); } });
    }

    static void open() { hands().post(new Guarded() { @Override void go() { if (PixelKit.value(KEY) == 0 || sDesk != null || sFly != null || locked()) return; size(); sWant = DeskSets.from(PixelKit.sContext, DeskSets.BUTTON); Bg.handler().post(NEXT); DeskArea a = area(); int all = a.grips | a.arcs, side = a.how == 2 || a.how == 4 && all == 2 ? 1 : -1; DeskFly f = make(side, a.gripped(side), !a.gripped(side) && a.arced(side)); f.set = sWant; start(f); f.fly(DeskFly.OPEN); } }); }
    private static void start(final DeskFly f) {
        sFly = f; mark(true); WATCH.run(); hands().postDelayed(new Runnable() { @Override public void run() { if (sFly == f) DeskGrip.away(f.whose()); } }, 17);
        MAIN.postAtFrontOfQueue(new Guarded() { @Override void go() throws Throwable {
            if (sFly != f) return; Object bubbles = PixelBubbles.controller();
            try { if (bubbles == null) throw new IllegalStateException("The window tools weren't found"); hook(); PixelDesk d = new PixelDesk(PixelKit.sContext, bubbles, f); sDesk = d; if (d.show()) Health.solved(ID, "Open"); }
            catch (Throwable t) { PixelDesk d = sDesk; sDesk = null; free(f); if (d != null) { d.closing = true; try { d.leave(null); } catch (Throwable more) { Health.caught(more); } if (d.added) { d.added = false; d.windows.removeViewImmediate(d); } } Health.problem(ID, "Open", String.valueOf(t)); }
        } });
    }

    private static volatile ArrayList<App> sNext; private static volatile long sNextAt; private static volatile int sWant = 1, sNextSet;
    private static final Runnable NEXT = new Guarded() { @Override void go() { final int set = sWant; ArrayList<App> all = find(PixelKit.sContext, set); sNextSet = set; sNext = all; sNextAt = SystemClock.uptimeMillis(); } };
    private static boolean sPictureSaid;

    private static android.graphics.Bitmap picture(int task, boolean now, int[] top) { return picture(task, now, false, top); }
    private static android.graphics.Bitmap picture(int task, boolean now, boolean keep, int[] top) {
        try {
            Object shot;
            try { Class<?> k = Class.forName("android.window.TaskSnapshotManager"); Object m = Xp.callStaticMethod(k, "getInstance"); shot = now ? Xp.callMethod(m, "takeTaskSnapshot", task, keep) : Xp.callMethod(m, "getTaskSnapshot", task, 1); if (shot == null && !now) shot = Xp.callMethod(m, "getTaskSnapshot", task, 2); }
            catch (ClassNotFoundException older) { Object m = Xp.callStaticMethod(Class.forName("android.app.ActivityTaskManager"), "getService"); shot = now ? Xp.callMethod(m, "takeTaskSnapshot", task, keep) : Xp.callMethod(m, "getTaskSnapshot", task, false); }
            if (shot == null || !Boolean.TRUE.equals(Xp.callMethod(shot, "isRealSnapshot"))) { Health.trace("PixelDesk", "no picture of task " + task + (now ? " now" : "") + ": " + shot); return null; } Rect in = (Rect) Xp.callMethod(shot, "getContentInsets"); if (top != null && in != null) top[0] = in.top;
            boolean wraps = false; for (Method m : shot.getClass().getMethods()) if (m.getName().equals("wrapToBitmap") && m.getParameterTypes().length == 0) wraps = true;
            Object buffer = wraps ? null : Xp.callMethod(shot, "getHardwareBuffer"); android.graphics.Bitmap b = wraps ? (android.graphics.Bitmap) Xp.callMethod(shot, "wrapToBitmap") : buffer == null ? null : (android.graphics.Bitmap) Xp.callStaticMethod(android.graphics.Bitmap.class, "wrapHardwareBuffer", buffer, Xp.callMethod(shot, "getColorSpace"));
            if (b == null) throw new IllegalStateException("the picture is empty"); Health.solved(ID, "Pictures"); return b;
        } catch (Throwable t) { if (!keep && !sPictureSaid) { sPictureSaid = true; Health.problem(ID, "Pictures", "Apps open with their icon instead of their picture: " + t); } return null; }
    }
    static final class App { android.graphics.Bitmap shot; int top; Object control; View view; Cover cover; boolean ready; long since; Intent intent; String app, name; Drawable icon; int task = -1, was = -1, early; boolean asked, moved, again, strayed, first, half; int tries; SurfaceControl ground; ComponentName face;
        int place, home; boolean pinned, asleep;
        float x, y, k, round, vx, vy, vk, toX, toY, toK, stiff, damp; boolean going; volatile android.graphics.Bitmap soft; }

    static final class Panels {
        static final String KEY = "pixelsuite_desk_apps", BIG = "pixelsuite_desk_front";
        static java.util.TreeMap<Integer, String> parse(String v, int low) { java.util.TreeMap<Integer, String> all = new java.util.TreeMap<Integer, String>(); if (v != null) for (String one : v.split(",")) try { int cut = one.indexOf(':'), at = Integer.parseInt(one.substring(0, cut)); String app = one.substring(cut + 1); if (at >= low && at <= PLACES && !all.containsValue(app)) all.put(at, app); } catch (Throwable odd) { continue; } return all; }
        static String text(java.util.TreeMap<Integer, String> all) { StringBuilder b = new StringBuilder(); for (java.util.Map.Entry<Integer, String> e : all.entrySet()) b.append(b.length() == 0 ? "" : ",").append(e.getKey()).append(':').append(e.getValue()); return b.toString(); }
        static java.util.TreeMap<Integer, String> read(Context c, int set) {
            String v = Settings.Secure.getString(c.getContentResolver(), DeskSets.key(KEY, set)); if (v != null || set > 1) return parse(v, 1);
            java.util.TreeMap<Integer, String> pins = Pins.read(c, 1), all = new java.util.TreeMap<Integer, String>(pins); String big = all.remove(0); if (big != null) for (int i = 1; i <= PLACES; i++) if (!all.containsKey(i)) { all.put(i, big); break; }
            write(c, 1, all); if (!pins.isEmpty()) Pins.write(c, 1, all); return all;
        }
        static void write(Context c, int set, java.util.TreeMap<Integer, String> all) { final String v = text(all), key = DeskSets.key(KEY, set); sNext = null; if (Settings.Secure.putString(c.getContentResolver(), key, v) && v.equals(Settings.Secure.getString(c.getContentResolver(), key))) Health.solved(ID, "Your apps"); else Health.problem(ID, "Your apps", "The apps you put in the Workspace couldn't be saved"); }
    }
    static final class Pins {
        static final String KEY = "pixelsuite_desk_pins";
        static java.util.TreeMap<Integer, String> read(Context c, int set) { return Panels.parse(Settings.Secure.getString(c.getContentResolver(), DeskSets.key(KEY, set)), 0); }
        static void write(final Context c, int set, java.util.TreeMap<Integer, String> all) { final String v = Panels.text(all), key = DeskSets.key(KEY, set); sNext = null; if (Settings.Secure.putString(c.getContentResolver(), key, v) && v.equals(Settings.Secure.getString(c.getContentResolver(), key))) Health.solved(ID, "Pins"); else Health.problem(ID, "Pins", "A pinned app couldn't be saved"); }
    }

    private final Object controller, organizer; private final Executor direct = new Executor() { @Override public void execute(Runnable r) { MAIN.post(r); } }; private final ArrayList<App> apps = new ArrayList<App>(); private final HashSet<String> used = new HashSet<String>(); private final WindowManager windows; private final float d; private final Rect big = new Rect(), screen = new Rect(); private final Rect[] small = new Rect[4];
    private final FrameLayout below, stage, over; private final LinearLayout bar; private final ImageView[] add = new ImageView[4]; private volatile DeskPick picker; private boolean closing;
    private final DeskFly fly; private int set, made;
    private PixelDesk(Context c, Object bubbles, DeskFly f) {
        super(c); fly = f; set = f.set; controller = Xp.getObjectField(bubbles, "mTaskViewController"); organizer = Xp.getObjectField(bubbles, "mTaskOrganizer"); windows = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE); d = c.getResources().getDisplayMetrics().density;
        setBackgroundColor(Color.BLACK); below = new FrameLayout(c); stage = new FrameLayout(c); over = new FrameLayout(c); bar = new LinearLayout(c); addView(below, new LayoutParams(-1, -1)); addView(stage, new LayoutParams(-1, -1)); addView(over, new LayoutParams(-1, -1)); setLayoutDirection(LAYOUT_DIRECTION_LTR);
    }
    private boolean owns(Object control) { for (App a : new ArrayList<App>(apps)) if (a.control == control) return true; return false; }
    Rect bounds() { return new Rect(big); }

    private static final int TITLE = 42;
    private static Rect[] slots(int w, int h, float d) {
        int gap = Math.round(12 * d), top = Math.round((44 + TITLE) * d), head = Math.round(48 * d); Rect[] all = new Rect[DeskFly.PARTS]; Rect big;
        if (h > w) {
            int sw = (w - 5 * gap) / 4, bw = w - 2 * gap, sh, bh = h - top - head - 3 * gap - Math.round(30 * d); sh = Math.round(bh * (sw / (float) bw) / (1 + sw / (float) bw)); bh -= sh; sh = Math.round(sw * bh / (float) bw);
            big = new Rect(gap, top + head, gap + bw, top + head + bh); for (int i = 0; i < 4; i++) all[i + 1] = new Rect(gap + i * (sw + gap), big.bottom + gap, gap + i * (sw + gap) + sw, big.bottom + gap + sh);
        } else {
            int side = Math.round(40 * d), bh = h - head - 3 * gap - Math.round(18 * d), sh = (bh - 3 * gap) / 4, bw = w - 2 * side - gap; int sw = Math.round(sh * bw / (float) bh); sw = Math.round(sw / (1 + sh / (float) bh)); bw -= sw; sh = Math.round(sw * bh / (float) bw);
            big = new Rect(side, gap + head, side + bw, gap + head + bh); int step = sh + (bh - 4 * sh) / 3; for (int i = 0; i < 4; i++) all[i + 1] = new Rect(big.right + gap, big.top + i * step, big.right + gap + sw, big.top + i * step + sh);
        }
        all[0] = big; all[DeskFly.HEAD] = new Rect(big.left, big.top - head - (h > w ? Math.round(TITLE * d) : 0), big.right, big.top - Math.round(4 * d)); return all;
    }
    private void measure() { android.util.DisplayMetrics m = new android.util.DisplayMetrics(); windows.getDefaultDisplay().getRealMetrics(m); screen.set(0, 0, m.widthPixels, m.heightPixels); Rect[] all = slots(m.widthPixels, m.heightPixels, d); big.set(all[0]); for (int i = 0; i < 4; i++) small[i] = all[i + 1]; }

    private boolean show() throws Throwable {
        measure(); ArrayList<App> found = sNext; if (found == null || sNextSet != set || SystemClock.uptimeMillis() - sNextAt > 4000) found = find(getContext(), set); sNext = null; apps.addAll(found); came(); up = at(0);
        WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, -1, 2038, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        Xp.callMethod(p, "setTrustedOverlay"); Xp.callMethod(p, "setFitInsetsTypes", 0); p.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING; p.screenOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LOCKED; p.setTitle("PixelSuiteDesk"); PixelCrop.smooth(p); p.packageName = getContext().getPackageName(); p.windowAnimations = 0; p.layoutInDisplayCutoutMode = 3; Xp.setObjectField(p, "privateFlags", ((Number) Xp.getObjectField(p, "privateFlags")).intValue() | 16 | 64);
        chrome(); for (App a : apps) cover(a); place(false); region();
        getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() { @Override public boolean onPreDraw() { getViewTreeObserver().removeOnPreDrawListener(this); try { fly.give((SurfaceControl) Xp.callMethod(Xp.callMethod(PixelDesk.this, "getViewRootImpl"), "getSurfaceControl")); Health.solved(ID, "Bloom"); } catch (Throwable t) { Health.problem(ID, "Bloom", "The Workspace can't move as one picture: " + t); } return true; } });
        windows.addView(this, p); added = true; App now = null; for (App a : apps) if (a.first) now = a; final int user = front() == 2 || now == null ? -1 : now.was; final long from = SystemClock.uptimeMillis();
        for (final App a : new ArrayList<App>(apps)) Bg.handler().post(new Guarded() { @Override void go() { if (closing) return; final int[] top = {0}; final android.graphics.Bitmap b = a.was <= 0 ? null : picture(a.was, a.was == user, top); soften(a, b, top[0]); if (b != null) MAIN.post(new Guarded() { @Override void go() { a.shot = b; a.top = top[0]; if (a.cover != null) a.cover.show(b, top[0]); } }); } });
        return true;
    }

    private int came; private Object under;

    private int[] pair; private Object split() throws Throwable { Object lazy = Xp.getObjectField(PixelBubbles.controller(), "mSplitScreenController"); Object one = lazy == null ? null : Xp.callMethod(lazy, "get"); return one instanceof java.util.Optional ? ((java.util.Optional<?>) one).orElse(null) : one; }
    private boolean paired() {
        try {
            Object all = split(); if (all == null || !Boolean.TRUE.equals(Xp.callMethod(all, "isSplitScreenVisible"))) return false; Object stage = Xp.getObjectField(all, "mStageCoordinator"); int at = (Integer) Xp.getObjectField(stage, "mSideStagePosition"), a = (Integer) Xp.callMethod(stage, "getTaskId", at), b = (Integer) Xp.callMethod(stage, "getTaskId", 1 - at); if (a <= 0 || b <= 0) return false;
            pair = new int[]{a, b, (Integer) Xp.callMethod(Xp.getObjectField(stage, "mSplitLayout"), "calculateCurrentSnapPosition"), at}; came = a; return true;
        } catch (Throwable t) { Health.trace("PixelDesk", "split screen isn't known here: " + t); return false; }
    }
    private void again(final int[] two, final int turn, final Runnable there) throws Throwable {
        final Object all = split(); Method start = null; for (Method m : all.getClass().getMethods()) if (m.getName().equals("startTasks") && m.getParameterTypes().length == 8 && m.getParameterTypes()[1] == android.os.Bundle.class && m.getParameterTypes()[2] == int.class) start = m; if (start == null) throw new NoSuchMethodException("startTasks"); start.setAccessible(true);
        Object info = Xp.callMethod(organizer, "getRunningTaskInfo", two[0]); while (info != null) { under = Xp.getObjectField(info, "token"); int up = (Integer) Xp.getObjectField(info, "parentTaskId"); info = up <= 0 ? null : Xp.callMethod(organizer, "getRunningTaskInfo", up); }
        home = false; final Method go = start; final long from = SystemClock.uptimeMillis(); final java.util.concurrent.atomic.AtomicLong off = new java.util.concurrent.atomic.AtomicLong(); calm(new Guarded() { @Override void go() throws Throwable { if (off.get() != 0 || turn != turns) return; off.set(SystemClock.uptimeMillis()); go.invoke(all, two[0], null, two[1], null, two[3], two[2], null, null); } });
        MAIN.postDelayed(new Guarded() { @Override void go() { if (turn != turns) { there.run(); return; } boolean on; try { on = off.get() != 0 && (Boolean.TRUE.equals(Xp.callMethod(all, "isSplitScreenVisible")) || seen(two[0], true) && seen(two[1], true)); } catch (Throwable t) { on = true; } if (!on && SystemClock.uptimeMillis() - (off.get() == 0 ? from + 500 : off.get()) <= 600) { MAIN.postDelayed(this, 16); return; } if (on) { MAIN.postDelayed(there, 90); stays(two); Health.solved(ID, "Back to your app"); return; }
            Health.problem(ID, "Split screen", "Two apps in split screen didn't come back after the Workspace"); if (seen(two[0], false) || seen(two[1], false)) { there.run(); return; } try { Object t = Xp.newInstance(Class.forName("android.window.WindowContainerTransaction")); Xp.callMethod(t, "reorder", Xp.getObjectField(Xp.callMethod(organizer, "getRunningTaskInfo", two[0]), "token"), true, true); quietly(t, () -> MAIN.postAtFrontOfQueue(there)); } catch (Throwable t) { there.run(); } } }, 60);
    }
    private void came() { DeskBack.fresh(); if (paired()) return; try { for (ActivityManager.RunningTaskInfo t : ((ActivityManager) getContext().getSystemService(Context.ACTIVITY_SERVICE)).getRunningTasks(8)) { if (!Integer.valueOf(1).equals(Xp.callMethod(t, "getWindowingMode"))) continue; if (Integer.valueOf(1).equals(Xp.callMethod(t, "getActivityType"))) came = t.id; return; } } catch (Throwable t) { Health.problem(ID, "Back to your app", "Back in the Workspace goes to the home screen: " + t); } }

    private void backs() { if (closing) return; fly.there(false); fly.fly(DeskFly.FOLD); fold(true); }

    private boolean folding; private int turns; private final ArrayList<App> lent = new ArrayList<App>();
    private void fold(boolean all) { if (closing) return; if (!folding) { folding = true; bring(); } if (all) { shut(); hush(); if (behind) early(); } }
    private boolean behind;
    private void bring() {
        behind = false; final int turn = ++turns; final Runnable there = new Runnable() { @Override public void run() { fly.there(true); if (turn == turns) { behind = true; if (closing) early(); } Health.solved(ID, "Closing in reverse"); } }; under = null; lent.clear(); if (came <= 0) { there.run(); return; }
        try {
            boolean left = false; if (pair != null) { boolean a = known(pair[0]), b = known(pair[1]); if (a && b) { both(turn, there); return; } came = a ? pair[0] : b ? pair[1] : 0; pair = null; if (came == 0) { there.run(); return; } left = true; }
            for (App a : apps) if (id(a) == came) { ArrayList<App> one = new ArrayList<App>(); one.add(a); free(one, turn, there, there); return; }
            if (left) {
                Object info = Xp.callMethod(organizer, "getRunningTaskInfo", came), t = Xp.newInstance(Class.forName("android.window.WindowContainerTransaction")); under = Xp.getObjectField(info, "token"); home = false; if ((Integer) Xp.getObjectField(info, "parentTaskId") > 0) Xp.callMethod(t, "reparent", under, null, true);
                edit(t, under, null); Xp.callMethod(t, "reorder", under, true, true); quietly(t, () -> MAIN.postAtFrontOfQueue(there)); Health.solved(ID, "Back to your app"); return;
            }
            Object token = null; for (ActivityManager.RunningTaskInfo t : ((ActivityManager) getContext().getSystemService(Context.ACTIVITY_SERVICE)).getRunningTasks(60)) if (t.id == came && !Integer.valueOf(INSIDE).equals(Xp.callMethod(t, "getWindowingMode"))) token = Xp.getObjectField(t, "token");
            if (token == null) { there.run(); return; }
            home = false; under = token; Object t = Xp.newInstance(Class.forName("android.window.WindowContainerTransaction")); Xp.callMethod(t, "reorder", token, true, true); quietly(t, () -> MAIN.postAtFrontOfQueue(there)); Health.solved(ID, "Back to your app");
        } catch (Throwable t) { Health.problem(ID, "Back to your app", "Back in the Workspace goes to the home screen: " + t); there.run(); }
    }

    private void calm(final Runnable what) throws Throwable {
        final Executor shell = (Executor) Xp.callMethod(organizer, "getExecutor"); final Object all = Xp.getObjectField(moves(), "mTransitions"); final long soon = Math.max(0, homeAt + 120 - SystemClock.uptimeMillis());
        MAIN.postDelayed(new Guarded() { @Override void go() { shell.execute(new Guarded() { @Override void go() { try { Xp.callMethod(all, "runOnIdle", what); } catch (Throwable older) { what.run(); } } }); } }, soon);
        MAIN.postDelayed(new Guarded() { @Override void go() { shell.execute(what); } }, soon + 480);
    }

    private void stays(final int[] two) {
        MAIN.postDelayed(new Guarded() { @Override void go() { if (sDesk != null && sDesk != PixelDesk.this || !known(two[0]) || !known(two[1])) return; if (half(two[0]) && half(two[1])) Health.solved(ID, "Split screen"); else Health.problem(ID, "Split screen", "Two apps in split screen came back, and one of them left again"); } }, 900);
    }
    private boolean half(int task) { Object info = Xp.callMethod(organizer, "getRunningTaskInfo", task); return info != null && Integer.valueOf(6).equals(Xp.callMethod(info, "getWindowingMode")); }

    private boolean seen(int task, boolean half) { Object info = Xp.callMethod(organizer, "getRunningTaskInfo", task); return info != null && Boolean.TRUE.equals(Xp.getObjectField(info, "isVisible")) && (!half || Integer.valueOf(6).equals(Xp.callMethod(info, "getWindowingMode"))); }
    private boolean known(int task) { try { return Xp.callMethod(organizer, "getRunningTaskInfo", task) != null; } catch (Throwable t) { return true; } }

    private void both(final int turn, final Runnable there) throws Throwable {
        if (turn != turns) { there.run(); return; }
        ArrayList<App> some = new ArrayList<App>(); for (App a : apps) if (a.control != null && (id(a) == pair[0] || id(a) == pair[1])) some.add(a);
        if (!some.isEmpty()) { free(some, turn, there, new Runnable() { @Override public void run() { try { both(turn, there); } catch (Throwable t) { Health.problem(ID, "Split screen", "Two apps in split screen don't come back after the Workspace: " + t); there.run(); } } }); return; }
        again(pair, turn, there);
    }

    private static int id(App a) { return a.asleep ? 0 : a.task > 0 ? a.task : a.asked && a.moved && a.view != null ? a.was : 0; }
    private void free(final ArrayList<App> some, final int turn, final Runnable there, final Runnable then) {
        Bg.handler().postAtFrontOfQueue(new Runnable() { @Override public void run() {
            final int[][] top = new int[some.size()][1]; final android.graphics.Bitmap[] b = new android.graphics.Bitmap[some.size()]; for (int i = 0; i < b.length; i++) b[i] = some.get(i).task > 0 ? picture(some.get(i).task, true, top[i]) : null;
            MAIN.postAtFrontOfQueue(new Runnable() { @Override public void run() { if (turn != turns || !apps.containsAll(some)) return; try { lend(some, b, top, then); } catch (Throwable t) { Health.problem(ID, "Back to your app", "Closing the Workspace shows the home screen first: " + t); there.run(); } } });
        } });
    }

    private void lend(final ArrayList<App> some, android.graphics.Bitmap[] b, int[][] top, final Runnable there) throws Throwable {
        final Object[] tokens = new Object[some.size()], controls = new Object[some.size()]; final boolean[] arrived = new boolean[some.size()]; home = false;
        for (int i = 0; i < tokens.length; i++) {
            App a = some.get(i), n = new App(); n.app = a.app; n.name = a.name; n.icon = a.icon; n.intent = a.intent; n.face = a.face; n.place = a.place; n.home = a.home; n.pinned = a.pinned; n.was = id(a); n.soft = a.soft; n.shot = b[i] == null ? a.shot : b[i]; n.top = top[i][0];
            cover(n); sit(n, false); n.cover.setTranslationZ(2); if (a.cover != null) { stage.removeView(a.cover); a.cover = null; } apps.set(apps.indexOf(a), n); if (up == a) up = n; if (shown == a) shown = n;
            Object own = Xp.getObjectField(a.control, "mTaskToken"); tokens[i] = own != null ? own : Xp.getObjectField(Xp.callMethod(organizer, "getRunningTaskInfo", n.was), "token"); controls[i] = a.control; arrived[i] = own != null && a.task > 0; under = tokens[i]; lent.add(n);
        }
        inked(new Guarded() { @Override void go() throws Throwable {
            final boolean front = pair == null; Object t = Xp.newInstance(Class.forName("android.window.WindowContainerTransaction")), moves = moves();
            for (int i = 0; i < tokens.length; i++) { App a = some.get(i); if (a.view != null) a.view.setAlpha(0); edit(t, tokens[i], null); Xp.callMethod(t, "reorder", tokens[i], front, front); Xp.callMethod(moves, "unregisterTaskView", controls[i]); a.control = null; } Health.solved(ID, "Back to your app");

            quietly(t, () -> MAIN.postAtFrontOfQueue(() -> { for (int i = 0; i < arrived.length; i++) if (!front || !arrived[i]) letGo(some.get(i).view); there.run(); }));
            MAIN.postDelayed(new Guarded() { @Override void go() { for (int i = 0; i < arrived.length; i++) { App a = some.get(i); lift(a); if (a.view == null) continue; if (front && arrived[i]) letGo(a.view); stage.removeView(a.view); a.view = null; } } }, 420);
        } });
    }

    private static final String INK = "Pictures while closing";
    private void inked(final Runnable then) {
        final boolean[] once = {false}; try { Xp.callMethod(stage.getViewTreeObserver(), "registerFrameCommitCallback", new Runnable() { @Override public void run() { MAIN.postDelayed(new Runnable() { @Override public void run() { if (once[0]) return; once[0] = true; Health.solved(ID, INK); then.run(); } }, 34); } }); stage.invalidate(); } catch (Throwable t) { Health.caught(t); }
        MAIN.postDelayed(new Runnable() { @Override public void run() { if (once[0]) return; once[0] = true; Health.problem(ID, INK, "An app may be black for a moment while the Workspace closes"); then.run(); } }, 160);
    }
    private static void letGo(View v) { if (v != null) try { Xp.callMethod(v, "release"); } catch (Throwable x) { Health.caught(x); } }

    private void unfold() throws Throwable { if (closing || !folding) return; folding = false; turns++; if (under == null) return; ArrayList<App> back = new ArrayList<App>(lent); under = null; lent.clear(); goHome(); for (App n : back) if (n.view == null) make(n); }
    private boolean begun, added;

    private void begin() throws Throwable {
        if (begun || closing) return; begun = true; DeskPick.warm(getContext()); FeedBar.white(true); remember(); goHome();
        IntentFilter f = new IntentFilter("android.intent.action.CLOSE_SYSTEM_DIALOGS"); f.addAction(Intent.ACTION_SCREEN_OFF); Xp.callMethod(getContext(), "registerReceiver", mGone, f, null, MAIN, 2);
        for (final App a : new ArrayList<App>(apps)) MAIN.post(new Guarded() { @Override void go() throws Throwable { if (!closing && apps.contains(a) && a.view == null && !a.asleep) make(a); } });
        typing(false); sound();
    }

    private final class Cover extends View {
        private android.graphics.Bitmap shot; private int top; private float shown; boolean going; private final Drawable icon; private final android.graphics.Paint back = new android.graphics.Paint(1), paint = new android.graphics.Paint(3); private final android.graphics.RectF box = new android.graphics.RectF(); private final Rect from = new Rect();
        Cover(Context c, Drawable icon) { super(c); this.icon = icon == null || icon.getConstantState() == null ? icon : icon.getConstantState().newDrawable(); back.setColor(0xff1d1f24); setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), turn); } }); setClipToOutline(true); }
        private float turn = 24 * d; void round(float r) { turn = r; invalidateOutline(); }
        void show(android.graphics.Bitmap b, int top) { if (part(b)) return; shot = b; int id = getResources().getIdentifier("status_bar_height", "dimen", "android"); this.top = Math.max(0, Math.min(top, id == 0 ? b.getHeight() / 8 : getResources().getDimensionPixelSize(id))); android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(0, 1); a.setDuration(140); a.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(android.animation.ValueAnimator v) { shown = (Float) v.getAnimatedValue(); invalidate(); } }); a.start(); }
        void now(android.graphics.Bitmap b) { if (part(b)) return; shot = b; top = 0; shown = 1; invalidate(); }

        private boolean part(android.graphics.Bitmap b) { return b.getHeight() * (float) big.width() < 0.8f * b.getWidth() * big.height(); }

        void away() { android.animation.ValueAnimator a = android.animation.ValueAnimator.ofFloat(1, 0); a.setStartDelay(60); a.setDuration(300); a.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(android.animation.ValueAnimator v) { shown = (Float) v.getAnimatedValue(); if (shown <= 0) shot = null; invalidate(); } }); a.start(); }
        @Override protected void onDraw(android.graphics.Canvas c) {
            int w = getWidth(), h = getHeight(); c.drawRect(0, 0, w, h, back); if (shown < 1 && icon != null) { int n = w / 6; icon.setBounds(w / 2 - n, h / 2 - n, w / 2 + n, h / 2 + n); icon.setAlpha(Math.round(255 * (1 - shown))); icon.draw(c); }
            if (shot != null && shown > 0) { boolean whole = Math.abs(shot.getWidth() - screen.width()) < 4; float k = whole ? 1 : w / (float) shot.getWidth(); int wide = Math.min(shot.getWidth(), Math.round(w / k)), tall = Math.min(shot.getHeight() - top, Math.round(h / k)), left = whole && getResources().getConfiguration().getLayoutDirection() == LAYOUT_DIRECTION_RTL ? shot.getWidth() - wide : 0; from.set(left, top, left + wide, top + tall); box.set(0, 0, wide * k, tall * k); paint.setAlpha(Math.round(255 * shown)); c.drawBitmap(shot, from, box, paint); }
        }
    }
    private void cover(App a) { Cover c = new Cover(getContext(), a.icon); if (a.shot != null) c.now(a.shot); a.cover = c; a.round = 0; c.setPivotX(0); c.setPivotY(0); LayoutParams at = new LayoutParams(big.width(), big.height()); at.leftMargin = big.left; at.topMargin = big.top; stage.addView(c, at); }
    private void remember() { StringBuilder all = new StringBuilder(); for (App a : apps) used.add(a.app); for (String a : used) all.append(all.length() == 0 ? "" : ",").append(a); Settings.Secure.putString(getContext().getContentResolver(), LEFT, all.toString()); }
    private final BroadcastReceiver mGone = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) { if (closing) return; shut(); fly.vanish(); try { left(null); } catch (Throwable t) { Health.problem(ID, "Close", String.valueOf(t)); } } else if (!"dream".equals(i.getStringExtra("reason"))) close(null); } };

    static void tasks() { final PixelDesk d = sDesk; if (d == null || !d.home || d.closing) return; MAIN.removeCallbacks(OTHER); MAIN.postDelayed(OTHER, 60); }
    private static final Runnable OTHER = new Guarded() { @Override void go() throws Throwable {
        final PixelDesk d = sDesk; if (d == null || !d.home || d.closing || d.folding || d.swapping || SystemClock.uptimeMillis() - d.swapped < 1200) return; ActivityManager.RunningTaskInfo r = null;
        for (ActivityManager.RunningTaskInfo t : ((ActivityManager) d.getContext().getSystemService(Context.ACTIVITY_SERVICE)).getRunningTasks(12)) { boolean mine = false; for (App a : d.apps) if (a.task == t.id || a.was == t.id || a.asked && a.task == -1 && t.baseActivity != null && a.app.equals(t.baseActivity.getPackageName())) mine = true; if (!mine) { r = t; break; } }
        if (r == null || !Integer.valueOf(1).equals(Xp.callMethod(r, "getActivityType")) || !Integer.valueOf(1).equals(Xp.callMethod(r, "getWindowingMode")) || Boolean.FALSE.equals(Xp.getObjectField(r, "isVisible"))) return;
        d.other = true; d.shut(); d.aside(null); d.fly.fly(DeskFly.GONE);
    } };
    private boolean other;

    static final String ME = "io.github.roviandev.pixelsuite";
    private static ArrayList<App> find(Context c, int set) {
        ArrayList<App> apps = new ArrayList<App>(); ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE); PackageManager pm = c.getPackageManager(); java.util.TreeMap<Integer, String> pins = Pins.read(c, set); java.util.HashMap<String, App> mine = new java.util.HashMap<String, App>();
        for (java.util.Map.Entry<Integer, String> e : Panels.read(c, set).entrySet()) { Intent go = pm.getLaunchIntentForPackage(e.getValue()); App a = new App(); a.app = e.getValue(); a.intent = go; a.place = a.home = e.getKey(); a.pinned = pins.containsValue(a.app); if (go != null && label(pm, a)) { mine.put(a.app, a); apps.add(a); } }
        boolean first = true; HashSet<String> met = new HashSet<String>();
        if (!mine.isEmpty()) for (ActivityManager.RecentTaskInfo t : am.getRecentTasks(80, 0)) {
            if (t.baseIntent == null || t.baseIntent.getComponent() == null || ((Number) Xp.callMethod(t, "getActivityType")).intValue() > 1) continue; String app = t.baseIntent.getComponent().getPackageName(); boolean lead = first; first = false; App a = mine.get(app); if (a == null || !met.add(app)) continue;
            a.was = t.id > 0 ? t.id : t.persistentId; a.face = (ComponentName) Xp.getObjectField(t, "topActivity"); a.first = lead;
        }
        int big = Settings.Secure.getInt(c.getContentResolver(), DeskSets.key(Panels.BIG, set), 0); for (App a : apps) if (a.home == big) a.place = 0; return apps;
    }
    private static boolean label(PackageManager pm, App a) { try { a.icon = pm.getApplicationIcon(a.app); a.name = String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(a.app, 0))); return true; } catch (Throwable gone) { return false; } }

    private void make(final App a) throws Throwable {
        Object control = Xp.newInstance(Class.forName(CONTROL, false, sLoader), getContext(), organizer, controller); a.control = control; final View v = (View) Xp.newInstance(Class.forName(VIEW, false, sLoader), getContext(), controller, control, MAIN); a.view = v;
        final Class<?> listener = Class.forName(VIEW + "$Listener", false, sLoader);
        Xp.callMethod(v, "setListener", direct, Proxy.newProxyInstance(sLoader, new Class<?>[]{listener}, new InvocationHandler() { @Override public Object invoke(Object proxy, Method m, Object[] args) {
            if (m.getDeclaringClass() == Object.class) return m.getName().equals("equals") ? (Object) (proxy == args[0]) : m.getName().equals("hashCode") ? (Object) System.identityHashCode(proxy) : "PixelDesk";
            try { told(a, m.getName(), args); } catch (Throwable t) { Health.problem(ID, m.getName(), String.valueOf(t)); } return null;
        } }));
        try { Xp.callMethod(v, "setCornerRadius", 24 * d); Health.solved(ID, "Round corners"); } catch (Throwable t) { Health.problem(ID, "Round corners", "The apps in the Workspace have square corners: " + t); }
        a.round = 0; v.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View w, Outline o) { o.setRoundRect(0, 0, w.getWidth(), w.getHeight(), a.round); } }); v.setClipToOutline(true);
        LayoutParams at = new LayoutParams(big.width(), big.height()); at.leftMargin = big.left; at.topMargin = big.top; v.setPivotX(0); v.setPivotY(0); stage.addView(v, 0, at); set(a);
        v.addOnAttachStateChangeListener(new OnAttachStateChangeListener() { @Override public void onViewAttachedToWindow(View x) { quiet(v); } @Override public void onViewDetachedFromWindow(View x) { } }); quiet(v);
    }
    private void quiet(final View v) { post(new Guarded() { @Override void go() { if (v.isAttachedToWindow()) Xp.callMethod(v.getViewTreeObserver(), "removeOnComputeInternalInsetsListener", v); requestLayout(); } }); }
    private void told(final App a, String what, Object[] args) throws Throwable {
        if (!what.equals("onInitialized") && !apps.contains(a)) return;
        if (what.equals("onInitialized")) { a.ready = true; ground(a); pump(); }
        else if (what.equals("onTaskCreated")) { a.task = (Integer) args[0]; Health.solved(ID, "Apps open here"); if (a.half) Health.solved(ID, HALF); change(a, true); uncover(a); pump(); }
        else if (what.equals("onTaskVisibilityChanged") && a.task == -1 && a.asked && Boolean.TRUE.equals(args[1])) { a.task = (Integer) args[0]; uncover(a); pump(); }
        else if (what.equals("onBackPressedOnTaskRoot")) { if (picker != null) picker.leave(); else if (a.place == 0 || DeskBack.just()) backs(); }
        else if (what.equals("onTaskVisibilityChanged") && Boolean.FALSE.equals(args[1]) && a.place == 0 && a.task == (Integer) args[0] && begun && !swapping && DeskBack.just()) backs();
        else if (what.equals("onTaskRemovalStarted")) { a.task = -1; if (closing) return; if (a.place == 0 && begun && DeskBack.just()) { backs(); return; }
            final boolean early = a.asked && a.since > 0 && SystemClock.uptimeMillis() - a.since < 3500 && a.early++ == 0; sleep(a, false);
            if (early) MAIN.postDelayed(new Guarded() { @Override void go() { if (closing || !a.asleep || !apps.contains(a)) return; Health.trace("PixelDesk", a.app + " closed itself while it started, it's started once more"); wake(a); } }, 380);
        }
    }

    private void ground(App a) {
        try {
            SurfaceControl under = (SurfaceControl) Xp.callMethod(a.view, "getSurfaceControl"); if (under == null) return; Object b = Class.forName("android.view.SurfaceControl$Builder").getConstructor().newInstance(); Xp.callMethod(b, "setName", "PixelSuiteDeskGround"); Xp.callMethod(b, "setColorLayer"); Xp.callMethod(b, "setParent", under); SurfaceControl black = (SurfaceControl) Xp.callMethod(b, "build");
            SurfaceControl.Transaction t = new SurfaceControl.Transaction(); Xp.callMethod(t, "setColor", black, new float[]{0, 0, 0}); Xp.callMethod(t, "setLayer", black, -100); Xp.callMethod(t, "setCrop", black, new Rect(0, 0, big.width(), big.height())); Xp.callMethod(t, "show", black); t.apply(); t.close(); a.ground = black;
        } catch (Throwable x) { Health.trace("PixelDesk", "no black under an app: " + x); }
    }
    private static void lift(App a) { SurfaceControl g = a.ground; a.ground = null; if (g != null) try { SurfaceControl.Transaction t = new SurfaceControl.Transaction(); Xp.callMethod(t, "remove", g); t.apply(); t.close(); } catch (Throwable x) { Health.caught(x); } }

    private boolean home; private long homeAt;
    private int front() { List<ActivityManager.RunningTaskInfo> t = ((ActivityManager) getContext().getSystemService(Context.ACTIVITY_SERVICE)).getRunningTasks(1); return t.isEmpty() ? 0 : (Integer) Xp.callMethod(t.get(0), "getActivityType"); }
    private void toHome() { if (front() != 2) getContext().startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), ActivityOptions.makeCustomAnimation(getContext(), 0, 0).toBundle()); }
    private void goHome() {
        homeAt = SystemClock.uptimeMillis(); toHome();
        MAIN.postDelayed(new Guarded() { @Override void go() throws Throwable { if (closing || folding) return; if (front() == 2 || SystemClock.uptimeMillis() - homeAt > 1500) { if (!home) { home = true; MAIN.postDelayed(this, 140); } else pump(); } else MAIN.postDelayed(this, 40); } }, 60);
    }

    private void uncover(final App a) {
        final Cover c = a.cover; if (c == null || c.going) return; c.going = true; final long from = SystemClock.uptimeMillis(); final int task = a.task;
        Bg.handler().postDelayed(new Runnable() { @Override public void run() {
            if (closing) return; if (SystemClock.uptimeMillis() - from < 4000 && (SPLASH.contains(task) || (!a.moved || a.strayed) && !drawn(task))) { Bg.handler().postDelayed(this, 90); return; }
            MAIN.postDelayed(new Runnable() { @Override public void run() { android.animation.ObjectAnimator o = android.animation.ObjectAnimator.ofFloat(c, "alpha", 1, 0); o.setDuration(170); o.addListener(new android.animation.AnimatorListenerAdapter() { @Override public void onAnimationEnd(android.animation.Animator v) { if (a.cover == c) a.cover = null; a.shot = null; stage.removeView(c); requestLayout(); fresh(a); } }); o.start(); } }, Math.max(0, 140 - (SystemClock.uptimeMillis() - from)));
        } }, a.moved ? 60 : 90);
    }
    private static final java.util.Set<Integer> SPLASH = Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<Integer, Boolean>());
    private static boolean drawn(int task) { try { Object shot; try { shot = Xp.callMethod(Xp.callStaticMethod(Class.forName("android.window.TaskSnapshotManager"), "getInstance"), "takeTaskSnapshot", task, false); } catch (ClassNotFoundException older) { shot = Xp.callMethod(Xp.callStaticMethod(Class.forName("android.app.ActivityTaskManager"), "getService"), "takeTaskSnapshot", task, false); } return shot != null && Boolean.TRUE.equals(Xp.callMethod(shot, "isRealSnapshot")); } catch (Throwable t) { return true; } }

    private void pump() throws Throwable {
        if (closing || !home) return; long now = SystemClock.uptimeMillis();
        for (App a : new ArrayList<App>(apps)) if (a.asked && a.task == -1) { Object token = a.control == null ? null : Xp.getObjectField(a.control, "mTaskToken"); if (now - a.since < 900 && !missed(a) && !(a.strayed && token != null)) return;
            if (token != null) { Object info = Xp.getObjectField(a.control, "mTaskInfo"); a.task = info == null ? a.was : (Integer) Xp.getObjectField(info, "taskId"); change(a, true); uncover(a); continue; }
            if (a.half) { a.half = false; Health.problem(ID, HALF, a.app + " came out of split screen and didn't reach its place in the Workspace at once"); } int lost = a.tries >= 3 ? 0 : stray(a); if (lost > 0) { a.tries++; Health.trace("PixelDesk", a.app + " opened beside its window and is put into a new one"); renew(a, lost); return; } if (now - a.since < 2500) { again(500); return; }
            if (!a.again) { a.again = true; a.since = now; Health.trace("PixelDesk", a.app + " gets a second try" + (a.moved ? " as a new start" : "")); if (a.moved) { a.moved = false; again(a); } else fresh(a, new Intent(a.intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)); again(950); return; } Health.trace("PixelDesk", a.app + " didn't open in the workspace"); Health.problem(ID, "Apps open here", a.app + " didn't open in the Workspace"); sleep(a, false); back(null, false); if (closing) return; }
        ArrayList<App> order = new ArrayList<App>(apps); Collections.sort(order, new Comparator<App>() { @Override public int compare(App a, App b) { return a.place == 0 ? -1 : b.place == 0 ? 1 : b.place - a.place; } });
        for (App a : order) if (!a.asked && !a.asleep) { if (a.ready) { a.since = now; start(a); again(170); again(950); } return; }
        focus(); soonRemind();
    }
    private void again(int ms) { MAIN.postDelayed(new Guarded() { @Override void go() throws Throwable { pump(); } }, ms); }

    private boolean missed(App a) { try { return Boolean.TRUE.equals(Xp.getObjectField(a.control, "mTaskNotFound")); } catch (Throwable other) { return false; } }
    private void renew(App a, int task) throws Throwable { View v = a.view; a.view = null; a.control = null; a.asked = a.moved = a.again = a.ready = false; a.strayed = true; a.task = -1; a.was = task; a.since = 0; if (a.cover == null) { cover(a); set(a); } let(a, v);
        Object known = Xp.callMethod(Xp.getObjectField(organizer, "mTasks"), "get", task), t = Xp.newInstance(Class.forName("android.window.WindowContainerTransaction")); Xp.callMethod(t, "reorder", Xp.getObjectField(Xp.callMethod(known, "getTaskInfo"), "token"), false); Xp.callMethod(organizer, "applyTransaction", t); make(a); }
    private int stray(App a) { for (ActivityManager.RunningTaskInfo r : ((ActivityManager) getContext().getSystemService(Context.ACTIVITY_SERVICE)).getRunningTasks(40)) if (r.baseActivity != null && a.app.equals(r.baseActivity.getPackageName()) && Integer.valueOf(INSIDE).equals(Xp.callMethod(r, "getWindowingMode")) && Xp.callMethod(Xp.getObjectField(organizer, "mTasks"), "get", r.id) != null) return r.id; return 0; }

    static PixelDesk active() { PixelDesk d = sDesk; return d == null || d.closing || !d.begun ? null : d; }
    int large() { App a = at(0); return a == null || a.asleep ? 0 : a.task; }
    boolean busy() { return picker != null || naming || sKeysUp || folding || swapping; }
    void leaves() { MAIN.postAtFrontOfQueue(new Guarded() { @Override void go() { if (!closing && picker == null && !naming) backs(); } }); }
    void refocus() { MAIN.postAtFrontOfQueue(new Guarded() { @Override void go() { focus(); } }); }
    boolean elsewhere(int large) throws Throwable { Object now = Xp.callMethod(Xp.callStaticMethod(Class.forName("android.app.ActivityTaskManager"), "getService"), "getFocusedRootTaskInfo"); if (now == null) return false; int id = (Integer) Xp.getObjectField(now, "taskId"); if (id == large) return false; for (App a : apps) if (a.task == id) return true; return false; }
    private void focus() { final App front = at(0); if (closing || front == null || front.task <= 0) return; Bg.handler().post(new Runnable() { @Override public void run() { if (closing || at(0) != front) return; try { Xp.callMethod(Xp.callStaticMethod(Class.forName("android.app.ActivityTaskManager"), "getService"), "setFocusedTask", front.task); } catch (Throwable t) { Health.problem(ID, "Focus", String.valueOf(t)); } } }); }
    private void start(App a) throws Throwable {
        if (a.asked || closing) return; a.asked = true; remember(); Intent go = new Intent(a.intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        if (a.was > 0 && Xp.callMethod(Xp.getObjectField(organizer, "mTasks"), "get", a.was) != null && alive(a)) { a.moved = true; move(a); return; }
        if (a.was > 0 && !a.again) try { again(a); return; } catch (Throwable t) { Health.trace("PixelDesk", "a closed app opens fresh: " + t); }
        fresh(a, go);
    }

    private boolean alive(App a) { if (a.face == null) return true; try { android.content.pm.PackageManager all = getContext().getPackageManager(); String name; try { name = all.getActivityInfo(a.face, 0).processName; } catch (android.content.pm.PackageManager.NameNotFoundException off) { name = all.getApplicationInfo(a.face.getPackageName(), 0).processName; } for (ActivityManager.RunningAppProcessInfo p : ((ActivityManager) getContext().getSystemService(Context.ACTIVITY_SERVICE)).getRunningAppProcesses()) if (p.processName.equals(name)) return true; return false; } catch (Throwable t) { Health.caught(t); return true; } }
    private ActivityOptions options() { ActivityOptions o = ActivityOptions.makeCustomAnimation(getContext(), 0, 0); for (int mode : new int[]{3, 1}) try { Xp.callMethod(o, "setPendingIntentBackgroundActivityStartMode", mode); return o; } catch (Throwable older) { Health.caught(older); } return o; }

    private void fresh(App a, Intent go) throws Throwable {
        android.os.Bundle made = null; ActivityOptions mine = ActivityOptions.makeBasic(); for (int mode : new int[]{3, 1}) try { Xp.callMethod(mine, "setPendingIntentCreatorBackgroundActivityStartMode", mode); made = mine.toBundle(); break; } catch (Throwable older) { Health.caught(older); }
        Xp.callMethod(controller, "startActivity", a.control, PendingIntent.getActivity(getContext(), 0, go, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT, made), null, options(), bounds());
    }

    private void again(final App a) throws Throwable {
        final Object moves = moves(); final ActivityOptions o = options(); Xp.callMethod(moves, "prepareActivityOptions", o, bounds(), a.control); Object cookie = Xp.callMethod(o, "getLaunchCookie"); final Object binder = cookie == null ? null : Xp.getObjectField(cookie, "binder"); if (binder == null) throw new IllegalStateException("no launch cookie"); final Method start = into(moves);
        ((Executor) Xp.callMethod(organizer, "getExecutor")).execute(new Guarded() { @Override void go() throws Throwable { Object t = Xp.newInstance(Class.forName("android.window.WindowContainerTransaction")); Xp.callMethod(t, "startTask", a.was, o.toBundle()); start.invoke(moves, t, a.control, binder); } });
    }
    private static Method into(Object moves) throws NoSuchMethodException { for (Method m : moves.getClass().getDeclaredMethods()) if (m.getName().equals("startTaskView") && m.getParameterTypes().length == 3) { m.setAccessible(true); return m; } throw new NoSuchMethodException("startTaskView"); }

    private void move(final App a) {
        ((Executor) Xp.callMethod(organizer, "getExecutor")).execute(new Guarded() { @Override void go() throws Throwable {
            Object known = Xp.callMethod(Xp.getObjectField(organizer, "mTasks"), "get", a.was), info = Xp.callMethod(known, "getTaskInfo"), token = Xp.getObjectField(info, "token"), t = Xp.newInstance(Class.forName("android.window.WindowContainerTransaction"));
            out(a, t, info, token); Xp.callMethod(organizer, "addListenerForTaskId", a.control, a.was); edit(t, token, bounds()); Xp.callMethod(t, "reorder", token, true); Object moves = moves(); into(moves).invoke(moves, t, a.control, null);
        } });
    }

    private static final String HALF = "Apps from split screen";
    private static void out(App a, Object t, Object info, Object token) { a.half = false; try { if ((Integer) Xp.getObjectField(info, "parentTaskId") <= 0) return; Xp.callMethod(t, "reparent", token, null, true); a.half = true; } catch (Throwable x) { Health.problem(ID, HALF, "An app from split screen doesn't fill its place in the Workspace: " + x); } }
    private void change(App a, boolean in) throws Throwable { Object token = Xp.getObjectField(a.control, "mTaskToken"); if (token == null) return; Object t = Xp.newInstance(Class.forName("android.window.WindowContainerTransaction")); edit(t, token, in ? bounds() : null); Xp.callMethod(organizer, "applyTransaction", t); }
    private static void edit(Object t, Object token, Rect at) {
        boolean in = at != null;
        Xp.callMethod(t, "setWindowingMode", token, in ? INSIDE : FULL); Xp.callMethod(t, "setInterceptBackPressedOnTaskRoot", token, in); Xp.callMethod(t, "setTaskForceExcludedFromRecents", token, in); Xp.callMethod(t, "setDisablePip", token, in); Xp.callMethod(t, "setDisableLaunchAdjacent", token, in); Xp.callMethod(t, "setAlwaysOnTop", token, in);
        Xp.callMethod(t, "setFocusable", token, true); Xp.callMethod(t, "setBounds", token, in ? at : new Rect()); through(t, token, false);
    }

    private static void through(Object t, Object token, boolean on) { try { Xp.callMethod(t, "setForceTranslucent", token, on); if (on) Health.solved(ID, "Behind it"); } catch (Throwable x) { Health.problem(ID, "Behind it", "What's behind the Workspace may be black for a moment when it closes: " + x); } }
    private static long sBarsUntil; private static Object sBarsOf; private static Method sBarsHow; private static Object[] sBarsLast; private static final Object BARS = new Object();
    private static void bars() throws Throwable {
        int n = 0; for (final Method m : Class.forName("com.android.systemui.statusbar.CommandQueue", false, sLoader).getDeclaredMethods()) if (m.getName().equals("onSystemBarAttributesChanged") && !java.lang.reflect.Modifier.isAbstract(m.getModifiers()) && Xp.hookMethod(m, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
            synchronized (BARS) { if (sBarsUntil == 0 || !Integer.valueOf(0).equals(p.args[0])) return; if (SystemClock.uptimeMillis() > sBarsUntil) { sBarsUntil = 0; sBarsLast = null; return; } sBarsOf = p.thisObject; sBarsHow = m; sBarsLast = p.args.clone(); p.setResult(null); }
        } }) != null) n++;
        if (n == 0) throw new NoSuchMethodException("onSystemBarAttributesChanged"); Health.solved(ID, "Status bar");
    }

    private static void bars(boolean hold) {
        final Object[] last; final Object of; final Method how; synchronized (BARS) { if (hold) { sBarsUntil = SystemClock.uptimeMillis() + 1600; sBarsLast = null; return; } if (sBarsUntil == 0) return; sBarsUntil = 0; last = sBarsLast; of = sBarsOf; how = sBarsHow; sBarsLast = null; }
        if (last != null) try { how.setAccessible(true); how.invoke(of, last); } catch (Throwable t) { Health.problem(ID, "Status bar", "The status bar may keep the wrong color after the Workspace has closed: " + t); }
    }
    private static final Runnable BARS_FREE = new Runnable() { @Override public void run() { bars(false); } };
    private Object moves() throws Throwable { return Class.forName(MOVES, false, sLoader).isInstance(controller) ? controller : Xp.getObjectField(PixelBubbles.controller(), "mTaskViewTransitions"); }
    private Object house() { for (ActivityManager.RunningTaskInfo r : ((ActivityManager) getContext().getSystemService(Context.ACTIVITY_SERVICE)).getRunningTasks(40)) if (Integer.valueOf(2).equals(Xp.callMethod(r, "getActivityType"))) return Xp.getObjectField(r, "token"); return null; }

    private void leave(App front) throws Throwable { leave(front, null); }

    private void leave(App front, Runnable after) throws Throwable {
        final Object t = Xp.newInstance(Class.forName("android.window.WindowContainerTransaction")), moves = moves(), house = house(), now = front == null && (pair == null || under == null) ? ahead() : null; if (now != null && house != null && !now.equals(house)) opened = true; Object first = null; boolean any = false; final ArrayList<App> all = new ArrayList<App>();
        for (App a : apps) {
            Object token = a.control == null ? null : Xp.getObjectField(a.control, "mTaskToken"); if (front != null && a != front) { if (token != null) Xp.callMethod(t, "setFocusable", token, false); continue; } all.add(a); if (token == null) continue;
            edit(t, token, null); if (a == front) first = token; else Xp.callMethod(t, "reorder", token, false); any = true; Xp.callMethod(moves, "unregisterTaskView", a.control); a.control = null;
        }
        Object last = now != null ? now : under != null ? under : other || front != null ? null : house; if (last != null) Xp.callMethod(t, "reorder", last, true, true);
        if (first != null) { Xp.callMethod(t, "reorder", first, true); under = first; } if (any) quietly(t, after); if (first == null && front == null && !other && house == null) toHome(); if (!any && after != null) after.run();
        final String app = front == null ? null : front.app; if (front != null) { grown = true; if (first == null) { back(app, false); getContext().startActivity(new Intent(front.intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } }
        MAIN.postDelayed(new Guarded() { @Override void go() { for (App a : all) lift(a); for (App a : all) if (a.view != null) { View v = a.view; a.view = null; try { Xp.callMethod(v, "release"); } catch (Throwable x) { Health.caught(x); } } } }, 420);
        if (front == null) MAIN.postDelayed(new Guarded() { @Override void go() throws Throwable { if (sDesk == null || sDesk == PixelDesk.this) back(app, true); } }, 900);
    }
    private boolean grown;

    private Object ahead() {
        for (ActivityManager.RunningTaskInfo r : ((ActivityManager) getContext().getSystemService(Context.ACTIVITY_SERVICE)).getRunningTasks(40)) { boolean mine = false; for (App a : apps) if (a.task == r.id) mine = true; if (!mine && !Integer.valueOf(INSIDE).equals(Xp.callMethod(r, "getWindowingMode")) && !Boolean.FALSE.equals(Xp.getObjectField(r, "isVisible"))) return Xp.getObjectField(r, "token"); } return null;
    }

    private void aside(App but) { try { Object t = Xp.newInstance(Class.forName("android.window.WindowContainerTransaction")); boolean any = false; for (App a : apps) { Object token = a == but || a.control == null ? null : Xp.getObjectField(a.control, "mTaskToken"); if (token != null) { Xp.callMethod(t, "setFocusable", token, false); any = true; } } if (any) Xp.callMethod(organizer, "applyTransaction", t); } catch (Throwable t) { Health.caught(t); } }

    private static final String EAR = "android.window.IWindowContainerTransactionCallback", RECENT = "Pictures for the recent apps";
    private void whole(ArrayList<App> go, final Runnable then) {
        final boolean[] done = {false}; final Runnable once = new Runnable() { @Override public void run() { if (done[0]) return; done[0] = true; then.run(); } }; final ArrayList<App> mine = new ArrayList<App>(); final long from = SystemClock.uptimeMillis(); final Rect all = new Rect(screen);
        try {
            final Object t = Xp.newInstance(Class.forName("android.window.WindowContainerTransaction")); for (App a : go) { Object token = a.control == null ? null : Xp.getObjectField(a.control, "mTaskToken"); if (token == null || a.task <= 0) continue; Xp.callMethod(t, "setBounds", token, all); Xp.callMethod(t, "setFocusable", token, false); Xp.callMethod(t, "setTaskForceExcludedFromRecents", token, false); through(t, token, true); mine.add(a); }
            if (mine.isEmpty()) { once.run(); return; } bars(true); MAIN.postDelayed(new Runnable() { @Override public void run() { if (!done[0]) Health.trace("PixelDesk", "the apps weren't ready in their full size after 700 ms"); once.run(); } }, 700);
            final android.os.Binder ear = new android.os.Binder() { @Override protected boolean onTransact(int code, android.os.Parcel in, android.os.Parcel out, int flags) throws android.os.RemoteException {
                if (code != 1) return super.onTransact(code, in, out, flags); in.enforceInterface(EAR); in.readInt(); try {
                    SurfaceControl.Transaction drawn = in.readInt() == 0 ? new SurfaceControl.Transaction() : (SurfaceControl.Transaction) ((android.os.Parcelable.Creator<?>) SurfaceControl.Transaction.class.getField("CREATOR").get(null)).createFromParcel(in);
                    for (App a : mine) { SurfaceControl s = layer(a.task); if (s != null) DeskFly.Layers.crop(drawn, s, 0, 0, all.width(), all.height()); } drawn.apply(); drawn.close();
                } catch (Throwable x) { Health.problem(ID, RECENT, "The recent apps may show apps from the Workspace blurred or zoomed: " + x); } if (out != null) out.writeNoException();
                Bg.handler().postDelayed(new Runnable() { @Override public void run() { seen(mine, all, SystemClock.uptimeMillis() - from); MAIN.post(once); } }, 90); return true;
            } }; ear.attachInterface(null, EAR);
            Class<?> type = Class.forName(EAR); Object listener = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, new InvocationHandler() { @Override public Object invoke(Object proxy, Method m, Object[] a) { if (m.getName().equals("asBinder")) return ear; return m.getName().equals("equals") ? (Object) (proxy == a[0]) : m.getName().equals("hashCode") ? (Object) System.identityHashCode(proxy) : m.getName().equals("toString") ? "PixelDesk" : null; } });
            Xp.callMethod(Xp.callStaticMethod(Class.forName("android.window.WindowOrganizer"), "getWindowOrganizerController"), "applySyncTransaction", t, listener);
        } catch (Throwable x) { remind(); Health.problem(ID, RECENT, "The recent apps may show apps from the Workspace blurred or zoomed: " + x); once.run(); }
    }
    private static void seen(ArrayList<App> mine, Rect all, long took) {
        String odd = null; for (App a : mine) { android.graphics.Bitmap b = picture(a.task, true, true, null); if (b != null && Math.abs(b.getHeight() / (float) b.getWidth() - all.height() / (float) all.width()) > 0.02f) odd = b.getWidth() + " x " + b.getHeight(); }
        if (odd == null) Health.solved(ID, RECENT); else Health.problem(ID, RECENT, "The recent apps show an app from the Workspace blurred or zoomed: its picture is " + odd);
    }

    private void quietly(final Object t, final Runnable after) throws Throwable {
        final Object all = Xp.getObjectField(moves(), "mTransitions"); Class<?> type = Class.forName("com.android.wm.shell.transition.Transitions$TransitionHandler", false, sLoader);
        final Object handler = Proxy.newProxyInstance(sLoader, new Class<?>[]{type}, new InvocationHandler() { @Override public Object invoke(Object proxy, Method m, Object[] a) {
            String n = m.getName(); if (m.getDeclaringClass() == Object.class) return n.equals("equals") ? (Object) (proxy == a[0]) : n.equals("hashCode") ? (Object) System.identityHashCode(proxy) : "PixelDesk";
            if (n.equals("startAnimation")) { try { try { Xp.callMethod(a[2], "merge", a[3]); Health.solved(ID, "Leaving in one step"); } catch (Throwable x) { Health.problem(ID, "Leaving in one step", "An app may flash when you leave the Workspace: " + x); } Xp.callMethod(a[2], "apply"); } finally { Xp.callMethod(a[4], "onTransitionFinished", new Object[]{null}); } Health.solved(ID, "Leaving"); if (after != null) after.run(); return true; }
            if (n.equals("onTransitionConsumed") && after != null) after.run(); Class<?> want = m.getReturnType(); return want == boolean.class ? (Object) false : want == int.class ? (Object) (-1) : want == long.class ? (Object) 0L : want == float.class ? (Object) 0f : null;
        } });
        ((Executor) Xp.callMethod(organizer, "getExecutor")).execute(new Guarded() { @Override void go() { try { Xp.callMethod(all, "startTransition", 6, t, handler); } catch (Throwable x) { Health.problem(ID, "Leaving", String.valueOf(x)); Xp.callMethod(organizer, "applyTransaction", t); if (after != null) after.run(); } } });
    }

    private void back(String front, boolean all) throws Throwable { ArrayList<Integer> mine = new ArrayList<Integer>(); if (!all) for (App a : apps) mine.add(a.task); restore(getContext(), organizer, big, used, mine, front, all && under == null); if (all) Settings.Secure.putString(getContext().getContentResolver(), LEFT, null); }
    private static boolean ours(Rect big, Object at) { return big.equals(at) || new Rect(0, 0, sWide, sTall).equals(at); }
    private static void restore(Context c, Object organizer, Rect big, HashSet<String> used, ArrayList<Integer> mine, String front, boolean home) throws Throwable {
        Object t = null, first = null, house = null; List<ActivityManager.RunningTaskInfo> tasks = ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getRunningTasks(60); for (ActivityManager.RunningTaskInfo r : tasks) if (house == null && Integer.valueOf(2).equals(Xp.callMethod(r, "getActivityType"))) house = Xp.getObjectField(r, "token");
        for (ActivityManager.RunningTaskInfo r : tasks) {
            String app = r.baseActivity == null ? null : r.baseActivity.getPackageName(); if (app == null || !used.contains(app) || mine.contains(r.id) || !Integer.valueOf(INSIDE).equals(Xp.callMethod(r, "getWindowingMode")) || big != null && !ours(big, Xp.callMethod(Xp.getObjectField(Xp.callMethod(r, "getConfiguration"), "windowConfiguration"), "getBounds"))) continue;
            if (t == null) t = Xp.newInstance(Class.forName("android.window.WindowContainerTransaction")); edit(t, Xp.getObjectField(r, "token"), null); if (!home && !app.equals(front)) Xp.callMethod(t, "reorder", Xp.getObjectField(r, "token"), false); if (app.equals(front)) first = Xp.getObjectField(r, "token");
        }
        if (t != null && house != null && home) Xp.callMethod(t, "reorder", house, true, true); if (first != null) Xp.callMethod(t, "reorder", first, true); if (t != null) Xp.callMethod(organizer, "applyTransaction", t);
    }

    private static final String LEFT = "pixelsuite_desk_left";
    private static final String X_GRIPS = PixelKit.PREFIX + "desk_grips";
    static void tidy(final Context c) {
        watchMissed(c);

        try { android.content.ContentResolver r = c.getContentResolver(); if (Settings.Secure.getString(r, DeskArea.GRIPS) == null && Settings.Secure.getInt(r, X_GRIPS, 0) == 1) Settings.Secure.putInt(r, DeskArea.GRIPS, Math.max(1, Math.min(3, Settings.Secure.getInt(r, X_GRIPS.replace("grips", "grip_side"), 1)))); } catch (Throwable t) { Health.caught(t); }
        if (Settings.Secure.getInt(c.getContentResolver(), ON, 0) != 0) mark(false); final String was = Settings.Secure.getString(c.getContentResolver(), LEFT); if (was == null) return;
        MAIN.postDelayed(new Guarded() { @Override void go() throws Throwable { if (sDesk == null) restore(c, Xp.getObjectField(PixelBubbles.controller(), "mTaskOrganizer"), null, new HashSet<String>(java.util.Arrays.asList(was.split(","))), new ArrayList<Integer>(), null, false); Settings.Secure.putString(c.getContentResolver(), LEFT, null); } }, 4000);
    }
    private boolean growing;
    void close(final App front) {
        if (closing) return; growing = front != null; shut(); if (front == null) { hush(); fly.there(true); fly.fly(DeskFly.FOLD); early(); return; }

        if (front.view != null) try { front.view.setClipToOutline(false); Xp.callMethod(front.view, "setCornerRadius", 0f); } catch (Throwable t) { Health.caught(t); }
        int bar = getResources().getIdentifier("status_bar_height", "dimen", "android"); fly.full(front.place, bar == 0 ? 0 : getResources().getDimension(bar));
        final long from = SystemClock.uptimeMillis(); final Runnable[] full = {null}; final boolean[] done = {false}; full[0] = new Runnable() { @Override public void run() { if (done[0]) return; done[0] = true; SurfaceControl app = null; try { app = layer(front.task); } catch (Throwable t) { Health.problem(ID, "Full screen", "The app fades in instead of growing: " + t); } fly.takes(app); MAIN.post(new Runnable() { @Override public void run() { FeedBar.white(false); } }); } };
        Bg.handler().post(new Guarded() { @Override void go() { final android.graphics.Bitmap b = front.task > 0 ? picture(front.task, true, null) : null; final int floor = floor(b); MAIN.post(new Guarded() { @Override void go() {
            if (floor != 0) fly.paper(floor); if (b != null || front.task <= 0) { App one = new App(); one.icon = front.icon; one.shot = b == null ? front.shot : b; one.place = front.place; one.home = front.home; cover(one); sit(one, false); one.cover.setTranslationZ(2); one.cover.setClipToOutline(false); if (floor != 0) one.cover.back.setColor(floor); if (front.view != null) postDelayed(new Guarded() { @Override void go() { front.view.setAlpha(0); } }, 20); }
            postDelayed(new Guarded() { @Override void go() throws Throwable { MAIN.postDelayed(full[0], 1200); leave(front, full[0]); } }, Math.max(26, 95 - (SystemClock.uptimeMillis() - from)));
        } }); } }); remind();
    }

    private SurfaceControl layer(int task) throws Throwable { Object all = Xp.getObjectField(organizer, "mTasks"), one = task <= 0 ? null : ((android.util.SparseArray<?>) all).get(task); SurfaceControl s = one == null ? null : (SurfaceControl) Xp.callMethod(one, "getLeash"); return s == null || !DeskFly.Layers.valid(s) ? null : s; }

    private static int floor(android.graphics.Bitmap b) {
        try {
            if (b == null || b.getHeight() < 16) return 0; android.graphics.Bitmap s = android.graphics.Bitmap.createBitmap(b, 0, b.getHeight() - 8, b.getWidth(), 6).copy(android.graphics.Bitmap.Config.ARGB_8888, false);
            int[] seen = new int[15]; for (int i = 0; i < 15; i++) seen[i] = s.getPixel((2 * i + 1) * s.getWidth() / 30, 3) | 0xff000000; int best = seen[0], most = 0;
            for (int c : seen) { int n = 0; for (int o : seen) if (Math.abs(Color.red(c) - Color.red(o)) + Math.abs(Color.green(c) - Color.green(o)) + Math.abs(Color.blue(c) - Color.blue(o)) < 24) n++; if (n > most) { most = n; best = c; } } return best;
        } catch (Throwable t) { Health.caught(t); return 0; }
    }

    private void hush() { if (begun && typing()) try { Object bar = Xp.callStaticMethod(Class.forName("com.android.internal.statusbar.IStatusBarService$Stub"), "asInterface", Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "statusbar")); Xp.callMethod(bar, "hideCurrentInputMethodForBubbles", 0); } catch (Throwable t) { Health.caught(t); } }
    private void shut() { if (closing) return; if (naming) naming(false); litter(); closing = true; fly.leaving = true; shutAt = SystemClock.uptimeMillis(); if (!growing) { if (!fly.framed()) FeedBar.white(false); if (!begun) remind(); } if (begun) try { getContext().unregisterReceiver(mGone); } catch (Throwable t) { Health.caught(t); } if (picker != null) { DeskPick p = picker; picker = null; p.gone(); } requestLayout(); }

    private final Runnable mRemind = new Runnable() { @Override public void run() { if (!closing) remind(); } };
    private void soonRemind() { MAIN.removeCallbacks(mRemind); MAIN.postDelayed(mRemind, 1200); }
    private void remind() { for (final App a : new ArrayList<App>(apps)) { final int task = a.task; if (task > 0) Bg.handler().post(new Runnable() { @Override public void run() { int[] top = {0}; soften(a, picture(task, true, true, top), top[0]); } }); } }

    private void fresh(final App a) { final int task = a.task; if (closing || task <= 0) return; Bg.handler().postDelayed(new Runnable() { @Override public void run() { if (closing || a.task != task) return; int[] top = {0}; soften(a, picture(task, true, true, top), top[0]); } }, 160); soonRemind(); }

    private long shutAt; private static int sLate; private volatile boolean freed; private boolean landed;
    private void early() { if (!begun || going || growing || !closing) return; teller().post(new Runnable() { @Override public void run() { if (!going) fly.still(new Runnable() { @Override public void run() { MAIN.postAtFrontOfQueue(new Guarded() { @Override void go() throws Throwable { release(); } }); } }, new Runnable() { @Override public void run() { } }); } }); }

    private void left(App front) throws Throwable { if (!closing) shut(); landed = true; if (!begun) { if (sFly == null || sFly == fly) mark(false); end(); return; } if (freed) end(); else release(); }

    private void lets() { if (isAttachedToWindow()) try { WindowManager.LayoutParams p = (WindowManager.LayoutParams) getLayoutParams(); p.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE; windows.updateViewLayout(this, p); } catch (Throwable t) { Health.problem(ID, DeskFly.FREE, "The recent apps wait until the Workspace has closed: " + t); } }
    private void release() throws Throwable {
        if (going) return; going = true; final boolean[] done = {false}, gone = {false}; final Runnable[] last = {null};
        final Runnable go = new Guarded() { @Override void go() throws Throwable { if (gone[0]) return; gone[0] = true; MAIN.postDelayed(last[0], 900); leave(null, new Runnable() { @Override public void run() { MAIN.postAtFrontOfQueue(last[0]); } }); } };
        last[0] = new Runnable() { @Override public void run() {
            if (done[0]) return; done[0] = true; go.run(); if (sLast == this) sLast = null; freed = true; MAIN.removeCallbacks(BARS_FREE); MAIN.postDelayed(BARS_FREE, 130); if (sFly == null || sFly == fly) mark(false); long took = SystemClock.uptimeMillis() - shutAt; sLate = took > 900 ? sLate + 1 : 0; if (sLate == 0) Health.solved(ID, DeskFly.FREE); else if (sLate == 3) Health.problem(ID, DeskFly.FREE, "The recent apps open late after you leave the Workspace: " + took + " ms");
            if ((sDesk == null || sDesk == PixelDesk.this) && under == null && !grown && !other && front() != 2) { boolean mine = false; List<ActivityManager.RunningTaskInfo> t = ((ActivityManager) getContext().getSystemService(Context.ACTIVITY_SERVICE)).getRunningTasks(1); if (!t.isEmpty() && t.get(0).baseActivity != null) mine = used.contains(t.get(0).baseActivity.getPackageName()); if (mine && !opened) { Health.trace("PixelDesk", "an app of the workspace was still in front"); toHome(); } }
            if (landed) MAIN.postDelayed(new Runnable() { @Override public void run() { end(); } }, 30);
        } };
        lets(); if (under == null && (sFly == null || sFly == fly)) mark(false);
        sLast = last[0]; whole(new ArrayList<App>(apps), go);
    }
    private boolean going, opened;
    private void end() { closing = true; DeskPick.cool(); FeedBar.white(false); free(fly); if (sDesk == this) sDesk = null; WATCH.run(); if (added) { added = false; try { windows.removeViewImmediate(this); } catch (IllegalArgumentException gone) { } } for (App a : apps) a.shot = null; }

    private App at(int place) { for (App a : apps) if (a.place == place) return a; return null; }

    private Rect row() { Rect r = new Rect(small[0]); for (Rect one : small) r.union(one); r.inset(Math.round(3 * d), 0); return r; }
    private App mine(int place) { for (App a : apps) if (a.home == place) return a; return null; }
    private int free() { for (int i = 1; i <= PLACES; i++) if (mine(i) == null) return i; return 0; }
    private Rect spot(int place) { return place == 0 ? big : small[Math.max(0, Math.min(3, place - 1))]; }
    private static View[] both(App a) { return new View[]{a.view, a.cover}; }

    private static final float SOFT = 283.8f, SOFT_DAMP = 24.36f, FIRM = 1800, FIRM_DAMP = 84.9f, LAND = 330, LAND_DAMP = 36.4f;

    private void sit(App a, boolean move) { boolean back = a.place > 0 && a.k > spot(a.place).width() / (float) Math.max(1, big.width()) * 1.02f; sit(a, move, 1, 0, 0, back ? LAND : SOFT, back ? LAND_DAMP : SOFT_DAMP); }

    private void sit(App a, boolean move, float size, float right, float down, float stiff, float damp) {
        Rect to = spot(a.place); a.toK = to.width() / (float) big.width() * size; a.toX = to.left - big.left + to.width() * (1 - size) / 2 + right; a.toY = to.top - big.top + to.height() * (1 - size) / 2 + down; a.stiff = stiff; a.damp = damp;
        if (!move) { a.x = a.toX; a.y = a.toY; a.k = a.toK; a.vx = a.vy = a.vk = 0; a.going = false; set(a); return; }
        a.going = true; if (moving) return; moving = true; moved = 0; frames = 0; Choreographer.getInstance().postFrameCallback(mover);
    }
    private void set(App a) { if (a.k <= 0) return; for (View v : both(a)) if (v != null) { v.setTranslationX(a.x); v.setTranslationY(a.y); v.setScaleX(a.k); v.setScaleY(a.k); } round(a); }

    private void round(App a) {
        if (big.width() <= 0) return; float least = small[0].width() / (float) big.width(), r = d * (24 - 6 * Math.max(0, Math.min(1, (1 - a.k) / Math.max(0.01f, 1 - least)))) / Math.max(0.05f, a.k); if (Math.abs(r - a.round) < 0.5f) return; a.round = r; if (a.cover != null) a.cover.round(r); if (a.view != null && a.view.getClipToOutline()) a.view.invalidateOutline();
    }
    private boolean moving; private long moved, since; private int frames, slow;
    private final Choreographer.FrameCallback mover = new Choreographer.FrameCallback() { @Override public void doFrame(long now) {
        float dt = moved == 0 ? 1 / 120f : Math.min(0.034f, (now - moved) / 1e9f); if (moved == 0) since = now; else frames++; moved = now; int n = Math.max(1, Math.round(dt / 0.002f)); float s = dt / n; boolean any = false;
        for (App a : new ArrayList<App>(apps)) if (a.going) {
            for (int i = 0; i < n; i++) { a.vx += (a.stiff * (a.toX - a.x) - a.damp * a.vx) * s; a.x += a.vx * s; a.vy += (a.stiff * (a.toY - a.y) - a.damp * a.vy) * s; a.y += a.vy * s; a.vk += (a.stiff * (a.toK - a.k) - a.damp * a.vk) * s; a.k += a.vk * s; }
            if (Math.abs(a.toX - a.x) < 0.3f && Math.abs(a.toY - a.y) < 0.3f && Math.abs(a.toK - a.k) < 0.0003f && Math.abs(a.vx) < 8 && Math.abs(a.vy) < 8 && Math.abs(a.vk) < 0.01f) { a.x = a.toX; a.y = a.toY; a.k = a.toK; a.vx = a.vy = a.vk = 0; a.going = false; } else any = true; set(a);
        }
        if (any && !(closing && !growing && !isAttachedToWindow())) { Choreographer.getInstance().postFrameCallback(this); return; }
        moving = false; if (frames < 12) return; int fps = Math.round(frames * 1e9f / Math.max(1, now - since)); slow = fps < 70 ? slow + 1 : 0; if (slow == 0) Health.solved(ID, "Smooth apps"); else if (slow == 3 && getDisplay() != null && getDisplay().getRefreshRate() > 100) Health.problem(ID, "Smooth apps", "Apps change places at " + fps + " pictures a second");
        sound();
    } };
    private static boolean sOrderSaid; private App up;

    private void front(App now) { if (now == up) return; up = now; for (App a : apps) { if (a.cover != null) a.cover.setTranslationZ(a == up ? 1 : 0); if (a.view == null) continue; try { Xp.callMethod(a.view, "setCompositionOrder", a == up ? -1 : -2); } catch (Throwable t) { if (!sOrderSaid) { sOrderSaid = true; Health.trace("PixelDesk", "apps can't pass in front of each other: " + t); } } } }
    private void place(boolean move) { if (move) fly.fast(900L); for (App a : apps) sit(a, move); head(move); marks(move); if (begun) typing(false); }

    private void marks(boolean move) {
        for (int i = 0; i < PLACES; i++) {
            ImageView p = add[i], n = pin[i]; Rect r = small[i]; if (put(p, r)) { put(gone[i], r); int size = Math.round(20 * d); LayoutParams c = new LayoutParams(size, size); c.leftMargin = r.right - size - Math.round(5 * d); c.topMargin = r.top + Math.round(5 * d); n.setLayoutParams(c); }
            App a = mine(i + 1); boolean out = a != null && a.place == 0; show(p, a == null, move); show(n, a != null && a.pinned, move); put(seat[i], r); seat[i].setVisibility(a == null ? INVISIBLE : VISIBLE); gone[i].is(out ? a : null, move);
            if (a != null && !out && !a.asleep) { if (seat[i].getDrawable() != null && seat[i].getVisibility() == VISIBLE && gone[i].of == null) Health.solved(ID, "Plus behind an app"); else Health.problem(ID, "Plus behind an app", "Behind an app you swipe away there's no plus"); }
        }
        put(blank, big); boolean more = free() != 0; plus.setVisibility(more ? VISIBLE : GONE); hint.setText(I18n.cs(more ? "Add an app" : "Tap an app to open it"));
        App a = at(0); if (keep != null && a != null) { boolean on = a.pinned; if (!Boolean.valueOf(on).equals(keep.getTag())) { keep.setTag(on); keep.setImageDrawable(own(on ? "ic_ps_x_desk_pinned" : "ic_ps_x_desk_pin")); keep.setContentDescription(I18n.cs(on ? "Unpin" : "Pin")); if (move) { keep.setScaleX(0.6f); keep.setScaleY(0.6f); keep.animate().scaleX(1).scaleY(1).setDuration(460).setInterpolator(BLOOM).start(); } } }
    }
    private static boolean put(View v, Rect r) { LayoutParams at = (LayoutParams) v.getLayoutParams(); if (at != null && at.width == r.width() && at.leftMargin == r.left && at.topMargin == r.top && at.height == r.height()) return false; at = new LayoutParams(r.width(), r.height()); at.leftMargin = r.left; at.topMargin = r.top; v.setLayoutParams(at); return true; }
    private void show(final View v, boolean on, boolean move) {
        if (Boolean.valueOf(on).equals(v.getTag())) return; v.setTag(on); v.animate().cancel(); if (!move) { v.setVisibility(on ? VISIBLE : INVISIBLE); v.setAlpha(1); v.setScaleX(1); v.setScaleY(1); return; }
        if (on) { v.setVisibility(VISIBLE); v.setAlpha(0); v.setScaleX(0.6f); v.setScaleY(0.6f); v.animate().alpha(1).scaleX(1).scaleY(1).setStartDelay(90).setDuration(460).setInterpolator(BLOOM).withEndAction(null).start(); } else v.animate().alpha(0).scaleX(0.6f).scaleY(0.6f).setStartDelay(0).setDuration(130).setInterpolator(null).withEndAction(new Runnable() { @Override public void run() { v.setVisibility(INVISIBLE); } }).start();
    }

    private final class Gone extends View {
        private App of; private android.graphics.Bitmap soft; private float shown = 1; private android.graphics.Bitmap before; private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG); private final Rect all = new Rect();
        Gone(Context c) { super(c); setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), 18 * d); } }); setClipToOutline(true); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
        void is(App a, boolean move) {
            if (a == of) return; of = a; if (!move) { animate().cancel(); setScaleX(1); setScaleY(1); } if (a == null) { if (move && getVisibility() == VISIBLE) animate().alpha(0).scaleX(1).scaleY(1).setStartDelay(0).setDuration(160).withEndAction(new Runnable() { @Override public void run() { if (of == null) setVisibility(INVISIBLE); } }).start(); else setVisibility(INVISIBLE); return; }
            soft = before = null; shown = 1; if (a.soft != null) soft = a.soft; float from = getVisibility() == VISIBLE ? getAlpha() : 0; setVisibility(VISIBLE); if (move) { setAlpha(from); animate().alpha(1).scaleX(1).scaleY(1).setStartDelay(0).setDuration(220).withEndAction(null).start(); } else setAlpha(1); invalidate();
        }
        void take(App a) { if (a != of || a == null || soft == a.soft) return; before = soft; soft = a.soft; android.animation.ValueAnimator v = android.animation.ValueAnimator.ofFloat(0, 1); v.setDuration(240); v.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(android.animation.ValueAnimator x) { shown = (Float) x.getAnimatedValue(); if (shown >= 1) before = null; invalidate(); } }); v.start(); }
        @Override protected void onDraw(android.graphics.Canvas c) { all.set(0, 0, getWidth(), getHeight()); c.drawColor(0xff1d1f24); if (before != null) { paint.setAlpha(255); c.drawBitmap(before, null, all, paint); } if (soft != null) { paint.setAlpha(Math.round(255 * shown)); c.drawBitmap(soft, null, all, paint); } }
    }

    private void soften(final App a, android.graphics.Bitmap shot, int top) {
        try {
            if (closing || big.width() <= 0) return; if (shot == null && a.soft != null) return; int w = 60, h = Math.max(20, Math.min(160, Math.round(w * big.height() / (float) big.width()))); final android.graphics.Bitmap out = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888); android.graphics.Canvas c = new android.graphics.Canvas(out); c.drawColor(0xff24262c);
            if (shot != null) { int wide = shot.getWidth(), tall = Math.min(shot.getHeight(), Math.round(wide * h / (float) w)); if (top + tall > shot.getHeight()) top = Math.max(0, shot.getHeight() - tall); android.graphics.Bitmap part = android.graphics.Bitmap.createBitmap(shot, 0, Math.max(0, top), wide, tall), soft = part.getConfig() == android.graphics.Bitmap.Config.HARDWARE ? part.copy(android.graphics.Bitmap.Config.ARGB_8888, false) : part, half = android.graphics.Bitmap.createScaledBitmap(soft, w * 4, h * 4, true); c.drawBitmap(half, null, new Rect(0, 0, w, h), new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG)); }
            else { if (a.icon == null) return; Drawable i = a.icon.getConstantState() == null ? a.icon : a.icon.getConstantState().newDrawable().mutate(); int n = Math.round(w * 0.42f); i.setBounds(w / 2 - n, h / 2 - n, w / 2 + n, h / 2 + n); i.draw(c); }
            int[] px = new int[w * h]; out.getPixels(px, 0, w, 0, 0, w, h); for (int i = 0; i < 3; i++) { blur(px, w, h, 2, true); blur(px, w, h, 2, false); } for (int i = 0; i < px.length; i++) { int p = px[i]; px[i] = 0xff000000 | Math.round(((p >> 16) & 255) * 0.72f) << 16 | Math.round(((p >> 8) & 255) * 0.72f) << 8 | Math.round((p & 255) * 0.72f); }
            out.setPixels(px, 0, w, 0, 0, w, h); MAIN.post(new Runnable() { @Override public void run() { if (closing) return; a.soft = out; for (Gone g : gone) if (g != null) g.take(a); } }); Health.solved(ID, "Blurred place");
        } catch (Throwable t) { Health.problem(ID, "Blurred place", "The place of a large app stays empty instead of blurred: " + t); }
    }
    private static void blur(int[] p, int w, int h, int r, boolean across) {
        int lines = across ? h : w, n = across ? w : h, step = across ? 1 : w; int[] in = new int[n];
        for (int l = 0; l < lines; l++) { int at = across ? l * w : l; for (int i = 0; i < n; i++) in[i] = p[at + i * step]; int a = 0, b = 0, c = 0; for (int i = -r; i <= r; i++) { int v = in[Math.max(0, Math.min(n - 1, i))]; a += (v >> 16) & 255; b += (v >> 8) & 255; c += v & 255; }
            for (int i = 0, k = 2 * r + 1; i < n; i++) { p[at + i * step] = 0xff000000 | a / k << 16 | b / k << 8 | c / k; int o = in[Math.max(0, i - r)], e = in[Math.min(n - 1, i + r + 1)]; a += ((e >> 16) & 255) - ((o >> 16) & 255); b += ((e >> 8) & 255) - ((o >> 8) & 255); c += (e & 255) - (o & 255); } }
    }

    private void pop(App a, boolean soon) {
        if (closing || a == null || a.place == 0 || !apps.contains(a)) return; Haptics.tick(getContext()); if (a.asleep) wake(a); App was = at(0); boolean wait = up != a; front(a); a.place = 0; DeskBack.fresh(); if (was != null) was.place = was.home; keepBig(a.home);
        if (wait) postOnAnimation(new Runnable() { @Override public void run() { if (!closing) place(true); } }); else place(true); soonFocus(soon ? 220 : 0); soonRemind();
    }

    private void rest(App a) { if (closing || a == null || a.place != 0) return; Haptics.tick(getContext()); a.place = a.home; keepBig(0); place(true); soonRemind(); }
    private void keepBig(final int home) { final int set = this.set; Bg.handler().post(new Runnable() { @Override public void run() { Settings.Secure.putInt(getContext().getContentResolver(), DeskSets.key(Panels.BIG, set), home); } }); }
    private void keepApps() { java.util.TreeMap<Integer, String> all = new java.util.TreeMap<Integer, String>(), pins = new java.util.TreeMap<Integer, String>(); for (App a : apps) { all.put(a.home, a.app); if (a.pinned) pins.put(a.home, a.app); } Panels.write(getContext(), set, all); Pins.write(getContext(), set, pins); }
    private final Runnable mFocus = new Runnable() { @Override public void run() { focus(); } };
    private void soonFocus(int ms) { MAIN.removeCallbacks(mFocus); if (ms == 0) focus(); else MAIN.postDelayed(mFocus, ms); }

    private void sound() {
        if (closing || !begun) return; java.util.TreeMap<Integer, String> yours = Panels.read(getContext(), set); int large = 0; String odd = null; HashSet<Integer> homes = new HashSet<Integer>();
        for (App a : apps) { if (!a.app.equals(yours.get(a.home))) odd = "an app is in here that you didn't add"; if (!homes.add(a.home)) odd = "two apps have the same place"; if (a.place == 0) large++; else if (a.place != a.home) odd = "an app sits in another one's place"; if (!a.going && !moving && mode() == 0) { Rect to = spot(a.place); if (Math.abs(a.x - (to.left - big.left)) > 2 || Math.abs(a.y - (to.top - big.top)) > 2) odd = "an app isn't where it belongs"; } }
        if (large > 1) odd = "more than one app is large"; if (odd == null) Health.solved(ID, "Own places"); else Health.problem(ID, "Own places", "In the Workspace " + odd);
    }

    private void shoot(final App a, final Runnable then) { final int task = a.task; Bg.handler().post(new Guarded() { @Override void go() { final android.graphics.Bitmap b = task > 0 ? picture(task, true, null) : null; MAIN.post(new Guarded() { @Override void go() { if (a.cover == null) { a.shot = b; a.top = 0; } if (then != null) then.run(); } }); } }); }
    private void drop(final App a) {
        if (!apps.remove(a)) return; final int i = a.place; final View v = a.view; finish(a);
        fly.fast(800L); if (a.cover == null) { cover(a); set(a); }
        let(a, v); final Cover c = a.cover; a.cover = null; a.shot = null; float k = c.getScaleX(), small = i == 0 ? 0.84f : 0.7f; c.animate().cancel(); c.animate().alpha(0).scaleX(k * small).scaleY(k * small).translationXBy(big.width() * k * (1 - small) / 2 + (i > 0 && wide() ? 60 * d : 0)).translationYBy(big.height() * k * (1 - small) / 2 + (i > 0 && !wide() ? 60 * d : 0)).setStartDelay(0).setDuration(200).setInterpolator(new android.view.animation.AccelerateInterpolator(1.2f)).withEndAction(new Runnable() { @Override public void run() { stage.removeView(c); } }).start();
        keepApps(); if (i == 0) keepBig(0); place(true); soonRemind();
    }
    private void finish(App a) { try { Object token = a.control == null ? null : Xp.getObjectField(a.control, "mTaskToken"); if (token != null) Xp.callMethod(controller, "removeTaskView", a.control, token); } catch (Throwable t) { Health.problem(ID, "Close", String.valueOf(t)); } }

    private void let(final App a, final View v) { final SurfaceControl g = a.ground; a.ground = null; if (v == null) return; v.setVisibility(INVISIBLE); MAIN.postDelayed(new Runnable() { @Override public void run() { App old = new App(); old.ground = g; lift(old); try { Xp.callMethod(v, "release"); } catch (Throwable t) { Health.caught(t); } stage.removeView(v); } }, 60); }

    private void sleep(final App a, boolean end) {
        if (a.asleep || !apps.contains(a)) return; final View v = a.view; if (end) finish(a); a.asleep = true; a.asked = a.moved = a.again = a.strayed = a.ready = false; a.tries = 0; a.task = a.was = -1; if (!end) a.shot = null; if (a.cover != null) stage.removeView(a.cover); cover(a); set(a); if (end && a.shot != null) a.cover.away(); else if (end) { a.cover.setAlpha(0); a.cover.animate().alpha(1).setDuration(160).start(); } a.shot = null;
        a.view = null; a.control = null; let(a, v); if (a.place == 0) { a.place = a.home; keepBig(0); } place(true); soonRemind();
    }
    private void wake(App a) { a.asleep = false; a.since = 0; if (up == a) up = null; try { make(a); } catch (Throwable t) { Health.problem(ID, "Open", String.valueOf(t)); } }

    private void pin(App a) { a.pinned = !a.pinned; keepApps(); Haptics.tick(getContext()); marks(true); }

    private TextView name, hint; private ImageView icon, keep, plus; private final ImageView[] pin = new ImageView[4]; private final Gone[] gone = new Gone[4]; private final ImageView[] seat = new ImageView[4]; private LinearLayout blank;
    private void chrome() {
        blank = new LinearLayout(getContext()); blank.setOrientation(LinearLayout.VERTICAL); blank.setGravity(Gravity.CENTER); blank.setBackground(shape(0x14ffffff, 24)); plus = new ImageView(getContext()); plus.setImageDrawable(own("ic_ps_x_desk_add")); plus.setAlpha(0.9f); blank.addView(plus, new LinearLayout.LayoutParams(Math.round(44 * d), Math.round(44 * d))); hint = new TextView(getContext()); hint.setTextColor(0xb3ffffff); hint.setTextSize(15); hint.setGravity(Gravity.CENTER); hint.setTypeface(Typeface.create("google-sans-text", Typeface.NORMAL)); hint.setPadding(Math.round(24 * d), Math.round(14 * d), Math.round(24 * d), 0); blank.addView(hint); below.addView(blank);
        for (int i = 0; i < 4; i++) { ImageView p = new ImageView(getContext()); p.setScaleType(ImageView.ScaleType.CENTER_INSIDE); int in = Math.round(20 * d); p.setPadding(in, in, in, in); p.setImageDrawable(own("ic_ps_x_desk_add")); p.setBackground(shape(0x1fffffff, 18)); p.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); p.setVisibility(INVISIBLE); seat[i] = p; below.addView(p); }
        for (int i = 0; i < 4; i++) { gone[i] = new Gone(getContext()); gone[i].setVisibility(INVISIBLE); below.addView(gone[i]); }
        for (int i = 0; i < 4; i++) { ImageView p = new ImageView(getContext()); p.setScaleType(ImageView.ScaleType.CENTER_INSIDE); int in = Math.round(20 * d); p.setPadding(in, in, in, in); p.setImageDrawable(own("ic_ps_x_desk_add")); p.setBackground(shape(0x1fffffff, 18)); p.setContentDescription(I18n.cs("Add an app")); add[i] = p; over.addView(p); }
        for (int i = 0; i < 4; i++) { ImageView p = new ImageView(getContext()); int in = Math.round(4 * d); p.setPadding(in, in, in, in); p.setImageDrawable(own("ic_ps_x_desk_pinned")); p.setBackground(shape(0xd917181c, 10)); p.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); pin[i] = p; over.addView(p); }
        bar.setGravity(Gravity.CENTER_VERTICAL); icon = new ImageView(getContext()); bar.addView(icon, new LinearLayout.LayoutParams(Math.round(28 * d), Math.round(28 * d))); name = new TextView(getContext()); name.setTextColor(Color.WHITE); name.setTextSize(16); name.setSingleLine(); name.setEllipsize(TextUtils.TruncateAt.END); name.setTypeface(Typeface.create("google-sans-text", Typeface.BOLD)); name.setPadding(Math.round(10 * d), 0, Math.round(10 * d), 0); bar.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        keep = button("ic_ps_x_desk_pin", "Pin", new Runnable() { @Override public void run() { App a = at(0); if (a != null) pin(a); } });
        button("ic_ps_x_desk_full", "Full screen", new Runnable() { @Override public void run() { App a = at(0); if (a != null) close(a); } }); button("ic_ps_x_desk_close", "Close this app", new Runnable() { @Override public void run() { App a = at(0); if (a == null) return; Haptics.tick(getContext()); quit(a); } }); over.addView(bar); bar.setVisibility(INVISIBLE); title();
        over.setOnTouchListener(new Touch()); frame();
    }

    private void quit(final App a) { shoot(a, new Runnable() { @Override public void run() { if (closing) return; if (a.pinned) sleep(a, true); else drop(a); } }); }
    private void frame() {
        LayoutParams at = new LayoutParams(big.width() - Math.round(6 * d), Math.round(44 * d)); at.leftMargin = big.left + Math.round(6 * d); at.topMargin = big.top - Math.round(48 * d); bar.setLayoutParams(at); seatTitle();
        try { Xp.callMethod(over, "setSystemGestureExclusionRects", Collections.singletonList(row())); } catch (Throwable t) { Health.problem(ID, "Swipes over the apps", "A swipe over the small apps that starts at the side of the screen may go back instead: " + t); }
    }

    private LinearLayout label; private android.widget.EditText called; private ImageView tick, arrow; private boolean naming, wrote; private android.animation.ValueAnimator lights; private GradientDrawable plate;
    private void title() {
        label = new LinearLayout(getContext()) { @Override public boolean onInterceptTouchEvent(MotionEvent e) { return !naming; } }; label.setContentDescription(I18n.cs("Your sets")); label.setGravity(Gravity.CENTER_VERTICAL); plate = new GradientDrawable(); plate.setCornerRadius(16 * d); plate.setColor(0); label.setBackground(plate); label.setPadding(Math.round(14 * d), 0, Math.round(14 * d), 0);
        called = new android.widget.EditText(getContext()) { @Override public boolean onKeyPreIme(int code, android.view.KeyEvent k) { if (code == android.view.KeyEvent.KEYCODE_BACK) { if (k.getAction() == android.view.KeyEvent.ACTION_UP) naming(false); return true; } return super.onKeyPreIme(code, k); } };
        called.setBackground(null); called.setPadding(0, 0, 0, 0); called.setIncludeFontPadding(false); called.setGravity(Gravity.CENTER); called.setTextColor(0xffffffff); called.setHintTextColor(0xffffffff); called.setTextSize(15); called.setSingleLine(); called.setTypeface(Typeface.create("google-sans-text", Typeface.BOLD)); called.setMinWidth(Math.round(40 * d)); called.setMaxWidth(Math.round(240 * d)); called.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(DeskSets.LONG)}); called.setHighlightColor(0x55ffffff);
        called.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS); called.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI); called.setFocusable(false); DeskSets.One now = DeskSets.by(DeskSets.all(getContext()), set); says(set, now == null ? "" : now.name); called.addTextChangedListener(new android.text.TextWatcher() { @Override public void beforeTextChanged(CharSequence x, int a, int b, int n) { } @Override public void onTextChanged(CharSequence x, int a, int b, int n) { } @Override public void afterTextChanged(android.text.Editable e) { boolean none = e.length() == 0; if (none != (called.getHint() != null)) called.setHint(none ? I18n.cs(DeskSets.usual(set)) : null); } }); label.addView(called, new LinearLayout.LayoutParams(-2, -1));
        arrow = new ImageView(getContext()); arrow.setImageDrawable(own("ic_ps_x_desk_drop")); arrow.setAlpha(0.85f); LinearLayout.LayoutParams next = new LinearLayout.LayoutParams(Math.round(18 * d), Math.round(18 * d)); next.leftMargin = Math.round(4 * d); label.addView(arrow, next);
        tick = new ImageView(getContext()); tick.setImageDrawable(own("ic_ps_x_desk_done")); int in = Math.round(5 * d); tick.setPadding(in, in, in, in); tick.setContentDescription(I18n.cs("Save")); tick.setVisibility(GONE); tick.setOnTouchListener(DeskPick.PRESS); tick.setOnClickListener(v -> { made = 0; naming(false); }); LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(Math.round(28 * d), Math.round(28 * d)); at.leftMargin = Math.round(6 * d); label.addView(tick, at);
        label.setOnTouchListener(DeskPick.PRESS); label.setOnClickListener(v -> sets()); called.setOnEditorActionListener((v, action, k) -> { made = 0; naming(false); return true; });
        label.setOnApplyWindowInsetsListener((v, in2) -> { int up = 0; try { up = ((Number) Xp.getObjectField(Xp.callMethod(in2, "getInsets", 8), "bottom")).intValue(); } catch (Throwable t) { Health.caught(t); } if (up > 0) wrote = naming; else if (wrote) { wrote = false; MAIN.post(() -> { if (naming && !closing) naming(false); }); } return in2; });
        addView(label, new LayoutParams(-2, Math.round(32 * d), Gravity.TOP | Gravity.CENTER_HORIZONTAL)); seatTitle();
    }
    private void seatTitle() { if (label == null) return; LayoutParams at = (LayoutParams) label.getLayoutParams(); boolean tall = !wide(); at.topMargin = big.top - Math.round((tall ? 48 + 33 : 43) * d); at.leftMargin = tall ? 0 : big.centerX() - screen.centerX(); label.setLayoutParams(at); }
    private void naming(final boolean on) {
        if (on == naming || on && (closing || !begun || picker != null)) return; naming = on; if (on) wrote = false; final android.view.inputmethod.InputMethodManager m = (android.view.inputmethod.InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE); Haptics.tick(getContext()); fly.fast(900L);
        light(on);
        android.transition.AutoTransition t = new android.transition.AutoTransition(); t.setOrdering(android.transition.TransitionSet.ORDERING_TOGETHER); t.setDuration(320); t.setInterpolator(new android.view.animation.PathInterpolator(0.2f, 0, 0, 1)); android.transition.TransitionManager.endTransitions(label); android.transition.TransitionManager.beginDelayedTransition(label, t); tick.setVisibility(on ? VISIBLE : GONE); arrow.setVisibility(on ? GONE : VISIBLE); arrow.setTranslationX(0);
        label.animate().cancel(); label.animate().scaleX(on ? 1.08f : 1).scaleY(on ? 1.08f : 1).setDuration(480).setInterpolator(BLOOM).start();
        if (on) { typing(true); called.setFocusable(true); called.setFocusableInTouchMode(true); called.requestFocus(); called.selectAll(); final int[] tries = {0}; called.post(new Runnable() { @Override public void run() { if (!naming || closing) return; if (!called.hasWindowFocus() && tries[0]++ < 30) { called.postDelayed(this, 16); return; } m.showSoftInput(called, 0); } }); return; }
        m.hideSoftInputFromWindow(getWindowToken(), 0); called.clearFocus(); called.setFocusable(false); final String name = DeskSets.clean(called.getText().toString()); if (!name.equals(called.getText().toString())) called.setText(name); final Context c = getContext(); final int of = set; Bg.handler().post(() -> { if (DeskSets.rename(c, of, name)) Health.solved(ID, "Set names"); else Health.problem(ID, "Set names", "The name of a set couldn't be saved"); }); MAIN.postDelayed(() -> { if (!naming) typing(false); }, 60);
    }

    private void light(boolean on) { if (lights != null) lights.cancel(); final int from = plate.getColor() == null ? 0 : plate.getColor().getDefaultColor() >>> 24; lights = android.animation.ValueAnimator.ofInt(from, on ? 0x2e : 0); lights.setDuration(on ? 420 : 300); lights.setInterpolator(BLOOM); lights.addUpdateListener(x -> plate.setColor(Math.max(0, Math.min(255, (Integer) x.getAnimatedValue())) << 24 | 0xffffff)); lights.start(); }
    private void sets() {
        if (closing || !begun || naming || swapping) return; if (picker != null) { picker.leave(); return; } Haptics.tick(getContext());
        try {
            DeskPick p = DeskPick.sets(this, getContext(), new Rect(label.getLeft(), label.getTop(), label.getRight(), label.getBottom()), screen, DeskSets.all(getContext()), set, new DeskPick.Sets() { @Override public void chosen(int id) { swap(id, false); } @Override public void rename() { post(() -> naming(true)); } @Override public void fresh() { PixelDesk.this.fresh(); } });
            picker = p; addView(p, indexOfChild(label), new LayoutParams(-1, -1)); requestLayout(); fly.fast(900L); typing(true); drops(true); Health.solved(ID, "List of sets");
        } catch (Throwable t) { Health.problem(ID, "List of sets", "Your sets don't drop down in the Workspace: " + t); }
    }
    private boolean dropped;
    private void drops(boolean on) { if (dropped == on || label == null) return; dropped = on; arrow.animate().rotation(on ? 180 : 0).setDuration(520).setInterpolator(BLOOM).start(); light(on); }

    private void fresh() {
        if (closing || swapping) return; final Context c = getContext(); final ArrayList<DeskSets.One> all = DeskSets.all(c); final int id = DeskSets.free(all); if (id == 0) return; all.add(new DeskSets.One(id, ""));
        Bg.handler().post(() -> { if (!DeskSets.keep(c, all)) { Health.problem(ID, "New set", "A new set couldn't be saved"); return; } Health.solved(ID, "New set"); Panels.write(c, id, new java.util.TreeMap<Integer, String>()); Pins.write(c, id, new java.util.TreeMap<Integer, String>()); Settings.Secure.putInt(c.getContentResolver(), DeskSets.key(Panels.BIG, id), 0); MAIN.post(() -> swap(id, true)); });
    }

    private void litter() { final int id = made; made = 0; if (id == 0) return; final Context c = getContext(); Bg.handler().post(() -> { try { if (Panels.read(c, id).isEmpty()) DeskSets.dropUnnamed(c, id); } catch (Throwable t) { Health.caught(t); } }); }

    private boolean swapping; private long swapped;
    private void swap(final int to, final boolean write) {
        if (closing || !begun || swapping || to == set) return; swapping = true; fly.fast(2600L); final ArrayList<App> had = new ArrayList<App>(apps); called(to);
        Bg.handler().post(new Runnable() { @Override public void run() {
            final java.util.HashMap<App, android.graphics.Bitmap> last = new java.util.HashMap<App, android.graphics.Bitmap>(); ArrayList<App> found = null; Throwable odd = null;
            try { found = find(getContext(), to); for (App a : found) if (a.place == 0 && a.was > 0) { int[] top = {0}; a.shot = picture(a.was, false, top); a.top = top[0]; } for (App a : had) if (a.task > 0 && a.cover == null) { android.graphics.Bitmap b = picture(a.task, true, null); if (b != null) last.put(a, b); } } catch (Throwable t) { odd = t; }
            final ArrayList<App> next = found; final Throwable why = odd;
            MAIN.post(new Runnable() { @Override public void run() {
                swapped = SystemClock.uptimeMillis(); swapping = false; if (closing) return; try { if (next == null) throw why; in(to, last, next); } catch (Throwable t) { Health.problem(ID, "Changing sets", "Another set didn't open in the Workspace: " + t); called(set); return; }
                if (write) { made = to; MAIN.postDelayed(() -> { if (set == to) naming(true); }, 420); }
                MAIN.postDelayed(() -> { if (closing || set != to || apps.isEmpty()) return; for (App a : apps) if (a.task > 0 || a.asleep) { Health.solved(ID, "Changing sets"); return; } Health.problem(ID, "Changing sets", "None of the apps of a set opened when you changed to it"); }, 6000);
            } });
        } });
    }
    private void in(final int to, java.util.HashMap<App, android.graphics.Bitmap> last, ArrayList<App> found) throws Throwable {
        litter(); final ArrayList<App> go = new ArrayList<App>(apps), come = new ArrayList<App>(), stay = new ArrayList<App>();
        for (App n : found) { App same = null; for (App a : go) if (a.app.equals(n.app)) same = a; if (same == null) { come.add(n); continue; } go.remove(same); stay.add(same); same.home = n.home; same.place = n.place; same.pinned = n.pinned; }
        set = to; apps.removeAll(go); int i = 0;
        for (final App a : go) {
            if (a.cover == null) { a.shot = last.get(a); a.top = 0; cover(a); set(a); } a.place = -1; a.going = false; final Cover c = a.cover; a.cover = null; final View v = a.view; if (v != null) MAIN.postDelayed(() -> v.setAlpha(0), 24);
            float k = c.getScaleX(), less = 0.88f; c.animate().cancel(); c.animate().alpha(0).scaleX(k * less).scaleY(k * less).translationXBy(big.width() * k * (1 - less) / 2).translationYBy(big.height() * k * (1 - less) / 2 - 14 * d).setStartDelay(28 + 18 * i++).setDuration(190).setInterpolator(new android.view.animation.AccelerateInterpolator(1.1f)).withEndAction(new Runnable() { @Override public void run() { stage.removeView(c); } }).start();
        }
        Collections.sort(come, new Comparator<App>() { @Override public int compare(App a, App b) { return a.place - b.place; } }); i = 0;
        for (final App a : come) {
            apps.add(a); cover(a); sit(a, false, a.place == 0 ? 0.88f : 0.7f, 0, (a.place == 0 ? 22 : 34) * d, SOFT, SOFT_DAMP); int wait = 110 + 34 * i++; a.cover.setAlpha(0); a.cover.animate().alpha(1).setStartDelay(wait).setDuration(200).start(); MAIN.postDelayed(() -> { if (!closing && apps.contains(a)) sit(a, true); }, wait);
            Bg.handler().post(new Guarded() { @Override void go() { if (closing) return; final int[] top = {a.top}; final android.graphics.Bitmap b = a.shot != null ? a.shot : a.was <= 0 ? null : picture(a.was, false, top); soften(a, b, top[0]); if (b != null && a.shot == null) MAIN.post(new Guarded() { @Override void go() { a.shot = b; a.top = top[0]; if (a.cover != null) a.cover.show(b, top[0]); } }); } });
        }
        up = null; App now = at(0); if (now != null) front(now); for (App a : stay) sit(a, true); head(true); marks(true); typing(false); remember(); soonFocus(260); soonRemind();
        final boolean[] done = {false}; Runnable start = new Guarded() { @Override void go() { if (done[0]) return; done[0] = true; for (final App a : come) MAIN.post(new Guarded() { @Override void go() throws Throwable { if (!closing && apps.contains(a) && a.view == null && !a.asleep) make(a); } }); } };
        final long seen = SystemClock.uptimeMillis() + 330; out(go, () -> MAIN.postAtTime(start, seen)); MAIN.postDelayed(start, 760);
    }

    private void out(final ArrayList<App> go, final Runnable after) throws Throwable { whole(go, new Guarded() { @Override void go() throws Throwable { outside(go, after); } }); }
    private void outside(final ArrayList<App> go, Runnable after) throws Throwable {
        final Object t = Xp.newInstance(Class.forName("android.window.WindowContainerTransaction")), moves = moves(), house = house(); boolean any = false; final HashSet<String> names = new HashSet<String>();
        for (App a : go) { names.add(a.app); Object token = a.control == null ? null : Xp.getObjectField(a.control, "mTaskToken"); if (token == null) continue; edit(t, token, null); Xp.callMethod(t, "reorder", token, false); any = true; Xp.callMethod(moves, "unregisterTaskView", a.control); }
        if (any && house != null) Xp.callMethod(t, "reorder", house, true, true); if (any) quietly(t, after); else after.run();
        MAIN.postDelayed(new Guarded() { @Override void go() { for (App a : go) lift(a); for (App a : go) if (a.view != null) { try { Xp.callMethod(a.view, "release"); } catch (Throwable x) { Health.caught(x); } stage.removeView(a.view); a.view = null; } } }, 420);
        MAIN.postDelayed(new Guarded() { @Override void go() throws Throwable { if (closing) return; ArrayList<Integer> mine = new ArrayList<Integer>(); for (App a : apps) { mine.add(a.task); mine.add(a.was); names.remove(a.app); } if (!names.isEmpty()) restore(getContext(), organizer, big, names, mine, null, false); } }, 1500);
    }

    private void says(int id, String name) { called.setText(name); called.setHint(name.isEmpty() ? I18n.cs(DeskSets.usual(id)) : null); }

    private void called(final int to) {
        final DeskSets.One o = DeskSets.by(DeskSets.all(getContext()), to); called.animate().cancel(); called.animate().alpha(0).translationY(-6 * d).setStartDelay(0).setDuration(110).setInterpolator(null).withEndAction(() -> {
            final int from = label.getLeft() + arrow.getLeft(); says(to, o == null ? "" : o.name);
            label.addOnLayoutChangeListener(new OnLayoutChangeListener() { @Override public void onLayoutChange(View v, int a, int b, int c, int e, int f, int g, int h, int i) { label.removeOnLayoutChangeListener(this); if (naming) return; arrow.setTranslationX(from - label.getLeft() - arrow.getLeft()); arrow.animate().translationX(0).setDuration(460).setInterpolator(BLOOM).start(); } }); called.setTranslationY(8 * d); called.animate().alpha(1).translationY(0).setDuration(420).setInterpolator(BLOOM).withEndAction(null).start();
        }).start();
    }

    private Object swipe;
    private void swipes() {
        try {
            Object to = View.class.getMethod("findOnBackInvokedDispatcher").invoke(this); Class<?> type = Class.forName("android.window.OnBackInvokedCallback"); if (to == null) throw new IllegalStateException("nobody to ask");
            swipe = Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, new InvocationHandler() { @Override public Object invoke(Object proxy, Method m, Object[] args) { if (m.getDeclaringClass() == Object.class) return m.getName().equals("equals") ? (Object) (proxy == args[0]) : m.getName().equals("hashCode") ? (Object) System.identityHashCode(proxy) : "PixelDesk"; if (m.getName().equals("onBackInvoked")) { backed(); } return null; } });
            Class.forName("android.window.OnBackInvokedDispatcher").getMethod("registerOnBackInvokedCallback", int.class, type).invoke(to, 0, swipe); Health.solved(ID, "Back swipe");
        } catch (Throwable t) { Health.problem(ID, "Back swipe", "Swiping back may do nothing in the Workspace: " + t); }
    }

    private long endedBy; private boolean spent() { boolean same = endedBy != 0 && android.os.SystemClock.uptimeMillis() - endedBy < 3000; endedBy = 0; if (same) { Health.solved(ID, "Back after writing"); } return same; }
    private void backed() { if (closing) return; DeskPick p = picker; if (p == null && !naming && spent()) return; if (p != null) p.backed(); else if (naming) naming(false); else if (at(0) == null) backs(); }
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); swipes(); }

    private App shown;
    private void head(boolean move) {
        final App a = at(0); if (a == shown) return; final App was = shown; shown = a; if (a == null) { bar.animate().cancel(); bar.animate().alpha(0).translationY(-6 * d).setStartDelay(0).setDuration(130).setInterpolator(null).withEndAction(new Runnable() { @Override public void run() { if (shown == null) bar.setVisibility(INVISIBLE); } }).start(); return; }
        if (was == null) { for (View v : new View[]{icon, name}) { v.animate().cancel(); v.setAlpha(1); v.setTranslationY(0); } icon.setImageDrawable(a.icon); name.setText(a.name); bar.animate().cancel(); bar.setVisibility(VISIBLE); if (!move) { bar.setAlpha(1); bar.setTranslationY(0); } else { bar.setAlpha(0); bar.setTranslationY(8 * d); bar.animate().alpha(1).translationY(0).setStartDelay(60).setDuration(420).setInterpolator(BLOOM).withEndAction(null).start(); } return; }
        for (final View v : new View[]{icon, name}) { v.animate().cancel(); v.animate().alpha(0).translationY(-6 * d).setStartDelay(0).setDuration(110).setInterpolator(null).withEndAction(new Runnable() { @Override public void run() { App now = shown; if (now == null) return; if (v == icon) icon.setImageDrawable(now.icon); else name.setText(now.name); v.setTranslationY(8 * d); v.animate().alpha(1).translationY(0).setDuration(420).setInterpolator(BLOOM).withEndAction(null).start(); } }).start(); }
    }
    private ImageView button(String image, String says, final Runnable does) { final ImageView b = new ImageView(getContext()); b.setImageDrawable(own(image)); int in = Math.round(9 * d), size = Math.round(40 * d); b.setPadding(in, in, in, in); b.setBackground(shape(0x26ffffff, 20)); b.setContentDescription(I18n.cs(says)); b.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { does.run(); } }); b.setOnTouchListener(DeskPick.PRESS); LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(size, size); at.leftMargin = Math.round(8 * d); bar.addView(b, at); return b; }
    private Drawable shape(int color, float round) { return DeskPick.shape(color, round * d); }
    private Drawable own(String n) { return DeskPick.own(getContext(), n); }

    private boolean wide() { return screen.width() > screen.height(); }
    private Touch touch; private int mode() { return touch == null ? 0 : touch.mode; }
    private final class Touch implements OnTouchListener {
        private static final int IDLE = 0, LOOK = 1, PULL = 2, SLIDE = 3, DONE = 4; private float x, y; private int on = -1, mode, passed, popped; private boolean free; private long next; private final java.util.ArrayDeque<Integer> due = new java.util.ArrayDeque<Integer>();
        Touch() { touch = this; }
        private final Runnable hold = new Runnable() { @Override public void run() { App a = mine(on); if (mode != LOOK || a == null || closing) return; mode = DONE; performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS, android.view.HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING); release(on); menu(a); } };
        private int find(float px, float py, float more) { boolean side = wide(); for (int i = 1; i <= PLACES; i++) { Rect r = small[i - 1]; if (px >= r.left - (side ? more : more / 10) && px <= r.right + (side ? more : more / 10) && py >= r.top - (side ? more / 10 : more) && py <= r.bottom + (side ? more / 10 : more)) return i; } return -1; }
        private void press(View v, boolean in) { v.animate().cancel(); if (in) v.animate().scaleX(0.9f).scaleY(0.9f).setStartDelay(0).setDuration(130).setInterpolator(new android.view.animation.DecelerateInterpolator()).withEndAction(null).start(); else v.animate().scaleX(1).scaleY(1).setStartDelay(0).setDuration(550).setInterpolator(BLOOM).withEndAction(null).start(); }
        private void press(int i) { if (i < 1) return; App a = mine(i); if (a == null) press(add[i - 1], true); else if (a.place == i) { front(a); sit(a, true, 0.9f, 0, 0, FIRM, FIRM_DAMP); } else press(gone[i - 1], true); }
        private void release(int i) { if (i < 1) return; App a = mine(i); if (a == null) press(add[i - 1], false); else { if (a.place == i) sit(a, true); press(gone[i - 1], false); } }

        private void pass(int i) { if (i < 1) return; if (mine(i) == null) return; passed++; due.add(i); turn.run(); }
        private final Runnable turn = new Runnable() { @Override public void run() {
            MAIN.removeCallbacks(this); long now = SystemClock.uptimeMillis(); if (due.isEmpty()) { if (mode == IDLE && passed > 0) { if (popped + 1 >= passed) Health.solved(ID, "Swipes over the apps"); else Health.problem(ID, "Swipes over the apps", "Only " + popped + " of " + passed + " apps jumped out as the finger passed them"); passed = popped = 0; } return; } if (now < next) { MAIN.postDelayed(this, next - now); return; }
            App a = mine(due.poll()); popped++; if (a != null && a.place != 0 && !closing) { next = now + 52; fly.fast(1500L); pop(a, true); } MAIN.postDelayed(this, 52);
        } };
        @Override public boolean onTouch(View v, MotionEvent e) {
            if (closing) return true; if (e.getActionMasked() == MotionEvent.ACTION_DOWN) endedBy = naming ? e.getDownTime() : 0; if (naming) { if (e.getActionMasked() == MotionEvent.ACTION_DOWN) naming(false); mode = IDLE; return true; } float px = e.getX(), py = e.getY();
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN: x = px; y = py; mode = LOOK; on = find(x, y, 0); free = on < 1 && at(0) == null && big.contains(Math.round(x), Math.round(y)); fly.fast(1200L); press(on); if (free) press(blank, true); MAIN.removeCallbacks(hold); if (on > 0) MAIN.postDelayed(hold, 430); return true;
                case MotionEvent.ACTION_MOVE:
                    if (mode == DONE || mode == IDLE) return true; float dx = px - x, dy = py - y, out = wide() ? dx : dy, along = wide() ? dy : dx; App held = mine(on);
                    if (mode == LOOK && Math.hypot(dx, dy) > 10 * d) { MAIN.removeCallbacks(hold); if (free) { free = false; press(blank, false); } fly.fast(4000L); if (held != null && held.place == on && out > Math.abs(along) * 1.2f) { mode = PULL; if (!held.pinned) shoot(held, null); } else { mode = SLIDE; passed = popped = 0; due.clear(); int first = on; if (first > 0) { release(first); pass(first); } } }
                    if (mode == PULL) { if (held == null || held.place != on) { mode = DONE; return true; } float by = Math.max(0, out) * (held.pinned ? 0.22f : 1), k = 1 - 0.1f * Math.min(1, Math.max(0, out) / (70 * d)); sit(held, false, k, wide() ? by : 0, wide() ? 0 : by, SOFT, SOFT_DAMP); }
                    else if (mode == SLIDE) { for (int i = 0; i <= e.getHistorySize(); i++) { int now = i < e.getHistorySize() ? find(e.getHistoricalX(i), e.getHistoricalY(i), 60 * d) : find(px, py, 60 * d); if (now == on || now < 1) continue; if (on > 0 && mine(on) == null) release(on); int step = on < 1 || now > on ? 1 : -1; for (int j = on < 1 ? now : on + step; ; j += step) { if (mine(j) == null) { if (j == now) press(j); } else pass(j); if (j == now) break; } on = now; } }
                    return true;
                case MotionEvent.ACTION_UP:
                    MAIN.removeCallbacks(hold); int was = mode; mode = IDLE; if (was == DONE || was == IDLE) return true; App a = mine(on);
                    if (was == PULL) { if (a == null) return true; float far = wide() ? px - x : py - y; if (a.pinned) { sit(a, true); wiggle(pin[on - 1]); } else if (far > 70 * d) { Haptics.tick(getContext()); drop(a); } else sit(a, true); return true; }
                    if (was == SLIDE) { if (on > 0 && a == null) release(on); turn.run(); return true; }
                    if (free) { free = false; press(blank, false); int to = free(); if (to > 0) pick(to, big); return true; }
                    if (on > 0) { release(on); if (a == null) pick(on, null); else if (a.place == 0) rest(a); else pop(a, false); } else if (at(0) != null && !big.contains(Math.round(x), Math.round(y))) close(at(0)); return true;
                default: MAIN.removeCallbacks(hold); if (mode != DONE) { if (on > 0) release(on); if (free) press(blank, false); } free = false; mode = IDLE; return true;
            }
        }
    }
    private void wiggle(final View v) { Haptics.tick(getContext()); android.animation.ObjectAnimator o = android.animation.ObjectAnimator.ofFloat(v, "rotation", 0, -24, 20, -12, 7, 0); o.setDuration(460); o.start(); }

    private void menu(final App a) {
        if (picker != null || closing) return; final boolean on = a.pinned; DeskPick p = DeskPick.menu(this, getContext(), new Rect(spot(a.home)), screen, new String[]{on ? "Unpin" : "Pin", "Full screen", "Close"}, new String[]{on ? "ic_ps_x_desk_pinned" : "ic_ps_x_desk_pin", "ic_ps_x_desk_full", "ic_ps_x_desk_close"}, new DeskPick.Choice() { @Override public void chosen(int i) { if (closing || !apps.contains(a)) return; if (i == 0) pin(a); else if (i == 1) close(a); else shoot(a, new Runnable() { @Override public void run() { if (!closing) drop(a); } }); } });
        open(p);
    }

    private void pick(final int place, Rect from) {
        if (picker != null || closing) return; HashSet<String> in = new HashSet<String>(); for (App a : apps) in.add(a.app); final boolean jump = at(0) == null;
        open(DeskPick.apps(this, getContext(), from == null ? new Rect(spot(place)) : new Rect(from.centerX() - Math.round(40 * d), from.centerY() - Math.round(40 * d), from.centerX() + Math.round(40 * d), from.centerY() + Math.round(40 * d)), screen, in, new DeskPick.Added() { @Override public void added(final App a, final boolean pinned) { new Guarded() { @Override void go() throws Throwable {
            if (closing || mine(place) != null || a.app == null) return; if (a.icon == null) label(getContext().getPackageManager(), a); a.place = a.home = place; a.pinned = pinned; apps.add(a); cover(a); sit(a, false, 0.6f, 0, 0, SOFT, SOFT_DAMP); a.cover.setAlpha(0); a.cover.animate().alpha(1).setDuration(200).start(); fly.fast(1200L); Bg.handler().post(new Runnable() { @Override public void run() { soften(a, null, 0); } }); make(a); keepApps(); if (jump) pop(a, false); else place(true); Haptics.tick(getContext());
        } }.run(); } }));
    }
    private void open(DeskPick p) { picker = p; addView(p, new LayoutParams(-1, -1)); requestLayout(); fly.fast(900L); typing(true); }

    @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) { DeskPick p = picker; if (e.getKeyCode() != android.view.KeyEvent.KEYCODE_BACK) return super.dispatchKeyEvent(e); if (p != null) return p.dispatchKeyEvent(e); if (naming) { if (e.getAction() == android.view.KeyEvent.ACTION_UP) naming(false); return true; } if (e.getAction() == android.view.KeyEvent.ACTION_UP && !e.isCanceled() && at(0) == null && !spent()) backs(); return true; }

    void typing(boolean on) {
        if (!isAttachedToWindow() || closing) return; if (picker != null || naming || begun && at(0) == null) on = true; try { WindowManager.LayoutParams p = (WindowManager.LayoutParams) getLayoutParams(); int was = p.flags; if (on) p.flags &= ~WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE; else p.flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE; if (was != p.flags) windows.updateViewLayout(this, p); if (!on && was != p.flags) focus(); Health.solved(ID, "Search"); } catch (Throwable t) { Health.problem(ID, "Search", String.valueOf(t)); }
    }
    void unpick(DeskPick p) { if (picker != p) return; picker = null; drops(false); requestLayout(); typing(false); }
    void quick() { fly.fast(900L); }

    private void region() throws Throwable {
        final Class<?> type = Class.forName("android.view.ViewTreeObserver$OnComputeInternalInsetsListener"); final int[] at = new int[2];
        Xp.callMethod(getViewTreeObserver(), "addOnComputeInternalInsetsListener", Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, new InvocationHandler() { @Override public Object invoke(Object proxy, Method m, Object[] args) {
            if (m.getDeclaringClass() == Object.class) return m.getName().equals("equals") ? (Object) (proxy == args[0]) : m.getName().equals("hashCode") ? (Object) System.identityHashCode(proxy) : "PixelDesk";
            Xp.callMethod(args[0], "setTouchableInsets", 3); Region r = (Region) Xp.getObjectField(args[0], "touchableRegion"); getLocationInWindow(at); if (closing) r.setEmpty(); else { r.set(0, 0, getWidth(), getHeight()); App a = at(0); if (picker == null && !naming && begun && a != null && a.cover == null) r.op(big, Region.Op.DIFFERENCE); } return null;
        } }));
    }
    @Override protected void onConfigurationChanged(Configuration c) { super.onConfigurationChanged(c); post(new Guarded() { @Override void go() { Rect was = new Rect(big); measure(); if (was.equals(big) || closing) return; for (App a : apps) { a.going = false; LayoutParams at = new LayoutParams(big.width(), big.height()); at.leftMargin = big.left; at.topMargin = big.top; if (a.view != null) a.view.setLayoutParams(at); if (a.cover != null) a.cover.setLayoutParams(new LayoutParams(at)); } frame(); place(false); } }); }
}
