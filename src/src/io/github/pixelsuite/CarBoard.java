package io.github.pixelsuite;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Region;
import android.graphics.Typeface;
import android.view.MotionEvent;
import android.view.inputmethod.EditorInfo;

import java.util.ArrayList;
import java.util.List;

final class CarBoard {
    interface Host {
        void onCommit(String text);
        void onDelete();
        void onCursorMove(int delta);
        void onAction(int actionId);
        void onDismiss();
        void onGeometryChanged(CarBoardConfig cfg, boolean finished);
        void onLangChanged(int index);
        void onBoundsChanged(Rect boardPx);
        void onHaptic(boolean strong);
        void requestFrame();
        void scheduleLongPress(Runnable r, long delayMs);
        void cancelLongPress();
        void scheduleRepeat(Runnable r, long delayMs);
        void cancelRepeat();
    }

    static final int LAYER_ABC = 0, LAYER_SYM1 = 1, LAYER_SYM2 = 2, LAYER_EMOJI = 3;
    static final int KIND_CHAR = 0, KIND_SHIFT = 1, KIND_BACKSPACE = 2, KIND_SYMBOLS = 3,
            KIND_EMOJI = 4, KIND_GLOBE = 5, KIND_SPACE = 6, KIND_ACTION = 7, KIND_HIDE = 8, KIND_SYM_MORE = 9;
    static final int DRAG_NONE = 0, DRAG_TL = 1, DRAG_TR = 2, DRAG_MID = 3, DRAG_MOVE = 4;

    static final class Key {
        final RectF rect = new RectF();
        String label = "";
        String output = "";
        int kind = KIND_CHAR;
        boolean accent;
        boolean modifier;
        boolean active;
        float press;
    }

    private final Host host;
    CarBoardConfig cfg = new CarBoardConfig();
    CarBoardConfig.Palette pal;
    List<CarBoardLangs.Lang> langs = new ArrayList<CarBoardLangs.Lang>();
    int langIndex;
    int layer = LAYER_ABC;
    int shiftState;
    int imeAction = EditorInfo.IME_ACTION_SEARCH;
    boolean previewMode;
    Boolean previewDark;

    final RectF area = new RectF();
    final RectF board = new RectF();
    final Rect boardInt = new Rect();
    final ArrayList<Key> keys = new ArrayList<Key>();
    float dp = 1f;

    final CarStudio.Go bloom = new CarStudio.Go(0, 230, 22);
    final CarStudio.Go layerBloom = new CarStudio.Go(1, 290, 24);
    final CarStudio.Go popupBloom = new CarStudio.Go(0, 380, 26);
    final CarStudio.Go altBloom = new CarStudio.Go(0, 310, 23);
    final CarStudio.Go dragBloom = new CarStudio.Go(0, 300, 25);

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Path path = new Path();
    private final RectF tmp = new RectF();
    private final Typeface med = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    private final Typeface reg = Typeface.create("sans-serif", Typeface.NORMAL);

    private int dragMode = DRAG_NONE;
    private float downX, downY, dragStartW, dragStartH, dragStartX, dragStartY;
    private Key pressedKey;
    private Key popupKey;
    private boolean spaceSliding;
    private float spaceSlideAccum;
    private long lastShiftTap;
    private boolean dismissing;

    private boolean altOpen;
    private boolean altIsLang;
    private String[] altItems;
    private int altSelected = -1;
    private final RectF altRect = new RectF();
    private final ArrayList<RectF> altCells = new ArrayList<RectF>();

    private final Runnable repeatDelete = new Runnable() {
        @Override public void run() {
            if (pressedKey != null && pressedKey.kind == KIND_BACKSPACE) {
                host.onDelete();
                if (cfg.haptics) host.onHaptic(false);
                host.scheduleRepeat(this, 55);
            }
        }
    };

    CarBoard(Host host) {
        this.host = host;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        textPaint.setTextAlign(Paint.Align.CENTER);
        langs.add(CarBoardLangs.forTag("en-US", "qwerty"));
    }

    void sync(Context c, CarBoardConfig next, List<CarBoardLangs.Lang> discovered) {
        if (next != null) cfg = next.copy();
        if (discovered != null && !discovered.isEmpty()) langs = discovered;
        langIndex = Math.max(0, Math.min(langs.size() - 1, cfg.langIndex));
        pal = cfg.resolve(c, previewDark);
        if (!area.isEmpty()) layout();
        host.requestFrame();
    }

    void refreshTheme(Context c) {
        pal = cfg.resolve(c, previewDark);
        host.requestFrame();
    }

    void setEditorInfo(EditorInfo info) {
        int act = EditorInfo.IME_ACTION_DONE;
        if (info != null) {
            int masked = info.imeOptions & EditorInfo.IME_MASK_ACTION;
            if (masked != EditorInfo.IME_ACTION_NONE && masked != EditorInfo.IME_ACTION_UNSPECIFIED) act = masked;
            int cls = info.inputType & EditorInfo.TYPE_MASK_CLASS;
            if (cls == EditorInfo.TYPE_CLASS_NUMBER || cls == EditorInfo.TYPE_CLASS_PHONE) layer = LAYER_SYM1;
            else layer = LAYER_ABC;
        }
        imeAction = act;
        shiftState = 0;
        if (!area.isEmpty()) layout();
        host.requestFrame();
    }

    void open(boolean animate) {
        dismissing = false;
        closeAlt();
        if (animate) {
            bloom.snap(0f);
            bloom.to = 1f;
        } else {
            bloom.snap(1f);
        }
        host.requestFrame();
    }

    void close(boolean animate) {
        closeAlt();
        if (!animate) {
            bloom.snap(0f);
            dismissing = false;
            host.requestFrame();
            return;
        }
        dismissing = true;
        bloom.to = 0f;
        host.requestFrame();
    }

    boolean isOpen() { return bloom.to > .5f || bloom.v > .02f; }
    boolean isDragging() { return dragMode != DRAG_NONE; }

    CarBoardLangs.Lang currentLang() {
        if (langs.isEmpty()) langs.add(CarBoardLangs.forTag("en-US", "qwerty"));
        if (langIndex < 0 || langIndex >= langs.size()) langIndex = 0;
        return langs.get(langIndex);
    }

    void selectLang(int index) {
        if (langs.isEmpty()) return;
        langIndex = ((index % langs.size()) + langs.size()) % langs.size();
        cfg.langIndex = langIndex;
        layer = LAYER_ABC;
        shiftState = 0;
        layerBloom.snap(.88f);
        layerBloom.to = 1f;
        layout();
        host.onLangChanged(langIndex);
        host.requestFrame();
    }

    void setArea(float l, float t, float r, float b, float unitDp) {
        if (Math.abs(area.left - l) < .5f && Math.abs(area.top - t) < .5f
                && Math.abs(area.right - r) < .5f && Math.abs(area.bottom - b) < .5f
                && Math.abs(dp - unitDp) < .01f && !keys.isEmpty()) return;
        area.set(l, t, r, b);
        dp = Math.max(.4f, unitDp);
        layout();
    }

    void layout() {
        float aw = area.width(), ah = area.height();
        if (aw < 20 || ah < 20) return;

        float margin = 6f * dp;
        float topClear = (cfg.draggers != CarBoardConfig.DRAG_HIDDEN ? 20f : 8f) * dp;
        float bottomExtra = (cfg.freePos && cfg.draggers == CarBoardConfig.DRAG_ALL ? 16f : 0f) * dp;

        float maxW = Math.max(80f * dp, aw - 2f * margin);
        float maxH = Math.max(60f * dp, ah - topClear - margin - bottomExtra);
        float bw = Math.min(maxW, Math.max(Math.min(maxW, 180f * dp), aw * cfg.widthFrac()));
        float bh = Math.min(maxH, Math.max(Math.min(maxH, 92f * dp), ah * cfg.heightFrac()));

        float cx = cfg.freePos
            ? area.left + margin + bw / 2f + Math.max(0f, aw - 2f * margin - bw) * (cfg.posX / 100f)
            : area.centerX();
        float bottomY = cfg.freePos
            ? area.top + topClear + bh + Math.max(0f, ah - topClear - margin - bottomExtra - bh) * (cfg.posY / 100f)
            : area.bottom - margin - bottomExtra;

        float bl = Math.max(area.left + margin, Math.min(area.right - margin - bw, cx - bw / 2f));
        float bt = Math.max(area.top + topClear, Math.min(area.bottom - margin - bottomExtra - bh, bottomY - bh));
        board.set(bl, bt, bl + bw, bt + bh);
        boardInt.set(Math.round(board.left), Math.round(board.top), Math.round(board.right), Math.round(board.bottom));
        host.onBoundsChanged(boardInt);

        keys.clear();
        float padX = Math.max(3f * dp, bw * .014f);
        float padY = Math.max(3f * dp, bh * .026f);
        float gapX = Math.max(2f * dp, bw * .0095f);
        float gapY = Math.max(2.2f * dp, bh * .022f);

        CarBoardLangs.Lang lang = currentLang();
        boolean showNumRow = cfg.numberRow && layer == LAYER_ABC;
        int totalRows = showNumRow ? 5 : 4;
        float innerW = bw - 2f * padX;
        float innerH = bh - 2f * padY;

        float numWeight = showNumRow ? .74f : 0f;
        float weightSum = numWeight + 4f;
        float availH = innerH - gapY * (totalRows - 1);
        float unitRowH = availH / weightSum;
        float y = bt + padY;

        if (showNumRow) {
            float rh = unitRowH * numWeight;
            addUniformRow(CarBoardLangs.DIGITS, bl + padX, y, innerW, rh, gapX, false);
            y += rh + gapY;
        }

        String[][] rows;
        if (layer == LAYER_SYM1) rows = lang.rtl ? CarBoardLangs.SYM_1_AR : CarBoardLangs.SYM_1;
        else if (layer == LAYER_SYM2) rows = CarBoardLangs.SYM_2;
        else if (layer == LAYER_EMOJI) rows = CarBoardLangs.EMOJI_ROWS;
        else rows = shiftState > 0 ? lang.upper : lang.lower;

        addUniformRow(rows[0], bl + padX, y, innerW, unitRowH, gapX, false);
        y += unitRowH + gapY;

        float row1Ratio = rows[1].length < rows[0].length ? Math.max(.86f, (rows[1].length + .3f) / (float) rows[0].length) : 1f;
        float row1W = innerW * row1Ratio;
        addUniformRow(rows[1], bl + padX + (innerW - row1W) / 2f, y, row1W, unitRowH, gapX, false);
        y += unitRowH + gapY;

        int r2Count = rows[2].length;
        float modWeight = r2Count >= 10 ? 1.15f : 1.38f;
        float r2WeightSum = r2Count + 2f * modWeight;
        float r2UnitW = (innerW - gapX * (r2Count + 1)) / r2WeightSum;
        float x = bl + padX;
        Key leftMod = new Key();
        leftMod.rect.set(x, y, x + r2UnitW * modWeight, y + unitRowH);
        leftMod.modifier = true;
        if (layer == LAYER_ABC) {
            leftMod.kind = KIND_SHIFT;
            leftMod.active = shiftState > 0;
        } else if (layer == LAYER_SYM1 || layer == LAYER_SYM2) {
            leftMod.kind = KIND_SYM_MORE;
            leftMod.label = layer == LAYER_SYM1 ? "=\\<" : lang.symLabel;
        } else {
            leftMod.kind = KIND_SYMBOLS;
            leftMod.label = lang.symLabel;
        }
        keys.add(leftMod);
        x = leftMod.rect.right + gapX;

        for (int i = 0; i < r2Count; i++) {
            Key k = new Key();
            k.rect.set(x, y, x + r2UnitW, y + unitRowH);
            k.label = rows[2][i];
            k.output = rows[2][i];
            k.kind = KIND_CHAR;
            keys.add(k);
            x = k.rect.right + gapX;
        }

        Key bs = new Key();
        bs.rect.set(x, y, bl + padX + innerW, y + unitRowH);
        bs.kind = KIND_BACKSPACE;
        bs.modifier = true;
        keys.add(bs);
        y += unitRowH + gapY;

        boolean showGlobe = langs.size() > 1;
        float wSym = 1.35f, wEmo = .92f, wGlobe = showGlobe ? .92f : 0f, wDot = .86f, wAct = 1.48f, wHide = .86f;
        float wSpace = showGlobe ? 3.65f : 4.57f;
        int bottomCount = showGlobe ? 7 : 6;
        float bTotalW = wSym + wEmo + wGlobe + wSpace + wDot + wAct + wHide;
        float bUnit = (innerW - gapX * (bottomCount - 1)) / bTotalW;
        float bx = bl + padX;

        Key kSym = new Key();
        kSym.rect.set(bx, y, bx + bUnit * wSym, y + unitRowH);
        kSym.kind = KIND_SYMBOLS;
        kSym.modifier = true;
        kSym.label = layer == LAYER_ABC ? lang.symLabel : lang.abcLabel;
        keys.add(kSym);
        bx = kSym.rect.right + gapX;

        Key kEmo = new Key();
        kEmo.rect.set(bx, y, bx + bUnit * wEmo, y + unitRowH);
        kEmo.kind = KIND_EMOJI;
        kEmo.modifier = true;
        kEmo.active = layer == LAYER_EMOJI;
        keys.add(kEmo);
        bx = kEmo.rect.right + gapX;

        if (showGlobe) {
            Key kGlobe = new Key();
            kGlobe.rect.set(bx, y, bx + bUnit * wGlobe, y + unitRowH);
            kGlobe.kind = KIND_GLOBE;
            kGlobe.modifier = true;
            keys.add(kGlobe);
            bx = kGlobe.rect.right + gapX;
        }

        Key kSpace = new Key();
        kSpace.rect.set(bx, y, bx + bUnit * wSpace, y + unitRowH);
        kSpace.kind = KIND_SPACE;
        kSpace.label = lang.label;
        kSpace.output = " ";
        keys.add(kSpace);
        bx = kSpace.rect.right + gapX;

        Key kDot = new Key();
        kDot.rect.set(bx, y, bx + bUnit * wDot, y + unitRowH);
        kDot.kind = KIND_CHAR;
        kDot.modifier = true;
        kDot.label = lang.rtl ? "،" : ".";
        kDot.output = kDot.label;
        keys.add(kDot);
        bx = kDot.rect.right + gapX;

        Key kAct = new Key();
        kAct.rect.set(bx, y, bx + bUnit * wAct, y + unitRowH);
        kAct.kind = KIND_ACTION;
        kAct.accent = true;
        keys.add(kAct);
        bx = kAct.rect.right + gapX;

        Key kHide = new Key();
        kHide.rect.set(bx, y, bl + padX + innerW, y + unitRowH);
        kHide.kind = KIND_HIDE;
        kHide.modifier = true;
        keys.add(kHide);
    }

    private void addUniformRow(String[] items, float left, float top, float width, float height, float gapX, boolean mod) {
        if (items == null || items.length == 0) return;
        float kw = (width - gapX * (items.length - 1)) / items.length;
        float x = left;
        for (int i = 0; i < items.length; i++) {
            Key k = new Key();
            k.rect.set(x, top, x + kw, top + height);
            k.label = items[i];
            k.output = items[i];
            k.kind = KIND_CHAR;
            k.modifier = mod;
            keys.add(k);
            x += kw + gapX;
        }
    }

    void fillTouchableRegion(Region out) {
        out.setEmpty();
        if (board.isEmpty()) return;
        int pad = Math.round(8f * dp);
        out.union(new Rect(Math.round(board.left - pad), Math.round(board.top - pad),
                Math.round(board.right + pad), Math.round(board.bottom + pad)));
        if (cfg.draggers != CarBoardConfig.DRAG_HIDDEN) {
            int e = Math.round(34f * dp);
            out.union(new Rect(Math.round(board.left - e), Math.round(board.top - e),
                    Math.round(board.left + e), Math.round(board.top + 18f * dp)));
            out.union(new Rect(Math.round(board.right - e), Math.round(board.top - e),
                    Math.round(board.right + e), Math.round(board.top + 18f * dp)));
            if (cfg.draggers == CarBoardConfig.DRAG_ALL) {
                int half = Math.round(56f * dp);
                out.union(new Rect(Math.round(board.centerX() - half), Math.round(board.top - 28f * dp),
                        Math.round(board.centerX() + half), Math.round(board.top + 10f * dp)));
                if (cfg.freePos) {
                    int mHalf = Math.round(64f * dp);
                    out.union(new Rect(Math.round(board.centerX() - mHalf), Math.round(board.bottom - 6f * dp),
                            Math.round(board.centerX() + mHalf), Math.round(board.bottom + 28f * dp)));
                }
            }
        }
        if (altOpen && !altRect.isEmpty()) {
            out.union(new Rect(Math.round(altRect.left - pad), Math.round(altRect.top - pad),
                    Math.round(altRect.right + pad), Math.round(altRect.bottom + pad)));
        }
    }

    boolean step(float dt) {
        boolean moved = false;
        moved |= bloom.step(dt, .002f);
        moved |= layerBloom.step(dt, .002f);
        moved |= popupBloom.step(dt, .003f);
        moved |= altBloom.step(dt, .003f);
        moved |= dragBloom.step(dt, .003f);
        for (int i = 0; i < keys.size(); i++) {
            Key k = keys.get(i);
            float target = k == pressedKey ? 1f : 0f;
            if (Math.abs(k.press - target) > .01f) {
                k.press += (target - k.press) * Math.min(1f, dt * 26f);
                moved = true;
            } else {
                k.press = target;
            }
        }
        if (dismissing && bloom.v < .03f) {
            dismissing = false;
            bloom.snap(0f);
            host.onDismiss();
        }
        if (popupBloom.to == 0f && popupBloom.v < .03f) popupKey = null;
        if (altBloom.to == 0f && altBloom.v < .03f) altOpen = false;
        return moved;
    }

    void draw(Canvas c) {
        if (pal == null || board.isEmpty()) return;
        float b = bloom.v;
        if (b <= .01f) return;
        float alpha = Math.max(0f, Math.min(1f, b * 1.35f));

        c.save();

        float sx = .90f + .10f * b;
        float sy = .86f + .14f * b;
        float pivotX = board.centerX();
        float pivotY = board.bottom - board.height() * .20f;
        c.scale(sx, sy, pivotX, pivotY);

        drawDraggers(c, alpha);

        float br = Math.min(board.height() * .22f, cfg.boardRadiusDp() * dp);
        fill.setColor(applyAlpha(pal.boardBg, alpha));
        fill.setShadowLayer(12f * dp * alpha, 0f, 4f * dp * alpha, applyAlpha(0x55000000, alpha));
        c.drawRoundRect(board, br, br, fill);
        fill.clearShadowLayer();

        stroke.setStrokeWidth(Math.max(1f, 1.15f * dp));
        stroke.setColor(applyAlpha(pal.boardRim, alpha));
        tmp.set(board.left + .6f * dp, board.top + .6f * dp, board.right - .6f * dp, board.bottom - .6f * dp);
        c.drawRoundRect(tmp, br, br, stroke);

        float lb = layerBloom.v;
        if (Math.abs(lb - 1f) > .003f) {
            c.save();
            c.scale(lb, lb, board.centerX(), board.centerY());
        }
        drawKeys(c, alpha * Math.max(0f, Math.min(1f, (lb - .80f) / .16f)));
        if (Math.abs(lb - 1f) > .003f) c.restore();

        if (cfg.keyPopups && popupKey != null && popupBloom.v > .02f && !altOpen) {
            drawPopup(c, popupKey, popupBloom.v * alpha);
        }

        if (altOpen && altItems != null && altBloom.v > .02f) {
            drawAltStrip(c, altBloom.v * alpha);
        }

        if (dragBloom.v > .02f) {
            drawDragBadge(c, dragBloom.v * alpha);
        }

        c.restore();
    }

    private void drawKeys(Canvas c, float alpha) {
        float rf = cfg.keyRadiusFactor();
        float fScale = cfg.fontScale();
        for (int i = 0; i < keys.size(); i++) {
            Key k = keys.get(i);
            float kw = k.rect.width(), kh = k.rect.height();
            float kr = Math.min(Math.min(kw, kh) * rf, Math.min(kw, kh) * .48f);

            int bg;
            if (k.accent) bg = pal.accent;
            else if (k.active) bg = blendColor(pal.modBg, pal.accent, .36f);
            else if (k.modifier) bg = pal.modBg;
            else bg = pal.keyBg;
            if (k.press > .01f) {
                bg = k.accent ? blendColor(pal.accent, 0xFFFFFFFF, .18f * k.press)
                        : blendColor(bg, pal.keyPressed, k.press);
            }

            c.save();
            if (k.press > .01f) {
                float s = 1f - .065f * k.press;
                c.scale(s, s, k.rect.centerX(), k.rect.centerY());
            }

            fill.setColor(applyAlpha(bg, alpha));
            c.drawRoundRect(k.rect, kr, kr, fill);

            if (cfg.keyBorders && !k.accent) {
                stroke.setStrokeWidth(Math.max(.8f, .9f * dp));
                stroke.setColor(applyAlpha(k.active ? pal.accent : pal.keyRim, alpha));
                c.drawRoundRect(k.rect, kr, kr, stroke);
            }

            int fg = k.accent ? pal.onAccent : (k.active ? pal.accent : pal.text);
            if (k.kind == KIND_SPACE) fg = pal.subText;
            drawKeyContent(c, k, fg, alpha, fScale);
            c.restore();
        }
    }

    private void drawKeyContent(Canvas c, Key k, int fg, float alpha, float fScale) {
        float cx = k.rect.centerX(), cy = k.rect.centerY();
        float kw = k.rect.width(), kh = k.rect.height();
        int col = applyAlpha(fg, alpha);

        if (k.kind == KIND_CHAR || k.kind == KIND_SYMBOLS || k.kind == KIND_SYM_MORE || k.kind == KIND_SPACE) {
            boolean isCaption = k.kind == KIND_SYMBOLS || k.kind == KIND_SYM_MORE || k.kind == KIND_SPACE;
            textPaint.setTypeface(isCaption ? med : reg);
            float base = k.kind == KIND_SPACE
                ? Math.min(kh * .30f, kw * .18f) * fScale
                : isCaption
                    ? Math.min(kh * .34f, kw * .34f) * fScale
                    : Math.min(kh * .46f, kw * .52f) * fScale;
            textPaint.setTextSize(Math.max(6f, base));

            float tw = textPaint.measureText(k.label);
            float maxTextW = kw * .80f;
            if (tw > maxTextW && tw > 0f) {
                textPaint.setTextSize(Math.max(5.5f, textPaint.getTextSize() * (maxTextW / tw)));
            }
            textPaint.setColor(col);
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            float baseline = cy - (fm.ascent + fm.descent) / 2f;
            c.drawText(k.label, cx, baseline, textPaint);
            return;
        }

        float r = Math.min(kw, kh) * .23f * fScale;
        float sw = Math.max(1.2f, r * .22f);
        stroke.setColor(col);
        stroke.setStrokeWidth(sw);
        fill.setColor(col);
        path.rewind();

        if (k.kind == KIND_SHIFT) {
            path.moveTo(cx, cy - r);
            path.lineTo(cx + r * .95f, cy + r * .05f);
            path.lineTo(cx + r * .42f, cy + r * .05f);
            path.lineTo(cx + r * .42f, cy + r * .82f);
            path.lineTo(cx - r * .42f, cy + r * .82f);
            path.lineTo(cx - r * .42f, cy + r * .05f);
            path.lineTo(cx - r * .95f, cy + r * .05f);
            path.close();
            if (shiftState >= 1) c.drawPath(path, fill);
            else c.drawPath(path, stroke);
            if (shiftState == 2) {
                c.drawLine(cx - r * .52f, cy + r * 1.15f, cx + r * .52f, cy + r * 1.15f, stroke);
            }
        } else if (k.kind == KIND_BACKSPACE) {
            float w = r * 1.15f, h = r * .76f;
            path.moveTo(cx - w, cy);
            path.lineTo(cx - w * .38f, cy - h);
            path.lineTo(cx + w, cy - h);
            path.lineTo(cx + w, cy + h);
            path.lineTo(cx - w * .38f, cy + h);
            path.close();
            c.drawPath(path, stroke);
            float xr = r * .34f, xcx = cx + w * .22f;
            c.drawLine(xcx - xr, cy - xr, xcx + xr, cy + xr, stroke);
            c.drawLine(xcx + xr, cy - xr, xcx - xr, cy + xr, stroke);
        } else if (k.kind == KIND_GLOBE) {
            c.drawCircle(cx, cy, r, stroke);
            tmp.set(cx - r * .48f, cy - r, cx + r * .48f, cy + r);
            c.drawOval(tmp, stroke);
            c.drawLine(cx - r * .95f, cy, cx + r * .95f, cy, stroke);
        } else if (k.kind == KIND_EMOJI) {
            c.drawCircle(cx, cy, r, stroke);
            c.drawCircle(cx - r * .34f, cy - r * .20f, Math.max(1f, r * .13f), fill);
            c.drawCircle(cx + r * .34f, cy - r * .20f, Math.max(1f, r * .13f), fill);
            tmp.set(cx - r * .48f, cy - r * .28f, cx + r * .48f, cy + r * .54f);
            c.drawArc(tmp, 20, 140, false, stroke);
        } else if (k.kind == KIND_HIDE) {
            path.moveTo(cx - r * .72f, cy - r * .26f);
            path.lineTo(cx, cy + r * .42f);
            path.lineTo(cx + r * .72f, cy - r * .26f);
            c.drawPath(path, stroke);
        } else if (k.kind == KIND_ACTION) {
            drawActionIcon(c, cx, cy, r, stroke, fill);
        }
    }

    private void drawActionIcon(Canvas c, float cx, float cy, float r, Paint st, Paint fl) {
        path.rewind();
        if (imeAction == EditorInfo.IME_ACTION_SEARCH) {
            float cr = r * .62f;
            c.drawCircle(cx - r * .18f, cy - r * .18f, cr, st);
            c.drawLine(cx + r * .26f, cy + r * .26f, cx + r * .88f, cy + r * .88f, st);
        } else if (imeAction == EditorInfo.IME_ACTION_SEND) {
            path.moveTo(cx - r * .85f, cy - r * .70f);
            path.lineTo(cx + r * .92f, cy);
            path.lineTo(cx - r * .85f, cy + r * .70f);
            path.lineTo(cx - r * .42f, cy);
            path.close();
            c.drawPath(path, fl);
        } else if (imeAction == EditorInfo.IME_ACTION_GO || imeAction == EditorInfo.IME_ACTION_NEXT) {
            path.moveTo(cx - r * .78f, cy);
            path.lineTo(cx + r * .75f, cy);
            path.moveTo(cx + r * .15f, cy - r * .62f);
            path.lineTo(cx + r * .78f, cy);
            path.lineTo(cx + r * .15f, cy + r * .62f);
            c.drawPath(path, st);
        } else {

            path.moveTo(cx - r * .78f, cy + r * .05f);
            path.lineTo(cx - r * .18f, cy + r * .65f);
            path.lineTo(cx + r * .85f, cy - r * .55f);
            c.drawPath(path, st);
        }
    }

    private void drawDraggers(Canvas c, float alpha) {
        if (cfg.draggers == CarBoardConfig.DRAG_HIDDEN) return;
        float br = Math.min(board.height() * .22f, cfg.boardRadiusDp() * dp);
        float out = 3.2f * dp;
        float arcR = br + out;
        float baseW = 3.4f * dp;

        for (int i = 0; i < 2; i++) {
            boolean active = (i == 0 && dragMode == DRAG_TL) || (i == 1 && dragMode == DRAG_TR);
            float boost = active ? dragBloom.in() : 0f;
            float x = i == 0 ? board.left - out : board.right + out;
            float y = board.top - out;
            tmp.set(i == 0 ? x : x - 2f * arcR, y, i == 0 ? x + 2f * arcR : x, y + 2f * arcR);
            path.rewind();
            path.arcTo(tmp, i == 0 ? 192f : 282f, 66f, true);
            stroke.setStrokeWidth((baseW * (1f + .28f * boost)) + 2f * dp);
            stroke.setColor(applyAlpha(pal.handleShadow, alpha));
            c.drawPath(path, stroke);
            stroke.setStrokeWidth(baseW * (1f + .28f * boost));
            stroke.setColor(applyAlpha(blendColor(pal.handle, pal.accent, boost), alpha));
            c.drawPath(path, stroke);
        }

        if (cfg.draggers == CarBoardConfig.DRAG_ALL) {

            float hBoost = dragMode == DRAG_MID ? dragBloom.in() : 0f;
            float half = (24f + 6f * hBoost) * dp;
            float cy = board.top - 9f * dp;
            stroke.setStrokeWidth((5.8f + hBoost) * dp);
            stroke.setColor(applyAlpha(pal.handleShadow, alpha));
            c.drawLine(board.centerX() - half, cy, board.centerX() + half, cy, stroke);
            stroke.setStrokeWidth((3.6f + hBoost) * dp);
            stroke.setColor(applyAlpha(blendColor(pal.handle, pal.accent, hBoost), alpha));
            c.drawLine(board.centerX() - half, cy, board.centerX() + half, cy, stroke);

            if (cfg.freePos) {
                float mBoost = dragMode == DRAG_MOVE ? dragBloom.in() : 0f;
                float mHalf = (28f + 7f * mBoost) * dp;
                float my = board.bottom + 9f * dp;
                stroke.setStrokeWidth((6.2f + mBoost) * dp);
                stroke.setColor(applyAlpha(pal.handleShadow, alpha));
                c.drawLine(board.centerX() - mHalf, my, board.centerX() + mHalf, my, stroke);
                stroke.setStrokeWidth((4f + mBoost) * dp);
                stroke.setColor(applyAlpha(blendColor(pal.handle, pal.accent, Math.max(.35f, mBoost)), alpha));
                c.drawLine(board.centerX() - mHalf, my, board.centerX() + mHalf, my, stroke);
            }
        }
    }

    private void drawPopup(Canvas c, Key k, float p) {
        if (k.kind != KIND_CHAR) return;
        float pw = Math.max(k.rect.width() * 1.32f, 26f * dp);
        float ph = Math.max(k.rect.height() * 1.36f, 30f * dp);
        float cx = k.rect.centerX();
        float bottom = k.rect.top - 4f * dp;
        float top = Math.max(area.top + 2f * dp, bottom - ph);
        tmp.set(cx - pw / 2f, top, cx + pw / 2f, top + ph);
        float s = .65f + .35f * p;
        float a = Math.max(0f, Math.min(1f, p * 1.3f));
        c.save();
        c.scale(s, s, cx, bottom);
        fill.setColor(applyAlpha(pal.popupBg, a));
        fill.setShadowLayer(8f * dp * a, 0f, 3f * dp * a, applyAlpha(0x55000000, a));
        c.drawRoundRect(tmp, 12f * dp, 12f * dp, fill);
        fill.clearShadowLayer();
        textPaint.setTypeface(med);
        textPaint.setTextSize(Math.max(8f, Math.min(ph * .52f, pw * .58f) * cfg.fontScale()));
        textPaint.setColor(applyAlpha(pal.popupText, a));
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        c.drawText(k.label, tmp.centerX(), tmp.centerY() - (fm.ascent + fm.descent) / 2f, textPaint);
        c.restore();
    }

    private void drawAltStrip(Canvas c, float p) {
        float a = Math.max(0f, Math.min(1f, p * 1.3f));
        float s = .82f + .18f * p;
        c.save();
        c.scale(s, s, altRect.centerX(), altRect.bottom);
        fill.setColor(applyAlpha(pal.boardBg, a));
        fill.setShadowLayer(12f * dp * a, 0f, 4f * dp * a, applyAlpha(0x66000000, a));
        c.drawRoundRect(altRect, 14f * dp, 14f * dp, fill);
        fill.clearShadowLayer();
        stroke.setStrokeWidth(Math.max(1f, 1.1f * dp));
        stroke.setColor(applyAlpha(pal.accent, a * .7f));
        c.drawRoundRect(altRect, 14f * dp, 14f * dp, stroke);

        for (int i = 0; i < altItems.length && i < altCells.size(); i++) {
            RectF cell = altCells.get(i);
            boolean sel = i == altSelected;
            if (sel) {
                fill.setColor(applyAlpha(pal.accent, a));
                c.drawRoundRect(cell, 10f * dp, 10f * dp, fill);
            }
            textPaint.setTypeface(sel ? med : reg);
            float ts = altIsLang ? Math.min(cell.height() * .38f, 13f * dp) : Math.min(cell.height() * .48f, cell.width() * .55f);
            textPaint.setTextSize(Math.max(7f, ts));
            float tw = textPaint.measureText(altItems[i]);
            if (tw > cell.width() * .86f && tw > 0f) textPaint.setTextSize(textPaint.getTextSize() * (cell.width() * .86f / tw));
            textPaint.setColor(applyAlpha(sel ? pal.onAccent : pal.text, a));
            Paint.FontMetrics fm = textPaint.getFontMetrics();
            c.drawText(altItems[i], cell.centerX(), cell.centerY() - (fm.ascent + fm.descent) / 2f, textPaint);
        }
        c.restore();
    }

    private void drawDragBadge(Canvas c, float p) {
        String label = Math.round(cfg.widthFrac() * 100f) + "% × " + Math.round(cfg.heightFrac() * 100f) + "%";
        textPaint.setTypeface(med);
        textPaint.setTextSize(Math.max(8f, 11.5f * dp));
        float tw = textPaint.measureText(label);
        float bw = tw + 20f * dp, bh = 22f * dp;
        float cx = board.centerX();
        float cy = Math.max(area.top + bh / 2f + 2f * dp, board.top - 24f * dp);
        tmp.set(cx - bw / 2f, cy - bh / 2f, cx + bw / 2f, cy + bh / 2f);
        float a = Math.max(0f, Math.min(1f, p));
        c.save();
        float s = .86f + .14f * p;
        c.scale(s, s, cx, cy);
        fill.setColor(applyAlpha(pal.accent, a));
        c.drawRoundRect(tmp, bh / 2f, bh / 2f, fill);
        textPaint.setColor(applyAlpha(pal.onAccent, a));
        Paint.FontMetrics fm = textPaint.getFontMetrics();
        c.drawText(label, cx, cy - (fm.ascent + fm.descent) / 2f, textPaint);
        c.restore();
    }

    boolean onTouch(int action, float x, float y) {
        if (!isOpen()) return false;

        if (action == MotionEvent.ACTION_DOWN) {
            downX = x; downY = y;
            spaceSliding = false;
            spaceSlideAccum = 0f;
            host.cancelLongPress();
            host.cancelRepeat();

            if (altOpen) {
                int hit = hitAlt(x, y);
                if (hit >= 0) {
                    altSelected = hit;
                    host.requestFrame();
                    return true;
                }
                closeAlt();
                return true;
            }

            int dHit = hitDragger(x, y);
            if (dHit != DRAG_NONE) {
                dragMode = dHit;
                dragStartW = cfg.widthFrac();
                dragStartH = cfg.heightFrac();
                dragStartX = cfg.posX;
                dragStartY = cfg.posY;
                dragBloom.to = 1f;
                if (cfg.haptics) host.onHaptic(false);
                host.requestFrame();
                return true;
            }

            if (!board.contains(x, y)) {
                return false;
            }

            Key k = hitKey(x, y);
            pressedKey = k;
            if (k != null) {
                if (cfg.haptics) host.onHaptic(false);
                if (k.kind == KIND_CHAR && cfg.keyPopups) {
                    popupKey = k;
                    popupBloom.snap(0f);
                    popupBloom.to = 1f;
                }
                if (k.kind == KIND_BACKSPACE) {
                    host.onDelete();
                    host.scheduleRepeat(repeatDelete, 360);
                } else if (k.kind == KIND_CHAR) {
                    final Key target = k;
                    String[] alts = CarBoardLangs.alternates(k.output, shiftState > 0);
                    if (alts != null && alts.length > 0) {
                        host.scheduleLongPress(() -> openAlt(target, alts, false), 380);
                    }
                } else if (k.kind == KIND_GLOBE && langs.size() > 1) {
                    final Key target = k;
                    String[] names = new String[langs.size()];
                    for (int i = 0; i < langs.size(); i++) names[i] = langs.get(i).label;
                    host.scheduleLongPress(() -> openAlt(target, names, true), 380);
                }
            }
            host.requestFrame();
            return true;
        }

        if (action == MotionEvent.ACTION_MOVE) {
            if (dragMode != DRAG_NONE) {
                handleDragMove(x, y);
                return true;
            }
            if (altOpen) {
                altSelected = hitAlt(x, y);
                host.requestFrame();
                return true;
            }
            if (pressedKey != null && pressedKey.kind == KIND_SPACE) {
                float dx = x - downX;
                if (!spaceSliding && Math.abs(dx) > 18f * dp) spaceSliding = true;
                if (spaceSliding) {
                    float step = 16f * dp;
                    spaceSlideAccum += (x - downX);
                    downX = x;
                    while (spaceSlideAccum >= step) {
                        spaceSlideAccum -= step;
                        host.onCursorMove(1);
                    }
                    while (spaceSlideAccum <= -step) {
                        spaceSlideAccum += step;
                        host.onCursorMove(-1);
                    }
                    return true;
                }
            }
            if (pressedKey != null && pressedKey.kind == KIND_CHAR) {
                if (Math.hypot(x - downX, y - downY) > 14f * dp) host.cancelLongPress();
                Key now = hitKey(x, y);
                if (now != null && now.kind == KIND_CHAR && now != pressedKey) {
                    pressedKey = now;
                    if (cfg.keyPopups) {
                        popupKey = now;
                        popupBloom.to = 1f;
                    }
                    host.requestFrame();
                }
            }
            return true;
        }

        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            host.cancelLongPress();
            host.cancelRepeat();
            boolean up = action == MotionEvent.ACTION_UP;

            if (dragMode != DRAG_NONE) {
                dragMode = DRAG_NONE;
                dragBloom.to = 0f;
                host.onGeometryChanged(cfg, true);
                host.requestFrame();
                return true;
            }

            if (altOpen) {
                if (up && altSelected >= 0 && altItems != null && altSelected < altItems.length) {
                    if (altIsLang) selectLang(altSelected);
                    else {
                        host.onCommit(altItems[altSelected]);
                        if (shiftState == 1) { shiftState = 0; layout(); }
                    }
                }
                closeAlt();
                pressedKey = null;
                popupBloom.to = 0f;
                return true;
            }

            Key k = pressedKey;
            pressedKey = null;
            popupBloom.to = 0f;
            if (up && k != null && !spaceSliding) {
                activateKey(k);
            }
            spaceSliding = false;
            host.requestFrame();
            return true;
        }
        return false;
    }

    private void handleDragMove(float x, float y) {
        float aw = Math.max(1f, area.width()), ah = Math.max(1f, area.height());
        float dx = x - downX, dy = y - downY;

        if (dragMode == DRAG_TL || dragMode == DRAG_TR) {
            float sign = dragMode == DRAG_TL ? -1f : 1f;
            float wMult = cfg.freePos ? 1f : 2f;
            float newW = clampf(dragStartW + (sign * dx * wMult) / aw, CarBoardConfig.MIN_W, CarBoardConfig.MAX_W);
            float newH = clampf(dragStartH + (-dy) / ah, CarBoardConfig.MIN_H, CarBoardConfig.MAX_H);
            cfg.width = Math.round(100f * (newW - CarBoardConfig.MIN_W) / (CarBoardConfig.MAX_W - CarBoardConfig.MIN_W));
            cfg.height = Math.round(100f * (newH - CarBoardConfig.MIN_H) / (CarBoardConfig.MAX_H - CarBoardConfig.MIN_H));
        } else if (dragMode == DRAG_MID) {
            float newH = clampf(dragStartH + (-dy) / ah, CarBoardConfig.MIN_H, CarBoardConfig.MAX_H);
            cfg.height = Math.round(100f * (newH - CarBoardConfig.MIN_H) / (CarBoardConfig.MAX_H - CarBoardConfig.MIN_H));
        } else if (dragMode == DRAG_MOVE) {
            float roomX = Math.max(1f, aw - board.width() - 12f * dp);
            float roomY = Math.max(1f, ah - board.height() - 40f * dp);
            cfg.posX = CarBoardConfig.clamp(Math.round(dragStartX + (dx / roomX) * 100f), 0, 100);
            cfg.posY = CarBoardConfig.clamp(Math.round(dragStartY + (dy / roomY) * 100f), 0, 100);
        }
        layout();
        host.onGeometryChanged(cfg, false);
        host.requestFrame();
    }

    private void activateKey(Key k) {
        if (k.kind == KIND_CHAR) {
            host.onCommit(k.output);
            if (layer == LAYER_ABC && shiftState == 1) {
                shiftState = 0;
                layout();
            }
        } else if (k.kind == KIND_SPACE) {
            host.onCommit(" ");
        } else if (k.kind == KIND_SHIFT) {
            long now = android.os.SystemClock.uptimeMillis();
            if (shiftState == 1 && now - lastShiftTap < 360) shiftState = 2;
            else if (shiftState > 0) shiftState = 0;
            else shiftState = 1;
            lastShiftTap = now;
            layout();
        } else if (k.kind == KIND_SYMBOLS) {
            layer = (layer == LAYER_ABC || (layer == LAYER_EMOJI && k.label.equals(currentLang().symLabel))) ? LAYER_SYM1 : LAYER_ABC;
            layerBloom.snap(.90f); layerBloom.to = 1f;
            layout();
        } else if (k.kind == KIND_SYM_MORE) {
            layer = layer == LAYER_SYM1 ? LAYER_SYM2 : LAYER_SYM1;
            layerBloom.snap(.90f); layerBloom.to = 1f;
            layout();
        } else if (k.kind == KIND_EMOJI) {
            layer = layer == LAYER_EMOJI ? LAYER_ABC : LAYER_EMOJI;
            layerBloom.snap(.90f); layerBloom.to = 1f;
            layout();
        } else if (k.kind == KIND_GLOBE) {
            selectLang(langIndex + 1);
        } else if (k.kind == KIND_ACTION) {
            host.onAction(imeAction);
        } else if (k.kind == KIND_HIDE) {
            close(true);
        }
    }

    private void openAlt(Key anchor, String[] items, boolean isLang) {
        altOpen = true;
        altIsLang = isLang;
        altItems = items;
        altSelected = isLang ? langIndex : 0;
        altCells.clear();

        float cellW = isLang ? Math.max(66f * dp, board.width() * .18f) : Math.max(anchor.rect.width() * 1.15f, 32f * dp);
        float cellH = Math.max(anchor.rect.height() * 1.12f, 34f * dp);
        float pad = 5f * dp;
        float totalW = items.length * cellW + 2f * pad;
        if (totalW > board.width() - 8f * dp) {
            cellW = (board.width() - 8f * dp - 2f * pad) / Math.max(1, items.length);
            totalW = items.length * cellW + 2f * pad;
        }
        float left = clampf(anchor.rect.centerX() - totalW / 2f, area.left + 4f * dp, area.right - 4f * dp - totalW);
        float bottom = anchor.rect.top - 6f * dp;
        float top = Math.max(area.top + 4f * dp, bottom - cellH - 2f * pad);
        altRect.set(left, top, left + totalW, top + cellH + 2f * pad);
        for (int i = 0; i < items.length; i++) {
            altCells.add(new RectF(left + pad + i * cellW, top + pad, left + pad + (i + 1) * cellW, top + pad + cellH));
        }
        altBloom.snap(0f);
        altBloom.to = 1f;
        popupBloom.to = 0f;
        host.onBoundsChanged(boardInt);
        if (cfg.haptics) host.onHaptic(true);
        host.requestFrame();
    }

    private void closeAlt() {
        boolean was = altOpen;
        altBloom.to = 0f;
        altSelected = -1;
        if (was) host.onBoundsChanged(boardInt);
        host.requestFrame();
    }

    private int hitAlt(float x, float y) {
        for (int i = 0; i < altCells.size(); i++) {
            if (altCells.get(i).contains(x, y)) return i;
        }
        if (y >= altRect.top - 10f * dp && y <= altRect.bottom + 36f * dp && !altCells.isEmpty()) {
            int best = 0; float dist = Float.MAX_VALUE;
            for (int i = 0; i < altCells.size(); i++) {
                float d = Math.abs(altCells.get(i).centerX() - x);
                if (d < dist) { dist = d; best = i; }
            }
            return best;
        }
        return -1;
    }

    private int hitDragger(float x, float y) {
        if (cfg.draggers == CarBoardConfig.DRAG_HIDDEN) return DRAG_NONE;
        float r = 34f * dp;
        if (y <= board.top + 18f * dp) {
            if (Math.hypot(x - board.left, y - board.top) <= r) return DRAG_TL;
            if (Math.hypot(x - board.right, y - board.top) <= r) return DRAG_TR;
        }
        if (cfg.draggers == CarBoardConfig.DRAG_ALL) {
            if (Math.abs(x - board.centerX()) <= 56f * dp && y >= board.top - 28f * dp && y <= board.top + 10f * dp) return DRAG_MID;
            if (cfg.freePos && Math.abs(x - board.centerX()) <= 64f * dp && y >= board.bottom - 6f * dp && y <= board.bottom + 28f * dp) return DRAG_MOVE;
        }
        return DRAG_NONE;
    }

    private Key hitKey(float x, float y) {
        for (int i = 0; i < keys.size(); i++) {
            if (keys.get(i).rect.contains(x, y)) return keys.get(i);
        }

        Key best = null; float bestDist = 18f * dp;
        for (int i = 0; i < keys.size(); i++) {
            Key k = keys.get(i);
            float dx = Math.max(0f, Math.max(k.rect.left - x, x - k.rect.right));
            float dy = Math.max(0f, Math.max(k.rect.top - y, y - k.rect.bottom));
            float dist = (float) Math.hypot(dx, dy);
            if (dist < bestDist) { bestDist = dist; best = k; }
        }
        return best;
    }

    private static float clampf(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }

    private static int applyAlpha(int color, float factor) {
        int a = Math.round(((color >>> 24) & 255) * Math.max(0f, Math.min(1f, factor)));
        return (color & 0x00FFFFFF) | (a << 24);
    }

    private static int blendColor(int a, int b, float p) {
        p = Math.max(0f, Math.min(1f, p));
        int out = 0;
        for (int s = 0; s < 32; s += 8) {
            int ca = (a >>> s) & 255, cb = (b >>> s) & 255;
            out |= Math.round(ca + (cb - ca) * p) << s;
        }
        return out;
    }
}
