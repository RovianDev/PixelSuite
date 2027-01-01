package io.github.pixelsuite;

import android.os.Handler;
import android.os.Looper;
import android.util.SparseArray;

import java.lang.reflect.Method;

final class StatusBarRegions {
    private StatusBarRegions() {}

    private static final long MOST = 4500; private static volatile long HOLD_MS = 2400;
    private static final java.util.HashMap<Integer, Long> replayedAt = new java.util.HashMap<Integer, Long>();

    private static final java.util.HashMap<Integer, Boolean> replayedLocked = new java.util.HashMap<Integer, Boolean>();
    private static final SparseArray<Object[]> lastRegions = new SparseArray<Object[]>();
    private static final SparseArray<Runnable> pending = new SparseArray<Runnable>();
    private static final ThreadLocal<Boolean> passing = new ThreadLocal<Boolean>();
    private static Handler main;

    private static final SparseArray<Long> emptySince = new SparseArray<Long>();
    private static boolean locked() {
        try {
            android.content.Context c = Health.app();
            android.app.KeyguardManager km = c == null ? null : (android.app.KeyguardManager) c.getSystemService(android.content.Context.KEYGUARD_SERVICE);
            return km != null && km.isKeyguardLocked();
        } catch (Throwable t) { return false; }
    }
    private static void trace(String s) { Health.trace("StatusBarRegions", "sbr " + s); }
    private static long now() { return android.os.SystemClock.uptimeMillis(); }

    static void install(ClassLoader cl) {
        try {
            Class<?> cq = Xp.findClass("com.android.systemui.statusbar.CommandQueue", cl);
            if (cq == null) return;
            main = new Handler(Looper.getMainLooper());
            for (final Method m : cq.getDeclaredMethods()) {
                if (!"onSystemBarAttributesChanged".equals(m.getName())) continue;
                final Class<?>[] t = m.getParameterTypes();
                int ri = -1;
                for (int i = 0; i < t.length; i++) if (t[i].isArray() && t[i].getComponentType().getName().endsWith("AppearanceRegion")) { ri = i; break; }
                if (ri < 0 || t.length == 0 || t[0] != int.class) continue;
                final int regionsAt = ri;
                m.setAccessible(true);
                Xp.hookMethod(m, new Xp.Callback() {
                    @Override protected void beforeHookedMethod(Xp.Param p) {
                        if (Boolean.TRUE.equals(passing.get())) return;
                        Object a = p.args[regionsAt];
                        if (!(p.args[0] instanceof Integer)) return;
                        final int display = (Integer) p.args[0];
                        synchronized (lastRegions) {
                            Runnable old = pending.get(display);
                            if (old != null) { main.removeCallbacks(old); pending.remove(display); }
                            Object[] regions = a instanceof Object[] ? (Object[]) a : null;
                            if (regions != null && regions.length > 0) {
                                Long since = emptySince.get(display);
                                if (since != null) {
                                    emptySince.remove(display); trace("d" + display + " regions back after " + (now() - since) + " ms (" + regions.length + ")" + (old != null ? " covered" : " after replay"));

                                    Long shown = replayedAt.remove(display);
                                    boolean lockedThen = Boolean.TRUE.equals(replayedLocked.remove(display));
                                    long gap = old != null || shown == null ? -1 : now() - shown;

                                    if (gap >= 0 && gap <= 1200 && (lockedThen || locked())) { trace("d" + display + " gap " + gap + " ms on the lock screen: not counted"); gap = -1; }
                                    if (gap >= 0 && gap <= 1200) { long had = HOLD_MS; HOLD_MS = Math.min(MOST, had + gap + 500); trace("waits " + HOLD_MS + " ms from now on"); if (had >= MOST) Health.problem("StatusBarRegions", "status bar icons flashed", "the status bar was without its icon colours for " + gap + " ms, right after the " + had + " ms cover ran out"); } else if (old != null) Health.solved("StatusBarRegions", "status bar icons flashed");
                                } else { replayedAt.remove(display); replayedLocked.remove(display); }
                                lastRegions.put(display, regions);
                                return;
                            }
                            Object[] keep = lastRegions.get(display);
                            if (regions != null && emptySince.get(display) == null) emptySince.put(display, now());
                            if (regions == null || keep == null) { trace("d" + display + (regions == null ? " null regions: passed" : " empty, nothing saved: uncovered")); return; }

                            if (locked()) { trace("d" + display + " empty on the lock screen: passed"); return; }
                            trace("d" + display + " empty: covered with " + keep.length + (old != null ? " (again)" : ""));
                            final Object self = p.thisObject;
                            final Object[] original = p.args.clone();
                            p.args[regionsAt] = keep;
                            Runnable later = new Runnable() { public void run() {
                                synchronized (lastRegions) { if (pending.get(display) != this) return; pending.remove(display); lastRegions.remove(display); }
                                trace("d" + display + " still empty after " + HOLD_MS + " ms: replayed");
                                boolean lockedNow = locked();
                                synchronized (lastRegions) { replayedAt.put(display, now()); replayedLocked.put(display, lockedNow); }
                                passing.set(Boolean.TRUE);
                                try { m.invoke(self, original); } catch (Throwable ignored) { } finally { passing.set(Boolean.FALSE); }
                            } };
                            pending.put(display, later);
                            main.postDelayed(later, HOLD_MS);
                        }
                    }
                });
            }
        } catch (Throwable ignored) { }
    }
}
