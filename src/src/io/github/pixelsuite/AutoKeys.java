package io.github.pixelsuite;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import android.inputmethodservice.InputMethodService;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.SparseArray;
import android.view.Display;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.SurfaceControl;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.InputConnection;
import android.widget.FrameLayout;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;

final class AutoKeys {
    private AutoKeys() {}
    static final String SIZE = "pixelsuite_x_auto_keys", HEIGHT = "pixelsuite_x_auto_keys_height",
            STYLE = "pixelsuite_x_auto_keys_style", HEALTH = "AutoKeys";
    static final int USUAL = CarBoardConfig.DEF_W;
    static final float MOST = CarBoardConfig.MAX_W, LEAST = CarBoardConfig.MIN_W,
            LOW = CarBoardConfig.MIN_H, HIGH = CarBoardConfig.MAX_H;
    private static final String TAG = "AutoKeys", NATIVE = "NativeDisplay:", BOARD_TAG = "ps_car_board_host";
    private static final String FIELD = "io.github.pixelsuite.AUTO_FIELD";

    private static final class Keys {
        int id; Object display; final Rect full = new Rect();
        int wide, high, top;
        SurfaceControl all, buffer;
        boolean seen, covers, carBoard;
        float dp;
        Object ears;
        final Rect field = new Rect();
        final Rect boardRect = new Rect();
        boolean out, other;
        long down, asked, felt;
    }

    private static final SparseArray<Keys> sKeys = new SparseArray<Keys>();
    private static Handler sHand;
    private static Field sSource, sWin, sFrame, sContainer, sSurface;
    private static Method sAgain, sMatrix, sPosition, sCrop, sRound;
    private static volatile boolean sTells;

    static int saved(Context c) {
        try { return Math.max(0, Math.min(100, Settings.Secure.getInt(c.getContentResolver(), SIZE, USUAL))); }
        catch (Throwable t) { return USUAL; }
    }

    static int savedHeight(Context c) {
        try { return Math.max(0, Math.min(100, Settings.Secure.getInt(c.getContentResolver(), HEIGHT, CarBoardConfig.DEF_H))); }
        catch (Throwable ignored) { return CarBoardConfig.DEF_H; }
    }

    static void start(final Context c, final ClassLoader cl) {
        try {
            Class<?> base = Class.forName("com.android.server.wm.InsetsSourceProvider", false, cl);
            final Class<?> ime = Class.forName("com.android.server.wm.ImeInsetsSourceProvider", false, cl);
            sSource = field(base, "mSource");
            sWin = field(base, "mWin|mWindowContainer");
            sFrame = field(base, "mSourceFrame");
            sContainer = field(Class.forName("com.android.server.wm.DisplayContent", false, cl), "mImeContainer|mImeWindowsContainer|mImeWindowsContainers");
            sSurface = field(Class.forName("com.android.server.wm.WindowContainer", false, cl), "mSurfaceControl");
            sAgain = base.getDeclaredMethod("updateSourceFrameForServerVisibility");
            sAgain.setAccessible(true);
            sHand = new Handler((Looper) Xp.callMethod(Xp.callStaticMethod(Class.forName("com.android.server.UiThread", false, cl), "getHandler"), "getLooper"));

            int n = Xp.hookAllMethods(base, "updateSourceFrame", new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    if (p.thisObject.getClass() != ime) return;
                    try { place(p.thisObject); } catch (Throwable t) { Health.problem(HEALTH, "Size", "Car keyboard layout: " + t); }
                }
            }).size();
            int m = Xp.hookAllMethods(base, "updateVisibility", new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    if (p.thisObject.getClass() != ime) return;
                    try { seen(p.thisObject); } catch (Throwable t) { Health.problem(HEALTH, "Draggers", "Car keyboard visibility: " + t); }
                }
            }).size();
            if (n == 0 || m == 0) throw new IllegalStateException("the keyboard's place changed (" + n + ", " + m + ")");

            android.database.ContentObserver obs = new android.database.ContentObserver(sHand) {
                @Override public void onChange(boolean self) { again(); }
            };
            for (String key : new String[]{SIZE, HEIGHT, STYLE}) {
                c.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(key), false, obs);
            }
            c.registerReceiver(new android.content.BroadcastReceiver() {
                @Override public void onReceive(Context x, android.content.Intent i) {
                    try { field(i); } catch (Throwable t) { Health.problem(HEALTH, "Field", String.valueOf(t)); }
                }
            }, new android.content.IntentFilter(FIELD), null, sHand, 2);
            Health.placed();
        } catch (Throwable t) {
            Health.problem(HEALTH, "Size", "The keyboard fills your car's screen: this Android changed: " + t);
        }
        locked(cl); awake(cl); kept(cl);
    }

    private static void locked(ClassLoader cl) {
        try {
            Class<?> policy = Class.forName("com.android.server.wm.DisplayPolicy", false, cl); int n = 0;
            for (String m : new String[]{"shouldImeBeHiddenByKeyguard", "shouldBeHiddenByKeyguard"}) if (has(policy, m)) n += Xp.hookAllMethods(policy, m, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { try {
                Object win = p.args[0]; if (win == null || ((WindowManager.LayoutParams) Xp.getObjectField(win, "mAttrs")).type != 2011 || !inCar(Xp.callMethod(win, "getDisplayContent"))) return; p.setResult(false); if (!sLocked) { sLocked = true; Health.solved(HEALTH, "Locked phone"); }
            } catch (Throwable t) { Health.problem(HEALTH, "Locked phone", "While your phone is locked, no keyboard comes in your car: " + t); } } }).size();
            if (n == 0) throw new NoSuchMethodException("shouldImeBeHiddenByKeyguard");
        } catch (Throwable t) { Health.problem(HEALTH, "Locked phone", "While your phone is locked, no keyboard comes in your car: this Android changed: " + t); }
    }
    private static boolean sLocked, sForced;
    private static boolean has(Class<?> c, String name) { for (Method m : c.getDeclaredMethods()) if (m.getName().equals(name)) return true; return false; }

    private static void awake(ClassLoader cl) {
        try {
            Class<?> service = Class.forName("com.android.server.inputmethod.InputMethodManagerService", false, cl);
            int a = Xp.hookAllMethods(service, "handleSetInteractive", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { try {
                if (!Boolean.FALSE.equals(p.args[0])) return; Object user = Xp.callMethod(p.thisObject, "getUserData", Xp.getObjectField(p.thisObject, "mCurrentImeUserId")), app = user == null ? null : Xp.getObjectField(user, "mCurClient"); if (app != null && inCar(app)) { p.setResult(null); Health.solved(HEALTH, "Dark phone"); }
            } catch (Throwable t) { Health.problem(HEALTH, "Dark phone", "With your phone's screen off, what you type in your car can get lost: " + t); } } }).size();
            int b = Xp.hookAllMethods(service, "prepareClientSwitchLocked", new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) { try { if (Boolean.TRUE.equals(Xp.getObjectField(p.thisObject, "mIsInteractive")) || !inCar(p.args[0])) return; Xp.setObjectField(p.thisObject, "mIsInteractive", true); sForced = true; } catch (Throwable t) { Health.problem(HEALTH, "Dark phone", "With your phone's screen off, what you type in your car can get lost: " + t); } }
                @Override protected void afterHookedMethod(Xp.Param p) { if (!sForced) return; sForced = false; Xp.setObjectField(p.thisObject, "mIsInteractive", false); Health.solved(HEALTH, "Dark phone"); }
            }).size();
            if (a == 0 || b == 0) throw new NoSuchMethodException(a + ", " + b);
        } catch (Throwable t) { Health.problem(HEALTH, "Dark phone", "With your phone's screen off, what you type in your car can get lost: this Android changed: " + t); }
    }

    private static void kept(ClassLoader cl) {
        try {
            Class<?> service = Class.forName("com.android.server.inputmethod.InputMethodManagerService", false, cl); int n = 0;
            for (String m : new String[]{"computeCurrentDeviceImeIdLocked", "computeCurrentDeviceMethodIdLocked"}) if (has(service, m)) n += Xp.hookAllMethods(service, m, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { try {
                if (p.getResult() != null || p.args.length < 2 || !(p.args[0] instanceof String) || (Integer) Xp.callMethod(Xp.callMethod(p.thisObject, "getInputMethodBindingController", p.args[1]), "getDeviceId") != 0) return; p.setResult(p.args[0]); Health.solved(HEALTH, "Phone and car");
            } catch (Throwable t) { Health.problem(HEALTH, "Phone and car", "After you touch your phone, the keyboard doesn't come back in your car: " + t); } } }).size();
            if (n == 0) throw new NoSuchMethodException("computeCurrentDeviceImeIdLocked");
        } catch (Throwable t) { Health.problem(HEALTH, "Phone and car", "After you touch your phone, the keyboard doesn't come back in your car: this Android changed: " + t); }
    }

    private static boolean inCar(Object x) throws Exception {
        if (x == null || !PixelKit.sMember) return false;
        if (x.getClass().getName().endsWith(".DisplayContent")) {
            return (Integer) Xp.callMethod(x, "getDisplayId") != Display.DEFAULT_DISPLAY
                && String.valueOf(Xp.getObjectField(Xp.callMethod(x, "getDisplayInfo"), "name")).startsWith(NATIVE);
        }
        int id = ((Number) Xp.getObjectField(x, "mSelfReportedDisplayId")).intValue();
        Display d = id <= 0 ? null : display(id);
        return d != null && String.valueOf(d.getName()).startsWith(NATIVE);
    }

    private static void listen(final Keys k, boolean on) {
        try {
            if (on == (k.ears != null)) return;
            Class<?> type = Class.forName("android.view.WindowManagerPolicyConstants$PointerEventListener");
            if (on) {
                k.ears = java.lang.reflect.Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (me, m, a) -> {
                    if (m.getName().equals("onPointerEvent")) { touch(k, (MotionEvent) a[0]); return null; }
                    return m.getName().equals("hashCode") ? (Object) System.identityHashCode(me)
                        : m.getName().equals("equals") ? (Object) (me == a[0])
                        : m.getName().equals("toString") ? "PixelKeys" : null;
                });
                Xp.callMethod(k.display, "registerPointerEventListener", k.ears);
            } else {
                Object was = k.ears; k.ears = null;
                Xp.callMethod(k.display, "unregisterPointerEventListener", was);
            }
        } catch (Throwable t) {
            if (on) Health.problem(HEALTH, "Tap beside", "A tap behind the keyboard doesn't close it in your car: " + t);
        }
    }

    private static Rect activeBounds(Keys k) {
        if (!k.boardRect.isEmpty()) return k.boardRect;
        CarBoardConfig cfg = CarBoardConfig.read(PixelKit.sContext);
        float w = k.wide * cfg.widthFrac(), h = k.high * cfg.heightFrac();
        float x = k.wide / 2f, b = k.high - 7f * k.dp;
        return new Rect(Math.round(x - w / 2f), Math.round(b - h), Math.round(x + w / 2f), Math.round(b));
    }

    private static void touch(final Keys k, MotionEvent e) {
        int a = e.getActionMasked(); float x = e.getRawX(), y = e.getRawY();
        if (a == MotionEvent.ACTION_DOWN) {
            Rect s = activeBounds(k), app = typing(k);
            int pad = Math.round(26 * k.dp);
            k.down = android.os.SystemClock.uptimeMillis();
            k.other = app != null && !app.contains(Math.round(x), Math.round(y));
            k.out = k.seen
                && !(x > s.left - pad && x < s.right + pad && y > s.top - pad && y < s.bottom + pad)
                && !k.field.contains(Math.round(x), Math.round(y));
            if (k.seen && sTells && s.contains(Math.round(x), Math.round(y))) {
                final long at = k.down;
                sHand.postDelayed(() -> {
                    if (!k.seen) return;
                    if (k.felt >= at - 60) Health.solved(HEALTH, "Keys");
                }, 900);
            }
            return;
        }
        if (!k.out || a != MotionEvent.ACTION_UP) { if (a == MotionEvent.ACTION_CANCEL) k.out = false; return; }
        k.out = false;
        final long down = k.down;
        sHand.postDelayed(() -> {
            if (!k.seen || k.asked > down || k.down != down) return;
            hide(k);
            sHand.postDelayed(() -> {
                if (k.seen && k.asked < down && k.down == down) Health.problem(HEALTH, "Tap beside", "A tap behind the keyboard doesn't close it in your car");
                else if (!k.seen) Health.solved(HEALTH, "Tap beside");
            }, 1500);
        }, k.other ? 1200 : 320);
    }

    private static Rect typing(Keys k) {
        try { Object win = Xp.getObjectField(k.display, "mCurrentFocus"); return win == null ? null : new Rect((Rect) Xp.callMethod(win, "getFrame")); }
        catch (Throwable t) { return null; }
    }

    private static void hide(Keys k) {
        try {
            Object keys = Class.forName("com.android.server.LocalServices").getMethod("getService", Class.class).invoke(null, Class.forName("com.android.server.inputmethod.InputMethodManagerInternal", false, k.display.getClass().getClassLoader()));
            for (Class<?> t = keys.getClass(); t != null; t = t.getSuperclass()) for (Method m : t.getDeclaredMethods()) if (m.getName().equals("hideInputMethod")) { m.setAccessible(true); int n = m.getParameterTypes().length; if (n == 2) m.invoke(keys, 4, k.id); else if (n == 3) m.invoke(keys, 4, k.id, 0); else m.invoke(keys, 4, k.id, 0, null); return; }
            throw new NoSuchMethodException("hideInputMethod");
        } catch (Throwable t) { Health.problem(HEALTH, "Tap beside", "A tap behind the keyboard doesn't close it in your car: " + t); }
    }

    private static void field(android.content.Intent i) {
        String who = Settings.Secure.getString(PixelKit.sContext.getContentResolver(), "default_input_method");
        boolean tells = who != null && who.startsWith(CarBoardLangs.GBOARD_PKG + "/");
        if (tells != sTells) { sTells = tells; again(); }
        int id = i.getIntExtra("display", 0);
        if (id == 0) return;
        Keys k;
        synchronized (sKeys) { k = sKeys.get(id); }
        if (k == null) return;
        if (i.getBooleanExtra("carBoard", false)) k.carBoard = true;
        Rect bRect = i.getParcelableExtra("board");
        if (bRect != null && !bRect.isEmpty()) k.boardRect.set(bRect);
        if (i.getBooleanExtra("felt", false)) { k.felt = android.os.SystemClock.uptimeMillis(); return; }
        Rect at = i.getParcelableExtra("field");
        if (at == null) { k.asked = android.os.SystemClock.uptimeMillis(); k.field.setEmpty(); return; }
        k.field.set(at);
        if (k.covers) return;
        Rect s = activeBounds(k);
        int near = Math.round(6 * k.dp);
        Health.solved(HEALTH, "Field");
        if (at.bottom + near > s.top && at.top < s.bottom && at.right > s.left && at.left < s.right) {
            k.covers = true;
            again();
        }
    }

    private static Object car(Object provider) throws Exception {
        Object win = sWin.get(provider); if (win == null) return null;
        Object d = Xp.callMethod(win, "getDisplayContent");
        if (d == null || (Integer) Xp.callMethod(d, "getDisplayId") == Display.DEFAULT_DISPLAY) return null;
        return String.valueOf(Xp.getObjectField(Xp.callMethod(d, "getDisplayInfo"), "name")).startsWith(NATIVE) ? d : null;
    }

    private static void place(Object provider) throws Exception {
        Object d = car(provider); if (d == null) return;
        Rect now = (Rect) sFrame.get(provider); if (now == null || now.isEmpty() || now.height() < 8) return;
        Rect all = (Rect) Xp.callMethod(d, "getBounds");
        int id = (Integer) Xp.callMethod(d, "getDisplayId");
        Keys k;
        synchronized (sKeys) { k = sKeys.get(id); if (k == null) { k = new Keys(); k.id = id; sKeys.put(id, k); } }
        k.display = d; k.wide = all.width(); k.high = all.height(); k.full.set(now);
        k.dp = ((Integer) Xp.getObjectField(Xp.callMethod(d, "getDisplayInfo"), "logicalDensityDpi")) / 160f;
        Object win = sWin.get(provider);
        k.all = (SurfaceControl) sSurface.get(sContainer.get(d));
        k.buffer = (SurfaceControl) sSurface.get(win);

        String who = Settings.Secure.getString(PixelKit.sContext.getContentResolver(), "default_input_method");
        sTells = who != null && who.startsWith(CarBoardLangs.GBOARD_PKG + "/");

        identity(k);

        Rect active = activeBounds(k);
        int wantTop = (sTells && !k.covers) ? all.bottom : active.top;
        now.top = wantTop;
        sAgain.invoke(provider);
        final Object dc = d;
        if (k.top != wantTop && k.seen) sHand.post(() -> tell(dc));
        k.top = wantTop;
        Health.solved(HEALTH, "Size");
    }

    private static void identity(Keys k) throws Exception {
        if (k.all == null || !valid(k.all)) return;
        Class<?> t = SurfaceControl.Transaction.class;
        if (sMatrix == null) {
            sRound = t.getMethod("setCornerRadius", SurfaceControl.class, float.class);
            sCrop = t.getMethod("setCrop", SurfaceControl.class, Rect.class);
            sPosition = t.getMethod("setPosition", SurfaceControl.class, float.class, float.class);
            sMatrix = t.getMethod("setMatrix", SurfaceControl.class, float.class, float.class, float.class, float.class);
        }
        SurfaceControl.Transaction go = new SurfaceControl.Transaction();
        sMatrix.invoke(go, k.all, 1f, 0f, 0f, 1f);
        sPosition.invoke(go, k.all, 0f, 0f);
        if (k.buffer != null && valid(k.buffer)) {
            sCrop.invoke(go, k.buffer, new Rect(0, 0, k.wide, k.high));
            sRound.invoke(go, k.buffer, 0f);
        }
        go.apply();
    }

    private static boolean valid(SurfaceControl s) { return Boolean.TRUE.equals(Xp.callMethod(s, "isValid")); }

    private static void seen(Object provider) throws Exception {
        Object d = car(provider); if (d == null) return;
        int id = (Integer) Xp.callMethod(d, "getDisplayId");
        final Keys k;
        synchronized (sKeys) { k = sKeys.get(id); }
        if (k == null) return;
        boolean now = Boolean.TRUE.equals(Xp.callMethod(sSource.get(provider), "isVisible"));
        if (now == k.seen) return;
        k.seen = now;
        if (!now) { k.covers = false; k.boardRect.setEmpty(); }
        sHand.post(() -> listen(k, k.seen));
        if (!now) {
            sHand.post(() -> {
                synchronized (sKeys) { if (display(k.id) == null) sKeys.remove(k.id); }
            });
        }
    }

    private static Display display(int id) {
        return ((android.hardware.display.DisplayManager) PixelKit.sContext.getSystemService(Context.DISPLAY_SERVICE)).getDisplay(id);
    }

    private static void tell(Object display) {
        try {
            synchronized (Xp.getObjectField(Xp.getObjectField(display, "mWmService"), "mGlobalLock")) {
                Xp.callMethod(Xp.callMethod(display, "getInsetsStateController"), "notifyInsetsChanged");
            }
            Health.solved(HEALTH, "Resize");
        } catch (Throwable t) { Health.problem(HEALTH, "Resize", "The app in your car doesn't follow the keyboard's size: " + t); }
    }

    private static void again() {
        try {
            ArrayList<Keys> all = new ArrayList<Keys>();
            synchronized (sKeys) { for (int i = 0; i < sKeys.size(); i++) all.add(sKeys.valueAt(i)); }
            for (Keys k : all) {
                if (k.display == null || display(k.id) == null) continue;
                Object wm = Xp.getObjectField(k.display, "mWmService");
                synchronized (Xp.getObjectField(wm, "mGlobalLock")) {
                    Xp.callMethod(k.display, "setLayoutNeeded");
                    Xp.callMethod(Xp.getObjectField(wm, "mWindowPlacerLocked"), "requestTraversal");
                }
            }
        } catch (Throwable t) { Health.problem(HEALTH, "Resize", "The app in your car doesn't follow the keyboard's size: " + t); }
    }

    private static Field field(Class<?> c, String names) throws NoSuchFieldException {
        for (String n : names.split("\\|")) for (Class<?> x = c; x != null; x = x.getSuperclass()) try {
            Field f = x.getDeclaredField(n); f.setAccessible(true); return f;
        } catch (NoSuchFieldException ignored) { }
        throw new NoSuchFieldException(names);
    }

    private static java.lang.ref.WeakReference<InputMethodService> sAsked;
    private static java.lang.ref.WeakReference<CarBoardView> sCarBoard;
    private static final java.util.HashSet<Class<?>> sHookedIms = new java.util.HashSet<Class<?>>();
    private static int sOn;

    static void gboard(final ClassLoader cl) {
        try {
            final Class<?> service = InputMethodService.class;
            for (final String m : new String[]{"doStartInput", "showWindow", "onStartInputView", "onWindowShown"}) {
                Xp.hookAllMethods(service, m, new Xp.Callback() {
                    @Override protected void afterHookedMethod(Xp.Param p) {
                        InputMethodService s = (InputMethodService) p.thisObject;
                        hookImsSubclass(s.getClass());
                        syncService(s, !"onWindowShown".equals(m));
                    }
                });
            }
            Xp.hookAllMethods(service, "onWindowHidden", new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    InputMethodService s = (InputMethodService) p.thisObject;
                    if (isCarDisplay(s) != null) {
                        CarBoardView bv = sCarBoard == null ? null : sCarBoard.get();
                        if (bv != null) bv.closeImmediate();
                    } else {
                        detachCarBoard(s);
                    }
                }
            });
            Xp.hookAllMethods(service, "onFinishInputView", new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    InputMethodService s = (InputMethodService) p.thisObject;
                    if (isCarDisplay(s) == null) detachCarBoard(s);
                }
            });
            Xp.hookAllMethods(service, "onComputeInsets", new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    InputMethodService s = (InputMethodService) p.thisObject;
                    hookImsSubclass(s.getClass());
                    applyCarInsets(s, (InputMethodService.Insets) p.args[0]);
                }
            });
            Xp.hookAllMethods(Class.forName("android.inputmethodservice.InputMethodService$InputMethodSessionImpl"), "updateCursorAnchorInfo", new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) {
                    try {
                        if (sAsked != null && p.args.length > 0 && p.args[0] instanceof android.view.inputmethod.CursorAnchorInfo) {
                            answer((android.view.inputmethod.CursorAnchorInfo) p.args[0]);
                        }
                    } catch (Throwable t) { Health.problem(HEALTH, "Field", "Car keyboard field tracking: " + t); }
                }
            });
        } catch (Throwable t) {
            Health.problem(HEALTH, "Car board", "Car keyboard hook failed in Gboard: " + t);
        }
    }

    private static void hookImsSubclass(Class<?> cls) {
        for (Class<?> c = cls; c != null && c != InputMethodService.class && InputMethodService.class.isAssignableFrom(c); c = c.getSuperclass()) {
            if (!sHookedIms.add(c)) continue;
            try {
                Method m = c.getDeclaredMethod("onComputeInsets", InputMethodService.Insets.class);
                Xp.hookMethod(m, new Xp.Callback() {
                    @Override protected void afterHookedMethod(Xp.Param p) {
                        applyCarInsets((InputMethodService) p.thisObject, (InputMethodService.Insets) p.args[0]);
                    }
                });
            } catch (NoSuchMethodException ignored) { }
            for (Method m : c.getDeclaredMethods()) {
                final String name = m.getName();
                if ("onStartInputView".equals(name) || "onWindowShown".equals(name) || "showWindow".equals(name)) {
                    Xp.hookMethod(m, new Xp.Callback() {
                        @Override protected void afterHookedMethod(Xp.Param p) {
                            syncService((InputMethodService) p.thisObject, !"onWindowShown".equals(name));
                        }
                    });
                }
            }
        }
    }

    private static void applyCarInsets(InputMethodService s, InputMethodService.Insets out) {
        if (s == null || out == null) return;
        try {
            Display d = isCarDisplay(s);
            if (d == null) return;
            CarBoardView bv = sCarBoard == null ? null : sCarBoard.get();
            if (bv == null || !bv.isAttachedToWindow()) return;
            Window win = s.getWindow() == null ? null : s.getWindow().getWindow();
            ViewGroup decor = win == null ? null : (ViewGroup) win.getDecorView();
            if (decor != null) hideGboardChildren(win, decor, bv);
            int fullW = bv.getWidth() > 0 ? bv.getWidth() : (decor != null && decor.getWidth() > 0 ? decor.getWidth() : d.getMode().getPhysicalWidth());
            int fullH = bv.getHeight() > 0 ? bv.getHeight() : (decor != null && decor.getHeight() > 0 ? decor.getHeight() : d.getMode().getPhysicalHeight());
            if (fullH <= 0 || fullW <= 0) return;
            out.contentTopInsets = fullH;
            out.visibleTopInsets = fullH;
            out.touchableInsets = InputMethodService.Insets.TOUCHABLE_INSETS_REGION;
            bv.fillTouchableRegion(out.touchableRegion, fullW, fullH);
            Health.solved(HEALTH, "Car key coordinates");
        } catch (Throwable t) {
            Health.problem(HEALTH, "Car key coordinates", String.valueOf(t));
        }
    }

    private static Display isCarDisplay(InputMethodService s) {
        if (s == null || !PatronGate.ok(s)) return null;
        Dialog dlg = s.getWindow();
        if (dlg == null || dlg.getWindow() == null) return null;
        View decor = dlg.getWindow().getDecorView();
        Display d = decor == null ? null : decor.getDisplay();
        if (d == null || d.getDisplayId() == Display.DEFAULT_DISPLAY) return null;
        String name = d.getName();
        return name != null && name.startsWith(NATIVE) ? d : null;
    }

    private static void syncService(final InputMethodService s, boolean openBoard) {
        try {
            Display d = isCarDisplay(s);
            if (d == null) {
                sAsked = null;
                detachCarBoard(s);
                return;
            }
            sOn = d.getDisplayId();
            sAsked = new java.lang.ref.WeakReference<InputMethodService>(s);
            Window win = s.getWindow().getWindow();
            ViewGroup decor = (ViewGroup) win.getDecorView();

            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            try { win.setNavigationBarColor(Color.TRANSPARENT); } catch (Throwable ignored) { }
            try { win.setStatusBarColor(Color.TRANSPARENT); } catch (Throwable ignored) { }
            decor.setBackground(null);
            WindowManager.LayoutParams lp = win.getAttributes();
            if (lp.height != ViewGroup.LayoutParams.MATCH_PARENT || lp.width != ViewGroup.LayoutParams.MATCH_PARENT) {
                lp.width = ViewGroup.LayoutParams.MATCH_PARENT;
                lp.height = ViewGroup.LayoutParams.MATCH_PARENT;
                lp.gravity = Gravity.BOTTOM | Gravity.FILL_HORIZONTAL;
                lp.format = PixelFormat.TRANSLUCENT;
                win.setAttributes(lp);
            }

            CarBoardView existing = null;
            for (int i = 0; i < decor.getChildCount(); i++) {
                View ch = decor.getChildAt(i);
                if (BOARD_TAG.equals(ch.getTag()) && ch instanceof CarBoardView) {
                    existing = (CarBoardView) ch;
                }
            }
            hideGboardChildren(win, decor, existing);

            if (existing == null) {
                final java.lang.ref.WeakReference<InputMethodService> ref = new java.lang.ref.WeakReference<InputMethodService>(s);
                existing = new CarBoardView(decor.getContext(), new CarBoardView.Bridge() {
                    @Override public InputConnection connection() {
                        InputMethodService ims = ref.get();
                        return ims == null ? null : ims.getCurrentInputConnection();
                    }
                    @Override public void dismiss() {
                        InputMethodService ims = ref.get();
                        if (ims != null) ims.requestHideSelf(0);
                    }
                    @Override public void boundsChanged(Rect boardPx) {
                        InputMethodService ims = ref.get();
                        if (ims != null) {
                            say(ims, null, boardPx);
                            View dec = ims.getWindow() == null || ims.getWindow().getWindow() == null ? null : ims.getWindow().getWindow().getDecorView();
                            if (dec != null) {
                                dec.forceLayout();
                                dec.requestLayout();
                                dec.invalidate();
                            }
                        }
                    }
                }, false);
                existing.setTag(BOARD_TAG);
                decor.addView(existing, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            } else {
                existing.setVisibility(View.VISIBLE);
                existing.bringToFront();
            }
            sCarBoard = new java.lang.ref.WeakReference<CarBoardView>(existing);
            if (openBoard) existing.open(s.getCurrentInputEditorInfo());
            decor.forceLayout();
            decor.requestLayout();
            say(s, null, existing.currentBounds());
            Health.solved(HEALTH, "Car board");
            Health.solved(HEALTH, "Car letters");
            Health.solved(HEALTH, "Draggers");

            final java.lang.ref.WeakReference<InputMethodService> mine = sAsked;
            for (int wait : new int[]{40, 420}) {
                decor.postDelayed(() -> {
                    InputConnection c = s.getCurrentInputConnection();
                    if (sAsked != mine || c == null) return;
                    try { InputConnection.class.getMethod("requestCursorUpdates", int.class, int.class).invoke(c, 1, 4 | 8); }
                    catch (Throwable t) { c.requestCursorUpdates(1); }
                }, wait);
            }
        } catch (Throwable t) {
            Health.problem(HEALTH, "Car board", "Could not attach car keyboard in Gboard: " + t);
        }
    }

    private static void hideGboardChildren(Window win, ViewGroup decor, CarBoardView keep) {
        if (decor.getBackground() != null) decor.setBackground(null);
        for (int i = 0; i < decor.getChildCount(); i++) {
            View ch = decor.getChildAt(i);
            if (ch == keep || BOARD_TAG.equals(ch.getTag())) continue;
            if (ch.getVisibility() != View.INVISIBLE) ch.setVisibility(View.INVISIBLE);
            if (ch.getAlpha() != 0f) ch.setAlpha(0f);
        }
    }

    private static void detachCarBoard(InputMethodService s) {
        if (s == null || s.getWindow() == null || s.getWindow().getWindow() == null) return;
        try {
            Window win = s.getWindow().getWindow();
            ViewGroup decor = (ViewGroup) win.getDecorView();
            boolean removed = false;
            for (int i = decor.getChildCount() - 1; i >= 0; i--) {
                View ch = decor.getChildAt(i);
                if (BOARD_TAG.equals(ch.getTag())) {
                    if (ch instanceof CarBoardView) ((CarBoardView) ch).closeImmediate();
                    decor.removeViewAt(i);
                    removed = true;
                } else {
                    if (ch.getVisibility() != View.VISIBLE) ch.setVisibility(View.VISIBLE);
                    if (ch.getAlpha() != 1f) ch.setAlpha(1f);
                }
            }
            if (removed) {
                WindowManager.LayoutParams lp = win.getAttributes();
                if (lp.height == ViewGroup.LayoutParams.MATCH_PARENT) {
                    lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                    win.setAttributes(lp);
                }
            }
        } catch (Throwable ignored) { }
    }

    private static void answer(android.view.inputmethod.CursorAnchorInfo i) throws Exception {
        InputMethodService s = sAsked == null ? null : sAsked.get(); if (s == null) return;
        RectF at = null; Object box = i.getClass().getMethod("getEditorBoundsInfo").invoke(i);
        if (box != null) at = (RectF) box.getClass().getMethod("getEditorBounds").invoke(box);
        if (at == null || at.isEmpty()) {
            if (Float.isNaN(i.getInsertionMarkerBottom())) return;
            at = new RectF(i.getInsertionMarkerHorizontal() - 2, i.getInsertionMarkerTop(), i.getInsertionMarkerHorizontal() + 2, i.getInsertionMarkerBottom());
        }
        RectF on = new RectF(at); i.getMatrix().mapRect(on);
        Rect out = new Rect(); on.roundOut(out);
        CarBoardView bv = sCarBoard == null ? null : sCarBoard.get();
        say(s, out, bv == null ? null : bv.currentBounds());
    }

    private static void say(Context c, Rect field, Rect board) {
        android.content.Intent i = new android.content.Intent(FIELD)
            .setPackage("android").addFlags(0x50000000)
            .putExtra("display", sOn).putExtra("carBoard", true);
        if (field != null) i.putExtra("field", field);
        if (board != null && !board.isEmpty()) i.putExtra("board", board);
        c.sendBroadcast(i);
    }
}
