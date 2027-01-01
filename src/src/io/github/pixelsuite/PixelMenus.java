package io.github.pixelsuite;

import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.ResolveInfo;
import android.os.Binder;
import android.provider.Settings;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

final class PixelMenus {
    private PixelMenus() {}
    static final String SHARE = PixelKit.PREFIX + "share_hide", OPEN = PixelKit.PREFIX + "open_hide", TEXT = PixelKit.PREFIX + "text_hide", RECENTS = PixelKit.PREFIX + "recents_hide", ANIM = PixelKit.PREFIX + "anim_speed";

    static void menu(PixelKit.Kit k, final String key) {
        k.after("com.android.server.pm.ComputerEngine", "queryIntentActivitiesInternal", 9, new PixelKit.Call() { @Override public void run(Xp.Param p) { filter(p, key); } });
    }
    private static boolean share(String action) { return Intent.ACTION_SEND.equals(action) || Intent.ACTION_SEND_MULTIPLE.equals(action) || Intent.ACTION_SENDTO.equals(action); }
    private static void filter(Xp.Param p, String key) {
        if (!(p.args[0] instanceof Intent) || !(p.getResult() instanceof List)) return;
        Intent i = (Intent) p.args[0]; String action = i.getAction(); if (action == null || i.getComponent() != null || i.getPackage() != null) return;
        if (SHARE.equals(key) ? !share(action) || i.getData() != null : OPEN.equals(key) ? !Intent.ACTION_VIEW.equals(action) || i.getData() == null : !Intent.ACTION_PROCESS_TEXT.equals(action)) return;
        List<?> all = (List<?>) p.getResult(); Set<String> hidden = PixelKit.apps(key); if (all.size() < 2 && !TEXT.equals(key) || hidden.isEmpty()) return;
        if (!TEXT.equals(key) && !menuApp(Binder.getCallingUid())) return;
        ArrayList<Object> left = new ArrayList<Object>(all.size());
        for (Object o : all) if (!(o instanceof ResolveInfo) || ((ResolveInfo) o).activityInfo == null || !hidden.contains(((ResolveInfo) o).activityInfo.packageName)) left.add(o);
        if (left.size() == all.size() || left.isEmpty() && !TEXT.equals(key)) return;
        p.setResult(left);
    }
    private static final android.util.SparseBooleanArray sMenus = new android.util.SparseBooleanArray();
    private static boolean menuApp(int uid) {
        if (uid % 100000 < 10000) return true;
        synchronized (sMenus) { int at = sMenus.indexOfKey(uid); if (at >= 0) return sMenus.valueAt(at); }
        boolean yes = false; long id = Binder.clearCallingIdentity();
        try {
            android.content.pm.PackageManager pm = PixelKit.sContext.getPackageManager(); String[] names = pm.getPackagesForUid(uid);
            if (names != null) for (String n : names) if (n.contains("intentresolver") || n.startsWith("com.android.") && (pm.getApplicationInfo(n, 0).flags & ApplicationInfo.FLAG_SYSTEM) != 0) yes = true;
        } catch (Throwable t) { return false; } finally { Binder.restoreCallingIdentity(id); }
        synchronized (sMenus) { sMenus.put(uid, yes); } return yes;
    }

    static void recents(PixelKit.Kit k) {
        k.after("com.android.server.wm.ActivityTaskManagerService", "getRecentTasks", 3, new PixelKit.Call() { @Override public void run(Xp.Param p) {
            Set<String> apps = PixelKit.apps(RECENTS); if (p.getResult() == null || apps.isEmpty()) return;
            for (Iterator<?> it = ((List<?>) Xp.callMethod(p.getResult(), "getList")).iterator(); it.hasNext(); ) if (hidden(it.next(), apps)) it.remove();
        } });
    }
    private static Field sVisible, sFocused;
    private static Field field(String name) throws Exception { Field f = Class.forName("android.app.TaskInfo").getDeclaredField(name); f.setAccessible(true); return f; }
    private static boolean hidden(Object task, Set<String> apps) {
        try {
            ActivityManager.RecentTaskInfo info = (ActivityManager.RecentTaskInfo) task;
            String app = info.baseIntent != null && info.baseIntent.getComponent() != null ? info.baseIntent.getComponent().getPackageName() : info.topActivity != null ? info.topActivity.getPackageName() : null;
            if (app == null || !apps.contains(app)) return false;
            if (sVisible == null) { sFocused = field("isFocused"); sVisible = field("isVisible"); }
            return !sFocused.getBoolean(info) && !(sVisible.getBoolean(info) && String.valueOf(Xp.callMethod(info, "getConfiguration")).contains("mWindowingMode=multi-window"));
        } catch (Throwable t) { Health.problem("kit_recents_hide", "Recents", String.valueOf(t)); return false; }
    }

    private static final String[] SCALES = {"window_animation_scale", "transition_animation_scale", "animator_duration_scale"}; private static final String BEFORE = "pixelsuite_anim_before";
    static final Runnable SPEED = new Guarded() { @Override void go() {
        Context c = PixelKit.sContext; long id = Binder.clearCallingIdentity();
        try {
            int v = PixelKit.value(ANIM); android.content.ContentResolver r = c.getContentResolver(); String was = Settings.Secure.getString(r, BEFORE);
            if (v == 0) {
                if (was == null || was.isEmpty()) return; String[] old = was.split(",");
                for (int i = 0; i < SCALES.length && i < old.length; i++) Settings.Global.putString(r, SCALES[i], "-".equals(old[i]) ? null : old[i]);
                Settings.Secure.putString(r, BEFORE, ""); return;
            }
            if (was == null || was.isEmpty()) { StringBuilder b = new StringBuilder(); for (String s : SCALES) { String x = Settings.Global.getString(r, s); b.append(b.length() == 0 ? "" : ",").append(x == null ? "-" : x); } Settings.Secure.putString(r, BEFORE, b.toString()); }
            String want = v == 1 ? "0.75" : v == 2 ? "0.5" : v == 3 ? "0.3" : "1.4"; for (String s : SCALES) if (!want.equals(Settings.Global.getString(r, s))) Settings.Global.putString(r, s, want);
        } catch (Throwable t) { Health.problem("kit_anim_speed", "Speed", String.valueOf(t)); } finally { Binder.restoreCallingIdentity(id); }
    } };
}
