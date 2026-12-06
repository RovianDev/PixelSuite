package io.github.pixelsuite;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.WeakHashMap;

final class KeepSyncBadge {
    private KeepSyncBadge() {}
    static final String ACTION = "io.github.roviandev.phone.KEEP_SYNC", KEEP = "com.google.android.keep";
    private static final String DIALER = "io.github.roviandev.phone";
    private static volatile boolean sIgnoredSaid;

    private static void ignored(String from) {
        if (sIgnoredSaid) return;
        sIgnoredSaid = true;
        if (from == null) Health.problem("KeepSyncBadge", "keep sync signal without its sender", "a Keep sync signal came without saying which app sent it, so Keep's badge wasn't shown (only Pixel dialer 1.2 or newer is listened to)");
        else Health.trace("KeepSyncBadge", "keep sync: ignored a signal from " + from + " (only Pixel dialer's is listened to)");
    }
    private static final long LIMIT = 90000L;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final WeakHashMap<View, Boolean> icons = new WeakHashMap<View, Boolean>();
    private static final WeakHashMap<Object, Boolean> isKeep = new WeakHashMap<Object, Boolean>();
    private static final WeakHashMap<View, Long> drawn = new WeakHashMap<View, Long>();
    private static final WeakHashMap<Object, Boolean> marked = new WeakHashMap<Object, Boolean>();
    private static final android.graphics.Rect seen = new android.graphics.Rect();
    private static final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final RectF bar = new RectF();
    private static volatile boolean syncing, registered;
    private static float shown;
    private static ValueAnimator motion;
    private static WeakReference<TextView> bubble = new WeakReference<TextView>(null);
    private static WeakReference<View> bubbleAt = new WeakReference<View>(null), liftMark = new WeakReference<View>(null);
    private static float carriedShown = -1f;
    private static WeakReference<View> lastLift = new WeakReference<View>(null);
    private static boolean liftChecked; private static int liftMisses; private static float liftIcon;
    private static final WeakHashMap<View, int[]> seenAt = new WeakHashMap<View, int[]>();
    private static int frameNo, held; private static boolean lastOpen;
    private static Object allApps;
    private static final java.util.HashSet<String> told = new java.util.HashSet<String>();
    private static boolean ticking, tickFailed, verified; private static int frames, checks, misses; private static float bounce = 1f;
    private static Scene lastScene; private static int sceneAge;
    private static final Runnable expire = new Runnable() { @Override public void run() { if (syncing) { Health.trace("KeepSyncBadge", "keep sync: no end after 90 s, cleared"); set(false); } } };

    static void install() {
        Class<?> bubble = LauncherFeatures.type("BubbleTextView");

        boolean step = false;
        if (bubble != null) for (java.lang.reflect.Method m : bubble.getDeclaredMethods()) if (m.getName().equals("drawRunningAppIndicatorIfNecessary")) step = true;
        if (step) Xp.hookAllMethods(bubble, "drawRunningAppIndicatorIfNecessary", new Xp.Callback() {
            protected void afterHookedMethod(Xp.Param p) { paint(p, true); }
        });
        Xp.hookAllMethods(bubble, "onDraw", new Xp.Callback() {
            protected void beforeHookedMethod(Xp.Param p) { marked.remove(p.thisObject); }
            protected void afterHookedMethod(Xp.Param p) { if (!marked.containsKey(p.thisObject)) paint(p, false); }
        });
        Health.trace("KeepSyncBadge", "keep sync: pause mark drawn from " + (step ? "the icon's last drawing step, and from onDraw where that step doesn't run" : "onDraw (this launcher has no later step)"));
        Xp.Callback hold = new Xp.Callback() {
            protected void beforeHookedMethod(Xp.Param p) {
                if (!syncing) return;
                try {
                    for (Object a : p.args) {
                        String pkg = null;
                        if (a instanceof Intent) { Intent i = (Intent) a; pkg = i.getComponent() != null ? i.getComponent().getPackageName() : i.getPackage(); }
                        else if (a instanceof ComponentName) pkg = ((ComponentName) a).getPackageName();
                        if (!KEEP.equals(pkg)) continue;
                        p.setResult(null);
                        Health.trace("KeepSyncBadge", "keep sync: Keep not opened while the dialer is syncing");
                        MAIN.post(new Runnable() { @Override public void run() { nudge(); } });
                        return;
                    }
                } catch (Throwable error) { Health.caught(error); }
            }
        };
        Xp.hookAllMethods(android.app.Instrumentation.class, "execStartActivity", hold);
        Xp.hookAllMethods(android.content.pm.LauncherApps.class, "startMainActivity", hold);
    }

    private static void paint(Xp.Param p, boolean fromStep) {
        try {
            View v = (View) p.thisObject;
            if (!registered) register(v.getContext());
            if (!keep(v)) return;
            icons.put(v, Boolean.TRUE);
            if (fromStep) marked.put(v, Boolean.TRUE);
            if (shown > 0.005f && p.args.length > 0 && p.args[0] instanceof Canvas) { draw((Canvas) p.args[0], v, shown); drawn.put(v, android.os.SystemClock.uptimeMillis()); }
        } catch (Throwable error) { Health.caught(error); }
    }

    private static void register(Context c) {
        registered = true;
        try {
            Context app = c.getApplicationContext() != null ? c.getApplicationContext() : c;

            BroadcastReceiver heard = new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) {
                String from = null;
                try { from = (String) BroadcastReceiver.class.getMethod("getSentFromPackage").invoke(this); } catch (Throwable ignored) { }
                if (!DIALER.equals(from)) { ignored(from); return; }
                final boolean on = i != null && i.getBooleanExtra("on", false);
                MAIN.post(new Runnable() { @Override public void run() { set(on); } });
            } };
            Context.class.getMethod("registerReceiver", BroadcastReceiver.class, IntentFilter.class, String.class, Handler.class, int.class).invoke(app, heard, new IntentFilter(ACTION), null, MAIN, 2);
        } catch (Throwable error) { registered = false; Health.caught(error); Health.problem("KeepSyncBadge", "keep sync not heard", "the launcher couldn't listen for the dialer's Keep sync: " + error); }
    }

    private static boolean keep(View v) { return keepInfo(v.getTag()); }

    private static boolean keepInfo(Object info) {
        if (info == null) return false;
        Boolean known = isKeep.get(info);
        if (known == null) {
            boolean yes = false;
            try { ComponentName cn = (ComponentName) LauncherFeatures.call(info, "getTargetComponent"); yes = cn != null && KEEP.equals(cn.getPackageName()) && ((Number) LauncherFeatures.get(info, "itemType")).intValue() == 0; } catch (Throwable notAnApp) { }
            isKeep.put(info, known = yes);
        }
        return known;
    }

    private static void set(boolean on) {
        if (on == syncing && (on || shown == 0f)) { if (on) { MAIN.removeCallbacks(expire); MAIN.postDelayed(expire, LIMIT); } return; }
        syncing = on;
        if (on) { bubbleAt = new WeakReference<View>(null); lastOpen = false; misses = 0; checks = 0; frames = 0; verified = false; tickFailed = false; lastScene = null; held = 0; }
        MAIN.removeCallbacks(expire);
        if (on) MAIN.postDelayed(expire, LIMIT);
        Health.trace("KeepSyncBadge", "keep sync: " + (on ? "started" : "finished") + ", " + icons.size() + " Keep icon(s) known" + (!on && held > 0 ? "; " + held + " reading(s) where an icon was off screen for a frame or two and was kept" : ""));
        if (motion != null) motion.cancel();
        motion = ValueAnimator.ofFloat(shown, on ? 1f : 0f);
        motion.setDuration(on ? 260 : 420);
        motion.setInterpolator(on ? new android.view.animation.OvershootInterpolator(1.4f) : new android.view.animation.AccelerateDecelerateInterpolator());
        motion.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(ValueAnimator a) {
            shown = Math.max(0f, (Float) a.getAnimatedValue());
            for (View v : new java.util.ArrayList<View>(icons.keySet())) if (v != null) v.invalidate();
            View up = liftMark.get(); if (up != null) up.invalidate();
            schedule();
        } });
        motion.start();
        if (on) showBubble();
        schedule();
        if (on) { final long since = android.os.SystemClock.uptimeMillis(); MAIN.postDelayed(new Runnable() { @Override public void run() { check(since); } }, 700); }
    }

    private static boolean visible(View v) {
        if (v == null || !v.isAttachedToWindow() || !v.isShown() || v.getWidth() <= 0) return false;
        float a = 1f; View x = v;
        while (x != null) { a *= x.getAlpha(); if (a < 0.5f) return false; Object up = x.getParent(); x = up instanceof View ? (View) up : null; }
        return v.getGlobalVisibleRect(seen) && seen.width() >= v.getWidth() / 2 && seen.height() >= v.getHeight() / 2;
    }

    private static boolean onScreen(View v) {
        if (v == null || !keep(v)) return false;
        int[] at = seenAt.get(v);
        if (visible(v)) { if (at == null) seenAt.put(v, at = new int[1]); at[0] = frameNo; return true; }
        if (at == null || frameNo - at[0] > 4 || !v.isAttachedToWindow() || !v.isShown()) return false;
        held++;
        return true;
    }

    private static void keepIcons(View v, java.util.ArrayList<View> out, Class<?> bubble) {
        if (out.size() >= 12 || v.getVisibility() != View.VISIBLE) return;
        if (bubble.isInstance(v)) { if (keep(v)) out.add(v); return; }
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) keepIcons(g.getChildAt(i), out, bubble); }
    }

    private static void check(long since) {
        try {
            if (!syncing) return;
            Activity act = LauncherFeatures.activity.get(); if (act == null || act.getWindow() == null || !act.hasWindowFocus()) return;
            Class<?> bubble = LauncherFeatures.type("BubbleTextView"); if (bubble == null) return;
            java.util.ArrayList<View> found = new java.util.ArrayList<View>(); keepIcons(act.getWindow().getDecorView(), found, bubble);
            int on = 0, missing = 0;
            for (View v : found) { if (!visible(v)) continue; on++; Long at = drawn.get(v); if (at == null || at < since) missing++; }
            if (missing > 0) Health.problem("KeepSyncBadge", "keep pause mark not drawn", missing + " of " + on + " Keep icon(s) on screen had no pause mark 0.7 s into the dialer's sync");
            else Health.trace("KeepSyncBadge", "keep sync: pause mark drawn on " + on + " Keep icon(s) on screen");
        } catch (Throwable error) { Health.caught(error); }
    }

    private static void draw(Canvas c, View v, float k) {
        int size; try { size = ((Number) LauncherFeatures.get(v, "mIconSize")).intValue(); } catch (Throwable t) { size = Math.min(v.getWidth(), v.getHeight()); }
        mark(c, v.getScrollX() + v.getWidth() / 2f, v.getScrollY() + v.getPaddingTop() + size / 2f, size / 2f, k);
    }
    private static void mark(Canvas c, float cx, float cy, float r, float k) {
        float a = Math.min(1f, k);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xFF000000); paint.setAlpha(Math.round(96 * a));
        c.drawCircle(cx, cy, r * 0.96f, paint);
        float d = r * 0.46f * (0.6f + 0.4f * k);
        paint.setColor(0xFF202124); paint.setAlpha(Math.round(235 * a));
        c.drawCircle(cx, cy, d, paint);
        paint.setColor(0xFFFFFFFF); paint.setAlpha(Math.round(255 * a));
        float bw = d * 0.26f, bh = d * 0.9f, gap = d * 0.2f;
        bar.set(cx - gap - bw, cy - bh / 2f, cx - gap, cy + bh / 2f); c.drawRoundRect(bar, bw / 2f, bw / 2f, paint);
        bar.set(cx + gap, cy - bh / 2f, cx + gap + bw, cy + bh / 2f); c.drawRoundRect(bar, bw / 2f, bw / 2f, paint);
    }

    private static Boolean drawerState(Activity act) {
        try {
            if (act == null) return null;
            if (allApps == null) allApps = LauncherFeatures.type("LauncherState").getField("ALL_APPS").get(null);
            Object state = LauncherFeatures.launcherState(LauncherFeatures.call(act, "getStateManager"));
            return state == null ? null : Boolean.valueOf(state == allApps);
        } catch (Throwable error) { tell("the launcher's state can't be read: " + error); return null; }
    }
    private static boolean under(View v, String kind) {
        for (Object x = v.getParent(); x instanceof View; x = ((View) x).getParent()) if (x.getClass().getName().contains(kind)) return true;
        return false;
    }
    private static boolean inside(View v, View box) {
        for (Object x = v; x instanceof View; x = ((View) x).getParent()) if (x == box) return true;
        return false;
    }

    private static View appsView(Activity act) {
        try { Object v = LauncherFeatures.call(act, "getAppsView"); if (v instanceof View) return (View) v; } catch (Throwable error) { tell("the launcher didn't give its app drawer view: " + error); }
        for (View v : new java.util.ArrayList<View>(icons.keySet())) if (v != null && v.isAttachedToWindow())
            for (Object x = v.getParent(); x instanceof View; x = ((View) x).getParent()) if (x.getClass().getName().contains("AllAppsContainerView")) return (View) x;
        return null;
    }
    private static Class<?>[] home;
    private static Class<?> kind(String name) { try { return LauncherFeatures.type(name); } catch (Throwable error) { tell("this launcher has no " + name + " class: " + error); return null; } }

    private static void tell(String what) { if (told.add(what.length() > 60 ? what.substring(0, 60) : what)) Health.trace("KeepSyncBadge", "keep sync: " + what); }

    private static final class Scene {
        View lifted, apps; boolean open, list; Boolean state; int inApps; int[] appsAt;
        String say() { return "app drawer " + (open ? "showing" : "not showing") + " (its list on screen " + list + ", launcher state " + (state == null ? "unknown" : state ? "app drawer" : "not app drawer") + ", Keep icons on screen in it " + inApps + ")" + (lifted != null ? ", Keep's icon is being dragged" : ""); }
    }
    private static Scene scene(Activity act) {
        Scene s = new Scene();
        if (act == null) return s;
        s.lifted = lifted(act);
        s.apps = appsView(act);
        s.state = drawerState(act);
        if (s.apps != null) {
            try { Object list = LauncherFeatures.call(s.apps, "getActiveRecyclerView"); s.list = list instanceof View && visible((View) list); } catch (Throwable error) { tell("the app drawer didn't give its list: " + error); }
            for (View v : new java.util.ArrayList<View>(icons.keySet())) if (onScreen(v) && inside(v, s.apps)) s.inApps++;
        }

        s.open = s.inApps > 0 || Boolean.TRUE.equals(s.state) || (s.state == null && s.list);
        if (s.open && s.apps != null && s.apps.isAttachedToWindow()) s.appsAt = drawnAt(s.apps);
        return s;
    }

    private static boolean covered(View v, Scene s) {
        if (!s.open) return false;
        if (s.apps != null ? inside(v, s.apps) : under(v, "AllAppsContainerView")) return false;
        if (under(v, ".folder.Folder")) return false;
        if (home == null) home = new Class<?>[] { kind("Workspace"), kind("Hotseat") };
        if (home[0] != null && home[1] != null) {
            for (Object x = v.getParent(); x instanceof View; x = ((View) x).getParent()) if (home[0].isInstance(x) || home[1].isInstance(x)) return true;
            return false;
        }
        return s.appsAt != null && later(s.appsAt, drawnAt(v));
    }
    private static String where(View v, Scene s) {
        if (v == s.lifted) return "being dragged";
        return under(v, ".folder.Folder") ? "in an open folder" : (s.apps != null ? inside(v, s.apps) : under(v, "AllAppsContainerView")) ? "in the app drawer" : "on the home screen";
    }

    private static int[] drawnAt(View v) {
        java.util.ArrayList<Integer> at = new java.util.ArrayList<Integer>();
        for (View x = v; x.getParent() instanceof ViewGroup; x = (View) x.getParent()) at.add(0, ((ViewGroup) x.getParent()).indexOfChild(x));
        int[] out = new int[at.size()]; for (int i = 0; i < out.length; i++) out[i] = at.get(i);
        return out;
    }
    private static boolean later(int[] a, int[] b) {
        for (int i = 0; i < Math.min(a.length, b.length); i++) if (a[i] != b[i]) return a[i] > b[i];
        return a.length > b.length;
    }

    private static View lifted(Activity act) {
        try {
            Object drag = LauncherFeatures.get(LauncherFeatures.get(act, "mDragController"), "mDragObject");
            if (drag == null) return null;
            Object view = LauncherFeatures.get(drag, "dragView");
            if (!(view instanceof View) || !((View) view).isAttachedToWindow() || ((View) view).getWidth() <= 0) return null;
            Object info = null;
            for (String name : new String[] { "dragInfo", "originalDragInfo" }) { try { info = LauncherFeatures.get(drag, name); } catch (Throwable otherName) { } if (info != null) break; }
            if (!keepInfo(info)) return null;

            float size = 0f;
            try { Object from = LauncherFeatures.get(drag, "originalView"); if (from != null) size = ((Number) LauncherFeatures.get(from, "mIconSize")).floatValue(); }
            catch (Throwable otherLauncher) { tell("the launcher doesn't say how large the dragged icon is (" + otherLauncher + "); the mark on it is sized from the picture"); }
            liftIcon = size;
            return (View) view;
        } catch (Throwable error) { tell("the launcher's drag can't be read: " + error); return null; }
    }

    private static float liftRadius(View m) {
        float wide = Math.min(m.getWidth(), m.getHeight());
        if (liftIcon <= 0f || liftIcon > wide) return wide / 2f * 0.95f;

        return Math.max(liftIcon * 0.45f, (2f * liftIcon - wide) / 2f);
    }
    private static final class MarkView extends View {
        MarkView(Context c) { super(c); }
        @Override protected void onDraw(Canvas c) { if (shown > 0.005f) mark(c, getWidth() / 2f, getHeight() / 2f, liftRadius(this), shown); }
    }
    private static void drop() {
        View m = liftMark.get();
        if (m != null && m.getParent() instanceof ViewGroup) ((ViewGroup) m.getParent()).removeView(m);
        if (m != null) { liftMark = new WeakReference<View>(null); liftChecked = false; liftMisses = 0; }
        if (lastLift.get() != null) lastLift = new WeakReference<View>(null);
    }
    private static void carry(View lifted) {
        if (!syncing && shown <= 0.001f) { drop(); return; }
        View m = liftMark.get();
        if (lifted != null) { if (lastLift.get() != lifted) lastLift = new WeakReference<View>(lifted); }
        else {

            View was = lastLift.get();
            if (was != null && m != null && was.isAttachedToWindow() && was.isShown() && was.getAlpha() > 0.05f) lifted = was;
        }
        Activity act = LauncherFeatures.activity.get();
        ViewGroup root = lifted == null || act == null || act.getWindow() == null ? null : (ViewGroup) act.getWindow().getDecorView();
        if (root == null || !root.isAttachedToWindow() || lifted.getWidth() <= 0) { drop(); return; }
        if (m == null || m.getParent() != root) {
            if (m != null && m.getParent() instanceof ViewGroup) ((ViewGroup) m.getParent()).removeView(m);
            m = new MarkView(root.getContext());

            root.addView(m, new FrameLayout.LayoutParams(lifted.getWidth(), lifted.getHeight(), Gravity.TOP | Gravity.LEFT));
            liftMark = new WeakReference<View>(m); carriedShown = -1f; liftChecked = false; liftMisses = 0;
            Object in = lifted.getParent();
            Health.trace("KeepSyncBadge", "keep sync: pause mark put over the dragged icon (" + lifted.getWidth() + "x" + lifted.getHeight() + " px picture, icon " + (liftIcon > 0f ? Math.round(liftIcon) + " px" : "size not given") + ", drawn " + Math.round(lifted.getScaleX() * 100) + "% size, " + Math.round(lifted.getAlpha() * 100) + "% solid; it is a " + lifted.getClass().getSimpleName() + " in " + (in == null ? "nothing" : in.getClass().getSimpleName()) + ")");
        }
        ViewGroup.LayoutParams lp = m.getLayoutParams();
        if (lp.width != lifted.getWidth() || lp.height != lifted.getHeight()) { lp.width = lifted.getWidth(); lp.height = lifted.getHeight(); m.setLayoutParams(lp); }
        int[] at = new int[2], base = new int[2]; lifted.getLocationInWindow(at); root.getLocationInWindow(base);
        m.setPivotX(0f); m.setPivotY(0f); m.setScaleX(lifted.getScaleX()); m.setScaleY(lifted.getScaleY());
        if (m.getAlpha() != lifted.getAlpha()) m.setAlpha(lifted.getAlpha());
        float tx = at[0] - base[0] - m.getLeft(), ty = at[1] - base[1] - m.getTop();
        if (m.getTranslationX() != tx) m.setTranslationX(tx);
        if (m.getTranslationY() != ty) m.setTranslationY(ty);
        if (carriedShown != shown) { carriedShown = shown; m.invalidate(); }
    }

    private static void verifyLift(Scene s) {
        final View lifted = s.lifted, m = liftMark.get();
        if (lifted == null || shown < 0.95f) return;
        if (m == null || !m.isAttachedToWindow() || !m.isShown()) { liftMiss("there is no pause mark over the dragged Keep icon"); return; }

        if (lifted.getAlpha() < 0.05f || !lifted.isShown()) { liftMiss("the launcher's drag picture for Keep can't be seen (" + Math.round(lifted.getAlpha() * 100) + "% solid, " + (lifted.isShown() ? "shown" : "hidden") + "), so the pause mark on it can't either"); return; }
        final int[] a = new int[2], b = new int[2]; lifted.getLocationOnScreen(a); m.getLocationOnScreen(b);
        float lw = lifted.getWidth() * lifted.getScaleX(), mw = m.getWidth() * m.getScaleX();
        if (Math.abs(a[0] - b[0]) > 3 || Math.abs(a[1] - b[1]) > 3 || Math.abs(lw - mw) > 3) {
            liftMiss("the pause mark is " + (b[0] - a[0]) + " px to the side of the dragged Keep icon and " + (b[1] - a[1]) + " px below it (" + Math.round(mw) + " px wide over a " + Math.round(lw) + " px picture)");
            return;
        }
        if (liftChecked || lifted.getAlpha() < 0.99f) return;
        final float k = m.getScaleX(), d = liftRadius(m) * 0.46f;
        LookCheck.pixel(m, m.getWidth() / 2f * k, (m.getHeight() / 2f - d * 0.7f) * k, new LookCheck.Got() { @Override public void got(int argb) {
            if (liftMark.get() != m || !lifted.isAttachedToWindow() || shown < 0.95f || lifted.getAlpha() < 0.99f) return;
            int[] now = new int[2]; lifted.getLocationOnScreen(now);
            if (Math.abs(now[0] - a[0]) > 2 || Math.abs(now[1] - a[1]) > 2) return;
            boolean dark = ((argb >> 16) & 255) < 96 && ((argb >> 8) & 255) < 96 && (argb & 255) < 96;
            if (dark) { liftChecked = true; liftMisses = 0; Health.trace("KeepSyncBadge", "keep sync: pause mark checked on screen on the dragged icon: " + LookCheck.hex(argb) + " at the disc"); }
            else liftMiss("the dragged Keep icon is " + LookCheck.hex(argb) + " on screen where the dark pause disc should be");
        } });
    }
    private static void liftMiss(String wrong) {
        if (++liftMisses < 2) return;
        liftMisses = 0;
        Health.problem("KeepSyncBadge", "pause mark not on the dragged Keep icon", wrong);
    }

    private static View anchor(Scene s) {
        if (s.lifted != null) return s.lifted;
        View best = null; int[] bestAt = null;
        for (View v : new java.util.ArrayList<View>(icons.keySet())) {
            if (v != null && v.isAttachedToWindow() && !keep(v)) { icons.remove(v); continue; }
            if (!onScreen(v) || covered(v, s)) continue;
            int[] at = drawnAt(v);
            if (best == null || later(at, bestAt)) { best = v; bestAt = at; }
        }
        return best;
    }

    private static void showBubble() {
        try {
            Activity act = LauncherFeatures.activity.get(); if (act == null || act.getWindow() == null) return;
            final ViewGroup root = (ViewGroup) act.getWindow().getDecorView();
            if (!root.isAttachedToWindow()) return;
            TextView old = bubble.get();
            if (old != null && old.getParent() == root && old.isAttachedToWindow()) return;

            if (old != null && old.getParent() instanceof ViewGroup) ((ViewGroup) old.getParent()).removeView(old);
            float d = act.getResources().getDisplayMetrics().density;
            final TextView b = new TextView(act);
            b.setText(I18n.cs("Syncing dialer notes"));
            b.setTextSize(13); b.setSingleLine(true); b.setGravity(Gravity.CENTER);
            b.setPadding(Math.round(14 * d), Math.round(8 * d), Math.round(14 * d), Math.round(8 * d));
            int fill = FrostedSurface.holdMenuColor(act);
            GradientDrawable bg = new GradientDrawable(); bg.setColor(fill | 0xFF000000); bg.setCornerRadius(18 * d);
            boolean light = (0.2126 * ((fill >> 16) & 255) + 0.7152 * ((fill >> 8) & 255) + 0.0722 * (fill & 255)) > 150;
            bg.setStroke(Math.max(1, Math.round(d)), light ? 0x1F000000 : 0x33FFFFFF);
            b.setBackground(bg); b.setTextColor(light ? 0xFF1B1B1F : 0xFFF1F1F4);
            b.setElevation(8 * d);
            b.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            b.setAlpha(0f);
            root.addView(b, new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.START));
            bubble = new WeakReference<TextView>(b);
            bubbleAt = new WeakReference<View>(null);
        } catch (Throwable error) { Health.caught(error); }
    }

    private static final android.view.Choreographer.FrameCallback tick = new android.view.Choreographer.FrameCallback() { @Override public void doFrame(long nanos) {
        ticking = false;
        if (!syncing && shown <= 0.001f) { place(); drop(); return; }
        try {
            Activity act = LauncherFeatures.activity.get();
            boolean front = act != null && act.hasWindowFocus();

            if (front || (frames++ % 12) == 0) place();
            if (front && syncing && (++checks % 40) == 0) verify(act);
        } catch (Throwable error) { if (!tickFailed) { tickFailed = true; Health.caught(error); } }
        schedule();
    } };
    private static void schedule() { if (ticking) return; ticking = true; android.view.Choreographer.getInstance().postFrameCallback(tick); }

    private static void place() {
        TextView b = bubble.get();
        Activity act = LauncherFeatures.activity.get();
        if (syncing && act != null && act.getWindow() != null && act.getWindow().getDecorView().isAttachedToWindow() && (b == null || b.getParent() != act.getWindow().getDecorView() || !b.isAttachedToWindow())) { showBubble(); b = bubble.get(); }
        if (b == null || b.getParent() == null) return;
        try {

            if (lastScene == null || ++sceneAge > 5 || (lastScene.lifted != null && !lastScene.lifted.isAttachedToWindow())) { lastScene = scene(act); sceneAge = 0; }
            Scene s = lastScene;
            frameNo++;
            carry(s.lifted);
            View icon = anchor(s);

            if (syncing && (icon != bubbleAt.get() || s.open != lastOpen)) {
                boolean moved = icon != bubbleAt.get();
                bubbleAt = new WeakReference<View>(icon); lastOpen = s.open; misses = 0;
                Health.trace("KeepSyncBadge", "keep sync: bubble " + (icon == null ? "hidden, no Keep icon on screen" : "above the Keep icon " + where(icon, s)) + "; " + s.say());
                if (moved) checks = 20;
            }
            float k = icon == null ? 0f : Math.min(1f, shown);
            if (icon != null && b.getWidth() > 0) {
                int[] at = new int[2], base = new int[2]; icon.getLocationInWindow(at); ((View) b.getParent()).getLocationInWindow(base);
                float d = b.getResources().getDisplayMetrics().density;

                float wide = icon == s.lifted ? icon.getWidth() * icon.getScaleX() : icon.getWidth(), top = icon == s.lifted ? 0 : icon.getPaddingTop();
                float mid = at[0] - base[0] + wide / 2f;
                float x = mid - b.getWidth() / 2f, y = at[1] - base[1] + top - b.getHeight() - 6 * d;
                int w = ((View) b.getParent()).getWidth();
                x = Math.max(8 * d, Math.min(w - b.getWidth() - 8 * d, x));

                float tx = x - b.getLeft(), ty = y - b.getTop();
                if (b.getTranslationX() != tx) b.setTranslationX(tx);
                if (b.getTranslationY() != ty) b.setTranslationY(ty);
                b.setPivotX(mid - x); b.setPivotY(b.getHeight());
            }
            float sc = (0.7f + 0.3f * shown) * bounce;
            if (b.getAlpha() != k) b.setAlpha(k);
            if (b.getScaleX() != sc) { b.setScaleX(sc); b.setScaleY(sc); }
            if (!syncing && shown <= 0.001f) {
                ((ViewGroup) b.getParent()).removeView(b);
                bubble = new WeakReference<TextView>(null); lastScene = null;
            }
        } catch (Throwable error) { if (!tickFailed) { tickFailed = true; Health.caught(error); } }
    }

    private static void verify(Activity act) {
        try {
            if (act == null || act.getWindow() == null) return;
            Class<?> type = LauncherFeatures.type("BubbleTextView"); if (type == null) return;
            Scene s = scene(act);
            verifyLift(s);
            View want = s.lifted; int[] wantAt = null; int there = 0;
            if (want == null) {
                java.util.ArrayList<View> found = new java.util.ArrayList<View>(); keepIcons(act.getWindow().getDecorView(), found, type);
                for (View v : found) { if (!onScreen(v) || covered(v, s)) continue; there++; int[] at = drawnAt(v); if (want == null || later(at, wantAt)) { want = v; wantAt = at; } }
            } else there = 1;
            TextView b = bubble.get();
            boolean up = b != null && b.isAttachedToWindow() && b.getAlpha() > 0.5f && b.getWidth() > 0;
            String wrong = null;
            if (want == null) { if (up) wrong = "no Keep icon is on screen and the bubble is still showing"; }
            else if (shown > 0.95f) {
                if (!up) wrong = "a Keep icon is on screen " + where(want, s) + " and there is no bubble";
                else {
                    int[] i = new int[2], q = new int[2]; want.getLocationOnScreen(i); b.getLocationOnScreen(q);
                    float d = act.getResources().getDisplayMetrics().density;
                    float wide = want == s.lifted ? want.getWidth() * want.getScaleX() : want.getWidth(), top = i[1] + (want == s.lifted ? 0 : want.getPaddingTop());
                    float bw = b.getWidth() * b.getScaleX(), bh = b.getHeight() * b.getScaleY(), gap = top - (q[1] + bh), off = Math.abs((q[0] + bw / 2f) - (i[0] + wide / 2f));
                    boolean held = q[0] <= 10 * d || q[0] + bw >= act.getWindow().getDecorView().getWidth() - 10 * d;
                    if (gap < -8 * d || gap > 40 * d || (!held && off > Math.max(wide / 2f, 24 * d)))
                        wrong = "the bubble's lower edge is " + Math.round(gap) + " px above the top of the Keep icon " + where(want, s) + " and its middle " + Math.round(off) + " px to the side (wanted: 0 to " + Math.round(40 * d) + " px above, over the icon)";
                }
            }
            if (wrong == null) { if (misses > 0 || !verified) { verified = true; Health.trace("KeepSyncBadge", "keep sync: bubble checked on screen: " + (want == null ? "none wanted, none shown" : "above the Keep icon " + where(want, s)) + "; " + there + " Keep icon(s) to choose from"); } misses = 0; return; }
            if (++misses >= 2) { Health.problem("KeepSyncBadge", "keep bubble not at Keep's icon", wrong + "; " + s.say()); misses = 0; }
        } catch (Throwable error) { Health.caught(error); }
    }

    private static void nudge() {
        TextView b = bubble.get();
        if (b == null || b.getParent() == null) { showBubble(); return; }
        ValueAnimator a = ValueAnimator.ofFloat(1.12f, 1f);
        a.setDuration(320); a.setInterpolator(new android.view.animation.OvershootInterpolator(3f));
        a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(ValueAnimator x) { bounce = (Float) x.getAnimatedValue(); schedule(); } });
        a.start();
    }
}
