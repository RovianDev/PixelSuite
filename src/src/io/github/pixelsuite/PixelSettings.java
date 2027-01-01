package io.github.pixelsuite;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

final class PixelSettings {
    private PixelSettings() {}

    static void never(PixelKit.Kit k) {
        final String page = "com.android.settings.display.ScreenTimeoutSettings"; k.cls(page + "$TimeoutCandidateInfo");
        k.after(page, "getCandidates", 0, new PixelKit.Call() { @Override public void run(Xp.Param p) throws Throwable {
            if (!(p.getResult() instanceof List)) return;
            android.app.admin.DevicePolicyManager rules = (android.app.admin.DevicePolicyManager) PixelKit.sContext.getSystemService(Context.DEVICE_POLICY_SERVICE); if (rules != null && rules.getMaximumTimeToLock(null) != 0) return;
            ArrayList<Object> all = new ArrayList<Object>((List<?>) p.getResult());
            all.add(Xp.newInstance(Class.forName(page + "$TimeoutCandidateInfo", false, p.thisObject.getClass().getClassLoader()), I18n.cs("Never"), String.valueOf(Integer.MAX_VALUE), true));
            p.setResult(all);
        } });
    }

    static void overlay(PixelKit.Kit k) {
        final String page = "com.android.settings.applications.appinfo.DrawOverlayDetails"; k.cls(page);
        k.after("com.android.settings.SettingsActivity", "getInitialFragmentName", 1, new PixelKit.Call() { @Override public void run(Xp.Param p) {
            Intent i = (Intent) p.args[0];
            if (i != null && "android.settings.action.MANAGE_OVERLAY_PERMISSION".equals(i.getAction()) && i.getData() != null && "package".equals(i.getData().getScheme())) p.setResult(page);
        } });
    }

    static void accessibility(PixelKit.Kit k) {
        k.after("com.android.settings.SettingsActivity", "onCreate", 1, new PixelKit.Call() { @Override public void run(Xp.Param p) {
            Activity a = (Activity) p.thisObject; Intent i = a.getIntent(); if (i == null || p.args[0] != null || a.isFinishing() || !"android.settings.ACCESSIBILITY_SETTINGS".equals(i.getAction())) return;
            String from = (String) Xp.callMethod(a, "getLaunchedFromPackage"), one = service(a, from); if (one == null) return;
            Intent page = new Intent("android.settings.ACCESSIBILITY_DETAILS_SETTINGS").setPackage(a.getPackageName()).putExtra("android.intent.extra.COMPONENT_NAME", one);
            if (page.resolveActivity(a.getPackageManager()) == null) throw new IllegalStateException("ACCESSIBILITY_DETAILS_SETTINGS not found");
            a.startActivity(page); a.finish();
        } });
    }
    private static String service(Activity a, String from) {
        if (from == null || from.equals(a.getPackageName())) return null;
        String one = null;
        for (android.accessibilityservice.AccessibilityServiceInfo s : ((android.view.accessibility.AccessibilityManager) a.getSystemService(Context.ACCESSIBILITY_SERVICE)).getInstalledAccessibilityServiceList()) {
            android.content.pm.ServiceInfo v = s.getResolveInfo() == null ? null : s.getResolveInfo().serviceInfo; if (v == null || !from.equals(v.packageName)) continue;
            if (one != null) return null;
            one = v.packageName + "/" + v.name;
        }
        return one;
    }

    private static boolean sFooter;
    static void facts(PixelKit.Kit k) throws Throwable {
        final String spa = "com.android.settingslib.spaprivileged.template.app.AppInfoProvider"; k.field(spa, "packageInfo");
        k.open(spa, "FooterAppVersion"); k.before(spa, "FooterAppVersion", 4, new PixelKit.Call() { @Override public void run(Xp.Param p) { sFooter = true; } }); k.after(spa, "FooterAppVersion", 4, new PixelKit.Call() { @Override public void run(Xp.Param p) { sFooter = false; } });
        k.after(spa + "$Companion", "getVersionNameBidiWrapped", 1, new PixelKit.Call() { @Override public void run(Xp.Param p) { if (sFooter && p.getResult() != null) p.setResult(p.getResult() + "\n" + text(PixelKit.sContext, (PackageInfo) p.args[0])); } });
        k.field("com.android.settings.applications.appinfo.AppInfoPreferenceControllerBase", "mParent"); k.methods(k.cls("com.android.settings.applications.appinfo.AppInfoDashboardFragment"), "getPackageInfo", 0);
        k.after("com.android.settings.applications.appinfo.AppVersionPreferenceController", "getSummary", 0, new PixelKit.Call() { @Override public void run(Xp.Param p) throws Throwable {
            Object parent = Xp.getObjectField(p.thisObject, "mParent"); PackageInfo i = parent == null ? null : (PackageInfo) Xp.callMethod(parent, "getPackageInfo"); if (i == null || p.getResult() == null) return;
            p.setResult(p.getResult() + "\n" + text(PixelKit.sContext, i));
        } });
    }
    private static String text(Context c, PackageInfo i) {
        PackageManager m = c.getPackageManager(); ApplicationInfo a = i.applicationInfo; DateFormat when = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT); String from = null;
        try { from = m.getInstallerPackageName(i.packageName); if (from != null) from = String.valueOf(m.getApplicationLabel(m.getApplicationInfo(from, 0))); } catch (Throwable gone) { }
        return (android.provider.Settings.Global.getInt(c.getContentResolver(), "development_settings_enabled", 0) == 1 && sFooter ? "" : i.packageName + "\n") + I18n.t("Version code {0}").replace("{0}", String.valueOf(Xp.callMethod(i, "getLongVersionCode"))) + "\n" + I18n.t("Made for Android {0}, needs {1} or newer").replace("{0}", android(a.targetSdkVersion)).replace("{1}", android(a.minSdkVersion))
                + "\n" + I18n.t("Installed {0}").replace("{0}", when.format(new Date(i.firstInstallTime))) + "\n" + I18n.t("Updated {0}").replace("{0}", when.format(new Date(i.lastUpdateTime))) + (from == null ? "" : "\n" + I18n.t("Installed by {0}").replace("{0}", from));
    }
    private static String android(int sdk) { return sdk >= 33 ? String.valueOf(sdk - 20) : sdk >= 31 ? "12" : sdk >= 28 ? String.valueOf(sdk - 19) : sdk >= 26 ? "8" : sdk >= 24 ? "7" : sdk == 23 ? "6" : sdk >= 21 ? "5" : "4"; }
}
