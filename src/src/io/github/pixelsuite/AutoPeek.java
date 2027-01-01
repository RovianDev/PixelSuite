package io.github.pixelsuite;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.hardware.display.VirtualDisplay;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.Display;
import android.view.PixelCopy;
import android.view.Surface;

import java.lang.ref.WeakReference;

final class AutoPeek {
    private AutoPeek() {}
    static final int ROWS = 60, COLS = 14, FINE = 180;
    private static final String SAID = "io.github.pixelsuite.AUTO_PEEK", NATIVE = "NativeDisplay:", KEY = "App icons";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Runnable LOOK = AutoPeek::look;
    private static WeakReference<VirtualDisplay> sScreen; private static Surface sSurface; private static byte[] sSaid; private static long sSince; private static int sTurn, sFails, sSame; private static Bitmap sSmall; private static boolean sListening;

    static void hook(final PixelKit.Kit k) {
        k.after("android.hardware.display.VirtualDisplay", "setSurface", 1, p -> {
            VirtualDisplay d = (VirtualDisplay) p.thisObject; Display on = d.getDisplay(); if (on == null || !on.getName().startsWith(NATIVE)) return;
            final Surface s = (Surface) p.args[0];
            MAIN.post(() -> {
                if (s == null) { if (sScreen != null && sScreen.get() == d) stop(); return; }
                sScreen = new WeakReference<VirtualDisplay>(d); sSurface = s; sSaid = null; sFails = 0; sWhite = 0; sPlain = true; sSince = SystemClock.uptimeMillis(); sTurn++; sSame = 0; MAIN.removeCallbacks(LOOK); MAIN.post(LOOK);
            });
        });
        k.before("android.hardware.display.VirtualDisplay", "release", 0, p -> { final Object d = p.thisObject; MAIN.post(() -> { if (sScreen != null && sScreen.get() == d) stop(); }); });
    }
    private static void stop() { MAIN.removeCallbacks(LOOK); sTurn++; sScreen = null; sSurface = null; if (sSaid != null) { sSaid = null; say(null); } }
    private static void look() {
        VirtualDisplay d = sScreen == null ? null : sScreen.get(); Display on = d == null ? null : d.getDisplay(); final int turn = sTurn;
        if (on == null || !on.isValid() || sSurface == null || !sSurface.isValid()) { stop(); return; }
        final Bitmap small = sSmall != null ? sSmall : (sSmall = Bitmap.createBitmap(FINE, FINE, Bitmap.Config.ARGB_8888));
        try {
            PixelCopy.request(sSurface, small, r -> {
                if (turn != sTurn) return;
                if (r == PixelCopy.SUCCESS) { sFails = 0; Health.solved(AutoLook.HEALTH, KEY); white(small, on.getName()); android.graphics.Point p = new android.graphics.Point(); on.getRealSize(p); tell(small, p.x, p.y); } else if (++sFails == 40) Health.problem(AutoLook.HEALTH, KEY, "Over phone apps in the car, the back arrow stays dark (" + r + ")");
                MAIN.postDelayed(LOOK, sFails >= 40 ? 3000 : SystemClock.uptimeMillis() - sSince < 3000 ? 120 : sSame < 4 ? 450 : sSame < 20 ? 900 : 1500);
            }, MAIN);
        } catch (IllegalArgumentException e) { MAIN.postDelayed(LOOK, ++sFails < 40 ? 150 : 3000); }
    }
    private static long sWhite; private static boolean sPlain;

    private static void white(Bitmap b, String screen) {
        if (!sPlain) return; boolean all = true; for (int y = 0; y < FINE && all; y += 9) for (int x = 0; x < FINE && all; x += 12) { int c = b.getPixel(x, y); all = Color.red(c) > 246 && Color.green(c) > 246 && Color.blue(c) > 246; } long now = SystemClock.uptimeMillis();
        if (all) { if (sWhite == 0) sWhite = now; if (now - sWhite > 6000) { sPlain = false; Health.problem(AutoLook.HEALTH, "White screen", "An app in your car showed nothing but white for more than six seconds: " + screen.substring(screen.indexOf('{') + 1, Math.max(screen.indexOf('{') + 1, screen.indexOf('/')))); } return; }
        if (sWhite != 0) { sWhite = 0; } if (now - sSince > 7000) { sPlain = false; Health.solved(AutoLook.HEALTH, "White screen"); }
    }
    private static final int[] sDots = new int[FINE * FINE];
    private static void tell(Bitmap b, int wide, int tall) {
        b.getPixels(sDots, 0, FINE, 0, 0, FINE, FINE); byte[] now = new byte[ROWS * COLS * 3]; int most = 0, each = FINE / ROWS;
        for (int s = 0; s < 3; s++) for (int r = 0; r < ROWS; r++) for (int c = 0; c < COLS; c++) { double sum = 0; for (int i = 0; i < each; i++) { int along = r * each + i; sum += AutoRail.light(sDots[s == 0 ? along * FINE + c : s == 1 ? along * FINE + FINE - 1 - c : (FINE - 1 - c) * FINE + along]); } now[(s * ROWS + r) * COLS + c] = (byte) Math.round(Math.sqrt(sum / each) * 255); }
        if (sSaid != null) for (int i = 0; i < now.length; i++) most = Math.max(most, Math.abs((now[i] & 255) - (sSaid[i] & 255))); if (sSaid != null && most < 8) { sSame++; return; } sSame = 0;
        sSaid = now; sSize = new int[]{wide, tall}; say(now);
    }
    private static int[] sSize = {0, 0};
    private static void say(byte[] rows) {
        Context c = PixelKit.sContext; if (c == null) return;
        Intent i = new Intent(SAID).setPackage(c.getPackageName()).addFlags(Intent.FLAG_RECEIVER_REGISTERED_ONLY | Intent.FLAG_RECEIVER_FOREGROUND); if (rows != null) i.putExtra("rows", rows).putExtra("size", sSize); c.sendBroadcast(i);
    }

    static void listen(Context c) {
        if (sListening) return; sListening = true;
        try {
            c.getApplicationContext().registerReceiver(new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { byte[] rows = i.getByteArrayExtra("rows"); AutoRail.app(rows == null || rows.length != ROWS * COLS * 3 ? null : rows, i.getIntArrayExtra("size")); } }, new IntentFilter(SAID), null, MAIN, 4);
        } catch (Throwable t) { Log.w("AutoLook", "peek: " + t); Health.problem(AutoLook.HEALTH, KEY, "Over phone apps in the car, the back arrow stays dark: " + t); }
    }
}
