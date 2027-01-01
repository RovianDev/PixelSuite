package io.github.pixelsuite;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageItemInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.drawable.AdaptiveIconDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class AutoPairs {
    private AutoPairs() {}
    static final String KEY = "pixelsuite_x_auto_pairs", HEALTH = "AutoSplit", SELF = "io.github.roviandev.pixelsuite", ALIAS = "io.github.pixelsuite.CarPair", NAME = "pair:"; static final int MOST = 12; static final float LEAST = .28f;

    static final class Bin {
        final android.view.View owner;
        final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Path body = new Path();
        final android.graphics.RectF box = new android.graphics.RectF();
        float x,y,size,open,amount;
        boolean hot,show;
        android.animation.ValueAnimator bloom,lid;
        Bin(android.view.View v) {
            owner=v;
            box.set(6,8,18,21.5f);
            body.addRoundRect(box,new float[]{0,0,0,0,2.2f,2.2f,2.2f,2.2f},Path.Direction.CW);
        }
        void begin(float cx,float cy,float width) {
            owner.removeCallbacks(hide); x=cx; y=cy; size=width; show=true;
            enter(true);
        }
        void enter(boolean in) {
            if (bloom!=null) bloom.cancel();
            bloom=android.animation.ValueAnimator.ofFloat(amount,in?1:0);
            bloom.setDuration(in?340:180);
            bloom.setInterpolator(in?new android.view.animation.OvershootInterpolator(2.2f):new android.view.animation.AccelerateInterpolator(1.4f));
            bloom.addUpdateListener(a->{amount=(Float)a.getAnimatedValue(); owner.invalidate();});
            bloom.start();
        }
        boolean hit(float px,float py) { return show && Math.hypot(px-x,py-y)<=size*.78f; }
        void hover(boolean value) {
            if (hot==value) return;
            hot=value;
            if (value) owner.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
            if (lid!=null) lid.cancel();
            lid=android.animation.ValueAnimator.ofFloat(open,value?1:0);
            lid.setDuration(value?300:260);
            lid.setInterpolator(value?new android.view.animation.OvershootInterpolator(2.6f):new android.view.animation.AccelerateDecelerateInterpolator());
            lid.addUpdateListener(a->{open=(Float)a.getAnimatedValue(); owner.invalidate();});
            lid.start();
        }
        final Runnable hide=()->enter(false);
        void finish(boolean removed) {
            show=false; hover(false); owner.removeCallbacks(hide);
            if (removed) { owner.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); owner.postDelayed(hide,225); }
            else enter(false);
        }
        void reset() {
            owner.removeCallbacks(hide);
            if (lid!=null) lid.cancel(); if (bloom!=null) bloom.cancel();
            show=hot=false; amount=open=0;
        }
        void draw(Canvas c) {
            if (amount<=.001f) return;
            float s=size*amount*(1+.095f*open);
            c.save(); c.translate(x,y); c.scale(s/48,s/48);
            int a=Math.min(255,Math.round(255*amount));
            ink.setColor(0xffea4335); ink.setAlpha(a);
            c.drawRoundRect(-24,-24,24,24,15.43f,15.43f,ink);
            c.rotate(-80*(1-amount)); c.scale(1.24f,1.24f); c.translate(-12,-12);
            ink.setColor(0xffffffff); ink.setAlpha(a); c.drawPath(body,ink);
            c.rotate(34*open,19,6.5f); c.translate(0,-1.2f*open);
            box.set(4.5f,4.3f,19.5f,6.5f); c.drawRoundRect(box,.8f,.8f,ink);
            box.set(9.3f,2.6f,14.7f,5); c.drawRoundRect(box,.9f,.9f,ink);
            c.restore();
        }
    }
    static boolean discard(Pair pair) {
        android.os.Parcel in=android.os.Parcel.obtain(),out=android.os.Parcel.obtain();
        try {
            in.writeInt(CarSplitHost.DISCARD); in.writeInt(pair.id); in.writeString(pair.a); in.writeString(pair.b);
            android.os.IBinder wm=(android.os.IBinder)Class.forName("android.os.ServiceManager").getMethod("getService",String.class).invoke(null,"window");
            if (wm.transact(CarPhoneHost.ASK,in,out,0) && out.dataAvail()>=4 && out.readInt()==1) {
                Health.solved(HEALTH,"Remove pair"); return true;
            }
        } catch(Throwable t) { android.util.Log.w("AutoPairs","Remove pair",t); }
        finally {in.recycle();out.recycle();}
        Health.problem(HEALTH,"Remove pair","The two-app shortcut could not be removed");
        return false;
    }

    static final class Pair {
        int id, text = 1; String a = "", b = "", name = ""; float at = .5f;
        String key() { return NAME + id; }
        Pair copy() { Pair p = new Pair(); p.id = id; p.text = text; p.a = a; p.b = b; p.name = name; p.at = at; return p; }
    }

    static boolean tube(Context c) { if (!"1".equals(Settings.Secure.getString(c.getContentResolver(), AutoAny.KEY))) return false; for (Pair p : read(c)) if (TubeShorts.APP.equals(p.a) || TubeShorts.APP.equals(p.b)) return true; return false; }
    static ArrayList<Pair> read(Context c) { try { return parse(Settings.Secure.getString(c.getContentResolver(), KEY)); } catch (Throwable t) { return new ArrayList<Pair>(); } }
    static ArrayList<Pair> parse(String v) {
        ArrayList<Pair> out = new ArrayList<Pair>(); if (v == null) return out;
        for (String one : v.split(";")) { String[] f = one.split(",", -1); if (f.length < 4) continue; try { Pair p = new Pair(); p.id = Integer.parseInt(f[0].trim()); p.a = Uri.decode(f[1]); p.b = Uri.decode(f[2]); p.at = clamp(Float.parseFloat(f[3])); if (f.length > 4) p.name = Uri.decode(f[4]); if (f.length > 5) p.text = Math.max(0, Math.min(2, Integer.parseInt(f[5].trim()))); if (p.id < 1 || p.id > MOST || p.a.isEmpty() || p.b.isEmpty() || by(out, p.id) != null) continue; out.add(p); } catch (NumberFormatException ignored) { } }
        return out;
    }
    static String join(List<Pair> all) { StringBuilder s = new StringBuilder(); for (Pair p : all) s.append(s.length() == 0 ? "" : ";").append(p.id).append(',').append(Uri.encode(p.a, ".-_")).append(',').append(Uri.encode(p.b, ".-_")).append(',').append(String.format(Locale.US, "%.3f", p.at)).append(',').append(Uri.encode(p.name)).append(',').append(p.text); return s.toString(); }
    static String command(List<Pair> all) { return all.isEmpty() ? "settings delete secure " + KEY : "settings put secure " + KEY + " '" + join(all).replace("'", "%27") + "'"; }
    static float clamp(float at) { return Float.isNaN(at) ? .5f : Math.max(LEAST, Math.min(1 - LEAST, at)); }
    static Pair by(List<Pair> all, int id) { for (Pair p : all) if (p.id == id) return p; return null; }
    static Pair by(List<Pair> all, String key) { return key != null && key.startsWith(NAME) ? by(all, number(key.substring(NAME.length()))) : null; }

    static int free(List<Pair> all) { for (int i = 1; i <= MOST; i++) if (by(all, i) == null) return i; return 0; }
    private static int number(String s) { try { return Integer.parseInt(s.trim()); } catch (NumberFormatException e) { return 0; } }
    static int id(ComponentName c) { return c == null || !SELF.equals(c.getPackageName()) ? 0 : id(c.getClassName()); }
    private static int id(String name) { return name != null && name.startsWith(ALIAS) ? number(name.substring(ALIAS.length())) : 0; }
    static ComponentName alias(int id) { return new ComponentName(SELF, ALIAS + id); }

    static boolean entered(Context c) { try { PackageManager pm = c.getPackageManager(); List<Pair> all = read(c); for (int i = 1; i <= MOST; i++) if ((pm.getComponentEnabledSetting(alias(i)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) != (by(all, i) != null)) return false; return true; } catch (Throwable t) { return true; } }

    static String label(PackageManager pm, Pair p) { return p.name.isEmpty() ? app(pm, p.a) + " + " + app(pm, p.b) : p.name; }
    static String app(PackageManager pm, String name) { try { return String.valueOf(pm.getApplicationInfo(name, 0).loadLabel(pm)); } catch (Throwable t) { return name; } }

    static Bitmap round(PackageManager pm, String app, int n) {
        Bitmap out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888); Canvas c = new Canvas(out); Drawable d; try { d = AutoAny.own(app) ? AutoAny.icon(app, pm) : pm.getApplicationIcon(app); if (d == null) d = pm.getDefaultActivityIcon(); } catch (Throwable t) { d = pm.getDefaultActivityIcon(); }
        Path circle = new Path(); circle.addCircle(n / 2f, n / 2f, n / 2f, Path.Direction.CW); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); Bitmap all = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888); Canvas in = new Canvas(all);
        if (d instanceof AdaptiveIconDrawable && ((AdaptiveIconDrawable) d).getBackground() != null) { int more = Math.round(n * (108 / 72f - 1) / 2); for (Drawable one : new Drawable[]{((AdaptiveIconDrawable) d).getBackground(), ((AdaptiveIconDrawable) d).getForeground()}) if (one != null) { one.setBounds(-more, -more, n + more, n + more); one.draw(in); } }
        else { in.drawColor(0xFFFFFFFF); int edge = Math.round(n * .16f); d.setBounds(edge, edge, n - edge, n - edge); d.draw(in); }
        p.setShader(new android.graphics.BitmapShader(all, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)); c.drawPath(circle, p); return out;
    }

    static int tint(Bitmap b) { Bitmap s = Bitmap.createScaledBitmap(b, 12, 12, true); float r = 0, g = 0, u = 0, all = 0; for (int y = 0; y < 12; y++) for (int x = 0; x < 12; x++) { int v = s.getPixel(x, y); float red = (v >> 16 & 255) / 255f, green = (v >> 8 & 255) / 255f, blue = (v & 255) / 255f, most = Math.max(red, Math.max(green, blue)), least = Math.min(red, Math.min(green, blue)), w = (v >>> 24) / 255f * (.04f + (most - least) * most); r += red * w; g += green * w; u += blue * w; all += w; } return all <= 0 ? 0xFF5B7CFA : 0xFF000000 | Math.round(r / all * 255) << 16 | Math.round(g / all * 255) << 8 | Math.round(u / all * 255); }
    static int deep(int c, float k) { return 0xFF000000 | Math.round((c >> 16 & 255) * k + 20 * (1 - k)) << 16 | Math.round((c >> 8 & 255) * k + 22 * (1 - k)) << 8 | Math.round((c & 255) * k + 28 * (1 - k)); }

    private static final java.util.LinkedHashMap<String, Bitmap> MADE = new java.util.LinkedHashMap<String, Bitmap>(16, .75f, true) { @Override protected boolean removeEldestEntry(java.util.Map.Entry<String, Bitmap> e) { return size() > 16; } };
    static Bitmap icon(PackageManager pm, String a, String b, int n) {
        String key = a + "|" + b + "|" + n; synchronized (MADE) { Bitmap had = MADE.get(key); if (had != null) return had; } Bitmap out = joined(pm, a, b, n, true); synchronized (MADE) { MADE.put(key, out); } return out;
    }
    static void forget() { synchronized (MADE) { MADE.clear(); } synchronized (PARTS) { PARTS.clear(); } }

    static Bitmap[] layers(PackageManager pm, String app, int n) {
        int more = Math.round(n * 1.5f); Bitmap back = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888), front = Bitmap.createBitmap(more, more, Bitmap.Config.ARGB_8888); Canvas b = new Canvas(back), f = new Canvas(front); Drawable d; try { d = pm.getApplicationIcon(app); } catch (Throwable t) { d = pm.getDefaultActivityIcon(); } b.drawColor(0xFFFFFFFF); int out = (more - n) / 2;
        if (d instanceof AdaptiveIconDrawable && ((AdaptiveIconDrawable) d).getBackground() != null) { Drawable under = ((AdaptiveIconDrawable) d).getBackground(), over = ((AdaptiveIconDrawable) d).getForeground(); under.setBounds(-out, -out, n + out, n + out); under.draw(b); if (over != null) { over.setBounds(0, 0, more, more); over.draw(f); } }
        else { int edge = out + Math.round(n * .14f); d.setBounds(edge, edge, more - edge, more - edge); d.draw(f); } return new Bitmap[]{back, front};
    }

    static final class Part { final float[][] back = new float[3][SPOTS * SPOTS]; Bitmap logo; float size = 1, x, y; boolean whole, light, dark, strong; final float[] tint = new float[3], reach = {.5f, .5f}; }
    private static final int SPOTS = 8; static final int SOFT = 40;

    private static final float ASIDE = .156f, LARGE = .465f, WAY = .42f, AIR = .024f;
    private static final java.util.LinkedHashMap<String, Part> PARTS = new java.util.LinkedHashMap<String, Part>(16, .75f, true) { @Override protected boolean removeEldestEntry(java.util.Map.Entry<String, Part> e) { return size() > 14; } };
    private static boolean empty(int f, int b) { return f >>> 24 < 20 || Math.max(Math.abs((f >> 16 & 255) - (b >> 16 & 255)), Math.max(Math.abs((f >> 8 & 255) - (b >> 8 & 255)), Math.abs((f & 255) - (b & 255)))) < 14; }
    static Part part(PackageManager pm, String app, int n) {
        String key = app + "|" + n; synchronized (PARTS) { Part had = PARTS.get(key); if (had != null) return had; }
        Part p = new Part(); Bitmap[] l = layers(pm, app, n); int off = (l[1].getWidth() - n) / 2, all = n * n, head = 0, tail = 0; int[] b = new int[all], f = new int[all], next = new int[all]; l[0].getPixels(b, 0, n, 0, 0, n, n); l[1].getPixels(f, 0, n, off, off, n, n); boolean[] out = new boolean[all];
        for (int i = 0; i < all; i++) { int x = i % n, y = i / n; if ((x == 0 || y == 0 || x == n - 1 || y == n - 1) && empty(f[i], b[i])) { out[i] = true; next[tail++] = i; } }
        while (head < tail) { int i = next[head++], x = i % n; for (int k = 0; k < 4; k++) { int j = k == 0 ? x > 0 ? i - 1 : -1 : k == 1 ? x < n - 1 ? i + 1 : -1 : k == 2 ? i - n : i + n; if (j < 0 || j >= all || out[j] || !empty(f[j], b[j])) continue; out[j] = true; next[tail++] = j; } }
        float mid = n / 2f, weight = 0; int left = n, top = n, right = -1, low = -1, many = 0, room = 0, q = Math.round(n * .15f), core = n - 2 * q; int[] seen = new int[SPOTS * SPOTS]; float[] mean = new float[3];
        for (int i = 0; i < all; i++) {
            int x = i % n, y = i / n; if (x >= q && x < q + core && y >= q && y < q + core) { int at = (y - q) * SPOTS / core * SPOTS + (x - q) * SPOTS / core; seen[at]++; for (int k = 0; k < 3; k++) { int v = b[i] >> 16 - 8 * k & 255; p.back[k][at] += v; mean[k] += v / (float) (core * core); } }
            float dx = x + .5f - mid, dy = y + .5f - mid; if (dx * dx + dy * dy > mid * mid) { f[i] = 0; continue; } room++; if (out[i]) { f[i] = 0; continue; }
            int v = f[i], alpha = v >>> 24, red = v >> 16 & 255, green = v >> 8 & 255, blue = v & 255; if (alpha > 48) { many++; left = Math.min(left, x); right = Math.max(right, x); top = Math.min(top, y); low = Math.max(low, y); } float w = alpha / 255f * (.02f + (Math.max(red, Math.max(green, blue)) - Math.min(red, Math.min(green, blue))) / 255f); p.tint[0] += red * w; p.tint[1] += green * w; p.tint[2] += blue * w; weight += w;
        }
        for (int i = 0; i < seen.length; i++) for (int k = 0; k < 3; k++) p.back[k][i] /= Math.max(1, seen[i]); for (int k = 0; k < 3; k++) p.tint[k] = weight <= 0 ? 128 : p.tint[k] / weight;
        p.light = Math.min(mean[0], Math.min(mean[1], mean[2])) > 232; p.dark = Math.max(mean[0], Math.max(mean[1], mean[2])) < 60; p.strong = Math.max(p.tint[0], Math.max(p.tint[1], p.tint[2])) - Math.min(p.tint[0], Math.min(p.tint[1], p.tint[2])) > 70; p.whole = right < 0 || many > room * .8f;
        if (p.whole) p.logo = round(pm, app, n);
        else {
            int s = Math.max(right - left, low - top) + 3; float cx = (left + right + 1) / 2f, cy = (top + low + 1) / 2f; p.logo = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888); new Canvas(p.logo).drawBitmap(Bitmap.createBitmap(f, n, n, Bitmap.Config.ARGB_8888), Math.round(s / 2f - cx), Math.round(s / 2f - cy), null); p.size = s / (float) n; p.x = cx / n - .5f; p.y = cy / n - .5f; p.reach[0] = p.reach[1] = .1f;
            for (int i = 0; i < all; i++) if (f[i] >>> 24 > 48) { float t = (i % n + .5f - cx + i / n + .5f - cy) * .7071f / s; p.reach[0] = Math.max(p.reach[0], -t); p.reach[1] = Math.max(p.reach[1], t); }
        }
        synchronized (PARTS) { PARTS.put(key, p); } return p;
    }

    private static float[][] field(Part p, Part other, float e) {
        boolean pale = p.dark && p.strong && other.light; float k = p.light || pale ? other.light || other.dark && other.strong ? .17f : .06f : p.dark ? p.strong ? .55f : .25f : 0; float[] h = new float[3]; android.graphics.Color.RGBToHSV(Math.round(p.tint[0]), Math.round(p.tint[1]), Math.round(p.tint[2]), h); h[1] = Math.min(1, h[1] * 1.15f + .05f); h[2] = p.light || pale ? Math.max(h[2], .8f) : .36f; int to = android.graphics.Color.HSVToColor(h);
        float[][] out = new float[3][SPOTS * SPOTS]; for (int c = 0; c < 3; c++) for (int i = 0; i < SPOTS * SPOTS; i++) { float was = p.back[c][i], v = (pale ? 255 : was) * (1 - k) + (to >> 16 - 8 * c & 255) * k; out[c][i] = was + (v - was) * e; } return out;
    }
    private static float spot(float[] f, float u, float v) { float x = Math.max(0, Math.min(SPOTS - 1, u * SPOTS - .5f)), y = Math.max(0, Math.min(SPOTS - 1, v * SPOTS - .5f)); int i = Math.min(SPOTS - 2, (int) x), j = Math.min(SPOTS - 2, (int) y); x -= i; y -= j; i += j * SPOTS; return (f[i] * (1 - x) + f[i + 1] * x) * (1 - y) + (f[i + SPOTS] * (1 - x) + f[i + SPOTS + 1] * x) * y; }
    private static float fit(Part p, int way) { return Math.min(LARGE * (p.whole ? 1.04f : 1), Math.min(p.size * 1.12f, .284f / p.reach[way])); }
    private static float aside(Part p, int way, float z) { return Math.max(.08f, Math.min(ASIDE, (.475f - p.reach[way] * z) * .7071f)); }

    static void paint(Canvas c, Part below, Part other, float x, float y, float size, float m, int side, boolean round, Bitmap soft, int[] px) {
        float e = Math.max(0, Math.min(1, m)), wide = size * 2; Part one = side > 0 ? below : other, two = side > 0 ? other : below; float[][] a = field(one, two, e), b = field(two, one, e); float way = one.dark && !one.strong && two.light || two.dark && !two.strong && one.light ? .2f : WAY, shift = side * (1 - e) * (.7072f + way);
        for (int j = 0, i = 0; j < SOFT; j++) for (int k = 0; k < SOFT; k++, i++) { float u = (k + .5f) / SOFT, v = (j + .5f) / SOFT, t = Math.max(0, Math.min(1, ((u + v - 1) * .7071f - shift + way) / (2 * way))); t = t * t * (3 - 2 * t); int all = 0xFF; for (int n = 0; n < 3; n++) { float p = spot(a[n], u, v), q = spot(b[n], u, v); all = all << 8 | Math.max(0, Math.min(255, Math.round((float) Math.sqrt(p * p * (1 - t) + q * q * t)))); } px[i] = all; }
        soft.setPixels(px, 0, SOFT, 0, 0, SOFT, SOFT); Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); android.graphics.BitmapShader fill = new android.graphics.BitmapShader(soft, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); android.graphics.Matrix at = new android.graphics.Matrix(); at.setScale(wide / SOFT, wide / SOFT); at.postTranslate(x - size, y - size); fill.setLocalMatrix(at); p.setShader(fill); if (round) c.drawCircle(x, y, size - .5f, p); else c.drawRect(x - size, y - size, x + size, y + size, p); p.setShader(null);
        int kept = c.save(); if (round && e < 1) { Path in = new Path(); in.addCircle(x, y, size, Path.Direction.CW); c.clipPath(in); } int bw = side > 0 ? 0 : 1, ow = 1 - bw; float bz = fit(below, bw), oz = fit(other, ow), bs = -side * aside(below, bw, bz), os = side * (aside(other, ow, oz) + .34f * (1 - e)), go = Math.max(0, m);
        android.graphics.RectF br = box(x + (below.x + (bs - below.x) * go) * wide, y + (below.y + (bs - below.y) * go) * wide, (below.size + (bz - below.size) * go) * wide), or = box(x + os * wide, y + os * wide, oz * (.8f + .2f * go) * wide), first = side > 0 ? br : or, front = side > 0 ? or : br; int seen = Math.round(255 * Math.min(1, e * 1.7f)), fa = side > 0 ? 255 : seen, ta = side > 0 ? seen : 255;
        if (e > .01f) {
            int in = c.saveLayer(x - size, y - size, x + size, y + size, null); p.setAlpha(fa); c.drawBitmap(one.logo, null, first, p); p.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_OUT)); p.setAlpha(Math.round(ta * e)); float air = AIR * wide * e;
            for (int i = 0; i < 12; i++) { float dx = air * (float) Math.cos(i * Math.PI / 6), dy = air * (float) Math.sin(i * Math.PI / 6); front.offset(dx, dy); c.drawBitmap(two.logo, null, front, p); front.offset(-dx, -dy); } p.setXfermode(null); c.restoreToCount(in);
        } else { p.setAlpha(fa); c.drawBitmap(one.logo, null, first, p); }
        p.setAlpha(ta); c.drawBitmap(two.logo, null, front, p); c.restoreToCount(kept);
    }
    private static android.graphics.RectF box(float x, float y, float wide) { return new android.graphics.RectF(x - wide / 2, y - wide / 2, x + wide / 2, y + wide / 2); }
    private static Bitmap joined(PackageManager pm, String one, String two, int n, boolean round) { Bitmap out = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888); int m = Math.max(96, Math.min(192, n)); paint(new Canvas(out), part(pm, one, m), part(pm, two, m), n / 2f, n / 2f, n / 2f, 1, 1, round, Bitmap.createBitmap(SOFT, SOFT, Bitmap.Config.ARGB_8888), new int[SOFT * SOFT]); return out; }
    private static void blur(float[] v, int n, int r) {
        float[] line = new float[n]; float all = 2 * r + 1;
        for (int way = 0; way < 2; way++) { int step = way == 0 ? 1 : n, next = way == 0 ? n : 1; for (int l = 0; l < n; l++) { int at = l * next; float sum = 0; for (int i = 0; i < n; i++) line[i] = v[at + i * step]; for (int i = -r; i <= r; i++) sum += line[Math.max(0, Math.min(n - 1, i))]; for (int i = 0; i < n; i++) { v[at + i * step] = sum / all; sum += line[Math.min(n - 1, i + r + 1)] - line[Math.max(0, i - r)]; } } }
    }

    private static volatile List<Pair> sPairs = new ArrayList<Pair>(); private static Context sContext;
    static List<Pair> now() { return sPairs; }

    private static void over() {
        try {
            Xp.hookMethod(Class.forName("android.app.ContextImpl").getDeclaredMethod("startActivity", android.content.Intent.class, android.os.Bundle.class), new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
                if (!(p.args[0] instanceof android.content.Intent) || !(p.args[1] instanceof android.os.Bundle)) return; ComponentName c = ((android.content.Intent) p.args[0]).getComponent(); int display = ((android.os.Bundle) p.args[1]).getInt("android.activity.launchDisplayId", 0); if (c == null || display <= 0 || id(c) > 0) return;
                android.os.Parcel in = android.os.Parcel.obtain(), out = android.os.Parcel.obtain();
                try { in.writeInt(CarSplitHost.BRING); in.writeInt(display); in.writeString(c.getPackageName()); android.os.IBinder w = (android.os.IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "window"); if (w.transact(CarPhoneHost.ASK, in, out, 0) && out.dataAvail() >= 4 && out.readInt() == 1) p.setResult(null); Health.solved(HEALTH, "Comes over"); }
                catch (Throwable t) { Health.problem(HEALTH, "Comes over", "A video can stop when you open its app alone instead of in a pair: " + t); } finally { in.recycle(); out.recycle(); }
            } });
        } catch (Throwable t) { Health.problem(HEALTH, "Comes over", "A video can stop when you open its app alone instead of in a pair: this Android changed: " + t); }
    }
    static void start(final Context c, ClassLoader cl) {
        sContext = c; sPairs = read(c); over();
        try {
            c.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(KEY), false, new android.database.ContentObserver(new Handler(Looper.getMainLooper())) { @Override public void onChange(boolean self) {
                List<Pair> was = sPairs; sPairs = read(c);
                try { for (Pair p : sPairs) { Pair old = by(was, p.id); if (old == null || !(old.a.equals(p.a) && old.b.equals(p.b) && old.name.equals(p.name))) { AutoFast.changed(); forget(); pictures(cl); break; } } Health.solved(HEALTH, "Changed"); } catch (Throwable t) { Health.problem(HEALTH, "Changed", "A pair you changed keeps its old name in your car until Android Auto starts again: " + t); }
                AutoOrder.pairs(); } });
            Xp.Callback name = new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { Pair one = of(p.thisObject); if (one != null) try { p.setResult(label(sContext.getPackageManager(), one)); Health.solved(HEALTH, "Shortcut"); } catch (Throwable t) { Health.problem(HEALTH, "Shortcut", "Two apps in your car's list have no name: " + t); } } };
            Xp.Callback picture = new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { Pair one = of(p.thisObject); if (one != null) try { p.setResult(new BitmapDrawable(sContext.getResources(), icon(sContext.getPackageManager(), one.a, one.b, 192))); } catch (Throwable t) { Health.problem(HEALTH, "Shortcut", "Two apps in your car's list have no picture: " + t); } } };
            int n = 0; for (Class<?> in : new Class<?>[]{PackageItemInfo.class, ResolveInfo.class}) { n += Xp.hookAllMethods(in, "loadLabel", name).size(); n += Xp.hookAllMethods(in, "loadIcon", picture).size(); } Xp.hookAllMethods(PackageItemInfo.class, "loadUnbadgedIcon", picture);
            Xp.hookAllMethods(Class.forName("android.app.ApplicationPackageManager"), "getActivityIcon", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { Object a = p.args[0]; ComponentName who = a instanceof ComponentName ? (ComponentName) a : a instanceof android.content.Intent ? ((android.content.Intent) a).getComponent() : null; Pair one = who == null ? null : by(sPairs, id(who)); if (one != null) p.setResult(new BitmapDrawable(sContext.getResources(), icon(sContext.getPackageManager(), one.a, one.b, 192))); } });

            int made = 0; for (java.lang.reflect.Method m : DexLook.methods(c, cl, PAINTED)) { Class<?>[] a = m.getParameterTypes(); int d = -1, w = -1; for (int i = 0; i < a.length; i++) { if (a[i] == Drawable.class) d = i; if (a[i] == ComponentName.class) w = i; } if (d < 0 || w < 0) continue; final int what = d, whose = w; made++;
                Xp.hookMethod(m, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { int id = id((ComponentName) p.args[whose]); if (id == 0) return; Pair one = by(sPairs, id); if (one != null) try { p.args[what] = picture(sContext.getPackageManager(), one); Health.solved(HEALTH, "Picture"); } catch (Throwable t) { Health.problem(HEALTH, "Picture", "Two apps in your car's list have no picture: " + t); } } }); }
            if (made == 0) Health.problem(HEALTH, "Picture", "Two apps in your car's list have no picture: Android Auto paints them another way");
            if (n < 4) throw new IllegalStateException("names come another way");
        } catch (Throwable t) { Health.problem(HEALTH, "Shortcut", "Two apps in your car's list have no name: " + t); }
    }

    private static void pictures(ClassLoader cl) throws Exception {
        Class<?> kept = DexLook.home(sContext, cl, "GH.AppIconCache"); if (kept == null) throw new IllegalStateException("its pictures are kept somewhere else"); int n = 0;
        for (java.lang.reflect.Field f : kept.getDeclaredFields()) if (java.lang.reflect.Modifier.isStatic(f.getModifiers()) && f.getType() == kept) { f.setAccessible(true); Object it = f.get(null); n++; if (it != null) for (java.lang.reflect.Field g : kept.getDeclaredFields()) if (!java.lang.reflect.Modifier.isStatic(g.getModifiers()) && g.getType() == android.util.LruCache.class) { g.setAccessible(true); ((android.util.LruCache<?, ?>) g.get(it)).evictAll(); n += 10; } }
        if (n == 0 || n == 1 && kept.getDeclaredFields().length == 0) throw new IllegalStateException("its pictures are kept another way");
    }
    private static final String PAINTED = "using adaptive icon layers (componentName=%s)";

    private static Drawable picture(PackageManager pm, Pair p) {
        int in = 180, n = 270; Bitmap all = joined(pm, p.a, p.b, in, false), back = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888), front = Bitmap.createBitmap(2, 2, Bitmap.Config.ARGB_8888); Paint k = new Paint(Paint.FILTER_BITMAP_FLAG); android.graphics.BitmapShader fill = new android.graphics.BitmapShader(all, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); android.graphics.Matrix move = new android.graphics.Matrix(); move.setTranslate((n - in) / 2f, (n - in) / 2f); fill.setLocalMatrix(move);
        k.setShader(fill); new Canvas(back).drawPaint(k); android.content.res.Resources r = sContext.getResources(); return new AdaptiveIconDrawable(new BitmapDrawable(r, back), new BitmapDrawable(r, front));
    }
    private static Pair of(Object info) {
        if (sPairs.isEmpty()) return null; PackageItemInfo i = info instanceof ResolveInfo ? ((ResolveInfo) info).activityInfo : (PackageItemInfo) info; int id = i == null || !SELF.equals(i.packageName) ? 0 : id(i.name); return id == 0 ? null : by(sPairs, id);
    }
}
