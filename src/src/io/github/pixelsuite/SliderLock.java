package io.github.pixelsuite;

import android.content.Context;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.LinearLayout;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.Executor;

final class SliderLock {
    private SliderLock() {}
    static final String KEY = "pixelsuite_slider_locks", HEALTH = "SliderLock";
    private static Set<String> sLocked;

    private static synchronized Set<String> all(Context c) {
        if (sLocked == null) { sLocked = new LinkedHashSet<String>(); String v = null; try { v = Settings.Secure.getString(c.getContentResolver(), KEY); } catch (Throwable ignored) { } if (v != null) for (String s : v.split(",")) if (s.matches("[a-z0-9_]+") && !"null".equals(s)) sLocked.add(s); }
        return sLocked;
    }

    static synchronized void fresh() { sLocked = null; }
    static synchronized boolean on(Context c, String id) { return all(c).contains(id); }
    static void set(final Context c, String id, boolean on, Executor io) {
        final String now; synchronized (SliderLock.class) { if (on) all(c).add(id); else all(c).remove(id); now = String.join(",", all(c)); }
        io.execute(() -> { boolean ok = Root.run(now.isEmpty() ? "settings delete secure " + KEY : "settings put secure " + KEY + " " + now) != null; if (ok) Health.solved(HEALTH, "Saved"); else Health.problem(HEALTH, "Saved", "A locked slider isn't locked anymore the next time: it couldn't be saved"); });
    }
    static SearchLock view(Context c, final String id, int color, final Executor io, final Turned turned) {
        final SearchLock v = new SearchLock(c, color, on(c, id)); v.setContentDescription(I18n.cs("Lock the slider")); v.setFocusable(true);
        v.setOnClickListener(x -> { boolean next = !on(c, id); set(c, id, next, io); x.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK); v.set(next); turned.now(next); }); return v;
    }
    interface Turned { void now(boolean locked); }

    static void add(LinearLayout head, final OpacitySlider s, String id, int color, Executor io) {
        final Context c = head.getContext(); float d = c.getResources().getDisplayMetrics().density; final SearchLock v = view(c, id, color, io, locked -> s.lock(locked, true));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(Math.round(34 * d), Math.round(34 * d)); p.setMarginStart(Math.round(6 * d)); p.setMarginEnd(Math.round(-6 * d)); head.addView(v, p);
        s.lock(on(c, id), false); s.refused = () -> { v.refuse(); Health.solved(HEALTH, "Holds"); };
        s.watch = () -> { if (on(c, id)) Health.problem(HEALTH, "Holds", "A locked slider still moves: " + id); };
    }
}
