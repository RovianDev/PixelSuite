package io.github.pixelsuite;

import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.view.Choreographer;
import android.view.Display;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

import java.util.ArrayList;

public class CarSplit extends Activity implements Choreographer.FrameCallback {
    private static final float LONGEST = 2.6f;
    private final Handler main = new Handler(Looper.getMainLooper()); private WindowManager windows; private IBinder system; private int display; private AutoPairs.Pair pair; private final Rect safe = new Rect(), area = new Rect(); private boolean wide = true, open, shown, asked, leaving; private float d = 1;
    private final Half[] halves = {new Half(), new Half()}; private final CarStudio.Go at = new CarStudio.Go(.5f, 260, 30), veil = new CarStudio.Go(0, 190, 27);   private final CarStudio.Go carry = new CarStudio.Go(0, 210, 26); private boolean running, dragging, turned, carried, held, handed; private long last, since; private float from, start;
    private Stage stage; private Veil cover; private final ArrayList<Chip> chips = new ArrayList<Chip>(); private Chip grab, flip; private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), ink = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);

    private static final class Half { String app = "", name = ""; Bitmap icon; int tint = 0xFF5B7CFA; final CarStudio.Go l = new CarStudio.Go(0, 210, 26), t = new CarStudio.Go(0, 210, 26), r = new CarStudio.Go(0, 210, 26), b = new CarStudio.Go(0, 210, 26); boolean gone; void to(RectF x, boolean now) { l.to = x.left; t.to = x.top; r.to = x.right; b.to = x.bottom; if (now) { l.snap(l.to); t.snap(t.to); r.snap(r.to); b.snap(b.to); } } boolean step(float dt) { return l.step(dt, .3f) | t.step(dt, .3f) | r.step(dt, .3f) | b.step(dt, .3f); } }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved); windows = getWindowManager(); display = windows.getDefaultDisplay().getDisplayId(); d = getResources().getDisplayMetrics().density;
        pair = AutoPairs.by(AutoPairs.read(this), AutoPairs.id(getIntent().getComponent())); if (display == Display.DEFAULT_DISPLAY || pair == null) { AppToast.makeText(this, I18n.cs(pair == null ? "These two apps aren't together anymore." : "Open it on your car's screen."), 1).show(); finish(); return; }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE); getWindow().getDecorView().setBackgroundColor(0xFF000000); line.setStyle(Paint.Style.STROKE); line.setStrokeCap(Paint.Cap.ROUND); line.setStrokeJoin(Paint.Join.ROUND); ink.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        kept = pair.copy(); getContentResolver().registerContentObserver(android.provider.Settings.Secure.getUriFor(AutoPairs.KEY), false, edits); at.snap(pair.at); halves[0].app = pair.a; halves[1].app = pair.b; stage = new Stage(this); setContentView(stage); picture();
        stage.setOnApplyWindowInsetsListener((v, i) -> { safe.set(i.getSystemWindowInsetLeft(), i.getSystemWindowInsetTop(), i.getSystemWindowInsetRight(), i.getSystemWindowInsetBottom()); measure(); return i; });
    }
    private void picture() { final Context c = getApplicationContext(); final int n = Math.round(72 * d); for (final Half h : halves) { final String app = h.app; new Thread(() -> { PackageManager pm = c.getPackageManager(); final Bitmap b = AutoPairs.round(pm, app, n); final int tint = AutoPairs.tint(b); final String name = AutoPairs.app(pm, app); main.post(() -> { h.icon = b; h.tint = tint; h.name = name; draw(); }); }).start(); } }
    @Override protected void onStart() { super.onStart(); open = true; if (pair == null || leaving) return; edited(false); if (leaving) return; measure(); reopen(); }

    private AutoPairs.Pair kept; private final android.database.ContentObserver edits = new android.database.ContentObserver(main) { @Override public void onChange(boolean self) { if (open && !leaving) edited(true); } };
    private void edited(boolean live) {
        try {
            AutoPairs.Pair q = AutoPairs.by(AutoPairs.read(this), kept.id); if (q == null) return; boolean same = q.a.equals(kept.a) && q.b.equals(kept.b), turn = q.a.equals(kept.b) && q.b.equals(kept.a); live &= shown && !dragging;
            if (turn && halves[0].app.equals(q.a)) { kept = q; pair = q.copy(); } else if (turn && live) { kept = q; flip(); pair = q.copy(); at.to = q.at; } else if (!same) { leaving = true; main.post(this::recreate); }
            else if (Math.abs(q.at - kept.at) > .001f) { kept = q; float to = halves[0].app.equals(q.a) ? q.at : 1 - q.at; if (live) { main.removeCallbacks(uncover); flipping = false; carry(); veil.to = 1; at.to = to; settle = true; chips(false); kick(); } else { at.snap(to); aim(true); place(); } }
            Health.solved(AutoPairs.HEALTH, "Edited");
        } catch (Throwable t) { Health.problem(AutoPairs.HEALTH, "Edited", "A pair you change while it's open in your car stays as it was: " + t); }
    }

    private void reopen() { boolean any = false; for (int i = 0; i < 2; i++) if (halves[i].gone) { any = true; again(i); } if (!any) return; main.removeCallbacks(both); main.postDelayed(both, 5000); }
    private final Runnable both = () -> {
        if (!open || leaving || halves[0].gone || halves[1].gone) return; final boolean[] told = {false, false}; say(CarSplitHost.STATE, null, p -> { if (p.dataAvail() < 8) return; told[0] = true; told[1] = p.readInt() == 2 & p.readInt() == 2; });
        if (!told[0]) { Health.problem(AutoPairs.HEALTH, "Answer", "Two apps side by side don't open in your car: Android's side doesn't answer"); return; } Health.solved(AutoPairs.HEALTH, "Answer");
        if (told[1]) Health.solved(AutoPairs.HEALTH, "Both apps"); else Health.problem(AutoPairs.HEALTH, "Both apps", "One of the two apps you put side by side doesn't open in your car");
    };
    @Override protected void onStop() { super.onStop(); open = false; if (dragging) settle = true; hide(); }
    @Override protected void onDestroy() { super.onDestroy(); getContentResolver().unregisterContentObserver(edits); hide(); if (pair != null && asked) say(CarSplitHost.CLOSE, null, x -> { }); main.removeCallbacksAndMessages(null); }
    @SuppressWarnings("deprecation") @Override public void onBackPressed() { finish(); }
    @Override public void onConfigurationChanged(android.content.res.Configuration c) { super.onConfigurationChanged(c); d = getResources().getDisplayMetrics().density; main.post(this::measure); }

    private float gap() { return 12 * d; }
    private void measure() {
        if (stage == null || stage.getWidth() == 0) return; int e = Math.round(6 * d); Rect now = new Rect(safe.left + e, safe.top + e, stage.getWidth() - safe.right - e, stage.getHeight() - safe.bottom - e); if (now.width() < 50 || now.height() < 50) return; boolean same = now.equals(area); area.set(now); wide = area.width() >= area.height();
        if (!same) aim(true); if (!open) return; if (!shown) { show(); if (asked) back(); } if (!asked) { asked = true; veil.snap(1); for (Half h : halves) bloom(h); since = android.os.SystemClock.uptimeMillis(); started = false; cover(); main.postDelayed(begin, 400); main.postDelayed(watch, 260); main.removeCallbacks(both); main.postDelayed(both, 9000); kick(); } else if (!same) { place(); chips(true); }
    }

    private boolean started; private final Runnable begin = this::begin; private void begin() {
        if (started || leaving) return; started = true; main.removeCallbacks(begin); boolean covered = cover != null && cover.drawn; since = android.os.SystemClock.uptimeMillis(); ask(CarSplitHost.OPEN); if (covered) Health.solved(AutoPairs.HEALTH, "Cover"); else if (open && shown) Health.problem(AutoPairs.HEALTH, "Cover", "An app's start picture flashes when two apps open side by side in your car");
    }

    private void back() { flipping = false; if (!seen) { veil.snap(1); main.removeCallbacks(watch); main.postDelayed(watch, 90); } else if (!settle) veil.to = 0; chips(true); main.removeCallbacks(look); main.postDelayed(look, 1600); }
    private boolean seen; private final Runnable look = this::look; private void look() { if (!open || !shown || grab == null || dragging || settle || veil.to > 0) return; if (grab.in.v < .9f || (grab.told & WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE) != 0 || cover != null && cover.getVisibility() == View.VISIBLE) Health.problem(AutoPairs.HEALTH, "Return", "The divider between two apps doesn't come back when you return to them"); else Health.solved(AutoPairs.HEALTH, "Return"); }

    private RectF side(int i, float share) { float g = gap(); if (wide) { float w = (area.width() - g) * share; return i == 0 ? new RectF(area.left, area.top, area.left + w, area.bottom) : new RectF(area.left + w + g, area.top, area.right, area.bottom); } float h = (area.height() - g) * share; return i == 0 ? new RectF(area.left, area.top, area.right, area.top + h) : new RectF(area.left, area.top + h + g, area.right, area.bottom); }
    private void aim(boolean now) { for (int i = 0; i < 2; i++) halves[i].to(side(i, at.v), now); }
    private void bloom(Half h) { float cx = (h.l.to + h.r.to) / 2, cy = (h.t.to + h.b.to) / 2, k = .9f; h.l.v = cx + (h.l.to - cx) * k; h.r.v = cx + (h.r.to - cx) * k; h.t.v = cy + (h.t.to - cy) * k; h.b.v = cy + (h.b.to - cy) * k; }
    private float middle() { return wide ? area.left + (area.width() - gap()) * at.v + gap() / 2 : area.top + (area.height() - gap()) * at.v + gap() / 2; }

    private interface Read { void from(Parcel p); }
    private boolean say(int what, Parcel in, Read then) {
        Parcel p = in, out = then == null ? null : Parcel.obtain(); if (p == null) { p = Parcel.obtain(); p.writeInt(what); p.writeInt(display); }
        try { if (system == null) system = (IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "window"); boolean ok = system.transact(CarPhoneHost.ASK, p, out, out == null ? IBinder.FLAG_ONEWAY : 0); if (ok && out != null) then.from(out); return ok; }
        catch (Throwable t) { Health.caught(t); return false; } finally { p.recycle(); if (out != null) out.recycle(); }
    }
    private final Binder ear = new Binder() { @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws android.os.RemoteException { if (code != CarSplitHost.GONE) return super.onTransact(code, data, reply, flags); final int i = data.readInt(); main.post(() -> gone(i)); return true; } };
    private void ask(int what) {
        Parcel p = Parcel.obtain(); p.writeInt(what); p.writeInt(display); if (what == CarSplitHost.OPEN) { p.writeStrongBinder(ear); p.writeFloat(14 * d); }
        for (int i = 0; i < 2; i++) { if (what == CarSplitHost.OPEN) p.writeString(halves[i].app); RectF r = side(i, at.to); p.writeInt(Math.round(r.left)); p.writeInt(Math.round(r.top)); p.writeInt(Math.round(r.right)); p.writeInt(Math.round(r.bottom)); } if (what == CarSplitHost.PLACE) { p.writeInt(turned ? 1 : 0); turned = false; }
        say(what, p, null);
    }
    private void place() { if (asked && started) ask(CarSplitHost.PLACE); }

    private final Runnable watch = new Runnable() { @Override public void run() {
        if (!open || leaving) return; final int[] s = {0, 0}; say(CarSplitHost.STATE, null, p -> { if (p.dataAvail() >= 8) { s[0] = p.readInt(); s[1] = p.readInt(); } }); long far = android.os.SystemClock.uptimeMillis() - since; boolean done = (s[0] == 2 || halves[0].gone) && (s[1] == 2 || halves[1].gone);
        if (done && far > 420 || far > LONGEST * 1000) { seen = true; if (!dragging) veil.to = 0; chips(true); kick(); if (done) Health.solved(AutoPairs.HEALTH, "Open"); } else main.postDelayed(this, 90);
    } };
    private void gone(int i) { if (leaving || pair == null) return; halves[i].gone = true; if (halves[0].gone && halves[1].gone) { leaving = true; finish(); return; } chips(true); draw(); }
    private void again(int i) { halves[i].gone = false; since = android.os.SystemClock.uptimeMillis(); chips(true); draw(); Parcel p = Parcel.obtain(); p.writeInt(CarSplitHost.AGAIN); p.writeInt(display); p.writeInt(i); say(CarSplitHost.AGAIN, p, null); }

    private void kick() { if (running) return; running = true; last = 0; Choreographer.getInstance().postFrameCallback(this); }
    @Override public void doFrame(long now) {
        if (!running) return; if (!open) { running = false; return; } float dt = last == 0 ? .008f : Math.min(.034f, (now - last) / 1e9f); last = now; boolean moves = dragging;
        boolean slides = at.step(dt, .0006f); if (slides && !flipping) aim(true); moves |= slides | veil.step(dt, .004f); if (carried) { carry.to = middle(); if (dragging) carry.snap(carry.to); moves |= carry.step(dt, .3f); } for (Half h : halves) moves |= h.step(dt); for (Chip c : chips) moves |= c.step(dt);
        if (!moves && settle) { settle = false; place(); for (Chip c : chips) if (c.kind == FLIP || c.kind == GRAB) c.place(); main.removeCallbacks(uncover); main.postDelayed(uncover, 240); } if (!moves) flipping = false; draw(); cover();
        if (moves) Choreographer.getInstance().postFrameCallback(this); else running = false;
    }

    private void cover() { if (cover == null) return; boolean on = veil.v > .003f || dragging; if (on == (cover.getVisibility() == View.VISIBLE)) return; cover.setVisibility(on ? View.VISIBLE : View.GONE); }
    private boolean settle, flipping; private final Runnable uncover = () -> { if (dragging || settle) return; veil.to = 0; drop(); chips(true); kick(); };

    private void carry() { if (flip == null || cover == null) return; held = true; handed = false; main.removeCallbacks(let); if (!carried) { carried = true; carry.snap(middle()); } }

    private void hand() { if (!held || flip == null) return; flip.in.snap(0); flip.invalidate(); }

    private void drop() { if (!held) return; held = false; if (flip == null) return; flip.in.snap(1); flip.invalidate(); follows(); main.removeCallbacks(let); main.postDelayed(let, 34); }
    private final Runnable let = () -> { if (held) return; carried = false; if (cover != null) cover.invalidate(); };
    private void follows() { float a = wide ? flip.lay.x + flip.w / 2f : flip.lay.y + flip.h / 2f; if (Math.abs(a - middle()) < 3 * d) Health.solved(AutoPairs.HEALTH, "Arrows"); else Health.problem(AutoPairs.HEALTH, "Arrows", "The arrows aren't beside the line between two apps in your car"); }
    private void draw() { if (stage != null) stage.invalidate(); if (cover != null && (veil.v > 0 || dragging)) cover.invalidate(); for (Chip c : chips) c.invalidate(); }

    private void drag(MotionEvent e) {
        float now = wide ? e.getRawX() : e.getRawY(); int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) { from = now; start = at.v; grab.press.to = 1; kick(); return; }
        if (a == MotionEvent.ACTION_MOVE) {
            if (!dragging && Math.abs(now - from) > 6 * d) { dragging = true; settle = false; main.removeCallbacks(uncover); flipping = false; veil.to = 1; from = now; start = at.v; carry(); chips(false); }
            if (dragging) { float room = (wide ? area.width() : area.height()) - gap(), share = AutoPairs.clamp(start + (now - from) / room); for (float s : new float[]{1 / 3f, .5f, 2 / 3f}) if (Math.abs(share - s) < .014f) share = s; at.to = share; kick(); } return;
        }
        grab.press.to = 0; if (dragging) { dragging = false; settle = true; Health.solved(AutoPairs.HEALTH, "Divider"); } kick();
    }

    private void flip() {
        if (dragging) return; main.removeCallbacks(uncover); carry(); Half x = halves[0]; halves[0] = halves[1]; halves[1] = x; turned = !turned; String s = pair.a; pair.a = pair.b; pair.b = s; at.snap(1 - at.to); flipping = true; veil.to = 1; for (int i = 0; i < 2; i++) halves[i].to(side(i, at.v), false); settle = true; chips(false); kick();
    }

    private WindowManager.LayoutParams over(int w, int h, boolean touch) { WindowManager.LayoutParams p = new WindowManager.LayoutParams(w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED | (touch ? 0 : WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE), PixelFormat.TRANSLUCENT); p.gravity = android.view.Gravity.LEFT | android.view.Gravity.TOP; p.layoutInDisplayCutoutMode = 3; p.setTitle("PixelSplit"); try { WindowManager.LayoutParams.class.getMethod("setFitInsetsTypes", int.class).invoke(p, 0); } catch (Throwable ignored) { } return p; }
    private void show() {
        try {
            shown = true; lost = false; cover = new Veil(this); windows.addView(cover, over(-1, -1, true)); grab = new Chip(GRAB, 44, 120); flip = new Chip(FLIP, 52, 52); chips.clear(); for (Chip c : new Chip[]{grab, flip, new Chip(BACK0, 170, 60), new Chip(BACK1, 170, 60)}) { chips.add(c); c.spot(); windows.addView(c, c.lay); }
            tries = 0; main.removeCallbacks(stays); main.postDelayed(stays, 3200);
        } catch (Throwable t) { shown = false; hide(); if (tries++ < 12) main.postDelayed(() -> { if (open && !shown) { show(); chips(true); kick(); } }, 250); else Health.problem(AutoPairs.HEALTH, "Divider", "The divider between two apps in your car doesn't show: " + t); }
    }
    private int tries;

    private boolean lost, twice; private final Runnable stays = this::stays; private void stays() {
        main.removeCallbacks(stays); if (!open || !shown || grab == null) return; if (dragging || settle || veil.to > 0) { main.postDelayed(stays, 1500); return; } boolean there = grab.isAttachedToWindow() && grab.getWindowVisibility() == View.VISIBLE && grab.in.v > .9f;
        if (there) { Health.solved(AutoPairs.HEALTH, "Line"); lost = twice = false; } else if (!twice) { twice = true; main.postDelayed(stays, 1300); return; } else { Health.problem(AutoPairs.HEALTH, "Line", "The line between two apps in your car went away"); if (lost) return; hide(); show(); lost = true; twice = false; chips(true); kick(); }
    }
    private void hide() { running = false; dragging = false; held = carried = false; main.removeCallbacks(let); main.removeCallbacks(stays); for (Chip c : chips) try { windows.removeViewImmediate(c); } catch (Throwable ignored) { } chips.clear(); if (cover != null) try { windows.removeViewImmediate(cover); } catch (Throwable ignored) { } cover = null; shown = false; }

    private void chips(boolean move) { boolean quiet = veil.to == 0 && !dragging; for (Chip c : chips) { c.in.to = c.kind == GRAB ? quiet ? 1 : 0 : c.kind == FLIP ? quiet && !held ? 1 : 0 : halves[c.kind - BACK0].gone && quiet ? 1 : 0; if (move) c.place(); c.touch(c.in.to == 1); } kick(); }

    private static final int GRAB = 0, FLIP = 1, BACK0 = 2, BACK1 = 3;

    private final class Chip extends View {
        final int kind, w, h; final CarStudio.Go in = new CarStudio.Go(0, 260, 24), press = new CarStudio.Go(0, 700, 46); WindowManager.LayoutParams lay; boolean taps; @Override protected void onWindowVisibilityChanged(int v) { super.onWindowVisibilityChanged(v); if (kind == GRAB && open && shown) { main.removeCallbacks(stays); main.postDelayed(stays, 900); } } private float dx, dy; private final RectF r = new RectF(); private final Path path = new Path();
        Chip(int kind, int w, int h) { super(CarSplit.this); this.kind = kind; boolean flat = kind == GRAB && !wide; this.w = Math.round((flat ? h : w) * d); this.h = Math.round((flat ? w : h) * d); lay = over(this.w, this.h, true); touch(false); }
        void touch(boolean on) { int f = on ? lay.flags & ~WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE : lay.flags | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE; if (f == lay.flags) return; lay.flags = f; update(); }
        int told = -1; void update() { if (getParent() != null) try { windows.updateViewLayout(this, lay); told = lay.flags; } catch (Throwable ignored) { } }
        void spot() {
            float m = middle(), x, y, e = 8 * d; RectF a = side(0, at.v), b = side(1, at.v);
            if (kind == GRAB) { x = wide ? m - w / 2f : area.exactCenterX() - w / 2f; y = wide ? area.exactCenterY() - h / 2f : m - h / 2f; } else if (kind == FLIP) { x = wide ? m - w / 2f : area.left + area.width() * .68f - w / 2f; y = wide ? area.top + e : m - h / 2f; }
            else { RectF at = kind == BACK0 ? a : b; x = at.centerX() - w / 2f; y = at.centerY() + 30 * d; }
            lay.x = Math.round(x); lay.y = Math.round(y);
        }
        void place() { int x = lay.x, y = lay.y; spot(); if (x != lay.x || y != lay.y) update(); }
        boolean step(float dt) { return in.step(dt, .004f) | press.step(dt, .004f); }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (kind == GRAB) { drag(e); return true; } int a = e.getActionMasked(); if (a == MotionEvent.ACTION_DOWN) { taps = true; dx = e.getRawX(); dy = e.getRawY(); press.to = 1; kick(); } else if (a == MotionEvent.ACTION_MOVE) { if (Math.hypot(e.getRawX() - dx, e.getRawY() - dy) > 24 * d) { taps = false; press.to = 0; } }
            else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { press.to = 0; kick(); if (taps && a == MotionEvent.ACTION_UP) { if (kind == FLIP) CarSplit.this.flip(); else again(kind - BACK0); } } return true;
        }
        @Override protected void onDraw(Canvas c) { float q = in.in(); if (q > .004f) button(c, getWidth() / 2f, getHeight() / 2f, q, in.v); }
        void button(Canvas c, float x, float y, float q, float v) {
            float k = (.6f + .4f * v) * (1 - .08f * press.v) * (kind == FLIP ? .85f : 1); c.save(); c.scale(k, k, x, y); int a = Math.round(255 * Math.min(1, q * 1.4f));
            if (kind == GRAB) { float s = (46 + 12 * press.v) * d / 2, t = (5 + 1.5f * press.v) * d / 2; if (wide) r.set(x - t, y - s, x + t, y + s); else r.set(x - s, y - t, x + s, y + t); fill.setShader(null); fill.setShadowLayer(4 * d, 0, 1 * d, 0x66000000); fill.setColor(0xFFF2F4F8); fill.setAlpha(a); c.drawRoundRect(r, t, t, fill); fill.clearShadowLayer(); c.restore(); return; }
            float hh = kind == FLIP ? 20 * d : 21 * d; if (kind == FLIP) r.set(x - hh, y - hh, x + hh, y + hh); else r.set(x - w / 2f + 5 * d, y - hh, x + w / 2f - 5 * d, y + hh); fill.setShader(null); fill.setShadowLayer(6 * d, 0, 2 * d, 0x59000000); fill.setColor(0xF0282B32); fill.setAlpha(a * 0xF0 / 255); c.drawRoundRect(r, hh, hh, fill); fill.clearShadowLayer();
            line.setColor(0xFFFFFFFF); line.setAlpha(a); line.setStrokeWidth(2.2f * d); path.rewind();
            if (kind == FLIP) { c.save(); if (!wide) c.rotate(90, x, y); float s = 9 * d, o = 4.2f * d, p = 4 * d; path.moveTo(x - s, y - o); path.lineTo(x + s, y - o); path.moveTo(x + s - p, y - o - p); path.lineTo(x + s, y - o); path.lineTo(x + s - p, y - o + p); path.moveTo(x + s, y + o); path.lineTo(x - s, y + o); path.moveTo(x - s + p, y + o - p); path.lineTo(x - s, y + o); path.lineTo(x - s + p, y + o + p); c.drawPath(path, line); c.restore(); c.restore(); return; }
            String text = String.valueOf(I18n.cs("Open again")); ink.setTextSize(15.5f * d); ink.setColor(0xFFFFFFFF); ink.setAlpha(a); float tw = ink.measureText(text), g = 24 * d, l = x - (tw + g) / 2, u = d; float ix = l + 7 * u;
            r.set(ix - 6 * u, y - 6 * u, ix + 6 * u, y + 6 * u); path.addArc(r, -50, 290); path.moveTo(ix + 1 * u, y - 7.6f * u); path.lineTo(ix + 4.4f * u, y - 4.8f * u); path.lineTo(ix + 1.2f * u, y - 1.8f * u);
            c.drawPath(path, line); c.drawText(text, l + g, y + 5.5f * u, ink); c.restore();
        }
    }

    private void half(Canvas c, Half h, float alpha, boolean words, float lift) {
        float l = h.l.v, t = h.t.v, r = h.r.v, b = h.b.v; if (r - l < 2 || b - t < 2) return; int a = Math.round(255 * alpha); box.set(l, t, r, b); fill.setShader(new LinearGradient(l, t, r, b, shade(h.tint, .40f), shade(h.tint, .17f), Shader.TileMode.CLAMP)); fill.setColor(0xFFFFFFFF); fill.setAlpha(a); c.drawRoundRect(box, 14 * d, 14 * d, fill); fill.setShader(null);
        line.setColor(0x24FFFFFF); line.setAlpha(a * 0x24 / 255); line.setStrokeWidth(1.2f * d); box.inset(.6f * d, .6f * d); c.drawRoundRect(box, 13.4f * d, 13.4f * d, line); float x = (l + r) / 2, y = (t + b) / 2 - (words ? 26 * d : 0), s = 68 * d * (1 + .1f * lift);
        if (h.icon != null) { fill.setAlpha(a); box.set(x - s / 2, y - s / 2, x + s / 2, y + s / 2); c.drawBitmap(h.icon, null, box, fill); }
    }
    private final RectF box = new RectF();
    private static int shade(int c, float k) { return 0xFF000000 | Math.round((c >> 16 & 255) * k + 14 * (1 - k)) << 16 | Math.round((c >> 8 & 255) * k + 15 * (1 - k)) << 8 | Math.round((c & 255) * k + 19 * (1 - k)); }

    private final class Stage extends View { Stage(Context c) { super(c); } @Override protected void onSizeChanged(int w, int h, int ow, int oh) { CarSplit.this.measure(); } @Override protected void onDraw(Canvas c) { c.drawColor(0xFF000000); if (area.isEmpty()) return; for (Half h : halves) half(c, h, 1, h.gone, 0); } }

    private final class Veil extends View {
        boolean drawn; Veil(Context c) { super(c); }
        @Override public boolean onTouchEvent(MotionEvent e) { return true; }
        @Override protected void onDraw(Canvas c) {
            float v = veil.in(); if (v <= .003f || area.isEmpty()) return; if (!drawn) { drawn = true; postOnAnimation(() -> postOnAnimation(begin)); } if (v > .5f) { fill.setShader(null); fill.setColor(0xFF000000); fill.setAlpha(Math.round(255 * Math.min(1, (v - .5f) * 2))); c.drawRect(area.left - 6 * d, area.top - 6 * d, area.right + 6 * d, area.bottom + 6 * d, fill); } for (int i = 1; i >= 0; i--) half(c, halves[i], v, halves[i].gone, dragging ? 1 : 0);
            if (dragging || grab != null && grab.in.v < .5f && v > .3f && !flipping) { float m = middle(), s = 29 * d, t = 3.2f * d; if (wide) box.set(m - t, area.exactCenterY() - s, m + t, area.exactCenterY() + s); else box.set(area.exactCenterX() - s, m - t, area.exactCenterX() + s, m + t); fill.setColor(0xFFFFFFFF); fill.setAlpha(Math.round(255 * v)); c.drawRoundRect(box, t, t, fill); }
            if (!carried || flip == null) return; if (!handed) { handed = true; postOnAnimation(CarSplit.this::hand); } float m = carry.v, x = wide ? m : flip.lay.x + flip.w / 2f, y = wide ? area.top + 8 * d + flip.h / 2f : m;
            flip.button(c, x, y, 1, 1);
        }
    }
}
