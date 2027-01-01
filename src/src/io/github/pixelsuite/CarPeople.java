package io.github.pixelsuite;

import android.content.ContentUris;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.net.Uri;
import android.provider.ContactsContract;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class CarPeople {
    private CarPeople() {}
    private static final int[] COLORS = {0xFF5B7CFA, 0xFF2FA866, 0xFFE0703A, 0xFFB4527A, 0xFF7E5BD6, 0xFF2C93A6};
    private static boolean allowed(Context c) { return c.checkSelfPermission("android.permission.READ_CONTACTS") == PackageManager.PERMISSION_GRANTED; }

    static ArrayList<CarStudio.App> load(Context c) {
        ArrayList<CarStudio.App> out = new ArrayList<CarStudio.App>(); String[] want = {ContactsContract.Contacts._ID, ContactsContract.Contacts.LOOKUP_KEY, ContactsContract.Contacts.PHOTO_ID, ContactsContract.Contacts.DISPLAY_NAME};
        if (allowed(c)) { try (Cursor q = c.getContentResolver().query(ContactsContract.Contacts.CONTENT_URI, want, "starred=1 AND has_phone_number=1", null, "display_name COLLATE LOCALIZED")) { while (q != null && q.moveToNext()) add(out, q.getLong(0), q.getString(1), q.isNull(2) ? 0 : q.getLong(2), q.getString(3)); } }
        else { List<String> rows = Root.global("content query --uri content://com.android.contacts/contacts --projection _id:lookup:photo_id:display_name --where 'starred=1 AND has_phone_number=1' --sort 'display_name COLLATE LOCALIZED' 2>/dev/null; true"); Pattern one = Pattern.compile("_id=(\\d+), lookup=(.*?), photo_id=(\\w+), display_name=(.*)$"); if (rows != null) for (String l : rows) { Matcher m = one.matcher(l); if (m.find()) add(out, Long.parseLong(m.group(1)), m.group(2), m.group(3).equals("NULL") ? 0 : Long.parseLong(m.group(3)), m.group(4)); } }
        return out;
    }
    private static void add(ArrayList<CarStudio.App> out, long id, String key, long photo, String name) { if (key == null || name == null) return; CarStudio.App a = new CarStudio.App(key, name, CarStudio.PERSON, false); a.photo = photo == 0 ? 0 : id; out.add(a); }

    static Bitmap face(Context c, long id, String name, int n) {
        Bitmap out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888); Canvas to = new Canvas(out); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); Bitmap photo = null;
        if (id != 0) try {
            Uri who = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, id);
            if (allowed(c)) { try (InputStream in = ContactsContract.Contacts.openContactPhotoInputStream(c.getContentResolver(), who, false)) { if (in != null) photo = BitmapFactory.decodeStream(in); } }
            else { List<String> l = Root.global("content read --uri content://com.android.contacts/contacts/" + id + "/photo 2>/dev/null | base64 -w0; echo"); StringBuilder all = new StringBuilder(); if (l != null) for (String x : l) all.append(x.trim()); byte[] b = android.util.Base64.decode(all.toString(), 0); if (b.length > 0) photo = BitmapFactory.decodeByteArray(b, 0, b.length); }
        } catch (Throwable t) { Health.caught(t); }
        if (photo != null) { BitmapShader s = new BitmapShader(photo, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); float k = Math.max(n / (float) photo.getWidth(), n / (float) photo.getHeight()); Matrix m = new Matrix(); m.setScale(k, k); m.postTranslate((n - photo.getWidth() * k) / 2, (n - photo.getHeight() * k) / 2); s.setLocalMatrix(m); p.setShader(s); to.drawCircle(n / 2f, n / 2f, n / 2f - .5f, p); return out; }
        p.setColor(COLORS[Math.abs(name.hashCode() % COLORS.length)]); to.drawCircle(n / 2f, n / 2f, n / 2f - .5f, p); String first = name.trim().isEmpty() ? "?" : new String(Character.toChars(name.trim().codePointAt(0))).toUpperCase(); p.setColor(0xFFFFFFFF); p.setTextSize(n * .46f); p.setTextAlign(Paint.Align.CENTER); p.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); to.drawText(first, n / 2f, n / 2f - (p.ascent() + p.descent()) / 2, p); return out;
    }
}
