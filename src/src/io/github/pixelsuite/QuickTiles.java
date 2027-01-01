package io.github.pixelsuite;

import android.content.ComponentName;
import android.content.Context;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

abstract class QuickTiles extends TileService {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    static final Handler MAIN = new Handler(Looper.getMainLooper());
    private boolean mListening;
    private final ContentObserver mChanges = new ContentObserver(MAIN) { @Override public void onChange(boolean self) { show(); } };

    abstract String title();

    abstract String[] setting();
    abstract void tap();
    boolean on() { String[] s = setting(); return s != null && "1".equals(read(s)); }
    int state() { return setting() == null ? Tile.STATE_INACTIVE : on() ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE; }
    String note() { return null; }

    final String read(String[] s) {
        try { return "secure".equals(s[0]) ? Settings.Secure.getString(getContentResolver(), s[1]) : Settings.Global.getString(getContentResolver(), s[1]); }
        catch (Throwable t) { return null; }
    }
    @Override public void onStartListening() {
        String[] s = setting(); if (s != null && !mListening) { mListening = true; getContentResolver().registerContentObserver("secure".equals(s[0]) ? Settings.Secure.getUriFor(s[1]) : Settings.Global.getUriFor(s[1]), false, mChanges); }
        show();
    }
    @Override public void onStopListening() { if (mListening) { mListening = false; getContentResolver().unregisterContentObserver(mChanges); } }
    @Override public void onDestroy() { onStopListening(); super.onDestroy(); }
    @Override public void onClick() { tap(); }
    void show() {
        Tile t = getQsTile(); if (t == null) return;
        t.setLabel(I18n.cs(title())); t.setState(state());
        try { Tile.class.getMethod("setSubtitle", CharSequence.class).invoke(t, note() == null ? null : I18n.cs(note())); } catch (Throwable older) { }
        t.updateTile();
    }
    final void run(final String command) { IO.execute(new Runnable() { @Override public void run() { Root.run(command); MAIN.post(new Runnable() { @Override public void run() { show(); } }); } }); }
    final void flip() { String[] s = setting(); run("settings put " + s[0] + " " + s[1] + " " + (on() ? 0 : 1)); }
    static void refresh(Context c, Class<?> tile) { try { TileService.requestListeningState(c, new ComponentName(c, tile)); } catch (Throwable ignored) { } }

    public static final class Touch extends QuickTiles {
        @Override String title() { return "Touch lock"; }
        @Override String[] setting() { return new String[]{"secure", TouchLock.NOW}; }
        private boolean ready() { return "1".equals(read(new String[]{"secure", TouchLock.KEY})); }
        @Override int state() { return !ready() ? Tile.STATE_UNAVAILABLE : super.state(); }
        @Override String note() { return ready() ? null : "Turn it on in Pixel Suite"; }
        @Override void tap() { if (ready()) run("cmd statusbar collapse; settings put secure " + TouchLock.NOW + " " + (on() ? 0 : 1)); }
    }
    public static final class Aod extends QuickTiles {
        @Override String title() { return "Always-on display"; }
        @Override String[] setting() { return new String[]{"secure", "doze_always_on"}; }
        @Override void tap() { flip(); }
    }
    public static final class Awake extends QuickTiles {
        @Override String title() { return "Keep screen on"; }
        @Override String[] setting() { return new String[]{"secure", TouchLock.AWAKE}; }
        @Override String note() { return on() ? "Until you lock your phone" : null; }
        @Override void tap() { flip(); }
    }
    public static final class Volume extends QuickTiles {
        @Override String title() { return "Volume slider"; }
        @Override String[] setting() { return null; }
        @Override void tap() { run("cmd statusbar collapse; sleep 0.35; cmd media_session volume --show --stream 3 --adj same"); }
    }
    public static final class Shot extends QuickTiles {
        @Override String title() { return "Screenshot"; }
        @Override String[] setting() { return null; }
        @Override void tap() { run("cmd statusbar collapse; sleep 0.7; input keyevent 120"); }
    }
    public static final class Dns extends QuickTiles {
        @Override String title() { return "Private DNS"; }
        @Override String[] setting() { return new String[]{"global", "private_dns_mode"}; }
        private String mode() { String m = read(setting()); return m == null ? "opportunistic" : m; }
        @Override boolean on() { return !"off".equals(mode()); }
        @Override String note() { String m = mode(); return "off".equals(m) ? "Off" : "hostname".equals(m) ? "Your provider" : "Automatic"; }
        @Override void tap() {
            String m = mode(), host = read(new String[]{"global", "private_dns_specifier"}); boolean own = host != null && !host.trim().isEmpty() && !"null".equals(host);
            run("settings put global private_dns_mode " + ("off".equals(m) ? "opportunistic" : "opportunistic".equals(m) && own ? "hostname" : "off"));
        }
    }
    public static final class Data extends QuickTiles {
        @Override String title() { return "Mobile data"; }
        @Override String[] setting() { return new String[]{"global", "mobile_data"}; }
        @Override boolean on() { try { return ((android.telephony.TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE)).isDataEnabled(); } catch (Throwable t) { return super.on(); } }
        @Override void tap() { run("svc data " + (on() ? "disable" : "enable") + "; sleep 0.6"); }
    }
    public static final class Wifi extends QuickTiles {
        @Override String title() { return "Wi-Fi"; }
        @Override String[] setting() { return new String[]{"global", "wifi_on"}; }
        @Override boolean on() { String s = read(setting()); return s != null && !"0".equals(s) && !"3".equals(s); }
        @Override void tap() { run("svc wifi " + (on() ? "disable" : "enable") + "; sleep 0.6"); }
    }
    public static final class Popups extends QuickTiles {
        @Override String title() { return "Pop-ups"; }
        @Override String[] setting() { return new String[]{"global", "heads_up_notifications_enabled"}; }
        @Override boolean on() { return !"0".equals(read(setting())); }
        @Override String note() { return on() ? null : "Notifications stay quiet"; }
        @Override void tap() { flip(); }
    }
    public static final class Sync extends QuickTiles {
        @Override String title() { return "Auto-sync"; }
        @Override String[] setting() { return null; }
        @Override boolean on() { return android.content.ContentResolver.getMasterSyncAutomatically(); }
        @Override int state() { return on() ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE; }
        @Override void tap() { android.content.ContentResolver.setMasterSyncAutomatically(!on()); MAIN.postDelayed(new Runnable() { @Override public void run() { show(); } }, 250); }
    }
    public static final class Sleep extends QuickTiles {
        @Override String title() { return "Turn off the screen"; }
        @Override String[] setting() { return null; }
        @Override void tap() { run("cmd statusbar collapse; sleep 0.25; input keyevent 223"); }
    }
    public static final class Volumes extends QuickTiles {
        @Override String title() { return "App volume"; }
        @Override String[] setting() { return null; }
        private boolean ready() { return "1".equals(read(new String[]{"secure", PixelExtra.EACH})); }
        @Override int state() { return ready() ? Tile.STATE_INACTIVE : Tile.STATE_UNAVAILABLE; }
        @Override String note() { return ready() ? null : "Turn it on in Pixel Suite"; }
        @Override void tap() { if (ready()) run("cmd statusbar collapse; sleep 0.35; am broadcast -a " + PixelExtra.SHOW + " -p " + PixelBubbles.UI); }
    }
    public static final class Five extends QuickTiles {
        private static final String[] TYPES = {"GPRS", "EDGE", "UMTS", "CDMA", "EVDO_0", "EVDO_A", "1xRTT", "HSDPA", "HSUPA", "HSPA", "IDEN", "EVDO_B", "LTE", "EHRPD", "HSPA+", "GSM", "TD_SCDMA", "IWLAN", "LTE_CA", "NR"};
        private Boolean mOn;
        @Override String title() { return "5G"; }
        @Override String[] setting() { return null; }
        @Override int state() { return mOn == null ? Tile.STATE_UNAVAILABLE : mOn ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE; }
        @Override String note() { return mOn == null || mOn ? null : "4G is used"; }
        private String slot() { try { int n = (Integer) android.telephony.SubscriptionManager.class.getMethod("getSlotIndex", int.class).invoke(null, android.telephony.SubscriptionManager.getDefaultDataSubscriptionId()); return n < 0 ? "" : " -s " + n; } catch (Throwable older) { return ""; } }
        private List<String> types() { for (String s : Root.run("cmd phone get-allowed-network-types-for-users" + slot())) if (s.contains("LTE")) return java.util.Arrays.asList(s.trim().split("\\|")); return null; }
        private void look(final boolean flip) {
            IO.execute(new Runnable() { @Override public void run() {
                List<String> now = types(); boolean five = now != null && now.contains("NR");
                if (now != null && flip) { long mask = 0; for (String s : now) { int i = java.util.Arrays.asList(TYPES).indexOf(s.trim()); if (i < 0) { mask = -1; break; } mask |= 1L << i; } if (mask > 0) { Root.run("cmd phone set-allowed-network-types-for-users" + slot() + " " + Long.toBinaryString(mask ^ 1L << 19)); now = types(); five = now != null && now.contains("NR"); } }
                final Boolean on = now == null ? null : five; MAIN.post(new Runnable() { @Override public void run() { mOn = on; show(); } });
            } });
        }
        @Override public void onStartListening() { super.onStartListening(); look(false); }
        @Override void tap() { look(true); }
    }
    public static final class Bubble extends QuickTiles {
        @Override String title() { return "Open in a bubble"; }
        @Override String[] setting() { return null; }
        @Override void tap() { run("cmd statusbar collapse; sleep 0.5; am broadcast -a " + PixelBubbles.NOW + " -p " + PixelBubbles.UI); }
    }
    public static final class Desk extends QuickTiles {
        @Override String title() { return "Workspace"; }
        @Override String[] setting() { return null; }
        private boolean ready() { String s = read(new String[]{"secure", PixelDesk.KEY}); return s != null && !"0".equals(s) && !"null".equals(s) && !"0".equals(read(new String[]{"secure", DeskSets.TILE})); }
        @Override int state() { return ready() ? Tile.STATE_INACTIVE : Tile.STATE_UNAVAILABLE; }
        @Override String note() { return ready() ? null : "Turn it on in Pixel Suite"; }
        @Override void tap() { if (ready()) run("cmd statusbar collapse; sleep 0.45; am broadcast -a " + PixelDesk.OPEN + " -p " + PixelBubbles.UI); }
    }
}
