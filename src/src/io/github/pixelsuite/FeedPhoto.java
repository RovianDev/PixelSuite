package io.github.pixelsuite;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Rect;
import android.hardware.HardwareBuffer;
import android.view.SurfaceControl;

import java.io.File;
import java.io.FileOutputStream;

final class FeedPhoto {
    private FeedPhoto() {}
    private static File folder(Context c) throws Throwable { Context own = (Context) Context.class.getMethod("createCredentialProtectedStorageContext").invoke(c); return new File(own.getFilesDir(), "pixelsuite_feed"); }
    private static File file(Context c, boolean light) throws Throwable { return new File(folder(c), light ? "light.webp" : "dark.webp"); }
    static boolean has(Context c, boolean light) { try { return file(c, light).length() > 0; } catch (Throwable t) { return false; } }
    static Bitmap load(Context c, boolean light) { try { File f = file(c, light); return f.length() > 0 ? BitmapFactory.decodeFile(f.getPath()) : null; } catch (Throwable t) { Health.caught(t); return null; } }
    static void forget(Context c) { try { File[] all = folder(c).listFiles(); if (all != null) for (File f : all) f.delete(); } catch (Throwable t) { Health.caught(t); } }

    static boolean take(Context c, SurfaceControl feed, int width, int height, boolean light) {
        Bitmap hard = null, soft = null;
        try {
            Class<?> k = null; for (String n : new String[]{"android.window.ScreenCaptureInternal", "android.window.ScreenCapture"}) try { k = Class.forName(n); break; } catch (ClassNotFoundException none) { } if (k == null) throw new ClassNotFoundException("ScreenCapture");
            Object b = Class.forName(k.getName() + "$LayerCaptureArgs$Builder").getConstructor(SurfaceControl.class).newInstance(feed); Xp.callMethod(b, "setSourceCrop", new Rect(0, 0, width, height));
            Object shot = Xp.callStaticMethod(k, "captureLayers", Xp.callMethod(b, "build")); if (shot == null) throw new IllegalStateException("Android gave no picture");
            hard = (Bitmap) Xp.callMethod(shot, "asBitmap"); if (hard == null) throw new IllegalStateException("Android gave an empty picture"); soft = hard.copy(Bitmap.Config.ARGB_8888, false); Object buffer = Xp.callMethod(shot, "getHardwareBuffer"); if (buffer instanceof HardwareBuffer) ((HardwareBuffer) buffer).close();
            if (soft == null || soft.getWidth() < width / 2) throw new IllegalStateException("the picture is too small"); if (blank(soft)) return false;
            File to = file(c, light), part = new File(to.getPath() + ".new"); to.getParentFile().mkdirs(); FileOutputStream out = new FileOutputStream(part); try { soft.compress(Bitmap.CompressFormat.WEBP, 82, out); } finally { out.close(); } if (!part.renameTo(to)) throw new IllegalStateException("it couldn't be saved");
            Health.solved("SideFeed", "Picture"); return true;
        } catch (Throwable t) { Health.problem("SideFeed", "Picture", "No picture of the feed for the next start: " + t); return false; }
        finally { if (hard != null) hard.recycle(); if (soft != null) soft.recycle(); }
    }

    private static boolean blank(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight(), first = b.getPixel(w / 2, h / 2), other = 0, all = 0; for (int y = h / 4; y < h * 9 / 10; y += h / 60) for (int x = w / 40; x < w; x += w / 30) { all++; int p = b.getPixel(x, y); if (Math.abs((p >> 16 & 255) - (first >> 16 & 255)) + Math.abs((p >> 8 & 255) - (first >> 8 & 255)) + Math.abs((p & 255) - (first & 255)) > 40) other++; }
        return other * 100 < all * 12;
    }
}
