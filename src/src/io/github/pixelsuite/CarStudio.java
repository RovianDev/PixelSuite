package io.github.pixelsuite;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.Choreographer;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewTreeObserver;
import android.widget.OverScroller;
import android.widget.ScrollView;

import java.text.Collator;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Calendar;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

final class CarStudio extends View implements Choreographer.FrameCallback {
    interface Values { boolean on(String key); }
    interface Page { void ask(String title, String text, java.util.function.Consumer<String> done); void choose(String key); void open(String page); boolean allowed(String key); void locked(); void run(Runnable job); void say(String text);   default void searching(boolean on) { } }

    private static final float ROW = 87, ICON = 54, SLOT = 68, SMALL = 27;
    static final int PERSON = -9, DUO = -8, USUAL = 0, BAR = 1, SPLIT = 2, CARD = 3, BOARD = 4; private static final int CAR = 0, MINE = 1, ALL = 2, STRIP = 3, PEOPLE = 4, DOCK = 5, PLACES = 6;
    private static final String PHONE = "phone", SNACKS = "car.gamesnacks", CALLS = "car.phone", SELF = "io.github.roviandev.pixelsuite"; static final String PINS = "auto_pins", PAIRS = "auto_split", CARDS = "auto_card", BOARD_PAGE = "auto_keys";

    private float W = 640, H = 360, RAIL = 48, FOOT = 0, PANEL = 526, TRAY = 122, lx; private int cols = 5; private boolean low; private final Go form = new Go(16 / 9f, 110, 19);
    private void shape(float a) {
        a = Math.max(.45f, Math.min(4, a)); W = (float) (640 * Math.sqrt(a * 9 / 16)); H = W / a; if (W < 330) { W = 330; H = W / a; } RAIL = low ? 0 : 48; FOOT = low ? 48 : 0; PANEL = a > 1.3f ? W - 114 : W; cols = Math.max(3, (int) ((PANEL - RAIL - 14) / 93 + .45f));
    }

    static final class Go {
        float v, to, s; private final float k, c;
        Go(float v) { this(v, 250, 25); }
        Go(float v, float k, float c) { this.v = to = v; this.k = k; this.c = c; }
        void snap(float x) { v = to = x; s = 0; }
        boolean step(float dt, float near) {
            if (v == to && s == 0) return false; float h = dt / 4;
            for (int i = 0; i < 4; i++) { s += ((to - v) * k - s * c) * h; v += s * h; }
            if (Math.abs(to - v) < near && Math.abs(s) < near * 20) snap(to); return true;
        }
        float in() { return Math.max(0, Math.min(1, v)); }
    }
    static final class App {
        final String key, name; final int kind; final boolean guides; int upright = -1; long photo; Bitmap pic; int tint = 0xFF5B7CFA; boolean asked; long since; Bitmap plain; boolean plainAsked; String cut, small; String[] pair;
        App(String key, String name, int kind, boolean guides) { this.key = key; this.name = name; this.kind = kind; this.guides = guides; }
    }

    private static final class Spot { final App app; final Go x = new Go(0, 210, 25), y = new Go(0, 210, 25), in = new Go(0), press = new Go(0, 800, 48); boolean gap, placed; float wait; Spot(App a) { app = a; } }
    private static final class Flight { App app; Spot spot; int place; float x, y, size; final Go p = new Go(0, 150, 21); }

    private static final java.util.concurrent.ExecutorService LOADER = new java.util.concurrent.ThreadPoolExecutor(0, 1, 5, java.util.concurrent.TimeUnit.SECONDS, new java.util.concurrent.LinkedBlockingQueue<Runnable>());
    private static volatile ArrayList<App> sPhone, sCar, sPeople; private static String sShape; private static java.lang.ref.WeakReference<CarStudio> sShown;   private static int sOn; private static float sRoad;

    private final Values values; private final Page page; private final int text, soft, accent, bg, card; private final boolean dark; private final float d; private float b, k, top, strip;
    private final Go power, look, tabs, drive = new Go(0), list = new Go(0), slide = new Go(MINE, 230, 27), open = new Go(0, 190, 23), turn = new Go(0, 170, 23), lift = new Go(0, 420, 32), note = new Go(0), hint = new Go(1, 260, 30), over = new Go(0), grabUp = new Go(0, 420, 32), crown = new Go(0, 210, 22), lay = new Go(1, 150, 21), keys = new Go(0, 230, 25), size = new Go(.45f, 260, 28), waves = new Go(0, 9, 6), reels = new Go(1, 130, 21); private final Go[] seat = {new Go(0, 230, 25), new Go(1, 230, 25), new Go(2, 230, 25)};
    private final Go[] all; private final ArrayList<ArrayList<Spot>> spots = new ArrayList<ArrayList<Spot>>(); private final ArrayList<Flight> flights = new ArrayList<Flight>();
    private Set<String> mine = new TreeSet<String>(), hidden = new TreeSet<String>(), wide = new TreeSet<String>(); private final ArrayList<Integer> row = new ArrayList<Integer>(java.util.Arrays.asList(CAR, MINE, ALL)); private List<String> pins = new ArrayList<String>(); private boolean own; private final java.util.HashMap<Integer, List<String>> orders = new java.util.HashMap<Integer, List<String>>(); private final java.util.HashMap<Integer, List<App>> lists = new java.util.HashMap<Integer, List<App>>(); private List<String> before; private int slotAt = -1, grab = -1; private float gx; private final HashSet<String> told = new HashSet<String>(); private final java.util.HashMap<String, Boolean> known = new java.util.HashMap<String, Boolean>();
    private int tab = MINE, stripFor = -1; private App shown; private float ox, oy; private final float[] scroll = new float[PLACES]; private float road; private String noteText = "", hintText = "", hintWas = "";
    private final OverScroller fling; private int flinging = -1; private boolean running, dirty = true, attached, started; private long last; private float noteLeft; private float stuck, clear;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); private final TextPaint ink = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final RectF r = new RectF(); private final Path path = new Path(), clip = new Path(); private final Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL), plain = Typeface.create("sans-serif", Typeface.NORMAL);
    private Bitmap wall; private boolean wallAsked; private final Handler main = new Handler(Looper.getMainLooper());

      private final Go wid = new Go(1, 74, 15); private boolean roads; private int rolled, stood; private final java.util.HashMap<String, Flow> flows = new java.util.HashMap<String, Flow>();

    private static final class Flow { int now, was; final Go p = new Go(1, 150, 23); void set(int n) { if (now == 0) { now = was = n; return; } if (n == now) return; was = now; now = n; p.snap(0); p.to = 1; } }
    private Flow flow(String key) { Flow x = flows.get(key); if (x == null) flows.put(key, x = new Flow()); return x; }
    private final Go backAt = new Go(0, 170, 21), stays = new Go(1, 200, 25);
    private final int scene; private final boolean pinning;

    private AutoPairs.Pair duo = new AutoPairs.Pair(); private int side0 = -1; private boolean cutting, turnedRound; private float cutFrom; private final Go cut = new Go(.5f, 260, 30), swap = new Go(0, 170, 24), melt = new Go(0, 165, 18), card2 = new Go(1, 190, 25); private final Go[] came = {new Go(1, 200, 21), new Go(1, 200, 21)}; private static volatile ArrayList<App> sDuos = new ArrayList<App>(); private Spot join, near; private long nearSince;

    private String cardNow = "", cardWas = "";

    private final CarBoard carBoard;
    private String previewTyped = "";
    private boolean boardTouched;
    private Runnable boardLongPress, boardRepeat;
    CarStudio(Context c, int scene, Values values, Page page, int text, int soft, int accent, int bg, int card, boolean dark) {
        super(c); this.scene = scene; pinning = scene != USUAL; still = !AppMotion.enabled(c); if (pinning) TRAY = 0; this.values = values; this.page = page; this.text = text; this.soft = soft; this.accent = accent; this.bg = bg; this.card = card; this.dark = dark; d = getResources().getDisplayMetrics().density;
        carBoard = new CarBoard(new CarBoard.Host() {
            @Override public void onCommit(String s) {
                if (s == null || s.isEmpty()) return;
                if (s.length() == 1 && !previewTyped.isEmpty()) {
                    char prev = previewTyped.charAt(previewTyped.length() - 1);
                    String[] composed = CarBoardLangs.composeHangul(prev, s.charAt(0));
                    if (composed != null) { previewTyped = previewTyped.substring(0, previewTyped.length() - 1) + composed[1]; kick(); return; }
                }
                if (previewTyped.length() < 48) previewTyped += s;
                kick();
            }
            @Override public void onDelete() {
                if (!previewTyped.isEmpty()) {
                    int cp = previewTyped.codePointBefore(previewTyped.length());
                    previewTyped = previewTyped.substring(0, previewTyped.length() - Character.charCount(cp));
                    kick();
                }
            }
            @Override public void onCursorMove(int delta) { kick(); }
            @Override public void onAction(int actionId) {
                if (!previewTyped.isEmpty()) { say(previewTyped); previewTyped = ""; }
                else say("Type on the keys to test");
                kick();
            }
            @Override public void onDismiss() {
                if (CarStudio.this.scene != BOARD) keys.to = 0;
                kick();
            }
            @Override public void onGeometryChanged(CarBoardConfig next, boolean finished) {
                CarKeys.moved(next);
                if (finished) saveBoard(next);
            }
            @Override public void onLangChanged(int index) {
                CarKeys.moved(carBoard.cfg);
                saveBoard(carBoard.cfg);
            }
            @Override public void onBoundsChanged(android.graphics.Rect boardPx) { }
            @Override public void onHaptic(boolean strong) {
                performHapticFeedback(strong ? HapticFeedbackConstants.LONG_PRESS : HapticFeedbackConstants.CLOCK_TICK);
            }
            @Override public void requestFrame() { kick(); }
            @Override public void scheduleLongPress(Runnable r, long delayMs) { cancelLongPress(); boardLongPress = r; main.postDelayed(r, delayMs); }
            @Override public void cancelLongPress() { if (boardLongPress != null) { main.removeCallbacks(boardLongPress); boardLongPress = null; } }
            @Override public void scheduleRepeat(Runnable r, long delayMs) { cancelRepeat(); boardRepeat = r; main.postDelayed(r, delayMs); }
            @Override public void cancelRepeat() { if (boardRepeat != null) { main.removeCallbacks(boardRepeat); boardRepeat = null; } }
        });
        carBoard.previewMode = true;
        power = new Go(1); look = new Go(on(AutoLook.KEY) ? 1 : 0, 150, 22); tabs = new Go(on(AutoAny.KEY) ? 1 : 0);
        wid.snap(list.to == 1 ? 0 : 1); all = new Go[]{wid, backAt, stays, way, cut, swap, came[0], came[1], card2, melt, power, look, tabs, drive, list, slide, open, turn, lift, note, hint, over, grabUp, crown, lay, keys, size, waves, reels, seat[0], seat[1], seat[2]};
        String kept = sShape != null ? sShape : c.getSharedPreferences("car_studio", Context.MODE_PRIVATE).getString("shape", null); if (kept != null) fit(kept, false); shape(form.v); size.snap(AutoKeys.saved(c) / 100f);
        for (String key : new String[]{AutoLook.KEY, AutoAny.KEY, AutoAny.PHONE, AutoHotspot.KEY, TubeShorts.KEY, AutoBackKey.KEY, AutoStay.KEY}) known.put(key, on(key)); backAt.snap(on(AutoBackKey.KEY) ? 1 : 0); reels.snap(on(TubeShorts.KEY) ? 0 : 1); for (int i = 0; i < PLACES; i++) spots.add(new ArrayList<Spot>());
        fling = new OverScroller(c); line.setStyle(Paint.Style.STROKE); line.setStrokeCap(Paint.Cap.ROUND); line.setStrokeJoin(Paint.Join.ROUND);
        setContentDescription(I18n.cs("Your car's screen. Every option below shows on it.")); setClickable(true); read(); for (Go g : seat) g.snap(g.to); tab = tabs.to == 0 ? CAR : row.get(0); slide.snap(row.indexOf(tab)); crown.snap(seat[row.get(0)].v); setTranslationZ(1);
    }
    private void saveBoard(final CarBoardConfig next) {
        if (next == null) return;
        if (!page.allowed(AutoKeys.SIZE)) { page.locked(); read(); kick(); return; }
        final String cmd = next.rootCommand();
        saving++;
        page.run(() -> { final boolean ok = Root.run(cmd) != null; main.postDelayed(() -> { saving--; if (!ok) { read(); kick(); page.say("Couldn't save. Check root access and try again."); } }, 60); });
    }

    static void liveBoard(CarBoardConfig next) {
        CarStudio s = sShown == null ? null : sShown.get();
        if (s == null || next == null) return;
        s.carBoard.sync(s.getContext(), next, CarBoardLangs.loadGboardLanguages(s.getContext()));
        if (s.scene == BOARD && !s.carBoard.isOpen()) s.carBoard.open(AppMotion.enabled(s.getContext()));
        s.kick();
    }
    private boolean on(String key) { try { return values.on(key); } catch (Throwable t) { return false; } }

    private static Set<String> names(Context c, String key) {
        TreeSet<String> out = new TreeSet<String>(); String v = null; try { v = Settings.Secure.getString(c.getContentResolver(), key); } catch (Throwable ignored) { }
        if (v != null) for (String a : v.split(",")) if (!a.trim().isEmpty() && !"null".equals(a)) out.add(a.trim()); return out;
    }
    private void read() {
        Context c = getContext(); Set<String> was = wide; mine = names(c, AutoAny.MINE); hidden = names(c, AutoAny.HIDE); wide = names(c, AutoWide.KEY); pins = AutoPins.list(c); own = pins != null; if (pins == null) pins = new ArrayList<String>(); orders.put(CAR, AutoOrder.read(c, AutoOrder.CAR)); orders.put(MINE, AutoOrder.read(c, AutoOrder.MINE)); orders.put(PEOPLE, AutoOrder.read(c, AutoOrder.PEOPLE));
        row.clear(); for (String t : AutoOrder.tabs(AutoOrder.read(c, AutoOrder.TABS))) row.add(java.util.Arrays.asList(AutoOrder.USUAL).indexOf(t)); seats(); if (mode != KEYS && !carBoard.isDragging()) { size.to = AutoKeys.saved(c) / 100f; boardHeight = AutoKeys.savedHeight(c) / 100f; carBoard.sync(c, CarBoardConfig.read(c), CarBoardLangs.loadGboardLanguages(c)); } duos(AutoPairs.read(c)); String card = null; try { card = Settings.Secure.getString(c.getContentResolver(), AutoCard.KEY); } catch (Throwable ignored) { } card(AutoCard.mode(card).isEmpty() ? "" : card); dirty = true; if (!was.equals(wide) && attached) turned(was);
    }

    private void seats() { for (int i = 0; i < 3; i++) seat[i].to = row.indexOf(i); crown.to = 0; if (tab >= 0 && tab < 3) { float off = slide.v - slide.to; slide.to = row.indexOf(tab); if (mode != SWIPE) slide.v = slide.to + off; } }

    private void fit(String shape, boolean move) {
        try { String[] p = shape.split(","); boolean was = low; low = p[2].equals("1"); form.to = Float.parseFloat(p[0]) / Float.parseFloat(p[1]); if (!move) form.snap(form.to); else if (was != low) { shape(form.v); requestLayout(); } sShape = shape; } catch (Throwable t) { Health.problem("CarStudio", "Shape", "The preview doesn't have your car's shape: " + t); }
    }
    private void measureCar() {
        final Context c = getContext().getApplicationContext(); LOADER.execute(() -> { final String now = AutoPicture.known(); if (now == null) return; Health.solved("CarStudio", "Shape"); main.post(() -> { if (now.equals(sShape)) return; c.getSharedPreferences("car_studio", Context.MODE_PRIVATE).edit().putString("shape", now).apply(); fit(now, true); String[] p = now.split(","); page.say(I18n.cs("Your car's screen") + ": " + p[0] + " \u00d7 " + p[1]); kick(); }); });
    }
    private final ContentObserver saved = new ContentObserver(new Handler(Looper.getMainLooper())) { @Override public void onChange(boolean self) { if (saving == 0) { read(); kick(); } } };

    private void load() {
        if (sPhone != null && sCar != null) { dirty = true; kick(); }
        final Context c = getContext().getApplicationContext();
        LOADER.execute(() -> {
            try {
                PackageManager pm = c.getPackageManager(); final Collator by = Collator.getInstance(); final ArrayList<App> phone = new ArrayList<App>(), car = new ArrayList<App>();
                for (ApplicationInfo a : AutoAny.choices(c, AutoAny.MINE, pm)) if (!a.packageName.equals("io.github.roviandev.pixelsuite")) phone.add(app(c, pm, a));
                for (ApplicationInfo a : AutoAny.choices(c, AutoAny.HIDE, pm)) car.add(app(c, pm, a));
                Collections.sort(phone, (x, y) -> by.compare(x.name, y.name)); Collections.sort(car, (x, y) -> { int i = rank(x) - rank(y); return i != 0 ? i : by.compare(x.name, y.name); });
                main.post(() -> { sPhone = keep(sPhone, phone); sCar = keep(sCar, car); dirty = true; kick(); CarPins.ready(); CarPairs.ready(); CarCards.ready(); }); if (phone.isEmpty() || car.isEmpty()) Health.problem("CarStudio", "Apps", "The car screen on the Android Auto page has no apps"); else Health.solved("CarStudio", "Apps"); main.postDelayed(() -> Runtime.getRuntime().gc(), 1500);
            } catch (Throwable t) { Health.problem("CarStudio", "Apps", String.valueOf(t)); }
        });
    }
    private static int rank(App a) { return a.key.equals("car.exit") ? 0 : a.key.equals("car.customize") ? 2 : 1; }
    private static App app(Context c, PackageManager pm, ApplicationInfo a) { String n; try { n = String.valueOf(a.loadLabel(pm)); } catch (Throwable t) { n = a.packageName; } return new App(a.packageName, n, a.category, AutoAny.guides(c, a.packageName)); }

    private static ArrayList<App> keep(ArrayList<App> was, ArrayList<App> now) { if (was == null) return now; ArrayList<App> out = new ArrayList<App>(); for (App n : now) { App use = n; for (App w : was) if (w.key.equals(n.key) && w.name.equals(n.name)) { use = w; break; } out.add(use); } return out; }
    private static final App MIRROR = new App(PHONE, "My phone", 0, false), ADD = new App("add", "Add", 0, false);

    static boolean upright() { CarStudio s = sShown == null ? null : sShown.get(); return s != null && !s.sideways(); }

    static int foot() { CarStudio s = sShown == null ? null : sShown.get(); if (s == null) return 0; int[] at = new int[2]; s.getLocationOnScreen(at); return Math.round(at[1] + s.strip - 10 * s.d); }
    static ArrayList<App> phoneApps() { return sPhone; } static ArrayList<App> carApps() { return sCar; }
    static void forget() { AutoPairs.forget(); ArrayList<App> a = sPhone, c = sCar; sPeople = null; if (a != null) for (App x : a) { x.pic = x.plain = null; x.asked = x.plainAsked = false; } if (c != null) for (App x : c) { x.pic = null; x.asked = false; } }

    private void picture(final App a) { picture(getContext(), a, Math.round(46 * d), main, this::kick); }
    static void picture(Context at, final App a, final int n, final Handler main, final Runnable kick) {
        if (a.asked || a == ADD) return; a.asked = true; final Context c = at.getApplicationContext();
        LOADER.execute(() -> {
            try {
                if (a.kind == DUO) { final String[] two = a.pair; final Bitmap b = AutoPairs.icon(c.getPackageManager(), two[0], two[1], n); main.post(() -> { a.pic = b; a.tint = 0xFF3A3D46; a.since = android.os.SystemClock.uptimeMillis(); kick.run(); }); return; }
                if (a.kind == PERSON) { final Bitmap face = CarPeople.face(c, a.photo, a.name, n); main.post(() -> { a.pic = face; a.since = android.os.SystemClock.uptimeMillis(); kick.run(); }); return; } PackageManager pm = c.getPackageManager(); Drawable i = a == MIRROR ? c.getDrawable(c.getResources().getIdentifier("ic_car_phone", "mipmap", c.getPackageName())) : AutoAny.own(a.key) ? AutoAny.icon(a.key, pm) : pm.getApplicationIcon(a.key);
                if (i == null) return; final Bitmap b = round(i.mutate(), n); final int tint = color(b); main.post(() -> { a.pic = b; a.tint = tint; a.since = android.os.SystemClock.uptimeMillis(); kick.run(); });
            } catch (Throwable t) { Health.caught(t); }
        });
    }

    private void plain(final App a) {
        if (a.plainAsked) return; a.plainAsked = true; final Context c = getContext().getApplicationContext(); final int n = Math.round(28 * k * 1.1f);
        LOADER.execute(() -> { try { Drawable i = c.getPackageManager().getApplicationIcon(a.key).mutate(); final Bitmap b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888); i.setBounds(0, 0, n, n); i.draw(new Canvas(b)); main.post(() -> { a.plain = b; kick(); }); } catch (Throwable t) { Health.caught(t); } });
    }

    private static Bitmap round(Drawable i, int n) {
        Bitmap square = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(square);
        if (i instanceof AdaptiveIconDrawable && ((AdaptiveIconDrawable) i).getBackground() != null) { int more = Math.round(n * (108 / 72f - 1) / 2); for (Drawable one : new Drawable[]{((AdaptiveIconDrawable) i).getBackground(), ((AdaptiveIconDrawable) i).getForeground()}) if (one != null) { one.setBounds(-more, -more, n + more, n + more); one.draw(c); } }
        else { i.setBounds(0, 0, n, n); i.draw(c); int empty = 0; int[][] at = {{n / 7, n / 7}, {n - n / 7, n / 7}, {n / 7, n - n / 7}, {n - n / 7, n - n / 7}, {n / 2, n / 30}, {n / 30, n / 2}}; for (int[] p : at) if (Color.alpha(square.getPixel(p[0], p[1])) < 128) empty++;
            if (empty > 1) { square.eraseColor(0xFFFFFFFF); int in = Math.round(n * (empty < 5 ? .1f : .2f)); i.setBounds(in, in, n - in, n - in); i.draw(c); } }
        Bitmap out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); p.setShader(new BitmapShader(square, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)); new Canvas(out).drawCircle(n / 2f, n / 2f, n / 2f - .5f, p); return out;
    }
    private static int color(Bitmap b) {
        float[] hsv = new float[3]; float best = -1; int out = 0xFF5B7CFA, n = b.getWidth();
        for (int y = n / 8; y < n; y += n / 9) for (int x = n / 8; x < n; x += n / 9) { int p = b.getPixel(x, y); if (Color.alpha(p) < 200) continue; Color.colorToHSV(p, hsv); float s = hsv[1] * hsv[2]; if (s > best) { best = s; out = p | 0xFF000000; } }
        return best < .15f ? 0xFF6B7280 : out;
    }

    private void sync() {
        dirty = false; if (sPhone == null || sCar == null) return;
        boolean any = tabs.to == 1; ArrayList<App> car = new ArrayList<App>(), my = new ArrayList<App>(), out = new ArrayList<App>();
        for (App a : sCar) { boolean here = a == held ? to != STRIP : !hidden.contains(a.key); if (!here) continue; if (any && a.key.equals(SNACKS)) my.add(a); else car.add(a); }
        for (App a : sPhone) if (a == held && from != ALL ? to == MINE : mine.contains(a.key)) my.add(a);
        if (any && on(AutoAny.PHONE)) my.add(MIRROR); if (any) my.addAll(sDuos);
        final Collator by = Collator.getInstance(); Collections.sort(my, (x, y) -> by.compare(x.name, y.name)); if (any) { order(CAR, car); order(MINE, my); } lists.put(CAR, new ArrayList<App>(car)); lists.put(MINE, new ArrayList<App>(my)); my.add(ADD);
        if (tab == CAR || !any) { for (App a : sCar) if (a == held ? to == STRIP : hidden.contains(a.key)) out.add(a); }
        else if (tab == MINE) { for (App a : sPhone) if (a == held && from != ALL ? to == STRIP : !mine.contains(a.key)) out.add(a); }
        else for (App a : sPhone) if (mine.contains(a.key) || a == held && to == STRIP) out.add(a);
        if (stripFor != tab) { stripFor = tab; for (Spot s : spots.get(STRIP)) s.in.to = 0; scroll[STRIP] = 0; if (flinging == STRIP) flinging = -1; }
        ArrayList<App> people = sPeople == null ? new ArrayList<App>() : new ArrayList<App>(sPeople); order(PEOPLE, people); lists.put(PEOPLE, new ArrayList<App>(people));
        arrange(CAR, car); arrange(MINE, any ? my : new ArrayList<App>()); arrange(ALL, any ? sPhone : new ArrayList<App>()); arrange(STRIP, pinning ? new ArrayList<App>() : out); arrange(PEOPLE, people); arrange(DOCK, dock());
        for (int i = 0; i < PLACES; i++) scroll[i] = Math.max(0, Math.min(most(i), scroll[i]));
    }

    private static String id(App a) { return a == MIRROR ? SELF : a.key; }
    private static ArrayList<String> ids(List<App> l) { ArrayList<String> out = new ArrayList<String>(); if (l != null) for (App a : l) out.add(id(a)); return out; }

    private void order(int place, List<App> l) {
        final List<String> mine = orders.get(place); if (mine != null && !mine.isEmpty()) Collections.sort(l, (x, y) -> { int a = mine.indexOf(id(x)), b = mine.indexOf(id(y)); return Integer.compare(a < 0 ? 9999 : a, b < 0 ? 9999 : b); });
        if (held != null && to == place && slotAt >= 0 && l.remove(held)) l.add(Math.min(slotAt, l.size()), held);
    }
    private float cell(int place) { return (width(place) - 8 - RAIL - 6) / columns(place); }
    private float width(int place) { return place == PEOPLE ? W : right(); }
    private int columns(int place) { return place == PEOPLE && W > 480 ? cols + 1 : cols; }

    private int slot(int place, float u, float v) { List<App> l = lists.get(place); int n = l == null ? 0 : l.size(), at = columns(place), x = Math.max(0, Math.min(at - 1, (int) Math.floor((u - RAIL - 6) / cell(place)))), y = Math.max(0, (int) Math.floor((v - head(place) + scroll[place] + 6) / ROW)); return Math.max(0, Math.min(Math.max(0, n - 1), y * at + x)); }
    private float right() { return look.to == 1 ? PANEL : W; }
    private void arrange(int place, List<App> want) {
        ArrayList<Spot> have = spots.get(place); boolean first = have.isEmpty(); int at0 = columns(place); float cell = cell(place), step = step(want.size()); HashSet<App> now = new HashSet<App>(want);
        java.util.HashMap<App, Spot> at = new java.util.HashMap<App, Spot>(); for (Spot s : have) { at.put(s.app, s); if (!now.contains(s.app)) s.in.to = 0; }
        for (int i = 0; i < want.size(); i++) {
            App a = want.get(i); Spot s = at.get(a); if (s == null) { s = new Spot(a); have.add(s); s.wait = first ? Math.min(i, 20) * .016f : 0; if (goesOn && first && place == DOCK) { s.wait = 0; s.in.snap(1); } }
            s.in.to = 1; s.gap = a == held && from != ALL && to == place || flying(s); float along = i - (want.size() - 1) / 2f;
            if (place == DOCK) { s.x.to = low ? W / 2 + along * step : RAIL / 2; s.y.to = low ? H - FOOT / 2 : dockAt() + along * step; } else { s.x.to = place == STRIP ? 8 + SLOT * (i + .5f) : RAIL + 6 + cell * (i % at0 + .5f); s.y.to = place == STRIP ? 0 : i / at0 * ROW + 33; } if (!s.placed) { s.placed = true; s.x.snap(s.x.to); s.y.snap(s.y.to); }
        }
    }

    private float dockAt() { return H / 2 - 15; }
    private float step(int n) { float room = low ? W - 210 : H - 178; return n < 2 ? 36 : Math.min(36, room / (n - 1)); }
    private boolean flying(Spot s) { for (Flight f : flights) if (f.spot == s) return true; return false; }
    private int count(int place) { int n = 0; for (Spot s : spots.get(place)) if (s.in.to == 1) n++; return n; }
    private float head() { return 22 + 46 * tabs.in(); } private float head(int place) { return place == PEOPLE ? 68 : head(); }
    private float most(int place) { int n = count(place); return Math.max(0, place == STRIP ? n * SLOT + 16 - getWidth() / d : place == DOCK ? 0 : (n + columns(place) - 1) / columns(place) * ROW + 10 - (H - FOOT - head(place))); }

    static void live(String key) { CarStudio s = sShown == null ? null : sShown.get(); if (s != null && (AutoAny.owns(key) || AutoLook.KEY.equals(key))) s.changed(key); }

    static void widgets() { CarStudio s = sShown == null ? null : sShown.get(); if (s == null) { Health.problem("CarStudio", "Widgets to look at", "The car's preview doesn't show the widgets"); return; } s.open.to = 0; s.wid.snap(0); s.list.to = 0; s.dirty = true; s.kick(); Health.solved("CarStudio", "Widgets to look at"); }
    static void livePins(List<String> now) { CarStudio s = sShown == null ? null : sShown.get(); if (s != null) { s.pins = new ArrayList<String>(now); s.own = true; s.dirty = true; s.kick(); } }

    private void turned(Set<String> was) {
        if (tabs.to == 0) return; App show = null; if (open.to == 1 && shown != null && was.contains(shown.key) != wide.contains(shown.key)) { lay.to = wide.contains(shown.key) || upright(shown) == 0 ? 1 : 0; kick(); return; }
        if (sPhone != null) for (App a : sPhone) if (wide.contains(a.key) && !was.contains(a.key) && upright(a) == 1) { show = a; break; } if (show == null) return; final App it = show; list.to = 1; ox = W / 2; oy = H / 2; shown = it; lay.snap(0); open.to = 1; main.postDelayed(() -> { if (shown == it) { lay.to = 1; kick(); } }, 900); kick();
    }

    private int upright(App a) { if (a.kind == DUO) return 0; if (a.upright < 0) try { android.content.pm.ResolveInfo i = getContext().getPackageManager().resolveActivity(getContext().getPackageManager().getLaunchIntentForPackage(a.key), 0); int o = i.activityInfo.screenOrientation; a.upright = o == 1 || o == 7 || o == 9 || o == 12 ? 1 : 0; } catch (Throwable t) { a.upright = 0; } return a.upright; }
    private void changed(String key) {
        boolean now = on(key); Boolean before = known.put(key, now); if (before != null && before == now) return;
        started = true; main.removeCallbacks(intro); main.removeCallbacks(mirror);
        if (AutoLook.KEY.equals(key)) { open.to = 0; list.to = 0; }
        else if (TubeShorts.KEY.equals(key)) { App tube = null; if (sPhone != null) for (App a : sPhone) if (tube(a)) tube = a; if (tube == null || tabs.to == 0) reels.snap(now ? 0 : 1); else { if (open.to == 0 || shown != tube) { reels.snap(now ? 1 : 0); show(tube, W / 2, H / 2); lay.snap(1); list.to = 1; open.to = 1; } final int to = now ? 0 : 1; main.postDelayed(() -> { reels.to = to; kick(); }, 700); } }
        else if (AutoHotspot.KEY.equals(key)) { if (now) { waves.snap(0); waves.to = 1; } say(now ? "The hotspot turns on with your car" : "The hotspot stays as it is"); }
        else if (AutoBackKey.KEY.equals(key)) { final int to = now ? 1 : 0; if (tabs.to == 0) { backAt.snap(to); if (now) say("Turn on Any app in your car first"); } else { if (open.to == 0 || shown == null) { App some = null; if (sPhone != null) for (App a : sPhone) if (a.kind != DUO && (some == null || tube(a))) some = a; if (some != null) { backAt.snap(1 - to); show(some, W / 2, H / 2); lay.snap(1); list.to = 1; open.to = 1; } } main.postDelayed(() -> { backAt.to = to; kick(); }, 650); } }
        else if (AutoStay.KEY.equals(key)) {
            if (tabs.to == 0) { if (now) say("Turn on Any app in your car first"); } else { if (open.to == 0 || shown == null || shown == MIRROR) { App some = null; if (sPhone != null) for (App a : sPhone) if (a.kind != DUO && (some == null || tube(a))) some = a; if (some != null) { show(some, W / 2, H / 2); lay.snap(1); list.to = 1; open.to = 1; } } if (now) stays.snap(0); main.postDelayed(() -> { stays.to = now ? 1 : 0; say(now ? "They stay, in full screen too" : "In full screen they go away"); }, 650); if (!now) main.postDelayed(() -> { stays.to = 1; kick(); }, 3400); }
        }
        else if (AutoAny.KEY.equals(key)) { open.to = 0; list.to = 1; go(now ? MINE : CAR); }
        else if (AutoAny.PHONE.equals(key)) { if (tabs.to == 1) { open.to = 0; list.to = 1; go(MINE); if (now) main.postDelayed(mirror, 1100); } else if (now) say("Turn on Any app in your car first"); }
        dirty = true; kick();
    }
    private final Runnable intro = this::intro, mirror = this::mirror;
    private int asked; private boolean drawn;

    private void intro() { targets(); kick(); if (power.to == 0) { if (++asked < 12) main.postDelayed(intro, 500); return; } started = true; if (open.to == 0 && !pinning) { first(); list.to = 1; kick(); } else if (scene == SPLIT) { list.to = 1; kick(); } }
    private void mirror() { if (on(AutoAny.PHONE) && tabs.to == 1 && list.to == 1) for (Spot s : spots.get(MINE)) if (s.app == MIRROR) { start(s); return; } }
    private void go(int to) { if (tabs.to == 0 && on(AutoAny.KEY)) tabs.to = 1; if (!on(AutoAny.KEY)) to = CAR; int at = row.indexOf(to); if (tab == to && slide.to == at) return; tab = to; slide.to = at; dirty = true; }

    private void first() { int to = tabs.to == 1 ? row.get(0) : CAR; if (tab == to) return; tab = to; slide.snap(row.indexOf(to)); dirty = true; }
    private void saveList(final String key, final List<String> now) { saving++; page.run(() -> { final boolean ok = Root.run(AutoOrder.command(key, now)) != null; main.postDelayed(() -> { saving--; if (ok) Health.solved("CarStudio", "Save"); else { Health.problem("CarStudio", "Save", "What you change on the car screen isn't saved"); read(); kick(); page.say("Couldn't save. Check root access and try again."); } }, 60); }); }
    private void say(String s) { noteText = String.valueOf(I18n.cs(s)); note.to = 1; noteLeft = 2.4f; kick(); }

    private int saving;
    private void save(final String key) {
        final Set<String> now = new TreeSet<String>(AutoAny.MINE.equals(key) ? mine : hidden); saving++;
        page.run(() -> { final boolean ok = Root.run(MiscOptions.listCommand(key, now)) != null; main.postDelayed(() -> { saving--; if (ok) Health.solved("CarStudio", "Save"); else Health.problem("CarStudio", "Save", "What you change on the car screen isn't saved"); if (!ok) { read(); kick(); page.say("Couldn't save. Check root access and try again."); } else if (told.add(key)) page.say(AutoAny.MINE.equals(key) ? "Saved. Your car shows them right away." : "Saved. Your car shows it right away."); }, 60); });
    }

    private boolean change(App a, boolean in) {
        boolean google = AutoAny.own(a.key), my = tab != CAR && !google; String key = my ? AutoAny.MINE : AutoAny.HIDE;
        if (!page.allowed(key)) { page.locked(); return false; }
        if (my ? in : !in) (my ? mine : hidden).add(a.key); else (my ? mine : hidden).remove(a.key);
        dirty = true; save(key); return true;
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow(); if (!attached) { goesOn = sOn > 0; sOn++; } attached = true; road = sRoad; CarFilm.prepare(LOADER); sShown = new java.lang.ref.WeakReference<CarStudio>(this); if (scene == SPLIT) sSplit = sShown; load(); measureCar();
        for (String key : new String[]{AutoAny.MINE, AutoAny.HIDE, AutoWide.KEY, AutoPins.KEY, AutoOrder.TABS, AutoOrder.CAR, AutoOrder.MINE, AutoOrder.PEOPLE, AutoKeys.SIZE, AutoKeys.HEIGHT, AutoKeys.STYLE, SuperDark.KEY, AutoPairs.KEY, AutoCard.KEY}) getContext().getContentResolver().registerContentObserver(Settings.Secure.getUriFor(key), false, saved);
        getViewTreeObserver().addOnScrollChangedListener(stick); board = boardOf(); if (board != null) board.moved.add(place); if (getParent() instanceof android.view.ViewGroup) ((android.view.ViewGroup) getParent()).setClipChildren(false);   if (scene == BOARD) { started = true; main.postDelayed(() -> { if (attached && !carBoard.isOpen()) carBoard.open(AppMotion.enabled(getContext())); }, 80); } else if (!started) main.postDelayed(intro, 1400); kick();
    }
    @Override protected void onDetachedFromWindow() {
        bin.reset(); super.onDetachedFromWindow(); if (attached) sOn--; attached = running = false; if (sShown != null && sShown.get() == this) sShown = null; Choreographer.getInstance().removeFrameCallback(this); getContext().getContentResolver().unregisterContentObserver(saved); getViewTreeObserver().removeOnScrollChangedListener(stick); if (board != null) board.moved.remove(place); board = null; main.removeCallbacksAndMessages(null); boardLongPress = boardRepeat = null; saving = 0; wall = null; wallAsked = false; if (sOn <= 0) { sOn = 0; forget(); }
    }
    @Override protected void onWindowVisibilityChanged(int v) { super.onWindowVisibilityChanged(v); if (v == VISIBLE) { if (attached) sShown = new java.lang.ref.WeakReference<CarStudio>(this); if (attached) { road = sRoad; icons(); } read(); measureCar(); kick(); } else had = pictures() > 3; }

    private boolean had,   goesOn; private static int pictures() { int n = 0; ArrayList<App> l = sPhone; if (l != null) for (App a : l) if (a.pic != null) n++; return n; }
    private void icons() { if (!had) return; had = false; if (pictures() > 3) Health.solved("CarStudio", "Icons stay"); else Health.problem("CarStudio", "Icons stay", "The apps under the car's screen turn gray for a moment when you go back"); }
    private void kick() {
        if (!attached || running || getWindowVisibility() != VISIBLE) { if (attached) invalidate(); return; }
        if (!AppMotion.enabled(getContext())) { targets(); sync(); for (Go g : all) g.snap(g.to); carBoard.bloom.snap(carBoard.bloom.to); carBoard.layerBloom.snap(carBoard.layerBloom.to); carBoard.popupBloom.snap(carBoard.popupBloom.to); carBoard.altBloom.snap(carBoard.altBloom.to); carBoard.dragBloom.snap(carBoard.dragBloom.to); if (form.v != form.to) { form.snap(form.to); shape(form.v); requestLayout(); sync(); } for (ArrayList<Spot> l : spots) for (int i = l.size() - 1; i >= 0; i--) { Spot s = l.get(i); s.x.snap(s.x.to); s.y.snap(s.y.to); s.in.snap(s.in.to); s.gap = false; if (s.in.v == 0) l.remove(i); } flights.clear(); if (open.v == 0) shown = null; invalidate(); if (note.to == 1) main.postDelayed(() -> { note.snap(0); invalidate(); }, 2400); return; }
        running = true; last = 0; Choreographer.getInstance().postFrameCallback(this);
    }
    private void targets() {
        float l = on(AutoLook.KEY) ? 1 : 0, t = on(AutoAny.KEY) ? 1 : 0; if (l != look.to || t != tabs.to) dirty = true; look.to = l; tabs.to = t; crown.to = seat[row.get(0)].to; if (t == 0 && tab != CAR) { tab = CAR; slide.to = row.indexOf(CAR); dirty = true; if (shown != null && !AutoAny.own(shown.key)) open.to = 0; }
        String h = hint(); if (!h.equals(hintText)) { hintWas = hintText; hintText = h; hint.v = hintWas.isEmpty() ? 1 : 0; hint.s = 0; hint.to = 1; }
        over.to = held != null && to != from ? 1 : 0;
    }
    @Override public void doFrame(long now) {
        if (!running) return; float dt = last == 0 ? .008f : Math.min(.04f, (now - last) / 1e9f); last = now; if (held != null && mode == DRAG && wantAt >= 0 && android.os.SystemClock.uptimeMillis() - wantSince >= 170) aim(); targets(); if (held != null && near != null && join == null && android.os.SystemClock.uptimeMillis() - nearSince > 240) { join = near; way.snap(join.x.v > ux(hx) ? -1 : 1); melt.to = 1; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); } if (form.step(dt, .002f)) { shape(form.v); requestLayout(); dirty = true; } edge(dt); if (dirty) sync(); boolean moves = held != null || grab >= 0 || form.v != form.to;
        for (Go g : all) moves |= g.step(dt, .001f);
        moves |= carBoard.step(dt);
        for (int i = 0; i < PLACES; i++) { ArrayList<Spot> l = spots.get(i); for (int j = l.size() - 1; j >= 0; j--) { Spot s = l.get(j); if (s.wait > 0) { s.wait -= dt; moves = true; continue; } moves |= s.x.step(dt, .05f) | s.y.step(dt, .05f) | s.in.step(dt, .004f) | s.press.step(dt, .004f); if (s.in.to == 0 && s.in.v < .02f) l.remove(j); } }
        for (int i = flights.size() - 1; i >= 0; i--) { Flight f = flights.get(i); f.p.step(dt, .004f); moves = true; if (f.p.v > .985f && Math.abs(f.p.s) < 1.2f || f.p.v == 1) { flights.remove(i); if (f.spot != null) { f.spot.gap = false; f.spot.in.snap(1); } dirty = true; } }
        if (flinging >= 0) { if (fling.computeScrollOffset()) { scroll[flinging] = Math.max(0, Math.min(most(flinging), (flinging == STRIP ? fling.getCurrX() : fling.getCurrY()) / 100f)); moves = true; } else flinging = -1; }
        if (note.to == 1) { noteLeft -= dt; moves = true; if (noteLeft <= 0) note.to = 0; }
        if (roads && !still) { road = (road + dt * pace() * .7f) % 5033600f; if (sShown != null && sShown.get() == this) sRoad = road; if (++rolled == 90) Health.solved("CarStudio", "Always moves"); } else if (!still && open.v < .5f && power.to == 1 && ++stood == 240) Health.problem("CarStudio", "Always moves", "The map on the car's preview stands still"); if (roads) stood = 0; wid.to = list.to == 1 ? 0 : 1; for (Flow x : flows.values()) moves |= x.p.step(dt, .002f); if (open.to == 0 && open.v < .003f && shown != null) { shown = null; turn.snap(0); keys.snap(0); }
        for (ArrayList<App> l : new ArrayList[]{sPhone, sCar, sPeople}) if (l != null) for (App a : l) if (a.pic != null && android.os.SystemClock.uptimeMillis() - a.since < 200) { moves = true; break; }
        invalidate(); if (moves || dirty) Choreographer.getInstance().postFrameCallback(this); else if ((filming || roads) && !still && getWindowVisibility() == VISIBLE) Choreographer.getInstance().postFrameCallbackDelayed(this, roads ? 9 : 24); else running = false;
    }

    private void edge(float dt) { if (mode != DRAG || held == null || to != CAR && to != MINE && to != PEOPLE || most(to) <= 0) return; float v = uy(hy), push = v < head(to) + 22 ? v - head(to) - 22 : v > H - FOOT - 30 ? v - H + FOOT + 30 : 0; if (push == 0 || !onScreen(hx, hy)) return; float now = Math.max(0, Math.min(most(to), scroll[to] + Math.max(-40, Math.min(40, push)) * 7 * dt)); if (now != scroll[to]) { scroll[to] = now; aim(); } }

    @Override protected void onMeasure(int w, int h) { int width = MeasureSpec.getSize(w); b = 7 * d; k = Math.min((width - 2 * b) / W, 400 * d / H); lx = (width - W * k) / 2; top = 8 * d; strip = top + H * k + 2 * b + 10 * d; setMeasuredDimension(width, Math.round(strip + (pinning ? -4 : TRAY + 6) * d)); }

    private SmoothScrollView board; private int late, inTime; private final Runnable place = this::place;
    private SmoothScrollView boardOf() { View v = this; while (v.getParent() instanceof View) { v = (View) v.getParent(); if (v instanceof SmoothScrollView) return (SmoothScrollView) v; } return null; }

    private final ViewTreeObserver.OnScrollChangedListener stick = () -> {
        float was = stuck; place(); if (was == stuck || stuck == 0 || was == 0) { if (stuck > 0 && ++inTime == 40) { late = 0; Health.solved("CarStudio", "Stays at the top"); } } else if (++late == 12) Health.problem("CarStudio", "Stays at the top", "The car's preview slips up and down while the page moves");
    };
    private void place() {
        View v = this; int at = 0; while (v.getParent() instanceof View && !(v.getParent() instanceof ScrollView)) { at += v.getTop(); v = (View) v.getParent(); } if (!(v.getParent() instanceof ScrollView)) return; at += v.getTop();
        ScrollView s = (ScrollView) v.getParent(); int[] w = new int[2]; s.getLocationInWindow(w); android.view.WindowInsets i = getRootWindowInsets(); clear = Math.max(0, (i == null ? 0 : i.getSystemWindowInsetTop()) - w[1]);
        float move = Math.max(0, Math.min(v.getHeight() - at - getHeight(), s.getScrollY() + clear - at + (board == null ? 0 : board.lifted()))); if (move == stuck) return; float seen = Math.min(stuck, 70 * d); stuck = move; setTranslationY(move); if (seen != Math.min(move, 70 * d)) invalidate();
    }
    private float away() { return Math.min(1, stuck / (70 * d)); }

    private static float mix(float a, float b, float p) { return a + (b - a) * p; }
    private static int mix(int a, int b, float p) { if (p <= 0) return a; if (p >= 1) return b; int o = 0; for (int s = 0; s < 32; s += 8) o |= Math.round(((a >>> s) & 255) + (((b >>> s) & 255) - ((a >>> s) & 255)) * p) << s; return o; }
    private static int fade(int color, float a) { return (color & 0xFFFFFF) | Math.round((color >>> 24) * Math.max(0, Math.min(1, a))) << 24; }
    private static float part(float v, float a, float b) { return Math.max(0, Math.min(1, (v - a) / (b - a))); }
    private void box(Canvas c, float l, float t, float r2, float b2, float round, int color) { fill.setColor(color); r.set(l, t, r2, b2); c.drawRoundRect(r, round, round, fill); }
    private void dot(Canvas c, float x, float y, float s, int color) { fill.setColor(color); c.drawCircle(x, y, s, fill); }
    private void write(Canvas c, String s, float x, float y, float size, int color, boolean strong, int align) { ink.setTypeface(strong ? medium : plain); ink.setTextSize(size); ink.setColor(color); ink.setTextAlign(align == 0 ? Paint.Align.LEFT : align == 1 ? Paint.Align.CENTER : Paint.Align.RIGHT); c.drawText(s, x, y + size * .36f, ink); }
    private String cut(App a, boolean small) { String s = small ? a.small : a.cut; if (s != null) return s; ink.setTypeface(plain); ink.setTextSize(small ? 10.5f * d : 14.5f); s = String.valueOf(TextUtils.ellipsize(a == MIRROR || a == ADD ? I18n.cs(a.name) : a.name, ink, small ? (SLOT - 6) * d : 90, TextUtils.TruncateAt.END)); if (small) a.small = s; else a.cut = s; return s; }
    private void icon(Canvas c, App a, float x, float y, float size, float alpha) {
        if (alpha <= .01f || size <= 0) return; if (a.pic == null) { picture(a); dot(c, x, y, size / 2, fade(0x26808890, alpha)); return; }
        float seen = Math.min(1, (android.os.SystemClock.uptimeMillis() - a.since) / 180f); if (seen < 1) dot(c, x, y, size / 2, fade(0x26808890, alpha * (1 - seen)));
        image.setAlpha(Math.round(255 * Math.min(1, alpha) * seen)); r.set(x - size / 2, y - size / 2, x + size / 2, y + size / 2); c.drawBitmap(a.pic, null, r, image); image.setAlpha(255);
        line.setStrokeWidth(size * .018f); line.setColor(fade(0x4D808890, alpha)); c.drawCircle(x, y, size / 2 - size * .009f, line);
    }

    @Override protected void onDraw(Canvas c) {
        try { filming = roads = false;
            float w = getWidth(), end = top + H * k + 2 * b;
            if (stuck > 0) { float a = Math.min(1, stuck / (10 * d)); fill.setColor(fade(bg, a)); c.drawRect(-20 * d, -clear - 4 * d, w + 20 * d, end + 4 * d, fill); fill.setShader(new LinearGradient(0, end + 4 * d, 0, end + 20 * d, fade(bg, a), bg & 0xFFFFFF, Shader.TileMode.CLAMP)); fill.setColor(0xFFFFFFFF); c.drawRect(0, end + 4 * d, w, end + 20 * d, fill); fill.setShader(null); }
            box(c, lx - b, top, lx + W * k + b, end, 25 * d, 0xFF232429); line.setStrokeWidth(1.2f * d); line.setColor(mix(0xFF3A3C44, accent, over.in() * (to == STRIP ? 0 : 1))); r.set(lx - b + .6f * d, top + .6f * d, lx + W * k + b - .6f * d, end - .6f * d); c.drawRoundRect(r, 24.4f * d, 24.4f * d, line);
            c.save(); c.translate(lx, top + b); c.scale(k, k); clip.rewind(); r.set(0, 0, W, H); clip.addRoundRect(r, 18 * d / k, 18 * d / k, Path.Direction.CW); c.clipPath(clip); screen(c); c.restore();
            if (!pinning && away() < 1) { int s = away() > 0 ? c.saveLayerAlpha(0, strip, w, getHeight(), Math.round(255 * (1 - away()))) : c.save(); strip(c);
                if (bin.amount>0) {
                    box(c,0,strip+46*d,w,strip+TRAY*d,19*d,fade(0xff000000,.39f*Math.min(1,bin.amount)));
                    bin.draw(c);
                }
                c.restoreToCount(s); }
            for (Flight f : flights) { float p = f.p.v, q = f.p.in(), x = where(f, true), y = where(f, false), size = f.place == STRIP ? 46 * d : f.place == DOCK ? SMALL * k : ICON * k; icon(c, f.app, mix(f.x, x, p), mix(f.y, y, p) - (float) Math.sin(Math.PI * q) * 26 * d, mix(f.size, size, p), seen(f) ? 1 : 1 - part(q, .6f, 1)); }
            if (!drawn) { drawn = true; Health.solved("CarStudio", "Draw"); }
            if (held != null) { float into = held.kind==DUO ? Math.min(.94f,bin.open*.94f) : join == null && melt.to == 0 && melt.v < .02f || mix == null ? 0 : mix.gone(melt.v), s = 46 * d * (1 + .28f * lift.v) * (1 - .5f * into); if (into < .98f) { fill.setShadowLayer(14 * d, 0, 6 * d, Math.round(0x66 * Math.max(0, Math.min(1, 1 - into))) << 24); fill.setColor(0xFFFFFFFF); fill.setAlpha(Math.round(255 * (1 - into))); c.drawCircle(hx, hy - 10 * d * lift.v, s / 2 - 1, fill); fill.clearShadowLayer(); fill.setAlpha(255); icon(c, held, hx, hy - 10 * d * lift.v, s, 1 - into); } if (to != from && to == STRIP && from != ALL) cross(c, hx + s * .36f, hy - 10 * d * lift.v - s * .36f, 9 * d * over.in(), false); else if (to != from) cross(c, hx + s * .36f, hy - 10 * d * lift.v - s * .36f, 9 * d * over.in(), true); }
        } catch (Throwable t) { Health.problem("CarStudio", "Draw", String.valueOf(t)); }
    }
    private void cross(Canvas c, float x, float y, float s, boolean plus) { if (s <= 0) return; dot(c, x, y, s, plus ? 0xFF2FA866 : 0xFFE5484D); line.setColor(0xFFFFFFFF); line.setStrokeWidth(s * .24f); c.drawLine(x - s * .45f, y, x + s * .45f, y, line); if (plus) c.drawLine(x, y - s * .45f, x, y + s * .45f, line); }
    private float where(Flight f, boolean across) {
        Spot s = f.spot; if (f.place == STRIP) return across ? Math.max(26 * d, Math.min(getWidth() - 26 * d, (s.x.to - scroll[STRIP]) * d)) : strip + 74 * d;
        return across ? lx + s.x.to * k : top + b + ((f.place == DOCK ? 0 : head(f.place)) + s.y.to - scroll[f.place]) * k;
    }
    private boolean seen(Flight f) { if (f.place != STRIP) return true; float x = f.spot.x.to - scroll[STRIP]; return x > 0 && x < getWidth() / d; }

    private void screen(Canvas c) {
        float lk = look.in(), night = dark ? 1 : 1 - lk, q = list.in(), o = open.v, full = open.in(); fill.setColor(0xFF000000); c.drawRect(0, 0, W, H, fill); if (power.in() < .01f) { off(c, 1); return; }
        if (scene == BOARD) {
            home(c, lk, night, 0);
            float railBack = 1 - lk;
            if (railBack > .01f) { fill.setColor(fade(0xFF000000, railBack)); c.drawRect(0, 0, RAIL, H, fill); }
            bar(c, mix(0xFF1D1E22, 0xFFF3F4F7, night));
            float ba = carBoard.bloom.in();
            if (ba > .01f) { fill.setColor(fade(0xFF000000, .28f * ba)); c.drawRect(RAIL, 0, W, H - FOOT, fill); }
            CarBoardConfig.Palette p = carBoard.pal != null ? carBoard.pal : carBoard.cfg.resolve(getContext(), null);
            float sx1 = RAIL + 14, sx2 = W - 14, sy1 = 12, sy2 = 46;
            box(c, sx1, sy1, sx2, sy2, 17, p.boardBg | 0xFF000000);
            line.setStrokeWidth(1.1f); line.setColor(p.boardRim); r.set(sx1 + .5f, sy1 + .5f, sx2 - .5f, sy2 - .5f); c.drawRoundRect(r, 16.5f, 16.5f, line);

            float icx = sx1 + 19, icy = (sy1 + sy2) / 2f;
            line.setStrokeWidth(1.8f); line.setColor(p.accent); c.drawCircle(icx - 1.5f, icy - 1.5f, 5.2f, line); c.drawLine(icx + 2.3f, icy + 2.3f, icx + 6.2f, icy + 6.2f, line);
            String shownText = !previewTyped.isEmpty() ? previewTyped + "|" : String.valueOf(I18n.cs(carBoard.isOpen() ? "Tap keys to test" : "Tap to open keyboard"));
            c.save(); c.clipRect(sx1 + 34, sy1, sx2 - (!previewTyped.isEmpty() ? 38 : 12), sy2);
            write(c, shownText, sx1 + 36, icy, 14f, !previewTyped.isEmpty() ? p.text : p.subText, !previewTyped.isEmpty(), 0);
            c.restore();
            if (!previewTyped.isEmpty()) {
                float cx0 = sx2 - 19;
                dot(c, cx0, icy, 9.5f, p.modBg);
                line.setStrokeWidth(1.7f); line.setColor(p.text);
                c.drawLine(cx0 - 3.5f, icy - 3.5f, cx0 + 3.5f, icy + 3.5f, line);
                c.drawLine(cx0 + 3.5f, icy - 3.5f, cx0 - 3.5f, icy + 3.5f, line);
            }
            carBoard.setArea(RAIL, 4, W, H - FOOT, .72f);
            carBoard.draw(c);
            if (note.v > .01f) { ink.setTypeface(medium); ink.setTextSize(15.5f); float w = ink.measureText(noteText) + 40, y = H - FOOT - 34 + 26 * (1 - note.v); box(c, W / 2 - w / 2, y - 18, W / 2 + w / 2, y + 18, 18, fade(0xFF2B2D34, note.in())); write(c, noteText, W / 2, y, 15.5f, fade(0xFFFFFFFF, note.in()), true, 1); }
            if (power.in() < .995f) off(c, 1 - power.in());
            return;
        }
        if (full < .995f) {
            home(c, lk, night, q); float railBack = 1 - lk; if (railBack > .01f) { fill.setColor(fade(0xFF000000, railBack)); c.drawRect(0, 0, RAIL, H, fill); }
            if (list.v > .003f) { int s = q < .995f ? c.saveLayerAlpha(0, 0, W, H, Math.round(255 * Math.min(1, q * 1.7f))) : c.save(); float z = .93f + .07f * list.v; c.scale(z, z, low ? 24 : RAIL / 2, H - 20); apps(c, lk, night); c.restoreToCount(s); }
            bar(c, mix(0xFF1D1E22, 0xFFF3F4F7, night));
        }
        if (o > .003f && shown != null) {
            float g = Math.min(1.02f, o), h0 = ICON / 2, l = mix(ox - h0, 0, g), t = mix(oy - h0, 0, g), rr = mix(ox + h0, W, g), bb = mix(oy + h0, H, g), round = Math.max(0, mix(h0, 0, g)); boolean my = shown == MIRROR;
            boolean calls = shown.key.equals(CALLS); int back = my || shown.kind == DUO ? 0xFF000000 : calls ? dark ? 0xFF15161A : 0xFFFCF9FB : shown.kind == ApplicationInfo.CATEGORY_VIDEO ? 0xFF08090B : dark ? 0xFF121317 : 0xFFF8F8FA; c.save(); path.rewind(); r.set(l, t, rr, bb); path.addRoundRect(r, round, round, Path.Direction.CW); c.clipPath(path); fill.setColor(mix(shown.tint, back, part(g, .05f, .5f))); c.drawRect(0, 0, W, H, fill);
            float a = part(g, .4f, .95f); if (a < 1) icon(c, shown, (l + rr) / 2, (t + bb) / 2, ICON * (1 + g), 1 - part(g, .15f, .6f));
            if (a > 0) { int s = a < 1 ? c.saveLayerAlpha(0, 0, W, H, Math.round(255 * a)) : c.save(); float z = .94f + .06f * a; c.scale(z, z, W / 2, H / 2); if (my) phone(c); else if (shown.kind == DUO) both(c); else if (calls) people(c, back); else app(c, shown, back); c.restoreToCount(s); int over = light(lay.v < .5f && !my && !calls ? 0xFF000000 : back) ? 0xFF1D1E22 : 0xFFFFFFFF; a *= stays.in(); line.setColor(fade(over, a)); line.setStrokeWidth(2.4f); arrow(c, low ? 60 : RAIL / 2, low ? H - 24 : mix(24, H - 62, backAt.v)); for (int i = 0; i < 9; i++) dot(c, (low ? 24 : RAIL / 2) - 7 + i % 3 * 7, H - 31 + i / 3 * 7, 2.1f, fade(over, a)); }
            c.restore();
        }
        if (note.v > .01f) { ink.setTypeface(medium); ink.setTextSize(15.5f); float w = ink.measureText(noteText) + 40, y = H - FOOT - 34 + 26 * (1 - note.v); box(c, W / 2 - w / 2, y - 18, W / 2 + w / 2, y + 18, 18, fade(0xFF2B2D34, note.in())); write(c, noteText, W / 2, y, 15.5f, fade(0xFFFFFFFF, note.in()), true, 1); }
        if (power.in() < .995f) off(c, 1 - power.in());
    }
    private String clock() { return new SimpleDateFormat(android.text.format.DateFormat.is24HourFormat(getContext()) ? "H:mm" : "h:mm", Locale.US).format(new Date()); }
    private static boolean light(int c) { return Color.red(c) * .3f + Color.green(c) * .59f + Color.blue(c) * .11f > 140; }
    private void arrow(Canvas c, float x, float y) { path.rewind(); path.moveTo(x + 8, y); path.lineTo(x - 8, y); path.moveTo(x - 1.5f, y - 6.5f); path.lineTo(x - 8, y); path.lineTo(x - 1.5f, y + 6.5f); c.drawPath(path, line); }
    private void off(Canvas c, float a) {
        fill.setColor(fade(0xFF050608, a)); c.drawRect(0, 0, W, H, fill); int one = fade(0xFF7C828E, a); line.setColor(one); line.setStrokeWidth(3); float y = H / 2 - 24; path.rewind(); path.addRoundRect(W / 2 - 74, y - 24, W / 2 - 46, y + 24, 6, 6, Path.Direction.CW); path.addRoundRect(W / 2 + 34, y - 20, W / 2 + 92, y + 20, 7, 7, Path.Direction.CW); path.moveTo(W / 2 - 38, y); path.lineTo(W / 2 - 16, y); path.moveTo(W / 2 + 4, y); path.lineTo(W / 2 + 26, y); path.moveTo(W / 2 - 13, y - 7); path.lineTo(W / 2 + 1, y + 7); path.moveTo(W / 2 + 1, y - 7); path.lineTo(W / 2 - 13, y + 7); c.drawPath(path, line);
        write(c, String.valueOf(I18n.cs("Android Auto is off")), W / 2, H / 2 + 36, 19, fade(0xFFB9BEC9, a), true, 1);
    }

    private void home(Canvas c, float lk, float night, float covered) {
        if (low) { upright(c, lk, night); return; }
        float gap = 10 * (1 - lk), side = 176, l = (RAIL + 4) * (1 - lk), rr = mix(W - side - 20, W, lk); int cardColor = mix(0xFFFFFFFF, 0xFF25282F, night), inkColor = mix(0xFF1D1E22, 0xFFF1F2F5, night), dim = mix(0xFF6A6F7B, 0xFF9DA2AE, night);
        c.save(); path.rewind(); r.set(l, gap, rr, H - gap); path.addRoundRect(r, 18 * (1 - lk), 18 * (1 - lk), Path.Direction.CW); c.clipPath(path); map(c, night, 330 - 40 * (1 - lk)); c.restore();
        box(c, mix(RAIL + 16, RAIL + 12, lk), 16, 252, 54, 19, cardColor); dot(c, RAIL + 34, 35, 8, 0xFFEA4335); dot(c, RAIL + 34, 35, 3, 0xFFFFFFFF); write(c, String.valueOf(I18n.cs("Search")), RAIL + 54, 35, 15.5f, inkColor, false, 0);
        if (wid.v < .004f) { roads(c, x0(side, lk), night, cardColor, inkColor, dim); return; }
        float x = W - side - 12, h = mix(H - 20, H - 24, lk), split = 92 * lk, mt = mix(10, 12, lk), mb = mt + h - split - 10 * lk; int held1 = leaves(c, 0, x, mt, x + side, mb); int music = mix(0xFFE3EADF, 0xFF27302A, night); if (cards()) cards(c, x, mt, x + side, mb); else { box(c, x, mt, x + side, mb, 20, mix(0xFF202227, music, lk));
        float art = Math.min(side - 28, mb - mt - 96); fill.setShader(new LinearGradient(x + 14, mt + 14, x + 14 + art, mt + 14 + art, 0xFFF29C6B, 0xFFB4527A, Shader.TileMode.CLAMP)); fill.setColor(0xFFFFFFFF); r.set(x + 14, mt + 14, x + 14 + art, mt + 14 + art); c.drawRoundRect(r, 13, 13, fill); fill.setShader(null); dot(c, x + 14 + art * .64f, mt + 14 + art * .38f, art * .2f, 0xCCFFE2B0);
        int mi = mix(0xFFF1F2F5, inkColor, lk); float ty = mb - 62; box(c, x + 14, ty, x + 112, ty + 7, 3.5f, mi); box(c, x + 14, ty + 14, x + 78, ty + 19, 2.5f, fade(mi, .5f)); dot(c, x + 32, mb - 22, 14, mix(0xFFF1F2F5, mix(0xFF2F6B4A, 0xFF9AD8B4, night), lk)); int in = mix(0xFF202227, mix(0xFFFFFFFF, 0xFF15301F, night), lk); box(c, x + 27, mb - 28, x + 30.5f, mb - 16, 1.5f, in); box(c, x + 33.5f, mb - 28, x + 37, mb - 16, 1.5f, in); box(c, x + 56, mb - 24, x + side - 14, mb - 20, 2, fade(mi, .25f)); box(c, x + 56, mb - 24, x + 104, mb - 20, 2, mi); }
        c.restoreToCount(held1);
        if (lk > .02f) {
            float ww = (side - 10) / 2, wy = H - 12 - 92 + 110 * (1 - look.v); int s1 = leaves(c, 1, x, wy, x + ww, wy + 92); box(c, x, wy, x + ww, wy + 92, 20, cardColor); watch(c, x + ww / 2, wy + 46, 36, inkColor, dim, come(1)); c.restoreToCount(s1);
            s1 = leaves(c, 2, x + ww + 10, wy, x + side, wy + 92); box(c, x + ww + 10, wy, x + side, wy + 92, 20, mix(0xFFCFE2FF, 0xFF24344F, night)); weather(c, x + side - ww / 2, wy + 34, 1, night, come(2)); write(c, degrees(2), x + side - ww / 2, wy + 71, 18, inkColor, true, 1); c.restoreToCount(s1);
        }
        roads(c, x0(side, lk), night, cardColor, inkColor, dim);
    }
    private float x0(float side, float lk) { return W - side - 12 - 40 - mix(8, 0, lk); }
    private void roads(Canvas c, float x, float night, int card, int ink, int dim) { speed(c, x, H - 40, card, ink, dim); }

    private float come(int i) { float p = part(wid.v, .1f + .14f * i, .66f + .14f * i); return p * p * (3 - 2 * p); }

    private int leaves(Canvas c, int i, float l, float t, float rr, float b) {
        float p = come(i); if (p >= .999f) return c.save(); int s0 = c.saveLayerAlpha(l - 6, t - 6, W + 60, b + 6, Math.round(255 * Math.min(1, p * 1.25f))); float z = .86f + .14f * p; c.translate(46 * (1 - p), 0); c.scale(z, z, rr, (t + b) / 2); return s0;
    }

    private void watch(Canvas c, float x, float y, float s, int ink0, int dim, float p) {
        Calendar at = Calendar.getInstance(); float sec = at.get(Calendar.SECOND) + at.get(Calendar.MILLISECOND) / 1000f, min = at.get(Calendar.MINUTE) + sec / 60, hour = at.get(Calendar.HOUR) + min / 60; if (still) sec = 0; else filming = true; float turn = 1 - p;
        for (int i = 0; i < 12; i++) { double a = Math.toRadians(i * 30); float in = s * (i % 3 == 0 ? .8f : .88f), q = part(p, .3f + i * .04f, .55f + i * .04f); line.setStrokeWidth(i % 3 == 0 ? 2 : 1.3f); line.setColor(fade(dim, (i % 3 == 0 ? .9f : .5f) * q)); c.drawLine(x + in * (float) Math.sin(a), y - in * (float) Math.cos(a), x + s * (float) Math.sin(a), y - s * (float) Math.cos(a), line); }
        hand(c, x, y, hour * 30 - 200 * turn, s * .48f, 5, ink0); hand(c, x, y, min * 6 - 320 * turn, s * .74f, 3.4f, 0xFF4C8DF6); hand(c, x, y, sec * 6 - 90 * turn, s * .84f, 1.4f, 0xFFFF7A59); dot(c, x, y, 3.4f, ink0); dot(c, x, y, 1.4f, 0xFFFF7A59);
    }
    private void hand(Canvas c, float x, float y, float angle, float far, float thick, int color) { double a = Math.toRadians(angle); line.setStrokeWidth(thick); line.setColor(color); c.drawLine(x - far * .12f * (float) Math.sin(a), y + far * .12f * (float) Math.cos(a), x + far * (float) Math.sin(a), y - far * (float) Math.cos(a), line); }

    private void weather(Canvas c, float x, float y, float z, float night, float p) {
        float t = movie(); if (!still) filming = true; c.save(); c.scale(z, z, x, y); float up = 26 * (1 - p), sx = x + 9, sy = y - 5 + up, glow = 1 + .05f * (float) Math.sin(t * 1.7f); dot(c, sx, sy, 21 * glow * p, 0x33FFC440); dot(c, sx, sy, 17.5f * glow * p, 0x40FFC440);
        line.setColor(fade(0xFFFFC440, p)); line.setStrokeWidth(2.4f); for (int i = 0; i < 10; i++) { double a = Math.toRadians(i * 36 + t * 14); float in = 16.5f, out = 20.5f + 1.6f * (float) Math.sin(t * 2.3f + i * 1.9f); c.drawLine(sx + in * (float) Math.sin(a), sy - in * (float) Math.cos(a), sx + out * p * (float) Math.sin(a), sy - out * p * (float) Math.cos(a), line); } dot(c, sx, sy, 12.5f, 0xFFFFC440);
        cloud(c, x + 9 + 3.5f * (float) Math.sin(t * .5f + 2) + 24 * (1 - p), y + 1, .62f, fade(mix(0xFFFFFFFF, 0xFFA9B7CE, night), .85f)); cloud(c, x - 5 + 3 * (float) Math.sin(t * .42f) - 30 * (1 - p), y + 7 + .8f * (float) Math.sin(t * .9f), 1, mix(0xFFFFFFFF, 0xFFC9D3E4, night)); c.restore();
    }
    private void cloud(Canvas c, float x, float y, float z, int color) { dot(c, x - 5 * z, y - 3 * z, 10.5f * z, color); dot(c, x + 7 * z, y - 1 * z, 8.5f * z, color); box(c, x - 18 * z, y - 3 * z, x + 17 * z, y + 9.5f * z, 6.2f * z, color); }
    private String degrees(int i) { return Math.round(24 * come(i)) + "\u00B0"; }

    private void speed(Canvas c, float x, float y, int card, int text, int dim) { float k = 1 - note.in(); if (k < .02f) return; c.save(); c.scale(k, k, x, y); fill.setShadowLayer(6, 0, 1.5f, 0x33000000); dot(c, x, y, 27, card); fill.clearShadowLayer(); roll(c, pace(), x, y - 5, 23, text); write(c, "km/h", x, y + 14, 9, dim, false, 1); c.restore(); }

    private float pace() { float t = movie(); return mix(46, 72, drive.in()) + 7 * (float) Math.sin(t * .31f) + 3.4f * (float) Math.sin(t * .83f + 1); }

    private void roll(Canvas c, float value, float x, float y, float size, int color) {
        ink.setTypeface(medium); ink.setTextSize(size); float w = ink.measureText("0"), h = size * 1.12f; c.save(); c.clipRect(x - w - 1, y - size * .52f, x + w + 1, y + size * .52f); float one = value % 10, q = part(one - (float) Math.floor(one), .62f, 1); q = q * q * (3 - 2 * q); int o = (int) Math.floor(one), ten = (int) (value / 10) % 10; float carry = o == 9 ? q : 0;
        write(c, String.valueOf(o), x + w / 2, y - q * h, size, color, true, 1); write(c, String.valueOf((o + 1) % 10), x + w / 2, y + (1 - q) * h, size, color, true, 1); write(c, String.valueOf(ten), x - w / 2, y - carry * h, size, color, true, 1); if (carry > 0) write(c, String.valueOf((ten + 1) % 10), x - w / 2, y + (1 - carry) * h, size, color, true, 1); c.restore();
    }
    private void upright(Canvas c, float lk, float night) {
        int cardColor = mix(0xFFFFFFFF, 0xFF25282F, night), inkColor = mix(0xFF1D1E22, 0xFFF1F2F5, night), dim = mix(0xFF6A6F7B, 0xFF9DA2AE, night); float t = H - FOOT - 96, half = W / 2; c.save(); c.translate(0, (H - 360) * .45f); map(c, night, W / 2); c.restore();
        box(c, 12, 12, W - 60, 50, 19, cardColor); dot(c, 34, 31, 8, 0xFFEA4335); dot(c, 34, 31, 3, 0xFFFFFFFF); write(c, String.valueOf(I18n.cs("Search")), 54, 31, 15.5f, inkColor, false, 0); box(c, 0, H - FOOT, W, H, 0, fade(mix(0xFFF4F3EF, 0xFF1C2028, night), .92f));
        if (wid.v < .004f) { speed(c, W - 38, t - 32, cardColor, inkColor, dim); return; } int s1 = leaves(c, 1, 8, t, half - 4, t + 88); box(c, 8, t, half - 4, t + 88, 20, mix(cardColor, mix(0xFFCFE2FF, 0xFF24344F, night), lk)); weather(c, half / 2 - 30, t + 45, 1.1f, night, come(1)); write(c, degrees(1), half / 2 + 26, t + 44, 27, inkColor, true, 1); c.restoreToCount(s1); s1 = leaves(c, 0, half + 4, t, W - 8, t + 88); int music = mix(0xFFE3EADF, 0xFF27302A, night); int mi = mix(0xFFF1F2F5, inkColor, lk); if (cards()) cards(c, half + 4, t, W - 8, t + 88); else { box(c, half + 4, t, W - 8, t + 88, 20, mix(0xFF202227, music, lk));
        box(c, half + 18, t + 18, half + 100, t + 25, 3.5f, mi); box(c, half + 18, t + 33, half + 74, t + 38, 2.5f, fade(mi, .5f)); dot(c, half + 34, t + 64, 13, mix(0xFFF1F2F5, mix(0xFF2F6B4A, 0xFF9AD8B4, night), lk)); box(c, half + 58, t + 62, W - 22, t + 66, 2, fade(mi, .3f)); } c.restoreToCount(s1); speed(c, W - 38, t - 32, cardColor, inkColor, dim);
    }
    private void map(Canvas c, float night, float cx) {
        int land = mix(0xFFF4F3EF, 0xFF1C2028, night), small = mix(0xFFDFE3EE, 0xFF2B313D, night), big = mix(0xFFB9C1D9, 0xFF414C66, night), park = mix(0xFFDCEBD2, 0xFF20312A, night), water = mix(0xFFC3DFF2, 0xFF1C3146, night); fill.setColor(land); c.drawRect(0, low ? -H : 0, W, low ? H * 2 : H, fill);
        roads = true; c.save(); c.translate(cx, low ? 262 : H - 98); c.rotate(-11); float go = road; box(c, -330, -250 + go % 520 - 60, -196, -150 + go % 520 - 60, 26, park); box(c, 96, -340 + (go + 200) % 620 - 60, 260, -262 + (go + 200) % 620 - 60, 30, water); line.setStrokeCap(Paint.Cap.BUTT); line.setColor(small); line.setStrokeWidth(5);
        for (int i = -9; i < 10; i++) c.drawLine(i * 46 + 18, -420, i * 46 + 18, 200, line); for (int i = -8; i < 5; i++) { float y = i * 44 + go % 44; c.drawLine(-440, y, 440, y, line); }
        line.setColor(big); line.setStrokeWidth(15); float y = -140 + go % 352; c.drawLine(-440, y, 440, y, line); c.drawLine(-440, y - 352, 440, y - 352, line); c.drawLine(-120, -420, -120, 200, line); c.drawLine(0, -420, 0, 200, line);
        line.setStrokeCap(Paint.Cap.ROUND); line.setColor(0xFF4C8DF6); line.setStrokeWidth(10); c.drawLine(0, 0, 0, -420, line); c.rotate(11); dot(c, 0, 0, 17, 0x40FFFFFF); dot(c, 0, 0, 13, 0xFFFFFFFF); c.rotate(-11); path.rewind(); path.moveTo(0, -9); path.lineTo(6.5f, 6.5f); path.lineTo(0, 3); path.lineTo(-6.5f, 6.5f); path.close(); fill.setColor(0xFF1A73E8); c.drawPath(path, fill); c.restore();
    }

    private void apps(Canvas c, float lk, float night) {
        float right = mix(W, PANEL, lk), h = head(); int back = mix(0xFFFCF9FB, 0xFF15161A, night), inkColor = mix(0xFF1D1E22, 0xFFEDEEF2, night), dim = mix(0xFF54606B, 0xFFA9B0BC, night);
        if (lk > .02f) { fill.setShader(new LinearGradient(right, 0, right + 14, 0, 0x33000000, 0, Shader.TileMode.CLAMP)); fill.setColor(0xFFFFFFFF); c.drawRect(right, 0, right + 14, H, fill); fill.setShader(null); } box(c, -20, 0, right, H, low ? 0 : 14 * lk, back);
        c.save(); c.clipRect(RAIL - 2, h - 8, right, H - FOOT); float width = right - RAIL;
        for (int t = 0; t < 3; t++) { float away = row.indexOf(t) - slide.v; if (Math.abs(away) >= 1) continue; c.save(); c.translate(away * width, h - scroll[t]); for (Spot s : spots.get(t)) { float y = s.y.v; if (y - scroll[t] < -70 || y - scroll[t] > H - FOOT - h + 50) { if (s.in.v == 0) s.in.snap(s.in.to); continue; } spot(c, s, t, inkColor, 1 - Math.abs(away) * .7f); } c.restore(); }
        c.restore(); float most = most(tab); if (most > 0 && scroll[tab] > 0) { fill.setShader(new LinearGradient(0, h - 8, 0, h + 8, back, back & 0xFFFFFF, Shader.TileMode.CLAMP)); fill.setColor(0xFFFFFFFF); c.drawRect(RAIL, h - 8, right - 8, h + 8, fill); fill.setShader(null); }
        if (most > 0) { float view = H - FOOT - h - 16, tall = Math.max(24, view * view / (view + most)); box(c, right - 6, h + 4 + (view - tall) * scroll[tab] / most, right - 3, h + 4 + (view - tall) * scroll[tab] / most + tall, 1.5f, fade(dim, .45f)); }
        if (tabs.v > .01f) {
            float a = tabs.in(), up = -30 * (1 - tabs.v), step = (width - 12) / 3, at = Math.max(0, Math.min(2, slide.v)); String[] names = {"Car apps", "My apps", "All apps"}; int one = (int) at, two = Math.min(2, one + 1); float[] xs = new float[3]; for (int i = 0; i < 3; i++) xs[i] = i == grab ? mix(RAIL + 6 + step * (seat[i].v + .5f), gx, grabUp.in()) : RAIL + 6 + step * (seat[i].v + .5f);
            float px = mix(xs[row.get(one)], xs[row.get(two)], at - one) + step * (slide.v - at), stretch = 1 + .5f * Math.min(.6f, Math.abs(slide.to - slide.v)); int pill = fade(mix(0xFFCFE6EA, 0xFF34474D, night), a); box(c, px - 27 * stretch, 8 + up, px + 27 * stretch, 35 + up, 13.5f, pill);
            if (held != null && from == ALL) box(c, xs[MINE] - 27, 8 + up, xs[MINE] + 27, 35 + up, 13.5f, fade(accent, .35f * lift.in()));
            for (int pass = 0; pass < 2; pass++) for (int i = 0; i < 3; i++) {
                if ((i == grab) != (pass == 1)) continue; float x = xs[i], y = 21.5f + up, me = Math.max(0, 1 - Math.abs(slide.v - row.indexOf(i))), high = i == grab ? grabUp.v : 0; int col = fade(mix(dim, inkColor, me), a); c.save(); c.scale(1 + .1f * high, 1 + .1f * high, x, 28); if (high > .01f) { fill.setShadowLayer(9, 0, 3, fade(0x55000000, high)); box(c, x - step / 2 + 6, 3 + up, x + step / 2 - 6, 58 + up, 17, fade(mix(0xFFFFFFFF, 0xFF2A2D34, night), Math.min(1, high))); fill.clearShadowLayer(); }
                line.setColor(col); line.setStrokeWidth(2); path.rewind(); if (i == CAR) { path.moveTo(x, y - 8.5f); path.lineTo(x + 7.5f, y + 7.5f); path.lineTo(x, y + 3.5f); path.lineTo(x - 7.5f, y + 7.5f); path.close(); fill.setColor(col); c.drawPath(path, fill); } else if (i == MINE) { path.addRoundRect(x - 10, y - 7, x + 10, y + 7, 3, 3, Path.Direction.CW); c.drawPath(path, line); star(c, x, y, 4.2f, col); } else { path.addRoundRect(x - 5.5f, y - 9, x + 5.5f, y + 9, 2.6f, 2.6f, Path.Direction.CW); path.moveTo(x - 1.5f, y + 5.6f); path.lineTo(x + 1.5f, y + 5.6f); c.drawPath(path, line); } write(c, String.valueOf(I18n.cs(names[i])), x, 47 + up, 14, col, me > .5f, 1); c.restore();
            }
            float hop = Math.abs(crown.to - crown.v), dx0 = RAIL + 6 + step * (crown.v + .5f) + 25, dy0 = 11 + up - 9 * Math.min(1, hop) * Math.min(1, hop * 2); dot(c, dx0, dy0 + 1, 8.5f, fade(accent, a)); int on = light(accent) ? 0xFF111214 : 0xFFFFFFFF; for (int i = 0; i < 9; i++) dot(c, dx0 - 3 + i % 3 * 3, dy0 - 2 + i / 3 * 3, 1, fade(on, a));
        }
    }
    private void star(Canvas c, float x, float y, float s, int color) { path.rewind(); for (int i = 0; i < 10; i++) { double a = Math.PI * i / 5 - Math.PI / 2; float q = i % 2 == 0 ? s : s * .45f; if (i == 0) path.moveTo(x + q * (float) Math.cos(a), y + q * (float) Math.sin(a)); else path.lineTo(x + q * (float) Math.cos(a), y + q * (float) Math.sin(a)); } path.close(); fill.setColor(color); c.drawPath(path, fill); }
    private void spot(Canvas c, Spot s, int place, int inkColor, float alpha) {
        float in = s.in.v, a = Math.min(1, s.in.in() * 1.5f) * alpha, x = s.x.v, y = s.y.v, size = ICON * (.6f + .4f * in) * (1 - .1f * s.press.v); if (a <= .01f) return;
        if (s.gap) { line.setColor(fade(accent, a * .8f)); line.setStrokeWidth(2); c.drawCircle(x, y, size / 2 - 2, line); return; }
        if (s.app == ADD) { line.setColor(fade(inkColor, a * .45f)); line.setStrokeWidth(2); c.drawCircle(x, y, size / 2 - 1, line); line.setStrokeWidth(2.6f); c.drawLine(x - 8, y, x + 8, y, line); c.drawLine(x, y - 8, x, y + 8, line); }
        else { float rest = drive.v > .01f && place != CAR && !s.app.guides && !AutoAny.own(s.app.key) ? 1 - .62f * drive.in() : 1; a *= rest; if (s == join && melt.v > .003f) plate(c, s, x, y, a); else icon(c, s.app, x, y, size, a); }
        String both = s == join && melt.v > .02f ? mixName() : null; float turn = both == null ? 0 : melt.in(); write(c, turn > .5f ? both : cut(s.app, false), x, y + 41 + 4 * melt.v * (s == join ? 1 : 0), 14.5f, fade(inkColor, a * Math.abs(turn * 2 - 1)), false, 1);
    }

    private PairMelt mix; private final Go way = new Go(1, 210, 24);
    private void plate(Canvas c, Spot s, float x, float y, float a) {
        float m = melt.v, big = ICON / 2 * (1 + .22f * m); mixed(s.app);
        float ripe = mix == null ? 0 : mix.ripe(); if (held != null) { x += (ux(hx) - x) * m * .09f; y += (uy(hy - 10 * d) + scroll[MINE] - head(MINE) - y) * m * .09f; } if (ripe < 1) icon(c, s.app, x, y, big * 2, a); if (ripe > 0) mix.draw(c, x, y, big, m, way.v, a * ripe); if (ripe < 1) post(this::kick);
    }
    private void mixed(App below) { if (held != null && (mix == null || !mix.below.equals(below.key) || !mix.other.equals(held.key))) { mix = new PairMelt(getContext().getPackageManager(), below.key, held.key, Math.round(52 * d), () -> main.post(this::kick)); mixNames[0] = mixNames[1] = null; } }

    private final String[] mixNames = new String[2];
    private String mixName() { int i = way.to > 0 ? 0 : 1; if (mixNames[i] == null && mix != null && join != null && held != null) { ink.setTypeface(plain); ink.setTextSize(14.5f); String one = i == 0 ? join.app.name : held.name, two = i == 0 ? held.name : join.app.name; mixNames[i] = String.valueOf(TextUtils.ellipsize(one + " + " + two, ink, 90, TextUtils.TruncateAt.END)); } return mixNames[i]; }
    private void sides() { if (join == null) return; float x = join.x.v - ux(hx); if (way.to > 0 ? x > 6 : x < -6) { way.to = -way.to; performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); kick(); } }

    private void bar(Canvas c, int color) {
        float x = low ? W - 36 : RAIL / 2, t = low ? H - 34 : 14, q = list.in(); path.rewind(); path.moveTo(x - 13, t + 6); path.lineTo(x - 2, t + 6); path.lineTo(x - 2, t - 5); path.close(); fill.setColor(color); c.drawPath(path, fill); box(c, x + 3, t - 4.5f, x + 10, t + 6.5f, 2, color); box(c, x + 5, t - 6, x + 8, t - 4, .5f, color); write(c, clock(), x, t + 20, 13.5f, color, true, 1);
        if (waves.v > .001f && waves.v < .985f) for (int i = 0; i < 3; i++) { float w = waves.v * 1.5f - i * .22f; if (w <= 0 || w >= 1) continue; line.setColor(fade(accent, (1 - w) * .9f)); line.setStrokeWidth(3.2f * (1 - w * .5f)); c.drawCircle(x, t, 10 + 86 * w, line); }
        if (goesOn && !spots.get(DOCK).isEmpty()) { goesOn = false; boolean all = true; for (Spot s : spots.get(DOCK)) all &= s.in.v >= 1; if (all) Health.solved("CarStudio", "Icons there"); else Health.problem("CarStudio", "Icons there", "The small icons in the car's screen pop in again on each page"); }
        for (Spot s : spots.get(DOCK)) { float in = s.in.in(); if (in <= .01f) continue; if (s.gap) { line.setColor(fade(accent, in * .8f)); line.setStrokeWidth(1.6f); c.drawCircle(s.x.v, s.y.v, SMALL / 2 - 1, line); continue; } icon(c, s.app, s.x.v, s.y.v, SMALL * (.5f + .5f * s.in.v) * (1 - .1f * s.press.v), in); }
        float mx = low ? 60 : x, y = low ? H - 25 : H - 72; box(c, mx - 4, y - 10, mx + 4, y + 3, 4, color); line.setColor(color); line.setStrokeWidth(2); r.set(mx - 7.5f, y - 8, mx + 7.5f, y + 7); c.drawArc(r, 15, 150, false, line); c.drawLine(mx, y + 7, mx, y + 11, line);
        x = low ? 24 : RAIL / 2; y = low ? H - 24 : H - 30; if (q < 1) for (int i = 0; i < 9; i++) dot(c, x - 7 + i % 3 * 7, y - 7 + i / 3 * 7, 2.1f, fade(color, 1 - q)); if (q > 0) { line.setColor(fade(color, q)); r.set(x - 9, y - 8, x + 9, y + 8); c.drawRoundRect(r, 2.5f, 2.5f, line); c.drawLine(x + 1, y - 8, x + 1, y + 8, line); c.drawLine(x + 1, y, x + 9, y, line); }
    }

    private List<App> dock() {
        ArrayList<App> out = new ArrayList<App>(); if (sCar == null || sPhone == null) return out; int room = low ? 6 : Math.max(3, Math.min(6, (int) ((H - 150) / 30)));
        for (String p : own ? pins : usual()) { App a = pin(p); if (a != null && !out.contains(a) && out.size() < room) out.add(a); } return out;
    }

    static List<String> usual() {
        ArrayList<String> out = new ArrayList<String>(); List<String> told = AutoPins.sBar; if (told != null) for (String n : told) if (pin(n) != null && !out.contains(n)) out.add(n); if (!out.isEmpty() || sCar == null) return out;
        for (int pass = 0; pass < 3; pass++) for (App a : sCar) if ((pass == 0 ? a.key.equals("com.google.android.apps.maps") : pass == 1 ? a.kind == ApplicationInfo.CATEGORY_AUDIO : a.key.equals(CALLS)) && !out.contains(a.key)) { out.add(a.key); break; } return out;
    }

    static App pin(String name) { boolean phone = name.startsWith(AutoPins.PHONE_APP); if (phone && name.startsWith(AutoPairs.NAME, 1)) { for (App a : sDuos) if (a.key.equals(name.substring(1))) return a; return null; } if (phone && name.substring(1).equals(SELF)) return MIRROR; List<App> in = phone ? sPhone : sCar; if (in != null) for (App a : in) if (a.key.equals(phone ? name.substring(1) : name)) return a; return null; }

    private static final float GAP = 9; private boolean sideways() { float[] f = frame(); return f[2] - f[0] >= f[3] - f[1]; }

    private float[] frame() { return new float[]{RAIL + 4, 5, W - 5, H - FOOT - 5}; }
    private float middle() { float[] f = frame(); return sideways() ? f[0] + (f[2] - f[0] - GAP) * cut.v + GAP / 2 : f[1] + (f[3] - f[1] - GAP) * cut.v + GAP / 2; }
    private float[] part(int i, float at) { float[] f = frame(); if (sideways()) { float w = (f[2] - f[0] - GAP) * at; return i == 0 ? new float[]{f[0], f[1], f[0] + w, f[3]} : new float[]{f[0] + w + GAP, f[1], f[2], f[3]}; } float h = (f[3] - f[1] - GAP) * at; return i == 0 ? new float[]{f[0], f[1], f[2], f[1] + h} : new float[]{f[0], f[1] + h + GAP, f[2], f[3]}; }
    private boolean onCut(float u, float v) { float m = middle(); return onFlip(u, v) ? false : Math.abs((sideways() ? u : v) - m) < 20 && (sideways() ? v > 6 && v < H - FOOT : u > RAIL); }
    private float[] flip() { float m = middle(); float[] f = frame(); return sideways() ? new float[]{m, f[1] + 20} : new float[]{f[2] - 20, m}; } private boolean onFlip(float u, float v) { float[] b = flip(); return Math.hypot(u - b[0], v - b[1]) < 22; }
    private App by(String key) { if (key != null && !key.isEmpty() && sPhone != null) for (App a : sPhone) if (a.key.equals(key)) return a; return null; }
    private void both(Canvas c) {
        fill.setColor(0xFF000000); c.drawRect(0, 0, W, H, fill); float q = Math.max(0, Math.min(1, swap.v)); for (int k = 0; k < 2; k++) { int i = k; float[] now = part(i, cut.v), was = part(1 - i, 1 - cut.v), p = new float[4]; for (int j = 0; j < 4; j++) p[j] = mix(now[j], was[j], q); half(c, by(i == 0 ? duo.a : duo.b), p, i, came[i].v); }
        float m = middle(), a = (1 - part(q, .02f, .3f)); boolean flat = sideways(); float s = 21 * (cutting ? 1.25f : 1), t = cutting ? 3 : 2.3f; int lit = fade(0xFFF2F4F8, a); if (flat) box(c, m - t, (H - FOOT) / 2 - s, m + t, (H - FOOT) / 2 + s, t, lit); else box(c, W / 2 - s, m - t, W / 2 + s, m + t, t, lit);
        float[] b = flip(); fill.setShadowLayer(5, 0, 1.5f, fade(0x66000000, a)); dot(c, b[0], b[1], 12.75f, fade(0xFF282B32, a)); fill.clearShadowLayer(); c.save(); c.scale(.85f, .85f, b[0], b[1]); if (!flat) c.rotate(90, b[0], b[1]); line.setColor(fade(0xFFFFFFFF, a)); line.setStrokeWidth(1.9f); path.rewind(); float x = b[0], y = b[1]; path.moveTo(x - 7, y - 3.2f); path.lineTo(x + 7, y - 3.2f); path.moveTo(x + 4, y - 6.2f); path.lineTo(x + 7, y - 3.2f); path.lineTo(x + 4, y - .2f); path.moveTo(x + 7, y + 3.4f); path.lineTo(x - 7, y + 3.4f); path.moveTo(x - 4, y + .4f); path.lineTo(x - 7, y + 3.4f); path.lineTo(x - 4, y + 6.4f); c.drawPath(path, line); c.restore();
    }

    private void half(Canvas c, App a, float[] p, int which, float in) {
        float w = p[2] - p[0], h = p[3] - p[1]; if (w < 8 || h < 8) return; boolean mine = scene == SPLIT && side0 == which; c.save(); if (in < .999f || in > 1.001f) { float z = .9f + .1f * in; c.scale(z, z, (p[0] + p[2]) / 2, (p[1] + p[3]) / 2); }
        if (a == null) { box(c, p[0], p[1], p[2], p[3], 12, 0xFF17181C); line.setColor(mine ? accent : 0xFF555A66); line.setStrokeWidth(1.8f); line.setPathEffect(new android.graphics.DashPathEffect(new float[]{7, 6}, 0)); r.set(p[0] + 6, p[1] + 6, p[2] - 6, p[3] - 6); c.drawRoundRect(r, 9, 9, line); line.setPathEffect(null); float x = (p[0] + p[2]) / 2, y = (p[1] + p[3]) / 2 - 8; dot(c, x, y, 21, fade(mine ? accent : 0xFF8A90A0, .22f)); line.setColor(mine ? accent : 0xFFB9BEC9); line.setStrokeWidth(2.8f); c.drawLine(x - 8, y, x + 8, y, line); c.drawLine(x, y - 8, x, y + 8, line); write(c, String.valueOf(I18n.cs("Pick an app")), x, y + 38, 14, 0xFFB9BEC9, false, 1); c.restore(); return; }
        int back = a.kind == ApplicationInfo.CATEGORY_VIDEO || tube(a) ? 0xFF08090B : dark ? 0xFF121317 : 0xFFF8F8FA; float z = new float[]{.66f, .78f, .94f}[duo.text]; c.save(); Path hold = new Path(); r.set(p[0], p[1], p[2], p[3]); hold.addRoundRect(r, 12, 12, Path.Direction.CW); c.clipPath(hold); fill.setColor(back); c.drawRect(p[0], p[1], p[2], p[3], fill); c.translate(p[0], p[1]); c.scale(z, z);
        float w0 = W, h0 = H, r0 = RAIL, f0 = FOOT; boolean l0 = low; W = w / z; H = h / z; RAIL = 0; FOOT = 0; low = false; try { beside = true; shrink = z; broad = Math.max(1, w0 - r0 - 9); if (a.guides || lively(a) || W > H * 1.15f) inside(c, a, back); else tall(c, a, back, 0, W, H); } finally { beside = false; W = w0; H = h0; RAIL = r0; FOOT = f0; low = l0; } c.restore();
        if (in < .98f) { box(c, p[0], p[1], p[2], p[3], 12, fade(mix(0xFF101114, a.tint, .3f), 1 - Math.min(1, in * 1.2f))); icon(c, a, (p[0] + p[2]) / 2, (p[1] + p[3]) / 2, 46, 1 - part(in, .3f, .95f)); }
        line.setStrokeWidth(mine ? 2.6f : 1); line.setColor(mine ? accent : 0x1FFFFFFF); r.set(p[0] + 1, p[1] + 1, p[2] - 1, p[3] - 1); c.drawRoundRect(r, 11, 11, line); c.restore();
    }

    private void half(float u, float v) {
        if (onFlip(u, v)) { if (duo.a.isEmpty() || duo.b.isEmpty()) return; String s = duo.a; duo.a = duo.b; duo.b = s; float at = 1 - cut.to; cut.snap(at); duo.at = at; swap.snap(1); swap.to = 0; if (side0 >= 0) { side0 = 1 - side0; CarPairs.side(side0); } performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); keepDuo(); kick(); return; }
        if (scene != SPLIT) return; int i = (sideways() ? u : v) < middle() ? 0 : 1; if (i != side0) { side0 = i; performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); CarPairs.side(i); kick(); }
    }

    private void keepDuo() {
        if (duo.id == 0) { CarPairs.moved(duo); return; } if (!page.allowed(AutoPairs.KEY)) { page.locked(); AutoPairs.Pair p = AutoPairs.by(AutoPairs.read(getContext()), duo.id); if (p != null) { duo = p; cut.to = p.at; } kick(); return; } ArrayList<AutoPairs.Pair> all = AutoPairs.read(getContext()); AutoPairs.Pair p = AutoPairs.by(all, duo.id); if (p == null) return; p.a = duo.a; p.b = duo.b; p.at = duo.at; save(all); CarPairs.moved(duo);
    }
    private void save(final ArrayList<AutoPairs.Pair> all) { duos(all); saving++; page.run(() -> { final boolean ok = Root.run(AutoPairs.command(all)) != null; main.postDelayed(() -> { saving--; if (ok) Health.solved("CarStudio", "Pairs"); else { Health.problem("CarStudio", "Pairs", "Two apps side by side aren't saved"); read(); kick(); page.say("Couldn't save. Check root access and try again."); } }, 60); }); }

    private void duos(List<AutoPairs.Pair> all) {
        ArrayList<App> now = new ArrayList<App>(); PackageManager pm = getContext().getPackageManager(); for (AutoPairs.Pair p : all) { String name = AutoPairs.label(pm, p); App same = null; for (App a : sDuos) if (a.key.equals(p.key()) && a.pair[0].equals(p.a) && a.pair[1].equals(p.b)) same = a; App a = same != null && same.name.equals(name) ? same : new App(p.key(), name, DUO, false); if (a != same) { a.pair = new String[]{p.a, p.b}; if (same != null) { a.pic = same.pic; a.asked = same.asked; } } now.add(a); } sDuos = now; dirty = true;
        if (shown != null && shown.kind == DUO && scene != SPLIT) { AutoPairs.Pair p = AutoPairs.by(all, duo.id); if (p == null) open.to = 0; }
    }
    private static java.lang.ref.WeakReference<CarStudio> sSplit;
    static List<App> duos() { return sDuos; }

    static void split(AutoPairs.Pair p, int side, int fresh) {
        CarStudio s = sShown == null ? null : sShown.get(); if (s == null || s.scene != SPLIT) { CarStudio own = sSplit == null ? null : sSplit.get(); if (own != null && own.attached) { s = own; sShown = sSplit; } } if (s == null) return; if (s.scene != SPLIT) { Health.problem("CarStudio", "Own page", "A page showed the car screen of another one"); return; } Health.solved("CarStudio", "Own page"); boolean other = s.duo.id != p.id || s.open.to == 0; s.duo = p.copy(); s.side0 = side; if (other) { s.cut.snap(p.at); s.swap.snap(0); } else s.cut.to = p.at; if (fresh >= 0) { s.came[fresh].snap(0); s.came[fresh].to = 1; } else if (other && s.open.to == 1) for (Go g : s.came) { g.snap(.35f); g.to = 1; }
        if (s.open.to == 0) { App a = new App(AutoPairs.NAME + "0", "", DUO, false); a.asked = true; a.pair = new String[]{p.a, p.b}; s.shown = a; s.ox = s.W / 2; s.oy = s.H / 2; s.lay.snap(1); s.open.to = 1; s.list.to = 1; } s.main.removeCallbacks(s.intro); s.started = true; s.kick();
    }
    static void livePairs(ArrayList<AutoPairs.Pair> all) { CarStudio s = sShown == null ? null : sShown.get(); if (s != null) { s.duos(all); s.kick(); } }

    private Spot closest() { Spot best = null; float far = join != null ? 34 : 24; for (Spot s : spots.get(MINE)) { if (s.app == held || s.app == ADD || s.app == MIRROR || s.app.kind == DUO || s.app.kind == PERSON || s.in.to == 0 || sPhone == null || !sPhone.contains(s.app)) continue; float x = s.x.v - ux(hx), y = head(MINE) + s.y.v - scroll[MINE] - uy(hy - 10 * d), h = (float) Math.hypot(x, y) - (s == join ? 6 : 0); if (h < far) { far = h; best = s; } } return best; }

    private void together(App a, Spot below) {
        App b = below.app; float x = lx + below.x.v * k, y = top + this.b + (head(MINE) + below.y.v - scroll[MINE]) * k; held = null; lift.to = 0; near = join = null; melt.snap(0); slotAt = -1; to = from; dirty = true; if (!page.allowed(AutoPairs.KEY)) { page.locked(); kick(); return; }
        ArrayList<AutoPairs.Pair> all = AutoPairs.read(getContext()); for (AutoPairs.Pair p : all) if (p.a.equals(b.key) && p.b.equals(a.key) || p.a.equals(a.key) && p.b.equals(b.key)) { say("You have these two already"); kick(); return; } AutoPairs.Pair p = new AutoPairs.Pair(); p.id = AutoPairs.free(all); if (p.id == 0) { say("Twelve pairs fit. Remove one first."); kick(); return; } p.a = way.to > 0 ? b.key : a.key; p.b = way.to > 0 ? a.key : b.key; all.add(p);
        ArrayList<String> order = ids(lists.get(MINE)); order.remove(p.key()); int at = Math.max(0, order.indexOf(id(b))); order.add(at, p.key()); orders.put(MINE, order); saveList(AutoOrder.MINE, order); save(all); performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); say(AutoPairs.label(getContext().getPackageManager(), p)); for (App q : sDuos) if (q.key.equals(p.key())) { Bitmap ready = mix == null ? null : mix.done(way.to); if (ready != null) { q.pic = ready; q.asked = true; q.tint = 0xFF3A3D46; } } for (App q : sDuos) if (q.key.equals(p.key())) fly(q, MINE, x, y, ICON * k * 1.25f);
    }

    private void card(String now) { if (now == null) now = ""; if (now.equals(cardNow)) return; cardWas = cardNow; cardNow = now; card2.snap(attached ? 0 : 1); card2.to = 1; }
    static void liveCard(String now) { CarStudio s = sShown == null ? null : sShown.get(); if (s != null) { s.card(now); if (s.scene == CARD) s.list.to = 0; s.kick(); } }
    private boolean cards() { return !cardNow.isEmpty() || card2.v < 1; }
    private void cards(Canvas c, float l, float t, float rr, float b) {
        float q = card2.in(); if (q < 1) { int s = c.saveLayerAlpha(l, t, rr, b, Math.round(255 * (1 - part(q, .1f, .6f)))); one(c, cardWas, l, t, rr, b); c.restoreToCount(s); } float z = .92f + .08f * card2.v; int s = q < 1 ? c.saveLayerAlpha(l - 4, t - 4, rr + 4, b + 4, Math.round(255 * Math.min(1, q * 1.5f))) : c.save(); c.scale(z, z, (l + rr) / 2, (t + b) / 2); one(c, cardNow, l, t, rr, b); c.restoreToCount(s);
    }
    private void one(Canvas c, String what, float l, float t, float rr, float b) {
        String mode = AutoCard.mode(what); App a = by(AutoCard.app(what)); if (a == null && !mode.isEmpty()) a = by("com.google.android.youtube"); Path hold = new Path(); r.set(l, t, rr, b); hold.addRoundRect(r, 20, 20, Path.Direction.CW); c.save(); c.clipPath(hold); float w = rr - l, h = b - t;
        if (mode.isEmpty()) { fill.setColor(dark ? 0xFF27302A : 0xFFE3EADF); c.drawRect(l, t, rr, b, fill); App m = null; if (sCar != null) for (App x : sCar) if (x.kind == ApplicationInfo.CATEGORY_AUDIO) { m = x; break; } if (m != null) icon(c, m, l + 22, t + 22, 20, 1); int ink0 = dark ? 0xFFF1F2F5 : 0xFF1D1E22; write(c, m == null ? "" : cut(m, false), l + 14, b - 62, 14.5f, ink0, true, 0); dot(c, l + 32, b - 24, 14, fade(ink0, .16f)); c.restore(); return; }
        if (AutoCard.APP.equals(mode) && drive.to == 0) { int back = a != null && (a.kind == ApplicationInfo.CATEGORY_VIDEO || tube(a)) ? 0xFF08090B : dark ? 0xFF121317 : 0xFFF8F8FA; fill.setColor(back); c.drawRect(l, t, rr, b, fill); if (a != null) { c.translate(l, t); c.scale(.8f, .8f); float w0 = W, h0 = H, r0 = RAIL, f0 = FOOT; boolean l0 = low; W = w / .8f; H = h / .8f; RAIL = 0; FOOT = 0; low = false; try { if (a.guides) inside(c, a, back); else tall(c, a, back, 0, W, H); } finally { W = w0; H = h0; RAIL = r0; FOOT = f0; low = l0; } } c.restore(); return; }
        int tint = a == null ? 0xFFB4527A : a.tint; if (a != null && a.pic == null) picture(a); fill.setShader(new LinearGradient(0, t, 0, b, mix(0xFF141519, tint, .5f), mix(0xFF141519, tint, .2f), Shader.TileMode.CLAMP)); fill.setColor(0xFFFFFFFF); c.drawRect(l, t, rr, b, fill); fill.setShader(null); boolean flat = h < 150; if (a != null) icon(c, a, l + 20, t + 20, 17, 1); if (!flat && a != null) write(c, cut(a, false), l + 34, t + 20, 11.5f, 0xE6FFFFFF, true, 0);
        int film = 1; float in = 12, vw = flat ? 62 : w - 2 * in, vh = vw * 9 / 16, vy = flat ? t + 12 : t + 34 + Math.max(0, (h - 34 - 100 - vh) / 2), vx = flat ? rr - vw - 12 : l + in; film(c, film, vx, vy, vw, vh, vh, 9, 1); float y = b - (flat ? 42 : 76); c.save(); c.clipRect(l + in, t, flat ? vx - 6 : rr - in, b); write(c, CarFilm.ABOUT[film][0], l + in, y, flat ? 11 : 13, 0xFFFFFFFF, true, 0); write(c, CarFilm.ABOUT[film][1], l + in, y + 15, 10, 0xB3FFFFFF, false, 0); c.restore();
        if (!flat) { float far = .2f + .7f * (movie() / 90 % 1); y = b - 47; box(c, l + in, y - 1.2f, rr - in, y + 1.2f, 1.2f, 0x47FFFFFF); box(c, l + in, y - 1.2f, l + in + (w - 2 * in) * far, y + 1.2f, 1.2f, 0xFFFFFFFF); dot(c, l + in + (w - 2 * in) * far, y, 3, 0xFFFFFFFF); }
        y = b - (flat ? 15 : 22); float m = (l + rr) / 2, u = flat ? .7f : 1; box(c, m - 15 * u, y - 13 * u, m + 15 * u, y + 13 * u, 9 * u, 0xFFFFFFFF); int on = mix(0xFF141519, tint, .35f); box(c, m - 5 * u, y - 6 * u, m - 1.6f * u, y + 6 * u, 1, on); box(c, m + 1.6f * u, y - 6 * u, m + 5 * u, y + 6 * u, 1, on); for (int i = -1; i < 2; i += 2) { float x = m + i * 40 * u; path.rewind(); path.moveTo(x - i * 5 * u, y - 5 * u); path.lineTo(x + i * 3 * u, y); path.lineTo(x - i * 5 * u, y + 5 * u); path.close(); fill.setColor(0xFFFFFFFF); c.drawPath(path, fill); box(c, x + i * 4.4f * u - .9f, y - 5 * u, x + i * 4.4f * u + .9f, y + 5 * u, .6f, 0xFFFFFFFF); }
        c.restore();
    }

    private void app(Canvas c, App a, int back) {
        float h = H - FOOT, q = Math.max(0, Math.min(1, lay.v)); boolean slim = W < h * 1.15f; int all = c.save(); if (FOOT > 0) c.clipRect(0, 0, W, h); if (slim && !a.guides) tall(c, a, back, 0, W, h); else if (slim || a.guides || lay.v > .995f && lay.to == 1) inside(c, a, back);
        else {
            fill.setColor(0xFF000000); c.drawRect(0, 0, W, H, fill); float full = W - RAIL, w = mix(h * .5f, full, lay.v), cx = RAIL + full / 2, round = 14 * (1 - q); c.save(); path.rewind(); r.set(cx - w / 2, 0, cx + w / 2, h); path.addRoundRect(r, round, round, Path.Direction.CW); c.clipPath(path); fill.setColor(back); c.drawRect(cx - w / 2, 0, cx + w / 2, h, fill);
            if (q < .7f) { int s = c.saveLayerAlpha(0, 0, W, H, Math.round(255 * (1 - q / .7f))); tall(c, a, back, cx - w / 2, cx + w / 2, h); c.restoreToCount(s); } if (q > .3f) { int s = c.saveLayerAlpha(0, 0, W, H, Math.round(255 * (q - .3f) / .7f)); inside(c, a, back); c.restoreToCount(s); } c.restore();
        }
        c.restoreToCount(all);
        if (carBoard.isOpen() && !a.guides) board(c, light(back));
    }

    private void tall(Canvas c, App a, int back, float l, float rr, float h) {
        boolean lit = light(back), film = a.kind == ApplicationInfo.CATEGORY_VIDEO || a.key.contains("youtube") && !a.key.contains("music"); int inkColor = lit ? 0xFF1D1E22 : 0xFFF1F2F5, dim = lit ? 0xFFD9DCE3 : 0xFF33363E, sheet = lit ? 0xFFFFFFFF : 0xFF1E2026; float in = 10, w = rr - l - 2 * in; l += in; rr -= in; icon(c, a, l + 11, 24, 22, 1); c.save(); c.clipRect(l, 0, rr - 22, h); write(c, cut(a, false), l + 30, 24, 15, inkColor, true, 0); c.restore(); dot(c, rr - 9, 24, 9, dim); float y = 46; int num = 0;
        while (y < h) { if (film) { float vh = w * 9 / 16; int f = Math.floorMod(tube(a) ? 0 : a.key.hashCode(), CarFilm.COUNT) + num++; film(c, f, l, y, w, vh, vh, 9, 1); String[] about = CarFilm.ABOUT[f % CarFilm.COUNT]; face(c, f * 5 + 2, l + 8, y + vh + 16, 8); c.save(); c.clipRect(l, y + vh, rr, y + vh + 34); write(c, about[0], l + 21, y + vh + 11, 10, inkColor, true, 0); write(c, about[1], l + 21, y + vh + 23.5f, 8.5f, lit ? 0xFF5F6470 : 0xFFA4A9B4, false, 0); c.restore(); y += vh + 38; } else { box(c, l, y, rr, y + 48, 13, sheet); dot(c, l + 22, y + 24, 13, a.tint); box(c, l + 42, y + 14, l + 42 + (w - 60) * .8f, y + 21, 3.5f, inkColor); box(c, l + 42, y + 28, l + 42 + (w - 60) * .5f, y + 33, 2.5f, dim); y += 56; } }
    }

    private boolean middleGrip;
    private float boardHeight = .56f;
    private void board(Canvas c, boolean lit) {
        carBoard.setArea(RAIL, 4, W, H - FOOT, .72f);
        carBoard.draw(c);
    }

    private void people(Canvas c, int back) {
        int inkColor = dark ? 0xFFEDEEF2 : 0xFF1D1E22, dim = dark ? 0xFFA9B0BC : 0xFF54606B; float full = W - RAIL, step = (full - 12) / 4, most = most(PEOPLE); c.save(); c.clipRect(RAIL - 2, 60, W, H - FOOT); c.translate(0, 68 - scroll[PEOPLE]); for (Spot s : spots.get(PEOPLE)) spot(c, s, PEOPLE, inkColor, 1); c.restore();
        String[] names = {"Favorites", "Recents", "Contacts", "More"}; box(c, RAIL + 6 + step / 2 - 27, 8, RAIL + 6 + step / 2 + 27, 35, 13.5f, dark ? 0xFF34474D : 0xFFCFE6EA);
        for (int i = 0; i < 4; i++) { float x = RAIL + 6 + step * (i + .5f), y = 21.5f; int col = i == 0 ? inkColor : dim; line.setColor(col); line.setStrokeWidth(2); if (i == 0) star(c, x, y, 8.5f, col); else if (i == 1) { c.drawCircle(x, y, 7.5f, line); c.drawLine(x, y - 4, x, y, line); c.drawLine(x, y, x + 3.4f, y + 2, line); } else if (i == 2) { r.set(x - 9, y - 7.5f, x + 9, y + 7.5f); c.drawRoundRect(r, 2.5f, 2.5f, line); dot(c, x, y - 1.6f, 2.6f, col); r.set(x - 4.6f, y + 2, x + 4.6f, y + 10); c.drawArc(r, 200, 140, false, line); } else for (int j = -1; j < 2; j++) dot(c, x + j * 5.5f, y, 1.8f, col); write(c, String.valueOf(I18n.cs(names[i])), x, 47, 14, col, i == 0, 1); }
        if (sPeople != null && sPeople.isEmpty()) write(c, String.valueOf(I18n.cs("No favorite contacts yet")), RAIL + full / 2, (H - FOOT) / 2 + 20, 16, dim, false, 1); if (most > 0) { float view = H - FOOT - 84, high = Math.max(24, view * view / (view + most)); box(c, W - 6, 72 + (view - high) * scroll[PEOPLE] / most, W - 3, 72 + (view - high) * scroll[PEOPLE] / most + high, 1.5f, fade(dim, .45f)); }
    }
    private void contacts() { if (sPeople != null) return; final Context c = getContext().getApplicationContext(); LOADER.execute(() -> { try { final ArrayList<App> now = CarPeople.load(c); main.post(() -> { sPeople = now; dirty = true; kick(); }); Health.solved("CarStudio", "Contacts"); } catch (Throwable t) { Health.problem("CarStudio", "Contacts", "Your favorite contacts don't show on the car screen in the settings: " + t); } }); }

    private boolean beside;
    private static boolean films(App a) { return a.kind == ApplicationInfo.CATEGORY_VIDEO || a.key.contains("youtube") && !a.key.contains("music"); }
    private static boolean plays(App a) { return a.kind == ApplicationInfo.CATEGORY_AUDIO || a.key.contains("music"); }
    private static boolean talks(App a) { return a.kind == ApplicationInfo.CATEGORY_SOCIAL || a.key.contains("whatsapp") || a.key.contains("telegram") || a.key.contains("messag") || a.key.contains("discord"); }

    private static boolean lively(App a) { return films(a) || plays(a) || talks(a); }

    private void cinema(Canvas c, App a, int back, float l, float rr) {
        boolean lit = light(back); int inkColor = lit ? 0xFF1D1E22 : 0xFFF1F2F5; float w = rr - l, t = 54, vh = Math.min(w * 9 / 16, Math.max(70, (H - t) * .56f)), time = movie(); int first = Math.floorMod(a.key.hashCode(), CarFilm.COUNT); float turn = time / 7, on = part(turn - (float) Math.floor(turn), .86f, 1); int n = first + (int) Math.floor(turn);
        film(c, Math.floorMod(n, CarFilm.COUNT), l, t, w, vh, w * 9 / 16, 14, 1); if (on > 0) film(c, Math.floorMod(n + 1, CarFilm.COUNT), l, t, w, vh, w * 9 / 16, 14, on);
        c.save(); clip.rewind(); r.set(l, t, rr, t + vh); clip.addRoundRect(r, 14, 14, Path.Direction.CW); c.clipPath(clip); fill.setShader(new LinearGradient(0, t + vh * .45f, 0, t + vh, 0, 0xCC000000, Shader.TileMode.CLAMP)); fill.setColor(0xFFFFFFFF); c.drawRect(l, t + vh * .45f, rr, t + vh, fill); fill.setShader(null); float bw = Math.min(82, w * .4f), by = t + vh - 32; box(c, l + 12, by, l + 12 + bw, by + 22, 6, 0xFFFFFFFF); path.rewind(); path.moveTo(l + 22, by + 6); path.lineTo(l + 31, by + 11); path.lineTo(l + 22, by + 16); path.close(); fill.setColor(0xFF111214); c.drawPath(path, fill); box(c, l + 37, by + 9, l + bw, by + 13.5f, 2.2f, 0xFF111214); if (vh > 90) write(c, CarFilm.ABOUT[Math.floorMod(on > .5f ? n + 1 : n, CarFilm.COUNT)][0], l + 13, by - 15, Math.min(17, 9 + w / 60), 0xFFFFFFFF, true, 0); c.restore();
        float pw = Math.max(58, Math.min(104, w / 4.6f)), ph = pw * 1.42f, y = t + vh + 24; for (int row0 = 0; y < H; row0++, y += ph + 26) { box(c, l, y - 14, l + 60 + row0 * 22 % 40, y - 8, 3, fade(inkColor, .75f)); float step = pw + 8, off = time * (row0 % 2 == 0 ? 7 : 4.5f), at = off % step; int k = (int) (off / step); c.save(); c.clipRect(l, y, rr, y + ph); for (int i = 0; l + i * step - at < rr; i++) film(c, Math.floorMod(first + 3 + row0 * 5 + k + i, CarFilm.COUNT), l + i * step - at, y, pw, ph, ph, 8, 1); c.restore(); }
    }

    private void song(Canvas c, App a, int back, float l, float rr) {
        filming = true; boolean lit = light(back); int inkColor = lit ? 0xFF1D1E22 : 0xFFF1F2F5, dim = lit ? 0xFFD9DCE3 : 0xFF33363E; float w = rr - l, h = H - 58, q = part(w / h, 1.05f, 1.45f), time = movie(), beat = .5f + .5f * (float) Math.sin(time * 5.2f), size = mix(Math.min(w * .78f, h - 112), Math.min(h - 26, w * .42f), q); q = q * q * (3 - 2 * q); size = Math.max(40, size); float cl = mix(l + (w - size) / 2, l, q), ct = mix(56, 58 + (h - size) / 2 - 8, q);
        c.save(); float z = 1 + .012f * beat; c.scale(z, z, cl + size / 2, ct + size / 2); double g = time * .5; float gx1 = size * .5f * (float) Math.cos(g), gy1 = size * .5f * (float) Math.sin(g), mx = cl + size / 2, my = ct + size / 2; fill.setShader(new LinearGradient(mx - gx1, my - gy1, mx + gx1, my + gy1, mix(a.tint, 0xFFFFFFFF, .35f), mix(a.tint, 0xFF000000, .5f), Shader.TileMode.CLAMP)); fill.setColor(0xFFFFFFFF); r.set(cl, ct, cl + size, ct + size); c.drawRoundRect(r, 16, 16, fill); fill.setShader(null);
        for (int i = 0; i < 5; i++) { float bh = size * (.1f + .2f * Math.abs((float) Math.sin(time * (2.6f + i * .7f) + i * 1.7f))), bw = size * .055f, bx = mx + (i - 2) * size * .1f; box(c, bx - bw / 2, my - bh / 2, bx + bw / 2, my + bh / 2, bw / 2, 0xE6FFFFFF); } c.restore();
        float il = mix(l, cl + size + 24, q), ir = rr, y = mix(ct + size + 16, ct + size * .2f, q), iw = ir - il, far = .12f + .8f * (time / 60 % 1); if (iw < 40) return; box(c, il, y, il + iw * .62f, y + 10, 5, inkColor); box(c, il, y + 18, il + iw * .38f, y + 25, 3.5f, dim); y += mix(38, 58, q); box(c, il, y, ir, y + 4, 2, dim); box(c, il, y, il + iw * far, y + 4, 2, a.tint); dot(c, il + iw * far, y + 2, 4.5f, a.tint); y += mix(27, 42, q); float m = (il + ir) / 2, b = mix(17, 25, q); dot(c, m, y, b, a.tint); int on = light(a.tint) ? 0xFF15161A : 0xFFFFFFFF; box(c, m - b * .34f, y - b * .4f, m - b * .1f, y + b * .4f, 1.6f, on); box(c, m + b * .1f, y - b * .4f, m + b * .34f, y + b * .4f, 1.6f, on);
        for (int i = -1; i < 2; i += 2) { float x = m + i * Math.min(b * 2.7f, iw * .36f), k = b * .36f; path.rewind(); path.moveTo(x + i * k, y); path.lineTo(x - i * k * .7f, y - k); path.lineTo(x - i * k * .7f, y + k); path.close(); fill.setColor(inkColor); c.drawPath(path, fill); }
    }

    private void chat(Canvas c, App a, int back, float l, float rr) {
        filming = true; boolean lit = light(back); int other = lit ? 0xFFFFFFFF : 0xFF24262D, own = mix(a.tint, lit ? 0xFFFFFFFF : 0xFF000000, lit ? .72f : .55f), word = lit ? 0xFF8A90A0 : 0xFF7C828E; float w = rr - l, cycle = movie() * .55f, floor = H - 50; int newest = (int) Math.floor(cycle); float p = part(cycle - newest, 0, .32f); p = 1 - (1 - p) * (1 - p) * (1 - p); c.save(); c.clipRect(l - 4, 54, rr + 4, floor); float y = floor - 6;
        for (int i = 0; i < 12 && y > 40; i++) { int n = newest - i; boolean mine = Math.floorMod(n * 7 + 2, 5) < 2; int rows = 1 + Math.floorMod(n * 5, 3); float bw = Math.min(w * .82f, 70 + Math.floorMod(n * 37, 90) + w * .2f), bh = 17 + rows * 11, in = i == 0 ? p : 1; y -= (bh + 7) * in; float bx = mine ? rr - bw : l, z = i == 0 ? .7f + .3f * p : 1; c.save(); c.scale(z, z, mine ? rr : l, y + bh); box(c, bx, y, bx + bw, y + bh, 12, fade(mine ? own : other, in)); for (int k = 0; k < rows; k++) box(c, bx + 11, y + 10 + k * 11, bx + (k == rows - 1 ? bw * (.45f + .1f * Math.floorMod(n, 4)) : bw - 11), y + 15 + k * 11, 2.5f, fade(mine && !lit ? 0xFFD5D9E2 : word, .8f * in)); c.restore(); } c.restore();
        box(c, l, H - 42, rr - 42, H - 10, 16, other); box(c, l + 14, H - 28, l + 14 + (w - 70) * .4f, H - 24, 2, word); dot(c, rr - 17, H - 26, 16, a.tint); path.rewind(); path.moveTo(rr - 23, H - 32); path.lineTo(rr - 10, H - 26); path.lineTo(rr - 23, H - 20); path.close(); fill.setColor(0xFFFFFFFF); c.drawPath(path, fill);
    }
    private static boolean tube(App a) { return a.key.endsWith("android.youtube"); }

    private void tube(Canvas c, App a, int back) {
        boolean lit = light(back); int inkColor = lit ? 0xFF1D1E22 : 0xFFF1F2F5, soft = lit ? 0xFF5F6470 : 0xFFA4A9B4, dim = lit ? 0xFFE6E8EE : 0xFF26282F; float l = RAIL + 12, rr = W - 14, y = 48, q = reels.in(); icon(c, a, l + 13, 24, 26, 1); write(c, cut(a, false), l + 34, 24, 17, inkColor, true, 0); face(c, 7, rr - 11, 24, 11);
        line.setColor(inkColor); line.setStrokeWidth(2); c.drawCircle(rr - 45, 22.5f, 5.6f, line); c.drawLine(rr - 41, 26.6f, rr - 36.6f, 31, line);
        if (q > .01f) { float tw = 64, th = 104 * q; int n = (int) ((rr - l + 8) / (tw + 8)); for (int i = 0; i < n; i++) film(c, i * 5 + 4, l + i * (tw + 8), y, tw, th, 104, 9, q); y += 116 * q; }
        Flow go = flow(a.key + (beside ? "+" : "")); go.set(beside ? W * boxed() > full() * .47f ? 3 : W * boxed() > full() * .31f ? 2 : 1 : W < H * 1.15f ? 1 : W > 700 ? 4 : 3); float glide = go.p.v, room = rr - l; int most0 = Math.max(go.now, go.was) * (int) Math.ceil((H - y) / 60 + 1);
        for (int f = 0; f < most0; f++) { float w1 = (room - (go.now - 1) * 10) / go.now, w2 = (room - (go.was - 1) * 10) / go.was, w = mix(w2, w1, glide), vh = w * 9 / 16, x = l + mix(f % go.was * (w2 + 10), f % go.now * (w1 + 10), glide), top0 = y; float y1 = f / go.now * (w1 * 9 / 16 + 40), y2 = f / go.was * (w2 * 9 / 16 + 40); y = top0 + mix(y2, y1, glide); if (y > H) { y = top0; continue; } film(c, f, x, y, w, vh, vh, 10, 1); String[] about = CarFilm.ABOUT[f % CarFilm.COUNT];
            ink.setTypeface(medium); ink.setTextSize(9); float long1 = ink.measureText(about[3]); box(c, x + w - long1 - 13, y + vh - 18, x + w - 5, y + vh - 5, 3.5f, 0xB8000000); write(c, about[3], x + w - 9, y + vh - 11.5f, 9, 0xFFFFFFFF, true, 2); if (f == 0) { float far = movie() / 90 % 1; c.save(); clip.rewind(); r.set(x, y, x + w, y + vh); clip.addRoundRect(r, 10, 10, Path.Direction.CW); c.clipPath(clip); fill.setColor(0x59FFFFFF); c.drawRect(x, y + vh - 2.6f, x + w, y + vh, fill); fill.setColor(0xFFFF2D46); c.drawRect(x, y + vh - 2.6f, x + w * (.18f + .8f * far), y + vh, fill); c.restore(); }
            face(c, f * 5 + 2, x + 9, y + vh + 17, 9); c.save(); c.clipRect(x, y + vh, x + w, y + vh + 34); write(c, about[0], x + 23, y + vh + 11.5f, 11, inkColor, true, 0); write(c, about[1] + " \u00B7 " + about[2], x + 23, y + vh + 25, 9, soft, false, 0); c.restore(); y = top0; }
    }

    private float shrink = 1, broad = 1;   private float boxed() { return shrink; } private float full() { return broad; }
    private float movie() { return still ? 3 : (android.os.SystemClock.uptimeMillis() - born) / 1000f; }
    private void film(Canvas c, int which, float x, float y, float w, float shown, float high, float round, float alpha) { if (shown < 1 || x > W || y > H) return; filming = true; CarFilm.draw(c, fill, r, which, x, y, w, shown, high, round, alpha, movie()); line.setColor(0x1FFFFFFF); line.setStrokeWidth(.8f); r.set(x + .4f, y + .4f, x + w - .4f, y + shown - .4f); c.drawRoundRect(r, round, round, line); }

    private void face(Canvas c, int which, float x, float y, float s) { which = Math.floorMod(which, FACES.length); fill.setShader(new LinearGradient(x - s, y - s, x + s, y + s, FACES[which][0], FACES[which][1], Shader.TileMode.CLAMP)); fill.setColor(0xFFFFFFFF); c.drawCircle(x, y, s, fill); fill.setShader(null); dot(c, x, y - s * .2f, s * .32f, 0xE6FFFFFF); c.save(); clip.rewind(); clip.addCircle(x, y, s, Path.Direction.CW); c.clipPath(clip); r.set(x - s * .62f, y + s * .25f, x + s * .62f, y + s * 1.5f); fill.setColor(0xE6FFFFFF); c.drawOval(r, fill); c.restore(); }
    private static final int[][] FACES = {{0xFF5B8CFF, 0xFF2D4FD6}, {0xFFFFA25B, 0xFFE0563B}, {0xFF4CC9A0, 0xFF17806A}, {0xFFC58BFF, 0xFF7646D8}, {0xFFFFCF5B, 0xFFE08A1E}, {0xFF6FD0F5, 0xFF2C86C9}, {0xFFF58BB0, 0xFFC43E77}, {0xFF8A94A6, 0xFF4B5464}}; private boolean filming; private static final long born = android.os.SystemClock.uptimeMillis(); private final boolean still;

    private void inside(Canvas c, App a, int back) {
        boolean lit = light(back); int inkColor = lit ? 0xFF1D1E22 : 0xFFF1F2F5, dim = lit ? 0xFFD9DCE3 : 0xFF33363E, sheet = lit ? 0xFFFFFFFF : 0xFF1E2026; float l = RAIL + 14, rr = W - 20;
        if (a.guides) { float far = Math.min(1, W / 420); map(c, lit ? 0 : 1, W < 680 ? RAIL + (W - RAIL) / 2 : 340); if (W - l > 210) speed(c, W - 42, H - 42, sheet, inkColor, lit ? 0xFF5F6470 : 0xFFA9B0BC); box(c, l, 14, Math.min(l + 210, W - 14), 52, 19, sheet); icon(c, a, l + 20, 33, 24, 1); c.save(); c.clipRect(l, 14, Math.min(l + 204, W - 20), 52); write(c, cut(a, false), l + 42, 33, 15.5f, inkColor, true, 0); c.restore(); float left = 8.4f - movie() * .013f % 7.4f, room = W - l > 210 ? Math.min(190, W - l - 84) : W - l - 14; box(c, l, H - 72, l + room, H - 14, 18, sheet); c.save(); c.clipRect(l, H - 72, l + room - 6, H - 14); write(c, Math.max(2, Math.round(left * 1.43f)) + " min", l + 18, H - 52, 13 + 7 * far, 0xFF2FA866, true, 0); write(c, String.format(Locale.US, "%.1f km", left), l + 18, H - 30, 11 + 3 * far, lit ? 0xFF5F6470 : 0xFFA9B0BC, false, 0); c.restore(); return; }
        if (tube(a)) { tube(c, a, back); return; }
        icon(c, a, l + 16, 30, 30, 1); c.save(); c.clipRect(l, 0, rr - 32, 60); write(c, cut(a, false), l + 42, 30, W < 300 ? 15 : 19, inkColor, true, 0); c.restore(); dot(c, rr - 14, 30, 13, dim); if (beside && lively(a)) { if (films(a)) cinema(c, a, back, l, rr); else if (plays(a)) song(c, a, back, l, rr); else chat(c, a, back, l, rr); return; } int deep = mix(a.tint, 0xFF000000, .45f);
        if (a.kind == ApplicationInfo.CATEGORY_VIDEO || a.key.contains("youtube") && !a.key.contains("music")) {
            int first = Math.floorMod(a.key.hashCode(), CarFilm.COUNT); float vw = Math.min(356, (rr - l) * .62f), vh = vw * 9 / 16, t = 58; film(c, first, l, t, vw, vh, vh, 14, 1); fill.setShader(new LinearGradient(0, t + vh - 40, 0, t + vh, 0, 0x99000000, Shader.TileMode.CLAMP)); fill.setColor(0xFFFFFFFF); c.save(); clip.rewind(); r.set(l, t, l + vw, t + vh); clip.addRoundRect(r, 14, 14, Path.Direction.CW); c.clipPath(clip); c.drawRect(l, t + vh - 40, l + vw, t + vh, fill); c.restore(); fill.setShader(null);
            float far = .22f + .7f * (movie() / 90 % 1); box(c, l + 12, t + vh - 14, l + vw - 12, t + vh - 11, 1.5f, 0x66FFFFFF); box(c, l + 12, t + vh - 14, l + 12 + (vw - 24) * far, t + vh - 11, 1.5f, 0xFFFFFFFF); dot(c, l + 12 + (vw - 24) * far, t + vh - 12.5f, 4.5f, 0xFFFFFFFF); write(c, CarFilm.ABOUT[first][0], l, t + vh + 20, 16, inkColor, true, 0); write(c, CarFilm.ABOUT[first][1], l, t + vh + 40, 12.5f, lit ? 0xFF5F6470 : 0xFFA4A9B4, false, 0);
            for (int i = 0; 58 + i * 72 < H; i++) { float y = 58 + i * 72, x = l + vw + 16, tw = Math.min(106, (rr - x) * .56f); film(c, first + 1 + i, x, y, tw, tw * 9 / 16, tw * 9 / 16, 8, 1); c.save(); c.clipRect(x + tw + 9, y, rr, y + 60); write(c, CarFilm.ABOUT[(first + 1 + i) % CarFilm.COUNT][0], x + tw + 10, y + 18, 12, inkColor, true, 0); write(c, CarFilm.ABOUT[(first + 1 + i) % CarFilm.COUNT][3], x + tw + 10, y + 36, 11, lit ? 0xFF5F6470 : 0xFFA4A9B4, false, 0); c.restore(); }
        } else if (plays(a)) { song(c, a, back, l, rr);
        } else if (talks(a)) { chat(c, a, back, l, rr);
        } else if (still && plays(a)) {
            float s = 208, t = 66; fill.setShader(new LinearGradient(l, t, l + s, t + s, mix(a.tint, 0xFFFFFFFF, .25f), deep, Shader.TileMode.CLAMP)); fill.setColor(0xFFFFFFFF); r.set(l, t, l + s, t + s); c.drawRoundRect(r, 18, 18, fill); fill.setShader(null); dot(c, l + s * .62f, t + s * .4f, 38, 0x66FFFFFF); float x = l + s + 30; box(c, x, t + 28, x + 220, t + 42, 7, inkColor); box(c, x, t + 54, x + 130, t + 63, 4.5f, dim); box(c, x, t + 108, rr, t + 113, 2.5f, dim); box(c, x, t + 108, x + 110, t + 113, 2.5f, a.tint); dot(c, (x + rr) / 2, t + 162, 27, a.tint); int on = light(a.tint) ? 0xFF15161A : 0xFFFFFFFF; box(c, (x + rr) / 2 - 9, t + 151, (x + rr) / 2 - 3, t + 173, 2, on); box(c, (x + rr) / 2 + 3, t + 151, (x + rr) / 2 + 9, t + 173, 2, on); for (int i = -1; i < 2; i += 2) { float m = (x + rr) / 2 + i * 72; path.rewind(); path.moveTo(m + i * 9, t + 162); path.lineTo(m - i * 6, t + 152); path.lineTo(m - i * 6, t + 172); path.close(); fill.setColor(inkColor); c.drawPath(path, fill); }
        } else if (a.kind == ApplicationInfo.CATEGORY_GAME) {
            for (int i = 0; i < 28; i++) { float s = 66, x = l + i % 7 * (s + 8), y = 62 + i / 7 * (s + 8); if (x + s > rr + 6) continue; box(c, x, y, x + s, y + s, 14, mix(a.tint, (i * 7 + i / 7 * 3) % 3 == 0 ? 0xFFFFFFFF : 0xFF000000, ((i * 5) % 4) * .14f)); if ((i * 11) % 5 < 2) dot(c, x + s / 2, y + s / 2, 15, 0x59FFFFFF); }
        } else for (int i = 0; 58 + i * 74 < H; i++) { float y = 58 + i * 74; box(c, l, y, rr, y + 64, 16, sheet); dot(c, l + 34, y + 32, 19, mix(a.tint, lit ? 0xFFFFFFFF : 0xFF000000, i % 5 * .2f)); box(c, l + 66, y + 18, l + 210 + i * 37 % 90, y + 27, 4.5f, mix(inkColor, back, .15f)); box(c, l + 66, y + 38, l + 330 - i * 53 % 120, y + 45, 3.5f, dim); box(c, rr - 58, y + 20, rr - 18, y + 27, 3.5f, dim); }
    }

    private void phone(Canvas c) {
        float q = turn.in(), room = low ? W - 24 : W - RAIL - 96, ph = low ? H - FOOT - 90 : H - 22, pw = ph * .46f, w = mix(pw, room, turn.v), h = mix(ph, Math.min(ph, room * .46f), turn.v), cx = mix(W / 2, low ? W / 2 : RAIL + 6 + room / 2, q), cy = low ? 11 + ph / 2 : H / 2, l = cx - w / 2, t = cy - h / 2, round = 21; box(c, l - 2, t - 2, l + w + 2, t + h + 2, round + 2, 0xFF3A3D46);
        c.save(); clip.rewind(); r.set(l, t, l + w, t + h); clip.addRoundRect(r, round, round, Path.Direction.CW); c.clipPath(clip); if (!wallAsked) paper(); if (wall != null) { image.setAlpha(255); float z = Math.max(w / wall.getWidth(), h / wall.getHeight()); r.set(cx - wall.getWidth() * z / 2, cy - wall.getHeight() * z / 2, cx + wall.getWidth() * z / 2, cy + wall.getHeight() * z / 2); c.drawBitmap(wall, null, r, image); } else { int[] two = OwnWall.colors(getContext()); fill.setShader(new LinearGradient(0, t, 0, t + h, two[0], two[1], Shader.TileMode.CLAMP)); fill.setColor(0xFFFFFFFF); c.drawRect(l, t, l + w, t + h, fill); fill.setShader(null); }
        if (q < 1) { float a = 1 - Math.min(1, q * 2); String now = clock(); write(c, now, cx, t + 62, 36, fade(0xFFFFFFFF, a), true, 1); write(c, now, l + 24, t + 12, 9, fade(0xFFFFFFFF, a), true, 1); box(c, l + w - 30, t + 8, l + w - 16, t + 15, 2, fade(0xFFFFFFFF, a)); List<App> own = few(); for (int i = 0; i < Math.min(8, own.size()); i++) { float x = l + w * (i % 4 + .5f) / 4 * .94f + w * .03f, y = t + h - 94 + i / 4 * 46; App one = own.get(i); if (one.plain == null) { plain(one); continue; } image.setAlpha(Math.round(255 * a)); r.set(x - 14, y - 14, x + 14, y + 14); c.drawBitmap(one.plain, null, r, image); image.setAlpha(255); } box(c, cx - 26, t + h - 7, cx + 26, t + h - 4.5f, 1.2f, fade(0xFFFFFFFF, a)); }
        if (q > .5f) { float a = (q - .5f) * 2; fill.setColor(fade(0xFF0A0B0E, a)); c.drawRect(l, t, l + w, t + h, fill); film(c, 5, l + 34, t, w - 68, h, h, 0, a); box(c, l + 50, t + h - 16, l + w - 50, t + h - 12, 2, fade(0x66FFFFFF, a)); box(c, l + 50, t + h - 16, l + 50 + (w - 100) * (.3f + .65f * (movie() / 90 % 1)), t + h - 12, 2, fade(0xFFFFFFFF, a)); }
        c.restore(); line.setStrokeWidth(2.5f);
        for (int i = 0; i < 4; i++) { float x = buttonX(i), y = buttonY(i); dot(c, x, y, 24, 0xFF2A2B30); line.setColor(0xFFFFFFFF); path.rewind(); if (i == 0) { path.moveTo(x + 3.5f, y - 7.5f); path.lineTo(x - 4, y); path.lineTo(x + 3.5f, y + 7.5f); } else if (i == 1) { path.moveTo(x - 8, y); path.lineTo(x, y - 7); path.lineTo(x + 8, y); path.moveTo(x - 5.8f, y - 1.6f); path.lineTo(x - 5.8f, y + 7.4f); path.lineTo(x + 5.8f, y + 7.4f); path.lineTo(x + 5.8f, y - 1.6f); } else if (i == 2) { path.addRoundRect(x - 7.5f, y - 3.6f, x + 3.6f, y + 7.8f, 2.6f, 2.6f, Path.Direction.CW); path.moveTo(x - 3, y - 7.6f); path.lineTo(x + 5, y - 7.6f); path.quadTo(x + 7.5f, y - 7.6f, x + 7.5f, y - 5); path.lineTo(x + 7.5f, y + 3.6f); }
            else { c.save(); c.rotate(-45 + 90 * turn.v, x, y); path.addRoundRect(x - 4.4f, y - 7.6f, x + 4.4f, y + 7.6f, 2, 2, Path.Direction.CW); c.drawPath(path, line); c.restore(); path.rewind(); r.set(x - 12, y - 12, x + 12, y + 12); path.addArc(r, -62, 50); path.addArc(r, 118, 50); } c.drawPath(path, line); }
    }
    private float buttonX(int i) { return low ? W / 2 + (i - 1.5f) * 66 : side(); } private float buttonY(int i) { return low ? H - FOOT - 40 : H / 2 + (i - 1.5f) * Math.min(66, H / 4.6f); }
    private float side() { float q = turn.in(), pw = (H - 22) * .46f; return mix(W / 2 + pw / 2 + 46, W - 40, q); }
    private List<App> few() { ArrayList<App> out = new ArrayList<App>(); if (sPhone != null) { for (App a : sPhone) if (mine.contains(a.key) && out.size() < 8) out.add(a); String[] usual = {"com.google.android.youtube", "com.whatsapp", "com.android.chrome", "com.google.android.apps.photos", "com.android.settings", "com.google.android.apps.maps"}; for (String u : usual) for (App a : sPhone) if (a.key.equals(u) && !out.contains(a) && out.size() < 8) out.add(a); } return out; }
    private void paper() { wallAsked = true; final Context c = getContext().getApplicationContext(); final int w = 300, h = Math.round(300f * getResources().getDisplayMetrics().heightPixels / getResources().getDisplayMetrics().widthPixels); new Thread(() -> { final Bitmap one = OwnWall.picture(c, false, w, h, h); main.post(() -> { if (attached) { wall = one; kick(); } }); }).start(); }

    private String hint() {
        if (power.to == 0) return "Turn on Android Auto to start."; if (grab >= 0) return "The first tab is what the dots open."; if (scene == BOARD || mode == KEYS) return "Drag any corner or handle to resize, or type to test.";
        if (held != null) { if (from == PEOPLE) return "Drop it where you want it."; if (held.kind==DUO && bin.hot) return "Let go to remove it."; if (held == MIRROR || held.kind == DUO) return "Drop it where you want it."; if (join != null) return "Let go to open them side by side."; if (to == from) return from == STRIP ? tab == CAR ? "Drop it on the screen to bring it back." : "Drop it on the screen to add it." : from == ALL ? "Drop it down here to add it to My apps." : tab == CAR ? "Drop it anywhere, or down here to hide it." : "Drop it anywhere, or down here to remove it."; return to == STRIP && from != ALL ? tab == CAR ? "Let go to hide it from your car." : "Let go to remove it." : tab == CAR ? "Let go to bring it back." : "Let go to add it."; }
        if (open.to == 1 && shown != null) { if (shown.kind == DUO) return "Drag the divider, or tap the arrows to swap the two."; if (shown.key.equals(CALLS)) return "Your favorite contacts. Hold one to move it."; if (shown != MIRROR && !shown.guides) return keys.to == 1 ? "Drag either corner for width or the middle handle for height." : "Tap the app to see the keyboard."; }
        if (drive.to == 1) return "Apps close when you drive off. Navigation stays open."; if (tab == CAR) return count(STRIP) == 0 ? "Hold an app or a tab to move it. Drop an app down here to hide it." : "Hidden from your car. Tap an app to bring it back."; if (tab == MINE) return "Tap an app to add it, or hold it and drag it where you want it."; return count(STRIP) == 0 ? "Hold an app on the screen and drop it here to add it to My apps." : "Your apps. Hold one on the screen and drop it here to add it.";
    }
    private StaticLayout words, wordsWas; private String wordsFor, wordsWasFor;
    private StaticLayout lay(String s, int w) { ink.setTypeface(plain); ink.setTextSize(13.2f * d); ink.setTextAlign(Paint.Align.LEFT); return StaticLayout.Builder.obtain(I18n.cs(s), 0, I18n.cs(s).length(), new TextPaint(ink), Math.max(1, w)).setAlignment(Layout.Alignment.ALIGN_NORMAL).setMaxLines(2).setEllipsize(TextUtils.TruncateAt.END).build(); }
    private void strip(Canvas c) {
        float w = getWidth(), t = strip, chip = 98 * d; int back = mix(card, mix(card, accent, .16f), over.in() * (to == STRIP ? 1 : 0)); box(c, 0, t, w, t + TRAY * d, 24 * d, back); int room = Math.round(w - 32 * d - chip - 10 * d);
        if (!hintText.equals(wordsFor)) { wordsWas = words; wordsWasFor = wordsFor; words = lay(hintText, room); wordsFor = hintText; } float q = hint.in();
        if (wordsWas != null && q < 1) { wordsWas.getPaint().setColor(fade(soft, 1 - Math.min(1, q * 2))); c.save(); c.translate(16 * d, t + 25 * d - wordsWas.getHeight() / 2f - 6 * d * q); wordsWas.draw(c); c.restore(); }
        words.getPaint().setColor(fade(soft, part(q, .3f, 1))); c.save(); c.translate(16 * d, t + 25 * d - words.getHeight() / 2f + 6 * d * (1 - q)); words.draw(c); c.restore();
        float cl = w - 12 * d - chip, cy = t + 25 * d; box(c, cl, cy - 14 * d, cl + chip, cy + 14 * d, 14 * d, fade(text, .08f)); float m = cl + 2 * d + (chip / 2 - 2 * d) * drive.v; box(c, m, cy - 12 * d, m + chip / 2, cy + 12 * d, 12 * d, accent); int onAccent = light(accent) ? 0xFF111214 : 0xFFFFFFFF; write(c, String.valueOf(I18n.cs("Parked")), cl + chip * .26f, cy, 11 * d, mix(onAccent, soft, drive.in()), true, 1); write(c, String.valueOf(I18n.cs("Driving")), cl + chip * .74f, cy, 11 * d, mix(soft, onAccent, drive.in()), true, 1);
        c.save(); clip.rewind(); r.set(0, t, w, t + TRAY * d); clip.addRoundRect(r, 24 * d, 24 * d, Path.Direction.CW); c.clipPath(clip); int n = 0;
        for (Spot s : spots.get(STRIP)) { float x = (s.x.v - scroll[STRIP]) * d; if (x < -40 * d || x > w + 40 * d) { if (s.wait <= 0 && s.in.to == 1) s.in.snap(1); continue; } n++; float a = Math.min(1, s.in.in() * 1.4f) * (power.to == 1 ? 1 : .4f), size = 46 * d * (.6f + .4f * s.in.v) * (1 - .1f * s.press.v), y = t + 74 * d; if (a <= .01f) continue; if (s.gap) { line.setColor(fade(accent, a * .8f)); line.setStrokeWidth(1.6f * d); c.drawCircle(x, y, size / 2 - d, line); continue; } icon(c, s.app, x, y, size, a); write(c, cut(s.app, true), x, y + 34 * d, 10.5f * d, fade(text, a * .85f), false, 1); }
        if (n == 0 && count(STRIP) == 0) { float y = t + 78 * d; line.setColor(fade(soft, .45f)); line.setStrokeWidth(1.4f * d); r.set(16 * d, t + 50 * d, w - 16 * d, t + (TRAY - 14) * d); line.setPathEffect(new android.graphics.DashPathEffect(new float[]{7 * d, 6 * d}, 0)); c.drawRoundRect(r, 18 * d, 18 * d, line); line.setPathEffect(null); path.rewind(); path.moveTo(w / 2, y - 9 * d); path.lineTo(w / 2, y + 7 * d); path.moveTo(w / 2 - 6 * d, y + d); path.lineTo(w / 2, y + 7 * d); path.lineTo(w / 2 + 6 * d, y + d); c.drawPath(path, line); }
        c.restore();
    }

    private final AutoPairs.Bin bin=new AutoPairs.Bin(this);
    private App held; private int from, to; private float hx, hy, dx, dy, startScroll, startSlide; private int mode; private float fx, fy, fs; private Spot pressed; private int pressedAt, listAt; private VelocityTracker speed; private final Runnable hold = this::lift;
    private static final int NONE = 0, WAIT = 1, LIST = 2, TRAYS = 3, SWIPE = 4, DRAG = 5, TAB = 6, KEYS = 7, CUT = 8;
    private float ux(float x) { return (x - lx) / k; } private float uy(float y) { return (y - top - b) / k; }
    private boolean onScreen(float x, float y) { return y > top - 4 * d && y < top + H * k + 2 * b + 4 * d; }
    private Spot under(int place, float x, float y) {
        for (Spot s : spots.get(place)) if (s.in.to == 1 && !s.gap) { if (place == STRIP) { if (Math.abs((s.x.v - scroll[STRIP]) * d - x) < SLOT / 2 * d && y > strip + 46 * d) return s; } else if (place == DOCK) { if (Math.abs(s.x.v - ux(x)) < 20 && Math.abs(s.y.v - uy(y)) < 18) return s; } else if (Math.abs(s.x.v - ux(x)) < 46 && Math.abs(head(place) + s.y.v + 10 - scroll[place] - uy(y)) < 44 && uy(y) > head(place) - 8 && uy(y) < H - FOOT) return s; } return null;
    }
    private void press(Spot s) { if (pressed != null) pressed.press.to = 0; pressed = s; if (s != null) s.press.to = 1; kick(); }
    private void block(boolean yes) { if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(yes); }
    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY(); int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (!onScreen(x, y) && (away() > .3f || y < strip)) return false; main.removeCallbacks(intro); main.removeCallbacks(mirror); started = true; flinging = -1; dx = x; dy = y; mode = WAIT; if (speed != null) speed.recycle(); speed = VelocityTracker.obtain(); speed.addMovement(e); press(null);
                if (power.to == 0) return true;
                if (onScreen(x, y)) {
                    float u = ux(x), v = uy(y);
                    if (scene == BOARD || (open.to == 1 && shown != null && carBoard.isOpen())) {
                        carBoard.setArea(RAIL, 4, W, H - FOOT, .72f);
                        if (carBoard.isOpen() && carBoard.onTouch(MotionEvent.ACTION_DOWN, u, v)) {
                            boardTouched = true; mode = KEYS; block(true); kick(); return true;
                        }
                        if (scene == BOARD) {
                            if (!previewTyped.isEmpty() && v >= 10 && v <= 52 && u >= W - 48 && u <= W - 10) {
                                previewTyped = ""; performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); kick(); return true;
                            }
                            if (!carBoard.isOpen()) { carBoard.open(AppMotion.enabled(getContext())); kick(); }
                            return true;
                        }
                    }
                    if (open.to == 1 && shown != null && shown.kind == DUO && onCut(u, v)) { mode = CUT; cutFrom = (sideways() ? u : v) - middle(); cutting = true; block(true); performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); kick(); return true; }
                    if (open.to == 0 && under(DOCK, x, y) != null) { pressedAt = DOCK; press(under(DOCK, x, y)); } else if (open.to == 1 && shown != null && shown.key.equals(CALLS)) { pressedAt = PEOPLE; press(under(PEOPLE, x, y)); if (most(PEOPLE) > 0) block(true); } else if (list.to == 1 && open.to == 0) { pressedAt = tab; press(under(tab, x, y)); if (most(tab) > 0) block(true); }
                } else { pressedAt = STRIP; press(under(STRIP, x, y)); }
                if (pressed != null && pressed.app != ADD || onTab(x, y) >= 0) main.postDelayed(hold, 270); return true;
            case MotionEvent.ACTION_MOVE:
                if (speed != null) speed.addMovement(e);
                if (mode == WAIT && Math.hypot(x - dx, y - dy) > slop) {
                    main.removeCallbacks(hold); press(null); boolean flat = Math.abs(x - dx) > Math.abs(y - dy); boolean screen = onScreen(dx, dy); mode = NONE;
                    if (power.to == 0) { } else if (!screen && flat && most(STRIP) > 0) { mode = TRAYS; startScroll = scroll[STRIP]; block(true); }
                    else if (screen && open.to == 1 && shown != null && shown.key.equals(CALLS)) { if (!flat && most(PEOPLE) > 0) { mode = LIST; listAt = PEOPLE; startScroll = scroll[PEOPLE]; block(true); } }
                    else if (screen && list.to == 1 && open.to == 0) { if (flat && tabs.to == 1) { mode = SWIPE; startSlide = slide.v; block(true); } else if (!flat && most(tab) > 0 && !(y > dy ? scroll[tab] <= 0 : scroll[tab] >= most(tab))) { mode = LIST; listAt = tab; startScroll = scroll[tab]; block(true); } }
                    if (mode == NONE) block(false); dx = x; dy = y;
                }
                if (mode == TRAYS) { scroll[STRIP] = Math.max(0, Math.min(most(STRIP), startScroll - (x - dx) / d)); invalidate(); }
                else if (mode == LIST) { scroll[listAt] = Math.max(0, Math.min(most(listAt), startScroll - (y - dy) / k)); invalidate(); }
                else if (mode == SWIPE) { slide.v = Math.max(-.15f, Math.min(2.15f, startSlide - (x - dx) / k / (right() - RAIL))); slide.to = slide.v; slide.s = 0; invalidate(); }
                else if (mode == DRAG) { hx = x; hy = y; aim(); invalidate(); }
                else if (mode == CUT) { float[] f = frame(); float room = (sideways() ? f[2] - f[0] : f[3] - f[1]) - GAP, share = AutoPairs.clamp(((sideways() ? ux(x) - f[0] : uy(y) - f[1]) - cutFrom - GAP / 2) / room), to = share; for (float q : new float[]{1 / 3f, .5f, 2 / 3f}) if (Math.abs(share - q) < .016f) to = q; if (to != share && cut.to != to) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); cut.to = to; if (to == share) cut.snap(to); kick(); }
                else if (mode == TAB) { gx = ux(x); move(); invalidate(); }
                else if (mode == KEYS && boardTouched) {
                    carBoard.onTouch(MotionEvent.ACTION_MOVE, ux(x), uy(y));
                    invalidate(); }
                return true;
            case MotionEvent.ACTION_UP: case MotionEvent.ACTION_CANCEL:
                main.removeCallbacks(hold); boolean up = e.getActionMasked() == MotionEvent.ACTION_UP; if (speed != null) { speed.addMovement(e); speed.computeCurrentVelocity(1000); } float vx = speed == null ? 0 : speed.getXVelocity(), vy = speed == null ? 0 : speed.getYVelocity(); if (speed != null) { speed.recycle(); speed = null; } int was = mode; mode = NONE; block(false); Spot on = pressed; press(null);
                if (was == KEYS && boardTouched) { boardTouched = false; carBoard.onTouch(e.getActionMasked(), ux(x), uy(y)); } else if (was == CUT) { cutting = false; duo.at = cut.to; keepDuo(); } else if (was == DRAG) { hx=x; hy=y; drop(up); } else if (was == TAB) place(up); else if (was == SWIPE) { float at = slide.v - vx / k / (right() - RAIL) * .18f; int near = row.get(Math.max(0, Math.min(2, Math.round(at)))); if (near != tab) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); tab = -1; slide.s = -vx / k / (right() - RAIL); go(near); }
                else if (was == TRAYS) throwIt(STRIP, -vx / d); else if (was == LIST) throwIt(listAt, -vy / k); else if (was == WAIT && up) tap(x, y, on); kick(); return true;
        }
        return super.onTouchEvent(e);
    }
    private void throwIt(int place, float speed) { if (Math.abs(speed) < 60) return; flinging = place; int m = Math.round(most(place) * 100), at = Math.round(scroll[place] * 100), v = Math.round(speed * 100); if (place == STRIP) fling.fling(at, 0, v, 0, 0, m, 0, 0); else fling.fling(0, at, 0, v, 0, 0, 0, m); kick(); }

    private int onTab(float x, float y) { if (tabs.to == 0 || list.to == 0 || open.to == 1 || !onScreen(x, y)) return -1; float u = ux(x), v = uy(y); if (v > 60 || v < 0 || u < RAIL + 6 || u > right() - 6) return -1; return row.get(Math.max(0, Math.min(2, (int) ((u - RAIL - 6) / ((right() - RAIL - 12) / 3))))); }
    private void lift() {
        if (mode != WAIT) return; int t = pressed == null ? onTab(dx, dy) : -1; if (t >= 0) { if (!page.allowed(AutoOrder.TABS)) { mode = NONE; page.locked(); return; } block(true); mode = TAB; grab = t; gx = ux(dx); grabUp.to = 1; tabsBefore = new ArrayList<Integer>(row); performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); kick(); return; } if (pressed == null) return;
        App a = pressed.app; if (pressedAt == DOCK) { performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); press(null); mode = NONE; if (!pinning) page.open(PINS); return; } if ((a == MIRROR || a.kind == DUO) && pressedAt != MINE || pressedAt == STRIP && tab == ALL) { performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); return; }
        block(true); mode = DRAG; held = a; if (a.kind==DUO) bin.begin(getWidth()/2f, strip+74*d, 52*d); from = pressedAt; to = from; hx = dx; hy = dy; before = ids(lists.get(from)); slotAt = from == CAR && tabs.to == 1 || from == MINE || from == PEOPLE ? before.indexOf(id(a)) : -1; lift.snap(0); lift.to = 1; press(null); dirty = true; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); kick();
    }
    private ArrayList<Integer> tabsBefore;

    private void move() { if (grab < 0) return; float step = (right() - RAIL - 12) / 3; int at = Math.max(0, Math.min(2, (int) Math.floor((gx - RAIL - 6) / step))); if (row.indexOf(grab) == at) return; row.remove(Integer.valueOf(grab)); row.add(at, grab); seats(); performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); kick(); }
    private void place(boolean up) {
        int was = grab; if (was < 0) return; float step = (right() - RAIL - 12) / 3; seat[was].v = (gx - RAIL - 6) / step - .5f; grab = -1; grabUp.to = 0; if (!up) { row.clear(); row.addAll(tabsBefore); } seats(); if (row.equals(tabsBefore)) return; performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); ArrayList<String> now = new ArrayList<String>(); for (int t : row) now.add(AutoOrder.USUAL[t]); saveList(AutoOrder.TABS, now);
        if (!row.get(0).equals(tabsBefore.get(0))) say(row.get(0) == CAR ? "Car apps opens first" : row.get(0) == MINE ? "My apps opens first" : "All apps opens first");
    }

    private int wantAt = -1; private long wantSince;
    private void aim() {
        if (held.kind==DUO) {
            bin.hover(bin.hit(hx,hy));
            if (!onScreen(hx,hy)) { wantAt=-1; slotAt=before.indexOf(id(held)); dirty=true; kick(); return; }
        }
        boolean screen = onScreen(hx, hy); int now = from == PEOPLE || held == MIRROR || held.kind == DUO ? from : from == STRIP ? screen ? tab : STRIP : from == ALL ? hy > strip - 6 * d ? STRIP : ALL : screen ? from : STRIP;
        int at = now == PEOPLE || now == MINE || now == CAR && tabs.to == 1 ? slot(now, ux(hx), uy(hy - 10 * d)) : -1; if (at >= 0 && now != to) { List<App> l = lists.get(now); if (l != null && !l.contains(held) && at == l.size() - 1 && uy(hy) > head(now) - scroll[now] + (l.size() - 1) / columns(now) * ROW) at = l.size(); }
        Spot on = now == MINE && from != ALL && held.kind != DUO && held != MIRROR ? closest() : null; if (on != near) { near = on; nearSince = android.os.SystemClock.uptimeMillis(); if (on != null) mixed(on.app); if (on == null && join != null) { join = null; melt.to = 0; dirty = true; kick(); } }
        if (on != null) { wantAt = -1; if (join == null) kick(); else sides(); return; } long time = android.os.SystemClock.uptimeMillis(); if (now == to && at != slotAt && now != PEOPLE) { if (at != wantAt) { wantAt = at; wantSince = time; kick(); return; } if (time - wantSince < 170) { kick(); return; } } wantAt = -1;
        if (now != to || at != slotAt) { to = now; slotAt = at; dirty = true; performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); kick(); }
    }
    private void drop(boolean up) {
        App a = held; if (a == null) return;
        if (a.kind==DUO) {
            boolean hit=up && bin.hit(hx,hy), removed=false;
            if (hit) {
                AutoPairs.Pair p=AutoPairs.by(AutoPairs.read(getContext()),a.key);
                if (!page.allowed(AutoPairs.KEY)) page.locked();
                else if (p!=null && p.a.equals(a.pair[0]) && p.b.equals(a.pair[1])) removed=AutoPairs.discard(p);
                if (removed) { held=null; slotAt=wantAt=-1; near=join=null; lift.to=0; dirty=true; read(); duos(AutoPairs.read(getContext())); kick(); }
            }
            bin.finish(removed);
            if (removed) return;
            if (!onScreen(hx,hy) || hit) up=false;
        }
        if (up && join != null) { together(a, join); return; } if (up && wantAt >= 0) { slotAt = wantAt; dirty = true; } wantAt = -1; near = join = null; melt.to = 0; int at = up ? to : from; boolean moved = at != from, in = from == STRIP || from == ALL; ArrayList<String> now = null; if (up && slotAt >= 0 && (at == CAR || at == MINE || at == PEOPLE)) { sync(); now = ids(lists.get(at)); } if (moved && !change(a, in)) { at = from; moved = false; now = null; } if (moved) performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        if (now != null && (moved || !now.equals(before))) { String key = at == CAR ? AutoOrder.CAR : at == MINE ? AutoOrder.MINE : AutoOrder.PEOPLE; if (page.allowed(key)) { orders.put(at, now); saveList(key, now); } else if (!moved) page.locked(); }
        to = at; held = null; slotAt = -1; dirty = true; lift.to = 0; fly(a, at, hx, hy - 10 * d * lift.v, 46 * d * (1 + .28f * lift.v));
    }
    private void fly(App a, int place, float x, float y, float size) {
        sync(); Spot s = null; for (Spot o : spots.get(place)) if (o.app == a) s = o; if (s == null) return; if (place != ALL) { s.gap = true; s.in.v = Math.max(s.in.v, .4f); } Flight f = new Flight(); f.app = a; f.place = place; f.spot = s; f.x = x; f.y = y; f.size = size; f.p.to = 1; flights.add(f);
        if (place < STRIP) { float over = s.y.to + 50 - (H - FOOT - head()) - scroll[place], under = s.y.to - 40 - scroll[place]; if (over > 0) scroll[place] = Math.min(most(place), scroll[place] + over); else if (under < 0) scroll[place] = Math.max(0, scroll[place] + under); } kick();
    }
    private void start(Spot s) { show(s.app, s.x.v, head() + s.y.v - scroll[tab]); }
    private void show(App a, float x, float y) { shown = a; if (a.kind == DUO) { AutoPairs.Pair p = AutoPairs.by(AutoPairs.read(getContext()), a.key); if (p != null) { duo = p; cut.snap(p.at); swap.snap(0); side0 = -1; } } ox = x; oy = y; turn.snap(0); keys.snap(0); lay.snap(a.kind == DUO || a == MIRROR || a.guides || AutoAny.own(a.key) || tab == CAR || wide.contains(a.key) || upright(a) == 0 ? 1 : 0); if (a.key.equals(CALLS)) contacts(); open.v = Math.max(0, open.v); open.to = 1; kick(); }

    private void tap(float x, float y, Spot s) {
        if (power.to == 0) return; playSoundEffect(android.view.SoundEffectConstants.CLICK);
        if (!onScreen(x, y)) {
            if (y < strip + 46 * d) { if (x > getWidth() - 116 * d) park(); return; } if (s == null) return;
            if (tab == ALL) { list.to = 1; open.to = 0; go(MINE); return; }
            float px = (s.x.v - scroll[STRIP]) * d, py = strip + 74 * d; if (!change(s.app, true)) return; list.to = 1; open.to = 0; performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); fly(s.app, tab, px, py, 46 * d); return;
        }
        float u = ux(x), v = uy(y);
        if (open.to == 1 && shown != null) {
            if (low ? v > H - FOOT && u < 90 : u < RAIL + 12 && (v < 60 || v > H - 60)) { if (scene == SPLIT) return; open.to = 0; keys.to = 0; carBoard.close(AppMotion.enabled(getContext())); return; }
            if (shown.kind == DUO) { half(u, v); return; }
            if (shown != MIRROR) { if (!shown.guides && !shown.key.equals(CALLS)) { if (carBoard.isOpen()) { keys.to = 0; carBoard.close(AppMotion.enabled(getContext())); } else { keys.to = 1; carBoard.open(AppMotion.enabled(getContext())); } } return; }
            int i = -1; for (int j = 0; j < 4; j++) if (Math.hypot(u - buttonX(j), v - buttonY(j)) < 32) i = j; if (i >= 0) { if (i == 3) { turn.to = 1 - turn.to; performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); } else if (i == 0 || i == 1) turn.to = 0; } return;
        }
        if (s != null && pressedAt == DOCK) { if (drive.to == 1 && !s.app.guides && !AutoAny.own(s.app.key) && upright(s.app) >= 0 && sPhone != null && sPhone.contains(s.app)) { say("Opens when you're parked"); return; } show(s.app, s.x.v, s.y.v); return; }
        if (low ? v > H - FOOT && u < 44 : u < RAIL + 4 && v > H - 56) { if (scene == CARD) return; if (list.to == 0) first(); list.to = 1 - list.to; performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); return; } if (low ? v > H - FOOT : u < RAIL + 4) return;
        if (list.to == 0) { boolean on = low ? v > H - FOOT - 96 && u > W / 2 : u > W - 176 - 12 && v < H - 12 - (look.to == 1 ? 102 : 0); if (on) { if (scene == USUAL) page.open(CARDS); return; } if (scene == CARD) return; first(); list.to = 1; return; }
        if (tabs.to == 1 && v < 60 && u < right()) { int i = row.get(Math.max(0, Math.min(2, (int) ((u - RAIL - 6) / ((right() - RAIL - 12) / 3))))); if (i != tab) performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); go(i); return; }
        if (u > right()) { list.to = 0; return; } if (s == null) return;
        if (s.app == ADD) { page.choose(AutoAny.MINE); return; }
        if (drive.to == 1 && tab != CAR && !s.app.guides && !AutoAny.own(s.app.key)) { say("Opens when you're parked"); return; } start(s);
    }

    private void park() {
        drive.to = 1 - drive.to; performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        if (drive.to == 1) { if (open.to == 1 && shown != null && !shown.guides && !AutoAny.own(shown.key) && tab != CAR) { open.to = 0; say("Closed while you drive"); } if (open.to == 0) list.to = 0; } else if (open.to == 0) { first(); list.to = 1; }
    }
}
