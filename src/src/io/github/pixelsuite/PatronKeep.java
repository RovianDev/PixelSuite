package io.github.pixelsuite;

import android.content.Context;
import android.provider.Settings;

final class PatronKeep {
    private PatronKeep() {}
    static final String KEPT = "pixelsuite_kept_";
    static final String[] KEYS = {AutoLook.KEY, AutoAny.KEY, AutoAny.MINE, AutoAny.PHONE, AutoAny.HIDE, AutoWide.KEY, AutoDrive.KEY, AutoHotspot.KEY,
            AutoOrder.TABS, AutoOrder.CAR, AutoOrder.MINE, AutoOrder.PEOPLE, AutoPins.KEY, AutoPairs.KEY, AutoStay.KEY, AutoCard.KEY, TubeShorts.KEY,
            AutoKeys.SIZE, AutoKeys.HEIGHT, AutoKeys.STYLE, AutoBackKey.KEY};

    static boolean owns(String key) { return AutoLook.KEY.equals(key) || AutoAny.owns(key); }
    static String kept(String key) { return KEPT + key.substring(PixelKit.PREFIX.length()); }

    private static boolean there(Context c, String key) {
        try { String v = Settings.Secure.getString(c.getContentResolver(), key); return v != null && !"null".equals(v); } catch (Throwable t) { return false; }
    }
    private static int left(Context c, boolean kept) { int n = 0; for (String key : KEYS) if (there(c, kept ? kept(key) : key)) n++; return n; }

    private static String move(Context c, boolean aside) {
        StringBuilder out = new StringBuilder("m(){ v=$(settings get secure $1); [ \"$v\" = null ] && return; settings put secure $2 \"$v\"; [ \"$(settings get secure $2)\" = \"$v\" ] && settings delete secure $1; }; ");
        for (String key : KEYS) {
            String from = aside ? key : kept(key), to = aside ? kept(key) : key;
            if (there(c, from)) out.append("m ").append(from).append(' ').append(to).append(" >/dev/null; ");
        }
        return out.append("true").toString();
    }

    static void aside(Context c) {
        if (left(c, false) == 0) { Health.solved("PatronKeep", "Aside"); return; }
        int before = left(c, false);
        if (Root.run(move(c, true)) == null) { Health.problem("PatronKeep", "Aside", "Android Auto's options couldn't be put aside: Pixel Suite has no root access"); return; }
        int still = left(c, false);
        if (still == 0) { Health.solved("PatronKeep", "Aside"); Health.trace("PatronKeep", before + " put aside"); }
        else Health.problem("PatronKeep", "Aside", still + " of Android Auto's options stayed on without a membership");
    }

    static void back(Context c) {
        if (left(c, true) == 0) { Health.solved("PatronKeep", "Back"); return; }
        int before = left(c, true);
        if (Root.run(move(c, false)) == null) { Health.problem("PatronKeep", "Back", "Your Android Auto options couldn't come back: Pixel Suite has no root access"); return; }
        int still = left(c, true);
        if (still == 0) { Health.solved("PatronKeep", "Back"); Health.trace("PatronKeep", before + " brought back"); }
        else Health.problem("PatronKeep", "Back", still + " of your Android Auto options didn't come back");
    }

    static void check() {
        StringBuilder missing = new StringBuilder(); java.util.List<String> mine = java.util.Arrays.asList(KEYS);
        for (PixelKit.Option o : PixelKit.options().values()) if ("android_auto".equals(o.page) && !o.always && (!mine.contains(o.key) || !owns(o.key))) missing.append(' ').append(o.key);
        for (String key : KEYS) if (!owns(key)) missing.append(' ').append(key);
        if (missing.length() == 0) Health.solved("PatronKeep", "List"); else Health.problem("PatronKeep", "List", "Not tied to the membership:" + missing);
    }
}
