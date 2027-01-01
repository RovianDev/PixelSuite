package io.github.pixelsuite;

import android.animation.ValueAnimator;
import android.app.Notification;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Icon;
import android.hardware.camera2.CameraManager;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSession;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.os.BatteryManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;
import android.view.DisplayCutout;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class PixelIsland {
    private PixelIsland() {}

    static final String ISLAND = PixelKit.PREFIX + "island", WHERE = PixelKit.HEALTH + "island";
    private static final String BAR = "com.android.systemui.statusbar.phone.PhoneStatusBarView", LISTENER = "com.android.systemui.statusbar.NotificationListener";
    private static final int LIGHT = 1, MUSIC = 2, TIMER = 3, CALL = 4, POWER = 5;
    private static final int GREEN = 0xff34c759, ORANGE = 0xffff9f0a, YELLOW = 0xffffd60a, WHITE = 0xffffffff;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static boolean sOn, sScreen = true;
    private static Pill sPill;
    private static Card sCard;
    private static String sTorch;
    private static Item sMusic, sPower;
    private static final LinkedHashMap<String, Item> sLive = new LinkedHashMap<String, Item>();

    static final class Item {
        final int kind; final String key;
        String app, title = "", text = ""; int color = WHITE, level; long zero; boolean wall, down, video; long paused = -1; Bitmap art; MediaController media; Notification note;
        Item(int kind, String key) { this.kind = kind; this.key = key; }
        boolean playing() { PlaybackState s = media == null ? null : media.getPlaybackState(); return s != null && s.getState() == PlaybackState.STATE_PLAYING; }
        String time() {
            long now = wall ? System.currentTimeMillis() : SystemClock.elapsedRealtime(), ms = paused >= 0 ? paused : down ? zero - now + 999 : now - zero, s = Math.max(0, ms / 1000);
            return s >= 3600 ? String.format(java.util.Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60);
        }
        String label() { return kind == POWER ? level + "%" : kind == LIGHT ? I18n.t("On") : kind == MUSIC ? null : time(); }
    }

    static void install(PixelKit.Kit k) throws Throwable {
        k.after(BAR, "onAttachedToWindow", 0, new PixelKit.Call() { @Override public void run(Xp.Param p) { final ViewGroup bar = (ViewGroup) p.thisObject; MAIN.post(new Guarded() { @Override void go() { place(bar); } }); } });
        k.before(BAR, "dispatchTouchEvent", 1, new PixelKit.Call() { @Override public void run(Xp.Param p) { TAP.touch((View) p.thisObject, (MotionEvent) p.args[0]); } });
        k.after(LISTENER, "onNotificationPosted", 2, new PixelKit.Call() { @Override public void run(Xp.Param p) { posted((StatusBarNotification) p.args[0]); } });
        k.after(LISTENER, "onNotificationRemoved", 3, new PixelKit.Call() { @Override public void run(Xp.Param p) { final String key = p.args[0] == null ? null : ((StatusBarNotification) p.args[0]).getKey(); MAIN.post(new Guarded() { @Override void go() { if (sLive.remove(key) != null) pick(); } }); } });
        k.after(LISTENER, "onListenerConnected", 0, new PixelKit.Call() { @Override public void run(final Xp.Param p) { final Object listener = p.thisObject; Bg.handler().post(new Guarded() { @Override void go() { StatusBarNotification[] all = (StatusBarNotification[]) Xp.callMethod(listener, "getActiveNotifications"); if (all != null) for (StatusBarNotification n : all) posted(n); } }); } });
        if (k.place) MAIN.post(CHANGED);
    }

    static final Runnable CHANGED = new Guarded() { @Override void go() {
        boolean want = PixelKit.value(ISLAND) != 0; if (want == sOn) return; sOn = want; Context c = PixelKit.sContext;
        CameraManager camera = (CameraManager) c.getSystemService(Context.CAMERA_SERVICE); MediaSessionManager media = (MediaSessionManager) c.getSystemService(Context.MEDIA_SESSION_SERVICE);
        if (want) {
            sScreen = ((PowerManager) c.getSystemService(Context.POWER_SERVICE)).isInteractive();
            IntentFilter f = new IntentFilter(Intent.ACTION_POWER_CONNECTED); f.addAction(Intent.ACTION_POWER_DISCONNECTED); f.addAction(Intent.ACTION_SCREEN_ON); f.addAction(Intent.ACTION_SCREEN_OFF); c.registerReceiver(EVENTS, f);
            camera.registerTorchCallback(TORCH, MAIN); media.addOnActiveSessionsChangedListener(SESSIONS, null, MAIN); SESSIONS.onActiveSessionsChanged(media.getActiveSessions(null));
            for (View root : PixelBar.roots()) for (View bar : PixelBar.find(root, BAR, new ArrayList<View>())) place((ViewGroup) bar);
        } else {
            c.unregisterReceiver(EVENTS); camera.unregisterTorchCallback(TORCH); media.removeOnActiveSessionsChangedListener(SESSIONS); for (Map.Entry<MediaSession.Token, Watch> e : sWatched.entrySet()) e.getValue().from.unregisterCallback(e.getValue()); sWatched.clear();
            sLive.clear(); sMusic = sPower = null; sTorch = null; if (sCard != null) sCard.close(); if (sPill != null) { ViewGroup up = (ViewGroup) sPill.getParent(); if (up != null) up.removeView(sPill); sPill = null; }
        }
    } };

    private static void place(ViewGroup bar) {
        if (!sOn || bar.getDisplay() == null || bar.getDisplay().getDisplayId() != 0) return;
        if (sPill != null) { ViewGroup up = (ViewGroup) sPill.getParent(); if (up == bar) return; if (up != null) up.removeView(sPill); }
        sPill = new Pill(bar.getContext()); bar.addView(sPill, new FrameLayout.LayoutParams(-1, -1)); pick(); Health.solved(WHERE, "Island");
    }

    private static final BroadcastReceiver EVENTS = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) {
        try {
            String what = i.getAction();
            if (Intent.ACTION_SCREEN_OFF.equals(what)) { sScreen = false; if (sCard != null) sCard.close(); }
            else if (Intent.ACTION_SCREEN_ON.equals(what)) { sScreen = true; if (sPill != null) sPill.tick.run(); }
            else if (Intent.ACTION_POWER_DISCONNECTED.equals(what)) { sPower = null; pick(); }
            else { Intent b = c.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED)); Item p = new Item(POWER, "power"); p.color = GREEN; p.level = b == null ? 0 : 100 * b.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) / Math.max(1, b.getIntExtra(BatteryManager.EXTRA_SCALE, 100)); sPower = p; pick(); MAIN.removeCallbacks(POWER_SEEN); MAIN.postDelayed(POWER_SEEN, 4000); }
        } catch (Throwable t) { Health.problem(WHERE, "Events", String.valueOf(t)); }
    } };
    private static final Runnable POWER_SEEN = new Guarded() { @Override void go() { sPower = null; pick(); } };

    private static final CameraManager.TorchCallback TORCH = new CameraManager.TorchCallback() {
        @Override public void onTorchModeChanged(String id, boolean on) { if (on) sTorch = id; else if (id.equals(sTorch)) sTorch = null; else return; pick(); }
        @Override public void onTorchModeUnavailable(String id) { if (id.equals(sTorch)) { sTorch = null; pick(); } }
    };

    private static final LinkedHashMap<MediaSession.Token, Watch> sWatched = new LinkedHashMap<MediaSession.Token, Watch>();
    private static final class Watch extends MediaController.Callback {
        final MediaController from; Watch(MediaController c) { from = c; }
        @Override public void onPlaybackStateChanged(PlaybackState s) { again(); }
        @Override public void onMetadataChanged(MediaMetadata m) { again(); }
        private void again() { MAIN.removeCallbacks(MUSIC_NOW); MAIN.postDelayed(MUSIC_NOW, 120); }
    }
    private static final MediaSessionManager.OnActiveSessionsChangedListener SESSIONS = new MediaSessionManager.OnActiveSessionsChangedListener() { @Override public void onActiveSessionsChanged(List<MediaController> now) {
        if (!sOn) return; ArrayList<MediaSession.Token> stay = new ArrayList<MediaSession.Token>();
        if (now != null) for (MediaController c : now) { stay.add(c.getSessionToken()); if (sWatched.containsKey(c.getSessionToken())) continue; Watch w = new Watch(c); c.registerCallback(w, MAIN); sWatched.put(c.getSessionToken(), w); }
        for (MediaSession.Token t : new ArrayList<MediaSession.Token>(sWatched.keySet())) if (!stay.contains(t)) { Watch w = sWatched.remove(t); w.from.unregisterCallback(w); }
        MUSIC_NOW.run();
    } };
    private static final Runnable MUSIC_NOW = new Guarded() { @Override void go() {
        MediaController c = null; for (Watch w : sWatched.values()) { PlaybackState s = w.from.getPlaybackState(); if (s != null && s.getState() == PlaybackState.STATE_PLAYING) { c = w.from; break; } }
        MAIN.removeCallbacks(MUSIC_OVER);
        if (c == null) { if (sMusic != null) { if (sWatched.containsKey(sMusic.media.getSessionToken())) MAIN.postDelayed(MUSIC_OVER, 10000); else sMusic = null; pick(); } return; }
        final MediaMetadata m = c.getMetadata(); if (m == null) return; final Item i = new Item(MUSIC, "music" + c.getSessionToken().hashCode()); i.media = c; i.app = c.getPackageName(); MediaController.PlaybackInfo how = c.getPlaybackInfo(); i.video = how != null && how.getAudioAttributes() != null && how.getAudioAttributes().getContentType() == android.media.AudioAttributes.CONTENT_TYPE_MOVIE;
        CharSequence title = m.getText(MediaMetadata.METADATA_KEY_TITLE), who = m.getText(MediaMetadata.METADATA_KEY_ARTIST); if (title == null) title = m.getText(MediaMetadata.METADATA_KEY_DISPLAY_TITLE); if (who == null) who = m.getText(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE); i.title = title == null ? "" : title.toString(); i.text = who == null ? "" : who.toString();
        if (sMusic != null && sMusic.key.equals(i.key)) { i.art = sMusic.art; i.color = sMusic.color; } sMusic = i; pick();
        Bg.handler().post(new Guarded() { @Override void go() {
            Bitmap b = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART); if (b == null) b = m.getBitmap(MediaMetadata.METADATA_KEY_ART); if (b == null) b = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
            final Bitmap art = b == null ? icon(i.app) : square(b); final int color = PixelExtra.colorOf(art); MAIN.post(new Guarded() { @Override void go() { i.art = art; i.color = color; if (sMusic == i) pick(); } });
        } });
    } };
    private static final Runnable MUSIC_OVER = new Guarded() { @Override void go() { sMusic = null; pick(); } };

    private static void posted(final StatusBarNotification n) { if (n != null) Bg.handler().post(new Guarded() { @Override void go() throws Throwable { final Item i = read(n); MAIN.post(new Guarded() { @Override void go() { boolean had = sLive.remove(n.getKey()) != null; if (i != null && sOn) sLive.put(n.getKey(), i); if (had || i != null) pick(); } }); } }); }
    private static Item read(StatusBarNotification s) throws Throwable {
        Notification n = s.getNotification(); Bundle x = n.extras; if (x == null || !s.isOngoing() || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return null;
        boolean call = Notification.CATEGORY_CALL.equals(n.category); if (!call && !clock(s.getPackageName())) return null; Item i = new Item(call ? CALL : TIMER, s.getKey());
        if (x.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)) { i.wall = true; i.zero = n.when; i.down = x.getBoolean("android.chronometerCountDown"); }
        else if (!metric(n, i)) return null;
        CharSequence title = x.getCharSequence(Notification.EXTRA_TITLE), text = x.getCharSequence(Notification.EXTRA_TEXT); Object person = x.get("android.callPerson"); if (person != null) { CharSequence name = (CharSequence) Xp.callMethod(person, "getName"); if (name != null) title = name; }
        i.title = title == null ? "" : title.toString(); i.text = text == null ? "" : text.toString(); i.app = s.getPackageName(); i.note = n; i.color = call ? GREEN : ORANGE; Icon large = n.getLargeIcon(); Drawable d = large == null ? null : large.loadDrawable(PixelKit.sContext); i.art = d == null ? icon(i.app) : draw(d, 160); return i;
    }

    private static final java.util.HashSet<String> sClocks = new java.util.HashSet<String>(); private static long sClocksAt = -1;
    private static synchronized boolean clock(String app) {
        long now = SystemClock.elapsedRealtime(); if (sClocksAt < 0 || now - sClocksAt > 600000) {
            sClocksAt = now; sClocks.clear(); android.content.pm.PackageManager all = PixelKit.sContext.getPackageManager();
            for (String known : new String[]{"com.google.android.deskclock", "com.android.deskclock"}) try { all.getPackageInfo(known, 0); sClocks.add(known); } catch (android.content.pm.PackageManager.NameNotFoundException none) { continue; }
            for (String what : new String[]{"android.intent.action.SHOW_TIMERS", "android.intent.action.SHOW_ALARMS"}) { android.content.pm.ResolveInfo one = all.resolveActivity(new Intent(what), 0); if (one != null && one.activityInfo != null && !"android".equals(one.activityInfo.packageName)) sClocks.add(one.activityInfo.packageName); }
            if (sClocks.isEmpty()) Health.problem(WHERE, "Clock app", "Your Clock app wasn't found, so timers don't show around the camera"); else Health.solved(WHERE, "Clock app");
        }
        return sClocks.contains(app);
    }
    private static boolean metric(Notification n, Item i) {
        try {
            Class<?> style = (Class<?>) Xp.callMethod(n, "getNotificationStyle"); if (style == null || !style.getSimpleName().equals("MetricStyle")) return false;
            Object made = Xp.callMethod(Notification.Builder.recoverBuilder(PixelKit.sContext, n), "getStyle");
            for (Object m : (List<?>) Xp.callMethod(made, "getMetrics")) {
                Object v = Xp.callMethod(m, "getValue"); if (v == null || !v.getClass().getSimpleName().equals("TimeDifference")) continue; i.down = (Boolean) Xp.callMethod(v, "isTimer"); Object rest = Xp.callMethod(v, "getPausedDuration"), since = Xp.callMethod(v, "getZeroElapsedRealtime"), at = Xp.callMethod(v, "getZeroTime");
                if (rest != null) i.paused = Math.abs((Long) Xp.callMethod(rest, "toMillis")); else if (since != null) i.zero = (Long) since; else if (at != null) { i.wall = true; i.zero = (Long) Xp.callMethod(at, "toEpochMilli"); } else continue;
                return true;
            }
        } catch (Throwable t) { Health.caught(t); }
        return false;
    }

    private static Item torch() { Item i = new Item(LIGHT, "torch"); i.color = YELLOW; return i; }

    static final String[] PARTS = {"light", "music", "timers", "calls", "power"};
    private static boolean wanted(int kind) { return PixelKit.value(ISLAND + "_" + PARTS[kind - 1]) != 0; }
    static final Runnable PICK = new Guarded() { @Override void go() { if (sOn) pick(); } };
    private static void pick() {
        Item best = wanted(POWER) ? sPower : null; if (best == null) for (Item i : sLive.values()) if (wanted(i.kind) && (best == null || i.kind >= best.kind)) best = i; if (best == null && wanted(MUSIC)) best = sMusic; if (best == null && sTorch != null && wanted(LIGHT)) best = torch();
        if (best != null && best.kind == TIMER) { if (clock(best.app)) Health.solved(WHERE, "Timers"); else Health.problem(WHERE, "Timers", "Something that isn't a timer shows as one: " + best.app); }
        if (sPill != null) sPill.show(best); if (sCard != null) sCard.refresh(best);
    }

    private static Bitmap icon(String app) { try { return draw(PixelKit.sContext.getPackageManager().getApplicationIcon(app), 160); } catch (Throwable t) { return null; } }
    private static Bitmap draw(Drawable d, int size) { Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888); d.setBounds(0, 0, size, size); d.draw(new Canvas(b)); return b; }
    private static Bitmap square(Bitmap b) {
        if (b.getConfig() == Bitmap.Config.HARDWARE) b = b.copy(Bitmap.Config.ARGB_8888, false); int side = Math.min(b.getWidth(), b.getHeight()); Bitmap out = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888);
        int l = (b.getWidth() - side) / 2, t = (b.getHeight() - side) / 2; new Canvas(out).drawBitmap(b, new Rect(l, t, l + side, t + side), new Rect(0, 0, 200, 200), new Paint(Paint.FILTER_BITMAP_FLAG)); return out;
    }
    private static final String BOLT = "M11,21h-1l1,-7H7.5c-0.88,0 -0.33,-0.75 -0.31,-0.78C8.48,10.94 10.42,7.54 13.01,3h1l-1,7h3.51c0.4,0 0.62,0.19 0.4,0.66C12.97,17.55 11,21 11,21z",
            PHONE = "M6.62,10.79c1.44,2.83 3.76,5.14 6.59,6.59l2.2,-2.2c0.27,-0.27 0.67,-0.36 1.02,-0.24c1.12,0.37 2.33,0.57 3.57,0.57c0.55,0 1,0.45 1,1V20c0,0.55 -0.45,1 -1,1c-9.39,0 -17,-7.61 -17,-17c0,-0.55 0.45,-1 1,-1h3.5c0.55,0 1,0.45 1,1c0,1.25 0.2,2.45 0.57,3.57c0.11,0.35 0.03,0.74 -0.25,1.02L6.62,10.79z",
            CLOCK = "M15,1H9v2h6V1zM11,14h2V8h-2v6zM19.03,7.39l1.42,-1.42c-0.43,-0.51 -0.9,-0.99 -1.41,-1.41l-1.42,1.42C16.07,4.74 14.12,4 12,4c-4.97,0 -9,4.03 -9,9s4.02,9 9,9s9,-4.03 9,-9C21,10.88 20.26,8.93 19.03,7.39zM12,20c-3.87,0 -7,-3.13 -7,-7s3.13,-7 7,-7s7,3.13 7,7S15.87,20 12,20z",
            TORCH_ICON = "M18,2H6v3h12V2zM6,7v1l2,3v11h8V11l2,-3V7H6zM12,15.5c-0.83,0 -1.5,-0.67 -1.5,-1.5s0.67,-1.5 1.5,-1.5s1.5,0.67 1.5,1.5S12.83,15.5 12,15.5z",
            PLAY = "M8,5v14l11,-7z", PAUSE = "M6,19h4V5H6v14zM14,5v14h4V5h-4z", NEXT = "M6,18l8.5,-6L6,6v12zM16,6v12h2V6h-2z", BEFORE = "M6,6h2v12H6zM9.5,12l8.5,6V6z";
    private static final Map<String, Path> sPaths = new java.util.HashMap<String, Path>();
    private static Path path(String data) { Path p = sPaths.get(data); if (p == null) try { p = (Path) Class.forName("android.util.PathParser").getMethod("createPathFromPathData", String.class).invoke(null, data); p.setFillType(Path.FillType.EVEN_ODD); sPaths.put(data, p); } catch (Throwable t) { Health.problem(WHERE, "Icons", String.valueOf(t)); p = new Path(); } return p; }
    static void bolt(Canvas c, float x, float y, float size, Paint paint) { icon(c, BOLT, x, y, size, paint); }
    private static String glyph(int kind) { return kind == POWER ? BOLT : kind == CALL ? PHONE : kind == TIMER ? CLOCK : TORCH_ICON; }
    private static void icon(Canvas c, String data, float cx, float cy, float size, Paint paint) { c.save(); c.translate(cx - size / 2, cy - size / 2); c.scale(size / 24, size / 24); c.drawPath(path(data), paint); c.restore(); }

    private static final class Pill extends View {
        private final Paint black = new Paint(Paint.ANTI_ALIAS_FLAG), ink = new Paint(Paint.ANTI_ALIAS_FLAG), words = new Paint(Paint.ANTI_ALIAS_FLAG), art = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF spot = new RectF(), one = new RectF(); private final int[] at = new int[2]; private final float d; private Item item; private float open, side, mix = 1; private float cx, cy, r; private ValueAnimator run; private Bitmap shown; private final Matrix fit = new Matrix();
        Pill(Context c) { super(c); d = c.getResources().getDisplayMetrics().density; black.setColor(0xff000000); words.setTypeface(I18n.medium()); words.setTextAlign(Paint.Align.CENTER); words.setFontFeatureSettings("tnum"); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); }
        final Runnable tick = new Guarded() { @Override void go() { MAIN.removeCallbacks(tick); if (item == null || !sScreen || !isAttachedToWindow() || !isShown()) return; invalidate(); if (item.kind == MUSIC) { if (item.playing()) MAIN.postDelayed(tick, item.video ? 400 : 66); } else if (item.kind == TIMER || item.kind == CALL) MAIN.postDelayed(tick, 500); } };
        private float room(Item i) { if (i == null) return side; words.setTextSize(13.5f * d); String s = i.label(); return s == null ? 28 * d : Math.max(30 * d, words.measureText(s) + 13 * d); }
        void show(final Item next) {
            boolean same = next != null && item != null && next.key.equals(item.key); final float from = open, to = next == null ? 0 : 1, was = open == 0 ? room(next) : side, want = room(next); if (same) { item = next; if (Math.abs(want - side) < 1 && to == open) { invalidate(); tick.run(); return; } } else if (next == null && item == null) return;
            if (run != null) run.cancel(); if (next != null) item = next; final boolean swap = !same && next != null && from > 0; run = ValueAnimator.ofFloat(0, 1); run.setDuration(next == null ? 260 : 460); run.setInterpolator(null); final boolean[] stopped = {false};
            run.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(ValueAnimator a) { float x = a.getAnimatedFraction(), b = next == null ? 1 - (1 - x) * (1 - x) : PixelExtra.BLOOM.getInterpolation(x); open = from + (to - from) * b; side = was + (want - was) * b; mix = swap ? Math.min(1, x * 2) : 1; invalidate(); } });
            run.addListener(new android.animation.AnimatorListenerAdapter() { @Override public void onAnimationCancel(android.animation.Animator a) { stopped[0] = true; } @Override public void onAnimationEnd(android.animation.Animator a) { if (stopped[0]) return; open = to; side = want; mix = 1; if (next == null) item = null; invalidate(); tick.run(); } }); run.start();
        }
        private DisplayCutout known; private int seen, tall;
        private void find() {
            int wide = getRootView().getWidth(); WindowInsets in = getRootWindowInsets(); DisplayCutout cut = in == null ? null : in.getDisplayCutout(); if (wide == seen && getHeight() == tall && (cut == null ? known == null : cut.equals(known))) return; seen = wide; tall = getHeight(); known = cut; cx = wide / 2f; cy = getHeight() / 2f; r = Math.min(16 * d, cy); if (cut == null) return;
            for (Rect hole : cut.getBoundingRects()) if (hole.top < 60 * d && hole.width() < wide / 3 && Math.abs(hole.centerX() - wide / 2) < wide / 6) { cx = hole.exactCenterX(); r = Math.max(13 * d, Math.min(hole.width(), hole.height()) / 2f * 0.94f); }
            try { Path hole = (Path) DisplayCutout.class.getMethod("getCutoutPath").invoke(cut); if (hole == null) return; RectF b = new RectF(); hole.computeBounds(b, true); if (b.width() > 0 && b.width() < wide / 3f && Math.abs(b.width() - b.height()) < b.width() * 0.3f && Math.abs(b.centerX() - cx) < 4 * d) cy = b.centerY(); } catch (Throwable t) { Health.caught(t); }
        }
        boolean hit(float x, float y) { return item != null && open > 0.9f && x > spot.left - 6 * d && x < spot.right + 6 * d && y < spot.bottom + 12 * d; }
        RectF where() { return new RectF(spot); }
        @Override protected void onDraw(Canvas c) {
            Item i = item; if (i == null || open <= 0) return; find(); getLocationInWindow(at); float grow = side * Math.max(0, open); spot.set(cx - r - grow, cy - r, cx + r + grow, cy + r); c.save(); c.translate(-at[0], -at[1]); c.drawRoundRect(spot, r, r, black);
            int alpha = Math.round(255 * Math.max(0, Math.min(1, (open - 0.45f) / 0.45f)) * mix); if (alpha > 0) {
                boolean rtl = I18n.rtl(); float size = r * 1.24f, lead = rtl ? spot.right - r : spot.left + r, tail = rtl ? (spot.left + cx - r) / 2 + 2 * d : (spot.right + cx + r) / 2 - 2 * d;
                if (i.kind == MUSIC) { cover(c, i, lead, size, alpha); bars(c, i, tail, alpha); }
                else { ink.setColor(i.color); ink.setAlpha(alpha); icon(c, glyph(i.kind), lead, cy, size, ink); words.setColor(i.color); words.setAlpha(alpha); words.setTextSize(13.5f * d); c.drawText(i.label(), tail, cy - (words.ascent() + words.descent()) / 2, words); }
            } c.restore();
        }
        private void cover(Canvas c, Item i, float x, float size, int alpha) {
            if (i.art == null) { ink.setColor(0xff3a3b40); ink.setAlpha(alpha); c.drawCircle(x, cy, size / 2, ink); return; }
            if (shown != i.art) { shown = i.art; art.setShader(new BitmapShader(shown, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)); } float k = size / shown.getWidth(); fit.setScale(k, k); fit.postTranslate(x - size / 2, cy - size / 2); art.getShader().setLocalMatrix(fit); art.setAlpha(alpha); one.set(x - size / 2, cy - size / 2, x + size / 2, cy + size / 2); c.drawRoundRect(one, size * 0.3f, size * 0.3f, art);
        }
        private void bars(Canvas c, Item i, float x, int alpha) {
            ink.setColor(i.color); ink.setAlpha(alpha); boolean on = i.playing(); double t = SystemClock.uptimeMillis() / 1000.0; float w = 2.6f * d, gap = 2.2f * d, all = 4 * w + 3 * gap;
            for (int n = 0; n < 4; n++) { float h = on ? (float) (0.24 + 0.76 * Math.abs(Math.sin(t * (3.1 + n * 0.83) + n * 1.7) * Math.cos(t * (1.3 + n * 0.41) + n))) : 0.2f; float tall = Math.max(w, h * r * 1.05f), l = x - all / 2 + n * (w + gap); one.set(l, cy - tall / 2, l + w, cy + tall / 2); c.drawRoundRect(one, w / 2, w / 2, ink); }
        }
    }

    private static final Tap TAP = new Tap();
    private static final class Tap {
        private boolean in; private float x, y;
        void touch(View v, MotionEvent e) {
            int what = e.getActionMasked(); Pill p = sPill; if (what == MotionEvent.ACTION_DOWN) { x = e.getRawX(); y = e.getRawY(); in = p != null && p.getParent() == v && p.hit(e.getX(), e.getY()); return; } if (!in) return; int slop = ViewConfiguration.get(v.getContext()).getScaledTouchSlop();
            if (what == MotionEvent.ACTION_CANCEL || what == MotionEvent.ACTION_POINTER_DOWN || Math.abs(e.getRawX() - x) > slop || Math.abs(e.getRawY() - y) > slop) in = false; else if (what == MotionEvent.ACTION_UP) { in = false; if (e.getEventTime() - e.getDownTime() < 450) MAIN.post(OPEN); }
        }
    }
    static final Runnable OPEN = new Guarded() { @Override void go() throws Throwable { if (sCard != null || sPill == null || sPill.item == null || sPill.item.kind == POWER) return; new Card(PixelKit.sContext, sPill.item, sPill.where()).open(); } };

    private static final class Card extends FrameLayout {
        private final WindowManager wm; private final float d; private final LinearLayout box; private final RectF from; private Item item; private float grown; private boolean closing; private final Outline shape = new Outline(); private Art art; private TextView title, text; private Glyph play; private Line line; private final LinearLayout keys;
        Card(Context c, Item item, RectF from) {
            super(c); this.item = item; this.from = from; wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE); d = c.getResources().getDisplayMetrics().density; setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { close(); } });
            box = new LinearLayout(c); box.setOrientation(LinearLayout.VERTICAL); box.setClickable(true); box.setBackgroundColor(0xff000000); box.setPadding(px(20), Math.round(from.height()) + px(12), px(20), px(18)); if (I18n.rtl()) box.setLayoutDirection(LAYOUT_DIRECTION_RTL);
            box.setClipToOutline(true); box.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { float k = grown, l = Card.this.from.left - v.getLeft(), rr = Card.this.from.right - v.getLeft(), h = Card.this.from.height(); o.setRoundRect(Math.round(l * (1 - k)), 0, Math.round(rr + (v.getWidth() - rr) * k), Math.max(1, Math.round(h + (v.getHeight() - h) * k)), h / 2 + (34 * d - h / 2) * Math.min(1, k)); } });
            LinearLayout top = new LinearLayout(c); top.setGravity(Gravity.CENTER_VERTICAL); top.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { visit(); } }); art = new Art(c); top.addView(art, new LinearLayout.LayoutParams(px(56), px(56)));
            LinearLayout names = new LinearLayout(c); names.setOrientation(LinearLayout.VERTICAL); LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(0, -2, 1); at.setMarginStart(px(14)); top.addView(names, at); title = words(16.5f, WHITE, true); text = words(14, 0xb3ffffff, false); names.addView(title); names.addView(text); box.addView(top);
            keys = new LinearLayout(c); keys.setGravity(Gravity.CENTER); if (item.kind == MUSIC) { line = new Line(c); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, px(5)); l.topMargin = px(16); box.addView(line, l); }
            LinearLayout.LayoutParams k = new LinearLayout.LayoutParams(-1, -2); k.topMargin = px(item.kind == MUSIC ? 8 : 14); box.addView(keys, k); buttons();
            LayoutParams p = new LayoutParams(-1, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL); p.leftMargin = p.rightMargin = px(12); p.topMargin = Math.round(from.top); int wide = c.getResources().getDisplayMetrics().widthPixels; if (wide > px(460)) { p.width = px(420); p.leftMargin = p.rightMargin = 0; } addView(box, p); fill();
        }
        private int px(float v) { return Math.round(v * d); }
        private TextView words(float size, int color, boolean bold) { TextView t = new TextView(getContext()); t.setTextSize(size); t.setTextColor(color); t.setSingleLine(); t.setEllipsize(TextUtils.TruncateAt.END); t.setFontFeatureSettings("tnum"); if (bold) t.setTypeface(I18n.medium()); return t; }
        private void buttons() {
            keys.removeAllViews();
            if (item.kind == MUSIC) { keys.setLayoutDirection(LAYOUT_DIRECTION_LTR); glyph(BEFORE, 26, new Runnable() { @Override public void run() { item.media.getTransportControls().skipToPrevious(); } }); play = glyph(PAUSE, 38, new Runnable() { @Override public void run() { if (item.playing()) item.media.getTransportControls().pause(); else item.media.getTransportControls().play(); } }); glyph(NEXT, 26, new Runnable() { @Override public void run() { item.media.getTransportControls().skipToNext(); } }); return; }
            if (item.kind == LIGHT) { word(I18n.t("Turn off"), 0xff2c2d31, new Runnable() { @Override public void run() { try { if (sTorch != null) ((CameraManager) getContext().getSystemService(Context.CAMERA_SERVICE)).setTorchMode(sTorch, false); } catch (Throwable t) { Health.problem(WHERE, "Flashlight", String.valueOf(t)); } } }); return; }
            int n = 0; if (item.note != null && item.note.actions != null) for (final Notification.Action a : item.note.actions) { if (a.title == null || a.actionIntent == null || a.getRemoteInputs() != null || n == 3) continue; n++; word(a.title.toString(), 0xff2c2d31, new Runnable() { @Override public void run() { send(a.actionIntent); } }); }
            final Object end = item.note == null ? null : item.note.extras.get("android.hangUpIntent"); if (n == 0 && end instanceof PendingIntent) { n++; word(I18n.t("Hang up"), 0xffe5383b, new Runnable() { @Override public void run() { send((PendingIntent) end); close(); } }); } keys.setVisibility(n == 0 ? GONE : VISIBLE);
        }
        private Glyph glyph(String data, int size, final Runnable tap) { Glyph g = new Glyph(getContext(), data, size * d); g.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); try { tap.run(); } catch (Throwable t) { Health.problem(WHERE, "Buttons", String.valueOf(t)); } stay(); } }); keys.addView(g, new LinearLayout.LayoutParams(px(76), px(54))); return g; }
        private void word(String name, int color, final Runnable tap) {
            TextView t = words(14, WHITE, true); t.setText(name); t.setGravity(Gravity.CENTER); GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(22 * d); t.setBackground(g); t.setPadding(px(10), 0, px(10), 0); t.setOnClickListener(new OnClickListener() { @Override public void onClick(View v) { v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); try { tap.run(); } catch (Throwable e) { Health.problem(WHERE, "Buttons", String.valueOf(e)); } stay(); } });
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, px(44), 1); if (keys.getChildCount() > 0) p.setMarginStart(px(8)); keys.addView(t, p);
        }
        private void send(PendingIntent p) {
            try { android.app.ActivityOptions o = android.app.ActivityOptions.makeBasic(); try { Xp.callMethod(o, "setPendingIntentBackgroundActivityStartMode", 1); } catch (Throwable old) { Health.caught(old); } PendingIntent.class.getMethod("send", Context.class, int.class, Intent.class, PendingIntent.OnFinished.class, Handler.class, String.class, Bundle.class).invoke(p, getContext(), 0, null, null, null, null, o.toBundle()); } catch (Throwable t) { Health.problem(WHERE, "Open", String.valueOf(t)); }
        }
        private void visit() { PendingIntent p = item.kind == MUSIC ? item.media.getSessionActivity() : item.note == null ? null : item.note.contentIntent; if (p != null) send(p); else if (item.app != null) { Intent go = getContext().getPackageManager().getLaunchIntentForPackage(item.app); if (go != null) getContext().startActivity(go.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } else return; close(); }
        private void fill() {
            art.set(item.art, item.art == null ? PixelIsland.glyph(item.kind) : null, item.color); if (item.kind == LIGHT) { title.setText(I18n.t("Flashlight")); text.setText(I18n.t("On")); return; } title.setText(item.title);
            if (item.kind == MUSIC) { text.setText(item.text); play.set(item.playing() ? PAUSE : PLAY); PlaybackState s = item.media.getPlaybackState(); MediaMetadata m = item.media.getMetadata(); long all = m == null ? 0 : m.getLong(MediaMetadata.METADATA_KEY_DURATION); if (s == null || all <= 0) line.setVisibility(GONE); else { long now = s.getPosition(); if (item.playing()) now += (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed()); line.setVisibility(VISIBLE); line.set(Math.max(0, Math.min(1, now / (float) all)), item.color); } }
            else { text.setText(item.time()); text.setTextColor(item.color); }
        }
        private final Runnable beat = new Guarded() { @Override void go() { if (sCard != Card.this || closing) return; fill(); MAIN.postDelayed(this, 500); } }, idle = new Guarded() { @Override void go() { close(); } };
        private void stay() { MAIN.removeCallbacks(idle); MAIN.postDelayed(idle, 8000); MAIN.removeCallbacks(beat); MAIN.postDelayed(beat, 150); }
        void refresh(Item now) { if (closing) return; if (now == null || now.kind != item.kind) { if (now == null || now.kind != POWER) close(); return; } boolean other = !now.key.equals(item.key) || now.note != item.note; item = now; if (other && item.kind != MUSIC) buttons(); fill(); }
        void open() throws Throwable {
            WindowManager.LayoutParams p = new WindowManager.LayoutParams(-1, -1, 2038, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS, PixelFormat.TRANSLUCENT);
            Xp.callMethod(p, "setTrustedOverlay"); Xp.callMethod(p, "setFitInsetsTypes", 0); p.layoutInDisplayCutoutMode = 3; PixelCrop.smooth(p); p.setTitle("PixelSuiteIsland"); p.packageName = getContext().getPackageName(); Xp.setObjectField(p, "privateFlags", ((Number) Xp.getObjectField(p, "privateFlags")).intValue() | 16);
            sCard = this; wm.addView(this, p); performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); grow(1, 520, null); stay(); Health.solved(WHERE, "Open island");
        }
        private void grow(final float to, long time, final Runnable then) {
            final float was = grown; ValueAnimator a = ValueAnimator.ofFloat(0, 1); a.setDuration(time); a.setInterpolator(null);
            a.addUpdateListener(new ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(ValueAnimator v) { float x = v.getAnimatedFraction(), b = to == 1 ? PixelExtra.BLOOM.getInterpolation(x) : 1 - (1 - x) * (1 - x); grown = was + (to - was) * b; float show = Math.max(0, Math.min(1, (grown - 0.35f) / 0.5f)); for (int i = 0; i < box.getChildCount(); i++) box.getChildAt(i).setAlpha(show); box.invalidateOutline(); } });
            a.addListener(new android.animation.AnimatorListenerAdapter() { @Override public void onAnimationEnd(android.animation.Animator v) { if (then != null) then.run(); } }); a.start();
        }
        void close() { if (closing) return; closing = true; MAIN.removeCallbacks(idle); MAIN.removeCallbacks(beat); grow(0, 240, new Runnable() { @Override public void run() { if (sCard == Card.this) sCard = null; try { wm.removeViewImmediate(Card.this); } catch (Throwable t) { Health.caught(t); } } }); }
    }
    private static final class Art extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); private final RectF r = new RectF(); private Bitmap picture; private String data; private int color;
        Art(Context c) { super(c); } void set(Bitmap b, String icon, int tint) { if (b == picture && icon == data && tint == color) return; picture = b; data = icon; color = tint; invalidate(); }
        @Override protected void onDraw(Canvas c) { float w = getWidth(); r.set(0, 0, w, w); if (picture == null) { paint.setShader(null); paint.setColor(0xff2c2d31); c.drawRoundRect(r, w * 0.28f, w * 0.28f, paint); paint.setColor(color); if (data != null) icon(c, data, w / 2, w / 2, w * 0.54f, paint); return; } BitmapShader s = new BitmapShader(picture, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); Matrix m = new Matrix(); m.setScale(w / picture.getWidth(), w / picture.getWidth()); s.setLocalMatrix(m); paint.setColor(WHITE); paint.setShader(s); c.drawRoundRect(r, w * 0.28f, w * 0.28f, paint); }
    }
    private static final class Glyph extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG); private String data; private final float size;
        Glyph(Context c, String data, float size) { super(c); this.data = data; this.size = size; paint.setColor(WHITE); } void set(String now) { if (now != data) { data = now; invalidate(); } }
        @Override protected void onDraw(Canvas c) { paint.setAlpha(isPressed() ? 120 : 255); icon(c, data, getWidth() / 2f, getHeight() / 2f, size, paint); }
        @Override protected void drawableStateChanged() { super.drawableStateChanged(); invalidate(); }
    }
    private static final class Line extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG); private final RectF r = new RectF(); private float at; private int color;
        Line(Context c) { super(c); } void set(float to, int tint) { at = to; color = tint; invalidate(); }
        @Override protected void onDraw(Canvas c) { float w = getWidth(), h = getHeight(); r.set(0, 0, w, h); paint.setColor(0x33ffffff); c.drawRoundRect(r, h / 2, h / 2, paint); r.set(0, 0, Math.max(h, w * at), h); paint.setColor(color); c.drawRoundRect(r, h / 2, h / 2, paint); }
    }
}
