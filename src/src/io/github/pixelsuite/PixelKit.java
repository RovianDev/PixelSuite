package io.github.pixelsuite;

import android.content.Context;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;

import java.io.File;
import java.io.RandomAccessFile;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

final class PixelKit {
    private PixelKit() {}
    private static final String TAG = "PixelKit";
    static final String PREFIX = "pixelsuite_x_", HEALTH = "kit_";
    static final String SYSTEM = "android", UI = "com.android.systemui";
    private static final Map<String, ClassLoader> sLoaders = new ConcurrentHashMap<String, ClassLoader>();
    static final int TOGGLE = 0, CHOICE = 1, APPS = 2, SLIDE = 3;

    interface Install { void run(Kit k) throws Throwable; }
    interface Call { void run(Xp.Param p) throws Throwable; }

    static final class Option {
        final String key, page, section, icon, title, summary, words, process;
        final Install install;
        int kind = TOGGLE;
        String[] labels, values; String fallback = "0", saved = "";
        volatile java.util.Set<String> apps = java.util.Collections.emptySet();
        Runnable changed;
        Option(String key, String page, String section, String icon, String title, String summary, String words, String process, Install install) {
            this.key = key; this.page = page; this.section = section; this.icon = icon; this.title = title;
            this.summary = summary; this.words = words; this.process = process; this.install = install;
        }
        Option choose(String fallback, String[] labels, String[] values) { kind = CHOICE; this.fallback = fallback; this.labels = labels; this.values = values; return this; }

        Option slide(String first, String low, String high) { kind = SLIDE; fallback = first; labels = new String[]{low, high}; values = new String[]{"1", "100"}; return this; }

        boolean flipped; Option flip() { flipped = true; labels = new String[]{labels[1], labels[0]}; return this; } int shown(int saved) { return flipped ? 101 - saved : saved; }
        Option apps(String saved) { kind = APPS; fallback = ""; this.saved = saved; return this; }
        Option changed(Runnable r) { changed = r; return this; }

        String note; Option note(String text) { note = text; return this; }
        String under, stock; boolean color, inline, always;

        Option always() { always = true; fallback = "1"; return this; }
        Option under(String parent) { under = PREFIX + parent; return this; }
        Option on(String first) { fallback = first; return this; }
        Option stock(String value) { stock = value; return this; }
        Option color() { return color(ColorNames.LABELS, ColorNames.VALUES, ColorNames.COLORS); }
        Option color(String[] labels, String[] values, int[] colors) { kind = CHOICE; color = true; fallback = "0"; this.labels = labels; this.values = values; this.colors = colors; return this; }
        int[] colors;
        String label(String value) {
            if (kind == SLIDE) try { return shown(Integer.parseInt(value == null ? fallback : value)) + "%"; } catch (NumberFormatException odd) { return value + "%"; }
            if (color && value != null && value.startsWith("#")) return value.toUpperCase(java.util.Locale.US);
            int i = java.util.Arrays.asList(values).indexOf(value == null ? fallback : value); if (i < 0) i = Math.max(0, java.util.Arrays.asList(values).indexOf(fallback)); return named(i);
        }
        String named(int i) { String t = labels[i]; return values[i].equals(stock == null ? fallback : stock) ? usual(t) : t; }
        volatile int value; volatile boolean installed, broken;
        boolean on() { return !broken && !sPaused && value != 0; }
    }

    private static volatile Map<String, Option> sOptions;
    static synchronized Map<String, Option> options() {
        if (sOptions == null) {
            LinkedHashMap<String, Option> all = new LinkedHashMap<String, Option>();
            LinkedHashMap<String, java.util.ArrayList<Option>> groups = new LinkedHashMap<String, java.util.ArrayList<Option>>();
            for (Option o : PixelKitList.all()) { java.util.ArrayList<Option> g = groups.get(o.page + "/" + o.section); if (g == null) groups.put(o.page + "/" + o.section, g = new java.util.ArrayList<Option>()); g.add(o); }
            for (java.util.ArrayList<Option> g : groups.values()) for (Option o : g) if (all.put(o.key, o) != null) throw new IllegalStateException("twice: " + o.key);
            sOptions = all;
        }
        return sOptions;
    }
    static String usual(String name) { return name + " (Default)"; }
    static boolean owns(String key) { return key != null && key.startsWith(PREFIX); }
    static Option get(String key) { return options().get(key); }
    static boolean choice(String key) { Option o = owns(key) ? get(key) : null; return o != null && o.kind == CHOICE; }
    static String icon(String key) { Option o = get(key); return o == null ? "ic_ps_miscellaneous" : o.icon; }
    static String healthTitle(String cls) { Option o = get(PREFIX + cls.substring(HEALTH.length())); return o == null ? cls : o.key.startsWith(PREFIX + "icon_") ? "Hide icon: " + o.title : o.title; }
    static String health(Option o) { return HEALTH + o.key.substring(PREFIX.length()); }

    static volatile boolean sPaused;
    static volatile Context sContext;
    private static volatile boolean sStarted;
    static final ThreadLocal<String> sNow = new ThreadLocal<String>();

    static void installSystem(final ClassLoader cl) {
        final Handler main = new Handler(Looper.getMainLooper());
        PixelSteps.early(cl);
        try {
            Class<?> c = Xp.findClass("com.android.server.SystemServiceManager", cl);
            Xp.hookAllMethods(c, "startBootPhase", new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    if (sStarted) return;
                    Object phase = p.args.length == 0 ? null : p.args[p.args.length - 1];
                    if (phase instanceof Integer && (Integer) phase >= 500) start(Health.app(), SYSTEM, cl);
                }
            });
        } catch (Throwable t) { Health.problem("PixelKit", "Start", String.valueOf(t)); }
        main.postDelayed(new Runnable() { @Override public void run() { if (!sStarted) start(Health.app(), SYSTEM, cl); } }, 4000);
    }

    static void installApp(final String process, final ClassLoader cl) {
        if (!java.util.Arrays.asList(PixelKitList.PROCESSES).contains(process)) return;
        if (UI.equals(process)) PixelBubbles.early(cl);
        Xp.hookAllMethods(android.app.Instrumentation.class, "callApplicationOnCreate", new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) {
                if (!sStarted && p.args.length > 0 && p.args[0] instanceof Context && process.split(":")[0].equals(((Context) p.args[0]).getPackageName())) start((Context) p.args[0], process, cl);
            }
        });
    }

    private static int all(Context c, String process) {
        int on = 0;
        for (Option o : options().values()) if (o.process.equals(process)) o.value = read(c, o);
        for (Option o : options().values()) if (o.process.equals(process)) { apply(o, sLoaders.get(process)); if (o.on()) on++; }
        return on;
    }

    private static synchronized void only(String process) {
        LinkedHashMap<String, Option> mine = new LinkedHashMap<String, Option>();
        for (Option o : options().values()) if (o.process.equals(process)) mine.put(o.key, o);
        sOptions = mine;
    }

    private static synchronized void start(final Context c, final String process, final ClassLoader cl) {
        if (sStarted || c == null) return;
        sStarted = true;
        sContext = c; sMember = PatronGate.ok(c);
        only(process);
        guard(c, process);
        sLoaders.put(process, cl);
        all(c, process);
        PixelKitList.started(process, cl);
        if (UI.equals(process)) { OwnWall.serve(c); FeedBar.serve(c); }
        final Handler main = new Handler(Looper.getMainLooper()); final int[] looks = {0};
        final Runnable member = new Runnable() { @Override public void run() {
            main.removeCallbacks(this); boolean was = sMember; sMember = PatronGate.ok(c); if (was != sMember) Health.trace("PixelKit", "membership " + sMember);
            for (Option o : options().values()) if (PatronKeep.owns(o.key)) live(c, o);
            main.postDelayed(this, looks[0]++ == 0 ? 30000 : 1800000);
        } };
        boolean paid = SYSTEM.equals(process); for (Option o : options().values()) paid |= PatronKeep.owns(o.key);
        final boolean watched = paid; if (paid) main.postDelayed(member, 30000);
        try {
            c.getContentResolver().registerContentObserver(Uri.parse("content://settings/secure"), true, new ContentObserver(main) {
                @Override public void onChange(boolean self, Uri uri) {
                    String key = uri == null ? null : uri.getLastPathSegment();
                    if (watched && PatronGate.KEY.equals(key)) { main.removeCallbacks(member); main.postDelayed(member, 3500); return; }
                    if (!owns(key)) return;
                    Option o = get(key); if (o != null) live(c, o);
                }
            });
        } catch (Throwable t) { Health.problem("PixelKit", "Live", "Changes need a restart: " + t); }
    }
    static volatile boolean sMember;
    private static void live(Context c, Option o) {
        ClassLoader from = sLoaders.get(o.process);
        if (from == null) return;
        int was = o.value; o.value = read(c, o);
        if (was == o.value) return;
        if (o.value != 0 && o.broken) o.broken = false;
        apply(o, from);
        if (o.changed != null) try { o.changed.run(); } catch (Throwable t) { Health.problem(health(o), "Live", String.valueOf(t)); }
    }

    static String part() { try { return String.valueOf(android.app.Application.class.getMethod("getProcessName").invoke(null)); } catch (Throwable t) { return ""; } }
    private static int read(Context c, Option o) {
        if (o.always) return 1;
        if (PatronKeep.owns(o.key) && !PatronGate.ok(c)) { if (o.kind == APPS) o.apps = java.util.Collections.emptySet(); return 0; }
        try {
            String v = Settings.Secure.getString(c.getContentResolver(), o.key);
            if (o.kind == APPS) {
                java.util.HashSet<String> all = new java.util.HashSet<String>(); if (v != null) for (String a : v.split(",")) if (!a.trim().isEmpty() && !"null".equals(a)) all.add(a.trim());
                o.apps = all; return all.isEmpty() ? 0 : all.hashCode() | 1;
            }
            v = v == null || v.isEmpty() || "null".equals(v) ? o.fallback : v.trim(); if (v.startsWith("#")) return ColorNames.parse(v);
            return Integer.parseInt(v);
        } catch (Throwable t) { return 0; }
    }
    static ClassLoader loader() { return sLoaders.get(sContext != null && SYSTEM.equals(sContext.getPackageName()) ? SYSTEM : UI); }
    static java.util.Set<String> apps(String key) { Option o = get(key); return o == null || !o.on() ? java.util.Collections.<String>emptySet() : o.apps; }
    static int value(String key) { Option o = get(key); return o == null || o.broken || sPaused ? 0 : o.value; }

    private static void apply(Option o, ClassLoader cl) {
        if (o.installed || sPaused) return;
        boolean place = o.value != 0;
        String before = sNow.get(); sNow.set(health(o));
        try {
            Kit k = new Kit(o, cl, place);
            o.install.run(k);
            if (place) o.installed = true; else Health.placed();
        } catch (Throwable t) {
            if (place) { o.installed = true; Health.problem(health(o), "Target", "This part of Android changed: " + t.getMessage()); }
            else Health.miss(null, t.getMessage() == null ? t.toString() : t.getMessage());
        } finally { sNow.set(before); }
    }

    private static void crashes(Context c, String process) {
        try {
            Object am = c.getSystemService(Context.ACTIVITY_SERVICE);
            java.util.List<?> exits = (java.util.List<?>) am.getClass().getMethod("getHistoricalProcessExitReasons", String.class, int.class, int.class).invoke(am, null, 0, 12);
            String me = (String) android.app.Application.class.getMethod("getProcessName").invoke(null);
            int bad = 0; long now = System.currentTimeMillis();
            for (Object x : exits) {
                if (!me.equals(x.getClass().getMethod("getProcessName").invoke(x))) continue;
                int why = (Integer) x.getClass().getMethod("getReason").invoke(x);
                if ((why != 4 && why != 5 && why != 6) || now - (Long) x.getClass().getMethod("getTimestamp").invoke(x) > 600000) break;
                if (++bad == 3) break;
            }
            if (bad >= 3) {
                sPaused = true;
                Health.problem("PixelKit", "Paused", me + " crashed 3 times in a row, so Pixel Suite's options in it are paused until it runs again without crashing for 10 minutes");
            }
        } catch (Throwable t) { Log.w(TAG, "guard: " + t); }
    }

    private static void guard(Context c, String process) {
        if (!SYSTEM.equals(process)) { crashes(c, process); return; }
        try {
            final File f = new File(SYSTEM.equals(process) ? new File("/data/system") : c.createDeviceProtectedStorageContext().getFilesDir(), "pixelkit-starts");
            String boot = bootId();
            int bad = 0;
            if (f.exists()) {
                RandomAccessFile r = new RandomAccessFile(f, "r"); String was = r.readLine(); r.close();
                String[] p = was == null ? new String[0] : was.split(" ");
                if (p.length == 2 && (SYSTEM.equals(process) || p[0].equals(boot))) bad = Integer.parseInt(p[1]);
            }
            write(f, boot + " " + (bad + 1));
            if (bad >= 3) {
                sPaused = true;
                Health.problem("PixelKit", "Paused", process + " stopped 3 times right after starting, so Pixel Suite's options in it are paused until the phone restarts");
            }
            final String clean = boot + " 0";
            new Handler(Looper.getMainLooper()).postDelayed(new Runnable() { @Override public void run() { if (!sPaused || SYSTEM.equals(sContext.getPackageName())) write(f, clean); } }, 60000);
        } catch (Throwable t) { Log.w(TAG, "guard: " + t); }
    }
    private static void write(File f, String s) {
        try { RandomAccessFile w = new RandomAccessFile(f, "rw"); w.setLength(0); w.write((s + "\n").getBytes()); w.close(); } catch (Throwable t) { Log.w(TAG, "guard write: " + t); }
    }
    private static String bootId() {
        try { RandomAccessFile r = new RandomAccessFile("/proc/sys/kernel/random/boot_id", "r"); String s = r.readLine(); r.close(); return s.trim(); } catch (Throwable t) { return "?"; }
    }

    static final class Hook extends Xp.Callback {
        final Option option; final Call before, after; private int mFails;
        Hook(Option o, Call before, Call after) { option = o; this.before = before; this.after = after; }
        @Override protected void beforeHookedMethod(Xp.Param p) { if (before != null && option.on()) call(before, p); }
        @Override protected void afterHookedMethod(Xp.Param p) { if (after != null && option.on()) call(after, p); }
        private void call(Call c, Xp.Param p) {
            String was = sNow.get(); sNow.set(health(option));
            try { c.run(p); }
            catch (Throwable t) {
                if (++mFails >= 5) option.broken = true;
                Health.problem(health(option), p.method == null ? "Run" : p.method.getName(), t + (option.broken ? " (switched off until the next restart)" : ""));
            } finally { sNow.set(was); }
        }
    }

    static final class Kit {
        final Option option; final ClassLoader cl; final boolean place;
        Kit(Option o, ClassLoader cl, boolean place) { option = o; this.cl = cl; this.place = place; }

        Class<?> cls(String names) {
            for (String n : names.split("\\|")) try { return Class.forName(n, false, cl); } catch (Throwable ignored) { }
            throw new IllegalStateException(names.replace("|", " or ") + " not found");
        }
        ArrayList<Method> methods(Class<?> c, String names, int args) {
            ArrayList<Method> found = new ArrayList<Method>();
            for (String n : names.split("\\|")) {
                for (Method m : c.getDeclaredMethods())
                    if (m.getName().equals(n) && (args < 0 || m.getParameterTypes().length == args) && !java.lang.reflect.Modifier.isAbstract(m.getModifiers())) found.add(m);
                if (!found.isEmpty()) return found;
            }
            throw new IllegalStateException(c.getName() + "#" + names.replace("|", " or ") + " not found");
        }
        void before(String cls, String method, int args, Call c) { hook(cls, method, args, c, null); }
        void after(String cls, String method, int args, Call c) { hook(cls, method, args, null, c); }
        void returns(String cls, String method, int args, final Object value) { hook(cls, method, args, new Call() { @Override public void run(Xp.Param p) { p.setResult(value); } }, null); }
        void skip(String cls, String method, int args) { returns(cls, method, args, null); }
        void hook(String cls, String method, int args, Call before, Call after) {
            for (Method m : methods(cls(cls), method, args)) if (place && Xp.hookMethod(m, new Hook(option, before, after)) == null) throw new IllegalStateException(m.getName() + " can't be hooked");
        }
        void on(Method m, Call before, Call after) { if (place && Xp.hookMethod(m, new Hook(option, before, after)) == null) throw new IllegalStateException(m.getName() + " can't be hooked"); }
        void open(String cls, String method) { for (Method m : methods(cls(cls), method, -1)) if (place) Xp.deoptimize(m); }
        void field(String cls, String name) {
            for (Class<?> c = cls(cls); c != null; c = c.getSuperclass()) for (Field f : c.getDeclaredFields()) if (f.getName().equals(name)) return;
            throw new IllegalStateException(cls + "." + name + " not found");
        }
    }

    static String command(String key, String value) { return "settings put secure " + key + " " + value; }
    static long now() { return SystemClock.uptimeMillis(); }
}
