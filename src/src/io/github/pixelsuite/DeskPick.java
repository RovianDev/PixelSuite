package io.github.pixelsuite;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;

final class DeskPick extends FrameLayout {
    interface Choice { void chosen(int i); } interface Sets { void chosen(int id); void rename(); void fresh(); } interface Added { void added(PixelDesk.App a, boolean pinned); }
    private static final Handler MAIN = new Handler(Looper.getMainLooper()); static final int DARK = 0xff17181c, RAISED = 0xff26282e;

    static Drawable shape(int color, float round) { GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(round); GradientDrawable m = new GradientDrawable(); m.setColor(-1); m.setCornerRadius(round); return new RippleDrawable(android.content.res.ColorStateList.valueOf(0x33ffffff), g, m); }
    static Drawable own(Context c, String n) { try { Context mine = c.createPackageContext("io.github.roviandev.pixelsuite", Context.CONTEXT_IGNORE_SECURITY); return mine.getResources().getDrawable(mine.getResources().getIdentifier(n, "drawable", mine.getPackageName()), mine.getTheme()); } catch (Throwable t) { Health.caught(t); return null; } }

    static final OnTouchListener PRESS = new OnTouchListener() { @Override public boolean onTouch(View v, MotionEvent e) { int a = e.getActionMasked(); if (a == MotionEvent.ACTION_DOWN) { v.animate().cancel(); v.animate().scaleX(0.88f).scaleY(0.88f).setStartDelay(0).setDuration(120).setInterpolator(new android.view.animation.DecelerateInterpolator()).withEndAction(null).start(); } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) { v.animate().cancel(); v.animate().scaleX(1).scaleY(1).setStartDelay(0).setDuration(550).setInterpolator(PixelDesk.BLOOM).withEndAction(null).start(); } return false; } };

    private final PixelDesk desk; private final float d; private final Rect from, screen; private final RectF box = new RectF(), to = new RectF(), want = new RectF(); private final Panel panel; private final Grow grow = new Grow(); private boolean leaving;
    private DeskPick(PixelDesk desk, Context c, Rect from, Rect screen) { super(c); this.desk = desk; this.from = from; this.screen = new Rect(screen); d = c.getResources().getDisplayMetrics().density; panel = new Panel(c); setClickable(true); setOnClickListener(v -> leave()); }

    private final class Panel extends FrameLayout {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG); private float round = 30 * d;
        Panel(Context c) { super(c); setWillNotDraw(false); setClickable(true); setClipToOutline(true); setElevation(0); setOutlineProvider(new ViewOutlineProvider() { @Override public void getOutline(View v, Outline o) { o.setRoundRect(Math.round(box.left - to.left), Math.round(box.top - to.top), Math.round(box.right - to.left), Math.round(box.bottom - to.top), Math.min(round, Math.min(box.width(), box.height()) / 2)); } }); }
        @Override protected void onDraw(Canvas c) { paint.setColor(DARK); c.drawRect(box.left - to.left, box.top - to.top, box.right - to.left, box.bottom - to.top, paint); }
    }

    private final class Grow implements Choreographer.FrameCallback {
        float p, pv, q, qv; boolean on = true, running; long last, at; Runnable after; final ArrayList<View> parts = new ArrayList<View>();
        void go(boolean open) { on = open; at = SystemClock.uptimeMillis(); if (running) return; running = true; last = 0; Choreographer.getInstance().postFrameCallback(this); }
        @Override public void doFrame(long now) {
            float dt = last == 0 ? 1 / 120f : Math.min(0.034f, (now - last) / 1e9f); last = now; int n = Math.max(1, Math.round(dt / 0.002f)); float s = dt / n;
            for (int i = 0; i < n; i++) { float kp = on ? 280 : 520, zp = on ? 0.78f : 1, kq = on ? 230 : 480, zq = on ? 0.74f : 1, goal = on ? 1 : 0; if (on || q < 0.85f || p < 0.999f) { pv += (-kp * (p - goal) - 2 * zp * (float) Math.sqrt(kp) * pv) * s; p += pv * s; } if (!on || p > 0.12f || q > 0.001f) { qv += (-kq * (q - goal) - 2 * zq * (float) Math.sqrt(kq) * qv) * s; q += qv * s; } }
            boolean still = Math.abs(p - (on ? 1 : 0)) < 0.002f && Math.abs(q - (on ? 1 : 0)) < 0.002f && Math.abs(pv) < 0.02f && Math.abs(qv) < 0.02f; if (still) { p = q = on ? 1 : 0; pv = qv = 0; }
            boolean settled = shape(SystemClock.uptimeMillis() - at); if (still && settled) { running = false; if (after != null) { Runnable r = after; after = null; r.run(); } return; } Choreographer.getInstance().postFrameCallback(this);
        }
    }
    private static float mix(float a, float b, float t) { return a + (b - a) * t; }
    private static float ease(float t) { t = Math.max(0, Math.min(1, t)); return t * t * (3 - 2 * t); }
    private static float back(float t) { t = Math.max(0, Math.min(1, t)) - 1; return 1 + 2.2f * t * t * t + 1.2f * t * t; }
    private float seen = 0;
    private boolean shape(long since) {
        float p = Math.max(0, grow.p), q = Math.max(0, grow.q); box.set(mix(from.left, to.left, p), mix(from.top, to.top, q), mix(from.right, to.right, p), mix(from.bottom, to.bottom, q)); panel.round = mix(12 * d, 30 * d, Math.min(1, p)); panel.setAlpha(ease(Math.max(p, q) / 0.2f)); float shade = Math.min(1, Math.max(p, q)); setBackgroundColor(Math.round(0xa6 * shade) << 24); panel.invalidateOutline(); panel.invalidate(); boolean done = true;
        for (int i = 0; i < grow.parts.size(); i++) { View v = grow.parts.get(i); float e; if (grow.on) { e = (since - 70 - i * 16) / 240f; if (e < 1) done = false; } else e = Math.min(1, Math.min(p, q) / 0.6f); float a = ease(e / 0.6f), k = grow.on ? mix(0.6f, 1, back(e)) : 1; if (grow.on && v.getAlpha() >= 1 && v.getScaleX() == 1 && e >= 1) continue; v.setAlpha(a); v.setScaleX(k); v.setScaleY(k); }
        if (move != null) done = false; return done;
    }
    private android.animation.ValueAnimator move;

    private void resize(final RectF next) {
        if (next.equals(want)) return; want.set(next); if (move != null) move.cancel(); final RectF a = new RectF(to); final android.animation.ValueAnimator v = android.animation.ValueAnimator.ofFloat(0, 1); move = v; v.setDuration(420); v.setInterpolator(new android.view.animation.PathInterpolator(0.2f, 0.9f, 0.1f, 1f)); desk.quick();
        v.addUpdateListener(x -> { float t = (Float) x.getAnimatedValue(); to.set(mix(a.left, next.left, t), mix(a.top, next.top, t), mix(a.right, next.right, t), mix(a.bottom, next.bottom, t)); LayoutParams lp = (LayoutParams) panel.getLayoutParams(); int top = Math.round(to.top), tall = Math.round(to.height()); if (lp.topMargin != top || lp.height != tall) { lp.topMargin = top; lp.height = tall; panel.setLayoutParams(lp); } shape(Long.MAX_VALUE / 4); });
        v.addListener(new android.animation.AnimatorListenerAdapter() { @Override public void onAnimationEnd(android.animation.Animator x) { if (move == v) move = null; } }); v.start();
    }
    private void place(RectF at) { to.set(at); want.set(at); LayoutParams lp = new LayoutParams(Math.round(at.width()), Math.round(at.height())); lp.leftMargin = Math.round(at.left); lp.topMargin = Math.round(at.top); addView(panel, lp); shape(0); grow.go(true); }

    void leave() { if (leaving) return; leaving = true; keys(false); desk.unpick(this); desk.quick(); setClickable(false); grow.after = () -> { if (getParent() != null) ((ViewGroup) getParent()).removeView(DeskPick.this); }; grow.go(false); }

    void gone() { leaving = true; keys(false); MAIN.post(() -> { if (getParent() != null) ((ViewGroup) getParent()).removeView(DeskPick.this); }); }
    @Override public boolean dispatchKeyEvent(KeyEvent e) { if (e.getKeyCode() == KeyEvent.KEYCODE_BACK) { if (e.getAction() == KeyEvent.ACTION_UP) backed(); return true; } return super.dispatchKeyEvent(e); }

    void backed() { if (leaving) return; if (ask != null) ask.leave(); else if (search != null && search.length() > 0) search.setText(""); else if (search != null && search.hasFocus()) keys(false); else leave(); }

    static DeskPick sets(PixelDesk desk, final Context c, Rect at, Rect screen, List<DeskSets.One> all, int now, final Sets to) {
        float dp = c.getResources().getDisplayMetrics().density; int under = Math.round(at.bottom + 8 * dp); final DeskPick p = new DeskPick(desk, c, new Rect(at.left, under, at.right, under + Math.round(6 * dp)), screen); float d = p.d; int in = Math.round(8 * d), tall = Math.round(52 * d); LinearLayout list = new LinearLayout(c); list.setOrientation(LinearLayout.VERTICAL); list.setPadding(in, in, in, in); float wide = 0; final ArrayList<ImageView> spots = new ArrayList<ImageView>(); final ArrayList<String> names = new ArrayList<String>();
        for (final DeskSets.One o : all) {
            final boolean on = o.id == now; LinearLayout row = new LinearLayout(c); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(Math.round(12 * d), 0, Math.round((on ? 6 : 14) * d), 0); row.setBackground(shape(on ? 0x24ffffff : 0, 18 * d));
            ImageView mark = new ImageView(c); mark.setImageDrawable(own(c, "ic_ps_x_desk_done")); mark.setVisibility(on ? VISIBLE : INVISIBLE); row.addView(mark, new LinearLayout.LayoutParams(Math.round(20 * d), Math.round(20 * d)));
            TextView t = text(c, "", 15.5f, on ? 0xffffffff : 0xe6ffffff); t.setText(DeskSets.title(o)); t.setEllipsize(TextUtils.TruncateAt.END); if (on) t.setTypeface(Typeface.create("google-sans-text", Typeface.BOLD)); t.setPadding(Math.round(12 * d), 0, Math.round(12 * d), 0); row.addView(t, new LinearLayout.LayoutParams(0, -2, 1)); float need = t.getPaint().measureText(t.getText().toString());
            for (String app : PixelDesk.Panels.parse(android.provider.Settings.Secure.getString(c.getContentResolver(), DeskSets.key(PixelDesk.Panels.KEY, o.id)), 1).values()) { ImageView i = new ImageView(c); i.setAlpha(0f); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(Math.round(22 * d), Math.round(22 * d)); l.leftMargin = Math.round(4 * d); row.addView(i, l); spots.add(i); names.add(app); need += 26 * d; }
            if (on) { ImageView pen = new ImageView(c); pen.setImageDrawable(own(c, "ic_ps_x_desk_pen")); int pad = Math.round(9 * d); pen.setPadding(pad, pad, pad, pad); pen.setBackground(shape(0, 18 * d)); pen.setContentDescription(I18n.cs("Rename")); pen.setOnTouchListener(PRESS); pen.setOnClickListener(v -> { if (p.leaving) return; Haptics.tick(c); p.leave(); to.rename(); }); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(Math.round(38 * d), Math.round(38 * d)); l.leftMargin = Math.round(4 * d); row.addView(pen, l); need += 36 * d; }
            wide = Math.max(wide, need); row.setOnTouchListener(PRESS); row.setOnClickListener(v -> { if (p.leaving) return; if (!on) Haptics.tick(c); p.leave(); if (!on) to.chosen(o.id); }); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, tall); if (o != all.get(0)) l.topMargin = Math.round(2 * d); list.addView(row, l); p.grow.parts.add(row);
        }
        float h = all.size() * (tall + 2 * d) + 2 * in;
        if (all.size() < DeskSets.MOST) { LinearLayout plus = new LinearLayout(c); plus.setGravity(Gravity.CENTER); plus.setBackground(shape(RAISED, 18 * d)); ImageView i = new ImageView(c); i.setImageDrawable(own(c, "ic_ps_x_desk_add")); plus.addView(i, new LinearLayout.LayoutParams(Math.round(22 * d), Math.round(22 * d))); TextView t = text(c, "New set", 15, 0xf2ffffff); t.setPadding(Math.round(10 * d), 0, Math.round(4 * d), 0); plus.addView(t); plus.setOnTouchListener(PRESS); plus.setOnClickListener(v -> { if (p.leaving) return; Haptics.tick(c); p.leave(); to.fresh(); }); LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(-1, Math.round(48 * d)); l.topMargin = Math.round(8 * d); list.addView(plus, l); p.grow.parts.add(plus); h += 56 * d; }
        float w = Math.min(screen.width() - 32 * d, Math.max(256 * d, wide + 78 * d)), x = Math.max(16 * d, Math.min(screen.width() - w - 16 * d, at.exactCenterX() - w / 2)), y = under; h = Math.min(h, screen.height() - y - 28 * d);
        ScrollView scroll = new ScrollView(c); scroll.setVerticalScrollBarEnabled(false); scroll.addView(list, new LayoutParams(-1, -2)); p.panel.addView(scroll, new LayoutParams(Math.round(w), Math.round(h))); p.place(new RectF(x, y, x + w, y + h));
        Bg.handler().post(new Guarded() { @Override void go() { PackageManager pm = c.getPackageManager(); for (int n = 0; n < spots.size(); n++) { final ImageView i = spots.get(n); final Drawable a; try { a = pm.getApplicationIcon(names.get(n)); } catch (PackageManager.NameNotFoundException gone) { MAIN.post(() -> i.setVisibility(GONE)); continue; } MAIN.post(() -> { i.setImageDrawable(a); i.animate().alpha(1).setDuration(180).start(); }); } } }); return p;
    }

    static DeskPick menu(PixelDesk desk, Context c, Rect at, Rect screen, String[] names, String[] icons, final Choice choice) {
        final DeskPick p = new DeskPick(desk, c, at, screen); float d = p.d; LinearLayout list = new LinearLayout(c); list.setOrientation(LinearLayout.VERTICAL); int in = Math.round(8 * d); list.setPadding(in, in, in, in); float wide = 0;
        for (int i = 0; i < names.length; i++) {
            final int n = i; LinearLayout row = new LinearLayout(c); row.setGravity(Gravity.CENTER_VERTICAL); row.setPadding(Math.round(14 * d), 0, Math.round(20 * d), 0); row.setBackground(shape(0, 18 * d)); ImageView icon = new ImageView(c); icon.setImageDrawable(own(c, icons[i])); row.addView(icon, new LinearLayout.LayoutParams(Math.round(22 * d), Math.round(22 * d)));
            TextView t = text(c, names[i], 15.5f, 0xf2ffffff); t.setPadding(Math.round(14 * d), 0, 0, 0); row.addView(t); wide = Math.max(wide, t.getPaint().measureText(t.getText().toString())); row.setOnTouchListener(PRESS); row.setOnClickListener(v -> { Haptics.tick(v.getContext()); p.leave(); choice.chosen(n); }); list.addView(row, new LinearLayout.LayoutParams(-1, Math.round(50 * d))); p.grow.parts.add(row);
        }
        float w = Math.max(188 * d, wide + 86 * d), h = names.length * 50 * d + 16 * d, x = Math.max(16 * d, Math.min(screen.width() - w - 16 * d, at.exactCenterX() - w / 2)), y = at.top - h - 12 * d; if (y < 40 * d) y = Math.min(screen.height() - h - 24 * d, at.top + 24 * d); if (screen.width() > screen.height()) { x = at.left - w - 12 * d; y = Math.max(16 * d, Math.min(screen.height() - h - 16 * d, at.exactCenterY() - h / 2)); }
        p.panel.addView(list, new LayoutParams(Math.round(w), Math.round(h))); p.place(new RectF(x, y, x + w, y + h)); return p;
    }
    private static TextView text(Context c, String s, float size, int color) { TextView t = new TextView(c); t.setText(I18n.cs(s)); t.setTextSize(size); t.setTextColor(color); t.setSingleLine(); t.setTypeface(Typeface.create("google-sans-text", Typeface.NORMAL)); return t; }

    private EditText search; private ImageView clear; private Grid grid; private ScrollView scroll; private Added added; private TextView none; private final ArrayList<Entry> all = new ArrayList<Entry>(); private float tallest;
    private static final class Entry { PixelDesk.App app; ResolveInfo from; String plain; View cell; ImageView icon; int rank; }
    static DeskPick apps(PixelDesk desk, final Context c, Rect at, Rect screen, final HashSet<String> taken, Added added) {
        final DeskPick p = new DeskPick(desk, c, at, screen); p.added = added; float d = p.d; int in = Math.round(14 * d); float w = Math.min(screen.width() - 32 * d, 640 * d), h = screen.height() * 0.66f, x = (screen.width() - w) / 2, y = (screen.height() - h) / 2; p.tallest = h;
        LinearLayout pill = new LinearLayout(c); pill.setGravity(Gravity.CENTER_VERTICAL); pill.setBackground(shape(RAISED, 24 * d)); pill.setPadding(Math.round(16 * d), 0, Math.round(8 * d), 0); ImageView glass = new ImageView(c); glass.setImageDrawable(own(c, "ic_ps_x_desk_search")); pill.addView(glass, new LinearLayout.LayoutParams(Math.round(20 * d), Math.round(20 * d)));
        final EditText e = new EditText(c) { @Override public boolean onKeyPreIme(int code, KeyEvent k) { if (code == KeyEvent.KEYCODE_BACK && k.getAction() == KeyEvent.ACTION_UP) { p.keys(false); return true; } return super.onKeyPreIme(code, k); } }; p.search = e;
        e.setBackground(null); e.setHint(I18n.cs("Search apps")); e.setHintTextColor(0x99ffffff); e.setTextColor(0xffffffff); e.setTextSize(16); e.setSingleLine(); e.setTypeface(Typeface.create("google-sans-text", Typeface.NORMAL)); e.setPadding(Math.round(12 * d), 0, Math.round(8 * d), 0); e.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS); e.setImeOptions(EditorInfo.IME_ACTION_GO | EditorInfo.IME_FLAG_NO_EXTRACT_UI); e.setShowSoftInputOnFocus(true); e.setFocusable(false); pill.addView(e, new LinearLayout.LayoutParams(0, -1, 1));
        p.clear = new ImageView(c); p.clear.setImageDrawable(own(c, "ic_ps_x_desk_close")); int pad = Math.round(9 * d); p.clear.setPadding(pad, pad, pad, pad); p.clear.setBackground(shape(0, 18 * d)); p.clear.setContentDescription(I18n.cs("Clear")); p.clear.setVisibility(INVISIBLE); p.clear.setOnTouchListener(PRESS); p.clear.setOnClickListener(v -> e.setText("")); pill.addView(p.clear, new LinearLayout.LayoutParams(Math.round(36 * d), Math.round(36 * d)));
        OnClickListener write = v -> p.keys(true); pill.setOnClickListener(write); e.setOnClickListener(write);
        LayoutParams top = new LayoutParams(-1, Math.round(48 * d)); top.leftMargin = top.rightMargin = top.topMargin = in; p.grow.parts.add(pill);
        p.scroll = new ScrollView(c); p.scroll.setVerticalScrollBarEnabled(false); p.scroll.setClipToPadding(false); p.scroll.setPadding(in, Math.round(76 * d), in, in); p.grid = new Grid(c, screen.width() > screen.height() ? 8 : 4, d); p.scroll.addView(p.grid, new LayoutParams(-1, -2)); p.panel.addView(p.scroll, new LayoutParams(-1, -1));
        View shade = new View(c); GradientDrawable fade = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{DARK, DARK, DARK & 0xffffff}); shade.setBackground(fade); p.panel.addView(shade, new LayoutParams(-1, Math.round(84 * d))); p.panel.addView(pill, top);
        p.none = text(c, "No app found", 15, 0x99ffffff); p.none.setGravity(Gravity.CENTER); p.none.setAlpha(0); LayoutParams mid = new LayoutParams(-1, Math.round(60 * d)); mid.topMargin = Math.round(96 * d); p.panel.addView(p.none, mid);
        e.addTextChangedListener(new TextWatcher() { @Override public void beforeTextChanged(CharSequence s, int a, int b, int n) { } @Override public void onTextChanged(CharSequence s, int a, int b, int n) { } @Override public void afterTextChanged(Editable s) { p.filter(); } });
        e.setOnEditorActionListener((v, action, k) -> { ArrayList<Entry> now = p.found(); if (!now.isEmpty() && e.length() > 0) p.add(now.get(0), false); return true; });
        p.setOnApplyWindowInsetsListener((v, i) -> { p.keyboard(i); return i; }); p.place(new RectF(x, y, x + w, y + h)); p.load(taken); return p;
    }
    private void keyboard(android.view.WindowInsets i) {
        if (search == null || leaving) return; int up = 0; try { Object n = Xp.callMethod(i, "getInsets", 8); up = ((Number) Xp.getObjectField(n, "bottom")).intValue(); } catch (Throwable t) { Health.caught(t); } float w = to.width(), x = (screen.width() - w) / 2;
        if (up > 0) { float top = 48 * d, low = screen.height() - up - 12 * d; resize(new RectF(x, top, x + w, Math.min(top + tallest, low))); } else { float y = (screen.height() - tallest) / 2; resize(new RectF(x, y, x + w, y + tallest)); }
    }

    private boolean writing;
    private void keys(boolean on) {
        if (search == null || on == writing || on && leaving) return; writing = on; final InputMethodManager m = (InputMethodManager) getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (on) { desk.typing(true); search.setFocusable(true); search.setFocusableInTouchMode(true); search.requestFocus(); final int[] tries = {0}; search.post(new Runnable() { @Override public void run() { if (!writing || leaving) return; if (!search.hasWindowFocus() && tries[0]++ < 30) { search.postDelayed(this, 16); return; } m.showSoftInput(search, 0); } }); }
        else { m.hideSoftInputFromWindow(getWindowToken(), 0); search.clearFocus(); search.setFocusable(false); final DeskPick me = this; MAIN.postDelayed(() -> { if (!writing) desk.typing(false); }, 60); }
    }
    private static String plain(String s) { return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).trim(); }

    private static volatile ArrayList<Entry> sReady; private static volatile boolean sWarm;
    static void warm(final Context c) { sWarm = true; Bg.handler().postDelayed(new Guarded() { @Override void go() { if (!sWarm || sReady != null) return; ArrayList<Entry> list = look(c); for (int i = 0; i < Math.min(28, list.size()) && sWarm; i++) picture(c, list.get(i)); if (sWarm) sReady = list; } }, 900); }
    static void cool() { sWarm = false; sReady = null; }
    private static ArrayList<Entry> look(Context c) {
        PackageManager pm = c.getPackageManager(); ArrayList<Entry> list = new ArrayList<Entry>(); HashSet<String> in = new HashSet<String>();
        for (ResolveInfo r : pm.queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)) { if (!in.add(r.activityInfo.packageName)) continue; Entry e = new Entry(); e.from = r; e.app = new PixelDesk.App(); e.app.app = r.activityInfo.packageName; e.app.intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(new ComponentName(e.app.app, r.activityInfo.name)); e.app.name = String.valueOf(r.loadLabel(pm)); e.plain = plain(e.app.name); list.add(e); }
        final java.text.Collator order = java.text.Collator.getInstance(); Collections.sort(list, new Comparator<Entry>() { @Override public int compare(Entry a, Entry b) { return order.compare(a.app.name, b.app.name); } }); return list;
    }
    private static void picture(Context c, Entry e) { if (e.app.icon == null) try { e.app.icon = e.from.loadIcon(c.getPackageManager()); } catch (Throwable t) { Health.caught(t); } }
    private void load(final HashSet<String> taken) {
        final Context c = getContext(); ArrayList<Entry> now = sReady; if (now != null) { fill(now, taken); rest(c); return; }
        new Thread(new Guarded() { @Override void go() { final ArrayList<Entry> list = look(c); for (int i = 0; i < Math.min(28, list.size()); i++) picture(c, list.get(i)); sReady = list; MAIN.post(new Guarded() { @Override void go() { if (leaving) return; fill(list, taken); rest(c); } }); } }, "PixelSuiteApps").start();
    }
    private void fill(ArrayList<Entry> list, HashSet<String> taken) {
        int n = 0; for (Entry e : list) { if (taken.contains(e.app.app)) continue; PixelDesk.App a = new PixelDesk.App(); a.app = e.app.app; a.intent = e.app.intent; a.name = e.app.name; a.icon = e.app.icon; Entry mine = new Entry(); mine.app = a; mine.from = e.from; mine.plain = e.plain; cell(mine); all.add(mine); if (n++ < 28) grow.parts.add(mine.cell); }
        grid.set(cells(all), false); if (search.length() > 0) filter(); if (grow.p > 0.3f) { shape(SystemClock.uptimeMillis() - grow.at); grow.at = SystemClock.uptimeMillis() - 60; grow.go(true); }
    }
    private void rest(final Context c) {
        final ArrayList<Entry> list = new ArrayList<Entry>(all); new Thread(new Guarded() { @Override void go() { for (final Entry e : list) { if (leaving) return; if (e.app.icon != null) continue; picture(c, e); MAIN.post(new Runnable() { @Override public void run() { e.icon.setImageDrawable(e.app.icon); e.icon.setAlpha(0f); e.icon.animate().alpha(1).setDuration(160).start(); } }); } } }, "PixelSuiteApps").start();
    }
    private void cell(final Entry e) {
        final Context c = getContext(); LinearLayout one = new LinearLayout(c); one.setOrientation(LinearLayout.VERTICAL); one.setGravity(Gravity.CENTER_HORIZONTAL); one.setPadding(0, Math.round(10 * d), 0, Math.round(10 * d)); one.setBackground(shape(0, 18 * d)); e.icon = new ImageView(c); e.icon.setImageDrawable(e.app.icon); one.addView(e.icon, new LinearLayout.LayoutParams(Math.round(50 * d), Math.round(50 * d))); TextView t = text(c, "", 12, 0xe6ffffff); t.setText(e.app.name); t.setEllipsize(TextUtils.TruncateAt.END); t.setGravity(Gravity.CENTER); t.setPadding(Math.round(4 * d), Math.round(6 * d), Math.round(4 * d), 0); one.addView(t, new LinearLayout.LayoutParams(-1, -2));
        one.setOnTouchListener(PRESS); one.setOnClickListener(v -> add(e, false)); one.setOnLongClickListener(v -> { v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS); ask(e); return true; }); e.cell = one;
    }
    private void add(Entry e, boolean pinned) { if (leaving) return; Haptics.tick(getContext()); picture(getContext(), e); leave(); added.added(e.app, pinned); }

    private DeskPick ask;
    private void ask(final Entry e) {
        if (ask != null || leaving) return; int[] at = new int[2]; e.icon.getLocationInWindow(at); int[] me = new int[2]; getLocationInWindow(me); Rect r = new Rect(at[0] - me[0], at[1] - me[1], at[0] - me[0] + e.icon.getWidth(), at[1] - me[1] + e.icon.getHeight());
        final DeskPick m = menu(desk, getContext(), r, screen, new String[]{"Pin", "Open"}, new String[]{"ic_ps_x_desk_pin", "ic_ps_x_desk_full"}, i -> add(e, i == 0)); ask = m; addView(m, new LayoutParams(-1, -1)); m.addOnAttachStateChangeListener(new OnAttachStateChangeListener() { @Override public void onViewAttachedToWindow(View v) { } @Override public void onViewDetachedFromWindow(View v) { if (ask == m) ask = null; } });
    }
    private static ArrayList<View> cells(List<Entry> list) { ArrayList<View> v = new ArrayList<View>(); for (Entry e : list) v.add(e.cell); return v; }
    private ArrayList<Entry> found() {
        String q = plain(search.getText().toString()); ArrayList<Entry> now = new ArrayList<Entry>(); if (q.isEmpty()) { now.addAll(all); return now; }
        for (Entry e : all) { e.rank = e.plain.startsWith(q) ? 0 : (" " + e.plain).contains(" " + q) ? 1 : e.plain.contains(q) ? 2 : letters(e.plain, q) ? 3 : q.length() > 3 && e.app.app.toLowerCase(Locale.ROOT).contains(q) ? 4 : 9; if (e.rank < 9) now.add(e); } Collections.sort(now, new Comparator<Entry>() { @Override public int compare(Entry a, Entry b) { return a.rank - b.rank; } }); return now;
    }

    private static boolean letters(String name, String q) { if (q.length() < 2) return false; StringBuilder b = new StringBuilder(); for (String w : name.split("[^\\p{L}\\p{N}]+")) if (!w.isEmpty()) b.append(w.charAt(0)); return b.toString().startsWith(q); }
    private void filter() {
        boolean any = search.length() > 0; if (any != (clear.getVisibility() == VISIBLE)) { clear.animate().cancel(); if (any) { clear.setVisibility(VISIBLE); clear.setAlpha(0f); clear.setScaleX(0.5f); clear.setScaleY(0.5f); clear.animate().alpha(1).scaleX(1).scaleY(1).setDuration(420).setInterpolator(PixelDesk.BLOOM).withEndAction(null).start(); } else clear.animate().alpha(0).scaleX(0.5f).scaleY(0.5f).setDuration(120).setInterpolator(null).withEndAction(() -> clear.setVisibility(INVISIBLE)).start(); }
        ArrayList<Entry> now = found(); desk.quick(); if (scroll.getScrollY() != 0) scroll.scrollTo(0, 0); grid.set(cells(now), true); none.animate().alpha(now.isEmpty() && !all.isEmpty() ? 1 : 0).setDuration(140).start();
    }

    private static final class Grid extends ViewGroup {
        private final int columns; private final float d; private ArrayList<View> now = new ArrayList<View>(); private int cell, tall;
        Grid(Context c, int columns, float d) { super(c); this.columns = columns; this.d = d; setClipChildren(false); }
        void set(ArrayList<View> next, boolean move) {
            HashSet<View> stay = new HashSet<View>(next), had = new HashSet<View>(now);
            for (final View v : now) if (!stay.contains(v)) { v.animate().cancel(); if (move && near(v)) v.animate().alpha(0).scaleX(0.7f).scaleY(0.7f).setStartDelay(0).setDuration(130).setInterpolator(null).withEndAction(new Runnable() { @Override public void run() { v.setVisibility(INVISIBLE); } }).start(); else { v.setAlpha(0); v.setVisibility(INVISIBLE); } v.setClickable(false); }
            for (View v : next) if (v.getParent() == null) addView(v); java.util.HashMap<View, float[]> old = new java.util.HashMap<View, float[]>(); if (move) for (View v : next) if (had.contains(v)) old.put(v, new float[]{v.getLeft() + v.getTranslationX(), v.getTop() + v.getTranslationY()}); now = next; for (int i = 0; i < next.size(); i++) next.get(i).setTag(i);
            for (View v : next) { v.setClickable(true); if (v.getVisibility() != VISIBLE) v.setVisibility(VISIBLE); }
            if (move && cell > 0) for (int i = 0; i < next.size(); i++) {
                View v = next.get(i); int x = i % columns * cell, y = i / columns * tall; v.layout(x, y, x + cell, y + tall); float[] from = old.get(v); v.animate().cancel();
                if (from != null) { if (i < columns * 9) { v.setTranslationX(from[0] - x); v.setTranslationY(from[1] - y); v.animate().translationX(0).translationY(0).alpha(1).scaleX(1).scaleY(1).setStartDelay(0).setDuration(480).setInterpolator(PixelDesk.BLOOM).withEndAction(null).start(); } else rest(v); }
                else if (i < columns * 9) { v.setTranslationX(0); v.setTranslationY(0); v.setAlpha(0); v.setScaleX(0.7f); v.setScaleY(0.7f); v.animate().alpha(1).scaleX(1).scaleY(1).setStartDelay(40 + i * 8).setDuration(460).setInterpolator(PixelDesk.BLOOM).withEndAction(null).start(); } else rest(v);
            }
            requestLayout();
        }
        private static void rest(View v) { v.setTranslationX(0); v.setTranslationY(0); v.setAlpha(1); v.setScaleX(1); v.setScaleY(1); }
        private boolean near(View v) { return v.getTag() instanceof Integer && (Integer) v.getTag() < columns * 9; }
        @Override protected void onMeasure(int w, int h) { int wide = MeasureSpec.getSize(w); cell = wide / columns; tall = 0; for (int i = 0; i < getChildCount(); i++) { View v = getChildAt(i); v.measure(MeasureSpec.makeMeasureSpec(cell, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)); tall = Math.max(tall, v.getMeasuredHeight()); } setMeasuredDimension(wide, (now.size() + columns - 1) / columns * tall); }
        @Override protected void onLayout(boolean changed, int l, int t, int r, int b) { for (int i = 0; i < now.size(); i++) { int x = i % columns * cell, y = i / columns * tall; now.get(i).layout(x, y, x + cell, y + tall); } }
    }
}
