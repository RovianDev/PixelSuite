package io.github.pixelsuite;

import android.app.ActivityOptions;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.hardware.display.DisplayManager;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.SystemClock;
import android.view.Display;

import java.lang.reflect.Method;

final class AutoTap {
    private AutoTap() {}
    static final String KEY = "Card tap"; private static final String TAG = "AutoTap", GONE = "Activity not found for %s", NATIVE = "NativeDisplay:ComponentInfo{", EARS = "com.google.android.gearhead.notifications.SharedNotificationListenerManager$ListenerService";
    private static final Handler MAIN = new Handler(Looper.getMainLooper()); private static Context sContext; private static String sWants; private static long sSince; private static int sTries;

    static void start(final Context c, final ClassLoader cl) {
        if (PixelKit.value(AutoAny.KEY) == 0) return; sContext = c;
        try {
            int n = 0; for (Method m : DexLook.methods(c, cl, GONE)) { Class<?>[] a = m.getParameterTypes(); if (m.getReturnType() != void.class || a.length != 1 || a[0] != Intent.class) continue; n++; Xp.hookMethod(m, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { ComponentName app = p.args[0] == null ? null : ((Intent) p.args[0]).getComponent(); if (app != null && open(app.getPackageName())) p.setResult(null); } }); }
            if (n == 0) throw new IllegalStateException("not found");
        } catch (Throwable t) { Health.problem(AutoAny.HEALTH, KEY, "A tap on what's playing asks you to unlock your phone: this Android Auto changed: " + t.getMessage()); }
    }

    private static boolean open(String app) {
        if (!AutoCard.parked()) return false; tell(app); String no = AutoPins.phone(app); if (no != null) { Health.problem(AutoAny.HEALTH, KEY, "A tap on what's playing asks you to unlock your phone: " + (no.isEmpty() ? "Android Auto wasn't ready" : no)); return false; }
        sWants = app; sSince = SystemClock.uptimeMillis(); sTries = 0; sPlays = plays(app); sAgain = 0; MAIN.removeCallbacks(THERE); MAIN.postDelayed(THERE, 350); return true;
    }

    private static void tell(String app) {
        Parcel in = Parcel.obtain(), out = Parcel.obtain();
        try { in.writeInt(CarSplitHost.TAPPED); in.writeString(app); IBinder w = (IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "window"); w.transact(CarPhoneHost.ASK, in, out, 0); }
        catch (Throwable t) { Health.problem(AutoAny.HEALTH, KEY, "A video you tap in your car starts from the app's first page: " + t); } finally { in.recycle(); out.recycle(); }
    }
    private static final Runnable THERE = AutoTap::there;

    private static void there() {
        String app = sWants; if (app == null) return; Display on = null; for (Display d : ((DisplayManager) sContext.getSystemService(Context.DISPLAY_SERVICE)).getDisplays()) if (d.getName() != null && d.getName().startsWith(NATIVE + app + "/") && d.getState() != Display.STATE_OFF) on = d;
        if (on == null) { if (++sTries < 30) { MAIN.postDelayed(THERE, 200); return; } sWants = null; Health.problem(AutoAny.HEALTH, KEY, "What's playing didn't open on the car's screen"); return; }
        final Display at = on; sWants = null; Health.solved(AutoAny.HEALTH, KEY); MAIN.postDelayed(() -> show(app, at), Math.max(0, 900 - (SystemClock.uptimeMillis() - sSince)));
    }

    private static int plays(String app) { MediaController m = session(app); android.media.session.PlaybackState s = m == null ? null : m.getPlaybackState(); return s == null ? -1 : s.getState() == android.media.session.PlaybackState.STATE_PLAYING || s.getState() == android.media.session.PlaybackState.STATE_BUFFERING ? 1 : 0; }
    private static MediaController session(String app) { try { for (MediaController m : ((MediaSessionManager) sContext.getSystemService(Context.MEDIA_SESSION_SERVICE)).getActiveSessions(new ComponentName(AutoAny.CAR, EARS))) if (app.equals(m.getPackageName())) return m; } catch (Throwable t) { Health.trace(TAG, "sessions: " + t); } return null; }
    private static int sPlays, sAgain;

    private static void on(final String app) {
        if (sPlays != 1 || sWants != null) return; int now = plays(app); if (now == 1) sPlays = 0;
        if (now == 0 && sAgain < 3) { sAgain++; MediaController m = session(app); if (m != null) m.getTransportControls().play(); MAIN.postDelayed(() -> { if (plays(app) == 1) Health.solved(AutoAny.HEALTH, "Goes on"); else if (sAgain >= 3 && plays(app) == 0) Health.problem(AutoAny.HEALTH, "Goes on", "A video you tap in your car stops on its way to the car's screen"); }, 900); }
    }
    private static void show(final String app, Display at) {
        for (long wait : new long[]{500, 1500, 2700}) MAIN.postDelayed(() -> on(app), wait);
        try {
            for (MediaController m : ((MediaSessionManager) sContext.getSystemService(Context.MEDIA_SESSION_SERVICE)).getActiveSessions(new ComponentName(AutoAny.CAR, EARS))) {
                if (!app.equals(m.getPackageName())) continue; PendingIntent way = m.getSessionActivity(); if (way == null) return; ActivityOptions o = ActivityOptions.makeBasic(); o.setLaunchDisplayId(at.getDisplayId()); int mode = android.os.Build.VERSION.SDK_INT >= 36 ? 3 : 1; try { ActivityOptions.class.getMethod("setPendingIntentBackgroundActivityStartMode", int.class).invoke(o, mode); } catch (Throwable ignored) { }
                way.send(sContext, 0, null, null, null, null, o.toBundle()); return;
            }
        } catch (Throwable t) { Health.trace(TAG, app + " stays on its last page: " + t); }
    }
}
