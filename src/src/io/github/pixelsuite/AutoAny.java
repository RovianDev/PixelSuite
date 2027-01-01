package io.github.pixelsuite;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.util.Log;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class AutoAny {
    private AutoAny() {}
    static final String CAR = "com.google.android.projection.gearhead"; static final String KEY = "pixelsuite_x_auto_any", MINE = "pixelsuite_x_auto_mine", PHONE = "pixelsuite_x_auto_phone", HIDE = "pixelsuite_x_auto_hide", HEALTH = "kit_auto_any", HIDES = "kit_auto_hide", PICKS = "kit_auto_mine";
    private static final String TAG = "AutoAny", NATIVE = "NativeDisplay:";
    static boolean owns(String key) { return KEY.equals(key) || MINE.equals(key) || PHONE.equals(key) || HIDE.equals(key) || AutoWide.KEY.equals(key) || AutoDrive.KEY.equals(key) || AutoHotspot.KEY.equals(key) || AutoOrder.owns(key) || AutoPins.KEY.equals(key) || AutoPairs.KEY.equals(key) || AutoStay.KEY.equals(key) || AutoCard.KEY.equals(key) || AutoCall.KEY.equals(key) || TubeShorts.KEY.equals(key) || AutoKeys.SIZE.equals(key) || AutoKeys.HEIGHT.equals(key) || AutoKeys.STYLE.equals(key) || AutoBackKey.KEY.equals(key); }

    static void hook(final PixelKit.Kit k) throws Throwable {
        if (!k.place) return;
        if (AutoFlags.late()) { return; }
        LinkedHashMap<String, Object> want = new LinkedHashMap<String, Object>();
        want.put("CradleFeature__all_app_launcher_enabled", true);
        want.put("CradleFeature__app_launcher_package_list", new AutoFlags.Apps(AutoFlags.Apps.ALL, false) { @Override Collection<String> names() { return java.util.Collections.<String>emptySet(); } });
        want.put("CradleFeature__app_package_list", new AutoFlags.Apps(AutoFlags.Apps.THESE, true) { @Override Collection<String> names() { Set<String> mine = PixelKit.apps(MINE); if (!mine.isEmpty()) Health.solved(PICKS, "List"); return mine; } });
        String missing = AutoFlags.answer(k.cl, want, null, null);

        if (missing.isEmpty()) Health.solved(HEALTH, "Switches"); else Health.problem(HEALTH, "Switches", "This Android Auto has no switch for: " + missing);
        try { tabs(k); } catch (Throwable t) { Health.problem(HEALTH, "Tabs", "The tabs keep Google's long names: " + t.getMessage()); }
        try { size(k); } catch (Throwable t) { Health.problem(HEALTH, "Phone layout", "Apps in the car are small, like on a tablet: " + t.getMessage()); }
        try { full(k); } catch (Throwable t) { Health.problem(PICKS, "Full apps", "Apps that have a version for the car don't show in My apps: " + t.getMessage()); }
        if (part().endsWith(":car")) try { source(k); } catch (Throwable t) { Health.problem(HEALTH, "Any source", "Apps that aren't from the Play Store, and your two-app shortcuts, don't open in a real car: " + t.getMessage()); }
        if (part().endsWith(":car")) try { AutoLeave.start(PixelKit.sContext, k.cl); } catch (Throwable t) { Health.problem(HEALTH, "Leaving an app", "The app you leave in your car flashes over the list of apps: this Android Auto changed: " + t.getMessage()); }
        if (part().endsWith(":car")) try { AutoStart.car(PixelKit.sContext, k.cl); } catch (Throwable t) { Health.problem(HEALTH, "Color of the page", "A gray page flashes before an app opens in your car: this Android Auto changed: " + t.getMessage()); }
        if (part().endsWith(":car")) try { stay(k); } catch (Throwable t) { Health.problem(HEALTH, "Full maps", "Maps in My apps opens the car's own map: " + t.getMessage()); }
        try { drive(k); } catch (Throwable t) { Health.problem(HEALTH, "Navigation", "Navigation apps close when you start to drive: " + t.getMessage()); }
    }

    private static void tabs(PixelKit.Kit k) throws Throwable {
        final Class<?> tab = k.cls("androidx.car.app.model.Tab"), text = k.cls("androidx.car.app.model.CarText"); Method make = null; int n = 0;
        for (Method m : text.getDeclaredMethods()) if (java.lang.reflect.Modifier.isStatic(m.getModifiers()) && m.getReturnType() == text && m.getParameterTypes().length == 1 && m.getParameterTypes()[0] == CharSequence.class) make = m;
        if (make == null) throw new IllegalStateException("no text");
        make.setAccessible(true); final Method create = make; final Field title = tab.getDeclaredField("mTitle"), id = tab.getDeclaredField("mContentId"); title.setAccessible(true); id.setAccessible(true);
        for (Constructor<?> c : tab.getDeclaredConstructors()) if (c.getParameterTypes().length == 1) { n++; Xp.hookMethod(c, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) {
            try { String what = String.valueOf(id.get(p.thisObject)), name = what.startsWith("ANDROID_AUTO") ? "Car apps" : what.startsWith("ENTERTAINMENT") ? "My apps" : what.startsWith("ALL_PHONE") ? "All apps" : null; if (name == null) return; title.set(p.thisObject, create.invoke(null, I18n.cs(name))); Health.solved(HEALTH, "Tabs"); }
            catch (Throwable t) { Health.problem(HEALTH, "Tabs", "The tabs keep Google's long names: " + t); }
        } }); }
        if (n == 0) throw new IllegalStateException("no tab");
    }

    private static void size(PixelKit.Kit k) throws Throwable {
        int n = 0;
        for (Constructor<?> c : k.cls("android.hardware.display.VirtualDisplayConfig$Builder").getDeclaredConstructors()) {
            final Class<?>[] a = c.getParameterTypes(); if (a.length != 4 || a[0] != String.class || a[3] != int.class) continue; n++;
            Xp.hookMethod(c, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { if (String.valueOf(p.args[0]).startsWith(NATIVE)) { p.args[3] = density(String.valueOf(p.args[0]), (Integer) p.args[1], (Integer) p.args[2], (Integer) p.args[3]); Health.solved(HEALTH, "Phone layout"); } } });
        }
        if (n == 0) throw new IllegalStateException("no screen");
        for (Method m : android.hardware.display.VirtualDisplay.class.getDeclaredMethods()) if (m.getName().equals("resize") && m.getParameterTypes().length == 3) Xp.hookMethod(m, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
            android.view.Display d = ((android.hardware.display.VirtualDisplay) p.thisObject).getDisplay(); if (d != null && d.getName().startsWith(NATIVE)) p.args[2] = density(d.getName(), (Integer) p.args[0], (Integer) p.args[1], (Integer) p.args[2]);
        } });
    }

    static int density(String screen, int w, int h, int usual) { int two = screen.indexOf(AutoPairs.ALIAS); if (two >= 0) return beside(screen.substring(two + AutoPairs.ALIAS.length()), w, h, usual); boolean three = w > h && video(screen); int d = Math.round(Math.min(w, h) * 160f / (three ? VIDEO : 411)); if (three) d = Math.min(d, Math.round(w * 160f / THREE)); return Math.max(Math.min(usual, three ? 112 : 160), d); }

    private static int beside(String rest, int w, int h, int usual) { int end = 0; while (end < rest.length() && Character.isDigit(rest.charAt(end))) end++; AutoPairs.Pair p = end == 0 ? null : AutoPairs.by(AutoPairs.now(), Integer.parseInt(rest.substring(0, end))); int room = new int[]{620, 530, 440}[p == null ? 1 : p.text]; return Math.max(Math.min(usual, 120), Math.round(w > h ? h * 160f / room : w * 160f / (room - 110))); }
    private static final int VIDEO = 640, THREE = 1120;
    private static boolean video(String screen) { return screen.contains("{com.google.android.youtube/") || screen.contains(".android.youtube/"); }

    private static final LinkedHashMap<Object, Object> sFull = new LinkedHashMap<Object, Object>(); private static final HashMap<Object, String> sWhose = new HashMap<Object, String>();
    private static void full(PixelKit.Kit k) throws Throwable {
        String raw = "Raw list of native apps found: %s", skip = "Skipping %s due to a conflicting driving optimized app"; if (!String.valueOf(android.app.Application.class.getMethod("getProcessName").invoke(null)).endsWith(":projection")) return;
        List<Method> source = DexLook.methods(PixelKit.sContext, k.cl, raw), joined = DexLook.methods(PixelKit.sContext, k.cl, skip);
        if (source.isEmpty() || joined.isEmpty()) throw new IllegalStateException("not found");
        try { sort(k); } catch (Throwable t) { Health.problem(PICKS, "Tab", "Navigation apps you picked are under Car apps: " + t.getMessage()); }
        for (Method m : source) { if (!List.class.isAssignableFrom(m.getReturnType())) throw new IllegalStateException("changed"); Xp.hookMethod(m, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) {
            try { Set<String> mine = PixelKit.apps(MINE); if (!mine.isEmpty()) synchronized (sFull) { for (Object app : (List<?>) p.getResult()) for (Field f : app.getClass().getDeclaredFields()) { if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) continue; f.setAccessible(true); Object key = f.get(app); ComponentName c = component(key); if (c != null && mine.contains(c.getPackageName())) { sFull.put(key, app); sWhose.put(key, c.getPackageName()); } } } }
            catch (Throwable t) { Health.problem(PICKS, "Full apps", "Apps that have a version for the car don't show in My apps: " + t); }
        } }); }
        for (Method m : joined) {
            final Class<?> type = m.getReturnType(); Method make = null; if (!Map.class.isAssignableFrom(type)) throw new IllegalStateException("changed");
            for (Class<?> c = type; c != null && make == null; c = c.getSuperclass()) for (Method x : c.getDeclaredMethods()) if (java.lang.reflect.Modifier.isStatic(x.getModifiers()) && x.getParameterTypes().length == 1 && x.getParameterTypes()[0] == Map.class && type.isAssignableFrom(x.getReturnType())) make = x;
            if (make == null) throw new IllegalStateException("no list"); make.setAccessible(true); final Method copy = make;
            Xp.hookMethod(m, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) {
                try {
                    sFinder = new java.lang.ref.WeakReference<Object>(p.thisObject); Map<?, ?> now = (Map<?, ?>) p.getResult(); if (now == null) return; Set<String> mine = PixelKit.apps(MINE); learn(now); LinkedHashMap<Object, Object> all = null;
                    synchronized (sFull) { for (Map.Entry<Object, Object> e : sFull.entrySet()) if (mine.contains(sWhose.get(e.getKey())) && !now.containsKey(e.getKey()) && still(component(e.getKey()))) { if (all == null) all = new LinkedHashMap<Object, Object>(now); all.put(e.getKey(), e.getValue()); } }
                    all = pairs(now, all);
                    if (all != null) p.setResult(copy.invoke(null, all)); Health.solved(PICKS, "Full apps"); AutoGuard.ran("Apps");
                } catch (Throwable t) { Health.problem(PICKS, "Full apps", "Apps that have a version for the car don't show in My apps: " + t); }
            } });
        }
    }

    private static final HashMap<ComponentName, Boolean> sStill = new HashMap<ComponentName, Boolean>(); private static long sLooked;
    private static boolean still(ComponentName c) {
        if (c == null) return false; int id = AutoPairs.id(c); if (id > 0) return AutoPairs.by(AutoPairs.now(), id) != null;
        long t = android.os.SystemClock.uptimeMillis(); synchronized (sStill) { if (t - sLooked > 1500) { sStill.clear(); sLooked = t; } Boolean known = sStill.get(c); if (known != null) return known; } boolean there;
        try { PixelKit.sContext.getPackageManager().getActivityInfo(c, 0); there = true; } catch (android.content.pm.PackageManager.NameNotFoundException gone) { there = false; }
        synchronized (sStill) { sStill.put(c, there); } return there;
    }

    private static LinkedHashMap<Object, Object> pairs(Map<?, ?> now, LinkedHashMap<Object, Object> all) {
        try {
            List<AutoPairs.Pair> want = AutoPairs.now(); HashSet<Integer> there = new HashSet<Integer>(); Map.Entry<?, ?> like = null; ArrayList<Object> gone = new ArrayList<Object>();
            for (Map.Entry<?, ?> e : now.entrySet()) { ComponentName c = component(e.getKey()); int id = AutoPairs.id(c); if (id > 0) { if (AutoPairs.by(want, id) == null) gone.add(e.getKey()); else there.add(id); } if (c != null && AutoPairs.SELF.equals(c.getPackageName())) like = e; }
            for (AutoPairs.Pair p : want) { if (there.contains(p.id)) continue; if (like == null) { break; } Object key = null, value = null; ComponentName c = AutoPairs.alias(p.id);
                for (Constructor<?> k : like.getKey().getClass().getDeclaredConstructors()) { Class<?>[] a = k.getParameterTypes(); if (a.length < 1 || a[0] != ComponentName.class) continue; Object[] v = same(like.getKey(), a); if (v == null) continue; v[0] = c; k.setAccessible(true); key = k.newInstance(v); break; }
                if (key != null) for (Constructor<?> k : like.getValue().getClass().getDeclaredConstructors()) { Class<?>[] a = k.getParameterTypes(); if (a.length != 5 || a[0] != key.getClass()) continue; Object[] v = same(like.getValue(), a); if (v == null) continue; v[0] = key; k.setAccessible(true); value = k.newInstance(v); break; }
                if (value == null) throw new IllegalStateException("its entries changed"); if (all == null) all = new LinkedHashMap<Object, Object>(now); all.put(key, value); }
            if (!gone.isEmpty()) { if (all == null) all = new LinkedHashMap<Object, Object>(now); for (Object g : gone) all.remove(g); } Health.solved(AutoPairs.HEALTH, "Entry");
            boolean old = false; if (all != null) for (Object k : all.keySet()) { ComponentName c = component(k); int id = AutoPairs.id(c); if (id > 0 && AutoPairs.by(want, id) == null) old = true; } if (old) Health.problem(AutoPairs.HEALTH, "Removed", "A pair you removed is still in your car's app list"); else Health.solved(AutoPairs.HEALTH, "Removed");
        } catch (Throwable t) { Health.problem(AutoPairs.HEALTH, "Entry", "A new pair shows in your car the next time Android Auto starts: " + t); } return all;
    }

    private static Object[] same(Object from, Class<?>[] want) throws Exception {
        ArrayList<Field> parts = new ArrayList<Field>(); for (Field f : from.getClass().getDeclaredFields()) if (!java.lang.reflect.Modifier.isStatic(f.getModifiers())) { f.setAccessible(true); parts.add(f); } Object[] out = new Object[want.length];
        for (int i = 0; i < want.length; i++) { Field hit = null; for (Field f : parts) if (f.getType() == want[i]) { hit = f; break; } if (hit == null) return null; parts.remove(hit); out[i] = hit.get(from); } return out;
    }
    private static java.lang.ref.WeakReference<Object> sFinder;

    static void again() throws Exception {
        Object finder = sFinder == null ? null : sFinder.get(); if (finder == null) return; synchronized (sStill) { sStill.clear(); } int n = 0;
        for (Field f : finder.getClass().getDeclaredFields()) { if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) continue; f.setAccessible(true); Object v = f.get(finder); if (v == null || v.getClass().getName().startsWith("java") || v.getClass().getName().startsWith("android") || v instanceof Map) continue; for (Field g : v.getClass().getDeclaredFields()) if (g.getType() == Map.class && !java.lang.reflect.Modifier.isStatic(g.getModifiers())) { g.setAccessible(true); Object m = g.get(v); if (m instanceof HashMap) { ((Map<?, ?>) m).clear(); n++; } } }
        if (n == 0) throw new IllegalStateException("its list is kept somewhere else");
    }

    private static void sort(PixelKit.Kit k) throws Throwable {
        Class<?> maker = DexLook.home(PixelKit.sContext, k.cl, "AppLauncherVMAll"); int n = 0; if (maker == null) throw new IllegalStateException("tabs not found");
        for (Method m : maker.getDeclaredMethods()) if (java.lang.reflect.Modifier.isStatic(m.getModifiers()) && m.getReturnType() == boolean.class && m.getParameterTypes().length == 1 && !m.getParameterTypes()[0].isPrimitive()) { n++; Xp.hookMethod(m, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) {
            try { if (Boolean.TRUE.equals(p.getResult()) || p.args[0] == null) return; for (Field f : p.args[0].getClass().getDeclaredFields()) { if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) continue; f.setAccessible(true);

                Object key=f.get(p.args[0]);
                ComponentName cn=key instanceof ComponentName ? (ComponentName)key : component(key);
                if (AutoPairs.id(cn)>0) {
                    p.setResult(true);
                    Health.solved(AutoPairs.HEALTH,"Pairs in My apps");
                    return;
                }
                String app; synchronized (sFull) { app = sWhose.get(f.get(p.args[0])); } if (app != null && PixelKit.apps(MINE).contains(app)) { p.setResult(true); Health.solved(PICKS, "Tab"); return; } } }
            catch (Throwable t) { Health.problem(PICKS, "Tab", "Navigation apps you picked are under Car apps: " + t); }
        } }); }
        if (n == 0) throw new IllegalStateException("tabs changed");
    }

    private static final java.util.TreeSet<String> sSeen = new java.util.TreeSet<String>(); private static int sAsked;
    private static void learn(Map<?, ?> now) throws Exception {
        if (sAsked > 40) return; sAsked++; boolean more = false;
        synchronized (sSeen) {
            for (Map.Entry<?, ?> e : now.entrySet()) { if (!String.valueOf(e.getValue()).contains("isNativeApp=false")) continue; ComponentName c = component(e.getKey()); if (c != null) more |= sSeen.add(entry(c)); }
            if (more && sSeen.size() > 3) PixelKit.sContext.getSharedPreferences("suite_car", Context.MODE_PRIVATE).edit().putString("list", String.join(",", sSeen)).apply();
        }
    }
    private static Set<String> learned() {
        HashSet<String> out = new HashSet<String>();
        try { List<String> file = Root.global("cat /data/user/0/" + AutoAny.CAR + "/shared_prefs/suite_car.xml 2>/dev/null; true"); if (file != null) for (String l : file) { int at = l.indexOf("name=\"list\">"), end = l.indexOf('<', at + 12); if (at >= 0 && end > at) out.addAll(java.util.Arrays.asList(l.substring(at + 12, end).split(","))); at = l.indexOf("name=\"dock\">"); end = l.indexOf('<', at + 12); if (at >= 0 && end > at) AutoPins.sBar = java.util.Arrays.asList(l.substring(at + 12, end).split(",")); } } catch (Throwable ignored) { }
        return out;
    }

    static ComponentName component(Object key) throws Exception {
        if (key == null || key.getClass().getName().startsWith("java")) return null;
        for (Field f : key.getClass().getDeclaredFields()) if (f.getType() == ComponentName.class && !java.lang.reflect.Modifier.isStatic(f.getModifiers())) { f.setAccessible(true); return (ComponentName) f.get(key); }
        return null;
    }

    private static String part() { try { return String.valueOf(android.app.Application.class.getMethod("getProcessName").invoke(null)); } catch (Throwable t) { return ""; } }

    private static void source(PixelKit.Kit k) throws Throwable {
        final String check = "Package DENIED; failed all other checks [%s]", other = "allow_unknown_sources"; DexLook.prepare(PixelKit.sContext, check, other); final ThreadLocal<Boolean> phone = new ThreadLocal<Boolean>(), asked = new ThreadLocal<Boolean>(); final ThreadLocal<String> whom = new ThreadLocal<String>(); int n = 0, s = 0;
        for (Method m : DexLook.methods(PixelKit.sContext, k.cl, check)) {
            Class<?>[] a = m.getParameterTypes(); if (m.getReturnType() != boolean.class || a.length < 2 || a[0] != String.class || !Enum.class.isAssignableFrom(a[1])) continue; n++; Xp.deoptimize(m);
            Xp.hookMethod(m, new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) { phone.set(p.args[1] != null && "NATIVE_APP".equals(((Enum<?>) p.args[1]).name())); whom.set((String) p.args[0]); asked.set(false); }
                @Override protected void afterHookedMethod(Xp.Param p) { phone.set(false); if (Boolean.TRUE.equals(asked.get()) && Boolean.TRUE.equals(p.getResult())) Health.solved(HEALTH, "Any source"); }
            });
        }
        for (Method m : DexLook.methods(PixelKit.sContext, k.cl, other)) { if (m.getReturnType() != boolean.class || m.getParameterTypes().length != 0) continue; s++; Xp.hookMethod(m, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { if (!Boolean.TRUE.equals(phone.get())) return; asked.set(true); p.setResult(true); } }); }
        if (n > 0) try { store(DexLook.methods(PixelKit.sContext, k.cl, check).get(0).getDeclaringClass(), phone, whom); } catch (Throwable t) { Health.problem(HEALTH, "Fast check", "All apps can take long to open in your car: " + t.getMessage()); }
        if (n > 0 && s > 0) return; final boolean all = n == 0;
        if (Xp.hookAllMethods(Class.forName("android.app.SharedPreferencesImpl"), "getBoolean", new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { if (!other.equals(p.args[0]) || !all && !Boolean.TRUE.equals(phone.get())) return; asked.set(true); p.setResult(true); Health.solved(HEALTH, "Any source"); } }).isEmpty()) throw new IllegalStateException("this Android Auto changed (" + n + s + ")");
        Health.trace(TAG, "found the switch for unknown sources the other way (" + n + s + ")");
    }

    private static void store(Class<?> keeper, final ThreadLocal<Boolean> phone, final ThreadLocal<String> whom) throws Throwable {
        int n = 0; for (Field f : keeper.getDeclaredFields()) { if (!android.content.ServiceConnection.class.isAssignableFrom(f.getType())) continue; for (final Field g : f.getType().getDeclaredFields()) for (Class<?> c = g.getType(); c != null && c != Object.class && !c.getName().startsWith("android"); c = c.getSuperclass()) for (Method m : c.getDeclaredMethods()) {
            Class<?>[] a = m.getParameterTypes(); if (m.getReturnType() != android.os.Parcel.class || a.length != 2 || a[0] != int.class || a[1] != android.os.Parcel.class) continue; n++;
            Xp.hookMethod(m, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
                if (!Boolean.TRUE.equals(phone.get()) || !g.getType().isInstance(p.thisObject)) return; android.os.Parcel no = android.os.Parcel.obtain(); no.writeInt(1); android.os.Bundle b = new android.os.Bundle(); b.putBoolean("Finsky.IsValid", bought(whom.get())); b.writeToParcel(no, 0); no.setDataPosition(0); ((android.os.Parcel) p.args[1]).recycle(); p.setResult(no);
                if (!sFast) { sFast = true; Health.solved(HEALTH, "Fast check"); }
            } });
        } }
        if (n == 0) throw new IllegalStateException("the Play Store is asked another way");
    }
    private static boolean sFast;

    private static boolean bought(String app) { try { return "com.android.vending".equals(PixelKit.sContext.getPackageManager().getInstallerPackageName(app)); } catch (Throwable gone) { return false; } }

    private static void opened(Object intent, boolean yes) {
        ComponentName c = intent instanceof Intent ? ((Intent) intent).getComponent() : null; if (c == null) return; boolean pair = AutoPairs.id(c) > 0; if (!pair && !PixelKit.apps(MINE).contains(c.getPackageName())) return;
        if (yes) Health.solved(pair ? AutoPairs.HEALTH : HEALTH, "Opens"); else if (pair) Health.problem(AutoPairs.HEALTH, "Opens", "Two apps side by side didn't open in your car: Android Auto didn't let them in"); else Health.problem(HEALTH, "Opens", "An app you picked didn't open in your car: Android Auto didn't let it in");
    }

    private static void stay(PixelKit.Kit k) throws Throwable {
        int n = 0; for (Method m : DexLook.methods(PixelKit.sContext, k.cl, "CAMS is null. Ignoring startCarActivityManager(%s, %s, %d, %b)")) { if (m.getReturnType() != boolean.class || m.getParameterTypes().length == 0 || m.getParameterTypes()[0] != Intent.class) continue; n++; Xp.hookMethod(m, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
            try { int uid = android.os.Binder.getCallingUid(); if (uid == android.os.Process.myUid()) return; String[] who = PixelKit.sContext.getPackageManager().getPackagesForUid(uid); if (who == null) return; for (String app : who) if (shown(app)) { p.setResult(true); Health.solved(HEALTH, "Full maps"); return; } }
            catch (Throwable t) { Health.problem(HEALTH, "Full maps", "Maps in My apps opens the car's own map: " + t); }
        } @Override protected void afterHookedMethod(Xp.Param p) { opened(p.args[0], Boolean.TRUE.equals(p.getResult())); } }); }
        if (n == 0) throw new IllegalStateException("not found");
    }

    static boolean watching() {
        for (android.view.Display d : ((android.hardware.display.DisplayManager) PixelKit.sContext.getSystemService(Context.DISPLAY_SERVICE)).getDisplays()) {
            String s = d.getName(); int at = s == null || !s.startsWith(NATIVE) ? -1 : s.indexOf('{'), to = at < 0 ? -1 : s.indexOf('/', at); if (to < 0) continue; if (s.contains(AutoPairs.ALIAS)) { for (AutoPairs.Pair p : AutoPairs.now()) if (s.contains(AutoPairs.ALIAS + p.id + "}") && !(navigation(p.a) && navigation(p.b))) return true; } else if (!navigation(s.substring(at + 1, to))) return true; }
        return false;
    }
    static boolean shown(String app) {
        for (android.view.Display d : ((android.hardware.display.DisplayManager) PixelKit.sContext.getSystemService(Context.DISPLAY_SERVICE)).getDisplays()) { String s = d.getName(); if (s == null || !s.startsWith(NATIVE)) continue; if (s.contains("{" + app + "/")) return true; int two = s.indexOf(AutoPairs.ALIAS); if (two < 0) continue; for (AutoPairs.Pair p : AutoPairs.now()) if (s.contains(AutoPairs.ALIAS + p.id + "}") && (p.a.equals(app) || p.b.equals(app))) return true; }
        return false;
    }

    private static void drive(PixelKit.Kit k) throws Throwable {
        String text = "ProjectionApp(appKey="; List<Method> found = DexLook.each(PixelKit.sContext, k.cl, text).get(text); int n = 0;
        if (found.isEmpty()) throw new IllegalStateException("not found");
        for (Constructor<?> c : found.get(0).getDeclaringClass().getDeclaredConstructors()) {
            Class<?>[] a = c.getParameterTypes(); if (a.length != 5 || a[0].isPrimitive() || a[0] == ComponentName.class || a[2] != boolean.class || a[3] != boolean.class || a[4] != boolean.class) continue; n++;
            Xp.hookMethod(c, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
                if (!Boolean.TRUE.equals(p.args[2]) || !Boolean.TRUE.equals(p.args[4])) return;
                try { for (Field f : p.args[0].getClass().getDeclaredFields()) if (f.getType() == ComponentName.class && !java.lang.reflect.Modifier.isStatic(f.getModifiers())) { f.setAccessible(true); ComponentName app = (ComponentName) f.get(p.args[0]); int two = AutoPairs.id(app); AutoPairs.Pair pair = two == 0 ? null : AutoPairs.by(AutoPairs.now(), two); if (app != null && (pair != null ? navigation(pair.a) && navigation(pair.b) : navigation(app.getPackageName()))) p.args[2] = false; Health.solved(HEALTH, "Navigation"); } }
                catch (Throwable t) { Health.problem(HEALTH, "Navigation", "Navigation apps close when you start to drive: " + t); }
            } });
        }
        if (n == 0) throw new IllegalStateException("changed");
    }
    private static final HashMap<String, Boolean> sNavigation = new HashMap<String, Boolean>();

    private static synchronized boolean navigation(String app) { Boolean known = sNavigation.get(app); if (known == null) sNavigation.put(app, known = guides(PixelKit.sContext, app)); return known; }
    static boolean guides(Context c, String app) {
        boolean yes = false;
        try {
            PackageManager pm = c.getPackageManager(); ApplicationInfo i = pm.getApplicationInfo(app, 0);
            yes = (i.category == ApplicationInfo.CATEGORY_MAPS || pm.resolveActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("google.navigation:q=0,0")).setPackage(app), 0) != null) && pm.resolveActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0")).setPackage(app), 0) != null;
        } catch (Throwable ignored) { }
        return yes;
    }

    static void hide(final PixelKit.Kit k) throws Throwable {
        if (!k.place) return;
        Class<?> keeper = DexLook.owner(PixelKit.sContext, k.cl, "LAUNCHER_APP_ENABLED_DISABLED"); int n = 0;
        if (keeper == null) throw new IllegalStateException("the car's app list not found");
        for (Method m : keeper.getDeclaredMethods()) {
            if (java.lang.reflect.Modifier.isStatic(m.getModifiers()) || java.lang.reflect.Modifier.isPrivate(m.getModifiers()) || m.getReturnType() != boolean.class || m.getParameterTypes().length != 1 || m.getParameterTypes()[0] != ComponentName.class) continue;
            k.on(m, null, p -> { if (Boolean.TRUE.equals(p.getResult()) && p.args[0] != null) { Health.solved(HIDES, "List"); if (PixelKit.apps(HIDE).contains(entry((ComponentName) p.args[0]))) p.setResult(false); } }); n++;
        }
        if (n == 0) throw new IllegalStateException("the car's app list changed");
        try { assistant(k); } catch (Throwable t) { Health.problem(HIDES, "News, Reminder, Weather", "These stay in the car's app list: " + t.getMessage()); }
    }

    private static void assistant(PixelKit.Kit k) throws Throwable {
        if (!String.valueOf(android.app.Application.class.getMethod("getProcessName").invoke(null)).endsWith(":projection")) return; int n = 0;
        for (Method m : DexLook.methods(PixelKit.sContext, k.cl, "CarClientToken is not connected, skipping loading assistant actions.")) {
            final Class<?> type = m.getReturnType(); Method make = null; if (!List.class.isAssignableFrom(type)) continue;
            for (Class<?> c = type; c != null && make == null; c = c.getSuperclass()) for (Method x : c.getDeclaredMethods()) if (java.lang.reflect.Modifier.isStatic(x.getModifiers()) && x.getParameterTypes().length == 1 && x.getParameterTypes()[0] == Collection.class && type.isAssignableFrom(x.getReturnType())) make = x;
            if (make == null) continue; make.setAccessible(true); final Method copy = make; n++;
            Xp.hookMethod(m, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) {
                try {
                    List<?> now = (List<?>) p.getResult(); if (now == null || now.isEmpty()) return; ArrayList<Object> stay = new ArrayList<Object>(); Set<String> off = PixelKit.apps(HIDE); boolean known = false;
                    for (Object one : now) { ComponentName c = inside(one); known |= c != null; if (c == null || !off.contains(entry(c))) stay.add(one); }
                    if (stay.size() < now.size()) p.setResult(copy.invoke(null, stay)); if (known) Health.solved(HIDES, "News, Reminder, Weather"); else Health.problem(HIDES, "News, Reminder, Weather", "These stay in the car's app list: they have no name");
                } catch (Throwable t) { Health.problem(HIDES, "News, Reminder, Weather", "These stay in the car's app list: " + t); }
            } });
        }
        if (n == 0) throw new IllegalStateException("their list changed");
    }

    private static ComponentName inside(Object entry) throws Exception {
        for (Class<?> c = entry.getClass(); c != null && c != Object.class; c = c.getSuperclass()) for (Field f : c.getDeclaredFields()) {
            if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) continue; f.setAccessible(true); Object app = f.get(entry); if (app == null || app.getClass().getName().startsWith("java") || app.getClass().getName().startsWith("android")) continue;
            for (Field g : app.getClass().getDeclaredFields()) { if (java.lang.reflect.Modifier.isStatic(g.getModifiers()) || g.getType().isPrimitive()) continue; g.setAccessible(true); ComponentName one = component(g.get(app)); if (one != null) return one; }
        }
        return null;
    }

    private static final String[][] OWN = {
            {"car.phone", "Phone", "ic_logo_dialer_round|ic_logo_dialer", "TelecomService", "PhoneCarAppService"},
            {"car.calendar", "Calendar", "ic_calendar_app_icon", "CalendarCarAppService"},
            {"car.news", "News", "ic_news_assistantaction", "NewsAssistantAction"},
            {"car.reminder", "Reminder", "ic_reminder_assistantaction", "ReminderAssistantAction"},
            {"car.weather", "Weather", "ic_weather_assistantaction", "WeatherAssistantAction"},
            {"car.gamesnacks", "GameSnacks", "ic_gamesnacks", "GearSnacksService"},
            {"car.settings", "Settings", "ic_settings_applauncher", "CarSettingsService", "DefaultSettingsActivity"},
            {"car.customize", "Customize", "ic_customize_applauncher", "LauncherAppSettingsActivity"},
            {"car.exit", "Exit", "ic_applauncher_exit_icon", "OEMExitService"},
    };
    static String entry(ComponentName c) {
        int two = AutoPairs.id(c); if (two > 0) return AutoPairs.NAME + two;
        if (c.getPackageName().equals("com.google.android.googlequicksearchbox")) return "car.news";
        boolean own = AutoAny.CAR.equals(c.getPackageName()); if (!own && c.getClassName().length() > 0) return c.getPackageName();
        String what = own ? c.getClassName().substring(c.getClassName().lastIndexOf('.') + 1) : c.getPackageName();
        for (String[] o : OWN) for (int i = 3; i < o.length; i++) if (o[i].equals(what)) return o[0];
        return c.getPackageName();
    }
    static String carTitle(String key) {
        for (String[] item : OWN) if (item[0].equals(key)) return String.valueOf(I18n.cs(item[1]));
        return "";
    }
    static boolean own(String entry) { return entry.startsWith("car."); }

    static List<ApplicationInfo> choices(Context c, String key, PackageManager pm) {
        List<ApplicationInfo> all = pm.getInstalledApplications(HIDE.equals(key) ? PackageManager.GET_META_DATA : 0);
        if (!HIDE.equals(key) && !MINE.equals(key) && !AutoWide.KEY.equals(key)) return all; boolean pick = !HIDE.equals(key);
        ArrayList<ApplicationInfo> out = new ArrayList<ApplicationInfo>(); Set<String> open = new HashSet<String>();
        if (pick) for (android.content.pm.ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) open.add(r.activityInfo.packageName);
        Set<String> seen = HIDE.equals(key) ? learned() : open, off = new HashSet<String>(); if (HIDE.equals(key)) { String v = android.provider.Settings.Secure.getString(c.getContentResolver(), HIDE); if (v != null) off.addAll(java.util.Arrays.asList(v.split(","))); }
        for (ApplicationInfo a : all) {
            if (HIDE.equals(key) && !seen.isEmpty()) { if (!seen.contains(a.packageName) && !off.contains(a.packageName) || google(a.packageName)) continue; }
            else if (pick ? !open.contains(a.packageName) : !shows(pm, a)) continue;
            ApplicationInfo one = new ApplicationInfo(a); one.flags &= ~(ApplicationInfo.FLAG_SYSTEM | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP); out.add(one);
        }
        if (HIDE.equals(key)) for (String[] o : OWN) out.add(new Entry(o));
        return out;
    }

    private static boolean google(String app) { return app.equals(AutoAny.CAR) || app.equals("com.google.android.gms") || app.equals("com.google.android.googlequicksearchbox"); }

    private static boolean shows(PackageManager pm, ApplicationInfo a) {
        if (google(a.packageName)) return false; int id = a.metaData == null ? 0 : a.metaData.getInt("com.google.android.gms.car.application"); if (id == 0) return false; boolean any = false;
        try {
            android.content.res.XmlResourceParser x = pm.getXml(a.packageName, id, a); if (x == null) return true;
            try { for (int e; (e = x.next()) != 1; ) if (e == 2 && "uses".equals(x.getName())) { String n = x.getAttributeValue(null, "name"); if (n == null) continue; any = true; if (!n.equals("notification") && !n.equals("sms")) return true; } } finally { x.close(); }
        } catch (Throwable t) { return true; }
        return !any;
    }
    private static final class Entry extends ApplicationInfo {
        private final String[] own;
        Entry(String[] own) { this.own = own; packageName = own[0]; }
        @Override public CharSequence loadLabel(PackageManager pm) { return own[1]; }
        @Override public Drawable loadIcon(PackageManager pm) { return icon(own[0], pm); }
    }

    static Drawable icon(String entry, PackageManager pm) {
        if (entry.equals("car.phone")) try { return pm.resolveActivity(new Intent(Intent.ACTION_DIAL), PackageManager.MATCH_DEFAULT_ONLY).loadIcon(pm); } catch (Throwable ignored) { }
        for (String[] own : OWN) if (own[0].equals(entry)) {
            try { android.content.res.Resources r = pm.getResourcesForApplication(AutoAny.CAR); for (String n : own[2].split("\\|")) { int id = r.getIdentifier(n, "drawable", AutoAny.CAR); if (id != 0) return r.getDrawable(id, null); } } catch (Throwable ignored) { }
        }
        try { return pm.getApplicationIcon(AutoAny.CAR); } catch (Throwable t) { return null; }
    }

    static String command(String key, boolean on) {
        if (TubeShorts.KEY.equals(key)) return TubeShorts.command(on);
        if (!KEY.equals(key)) return PixelKit.command(key, on ? "1" : "0");
        return AutoLook.restart(key, on);
    }
}
