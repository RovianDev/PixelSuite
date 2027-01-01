package io.github.pixelsuite;

import android.content.ComponentName;
import android.content.Context;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;

final class AutoOrder {
    private AutoOrder() {}
    static final String TABS = "pixelsuite_x_auto_tabs", CAR = "pixelsuite_x_auto_order_car", MINE = "pixelsuite_x_auto_order_mine", PEOPLE = "pixelsuite_x_auto_people", HEALTH = "AutoOrder";
    static final String[] KEYS = {TABS, CAR, MINE, PEOPLE}, USUAL = {"car", "mine", "all"};
    private static final String[] IDS = {"ANDROID_AUTO_COMPATIBLE_APPS_ID", "ENTERTAINMENT_APPS_ID", "ALL_PHONE_APPS_ID"};
    private static final String TAG = "AutoOrder", LIST = "Car Optimized Apps", DATA = "GH.ShouldShowWorkData", MODEL = "com/google/android/apps/auto/components/phone/favorites/FavoritesModel", PERSON = "Contact{displayName=", SET = "setValue";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    static boolean owns(String key) { return TABS.equals(key) || CAR.equals(key) || MINE.equals(key) || PEOPLE.equals(key); }

    static ArrayList<String> read(Context c, String key) {
        ArrayList<String> out = new ArrayList<String>(); String v = null; try { v = Settings.Secure.getString(c.getContentResolver(), key); } catch (Throwable ignored) { }
        if (v != null) for (String a : v.split(",")) if (!a.trim().isEmpty() && !"null".equals(a)) { String one = Uri.decode(a.trim()); if (!out.contains(one)) out.add(one); }
        return out;
    }
    static String join(List<String> list) { StringBuilder s = new StringBuilder(); for (String a : list) s.append(s.length() == 0 ? "" : ",").append(Uri.encode(a, ".-_")); return s.toString(); }
    static String command(String key, List<String> list) { return list.isEmpty() ? "settings delete secure " + key : "settings put secure " + key + " '" + join(list) + "'"; }

    static List<String> tabs(List<String> saved) { ArrayList<String> out = new ArrayList<String>(); for (String t : saved) if (Arrays.asList(USUAL).contains(t) && !out.contains(t)) out.add(t); for (String t : USUAL) if (!out.contains(t)) out.add(t); return out; }

    private static final HashMap<String, HashMap<String, Integer>> sPlace = new HashMap<String, HashMap<String, Integer>>();
    private static volatile List<String> sTabs = Arrays.asList(USUAL);
    private static void load(Context c, String key) {
        ArrayList<String> now = read(c, key); if (TABS.equals(key)) { sTabs = tabs(now); return; }
        HashMap<String, Integer> at = new HashMap<String, Integer>(); for (int i = 0; i < now.size(); i++) at.put(now.get(i), i); synchronized (sPlace) { sPlace.put(key, at); }
    }
    private interface Name { String of(Object item) throws Exception; }

    private static ArrayList<Object> sorted(List<?> now, String key, Name name) throws Exception {
        final HashMap<String, Integer> at; synchronized (sPlace) { at = sPlace.get(key); } if (now == null || at == null || at.isEmpty() || now.size() < 2) return null;
        final java.util.IdentityHashMap<Object, Integer> place = new java.util.IdentityHashMap<Object, Integer>(); boolean same = true; int last = -1;
        for (Object one : now) { String n = name.of(one); Integer i = n == null ? null : at.get(n); int p = i == null ? Integer.MAX_VALUE : i; place.put(one, p); if (p < last) same = false; last = p; }
        if (same) return null; ArrayList<Object> out = new ArrayList<Object>(now); Collections.sort(out, (a, b) -> Integer.compare(place.get(a), place.get(b))); return out;
    }

    private static WeakReference<Object> sScreen, sPeople; private static final ArrayList<WeakReference<Object>> sData = new ArrayList<WeakReference<Object>>();
    private static Method sAgain, sNames, sSet; private static Field sOpen;

    static void start(final Context c, final ClassLoader cl) {
        try {
            for (String key : KEYS) load(c, key);
            DexLook.prepare(c, LIST, DATA, MODEL, PERSON, SET); for (Method m : DexLook.methods(c, cl, SET)) if (m.getReturnType() == void.class && m.getParameterTypes().length == 1 && m.getParameterTypes()[0] == Object.class && root(m.getDeclaringClass()) == m.getDeclaringClass()) sSet = m;
            try { screen(c, cl); } catch (Throwable t) { Health.problem(HEALTH, "Tabs", "The tabs and apps keep Android Auto's order: " + t.getMessage()); }
            try { people(c, cl); } catch (Throwable t) { Health.problem(HEALTH, "Contacts", "Your favorite contacts keep their usual order: " + t.getMessage()); }
            ContentObserver changed = new ContentObserver(MAIN) { @Override public void onChange(boolean self, Uri uri) { String key = uri == null ? null : uri.getLastPathSegment(); if (key != null) change(c, key); } };
            for (String key : KEYS) c.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(key), false, changed);
            for (String key : new String[]{AutoAny.MINE, AutoAny.HIDE}) c.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(key), false, changed);
        } catch (Throwable t) { Health.problem(HEALTH, "Tabs", String.valueOf(t)); }
    }

    private static void screen(Context c, ClassLoader cl) throws Exception {
        List<Method> build = DexLook.methods(c, cl, LIST); if (build.size() != 1) throw new IllegalStateException("the app list has " + build.size() + " builders");
        final Method make = build.get(0); final Class<?> screen = make.getDeclaringClass(), base = screen.getSuperclass(); Method grid = null, step = null;
        for (Field f : screen.getDeclaredFields()) if (f.getType() == String.class && !Modifier.isStatic(f.getModifiers()) && !Modifier.isFinal(f.getModifiers())) { f.setAccessible(true); sOpen = f; }
        for (Method m : screen.getDeclaredMethods()) if (m.getParameterTypes().length == 1 && m.getParameterTypes()[0] == List.class && m.getReturnType() == make.getReturnType()) grid = m;
        for (Method m : base.getDeclaredMethods()) { if (Modifier.isStatic(m.getModifiers()) || m.getReturnType() != void.class) continue; Class<?>[] a = m.getParameterTypes(); if (a.length == 0) { m.setAccessible(true); sAgain = m; } else if (a.length == 1 && a[0].isEnum() || a.length == 1 && constant(a[0], "ON_START")) step = m; }
        if (sOpen == null || grid == null || sAgain == null) throw new IllegalStateException("the app list changed");
        for (Constructor<?> k : screen.getDeclaredConstructors()) Xp.hookMethod(k, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { sScreen = new WeakReference<Object>(p.thisObject); first(p.thisObject); } });
        if (step != null) Xp.hookMethod(step, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { if (p.thisObject.getClass() != screen) return; String what = String.valueOf(p.args[0]); if (what.equals("ON_START") || what.equals("ON_STOP")) first(p.thisObject); } });
        else Health.problem(HEALTH, "First tab", "The dots open the tab that was open last");
        Xp.hookMethod(make, new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) { if (sScreen == null || sScreen.get() != p.thisObject) sScreen = new WeakReference<Object>(p.thisObject); }
            @Override protected void afterHookedMethod(Xp.Param p) { try { turn(p.getResult()); Health.solved(HEALTH, "Tabs"); AutoGuard.ran("List"); } catch (Throwable t) { Health.problem(HEALTH, "Tabs", "The tabs keep Android Auto's order: " + t); } }
        });
        Xp.hookMethod(grid, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
            try {
                String tab = String.valueOf(sOpen.get(p.thisObject)), key = tab.equals(IDS[0]) ? CAR : tab.equals(IDS[1]) ? MINE : null;
                List<?> shown = (List<?>) p.args[0];
                if (key != null) {
                    ArrayList<Object> ordered = sorted(shown, key, AutoOrder::app);
                    if (ordered != null) shown = ordered;
                }
                if (shown != null) {
                    java.util.Set<String> hidden = hidden(tab);
                    if (!hidden.isEmpty()) {
                        ArrayList<Object> visible = new ArrayList<Object>();
                        for (Object item : shown) {
                            ComponentName cn = part(item);
                            if (cn == null || !hidden.contains(cn.flattenToString())) visible.add(item);
                        }
                        shown = visible;
                    }
                    p.args[0] = shown;
                    drop(shown, tab, !hidden.isEmpty());
                }
                Health.solved(HEALTH, "Apps");
            } catch (Throwable t) { Health.problem(HEALTH, "Apps", "The apps keep Android Auto's order: " + t); }
        } });
        Class<?> data = DexLook.owner(c, cl, DATA); if (data == null) throw new IllegalStateException("its data wasn't found");
        for (Constructor<?> k : data.getDeclaredConstructors()) Xp.hookMethod(k, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { synchronized (sData) { for (int i = sData.size() - 1; i >= 0; i--) if (sData.get(i).get() == null) sData.remove(i); sData.add(new WeakReference<Object>(p.thisObject)); } } });
    }

    private static android.content.SharedPreferences exclusions() {
        return PixelKit.sContext.getSharedPreferences("pixelsuite_car_drawer", 0);
    }
    private static java.util.Set<String> hidden(String tab) {
        return exclusions().getStringSet(tab, java.util.Collections.emptySet());
    }
    static boolean visibility(String tab, ComponentName app) {
        try {
            Object screen = sScreen == null ? null : sScreen.get();
            if (screen == null || !tab.equals(sOpen.get(screen)) || !Arrays.asList(IDS).contains(tab)) return false;
            java.util.Set<String> next = new java.util.HashSet<String>(hidden(tab));
            if (app == null) { if (next.isEmpty()) return false; next.clear(); }
            else if (!next.add(app.flattenToString())) return false;
            exclusions().edit().putStringSet(tab, next).apply();
            MAIN.post(() -> change(PixelKit.sContext, "drawer"));
            Health.solved(HEALTH, "Car bin");
            return true;
        } catch (Throwable t) { Health.problem(HEALTH, "Car bin", "Cannot change the car list: " + t); return false; }
    }
    private static void drop(List<?> now, String tab, boolean canRestore) throws Exception { ArrayList<ComponentName> all = new ArrayList<ComponentName>(); if (now != null) for (Object one : now) { ComponentName c = part(one); if (c != null) all.add(c); } AutoDrop.list(all, tab, canRestore); AutoDrop.look(); }
    private static boolean constant(Class<?> c, String name) { try { for (Field f : c.getDeclaredFields()) if (f.getName().equals(name) && Modifier.isStatic(f.getModifiers())) return true; } catch (Throwable ignored) { } return false; }

    private static void first(Object screen) { try { sOpen.set(screen, IDS[Arrays.asList(USUAL).indexOf(sTabs.get(0))]); Health.solved(HEALTH, "First tab"); } catch (Throwable t) { Health.problem(HEALTH, "First tab", "The dots open another tab: " + t); } }

    private static Field sRow, sRowId;

    private static volatile List<String> sShown = new ArrayList<String>(); static List<String> shown() { return sShown; }

    static void open(String tab) { try { Object screen = sScreen == null ? null : sScreen.get(); if (screen == null) throw new IllegalStateException("no app list"); sOpen.set(screen, tab); sAgain.invoke(screen); } catch (Throwable t) { Health.problem(HEALTH, "Swipe", "Swiping doesn't open the next tab: " + t); } }
    private static void turn(Object template) throws Exception {
        if (template == null) return; List<String> want = sTabs;
        if (sRow == null) for (Field f : template.getClass().getDeclaredFields()) if (List.class.isAssignableFrom(f.getType()) && !Modifier.isStatic(f.getModifiers())) { f.setAccessible(true); sRow = f; }
        if (sRow == null) throw new IllegalStateException("no tabs"); List<?> now = (List<?>) sRow.get(template); if (now == null || now.size() < 2) return;
        if (sRowId == null) sRowId = id(now.get(0)); final ArrayList<Object> out = new ArrayList<Object>();
        for (String t : want) for (Object tab : now) if (IDS[Arrays.asList(USUAL).indexOf(t)].equals(sRowId.get(tab))) out.add(tab);
        if (out.size() == now.size()) { if (!want.equals(Arrays.asList(USUAL))) sRow.set(template, out); } else { out.clear(); out.addAll(now); }
        ArrayList<String> names = new ArrayList<String>(); for (Object tab : out) names.add(String.valueOf(sRowId.get(tab))); sShown = names;
    }

    private static Field id(Object tab) throws Exception { for (Class<?> c = tab.getClass(); c != null; c = c.getSuperclass()) for (Field f : c.getDeclaredFields()) if (f.getType() == String.class && !Modifier.isStatic(f.getModifiers())) { f.setAccessible(true); if (Arrays.asList(IDS).contains(f.get(tab))) return f; } throw new IllegalStateException("the tabs have no name"); }

    private static final HashMap<Class<?>, Field[]> sWay = new HashMap<Class<?>, Field[]>();
    private static String app(Object item) throws Exception { ComponentName c = part(item); return c == null ? null : AutoAny.entry(c); }
    private static ComponentName part(Object item) throws Exception {
        Field[] way = sWay.get(item.getClass()); if (way == null) { ArrayList<Field> found = new ArrayList<Field>(); way = look(item, found, 4) ? found.toArray(new Field[0]) : new Field[0]; sWay.put(item.getClass(), way); if (way.length == 0) Log.w(TAG, "no app in " + item.getClass()); }
        if (way.length == 0) return null; Object at = item; for (Field f : way) { if (at == null || !f.getDeclaringClass().isInstance(at)) return null; at = f.get(at); }
        return at instanceof ComponentName ? (ComponentName) at : null;
    }
    private static boolean look(Object in, ArrayList<Field> way, int deep) throws Exception {
        ArrayList<Field> all = new ArrayList<Field>(); for (Class<?> c = in.getClass(); c != null && c != Object.class; c = c.getSuperclass()) for (Field f : c.getDeclaredFields()) if (!Modifier.isStatic(f.getModifiers()) && !f.getType().isPrimitive()) { f.setAccessible(true); all.add(f); }
        for (Field f : all) if (f.getType() == ComponentName.class && f.get(in) != null) { way.add(f); return true; }
        if (deep > 0) for (Field f : all) { Object v = f.get(in); if (v == null || v.getClass().getName().startsWith("java") || v.getClass().getName().startsWith("android") || v.getClass().getName().contains(".GhIcon")) continue; way.add(f); if (look(v, way, deep - 1)) return true; way.remove(way.size() - 1); }
        return false;
    }

    private static Field sFlow; private static Class<?> sWho; private static final HashMap<Class<?>, Field[]> sPerson = new HashMap<Class<?>, Field[]>();
    private static void people(Context c, ClassLoader cl) throws Exception {
        Class<?> model = DexLook.owner(c, cl, MODEL); sWho = DexLook.owner(c, cl, PERSON); if (model == null || sWho == null) throw new IllegalStateException("not found"); Method names = null;
        for (Method m : model.getDeclaredMethods()) if (m.getParameterTypes().length == 0 && m.getReturnType() == List.class) names = m;
        if (names == null) throw new IllegalStateException("changed"); names.setAccessible(true); sNames = names;
        for (Constructor<?> k : model.getDeclaredConstructors()) Xp.hookMethod(k, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { sPeople = new WeakReference<Object>(p.thisObject); } });
        Xp.hookMethod(names, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) {
            try { ArrayList<Object> mine = sorted((List<?>) p.getResult(), PEOPLE, AutoOrder::person); if (mine != null) p.setResult(mine); Health.solved(HEALTH, "Contacts"); }
            catch (Throwable t) { Health.problem(HEALTH, "Contacts", "Your favorite contacts keep their usual order: " + t); }
        } });
    }

    private static String person(Object item) throws Exception {
        if (sKey == null) keys(); Field[] way = sPerson.get(item.getClass()); if (way == null) { ArrayList<Field> found = new ArrayList<Field>(); way = who(item, found, 2) ? found.toArray(new Field[0]) : new Field[0]; sPerson.put(item.getClass(), way); }
        if (way.length == 0) throw new IllegalStateException("no contact in the list"); Object at = item; for (Field f : way) { if (at == null || !f.getDeclaringClass().isInstance(at)) return null; at = f.get(at); }
        if (!sWho.isInstance(at)) return null; if (sLookup == null) { String all = at.toString(); int from = all.indexOf("lookupKey=") + 10; for (Field f : sKey) { String v = (String) f.get(at); if (v != null && !v.isEmpty() && all.startsWith(v, from)) { sLookup = f; break; } } }
        return sLookup == null ? null : (String) sLookup.get(at);
    }
    private static Field[] sKey; private static Field sLookup;
    private static void keys() { ArrayList<Field> all = new ArrayList<Field>(); for (Field f : sWho.getDeclaredFields()) if (f.getType() == String.class && !Modifier.isStatic(f.getModifiers())) { f.setAccessible(true); all.add(f); } Collections.reverse(all); sKey = all.toArray(new Field[0]); }
    private static boolean who(Object in, ArrayList<Field> way, int deep) throws Exception {
        for (Class<?> c = in.getClass(); c != null && c != Object.class; c = c.getSuperclass()) for (Field f : c.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) continue; f.setAccessible(true); Object v = f.get(in); if (v == null) continue; if (sWho.isInstance(v)) { way.add(f); return true; }
            if (deep > 0 && !v.getClass().getName().startsWith("java") && !v.getClass().getName().startsWith("android")) { way.add(f); if (who(v, way, deep - 1)) return true; way.remove(way.size() - 1); }
        }
        return false;
    }

    private static void change(final Context c, String key) {
        try {
            if (owns(key)) load(c, key);
            if (PEOPLE.equals(key)) { contacts(); return; }
            if (AutoAny.MINE.equals(key) || AutoAny.HIDE.equals(key)) { AutoFast.stale(); MAIN.postDelayed(AutoOrder::fresh, 60); return; }
            Object screen = sScreen == null ? null : sScreen.get(); if (screen == null) return;
            if (TABS.equals(key)) first(screen); sAgain.invoke(screen); Health.solved(HEALTH, "Live");
        } catch (Throwable t) { Health.problem(HEALTH, "Live", "A change shows the next time you open the app list: " + t); }
    }

    static void pairs() { sWaits = 0; MAIN.removeCallbacks(PAIRS); MAIN.postDelayed(PAIRS, 120); } private static int sWaits;
    private static final Runnable PAIRS = AutoOrder::entered;
    private static void entered() {
        if (!AutoPairs.entered(PixelKit.sContext) && ++sWaits < 14) { MAIN.postDelayed(AutoOrder::entered, 180); return; }
        try { AutoAny.again(); fresh(); MAIN.postDelayed(AutoFast::stale, 2500); Health.solved(AutoPairs.HEALTH, "List"); } catch (Throwable t) { Health.problem(AutoPairs.HEALTH, "List", "A new pair shows in your car the next time Android Auto starts: " + t.getMessage()); Log.w(TAG, t); }
    }

    private static void fresh() {
        ArrayList<Object> all = new ArrayList<Object>(); synchronized (sData) { for (WeakReference<Object> w : sData) if (w.get() != null) all.add(w.get()); }
        for (Object data : all) try { Object was = value(data); set(data, was instanceof Boolean ? (Object) !(Boolean) was : was); Health.solved(HEALTH, "Live"); } catch (Throwable t) { Health.problem(HEALTH, "Live", "A change shows the next time you open the app list: " + t); }
    }
    private static void contacts() {
        final Object model = sPeople == null ? null : sPeople.get(); if (model == null) return;
        new Thread(() -> { try {
            final Object now = sNames.invoke(model); if (sFlow == null) for (Field f : model.getClass().getDeclaredFields()) { Class<?> t = f.getType(); if (Modifier.isStatic(f.getModifiers()) || t.isPrimitive() || !live(t)) continue; f.setAccessible(true); Object v = f.get(model); if (v != null && value(v) instanceof List) sFlow = f; }
            if (sFlow == null) return; final Object flow = sFlow.get(model); MAIN.post(() -> { try { set(flow, now); Health.solved(HEALTH, "Live"); } catch (Throwable t) { Health.problem(HEALTH, "Live", String.valueOf(t)); } });
        } catch (Throwable t) { Health.problem(HEALTH, "Live", "Your contacts change the next time you open Phone in your car: " + t); } }).start();
    }

    private static boolean live(Class<?> c) { return root(c) != null; }
    private static Class<?> root(Class<?> c) { Class<?> top = null; for (; c != null && c != Object.class; c = c.getSuperclass()) top = c; if (top == null) return null; for (Method m : top.getDeclaredMethods()) if (m.getReturnType() == Object.class && m.getParameterTypes().length == 0 && !Modifier.isStatic(m.getModifiers())) for (Method s : top.getDeclaredMethods()) if (s.getReturnType() == void.class && s.getParameterTypes().length == 1 && s.getParameterTypes()[0] == Object.class) return top; return null; }
    private static Object value(Object live) throws Exception { Class<?> top = root(live.getClass()); if (top == null) throw new IllegalStateException("no live data"); for (Method m : top.getDeclaredMethods()) if (m.getReturnType() == Object.class && m.getParameterTypes().length == 0 && !Modifier.isStatic(m.getModifiers())) { m.setAccessible(true); return m.invoke(live); } return null; }
    private static void set(Object live, Object value) throws Exception { if (sSet == null) throw new IllegalStateException("no way to tell it"); sSet.invoke(live, value); }
}
