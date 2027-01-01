package io.github.pixelsuite;

import android.app.Activity;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Binder;
import android.os.ParcelFileDescriptor;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.InputStream;

public final class HeaderPicture extends ContentProvider {
    static final String AUTHORITY = "io.github.roviandev.pixelsuite.header"; static final int PICK = 826;

    static File file(Context c) { return new File(c.createDeviceProtectedStorageContext().getFilesDir(), "header.jpg"); }
    static void pick(Activity a) {
        Intent i = new Intent("android.provider.action.PICK_IMAGES").setType("image/*");
        if (i.resolveActivity(a.getPackageManager()) == null) i = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*");
        a.startActivityForResult(i, PICK);
    }

    static boolean save(Context c, Uri from) {
        File out = file(c), part = new File(out.getPath() + ".part");
        try {
            BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true;
            try (InputStream in = c.getContentResolver().openInputStream(from)) { BitmapFactory.decodeStream(in, null, o); }
            int small = Math.min(o.outWidth, o.outHeight); if (small <= 0) return false;
            o = new BitmapFactory.Options(); o.inSampleSize = Math.max(1, Integer.highestOneBit(Math.max(1, small / 1080)));
            Bitmap b; try (InputStream in = c.getContentResolver().openInputStream(from)) { b = BitmapFactory.decodeStream(in, null, o); }
            if (b == null) return false;
            b = upright(c, from, b); int w = b.getWidth(), h = Math.min(b.getHeight(), Math.round(w * 0.9f)); float k = Math.min(1f, 1080f / w);
            Bitmap cut = Bitmap.createBitmap(b, 0, Math.round((b.getHeight() - h) * 0.4f), w, h); if (k < 1f) cut = Bitmap.createScaledBitmap(cut, Math.round(w * k), Math.round(h * k), true);
            try (FileOutputStream f = new FileOutputStream(part)) { cut.compress(Bitmap.CompressFormat.JPEG, 90, f); }
            return part.renameTo(out);
        } catch (Throwable t) { Health.caught(t); part.delete(); return false; }
    }
    private static Bitmap upright(Context c, Uri from, Bitmap b) {
        try (InputStream in = c.getContentResolver().openInputStream(from)) {
            int o = new android.media.ExifInterface(in).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1), turn = o == 6 ? 90 : o == 3 ? 180 : o == 8 ? 270 : 0; if (turn == 0) return b;
            android.graphics.Matrix m = new android.graphics.Matrix(); m.setRotate(turn); return Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
        } catch (Throwable t) { return b; }
    }

    @Override public boolean onCreate() { return true; }
    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        boolean ok = Binder.getCallingUid() == android.os.Process.myUid(); String[] who = getContext().getPackageManager().getPackagesForUid(Binder.getCallingUid());
        if (who != null) for (String p : who) if ("com.android.systemui".equals(p)) ok = true;
        if (!ok || !"r".equals(mode) || !"/picture".equals(uri.getPath())) throw new FileNotFoundException();
        return ParcelFileDescriptor.open(file(getContext()), ParcelFileDescriptor.MODE_READ_ONLY);
    }
    @Override public String getType(Uri uri) { return "image/jpeg"; }
    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
