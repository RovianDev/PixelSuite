package io.github.pixelsuite;

import java.util.LinkedHashMap;
import java.util.Map;

final class Keep<K, V> extends LinkedHashMap<K, V> {
    private final int most;
    Keep(int most) { this.most = most; }
    @Override protected boolean removeEldestEntry(Map.Entry<K, V> oldest) { return size() > most; }

    static void trim(final android.content.Context c) {
        try { android.app.WallpaperManager.getInstance(c).forgetLoadedWallpaper(); } catch (Throwable t) { Health.caught(t); }
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() { @Override public void run() { Runtime.getRuntime().gc(); } }, 1500);
    }
}
