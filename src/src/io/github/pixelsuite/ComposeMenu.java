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
                    inCard.remove();
                    try { add(p); } catch (Throwable error) { Health.caught(error); }
                    if (!Boolean.TRUE.equals(Xp.getAdditionalInstanceField(p.thisObject, "pixelsuite_home_folder"))) { try { look(p.thisObject); } catch (Throwable error) { Health.caught(error); } }
                }
                @Override protected void afterHookedMethod(Xp.Param p) {
                    if (Boolean.TRUE.equals(Xp.getAdditionalInstanceField(p.thisObject, "pixelsuite_home_folder"))) { try { homeFolder(p.thisObject); } catch (Throwable error) { Health.caught(error); } return; }
                    try { onePanel(p.thisObject); } catch (Throwable error) { Health.caught(error); }

                    try {
                        View pv = (View) p.thisObject;
                        android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) pv.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);

                        boolean up = false;
                        try {
                            android.view.WindowInsets in = pv.getRootWindowInsets();
                            int ime = (Integer) Class.forName("android.view.WindowInsets$Type").getMethod("ime").invoke(null);
                            up = in != null && Boolean.TRUE.equals(android.view.WindowInsets.class.getMethod("isVisible", int.class).invoke(in, ime));
                        } catch (Throwable ignored) { up = true; }
                        if (up && imm != null && imm.hideSoftInputFromWindow(pv.getWindowToken(), 0)) Health.trace("ComposeMenu", "menu: opened with the keyboard up, keyboard hidden");
                    } catch (Throwable ignored) { }
                    try {
                        Object mine = Xp.getAdditionalInstanceField(p.thisObject, "pixelsuite_section_rows");
                        if (mine instanceof List) MenuSection.attach(p.thisObject, (List<View>) mine);
                    } catch (Throwable error) { Health.caught(error); }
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
            } catch (Throwable error) { Health.caught(error); }
            try {
                Xp.hookAllMethods(LauncherFeatures.type("DropTargetBar"), "onDragStart", new Xp.Callback() {
                    @Override protected void afterHookedMethod(Xp.Param p) { DrawerFolderMenu.dragStarted(); }
                });
            } catch (Throwable error) { Health.caught(error); }
            try { cards(); } catch (Throwable error) { Health.caught(error); }
            try {
                Xp.hookAllMethods(LauncherFeatures.type("popup.ArrowPopup"), "positionAndShow", new Xp.Callback() {
                    @Override protected void beforeHookedMethod(Xp.Param p) { try { MenuSection.addHeight(p.thisObject, p.args); } catch (Throwable ignored) { } }
                });
                ClassLoader cl = container.getClassLoader();
                Xp.hookAllMethods(Class.forName("com.android.launcher3.popup.ui.ComposePopupKt$ComposePopupContent$2$1", false, cl), "invoke", new Xp.Callback() {
                    @Override protected void afterHookedMethod(Xp.Param p) { try { MenuSection.stockOpened(); } catch (Throwable ignored) { } }
                });
            } catch (Throwable error) { Health.caught(error); }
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
            } catch (Throwable error) { Health.caught(error); }
            active = true;
        } catch (Throwable error) { Health.caught(error); }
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
        boolean plainApp = !LauncherFeatures.searchWidget(popup) && !LauncherFeatures.widgetItem(info) && LauncherFeatures.identity(info) != null && !LauncherFeatures.privateItem(info);
        if (plainApp && p.args[1] instanceof List) {
            List<?> stockItems = (List<?>) p.args[1];
            MenuOrder.remember(context, stockItems);
            java.util.Set<String> off = MenuOrder.hidden(context);
            List<String> want = MenuOrder.read(context);
            List<Object> kept = new ArrayList<Object>();
            Map<String, Object> byToken = new java.util.LinkedHashMap<String, Object>();
            for (Object it : stockItems) {
                String t = MenuOrder.token(it, context.getResources());
                if (t != null && off.contains(t)) continue;
                kept.add(it);
                if (t != null) byToken.put(t, it);
            }
            if (want != null) {
                List<Object> sorted = new ArrayList<Object>();
                for (String t : want) {
                    if (MenuOrder.STOCK.equals(t)) { for (Object it : kept) if (!byToken.containsValue(it) && !sorted.contains(it)) sorted.add(it); continue; }
                    Object it = byToken.remove(t);
                    if (it != null) sorted.add(it);
                }
                for (Object it : kept) if (!sorted.contains(it)) sorted.add(it);
                kept = sorted;
            }
            p.args[1] = kept;
            Xp.setAdditionalInstanceField(popup, "pixelsuite_menu_stock", new ArrayList<Object>(kept));
        }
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

            try {
                ViewGroup legacy = (ViewGroup) LauncherFeatures.get(popup, "systemShortcutContainer");
                if (legacy != null && (legacy.findViewWithTag("pixelsuite_create") != null || legacy.findViewWithTag("pixelsuite_rename") != null || legacy.findViewWithTag("pixelsuite_icon") != null || legacy.findViewWithTag("pixelsuite_force_stop") != null || legacy.findViewWithTag("pixelsuite_lock") != null)) {
                    Health.trace("ComposeMenu", "menu: rows already added by the old menu path, not adding them again");
                    return;
                }
            } catch (Throwable ignored) { }
            Xp.setAdditionalInstanceField(popup, "pixelsuite_rows_added", Boolean.TRUE);
            LauncherFeatures.appRows(popup, info, rows);
        }
        if (rows.getChildCount() == 0) return;
        List<Object> items = new ArrayList<Object>((List<?>) p.args[1]);
        int fallbackIcon = items.isEmpty() ? 0 : ((Integer) field(items.get(0), "iconResId"));
        java.util.Set<Integer> used = new java.util.HashSet<Integer>();
        for (Object it : items) try { used.add((Integer) field(it, "iconResId")); } catch (Throwable ignored) { }
        int front = 0;
        List<Object> ahead = new ArrayList<Object>(), after = new ArrayList<Object>();
        final boolean appMenu = !LauncherFeatures.searchWidget(popup) && !LauncherFeatures.widgetItem(info);
        List<String> order = appMenu ? MenuOrder.read(context) : null;
        Map<String, Object> byTag = new java.util.LinkedHashMap<String, Object>();
        if (appMenu && MenuSection.on(context) && MenuSection.fits(popup)) {
            List<View> mine = new ArrayList<View>();
            List<String> want = order != null ? order : MenuOrder.normalize(null);
            for (String t : want) { View row = rows.findViewWithTag(t); if (row != null) mine.add(row); }
            for (int i = 0; i < rows.getChildCount(); i++) { View row = rows.getChildAt(i); if (!mine.contains(row) && row.getTag() instanceof String && ((String) row.getTag()).startsWith("pixelsuite_")) mine.add(row); }
            if (!mine.isEmpty()) {
                MenuSection.pending(context);
                Xp.setAdditionalInstanceField(popup, "pixelsuite_section_rows", mine);
                Xp.setAdditionalInstanceField(popup, "pixelsuite_menu_ahead", ahead);
                Xp.setAdditionalInstanceField(popup, "pixelsuite_menu_after", after);
                return;
            }
        }
        Xp.setAdditionalInstanceField(popup, "pixelsuite_section_rows", null);
        MenuSection.noPending();

        java.util.Set<String> listed = new java.util.HashSet<String>();

        for (Object it : items) { String had = ourTitle(it); if (had != null) listed.add(had); }
        if (!listed.isEmpty()) Health.trace("ComposeMenu", "menu: the launcher's list already had " + listed.size() + " of Pixel Suite's rows, not adding those again");
        Xp.setAdditionalInstanceField(popup, "pixelsuite_compose_labels", listed);
        for (int i = 0; i < rows.getChildCount(); i++) {
            final View row = rows.getChildAt(i);
            Object tag = row.getTag();
            if (!(tag instanceof String) || !((String) tag).startsWith("pixelsuite_")) continue;
            String title = text(row);
            if (title == null) continue;
            if (!listed.add("tag:" + tag) || !listed.add(title)) { Health.trace("ComposeMenu", "menu: " + tag + " came twice, listed once"); continue; }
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
                    try { row.performClick(); } catch (Throwable error) { Health.caught(error); }
                    return unit();
                }
            });
            Object made = newItem.newInstance(icon, newString.newInstance(id), action, fixedCategory);
            if (order != null) { byTag.put((String) tag, made); continue; }
            if ("pixelsuite_badge".equals(tag) || "pixelsuite_customize".equals(tag) || "pixelsuite_force_stop".equals(tag)) { items.add(front++, made); ahead.add(made); } else { items.add(made); after.add(made); }
        }
        if (order != null) {
            List<Object> stockNow = new ArrayList<Object>(items);
            Map<String, Object> stockBy = new java.util.HashMap<String, Object>();
            for (Object it : stockNow) { String t = MenuOrder.token(it, context.getResources()); if (t != null) stockBy.put(t, it); }
            List<Object> all = new ArrayList<Object>();
            for (String t : order) {
                if (MenuOrder.STOCK.equals(t)) { for (Object it : stockNow) if (!stockBy.containsValue(it) && !all.contains(it)) all.add(it); continue; }
                Object it = t.startsWith(MenuOrder.PREFIX) ? stockBy.remove(t) : byTag.remove(t);
                if (it != null && !all.contains(it)) all.add(it);
            }
            for (Object it : stockNow) if (!all.contains(it)) all.add(it);
            for (Object made : byTag.values()) all.add(made);
            items = all;
            Xp.setAdditionalInstanceField(popup, "pixelsuite_menu_stock", new ArrayList<Object>(all));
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
        if (!positions) return;

        if (SurfaceStyle.get(c) == SurfaceStyle.STOCK && !SuperDark.inEffect(c)) return;
        cardFill = 0; cardBlur = Boolean.FALSE; carded = true;
    }

    private static final ThreadLocal<Boolean> rawColor = new ThreadLocal<Boolean>();

    static int stockCard(Context c) {
        Boolean was = rawColor.get();
        rawColor.set(Boolean.TRUE);
        try {
            Resources r = c.getResources();
            int id = r.getIdentifier("materialColorSurfaceContainer", "color", "com.google.android.apps.nexuslauncher");
            if (id == 0) id = r.getIdentifier("materialColorSurfaceContainer", "color", c.getPackageName());
            if (id == 0) id = r.getIdentifier(FrostedSurface.dark(c) ? "system_surface_container_dark" : "system_surface_container_light", "color", "android");
            if (id != 0) return r.getColor(id, c.getTheme()) | 0xFF000000;
        } catch (Throwable t) { Health.caught(t); }
        finally { rawColor.set(was); }
        return FrostedSurface.dark(c) ? 0xFF211F26 : 0xFFF3EDF7;
    }

    private static volatile boolean positions;
    private static java.lang.ref.WeakReference<ViewGroup> host = new java.lang.ref.WeakReference<ViewGroup>(null);
    private static java.lang.ref.WeakReference<BackdropSurface> hostSurface = new java.lang.ref.WeakReference<BackdropSurface>(null);
    private static final Map<Object, Boolean> cardStates = new java.util.WeakHashMap<Object, Boolean>();
    private static final Map<Class<?>, Field> stateFields = new java.util.HashMap<Class<?>, Field>();

    static boolean splitReady() { return positions; }
    static boolean paintsCards() { return styled || carded; }
    static boolean onePanel() { return styled; }
    static void refreshCards() { try { place(); } catch (Throwable ignored) { } }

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

        try { if (MenuSection.holds(popup)) MenuSection.hold(popup); } catch (Throwable ignored) { }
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

        if (!rects.isEmpty() && MenuSection.holds(popup) && !inside(popup, rects)) {
            sStale++;
            if (sStale == 1 || sStale % 20 == 0) Health.trace("ComposeMenu", "menu: the launcher's card places were out of date (outside the view that draws them), kept the last ones and read them again (" + sStale + ")");
            if (sStale >= 30) Health.problem("ComposeMenu", "menu cards out of place", "the launcher's card places kept disagreeing with where its cards are drawn (" + sStale + " times in a row)");
            if (!sRetry) { sRetry = true; final ViewGroup again = popup; popup.postOnAnimation(new Runnable() { public void run() { sRetry = false; try { if (host.get() == again) place(); } catch (Throwable ignored) { } } }); }
            return;
        }
        sStale = 0;
        try { MenuSection.rect(popup, rects); } catch (Throwable ignored) { }
        if (rects.isEmpty() && surface.cardRects == null) return;
        if (surface.cardRects != null && rects.equals(surface.cardRects)) return;
        surface.cards(rects, FrostedSurface.dp(popup.getContext(), 24));
        popup.invalidate();
    }

    private static int sStale; private static boolean sRetry;

    private static boolean inside(ViewGroup popup, java.util.List<android.graphics.RectF> rects) {
        float top = Float.MAX_VALUE, bottom = -Float.MAX_VALUE;
        for (int i = 0; i < popup.getChildCount(); i++) {
            View k = popup.getChildAt(i);
            if (k.getVisibility() != View.VISIBLE || k.getHeight() <= 0 || !k.getClass().getName().contains("ComposeView")) continue;
            top = Math.min(top, k.getTop() + k.getTranslationY()); bottom = Math.max(bottom, k.getBottom() + k.getTranslationY());
        }
        if (top > bottom) return true;
        float slack = 2 * popup.getResources().getDisplayMetrics().density;
        for (android.graphics.RectF r : rects) if (r.top < top - slack || r.bottom > bottom + slack) return false;
        return true;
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

    private static final ThreadLocal<Boolean> skipActions = new ThreadLocal<Boolean>();
    private static String lastHybrid;

    private static void cards() throws Exception {
        ClassLoader cl = LauncherFeatures.type("popup.PopupContainer").getClassLoader();
        Class<?> kt = Class.forName("com.android.launcher3.popup.ui.ComposePopupKt", false, cl);
        try {
            Xp.hookAllMethods(kt, "ExpandableHybridPopup", new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) {
                    skipActions.set(Boolean.FALSE);
                    try {
                        if (p.args.length < 6 || !(p.args[1] instanceof List) || !(p.args[2] instanceof List)) return;
                        if (((List<?>) p.args[1]).isEmpty() && ((List<?>) p.args[2]).isEmpty()) skipActions.set(Boolean.TRUE);

                        try {
                            StringBuilder sig = new StringBuilder();
                            for (int i = 0; i < p.args.length; i++) { Object a = p.args[i]; sig.append(i).append('=').append(a == null ? "null" : a instanceof Boolean || a instanceof Integer || a instanceof Enum ? String.valueOf(a) : a instanceof List ? "List[" + ((List<?>) a).size() + "]" : a.getClass().getName().replace("com.android.launcher3.popup.ui.", "")).append(' '); }
                            String now = sig.toString();
                            if (!now.equals(lastHybrid)) { lastHybrid = now; Health.trace("ComposeMenu", "menu hybrid: " + now); }
                        } catch (Throwable ignored) { }
                        if (p.args[4] instanceof Boolean && p.args[5] instanceof Boolean && MenuSection.keepStockClosed((Boolean) p.args[4] || (Boolean) p.args[5])) { p.args[4] = Boolean.FALSE; p.args[5] = Boolean.FALSE; }
                        else if (p.args[4] instanceof Boolean && p.args[5] instanceof Boolean && MenuSection.listOpen()) { p.args[4] = Boolean.TRUE; p.args[5] = Boolean.TRUE; }
                    } catch (Throwable ignored) { }
                }
                @Override protected void afterHookedMethod(Xp.Param p) { skipActions.set(Boolean.FALSE); }
            });
            Xp.hookAllMethods(kt, "ExpandableContainer", new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) {
                    if (Boolean.TRUE.equals(skipActions.get())) { skipActions.set(Boolean.FALSE); p.setResult(null); }
                }
            });
        } catch (Throwable ignored) { }
        Xp.hookAllMethods(kt, "ExpandableContainer", new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) { int[] d = inCard.get(); if (d == null) inCard.set(d = new int[1]); d[0]++; }
            @Override protected void afterHookedMethod(Xp.Param p) { int[] d = inCard.get(); if (d != null && d[0] > 0) d[0]--; }
        });
        Xp.hookMethod(Resources.class.getMethod("getColor", int.class, Resources.Theme.class), new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) {
                int[] d = inCard.get();
                if (d == null || d[0] <= 0 || !(styled || carded) || Boolean.TRUE.equals(rawColor.get())) return;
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

    static String ourTitle(Object item) {
        try {
            if (item == null || newString == null) return null;
            for (Field f : item.getClass().getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                f.setAccessible(true);
                Object v = f.get(item);
                if (v == null || v.getClass() != newString.getDeclaringClass()) continue;
                for (Field g : v.getClass().getDeclaredFields()) {
                    if (java.lang.reflect.Modifier.isStatic(g.getModifiers()) || g.getType() != int.class) continue;
                    g.setAccessible(true);
                    String t = labels.get(g.getInt(v));
                    if (t != null) return t;
                }
            }
        } catch (Throwable ignored) { }
        return null;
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
