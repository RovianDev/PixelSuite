package io.github.pixelsuite;

import android.content.Context;
import android.os.SystemClock;
import android.util.Pair;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

final class AutoLeave {
    private AutoLeave() {}
    private static final String TAG = "AutoLeave", LINE = "Leaving an app", IN = "startChoreographedWindowAnimation(%s, %s)", OUT = "startContentWindowAnimation"; private static volatile long sIn; private static volatile boolean sMine;

    static void start(Context c, ClassLoader cl) throws Exception {
        Method in = null, out = null; for (Method m : DexLook.methods(c, cl, IN)) if (m.getParameterTypes().length == 2 && m.getParameterTypes()[0] == boolean.class) in = m; for (Method m : DexLook.methods(c, cl, OUT)) if (m.getParameterTypes().length == 0 && m.getReturnType() == void.class) out = m;
        if (in == null || out == null || in.getDeclaringClass() != out.getDeclaringClass()) throw new IllegalStateException("not found"); final Method go = out; go.setAccessible(true);
        Xp.hookMethod(in, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { sIn = SystemClock.uptimeMillis(); if (PixelKit.value(AutoAny.KEY) == 0) return; try { if (!leaving(p.thisObject)) return; sMine = true; try { go.invoke(p.thisObject); } finally { sMine = false; } if (leaving(p.thisObject)) bad("it still waits"); else Health.solved(AutoAny.HEALTH, LINE); } catch (Throwable t) { bad(String.valueOf(t)); } } });
        Xp.hookMethod(go, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { if (sMine || PixelKit.value(AutoAny.KEY) == 0) return; long late = SystemClock.uptimeMillis() - sIn; if (late > 150 && late < 900) try { if (leaving(p.thisObject)) { bad(late + " ms late"); } } catch (Throwable t) { bad(String.valueOf(t)); } } });
        Health.placed();
    }
    private static void bad(String why) { Health.problem(AutoAny.HEALTH, LINE, "The app you leave in your car flashes over the list of apps: " + why); }

    private static boolean leaving(Object o) throws Exception {
        for (Field f : o.getClass().getDeclaredFields()) { if (f.getType() != List.class || Modifier.isStatic(f.getModifiers())) continue; f.setAccessible(true); List<?> l = (List<?>) f.get(o); if (l == null || l.isEmpty()) continue;
            for (Object w : l.toArray()) for (Field g : o.getClass().getDeclaredFields()) { if (g.getType().isPrimitive() || Modifier.isStatic(g.getModifiers()) || g.getType().getName().startsWith("java.") || g.getType().getName().startsWith("android.os.")) continue; g.setAccessible(true); Object m = g.get(o), v; if (m == null) continue; try { Method get = m.getClass().getMethod("get", Object.class); get.setAccessible(true); v = get.invoke(m, w); } catch (NoSuchMethodException e) { continue; } if (v instanceof Pair && !started(w, ((Pair<?, ?>) v).first)) return true; }
        } return false;
    }

    private static boolean started(Object w, Object move) throws Exception { for (Class<?> c = w.getClass(); c != null && c != Object.class; c = c.getSuperclass()) for (Field f : c.getDeclaredFields()) if (f.getType() == AtomicReference.class && !Modifier.isStatic(f.getModifiers())) { f.setAccessible(true); AtomicReference<?> r = (AtomicReference<?>) f.get(w); if (r != null && r.get() == move) return true; } return false; }
}
