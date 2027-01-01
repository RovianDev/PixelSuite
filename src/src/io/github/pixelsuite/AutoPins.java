package io.github.pixelsuite;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

final class AutoPins {
    private AutoPins() {}
    static final String KEY = "pixelsuite_x_auto_pins", HEALTH = "kit_auto_pins", PHONE_APP = "+"; static final int ROOM = 6;
    private static final String TAG = "AutoPins", BAR = "GH.GhRailFrg", DATA = "GH.RailHotseatLD", LIST = "Skipping %s due to a conflicting driving optimized app", VIEW = "com.google.android.apps.auto.components.system.facetbar.hotseat.RailHotseatItemView"; private static final String[] IDS = {"hotseat_one", "hotseat_two", "hotseat_three", "hotseat_four"};
    private static final Handler MAIN = new Handler(Looper.getMainLooper()); private static final Runnable FILL = AutoPins::fill;

    private static volatile List<String> sPins = new ArrayList<String>(); private static volatile boolean sSet; private static String sTold = "";

    static volatile List<String> sBar; private static final String NOTHING = "-";

    static List<String> list(Context c) { List<String> all = AutoOrder.read(c, KEY); if (all.isEmpty()) return null; all.remove(NOTHING); return all; }
    static String command(List<String> now) { return now.isEmpty() ? "settings put secure " + KEY + " '" + NOTHING + "'" : AutoOrder.command(KEY, now); }
    private static void read(Context c) { List<String> all = list(c); sSet = all != null; sPins = all == null ? new ArrayList<String>() : all; }

    private static void tell(View[] four) {
        try {
            StringBuilder s = new StringBuilder(); for (View v : four) { ComponentName c = v == null || v.getVisibility() != View.VISIBLE ? null : app(sOwn.get(v)); if (c == null) continue; String name = null; synchronized (sKnown) { for (Map.Entry<String, ComponentName> e : sKnown.entrySet()) if (e.getValue().equals(c)) name = e.getKey(); } if (name == null) name = AutoAny.entry(c); s.append(s.length() == 0 ? "" : ",").append(name); }
            if (s.length() == 0 || sTold.equals(s.toString())) return; sTold = s.toString(); PixelKit.sContext.getSharedPreferences("suite_car", Context.MODE_PRIVATE).edit().putString("dock", sTold).apply(); Health.solved(HEALTH, "Known");
        } catch (Throwable t) { Health.problem(HEALTH, "Known", "The Pin apps page can't tell what's on your car's bar: " + t); }
    }

    private static final WeakHashMap<View, Object> sOwn = new WeakHashMap<View, Object>(); private static final ArrayList<Object> sLast = new ArrayList<Object>(); private static final WeakHashMap<View, String> sNow = new WeakHashMap<View, String>(); private static final WeakHashMap<View, Boolean> sMore = new WeakHashMap<View, Boolean>(), sWatched = new WeakHashMap<View, Boolean>();
    private static WeakReference<Object> sMaker; private static Method sMake, sBind; private static Object[] sHow; private static Class<?> sItem; private static java.lang.reflect.Field sApp; private static boolean sBusy, sLate;

    private static final HashMap<String, ComponentName> sKnown = new HashMap<String, ComponentName>();
    static boolean ran() { return !sPins.isEmpty() && !sNow.isEmpty(); } static boolean wanted() { return sSet && !sPins.isEmpty(); }

    static void start(final Context c, final ClassLoader cl) {
        try {
            read(c); DexLook.prepare(c, BAR, DATA, LIST);
            Class<?> bar = DexLook.owner(c, cl, BAR), data = DexLook.owner(c, cl, DATA), view = Class.forName(VIEW, false, cl); if (bar == null || data == null) throw new IllegalStateException("the bar wasn't found");
            Method bind = null; for (Method m : bar.getDeclaredMethods()) { Class<?>[] a = m.getParameterTypes(); if (Modifier.isStatic(m.getModifiers()) && m.getReturnType() == void.class && a.length == 2 && a[0] == view) { bind = m; sItem = a[1]; } }
            if (bind == null) throw new IllegalStateException("its places changed");
            for (Method m : data.getDeclaredMethods()) { Class<?>[] a = m.getParameterTypes(); if (m.getReturnType() == sItem && !Modifier.isStatic(m.getModifiers()) && a.length == 5 && a[0] == ComponentName.class && a[1] == ComponentName.class && a[3] == boolean.class && a[4] == boolean.class) sMake = m; }
            for (java.lang.reflect.Field f : sItem.getDeclaredFields()) if (f.getType() == ComponentName.class) { f.setAccessible(true); sApp = f; }
            if (sMake == null || sApp == null) throw new IllegalStateException("its icons changed"); sMake.setAccessible(true); bind.setAccessible(true); sBind = bind;
            Xp.hookMethod(sMake, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) {
                if (sBusy || p.args[2] == null || !"RECENT".equals(String.valueOf(((Enum<?>) p.args[2]).name()))) return;
                synchronized (sLast) { sMaker = new WeakReference<Object>(p.thisObject); sHow = p.args.clone(); if (p.getResult() != null) { sLast.add(p.getResult()); while (sLast.size() > 3) sLast.remove(0); } } soon();
            } });
            Xp.hookMethod(bind, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
                if (sBusy || p.args[0] == null) return; View v = (View) p.args[0]; sOwn.put(v, p.args[1]); if (!sSet || sHow == null) { soon(); return; } p.setResult(null); soon();
            } });
            for (Method m : DexLook.methods(c, cl, LIST)) if (Map.class.isAssignableFrom(m.getReturnType())) Xp.hookMethod(m, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { try { learn((Map<?, ?>) p.getResult()); } catch (Throwable t) { Health.problem(HEALTH, "Apps", "Car apps can't be pinned: " + t); } } });
            ContentObserver changed = new ContentObserver(MAIN) { @Override public void onChange(boolean self) { read(c); FILL.run(); } }; c.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(KEY), false, changed);
        } catch (Throwable t) { Health.problem(HEALTH, "Places", "The small apps on your car's bar are Android Auto's own: " + t.getMessage()); }
    }
    private static void soon() { MAIN.removeCallbacks(FILL); MAIN.post(FILL); }

    private static void learn(Map<?, ?> all) throws Exception {
        if (all == null) return; boolean more = false; HashMap<String, ComponentName> now = new HashMap<String, ComponentName>(); { for (Map.Entry<?, ?> e : all.entrySet()) { ComponentName c = AutoAny.component(e.getKey()); if (c == null) continue; String app = String.valueOf(e.getValue()), name = app.contains("isNativeApp=false") ? AutoAny.entry(c) : app.contains("isNativeApp=true") ? PHONE_APP + (AutoPairs.id(c) > 0 ? AutoAny.entry(c) : c.getPackageName()) : null; if (name == null) continue; ComponentName was = now.get(name); if (was == null || was.equals(c) || front(c)) now.put(name, c); } }

        synchronized (sKnown) { for (Map.Entry<String, ComponentName> e : now.entrySet()) more |= !e.getValue().equals(sKnown.put(e.getKey(), e.getValue())); }
        if (more && !sBusy && !sPins.isEmpty()) soon();
    }

    private static final HashMap<String, ComponentName> sFront = new HashMap<String, ComponentName>();
    private static boolean front(ComponentName c) { synchronized (sFront) { String app = c.getPackageName(); if (!sFront.containsKey(app)) { Intent i = PixelKit.sContext.getPackageManager().getLaunchIntentForPackage(app); sFront.put(app, i == null ? null : i.getComponent()); } return c.equals(sFront.get(app)); } }

    private static long sFrom; private static int sFills;
    private static void count() { long t = android.os.SystemClock.uptimeMillis(); if (t - sFrom > 20000) { if (sFrom > 0) { if (sFills > 200 && t - sFrom < 25000) Health.problem(HEALTH, "At rest", "The pinned apps in your car keep your phone busy: " + sFills + " times in 20 seconds"); else Health.solved(HEALTH, "At rest"); } sFrom = t; sFills = 0; } sFills++; }

    private static ComponentName find(String name) {
        if (name.startsWith(PHONE_APP + AutoPairs.NAME)) { AutoPairs.Pair two = AutoPairs.by(AutoPairs.now(), name.substring(1)); return two == null ? null : AutoPairs.alias(two.id); }
        synchronized (sKnown) { ComponentName c = sKnown.get(name); if (c != null) return c; } Context c = PixelKit.sContext; PackageManager pm = c.getPackageManager();
        if (name.startsWith(PHONE_APP)) { Intent i = pm.getLaunchIntentForPackage(name.substring(1)); return i == null ? null : i.getComponent(); }
        String kept = c.getSharedPreferences("suite_pins", Context.MODE_PRIVATE).getString(name, null); return kept == null ? null : ComponentName.unflattenFromString(kept);
    }
    private static void keep(String name, ComponentName c) { if (!name.startsWith(PHONE_APP)) { android.content.SharedPreferences s = PixelKit.sContext.getSharedPreferences("suite_pins", Context.MODE_PRIVATE); String f = c.flattenToString(); if (!f.equals(s.getString(name, null))) s.edit().putString(name, f).apply(); } }

    private static ComponentName app(Object item) { try { return item == null ? null : (ComponentName) sApp.get(item); } catch (Throwable t) { return null; } }

    private static void fill() {
        if (sItem == null || sBind == null) return; count();
        try {
            LinearLayout box = null; View[] four = new View[4]; for (View v : new ArrayList<View>(sOwn.keySet())) { if (!v.isAttachedToWindow() || !(v.getParent() instanceof LinearLayout)) continue; String id = v.getId() == View.NO_ID ? "" : v.getResources().getResourceEntryName(v.getId()); for (int i = 0; i < 4; i++) if (IDS[i].equals(id)) { four[i] = v; box = (LinearLayout) v.getParent(); } }
            if (box == null) { if (!sOwn.isEmpty() && !sLate) { sLate = true; MAIN.postDelayed(FILL, 400); } return; } sLate = false;
            for (int i = 0; i < 4; i++) if (four[i] == null) { int id = box.getResources().getIdentifier(IDS[i], "id", AutoAny.CAR); four[i] = id == 0 ? null : box.findViewById(id); } if (four[0] == null) throw new IllegalStateException("its places have other names");
            List<String> pins = sPins; ArrayList<View> extra = new ArrayList<View>(); for (int i = 0; i < box.getChildCount(); i++) if (sMore.containsKey(box.getChildAt(i))) extra.add(box.getChildAt(i));
            if (!sSet || sHow == null) { for (View v : extra) box.removeView(v); for (View v : four) if (v != null && sNow.containsKey(v)) { if (sOwn.get(v) != null) { v.setVisibility(View.VISIBLE); bind(v, sOwn.get(v)); } else v.setVisibility(View.GONE); } sNow.clear(); tell(four); return; }
            ArrayList<Object> want = new ArrayList<Object>(); ArrayList<ComponentName> there = new ArrayList<ComponentName>(); int lost = 0; String gone = null; Object maker = sMaker == null ? null : sMaker.get(); if (maker == null) return;
            sBusy = true; try { for (String pin : pins) { if (want.size() == ROOM) break; ComponentName c = find(pin); if (c == null) { if (!pin.startsWith(PHONE_APP + AutoPairs.NAME)) { lost++; gone = pin; } continue; } if (there.contains(c)) continue; Object item = sMake.invoke(maker, c, sHow[1], sHow[2], sHow[3], sHow[4]); if (item == null) continue; want.add(item); there.add(c); keep(pin, c); } } finally { sBusy = false; }
            boolean up = box.getOrientation() == LinearLayout.VERTICAL; View first = four[0], dock = part(box, "dock_container"), widget = part(box, "rail_ongoing_widget"); int one = up ? first.getHeight() : first.getWidth(), room = 4;
            if (dock != null && one > 0) { room = Math.max(3, Math.min(ROOM, space(dock, up) / one)); if (!sWatched.containsKey(dock) && dock.getParent() instanceof View) { View rail = (View) dock.getParent(); sWatched.put(dock, true); View.OnLayoutChangeListener moved = (v, l, t, r, bb, l2, t2, r2, b2) -> { if (r - l != r2 - l2 || bb - t != b2 - t2) soon(); }; rail.addOnLayoutChangeListener(moved); if (widget != null) widget.addOnLayoutChangeListener(moved); } }
            int n = Math.min(want.size(), room);
            while (extra.size() > Math.max(0, n - 4)) box.removeView(extra.remove(extra.size() - 1));
            while (extra.size() < n - 4) { Constructor<?> k = first.getClass().getConstructor(Context.class); View v = (View) k.newInstance(first.getContext()); sMore.put(v, true); LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(first.getLayoutParams().width, first.getLayoutParams().height); box.addView(v, at); extra.add(v); v.setAlpha(0); v.setScaleX(.7f); v.setScaleY(.7f); v.animate().alpha(1).scaleX(1).scaleY(1).setDuration(240).setInterpolator(new android.view.animation.PathInterpolator(.2f, 0, 0, 1)).start(); }
            for (int i = 0; i < 4 + extra.size(); i++) { View v = i < 4 ? four[i] : extra.get(i - 4); if (v == null) continue; if (i < n) { if (v.getVisibility() != View.VISIBLE) v.setVisibility(View.VISIBLE); if (!like(want.get(i)).equals(sNow.get(v))) bind(v, want.get(i)); } else if (v.getVisibility() == View.VISIBLE) v.setVisibility(View.GONE); }
            for (View v : extra) ring(first, v);
            if (lost == 0) Health.solved(HEALTH, "Apps"); else Health.problem(HEALTH, "Apps", "A pinned app isn't in your car: " + gone); Health.solved(HEALTH, "Places"); AutoGuard.ran("Pins");
        } catch (Throwable t) { sBusy = false; Health.problem(HEALTH, "Places", "The small apps on your car's bar are Android Auto's own: " + t); }
    }

    static void open(String app) { ComponentName c = find(PHONE_APP + app); synchronized (sKnown) { if (!sKnown.containsKey(PHONE_APP + app)) c = sKnown.get(app); } String no = c == null ? null : open(c); if (no != null && !no.isEmpty()) Health.problem(AutoCard.HEALTH, "Open", "A tap on the card next to the map doesn't open its app: " + no); }

    static String phone(String app) { ComponentName c = find(PHONE_APP + app); return c == null ? "it can't be opened" : open(c); }

    static String open(ComponentName c) {
        try {
            Object maker = sMaker == null ? null : sMaker.get(); if (maker == null || sHow == null) return ""; Object item; sBusy = true; try { item = sMake.invoke(maker, c, sHow[1], sHow[2], sHow[3], sHow[4]); } finally { sBusy = false; } if (item == null) return "Android Auto doesn't have it now";
            for (java.lang.reflect.Field f : sItem.getDeclaredFields()) { if (!f.getType().isInterface() || Modifier.isStatic(f.getModifiers())) continue; f.setAccessible(true); Object tap = f.get(item); if (tap == null) continue; for (Method m : f.getType().getDeclaredMethods()) if (m.getParameterTypes().length == 0 && m.getReturnType() == Object.class) { m.setAccessible(true); m.invoke(tap); return null; } } throw new IllegalStateException("no tap");
        } catch (Throwable t) { return String.valueOf(t.getCause() == null ? t : t.getCause()); }
    }
    private static void bind(View v, Object item) throws Exception { sBusy = true; try { sBind.invoke(null, v, item); sNow.put(v, like(item)); } finally { sBusy = false; } }

    private static void ring(View from, View to) {
        try { for (java.lang.reflect.Field f : from.getClass().getDeclaredFields()) { if (!android.graphics.drawable.Drawable.class.isAssignableFrom(f.getType())) continue; f.setAccessible(true); Object a = f.get(from), b = f.get(to); if (a == null || b == null) continue; for (java.lang.reflect.Field c : a.getClass().getDeclaredFields()) if (c.getType() == int.class && !Modifier.isStatic(c.getModifiers())) { c.setAccessible(true); if (c.getInt(a) != c.getInt(b)) { c.setInt(b, c.getInt(a)); ((android.graphics.drawable.Drawable) b).invalidateSelf(); } } } }
        catch (Throwable t) { Health.problem(HEALTH, "Ring", "A pinned app has no ring around it: " + t); }
    }

    private static int space(View dock, boolean up) {
        ViewGroup rail = (ViewGroup) dock.getParent(); int all = up ? rail.getHeight() : rail.getWidth(), middle = up ? (dock.getTop() + dock.getBottom()) / 2 : (dock.getLeft() + dock.getRight()) / 2, from = 0, to = all;
        for (int i = 0; i < rail.getChildCount(); i++) { View v = rail.getChildAt(i); int a = up ? v.getTop() : v.getLeft(), b = up ? v.getBottom() : v.getRight(); if (v == dock || v.getVisibility() != View.VISIBLE || b - a <= 0 || b - a > all * .8f || v.getClass().getName().endsWith("Space") || v.getClass().getName().endsWith("Barrier")) continue; if (b <= middle) from = Math.max(from, b); else if (a >= middle) to = Math.min(to, a); }
        View widget = part(dock, "rail_ongoing_widget"); int used = widget != null && widget.isShown() ? up ? widget.getHeight() : widget.getWidth() : 0; return 2 * Math.min(middle - from, to - middle) - used;
    }

    private static String like(Object item) { String s = String.valueOf(item); int end = s.indexOf(", onClick="); return end < 0 ? s : s.substring(0, end); }
    private static View part(View in, String id) { int i = in.getResources().getIdentifier(id, "id", AutoAny.CAR); return i == 0 ? null : in.getRootView().findViewById(i); }
}
