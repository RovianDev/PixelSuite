package io.github.pixelsuite;

import android.content.Context;
import android.os.IBinder;
import android.os.Parcel;
import android.view.Display;
import android.view.MotionEvent;
import android.view.View;

final class TubeTouch {
    private TubeTouch() {}
    static final String PART = "Touches in YouTube"; private static final String BAD = "YouTube can turn black beside another app when you close a small video: "; private static boolean sSaid;

    static void start() {
        try {
            int n = 0; for (java.lang.reflect.Method m : Class.forName("com.android.internal.policy.DecorView").getDeclaredMethods()) if (m.getName().equals("dispatchTouchEvent") && m.getParameterTypes().length == 1 && Xp.hookMethod(m, new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) { try { MotionEvent right = right((View) p.thisObject, (MotionEvent) p.args[0]); if (right != null) p.args[0] = right; } catch (Throwable t) { Health.problem(AutoPairs.HEALTH, PART, BAD + t); } }
            }) != null) n++;
            if (n == 0) throw new NoSuchMethodException("dispatchTouchEvent"); tell(); Health.solved(AutoPairs.HEALTH, PART);
        } catch (Throwable t) { Health.problem(AutoPairs.HEALTH, PART, BAD + t); }
    }

    private static MotionEvent right(View v, MotionEvent e) {
        Display d = v.getDisplay(); if (e == null || d == null || d.getDisplayId() == 0) return null; int[] at = new int[2]; v.getLocationOnScreen(at);
        if (Math.abs(e.getRawX() - e.getX() - at[0]) < 1.5f && Math.abs(e.getRawY() - e.getY() - at[1]) < 1.5f) return null;
        int n = e.getPointerCount(), past = e.getHistorySize(); MotionEvent.PointerProperties[] who = new MotionEvent.PointerProperties[n]; for (int i = 0; i < n; i++) e.getPointerProperties(i, who[i] = new MotionEvent.PointerProperties());
        MotionEvent r = MotionEvent.obtain(e.getDownTime(), past == 0 ? e.getEventTime() : e.getHistoricalEventTime(0), e.getAction(), n, who, where(e, 0, past, n, at), e.getMetaState(), e.getButtonState(), e.getXPrecision(), e.getYPrecision(), e.getDeviceId(), e.getEdgeFlags(), e.getSource(), e.getFlags());
        for (int h = 1; h <= past; h++) r.addBatch(h == past ? e.getEventTime() : e.getHistoricalEventTime(h), where(e, h, past, n, at), e.getMetaState());
        try { Xp.callMethod(r, "setDisplayId", d.getDisplayId()); } catch (Throwable older) { Health.caught(older); }
        r.offsetLocation(-at[0], -at[1]);
        if (!sSaid) { sSaid = true; if (Math.abs(r.getRawX() - r.getX() - at[0]) < 1.5f && Math.abs(r.getX() - e.getX()) < 1.5f) Health.solved(AutoPairs.HEALTH, PART); else Health.problem(AutoPairs.HEALTH, PART, BAD + "its touches can't be put right"); }
        return r;
    }
    private static MotionEvent.PointerCoords[] where(MotionEvent e, int h, int past, int n, int[] at) {
        MotionEvent.PointerCoords[] c = new MotionEvent.PointerCoords[n]; for (int i = 0; i < n; i++) { c[i] = new MotionEvent.PointerCoords(); if (h == past) e.getPointerCoords(i, c[i]); else e.getHistoricalPointerCoords(i, h, c[i]); c[i].x += at[0]; c[i].y += at[1]; } return c;
    }

    private static void tell() throws Exception {
        Parcel in = Parcel.obtain(), out = Parcel.obtain(); try { in.writeInt(CarSplitHost.FITS); IBinder w = (IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "window"); w.transact(CarPhoneHost.ASK, in, out, 0); } finally { in.recycle(); out.recycle(); }
    }
}
