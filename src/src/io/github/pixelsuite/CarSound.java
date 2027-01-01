package io.github.pixelsuite;

import android.content.Context;
import android.media.MediaCodec;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Process;
import android.os.SystemClock;
import android.view.MotionEvent;

import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.List;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicInteger;

final class CarSound {
    private CarSound() {}
    static final String HEALTH = "CarSound", CATCH = "Catches up", WAITS = "Picture waits"; private static final String TAG = "CarSound", MEDIA = "MEDIA";
    private static final String FULL = "Audio transmission queue reached the max capacity of %d frames, dropping incoming frame", HAND = "Injecting extra silent buffer into AAC encoder.", DIRECT = "Shutting down SynchronousAudioProcessor.", FIRST = "Sent first audio frame for stream type %s.", FRAME = "video encoder returned error %s", NEW = "codec config %d", LEFT = "negative remaining frames:%d";

    private static final int PICTURE = 120, EXTRA = 35, MOST = 500;
    private static Handler sWork;

    static void start(Context c, ClassLoader cl) {
        if (PixelKit.value(AutoAny.KEY) == 0) return;
        try { DexLook.prepare(c, FULL, HAND, DIRECT, FIRST, FRAME, NEW, LEFT); HandlerThread t = new HandlerThread(TAG); t.start(); sWork = new Handler(t.getLooper()); sound(c, cl); }
        catch (Throwable t) { Health.problem(HEALTH, CATCH, "After the connection got stuck, the sound in your car can stay late: this Android Auto changed: " + t); }
        try { picture(c, cl); } catch (Throwable t) { Health.problem(HEALTH, WAITS, "Videos in your car are a little ahead of their sound: this Android Auto changed: " + t); }
    }
    private static Method one(List<Method> all, Class<?> back, int with) { for (Method m : all) if (m.getReturnType() == back && m.getParameterTypes().length == with) return m; throw new IllegalStateException("not found"); }

    private static WeakReference<Object> sQueue = new WeakReference<Object>(null), sTracker = new WeakReference<Object>(null);
    private static float sFrame, sStock, sUsual, sMean, sHeld; private static long sLast, sSince, sSaid, sQuiet, sLeave; private static int sSkip, sSkipped; private static boolean sOpen, sGaveUp;

    private static void sound(Context c, ClassLoader cl) throws Exception {
        Method into = one(DexLook.methods(c, cl, FULL), boolean.class, 1), sent = one(DexLook.methods(c, cl, FIRST), void.class, 0); final Class<?> queue = into.getDeclaringClass();
        int n = 0; for (Method m : DexLook.methods(c, cl, HAND)) { if (n > 0) break; for (Constructor<?> make : m.getDeclaringClass().getDeclaredConstructors()) { n++; Xp.hookMethod(make, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { Object q = media(p.thisObject) ? held(p.thisObject, queue) : null; if (q != null) sQueue = new WeakReference<Object>(q); } }); } }
        Xp.hookMethod(into, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { if (sSkip > 0 && p.thisObject == sQueue.get() && skip()) p.setResult(false); } });
        for (Method m : DexLook.methods(c, cl, DIRECT)) for (Method x : m.getDeclaringClass().getDeclaredMethods()) if (x.getReturnType() == void.class && x.getParameterTypes().length == 1 && into.getParameterTypes()[0] == x.getParameterTypes()[0]) { Xp.hookMethod(x, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { if (sSkip > 0 && media(p.thisObject) && skip()) p.setResult(null); } }); }
        Xp.hookMethod(sent, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { try { sent(p.thisObject); } catch (Throwable t) { Health.problem(HEALTH, CATCH, "After the connection got stuck, the sound in your car can stay late: " + t); } } });
        if (n == 0) throw new IllegalStateException("its sound is sent another way");
    }

    private static boolean media(Object o) { try { for (Field f : o.getClass().getDeclaredFields()) if (f.getType() == String.class && !Modifier.isStatic(f.getModifiers())) { f.setAccessible(true); if (MEDIA.equals(f.get(o))) return true; } } catch (Throwable ignored) { } return false; }
    private static Object held(Object o, Class<?> what) { try { for (Field f : o.getClass().getDeclaredFields()) if (f.getType() == what && Modifier.isFinal(f.getModifiers())) { f.setAccessible(true); return f.get(o); } } catch (Throwable ignored) { } return null; }
    private static boolean tracks(Object o) throws Exception {
        if (o == sTracker.get()) return true; String name = ""; float ms = 0;
        for (Field f : o.getClass().getDeclaredFields()) { if (Modifier.isStatic(f.getModifiers()) || !Modifier.isFinal(f.getModifiers())) continue; f.setAccessible(true); if (f.getType() == String.class) name += f.get(o); else if (f.getType() == float.class) ms = f.getFloat(o); }
        if (!name.contains("_MEDIA")) return false; if (!(ms > 1 && ms < 500)) throw new IllegalStateException("a frame of " + ms + " ms"); sTracker = new WeakReference<Object>(o); sFrame = ms; sLast = 0; return true;
    }

    private static synchronized void sent(Object tracker) throws Exception {
        if (!tracks(tracker)) return; long now = SystemClock.elapsedRealtime(); sSound = now;
        if (sLast == 0 || now - sLast > 4000) { sStock = 0; sMean = 0; sHeld = 0; sUsual = 0; sSince = now; sLast = now; sQuiet = now + 1700; sOpen = true; sSkip = 0; sSkipped = 0; sGaveUp = false; }
        float left = sStock - (now - sLast) / sFrame; sLast = now; if (left < -.5f && now - sSince > 1500) { sQuiet = now; sOpen = true; sGaveUp = false; if (sUsual == 0) sUsual = 5.5f; }
        sStock = Math.max(0, left) + 1; sMean = sMean == 0 ? sStock : sMean + (sStock - sMean) * .25f;
        if (sOpen) {
            if (sSkip > 0 && now - sLeave > 5000) { sSkip = 0; sGaveUp = true; Health.problem(HEALTH, CATCH, "After the connection got stuck, the sound in your car stayed late: nothing was left out"); }
            if (sSkip > 0 || now - sQuiet < 800) return; sOpen = false; sHeld = sMean; if (sUsual == 0) sUsual = Math.max(2, Math.min(8, sHeld)); measured();
        } else { float back = (sHeld - sMean) * .01f; sStock += back; sMean += back; }
        if (now - sSaid < 1000) return; sSaid = now; final int more = Math.round(sHeld - sUsual), late = Math.max(0, Math.min(MOST, Math.round(sHeld * sFrame) + EXTRA - PICTURE));
        sWork.post(() -> { boolean video = AutoAny.watching(); if (video && more >= 3 && !sGaveUp) synchronized (CarSound.class) { if (sOpen) return; sSkip = more; sOpen = true; sLeave = SystemClock.elapsedRealtime(); Health.trace(HEALTH, "the connection got stuck: " + Math.round(sHeld * sFrame) + " ms of sound are waiting in the car, usual are " + Math.round(sUsual * sFrame)); } else sWait = video && late >= 25 ? late : 0; });
    }

    private static void measured() {
        if (sSkipped == 0) return; if (sHeld - sUsual < 3) { Health.trace(HEALTH, "the sound caught up: " + sSkipped + " frames of " + Math.round(sFrame) + " ms left out, " + Math.round(sHeld * sFrame) + " ms are waiting in the car"); Health.solved(HEALTH, CATCH); sSkipped = 0; }
        else if (sSkipped > 60) { sGaveUp = true; sSkipped = 0; Health.problem(HEALTH, CATCH, "After the connection got stuck, the sound in your car stayed late"); }
    }
    private static synchronized boolean skip() { if (sSkip <= 0) return false; sSkip--; sSkipped++; sQuiet = SystemClock.elapsedRealtime(); return true; }

    private static final class Shot { Object to; Screen on; ByteBuffer data; MediaCodec.BufferInfo info; long due; boolean owes; }
    private static final ArrayDeque<Shot> sLine = new ArrayDeque<Shot>(); private static Handler sSend; private static Method sGive;
    private static volatile int sWait; private static volatile long sSound, sTouch; private static float sNow; private static long sMoved, sDue; private static int sLost; private static boolean sWaited;

    private static final class Screen { AtomicInteger left; int owed; }
    private static final WeakHashMap<Object, Screen> sScreens = new WeakHashMap<Object, Screen>(), sBy = new WeakHashMap<Object, Screen>(); private static Class<?> sKind; private static Field sLeft; private static int sTries;

    private static void places(Context c, ClassLoader cl) throws Exception {
        Method sent = one(DexLook.methods(c, cl, LEFT), void.class, 0); sKind = sent.getDeclaringClass(); final java.util.ArrayList<Field> all = new java.util.ArrayList<Field>(); for (Field f : sKind.getDeclaredFields()) if (f.getType() == AtomicInteger.class && !Modifier.isStatic(f.getModifiers())) { f.setAccessible(true); all.add(f); }
        if (all.isEmpty()) throw new IllegalStateException("it counts its pictures in another way"); final ThreadLocal<int[]> before = new ThreadLocal<int[]>();
        Xp.hookMethod(sent, new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) throws Throwable {
                if (sLeft == null) { int[] n = new int[all.size()]; for (int i = 0; i < n.length; i++) n[i] = ((AtomicInteger) all.get(i).get(p.thisObject)).get(); before.set(n); return; }
                synchronized (sLine) { Screen s = sScreens.get(p.thisObject); if (s != null && s.owed > 0) { s.owed--; s.left.incrementAndGet(); } }
            }
            @Override protected void afterHookedMethod(Xp.Param p) throws Throwable {
                int[] n = before.get(); if (sLeft != null || n == null) return; before.remove(); Field one = null; int found = 0; for (int i = 0; i < n.length; i++) if (n[i] > 0 && ((AtomicInteger) all.get(i).get(p.thisObject)).get() == n[i] - 1) { one = all.get(i); found++; }
                if (found == 1) sLeft = one; else if (++sTries == 600) Health.problem(HEALTH, WAITS, "Videos in your car are a little ahead of their sound: Android Auto counts its pictures in another way");
            }
        });
    }

    private static Screen screen(Object to) {
        Screen s = sBy.get(to); if (s != null || sLeft == null) return s;
        try {
            for (Field f : to.getClass().getDeclaredFields()) { if (f.getType().isPrimitive() || Modifier.isStatic(f.getModifiers())) continue; f.setAccessible(true); Object owner = f.get(to); if (owner == null) continue;
                for (Field g : owner.getClass().getDeclaredFields()) { if (Modifier.isStatic(g.getModifiers()) || !g.getType().isAssignableFrom(sKind) || g.getType() == Object.class) continue; g.setAccessible(true); Object screen = g.get(owner); if (!sKind.isInstance(screen)) continue;
                    s = sScreens.get(screen); if (s == null) { s = new Screen(); s.left = (AtomicInteger) sLeft.get(screen); sScreens.put(screen, s); } sBy.put(to, s); return s; } }
        } catch (Throwable t) { Health.problem(HEALTH, WAITS, "Videos in your car are a little ahead of their sound: " + t); } return null;
    }

    private static void picture(Context c, ClassLoader cl) throws Exception {
        List<Method> all = DexLook.methods(c, cl, FRAME), fresh = DexLook.methods(c, cl, NEW); Method give = null, anew = null;
        for (Method m : all) for (Method x : m.getDeclaringClass().getDeclaredMethods()) { Class<?>[] a = x.getParameterTypes(); if (a.length != 2 || a[0] != ByteBuffer.class || a[1] != MediaCodec.BufferInfo.class) continue; if (fresh.contains(x)) anew = x; else give = x; }
        if (give == null || anew == null) throw new IllegalStateException("its pictures are sent another way");
        HandlerThread t = new HandlerThread("CarPicture", Process.THREAD_PRIORITY_URGENT_DISPLAY); t.start(); sSend = new Handler(t.getLooper()); give.setAccessible(true); sGive = give; places(c, cl);
        Xp.hookMethod(anew, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { synchronized (sLine) { for (Shot s : sLine) never(s); sLine.clear(); sLine.notifyAll(); } } });
        Xp.hookMethod(give, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { if (Thread.currentThread() != t && hold(p.thisObject, (ByteBuffer) p.args[0], (MediaCodec.BufferInfo) p.args[1])) p.setResult(null); } });

        Xp.hookMethod(method(MotionEvent.class, "obtain", 14), new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { sTouch = SystemClock.elapsedRealtime(); } });
    }
    private static Method method(Class<?> in, String name, int with) { for (Method m : in.getDeclaredMethods()) if (m.getName().equals(name) && m.getParameterTypes().length == with && Modifier.isPublic(m.getModifiers()) && m.getParameterTypes()[4].isArray()) return m; throw new IllegalStateException("no touches"); }

    private static float holds(long now) {
        float want = now - sSound < 700 && now - sTouch > 2500 ? sWait : 0, past = now - sMoved; sMoved = now;
        if (past > 1000) sNow = want; else sNow = sNow < want ? Math.min(want, sNow + past * .1f) : Math.max(want, sNow - past * .5f); return sNow;
    }
    private static boolean hold(Object to, ByteBuffer data, MediaCodec.BufferInfo info) {
        long now = SystemClock.elapsedRealtime(); synchronized (sLine) {
            float wait = sLost > 5 ? 0 : holds(now); if (wait < 1 && sLine.isEmpty()) return false; Screen on = screen(to); if (on == null) return false;
            if (sLine.size() > 60 && sLost <= 5) { sLost = 6; Health.problem(HEALTH, WAITS, "Videos in your car are a little ahead of their sound: its pictures piled up"); }
            for (int i = 0; i < 15 && !sLine.isEmpty() && SystemClock.elapsedRealtime() - sLine.peek().due > 80; i++) try { sLine.wait(20); } catch (InterruptedException e) { Thread.currentThread().interrupt(); break; }
            Shot s = new Shot(); s.to = to; s.on = on; ByteBuffer from = data.duplicate(); from.rewind(); s.data = ByteBuffer.allocate(from.remaining()); s.data.put(from); s.data.flip(); s.info = new MediaCodec.BufferInfo(); s.info.set(0, info.size, info.presentationTimeUs, info.flags);
            s.due = sDue = Math.max(sDue, now + Math.round(wait)); sLine.add(s); if (on.left.get() > 0) { on.left.decrementAndGet(); on.owed++; s.owes = true; } sSend.postDelayed(CarSound::next, Math.max(0, s.due - SystemClock.elapsedRealtime()));
        } return true;
    }
    private static void never(Shot s) { if (s.owes && s.on.owed > 0) s.on.owed--; }
    private static void next() {
        Shot s; synchronized (sLine) { s = sLine.peek(); } if (s == null) return;
        try { sGive.invoke(s.to, s.data, s.info); if (sLost <= 5) sLost = 0; if (!sWaited && sWait > 0 && sNow >= sWait) { sWaited = true; Health.solved(HEALTH, WAITS); } }
        catch (Throwable t) { synchronized (sLine) { never(s); } while (t.getCause() != null) t = t.getCause(); if (++sLost == 5) Health.problem(HEALTH, WAITS, "Videos in your car are a little ahead of their sound: " + t); }
        synchronized (sLine) { sLine.remove(s); sLine.notifyAll(); }
    }
}
