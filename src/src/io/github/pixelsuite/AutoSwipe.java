package io.github.pixelsuite;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.PixelCopy;
import android.view.Surface;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

final class AutoSwipe implements Choreographer.FrameCallback {
    private static final String TAG = "AutoSwipe", HEALTH = AutoOrder.HEALTH, LIST = "Swiping between the tabs of your car's app list doesn't work: ", PHONE = "Swiping between Favorites, Recents and Contacts in your car doesn't work: "; private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final int REST = 0, WAIT = 1, DRAG = 2, SETTLE = 3, BACK = 4;
    private final View layer, below, list; private final float d; private final int slop; private int state, side; private boolean decided, up, ready, running, going; private float downX, downY, from, to; private long last, until; private Bitmap shot; private int turn;
    private final CarStudio.Go at = new CarStudio.Go(0, 260, 31), fresh = new CarStudio.Go(0, 420, 41); private float pill; private VelocityTracker speed; private AccessibilityNodeProvider nodes; private static Method sNode, sDraw;
    private final ArrayList<Tab> tabs = new ArrayList<Tab>(); private int open = -1, top, back, tint, left, right; private String was = "", next = ""; private final Rect knob = new Rect(); private final int[] here = new int[2];
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); private final RectF box = new RectF(); private final Path round = new Path(); private final Rect src = new Rect(), dst = new Rect();
    private static final class Tab { int id; final Rect all = new Rect(), icon = new Rect(); boolean on; }

      private final boolean calls;
    AutoSwipe(View layer, View below, View list) { this(layer, below, list, false); }
    AutoSwipe(View layer, View below, View list, boolean calls) { this.calls = calls; this.layer = layer; this.below = below; this.list = list; d = layer.getResources().getDisplayMetrics().density; slop = ViewConfiguration.get(layer.getContext()).getScaledTouchSlop(); }

    void check() {
        try { if (!layer.isAttachedToWindow() || state != REST) return; tools(); read(); List<String> ids = ids(); if (ids.size() < 2) return; if (tabs.size() != ids.size()) throw new IllegalStateException(tabs.size() + " tabs instead of " + ids.size()); if (open < 0) throw new IllegalStateException("no tab is open"); Health.solved(HEALTH, part()); }
        catch (Throwable t) { Health.problem(HEALTH, part(), (calls ? PHONE : LIST) + t); }
    }
    private String part() { return calls ? "Phone swipe" : "Swipe"; }
    private List<String> ids() { if (!calls) return AutoOrder.shown(); ArrayList<String> n = new ArrayList<String>(); for (int i = 0; i < tabs.size(); i++) n.add(String.valueOf(i)); return n; }
    private void tools() throws Exception { if (sDraw != null) return; Method n = View.class.getDeclaredMethod("updateDisplayListIfDirty"); n.setAccessible(true); sNode = n; sDraw = Canvas.class.getMethod("drawRenderNode", Class.forName("android.graphics.RenderNode")); }

    boolean touch(MotionEvent e, Runnable let) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) { if (state != REST) end(true); downX = e.getX(); downY = e.getY(); decided = false; if (speed == null) speed = VelocityTracker.obtain(); else speed.clear(); speed.addMovement(e); return false; }
        if (speed != null) speed.addMovement(e);
        if (state == WAIT || state == DRAG) {
            if (up) return true; to = e.getX() - from;
            if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { up = true; going = a == MotionEvent.ACTION_UP; if (state == DRAG) let(); }
            else if (state == DRAG) { at.snap(pull(to)); kick(); }
            return true;
        }
        if (state != REST) return true;
        if (a != MotionEvent.ACTION_MOVE || decided) return false; float x = e.getX() - downX, y = e.getY() - downY; if (Math.hypot(x, y) <= slop) return false;
        decided = true; if (Math.abs(x) < 1.35f * Math.abs(y)) return false;
        try { if (!begin(x)) return false; } catch (Throwable t) { Health.problem(HEALTH, part(), (calls ? PHONE : LIST) + t); state = REST; return false; }
        from = e.getX(); to = 0; let.run(); return true;
    }

    private float wide() { return Math.max(1, layer.getWidth() - left - right); }

    private float pull(float x) { float w = wide(); if (side == 0 || x * side > 0) return (float) (Math.signum(x) * w * .16f * (1 - Math.exp(-Math.abs(x) / (w * .4f)))); return Math.max(-w, Math.min(w, x)); }

    private boolean begin(float x) throws Exception {
        tools(); read(); bar(); began = SystemClock.uptimeMillis(); final List<String> ids = ids(); if (tabs.size() < 2 || calls && AutoDial.typing(layer, downX, downY)) return false; if (tabs.size() != ids.size() || open < 0) throw new IllegalStateException(tabs.size() + " tabs, " + ids.size() + " expected, open " + open);
        boolean mirrored = tabs.get(0).all.left > tabs.get(1).all.left; side = x < 0 ? 1 : -1; int n = open + (mirrored ? -side : side); if (n < 0 || n >= tabs.size()) { side = 0; n = open; }
        was = ids.get(open); next = ids.get(n); knob.setEmpty(); toTab = n; ready = up = going = false; pill = 0; at.snap(0); fresh.snap(0); state = WAIT; final int now = ++turn; final Bitmap b = Bitmap.createBitmap(layer.getWidth(), layer.getHeight(), Bitmap.Config.ARGB_8888);
        layer.getLocationInWindow(here); Surface s = (Surface) Xp.getObjectField(Xp.callMethod(layer, "getViewRootImpl"), "mSurface");
        PixelCopy.request(s, new Rect(here[0], here[1], here[0] + b.getWidth(), here[1] + b.getHeight()), b, r -> { if (now != turn || state != WAIT) { b.recycle(); return; } if (r != PixelCopy.SUCCESS) { b.recycle(); Health.problem(HEALTH, part(), "The next tab opens without moving in: no picture of the page (" + r + ")"); if (side != 0) go(toTab, next); state = up ? REST : BACK; until = 0; kick(); return; } shot(b); }, MAIN);
        return true;
    }

    private void go(int tab, String name) { boolean done = false; try { done = nodes.performAction(tabs.get(tab).id, AccessibilityNodeInfo.ACTION_CLICK, null); } catch (Throwable t) { Log.w(TAG, "tap: " + t); } if (!done && !calls) AutoOrder.open(name); }
    private int toTab; private long began;

    private void bar() { left = right = 0; try { Object g = Class.forName("android.view.WindowManagerGlobal").getMethod("getInstance").invoke(null); for (Object v : new ArrayList<Object>((List<?>) Xp.getObjectField(g, "mViews"))) { View r = (View) v; if (r.getWidth() < r.getHeight() && r.getWidth() < layer.getWidth() / 3 && String.valueOf(((android.view.WindowManager.LayoutParams) r.getLayoutParams()).getTitle()).contains("FacetBar")) { if (AutoRail.driverRight(false)) right = r.getWidth(); else left = r.getWidth(); } } } catch (Throwable t) { Log.w(TAG, "bar: " + t); } }
    private void shot(Bitmap b) {
        shot = b; back = b.getPixel(Math.min(b.getWidth() - 1, 3), Math.min(b.getHeight() - 1, top + 3)) | 0xFF000000; look(b); state = DRAG; until = SystemClock.uptimeMillis() + 2500; if (side != 0) go(toTab, next);
        at.snap(pull(to)); if (up) let(); kick();
    }

    private void look(Bitmap b) {
        Rect i = tabs.get(open).icon; int y = i.centerY(), row = b.getPixel(Math.min(b.getWidth() - 1, 2), Math.max(0, Math.min(b.getHeight() - 1, y))), x = Math.max(0, i.left - Math.round(3 * d)); if (y < 0 || y >= b.getHeight() || i.right >= b.getWidth()) return; tint = b.getPixel(x, y); if (near(tint, row)) return;
        int l = x, r = Math.min(b.getWidth() - 1, i.right + Math.round(3 * d)), t = y, u = y; while (l > 0 && near(b.getPixel(l - 1, y), tint)) l--; while (r < b.getWidth() - 1 && near(b.getPixel(r + 1, y), tint)) r++; while (t > 0 && near(b.getPixel(x, t - 1), tint)) t--; while (u < b.getHeight() - 1 && near(b.getPixel(x, u + 1), tint)) u++;
        if (r - l < i.width() || r - l > tabs.get(open).all.width() || u - t < i.height() / 2) return; knob.set(l, t, r + 1, u + 1);
    }
    private static boolean near(int a, int b) { return Math.abs((a >> 16 & 255) - (b >> 16 & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255)) + Math.abs((a & 255) - (b & 255)) < 14; }

    private void let() {
        float v = 0; if (speed != null) { speed.computeCurrentVelocity(1000); v = speed.getXVelocity(); } float w = wide(), gone = -side * at.v, fast = -side * v;
        going = going && side != 0 && gone > 0 && (fast > 260 * d || gone > w * .28f && fast > -160 * d); at.to = going ? -side * w : 0; at.s = side != 0 ? Math.max(-7 * w, Math.min(7 * w, v)) : 0; state = SETTLE; until = SystemClock.uptimeMillis() + 2500; kick();
    }

    private void end(boolean soon) {  if (soon && side != 0 && !going && (state == DRAG || state == SETTLE)) go(open, was); turn++; state = REST; side = 0; if (shot != null) { shot.recycle(); shot = null; } layer.invalidate(); }
    void gone() { end(false); if (speed != null) { speed.recycle(); speed = null; } running = false; Choreographer.getInstance().removeFrameCallback(this); }
    boolean moves() { return state != REST; }

    private void kick() { if (running) return; running = true; last = 0; Choreographer.getInstance().postFrameCallback(this); }
    @Override public void doFrame(long now) {
        running = false; if (state == REST || state == WAIT || shot == null) { if (state == BACK && shot == null) state = REST; return; } float dt = last == 0 ? .008f : Math.min(.034f, (now - last) / 1e9f); boolean more = false;
        try {
            if (state != BACK && side != 0 && !ready && on(toTab)) { ready = true; fresh.to = 1; }
            more |= fresh.step(dt, .004f); float p = Math.min(1, Math.abs(at.v) / wide()), was0 = pill; if (at.v * side > 0) p = 0; if (ready) pill += (p - pill) * (1 - (float) Math.exp(-dt * 34)); if (Math.abs(pill - was0) > .0005f) more = true;
            if (state == SETTLE) {
                boolean slides = at.step(dt, .5f); more = true;
                if (!slides) { if (going) { if (ready && fresh.v > .99f && pill > .995f) { Health.solved(HEALTH, part()); end(false); return; } } else if (side == 0) { end(false); return; } else { go(open, this.was); state = BACK; } }
            } else if (state == BACK) { more = true; if (on(open)) { if (++calm > 2) { end(false); return; } } else calm = 0; }
            if (state != DRAG && SystemClock.uptimeMillis() > until) { Health.problem(HEALTH, part(), "The next tab of your car's app list opens too slowly for a swipe"); end(false); return; } if (state == DRAG && side != 0 && !ready) more = true;
        } catch (Throwable t) { Health.problem(HEALTH, part(), (calls ? PHONE : LIST) + t); end(false); return; }
        layer.invalidate(); if (more) { running = true; last = now; Choreographer.getInstance().postFrameCallback(this); }
    }
    private int calm;

    void draw(Canvas c) {
        if (shot == null || state == REST || state == WAIT) return;
        try {
            int w = layer.getWidth(), h = layer.getHeight(); float step = wide(), v = at.v, p = Math.min(1, Math.abs(v) / step); boolean leaves = side != 0 && v * side < 0;
            fill.setAlpha(255); fill.setColor(back); c.drawRect(0, top, w, h, fill);
            int k = c.save(); c.clipRect(left, top, w - right, h); fill.setAlpha(Math.round(255 * (leaves ? 1 - .65f * p : 1))); src.set(left, top, w - right, h); box.set(v + left, top, v + w - right, h); c.drawBitmap(shot, src, box, fill);
            if (leaves && ready) { float x = v + side * step; int j = c.save(); c.clipRect(x + left, top, x + w - right, h); c.translate(x, 0); live(c); fill.setColor(back); fill.setAlpha(Math.round(255 * (1 - fresh.in() * (.35f + .65f * p)))); c.drawRect(0, top, w, h, fill); c.restoreToCount(j); }
            soft(c, left, 1, h, v); soft(c, w - right, -1, h, v); c.restoreToCount(k); row(c, w);
        } catch (Throwable t) { Health.problem(HEALTH, part(), (calls ? PHONE : LIST) + t); MAIN.post(() -> end(false)); }
    }

    private void soft(Canvas c, float x, int way, int h, float v) { float far = 22 * d, a = Math.min(1, Math.min(Math.abs(v), Math.abs(wide() - Math.abs(v))) / (26 * d)); if (a <= .01f) return; edge.setShader(new android.graphics.LinearGradient(x, 0, x + way * far, 0, back, back & 0xFFFFFF, android.graphics.Shader.TileMode.CLAMP)); edge.setAlpha(Math.round(255 * a)); c.drawRect(Math.min(x, x + way * far), top, Math.max(x, x + way * far), h, edge); }
    private final Paint edge = new Paint();
    private void live(Canvas c) throws Exception { Object node = sNode.invoke(below); sDraw.invoke(c, node); }
    private void part(Canvas c, Rect r, boolean old) throws Exception { int k = c.save(); c.clipRect(r); if (old) { fill.setAlpha(255); c.drawBitmap(shot, 0, 0, fill); } else live(c); c.restoreToCount(k); }

    private void row(Canvas c, int w) throws Exception {
        src.set(0, 0, w, top); part(c, src, true); if (!ready || side == 0) return; int k = c.saveLayerAlpha(0, 0, w, top, Math.round(255 * Math.max(0, Math.min(1, pill)))); live(c); c.restoreToCount(k); if (knob.isEmpty()) return;
        int far = tabs.get(toTab).icon.centerX() - tabs.get(open).icon.centerX(); dst.set(knob); dst.offset(far, 0); part(c, knob, false); part(c, dst, true);
        float x = far * pill, r = knob.height() / 2f; box.set(knob.left + x, knob.top, knob.right + x, knob.bottom); fill.setColor(tint | 0xFF000000); c.drawRoundRect(box, r, r, fill); round.reset(); round.addRoundRect(box, r, r, Path.Direction.CW);
        k = c.save(); c.clipPath(round); sign(tabs.get(open).icon); part(c, dst, true); sign(tabs.get(toTab).icon); part(c, dst, false); c.restoreToCount(k);
    }

    private void sign(Rect icon) { dst.set(icon); dst.inset(-Math.round(d), -Math.round(d)); }

    private void read() {
        tabs.clear(); open = -1; top = 0; nodes = AutoDrop.Layer.provider(list); if (nodes == null) throw new IllegalStateException("the list says nothing"); layer.getLocationOnScreen(here); walk(-1, 0);
        if (calls) { Tab on = null; for (Tab t : tabs) if (t.on) on = t; if (on == null || on.all.bottom > layer.getHeight() * .4f) tabs.clear(); else for (int i = tabs.size() - 1; i >= 0; i--) { Rect r = tabs.get(i).all; if (Math.abs(r.centerY() - on.all.centerY()) > on.all.height() / 4 || Math.abs(r.height() - on.all.height()) > on.all.height() / 3) tabs.remove(i); } }
        for (int i = 0; i < tabs.size(); i++) { if (tabs.get(i).on) open = i; top = Math.max(top, tabs.get(i).all.bottom); }
    }
    private void walk(int id, int deep) {
        if (deep > 24) return; AccessibilityNodeInfo n = nodes.createAccessibilityNodeInfo(id); if (n == null || "sectioned-content-grid".equals(n.getViewIdResourceName())) return;
        if (n.isClickable() || n.isSelected()) { if (calls && n.isScrollable()) return; Tab t = new Tab(); t.id = id; t.on = n.isSelected(); n.getBoundsInScreen(t.all); t.all.offset(-here[0], -here[1]); icon(n, t, 0); if (!t.icon.isEmpty()) tabs.add(t); return; }
        for (int i = 0; i < n.getChildCount(); i++) { int k = AutoDrop.Layer.child(n, i); if (k != -1) walk(k, deep + 1); }
    }
    private void icon(AccessibilityNodeInfo n, Tab t, int deep) { if (deep > 6) return; for (int i = 0; i < n.getChildCount(); i++) { int k = AutoDrop.Layer.child(n, i); AccessibilityNodeInfo o = k == -1 ? null : nodes.createAccessibilityNodeInfo(k); if (o == null) continue; if (o.getContentDescription() != null && t.icon.isEmpty()) { o.getBoundsInScreen(t.icon); t.icon.offset(-here[0], -here[1]); } icon(o, t, deep + 1); } }
    private long seen;

    private boolean on(int i) {
        AccessibilityNodeInfo n = nodes.createAccessibilityNodeInfo(tabs.get(i).id); if (n != null && n.isSelected()) return true; long now = SystemClock.uptimeMillis(); if (now - began < 150 || now - seen < 70) return false; seen = now;
        int o = open, t = top; ArrayList<Tab> old = new ArrayList<Tab>(tabs); boolean yes = false; try { read(); yes = open == i && tabs.size() == old.size(); } finally { if (tabs.size() != old.size()) { tabs.clear(); tabs.addAll(old); } open = o; top = t; } return yes;
    }
}
