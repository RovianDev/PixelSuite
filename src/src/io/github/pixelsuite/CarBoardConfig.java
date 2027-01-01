package io.github.pixelsuite;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.IBinder;
import android.os.Parcel;
import android.provider.Settings;
import android.util.Log;

final class CarBoardConfig {
    static final float MIN_W = .38f, MAX_W = .94f;
    static final float MIN_H = .24f, MAX_H = .56f;
    static final int DEF_W = 52, DEF_H = 44;

    static final int THEME_SYSTEM = 0, THEME_LIGHT = 1, THEME_DARK = 2, THEME_SUPER_DARK = 3;
    static final int DRAG_ALL = 0, DRAG_CORNERS = 1, DRAG_HIDDEN = 2;
    static final int ROUND_COMPACT = 0, ROUND_MEDIUM = 1, ROUND_PILL = 2;
    static final int SCALE_SMALL = 0, SCALE_NORMAL = 1, SCALE_LARGE = 2;
    static final int FROST_SOLID = 0, FROST_SOFT = 1, FROST_GLASS = 2;

    int width = DEF_W;
    int height = DEF_H;
    int theme = THEME_SYSTEM;
    boolean useAccent = true;
    int draggers = DRAG_ALL;
    boolean freePos = false;
    int posX = 50;
    int posY = 100;
    int round = ROUND_MEDIUM;
    int scale = SCALE_NORMAL;
    boolean numberRow = true;
    boolean keyPopups = true;
    boolean haptics = true;
    boolean keyBorders = true;
    int frost = FROST_SOLID;
    int langIndex = 0;

    float widthFrac() { return MIN_W + (MAX_W - MIN_W) * clamp(width, 0, 100) / 100f; }
    float heightFrac() { return MIN_H + (MAX_H - MIN_H) * clamp(height, 0, 100) / 100f; }
    float fontScale() { return scale == SCALE_SMALL ? .86f : scale == SCALE_LARGE ? 1.15f : 1f; }
    float keyRadiusFactor() { return round == ROUND_COMPACT ? .14f : round == ROUND_PILL ? .44f : .25f; }
    float boardRadiusDp() { return round == ROUND_COMPACT ? 14f : round == ROUND_PILL ? 24f : 19f; }

    CarBoardConfig copy() {
        CarBoardConfig c = new CarBoardConfig();
        c.width = width; c.height = height; c.theme = theme; c.useAccent = useAccent;
        c.draggers = draggers; c.freePos = freePos; c.posX = posX; c.posY = posY;
        c.round = round; c.scale = scale; c.numberRow = numberRow; c.keyPopups = keyPopups;
        c.haptics = haptics; c.keyBorders = keyBorders; c.frost = frost; c.langIndex = langIndex;
        return c;
    }

    void resetGeometry() {
        width = DEF_W; height = DEF_H; posX = 50; posY = 100;
    }

    static CarBoardConfig read(Context c) {
        CarBoardConfig cfg = new CarBoardConfig();
        if (c == null) return cfg;
        try {
            cfg.width = clamp(Settings.Secure.getInt(c.getContentResolver(), AutoKeys.SIZE, DEF_W), 0, 100);
        } catch (Throwable ignored) { }
        try {
            cfg.height = clamp(Settings.Secure.getInt(c.getContentResolver(), AutoKeys.HEIGHT, DEF_H), 0, 100);
        } catch (Throwable ignored) { }
        try {
            String raw = Settings.Secure.getString(c.getContentResolver(), AutoKeys.STYLE);
            if (raw != null && !raw.isEmpty()) cfg.parseStyle(raw);
        } catch (Throwable ignored) { }
        return cfg;
    }

    void parseStyle(String raw) {
        for (String part : raw.split(";")) {
            int eq = part.indexOf('=');
            if (eq <= 0) continue;
            String k = part.substring(0, eq).trim(), v = part.substring(eq + 1).trim();
            int n;
            try { n = Integer.parseInt(v); } catch (NumberFormatException ignored) { continue; }
            if ("theme".equals(k)) theme = clamp(n, 0, 3);
            else if ("accent".equals(k)) useAccent = n != 0;
            else if ("draggers".equals(k)) draggers = clamp(n, 0, 2);
            else if ("free".equals(k)) freePos = n != 0;
            else if ("posX".equals(k)) posX = clamp(n, 0, 100);
            else if ("posY".equals(k)) posY = clamp(n, 0, 100);
            else if ("round".equals(k)) round = clamp(n, 0, 2);
            else if ("scale".equals(k)) scale = clamp(n, 0, 2);
            else if ("nums".equals(k)) numberRow = n != 0;
            else if ("popup".equals(k)) keyPopups = n != 0;
            else if ("haptic".equals(k)) haptics = n != 0;
            else if ("border".equals(k)) keyBorders = n != 0;
            else if ("frost".equals(k)) frost = clamp(n, 0, 2);
            else if ("lang".equals(k)) langIndex = Math.max(0, n);
        }
    }

    String encodeStyle() {
        return "theme=" + theme
            + ";accent=" + (useAccent ? 1 : 0)
            + ";draggers=" + draggers
            + ";free=" + (freePos ? 1 : 0)
            + ";posX=" + clamp(posX, 0, 100)
            + ";posY=" + clamp(posY, 0, 100)
            + ";round=" + round
            + ";scale=" + scale
            + ";nums=" + (numberRow ? 1 : 0)
            + ";popup=" + (keyPopups ? 1 : 0)
            + ";haptic=" + (haptics ? 1 : 0)
            + ";border=" + (keyBorders ? 1 : 0)
            + ";frost=" + frost
            + ";lang=" + Math.max(0, langIndex);
    }

    String rootCommand() {
        return "settings put secure " + AutoKeys.SIZE + " " + clamp(width, 0, 100)
            + "; settings put secure " + AutoKeys.HEIGHT + " " + clamp(height, 0, 100)
            + "; settings put secure " + AutoKeys.STYLE + " '" + encodeStyle() + "'";
    }

    static boolean saveViaSystem(String key, String value) {
        Parcel in = Parcel.obtain(), out = Parcel.obtain();
        try {
            in.writeInt(CarTypeHost.SAVE_KEY);
            in.writeString(key);
            in.writeString(value);
            IBinder wm = (IBinder) Class.forName("android.os.ServiceManager")
                .getMethod("getService", String.class).invoke(null, "window");
            return wm != null && wm.transact(CarPhoneHost.ASK, in, out, 0)
                && out.dataAvail() >= 4 && out.readInt() == 1;
        } catch (Throwable t) {
            Log.w("CarBoardConfig", "saveViaSystem " + key, t);
            return false;
        } finally {
            in.recycle();
            out.recycle();
        }
    }

    void saveGeometryViaSystem() {
        saveViaSystem(AutoKeys.SIZE, String.valueOf(clamp(width, 0, 100)));
        saveViaSystem(AutoKeys.HEIGHT, String.valueOf(clamp(height, 0, 100)));
        saveViaSystem(AutoKeys.STYLE, encodeStyle());
    }

    void saveStyleViaSystem() {
        saveViaSystem(AutoKeys.STYLE, encodeStyle());
    }

    static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }

    static final class Palette {
        int boardBg, boardRim, keyBg, keyPressed, modBg, keyRim, text, subText, accent, onAccent, popupBg, popupText, handle, handleShadow;
        boolean dark, superDark;
    }

    static boolean isSuperDarkEnabled(Context c) {
        if (c == null) return false;
        try {
            return Settings.Secure.getInt(c.getContentResolver(), SuperDark.KEY, 0) != 0;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static int sysColor(Context c, String name, int fallback) {
        if (c == null) return fallback;
        try {
            int id = c.getResources().getIdentifier(name, "color", "android");
            if (id != 0) return c.getColor(id);
        } catch (Throwable ignored) { }
        return fallback;
    }

    private static int blend(int a, int b, float p) {
        p = Math.max(0f, Math.min(1f, p));
        int out = 0;
        for (int s = 0; s < 32; s += 8) {
            int ca = (a >>> s) & 255, cb = (b >>> s) & 255;
            out |= Math.round(ca + (cb - ca) * p) << s;
        }
        return out;
    }

    private static int alpha(int color, float a) {
        return (color & 0x00FFFFFF) | (Math.round(Math.max(0f, Math.min(1f, a)) * 255f) << 24);
    }

    private static boolean isLight(int color) {
        return Color.red(color) * .3f + Color.green(color) * .59f + Color.blue(color) * .11f > 145f;
    }

    Palette resolve(Context c, Boolean previewDark) {
        Palette p = new Palette();
        boolean sysNight = previewDark != null ? previewDark
            : c != null && (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        boolean superDarkOn = isSuperDarkEnabled(c);
        int eff = theme;
        if (eff == THEME_SYSTEM) eff = sysNight ? (superDarkOn ? THEME_SUPER_DARK : THEME_DARK) : THEME_LIGHT;
        p.dark = eff != THEME_LIGHT;
        p.superDark = eff == THEME_SUPER_DARK;

        int dynAccent = p.dark
            ? sysColor(c, "system_accent1_200", 0xFF8AB4F8)
            : sysColor(c, "system_accent1_600", 0xFF1A73E8);
        p.accent = useAccent ? dynAccent : (p.dark ? 0xFF4C8DF6 : 0xFF2F7BFF);
        p.onAccent = isLight(p.accent) ? 0xFF111318 : 0xFFFFFFFF;

        if (eff == THEME_SUPER_DARK) {
            p.boardBg = 0xFF000000;
            p.boardRim = blend(0xFF2B2D36, p.accent, .14f);
            p.keyBg = 0xFF141519;
            p.modBg = 0xFF0C0D10;
            p.keyPressed = blend(0xFF242731, p.accent, .28f);
            p.keyRim = 0xFF262832;
            p.text = 0xFFFFFFFF;
            p.subText = 0xFFA2A8B6;
            p.popupBg = blend(0xFF1D2028, p.accent, .24f);
            p.popupText = 0xFFFFFFFF;
            p.handle = 0xFFF4F6FA;
            p.handleShadow = 0x99000000;
        } else if (eff == THEME_DARK) {
            int n900 = sysColor(c, "system_neutral1_900", 0xFF181A20);
            int n800 = sysColor(c, "system_neutral2_800", 0xFF2B2E38);
            int n700 = sysColor(c, "system_neutral2_700", 0xFF3A3E4B);
            p.boardBg = blend(n900, 0xFF121419, .35f);
            p.boardRim = blend(n700, p.accent, .18f);
            p.keyBg = blend(n800, 0xFF2F333F, .3f);
            p.modBg = blend(n900, n800, .45f);
            p.keyPressed = blend(p.keyBg, p.accent, .35f);
            p.keyRim = alpha(0xFFFFFFFF, .10f);
            p.text = 0xFFF2F4F8;
            p.subText = 0xFFB0B6C4;
            p.popupBg = blend(n700, p.accent, .25f);
            p.popupText = 0xFFFFFFFF;
            p.handle = 0xFFFFFFFF;
            p.handleShadow = 0x77000000;
        } else {
            int n50 = sysColor(c, "system_neutral1_50", 0xFFEDEFF5);
            int n100 = sysColor(c, "system_neutral2_100", 0xFFDDE1EC);
            p.boardBg = blend(n50, 0xFFE9ECF3, .45f);
            p.boardRim = blend(0xFFC5CBD8, p.accent, .18f);
            p.keyBg = 0xFFFFFFFF;
            p.modBg = blend(n100, 0xFFD7DCE8, .45f);
            p.keyPressed = blend(0xFFFFFFFF, p.accent, .22f);
            p.keyRim = 0x22000000;
            p.text = 0xFF1A1C22;
            p.subText = 0xFF5D6372;
            p.popupBg = p.accent;
            p.popupText = p.onAccent;
            p.handle = 0xFFFFFFFF;
            p.handleShadow = 0x77000000;
        }

        if (frost == FROST_SOFT) {
            p.boardBg = alpha(p.boardBg, .90f);
            p.keyBg = alpha(p.keyBg, .92f);
            p.modBg = alpha(p.modBg, .88f);
        } else if (frost == FROST_GLASS) {
            p.boardBg = alpha(p.boardBg, p.superDark ? .80f : .78f);
            p.keyBg = alpha(p.keyBg, p.dark ? .76f : .84f);
            p.modBg = alpha(p.modBg, p.dark ? .68f : .76f);
            p.boardRim = p.dark ? alpha(0xFFFFFFFF, .28f) : alpha(0xFFFFFFFF, .75f);
        }
        return p;
    }
}
