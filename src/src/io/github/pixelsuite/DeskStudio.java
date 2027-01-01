package io.github.pixelsuite;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.provider.Settings;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewParent;
import android.widget.EditText;
import android.widget.ScrollView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.TreeMap;

final class DeskStudio extends CarPage {
    static final String PAGE = "workspace_sets", ID = "DeskStudio"; private static final int DARK = 0xFF0E0F12, TILE = 0xFF26282F, HOLE = 0xFF17181C, WHITE = 0xFFFFFFFF, GREY = 0xFFA9ACB6, RED = 0xFFE5484D;
    interface Turn { void turn(String key, int value); }
    private static final class Desk { final String[] app = new String[5]; final HashSet<String> pins = new HashSet<String>(); int big; int count() { int n = 0; for (String a : app) if (a != null) n++; return n; } int place(String a) { for (int i = 1; i < 5; i++) if (a.equals(app[i])) return i; return 0; } int free() { for (int i = 1; i < 5; i++) if (app[i] == null) return i; return 0; } }

    private static final class Item { final CarStudio.App app; int place; boolean gone; float wait; final CarStudio.Go x = new CarStudio.Go(0, 260, 27), y = new CarStudio.Go(0, 260, 27), w = new CarStudio.Go(0, 240, 26), h = new CarStudio.Go(0, 240, 26), in = new CarStudio.Go(0, 280, 24), up = new CarStudio.Go(0, 420, 32); Item(CarStudio.App a) { app = a; } CarStudio.Go[] all() { return new CarStudio.Go[]{x, y, w, h, in, up}; } }
    private static final class Chip { final int id; String label = ""; boolean gone; float wait; final CarStudio.Go x = new CarStudio.Go(0, 260, 28), y = new CarStudio.Go(0, 260, 28), w = new CarStudio.Go(0, 280, 29), in = new CarStudio.Go(0, 300, 24), on = new CarStudio.Go(0, 320, 28); Chip(int id) { this.id = id; } CarStudio.Go[] all() { return new CarStudio.Go[]{x, y, w, in, on}; } }
    private static final class Tile { final CarStudio.App app; final String called; float wait; final CarStudio.Go x = new CarStudio.Go(0, 240, 27), y = new CarStudio.Go(0, 240, 27), in = new CarStudio.Go(0, 300, 27); Tile(CarStudio.App a) { app = a; called = plain(a.name); } }
    private static final class Fly { CarStudio.App app; Item to; float x, y; final CarStudio.Go p = new CarStudio.Go(0, 150, 21); }

    private final Turn turn; private ArrayList<DeskSets.One> sets = new ArrayList<DeskSets.One>(); private int now; private int[] where = new int[DeskSets.PLACES]; private final HashMap<Integer, Desk> desks = new HashMap<Integer, Desk>(); private int how, grips, arcs; private boolean tile = true; private boolean first = true; private long wrote;
    private final ArrayList<Item> items = new ArrayList<Item>(); private final ArrayList<Chip> chips = new ArrayList<Chip>(); private final ArrayList<Tile> tiles = new ArrayList<Tile>(); private final ArrayList<Fly> flights = new ArrayList<Fly>(); private final HashMap<String, CarStudio.Go> marks = new HashMap<String, CarStudio.Go>(); private final HashMap<String, CarStudio.App> known = new HashMap<String, CarStudio.App>();
    private final CarStudio.Go lines = spring(1, 220, 27), more = spring(0, 220, 28), sure = spring(0, 300, 30), deep = spring(1, 210, 28), focus = spring(0, 300, 24), wipe = spring(0, 340, 23), tail = spring(0, 190, 28), none = spring(0, 260, 30), writes = spring(0, 300, 24), plate = spring(90, 260, 27), over = spring(0, 300, 26), swap = spring(1, 240, 27); private final CarStudio.Go[] opens = new CarStudio.Go[DeskSets.PLACES], live = new CarStudio.Go[DeskSets.PLACES];
    private final View rest; private final EditText name, field; private String asked = "", missed = ""; private Item held; private float grabX, grabY, downX, downY; private int from; private boolean changed;

    DeskStudio(Context c, CarStudio.Page page, Turn turn, int text, int soft, int accent, int card) {
        super(c, page, text, soft, accent, card, "The sets of your Workspace. Pick one, or make a new one."); this.turn = turn; for (int i = 0; i < opens.length; i++) { opens[i] = spring(0, 300, 26); live[i] = spring(1, 260, 30); } setClipChildren(false); setDefaultFocusHighlightEnabled(false); rest = CarPage.rest(this); setLayoutDirection(LAYOUT_DIRECTION_LTR);
        name = write(c, 18, WHITE, WHITE, true); name.setGravity(Gravity.CENTER); name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(DeskSets.LONG)}); name.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_WORDS); name.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI); name.setSelectAllOnFocus(true); name.setContentDescription(I18n.cs("Name of this set. Tap to change it."));
        name.setOnFocusChangeListener((v, on) -> { writes.to = on ? 1 : 0; typed = false; main.removeCallbacks(shut); if (on) main.postDelayed(shut, 300); page.searching(on || field().hasFocus()); if (!on) named(); kick(); }); name.setOnEditorActionListener((v, action, e) -> { done(name); return true; }); name.addTextChangedListener(new Typed() { @Override void now(String s) { plate(false); DeskSets.One o = DeskSets.by(sets, now); Chip chip = chip(now); if (o != null && chip != null && name.hasFocus()) { chip.label = s.trim().isEmpty() ? String.valueOf(I18n.cs(DeskSets.usual(now))) : s.trim(); flow(false); } kick(); } });
        field = write(c, 16, text, soft, false); field.setGravity(Gravity.CENTER_VERTICAL | Gravity.START); field.setHint(I18n.cs("Search apps")); field.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        field.setOnFocusChangeListener((v, on) -> { focus.to = on ? 1 : 0; page.searching(on || name.hasFocus()); wipe.to = on || !asked.isEmpty() ? 1 : 0; if (on) { tail.snap(Math.round(getResources().getDisplayMetrics().heightPixels * .7f / d)); requestLayout(); up(80); up(360); } else tail.to = 0; kick(); }); field.setOnEditorActionListener((v, action, e) -> { keys(field, false); return true; });
        field.addTextChangedListener(new Typed() { @Override void now(String s) { if (s.equals(asked)) return; asked = s; wipe.to = field.hasFocus() || !asked.isEmpty() ? 1 : 0; sift(false); kick(); } });
    }
    private EditText field() { return field; }
    @Override String id() { return ID; }
    private abstract static class Typed implements android.text.TextWatcher { abstract void now(String s); @Override public void beforeTextChanged(CharSequence s, int a, int b, int n) { } @Override public void onTextChanged(CharSequence s, int a, int b, int n) { } @Override public void afterTextChanged(android.text.Editable s) { now(s.toString()); } }
    private EditText write(Context c, int size, int color, int hint, boolean strong) {
        EditText e = new EditText(c); e.setBackground(null); e.setPadding(0, 0, 0, 0); e.setSingleLine(true); e.setTextSize(size); e.setTextColor(color); e.setHintTextColor(hint); e.setTypeface(Typeface.create(strong ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL)); e.setIncludeFontPadding(false); e.setHighlightColor(fade(strong ? WHITE : accent, .3f)); e.setDefaultFocusHighlightEnabled(false); e.setRevealOnFocusHint(false);
        if (android.os.Build.VERSION.SDK_INT >= 29) try { android.graphics.drawable.GradientDrawable bar = new android.graphics.drawable.GradientDrawable(); bar.setColor(strong ? WHITE : accent); bar.setSize(Math.round(2 * d), Math.round(22 * d)); bar.setCornerRadius(d); android.widget.TextView.class.getMethod("setTextCursorDrawable", android.graphics.drawable.Drawable.class).invoke(e, bar); } catch (Throwable t) { Health.caught(t); }
        addView(e, new LayoutParams(-1, Math.round(48 * d), Gravity.TOP | Gravity.LEFT)); return e;
    }

    private final android.database.ContentObserver saved = new android.database.ContentObserver(main) { @Override public void onChange(boolean self, android.net.Uri at) { String k = at == null ? null : at.getLastPathSegment(); if (k == null || k.startsWith("pixelsuite_desk_") && !k.equals(PixelDesk.ON) || k.startsWith(PixelDesk.KEY)) { main.removeCallbacks(again); main.postDelayed(again, 60); } } };
    private final Runnable again = new Runnable() { @Override public void run() { long wait = wrote + 1200 - android.os.SystemClock.uptimeMillis(); if (wait > 0 || held != null || name.hasFocus()) { main.removeCallbacks(this); main.postDelayed(this, Math.max(300, wait)); return; } load(); } };
    @Override protected void onAttachedToWindow() { focus.snap(0); writes.snap(0); tail.snap(0); super.onAttachedToWindow(); getContext().getContentResolver().registerContentObserver(Settings.Secure.CONTENT_URI, true, saved); }
    @Override protected void onDetachedFromWindow() { if (name.hasFocus()) named(); super.onDetachedFromWindow(); getContext().getContentResolver().unregisterContentObserver(saved); page.searching(false); flights.clear(); if (held != null) { held.up.snap(0); held = null; } }
    private int number(String key, int first) { return Settings.Secure.getInt(getContext().getContentResolver(), key, first); }
    private Desk desk(int id) {
        Desk k = desks.get(id); if (k != null) return k; k = new Desk(); android.content.ContentResolver r = getContext().getContentResolver(); String v = Settings.Secure.getString(r, DeskSets.key(PixelDesk.Panels.KEY, id));
        for (java.util.Map.Entry<Integer, String> e : PixelDesk.Panels.parse(v, 1).entrySet()) if (one(e.getValue()) != null) k.app[e.getKey()] = e.getValue(); k.pins.addAll(PixelDesk.Panels.parse(Settings.Secure.getString(r, DeskSets.key(PixelDesk.Pins.KEY, id)), 0).values()); k.big = number(DeskSets.key(PixelDesk.Panels.BIG, id), 0); if (k.big < 0 || k.big > 4 || k.app[k.big] == null) k.big = 0; desks.put(id, k); return k;
    }
    @Override void load() {
        sets = DeskSets.all(getContext()); where = DeskSets.where(getContext()); desks.clear(); how = number(PixelDesk.KEY, 0); grips = number(DeskArea.GRIPS, 0); arcs = number(DeskArea.ARCS, 0); tile = number(DeskSets.TILE, 1) != 0; int corners = DeskArea.corners(how); if (corners != 0) { how = 4; arcs |= corners; write(put(DeskSets.WHERE, DeskSets.text(where)) + "; " + put(DeskArea.ARCS, String.valueOf(arcs)) + "; " + put(PixelDesk.KEY, "4"), "Opens from"); } if (DeskSets.by(sets, now) == null) now = sets.get(0).id; show(first, false); first = false; requestLayout(); kick();
    }

    private static volatile ArrayList<CarStudio.App> sApps;
    @Override void apps() {
        if (sApps != null) phone = sApps; load(); tiles(); requestLayout(); kick();
        page.run(() -> {
            try {
                PackageManager pm = getContext().getPackageManager(); final ArrayList<CarStudio.App> list = new ArrayList<CarStudio.App>(); HashSet<String> met = new HashSet<String>(); final java.text.Collator by = java.text.Collator.getInstance(); HashMap<String, CarStudio.App> was = new HashMap<String, CarStudio.App>(); ArrayList<CarStudio.App> old = sApps; if (old != null) for (CarStudio.App a : old) was.put(a.key, a);
                for (ResolveInfo i : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) { String app = i.activityInfo.packageName; if (!met.add(app)) continue; CarStudio.App w = was.get(app); String n = String.valueOf(w != null ? w.name : i.activityInfo.applicationInfo.loadLabel(pm)); list.add(w != null ? w : new CarStudio.App(app, n, 0, false)); }
                java.util.Collections.sort(list, (x, y) -> by.compare(x.name, y.name)); if (list.isEmpty()) Health.problem(ID, "Apps", "The page of the Workspace's sets shows no apps"); else Health.solved(ID, "Apps"); main.post(() -> { sApps = list; phone = list; tiles(); requestLayout(); kick(); });
            } catch (Throwable t) { Health.problem(ID, "Apps", String.valueOf(t)); }
        });
    }
    static void forget() { ArrayList<CarStudio.App> a = sApps; if (a != null) for (CarStudio.App x : a) { x.pic = null; x.asked = false; } }
    private CarStudio.App one(String app) {
        for (CarStudio.App a : phone) if (a.key.equals(app)) return a; CarStudio.App a = known.get(app); if (a != null || known.containsKey(app)) return a;
        try { PackageManager pm = getContext().getPackageManager(); if (pm.getLaunchIntentForPackage(app) != null) a = new CarStudio.App(app, String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(app, 0))), 0, false); } catch (Throwable gone) { a = null; } known.put(app, a); return a;
    }
    private static String put(String key, String v) { return "settings put secure " + key + " '" + v + "'"; }
    private void write(String command, String what) { wrote = android.os.SystemClock.uptimeMillis(); save(command, what, this::load); }
    private String deskCommand(int id) {
        Desk k = desk(id); TreeMap<Integer, String> all = new TreeMap<Integer, String>(), pins = new TreeMap<Integer, String>(); for (int i = 1; i < 5; i++) if (k.app[i] != null) { all.put(i, k.app[i]); if (k.pins.contains(k.app[i])) pins.put(i, k.app[i]); }
        return put(DeskSets.key(PixelDesk.Panels.KEY, id), PixelDesk.Panels.text(all)) + "; " + put(DeskSets.key(PixelDesk.Pins.KEY, id), PixelDesk.Panels.text(pins)) + "; " + put(DeskSets.key(PixelDesk.Panels.BIG, id), String.valueOf(k.big));
    }
    private void saveDesk() { write(deskCommand(now), "Apps of a set"); }
    private void named() { DeskSets.One o = DeskSets.by(sets, now); if (o == null) return; String n = DeskSets.clean(name.getText().toString()); if (!n.equals(name.getText().toString())) name.setText(n); if (n.equals(o.name)) return; o.name = n; write(put(DeskSets.KEY, DeskSets.text(sets)), "Set names"); flow(false); }

    private Chip chip(int id) { for (Chip c : chips) if (c.id == id && !c.gone) return c; return null; }

    private void show(boolean snap, boolean other) {
        for (Chip c : chips) if (c.id != 0 && DeskSets.by(sets, c.id) == null) { c.gone = true; c.in.to = 0; } int i = 0; for (DeskSets.One o : sets) { Chip c = chip(o.id); if (c == null) { c = new Chip(o.id); c.in.to = 1; c.wait = snap ? 0 : .06f; chips.add(c); } c.label = DeskSets.title(o); } if (chip(0) == null) { Chip c = new Chip(0); c.label = String.valueOf(I18n.cs("New")); c.in.to = 1; chips.add(c); }
        for (Chip c : chips) c.on.to = c.id == now ? 1 : 0; flow(snap); if (snap) for (Chip c : chips) for (CarStudio.Go g : c.all()) g.snap(g.to);
        DeskSets.One o = DeskSets.by(sets, now); if (o != null && !name.hasFocus()) { name.setHint(I18n.cs(DeskSets.usual(o.id))); if (!name.getText().toString().equals(o.name)) name.setText(o.name); } plate(snap); more.to = sets.size() > 1 ? 1 : 0; if (snap) more.snap(more.to);
        for (int k = 0; k < where.length; k++) { opens[k].to = where[k] == now && on(k) ? 1 : 0; live[k].to = on(k) ? 1 : 0; if (snap) { opens[k].snap(opens[k].to); live[k].snap(live[k].to); } } seat(snap, other);
    }
    private void flow(boolean snap) {
        float room = room(), x = 0; int row = 0; ArrayList<Chip> order = new ArrayList<Chip>(); for (DeskSets.One o : sets) { Chip c = chip(o.id); if (c != null) order.add(c); } Chip plus = chip(0); if (plus != null && sets.size() < DeskSets.MOST) { order.add(plus); plus.in.to = 1; } else if (plus != null) plus.in.to = 0;
        for (Chip c : order) { float w = Math.min(room, wide(c.label, 15, true) / d + (c.id == 0 ? 50 : 36)); if (x > 0 && x + w > room) { x = 0; row++; } boolean fresh = c.in.v < .02f; c.x.to = x; c.y.to = row * 46; c.w.to = w; if (snap || fresh) { c.x.snap(x); c.y.snap(c.y.to); c.w.snap(w); } x += w + 8; } lines.to = row + 1; if (snap) lines.snap(lines.to);
    }
    private float room() { return (getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().widthPixels - 32 * d) / d; }
    private void plate(boolean snap) { String s = name.getText().toString(); if (s.isEmpty()) s = String.valueOf(name.getHint()); plate.to = Math.max(40, wide(s, 18, true) / d); if (snap) plate.snap(plate.to); }
    private RectF spot(int place) { float w = room(), in = 14; if (place == 0) return new RectF(in, 52, w - in, 206); float one = (w - 2 * in - 24) / 4, x = in + (place - 1) * (one + 8); return new RectF(x, 216, x + one, 216 + 74); }

    private void seat(boolean snap, boolean other) {
        Desk k = desk(now); if (other) for (Item o : items) { o.gone = true; o.in.to = 0; } int n = 0;
        for (Item o : items) if (!o.gone && k.place(o.app.key) == 0) { o.gone = true; o.in.to = 0; }
        for (int i = 1; i < 5; i++) if (k.app[i] != null) { CarStudio.App a = one(k.app[i]); if (a == null) continue; Item o = item(a.key); int at = k.big == i ? 0 : i; RectF to = spot(at); boolean fresh = o == null; if (fresh) { o = new Item(a); o.wait = other ? .05f + .045f * n : 0; items.add(o); } n++; o.place = at; if (o == held) continue; o.x.to = to.left; o.y.to = to.top; o.w.to = to.width(); o.h.to = to.height(); o.in.to = 1; if (fresh || snap) { o.x.snap(to.left); o.y.snap(to.top); o.w.snap(to.width()); o.h.snap(to.height()); } if (snap) o.in.snap(1); }
    }
    private Item item(String app) { for (Item o : items) if (!o.gone && o.app.key.equals(app)) return o; return null; }
    private boolean on(int place) { if (how == 0) return false; int right = place % 2 == 0 ? 1 : 2; switch (place) { case DeskSets.SIDE_RIGHT: case DeskSets.SIDE_LEFT: return (grips & right) != 0; case DeskSets.ARC_RIGHT: case DeskSets.ARC_LEFT: return (arcs & right) != 0; case DeskSets.BUTTON: return tile; default: return false; } }
    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { super.onSizeChanged(w, h, ow, oh); if (w != ow && w > 0 && !chips.isEmpty()) { flow(true); for (Chip c : chips) { c.x.snap(c.x.to); c.w.snap(c.w.to); } seat(true, false); sift(true); } }

    private static String plain(String s) { return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(java.util.Locale.ROOT).trim(); }
    private void tiles() { HashMap<CarStudio.App, Tile> was = new HashMap<CarStudio.App, Tile>(); for (Tile t : tiles) was.put(t.app, t); boolean snap = tiles.isEmpty(); tiles.clear(); for (CarStudio.App a : phone) { Tile t = was.get(a); tiles.add(t == null ? new Tile(a) : t); } sift(snap); }

    private void sift(boolean snap) {
        String q = plain(asked); ArrayList<Tile> fits = new ArrayList<Tile>(); for (int pass = 0; pass < 3; pass++) for (Tile t : tiles) { int at = q.isEmpty() ? 0 : t.called.indexOf(q), rank = at == 0 ? 0 : at < 0 ? 9 : t.called.contains(" " + q) ? 1 : 2; if (rank == pass) fits.add(t); } HashSet<Tile> in = new HashSet<Tile>(fits); for (Tile t : tiles) if (!in.contains(t)) t.in.to = 0;
        for (int i = 0; i < fits.size(); i++) { Tile t = fits.get(i); boolean out = t.in.to == 0 && t.in.v < .05f; t.x.to = i % COLUMNS; t.y.to = i / COLUMNS; t.in.to = 1; if (snap || out) { t.x.snap(t.x.to); t.y.snap(t.y.to); } if (snap) t.in.snap(1); else if (out) t.wait = Math.min(i, 16) * .013f; }
        none.to = fits.isEmpty() && !tiles.isEmpty() ? 1 : 0; if (none.to == 1) missed = asked.trim(); deep.to = Math.max(1, (fits.size() + COLUMNS - 1) / COLUMNS); if (snap) { deep.snap(deep.to); none.snap(none.to); }
    }

    private static final float STAGE = 304, OPEN = 60, GAP = 8;
    private float chipsTop() { return 38 * d; } private float stageTop() { return chipsTop() + (lines.v * 46 + 4) * d; } private float opensTop() { return stageTop() + (STAGE + 72) * d; } private float moreTop() { return opensTop() + ((SHOWN.length + 1) / 2 * (OPEN + GAP) + 6) * d; } private float moreHigh() { return Math.max(0, more.v) * (ROW + 10) * d; } private float searchTop() { return moreTop() + moreHigh() + 40 * d; } private float gridTop() { return searchTop() + 60 * d; } private float gridDeep() { return (10 + deep.v * CELL + 12) * d; }
    @Override float high() { return gridTop() + Math.max(gridDeep(), tail.v * d) + 10 * d; }
    @Override protected void onMeasure(int w, int h) { super.onMeasure(w, h); int wide = getMeasuredWidth(), tall = MeasureSpec.makeMeasureSpec(Math.round(48 * d), MeasureSpec.EXACTLY); field.measure(MeasureSpec.makeMeasureSpec(Math.max(0, wide - Math.round(108 * d)), MeasureSpec.EXACTLY), tall); name.measure(MeasureSpec.makeMeasureSpec(Math.max(0, wide - Math.round(120 * d)), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(Math.round(40 * d), MeasureSpec.EXACTLY)); }
    @Override protected void onLayout(boolean moved, int l, int t, int r, int b) { put(name, 60 * d, stageTop() + 6 * d); put(field, 52 * d, searchTop() + d); }
    private static void put(View v, float x, float y) { v.layout(Math.round(x), Math.round(y), Math.round(x) + v.getMeasuredWidth(), Math.round(y) + v.getMeasuredHeight()); }
    @Override void frame() { int a = Math.round(stageTop() + 6 * d), b = Math.round(searchTop() + d); if (name.getTop() != a) name.offsetTopAndBottom(a - name.getTop()); if (field.getTop() != b) field.offsetTopAndBottom(b - field.getTop()); }
    @Override public boolean requestChildRectangleOnScreen(View child, android.graphics.Rect r, boolean now) { return false; }

    @Override boolean step(float dt) {
        boolean moves = held != null; for (int i = items.size() - 1; i >= 0; i--) { Item o = items.get(i); if (o.wait > 0 && !o.gone) { o.wait -= dt; moves = true; continue; } if (o == held) moves |= o.w.step(dt, .05f) | o.h.step(dt, .05f); else moves |= o.x.step(dt, .05f) | o.y.step(dt, .05f) | o.w.step(dt, .05f) | o.h.step(dt, .05f); moves |= o.in.step(dt, .004f) | o.up.step(dt, .004f); if (o.gone && o.in.v < .02f) items.remove(i); }
        for (int i = chips.size() - 1; i >= 0; i--) { Chip c = chips.get(i); if (c.wait > 0 && !c.gone) { c.wait -= dt; moves = true; } else moves |= c.in.step(dt, .004f); moves |= c.x.step(dt, .05f) | c.y.step(dt, .05f) | c.w.step(dt, .05f) | c.on.step(dt, .004f); if (c.gone && c.in.v < .02f) chips.remove(i); }
        for (Tile t : tiles) { if (t.wait > 0 && t.in.to == 1) { t.wait -= dt; moves = true; } else moves |= t.in.step(dt, .004f); moves |= t.x.step(dt, .004f) | t.y.step(dt, .004f); } for (CarStudio.Go g : marks.values()) moves |= g.step(dt, .004f);
        for (int i = flights.size() - 1; i >= 0; i--) { Fly f = flights.get(i); f.p.step(dt, .004f); moves = true; if (f.p.v > .985f && Math.abs(f.p.s) < 1.2f || f.to.gone) { flights.remove(i); performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); } } return moves;
    }
    @Override void still() { for (int i = items.size() - 1; i >= 0; i--) { Item o = items.get(i); o.wait = 0; if (o.gone) items.remove(i); else for (CarStudio.Go g : o.all()) g.snap(g.to); } for (int i = chips.size() - 1; i >= 0; i--) { Chip c = chips.get(i); c.wait = 0; if (c.gone) chips.remove(i); else for (CarStudio.Go g : c.all()) g.snap(g.to); } for (Tile t : tiles) { t.wait = 0; t.x.snap(t.x.to); t.y.snap(t.y.to); t.in.snap(t.in.to); } for (CarStudio.Go g : marks.values()) g.snap(g.to); flights.clear(); }

    @Override void paint(Canvas c, float w) {
        title(c, "Your sets", 20 * d); write(c, sets.size() + " / " + DeskSets.MOST, w - 18 * d, 20 * d, 13, soft, false, Paint.Align.RIGHT); for (Chip x : chips) if (x.on.to == 0) chip(c, x); for (Chip x : chips) if (x.on.to != 0) chip(c, x);
        float t = stageTop(); if (t < seen.bottom && t + (STAGE + 40) * d > seen.top) stage(c, w, t); write(c, cut(String.valueOf(I18n.cs("Tap an app to open it large. Hold it to move it.")), 13, w - 36 * d), w / 2, t + (STAGE + 16) * d, 13, soft, false, Paint.Align.CENTER);
        t = opensTop(); title(c, "Opens from", t - 20 * d); for (int i = 0; i < SHOWN.length; i++) opener(c, w, i); if (more.v > .02f) remove(c, w); apps(c, w);
        for (Fly f : flights) { Item o = f.to; float p = f.p.v, q = f.p.in(), x = f.x + ((o.x.v + o.w.v / 2) * d - f.x) * p, y = f.y + (stageTop() + (o.y.v + o.h.v * .42f) * d - f.y) * p - (float) Math.sin(Math.PI * q) * 26 * d; icon(c, f.app, x, y, (48 - 8 * q) * d, 1); }
    }
    private int ink() { return light(accent) ? 0xFF111214 : WHITE; }
    private void chip(Canvas c, Chip x) {
        float in = x.in.v; if (in <= .02f) return; float down = new Cell(0, x.id).equals(pressed) ? press.v : 0, on = Math.max(0, Math.min(1, x.on.v)), h = 38, cx = (x.x.v + x.w.v / 2) * d, cy = chipsTop() + (x.y.v + h / 2) * d, a = Math.min(1, x.in.in() * 1.4f); c.save(); float z = (.6f + .4f * in) * (1 - .05f * down) * (1 + .03f * (x.on.v - on)); c.scale(z, z, cx, cy); r.set(x.x.v * d, cy - h / 2 * d, (x.x.v + x.w.v) * d, cy + h / 2 * d); float round = (19 - 6 * (1 - on)) * d;
        if (x.id == 0) { line.setColor(fade(soft, .6f * a)); line.setStrokeWidth(1.4f * d); line.setPathEffect(new DashPathEffect(new float[]{5 * d, 4.5f * d}, 0)); r.inset(d, d); c.drawRoundRect(r, round, round, line); line.setPathEffect(null); float px = r.left + 18 * d; line.setColor(fade(text, a)); line.setStrokeWidth(2 * d); c.drawLine(px - 5.5f * d, cy, px + 5.5f * d, cy, line); c.drawLine(px, cy - 5.5f * d, px, cy + 5.5f * d, line); write(c, x.label, px + 12 * d, cy, 15, fade(text, a), true, Paint.Align.LEFT); }
        else { fill.setColor(fade(blend(card, accent, on), a)); c.drawRoundRect(r, round, round, fill); ink.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); ink.setTextSize(15 * d); String s = String.valueOf(android.text.TextUtils.ellipsize(x.label, ink, (x.w.to - 24) * d, android.text.TextUtils.TruncateAt.END)); write(c, s, cx, cy, 15, fade(blend(text, ink(), on), a), true, Paint.Align.CENTER); } c.restore();
    }
    private void stage(Canvas c, float w, float t) {
        fill.setColor(DARK); r.set(0, t, w, t + STAGE * d); c.drawRoundRect(r, 28 * d, 28 * d, fill); line.setColor(0x26FFFFFF); line.setStrokeWidth(d); r.inset(d / 2, d / 2); c.drawRoundRect(r, 27.5f * d, 27.5f * d, line);
        float p = Math.max(0, writes.v), mid = t + 26 * d, half = (plate.v / 2 + 16) * d; if (p > .01f) { fill.setColor(fade(WHITE, .13f * Math.min(1, p))); r.set(w / 2 - half - 4 * d * p, mid - 17 * d, w / 2 + half + 4 * d * p, mid + 17 * d); c.drawRoundRect(r, 17 * d, 17 * d, fill); }
        float px = tickAt(), q = Math.max(0, Math.min(1, p)); if (new Cell(7, 0).equals(pressed)) { c.save(); float z = 1 - .12f * press.v; c.scale(z, z, px, mid); } else c.save(); pencil(c, px, mid, 1 - q); if (q > .02f) { fill.setColor(fade(accent, q)); c.drawCircle(px + 4 * d, mid, 13 * d * q, fill); line.setColor(fade(ink(), q)); line.setStrokeWidth(2 * d); float x = px + 4 * d; c.drawLine(x - 5 * d, mid + .5f * d, x - 1.4f * d, mid + 4 * d, line); c.drawLine(x - 1.4f * d, mid + 4 * d, x + 5.4f * d, mid - 3.8f * d, line); } c.restore();
        Desk k = desk(now); RectF b = spot(0); boolean large = false; for (Item o : items) large |= !o.gone && o.place == 0;
        fill.setColor(blend(HOLE, accent, .22f * Math.max(0, over.v))); r.set(b.left * d, t + b.top * d, b.right * d, t + b.bottom * d); c.drawRoundRect(r, 20 * d, 20 * d, fill); if (!large) write(c, cut(String.valueOf(I18n.cs(k.count() == 0 ? "Add an app below" : "The app you tap opens here")), 14, (b.width() - 24) * d), r.centerX(), r.centerY(), 14, GREY, false, Paint.Align.CENTER);
        for (int i = 1; i < 5; i++) { RectF s = spot(i); r.set(s.left * d, t + s.top * d, s.right * d, t + s.bottom * d); boolean empty = k.app[i] == null; float down = new Cell(1, i).equals(pressed) ? press.v : 0; if (empty) { float z = 1 - .06f * down; c.save(); c.scale(z, z, r.centerX(), r.centerY()); line.setColor(0x4DFFFFFF); line.setStrokeWidth(1.4f * d); line.setPathEffect(new DashPathEffect(new float[]{5 * d, 4.5f * d}, 0)); r.inset(d, d); c.drawRoundRect(r, 16 * d, 16 * d, line); line.setPathEffect(null); line.setColor(0xB3FFFFFF); line.setStrokeWidth(2 * d); c.drawLine(r.centerX() - 7 * d, r.centerY(), r.centerX() + 7 * d, r.centerY(), line); c.drawLine(r.centerX(), r.centerY() - 7 * d, r.centerX(), r.centerY() + 7 * d, line); c.restore(); } else { fill.setColor(HOLE); c.drawRoundRect(r, 16 * d, 16 * d, fill); if (k.big == i) icon(c, one(k.app[i]), r.centerX(), r.centerY(), 30 * d, .28f); } }
        for (Item o : items) if (o != held && o.place != 0) item(c, o, t); for (Item o : items) if (o != held && o.place == 0) item(c, o, t); if (held != null) item(c, held, t);
    }
    private void pencil(Canvas c, float x, float y, float a) { if (a <= .02f) return; line.setColor(fade(GREY, a)); line.setStrokeWidth(1.7f * d); float k = .82f * d; c.drawLine(x - 6 * k, y + 4.5f * k, x + 3.5f * k, y - 5 * k, line); c.drawLine(x + 3.5f * k, y - 5 * k, x + 6 * k, y - 2.5f * k, line); c.drawLine(x + 6 * k, y - 2.5f * k, x - 3.5f * k, y + 7 * k, line); c.drawLine(x - 6 * k, y + 4.5f * k, x - 7 * k, y + 8 * k, line); c.drawLine(x - 7 * k, y + 8 * k, x - 3.5f * k, y + 7 * k, line); }
    private void item(Canvas c, Item o, float t) {
        float in = o.in.v; if (in <= .02f || o.wait > 0) return; float a = Math.min(1, o.in.in() * 1.4f), up = o.up.v, l = o.x.v * d, y = t + o.y.v * d, wide = o.w.v * d, tall = o.h.v * d, cx = l + wide / 2, cy = y + tall / 2, big = Math.max(0, Math.min(1, (o.h.v - 74) / 80)), down = o == held ? 0 : new Cell(1, o.place).equals(pressed) ? press.v : 0, z = (.7f + .3f * in) * (1 - .05f * down) * (1 + .06f * up); boolean flies = false; for (Fly f : flights) flies |= f.to == o;
        c.save(); c.scale(z, z, cx, cy); if (up > .01f) fill.setShadowLayer(14 * d * up, 0, 6 * d * up, fade(0x99000000, up)); fill.setColor(fade(blend(TILE, o.app.pic == null ? TILE : 0xFF000000 | o.app.tint, .16f + .1f * big), a)); r.set(l, y, l + wide, y + tall); c.drawRoundRect(r, (16 + 4 * big) * d, (16 + 4 * big) * d, fill); if (up > .01f) fill.clearShadowLayer(); float size = 34 + 26 * big, iy = cy - (8 + 6 * big) * d; if (!flies) icon(c, o.app, cx, iy, size * d, a); write(c, cut(o.app.name, 11 + 4 * big, wide - 14 * d), cx, iy + (size / 2 + 12 + 6 * big) * d, 11 + 4 * big, fade(WHITE, .92f * a), false, Paint.Align.CENTER);
        float s = (1 - Math.max(0, Math.min(1, up))) * a; if (s > .02f) { boolean mine = pressed instanceof Cell && ((Cell) pressed).grid == 2 && ((Cell) pressed).index == o.place; float m = (13 + 3 * big) * d, bx = l + wide - m, by = y + m, e = 3.1f * d, k = (8 + 2 * big) * d * s * (1 - .12f * (mine ? press.v : 0)); fill.setColor(fade(0xFF4A4D57, s)); c.drawCircle(bx, by, k, fill); line.setColor(fade(WHITE, s)); line.setStrokeWidth(1.5f * d); c.drawLine(bx - e, by - e, bx + e, by + e, line); c.drawLine(bx - e, by + e, bx + e, by - e, line); }
        if (desk(now).pins.contains(o.app.key)) { fill.setColor(fade(accent, a)); c.drawCircle(l + 11 * d, y + 11 * d, 3.2f * d, fill); } c.restore();
    }

    private static final int[] SHOWN = {DeskSets.SIDE_LEFT, DeskSets.SIDE_RIGHT, DeskSets.ARC_LEFT, DeskSets.ARC_RIGHT, DeskSets.BUTTON}; private static final String[] CALLED = {"Left dragger", "Right dragger", "Left curve", "Right curve", "Quick settings"};
    private RectF openAt(float w, int i) { float half = (w - GAP * d) / 2, t = opensTop() + i / 2 * (OPEN + GAP) * d, x = i % 2 == 0 ? 0 : half + GAP * d; if (i == SHOWN.length - 1) x = (w - half) / 2;   return new RectF(x, t, x + half, t + OPEN * d); }
    private void opener(Canvas c, float w, int i) {
        RectF b = openAt(w, i); if (b.bottom < seen.top || b.top > seen.bottom) return; int place = SHOWN[i]; float on = Math.max(0, Math.min(1, opens[place].v)), up = Math.max(0, Math.min(1, live[place].v)), down = new Cell(3, i).equals(pressed) ? press.v : 0, z = (1 - .04f * down) * (1 + .03f * (opens[place].v - on)); int front = blend(text, ink(), on), back = blend(card, accent, on); c.save(); c.scale(z, z, b.centerX(), b.centerY()); fill.setColor(back); float round = (18 + 12 * on) * d; c.drawRoundRect(b, round, round, fill);
        float a = .5f + .5f * up, x = b.left + 26 * d, y = b.centerY(); DeskSets.One o = DeskSets.by(sets, where[place]); String second = up < .5f ? String.valueOf(I18n.cs("Off")) : o == null ? "" : DeskSets.title(o); float room = b.right - x - 32 * d; if (place == DeskSets.BUTTON) { ink.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL)); ink.setTextSize(14.5f * d); float wide = ink.measureText(cut(String.valueOf(I18n.cs(CALLED[i])), 14.5f, room)); ink.setTextSize(12.5f * d); wide = Math.max(wide, ink.measureText(cut(second, 12.5f, room))); x = b.centerX() - (33 * d + wide) / 2 + 11 * d; } glyph(c, place, x, y, fade(front, .55f * a), fade(blend(accent, ink(), on), a)); write(c, cut(String.valueOf(I18n.cs(CALLED[i])), 14.5f, room), x + 22 * d, y - 9 * d, 14.5f, fade(front, a), false, Paint.Align.LEFT); write(c, cut(second, 12.5f, room), x + 22 * d, y + 11 * d, 12.5f, fade(blend(soft, ink(), on), a), false, Paint.Align.LEFT); c.restore();
    }

    private void glyph(Canvas c, int place, float x, float y, int frame, int mark) {
        float hw = 9 * d, hh = 16 * d, rr = 5 * d; if (place == DeskSets.BUTTON) { line.setColor(frame); line.setStrokeWidth(1.6f * d); r.set(x - 11 * d, y - 11 * d, x + 11 * d, y + 11 * d); c.drawRoundRect(r, 6 * d, 6 * d, line); fill.setColor(mark); r.set(x - 7 * d, y - 6.5f * d, x + 7 * d, y - .5f * d); c.drawRoundRect(r, 3 * d, 3 * d, fill); fill.setColor(frame); c.drawCircle(x - 4.4f * d, y + 5 * d, 2.2f * d, fill); c.drawCircle(x + 4.4f * d, y + 5 * d, 2.2f * d, fill); return; }
        line.setColor(frame); line.setStrokeWidth(1.6f * d); r.set(x - hw, y - hh, x + hw, y + hh); c.drawRoundRect(r, rr, rr, line); int s = place % 2 == 0 ? 1 : -1; line.setColor(mark); line.setStrokeWidth(3 * d); float ex = x + s * hw;
        if (place <= DeskSets.SIDE_LEFT) c.drawLine(ex, y - 5 * d, ex, y + 5 * d, line); else { android.graphics.Path p = new android.graphics.Path(); p.moveTo(ex - s * 9 * d, y + hh); p.lineTo(ex - s * rr, y + hh); p.quadTo(ex, y + hh, ex, y + hh - rr); p.lineTo(ex, y + hh - 9 * d); c.drawPath(p, line); }
    }
    private void remove(Canvas c, float w) { float t = moreTop(), a = Math.max(0, Math.min(1, more.v * 1.4f - .4f)), h = (ROW - 4) * d, down = new Cell(4, 0).equals(pressed) ? press.v : 0, q = Math.max(0, Math.min(1, sure.v)); if (t > seen.bottom || t + h < seen.top) return; c.save(); float z = 1 - .03f * down; c.scale(z, z, w / 2, t + h / 2); fill.setColor(fade(blend(card, RED, .16f * q), a)); r.set(0, t, w, t + h); c.drawRoundRect(r, (18 + 12 * q) * d, (18 + 12 * q) * d, fill); write(c, I18n.cs("Remove this set"), w / 2, t + h / 2 - 8 * d * q, 16, fade(RED, (1 - q) * a), false, Paint.Align.CENTER); if (q > .01f) write(c, I18n.cs("Tap again to remove it"), w / 2, t + h / 2 + 8 * d * (1 - q), 16, fade(RED, q * a), true, Paint.Align.CENTER); c.restore(); }
    private void apps(Canvas c, float w) {
        title(c, "Your phone's apps", searchTop() - 20 * d); float t = searchTop(), p = Math.max(0, focus.v), m = t + 25 * d, grow = 1.5f * d * p; if (t < seen.bottom + 70 * d) {
            r.set(0, t - grow, w, t + 50 * d + grow); fill.setColor(blend(card, accent, .1f * Math.min(1, p))); c.drawRoundRect(r, 26 * d, 26 * d, fill); if (p > .01f) { line.setColor(fade(accent, Math.min(1, p))); line.setStrokeWidth(2 * d * Math.min(1, p)); r.inset(d, d); c.drawRoundRect(r, 25 * d, 25 * d, line); }
            float x = 28 * d, z = 1 + .12f * p; c.save(); c.scale(z, z, x, m); line.setColor(blend(soft | 0xFF000000, accent, Math.min(1, p))); line.setStrokeWidth(2.1f * d); c.drawCircle(x - 1.6f * d, m - 1.6f * d, 6.2f * d, line); c.drawLine(x + 3 * d, m + 3 * d, x + 7.6f * d, m + 7.6f * d, line); c.restore();
            float o = wipe.v; if (o > .02f) { x = w - 28 * d; c.save(); c.scale(o, o, x, m); c.rotate(90 * (1 - Math.min(1, o)), x, m); fill.setColor(fade(text, .1f)); c.drawCircle(x, m, 14 * d, fill); line.setColor(text); line.setStrokeWidth(1.8f * d); float e = 4.4f * d; c.drawLine(x - e, m - e, x + e, m + e, line); c.drawLine(x - e, m + e, x + e, m - e, line); c.restore(); }
        }
        t = gridTop(); float cw = w / COLUMNS; card(c, t, t + gridDeep()); c.save(); c.clipRect(0, t, w, t + gridDeep()); Desk k = desk(now);
        for (int i = 0; i < tiles.size(); i++) { Tile a = tiles.get(i); float in = a.in.v; if (in <= .02f) continue; float y = t + (10 + a.y.v * CELL + 32) * d, x = cw * (a.x.v + .5f); if (!shown(y)) continue; float down = new Cell(5, i).equals(pressed) ? press.v : 0, show = Math.min(1, a.in.in() * 1.4f), z = .5f + .5f * in; icon(c, a.app, x, y, 48 * d * z * (1 - .1f * down), show); write(c, cut(a.app.name, 11.5f, cw - 8 * d), x, y + 36 * d, 11.5f, fade(text, show), false, Paint.Align.CENTER);
            boolean on = k.place(a.app.key) != 0; CarStudio.Go g = marks.get(a.app.key); if (g == null) { if (!on) continue; marks.put(a.app.key, g = new CarStudio.Go(1, 300, 22)); } if (g.to != (on ? 1 : 0)) { g.to = on ? 1 : 0; post(this::kick); } check(c, x + 17 * d * z, y - 17 * d * z, 9.5f * d * g.v * z); }
        c.restore(); float n = Math.min(1, none.in()); if (n > .01f) write(c, cut(String.valueOf(I18n.cs("No apps match \u201C" + missed + "\u201D")), 14, w - 40 * d), w / 2, t + gridDeep() / 2 + 8 * d * (1 - n), 14, fade(soft, n), false, Paint.Align.CENTER);
    }

    private Item itemAt(float x, float y) { float px = x / d, py = (y - stageTop()) / d; for (Item o : items) if (!o.gone && px > o.x.v - 3 && px < o.x.v + o.w.v + 3 && py > o.y.v && py < o.y.v + o.h.v) return o; return null; }
    @Override Object at(float x, float y) {
        for (Chip c : chips) if (!c.gone && c.in.to == 1) { float l = c.x.v * d, t = chipsTop() + c.y.v * d; if (x > l - 4 * d && x < l + (c.w.v + 4) * d && y > t - 4 * d && y < t + 42 * d) return new Cell(0, c.id); }
        float t = stageTop(); if (y > t && y < t + STAGE * d) { if (y < t + 48 * d) return new Cell(7, 0); Item o = itemAt(x, y); if (o != null) { boolean big = o.place == 0; float reach = (big ? 38 : 27) * d; return x > (o.x.v + o.w.v) * d - reach && y < t + o.y.v * d + reach ? new Cell(2, o.place) : new Cell(1, o.place); } for (int i = 1; i < 5; i++) { RectF s = spot(i); if (s.contains(x / d, (y - t) / d)) return new Cell(1, i); } return null; }
        for (int i = 0; i < SHOWN.length; i++) if (openAt(getWidth(), i).contains(x, y)) return new Cell(3, i); if (more.to == 1 && y > moreTop() && y < moreTop() + ROW * d) return new Cell(4, 0); if (y > searchTop() && y < searchTop() + 50 * d) return new Cell(6, 0);
        if (y > gridTop() && y < gridTop() + gridDeep()) { float cw = getWidth() / (float) COLUMNS; for (int i = 0; i < tiles.size(); i++) { Tile q = tiles.get(i); if (q.in.to == 1 && Math.abs(x - cw * (q.x.v + .5f)) < cw / 2 && Math.abs(y - gridTop() - (10 + q.y.v * CELL + 44) * d) < CELL / 2 * d) return new Cell(5, i); } } return null;
    }
    private final Runnable hold = () -> { Item o = itemAt(downX, downY); if (o == null || o.place == 0 || held != null) return; MotionEvent off = MotionEvent.obtain(0, 0, MotionEvent.ACTION_CANCEL, downX, downY, 0); super.onTouchEvent(off); off.recycle(); held = o; from = o.place; changed = false; grabX = downX - o.x.v * d; grabY = downY - o.y.v * d; o.up.to = 1; ViewParent p = getParent(); if (p != null) p.requestDisallowInterceptTouchEvent(true); performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); kick(); };

    @Override public boolean onInterceptTouchEvent(MotionEvent e) { return e.getActionMasked() == MotionEvent.ACTION_DOWN && name.hasFocus() && Math.hypot(e.getX() - tickAt() - 4 * d, e.getY() - stageTop() - 26 * d) < 25 * d || super.onInterceptTouchEvent(e); }
    private float tickAt() { return Math.min(getWidth() - 26 * d, getWidth() / 2f + (plate.v / 2 + 20 + 12 * Math.max(0, Math.min(1, writes.v))) * d); }

    private boolean typed; private final Runnable shut = new Runnable() { @Override public void run() {
        if (!name.hasFocus()) return; boolean up; try { up = Boolean.TRUE.equals(android.view.WindowInsets.class.getMethod("isVisible", int.class).invoke(name.getRootWindowInsets(), 8)); } catch (Throwable older) { return; }
        if (up) typed = true; else if (typed) { typed = false; done(name); return; } main.postDelayed(this, 160);
    } };
    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY(); int a = e.getActionMasked(); if (a == MotionEvent.ACTION_DOWN) { downX = x; downY = y; Object what = at(x, y); if (what instanceof Cell && ((Cell) what).grid == 1 && ((Cell) what).index > 0 && itemAt(x, y) != null) main.postDelayed(hold, 260); }
        if (held == null) { if (a == MotionEvent.ACTION_MOVE && Math.hypot(x - downX, y - downY) > 8 * d || a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) main.removeCallbacks(hold); return super.onTouchEvent(e); }
        Item o = held; if (a == MotionEvent.ACTION_MOVE) {
            o.x.snap(Math.max(0, Math.min(room() - o.w.v, (x - grabX) / d))); o.y.snap(Math.max(46, Math.min(STAGE - o.h.v - 4, (y - grabY) / d))); boolean large = o.y.v < 150; if ((over.to == 1) != large) { over.to = large ? 1 : 0; performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); }
            int to = from; float mid = o.x.v + o.w.v / 2; if (!large) for (int i = 1; i < 5; i++) { RectF s = spot(i); if (mid > s.left - 4 && mid < s.right + 4) to = i; } if (to != from) { Desk k = desk(now); String s = k.app[from]; k.app[from] = k.app[to]; k.app[to] = s; if (k.big == to) k.big = from; else if (k.big == from) k.big = to; from = to; changed = true; seat(false, false); performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); } kick(); return true;
        }
        if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { held = null; o.up.to = 0; boolean large = over.to == 1 && a == MotionEvent.ACTION_UP; over.to = 0; if (large) { desk(now).big = from; changed = true; } seat(false, false); if (changed) saveDesk(); kick(); } return true;
    }
    @Override void tap(Object what) {
        Cell o = (Cell) what; if (o.grid != 7 && name.hasFocus()) { done(name); if (o.grid == 1) return; } if (o.grid != 4) sure.to = 0; if (o.grid < 6) click(); Desk k = desk(now);
        switch (o.grid) {
            case 0: if (o.index == 0) fresh(); else if (o.index != now) { now = o.index; show(false, true); requestLayout(); } return;
            case 1: { Item i = null; for (Item q : items) if (!q.gone && q.place == o.index) i = q; if (i != null) { k.big = o.index == 0 ? 0 : o.index; seat(false, false); saveDesk(); } else if (o.index > 0 && k.app[o.index] == null) { field.requestFocus(); keys(field, true); } else if (k.big == o.index) { k.big = 0; seat(false, false); saveDesk(); } return; }
            case 2: { int at = o.index == 0 ? k.big : o.index; if (at == 0 || k.app[at] == null) return; take(k, at); return; }
            case 3: opened(SHOWN[o.index]); return;
            case 4: if (sure.to == 0) { sure.to = 1; main.postDelayed(() -> { sure.to = 0; kick(); }, 3200); return; } remove(); return;
            case 5: { Tile t = tiles.get(o.index); int at = k.place(t.app.key); if (at != 0) { take(k, at); return; } at = k.free(); if (at == 0) { page.say("Four apps fit. Take one out first."); return; } k.app[at] = t.app.key; if (k.big == 0 && k.count() == 1) k.big = at; seat(false, false); Item to = item(t.app.key);
                if (to != null && AppMotion.enabled(getContext())) { Fly f = new Fly(); f.app = t.app; f.to = to; f.x = getWidth() / (float) COLUMNS * (t.x.v + .5f); f.y = gridTop() + (10 + t.y.v * CELL + 32) * d; f.p.to = 1; flights.add(f); } performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); saveDesk(); if (field.hasFocus() || !asked.isEmpty()) { Health.solved(ID, "Search"); main.postDelayed(() -> { done(field); home(); }, 420); } return; }
            case 6: if (tapX > getWidth() - 54 * d && wipe.to == 1) { click(); if (field.length() > 0) field.setText(""); else done(field); } else { field.requestFocus(); if (field.length() > 0) field.setSelection(field.length()); keys(field, true); } return;
            default: if (name.hasFocus()) { click(); done(name); Health.solved(ID, "Name saved with the tick"); } else rename();
        }
    }
    private void take(Desk k, int at) { k.app[at] = null; if (k.big == at) k.big = 0; seat(false, false); performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); saveDesk(); }
    private void rename() { name.requestFocus(); name.selectAll(); keys(name, true); }

    private void fresh() { int id = DeskSets.free(sets); if (id == 0) { page.say("Six sets fit. Remove one first."); return; } sets.add(new DeskSets.One(id, "")); desks.put(id, new Desk()); now = id; show(false, true); requestLayout(); performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); write(put(DeskSets.KEY, DeskSets.text(sets)) + "; " + deskCommand(id), "Sets"); main.postDelayed(() -> { if (now == id && isAttachedToWindow()) rename(); }, 360); }
    private void remove() {
        DeskSets.One o = DeskSets.by(sets, now); if (o == null || sets.size() < 2) return; sure.to = 0; int at = sets.indexOf(o); desks.put(now, new Desk()); String also = deskCommand(now); sets.remove(o); int next = sets.get(Math.min(at, sets.size() - 1)).id; for (int i = 0; i < where.length; i++) if (where[i] == now) where[i] = sets.get(0).id; desks.remove(now); now = next; show(false, true); requestLayout(); performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); write(put(DeskSets.KEY, DeskSets.text(sets)) + "; " + put(DeskSets.WHERE, DeskSets.text(where)) + "; " + also, "Sets");
    }

    private void opened(int place) {
        boolean on = on(place), mine = where[place] == now; if (!mine) { where[place] = now; write(put(DeskSets.WHERE, DeskSets.text(where)), "Opens from"); } if (!on || mine) turned(place, !on);
        show(false, false); opens[place].s += on && mine ? -3 : 3; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); Health.solved(ID, "Opens from");
    }
    private void turned(int place, boolean on) {
        int right = place % 2 == 0 ? 1 : 2; if (how == 0) { grips = arcs = 0; turn.turn(DeskArea.GRIPS, 0); turn.turn(DeskArea.ARCS, 0); how = 4; if (place != DeskSets.BUTTON) { tile = false; write(put(DeskSets.TILE, "0"), "Opens from"); } turn.turn(PixelDesk.KEY, how); }
        if (place == DeskSets.BUTTON) { tile = on; write(put(DeskSets.TILE, on ? "1" : "0"), "Opens from"); }
        else if (place <= DeskSets.SIDE_LEFT) turn.turn(DeskArea.GRIPS, grips = on ? grips | right : grips & ~right);
        else if (place <= DeskSets.ARC_LEFT) turn.turn(DeskArea.ARCS, arcs = on ? arcs | right : arcs & ~right);
        if (how != 0 && grips == 0 && arcs == 0 && !tile) turn.turn(PixelDesk.KEY, how = 0);
        wrote = android.os.SystemClock.uptimeMillis();
    }

    private void keys(EditText e, boolean on) { android.view.inputmethod.InputMethodManager m = (android.view.inputmethod.InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE); if (on) m.showSoftInput(e, 0); else m.hideSoftInputFromWindow(getWindowToken(), 0); }
    private void done(EditText e) { keys(e, false); rest.requestFocus(); if (e == field && field.length() > 0) field.setText(""); kick(); }
    private ScrollView scroll() { ViewParent p = getParent(); while (p != null && !(p instanceof ScrollView)) p = p.getParent(); return (ScrollView) p; }

    private void up(long wait) { postDelayed(() -> { ScrollView s = scroll(); if (!field.hasFocus() || s == null) return; int[] me = new int[2], it = new int[2]; getLocationOnScreen(me); s.getLocationOnScreen(it); s.smoothScrollBy(0, Math.round(me[1] + searchTop() - it[1] - 96 * d)); }, wait); }
    private void home() { ScrollView s = scroll(); if (s == null) return; int[] me = new int[2], it = new int[2]; getLocationOnScreen(me); s.getLocationOnScreen(it); s.smoothScrollBy(0, Math.round(me[1] - it[1] - 96 * d)); }
}
