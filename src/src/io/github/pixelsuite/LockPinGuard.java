package io.github.pixelsuite;

import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Display;
import android.view.View;
import android.view.ViewTreeObserver;
import android.view.WindowManager;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

final class LockPinGuard {
    private LockPinGuard() {}

    private static final String KEY = WidgetPanel.LOCK_PIN_KEY;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile Object sRepo, sScenes;
    private static Field sOverlays, sRepoShow, sRepoSoon;
    private static Method sFlowValue, sOverlaysValue, sStateNow, sStateOverlays;
    private static View sRoot;
    private static boolean sRaised, sLit, sReceiving, sWarned;
    private static volatile boolean sUp;
    private static int sTries, sUnknown;
    private static volatile long sKeyAt;

    private static final ViewTreeObserver.OnPreDrawListener DRAW = new ViewTreeObserver.OnPreDrawListener() {
        @Override public boolean onPreDraw() {
            try { check(); } catch (Throwable ignored) { }
            return true;
        }
    };

    private static final Runnable FIND = new Runnable() {
        @Override public void run() {
            try { find(); } catch (Throwable ignored) { }
            if (sRoot == null && sTries++ < 60) MAIN.postDelayed(this, 2000);
        }
    };

    static void install(ClassLoader cl) {
        try {
            Xp.hookAllConstructors(cl.loadClass("com.android.systemui.bouncer.data.repository.KeyguardBouncerRepositoryImpl"), new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) { sRepo = p.thisObject; }
            });
        } catch (Throwable ignored) { }
        try {
            Xp.hookAllConstructors(cl.loadClass("com.android.systemui.scene.domain.interactor.LegacySceneInteractorImpl"), new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) { sScenes = p.thisObject; }
            });
        } catch (Throwable ignored) { }
        keys(cl, "com.android.systemui.bouncer.ui.viewmodel.PinBouncerViewModel", true);
        keys(cl, "com.android.keyguard.KeyguardPinViewController", false);
        MAIN.postDelayed(FIND, 3000);
    }

    private static void keys(ClassLoader cl, String name, boolean scene) {
        try {
            Class<?> k = cl.loadClass(name);
            for (Method m : k.getDeclaredMethods()) {
                Class<?>[] t = m.getParameterTypes();
                String n = m.getName();
                boolean key = scene
                        ? t.length == 1 && t[0] == int.class && ("onPinButtonClicked".equals(n) || n.startsWith("onDigit") || n.startsWith("onNumber"))
                        : t.length == 0 && "onUserInput".equals(n);
                if (!key) continue;
                Xp.hookMethod(m, new Xp.Callback() {
                    @Override protected void afterHookedMethod(Xp.Param p) { sKeyAt = SystemClock.uptimeMillis(); }
                });
            }
        } catch (Throwable ignored) { }
    }

    private static void find() throws Throwable {
        Context app = Health.app();
        if (app == null) return;
        if (!sReceiving) receiver(app);
        if (sRoot != null && sRoot.isAttachedToWindow()) return;
        Object list = Class.forName("android.view.inspector.WindowInspector").getMethod("getGlobalWindowViews").invoke(null);
        if (!(list instanceof java.util.List)) return;
        for (Object o : (java.util.List<?>) list) {
            if (!(o instanceof View)) continue;
            View v = (View) o;
            android.view.ViewGroup.LayoutParams lp = v.getLayoutParams();
            if (!(lp instanceof WindowManager.LayoutParams)) continue;
            CharSequence title = ((WindowManager.LayoutParams) lp).getTitle();
            if (title == null || !"NotificationShade".contentEquals(title)) continue;
            View old = sRoot;
            if (old != null) try { old.getViewTreeObserver().removeOnPreDrawListener(DRAW); } catch (Throwable ignored) { }
            sRoot = v;
            v.getViewTreeObserver().addOnPreDrawListener(DRAW);
            v.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
                @Override public void onViewAttachedToWindow(View view) { }
                @Override public void onViewDetachedFromWindow(View view) {
                    if (sRoot != view) return;
                    sRoot = null;
                    sTries = 0;
                    MAIN.removeCallbacks(FIND);
                    MAIN.postDelayed(FIND, 1000);
                }
            });
            return;
        }
    }

    private static void receiver(Context app) {
        BroadcastReceiver r = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                try {
                    if (Intent.ACTION_SCREEN_OFF.equals(i.getAction())) {
                        long ago = SystemClock.uptimeMillis() - sKeyAt;

                        if (sUp && sKeyAt != 0 && ago < 800) {
                            Health.problem("LockPinGuard", "screen turned off while typing the PIN", "the screen went off " + ago
                                    + " ms after a key on the lock screen PIN pad (PIN pad flag " + (sRaised || WidgetPanel.Lock.tapsBusy ? "up" : "down") + ")");
                        }
                    } else if (sRoot == null || !sRoot.isAttachedToWindow()) {
                        sTries = 0;
                        MAIN.removeCallbacks(FIND);
                        MAIN.post(FIND);
                    }
                } catch (Throwable ignored) { }
            }
        };
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        try {
            Context.class.getMethod("registerReceiver", BroadcastReceiver.class, IntentFilter.class, int.class).invoke(app, r, f, 2);
        } catch (Throwable t) {
            app.registerReceiver(r, f);
        }
        sReceiving = true;
    }

    private static void check() {
        View root = sRoot;
        if (root == null) return;
        Display d = root.getDisplay();
        boolean lit = d != null && d.getState() == Display.STATE_ON;
        boolean wasLit = sLit;
        sLit = lit;
        int s = state();
        if (s < 0) { unknown(root, lit); return; }
        sUnknown = 0;
        boolean up = s == 1;
        sUp = up;
        Context c = root.getContext();
        ContentResolver cr = c.getContentResolver();
        if (up) {
            if (!Feature.on(c, Feature.TAP_CHECK)) return;
            if (Settings.Secure.getInt(cr, KEY, 0) != 1) {
                Settings.Secure.putInt(cr, KEY, 1);
                sRaised = true;
            } else if (lit && !wasLit) {
                Settings.Secure.putInt(cr, KEY, 0);
                Settings.Secure.putInt(cr, KEY, 1);
                sRaised = true;
            }
        } else if (sRaised) {
            sRaised = false;
            if (!WidgetPanel.Lock.tapsBusy && Settings.Secure.getInt(cr, KEY, 0) == 1) Settings.Secure.putInt(cr, KEY, 0);
        }
    }

    private static int state() {
        int o = overlay();
        if (o == 1) return 1;
        int r = repo();
        if (r == 1) return 1;
        return o == 0 || r == 0 ? 0 : -1;
    }

    private static int overlay() {
        Object scenes = sScenes;
        if (scenes == null) return -1;
        try {
            if (sOverlays == null) {
                for (Class<?> k = scenes.getClass(); k != null && sOverlays == null; k = k.getSuperclass()) {
                    try { sOverlays = k.getDeclaredField("currentOverlays"); sOverlays.setAccessible(true); } catch (NoSuchFieldException none) { }
                }
            }
            if (sOverlays != null) {
                Object flow = sOverlays.get(scenes);
                if (flow != null) {
                    if (sOverlaysValue == null || !sOverlaysValue.getDeclaringClass().isInstance(flow)) {
                        sOverlaysValue = flow.getClass().getMethod("getValue");
                        sOverlaysValue.setAccessible(true);
                    }
                    Object set = sOverlaysValue.invoke(flow);
                    if (set instanceof Iterable) return bouncerIn((Iterable<?>) set);
                }
            }
        } catch (Throwable ignored) { }
        try {
            if (sStateNow == null) { sStateNow = scenes.getClass().getMethod("getTransitionState"); sStateNow.setAccessible(true); }
            Object state = sStateNow.invoke(scenes);
            if (state == null) return -1;
            Method overlays;
            try { overlays = state.getClass().getMethod("getCurrentOverlays"); }
            catch (NoSuchMethodException flow) {
                Method value = state.getClass().getMethod("getValue");
                value.setAccessible(true);
                state = value.invoke(state);
                if (state == null) return -1;
                overlays = state.getClass().getMethod("getCurrentOverlays");
            }
            if (sStateOverlays == null || !sStateOverlays.equals(overlays)) { sStateOverlays = overlays; sStateOverlays.setAccessible(true); }
            Object set = sStateOverlays.invoke(state);
            if (set instanceof Iterable) return bouncerIn((Iterable<?>) set);
        } catch (Throwable ignored) { }
        return -1;
    }

    private static int bouncerIn(Iterable<?> set) {
        for (Object k : set) {
            String n = String.valueOf(k).toLowerCase(java.util.Locale.ROOT).replace("bouncer_not_showing", "");
            if (n.contains("bouncer")) return 1;
        }
        return 0;
    }

    private static int repo() {
        Object repo = sRepo;
        if (repo == null) return -1;
        try {
            if (sRepoShow == null) {
                sRepoShow = repo.getClass().getDeclaredField("_primaryBouncerShow");
                sRepoShow.setAccessible(true);
                try { sRepoSoon = repo.getClass().getDeclaredField("_primaryBouncerShowingSoon"); sRepoSoon.setAccessible(true); } catch (Throwable none) { }
            }
            if (flowTrue(sRepoShow.get(repo))) return 1;
            if (sRepoSoon != null && flowTrue(sRepoSoon.get(repo))) return 1;
            return 0;
        } catch (Throwable t) {
            sRepo = null;
            return -1;
        }
    }

    private static boolean flowTrue(Object flow) throws Exception {
        if (flow == null) return false;
        if (sFlowValue == null || !sFlowValue.getDeclaringClass().isInstance(flow)) {
            sFlowValue = flow.getClass().getMethod("getValue");
            sFlowValue.setAccessible(true);
        }
        return Boolean.TRUE.equals(sFlowValue.invoke(flow));
    }

    private static void unknown(View root, boolean lit) {
        if (sWarned || !lit) return;
        if (++sUnknown < 120) return;
        sUnknown = 0;
        try {
            android.app.KeyguardManager km = (android.app.KeyguardManager) root.getContext().getSystemService(Context.KEYGUARD_SERVICE);
            if (km == null || !km.isKeyguardLocked()) return;
        } catch (Throwable t) { return; }
        sWarned = true;
        Health.problem("LockPinGuard", "PIN pad not readable", "System UI's PIN pad state couldn't be read ("
                + (sScenes != null ? "scene state" : "no scene state") + ", " + (sRepo != null ? "bouncer repository" : "no bouncer repository")
                + "), so double tap to sleep may count taps on the PIN pad");
    }
}
