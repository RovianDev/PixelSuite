package io.github.pixelsuite;

import android.view.Choreographer;
import android.view.View;

final class SpringEnd implements Choreographer.FrameCallback {
    interface Host { void lifted(float by); }
    private static final float K = 180, C = 26.8f;
    private final View view; private final Host host; private float lift, pull, speed; private boolean running; private long last, began;
    SpringEnd(View view, Host host) { this.view = view; this.host = host; }

    float lift() { return lift; }
    boolean pulled() { return pull != 0; }
    private float size() { return Math.max(1, view.getHeight()); }
    private void set(float to) { if (to == lift) return; lift = to; host.lifted(to); }
    private void finger() { float s = size(), x = Math.abs(pull); set(Math.signum(pull) * (1 - 1 / (x * .55f / s + 1)) * s); }

    float take(float dy) {
        if (pull == 0 || Math.signum(dy) == Math.signum(pull)) return dy; float back = Math.min(Math.abs(pull), Math.abs(dy)) * Math.signum(dy); pull += back; if (Math.abs(pull) < .01f) pull = 0; finger(); return dy - back;
    }
    void add(float over) { pull += over; finger(); }

    void release(float v) { speed = v; if (running || lift == 0 && v == 0) return; pull = 0; running = true; last = 0; began = System.nanoTime(); Choreographer.getInstance().postFrameCallback(this); }
    void arrive(float v) { if (running || lift != 0) return; float most = 90 * view.getResources().getDisplayMetrics().density * 13.4f * 2.718f; release(most * (float) Math.tanh(v / most)); }

    void hold() { if (!running) return; running = false; speed = 0; Choreographer.getInstance().removeFrameCallback(this); float s = size(), a = Math.min(Math.abs(lift), s * .99f); pull = Math.signum(lift) * (1 / (1 - a / s) - 1) * s / .55f; }
    void end() { if (running) Choreographer.getInstance().removeFrameCallback(this); running = false; speed = pull = 0; set(0); }

    @Override public void doFrame(long now) {
        if (!running) return; float dt = last == 0 ? .008f : Math.min(.04f, (now - last) / 1e9f), x = lift, side = Math.signum(lift == 0 ? speed : lift); last = now;
        for (float t = 0; t < dt; t += .002f) { speed += (-K * x - C * speed) * .002f; x += speed * .002f; }
        if (Math.abs(x) <= .3f && Math.abs(speed) < 12 || x * side < 0) { x = 0; running = false; speed = 0; pull = 0; Health.solved("SettingsActivity", "Page ends"); } else if (now - began > 4000000000L) { x = 0; running = false; speed = 0; pull = 0; Health.problem("SettingsActivity", "Page ends", "The end of a page didn't spring back by itself"); } set(x); if (running) Choreographer.getInstance().postFrameCallback(this);
    }
}
