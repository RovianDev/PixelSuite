package io.github.pixelsuite;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.SystemClock;
import android.util.Log;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.PixelCopy;
import android.view.Surface;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

final class AutoDrop {
    private AutoDrop() {}
    private static final String TAG = "AutoDrop", HEALTH = AutoPairs.HEALTH, PART = "Drop", OFF = "Dropping an app on another one in your car's list does nothing: "; private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile List<ComponentName> sList = new ArrayList<ComponentName>(); private static WeakReference<Layer> sLayer; private static int sTries; private static final HashMap<String, String> sNames = new HashMap<String, String>(); private static boolean sNaming, sNamed;

    private static volatile String activeTab = "";
    private static volatile boolean restore;
    static void list(List<ComponentName> now, String tab, boolean canRestore) {
        sList = now; activeTab = tab; restore = canRestore;
        Layer layer = sLayer == null ? null : sLayer.get();
        if (layer != null) layer.postInvalidate();
    }

    static void look() { Layer l = sLayer == null ? null : sLayer.get(); if (l != null && l.isAttachedToWindow()) return; sTries = 0; MAIN.removeCallbacks(PUT); MAIN.postDelayed(PUT, 160); }
    private static final Runnable PUT = AutoDrop::put;
    private static void put() {
        try {
            Object g = Class.forName("android.view.WindowManagerGlobal").getMethod("getInstance").invoke(null); int box = 0, tag = 0;
            for (Object v : new ArrayList<Object>((List<?>) Xp.getObjectField(g, "mViews"))) {
                if (!(v instanceof ViewGroup)) continue; ViewGroup root = (ViewGroup) v; if (box == 0) { box = root.getResources().getIdentifier("template_container", "id", AutoAny.CAR); tag = root.getResources().getIdentifier("fragment_container_view_tag", "id", AutoAny.CAR); if (box == 0) throw new IllegalStateException("the list has another name"); }
                View list = root.findViewById(box); ViewGroup all = root.findViewById(android.R.id.content); if (list == null || all == null || all.getChildCount() == 0) continue; boolean ours = tag == 0; for (View x = list; !ours && x != null; x = x.getParent() instanceof View ? (View) x.getParent() : null) { Object t = x.getTag(tag); ours = t != null && String.valueOf(t).contains("LauncherCarAppService"); } if (!ours) continue;
                if (all.getChildAt(all.getChildCount() - 1) instanceof Layer) return; Layer l = new Layer(all.getContext(), all.getChildAt(0), list); all.addView(l, new ViewGroup.LayoutParams(-1, -1)); sLayer = new WeakReference<Layer>(l); Health.solved(HEALTH, PART); l.postDelayed(l.swipe::check, 900); return;
            }
            if (++sTries < 8) MAIN.postDelayed(PUT, 300);
        } catch (Throwable t) { Health.problem(HEALTH, PART, OFF + t); }
    }

    private static final class Cell { String text = ""; final Rect all = new Rect(), icon = new Rect(); String app; float x() { return icon.exactCenterX(); } float y() { return icon.exactCenterY(); } }

    static final class Layer extends View implements Choreographer.FrameCallback {
        private static final int REST = 0, HELD = 1, JOIN = 2, FLY = 3; private final View below, list; private final float d; private final int slop; private int state; private float downX, downY, x, y, round; private boolean running, waits; private long last;
        private ArrayList<Cell> cells = new ArrayList<Cell>(); private Cell from, over, joined; private Bitmap one, two; private PairMelt mix; private final CarStudio.Go way = new CarStudio.Go(1, 210, 24); private int back = 0xFFFBF8FA; private String overName = "", note = ""; private float left; private long until; private int scroller = -2; private AccessibilityNodeProvider nodes; private long moved; private boolean joining, going, toTab; private String wanted = "";
        private final CarStudio.Go px = new CarStudio.Go(0, 900, 56), py = new CarStudio.Go(0, 900, 56), lift = new CarStudio.Go(0, 340, 28), melt = new CarStudio.Go(0, 165, 18), land = new CarStudio.Go(0, 230, 17), fx = new CarStudio.Go(0, 170, 24), fy = new CarStudio.Go(0, 170, 24), seen = new CarStudio.Go(0, 260, 32), pulse = new CarStudio.Go(0, 60, 15), say = new CarStudio.Go(0, 280, 30), cover = new CarStudio.Go(0, 300, 34);
        private final CarStudio.Go[] all = {px, py, lift, melt, land, fx, fy, seen, pulse, say, cover}; private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG), ink = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG); private final RectF box = new RectF();
        Layer(Context c, View below, View list) { super(c); this.below = below; this.list = list; swipe = new AutoSwipe(this, below, list); d = getResources().getDisplayMetrics().density; slop = ViewConfiguration.get(c).getScaledTouchSlop(); ring.setStyle(Paint.Style.STROKE); ink.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS); setFocusable(false); }

        private String restoring;
        private float undoX() {
            return getWidth() - (AutoRail.driverRight(false) ? 124 : 38) * d;
        }
        private boolean onUndo() {
            return restore && Math.abs(x - undoX()) < 36 * d && y < 76 * d && x >= 0 && y >= 0;
        }
        private void undo(Canvas canvas) {
            if (!restore || state == HELD) return;
            float cx = undoX(), cy = 38 * d;
            Paint p = undoPaint;
            p.setColor(0xff255fc9); p.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx, cy, 25 * d, p);
            p.setColor(0xffffffff); p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(3 * d); p.setStrokeCap(Paint.Cap.ROUND);
            canvas.drawArc(cx - 11 * d, cy - 10 * d, cx + 11 * d, cy + 11 * d, -150, 270, false, p);
            canvas.drawLine(cx - 10 * d, cy - 4 * d, cx - 10 * d, cy - 13 * d, p);
            canvas.drawLine(cx - 10 * d, cy - 4 * d, cx - 1 * d, cy - 4 * d, p);
        }
        private final Paint undoPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private void pass(MotionEvent e) { MotionEvent x = MotionEvent.obtain(e); x.offsetLocation(getLeft() - below.getLeft(), getTop() - below.getTop()); below.dispatchTouchEvent(x); x.recycle(); }
        @Override public boolean onTouchEvent(MotionEvent e) {
            int a = e.getActionMasked(); x = e.getX(); y = e.getY();
            if (a == MotionEvent.ACTION_DOWN) restoring = onUndo() && state != HELD ? activeTab : null;
            if (restoring != null) {
                if (a == MotionEvent.ACTION_UP && onUndo() && restoring.equals(activeTab) && AutoOrder.visibility(restoring, null))
                    performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
                if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) restoring = null;
                else if (a == MotionEvent.ACTION_POINTER_DOWN || !onUndo()) restoring = "";
                return true;
            }
            if (a == MotionEvent.ACTION_DOWN || state == REST) if (swipe.touch(e, this::let)) { waits = false; removeCallbacks(hold); return true; }
            if (a == MotionEvent.ACTION_DOWN) { if (state != REST && state != HELD) rest(); state = REST; downX = x; downY = y; waits = true; removeCallbacks(hold); if (PixelKit.value(AutoAny.KEY) != 0) postDelayed(hold, 420); }
            if (state != HELD) { if (state == REST) pass(e); if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL || a == MotionEvent.ACTION_POINTER_DOWN || Math.hypot(x - downX, y - downY) > slop) { waits = false; removeCallbacks(hold); } return true; }
            if (a == MotionEvent.ACTION_MOVE) { px.to = x; py.to = y; aim(); kick(); } else if (a == MotionEvent.ACTION_UP) drop(); else if (a == MotionEvent.ACTION_CANCEL || a == MotionEvent.ACTION_POINTER_DOWN) { over = null; bin.finish(false); drop(); } return true;
        }
        final AutoSwipe swipe;

        private void let() { MotionEvent stop = MotionEvent.obtain(SystemClock.uptimeMillis(), SystemClock.uptimeMillis(), MotionEvent.ACTION_CANCEL, downX, downY, 0); pass(stop); stop.recycle(); }
        private final AutoPairs.Bin bin = new AutoPairs.Bin(this);
        private AutoPairs.Pair pair;
        private ComponentName source;
        private String heldTab;
        private boolean canPair;
        private ComponentName resolve(Cell cell) {
            PackageManager pm = getContext().getPackageManager();
            ComponentName match = null;
            for (ComponentName cn : sList) {
                if (AutoPairs.id(cn) > 0) continue;
                String key = AutoAny.entry(cn);
                String name = AutoAny.own(key) ? AutoAny.carTitle(key) : label(pm, cn);
                if (!cell.text.equals(name) && !(AutoPairs.SELF.equals(key) && cell.text.equals(String.valueOf(I18n.cs("My phone"))))) continue;
                if (match != null && !match.equals(cn)) return null;
                match = cn;
            }
            if (match == null && cell.app != null) for (ComponentName cn : sList) if (cell.app.equals(cn.getPackageName()) && AutoPairs.id(cn) == 0) {
                if (match != null) return null;
                match = cn;
            }
            return match;
        }
        @Override protected void onDetachedFromWindow() {
            swipe.gone(); removeCallbacks(hold); clearMap(); bin.reset(); rest(); running = false;
            Choreographer.getInstance().removeFrameCallback(this); super.onDetachedFromWindow();
        }
        private AutoPairs.Pair shortcut(Cell cell) {
            AutoPairs.Pair match = null;
            PackageManager pm = getContext().getPackageManager();
            for (AutoPairs.Pair p : AutoPairs.read(getContext())) {
                String title = AutoPairs.label(pm, p);
                if (!title.equals(cell.text)) continue;
                if (match != null) return null;
                match = p;
            }
            if (match == null) return null;
            boolean listed = false;
            for (ComponentName cn : sList) {
                if (AutoPairs.id(cn) == match.id) listed = true;
                else if (AutoPairs.id(cn) == 0 && cell.text.equals(label(pm, cn))) return null;
            }
            return listed ? match : null;
        }

        private void dragged(Canvas c, float s, float m, float l) {
            if (!joining) {
                float into = bin.open > 0 ? Math.min(.95f, bin.open * .95f) : joined == null || mix == null ? 0 : mix.gone(m), size = s * (1 + .2f * l) * (1 - .5f * into), a = (state == FLY && !joining ? Math.min(1, cover.v * 1.2f) : 1) * (1 - into);
                if (l > .02f && a > .02f) { fill.setShadowLayer(13 * d * l, 0, 6 * d * l, Math.round(0x66 * Math.max(0, Math.min(1, a))) << 24); fill.setColor(0xFFFFFFFF); fill.setAlpha(Math.round(255 * a)); c.drawCircle(px.v, py.v - 5 * d * l, size - 1, fill); fill.clearShadowLayer(); }
                picture(c, one, px.v, py.v - 5 * d * l, size, a);
            }
        }
        private View mask, ghost;
        private float offset;
        private void clearMap() {
            if (mask != null && ghost != null) ((ViewGroup) mask).getOverlay().remove(ghost);
            mask = ghost = null;
        }
        private boolean mapTarget(float size, float bottom) {
            clearMap();
            try {
                Object wm = Class.forName("android.view.WindowManagerGlobal").getMethod("getInstance").invoke(null);
                for (Object obj : new ArrayList<Object>((List<?>) Xp.getObjectField(wm, "mViews"))) {
                    View root = (View) obj;
                    if (!root.isAttachedToWindow() || root.getDisplay() == null ||
                       !"RoundedCornerMaskFragment".equals(root.getDisplay().getName())) continue;
                    int gap = root.getWidth() - getWidth();
                    if (gap < size * 1.6f || Math.abs(root.getHeight() - getHeight()) > size * 2) continue;

                    float first = getWidth();
                    for (Cell cell : cells) first = Math.min(first, cell.x());
                    String driver = getContext().getSharedPreferences("carservice", 0).getString("driver_position_setting_key", "");
                    boolean left = "RIGHT".equals(driver) || (!"LEFT".equals(driver) && below() == 0 && first < round * 3.25f);
                    if (below() == 0) AutoRail.drawerSide(left);
                    offset = left ? gap : 0;
                    mask = root;
                    ghost = new View(root.getContext()) {
                        @Override protected void onDraw(Canvas canvas) {
                            canvas.save(); canvas.translate(offset, 0);
                            bin.draw(canvas);
                            if (one != null && !joining) {
                                canvas.clipRect(offset == 0 ? getWidth() - gap : -gap, 0, offset == 0 ? getWidth() : 0, getHeight());
                                dragged(canvas, round, melt.in(), lift.v);
                            }
                            canvas.restore();
                        }
                    };
                    ghost.layout(0, 0, root.getWidth(), root.getHeight());
                    ((ViewGroup) root).getOverlay().add(ghost);
                    float inset = Math.min(size * .93f, gap / 2f);
                    bin.begin(left ? -inset : getWidth() + inset, bottom / 2, size);
                    Health.solved(HEALTH, "Map bin");
                    return true;
                }
            } catch (Throwable t) { clearMap(); Health.problem(HEALTH, "Map bin", "Could not draw beside the app list: " + t); }
            return false;
        }
        private void target() {
            float right = getWidth(), bottom = getHeight() - below(), start = 0;
            for (Cell o : cells) start = Math.max(start, o.all.right);
            float size = Math.min(84 * d, Math.max(54 * d, round * 2));
            if (mapTarget(size, bottom)) return;
            float cx = (start + right) / 2, cy = bottom / 2;
            if (right - start < size * 1.2f) {
                cx = right - Math.max(size * .88f, right * .10f);
                float top = 0;
                for (Cell o : cells) if (o.all.right > cx - size * .65f) top = Math.max(top, o.all.bottom);
                cy = Math.max(cy, Math.min(bottom - size * .9f, (top + bottom) / 2));
                if (top > bottom - size * 1.5f) { size = Math.min(size, 58 * d); cx = right - 42 * d; cy = 40 * d; }
            }
            bin.begin(cx, cy, size);
        }
        private final Runnable hold = () -> { try { grab(); } catch (Throwable t) { Health.problem(HEALTH, PART, OFF + t); } };
        private void grab() {
            if (!waits || state != REST) return; read(); Cell c = null; for (Cell o : cells) if (o.all.contains(Math.round(downX), Math.round(downY))) c = o; if (c == null) return;
            heldTab = activeTab;
            pair = shortcut(c);
            c.app = pair == null ? app(c.text) : pair.key();
            source = pair == null ? resolve(c) : null;
            canPair = pair == null && c.app != null && (source == null || c.app.equals(AutoAny.entry(source)));
            if (source != null && !canPair) c.app = AutoAny.entry(source);
            if (c.app == null) { if (!sNamed) names(); return; }
            MotionEvent stop = MotionEvent.obtain(SystemClock.uptimeMillis(), SystemClock.uptimeMillis(), MotionEvent.ACTION_CANCEL, downX, downY, 0); pass(stop); stop.recycle(); from = c; over = joined = null; overName = ""; round = c.icon.width() / 2f; one = pair == null ? AutoPairs.round(getContext().getPackageManager(), c.app, Math.round(round * 2)) : AutoPairs.icon(getContext().getPackageManager(), pair.a, pair.b, Math.round(round * 2)); state = HELD; bar(); color(c);
            for (CarStudio.Go g : all) g.snap(0); way.snap(1); mix = null; px.snap(c.x()); py.snap(c.y()); px.to = x; py.to = y; lift.to = 1; cover.to = 1; moved = SystemClock.uptimeMillis(); target(); if (!canPair) { performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); kick(); return; } tell("Drop on another app to pair, or on the bin to remove", 60); kick();
        }
        private void aim() {
            bin.hover(bin.hit(x, y));
            if (bin.hot || !canPair) { over = null; melt.to = 0; say.to = 0; return; }
            Cell now = null; float best = round * 1.15f; for (Cell o : cells) { if (o == from || o.icon.isEmpty()) continue; float far = (float) Math.hypot(o.x() - x, o.y() - y); if (far < best) { best = far; now = o; } }
            if (now != null && now.app == null) { now.app = app(now.text); if (now.app == null) now.app = ""; } if (now != null && (now.app.isEmpty() || now.app.equals(from.app))) now = null; if (now == over) { if (over != null && (way.to > 0 ? x < over.x() - round * .22f : x > over.x() + round * .22f)) { way.to = -way.to; named(); } return; }
            if (now != null) { over = joined = now; two = AutoPairs.round(getContext().getPackageManager(), now.app, Math.round(round * 2)); way.snap(x < now.x() ? -1 : 1); if (mix == null || !mix.below.equals(now.app) || !mix.other.equals(from.app)) { melt.snap(0); mix = new PairMelt(getContext().getPackageManager(), now.app, from.app, Math.max(2, Math.round(round * 2.4f)), () -> post(this::kick)); } named(); melt.to = 1; } else { over = null; melt.to = 0; tell("Drop it on another app to open them side by side", 60); }
        }

        private void named() { AutoPairs.Pair p = new AutoPairs.Pair(); p.a = way.to > 0 ? over.app : from.app; p.b = way.to > 0 ? from.app : over.app; overName = AutoPairs.label(getContext().getPackageManager(), p); tell(overName, 60); kick(); }
        private void drop() {
            state = REST; if (from == null) return; lift.to = 0;
            if (bin.show) {
                boolean hit = bin.hit(x, y);
                if (hit) { over = null; melt.to = 0; say.to = 0; }
                boolean gone = hit && heldTab.equals(activeTab) && (pair != null ? AutoPairs.discard(pair) :
                    source != null && sList.contains(source) && AutoOrder.visibility(heldTab, source));
                if (hit && !gone) tell("Could not remove this shortcut", 2);
                bin.finish(gone);
                if (gone) { state = FLY; one = null; cover.snap(0); kick(); return; }
            }
            if (over == null) { state = FLY; px.to = from.x(); py.to = from.y(); melt.to = 0; if (left > 3) say.to = 0; kick(); return; }
            int id = way.to > 0 ? add(over.app, from.app) : add(from.app, over.app); if (id <= 0) { over = null; state = FLY; px.to = from.x(); py.to = from.y(); melt.to = 0; tell(id == 0 ? "Twelve of them fit. Remove one in Pixel Suite first." : "That didn't work. Try again.", 3); kick(); return; }
            state = JOIN; joining = true; px.to = over.x() + way.to * round * .4f; py.to = over.y(); land.to = 1; pulse.to = 1; fx.snap(over.x()); fy.snap(over.y()); AutoPairs.Pair p = AutoPairs.by(AutoPairs.read(getContext()), id); wanted = p == null ? overName : AutoPairs.label(getContext().getPackageManager(), p); tell(wanted, 2.6f); Health.solved(HEALTH, PART); until = SystemClock.uptimeMillis() + 3600; removeCallbacks(find); postDelayed(find, 480); kick();
        }

        private final Runnable find = () -> {
            if (state != JOIN) return; Cell to = null, tab = null; try { read(); for (Cell o : cells) if (o.text.equals(wanted)) to = o; if (to == null && SystemClock.uptimeMillis() > until - 2200) for (Cell o : this.tabs) if (o.text.equals(String.valueOf(I18n.cs("My apps")))) tab = o; } catch (Throwable t) { Log.w(TAG, "find: " + t); }
            if (to == null && tab == null && SystemClock.uptimeMillis() < until) { again(); return; } state = FLY; going = true; cover.to = 0; if (to != null) { fx.to = to.x(); fy.to = to.y(); } else if (tab != null) { toTab = true; fx.to = tab.all.exactCenterX(); fy.to = tab.all.exactCenterY(); tell("It's in My apps", 2.4f); } else seen.to = 1; kick();
        };
        private void again() { postDelayed(find, 150); }
        private void rest() { pair = null; state = REST; from = over = joined = null; one = two = null; mix = null; joining = going = toTab = false; removeCallbacks(find); for (CarStudio.Go g : all) g.snap(0); cells.clear(); invalidate(); }
        private void tell(String text, float time) { String t = String.valueOf(I18n.cs(text)); if (!t.equals(note)) note = t; say.to = 1; left = time; }

        private void kick() { if (running) return; running = true; last = 0; Choreographer.getInstance().postFrameCallback(this); }
        @Override public void doFrame(long now) {
            if (!isAttachedToWindow()) { running = false; return; } float dt = last == 0 ? .008f : Math.min(.034f, (now - last) / 1e9f); last = now; boolean moves = false; for (CarStudio.Go g : all) moves |= g.step(dt, g == px || g == py || g == fx || g == fy ? .3f : .004f); moves |= way.step(dt, .004f); if (mix != null && mix.ripe() < 1) moves = true; if (say.to == 1) { left -= dt; if (left <= 0) say.to = 0; moves = true; }
            if (state == HELD) { if (canPair && !bin.hot) edge(); moves = true; } if (going && seen.to == 0 && Math.hypot(fx.v - fx.to, fy.v - fy.to) < (toTab ? 60 * d : 1.5f)) { seen.to = 1; moves = true; }
            if (state == FLY && !moves) { rest(); running = false; return; } if (state == FLY && one != null && !joining && Math.hypot(px.v - px.to, py.v - py.to) < 1.2f) cover.to = 0; invalidate(); if (moves) Choreographer.getInstance().postFrameCallback(this); else running = false;
        }

        private void edge() {
            long now = SystemClock.uptimeMillis(); if (now - moved < 620 || scroller == -2 || nodes == null) return; float high = 34 * d + below(); int way = y > getHeight() - high ? AccessibilityNodeInfo.ACTION_SCROLL_FORWARD : y < 128 * d * .55f && y > 0 && downY - y > 40 * d ? AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD : 0; if (way == 0) return; moved = now;
            if (nodes.performAction(scroller, way, null)) postDelayed(() -> { if (state == HELD) { Cell was = from; try { read(); } catch (Throwable ignored) { } cover.snap(0); for (Cell o : cells) if (o.text.equals(was.text)) { from = o; o.app = was.app; cover.snap(1); } if (from == was) { was.icon.offset(0, 100000); } aim(); } }, 330);
        }

        private int bar; private int below() { return bar; }
        private void bar() { bar = 0; try { Object g = Class.forName("android.view.WindowManagerGlobal").getMethod("getInstance").invoke(null); for (Object v : new ArrayList<Object>((List<?>) Xp.getObjectField(g, "mViews"))) { View r = (View) v; if (r.getWidth() > r.getHeight() && String.valueOf(((android.view.WindowManager.LayoutParams) r.getLayoutParams()).getTitle()).contains("FacetBar")) bar = r.getHeight(); } } catch (Throwable t) { Log.w(TAG, "bar: " + t); } }

        @Override protected void onDraw(Canvas c) {
            swipe.draw(c); undo(c);
            if (ghost != null) {
                if (!bin.show && bin.amount <= .001f && state != HELD) clearMap();
                else ghost.invalidate();
            } else bin.draw(c);
            if (from == null || one == null) return; float s = round, m = melt.in(), l = lift.v;
            if (cover.v > .01f) { disc(c, from.x(), from.y(), s * 1.04f, back, cover.in()); ring.setStrokeWidth(1.6f * d); ring.setColor(0xFF7F8795); ring.setAlpha(Math.round(90 * cover.in() * (1 - land.in()))); c.drawCircle(from.x(), from.y(), s * .92f, ring); }
            if (joined != null && two != null && (m > .004f || joining)) {
                float cx = joining ? fx.v : joined.x(), cy = joining ? fy.v : joined.y(), done = Math.max(0, Math.min(1.1f, land.v)), a = 1 - seen.in(), k = (1 + .2f * melt.v * (1 - done)) * (toTab ? 1 - .5f * seen.in() : 1); disc(c, joined.x(), joined.y(), s * 1.04f, back, Math.min(1, m * 1.6f) * (state == FLY && going ? cover.in() : 1));
                if (pulse.v > 0 && pulse.v < .995f) { ring.setStrokeWidth(3 * d * (1 - pulse.v)); ring.setColor(0xFF2F7BFF); ring.setAlpha(Math.round(200 * (1 - pulse.in()))); c.drawCircle(cx, cy, s * (1.1f + .75f * pulse.v), ring); }
                if (a > .01f) {
                    float big = s * k, near = joining ? 0 : m * .09f, mx = cx + (px.v - cx) * near, my = cy + (py.v - 5 * d * l - cy) * near; fill.setShader(null); fill.setShadowLayer(9 * d * m * (1 - Math.min(1, done) * .7f), 0, 3 * d * m, Math.round(0x59 * Math.max(0, Math.min(1, a * Math.min(1, m * 1.5f)))) << 24); fill.setColor(0xFFFFFFFF); fill.setAlpha(Math.round(255 * a * Math.min(1, m * 1.5f))); c.drawCircle(mx, my, big - 1, fill); fill.clearShadowLayer();
                    float ripe = mix == null ? 0 : mix.ripe(); if (ripe < 1) picture(c, two, mx, my, big, a); if (ripe > 0) mix.draw(c, mx, my, big, joining ? 1 : m, way.v, a * ripe);
                }
            }
            if (!joining) dragged(c, s, m, l);
            if (say.v > .01f && !note.isEmpty()) { ink.setTextSize(15 * d); float w = Math.min(getWidth() - 24 * d, ink.measureText(note) + 36 * d), mid = getWidth() / 2f, h = 38 * d, t = getHeight() - below() - 18 * d - h + 26 * d * (1 - say.v); box.set(mid - w / 2, t, mid + w / 2, t + h); fill.setShadowLayer(8 * d, 0, 2 * d, Math.round(0x4D * say.in()) << 24); fill.setColor(0xFF2B2D34); fill.setAlpha(Math.round(255 * say.in())); c.drawRoundRect(box, h / 2, h / 2, fill); fill.clearShadowLayer(); ink.setColor(0xFFFFFFFF); ink.setAlpha(Math.round(255 * say.in())); ink.setTextAlign(Paint.Align.CENTER); c.save(); c.clipRect(box); c.drawText(note, mid, t + h / 2 + 5.4f * d, ink); c.restore(); }
        }
        private void disc(Canvas c, float x, float y, float r, int color, float a) { if (a <= .004f) return; fill.setShader(null); fill.setColor(color); fill.setAlpha(Math.round(255 * Math.min(1, a))); c.drawCircle(x, y, r, fill); }
        private void picture(Canvas c, Bitmap b, float x, float y, float r, float a) { fill.setShader(null); fill.setColor(0xFFFFFFFF); fill.setAlpha(Math.round(255 * Math.max(0, Math.min(1, a)))); box.set(x - r, y - r, x + r, y + r); c.drawBitmap(b, null, box, fill); }

        private void color(Cell c) {
            back = (getResources().getConfiguration().uiMode & 48) == 32 ? 0xFF1C1B1F : 0xFFFBF8FA;
            final Bitmap b = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888);
            try { Object root = Xp.callMethod(this, "getViewRootImpl"); Surface s = (Surface) Xp.getObjectField(root, "mSurface"); int px0 = Math.max(0, c.icon.left - 2), py0 = Math.max(0, c.icon.top - 2); PixelCopy.request(s, new Rect(px0, py0, px0 + 2, py0 + 2), b, r -> { try { if (r == PixelCopy.SUCCESS && (b.getPixel(0, 0) >>> 24) > 200) { back = b.getPixel(0, 0); invalidate(); } } finally { b.recycle(); } }, MAIN); } catch (Throwable t) { b.recycle(); Log.w(TAG, "color: " + t); }
        }

        private final ArrayList<Cell> tabs = new ArrayList<Cell>(); private final int[] here = new int[2];
        private void read() {
            cells = new ArrayList<Cell>(); tabs.clear(); scroller = -2; nodes = provider(list); if (nodes == null) throw new IllegalStateException("the list says nothing"); getLocationOnScreen(here); walk(-1, false, 0); if (cells.isEmpty() && tabs.isEmpty()) throw new IllegalStateException("no apps in the list");
        }
        static AccessibilityNodeProvider provider(View v) { AccessibilityNodeProvider p = v.getAccessibilityNodeProvider(); if (p != null) return p; if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { p = provider(((ViewGroup) v).getChildAt(i)); if (p != null) return p; } return null; }
        private void walk(int id, boolean grid, int deep) {
            if (deep > 24) return; AccessibilityNodeInfo n = nodes.createAccessibilityNodeInfo(id); if (n == null) return; grid |= "sectioned-content-grid".equals(n.getViewIdResourceName()); if (n.isScrollable() && scroller == -2) scroller = id;
            if (n.isClickable()) { Cell c = new Cell(); n.getBoundsInScreen(c.all); c.all.offset(-here[0], -here[1]); inside(n, c, 0); if (!c.text.isEmpty() && !c.icon.isEmpty()) { if (grid) cells.add(c); else tabs.add(c); } return; }
            for (int i = 0; i < n.getChildCount(); i++) { int k = child(n, i); if (k != -1) walk(k, grid, deep + 1); }
        }
        private void inside(AccessibilityNodeInfo n, Cell c, int deep) {
            if (deep > 6) return; for (int i = 0; i < n.getChildCount(); i++) { int k = child(n, i); AccessibilityNodeInfo o = k == -1 ? null : nodes.createAccessibilityNodeInfo(k); if (o == null) continue; if (o.getText() != null && c.text.isEmpty()) c.text = o.getText().toString(); if (o.getContentDescription() != null && c.icon.isEmpty()) { o.getBoundsInScreen(c.icon); c.icon.offset(-here[0], -here[1]); } inside(o, c, deep + 1); }
        }
        static int child(AccessibilityNodeInfo n, int i) { try { return (int) ((Long) AccessibilityNodeInfo.class.getMethod("getChildId", int.class).invoke(n, i) >> 32); } catch (Throwable t) { throw new IllegalStateException("the list can't be read: " + t); } }

        private String app(String text) {
            PackageManager pm = getContext().getPackageManager(); for (ComponentName c : sList) { String app = c.getPackageName(); if (AutoPairs.id(c) > 0 || AutoPairs.SELF.equals(app) || AutoAny.CAR.equals(app)) { if (text.equals(label(pm, c))) return null; continue; } if (text.equals(label(pm, c)) && pm.getLaunchIntentForPackage(app) != null) return app; }
            synchronized (sNames) { return sNames.get(text); }
        }
        private final HashMap<ComponentName, String> labels = new HashMap<ComponentName, String>();
        private String label(PackageManager pm, ComponentName c) {
            AutoPairs.Pair two = AutoPairs.id(c) > 0 ? AutoPairs.by(AutoPairs.now(), AutoPairs.id(c)) : null; if (two != null) return AutoPairs.label(pm, two); String s = labels.get(c); if (s != null) return s;
            try { s = String.valueOf(pm.getActivityInfo(c, 0).loadLabel(pm)); } catch (Throwable t) { try { s = String.valueOf(pm.getServiceInfo(c, 0).loadLabel(pm)); } catch (Throwable u) { s = AutoPairs.app(pm, c.getPackageName()); } } labels.put(c, s); return s;
        }

        private void names() {
            if (sNaming) return; sNaming = true; final Context c = getContext().getApplicationContext(); new Thread(() -> {
                PackageManager pm = c.getPackageManager(); for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) try { String n = String.valueOf(r.loadLabel(pm)); if (!AutoPairs.SELF.equals(r.activityInfo.packageName) && !AutoAny.CAR.equals(r.activityInfo.packageName)) synchronized (sNames) { if (!sNames.containsKey(n)) sNames.put(n, r.activityInfo.packageName); } } catch (Throwable ignored) { }
                MAIN.post(() -> { sNamed = true; sNaming = false; if (waits && state == REST) hold.run(); });
            }).start();
        }

        private int add(String a, String b) {
            Parcel in = Parcel.obtain(), out = Parcel.obtain();
            try { in.writeInt(CarSplitHost.ADD); in.writeString(a); in.writeString(b); IBinder w = (IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "window"); if (!w.transact(CarPhoneHost.ASK, in, out, 0) || out.dataAvail() < 4) throw new IllegalStateException("no answer"); Health.solved(HEALTH, "New pair"); return out.readInt(); }
            catch (Throwable t) { Health.problem(HEALTH, "New pair", "Two apps you put together in your car aren't saved: " + t); return -1; } finally { in.recycle(); out.recycle(); }
        }
    }
}
