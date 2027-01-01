package io.github.pixelsuite;

import android.content.Context;
import android.content.Intent;
import android.database.ContentObserver;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;

import java.util.ArrayList;
import java.util.List;

final class CarKeys extends CarPage {
    private static java.lang.ref.WeakReference<CarKeys> sShown;
    private static final String[] THEMES = {"System", "Light", "Dark", "Super Dark"};
    private static final String[] FROSTS = {"Solid", "Soft", "Glass"};
    private static final String[] ROUNDS = {"Sharp", "Round", "Pill"};
    private static final String[] SCALES = {"Small", "Normal", "Large"};
    private static final String[] DRAGS = {"All", "Corners", "Hidden"};

    private CarBoardConfig cfg = new CarBoardConfig();
    private List<CarBoardLangs.Lang> langs = new ArrayList<CarBoardLangs.Lang>();
    private boolean first = true;
    private long wrote;
    private int sliding = -1;

    private final CarStudio.Go gTheme = spring(0, 300, 26);
    private final CarStudio.Go gAccent = spring(1, 300, 26);
    private final CarStudio.Go gFrost = spring(0, 300, 26);
    private final CarStudio.Go gRound = spring(1, 300, 26);
    private final CarStudio.Go gBorder = spring(1, 300, 26);
    private final CarStudio.Go gWidth = spring(CarBoardConfig.DEF_W / 100f, 320, 28);
    private final CarStudio.Go gHeight = spring(CarBoardConfig.DEF_H / 100f, 320, 28);
    private final CarStudio.Go gScale = spring(1, 300, 26);
    private final CarStudio.Go gDrags = spring(0, 300, 26);
    private final CarStudio.Go gFree = spring(0, 300, 26);
    private final CarStudio.Go gNums = spring(1, 300, 26);
    private final CarStudio.Go gPopup = spring(1, 300, 26);
    private final CarStudio.Go gHaptic = spring(1, 300, 26);
    private final CarStudio.Go gLangBloom = spring(1, 260, 22);

    private final SearchLock lock;
    private final CarStudio.Go gLock = spring(1, 200, 28);
    @Override protected void onMeasure(int w, int h) { super.onMeasure(w, h); int s = MeasureSpec.makeMeasureSpec(Math.round(34 * d), MeasureSpec.EXACTLY); lock.measure(s, s); }
    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) { int s = Math.round(34 * d), x = getWidth() - Math.round(12 * d) - s, y = Math.round(card2Top() + 29 * d) - s / 2; lock.layout(x, y, x + s, y + s); }

    CarKeys(Context c, CarStudio.Page page, int text, int soft, int accent, int card) {
        super(c, page, text, soft, accent, card, "Choose how your car keyboard looks and works.");
        lock = SliderLock.view(c, AutoKeys.SIZE, text, r -> page.run(r), on -> { gLock.to = on ? .4f : 1; kick(); });
        addView(lock); gLock.snap(SliderLock.on(c, AutoKeys.SIZE) ? .4f : 1);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        sShown = new java.lang.ref.WeakReference<CarKeys>(this);
        Context c = getContext();
        for (String key : new String[]{AutoKeys.SIZE, AutoKeys.HEIGHT, AutoKeys.STYLE, SuperDark.KEY}) {
            c.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(key), false, saved);
        }
        load();
    }

    @Override protected void onDetachedFromWindow() {
        if (sShown != null && sShown.get() == this) sShown = null;
        try { getContext().getContentResolver().unregisterContentObserver(saved); } catch (Throwable ignored) { }
        super.onDetachedFromWindow();
    }

    private final ContentObserver saved = new ContentObserver(main) {
        @Override public void onChange(boolean self) {
            if (android.os.SystemClock.uptimeMillis() - wrote > 1000 && sliding < 0) load();
        }
    };

    static void moved(CarBoardConfig next) {
        CarKeys p = sShown == null ? null : sShown.get();
        if (p == null || next == null) return;
        p.cfg = next.copy();
        p.syncSprings(false);
        p.kick();
    }

    @Override void load() {
        Context c = getContext();
        cfg = CarBoardConfig.read(c);
        langs = CarBoardLangs.loadGboardLanguages(c);
        if (cfg.langIndex >= langs.size()) cfg.langIndex = 0;
        syncSprings(first);
        first = false;
        CarStudio.liveBoard(cfg);
        requestLayout();
        kick();
    }

    private void syncSprings(boolean snap) {
        gTheme.to = cfg.theme;
        gAccent.to = cfg.useAccent ? 1 : 0;
        gFrost.to = cfg.frost;
        gRound.to = cfg.round;
        gBorder.to = cfg.keyBorders ? 1 : 0;
        gWidth.to = cfg.width / 100f;
        gHeight.to = cfg.height / 100f;
        gScale.to = cfg.scale;
        gDrags.to = cfg.draggers;
        gFree.to = cfg.freePos ? 1 : 0;
        gNums.to = cfg.numberRow ? 1 : 0;
        gPopup.to = cfg.keyPopups ? 1 : 0;
        gHaptic.to = cfg.haptics ? 1 : 0;
        if (snap) {
            for (CarStudio.Go g : new CarStudio.Go[]{gTheme, gAccent, gFrost, gRound, gBorder, gWidth, gHeight, gScale, gDrags, gFree, gNums, gPopup, gHaptic}) {
                g.snap(g.to);
            }
        }
    }

    private boolean allowed() {
        if (page.allowed(AutoKeys.SIZE)) return true;
        page.locked();
        return false;
    }

    private void persist() {
        wrote = android.os.SystemClock.uptimeMillis();
        CarStudio.liveBoard(cfg);
        save(cfg.rootCommand(), "Car keyboard", this::load);
    }

    private float card1Top() { return 34 * d; }
    private float card1High() { return (88 + 4 * ROW + 14) * d; }
    private float card2Top() { return card1Top() + card1High() + 44 * d; }
    private float card2High() { return (2 * 76 + 4 * ROW + 14) * d; }
    private float card3Top() { return card2Top() + card2High() + 44 * d; }
    private float card3High() { return (3 * ROW + 14) * d; }
    private float card4Top() { return card3Top() + card3High() + 44 * d; }
    private float card4High() { return (58 + ROW + 14) * d; }

    @Override float high() { return card4Top() + card4High() + 18 * d; }

    @Override void paint(Canvas c, float w) {
        float l = 18 * d, rr = w - 18 * d;

        title(c, "Appearance", card1Top() - 16 * d);
        card(c, card1Top(), card1Top() + card1High());
        float themeTop = card1Top() + 7 * d;
        if ("theme".equals(pressed) && press.v > .01f) {
            fill.setColor(fade(text, .07f * press.v));
            r.set(6 * d, themeTop + 2 * d, w - 6 * d, themeTop + 86 * d);
            c.drawRoundRect(r, 20 * d, 20 * d, fill);
        }
        write(c, I18n.cs("Theme"), l, themeTop + 22 * d, 15.5f, text, false, Paint.Align.LEFT);
        pick(c, THEMES, rr, themeTop + 60 * d, gTheme.v, 1);

        float y = card1Top() + (7 + 88 + ROW / 2) * d;
        rowPress(c, w, y, "accent");
        write(c, cut(String.valueOf(I18n.cs("System accent color")), 15.5f, w - 102 * d), l, y - 9 * d, 15.5f, text, false, Paint.Align.LEFT);
        write(c, cut(String.valueOf(I18n.cs("Uses your phone's colors")), 12.5f, w - 102 * d), l, y + 11 * d, 12.5f, soft, false, Paint.Align.LEFT);
        toggle(c, rr, y, gAccent.v, 1);

        y += ROW * d;
        rowPress(c, w, y, "frost");
        float pl = pick(c, FROSTS, rr, y, gFrost.v, 1);
        write(c, cut(String.valueOf(I18n.cs("Background")), 15.5f, Math.max(40 * d, pl - l - 10 * d)), l, y, 15.5f, text, false, Paint.Align.LEFT);

        y += ROW * d;
        rowPress(c, w, y, "round");
        pl = pick(c, ROUNDS, rr, y, gRound.v, 1);
        write(c, cut(String.valueOf(I18n.cs("Key shape")), 15.5f, Math.max(40 * d, pl - l - 10 * d)), l, y, 15.5f, text, false, Paint.Align.LEFT);

        y += ROW * d;
        rowPress(c, w, y, "border");
        write(c, cut(String.valueOf(I18n.cs("Key borders")), 15.5f, w - 102 * d), l, y, 15.5f, text, false, Paint.Align.LEFT);
        toggle(c, rr, y, gBorder.v, 1);

        title(c, "Size and draggers", card2Top() - 16 * d);
        card(c, card2Top(), card2Top() + card2High());
        y = card2Top() + 7 * d;
        drawSlider(c, w, y, "Width", Math.round(cfg.widthFrac() * 100f) + "%", gWidth.v, sliding == 0);
        y += 76 * d;
        drawSlider(c, w, y, "Height", Math.round(cfg.heightFrac() * 100f) + "%", gHeight.v, sliding == 1);
        y += 76 * d + ROW / 2 * d;

        rowPress(c, w, y, "scale");
        pl = pick(c, SCALES, rr, y, gScale.v, 1);
        write(c, cut(String.valueOf(I18n.cs("Letters and icons")), 15.5f, Math.max(40 * d, pl - l - 10 * d)), l, y, 15.5f, text, false, Paint.Align.LEFT);

        y += ROW * d;
        rowPress(c, w, y, "draggers");
        pl = pick(c, DRAGS, rr, y, gDrags.v, 1);
        write(c, cut(String.valueOf(I18n.cs("Draggers")), 15.5f, Math.max(40 * d, pl - l - 10 * d)), l, y, 15.5f, text, false, Paint.Align.LEFT);

        y += ROW * d;
        rowPress(c, w, y, "free");
        write(c, I18n.cs("Free position"), l, y - 9 * d, 15.5f, text, false, Paint.Align.LEFT);
        write(c, cut(String.valueOf(I18n.cs("Drag the keyboard anywhere on your car screen")), 12.5f, w - 110 * d), l, y + 11 * d, 12.5f, soft, false, Paint.Align.LEFT);
        toggle(c, rr, y, gFree.v, 1);

        y += ROW * d;
        rowPress(c, w, y, "reset");
        write(c, I18n.cs("Reset size and position"), l, y, 15.5f, accent, true, Paint.Align.LEFT);

        title(c, "Typing and layout", card3Top() - 16 * d);
        card(c, card3Top(), card3Top() + card3High());
        y = card3Top() + (7 + ROW / 2) * d;
        rowPress(c, w, y, "nums");
        write(c, I18n.cs("Number row"), l, y - 9 * d, 15.5f, text, false, Paint.Align.LEFT);
        write(c, cut(String.valueOf(I18n.cs("Always show 1–0 above the letters")), 12.5f, w - 110 * d), l, y + 11 * d, 12.5f, soft, false, Paint.Align.LEFT);
        toggle(c, rr, y, gNums.v, 1);

        y += ROW * d;
        rowPress(c, w, y, "popup");
        write(c, I18n.cs("Key pop-ups"), l, y, 15.5f, text, false, Paint.Align.LEFT);
        toggle(c, rr, y, gPopup.v, 1);

        y += ROW * d;
        rowPress(c, w, y, "haptic");
        write(c, I18n.cs("Haptic feedback"), l, y, 15.5f, text, false, Paint.Align.LEFT);
        toggle(c, rr, y, gHaptic.v, 1);

        title(c, "Languages from Gboard", card4Top() - 16 * d);
        card(c, card4Top(), card4Top() + card4High());
        float chipY = card4Top() + 34 * d;
        float cx = l;
        int onAccent = light(accent) ? 0xFF111214 : 0xFFFFFFFF;
        for (int i = 0; i < langs.size(); i++) {
            CarBoardLangs.Lang lg = langs.get(i);
            boolean sel = i == cfg.langIndex;
            float cw = wide(lg.label, 13.5f, sel) + 28 * d;
            if (cx + cw > rr && i > 0) break;
            float sc = sel ? (.92f + .08f * gLangBloom.v) : 1f;
            c.save();
            c.scale(sc, sc, cx + cw / 2f, chipY);
            fill.setColor(sel ? accent : fade(text, .09f));
            r.set(cx, chipY - 17 * d, cx + cw, chipY + 17 * d);
            c.drawRoundRect(r, 17 * d, 17 * d, fill);
            write(c, lg.label, cx + cw / 2f, chipY, 13.5f, sel ? onAccent : text, sel, Paint.Align.CENTER);
            c.restore();
            cx += cw + 8 * d;
        }
        float manageY = card4Top() + (58 + ROW / 2) * d;
        rowPress(c, w, manageY, "gboard_langs");
        write(c, I18n.cs("Manage languages in Gboard"), l, manageY - 9 * d, 15.5f, text, false, Paint.Align.LEFT);
        write(c, cut(String.valueOf(I18n.cs("Your car keyboard uses every language you turn on in Gboard")), 12.5f, w - 56 * d), l, manageY + 11 * d, 12.5f, soft, false, Paint.Align.LEFT);

        line.setColor(soft);
        line.setStrokeWidth(2 * d);
        c.drawLine(rr - 8 * d, manageY - 6 * d, rr - 2 * d, manageY, line);
        c.drawLine(rr - 2 * d, manageY, rr - 8 * d, manageY + 6 * d, line);
    }

    private void rowPress(Canvas c, float w, float y, Object key) {
        if (!key.equals(pressed) || press.v <= .01f) return;
        fill.setColor(fade(text, .07f * press.v));
        r.set(6 * d, y - ROW / 2 * d + 2 * d, w - 6 * d, y + ROW / 2 * d - 2 * d);
        c.drawRoundRect(r, 20 * d, 20 * d, fill);
    }

    private void drawSlider(Canvas c, float w, float topY, String label, String value, float frac, boolean active) {
        float l = 18 * d, rr = w - 18 * d;
        write(c, I18n.cs(label), l, topY + 22 * d, 15.5f, text, false, Paint.Align.LEFT);
        write(c, value, rr - 34 * d, topY + 22 * d, 13.5f, accent, true, Paint.Align.RIGHT);
        int faded = gLock.in() < .995f ? c.saveLayerAlpha(0, topY + 34 * d, w, topY + 72 * d, Math.round(255 * gLock.in())) : c.save();
        float ty = topY + 52 * d;
        float trackL = l + 6 * d, trackR = rr - 6 * d;
        float clamped = Math.max(0f, Math.min(1f, frac));
        float knobX = trackL + (trackR - trackL) * clamped;
        line.setStrokeWidth(5 * d);
        line.setColor(fade(text, .12f));
        c.drawLine(trackL, ty, trackR, ty, line);
        line.setColor(accent);
        c.drawLine(trackL, ty, knobX, ty, line);
        fill.setColor(accent);
        c.drawCircle(knobX, ty, (active ? 11.5f : 9.5f) * d, fill);
        fill.setColor(light(accent) ? 0xFF111214 : 0xFFFFFFFF);
        c.drawCircle(knobX, ty, (active ? 4.2f : 3.2f) * d, fill);
        c.restoreToCount(faded);
    }

    private int hitSlider(float y) {
        float t = card2Top() + 7 * d;
        if (y >= t && y < t + 76 * d) return 0;
        if (y >= t + 76 * d && y < t + 152 * d) return 1;
        return -1;
    }

    private void updateSlider(float x) {
        float trackL = 24 * d, trackR = getWidth() - 24 * d;
        float frac = Math.max(0f, Math.min(1f, (x - trackL) / Math.max(1f, trackR - trackL)));
        int pct = Math.round(frac * 100f);
        if (sliding == 0) {
            cfg.width = pct;
            gWidth.snap(frac);
        } else if (sliding == 1) {
            cfg.height = pct;
            gHeight.snap(frac);
        }
        CarStudio.liveBoard(cfg);
        invalidate();
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        float x = e.getX(), y = e.getY();
        if (a == MotionEvent.ACTION_DOWN) {
            int s = hitSlider(y);
            if (s >= 0) {
                if (!allowed()) return true;
                if (SliderLock.on(getContext(), AutoKeys.SIZE)) { performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); lock.refuse(); return true; }
                sliding = s;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                updateSlider(x);
                return true;
            }
        } else if (sliding >= 0) {
            if (a == MotionEvent.ACTION_MOVE) {
                updateSlider(x);
                return true;
            }
            if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                updateSlider(x);
                sliding = -1;
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                persist();
                return true;
            }
        }
        return super.onTouchEvent(e);
    }

    @Override Object at(float x, float y) {

        float y1 = card1Top() + 7 * d;
        if (y >= y1 && y < y1 + 88 * d) return "theme";
        float y1b = y1 + 88 * d;
        if (y >= y1b && y < y1b + 4 * ROW * d) {
            int idx = (int) ((y - y1b) / (ROW * d));
            return new String[]{"accent", "frost", "round", "border"}[Math.max(0, Math.min(3, idx))];
        }

        float y2 = card2Top() + (7 + 152) * d;
        if (y >= y2 && y < y2 + 4 * ROW * d) {
            int idx = (int) ((y - y2) / (ROW * d));
            return new String[]{"scale", "draggers", "free", "reset"}[Math.max(0, Math.min(3, idx))];
        }

        float y3 = card3Top() + 7 * d;
        if (y >= y3 && y < y3 + 3 * ROW * d) {
            int idx = (int) ((y - y3) / (ROW * d));
            return new String[]{"nums", "popup", "haptic"}[Math.max(0, Math.min(2, idx))];
        }

        float chipTop = card4Top() + 10 * d, chipBot = card4Top() + 58 * d;
        if (y >= chipTop && y < chipBot) {
            float cx = 18 * d, rr = getWidth() - 18 * d;
            for (int i = 0; i < langs.size(); i++) {
                float cw = wide(langs.get(i).label, 13.5f, i == cfg.langIndex) + 28 * d;
                if (cx + cw > rr && i > 0) break;
                if (x >= cx - 4 * d && x <= cx + cw + 4 * d) return Integer.valueOf(i);
                cx += cw + 8 * d;
            }
        }
        float manageTop = card4Top() + 58 * d;
        if (y >= manageTop && y < manageTop + ROW * d) return "gboard_langs";
        return null;
    }

    @Override void tap(Object what) {
        click();
        if ("gboard_langs".equals(what)) {
            openGboardLanguages();
            return;
        }
        if (!allowed()) return;
        float rr = getWidth() - 18 * d;
        if (what instanceof Integer) {
            int idx = (Integer) what;
            if (idx >= 0 && idx < langs.size()) {
                cfg.langIndex = idx;
                gLangBloom.snap(0f);
                gLangBloom.to = 1f;
                persist();
            }
            return;
        }
        String k = String.valueOf(what);
        if ("theme".equals(k)) {
            int p = picked(THEMES, rr, tapX);
            cfg.theme = p >= 0 ? p : (cfg.theme + 1) % THEMES.length;
        } else if ("accent".equals(k)) {
            cfg.useAccent = !cfg.useAccent;
        } else if ("frost".equals(k)) {
            int p = picked(FROSTS, rr, tapX);
            cfg.frost = p >= 0 ? p : (cfg.frost + 1) % FROSTS.length;
        } else if ("round".equals(k)) {
            int p = picked(ROUNDS, rr, tapX);
            cfg.round = p >= 0 ? p : (cfg.round + 1) % ROUNDS.length;
        } else if ("border".equals(k)) {
            cfg.keyBorders = !cfg.keyBorders;
        } else if ("scale".equals(k)) {
            int p = picked(SCALES, rr, tapX);
            cfg.scale = p >= 0 ? p : (cfg.scale + 1) % SCALES.length;
        } else if ("draggers".equals(k)) {
            int p = picked(DRAGS, rr, tapX);
            cfg.draggers = p >= 0 ? p : (cfg.draggers + 1) % DRAGS.length;
        } else if ("free".equals(k)) {
            cfg.freePos = !cfg.freePos;
            if (!cfg.freePos) { cfg.posX = 50; cfg.posY = 100; }
        } else if ("reset".equals(k)) {
            cfg.resetGeometry();
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            page.say("Keyboard size and position reset");
        } else if ("nums".equals(k)) {
            cfg.numberRow = !cfg.numberRow;
        } else if ("popup".equals(k)) {
            cfg.keyPopups = !cfg.keyPopups;
        } else if ("haptic".equals(k)) {
            cfg.haptics = !cfg.haptics;
        } else return;

        syncSprings(false);
        persist();
        kick();
    }

    private void openGboardLanguages() {
        Context c = getContext();
        try {
            Intent i = new Intent();
            i.setClassName(CarBoardLangs.GBOARD_PKG, "com.google.android.apps.inputmethod.latin.preference.SettingsActivity");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
            return;
        } catch (Throwable ignored) { }
        try {
            Intent i = new Intent(Settings.ACTION_INPUT_METHOD_SUBTYPE_SETTINGS);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            c.startActivity(i);
        } catch (Throwable t) {
            try {
                c.startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Throwable ignored) { page.say("Open Gboard settings to manage languages."); }
        }
    }
}
