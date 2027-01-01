package io.github.pixelsuite;

import android.content.Context;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.Parcel;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.widget.FrameLayout;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

final class AutoType {
    private AutoType() {}
    static final String HEALTH = AutoKeys.HEALTH, NOT = "In Android Auto's own search boxes you still get its own keyboard: ";
    private static final String PART = "Own boxes", TAG = "AutoType", REGION = "com.google.android.gms.car.display.CarRegionId", PLACE = "com.google.android.gms.car.CarWindowLayoutParams";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static Object sService; private static Field sTo, sStop, sLocked; private static Method sEnd;
    private static final java.util.HashSet<Class<?>> sKnown = new java.util.HashSet<Class<?>>();

    static void start(Context c, ClassLoader cl) {
        try {
            int n = 0; for (String s : new String[]{"TouchInputMethodService", "RotaryInputMethodService"}) {
                Class<?> service = Class.forName("com.google.android.projection.gearhead.input." + s, false, cl), base = service; while (base.getSuperclass() != android.app.Service.class) { base = base.getSuperclass(); if (base == null) throw new IllegalStateException(s); }
                if (sTo == null) for (Field f : base.getDeclaredFields()) { if (f.getType() == InputConnection.class) { f.setAccessible(true); sTo = f; } else if (f.getType().isInterface() && android.os.IInterface.class.isAssignableFrom(f.getType()) && f.getType().getDeclaredMethods().length == 1 && f.getType().getDeclaredMethods()[0].getParameterTypes().length == 0) { f.setAccessible(true); sStop = f; sEnd = f.getType().getDeclaredMethods()[0]; } }
                if (sTo == null || sStop == null) throw new IllegalStateException("the box isn't there"); Method make = null;
                for (Class<?> x = service; x != base && make == null; x = x.getSuperclass()) for (Method m : x.getDeclaredMethods()) if (m.getParameterTypes().length == 0 && !Modifier.isAbstract(m.getModifiers()) && page(m.getReturnType()) && !made(x, m)) { make = m; break; }
                if (make == null) throw new IllegalStateException("its keyboard isn't there"); final Class<?> page = make.getReturnType(); if (sLocked == null) for (Field f : page.getDeclaredFields()) if (f.getType() == boolean.class && !Modifier.isStatic(f.getModifiers())) { f.setAccessible(true); sLocked = f; } if (sLocked == null) throw new IllegalStateException("its lock isn't there");
                if (sKnown.add(make.getDeclaringClass())) { Xp.hookMethod(make, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { sService = p.thisObject; if (p.getResult() != null) try { known(p.getResult().getClass()); } catch (Throwable t) { Health.problem(HEALTH, PART, NOT + t); } } }); } n++;
            }
            if (n == 0) throw new IllegalStateException("nothing"); Health.placed();
        } catch (Throwable t) { Health.problem(HEALTH, PART, NOT + "this Android Auto changed: " + t); }
    }

    private static boolean page(Class<?> c) { boolean part = false; for (Class<?> x = c.getSuperclass(); x != null; x = x.getSuperclass()) part |= x.getSimpleName().equals("Fragment"); if (!part) return false; for (Method m : c.getDeclaredMethods()) if (m.getReturnType().getName().equals(PLACE) && m.getParameterTypes().length == 1 && m.getParameterTypes()[0].getName().equals(REGION)) return true; return false; }

    private static boolean made(Class<?> x, Method m) { for (Class<?> up = x.getSuperclass(); up != null; up = up.getSuperclass()) for (Method n : up.getDeclaredMethods()) if (n.getName().equals(m.getName()) && n.getParameterTypes().length == 0 && Modifier.isAbstract(n.getModifiers())) return false; return true; }
    private static void known(Class<?> page) throws Exception {
        if (!sKnown.add(page)) return; for (Method m : page.getDeclaredMethods()) if (m.getReturnType().getName().equals(PLACE) && !Modifier.isAbstract(m.getModifiers())) Xp.hookMethod(m, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { try { if (p.getResult() != null) p.setResult(wide((android.os.Parcelable) p.getResult())); } catch (Throwable t) { Health.trace(TAG, "its place: " + t); } } });
        Method view = page.getDeclaredMethod("onCreateView", LayoutInflater.class, ViewGroup.class, android.os.Bundle.class);
        Xp.hookMethod(view, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { View v = (View) p.getResult(); if (v == null || v instanceof Keys) return; try { InputConnection to = (InputConnection) sTo.get(sService); EditorInfo box = null; for (Class<?> x = page; x != null && box == null; x = x.getSuperclass()) for (Field f : x.getDeclaredFields()) if (f.getType() == EditorInfo.class) { f.setAccessible(true); box = (EditorInfo) f.get(p.thisObject); } if (to != null) p.setResult(new Keys(v, p.thisObject, to, box)); } catch (Throwable t) { Health.problem(HEALTH, PART, NOT + t); } } });
    }

    private static android.os.Parcelable wide(android.os.Parcelable place) throws Exception {
        int tall = AutoRail.tall(); if (tall <= 0) return place; Parcel q = Parcel.obtain();
        try {
            place.writeToParcel(q, 0); int end = q.dataPosition(); q.setDataPosition(0); int head = q.readInt(); if ((head & 0xffff) != 20293) return place; if ((head >>> 16) == 0xffff) q.readInt();
            while (q.dataPosition() < end) { int h = q.readInt(), id = h & 0xffff, size = h >>> 16; if (size == 0xffff) size = q.readInt(); int at = q.dataPosition(); if (id == HEIGHT) { int h0 = q.readInt(); if (h0 != tall) sTheirs = h0; q.setDataPosition(at); q.writeInt(tall); } else if (id == TOP) { q.setDataPosition(at); q.writeInt(0); } else if (id == LAYER) { int z = q.readInt(); q.setDataPosition(at); q.writeInt(z + OVER); } q.setDataPosition(at + size); }
            q.setDataPosition(0); android.os.Parcelable now = (android.os.Parcelable) ((android.os.Parcelable.Creator<?>) place.getClass().getField("CREATOR").get(null)).createFromParcel(q);
            for (Field f : now.getClass().getDeclaredFields()) if (f.getType() == android.os.Bundle.class) { f.setAccessible(true); android.os.Bundle b = (android.os.Bundle) f.get(now); if (b == null) continue; b.setClassLoader(place.getClass().getClassLoader()); for (String k : b.keySet()) b.get(k); }
            return now;
        } finally { q.recycle(); }
    }
    private static int sTheirs = -1; private static final int HEIGHT = 2, TOP = 4, LAYER = 8, OVER = 48;

    private static void end() { try { Object stop = sStop.get(sService); if (stop != null) sEnd.invoke(stop); } catch (Throwable t) { Health.trace(TAG, "end: " + t); } }

    private static final class Keys extends FrameLayout implements CarBoardView.Bridge {
        private final View theirs;
        private final Object page;
        private final Object owner = sService;
        private InputConnection to;
        private final EditorInfo info;
        private final CarBoardView boardView;
        private boolean gone, driving, opened;

        Keys(View theirs, Object page, InputConnection to, EditorInfo info) {
            super(theirs.getContext());
            this.theirs = theirs;
            this.page = page;
            this.to = to;
            this.info = info;
            if (theirs.getLayoutParams() != null) setLayoutParams(theirs.getLayoutParams());
            addView(theirs, new LayoutParams(-1, sTheirs == 0 || sTheirs < -2 ? -1 : sTheirs, android.view.Gravity.BOTTOM));
            boardView = new CarBoardView(getContext(), this, true);
            addView(boardView, new LayoutParams(-1, -1));
            look();
        }

        private void look() {
            try { driving = sLocked.getBoolean(page); } catch (Throwable t) { driving = false; }
            float a = driving ? 1f : 0f;
            if (theirs.getAlpha() != a) {
                theirs.setAlpha(a);
                theirs.setVisibility(driving ? VISIBLE : INVISIBLE);
                boardView.setVisibility(driving ? INVISIBLE : VISIBLE);
            }
            if (driving) {
                if (opened) { opened = false; boardView.closeImmediate(); }
            } else if (!opened && isAttachedToWindow()) {
                opened = true;
                boardView.open(info);
                Health.solved(HEALTH, PART);
                Health.solved(HEALTH, "Car board");
            }
        }

        private final Runnable check = new Runnable() {
            @Override public void run() {
                if (gone) return;
                look();
                MAIN.postDelayed(this, 450);
            }
        };

        @Override protected void onAttachedToWindow() {
            super.onAttachedToWindow();
            gone = false;
            setBackground(null);
            try { if (getParent() instanceof View) ((View) getParent()).setBackground(null); } catch (Throwable ignored) { }
            look();
            MAIN.removeCallbacks(check);
            MAIN.postDelayed(check, 450);
        }

        @Override protected void onDetachedFromWindow() {
            gone = true;
            opened = false;
            MAIN.removeCallbacks(check);
            boardView.closeImmediate();
            super.onDetachedFromWindow();
        }

        @Override public boolean dispatchTouchEvent(MotionEvent e) {
            if (driving) {
                if (e.getY() >= theirs.getTop() || theirs.getTop() <= 0) return super.dispatchTouchEvent(e);
                if (e.getActionMasked() == MotionEvent.ACTION_UP) MAIN.post(AutoType::end);
                return true;
            }
            return boardView.dispatchTouchEvent(e);
        }

        @Override public InputConnection connection() {
            if (gone || driving || owner != sService) return null;
            try {
                InputConnection live = (InputConnection) sTo.get(owner);
                if (live != null) to = live;
                return live;
            } catch (Throwable ignored) {
                return to;
            }
        }

        @Override public void dismiss() {
            if (!gone) MAIN.post(AutoType::end);
        }

        @Override public void boundsChanged(Rect boardPx) { }
    }
}
