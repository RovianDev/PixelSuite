package io.github.pixelsuite;

import android.content.Context;
import android.graphics.Rect;
import android.telephony.SignalStrength;
import android.util.Log;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class AutoPicture {
    private AutoPicture() {}
    static final String HEALTH = AutoOrder.HEALTH, FILE = "suite_screen";
    private static final String TAG = "AutoPicture", ASKED = "Config received %s", MAY = "car sent wrong configuration index ", SHAPE = "DisplayParams(selectedIndex=", TOOLS = "Overriding HU video configuration refresh rate on this device tier.", BARS = "SecurityException getting signal level, returning unknown.";

    static void start(Context c, ClassLoader cl) {
        try { DexLook.prepare(c, ASKED, MAY, SHAPE, TOOLS); picture(c, cl); } catch (Throwable t) { Health.problem(HEALTH, "Picture", "Android Auto takes the resolution your car asks for first: " + t.getMessage()); }
    }
    private static final class Ask { List<?> list; int best = -1; boolean busy; Object at; StringBuilder said = new StringBuilder(); }
    private static final ThreadLocal<Ask> sAsk = new ThreadLocal<Ask>();
    private static Method one(List<Method> all, Class<?> back, Class<?> arg) { Method out = null; for (Method m : all) if (m.getReturnType() == back && m.getParameterTypes().length == 1 && (arg == null || m.getParameterTypes()[0] == arg)) out = m; if (out == null) throw new IllegalStateException("changed"); return out; }

    private static void picture(final Context c, ClassLoader cl) throws Exception {
        final Method asked = one(DexLook.methods(c, cl, ASKED), void.class, null), may = one(DexLook.methods(c, cl, MAY), boolean.class, int.class), speed = one(DexLook.methods(c, cl, TOOLS), int.class, null); final Class<?> shape = DexLook.owner(c, cl, SHAPE), config = speed.getParameterTypes()[0]; Method crop = null;
        for (Method m : speed.getDeclaringClass().getDeclaredMethods()) if (Modifier.isStatic(m.getModifiers()) && m.getReturnType() == Rect.class && m.getParameterTypes().length == 1 && m.getParameterTypes()[0] == config) crop = m;
        if (crop == null || shape == null) throw new IllegalStateException("changed"); crop.setAccessible(true); final Method size = crop;
        final ArrayList<Field> lists = new ArrayList<Field>(), shapes = new ArrayList<Field>(); for (Field f : may.getDeclaringClass().getDeclaredFields()) { if (Modifier.isStatic(f.getModifiers())) continue; f.setAccessible(true); if (List.class.isAssignableFrom(f.getType())) lists.add(f); else if (f.getType() == shape) shapes.add(f); }
        if (lists.isEmpty()) throw new IllegalStateException("no list");
        Xp.hookMethod(asked, new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) { Ask a = new Ask(); try { a.list = numbers(p.args[0]); } catch (Throwable t) { Health.problem(HEALTH, "Picture", String.valueOf(t)); } sAsk.set(a); }
            @Override protected void afterHookedMethod(Xp.Param p) {
                Ask a = sAsk.get(); sAsk.remove(); if (a == null || a.at == null) return;
                try { for (Field f : shapes) { Object now = f.get(a.at); if (now != null) { keep(c, String.valueOf(now), a.said.toString()); Health.solved(HEALTH, "Picture"); return; } } } catch (Throwable t) { Health.problem(HEALTH, "Picture", String.valueOf(t)); }
            }
        });
        Xp.hookMethod(may, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) {
            Ask a = sAsk.get(); if (a == null || a.busy) return; a.at = p.thisObject; if (!Boolean.TRUE.equals(p.getResult()) || a.list == null || a.list.size() < 2) return;
            try {
                if (a.best < 0) {
                    a.busy = true; List<?> all = null; for (Field f : lists) { List<?> l = (List<?>) f.get(p.thisObject); if (l != null && !l.isEmpty() && config.isInstance(l.get(0))) all = l; } long most = -1; if (all == null) return;
                    for (Object n : a.list) { int i = ((Number) n).intValue(); if (i < 0 || i >= all.size()) continue; Rect r = (Rect) size.invoke(null, all.get(i)); long dots = (long) r.width() * r.height(); boolean ok = n.equals(p.args[0]) || Boolean.TRUE.equals(may.invoke(p.thisObject, i)); a.said.append(a.said.length() == 0 ? "" : ", ").append(r.width()).append("x").append(r.height()).append(ok ? "" : " (not by this phone)"); if (ok && dots > most) { most = dots; a.best = i; } }
                }
                if (a.best >= 0 && a.best != ((Integer) p.args[0]) && after(a.list, (Integer) p.args[0], a.best)) p.setResult(false);
            } catch (Throwable t) { Health.problem(HEALTH, "Picture", "Android Auto takes the resolution your car asks for first: " + t); } finally { a.busy = false; }
        } });
    }
    private static boolean after(List<?> list, int now, int then) { int a = -1, b = -1; for (int i = 0; i < list.size(); i++) { int n = ((Number) list.get(i)).intValue(); if (n == now && a < 0) a = i; if (n == then) b = i; } return b > a; }
    private static List<?> numbers(Object message) throws Exception { for (Field f : message.getClass().getDeclaredFields()) { if (Modifier.isStatic(f.getModifiers()) || !List.class.isAssignableFrom(f.getType())) continue; f.setAccessible(true); List<?> l = (List<?>) f.get(message); if (l != null && !l.isEmpty() && l.get(0) instanceof Integer) return new ArrayList<Object>(l); } return null; }

    private static void keep(Context c, String s, String offered) {
        StringBuilder out = new StringBuilder(); for (String n : new String[]{"dispWidth", "dispHeight", "dpi", "fps", "codecWidth", "codecHeight"}) { Matcher m = Pattern.compile("\\b" + n + "=(\\d+)").matcher(s); if (!m.find()) throw new IllegalStateException("no " + n); out.append(out.length() == 0 ? "" : ",").append(m.group(1)); }
        c.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putString("screen", out.toString()).apply();
    }

    static String known() {
        String dir = "/data/user/0/" + AutoAny.CAR + "/shared_prefs/", screen = null; boolean low = false; List<String> file = Root.global("cat " + dir + FILE + ".xml " + dir + "suite_car.xml 2>/dev/null; true"); if (file == null) return null;
        for (String l : file) { Matcher m = Pattern.compile("name=\"(screen|bar)\">([^<]*)<").matcher(l); while (m.find()) if (m.group(1).equals("screen")) screen = m.group(2); else low = m.group(2).equals("bottom"); }
        if (screen == null) return null; String[] p = screen.split(","); return p.length < 2 ? null : p[0] + "," + p[1] + "," + (low ? 1 : 0);
    }
}
