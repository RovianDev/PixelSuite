package io.github.pixelsuite;

import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.Map;
import java.util.WeakHashMap;

final class NoteText {
    private NoteText() {}
    private static final String BASE = "com.android.systemui.statusbar.notification.row.wrapper.NotificationViewWrapper";

    private static final Map<TextView, int[]> sOwn = new WeakHashMap<TextView, int[]>();
    private static final Map<View, Integer> sWatched = new WeakHashMap<View, Integer>();

    private static final int[][] sWritten = new int[2][]; private static boolean sSaid;

    static void install(ClassLoader cl) {
        try {
            int n = Xp.hookAllMethods(Xp.findClass(BASE, cl), "onContentUpdated", new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    final Object w = p.thisObject; final View root = (View) Xp.getObjectField(w, "mView"); if (root == null) return; final int where = popUp(w, root) ? 1 : 0;
                    if (!w.getClass().getSimpleName().contains("CustomViewWrapper")) { learn(w, where); return; }
                    if (sWatched.put(root, where) == null) root.addOnLayoutChangeListener(new View.OnLayoutChangeListener() {
                        @Override public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) { look(root); }
                    });
                    root.post(new Guarded() { @Override void go() { look(root); } });
                }
            }).size();
            if (n == 0) throw new NoSuchMethodException("onContentUpdated"); Health.solved("NoteText", "Find");
        } catch (Throwable t) { Health.problem("NoteText", "Find", "Android changed its notifications: text apps wrote for a white card may be unreadable: " + t); }
    }

    private static Object field(Object of, String name) { try { return Xp.getObjectField(of, name); } catch (Throwable none) { return null; } }
    private static boolean popUp(Object w, View root) { Object row = field(w, "mRow"), content = row == null ? null : field(row, "mPrivateLayout"); return content != null && field(content, "mHeadsUpChild") == root; }

    private static void learn(Object w, int where) {
        Object title = field(w, "mTitle"), text = field(w, "mText"); if (!(title instanceof TextView)) return;
        int a = ((TextView) title).getCurrentTextColor(), b = text instanceof TextView ? ((TextView) text).getCurrentTextColor() : a;
        float[] hsv = new float[3]; Color.colorToHSV(a, hsv); if (hsv[1] > 0.2f || Color.alpha(a) < 120) return;
        int[] had = sWritten[where]; if (had != null && had[0] == a && had[1] == b) return; sWritten[where] = new int[]{a, b};
        for (Map.Entry<View, Integer> e : new java.util.HashMap<View, Integer>(sWatched).entrySet()) if (e.getValue() == where && e.getKey() != null) look(e.getKey());
    }

    private static void look(View root) {
        try {
            if (root.getWidth() == 0) return; Integer where = sWatched.get(root); int[] own = sWritten[where == null ? 0 : where];
            if (own == null) {
                boolean night = (android.content.res.Resources.getSystem().getConfiguration().uiMode & 48) == 32; own = night ? new int[]{0xE6FFFFFF, 0x99FFFFFF} : new int[]{0xE6000000, 0x99000000};
            }
            boolean dark = light(own[0]) > 0.5f;
            int[] done = new int[1]; walk(root, root, own[0], own[1], dark, done);
        } catch (Throwable t) { if (!sSaid) { sSaid = true; Health.problem("NoteText", "Text", "Text of an app's own notification may be unreadable: " + t); } }
    }

    private static void walk(View v, View root, int title, int text, boolean dark, int[] done) {
        if (v.getVisibility() != View.VISIBLE) return;
        if (v != root && solid(v.getBackground())) return;
        if (v instanceof TextView) { fix((TextView) v, title, text, dark, done); return; }
        if (!(v instanceof ViewGroup)) return; ViewGroup g = (ViewGroup) v;
        for (int i = 0; i < g.getChildCount(); i++) { View k = g.getChildAt(i); if (!covered(g, i, k)) walk(k, root, title, text, dark, done); }
    }

    private static boolean covered(ViewGroup g, int at, View k) {
        for (int i = 0; i < at; i++) {
            View b = g.getChildAt(i); if (b.getVisibility() != View.VISIBLE || b.getLeft() > k.getLeft() || b.getTop() > k.getTop() || b.getRight() < k.getRight() || b.getBottom() < k.getBottom()) continue;
            if (b instanceof ImageView && solid(((ImageView) b).getDrawable()) || solid(b.getBackground())) return true;
        }
        return false;
    }
    private static boolean solid(Drawable d) {
        if (d == null || !d.isVisible()) return false;
        if (d instanceof ColorDrawable) return Color.alpha(((ColorDrawable) d).getColor()) > 110;
        if (d instanceof android.graphics.drawable.RippleDrawable && ((android.graphics.drawable.RippleDrawable) d).getNumberOfLayers() == 0) return false;
        try {
            Drawable.ConstantState s = d.getConstantState(); if (s == null) return true; Drawable copy = s.newDrawable().mutate();
            Bitmap b = Bitmap.createBitmap(9, 9, Bitmap.Config.ARGB_8888); copy.setBounds(0, 0, 9, 9); copy.setState(d.getState()); copy.draw(new Canvas(b));
            int middle = Color.alpha(b.getPixel(4, 4)); b.recycle(); return middle > 110;
        } catch (Throwable t) { return true; }
    }

    private static void fix(TextView v, int title, int text, boolean dark, int[] done) {
        ColorStateList now = v.getTextColors(); int shown = now.getDefaultColor(); int[] own = sOwn.get(v);
        if (own == null || own[1] != shown) sOwn.put(v, own = new int[]{shown, shown});
        int from = own[0], to = readable(from, title, text, dark);
        if (to == shown) return; own[1] = to; v.setTextColor(to); done[0]++;
    }

    static int readable(int c, int title, int text, boolean dark) {
        int a = Color.alpha(c); if (a < 24) return c; float[] hsv = new float[3]; Color.colorToHSV(c, hsv); boolean colored = hsv[1] > 0.35f && hsv[2] > 0.25f;

        float l = light(c), card = dark ? colored ? 0.012f : 0.06f : 0.9f; l = card + (l - card) * a / 255f;
        float contrast = (Math.max(l, card) + 0.05f) / (Math.min(l, card) + 0.05f); if (contrast >= 4f) return c;
        if (colored) {
            float[] hsl = hsl(c); for (int i = 0; i < 24; i++) { hsl[2] = Math.max(0, Math.min(1, hsl[2] + (dark ? 0.035f : -0.035f))); int n = rgb(hsl); float ln = light(n); if ((Math.max(ln, card) + 0.05f) / (Math.min(ln, card) + 0.05f) >= 4f) return n; }
            return title;
        }
        float strong = dark ? 1 - light(c) : light(c);
        return a > 200 && strong > (dark ? 0.955f : 0.8f) ? title : text;
    }
    private static float light(int c) { return 0.2126f * line(Color.red(c)) + 0.7152f * line(Color.green(c)) + 0.0722f * line(Color.blue(c)); }
    private static float line(int v) { float f = v / 255f; return f <= 0.04045f ? f / 12.92f : (float) Math.pow((f + 0.055f) / 1.055f, 2.4f); }
    private static float[] hsl(int c) {
        float r = Color.red(c) / 255f, g = Color.green(c) / 255f, b = Color.blue(c) / 255f, max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), d = max - min, l = (max + min) / 2, h = 0, s = d == 0 ? 0 : d / (1 - Math.abs(2 * l - 1));
        if (d != 0) h = max == r ? ((g - b) / d) % 6 : max == g ? (b - r) / d + 2 : (r - g) / d + 4; h *= 60; if (h < 0) h += 360; return new float[]{h, s, l};
    }
    private static int rgb(float[] x) {
        float c = (1 - Math.abs(2 * x[2] - 1)) * x[1], m = x[2] - c / 2, k = c * (1 - Math.abs((x[0] / 60) % 2 - 1)); float r = 0, g = 0, b = 0;
        switch ((int) (x[0] / 60)) { case 0: r = c; g = k; break; case 1: r = k; g = c; break; case 2: g = c; b = k; break; case 3: g = k; b = c; break; case 4: r = k; b = c; break; default: r = c; b = k; }
        return Color.rgb(Math.round((r + m) * 255), Math.round((g + m) * 255), Math.round((b + m) * 255));
    }
}
