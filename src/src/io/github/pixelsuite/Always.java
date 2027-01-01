package io.github.pixelsuite;

final class Always extends Xp.Callback {
    private final String part, check; private final PixelKit.Call before, after; private int fails; private volatile boolean off;
    Always(String part, String check, PixelKit.Call before, PixelKit.Call after) { this.part = part; this.check = check; this.before = before; this.after = after; }
    @Override protected void beforeHookedMethod(Xp.Param p) { if (before != null && !off) call(before, p); }
    @Override protected void afterHookedMethod(Xp.Param p) { if (after != null && !off) call(after, p); }
    private void call(PixelKit.Call c, Xp.Param p) {
        String was = PixelKit.sNow.get(); PixelKit.sNow.set(part);
        try { c.run(p); }
        catch (Throwable t) { if (++fails >= 5) off = true; Health.problem(part, check, t + (off ? " (switched off until the next restart)" : "")); }
        finally { PixelKit.sNow.set(was); }
    }
    static void hook(String part, String check, ClassLoader cl, String cls, String method, int args, PixelKit.Call before, PixelKit.Call after) {
        String was = PixelKit.sNow.get(); PixelKit.sNow.set(part);
        try {
            Class<?> c = null; for (String n : cls.split("\\|")) try { c = Class.forName(n, false, cl); break; } catch (Throwable none) { }
            if (c == null) throw new IllegalStateException(cls + " not found"); int n = 0; Always one = new Always(part, check, before, after);
            for (String name : method.split("\\|")) { for (java.lang.reflect.Method m : c.getDeclaredMethods()) if (m.getName().equals(name) && (args < 0 || m.getParameterTypes().length == args) && !java.lang.reflect.Modifier.isAbstract(m.getModifiers()) && Xp.hookMethod(m, one) != null) n++; if (n > 0) break; }
            if (n == 0) throw new IllegalStateException(c.getName() + "#" + method + " not found"); Health.solved(part, check + " target");
        } catch (Throwable t) { Health.problem(part, check + " target", "This part of Android changed: " + t.getMessage()); }
        finally { PixelKit.sNow.set(was); }
    }
    static void open(String part, ClassLoader cl, String cls, String method) {
        try { int n = 0; for (java.lang.reflect.Method m : Class.forName(cls, false, cl).getDeclaredMethods()) if (m.getName().equals(method)) { Xp.deoptimize(m); n++; } if (n == 0) throw new IllegalStateException(cls + "#" + method + " not found"); Health.solved(part, method + " open"); }
        catch (Throwable t) { Health.problem(part, method + " open", "This part of Android changed: " + t.getMessage()); }
    }
}
