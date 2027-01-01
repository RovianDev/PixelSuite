package io.github.pixelsuite;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class RootKeep {
    private RootKeep() {}

    static final String KEY = "pixelsuite_keep_root";
    static final String PAGE = "root_keep";
    static final String D = "/data/adb/pixelsuite/ota";
    static final String STATE_DIR = "/data/system/pixelsuite_ota";
    private static final String BOOT_SCRIPT = "/data/adb/service.d/pixelsuite-ota.sh";
    private static final String[][] FILES = {{"psota", "psota.sh"}, {"psotad", "psotad.sh"}, {"psota_guard", "psota-guard.sh"}, {"psavb", "psavb"}};
    static final String[][] APPS = {
            {"ksu", "KernelSU", "ic_ps_root_ksu"},
            {"ksunext", "KernelSU Next", "ic_ps_root_ksunext"},
            {"sukisu", "SukiSU Ultra", "ic_ps_root_sukisu"},
            {"magisk", "Magisk", "ic_ps_root_magisk"}};
    private static final String[] ROWS = {
            "Prepare root for the update", "Install the update", "Patch the new system with {0}",
            "Install to the inactive slot", "Check it and arm the bootloop guard"};
    private static final int RED = 0xFFE5484D, GREEN = 0xFF2DB55D;
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    interface Host {
        LinearLayout group(LinearLayout page);
        void finishGroup(LinearLayout group);
        void section(LinearLayout page, String label);
        void explanation(LinearLayout page, String text);
        TextView text(String s, float sp, int color, boolean medium);
        View badge(String icon);
        void style(Switch s);
        int ink(); int muted(); int accent();
        void io(Runnable r);
    }

    static final class State {
        boolean root, on, helper, restored;
        String id = "", name = "", version = "";
        String job = "", result = "", text = "", detail = "";
        int step, total; long time;
        String lastResult = "", lastCode = "", lastBuild = "", lastPaused = "";
        boolean supported() { for (String[] a : APPS) if (a[0].equals(id)) return true; return false; }
        boolean running() { return "running".equals(result) && System.currentTimeMillis() / 1000 - time < 180; }
        String sig() { return root + "|" + on + "|" + helper + "|" + restored + "|" + id + "|" + version + "|" + job + "|" + result + "|" + step + "|" + lastResult + "|" + lastCode + "|" + lastBuild; }
    }

    private static SharedPreferences prefs(Context c) { return c.getApplicationContext().getSharedPreferences("pixelsuite_root", 0); }

    private static State cached(Context c) {
        SharedPreferences p = prefs(c);
        if (!p.contains("id")) return null;
        State s = new State();
        s.root = true; s.on = p.getBoolean("on", false); s.helper = p.getBoolean("helper", false);
        s.id = p.getString("id", ""); s.name = p.getString("name", ""); s.version = p.getString("version", "");
        s.lastResult = p.getString("lastResult", ""); s.lastCode = p.getString("lastCode", ""); s.lastBuild = p.getString("lastBuild", ""); s.lastPaused = p.getString("lastPaused", "");
        return s;
    }

    private static String manager() {
        return "if [ -x /data/adb/ksud ]; then if [ -d /data/data/com.rifsxd.ksunext ] || ls /data/adb/ksu/ksun_backup_* >/dev/null 2>&1; then m=ksunext; elif [ -d /data/data/com.sukisu.ultra ] || /data/adb/ksud -V 2>/dev/null | grep -qi suki; then m=sukisu; else m=ksu; fi; v=$(/data/adb/ksud -V 2>/dev/null | head -1 | sed 's/^ksud *//');"
                + " elif [ -x /data/adb/magisk/magiskboot ] && [ -f /data/adb/magisk/boot_patch.sh ]; then m=magisk; v=$( (/data/adb/magisk/magisk -v 2>/dev/null || magisk -v 2>/dev/null) | head -1);"
                + " elif [ -x /data/adb/apd ] || [ -d /data/adb/ap ]; then m=apatch; v=; else m=none; v=; fi; echo \"mgr=$m\"; echo \"ver=$v\";";
    }

    static State fresh(Context c) {
        State s = new State();
        List<String> out = Root.global(manager()
                + " echo \"on=$(cat " + D + "/enabled 2>/dev/null)\";"
                + " p=$(cat " + D + "/daemon.pid 2>/dev/null); if [ -n \"$p\" ] && grep -q psotad /proc/$p/cmdline 2>/dev/null; then echo helper=1; else echo helper=0; fi;"
                + " [ -f " + D + "/pre-restored ] && echo restored=1;"
                + " sed 's/^/s./' " + STATE_DIR + "/state 2>/dev/null; sed 's/^/l./' " + D + "/last-update 2>/dev/null; true");
        if (out == null) return s;
        s.root = true;
        Map<String, String> m = new HashMap<String, String>();
        for (String l : out) { int at = l.indexOf('='); if (at > 0) m.put(l.substring(0, at), l.substring(at + 1)); }
        s.id = get(m, "mgr"); s.version = get(m, "ver");
        s.name = "none".equals(s.id) ? "" : "apatch".equals(s.id) ? "APatch" : "";
        for (String[] a : APPS) if (a[0].equals(s.id)) s.name = a[1];
        s.on = "1".equals(get(m, "on")); s.helper = "1".equals(get(m, "helper")); s.restored = "1".equals(get(m, "restored"));
        s.job = get(m, "s.job"); s.result = get(m, "s.result"); s.text = get(m, "s.text"); s.detail = get(m, "s.detail");
        try { s.step = Integer.parseInt(get(m, "s.step")); s.total = Integer.parseInt(get(m, "s.total")); s.time = Long.parseLong(get(m, "s.time")); } catch (Throwable ignored) { }
        s.lastResult = get(m, "l.result"); s.lastCode = get(m, "l.code"); s.lastBuild = get(m, "l.build"); s.lastPaused = get(m, "l.paused");
        prefs(c).edit().putBoolean("on", s.on).putBoolean("helper", s.helper).putString("id", s.id).putString("name", s.name).putString("version", s.version)
                .putString("lastResult", s.lastResult).putString("lastCode", s.lastCode).putString("lastBuild", s.lastBuild).putString("lastPaused", s.lastPaused).apply();
        return s;
    }

    private static String get(Map<String, String> m, String k) { String v = m.get(k); return v == null ? "" : v.trim(); }

    static String summary(Context c) {
        State s = cached(c);
        if (s != null && s.on && s.supported()) return I18n.t("{0} kept through system updates").replace("{0}", s.name);
        return I18n.t("Keep root through system updates");
    }

    private static boolean install(Context c) {
        try {
            File dir = new File(c.getCacheDir(), "psota");
            dir.mkdirs();
            StringBuilder copy = new StringBuilder("mkdir -p " + D + " /data/adb/service.d");
            for (String[] f : FILES) {
                int id = c.getResources().getIdentifier(f[0], "raw", c.getPackageName());
                if (id == 0) { Health.problem("RootKeep", "helper files", "The update helper's files aren't in this build (" + f[0] + ")"); return false; }
                File out = new File(dir, f[1]);
                byte[] buf = new byte[8192];
                try (InputStream in = c.getResources().openRawResource(id); FileOutputStream o = new FileOutputStream(out)) { for (int n; (n = in.read(buf)) > 0; ) o.write(buf, 0, n); }
                copy.append(" && cp -f ").append(out.getAbsolutePath()).append(' ').append(D).append('/').append(f[1]);
            }
            long version = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode;
            copy.append(" && chown -R 0:0 ").append(D).append(" && chmod 0700 ").append(D).append(" && chmod 0755 ").append(D).append("/psavb ").append(D).append("/*.sh")
                    .append(" && echo ").append(version).append(" > ").append(D).append("/version")
                    .append(" && printf '#!/system/bin/sh\\nD=").append(D).append("\\n[ -f $D/psota-guard.sh ] && sh $D/psota-guard.sh\\n[ \"$(cat $D/enabled 2>/dev/null)\" = 1 ] || exit 0\\nsh $D/psotad.sh >/dev/null 2>&1 &\\n' > ").append(BOOT_SCRIPT)
                    .append(" && chmod 0755 ").append(BOOT_SCRIPT);
            boolean ok = Root.global(copy.toString()) != null;
            for (String[] f : FILES) new File(dir, f[1]).delete();
            if (!ok) Health.problem("RootKeep", "helper install", "The update helper couldn't be installed (root refused or /data/adb isn't writable)");
            return ok;
        } catch (Throwable t) { Health.caught(t); return false; }
    }

    private static void startDaemon() {
        Root.global("(setsid sh " + D + "/psotad.sh </dev/null >/dev/null 2>&1 &); true");
    }

    static String turnOn(Context c) {
        State s = fresh(c);
        if (!s.root) return "Root access is needed";
        if ("apatch".equals(s.id)) return "APatch isn't supported yet";
        if (!s.supported()) return "No supported root app found";
        if (!install(c)) return "Couldn't set this up";
        if (Root.global("echo 1 > " + D + "/enabled && settings put secure " + KEY + " 1") == null) return "Couldn't set this up";
        startDaemon();
        return null;
    }

    static void turnOff(Context c) {
        Root.global("echo 0 > " + D + "/enabled; settings put secure " + KEY + " 0; [ -f " + D + "/pre-restored ] && sh " + D + "/psota.sh abort off >/dev/null 2>&1;"
                + " p=$(cat " + D + "/daemon.pid 2>/dev/null); [ -n \"$p\" ] && grep -q psotad /proc/$p/cmdline 2>/dev/null && kill $p; rm -f " + D + "/daemon.pid; true");
    }

    static void check(final Context c) {
        try {
            if (!Feature.on(c, KEY)) return;
            State s = fresh(c);
            if (!s.root) { Health.problem("RootKeep", "root", "Keep root is on but root access wasn't given to Pixel Suite"); return; }
            if (!s.on) { Health.problem("RootKeep", "switch", "Keep root is on in Pixel Suite but off for the update helper"); return; }
            if ("apatch".equals(s.id)) { Health.problem("RootKeep", "root app", "APatch isn't supported yet, so root isn't kept after a system update"); return; }
            if (!s.supported()) { Health.problem("RootKeep", "root app", "No supported root app found (KernelSU, KernelSU Next, SukiSU Ultra or Magisk)"); return; }
            long version = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode;
            List<String> have = Root.global("cat " + D + "/version 2>/dev/null; true");
            boolean current = have != null && !have.isEmpty() && String.valueOf(version).equals(have.get(0));
            if (!current) { if (!install(c)) return; Root.global("p=$(cat " + D + "/daemon.pid 2>/dev/null); [ -n \"$p\" ] && grep -q psotad /proc/$p/cmdline 2>/dev/null && kill $p; true"); s.helper = false; }
            if (!s.helper) {
                startDaemon();
                try { Thread.sleep(1500); } catch (InterruptedException ignored) { }
                s = fresh(c);
                if (!s.helper) { Health.problem("RootKeep", "helper", "The update helper isn't running, so root may not be kept after a system update"); return; }
            }
            if (s.running() || s.restored || ("post".equals(s.job) && "ok".equals(s.result))) return;
            String stamp = android.os.Build.ID + "|" + s.id + "|" + s.version + "|" + version;
            if (!stamp.equals(prefs(c).getString("tested", ""))) {
                List<String> out = Root.global("r=$(sh " + D + "/psota.sh patchtest check 2>/dev/null); if [ \"$r\" = busy ]; then echo busy; else sed -n 's/^result=//p;s/^detail=//p' " + D + "/last-patchtest 2>/dev/null; fi; true");
                if (out != null && !out.isEmpty() && "busy".equals(out.get(0))) return;
                String result = out == null || out.isEmpty() ? "" : out.get(0), detail = out == null || out.size() < 2 ? "" : out.get(1);
                if ("ok".equals(result)) prefs(c).edit().putString("tested", stamp).apply();
                else { Health.problem("RootKeep", "patch test", s.name + " couldn't patch a copy of this system's original image: " + (detail.isEmpty() ? "the helper gave no answer" : detail)); return; }
            }
            if ("fail".equals(s.lastResult)) { Health.problem("RootKeep", "last update", "The last system update: " + s.lastCode + (s.lastPaused.isEmpty() ? "" : " (" + s.lastPaused.trim() + ")")); return; }
            if (("fail".equals(s.result) && !"patchtest".equals(s.job)) || ("skip".equals(s.result) && "prepare".equals(s.job))) { Health.problem("RootKeep", s.job, s.text + " (" + s.detail + ")"); return; }
            Health.placed();
        } catch (Throwable t) { Health.caught(t); }
    }

    private static String line(State s) {
        if (s == null) return I18n.t("Checking…");
        if (!s.root) return I18n.t("Root access is needed");
        if ("apatch".equals(s.id)) return I18n.t("APatch isn't supported yet");
        if (!s.supported()) return I18n.t("No supported root app found");
        if (!s.on) return I18n.t("Off. An update will remove root");
        boolean ok = "ok".equals(s.result), fail = "fail".equals(s.result), skip = "skip".equals(s.result);
        if (s.running()) {
            if ("selftest".equals(s.job) || "patchtest".equals(s.job)) return I18n.t("Testing…");
            if ("post".equals(s.job)) return I18n.t(s.step >= 7 ? "Installing to the inactive slot…" : s.step >= 3 ? "Patching the new system…" : "Finishing the update…");
            if ("pre".equals(s.job)) return I18n.t("Getting ready for the update…");
        }
        if ("selftest".equals(s.job) && ok) return I18n.t("Test passed");
        if ("selftest".equals(s.job) && fail) return I18n.t("Test failed. Nothing was changed on your system");
        if ("selftest".equals(s.job) && skip) return I18n.t("The other slot can't be tested right now. Nothing was changed");
        if ("post".equals(s.job) && ok) return I18n.t("Done. Restart to finish");
        if (("post".equals(s.job) || "pre".equals(s.job) || "abort".equals(s.job)) && fail) return I18n.t("Couldn't finish. Open {0} before restarting").replace("{0}", s.name);
        if ("abort".equals(s.job) && ok) return I18n.t("Update stopped. Root kept on this system");
        if (s.restored) return I18n.t("Installing the update…");
        if (("prepare".equals(s.job) || "pre".equals(s.job)) && skip) return I18n.t("{0} isn't installed the usual way, so it can't be kept").replace("{0}", s.name);
        if ("prepare".equals(s.job) && fail) return I18n.t("This system's original image wasn't found");
        if ("ok".equals(s.lastResult) && android.os.Build.ID.equals(s.lastBuild)) return I18n.t("Updated with root kept");
        return I18n.t("Keep root after the update");
    }

    private static int tone(State s, Host host) {
        if (s == null || !s.root || !s.supported()) return host.muted();
        if (!s.on) return host.muted();
        if ("fail".equals(s.result) && !"patchtest".equals(s.job)) return RED;
        if (("prepare".equals(s.job) || "pre".equals(s.job)) && "skip".equals(s.result)) return RED;
        if (s.running() || s.restored) return host.accent();
        if (("post".equals(s.job) || "selftest".equals(s.job)) && "ok".equals(s.result)) return GREEN;
        if ("ok".equals(s.lastResult) && android.os.Build.ID.equals(s.lastBuild)) return GREEN;
        return host.muted();
    }

    static void prepare() { Root.global("sh " + D + "/psota.sh prepare page >/dev/null 2>&1; true"); }

    private static volatile int sTest; private static volatile long sTestAt;
    static void test() {
        if (sTest == 1) return; sTest = 1;
        new Thread("PixelSuiteRootTest") { @Override public void run() {
            boolean ok = false; try { List<String> out = Root.global("r=$(sh " + D + "/psota.sh patchtest page 2>/dev/null); if [ \"$r\" = busy ]; then echo busy; else sed -n 's/^result=//p' " + D + "/last-patchtest 2>/dev/null; fi; true"); ok = out != null && !out.isEmpty() && "ok".equals(out.get(0)); } catch (Throwable t) { Health.caught(t); }
            sTestAt = android.os.SystemClock.uptimeMillis(); sTest = ok ? 2 : 3; if (!ok) Health.problem("RootPanel", "Test", "A copy of the system image couldn't be patched"); else Health.solved("RootPanel", "Test");
        } }.start();
    }

    static android.os.Bundle bundle(State s) {
        android.os.Bundle b = new android.os.Bundle(); boolean supported = s.root && s.supported(); int at = row(s); boolean live = at >= 0 && at < 5, fail = "fail".equals(s.result) && !"patchtest".equals(s.job) || ("prepare".equals(s.job) || "pre".equals(s.job)) && "skip".equals(s.result);
        boolean good = ("post".equals(s.job) || "selftest".equals(s.job)) && "ok".equals(s.result) || "ok".equals(s.lastResult) && android.os.Build.ID.equals(s.lastBuild); String[] steps = new String[ROWS.length]; for (int i = 0; i < steps.length; i++) steps[i] = I18n.t(ROWS[i]).replace("{0}", supported ? s.name : I18n.t("your root app"));
        b.putString("title", supported ? I18n.t("Keep {0} through updates").replace("{0}", s.name) : I18n.t("Keep root through updates")); b.putString("line", line(s)); b.putBoolean("on", s.on && supported); b.putBoolean("can", supported || s.on); b.putBoolean("busy", s.running() || s.restored); b.putInt("row", at); b.putInt("tone", !supported || !s.on ? 0 : fail ? 3 : s.running() || s.restored ? 1 : good ? 2 : 0);
        b.putFloat("done", at < 0 ? 0f : Math.min(1f, (at + (live ? 0.5f : 0f)) / 5f)); b.putStringArray("steps", steps); b.putBoolean("rtl", I18n.rtl()); b.putString("test", I18n.t("Run a test")); int t = sTest; if (t > 1 && android.os.SystemClock.uptimeMillis() - sTestAt > 90000) sTest = t = 0;
        if (t > 0 && s.on && supported && !live) { b.putString("line", I18n.t(t == 1 ? "Testing…" : t == 2 ? "Test passed" : "Test failed. Nothing was changed on your system")); b.putInt("tone", t); if (t == 1) { b.putBoolean("busy", true); b.putInt("row", 2); b.putFloat("done", 0.5f); } }
        return b;
    }
    private static int row(State s) {
        if (s == null || !s.on) return -1;
        boolean ok = "ok".equals(s.result);
        if ("post".equals(s.job) && (s.running() || ok)) return ok ? 5 : s.step >= 8 ? 4 : s.step >= 7 ? 3 : s.step >= 3 ? 2 : 1;
        if ("selftest".equals(s.job) && s.running()) return s.step >= 8 ? 4 : s.step >= 7 ? 3 : 2;
        if ("pre".equals(s.job) && s.running()) return 0;
        if (s.restored) return 1;
        return -1;
    }

    static void build(final Activity a, LinearLayout page, final Host host) {
        final float d = a.getResources().getDisplayMetrics().density;
        final SharedPreferences p = prefs(a);

        LinearLayout top = host.group(page);
        final LinearLayout card = new LinearLayout(a);
        card.setOrientation(LinearLayout.VERTICAL);
        LinearLayout head = new LinearLayout(a);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPadding(dp(d, 18), dp(d, 18), dp(d, 14), dp(d, 18));
        head.setMinimumHeight(dp(d, 80));
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(dp(d, 44), dp(d, 44)); bl.setMarginEnd(dp(d, 16));
        head.addView(host.badge("ic_ps_root"), bl);
        LinearLayout labels = new LinearLayout(a);
        labels.setOrientation(LinearLayout.VERTICAL);
        final TextView title = host.text("Keep root through updates", 18, host.ink(), false);
        final TextView status = host.text("Checking…", 14, host.muted(), false);
        status.setPadding(0, dp(d, 4), 0, 0);
        labels.addView(title); labels.addView(status);
        head.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        final Switch keep = new Switch(a);
        host.style(keep);
        keep.setContentDescription(I18n.cs("Keep root through updates"));
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-2, -2); sl.setMarginStart(dp(d, 10));
        head.addView(keep, sl);
        final TextView arrow = host.text("›", 28, host.muted(), false);
        arrow.setGravity(Gravity.CENTER);
        arrow.setContentDescription(I18n.cs("Show or hide details"));
        head.addView(arrow, new LinearLayout.LayoutParams(dp(d, 40), dp(d, 44)));
        head.setTag("search.anchor:" + KEY);
        card.addView(head);

        final Line thin = new Line(a, (host.muted() & 0x00FFFFFF) | 0x33000000, host.accent());
        LinearLayout.LayoutParams tl = new LinearLayout.LayoutParams(-1, dp(d, 3)); tl.setMarginStart(dp(d, 18)); tl.setMarginEnd(dp(d, 18)); tl.bottomMargin = dp(d, 10);
        card.addView(thin, tl);

        final LinearLayout body = new LinearLayout(a);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(d, 18), 0, dp(d, 18), dp(d, 18));
        final Line bar = new Line(a, (host.muted() & 0x00FFFFFF) | 0x33000000, host.accent());
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(-1, dp(d, 6)); pl.bottomMargin = dp(d, 12);
        body.addView(bar, pl);
        final TextView[] steps = new TextView[ROWS.length];
        for (int i = 0; i < ROWS.length; i++) {
            steps[i] = host.text(ROWS[i], 14, host.muted(), false);
            steps[i].setPadding(0, dp(d, 5), 0, dp(d, 5));
            body.addView(steps[i]);
        }
        card.addView(body);
        top.addView(card, new LinearLayout.LayoutParams(-1, -2));
        host.finishGroup(top);

        host.section(page, "Root app");
        LinearLayout apps = host.group(page);
        final View[] rows = new View[APPS.length];
        final TextView[] notes = new TextView[APPS.length], marks = new TextView[APPS.length];
        for (int i = 0; i < APPS.length; i++) {
            LinearLayout r = new LinearLayout(a);
            r.setGravity(Gravity.CENTER_VERTICAL);
            r.setPadding(dp(d, 18), dp(d, 16), dp(d, 18), dp(d, 16));
            r.setMinimumHeight(dp(d, 76));
            LinearLayout.LayoutParams il = new LinearLayout.LayoutParams(dp(d, 44), dp(d, 44)); il.setMarginEnd(dp(d, 16));
            r.addView(host.badge(APPS[i][2]), il);
            LinearLayout l = new LinearLayout(a);
            l.setOrientation(LinearLayout.VERTICAL);
            TextView name = host.text(APPS[i][1], 18, host.ink(), false);
            name.setText(APPS[i][1]);
            notes[i] = host.text("Checking…", 14, host.muted(), false);
            notes[i].setPadding(0, dp(d, 4), 0, 0);
            l.addView(name); l.addView(notes[i]);
            r.addView(l, new LinearLayout.LayoutParams(0, -2, 1));
            marks[i] = host.text("", 22, host.accent(), false);
            r.addView(marks[i]);
            rows[i] = r;
            apps.addView(r, new LinearLayout.LayoutParams(-1, -2));
        }
        host.finishGroup(apps);

        host.section(page, "Last update");
        LinearLayout last = host.group(page);
        final TextView lastText = host.text("Checking…", 15, host.ink(), false);
        lastText.setPadding(dp(d, 20), dp(d, 18), dp(d, 20), dp(d, 18));
        last.addView(lastText, new LinearLayout.LayoutParams(-1, -2));
        host.finishGroup(last);

        host.section(page, "How it works");
        host.explanation(page, "Pixel Suite finds your root app by itself. When a system update installs, it patches the new system the same way that app does, before you restart.");
        host.explanation(page, "Your current system keeps its root, so the phone can always go back to it. The bootloader is never touched.");
        host.explanation(page, "Hold the card to run a test. It patches the other slot, checks it and puts the original back.");

        final State[] shown = {cached(a)};
        final boolean[] folded = {p.getBoolean("folded", true)}, first = {true}, busy = {false}, alive = {true};
        body.setVisibility(folded[0] ? View.GONE : View.VISIBLE);
        arrow.setRotation(folded[0] ? 90 : 270);

        final Runnable show = new Runnable() { public void run() {
            State s = shown[0];
            boolean supported = s != null && s.root && s.supported();
            title.setText(supported ? I18n.cs("Keep {0} through updates").toString().replace("{0}", s.name) : I18n.cs("Keep root through updates"));
            status.setText(line(s));
            status.setTextColor(tone(s, host));
            keep.setOnCheckedChangeListener(null);
            keep.setChecked(s != null && s.on && supported);
            keep.setEnabled(s != null && !busy[0] && (supported || s.on));
            if (first[0]) keep.jumpDrawablesToCurrentState();
            int at = row(s);
            boolean live = at >= 0 && at < 5;
            thin.setVisibility(folded[0] && live ? View.VISIBLE : View.GONE);
            float done = at < 0 ? 0f : Math.min(1f, (at + (live ? 0.5f : 0f)) / 5f);
            thin.to(done); bar.to(done);
            for (int i = 0; i < steps.length; i++) {
                String mark = at > i ? "✓  " : at == i ? "•  " : "◦  ";
                steps[i].setText(mark + I18n.t(ROWS[i]).replace("{0}", supported ? s.name : I18n.t("your root app")));
                steps[i].setTextColor(at > i ? GREEN : at == i ? host.accent() : host.muted());
            }
            for (int i = 0; i < APPS.length; i++) {
                boolean mine = s != null && APPS[i][0].equals(s.id);
                rows[i].setAlpha(s == null || mine ? 1f : 0.38f);
                marks[i].setText(mine ? "✓" : "");
                notes[i].setText(s == null ? I18n.t("Checking…") : mine ? I18n.t("Found on this phone") + (s.version.isEmpty() ? "" : " · " + s.version) : I18n.t("Not on this phone"));
            }
            if (s == null) lastText.setText(I18n.t("Checking…"));
            else if (!s.root) lastText.setText(I18n.t("Root access is needed"));
            else if ("ok".equals(s.lastResult)) lastText.setText(I18n.t("Updated to {0} with root kept.").replace("{0}", s.lastBuild));
            else if ("fellback".equals(s.lastCode)) lastText.setText(I18n.t("The update didn't start, so the phone went back to the previous system. Root was kept."));
            else if ("paused".equals(s.lastCode)) lastText.setText(I18n.t("Updated to {0} with root. Some modules were paused to get past a stuck start. Turn them back on in your root app when they support this system.").replace("{0}", s.lastBuild));
            else if ("stuck".equals(s.lastCode)) lastText.setText(I18n.t("The new system didn't finish starting, even with modules paused."));
            else lastText.setText(I18n.t("No system update since this was turned on"));
            keep.setOnCheckedChangeListener((b, value) -> {
                if (busy[0]) return;
                busy[0] = true; keep.setEnabled(false);
                final Runnable me = this;
                host.io(() -> {
                    final String problem;
                    if (value) problem = turnOn(a); else { turnOff(a); problem = null; }
                    if (value && problem == null) { prepare(); }
                    final State st = fresh(a);
                    if (value && problem == null && "prepare".equals(st.job) && ("fail".equals(st.result) || "skip".equals(st.result))) Health.problem("RootKeep", "prepare", st.text + " (" + st.detail + ")");
                    MAIN.post(() -> {
                        busy[0] = false; shown[0] = st;
                        if (problem != null) AppToast.makeText(a, I18n.cs(problem), Toast.LENGTH_LONG).show();
                        if (alive[0]) me.run();
                    });
                });
            });
            first[0] = false;
        } };
        show.run();

        card.setScaleX(0.9f); card.setScaleY(0.86f); card.setAlpha(0f);
        card.post(() -> bloom(card));

        head.setOnClickListener(v -> {
            folded[0] = !folded[0];
            p.edit().putBoolean("folded", folded[0]).apply();
            arrow.animate().rotation(folded[0] ? 90 : 270).setDuration(folded[0] ? 170 : 300).start();
            if (folded[0]) {
                body.animate().cancel();
                body.setPivotY(0);
                body.animate().alpha(0f).scaleY(0.86f).setDuration(170).setInterpolator(new AccelerateInterpolator(1.4f)).withEndAction(() -> { body.setVisibility(View.GONE); body.setAlpha(1f); body.setScaleY(1f); show.run(); }).start();
            } else {
                body.setVisibility(View.VISIBLE);
                show.run();
                body.setScaleX(0.9f); body.setScaleY(0.86f); body.setAlpha(0f);
                bloom(body);
            }
        });
        head.setOnLongClickListener(v -> {
            State s = shown[0];
            if (s == null || !s.on || !s.supported() || s.running() || s.restored || busy[0]) return true;
            v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            busy[0] = true;
            AppToast.makeText(a, I18n.cs("Testing…"), Toast.LENGTH_SHORT).show();
            host.io(() -> {
                Root.global("(setsid sh " + D + "/psota.sh selftest page </dev/null >/dev/null 2>&1 &); true");
                MAIN.postDelayed(() -> busy[0] = false, 1500);
            });
            return true;
        });

        final Runnable[] poll = new Runnable[1];
        poll[0] = () -> {
            if (!alive[0]) return;
            host.io(() -> {
                final State st = fresh(a);
                MAIN.post(() -> {
                    if (!alive[0]) return;
                    boolean changed = shown[0] == null || !st.sig().equals(shown[0].sig());
                    boolean was = shown[0] != null && shown[0].running();
                    if (!busy[0] && changed) {
                        if ("fail".equals(st.result) && was && !"patchtest".equals(st.job)) Health.problem("RootKeep", st.job, st.text + " (" + st.detail + ")");
                        shown[0] = st; show.run();
                    }
                    MAIN.postDelayed(poll[0], st.running() || st.restored || busy[0] ? 1000 : 4000);
                });
            });
        };
        poll[0].run();
        card.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { }
            @Override public void onViewDetachedFromWindow(View v) { alive[0] = false; }
        });
    }

    private static void bloom(final View v) {
        v.animate().cancel();
        v.setPivotX(v.getWidth() / 2f); v.setPivotY(0);
        v.animate().alpha(1f).setDuration(120).start();
        ValueAnimator grow = ValueAnimator.ofFloat(0f, 1f);
        grow.setDuration(420);
        grow.setInterpolator(new OvershootInterpolator(1.35f));
        grow.addUpdateListener(an -> { float f = (Float) an.getAnimatedValue(); v.setScaleX(0.9f + 0.1f * f); v.setScaleY(0.86f + 0.14f * f); });
        grow.start();
    }

    private static int dp(float d, int v) { return Math.round(v * d); }

    private static final class Line extends View {
        private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private float shown, target = -1;
        private ValueAnimator glide;
        Line(Context c, int trackColor, int fillColor) { super(c); track.setColor(trackColor); fill.setColor(fillColor); }
        void to(float v) {
            if (v == target) return;
            target = v;
            if (glide != null) glide.cancel();
            glide = ValueAnimator.ofFloat(shown, v);
            glide.setDuration(260);
            glide.setInterpolator(new DecelerateInterpolator(1.8f));
            glide.addUpdateListener(an -> { shown = (Float) an.getAnimatedValue(); invalidate(); });
            glide.start();
        }
        @Override protected void onDraw(Canvas c) {
            float h = getHeight(), rad = h / 2f;
            r.set(0, 0, getWidth(), h);
            c.drawRoundRect(r, rad, rad, track);
            if (shown > 0) {
                float wide = Math.max(h, getWidth() * shown);
                if (getLayoutDirection() == LAYOUT_DIRECTION_RTL) r.set(getWidth() - wide, 0, getWidth(), h); else r.set(0, 0, wide, h);
                c.drawRoundRect(r, rad, rad, fill);
            }
        }
    }
}
