package io.github.pixelsuite;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ChromeTileHq {
    private ChromeTileHq() {}

    private static final int SIDE = 192, MIN = 64;
    private static final long RETRY = 3L * 24 * 3600 * 1000;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService POOL = Executors.newFixedThreadPool(2);
    private static final HashMap<String, Bitmap> sCache = new Keep<String, Bitmap>(64);
    private static final HashMap<String, Boolean> sFull = new Keep<String, Boolean>(400);
    private static final HashSet<String> sBusy = new HashSet<String>();
    private static WeakReference<View> sView = new WeakReference<View>(null);

    static Bitmap get(View tile, String url) {
        if (tile != null) sView = new WeakReference<View>(tile.getRootView());
        return get(tile == null ? null : tile.getContext(), url);
    }

    static Bitmap get(Context c, String url) {
        if (c == null || url == null || !url.startsWith("http")) return null;
        final String k = ChromeTileIcons.key(url);
        synchronized (sCache) {
            if (sCache.containsKey(k)) return sCache.get(k);
        }
        Bitmap b = null;
        File f = file(c, k, ".png");
        try { if (f.isFile()) b = BitmapFactory.decodeFile(f.getPath()); } catch (Throwable ignored) { }
        synchronized (sCache) { sCache.put(k, b); if (b != null) sFull.put(k, full(b)); }
        if (b == null) fetch(c.getApplicationContext(), url, k);
        return b;
    }

    static boolean isFull(String url) {
        synchronized (sCache) { return Boolean.TRUE.equals(sFull.get(ChromeTileIcons.key(url))); }
    }

    private static File file(Context c, String k, String ext) {
        File dir = new File(c.getFilesDir(), "pixelsuite_tile_hq");
        if (!dir.isDirectory()) dir.mkdirs();
        try {
            byte[] d = MessageDigest.getInstance("SHA-1").digest(k.getBytes("UTF-8"));
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < 12; i++) s.append(String.format("%02x", d[i] & 0xff));
            return new File(dir, s + ext);
        } catch (Throwable t) { return new File(dir, Integer.toHexString(k.hashCode()) + ext); }
    }

    private static void fetch(final Context c, final String url, final String k) {
        synchronized (sBusy) { if (!sBusy.add(k)) return; }
        final File miss = file(c, k, ".miss3");
        if (miss.isFile() && System.currentTimeMillis() - miss.lastModified() < RETRY) return;
        POOL.execute(new Runnable() { public void run() {
            Bitmap b = null;
            try { b = find(url); } catch (Throwable ignored) { }
            try {
                if (b == null) { new FileOutputStream(miss).close(); return; }
                FileOutputStream out = new FileOutputStream(file(c, k, ".png"));
                try { b.compress(Bitmap.CompressFormat.PNG, 100, out); } finally { out.close(); }
                miss.delete();
            } catch (Throwable ignored) { }
            final Bitmap got = b;
            MAIN.post(new Runnable() { public void run() {
                synchronized (sCache) { sCache.put(k, got); sFull.put(k, full(got)); }
                View v = sView.get();
                if (v != null) try { ChromeTileIcons.refresh(v); } catch (Throwable ignored) { }
            }});
        }});
    }

    private static final class Pick {
        final String href; final int size; final int rank;
        Pick(String href, int size, int rank) { this.href = href; this.size = size; this.rank = rank; }
    }

    private static Bitmap find(String page) throws Exception {
        URL base = new URL(page);
        List<Pick> picks = new ArrayList<Pick>();
        FINAL.set(null);
        String html = text(base, 400 * 1024);
        if (html != null && FINAL.get() != null) base = FINAL.get();
        if (html != null) {
            Matcher m = Pattern.compile("<link\\b[^>]*>", Pattern.CASE_INSENSITIVE).matcher(html);
            while (m.find()) {
                String tag = m.group();
                String rel = attr(tag, "rel"), href = attr(tag, "href");
                if (rel == null || href == null) continue;
                rel = rel.toLowerCase(Locale.ROOT);
                if (rel.contains("manifest")) { manifest(new URL(base, href), picks); continue; }
                if (rel.contains("mask-icon") || !rel.contains("icon") || href.toLowerCase(Locale.ROOT).endsWith(".svg")) continue;
                int size = size(attr(tag, "sizes"));
                if (rel.contains("apple-touch-icon") && size == 0) size = 180;
                picks.add(new Pick(new URL(base, href).toString(), size, rel.contains("apple-touch-icon") ? 2 : 1));
            }
            Matcher meta = Pattern.compile("<meta\\b[^>]*itemprop\\s*=\\s*[\"']image[\"'][^>]*>", Pattern.CASE_INSENSITIVE).matcher(html);
            if (meta.find()) {
                String src = attr(meta.group(), "content");
                if (src != null && !src.toLowerCase(Locale.ROOT).endsWith(".svg")) {
                    if (src.contains("/1x/")) picks.add(new Pick(new URL(base, src.replace("/1x/", "/2x/")).toString(), 256, 0));
                    picks.add(new Pick(new URL(base, src).toString(), 128, 0));
                }
            }
        }
        picks.add(new Pick(new URL(base, "/apple-touch-icon.png").toString(), 180, 0));
        Collections.sort(picks, new Comparator<Pick>() { public int compare(Pick a, Pick b) {
            int sa = Math.min(a.size, 512), sb = Math.min(b.size, 512);
            if (sa != sb) return sb - sa;
            return b.rank - a.rank;
        }});
        HashSet<String> tried = new HashSet<String>();
        for (Pick p : picks) {
            if (!tried.add(p.href) || tried.size() > 6) continue;
            Bitmap b = image(new URL(p.href));
            if (b == null || Math.min(b.getWidth(), b.getHeight()) < MIN) continue;
            float ratio = (float) b.getWidth() / b.getHeight();
            if (ratio < 0.8f || ratio > 1.25f) continue;
            return tidy(b);
        }
        return null;
    }

    private static void manifest(URL u, List<Pick> picks) {
        try {
            String json = text(u, 200 * 1024);
            if (json == null) return;
            org.json.JSONArray icons = new org.json.JSONObject(json).optJSONArray("icons");
            if (icons == null) return;
            for (int i = 0; i < icons.length(); i++) {
                org.json.JSONObject o = icons.getJSONObject(i);
                String src = o.optString("src", null), type = o.optString("type", "");
                if (src == null || type.contains("svg") || src.toLowerCase(Locale.ROOT).endsWith(".svg")) continue;
                boolean maskable = o.optString("purpose", "").contains("maskable");
                picks.add(new Pick(new URL(u, src).toString(), size(o.optString("sizes", "")), maskable ? 3 : 1));
            }
        } catch (Throwable ignored) { }
    }

    private static int size(String sizes) {
        if (sizes == null) return 0;
        int best = 0;
        Matcher m = Pattern.compile("(\\d+)[xX](\\d+)").matcher(sizes);
        while (m.find()) try { best = Math.max(best, Math.min(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)))); } catch (Throwable ignored) { }
        return best;
    }

    private static String attr(String tag, String name) {
        Matcher m = Pattern.compile("\\b" + name + "\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s>]+))", Pattern.CASE_INSENSITIVE).matcher(tag);
        if (!m.find()) return null;
        String v = m.group(2) != null ? m.group(2) : m.group(3) != null ? m.group(3) : m.group(4);
        return v == null ? null : v.replace("&amp;", "&").trim();
    }

    private static HttpURLConnection open(URL u) throws Exception {
        HttpURLConnection h = (HttpURLConnection) u.openConnection();
        h.setConnectTimeout(8000);
        h.setReadTimeout(8000);
        h.setInstanceFollowRedirects(true);
        h.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 16; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Mobile Safari/537.36");
        return h;
    }

    private static final ThreadLocal<URL> FINAL = new ThreadLocal<URL>();

    private static byte[] read(URL u, int limit) throws Exception {
        HttpURLConnection h = open(u);
        try {
            if (h.getResponseCode() / 100 != 2) return null;
            FINAL.set(h.getURL());
            InputStream in = h.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0 && out.size() < limit) out.write(buf, 0, n);
            in.close();
            return out.toByteArray();
        } finally { h.disconnect(); }
    }

    private static String text(URL u, int limit) {
        try { byte[] b = read(u, limit); return b == null ? null : new String(b, "UTF-8"); } catch (Throwable t) { return null; }
    }

    private static Bitmap image(URL u) {
        try { byte[] b = read(u, 3 * 1024 * 1024); return b == null ? null : BitmapFactory.decodeByteArray(b, 0, b.length); } catch (Throwable t) { return null; }
    }

    private static Bitmap tidy(Bitmap src) {
        int w = src.getWidth(), h = src.getHeight();
        int[] px = new int[w * h];
        src.getPixels(px, 0, w, 0, 0, w, h);
        int l = w, t = h, r = -1, b = -1;
        for (int y = 0; y < h; y++) for (int x = 0; x < w; x++) if ((px[y * w + x] >>> 24) > 16) { if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > b) b = y; }
        if (r < l || b < t) { l = 0; t = 0; r = w - 1; b = h - 1; }
        int cw = r - l + 1, ch = b - t + 1, side = Math.max(cw, ch);
        Bitmap out = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        float scale = (float) SIDE / side;
        float dw = cw * scale, dh = ch * scale;
        android.graphics.RectF dst = new android.graphics.RectF((SIDE - dw) / 2f, (SIDE - dh) / 2f, (SIDE + dw) / 2f, (SIDE + dh) / 2f);
        Bitmap step = src;

        while (Math.max(step.getWidth(), step.getHeight()) > SIDE * 3) {
            Bitmap half = Bitmap.createScaledBitmap(step, step.getWidth() / 2, step.getHeight() / 2, true);
            if (step != src) step.recycle();
            step = half;
        }
        float k = (float) step.getWidth() / w;
        c.drawBitmap(step, new Rect(Math.round(l * k), Math.round(t * k), Math.round((r + 1) * k), Math.round((b + 1) * k)), dst, p);
        if (step != src) step.recycle();
        return out;
    }

    private static boolean full(Bitmap b) {
        if (b == null) return false;
        int w = b.getWidth(), h = b.getHeight();
        int[][] at = {{18, 18}, {82, 18}, {18, 82}, {82, 82}, {50, 6}, {6, 50}};
        for (int[] p : at) if (Color.alpha(b.getPixel(Math.min(w - 1, w * p[0] / 100), Math.min(h - 1, h * p[1] / 100))) < 200) return false;
        return true;
    }
}
