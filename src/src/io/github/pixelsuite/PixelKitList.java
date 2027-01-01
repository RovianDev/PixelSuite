package io.github.pixelsuite;

import android.app.Notification;
import android.content.Context;
import android.provider.Settings;

import java.util.ArrayList;

final class PixelKitList {
    private PixelKitList() {}
    private static final String SYSTEM = PixelKit.SYSTEM, UI = PixelKit.UI, X = PixelKit.PREFIX;
    static final String SETTINGS = "com.android.settings", SHOT = "com.android.systemui:screenshot", HOME = "com.google.android.apps.nexuslauncher";
    static final String[] PROCESSES = {SYSTEM, UI, SETTINGS, SHOT, HOME, AutoAny.CAR, TubeShorts.APP, AutoMaps.APP};
    static final String[] ASKED = {AutoAny.CAR, TubeShorts.APP, AutoMaps.APP};
    private static ArrayList<PixelKit.Option> sAll;

    static PixelKit.Option add(String name, String page, String section, String icon, String title, String summary, String words, String process, PixelKit.Install install) {
        PixelKit.Option o = new PixelKit.Option(X + name, page, section, icon, title, summary, words, process, install);
        sAll.add(o);
        return o;
    }
    private static final PixelKit.Install NONE = k -> { };

    static synchronized ArrayList<PixelKit.Option> all() {
        if (sAll != null) return sAll;
        sAll = new ArrayList<PixelKit.Option>();
        first(); clock(); network(); bar(); icons(); quick(); notifications(); lock(); sound(); screen(); menus(); settings(); auto(); gestures(); car();
        return sAll;
    }

    private static void car() {
        String car = AutoAny.CAR;
        add("auto_look", "android_auto", "All new", "ic_ps_x_auto_look", "The NEW Android Auto", "Google's new look for your car: edge-to-edge maps, widgets, light and dark themes, quick settings and a new Gemini.", "new design look redesign material expressive widgets edge light dark theme quick settings gemini maps car", car, k -> AutoLook.hook(k));
        add("auto_any", "android_auto", "Every app", "ic_ps_x_auto_any", "Any app in your car", "Open any app from your phone on your car's screen while you're parked. It closes when you drive off and comes back when you park again. Swipe left or right to switch tabs.", "swipe tabs any app car screen video browser games phone layout parked comes back stop drive youtube", car, k -> AutoAny.hook(k));
        add("auto_mine", "android_auto", "Every app", "ic_ps_x_auto_mine", "My apps", "Pick your favorites and they get their own tab in your car.", "favorite favourites my apps car tab choose pick full app", car, NONE).apps("Saved. Your car shows them right away.");
        add("auto_phone", "android_auto", "Every app", "ic_ps_x_auto_phone", "My phone in your car", "Use your whole phone on your car's screen, by touch. You'll find it next to your apps as My phone.", "mirror mirroring screen my phone car touch cast show", SYSTEM, k -> CarPhoneHost.system(k)).changed(() -> CarPhoneHost.entry());
        add("auto_hide", "android_auto", "Every app", "ic_ps_x_auto_hide", "Hide car apps", "Choose which apps to leave out of your car's app list, even Google's own.", "hide remove car apps news weather calendar gamesnacks list clean", car, k -> AutoAny.hide(k)).apps("Saved. Your car shows it right away.");
        add("auto_wide", "android_auto", "Every app", "ic_ps_x_auto_wide", "Landscape apps", "The apps you pick open sideways and fill your car's screen, even ones made for upright phones.", "landscape sideways horizontal rotate turn wide full screen car apps orientation", SYSTEM, k -> AutoWide.system(k)).apps("Saved. It counts the next time you open the app in your car.");
        add("auto_pins", "android_auto", "Every app", "ic_ps_x_auto_pins", "Pin apps", "Choose the small apps on your car's bar and put them in any order.", "pin pinned dock bar left side favorites shortcuts order small apps rail", car, NONE).apps("");
        add("auto_pairs", "android_auto", "Every app", "ic_ps_x_auto_split", "Split view", "Open two apps side by side with one tap. You can also make a pair in your car: just drop one app on another.", "split screen view two apps side by side pair divider multi window half together combine", car, NONE).apps("");
        add("auto_back", "android_auto", "Every app", "ic_ps_x_auto_back", "Back button above the dots", "Adds a Back button to your car's bar, right above the dots. It works like Back on your phone.", "back button gesture arrow return go back car bar dots navigation", car, k -> AutoBackKey.hook(k)).changed(() -> AutoBackKey.live());
        add("auto_stay", "android_auto", "Every app", "ic_ps_x_auto_stay", "Always show the buttons", "Back and the dots stay on your car's screen, even over full-screen videos.", "always visible show keep buttons dots back full screen video bar stay permanent hide immersive", car, NONE).changed(() -> AutoStay.live());
        add("auto_maps", "android_auto", "Every app", "ic_ps_x_auto_split", "Maps next to another app", "While you navigate, Maps keeps its map on your car's screen.", "", AutoMaps.APP, NONE).always();
        add("auto_card", "android_auto", "Every app", "ic_ps_x_auto_card", "Map card", "Show more than your music app next to the map: whatever's playing on your phone, or any app you like.", "card map widget music player youtube playing now floating panel replace right side", car, NONE).apps("");
        add("auto_drive", "android_auto", "Every app", "ic_ps_x_auto_drive", "Video while driving", "Apps on your car's screen stay on while you drive, videos too. Please drive safely.", "video while driving car screen keep open stay youtube drive passenger rear back", car, k -> AutoDrive.hook(k)).changed(() -> AutoDrive.live());
        add("auto_hotspot", "android_auto", "In the car", "ic_ps_x_auto_hotspot", "Hotspot in your car", "Turns on your phone's hotspot when Android Auto connects, and turns it off again when it disconnects.", "hotspot tethering internet wifi share passengers automatic connect disconnect car", SYSTEM, k -> AutoHotspot.system(k)).changed(() -> AutoHotspot.changed());
        add("auto_call", "android_auto", "In the car", "ic_ps_x_auto_call", "Calls with Gemini", "Say \"Call\" and a name, and your own phone app calls.", "", SYSTEM, k -> AutoCall.system(k)).always();
        add("tube_shorts", "android_auto", "YouTube", "ic_ps_x_tube_shorts", "No junk on YouTube", "Hides Shorts and community posts with their photos, polls and comments, so only videos and playlists are left. YouTube restarts when you change this. Supports both YouTube & Morphe YouTube.", "youtube shorts hide remove feed videos reels clean junk community posts photos polls comments playlists", TubeShorts.APP, k -> TubeShorts.hook(k));
    }

    static void started(String process, final ClassLoader cl) {
        if (AutoAny.CAR.equals(process)) {
            final Context c = PixelKit.sContext; final String part = PixelKit.part(); if (!PatronGate.ok(c)) return; new Thread(() -> { if (!PixelKit.sPaused) { AutoPairs.start(c, cl); AutoTalk.start(c, cl); } AutoGuard.crashes(c, "Android Auto", part); }).start(); if (PixelKit.sPaused) return; if (part.endsWith(":projection")) new Thread(() -> { AutoGuard.start(c); AutoDial.start(c, cl); AutoOrder.start(c, cl); AutoPins.start(c, cl); AutoCard.start(c, cl); AutoBack.start(c, cl); AutoFast.start(c, cl); AutoTap.start(c, cl); AutoRail.start(c, cl); AutoType.start(c, cl); AutoStay.start(c, cl); AutoStill.start(c, cl); }).start(); else if (part.endsWith(":car")) new Thread(() -> { AutoPicture.start(c, cl); CarSound.start(c, cl); AutoPatience.start(c, cl); }).start(); return;
        }
        if (TubeShorts.APP.equals(process)) { if (!PixelKit.sPaused) TubeTouch.start(); return; }
        if (AutoMaps.APP.equals(process)) { if (!PixelKit.sPaused) AutoMaps.started(PixelKit.sContext, cl); return; }
        if (UI.equals(process)) new Guarded() { @Override void go() throws Throwable { PixelBubbles.ui(PixelKit.sContext); PixelBar.track(cl); OwnTiles.install(cl); PixelExtra.mixer(cl); AutoPip.ui(cl); } }.run();
        if (UI.equals(process)) new Guarded() { @Override void go() throws Throwable { PixelSteps.ui(cl); } }.run();
        if (HOME.equals(process)) PixelDesk.launcher(PixelKit.sContext, cl);
        if (HOME.equals(process) || UI.equals(process)) WidgetKeep.hosts();
        if (!SYSTEM.equals(process)) return;
        final Context c = PixelKit.sContext;
        new Guarded() { @Override void go() { AutoKeys.start(c, cl); } }.run(); new Guarded() { @Override void go() { PixelDesk.anew(c, cl); } }.run(); new Guarded() { @Override void go() { AutoBoth.start(c, cl); } }.run(); new Guarded() { @Override void go() { CarScale.start(c, cl); } }.run(); new Guarded() { @Override void go() { AutoQuiet.start(c, cl); GboardFrost.system(c, cl); } }.run(); new Guarded() { @Override void go() { CarPhoneHost.listen(cl); CarSplitHost.start(c, cl); AutoCalm.start(c, cl); } }.run();
        for (final int part : new int[]{0, 1, 2, 3, 4, 5, 6, 7}) new Guarded() { @Override void go() { if (part == 0) TouchLock.start(c); else if (part == 1) PixelMotion.start(c); else if (part == 2) PixelMenus.SPEED.run(); else if (part == 3) PixelIdle.start(c); else if (part == 4) PixelMore.start(c); else if (part == 5) PowerKeys.start(c, cl); else if (part == 6) WidgetKeep.start(c); else PixelSteps.started(); } }.run();
    }

    private static void first() {
        add("desk", "workspace", "Workspace", "ic_ps_x_desk", "Workspace", "Pull a dragger from the edge and your apps open side by side, all running. Tap the plus to add one, and it keeps the place you give it. Tap a small app to make it large, pull it down to remove it, or hold it to pin it. Swipe the same way, press Back or swipe up to close.", "workspace workbench multitasking windows split screen apps side by side panels live corner swipe slide add plus pin", UI, PixelDesk::install)
            .choose("0", new String[]{"Off", "On"}, new String[]{"0", "4"}).note("Gemini no longer opens with a swipe from the corner you use here. Everywhere else it works as usual.").changed(PixelDesk.CHANGED);
        String desk = "workspace handle handles dragger draggers edge swipe area corner sensitivity radius";
        add("desk_drag", "workspace", "Draggers", "ic_ps_x_desk_grips", "Side draggers", "They light up when you touch them. Pull one out, or just tap it, to open the Workspace.", desk, UI, NONE).choose("0", new String[]{"Hidden", "Right", "Left", "Both sides"}, new String[]{"0", "1", "2", "3"}).changed(PixelDesk.CHANGED);
        add("desk_grip_at", "workspace", "Draggers", "ic_ps_x_desk_grip_at", "Side dragger position", "", desk, UI, NONE).slide("42", "Top", "Bottom").flip().under("desk_drag").changed(PixelDesk.CHANGED);
        add("desk_arc", "workspace", "Draggers", "ic_ps_x_desk_arc", "Curved draggers", "They follow the round bottom corners of your screen. Pull one out, or just tap it, to open the Workspace.", desk + " curved bend arc round", UI, NONE).choose("0", new String[]{"Hidden", "Right corner", "Left corner", "Both corners"}, new String[]{"0", "1", "2", "3"}).note("Gemini no longer opens with a swipe from the corner you use here. Everywhere else it works as usual.").changed(PixelDesk.CHANGED);
        add("desk_grip_size", "workspace", "Draggers", "ic_ps_x_desk_grip_size", "Dragger length", "", desk, UI, NONE).slide("35", "Short", "Long").changed(PixelDesk.CHANGED);
        add("desk_grip_clear", "workspace", "Draggers", "ic_ps_x_desk_grip_clear", "Dragger transparency", "", desk, UI, NONE).slide("20", "Solid", "Barely visible").flip().changed(PixelDesk.CHANGED);
    }

    private static void clock() {
        add("clock_date", "statusbar", "Clock", "ic_ps_x_clock_date", "Date next to the clock", "Shows the day or the date next to the time.", "clock date day weekday time status bar", UI, PixelBar::clock)
            .choose("0", new String[]{"Off", "Day", "Date", "Day and date"}, new String[]{"0", "1", "2", "3"}).changed(PixelBar.CLOCK_CHANGED);
        add("clock_power", "statusbar", "Clock", "ic_ps_x_clock_battery", "Battery power next to the clock", "Shows how many watts your phone is using or charging with, the battery temperature, or both.", "battery watt power temperature current heat clock status bar", UI, PixelBar::clock)
            .choose("0", new String[]{"Off", "Watts", "Temperature", "Watts and temperature"}, new String[]{"0", "1", "2", "3"}).changed(PixelBar.CLOCK_CHANGED);
        add("clock_size", "statusbar", "Clock", "ic_ps_x_clock_size", "Clock size", "Make the clock smaller or larger.", "clock size small large big status bar font", UI, PixelBar::clock)
            .choose("0", new String[]{"Small", "Normal", "Large", "Largest"}, new String[]{"1", "0", "2", "3"}).changed(PixelBar.CLOCK_CHANGED);
        add("clock_bold", "statusbar", "Clock", "ic_ps_x_clock_bold", "Bold clock", "Makes the clock's numbers thicker.", "clock bold thick font weight status bar", UI, PixelBar::clock).changed(PixelBar.CLOCK_CHANGED);
        add("battery_style", "statusbar", "Battery", "ic_ps_x_battery_style", "Battery style", "Choose how the battery looks in the status bar.", "battery style circle ring percentage icon look", UI, PixelExtra::style)
            .choose("0", new String[]{"Normal", "Circle", "Circle and percentage", "Percentage"}, new String[]{"0", "1", "2", "3"}).changed(PixelExtra.STYLE_CHANGED);
        add("battery_line", "statusbar", "Battery", "ic_ps_x_battery_line", "Battery line", "A thin line along the top of the screen shows your battery level: green while charging, orange and then red when it's low.", "battery line bar level top edge status bar percent", UI, PixelMore::battery)
            .choose("0", new String[]{"Off", "Thin", "Thick"}, new String[]{"0", "1", "2"}).changed(PixelMore.BATTERY_CHANGED);
    }

    private static void network() {
        add("speed", "statusbar", "Network speed", "ic_ps_x_speed_two", "Network speed", "Shows your download and upload speed in the status bar.", "network speed internet download upload traffic meter kb mb status bar", UI, PixelBar.SpeedText::install)
            .choose("0", new String[]{"Off", "Together", "Upload and download"}, new String[]{"0", "1", "2"}).changed(PixelBar.SpeedText.CHANGED);
        add("speed_slow", "statusbar", "Network speed", "ic_ps_x_speed_slow", "Hide low speeds", "Shows the speed only when it's faster than this.", "network speed hide slow idle threshold minimum", UI, k -> k.cls("com.android.systemui.statusbar.phone.PhoneStatusBarView"))
            .choose("0", new String[]{"Always shown", "10 KB/s", "50 KB/s", "100 KB/s", "500 KB/s", "1 MB/s"}, new String[]{"0", "10", "50", "100", "500", "1024"});
    }

    private static void bar() {
        add("bar_sleep", "statusbar", "Touches", "ic_ps_x_bar_sleep", "Double tap to turn off the screen", "Double tap the status bar to turn off the screen.", "double tap status bar sleep lock screen off", UI, k -> PixelBar.touches(k, true));
        add("bar_bright", "statusbar", "Touches", "ic_ps_x_bar_bright", "Swipe for brightness", "Swipe along the status bar to change the brightness.", "slide swipe status bar brightness gesture", UI, k -> PixelBar.touches(k, false));
        add("side_space", "statusbar", "Status bar", "ic_ps_x_side_space", "Side spacing", "Move the clock and icons closer to the edges of the screen, or further in.", "status bar padding margin side space edge clock icons", UI, PixelExtra::sides)
            .choose("0", new String[]{"Closer to the edges", "Normal", "Further in", "Even further in"}, new String[]{"1", "0", "2", "3"}).changed(PixelExtra.SIDES_CHANGED);
        add("island", "statusbar", "Around the camera", "ic_ps_x_island", "Camera island", "Shows calls, timers, music, the flashlight and charging around the camera. Tap it for controls, and choose below what it shows.", "island camera hole punch dynamic music timer call charging flashlight pill live activity", UI, PixelIsland::install).changed(PixelIsland.CHANGED);
        String around = "island camera hole punch dynamic show hide calls timers music flashlight charging";
        add("island_calls", "statusbar", "Around the camera", "ic_ps_x_island_calls", "Calls", "Who you're talking to and for how long.", around, UI, NONE).on("1").under("island").changed(PixelIsland.PICK);
        add("island_timers", "statusbar", "Around the camera", "ic_ps_x_island_timers", "Timers and stopwatches", "Time left, or how long it's been running. Works with your Clock app.", around, UI, NONE).on("1").under("island").changed(PixelIsland.PICK);
        add("island_music", "statusbar", "Around the camera", "ic_ps_x_island_music", "Music and videos", "What's playing, with its picture.", around, UI, NONE).on("1").under("island").changed(PixelIsland.PICK);
        add("island_light", "statusbar", "Around the camera", "ic_ps_x_island_light", "Flashlight", "While your flashlight is on.", around, UI, NONE).on("1").under("island").changed(PixelIsland.PICK);
        add("island_power", "statusbar", "Around the camera", "ic_ps_x_island_power", "Charging", "Your battery level for a moment when you plug in.", around, UI, NONE).on("1").under("island").changed(PixelIsland.PICK);
        add("notif_icons", "statusbar", "Notifications", "ic_ps_x_notif_icons", "Notification icons", "How many notification icons show before the dot.", "notification icons number count hide more status bar", UI, PixelBar::count)
            .choose("0", new String[]{"Only a dot", "2", "Normal", "6", "10"}, new String[]{"9", "2", "0", "6", "10"}).changed(PixelBar.COUNT_CHANGED);
    }

    private static void icons() {
        add("icon_bluetooth", "statusbar_icons", "Icons to hide", "ic_ps_x_icon_bluetooth", "Bluetooth", "Hides the Bluetooth icon.", "hide bluetooth icon status bar", UI, PixelBar.hide("bluetooth")).changed(PixelBar.REDRAW);
        add("icon_wifi", "statusbar_icons", "Icons to hide", "ic_ps_x_icon_wifi", "Wi-Fi", "Hides the Wi-Fi icon.", "hide wifi icon status bar", UI, PixelBar.hide("wifi")).changed(PixelBar.REDRAW);
        add("icon_mobile", "statusbar_icons", "Icons to hide", "ic_ps_x_sig_sim", "Mobile signal", "Hides the signal bars.", "hide mobile signal bars sim lte 5g icon status bar", UI, PixelBar.hide("mobile")).changed(PixelBar.REDRAW);
        add("sig_label", "statusbar_icons", "Icons to hide", "ic_ps_x_sig_label", "5G and 4G label", "Hides the network type next to the signal bars.", "hide 5g 4g lte network type label signal icon status bar", UI, k -> PixelMore.signal(k, false)).changed(PixelBar.REDRAW);
        add("sig_roam", "statusbar_icons", "Icons to hide", "ic_ps_x_sig_roam", "Roaming", "Hides the R shown while you're roaming.", "hide roaming r signal icon status bar", UI, k -> PixelMore.signal(k, true)).changed(PixelBar.REDRAW);
        add("icon_battery", "statusbar_icons", "Icons to hide", "ic_ps_x_icon_battery", "Battery", "Hides the battery icon. Quick settings still shows it.", "hide battery icon percentage status bar", UI, PixelExtra::battery).changed(PixelBar.REDRAW);
        add("icon_airplane", "statusbar_icons", "Icons to hide", "ic_ps_x_icon_airplane", "Airplane mode", "Hides the airplane icon.", "hide airplane flight mode icon status bar", UI, PixelBar.hide("airplane")).changed(PixelBar.REDRAW);
        add("icon_vpn", "statusbar_icons", "Icons to hide", "ic_ps_x_icon_vpn", "VPN", "Hides the VPN icon.", "hide vpn key icon status bar", UI, PixelBar.hide("vpn")).changed(PixelBar.REDRAW);
        add("icon_hotspot", "statusbar_icons", "Icons to hide", "ic_ps_x_icon_hotspot", "Hotspot", "Hides the hotspot icon.", "hide hotspot tethering icon status bar", UI, PixelBar.hide("hotspot")).changed(PixelBar.REDRAW);
        add("icon_zen", "statusbar_icons", "Icons to hide", "ic_ps_x_icon_zen", "Modes and Do Not Disturb", "Hides the icon of the mode that's on.", "hide do not disturb dnd zen moon modes icon status bar", UI, PixelBar.hide("zen")).changed(PixelBar.REDRAW);
        add("icon_volume", "statusbar_icons", "Icons to hide", "ic_ps_x_icon_volume", "Silent and vibrate", "Hides the silent and vibrate icon.", "hide silent mute vibrate volume icon status bar", UI, PixelBar.hide("volume", "mute")).changed(PixelBar.REDRAW);
        add("icon_saver", "statusbar_icons", "Icons to hide", "ic_ps_x_icon_saver", "Data Saver", "Hides the Data Saver icon.", "hide data saver icon status bar", UI, PixelBar.hide("data_saver")).changed(PixelBar.REDRAW);
        add("icon_headset", "statusbar_icons", "Icons to hide", "ic_ps_x_icon_headset", "Headphones", "Hides the icon for wired headphones.", "hide headset headphones wired icon status bar", UI, PixelBar.hide("headset")).changed(PixelBar.REDRAW);
        add("icon_display", "statusbar_icons", "Icons to hide", "ic_ps_x_icon_devices", "Connected display", "Hides the icon for a connected screen.", "hide connected display screen monitor cable icon status bar", UI, PixelBar.hide("connected_display")).changed(PixelBar.REDRAW);
        add("icon_work", "statusbar_icons", "Icons to hide", "ic_ps_x_icon_work", "Work profile", "Hides the briefcase shown in work apps.", "hide work profile briefcase managed icon status bar", UI, PixelBar.hide("managed_profile")).changed(PixelBar.REDRAW);
        add("alarm_soon", "statusbar_icons", "Icons to hide", "ic_ps_x_alarm_soon", "Alarm icon until it's close", "Shows the alarm icon only when your next alarm is this close.", "alarm clock icon hide soon hours status bar", UI, PixelBar::alarm)
            .choose("0", new String[]{"Always shown", "1 hour", "3 hours", "6 hours", "12 hours", "24 hours"}, new String[]{"0", "1", "3", "6", "12", "24"}).changed(PixelBar.ALARM_CHANGED);
    }

    private static void quick() {
        add("qs_picture", "quick_settings", "Quick settings", "ic_ps_x_qs_picture", "Picture at the top", "A picture behind the clock and buttons that fades into the panel.", "quick settings header picture image photo background banner wallpaper", UI, PixelShade::picture)
            .choose("0", new String[]{"Off", "Your wallpaper", "Your own picture"}, new String[]{"0", "1", "2"}).changed(PixelShade.LOAD);
        add("qs_picture_strength", "quick_settings", "Quick settings", "ic_ps_x_qs_strength", "Picture strength", "How clear the picture is.", "quick settings header picture strength opacity transparency", UI, k -> k.cls("com.android.systemui.shade.ui.composable.ShadePanelScrimKt"))
            .choose("2", new String[]{"Soft", "Normal", "Strong"}, new String[]{"1", "2", "3"}).changed(PixelBar.REDRAW).under("qs_picture");
        add("qs_data", "quick_settings", "Quick settings", "ic_ps_x_qs_data", "Mobile data usage", "Shows how much mobile data you've used, under the buttons.", "quick settings data usage used today week month mobile footer", UI, PixelShade::data)
            .choose("0", new String[]{"Off", "Today", "This week", "This month"}, new String[]{"0", "1", "2", "3"}).changed(PixelShade.DATA_CHANGED);
        add("qs_columns", "quick_settings", "Quick settings", "ic_ps_x_tiles_more", "Buttons per row", "How many small buttons fit side by side.", "quick settings tiles columns row grid count more smaller", UI, k -> grid(k, "quick_settings_infinite_grid_num_columns", X + "qs_columns"))
            .choose("0", new String[]{"Normal", "5", "6", "8"}, new String[]{"0", "5", "6", "8"}).changed(PixelBar.REREAD);
        add("qs_rows", "quick_settings", "Quick settings", "ic_ps_x_qs_rows", "Rows per page", "How many rows of buttons one page shows.", "quick settings tiles rows pages grid count", UI, k -> { grid(k, "quick_settings_paginated_grid_num_rows", X + "qs_rows"); PixelShade.fit(k); })
            .choose("0", new String[]{"2", "3", "Normal", "5", "6"}, new String[]{"2", "3", "0", "5", "6"}).changed(PixelBar.REREAD);
        add("tile_shape", "quick_settings", "Quick settings", "ic_ps_x_tile_shape", "Button shape", "Choose one shape for every button in Quick settings.", "quick settings tiles shape round square circle corners", UI, PixelMore::shape)
            .choose("0", new String[]{"Normal", "Rounded", "Squares", "Round"}, new String[]{"0", "1", "2", "3"}).changed(PixelBar.REDRAW);
        add("tile_color", "quick_settings", "Quick settings", "ic_ps_x_tile_color", "Active button color", "Colors the buttons that are on, and the brightness slider.", "quick settings tiles color active on blue green tint", UI, PixelExtra::tint).color().changed(PixelBar.REDRAW);
        add("volume_color", "quick_settings", "Quick settings", "ic_ps_x_volume_color", "Volume slider color", "Colors the volume slider and every slider in the volume panel.", "volume slider color panel media ring alarm blue green tint", UI, PixelExtra::volumeColor).color().changed(PixelBar.REDRAW);
        add("slider_pct", "quick_settings", "Quick settings", "ic_ps_x_slider_pct", "Show percentages", "Shows the percentage on the brightness and volume sliders.", "percentage percent brightness volume slider number", UI, PixelMore::sliders).changed(PixelBar.REDRAW);
        add("tap_collapse", "quick_settings", "Quick settings", "ic_ps_x_tap_collapse", "Close after tapping a button", "Quick settings closes by itself after you tap a button.", "quick settings tile collapse close after tap", UI, PixelShade::collapse);
    }

    private static void grid(PixelKit.Kit k, String number, final String key) {
        final int id = PixelKit.sContext.getResources().getIdentifier(number, "integer", UI); if (id == 0) throw new IllegalStateException(number + " not found");
        if (k.place) Xp.hookAllMethods(android.content.res.Resources.class, "getInteger", new PixelKit.Hook(k.option, p -> { if (Integer.valueOf(id).equals(p.args[0]) && PixelKit.value(key) > 0) p.setResult(PixelKit.value(key)); }, null));
    }

    private static void notifications() {
        add("media_wave", "quick_settings", "Media player", "ic_ps_x_media_bar", "Straight progress bar", "Replaces the wavy progress bar with a straight one while music plays.", "media player music progress bar wave squiggle straight", UI, PixelMore::wave).changed(PixelBar.REDRAW);
        add("media_output", "quick_settings", "Media player", "ic_ps_x_media_device", "Hide the speaker's name", "Shows only the icon of your speaker or headphones, so long song names fit better.", "media player output speaker headphones device name hide", UI, PixelMore::output).changed(PixelBar.REDRAW);
        add("popup_time", "quick_settings", "Notifications", "ic_ps_x_popup_time", "How long pop-ups stay", "How long a new notification stays at the top of the screen.", "pop-up popup heads up notification time duration longer shorter seconds stay", UI, PixelShade::popups)
            .choose("0", new String[]{"2 seconds", "3 seconds", "Normal", "8 seconds", "15 seconds", "30 seconds", "1 minute"}, new String[]{"2", "3", "0", "8", "15", "30", "60"}).changed(PixelShade.POPUP_CHANGED);
        add("edge_light", "quick_settings", "Notifications", "ic_ps_x_edge_light", "Edge light", "Lights up the edge of your screen when a notification arrives.", "edge light lighting glow notification screen border led", UI, PixelExtra::edge)
            .color(new String[]{"Off", "The app's color", "Blue", "Green", "Purple", "Pink", "Orange", "Red", "Teal", "Yellow"}, new String[]{"0", "1", "2", "3", "4", "5", "6", "7", "8", "9"}, PixelExtra.EDGES);
        add("open_notifs", "quick_settings", "Notifications", "ic_ps_x_open_notifs", "Expanded notifications", "Shows the whole text of every notification, so you don't have to pull them down one by one.", "expand expanded notifications full text open", UI, PixelShade::open).changed(PixelShade.OPEN_CHANGED);
        add("quiet_screen_on", "quick_settings", "Notifications", "ic_ps_x_quiet_screen_on", "Quiet while you use your phone", "Notifications stay silent while you're using your phone. Calls and alarms still ring.", "mute notification sound vibration screen on using phone quiet", SYSTEM, k -> {
            final String c = "com.android.server.notification.NotificationAttentionHelper"; k.field(c, "mScreenOn"); k.field(c, "mUserPresent");
            k.before(c, "buzzBeepBlinkLocked", 2, p -> {
                if (!Xp.getBooleanField(p.thisObject, "mScreenOn") || !Xp.getBooleanField(p.thisObject, "mUserPresent")) return;
                Notification n = (Notification) Xp.callMethod(p.args[0], "getNotification");
                if (Notification.CATEGORY_CALL.equals(n.category) || Notification.CATEGORY_ALARM.equals(n.category) || (n.flags & Notification.FLAG_INSISTENT) != 0) return;
                p.setResult(0);
            });
        });
    }

    private static void lock() {
        add("charge_info", "lockscreen", "Lock screen", "ic_ps_x_charge_info", "Charging power and temperature", "Shows the watts and battery temperature next to the charging text.", "charging watt power speed temperature lock screen battery info", UI, PixelShade::charging);
        add("lock_bar", "lockscreen", "Lock screen", "ic_ps_x_lock_bar", "Hide the status bar", "Removes the carrier, icons and battery from the top of the lock screen.", "lock screen status bar hide carrier battery icons", UI, PixelMore::lockBar).changed(PixelBar.REDRAW);
        add("lock_hint", "lockscreen", "Lock screen", "ic_ps_x_lock_hint", "Hide the unlock hint", "Hides \"Swipe up to open\" at the bottom of the lock screen.", "lock screen swipe up to open unlock hint text hide", UI, PixelMore::hint);
        add("pin_days", "lockscreen", "Lock screen", "ic_ps_x_pin_days", "No PIN every 72 hours", "Your fingerprint keeps working, without the PIN Android asks for every 3 days. It still asks after a restart.", "pin password 72 hours three days fingerprint strong authentication required", SYSTEM, k ->
            k.skip("com.android.server.locksettings.LockSettingsStrongAuth", "rescheduleStrongAuthTimeoutAlarm", 2));
    }

    private static final String AUDIO = "com.android.server.audio.AudioService";
    private static void sound() {
        add("volume_media", "sound", "Volume keys", "ic_ps_x_volume_media", "Volume keys control media", "The volume keys always change the media volume, even when nothing's playing. Calls keep their own volume.", "volume keys buttons media music ringtone default", SYSTEM, k ->
            k.after(AUDIO, "getActiveStreamType", 1, p -> {
                Object asked = p.args[0], got = p.getResult();
                if (asked instanceof Integer && (Integer) asked == Integer.MIN_VALUE && got instanceof Integer && ((Integer) got == 2 || (Integer) got == 5)) p.setResult(3);
            }));
        add("volume_first", "sound", "Volume keys", "ic_ps_x_volume_first", "First press changes the volume", "The first press changes the volume right away, instead of only showing the slider.", "volume first press slider instantly button", SYSTEM, k ->
            k.returns(AUDIO + "$VolumeController", "suppressAdjustment", 3, false));
        add("volume_steps", "sound", "Volume keys", "ic_ps_x_volume_steps", "Media volume steps", "More steps mean smaller changes with each press. Works right away.", "volume steps media more finer precise keys levels", SYSTEM, PixelSteps::install)
            .choose("0", new String[]{"15 steps", "Normal", "30 steps", "50 steps", "75 steps", "100 steps"}, new String[]{"15", "0", "30", "50", "75", "100"}).changed(PixelSteps.NOW);
        add("volume_skip", "sound", "Volume keys", "ic_ps_x_volume_skip", "Hold to change songs", "While music plays with the screen off, hold volume up for the next song and volume down for the previous one.", "volume keys hold long press next previous song track music screen off skip", SYSTEM, PixelIdle::skip);
        add("rec_now", "system_tweaks", "Screenshots", "ic_ps_x_rec_now", "Start recordings instantly", "Skips the countdown before a screen recording.", "screen record recorder recording countdown 3 seconds wait skip", UI, PixelExtra::record);
        add("shot_quiet", "system_tweaks", "Screenshots", "ic_ps_x_shot_quiet", "Silent screenshots", "No camera sound when you take a screenshot.", "screenshot sound mute quiet silent camera shutter", SHOT, k -> {
            final Class<?> unit = k.cls("kotlin.Unit"); k.before("com.android.systemui.screenshot.ScreenshotSoundControllerImpl$playScreenshotSound$2", "invokeSuspend", 1, p -> p.setResult(PixelBar.field(unit, "INSTANCE").get(null)));
        });
        add("no_ripple", "lockscreen", "Lock screen", "ic_ps_x_no_ripple", "No wave when you plug in", "Hides the wave of light on the lock screen and home screen when you start charging.", "charging ripple wave animation plug cable hide", UI, k -> k.skip("com.android.systemui.charging.WiredChargingRippleController", "startRipple", 0));
        add("app_volume", "sound", "Each app", "ic_ps_x_app_volume", "Volume for each app", "Every app that's playing gets its own slider. Press a volume key and tap the button above the slider, or tap App volume in Quick settings.", "app volume mixer per app each louder quieter separate", SYSTEM, PixelExtra::volumes).changed(PixelExtra.APPLY);
        add("safe_volume", "sound", "Headphones", "ic_ps_x_safe_volume", "No loud volume warning", "Turn your headphones up without the warning. Loud sound over a long time can damage your hearing.", "headphones earphones safe volume warning loud hearing", SYSTEM, k ->
            k.returns("com.android.server.audio.SoundDoseHelper", "safeMediaVolumeIndex", 1, Integer.MAX_VALUE - 1));
    }

    private static void screen() {
        add("rotate_all", "system_tweaks", "Screen", "ic_ps_x_rotate_all", "Rotate upside down", "With auto-rotate on, the screen also turns when your phone is upside down.", "rotation rotate 180 upside down auto rotate all directions", SYSTEM, k -> {
            k.field("com.android.server.wm.DisplayRotation", "mAllowAllRotations");
            k.before("com.android.server.wm.DisplayRotation", "rotationForOrientation", 2, p -> Xp.setObjectField(p.thisObject, "mAllowAllRotations", 1));
        });
        add("rotate_hide", "system_tweaks", "Screen", "ic_ps_x_rotate_hide", "Hide the rotate button", "Hides the round button that shows up when you turn your phone while rotation is locked.", "rotate rotation button suggestion hide round corner", UI, k -> k.returns("com.android.systemui.shared.rotation.RotationButtonController", "canShowRotationButton", 0, false));
        add("back_area", "system_tweaks", "Back swipe", "ic_ps_x_back_area", "Back swipe area", "Swipes on the rest of the edge go to the app, for example to open its menu.", "back gesture edge swipe height area side drawer menu half", UI, PixelExtra::backArea)
            .choose("0", new String[]{"The whole side", "Lower two thirds", "Lower half", "Upper two thirds", "Upper half"}, new String[]{"0", "1", "2", "3", "4"});
        add("back_quiet", "system_tweaks", "Back swipe", "ic_ps_x_back_quiet", "Back without vibration", "Turns off the vibration when you swipe back.", "back gesture edge swipe vibration haptic feedback off", UI, PixelExtra::backQuiet).changed(PixelExtra.QUIET_CHANGED);
        add("line_size", "system_tweaks", "Screen", "ic_ps_x_nav_line", "Size of the gesture bar", "Changes the line at the bottom of the screen. Gestures still work.", "gesture line pill navigation bar home handle thin short long thick bottom", HOME, PixelMore::line)
            .choose("0", new String[]{"Short", "Normal", "Long", "Thin", "Thick"}, new String[]{"1", "0", "2", "3", "4"}).changed(PixelMore.LINE_CHANGED);
        add("line_color", "system_tweaks", "Screen", "ic_ps_x_line_color", "Color of the gesture bar", "Colors the line at the bottom of the screen, in every app.", "gesture line pill navigation bar home handle color blue green", HOME, PixelMore::line).color().changed(PixelMore.LINE_CHANGED);
        add("anim_speed", "system_tweaks", "Screen", "ic_ps_x_anim_speed", "Animation speed", "How fast windows and pages move, in every app.", "animation speed scale faster slower window transition animator developer options", SYSTEM, NONE)
            .choose("0", new String[]{"Slower", "Normal", "Faster", "Much faster", "Fastest"}, new String[]{"4", "0", "1", "2", "3"}).changed(PixelMenus.SPEED);
        add("dark_saver", "system_tweaks", "Screen", "ic_ps_x_dark_saver", "Battery Saver keeps your theme", "Battery Saver won't switch your phone to the dark theme.", "battery saver dark theme mode light keep", SYSTEM, k -> k.returns("com.android.server.UiModeManagerService", "isPowerSaveNightModeOverrideNeeded", 0, false));
        add("widgets_fresh", "system_tweaks", "Widgets", "ic_ps_x_widgets_fresh", "Keep widgets up to date", "Widgets follow light and dark mode, stay visible while their app updates, and refresh when they're empty.", "widgets widget dark mode light theme follow stuck old look empty blank refresh update", SYSTEM, WidgetKeep::install).changed(WidgetKeep.CHANGED);
        add("touch_through", "system_tweaks", "Screen", "ic_ps_x_touch_through", "Touch through overlays", "Buttons still work under see-through overlays like screen filters. Android normally blocks those touches.", "overlay touch untrusted filter dim blue light blocked taps", SYSTEM, k ->
            k.returns("com.android.server.wm.WindowState", "getTouchOcclusionMode", 0, 2));
        add("shot_bar", "system_tweaks", "Screenshots", "ic_ps_x_shot_bar", "Screenshots without the status bar", "Leaves the time and icons at the top out of your screenshots.", "screenshot crop status bar time icons clean", SHOT, PixelMore::cut);
        add("low_battery", "system_tweaks", "Pop-ups", "ic_ps_x_low_battery", "No low battery message", "Hides the pop-up when your battery is low. The battery icon still turns red.", "low battery notification warning popup hide 20 percent", UI, PixelMore::lowBattery);
        add("logs", "system_tweaks", "Pop-ups", "ic_ps_x_logs", "Skip the device log question", "Apps you've given log access can read logs without asking every time.", "device logs access popup allow logcat developer", SYSTEM, k -> {
            final String c = "com.android.server.logcat.LogcatManagerService"; k.methods(k.cls(c), "onAccessApprovedForClient", 1);
            k.before(c, "processNewLogAccessRequest", 1, p -> { Xp.callMethod(p.thisObject, "onAccessApprovedForClient", p.args[0]); p.setResult(null); });
        });
        add("clip_toast", "system_tweaks", "Pop-ups", "ic_ps_x_clip_toast", "No clipboard message", "Hides the message that says an app pasted from your clipboard.", "clipboard pasted toast message notice", SYSTEM, k ->
            k.returns("com.android.server.clipboard.ClipboardService", "showAccessNotificationLocked", -1, false));
    }

    private static void menus() {
        add("links_ask", "system_tweaks", "Links and menus", "ic_ps_x_links_ask", "Open links in any app", "Links offer every app that can open them, not just the ones the website approved.", "links open with app supported links verify domain browser choose", SYSTEM, k ->
            k.returns("com.android.server.pm.verify.domain.DomainVerificationUtils", "isDomainVerificationIntent", 2, false));
        add("share_hide", "share_menu", "Apps", "ic_ps_x_share_hide", "Hide apps from every share menu", "Leave out the apps you never share to.", "share menu sheet apps hide clean send", SYSTEM, k -> PixelMenus.menu(k, PixelMenus.SHARE)).apps("Saved. The share menu is shorter now.");
        add("open_hide", "system_tweaks", "Links and menus", "ic_ps_x_open_hide", "Hide apps from Open with", "Leave out the apps you never open files or links with. They still show if nothing else can open a file.", "open with menu chooser apps hide clean default", SYSTEM, k -> PixelMenus.menu(k, PixelMenus.OPEN)).apps("Saved. Open with is shorter now.");
        add("text_hide", "system_tweaks", "Links and menus", "ic_ps_x_text_hide", "Hide apps from the text menu", "Leave out the apps that add buttons you don't use when you select text.", "text selection menu copy paste translate apps hide clean process", SYSTEM, k -> PixelMenus.menu(k, PixelMenus.TEXT)).apps("Saved. The menu changes the next time an app opens.");
        add("bubble_apps", "system_tweaks", "Bubbles", "ic_ps_x_window_apps", "Always open in a bubble", "The apps you choose open in a bubble over whatever you're doing.", "bubble floating window apps always open pop up multitasking", SYSTEM, k -> PixelBubbles.route(k, 0)).apps("Saved. These apps open in a bubble now.");
        add("bubble_links", "system_tweaks", "Bubbles", "ic_ps_x_links_window", "Links open in a bubble", "Links you tap open in a bubble, so you never leave the app you're in.", "bubble floating window links open web browser", SYSTEM, k -> PixelBubbles.route(k, 1));
        add("bubble_share", "system_tweaks", "Bubbles", "ic_ps_x_share_window", "Share in a bubble", "The app you share to opens in a bubble, so you never leave the app you're in.", "bubble floating window share send", SYSTEM, k -> PixelBubbles.route(k, 2));
        add("recents_hide", "recents", "Private apps", "ic_ps_x_home_hide", "Hide apps from recents", "The apps you choose disappear from recents when you leave them.", "recents hide app card private secret apps list", SYSTEM, PixelMenus::recents).apps("Saved. These apps no longer show up in recents.");
    }

    private static void settings() {
        add("never_sleep", "system_tweaks", "Settings app", "ic_ps_x_never_sleep", "Never turn off the screen", "Adds Never to the screen timeout list in Settings.", "screen timeout never always on sleep stay awake", SETTINGS, PixelSettings::never);
        add("app_facts", "system_tweaks", "Settings app", "ic_ps_x_app_facts", "More details in App info", "Adds the exact version, the Android it was made for, when it was installed and which app installed it.", "app info version code package name sdk target installed updated date details", SETTINGS, PixelSettings::facts);
        add("overlay_direct", "system_tweaks", "Settings app", "ic_ps_x_overlay_direct", "Straight to the app's permission", "When an app asks to show over other apps, Settings opens its switch instead of the whole list.", "display over other apps permission overlay floating direct settings", SETTINGS, PixelSettings::overlay);
        add("a11y_direct", "system_tweaks", "Settings app", "ic_ps_x_a11y_direct", "Straight to the accessibility switch", "When an app asks for accessibility access, Settings opens its page instead of the whole list.", "accessibility service permission direct app page settings switch", SETTINGS, PixelSettings::accessibility);
    }

    private static final String[] MINUTES = {"Off", "5 minutes", "10 minutes", "30 minutes", "1 hour", "2 hours"}, MINUTE = {"0", "5", "10", "30", "60", "120"}, SPOTS = {"Off", "5 minutes", "10 minutes", "30 minutes", "1 hour", "2 hours", "Never turn off"}, SPOT = {"0", "5", "10", "30", "60", "120", "-1"};
    private static void auto() {
        add("hotspot_usb", "system_tweaks", "Hotspot", "ic_ps_x_hotspot_usb", "Hotspot with USB and files", "While your hotspot is on, a USB cable can share your internet and your files at the same time.", "hotspot tethering usb cable files file transfer computer internet share together mtp", SYSTEM, PixelUsb::install).changed(PixelUsb.CHANGED);
        add("dns_vpn", "system_tweaks", "Turn off by itself", "ic_ps_x_dns_vpn", "Private DNS with a VPN", "Turns off while a VPN is connected and comes back afterwards.", "private dns vpn turn off automatically", SYSTEM, NONE).changed(PixelMore.DNS_CHANGED);
        add("bt_off", "system_tweaks", "Turn off by itself", "ic_ps_x_icon_bluetooth", "Bluetooth", "Turns off after this long with nothing connected.", "bluetooth turn off automatically timeout idle battery", SYSTEM, NONE).choose("0", MINUTES, MINUTE).changed(PixelIdle.CHANGED);
        add("bt_real", "system_tweaks", "Turn off by itself", "ic_ps_x_bt_real", "Bluetooth button turns it off completely", "Tapping Bluetooth in Quick settings turns it off in Settings too, not just until tomorrow.", "bluetooth tile quick settings really disable off completely switch", UI, PixelReal::bluetooth).changed(PixelReal.BT_CHANGED).under("bt_off");
        add("wifi_off", "system_tweaks", "Turn off by itself", "ic_ps_x_icon_wifi", "Wi-Fi", "Turns off after this long without a connection.", "wifi turn off automatically timeout idle battery", SYSTEM, NONE).choose("0", MINUTES, MINUTE).changed(PixelIdle.CHANGED);
        add("wifi_real", "system_tweaks", "Turn off by itself", "ic_ps_x_wifi_real", "Wi-Fi button turns it off completely", "Tapping Wi-Fi in Quick settings turns it off in Settings too, instead of just leaving the network.", "wifi tile quick settings really disable off completely switch", UI, PixelReal::wifi).under("wifi_off");
        add("hotspot_off", "system_tweaks", "Turn off by itself", "ic_ps_x_icon_hotspot", "Hotspot", "Turns off after this long with nobody connected. Choose Never turn off to keep it on until you turn it off.", "hotspot tethering turn off automatically timeout idle battery", SYSTEM, NONE).choose("0", SPOTS, SPOT).changed(PixelIdle.CHANGED);
    }

    private static void gestures() {
        final String[] what = {"Off", "Flashlight", "Open camera", "Open Wallet"};
        add("shake_light", "motion", "Movements", "ic_ps_x_shake_light", "Shake twice", "Make two quick chops with your phone in hand. Shake again to turn it off or close it.", "shake chop flashlight torch camera wallet pay gesture motion twice", SYSTEM, k -> { k.cls("com.android.server.SensorService|com.android.server.sensors.SensorService"); Front.check(k); })
            .choose("0", what, new String[]{"0", "1", "2", "3"}).changed(PixelMotion.CHANGED);
        add("twist_camera", "motion", "Movements", "ic_ps_x_twist_camera", "Twist twice", "Turn your wrist twice, quickly. Twist again to turn it off or close it.", "twist wrist turn camera flashlight wallet open gesture motion twice", SYSTEM, k -> { k.cls("com.android.server.policy.WindowManagerPolicy"); Front.check(k); })
            .choose("0", what, new String[]{"0", "2", "1", "3"}).changed(PixelMotion.CHANGED);
        add("motion_level", "motion", "Movements", "ic_ps_x_motion_level", "Movement strength", "Lighter reacts sooner. Stronger avoids accidents.", "sensitivity shake twist strength light strong", SYSTEM, NONE)
            .choose("0", new String[]{"Lighter", "Normal", "Stronger"}, new String[]{"1", "0", "2"});
        add("touch_lock", "motion", "Touch lock", "ic_ps_x_touch_lock", "Touch lock", "The screen ignores every touch, for kids, videos or wet hands. Add its Quick settings tile to turn it on, and choose below how to end it.", "touch lock child kids video water screen disable touches wet", SYSTEM, TouchLock::check).changed(TouchLock.KEYS);
        final String key = "touch lock unlock end cancel button volume power double press";
        add("touch_power", "motion", "Touch lock", "ic_ps_x_touch_power", "Power button", "One press ends Touch lock.", key, SYSTEM, NONE).on("1").under("touch_lock").changed(TouchLock.KEYS);
        add("touch_power_twice", "motion", "Touch lock", "ic_ps_x_touch_power2", "Power button twice", "The screen stays on. A single press turns it off as usual, and touch stays locked.", key, SYSTEM, NONE).under("touch_lock").changed(TouchLock.KEYS);
        add("touch_up_twice", "motion", "Touch lock", "ic_ps_x_touch_up", "Volume up twice", "Press volume up twice quickly.", key, SYSTEM, NONE).under("touch_lock").changed(TouchLock.KEYS);
        add("touch_down_twice", "motion", "Touch lock", "ic_ps_x_touch_down", "Volume down twice", "Press volume down twice quickly.", key, SYSTEM, NONE).under("touch_lock").changed(TouchLock.KEYS);
        add("hold_crop", "gestures", "Gestures", "ic_ps_x_hold_crop", "Hold three fingers to crop", "Hold three fingers on the screen, pick an area, then save or share just that part.", "partial screenshot crop area three fingers hold long press region part share", UI, PixelCrop::install).changed(PixelCrop.CHANGED);
        add("hold_crop_drag", "gestures", "Gestures", "ic_ps_x_hold_crop_drag", "Drag with the same fingers", "After holding, keep your fingers down and drag up or down to mark the full width, as short or as tall as you like. Lift them when it fits.", "partial screenshot crop three fingers drag up down full width band strip", UI, NONE).under("hold_crop");
        add("hold_crop_auto", "gestures", "Gestures", "ic_ps_x_hold_crop_auto", "Save without tapping", "Saves the picture as soon as you let go. Share, edit or delete it from the corner.", "partial screenshot crop automatic instantly swipe area", UI, NONE).under("hold_crop");
    }
}
