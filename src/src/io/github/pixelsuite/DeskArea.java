package io.github.pixelsuite;

import android.graphics.Path;
import android.graphics.RectF;

final class DeskArea {
    static final String GRIPS = PixelKit.PREFIX + "desk_drag", ARCS = PixelKit.PREFIX + "desk_arc", GRIP_AT = PixelKit.PREFIX + "desk_grip_at", GRIP_SIZE = PixelKit.PREFIX + "desk_grip_size", GRIP_CLEAR = PixelKit.PREFIX + "desk_grip_clear";
    static final String[] KEYS = {PixelDesk.KEY, GRIPS, GRIP_AT, GRIP_SIZE, GRIP_CLEAR, ARCS}; static final int[] FIRST = {0, 0, 42, 35, 20, 0};
    static final int NONE = 0, CORNER = 1, BOTTOM = 2, SIDE = 3, GRIP = 4, ARC = 5; interface Reader { int of(String key, int first); }

    final int how, grips, arcs; final float sense = 0.5f, at, size, clear;
    DeskArea(Reader r) {
        int[] v = new int[KEYS.length]; for (int i = 0; i < v.length; i++) v[i] = r.of(KEYS[i], FIRST[i]); how = v[0] == 0 ? 0 : 4; grips = how != 0 ? Math.max(0, Math.min(3, v[1])) : 0; at = part(v[2]); size = part(v[3]); clear = part(v[4]);
        arcs = how != 0 ? Math.max(0, Math.min(3, v[5])) | corners(v[0]) : 0;
    }

    static int corners(int saved) { return saved > 0 && saved < 4 ? saved : 0; }
    boolean same(DeskArea o) { return how == o.how && grips == o.grips && arcs == o.arcs && at == o.at && size == o.size && clear == o.clear; }
    private static float part(int v) { return v <= 1 ? 0 : Math.min(1, v / 100f); }
    boolean none() { return grips == 0 && arcs == 0; }

    RectF grip(int side, float w, float h, float d) { float tall = (46 + 110 * size) * d, y = h * (0.12f + 0.76f * at), wide = 5 * d, in = 3.5f * d; y = Math.max(tall / 2 + 40 * d, Math.min(h - tall / 2 - 40 * d, y)); return side < 0 ? new RectF(w - in - wide, y - tall / 2, w - in, y + tall / 2) : new RectF(in, y - tall / 2, in + wide, y + tall / 2); }

    RectF lit(int side, float w, float h, float d) { RectF g = grip(side, w, h, d); float wide = 11 * d, in = 4 * d; if (side < 0) { g.right = w - in; g.left = g.right - wide; } else { g.left = in; g.right = in + wide; } g.top -= 7 * d; g.bottom += 7 * d; return g; }
    boolean gripped(int side) { return (grips & (side < 0 ? 1 : 2)) != 0; }

    boolean arced(int side) { return (arcs & (side < 0 ? 1 : 2)) != 0; }
    private static float sBend;
    static float bend(float d) { if (sBend == 0) { android.content.res.Resources r = android.content.res.Resources.getSystem(); float most = 0; for (String n : new String[]{"rounded_corner_radius_bottom", "rounded_corner_radius"}) { int id = r.getIdentifier(n, "dimen", "android"); if (most == 0 && id != 0) most = r.getDimension(id); } sBend = Math.max(30 * d, Math.min(64 * d, most)); } return sBend; }

    float curve(float d, float lit) { return (24 + 122 * size + 14 * lit) * d; }

    static float room(float in, float r, float len) { return r + tail(in, r, len); }
    private static float tail(float in, float r, float len) { return Math.max(0, (len - quarter(in, r)) / 2); }
    private static float quarter(float in, float r) { return Math.max(1, r - in) * (float) Math.PI / 2; }

    static Path arc(int side, float w, float h, float in, float r, float len) {
        Path p = new Path(); float x = side < 0 ? w : 0, s = side < 0 ? -1 : 1, q = Math.max(1, r - in), tail = tail(in, r, len), deg = Math.min(90, (float) Math.toDegrees(len / q)); if (tail > 0) { p.moveTo(x + s * (r + tail), h - in); p.lineTo(x + s * r, h - in); }
        RectF o = side < 0 ? new RectF(x - r - q, h - r - q, x - r + q, h - r + q) : new RectF(r - q, h - r - q, r + q, h - r + q); p.arcTo(o, 90 + s * (45 - deg / 2), s * deg, tail <= 0); if (tail > 0) p.lineTo(x + s * in, h - r - tail); return p;
    }

    RectF bud(int side, float w, float h, float d) { float r = bend(d), q = (r - 9.5f * d) * 0.7071f, x = side < 0 ? w - r + q : r - q, y = h - r + q, half = 5.5f * d; return new RectF(x - half, y - half, x + half, y + half); }

    private boolean onArc(float in, float up, float d) {
        float r = bend(d), at = 6 * d, len = curve(d, 0), most = Math.max(len + 24 * d, 56 * d), tail = tail(at, r, most); if (in < -d || up < -d) return false; if (in >= r || up >= r) return Math.min(in, up) <= 22 * d && Math.max(in, up) <= r + tail;
        double half = Math.min(1.6, most / 2 / Math.max(1, r - at)); return Math.hypot(r - in, r - up) >= r - 26 * d && Math.abs(Math.atan2(r - up, r - in) - Math.PI / 4) <= half;
    }

    void holds(int side, boolean arc, float w, float h, float d, android.graphics.Region out) {
        if (!arc) { RectF g = grip(side, w, h, d); int in = Math.round(32 * d); out.set(side < 0 ? Math.round(w) - in : 0, Math.round(g.top - 26 * d), side < 0 ? Math.round(w) : in, Math.round(g.bottom + 26 * d)); return; }
        out.setEmpty(); int all = Math.round(bend(d) + tail(6 * d, bend(d), curve(d, 0) + 24 * d)) + 2, step = Math.max(2, Math.round(2 * d)), wide = Math.round(w), high = Math.round(h);
        for (int up = 0; up < all; up += step) { int from = -1; for (int in = 0; in <= all + step; in += step) { boolean on = in <= all && onArc(in + step / 2f, up + step / 2f, d); if (on && from < 0) from = in; else if (!on && from >= 0) { out.op(side < 0 ? wide - in : from, high - up - step, side < 0 ? wide - from : in, high - up, android.graphics.Region.Op.UNION); from = -1; } } }
    }

    int zone(float x, float y, float w, float h, float d) {
        int side = x > w / 2 ? -1 : 1; float in = side < 0 ? w - x : x, up = h - y;
        if (gripped(side)) { RectF g = grip(side, w, h, d); if (in <= 32 * d && y > g.top - 26 * d && y < g.bottom + 26 * d) return side * GRIP; }
        if (arced(side) && onArc(in, up, d)) return side * ARC;
        return NONE;
    }
    float far() { return 30 - 22 * sense; }
    private boolean fits(int zone, float in, float up, boolean bar) {
        if (in <= 0) return false; switch (Math.abs(zone)) {
            case BOTTOM: return up >= in * (0.28f - 0.08f * sense) && up <= in * (1.4f + sense);
            case SIDE: return up >= in * (0.5f - 0.16f * sense) && up <= in * (2.9f + sense);
            case CORNER: return (up > 0 && in < up * (bar ? 7 : 2.4f + 2.6f * sense) || bar && up > -8 && in > 36) && up < in * ((bar ? 2.6f : 2.2f) + 1.2f * sense);
            default: return false;
        }
    }

    int decide(int zone, float in, float up, boolean bar) {
        float far = (float) Math.hypot(in, up), need = far(); if (far < 7) return 0; if (fits(zone, in, up, bar)) return far >= need ? 1 : 0;
        switch (Math.abs(zone)) {
            case BOTTOM: return far > 14 ? 2 : 0;
            case SIDE: return far > (in > 0 && up > 0 && up < in ? 16 : 9) ? 2 : 0;

            case CORNER: return far > (in <= 0 || up <= 0 && !bar || up > in * 5 ? 12 : Math.max(18, need + 4)) ? 2 : 0;
            default: return 0;
        }
    }

    int closes(int zone, float in, float up, boolean bar) {
        float far = (float) Math.hypot(in, up); switch (Math.abs(zone)) {
            case GRIP: return in > 10 && in > Math.abs(up) * 0.7f ? 1 : far > 16 ? 2 : 0;
            case ARC: return far < 8 ? 0 : in > 5 && up > -8 && in > up * 0.25f ? 1 : far > 16 ? 2 : 0;
            default: return decide(zone, in, up, bar);
        }
    }

    boolean shuts(int zone, float in, float up, float inwards, float upwards, boolean bar) { return Math.abs(zone) >= GRIP ? in > 8 && inwards > 260 && inwards > Math.abs(upwards) * (Math.abs(zone) == GRIP ? 0.7f : 0.3f) : flick(zone, in, up, inwards, upwards, bar); }

    boolean flick(int zone, float in, float up, float inwards, float upwards, boolean bar) { return Math.hypot(in, up) >= Math.max(6, far() * 0.45f) && fits(zone, in, up, bar) && Math.hypot(inwards, upwards) > 260 - 120 * sense && inwards > 0 && upwards < inwards * 1.9f && fits(zone, inwards, upwards, bar); }

    abstract static class Wait {
        private final java.util.ArrayList<android.view.MotionEvent> kept = new java.util.ArrayList<android.view.MotionEvent>(); private int zone, says; private float x, y; private boolean playing;
        abstract DeskArea area(); abstract float[] screen(); abstract boolean busy(); boolean takes(int zone) { return true; }   boolean mine(float x, float y, boolean free) { return free; } void missed(int side) { }   boolean open() { return false; } private boolean shut; private int says(DeskArea a, float in, float up, boolean bar) { return shut ? a.closes(zone, in, up, bar) : a.decide(zone, in, up, bar); }
        void hook(final java.lang.reflect.Method m, final PixelKit.Kit k) {
            m.setAccessible(true); final PixelKit.Call c = new PixelKit.Call() { @Override public void run(Xp.Param p) throws Throwable { if (!playing && p.args[0] instanceof android.view.MotionEvent && holds(m, p.thisObject, (android.view.MotionEvent) p.args[0])) p.setResult(null); } };
            if (k != null) k.on(m, c, null); else if (Xp.hookMethod(m, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { try { c.run(p); } catch (Throwable t) { forget(); zone = 0; Health.problem("PixelDesk", "Home swipe", String.valueOf(t)); } } }) == null) throw new IllegalStateException(m.getName() + " can't be hooked");
        }
        private boolean holds(java.lang.reflect.Method m, Object to, android.view.MotionEvent e) throws Throwable {
            int what = e.getActionMasked(); boolean end = what == android.view.MotionEvent.ACTION_UP || what == android.view.MotionEvent.ACTION_CANCEL;
            if (what == android.view.MotionEvent.ACTION_DOWN) { forget(); x = e.getRawX(); y = e.getRawY(); says = 0; DeskArea a = area(); zone = 0; shut = open(); boolean free = !busy(); if (a != null && !a.none()) { float[] s = screen(); int z = a.zone(x, y, s[0], s[1], s[2]); if (z != 0 && takes(Math.abs(z)) && (shut || Math.abs(z) >= GRIP ? mine(x, y, free) : free)) zone = z; } }
            if (zone == 0 || says == 2) return false; if (says == 0 && Math.abs(zone) >= GRIP && !shut) says = 1; if (says == 1) { forget(); if (end) { if (what == android.view.MotionEvent.ACTION_UP && Math.abs(zone) < GRIP) missed(zone < 0 ? -1 : 1); zone = 0; } return true; }
            float[] s = screen(); kept.add(android.view.MotionEvent.obtain(e)); float in = (e.getRawX() - x) * (zone < 0 ? -1 : 1) / s[2], up = (y - e.getRawY()) / s[2];
            if (end) { DeskArea a = area(); if (what == android.view.MotionEvent.ACTION_CANCEL || Math.hypot(in, up) < 8 || a != null && flicked(a, in, up, y > s[1] - 34 * s[2], s[2])) { forget(); zone = 0; return true; } }
            else { if (what != android.view.MotionEvent.ACTION_DOWN) { DeskArea a = area(); says = a == null || e.getPointerCount() > 1 ? 2 : says(a, in, up, y > s[1] - 34 * s[2]); if (says == 0 && e.getEventTime() - e.getDownTime() > 1500) says = 2; } if (says != 2) return true; }
            playing = true; try { for (android.view.MotionEvent one : new java.util.ArrayList<android.view.MotionEvent>(kept)) m.invoke(to, one); } finally { playing = false; forget(); says = 2; if (end) zone = 0; } return true;
        }
        private boolean flicked(DeskArea a, float in, float up, boolean bar, float d) {
            android.view.MotionEvent last = kept.get(kept.size() - 1), first = last; for (android.view.MotionEvent e : kept) if (last.getEventTime() - e.getEventTime() <= 60) { first = e; break; } float ms = Math.max(1, last.getEventTime() - first.getEventTime());
            if (shut) return a.shuts(zone, in, up, (last.getRawX() - first.getRawX()) * (zone < 0 ? -1 : 1) / d * 1000 / ms, (first.getRawY() - last.getRawY()) / d * 1000 / ms, bar);
            return a.flick(zone, in, up, (last.getRawX() - first.getRawX()) * (zone < 0 ? -1 : 1) / d * 1000 / ms, (first.getRawY() - last.getRawY()) / d * 1000 / ms, bar);
        }
        private void forget() { for (android.view.MotionEvent e : kept) e.recycle(); kept.clear(); }
    }
}
