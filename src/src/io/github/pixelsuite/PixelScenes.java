package io.github.pixelsuite;

import io.github.pixelsuite.PixelScene.Stage;

final class PixelScenes {
    private PixelScenes() {}
    private static final float W = Stage.W; private static final String X = PixelKit.PREFIX, SPEAKER = "page_sound", BELL = "icon_volume";

    private static int slider(PixelScene.Stage s, float t) { float was = s.t; s.t = Math.max(0, t); float v = 0.25f + 0.6f * s.smooth(0.9f, 2.8f); s.t = was; return Math.round(v * 100); }
    private static void rolling(PixelScene.Stage s, float x, float y, float size, int color) {
        float step = 0.19f, n = (float) Math.floor(s.t / step), f = Math.min(1, (s.t / step - n)); f = 1 - (1 - f) * (1 - f) * (1 - f); String now = String.valueOf(slider(s, n * step)), old = String.valueOf(slider(s, (n - 1) * step)); float digit = s.measure("0", size, 700), sign = s.measure("%", size, 700), left = x - (digit * now.length() + sign) / 2, line = size * 1.1f; int alpha = color >>> 24;
        for (int i = 0; i < now.length(); i++) { String a = old.length() == now.length() ? old.substring(i, i + 1) : "", b = now.substring(i, i + 1); float at = left + digit * (i + 0.5f); if (a.equals(b)) { s.write(b, at, y, size, color, 700, 1); continue; } if (f < 0.98f) s.write(a, at, y - line * f, size, color & 0xffffff | Math.round(alpha * (1 - f)) << 24, 700, 1); s.write(b, at, y + line * (1 - f), size, color & 0xffffff | Math.round(alpha * f) << 24, 700, 1); }
        s.write("%", left + digit * now.length() + sign / 2, y, size, color, 700, 1);
    }
    static void fill(PixelScene v, String page) {
        if ("google_feed".equals(page)) { feed(v, SideFeed.KEY_HOME, "Google feed", false); feed(v, SideFeed.KEY_LOCK, "Google feed on the lock screen", true); feed(v, SideFeed.LINKS, "Open stories without unlocking", true); return; }
        for (PixelKit.Option o : PixelKit.options().values()) if (page.equals(o.page) && !o.always) { option(v, o.key, o.title); if (o.key.equals(PixelDesk.KEY)) option(v, DeskSets.KEY, "Sets"); }
    }

    private static void feed(PixelScene v, final String key, String title, final boolean lock) {
        final boolean links = key.equals(SideFeed.LINKS); v.add(key, title, links ? 6f : 5f, s -> {
            if (lock) lock(s, 1, 1, false); else home(s, 0.1f); int side = SideFeed.side(s.context, lock); boolean on = links || s.on; float in = on ? s.smooth(0.7f, 1.5f) - s.smooth(links ? 5f : 3.6f, links ? 5.8f : 4.4f) : 0; if (s.t > 0.4f && s.t < 1.6f) s.finger(side > 0 ? W - 24 - 200 * s.smooth(0.7f, 1.5f) : 24 + 200 * s.smooth(0.7f, 1.5f), 120, s.during(0.4f, 1.5f)); if (in < 0.01f) return;
            float x = side * W * (1 - in); s.box(x, 0, W, s.H, 0, 0xFFF7F7F8); s.write("Google", x + 26, 26, 17, 0xFF4C8DF6, 700, 0); s.dot(x + W - 32, 26, 11, 0xFFC9CBD2); for (int i = 0; i < 2; i++) { float y = 48 + i * 76; s.box(x + 18, y, W - 36, 68, 16, 0xFFFFFFFF); s.box(x + 28, y + 10, 72, 48, 10, i == 0 ? 0xFF8FB7F9 : 0xFFF7B88F); s.box(x + 114, y + 16, 190, 8, 4, 0xFF4A4C55); s.box(x + 114, y + 32, 150, 8, 4, 0xFF9A9CA6); s.box(x + 114, y + 48, 70, 6, 3, 0xFFC9CBD2); }
            if (links) { s.tap(200, 82, 2.1f); float open = s.on ? s.in(2.5f) - s.in(4.3f) : 0; if (open > 0.02f) { s.c.save(); s.c.scale(0.9f + 0.1f * open, 0.9f + 0.1f * open, W / 2, s.H / 2); s.box(0, 0, W, s.H + 20, 18, Stage.alpha(0xFFFFFFFF, open)); s.box(20, 14, W - 40, 28, 14, Stage.alpha(0xFFE9EAEE, open)); s.write("example.com", 40, 28, 12.5f, Stage.alpha(0xFF4A4C55, open), 500, 0); s.box(20, 54, W - 40, 74, 14, Stage.alpha(0xFF8FB7F9, open)); for (int i = 0; i < 3; i++) s.box(20, 140 + i * 16, W - 40 - i * 60, 8, 4, Stage.alpha(0xFFC9CBD2, open)); s.c.restore(); } else if (!s.on && s.t > 2.4f && s.t < 4.6f) { s.dot(W / 2, 120, 32, 0xE6202126); s.system("touch_lock", W / 2, 120, 32, 0xFFFFFFFF); } }
        });
    }
    private static void opened(Stage s, int what, float open) {
        if (open < 0.02f) return; s.c.save(); s.path.reset(); s.r.set(W / 2 - 43, 29, W / 2 + 43, 191); s.path.addRoundRect(s.r, 14, 14, android.graphics.Path.Direction.CW); s.c.clipPath(s.path); s.fill.setColor(Stage.alpha(what == 3 ? 0xFFF7F7F8 : 0xFF000000, open)); s.c.drawRect(s.r, s.fill);
        if (what == 3) { int[] c = {0xFFEA4335, 0xFFFBBC04, 0xFF34A853, 0xFF4C8DF6}; for (int i = 0; i < 4; i++) s.box(W / 2 - 32, 66 + i * 14, 64, 40, 8, Stage.alpha(c[i], open)); } else { s.app(3, W / 2, 100, 44 * open, open); s.ring(W / 2, 170, 11 * open, 3, Stage.alpha(0xFFFFFFFF, open)); } s.c.restore();
    }
    private static void option(PixelScene v, final String key, String title) {
        if (key.startsWith(X + "icon_") && !key.equals(X + "icon_battery")) { bar(v, key, title); return; }
        switch (key) {
            case X + "bar_sleep": v.add(key, title, 4.4f, s -> {
                home(s, 0); float dark = s.on ? s.during(1.75f, 3.5f) : 0;
                s.tap(196, 26, 1.2f); s.tap(196, 26, 1.5f);
                s.fill.setColor(Stage.alpha(0xFF000000, dark)); s.c.drawRect(0, 0, W, s.H, s.fill);
            }); break;
            case X + "volume_media": volume(v, key, title, 0); break;
            case X + "volume_first": volume(v, key, title, 1); break;
            case X + "safe_volume": volume(v, key, title, 2); break;
            case X + "touch_through": v.add(key, title, 4.6f, s -> {
                phone(s, 0); s.fill.setColor(0x4DFF9F43); s.c.drawRect(0, 0, W, s.H, s.fill); s.write("Night filter", W / 2, 40, 14, 0xE6FFFFFF, 500, 1);
                float y = 158; boolean opened = s.on; float p = opened ? s.in(1.3f) : 0;
                s.box(86, y - 26, 221, 52, 26, Stage.alpha(0xFF4C8DF6, 1)); s.write(p > 0.5f ? "Opened" : "Open", W / 2, y, 16, 0xFFFFFFFF, 500, 1);
                if (p > 0) s.ring(W / 2, y, 120 * p, 3, Stage.alpha(0xFFFFFFFF, 1 - p)); s.tap(W / 2, y, 1.1f);
                if (!opened) s.toast("Nothing happens: the filter blocks the tap", 236, s.during(1.7f, 3.9f));
            }); break;
            case X + "links_ask": v.add(key, title, 4.6f, s -> {
                s.wallpaper(0.5f); s.box(60, 26, 273, 40, 20, 0xE62A2B30); s.write("youtube.com/watch", W / 2, 46, 14, 0xFF7FB2FF, 500, 1); s.tap(W / 2, 46, 0.8f);
                float p = s.in(1.2f), y = 130 + 60 * (1 - p); s.box(70, y - 44, 253, 88, 26, Stage.alpha(0xFF2A2B30, p));
                if (s.on) { s.app(5, 146, y - 8, 42, p); s.app(2, 246, y - 8, 42, p); s.write(s.appName(5), 146, y + 27, 11.5f, Stage.alpha(0xD9FFFFFF, p), 400, 1); s.write(s.appName(2), 246, y + 27, 11.5f, Stage.alpha(0xD9FFFFFF, p), 400, 1); }
                else { s.app(2, W / 2, y - 8, 42, p); s.write(s.appName(2), W / 2, y + 27, 11.5f, Stage.alpha(0xD9FFFFFF, p), 400, 1); }
            }); break;
            case X + "pin_days": v.add(key, title, 5f, s -> {
                s.wallpaper(0.35f); s.write(I18n.t("Day {0}").replace("{0}", String.valueOf(Math.max(1, Math.min(4, 1 + (int) (s.t / 0.8f))))), W / 2, 40, 22, 0xFFFFFFFF, 500, 1);
                float x = W / 2, y = 124; boolean asks = !s.on && s.t > 2.5f; float p = s.in(2.5f);
                if (asks) { for (int i = 0; i < 6; i++) s.ring(x - 60 + i * 24, y, 6 * p, 1.6f, 0xFFFFFFFF); s.write("PIN required after 72 hours", x, y + 34, 13, Stage.alpha(0xCCFFFFFF, p), 400, 1); }
                else { print(s, x, y, 0xFFFFFFFF); float hit = (s.t % 0.8f) / 0.8f; s.ring(x, y, 30 + 26 * hit, 2.4f, Stage.alpha(0xFF4C8DF6, 1 - hit)); }
            }); break;
            case X + "logs": question(v, key, title, "Allow access to all device logs?"); break;
            case X + "clip_toast": message(v, key, title, 2, "pasted from your clipboard"); break;
            case X + "tap_collapse": v.add(key, title, 4.8f, s -> {
                home(s, 0); float open = 1 - (s.on ? s.in(1.6f) : 0); control(s, open, s.t > 1.2f); if (open > 0.5f) s.tap(tileX(1), 146, 1.1f);
            }); break;
            case X + "quiet_screen_on": v.add(key, title, 4.8f, s -> {
                home(s, 0.1f); float p = s.during(0.7f, 4.1f), shake = s.on || s.t > 1.6f || s.t < 0.7f ? 0 : (float) Math.sin(s.t * 70) * 3;
                s.c.save(); s.c.translate(shake, -70 * (1 - Math.min(1, p))); s.card(22, 52, 349, 66, 1, s.appName(1), "See you at eight?", Math.min(1, p)); s.c.restore();
                if (!s.on) for (int i = 0; i < 2; i++) { float q = (s.t - 0.8f - i * 0.25f) / 0.8f; if (q > 0 && q < 1) { s.ring(56, 85, 24 + 40 * q, 2.4f, Stage.alpha(0xFF7FB2FF, 1 - q)); } }
                else s.system("icon_volume", 343, 85, 18, Stage.alpha(0xCCFFFFFF, p));
            }); break;
            case X + "low_battery": question(v, key, title, "Battery low: 20% left"); break;
            case X + "notif_icons": v.add(key, title, 4.6f, s -> {
                s.wallpaper(0.1f); s.write(s.time, 44, 94, 30, 0xFFFFFFFF, 600, 0); float x = 44 + s.measure(s.time, 30, 600) + 24;
                String[] apps = {"com.whatsapp", "org.telegram.messenger", "com.google.android.googlequicksearchbox", "com.google.android.youtube", "com.android.mms", "com.android.chrome"};
                for (int i = 0; i < apps.length; i++) { float p = i < 2 || !s.on ? (i < 2 ? 1 : 0) : s.in(0.9f + i * 0.14f); if (p > 0.02f) s.icon(apps[i], x + 8 + i * 38, 94, 30 * p); }
                float d = s.on ? 1 - s.in(1f) : 1; if (d > 0.02f) for (int i = 0; i < 3; i++) s.box(x + 72 + i * 8, 92, 4, 4, 1.5f, Stage.alpha(0xFFFFFFFF, d));
            }); break;
            case X + "never_sleep": v.add(key, title, 4.6f, s -> {
                phone(s, 0.2f); s.box(86, 20, 221, 172, 22, 0xF01C1D21); String[] rows = {"1 minute", "5 minutes", "10 minutes", "Never"}; float pick = s.on ? s.in(2f) : 0;
                for (int i = 0; i < 4; i++) { float p = i < 3 ? 1 : s.on ? s.in(0.9f) : 0; if (p < 0.02f) continue; float y = 46 + i * 40, mine = i == 1 ? 1 - pick : i == 3 ? pick : 0; if (mine > 0.02f) s.box(94, y - 17, 205, 34, 12, Stage.alpha(0x334C8DF6, mine));
                    s.write(rows[i], 110, y, 15, Stage.alpha(mine > 0.5f ? 0xFF5C9BFF : 0xFFFFFFFF, p), 500, 0); }
                if (s.on) s.tap(180, 166, 1.8f);
            }); break;
            case X + "a11y_direct": v.add(key, title, 4.8f, s -> {
                phone(s, 0.2f); float p = s.in(0.9f); if (p < 0.02f) return; s.c.save(); s.c.translate(0, 40 * (1 - p)); s.box(66, 26, 261, 160, 22, Stage.alpha(0xF01C1D21, p)); int w = Stage.alpha(0xFFFFFFFF, p);
                if (s.on) { s.app(3, W / 2, 70, 42, p); s.write("Use this app", 86, 132, 14, w, 500, 0); float t = s.in(2.4f); s.box(270, 121, 40, 22, 11, Stage.alpha(t > 0.5f ? 0xFF4C8DF6 : 0xFF4A4C52, p)); s.box(273 + 18 * t, 124, 16, 16, 8, w); s.tap(290, 132, 2.2f); }
                else { s.write("Accessibility", 86, 50, 15, w, 600, 0); for (int i = 0; i < 4; i++) { s.box(86, 76 + i * 26, 130 - i * 16, 8, 4, Stage.alpha(0x40FFFFFF, p)); s.box(284, 73 + i * 26, 24, 14, 7, Stage.alpha(0x26FFFFFF, p)); } }
                s.c.restore();
            }); break;
            case X + "overlay_direct": v.add(key, title, 4.8f, s -> {
                phone(s, 0.2f); float p = s.in(0.9f); if (p < 0.02f) return; s.c.save(); s.c.translate(0, 40 * (1 - p)); s.box(66, 26, 261, 160, 22, Stage.alpha(0xF01C1D21, p)); int w = Stage.alpha(0xFFFFFFFF, p);
                if (s.on) { s.icon("com.whatsapp", W / 2, 72, 42 * p); s.write("Display over other apps", 86, 132, 14, w, 500, 0); float t = s.in(2.4f); s.box(270, 121, 40, 22, 11, Stage.alpha(t > 0.5f ? 0xFF4C8DF6 : 0xFF4A4C52, p)); s.box(273 + 18 * t, 124, 16, 16, 8, w); s.tap(290, 132, 2.2f); }
                else { String[] apps = {"com.android.chrome", "org.telegram.messenger", "com.google.android.youtube", "com.whatsapp"}; for (int i = 0; i < 4; i++) { s.icon(apps[i], 92, 50 + i * 36, 24 * p); s.box(114, 46 + i * 36, 120 - i * 14, 8, 4, Stage.alpha(0x40FFFFFF, p)); } }
                s.c.restore();
            }); break;
            case X + "clock_date": v.add(key, title, 4.4f, s -> clockMore(s, "Tue 22", false)); break;
            case X + "clock_power": v.add(key, title, 5f, s -> clockMore(s, String.format(java.util.Locale.US, "%.1f W", 27.4f + 0.6f * (float) Math.sin(Math.floor(s.t * 1.2f) * 2.1f)), true)); break;
            case X + "open_notifs": v.add(key, title, 4.8f, s -> {
                s.wallpaper(0); s.glass(1); float p = s.on ? s.in(1.1f) : 0; String[] apps = {"com.whatsapp", "org.telegram.messenger"}, names = {"Family", "Telegram"}; float y = 22;
                for (int i = 0; i < 2; i++) { float h = 46 + 38 * p; s.box(50, y, W - 100, h, 20, 0x40FFFFFF); s.icon(apps[i], 76, y + 23, 26); s.write(names[i], 98, y + 16, 13, 0xFFFFFFFF, 600, 0); s.box(98, y + 28, 170, 7, 3.5f, 0x80FFFFFF);
                    if (p > 0.02f) for (int l = 0; l < 2; l++) s.box(98, y + 46 + l * 15, l == 0 ? 190 : 130, 7, 3.5f, Stage.alpha(0x80FFFFFF, p)); y += h + 8; }
            }); break;
            case X + "app_facts": v.add(key, title, 5.4f, s -> {
                phone(s, 0.2f); int w = 0xFFFFFFFF; float p = s.on ? s.in(1.5f) : 0; s.box(66, 20, 261, 172, 22, 0xF01C1D21); s.icon("com.android.chrome", 96, 48, 30 + 0 * p); s.write("Chrome", 120, 48, 16, w, 600, 0);
                for (int i = 0; i < 3; i++) s.box(302, 41 + i * 6, 3.5f, 3.5f, 1.75f, w); if (s.on) s.tap(304, 48, 0.9f);
                String[] rows = {I18n.t("Version code {0}").replace("{0}", "77820410"), I18n.t("Made for Android {0}, needs {1} or newer").replace("{0}", "17").replace("{1}", "12"), I18n.t("Installed {0}").replace("{0}", "14 Nov 2026"), I18n.t("Installed by {0}").replace("{0}", "Play Store")};
                for (int i = 0; i < 4; i++) { float q = s.on ? s.in(1.5f + i * 0.14f) : 0, y = 84 + i * 27; if (q < 0.98f) s.box(88, y - 4, 190 - i * 28, 8, 4, Stage.alpha(0x40FFFFFF, 1 - q)); if (q > 0.02f) s.write(rows[i], 88, y + 6 * (1 - q), 14, Stage.alpha(w, q), 400, 0); }
            }); break;
            case X + "anim_speed": v.add(key, title, 4.6f, s -> {
                home(s, 0.1f); float at = s.t % 2.3f, p = s.on ? Stage.bloom((at - 0.3f) / 0.32f) - Stage.bloom((at - 1.5f) / 0.32f) : Stage.bloom((at - 0.3f) / 0.85f) - Stage.bloom((at - 1.5f) / 0.75f); p = Math.max(0, p); if (p < 0.02f) return;
                float w = 40 + 200 * p, h = 40 + 140 * p; s.box(W / 2 - w / 2, 105 - h / 2, w, h, 12 + 14 * p, Stage.alpha(0xF21C1D21, Math.min(1, p * 3))); s.icon("com.android.chrome", W / 2, 105 - 40 * p, 34); if (p > 0.6f) for (int i = 0; i < 3; i++) s.box(W / 2 - 80, 100 + i * 18, 160 - i * 34, 8, 4, Stage.alpha(0x40FFFFFF, p));
            }); break;
            case X + "clock_size": case X + "clock_bold": v.add(key, title, 4.6f, s -> {
                s.wallpaper(0.1f); float p = s.on ? s.in(1.1f) : 0, y = 94, side = 34 - (false ? 22 * p : 0), k = false ? 1 + 0.28f * p : 1; boolean bold = key.equals(X + "clock_bold");
                s.box(16, 56, W - 32, 76, 24, 0x33000000); float size = 30 + (key.equals(X + "clock_size") ? 9 * p : 0);
                if (!bold || p < 0.98f) s.write(s.time, side + 8, y, size, Stage.alpha(0xFFFFFFFF, bold ? 1 - p : 1), 500, 0); if (bold && p > 0.02f) s.write(s.time, side + 8, y, size, Stage.alpha(0xFFFFFFFF, p), 800, 0);
                float x = W - side - 8; s.box(x - 40 * k, y - 10 * k, 40 * k, 20 * k, 7 * k, 0xFF55D17B); s.write("82", x - 20 * k, y, 13 * k, 0xFF10331C, 700, 1); s.system("icon_wifi", x - 60 * k, y, 24 * k, 0xFFFFFFFF); s.system("icon_bluetooth", x - 88 * k, y, 22 * k, 0xFFFFFFFF);
            }); break;
            case X + "share_hide": case X + "open_hide": v.add(key, title, 5f, s -> {
                phone(s, 0.35f); float in = s.in(0.3f), y = 24 + 60 * (1 - in), p = s.on ? s.in(1.6f) : 0; s.box(40, y, W - 80, 170, 26, Stage.alpha(0xF0242529, in)); s.write(key.equals(X + "share_hide") ? "Share" : "Open with", W / 2, y + 24, 14, Stage.alpha(0xFFFFFFFF, in), 600, 1);
                int[] apps = {2, 1, 4, 5, 6, 3, 0, 7}; int left = 0;
                for (int i = 0; i < 8; i++) { boolean go = i == 1 || i == 3 || i == 4 || i == 6; float fx = 78 + (i % 4) * 79, fy = y + 68 + (i / 4) * 60; if (go) { if (p < 0.98f) s.app(apps[i], fx, fy, 42 * (1 - p), in * (1 - p)); continue; }
                    float tx = 78 + left++ * 79, ty = y + 68; s.app(apps[i], Stage.mix(fx, tx, p), Stage.mix(fy, ty, p), 42, in); }
            }); break;
            case X + "text_hide": v.add(key, title, 5f, s -> {
                s.wallpaper(0.45f); s.box(50, 112, 293, 60, 20, 0xE6242529); s.box(125, 129, 111, 26, 6, 0x664C8DF6); s.write("Select some text here", 72, 142, 16, 0xFFFFFFFF, 400, 0); float p = s.on ? s.in(1.6f) : 0, in = s.in(0.4f), w = Stage.mix(300, 170, p);
                s.box(W / 2 - w / 2, 46, w, 44, 22, Stage.alpha(0xF23A3B40, in)); s.write("Copy", W / 2 - w / 2 + 38, 68, 14, Stage.alpha(0xFFFFFFFF, in), 500, 1); s.write("Select all", W / 2 - w / 2 + 112, 68, 14, Stage.alpha(0xFFFFFFFF, in), 500, 1);
                if (p < 0.9f) { s.app(4, W / 2 + 60, 68, 26, in * (1 - p)); s.app(1, W / 2 + 94, 68, 26, in * (1 - p)); s.app(5, W / 2 + 126, 68, 26, in * (1 - p)); }
            }); break;
            case X + "rotate_hide": v.add(key, title, 4.6f, s -> {
                boolean line = false, dots = false, rotate = key.equals(X + "rotate_hide"); float p = s.on ? s.in(1.2f) : 0; s.wallpaper(0.15f);
                if (dots || line) s.box(40, line ? -30 : 34, W - 80, 220, 26, 0xF0F4F5F7); if (dots || line) for (int i = 0; i < 4; i++) s.box(66, (line ? 24 : 86) + i * 28, i % 2 == 0 ? 220 : 160, 12, 6, 0x22000000);
                if (dots) for (int i = 0; i < 3; i++) s.dot(W / 2 - 9 + i * 9, 52, 2.6f, Stage.alpha(0xFF6B6E75, 1 - p));
                if (line) s.box(W / 2 - 52, 172, 104, 4.4f, 2.2f, Stage.alpha(0xFF1B1C20, 1 - p));
                if (rotate) { s.write(s.time, W / 2, 80, 48, 0xFFFFFFFF, 500, 1); float a = s.in(0.5f) * (1 - p), x = W - 74, y = 148; if (a > 0.02f) { s.box(x - 22, y - 22, 44, 44, 22, Stage.alpha(0xF0F4F5F7, a)); s.ring(x, y, 9, 2, Stage.alpha(0xFF1B1C20, a)); arrow(s, x + 9, y + 1, false, Stage.alpha(0xFF1B1C20, a)); } }
                if (false) { s.write(s.time, W / 2, 80, 48, 0xFFFFFFFF, 500, 1); float a = 1 - p; for (int i = 0; i < 2; i++) { float x = i == 0 ? 70 : W - 70; s.box(x - 22, 128, 44, 44, 22, Stage.alpha(0x40FFFFFF, a)); if (i == 0) { s.box(x - 4, 142, 8, 18, 2, Stage.alpha(0xFFFFFFFF, a)); s.box(x - 7, 139, 14, 7, 2, Stage.alpha(0xFFFFFFFF, a)); } else { s.box(x - 10, 143, 20, 14, 4, Stage.alpha(0xFFFFFFFF, a)); s.dot(x, 150, 4, Stage.alpha(0xFF55585F, a)); } } }
            }); break;
            case X + "sig_label": case X + "sig_roam": v.add(key, "Hide " + title, 4.2f, s -> {
                s.wallpaper(0.15f); float p = s.on ? 1 - s.in(1.3f) : 1; boolean wifi = false, label = key.equals(X + "sig_label"); if (wifi) { s.system("icon_wifi", W / 2, 94, 70, 0xFFFFFFFF); s.write("7", W / 2 + 36, 118, 24, Stage.alpha(0xFFFFFFFF, p), 700, 0); return; }
                float w = 46 * p, x = W / 2 - 34 + w / 2; signal(s, x, 94, 1, 0xFFFFFFFF); int c = Stage.alpha(0xFFFFFFFF, p); if (label) s.write("5G", x - 14, 84, 26, c, 700, 2); else if (key.equals(X + "sig_roam")) s.write("R", x - 16, 86, 26, c, 700, 2); else { float blink = 0.45f + 0.55f * (float) Math.abs(Math.sin(s.t * 5)); arrow(s, x - 28, 82, true, Stage.alpha(0xFFFFFFFF, p * blink)); arrow(s, x - 28, 108, false, Stage.alpha(0xFFFFFFFF, p * (1.45f - blink))); }
            }); break;
            case X + "speed_slow": v.add(key, title, 5f, s -> {
                s.wallpaper(0.15f); boolean fast = false; if (fast) { int every = s.on ? s.number(key, 1) : 4; int n = (int) (s.t / every); String[] now = {"1.24", "3.80", "9.41", "6.07", "12.6"}; float in = Math.min(1, (s.t - n * every) * 4); s.write(now[n % 5], W / 2, 82, 44, Stage.alpha(0xFFFFFFFF, 0.35f + 0.65f * in), 600, 1); s.write("MB/s", W / 2, 122, 20, 0xCCFFFFFF, 500, 1); return; }
                boolean slow = s.t < 1.8f || s.t > 3.9f; float a = s.on ? s.during(1.8f, 3.9f) : 1; s.write(slow ? "0.42" : "8.35", W / 2, 82, 44, Stage.alpha(0xFFFFFFFF, a), 600, 1); s.write(slow ? "KB/s" : "MB/s", W / 2, 122, 20, Stage.alpha(0xCCFFFFFF, a), 500, 1);
            }); break;
            case X + "alarm_soon": v.add(key, title, 5f, s -> {
                s.wallpaper(0.15f); int h = s.number(key, 3); float t = Math.min(1, s.t / 3.4f); float left = 14 * (1 - t); boolean near = left <= h; s.write(Math.max(0, Math.round(left)) + " hours until 07:00", W / 2, 140, 15, 0xE6FFFFFF, 500, 1); float a = !s.on || near ? 1 : 0; s.system("alarm_soon", W / 2, 84, 56, Stage.alpha(0xFFFFFFFF, a));
            }); break;
            case X + "line_color": v.add(key, title, 4.2f, s -> {
                s.wallpaper(0.1f); float p = s.on ? s.in(1.1f) : 0; for (int i = 0; i < 4; i++) s.app(i, 78 + i * 79, 92, 46, 1); s.box(W / 2 - 66, 170, 132, 5, 2.5f, mix(0xFFFFFFFF, s.tone(key), p));
            }); break;
            case X + "speed": v.add(key, title, 5f, s -> {
                s.wallpaper(0.15f); float p = s.on ? s.in(1.1f) : 0; int n = (int) (s.t / 1.2f) % 4; String[] down = {"8.4 MB", "9.1 MB", "7.7 MB", "8.9 MB"}, up = {"312 KB", "268 KB", "401 KB", "355 KB"}; float in = Math.min(1, (s.t % 1.2f) * 5);
                if (p < 0.98f) { s.write("8.70", W / 2, 82, 40, Stage.alpha(0xFFFFFFFF, 1 - p), 600, 1); s.write("MB/s", W / 2, 120, 19, Stage.alpha(0xCCFFFFFF, 1 - p), 500, 1); }
                if (p > 0.02f) for (int i = 0; i < 2; i++) { float y = 78 + i * 42; int c = Stage.alpha(0xFFFFFFFF, p * (0.5f + 0.5f * in)); arrow(s, W / 2 - 62, y, i == 0, Stage.alpha(0xFFFFFFFF, p)); s.write(i == 0 ? up[n] : down[n], W / 2 - 38, y, 29, c, 600, 0); }
            }); break;
            case X + "popup_time": v.add(key, title, 6f, s -> {
                s.wallpaper(0.1f); int secs = s.on ? s.number(key, 5) : 5; float stay = 0.9f + 2.6f * (float) Math.min(1.5, Math.sqrt(secs / 12f)), a = s.during(0.6f, 0.6f + stay), left = Math.max(0, Math.min(1, 1 - (s.t - 0.6f) / stay)); s.card(22, Stage.mix(-60, 22, a), 349, 62, 1, s.appName(1), "See you there!", a);
                float w = 150; s.box(W / 2 - w / 2, 128, w, 5, 2.5f, 0x40FFFFFF); if (left > 0.02f) s.box(W / 2 - w / 2, 128, w * left, 5, 2.5f, 0xFFFFFFFF); s.write(secs >= 60 ? "1 minute" : secs + " seconds", W / 2, 156, 15, 0xE6FFFFFF, 500, 1);
            }); break;
            case X + "tile_color": case X + "tile_shape": v.add(key, title, 4.6f, s -> {
                s.wallpaper(0); s.glass(1); boolean shape = key.equals(X + "tile_shape"); float p = s.on ? s.in(1f) : 0, size = 58, r = shape ? Stage.mix(29, s.number(key, 1) == 2 ? 11 : 19, p) : 29; int color = shape ? 0xFFFFFFFF : mix(0xFFFFFFFF, s.tone(key), p);
                String[] glyph = {"icon_wifi", "icon_bluetooth", "icon_saver", "icon_hotspot", "icon_zen", "icon_airplane", "alarm_soon", "tile_shot"}; for (int i = 0; i < 8; i++) { boolean lit = i == 0 || i == 1 || i == 3 || i == 6; float x = 62 + (i % 4) * 68, y = 32 + (i / 4) * 74; s.box(x, y, size, size, r, lit ? color : 0x33FFFFFF); s.system(glyph[i], x + size / 2, y + size / 2, 26, lit ? shape ? 0xFF4C8DF6 : mix(0xFF4C8DF6, 0xFFFFFFFF, p) : 0xFFFFFFFF); }
            }); break;
            case X + "volume_steps": v.add(key, title, 4.8f, s -> {
                s.wallpaper(0.2f); int n = s.on ? s.number(key, 30) : 15, press = (int) (s.t / 0.5f); float at = Math.min(1, 0.3f + press / (float) n), in = Math.min(1, (s.t - press * 0.5f) * 5), y = 40, h = 130, show = Math.max(0, at - (1 - in) / n); s.box(W - 74, y, 44, h, 20, 0xB3303136); s.c.save(); s.path.reset(); s.r.set(W - 74, y, W - 30, y + h); s.path.addRoundRect(s.r, 20, 20, android.graphics.Path.Direction.CW); s.c.clipPath(s.path); s.fill.setColor(0xFFFFFFFF); s.c.drawRect(W - 74, y + h * (1 - show), W - 30, y + h, s.fill); s.c.restore(); s.system(SPEAKER, W - 52, 150, 18, 0xFF4C8DF6);
                s.write(Math.round(at * n) + " / " + n, 130, 106, 34, 0xFFFFFFFF, 600, 1);
            }); break;
            case X + "shot_bar": v.add(key, title, 4.6f, s -> {
                s.wallpaper(0.5f); float flash = Math.max(0, 1 - Math.abs(s.t - 1.1f) * 6), p = s.in(1.2f), k = 1 - 0.22f * p, bar = s.on ? 1 - s.in(1.15f, 0.05f) : 1; s.c.save(); s.c.scale(k, k, W / 2, 110); s.box(60, 14, W - 120, 210, 22, 0xFFF7F7F8); int ink = Stage.alpha(0xFF1B1C20, bar); s.write(s.time, 82, 32, 14, ink, 600, 0); s.system("icon_wifi", W - 104, 32, 15, ink); s.box(W - 92, 26, 20, 11, 4, ink); for (int i = 0; i < 4; i++) s.box(82, 62 + i * 30, i % 2 == 0 ? 200 : 140, 12, 6, 0x22000000); s.c.restore(); if (flash > 0) { s.fill.setColor(Stage.alpha(0xFFFFFFFF, flash)); s.c.drawRect(0, 0, W, s.H, s.fill); }
            }); break;
            case X + "recents_hide": v.add(key, title, 5f, s -> {
                boolean hide = key.equals(X + "recents_hide"); s.wallpaper(0.5f); float p = s.on ? s.in(1.3f) : 0; int[] apps = {2, 1, 5};
                for (int i = 0; i < 3; i++) { float in = s.in(0.15f + i * 0.1f), x = 26 + i * 118; if (hide && i == 2) x -= 118 * p; float a = hide && i == 1 ? 1 - p : 1; if (a < 0.02f) continue; s.app(apps[i], x + 14, 32, 22, in * a); s.write(s.appName(apps[i]), x + 30, 32, 11.5f, Stage.alpha(0xFFFFFFFF, in * a), 500, 0); if (a > 0.98f) window(s, x, 48, 104, 158, apps[i], in); else window(s, x + 52 * (1 - a), 48 - 60 * (1 - a), 104 * a, 158 * a, apps[i], a); }
                float q = hide ? 0 : (1 - p) * s.in(0.6f); if (!hide && q > 0.02f) { s.dot(W / 2, 244, 23 * q, Stage.alpha(0x59FFFFFF, q)); s.c.save(); s.c.rotate(45, W / 2, 244); s.box(W / 2 - 9, 243, 18, 2.4f, 1.2f, Stage.alpha(0xFFFFFFFF, q)); s.box(W / 2 - 1.2f, 235, 2.4f, 18, 1.2f, Stage.alpha(0xFFFFFFFF, q)); s.c.restore(); }
            }); break;
            case X + "bar_bright": v.add(key, title, 4.8f, s -> {
                float q = s.on ? 0.3f + 0.65f * s.smooth(0.9f, 2.1f) - 0.6f * s.smooth(2.5f, 3.6f) : 0.45f; home(s, 0.62f - 0.6f * q); s.box(W / 2 - 60, 150, 150, 10, 5, 0x40FFFFFF); s.box(W / 2 - 60, 150, 150 * q, 10, 5, 0xFFFFFFFF); sun(s, W / 2 - 84, 155, 13, 0xFFFFFFFF); s.finger(70 + 260 * q, 26, s.during(0.6f, 3.9f));
            }); break;
            case X + "icon_battery": v.add(key, title, 4f, s -> {
                s.wallpaper(0.35f); float p = s.on ? 1 - s.in(1.3f) : 1, x = W - 92, slide = 66 * (1 - p); s.box(x, 82, 52, 28, 9.5f, Stage.alpha(0x73FFFFFF, p)); s.box(x, 82, 37, 28, 9.5f, Stage.alpha(0xFFFFFFFF, p)); s.box(x + 53, 91, 3.4f, 10, 1.7f, Stage.alpha(0x73FFFFFF, p)); s.write("72", x + 26, 96, 17, Stage.alpha(0xFF16181D, p), 700, 1);
                s.system("icon_wifi", x - 26 + slide, 96, 33, 0xFFFFFFFF); s.system("icon_bluetooth", x - 70 + slide, 96, 30, 0xFFFFFFFF); s.write(s.time, 40, 96, 30, 0xFFFFFFFF, 600, 0); float q = (s.t - 0.35f) / 0.95f; if (q > 0 && q < 1) s.ring(x + 26, 96, 20 + 20 * q, 3, Stage.alpha(0xFF4C8DF6, 1 - q));
            }); break;
            case X + "side_space": v.add(key, title, 4.6f, s -> {
                s.wallpaper(0.2f); int n = s.on ? s.number(key, 2) : 0; float p = s.on ? s.in(1.1f) : 0, side = 34 + (n == 1 ? -20 : n == 2 ? 24 : n == 3 ? 44 : 0) * p; s.box(16, 62, W - 32, 64, 24, 0x33000000); s.write(s.time, side + 6, 94, 27, 0xFFFFFFFF, 600, 0); float x = W - side - 6;
                s.box(x - 40, 84, 40, 20, 7, 0xFFFFFFFF); s.write("72", x - 20, 94, 13, 0xFF16181D, 700, 1); s.system("icon_wifi", x - 60, 94, 25, 0xFFFFFFFF); s.system("icon_bluetooth", x - 88, 94, 23, 0xFFFFFFFF); if (p > 0.02f) { int c = Stage.alpha(0xFF4C8DF6, Math.min(1, s.during(1.1f, 3.4f))); s.box(17, 134, Math.max(2, side - 12), 4, 2, c); s.box(W - 17 - Math.max(2, side - 12), 134, Math.max(2, side - 12), 4, 2, c); }
            }); break;
            case X + "island": v.add(key, title, 6f, s -> {
                home(s, 0.1f); float in = s.on ? s.in(0.6f) - s.in(5.4f) : 0, big = s.on ? s.in(2.1f, 0.7f) - s.in(4.6f, 0.5f) : 0, r = 13, w = 26 + 92 * in + (W - 40 - 118) * big, h = 26 + 104 * big, x = W / 2 - w / 2, y = 12, small = Math.max(0, in * (1 - 2 * big)), wide = Math.max(0, 2 * big - 1); s.box(x, y, w, h, r + 13 * big, 0xFF000000); if (!s.on) { s.dot(W / 2, y + r, r, 0xFF000000); return; }
                if (small > 0.4f) { s.box(x + 6, y + 5, 16, 16, 5, Stage.alpha(0xFFFF6B8A, small)); s.dot(x + 14, y + 13, 3, Stage.alpha(0xFFFFFFFF, small)); for (int i = 0; i < 4; i++) { float b = 3 + 11 * Math.abs((float) Math.sin(s.t * (4 + i) + i * 1.6f)); s.box(x + w - 25 + i * 4.6f, y + 13 - b / 2, 2.6f, b, 1.3f, Stage.alpha(0xFFFF6B8A, small)); } }
                if (wide > 0.02f) { s.box(x + 18, y + 34, 38, 38, 11, Stage.alpha(0xFFFF6B8A, wide)); s.dot(x + 37, y + 53, 7, Stage.alpha(0xFFFFFFFF, wide)); s.write("Evening drive", x + 68, y + 45, 15, Stage.alpha(0xFFFFFFFF, wide), 600, 0); s.write("Your music", x + 68, y + 64, 12, Stage.alpha(0xB3FFFFFF, wide), 400, 0); s.box(x + 18, y + 84, w - 36, 4, 2, Stage.alpha(0x33FFFFFF, wide)); s.box(x + 18, y + 84, (w - 36) * (0.35f + s.t * 0.02f), 4, 2, Stage.alpha(0xFFFF6B8A, wide)); mark(s, W / 2 - 50, y + 108, 0, Stage.alpha(0xFFFFFFFF, wide)); mark(s, W / 2, y + 108, 1, Stage.alpha(0xFFFFFFFF, wide)); mark(s, W / 2 + 50, y + 108, 2, Stage.alpha(0xFFFFFFFF, wide)); }
                s.tap(W / 2 + 30, y + 14, 1.9f);
            }); break;
            case X + "island_calls": case X + "island_timers": case X + "island_music": case X + "island_light": case X + "island_power": v.add(key, title, 4.2f, s -> {
                String kind = key.substring(key.lastIndexOf('_') + 1); home(s, 0.1f); float in = s.on ? s.in(0.7f) - s.in(3.7f, 0.4f) : 0, w = 26 + 112 * in, x = W / 2 - w / 2, y = 12, a = Math.max(0, Math.min(1, in * 1.3f - 0.3f)); s.box(x, y, w, 26, 13, 0xFF000000); if (!s.on) s.dot(W / 2, y + 13, 13, 0xFF000000); if (a < 0.03f) return; int count = (int) s.t; float l = x + 16, r = x + w - 12;
                if (kind.equals("calls")) { s.system("phone|call", l, y + 13, 14, Stage.alpha(0xFF55D17B, a)); s.write("0:4" + (2 + count % 7), r, y + 13, 12.5f, Stage.alpha(0xFF55D17B, a), 600, 2); }
                else if (kind.equals("timers")) { s.ring(l, y + 13, 6, 1.8f, Stage.alpha(0xFFFFB454, a)); s.box(l - 0.8f, y + 9.5f, 1.6f, 4, 0.8f, Stage.alpha(0xFFFFB454, a)); s.write("4:5" + (9 - count % 9), r, y + 13, 12.5f, Stage.alpha(0xFFFFB454, a), 600, 2); }
                else if (kind.equals("music")) { s.box(l - 9, y + 5, 16, 16, 5, Stage.alpha(0xFFFF6B8A, a)); s.dot(l - 1, y + 13, 3, Stage.alpha(0xFFFFFFFF, a)); for (int i = 0; i < 4; i++) { float b = 3 + 11 * Math.abs((float) Math.sin(s.t * (4 + i) + i * 1.6f)); s.box(r - 17 + i * 4.6f, y + 13 - b / 2, 2.6f, b, 1.3f, Stage.alpha(0xFFFF6B8A, a)); } }
                else if (kind.equals("light")) { s.path.reset(); s.path.moveTo(l - 4, y + 6); s.path.lineTo(l + 4, y + 6); s.path.lineTo(l + 4, y + 9); s.path.lineTo(l + 2, y + 12); s.path.lineTo(l + 2, y + 20); s.path.lineTo(l - 2, y + 20); s.path.lineTo(l - 2, y + 12); s.path.lineTo(l - 4, y + 9); s.path.close(); s.fill.setColor(Stage.alpha(0xFFFFD75E, a)); s.c.drawPath(s.path, s.fill); s.write(I18n.t("On"), r, y + 13, 12.5f, Stage.alpha(0xFFFFD75E, a), 600, 2); }
                else { s.bolt(l, y + 13, 14, Stage.alpha(0xFF55D17B, a)); s.write("62%", r, y + 13, 12.5f, Stage.alpha(0xFF55D17B, a), 600, 2); }
            }); break;
            case X + "back_area": v.add(key, title, 4.8f, s -> {
                home(s, 0.3f); int n = s.on ? s.number(key, 1) : 0; float p = s.on ? s.in(1f) : 0, top = n == 1 ? s.H / 3 : n == 2 ? s.H / 2 : 0, end = n == 3 ? s.H * 2 / 3 : n == 4 ? s.H / 2 : s.H, a = top * p, b = s.H + (end - s.H) * p; s.box(5, a + 8, 9, b - a - 16, 4.5f, 0xFF4C8DF6); s.box(W - 14, a + 8, 9, b - a - 16, 4.5f, 0xFF4C8DF6);
                float q = s.smooth(1.9f, 2.6f), show = s.during(1.7f, 3f), y = (top + end) / 2; s.finger(14 + 84 * q, y, show); if (q > 0.1f) { s.dot(26 + 10 * q, y, 17 * show, Stage.alpha(0xFFD5D9F0, show)); s.write("\u2039", 25 + 10 * q, y - 2, 28, Stage.alpha(0xFF1B1C20, show), 600, 1); }
            }); break;
            case X + "back_quiet": v.add(key, title, 4.6f, s -> {
                home(s, 0.35f); float q = s.smooth(0.8f, 1.6f), show = s.during(0.6f, 2.9f), y = s.H / 2, shake = s.on ? 0 : (float) Math.sin(s.t * 70) * 2.4f * s.during(1.5f, 2.1f); s.finger(20 + 100 * q, y, show); s.c.save(); s.c.translate(shake, 0); s.dot(40 + 14 * q, y, 24 * show, Stage.alpha(0xFFD5D9F0, show)); s.path.reset(); float x = 40 + 14 * q; s.path.moveTo(x + 4, y - 9); s.path.lineTo(x - 5, y); s.path.lineTo(x + 4, y + 9); s.fill.setStyle(android.graphics.Paint.Style.STROKE); s.fill.setStrokeWidth(3); s.fill.setColor(Stage.alpha(0xFF1B1C20, show)); s.c.drawPath(s.path, s.fill); s.fill.setStyle(android.graphics.Paint.Style.FILL); s.c.restore();
                if (!s.on) for (int i = 0; i < 3; i++) { float k = (s.t - 1.5f - i * 0.14f) / 0.8f; if (k > 0 && k < 1) s.ring(x, y, 26 + 34 * k, 2.4f, Stage.alpha(0xFFFFFFFF, 1 - k)); }
            }); break;
            case X + "rec_now": v.add(key, title, 5f, s -> {
                home(s, 0.35f); float start = s.on ? 1f : 4f, rec = s.in(start, 0.3f); if (!s.on && s.t > 1 && s.t < 4) { float k = (s.t - 1) % 1; s.write(String.valueOf(3 - (int) (s.t - 1)), W / 2, s.H / 2, 74 - 14 * k, Stage.alpha(0xFFFFFFFF, 1 - k * 0.6f), 600, 1); }
                if (rec > 0.02f) { s.box(W / 2 - 52, s.H / 2 - 19, 104, 38, 19, Stage.alpha(0xF0101114, rec)); s.dot(W / 2 - 32, s.H / 2, 7 * rec, Stage.alpha(0xFFFF453A, (s.t - start) % 1 < 0.55f ? 1 : 0.35f)); s.write("0:0" + Math.max(0, Math.min(9, (int) (s.t - start))), W / 2 + 12, s.H / 2, 17, Stage.alpha(0xFFFFFFFF, rec), 600, 1); } s.tap(W / 2, s.H / 2 + 60, 0.7f);
            }); break;
            case X + "edge_light": v.add(key, title, 5f, s -> {
                home(s, 0.35f); float in = s.in(0.7f) - s.in(4f); s.card(28, 34 - 90 * (1 - in), W - 56, 62, 2, s.appName(2), "Meeting moved to 4 pm", in); int n = s.number(key, 1); int color = n < 0 ? ColorNames.color(n) : n > 1 && n <= ColorNames.COLORS.length ? ColorNames.COLORS[n - 1] : 0xFF34C759; float a = s.on ? s.during(0.8f, 3.2f) : 0; if (a < 0.02f) return;
                android.graphics.SweepGradient g = new android.graphics.SweepGradient(W / 2, s.H / 2, new int[]{color & 0xFFFFFF, color, 0xFFFFFFFF, color, color & 0xFFFFFF}, new float[]{0, 0.2f, 0.3f, 0.4f, 0.8f}); android.graphics.Matrix m = new android.graphics.Matrix(); m.setRotate(s.t * 150, W / 2, s.H / 2); g.setLocalMatrix(m); s.fill.setStyle(android.graphics.Paint.Style.STROKE); s.fill.setColor(0xFFFFFFFF); s.fill.setShader(g);
                for (int i = 0; i < 4; i++) { s.fill.setStrokeWidth(3 + i * 7); s.fill.setAlpha(Math.round(255 * Math.min(1, a) * (i == 0 ? 1 : 0.3f / i))); s.r.set(2, 2, W - 2, s.H - 2); s.c.drawRoundRect(s.r, 26, 26, s.fill); } s.fill.setShader(null); s.fill.setAlpha(255); s.fill.setStyle(android.graphics.Paint.Style.FILL);
            }); break;
            case X + "battery_style": v.add(key, title, 4.8f, s -> {
                s.wallpaper(0.2f); int n = s.on ? s.number(key, 1) : 0; float p = s.on ? s.in(1.1f) : 0, x = W - 92; s.write(s.time, 34, 96, 30, 0xFFFFFFFF, 600, 0); s.system("icon_wifi", x - 30, 96, 30, 0xFFFFFFFF); s.system("icon_bluetooth", x - 66, 96, 28, 0xFFFFFFFF);
                if (p < 0.98f) { int a = Stage.alpha(0xFFFFFFFF, 1 - p); s.box(x, 84, 46, 24, 8, a); s.write("72", x + 23, 96, 15, Stage.alpha(0xFF16181D, 1 - p), 700, 1); } if (p < 0.02f) return;
                if (n != 3) { s.ring(x + 12, 96, 11 * p, 4.4f, Stage.alpha(0x4DFFFFFF, p)); s.fill.setStyle(android.graphics.Paint.Style.STROKE); s.fill.setStrokeWidth(4.4f); s.fill.setStrokeCap(android.graphics.Paint.Cap.ROUND); s.fill.setColor(Stage.alpha(0xFFFFFFFF, p)); s.r.set(x + 1, 85, x + 23, 107); s.c.drawArc(s.r, -90, 259 * p, false, s.fill); s.fill.setStrokeCap(android.graphics.Paint.Cap.BUTT); s.fill.setStyle(android.graphics.Paint.Style.FILL); }
                if (n != 1) s.write("72%", n == 3 ? x : x + 32, 96, 21, Stage.alpha(0xFFFFFFFF, p), 600, 0);
            }); break;
            case X + "app_volume": v.add(key, title, 5.4f, s -> {
                panel(s, 1); s.write("App volume", 34, 34, 16, 0xFFFFFFFF, 600, 0); float[] at = {0.85f, 0.6f, 0.3f}; if (s.on) { at[0] = 0.85f - 0.6f * s.smooth(1f, 2.2f); at[1] = 0.6f + 0.35f * s.smooth(2.8f, 3.8f); }
                for (int i = 0; i < 2; i++) { float y = 62 + i * 58; s.app(i == 0 ? 2 : 5, 54, y + 16, 36, 1); s.box(86, y, W - 120, 32, 11, 0x24FFFFFF); s.c.save(); s.c.clipRect(86, y, 86 + (W - 120) * at[i], y + 32); s.box(86, y, W - 120, 32, 11, 0xFF4C8DF6); s.c.restore(); s.write(Math.round(at[i] * 100) + "%", W - 50, y + 16, 13, 0xFFFFFFFF, 600, 2); }
                if (s.on) { s.finger(86 + (W - 120) * at[0], 78, s.during(0.7f, 2.4f)); s.finger(86 + (W - 120) * at[1], 136, s.during(2.6f, 4f)); }
            }); break;
            case X + "battery_line": v.add(key, title, 4.8f, s -> {
                home(s, 0.1f); float p = s.on ? s.in(0.9f) : 0, thick = s.on && s.number(key, 1) == 2 ? 6 : 3.4f, at = 0.2f + 0.7f * s.smooth(1.2f, 3.6f); if (p > 0.01f) s.box(-4, 0, (W + 4) * at * p, thick, thick / 2, at < 0.35f ? 0xFFFF9F0A : 0xFF34C759);
            }); break;
            case X + "qs_picture": case X + "qs_picture_strength": v.add(key, title, 5f, s -> {
                boolean strength = key.endsWith("strength"); s.fill.setColor(0xFF0E0F12); s.c.drawRect(0, 0, W, s.H, s.fill); float p = strength ? s.in(0.8f) * new float[]{0.6f, 0.35f, 0.6f, 0.9f}[Math.max(0, Math.min(3, s.number(key, 2)))] : s.on ? 0.65f * s.in(1f) : 0;
                if (p > 0.01f) { int n = s.c.saveLayerAlpha(0, 0, W, s.H, Math.round(255 * Math.min(1, p))); s.wallpaper(0); s.fill.setShader(new android.graphics.LinearGradient(0, 40, 0, 150, 0, 0xFF000000, android.graphics.Shader.TileMode.CLAMP)); s.fill.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_OUT)); s.c.drawRect(0, 0, W, s.H, s.fill); s.fill.setXfermode(null); s.fill.setShader(null); s.c.restoreToCount(n); }
                s.write(s.time, 34, 44, 34, 0xFFFFFFFF, 600, 0); s.write(s.date, 34, 74, 13.5f, 0xE6FFFFFF, 500, 0); s.box(28, 96, W - 56, 26, 13, 0x33FFFFFF); s.box(28, 96, 150, 26, 13, 0xFFD5D9F0); tiles(s, 134, 4, 1, 44, 1, 0);
            }); break;
            case X + "qs_data": v.add(key, title, 4.6f, s -> {
                panel(s, 1); tiles(s, 36, 4, 2, 48, 1, 0); float p = s.on ? s.in(1f) : 0; int much = s.on ? s.number(key, 1) : 1; String line = I18n.t(much == 1 ? "{0} used today" : much == 2 ? "{0} used this week" : "{0} used this month").replace("{0}", much == 1 ? "240 MB" : much == 2 ? "1.8 GB" : "7.4 GB");
                s.c.save(); s.c.translate(0, 8 * (1 - p)); s.write(line, 34, 172, 14, Stage.alpha(0xFFFFFFFF, p), 500, 0); s.c.restore();
            }); break;
            case X + "qs_columns": v.add(key, title, 4.8f, s -> { panel(s, 1); float p = s.on ? s.in(1.1f) : 0; int many = s.on ? s.number(key, 6) : 4; if (p < 0.98f) tiles(s, 40, 4, 2, 52, 1 - p, 0); if (p > 0.02f) tiles(s, 40, many, 2, 52, p, 0); }); break;
            case X + "qs_rows": v.add(key, title, 4.8f, s -> { panel(s, 1); float p = s.on ? s.in(1.1f) : 0; int many = Math.min(6, s.on ? s.number(key, 3) : 4); float tall = 156f / 4 - 6; if (p < 0.98f) tiles(s, 26, 4, 4, tall, 1 - p, 0); if (p > 0.02f) tiles(s, 26, 4, many, 156f / Math.max(4, many) - 6, p, 0); }); break;
            case X + "media_wave": case X + "media_output": v.add(key, title, 5f, s -> player(s, key.endsWith("wave"))); break;
            case X + "no_ripple": v.add(key, title, 4.6f, s -> {
                s.wallpaper(0); s.write(s.time, W / 2, 90, 62, 0xFFFFFFFF, 500, 1); float in = s.in(0.7f, 0.3f); if (!s.on) for (int i = 0; i < 3; i++) { float q = (s.t - 0.9f - i * 0.22f) / 1.5f; if (q > 0 && q < 1) s.ring(W / 2, s.H, 330 * q, 22 * (1 - q) + 2, Stage.alpha(0xCCBFD3FF, (1 - q) * 0.8f)); }
                s.bolt(W / 2 - 26, 146, 17, Stage.alpha(0xFF55D17B, in)); s.write("72%", W / 2 - 12, 146, 16, Stage.alpha(0xFFFFFFFF, in), 500, 0);
            }); break;
            case X + "volume_skip": v.add(key, title, 5f, s -> {
                s.fill.setColor(0xFF000000); s.c.drawRect(0, 0, W, s.H, s.fill); float d = s.during(0.8f, 2.2f), p = s.on ? s.in(1.7f) : 0; s.box(W - 8 - 2 * (1 - d), 60, 8, 62, 4, d > 0.5f ? 0xFFFFFFFF : 0xFF55585F); if (d > 0.1f) s.ring(W - 6, 91, 16 + 20 * d, 2, Stage.alpha(0xFFFFFFFF, d * 0.6f));
                String[] songs = {"Evening drive", "Morning light"}; for (int i = 0; i < 2; i++) { float a = i == 0 ? 1 - p : p; if (a < 0.02f) continue; s.write(songs[i], W / 2 - 60 * (i == 0 ? p : p - 1), 88, 21, Stage.alpha(0xFFFFFFFF, a), 600, 1); } s.write("Your music", W / 2, 114, 13.5f, 0x99FFFFFF, 400, 1); if (s.on) mark(s, W - 56, 91, 2, Stage.alpha(0xFFFFFFFF, d));
            }); break;
            case X + "shot_quiet": v.add(key, title, 4.4f, s -> {
                home(s, 0.1f); float flash = Math.max(0, 1 - Math.abs(s.t - 1.2f) * 5), p = s.in(1.35f); if (p > 0.02f) { s.box(26, s.H - 150 * p + 30, 64, 104, 12, 0xFFFFFFFF); s.box(29, s.H - 150 * p + 33, 58, 98, 10, 0xFF25426E); } if (!s.on) for (int i = 0; i < 3; i++) { float q = (s.t - 1.2f - i * 0.16f) / 0.9f; if (q > 0 && q < 1) s.ring(W / 2, 140, 20 + 70 * q, 3, Stage.alpha(0xFFFFFFFF, 1 - q)); } else s.system("icon_volume", W / 2, 140, 30, Stage.alpha(0xFFFFFFFF, s.during(1.2f, 3.4f)));
                if (flash > 0) { s.fill.setColor(Stage.alpha(0xFFFFFFFF, flash)); s.c.drawRect(0, 0, W, s.H, s.fill); }
            }); break;
            case X + "widgets_fresh": v.add(key, title, 5.2f, s -> {
                s.wallpaper(0.1f); float night = s.smooth(1.4f, 2f), look = s.on ? night : 0, empty = s.on ? 0 : s.smooth(2.4f, 2.9f); int back = mix(0xFFF6F7FB, 0xFF1A1B1F, look), ink = mix(0xE6000000, 0xFFFFFFFF, look), soft = mix(0x14000000, 0x1FFFFFFF, look);
                s.box(76, 24, 241, 130, 26, back); float full = 1 - empty; s.icon("com.google.android.apps.chromecast.app", Stage.mix(102, W / 2, empty), Stage.mix(50, 89, empty), Stage.mix(26, 44, empty)); s.write("Home", 124, 50, 15, Stage.alpha(ink, full * (ink >>> 24) / 255f), 600, 0);
                int[] tint = {0xFFFFB020, 0xFF23D1A5, 0xFF1F7EFF}; String[] names = {"Lights", "Door", "Heating"};
                if (full > 0.02f) for (int i = 0; i < 3; i++) { float x = 122 + i * 75; s.box(x - 30, 74, 60, 66, 16, Stage.alpha(soft, full * (soft >>> 24) / 255f)); s.box(x - 11, 82, 22, 22, 11, Stage.alpha(tint[i], full)); s.write(names[i], x, 124, 11.5f, Stage.alpha(ink, full * (ink >>> 24) / 255f), 500, 1); }
                s.write(night < 0.5f ? "Light mode" : s.on ? "Dark mode, widget too" : "Dark mode, widget stuck", W / 2, 172, 14, 0xFFFFFFFF, 500, 1);
            }); break;
            case X + "dark_saver": v.add(key, title, 4.8f, s -> {
                float p = s.in(1.3f), dark = s.on ? 0 : p; s.fill.setColor(mix(0xFFF3F4F8, 0xFF101114, dark)); s.c.drawRect(0, 0, W, s.H, s.fill); int ink = mix(0xFF1B1C20, 0xFFFFFFFF, dark), card = mix(0xFFFFFFFF, 0xFF1E2025, dark); s.write(s.time, 34, 26, 15, ink, 600, 0);
                s.box(28, 50, W - 56, 56, 20, card); s.write(I18n.t("Battery Saver"), 48, 78, 16, ink, 500, 0); toggle(s, W - 62, 78, p, 1); s.tap(W - 62, 78, 1.1f); for (int i = 0; i < 2; i++) { s.box(28, 114 + i * 40, W - 56, 34, 14, card); s.box(48, 127 + i * 40, 150 - i * 40, 8, 4, Stage.alpha(ink, 0.35f)); }
            }); break;
            case X + "dns_vpn": v.add(key, title, 4.8f, s -> {
                phone(s, 0.45f); float vpn = s.in(1.1f), dns = s.on ? 1 - s.in(1.6f) : 1; for (int i = 0; i < 2; i++) { float y = 40 + i * 64, a = i == 0 ? vpn : dns; s.box(60, y, W - 120, 54, 20, 0xF01C1D21); s.system(i == 0 ? "icon_vpn" : "tile_dns", 90, y + 27, 22, 0xFFFFFFFF); s.write(i == 0 ? "VPN" : I18n.t("Private DNS"), 114, y + 27, 15.5f, 0xFFFFFFFF, 500, 0); toggle(s, W - 90, y + 27, a, 1); } s.tap(W - 90, 67, 0.9f);
            }); break;
            case X + "hotspot_usb": v.add(key, title, 5.2f, s -> {
                s.wallpaper(0.3f); float x = 92, y = s.H / 2, plug = s.in(0.6f), p = s.on ? s.in(1.9f) : 0, net = s.in(1.4f) * (s.on ? 1 : 0), quiet = s.on ? 0 : s.in(1.4f); s.box(x - 40, y - 74, 80, 148, 17, 0xFF3A3D45); s.box(x - 36, y - 70, 72, 140, 14, 0xFF16181D); s.system("icon_hotspot", x, y - 26, 34, 0xFF4C8DF6);
                float end = 262; s.box(x + 40, y - 2, (end - x - 40) * plug, 4, 2, 0xFFD5D9F0); s.box(end, y - 52, 104, 72, 9, 0xFF3A3D45); s.box(end + 5, y - 47, 94, 62, 6, 0xFF16181D); s.box(end - 12, y + 20, 128, 8, 4, 0xFF55585F);
                float flow = (s.t * 0.7f) % 1; if (net > 0.02f) { s.dot(x + 48 + (end - x - 60) * flow, y - 14, 5, Stage.alpha(0xFF4C8DF6, net * (1 - Math.abs(flow * 2 - 1)))); s.system("icon_wifi", end + 34, y - 16, 28 * net, 0xFF4C8DF6); } float f = p > 0.02f ? p : quiet; if (f > 0.02f) { float at = s.on ? end + 70 : end + 52, g = (flow + 0.5f) % 1; s.box(at - 12, y - 25, 11, 6, 2, Stage.alpha(0xFFFFC24B, f)); s.box(at - 12, y - 22, 25, 17, 3, Stage.alpha(0xFFFFC24B, f)); s.box(x + 44 + (end - x - 60) * g, y + 10, 9, 7, 2, Stage.alpha(0xFFFFC24B, f * (1 - Math.abs(g * 2 - 1)))); }
            }); break;
            case X + "bt_off": case X + "wifi_off": case X + "hotspot_off": v.add(key, title, 5f, s -> {
                phone(s, 0.5f); boolean never = s.on && s.number(key, 10) < 0; float q = s.smooth(0.7f, 2.9f), off = s.on && !never ? s.in(3f) : 0; String icon = key.endsWith("bt_off") ? "icon_bluetooth" : key.endsWith("wifi_off") ? "icon_wifi" : "icon_hotspot"; float x = W / 2, y = 96; s.dot(x, y, 38, mix(0xFF4C8DF6, 0xFF3A3C43, off)); s.system(icon, x, y, 34, Stage.alpha(0xFFFFFFFF, 1 - 0.45f * off));
                if (never) { float p = s.in(0.9f), breath = 1 + 0.05f * (float) Math.sin(s.t * 2.2f); s.fill.setStyle(android.graphics.Paint.Style.STROKE); s.fill.setStrokeWidth(4); s.fill.setColor(Stage.alpha(0xFF4C8DF6, 0.7f * p)); s.c.drawCircle(x, y, 48 * breath, s.fill); s.fill.setStrokeWidth(4.5f); s.fill.setColor(Stage.alpha(0xFFFFFFFF, p)); s.path.reset(); s.path.moveTo(x, 172); s.path.cubicTo(x + 10, 158, x + 26, 160, x + 26, 172); s.path.cubicTo(x + 26, 184, x + 10, 186, x, 172); s.path.cubicTo(x - 10, 158, x - 26, 160, x - 26, 172); s.path.cubicTo(x - 26, 184, x - 10, 186, x, 172); s.c.drawPath(s.path, s.fill); s.fill.setStyle(android.graphics.Paint.Style.FILL); }
                else if (s.on && off < 0.5f) { s.fill.setStyle(android.graphics.Paint.Style.STROKE); s.fill.setStrokeWidth(4); s.fill.setColor(0xFFFFFFFF); s.r.set(x - 48, y - 48, x + 48, y + 48); s.c.drawArc(s.r, -90, 360 * q, false, s.fill); s.fill.setStyle(android.graphics.Paint.Style.FILL); int full = s.number(key, 10); s.write(Math.max(1, Math.round(full * (1 - q))) + " min", x, 168, 16, 0xFFFFFFFF, 500, 1); }
                else if (s.on) s.write(I18n.t("Off"), x, 168, 16, Stage.alpha(0xFFFFFFFF, off), 500, 1);
            }); break;
            case X + "shake_light": v.add(key, title, 5f, s -> {
                s.wallpaper(0.75f); float shake = s.t > 0.8f && s.t < 1.9f ? (float) Math.sin((s.t - 0.8f) * 17) : 0, light = s.on && s.number(key, 1) == 1 ? s.in(2f, 0.3f) : 0; int what = s.number(key, 1); s.c.save(); s.c.translate(0, 16 * shake); s.c.rotate(9 * shake, W / 2, 170);
                if (light > 0.02f) { s.path.reset(); s.path.moveTo(W / 2 + 13, 54); s.path.lineTo(W / 2 + 92, -40); s.path.lineTo(W / 2 - 66, -40); s.path.close(); s.fill.setShader(new android.graphics.LinearGradient(0, 54, 0, -30, Stage.alpha(0xCCFFF3C4, light), 0x00FFF3C4, android.graphics.Shader.TileMode.CLAMP)); s.c.drawPath(s.path, s.fill); s.fill.setShader(null); }
                handset(s, W / 2, 112, 1); if (light > 0.02f) s.dot(W / 2 + 13, 62, 6, Stage.alpha(0xFFFFF3C4, light)); if (s.on && what > 1) opened(s, what, s.in(2f)); s.c.restore(); if (shake != 0) for (int i = -1; i < 2; i += 2) for (int k = 0; k < 2; k++) s.box(W / 2 + i * (62 + k * 12) - 1.5f, 104 - k * 6, 3, 40 + k * 12, 1.5f, 0x80FFFFFF);
            }); break;
            case X + "twist_camera": v.add(key, title, 5f, s -> {
                s.wallpaper(0.6f); float turn = s.t > 0.8f && s.t < 2f ? (float) Math.sin((s.t - 0.8f) * 10.5f) : 0, open = s.on ? s.in(2.1f) : 0; s.c.save(); float k = 1 - 0.72f * Math.abs(turn); s.c.scale(k, 1, W / 2, 110); handset(s, W / 2, 110, 1);
                int what = s.number(key, 1); if (open > 0.02f) { if (what == 2) s.dot(W / 2 + 13, 60, 6 * open, Stage.alpha(0xFFFFF3C4, open)); else opened(s, what == 1 ? 2 : 3, open); } s.c.restore();
            }); break;
            case X + "volume_color": v.add(key, title, 4.6f, s -> {
                panel(s, 1); float p = s.on ? s.in(1f) : 0, lv = 0.35f + 0.4f * s.smooth(1.4f, 3f); int c = mix(0xFFD5D9F0, s.tone(key), p), on = mix(0xFF20222B, ColorNames.on(s.tone(key)), p); String[] glyph = {SPEAKER, "icon_volume", "alarm_soon"}; float[] at = {lv, 0.55f, 0.3f};
                for (int i = 0; i < 3; i++) { float x = W / 2 - 110 + i * 88, y = 26, h = 146; s.box(x, y, 44, h * (1 - at[i]) - 5, 13, 0x24FFFFFF); s.box(x, y + h * (1 - at[i]) + 5, 44, h * at[i] - 5, 13, c); s.box(x - 6, y + h * (1 - at[i]) - 2, 56, 4, 2, c); s.system(glyph[i], x + 22, y + h - 20, 19, on); } s.finger(W / 2 - 88, 26 + 146 * (1 - lv), s.during(1.2f, 3.2f));
            }); break;
            case X + "wifi_real": case X + "bt_real": v.add(key, title, 5f, s -> {
                s.wallpaper(0.2f); s.glass(1); float off = s.in(1.3f), real = s.on ? off : 0; boolean wifi = key.endsWith("wifi_real"); s.box(28, 66, 128, 58, 29, mix(0xFFD5D9F0, 0xFF3A3C43, off)); s.system(wifi ? "icon_wifi" : "icon_bluetooth", 56, 95, 26, mix(0xFF20222B, 0xFFFFFFFF, off)); s.write(wifi ? "Wi-Fi" : "Bluetooth", 78, 95, 13.5f, mix(0xFF20222B, 0xFFFFFFFF, off), 600, 0); s.tap(92, 95, 0.8f);
                s.box(180, 58, 186, 74, 20, 0xFFF7F7F8); s.write(wifi ? "Wi-Fi" : "Bluetooth", 198, 95, 15, 0xFF202124, 600, 0); s.box(306, 82, 44, 26, 13, mix(0xFF4C8DF6, 0xFFC9CBD2, real)); s.dot(Stage.mix(337, 319, real), 95, 9, 0xFFFFFFFF);
            }); break;
            case X + "hold_crop": case X + "hold_crop_auto": case X + "hold_crop_drag": v.add(key, title, 5.8f, s -> {
                boolean auto = key.endsWith("auto"), same = key.endsWith("drag"); phone(s, 0.4f); float hold = s.during(0.35f, s.on && same ? 2.9f : 1.3f), dim = s.on ? s.in(1.15f, 0.4f) : 0, drag = s.smooth(1.6f, 2.6f), done = s.on ? s.in(auto ? 3.3f : 4.2f) : 0, fx = W / 2, fy = 62 + (same && s.on ? 70 * drag : 0);
                float l = same ? 0 : 96, t = same ? 62 : 34, r = same ? W : l + 30 + 150 * drag, b = same ? Math.max(t + 2, fy) : t + 18 + 92 * drag, a = dim * (1 - done); if (dim > 0.02f) { s.fill.setColor(Stage.alpha(0x99000000, a)); s.c.drawRect(0, 0, W, t, s.fill); s.c.drawRect(0, b, W, s.H, s.fill); s.c.drawRect(0, t, l, b, s.fill); s.c.drawRect(r, t, W, b, s.fill);
                for (int i = 0; i < 4; i++) { float x = i % 2 == 0 ? l : r, y = i < 2 ? t : b, sx = i % 2 == 0 ? 1 : -1, sy = i < 2 ? 1 : -1; s.box(Math.min(x, x + sx * 20), y - 2, 20, 4, 2, Stage.alpha(0xFFFFFFFF, a)); s.box(x - 2, Math.min(y, y + sy * 20), 4, 20, 2, Stage.alpha(0xFFFFFFFF, a)); } }
                if (hold > 0.02f) for (int i = -1; i < 2; i++) s.finger(fx + i * 34, fy - (i == 0 ? 9 : 0), hold); if (s.on && !same) { float one = s.during(1.45f, 2.75f); if (one > 0.02f) s.finger(r, b, one); }
                if (s.on && !auto) { float in = s.in(2.95f) * (1 - done); if (in > 0.02f) { s.box(W / 2 - 78, 160 + 14 * (1 - in), 156, 32, 16, Stage.alpha(0xF0202126, in)); s.write(I18n.t("Save"), W / 2 - 38, 176 + 14 * (1 - in), 13, Stage.alpha(0xFFFFFFFF, in), 600, 1); s.write(I18n.t("Share"), W / 2 + 38, 176 + 14 * (1 - in), 13, Stage.alpha(0xFF7FB2FF, in), 600, 1); } s.tap(W / 2 - 38, 176, 3.8f); }
                if (done > 0.02f) { s.box(24, s.H - 96, 92 * done, 62 * done, 12, Stage.alpha(0xFFFFFFFF, done)); s.box(28, s.H - 92, 84 * done, 54 * done, 9, Stage.alpha(0xFF4C8DF6, done)); }
            }); break;
            case X + "motion_level": v.add(key, title, 4.4f, s -> {
                s.wallpaper(0.7f); int level = s.on ? s.number(key, 1) : 0; float tall = level == 1 ? 18 : level == 2 ? 62 : 38; s.path.reset(); for (int i = 0; i <= 120; i++) { float x = 40 + i * (W - 80) / 120f, e = (float) Math.exp(-Math.pow((i - 60) / 26f, 2)), y = 104 + tall * e * (float) Math.sin(i * 0.42f - s.t * 7); if (i == 0) s.path.moveTo(x, y); else s.path.lineTo(x, y); }
                s.fill.setStyle(android.graphics.Paint.Style.STROKE); s.fill.setStrokeWidth(4); s.fill.setStrokeCap(android.graphics.Paint.Cap.ROUND); s.fill.setColor(0xFFFFFFFF); s.c.drawPath(s.path, s.fill); s.fill.setStyle(android.graphics.Paint.Style.FILL);
            }); break;
            case X + "touch_lock": v.add(key, title, 5.4f, s -> {
                home(s, 0.25f); boolean locked = s.on && s.t < 3.9f; float a = s.on ? s.during(0.4f, 3.9f) : 0; float[][] at = {{110, 150}, {280, 120}, {200, 160}}; for (int i = 0; i < 3; i++) { s.tap(at[i][0], at[i][1], 1f + i * 0.75f); if (!s.on) { float q = (s.t - 1.1f - i * 0.75f) / 0.6f; if (q > 0 && q < 1) s.dot(at[i][0], at[i][1], 60 * q, Stage.alpha(0xFF4C8DF6, 0.5f * (1 - q))); } }
                if (a > 0.02f) { s.dot(W / 2, 116, 30 * a, Stage.alpha(0xE6202126, a)); s.system("touch_lock", W / 2, 116, 32 * a, Stage.alpha(0xFFFFFFFF, a)); } if (s.on) { float d = s.during(3.5f, 4f); s.box(W - 7 - 2 * (1 - d), 96, 8, 48, 4, d > 0.4f ? 0xFFFFFFFF : 0x99FFFFFF); }
            }); break;
            case X + "line_size": v.add(key, title, 4.4f, s -> {
                s.wallpaper(0.1f); int how = s.on ? s.number(key, 1) : 0; float p = s.on ? s.in(1.1f) : 0, w = Stage.mix(132, how == 1 ? 82 : how == 2 ? 186 : 132, p), h = Stage.mix(5, how == 3 ? 2.6f : how == 4 ? 9 : 5, p); for (int i = 0; i < 4; i++) s.app(i, 78 + i * 79, 92, 46, 1); s.box(W / 2 - w / 2, 172 - h / 2, w, h, h / 2, 0xFFFFFFFF);
            }); break;
            case X + "bubble_apps": case X + "bubble_links": case X + "bubble_share": v.add(key, title, 5.2f, s -> {
                boolean apps = key.endsWith("apps"), link = key.endsWith("links"); int app = apps ? 1 : link ? 2 : 1; if (apps) rows(s, 0.15f); else { phone(s, 0.35f); s.box(46, 18, W - 92, 176, 24, 0xF01C1D21); s.app(5, 78, 46, 28, 1); s.write(s.appName(5), 102, 46, 15, 0xFFFFFFFF, 600, 0); s.box(66, 76, 190, 34, 16, 0x33FFFFFF); s.write(link ? "example.com" : "Photo.jpg", 82, 93, 13.5f, link ? 0xFF7FB2FF : 0xFFFFFFFF, 500, 0); }
                if (apps) s.tap(152, 236 - 100, 0.8f); else s.tap(150, 93, 0.8f); float p = s.in(1.3f); if (p < 0.02f) return;
                if (s.on) { s.fill.setColor(Stage.alpha(0x66000000, p)); s.c.drawRect(0, 0, W, s.H, s.fill); s.app(app, W / 2 - 26, 26, 38 * p, p); s.dot(W / 2 + 26, 26, 19 * p, Stage.alpha(0xFFDDE1F7, p)); s.box(W / 2 + 19, 25, 14, 2.4f, 1.2f, Stage.alpha(0xFF2A2D3A, p)); s.box(W / 2 + 24.8f, 19, 2.4f, 14, 1.2f, Stage.alpha(0xFF2A2D3A, p)); window(s, 60, 54, W - 120, 142, app, p); }
                else window(s, Stage.mix(150, 0, p), Stage.mix(100, 0, p), Stage.mix(90, W, p), Stage.mix(70, s.H + 20, p), app, p);
            }); break;
            case X + "slider_pct": v.add(key, title, 4.8f, s -> {
                panel(s, 1); float at = 0.25f + 0.6f * s.smooth(0.9f, 2.8f), show = s.on ? s.in(0.6f) : 0, x = 28, y = 60, w = 262, h = 40; s.box(x + w * at + 5, y, w * (1 - at) - 5, h, 13, 0x24FFFFFF); s.box(x, y, w * at - 5, h, 13, 0xFFD5D9F0); s.box(x + w * at - 2, y - 7, 4, h + 14, 2, 0xFFD5D9F0); sun(s, x + w - 24, y + h / 2, 11, at > 0.93f ? 0xFF20222B : 0xFFFFFFFF);
                if (show > 0.02f) rolling(s, x + 32, y + h / 2, 15, Stage.alpha(0xFF20222B, show)); s.finger(x + w * at, y + h / 2, s.during(0.6f, 3.1f));
                float vx = 318, vh = 140, lv = 0.44f; s.box(vx, 26, 44, vh * (1 - lv) - 5, 13, 0x24FFFFFF); s.box(vx, 26 + vh * (1 - lv) + 5, 44, vh * lv - 5, 13, 0xFFD5D9F0); s.box(vx - 6, 26 + vh * (1 - lv) - 2, 56, 4, 2, 0xFFD5D9F0); s.system(SPEAKER, vx + 22, 26 + vh - 20, 19, 0xFF20222B); if (show > 0.02f) s.write("44%", vx + 22, 26 + vh - 44, 13, Stage.alpha(0xFF20222B, show), 700, 1);
            }); break;
            case X + "desk": v.add(key, title, 6.6f, s -> {
                DeskArea a = area(s); int kind = a.grips > 0 ? 1 : 2, side = kind == 1 ? a.gripped(-1) ? -1 : 1 : a.arced(-1) || a.arcs == 0 ? -1 : 1; rows(s, 0.1f); float press = s.during(0.4f, 1.05f), y = gripAt(s, a);
                if (a.grips > 0) grips(s, a, a.grips, s.on && kind == 1 ? side : 0, press); if (a.arcs > 0 || kind == 2) curves(s, a, Math.max(1, a.arcs), s.on && kind == 2 ? side : 0, press); if (!s.on) return; workspace(s, 0.95f, s.in(5.4f, 0.45f), side, kind, s.in(3.4f), y, gripTall(a), set(s, 0), 0); pull(s, side, kind == 2, y, 0.5f); s.tap(88 + 56.5f + 24, 172, 3.2f);
            }); break;
            case X + "desk_drag": v.add(key, title, 5.4f, s -> {
                rows(s, 0.1f); if (!s.on) return; DeskArea a = area(s); int shown = Math.max(1, s.number(DeskArea.GRIPS, 1)), side = shown == 2 ? 1 : -1; float y = gripAt(s, a); grips(s, a, shown, side, s.during(0.4f, 1.1f)); workspace(s, 0.9f, s.in(4.2f, 0.45f), side, 1, 0, y, gripTall(a), set(s, 0), 0); pull(s, side, false, y, 0.5f);
            }); break;
            case X + "desk_arc": v.add(key, title, 5.4f, s -> {
                rows(s, 0.1f); if (!s.on) return; DeskArea a = area(s); int shown = Math.max(1, s.number(DeskArea.ARCS, 1)), side = shown == 2 ? 1 : -1; curves(s, a, shown, side, s.during(0.4f, 1.1f)); workspace(s, 0.95f, s.in(4.2f, 0.45f), side, 2, 0, 0, 0, set(s, 0), 0); pull(s, side, true, 0, 0.5f);
            }); break;
            case DeskSets.KEY: v.add(key, title, 8.4f, s -> {
                rows(s, 0.1f); DeskArea a = area(s); float y = gripAt(s, a); boolean second = s.t > 4.1f; int side = second ? 1 : -1; float at = second ? 4.6f : 0.9f; grips(s, a, 3, side, second ? s.during(4.1f, 4.8f) : s.during(0.4f, 1.1f)); workspace(s, at, s.in(second ? 7.6f : 3.5f, 0.45f), side, 1, 0, y, gripTall(a), set(s, second ? 1 : 0), second ? 1 : 0); pull(s, side, false, y, second ? 4.2f : 0.5f);
            }); break;
            case X + "lock_bar": v.add(key, title, 4.4f, s -> { float p = s.on ? 1 - s.in(1.2f) : 1; lock(s, Math.max(0, p), 0, false); }); break;
            case X + "lock_hint": v.add(key, title, 4.4f, s -> { float p = s.on ? 1 - s.in(1.2f) : 1; lock(s, 1, Math.max(0, p), false); }); break;
            case X + "charge_info": v.add(key, title, 4.6f, s -> {
                lock(s, 1, 0, false); float p = s.on ? s.in(1.1f) : 0; String a = "72%", b = " · 27 W · 31°C"; float w = s.measure(a, 14.5f, 500), more = s.measure(b, 14.5f, 500) * p, x = W / 2 - (w + more) / 2 + 9; s.bolt(x - 13, 170, 15, 0xFF55D17B); s.write(a, x, 170, 14.5f, 0xFFFFFFFF, 500, 0); if (p > 0.02f) s.write(b, x + w, 170, 14.5f, Stage.alpha(0xFFFFFFFF, p), 500, 0);
            }); break;
            case X + "rotate_all": v.add(key, title, 5f, s -> {
                s.wallpaper(0.6f); float turn = 180 * s.in(1f, 0.9f), screen = s.on ? 180 * s.in(1.7f, 0.8f) : 0; s.c.save(); s.c.rotate(turn, W / 2, 98); s.box(W / 2 - 46, 14, 92, 168, 18, 0xFF3A3D45); s.box(W / 2 - 42, 18, 84, 160, 15, 0xFF1D3A66); s.c.rotate(-screen, W / 2, 98); s.write(s.time, W / 2, 60, 24, 0xFFFFFFFF, 500, 1); for (int i = 0; i < 4; i++) s.app(i, W / 2 - 28 + i * 18.6f, 158, 14, 1); s.c.restore();
            }); break;
        }
    }

    private static DeskArea area(Stage s) { return new DeskArea((k, first) -> s.number(k, first)); }
    private static float gripTall(DeskArea a) { return 22 + 60 * a.size; }
    private static float gripAt(Stage s, DeskArea a) { float tall = gripTall(a); return Math.max(tall / 2 + 8, Math.min(s.H - tall / 2 - 44, s.H * (0.12f + 0.76f * a.at))); }

    private static void grips(Stage s, DeskArea a, int shown, int touched, float press) {
        float tall = gripTall(a), y = gripAt(s, a), show = 1 - 0.85f * a.clear; for (int side = -1; side < 2; side += 2) if ((shown & (side < 0 ? 1 : 2)) != 0) { float on = side == touched ? press : 0, wide = 5 + 5 * on, high = tall + 8 * on, x = side < 0 ? W - 4 - wide : 4; for (int g = 3; g > 0 && on > 0.02f; g--) s.box(x - 3 * g, y - high / 2 - 3 * g, wide + 6 * g, high + 6 * g, wide / 2 + 3 * g, Stage.alpha(0xFFB9C6FF, 0.16f * on)); s.box(x, y - high / 2, wide, high, wide / 2, Stage.alpha(mixed(0xFFB9C6FF, 0xFFE6EBFF, on), Math.max(show, on))); }
    }

    private static void curves(Stage s, DeskArea a, int shown, int touched, float press) {
        float show = 1 - 0.85f * a.clear; s.fill.setStyle(android.graphics.Paint.Style.STROKE); s.fill.setStrokeCap(android.graphics.Paint.Cap.ROUND);
        for (int side = -1; side < 2; side += 2) if ((shown & (side < 0 ? 1 : 2)) != 0) { float on = side == touched ? press : 0, wide = 5 + 4 * on; android.graphics.Path p = DeskArea.arc(side, W, s.H, 7 + 2 * on, 26, 13 + 60 * a.size + 7 * on); for (int g = 3; g > 0 && on > 0.02f; g--) { s.fill.setStrokeWidth(wide + 6 * g); s.fill.setColor(Stage.alpha(0xFFB9C6FF, 0.16f * on)); s.c.drawPath(p, s.fill); } s.fill.setStrokeWidth(wide); s.fill.setColor(Stage.alpha(mixed(0xFFB9C6FF, 0xFFE6EBFF, on), Math.max(show, on))); s.c.drawPath(p, s.fill); }
        s.fill.setStyle(android.graphics.Paint.Style.FILL); s.fill.setStrokeCap(android.graphics.Paint.Cap.BUTT);
    }

    private static void pull(Stage s, int side, boolean low, float y, float at) { float q = s.smooth(at, at + 0.6f), x = 12 + 118 * q; s.finger(side < 0 ? W - x : x, low ? s.H - 14 - 90 * q : y, s.during(at - 0.15f, at + 0.8f)); }

    private static final class Set { String name; String[] apps = new String[5]; int count; } private static Set[] sSets; private static long sSetsAt;
    private static Set set(Stage s, int i) {
        long now = android.os.SystemClock.uptimeMillis(); if (sSets == null || now - sSetsAt > 1000) { sSetsAt = now; Set[] out = {new Set(), new Set()}; java.util.ArrayList<DeskSets.One> all = DeskSets.all(s.context); for (int n = 0; n < 2; n++) { DeskSets.One o = n < all.size() ? all.get(n) : null; out[n].name = o == null ? String.valueOf(I18n.cs("Work")) : DeskSets.title(o); if (o != null) for (java.util.Map.Entry<Integer, String> e : PixelDesk.Panels.parse(android.provider.Settings.Secure.getString(s.context.getContentResolver(), DeskSets.key(PixelDesk.Panels.KEY, o.id)), 1).entrySet()) { out[n].apps[e.getKey()] = e.getValue(); out[n].count++; } } sSets = out; }
        return sSets[i];
    }
    private static final int[][] SOME = {{2, 1, 4, 5, 7}, {6, 7, 2, 0, 3}};

    private static void workspace(Stage s, float at, float shut, int side, int kind, float swap, float gy, float gh, Set set, int some) {
        float p = Math.max(0, s.in(at, 0.62f) - shut), q = Math.max(0, s.in(at + 0.06f, 0.7f) - shut); if (p < 0.004f) return; float w0 = kind == 1 ? 5 : 11, h0 = kind == 1 ? gh : 11, l0 = kind == 1 ? side < 0 ? W - 9 : 4 : side < 0 ? W - 20 : 9, t0 = kind == 1 ? gy - gh / 2 : s.H - 20, l = Stage.mix(l0, 0, p), t = Stage.mix(t0, 0, q), r = Stage.mix(l0 + w0, W, p), b = Stage.mix(t0 + h0, s.H, q), wide = Math.max(p, q), tone = Math.min(1, p / 0.5f); s.fill.setColor(Stage.alpha(0x66000000, wide)); s.c.drawRect(0, 0, W, s.H, s.fill);
        s.box(l, t, r - l, b - t, Math.min(Stage.mix(w0 / 2, 22, p), Math.min(r - l, b - t) / 2), mixed(0xFFE6EBFF, 0xFF000000, tone)); float bx = 96, by = 30, bw = 201, bh = 116, sw = 48, rowY = 154, full = Math.max(0, Math.min(1, (p + q - 1.4f) / 0.6f)) * (1 - shut);
        if (full > 0.01f) { s.c.save(); float z = 0.8f + 0.2f * full; s.c.scale(z, z, W / 2, 16); s.write(set.name, W / 2, 16, 13.5f, Stage.alpha(0xFFFFFFFF, full), 600, 1); s.c.restore(); }
        for (int i = 1; i < 5; i++) { float x = 88 + (i - 1) * 56.5f; s.box(x, rowY, sw, 34, 7, Stage.alpha(0xFF26282E, full)); icon(s, set, some, i, x + sw / 2, rowY + 17, 20, 0.22f * full); }
        for (int n0 = 0; n0 < 5; n0++) { int i = n0 < 3 ? 4 - n0 : n0 == 3 ? (swap > 0.5f ? 1 : 2) : swap > 0.5f ? 2 : 1; if (n0 == 2) continue; float big = i == 1 ? 1 - swap : i == 2 ? swap : 0, sx = 88 + (i - 1) * 56.5f, x = Stage.mix(sx, bx, big), y = Stage.mix(rowY, by, big), w = Stage.mix(sw, bw, big), h = Stage.mix(34, bh, big);
            float cx = Stage.mix(l0 + (x + w / 2) / W * w0, x + w / 2, p), cy = Stage.mix(t0 + (y + h / 2) / s.H * h0, y + h / 2, q), kx = Stage.mix(p * p, p, 0.5f), ky = Stage.mix(q * q, q, 0.5f), pw = Math.max(3, w * kx), ph = Math.max(3, h * ky), a = Math.max(0, Math.min(1, (s.t - at - 0.1f - (4 - i) * 0.03f) / 0.2f)) * (1 - shut); if (a <= 0.01f && p < 0.1f) continue; s.box(cx - pw / 2, cy - ph / 2, pw, ph, Math.min(Math.min(pw, ph) / 2, Math.min(16, w * 0.14f)), Stage.alpha(mixed(0xFF30333A, 0xFFF7F7F8, a), Math.min(1, p * 4))); if (a < 0.05f) continue; icon(s, set, some, i, cx, cy - ph * 0.08f, Math.min(36, ph * 0.5f), a); if (ph > 80) for (int n = 0; n < 2; n++) s.box(cx - pw / 2 + 22, cy + ph * 0.2f + n * 14, pw - 44 - n * 40, 7, 3.5f, Stage.alpha(0xFFE0E1E6, a)); }
    }
    private static void icon(Stage s, Set set, int some, int i, float x, float y, float size, float a) { if (set.count >= 3 && set.apps[i] != null) s.icon(set.apps[i], x, y, size, a); else s.app(SOME[some][i], x, y, size, a); }
    private static int mixed(int a, int b, float t) { int c = 0xff; for (int n = 16; n >= 0; n -= 8) c = c << 8 | Math.round(Stage.mix((a >> n) & 255, (b >> n) & 255, Math.max(0, Math.min(1, t)))); return c; }
    private static void signal(Stage s, float x, float y, float full, int color) { for (int i = 0; i < 4; i++) { float h = 16 + i * 12; s.box(x + i * 16, y + 26 - h, 11, h, 3, i < Math.ceil(full * 4) ? color : Stage.alpha(color, 0.35f * (color >>> 24) / 255f)); } }
    private static void home(Stage s, float dim) {
        s.wallpaper(dim); s.statusBar(26, 1, true, new float[1], null);
        s.write(s.date, W / 2, 56, 14, 0xE6FFFFFF, 400, 1);
        for (int i = 0; i < 4; i++) s.app(i, 62 + i * 90, s.H - 78, 52, 1);
        s.write(s.time, W / 2, 90, 44, 0xFFFFFFFF, 500, 1);
    }
    private static void rows(Stage s, float dim) {
        s.wallpaper(dim); s.write(s.time, W / 2, 62, 46, 0xFFFFFFFF, 500, 1);
        for (int i = 0; i < 4; i++) { s.app(i + 4, 62 + i * 90, 136, 48, 1); s.app(i, 62 + i * 90, 236, 50, 1); }
    }
    private static void phone(Stage s, float dim) {
        s.wallpaper(dim); if (s.H > 300) for (int i = 0; i < 4; i++) { s.app(i, 62 + i * 90, 254, 46, 1); }
        s.write(s.time, 34, 20, 13, 0xFFFFFFFF, 500, 0);
    }
    private static void lock(Stage s, float bar, float hint, boolean card) {
        s.wallpaper(0); if (bar > 0.01f) { s.c.save(); s.c.translate(0, -14 * (1 - bar)); s.statusBar(26, bar, false, new float[1], null); s.write(s.operator(), 34, 26, 13.5f, Stage.alpha(0xFFFFFFFF, bar), 500, 0); s.c.restore(); }
        s.write(s.date, W / 2, 62, 15, 0xF2FFFFFF, 400, 1); s.write(s.time, W / 2, 106, 60, 0xFFFFFFFF, 500, 1);
        if (hint > 0.01f) s.write("Swipe up to open", W / 2, 172 - 5 * (float) Math.abs(Math.sin(s.t * 2)), 13.5f, Stage.alpha(0xE6FFFFFF, hint), 500, 1);
    }
    private static void volume(PixelScene v, String key, String title, final int kind) {
        v.add(key, title, 4.8f, s -> {
            s.wallpaper(0.1f); s.statusBar(26, 1, true, new float[1], null); s.write(s.date, 128, 88, 15, 0xE6FFFFFF, 400, 1); s.write(s.time, 128, 128, 50, 0xFFFFFFFF, 500, 1);
            float show = s.during(1f, 4.2f), x = 318, w = 48, y = 44, h = 142; boolean second = kind == 1;
            for (int i = 0; i < (kind == 2 ? 6 : 2); i++) { float at = 0.9f + i * (kind == 2 ? 0.38f : 0.9f), d = s.t - at; if (d > -0.2f && d < 0.3f) s.box(W - 5 - (d > 0 && d < 0.12f ? 0 : 2), 74, 7, 46, 3, 0xFFFFFFFF); }
            float level = 0.45f;
            if (kind == 0) level += 0.09f * s.in(0.95f, 0.3f) + 0.09f * s.in(1.85f, 0.3f);
            if (kind == 1) level += (s.on ? 0.09f * s.in(0.95f, 0.3f) : 0) + 0.09f * s.in(1.85f, 0.3f);
            if (kind == 2) for (int i = 0; i < 6; i++) if (s.on || i < 3) level += 0.09f * s.in(0.95f + i * 0.38f, 0.3f);
            s.c.save(); s.c.translate(60 * (1 - Math.min(1, show)), 0);
            s.box(x, y, w, h, 24, Stage.alpha(0xCC3A3B40, show)); s.path.reset(); s.r.set(x, y, x + w, y + h); s.path.addRoundRect(s.r, 24, 24, android.graphics.Path.Direction.CW);
            s.c.save(); s.c.clipPath(s.path); s.fill.setColor(Stage.alpha(0xFFFFFFFF, show)); s.c.drawRect(x, y + h * (1 - Math.min(1, level)), x + w, y + h, s.fill); s.c.restore();
            boolean media = kind != 0 || s.on; int ink = Stage.alpha(0xFF4C8DF6, show);
            if (media) { if (s.has(SPEAKER)) s.system(SPEAKER, x + w / 2, y + h - 24, 22, ink); } else if (s.has(BELL)) s.system(BELL, x + w / 2, y + h - 24, 22, ink); else s.system("icon_volume", x + w / 2, y + h - 24, 20, ink);
            s.c.restore();
            if (kind == 0) s.write(s.on ? "Media" : "Ringtone", x - 14, y + h - 24, 15, Stage.alpha(0xFFFFFFFF, show), 500, 2);
            if (kind == 2 && !s.on) s.toast("Listening loudly may damage your hearing", 128, s.during(2.2f, 4.2f));
            if (second) s.write(s.t < 1.75f ? "First press" : "Second press", x - 14, 97, 15, Stage.alpha(0xFFFFFFFF, show), 500, 2);
        });
    }
    private static void window(Stage s, float x, float y, float w, float h, int app, float p) {
        if (p <= 0.02f) return;
        s.c.save(); s.c.scale(0.55f + 0.45f * p, 0.55f + 0.45f * p, x + w / 2, y + h); float a = Math.min(1, p * 1.6f);
        s.box(x - 1, y + 3, w + 2, h, 18, Stage.alpha(0x40000000, a)); s.box(x, y, w, h, 17, Stage.alpha(0xFFF7F7F8, a)); s.box(x + w / 2 - 14, y + 6, 28, 3, 1.5f, Stage.alpha(0xFF9A9AA0, a));
        float icon = Math.min(38, w * 0.36f); s.app(app, x + w / 2, y + h * 0.36f, icon, a);
        for (int i = 0; i < 3; i++) if (h > 100) s.box(x + 14, y + h * 0.62f + i * 13, (w - 28) * (i == 2 ? 0.55f : 1), 6, 3, Stage.alpha(0xFFE0E1E6, a));
        s.c.restore();
    }
    private static void toggle(Stage s, float x, float y, float on, float a) { s.box(x - 20, y - 11, 40, 22, 11, Stage.alpha(on > 0.5f ? 0xFF4C8DF6 : 0xFF3A3A3C, a)); s.dot(x - 9 + 18 * Math.min(1, on), y, 8.4f, Stage.alpha(0xFFFFFFFF, a)); }
    private static void arrow(Stage s, float x, float y, boolean up, int color) { float d = up ? -1 : 1; s.path.reset(); s.path.moveTo(x, y + 8 * d); s.path.lineTo(x - 8, y - 4 * d); s.path.lineTo(x + 8, y - 4 * d); s.path.close(); s.fill.setColor(color); s.c.drawPath(s.path, s.fill); }
    private static void print(Stage s, float x, float y, int color) {
        s.fill.setStyle(android.graphics.Paint.Style.STROKE); s.fill.setStrokeCap(android.graphics.Paint.Cap.ROUND); s.fill.setStrokeWidth(2.4f); s.fill.setColor(color);
        for (int i = 0; i < 4; i++) { float q = 5 + i * 5.5f; s.r.set(x - q, y - q, x + q, y + q * 1.25f); s.c.drawArc(s.r, 170 - i * 9, 200 + i * 14, false, s.fill); }
        s.fill.setStyle(android.graphics.Paint.Style.FILL); s.fill.setStrokeCap(android.graphics.Paint.Cap.BUTT);
    }
    private static void question(PixelScene v, String key, String title, final String ask) {
        final boolean low = key.equals(X + "low_battery"); v.add(key, title, 4.4f, s -> {
            s.wallpaper(0.5f); s.app(7, W / 2, 62, 50, 1); float p = s.on ? 0 : s.in(0.9f), y = 40 * (1 - p);
            if (s.on) { for (int i = 0; i < 4; i++) { float q = s.in(0.7f + i * 0.3f); s.box(W / 2 - 90, 104 + i * 17, 180 * q * (i % 2 == 0 ? 1 : 0.7f), 7, 3.5f, Stage.alpha(0xB3FFFFFF, q)); } }
            else if (p > 0.01f) { s.box(38, 76 + y, 317, 112, 28, Stage.alpha(0xFF2A2B30, p)); s.write(ask, W / 2, 108 + y, 14.5f, Stage.alpha(0xFFFFFFFF, p), 500, 1); s.box(54, 138 + y, 138, 36, 18, Stage.alpha(0xFF46474D, p)); s.box(201, 138 + y, 138, 36, 18, Stage.alpha(0xFF4C8DF6, p)); s.write(low ? "Not now" : "Don't allow", 123, 156 + y, 13.5f, Stage.alpha(0xFFFFFFFF, p), 500, 1); s.write(low ? "Battery saver" : "Allow once", 270, 156 + y, 13.5f, Stage.alpha(0xFFFFFFFF, p), 500, 1); }
        });
    }
    private static void message(PixelScene v, String key, String title, final int app, final String line) {
        v.add(key, title, 4.2f, s -> { home(s, 0.1f); s.box(40, 128, 313, 44, 22, 0xE62A2B30); s.write(s.t > 0.8f ? "Meeting moved to 4 pm" : "", 60, 150, 14, 0xFFFFFFFF, 400, 0); s.toast(s.appName(app) + " " + line, 92, s.on ? 0 : s.during(0.9f, 3.4f)); });
    }
    private static float tileX(int i) { return 58 + i * 92; }
    private static void clockMore(Stage s, String more, boolean bolt) {
        s.wallpaper(0.1f); float p = s.on ? s.in(1.1f) : 0, a = s.measure(s.time, 46, 500), b = s.measure(more, 36, 500) + 14, x = W / 2 - (a + b * p) / 2;
        s.write(s.time, x, 94, 46, 0xFFFFFFFF, 500, 0); if (p > 0.02f) s.write(more, x + a + 14, 96, 36, Stage.alpha(bolt ? 0xFF55D17B : 0xFFFFFFFF, p), 500, 0);
    }
    private static void sun(Stage s, float x, float y, float r, int color) {
        s.fill.setColor(color); s.c.drawCircle(x, y, r * 0.55f, s.fill); s.c.save(); s.c.translate(x, y);
        for (int i = 0; i < 8; i++) { s.r.set(-r * 0.09f, -r * 1.12f, r * 0.09f, -r * 0.78f); s.c.drawRoundRect(s.r, r * 0.09f, r * 0.09f, s.fill); s.c.rotate(45); } s.c.restore();
    }
    private static int mix(int a, int b, float t) {
        int out = 0; for (int i = 0; i < 32; i += 8) out |= Math.round((a >>> i & 255) + ((b >>> i & 255) - (a >>> i & 255)) * t) << i; return out;
    }

    private static void mark(Stage s, float x, float y, int kind, int color) {
        android.graphics.Path p = s.path; p.reset(); s.c.save(); s.c.translate(x, y); s.fill.setColor(color);
        if (kind == 0 || kind == 2) { if (kind == 0) s.c.scale(-1, 1); p.moveTo(-7, -7); p.lineTo(4, 0); p.lineTo(-7, 7); p.close(); p.addRect(5, -7, 7.5f, 7, android.graphics.Path.Direction.CW); }
        else if (kind == 1) { p.addRoundRect(-7, -9, -2, 9, 1.5f, 1.5f, android.graphics.Path.Direction.CW); p.addRoundRect(2, -9, 7, 9, 1.5f, 1.5f, android.graphics.Path.Direction.CW); }
        else if (kind == 3) { p.moveTo(0, 8); p.cubicTo(-14, -2, -6, -11, 0, -4); p.cubicTo(6, -11, 14, -2, 0, 8); p.close(); }
        else { for (int i = 0; i < 2; i++) { float f = i == 0 ? 1 : -1; p.moveTo(-8, 5 * f - 1); p.lineTo(-3, 5 * f - 1); p.lineTo(4, -5 * f - 1); p.lineTo(4, -5 * f - 4); p.lineTo(9, -5 * f); p.lineTo(4, -5 * f + 4); p.lineTo(4, -5 * f + 1); p.lineTo(-2, 5 * f + 1); p.lineTo(-8, 5 * f + 1); p.close(); } }
        s.c.drawPath(p, s.fill); s.c.restore();
    }
    private static void control(Stage s, float open, boolean tapped) {
        if (open <= 0.01f) return;
        s.glass(open); s.c.save(); s.c.translate(0, -s.H * 0.5f * (1 - open)); int a = Math.round(255 * Math.min(1, open)) << 24;
        s.write(s.date, 34, 32, 15, a | 0xFFFFFF, 400, 0);
        String[] names = {"icon_wifi", "icon_bluetooth", "icon_airplane", "icon_volume"};
        for (int row = 0; row < 2; row++) for (int i = 0; i < 4; i++) {
            float x = tileX(i), y = 80 + row * 66; boolean lit = row == 1 && i == 1 ? tapped : row == 0 && i == 1;
            s.dot(x, y, 27, Stage.alpha(lit ? 0xFFF4F4F6 : 0x59606168, open)); s.ring(x, y, 27, 1, Stage.alpha(0x26FFFFFF, open));
            String n = row == 0 ? names[i] : new String[]{"icon_hotspot", "alarm_soon", "icon_saver", "tile_shot"}[i];
            s.system(n, x, y, 22, Stage.alpha(lit ? 0xFF4C8DF6 : 0xFFFFFFFF, open));
        }
        s.c.restore();
    }
    private static void bar(PixelScene v, final String key, String title) {
        v.add(key, title, 3.4f, s -> {
            s.wallpaper(0.35f); float[] x = {W - 60}; s.playing = key; s.c.save(); s.c.translate(-W, 0); s.c.scale(2f, 2f); s.statusBar(48, 1, false, x, key);
            float q = (s.t - 0.35f) / 0.95f; if (q > 0 && q < 1) s.ring(x[0], 48, 9 + 9 * q, 1.6f, Stage.alpha(0xFF4C8DF6, 1 - q)); s.c.restore(); s.playing = null;
        });
    }
    private static void panel(Stage s, float a) { s.wallpaper(0); s.fill.setColor(Stage.alpha(0xEB101114, a)); s.c.drawRect(0, 0, W, s.H, s.fill); }
    private static final String[] GLYPHS = {"icon_wifi", "icon_bluetooth", "icon_zen", "icon_airplane", "icon_hotspot", "tile_dns", "icon_saver", "alarm_soon", "icon_headset", "icon_vpn", "tile_shot", "tile_sync"};
    private static void tiles(Stage s, float top, int columns, int rows, float tall, float a, float shape) {
        float gap = 6, wide = (W - 56 - gap * (columns - 1)) / columns; for (int r = 0; r < rows; r++) for (int i = 0; i < columns; i++) { int n = r * columns + i; boolean lit = n % 5 == 0 || n % 7 == 1; float x = 28 + i * (wide + gap), y = top + r * (tall + gap); s.box(x, y, wide, tall, lit ? Math.min(14, tall / 2.6f) : tall / 2, Stage.alpha(lit ? 0xFFD5D9F0 : 0x24FFFFFF, a)); s.system(GLYPHS[n % GLYPHS.length], x + wide / 2, y + tall / 2, Math.min(21, tall * 0.5f), Stage.alpha(lit ? 0xFF20222B : 0xFFFFFFFF, a)); }
    }
    private static void handset(Stage s, float x, float y, float a) { s.box(x - 48, y - 86, 96, 172, 19, Stage.alpha(0xFF3A3D45, a)); s.box(x - 43, y - 81, 86, 162, 14, Stage.alpha(0xFF16181D, a)); s.dot(x, y - 70, 3, Stage.alpha(0xFF000000, a)); s.write(s.time, x, y - 26, 22, Stage.alpha(0xFFFFFFFF, a), 500, 1); }
    private static void player(Stage s, boolean wave) {
        float p = s.on ? s.in(1.2f) : 0, x = 28, y = 34, w = W - 56, h = 142; s.wallpaper(0.1f); s.box(x, y, w, h, 26, 0xFF2A2E45); s.box(x + 16, y + 16, 46, 46, 12, 0xFFB2466A); s.dot(x + 39, y + 39, 12, 0xFFF3C1A1); s.dot(x + 39, y + 39, 4, 0xFF4A55B8); s.write("Evening drive", x + 74, y + 30, 15.5f, 0xFFFFFFFF, 600, 0); s.write("Your music", x + 74, y + 50, 12.5f, 0xB3FFFFFF, 400, 0);
        float name = wave ? 1 : 1 - p, chip = 30 + 74 * name; s.box(x + w - 14 - chip, y + 14, chip, 26, 13, 0x33FFFFFF); s.system("icon_headset", x + w - 14 - chip + 15, y + 27, 14, 0xFFFFFFFF); if (name > 0.05f) s.write("Headphones", x + w - 24, y + 27, 11, Stage.alpha(0xFFFFFFFF, name), 500, 2);
        mark(s, x + w / 2 - 62, y + 84, 0, 0xFFFFFFFF); mark(s, x + w / 2, y + 84, 1, 0xFFFFFFFF); mark(s, x + w / 2 + 62, y + 84, 2, 0xFFFFFFFF); float bx = x + 20, bw = w - 40, by = y + 118, head = bx + bw * (0.35f + 0.02f * s.t), high = wave ? 1 - p : 1; s.box(head + 6, by - 1.5f, bx + bw - head - 6, 3, 1.5f, 0x40FFFFFF); s.path.reset();
        for (float a = bx; a <= head - 6; a += 2) { float ease = Math.min(1, Math.min(a - bx, head - 6 - a) / 10), yy = by + 3.4f * high * ease * (float) Math.sin(a / 3.8f - s.t * 5); if (a == bx) s.path.moveTo(a, yy); else s.path.lineTo(a, yy); }
        s.fill.setStyle(android.graphics.Paint.Style.STROKE); s.fill.setStrokeWidth(3.2f); s.fill.setColor(0xFFFFFFFF); s.c.drawPath(s.path, s.fill); s.fill.setStyle(android.graphics.Paint.Style.FILL); s.box(head - 2, by - 8, 4, 16, 2, 0xFFFFFFFF);
    }
}
