package io.github.pixelsuite;

import java.lang.reflect.Field;

final class AutoWide {
    private AutoWide() {}
    static final String KEY = "pixelsuite_x_auto_wide", HEALTH = "kit_auto_wide";
    private static final int LANDSCAPE = 0;
    private static Field sActivity, sDisplay, sPackage;

    static void system(final PixelKit.Kit k) {
        k.after("com.android.server.wm.AppCompatOrientationPolicy", "overrideOrientationIfNeeded", 1, p -> {
            if (sActivity == null) sActivity = field(p.thisObject.getClass(), "mActivityRecord");
            Object a = sActivity.get(p.thisObject); if (a == null) return;
            if (sPackage == null) { sPackage = field(a.getClass(), "packageName"); sDisplay = field(a.getClass(), "mDisplayContent"); }
            if (!PixelKit.apps(KEY).contains(sPackage.get(a))) return;
            Object d = sDisplay.get(a); if (d == null) return; int id = (Integer) Xp.callMethod(d, "getDisplayId");
            if (id == 0 ? !CarPhoneHost.shown() : !car(d) || upright(d)) return;
            if (id != 0) { Object task = Xp.callMethod(a, "getTask"); if (task != null && upright(task)) { Health.solved(HEALTH, "Beside another app"); return; } }
            p.setResult(LANDSCAPE); Health.solved(HEALTH, "Sideways");
        });
    }
    private static boolean car(Object display) { try { return String.valueOf(Xp.getObjectField(Xp.callMethod(display, "getDisplayInfo"), "name")).startsWith("NativeDisplay:"); } catch (Throwable t) { return false; } }

    private static boolean upright(Object display) { android.graphics.Rect b = (android.graphics.Rect) Xp.callMethod(display, "getBounds"); return b.height() > b.width(); }
    private static Field field(Class<?> c, String name) throws NoSuchFieldException { for (; c != null; c = c.getSuperclass()) try { Field f = c.getDeclaredField(name); f.setAccessible(true); return f; } catch (NoSuchFieldException ignored) { } throw new NoSuchFieldException(name); }
}
