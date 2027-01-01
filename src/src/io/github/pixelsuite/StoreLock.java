package io.github.pixelsuite;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Binder;

import java.lang.reflect.Method;
import java.util.Set;

final class StoreLock {
    private StoreLock() {}
    static final String HEALTH = "StoreLock"; private static final String DOOR = "Android's lock", PREFS = "store_lock";

    static void installSystem(ClassLoader cl) {
        try {
            int n = 0; for (Method m : Xp.findClass("com.android.server.pm.PackageInstallerService", cl).getDeclaredMethods()) {
                Class<?>[] a = m.getParameterTypes(); if (!"createSession".equals(m.getName()) || a.length < 3 || !a[0].getName().endsWith("SessionParams") || a[1] != String.class) continue; n++;
                Xp.hookMethod(m, new Xp.Callback() { @Override protected void beforeHookedMethod(Xp.Param p) { String held = null; try { held = held(p.args[0], p.args[1]); } catch (Throwable t) { Health.problem(HEALTH, DOOR, "Android couldn't look whether an app is held back: " + t); }
                    if (held != null) { Health.trace(HEALTH, "the Play Store wanted to update " + held + ": refused"); p.setResult(-1);   } } });
            }
            if (n == 0) throw new NoSuchMethodException("createSession"); Health.solved(HEALTH, DOOR);
        } catch (Throwable t) { Health.problem(HEALTH, DOOR, "Only the Play Store itself holds your apps back, Android doesn't: this version changed: " + t); }
    }
    private static String held(Object params, Object installer) throws Exception {
        if (params == null || !StoreBlocker.PLAY.equals(installer)) return null; Object name = params.getClass().getField("appPackageName").get(params); if (!(name instanceof String)) return null; String pkg = (String) name;
        Context c = (Context) Xp.callMethod(Class.forName("android.app.ActivityThread").getMethod("currentActivityThread").invoke(null), "getSystemContext"); long who = Binder.clearCallingIdentity();
        try { if (!StoreBlocker.blocked(c.getContentResolver()).contains(pkg) || StoreBlocker.yours(c.getContentResolver(), pkg)) return null; try { c.getPackageManager().getPackageInfo(pkg, 0); } catch (PackageManager.NameNotFoundException fresh) { return null; } return pkg; } finally { Binder.restoreCallingIdentity(who); }
    }

    static void look(final Context c) {
        new Thread(() -> { SharedPreferences s = c.getSharedPreferences(PREFS, 0); SharedPreferences.Editor e = s.edit(); long day = 86400000L, now = System.currentTimeMillis(); PackageManager pm = c.getPackageManager();
            Set<String> held = StoreBlocker.blocked(c.getContentResolver()), fixed = StoreBlocker.guarded(c.getContentResolver());
            boolean member = StoreBlocker.member(), app = PatronAccess.unlocked(); if (PatronAccess.initialized() && member != app) { android.os.SystemClock.sleep(4000); member = StoreBlocker.member(); app = PatronAccess.unlocked(); }
            if (PatronAccess.initialized() && member != app) Health.problem(HEALTH, "Members", member ? "YouTube and Android Auto are held back for someone who isn't a member" : "You're a member, but YouTube and Android Auto aren't held back: the Play Store can update them");
            else if (!java.util.Collections.disjoint(fixed, StoreBlocker.MEMBERS) && !member) Health.problem(HEALTH, "Members", "YouTube or Android Auto is held back for free users too"); else Health.solved(HEALTH, "Members");
            for (String pkg : StoreBlocker.CORE) try {
                PackageInfo i; try { i = pm.getPackageInfo(pkg, 0); } catch (PackageManager.NameNotFoundException no) { e.remove(pkg).remove("broke " + pkg); Health.solved(HEALTH, pkg); continue; }
                String name = String.valueOf(i.applicationInfo.loadLabel(pm)); if (fixed.contains(pkg) && !held.contains(pkg)) { Health.problem(HEALTH, pkg, name + " isn't held back: the Play Store can update it"); continue; }
                String was = s.getString(pkg, null), is = String.valueOf(i.versionName), by = pm.getInstallerPackageName(pkg), broke = s.getString("broke " + pkg, null); boolean on = held.contains(pkg);
                if (was != null && !was.equals(is)) {
                    boolean mine = now - s.getLong("mine " + pkg, 0) < day, bad = on && s.getBoolean("held " + pkg, false) && !mine && StoreBlocker.PLAY.equals(by); Health.trace(HEALTH, pkg + " " + was + " > " + is + " by " + by + (mine ? ", you wanted it" : ""));
                    broke = bad ? is : null; if (bad) e.putString("broke " + pkg, is).putLong("since " + pkg, now); else e.remove("broke " + pkg);
                }
                e.putString(pkg, is).putBoolean("held " + pkg, on);
                long code = ((Number) PackageInfo.class.getMethod("getLongVersionCode").invoke(i)).longValue(); if (SafeApps.of(pkg) != null && SafeApps.instead(pkg, is, code) == null && broke != null) { broke = null; e.remove("broke " + pkg); }
                if (is.equals(broke) && s.getLong("since " + pkg, now) > now - 7 * day) Health.problem(HEALTH, pkg, "The Play Store updated " + name + " to " + is + " although it's held back. Put the saved version back in Backup & Restore"); else Health.solved(HEALTH, pkg);
            } catch (Throwable t) { Health.problem(HEALTH, pkg, "Couldn't look whether it's held back: " + t); }
            e.apply(); }, "StoreLock").start();
    }

    static void mine(Context c, String pkg) { try { c.getSharedPreferences(PREFS, 0).edit().putLong("mine " + pkg, System.currentTimeMillis()).apply(); } catch (Throwable ignored) { } }
}
