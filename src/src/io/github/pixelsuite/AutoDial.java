package io.github.pixelsuite;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.GridLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

final class AutoDial {
    private AutoDial() {}
    private static final String TAB = "TabModel(title=", PAD = "com.google.android.apps.auto.components.apphost.telecom.dialpad.MaterialStandardDialpadView", CALL = "com.google.android.apps.auto.components.ui.telecom.MaterialUnCallView";
    private static final String PART = "Dial", OPENS = "Dial opens", KEYS = "Dial keys", PHOTO = "Call photo";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final String[][] WORDS = {{"zh", "拨号"}, {"hi", "डायल"}, {"es", "Marcar"}, {"ar", "اتصال"}, {"fr", "Clavier"}, {"pt", "Discar"}, {"ru", "Набор"}, {"bn", "ডায়াল"}, {"id", "Dial"}, {"de", "Wählen"}, {"ja", "ダイヤル"}, {"tr", "Çevir"}, {"fa", "شماره‌گیر"}, {"he", "חיוג"}, {"iw", "חיוג"}, {"in", "Dial"}};
    private static WeakReference<View> sPad; private static View[] sKeys; private static volatile String sWord; private static long sSeen;

    static boolean typing(View over, float x, float y) {
        View pad = sPad == null ? null : sPad.get(); View[] keys = sKeys; if (pad == null || keys == null || !pad.isShown() || pad.getRootView() != over.getRootView()) return false;
        int[] a = new int[2], b = new int[2]; over.getLocationInWindow(b); keys[0].getLocationInWindow(a); float l = a[0], t = a[1]; keys[11].getLocationInWindow(a); return x + b[0] >= l && y + b[1] >= t && x + b[0] <= a[0] + keys[11].getWidth() && y + b[1] <= a[1] + keys[11].getHeight();
    }
    private static String word(Context c) { String l = c.getResources().getConfiguration().getLocales().get(0).getLanguage(); for (String[] w : WORDS) if (w[0].equals(l)) return w[1]; return "Dial"; }
    private static int id(Context c, String type, String name) { return c.getResources().getIdentifier(name, type, AutoAny.CAR); }

    static void start(final Context c, ClassLoader cl) {
        if (PixelKit.value(AutoLook.KEY) == 0) return;
        try {
            final int more = id(c, "string", "tabs_overflow"), icon = id(c, "drawable", "gs_dialpad_vd_theme_24"); if (more == 0 || icon == 0) throw new IllegalStateException("its texts changed");
            Class<?> tab = DexLook.owner(c, cl, TAB); Constructor<?> make = null;
            if (tab != null) for (Constructor<?> k : tab.getDeclaredConstructors()) { Class<?>[] a = k.getParameterTypes(); if (a.length < 5 || a[0] != String.class || a[1] != a[2] || a[3] != Object.class || !a[4].isInterface()) continue; make = k; }
            if (make == null) throw new IllegalStateException("its tabs changed"); final Class<?> run = make.getParameterTypes()[4], look = make.getParameterTypes()[1]; Method from = null;
            for (Method m : look.getDeclaredMethods()) { Class<?>[] a = m.getParameterTypes(); if (Modifier.isStatic(m.getModifiers()) && m.getReturnType() == look && a.length == 2 && a[0] == Context.class && a[1] == int.class) from = m; } if (from == null) throw new IllegalStateException("its icons changed"); from.setAccessible(true);
            final Method image = from;
            Xp.hookMethod(make, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
                try {
                    if (!c.getString(more).equals(p.args[0]) || way(p.args[3], run) == null) return; Object pad = image.invoke(null, c, icon); String w = word(c);
                    sWord = w; p.args[0] = w; p.args[1] = pad; p.args[2] = pad; Health.solved(AutoLook.HEALTH, PART);
                } catch (Throwable t) { Health.problem(AutoLook.HEALTH, PART, "Your car's Phone shows More instead of Dial: " + t); }
            } });
            inside(c, cl); Health.placed(); Health.solved(AutoLook.HEALTH, PART);
        } catch (Throwable t) { Health.problem(AutoLook.HEALTH, PART, "Your car's Phone shows More instead of Dial: this Android Auto changed: " + t.getMessage()); }
    }

    private static Object way(Object list, Class<?> run) throws Exception { if (list == null) return null; for (Field f : list.getClass().getDeclaredFields()) if (f.getType() == run && !Modifier.isStatic(f.getModifiers())) { f.setAccessible(true); return f.get(list); } return null; }
    private static WeakReference<Over> sOver;
    private static void inside(final Context c, ClassLoader cl) throws Exception {
        final Class<?> tabs = Class.forName("com.android.car.libraries.apphost.external.model.GoogleTabTemplate", false, cl), view = Class.forName("com.google.android.apps.auto.components.apphost.view.TemplateView", false, cl), wrap = Class.forName("androidx.car.app.model.TemplateWrapper", false, cl); Method set = null;
        for (Method m : view.getDeclaredMethods()) { Class<?>[] a = m.getParameterTypes(); if (a.length == 2 && a[0] == wrap && a[1] == boolean.class && m.getReturnType() == void.class) set = m; } if (set == null) throw new IllegalStateException("its pages changed"); tabs.getDeclaredMethod("getActiveTabContentId"); id(c, "layout", "cal_material_dialpad");
        Xp.hookMethod(set, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
            Over was = sOver == null ? null : sOver.get(); boolean dial = false;
            try { Object t = p.args[0] == null ? null : Xp.callMethod(p.args[0], "getTemplate"); while (t != null && t.getClass().getSimpleName().equals("LocalWrapperTemplate")) t = Xp.callMethod(t, "getWrapped"); dial = sWord != null && tabs.isInstance(t) && sWord.equals(Xp.callMethod(t, "getActiveTabContentId")); if (dial) { final ViewGroup in = (ViewGroup) p.thisObject; if (was == null || was.in != in || !was.isAttachedToWindow()) { if (was != null) was.end(); was = new Over(in); sOver = new WeakReference<Over>(was); } plain(c, Xp.callMethod(Xp.callMethod(t, "getTabContents"), "getTemplate")); final Over is = was; MAIN.postDelayed(() -> { if (!is.isAttachedToWindow() || sOver == null || sOver.get() != is) return; if (is.pad != null && is.pad.isShown() && is.pad.getHeight() > 0) Health.solved(AutoLook.HEALTH, OPENS); else Health.problem(AutoLook.HEALTH, OPENS, "Dial in your car shows no dialpad"); }, 2500); } }
            catch (Throwable t) { if (was != null && dial) was.end(); Health.problem(AutoLook.HEALTH, OPENS, "Dial in your car shows a list instead of the dialpad: " + (t.getCause() == null ? t : t.getCause())); }
            if (!dial && was != null && was.in == p.thisObject) { was.end(); sOver = null; }
        } });
    }
    private static void plain(Context c, Object list) throws Exception {
        if (!list.getClass().getName().equals("androidx.car.app.model.ListTemplate")) return; Object rows = Xp.callMethod(list, "getSingleList"); if (rows == null) return;
        for (Object row : (java.util.List<?>) Xp.callMethod(rows, "getItems")) { Class<?> k = row.getClass(); for (String n : new String[]{"mTitle", "mImage", "mOnClickDelegate"}) { Field f = k.getDeclaredField(n); f.setAccessible(true); f.set(row, n.equals("mTitle") ? f.getType().getMethod("create", CharSequence.class).invoke(null, " ") : null); } }
    }
    static final class Over extends android.widget.FrameLayout {
        final ViewGroup in; View pad; private Method hide, show; private boolean live; private int look;
        Over(ViewGroup in) throws Exception { super(in.getContext()); this.in = in; make(); View page = in.findViewById(AutoDial.id(in.getContext(), "id", "template_container")); int at = -1; for (int i = 0; i < in.getChildCount(); i++) { View v = in.getChildAt(i); if (v == page || page != null && v instanceof ViewGroup && v.findViewById(page.getId()) == page) at = i; } in.addView(this, at < 0 ? -1 : at + 1, new ViewGroup.LayoutParams(-1, -1)); }
        private static Object car(View v) throws Exception { for (Class<?> k = v.getClass(); k != View.class; k = k.getSuperclass()) for (Field f : k.getDeclaredFields()) if (android.content.MutableContextWrapper.class.isAssignableFrom(f.getType())) { f.setAccessible(true); Object o = f.get(v); if (o != null) return o; } throw new IllegalStateException("its page has no car"); }
        private void make() throws Exception {
            Context car = (Context) car(in); look = car.getResources().getConfiguration().uiMode; View all = android.view.LayoutInflater.from(car).inflate(AutoDial.id(car, "layout", "cal_material_dialpad"), this, false); View p = all.findViewById(AutoDial.id(car, "id", "touch_dialpad_view")); if (p == null) p = all.findViewById(AutoDial.id(car, "id", "dialpad_view"));
            all.setBackground(null); all.findViewById(AutoDial.id(car, "id", "header_container")).setVisibility(INVISIBLE); all.findViewById(AutoDial.id(car, "id", "header_container")).setPadding(0, 0, 0, Math.round(14 * car.getResources().getDisplayMetrics().density)); all.findViewById(AutoDial.id(car, "id", "header_space")).setVisibility(GONE);
            boolean given = false; for (Field f : p.getClass().getDeclaredFields()) if (android.content.MutableContextWrapper.class.isAssignableFrom(f.getType())) { f.setAccessible(true); f.set(p, car); given = true; } if (!given) throw new IllegalStateException("the dialpad changed");
            java.util.TreeMap<String, Field> paints = new java.util.TreeMap<String, Field>(); for (Field f : p.getClass().getDeclaredFields()) if (f.getType() == int.class && Modifier.isPublic(f.getModifiers()) && !Modifier.isStatic(f.getModifiers()) && !Modifier.isFinal(f.getModifiers())) paints.put(f.getName(), f); if (paints.size() != 5) throw new IllegalStateException("the call button changed");
            boolean dark = (look & android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES; int[] with = dark ? new int[]{0xffff8a80, 0xff690005, 0xff66d26e, 0xff00390f, 0xffe6e1e3} : new int[]{0xffd93025, 0xffffffff, 0xff0b7d2b, 0xffffffff, 0xff1d1b1d}; int at = 0; for (Field f : paints.values()) f.setInt(p, with[at++]);
            Class<?> face = null; for (Class<?> k : p.getClass().getInterfaces()) { int n = 0; for (Method m : k.getMethods()) if (m.getParameterTypes().length == 1 && m.getParameterTypes()[0] == java.util.List.class) n++; if (n == 1) face = k; } if (face == null) throw new IllegalStateException("the dialpad changed");
            Method calls = null; java.util.ArrayList<Method> two = new java.util.ArrayList<Method>(); for (Method m : face.getMethods()) { Class<?>[] a = m.getParameterTypes(); if (m.getReturnType() != void.class) continue; if (a.length == 0) two.add(m); else if (a[0] == java.util.List.class) calls = m; } if (calls == null || two.size() != 2) throw new IllegalStateException("the dialpad changed");
            two.get(0).invoke(p); if (p.getVisibility() == VISIBLE) { show = two.get(0); hide = two.get(1); } else { two.get(1).invoke(p); show = two.get(1); hide = two.get(0); } live = true; if (p.getVisibility() != VISIBLE) throw new IllegalStateException("the dialpad stays hidden"); calls.invoke(p, (Object) null);
            p.setClickable(true); pad = p; removeAllViews(); addView(all, new LayoutParams(-1, -1)); room();
        }
        private void room() {
            WindowInsets most = null; try { for (Class<?> k = in.getClass(); k != null && k != View.class; k = k.getSuperclass()) for (Field f : k.getDeclaredFields()) if (f.getType() == WindowInsets.class) { f.setAccessible(true); WindowInsets w = (WindowInsets) f.get(in); if (w != null) most = w; } } catch (Throwable ignored) { } if (most == null) most = getRootWindowInsets(); if (most == null) return;
            int l = most.getSystemWindowInsetLeft(), t = most.getSystemWindowInsetTop(), r = most.getSystemWindowInsetRight(), b = most.getSystemWindowInsetBottom(); if (l != getPaddingLeft() || t != getPaddingTop() || r != getPaddingRight() || b != getPaddingBottom()) setPadding(l, t, r, b);
        }
        @Override public WindowInsets dispatchApplyWindowInsets(WindowInsets w) { room(); return w; }
        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); room(); if (!live && show != null) try { show.invoke(pad); live = true; } catch (Throwable t) { Health.problem(AutoLook.HEALTH, OPENS, "Dial in your car shows no dialpad: " + t); } }
        @Override protected void onConfigurationChanged(android.content.res.Configuration now) { super.onConfigurationChanged(now); MAIN.post(() -> { try { if (isAttachedToWindow() && ((Context) car(in)).getResources().getConfiguration().uiMode != look) { quiet(); make(); } } catch (Throwable t) { Health.problem(AutoLook.HEALTH, OPENS, "The dialpad in your car kept its old colors: " + t); } }); }
        private void quiet() { if (!live) return; live = false; try { hide.invoke(pad); } catch (Throwable ignored) { } }
        void end() { quiet(); if (getParent() instanceof ViewGroup) ((ViewGroup) getParent()).removeView(this); }
        @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); quiet(); }
    }

    static void hook(PixelKit.Kit k) {
        try { k.after(PAD, "onFinishInflate", 0, p -> pad((ViewGroup) p.thisObject)); } catch (Throwable t) { Health.problem(AutoLook.HEALTH, KEYS, "The dialpad's keys in your car aren't round: " + t.getMessage()); }
        try { k.after(CALL, "onFinishInflate", 0, p -> photo((ViewGroup) p.thisObject)); } catch (Throwable t) { Health.problem(AutoLook.HEALTH, PHOTO, "A contact's photo can be cut off in your car: " + t.getMessage()); }
    }

    private static final String[] NAMES = {"one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "star", "zero", "pound"};
    private static void pad(final ViewGroup pad) {
        sSeen = SystemClock.uptimeMillis(); final Context c = pad.getContext(); final View[] keys = new View[NAMES.length];
        for (int i = 0; i < keys.length; i++) {
            final View key = keys[i] = pad.findViewById(id(c, "id", NAMES[i])); if (key == null || !(key.getLayoutParams() instanceof GridLayout.LayoutParams)) { Health.problem(AutoLook.HEALTH, KEYS, "The dialpad's keys in your car aren't round: this Android Auto changed: " + NAMES[i]); return; }
            TextView number = key.findViewById(id(c, "id", "primary_text_view")); int ink = number == null ? -1 : number.getCurrentTextColor(); Glow glow = new Glow(key, ink, color(c, "colorPrimary", ink), true); glow.face = ((ViewGroup) key).getChildAt(0); key.setLayerType(View.LAYER_TYPE_NONE, null); key.setBackground(glow); key.setForeground(null); if (i == 0) free((View) key.getParent(), pad);
            if (i != 0 && i != 10) quick(key);
        }
        sPad = new WeakReference<View>(pad); sKeys = keys; pad.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() { @Override public void onViewAttachedToWindow(View v) { sPad = new WeakReference<View>(pad); sKeys = keys; } @Override public void onViewDetachedFromWindow(View v) { if (sKeys == keys) sKeys = null; } });
        final Press go = new Press(c); go.number = pad.findViewById(id(c, "id", "number")); column(pad, keys, pad.findViewById(id(c, "id", "call")), go); { free((View) go.getParent(), pad); View any = keys[0].findViewById(id(c, "id", "primary_text_view")); int ink = any instanceof TextView ? ((TextView) any).getCurrentTextColor() : -1; boolean dark = (ink >> 8 & 255) > 127; pad.post(() -> { boolean ends = !(pad.getParent() instanceof View) || ((View) pad.getParent()).getId() != id(c, "id", "content_container"); go.glow = new Glow(go, ink, ends ? (dark ? 0xffff8a80 : 0xffd93025) : (dark ? 0xff66d26e : 0xff0b8030), false); go.setForeground(go.glow); }); }
        pad.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> size(pad, keys, go)); Health.solved(AutoLook.HEALTH, KEYS);
    }

    private static void quick(View key) {
        try {
            Object info = Xp.callMethod(key, "getListenerInfo"); final View.OnTouchListener own = (View.OnTouchListener) Xp.getObjectField(info, "mOnTouchListener"); if (own == null) return;
            key.setOnTouchListener((v, e) -> {
                if (e.getActionMasked() == MotionEvent.ACTION_DOWN) { boolean took = own.onTouch(v, e); if (v.isEnabled()) v.performClick(); return took; }
                if (e.getActionMasked() != MotionEvent.ACTION_UP) return own.onTouch(v, e);
                MotionEvent off = MotionEvent.obtain(e); off.setAction(MotionEvent.ACTION_CANCEL); try { return own.onTouch(v, off); } finally { off.recycle(); }
            });
        } catch (Throwable t) { Health.problem(AutoLook.HEALTH, KEYS, "The dialpad's keys in your car answer late: " + t); }
    }
    private static void column(final ViewGroup pad, View[] keys, View call, Press go) {
        Context c = pad.getContext(); View number = pad.findViewById(id(c, "id", "number")), back = pad.findViewById(id(c, "id", "delete")), all = (View) keys[0].getParent().getParent(); float d = c.getResources().getDisplayMetrics().density;
        for (View v : new View[]{number, back, all, call}) ((ViewGroup) v.getParent()).removeView(v); pad.removeAllViews(); android.widget.LinearLayout in = (android.widget.LinearLayout) pad; in.setOrientation(android.widget.LinearLayout.VERTICAL); in.setGravity(android.view.Gravity.CENTER);
        android.widget.FrameLayout top = new android.widget.FrameLayout(c); top.addView(number, new android.widget.FrameLayout.LayoutParams(-2, -1, android.view.Gravity.CENTER)); top.addView(back, new android.widget.FrameLayout.LayoutParams(-2, -1, android.view.Gravity.END));
        TextView t = (TextView) number; t.setGravity(android.view.Gravity.CENTER); t.setMaxLines(1); t.setIncludeFontPadding(false); android.graphics.drawable.GradientDrawable pill = new android.graphics.drawable.GradientDrawable(); pill.setColor(t.getCurrentTextColor() & 0xffffff | 0x14000000); pill.setCornerRadius(999 * d); t.setBackground(pill); t.addOnLayoutChangeListener((v, l, u, e, b, ol, ou, oe, ob) -> pill.setAlpha(t.getText().length() == 0 && (t.getHint() == null || t.getHint().length() == 0) ? 0 : 255));
        in.addView(top, new android.widget.LinearLayout.LayoutParams(-2, -2)); in.addView(all, new android.widget.LinearLayout.LayoutParams(-2, -2)); go.addView(call, new android.widget.FrameLayout.LayoutParams(-1, -1)); in.addView(go, new android.widget.LinearLayout.LayoutParams(-2, -2));
        for (View key : keys) { TextView big = key.findViewById(id(c, "id", "primary_text_view")), small = key.findViewById(id(c, "id", "secondary_text_view")); for (TextView x : new TextView[]{big, small}) { x.setIncludeFontPadding(false); x.setLayoutParams(new android.widget.FrameLayout.LayoutParams(-2, -2, android.view.Gravity.CENTER)); } small.setAlpha(.72f); }
    }
    private static final class Press extends android.widget.FrameLayout {
        Glow glow; TextView number; private boolean blank; Press(Context c) { super(c); setClipChildren(false); }
        @Override protected void onLayout(boolean now, int l, int t, int r, int b) {
            super.onLayout(now, l, t, r, b); if (glow == null || getWidth() == 0) return; View at = this;
            for (boolean more = true; more && at instanceof ViewGroup; ) { more = false; ViewGroup g = (ViewGroup) at; for (int i = 0; i < g.getChildCount(); i++) { View v = g.getChildAt(i); if (v.getVisibility() == VISIBLE && v.getHeight() > 0 && v.getWidth() > getWidth() * .6f) { at = v; more = true; break; } } }
            Rect x = new Rect(0, 0, at.getWidth(), at.getHeight()); if (at != this) offsetDescendantRectToMyCoords(at, x); glow.room = x; setPivotX(x.exactCenterX()); setPivotY(x.exactCenterY());
        }
        @Override public boolean dispatchTouchEvent(MotionEvent e) { int a = e.getActionMasked(); if (glow != null) { if (a == MotionEvent.ACTION_DOWN) glow.hold(true); else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) glow.hold(false); } if (a == MotionEvent.ACTION_DOWN) blank = blank(); return blank || super.dispatchTouchEvent(e); }
        private boolean blank() { return number != null && number.getText().length() == 0 && number.getHint() != null && number.getHint().length() > 0; }
        @Override public boolean dispatchKeyEvent(android.view.KeyEvent e) { int k = e.getKeyCode(); return (k == android.view.KeyEvent.KEYCODE_DPAD_CENTER || k == android.view.KeyEvent.KEYCODE_ENTER || k == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER) && blank() || super.dispatchKeyEvent(e); }
    }
    private static void size(ViewGroup pad, View[] keys, View go) {
        float d = pad.getResources().getDisplayMetrics().density; Context c = pad.getContext(); ViewGroup in = pad.getParent() instanceof ViewGroup ? (ViewGroup) pad.getParent() : null; int tall = pad.getHeight();
        if (in != null && in.getId() == id(c, "id", "content_container")) { int top = 0; for (String n : new String[]{"header_container", "header_space"}) { View h = in.findViewById(id(c, "id", n)); if (h != null && h.getVisibility() != View.GONE) top = Math.max(top, h.getBottom()); } tall = in.getHeight() - in.getPaddingBottom() - top; if (pad.getLayoutParams().height != tall && tall > 0) { pad.getLayoutParams().height = tall; pad.post(() -> pad.setLayoutParams(pad.getLayoutParams())); } }
        tall -= pad.getPaddingTop() + pad.getPaddingBottom(); int wide = pad.getWidth() - pad.getPaddingLeft() - pad.getPaddingRight(); if (tall < 100 * d || wide < 100 * d) return;
        final int row = (int) Math.min(108 * d, tall / 6.15f), near = Math.round(2.5f * d), all = (int) Math.min(wide, row * 4.05f), part = all / 3, high = row - near, more = (int) Math.max(0, Math.min(row * .14f, (tall - row * 6.02f) * .35f)), field = (int) Math.min(wide, row * 5.6f); if (pad.getTag() instanceof int[] && ((int[]) pad.getTag())[0] == row && ((int[]) pad.getTag())[1] == all) return; pad.setTag(new int[]{row, all});
        pad.post(() -> {
            View top = pad.getChildAt(0), grid = pad.getChildAt(1); lay(top, field, (int) (row * .74f), 0); lay(grid, all, high * 4, (int) (row * .16f) + more); lay(go, (int) (row * 2.5f), (int) (row * .92f), (int) (row * .2f) + more); View call = ((ViewGroup) go).getChildAt(0); if (call != null) { ViewGroup.LayoutParams q = call.getLayoutParams(); q.height = (int) Math.min(row * .92f, 72 * d); call.setLayoutParams(q); }
            TextView number = pad.findViewById(id(c, "id", "number")); number.setTextSize(0, row * .34f); number.setPadding((int) (row * .42f), 0, (int) (row * .42f), 0); number.setMaxWidth(field - (int) (row * 2.1f)); number.setEllipsize(android.text.TextUtils.TruncateAt.START); View back = pad.findViewById(id(c, "id", "delete")); ViewGroup.LayoutParams b = back.getLayoutParams(); b.width = (int) (row * .95f); b.height = -1; back.setLayoutParams(b);
            for (View key : keys) {
                ViewGroup.LayoutParams p = key.getLayoutParams(); p.height = high; key.setLayoutParams(p); TextView big = key.findViewById(id(c, "id", "primary_text_view")), small = key.findViewById(id(c, "id", "secondary_text_view")); boolean two = small.getVisibility() == View.VISIBLE;
                big.setTextSize(0, row * .4f); small.setTextSize(0, row * .145f); big.setTranslationY(two ? -row * .075f : 0); small.setTranslationY(row * .225f); View text = ((ViewGroup) key).getChildAt(0); text.setPivotX(part / 2f); text.setPivotY(high / 2f);
            }
            ViewGroup g = (ViewGroup) keys[0].getParent(); ViewGroup.LayoutParams p = g.getLayoutParams(); p.width = all; g.setLayoutParams(p); icon(go, row / (72 * d) * 1.35f);
        });
    }
    private static void lay(View v, int w, int h, int top) { android.widget.LinearLayout.LayoutParams p = (android.widget.LinearLayout.LayoutParams) v.getLayoutParams(); p.width = w; p.height = h; p.weight = 0; p.leftMargin = p.rightMargin = p.bottomMargin = 0; p.topMargin = top; p.gravity = android.view.Gravity.CENTER_HORIZONTAL; v.setLayoutParams(p); }
    private static void icon(View v, float s) { if (v instanceof android.widget.ImageView) { v.setScaleX(s); v.setScaleY(s); } else if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) icon(((ViewGroup) v).getChildAt(i), s); }

    private static final class Glow extends Drawable {
        private final View on; private final int ink, tint; private final boolean key, dark; private final float d; private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG), soft = new Paint(Paint.ANTI_ALIAS_FLAG); private final android.graphics.RectF box = new android.graphics.RectF();
        private boolean down, focus; private float lit, speed; private long last, since = -10000; View face; Rect room; float size = 1;
        Glow(View v, int ink, int tint, boolean key) { on = v; this.ink = ink & 0xffffff; this.tint = tint & 0xffffff; this.key = key; dark = (ink >> 8 & 255) > 127; d = v.getResources().getDisplayMetrics().density; }
        private static int a(float of) { return (int) (255 * Math.max(0, Math.min(1, of))) << 24; }
        @Override public void draw(Canvas c) {
            Rect b = room != null ? room : getBounds(); long now = SystemClock.uptimeMillis(); float step = Math.min(40, now - last) / 1000f; last = now; boolean held = down || now - since < 90; float to = held ? 1 : 0;
            for (int i = 0; i < 4; i++) { float t = step / 4; speed += ((to - lit) * (held ? 1500 : 210) - speed * (held ? 52 : 17)) * t; lit += speed * t; } boolean rest = !held && Math.abs(lit) < .004f && Math.abs(speed) < .05f; if (rest) lit = speed = 0;
            float on01 = Math.max(0, Math.min(1, lit)), wave = Math.min(1, (now - since) / 460f), x = b.exactCenterX(), y = b.exactCenterY(), half = b.height() / 2f, r = key ? Math.min(b.width(), b.height()) / 2f - 2.75f * d : half, far = key ? r * 1.62f : half + 26 * d, side = key ? 0 : b.width() / 2f - half; if (!key) { x = (float) Math.floor(x); side = (float) Math.floor(side); }
            if (on01 > .01f) {
                soft.setShader(new android.graphics.RadialGradient(0, 0, far, new int[]{tint | a(.0f), tint | a((dark ? .62f : .5f) * on01), tint | a((dark ? .2f : .16f) * on01), tint}, new float[]{r / far * .9f, r / far, (r / far + 1) / 2, 1}, android.graphics.Shader.TileMode.CLAMP));
                c.save(); c.translate(x - side, y); c.clipRect(-far, -far, 0, far); c.drawCircle(0, 0, far, soft); c.restore(); c.save(); c.translate(x + side, y); c.clipRect(0, -far, far, far); c.drawCircle(0, 0, far, soft); c.restore();
                if (side > 0) { soft.setShader(new android.graphics.LinearGradient(0, r, 0, far, new int[]{tint | a((dark ? .62f : .5f) * on01), tint | a((dark ? .2f : .16f) * on01), tint}, null, android.graphics.Shader.TileMode.CLAMP)); for (int up = 0; up < 2; up++) { c.save(); c.translate(x, y); if (up == 1) c.scale(1, -1); c.drawRect(-side, r, side, far, soft); c.restore(); } }
            }
            if (key) { paint.setStyle(Paint.Style.FILL); paint.setColor(ink | a(.115f)); float now2 = r * (1 + .05f * lit); c.drawCircle(x, y, now2, paint); if (on01 > 0) { paint.setColor(tint | a((dark ? .6f : .42f) * on01)); c.drawCircle(x, y, now2, paint); } }
            else if (on01 > 0) { paint.setStyle(Paint.Style.FILL); paint.setColor(0xffffff | a(.24f * on01)); box.set(b); c.drawRoundRect(box, half, half, paint); }
            if (wave < 1) { float e = 1 - (1 - wave) * (1 - wave) * (1 - wave), w = e * (key ? 11 : 20) * d; paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth((1 - wave) * 3 * d + .5f); paint.setColor(tint | a((1 - wave) * .75f)); box.set(x - side - r - w, y - r - w, x + side + r + w, y + r + w); c.drawRoundRect(box, r + w, r + w, paint); }
            if (focus && key) { paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(3 * d); paint.setColor(ink | 0xff000000); c.drawCircle(x, y, r - 1.5f * d, paint); }
            if (key && face != null) { float s = size * (1 + .15f * lit); if (face.getScaleX() != s) { face.setScaleX(s); face.setScaleY(s); } } else if (!key) { float s = 1 - .06f * lit; if (on.getScaleX() != s) { on.setScaleX(s); on.setScaleY(s); } }
            if (!rest || wave < 1) on.postInvalidateOnAnimation();
        }
        void hold(boolean now) { if (down == now) return; down = now; long t = SystemClock.uptimeMillis(); if (now) since = t; if (t - last > 40) last = t - 8; on.postInvalidateOnAnimation(); }
        @Override public boolean isStateful() { return key; }
        @Override protected boolean onStateChange(int[] s) { boolean was = down, had = focus; down = focus = false; boolean there = false; for (int x : s) { if (x == android.R.attr.state_pressed) down = true; if (x == android.R.attr.state_focused) focus = true; if (x == android.R.attr.state_window_focused) there = true; } focus &= there; if (was == down && had == focus) return false; long now = SystemClock.uptimeMillis(); if (down && !was) since = now; if (now - last > 40) last = now - 8; on.postInvalidateOnAnimation(); return true; }
        @Override public void setAlpha(int a) { }
        @Override public void setColorFilter(ColorFilter f) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
    private static int color(Context c, String name, int other) { int a = id(c, "attr", name); android.util.TypedValue v = new android.util.TypedValue(); if (a == 0 || !c.getTheme().resolveAttribute(a, v, true)) return other; try { return v.resourceId != 0 ? c.getColor(v.resourceId) : v.data; } catch (Throwable t) { return other; } }
    private static void free(View from, View to) { for (View v = from; v instanceof ViewGroup; v = v.getParent() instanceof View ? (View) v.getParent() : null) { ((ViewGroup) v).setClipChildren(false); ((ViewGroup) v).setClipToPadding(false); if (v == to) return; } }

    private static void photo(ViewGroup call) {
        final View photo = call.findViewById(id(call.getContext(), "id", "content_image")); if (photo == null || !(photo.getParent() instanceof View)) { Health.problem(AutoLook.HEALTH, PHOTO, "A contact's photo can be cut off in your car: this Android Auto changed"); return; }
        if (photo instanceof android.widget.ImageView) ((android.widget.ImageView) photo).setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP); final int full = photo.getLayoutParams().width; if (full <= 0) return; final int[] shrunk = {0};
        final View.OnLayoutChangeListener fit = (v, l, t, r, b, ol, ot, or, ob) -> {
            int most = full; for (View a = (View) photo.getParent(); a != null && a != call; a = a.getParent() instanceof View ? (View) a.getParent() : null) if (a.getHeight() > 0) most = Math.min(most, Math.min(a.getHeight() - a.getPaddingTop() - a.getPaddingBottom(), a.getWidth() - a.getPaddingLeft() - a.getPaddingRight())); if (most <= 0) return;
            ViewGroup.LayoutParams p = photo.getLayoutParams(); if (p.width != most || p.height != most) { if (shrunk[0]++ > 40) return; p.width = p.height = most; photo.post(() -> photo.setLayoutParams(p)); return; }
            Rect seen = new Rect(); if (photo.isShown() && photo.getHeight() > 0 && photo.getGlobalVisibleRect(seen)) { if (((android.widget.ImageView) photo).getScaleType() != android.widget.ImageView.ScaleType.CENTER_CROP || seen.height() < photo.getWidth() - 3 || photo.getHeight() < photo.getWidth() - 3) Health.problem(AutoLook.HEALTH, PHOTO, "A contact's photo is cut off in your car (" + seen.height() + " of " + photo.getWidth() + ")"); else Health.solved(AutoLook.HEALTH, PHOTO); }
        };
        for (View a = (View) photo.getParent(); a != null; a = a != call && a.getParent() instanceof View ? (View) a.getParent() : null) a.addOnLayoutChangeListener(fit); photo.addOnLayoutChangeListener(fit);
    }
}
