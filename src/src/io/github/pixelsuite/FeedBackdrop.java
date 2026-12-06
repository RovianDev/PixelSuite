package io.github.pixelsuite;

import java.util.HashMap;
import java.util.Map;

final class FeedBackdrop {
    private FeedBackdrop() {}
    private static final Map<String, Boolean> callers = new HashMap<String, Boolean>();
    private static final String GOOGLE = "com.google.android.googlequicksearchbox";
    private static volatile boolean watching;
    private static volatile boolean stale;

    private static volatile long sOpeningAt; private static int sOpenLooks; private static final java.util.HashSet<String> sSeen = new java.util.HashSet<String>();
    static void install(ClassLoader cl) {
        try {
            Class<?> ws = Xp.findClass("com.android.launcher3.Workspace", cl);
            if (ws != null) Xp.hookAllMethods(ws, "onOverlayScrollChanged", new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) {
                    try { if (p.args.length == 1 && p.args[0] instanceof Float && (Float) p.args[0] > 0f) { if (android.os.SystemClock.uptimeMillis() - sOpeningAt > 3000) sOpenLooks = 0; sOpeningAt = android.os.SystemClock.uptimeMillis(); } } catch (Throwable ignored) { }
                }
            });
        } catch (Throwable ignored) { }

        try {
            Class<?> layer = Xp.findClass("com.android.launcher3.dragndrop.DragLayer", cl);
            if (layer != null) Xp.hookAllMethods(layer, "onOverlayScrollChanged", new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    try {
                        if (WidgetPanel.panelShowing() || !GoogleFeedGate.on()) return;

                        float progress = p.args.length > 0 && p.args[0] instanceof Float ? Math.abs((Float) p.args[0]) : 0f;
                        if (progress <= 0f || progress >= 0.999f) return;
                        Object alpha = Xp.callMethod(p.thisObject, "getAlphaProperty", 0);
                        Xp.callMethod(alpha, "setValue", 1f);
                    } catch (Throwable ignored) { }
                }
            });
        } catch (Throwable ignored) { }
        install();
    }


    private static boolean opening() { return android.os.SystemClock.uptimeMillis() - sOpeningAt < 2500; }

    static void install() {
        Xp.Callback black = new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) {
                if (!watching) watchGoogleUpdates();
                if (p.args.length != 1 || !GoogleFeedGate.on()) return;
                try { if (panel(p)) return; } catch (Throwable ignored) { }
                try {
                    if (p.args.length != 1 || !SuperDark.inEffectNow()) return;
                    int c;
                    if (p.args[0] instanceof Integer) c = (Integer) p.args[0];
                    else if (p.args[0] instanceof Long) c = (Integer) android.graphics.Color.class.getMethod("toArgb", long.class).invoke(null, p.args[0]);
                    else return;
                    if (!panelGrey(c) || !fromForeignView()) return;
                    if (p.args[0] instanceof Integer) p.args[0] = 0xff000000;
                    else p.args[0] = 0xff000000L << 32;
                } catch (Throwable ignored) { }
            }
        };
        try { Xp.hookAllMethods(Class.forName("android.graphics.BaseRecordingCanvas"), "drawColor", black); } catch (Throwable ignored) { }
        try {
            Xp.hookAllMethods(android.app.Application.class, "onCreate", new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) { watchGoogleUpdates(); }
            });
        } catch (Throwable ignored) { }
    }

    private static synchronized void watchGoogleUpdates() {
        if (watching) return;
        try {
            Object a = Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null);
            if (!(a instanceof android.content.Context)) return;
            final android.content.Context app = ((android.content.Context) a).getApplicationContext();
            watching = true;
            android.content.IntentFilter pkgs = new android.content.IntentFilter();
            pkgs.addAction(android.content.Intent.ACTION_PACKAGE_REPLACED);
            pkgs.addAction(android.content.Intent.ACTION_PACKAGE_ADDED);
            pkgs.addDataScheme("package");
            app.registerReceiver(new android.content.BroadcastReceiver() {
                @Override public void onReceive(android.content.Context c, android.content.Intent i) {
                    android.net.Uri d = i.getData();
                    if (d == null || !GOOGLE.equals(d.getSchemeSpecificPart())) return;
                    stale = true;
                    if (!awake(app)) restart();
                }
            }, pkgs);
            app.registerReceiver(new android.content.BroadcastReceiver() {
                @Override public void onReceive(android.content.Context c, android.content.Intent i) {
                    if (stale) restart();
                }
            }, new android.content.IntentFilter(android.content.Intent.ACTION_SCREEN_OFF));
        } catch (Throwable ignored) { }
    }

    private static boolean awake(android.content.Context c) {
        try { return ((android.os.PowerManager) c.getSystemService(android.content.Context.POWER_SERVICE)).isInteractive(); }
        catch (Throwable t) { return true; }
    }

    private static void restart() {
        stale = false;
        android.os.Process.killProcess(android.os.Process.myPid());
    }

    private static volatile Class<?> sPanel;
    private static int sDepth, sLooks;
    private static boolean panel(Xp.Param p) throws Throwable {
        if (p.args.length != 1) return false;
        
        int c;
        if (p.args[0] instanceof Integer) c = (Integer) p.args[0];
        else if (p.args[0] instanceof Long) c = (Integer) android.graphics.Color.class.getMethod("toArgb", long.class).invoke(null, p.args[0]);
        else return false;
        if ((c >>> 24) != 0xff) return false;
        if (sPanel != null) {
            if (sDepth <= 0) return false;
        } else {
            if (c != 0xffffffff && !panelGrey(c)) return false;

            if (!opening() || ++sOpenLooks > 600) return false;
            String k = drawingClass();
            if (k == null) return false;
            synchronized (FeedBackdrop.class) {
                if (sPanel == null) {
                    Object app = Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null);
                    Class<?> cls = Class.forName(k, false, ((android.content.Context) app).getClassLoader());
                    Xp.hookAllMethods(cls, "onDraw", new Xp.Callback() {
                        @Override protected void beforeHookedMethod(Xp.Param q) { sDepth++; }
                        @Override protected void afterHookedMethod(Xp.Param q) { sDepth--; }
                    });
                    sPanel = cls;
                }
            }
        }
        if (p.args[0] instanceof Integer) p.args[0] = 0; else p.args[0] = 0L;
        return true;
    }
    private static String drawingClass() {
        StackTraceElement[] s = new Throwable().getStackTrace();
        for (int i = 1; i < s.length && i < 14; i++) {
            if (!"onDraw".equals(s[i].getMethodName())) continue;
            String k = s[i].getClassName();

            boolean framework = k.startsWith("android.") || (k.startsWith("com.android.") && !k.startsWith("com.android.launcher3.")) || k.startsWith("androidx.") || k.startsWith("io.github.pixelsuite")
                    || k.startsWith("com.google.android.material.") || k.startsWith("java.");
            if (framework || k.contains("Scrim") || k.contains("AllApps") || k.contains("Folder") || k.contains("Recents") || k.contains("Taskbar")) {
                return null;
            }
            return k;
        }
        return null;
    }

    static boolean panelGrey(int c) {
        if ((c >>> 24) != 0xff) return false;
        int r = (c >> 16) & 0xff, g = (c >> 8) & 0xff, b = c & 0xff;
        int max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        return max >= 0x10 && max <= 0x30 && max - min <= 0x0c;
    }

    private static boolean fromForeignView() {
        StackTraceElement[] s = new Throwable().getStackTrace();
        for (int i = 1; i < s.length && i < 14; i++) {
            if (!"onDraw".equals(s[i].getMethodName())) continue;
            String k = s[i].getClassName();
            synchronized (callers) {
                Boolean hit = callers.get(k);
                if (hit == null) {
                    hit = !(k.startsWith("android.") || k.startsWith("com.android.") || k.startsWith("androidx.") || k.startsWith("io.github.pixelsuite"));
                    callers.put(k, hit);
                }
                return hit;
            }
        }
        return false;
    }
}
