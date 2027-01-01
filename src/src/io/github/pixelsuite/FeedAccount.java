package io.github.pixelsuite;

import android.app.Activity;
import android.app.Dialog;
import android.app.Instrumentation;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.SparseIntArray;
import android.view.View;
import android.view.ViewGroup;

final class FeedAccount {
    private FeedAccount() {}
    static final String EXTRA = "pixelsuite_account"; private static final String ID = "SideFeed", WHAT = "Google account on the lock screen"; private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final SparseIntArray KNOWN = new SparseIntArray(); private static long sAsked, sOpens;

    static void install(ClassLoader cl) {
        try {
            int n = Xp.hookAllMethods(View.class, "performClick", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
                View v = (View) p.thisObject; if (v.getId() == View.NO_ID || kind(v) != 1 || !FeedLinks.waiting(v.getContext())) return; ask(v.getContext(), "tapped"); p.setResult(true);
            } }).size(); if (n == 0) throw new NoSuchMethodException("performClick");

            Xp.hookAllMethods(Dialog.class, "show", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
                Dialog d = (Dialog) p.thisObject; if (d.isShowing() || !FeedLinks.waiting(d.getContext())) return; View root = d.getWindow() == null ? null : d.getWindow().peekDecorView(); if (root == null || !account(root, new int[]{600})) return; p.setResult(null); ask(d.getContext(), "its window was held back");
            } });
            Xp.hookAllMethods(Class.forName("android.view.WindowManagerGlobal"), "addView", new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) {
                if (!(p.args[0] instanceof View)) return; final View root = (View) p.args[0]; final Context c = root.getContext(); if (c == null || !FeedLinks.waiting(c)) return;
                MAIN.postDelayed(new Runnable() { @Override public void run() { try {
                    if (!root.isAttachedToWindow() || root.getVisibility() != View.VISIBLE || !FeedLinks.waiting(c) || disc(root, new int[]{4000}) != null || !account(root, new int[]{600})) return; root.setVisibility(View.GONE); root.dispatchKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, 4)); root.dispatchKeyEvent(new android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, 4)); ask(c, "it was closed again"); Health.problem(ID, WHAT, "Your Google account opened for a moment on the lock screen before it was closed");
                } catch (Throwable t) { Health.caught(t); } } }, 30);
            } });
            Xp.hookAllMethods(Instrumentation.class, "callActivityOnCreate", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
                if (!(p.args[0] instanceof Activity)) return; Intent i = ((Activity) p.args[0]).getIntent(); if (i == null || !i.hasExtra(EXTRA)) return; i.removeExtra(EXTRA); open((Activity) p.args[0], 0);
            } });
            Xp.hookAllMethods(Instrumentation.class, "callActivityOnNewIntent", new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) {
                if (!(p.args[0] instanceof Activity) || !(p.args[1] instanceof Intent) || !((Intent) p.args[1]).hasExtra(EXTRA)) return; ((Intent) p.args[1]).removeExtra(EXTRA); Intent now = ((Activity) p.args[0]).getIntent(); if (now != null) now.removeExtra(EXTRA); open((Activity) p.args[0], 0);
            } });
            Health.solved(ID, WHAT);
        } catch (Throwable t) { Health.problem(ID, WHAT, "Your Google account can be opened from the feed on the lock screen without unlocking: " + t); }
    }

    private static int kind(View v) {
        int id = v.getId(); if (id == View.NO_ID || id >>> 24 == 0) return 0; synchronized (KNOWN) { int was = KNOWN.get(id, -1); if (was >= 0) return was; } int k = 0;
        try { String n = v.getResources().getResourceEntryName(id); k = n.contains("account_disc") || n.contains("account_particle_disc") ? 1 : n.startsWith("og_") || n.contains("account_menu") ? 2 : 0; } catch (Throwable gone) { k = 0; }
        synchronized (KNOWN) { KNOWN.put(id, k); } return k;
    }
    private static boolean account(View v, int[] left) { if (left[0]-- <= 0) return false; if (kind(v) == 2) return true; if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) if (account(g.getChildAt(i), left)) return true; } return false; }
    private static View disc(View v, int[] left) { if (left[0]-- <= 0) return null; if (kind(v) == 1 && v.isClickable()) return v; if (v instanceof ViewGroup) { ViewGroup g = (ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) { View d = disc(g.getChildAt(i), left); if (d != null) return d; } } return null; }
    private static void ask(Context c, String how) {
        long now = SystemClock.uptimeMillis(); if (now - sAsked < 700) return; sAsked = now;
        try {
            Context app = c.getApplicationContext() == null ? c : c.getApplicationContext(); Intent go = app.getPackageManager().getLaunchIntentForPackage(SideFeed.GOOGLE); if (go == null) throw new IllegalStateException("Google's app can't be opened"); go.putExtra(EXTRA, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            FeedLinks.sendAsMe(app, new Intent(FeedLinks.START).setPackage("com.android.systemui").addFlags(Intent.FLAG_RECEIVER_FOREGROUND).putExtra("pkg", SideFeed.GOOGLE).putExtra("web", false).putExtra("pending", PendingIntent.getActivity(app, 7390, go, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_CANCEL_CURRENT)));
        } catch (Throwable t) { Health.problem(ID, WHAT, "The unlock screen doesn't come when you tap your picture in the feed: " + t); }
    }

    private static void open(final Activity a, final int tries) {
        if (tries == 0) { long now = SystemClock.uptimeMillis(); if (now - sOpens < 1500) return; sOpens = now; }
        MAIN.postDelayed(new Runnable() { @Override public void run() { try {
            if (a.isFinishing() || a.isDestroyed()) return; View d = disc(a.getWindow().getDecorView(), new int[]{4000}); if (d != null && d.isShown() && d.isLaidOut() && a.hasWindowFocus()) { d.performClick(); Health.solved(ID, "Account after unlocking"); return; } if (tries < 60) open(a, tries + 1); else Health.problem(ID, "Account after unlocking", "Your Google account doesn't open by itself after unlocking");
        } catch (Throwable t) { Health.problem(ID, "Account after unlocking", String.valueOf(t)); } } }, tries == 0 ? 150 : 80);
    }
}
