package io.github.pixelsuite;

import android.content.Context;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

final class MenuOrder {
    private MenuOrder() {}

    static final String KEY = "pixelsuite_menu_order";
    static final String STOCK = "stock";
    static final String HIDDEN = "pixelsuite_menu_hidden";
    static final String SEEN = "pixelsuite_menu_actions";
    static final String PREFIX = "stock:";
    static final String[] DEFAULT = {"pixelsuite_badge", "pixelsuite_force_stop", ShareApk.TAG, STOCK, "pixelsuite_create", "pixelsuite_icon", "pixelsuite_rename", "pixelsuite_privacy"};

    static List<String> read(Context c) {
        String v = null;
        try { v = Settings.Secure.getString(c.getContentResolver(), KEY); } catch (Throwable ignored) { }
        if (v == null || v.trim().isEmpty() || "null".equals(v.trim())) return null;
        return normalize(v);
    }

    static List<String> normalize(String v) {
        List<String> out = new ArrayList<String>();
        if (v != null) for (String t : v.split(",")) { t = t.trim(); if ((Arrays.asList(DEFAULT).contains(t) || (t.startsWith(PREFIX) && t.length() > PREFIX.length())) && !out.contains(t)) out.add(t); }
        for (String t : DEFAULT) if (!out.contains(t)) {
            int at = Arrays.asList(DEFAULT).indexOf(t);
            int pos = out.size();
            for (int i = at + 1; i < DEFAULT.length; i++) { int j = out.indexOf(DEFAULT[i]); if (j >= 0) { pos = j; break; } }
            out.add(pos, t);
        }
        return out;
    }

    static String encode(List<String> list) {
        StringBuilder b = new StringBuilder();
        for (String t : list) { if (b.length() > 0) b.append(','); b.append(t); }
        return b.toString();
    }

    static java.util.Set<String> hidden(Context c) {
        java.util.Set<String> out = new java.util.HashSet<String>();
        try {
            String v = Settings.Secure.getString(c.getContentResolver(), HIDDEN);
            if (v != null) for (String t : v.split(",")) { t = t.trim(); if (t.startsWith(PREFIX)) out.add(t); }
        } catch (Throwable ignored) { }
        return out;
    }

    static boolean hideable(String tag) {
        return "pixelsuite_create".equals(tag) || "pixelsuite_icon".equals(tag) || "pixelsuite_rename".equals(tag) || "pixelsuite_privacy".equals(tag);
    }

    static boolean hiddenOurs(Context c, String tag) {
        if (!hideable(tag)) return false;
        try {
            String v = Settings.Secure.getString(c.getContentResolver(), HIDDEN);
            return v != null && ("," + v.replace(" ", "") + ",").contains("," + tag + ",");
        } catch (Throwable error) { Health.caught(error); return false; }
    }

    static String ownKey(String tag) {
        return "pixelsuite_badge".equals(tag) ? LauncherFeatures.CLEAR_BADGE_MENU : "pixelsuite_force_stop".equals(tag) ? LauncherFeatures.FORCE_STOP_MENU : ShareApk.TAG.equals(tag) ? ShareApk.KEY : null;
    }

    static String token(Object item, android.content.res.Resources res) {
        try {
            for (java.lang.reflect.Field f : item.getClass().getDeclaredFields()) {
                if (f.getType().isPrimitive() || java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                f.setAccessible(true);
                Object v = f.get(item);
                if (v == null || !v.getClass().getName().contains("StringContainer")) continue;
                for (java.lang.reflect.Field g : v.getClass().getDeclaredFields()) {
                    if (g.getType() != int.class || java.lang.reflect.Modifier.isStatic(g.getModifiers())) continue;
                    g.setAccessible(true);
                    int id = g.getInt(v);
                    if ((id >>> 24) == 0) continue;
                    return PREFIX + res.getResourceEntryName(id);
                }
            }
        } catch (Throwable ignored) { }
        return null;
    }

    static String label(Object item, android.content.res.Resources res) {
        try {
            for (java.lang.reflect.Field f : item.getClass().getDeclaredFields()) {
                if (f.getType().isPrimitive() || java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                f.setAccessible(true);
                Object v = f.get(item);
                if (v == null || !v.getClass().getName().contains("StringContainer")) continue;
                for (java.lang.reflect.Field g : v.getClass().getDeclaredFields()) {
                    if (g.getType() != int.class || java.lang.reflect.Modifier.isStatic(g.getModifiers())) continue;
                    g.setAccessible(true);
                    int id = g.getInt(v);
                    if ((id >>> 24) != 0) return res.getString(id);
                }
            }
        } catch (Throwable ignored) { }
        return null;
    }

    static void remember(Context c, List<?> items) {
        try {
            android.content.SharedPreferences p = c.getSharedPreferences(SEEN, Context.MODE_PRIVATE);
            String seq = p.getString("__seq", "");
            android.content.SharedPreferences.Editor e = null;
            for (Object it : items) {
                String t = token(it, c.getResources());
                if (t == null) continue;
                String l = label(it, c.getResources());
                if (l == null) continue;
                if (l.equals(p.getString(t, null))) continue;
                if (e == null) e = p.edit();
                e.putString(t, l);
                if (!("," + seq + ",").contains("," + t + ",")) seq = seq.isEmpty() ? t : seq + "," + t;
            }
            if (e != null) { e.putString("__seq", seq); e.commit(); }
        } catch (Throwable ignored) { }
    }

    static String name(String tag) {
        switch (tag) {
            case "pixelsuite_badge": return "Clear badge";
            case "pixelsuite_force_stop": return "Force stop";
            case "pixelsuite_share_apk": return "Share APK";
            case "pixelsuite_create": return "Create folder";
            case "pixelsuite_icon": return "Change icon";
            case "pixelsuite_rename": return "Rename";
            case "pixelsuite_privacy": return "Lock app";
            default: return "Pixel launcher's own shortcuts";
        }
    }
}
