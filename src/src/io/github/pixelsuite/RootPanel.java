package io.github.pixelsuite;

import android.animation.ValueAnimator;
import android.app.ActivityManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.SurfaceControl;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Map;

final class RootPanel {
    private RootPanel() {}
    private static final String TITLE = "PixelSuiteRootPanel", HEALTH = "RootPanel", UPDATER = "com.google.android.gms"; private static final int JOIN = 0x50535250; private static final Uri DATA = Uri.parse("content://" + RootKeepProvider.AUTHORITY);

    static void installSystem(ClassLoader cl) {
        int n = Xp.hookAllMethods(Xp.findClass("com.android.server.wm.WindowManagerService", cl), "onTransact", new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) {
            if (!Integer.valueOf(JOIN).equals(p.args[0])) return; p.setResult(true); Parcel reply = (Parcel) p.args[2]; int uid = Binder.getCallingUid(), done = 0;
            try {
                synchronized (Xp.getObjectField(p.thisObject, "mGlobalLock")) {
                    Object window = null; for (Object w : ((Map<?, ?>) Xp.getObjectField(p.thisObject, "mWindowMap")).values()) { WindowManager.LayoutParams a = (WindowManager.LayoutParams) Xp.getObjectField(w, "mAttrs"); if (a != null && TITLE.contentEquals(a.getTitle()) && Integer.valueOf(uid).equals(Xp.callMethod(w, "getOwningUid"))) window = w; }
                    Object page = Xp.callMethod(Xp.getObjectField(p.thisObject, "mRoot"), "getTopResumedActivity"); if (window != null && page != null && UPDATER.equals(Xp.getObjectField(page, "packageName"))) {
                        SurfaceControl mine = (SurfaceControl) Xp.callMethod(window, "getSurfaceControl"), to = (SurfaceControl) Xp.callMethod(page, "getSurfaceControl"); if (mine != null && to != null) { SurfaceControl.Transaction t = new SurfaceControl.Transaction(); t.reparent(mine, to); t.setLayer(mine, 100000); t.apply(); t.close(); done = 1; }
                    }
                }
                Health.solved(HEALTH, "Page");
            } catch (Throwable t) { Health.problem(HEALTH, "Page", "The panel can't follow the update page: " + t); }
            if (reply != null) reply.writeInt(done);
        } }).size();
        if (n == 0) Health.problem(HEALTH, "Page", "Android's window code changed");
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper()); private static Handler sWork; private static volatile Panel sPanel; private static Bundle sLast;
    static void install(ClassLoader cl) {
        if (Xp.hookAllMethods(Xp.findClass("com.android.systemui.shared.system.TaskStackChangeListeners$Impl", cl), "onTaskStackChanged", new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { soon(); } }).isEmpty()) Health.problem(HEALTH, "Apps", "The update page can't be noticed"); else Health.solved(HEALTH, "Apps");
    }
    private static synchronized Handler work() { if (sWork == null) { HandlerThread t = new HandlerThread("PixelSuiteRoot"); t.start(); sWork = new Handler(t.getLooper()); } return sWork; }
    private static void soon() { Handler h = work(); h.removeCallbacks(LOOK); h.postDelayed(LOOK, 40); }
    private static final Runnable LOOK = new Guarded() { @Override void go() {
        final Context c = PixelKit.sContext; if (c == null) return; final boolean want = page(c); final Panel now = sPanel; if (want ? now != null && !now.away : now == null || now.away) return;
        MAIN.post(new Guarded() { @Override void go() { if (want && sPanel == null) { sPanel = new Panel(c); sPanel.open(); } else if (want) sPanel.back(); else if (sPanel != null) sPanel.leave(); } });
    } };
    private static boolean page(Context c) {
        try {
            List<ActivityManager.RunningTaskInfo> t = ((ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE)).getRunningTasks(1); if (t.isEmpty() || t.get(0).topActivity == null) return false; String name = t.get(0).topActivity.getClassName();
            return UPDATER.equals(t.get(0).topActivity.getPackageName()) && name.contains(".update.") && name.contains("SystemUpdate");
        } catch (Throwable x) { return false; }
    }
    private static Bundle ask(String what, String arg) { try { return PixelKit.sContext.getContentResolver().call(DATA, what, arg, null); } catch (Throwable t) { Health.problem(HEALTH, "Pixel Suite", "Pixel Suite didn't answer: " + t); return null; } }

    private static final class Panel extends LinearLayout {
        private final float d; private final boolean night; private final int ink, sub, accent; private final TextView title, line, test; private final Switch keep; private final Arrow arrow; private final Bar thin, bar; private final LinearLayout body; private final TextView[] steps = new TextView[5]; private boolean folded, gone, quiet, asking; private WindowManager wm;
        Panel(Context c) {
            super(c); d = c.getResources().getDisplayMetrics().density; night = (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES; ink = night ? 0xffe5e6ec : 0xff1b1c20; sub = night ? 0xffb5b7c1 : 0xff5b5e68; accent = tone(c, night ? "system_accent1_200" : "system_accent1_600", night ? 0xffadc6ff : 0xff2f5ec4);
            setOrientation(VERTICAL); setClipToPadding(false); setClipChildren(false); setPadding(px(12), px(12), px(12), px(12)); if (sLast != null && sLast.getBoolean("rtl")) setLayoutDirection(LAYOUT_DIRECTION_RTL);
            LinearLayout card = new LinearLayout(c); card.setOrientation(VERTICAL); GradientDrawable g = new GradientDrawable(); g.setColor(night ? 0xff24262d : 0xffffffff); g.setCornerRadius(26 * d); g.setStroke(Math.max(1, px(0.8f)), night ? 0x24ffffff : 0x14000000); card.setBackground(g); card.setElevation(5 * d); addView(card, new LayoutParams(-1, -2));
            LinearLayout head = new LinearLayout(c); head.setGravity(Gravity.CENTER_VERTICAL); head.setPaddingRelative(px(16), px(12), px(8), px(12)); head.setMinimumHeight(px(68)); card.addView(head, new LayoutParams(-1, -2)); head.addView(new Shield(c, accent), new LayoutParams(px(40), px(40)));
            LinearLayout words = new LinearLayout(c); words.setOrientation(VERTICAL); LayoutParams wp = new LayoutParams(0, -2, 1); wp.setMarginStart(px(14)); wp.setMarginEnd(px(10)); head.addView(words, wp); title = text(I18n.t("Keep root through updates"), 16, ink, true); words.addView(title); line = text(I18n.t("Checking\u2026"), 13, sub, false); line.setPadding(0, px(2), 0, 0); words.addView(line);
            keep = new Switch(c); int[][] st = {{android.R.attr.state_checked}, {}}; keep.setThumbTintList(new ColorStateList(st, new int[]{accent, night ? 0xff8d909a : 0xff757883})); keep.setTrackTintList(new ColorStateList(st, new int[]{accent, night ? 0xff43464f : 0xffdfe1e8})); keep.setEnabled(false); keep.setContentDescription(I18n.t("Keep root through updates")); head.addView(keep, new LayoutParams(-2, -2)); arrow = new Arrow(c, sub); arrow.setContentDescription(I18n.t("Show or hide details")); head.addView(arrow, new LayoutParams(px(40), px(44)));
            thin = new Bar(c, sub & 0xffffff | 0x33000000, accent); LayoutParams tp = new LayoutParams(-1, px(3)); tp.setMargins(px(18), 0, px(18), px(12)); card.addView(thin, tp); thin.setVisibility(GONE);
            body = new LinearLayout(c); body.setOrientation(VERTICAL); body.setPadding(px(18), 0, px(18), px(14)); card.addView(body, new LayoutParams(-1, -2)); bar = new Bar(c, sub & 0xffffff | 0x33000000, accent); LayoutParams bp = new LayoutParams(-1, px(6)); bp.bottomMargin = px(8); body.addView(bar, bp);
            for (int i = 0; i < steps.length; i++) { steps[i] = text("", 13.5f, sub, false); steps[i].setPadding(0, px(4), 0, px(4)); body.addView(steps[i]); }
            test = text(I18n.t("Run a test"), 14, accent, true); test.setGravity(Gravity.CENTER); GradientDrawable tg = new GradientDrawable(); tg.setCornerRadius(20 * d); tg.setColor(accent & 0xffffff | 0x24000000); test.setBackground(tg); test.setPadding(px(18), px(10), px(18), px(10)); LayoutParams ep = new LayoutParams(-2, -2); ep.topMargin = px(8); ep.gravity = Gravity.END; body.addView(test, ep);
            folded = android.provider.Settings.Secure.getInt(c.getContentResolver(), "pixelsuite_root_panel_folded", 1) == 1; body.setVisibility(folded ? GONE : VISIBLE); arrow.setRotation(folded ? 0 : 180);
            head.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { fold(!folded); } }); arrow.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { fold(!folded); } });
            test.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { v.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK); run("test", null); } });
            keep.setOnCheckedChangeListener((b, on) -> { if (quiet) return; b.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); keep.setEnabled(false); asking = true; run("set", on ? "1" : "0"); });
            if (sLast != null) show(sLast);
        }
        private int px(float v) { return Math.round(v * d); }
        private static int tone(Context c, String name, int or) { int id = c.getResources().getIdentifier(name, "color", "android"); try { return id == 0 ? or : c.getColor(id); } catch (Throwable t) { return or; } }
        private TextView text(String s, float size, int color, boolean bold) { TextView t = new TextView(getContext()); t.setText(s); t.setTextSize(size); t.setTextColor(color); if (bold) t.setTypeface(I18n.medium()); return t; }
        void open() {
            wm = (WindowManager) getContext().getSystemService(Context.WINDOW_SERVICE); WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, -2, 2038, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED, PixelFormat.TRANSLUCENT);
            Xp.callMethod(p, "setTrustedOverlay"); Xp.callMethod(p, "setFitInsetsTypes", 0); p.gravity = Gravity.BOTTOM; p.y = px(108); PixelCrop.smooth(p); p.setTitle(TITLE); p.packageName = getContext().getPackageName(); p.windowAnimations = 0; Xp.setObjectField(p, "privateFlags", ((Number) Xp.getObjectField(p, "privateFlags")).intValue() | 0x40); wm.addView(this, p); setAlpha(0);
            post(new Guarded() { @Override void go() { join(0); } });
        }

        private boolean joined; volatile boolean away; private final Runnable mClose = new Runnable() { @Override public void run() { close(); } };
        private void again() { if (gone || away) return; boolean ok = joinNow(); if (ok) joined = true; }

        void leave() { if (gone) return; if (!joined) { close(); return; } away = true; removeCallbacks(mClose); postDelayed(mClose, 20000); }
        void back() { if (gone) return; away = false; removeCallbacks(mClose); rejoin(0); work().removeCallbacks(POLL); work().post(POLL); }
        private void rejoin(final int tries) { if (gone || away) return; boolean ok = joinNow(); if (!ok && tries < 12) postDelayed(new Guarded() { @Override void go() { rejoin(tries + 1); } }, 80); else if (!ok) { joined = false; Health.trace(HEALTH, "the panel couldn't join the page again"); } }
        private boolean joinNow() {
            boolean ok = false; Parcel q = Parcel.obtain(), r = Parcel.obtain(); try { IBinder w = (IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "window"); w.transact(JOIN, q, r, 0); ok = r.readInt() == 1; } catch (Throwable t) { Health.problem(HEALTH, "Page", String.valueOf(t)); } finally { q.recycle(); r.recycle(); }
            return ok;
        }
        private void join(final int tries) {
            if (gone) return; boolean ok = joinNow(); joined = ok;
            if (!ok && tries < 12) { postDelayed(new Guarded() { @Override void go() { join(tries + 1); } }, 80); return; } bloom(this, 0.5f); work().post(POLL); Health.solved(HEALTH, "Shown");
        }
        private void bloom(final View v, final float from) { v.setScaleX(0.3f); v.setScaleY(0.2f); v.setAlpha(0); v.setPivotX(v.getWidth() / 2f); v.setPivotY(v.getHeight() * from); v.animate().cancel(); v.animate().scaleX(1).scaleY(1).alpha(1).setDuration(460).setInterpolator(new OvershootInterpolator(1.35f)).withEndAction(null).start(); }
        void close() { if (gone) return; gone = true; removeCallbacks(mClose); if (sPanel == this) sPanel = null; work().removeCallbacks(POLL); try { wm.removeViewImmediate(this); } catch (Throwable t) { Health.caught(t); } }
        private void fold(final boolean to) {
            if (to == folded) return; folded = to; performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); arrow.animate().rotation(to ? 0 : 180).setDuration(to ? 200 : 420).setInterpolator(new OvershootInterpolator(to ? 0 : 1.35f)).start(); work().post(new Guarded() { @Override void go() { android.provider.Settings.Secure.putInt(getContext().getContentResolver(), "pixelsuite_root_panel_folded", to ? 1 : 0); } });
            body.measure(MeasureSpec.makeMeasureSpec(getWidth() - px(24), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)); final int full = body.getMeasuredHeight(), from = body.getVisibility() == VISIBLE ? body.getHeight() : 0, end = to ? 0 : full; body.setVisibility(VISIBLE); body.setPivotX(getWidth() / 2f); body.setPivotY(0); ValueAnimator a = ValueAnimator.ofFloat(0, 1); a.setDuration(to ? 220 : 420); a.setInterpolator(new PathInterpolator(0.2f, 0.9f, 0.2f, 1f));
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(ValueAnimator v) { float k = (Float) v.getAnimatedValue(), shown = to ? 1 - k : k; body.getLayoutParams().height = Math.round(from + (end - from) * k); body.setAlpha(Math.max(0, shown * 1.5f - 0.5f)); body.setScaleX(0.9f + 0.1f * shown); body.setScaleY(0.86f + 0.14f * shown); body.requestLayout(); } });
            a.addListener(new android.animation.AnimatorListenerAdapter() { @Override public void onAnimationEnd(android.animation.Animator v) { body.getLayoutParams().height = -2; if (folded) body.setVisibility(GONE); body.requestLayout(); if (sLast != null) show(sLast); post(new Guarded() { @Override void go() { again(); } }); postDelayed(new Guarded() { @Override void go() { again(); } }, 200); } }); a.start(); postDelayed(new Guarded() { @Override void go() { again(); } }, 60); thin.setVisibility(GONE);
        }
        private void run(final String what, final String arg) { work().post(new Guarded() { @Override void go() { final Bundle b = ask(what, arg); MAIN.post(new Guarded() { @Override void go() { asking = false; if (gone) return; if (b == null) { keep.setEnabled(true); return; } String bad = b.getString("problem"); if (bad != null) Toast.makeText(getContext(), bad, Toast.LENGTH_LONG).show(); sLast = b; show(b); } }); } }); }
        void show(Bundle b) {
            title.setText(b.getString("title")); if (b.getString("test") != null) test.setText(b.getString("test")); int way = b.getBoolean("rtl") ? LAYOUT_DIRECTION_RTL : LAYOUT_DIRECTION_LTR; if (getLayoutDirection() != way) setLayoutDirection(way); line.setText(b.getString("line")); int tone = b.getInt("tone"), row = b.getInt("row"); line.setTextColor(tone == 3 ? 0xffe5484d : tone == 2 ? 0xff2db55d : tone == 1 ? accent : sub);
            quiet = true; if (!asking) { keep.setChecked(b.getBoolean("on")); keep.setEnabled(b.getBoolean("can")); } quiet = false; boolean live = row >= 0 && row < 5; thin.setVisibility(folded && live ? VISIBLE : GONE); thin.to(b.getFloat("done")); bar.to(b.getFloat("done")); String[] names = b.getStringArray("steps");
            for (int i = 0; i < steps.length && names != null && i < names.length; i++) { steps[i].setText((row > i ? "\u2713  " : row == i ? "\u2022  " : "\u25e6  ") + names[i]); steps[i].setTextColor(row > i ? 0xff2db55d : row == i ? accent : sub); } test.setVisibility(b.getBoolean("on") && !b.getBoolean("busy") ? VISIBLE : GONE);
        }
    }
    private static final Runnable POLL = new Guarded() { @Override void go() {
        final Panel p = sPanel; if (p == null || p.away) return; final Bundle b = ask("state", null); if (b != null) MAIN.post(new Guarded() { @Override void go() { if (sPanel == p && !p.asking) { sLast = b; p.show(b); } } });
        work().removeCallbacks(this); if (page(PixelKit.sContext)) work().postDelayed(this, b != null && b.getBoolean("busy") ? 1000 : 4000); else soon();
    } };

    private static final class Bar extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final int back, front; private float at, to; private ValueAnimator move; Bar(Context c, int back, int front) { super(c); this.back = back; this.front = front; }
        void to(float next) { if (next == to) return; to = next; if (move != null) move.cancel(); move = ValueAnimator.ofFloat(at, next); move.setDuration(520); move.setInterpolator(new PathInterpolator(0.2f, 0.9f, 0.2f, 1f)); move.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(ValueAnimator a) { at = (Float) a.getAnimatedValue(); invalidate(); } }); move.start(); }
        @Override protected void onDraw(Canvas c) { float h = getHeight(), w = getWidth(); if (getLayoutDirection() == LAYOUT_DIRECTION_RTL) c.scale(-1, 1, w / 2, 0); p.setColor(back); c.drawRoundRect(0, 0, w, h, h / 2, h / 2, p); if (at > 0.005f) { p.setColor(front); c.drawRoundRect(0, 0, Math.max(h, w * at), h, h / 2, h / 2, p); } }
    }
    private static final class Arrow extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final Path path = new Path(); Arrow(Context c, int color) { super(c); p.setColor(color); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.2f * c.getResources().getDisplayMetrics().density); p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); }
        @Override protected void onDraw(Canvas c) { float x = getWidth() / 2f, y = getHeight() / 2f, k = 5 * getResources().getDisplayMetrics().density; path.rewind(); path.moveTo(x - k, y - k / 2); path.lineTo(x, y + k / 2); path.lineTo(x + k, y - k / 2); c.drawPath(path, p); }
    }
    private static final class Shield extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG); private final Path path = new Path(); private final int color; Shield(Context c, int color) { super(c); this.color = color; p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); }
        @Override protected void onDraw(Canvas c) { float w = getWidth(), k = w / 40; p.setStyle(Paint.Style.FILL); p.setColor(color & 0xffffff | 0x2b000000); c.drawCircle(w / 2, w / 2, w / 2, p); p.setColor(color); path.rewind(); path.moveTo(20 * k, 9 * k); path.lineTo(29 * k, 12.5f * k); path.lineTo(29 * k, 19 * k); path.cubicTo(29 * k, 25 * k, 25 * k, 29 * k, 20 * k, 31 * k); path.cubicTo(15 * k, 29 * k, 11 * k, 25 * k, 11 * k, 19 * k); path.lineTo(11 * k, 12.5f * k); path.close(); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(2.2f * k); c.drawPath(path, p); path.rewind(); path.moveTo(15.8f * k, 20 * k); path.lineTo(19 * k, 23 * k); path.lineTo(24.4f * k, 16.8f * k); c.drawPath(path, p); }
    }
}
