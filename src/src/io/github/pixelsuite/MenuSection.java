package io.github.pixelsuite;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Resources;
import android.graphics.Outline;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.provider.Settings;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.List;

final class MenuSection {
    private MenuSection() {}

    static final String KEY = "pixelsuite_menu_section";
    static final String BOTH = "pixelsuite_menu_section_both";
    private static final String PKG = "com.google.android.apps.nexuslauncher";
    private static final String TAG = "pixelsuite_menu_section_view";
    private static final int R_PLAIN = 0x7f5e0101;
    private static WeakReference<Section> current = new WeakReference<Section>(null);

    static boolean holds(Object popup) {
        Section s = current.get();
        return s != null && s.popup == popup && s.holdEdge != 0 && s.isAttachedToWindow();
    }
    static void hold(View popup) {
        Section s = current.get();
        if (s == null || s.popup != popup || s.holdEdge == 0 || !s.isAttachedToWindow()) return;
        try { s.holdNow(popup); } catch (Throwable t) { s.holdEdge = 0; Health.caught(t); }
    }

    static boolean switching() { Section s = current.get(); return s != null && s.running; }

    static boolean on(Context c) { try { return Settings.Secure.getInt(c.getContentResolver(), KEY, 0) == 1; } catch (Throwable t) { return false; } }
    private static boolean both(Context c) { try { return Settings.Secure.getInt(c.getContentResolver(), BOTH, 0) == 1; } catch (Throwable t) { return false; } }

    private static volatile boolean pendingOpen;

    static void pending(Context c) { try { pendingOpen = prefs(c).getBoolean("open", false) && !both(c) && !LauncherFeatures.on(LauncherFeatures.ONE_PANEL_MENU); } catch (Throwable t) { pendingOpen = false; } }

    static void noPending() { pendingOpen = false; }

    static boolean stockClosed() {
        if (pendingOpen) return true;
        Section s = current.get();
        return s != null && s.isAttachedToWindow() && s.open && !s.bothNow();
    }

    static boolean listOpen() {
        Section s = current.get();
        return s != null && s.isAttachedToWindow() && s.wasList && !s.open;
    }

    private static Boolean lastWants;

    static boolean keepStockClosed(boolean stockWantsOpen) {
        Boolean prev = lastWants; lastWants = stockWantsOpen;
        if (pendingOpen) return true;
        final Section s = current.get();
        if (s == null || !s.isAttachedToWindow() || !s.open || s.bothNow()) return false;
        if (!stockWantsOpen) return true;

        if (prev == null || prev || android.os.SystemClock.uptimeMillis() - s.closedAt < 350) return true;
        Health.trace("MenuSection", "menu: a stock card was opened, closing the Pixel Suite section");
        s.post(new Runnable() { @Override public void run() { try { s.toggle(false, false); } catch (Throwable ignored) { } } });
        return false;
    }

    static void describe(Object popup, String when) {
        try {
            Object vm = LauncherFeatures.get(popup, "viewModel");
            StringBuilder b = new StringBuilder("menu state (" + when + "): vm=" + (vm == null ? "null" : vm.getClass().getName()));
            if (vm != null) for (Class<?> k = vm.getClass(); k != null && k != Object.class; k = k.getSuperclass()) for (Field f : k.getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                f.setAccessible(true);
                Object v = f.get(vm);
                String val;
                try { Object inner = v == null ? null : v.getClass().getMethod("getValue").invoke(v); val = String.valueOf(inner); if (inner != null && !(inner instanceof Enum) && !(inner instanceof Boolean) && !(inner instanceof Number)) { StringBuilder in = new StringBuilder(inner.getClass().getSimpleName() + "{"); for (Field g : inner.getClass().getDeclaredFields()) { if (java.lang.reflect.Modifier.isStatic(g.getModifiers())) continue; g.setAccessible(true); Object gv = g.get(inner); in.append(g.getName()).append('=').append(gv instanceof java.util.Collection ? "[" + ((java.util.Collection<?>) gv).size() + "]" : gv instanceof Enum || gv instanceof Boolean || gv instanceof Number || gv == null ? String.valueOf(gv) : gv.getClass().getSimpleName()).append(' '); } val = in.append('}').toString(); } }
                catch (Throwable noValue) { val = v == null ? "null" : v instanceof Enum || v instanceof Boolean || v instanceof Number ? String.valueOf(v) : v.getClass().getSimpleName(); }
                b.append(" | ").append(f.getName()).append('=').append(val.length() > 260 ? val.substring(0, 260) : val);
            }
            Health.trace("MenuSection", b.toString());
        } catch (Throwable t) { Health.trace("MenuSection", "menu state (" + when + "): " + t); }
    }

    static boolean fits(Object popup) {
        return popup instanceof LinearLayout && ((LinearLayout) popup).getOrientation() == LinearLayout.VERTICAL;
    }

    static void attach(final Object popup, List<View> rows) {
        if (!fits(popup) || rows == null || rows.isEmpty()) return;
        LinearLayout host = (LinearLayout) popup;
        View old = host.findViewWithTag(TAG);
        if (old != null) host.removeView(old);
        rows = MenuCheck.single(popup, rows);
        if (rows.isEmpty()) return;
        Section s = new Section(host.getContext(), popup, rows);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(host.getContext(), 2);
        host.addView(s, 0, lp);
        current = new WeakReference<Section>(s);
        MenuGlide.watch(host);
        lastWants = null;
        describe(popup, "opened, section " + (s.open ? "open" : "closed"));

        if (!s.bothNow() && s.style("ACCORDION")) s.wasList = true;
        if (s.open) s.closeStock();

        else if (s.wasList) s.wake();
        s.watchFit();
        pendingOpen = false;
        MenuCheck.later(popup, s, "opened");
    }

    static void addHeight(Object popup, Object[] args) {
        if (!(popup instanceof ViewGroup) || args.length == 0 || !(args[0] instanceof Integer)) return;
        int estimate = (Integer) args[0];
        if (estimate <= 0) return;
        View v = ((ViewGroup) popup).findViewWithTag(TAG);
        if (!(v instanceof Section)) return;
        args[0] = estimate + ((Section) v).fullHeight() + dp(v.getContext(), 2);
    }

    static void stockOpened() {
        Section s = current.get();
        if (s == null || !s.isAttachedToWindow() || !s.open || s.bothNow()) return;
        s.toggle(false, false);
    }

    static void rect(ViewGroup popup, List<RectF> rects) {
        View v = popup.findViewWithTag(TAG);
        if (v == null || v.getVisibility() != View.VISIBLE || v.getHeight() <= 0) return;
        rects.add(new RectF(v.getLeft(), v.getTop() + v.getTranslationY(), v.getRight(), v.getTop() + v.getTranslationY() + v.getHeight()));
    }

    private static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    private static int color(Context c, String name, int fallback) {
        Resources r = c.getResources();
        int id = r.getIdentifier(name, "color", PKG);
        if (id == 0) id = r.getIdentifier(name, "color", c.getPackageName());
        try { return id == 0 ? fallback : r.getColor(id, c.getTheme()); } catch (Throwable t) { return fallback; }
    }

    private static SharedPreferences prefs(Context c) { return c.getSharedPreferences("pixelsuite_menu_section", Context.MODE_PRIVATE); }

    static final class Section extends LinearLayout implements Choreographer.FrameCallback {
        final Object popup;
        final LinearLayout body;
        boolean open;
        private final Spring size = new Spring(0.7f), fade = new Spring(1f);

        private long swAt; private int swMenu0 = -1, swStock0 = -1, stockWhenOpen = -1, stockWhenClosed = -1, stockLast = -1; private boolean swMoved; private int hMin, hMax; private static int sJumps;
        private boolean running;

        private float xAtFirst = Float.NaN; private boolean oursAtFirst;

        private int holdEdge; private float holdX, holdY;
        private static final java.util.HashMap<String, int[]> sEnds = new java.util.HashMap<String, int[]>();

        private int rowFull = -1, squeezed; private static int sSqueezes;
        private long last;
        private int bodyHeight = -1;
        private int ink;

        Section(Context c, Object popup, List<View> rows) {
            super(c);
            this.popup = popup;
            setTag(TAG);
            setOrientation(VERTICAL);
            setMinimumWidth(dp(c, 216));
            final float r = dp(c, 24);
            setClipToOutline(true);
            setOutlineProvider(new ViewOutlineProvider() {
                @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), r); }
            });

            radius = r;
            setWillNotDraw(false);

            LinearLayout header = new LinearLayout(c);
            header.setOrientation(HORIZONTAL);
            header.setGravity(Gravity.CENTER_VERTICAL);
            header.setPadding(dp(c, 16), 0, dp(c, 16), 0);
            GradientDrawable mask = new GradientDrawable(); mask.setColor(0xFFFFFFFF); mask.setCornerRadius(r);
            ink = color(c, "materialColorOnSurface", FrostedSurface.dark(c) ? 0xFFE6E1E5 : 0xFF1D1B20);
            header.setBackground(new RippleDrawable(ColorStateList.valueOf((ink & 0xFFFFFF) | 0x14000000), null, mask));
            TextView title = new TextView(c);
            int style = c.getResources().getIdentifier("ExpandButtonText", "style", PKG);
            if (style != 0) title.setTextAppearance(style); else { title.setTextSize(12); title.setTypeface(android.graphics.Typeface.DEFAULT_BOLD); }
            title.setTextColor(ink);
            title.setSingleLine(true);
            title.setEllipsize(android.text.TextUtils.TruncateAt.END);
            title.setText("Pixel Suite");
            title.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            title.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            header.addView(title, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            FrameLayout pill = new FrameLayout(c);
            GradientDrawable pb = new GradientDrawable(); pb.setCornerRadius(dp(c, 16)); pb.setColor(color(c, "materialColorTertiary", 0xFF7D5260));
            pill.setBackground(pb);
            ImageView arrows = new ImageView(c);
            int icon = c.getResources().getIdentifier("ic_expand_arrows", "drawable", PKG);
            Drawable d = null;
            try { if (icon != 0) d = c.getResources().getDrawable(icon, c.getTheme()).mutate(); } catch (Throwable ignored) { }
            if (d != null) { d.setTint(color(c, "materialColorOnTertiary", 0xFFFFFFFF)); arrows.setImageDrawable(d); }
            pill.addView(arrows, new FrameLayout.LayoutParams(dp(c, 24), dp(c, 24), Gravity.CENTER));
            header.addView(pill, new LayoutParams(dp(c, 40), dp(c, 32)));
            header.setContentDescription(I18n.cs("Show Pixel Suite shortcuts"));
            header.setOnClickListener(v -> toggle(!open, true));
            addView(header, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(c, 52)));

            body = new LinearLayout(c) {
                @Override public boolean hasOverlappingRendering() { return false; }
                @Override protected void onMeasure(int w, int h) {
                    super.onMeasure(w, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                    int natural = getMeasuredHeight(), mode = MeasureSpec.getMode(h), size = MeasureSpec.getSize(h);
                    setMeasuredDimension(getMeasuredWidth(), mode == MeasureSpec.EXACTLY ? size : mode == MeasureSpec.AT_MOST ? Math.min(size, natural) : natural);
                }
            };
            body.setOrientation(VERTICAL);
            for (View row : rows) {
                if (row.getParent() instanceof ViewGroup) ((ViewGroup) row.getParent()).removeView(row);
                body.addView(row, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                startPadding(row);
            }
            open = prefs(c).getBoolean("open", false);
            size.value = size.target = fade.value = fade.target = open ? 1f : 0f;
            addView(body, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, open ? ViewGroup.LayoutParams.WRAP_CONTENT : 0));
            body.setAlpha(open ? 1f : 0f);
        }

        private int measureWant = -1, fixedPart = -1; private boolean clampedAhead; private long glideWait;
        @Override protected void onMeasure(int w, int h) {
            try {
                if (running && measureWant > 0 && fixedPart >= 0 && body.getLayoutParams() != null) {
                    int others = othersMeasured(w);
                    if (others >= 0) {
                        int need = measureWant - fixedPart - others, full = bodyFull();
                        int hb = Math.max(0, Math.min(full, need));

                        clampedAhead = need < 0 || need > full;
                        body.getLayoutParams().height = hb;
                    }
                }
            } catch (Throwable t) { measureWant = -1; Health.caught(t); }
            super.onMeasure(w, h);
        }

        private int othersNow(ViewGroup menu, boolean unused) {
            int sum = 0, n = 0;
            for (int i = 0; i < menu.getChildCount(); i++) {
                View k = menu.getChildAt(i);
                if (k == this || k.getVisibility() == View.GONE) continue;
                ViewGroup.LayoutParams p = k.getLayoutParams();
                int m = p instanceof ViewGroup.MarginLayoutParams ? ((ViewGroup.MarginLayoutParams) p).topMargin + ((ViewGroup.MarginLayoutParams) p).bottomMargin : 0;
                sum += k.getHeight() + m; n++;
            }
            return n == 0 ? -1 : sum;
        }

        private int othersMeasured(int ourWidthSpec) {
            ViewGroup menu = (ViewGroup) popup;
            ViewGroup.LayoutParams own = getLayoutParams();
            int ownH = own instanceof ViewGroup.MarginLayoutParams ? ((ViewGroup.MarginLayoutParams) own).leftMargin + ((ViewGroup.MarginLayoutParams) own).rightMargin : 0;
            int inner = MeasureSpec.getSize(ourWidthSpec) + ownH;
            int tall = menu.getParent() instanceof View && ((View) menu.getParent()).getHeight() > 0 ? ((View) menu.getParent()).getHeight() : 1 << 14;
            int sum = 0, n = 0;
            for (int i = 0; i < menu.getChildCount(); i++) {
                View k = menu.getChildAt(i);
                if (k == this || k.getVisibility() == View.GONE) continue;
                ViewGroup.LayoutParams p = k.getLayoutParams();
                int mh = 0, mv = 0;
                if (p instanceof ViewGroup.MarginLayoutParams) { ViewGroup.MarginLayoutParams q = (ViewGroup.MarginLayoutParams) p; mh = q.leftMargin + q.rightMargin; mv = q.topMargin + q.bottomMargin; }

                int ws = k.getWidth() > 0 ? MeasureSpec.makeMeasureSpec(k.getWidth(), MeasureSpec.EXACTLY) : p.width >= 0 ? MeasureSpec.makeMeasureSpec(p.width, MeasureSpec.EXACTLY) : MeasureSpec.makeMeasureSpec(Math.max(0, inner - mh), p.width == ViewGroup.LayoutParams.MATCH_PARENT ? MeasureSpec.EXACTLY : MeasureSpec.AT_MOST);
                int hs = p.height >= 0 ? MeasureSpec.makeMeasureSpec(p.height, MeasureSpec.EXACTLY) : MeasureSpec.makeMeasureSpec(tall, MeasureSpec.AT_MOST);
                k.measure(ws, hs);
                sum += k.getMeasuredHeight() + mv; n++;
            }
            return n == 0 ? -1 : sum;
        }

        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
            super.onLayout(changed, l, t, r, b);
            plainRows();
            clearIcons();
            if (changed && ComposeMenu.paintsCards()) ComposeMenu.refreshCards();
        }

        private final float radius;
        private final android.graphics.Paint cardPaint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private int cardColor; private boolean cardKnown; private int padFixes;

        boolean hostPaints() {
            try {
                if (Xp.getAdditionalInstanceField(popup, "pixelsuite_panel") != null) return true;
                Drawable bg = ((View) popup).getBackground();
                if (bg instanceof BackdropSurface) {
                    java.util.List<RectF> cards = ((BackdropSurface) bg).cardRects;
                    if (cards == null) return true;
                    float top = getTop() + getTranslationY(), mid = top + getHeight() / 2f;
                    for (RectF r : cards) if (r.top <= mid && r.bottom >= mid) return true;
                }
            } catch (Throwable ignored) { }
            return false;
        }

        int cardColor() {
            if (cardKnown) return cardColor;
            Context c = getContext();
            int v = FrostedSurface.holdMenuColor(c);
            cardColor = v; cardKnown = true;
            return v;
        }

        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); cardKnown = false; }

        @Override protected void onDraw(android.graphics.Canvas canvas) {
            super.onDraw(canvas);
            try {
                if (hostPaints()) return;
                cardPaint.setColor(cardColor());
                canvas.drawRoundRect(0, 0, getWidth(), getHeight(), radius, radius, cardPaint);
                if (SuperDark.inEffect(getContext())) DarkChips.drawRim(canvas, 0, 0, getWidth(), getHeight(), radius, 255);
            } catch (Throwable t) { Health.caught(t); }
        }

        private static void startPadding(View row) {
            try {
                Object t = LauncherFeatures.get(row, "mBubbleText");
                if (!(t instanceof TextView)) return;
                TextView label = (TextView) t;
                int l = label.getPaddingLeft(), r = label.getPaddingRight();
                if (l == r) return;
                label.setPaddingRelative(Math.max(l, r), label.getPaddingTop(), Math.min(l, r), label.getPaddingBottom());
                label.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            } catch (Throwable t) { Health.caught(t); }
        }

        private void clearIcons() {
            if (padFixes >= 2) return;
            boolean any = false;
            for (int i = 0; i < body.getChildCount(); i++) if (MenuCheck.textOverIcon(body.getChildAt(i)) != null) { startPadding(body.getChildAt(i)); any = true; }
            if (any) { padFixes++; Health.trace("MenuSection", "menu: a row's text reached under its icon, padding set again (" + padFixes + ")"); bodyHeight = -1; }
        }

        private void plainRows() {
            for (int i = 0; i < body.getChildCount(); i++) {
                View row = body.getChildAt(i);
                try {
                    if (row.getBackground() != null && !"pixelsuite_plain".equals(row.getTag(R_PLAIN))) {
                        Drawable bg = row.getBackground().mutate();
                        clear(bg);
                        row.setTag(R_PLAIN, "pixelsuite_plain");
                        row.setElevation(0f);
                        row.invalidate();
                    }
                    if (row.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                        ViewGroup.MarginLayoutParams m = (ViewGroup.MarginLayoutParams) row.getLayoutParams();
                        if (m.topMargin != 0 || m.bottomMargin != 0) { m.topMargin = 0; m.bottomMargin = 0; row.setLayoutParams(m); bodyHeight = -1; }
                    }
                } catch (Throwable ignored) { }
            }
        }

        private static void clear(Drawable d) {
            if (d instanceof RippleDrawable) {
                RippleDrawable r = (RippleDrawable) d;
                for (int i = 0; i < r.getNumberOfLayers(); i++) if (r.getId(i) != android.R.id.mask) clear(r.getDrawable(i));
            } else if (d instanceof android.graphics.drawable.LayerDrawable) {
                android.graphics.drawable.LayerDrawable l = (android.graphics.drawable.LayerDrawable) d;
                for (int i = 0; i < l.getNumberOfLayers(); i++) clear(l.getDrawable(i));
            } else if (d instanceof GradientDrawable) {
                ((GradientDrawable) d).setColor(0);
            } else if (d instanceof android.graphics.drawable.ColorDrawable) {
                ((android.graphics.drawable.ColorDrawable) d).setColor(0);
            }
        }

        int bodyFull() {
            if (bodyHeight < 0) {
                int w = getWidth() > 0 ? getWidth() : dp(getContext(), 216);
                body.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
                bodyHeight = body.getMeasuredHeight();
            }
            return bodyHeight;
        }

        int fullHeight() { return dp(getContext(), 52) + (open ? bodyFull() : 0); }

        boolean busy() { return running; }

        private Object stockBefore;
        long closedAt;

        boolean wasList;

        private boolean crowded;

        boolean bothNow() { return ComposeMenu.onePanel() || (both(getContext()) && !crowded); }

        private void wake() {
            try {
                Object vm = LauncherFeatures.get(popup, "viewModel");
                Object section = LauncherFeatures.get(vm, "expandedSection$delegate");
                if (section.getClass().getMethod("getValue").invoke(section) != null) return;
                Object pick = stockBefore;
                if (pick == null) for (String n : new String[] {"com.android.launcher3.popup.ui.ExpandedSection", "com.android.launcher3.popup.ExpandedSection", "com.android.launcher3.popup.ui.PopupViewModel$ExpandedSection"}) {
                    try {
                        Class<?> k = Class.forName(n, false, popup.getClass().getClassLoader());
                        try { Field sf = k.getDeclaredField("SYSTEM"); sf.setAccessible(true); pick = sf.get(null); } catch (Throwable noField) { }
                        if (pick == null) { Object[] all = k.getEnumConstants(); if (all != null && all.length > 0) pick = all[0]; }
                        if (pick != null) break;
                    } catch (Throwable ignored) { }
                }
                if (pick == null) { Health.problem("MenuSection", "launcher card names not found", "the launcher's card names (ExpandedSection) weren't found; the menu falls back to its plain list"); wasList = false; style("LIST"); return; }
                for (Method m : section.getClass().getMethods()) if (m.getName().equals("setValue") && m.getParameterTypes().length == 1) { m.invoke(section, pick); break; }
            } catch (Throwable t) { Health.problem("MenuSection", "launcher cards not redrawn", "the launcher's menu state couldn't be changed (redraw): " + t); wasList = false; style("LIST"); }
        }

        void watchFit() {
            if (!both(getContext()) || ComposeMenu.onePanel()) return;
            final View menu = (View) popup;

            show(menu, false);
            final long start = android.os.SystemClock.uptimeMillis();
            final int[] frames = {0}, calm = {0};
            final android.view.ViewTreeObserver.OnPreDrawListener watch = new android.view.ViewTreeObserver.OnPreDrawListener() {
                @Override public boolean onPreDraw() {
                    try {
                        boolean give = !menu.isAttachedToWindow() || ++frames[0] > 14 || android.os.SystemClock.uptimeMillis() - start > 260;
                        if (!give) {
                            if (menu.getHeight() <= 0) return true;
                            String why = overflow(0);
                            if (why != null) {
                                calm[0] = 0;
                                if (!crowded) { crowded = true; Health.trace("MenuSection", "menu: both open " + why + ", one at a time for this menu"); closeStock(); }
                                placeAgain();
                                return true;
                            }
                            if (++calm[0] < 2) return true;
                        }
                        menu.getViewTreeObserver().removeOnPreDrawListener(this);
                        show(menu, true);
                        if (give && menu.isAttachedToWindow() && overflow(0) != null) Health.trace("MenuSection", "menu: shown after " + frames[0] + " frames while it still " + overflow(0));
                    } catch (Throwable t) { show(menu, true); Health.caught(t); }
                    return true;
                }
            };
            menu.getViewTreeObserver().addOnPreDrawListener(watch);
            menu.postDelayed(new Runnable() { @Override public void run() { try { menu.getViewTreeObserver().removeOnPreDrawListener(watch); } catch (Throwable ignored) { } show(menu, true); } }, 340);
        }

        private static java.lang.reflect.Method transitionAlpha;
        private static void show(View menu, boolean yes) {
            try {
                if (transitionAlpha == null) transitionAlpha = View.class.getMethod("setTransitionAlpha", float.class);
                transitionAlpha.invoke(menu, yes ? 1f : 0f);
            } catch (Throwable t) { Health.caught(t); }
        }

        String overflow(int extra) {
            try {
                ViewGroup menu = (ViewGroup) popup;
                if (!(menu.getParent() instanceof ViewGroup) || menu.getHeight() <= 0) return null;
                ViewGroup layer = (ViewGroup) menu.getParent();
                int top = 0, bottom = 0;
                try { android.graphics.Rect in = (android.graphics.Rect) Xp.callMethod(layer, "getInsets"); top = in.top; bottom = in.bottom; } catch (Throwable ignored) { }
                float mt = menu.getTop() + menu.getTranslationY(), mb = menu.getBottom() + menu.getTranslationY();
                boolean above = true;
                try { above = Boolean.TRUE.equals(Xp.getObjectField(menu, "mIsAboveIcon")); } catch (Throwable ignored) { }
                if (extra > 0) { if (above) mt -= extra; else mb += extra; }
                if (mt < top - 1 || mb > layer.getHeight() - bottom + 1) return "doesn't fit the screen";

                android.graphics.Rect icon = null;
                try { android.graphics.Rect t = new android.graphics.Rect(); Xp.callMethod(menu, "getTargetObjectLocation", t); if (!t.isEmpty()) icon = t; } catch (Throwable ignored) { }
                if (icon == null) icon = DrawerPopupLayout.iconRect(menu, layer);
                if (icon == null) return null;
                int slack = dp(getContext(), 8);
                float ml = menu.getLeft() + menu.getTranslationX(), mr = menu.getRight() + menu.getTranslationX();
                boolean covers = mb > icon.top + slack && mt < icon.bottom - slack && mr > icon.left + slack && ml < icon.right - slack;
                if (!covers) return null;
                float h = mb - mt;
                int ceiling = top; try { if (DrawerPopupLayout.eligible(popup)) ceiling = Math.max(top, DrawerPopupLayout.floor(layer)); } catch (Throwable ignored) { }
                boolean room = icon.top - ceiling >= h + slack || layer.getHeight() - bottom - icon.bottom >= h + slack;
                return room || (!ComposeMenu.onePanel() && both(getContext()) && !crowded) ? "covers its icon" : null;
            } catch (Throwable t) { return null; }
        }

        boolean fitCheck() {
            try {
                if (!isAttachedToWindow() || !open || crowded || !both(getContext()) || ComposeMenu.onePanel()) return false;
                String why = overflow(0);
                if (why == null) return false;
                crowded = true;
                Health.trace("MenuSection", "menu: both open " + why + ", one at a time for this menu");
                closeStock();
                return true;
            } catch (Throwable ignored) { return false; }
        }

        private boolean style(String want) {
            try {
                Object vm = LauncherFeatures.get(popup, "viewModel");
                Object state = LauncherFeatures.get(vm, "state$delegate");
                Object ui = state.getClass().getMethod("getValue").invoke(state);
                if (ui == null) return false;
                Field sf = ui.getClass().getDeclaredField("mainSegmentsStyle"); sf.setAccessible(true);
                Object now = sf.get(ui);
                if (!(now instanceof Enum) || want.equals(((Enum<?>) now).name())) return false;
                Object target = null;
                for (Object c : now.getClass().getEnumConstants()) if (((Enum<?>) c).name().equals(want)) target = c;
                if (target == null) return false;
                java.lang.reflect.Constructor<?> make = ui.getClass().getDeclaredConstructor(List.class, List.class, List.class, now.getClass());
                make.setAccessible(true);
                Object next = make.newInstance(get(ui, "compactSystemShortcuts"), get(ui, "standardSystemShortcuts"), get(ui, "deepShortcuts"), target);
                for (Method m : state.getClass().getMethods()) if (m.getName().equals("setValue") && m.getParameterTypes().length == 1) { m.invoke(state, next); break; }
                Health.trace("MenuSection", "menu: style " + ((Enum<?>) now).name() + " -> " + want);
                return true;
            } catch (Throwable t) { Health.problem("MenuSection", "menu style not switched", "the launcher's menu couldn't be switched to " + want + " (its Actions / Shortcuts headers may not answer taps): " + t); return false; }
        }

        private static Object get(Object o, String name) throws Exception { Field f = o.getClass().getDeclaredField(name); f.setAccessible(true); return f.get(o); }

        void toggle(boolean want, boolean restore) {
            if (want == open) return;
            open = want;
            Health.trace("MenuSection", "menu: Pixel Suite section " + (open ? "opened" : "closed") + (restore ? " by its own arrow" : " for a stock card"));
            prefs(getContext()).edit().putBoolean("open", open).apply();
            bodyFull();
            if (Float.isNaN(xAtFirst)) { xAtFirst = ((View) popup).getX(); oursAtFirst = PopupAbove.ours(popup); }
            if (holdEdge == 0) startHold();
            try {
                ViewGroup menu = (ViewGroup) popup;
                squeezed = 0; glideWait = 0; clampedAhead = false;
                swAt = System.nanoTime(); swMenu0 = menu.getHeight(); hMin = hMax = swMenu0; swStock0 = swMenu0 - body.getHeight(); swMoved = false; stockLast = swStock0;

                if (open && !running && body.getHeight() == 0 && swMenu0 > 0) stockWhenClosed = swMenu0;

                if (!open && !running && body.getHeight() >= bodyFull() - 1 && swMenu0 > 0) stockWhenOpen = swMenu0 - body.getHeight();
                ends(true);
            } catch (Throwable ignored) { swMenu0 = -1; }
            size.target = fade.target = open ? 1f : 0f;

            if (open && !crowded && both(getContext()) && !ComposeMenu.onePanel() && overflow(bodyFull()) != null) {
                crowded = true;
                Health.trace("MenuSection", "menu: both open wouldn't fit with the section open, one at a time for this menu");
            }
            if (open) closeStock();
            else if (wasList && !bothNow()) wake();
            else if (restore) reopenStock();
            describe(popup, "after the section " + (open ? "opened" : "closed"));
            MenuCheck.later(popup, this, open ? "section opened" : "section closed");
            if (!running) { running = true; last = 0; Choreographer.getInstance().postFrameCallback(this); }
        }

        void closeStock() {
            if (bothNow()) return;
            if (style("ACCORDION")) wasList = true;
            try {
                Object vm = LauncherFeatures.get(popup, "viewModel");
                Object ui = LauncherFeatures.get(vm, "state$delegate");
                Object state = ui.getClass().getMethod("getValue").invoke(ui);
                Field style = state.getClass().getDeclaredField("mainSegmentsStyle");
                style.setAccessible(true);
                Object s = style.get(state);
                if (!(s instanceof Enum) || !"ACCORDION".equals(((Enum<?>) s).name())) { Health.trace("MenuSection", "menu: stock cards not cleared, style " + s); return; }
                Object section = LauncherFeatures.get(vm, "expandedSection$delegate");
                Object was = section.getClass().getMethod("getValue").invoke(section);
                if (was != null) stockBefore = was;
                for (Method m : section.getClass().getMethods()) if (m.getName().equals("setValue") && m.getParameterTypes().length == 1) { m.invoke(section, (Object) null); break; }
                closedAt = android.os.SystemClock.uptimeMillis();
            } catch (Throwable t) { Health.problem("MenuSection", "launcher cards not closed", "the launcher's cards couldn't be closed when the Pixel Suite section opened: " + t); }
        }

        void reopenStock() {
            if (stockBefore == null || bothNow()) return;
            try {
                Object vm = LauncherFeatures.get(popup, "viewModel");
                Object section = LauncherFeatures.get(vm, "expandedSection$delegate");
                if (section.getClass().getMethod("getValue").invoke(section) != null) return;
                for (Method m : section.getClass().getMethods()) if (m.getName().equals("setValue") && m.getParameterTypes().length == 1) { m.invoke(section, stockBefore); break; }
            } catch (Throwable ignored) { }
        }

        @Override public void doFrame(long now) {
            if (!isAttachedToWindow()) { running = false; return; }
            float hz = 60f;
            try { if (getDisplay() != null) hz = getDisplay().getRefreshRate(); } catch (Throwable ignored) { }
            float dt = last == 0 ? 1f / Math.max(30f, Math.min(240f, hz)) : Math.min(0.05f, (now - last) / 1e9f);
            last = now;

            ViewGroup menuNow = (ViewGroup) popup;
            int full = bodyFull(), stockNow = menuNow.getHeight() - body.getHeight();
            if (!swMoved && (swStock0 < 0 || Math.abs(stockNow - swStock0) > 3 || now - swAt > 70_000_000L || bothNow())) swMoved = true;
            int stockEnd = open ? stockWhenOpen : stockWhenClosed;

            if (last != 0 && clampedAhead && glideWait < 150_000_000L && clamp((now - swAt - glideWait) / 330e6f) < 0.5f) glideWait += now - last;
            float glide = clamp((now - swAt - glideWait) / 330e6f);
            boolean guided = swMenu0 > 0 && stockEnd > 0;
            if (guided || swMoved) size.step(dt);
            fade.step(dt);
            float p = fade.value;
            body.setAlpha(open ? clamp((p - 0.2f) / 0.8f) : clamp((p - 0.2f) / 0.8f));
            ViewGroup.LayoutParams lp = body.getLayoutParams();
            int h = Math.max(0, Math.round(full * size.value));
            measureWant = -1;
            if (guided) {
                float k = 1f - (float) Math.pow(1f - glide, 2.4);
                int wantTotal = Math.round(swMenu0 + ((open ? full : 0) + stockEnd - swMenu0) * k);
                int want = wantTotal - stockNow;
                h = Math.max(0, Math.min(full, want));
                if (glide >= 1f) h = open ? full : 0;

                else { int others = othersNow(menuNow, false); if (others >= 0) { fixedPart = menuNow.getHeight() - body.getHeight() - others; measureWant = wantTotal; } }
            }
            lp.height = h;
            body.setLayoutParams(lp);

            if (rowFull > 0 && body.getHeight() > 0 && body.getChildCount() > 0) {
                int r0 = body.getChildAt(0).getHeight();
                if (r0 > 0 && r0 < rowFull - 2 && squeezed++ == 0 && ++sSqueezes >= 2)
                    Health.problem("MenuSection", "section rows squeezed while switching", "the Pixel Suite section's rows were squeezed to " + r0 + " px (full " + rowFull + " px) while it opened or closed, " + sSqueezes + " times");
            }
            boolean stockStill = stockNow == stockLast; stockLast = stockNow;
            int menuH = menuNow.getHeight(); if (menuH > 0) { hMin = Math.min(hMin, menuH); hMax = Math.max(hMax, menuH); }
            if (ComposeMenu.paintsCards()) ComposeMenu.refreshCards();
            if (guided ? glide >= 1f && stockStill && fade.done() : size.done() && fade.done()) {
                running = false;
                measureWant = -1;
                lp.height = open ? ViewGroup.LayoutParams.WRAP_CONTENT : 0;
                body.setLayoutParams(lp);

                final boolean endedOpen = open;
                postDelayed(new Runnable() { @Override public void run() {
                    try {
                        if (running || open != endedOpen || !isAttachedToWindow()) return;
                        int end = ((ViewGroup) popup).getHeight(), st = end - body.getHeight();
                        if (st > 0) { if (endedOpen) stockWhenOpen = st; else stockWhenClosed = st; ends(false); }

                        if (swMenu0 > 0 && end > 0) {
                            int over = Math.max(hMax - Math.max(swMenu0, end), Math.min(swMenu0, end) - hMin);
                            if (over > 40) {
                                sJumps++;
                                Health.trace("MenuSection", "menu: the menu's height went " + over + " px past its start and end while the section " + (endedOpen ? "opened" : "closed") + " (" + swMenu0 + " -> " + end + " px, " + hMin + " to " + hMax + ")");
                                if (sJumps >= 2) Health.problem("MenuSection", "menu jumped while the Pixel Suite section switched", "the menu's height went " + over + " px past where it started and ended (" + swMenu0 + " -> " + end + " px), " + sJumps + " times");
                            } else sJumps = 0;
                        }
                    } catch (Throwable error) { Health.caught(error); }
                } }, 400);
                post(this::keepOnScreen);
                post(new Runnable() { @Override public void run() { if (fitCheck()) postDelayed(new Runnable() { @Override public void run() { placeAgain(); } }, 220); } });

                final boolean keep = oursAtFirst && Math.abs(((View) popup).getX() - xAtFirst) < 2f;
                if (!open && PopupAbove.ours(popup) && keep) Health.trace("MenuSection", "menu: the section closed; the menu stays where it opened (placed by Pixel Suite at its first switch)");
                if (!open && PopupAbove.ours(popup) && !keep) postDelayed(new Runnable() { @Override public void run() { if (isAttachedToWindow() && !open && !running) placeAgain(); } }, 220);
                if (open && body.getChildCount() > 0) post(new Runnable() { @Override public void run() { if (open && !running && body.getChildCount() > 0) rowFull = body.getChildAt(0).getHeight(); } });
                return;
            }
            Choreographer.getInstance().postFrameCallback(this);
        }

        private void keepOnScreen() {
            try { if (overflow(0) != null) placeAgain(); } catch (Throwable ignored) { }
        }

        private void ends(boolean load) {
            try {
                String key = endsKey();
                if (key == null) return;
                synchronized (sEnds) {
                    int[] e = sEnds.get(key);
                    if (load) { if (e != null) { if (stockWhenOpen <= 0) stockWhenOpen = e[0]; if (stockWhenClosed <= 0) stockWhenClosed = e[1]; } }
                    else { if (e == null) { e = new int[]{-1, -1}; sEnds.put(key, e); } if (stockWhenOpen > 0) e[0] = stockWhenOpen; if (stockWhenClosed > 0) e[1] = stockWhenClosed; }
                }
            } catch (Throwable t) { Health.caught(t); }
        }
        private String endsKey() {
            View m = (View) popup;
            if (m.getWidth() <= 0) return null;
            Object info = null; try { info = LauncherFeatures.get(popup, "itemInfo"); } catch (Throwable ignored) { }
            if (info == null) return null;
            Object who = null; try { who = Xp.callMethod(info, "getTargetComponent"); } catch (Throwable ignored) { }
            if (who == null) try { who = LauncherFeatures.get(info, "title"); } catch (Throwable ignored) { }
            Object where = null; try { where = LauncherFeatures.get(info, "container"); } catch (Throwable ignored) { }
            return who == null ? null : who + "|" + where + "|" + m.getWidth() + "|" + (wasList ? "list" : "cards");
        }

        private void startHold() {
            try {
                View m = (View) popup;
                if (!(m.getParent() instanceof ViewGroup) || m.getHeight() <= 0) return;
                ViewGroup layer = (ViewGroup) m.getParent();
                android.graphics.Rect icon = null;
                try { android.graphics.Rect t = new android.graphics.Rect(); Xp.callMethod(m, "getTargetObjectLocation", t); if (!t.isEmpty()) icon = t; } catch (Throwable ignored) { }
                if (icon == null) icon = DrawerPopupLayout.iconRect((ViewGroup) m, layer);
                float top = m.getY(), bottom = top + m.getHeight();
                holdEdge = icon != null && bottom <= icon.top + dp(getContext(), 8) ? 1 : 2;
                holdX = m.getX(); holdY = holdEdge == 1 ? bottom : top;
                Health.trace("MenuSection", "menu: held at x " + Math.round(holdX) + ", its " + (holdEdge == 1 ? "bottom" : "top") + " at y " + Math.round(holdY) + (icon == null ? "" : " (icon " + icon.top + "-" + icon.bottom + ")") + " while it stays open");
            } catch (Throwable t) { holdEdge = 0; Health.caught(t); }
        }

        void holdNow(View m) {
            int h = m.getHeight();
            if (h <= 0 || !(m.getParent() instanceof ViewGroup)) return;
            ViewGroup layer = (ViewGroup) m.getParent();
            android.graphics.Rect in = new android.graphics.Rect();
            try { in = (android.graphics.Rect) Xp.callMethod(layer, "getInsets"); } catch (Throwable ignored) { }
            boolean drawer = false; try { drawer = DrawerPopupLayout.eligible(m); } catch (Throwable ignored) { }
            int min = in.top, max = layer.getHeight() - in.bottom;
            if (drawer) { try { min = Math.max(min, DrawerPopupLayout.floor(layer)); } catch (Throwable ignored) { } max -= dp(getContext(), 12); }
            float y = holdEdge == 1 ? holdY - h : holdY;
            if (y < min - 1 || y + h > max + 1) {
                holdEdge = 0;
                Health.trace("MenuSection", "menu: no longer held (" + h + " px high it wouldn't fit between " + min + " and " + max + " at y " + Math.round(y) + "), placed again on the next frame");

                final View menu = m;
                m.postOnAnimation(new Runnable() { public void run() { try { if (menu.isAttachedToWindow()) placeAgain(); } catch (Throwable t) { Health.caught(t); } } });
                return;
            }
            if (Math.abs(m.getX() - holdX) > 0.5f) m.setX(holdX);
            if (Math.abs(m.getY() - y) > 0.5f) m.setY(y);
        }

        void placeAgain() {
            if (holdEdge != 0) { Health.trace("MenuSection", "menu: stays where it is (held) instead of being placed again"); return; }
            try {
                ViewGroup menu = (ViewGroup) popup;
                if (Xp.getAdditionalInstanceField(popup, "pixelsuite_compact_menu") != null) { if (!PopupAbove.orient(menu)) Health.problem("MenuSection", "menu not placed again", "a menu that no longer fit where it was held couldn't be placed again by the launcher (see the handled errors)"); }
                else PopupAbove.place(menu);
                menu.requestLayout();
            } catch (Throwable t) { Health.caught(t); Health.problem("MenuSection", "menu not placed again", "a menu that no longer fit where it was held couldn't be placed again: " + t); }
        }

        private static float clamp(float v) { return v < 0 ? 0 : v > 1 ? 1 : v; }
    }

    private static final class Spring {
        final float damping, stiffness = 300f;
        float value, target, velocity;
        Spring(float damping) { this.damping = damping; }
        void step(float dt) {
            float c = 2f * damping * (float) Math.sqrt(stiffness);
            int n = Math.max(1, Math.round(dt / 0.004f));
            float h = dt / n;
            for (int i = 0; i < n; i++) {
                float a = -stiffness * (value - target) - c * velocity;
                velocity += a * h;
                value += velocity * h;
            }
            if (done()) { value = target; velocity = 0; }
        }
        boolean done() { return Math.abs(value - target) < 0.002f && Math.abs(velocity) < 0.01f; }
    }

}
