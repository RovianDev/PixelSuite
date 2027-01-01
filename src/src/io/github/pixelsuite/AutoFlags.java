package io.github.pixelsuite;

import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

final class AutoFlags {
    private AutoFlags() {}

    abstract static class Apps {
        static final int ALL = 4, THESE = 5;
        final int kind; final boolean keep;

        Apps(int kind, boolean keep) { this.kind = kind; this.keep = keep; }

        abstract Collection<String> names();
    }

    static String answer(ClassLoader cl, Map<String, Object> want, final Runnable read, final String readName) throws Exception {
        Map<String, List<Method>> found = DexLook.each(PixelKit.sContext, cl, want.keySet().toArray(new String[0]));
        StringBuilder missing = new StringBuilder();
        for (final Map.Entry<String, Object> w : want.entrySet()) {
            final Object answer = w.getValue(); final String name = w.getKey(); boolean ok = false;
            for (Method m : found.get(name)) {
                Class<?> r = m.getReturnType(); Xp.Callback c;
                if (m.getParameterTypes().length != 0) continue;
                if (answer instanceof Apps ? r.isPrimitive() || r == String.class : answer instanceof Boolean ? r != boolean.class : answer instanceof Long ? r != long.class : r != String.class) continue;
                if (answer instanceof Apps) { final Apps apps = (Apps) answer; c = new Xp.Callback() {
                    private Object from, to; private Collection<String> with;
                    @Override protected void afterHookedMethod(Xp.Param p) {
                        Object was = p.getResult(); if (was == null) return; Collection<String> names = apps.names();
                        synchronized (this) { if (was != from || !names.equals(with)) try { to = list(was, apps, names); from = was; with = names; } catch (Throwable t) { to = was; Log.w("AutoFlags", name + ": " + t); } p.setResult(to); }
                    }
                }; } else c = new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { p.setResult(answer); if (read != null && name.equals(readName)) read.run(); } };
                if (Xp.hookMethod(m, c) != null) ok = true;
            }
            if (!ok) missing.append(missing.length() == 0 ? "" : ", ").append(name.substring(name.indexOf("__") + 2));
        }
        return missing.toString();
    }

    static boolean late() { return android.os.SystemClock.elapsedRealtime() - android.os.Process.getStartElapsedRealtime() > 30000; }

    private static Object list(Object was, Apps apps, Collection<String> mine) throws Exception {
        LinkedHashSet<String> names = new LinkedHashSet<String>();
        if (apps.keep) for (Field f : was.getClass().getDeclaredFields()) if (!Modifier.isStatic(f.getModifiers()) && List.class.isAssignableFrom(f.getType())) { f.setAccessible(true); for (Object o : (List<?>) f.get(was)) if (o instanceof String) names.add((String) o); }
        names.addAll(mine);
        ByteArrayOutputStream b = new ByteArrayOutputStream(); b.write(8); b.write(apps.kind);
        for (String n : names) { byte[] t = n.getBytes(StandardCharsets.UTF_8); b.write(18); int l = t.length; while (l > 127) { b.write(l & 127 | 128); l >>>= 7; } b.write(l); b.write(t, 0, t.length); }
        Class<?> base = was.getClass().getSuperclass();
        for (Method m : base.getDeclaredMethods()) {
            Class<?>[] a = m.getParameterTypes();
            if (Modifier.isStatic(m.getModifiers()) && a.length == 2 && a[0] == base && a[1] == byte[].class && m.getReturnType() == base) { m.setAccessible(true); return m.invoke(null, was, b.toByteArray()); }
        }
        throw new IllegalStateException("no way to make a list");
    }
}
