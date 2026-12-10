package io.github.pixelsuite;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;

import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.WeakHashMap;

final class PixelCamera113 {
    static final String VERSION = "11.3.038.1034874806.21";

    static final String[] PARTS = {
            "odb", "odb#a", "odb#k()", "quq", "tbl", "tbl#j", "tbl#h(float,boolean,tcl)", "tbl#f(java.lang.String)",
            "tbl#<init>(androidx.compose.ui.platform.ComposeView,tbi,tbd,sqb,tbd,java.lang.Float,int)",
            "tbd#<init>(java.lang.String,adwy,elq,int,elq,java.lang.String)", "elq#<init>()", "elq#i(java.lang.Object)",
            "adwy", "adtr#a", "tcl#a", "tcl#e", "xof", "tbu", "tbu#a()", "tbu#a", "tbu#d", "qwn#n(long)",
            "qoh", "qoh#e", "qoh#d", "qoh#k", "qoh#e()", "qoh#h()", "qoh#j()", "qoh#t(long)", "qoh#x(long,boolean,tcl)", "qoh#B(boolean)", "qoh~m(*)",
            "qng", "qng#e", "qng#e()", "qng#h()", "qng#t(int)", "qng#v(float)", "qng#x(int,boolean,tcl)",
            "qms", "qms#e()", "qms#h()", "qms#l()", "qms#s(float,boolean,tcl)",
            "odw", "odw#e()", "odw#h()", "odw#l()", "odw#s(float,boolean,tcl)",
            "odr", "odr#e()", "odr#h()", "odr#l()", "odr#s(float,boolean,tcl)",
            "odu", "odu#e()", "odu#h()", "odu#l()", "odu#s(float,boolean,tcl)",
            "ocs", "ocs#f", "ocs#g", "qhl", "mnt", "mnt#$cid", "mnt#a", "mnt#a()", "klx", "klx#$cid", "klx#a", "klx#a()",
            "jcn", "jcn#$cid", "jcn#a", "jcn#onClick(android.view.View)", "oes",
    };

    private static final String[][] CONTROLLERS = {{"qoh"}, {"qng"}, {"qms"}, {"odw"}, {"odr", "odn"}, {"odu", "odj"}};

    private static final String[] POSITION = {null, null, PixelCamera.FOCUS_POSITION, PixelCamera.WHITE_POSITION,
            PixelCamera.EXPOSURE_POSITION, PixelCamera.SHADOWS_POSITION};

    private static final Object[][] AUTO = {{"mnt", 16, PixelCamera.SHUTTER}, {"mnt", 15, PixelCamera.ISO},
            {"klx", 17, PixelCamera.FOCUS}, {"mnt", 10, PixelCamera.WHITE}, {"klx", 15, PixelCamera.EXPOSURE}, {"mnt", 9, PixelCamera.SHADOWS},
            {"mnt", 8, PixelCamera.EXPOSURE}, {"mnt", 7, PixelCamera.SHADOWS}};
    private static final int RESET_ALL = 13;

    private static final String F = PixelCamera.F;
    private static final WeakHashMap<Object, WeakReference<Object>> SLIDERS = new WeakHashMap<>();
    private static final Object LOCK = new Object();
    private static final WeakHashMap<Object, Boolean> SEEN = new WeakHashMap<>();
    private static final ThreadLocal<Object> BUILDING = new ThreadLocal<>();
    private static ClassLoader sLoader;
    private static Object sUnit, sUnknown;
    private static Class<?> sShutter, sIso;
    private static volatile boolean sRestoring;

    private PixelCamera113() {}

    static void install(ClassLoader cl) {
        sLoader = cl;
        try {
            Class<?> slider = Xp.findClass("tbl", cl);
            Class<?> source = Xp.findClass("tcl", cl);
            sUnknown = staticField(source, "a");
            sUnit = staticField(Xp.findClass("adtr", cl), "a");
            sShutter = Xp.findClass("qoh", cl);
            sIso = Xp.findClass("qng", cl);
            int placed = 0, wanted = 0;
            try { sManual = Xp.findClass("quq", cl); } catch (Throwable notThere) { sManual = null; }

            wanted++;
            if (Xp.findAndHookMethod(slider, "h", float.class, boolean.class, source, new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    if (sRestoring || !Boolean.TRUE.equals(p.args[1]) || !PixelCamera.enabled()) return;
                    try {
                        Object controller = controllerOf(p.thisObject);

                        boolean unknown;
                        synchronized (LOCK) { unknown = controller == null && UNKNOWN.containsKey(p.thisObject); }
                        if (controller == null && !unknown) return;
                        if (unknown) {
                            if (++sUnknownSaid == 1) Health.problem(F, "a camera setting isn't kept", "a manual slider was moved that Pixel Suite doesn't recognise in Pixel camera " + VERSION + ", so that setting won't stay after reopening the camera");
                            return;
                        }
                        keep(controller);
                    } catch (Throwable error) { Health.caught(error); }
                }
            }) != null) placed++;

            Xp.Callback showing = new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) { int c = controlOf(p.thisObject); if (c >= 0) shown(p.thisObject, c); }
            };
            java.util.Set<java.lang.reflect.Method> hooked = new java.util.HashSet<java.lang.reflect.Method>();
            for (String[] names : CONTROLLERS) for (String name : names) {
                Class<?> type = Xp.findClass(name, cl);
                if (type == null) continue;
                for (String m : new String[]{"h", "e"}) {
                    Method found = null;
                    for (Class<?> k = type; k != null && found == null; k = k.getSuperclass())
                        try { found = k.getDeclaredMethod(m); } catch (NoSuchMethodException ignored) { }
                    if (found == null || !hooked.add(found)) continue;
                    wanted++;
                    if (Xp.hookMethod(found, showing) != null) placed++;
                }
            }

            wanted++;
            if (Xp.findAndHookMethod(Xp.findClass("onl", cl), "z", android.view.View.class, int.class, int.class, String.class, new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) { watchResetLink((android.view.View) p.args[0]); }
            }) != null) placed++;

            wanted++;
            if (Xp.findAndHookMethod(Xp.findClass("odb", cl), "k", new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    if (controlOf(p.thisObject) >= 0) { note(p.thisObject); return; }

                    try {
                        String name = p.thisObject.getClass().getName();
                        if (sManual != null && sManual.isInstance(p.thisObject) && !"qzv".equals(name) && !"odi".equals(name)) {
                            Object built = Xp.getObjectField(p.thisObject, "a");
                            if (built != null) synchronized (LOCK) { UNKNOWN.put(built, Boolean.TRUE); }
                        }
                    } catch (Throwable ignored) { }
                }
            }) != null) placed++;

            for (String name : new String[]{"mnt", "klx"}) {
                final Class<?> action = Xp.findClass(name, cl);
                final Field kind = field(action, "$cid"), target = field(action, "a");
                final String owner = name;
                wanted++;
                if (Xp.findAndHookMethod(action, "a", new Xp.Callback() {
                    @Override protected void beforeHookedMethod(Xp.Param p) {
                        try {
                            int cid = kind.getInt(p.thisObject);
                            Object controller = target.get(p.thisObject);
                            if (controller == null) return;
                            for (Object[] auto : AUTO) {
                                int control = (Integer) auto[2];
                                if (owner.equals(auto[0]) && cid == (Integer) auto[1] && controlOf(controller) == control) {
                                    for (String key : PixelCamera.keysOf(control)) PixelCamera.clear(key);
                                    return;
                                }
                            }
                        } catch (Throwable error) { Health.caught(error); }
                    }
                }) != null) placed++;
            }
            final Class<?> click = Xp.findClass("jcn", cl);
            final Class<?> allSettings = Xp.findClass("oes", cl);
            final Field clickKind = field(click, "$cid"), clickTarget = field(click, "a");
            wanted++;
            if (Xp.findAndHookMethod(click, "onClick", android.view.View.class, new Xp.Callback() {
                private boolean resetAll(Xp.Param p) {
                    try {
                        Object owner = clickTarget.get(p.thisObject);
                        return clickKind.getInt(p.thisObject) == RESET_ALL && owner != null && allSettings.isInstance(owner);
                    } catch (Throwable ignored) { return false; }
                }
                @Override protected void beforeHookedMethod(Xp.Param p) {
                    if (resetAll(p)) { PixelCamera.clearAll(); PixelCamera.said("every value forgotten (Reset all in the camera)"); }
                }
                @Override protected void afterHookedMethod(Xp.Param p) {
                    if (resetAll(p)) PixelCamera.clearAll();
                }
            }) != null) placed++;

            wanted += 2;
            if (Xp.findAndHookMethod(sShutter, "j", new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) { BUILDING.set(p.thisObject); }
                @Override protected void afterHookedMethod(Xp.Param p) { BUILDING.remove(); }
            }) != null) placed++;
            Constructor<?> made = slider.getDeclaredConstructor(Xp.findClass("androidx.compose.ui.platform.ComposeView", cl),
                    Xp.findClass("tbi", cl), Xp.findClass("tbd", cl), Xp.findClass("sqb", cl), Xp.findClass("tbd", cl), Float.class, int.class);
            if (Xp.hookMethod(made, new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) {
                    Object shutter = BUILDING.get();
                    if (shutter == null || p.args[4] != null || !PixelCamera.enabled() || !PixelCamera.shortcutOn()) return;
                    try {
                        Object button = shortcut(shutter, p.args[0]);
                        if (button == null) return;
                        p.args[4] = button;
                        p.args[6] = ((Integer) p.args[6]) & ~16;
                    } catch (Throwable error) { PixelCamera.failed("shutter shortcut not shown", error); }
                }
            }) != null) placed++;

            final Class<?> step = Xp.findClass("tbu", cl);
            final Field stepMore = field(step, "a"), stepModel = field(step, "d");
            wanted++;
            if (Xp.findAndHookMethod(step, "a", new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) {
                    if (!PixelCamera.enabled() || !PixelCamera.stepsOn()) return;
                    try {
                        Object controller = controllerOf(stepModel.get(p.thisObject));
                        if (controller == null || !sShutter.isInstance(controller)) return;
                        Long now = shutterNow(controller);
                        if (now == null) return;
                        long next = PixelCamera.nextShutterValue(now, stepMore.getBoolean(p.thisObject));
                        if (next > 0 && setShutter(controller, next)) p.setResult(sUnit);
                    } catch (Throwable error) { PixelCamera.failed("shutter step not applied", error); }
                }
            }) != null) placed++;

            if (placed < wanted) Health.problem(F, "camera hooks missing", placed + " of " + wanted + " placed in Pixel camera " + VERSION);
            else PixelCamera.said("placed for Pixel camera " + VERSION);
        } catch (Throwable error) {
            Health.fail(error);
        }
    }

    private static void keep(Object controller) {
        if (controller == null) return;
        int control = controlOf(controller);
        if (control < 0) return;
        Context context = PixelCamera.cameraContext();
        if (context == null) return;
        SharedPreferences prefs = PixelCamera.prefs(context);
        if (control == PixelCamera.SHUTTER) {
            Long ns = shutterNow(controller);
            if (ns == null) return;
            prefs.edit().putLong(PixelCamera.SHUTTER_NS, ns).apply();
            PixelCamera.saved(control, PixelCamera.speed(ns));
        } else if (control == PixelCamera.ISO) {
            Integer iso = isoNow(controller);
            if (iso == null) return;
            prefs.edit().putInt(PixelCamera.ISO_VALUE, iso).apply();
            PixelCamera.saved(control, String.valueOf(iso));
        } else {
            float position = ((Number) Xp.callMethod(controller, "l")).floatValue();
            if (Float.isNaN(position) || position < 0f || position > 1f) return;
            prefs.edit().putFloat(POSITION[control], position).apply();
            PixelCamera.saved(control, "slider at " + Math.round(position * 1000f) / 10f + "%");
        }
    }

    private static void shown(Object controller, final int control) {
        if (controller == null || !PixelCamera.enabled()) return;
        note(controller);
        synchronized (LOCK) { SEEN.put(controller, Boolean.TRUE); }
        restore(controller, control);
        Handler handler = PixelCamera.restoreHandler();
        if (handler == null) return;
        final WeakReference<Object> reference = new WeakReference<>(controller);
        for (long delay : PixelCamera.RESTORE_RETRY_DELAYS_MS) {
            handler.postDelayed(new Runnable() {
                @Override public void run() { Object c = reference.get(); if (c != null) restore(c, control); }
            }, delay);
        }
    }

    private static void watchResetLink(android.view.View message) {
        try {
            if (message == null) return;
            int id = message.getResources().getIdentifier("reset_disabled_text", "id", message.getContext().getPackageName());
            android.view.View link = id == 0 ? null : message.findViewById(id);
            if (link == null) {
                if (++sLinkMissingSaid == 1) Health.problem(F, "camera reset link not found", "the \"Reset … to auto\" link of a locked control wasn't found in Pixel camera " + VERSION + ", so tapping it may not reset kept settings");
                return;
            }
            if (Boolean.TRUE.equals(link.getTag(id))) return;
            link.setTag(id, Boolean.TRUE);
            link.setOnTouchListener(new android.view.View.OnTouchListener() {
                @Override public boolean onTouch(final android.view.View v, android.view.MotionEvent e) {
                    if (e.getActionMasked() == android.view.MotionEvent.ACTION_UP) {
                        sResetAt = android.os.SystemClock.uptimeMillis();
                        v.postDelayed(new Runnable() { @Override public void run() { forgetAutoAfterReset(); } }, 700);
                    }
                    return false;
                }
            });
        } catch (Throwable error) { Health.caught(error); }
    }

    private static volatile long sResetAt;
    private static int sUnknownSaid, sLinkMissingSaid;
    private static Class<?> sManual;
    private static final WeakHashMap<Object, Boolean> UNKNOWN = new WeakHashMap<>();

    private static void forgetAutoAfterReset() {
        try { forgetChanged(); } finally { sResetAt = 0L; }
    }

    private static void forgetChanged() {
        if (!PixelCamera.enabled()) return;
        java.util.List<Object> controllers = new java.util.ArrayList<>();
        synchronized (LOCK) { controllers.addAll(SEEN.keySet()); }
        Context context = PixelCamera.cameraContext();
        if (context == null) return;
        SharedPreferences prefs = PixelCamera.prefs(context);
        java.util.Set<Integer> done = new java.util.HashSet<>();
        for (Object c : controllers) {
            int control = controlOf(c);
            if (control < 0 || done.contains(control)) continue;
            boolean moved;
            if (control == PixelCamera.SHUTTER) {
                Long now = shutterNow(c);
                moved = prefs.contains(PixelCamera.SHUTTER_NS) && (now == null || now != prefs.getLong(PixelCamera.SHUTTER_NS, 0L));
            } else if (control == PixelCamera.ISO) {
                Integer now = isoNow(c);
                moved = prefs.contains(PixelCamera.ISO_VALUE) && (now == null || now != prefs.getInt(PixelCamera.ISO_VALUE, 0));
            } else {
                String key = POSITION[control];
                if (!prefs.contains(key)) continue;
                float now;
                try { now = ((Number) Xp.callMethod(c, "l")).floatValue(); } catch (Throwable notThere) { continue; }
                moved = Math.abs(now - prefs.getFloat(key, -1f)) >= 0.0005f;
            }
            if (moved) { done.add(control); for (String key : PixelCamera.keysOf(control)) PixelCamera.clear(key); }
        }
    }

    private static void note(Object controller) {
        try {
            Object slider = Xp.getObjectField(controller, "a");
            if (slider == null) return;
            Object model = Xp.getObjectField(slider, "j");
            synchronized (LOCK) {
                SLIDERS.put(slider, new WeakReference<>(controller));
                if (model != null) SLIDERS.put(model, new WeakReference<>(controller));
            }
        } catch (Throwable ignored) { }
    }

    private static void restore(Object controller, int control) {
        if (!PixelCamera.enabled() || !available(controller)) return;
        if (sResetAt != 0L && android.os.SystemClock.uptimeMillis() - sResetAt < 2000L) return;
        Context context = PixelCamera.cameraContext();
        if (context == null) return;
        SharedPreferences prefs = PixelCamera.prefs(context);
        try {
            if (control == PixelCamera.SHUTTER) {
                long saved = prefs.getLong(PixelCamera.SHUTTER_NS, 0L);
                if (saved <= 0L) return;
                Long now = shutterNow(controller);
                if (now != null && now == saved) return;
                if (!PixelCamera.mayApply(control, PixelCamera.speed(saved))) return;
                setShutter(controller, saved);
            } else if (control == PixelCamera.ISO) {
                if (!prefs.contains(PixelCamera.ISO_VALUE)) return;
                int saved = prefs.getInt(PixelCamera.ISO_VALUE, 0);
                if (saved <= 0) return;
                Integer now = isoNow(controller);
                if (now != null && now == saved) return;
                if (!PixelCamera.mayApply(control, String.valueOf(saved))) return;
                float position = ((Number) Xp.callMethod(controller, "t", saved)).floatValue();
                int iso = position < 0f || position > 1f
                        ? ((Number) Xp.callMethod(controller, "v", Math.max(0f, Math.min(1f, position)))).intValue() : saved;
                sRestoring = true;
                try {
                    Xp.callMethod(controller, "x", iso, true, sUnknown);
                    sync(controller, Math.max(0f, Math.min(1f, position)), String.valueOf(iso));
                } finally { sRestoring = false; }
            } else {
                String key = POSITION[control];
                if (!prefs.contains(key)) return;
                float saved = prefs.getFloat(key, -1f);
                if (saved < 0f || saved > 1f) return;
                float now = ((Number) Xp.callMethod(controller, "l")).floatValue();
                if (Math.abs(now - saved) < 0.0005f) return;
                if (!PixelCamera.mayApply(control, "slider at " + Math.round(saved * 1000f) / 10f + "%")) return;
                sRestoring = true;
                try {
                    Xp.callMethod(controller, "s", saved, true, sUnknown);
                    sync(controller, saved, null);
                } finally { sRestoring = false; }
            }
        } catch (Throwable error) {
            PixelCamera.failed(PixelCamera.NAMES[control] + " not restored", error);
        }
    }

    private static boolean available(Object controller) {
        try {
            Object on = Xp.callMethod(Xp.callMethod(controller, "m"), "d");
            return !Boolean.FALSE.equals(on);
        } catch (Throwable notThere) { return true; }
    }

    private static void sync(Object controller, float position, String label) {
        try {
            Object slider = Xp.getObjectField(controller, "a");
            if (slider == null) return;
            Xp.callMethod(slider, "h", position, false, sUnknown);
            if (label != null) Xp.callMethod(slider, "f", label);
        } catch (Throwable error) { Health.caught(error); }
    }

    private static Long shutterNow(Object controller) {
        try {
            Object state = Xp.callMethod(Xp.getObjectField(controller, "e"), "d");
            Object optional = state == null ? null : Xp.getObjectField(state, "g");
            if (optional == null || !Boolean.TRUE.equals(Xp.callMethod(optional, "isPresent"))) return null;
            return ((Number) Xp.callMethod(optional, "get")).longValue();
        } catch (Throwable error) { return null; }
    }

    private static Integer isoNow(Object controller) {
        try {
            Object state = Xp.callMethod(Xp.getObjectField(controller, "e"), "d");
            Object optional = state == null ? null : Xp.getObjectField(state, "f");
            if (optional == null || !Boolean.TRUE.equals(Xp.callMethod(optional, "isPresent"))) return null;
            return ((Number) Xp.callMethod(optional, "get")).intValue();
        } catch (Throwable error) { return null; }
    }

    private static boolean setShutter(Object controller, long ns) {
        try {
            Object range = Xp.callMethod(Xp.callMethod(Xp.getObjectField(controller, "d"), "a"), "d");
            long lower = ((Number) Xp.callMethod(range, "getLower")).longValue();
            long upper = ((Number) Xp.callMethod(range, "getUpper")).longValue();
            long value = PixelCamera.clampShutterValue(ns, lower, upper);
            if (value <= 0L) return false;
            sRestoring = true;
            try {
                Xp.callMethod(controller, "x", value, true, sUnknown);
                float position = ((Number) Xp.callMethod(controller, "t", value)).floatValue();
                String label = (String) Xp.callStaticMethod(Xp.findClass("qwn", sLoader), "n", value);
                sync(controller, position, label);
                Xp.callMethod(controller, "B", false);
            } finally { sRestoring = false; }
            return true;
        } catch (Throwable error) {
            PixelCamera.failed("shutter speed not restored", error);
            return false;
        }
    }

    private static Object shortcut(final Object shutter, Object composeView) throws Exception {
        Context context = PixelCamera.cameraContext();
        if (context == null) return null;
        final int denominator = PixelCamera.shutterPresetDenominator(context);
        final WeakReference<Object> owner = new WeakReference<>(shutter);
        Class<?> callbackType = Xp.findClass("adwy", sLoader);
        Object callback = java.lang.reflect.Proxy.newProxyInstance(sLoader, new Class<?>[]{callbackType}, new java.lang.reflect.InvocationHandler() {
            @Override public Object invoke(Object proxy, Method method, Object[] args) {
                String name = method.getName();
                if ("a".equals(name) && method.getParameterTypes().length == 0) {
                    Object controller = owner.get();
                    try {
                        if (controller == null || !setShutter(controller, PixelCamera.shutterPresetNs(denominator)))
                            Health.problem(F, "shutter shortcut not applied", "1/" + denominator + ": the camera didn't take it");
                        else keep(controller);
                    } catch (Throwable error) { PixelCamera.failed("shutter shortcut not applied", error); }
                    return sUnit;
                }
                if ("toString".equals(name)) return "Pixel Suite shutter shortcut";
                if ("hashCode".equals(name)) return System.identityHashCode(proxy);
                if ("equals".equals(name)) return proxy == (args == null ? null : args[0]);
                return sUnit;
            }
        });
        Class<?> flag = Xp.findClass("elq", sLoader);
        Object visible = flag.getDeclaredConstructor().newInstance();
        Xp.callMethod(visible, "i", Boolean.TRUE);
        Object active = flag.getDeclaredConstructor().newInstance();
        Xp.callMethod(active, "i", Boolean.FALSE);
        int icon = context.getResources().getIdentifier("gs_shutter_speed_vd_theme_24", "drawable", PixelCamera.PACKAGE);
        if (icon == 0) icon = context.getResources().getIdentifier("gs_undo_rond100_vd_theme_24", "drawable", PixelCamera.PACKAGE);
        Constructor<?> make = Xp.findClass("tbd", sLoader).getDeclaredConstructor(String.class, callbackType, flag, int.class, flag, String.class);
        make.setAccessible(true);
        return make.newInstance("1/" + denominator, callback, visible, icon, active, "1/" + denominator);
    }

    private static Object controllerOf(Object sliderOrModel) {
        if (sliderOrModel == null) return null;
        synchronized (LOCK) {
            WeakReference<Object> reference = SLIDERS.get(sliderOrModel);
            return reference == null ? null : reference.get();
        }
    }

    private static int controlOf(Object controller) {
        String name = controller.getClass().getName();
        for (int i = 0; i < CONTROLLERS.length; i++) for (String n : CONTROLLERS[i]) if (n.equals(name)) return i;
        return -1;
    }

    private static Field field(Class<?> type, String name) throws NoSuchFieldException {
        Field f = type.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static Object staticField(Class<?> type, String name) throws Exception {
        return field(type, name).get(null);
    }
}
