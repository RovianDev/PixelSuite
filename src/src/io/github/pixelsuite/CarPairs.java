package io.github.pixelsuite;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;

import java.util.ArrayList;
import java.util.List;

final class CarPairs extends CarPage {
    private static java.lang.ref.WeakReference<CarPairs> sShown; private static final String[] SIZES = {"Small", "Normal", "Large"}, SIDES = {"Left", "Right"}, UPRIGHT = {"Top", "Bottom"};
    private ArrayList<AutoPairs.Pair> all = new ArrayList<AutoPairs.Pair>(); private AutoPairs.Pair now; private int side; private List<String> pins = new ArrayList<String>(); private boolean first = true, removing;
    private final CarStudio.Go tall = spring(1, 200, 26), more = spring(0, 210, 27), size = spring(1, 320, 30), pin = spring(0, 320, 30), which = spring(0, 320, 30), ring = spring(1, 300, 24), sure = spring(0, 300, 30); private final java.util.HashMap<String, CarStudio.Go> marks = new java.util.HashMap<String, CarStudio.Go>();
    CarPairs(Context c, CarStudio.Page page, int text, int soft, int accent, int card) { super(c, page, text, soft, accent, card, "Two apps side by side in your car. Pick a pair, or make a new one."); }

    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); sShown = new java.lang.ref.WeakReference<CarPairs>(this); getContext().getContentResolver().registerContentObserver(Settings.Secure.getUriFor(AutoPairs.KEY), false, saved); getContext().getContentResolver().registerContentObserver(Settings.Secure.getUriFor(AutoPins.KEY), false, saved); }
    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); if (sShown != null && sShown.get() == this) sShown = null; getContext().getContentResolver().unregisterContentObserver(saved); }
    private long wrote; private final android.database.ContentObserver saved = new android.database.ContentObserver(main) { @Override public void onChange(boolean self) { if (android.os.SystemClock.uptimeMillis() - wrote > 1500) load(); } };
    static void ready() { CarPairs p = sShown == null ? null : sShown.get(); if (p != null && p.isAttachedToWindow()) p.apps(); }

    static void side(int i) { CarPairs p = sShown == null ? null : sShown.get(); if (p != null) { p.side = i; p.which.to = i; p.kick(); } }

    static void moved(AutoPairs.Pair q) { CarPairs p = sShown == null ? null : sShown.get(); if (p == null || p.now == null || p.now.id != q.id) return; p.now.a = q.a; p.now.b = q.b; p.now.at = q.at; p.wrote = android.os.SystemClock.uptimeMillis(); if (q.id != 0) CarStudio.livePairs(p.all); p.kick(); }

    @Override void load() {
        all = AutoPairs.read(getContext()); pins = AutoPins.list(getContext()); if (pins == null) pins = CarStudio.usual(); if (now != null && now.id != 0) { AutoPairs.Pair same = AutoPairs.by(all, now.id); now = same; } CarStudio.livePairs(all); if (phone.isEmpty()) return;
        if (now == null) { now = all.isEmpty() ? fresh() : all.get(0); side = 0; } targets(first); show(first ? -1 : -2); first = false; requestLayout(); kick();
    }
    private AutoPairs.Pair fresh() { AutoPairs.Pair p = new AutoPairs.Pair(); return p; }
    private boolean draft() { return now != null && now.id == 0; } private int cells() { return 1 + all.size(); }
    private void targets(boolean snap) { tall.to = (cells() + COLUMNS - 1) / COLUMNS; more.to = now != null && !draft() ? 1 : 0; if (now != null) { size.to = now.text; pin.to = pins.contains(AutoPins.PHONE_APP + now.key()) ? 1 : 0; } which.to = side; if (snap) for (CarStudio.Go g : new CarStudio.Go[]{tall, more, size, pin, which}) g.snap(g.to); }
    private void show(int fresh) { if (now != null) CarStudio.split(now, side, fresh); }
    private void keep() { wrote = android.os.SystemClock.uptimeMillis(); CarStudio.livePairs(all); save(AutoPairs.command(all), "Pairs", this::load); }
    private boolean allowed() { if (page.allowed(AutoPairs.KEY)) return true; page.locked(); return false; }

    private float top() { return 38 * d; } private float listHigh() { return (tall.v * CELL + 22) * d; } private float moreTop() { return top() + listHigh() + 18 * d; } private float moreHigh() { return (38 + 4 * ROW + 14 + 18) * d * more.v; } private float appsTop() { return moreTop() + moreHigh() + 42 * d; }
    @Override float high() { return appsTop() + gridHigh(phone.size()) + 10 * d; }
    private static boolean upright() { return CarStudio.upright(); }

    @Override void paint(Canvas c, float w) {
        title(c, "Your pairs", 20 * d); write(c, all.size() + " / " + AutoPairs.MOST, w - 18 * d, 20 * d, 13, soft, false, Paint.Align.RIGHT); card(c, top(), top() + listHigh()); c.save(); c.clipRect(0, top(), w, top() + listHigh());
        for (int i = 0; i < cells(); i++) {
            float x = cellX(i), y = cellY(top(), i); if (!shown(y)) continue; Cell what = new Cell(0, i); float down = what.equals(pressed) ? press.v : 0; boolean mine = i == 0 ? draft() : now != null && all.get(i - 1).id == now.id; int col = mine ? accent : text;
            if (mine) { line.setColor(accent); line.setStrokeWidth(2.4f * d); c.drawCircle(x, y, (24 + 4.5f * ring.v) * d, line); } if (i == 0) { dashes(c, x, y, 23 * d * (1 - .1f * down), fade(mine ? accent : soft, mine ? 1 : .7f)); write(c, I18n.cs("New"), x, y + 36 * d, 11.5f, col, mine, Paint.Align.CENTER); continue; }
            AutoPairs.Pair p = all.get(i - 1); CarStudio.App a = CarStudio.pin(AutoPins.PHONE_APP + p.key()); app(c, a, a == null ? "" : a.name, x, y, 48, what, col);
        } c.restore();
        if (more.v > .01f) { float t = moreTop(), a = Math.max(0, Math.min(1, more.v * 1.4f - .4f)); int s = a < 1 ? c.saveLayerAlpha(0, t - 6 * d, w, t + moreHigh(), Math.round(255 * a)) : c.save(); c.clipRect(0, t - 6 * d, w, t + moreHigh()); more(c, w, t); c.restoreToCount(s); }
        float t = appsTop(); title(c, draft() ? "Pick two apps" : "Change an app", t - 21 * d); pick(c, upright() ? UPRIGHT : SIDES, w - 10 * d, t - 21 * d, which.v, 1); card(c, t, t + gridHigh(phone.size()));
        for (int i = 0; i < phone.size(); i++) {
            float x = cellX(i), y = cellY(t, i); if (!shown(y)) continue; CarStudio.App a = phone.get(i); app(c, a, a.name, x, y, 48, new Cell(1, i), text); boolean on = now != null && a.key.equals(side == 0 ? now.a : now.b), other = now != null && a.key.equals(side == 0 ? now.b : now.a);
            CarStudio.Go m = marks.get(a.key); if (m == null) { if (!on) { if (other) half(c, x + 17 * d, y - 17 * d); continue; } marks.put(a.key, m = spring(first ? 1 : 0, 300, 22)); } if (m.to != (on ? 1 : 0)) { m.to = on ? 1 : 0; post(this::kick); } check(c, x + 17 * d, y - 17 * d, 9.5f * d * m.v); if (other && m.v < .1f) half(c, x + 17 * d, y - 17 * d);
        }
    }

    private void half(Canvas c, float x, float y) { fill.setColor(card); c.drawCircle(x, y, 9.5f * d, fill); line.setColor(accent); line.setStrokeWidth(2 * d); c.drawCircle(x, y, 7 * d, line); fill.setColor(accent); c.drawCircle(x, y, 3 * d, fill); }
    private void more(Canvas c, float w, float t) {
        if (now == null) return; title(c, "This pair", t + 20 * d); float y = t + 38 * d; card(c, y, y + (4 * ROW + 14) * d); y += (7 + ROW / 2) * d; float l = 22 * d, rr = w - 20 * d;
        for (int i = 0; i < 4; i++, y += ROW * d) {
            float down = Integer.valueOf(i).equals(pressed) ? press.v : 0; if (down > .01f) { fill.setColor(fade(text, .06f * down)); r.set(6 * d, y - ROW / 2 * d + 2 * d, w - 6 * d, y + ROW / 2 * d - 2 * d); c.drawRoundRect(r, 20 * d, 20 * d, fill); }
            if (i == 0) { write(c, I18n.cs("Name"), l, y - 10 * d, 16, text, false, Paint.Align.LEFT); write(c, cut(now.id == 0 ? "" : AutoPairs.label(getContext().getPackageManager(), now), 13, w - 90 * d), l, y + 11 * d, 13, soft, false, Paint.Align.LEFT); float x = rr - 6 * d; line.setColor(soft); line.setStrokeWidth(2 * d); c.drawLine(x - 9 * d, y + 5 * d, x + 3 * d, y - 7 * d, line); c.drawLine(x - 9 * d, y + 5 * d, x - 10.5f * d, y + 9.5f * d, line); c.drawLine(x - 10.5f * d, y + 9.5f * d, x - 6 * d, y + 8 * d, line); c.drawLine(x - 6 * d, y + 8 * d, x + 6 * d, y - 4 * d, line); c.drawLine(x + 3 * d, y - 7 * d, x + 6 * d, y - 4 * d, line); }
            else if (i == 1) { write(c, I18n.cs("Text"), l, y, 16, text, false, Paint.Align.LEFT); pick(c, SIZES, rr, y, size.v, 1); }
            else if (i == 2) { write(c, cut(String.valueOf(I18n.cs("On your car's bar")), 16, w - 120 * d), l, y - 10 * d, 16, text, false, Paint.Align.LEFT); write(c, cut(String.valueOf(I18n.cs("One tap away, on the left side")), 13, w - 120 * d), l, y + 11 * d, 13, soft, false, Paint.Align.LEFT); toggle(c, rr, y, pin.v, 1); }
            else { float q = Math.max(0, Math.min(1, sure.v)); write(c, I18n.cs("Remove this pair"), l, y, 16, fade(0xFFE5484D, 1 - q), false, Paint.Align.LEFT); if (q > .01f) write(c, I18n.cs("Tap again to remove it"), l, y, 16, fade(0xFFE5484D, q), true, Paint.Align.LEFT); }
        }
    }

    @Override Object at(float x, float y) {
        int i = cell(x, y, top(), cells()); if (i >= 0) return new Cell(0, i); if (more.to == 1 && y > moreTop() + 45 * d && y < moreTop() + (45 + 4 * ROW) * d) return (int) ((y - moreTop() - 45 * d) / (ROW * d)); if (Math.abs(y - (appsTop() - 21 * d)) < 22 * d && picked(upright() ? UPRIGHT : SIDES, getWidth() - 10 * d, x) >= 0) return "side"; i = cell(x, y, appsTop(), phone.size()); return i >= 0 ? new Cell(1, i) : null;
    }
    @Override void tap(Object what) {
        click(); if (!Integer.valueOf(3).equals(what)) sure.to = 0;
        if (what instanceof Cell && ((Cell) what).grid == 0) { int i = ((Cell) what).index; if (i == 0) { if (!allowed()) return; if (all.size() >= AutoPairs.MOST) { page.say("Twelve pairs fit. Remove one first."); return; } now = fresh(); side = 0; } else { AutoPairs.Pair p = all.get(i - 1); if (p == now) return; now = p; side = 0; } ring.snap(0); ring.to = 1; targets(false); show(-1); requestLayout(); return; }
        if ("side".equals(what)) { int i = picked(SIDES, getWidth() - 10 * d, tapX); if (upright()) i = picked(UPRIGHT, getWidth() - 10 * d, tapX); if (i >= 0) { side = i; which.to = i; show(-2); } return; }
        if (what instanceof Integer) { row((Integer) what); return; } if (!(what instanceof Cell) || !allowed()) return; CarStudio.App a = phone.get(((Cell) what).index); if (now == null) now = fresh(); String other = side == 0 ? now.b : now.a, mine = side == 0 ? now.a : now.b; if (a.key.equals(mine)) return;
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); boolean swap = a.key.equals(other); if (swap) { String s = now.a; now.a = now.b; now.b = s; now.at = 1 - now.at; if (now.a.isEmpty() || now.b.isEmpty()) { side = 1 - side; which.to = side; } } else if (side == 0) now.a = a.key; else now.b = a.key; int came = swap ? -2 : side;
        if (draft()) { if (now.a.isEmpty() || now.b.isEmpty()) { side = now.a.isEmpty() ? 0 : 1; which.to = side; show(came); return; } AutoPairs.Pair same = null; for (AutoPairs.Pair p : all) if (p.a.equals(now.a) && p.b.equals(now.b) || p.a.equals(now.b) && p.b.equals(now.a)) same = p; if (same != null) { now = same; page.say("You have these two already"); } else { now.id = AutoPairs.free(all); if (now.id == 0) { page.say("Twelve pairs fit. Remove one first."); return; } all.add(now); keep(); } ring.snap(0); ring.to = 1; targets(false); show(came); requestLayout(); return; }
        show(came); keep();
    }
    private void row(int i) {
        if (now == null || draft() || !allowed()) return; final AutoPairs.Pair p = now;
        if (i == 0) page.ask("Name", p.name, s -> { String n = s.trim(); if (n.length() > 24) n = n.substring(0, 24); p.name = n; keep(); kick(); });
        else if (i == 1) { int k = picked(SIZES, getWidth() - 20 * d, tapX); if (k < 0 || k == p.text) return; p.text = k; size.to = k; show(-2); keep(); }
        else if (i == 2) { String key = AutoPins.PHONE_APP + p.key(); ArrayList<String> next = new ArrayList<String>(pins); if (!next.remove(key)) { if (next.size() >= AutoPins.ROOM) { page.say("Six apps fit on the bar. Take one off first."); return; } next.add(key); } pins = next; pin.to = next.contains(key) ? 1 : 0; wrote = android.os.SystemClock.uptimeMillis(); CarStudio.livePins(next); save(AutoPins.command(next), "Pins", this::load); }
        else { if (sure.to == 0) { sure.to = 1; main.postDelayed(() -> { sure.to = 0; kick(); }, 3200); return; } sure.snap(0); all.remove(p); String key = AutoPins.PHONE_APP + p.key(); StringBuilder also = new StringBuilder(); if (pins.contains(key)) { ArrayList<String> next = new ArrayList<String>(pins); next.remove(key); pins = next; CarStudio.livePins(next); also.append("; ").append(AutoPins.command(next)); } ArrayList<String> order = AutoOrder.read(getContext(), AutoOrder.MINE); if (order.remove(p.key())) also.append("; ").append(AutoOrder.command(AutoOrder.MINE, order));
            wrote = android.os.SystemClock.uptimeMillis(); CarStudio.livePairs(all); save(AutoPairs.command(all) + also, "Pairs", this::load); performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); now = all.isEmpty() ? fresh() : all.get(0); side = 0; ring.snap(0); ring.to = 1; targets(false); show(-1); requestLayout(); }
    }
}
