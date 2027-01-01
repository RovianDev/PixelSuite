package io.github.pixelsuite;

import java.util.Set;
import java.util.TreeSet;

final class MiscOptions {
    private MiscOptions() {}
    static final String CLOCK_SECONDS = "clock_seconds";
    static boolean defaultOff(String key) {
        return CLOCK_SECONDS.equals(key) || "pixelsuite_dna_watch".equals(key) || DoNotAnnoyWhatsApp.KEY.equals(key) || UsbTop.KEY.equals(key) || UsbQuick.KEY.equals(key) || OtpFill.KEY.equals(key) || OtpFill.AUTO_KEY.equals(key) || GboardToolbar.KEY.equals(key) || GboardPlus.KEY_SHORTCUTS.equals(key) || GboardPlus.KEY_KEYS.equals(key) || GboardFrost.KEY.equals(key) || GboardPlus.KEY_AR_NO_AUTOCORRECT.equals(key) || GboardPlus.KEY_CLIP.equals(key) || GboardPlus.KEY_HIDE_CHIPS.equals(key) || GboardPlus.KEY_HIDE_MENU.equals(key) || GboardPlus.KEY_HIDE_RIGHT.equals(key) || GboardPlus.KEY_ROWS.equals(key) || GboardPlus.KEY_ROWS_TOP.equals(key) || GboardPlus.KEY_FREE.equals(key) || GboardPlus.KEY_DEL_LETTERS.equals(key) || GboardPlus.KEY_ANGLES.equals(key) || DoNotAnnoy.KEY.equals(key) || RefreshRate90.KEY.equals(key) || ShowFps.KEY.equals(key) || StoreBlocker.UNLOCK_KEY.equals(key) || OtaBlocker.KEY.equals(key) || OtaBlocker.RESET_KEY.equals(key) || CallRecording.KEY.equals(key) || MiscSystem.SECURE_KEY.equals(key) || MiscSystem.A11Y_KEY.equals(key) || KeyboardBarTweak.KEY.equals(key) || MiscSystem.DEV_KEY.equals(key);
    }
    static boolean packageName(String value) {
        return value != null && value.matches("[A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+)*");
    }
    static Set<String> parse(String value) {
        Set<String> result = new TreeSet<String>();
        if (value != null && !"null".equals(value)) for (String item : value.split(",")) if (packageName(item.trim())) result.add(item.trim());
        return result;
    }
    static String join(Set<String> packages) {
        StringBuilder out = new StringBuilder();
        for (String item : new TreeSet<String>(packages)) if (packageName(item)) {
            if (out.length() > 0) out.append(','); out.append(item);
        }
        return out.toString();
    }
    static boolean matches(boolean system, int filter, String label, String pkg, String query) {
        String q=query.trim().toLowerCase(java.util.Locale.ROOT);
        return (filter==2 || (filter==1)==system) && (q.isEmpty()
                || label.toLowerCase(java.util.Locale.ROOT).contains(q) || pkg.toLowerCase(java.util.Locale.ROOT).contains(q));
    }
    static String listCommand(Set<String> packages) { return listCommand(MiscSystem.A11Y_APPS_KEY, packages); }

    static String listCommand(String key, Set<String> packages) {
        String value = join(packages);
        return value.isEmpty() ? "settings delete secure " + key
                : "settings put secure " + key + " '" + value + "'";
    }
    static Set<String> changed(Set<String> before, Set<String> after) {
        Set<String> result = new TreeSet<String>(before);
        for (String item : after) if (!result.add(item)) result.remove(item);
        return result;
    }
    static String stopCommands(Set<String> packages) {
        StringBuilder out = new StringBuilder();
        for (String pkg : packages) if (packageName(pkg) && !PrivacyLock.OUR.equals(pkg)) out.append("; am force-stop ").append(pkg);
        return out.toString();
    }
    static String keyboardCommand(boolean on) {
        return "settings put secure " + KeyboardBarTweak.KEY + " " + (on ? 1 : 0)
                + "; ime=$(settings get secure default_input_method); ime=${ime%%/*}; case \"$ime\" in ''|*[!A-Za-z0-9_.]*) ;; *) am force-stop \"$ime\";; esac";
    }
}
