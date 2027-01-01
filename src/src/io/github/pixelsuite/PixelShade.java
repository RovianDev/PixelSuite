package io.github.pixelsuite;

import android.app.WallpaperManager;
import android.app.usage.NetworkStats;
import android.app.usage.NetworkStatsManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ComposeShader;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.ConnectivityManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;

import java.io.InputStream;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Calendar;

final class PixelShade {
    private PixelShade() {}
    static final String PICTURE = PixelKit.PREFIX + "qs_picture", STRENGTH = PixelKit.PREFIX + "qs_picture_strength", DATA = PixelKit.PREFIX + "qs_data", POPUP = PixelKit.PREFIX + "popup_time";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static final String PANEL = "com.android.systemui.shade.ui.composable.ShadePanelScrimKt", FILL = "androidx.compose.foundation.BackgroundKt", DRAW = "androidx.compose.ui.draw.DrawModifierKt";
    private static final ThreadLocal<Boolean> sIn = new ThreadLocal<Boolean>();
    private static Method sBehind; private static Object sDraw;
    static void picture(final PixelKit.Kit k) throws Throwable {
        k.methods(k.cls(FILL), "background-bw27NRU", 3); k.field("androidx.compose.ui.graphics.AndroidCanvas", "internalCanvas");
        Method behind = k.methods(k.cls(DRAW), "drawBehind", 2).get(0); behind.setAccessible(true);
        final Class<?> fn = k.cls("kotlin.jvm.functions.Function1"); final Object unit = PixelBar.field(k.cls("kotlin.Unit"), "INSTANCE").get(null);
        if (k.place) {
            PixelBar.ready(k.cl); sBehind = behind;
            sDraw = Proxy.newProxyInstance(k.cl, new Class<?>[]{fn}, new InvocationHandler() { @Override public Object invoke(Object proxy, Method m, Object[] a) {
                if (m.getDeclaringClass() == Object.class) return m.getName().equals("equals") ? (Object) (proxy == a[0]) : m.getName().equals("hashCode") ? (Object) System.identityHashCode(proxy) : "PixelShade";
                try { draw(a[0]); } catch (Throwable t) { Health.problem(PixelKit.health(PixelKit.get(PICTURE)), "Draw", String.valueOf(t)); }
                return unit;
            } });
            load();
        }
        k.open(PANEL, "ShadePanelScrim"); k.open("com.android.systemui.qs.ui.composable.QuickSettingsSceneKt", "QuickSettingsScene"); k.open("com.android.systemui.shade.ui.composable.ShadeSceneKt", "SingleShade");
        k.hook(PANEL, "ShadePanelScrim", 5, new PixelKit.Call() { @Override public void run(Xp.Param p) { sIn.set(true); } }, new PixelKit.Call() { @Override public void run(Xp.Param p) { sIn.remove(); } });
        k.after(FILL, "background-bw27NRU", 3, new PixelKit.Call() { @Override public void run(Xp.Param p) throws Throwable {
            if (sIn.get() == null || p.getResult() == null) return;
            sIn.remove(); p.setResult(sBehind.invoke(null, p.getResult(), sDraw));
        } });
    }
    private static volatile Bitmap sBitmap; private static final Paint sPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG); private static Bitmap sMade; private static int sWide, sTall, sHow;
    private static void draw(Object scope) throws Throwable {
        Bitmap b = sBitmap; if (b == null || b.isRecycled() || PixelKit.value(PICTURE) == 0) return;
        Object context = Xp.callMethod(scope, "getDrawContext"); Canvas c = (Canvas) Xp.getObjectField(Xp.callMethod(context, "getCanvas"), "internalCanvas");
        long size = (Long) Xp.callMethod(context, "getSize-NH-jbRc"); int w = Math.round(Float.intBitsToFloat((int) (size >> 32))), full = Math.round(Float.intBitsToFloat((int) size)); if (w <= 0 || full <= 0) return;
        int h = Math.min(full, Math.round(w * 0.86f)), how = PixelKit.value(STRENGTH);
        if (sMade != b || sWide != w || sTall != h || sHow != how) {
            sMade = b; sWide = w; sTall = h; sHow = how;
            BitmapShader s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); float k = Math.max(w / (float) b.getWidth(), h / (float) b.getHeight()); Matrix m = new Matrix(); m.setScale(k, k); m.postTranslate((w - b.getWidth() * k) / 2f, (h - b.getHeight() * k) / 2f); s.setLocalMatrix(m);
            int top = how == 1 ? 0x59 : how == 3 ? 0xcc : 0x94;
            LinearGradient fade = new LinearGradient(0, 0, 0, h, new int[]{top << 24, top << 24, Math.round(top * 0.55f) << 24, 0}, new float[]{0f, 0.3f, 0.68f, 1f}, Shader.TileMode.CLAMP);
            sPaint.setShader(new ComposeShader(fade, s, PorterDuff.Mode.SRC_IN));
        }
        c.drawRect(0, 0, w, h, sPaint);
    }
    static final Runnable LOAD = new Guarded() { @Override void go() { load(); } };
    private static void load() {
        final int how = PixelKit.value(PICTURE); final Context c = PixelKit.sContext;
        if (how == 0 || c == null) { sBitmap = null; PixelBar.REDRAW.run(); return; }
        Bg.handler().post(new Guarded() { @Override void go() {
            Bitmap b = null;
            try {
                if (how >= 2) try (InputStream in = c.getContentResolver().openInputStream(Uri.parse("content://" + HeaderPicture.AUTHORITY + "/picture"))) { b = in == null ? null : BitmapFactory.decodeStream(in); } catch (java.io.FileNotFoundException none) { }
                if (b == null) b = wallpaper(c);
                Health.solved(PixelKit.health(PixelKit.get(PICTURE)), "Picture");
            } catch (Throwable t) { Health.problem(PixelKit.health(PixelKit.get(PICTURE)), "Picture", String.valueOf(t)); }
            sBitmap = b; PixelBar.REDRAW.run();
        } });
    }
    private static Bitmap wallpaper(Context c) {
        WallpaperManager wm = WallpaperManager.getInstance(c); Drawable d = wm.getDrawable(); if (d == null) return null;
        int w = Math.max(1, d.getIntrinsicWidth()), h = Math.max(1, d.getIntrinsicHeight()); float k = Math.min(1f, 720f / Math.min(w, h)); int bw = Math.round(w * k), bh = Math.round(h * k);
        int cut = Math.min(bh, Math.round(bw * 0.9f)); Bitmap b = Bitmap.createBitmap(bw, cut, Bitmap.Config.ARGB_8888); Canvas out = new Canvas(b); int from = Math.round((bh - cut) * 0.28f); out.translate(0, -from);
        if (d instanceof BitmapDrawable) { Paint p = new Paint(Paint.FILTER_BITMAP_FLAG); Bitmap src = ((BitmapDrawable) d).getBitmap(); if (src.getConfig() == Bitmap.Config.HARDWARE) src = src.copy(Bitmap.Config.ARGB_8888, false); out.drawBitmap(src, null, new android.graphics.Rect(0, 0, bw, bh), p); }
        else { d.setBounds(0, 0, bw, bh); d.draw(out); }
        try { wm.forgetLoadedWallpaper(); } catch (Throwable t) { Health.caught(t); }
        return b;
    }

    private static java.lang.ref.WeakReference<Object> sPage = new java.lang.ref.WeakReference<Object>(null); private static final String PAGE = "com.android.systemui.qs.ui.viewmodel.QuickSettingsContainerViewModel", TILE = "com.android.systemui.qs.panels.ui.compose.infinitegrid.";
    static void fit(PixelKit.Kit k) {
        k.after(PAGE, "getShowMedia", 0, new PixelKit.Call() { @Override public void run(Xp.Param p) { if (sPage.get() != p.thisObject) sPage = new java.lang.ref.WeakReference<Object>(p.thisObject); } });
        k.after(TILE + "CommonTileDefaults", "getTileHeight", -1, new PixelKit.Call() { @Override public void run(Xp.Param p) {
            int rows = PixelKit.value(PixelKit.PREFIX + "qs_rows"); if (rows < 5) return; Object page = sPage.get(); if (page == null || !Boolean.TRUE.equals(Xp.callMethod(page, "getShowMedia"))) return;
            android.content.res.Configuration now = PixelKit.sContext.getResources().getConfiguration(); if (now.screenHeightDp < now.screenWidthDp) return; android.view.WindowManager wm = (android.view.WindowManager) PixelKit.sContext.getSystemService(Context.WINDOW_SERVICE);
            android.graphics.Point size = new android.graphics.Point(); wm.getDefaultDisplay().getRealSize(size); float tall = size.y / PixelKit.sContext.getResources().getDisplayMetrics().density, h = (tall - 573) / rows - 8; p.setResult(Math.max(46f, Math.min((Float) p.getResult(), h)));
        } });
        for (String m : new String[]{"TileContainer", "LargeStaticTile", "SmallStaticTile"}) k.open(TILE + "TileKt", m); for (String m : new String[]{"AvailableTileGridCell", "CurrentTilesGrid", "SpacerGridCell", "TileGridCell"}) k.open(TILE + "EditTileKt", m);
    }

    static void data(PixelKit.Kit k) throws Throwable {
        k.open("com.android.systemui.development.ui.compose.BuildNumberKt", "BuildNumber-ww6aTOc"); k.open("com.android.systemui.qs.ui.composable.QuickSettingsShadeOverlayKt", "LegacyQuickSettingsLayoutContent");
        k.after("com.android.systemui.development.ui.viewmodel.BuildNumberViewModel", "getBuildNumber-d_AyZTo", 0, new PixelKit.Call() { @Override public void run(Xp.Param p) {
            fresh(); String now = sUsed, own = (String) p.getResult(); synchronized (sLines) { if (own == null || !own.equals(sShown)) sLines.put(p.thisObject, own == null ? "" : own); else if (!sLines.containsKey(p.thisObject)) sLines.put(p.thisObject, ""); } if (now != null) { p.setResult(now); Health.solved("kit_qs_data", "Line"); }
        } });
        k.field(LINE, "buildNumber$delegate"); k.field(NUMBER, "value");
        if (k.place) { PixelBar.ready(k.cl); fresh(); }
    }
    private static final String LINE = "com.android.systemui.development.ui.viewmodel.BuildNumberViewModel", NUMBER = "com.android.systemui.development.shared.model.BuildNumber";
    private static final java.util.Map<Object, String> sLines = new java.util.WeakHashMap<Object, String>(); private static String sShown;

    private static void write() {
        new Handler(Looper.getMainLooper()).post(new Guarded() { @Override void go() throws Throwable {
            String now = sUsed; java.util.HashMap<Object, String> all; synchronized (sLines) { all = new java.util.HashMap<Object, String>(sLines); }
            for (java.util.Map.Entry<Object, String> e : all.entrySet()) {
                Object state = Xp.getObjectField(Xp.getObjectField(e.getKey(), "buildNumber$delegate"), "$internalState"); String text = now != null ? now : e.getValue(); Object value = null;
                if (text != null && !text.isEmpty()) { value = OwnTiles.blank(Class.forName(NUMBER, false, e.getKey().getClass().getClassLoader())); Xp.setObjectField(value, "value", text); }
                sShown = now; Xp.callMethod(state, "setValue", value);
            }
            PixelBar.REDRAW.run();
        } });
    }
    private static volatile String sUsed; private static long sUsedAt; private static int sUsedFor;
    static final Runnable DATA_CHANGED = new Guarded() { @Override void go() { sUsedAt = 0; if (PixelKit.value(DATA) == 0) { sUsed = null; write(); } else fresh(); } };
    private static void fresh() {
        final int since = PixelKit.value(DATA); final Context c = PixelKit.sContext; long now = android.os.SystemClock.elapsedRealtime();
        if (since == 0 || c == null || sUsedFor == since && sUsedAt != 0 && now - sUsedAt < 20000) return;
        sUsedAt = now; sUsedFor = since;
        Bg.handler().post(new Guarded() { @Override void go() {
            try {
                Calendar from = Calendar.getInstance(); from.set(Calendar.HOUR_OF_DAY, 0); from.set(Calendar.MINUTE, 0); from.set(Calendar.SECOND, 0); from.set(Calendar.MILLISECOND, 0);
                if (since == 2) from.set(Calendar.DAY_OF_WEEK, from.getFirstDayOfWeek()); else if (since == 3) from.set(Calendar.DAY_OF_MONTH, 1);
                if (from.getTimeInMillis() > System.currentTimeMillis()) from.add(Calendar.DAY_OF_MONTH, -7);
                NetworkStats.Bucket b = ((NetworkStatsManager) c.getSystemService(Context.NETWORK_STATS_SERVICE)).querySummaryForDevice(ConnectivityManager.TYPE_MOBILE, null, from.getTimeInMillis(), System.currentTimeMillis() + 60000);
                String amount = android.text.format.Formatter.formatShortFileSize(c, b.getRxBytes() + b.getTxBytes());
                String text = I18n.t(since == 1 ? "{0} used today" : since == 2 ? "{0} used this week" : "{0} used this month").replace("{0}", amount);
                Health.solved(PixelKit.health(PixelKit.get(DATA)), "Amount");
                if (!text.equals(sUsed)) { sUsed = text; write(); }
            } catch (Throwable t) { Health.problem(PixelKit.health(PixelKit.get(DATA)), "Amount", String.valueOf(t)); }
        } });
    }

    static void collapse(PixelKit.Kit k) {
        PixelKit.Call close = new PixelKit.Call() { @Override public void run(Xp.Param p) {
            MAIN.postDelayed(new Guarded() { @Override void go() { try { Xp.callMethod(PixelKit.sContext.getSystemService("statusbar"), "collapsePanels"); } catch (Throwable t) { Health.problem("kit_tap_collapse", "Close", String.valueOf(t)); } } }, 260);
        } };
        for (String how : new String[]{"click", "secondaryClick"}) k.after("com.android.systemui.qs.tileimpl.QSTileImpl", how, 1, close);
    }

    private static int sStay;
    static void popups(PixelKit.Kit k) {
        final String all = "com.android.systemui.statusbar.notification.headsup.HeadsUpManagerImpl"; k.field(all, "mAutoDismissTime"); k.field(all + "$HeadsUpEntry", "this$0");
        k.before(all + "$HeadsUpEntry", "updateEntry", -1, new PixelKit.Call() { @Override public void run(Xp.Param p) {
            Object m = Xp.getObjectField(p.thisObject, "this$0"); int now = ((Number) Xp.getObjectField(m, "mAutoDismissTime")).intValue(), want = PixelKit.value(POPUP) * 1000; if (sStay == 0) sStay = now;
            if (want > 0 && now != want) Xp.setObjectField(m, "mAutoDismissTime", want);
            sManager = new java.lang.ref.WeakReference<Object>(m);
        } });
    }
    private static java.lang.ref.WeakReference<Object> sManager;
    static final Runnable POPUP_CHANGED = new Guarded() { @Override void go() { Object m = sManager == null ? null : sManager.get(); if (m != null && PixelKit.value(POPUP) == 0 && sStay != 0) Xp.setObjectField(m, "mAutoDismissTime", sStay); } };

    static void open(PixelKit.Kit k) {
        final String at = "com.android.systemui.statusbar.notification.collection.coordinator.RowAppearanceCoordinator"; k.field(at, "mAlwaysExpandNonGroupedNotification"); for (String f : new String[]{"mIsSystemExpanded", "mIsBundle", "mIsSummaryWithChildren", "mHasUserChangedExpansion", "mGroupExpansionManager", "mEntryAdapter"}) k.field(ROW, f); k.methods(k.cls(ROW), "onExpansionChanged", 2);
        k.open(at + "$attach$3", "onAfterRenderEntry");
        k.before(ROW + "Controller", "setSystemExpanded", 1, new PixelKit.Call() { @Override public void run(Xp.Param p) { if (!Xp.getBooleanField(Xp.getObjectField(p.thisObject, "mView"), "mIsBundle")) p.args[0] = true; } });
        k.after(ROW + "Controller", "setSystemExpanded", 1, new PixelKit.Call() { @Override public void run(final Xp.Param p) { final Object row = Xp.getObjectField(p.thisObject, "mView"); if (Xp.getBooleanField(row, "mIsSummaryWithChildren") && !sGroups.containsKey(row)) ((View) row).post(new Guarded() { @Override void go() { group(row, true); } }); Health.solved("kit_open_notifs", "Rows"); } });
        if (k.place) OPEN_CHANGED.run();
    }
    private static final String ROW = "com.android.systemui.statusbar.notification.row.ExpandableNotificationRow"; private static final java.util.Map<Object, Boolean> sGroups = new java.util.WeakHashMap<Object, Boolean>();
    private static void group(Object row, boolean open) {
        Object adapter = Xp.getObjectField(row, "mEntryAdapter"), all = Xp.getObjectField(row, "mGroupExpansionManager"); if (adapter == null || all == null || Xp.callMethod(adapter, "getParent") == null) return; if (open) sGroups.put(row, true); else sGroups.remove(row);
        if (!Boolean.valueOf(open).equals(Xp.callMethod(all, "isGroupExpanded", adapter))) Xp.callMethod(all, "setGroupExpanded", adapter, open);
    }

    static final Runnable OPEN_CHANGED = new Guarded() { @Override void go() throws Throwable {
        if (Looper.myLooper() != Looper.getMainLooper()) { new Handler(Looper.getMainLooper()).post(this); return; } boolean on = PixelKit.value(PixelKit.PREFIX + "open_notifs") != 0;
        for (View root : PixelBar.roots()) for (View row : PixelBar.find(root, ROW, new ArrayList<View>())) {
            if (Xp.getBooleanField(row, "mIsBundle")) continue;
            if (Xp.getBooleanField(row, "mIsSystemExpanded") != on) { Object was = Xp.callMethod(row, "isExpanded", false); Xp.setObjectField(row, "mIsSystemExpanded", on); Xp.callMethod(row, "notifyHeightChanged", "PixelSuite", false); Xp.callMethod(row, "onExpansionChanged", false, was); }
            if (Xp.getBooleanField(row, "mIsSummaryWithChildren") && (on || sGroups.containsKey(row))) group(row, on);
        }
    } };

    static void charging(PixelKit.Kit k) {
        k.after("com.google.android.systemui.statusbar.KeyguardIndicationControllerGoogle", "computePowerIndication", 0, new PixelKit.Call() { @Override public void run(Xp.Param p) {
            if (!(p.getResult() instanceof String)) return;
            Context c = PixelKit.sContext; Intent b = PixelBar.PowerText.battery(c); if (b == null || b.getIntExtra("plugged", 0) == 0) return;
            double w = PixelBar.PowerText.watts(c, b); p.setResult(p.getResult() + " · " + String.format(java.util.Locale.US, w < 10 ? "%.1f\u00a0W" : "%.0f\u00a0W", w) + "\u00a0·\u00a0" + PixelBar.PowerText.heat(b));
        } });
    }

    private static final PixelBar.Taps TAPS = new PixelBar.Taps(); private static boolean sSpot;

    static boolean onNotification(View root, MotionEvent e) {
        int[] at = new int[2]; float x = e.getRawX(), y = e.getRawY(); boolean full = false;
        for (View stack : PixelBar.find(root, "com.android.systemui.statusbar.notification.stack.NotificationStackScrollLayout", new ArrayList<View>())) {
            ViewGroup g = (ViewGroup) stack; if (!g.isShown() || g.getAlpha() == 0) continue; int end = Integer.MAX_VALUE;
            for (int i = 0; i < g.getChildCount(); i++) { View c = g.getChildAt(i); if (c.getClass().getSimpleName().equals("NotificationShelf") && c.isShown() && c.getHeight() > 0 && c.getAlpha() > 0) { c.getLocationOnScreen(at); end = at[1] + WidgetPanel.Lock.shownRange(c)[1]; } }
            for (int i = 0; i < g.getChildCount(); i++) {
                View c = g.getChildAt(i); if (!c.isShown() || c.getHeight() == 0 || c.getAlpha() == 0) continue; c.getLocationOnScreen(at); if (x < at[0] || x > at[0] + c.getWidth()) continue;
                int[] seen = WidgetPanel.Lock.shownRange(c); if (y >= at[1] + seen[0] && y <= Math.min(end, at[1] + seen[1])) return true; full |= y >= at[1] && y <= at[1] + c.getHeight();
            }
        }
        if (full) Health.solved("SideFeed", "Hidden notifications"); return false;
    }

    static final int[] COLORS = ColorNames.COLORS;
}
