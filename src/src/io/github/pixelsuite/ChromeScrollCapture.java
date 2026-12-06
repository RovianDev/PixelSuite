package io.github.pixelsuite;

final class ChromeScrollCapture {
    private ChromeScrollCapture() {}

    private static final int TRIM_MEMORY_UI_HIDDEN = 20, TRIM_MEMORY_BACKGROUND = 40;

    static void install() {
        try {
            Class<?> at = Class.forName("android.app.ActivityThread");
            Xp.hookAllMethods(at, "handleTrimMemory", new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) {
                    try {
                        if (p.args.length == 0 || !(p.args[0] instanceof Integer) || (Integer) p.args[0] != TRIM_MEMORY_BACKGROUND) return;
                        android.content.Context c = (android.content.Context) at.getMethod("currentApplication").invoke(null);
                        if (c == null || !ChromeLayout.enabled(c)) return;
                        p.args[0] = TRIM_MEMORY_UI_HIDDEN;
                    } catch (Throwable ignored) { }
                }
            });
        } catch (Throwable ignored) { }

        try {
            Xp.hookAllMethods(android.app.ActivityManager.class, "getMyMemoryState", new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    try {
                        if (p.args.length == 0 || !(p.args[0] instanceof android.app.ActivityManager.RunningAppProcessInfo)) return;
                        android.app.ActivityManager.RunningAppProcessInfo info = (android.app.ActivityManager.RunningAppProcessInfo) p.args[0];
                        if (info.lastTrimLevel != TRIM_MEMORY_BACKGROUND) return;
                        android.content.Context c = (android.content.Context) Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null);
                        if (c == null || !ChromeLayout.enabled(c)) return;
                        info.lastTrimLevel = TRIM_MEMORY_UI_HIDDEN;
                    } catch (Throwable ignored) { }
                }
            });
        } catch (Throwable ignored) { }
    }
}
