package io.github.pixelsuite;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

final class ChromeDialBookmarks {
    private ChromeDialBookmarks() {}

    static final String NAME = "Speed Dial";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static WeakReference<Object> sModel = new WeakReference<Object>(null);
    private static boolean sLoaded, sReady, sFailed;
    private static Method mAdd, mDelete, mChildren, mTop, mItem, mCount, mDefault, mParse;
    private static Field fPtr;
    private static Class<?> sIdClass, sGurlClass, sItemClass;
    private static int sFolderFn = -2;
    private static boolean sLooking;
    private static final ThreadLocal<Boolean> RAW = new ThreadLocal<Boolean>();
    private static volatile List<ChromeFolders.Site> sTiles;

    private static ClassLoader sLoader;
    private static boolean sAsked;

    private static void askForBookmarks() {
        if (sAsked || sLoader == null) return;
        sAsked = true;
        try {
            Class<?> profile = sLoader.loadClass("org.chromium.chrome.browser.profiles.Profile");
            Object p = null;
            for (Method m : sLoader.loadClass("org.chromium.chrome.browser.profiles.ProfileManager").getDeclaredMethods())
                if (Modifier.isStatic(m.getModifiers()) && m.getParameterTypes().length == 0 && m.getReturnType() == profile) { m.setAccessible(true); p = m.invoke(null); if (p != null) break; }
            if (p == null) { sAsked = false; return; }
            Class<?> model = sLoader.loadClass("org.chromium.chrome.browser.bookmarks.BookmarkModel");
            for (Method m : model.getDeclaredMethods())
                if (Modifier.isStatic(m.getModifiers()) && m.getReturnType() == model && m.getParameterTypes().length == 1 && m.getParameterTypes()[0] == profile) { m.setAccessible(true); final Object r = m.invoke(null, p); whenLoaded(r); return; }
            Health.problem("Chrome", "speed-dial-bookmarks", "Chrome's bookmarks couldn't be opened for the speed dial");
        } catch (Throwable t) { Health.caught(t); }
    }

    private static void whenLoaded(final Object model) {
        if (model == null) return;
        try {
            Class<?> bridge = sLoader.loadClass("org.chromium.chrome.browser.bookmarks.BookmarkBridge");
            for (Method m : bridge.getDeclaredMethods()) {
                Class<?>[] t = m.getParameterTypes();
                if (Modifier.isStatic(m.getModifiers()) || m.getReturnType() != void.class || t.length != 1 || t[0] != Runnable.class) continue;
                m.setAccessible(true);
                m.invoke(model, new Runnable() { public void run() {
                    sModel = new WeakReference<Object>(model); sLoaded = true; schedule();
                } });
                return;
            }
            Health.problem("Chrome", "speed-dial-bookmarks", "Chrome's bookmarks couldn't be opened for the speed dial");
        } catch (Throwable t) { Health.caught(t); }
    }

    static void install(final ClassLoader l) {
        sLoader = l;
        try {
            Class<?> bridge = l.loadClass("org.chromium.chrome.browser.bookmarks.BookmarkBridge");
            Class<?> model = l.loadClass("org.chromium.chrome.browser.bookmarks.BookmarkModel");
            sIdClass = l.loadClass("org.chromium.components.bookmarks.BookmarkId");
            sItemClass = l.loadClass("org.chromium.components.bookmarks.BookmarkItem");
            sGurlClass = l.loadClass("org.chromium.url.GURL");
            for (Method m : bridge.getDeclaredMethods()) {
                if (Modifier.isStatic(m.getModifiers())) continue;
                Class<?>[] p = m.getParameterTypes();
                Class<?> r = m.getReturnType();
                if (r == sIdClass && p.length == 4 && p[0] == sIdClass && p[1] == int.class && p[2] == String.class && p[3] == sGurlClass) mAdd = m;
                else if (r == void.class && p.length == 1 && p[0] == sIdClass) mDelete = m;
                else if (r == ArrayList.class && p.length == 1 && p[0] == sIdClass) mChildren = m;
                else if (r == ArrayList.class && p.length == 1 && p[0] == int.class) mTop = m;
                else if (r == sItemClass && p.length == 1 && p[0] == sIdClass) mItem = m;
                else if (r == int.class && p.length == 1 && p[0] == sIdClass) mCount = m;
            }
            for (Method m : model.getDeclaredMethods())
                if (!Modifier.isStatic(m.getModifiers()) && m.getReturnType() == sIdClass && m.getParameterTypes().length == 0) mDefault = m;
            for (Method m : sIdClass.getDeclaredMethods())
                if (Modifier.isStatic(m.getModifiers()) && m.getReturnType() == sIdClass && m.getParameterTypes().length == 1 && m.getParameterTypes()[0] == String.class) mParse = m;
            for (Field f : bridge.getDeclaredFields()) if (!Modifier.isStatic(f.getModifiers()) && f.getType() == long.class) fPtr = f;
            for (Method m : new Method[]{mAdd, mDelete, mChildren, mTop, mItem, mCount, mDefault, mParse}) if (m != null) m.setAccessible(true);
            if (fPtr != null) fPtr.setAccessible(true);
            sReady = mAdd != null && mDelete != null && mChildren != null && mItem != null && mDefault != null && fPtr != null;
            if (!sReady) return;
            Xp.hookAllMethods(bridge, "createBookmarkModel", new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) { if (p.getResult() != null) sModel = new WeakReference<Object>(p.getResult()); }
            });
            Xp.hookAllMethods(bridge, "bookmarkModelLoaded", new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) { sModel = new WeakReference<Object>(p.thisObject); sLoaded = true; schedule(); }
            });

            Xp.Callback changed = new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) { if (!sWriting) later(); }
            };
            int watched = 0;
            java.util.HashSet<String> seen = new java.util.HashSet<String>();
            for (Method m : bridge.getDeclaredMethods()) {
                String n = m.getName();
                if (Modifier.isStatic(m.getModifiers()) || !seen.add(n)) continue;
                if (n.startsWith("bookmarkNode") || n.equals("bookmarkAllUserNodesRemoved") || n.equals("bookmarkModelChanged") || n.equals("extensiveBookmarkChangesEnded"))
                    try { watched += Xp.hookAllMethods(bridge, n, changed).size(); } catch (Throwable ignored) { }
            }
            if (watched == 0) Health.problem("Chrome", "speed-dial-sync-watch", "Chrome doesn't say when bookmarks change, so a speed dial change from another phone only shows after Chrome restarts");
            Xp.hookMethod(mChildren, new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    try {
                        if (Boolean.TRUE.equals(RAW.get()) || !(p.getResult() instanceof ArrayList)) return;
                        Object ours = ours(p.thisObject);
                        if (ours == null) return;
                        @SuppressWarnings("unchecked") ArrayList<Object> list = (ArrayList<Object>) p.getResult();
                        Object target = sTarget;
                        if (target == null || p.args[0] == null) return;
                        if (sTopListed && p.args[0].equals(target)) list.remove(ours);
                    } catch (Throwable ignored) { }
                }
            });
            if (mTop != null) Xp.hookMethod(mTop, new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    try {
                        if (Boolean.TRUE.equals(RAW.get()) || !(p.getResult() instanceof ArrayList)) return;
                        Object ours = ours(p.thisObject);
                        if (ours == null) return;
                        Object target = sTarget != null ? sTarget : target(p.thisObject);
                        @SuppressWarnings("unchecked") ArrayList<Object> list = (ArrayList<Object>) p.getResult();
                        if (target == null || !list.contains(target) || list.contains(ours)) return;
                        list.add(ours);
                    } catch (Throwable ignored) { }
                }
            });
            if (mCount != null) Xp.hookMethod(mCount, new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    try {
                        if (Boolean.TRUE.equals(RAW.get()) || !(p.getResult() instanceof Integer)) return;
                        Object ours = ours(p.thisObject);
                        if (ours == null || p.args[0] == null) return;
                        Object target = sTarget;
                        if (target != null && sTopListed && p.args[0].equals(target) && raw(p.thisObject, mChildren, target) instanceof ArrayList && ((ArrayList<?>) raw(p.thisObject, mChildren, target)).contains(ours) && (Integer) p.getResult() > 0) p.setResult((Integer) p.getResult() - 1);
                    } catch (Throwable ignored) { }
                }
            });
        } catch (Throwable t) {
        }
    }

    private static WeakReference<Object> sBridge = new WeakReference<Object>(null);

    private static boolean sAddsWatched;
    private static void watchAdds(Object bridge) {
        if (sAddsWatched || bridge == null) return; sAddsWatched = true;
        try {
            if (Xp.hookAllMethods(Class.forName("J.N", false, bridge.getClass().getClassLoader()), "ZJOO", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { try { if (p.args.length == 4 && p.args[0] instanceof Integer && (Integer) p.args[0] == sAddId && sAddId >= 0 && p.args[3] != null && sGurlClass.isInstance(p.args[3])) added(spec(p.args[3])); } catch (Throwable t) { Health.caught(t); } } }).isEmpty()) throw new NoSuchMethodException("ZJOO");
        } catch (Throwable t) { Health.trace("Chrome", "speed dial: adding a site can't be told apart from one that comes back: " + t); }
    }
    static void tiles(List<ChromeFolders.Site> mine) { tiles(mine, null); }

    static void tiles(List<ChromeFolders.Site> mine, Object bridge) {
        if (bridge != null) sBridge = new WeakReference<Object>(bridge);
        List<ChromeFolders.Site> old = sTiles;
        sTiles = mine;
        watchAdds(bridge);
        try { shown(mine); } catch (Throwable t) { Health.caught(t); }
        if (old == null || !same(old, mine)) schedule();
    }

    private static boolean same(List<ChromeFolders.Site> a, List<ChromeFolders.Site> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) if (!eq(a.get(i).url, b.get(i).url) || !eq(a.get(i).title, b.get(i).title)) return false;
        return true;
    }

    private static boolean eq(String a, String b) { return a == null ? b == null : a.equals(b); }

    private static final Runnable SYNC = new Runnable() { public void run() { try { sync(); } catch (Throwable t) { Health.caught(t); } } };

    static void schedule() {
        if (!sReady || sFailed) return;
        Context c = app();
        if (c != null && prefs(c).getBoolean(guardKey(c), false)) {
            sFailed = true;
            return;
        }
        if (!sLoaded) MAIN.post(new Runnable() { public void run() { askForBookmarks(); } });
        MAIN.removeCallbacks(SYNC);
        MAIN.postDelayed(SYNC, 1200);
    }

    private static volatile boolean sWriting;

    private static void later() {
        if (!sReady || sFailed || !sLoaded) return;
        MAIN.removeCallbacks(SYNC);
        MAIN.postDelayed(SYNC, 3000);
    }

    private static Object raw(Object model, Method m, Object... args) throws Exception {
        Boolean was = RAW.get();
        RAW.set(Boolean.TRUE);
        try { return m.invoke(model, args); } finally { RAW.set(was); }
    }

    private static Object sOurs;

    private static boolean allowed() { return ChromePatron.ok(app()); }

    private static Object ours(Object model) {
        try {
            if (!allowed()) return null;
            if (sOurs != null && raw(model, mItem, sOurs) != null) return sOurs;
            sOurs = null;
            Context c = app();
            String saved = c == null ? null : prefs(c).getString("sd_bookmarks_folder", null);
            if (saved != null && mParse != null) {
                Object id = mParse.invoke(null, saved);
                if (id != null && raw(model, mItem, id) != null) sOurs = id;
            }
        } catch (Throwable ignored) { }
        return sOurs;
    }

    private static volatile Object sTarget, sRoot;
    private static volatile boolean sTopListed;
    private static Method sMobile;
    private static boolean sTargetLooking, sTargetFailed;

    private static Object target(Object model) {
        if (sTarget != null) return sTarget;
        if (sMobile == null) { findTarget(); if (sMobile == null) return null; }
        try {
            Object id = raw(model, sMobile);
            Object item = id == null ? null : raw(model, mItem, id);
            if (item == null) return null;
            String u = url(item);
            if (u != null && u.length() > 0) return null;
            sRoot = parentOf(model, id);
            sTarget = id;
        } catch (Throwable t) { return null; }
        return sTarget;
    }

    private static void findTarget() {
        if (sTargetLooking || sTargetFailed || mAdd == null) return;
        final Context app = app();
        if (app == null) return;
        final String key = "sd_bm_mobile_" + version(app);
        String cached = prefs(app).getString(key, null);
        if (cached != null) { pick(cached); return; }
        sTargetLooking = true;
        new Thread(new Runnable() { public void run() {
            String found = null;
            try {
                java.util.List<java.util.List<String>> all = DexPeek.callsNear(app, "cr_BookmarkUtils");
                String addName = mAdd.getName();
                if (all != null) for (java.util.List<String> calls : all) {
                    boolean clears = false;
                    for (String c : calls) if (c.contains(".clearLastUsedParent()V")) clears = true;
                    if (!clears) continue;
                    String last = null;
                    for (String c : calls) {
                        if (!c.startsWith("Lorg/chromium/chrome/browser/bookmarks/Bookmark")) continue;
                        String name = c.substring(c.indexOf(".") + 1, c.indexOf("("));
                        String sig = c.substring(c.indexOf("("));
                        if (sig.equals("()Lorg/chromium/components/bookmarks/BookmarkId;")) last = name;
                        else if (name.equals(addName) && sig.startsWith("(Lorg/chromium/components/bookmarks/BookmarkId;ILjava/lang/String;Lorg/chromium/url/GURL;)")) { if (last != null) { found = last; break; } }
                    }
                    if (found != null) break;
                }
            } catch (Throwable t) { }
            final String f = found;
            MAIN.post(new Runnable() { public void run() {
                sTargetLooking = false;
                if (f == null) { sTargetFailed = true; return; }
                prefs(app).edit().putString(key, f).apply();
                pick(f);
                schedule();
            }});
        }}, "PixelSuite-speed-dial-target").start();
    }

    private static void pick(String name) {
        try {
            sMobile = method(mAdd.getDeclaringClass(), name);
            if (sMobile == null) sTargetFailed = true;
        } catch (Throwable t) { sTargetFailed = true; }
    }

    private static Method method(Class<?> k, String name) {
        for (Class<?> c = k; c != null && c != Object.class; c = c.getSuperclass())
            for (Method m : c.getDeclaredMethods()) if (m.getName().equals(name) && m.getParameterTypes().length == 0) { m.setAccessible(true); return m; }
        return null;
    }

    private static Object parentOf(Object model, Object id) throws Exception {
        Object item = raw(model, mItem, id);
        if (item == null) return null;
        for (Field f : sItemClass.getDeclaredFields()) {
            if (f.getType() != sIdClass) continue;
            f.setAccessible(true);
            Object v = f.get(item);
            if (v != null && !v.equals(id)) return v;
        }
        return null;
    }

    private static String title(Object item) throws Exception {
        for (Field f : sItemClass.getDeclaredFields()) if (f.getType() == String.class) { f.setAccessible(true); return (String) f.get(item); }
        return null;
    }

    private static String url(Object item) throws Exception {
        for (Field f : sItemClass.getDeclaredFields()) if (f.getType() == sGurlClass) { f.setAccessible(true); return spec(f.get(item)); }
        return null;
    }

    private static String spec(Object gurl) throws Exception {
        if (gurl == null) return null;
        for (Class<?> k = gurl.getClass(); k != null && k != Object.class; k = k.getSuperclass())
            for (Field f : k.getDeclaredFields()) if (f.getType() == String.class && !Modifier.isStatic(f.getModifiers())) { f.setAccessible(true); return (String) f.get(gurl); }
        return null;
    }

    private static Object gurl(String url) throws Exception { return sGurlClass.getConstructor(String.class).newInstance(url); }

    @SuppressWarnings("unchecked")
    private static ArrayList<Object> children(Object model, Object id) throws Exception {
        Object r = raw(model, mChildren, id);
        return r instanceof ArrayList ? (ArrayList<Object>) r : new ArrayList<Object>();
    }

    private static Object addFolder(Object model, Object parent, int index, String name) throws Exception {
        if (sFolderFn < 0) return null;
        long ptr = fPtr.getLong(model);
        if (ptr == 0) return null;
        Method m = Class.forName("J.N", false, model.getClass().getClassLoader()).getDeclaredMethod("OIJOO", int.class, int.class, long.class, Object.class, Object.class);
        m.setAccessible(true);
        Context c = app();
        if (c != null) prefs(c).edit().putBoolean(guardKey(c), true).commit();
        Object id = m.invoke(null, sFolderFn, index, ptr, parent, name);
        if (c != null) prefs(c).edit().remove(guardKey(c)).commit();
        return id;
    }

    private static String guardKey(Context c) { return "sd_bm_adding_" + version(c); }

    private static void findFolderCall(final Context app) {
        if (sFolderFn >= 0 || sLooking) return;
        String key = "sd_bm_folder_fn_" + version(app);
        int cached = prefs(app).getInt(key, -2);
        if (cached >= 0) { sFolderFn = cached; return; }
        if (cached == -1) { sFolderFn = -1; sFailed = true; return; }
        sLooking = true;
        final String k = key;
        new Thread(new Runnable() { public void run() {
            int id = -1;
            try { id = DexPeek.constBeforeCallNear(app, "cr_BookmarkUtils", "LJ/N;", "OIJOO", "(IIJLjava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"); }
            catch (Throwable t) { }
            final int found = id;
            MAIN.post(new Runnable() { public void run() {
                sLooking = false;
                sFolderFn = found;
                prefs(app).edit().putInt(k, found).apply();
                if (found < 0) sFailed = true; else schedule();
            }});
        }}, "PixelSuite-speed-dial-bookmarks").start();
    }

    private static final class Node {
        final String title, url;
        final List<ChromeFolders.Site> sites;
        Node(String title, String url, List<ChromeFolders.Site> sites) { this.title = title; this.url = url; this.sites = sites; }
    }

    private static List<Node> wanted(Context c, List<ChromeFolders.Site> tiles) {
        List<ChromeFolders.Folder> folders = new ArrayList<ChromeFolders.Folder>(ChromeFolders.folders(c));
        java.util.Collections.sort(folders, new java.util.Comparator<ChromeFolders.Folder>() {
            public int compare(ChromeFolders.Folder a, ChromeFolders.Folder b) { return Integer.compare(a.pos, b.pos); }
        });
        List<Node> out = new ArrayList<Node>();
        int n = tiles.size() + folders.size(), ti = 0, fi = 0;
        for (int i = 0; i < n; i++) {
            if (fi < folders.size() && (folders.get(fi).pos <= i || ti >= tiles.size())) { ChromeFolders.Folder f = folders.get(fi++); if (f.single && !f.sites.isEmpty()) out.add(new Node(f.sites.get(0).title, f.sites.get(0).url, null)); else out.add(new Node(f.name, null, new ArrayList<ChromeFolders.Site>(f.sites))); }
            else { ChromeFolders.Site s = tiles.get(ti++); out.add(new Node(s.title, s.url, null)); }
        }
        return out;
    }

    private static String describe(List<Node> nodes) {
        StringBuilder b = new StringBuilder();
        for (Node n : nodes) {
            if (n.sites == null) b.append("B|").append(n.title).append('|').append(n.url).append('\n');
            else {
                b.append("F|").append(n.title).append('\n');
                for (ChromeFolders.Site s : n.sites) b.append(" B|").append(s.title).append('|').append(s.url).append('\n');
            }
        }
        return b.toString();
    }

    private static String describeExisting(Object model, Object folder) throws Exception {
        StringBuilder b = new StringBuilder();
        for (Object id : children(model, folder)) {
            Object item = raw(model, mItem, id);
            if (item == null) continue;
            String u = url(item);
            if (u != null && u.length() > 0) b.append("B|").append(title(item)).append('|').append(u).append('\n');
            else {
                b.append("F|").append(title(item)).append('\n');
                for (Object cid : children(model, id)) {
                    Object ci = raw(model, mItem, cid);
                    if (ci != null) b.append(" B|").append(title(ci)).append('|').append(url(ci)).append('\n');
                }
            }
        }
        return b.toString();
    }

    private static final String LAST = "sd_sync_last";
    private static int sAddId = -2, sDelId = -2, sMoveId = -2;
    private static boolean sIdsLooking;

    private static void findLinkCalls(final Context app) {
        if (sAddId != -2 || sIdsLooking) return;
        final String key = "sd_links2_" + version(app);
        String cached = prefs(app).getString(key, null);
        if (cached != null) {
            try { String[] v = cached.split(","); sAddId = Integer.parseInt(v[0]); sDelId = Integer.parseInt(v[1]); sMoveId = Integer.parseInt(v[2]); return; } catch (Throwable ignored) { }
        }
        sIdsLooking = true;
        new Thread(new Runnable() { public void run() {
            int a = -1, d = -1, m = -1;
            String tile = "(ILorg/chromium/chrome/browser/suggestions/SiteSuggestion;Lorg/chromium/chrome/browser/suggestions/SiteSuggestion;)V";
            String adds = "(Ljava/lang/String;Lorg/chromium/url/GURL;Ljava/lang/Integer;)Z";
            try {

                int[] v = DexPeek.constsInClassesDeclaring(app, new String[][] {
                        { adds, "LJ/N;", "ZJOO", "(IJLjava/lang/Object;Ljava/lang/Object;)Z" },
                        { adds, "LJ/N;", "ZJO", "(IJLjava/lang/Object;)Z" },
                        { adds, "LJ/N;", "ZIJO", "(IIJLjava/lang/Object;)Z" },
                        { tile, "LJ/N;", "ZJO", "(IJLjava/lang/Object;)Z" },
                        { tile, "LJ/N;", "ZIJO", "(IIJLjava/lang/Object;)Z" } });
                a = v[0]; d = v[1] >= 0 ? v[1] : v[3]; m = v[2] >= 0 ? v[2] : v[4];
            } catch (Throwable t) { Health.caught(t); }
            final int fa = a, fd = d, fm = m;
            MAIN.post(new Runnable() { public void run() {
                sIdsLooking = false;
                sAddId = fa; sDelId = fd; sMoveId = fm;
                prefs(app).edit().putString(key, fa + "," + fd + "," + fm).apply();
                if (fa < 0 || fd < 0 || fm < 0) Health.problem("Chrome", "speed-dial-sync-calls", "Chrome's speed dial calls weren't found, so speed dials from your other phones can't be applied");
                schedule();
            }});
        }}, "PixelSuite-speed-dial-sync").start();
    }

    private static long bridgePtr() { return pointerOf(sBridge.get()); }

    static long pointerOf(Object b) {
        if (b == null) return 0;
        try {
            for (Class<?> k = b.getClass(); k != null && k != Object.class; k = k.getSuperclass())
                for (Field f : k.getDeclaredFields()) if (f.getType() == long.class && !Modifier.isStatic(f.getModifiers())) { f.setAccessible(true); return f.getLong(b); }
            for (Class<?> k = b.getClass(); k != null && k != Object.class; k = k.getSuperclass())
                for (Field f : k.getDeclaredFields()) {
                    if (Modifier.isStatic(f.getModifiers()) || !f.getType().getName().startsWith("org.jni_zero.")) continue;
                    f.setAccessible(true);
                    Object holder = f.get(b);
                    if (holder == null) continue;
                    for (Class<?> h = holder.getClass(); h != null && h != Object.class; h = h.getSuperclass())
                        for (Method m : h.getDeclaredMethods())
                            if (!Modifier.isStatic(m.getModifiers()) && m.getReturnType() == long.class && m.getParameterTypes().length == 0) { m.setAccessible(true); return (Long) m.invoke(holder); }
                    for (Class<?> h = holder.getClass(); h != null && h != Object.class; h = h.getSuperclass())
                        for (Field g : h.getDeclaredFields()) if (g.getType() == long.class && !Modifier.isStatic(g.getModifiers())) { g.setAccessible(true); return g.getLong(holder); }
                }
        } catch (Throwable ignored) { }
        return 0;
    }

    static int deleteId() {
        Context c = app();
        if (c != null) findLinkCalls(c);
        return sDelId;
    }

    private static Object nat(String name, Class<?>[] types, Object... args) throws Exception {
        Object b = sBridge.get();
        Method m = Class.forName("J.N", false, b.getClass().getClassLoader()).getDeclaredMethod(name, types);
        m.setAccessible(true);
        return m.invoke(null, args);
    }

    private static boolean isDial(Object model, Object id) throws Exception {
        Object item = raw(model, mItem, id);
        if (item == null) return false;
        String u = url(item);
        return (u == null || u.length() == 0) && NAME.equals(title(item));
    }

    private static String[] split(String line) {
        int a = line.indexOf('|'), b = line.lastIndexOf('|');
        if (a < 0) return null;
        if (b <= a) return new String[] { line.substring(a + 1), "" };
        return new String[] { line.substring(a + 1, b), line.substring(b + 1) };
    }

    private static boolean apply(Context c, String text) throws Exception {
        long ptr = bridgePtr();
        List<ChromeFolders.Site> now = sTiles;
        if (ptr == 0 || now == null || sAddId < 0 || sDelId < 0 || sMoveId < 0) return false;
        List<ChromeFolders.Site> links = new ArrayList<ChromeFolders.Site>();
        List<ChromeFolders.Folder> folders = new ArrayList<ChromeFolders.Folder>();
        ChromeFolders.Folder open = null;
        int index = 0;
        for (String line : text.split("\n")) {
            if (line.isEmpty()) continue;
            if (line.startsWith(" B|") && open != null) {
                String[] v = split(line.substring(1));
                if (v != null && v[1].length() > 0) open.sites.add(new ChromeFolders.Site(v[0], v[1]));
            } else if (line.startsWith("F|")) {
                open = new ChromeFolders.Folder();
                open.id = folders.size() + 1;
                open.pos = index++;
                open.name = line.substring(2).isEmpty() ? "Folder" : line.substring(2);
                folders.add(open);
            } else if (line.startsWith("B|")) {
                open = null;
                String[] v = split(line);
                if (v != null && v[1].length() > 0) { links.add(new ChromeFolders.Site(v[0], v[1])); index++; }
            }
        }
        Class<?>[] add = { int.class, long.class, Object.class, Object.class };
        Class<?>[] del = { int.class, long.class, Object.class };
        Class<?>[] move = { int.class, int.class, long.class, Object.class };
        java.util.HashMap<String, String> have = new java.util.HashMap<String, String>();
        for (ChromeFolders.Site s : now) have.put(s.url, s.title);
        java.util.HashSet<String> want = new java.util.HashSet<String>();
        for (ChromeFolders.Site s : links) want.add(s.url);
        for (ChromeFolders.Site s : links) {
            String t = have.get(s.url);
            if (t != null && eq(t, s.title)) continue;
            if (t != null) nat("ZJO", del, sDelId, ptr, gurl(s.url));
            nat("ZJOO", add, sAddId, ptr, s.title == null ? "" : s.title, gurl(s.url));
        }
        for (ChromeFolders.Site s : now) if (!want.contains(s.url)) nat("ZJO", del, sDelId, ptr, gurl(s.url));
        for (int i = 0; i < links.size(); i++) nat("ZIJO", move, sMoveId, i, ptr, gurl(links.get(i).url));
        List<ChromeFolders.Folder> mine = ChromeFolders.folders(c);
        synchronized (ChromeFolders.class) { mine.clear(); mine.addAll(folders); }
        ChromeFolders.save(c);
        return true;
    }

    private static final String BASE = "sd_sync_base", ASKED = "sd_sync_asked", GONE = "sd_sync_gone"; private static final long REMEMBER = 3L * 24 * 60 * 60 * 1000;
    private static String sTriedText; private static int sTried; private static String sDoubt; private static long sDoubtAt;

    private static java.util.LinkedHashMap<String, Long> gone(Context c) {
        java.util.LinkedHashMap<String, Long> m = new java.util.LinkedHashMap<String, Long>(); String v = prefs(c).getString(GONE, ""); long now = System.currentTimeMillis();
        for (String line : v.split("\n")) { int cut = line.indexOf('\t'); if (cut < 1) continue; try { long at = Long.parseLong(line.substring(0, cut)); if (now - at < REMEMBER) m.put(line.substring(cut + 1), at); } catch (Throwable odd) { continue; } }
        return m;
    }
    private static String text(java.util.Map<String, Long> gone) { StringBuilder b = new StringBuilder(); for (java.util.Map.Entry<String, Long> e : gone.entrySet()) b.append(e.getValue()).append('\t').append(e.getKey()).append('\n'); return b.toString(); }

    private static java.util.Set<String> back(java.util.Map<String, Long> gone) { java.util.HashSet<String> s = new java.util.HashSet<String>(); long now = System.currentTimeMillis(); for (java.util.Map.Entry<String, Long> e : gone.entrySet()) if (now - e.getValue() > 20000) s.add(e.getKey()); return s; }

    static void added(String url) {
        Context c = app(); if (c == null || url == null || sWriting || sApplying) return; java.util.LinkedHashMap<String, Long> gone = gone(c); boolean any = false; for (java.util.Iterator<String> i = gone.keySet().iterator(); i.hasNext(); ) if (i.next().endsWith("|" + url)) { i.remove(); any = true; } if (any) prefs(c).edit().putString(GONE, text(gone)).apply();
    }
    private static volatile boolean sApplying;

    private static void shown(List<ChromeFolders.Site> tiles) {
        Context c = app(); if (c == null) return; String asked = prefs(c).getString(ASKED, null), base = prefs(c).getString(BASE, null); if (asked == null || base == null) return;
        List<DialMerge.Item> here = DialMerge.read(describe(wanted(c, tiles))); prefs(c).edit().putString(BASE, DialMerge.write(DialMerge.settled(DialMerge.read(base), here, DialMerge.read(asked)))).apply();
    }

    private static void sync() throws Exception {
        Object model = sModel.get();
        Context c = app();
        List<ChromeFolders.Site> tiles = sTiles;
        if (model == null || c == null || !sLoaded || tiles == null) return;
        if (!ChromeLayout.enabled(c) || !allowed()) return;
        findFolderCall(c);
        findLinkCalls(c);
        if (sFolderFn < 0) return;
        Object parent = target(model);
        if (parent == null) { if (sTargetFailed) sFailed = true; return; }

        List<Object> dials = new ArrayList<Object>();
        for (Object id : children(model, parent)) if (isDial(model, id)) dials.add(id);
        Object folder = dials.isEmpty() ? null : dials.get(0);
        java.util.ArrayList<DialMerge.Item> there = new java.util.ArrayList<DialMerge.Item>();
        for (Object d : dials) { java.util.Set<String> have = DialMerge.map(there).keySet(); for (DialMerge.Item i : DialMerge.read(describeExisting(model, d))) if (!have.contains(i.key())) there.add(i); }
        java.util.ArrayList<DialMerge.Item> here = DialMerge.read(describe(wanted(c, tiles)));
        String was = prefs(c).getString(BASE, null), asked = prefs(c).getString(ASKED, null);

        List<DialMerge.Item> agreed = folder == null ? new java.util.ArrayList<DialMerge.Item>() : was == null ? there.isEmpty() ? new java.util.ArrayList<DialMerge.Item>() : here : DialMerge.settled(DialMerge.read(was), here, asked == null ? null : DialMerge.read(asked));
        java.util.Set<String> then = DialMerge.places(agreed), now = DialMerge.places(here), far = DialMerge.places(there);
        java.util.LinkedHashMap<String, Long> gone = gone(c);
        if (was != null) {
            int lost = 0, away = 0; for (String p : then) { if (!now.contains(p)) lost++; if (!far.contains(p)) away++; } lost = Math.max(lost, away);

            if (lost >= 3 && lost * 2 >= then.size()) { String text = DialMerge.write(here) + "\n" + DialMerge.write(there); if (!text.equals(sDoubt)) { sDoubt = text; sDoubtAt = System.currentTimeMillis(); } if (System.currentTimeMillis() - sDoubtAt < 15000) { MAIN.removeCallbacks(SYNC); MAIN.postDelayed(SYNC, 16000); return; } } else sDoubt = null;
            long at = System.currentTimeMillis(); for (String p : then) if (!now.contains(p) || !far.contains(p)) { gone.remove(p); gone.put(p, at); } for (String p : far) if (!then.contains(p)) gone.remove(p);
        }
        List<DialMerge.Item> want = DialMerge.merge(agreed, here, there, back(gone));
        if (folder == null) { if (want.isEmpty()) return; folder = addFolder(model, parent, children(model, parent).size(), NAME); if (folder == null) return; }
        sOurs = folder;
        String all = DialMerge.write(want);
        String held = describeExisting(model, folder), tidy = DialMerge.write(DialMerge.read(held)); if (dials.size() > 1 || !all.equals(tidy) || held.length() - held.replace("\n", "").length() != tidy.length() - tidy.replace("\n", "").length()) {
            sWriting = true;
            try { put(model, folder, want); for (int i = 1; i < dials.size(); i++) raw(model, mDelete, dials.get(i)); } finally { sWriting = false; }
            if (!all.equals(DialMerge.write(DialMerge.read(describeExisting(model, folder))))) Health.problem("Chrome", "speed-dial-sync-write", "The shared speed dial folder doesn't match this phone's speed dial after writing it");
            else { Health.solved("Chrome", "speed-dial-sync-write"); }
        }
        String mine = DialMerge.write(here); boolean differs = !all.equals(mine);
        prefs(c).edit().putString(BASE, mine).putString(ASKED, differs ? all : null).putString(GONE, text(gone)).putString("sd_bookmarks_folder", folder.toString()).remove(LAST).apply();
        Health.placed();
        if (!differs) { if (sTried >= 3) Health.solved("Chrome", "speed-dial-sync-apply"); sTriedText = null; sTried = 0; return; }
        if (sAddId == -2) return;
        String same = all + "\n" + mine; if (same.equals(sTriedText)) { if (++sTried == 3) Health.problem("Chrome", "speed-dial-sync-apply", "The speed dial from your other phone didn't fully apply"); if (sTried >= 3) return; } else { sTriedText = same; sTried = 0; }
        sApplying = true; try { apply(c, all); } finally { sApplying = false; }

        MAIN.removeCallbacks(SYNC); MAIN.postDelayed(SYNC, 4000);
    }

    private static void put(Object model, Object folder, List<DialMerge.Item> want) throws Exception {
        java.util.HashMap<String, Integer> place = new java.util.HashMap<String, Integer>(); for (int i = 0; i < want.size(); i++) place.put(want.get(i).key(), i);
        List<Object> ids = children(model, folder); int[] at = new int[ids.size()]; java.util.HashSet<String> met = new java.util.HashSet<String>();
        for (int n = 0; n < at.length; n++) { Object item = raw(model, mItem, ids.get(n)); at[n] = -1; if (item == null) continue; String u = url(item), t = title(item) == null ? "" : title(item); boolean link = u != null && u.length() > 0; String key = link ? "B" + u : "F" + t; Integer to = place.get(key); if (to != null && met.add(key) && (!link || want.get(to).title.equals(t))) at[n] = to; }
        boolean[] stay = DialMerge.stay(at); Object[] there = new Object[want.size()]; for (int n = 0; n < at.length; n++) if (stay[n]) there[at[n]] = ids.get(n); else raw(model, mDelete, ids.get(n));
        for (int i = 0; i < want.size(); i++) {
            DialMerge.Item w = want.get(i); if (w.inside == null) { if (there[i] == null) raw(model, mAdd, folder, i, w.title, gurl(w.url)); continue; }
            Object sub = there[i] != null ? there[i] : addFolder(model, folder, i, w.title.isEmpty() ? "Folder" : w.title); if (sub != null) put(model, sub, w.inside);
        }
    }

    private static SharedPreferences prefs(Context c) { return c.getApplicationContext().getSharedPreferences("pixelsuite_chrome_ui", Context.MODE_PRIVATE); }

    private static Context app() {
        try { return (Context) Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null); } catch (Throwable t) { return null; }
    }

    private static int version(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode; } catch (Throwable t) { return 0; }
    }
}
