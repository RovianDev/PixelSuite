package io.github.pixelsuite;

import android.graphics.Rect;
import android.view.Display;
import android.view.View;
import android.view.ViewGroup;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;

final class TubeWide {
    private TubeWide() {}
    static final String HEALTH = "TubeWide", LINE = "Three videos at half"; private static volatile boolean sOn; private static int sTwo;
    private static final HashSet<Class<?>> DONE = new HashSet<Class<?>>();

    static void hook(ClassLoader cl) {
        try {
            int n = 0; Class<?> c = Class.forName("com.google.android.libraries.elements.converters.layout.FlowLayoutManager", false, cl);
            for (Method m : c.getDeclaredMethods()) { Class<?>[] a = m.getParameterTypes(); if (a.length != 1 || m.getReturnType() != void.class || !rows(a[0])) continue; n++;
                Xp.hookMethod(m, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { try { if (p.args[0] != null) answers(p.args[0].getClass()); } catch (Throwable t) { bad(t); } } }); }
            if (n == 0) bad(new NoSuchMethodException("rows"));
        } catch (Throwable t) { bad(t); }
    }
    private static boolean rows(Class<?> c) { if (!c.isInterface()) return false; int rect = 0, num = 0; for (Method m : c.getMethods()) if (m.getParameterTypes().length == 1 && m.getParameterTypes()[0] == int.class) { if (m.getReturnType() == Rect.class) rect++; if (m.getReturnType() == int.class) num++; } return rect == 1 && num >= 3; }
    private static void answers(Class<?> c) {
        synchronized (DONE) { if (!DONE.add(c)) return; } for (Method m : c.getDeclaredMethods()) if (m.getReturnType() == int.class && m.getParameterTypes().length == 1 && m.getParameterTypes()[0] == int.class && !Modifier.isStatic(m.getModifiers()))
            Xp.hookMethod(m, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { if (!sOn || !Integer.valueOf(2).equals(p.getResult())) return; p.setResult(3); } });
    }

    private static Field sNum, sHelp, sHelpNum; private static ArrayList<Field> sNums; private static ArrayList<Field[]> sHelps;
    private static void learn(Object m) throws Exception {
        if (sNum != null || sNums != null && sNums.isEmpty()) return; ArrayList<Field> n = new ArrayList<Field>(); ArrayList<Field[]> h = new ArrayList<Field[]>();
        for (Class<?> c = m.getClass(); c != null && c != Object.class; c = c.getSuperclass()) { if (!c.getName().endsWith("FlowLayoutManager")) continue; for (Field f : c.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers()) || Modifier.isFinal(f.getModifiers()) && f.getType() == int.class) continue; Class<?> t = f.getType();
            if (t == int.class) { f.setAccessible(true); if (f.getInt(m) == 3) n.add(f); } else if (!t.isPrimitive() && !t.isInterface() && !t.getName().startsWith("android.") && !t.getName().startsWith("java.")) { f.setAccessible(true); Object o = f.get(m); if (o != null) for (Field x : o.getClass().getDeclaredFields()) if (x.getType() == int.class && !Modifier.isStatic(x.getModifiers()) && !Modifier.isFinal(x.getModifiers())) { x.setAccessible(true); if (x.getInt(o) == 3) h.add(new Field[]{f, x}); } } } }
        if (sNums != null) { n.retainAll(sNums); ArrayList<Field[]> k = new ArrayList<Field[]>(); for (Field[] x : h) for (Field[] y : sHelps) if (x[0].equals(y[0]) && x[1].equals(y[1])) k.add(x); h = k; }
        sNums = n; sHelps = h; if (n.size() == 1 && h.size() == 1) { sNum = n.get(0); sHelp = h.get(0)[0]; sHelpNum = h.get(0)[1]; } Health.trace(HEALTH, "the number of videos: " + n.size() + " and " + h.size() + " places");
    }

    static void before(View v, Object m) {
        try { on(v); if (!sOn || sNum == null || m == null || sNum.getInt(m) != 2 || v.getWidth() / v.getResources().getDisplayMetrics().density < WIDE) return; sNum.setInt(m, 3); Object o = sHelp.get(m); if (o != null && sHelpNum.getInt(o) == 2) sHelpNum.setInt(o, 3); } catch (Throwable t) { bad(t); }
    }
    private static final float WIDE = 880f;
    private static void on(View v) {
        View top = v.getRootView(); Display d = v.getDisplay(); int w = top.getWidth(), h = top.getHeight(); if (w == 0) return; boolean on = d != null && d.getDisplayId() != 0 && w >= h * .72f && w <= h * 1.15f;
        if (on != sOn) { sOn = on; sTwo = 0; }
    }

    static void laid(final ViewGroup v, final Object m) {
        try {
            float wide = v.getWidth() / v.getResources().getDisplayMetrics().density; Display d = v.getDisplay(); if (wide < WIDE || d == null || d.getDisplayId() == 0) return; int two = 0, three = 0;
            for (int i = 0; i + 1 < v.getChildCount(); i++) { View a = v.getChildAt(i), b = v.getChildAt(i + 1); if (a.getTop() != b.getTop() || a.getHeight() < 60 || a.getLeft() == b.getLeft()) continue; float part = a.getWidth() / (float) v.getWidth(); if (part > .42f && part < .52f) two++; else if (part > .27f && part < .36f) three++; }
            if (three > 0) { learn(m); sTwo = 0; if (sOn) Health.solved(HEALTH, LINE); } else if (sOn && two > 0 && ++sTwo == 12) Health.problem(HEALTH, LINE, "YouTube shows two videos in a row at exactly half of the car's screen, not three.");
        } catch (Throwable t) { bad(t); }
    }
    static boolean car(View v) { Display d = v.getDisplay(); return d != null && d.getDisplayId() != 0; }
    static void bad(Throwable t) { Health.problem(HEALTH, LINE, "YouTube shows two videos in a row at exactly half of the car's screen: this version changed: " + t); }
}
