package io.github.pixelsuite;

import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.WeakHashMap;

final class TubeGrid {
    private TubeGrid() {}
    private static final String TAG = "TubeGrid", LINE = "No empty boxes", ONES = "Single Shorts", SIZE = "Same size"; private static final byte[][] SHORT = {"_shorts_".getBytes(), "/shorts/".getBytes()};
    interface Junk { boolean is(String name); }

    private static final class Page { Object data; int size = -1, tries, left, at = Integer.MIN_VALUE, kids; long seen, moved; Object hole; int edged, wide; boolean asked, rows;   boolean waits, forgets; int big; final IdentityHashMap<Object, Long> flat = new IdentityHashMap<Object, Long>(); IdentityHashMap<Object, Boolean> known = new IdentityHashMap<Object, Boolean>(), next = new IdentityHashMap<Object, Boolean>(); }
    private static final WeakHashMap<View, Page> PAGES = new WeakHashMap<View, Page>(); private static Junk sJunk; private static Class<?> sList, sList0; private static Field sRoot, sManager; private static Method sSize, sItem, sPlace; private static final Handler MAIN = new Handler(Looper.getMainLooper()); private static boolean sFine;

    static void hook(ClassLoader cl, Junk junk) throws Exception {
        sJunk = junk; Class<?> c = null; for (String n : new String[]{"android.support.v7.widget.RecyclerView", "androidx.recyclerview.widget.RecyclerView"}) try { c = Class.forName(n, false, cl); break; } catch (ClassNotFoundException ignored) { } if (c == null) throw new IllegalStateException("no list"); sList0 = c;
        Xp.hookMethod(c.getDeclaredMethod("onLayout", boolean.class, int.class, int.class, int.class, int.class), new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) { if (TubeWide.car((View) p.thisObject)) try { TubeWide.before((View) p.thisObject, manager((View) p.thisObject)); } catch (Throwable t) { TubeWide.bad(t); } }
            @Override protected void afterHookedMethod(Xp.Param p) { if (TubeWide.car((View) p.thisObject)) try { Object m = manager((View) p.thisObject); if (m != null) TubeWide.laid((ViewGroup) p.thisObject, m); } catch (Throwable t) { TubeWide.bad(t); }
                if (PixelKit.value(TubeShorts.KEY) != 0) try { laid((ViewGroup) p.thisObject); } catch (Throwable t) { broken(t); } } });
    }
    private static void broken(Throwable t) { sFine = false; Health.problem(TubeShorts.HEALTH, LINE, "There are empty boxes between YouTube's videos: this version changed: " + t); }

    private static void big(final ViewGroup v, final Page g) {
        View bad = null; int n = v.getChildCount(), all = v.getWidth(); for (int i = 1; i < n && bad == null; i++) { View c = v.getChildAt(i), b = v.getChildAt(i - 1); if (c.getHeight() < 2 || b.getHeight() < 2 || c.getTop() != b.getTop() || b.getWidth() > all * .6f || c.getLeft() <= b.getLeft()) continue; if (c.getRight() > all + 4 || c.getWidth() > b.getWidth() * 1.5f) bad = c; }
        if (bad != null && edge(v, g, bad, all)) return;
        if (bad == null) { if (g.big > 0) { g.big = 0; Health.solved(TubeShorts.HEALTH, SIZE); } return; } if (g.big > 3 || g.forgets) return; final int step = ++g.big;
        Health.trace(TAG, "a video too big for its place: " + bad.getLeft() + "+" + bad.getWidth() + "x" + bad.getHeight() + " of " + all + ", look " + step); if (step == 4) { Health.problem(TubeShorts.HEALTH, SIZE, "A video in YouTube is much bigger than the ones next to it"); return; }
        g.forgets = true; v.postDelayed(() -> { g.forgets = false; try { forget(v); v.requestLayout(); } catch (Throwable t) { Health.problem(TubeShorts.HEALTH, SIZE, "A video in YouTube is much bigger than the ones next to it: this version changed: " + t); } }, step == 1 ? 0 : 200);
    }

    private static boolean edge(final ViewGroup v, final Page g, View bad, int all) {
        if (!TubeWide.car(v) || g.edged >= 4 && g.wide == all) return false; int over = bad.getRight() - all, first = all; for (int i = 0; i < v.getChildCount(); i++) { View c = v.getChildAt(i); if (c.getHeight() > 1) { first = Math.min(first, c.getLeft()); if (c != bad && c.getTop() == bad.getTop() && Math.abs(c.getWidth() - bad.getWidth()) > 3) return false; } }
        if (over <= 0 || over > all * .03f) return false; if (g.wide != all) { g.wide = all; g.edged = 0; } g.edged++; final int more = over + Math.max(0, Math.min(first, all / 30)); if (g.edged == 1) Health.trace(TAG, "a row is " + over + " too wide of " + all + ", room " + v.getPaddingLeft() + " and " + v.getPaddingRight() + ", first at " + first);
        v.post(() -> { try { v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight() + more, v.getPaddingBottom()); forget(v); v.requestLayout(); } catch (Throwable t) { broken(t); } }); return true;
    }

    private static void forget(ViewGroup v) throws Exception {
        for (Class<?> c = v.getClass(); c != null && c != ViewGroup.class; c = c.getSuperclass()) for (Field f : c.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers()) || !Modifier.isAbstract(f.getType().getModifiers()) || f.getType().isInterface() || f.getType().isPrimitive()) continue; f.setAccessible(true); Object o = f.get(v); if (o == null) continue;
            for (Class<?> k = o.getClass(); k != null && k != Object.class; k = k.getSuperclass()) for (Field x : k.getDeclaredFields()) {
                if (Modifier.isStatic(x.getModifiers()) || !android.database.Observable.class.isAssignableFrom(x.getType())) continue; x.setAccessible(true); Object all = x.get(o); if (all == null) continue; Field who = android.database.Observable.class.getDeclaredField("mObservers"); who.setAccessible(true); int told = 0;
                for (Object one : new ArrayList<Object>((List<?>) who.get(all))) { Class<?> top = one.getClass(); while (top.getSuperclass() != null && top.getSuperclass() != Object.class) top = top.getSuperclass(); for (Method m : top.getDeclaredMethods()) if (!Modifier.isStatic(m.getModifiers()) && m.getReturnType() == void.class && m.getParameterTypes().length == 0) { m.setAccessible(true); m.invoke(one); told++; } }
                if (told > 0) return;
            }
        } throw new IllegalStateException("nobody to tell");
    }

    private static Object manager(View v) throws Exception {
        if (sManager == null) for (Class<?> c = v.getClass(); c != null && c != ViewGroup.class; c = c.getSuperclass()) for (Field f : c.getDeclaredFields()) if (!Modifier.isStatic(f.getModifiers()) && !f.getType().isPrimitive()) { f.setAccessible(true); Object o = f.get(v); if (o != null && flow(o)) { sManager = f; return o; } }
        if (sManager == null || !sManager.getDeclaringClass().isInstance(v)) return null; Object o = sManager.get(v); return o != null && flow(o) ? o : null;
    }
    private static final WeakHashMap<Class<?>, Boolean> FLOW = new WeakHashMap<Class<?>, Boolean>();
    private static boolean flow(Object o) { Boolean b = FLOW.get(o.getClass()); if (b == null) { b = false; for (Class<?> c = o.getClass(); c != null && !b; c = c.getSuperclass()) b = c.getName().endsWith(".FlowLayoutManager"); FLOW.put(o.getClass(), b); } return b; }

    private static void laid(ViewGroup v) throws Exception {
        Page g = PAGES.get(v); if (g == null) { if (v.getWidth() == 0 || manager(v) == null) return; PAGES.put(v, g = new Page()); watch(v); } big(v, g); look(v, g);
    }

    private static void watch(final ViewGroup v) { v.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener() { @Override public boolean onPreDraw() { try { Page g = PAGES.get(v); if (g != null && v.isAttachedToWindow() && v.isShown() && PixelKit.value(TubeShorts.KEY) != 0) look(v, g); } catch (Throwable t) { broken(t); } return true; } }); }
    private static void look(ViewGroup v, Page g) throws Exception {
        if (g.asked) return;
        if (g.data == null) { if (g.tries > 40 || v.getChildCount() == 0) return; g.tries++; g.data = data(v); if (g.data == null) { if (g.tries > 40) throw new IllegalStateException("page without its list"); return; } }
        if (sPlace != null || v.getChildCount() > 3) veil(v, g); int n = (Integer) sSize.invoke(sRoot.get(g.data)); long now = android.os.SystemClock.uptimeMillis(); boolean flat = false; View one = v.getChildCount() == 0 ? null : v.getChildAt(0); int at = one == null ? 0 : one.getTop() ^ System.identityHashCode(one); if (at != g.at) { g.at = at; g.moved = now; if (!g.waits) { g.waits = true; final Page q = g; v.postDelayed(() -> { q.waits = false; v.invalidate(); }, 420); } }   if (now - g.seen > 250 && now - g.moved > 160) { g.seen = now; flat = flat(v, g); full(v, g); } if (n == g.size && !flat) return; g.asked = true; final Page q = g; MAIN.postAtFrontOfQueue(() -> { q.asked = false; try { tidy(q); } catch (Throwable t) { broken(t); } });
    }

    private static boolean flat(ViewGroup v, Page g) throws Exception {
        boolean any = false; long now = android.os.SystemClock.uptimeMillis(); for (int i = 0; i < v.getChildCount(); i++) { View c = v.getChildAt(i); int w = c.getWidth(); if (w > v.getWidth() * .6f && c.getHeight() > 1 && sideways(v, g, c)) { Object it = at(v, g, c); Long since = g.flat.get(it); if (since == null) { g.flat.put(it, now); v.postDelayed(v::requestLayout, 600); } else if (now - since > 500) any = true; continue; } if (w == 0 || w > v.getWidth() * .6f) continue; if (!g.rows) { g.rows = true; g.known.clear(); g.size = -1; } if (c.getHeight() > w * 1.3f) { tall(v, g, c); continue; } if (c.getHeight() > 1) continue; Object it = at(v, g, c); if (it == null) continue; Long since = g.flat.get(it); if (since == null) { g.flat.put(it, now); v.postDelayed(v::requestLayout, 600); } else if (now - since > 500) any = true; } return any;
    }

    private static void tall(ViewGroup v, Page g, View c) throws Exception { Object it = at(v, g, c); if (it == null || g.flat.containsKey(it)) return; String n = name(it); if (n == null || !n.contains("video") || !g.known.containsKey(it)) return; g.flat.put(it, 0L); g.size = -1; Health.problem(TubeShorts.HEALTH, ONES, "Single Shorts are only found by their shape now: YouTube changed their sign"); }

    private static void full(ViewGroup v, Page g) throws Exception {
        Object hole = null; int n = v.getChildCount(); for (int i = 0; i + 1 < n && hole == null; i++) { View c = v.getChildAt(i), d = v.getChildAt(i + 1); int w = c.getWidth(); if (w == 0 || w > v.getWidth() * .6f || c.getHeight() < 2 || d.getTop() <= c.getTop() || c.getRight() + w > v.getWidth() || d.getTop() > v.getHeight() || c.getBottom() < 0) continue; hole = at(v, g, c); }
        if (hole == null || hole != g.hole) { g.hole = hole; g.left = 0; return; } if (++g.left == 8) { Health.trace(TAG, "a row ends too early"); Health.problem(TubeShorts.HEALTH, LINE, "There's an empty box between YouTube's videos: a row isn't filled up"); }
    }

    private static boolean one(Object it) throws Exception { Field f = BYTES.get(it.getClass()); Object o = f == null ? null : f.get(it); if (!(o instanceof byte[])) return false; byte[] b = (byte[]) o; for (byte[] s : SHORT) for (int i = 0, e = b.length - s.length; i <= e; i++) if (b[i] == s[0]) { int k = 1; while (k < s.length && b[i + k] == s[k]) k++; if (k == s.length) return true; } return false; }

    private static final String[] IN_POSTS = {"_post_responsive_root", "_post_root", "post_base_wrapper", "create_post", "community_page", "community_post", "/post/"}, IN_VIDEOS = {"video_lockup", "/watch?v=", "video_with_context", "compact_video"};
    private static boolean posts(Object it, String n) throws Exception {
        Field f = BYTES.get(it.getClass()); Object o = f == null ? null : f.get(it); if (!(o instanceof byte[])) return false; String in = new String((byte[]) o, StandardCharsets.ISO_8859_1); int p = 0, v = 0; for (String s : IN_POSTS) if (in.contains(s)) p++; for (String s : IN_VIDEOS) if (in.contains(s)) v++;
        return p > 0 && v == 0;
    }

    private static final WeakHashMap<View, Boolean> VEILED = new WeakHashMap<View, Boolean>();
    private static void veil(ViewGroup v, Page g) throws Exception {
        for (int i = 0; i < v.getChildCount(); i++) { View c = v.getChildAt(i); boolean was = VEILED.containsKey(c), hide = c.getWidth() > v.getWidth() * .6f && c.getHeight() > 1 && inner(c, 0) != null && sideways(v, g, c); if (hide == was) continue; if (hide) { VEILED.put(c, true); c.setAlpha(0); } else { VEILED.remove(c); c.setAlpha(1); } }
    }

    private static boolean sideways(ViewGroup v, Page g, View c) throws Exception {
        Object it = at(v, g, c); String n = name(it); if (n == null || !n.contains("shelf")) return false; ViewGroup in = inner(c, 0); if (in == null || in.getChildCount() == 0) return false; int shows = 0, not = 0; for (int i = 0; i < in.getChildCount(); i++) { View x = in.getChildAt(i); if (x.getWidth() > 1 && x.getHeight() > 1) shows++; else not++; }
        if (!g.known.containsKey(in)) { g.known.put(in, false); } return not > 0 && shows <= 1;
    }
    private static ViewGroup inner(View c, int deep) { if (!(c instanceof ViewGroup) || deep > 7) return null; ViewGroup p = (ViewGroup) c; if (deep > 0 && sList0 != null && sList0.isInstance(p)) return p; for (int i = 0; i < p.getChildCount(); i++) { ViewGroup r = inner(p.getChildAt(i), deep + 1); if (r != null) return r; } return null; }
    private static Object at(ViewGroup v, Page g, View c) throws Exception {
        if (sPlace == null) { Object m = manager(v); if (m == null || v.getChildCount() < 4) return null; for (Class<?> k = m.getClass(); k != null && sPlace == null; k = k.getSuperclass()) for (Method x : k.getDeclaredMethods()) if (Modifier.isStatic(x.getModifiers()) && x.getReturnType() == int.class && x.getParameterTypes().length == 1 && x.getParameterTypes()[0] == View.class) { x.setAccessible(true); boolean ok = true; for (int i = 1; ok && i < v.getChildCount(); i++) ok = (Integer) x.invoke(null, v.getChildAt(i)) == (Integer) x.invoke(null, v.getChildAt(i - 1)) + 1; if (ok) { sPlace = x; break; } } if (sPlace == null) return null; }
        int n = (Integer) sPlace.invoke(null, c); Object root = sRoot.get(g.data); return n < 0 || n >= (Integer) sSize.invoke(root) ? null : sItem.invoke(root, n);
    }

    private static Object data(ViewGroup v) throws Exception {
        for (Class<?> c = v.getClass(); c != null && c != ViewGroup.class; c = c.getSuperclass()) for (Field f : c.getDeclaredFields()) {
            if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive() || !Modifier.isAbstract(f.getType().getModifiers()) || f.getType().isInterface()) continue; f.setAccessible(true); Object o = f.get(v); if (o == null) continue; Object d = behind(o, f.getType()); if (d != null) return d;
        } return null;
    }
    private static Object behind(Object from, Class<?> kind) throws Exception {
        IdentityHashMap<Object, Boolean> seen = new IdentityHashMap<Object, Boolean>(); ArrayDeque<Object[]> q = new ArrayDeque<Object[]>(); q.add(new Object[]{from, 0}); int n = 0;
        while (!q.isEmpty() && n++ < 1500) {
            Object[] a = q.poll(); Object o = a[0]; int deep = (Integer) a[1]; if (seen.put(o, true) != null) continue; if (kind.isInstance(o) && list(o)) return o; if (deep >= 6) continue; String name = o.getClass().getName();
            if (name.startsWith("java.") || name.startsWith("[") || name.startsWith("android.") && !name.startsWith("android.support") || o instanceof View || o instanceof android.content.Context) continue;
            for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) for (Field f : c.getDeclaredFields()) { if (Modifier.isStatic(f.getModifiers()) || f.getType().isPrimitive()) continue; try { f.setAccessible(true); Object x = f.get(o); if (x != null) q.add(new Object[]{x, deep + 1}); } catch (Throwable ignored) { } }
        } return null;
    }

    private static boolean list(Object o) {
        try { o.getClass().getMethod("getItem", int.class); } catch (NoSuchMethodException e) { return false; }
        for (Field f : o.getClass().getDeclaredFields()) { Class<?> t = f.getType(); if (!t.isInterface() || Modifier.isStatic(f.getModifiers())) continue; Method size = null, item = null; boolean has = false; for (Method m : t.getMethods()) { Class<?>[] p = m.getParameterTypes(); Class<?> r = m.getReturnType(); if (p.length == 0 && r == int.class) size = m; else if (p.length == 1 && p[0] == int.class && r == Object.class) item = m; else if (p.length == 1 && p[0] == Object.class && r == boolean.class) has = true; } if (size != null && item != null && has) { f.setAccessible(true); sRoot = f; sList = t; sSize = size; sItem = item; return true; } }
        return false;
    }

    private static int sTaken;
    private static void tidy(Page g) throws Exception {
        Object root = sRoot.get(g.data); int before = size(root); sTaken = 0; boolean asked = false; long now = android.os.SystemClock.uptimeMillis(); for (Long l : g.flat.values()) asked |= now - l > 500; g.next = new IdentityHashMap<Object, Boolean>(); clean(null, root, g, 0); g.known = g.next; g.size = size(root); if (asked && sTaken == 0) { broken(new IllegalStateException("a hidden part isn't in the list")); g.flat.clear(); return; } if (sTaken > 0) g.flat.clear();
        if (before > 3 && !sFine) { sFine = true; Health.solved(TubeShorts.HEALTH, LINE); Health.solved(TubeShorts.HEALTH, ONES); }
    }
    private static int size(Object o) throws Exception { return (Integer) sSize.invoke(o); }

    private static boolean clean(Object parent, Object o, Page g, int deep) throws Exception {
        List<Object> in = parts(o); if (in == null) { if (size(o) != 1) return false; Object it = sItem.invoke(o, 0); if (Boolean.FALSE.equals(g.known.get(it)) && g.flat.isEmpty()) { g.next.put(it, false); return false; } String n = name(it); boolean flat = g.flat.containsKey(it) && android.os.SystemClock.uptimeMillis() - g.flat.get(it) > 500; Boolean one = g.known.get(it); if (one == null) one = g.rows && n != null && n.contains("video") && one(it); g.next.put(it, one); boolean posts = n != null && n.contains("shelf") && posts(it, n); if (n != null && sJunk.is(n) || one || flat || posts) { sTaken++; return true; } return false; }
        if (deep > 6) return false; boolean any = false; for (Object x : in) if (clean(o, x, g, deep + 1)) { out(o).invoke(o, x); any = true; } if (!any || parent == null) return false; for (Object x : parts(o)) if (size(x) > 0) { String n = size(x) == 1 && !(parts(x) != null) ? name(sItem.invoke(x, 0)) : null; if (n == null || !n.contains("header") && !n.contains("footer")) return false; } return true;
    }
    private static final WeakHashMap<Class<?>, Method> OUT = new WeakHashMap<Class<?>, Method>(); private static final WeakHashMap<Class<?>, Field[]> PARTS = new WeakHashMap<Class<?>, Field[]>();
    private static Method out(Object o) { Method m = OUT.get(o.getClass()); if (m == null) { for (Method x : o.getClass().getMethods()) if (x.getReturnType() == void.class && x.getParameterTypes().length == 1 && x.getParameterTypes()[0] == sList && !Modifier.isStatic(x.getModifiers())) { if (m != null) throw new IllegalStateException("two ways out"); m = x; } if (m == null) throw new IllegalStateException("no way out"); m.setAccessible(true); OUT.put(o.getClass(), m); } return m; }

    private static List<Object> parts(Object o) throws Exception {
        if (o instanceof List) return null; Field[] f = PARTS.get(o.getClass());
        if (f == null) { for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) for (Field a : c.getDeclaredFields()) { if (f != null && f.length > 0 || Modifier.isStatic(a.getModifiers()) || a.getType() != List.class) continue; a.setAccessible(true); List<?> l = (List<?>) a.get(o); if (l == null) continue; if (l.isEmpty()) { if (c != o.getClass() || size(o) == 0) return new ArrayList<Object>(); continue; } Object x = l.get(0); for (Field b : x.getClass().getDeclaredFields()) if (b.getType() == sList) { b.setAccessible(true); f = new Field[]{a, b}; } if (f == null) for (Class<?> y = x.getClass().getSuperclass(); y != null && f == null; y = y.getSuperclass()) for (Field b : y.getDeclaredFields()) if (b.getType() == sList) { b.setAccessible(true); f = new Field[]{a, b}; } } if (f == null) f = new Field[0]; PARTS.put(o.getClass(), f); }
        if (f.length == 0) return null; ArrayList<Object> r = new ArrayList<Object>(); for (Object x : (List<?>) f[0].get(o)) r.add(f[1].get(x)); return r;
    }

    private static final WeakHashMap<Class<?>, Field> BYTES = new WeakHashMap<Class<?>, Field>();
    private static String name(Object it) throws Exception {
        if (it == null) return null; Class<?> k = it.getClass(); Field f = BYTES.get(k); if (f == null && !BYTES.containsKey(k)) { for (Class<?> c = k; c != null && c != Object.class && f == null; c = c.getSuperclass()) for (Field a : c.getDeclaredFields()) if (!Modifier.isStatic(a.getModifiers()) && (a.getType() == byte[].class || a.getType() == List.class)) { f = a; f.setAccessible(true); if (a.getType() == byte[].class) break; } BYTES.put(k, f); } if (f == null) return null; Object o = f.get(it);
        if (o instanceof List) { List<?> l = (List<?>) o; if (l.isEmpty() || l.get(0) == null || l.get(0).getClass() == k) return null; return name(l.get(0)); } if (!(o instanceof byte[])) return null; byte[] b = (byte[]) o; String s = new String(b, 0, Math.min(160, b.length), StandardCharsets.ISO_8859_1); int e = s.indexOf(".eml"); if (e < 0) return null; int a = e; while (a > 0 && (Character.isLetterOrDigit(s.charAt(a - 1)) && s.charAt(a - 1) < 128 || s.charAt(a - 1) == '_' || s.charAt(a - 1) == '-')) a--; return s.substring(a, e);
    }
}
