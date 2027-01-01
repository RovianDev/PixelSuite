package io.github.pixelsuite;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;

final class AutoApp {
    private AutoApp() {}
    static final String PAGE = "android_auto";
    static boolean owns(String page) { return PAGE.equals(page) || CarStudio.PINS.equals(page) || CarStudio.PAIRS.equals(page) || CarStudio.CARDS.equals(page) || CarStudio.BOARD_PAGE.equals(page); }
    static String title(String page) { return CarStudio.PINS.equals(page) ? "Pin apps" : CarStudio.PAIRS.equals(page) ? "Split view" : CarStudio.CARDS.equals(page) ? "Map card" : CarStudio.BOARD_PAGE.equals(page) ? "Car keyboard" : "Android Auto"; }
    static String about(String page) {
        return CarStudio.PINS.equals(page) ? "The small apps on your car's bar, in your order." : CarStudio.PAIRS.equals(page) ? "Two apps side by side. Drag the divider, or tap the arrows to swap them."
                : CarStudio.CARDS.equals(page) ? "The card next to the map, with what you want in it." : CarStudio.BOARD_PAGE.equals(page) ? "A keyboard made for your car's screen, with your Gboard languages, and the size and look you like." : "Get the NEW Android Auto! Google's all-new look for your car, on your phone today.";
    }

    static void page(Activity a) { open(a, new Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + AutoAny.CAR)).setPackage("com.android.vending"), "The Play Store isn't on this phone."); }
    static void settings(Activity a) {
        Intent i = null; for (String name : new String[]{"com.google.android.projection.gearhead.companion.settings.DefaultSettingsActivity", "com.google.android.projection.gearhead.companion.settings.SettingsActivity"}) if (i == null) { Intent t = new Intent().setClassName(AutoAny.CAR, name); if (t.resolveActivity(a.getPackageManager()) != null) i = t; }
        if (i == null) { Intent t = new Intent(Intent.ACTION_APPLICATION_PREFERENCES).setPackage(AutoAny.CAR); if (t.resolveActivity(a.getPackageManager()) != null) i = t; }
        if (i == null) i = a.getPackageManager().getLaunchIntentForPackage(AutoAny.CAR);
        if (i == null) AppToast.makeText(a, I18n.cs("Set up Android Auto on your phone first."), 1).show(); else open(a, i, "Set up Android Auto on your phone first.");
    }
    private static void open(Activity a, Intent i, String otherwise) { try { a.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Throwable t) { AppToast.makeText(a, I18n.cs(otherwise), 1).show(); } }
}
