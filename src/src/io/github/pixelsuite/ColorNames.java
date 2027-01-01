package io.github.pixelsuite;

final class ColorNames {
    private ColorNames() {}
    static final String[] LABELS = {"Normal", "Blue", "Green", "Purple", "Pink", "Orange", "Red", "Teal", "Yellow"}, VALUES = {"0", "1", "2", "3", "4", "5", "6", "7", "8"};
    static final int[] COLORS = {0, 0xff4c8df6, 0xff34a853, 0xff9b72f2, 0xfff06292, 0xffff8f3f, 0xffea4335, 0xff26b5b5, 0xfffbbc04};

    static int parse(String hex) {
        try { String h = hex.trim(); if (h.startsWith("#")) h = h.substring(1); if (h.length() == 3) h = "" + h.charAt(0) + h.charAt(0) + h.charAt(1) + h.charAt(1) + h.charAt(2) + h.charAt(2); return h.length() == 6 ? (int) (0xff000000L | Long.parseLong(h, 16)) : 0; } catch (Throwable t) { return 0; }
    }
    static String hex(int color) { return String.format(java.util.Locale.US, "#%06X", color & 0xffffff); }
    static int color(int value) { return value < 0 ? value | 0xff000000 : value < COLORS.length ? COLORS[value] : 0; }
    static int on(int color) { return 0.299f * (color >> 16 & 255) + 0.587f * (color >> 8 & 255) + 0.114f * (color & 255) > 165 ? 0xff1b1c20 : 0xffffffff; }
}
