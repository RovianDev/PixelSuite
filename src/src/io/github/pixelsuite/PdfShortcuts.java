package io.github.pixelsuite;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.Icon;

import java.util.ArrayList;
import java.util.List;

final class PdfShortcuts {
    private PdfShortcuts() {}

    static final String TAB = "tab";
    private static final String SIGNATURE = "shortcut_signature";

    static void update(Context c) {
        if (!PdfHost.APP.equals(c.getPackageName())) return;
        try {
            Object sm = c.getSystemService(Class.forName("android.content.pm.ShortcutManager"));
            if (sm == null) return;
            SharedPreferences prefs = c.getSharedPreferences("pixel_pdf", 0);
            if (!PdfHost.ok(c)) {
                sm.getClass().getMethod("removeAllDynamicShortcuts").invoke(sm);
                prefs.edit().remove(SIGNATURE).apply();
                return;
            }
            I18n.refresh(c);
            boolean black = false; try { black = PdfHost.superDark(c); } catch (Throwable ignored) { }
            boolean dark = black || (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            int tile = black ? 0xff121316 : dark ? 0xff2a2e35 : 0xffffffff;
            int accent = tone(c, dark ? "system_accent1_200" : "system_accent1_600", dark ? 0xff8ab4f8 : 0xff3d5afe);
            String[][] items = {
                    {"scan", "Smart Scan", "ic_pdf_scan", null},
                    {"img2pdf", "Image to PDF", "ic_pdf_img2pdf", "PDF"},
                    {"merge", "Merge PDF", "ic_pdf_merge", null},
                    {"files", "Files", "ic_pdf_nav_files", null}};
            StringBuilder sig = new StringBuilder("v1|").append(tile).append('|').append(accent).append('|').append(I18n.lang());
            for (String[] it : items) sig.append('|').append(I18n.cs(it[1]));
            String now = sig.toString();
            List<?> have = (List<?>) sm.getClass().getMethod("getDynamicShortcuts").invoke(sm);
            if (now.equals(prefs.getString(SIGNATURE, null)) && have != null && have.size() == items.length) return;

            Class<?> kind = Class.forName("android.content.pm.ShortcutInfo$Builder");
            ArrayList<Object> list = new ArrayList<Object>();
            for (int i = 0; i < items.length; i++) {
                String[] it = items[i];
                Intent go;
                if ("scan".equals(it[0]))
                    go = new Intent(Intent.ACTION_VIEW).setClassName(c.getPackageName(), "io.github.pixelsuite.SearchScan").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                else {
                    go = new Intent(Intent.ACTION_VIEW).setClassName(c.getPackageName(), "io.github.pixelsuite.PdfApp").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    if ("files".equals(it[0])) go.putExtra(TAB, 1); else go.putExtra(PdfApp.TOOL, it[0]);
                }
                CharSequence label = I18n.cs(it[1]);
                Object b = kind.getConstructor(Context.class, String.class).newInstance(c, it[0]);
                kind.getMethod("setShortLabel", CharSequence.class).invoke(b, label);
                kind.getMethod("setLongLabel", CharSequence.class).invoke(b, label);
                kind.getMethod("setRank", int.class).invoke(b, i);
                kind.getMethod("setIntent", Intent.class).invoke(b, go);
                Bitmap art = icon(c, it[2], it[3], tile, "files".equals(it[0]) ? accent : 0);
                if (art != null) kind.getMethod("setIcon", Icon.class).invoke(b, Icon.class.getMethod("createWithAdaptiveBitmap", Bitmap.class).invoke(null, art));
                list.add(kind.getMethod("build").invoke(b));
            }
            boolean set = Boolean.TRUE.equals(sm.getClass().getMethod("setDynamicShortcuts", List.class).invoke(sm, list));
            if (set) {
                try { sm.getClass().getMethod("updateShortcuts", List.class).invoke(sm, list); } catch (Throwable ignored) { }
                prefs.edit().putString(SIGNATURE, now).apply();
            }
        } catch (Throwable ignored) { }
    }

    private static int tone(Context c, String name, int fallback) {
        try { int id = c.getResources().getIdentifier(name, "color", "android"); if (id != 0) return c.getResources().getColor(id) | 0xff000000; } catch (Throwable ignored) { }
        return fallback;
    }

    private static Bitmap icon(Context c, String res, String badge, int tile, int tint) {
        try {
            int s = Math.round(108 * c.getResources().getDisplayMetrics().density);
            Bitmap out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888); Canvas cv = new Canvas(out);
            cv.drawColor(tile);
            Drawable d = new PdfApp.Badge(c, res, badge);
            if (tint != 0) { Drawable g = PdfApp.drawable(c, res).mutate(); g.setTint(tint); d = g; }
            int g = Math.round(s * (tint != 0 ? .34f : .42f)), at = (s - g) / 2;
            d.setBounds(at, at, at + g, at + g); d.draw(cv);
            return out;
        } catch (Throwable t) { return null; }
    }

    public static final class Refresh extends BroadcastReceiver {
        @Override public void onReceive(Context context, Intent intent) {
            final PendingResult done = goAsync();
            final Context c = context.getApplicationContext();
            new Thread(new Runnable() { @Override public void run() { try { update(c); } finally { done.finish(); } } }, "shortcuts").start();
        }
    }
}
