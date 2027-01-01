package io.github.pixelsuite;

import android.app.ActivityOptions;
import android.content.Context;
import android.content.Intent;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Parcel;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.Surface;

final class CarCardHost {
    private CarCardHost() {}
    static final int OPEN = 40, SURFACE = 41, TOUCH = 42, CLOSE = 43; private static final String HEALTH = AutoCard.HEALTH;

    private static final int KIND = 1 | 8 | 64 | 256 | 1024 | 2048 | 4096 | 8192;
    private static VirtualDisplay sScreen; private static IBinder sWho; private static String sApp = ""; private static Handler sWork; private static final IBinder.DeathRecipient DEAD = CarCardHost::close;

    static void on(Context c, int what, Parcel in, Parcel out) throws Throwable {
        if (what == TOUCH) { touch(c, in); return; } if (what == CLOSE) { close(); return; }
        if (what == SURFACE) { int w = in.readInt(), h = in.readInt(), dpi = in.readInt(); Surface s = in.readInt() == 1 ? Surface.CREATOR.createFromParcel(in) : null; synchronized (CarCardHost.class) { if (sScreen == null) return; android.util.DisplayMetrics m = new android.util.DisplayMetrics(); sScreen.getDisplay().getRealMetrics(m); if (w > 0 && (m.widthPixels != w || m.heightPixels != h)) sScreen.resize(w, h, dpi); sScreen.setSurface(s); keep(s); } return; }
        if (what != OPEN) return; final String app = in.readString(); IBinder who = in.readStrongBinder(); int w = in.readInt(), h = in.readInt(), dpi = in.readInt(); Surface s = Surface.CREATOR.createFromParcel(in); int id = -1;
        try {
            Intent i = c.getPackageManager().getLaunchIntentForPackage(app); if (i == null) throw new IllegalStateException(app + " isn't there"); synchronized (CarCardHost.class) {
                close(); String name = "NativeDisplay:ComponentInfo{" + app + "/" + AutoCard.SCREEN + "}"; sScreen = ((DisplayManager) c.getSystemService(Context.DISPLAY_SERVICE)).createVirtualDisplay(name, w, h, dpi, s, KIND); if (sScreen == null) throw new IllegalStateException("no screen"); sApp = app; sWho = who; if (who != null) who.linkToDeath(DEAD, 0); id = sScreen.getDisplay().getDisplayId(); keep(s);
            }
            final int display = id; i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK); if (sWork == null) { HandlerThread t = new HandlerThread("CarCardHost"); t.start(); sWork = new Handler(t.getLooper()); }
            sWork.post(() -> { try { ActivityOptions o = ActivityOptions.makeBasic(); o.setLaunchDisplayId(display); c.startActivity(i, o.toBundle()); Health.solved(HEALTH, "App"); } catch (Throwable t) { Health.problem(HEALTH, "App", "The app in the card next to the map didn't open: " + t); } });
        } catch (Throwable t) { Health.problem(HEALTH, "App", "The app in the card next to the map didn't open: " + t); close(); }
        if (out != null) out.writeInt(id);
    }

    private static Surface sSurface; private static void keep(Surface s) { Surface was = sSurface; sSurface = s; if (was != null && was != s) was.release(); }
    private static void touch(Context c, Parcel in) {
        VirtualDisplay s = sScreen; MotionEvent e = MotionEvent.CREATOR.createFromParcel(in); if (s == null) { e.recycle(); return; } e.setSource(InputDevice.SOURCE_TOUCHSCREEN); Xp.callMethod(e, "setDisplayId", s.getDisplay().getDisplayId());
        if (Boolean.TRUE.equals(Xp.callMethod(c.getSystemService(Context.INPUT_SERVICE), "injectInputEvent", e, 0))) Health.solved(HEALTH, "Touch"); else if (e.getActionMasked() == MotionEvent.ACTION_DOWN) Health.problem(HEALTH, "Touch", "The app in the card next to the map doesn't take touches"); e.recycle();
    }
    private static synchronized void close() { if (sWho != null) { try { sWho.unlinkToDeath(DEAD, 0); } catch (Throwable ignored) { } sWho = null; } if (sScreen != null) { sScreen.release(); sScreen = null; keep(null); } sApp = ""; }
}
