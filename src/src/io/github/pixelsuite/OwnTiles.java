package io.github.pixelsuite;

import android.content.ComponentName;
import android.content.Context;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.media.AudioManager;
import android.net.Uri;
import android.net.wifi.WifiManager;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.telephony.TelephonyManager;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

final class OwnTiles {
    private OwnTiles() {}
    private static final String ME = "OwnTiles", OURS = "io.github.roviandev.pixelsuite", TILE = "com.android.systemui.qs.external.CustomTile", DATA = "com.android.systemui.qs.panels.shared.model.EditTileData", KIND = "com.android.systemui.qs.shared.model.TileCategory";
    private static final int ICON = 0x7ef0f0f0; private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Map<Object, Boolean> sTiles = Collections.synchronizedMap(new WeakHashMap<Object, Boolean>());
    private static Object sKind, sPainter; private static ClassLoader sLoader;

    static Object blank(Class<?> k) throws Exception { Class<?> unsafe = Class.forName("sun.misc.Unsafe"); Field one = field(unsafe, "theUnsafe"); return unsafe.getMethod("allocateInstance", Class.class).invoke(one.get(null), k); }
    static void install(final ClassLoader cl) {
        sLoader = cl;
        try { sKind = kind(cl); Health.solved(ME, "Section"); } catch (Throwable t) { Health.problem(ME, "Section", "Its own section in the Quick settings editor: " + t); }
        if (sKind != null) {
            try {
                final Field category = field(Class.forName(DATA, false, cl), "category"), spec = field(Class.forName(DATA, false, cl), "tileSpec");
                if (Xp.hookAllConstructors(Class.forName(DATA, false, cl), new Always(ME, "Section", null, new PixelKit.Call() { @Override public void run(Xp.Param p) throws Throwable {
                    if (ours(spec.get(p.thisObject))) category.set(p.thisObject, sKind);
                } })).isEmpty()) throw new IllegalStateException("no constructor");
            } catch (Throwable t) { Health.problem(ME, "Section target", "This part of Android changed: " + t); }
            Always.hook(ME, "Section icon", cl, "androidx.compose.ui.res.PainterResources_androidKt", "painterResource", 3, new PixelKit.Call() { @Override public void run(Xp.Param p) throws Throwable {
                if (!Integer.valueOf(ICON).equals(p.args[0])) return; p.setResult(painter());
            } }, null);
            try { Class<?> k = Class.forName("com.android.systemui.qs.panels.ui.compose.infinitegrid.EditTileKt", false, cl); for (java.lang.reflect.Method m : k.getDeclaredMethods()) if (m.getName().equals("CategoryHeader")) Xp.deoptimize(m); } catch (Throwable t) { Health.problem(ME, "Section icon target", String.valueOf(t)); }
        }
        Always.hook(ME, "State", cl, TILE, "handleUpdateState", 2, null, new PixelKit.Call() { @Override public void run(Xp.Param p) { look(p.thisObject, p.args[0]); } });
        Always.hook(ME, "Tap", cl, TILE, "handleClick", 1, new PixelKit.Call() { @Override public void run(Xp.Param p) throws Throwable { String n = name(p.thisObject); if (n != null && tap(n)) { p.setResult(null); Xp.callMethod(p.thisObject, "refreshState", new Object[]{null}); } } }, null);
        MAIN.postDelayed(new Guarded() { @Override void go() { watch(); } }, 3000);
    }
    private static Field field(Class<?> c, String name) throws Exception { Field f = c.getDeclaredField(name); f.setAccessible(true); return f; }
    private static boolean ours(Object spec) { return spec != null && String.valueOf(Xp.callMethod(spec, "getSpec")).startsWith("custom(" + OURS + "/"); }

    private static Object kind(ClassLoader cl) throws Throwable {
        Class<?> k = Class.forName(KIND, false, cl), text = Class.forName("com.android.systemui.common.shared.model.Text$Loaded", false, cl); Object[] all = (Object[]) k.getMethod("values").invoke(null);
        Object made = blank(k);
        field(Enum.class, "name").set(made, "PIXEL_SUITE"); field(Enum.class, "ordinal").setInt(made, -1); if (all.length < 3) throw new IllegalStateException("only " + all.length + " sections");
        Constructor<?> make = text.getDeclaredConstructor(String.class); make.setAccessible(true); field(k, "label").set(made, make.newInstance("Pixel Suite")); field(k, "iconId").setInt(made, ICON);
        if (((Enum<?>) made).ordinal() != -1 || !"PIXEL_SUITE".equals(((Enum<?>) made).name())) throw new IllegalStateException("the section wasn't made"); return made;
    }
    private static Object painter() throws Throwable {
        if (sPainter != null) return sPainter; Context c = PixelKit.sContext; float d = c.getResources().getDisplayMetrics().density; int px = Math.round(24 * d);
        android.content.res.Resources r = c.createPackageContext(OURS, Context.CONTEXT_IGNORE_SECURITY).getResources(); int id = r.getIdentifier("ic_ps_launcher", "drawable", OURS); Drawable icon = r.getDrawable(id, null).mutate(); icon.setTint(0xffffffff);
        Bitmap b = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888); icon.setBounds(0, 0, px, px); icon.draw(new Canvas(b));
        Object image = Xp.newInstance(Class.forName("androidx.compose.ui.graphics.AndroidImageBitmap", false, sLoader), b); return sPainter = Xp.newInstance(Class.forName("androidx.compose.ui.graphics.painter.BitmapPainter", false, sLoader), image);
    }

    private static String name(Object tile) {
        ComponentName c = (ComponentName) Xp.getObjectField(tile, "mComponent"); if (c == null || !OURS.equals(c.getPackageName())) return null;
        String n = c.getClassName(); int at = n.indexOf("QuickTiles$"); return at < 0 ? null : n.substring(at + 11);
    }
    private static String get(boolean secure, String key) { android.content.ContentResolver r = PixelKit.sContext.getContentResolver(); return secure ? Settings.Secure.getString(r, key) : Settings.Global.getString(r, key); }
    private static boolean set(String key) { String v = get(true, key); return v != null && !v.isEmpty() && !"0".equals(v) && !"null".equals(v); }
    private static TelephonyManager phone() { return (TelephonyManager) PixelKit.sContext.getSystemService(Context.TELEPHONY_SERVICE); }
    private static WifiManager wifi() { return (WifiManager) PixelKit.sContext.getSystemService(Context.WIFI_SERVICE); }

    private static Boolean on(String n) {
        switch (n) {
            case "Touch": return set(TouchLock.NOW);
            case "Awake": return set(TouchLock.AWAKE);
            case "Aod": return "1".equals(get(true, "doze_always_on"));
            case "Dns": return !"off".equals(get(false, "private_dns_mode"));
            case "Data": return phone().isDataEnabled();
            case "Wifi": return wifi().isWifiEnabled();
            case "Popups": return !"0".equals(get(false, "heads_up_notifications_enabled"));
            default: return null;
        }
    }
    private static boolean ready(String n) { return "Touch".equals(n) ? set(TouchLock.KEY) : !"Desk".equals(n) || set(PixelDesk.KEY) && !"0".equals(get(true, DeskSets.TILE)); }
    private static String note(String n, Boolean on) {
        if (!ready(n)) return "Turn it on in Pixel Suite";
        if ("Awake".equals(n)) return on ? "Until you lock your phone" : null; if ("Popups".equals(n)) return on ? null : "Notifications stay quiet";
        if ("Dns".equals(n)) { String m = get(false, "private_dns_mode"); return "off".equals(m) ? "Off" : "hostname".equals(m) ? "Your provider" : "Automatic"; }
        return null;
    }
    private static void look(Object tile, Object state) {
        String n = name(tile); if (n == null || state == null || "Five".equals(n) || "Sync".equals(n)) return; sTiles.put(tile, true);
        Boolean on = on(n); int now = !ready(n) ? Tile.STATE_UNAVAILABLE : Boolean.TRUE.equals(on) ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE; String note = note(n, on);
        Object own = Xp.getObjectField(tile, "mTile"); if (own instanceof Tile) ((Tile) own).setState(now);
        Xp.setObjectField(state, "state", now); Xp.setObjectField(state, "secondaryLabel", note == null ? null : I18n.t(note));
        if (state.getClass().getName().endsWith("BooleanState")) Xp.setObjectField(state, "value", now == Tile.STATE_ACTIVE);
    }
    private static void close() { Xp.callMethod(PixelKit.sContext.getSystemService("statusbar"), "collapsePanels"); }
    private static void later(long ms, Runnable r) { close(); MAIN.postDelayed(r, ms); }
    private static boolean tap(String n) throws Throwable {
        final Context c = PixelKit.sContext; android.content.ContentResolver r = c.getContentResolver(); if (!ready(n)) return false; Boolean on = on(n);
        switch (n) {
            case "Touch": close(); Settings.Secure.putInt(r, TouchLock.NOW, on ? 0 : 1); return true;
            case "Awake": Settings.Secure.putInt(r, TouchLock.AWAKE, on ? 0 : 1); return true;
            case "Aod": Settings.Secure.putInt(r, "doze_always_on", on ? 0 : 1); return true;
            case "Popups": Settings.Global.putInt(r, "heads_up_notifications_enabled", on ? 0 : 1); return true;
            case "Dns": { String m = get(false, "private_dns_mode"), host = get(false, "private_dns_specifier"); boolean own = host != null && !host.trim().isEmpty() && !"null".equals(host); Settings.Global.putString(r, "private_dns_mode", "off".equals(m) ? "opportunistic" : !"hostname".equals(m) && own ? "hostname" : "off"); return true; }
            case "Data": Xp.callMethod(phone(), "setDataEnabled", !on); again(); return true;
            case "Wifi": Xp.callMethod(wifi(), "setWifiEnabled", !on); again(); return true;
            case "Volume": later(300, new Guarded() { @Override void go() { ((AudioManager) c.getSystemService(Context.AUDIO_SERVICE)).adjustSuggestedStreamVolume(AudioManager.ADJUST_SAME, AudioManager.STREAM_MUSIC, AudioManager.FLAG_SHOW_UI); } }); return true;
            case "Volumes": later(260, new Guarded() { @Override void go() { PixelExtra.panel(); } }); return true;
            case "Sleep": later(220, new Guarded() { @Override void go() { PixelBar.sleep(c); } }); return true;
            case "Desk": later(420, new Guarded() { @Override void go() throws Throwable { PixelDesk.open(); } }); return true;
            default: return false;
        }
    }
    private static void again() { for (long ms : new long[]{250, 900, 2000}) MAIN.postDelayed(REFRESH, ms); }
    private static final Runnable REFRESH = new Guarded() { @Override void go() { for (Object t : new ArrayList<Object>(sTiles.keySet())) if (t != null) Xp.callMethod(t, "refreshState", new Object[]{null}); } };
    private static void watch() {
        ContentObserver o = new ContentObserver(MAIN) { @Override public void onChange(boolean self) { REFRESH.run(); } }; android.content.ContentResolver r = PixelKit.sContext.getContentResolver();
        for (String k : new String[]{TouchLock.NOW, TouchLock.KEY, TouchLock.AWAKE, "doze_always_on", PixelExtra.EACH, PixelDesk.KEY, DeskSets.TILE}) r.registerContentObserver(Settings.Secure.getUriFor(k), false, o);
        for (String k : new String[]{"private_dns_mode", "mobile_data", "wifi_on", "heads_up_notifications_enabled"}) r.registerContentObserver(Settings.Global.getUriFor(k), false, o);
    }
}
