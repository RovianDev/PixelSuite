package io.github.pixelsuite;

import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Choreographer;
import android.view.SurfaceControl;

import java.lang.reflect.Method;

final class DeskFly implements Choreographer.FrameCallback {
    static final int CORNER = 0, OPEN = 1, AWAY = 2, PULLED = 4, HELD = 5, GONE = 6, FULL = 7, FOLD = 8, SHUT = 9; static final int PARTS = 6, HEAD = 5;
    interface Host { void landed(DeskFly f, int where) throws Throwable; Handler hands(); }
    static Host sHost; static final String ID = PixelKit.HEALTH + "desk";

    int set = 1;
    int side; boolean arc; final float w, h, d; private RectF from; private float round; private int ink, dots; boolean grip; float clear; private static float sRound;
    volatile boolean open, leaving, held;
    private float p, pv, q, qv, x, xv, y, yv, pTo, qTo, xTo, yTo, fade = 1, fadeV; private final float[] e = new float[PARTS]; private int way = PULLED; private boolean running, told; private long last, first, flipped, given; private int frames;
    private final Rect[] spots; private final float[] rounds; private volatile SurfaceControl root; private SurfaceControl box, scrim, shape, knob; private volatile float fingerY; private float bye = 1; private boolean handed; private float ride = 1, knobY = -1; private final SurfaceControl[] tile = new SurfaceControl[5], live = new SurfaceControl[PARTS]; private boolean mine, made, plain;
    private int one, floor = 0xff1d1f24; private float g, gv, u, uv, seen, out, box1 = 1, inset; private SurfaceControl whole, inside, sheet; private boolean ready;

    DeskFly(int side, RectF from, float round, int ink, boolean grip, float clear, float w, float h, float d, Rect[] spots, float[] rounds) {
        this.side = side; this.from = from; this.round = round; this.ink = ink; this.grip = grip; this.clear = clear; this.w = w; this.h = h; this.d = d; this.spots = spots; this.rounds = rounds; dots = (Math.max((ink >> 16) & 255, Math.max((ink >> 8) & 255, ink & 255)) > 150) ? 0xff30333a : 0xffe6e8f0;
        if (sRound == 0) { int id = android.content.res.Resources.getSystem().getIdentifier("rounded_corner_radius", "dimen", "android"); sRound = Math.max(28 * d, id == 0 ? 0 : android.content.res.Resources.getSystem().getDimension(id)); }
    }

    DeskFly from(boolean arc) { this.arc = arc; return this; }

    int whose() { return arc ? DeskGrip.index(side, true) : grip ? DeskGrip.index(side, false) : -1; }

    void pull(float px, float py) {
        fingerY = py;
        float in = 16 * d, up = 14 * d; pTo = side < 0 ? (from.left - (px - in)) / Math.max(1, from.left) : ((px + in) - from.right) / Math.max(1, w - from.right);
        if (grip) { float far = Math.abs(py - from.centerY()) / h; qTo = pTo * 0.42f + far * 0.5f; } else qTo = (from.top - (py - up)) / Math.max(1, from.top);
        pTo = Math.max(0, Math.min(0.96f, pTo)); qTo = Math.max(0, Math.min(0.96f, qTo)); way = PULLED; go();
    }

    private static final float TICK = 0.004f, WHOLE = 0.245f; private static final float[][][] sFilm = new float[2][][];
    private float at, pace, top = 1.12f, offP, offPV, offQ, offQV; private volatile boolean there; private long asked;
    private static float[][] film(int side) {
        int k = side > 0 ? 1 : 0; if (sFilm[k] != null) return sFilm[k]; float last = 0.43f; int n = Math.round(last / TICK) + 1; float[][] f = new float[2 + PARTS][n]; float p = 0, pv = 0, q = 0, qv = 0, s = 0.001f; int each = Math.round(TICK / s);
        for (int i = 0; i < n; i++) {
            float t = i * TICK, calm = ease((last - t) / 0.16f); f[0][i] = p < 1 && t < WHOLE ? p : 1 + (p - 1) * calm; f[1][i] = q < 1 && t < WHOLE ? q : 1 + (q - 1) * calm;
            for (int j = 0; j < PARTS; j++) f[2 + j][i] = unit((t * 1000 - wait(j, side)) / 240);
            for (int j = 0; j < each; j++) { pv += (-P_STIFF * (p - 1) - 2 * P_DAMP * (float) Math.sqrt(P_STIFF) * pv) * s; p += pv * s; if (p > 0.12f || q > 0.001f) { qv += (-Q_STIFF * (q - 1) - 2 * Q_DAMP * (float) Math.sqrt(Q_STIFF) * qv) * s; q += qv * s; } }
        }
        return sFilm[k] = f;
    }
    private static final float P_STIFF = 280, P_DAMP = 0.72f, Q_STIFF = 210, Q_DAMP = 0.66f;
    private static float wait(int part, int side) { int far = part == 0 ? 0 : side < 0 ? 4 - part : part - 1; return part == HEAD ? 190 : part == 0 ? 96 : 58 + far * 22; }
    private static float look(float[] f, float t) { float i = Math.max(0, Math.min(f.length - 1.001f, t / TICK)); int a = (int) i; return mix(f[a], f[a + 1], i - a); }

    void shut(float px, float py) {
        if (leaving) return; fingerY = py; float in = 16 * d, up = 14 * d, a = side < 0 ? (from.left - (px - in)) / Math.max(1, from.left) : ((px + in) - from.right) / Math.max(1, w - from.right), b = grip ? a * 0.42f + Math.abs(py - from.centerY()) / h * 0.5f : (from.top - (py - up)) / Math.max(1, from.top);
        pTo = 1 - Math.max(0, Math.min(0.96f, a)); qTo = 1 - Math.max(0, Math.min(0.96f, b)); xTo = yTo = 0; if (way != SHUT) { way = SHUT; asked = SystemClock.uptimeMillis(); knobY = -1; ride = 0; } go();
    }

    void there(boolean yes) { there = yes; }

    void into(final DeskFly o) {
        if (o.side == side && o.arc == arc && o.grip == grip) return; side = o.side; arc = o.arc; grip = o.grip; from = o.from; round = o.round; ink = o.ink; dots = o.dots; clear = o.clear;
        try { SurfaceControl old = knob; knob = null; SurfaceControl.Transaction t = new SurfaceControl.Transaction(); if (old != null) Layers.remove(t, old); if (box != null) { knob(); if (knob != null) { Layers.layer(t, knob, 40); Layers.show(t, knob, true); Layers.alpha(t, knob, 0); } } t.apply(); t.close(); } catch (Throwable t) { Health.caught(t); }
        DeskGrip.turned(whose());
    }
    private void begins() {
        float[][] f = film(side); float last = (f[0].length - 1) * TICK; boolean open = p > 0.999f && q > 0.999f; at = last; pace = 0.25f; offP = offQ = offPV = offQV = 0; asked = SystemClock.uptimeMillis(); top = 1.12f; if (open) return;
        float best = 9; for (float t = 0; t <= WHOLE; t += TICK) { float o = Math.abs(look(f[0], t) - p) + Math.abs(look(f[1], t) - q); if (o < best) { best = o; at = t; } }
        top = Math.max(0.42f, Math.min(1.12f, at / 0.21f)); pace = top * 0.6f; offP = p - look(f[0], at);
        offQ = q - look(f[1], at); offPV = pv + (look(f[0], at + TICK) - look(f[0], at)) / TICK * pace; offQV = qv + (look(f[1], at + TICK) - look(f[1], at)) / TICK * pace;
    }
    private static final String LANDS = "Closing at the side";
    private void folds(float dt, float s, int steps) {
        float[][] f = film(side); long ms = SystemClock.uptimeMillis() - asked; if (!there && ms > 700) { there = true; Health.problem(ID, "Closing in reverse", "What you had open before came too late, the Workspace waited for it"); }
        float soft = grip ? 0.42f + 0.58f * ease(at / 0.17f) : 1, want = there ? top * soft : Math.min(top * 0.6f, Math.max(0, (at - WHOLE - 0.012f) / 0.05f)); pace += (want - pace) * Math.min(1, dt * (at < 0.17f ? 60 : 26)); if (!there && at < WHOLE) pace = 0; at = Math.max(0, at - dt * pace);
        for (int i = 0; i < steps; i++) { offPV += (-420 * offP - 41 * offPV) * s; offP += offPV * s; offQV += (-420 * offQ - 41 * offQV) * s; offQ += offQV * s; }
        float less = unit(at / 0.09f), wasP = p, wasQ = q; p = Math.max(0, look(f[0], at) + offP * less); q = Math.max(0, look(f[1], at) + offQ * less); pv = (p - wasP) / dt; qv = (q - wasQ) / dt;
        if (grip && wasP > 0.03f && p <= 0.03f && dt < 0.02f) { if (wasP - p > 0.1f) Health.problem(ID, LANDS, "The Workspace stops abruptly when it closes at the side"); else Health.solved(ID, LANDS); }
    }

    void lift(float dx, float up) {
        held = true; float k = Math.max(0, Math.min(1, up / (h * 0.9f))), s = 1 - 0.62f * (1 - (1 - k) * (1 - k)); pTo = qTo = s; float l = mix(from.left, 0, s), r = mix(from.right, w, s), b = mix(from.bottom, h, s);
        xTo = w / 2 + dx * 0.72f - (l + r) / 2; yTo = h - Math.max(0, up) * 0.82f - b; if (way != HELD) asked = SystemClock.uptimeMillis(); way = HELD; go();
    }
    void fly(final int where) {
        if (Looper.myLooper() != sHost.hands().getLooper()) { sHost.hands().post(new Runnable() { @Override public void run() { fly(where); } }); return; }
        if (where == CORNER || where == AWAY || where == FOLD) leaving = true; if (where == FOLD) { if (way == FOLD) return; begins(); if (way != SHUT) { knobY = -1; ride = 0; } } bye = 1; handed = false; way = where; held = false; told = false; xTo = yTo = 0; pTo = qTo = where == OPEN || where == GONE ? 1 : 0; flipped = SystemClock.uptimeMillis(); go();
    }

    void give(final SurfaceControl own) throws Throwable {
        SurfaceControl.Transaction t = new SurfaceControl.Transaction(); Layers.place(t, own, 3 * w, 0); t.apply(); t.close();
        sHost.hands().post(new Runnable() { @Override public void run() { root = own; mirrors(); given = SystemClock.uptimeMillis(); go(); } });
    }

    void full(final int place, final float top) {
        sHost.hands().post(new Runnable() { @Override public void run() { if (way == FULL) return; one = place; inset = top; g = gv = u = uv = seen = out = 0; box1 = 1; way = FULL; held = false; told = false; flipped = SystemClock.uptimeMillis(); go(); } });
    }
    void paper(final int color) { sHost.hands().post(new Runnable() { @Override public void run() { floor = color; } }); }

    private SurfaceControl[] old; private Runnable taken;

    void still(final Runnable yes, final Runnable no) {
        final SurfaceControl of = root, in = box, frame = shape; final long from = SystemClock.uptimeMillis(); SurfaceControl[] made = null;
        try { if (of != null && in != null && !plain && live[0] != null && Layers.valid(of)) made = Layers.stills(of, in, frame, Math.round(w), Math.round(h)); } catch (Throwable x) { Health.problem(ID, FREE, "The recent apps wait until the Workspace has closed: " + x); }
        final SurfaceControl[] all = made; if (all == null) { no.run(); return; }
        sHost.hands().post(new Runnable() { @Override public void run() {
            if (box != in || !running || !goes() || old != null) { Layers.gone(all); no.run(); return; }
            old = live.clone(); System.arraycopy(all, 0, live, 0, PARTS); taken = yes;
        } });
    }
    static final String FREE = "Recent apps after closing";

    void takes(final SurfaceControl app) {
        sHost.hands().post(new Runnable() { @Override public void run() {
            if (ready || way != FULL) return; ready = true; if (app == null || inside == null || plain) return;
            try { SurfaceControl s = mirror(app); SurfaceControl.Transaction t = new SurfaceControl.Transaction(); Layers.under(t, s, inside); Layers.layer(t, s, 3); Layers.alpha(t, s, 0); Layers.show(t, s, true); t.apply(); t.close(); whole = s; Health.solved(ID, "Full screen"); } catch (Throwable x) { Health.problem(ID, "Full screen", "The app fades in instead of growing: " + x); }
        } });
    }
    boolean framed() { return box != null && !plain; }
    private boolean lined; private SurfaceControl sLine;
    private static Method sMirror;
    private static SurfaceControl mirror(SurfaceControl of) throws Throwable { if (sMirror == null) { Method m = SurfaceControl.class.getDeclaredMethod("mirrorSurface", SurfaceControl.class); m.setAccessible(true); sMirror = m; } return (SurfaceControl) sMirror.invoke(null, of); }
    private void mirrors() {
        if (live[0] != null || root == null || box == null || plain) return;
        try { SurfaceControl.Transaction t = new SurfaceControl.Transaction();
            for (int i = 0; i < PARTS; i++) { live[i] = mirror(root); Layers.under(t, live[i], i == HEAD ? shape : box); Layers.layer(t, live[i], 10 + i); Layers.alpha(t, live[i], 0); Layers.show(t, live[i], true); } t.apply(); t.close(); sLine = shape; Health.solved(ID, "Bloom parts");
        } catch (Throwable x) { plain = true; Health.problem(ID, "Bloom parts", "The apps don't grow with the Workspace, they only fade in: " + x); }
    }
    private void make() throws Throwable {
        if (made) return; made = true; Object areas = Xp.getObjectField(Xp.getObjectField(PixelBubbles.controller(), "mTaskOrganizer"), "mRootTaskDisplayAreaOrganizer"); SurfaceControl screen = (SurfaceControl) ((android.util.SparseArray<?>) Xp.getObjectField(areas, "mLeashes")).get(0);
        box = Layers.make("PixelSuiteDesk", false, screen); scrim = Layers.make("PixelSuiteDesk shade", true, box); shape = Layers.make("PixelSuiteDesk frame", true, box); for (int i = 0; i < 5; i++) tile[i] = Layers.make("PixelSuiteDesk app " + i, true, box); knob();
        SurfaceControl.Transaction t = new SurfaceControl.Transaction(); Layers.layer(t, box, Integer.MAX_VALUE - 8); Layers.layer(t, scrim, 0); Layers.layer(t, shape, 1); for (int i = 0; i < 5; i++) { Layers.layer(t, tile[i], 2 + i); Layers.show(t, tile[i], true); } if (knob != null) { Layers.layer(t, knob, 40); Layers.show(t, knob, true); Layers.alpha(t, knob, 0); } Layers.color(t, scrim, 0xff000000); Layers.crop(t, scrim, 0, 0, Math.round(w), Math.round(h)); Layers.show(t, scrim, true); Layers.show(t, shape, true); Layers.show(t, box, false);
        try { Xp.callMethod(t, "setTrustedOverlay", box, true); Health.solved(ID, FREE); } catch (Throwable x) { Health.problem(ID, FREE, "What you touch while the Workspace closes may not react: " + x); }
        t.apply(); t.close();
    }

    private void knob() throws Throwable { if (grip) knob = Layers.make("PixelSuiteDesk dragger", true, box); else if (arc) try { knob = Layers.picture("PixelSuiteDesk dragger", box, curve()); Health.solved(ID, "Curved dragger"); } catch (Throwable x) { knob = null; Health.problem(ID, "Curved dragger", "The curved dragger doesn't come along with the Workspace: " + x); } }

    private static final float CURVE = 25, TAIL = 7, THICK = 5;
    private android.graphics.Bitmap curve() {
        int n = Math.round((CURVE + TAIL + THICK) * d); android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(n, n, android.graphics.Bitmap.Config.ARGB_8888); android.graphics.Canvas c = new android.graphics.Canvas(b); if (side > 0) c.scale(-1, 1, n / 2f, 0); android.graphics.Paint q = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG); q.setColor(0xffffffff); q.setStyle(android.graphics.Paint.Style.STROKE); q.setStrokeCap(android.graphics.Paint.Cap.ROUND); q.setStrokeWidth(THICK * d);
        float o = THICK / 2 * d, r = CURVE * d; android.graphics.Path a = new android.graphics.Path(); float quarter = r * (float) Math.PI / 2, len = Math.max(18 * d, Math.min(quarter + 2 * TAIL * d, PixelDesk.area().curve(d, 0) * 0.55f)), tail = Math.max(0, (len - quarter) / 2), deg = Math.min(90, (float) Math.toDegrees(len / r));
        if (tail > 0) { a.moveTo(o, o + r + tail); a.lineTo(o, o + r); } a.arcTo(new RectF(o, o, o + 2 * r, o + 2 * r), 225 - deg / 2, deg, tail <= 0); if (tail > 0) a.lineTo(o + r + tail, o); c.drawPath(a, q); return b;
    }

    private void go() {
        if (running) return;
        try { make(); } catch (Throwable t) { Health.problem(ID, "Bloom", "The Workspace can't grow out of its corner: " + t); made = true; }
        running = true; last = 0; first = 0; frames = 0; Choreographer.getInstance().postFrameCallback(this);
    }
    private static float mix(float a, float b, float t) { return a + (b - a) * t; }
    private static float unit(float v) { return Math.max(0, Math.min(1, v)); }
    private static float ease(float t) { t = unit(t); return t * t * (3 - 2 * t); }
    private static float back(float t) { t = unit(t) - 1; return 1 + 2.70158f * t * t * t + 1.70158f * t * t; }
    private static int blend(int a, int b, float t) { t = unit(t); int c = 0xff; for (int s = 16; s >= 0; s -= 8) c = c << 8 | Math.round(mix((a >> s) & 255, (b >> s) & 255, t)); return c; }

    @Override public void doFrame(long now) {
        float dt = last == 0 ? 1 / 120f : Math.min(0.034f, (now - last) / 1e9f); if (last == 0) first = now; else frames++; last = now; long ms = SystemClock.uptimeMillis(), since = ms - flipped; boolean still;
        int steps = Math.max(1, Math.round(dt / 0.002f)); float s = dt / steps; if (way == FULL) { grow(now, dt, steps, since); return; }
        if (way == FOLD) folds(dt, s, steps); float low = (way == SHUT || way == HELD || way == AWAY) && !there ? 0.985f : 0; if (low > 0 && SystemClock.uptimeMillis() - asked > 700) low = 0;
        for (int i = 0; i < steps; i++) {
            float kp, kq, zp, zq; boolean width = way != FOLD, height = width; float pTo = Math.max(low, this.pTo), qTo = Math.max(low, this.qTo);
            if (way == OPEN) { kp = P_STIFF; zp = P_DAMP; kq = Q_STIFF; zq = Q_DAMP; height = p > 0.12f || q > 0.001f; }
            else if (way == CORNER || way == AWAY) { kq = 480; zq = 1; kp = 520; zp = 1; width = q < 0.85f || p < 0.999f; }
            else { kp = kq = way == HELD ? 900 : 1300; zp = zq = 1; }
            if (width) { pv += (-kp * (p - pTo) - 2 * zp * (float) Math.sqrt(kp) * pv) * s; p += pv * s; } if (height) { qv += (-kq * (q - qTo) - 2 * zq * (float) Math.sqrt(kq) * qv) * s; q += qv * s; }
            float k = way == HELD ? 900 : 380, c = 2 * (float) Math.sqrt(k); float right = low > 0 ? 0 : xTo, down = low > 0 ? 0 : yTo; xv += (-k * (x - right) - c * xv) * s; x += xv * s; yv += (-k * (y - down) - c * yv) * s; y += yv * s;
            if (way == GONE) { fadeV += (-260 * fade - 32 * fadeV) * s; fade += fadeV * s; }
        }
        boolean full = true; float wide = Math.max(p, q);
        for (int i = 0; i < PARTS; i++) {
            if (way == OPEN) { if (given > 0 && since > wait(i, side)) e[i] = Math.min(1, e[i] + dt * 1000 / 240); if (e[i] < 1) full = false; }
            else if (way == FOLD) { float want = look(film(side)[2 + i], at); if (e[i] > want) e[i] = Math.max(want, e[i] - dt * 1000 / 130); }
            else if (way == PULLED || way == SHUT) { float want = given == 0 || i == HEAD ? 0 : unit((wide - 0.2f) / 0.3f); e[i] = want > e[i] ? Math.min(want, e[i] + dt * 1000 / 240) : Math.max(want, e[i] - dt * 1000 / 160); }
            else if (way == CORNER || way == AWAY) e[i] = Math.max(0, i == HEAD ? e[i] - dt * 1000 / 70 : Math.min(e[i], unit(wide / 0.42f)));
        }
        float px = 0.35f / w, py = 0.35f / h; still = Math.abs(p - pTo) < px && Math.abs(q - qTo) < py && Math.abs(pv) < 0.02f && Math.abs(qv) < 0.02f && Math.abs(x - xTo) < 0.4f && Math.abs(y - yTo) < 0.4f && Math.abs(xv) < 12 && Math.abs(yv) < 12;
        boolean end = way == OPEN ? still && full && (given > 0 || since > 4000) : way == FOLD ? at <= 0 : way == CORNER || way == AWAY ? p < 0.003f && q < 0.003f : way == GONE ? fade < 0.02f : still;
        if (goes() && !handed && wide < (arc ? 0.16f : 0.07f)) { handed = true; DeskGrip.back(); }
        if (end && goes() && (grip || arc)) { bye = Math.max(0, bye - dt * 1000 / 110); if (bye > 0) { end = false; at = 0; p = pTo; q = qTo; pv = qv = x = y = xv = yv = 0; } }
        if (end && way != HELD && way != PULLED && way != SHUT) { p = pTo; q = qTo; pv = qv = x = y = xv = yv = 0; if (way == OPEN) java.util.Arrays.fill(e, 1); if (way == GONE) fade = 0; }
        try { put(end); } catch (Throwable t) { Health.problem(ID, "Bloom", String.valueOf(t)); }
        final int where = way; boolean near = where == OPEN && p > 0.965f && q > 0.94f && given > 0;
        if (!told && where != PULLED && where != HELD && where != SHUT && (end || near)) { told = true; if (where == OPEN) { open = true; if (!end) corners(); } final boolean[] once = {false}; new Handler(Looper.getMainLooper()).postAtFrontOfQueue(new Guarded() { @Override void go() throws Throwable { if (!once[0]) { once[0] = true; sHost.landed(DeskFly.this, where); } } }); }
        if (end) { running = false; pace(now); } else Choreographer.getInstance().postFrameCallback(this);
    }

    private static int sLooked;

    private void corners() {
        if (sLooked >= 4) return; int n = 0; for (int i = 1; i < 5; i++) if (n == 0 && live[i] != null) n = i; final SurfaceControl from = box; if (n == 0 || from == null) { return; } sLooked++; final Rect to = spots[n]; final int in = Math.max(2, Math.round(1.2f * d));
        Bg.handler().post(new Runnable() { @Override public void run() { android.graphics.Bitmap hard = null, soft = null; try {
            if (!mine) return; Class<?> k = null; for (String c : new String[]{"android.window.ScreenCaptureInternal", "android.window.ScreenCapture"}) if (k == null) try { k = Class.forName(c); } catch (ClassNotFoundException other) { k = null; } if (k == null) return;
            Object b = Class.forName(k.getName() + "$CaptureArgs$Builder").getConstructor().newInstance(); Xp.callMethod(b, "setSourceCrop", new Rect(to.left - 6, to.top - 6, to.left + 60, to.top + 60)); Object listen = Xp.callStaticMethod(k, "createSyncCaptureListener");
            Xp.callMethod(Class.forName("android.view.WindowManagerGlobal").getMethod("getWindowManagerService").invoke(null), "captureDisplay", 0, Xp.callMethod(b, "build"), listen); Object shot = Xp.callMethod(listen, "getBuffer"); if (shot == null || !mine) { return; }
            hard = (android.graphics.Bitmap) Xp.callMethod(shot, "asBitmap"); soft = hard.copy(android.graphics.Bitmap.Config.ARGB_8888, false); int out = soft.getPixel(Math.min(soft.getWidth() - 1, 6 + in), Math.min(soft.getHeight() - 1, 6 + in)), inside = soft.getPixel(soft.getWidth() - 4, soft.getHeight() - 4), light = Math.max((out >> 16) & 255, Math.max((out >> 8) & 255, out & 255)), app = Math.max((inside >> 16) & 255, Math.max((inside >> 8) & 255, inside & 255));
            if (app < 90) return; if (light > 60) Health.problem(ID, "Corners while opening", "The small apps have cut edges while the Workspace opens and closes"); else Health.solved(ID, "Corners while opening");
        } catch (Throwable t) { Health.trace("PixelDesk", "corners can't be looked at: " + t); } finally { if (hard != null) hard.recycle(); if (soft != null) soft.recycle(); } } });
    }
    private static final float WAITS = 0.2f;
    private void grow(long now, float dt, int steps, long since) {
        float s = dt / steps, uTo = ready ? 1 : WAITS, kg = ready ? 260 : 110, ku = ready ? 200 : 60, cg = 2 * 0.9f * (float) Math.sqrt(kg), cu = 2 * 0.92f * (float) Math.sqrt(ku); if (!ready && since > 1500) { ready = true; Health.trace("PixelDesk", "the app took too long to fill the screen"); }
        for (int i = 0; i < steps; i++) { gv += (-kg * (g - 1) - cg * gv) * s; g += gv * s; uv += (-ku * (u - uTo) - cu * uv) * s; u += uv * s; }
        out = Math.min(1, out + dt * 1000 / 150); if (whole != null) seen = Math.min(1, seen + dt * 1000 / 150); else if (ready) box1 = Math.max(0, box1 - dt * 1000 / 200);
        boolean end = ready && (whole == null ? box1 <= 0 : seen >= 1 && out >= 1 && Math.abs(g - 1) < 0.0004f && Math.abs(u - 1) < 0.0003f && Math.abs(gv) < 0.02f && Math.abs(uv) < 0.02f);
        try { SurfaceControl.Transaction t = new SurfaceControl.Transaction(); wide(t, end); Layers.vsync(t); t.apply(); t.close(); } catch (Throwable x) { Health.problem(ID, "Full screen", String.valueOf(x)); end = true; }
        if (end) { running = false; if (!told) { told = true; new Handler(Looper.getMainLooper()).postAtFrontOfQueue(new Guarded() { @Override void go() throws Throwable { sHost.landed(DeskFly.this, FULL); } }); } pace(now); } else Choreographer.getInstance().postFrameCallback(this);
    }
    private void wide(SurfaceControl.Transaction t, boolean end) throws Throwable {
        SurfaceControl own = root; if (own != null && !Layers.valid(own)) own = null; if (box == null) return;
        if (!mine) { mine = true; if (live[0] == null) mirrors(); Layers.show(t, box, true); Layers.fast(t, shape, true); } if (own != null) Layers.place(t, own, 3 * w, 0);
        if (inside == null) { inside = Layers.make("PixelSuiteDesk inside", false, box); Layers.layer(t, inside, 20); Layers.show(t, inside, true); Layers.alpha(t, tile[one], 0); sheet = Layers.make("PixelSuiteDesk sheet", true, box); Layers.layer(t, sheet, 19); Layers.show(t, sheet, true); if (live[one] != null) { Layers.under(t, live[one], inside); Layers.layer(t, live[one], 2); } }
        Layers.alpha(t, box, box1); Layers.alpha(t, scrim, 0.4f); Layers.box(t, shape, 0, 0, w, h, 0); Layers.color(t, shape, 0xff000000); Layers.alpha(t, shape, 1);
        for (int i = 0; i < 5; i++) { if (i == one) continue; Rect to = spots[i]; float o = ease(unit(out * 1.3f - 0.075f * Math.abs(i - one))), k = 1 - 0.12f * o, cx = to.exactCenterX(), cy = to.exactCenterY() + 22 * d * o, pw = to.width() * k, ph = to.height() * k; Layers.box(t, tile[i], cx - pw / 2, cy - ph / 2, pw, ph, rounds[i]); Layers.alpha(t, tile[i], 1 - o); if (live[i] != null) part(t, live[i], to, cx, cy, pw, ph, rounds[i], 1 - o, 1); }
        if (live[HEAD] != null) { Rect to = spots[HEAD]; float o = ease(out * 1.8f); part(t, live[HEAD], to, to.exactCenterX(), to.exactCenterY() - 12 * d * o, to.width(), to.height(), 0, 1 - o, 1); }
        Rect to = spots[one]; float G = unit(g), U = unit(u), l = mix(to.left, 0, G), r = mix(to.right, w, G), a = mix(to.top, 0, U), b = mix(to.bottom, h, U), pw = r - l, ph = b - a, turn = Math.min(mix(rounds[one], sRound, G), Math.min(pw, ph) / 2), down = inset * unit((U - WAITS) / (1 - WAITS));
        Layers.box(t, inside, l, a, pw, ph, turn); Layers.box(t, sheet, l, a, pw, ph, turn); Layers.color(t, sheet, floor);
        if (live[one] != null) { float k = pw / to.width(), off = down * pw / w; Layers.crop(t, live[one], to.left, to.top, to.right, to.bottom); Layers.scale(t, live[one], k); Layers.place(t, live[one], -to.left * k, off - to.top * k); Layers.round(t, live[one], 0); Layers.alpha(t, live[one], 1); }
        if (whole != null) { float k = pw / w, up = inset - down; Layers.crop(t, whole, 0, 0, Math.round(w), Math.round(h)); Layers.scale(t, whole, k); Layers.place(t, whole, 0, -up * k); Layers.alpha(t, whole, ease(seen)); }
        if (end) Layers.show(t, box, false);
    }

    private boolean goes() { return way == CORNER || way == AWAY || way == FOLD; }

    private boolean cleared; private static final String ICONS = "Status bar color";
    private void bar(float top, boolean end) {
        if (!goes() && !(open && (way == HELD || way == SHUT || way == OPEN))) return; boolean over = top < Math.max(12 * d, spots[HEAD].top * 0.55f); if (!goes()) { FeedBar.white(over); return; }
        if (cleared) return; if (over && !end) return; cleared = true; FeedBar.white(false); if (over) Health.problem(ID, ICONS, "The clock and the icons may be hard to see while the Workspace closes"); else Health.solved(ID, ICONS);
    }
    private void put(boolean end) throws Throwable {
        SurfaceControl.Transaction t = new SurfaceControl.Transaction(); SurfaceControl own = root; if (own != null && !Layers.valid(own)) own = null;
        if (way == GONE) { FeedBar.white(false); if (own != null) Layers.alpha(t, own, unit(fade)); if (end && own != null) Layers.place(t, own, 3 * w, 0); }
        else if (way == OPEN && end && own != null) { Layers.place(t, own, 0, 0); if (box != null) Layers.show(t, box, false); mine = false; }
        else if (box != null) {
            if (!mine) { mine = true; if (live[0] == null) mirrors(); if (own != null) Layers.place(t, own, 3 * w, 0); Layers.show(t, box, true); Layers.fast(t, shape, true); }
            float P = Math.max(0, p), Q = Math.max(0, q), wide = Math.max(P, Q), over = P <= 1 ? P : 1 + (P - 1) * 0.6f; float l = mix(from.left, 0, P) + x, r = mix(from.right, w, P) + x, a = mix(from.top, 0, Q) + y, b = mix(from.bottom, h, Q) + y, bw = r - l, bh = b - a; float tone = ease(P / (way == FOLD && grip ? 0.14f : 0.5f));
            bar(a, end); Layers.alpha(t, scrim, 0.4f * unit(wide)); float corner = Math.min(mix(round, sRound, unit(arc ? P * 2.2f : P)), Math.min(bw, bh) / 2); if (P >= 1 && Q >= 1 && x == 0 && y == 0) corner = 0;
            Layers.box(t, shape, l, a, bw, bh, corner); Layers.color(t, shape, blend(ink, 0xff000000, tone)); Layers.alpha(t, box, goes() ? bye : 1); Layers.alpha(t, shape, end && way != OPEN && wide < 0.004f ? 0 : grip ? mix(clear, 1, ease(wide / 0.08f)) : 1);
            float sx = P > 1 ? over : mix(P * P, P, 0.5f), sy = Q > 1 ? Q : mix(Q * Q, Q, 0.5f), seen = grip || arc ? ease((wide - 0.02f) / 0.08f) : 1; int dot = blend(dots, 0xff2e3138, tone);
            for (int i = 0; i < 5; i++) {
                Rect to = spots[i]; float sw = to.width(), sh = to.height(), small = Math.max(3.5f * d, sw / w * from.width() * 0.6f), low = Math.max(3.5f * d, sh / h * from.height() * 0.6f), pw = sx >= 1 ? sw * sx : mix(Math.min(small, 14 * d), sw, sx), ph = sy >= 1 ? sh * sy : mix(Math.min(low, 14 * d), sh, sy); pw = Math.min(pw, Math.max(2, bw)); ph = Math.min(ph, Math.max(2, bh));
                float cx = mix(from.left + to.exactCenterX() / w * from.width(), to.exactCenterX(), over) + x, cy = mix(from.top + to.exactCenterY() / h * from.height(), to.exactCenterY(), Q) + y, turn = Math.min(mix(Math.min(pw, ph) / 2, rounds[i], unit(Math.min(sx, sy))), Math.min(pw, ph) / 2);
                Layers.box(t, tile[i], cx - pw / 2, cy - ph / 2, pw, ph, turn); Layers.color(t, tile[i], dot); Layers.alpha(t, tile[i], seen);
                if (live[i] != null) part(t, live[i], to, cx, cy, pw, ph, turn, ease(e[i] / 0.6f), 1 + 0.10f * (1 - ease(e[i])));
            }
            if (live[HEAD] != null) {

                Rect to = spots[HEAD]; float n = ease(e[HEAD]), k = bw / w, g = (0.94f + 0.06f * n) * k, cx = to.exactCenterX() / w * bw, cy = to.exactCenterY() / h * bh + (1 - n) * 18 * d * k;
                part(t, live[HEAD], to, cx, cy, to.width() * g, to.height() * g, 0, n * unit((Math.min(P, Q) - 0.6f) / 0.3f), 1);
                if (goes() && !lined) { lined = true; if (sLine == shape) Health.solved(ID, "Line at the top"); else Health.problem(ID, "Line at the top", "A dark strip shows at the top while the Workspace closes over a light app"); }
            }
            if (knob != null) {
                float want = way == PULLED || way == SHUT || way == FOLD ? 1 - ease((P - 0.3f) / 0.4f) : way == CORNER ? 1 - ease(wide / 0.3f) : 0; ride += Math.max(-0.09f, Math.min(0.09f, want - ride)); if (arc) { float in = mix(3 * d, 8 * d, ease(P / 0.08f)), big = (CURVE + TAIL + THICK) * d, k = unit((Math.min(bw, bh) - 2 * in) / big); Layers.scale(t, knob, Math.max(0.01f, k)); Layers.place(t, knob, side < 0 ? l + in : r - in - big * k, a + in); Layers.alpha(t, knob, unit(ride) * 0.92f * unit(k * 1.6f - 0.3f)); } else { float kh = Math.min(mix(from.height() * 0.8f, 44 * d, ease(P / 0.2f)), Math.max(2, bh - 16 * d)), kw = 5 * d, in = mix(from.width() / 2 - kw / 2, 8 * d, ease(P / 0.06f)), to = Math.max(a + kh / 2 + 8 * d, Math.min(b - kh / 2 - 8 * d, way == PULLED || way == SHUT ? fingerY : (a + b) / 2)); if (knobY < 0) knobY = to; knobY += (to - knobY) * 0.35f;
                Layers.box(t, knob, side < 0 ? l + in : r - in - kw, knobY - kh / 2, kw, kh, kw / 2); Layers.color(t, knob, 0xffffffff); Layers.alpha(t, knob, unit(ride) * 0.92f); }
            }
            if (end && goes()) Layers.show(t, box, false);
        } else if (own != null && way == OPEN) Layers.place(t, own, 0, 0);
        final SurfaceControl[] was = old; old = null; if (was != null) for (SurfaceControl s : was) if (s != null) Layers.remove(t, s);
        Layers.vsync(t); t.apply(); t.close(); final Runnable now = taken; taken = null; if (now != null) now.run();
    }

    private void part(SurfaceControl.Transaction t, SurfaceControl s, Rect of, float cx, float cy, float pw, float ph, float turn, float a, float close) throws Throwable {
        if (a <= 0.003f) { Layers.alpha(t, s, 0); return; } float k = Math.max(pw / of.width(), ph / of.height()) * close; int cw = Math.min(of.width(), Math.round(pw / k)), ch = Math.min(of.height(), Math.round(ph / k)), l = of.left + (of.width() - cw) / 2, up = of.top + (of.height() - ch) / 2;
        int in = turn > 0 ? 1 : 0;
        Layers.crop(t, s, l + in, up + in, l + cw - in, up + ch - in); Layers.scale(t, s, k); Layers.place(t, s, cx - (l + cw / 2f) * k, cy - (up + ch / 2f) * k); Layers.round(t, s, turn / k); Layers.alpha(t, s, a);
    }

    private void pace(long now) {
        if (frames < 8) return; int fps = Math.round(frames * 1e9f / Math.max(1, now - first)); if (way != PULLED && way != HELD && way != SHUT) rate(fps);
    }
    private static int sSlow;
    private static void rate(int fps) {
        if (fps >= 80) { if (sSlow >= 3) Health.solved(ID, "Frame rate"); sSlow = 0; return; } if (++sSlow < 3) return;
        try { android.view.Display on = ((android.view.WindowManager) PixelKit.sContext.getSystemService(android.content.Context.WINDOW_SERVICE)).getDefaultDisplay(); float best = 0; for (android.view.Display.Mode m : on.getSupportedModes()) best = Math.max(best, m.getRefreshRate());
            if (best > 100 && on.getRefreshRate() > 100 && !((android.os.PowerManager) PixelKit.sContext.getSystemService(android.content.Context.POWER_SERVICE)).isPowerSaveMode()) Health.problem(ID, "Frame rate", "The Workspace moves at " + fps + " pictures a second on a " + Math.round(best) + " Hz screen");
        } catch (Throwable t) { Health.caught(t); }
    }

    private boolean quick;
    void fast(final long time) { sHost.hands().post(new Runnable() { @Override public void run() { quick(true); sHost.hands().postDelayed(new Runnable() { @Override public void run() { if (!running) quick(false); } }, time); } }); }
    private void quick(boolean on) { SurfaceControl s = root; if (s == null || on == quick || !Layers.valid(s)) return; quick = on; try { SurfaceControl.Transaction t = new SurfaceControl.Transaction(); Layers.fast(t, s, on); t.apply(); t.close(); } catch (Throwable t) { Health.caught(t); } }
    void vanish() { FeedBar.white(false); sHost.hands().post(new Runnable() { @Override public void run() { try { running = false; Choreographer.getInstance().removeFrameCallback(DeskFly.this); SurfaceControl.Transaction t = new SurfaceControl.Transaction(); if (box != null) Layers.show(t, box, false); if (root != null && Layers.valid(root)) Layers.place(t, root, 3 * w, 0); t.apply(); t.close(); } catch (Throwable t) { Health.caught(t); } } }); }
    void end() { sHost.hands().postDelayed(new Runnable() { @Override public void run() {
        root = null; running = false; Choreographer.getInstance().removeFrameCallback(DeskFly.this); if (box == null) return; try { SurfaceControl.Transaction t = new SurfaceControl.Transaction(); if (whole != null) Layers.remove(t, whole); whole = null; for (SurfaceControl s : live) if (s != null) Layers.remove(t, s); for (SurfaceControl s : tile) if (s != null) Layers.remove(t, s); if (sheet != null) Layers.remove(t, sheet); if (inside != null) Layers.remove(t, inside); sheet = inside = null; if (knob != null) Layers.remove(t, knob); knob = null; Layers.remove(t, scrim); Layers.remove(t, shape); Layers.remove(t, box); t.apply(); t.close(); box = null; java.util.Arrays.fill(live, null); java.util.Arrays.fill(tile, null); } catch (Throwable t) { Health.caught(t); }
    } }, 60); }

    static final class Layers {
        private static Method sPlace, sMatrix, sAlpha, sRoundM, sCrop, sLine, sId, sColor, sLayer, sParent, sShow, sHide, sRemove, sRate, sPick; private static int sHigh, sUsual; private static boolean sRateSaid;
        private static synchronized void ready() throws Throwable {
            if (sMatrix != null) return; Class<?> t = SurfaceControl.Transaction.class, s = SurfaceControl.class; sPlace = t.getMethod("setPosition", s, float.class, float.class); sAlpha = t.getMethod("setAlpha", s, float.class); sRoundM = t.getMethod("setCornerRadius", s, float.class); sCrop = t.getMethod("setCrop", s, Rect.class); sLine = t.getMethod("setFrameTimelineVsync", long.class); sId = Choreographer.class.getMethod("getVsyncId"); sColor = t.getMethod("setColor", s, float[].class); sLayer = t.getMethod("setLayer", s, int.class); sParent = t.getMethod("reparent", s, s); sShow = t.getMethod("show", s); sHide = t.getMethod("hide", s); sRemove = t.getMethod("remove", s);
            try { sRate = t.getMethod("setFrameRateCategory", s, int.class, boolean.class); sPick = t.getMethod("setFrameRateSelectionStrategy", s, int.class); sHigh = android.view.Surface.class.getField("FRAME_RATE_CATEGORY_HIGH").getInt(null); sUsual = android.view.Surface.class.getField("FRAME_RATE_CATEGORY_DEFAULT").getInt(null); } catch (Throwable x) { sRate = null; if (!sRateSaid) { sRateSaid = true; Health.problem(ID, "Frame rate", "The Workspace may move at less than the screen's full rate: " + x); } }
            sMatrix = t.getMethod("setMatrix", s, float.class, float.class, float.class, float.class);
        }
        static SurfaceControl make(String name, boolean color, SurfaceControl in) throws Throwable { Object b = Class.forName("android.view.SurfaceControl$Builder").getConstructor().newInstance(); Xp.callMethod(b, "setName", name); Xp.callMethod(b, color ? "setColorLayer" : "setContainerLayer"); Xp.callMethod(b, "setParent", in); return (SurfaceControl) Xp.callMethod(b, "build"); }

        static SurfaceControl picture(String name, SurfaceControl in, android.graphics.Bitmap b) throws Throwable {
            Object of = Class.forName("android.view.SurfaceControl$Builder").getConstructor().newInstance(); Xp.callMethod(of, "setName", name); Xp.callMethod(of, "setParent", in); Xp.callMethod(of, "setBufferSize", b.getWidth(), b.getHeight()); Xp.callMethod(of, "setFormat", android.graphics.PixelFormat.TRANSLUCENT); SurfaceControl s = (SurfaceControl) Xp.callMethod(of, "build");
            android.graphics.Bitmap hard = b.copy(android.graphics.Bitmap.Config.HARDWARE, false); Object buffer = android.graphics.Bitmap.class.getMethod("getHardwareBuffer").invoke(hard); SurfaceControl.Transaction t = new SurfaceControl.Transaction(); SurfaceControl.Transaction.class.getMethod("setBuffer", SurfaceControl.class, Class.forName("android.hardware.HardwareBuffer")).invoke(t, s, buffer); t.apply(); t.close(); b.recycle(); return s;
        }

        static SurfaceControl[] stills(SurfaceControl of, SurfaceControl in, SurfaceControl frame, int w, int h) throws Throwable {
            Class<?> k = null; for (String c : new String[]{"android.window.ScreenCaptureInternal", "android.window.ScreenCapture"}) if (k == null) try { k = Class.forName(c); } catch (ClassNotFoundException other) { k = null; } if (k == null) throw new ClassNotFoundException("ScreenCapture");
            Object ask = Class.forName(k.getName() + "$LayerCaptureArgs$Builder").getConstructor(SurfaceControl.class).newInstance(of); Xp.callMethod(ask, "setSourceCrop", new Rect(0, 0, w, h)); Xp.callMethod(ask, "setChildrenOnly", false);
            try { Xp.callMethod(ask, "setSecureContentPolicy", 1); } catch (Throwable older) { Xp.callMethod(ask, "setCaptureSecureLayers", true); } try { Xp.callMethod(ask, "setPreserveDisplayColors", true); } catch (Throwable older) { sSaid = String.valueOf(older); }
            Object shot = Xp.callStaticMethod(k, "captureLayers", Xp.callMethod(ask, "build")), buffer = shot == null ? null : Xp.callMethod(shot, "getHardwareBuffer"); if (buffer == null) throw new IllegalStateException("no picture");
            boolean secret = Boolean.TRUE.equals(Xp.callMethod(shot, "containsSecureLayers")); android.graphics.ColorSpace colors = (android.graphics.ColorSpace) Xp.callMethod(shot, "getColorSpace"); SurfaceControl[] all = new SurfaceControl[PARTS]; SurfaceControl.Transaction t = new SurfaceControl.Transaction();
            try {
                for (int i = 0; i < PARTS; i++) {
                    Object b = Class.forName("android.view.SurfaceControl$Builder").getConstructor().newInstance(); Xp.callMethod(b, "setName", "PixelSuiteDesk still " + i); Xp.callMethod(b, "setParent", i == HEAD ? frame : in); Xp.callMethod(b, "setBufferSize", w, h); Xp.callMethod(b, "setFormat", android.graphics.PixelFormat.TRANSLUCENT); SurfaceControl s = all[i] = (SurfaceControl) Xp.callMethod(b, "build");
                    SurfaceControl.Transaction.class.getMethod("setBuffer", SurfaceControl.class, Class.forName("android.hardware.HardwareBuffer")).invoke(t, s, buffer); if (colors != null) Xp.callMethod(t, "setColorSpace", s, colors); if (secret) Xp.callMethod(t, "setSecure", s, true); layer(t, s, 10 + i); alpha(t, s, 0); show(t, s, true);
                }
                t.apply();
            } catch (Throwable x) { gone(all); throw x; } finally { t.close(); Xp.callMethod(buffer, "close"); } return all;
        }
        private static String sSaid;
        static void gone(SurfaceControl[] all) { try { SurfaceControl.Transaction t = new SurfaceControl.Transaction(); for (SurfaceControl s : all) if (s != null) remove(t, s); t.apply(); t.close(); } catch (Throwable x) { Health.caught(x); } }
        static boolean valid(SurfaceControl s) { return Boolean.TRUE.equals(Xp.callMethod(s, "isValid")); }
        static void place(SurfaceControl.Transaction t, SurfaceControl s, float x, float y) throws Throwable { ready(); sPlace.invoke(t, s, x, y); }
        static void scale(SurfaceControl.Transaction t, SurfaceControl s, float k) throws Throwable { ready(); sMatrix.invoke(t, s, k, 0f, 0f, k); }
        static void alpha(SurfaceControl.Transaction t, SurfaceControl s, float a) throws Throwable { ready(); sAlpha.invoke(t, s, Math.max(0, Math.min(1, a))); }
        static void round(SurfaceControl.Transaction t, SurfaceControl s, float r) throws Throwable { ready(); sRoundM.invoke(t, s, Math.max(0, r)); }
        static void crop(SurfaceControl.Transaction t, SurfaceControl s, int l, int up, int r, int b) throws Throwable { ready(); sCrop.invoke(t, s, new Rect(l, up, r, b)); }
        static void color(SurfaceControl.Transaction t, SurfaceControl s, int c) throws Throwable { ready(); sColor.invoke(t, s, new float[]{((c >> 16) & 255) / 255f, ((c >> 8) & 255) / 255f, (c & 255) / 255f}); }
        static void layer(SurfaceControl.Transaction t, SurfaceControl s, int z) throws Throwable { ready(); sLayer.invoke(t, s, z); }
        static void under(SurfaceControl.Transaction t, SurfaceControl s, SurfaceControl in) throws Throwable { ready(); sParent.invoke(t, s, in); }
        static void show(SurfaceControl.Transaction t, SurfaceControl s, boolean on) throws Throwable { ready(); (on ? sShow : sHide).invoke(t, s); }
        static void remove(SurfaceControl.Transaction t, SurfaceControl s) throws Throwable { ready(); sRemove.invoke(t, s); }
        static void box(SurfaceControl.Transaction t, SurfaceControl s, float x, float y, float w, float h, float r) throws Throwable { crop(t, s, 0, 0, Math.max(1, Math.round(w)), Math.max(1, Math.round(h))); place(t, s, x, y); round(t, s, r); }
        static void fast(SurfaceControl.Transaction t, SurfaceControl s, boolean on) throws Throwable { ready(); if (sRate == null) return; sRate.invoke(t, s, on ? sHigh : sUsual, false); sPick.invoke(t, s, on ? 1 : 0); }
        static void vsync(SurfaceControl.Transaction t) throws Throwable { ready(); long id = (Long) sId.invoke(Choreographer.getInstance()); if (id > 0) sLine.invoke(t, id); }
    }
}
