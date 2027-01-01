package io.github.pixelsuite;

abstract class Guarded implements Runnable {
    abstract void go() throws Throwable;
    @Override public final void run() {
        try { go(); }
        catch (Throwable t) { StackTraceElement[] s = t.getStackTrace(); Health.problem("PixelKit", "Task", t + (s.length > 0 ? " at " + s[0] : "")); }
    }
}
