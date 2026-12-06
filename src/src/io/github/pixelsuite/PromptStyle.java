package io.github.pixelsuite;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.HashMap;
import java.util.Map;

final class PromptStyle {
    private PromptStyle() {}
    static final String[] OURS = { "Please authenticate to proceed", "Confirm it's you to lock this app", "Confirm it's you to unlock this app", "Confirm it's you to lock this folder", "Confirm it's you to unlock this folder",
            "Confirm it's you to change privacy settings",
            "Confirm it's you to uninstall this app", "Confirm it's you to disable this app", "Confirm it's you to pause this app",
            "Confirm it's you to remove this app", "Confirm it's you to remove this folder",
            "Confirm it's you to uninstall this core app", "Confirm it's you to disable this core app" };
    static final String CORE_UNINSTALL = "Confirm it's you to uninstall this core app", CORE_DISABLE = "Confirm it's you to disable this core app";
    static final String WARNING = "Warning: Disabling or uninstalling this system-integrated application may compromise Pixel Suite functionality and system stability.";
    private static boolean pinText(CharSequence t) { return "Pin".contentEquals(t) || "Use PIN".contentEquals(t) || "PIN".contentEquals(t); }
    private static final Map<String, Object[]> apps = new HashMap<String, Object[]>();

    static void install(ClassLoader cl) {
        try {
            Class<?> container; try { container = Xp.findClass("com.android.systemui.biometrics.AuthContainerView", cl); } catch (RuntimeException moved) { container = Xp.findClass("com.android.systemui.biometrics.prompt.ui.AuthContainerView", cl); }
            Xp.hookAllMethods(container, "onAttachedToWindow", new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    try {
                        final View root = (View) p.thisObject;
                        if (Xp.getAdditionalInstanceField(root, "pixelsuite_prompt") != null) return;
                        ViewTreeObserver.OnGlobalLayoutListener l = new ViewTreeObserver.OnGlobalLayoutListener() {
                            public void onGlobalLayout() { try { style(root); } catch (Throwable ignored) { } }
                        };
                        root.getViewTreeObserver().addOnGlobalLayoutListener(l);
                        Xp.setAdditionalInstanceField(root, "pixelsuite_prompt", l);
                    } catch (Throwable error) { Health.caught(error); }
                }
            });
            for (java.lang.reflect.Method m : container.getDeclaredMethods()) {
                final String low = m.getName().toLowerCase(java.util.Locale.ROOT);
                if (!low.contains("away") && !low.contains("dismiss") && !low.contains("removewindow") && !low.equals("ondetachedfromwindow")) continue;
                try {
                    Xp.hookMethod(m, new Xp.Callback() {
                        @Override protected void beforeHookedMethod(Xp.Param p) {
                            try {
                                View panel = panel((View) p.thisObject);
                                Object d = panel == null ? null : Xp.getAdditionalInstanceField(panel, "pixelsuite_frost_d");
                                if (d instanceof PillFrost) { if (low.equals("ondetachedfromwindow")) ((PillFrost) d).gone(); else ((PillFrost) d).ride(); }
                            } catch (Throwable ignored) { }
                        }
                    });
                } catch (Throwable ignored) { }
            }
            warmLater(0);
        } catch (Throwable error) { Health.caught(error); }
    }

    private static View find(View root, String name) {
        int id = root.getResources().getIdentifier(name, "id", "com.android.systemui");
        return id == 0 ? null : root.findViewById(id);
    }
    private static boolean ours(View root) {
        View logo = find(root, "logo_description"), desc = find(root, "description");
        boolean named = logo instanceof TextView && "Pixel Suite".contentEquals(((TextView) logo).getText());
        boolean marked = logo instanceof TextView && Boolean.TRUE.equals(Xp.getAdditionalInstanceField(logo, "pixelsuite_ours"));
        if (!named && !marked) return false;
        if (!(desc instanceof TextView)) return false;
        CharSequence d = ((TextView) desc).getText();
        for (String s : OURS) if (s.contentEquals(d) || I18n.t(s).contentEquals(d)) return true;
        return false;
    }

    private static void style(View root) {
        if (!ours(root)) return;
        float dp = root.getResources().getDisplayMetrics().density;
        try { frostPanel(root); } catch (Throwable ignored) { }
        logo(root);
        View neg = find(root, "button_negative");
        if (!(neg instanceof TextView) || neg.getVisibility() != View.VISIBLE || !pinText(((TextView) neg).getText())) return;
        final TextView original = (TextView) neg;
        View under = find(root, "indicator");
        if (under == null || under.getVisibility() == View.GONE) under = find(root, "biometric_icon");
        if (under == null || !(under.getParent() instanceof ViewGroup)) return;
        ViewGroup panel = (ViewGroup) under.getParent();
        TextView pin = (TextView) panel.findViewWithTag("pixelsuite_pin");
        if (pin == null) {
            boolean dark = (root.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES;
            pin = new TextView(root.getContext());
            pin.setTag("pixelsuite_pin");
            pin.setText("PIN");
            GradientDrawable pill = new GradientDrawable();
            pill.setCornerRadius(100 * dp);
            pill.setColor(system(root.getContext(), dark ? "system_accent2_700" : "system_accent2_100", dark ? 0xff4a4458 : 0xffe8def8));
            android.content.res.ColorStateList ripple = android.content.res.ColorStateList.valueOf(dark ? 0x33ffffff : 0x22000000);
            pin.setBackground(new android.graphics.drawable.RippleDrawable(ripple, pill, null));
            pin.setTextColor(system(root.getContext(), dark ? "system_accent2_50" : "system_accent2_900", dark ? 0xffe8def8 : 0xff1d192b));
            pin.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            try { pin.setTypeface(android.graphics.Typeface.create("google-sans-text-medium", android.graphics.Typeface.NORMAL)); } catch (Throwable ignored) { }
            pin.setGravity(Gravity.CENTER);
            pin.setContentDescription(I18n.cs("Use PIN"));
            pin.setClickable(true); pin.setFocusable(true);
            pin.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { original.performClick(); } });
            panel.addView(pin, new ViewGroup.MarginLayoutParams(Math.round(150 * dp), Math.round(44 * dp)));
            panel.setClipChildren(false);
        }
        if (original.getAlpha() != 0f) original.setAlpha(0f);
        if (original.isClickable()) original.setClickable(false);
        float tx = (panel.getWidth() - pin.getWidth()) / 2f - pin.getLeft();
        float ty = under.getBottom() + 16 * dp - pin.getTop();
        if (Math.abs(pin.getTranslationX() - tx) > 0.5f) pin.setTranslationX(tx);
        if (Math.abs(pin.getTranslationY() - ty) > 0.5f) pin.setTranslationY(ty);
        pin.setVisibility(original.getVisibility());
        View desc = find(root, "description");
        CharSequence said = desc instanceof TextView ? ((TextView) desc).getText() : null;
        boolean core = said != null && (CORE_UNINSTALL.contentEquals(said) || CORE_DISABLE.contentEquals(said) || I18n.t(CORE_UNINSTALL).contentEquals(said) || I18n.t(CORE_DISABLE).contentEquals(said));
        TextView note = (TextView) panel.findViewWithTag("pixelsuite_core_warning");
        if (core && note == null) {
            note = new TextView(root.getContext());
            note.setTag("pixelsuite_core_warning");
            note.setText(I18n.cs(WARNING));
            note.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
            note.setGravity(Gravity.CENTER);
            if (desc instanceof TextView) note.setTextColor(((TextView) desc).getCurrentTextColor());
            panel.addView(note, new ViewGroup.MarginLayoutParams(Math.round(260 * dp), ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        if (note != null) {
            float nx = (panel.getWidth() - note.getWidth()) / 2f - note.getLeft();
            float ny = under.getBottom() + 16 * dp + pin.getHeight() + 10 * dp - note.getTop();
            if (Math.abs(note.getTranslationX() - nx) > 0.5f) note.setTranslationX(nx);
            if (Math.abs(note.getTranslationY() - ny) > 0.5f) note.setTranslationY(ny);
            note.setVisibility(core ? pin.getVisibility() : View.GONE);
        }
    }

    private static void frostPanel(View root) {
        Context c = root.getContext();
        if (!SurfaceStyle.restyled(c)) return;
        View panel = panel(root);
        if (panel == null || panel.getWidth() == 0 || panel.getBackground() == Xp.getAdditionalInstanceField(panel, "pixelsuite_frost")) return;
        float r = FrostedSurface.dp(c, 28);
        View parent = panel.getParent() instanceof View ? (View) panel.getParent() : root;
        boolean sheet = panel.getBottom() >= parent.getHeight() - FrostedSurface.dp(c, 2);
        int below = sheet ? Math.round(r * 2) : 0;
        PillFrost d = new PillFrost(panel, false);
        d.corner = r;
        panel.setBackgroundTintList(null);
        panel.setBackground(below > 0 ? new android.graphics.drawable.InsetDrawable(d, 0, 0, 0, -below) : d);
        Drawable rim = d.superDark && GlassRim.superDarkRims(c) ? new DoodleOverlay.Rim(r, FrostedSurface.dp(c, 1.5f)) : GlassRim.wanted(c) ? GlassRim.of(c, r) : null;
        panel.setForeground(rim == null ? null : below > 0 ? new android.graphics.drawable.InsetDrawable(rim, 0, 0, 0, -below) : rim);
        panel.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        panel.setClipToOutline(true);
        Xp.setAdditionalInstanceField(panel, "pixelsuite_frost", panel.getBackground());
        Xp.setAdditionalInstanceField(panel, "pixelsuite_frost_d", d);
        leaving(root, panel, d);
    }

    private static void leaving(final View root, final View panel, final PillFrost d) {
        final float step = FrostedSurface.dp(root.getContext(), 24);
        final int[] at = new int[2]; final float[] top = { Float.NaN };
        root.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            public boolean onPreDraw() {
                if (d.gone || d.riding || !root.isAttachedToWindow()) { root.getViewTreeObserver().removeOnPreDrawListener(this); return true; }
                float a = 1f;
                for (View v = panel; v != null; v = v.getParent() instanceof View ? (View) v.getParent() : null) {
                    if (v.getVisibility() != View.VISIBLE) { a = 0f; break; }
                    a *= v.getAlpha();
                }
                panel.getLocationOnScreen(at);
                float y = at[1];
                if (Float.isNaN(top[0]) || y < top[0]) top[0] = y;
                if (y > top[0] + step || a < 0.9f && y > top[0] + 1) d.ride();
                return true;
            }
        });
    }

    private static View panel(View root) {
        View panel = find(root, "panel");
        if (panel != null && panel.getBackground() != null) return panel;
        View title = find(root, "title");
        if (title == null) return null;
        android.graphics.Rect t = new android.graphics.Rect();
        title.getDrawingRect(t);
        try { ((ViewGroup) root).offsetDescendantRectToMyCoords(title, t); } catch (Throwable notInside) { return null; }
        for (android.view.ViewParent p = title.getParent(); p instanceof ViewGroup && p != root.getParent(); p = p.getParent()) {
            ViewGroup g = (ViewGroup) p;
            for (int i = 0; i < g.getChildCount(); i++) {
                View v = g.getChildAt(i);
                Drawable bg = v.getBackground();
                if (bg == null || bg instanceof android.graphics.drawable.ColorDrawable && ((android.graphics.drawable.ColorDrawable) bg).getColor() == 0) continue;
                if (v.getWidth() < root.getWidth() * 0.8f || v.getVisibility() != View.VISIBLE) continue;
                android.graphics.Rect b = new android.graphics.Rect();
                v.getDrawingRect(b);
                try { ((ViewGroup) root).offsetDescendantRectToMyCoords(v, b); } catch (Throwable notInside) { continue; }
                if (b.contains(t)) return v;
            }
            if (p == root) break;
        }
        return null;
    }

    private static boolean aboutApp(View root) {
        View desc = find(root, "description");
        if (!(desc instanceof TextView)) return false;
        String d = String.valueOf(((TextView) desc).getText());
        return !d.contains("folder") && !d.contains("privacy settings");
    }

    private static void logo(final View root) {
        final View icon = find(root, "logo"), name = find(root, "logo_description"), title = find(root, "title");
        if (!(icon instanceof ImageView) || !(name instanceof TextView) || !(title instanceof TextView)) return;
        final String label = String.valueOf(((TextView) title).getText());
        if (label.isEmpty() || label.equals(Xp.getAdditionalInstanceField(name, "pixelsuite_app"))) return;
        if (!aboutApp(root)) return;
        Object[] known; synchronized (apps) { known = apps.get(label); }
        if (known != null) { apply((ImageView) icon, (TextView) name, known, label, false); return; }
        if (Xp.getAdditionalInstanceField(name, "pixelsuite_looking") != null) return;
        Xp.setAdditionalInstanceField(name, "pixelsuite_looking", Boolean.TRUE);
        icon.setAlpha(0f); name.setAlpha(0f);
        final Context c = root.getContext();
        new Thread(new Runnable() { public void run() {
            Object[] found = null;
            try {
                PackageManager pm = c.getPackageManager();
                for (ApplicationInfo ai : pm.getInstalledApplications(0)) {
                    if (label.contentEquals(pm.getApplicationLabel(ai))) { found = new Object[] { pm.getApplicationIcon(ai), label }; break; }
                }
            } catch (Throwable ignored) { }
            if (found != null) synchronized (apps) { apps.put(label, found); }
            final Object[] f = found;
            root.post(new Runnable() { public void run() {
                Xp.setAdditionalInstanceField(name, "pixelsuite_looking", null);
                if (f != null) apply((ImageView) icon, (TextView) name, f, label, true);
                else { icon.animate().alpha(1f).setDuration(120).start(); name.animate().alpha(1f).setDuration(120).start(); }
            } });
        } }, "PixelSuitePromptIcon").start();
    }
    private static void apply(ImageView icon, TextView name, Object[] app, String label, boolean fade) {
        if (!(app[0] instanceof Drawable)) return;
        icon.setImageDrawable((Drawable) app[0]);
        Xp.setAdditionalInstanceField(name, "pixelsuite_ours", Boolean.TRUE);
        name.setText(I18n.cs(String.valueOf(app[1])));
        Xp.setAdditionalInstanceField(name, "pixelsuite_app", label);
        if (fade) { icon.animate().alpha(1f).setDuration(120).start(); name.animate().alpha(1f).setDuration(120).start(); }
        else { icon.setAlpha(1f); name.setAlpha(1f); }
    }

    private static boolean warmed;
    private static void warmLater(final int tries) {
        final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
        h.postDelayed(new Runnable() { public void run() {
            Context c = null;
            try { c = (Context) Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null); } catch (Throwable ignored) { }
            if (c == null) { if (tries < 20) warmLater(tries + 1); return; }
            if (warmed) return;
            warmed = true;
            final Context app = c;
            try {
                app.getContentResolver().registerContentObserver(android.provider.Settings.Secure.getUriFor(PrivacyLock.KEY), false, new android.database.ContentObserver(h) {
                    @Override public void onChange(boolean self) { warm(app); }
                });
            } catch (Throwable ignored) { }
            warm(app);
        } }, tries == 0 ? 0 : 1500);
    }
    private static void warm(final Context c) {
        new Thread(new Runnable() { public void run() {
            try {
                PackageManager pm = c.getPackageManager();
                for (String pkg : PrivacyLock.parse(android.provider.Settings.Secure.getString(c.getContentResolver(), PrivacyLock.KEY))) {
                    try {
                        ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                        String label = String.valueOf(pm.getApplicationLabel(ai));
                        Object[] entry = new Object[] { pm.getApplicationIcon(ai), label };
                        synchronized (apps) { apps.put(label, entry); }
                    } catch (Throwable ignored) { }
                }
            } catch (Throwable error) { Health.caught(error); }
        } }, "PixelSuitePromptWarm").start();
    }

    private static int system(Context c, String name, int fallback) {
        try { int id = Resources.getSystem().getIdentifier(name, "color", "android"); return id == 0 ? fallback : c.getResources().getColor(id, c.getTheme()); }
        catch (Throwable t) { return fallback; }
    }
}
