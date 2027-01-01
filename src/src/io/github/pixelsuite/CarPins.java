package io.github.pixelsuite;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Looper;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Choreographer;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewTreeObserver;

import java.util.ArrayList;
import java.util.List;

final class CarPins extends android.widget.FrameLayout implements Choreographer.FrameCallback {
    private static final float ROW = 62, HEAD = 46, CELL = 92; private static final int COLUMNS = 5;
    private static java.lang.ref.WeakReference<CarPins> sShown; static void ready() { CarPins p = sShown == null ? null : sShown.get(); if (p != null && p.attached) p.load(); }
    private final class Row { final String name; final CarStudio.App app; final CarStudio.Go y = new CarStudio.Go(0, 230, 26), in = new CarStudio.Go(0, 250, 27), up = new CarStudio.Go(0, 420, 32); boolean gone; Row(String n, CarStudio.App a) { name = n; app = a; } }
    private static final class Fly { CarStudio.App app; Row to; float x, y; final CarStudio.Go p = new CarStudio.Go(0, 160, 22); }

    private static final class Tile { final CarStudio.App app; final String id, called; final CarStudio.Go x = new CarStudio.Go(0, 240, 27), y = new CarStudio.Go(0, 240, 27), in = new CarStudio.Go(0, 300, 27); float wait; Tile(CarStudio.App a, String id, String called) { app = a; this.id = id; this.called = called; } }
    private final ArrayList<Tile> tiles = new ArrayList<Tile>(); private final CarStudio.Go deep = new CarStudio.Go(1, 210, 28), focus = new CarStudio.Go(0, 300, 24), wipe = new CarStudio.Go(0, 340, 23), tail = new CarStudio.Go(0, 190, 28), none = new CarStudio.Go(0, 260, 30); private String asked = "", missed = ""; private android.widget.EditText field; private View rest; private static final float SEARCH = 60;
    private final CarStudio.Page page; private final boolean any; private final int text, soft, accent, card; private final float d; private final Handler main = new Handler(Looper.getMainLooper());
    private final ArrayList<Row> rows = new ArrayList<Row>(); private final ArrayList<Fly> flights = new ArrayList<Fly>(); private List<CarStudio.App> car = new ArrayList<CarStudio.App>(), phone = new ArrayList<CarStudio.App>(); private final CarStudio.Go tall = new CarStudio.Go(2, 200, 26); private final java.util.HashMap<String, CarStudio.Go> marks = new java.util.HashMap<String, CarStudio.Go>();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); private final TextPaint ink = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG); private final RectF r = new RectF(); private final Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL), plain = Typeface.create("sans-serif", Typeface.NORMAL);
    private boolean running, attached; private long last; private Row held; private float grabY, fingerY, downX, downY; private int mode; private final Rect seen = new Rect(); private CarStudio.App pressed; private boolean pressedPhone; private final CarStudio.Go press = new CarStudio.Go(0, 800, 48); private List<String> before;

    CarPins(Context c, boolean any, CarStudio.Page page, int text, int soft, int accent, int card) { super(c); this.any = any; this.page = page; this.text = text; this.soft = soft; this.accent = accent; this.card = card; d = getResources().getDisplayMetrics().density; line.setStyle(Paint.Style.STROKE); line.setStrokeCap(Paint.Cap.ROUND); setClickable(true); setWillNotDraw(false); setClipChildren(false); setDefaultFocusHighlightEnabled(false); setRevealOnFocusHint(false); if (any) search(c); setContentDescription(I18n.cs("Your pinned apps. Hold one to move it, tap an app below to pin it.")); }

    private void load() {
        List<CarStudio.App> c = CarStudio.carApps(), p = CarStudio.phoneApps(); if (c == null || p == null) return; car = new ArrayList<CarStudio.App>(c); phone = new ArrayList<CarStudio.App>(CarStudio.duos()); phone.addAll(p); boolean first = rows.isEmpty(); List<String> names = AutoPins.list(getContext()); if (names == null) names = CarStudio.usual(); ArrayList<Row> now = new ArrayList<Row>();
        for (String n : names) { CarStudio.App a = CarStudio.pin(n); if (a == null) continue; Row same = null; for (Row o : rows) if (o.name.equals(n) && !o.gone) same = o; if (same == null) { same = new Row(n, a); if (first) same.in.snap(1); else same.in.to = 1; } now.add(same); }
        rows.clear(); rows.addAll(now); if (any) tiles(); place(first); requestLayout(); kick();
    }
    private int count() { int n = 0; for (Row o : rows) if (!o.gone) n++; return n; }
    private void place(boolean snap) { int i = 0; for (Row o : rows) { if (o.gone) continue; o.y.to = i++ * ROW; if (snap || o.in.v == 0 && o.y.v == 0) o.y.snap(o.y.to); } tall.to = Math.max(1.35f, count()); if (snap) tall.snap(tall.to); }
    private List<String> names() { ArrayList<String> out = new ArrayList<String>(); for (Row o : rows) if (!o.gone) out.add(o.name); return out; }
    private boolean pinned(String name) { for (Row o : rows) if (!o.gone && o.name.equals(name)) return true; return false; }
    private void save() {
        final List<String> now = names(); CarStudio.livePins(now);
        page.run(() -> { final boolean ok = Root.run(AutoPins.command(now)) != null; main.post(() -> { if (ok) Health.solved("CarStudio", "Pins"); else { Health.problem("CarStudio", "Pins", "Your pinned apps aren't saved"); page.say("Couldn't save. Check root access and try again."); load(); } }); });
    }

    private static String plain(String s) { return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(java.util.Locale.ROOT).trim(); }
    private void tiles() {
        java.util.HashMap<String, Tile> was = new java.util.HashMap<String, Tile>(); for (Tile t : tiles) was.put(t.id, t); boolean first = tiles.isEmpty(); tiles.clear();
        for (int i = 0; i <= phone.size(); i++) { CarStudio.App a = at(phone, true, i); if (a == null) continue; String id = pinName(a, true); Tile t = was.get(id); if (t == null || t.app != a) { Tile n = new Tile(a, id, plain(name(a))); if (t != null) { n.x.snap(t.x.v); n.y.snap(t.y.v); n.in.snap(t.in.v); } t = n; } tiles.add(t); } sift(first);
    }

    private void sift(boolean snap) {
        String q = plain(asked); ArrayList<Tile> fits = new ArrayList<Tile>(); for (int pass = 0; pass < 3; pass++) for (Tile t : tiles) { int at = q.isEmpty() ? 0 : t.called.indexOf(q), how = at == 0 ? 0 : at < 0 ? 9 : t.called.contains(" " + q) ? 1 : 2; if (how == pass) fits.add(t); }
        java.util.HashSet<Tile> in = new java.util.HashSet<Tile>(fits); for (Tile t : tiles) if (!in.contains(t)) t.in.to = 0;
        for (int i = 0; i < fits.size(); i++) { Tile t = fits.get(i); boolean out = t.in.to == 0 && t.in.v < .05f; t.x.to = i % COLUMNS; t.y.to = i / COLUMNS; t.in.to = 1; if (snap || out) { t.x.snap(t.x.to); t.y.snap(t.y.to); } if (snap) t.in.snap(1); else if (out) t.wait = Math.min(i, 16) * .013f; }
        none.to = fits.isEmpty() && !tiles.isEmpty() ? 1 : 0; if (none.to == 1) missed = asked.trim(); deep.to = Math.max(1, (fits.size() + COLUMNS - 1) / COLUMNS); if (snap) { deep.snap(deep.to); none.snap(none.to); }
    }
    private void search(Context c) {
        rest = CarPage.rest(this); field = new android.widget.EditText(c); field.setRevealOnFocusHint(false); field.setBackground(null); field.setPadding(0, 0, 0, 0); field.setSingleLine(true); field.setTextSize(16); field.setTextColor(text); field.setHintTextColor(soft); field.setHint(I18n.cs("Search apps")); field.setTypeface(plain); field.setGravity(android.view.Gravity.CENTER_VERTICAL | android.view.Gravity.START); field.setIncludeFontPadding(false); field.setHighlightColor(fade(accent, .3f));
        field.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH | android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI);
        if (android.os.Build.VERSION.SDK_INT >= 29) try { android.graphics.drawable.GradientDrawable bar = new android.graphics.drawable.GradientDrawable(); bar.setColor(accent); bar.setSize(Math.round(2 * d), Math.round(22 * d)); bar.setCornerRadius(d); android.widget.TextView.class.getMethod("setTextCursorDrawable", android.graphics.drawable.Drawable.class).invoke(field, bar); } catch (Throwable t) { Health.caught(t); }
        field.addTextChangedListener(new android.text.TextWatcher() { @Override public void beforeTextChanged(CharSequence s, int a, int b, int n) { } @Override public void onTextChanged(CharSequence s, int a, int b, int n) { } @Override public void afterTextChanged(android.text.Editable s) { String now = s.toString(); if (now.equals(asked)) return; asked = now; wipe.to = field.hasFocus() || !asked.isEmpty() ? 1 : 0; sift(false); kick(); } });
        field.setOnFocusChangeListener((v, on) -> { focus.to = on ? 1 : 0; page.searching(on); wipe.to = on || !asked.isEmpty() ? 1 : 0; if (on) { tail.snap(Math.round(getResources().getDisplayMetrics().heightPixels * .62f / d)); requestLayout(); up(80); up(360); } else tail.to = 0; kick(); }); field.setOnEditorActionListener((v, action, e) -> { keys(false); return true; });
        addView(field, new LayoutParams(-1, Math.round(48 * d), android.view.Gravity.TOP | android.view.Gravity.LEFT));
    }
    private void keys(boolean on) { android.view.inputmethod.InputMethodManager m = (android.view.inputmethod.InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE); if (on) { field.requestFocus(); m.showSoftInput(field, 0); } else m.hideSoftInputFromWindow(getWindowToken(), 0); }
    private void done() { if (field == null) return; keys(false); rest.requestFocus(); if (field.length() > 0) field.setText(""); }

    private void up(long wait) {
        postDelayed(() -> { if (!field.hasFocus()) return; android.view.ViewParent p = getParent(); while (p != null && !(p instanceof android.widget.ScrollView)) p = p.getParent(); if (p == null) return; android.widget.ScrollView s = (android.widget.ScrollView) p; int[] me = new int[2]; getLocationOnScreen(me); s.smoothScrollBy(0, Math.round(me[1] + searchTop() - CarStudio.foot() - 14 * d)); }, wait);
    }
    private void seat() { if (field == null) return; int y = Math.round(searchTop() + d); if (field.getTop() != y) field.offsetTopAndBottom(y - field.getTop()); }
    @Override public boolean requestChildRectangleOnScreen(View child, Rect r, boolean now) { return false; }

    private float top() { return 38 * d; } private float cardHigh() { return (tall.v * ROW + 14) * d; } private float listTop() { return top() + cardHigh() + 18 * d; }
    private float gridHigh(int n) { return (HEAD + (n + COLUMNS - 1) / COLUMNS * CELL + 12) * d; }
    private float phoneTop() { return listTop() + gridHigh(car.size()); }
    private float searchTop() { return phoneTop() + 38 * d; } private float gridTop() { return searchTop() + SEARCH * d; }
    private float tilesHigh() { return (10 + deep.v * CELL + 12) * d; }
    @Override protected void onMeasure(int w, int h) { int wide = MeasureSpec.getSize(w); if (field != null) field.measure(MeasureSpec.makeMeasureSpec(Math.max(0, wide - Math.round(108 * d)), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(Math.round(48 * d), MeasureSpec.EXACTLY)); setMeasuredDimension(wide, Math.round((any ? gridTop() + Math.max(tilesHigh(), tail.v * d) : phoneTop() + 74 * d) + 10 * d)); }
    @Override protected void onLayout(boolean moved, int l, int t, int rr, int bb) { if (field == null) return; int x = Math.round(52 * d), y = Math.round(searchTop() + d); field.layout(x, y, x + field.getMeasuredWidth(), y + field.getMeasuredHeight()); }
    private final ViewTreeObserver.OnScrollChangedListener scrolled = this::invalidate;
    private final android.database.ContentObserver saved = new android.database.ContentObserver(main) { @Override public void onChange(boolean self) { List<String> now = AutoPins.list(getContext()); if (held == null && now != null && !now.equals(names())) load(); } };
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); attached = true; if (field != null) { focus.snap(0); wipe.snap(asked.isEmpty() ? 0 : 1); tail.snap(0); } sShown = new java.lang.ref.WeakReference<CarPins>(this); getViewTreeObserver().addOnScrollChangedListener(scrolled); getContext().getContentResolver().registerContentObserver(android.provider.Settings.Secure.getUriFor(AutoPins.KEY), false, saved); load(); }
    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); attached = running = false; if (sShown != null && sShown.get() == this) sShown = null; page.searching(false); Choreographer.getInstance().removeFrameCallback(this); getViewTreeObserver().removeOnScrollChangedListener(scrolled); getContext().getContentResolver().unregisterContentObserver(saved); main.removeCallbacksAndMessages(null); }

    private void kick() {
        invalidate(); if (!attached || running) return; if (!AppMotion.enabled(getContext())) { for (int i = rows.size() - 1; i >= 0; i--) { Row o = rows.get(i); o.y.snap(o.y.to); o.in.snap(o.in.to); if (o.gone) rows.remove(i); } for (CarStudio.Go g : marks.values()) g.snap(g.to); flights.clear(); for (Tile t : tiles) { t.x.snap(t.x.to); t.y.snap(t.y.to); t.in.snap(t.in.to); } boolean lay = tail.v != tail.to || deep.v != deep.to; for (CarStudio.Go g : new CarStudio.Go[]{deep, focus, wipe, tail, none}) g.snap(g.to); if (lay) requestLayout(); if (tall.v != tall.to) { tall.snap(tall.to); requestLayout(); } return; }
        running = true; last = 0; Choreographer.getInstance().postFrameCallback(this);
    }
    @Override public void doFrame(long now) {
        if (!running) return; float dt = last == 0 ? .008f : Math.min(.04f, (now - last) / 1e9f); last = now; boolean moves = held != null; if (tall.step(dt, .002f)) { moves = true; requestLayout(); } moves |= press.step(dt, .004f); if (any) { if (deep.step(dt, .002f) | tail.step(dt, .5f)) { moves = true; requestLayout(); } moves |= focus.step(dt, .004f) | wipe.step(dt, .004f) | none.step(dt, .004f); for (Tile t : tiles) { if (t.wait > 0 && t.in.to == 1) { t.wait -= dt; moves = true; } else moves |= t.in.step(dt, .004f); moves |= t.x.step(dt, .004f) | t.y.step(dt, .004f); } seat(); }
        for (int i = rows.size() - 1; i >= 0; i--) { Row o = rows.get(i); if (o != held) moves |= o.y.step(dt, .05f); moves |= o.in.step(dt, .004f) | o.up.step(dt, .004f); if (o.gone && o.in.v < .02f) rows.remove(i); }
        for (CarStudio.Go g : marks.values()) moves |= g.step(dt, .004f); for (int i = flights.size() - 1; i >= 0; i--) { Fly f = flights.get(i); f.p.step(dt, .004f); moves = true; if (f.p.v > .985f && Math.abs(f.p.s) < 1.2f) { flights.remove(i); f.to.in.snap(1); } }
        invalidate(); if (moves) Choreographer.getInstance().postFrameCallback(this); else running = false;
    }

    private static int fade(int color, float a) { return (color & 0xFFFFFF) | Math.round((color >>> 24) * Math.max(0, Math.min(1, a))) << 24; }
    private void write(Canvas c, CharSequence s, float x, float y, float size, int color, boolean strong, Paint.Align align) { ink.setTypeface(strong ? medium : plain); ink.setTextSize(size * d); ink.setColor(color); ink.setTextAlign(align); c.drawText(String.valueOf(s), x, y + size * d * .36f, ink); }
    private String cut(String s, float size, float room) { ink.setTypeface(plain); ink.setTextSize(size * d); return String.valueOf(TextUtils.ellipsize(s, ink, room, TextUtils.TruncateAt.END)); }
    private void icon(Canvas c, CarStudio.App a, float x, float y, float size, float alpha) { if (alpha <= .01f) return; if (a.pic == null) { CarStudio.picture(getContext(), a, Math.round(46 * d), main, this::invalidate); fill.setColor(fade(0x26808890, alpha)); c.drawCircle(x, y, size / 2, fill); return; } image.setAlpha(Math.round(255 * Math.min(1, alpha))); r.set(x - size / 2, y - size / 2, x + size / 2, y + size / 2); c.drawBitmap(a.pic, null, r, image); line.setStrokeWidth(size * .018f); line.setColor(fade(0x4D808890, alpha)); c.drawCircle(x, y, size / 2 - size * .009f, line); }
    private String name(CarStudio.App a) { return a.key.equals("phone") ? String.valueOf(I18n.cs(a.name)) : a.name; }

    @Override protected void onDraw(Canvas c) {
        try {
            if (!getLocalVisibleRect(seen)) return; float w = getWidth(), t = top(), h = cardHigh(); int n = count(); write(c, I18n.cs("Pinned"), 18 * d, 20 * d, 14, accent, true, Paint.Align.LEFT); write(c, n + " / " + AutoPins.ROOM, w - 18 * d, 20 * d, 13, soft, false, Paint.Align.RIGHT);
            fill.setColor(card); r.set(0, t, w, t + h); c.drawRoundRect(r, 26 * d, 26 * d, fill);
            if (n == 0) { line.setColor(fade(soft, .45f)); line.setStrokeWidth(1.4f * d); line.setPathEffect(new DashPathEffect(new float[]{7 * d, 6 * d}, 0)); r.set(14 * d, t + 14 * d, w - 14 * d, t + h - 14 * d); c.drawRoundRect(r, 16 * d, 16 * d, line); line.setPathEffect(null); write(c, I18n.cs("Tap an app below to pin it"), w / 2, t + h / 2, 14, soft, false, Paint.Align.CENTER); }
            c.save(); c.clipRect(0, t, w, t + h); for (Row o : rows) if (o != held) row(c, o, t); c.restore();
            grid(c, "Car apps", car, listTop(), false); if (any) phones(c, w); else { write(c, I18n.cs("Your phone's apps"), 18 * d, phoneTop() + 18 * d, 14, accent, true, Paint.Align.LEFT); write(c, I18n.cs("Turn on Any app in your car first"), 18 * d, phoneTop() + 46 * d, 14, soft, false, Paint.Align.LEFT); }
            if (held != null) row(c, held, t);
            for (Fly f : flights) { float p = f.p.v, q = f.p.in(), x = f.x + (34 * d - f.x) * p, y = f.y + (t + (7 + f.to.y.to + ROW / 2) * d - f.y) * p - (float) Math.sin(Math.PI * q) * 22 * d; icon(c, f.app, x, y, (48 - 8 * q) * d, 1); }
        } catch (Throwable x) { Health.problem("CarStudio", "Pins", String.valueOf(x)); }
    }
    private void row(Canvas c, Row o, float t) {
        float w = getWidth(), y = t + (7 + o.y.v + ROW / 2) * d, a = Math.min(1, o.in.in() * 1.3f), up = o.up.v; if (a <= .01f) return; boolean flying = false; for (Fly f : flights) flying |= f.to == o;
        c.save(); float z = 1 + .025f * up; c.scale(z, z, w / 2, y); if (up > .01f) { fill.setColor(blend(card, text, .06f)); fill.setShadowLayer(12 * d * up, 0, 5 * d * up, fade(0x40000000, up)); r.set(8 * d, y - ROW / 2 * d + 2 * d, w - 8 * d, y + ROW / 2 * d - 2 * d); c.drawRoundRect(r, 18 * d, 18 * d, fill); fill.clearShadowLayer(); }
        if (!flying) icon(c, o.app, 34 * d, y, 40 * d * (.6f + .4f * o.in.v), a); String n = cut(name(o.app), 16, w - 190 * d); write(c, n, 66 * d, y - 8 * d, 16, fade(text, a), false, Paint.Align.LEFT); write(c, I18n.cs(o.name.startsWith(AutoPins.PHONE_APP + AutoPairs.NAME) ? "Two apps" : o.name.startsWith(AutoPins.PHONE_APP) ? "Phone app" : "Car app"), 66 * d, y + 12 * d, 12.5f, fade(soft, a), false, Paint.Align.LEFT);
        float x = w - 76 * d; fill.setColor(fade(text, .08f * a)); c.drawCircle(x, y, 14 * d, fill); line.setColor(fade(soft, a)); line.setStrokeWidth(1.8f * d); float e = 4.4f * d; c.drawLine(x - e, y - e, x + e, y + e, line); c.drawLine(x - e, y + e, x + e, y - e, line); x = w - 32 * d; for (int i = -1; i < 2; i++) c.drawLine(x - 8 * d, y + i * 5 * d, x + 8 * d, y + i * 5 * d, line); c.restore();
    }
    private static int blend(int a, int b, float p) { return Color.rgb(Math.round(Color.red(a) + (Color.red(b) - Color.red(a)) * p), Math.round(Color.green(a) + (Color.green(b) - Color.green(a)) * p), Math.round(Color.blue(a) + (Color.blue(b) - Color.blue(a)) * p)); }
    private CarStudio.App at(List<CarStudio.App> of, boolean phoneList, int i) { return phoneList ? i == 0 ? CarStudio.pin(AutoPins.PHONE_APP + "io.github.roviandev.pixelsuite") : of.get(i - 1) : of.get(i); }
    private String pinName(CarStudio.App a, boolean phoneList) { return phoneList ? AutoPins.PHONE_APP + (a.key.equals("phone") ? "io.github.roviandev.pixelsuite" : a.key) : a.key; }
    private void grid(Canvas c, String title, List<CarStudio.App> of, float t, boolean phoneList) {
        int n = of.size(); float w = getWidth(), cw = w / COLUMNS; write(c, I18n.cs(title), 18 * d, t + 18 * d, 14, accent, true, Paint.Align.LEFT); fill.setColor(card); r.set(0, t + 36 * d, w, t + gridHigh(n)); c.drawRoundRect(r, 26 * d, 26 * d, fill);
        for (int i = 0; i < n; i++) {
            float y = t + (HEAD + i / COLUMNS * CELL + 32) * d, x = cw * (i % COLUMNS + .5f); if (y < seen.top - 70 * d || y > seen.bottom + 60 * d) continue; CarStudio.App a = of.get(i); if (a == null) continue; float down = a == pressed && phoneList == pressedPhone ? press.v : 0; icon(c, a, x, y, 48 * d * (1 - .1f * down), 1); write(c, cut(name(a), 11.5f, cw - 8 * d), x, y + 36 * d, 11.5f, text, false, Paint.Align.CENTER); mark(c, pinName(a, phoneList), x, y, 1);
        }
    }

    private void phones(Canvas c, float w) {
        write(c, I18n.cs("Your phone's apps"), 18 * d, phoneTop() + 18 * d, 14, accent, true, Paint.Align.LEFT); float t = searchTop(), p = Math.max(0, focus.v), m = t + 25 * d, grow = 1.5f * d * p; if (t < seen.bottom + 70 * d) {
            r.set(grow > 0 ? -0f : 0, t - grow, w, t + 50 * d + grow); fill.setColor(blend(card, accent, .1f * Math.min(1, p))); c.drawRoundRect(r, 26 * d, 26 * d, fill); if (p > .01f) { line.setColor(fade(accent, Math.min(1, p))); line.setStrokeWidth(2 * d * Math.min(1, p)); float in = d; r.inset(in, in); c.drawRoundRect(r, 25 * d, 25 * d, line); }
            float x = 28 * d, z = 1 + .12f * p; c.save(); c.rotate(-90 * (1 - p) * p * 2, x, m); c.scale(z, z, x, m); line.setColor(blend(soft | 0xFF000000, accent, Math.min(1, p))); line.setStrokeWidth(2.1f * d); c.drawCircle(x - 1.6f * d, m - 1.6f * d, 6.2f * d, line); c.drawLine(x + 3 * d, m + 3 * d, x + 7.6f * d, m + 7.6f * d, line); c.restore();
            float o = wipe.v; if (o > .02f) { x = w - 28 * d; c.save(); c.scale(o, o, x, m); c.rotate(90 * (1 - Math.min(1, o)), x, m); fill.setColor(fade(text, .1f)); c.drawCircle(x, m, 14 * d, fill); line.setColor(text); line.setStrokeWidth(1.8f * d); float e = 4.4f * d; c.drawLine(x - e, m - e, x + e, m + e, line); c.drawLine(x - e, m + e, x + e, m - e, line); c.restore(); }
        }
        t = gridTop(); float cw = w / COLUMNS; fill.setColor(card); r.set(0, t, w, t + tilesHigh()); c.drawRoundRect(r, 26 * d, 26 * d, fill); c.save(); c.clipRect(0, t, w, t + tilesHigh());
        for (Tile a : tiles) {
            float in = a.in.v; if (in <= .02f) continue; float y = t + (10 + a.y.v * CELL + 32) * d, x = cw * (a.x.v + .5f); if (y < seen.top - 70 * d || y > seen.bottom + 60 * d) continue; float down = a.app == pressed && pressedPhone ? press.v : 0, show = Math.min(1, a.in.in() * 1.4f), z = .5f + .5f * in;
            icon(c, a.app, x, y, 48 * d * z * (1 - .1f * down), show); write(c, cut(name(a.app), 11.5f, cw - 8 * d), x, y + 36 * d, 11.5f, fade(text, show), false, Paint.Align.CENTER); mark(c, a.id, x, y, z);
        } c.restore(); float n = Math.min(1, none.in()); if (n > .01f) write(c, cut(String.valueOf(I18n.cs("No apps match \u201C" + missed + "\u201D")), 14, w - 40 * d), w / 2, t + tilesHigh() / 2 + 8 * d * (1 - n), 14, fade(soft, n), false, Paint.Align.CENTER);
    }

    private void mark(Canvas c, String id, float x, float y, float z) {
        CarStudio.Go m = marks.get(id); boolean on = pinned(id); if (m == null) { if (!on) return; marks.put(id, m = new CarStudio.Go(1, 300, 22)); } if (m.to != (on ? 1 : 0)) { m.to = on ? 1 : 0; post(this::kick); } if (m.v <= .02f) return; float px = x + 17 * d * z, py = y - 17 * d * z, s = 9.5f * d * m.v * z; fill.setColor(card); c.drawCircle(px, py, s + 2 * d * m.v, fill); fill.setColor(accent); c.drawCircle(px, py, s, fill); line.setColor(light(accent) ? 0xFF111214 : 0xFFFFFFFF); line.setStrokeWidth(1.8f * d * m.v); c.drawLine(px - s * .4f, py, px - s * .08f, py + s * .34f, line); c.drawLine(px - s * .08f, py + s * .34f, px + s * .44f, py - s * .3f, line);
    }
    private static boolean light(int c) { return Color.red(c) * .3f + Color.green(c) * .59f + Color.blue(c) * .11f > 140; }

    private final Runnable hold = () -> { Row o = rowAt(downX, downY); if (o != null && mode == 1) grab(o); };
    private Row rowAt(float x, float y) { for (Row o : rows) if (!o.gone && Math.abs(y - (top() + (7 + o.y.v + ROW / 2) * d)) < ROW / 2 * d) return o; return null; }
    private void grab(Row o) { if (!page.allowed(AutoPins.KEY)) { mode = 0; page.locked(); return; } mode = 2; held = o; before = names(); grabY = fingerY - o.y.v * d; o.up.to = 1; if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true); performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); kick(); }
    private int cellAt(float x, float y) { float t = listTop(); int n = car.size(), i = (int) Math.floor((y / d - t / d - HEAD) / CELL) * COLUMNS + Math.min(COLUMNS - 1, (int) (x / (getWidth() / (float) COLUMNS))); return y < t + HEAD * d || i < 0 || i >= n || y > t + gridHigh(n) ? -1 : i; }
    private Tile tileAt(float x, float y) { if (!any || y < gridTop() || y > gridTop() + tilesHigh()) return null; float cw = getWidth() / (float) COLUMNS; for (Tile t : tiles) if (t.in.to == 1 && Math.abs(x - cw * (t.x.v + .5f)) < cw / 2 && Math.abs(y - gridTop() - (10 + t.y.v * CELL + 44) * d) < CELL / 2 * d) return t; return null; }
    private boolean onSearch(float y) { return any && y > searchTop() && y < searchTop() + 50 * d; }
    private void press(CarStudio.App a, boolean phoneList) { if (a != null) { pressed = a; pressedPhone = phoneList; press.to = 1; } else press.to = 0; kick(); }
    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: { downX = x; downY = fingerY = y; mode = 1; Row o = rowAt(x, y); if (o != null) { if (x > getWidth() - 56 * d) grab(o); else postDelayed(hold, 260); } else { int i = cellAt(x, y); Tile t = tileAt(x, y); if (i >= 0) press(car.get(i), false); else if (t != null) press(t.app, true); } return true; }
            case MotionEvent.ACTION_MOVE: fingerY = y; if (mode == 1 && Math.hypot(x - downX, y - downY) > ViewConfiguration.get(getContext()).getScaledTouchSlop()) { mode = 0; removeCallbacks(hold); press(null, false); }
                if (mode == 2 && held != null) { held.y.snap(Math.max(-8, Math.min((count() - 1) * ROW + 8, (y - grabY) / d))); int to = Math.max(0, Math.min(count() - 1, Math.round(held.y.v / ROW))), now = names().indexOf(held.name); if (to != now) { rows.remove(held); int at = 0, i = 0; while (at < rows.size() && i < to) if (!rows.get(at++).gone) i++; rows.add(at, held); float keep = held.y.v; place(false); held.y.snap(keep); CarStudio.livePins(names()); performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); } kick(); }
                return true;
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL: { removeCallbacks(hold); int was = mode; mode = 0; boolean up = e.getActionMasked() == MotionEvent.ACTION_UP; press(null, false); if (was == 2 && held != null) { Row o = held; held = null; o.up.to = 0; place(false); if (!names().equals(before)) save(); kick(); return true; } if (was == 1 && up) tap(x, y); return true; }
        }
        return super.onTouchEvent(e);
    }
    private void tap(float x, float y) {
        Row o = rowAt(x, y); if (o != null) { if (x > getWidth() - 98 * d && x < getWidth() - 54 * d) { playSoundEffect(android.view.SoundEffectConstants.CLICK); take(o); } return; }
        if (onSearch(y)) { if (x > getWidth() - 54 * d && wipe.to == 1) { playSoundEffect(android.view.SoundEffectConstants.CLICK); performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); if (field.length() > 0) field.setText(""); else done(); } else { if (field.length() > 0) field.setSelection(field.length()); keys(true); } return; }
        int i = cellAt(x, y); Tile t = tileAt(x, y); if (i < 0 && t == null) return; boolean phoneList = i < 0; CarStudio.App a = phoneList ? t.app : car.get(i); if (a == null) return; playSoundEffect(android.view.SoundEffectConstants.CLICK); String name = pinName(a, phoneList); for (Row r0 : rows) if (!r0.gone && r0.name.equals(name)) { take(r0); return; }
        if (!page.allowed(AutoPins.KEY)) { page.locked(); return; } if (count() >= AutoPins.ROOM) { page.say("Six apps fit on the bar. Take one off first."); return; }
        Row n = new Row(name, a); n.in.to = 1; rows.add(n); place(false); n.y.snap(n.y.to); Fly f = new Fly(); f.app = a; f.to = n; f.x = getWidth() / (float) COLUMNS * ((phoneList ? t.x.v : i % COLUMNS) + .5f); f.y = phoneList ? gridTop() + (10 + t.y.v * CELL + 32) * d : listTop() + (HEAD + i / COLUMNS * CELL + 32) * d; f.p.to = 1; if (AppMotion.enabled(getContext())) flights.add(f); performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); save(); kick(); if (field != null && (field.hasFocus() || !asked.isEmpty())) { Health.solved("CarStudio", "Search"); main.postDelayed(this::done, 420); }
    }
    private void take(Row o) { if (!page.allowed(AutoPins.KEY)) { page.locked(); return; } o.gone = true; o.in.to = 0; place(false); performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); save(); kick(); }
}
