package io.github.pixelsuite;

import android.content.Context;
import android.database.ContentObserver;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.graphics.Region;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Choreographer;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;

final class CarBoardView extends View implements Choreographer.FrameCallback, CarBoard.Host {
    interface Bridge {
        InputConnection connection();
        void dismiss();
        void boundsChanged(Rect boardPx);
    }

    private final Bridge bridge;
    final CarBoard board;
    private final Handler main = new Handler(Looper.getMainLooper());
    private Runnable longPressTask;
    private Runnable repeatTask;
    private boolean running;
    private long lastFrame;
    private boolean dismissOnOutside;
    private boolean downOutside;
    private long lastLocalWrite;
    private final Rect lastSentBounds = new Rect();

    private final ContentObserver observer = new ContentObserver(main) {
        @Override public void onChange(boolean self) {
            if (android.os.SystemClock.uptimeMillis() - lastLocalWrite < 450) return;
            reload();
        }
    };

    CarBoardView(Context c, Bridge bridge, boolean dismissOnOutside) {
        super(c);
        this.bridge = bridge;
        this.dismissOnOutside = dismissOnOutside;
        this.board = new CarBoard(this);
        setClickable(true);
        reload();
    }

    void reload() {
        Context c = getContext();
        board.sync(c, CarBoardConfig.read(c), CarBoardLangs.loadGboardLanguages(c));
        invalidate();
    }

    void open(EditorInfo info) {
        reload();
        board.setEditorInfo(info);
        board.open(AppMotion.enabled(getContext()));
        kick();
    }

    void closeImmediate() {
        cancelLongPress();
        cancelRepeat();
        board.close(false);
        stopFrames();
    }

    void fillTouchableRegion(Region out, int fallbackW, int fallbackH) {
        int w = getWidth() > 0 ? getWidth() : fallbackW;
        int h = getHeight() > 0 ? getHeight() : fallbackH;
        if (board.board.isEmpty() && w > 0 && h > 0) {
            room(w, h);
        }
        board.fillTouchableRegion(out);
    }

    Rect currentBounds() { return new Rect(board.boardInt); }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        try {
            Context c = getContext();
            for (String key : new String[]{AutoKeys.SIZE, AutoKeys.HEIGHT, AutoKeys.STYLE, SuperDark.KEY}) {
                c.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(key), false, observer);
            }
        } catch (Throwable ignored) { }
        reload();
        kick();
    }

    @Override protected void onDetachedFromWindow() {
        cancelLongPress();
        cancelRepeat();
        stopFrames();
        try { getContext().getContentResolver().unregisterContentObserver(observer); } catch (Throwable ignored) { }
        super.onDetachedFromWindow();
    }

    private void room(int w, int h) {
        int top = 0, low = 0; try { android.view.WindowInsets i = getDisplay() == null || getDisplay().getDisplayId() == 0 ? null : getRootWindowInsets(); if (i != null) { top = i.getStableInsetTop(); low = i.getStableInsetBottom(); } if (h - top - low < h / 2) top = low = 0; Health.solved(AutoKeys.HEALTH, "Above the bar"); } catch (Throwable t) { Health.problem(AutoKeys.HEALTH, "Above the bar", "The last row of the car keyboard doesn't react on cars with their bar at the bottom: " + t); }
        board.setArea(0, top, w, h - low, getResources().getDisplayMetrics().density);
    }
    @Override public android.view.WindowInsets onApplyWindowInsets(android.view.WindowInsets i) { post(() -> { if (getWidth() > 0 && getHeight() > 0) { room(getWidth(), getHeight()); invalidate(); bridge.boundsChanged(new Rect(board.boardInt)); } }); return super.onApplyWindowInsets(i); }

    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && h > 0) {
            room(w, h);
            invalidate();
            post(() -> bridge.boundsChanged(new Rect(board.boardInt)));
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        if (board.area.isEmpty() && getWidth() > 0 && getHeight() > 0) {
            room(getWidth(), getHeight());
        }
        board.draw(canvas);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        float x = e.getX(), y = e.getY();
        if (a == MotionEvent.ACTION_DOWN) {
            downOutside = false;
            boolean handled = board.onTouch(a, x, y);
            if (!handled) {
                if (dismissOnOutside) { downOutside = true; return true; }
                return false;
            }
            return true;
        }
        if (downOutside) {
            if (a == MotionEvent.ACTION_UP) {
                downOutside = false;
                board.close(AppMotion.enabled(getContext()));
            } else if (a == MotionEvent.ACTION_CANCEL) {
                downOutside = false;
            }
            return true;
        }
        return board.onTouch(a, x, y);
    }

    private void kick() {
        invalidate();
        if (!isAttachedToWindow() || running) return;
        if (!AppMotion.enabled(getContext())) {
            board.bloom.snap(board.bloom.to);
            board.layerBloom.snap(board.layerBloom.to);
            board.popupBloom.snap(board.popupBloom.to);
            board.altBloom.snap(board.altBloom.to);
            board.dragBloom.snap(board.dragBloom.to);
            invalidate();
            return;
        }
        running = true;
        lastFrame = 0;
        Choreographer.getInstance().postFrameCallback(this);
    }

    private void stopFrames() {
        running = false;
        Choreographer.getInstance().removeFrameCallback(this);
    }

    @Override public void doFrame(long frameTimeNanos) {
        if (!running || !isAttachedToWindow()) { running = false; return; }
        float dt = lastFrame == 0 ? .012f : Math.min(.04f, (frameTimeNanos - lastFrame) / 1e9f);
        lastFrame = frameTimeNanos;
        boolean more = board.step(dt);
        invalidate();
        if (more) Choreographer.getInstance().postFrameCallback(this);
        else running = false;
    }

    @Override public void onCommit(String text) {
        if (text == null || text.isEmpty()) return;
        commitWithRetry(text, 0);
    }

    private void commitWithRetry(final String text, final int attempt) {
        InputConnection ic = bridge.connection();
        if (ic == null) {
            if (attempt < 4) main.postDelayed(() -> commitWithRetry(text, attempt + 1), 40L * (attempt + 1));
            else Health.problem(AutoKeys.HEALTH, "Own boxes text", "Car editor was not ready");
            return;
        }
        try {
            if (board.currentLang().hangul && text.length() == 1) {
                CharSequence before = ic.getTextBeforeCursor(1, 0);
                if (before != null && before.length() == 1) {
                    String[] comp = CarBoardLangs.composeHangul(before.charAt(0), text.charAt(0));
                    if (comp != null) {
                        ic.beginBatchEdit();
                        try {
                            ic.deleteSurroundingText(1, 0);
                            ic.commitText(comp[1], 1);
                        } finally {
                            ic.endBatchEdit();
                        }
                        Health.solved(AutoKeys.HEALTH, "Own boxes text");
                        return;
                    }
                }
            }
            boolean ok = ic.commitText(text, 1);
            if (!ok && attempt < 3) {
                CharSequence after = ic.getTextBeforeCursor(text.length(), 0);
                if (after == null || !text.contentEquals(after)) {
                    main.postDelayed(() -> commitWithRetry(text, attempt + 1), 40L * (attempt + 1));
                    return;
                }
            }
            Health.solved(AutoKeys.HEALTH, "Own boxes text");
        } catch (Throwable t) {
            Health.problem(AutoKeys.HEALTH, "Own boxes text", "Car keyboard commit failed: " + t);
        }
    }

    @Override public void onDelete() {
        InputConnection ic = bridge.connection();
        if (ic == null) return;
        try {
            CharSequence sel = ic.getSelectedText(0);
            if (sel != null && sel.length() > 0) {
                ic.commitText("", 1);
            } else {
                CharSequence before = ic.getTextBeforeCursor(2, 0);
                int count = 1;
                if (before != null && before.length() == 2 && Character.isLowSurrogate(before.charAt(1))) count = 2;
                ic.deleteSurroundingText(count, 0);
            }
            Health.solved(AutoKeys.HEALTH, "Own boxes text");
        } catch (Throwable t) {
            Health.problem(AutoKeys.HEALTH, "Own boxes text", "Car keyboard delete failed: " + t);
        }
    }

    @Override public void onCursorMove(int delta) {
        InputConnection ic = bridge.connection();
        if (ic == null) return;
        try {
            int code = delta < 0 ? KeyEvent.KEYCODE_DPAD_LEFT : KeyEvent.KEYCODE_DPAD_RIGHT;
            ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
            ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
        } catch (Throwable ignored) { }
    }

    @Override public void onAction(int actionId) {
        InputConnection ic = bridge.connection();
        if (ic == null) return;
        try {
            if (!ic.performEditorAction(actionId)) {
                ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER));
                ic.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER));
            }
            Health.solved(AutoKeys.HEALTH, "Own boxes text");
        } catch (Throwable t) {
            Health.problem(AutoKeys.HEALTH, "Own boxes text", "Car keyboard action failed: " + t);
        }
    }

    @Override public void onDismiss() {
        bridge.dismiss();
    }

    @Override public void onGeometryChanged(CarBoardConfig cfg, boolean finished) {
        if (!finished) return;
        lastLocalWrite = android.os.SystemClock.uptimeMillis();
        final CarBoardConfig snap = cfg.copy();
        new Thread(() -> {
            snap.saveGeometryViaSystem();
            Health.solved(AutoKeys.HEALTH, "Resize");
            Health.solved(AutoKeys.HEALTH, "Height");
        }).start();
    }

    @Override public void onLangChanged(int index) {
        lastLocalWrite = android.os.SystemClock.uptimeMillis();
        final CarBoardConfig snap = board.cfg.copy();
        new Thread(snap::saveStyleViaSystem).start();
    }

    @Override public void onBoundsChanged(Rect boardPx) {
        if (!boardPx.equals(lastSentBounds)) {
            lastSentBounds.set(boardPx);
            bridge.boundsChanged(new Rect(boardPx));
        }
    }

    @Override public void onHaptic(boolean strong) {
        try {
            performHapticFeedback(strong ? HapticFeedbackConstants.LONG_PRESS : HapticFeedbackConstants.KEYBOARD_TAP);
        } catch (Throwable ignored) { }
    }

    @Override public void requestFrame() { kick(); }

    @Override public void scheduleLongPress(Runnable r, long delayMs) {
        cancelLongPress();
        longPressTask = r;
        main.postDelayed(r, delayMs);
    }

    @Override public void cancelLongPress() {
        if (longPressTask != null) { main.removeCallbacks(longPressTask); longPressTask = null; }
    }

    @Override public void scheduleRepeat(Runnable r, long delayMs) {
        cancelRepeat();
        repeatTask = r;
        main.postDelayed(r, delayMs);
    }

    @Override public void cancelRepeat() {
        if (repeatTask != null) { main.removeCallbacks(repeatTask); repeatTask = null; }
    }
}
