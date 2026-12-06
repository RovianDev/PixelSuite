package io.github.pixelsuite;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;

final class MenuOrderList {

    interface Switches {
        Switch make(String key, String title, Runnable changed);

        void style(Switch sw);
    }

    private final Activity a;
    private final Executor io;
    private final int text, text2;
    private final Switches switches;
    private final LinearLayout ours, stock;
    private final Handler main = new Handler(Looper.getMainLooper());
    private List<String> order;
    private final java.util.LinkedHashMap<String, String> known = new java.util.LinkedHashMap<String, String>();
    private final java.util.Set<String> hidden = new java.util.HashSet<String>();
    private boolean loaded;

    MenuOrderList(Activity a, Executor io, int text, int text2, Switches switches) {
        this.a = a; this.io = io; this.text = text; this.text2 = text2; this.switches = switches;
        ours = box(); stock = box();
        order = MenuOrder.normalize(null);
        fill();
        io.execute(() -> {
            List<String> out = Root.run("settings get secure " + MenuOrder.KEY + "; settings get secure " + MenuOrder.HIDDEN);

            List<String> xml = Root.global("cat /data/data/com.google.android.apps.nexuslauncher/shared_prefs/" + MenuOrder.SEEN + ".xml 2>/dev/null; true");
            Health.trace("MenuOrderList", "order list: launcher's actions file " + (xml == null ? "not read" : xml.size() + " lines") + ", phone's own view " + Root.globalView());
            final java.util.LinkedHashMap<String, String> seen = new java.util.LinkedHashMap<String, String>();
            if (xml != null) {
                StringBuilder all = new StringBuilder(); for (String l : xml) all.append(l).append('\n');
                java.util.Map<String, String> labels = new java.util.HashMap<String, String>();
                String seq = "";
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("<string name=\"([^\"]+)\">([^<]*)</string>").matcher(all);
                while (m.find()) { String k = unxml(m.group(1)), v = unxml(m.group(2)); if ("__seq".equals(k)) seq = v; else if (k.startsWith(MenuOrder.PREFIX)) labels.put(k, v); }
                for (String t : seq.split(",")) if (labels.containsKey(t)) seen.put(t, labels.get(t));
                for (java.util.Map.Entry<String, String> e : labels.entrySet()) if (!seen.containsKey(e.getKey())) seen.put(e.getKey(), e.getValue());
            }
            final String v = out == null || out.isEmpty() ? "" : out.get(0).trim();
            final String h = out == null || out.size() < 2 ? "" : out.get(1).trim();
            main.post(() -> {
                known.clear(); known.putAll(seen);
                hidden.clear(); for (String t : h.split(",")) { t = t.trim(); if (t.startsWith(MenuOrder.PREFIX) || MenuOrder.hideable(t)) hidden.add(t); }
                if (!v.isEmpty() && !"null".equals(v)) order = MenuOrder.normalize(v);
                loaded = true;
                fill();
            });
        });
    }

    View oursView() { return ours; }

    View stockView() { return stock; }

    private LinearLayout box() {
        LinearLayout b = new LinearLayout(a);
        b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(12), dp(10), dp(16), dp(10));
        b.setClipChildren(false);
        return b;
    }

    private int dp(float v) { return Math.round(v * a.getResources().getDisplayMetrics().density); }

    private List<String> full() {
        List<String> out = new ArrayList<String>();
        for (String t : order) {
            if (MenuOrder.STOCK.equals(t)) { for (String k : known.keySet()) if (!order.contains(k)) out.add(k); out.add(t); continue; }
            out.add(t);
        }
        if (!out.contains(MenuOrder.STOCK)) {
            int last = -1;
            for (int k = 0; k < out.size(); k++) if (out.get(k).startsWith(MenuOrder.PREFIX)) last = k;
            out.add(last + 1, MenuOrder.STOCK);
        }
        return out;
    }

    private void fill() {
        final List<String> mine = new ArrayList<String>(), theirs = new ArrayList<String>();
        for (String t : full()) {
            if (MenuOrder.STOCK.equals(t)) continue;
            if (t.startsWith(MenuOrder.PREFIX)) { if (known.containsKey(t)) theirs.add(t); } else mine.add(t);
        }
        list(ours, mine, false);
        list(stock, theirs, true);
    }

    private void list(final LinearLayout box, final List<String> list, final boolean launcher) {
        box.removeAllViews();
        TextView hint = new TextView(a);
        hint.setTextSize(13); hint.setTextColor(text2);
        hint.setPadding(dp(8), dp(4), dp(4), dp(6));
        if (launcher && list.isEmpty()) {

            hint.setText(I18n.cs(loaded ? "Hold an app on the home screen once, then come back: Pixel launcher's shortcuts show up here." : "Hold and drag to change the order."));
            if (!loaded) hint.setVisibility(View.INVISIBLE);
            box.addView(hint);
            return;
        }
        hint.setText(I18n.cs("Hold and drag to change the order."));
        box.addView(hint);
        final LinearLayout rows = new LinearLayout(a);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setClipChildren(false);
        box.addView(rows);
        final int rowHeight = dp(52);
        for (int i = 0; i < list.size(); i++) {
            final String tag = list.get(i);
            final LinearLayout row = new LinearLayout(a);
            row.setGravity(Gravity.CENTER_VERTICAL);
            ImageView grip = new ImageView(a);
            grip.setImageDrawable(new SearchGlyph(SearchGlyph.GRIP, text2));
            grip.setPadding(dp(8), dp(14), dp(12), dp(14));
            grip.setContentDescription(I18n.cs("Hold and drag to change the order."));
            row.addView(grip, new LinearLayout.LayoutParams(dp(44), rowHeight));
            final CharSequence title = launcher ? known.get(tag) : I18n.cs(MenuOrder.name(tag));
            final TextView name = new TextView(a);
            name.setText(title);
            name.setTextSize(16);
            row.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
            final String own = launcher ? null : MenuOrder.ownKey(tag);
            final Switch sw;
            if (own != null) {

                final Switch[] made = new Switch[1];
                made[0] = switches.make(own, MenuOrder.name(tag), () -> name.setTextColor(made[0] != null && made[0].getVisibility() == View.VISIBLE && !made[0].isChecked() ? text2 : text));
                sw = made[0];
                row.setTag("search.anchor:" + own);
            } else {
                sw = new Switch(a);
                switches.style(sw);
                sw.setChecked(!hidden.contains(tag));
                sw.jumpDrawablesToCurrentState();
                sw.setOnCheckedChangeListener((b, on) -> {
                    if (on) hidden.remove(tag); else hidden.add(tag);
                    name.setTextColor(on ? text : text2);
                    StringBuilder out = new StringBuilder();
                    for (String t : hidden) { if (out.length() > 0) out.append(','); out.append(t); }
                    final String value = out.toString();
                    io.execute(() -> {
                        boolean ok = Root.run(value.isEmpty() ? "settings delete secure " + MenuOrder.HIDDEN : "settings put secure " + MenuOrder.HIDDEN + " '" + value.replace("'", "") + "'") != null;
                        if (!ok) main.post(() -> AppToast.makeText(a, I18n.cs("Could not save this option"), 0).show());
                    });
                });
            }
            sw.setContentDescription(title);
            name.setTextColor(sw.getVisibility() == View.VISIBLE && !sw.isChecked() ? text2 : text);
            row.addView(sw);
            rows.addView(row, new LinearLayout.LayoutParams(-1, rowHeight));
            final int start = i;
            View.OnTouchListener drag = new View.OnTouchListener() {
                float downY; int now; boolean held;
                public boolean onTouch(View v, MotionEvent e) {
                    int act = e.getActionMasked();
                    if (act != MotionEvent.ACTION_DOWN && !held) return true;
                    if (act == MotionEvent.ACTION_DOWN) {
                        held = true; downY = e.getRawY(); now = start;
                        v.getParent().requestDisallowInterceptTouchEvent(true);
                        row.setElevation(dp(6)); row.setScaleX(1.02f); row.setScaleY(1.02f);
                        v.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                    } else if (act == MotionEvent.ACTION_MOVE) {
                        float dy = Math.max(-start * rowHeight, Math.min((list.size() - 1 - start) * rowHeight, e.getRawY() - downY));
                        row.setTranslationY(dy);
                        int to = start + Math.round(dy / rowHeight);
                        if (to != now) {
                            now = to;
                            v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
                            for (int j = 0; j < rows.getChildCount(); j++) {
                                if (j == start) continue;
                                float shift = j > start && j <= to ? -rowHeight : j < start && j >= to ? rowHeight : 0;
                                rows.getChildAt(j).animate().translationY(shift).setDuration(160).start();
                            }
                        }
                    } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
                        held = false;
                        final boolean moved = act == MotionEvent.ACTION_UP && now != start;
                        final int to = now;
                        for (int j = 0; j < rows.getChildCount(); j++) rows.getChildAt(j).animate().cancel();
                        main.post(() -> {
                            if (moved) {

                                List<String> kind = new ArrayList<String>(list);
                                kind.add(to, kind.remove(start));
                                List<String> next = full();
                                int k = 0;
                                for (int j = 0; j < next.size(); j++) if (list.contains(next.get(j)) && k < kind.size()) next.set(j, kind.get(k++));
                                order = next;
                                save(MenuOrder.encode(next));
                            }
                            if (ours.isAttachedToWindow() || stock.isAttachedToWindow()) fill();
                        });
                    }
                    return true;
                }
            };
            grip.setOnTouchListener(drag);
        }
    }

    private static String unxml(String s) {
        return s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&#39;", "'").replace("&amp;", "&");
    }

    private void save(final String value) {
        io.execute(() -> {
            final boolean ok = Root.run("settings put secure " + MenuOrder.KEY + " '" + value.replace("'", "") + "'") != null;
            if (!ok) main.post(() -> AppToast.makeText(a, I18n.cs("Could not save this option"), 0).show());
        });
    }
}
