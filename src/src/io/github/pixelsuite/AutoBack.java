package io.github.pixelsuite;

import android.content.ComponentName;
import android.content.Context;
import android.hardware.display.DisplayManager;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Display;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.TreeSet;

final class AutoBack implements DisplayManager.DisplayListener {
    private AutoBack() {}
    private static final String TAG = "AutoBack", NATIVE = "NativeDisplay:ComponentInfo{", BAR = "GhFacetBar", PART = "Back when parked", TOAST = "/GhToast", TALKS = "/AssistantScrim", EARS = "com.google.android.gearhead.notifications.SharedNotificationListenerManager$ListenerService";
    private static final String[] SHOWN = {"Redundant call to show()", "Already expanded, early exiting expand"}, HIDDEN = {"Redundant call to hide()", "Redundant call to finish()"};
    private static final Handler MAIN = new Handler(Looper.getMainLooper()); private static final long STEADY = 1200, SETTLE = 2500, NEAR = 1000, LONG = 3 * 3600000L;
    private static final LinkedHashSet<String> sOpen = new LinkedHashSet<String>();
    private static final HashMap<String, ComponentName> sParts = new HashMap<String, ComponentName>(); private static int sTries, sMissed;

    private static Context sContext; private static DisplayManager sDisplays; private static boolean sParked = true, sStopped, sSettled, sCar, sCame; private static String sGone, sWaits, sLast; private static TreeSet<String> sThen = new TreeSet<String>(); private static long sClosed, sSince; private static Boolean sHome, sHomeThen;
    private static final Runnable BACK = AutoBack::back, SEEN = AutoBack::seen, CALM = AutoBack::calm, QUIET = AutoBack::quiet;

    static void start(Context c, ClassLoader cl) {
        if (PixelKit.value(AutoAny.KEY) == 0) return;
        try {
            sContext = c; sDisplays = (DisplayManager) c.getSystemService(Context.DISPLAY_SERVICE); DexLook.prepare(c, SHOWN[0], SHOWN[1], HIDDEN[0], HIDDEN[1]);
            for (final boolean home : new boolean[]{true, false}) for (String s : home ? SHOWN : HIDDEN) for (Method m : DexLook.methods(c, cl, s)) Xp.hookMethod(m, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { MAIN.post(() -> sHome = home); } });
            MAIN.post(() -> { AutoBack a = new AutoBack(); sDisplays.registerDisplayListener(a, MAIN); look(); });
        } catch (Throwable t) { Health.problem(AutoAny.HEALTH, PART, "The app you had open doesn't come back when you park: " + t); }
    }

    static void parked(final boolean now) { MAIN.post(() -> {
        if (sContext == null || now == sParked) return; final LinkedHashSet<String> was = new LinkedHashSet<String>(sOpen); if (sLast != null && SystemClock.elapsedRealtime() - sClosed < NEAR) was.add(sLast); look(); sParked = now; long t = SystemClock.elapsedRealtime(); MAIN.removeCallbacks(BACK);
        if (!now) { AutoDrive.driving(); if (sLast != null && t - sClosed < NEAR) waits(sLast); if (PixelKit.value(AutoDrive.KEY) != 0 && !was.isEmpty()) MAIN.postDelayed(new Runnable() { @Override public void run() { drive(was); } }, 4000); } else if (sWaits != null) MAIN.postDelayed(BACK, STEADY);
    }); }

    private static void drive(LinkedHashSet<String> was) {
        if (sContext == null || sParked || PixelKit.value(AutoDrive.KEY) == 0 || was.isEmpty()) return; look(); for (String app : was) if (!sOpen.contains(app)) { Health.problem(AutoDrive.HEALTH, "Open while driving", app + " closed on the car's screen when the car drove off, instead of staying on"); return; } Health.solved(AutoDrive.HEALTH, "Open while driving");
    }

    @Override public void onDisplayAdded(int id) { look(); } @Override public void onDisplayRemoved(int id) { look(); } @Override public void onDisplayChanged(int id) { look(); }

    private static void look() {
        LinkedHashSet<String> now = new LinkedHashSet<String>(); boolean car = false; for (Display d : sDisplays.getDisplays()) { String n = d.getName(); if (n == null) continue; if (n.equals(BAR)) car = true; if (!n.startsWith(NATIVE) || n.endsWith("/" + AutoCard.SCREEN + "}") || d.getState() == Display.STATE_OFF) continue; String app = app(n); if (app != null) now.add(app); }
        if (!car) { if (sCar) { sWaits = null; sLast = null; sParked = true; sHome = null; } sCar = false; sOpen.clear(); sOpen.addAll(now); return; } sCar = true;
        for (String app : new ArrayList<String>(sOpen)) if (!now.contains(app)) { sOpen.remove(app); sLast = app; sClosed = SystemClock.elapsedRealtime(); if (!sParked) waits(app); }
        for (String app : now) if (sOpen.add(app)) { if (app.equals(sLast)) sCame = true; if (sWaits == null) continue; sWaits = null; }
    }

    private static TreeSet<String> others() { TreeSet<String> all = new TreeSet<String>(); for (Display d : sDisplays.getDisplays()) { String n = d.getName(); if (n != null && n.indexOf('/') > 0 && !n.startsWith(NATIVE) && !n.endsWith(TOAST) && !n.endsWith(TALKS) && d.getState() != Display.STATE_OFF) all.add(n); } return all; }

    private static boolean talks() { for (Display d : sDisplays.getDisplays()) { String n = d.getName(); if (n != null && n.endsWith(TALKS) && d.getState() != Display.STATE_OFF) return true; } return false; }

    private static void waits(String app) { if (!app.equals(sGone)) sStopped = false; sGone = app; sWaits = app; sTries = 0; sLast = null; sSince = SystemClock.elapsedRealtime(); sSettled = false; MAIN.removeCallbacks(CALM); MAIN.postDelayed(CALM, SETTLE); MAIN.removeCallbacks(QUIET); MAIN.postDelayed(QUIET, 900); Health.trace(TAG, "the car drives, " + app + " was closed"); }

    private static void quiet() { PlaybackState s = state(sWaits); sStopped |= s != null && s.getState() == PlaybackState.STATE_PAUSED && s.getLastPositionUpdateTime() > sSince - 500; }

    private static void calm() { sHomeThen = sHome; sThen = others(); sSettled = true; }

    private static void back() {
        String app = sWaits; if (app == null || !sParked) return; if (SystemClock.elapsedRealtime() - sSince > LONG) { sWaits = null; return; }
        if (!sSettled || talks()) { MAIN.postDelayed(BACK, 400); return; }
        look(); if (sWaits == null) return; TreeSet<String> now = others(); if (!sOpen.isEmpty() || !sThen.containsAll(now) || sHome != null && sHomeThen != null && !sHome.equals(sHomeThen)) { sWaits = null; return; }
        sCame = false; String no = AutoPins.open(sParts.get(app));
        if (no != null) { if (sTries++ < 6) { MAIN.postDelayed(BACK, 500); return; } sWaits = null; Health.trace(TAG, app + " doesn't open: " + no); Health.problem(AutoAny.HEALTH, PART, "The app you had open doesn't come back when you park: " + (no.isEmpty() ? "Android Auto wasn't ready" : no)); return; }
        sLast = app; sMissed = 0; MAIN.removeCallbacks(SEEN); MAIN.postDelayed(SEEN, 4000);
    }

    private static void seen() {
        String app = sLast; if (app == null || !sParked) return; look(); if (!sCar) return; sWaits = null; if (!sOpen.contains(app)) { if (sCame) { sStopped = false; Health.solved(AutoAny.HEALTH, PART); return; } if (sMissed++ < 2) { MAIN.removeCallbacks(SEEN); MAIN.postDelayed(SEEN, 5000); return; } Health.problem(AutoAny.HEALTH, PART, "The app you had open doesn't come back when you park"); return; } Health.solved(AutoAny.HEALTH, PART);
        if (sStopped) { sStopped = false; MediaController m = session(app); PlaybackState s = m == null ? null : m.getPlaybackState(); if (s != null && s.getState() == PlaybackState.STATE_PAUSED) m.getTransportControls().play(); }
    }

    private static PlaybackState state(String app) { MediaController m = session(app); return m == null ? null : m.getPlaybackState(); }
    private static MediaController session(String app) {
        try { if (app != null) for (MediaController m : ((MediaSessionManager) sContext.getSystemService(Context.MEDIA_SESSION_SERVICE)).getActiveSessions(new ComponentName(AutoAny.CAR, EARS))) if (app.equals(m.getPackageName())) return m; } catch (Throwable t) { Health.trace(TAG, "sessions: " + t); }
        return null;
    }

    private static String app(String screen) { int end = screen.indexOf('}'); ComponentName c = end < 0 ? null : ComponentName.unflattenFromString(screen.substring(NATIVE.length(), end)); if (c == null) return null; String app = AutoPairs.id(c) > 0 ? AutoAny.entry(c) : c.getPackageName(); sParts.put(app, c); return app; }
}
