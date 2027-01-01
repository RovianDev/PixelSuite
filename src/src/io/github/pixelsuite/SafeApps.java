package io.github.pixelsuite;

import android.net.Uri;

final class SafeApps {
    private SafeApps() {}

    static final String[][] LIST = {
            {"com.google.android.dialer", "250.0.1037633866-pixel2026", "20310963"},
            {"com.google.android.apps.photos", "8.4.0.1038368332", "52841751"},
            {"com.google.android.googlequicksearchbox", "17.84.16.sa.arm64", "301851801"},
            {"com.google.android.apps.pixel.creativeassistant", "2.3.001.981479589.00-release", "192717"},
            {"com.google.android.apps.nbu.files", "1.13615.1043354034.0-release", "2140411"},
            {"com.google.android.inputmethod.latin", "18.8.4.1022711984-release-arm64-v8a", "176125094"},
            {"com.google.android.settings.intelligence", "1.1.0.1014446838.sr", "1000318641"},
            {"com.android.chrome", "159.0.8154.112", "815411204"},
            {"com.google.android.apps.magazines", "5.172.0.1046319940", "2022256974"},
            {"com.google.android.apps.wear.companion", "5.2.0.1030635967", "331805907"},
            {"com.google.android.projection.gearhead", "18.2.664664-release", "182664664"},
            {"com.google.android.youtube", "21.35.448", "1561295329"} };

    static String[] of(String pkg) { for (String[] a : LIST) if (a[0].equals(pkg)) return a; return null; }

    static String[] instead(String pkg, String version, long code) {
        String[] a = of(pkg); if (a == null || StoreBlocker.MEMBERS.contains(pkg) && !StoreBlocker.member() || a[2].equals(String.valueOf(code)) || version == null) return null;
        String mine = plain(version); return mine.indexOf('.') > 0 && mine.equals(plain(a[1])) ? null : mine.indexOf('.') < 0 && mine.equals(plain(a[1])) ? null : a;
    }

    static String plain(String v) { int i = v.indexOf('-'); if (i > 0) v = v.substring(0, i); StringBuilder b = new StringBuilder(); for (String p : v.split("\\.")) { if (p.isEmpty() || !Character.isDigit(p.charAt(0))) break; if (b.length() > 0) b.append('.'); b.append(p); } return b.length() == 0 ? v : b.toString(); }
    static Uri link(String pkg, String version) { return Uri.parse("https://www.apkmirror.com/").buildUpon().appendQueryParameter("post_type", "app_release").appendQueryParameter("searchtype", "apk").appendQueryParameter("s", pkg + " " + plain(version)).build(); }
}
