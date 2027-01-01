package io.github.pixelsuite;

import android.content.Context;
import android.util.Log;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;

final class TubeShorts {
    private TubeShorts() {}
    static final String KEY = "pixelsuite_x_tube_shorts", HEALTH = "kit_tube_shorts", APP = "com.google.android.youtube"; private static final String TAG = "TubeShorts", MAKER = "No input function object provided to ElementTypeConverterFlat", EMPTY = "EmptyComponent";
    private static final String APPS = "com.google.android.youtube app.morphe.android.youtube app.revanced.android.youtube app.rvx.android.youtube"; private static volatile boolean sSaid;

    static void hook(final PixelKit.Kit k) {
        if (!k.place) return; final Context c = PixelKit.sContext;
        new Thread(() -> { try { parts(c, k.cl); } catch (Throwable t) { Health.problem(HEALTH, "Feed", "Shorts and posts still show in YouTube: this version changed: " + t.getMessage()); } }).start();
    }
    private static void parts(Context c, ClassLoader cl) throws Exception {
 DexLook.prepare(c, MAKER, EMPTY); Method make = null; for (Method m : DexLook.methods(c, cl, MAKER)) if (m.getParameterTypes().length >= 4 && !m.getReturnType().isPrimitive()) make = m; if (make == null) throw new IllegalStateException("no maker");
        final Class<?> empty = DexLook.maker(c, cl, EMPTY); Method start = null; if (empty == null || !make.getReturnType().isAssignableFrom(empty)) throw new IllegalStateException("no empty part"); final Class<?> page = make.getParameterTypes()[0], place = make.getParameterTypes()[1];
        for (Method m : empty.getDeclaredMethods()) if (Modifier.isStatic(m.getModifiers()) && m.getParameterTypes().length == 1 && m.getParameterTypes()[0] == page) start = m; final Method begin = start; if (begin != null) begin.setAccessible(true);
        Field path = null; for (Field f : place.getDeclaredFields()) if (f.getType() == StringBuilder.class && !Modifier.isStatic(f.getModifiers())) path = f; if (path == null) throw new IllegalStateException("parts have no place"); path.setAccessible(true); final Field where = path; final Constructor<?> plain = empty.getDeclaredConstructor(); plain.setAccessible(true);
        Xp.hookMethod(make, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) {
            if (PixelKit.value(KEY) == 0 || p.args[1] == null) return;
            try { StringBuilder at = (StringBuilder) where.get(p.args[1]); if (at == null) return; if (!sSaid) { sSaid = true; Health.solved(HEALTH, "Feed"); } boolean gone = at.indexOf("shorts") >= 0 && row(at) || post(at); if (!gone) return; Object none = null; if (begin != null) { Object b = begin.invoke(null, p.args[0]); if (empty.isInstance(b)) none = b; else for (Field f : b.getClass().getDeclaredFields()) if (f.getType() == empty) { f.setAccessible(true); none = f.get(b); } } p.setResult(none == null ? plain.newInstance() : none); }
            catch (Throwable t) { Health.problem(HEALTH, "Feed", "Shorts and posts still show in YouTube: " + t); }
        } });
 TubeWide.hook(cl);
        TubeGrid.hook(cl, n -> { StringBuilder at = new StringBuilder(n); return row(at) || post(at); });
    }

    private static boolean row(StringBuilder at) { return at.indexOf("shorts_shelf") >= 0 || at.indexOf("shorts_grid_shelf") >= 0 || at.indexOf("inline_shorts") >= 0 || at.indexOf("shorts_video_cell") >= 0 && at.indexOf("shorts_grid") < 0; }

    private static final String[] POSTS = {"post_base_wrapper", "post_shelf", "image_post_root", "images_post_root", "images_post_slim", "images_post_responsive", "text_post_root", "text_post_responsive", "poll_post_root", "poll_post_responsive", "post_responsive_root", "shared_post_root", "videos_post_root", "mini_game_card", "in_feed_survey", "slimline_survey", "feed_nudge"};
    private static boolean post(StringBuilder at) { if (at.indexOf("post") < 0 && at.indexOf("survey") < 0 && at.indexOf("mini_game") < 0 && at.indexOf("feed_nudge") < 0) return false;   for (String s : POSTS) if (at.indexOf(s) >= 0) return true; return false; }

    private static final String SHORTS = "shorts_home shorts_search shorts_subscriptions", JUNK = "community_posts community_posts_home community_posts_subscriptions posts_shelf image_shelf comments_section_in_home_feed playables surveys";

    static String command(boolean on) {
        String script = "for P in " + APPS + "; do D=/data/user/0/$P/shared_prefs; [ -d $D ] || continue; for N in morphe revanced; do ls $D | grep -q \"^$N\" || continue; am force-stop $P; F=$D/${N}_prefs.xml; [ -f $F ] || echo \"<?xml version='1.0' encoding='utf-8' standalone='yes' ?><map></map>\" > $F; sed -i 's#<map */>#<map></map>#' $F; "
                + "B=$D/suite_before; " + (on ? "[ -f $B ] || for K in " + JUNK + "; do grep -oE \"<boolean name=\\\"${N}_hide_$K\\\" value=\\\"[a-z]*\\\" */>\" $F; done > $B; " : "")
                + "for K in " + SHORTS + " " + JUNK + "; do sed -i \"s#<boolean name=\\\"${N}_hide_$K\\\" value=\\\"[a-z]*\\\" */>##\" $F; done; for K in " + SHORTS + (on ? " " + JUNK : "") + "; do sed -i \"s#</map>#<boolean name=\\\"${N}_hide_$K\\\" value=\\\"" + on + "\\\" /></map>#\" $F; done; " + (on ? "" : "[ -f $B ] && { while read -r W; do sed -i \"s#</map>#$W</map>#\" $F; done < $B; rm -f $B; }; ") + " chown $(stat -c %u:%g $D) $F; chmod 660 $F; restorecon $F; done; done; [ -d /data/user/0/" + APP + "/shared_prefs ] && { ls /data/user/0/" + APP + "/shared_prefs | grep -qE '^(morphe|revanced)' || am force-stop " + APP + "; }; true";
        return PixelKit.command(KEY, on ? "1" : "0") + "; echo " + android.util.Base64.encodeToString(script.getBytes(java.nio.charset.StandardCharsets.UTF_8), android.util.Base64.NO_WRAP) + " | base64 -d > /data/local/tmp/suite-shorts.sh; { nsenter -t 1 -m -- /system/bin/sh /data/local/tmp/suite-shorts.sh || sh /data/local/tmp/suite-shorts.sh; }; rm -f /data/local/tmp/suite-shorts.sh; true";
    }

    static void verify(final Context c) {
        new Thread(() -> { try {
            Thread.sleep(6000); final String look = "for P in " + APPS + "; do D=/data/user/0/$P/shared_prefs; [ -d $D ] || continue; for N in morphe revanced; do F=$D/${N}_prefs.xml; [ -f $F ] || continue; grep -qE \"${N}_hide_shorts_home\\\" value=\\\"true\" $F && grep -qE \"${N}_hide_community_posts_home\\\" value=\\\"true\" $F && echo yes || echo no; done; done; true"; List<String> l = Root.global(look); if (l == null || l.isEmpty() || !"1".equals(android.provider.Settings.Secure.getString(c.getContentResolver(), KEY))) { Health.solved(HEALTH, "Setting"); return; }

            if (l.contains("no")) { List<String> busy = Root.global("for P in " + APPS + "; do for p in $(pidof $P); do [ $(cat /proc/$p/oom_score_adj) -lt 700 ] && echo busy; done; done; true"); if (busy != null && busy.isEmpty()) { Root.run(command(true)); Thread.sleep(400); List<String> now = Root.global(look); if (now != null) l = now; Health.trace(TAG, "YouTube's own setting was off, set again: " + l); } }
            if (l.contains("no")) Health.problem(HEALTH, "Setting", "Your YouTube shows Shorts or posts again: its own setting is off. It's turned on again when YouTube is closed"); else Health.solved(HEALTH, "Setting");
        } catch (Throwable t) { Log.w(TAG, "verify: " + t); } }, "TubeShorts").start();
    }

    static boolean patched() { List<String> l = Root.global("ls /data/user/0/" + APP + "/shared_prefs 2>/dev/null; true"); if (l != null) for (String f : l) if (f.startsWith("morphe") || f.startsWith("revanced")) return true; return false; }
}
