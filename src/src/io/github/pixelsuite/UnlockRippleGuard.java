package io.github.pixelsuite;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.WeakHashMap;

final class UnlockRippleGuard {
    private UnlockRippleGuard() {}

    private static final String NODE = "com.android.systemui.surfaceeffects.compose.RippleEffectNode";
    private static final String SHADE = "com.android.systemui.shade.NotificationShadeWindowControllerImpl";
    private static final long STEP_MS = 50, DEFAULT_MS = 800, GIVE_UP_MS = 1500;
    private static final int TRACE_MAX = 40;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final WeakHashMap<Object, Run> RUNS = new WeakHashMap<Object, Run>();
    private static final WeakHashMap<Object, WeakReference<View>> HOSTS = new WeakHashMap<Object, WeakReference<View>>();
    private static ClassLoader sLoader;
    private static Field sProgress, sConfig, sRoot;
    private static Method sGet, sSet, sDrawContent, sNotify;
    private static Object sNotifyOn;
    private static boolean sChecking, sRootWas, sNotifyTried;
    private static int sTraced;

    private static final class Run {
        long startAt, duration = DEFAULT_MS;
        float last = -1f;
        int same, skipped;
        boolean ended, done, seenShown, unlock;
        WeakReference<View> host;
    }

    private static final Runnable CHECK = new Runnable() {
        @Override public void run() {
            boolean more = false;
            try { more = check(null); } catch (Throwable t) { Health.caught(t); }
            if (more) MAIN.postDelayed(this, STEP_MS); else sChecking = false;
        }
    };

    static void install(ClassLoader cl) {
        final Class<?> node;
        try { node = cl.loadClass(NODE); } catch (Throwable older) { return; }
        sLoader = cl;
        try {
            if (empty(node)) { Health.solved("UnlockRippleGuard", "unlock effect guard not placed"); return; }
            sProgress = node.getDeclaredField("rawProgress$delegate");
            sProgress.setAccessible(true);
            try { sConfig = node.getDeclaredField("shaderConfig"); sConfig.setAccessible(true); } catch (Throwable none) { }
            int n = 0;
            boolean draw = false;
            StringBuilder has = new StringBuilder();
            for (Method m : node.getDeclaredMethods()) {
                has.append(' ').append(m.getName());
                if (Modifier.isStatic(m.getModifiers())) continue;
                if (m.getName().equals("draw") && m.getParameterTypes().length == 1) draw = true;
                if (!m.getName().startsWith("startProgressAnimatableJob")) continue;
                Xp.hookMethod(m, new Xp.Callback() {
                    @Override protected void afterHookedMethod(Xp.Param p) { try { started(p.thisObject); } catch (Throwable t) { Health.caught(t); } }
                });
                n++;
            }
            if (n == 0 || !draw) { Health.problem("UnlockRippleGuard", "unlock effect guard not placed", "the unlock effect's " + (n == 0 ? "start" : "drawing") + " wasn't found in this System UI (it has:" + has + "), so the flash at the top when locking after a fingerprint unlock isn't prevented"); return; }
            Xp.hookAllMethods(node, "draw", new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) { try { draw(p); } catch (Throwable t) { Health.caught(t); } }
            });
        } catch (Throwable t) {
            Health.problem("UnlockRippleGuard", "unlock effect guard not placed", "the unlock effect's progress couldn't be reached in this System UI (" + t + "), so the flash at the top when locking after a fingerprint unlock isn't prevented");
            return;
        }
        try {
            Class<?> shade = cl.loadClass(SHADE);
            for (Class<?> k = shade; k != null && sRoot == null; k = k.getSuperclass()) {
                try { sRoot = k.getDeclaredField("mWindowRootView"); sRoot.setAccessible(true); } catch (NoSuchFieldException none) { }
            }
            if (sRoot != null) Xp.hookAllMethods(shade, "apply", new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) { sRootWas = rootVisible(p.thisObject); }
                @Override protected void afterHookedMethod(Xp.Param p) { try { applied(p.thisObject); } catch (Throwable t) { Health.caught(t); } }
            });
        } catch (Throwable ignored) { }
    }

    private static boolean empty(Class<?> c) { for (Field f : c.getDeclaredFields()) if (!Modifier.isStatic(f.getModifiers())) return false; return true; }

    private static void started(Object node) {
        Run r = new Run();
        r.startAt = SystemClock.uptimeMillis();
        try { if (sConfig != null) { Object c = sConfig.get(node); Field d = c.getClass().getDeclaredField("duration"); d.setAccessible(true); long ms = ((Number) d.get(c)).longValue(); if (ms > 0 && ms < 10000) r.duration = ms; } } catch (Throwable ignored) { }
        r.unlock = unlockEffect(node);
        WeakReference<View> known = HOSTS.get(node);
        if (known == null) {
            View found = null;
            try { found = findHost(node); } catch (Throwable ignored) { }
            known = new WeakReference<View>(found);
            HOSTS.put(node, known);
            Health.trace("UnlockRippleGuard", (r.unlock ? "unlock" : "ripple") + " effect: " + (found == null ? "its window wasn't found, watching " + (r.unlock ? "the lock screen window" : "its movement only") : "drawn in " + found.getClass().getSimpleName()));
        }
        View host = known.get();
        if (host != null) { r.host = known; r.seenShown = shown(host); }
        else if (r.unlock) r.seenShown = sRootWas || sRoot == null;
        RUNS.put(node, r);
        if (!sChecking) { sChecking = true; MAIN.postDelayed(CHECK, STEP_MS); }
    }

    private static boolean unlockEffect(Object node) {
        for (String f : new String[]{"onAnimationStarted", "onAnimationFinished", "onAnimationCanceled"}) {
            try {
                Field x = node.getClass().getDeclaredField(f);
                x.setAccessible(true);
                Object v = x.get(node);
                if (v != null && v.getClass().getName().contains("AuthRipple")) return true;
            } catch (Throwable ignored) { }
        }
        return false;
    }

    private static View findHost(Object node) {
        IdentityHashMap<Object, Boolean> seen = new IdentityHashMap<Object, Boolean>();
        ArrayDeque<Object[]> queue = new ArrayDeque<Object[]>();
        queue.add(new Object[]{node, 0});
        seen.put(node, Boolean.TRUE);
        int budget = 400;
        while (!queue.isEmpty() && budget-- > 0) {
            Object[] at = queue.poll();
            int depth = (Integer) at[1];
            for (Class<?> k = at[0].getClass(); k != null && k != Object.class; k = k.getSuperclass()) {
                Field[] fields;
                try { fields = k.getDeclaredFields(); } catch (Throwable t) { continue; }
                for (Field f : fields) {
                    if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive() || f.getType().isArray()) continue;
                    Object v;
                    try { f.setAccessible(true); v = f.get(at[0]); } catch (Throwable t) { continue; }
                    if (v == null || seen.containsKey(v)) continue;
                    if (v instanceof View) return (View) v;
                    if (depth >= 3) continue;
                    String name = v.getClass().getName();
                    if (!name.startsWith("androidx.compose.ui.") && !name.startsWith("com.android.systemui.")) continue;
                    seen.put(v, Boolean.TRUE);
                    queue.add(new Object[]{v, depth + 1});
                }
            }
        }
        return null;
    }

    private static boolean shown(View v) {
        try { return v.isAttachedToWindow() && v.getWindowVisibility() == View.VISIBLE && v.isShown(); }
        catch (Throwable t) { return true; }
    }

    private static float progress(Object node) {
        try {
            Object state = sProgress.get(node);
            if (state == null) return Float.NaN;
            if (sGet == null || !sGet.getDeclaringClass().isInstance(state)) {
                sGet = state.getClass().getMethod("getFloatValue");
                sSet = state.getClass().getMethod("setFloatValue", float.class);
            }
            return (Float) sGet.invoke(state);
        } catch (Throwable t) { return Float.NaN; }
    }

    private static boolean check(View hiddenRoot) {
        boolean more = false;
        long now = SystemClock.uptimeMillis();
        for (Map.Entry<Object, Run> e : new ArrayList<Map.Entry<Object, Run>>(RUNS.entrySet())) {
            Object node = e.getKey();
            Run r = e.getValue();
            if (node == null || r == null || r.ended || r.done) continue;
            float p = progress(node);
            if (Float.isNaN(p)) { r.done = true; continue; }
            if (p >= 1f) { r.done = true; note((r.unlock ? "unlock" : "ripple") + " effect finished by itself " + (now - r.startAt) + " ms after it started"); continue; }
            View host = r.host == null ? null : r.host.get();
            if (host != null) {
                if (shown(host)) r.seenShown = true;
                else if (r.seenShown || hiddenRoot != null) { end(node, r, p, "its window was hidden"); continue; }
            } else if (r.unlock && hiddenRoot != null) { end(node, r, p, "the lock screen window was hidden"); continue; }
            if (hiddenRoot != null) { more = true; continue; }
            if (p > 0f && p == r.last) { if (++r.same >= 3) { end(node, r, p, "it stopped moving"); continue; } }
            else { r.same = 0; r.last = p; }
            if (now - r.startAt > r.duration + GIVE_UP_MS) { end(node, r, p, "it never finished"); continue; }
            more = true;
        }
        return more;
    }

    private static void end(Object node, Run r, float from, String why) {
        try {
            sSet.invoke(sProgress.get(node), 1f);
            r.ended = true;
            flush();
            note((r.unlock ? "unlock" : "ripple") + " effect ended at " + Math.round(from * 100) + "%, " + (SystemClock.uptimeMillis() - r.startAt) + " ms after it started (" + why + "): nothing of it is left for the next lock");
        } catch (Throwable t) {
            r.done = true;
            Health.problem("UnlockRippleGuard", "unlock effect not ended", "the fingerprint unlock effect was left part-way and couldn't be ended (" + t + "), so it may flash at the top at the next lock");
        }
    }

    private static void note(String text) {
        if (sTraced++ < TRACE_MAX) Health.trace("UnlockRippleGuard", text);
    }

    private static void flush() {
        try {
            if (!sNotifyTried) {
                sNotifyTried = true;
                Class<?> companion = sLoader.loadClass("androidx.compose.runtime.snapshots.Snapshot$Companion");
                Method m = companion.getDeclaredMethod("sendApplyNotifications");
                m.setAccessible(true);
                if (!Modifier.isStatic(m.getModifiers())) {
                    Field f = sLoader.loadClass("androidx.compose.runtime.snapshots.Snapshot").getDeclaredField("Companion");
                    f.setAccessible(true);
                    sNotifyOn = f.get(null);
                }
                sNotify = m;
            }
            if (sNotify != null) sNotify.invoke(sNotifyOn);
        } catch (Throwable ignored) { sNotify = null; }
    }

    private static void draw(Xp.Param p) throws Exception {
        Run r = RUNS.get(p.thisObject);
        if (r == null || !r.ended || p.args == null || p.args.length != 1 || p.args[0] == null) return;
        float v = progress(p.thisObject);
        if (!(v < 1f)) return;
        Object scope = p.args[0];
        if (sDrawContent == null || !sDrawContent.getDeclaringClass().isInstance(scope)) {
            Method m = null;
            for (Class<?> k = scope.getClass(); k != null && m == null; k = k.getSuperclass()) {
                try { m = k.getDeclaredMethod("drawContent"); } catch (NoSuchMethodException none) { }
            }
            if (m == null) return;
            m.setAccessible(true);
            sDrawContent = m;
        }
        sDrawContent.invoke(scope);
        p.setResult(null);
        if (r.skipped++ == 0) Health.trace("UnlockRippleGuard", (r.unlock ? "unlock" : "ripple") + " effect went on from " + Math.round(v * 100) + "% after it was ended: not drawn");
    }

    private static boolean rootVisible(Object shade) {
        try { Object v = sRoot.get(shade); return v instanceof View && ((View) v).getVisibility() == View.VISIBLE; }
        catch (Throwable t) { return sRootWas; }
    }

    private static void applied(Object shade) throws Exception {
        boolean now = rootVisible(shade);
        if (now == sRootWas) return;
        Object root = sRoot.get(shade);
        if (!(root instanceof View)) return;
        if (!now) { check((View) root); return; }

        for (Map.Entry<Object, Run> e : new ArrayList<Map.Entry<Object, Run>>(RUNS.entrySet())) {
            Object node = e.getKey();
            Run r = e.getValue();
            if (node == null || r == null || r.ended || r.done || !r.seenShown) continue;
            View host = r.host == null ? null : r.host.get();
            if (host != null ? host.getRootView() != root : !r.unlock) continue;
            float p = progress(node);
            if (!(p < 1f)) continue;
            end(node, r, p, "it was still unfinished when the lock screen window came back");
            Health.problem("UnlockRippleGuard", "unlock effect left unfinished", "the fingerprint unlock effect was still at " + Math.round(p * 100) + "% when the lock screen window was shown again, so it may have flashed at the top");
        }
    }
}
