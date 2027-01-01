package io.github.pixelsuite;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.SurfaceTexture;
import android.graphics.Typeface;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.Binder;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.os.SystemClock;
import android.provider.Settings;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.Log;
import android.view.Choreographer;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.ViewTreeObserver;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeProvider;
import android.widget.FrameLayout;

import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

final class AutoCard {
    private AutoCard() {}
    static final String KEY = "pixelsuite_x_auto_card", HEALTH = "AutoCard", NOW = "now", APP = "app", SCREEN = "PixelCard"; private static final String TAG = "AutoCard", PARKED = "ParkedAppState(carToken=", CARD = "mediaPlayerCard", PLACE = "primary_target", EARS = "com.google.android.gearhead.notifications.SharedNotificationListenerManager$ListenerService";
    private static final String[] SHOWN = {"Redundant call to show()", "Already expanded, early exiting expand"}, HIDDEN = {"Redundant call to hide()", "Redundant call to finish()"};
    private static final Handler MAIN = new Handler(Looper.getMainLooper()); private static volatile String sMode = "", sApp = ""; private static volatile boolean sParked, sKnown, sOut = true; private static WeakReference<Card> sCard; private static int sTries; private static Context sContext;

    static String mode(String v) { if (v == null) return ""; int c = v.indexOf(','); String m = c < 0 ? v : v.substring(0, c); return NOW.equals(m) || APP.equals(m) && c > 0 ? m : ""; }
    static String app(String v) { int c = v == null ? -1 : v.indexOf(','); return c < 0 ? "" : v.substring(c + 1).trim(); }
    static boolean wanted() { return !sMode.isEmpty(); }

    static boolean parked() { return sKnown && sParked; }

    static void start(final Context c, final ClassLoader cl) {
        sContext = c;
        try {
            read(); c.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(KEY), false, new ContentObserver(MAIN) { @Override public void onChange(boolean self) { again(cl); } }); apps(cl); if (PixelKit.value(AutoAny.KEY) != 0 || wanted()) parked(cl); if (wanted()) prepare(cl);
        } catch (Throwable t) { Health.problem(HEALTH, "Card", "The card next to the map is Android Auto's own: " + t); }
    }

    private static void read() { String v = Settings.Secure.getString(sContext.getContentResolver(), KEY); String m = mode(v), a = app(v); if (!m.isEmpty() && !there(a)) { Health.trace(TAG, "the card's app isn't on this phone"); if (APP.equals(m)) m = ""; a = ""; } sMode = m; sApp = a; }
    private static boolean there(String app) { try { return app.isEmpty() || sContext.getPackageManager().getLaunchIntentForPackage(app) != null; } catch (Throwable t) { return true; } }
    private static void again(ClassLoader cl) { read(); if (wanted() && !sReady) prepare(cl); Card k = card(); if (k != null) { if (!there(k.now.kept)) k.now.kept = ""; k.change(); } else look(80); if (wanted() && !there(sApp)) Health.problem(HEALTH, "Missing app", "The card next to the map waits for an app that isn't on your phone"); else Health.solved(HEALTH, "Missing app"); }
    private static void apps(final ClassLoader cl) {
        android.content.IntentFilter f = new android.content.IntentFilter(Intent.ACTION_PACKAGE_ADDED); f.addAction(Intent.ACTION_PACKAGE_REMOVED); f.addAction(Intent.ACTION_PACKAGE_CHANGED); f.addDataScheme("package");
        sContext.registerReceiver(new android.content.BroadcastReceiver() { @Override public void onReceive(Context x, Intent i) { try { String v = Settings.Secure.getString(sContext.getContentResolver(), KEY), who = i.getData() == null ? "" : i.getData().getSchemeSpecificPart(); Card k = card(); if (who.isEmpty() || !app(v).equals(who) && (k == null || !k.now.kept.equals(who)) || i.getBooleanExtra(Intent.EXTRA_REPLACING, false) && Intent.ACTION_PACKAGE_REMOVED.equals(i.getAction()) || there(app(v)) == app(v).equals(sApp) && (k == null || there(k.now.kept))) return; again(cl); } catch (Throwable t) { Health.trace(TAG, "apps: " + t); } } }, f, null, MAIN);
    }
    private static boolean sReady;

    private static synchronized void prepare(ClassLoader cl) {
        if (sReady) return; sReady = true; try {
            int n = Xp.hookAllMethods(Class.forName("android.view.WindowManagerGlobal"), "addView", new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { if (wanted() && card() == null) look(500); } }).size(); if (n == 0) throw new IllegalStateException("windows open another way");
            ArrayList<String> all = new ArrayList<String>(); for (String s : SHOWN) all.add(s); for (String s : HIDDEN) all.add(s); DexLook.prepare(sContext, all.toArray(new String[0]));
            int in = 0; for (final boolean out : new boolean[]{true, false}) for (String s : out ? SHOWN : HIDDEN) for (Method m : DexLook.methods(sContext, cl, s)) { in++; Xp.hookMethod(m, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { MAIN.post(() -> { sOut = out; Card c = card(); if (c != null) c.out(); else if (out) look(200); }); } }); }
            if (in == 0) Health.problem(HEALTH, "Sleep", "The card next to the map also runs while it's out of sight"); else Health.solved(HEALTH, "Sleep"); look(700);
        } catch (Throwable t) { Health.problem(HEALTH, "Card", "The card next to the map is Android Auto's own: " + t); }
    }

    private static void parked(ClassLoader cl) {
        try {
            Class<?> state = DexLook.owner(sContext, cl, PARKED); int k = 0; if (state != null) for (Constructor<?> m : state.getDeclaredConstructors()) { Class<?>[] a = m.getParameterTypes(); if (a.length == 0 || a[a.length - 1] != boolean.class) continue; k++; Xp.hookMethod(m, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { boolean now = Boolean.TRUE.equals(p.args[p.args.length - 1]); if (sKnown && now == sParked) return; sParked = now; sKnown = true; AutoBack.parked(now); if (wanted()) MAIN.post(() -> { Card c = card(); if (c != null) c.change(); }); } }); }
            if (k == 0) throw new IllegalStateException("not found"); Health.solved(HEALTH, "Parked");
        } catch (Throwable t) { Health.problem(HEALTH, "Parked", "An app in the card next to the map only shows what it plays: this Android Auto doesn't say when the car is parked: " + t.getMessage()); }
    }
    private static Card card() { Card c = sCard == null ? null : sCard.get(); return c == null || !c.isAttachedToWindow() ? null : c; }

    private static void look(long in) { sTries = 0; MAIN.removeCallbacks(LOOK); MAIN.postDelayed(LOOK, in); } private static final Runnable LOOK = AutoCard::look;
    private static void look() {
        if (!wanted() || card() != null) return;
        try {
            Object g = Class.forName("android.view.WindowManagerGlobal").getMethod("getInstance").invoke(null);
            for (Object v : new ArrayList<Object>((List<?>) Xp.getObjectField(g, "mViews"))) {
                if (!(v instanceof ViewGroup) || ((View) v).getWidth() == 0) continue; ViewGroup root = (ViewGroup) v, all = root.findViewById(android.R.id.content); if (all == null) continue; ArrayList<View> says = new ArrayList<View>(); talkers(root, says);
                for (View host : says) { Rect at = place(host); if (at == null) continue; Card c = new Card(all.getContext(), host); all.addView(c, new FrameLayout.LayoutParams(-1, -1)); sCard = new WeakReference<Card>(c); c.change(); Health.solved(HEALTH, "Card"); return; }
            }
        } catch (Throwable t) { Health.problem(HEALTH, "Card", "The card next to the map is Android Auto's own: " + t); }
        if (++sTries < 7) MAIN.postDelayed(LOOK, 500L * sTries);
    }
    private static void talkers(View v, List<View> out) { if (v.getVisibility() != View.VISIBLE || v instanceof Card) return; if (v.getAccessibilityNodeProvider() != null) out.add(v); if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) talkers(((ViewGroup) v).getChildAt(i), out); }

    private static Rect place(View host) { AccessibilityNodeProvider p = host.getAccessibilityNodeProvider(); if (p == null) return null; int card = find(p, -1, CARD, 0); if (card == -2) return null; int in = find(p, card, PLACE, 0); AccessibilityNodeInfo n = p.createAccessibilityNodeInfo(in == -2 ? card : in); if (n == null) return null; Rect r = new Rect(); n.getBoundsInScreen(r); return r.isEmpty() ? null : r; }
    private static int find(AccessibilityNodeProvider p, int id, String name, int deep) {
        if (deep > 14) return -2; AccessibilityNodeInfo n = p.createAccessibilityNodeInfo(id); if (n == null) return -2; if (name.equals(n.getViewIdResourceName())) return id;
        for (int i = 0; i < n.getChildCount(); i++) { int c; try { c = (int) ((Long) AccessibilityNodeInfo.class.getMethod("getChildId", int.class).invoke(n, i) >> 32); } catch (Throwable t) { throw new IllegalStateException("it can't be read: " + t); } if (c == -1) continue; int f = find(p, c, name, deep + 1); if (f != -2) return f; } return -2;
    }

    private static final class Card extends FrameLayout implements ViewTreeObserver.OnPreDrawListener {
        private final View host; private final Now now; private Live live; private final Rect at = new Rect(); private long checked; private boolean there, late; private final float d; private final int[] here = new int[2];
        Card(Context c, View host) {
            super(c); this.host = host; d = getResources().getDisplayMetrics().density; now = new Now(c); addView(now, new LayoutParams(1, 1)); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS); setClipChildren(false); now.setAlpha(0); round(now); check();
        }
        private void round(View v) { v.setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), 16 * d); } }); v.setClipToOutline(true); }
        @Override public boolean onInterceptTouchEvent(MotionEvent e) { return false; } @Override public boolean onTouchEvent(MotionEvent e) { return false; }
        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); host.getViewTreeObserver().addOnPreDrawListener(this); }
        @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); try { host.getViewTreeObserver().removeOnPreDrawListener(this); } catch (Throwable ignored) { } stop(); now.listen(false); }

        @Override public boolean onPreDraw() { long t = SystemClock.uptimeMillis(); if (t - checked > 250) check(); else if (!late) { late = true; postDelayed(() -> { late = false; if (isAttachedToWindow()) check(); }, 260); } return true; }
        private void check() {
            checked = SystemClock.uptimeMillis(); Rect r = null; try { if (host.isAttachedToWindow()) r = place(host); else { ViewGroup p = (ViewGroup) getParent(); if (p != null) post(() -> { p.removeView(this); look(200); }); return; } } catch (Throwable t) { Health.problem(HEALTH, "Place", "The card next to the map isn't where it belongs: " + t); } boolean was = there; there = r != null;
            if (r != null) { getLocationOnScreen(here); r.offset(-here[0], -here[1]); if (!r.equals(at)) { at.set(r); lay(now); if (live != null) lay(live); Health.solved(HEALTH, "Place"); } } if (was != there) show();
        }
        private void lay(View v) { LayoutParams p = (LayoutParams) v.getLayoutParams(); p.width = at.width(); p.height = at.height(); p.leftMargin = at.left; p.topMargin = at.top; p.gravity = android.view.Gravity.TOP | android.view.Gravity.LEFT; v.setLayoutParams(p); v.invalidateOutline(); }

        void change() {
            boolean app = APP.equals(sMode) && sParked; now.app = sApp; now.waits = APP.equals(sMode) && !sParked; now.listen(wanted() && !app); if (app) { if (live != null && !live.app.equals(sApp)) stop(); if (live == null) { live = new Live(getContext(), sApp); live.setAlpha(0); round(live); addView(live, new LayoutParams(1, 1)); lay(live); } } else stop(); show();
        }
        private void stop() { if (live == null) return; final Live l = live; live = null; l.end(); l.animate().alpha(0).setDuration(160).withEndAction(() -> removeView(l)).start(); }
        void out() { show(); }
        private void show() {
            boolean on = wanted() && there; boolean app = live != null, play = on && !app && now.something(); fade(now, play); if (live != null) { fade(live, on); live.awake(on && sOut); } now.awake = play && sOut; now.tick();
        }
        private void fade(View v, boolean in) { float to = in ? 1 : 0; Object was = v.getTag(); if (was instanceof Float && (Float) was == to) return; v.setTag(to); if (in) { v.setVisibility(VISIBLE); v.setScaleX(.94f); v.setScaleY(.94f); } v.animate().alpha(to).scaleX(in ? 1 : .96f).scaleY(in ? 1 : .96f).setDuration(in ? 320 : 170).setInterpolator(new android.view.animation.PathInterpolator(.2f, 0, 0, 1)).withEndAction(in ? null : () -> { if (v.getAlpha() < .01f) v.setVisibility(INVISIBLE); }).start(); }

        private final class Live extends FrameLayout implements TextureView.SurfaceTextureListener {
            final String app; private final TextureView picture; private Surface surface; private boolean open, awake = true, asked; private final Binder life = new Binder(); private int w, h; private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); private Bitmap icon; private int tint = 0xFF3A3D46; private final CarStudio.Go drawn = new CarStudio.Go(0); private int frames;
            Live(Context c, String app) {
                super(c); this.app = app; setWillNotDraw(false); picture = new TextureView(c); picture.setOpaque(true); picture.setSurfaceTextureListener(this); picture.setAlpha(0); addView(picture, new LayoutParams(-1, -1)); final int n = Math.round(64 * d); new Thread(() -> { final Bitmap b = AutoPairs.round(sContext.getPackageManager(), app, n); final int t = AutoPairs.tint(b); MAIN.post(() -> { icon = b; tint = t; invalidate(); }); }).start();
            }
            @Override protected void onDraw(Canvas c) { fill.setShader(new LinearGradient(0, 0, getWidth(), getHeight(), AutoPairs.deep(tint, .42f), AutoPairs.deep(tint, .18f), Shader.TileMode.CLAMP)); fill.setColor(0xFFFFFFFF); c.drawPaint(fill); fill.setShader(null); if (icon != null) c.drawBitmap(icon, (getWidth() - icon.getWidth()) / 2f, (getHeight() - icon.getHeight()) / 2f, fill); }
            private int dpi() { return Math.max(110, Math.round(Math.min(w, h * .56f) * 160f / 400)); }
            @Override public void onSurfaceTextureAvailable(SurfaceTexture s, int w, int h) { surface = new Surface(s); size(w, h); } @Override public void onSurfaceTextureSizeChanged(SurfaceTexture s, int w, int h) { size(w, h); }
            @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture s) { if (open) give(null); if (surface != null) surface.release(); surface = null; return true; } @Override public void onSurfaceTextureUpdated(SurfaceTexture s) { if (frames++ == 0) picture.animate().alpha(1).setStartDelay(420).setDuration(260).start(); }
            private void size(int w, int h) { if (w < 40 || h < 40) return; this.w = w; this.h = h; if (!open) { if (!asked) { asked = true; post(this::open); } } else give(awake ? surface : null); }
            private void open() {
                if (surface == null || live != this) return; Parcel in = Parcel.obtain(), out = Parcel.obtain(); try { in.writeInt(CarCardHost.OPEN); in.writeString(app); in.writeStrongBinder(life); in.writeInt(w); in.writeInt(h); in.writeInt(dpi()); surface.writeToParcel(in, 0); open = ask(in, out) && out.dataAvail() >= 4 && out.readInt() > 0; if (!open) throw new IllegalStateException("no screen"); Health.solved(HEALTH, "Live"); if (!awake) give(null); } catch (Throwable t) { Health.problem(HEALTH, "Live", "An app in the card next to the map doesn't open: " + t); } finally { in.recycle(); out.recycle(); }
            }
            private void give(Surface s) { Parcel in = Parcel.obtain(); try { in.writeInt(CarCardHost.SURFACE); in.writeInt(w); in.writeInt(h); in.writeInt(dpi()); in.writeInt(s == null ? 0 : 1); if (s != null) s.writeToParcel(in, 0); ask(in, null); } finally { in.recycle(); } }
            void awake(boolean on) { if (on == awake) return; awake = on; if (open) give(on ? surface : null); }
            void end() { if (open) { Parcel in = Parcel.obtain(); in.writeInt(CarCardHost.CLOSE); ask(in, null); in.recycle(); } open = false; }
            @Override public boolean dispatchTouchEvent(MotionEvent e) { if (!open || !awake) return true; Parcel in = Parcel.obtain(); in.writeInt(CarCardHost.TOUCH); MotionEvent x = MotionEvent.obtain(e); x.writeToParcel(in, 0); x.recycle(); ask(in, null); in.recycle(); return true; }
        }
        private static IBinder sSystem;
        private static boolean ask(Parcel in, Parcel out) { try { if (sSystem == null) sSystem = (IBinder) Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "window"); return sSystem.transact(CarPhoneHost.ASK, in, out, out == null ? IBinder.FLAG_ONEWAY : 0); } catch (Throwable t) { Health.problem(HEALTH, "Live", "The card next to the map doesn't reach the system: " + t); return false; } }

        private final class Now extends View implements Choreographer.FrameCallback {
            String app = ""; boolean waits, awake; private MediaSessionManager sessions; private MediaController on; private boolean listens; private String who = "", title = "", by = "", kept = ""; private Bitmap art, was, icon; private int tint = 0xFF2B4A3A, tintWas = tint; private long length; private PlaybackState state;
            private final CarStudio.Go change = new CarStudio.Go(1, 120, 21), press = new CarStudio.Go(0, 700, 46), play = new CarStudio.Go(0, 260, 26), grab = new CarStudio.Go(0, 420, 34); private int down = -1; private float dx, dy, drag = -1; private boolean running; private long last; private String loading = "";
            private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG); private final TextPaint ink = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG); private final Path path = new Path(); private final RectF box = new RectF(); private final Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL), plain = Typeface.create("sans-serif", Typeface.NORMAL); private StaticLayout words; private String wordsFor = ""; private int wordsWide;
            Now(Context c) { super(c); kept = c.getSharedPreferences("suite_card", Context.MODE_PRIVATE).getString("app", ""); if (!there(kept)) kept = ""; }
            boolean something() { return on != null || !app.isEmpty() || !kept.isEmpty(); }

            private final MediaSessionManager.OnActiveSessionsChangedListener changed = this::pick;
            private final MediaController.Callback ear = new MediaController.Callback() {
                @Override public void onPlaybackStateChanged(PlaybackState s) { boolean was = playing(); state = s; if (!was && playing()) pick(null); play.to = playing() ? 1 : 0; kick(); tick(); } @Override public void onMetadataChanged(MediaMetadata m) { meta(m); } @Override public void onSessionDestroyed() { pick(null); }
            };
            void listen(boolean yes) {
                if (yes && listens) { pick(null); return; } if (yes == listens) return; listens = yes;
                try { if (sessions == null) sessions = (MediaSessionManager) getContext().getSystemService(Context.MEDIA_SESSION_SERVICE); if (yes) { removeCallbacks(missed); postDelayed(missed, 9000); sessions.addOnActiveSessionsChangedListener(changed, new ComponentName(AutoAny.CAR, EARS), MAIN); pick(null); Health.solved(HEALTH, "Playing"); } else { removeCallbacks(missed); rest(); sessions.removeOnActiveSessionsChangedListener(changed); follow(null); } }
                catch (Throwable t) { listens = false; Health.problem(HEALTH, "Playing", "The card next to the map doesn't know what's playing: " + t); }
            }

            private final ArrayList<MediaController> idle = new ArrayList<MediaController>(); private final MediaController.Callback wake = new MediaController.Callback() { @Override public void onPlaybackStateChanged(PlaybackState s) { if (s != null && moving(s)) { pick(null); if (playing()) Health.solved(HEALTH, "Follows"); } } @Override public void onMetadataChanged(MediaMetadata m) { if (m != null && m.getDescription().getTitle() != null) pick(null); } };
            private void rest() { for (MediaController c : idle) c.unregisterCallback(wake); idle.clear(); }
            private final Runnable missed = new Runnable() { @Override public void run() { removeCallbacks(this); if (!listens || !isAttachedToWindow()) return; if (awake && !playing()) { boolean had = playing(); pick(null); if (!had && playing()) Health.problem(HEALTH, "Follows", "The card next to the map didn't notice what plays until it looked again"); } postDelayed(this, 9000); } };
            private void pick(List<MediaController> all) {
                if (!listens) return; rest(); try { if (all == null) all = sessions.getActiveSessions(new ComponentName(AutoAny.CAR, EARS)); } catch (Throwable t) { Health.problem(HEALTH, "Playing", "The card next to the map doesn't know what's playing: " + t); return; } MediaController best = null; int rank = 0;
                for (MediaController c : all) { if (!app.isEmpty() && !app.equals(c.getPackageName())) continue; MediaMetadata m = c.getMetadata(); PlaybackState s = c.getPlaybackState(); int r = s != null && moving(s) ? 3 : m != null && m.getDescription().getTitle() != null ? 2 : 0; if (r > 0 && on != null && c.getSessionToken().equals(on.getSessionToken()) && r == 2) r = r; if (r == 0) { c.registerCallback(wake, MAIN); idle.add(c); } if (r > rank) { rank = r; best = c; } } follow(best); show();
            }
            private boolean moving(PlaybackState s) { int n = s.getState(); return n == PlaybackState.STATE_PLAYING || n == PlaybackState.STATE_BUFFERING; } boolean playing() { return state != null && moving(state); }
            private void follow(MediaController c) {
                if (on != null && c != null && on.getSessionToken().equals(c.getSessionToken())) { state = c.getPlaybackState(); play.to = playing() ? 1 : 0; meta(c.getMetadata()); return; } if (on != null) on.unregisterCallback(ear); on = c; if (c == null) { state = null; play.to = 0; meta(null); return; } c.registerCallback(ear, MAIN); state = c.getPlaybackState(); play.to = playing() ? 1 : 0; meta(c.getMetadata());
            }
            private void meta(final MediaMetadata m) {
                String from = on != null ? on.getPackageName() : app.isEmpty() ? kept : app; if (!from.equals(who) || icon == null) { who = from; final String w = from; final int n = Math.round(26 * d) * 2; new Thread(() -> { final Bitmap b = w.isEmpty() ? null : AutoPairs.round(sContext.getPackageManager(), w, n); final int t = b == null ? 0xFF2B4A3A : AutoPairs.tint(b); MAIN.post(() -> { if (!w.equals(who)) return; icon = b; if (art == null) tint = t; kick(); }); }).start(); if (on != null && !from.equals(kept)) { kept = from; getContext().getSharedPreferences("suite_card", Context.MODE_PRIVATE).edit().putString("app", from).apply(); } }
                CharSequence t = m == null ? null : first(m, MediaMetadata.METADATA_KEY_DISPLAY_TITLE, MediaMetadata.METADATA_KEY_TITLE), b = m == null ? null : first(m, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, MediaMetadata.METADATA_KEY_ALBUM_ARTIST); title = t == null ? "" : String.valueOf(t); by = b == null ? "" : String.valueOf(b); length = m == null ? 0 : m.getLong(MediaMetadata.METADATA_KEY_DURATION); kick();
                Bitmap one = null; String link = null; if (m != null) { for (String k : new String[]{MediaMetadata.METADATA_KEY_ART, MediaMetadata.METADATA_KEY_ALBUM_ART, MediaMetadata.METADATA_KEY_DISPLAY_ICON}) { Bitmap x = m.getBitmap(k); if (x != null && (one == null || x.getWidth() > one.getWidth())) one = x; } for (String k : new String[]{MediaMetadata.METADATA_KEY_ART_URI, MediaMetadata.METADATA_KEY_ALBUM_ART_URI, MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI}) if (link == null) link = m.getString(k); }
                final Bitmap have = one; final String at = link, id = who + "|" + title + "|" + (one == null ? 0 : one.getWidth()) + "|" + link; if (id.equals(loading)) return; loading = id; if (have == null && at == null) { paint(null, 0); return; } final int most = Math.max(200, Card.this.at.width()); final Context c = getContext();
                new Thread(() -> { Bitmap out = null; try { Bitmap in = have; if (in == null && at != null && !at.startsWith("http")) try (InputStream i = c.getContentResolver().openInputStream(Uri.parse(at))) { in = BitmapFactory.decodeStream(i); } if (in != null) { if (in.getConfig() == Bitmap.Config.HARDWARE) in = in.copy(Bitmap.Config.ARGB_8888, false); float z = Math.min(1, most / (float) in.getWidth()); out = bars(z < 1 ? Bitmap.createScaledBitmap(in, Math.max(1, Math.round(in.getWidth() * z)), Math.max(1, Math.round(in.getHeight() * z)), true) : in); } } catch (Throwable t2) { } final Bitmap done = out; final int color = out == null ? 0 : AutoPairs.tint(out); MAIN.post(() -> { if (id.equals(loading)) paint(done, color); }); }).start();
            }

            private Bitmap bars(Bitmap b) { int w = b.getWidth(), h = b.getHeight(), cut = 0; while (cut < h / 4 && dark(b, cut) && dark(b, h - 1 - cut)) cut++; return cut < h / 40 ? b : Bitmap.createBitmap(b, 0, cut + 1, w, h - 2 * cut - 2); }
            private boolean dark(Bitmap b, int y) { for (int i = 1; i < 12; i++) { int p = b.getPixel(b.getWidth() * i / 12, y); if ((p >> 16 & 255) + (p >> 8 & 255) + (p & 255) > 36) return false; } return true; }
            private CharSequence first(MediaMetadata m, String... keys) { for (String k : keys) { CharSequence s = m.getText(k); if (s != null && s.length() > 0) return s; } return null; }
            private void paint(Bitmap b, int color) { was = art; tintWas = tint; art = b; if (b != null) tint = color; else if (icon != null) tint = AutoPairs.tint(icon); change.snap(0); change.to = 1; kick(); }

            private final Runnable second = this::tick;

            void tick() { removeCallbacks(second); if (awake && playing() && length > 0 && isAttachedToWindow()) { invalidate(); postDelayed(second, 1000); } }
            private void kick() { if (!awake) { for (CarStudio.Go g : new CarStudio.Go[]{change, play, press, grab}) g.snap(g.to); invalidate(); return; } if (running) return; running = true; last = 0; Choreographer.getInstance().postFrameCallback(this); }
            @Override public void doFrame(long t) { float dt = last == 0 ? .008f : Math.min(.034f, (t - last) / 1e9f); last = t; boolean m = change.step(dt, .004f) | press.step(dt, .004f) | play.step(dt, .004f) | grab.step(dt, .004f); if (change.v == 1) was = null; invalidate(); if (m && isAttachedToWindow()) Choreographer.getInstance().postFrameCallback(this); else running = false; }

            private long at() { if (state == null) return 0; long p = state.getPosition(); if (playing()) p += (long) ((SystemClock.elapsedRealtime() - state.getLastPositionUpdateTime()) * state.getPlaybackSpeed()); return Math.max(0, length > 0 ? Math.min(length, p) : p); }
            private int blend(int a, int b, float p) { int o = 0xFF; for (int s = 16; s >= 0; s -= 8) o = o << 8 | Math.round((a >> s & 255) + ((b >> s & 255) - (a >> s & 255)) * Math.max(0, Math.min(1, p))); return o; }
            private boolean flat() { return getHeight() < 300 * d; }   private boolean tiny() { return getHeight() < 230 * d; } private float barY() { return getHeight() - (tiny() ? 51 : flat() ? 82 : 104) * d; } private float buttonsY() { return getHeight() - (tiny() ? 25 : flat() ? 36 : 48) * d; }

            @Override protected void onDraw(Canvas c) {
                float w = getWidth(), h = getHeight(), e = 14 * d, q = change.in(); if (w < 10) return; int color = blend(tintWas, tint, q); boolean flat = flat(); fill.setShader(new LinearGradient(0, 0, 0, h, AutoPairs.deep(color, .5f), AutoPairs.deep(color, .2f), Shader.TileMode.CLAMP)); fill.setColor(0xFFFFFFFF); c.drawPaint(fill); fill.setShader(null); if (tiny()) { low(c, w, h, q); return; }
                float s = 22 * d; if (icon != null) { box.set(e, e - 2 * d, e + s, e - 2 * d + s); c.drawBitmap(icon, null, box, fill); } ink.setTypeface(medium); ink.setTextSize(13 * d); ink.setColor(0xFFFFFFFF); ink.setAlpha(210); String head = who.isEmpty() ? "" : name(who); c.drawText(String.valueOf(TextUtils.ellipsize(head, ink, w - 3 * e - s, TextUtils.TruncateAt.END)), e + s + 8 * d, e + 13.6f * d, ink);
                                int wide = Math.round(w - 2 * e); String text = title.isEmpty() ? waits ? String.valueOf(I18n.cs("Opens when you're parked")) : String.valueOf(I18n.cs("Nothing is playing")) : title; if (!text.equals(wordsFor) || wide != wordsWide) { ink.setTypeface(medium); ink.setTextSize((flat ? 15 : 17) * d); words = StaticLayout.Builder.obtain(text, 0, text.length(), new TextPaint(ink), Math.max(1, wide)).setMaxLines(flat ? 1 : 2).setEllipsize(TextUtils.TruncateAt.END).setAlignment(Layout.Alignment.ALIGN_NORMAL).build(); wordsFor = text; wordsWide = wide; }
                boolean second = !by.isEmpty() && !title.isEmpty(); float base = length > 0 && on != null ? barY() : barY() + (flat ? 14 : 26) * d, ty = base - 12 * d - (second ? 20 * d : 0) - words.getHeight(), top = e + s + (flat ? 6 : 10) * d, room = ty - 10 * d - top;
                if (room > 34 * d) { if (was != null && q < 1) art(c, was, e, top, w - 2 * e, room, 1 - q, 1); art(c, art, e, top, w - 2 * e, room, q, .94f + .06f * change.v); }
                words.getPaint().setColor(0xFFFFFFFF); c.save(); c.translate(e, ty); words.draw(c); c.restore(); if (second) { ink.setTypeface(plain); ink.setTextSize(13.5f * d); ink.setColor(0xFFFFFFFF); ink.setAlpha(180); c.drawText(String.valueOf(TextUtils.ellipsize(by, ink, wide, TextUtils.TruncateAt.END)), e, base - 15 * d, ink); }
                if (length > 0 && on != null) { float y = barY(), far = drag >= 0 ? drag : at() / (float) length, t = (2 + 1.5f * grab.v) * d; box.set(e, y - t, w - e, y + t); fill.setColor(0xFFFFFFFF); fill.setAlpha(60); c.drawRoundRect(box, t, t, fill); box.right = e + (w - 2 * e) * far; fill.setAlpha(255); c.drawRoundRect(box, t, t, fill); c.drawCircle(box.right, y, (4.5f + 3 * grab.v) * d, fill); if (!flat) { ink.setTypeface(plain); ink.setTextSize(11 * d); ink.setAlpha(170); c.drawText(time(Math.round(length * far)), e, y + 18 * d, ink); String end = time(length); c.drawText(end, w - e - ink.measureText(end), y + 18 * d, ink); } }
                buttons(c, w);
            }
            private void buttons(Canvas c, float w) {
                float y = buttonsY(), m = w / 2; long can = state == null ? 0 : state.getActions(); boolean live = on != null; button(c, 0, m - 82 * d, y, live && (can & PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0); button(c, 2, m + 82 * d, y, live && (can & PlaybackState.ACTION_SKIP_TO_NEXT) != 0); button(c, 1, m, y, true);
            }
            private void low(Canvas c, float w, float h, float q) {
                float e = 12 * d, s = 17 * d, room = barY() - e - 10 * d, aw = art == null && was == null ? 0 : Math.min(w * .36f, room * 16 / 9), wide = w - 2 * e - (aw > 0 ? aw + 10 * d : 0); if (aw > 0) { if (was != null && q < 1) art(c, was, w - e - aw, e, aw, room, 1 - q, 1); if (art != null) art(c, art, w - e - aw, e, aw, room, q, .94f + .06f * change.v); }
                if (icon != null) { box.set(e, e, e + s, e + s); c.drawBitmap(icon, null, box, fill); } line(c, who.isEmpty() ? "" : name(who), e + s + 7 * d, e + 12.6f * d, wide - s - 7 * d, 11.5f, 200, true); boolean none = title.isEmpty(); float y = e + s + (by.isEmpty() || none ? 24 : 18) * d; line(c, none ? String.valueOf(I18n.cs(waits ? "Opens when you're parked" : "Nothing is playing")) : title, e, y, wide, 14.5f, 255, true); if (!by.isEmpty() && !none) line(c, by, e, y + 17 * d, wide, 12, 180, false);
                if (length > 0 && on != null) { float at = barY(), far = drag >= 0 ? drag : at() / (float) length, t = (1.6f + 1.4f * grab.v) * d; box.set(e, at - t, w - e, at + t); fill.setColor(0xFFFFFFFF); fill.setAlpha(60); c.drawRoundRect(box, t, t, fill); box.right = e + (w - 2 * e) * far; fill.setAlpha(255); c.drawRoundRect(box, t, t, fill); c.drawCircle(box.right, at, (3.6f + 3 * grab.v) * d, fill); } buttons(c, w);
            }
            private void line(Canvas c, String text, float x, float y, float wide, float size, int alpha, boolean strong) { ink.setTypeface(strong ? medium : plain); ink.setTextSize(size * d); ink.setColor(0xFFFFFFFF); ink.setAlpha(alpha); c.drawText(String.valueOf(TextUtils.ellipsize(text, ink, wide, TextUtils.TruncateAt.END)), x, y, ink); }
            private void art(Canvas c, Bitmap b, float l, float t, float w, float h, float a, float z) {
                if (a <= .01f) return; float cx = l + w / 2, cy = t + h / 2; if (b == null) { if (icon == null) return; float s = Math.min(h * .8f, Math.min(w, h) * .2f + 26 * d); fill.setAlpha(Math.round(255 * a)); box.set(cx - s / 2, cy - s / 2, cx + s / 2, cy + s / 2); c.drawBitmap(icon, null, box, fill); fill.setAlpha(255); return; }
                float k = Math.min(w / b.getWidth(), h / b.getHeight()) * z, bw = b.getWidth() * k / 2, bh = b.getHeight() * k / 2; box.set(cx - bw, cy - bh, cx + bw, cy + bh); fill.setShader(null); fill.setColor(0xFF000000); fill.setAlpha(Math.round(255 * a)); fill.setShadowLayer(12 * d, 0, 5 * d, 0x59000000); c.drawRoundRect(box, 14 * d, 14 * d, fill); fill.clearShadowLayer(); c.save(); path.rewind(); path.addRoundRect(box, 14 * d, 14 * d, Path.Direction.CW); c.clipPath(path); fill.setColor(0xFFFFFFFF); fill.setAlpha(Math.round(255 * a)); c.drawBitmap(b, null, box, fill); c.restore(); fill.setAlpha(255);
            }
            private void button(Canvas c, int i, float x, float y, boolean can) {
                float p = down == i ? press.v : 0, z = tiny() ? .64f : flat() ? .84f : 1, r = (i == 1 ? 29 : 22) * z * d * (1 - .08f * p); fill.setShader(null); fill.setColor(0xFFFFFFFF); if (i == 1) { float wide = r * (1.35f - .25f * play.v); box.set(x - wide, y - r, x + wide, y + r); c.drawRoundRect(box, r * (1 - .32f * play.v), r * (1 - .32f * play.v), fill); } else if (p > .01f) { fill.setAlpha(Math.round(50 * p)); c.drawCircle(x, y, r, fill); }
                fill.setColor(i == 1 ? AutoPairs.deep(tint, .35f) : 0xFFFFFFFF); fill.setAlpha(can ? 255 : 90); path.rewind(); float u = d * z * (1 - .08f * p); if (i == 1) { float q = play.in(); c.save(); c.rotate(90 * q, x, y); if (q < .5f) { path.moveTo(x - 6.5f * u, y - 10 * u); path.lineTo(x + 10.5f * u, y); path.lineTo(x - 6.5f * u, y + 10 * u); path.close(); c.drawPath(path, fill); } else { c.rotate(-90, x, y); c.rotate(-90 * (1 - q), x, y); box.set(x - 8 * u, y - 9.5f * u, x - 2.6f * u, y + 9.5f * u); c.drawRoundRect(box, 1.6f * u, 1.6f * u, fill); box.offset(10.6f * u, 0); c.drawRoundRect(box, 1.6f * u, 1.6f * u, fill); } c.restore(); }
                else { float g = i == 0 ? -1 : 1; path.moveTo(x - g * 7.5f * u, y - 8 * u); path.lineTo(x + g * 5 * u, y); path.lineTo(x - g * 7.5f * u, y + 8 * u); path.close(); c.drawPath(path, fill); box.set(x + g * 6.2f * u - 1.2f * u, y - 8 * u, x + g * 6.2f * u + 1.2f * u, y + 8 * u); c.drawRoundRect(box, u, u, fill); } fill.setAlpha(255);
            }
            private String name(String app) { return AutoPairs.app(getContext().getPackageManager(), app); }
            private String time(long ms) { long s = ms / 1000; return s >= 3600 ? String.format(java.util.Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) : String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60); }

            private int under(float x, float y) { float m = getWidth() / 2f, by = buttonsY(); if (Math.abs(y - by) < (tiny() ? 22 : 34) * d) return Math.abs(x - m) < 44 * d ? 1 : x < m && x > m - 118 * d ? 0 : x > m && x < m + 118 * d ? 2 : -1; if (length > 0 && on != null && Math.abs(y - barY()) < (tiny() ? 12 : 20) * d) return 3; return y < barY() - 24 * d ? 4 : -1; }
            @Override public boolean onTouchEvent(MotionEvent e) {
                if (getAlpha() < .5f) return false; float x = e.getX(), y = e.getY(), l = 14 * d; int a = e.getActionMasked();
                if (a == MotionEvent.ACTION_DOWN) { down = under(x, y); dx = x; dy = y; if (down == 3 && state != null && (state.getActions() & PlaybackState.ACTION_SEEK_TO) != 0) { grab.to = 1; drag = Math.max(0, Math.min(1, (x - l) / (getWidth() - 2 * l))); } else press.to = 1; kick(); return true; }
                if (a == MotionEvent.ACTION_MOVE) { if (drag >= 0) { drag = Math.max(0, Math.min(1, (x - l) / (getWidth() - 2 * l))); invalidate(); } else if (Math.hypot(x - dx, y - dy) > ViewConfiguration.get(getContext()).getScaledTouchSlop() * 2) { press.to = 0; kick(); down = -1; } return true; }
                if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { press.to = 0; grab.to = 0; if (a == MotionEvent.ACTION_UP) try { if (drag >= 0 && on != null) on.getTransportControls().seekTo(Math.round(length * (double) drag)); else tap(down); } catch (Throwable t) { Health.problem(HEALTH, "Buttons", "The buttons of the card next to the map do nothing: " + t); } final float held = drag; if (held >= 0) postDelayed(() -> { drag = -1; invalidate(); }, 500); kick(); return true; } return true;
            }
            private void tap(int i) {
                if (i == 1) { if (on == null) { open(); return; } if (playing()) on.getTransportControls().pause(); else on.getTransportControls().play(); Health.solved(HEALTH, "Buttons"); } else if (i == 0 && on != null) on.getTransportControls().skipToPrevious(); else if (i == 2 && on != null) on.getTransportControls().skipToNext(); else if (i == 4) open();
            }

            private void open() { if (!who.isEmpty()) AutoPins.open(who); }
        }
    }
}
