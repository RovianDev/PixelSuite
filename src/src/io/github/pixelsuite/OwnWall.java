package io.github.pixelsuite;

import android.app.WallpaperColors;
import android.app.WallpaperInfo;
import android.app.WallpaperManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Binder;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Parcel;
import android.os.ParcelFileDescriptor;
import android.util.Log;

import java.io.InputStream;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

final class OwnWall {
    private OwnWall() {}
    private static final String TAG = "PixelWall", ASK = "io.github.roviandev.pixelsuite.WALLPAPER", APP = "io.github.roviandev.pixelsuite";

    static Bitmap picture(Context c, boolean lock, int w, int h, float tall) {
        if (allowed()) try { Bitmap b = read(c, lock, w, h, tall); if (b != null) return b; } catch (Throwable t) { Log.w(TAG, "read", t); }
        try { Bitmap b = ask(c, lock, w, h, tall); if (b != null) return b; } catch (Throwable t) { Log.w(TAG, "ask", t); }
        Health.problem("OwnWall", "Picture", "This phone's wallpaper couldn't be read, so the previews only have its colors");
        return null;
    }

    static int stamp(Context c) { try { WallpaperManager m = WallpaperManager.getInstance(c); return m.getWallpaperId(WallpaperManager.FLAG_SYSTEM) * 31 + m.getWallpaperId(WallpaperManager.FLAG_LOCK); } catch (Throwable t) { return 0; } }

    static int[] colors(Context c) {
        int[] out = {0xFF1C1D22, 0xFF34363E};
        try {
            WallpaperColors k = WallpaperManager.getInstance(c).getWallpaperColors(WallpaperManager.FLAG_SYSTEM); if (k == null) return out;
            out[0] = k.getPrimaryColor().toArgb() | 0xFF000000; out[1] = (k.getSecondaryColor() != null ? k.getSecondaryColor() : k.getPrimaryColor()).toArgb() | 0xFF000000;
        } catch (Throwable t) { Log.w(TAG, "colors", t); }
        return out;
    }

    private static boolean allowed() { try { return Boolean.TRUE.equals(android.os.Environment.class.getMethod("isExternalStorageManager").invoke(null)); } catch (Throwable t) { return false; } }

    private static Bitmap read(Context c, boolean lock, int w, int h, float tall) throws Exception {
        WallpaperManager m = WallpaperManager.getInstance(c); Drawable d = null;
        if (lock) {
            ParcelFileDescriptor f = m.getWallpaperFile(WallpaperManager.FLAG_LOCK);
            if (f != null) try (InputStream in = new ParcelFileDescriptor.AutoCloseInputStream(f)) {
                BitmapFactory.Options o = new BitmapFactory.Options(); o.inSampleSize = 2; Bitmap b = BitmapFactory.decodeStream(in, null, o); if (b != null) d = new BitmapDrawable(c.getResources(), b);
            }
        }
        WallpaperInfo live = d == null ? m.getWallpaperInfo() : null;
        if (live != null) d = live.loadThumbnail(c.getPackageManager());
        if (d == null) d = m.getDrawable();
        if (d == null) return null;
        if (d instanceof BitmapDrawable && ((BitmapDrawable) d).getBitmap() != null && ((BitmapDrawable) d).getBitmap().getConfig() == Bitmap.Config.HARDWARE) d = new BitmapDrawable(c.getResources(), ((BitmapDrawable) d).getBitmap().copy(Bitmap.Config.ARGB_8888, false));
        int wide = Math.max(1, d.getIntrinsicWidth()), full = Math.max(1, d.getIntrinsicHeight());
        Bitmap b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); float k = Math.max((float) w / wide, tall / full);
        Canvas on = new Canvas(b); on.drawColor(0xFF000000); on.translate((w - wide * k) / 2, (h - full * k) / 2); on.scale(k, k);
        d.setBounds(0, 0, wide, full); if (d instanceof BitmapDrawable) d.setFilterBitmap(true); d.draw(on);
        try { m.forgetLoadedWallpaper(); } catch (Throwable ignored) { }
        return b;
    }

    private static Bitmap ask(Context c, boolean lock, int w, int h, float tall) throws Exception {
        final Bitmap[] got = {null}; final CountDownLatch done = new CountDownLatch(1);
        Binder answer = new Binder() { @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) {
            if (code != 1) return false;
            if (data.readInt() == 1) { Bitmap b = Bitmap.CREATOR.createFromParcel(data); got[0] = b.getConfig() == Bitmap.Config.ARGB_8888 ? b : b.copy(Bitmap.Config.ARGB_8888, false); }
            done.countDown(); return true;
        } };
        Bundle x = new Bundle(); x.putBinder("answer", answer); x.putBoolean("lock", lock); x.putInt("w", w); x.putInt("h", h); x.putFloat("tall", tall);
        send(c, new Intent(ASK).setPackage("com.android.systemui").addFlags(Intent.FLAG_RECEIVER_FOREGROUND).putExtras(x));
        done.await(2500, TimeUnit.MILLISECONDS); return got[0];
    }

    private static void send(Context c, Intent out) {
        Bundle who = null;
        try {
            Class<?> bo = Class.forName("android.app.BroadcastOptions"); Object o = bo.getMethod("makeBasic").invoke(null);
            bo.getMethod("setShareIdentityEnabled", boolean.class).invoke(o, true); who = (Bundle) bo.getMethod("toBundle").invoke(o);
        } catch (Throwable t) { Log.w(TAG, "share identity", t); }
        if (who != null) try { Context.class.getMethod("sendBroadcast", Intent.class, String.class, Bundle.class).invoke(c, out, null, who); return; } catch (Throwable t) { Log.w(TAG, "send with identity", t); }
        c.sendBroadcast(out);
    }

    static void serve(final Context c) {
        BroadcastReceiver r = new BroadcastReceiver() { @Override public void onReceive(Context context, Intent i) {
            try {
                String from = (String) BroadcastReceiver.class.getMethod("getSentFromPackage").invoke(this); if (!APP.equals(from)) { Log.w(TAG, "not for " + from); return; }
                final IBinder answer = i.getExtras().getBinder("answer"); final int w = i.getIntExtra("w", 0), h = i.getIntExtra("h", 0); if (answer == null || w < 1 || h < 1 || w > 1600 || h > 3200) return;
                final boolean lock = i.getBooleanExtra("lock", false); final float tall = i.getFloatExtra("tall", h);
                new Thread(new Runnable() { @Override public void run() {
                    Parcel d = Parcel.obtain();
                    try {
                        Bitmap b = null; try { b = read(c, lock, w, h, tall); } catch (Throwable t) { Health.problem("OwnWall", "Picture", "System UI couldn't read the wallpaper: " + t); }
                        d.writeInt(b == null ? 0 : 1); if (b != null) b.writeToParcel(d, 0); answer.transact(1, d, null, 0); if (b != null) b.recycle();
                    } catch (Throwable t) { Health.problem("OwnWall", "Picture", "System UI couldn't send the wallpaper: " + t); } finally { d.recycle(); }
                } }, "Pixel Suite wallpaper").start();
            } catch (Throwable t) { Health.problem("OwnWall", "Picture", "System UI couldn't answer: " + t); }
        } };
        try { Context.class.getMethod("registerReceiver", BroadcastReceiver.class, android.content.IntentFilter.class, int.class).invoke(c, r, new android.content.IntentFilter(ASK), 2  ); }
        catch (Throwable t) { Health.problem("OwnWall", "Picture", "System UI can't answer for the wallpaper: " + t); }
    }
}
