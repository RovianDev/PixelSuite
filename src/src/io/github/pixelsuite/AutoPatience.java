package io.github.pixelsuite;

import android.content.Context;
import android.os.Handler;
import android.os.Message;
import android.os.SystemClock;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.WeakHashMap;

final class AutoPatience {
    private AutoPatience() {}
    private static final String TAG = "AutoPatience", HANGS = "%s: Possible ANR detected", WAITS = "Waits", ANSWERS = "Answers"; private static final int MORE = 2, STEP = 10000;

    private static final Object[][] LONGER = {{"default", 20000L}, {"finish", 20000L}, {"stop", 20000L}, {"pause", 25000L}, {"resume", 25000L}, {"start", 30000L}, {"on_new_intent", 25000L}, {"input_event", 30000L}, {"input_focus_change", 30000L}, {"video_config_change", 25000L}, {"setup", 35000L}};
    private static final class Given { int times; long at; }
    private static final WeakHashMap<Object, Given> sGiven = new WeakHashMap<Object, Given>();

    static void start(Context c, ClassLoader cl) {
        if (PixelKit.value(AutoAny.KEY) == 0 && PixelKit.value(AutoLook.KEY) == 0) return;
        try {
            HashMap<String, Object> want = new HashMap<String, Object>(); for (Object[] l : LONGER) want.put("ClientAnrs__" + l[0] + "_timeout_ms", l[1]); String missing = AutoFlags.answer(cl, want, null, null); int n = 0;
            for (Method m : DexLook.methods(c, cl, HANGS)) { Class<?>[] a = m.getParameterTypes(); if (a.length != 1 || a[0] != Message.class || !Handler.class.isAssignableFrom(m.getDeclaringClass())) continue; n++; Xp.hookMethod(m, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { if (((Message) p.args[0]).what == 1 && again((Handler) p.thisObject)) p.setResult(null); } }); }
            if (n == 0) throw new IllegalStateException("it's watched another way"); if (missing.isEmpty()) Health.solved(AutoGuard.HEALTH, WAITS); else Health.problem(AutoGuard.HEALTH, WAITS, "This Android Auto has no switch for: " + missing);
        } catch (Throwable t) { Health.problem(AutoGuard.HEALTH, WAITS, "When your phone is busy, the whole car screen can turn white: this Android Auto changed: " + t.getMessage()); }
    }

    private static synchronized boolean again(Handler watch) {
        long now = SystemClock.elapsedRealtime(); Given g = sGiven.get(watch); if (g == null) sGiven.put(watch, g = new Given()); if (now - g.at > STEP * 2) g.times = 0; g.at = now;
        if (g.times >= MORE) { Health.problem(AutoGuard.HEALTH, ANSWERS, "The whole car screen went white for a moment: Android Auto's screens didn't answer for half a minute"); return false; }
        g.times++; watch.sendMessageDelayed(watch.obtainMessage(1), STEP); Health.trace(TAG, "a screen in the car didn't answer for " + g.times * STEP / 1000 + " seconds, it gets more time"); return true;
    }
}
