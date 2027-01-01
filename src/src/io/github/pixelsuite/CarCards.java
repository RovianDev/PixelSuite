package io.github.pixelsuite;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;

final class CarCards extends CarPage {
    private static java.lang.ref.WeakReference<CarCards> sShown; private static final String[][] WAYS = {{"", "Android Auto's own", "Your music app, as always"}, {AutoCard.NOW, "What's playing on your phone", "Its picture, title and buttons, from any app"}, {AutoCard.APP, "An app", "Runs in the card while you're parked"}};
    private String mode = "", app = ""; private boolean first = true; private final CarStudio.Go way = spring(0, 300, 30), more = spring(0, 210, 27); private final java.util.HashMap<String, CarStudio.Go> marks = new java.util.HashMap<String, CarStudio.Go>(); private long wrote;
    CarCards(Context c, CarStudio.Page page, int text, int soft, int accent, int card) { super(c, page, text, soft, accent, card, "What the card next to the map shows."); }
    @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); sShown = new java.lang.ref.WeakReference<CarCards>(this); getContext().getContentResolver().registerContentObserver(Settings.Secure.getUriFor(AutoCard.KEY), false, saved); }
    @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); if (sShown != null && sShown.get() == this) sShown = null; getContext().getContentResolver().unregisterContentObserver(saved); }
    private final android.database.ContentObserver saved = new android.database.ContentObserver(main) { @Override public void onChange(boolean self) { if (android.os.SystemClock.uptimeMillis() - wrote > 1500) load(); } };
    static void ready() { CarCards p = sShown == null ? null : sShown.get(); if (p != null && p.isAttachedToWindow()) p.apps(); }
    @Override void load() { String v = Settings.Secure.getString(getContext().getContentResolver(), AutoCard.KEY); mode = AutoCard.mode(v); app = mode.isEmpty() ? "" : AutoCard.app(v); targets(); if (first) { way.snap(way.to); more.snap(more.to); } if (!phone.isEmpty()) first = false; requestLayout(); kick(); }
    private int at() { return AutoCard.NOW.equals(mode) ? 1 : AutoCard.APP.equals(mode) ? 2 : 0; } private void targets() { way.to = at(); more.to = mode.isEmpty() ? 0 : 1; }
    private boolean any() { return AutoCard.NOW.equals(mode); } private int cells() { return phone.size() + (any() ? 1 : 0); }
    private float top() { return 8 * d; } private float appsTop() { return top() + (3 * 70 + 14 + 18 + 42) * d; } @Override float high() { return top() + (3 * 70 + 14 + 24) * d + (42 * d + gridHigh(cells())) * Math.max(0, more.v); }

    @Override void paint(Canvas c, float w) {
        float t = top(), b = t + (3 * 70 + 14) * d; card(c, t, b);
        for (int i = 0; i < 3; i++) {
            float y = t + (7 + 70 * i + 35) * d, near = Math.max(0, 1 - Math.abs(way.v - i)), down = Integer.valueOf(i).equals(pressed) ? press.v : 0; if (near > .01f || down > .01f) { fill.setColor(fade(blend(text, accent, near), .1f * Math.max(near, down * .6f))); r.set(7 * d, y - 33 * d, w - 7 * d, y + 33 * d); c.drawRoundRect(r, 21 * d, 21 * d, fill); }
            line.setColor(blend(soft, accent, near)); line.setStrokeWidth(2 * d); float x = 32 * d; c.drawCircle(x, y, 10 * d, line); if (near > .01f) { fill.setColor(accent); c.drawCircle(x, y, 5.6f * d * near, fill); } write(c, cut(String.valueOf(I18n.cs(WAYS[i][1])), 16, w - 76 * d), 58 * d, y - 10 * d, 16, text, false, Paint.Align.LEFT); write(c, cut(String.valueOf(I18n.cs(WAYS[i][2])), 13, w - 76 * d), 58 * d, y + 12 * d, 13, soft, false, Paint.Align.LEFT);
        }
        if (more.v <= .01f) return; int s = more.v < 1 ? c.saveLayerAlpha(0, b, w, getHeight(), Math.round(255 * Math.max(0, more.v))) : c.save(); t = appsTop(); title(c, any() ? "From which app" : "Which app", t - 21 * d); card(c, t, t + gridHigh(cells()));
        for (int i = 0; i < cells(); i++) {
            float x = cellX(i), y = cellY(t, i); if (!shown(y)) continue; CarStudio.App a = any() ? i == 0 ? null : phone.get(i - 1) : phone.get(i); String key = a == null ? "" : a.key; Cell what = new Cell(0, i);
            if (a == null) { float q = 23.5f * d * (1 - .1f * (what.equals(pressed) ? press.v : 0)); fill.setColor(fade(accent, .2f)); c.drawCircle(x, y, q, fill); line.setColor(accent); line.setStrokeWidth(2.2f * d); for (int k = -1; k < 2; k++) { float h = (k == 0 ? 9 : 5.5f) * d; c.drawLine(x + k * 6.5f * d, y - h, x + k * 6.5f * d, y + h, line); } write(c, I18n.cs("Any app"), x, y + 36 * d, 11.5f, text, false, Paint.Align.CENTER); } else app(c, a, a.name, x, y, 48, what, text);
            boolean on = key.equals(app); CarStudio.Go m = marks.get(key); if (m == null) { if (!on) continue; marks.put(key, m = spring(first ? 1 : 0, 300, 22)); } if (m.to != (on ? 1 : 0)) { m.to = on ? 1 : 0; post(this::kick); } check(c, x + 17 * d, y - 17 * d, 9.5f * d * m.v);
        } c.restoreToCount(s);
    }
    @Override Object at(float x, float y) { int i = (int) Math.floor((y - top() - 7 * d) / (70 * d)); if (i >= 0 && i < 3) return i; i = more.to == 1 ? cell(x, y, appsTop(), cells()) : -1; return i >= 0 ? new Cell(0, i) : null; }
    @Override void tap(Object what) {
        click(); if (!page.allowed(AutoCard.KEY)) { page.locked(); return; } String was = app; if (what instanceof Integer) { String next = WAYS[(Integer) what][0]; if (next.equals(mode)) return; mode = next; if (AutoCard.APP.equals(mode) && app.isEmpty()) { app = "com.google.android.youtube"; boolean there = false; for (CarStudio.App a : phone) there |= a.key.equals(app); if (!there && !phone.isEmpty()) app = phone.get(0).key; } targets(); requestLayout(); } else { int i = ((Cell) what).index; app = any() ? i == 0 ? "" : phone.get(i - 1).key : phone.get(i).key; if (app.equals(was)) return; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); }
        String v = mode.isEmpty() ? "" : app.isEmpty() ? mode : mode + "," + app; wrote = android.os.SystemClock.uptimeMillis(); CarStudio.liveCard(v); save(v.isEmpty() ? "settings delete secure " + AutoCard.KEY : "settings put secure " + AutoCard.KEY + " '" + v + "'", "Card", this::load); kick();
    }
}
