package io.github.pixelsuite;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.SystemClock;
import android.text.InputType;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONObject;

final class JoinBloom {
    static final int WHERE = 0, PLANS = 1, UNLOCK = 2, EMAIL = 3, CODE = 4, UPGRADE = 5, OWN = 6, PATREON = 0, COFFEE = 1;
    private static final String HEALTH = "JoinBloom";
    private final Activity a; private final float d; private final boolean dark, black; private final int ink, muted; private final Dialog dialog; private final Stage stage;
    private int step, where; private boolean busy, gone;   private final java.util.ArrayDeque<int[]> trail = new java.util.ArrayDeque<int[]>(); private String mail = "", code = "", message = ""; private long again; private Runnable after;

    static void open(Activity a, View from, int step) { if (a == null || a.isFinishing() || a.isDestroyed()) return; try { new JoinBloom(a, from, step); Health.solved(HEALTH, "Panel"); } catch (Throwable t) { Health.problem(HEALTH, "Panel", "The page to join or sign in doesn't open: " + t); } }

    static final class Offer {
        String monthly = "5", yearly = "50", monthlyUrl, yearlyUrl; int months = 12; final int where;   boolean year;
        Offer(int where) { this.where = where; year = where == COFFEE; monthlyUrl = where == PATREON ? "https://www.patreon.com/checkout/RovianDev?rid=29923672" : "https://buymeacoffee.com/roviandev/membership"; yearlyUrl = where == PATREON ? monthlyUrl + "&cadence=12" : monthlyUrl; }

        float full() { return number(monthly) * months; }
        int percent() { return full() <= 0 ? 0 : Math.round((1 - number(yearly) / full()) * 100); }
        int free() { return number(monthly) <= 0 ? 0 : (int) Math.floor((full() - number(yearly)) / number(monthly) + .01f); }
    }
    private static float number(String s) { try { return Float.parseFloat(s); } catch (Exception e) { return 0; } }
    private static String money(float v) { return v == Math.round(v) ? "$" + Math.round(v) : "$" + String.format(java.util.Locale.ROOT, "%.2f", v); }
    static Offer offer(Context c, int where) {
        Offer o = new Offer(where); try { JSONObject all = new JSONObject(PatronAccess.prefs(c).getString("plans", "{}")).optJSONObject(where == PATREON ? "patreon" : "coffee"); if (all != null) { JSONObject m = all.getJSONObject("monthly"), y = all.optJSONObject("yearly"); if (mine(m.getString("url"), where) && number(m.getString("price")) > 0) { o.monthly = m.getString("price"); o.monthlyUrl = m.getString("url"); } if (o.year = y != null && mine(y.getString("url"), where) && number(y.getString("price")) > 0) { o.yearly = y.getString("price"); o.yearlyUrl = y.getString("url"); } } } catch (Exception old) { } return o;
    }

    static Offer upgrade(Context c) {
        Offer o = offer(c, PATREON); o.months = 13; try { JSONObject u = new JSONObject(PatronAccess.prefs(c).getString("plans", "{}")).getJSONObject("upgrade"); int m = u.getInt("months"); if (mine(u.getString("url"), PATREON) && number(u.getString("price")) > 0 && m >= 12 && m <= 24) { o.yearly = u.getString("price"); o.yearlyUrl = u.getString("url"); o.months = m; } } catch (Exception old) { } return o;
    }
    private static boolean mine(String url, int where) { Uri u = Uri.parse(url); String h = u.getHost(), p = u.getPath(); return "https".equals(u.getScheme()) && h != null && p != null && p.toLowerCase(java.util.Locale.ROOT).contains("/roviandev") && (where == PATREON ? h.equals("www.patreon.com") || h.equals("patreon.com") : h.equals("buymeacoffee.com") || h.equals("www.buymeacoffee.com")); }

    private static String bad(JSONObject all) {
        for (int where : new int[]{PATREON, COFFEE}) { String name = where == PATREON ? "patreon" : "coffee"; JSONObject site = all.optJSONObject(name); if (site == null) return name + " is missing"; for (String plan : new String[]{"monthly", "yearly"}) { JSONObject one = site.optJSONObject(plan); if (one == null) { if (where == PATREON && "yearly".equals(plan)) continue; return name + " has no " + plan + " plan"; } if (!mine(one.optString("url"), where)) return name + " " + plan + " leads to another page"; if (number(one.optString("price")) <= 0) return name + " " + plan + " has no price"; } } return null;
    }
    private static long sAsked;
    static void fetch(Context context, Runnable changed) {
        if (sAsked != 0 && SystemClock.elapsedRealtime() - sAsked < 600000) return; final Context c = context.getApplicationContext();
        new Thread(() -> { try { String got = PatronAccess.post("/plans", new JSONObject()).toString(); sAsked = SystemClock.elapsedRealtime(); if (!got.equals(PatronAccess.prefs(c).getString("plans", ""))) { PatronAccess.prefs(c).edit().putString("plans", got).apply(); new android.os.Handler(android.os.Looper.getMainLooper()).post(changed); } String bad = bad(new JSONObject(got)); if (bad == null) Health.solved(HEALTH, "Plans"); else Health.problem(HEALTH, "Plans", "The plans that came from the server can't be used: " + bad); } catch (Exception offline) { if (!PatronAccess.offline(c)) Health.trace(HEALTH, "prices as built in: " + offline.getMessage()); } }, "Plans").start();
    }

    private JoinBloom(Activity activity, View from, int first) {
        a = activity; d = a.getResources().getDisplayMetrics().density; dark = FrostedSurface.dark(a); black = AppSurfaces.active(a); ink = dark ? 0xfff3f1f6 : 0xff1d1c22; muted = dark ? 0xffb7b6be : 0xff5f5e67; step = first; where = first == EMAIL || first == OWN ? COFFEE : PATREON;
        JoinMarks.prepare();
        dialog = new Dialog(a, android.R.style.Theme_Translucent_NoTitleBar) { @Override public void onBackPressed() { back(); } @Override public void cancel() { back(); } };
        stage = new Stage(a, from); dialog.setContentView(stage, new ViewGroup.LayoutParams(-1, -1)); Window w = dialog.getWindow();
        w.setBackgroundDrawable(new ColorDrawable(0)); w.setWindowAnimations(0); w.setLayout(-1, -1); w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN); WindowManager.LayoutParams lp = w.getAttributes(); lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES; w.setAttributes(lp); w.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS | WindowManager.LayoutParams.FLAG_TRANSLUCENT_NAVIGATION); w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS); w.setStatusBarColor(0); w.setNavigationBarColor(0); clearBars(w); AppBars.like(a, w); w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND); ToastMotion.watchWindow(w); full(w);
        haze = FrostedSurface.blurEnabled(a) && !black && android.os.Build.VERSION.SDK_INT >= 31;
        dialog.setOnDismissListener(x -> { gone = true; stage.stop(); Runnable r = after; after = null; if (r != null) r.run(); }); show(false, null); dialog.show(); if (!PatronAccess.loggedIn(a)) PatronAccess.alive(a, () -> { if (!gone && !a.isDestroyed() && step == OWN && !busy) { step = EMAIL; show(true, null); } }); fetch(a, () -> { if (!gone && !a.isDestroyed() && (step == WHERE || step == PLANS || step == UPGRADE)) show(false, null); });
    }

    private boolean haze; private float hazed; private static java.lang.reflect.Method sBlur, sEffect;

    private void haze(float much) {
        if (!haze || Math.abs(much - hazed) < .004f && (much > 0) == (hazed > 0)) return; hazed = much;
        try {
            Class<?> effect = Class.forName("android.graphics.RenderEffect"); if (sBlur == null) { sEffect = View.class.getMethod("setRenderEffect", effect); sBlur = effect.getMethod("createBlurEffect", float.class, float.class, Shader.TileMode.class); }
            View page = a.findViewById(android.R.id.content); float r = d * 15 * much; sEffect.invoke(page, r < .5f ? null : sBlur.invoke(null, r, r, Shader.TileMode.CLAMP));
        } catch (Throwable t) { haze = false; Health.problem("JoinBloom", "Panel", "The page behind doesn't blur: " + t); }
    }

    static void clearBars(Window w) { for (String n : new String[]{"setStatusBarContrastEnforced", "setNavigationBarContrastEnforced"}) try { Window.class.getMethod(n, boolean.class).invoke(w, false); } catch (Throwable old) { } }

    static void noSquare(View v) { v.setDefaultFocusHighlightEnabled(false); if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) noSquare(((ViewGroup) v).getChildAt(i)); }
    private void full(Window w) { try { float best = 0; Display screen = a.getWindowManager().getDefaultDisplay(); Display.Mode mode = screen.getMode(); if (mode != null) for (Display.Mode m : screen.getSupportedModes()) if (m.getPhysicalWidth() == mode.getPhysicalWidth()) best = Math.max(best, m.getRefreshRate()); WindowManager.LayoutParams lp = w.getAttributes(); lp.preferredRefreshRate = best; PixelCrop.smooth(lp); w.setAttributes(lp); } catch (Throwable t) { Health.caught(t); } }
    private static java.lang.reflect.Method sRate; private static boolean sNoRate;
    static void swift(View v) { if (sNoRate) return; try { if (sRate == null) sRate = View.class.getMethod("setRequestedFrameRate", float.class); sRate.invoke(v, -4f); } catch (Throwable older) { sNoRate = true; } }
    private int dp(float v) { return Math.round(v * d); }
    private void close(Runnable then) { if (gone || stage.closing) return; after = then; hideKeys(); stage.close(); }
    private void back() {
        if (stage.closing && stage.outside && !trail.isEmpty()) Health.problem(HEALTH, "Back", "Going back closed the whole panel instead of showing the page before");
        if (gone || stage.closing || busy) return; int[] was = trail.pollLast(); if (was == null) { close(null); return; }
        hideKeys(); message = ""; step = was[0]; where = was[1]; show(true, null); Health.solved(HEALTH, "Back");
    }
    private void go(int next, int place) { hideKeys(); if (next != step || place != where) trail.addLast(new int[]{step, where}); step = next; where = place; show(true, null); }
    private void hideKeys() { View f = stage.findFocus(); if (f != null) { ((InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(f.getWindowToken(), 0); f.clearFocus(); } }

    private EditText field; private TextView resend;
    private void show(boolean moves, View from) {
        field = null; resend = null; LinearLayout page = new LinearLayout(a); page.setOrientation(1); page.setPadding(dp(22), dp(22), dp(22), dp(20)); page.setClipToPadding(false); page.setClipChildren(false);
        if (step == WHERE || step == UNLOCK) places(page); else if (step == PLANS) plans(page); else if (step == UPGRADE) upgrade(page); else if (step == OWN) own(page); else sign(page); stage.page(page, moves, from, where == PATREON ? GRAY : YELLOW);
    }
    private static final int GRAY = 0xff9a9aa4, YELLOW = 0xffffdd00;

    private TextView words(LinearLayout to, String s, float size, int color, boolean strong, int top) { TextView t = new TextView(a); t.setText(I18n.cs(s)); t.setTextSize(size); t.setTextColor(color); t.setTypeface(strong ? I18n.medium() : Typeface.create("sans-serif", 0)); t.setGravity(Gravity.CENTER); t.setLineSpacing(0, 1.08f); t.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_BALANCED); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(top); to.addView(t, lp); return t; }
    private void link(LinearLayout to, String s, Runnable r) { TextView t = words(to, s, 14.5f, ink, true, 8); t.setGravity(Gravity.CENTER); t.setMinHeight(dp(46)); GradientDrawable mask = new GradientDrawable(); mask.setColor(-1); mask.setCornerRadius(dp(23)); t.setBackground(new RippleDrawable(ColorStateList.valueOf(dark ? 0x26ffffff : 0x18000000), null, mask)); t.setOnClickListener(v -> { if (!busy) r.run(); }); }
    private Drawable brand(int which, int color) { Drawable g = a.getResources().getDrawable(a.getResources().getIdentifier(which == PATREON ? "brand_patreon" : "brand_coffee", "drawable", a.getPackageName()), a.getTheme()).mutate(); if (color != 0) g.setTint(color); return g; }

    private void places(LinearLayout page) {
        boolean sign = step == UNLOCK; words(page, sign ? "Where did you join?" : "Unlock Pixel Suite", 22, ink, true, 0); words(page, sign ? "Sign in the same way, and everything unlocks." : "Both unlock everything. Choose where you'd like to join.", 14.5f, muted, false, 7);
        LinearLayout row = new LinearLayout(a); row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); row.setClipChildren(false); row.setClipToPadding(false); row.setTag("parts"); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(168)); lp.topMargin = dp(20); page.addView(row, lp);
        for (int i = 0; i < 2; i++) { final int which = i == 0 ? COFFEE : PATREON; final Pill p = new Pill(which); LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(0, -1, 1); if (i == 1) at.leftMargin = dp(12); row.addView(p, at); p.setOnClickListener(v -> { if (busy) return; if (!sign) go(PLANS, which); else if (which == COFFEE) go(member(a), COFFEE); else close(() -> PatronPaper.login(a)); }); }
        if (!sign) link(page, "Already a member? Unlock", () -> go(UNLOCK, where)); else words(page, "", 4, muted, false, 0);
    }

    private void plans(LinearLayout page) {
        final Offer o = offer(a, where); LinearLayout head = new LinearLayout(a); head.setGravity(Gravity.CENTER); ImageView mark = new ImageView(a); mark.setImageDrawable(brand(where, where == PATREON ? ink : dark ? YELLOW : 0xff1d1c22)); LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(dp(20), dp(22)); ml.setMarginEnd(dp(9)); head.addView(mark, ml); TextView name = new TextView(a); name.setText(where == PATREON ? "Patreon" : "Buy Me a Coffee"); name.setTextSize(15); name.setTextColor(muted); name.setTypeface(I18n.medium()); head.addView(name); page.addView(head, new LinearLayout.LayoutParams(-1, dp(26)));
        words(page, o.year ? "Choose your plan" : "One plan, everything unlocked", 22, ink, true, 6); if (o.year) { Year year = new Year(o); LinearLayout.LayoutParams yl = new LinearLayout.LayoutParams(-1, dp(146)); yl.topMargin = dp(24); page.addView(year, yl); year.setOnClickListener(v -> buy(o.yearlyUrl)); } Month month = new Month(o); LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-1, dp(82)); nl.topMargin = dp(o.year ? 12 : 24); page.addView(month, nl); month.setOnClickListener(v -> buy(o.monthlyUrl));
        if (!o.year && where == PATREON) { Offer c = offer(a, COFFEE); if (c.year) { TextView t = words(page, I18n.t("Prefer to pay yearly? {0} a year on Buy Me a Coffee").replace("{0}", money(number(c.yearly))), 14.5f, ink, true, 12); t.setMinHeight(dp(46)); t.setGravity(Gravity.CENTER); GradientDrawable mask = new GradientDrawable(); mask.setColor(-1); mask.setCornerRadius(dp(23)); t.setBackground(new RippleDrawable(ColorStateList.valueOf(dark ? 0x26ffffff : 0x18000000), null, mask)); t.setOnClickListener(v -> { if (busy) return; go(PLANS, COFFEE); }); } }
        if (where == COFFEE) words(page, "On the page, tap Join and choose Pay annually or Pay monthly.", 13, muted, false, 13); link(page, "Already a member? Unlock", () -> { if (where == COFFEE) go(member(a), COFFEE); else close(() -> PatronPaper.login(a)); });
    }
    private void upgrade(LinearLayout page) {
        final Offer o = upgrade(a); int pay = Math.round(number(o.yearly) / Math.max(.01f, number(o.monthly))); words(page, "Upgrade to yearly", 22, ink, true, 0); words(page, I18n.t("Only for members: pay for {0} months, get {1}.").replace("{0}", "" + pay).replace("{1}", "" + o.months), 14.5f, muted, false, 7);
        Year year = new Year(o); LinearLayout.LayoutParams yl = new LinearLayout.LayoutParams(-1, dp(146)); yl.topMargin = dp(26); page.addView(year, yl); year.setOnClickListener(v -> { if (busy || stage.closing) return; PatronAccess.prefs(a).edit().putBoolean("upgrade_return", true).apply(); close(() -> PatronPaper.visit(a, o.yearlyUrl)); });
        words(page, "On Patreon, choose Annual and confirm. We add the extra month for you.", 13, muted, false, 16);
    }
    private void buy(String url) { if (busy || stage.closing) return; if (where == PATREON && PatronAccess.creator(a)) { close(() -> PatronPaper.login(a)); return; }   PatronAccess.prefs(a).edit().putBoolean("join_return", true).putString("join_where", where == COFFEE ? "coffee" : "patreon").apply(); if (where == COFFEE) PatronAccess.paying(a); close(() -> PatronPaper.visit(a, url)); }

    static int member(Context c) { return PatronAccess.ownCode(c) != null ? OWN : EMAIL; }
    private void own(LinearLayout page) {
        final String mine = PatronAccess.ownCode(a); ImageView cup = new ImageView(a); cup.setImageDrawable(brand(COFFEE, dark ? YELLOW : 0xff1d1c22)); LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(dp(30), dp(38)); cl.gravity = Gravity.CENTER_HORIZONTAL; page.addView(cup, cl);
        words(page, "Code found", 22, ink, true, 10); words(page, "Do you want to sign in?", 16, ink, false, 5); TextView code = new TextView(a); code.setText(mine); code.setTextSize(19); code.setLetterSpacing(.05f); code.setTypeface(I18n.medium()); code.setTextColor(ink); code.setGravity(Gravity.CENTER); code.setSingleLine(true); code.setTextDirection(View.TEXT_DIRECTION_LTR); GradientDrawable touch = new GradientDrawable(); touch.setColor(-1); touch.setCornerRadius(dp(27)); code.setBackground(new RippleDrawable(ColorStateList.valueOf(dark ? 0x26ffffff : 0x18000000), box(27), touch)); code.setOnClickListener(v -> unlock(mine)); LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(-1, dp(56)); fl.topMargin = dp(18); page.addView(code, fl);
        words(page, "Don't share your code with anyone. It also works on a new phone, and using it signs you out on your other phones.", 14, muted, false, 13);
        TextView go = new TextView(a); go.setText(I18n.cs(busy ? "Unlocking…" : "Sign in")); go.setTextSize(16.5f); go.setTypeface(I18n.medium()); go.setGravity(Gravity.CENTER); go.setTextColor(0xff201a00); GradientDrawable y = new GradientDrawable(); y.setColor(YELLOW); y.setCornerRadius(dp(27)); go.setBackground(new RippleDrawable(ColorStateList.valueOf(0x30000000), y, null)); go.setAlpha(busy ? .6f : 1); LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-1, dp(54)); gl.topMargin = dp(18); page.addView(go, gl); go.setOnClickListener(v -> unlock(mine));
        if (!message.isEmpty()) { words(page, message, 14, dark ? 0xffffc46b : 0xff8a5300, true, 12); link(page, "Use an email address instead", () -> { message = ""; go(EMAIL, COFFEE); }); }
    }
    private void unlock(String mine) {
        if (busy || stage.closing) return; busy = true; message = ""; hideKeys(); show(false, null);
        PatronAccess.coffeeOwn(a, mine, error -> { busy = false; if (gone || a.isDestroyed()) return; if (error == null && PatronAccess.unlocked()) { close(() -> PatronPaper.open(a, 2, null)); return; } message = error == null ? PatronAccess.membershipMessage(a) : error; if (step == OWN && PatronAccess.ownCode(a) == null) { step = EMAIL; show(true, null); } else show(false, null); });
    }

    private void sign(LinearLayout page) {
        boolean first = step == EMAIL; ImageView cup = new ImageView(a); cup.setImageDrawable(brand(COFFEE, dark ? YELLOW : 0xff1d1c22)); LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(dp(30), dp(38)); cl.gravity = Gravity.CENTER_HORIZONTAL; page.addView(cup, cl);
        words(page, first ? "Unlock your membership" : "Enter your code", 22, ink, true, 10); if (first) words(page, "Enter the email address you joined with on Buy Me a Coffee, or your exclusive code.", 14.5f, muted, false, 7); else { TextView t = words(page, "Check your inbox and Junk/Spam folder. No code? Make sure it's the address you joined with.", 14.5f, muted, false, 7); }
        final TextView go = new TextView(a), send = go; field = new EditText(a); field.setSingleLine(true); field.setTextSize(first ? 16.5f : 24); if (!first) { field.setLetterSpacing(.32f); field.setTypeface(I18n.medium()); } field.setGravity(Gravity.CENTER); field.setTextDirection(View.TEXT_DIRECTION_LTR); field.setTextColor(ink); field.setHintTextColor((muted & 0xffffff) | 0x90000000); field.setHint(first ? "name@example.com" : "••••••"); field.setInputType(first ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS : InputType.TYPE_CLASS_NUMBER); field.setText(first ? mail : code); field.setSelection(field.length()); field.setPadding(dp(16), 0, dp(16), 0); field.setBackground(box(27)); field.setEnabled(!busy); if (!first) { field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(6)}); field.setAutofillHints("smsOTPCode"); }
        LinearLayout.LayoutParams fl = new LinearLayout.LayoutParams(-1, dp(56)); fl.topMargin = dp(18); page.addView(field, fl); field.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE); field.setOnEditorActionListener((v, i, e) -> { send(); return true; }); final EditText mine = field;
        mine.addTextChangedListener(new android.text.TextWatcher() { public void beforeTextChanged(CharSequence s, int x, int y, int z) { } public void onTextChanged(CharSequence s, int x, int y, int z) { } public void afterTextChanged(android.text.Editable s) { if (field != mine || busy) return; if (first) { mail = s.toString(); send.setText(I18n.cs(PatronAccess.isOwnCode(mail) ? "Unlock" : "Send code")); } else { code = s.toString(); if (code.length() == 6) mine.post(() -> send()); } } });
        go.setText(I18n.cs(busy ? first && !PatronAccess.isOwnCode(mail) ? "Sending…" : "Unlocking…" : first && !PatronAccess.isOwnCode(mail) ? "Send code" : "Unlock")); go.setTextSize(16.5f); go.setTypeface(I18n.medium()); go.setGravity(Gravity.CENTER); go.setTextColor(0xff201a00); GradientDrawable y = new GradientDrawable(); y.setColor(YELLOW); y.setCornerRadius(dp(27)); go.setBackground(new RippleDrawable(ColorStateList.valueOf(0x30000000), y, null)); go.setAlpha(busy ? .6f : 1); LinearLayout.LayoutParams gl = new LinearLayout.LayoutParams(-1, dp(54)); gl.topMargin = dp(12); page.addView(go, gl); go.setOnClickListener(v -> send());
        if (!message.isEmpty()) words(page, message, 14, dark ? 0xffffc46b : 0xff8a5300, true, 12); if (!first) { link(page, "Send a new code", () -> { if (SystemClock.elapsedRealtime() < again) return; code = ""; ask(); }); resend = (TextView) page.getChildAt(page.getChildCount() - 1); count(); }
        if (!busy) stage.postDelayed(() -> { if (!gone && field == mine && !stage.closing) { mine.requestFocus(); ((InputMethodManager) a.getSystemService(Context.INPUT_METHOD_SERVICE)).showSoftInput(mine, 0); } }, 420);
    }
    private Drawable box(int radius) { GradientDrawable g = new GradientDrawable(); g.setCornerRadius(dp(radius)); g.setColor(black ? 0xff161616 : dark ? 0xff2b2b31 : 0xfff0eef3); g.setStroke(Math.max(1, dp(1)), dark ? 0x24ffffff : 0x14000000); return g; }
    private void count() { TextView t = resend; if (gone || t == null) return; long s = (again - SystemClock.elapsedRealtime() + 999) / 1000; t.setText(I18n.cs("Send a new code") + (s > 0 ? "  " + s : "")); t.setAlpha(s > 0 ? .5f : 1); if (s > 0) t.postDelayed(() -> { if (resend == t) count(); }, 1000); }
    private void send() {
        if (busy || stage.closing) return; if (step == EMAIL) { mail = mail.trim(); if (PatronAccess.isOwnCode(mail)) { unlock(mail); return; } if (!android.util.Patterns.EMAIL_ADDRESS.matcher(mail).matches()) { message = "Enter the email you paid with."; show(false, null); return; } ask(); return; }
        if (!code.matches("[0-9]{6}")) { message = "Enter the six-digit email code."; show(false, null); return; } hideKeys(); busy = true; message = ""; show(false, null);
        PatronAccess.coffee(a, mail, code, error -> { busy = false; if (gone || a.isDestroyed()) return; if (error == null && PatronAccess.unlocked()) { close(() -> PatronPaper.open(a, 2, null)); return; } code = ""; message = error == null ? PatronAccess.membershipMessage(a) : error; show(false, null); });
    }
    private void ask() { busy = true; message = ""; hideKeys(); show(false, null); PatronAccess.coffeeCode(a, mail, (error, wait) -> { busy = false; if (gone || a.isDestroyed()) return; if (error != null) { message = error; show(false, null); return; } again = SystemClock.elapsedRealtime() + Math.max(60, Math.min(3600, wait)) * 1000L; message = ""; if (step == CODE) show(true, null); else go(CODE, where); }); }

    private static float clamp(float v) { return Math.max(0, Math.min(1, v)); }
    private static float ease(float t) { t = 1 - clamp(t); return 1 - t * t * t; }

    private abstract class Part extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), t = new Paint(Paint.ANTI_ALIAS_FLAG); final RectF r = new RectF(); private float press, pv; private boolean down; private long was; private long beat; float time;
        Part() { super(a); setClickable(true); setFocusable(true); t.setTypeface(I18n.medium()); swift(this); setDefaultFocusHighlightEnabled(false); }
        abstract void paint(Canvas c, float w, float h);
        boolean alive() { return false; }
        float round(float w, float h) { return dp(30); }

        final float time() { long at = android.view.animation.AnimationUtils.currentAnimationTimeMillis(); if (beat != 0 && !stage.quiet && !stage.closing) time += Math.min(50, Math.max(0, at - beat)) / 1000f; beat = at; return time; }
        final void ring(Canvas c) { if (isFocused() && !isInTouchMode()) { p.setShader(null); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(2.4f)); p.setColor(dark ? 0xffffffff : 0xff1d1c22); float in = dp(1.2f), k = round(getWidth(), getHeight()) - in; r.set(in, in, getWidth() - in, getHeight() - in); c.drawRoundRect(r, k, k, p); p.setStyle(Paint.Style.FILL); } }
        @Override public boolean hasOverlappingRendering() { return false; }
        @Override public boolean onTouchEvent(MotionEvent e) { int k = e.getActionMasked(); if (k == MotionEvent.ACTION_DOWN) { down = true; was = 0; invalidate(); } else if (k == MotionEvent.ACTION_UP || k == MotionEvent.ACTION_CANCEL) { down = false; was = 0; invalidate(); } return super.onTouchEvent(e); }
        @Override protected void onDraw(Canvas c) {
            long now = android.view.animation.AnimationUtils.currentAnimationTimeMillis(); float dt = was == 0 ? 1 / 120f : Math.min(.05f, (now - was) / 1000f); was = now; float to = down ? 1 : 0; for (int i = 0; i < 4; i++) { float h = dt / 4; pv += (-520 * (press - to) - 26 * pv) * h; press += pv * h; } boolean moving = Math.abs(press - to) > .002f || Math.abs(pv) > .02f; if (!moving) { press = to; pv = 0; }
            float s = 1 - .045f * press; c.save(); c.scale(s, s, getWidth() / 2f, getHeight() / 2f); paint(c, getWidth(), getHeight()); if (!(this instanceof Year)) ring(c); c.restore(); if (moving || alive() && !stage.quiet && PatronPaper.motion(getContext()) && !stage.closing) postInvalidateOnAnimation();
        }
        void say(Canvas c, String s, float x, float y, float size, int color, float room) { t.setTextSize(size * getResources().getDisplayMetrics().scaledDensity); t.setColor(color); float w = t.measureText(s); if (w > room && room > 0) t.setTextSize(t.getTextSize() * room / w); c.drawText(s, x, y, t); }
    }

    private final class Pill extends Part {
        final int which; final Drawable mark; final String name, how; private LinearGradient ground, gloss; private float made;
        Pill(int which) { this.which = which; mark = a.getResources().getDrawable(a.getResources().getIdentifier("brand_coffee_cup", "drawable", a.getPackageName()), a.getTheme()).mutate(); mark.setTint(0xff1d1c22); name = which == PATREON ? "Patreon" : "Buy Me a Coffee"; how = step == UNLOCK ? "" : I18n.t(offer(a, which).year ? "Monthly or yearly" : "Monthly"); setContentDescription(how.isEmpty() ? name : name + ", " + how); }
        @Override float round(float w, float h) { return Math.min(w / 2f, dp(56)); }
        @Override boolean alive() { return true; }
        @Override void paint(Canvas c, float w, float h) {
            boolean me = which == PATREON; p.setColor(0xff000000); r.set(0, 0, w, h); float k = round(w, h);
            if (made != w) { made = w; ground = new LinearGradient(0, 0, w, h, me ? new int[]{0xff48484d, 0xff232326, 0xff111113} : new int[]{0xfffff07a, YELLOW, 0xffffb800}, null, Shader.TileMode.CLAMP); gloss = new LinearGradient(0, 0, 0, h * .55f, me ? 0x22ffffff : 0x40ffffff, 0x00ffffff, Shader.TileMode.CLAMP); }
            p.setShader(ground); c.drawRoundRect(r, k, k, p); p.setShader(gloss); c.drawRoundRect(r, k, k, p); p.setShader(null);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1.2f)); p.setColor(me ? 0x4dffffff : 0x55ffffff); r.inset(dp(.6f), dp(.6f)); c.drawRoundRect(r, k, k, p); p.setStyle(Paint.Style.FILL);
            float time = PatronPaper.motion(getContext()) ? time() + 1 : 1.5f, cx = w / 2f, high = Math.min(w * .37f, dp(50)); if (me) JoinMarks.patreon(c, p, cx, h * .42f, high, time); else JoinMarks.coffee(c, p, mark, cx, h * .485f, high, dp(1), time, 0xff1d1c22);
            t.setTextAlign(Paint.Align.CENTER); int text = me ? 0xffffffff : 0xff1d1c22; say(c, name, cx, h * (how.isEmpty() ? .815f : .775f), 15.5f, text, w - dp(28)); if (!how.isEmpty()) say(c, how, cx, h * .895f, 12.5f, me ? 0xb8ffffff : 0xb81d1c22, w - dp(40));
        }
    }

    private final class Year extends Part {
        final Offer o; private LinearGradient flow, light, sheen; private float made; final Path star = new Path(); final Matrix turn = new Matrix(); final String badge, per, year, was, save;
        Year(Offer o) { this.o = o; int free = o.free(); badge = free >= 1 ? I18n.t(free == 1 ? "1 month free" : "{0} months free").replace("{0}", "" + free) : o.percent() > 0 ? I18n.t("Save {0}%").replace("{0}", "" + o.percent()) : ""; year = I18n.t("Yearly"); per = o.months == 12 ? I18n.t("a year") : I18n.t("for {0} months").replace("{0}", "" + o.months); was = o.percent() > 0 ? money(o.full()) : ""; save = I18n.t("Only {0} a month").replace("{0}", money(number(o.yearly) / o.months)) + (o.percent() > 0 ? "  ·  " + I18n.t("Save {0}%").replace("{0}", "" + o.percent()) : ""); setContentDescription(year + ", " + money(number(o.yearly)) + " " + per + ", " + badge + ", " + save); }
        @Override boolean alive() { return true; }
        private void star(Canvas c, float x, float y, float s, float alpha) { if (alpha <= 0) return; star.reset(); star.moveTo(x, y - s); star.quadTo(x, y, x + s, y); star.quadTo(x, y, x, y + s); star.quadTo(x, y, x - s, y); star.quadTo(x, y, x, y - s); star.close(); p.setShader(null); p.setColor(0xffffffff); p.setAlpha(Math.round(230 * alpha)); c.drawPath(star, p); p.setAlpha(255); }
        @Override void paint(Canvas c, float w, float h) {
            float time = time(), k = dp(30); boolean still = !PatronPaper.motion(getContext()); if (still) time = 1.2f; boolean rtl = I18n.rtl(); float breath = .5f + .5f * (float) Math.sin(time * 2.1f);
            r.set(0, 0, w, h); for (int i = 4; i > 0; i--) { float g = dp(3.2f) * i * (.7f + .5f * breath); p.setShader(null); p.setColor(0xffff4d9d); p.setAlpha(Math.round((dark ? 20 : 15) * (1 - i / 6f) * (1 + breath))); c.drawRoundRect(-g, -g, w + g, h + g, k + g, k + g, p); } p.setAlpha(255);
            if (made != w) { made = w; sheen = new LinearGradient(0, 0, 0, h * .6f, 0x38ffffff, 0x00ffffff, Shader.TileMode.CLAMP); light = new LinearGradient(-w * .16f, 0, w * .16f, h * .35f, new int[]{0x00ffffff, 0x66ffffff, 0x00ffffff}, null, Shader.TileMode.CLAMP); flow = new LinearGradient(0, 0, w * 1.5f, h, new int[]{0xff6a3dff, 0xffc037e8, 0xffff4d8d, 0xffff8a3d, 0xffff4d8d, 0xffc037e8, 0xff6a3dff}, null, Shader.TileMode.REPEAT); } turn.setTranslate(time * w * .16f, 0); flow.setLocalMatrix(turn); p.setShader(flow); c.drawRoundRect(r, k, k, p); p.setShader(sheen); c.drawRoundRect(r, k, k, p); p.setShader(null);
            float run = (time % 2.9f) / 1.15f; if (!still && run < 1) { turn.setTranslate(-w * .35f + ease(run) * w * 1.7f, 0); light.setLocalMatrix(turn); p.setShader(light); c.drawRoundRect(r, k, k, p); p.setShader(null); }
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1.4f)); p.setColor(0x77ffffff); r.inset(dp(.7f), dp(.7f)); c.drawRoundRect(r, k, k, p); p.setStyle(Paint.Style.FILL); ring(c);
            float[][] at = {{.90f, .30f, 7, 0}, {.80f, .74f, 5, 1.3f}, {.94f, .60f, 4.5f, 2.2f}, {.70f, .22f, 4, 3.1f}, {.60f, .86f, 3.5f, .7f}}; for (float[] s : at) { float tw = still ? .7f : Math.max(0, (float) Math.sin(time * 1.9f + s[3] * 2)); star(c, (rtl ? 1 - s[0] : s[0]) * w, s[1] * h, dp(s[2]) * (.5f + .5f * tw), tw); }
            float side = dp(24), x = rtl ? w - side : side; t.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT); say(c, year, x, h * .29f, 15.5f, 0xf2ffffff, w * .6f); String price = money(number(o.yearly)); say(c, price, x, h * .635f, 40, 0xffffffff, w * .5f); float pw = t.measureText(price), gap = dp(9), nx = rtl ? x - pw - gap : x + pw + gap; if (!was.isEmpty()) { say(c, was, nx, h * .635f - dp(17), 15, 0xccffffff, w * .2f); float ww = t.measureText(was); p.setColor(0xe6ffffff); p.setStrokeWidth(dp(1.6f)); float ly = h * .635f - dp(22); c.drawLine(rtl ? nx - ww - dp(2) : nx - dp(2), ly + dp(2.5f), rtl ? nx + dp(2) : nx + ww + dp(2), ly - dp(2.5f), p); } say(c, per, nx, h * .635f, 15, 0xf2ffffff, w * .3f); say(c, save, x, h * .86f, 13.5f, 0xf2ffffff, w - side * 2);
            if (!badge.isEmpty()) { float in = still ? 1 : spring((time - .32f) * 1000); if (in > 0) { t.setTextSize(13.5f * getResources().getDisplayMetrics().scaledDensity); float bw = t.measureText(badge) + dp(28), bh = dp(30), bx = rtl ? dp(20) : w - bw - dp(20), by = -bh / 2f; c.save(); c.scale(in, in, bx + bw / 2, 0); c.rotate(still ? 0 : (float) Math.sin(time * 2.6f) * 1.3f, bx + bw / 2, 0); r.set(bx, by, bx + bw, by + bh); p.setColor(0x30000000); c.drawRoundRect(bx, by + dp(2.5f), bx + bw, by + bh + dp(2.5f), bh / 2, bh / 2, p); p.setColor(0xffffffff); c.drawRoundRect(r, bh / 2, bh / 2, p); t.setTextAlign(Paint.Align.CENTER); Paint.FontMetrics f = t.getFontMetrics(); t.setColor(0xffd5207a); c.drawText(badge, r.centerX(), r.centerY() - (f.ascent + f.descent) / 2, t); c.restore(); } }
        }
        private float spring(float ms) { if (ms <= 0) return 0; float s = ms / 1000f; return 1 - (float) (Math.exp(-7.5f * s) * Math.cos(15 * s)); }
    }

    private final class Month extends Part {
        final Offer o; final String month, per, free; Month(Offer o) { this.o = o; month = I18n.t("Monthly"); per = I18n.t("a month"); free = I18n.t("Cancel anytime"); setContentDescription(month + ", " + money(number(o.monthly)) + " " + per + ", " + free); }
        @Override void paint(Canvas c, float w, float h) {
            boolean rtl = I18n.rtl(); float k = dp(28), side = dp(24); r.set(0, 0, w, h); p.setColor(black ? 0xff141414 : dark ? 0xff2b2b31 : 0xfff0eef3); c.drawRoundRect(r, k, k, p); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1.2f)); p.setColor(dark ? 0x2effffff : 0x1c000000); r.inset(dp(.6f), dp(.6f)); c.drawRoundRect(r, k, k, p); p.setStyle(Paint.Style.FILL);
            float x = rtl ? w - side : side; t.setTextAlign(rtl ? Paint.Align.RIGHT : Paint.Align.LEFT); say(c, month, x, h * .44f, 15.5f, ink, w * .45f); say(c, free, x, h * .72f, 13, muted, w * .45f); float e = rtl ? side : w - side; t.setTextAlign(rtl ? Paint.Align.LEFT : Paint.Align.RIGHT); say(c, per, e, h * .60f, 14, muted, w * .25f); float pw = t.measureText(per); say(c, money(number(o.monthly)), rtl ? e + pw + dp(7) : e - pw - dp(7), h * .60f, 25, ink, w * .25f);
        }
    }

    private final class Stage extends FrameLayout implements Choreographer.FrameCallback {
        final RectF from = new RectF(), to = new RectF(), now = new RectF(); final float[] v = new float[4]; final Path clip = new Path(); final Drawable surface = AppSurfaces.flowing(a, 32); final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG); final Rect one = new Rect(), two = new Rect(); Bitmap rim; int rimW, rimH, drawn, slow; final Paint shade = new Paint(Paint.ANTI_ALIAS_FLAG), soft = new Paint(Paint.FILTER_BITMAP_FLAG); Bitmap shadow; final Rect part = new Rect(); final RectF spot = new RectF(); View page, old; boolean ready, closing, ticking, outside; float downX, downY; boolean quiet; long late, opened, turned, closed, last, clock; int keys, top, bottom; float middle, head;
        Stage(Context c, View anchor) {
            super(c); setWillNotDraw(false); setClipChildren(false); swift(this); if (anchor != null && anchor.isShown()) { int[] at = new int[2]; anchor.getLocationOnScreen(at); from.set(at[0], at[1], at[0] + anchor.getWidth(), at[1] + anchor.getHeight()); } shade.setColor(black ? 0xff000000 : dark ? 0xff202024 : 0xfff4f1f5); if (!black) shadow = shadow(dark ? 0x80000000 : 0x3a000000);
            setOnApplyWindowInsetsListener((x, in) -> { top = in.getSystemWindowInsetTop(); bottom = in.getStableInsetBottom(); int all = in.getSystemWindowInsetBottom(); keys = all > bottom + dp(80) ? all : 0; place(); return in; }); setSystemUiVisibility(SYSTEM_UI_FLAG_LAYOUT_STABLE | SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
        void page(View next, boolean moves, View tapped, int color) {
            if (old != null) removeView(old); old = null; if (page != null) { if (moves && PatronPaper.motion(getContext())) { old = page; old.setEnabled(false); old.setLayerType(LAYER_TYPE_HARDWARE, null); } else removeView(page); } page = next; noSquare(page); boolean quick = !moves && ready; if (!quick && PatronPaper.motion(getContext())) { page.setLayerType(LAYER_TYPE_HARDWARE, null); page.setAlpha(0); quiet = true; } addView(page, new LayoutParams(-2, -2)); turned = at() - (quick ? 2000 : 0); requestLayout(); tick();
        }

        private long at() { return SystemClock.uptimeMillis() - late; }
        private int wide() { return Math.min(getWidth() - dp(32), dp(420)); }
        private void place() {
            if (getWidth() == 0 || page == null) return; int w = wide(), room = getHeight() - top - dp(12) - Math.max(bottom, keys) - dp(12); page.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)); int h = page.getMeasuredHeight(); float x = (getWidth() - w) / 2f, y = keys > 0 ? Math.max(top + dp(12), getHeight() - keys - dp(12) - h) : Math.max(top + dp(12), (getHeight() - h) / 2f); if (h > room && keys == 0) y = top + dp(12); if (!closing) { to.set(x, y, x + w, y + h); rim(); } page.layout(Math.round(x), Math.round(y), Math.round(x) + w, Math.round(y) + h); middle = x + w / 2f; head = y;
            if (!ready) { ready = true; opened = at(); if (from.isEmpty()) { float cx = getWidth() / 2f, cy = getHeight() * .62f; from.set(cx - dp(70), cy - dp(26), cx + dp(70), cy + dp(26)); } if (PatronPaper.motion(getContext())) now.set(from); else now.set(to); announce(); } tick(); invalidate();
        }

        private void rim() {
            if (!black) return; final int w = Math.round(to.right) - Math.round(to.left), h = Math.round(to.bottom) - Math.round(to.top); if (w <= 0 || h <= 0 || w == rimW && h == rimH) return; rimW = w; rimH = h;
            new Thread(() -> { try { final Bitmap made = SuperDarkPalette.Rim.paint(w, h, 32 * d, d); post(() -> { if (w == rimW && h == rimH) { rim = made; invalidate(); } }); } catch (Throwable t) { Health.problem(HEALTH, "Smooth", "The line around the panel can't be painted: " + t); } }, "Rim").start();
        }
        private void announce() { setContentDescription(null); announceForAccessibility(I18n.t("Unlock Pixel Suite")); }
        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), MeasureSpec.getSize(h)); if (page != null) page.measure(MeasureSpec.makeMeasureSpec(Math.max(1, Math.min(MeasureSpec.getSize(w) - dp(32), dp(420))), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)); }
        @Override protected void onLayout(boolean c, int l, int t, int r, int b) { place(); }
        void close() { closing = true; closed = at(); to.set(from); if (!PatronPaper.motion(getContext())) { finish(); return; } Window w = dialog.getWindow(); if (w != null) w.clearFlags(WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL); tick(); }
        private void finish() { haze(0); try { dialog.dismiss(); } catch (Throwable ignored) { } }
        void stop() { Choreographer.getInstance().removeFrameCallback(this); ticking = false; }
        void tick() { if (ticking) return; ticking = true; last = 0; Choreographer.getInstance().postFrameCallback(this); }
        private float spring(int i, float x, float goal, float k, float z, float dt) { float c = 2 * z * (float) Math.sqrt(k); int n = Math.max(1, Math.round(dt / .004f)); float h = dt / n; for (int s = 0; s < n; s++) { v[i] += (-k * (x - goal) - c * v[i]) * h; x += v[i] * h; } return x; }
        @Override public void doFrame(long t) {
            if (!ticking) return; long step = last == 0 ? 8000000L : t - last; if (step > 17000000L) { late += (step - 17000000L) / 1000000L; step = 17000000L; } float dt = step / 1e9f; last = t; if (!ready) { Choreographer.getInstance().postFrameCallback(this); return; } long ms = clock = t / 1000000L - late; boolean open = !closing;
            now.left = spring(0, now.left, to.left, open ? 380 : 520, open ? .70f : .92f, dt); now.right = spring(2, now.right, to.right, open ? 380 : 520, open ? .70f : .92f, dt); if (!open || ms - opened > 35) { now.top = spring(1, now.top, to.top, open ? 310 : 480, open ? .74f : .92f, dt); now.bottom = spring(3, now.bottom, to.bottom, open ? 310 : 480, open ? .74f : .92f, dt); }
            float off = Math.abs(now.left - to.left) + Math.abs(now.top - to.top) + Math.abs(now.right - to.right) + Math.abs(now.bottom - to.bottom), fast = Math.abs(v[0]) + Math.abs(v[1]) + Math.abs(v[2]) + Math.abs(v[3]); if (old != null && ms - turned > 190) { removeView(old); old = null; } if (closing) { if (off < dp(3) || ms - closed > 700) { finish(); return; } }
            pages(ms); haze(closing ? 1 - ease(Math.max(0, ms - closed) / 260f) : ease((ms - opened) / 260f)); if (quiet && open && ms - Math.max(turned, opened) > 300) { quiet = false; wake(page); } invalidate(); if (open && off < .6f && fast < 6 && ms - turned > 420 && ms - opened > 420) { now.set(to); java.util.Arrays.fill(v, 0); ticking = false; if (page != null) { page.setLayerType(LAYER_TYPE_NONE, null); page.setAlpha(1); page.setScaleX(1); page.setScaleY(1); } return; } Choreographer.getInstance().postFrameCallback(this);
        }

        private float progress() { float w = wide(); return clamp((now.width() - from.width()) / Math.max(1, w - from.width())); }

        private void pages(long ms) {
            boolean still = !PatronPaper.motion(getContext()), first = turned <= opened + 50; float in = still ? 1 : ease((ms - Math.max(turned, opened) - (first ? 25 : 45)) / (first ? 210f : 230f)), out = closing ? 1 - clamp((ms - closed) / 150f) : 1;
            if (page != null) { page.setPivotX(page.getWidth() / 2f); page.setPivotY(page.getHeight() * .4f); float s = first ? 1 : .95f + .05f * in; page.setScaleX(s); page.setScaleY(s); page.setAlpha(in * out); }
            if (old != null) { float o = clamp((ms - turned) / 120f), s = 1 + .03f * o; old.setPivotX(old.getWidth() / 2f); old.setPivotY(old.getHeight() * .4f); old.setScaleX(s); old.setScaleY(s); old.setAlpha((1 - o) * out); }
        }
        private void wake(View v) { if (v == null) return; v.invalidate(); if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) wake(((ViewGroup) v).getChildAt(i)); }

        private Bitmap shadow(int color) { int e = dp(40), k = dp(34), size = 2 * (e + k) + 2; Bitmap b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888); Paint q = new Paint(Paint.ANTI_ALIAS_FLAG); q.setColor(color); q.setMaskFilter(new BlurMaskFilter(dp(22), BlurMaskFilter.Blur.NORMAL)); new Canvas(b).drawRoundRect(e, e, size - e, size - e, k, k, q); return b; }
        private void around(Canvas c, float alpha) {
            if (shadow == null) return; soft.setAlpha(Math.round(255 * alpha)); int n = shadow.getWidth(), m = (n - 2) / 2; float e = dp(40), down = dp(10), l = now.left - e, t = now.top - e + down, r = now.right + e, b = now.bottom + e + down, a = Math.min(m, Math.min(r - l, b - t) / 2f); float[] x = {l, l + a, r - a, r}, y = {t, t + a, b - a, b}; int[] g = {0, m, m + 2, n};
            for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) { part.set(g[i], g[j], g[i + 1], g[j + 1]); spot.set(x[i], y[j], x[i + 1], y[j + 1]); if (spot.width() > 0 && spot.height() > 0) c.drawBitmap(shadow, part, spot, soft); }
        }

        @Override protected void dispatchDraw(Canvas c) {
            long was = System.nanoTime(); picture(c); if (!ticking) return; drawn++; if (System.nanoTime() - was > 5000000L) slow++;
            if (drawn == 60) { if (slow > 20) Health.problem(HEALTH, "Smooth", "The panel stutters: " + slow + " of 60 pictures took more than 5 ms to draw"); else Health.solved(HEALTH, "Smooth"); }
        }
        private void picture(Canvas c) {
            if (!ready || now.width() < 1 || now.height() < 1) return; long ms = Math.max(clock, opened); float p = progress(), seen = closing ? 1 - ease(Math.max(0, ms - closed) / 260f) : ease((ms - opened) / 240f); c.drawColor(Math.round((black ? .62f : .55f) * 255 * seen) << 24);
            float k = Math.min(Math.min(now.width(), now.height()) / 2f, dp(32) + (1 - p) * dp(40)), alpha = closing ? clamp((p - .04f) / .42f) : clamp((ms - opened) / 80f); if (alpha <= 0) return; around(c, alpha); int save = alpha < 1 ? c.saveLayerAlpha(now.left - 1, now.top - 1, now.right + 1, now.bottom + 1, Math.round(255 * alpha)) : c.save();
            clip.rewind(); clip.addRoundRect(now, k, k, Path.Direction.CW); c.drawRoundRect(now, k, k, shade); c.clipPath(clip); surface.setBounds(Math.round(now.left), Math.round(now.top), Math.round(now.right), Math.round(now.bottom)); surface.draw(c); if (black) SuperDarkPalette.Rim.flow(c, rim, surface.getBounds(), 32 * d, d, line, one, two);
            if (page != null) { float s = now.width() / Math.max(1, page.getWidth()), rest = (1 - p) * (now.height() - page.getHeight() * s) / 2; if (Math.abs(s - 1) < .0015f) s = 1; c.translate(now.centerX(), now.top + rest); c.scale(s, s); c.translate(-middle, -head); super.dispatchDraw(c); } c.restoreToCount(save);
        }
        @Override protected boolean drawChild(Canvas c, View child, long t) { if (child != old) return super.drawChild(c, child, t);   int s = c.save(); c.translate(middle - (child.getLeft() + child.getRight()) / 2f, head - child.getTop()); boolean more = super.drawChild(c, child, t); c.restoreToCount(s); return more; }
        @Override public boolean dispatchTouchEvent(MotionEvent e) { if (closing || at() - opened < 120) return true; int k = e.getActionMasked(); if (k == MotionEvent.ACTION_DOWN) { outside = !now.contains(downX = e.getX(), downY = e.getY()); } if (!outside) return super.dispatchTouchEvent(e);

            float slop = ViewConfiguration.get(getContext()).getScaledTouchSlop(); if (k == MotionEvent.ACTION_UP && !busy && Math.hypot(e.getX() - downX, e.getY() - downY) < slop) JoinBloom.this.close(null); return true; }
        @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); stop(); haze(0); }
    }
}
