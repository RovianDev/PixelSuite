package io.github.pixelsuite;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

final class ChromeFace {
    private ChromeFace() {}
    private static final String ID = "ChromeLayout", WHAT = "Profile picture";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ArrayList<WeakReference<View>> BUTTONS = new ArrayList<WeakReference<View>>();
    private static WeakReference<Object> sWho = new WeakReference<Object>(null);
    private static Bitmap sFace; private static BitmapShader sShader; private static float sShown; private static boolean sRead, sOn; private static int sTries;

    static void install(ClassLoader l) {
        if (sOn) return; sOn = true;
        try {
            Class<?> impl = Class.forName("org.chromium.components.signin.identitymanager.IdentityManagerImpl", false, l); final Class<?> info = Class.forName("org.chromium.components.signin.base.AccountInfo", false, l); info.getMethod("getAccountImage"); impl.getMethod("getNativePointer");
            Xp.Callback made = new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { if (p.getResult() != null) met(p.getResult(), 400); } };
            Xp.Callback news = new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { if (p.thisObject != null) met(p.thisObject, 60); } };
            Xp.Callback asked = new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { if (sWho.get() != p.thisObject) met(p.thisObject, 60); } };
            Xp.hookAllMethods(impl, "create", made); for (String n : new String[]{"onExtendedAccountInfoUpdated", "onPrimaryAccountChanged", "onRefreshTokensLoaded"}) Xp.hookAllMethods(impl, n, news);
            int n = 0; for (Method m : impl.getDeclaredMethods()) if (m.getReturnType() == info && !Modifier.isStatic(m.getModifiers())) { Xp.hookMethod(m, asked); n++; } if (n == 0) throw new NoSuchMethodException("no account");
        } catch (Throwable t) { Health.problem(ID, WHAT, "The profile button in Chrome shows an icon instead of your picture: " + t); }
    }
    private static void met(Object who, int ms) { sWho = new WeakReference<Object>(who); MAIN.removeCallbacks(LOOK); MAIN.postDelayed(LOOK, ms); }
    private static final Runnable LOOK = new Runnable() { @Override public void run() {
        Object who = sWho.get(); if (who == null) return;
        try {
            if (((Number) Xp.callMethod(who, "getNativePointer")).longValue() == 0) return;
            Object first = null; List<?> all = null; Class<?> info = null;
            for (Method m : who.getClass().getDeclaredMethods()) if (m.getParameterTypes().length == 0 && !Modifier.isStatic(m.getModifiers())) { if (m.getReturnType().getName().endsWith(".AccountInfo")) { m.setAccessible(true); first = m.invoke(who); } else if (m.getReturnType() == List.class && first == null) { m.setAccessible(true); all = (List<?>) m.invoke(who); } }
            Bitmap b = first == null ? null : (Bitmap) Xp.callMethod(first, "getAccountImage"); if (first == null && all != null) for (Object one : all) if (one != null && one.getClass().getName().endsWith(".AccountInfo") && b == null) b = (Bitmap) Xp.callMethod(one, "getAccountImage");
            boolean someone = first != null || all != null && !all.isEmpty(); if (b == null && someone && ++sTries < 6) { MAIN.postDelayed(this, 1500L * sTries); return; }
            sTries = 0; Health.solved(ID, WHAT);
            if (b == null && someone && sFace != null) return; take(b, true); keep(b);
        } catch (Throwable t) { Health.problem(ID, WHAT, "Your picture can't be read, so the profile button in Chrome shows an icon: " + t); }
    } };
    private static File file(Context c) { return new File(c.getFilesDir(), "pixelsuite_face.webp"); }
    private static void keep(final Bitmap b) { new Thread("PixelSuiteFace") { @Override public void run() { try { Context c = app(); if (c == null) return; File f = file(c); if (b == null) { f.delete(); return; } FileOutputStream out = new FileOutputStream(f); try { small(b).compress(Bitmap.CompressFormat.WEBP, 92, out); } finally { out.close(); } } catch (Throwable t) { Health.caught(t); } } }.start(); }
    private static Context app() { try { return (Context) Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null); } catch (Throwable t) { return null; } }
    private static Bitmap small(Bitmap b) { int n = Math.min(b.getWidth(), b.getHeight()), to = Math.min(n, 144); Bitmap soft = b.getConfig() == Bitmap.Config.HARDWARE ? b.copy(Bitmap.Config.ARGB_8888, false) : b, cut = Bitmap.createBitmap(soft, (soft.getWidth() - n) / 2, (soft.getHeight() - n) / 2, n, n); return to == n ? cut : Bitmap.createScaledBitmap(cut, to, to, true); }
    private static void take(Bitmap b, boolean move) {
        if (b == null) { if (sFace == null) return; sFace = null; sShader = null; sShown = 0; redraw(); return; } Bitmap s = small(b); boolean had = sFace != null; if (had && s.sameAs(sFace)) return; sFace = s; sShader = new BitmapShader(s, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        if (had || !move) { sShown = 1; redraw(); return; } ValueAnimator v = ValueAnimator.ofFloat(0, 1); v.setDuration(420); v.setInterpolator(ChromeTabTransition.EMPHASIZED); v.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(ValueAnimator x) { sShown = (Float) x.getAnimatedValue(); redraw(); } }); v.start();
    }
    private static void redraw() { for (int i = BUTTONS.size() - 1; i >= 0; i--) { View v = BUTTONS.get(i).get(); if (v == null) BUTTONS.remove(i); else v.invalidate(); } }
    static void on(View button) {
        BUTTONS.add(new WeakReference<View>(button)); if (sRead) return; sRead = true;
        final Context c = button.getContext().getApplicationContext(); new Thread("PixelSuiteFace") { @Override public void run() { try { File f = file(c); final Bitmap b = f.length() > 0 ? BitmapFactory.decodeFile(f.getPath()) : null; if (b != null) MAIN.post(new Runnable() { @Override public void run() { if (sFace == null) take(b, false); } }); } catch (Throwable t) { Health.caught(t); } } }.start();
    }

    static float shown() { return sShader == null ? 0 : sShown; }
    private static final Paint PAINT = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); private static final Matrix FIT = new Matrix();
    static void draw(Canvas c, float cx, float cy, float r, float alpha) {
        BitmapShader s = sShader; Bitmap b = sFace; if (s == null || b == null) return; float in = ChromeTabTransition.clamp(sShown), k = r * (0.7f + 0.3f * in); FIT.setScale(2 * k / b.getWidth(), 2 * k / b.getHeight()); FIT.postTranslate(cx - k, cy - k); s.setLocalMatrix(FIT); PAINT.setShader(s); PAINT.setAlpha(Math.round(255 * ChromeTabTransition.clamp(alpha) * in)); c.drawCircle(cx, cy, k, PAINT);
    }
}
