package io.github.pixelsuite;

import android.content.Context;
import android.content.res.Resources;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class ComposeMenu {
    private ComposeMenu() {}

    static volatile boolean active;

    private static final int BASE_ID = 0x7ffe0100;
    private static final Map<Integer, String> labels = new java.util.concurrent.ConcurrentHashMap<Integer, String>();
    private static Constructor<?> newItem, newString;
    private static Object fixedCategory;
    private static Class<?> actionType;

    static void install() {
        try {
            Class<?> container = LauncherFeatures.type("popup.PopupContainer");
            Method show = null;
            for (Method m : container.getDeclaredMethods())
                if (m.getName().equals("showComposePopup") && m.getParameterTypes().length == 2 && m.getParameterTypes()[0] == int.class && List.class.isAssignableFrom(m.getParameterTypes()[1])) show = m;
            if (show == null) return;
            Class<?> item = LauncherFeatures.type("popup.ui.PopupItem");
            for (Constructor<?> c : item.getDeclaredConstructors()) if (c.getParameterTypes().length == 4 && c.getParameterTypes()[0] == int.class) newItem = c;
            if (newItem == null) throw new NoSuchMethodException("PopupItem(int, label, action, category)");
            newItem.setAccessible(true);
            actionType = newItem.getParameterTypes()[2];
            newString = LauncherFeatures.type("popup.ui.StringContainer$ResourceString").getDeclaredConstructor(int.class);
            newString.setAccessible(true);
            Class<?> category = newItem.getParameterTypes()[3];
            for (Object c : category.getEnumConstants()) if (((Enum<?>) c).name().equals("SYSTEM_SHORTCUT_FIXED")) fixedCategory = c;
            if (fixedCategory == null) fixedCategory = category.getEnumConstants()[0];
            Xp.hookMethod(Resources.class.getDeclaredMethod("getText", int.class), new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) {
                    String s = labels.get((Integer) p.args[0]);
                    if (s != null) p.setResult(s);
                }
            });
            Xp.hookMethod(show, new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) {
                    try { add(p); } catch (Throwable error) { }
                    if (!Boolean.TRUE.equals(Xp.getAdditionalInstanceField(p.thisObject, "pixelsuite_home_folder"))) { try { look(p.thisObject); } catch (Throwable error) { } }
                }
                @Override protected void afterHookedMethod(Xp.Param p) {
                    if (Boolean.TRUE.equals(Xp.getAdditionalInstanceField(p.thisObject, "pixelsuite_home_folder"))) { try { homeFolder(p.thisObject); } catch (Throwable error) { } return; }
                    try { onePanel(p.thisObject); } catch (Throwable error) { }
                    HeldIcon.lift(p.thisObject);
                }
            });
            try {
                Xp.hookAllMethods(container, "closeComplete", new Xp.Callback() {
                    @Override protected void afterHookedMethod(Xp.Param p) {
                        if (Boolean.TRUE.equals(Xp.getAdditionalInstanceField(p.thisObject, "pixelsuite_home_folder"))) DrawerFolderMenu.closedWith(p.thisObject);
                        HeldIcon.closed(p.thisObject);
                    }
                });
            } catch (Throwable error) { }
            try {
                Xp.hookAllMethods(LauncherFeatures.type("DropTargetBar"), "onDragStart", new Xp.Callback() {
                    @Override protected void afterHookedMethod(Xp.Param p) { DrawerFolderMenu.dragStarted(); }
                });
            } catch (Throwable error) { }
            try { cards(); } catch (Throwable error) { }
            try {
                Class<?> arrow = LauncherFeatures.type("popup.PopupContainerWithArrow");
                for (Method m : arrow.getDeclaredMethods()) {
                    if (!m.getName().equals("loadAppShortcuts") || m.getParameterTypes().length != 1) continue;
                    Xp.hookMethod(m, new Xp.Callback() {
                        @Override protected void beforeHookedMethod(Xp.Param p) {
                            try { if (LauncherFeatures.hidesShortcuts(p.thisObject, p.args[0])) { p.setResult(null);  } } catch (Throwable ignored) { }
                        }
                    });
                }
            } catch (Throwable error) { }
            active = true;
        } catch (Throwable error) { }
    }

    private static void add(Xp.Param p) throws Exception {
        final Object popup = p.thisObject;
        Object info = LauncherFeatures.get(popup, "itemInfo");
        if (info == null) return;
        if (p.args[1] instanceof List) Xp.setAdditionalInstanceField(popup, "pixelsuite_menu_stock", new ArrayList<Object>((List<?>) p.args[1]));
        boolean hide = LauncherFeatures.hidesShortcuts(popup, info);

        if (hide) p.args[0] = 0;
        if (LauncherFeatures.type("model.data.FolderInfo").isInstance(info)) {
            if (DrawerFolders.isFolder(info) || LauncherFeatures.privateItem(info)) return;
            Xp.setAdditionalInstanceField(popup, "pixelsuite_home_folder", Boolean.TRUE);
            return;
        }
        Context context = ((View) popup).getContext();
        LinearLayout rows = new LinearLayout(context);
        rows.setOrientation(LinearLayout.VERTICAL);
        if (LauncherFeatures.searchWidget(popup)) {
            final View bar = (View) LauncherFeatures.get(popup, "originalView");
            LauncherFeatures.addFolderRow(rows, "Hide widget", "pixelsuite_hide_search", 17, 0, new View.OnClickListener() {
                public void onClick(View v) { try { LauncherFeatures.call(popup, "close", true); } catch (Throwable ignored) { } LauncherHideSearch.hideFromMenu(bar); }
            });
        } else if (LauncherFeatures.widgetItem(info)) {
            if (!SearchDock.widgetView(LauncherFeatures.get(popup, "originalView"))) return;
            final Context app = context.getApplicationContext();
            LauncherFeatures.addFolderRow(rows, "Customize", "pixelsuite_customize", 10, 0, new View.OnClickListener() {
                public void onClick(View v) { try { LauncherFeatures.call(popup, "close", true); } catch (Throwable ignored) { } SearchDock.customize(app); }
            });
        } else {
            if (LauncherFeatures.identity(info) == null || LauncherFeatures.privateItem(info)) return;
            LauncherFeatures.appRows(popup, info, rows);
        }
        if (rows.getChildCount() == 0) return;
        List<Object> items = new ArrayList<Object>((List<?>) p.args[1]);
        int fallbackIcon = items.isEmpty() ? 0 : ((Integer) field(items.get(0), "iconResId"));
        java.util.Set<Integer> used = new java.util.HashSet<Integer>();
        for (Object it : items) try { used.add((Integer) field(it, "iconResId")); } catch (Throwable ignored) { }
        int front = 0;
        List<Object> ahead = new ArrayList<Object>(), after = new ArrayList<Object>();
        for (int i = 0; i < rows.getChildCount(); i++) {
            final View row = rows.getChildAt(i);
            Object tag = row.getTag();
            if (!(tag instanceof String) || !((String) tag).startsWith("pixelsuite_")) continue;
            String title = text(row);
            if (title == null) continue;
            int id = BASE_ID + labelIndex(title);
            int icon = icon(context, (String) tag, fallbackIcon);
            if ("pixelsuite_force_stop".equals(tag) && used.contains(icon)) icon = icon(context, "pixelsuite_force_stop_alt", icon);
            used.add(icon);
            Object action = Proxy.newProxyInstance(actionType.getClassLoader(), new Class<?>[]{actionType}, new java.lang.reflect.InvocationHandler() {
                @Override public Object invoke(Object proxy, Method m, Object[] args) {
                    if (m.getDeclaringClass() == Object.class) {
                        if (m.getName().equals("equals")) return proxy == args[0];
                        if (m.getName().equals("hashCode")) return System.identityHashCode(proxy);
                        return "PixelSuiteMenuAction";
                    }
                    try { row.performClick(); } catch (Throwable error) { }
                    return unit();
                }
            });
            Object made = newItem.newInstance(icon, newString.newInstance(id), action, fixedCategory);
            if ("pixelsuite_badge".equals(tag) || "pixelsuite_customize".equals(tag) || "pixelsuite_force_stop".equals(tag)) { items.add(front++, made); ahead.add(made); } else { items.add(made); after.add(made); }
        }
        p.args[1] = items;
        Xp.setAdditionalInstanceField(popup, "pixelsuite_menu_ahead", ahead);
        Xp.setAdditionalInstanceField(popup, "pixelsuite_menu_after", after);
    }

    private static void homeFolder(final Object popup) throws Exception {
        final View box = (View) popup;
        box.setAlpha(0f);
        box.setVisibility(View.INVISIBLE);
        box.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        final View icon = (View) LauncherFeatures.get(popup, "originalView");
        if (icon == null) return;
        icon.post(new Runnable() { public void run() {
            try { if (box.isAttachedToWindow()) DrawerFolderMenu.showHome(icon, popup); } catch (Throwable ignored) { }
        } });
    }

    private static volatile boolean styled, carded;
    private static volatile int cardFill;
    private static volatile Boolean cardBlur;
    private static final ThreadLocal<int[]> inCard = new ThreadLocal<int[]>();
    private static int cardColor = -1;

    private static void cardLook(Context c) {
        carded = false; cardBlur = null;
        if (!positions || SurfaceStyle.get(c) == SurfaceStyle.STOCK) return;
        cardFill = 0; cardBlur = Boolean.FALSE; carded = true;
    }

    private static volatile boolean positions;
    private static java.lang.ref.WeakReference<ViewGroup> host = new java.lang.ref.WeakReference<ViewGroup>(null);
    private static java.lang.ref.WeakReference<BackdropSurface> hostSurface = new java.lang.ref.WeakReference<BackdropSurface>(null);
    private static final Map<Object, Boolean> cardStates = new java.util.WeakHashMap<Object, Boolean>();
    private static final Map<Class<?>, Field> stateFields = new java.util.HashMap<Class<?>, Field>();

    static boolean splitReady() { return positions; }

    static void cardHost(final ViewGroup popup, final BackdropSurface surface) {

        if (!positions || popup == null || surface == null) return;
        if (host.get() != popup) synchronized (cardStates) { cardStates.clear(); }
        host = new java.lang.ref.WeakReference<ViewGroup>(popup);
        hostSurface = new java.lang.ref.WeakReference<BackdropSurface>(surface);
        place();
        popup.postDelayed(new Runnable() { public void run() {
            if (popup.getBackground() == surface && surface.cardRects != null && surface.cardRects.isEmpty()) { surface.cards(null, 0f); popup.invalidate(); }
        }}, 300);
    }

    private static final Map<Object, Boolean> notCards = new java.util.WeakHashMap<Object, Boolean>();
    private static Object rectState(Object lambda) {
        Field f;
        synchronized (stateFields) { f = stateFields.get(lambda.getClass()); }
        if (f != null) { try { return f.get(lambda); } catch (Throwable error) { return null; } }
        synchronized (notCards) { if (notCards.containsKey(lambda)) return null; }
        for (Field c : lambda.getClass().getDeclaredFields()) {
            if (java.lang.reflect.Modifier.isStatic(c.getModifiers()) || c.getType().isPrimitive()) continue;
            try {
                c.setAccessible(true);
                Object v = c.get(lambda);
                if (v == null) continue;
                Method g = v.getClass().getMethod("getValue");
                if (g.getParameterTypes().length == 0 && g.invoke(v) instanceof android.graphics.Rect) {
                    synchronized (stateFields) { stateFields.put(lambda.getClass(), c); }
                    return v;
                }
            } catch (Throwable ignored) { }
        }
        synchronized (notCards) { notCards.put(lambda, Boolean.TRUE); }
        return null;
    }

    private static void place() {
        ViewGroup popup = host.get(); BackdropSurface surface = hostSurface.get();
        if (popup == null || surface == null || popup.getBackground() != surface || !popup.isAttachedToWindow()) return;
        ArrayList<android.graphics.RectF> rects = new ArrayList<android.graphics.RectF>();
        android.graphics.Matrix toLocal = new android.graphics.Matrix();
        try { LauncherFeatures.call(popup, "transformMatrixToLocal", toLocal); }
        catch (Throwable older) { int[] at = new int[2]; popup.getLocationInWindow(at); toLocal.setTranslate(-at[0], -at[1]); }
        synchronized (cardStates) {
            for (Object state : cardStates.keySet()) {
                try {
                    Object v = state.getClass().getMethod("getValue").invoke(state);
                    if (!(v instanceof android.graphics.Rect) || ((android.graphics.Rect) v).isEmpty()) continue;
                    android.graphics.Rect w = (android.graphics.Rect) v;
                    float[] at = {w.left, w.top};
                    toLocal.mapPoints(at);
                    android.graphics.RectF r = new android.graphics.RectF(at[0], at[1], at[0] + w.width(), at[1] + w.height());
                    if (r.width() > 1f && r.height() > 1f && r.intersects(0f, 0f, popup.getWidth(), popup.getHeight())) rects.add(r);
                } catch (Throwable ignored) { }
            }
        }
        if (rects.isEmpty() && surface.cardRects == null) return;
        if (surface.cardRects != null && rects.equals(surface.cardRects)) return;
        surface.cards(rects, FrostedSurface.dp(popup.getContext(), 24));
        popup.invalidate();
    }

    private static void look(Object popup) throws Exception {
        Object info = LauncherFeatures.get(popup, "itemInfo");
        boolean mine = !LauncherFeatures.privateItem(info);
        styled = mine && LauncherFeatures.on(LauncherFeatures.ONE_PANEL_MENU);
        if (mine && !styled) cardLook(((View) popup).getContext()); else carded = false;
    }

    private static void onePanel(Object popup) throws Exception {
        look(popup);
        if (!styled) {
            if (!LauncherFeatures.privateItem(LauncherFeatures.get(popup, "itemInfo"))) try { stockLook(popup); } catch (Throwable t) { }
            return;
        }
        Object vm = LauncherFeatures.get(popup, "viewModel");
        Object state = LauncherFeatures.get(vm, "state$delegate");
        Object ui = state.getClass().getMethod("getValue").invoke(state);
        if (ui == null) return;
        Object style = field(ui, "mainSegmentsStyle");
        if (!(style instanceof Enum) || !"ACCORDION".equals(((Enum<?>) style).name())) return;
        Object list = null;
        for (Object c : style.getClass().getEnumConstants()) if (((Enum<?>) c).name().equals("LIST")) list = c;
        if (list == null) return;
        Constructor<?> make = ui.getClass().getDeclaredConstructor(List.class, List.class, List.class, style.getClass());
        make.setAccessible(true);
        Object one = make.newInstance(field(ui, "compactSystemShortcuts"), field(ui, "standardSystemShortcuts"), field(ui, "deepShortcuts"), list);
        for (Method m : state.getClass().getMethods()) if (m.getName().equals("setValue") && m.getParameterTypes().length == 1) { m.invoke(state, one); break; }
    }

    private static void stockLook(Object popup) throws Exception {
        List<?> stock = (List<?>) Xp.getAdditionalInstanceField(popup, "pixelsuite_menu_stock");
        if (stock == null) return;
        List<?> ahead = (List<?>) Xp.getAdditionalInstanceField(popup, "pixelsuite_menu_ahead"), after = (List<?>) Xp.getAdditionalInstanceField(popup, "pixelsuite_menu_after");
        if (ahead == null) ahead = new ArrayList<Object>();
        if (after == null) after = new ArrayList<Object>();
        Object vm = LauncherFeatures.get(popup, "viewModel");
        Object state = LauncherFeatures.get(vm, "state$delegate");
        Object ui = state.getClass().getMethod("getValue").invoke(state);
        if (ui == null) return;
        List<?> compact = (List<?>) field(ui, "compactSystemShortcuts"), standard = (List<?>) field(ui, "standardSystemShortcuts"), deep = (List<?>) field(ui, "deepShortcuts");
        Object style = field(ui, "mainSegmentsStyle");
        if (!(style instanceof Enum)) return;
        int i = 0, j = stock.size();
        while (i < j && compact.contains(stock.get(i))) i++;
        while (j > i && compact.contains(stock.get(j - 1))) j--;
        List<Object> list = new ArrayList<Object>(stock.subList(0, i));
        list.addAll(ahead);
        list.addAll(stock.subList(i, j));
        list.addAll(after);
        list.addAll(stock.subList(j, stock.size()));
        for (Object o : compact) if (!list.contains(o)) { return; }
        for (Object o : standard) if (!list.contains(o)) { return; }
        int screen = ((View) popup).getResources().getConfiguration().screenHeightDp;
        int most = Math.min(7, Math.max(1, screen / 52)), shortcuts = Math.min(deep.size(), 4);
        boolean folded = stock.size() + shortcuts > most && shortcuts >= 2;
        if (!folded && list.size() + shortcuts > Math.max(most, (screen - 160) / 52)) folded = shortcuts >= 2;

        int room = room(popup);
        boolean header = false;
        if (room > 0 && !compact.isEmpty()) {
            int rows = list.size() + (shortcuts == 0 ? 0 : folded ? 1 : shortcuts);
            if (rows * 52 + 24 + (shortcuts == 0 ? 0 : 12) > room) {
                header = true; folded = shortcuts >= 1;
                list = new ArrayList<Object>(ahead); list.addAll(stock.subList(i, j)); list.addAll(after);
                for (Object o : stock) if (!compact.contains(o) && !list.contains(o)) list.add(o);
            }
        }
        Object want = null;
        for (Object c : style.getClass().getEnumConstants()) if (((Enum<?>) c).name().equals(folded ? "ACCORDION" : "LIST")) want = c;
        if (want == null) return;
        if (!header && compact.isEmpty() && want == style && standard.equals(list)) { return; }
        Constructor<?> make = ui.getClass().getDeclaredConstructor(List.class, List.class, List.class, style.getClass());
        make.setAccessible(true);
        Object made = make.newInstance(header ? new ArrayList<Object>(compact) : new ArrayList<Object>(), list, deep, want);
        for (Method m : state.getClass().getMethods()) if (m.getName().equals("setValue") && m.getParameterTypes().length == 1) { m.invoke(state, made); break; }

    }

    private static int room(Object popup) {
        try {
            View menu = (View) popup;
            Object info = LauncherFeatures.get(popup, "itemInfo");
            View icon = null;
            for (String f : new String[]{"originalIcon", "mOriginalIcon"}) { try { Object v = LauncherFeatures.get(popup, f); if (v instanceof View) { icon = (View) v; break; } } catch (Throwable ignored) { } }
            if (icon == null && menu.getRootView() != null) icon = byTag(menu.getRootView(), info);
            if (icon == null || !icon.isAttachedToWindow()) return -1;
            int[] at = new int[2]; icon.getLocationOnScreen(at);
            float d = menu.getResources().getDisplayMetrics().density;
            int screen = menu.getResources().getDisplayMetrics().heightPixels;
            android.view.WindowInsets in = menu.getRootWindowInsets();
            int topInset = in == null ? Math.round(48 * d) : in.getStableInsetTop(), bottomInset = in == null ? Math.round(48 * d) : in.getStableInsetBottom();
            int above = at[1] - topInset, below = screen - bottomInset - (at[1] + icon.getHeight());
            return Math.round(Math.max(above, below) / d) - 16;
        } catch (Throwable unknown) { return -1; }
    }

    private static View byTag(View v, Object tag) {
        if (v.getTag() == tag && !(v instanceof ViewGroup && ((ViewGroup) v).getChildCount() > 3)) return v;
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int k = 0; k < g.getChildCount(); k++) { View hit = byTag(g.getChildAt(k), tag); if (hit != null) return hit; } }
        return null;
    }

    private static void cards() throws Exception {
        ClassLoader cl = LauncherFeatures.type("popup.PopupContainer").getClassLoader();
        Class<?> kt = Class.forName("com.android.launcher3.popup.ui.ComposePopupKt", false, cl);
        Xp.hookAllMethods(kt, "ExpandableContainer", new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) { int[] d = inCard.get(); if (d == null) inCard.set(d = new int[1]); d[0]++; }
            @Override protected void afterHookedMethod(Xp.Param p) { int[] d = inCard.get(); if (d != null && d[0] > 0) d[0]--; }
        });
        Xp.hookMethod(Resources.class.getMethod("getColor", int.class, Resources.Theme.class), new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) {
                int[] d = inCard.get();
                if (d == null || d[0] <= 0 || !(styled || carded)) return;
                if (cardColor == -1) {
                    Resources r = (Resources) p.thisObject;
                    cardColor = r.getIdentifier("materialColorSurfaceContainer", "color", "com.google.android.apps.nexuslauncher");
                    if (cardColor == 0) cardColor = r.getIdentifier("materialColorSurfaceContainer", "color", "android");
                }
                if (cardColor != 0 && ((Integer) p.args[0]) == cardColor) p.setResult(styled ? 0 : cardFill);
            }
        });
        try {
            Class<?> placed = Class.forName("com.android.launcher3.popup.ui.ComposePopupKt$$ExternalSyntheticLambda13", false, cl);
            if (!Xp.hookAllMethods(placed, "invoke", new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    try {
                        if (!carded || host.get() == null) return;
                        Object state = rectState(p.thisObject);
                        if (state == null) return;
                        boolean fresh; synchronized (cardStates) { fresh = !cardStates.containsKey(state); }
                        synchronized (cardStates) { cardStates.put(state, Boolean.TRUE); }
                        place();
                    } catch (Throwable ignored) { }
                }
            }).isEmpty()) positions = true;

        } catch (Throwable ignored) { }
        try {
            Xp.hookAllMethods(Class.forName("com.android.launcher3.util.QuickstepBackgroundBlurHelper", false, cl), "isBlurEnabled", new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) {
                    int[] d = inCard.get(); if (d == null || d[0] <= 0) return;
                    if (styled) p.setResult(Boolean.FALSE);
                    else if (carded && cardBlur != null) p.setResult(cardBlur);
                }
            });
        } catch (Throwable ignored) { }
    }

    private static int labelIndex(String title) {
        for (Map.Entry<Integer, String> e : labels.entrySet()) if (e.getValue().equals(title)) return e.getKey() - BASE_ID;
        int n = labels.size();
        labels.put(BASE_ID + n, title);
        return n;
    }

    private static String text(View row) {
        try { Object t = LauncherFeatures.get(row, "mBubbleText"); if (t instanceof TextView) return ((TextView) t).getText().toString(); } catch (Throwable ignored) { }
        return findText(row);
    }
    private static String findText(View v) {
        if (v instanceof TextView) return ((TextView) v).getText().toString();
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { String s = findText(((ViewGroup) v).getChildAt(i)); if (s != null) return s; }
        return null;
    }

    private static int icon(Context c, String tag, int fallback) {
        String name = tag.equals("pixelsuite_create") ? "ic_create_new_folder" : tag.equals("pixelsuite_icon") ? "ic_palette"
                : tag.equals("pixelsuite_rename") ? "ic_create" : tag.equals("pixelsuite_privacy") ? "ic_lock" : tag.equals("pixelsuite_badge") ? "ic_notification_off"
                : tag.equals("pixelsuite_hide_search") ? "design_ic_visibility_off" : tag.equals("pixelsuite_customize") ? "ic_setting"
                : tag.equals("pixelsuite_force_stop") ? "ic_block_no_shadow" : tag.equals("pixelsuite_force_stop_alt") ? "mtrl_ic_cancel" : null;
        int id = name == null ? 0 : c.getResources().getIdentifier(name, "drawable", c.getPackageName());
        if (id == 0 && tag.equals("pixelsuite_badge")) id = c.getResources().getIdentifier("ic_circle_dismiss", "drawable", c.getPackageName());
        return id != 0 ? id : fallback;
    }

    private static Object field(Object o, String name) throws Exception { Field f = o.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(o); }

    private static Object unitValue;
    private static Object unit() {
        if (unitValue == null) try { unitValue = Class.forName("kotlin.Unit", false, actionType.getClassLoader()).getField("INSTANCE").get(null); } catch (Throwable ignored) { }
        return unitValue;
    }
}
