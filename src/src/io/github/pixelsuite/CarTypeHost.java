package io.github.pixelsuite;

import android.content.Context;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.Surface;

final class CarTypeHost {
    private CarTypeHost() {}
    static final int OPEN = 50, TOP = 51, TOUCH = 52, CLOSE = 53, SAVE_KEY = 54;

    private static final int KIND = 1 | 8 | 64 | 256 | 1024 | 2048 | 4096 | 8192;
    private static VirtualDisplay sScreen; private static IBinder sWho; private static Surface sSurface; private static Object sWindows; private static IBinder.DeathRecipient sDead;

    static void on(Object windows, Context c, int uid, int what, Parcel in, Parcel out) throws Throwable {
        sWindows = windows;
        if (what == SAVE_KEY) {
            String key = in.readString(), val = in.readString();
            boolean ok = false;
            if (key != null && (AutoKeys.SIZE.equals(key) || AutoKeys.HEIGHT.equals(key) || AutoKeys.STYLE.equals(key))) {
                try {
                    ok = val == null
                        ? android.provider.Settings.Secure.putString(c.getContentResolver(), key, null)
                        : android.provider.Settings.Secure.putString(c.getContentResolver(), key, val);
                } catch (Throwable t) { Health.trace("CarTypeHost", "save " + key + ": " + t); }
            }
            if (out != null) out.writeInt(ok ? 1 : 0);
            return;
        }
        if (what == TOUCH) { touch(c, in); return; } if (what == CLOSE) { IBinder who = in.readStrongBinder(); if (who == null || who == sWho) close(); return; } if (what == TOP) { top(); return; } if (what != OPEN) return;
        IBinder who = in.readStrongBinder(); int w = in.readInt(), h = in.readInt(), dpi = in.readInt(); Surface s = Surface.CREATOR.createFromParcel(in); int id = -1;
        try {
            synchronized (CarTypeHost.class) {
                close(); sScreen = ((DisplayManager) c.getSystemService(Context.DISPLAY_SERVICE)).createVirtualDisplay("NativeDisplay:ComponentInfo{" + AutoAny.CAR + "/" + AutoCard.SCREEN + "}", w, h, dpi, s, KIND); if (sScreen == null) throw new IllegalStateException("no screen"); sSurface = s; sWho = who; if (who != null) { sDead = () -> gone(who); who.linkToDeath(sDead, 0); } id = sScreen.getDisplay().getDisplayId();
            }
            allow(windows); Xp.callMethod(windows, "setDisplayImePolicy", id, 0);
        } catch (Throwable t) { Health.problem(AutoType.HEALTH, "Own boxes", AutoType.NOT + t); close(); id = -1; }
        if (out != null) out.writeInt(id);
    }
    private static boolean sAllowed;

    private static synchronized void allow(Object windows) throws Throwable {
        if (sAllowed) return; int n = 0; for (Class<?> k = Xp.getObjectField(windows, "mPolicy").getClass(); k != null && k != Object.class; k = k.getSuperclass()) for (java.lang.reflect.Method m : k.getDeclaredMethods()) if (m.getName().equals("checkAddPermission") && !java.lang.reflect.Modifier.isAbstract(m.getModifiers())) { n++; Xp.hookMethod(m, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) {
            VirtualDisplay s = sScreen; if (s == null || Integer.valueOf(0).equals(p.getResult()) || !Integer.valueOf(android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY).equals(p.args[0])) return; boolean car = false; for (Object a : p.args) if (AutoAny.CAR.equals(a)) car = true; Object last = p.args[p.args.length - 1]; if (!car || last instanceof Integer && p.args.length > 4 && (Integer) last != s.getDisplay().getDisplayId()) return;
            for (Object a : p.args) if (a instanceof int[] && ((int[]) a).length > 0) ((int[]) a)[0] = -1; p.setResult(0);
        } }); } if (n == 0) Health.trace("AutoType", "who may show windows isn't asked the usual way"); sAllowed = true;
    }

    private static void top() { VirtualDisplay s = sScreen; if (s == null) return; int id = s.getDisplay().getDisplayId(); for (String m : new String[]{"moveDisplayToTopInternal", "moveDisplayToTopIfAllowed"}) try { Xp.callMethod(sWindows, m, id); return; } catch (Throwable t) { Health.trace("AutoType", m + ": " + t); } }
    private static void touch(Context c, Parcel in) {
        VirtualDisplay s = sScreen; MotionEvent e = MotionEvent.CREATOR.createFromParcel(in); if (s == null) { e.recycle(); return; } e.setSource(InputDevice.SOURCE_TOUCHSCREEN); Xp.callMethod(e, "setDisplayId", s.getDisplay().getDisplayId());
        if (Boolean.TRUE.equals(Xp.callMethod(c.getSystemService(Context.INPUT_SERVICE), "injectInputEvent", e, 0))) Health.solved(AutoType.HEALTH, "Own boxes touch"); else if (e.getActionMasked() == MotionEvent.ACTION_DOWN) Health.problem(AutoType.HEALTH, "Own boxes touch", "Your keyboard in Android Auto's own search boxes doesn't take touches"); e.recycle();
    }

    private static synchronized void gone(IBinder who) { if (who == sWho) close(); }
    private static synchronized void close() { if (sWho != null) { try { sWho.unlinkToDeath(sDead, 0); } catch (Throwable ignored) { } sWho = null; sDead = null; } if (sScreen != null) { sScreen.release(); sScreen = null; } if (sSurface != null) { sSurface.release(); sSurface = null; } }
}
