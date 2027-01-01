package io.github.pixelsuite;

import android.content.Context;
import android.util.Log;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class AutoLook {
    private AutoLook() {}
    static final String KEY = "pixelsuite_x_auto_look", HEALTH = "kit_auto_look";
    private static final String TAG = "AutoLook", DESIGN = "CieloFeature__cielo_status";

    private static final Object[][] SWITCHES = {
            {DESIGN, "system_theme"},
            {"SystemUi__edge_to_edge_maps_enabled", true},
            {"SystemUi__quick_settings_enabled", true},
            {"CieloFeature__earth_enabled", true},
            {"CieloFeature__earth_status", "CAR.SYS"},
            {"CieloFeature__earth_focus_enabled", true},
            {"Assistant__gemini_luminous_ui_updates", true},
            {"Assistant__gemini_tall_and_wide_cards_enabled", true},
            {"SystemUi__dual_sim_status_bar_enabled", true},
    };

    static void hook(final PixelKit.Kit k) throws Throwable {
        if (!k.place) return;

        if (AutoFlags.late()) { return; }
        HashMap<String, Object> want = new HashMap<String, Object>();
        for (Object[] s : SWITCHES) want.put((String) s[0], s[1]);
        String missing = AutoFlags.answer(k.cl, want, AutoLook::read, DESIGN);

        if (!missing.isEmpty()) Health.problem(HEALTH, "Switches", "This Android Auto has no switch for: " + missing); else Health.solved(HEALTH, "Switches");
        panel(k.cl);
        try { AutoPeek.hook(k); } catch (Throwable t) { Health.problem(HEALTH, "App icons", "Over phone apps in the car, the back arrow stays dark: " + t.getMessage()); }
        AutoDial.hook(k);
        try { AutoRail.hook(k); } catch (Throwable t) { Health.problem(HEALTH, "Bar icons", "This Android Auto changed: " + t.getMessage()); }
    }

    private static final String PANEL = "getInstance()Lcom/google/android/apps/auto/components/system/dashboard/DashboardWindowController;";
    static volatile boolean sPanel;
    private static void panel(final ClassLoader cl) {
        new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> {
            try {
                Class<?> home = DexLook.home(PixelKit.sContext, cl, PANEL); Object self = null; Method get = null;
                if (home == null) throw new IllegalStateException("not found");
                for (java.lang.reflect.Field f : home.getDeclaredFields()) if (f.getType() == home && java.lang.reflect.Modifier.isStatic(f.getModifiers())) { f.setAccessible(true); self = f.get(null); }
                for (Method m : home.getDeclaredMethods()) if (m.getParameterTypes().length == 0 && m.getReturnType().isInterface() && !java.lang.reflect.Modifier.isStatic(m.getModifiers())) get = m;
                if (self == null || get == null) throw new IllegalStateException("changed");
                get.setAccessible(true); Object made = get.invoke(self);
                sPanel = made != null; if (sPanel) ;
            } catch (java.lang.reflect.InvocationTargetException e) {
            } catch (Throwable t) { Health.problem(HEALTH, "Widgets", "The side panel with the widgets: " + t.getMessage()); }
        });
    }

    static String command(boolean on) { return restart(KEY, on); }
    static String restart(String key, boolean on) {

        String car = "{ dumpsys activity services " + AutoAny.CAR + " | grep -q GhLifetimeService || dumpsys display | grep -q virtual:" + AutoAny.CAR + "; }", stop = "am force-stop " + AutoAny.CAR;
        return PixelKit.command(key, on ? "1" : "0") + "; if " + car + "; then nohup sh -c \"n=0; while [ \\$n -lt 1500 ] && " + car + "; do sleep 20; n=\\$((n+1)); done; " + stop + "\" >/dev/null 2>&1 & else " + stop + "; fi";
    }

    static void widgets(android.app.Activity a) {
        if (!Feature.on(a, KEY)) { AppToast.makeText(a, I18n.cs("Turn on The NEW Android Auto first."), 1).show(); return; }
        try { a.startActivity(new android.content.Intent().setClassName(AutoAny.CAR, "com.google.android.apps.auto.components.widgets.EarthCompanionActivity").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (Throwable t) { AppToast.makeText(a, I18n.cs("Set up Android Auto on your phone first."), 1).show(); }
    }

    private static volatile boolean sRead;

    private static void read() { if (sRead) return; sRead = true; Health.solved(HEALTH, "Design"); }
}
