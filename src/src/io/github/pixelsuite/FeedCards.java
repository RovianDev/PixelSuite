package io.github.pixelsuite;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.SurfaceControl;
import android.view.View;
import android.view.ViewGroup;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.WeakHashMap;

final class FeedCards {
    private FeedCards() {}
    static final String SEEN = FeedLinks.BACK.replace("FEED_BACK", "FEED_SEEN"); private static final String ID = "SideFeed", WHAT = "White cards", SAYS = "Cards in Google's feed can stay white until you scroll: "; private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static Class<?> sCard; private static Method sTell; private static final WeakHashMap<View, Boolean> sHidden = new WeakHashMap<View, Boolean>(); private static volatile boolean sOpen; private static boolean sMine; private static int sWoken; private static long sWokenAt;
    static void install(ClassLoader cl) {
        try {
            sCard = Class.forName("com.facebook.litho.LithoView", false, cl); Method found = null; int n = 0;
            for (Method m : sCard.getDeclaredMethods()) { Class<?>[] a = m.getParameterTypes(); if (a.length != 1 || a[0] != boolean.class || m.getReturnType() != void.class || Modifier.isStatic(m.getModifiers())) continue; if (m.getName().equals("setVisibilityHint")) { found = m; n = 1; break; } if (m.getName().matches("(set|on)[A-Z].*")) continue; found = m; n++; }
            if (n != 1) throw new NoSuchMethodException(n + " ways to show a card"); sTell = found; sTell.setAccessible(true);
            Xp.hookMethod(sTell, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { if (sMine || !(p.thisObject instanceof View)) return; View v = (View) p.thisObject; if (Boolean.TRUE.equals(p.args[0])) { sHidden.remove(v); return; } sHidden.put(v, true); if (sOpen) later(140); } });
        } catch (Throwable t) { sTell = null; Health.problem(ID, WHAT, SAYS + t); }
    }
    private static final Runnable LOOK = new Guarded() { @Override void go() { if (sOpen) wake(false); } };
    private static void later(long ms) { MAIN.removeCallbacks(LOOK); MAIN.postDelayed(LOOK, ms); }
    private static View feed() { Object root = FeedLinks.feed(); try { return root == null ? null : (View) Xp.getObjectField(root, "mView"); } catch (Throwable t) { return null; } }

    private static int wake(boolean all) {
        View feed = feed(); if (feed == null || sTell == null) return 0; int[] n = {0, 0}; Rect r = new Rect(); walk(feed, all, n, r);
        if (n[1] > 0) { long now = SystemClock.uptimeMillis(); if (now - sWokenAt > 5000) sWoken = 0; sWokenAt = now; if (++sWoken == 8) Health.problem(ID, WHAT, SAYS + "they're hidden again and again"); } if (n[0] > 0 && sWoken < 8) Health.solved(ID, WHAT); return n[0];
    }
    private static void walk(View v, boolean all, int[] n, Rect r) {
        if (v.getVisibility() != View.VISIBLE || v.getWidth() == 0) return;
        if (sCard.isInstance(v)) { if (!v.getLocalVisibleRect(r) || r.isEmpty()) return; n[0]++; if (!all && !sHidden.containsKey(v)) return; n[1]++; sHidden.remove(v); sMine = true; try { if (all) sTell.invoke(v, false); sTell.invoke(v, true); if (all) v.invalidate(); } catch (Throwable t) { Health.problem(ID, WHAT, SAYS + (t.getCause() == null ? t : t.getCause())); } finally { sMine = false; } return; }
        if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i), all, n, r); }
    }

    static void listen(Context c) {
        if (sTell == null) return;
        Xp.callMethod(c.getApplicationContext(), "registerReceiver", new BroadcastReceiver() { @Override public void onReceive(Context x, final Intent i) {
            int cards = 0; try { sOpen = i.getBooleanExtra("on", false); MAIN.removeCallbacks(LOOK); if (sOpen) { cards = wake(i.getBooleanExtra("all", false)); for (long ms : new long[]{150, 500, 1100}) MAIN.postDelayed(LOOK, ms); } } catch (Throwable t) { Health.problem(ID, WHAT, SAYS + t); } if (isOrderedBroadcast()) setResultCode(cards);
        } }, new IntentFilter(SEEN), "android.permission.STATUS_BAR_SERVICE", null, 2);
    }

    static void seen(Context c, boolean on) { try { c.sendBroadcast(new Intent(SEEN).setPackage(SideFeed.GOOGLE).addFlags(Intent.FLAG_RECEIVER_FOREGROUND | Intent.FLAG_RECEIVER_REGISTERED_ONLY).putExtra("on", on)); } catch (Throwable t) { Health.caught(t); } }
    private static int sLooks;

    static void look(final Context c, final SurfaceControl feed, final int w, final int h, final boolean again) {
        final int turn = ++sLooks; MAIN.postDelayed(new Guarded() { @Override void go() {
            if (turn != sLooks || !SideFeed.shows()) return; Bg.handler().post(new Guarded() { @Override void go() {
                final float empty = empty(feed, w, h); if (empty < 0 || turn != sLooks || !SideFeed.shows()) return; if (empty < 0.42f) { Health.solved(ID, "Empty feed"); Health.solved(ID, "Empty page"); return; }
                c.sendOrderedBroadcast(new Intent(SEEN).setPackage(SideFeed.GOOGLE).addFlags(Intent.FLAG_RECEIVER_FOREGROUND).putExtra("on", true).putExtra("all", true), null, new BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { int cards = getResultCode(); if (cards <= 0) { if (empty > 0.9f) { if (again) SideFeed.blank(); else look(c, feed, w, h, true); } return; } if (again) Health.problem(ID, "Empty feed", "Cards in Google's feed were white after it opened (" + cards + " on the screen)"); else look(c, feed, w, h, true); } }, MAIN, 0, null, null);
            } });
        } }, again ? 700 : 1300);
    }

    private static float empty(SurfaceControl feed, int w, int h) {
        Bitmap hard = null, soft = null;
        try {
            Class<?> k = null; for (String n : new String[]{"android.window.ScreenCaptureInternal", "android.window.ScreenCapture"}) try { k = Class.forName(n); break; } catch (ClassNotFoundException none) { } if (k == null) return -1;
            Object b = Class.forName(k.getName() + "$LayerCaptureArgs$Builder").getConstructor(SurfaceControl.class).newInstance(feed); Xp.callMethod(b, "setSourceCrop", new Rect(0, 0, w, h)); Xp.callMethod(b, "setFrameScale", 0.125f);
            Object shot = Xp.callStaticMethod(k, "captureLayers", Xp.callMethod(b, "build")); if (shot == null) return -1; hard = (Bitmap) Xp.callMethod(shot, "asBitmap"); if (hard == null) return -1; soft = hard.copy(Bitmap.Config.ARGB_8888, false); Object buffer = Xp.callMethod(shot, "getHardwareBuffer"); if (buffer instanceof android.hardware.HardwareBuffer) ((android.hardware.HardwareBuffer) buffer).close(); if (soft == null) return -1;
            int sw = soft.getWidth(), sh = soft.getHeight(), run = 0, most = 0, last = 0; int[] row = new int[sw]; for (int y = 0; y < sh; y++) { soft.getPixels(row, 0, sw, 0, y, sw, 1); boolean plain = true; for (int x = sw / 16; x < sw - sw / 16 && plain; x++) plain = near(row[x], row[sw / 16]); run = plain && (run == 0 || near(row[sw / 2], last)) ? run + 1 : plain ? 1 : 0; last = row[sw / 2]; most = Math.max(most, run); } return most / (float) sh;
        } catch (Throwable t) { Health.problem(ID, "Empty feed", "Nobody notices when Google's feed is empty: " + t); return -1; } finally { if (hard != null) hard.recycle(); if (soft != null) soft.recycle(); }
    }
    private static boolean near(int a, int b) { return Math.abs((a >> 16 & 255) - (b >> 16 & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255)) + Math.abs((a & 255) - (b & 255)) < 12; }
}
