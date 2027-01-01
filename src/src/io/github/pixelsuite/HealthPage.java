package io.github.pixelsuite;

import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;

final class HealthPage {
    private HealthPage() {}

    static final String TITLE = "Health check";
    static final int RED = 0xFFE5484D, GREEN = 0xFF30A46C, YELLOW = 0xFFF5A524, BLUE = 0xFF579FD0;
    static final int S_GREEN = 0, S_BLUE = 1, S_YELLOW = 2, S_RED = 3;

    private static final Map<String, String> NAME = new HashMap<String, String>();
    private static final HashSet<String> PREMIUM = new HashSet<String>();
    private static void n(String name, boolean premium, String... classes) { for (String c : classes) { NAME.put(c, name); if (premium) PREMIUM.add(c); } }
    static {
        n("Google feed", true, "GoogleFeedSwipe", "GoogleFeedReturn", "GoogleFeedFirstFrame", "GoogleFeedTap", "FeedBackGesture", "FeedBackdrop", "FeedPull");
        n("Hide ads in Google feed", true, "GoogleFeedAds", "ChromeFeedAds");
        n("Widgets feed", true, "WidgetPanel", "FeedPreview", "WidgetGrid", "WidgetStore");
        n("Pixel search", true, "PixelSearch", "SearchOverlay", "SearchIndex", "SearchAction", "SearchWidget");
        n("Call recording", true, "CallRecording");
        n("Patreon sign-in", false, "PatronAccess", "PatronKeep", "HomePlaces", "PatronUi");
        n("Join and sign in", false, "JoinBloom");
        n("Three YouTube videos in a row at half of the car's screen", false, "TubeWide");
        n("Watch eSIM", true, "WatchEsim");
        n("Ad blocker", true, "AdBlock", "ChromeShield", "ChromeCosmetic", "ChromeExtensions");
        n("Dark pages", true, "DarkPages", "ChromeDarkPages");
        n("VPN for Chrome", true, "ChromeVpn");
        n("Gboard", true, "GboardPlus", "GboardMain", "GboardAutoCorrect", "GboardToolbar");
        n("Search in Chrome", false, "ChromeTextSearch");
        n("Chrome", true, "ChromeLayout", "ChromeFolders", "ChromeDialBookmarks", "ChromeFeedSpinner", "ChromeSpeedDial", "ChromeScrollCapture", "ChromeFace");
        n("Super Dark-Mode", false, "SuperDark", "SuperDarkApps", "SuperDarkDialogs", "ChromeSuperDark", "ScrimTint");
        n("Frosted Glass", false, "ComposeFrost", "PromptStyle", "FrostedSurface");
        n("Frosted Gboard", false, "GboardFrost");
        n("Keyboard bar tweak", false, "KeyboardBarTweak");
        n("Always-on display", false, "AodPlus");
        n("Pixel Arcade", false, "ArcadeSwipes");
        n("Always show Clear all", false, "ClearAll");
        n("Hide Developer Options", false, "DevOptionsHide");
        n("Do Not Annoy", false, "DoNotAnnoy");
        n("Block WhatsApp calls", false, "DoNotAnnoyWhatsApp");
        n("Files (system)", false, "DocumentsSort", "FolderSpeed");
        n("Files by Google", false, "FilesSort");
        n("Double tap to sleep", false, "DoubleTapSleep");
        n("Tap or double tap to wake", false, "DoubleTapWake", "LockPinGuard");
        n("Play Store blocker", false, "StoreBlocker", "StoreLock", "Downgrade");
        n("App drawer folders", false, "DrawerFolders", "DrawerFolderDots", "DrawerSectionLabel", "DrawerScrollEdges");
        n("Folder options", false, "FolderRules", "OneAppFolders", "FolderSort");
        n("Flashlight and camera shortcuts", false, "Flashlight", "VolumeCamera");
        n("Hold power button when locked", false, "PowerHold");
        n("Force stop", false, "ForceStop");
        n("Share APK", false, "ShareApk", "BloomCard");
        n("Keep root through updates", false, "RootKeep", "RootKeepSystem", "RootPanel", "RootKeepProvider");
        n("System report", false, "SystemReport");
        n("Rename apps", false, "GoogleAliases");
        n("Pixel launcher", false, "LauncherFeatures", "ScatterEffect", "SearchDock", "HomeOptions", "HoldMenu");
        n("Clipboard on the lock screen", false, "LockClipboard");
        n("Open apps without unlocking", false, "LockOpen");
        n("Lock screen", false, "LockChipTap", "LockTapHistory");
        n("Miscellaneous", false, "AppBars", "MiscSystem", "RefreshRate90", "StatusBarFade", "StatusBarRegions", "SettingsActivity", "SliderLock", "ProfileHeader", "Backup", "HealthPage", "CtsWatch", "UnlockRippleGuard");
        n("Navigation buttons", false, "NavStrip", "NavButtons");
        n("Pixel Suite options", false, "PixelKit", "PixelKitList", "PixelScene", "PixelScenes", "OwnWall", "CarStudio");
        n("Status bar", false, "PixelBar", "PixelMore", "PixelExtra", "PixelIsland", "PixelReal");
        n("Quick settings", false, "PixelShade", "HeaderPicture", "QuickTiles", "OwnTiles", "ColorNames", "ColorSheet", "Always");
        n("Movements", false, "PixelMotion", "Front");
        n("Double-press power button", false, "PowerKeys");
        n("Hold three fingers to crop", false, "PixelCrop");
        n("Google feed", true, "SideFeed", "FeedHome", "FeedBar", "FeedLinks", "FeedAccount", "FeedCards", "LockAwake");
        n("Keep widgets up to date", false, "WidgetKeep");
        n("Order and resolution in your car", true, "AutoOrder");
        n("Keyboard in your car", true, "AutoKeys");
        n("Same app on your phone and in your car", true, "AutoBoth");
        n("Split screen in your car", true, "AutoSplit");
        n("Sound and picture in your car", true, "CarSound");
        n("Fast app list in your car", true, "AutoFast"); n("Steady picture in your car", true, "AutoCalm");
        n("Card next to the map in your car", true, "AutoCard");
        n("Video on the car's screen while you drive", true, "kit_auto_drive");
        n("Android Auto watch", true, "AutoGuard");
        n("Touch lock", false, "TouchLock");
        n("Bubbles", false, "PixelBubbles");
        n("Media volume steps", false, "PixelSteps");
        n("Readable notifications", false, "NoteText");
        n("Workspace", false, "PixelDesk", "DeskArea", "DeskBack", "DeskFly", "DeskGrip", "DeskPick", "DeskSets", "DeskStudio");
        n("Share, open and text menus", false, "PixelMenus");
        n("WhatsApp calls from dialer", false, "WhatsAppCallFix");
        n("WhatsApp call recording", false, "WaRecord");
        n("Recordings folder in Pixel dialer", false, "DialerLibrary");
        n("Two lines on the call button", false, "DialerLines", "DialerSaid");
        n("WhatsApp Calls in the gallery", false, "DialerGallery");
        n("Recordings play in Pixel dialer", false, "DialerPlay");
        n("Speaker button in Pixel dialer", false, "DialerSound");
        n("Call screen in Pixel dialer", false, "DialerScreen");
        n("Names in Pixel dialer's calls", false, "DialerNames");
        n("Gboard+ after a restart", true, "GboardFreshStart");
        n("Switch (,.) with (<>) on ?123", true, "GboardAngles");
        n("OTA blocker", false, "OtaBlocker");
        n("Autofill OTP", false, "OtpFill");
        n("Google Photos", false, "PhotosDarkPanel", "PhotosEditor", "PhotosShareColors", "PhotosToasts");
        n("Pixel camera", false, "PixelCamera", "PixelCamera113");
        n("Unlock on the 4th digit", false, "PinAuto");
        n("Lock apps and folders", false, "PrivacyBadges", "PrivacyFolders", "PrivacyGuard", "PrivacyLock");
        n("Lock apps in recents", false, "PrivacyRecents", "RecentsLock");
        n("Landscape recent apps", false, "RecentsLandscape");
        n("Screen recording sheet", false, "ScreenRecordTidy");
        n("Free screenshot crop", false, "ScreenshotEditor");
        n("Faster screenshots", false, "ScreenshotWarm");
        n("Settings", false, "SettingsScrollEdges", "SettingsSearchTone");
        n("Share menu", false, "ShareSheet");
        n("Show FPS", false, "ShowFps");
        n("Show toasts", false, "SystemToasts");
        n("Text editing", false, "TextMenuStyle");
        n("Three-finger screenshot", false, "ThreeFinger");
        n("Quick USB modes", false, "UsbQuick");
        n("USB on top", false, "UsbTop");
        n("Pixel Suite", false, "Defaults", "SystemRev", "Health", "?");

        n("Hold menu", false, "ComposeMenu", "MenuSection", "MenuFont", "MenuOrder", "MenuOrderList", "MenuCheck", "PopupAbove", "DrawerPopupLayout", "DrawerFolderMenu",
                "FolderOptions", "MenuWindow", "HeldIcon", "PausedShortcuts", "BadgeClear", "OptionsLook");
        n("Pixel launcher", false, "KeepSyncBadge", "LauncherHideSearch", "LauncherHideGlance", "LauncherHideMotion", "LauncherIcon", "LauncherIconPack", "LauncherLabelSizing",
                "LauncherSearchAliases", "LauncherData", "LauncherGlyph", "MultiDrag", "ShapeWatch", "FolderDrag", "FolderCloseClip", "FolderGridSizing", "FolderPush",
                "FolderReorder", "ThemeFolderRestore", "Balloon", "ThemedIconEdges", "SnackbarPlace", "FullBleedEdges", "IconEditor", "IconLabelScale", "IconPacks",
                "HomeFolderApps", "HomeLayout", "DropIndicator", "DropThud", "SearchEditor", "RestartPill");
        n("App drawer folders", false, "DrawerDrag", "DrawerHomeTarget", "DrawerFolderAlignment", "DrawerIconColors", "DrawerOrder", "DrawerPlace");
        n("Frosted Glass", false, "BackdropSurface", "GlassRim", "PillFrost", "HoleFrost", "AppFrost", "WindowFrost", "FrostedDialog", "SurfaceStyle", "AppSurfaces",
                "MenuGlass", "ThemeGlass", "LookCheck", "SoftScrollEdges");
        n("Super Dark-Mode", false, "SuperDarkPalette", "DarkChips");
        n("Free screenshot crop", false, "TextTool", "StudioToolbar", "StudioItems", "StudioNames", "StudioSupport", "StudioZoom", "CropKeep", "CropLook", "CropGrab",
                "CropHit", "CropRemember", "TopBarKeep", "PenOnTop", "Doodle", "DoodleOverlay", "InkZoom", "StrokeFence", "CaptionDeselect");
        n("Chrome", true, "ChromeGeo", "ChromeUrlBar", "ChromeTileIcons", "ChromeTabTransition", "ChromeTabGrid", "ChromeCutout", "ChromeBarIcons",
                "ChromeOwnBar", "ChromeIncognitoPlus", "ChromeSheetMotion", "ChromeSiteSettings", "TileAdd", "TileDrag");
        n("Gboard", true, "GboardClipAll", "GboardToasts", "GboardSelectMenu", "GboardBarEditor", "GboardResizer");
        n("Google Photos", false, "PhotosTabs", "PhotosSave", "PhotosNames");
        n("Rename apps", false, "GoogleAppCards", "AliasBridgeAccess", "AliasProvider");
        n("Files (system)", false, "MediaSortPolicy");
        n("Share menu", false, "ShareBar");
        n("Widgets feed", true, "WidgetLockGuard");
    }

    static String nameOf(String cls) {
        String n = NAME.get(cls);
        if (n != null) return n;
        if (cls == null) return "Pixel Suite";
        if (cls.startsWith(PixelKit.HEALTH)) return PixelKit.healthTitle(cls);
        String[][] byStart = {
                {"ChromeTextSearch", "Search in Chrome"}, {"Chrome", "Chrome"}, {"Gboard", "Gboard"}, {"Photos", "Google Photos"}, {"Drawer", "App drawer folders"},
                {"Menu", "Hold menu"}, {"Popup", "Hold menu"}, {"Launcher", "Pixel launcher"}, {"Folder", "Folder options"}, {"Home", "Pixel launcher"}, {"Icon", "Pixel launcher"},
                {"SuperDark", "Super Dark-Mode"}, {"Frost", "Frosted Glass"}, {"Glass", "Frosted Glass"}, {"Backdrop", "Frosted Glass"}, {"Privacy", "Lock apps and folders"},
                {"Recents", "Lock apps in recents"}, {"Widget", "Widgets feed"}, {"Feed", "Widgets feed"}, {"GoogleFeed", "Google feed"}, {"Studio", "Free screenshot crop"},
                {"Crop", "Free screenshot crop"}, {"Screenshot", "Free screenshot crop"}, {"Share", "Share menu"}, {"Lock", "Lock screen"}, {"StatusBar", "Miscellaneous"},
                {"Nav", "Navigation buttons"}, {"DoNotAnnoy", "Do Not Annoy"}, {"CallRecording", "Call recording"}, {"Vpn", "VPN for Chrome"}, {"AdBlock", "Ad blocker"},
                {"Cosmetic", "Ad blocker"}, {"Store", "Play Store blocker"}, {"Usb", "Quick USB modes"}, {"Arcade", "Pixel Arcade"}, {"Files", "Files (system)"},
                {"PixelSearch", "Pixel search"}, {"Esim", "Watch eSIM"}, {"Aod", "Always-on display"}};
        for (String[] r : byStart) if (cls.startsWith(r[0])) return r[1];
        return "Pixel Suite";
    }
    private static final HashSet<String> PREMIUM_NAMES = new HashSet<String>(java.util.Arrays.asList("Chrome", "Gboard", "Widgets feed", "Pixel search", "Call recording",
            "Watch eSIM", "Ad blocker", "VPN for Chrome", "Dark pages", "Hide ads in Google feed"));
    static boolean premium(String cls) { return PREMIUM.contains(cls) || (!NAME.containsKey(cls) && PREMIUM_NAMES.contains(nameOf(cls))); }

    static final class Miss { String process, cls, target, kit; boolean fresh; }
    static final class Issue { String process, kind, text; int count; long last; boolean old; }
    static final class Crash { String process, pkg, version, thread, text; long time; boolean old; }
    static final class Feature { boolean locked;
        String name; boolean premium; int placed; int state;
        TreeSet<String> parts = new TreeSet<String>(), processes = new TreeSet<String>(), scopes = new TreeSet<String>();
        ArrayList<Miss> misses = new ArrayList<Miss>(); ArrayList<Issue> issues = new ArrayList<Issue>(); ArrayList<Crash> crashes = new ArrayList<Crash>();
        HashMap<String, int[]> perProcess = new HashMap<String, int[]>();
    }
    static final class Model {
        LinkedHashMap<String, Feature> features = new LinkedHashMap<String, Feature>();
        TreeMap<String, String> apps = new TreeMap<String, String>();
        long mark; boolean marked;

        long installed;
    }

    private static Feature feature(Model m, String cls) {
        String name = nameOf(cls);
        Feature f = m.features.get(name);
        if (f == null) { f = new Feature(); f.name = name; m.features.put(name, f); }
        f.parts.add(cls);
        if (premium(cls)) f.premium = true;
        return f;
    }

    private static final String LEARNED = "pixelsuite_learned"; private static volatile HashSet<String> sMissing;
    static java.util.Set<String> missing(Context c) {
        HashSet<String> s = sMissing; if (s != null) return s; s = new HashSet<String>(c.getSharedPreferences(LEARNED, Context.MODE_PRIVATE).getStringSet("missing", new HashSet<String>())); return sMissing = s;
    }
    static void learn(Context c) {
        try { HashSet<String> s = new HashSet<String>(); for (Feature f : read(c).features.values()) if (f.state == S_YELLOW) s.addAll(f.parts); if (s.equals(missing(c))) return; sMissing = s; c.getSharedPreferences(LEARNED, Context.MODE_PRIVATE).edit().putStringSet("missing", s).commit(); }
        catch (Throwable t) { Health.caught(t); }
    }
    static Model read(Context c) {
        Model m = new Model();
        try { m.installed = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).lastUpdateTime; } catch (Throwable t) { m.installed = 0; }
        Map<String, String> all = HealthReceiver.all(c);
        String mk = all.get("mark");
        try { m.mark = mk == null ? 0 : Long.parseLong(mk); } catch (Throwable t) { m.mark = 0; }
        m.marked = mk != null;
        SimpleDateFormat when = new SimpleDateFormat("d MMM HH:mm", Locale.US);
        for (Map.Entry<String, String> e : all.entrySet()) {
            if (!e.getKey().startsWith("p:")) continue;
            String process = e.getKey().substring(2);
            String[] lines = e.getValue().split("\n");
            String[] h = lines[0].split("\\|", -1);
            if (h.length < 5) continue;

            if (h.length == 5 && h[3].matches("\\d{12,}")) continue;
            String pkg = h[0];
            long t = 0; try { t = Long.parseLong(h[4]); } catch (Throwable ignored) { }
            m.apps.put(process, pkg + " " + h[2] + " (" + h[1] + ") · Android " + h[3] + " · " + when.format(new Date(t)));
            String base = all.get("b:" + process);
            HashSet<String> good = new HashSet<String>();
            if (base != null) for (String b : base.split("\n")) good.add(b);
            for (int i = 1; i < lines.length; i++) {
                String[] p = lines[i].split("\t", -1);
                if (p.length < 3) continue;
                Feature f = feature(m, p[1]);
                f.processes.add(process); f.scopes.add(pkg);
                int[] pp = f.perProcess.get(process); if (pp == null) f.perProcess.put(process, pp = new int[2]);
                if ("O".equals(p[0])) { try { int n = Integer.parseInt(p[2]); f.placed += n; pp[0] += n; } catch (Throwable ignored) { } }
                else if ("M".equals(p[0])) {
                    Miss x = new Miss(); x.process = process; x.cls = p[1]; x.target = p[2]; x.kit = p.length > 3 ? p[3] : "";
                    x.fresh = base != null && !good.contains(p[1] + "\t" + p[2]);
                    f.misses.add(x); pp[1]++;
                } else if ("E".equals(p[0]) && p.length >= 5) {
                    Issue x = new Issue(); x.process = process;
                    try { x.count = Integer.parseInt(p[2]); x.last = Long.parseLong(p[3]); } catch (Throwable ignored) { }
                    String text = p[4].replace('\u001f', '\n');
                    int colon = text.indexOf(": "); x.kind = colon > 0 ? text.substring(0, colon) : "error"; x.text = colon > 0 ? text.substring(colon + 2) : text;
                    x.old = x.last < m.mark;
                    f.issues.add(x);
                }
            }
        }

        for (Map.Entry<String, String> e : all.entrySet()) {
            if (!e.getKey().startsWith("k:")) continue;
            String process = e.getKey().substring(2);
            for (String l : e.getValue().split("\n")) {
                String[] p = l.split("\t", 6);
                if (p.length < 6) continue;
                Feature f = feature(m, p[0]);
                String text = p[5].replace('\u001f', '\n'); text = text.startsWith("check: ") ? text.substring(7) : text;
                Issue same = null;
                for (Issue x : f.issues) if ("check".equals(x.kind) && process.equals(x.process) && x.text.startsWith(p[1] + ": ")) same = x;
                int total = 0; long last = 0; try { total = Integer.parseInt(p[2]); last = Long.parseLong(p[3]); } catch (Throwable ignored) { }
                if (same != null) { same.count = Math.max(same.count, total); same.last = Math.max(same.last, last); continue; }
                Issue x = new Issue(); x.process = process; x.kind = "check"; x.text = text; x.count = total; x.last = last; x.old = last < m.mark;
                f.issues.add(x); f.processes.add(process);
            }
        }
        for (Map.Entry<String, String> e : all.entrySet()) {
            if (!e.getKey().startsWith("c:")) continue;
            String[] lines = e.getValue().split("\n", 2);
            String[] h = lines[0].split("\\|", -1);
            if (h.length < 4) continue;
            Crash x = new Crash();
            x.time = HealthReceiver.time(e.getKey());
            x.process = e.getKey().substring(e.getKey().indexOf(':', 2) + 1);
            x.pkg = h[0]; x.version = h[1]; x.thread = h[3];
            x.text = lines.length > 1 ? lines[1].replace('\u001f', '\n') : "";
            x.old = x.time < m.mark;
            Feature f = feature(m, h[2]);
            f.processes.add(x.process); f.scopes.add(x.pkg);
            f.crashes.add(x);
        }
        boolean noPatreon = false; try { noPatreon = PatronAccess.initialized() && !PatronAccess.unlocked(); } catch (Throwable ignored) { }
        for (Feature f : m.features.values()) {

            long fm = 0; try { String v = all.get("fmark:" + f.name); fm = v == null ? 0 : Long.parseLong(v); } catch (Throwable ignored) { }
            long since = Math.max(Math.max(m.mark, fm), m.installed);
            for (Crash x : f.crashes) x.old = x.time < since;
            for (Issue x : f.issues) x.old = x.last < since;
            boolean red = false, yellow = false;
            for (Crash x : f.crashes) if (!x.old) red = true;
            for (Issue x : f.issues) if (!x.old && !"handled".equals(x.kind)) red = true;
            for (Miss x : f.misses) if (x.fresh) red = true;
            if (fm == 0) for (int[] pp : f.perProcess.values()) if (pp[0] == 0 && pp[1] > 0) yellow = true;
            f.state = red ? S_RED : yellow ? S_YELLOW : f.premium ? S_BLUE : S_GREEN;

            boolean esim = "Watch eSIM".equals(f.name), no = noPatreon;
            if (esim) { try { no = PatronAccess.initialized() && !EsimPurchase.unlocked(c); } catch (Throwable ignored) { no = false; } }
            if (f.premium && no) { f.locked = true; f.state = S_BLUE; }
        }
        return m;
    }

    static int color(int state) { return state == S_RED ? RED : state == S_YELLOW ? YELLOW : state == S_BLUE ? BLUE : GREEN; }
    static String word(int state) { return state == S_RED ? "Not working" : state == S_YELLOW ? "Incompatible" : state == S_BLUE ? "Premium" : "Working"; }

    static final String[] GROUPS = {"Errors", "Normal features", "Membership features", "Incompatible"};

    static int group(Feature f) { return f.state == S_RED ? 0 : f.state == S_YELLOW ? 3 : f.premium ? 2 : 1; }
    private static int rank(int s) { return s; }

    static ArrayList<Feature> sorted(Model m) {
        ArrayList<Feature> l = new ArrayList<Feature>(m.features.values());
        Collections.sort(l, new Comparator<Feature>() { @Override public int compare(Feature a, Feature b) {
            int ra = group(a), rb = group(b);
            if (ra != rb) return ra - rb;
            return I18n.cs(a.name).toString().compareToIgnoreCase(I18n.cs(b.name).toString());
        } });
        return l;
    }

    static int state(Context c) {
        Model m = read(c);
        if (m.features.isEmpty()) return 0;
        for (Feature f : m.features.values()) if (f.state == S_RED) return 2;
        return 1;
    }
    static String summary(Context c) { int s = state(c); return s == 2 ? "Something stopped working" : s == 1 ? "Everything works" : "No checks yet"; }
    static boolean alert(Context c) { return state(c) == 2; }

    static void markGood(Context c) {
        Map<String, String> all = HealthReceiver.all(c);
        SharedPreferences.Editor e = HealthReceiver.prefs(c).edit();
        for (Map.Entry<String, String> x : all.entrySet()) {
            if (!x.getKey().startsWith("p:")) continue;
            StringBuilder b = new StringBuilder();
            String[] lines = x.getValue().split("\n");
            for (int i = 1; i < lines.length; i++) {
                String[] p = lines[i].split("\t", -1);
                if (p.length >= 3 && "M".equals(p[0])) b.append(b.length() > 0 ? "\n" : "").append(p[1]).append('\t').append(p[2]);
            }
            e.putString("b:" + x.getKey().substring(2), b.toString());
        }
        e.putString("mark", String.valueOf(System.currentTimeMillis()));
        e.commit();
    }

    static void markFeature(Context c, Feature f) {
        Map<String, String> all = HealthReceiver.all(c);
        SharedPreferences.Editor e = HealthReceiver.prefs(c).edit();
        HashMap<String, StringBuilder> base = new HashMap<String, StringBuilder>();
        for (Miss x : f.misses) {
            StringBuilder b = base.get(x.process);
            if (b == null) {
                String had = all.get("b:" + x.process);
                b = new StringBuilder(had == null ? "" : had);
                if (had == null) {
                    String rep = all.get("p:" + x.process);
                    if (rep != null) for (String l : rep.split("\n")) { String[] p = l.split("\t", -1); if (p.length >= 3 && "M".equals(p[0])) b.append(b.length() > 0 ? "\n" : "").append(p[1]).append('\t').append(p[2]); }
                }
                base.put(x.process, b);
            }
            b.append(b.length() > 0 ? "\n" : "").append(x.cls).append('\t').append(x.target);
        }
        for (Map.Entry<String, StringBuilder> x : base.entrySet()) e.putString("b:" + x.getKey(), x.getValue().toString());
        e.putString("fmark:" + f.name, String.valueOf(System.currentTimeMillis()));
        e.commit();
    }

    private static int barAccent = 0xFF4C8DF6, barInk = 0xFF808080;
    static void fill(final Activity a, final LinearLayout outer, final int accent, final int ink) {
        barAccent = accent; barInk = ink;

        LinearLayout box = (LinearLayout) outer.findViewWithTag("ps-health");
        if (box == null) { box = new LinearLayout(a); box.setOrientation(LinearLayout.VERTICAL); box.setTag("ps-health"); outer.addView(box, new LinearLayout.LayoutParams(-1, -2)); }
        final LinearLayout page = box;
        page.removeAllViews();
        final Model m = read(a);
        int[] count = new int[4]; int lockedCount = 0;
        for (Feature f : m.features.values()) { if (f.locked) lockedCount++; else count[f.state]++; }

        final LinearLayout safe = card(a);
        safe.setVisibility(View.GONE);
        TextView smt = line(a, t("LSPosed is in safe mode"), 16, RED, true); smt.setGravity(Gravity.CENTER); safe.addView(smt, new LinearLayout.LayoutParams(-1, -2));
        TextView sd = line(a, t("Every feature is off until the phone restarts. Share the report so the cause can be found."), 14, ink, false); sd.setAlpha(0.8f); sd.setGravity(Gravity.CENTER); sd.setPadding(0, dp(a, 6), 0, 0); safe.addView(sd, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams sl0 = new LinearLayout.LayoutParams(-1, -2); sl0.bottomMargin = dp(a, 12);
        page.addView(safe, sl0);
        new Thread(new Runnable() { @Override public void run() {
            final boolean on = safeMode();
            if (on) a.runOnUiThread(new Runnable() { @Override public void run() { safe.setVisibility(View.VISIBLE); } });
        } }, "pixelsuite-safemode").start();

        LinearLayout top = card(a);
        top.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView intro = line(a, t("Every feature checks itself. Share the report so problems can be fixed."), 14, ink, false);
        intro.setAlpha(0.8f); intro.setGravity(Gravity.CENTER); top.addView(intro, new LinearLayout.LayoutParams(-1, -2));
        TextView only = line(a, t("The report holds only logs related to fixes, nothing else. No personal data or information is collected."), 13, ink, false);
        only.setAlpha(0.65f); only.setGravity(Gravity.CENTER); only.setPadding(0, dp(a, 6), 0, 0); top.addView(only, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout chips = new LinearLayout(a); chips.setOrientation(LinearLayout.VERTICAL); chips.setGravity(Gravity.CENTER_HORIZONTAL); chips.setPadding(0, dp(a, 12), 0, 0);
        int[] order = {S_RED, S_YELLOW, S_GREEN, S_BLUE};
        for (int s : order) if (count[s] > 0) chips.addView(dotLine(a, color(s), count[s] + "  " + t(word(s)), ink, true));
        if (lockedCount > 0) chips.addView(dotLine(a, BLUE, lockedCount + "  " + t("Locked"), ink, true));
        if (m.features.isEmpty()) chips.addView(line(a, t("Nothing reported yet. Open the apps Pixel Suite works in, then come back."), 14, ink, false));
        top.addView(chips);
        top.addView(apkSwitch(a, accent, ink));

        TextView share = button(a, t("Share report"), accent, true);
        share.setPadding(dp(a, 28), dp(a, 12), dp(a, 28), dp(a, 12));
        share.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { share(a); } });
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-2, -2); sl.topMargin = dp(a, 14); sl.gravity = Gravity.CENTER_HORIZONTAL;
        top.addView(share, sl);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(a, 12);
        page.addView(top, lp);
        unsafe(a, page, ink);

        int section = -1;
        for (final Feature f : sorted(m)) {
            int sec = group(f);
            if (sec != section) {
                section = sec;
                TextView h = line(a, t(GROUPS[sec]), 14, sec == 0 ? RED : sec == 3 ? YELLOW : sec == 2 ? BLUE : accent, true);
                h.setPadding(dp(a, 8), dp(a, 14), dp(a, 8), dp(a, 8));
                page.addView(h);
            }
            final LinearLayout c = card(a);
            LinearLayout head = new LinearLayout(a); head.setGravity(Gravity.CENTER_VERTICAL);
            View dot = new View(a); GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(color(f.state)); dot.setBackground(g);
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(dp(a, 12), dp(a, 12)); dl.rightMargin = dp(a, 12);
            head.addView(dot, dl);
            LinearLayout titles = new LinearLayout(a); titles.setOrientation(LinearLayout.VERTICAL);
            titles.addView(line(a, I18n.cs(f.name).toString(), 16, f.premium ? BLUE : ink, true));
            TextView st = line(a, f.locked ? t("Watch eSIM".equals(f.name) ? "Locked" : "Unlock with a membership") : t(word(f.state)) + "  ·  " + join(f.scopes), 12, color(f.state), false);
            titles.addView(st);
            head.addView(titles, new LinearLayout.LayoutParams(0, -2, 1f));
            c.addView(head);
            if (f.state == S_RED || f.state == S_YELLOW) markable(a, outer, c, head, dot, st, f, accent, ink);
            final LinearLayout more = new LinearLayout(a); more.setOrientation(LinearLayout.VERTICAL); more.setVisibility(View.GONE); more.setPadding(0, dp(a, 10), 0, 0);
            details(a, more, f, ink);
            c.addView(more);
            if (f.locked) { c.setAlpha(0.6f); c.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { try { if ("Watch eSIM".equals(f.name)) EsimPurchase.open(a); else PatronPaper.open(a, 0, null); } catch (Throwable ignored) { } } }); }
            else c.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { more.setVisibility(more.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE); } });
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, -2); cl.bottomMargin = dp(a, 8);
            page.addView(c, cl);
        }
        if (!m.apps.isEmpty()) {
            LinearLayout c = card(a);
            c.addView(line(a, t("Apps"), 14, accent, true));
            for (Map.Entry<String, String> e : m.apps.entrySet()) { TextView x = line(a, e.getKey() + "\n" + e.getValue(), 12, ink, false); x.setAlpha(0.75f); x.setPadding(0, dp(a, 6), 0, 0); c.addView(x); }
            page.addView(c, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private static void markable(final Activity a, final LinearLayout outer, final LinearLayout card, LinearLayout head, final View dot, final TextView status, final Feature f, final int accent, final int ink) {
        final int warn = color(f.state);
        final TextView bang = line(a, "!", 16, 0xFFFFFFFF, true);
        bang.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable(); bg.setShape(GradientDrawable.OVAL); bg.setColor(warn); bang.setBackground(bg);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(dp(a, 30), dp(a, 30)); bl.leftMargin = dp(a, 10);
        head.addView(bang, bl);

        final android.widget.FrameLayout holder = new android.widget.FrameLayout(a);
        final LinearLayout panel = new LinearLayout(a); panel.setOrientation(LinearLayout.VERTICAL); panel.setGravity(Gravity.CENTER_HORIZONTAL);
        panel.setPadding(0, dp(a, 12), 0, dp(a, 2));
        holder.addView(panel, new android.widget.FrameLayout.LayoutParams(-1, -2));
        holder.setVisibility(View.GONE);
        card.addView(holder, 1, new LinearLayout.LayoutParams(-1, -2));
        panel.setTag(holder);
        bang.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            if (holder.getVisibility() == View.VISIBLE && !Boolean.TRUE.equals(holder.getTag())) { fold(panel); return; }
            showMark(a, outer, panel, bang, dot, status, f, accent, ink);
        } });
    }

    private static void showMark(final Activity a, final LinearLayout outer, final LinearLayout panel, final View bang, final View dot, final TextView status, final Feature f, final int accent, final int ink) {
        panel.removeAllViews();
        TextView mark = button(a, t("Mark as normal"), GREEN, false);
        mark.setPadding(dp(a, 22), dp(a, 10), dp(a, 22), dp(a, 10));
        panel.addView(mark, new LinearLayout.LayoutParams(-2, -2));
        reveal(panel, true);
        mark.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
            panel.removeAllViews();
            TextView q = line(a, t("Did you test it?"), 15, ink, true); q.setGravity(Gravity.CENTER);
            panel.addView(q, new LinearLayout.LayoutParams(-2, -2));
            LinearLayout row = new LinearLayout(a); row.setGravity(Gravity.CENTER);
            TextView yes = button(a, t("Yes"), GREEN, true), no = button(a, t("No"), ink, false);
            yes.setPadding(dp(a, 26), dp(a, 9), dp(a, 26), dp(a, 9)); no.setPadding(dp(a, 26), dp(a, 9), dp(a, 26), dp(a, 9));

            LinearLayout.LayoutParams yl = new LinearLayout.LayoutParams(-2, -2); yl.setMarginEnd(dp(a, 10));
            LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(-2, -2);
            row.addView(yes, yl); row.addView(no, nl);
            LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-2, -2); rl.topMargin = dp(a, 10); rl.bottomMargin = dp(a, 2);
            panel.addView(row, rl);
            reveal(panel, true);
            no.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { fold(panel); } });
            yes.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) {
                markFeature(a, f);
                final int from = color(f.state);
                android.animation.ValueAnimator turn = android.animation.ValueAnimator.ofArgb(from, f.premium ? BLUE : GREEN);
                turn.setDuration(motion(a) ? 420 : 0);
                turn.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(android.animation.ValueAnimator an) {
                    int col = (Integer) an.getAnimatedValue();
                    ((GradientDrawable) dot.getBackground()).setColor(col); status.setTextColor(col);
                } });
                turn.start();
                status.setText(t(f.premium ? "Premium" : "Working"));
                bang.animate().alpha(0f).scaleX(0.4f).scaleY(0.4f).setDuration(motion(a) ? 220 : 0).start();
                fold(panel);
                outer.postDelayed(new Runnable() { @Override public void run() {
                    int top = 0; try { android.widget.ScrollView sv = scroller(outer); top = sv == null ? 0 : sv.getScrollY(); } catch (Throwable ignored) { }
                    final int keep = top;
                    fill(a, outer, accent, ink);
                    try { final android.widget.ScrollView sv = scroller(outer); if (sv != null) sv.post(new Runnable() { @Override public void run() { sv.scrollTo(0, keep); } }); } catch (Throwable ignored) { }
                } }, motion(a) ? 700 : 0);
            } });
        } });
    }

    private static android.widget.ScrollView scroller(View v) { for (android.view.ViewParent p = v.getParent(); p != null; p = p.getParent()) if (p instanceof android.widget.ScrollView) return (android.widget.ScrollView) p; return null; }
    private static boolean motion(Context a) { try { return AppMotion.enabled(a); } catch (Throwable t) { return true; } }
    private static void fold(final LinearLayout panel) { reveal(panel, false); }

    private static void reveal(final LinearLayout panel, final boolean in) {
        final android.widget.FrameLayout holder = (android.widget.FrameLayout) panel.getTag();
        Object running = holder.getTag(0x7f5c0002);
        if (running instanceof android.animation.Animator) ((android.animation.Animator) running).cancel();
        final View parent = (View) holder.getParent();
        int w = parent == null ? 0 : parent.getWidth() - parent.getPaddingLeft() - parent.getPaddingRight();
        panel.measure(View.MeasureSpec.makeMeasureSpec(Math.max(0, w), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        final int full = panel.getMeasuredHeight();
        final int from = holder.getVisibility() == View.VISIBLE ? holder.getHeight() : 0, to = in ? full : 0;
        final android.widget.FrameLayout.LayoutParams pl = (android.widget.FrameLayout.LayoutParams) panel.getLayoutParams();
        final android.view.ViewGroup.LayoutParams hl = holder.getLayoutParams();
        holder.setTag(in ? null : Boolean.TRUE);
        if (!motion(panel.getContext()) || w <= 0) {
            if (in) { hl.height = -2; holder.setLayoutParams(hl); holder.setVisibility(View.VISIBLE); } else holder.setVisibility(View.GONE);
            return;
        }
        pl.height = full; panel.setLayoutParams(pl);
        hl.height = from; holder.setLayoutParams(hl);
        holder.setVisibility(View.VISIBLE);
        final android.animation.ValueAnimator g = android.animation.ValueAnimator.ofInt(from, to);
        g.setDuration(in ? 300 : 220);
        g.setInterpolator(in ? new android.view.animation.DecelerateInterpolator(2.2f) : new android.view.animation.AccelerateDecelerateInterpolator());
        g.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener() { @Override public void onAnimationUpdate(android.animation.ValueAnimator v) {
            int cur = (Integer) v.getAnimatedValue();
            hl.height = cur; holder.setLayoutParams(hl);
            float f = full <= 0 ? 1f : Math.max(0f, Math.min(1f, cur / (float) full));
            panel.setPivotX(panel.getWidth() / 2f); panel.setPivotY(full / 2f);
            panel.setScaleY(Math.max(0.001f, f)); panel.setScaleX(0.9f + 0.1f * f);
            panel.setTranslationY((cur - full) / 2f);
            panel.setAlpha((float) Math.pow(f, 1.5));
        } });
        g.addListener(new android.animation.AnimatorListenerAdapter() {
            boolean cancelled;
            @Override public void onAnimationCancel(android.animation.Animator x) { cancelled = true; }
            @Override public void onAnimationEnd(android.animation.Animator x) {
                holder.setTag(0x7f5c0002, null);
                if (cancelled) return;
                panel.setScaleX(1f); panel.setScaleY(1f); panel.setTranslationY(0f); panel.setAlpha(1f);
                pl.height = -2; panel.setLayoutParams(pl);
                if (in) { hl.height = -2; holder.setLayoutParams(hl); }
                else { holder.setVisibility(View.GONE); holder.setTag(null); }
            }
        });
        holder.setTag(0x7f5c0002, g);
        g.start();
    }

    private static void details(Context a, LinearLayout box, Feature f, int ink) {
        small(a, box, t("Runs in") + ": " + join(f.processes), ink);
        small(a, box, t("Scope") + ": " + join(f.scopes), ink);
        small(a, box, t("Hooks placed") + ": " + f.placed + "  ·  " + join(f.parts), ink);
        for (Crash x : f.crashes) block(a, box, (x.old ? "" : "● ") + t("Crash") + " · " + x.process + " · " + stamp(x.time), x.text, x.old ? ink : RED);
        for (Issue x : f.issues) {
            boolean handled = "handled".equals(x.kind), check = "check".equals(x.kind);
            block(a, box, (x.old || handled ? "" : "● ") + t(check ? "Check failed" : handled ? "Handled error" : "Issue") + " ×" + x.count + (check || handled ? "" : " · " + x.kind) + " · " + x.process, x.text, x.old || handled ? ink : RED);
        }
        int shown = 0;
        for (Miss x : f.misses) {
            if (!x.fresh && shown >= 6) continue;
            block(a, box, (x.fresh ? "● " + t("New since it last worked") + " · " : t("Not found") + " · ") + x.process, x.target, x.fresh ? RED : ink);
            shown++;
        }
        if (f.misses.size() > shown) small(a, box, t("Not found") + ": +" + (f.misses.size() - shown), ink);
    }

    private static void small(Context a, LinearLayout box, String s, int ink) { TextView x = line(a, s, 12, ink, false); x.setAlpha(0.75f); x.setPadding(0, dp(a, 4), 0, 0); x.setTextIsSelectable(true); box.addView(x); }
    private static void block(Context a, LinearLayout box, String head, String body, int color) {
        TextView h = line(a, head, 12, color, true); h.setPadding(0, dp(a, 10), 0, 0); box.addView(h);
        TextView b = line(a, body.length() > 1200 ? body.substring(0, 1200) + "…" : body, 11, color, false); b.setTypeface(Typeface.MONOSPACE); b.setAlpha(0.85f); b.setTextIsSelectable(true); box.addView(b);
    }

    static boolean safeMode() {
        java.util.List<String> o = Root.run("dumpsys notification 2>/dev/null | grep -c 'NotificationRecord.*channel=lsposed_safe_mode'");
        try { return o != null && !o.isEmpty() && Integer.parseInt(o.get(o.size() - 1).trim()) > 0; } catch (Throwable t) { return false; }
    }

    static String report(Context c) {
        Model m = read(c);
        StringBuilder b = new StringBuilder();
        String version = "?";
        try { version = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName; } catch (Throwable ignored) { }
        SimpleDateFormat when = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US);
        b.append("Pixel Suite health check\n");
        b.append("Pixel Suite ").append(version).append(" · ").append(Build.MANUFACTURER).append(' ').append(Build.MODEL).append(" · Android ").append(Build.VERSION.RELEASE).append(" (SDK ").append(Build.VERSION.SDK_INT).append(") ").append(Build.ID).append(" · ").append(Build.FINGERPRINT).append('\n');
        if (Root.run("true") != null) b.append(safeMode() ? "LSPOSED IS IN SAFE MODE: every module is off until the next reboot\n" : "LSPosed: not in safe mode\n");
        b.append("Made ").append(when.format(new Date())).append(m.marked ? " · last marked as working " + when.format(new Date(m.mark)) : " · never marked as working").append(m.installed > 0 ? " · this build installed " + when.format(new Date(m.installed)) : "").append("\n\n");
        int[] count = new int[4]; for (Feature f : m.features.values()) if (!f.locked) count[f.state]++;
        b.append("Not working ").append(count[S_RED]).append(" · Incompatible ").append(count[S_YELLOW]).append(" · Working ").append(count[S_GREEN]).append(" · Premium working ").append(count[S_BLUE]).append("\n\n");
        for (String[] u : unsafeApps(c)) b.append("UNSAFE VERSION ").append(u[0]).append(' ').append(u[2]).append(", tested with ").append(u[3]).append('\n');
        int section = -1;
        for (Feature f : sorted(m)) {
            if (group(f) != section) { section = group(f); b.append("######## ").append(GROUPS[section].toUpperCase(Locale.US)).append(" ########\n\n"); }
            b.append("== ").append(f.name).append(" [").append(f.locked ? "LOCKED: NOT UNLOCKED ON THIS PHONE" : word(f.state).toUpperCase(Locale.US)).append("]").append(f.premium ? " (premium)" : "").append(" ==\n");
            b.append("classes: ").append(join(f.parts)).append("\nruns in: ").append(join(f.processes)).append("\nscope: ").append(join(f.scopes)).append("\nhooks placed: ").append(f.placed);
            for (Map.Entry<String, int[]> e : f.perProcess.entrySet()) b.append(" | ").append(e.getKey()).append(' ').append(e.getValue()[0]).append(" placed, ").append(e.getValue()[1]).append(" not found");
            b.append('\n');
            for (Crash x : f.crashes) b.append(x.old ? "crash (before the last mark or update) " : "CRASH ").append(when.format(new Date(x.time))).append(" in ").append(x.process).append(" (").append(x.pkg).append(' ').append(x.version).append(", thread ").append(x.thread).append(")\n").append(x.text).append('\n');
            for (Issue x : f.issues) b.append("handled".equals(x.kind) ? "handled error (the feature carried on) " : x.old ? "issue (before the last mark or update) " : "check".equals(x.kind) ? "CHECK FAILED " : "ISSUE ").append(x.kind).append(" x").append(x.count).append(" in ").append(x.process).append(", last ").append(when.format(new Date(x.last))).append('\n').append(x.text).append('\n');
            for (Miss x : f.misses) b.append(x.fresh ? "NEW NOT FOUND " : "not found ").append(x.process).append(": ").append(x.target).append(x.kit.length() > 0 ? "\n  there now: " + x.kit : "").append('\n');
            b.append('\n');
        }

        b.append("######## APPS ########\n\n");
        for (Map.Entry<String, String> e : m.apps.entrySet()) b.append(e.getKey()).append(": ").append(e.getValue()).append('\n');
        b.append(innerLog(c));
        return b.toString();
    }

    static String innerLog(Context c) {
        StringBuilder b = new StringBuilder("\n######## PIXEL SUITE INNER LOG ########\n");
        SimpleDateFormat when = new SimpleDateFormat("MM-dd HH:mm:ss.SSS", Locale.US);
        boolean any = false;
        for (Map.Entry<String, String> e : HealthReceiver.all(c).entrySet()) {
            if (!e.getKey().startsWith("t:")) continue;
            any = true;
            b.append("\n== ").append(e.getKey().substring(2)).append(" ==\n");
            for (String l : e.getValue().split("\n")) {
                String[] p = l.split("\t", 3);
                if (p.length < 3) continue;
                long t; try { t = Long.parseLong(p[0]); } catch (Throwable x) { continue; }
                b.append(when.format(new Date(t))).append("  ").append(p[1]).append("  ").append(Health.cleanLine(p[2].replace('\u001f', ' '))).append('\n');
            }
        }
        if (!any) b.append("(nothing yet)\n");
        return b.toString();
    }

    private static final String SHARE_APK = "share_apk";
    private static boolean everShared(Context c) { for (String k : HealthReceiver.all(c).keySet()) if (k.startsWith("apk:")) return true; return false; }

    static boolean apkLocked(Context c) { return !everShared(c) || !apksNeeded(c).isEmpty(); }
    static boolean apkOn(Context c) { return apkLocked(c) || HealthReceiver.prefs(c).getBoolean(SHARE_APK, true); }

    private static View apkSwitch(final Activity a, int accent, int ink) {
        final LinearLayout box = new LinearLayout(a); box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(Rtl.on() ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
        LinearLayout row = new LinearLayout(a); row.setOrientation(LinearLayout.HORIZONTAL); row.setGravity(Gravity.CENTER_VERTICAL);
        final TextView name = line(a, t("Share the app APK when needed"), 14, ink, true);
        name.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        row.addView(name, new LinearLayout.LayoutParams(0, -2, 1f));
        final android.widget.Switch sw = new android.widget.Switch(a);
        if (a instanceof SettingsActivity) ((SettingsActivity) a).styleSwitch(sw);
        sw.setContentDescription(t("Share the app APK when needed"));
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(-2, -2); sl.setMarginStart(dp(a, 12));
        row.addView(sw, sl);
        box.addView(row, new LinearLayout.LayoutParams(-1, -2));
        final TextView why = line(a, t("Needed with your first report, so it stays on."), 12, ink, false);
        why.setAlpha(0.6f); why.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START); why.setPadding(0, dp(a, 2), 0, 0);
        box.addView(why, new LinearLayout.LayoutParams(-1, -2));
        final boolean[] setting = {false};

        final Runnable show = new Runnable() { @Override public void run() {
            try {
                boolean locked = apkLocked(a);
                setting[0] = true;
                sw.setChecked(locked || HealthReceiver.prefs(a).getBoolean(SHARE_APK, true));
                setting[0] = false;
                sw.setEnabled(!locked); sw.setAlpha(locked ? 0.45f : 1f); name.setAlpha(locked ? 0.6f : 1f);
                why.setVisibility(locked ? View.VISIBLE : View.GONE);
            } catch (Throwable error) { setting[0] = false; Health.caught(error); }
        } };
        show.run(); sw.jumpDrawablesToCurrentState();
        sw.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() { @Override public void onCheckedChanged(android.widget.CompoundButton b, boolean on) {
            if (setting[0]) return;
            HealthReceiver.prefs(a).edit().putBoolean(SHARE_APK, on).apply();
            Health.trace("HealthPage", "share: the app APK switch was turned " + (on ? "on" : "off"));
        } });

        final android.view.ViewTreeObserver.OnWindowFocusChangeListener back = new android.view.ViewTreeObserver.OnWindowFocusChangeListener() { @Override public void onWindowFocusChanged(boolean has) { if (has) show.run(); } };
        box.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override public void onViewAttachedToWindow(View v) { v.getViewTreeObserver().addOnWindowFocusChangeListener(back); }
            @Override public void onViewDetachedFromWindow(View v) { v.getViewTreeObserver().removeOnWindowFocusChangeListener(back); }
        });
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, -2); bl.topMargin = dp(a, 14);
        box.setLayoutParams(bl);
        return box;
    }

    static void share(final Activity a) {

        final LinkedHashMap<String, String> fresh = apksNeeded(a), need = apkOn(a) ? apks(a, false) : fresh;
        Health.trace("HealthPage", "share: the app APK switch is " + (apkLocked(a) ? "locked on" : apkOn(a) ? "on" : "off") + ", " + need.size() + " app file(s) go with the report (" + fresh.size() + " not shared before in this version)");
        if (need.isEmpty()) { collect(a, need); return; }
        final boolean sys = need.containsKey("android"), onlySys = sys && need.size() == 1;
        StringBuilder msg = new StringBuilder(t(onlySys ? "Some features aren't working with this Android version. The report needs Android's system file so they can be fixed:" : "Some features aren't working with these apps. The report needs a copy of them so they can be fixed:")).append("\n");
        for (Map.Entry<String, String> e : need.entrySet()) msg.append("\n• ").append(label(a, e.getKey())).append("  ").append(e.getValue());

        if (onlySys) msg.append("\n\n").append(t("No personal data or information is extracted. Only Android's own system file (services.jar) is shared, nothing else with it. It helps find any incompatibility and fix it."));
        else {
            msg.append("\n\n").append(t("No personal data or information is extracted. Only the app's base APK is shared, nothing else with it. It helps find any incompatibility and fix it."));
            if (sys) msg.append("\n\n").append(t("For Android system features, Android's own system file (services.jar) is shared instead."));
        }
        msg.append("\n\n").append(t("If you choose No, nothing is shared."));
        android.app.AlertDialog d = new android.app.AlertDialog.Builder(a).setTitle(t(onlySys ? "Share the Android system file" : "Share the app APK")).setMessage(msg.toString())
                .setNegativeButton(t("No"), null)
                .setPositiveButton(t("Yes"), new android.content.DialogInterface.OnClickListener() { @Override public void onClick(android.content.DialogInterface x, int w) { collect(a, need); } }).create();
        if (a instanceof SettingsActivity) ((SettingsActivity) a).showSettingsDialog(d); else d.show();

        try {
            if (Rtl.on() && d.getWindow() != null) {
                rtl(d.getWindow().getDecorView());
                TextView m = (TextView) d.findViewById(android.R.id.message);
                if (m != null) { m.setTextDirection(View.TEXT_DIRECTION_RTL); m.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START); m.setGravity(Gravity.START); }
            }
        } catch (Throwable ignored) { }
    }

    private static void rtl(View v) {
        v.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        if (v instanceof android.view.ViewGroup) { android.view.ViewGroup g = (android.view.ViewGroup) v; for (int i = 0; i < g.getChildCount(); i++) rtl(g.getChildAt(i)); }
    }

    private static volatile TextView stepView; private static volatile Activity stepHost; private static volatile ReportBar stepBar;

    private static void step(final String text, final float from, final float to) {
        final TextView v = stepView; final Activity a = stepHost; final ReportBar bar = stepBar; if (v == null || a == null) return;
        a.runOnUiThread(new Runnable() { @Override public void run() { try { v.setText(text); if (bar != null) bar.to(from, to); } catch (Throwable error) { Health.caught(error); } } });
    }

    static final class ReportBar extends View implements android.view.Choreographer.FrameCallback {
        private final android.graphics.Paint track = new android.graphics.Paint(1), fillPaint = new android.graphics.Paint(1), glow = new android.graphics.Paint(1);
        private final android.graphics.RectF box = new android.graphics.RectF();
        private final android.graphics.Path clip = new android.graphics.Path();
        private final int accent; private final boolean rtl;
        private float shown, floor, ceiling = 0.05f, grow; private long last, born; private boolean running;
        TextView percent;
        ReportBar(Context c, int accent, int ink, boolean rtl) {
            super(c); this.accent = accent; this.rtl = rtl;
            track.setColor((ink & 0x00FFFFFF) | 0x26000000); fillPaint.setColor(accent);
        }
        void to(float from, float to) { floor = Math.max(floor, from); ceiling = Math.max(floor, to); start(); }
        boolean full() { return shown >= 0.995f; }
        private void start() { if (!running && isAttachedToWindow()) { running = true; last = 0; android.view.Choreographer.getInstance().postFrameCallback(this); } }
        @Override protected void onAttachedToWindow() { super.onAttachedToWindow(); born = android.os.SystemClock.uptimeMillis(); start(); }
        @Override protected void onDetachedFromWindow() { super.onDetachedFromWindow(); running = false; android.view.Choreographer.getInstance().removeFrameCallback(this); }
        @Override public void doFrame(long now) {
            if (!running) return;
            float dt = last == 0 ? 0.016f : Math.min(0.05f, (now - last) / 1e9f); last = now;

            if (shown < floor) shown += Math.max(0.0015f, (floor - shown) * Math.min(1f, dt * 9f));
            else shown += (ceiling - shown) * Math.min(1f, dt * 0.35f);
            if (shown > 1f) shown = 1f;
            grow = Math.min(1f, grow + dt * 4f);
            if (percent != null) { String p = Math.round(shown * 100) + "%"; if (!p.contentEquals(percent.getText())) percent.setText(p); }
            invalidate();
            android.view.Choreographer.getInstance().postFrameCallback(this);
        }
        @Override protected void onDraw(android.graphics.Canvas c) {
            float w = getWidth(), h = getHeight(), r = h / 2f;
            float e = 1f - (1f - grow) * (1f - grow);
            float inset = w * (1f - e) / 2f;
            box.set(inset, 0, w - inset, h);
            c.drawRoundRect(box, r, r, track);
            float len = Math.max(h, (w - 2 * inset) * shown);
            if (rtl) box.set(w - inset - len, 0, w - inset, h); else box.set(inset, 0, inset + len, h);
            c.drawRoundRect(box, r, r, fillPaint);

            float t = ((android.os.SystemClock.uptimeMillis() - born) % 1500L) / 1500f; if (rtl) t = 1f - t;
            float band = w / 3f, x = box.left - band + (box.width() + band) * t;
            glow.setShader(new android.graphics.LinearGradient(x, 0, x + band, 0, new int[]{0x00FFFFFF, 0x59FFFFFF, 0x00FFFFFF}, null, android.graphics.Shader.TileMode.CLAMP));
            clip.reset(); clip.addRoundRect(box, r, r, android.graphics.Path.Direction.CW);
            int save = c.save(); c.clipPath(clip); c.drawRect(box, glow); c.restoreToCount(save);
        }
    }

    private static void collect(final Activity a, final LinkedHashMap<String, String> need) {
        android.app.AlertDialog shown = null; ReportBar made = null;
        try {
            float d = a.getResources().getDisplayMetrics().density;
            boolean rtl = Rtl.on();
            LinearLayout box = new LinearLayout(a); box.setOrientation(LinearLayout.VERTICAL);

            box.setLayoutDirection(rtl ? View.LAYOUT_DIRECTION_RTL : View.LAYOUT_DIRECTION_LTR);
            box.setPadding(Math.round(24 * d), Math.round(10 * d), Math.round(24 * d), Math.round(22 * d));
            LinearLayout line = new LinearLayout(a); line.setOrientation(LinearLayout.HORIZONTAL); line.setGravity(Gravity.BOTTOM);
            TextView text = new TextView(a); text.setTextSize(15); text.setText(t("Reading the health check…")); text.setMinLines(2); text.setGravity(Gravity.BOTTOM | Gravity.START);
            text.setTextDirection(rtl ? View.TEXT_DIRECTION_RTL : View.TEXT_DIRECTION_LTR); text.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            line.addView(text, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView percent = new TextView(a); percent.setTextSize(13); percent.setText("0%"); percent.setAlpha(0.7f); percent.setTextDirection(View.TEXT_DIRECTION_LTR);
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-2, -2); pp.setMarginStart(Math.round(12 * d));
            line.addView(percent, pp);
            box.addView(line, new LinearLayout.LayoutParams(-1, -2));
            made = new ReportBar(a, barAccent, barInk, rtl); made.percent = percent;
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, Math.round(8 * d)); bp.topMargin = Math.round(12 * d);
            box.addView(made, bp);
            shown = new android.app.AlertDialog.Builder(a).setTitle(t("Preparing report")).setView(box).create();
            if (a instanceof SettingsActivity) ((SettingsActivity) a).showSettingsDialog(shown); else shown.show();
            shown.setCancelable(false); shown.setCanceledOnTouchOutside(false);
            percent.setTextColor(text.getCurrentTextColor());

            if (rtl && shown.getWindow() != null) {
                rtl(shown.getWindow().getDecorView());
                int id = a.getResources().getIdentifier("alertTitle", "id", "android");
                View title = id == 0 ? null : shown.getWindow().getDecorView().findViewById(id);
                if (title instanceof TextView) { TextView tv = (TextView) title; tv.setTextDirection(View.TEXT_DIRECTION_RTL); tv.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START); tv.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
                    android.view.ViewGroup.LayoutParams tl = tv.getLayoutParams(); if (tl != null && tl.width != -1) { tl.width = -1; tv.setLayoutParams(tl); } }
            }
            stepView = text; stepHost = a; stepBar = made;
        } catch (Throwable error) { Health.caught(error); }
        final android.app.AlertDialog panel = shown; final ReportBar bar = made;
        new Thread(new Runnable() { @Override public void run() {
            final File f = build(a, need);
            step(t("Opening share…"), 1f, 1f);

            for (int i = 0; i < 30 && bar != null && !bar.full(); i++) try { Thread.sleep(20); } catch (InterruptedException stop) { break; }
            a.runOnUiThread(new Runnable() { @Override public void run() {
                stepView = null; stepHost = null; stepBar = null;
                send(a, f, need);

                new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() { @Override public void run() {
                    try { if (panel != null && panel.isShowing()) panel.dismiss(); } catch (Throwable error) { Health.caught(error); }
                } }, 1200);
            } });
        } }, "pixelsuite-report").start();
    }

    private static String label(Context c, String pkg) {
        if ("android".equals(pkg)) return t("Android (system)");
        try { return c.getPackageManager().getApplicationLabel(c.getPackageManager().getApplicationInfo(pkg, 0)) + " (" + pkg + ")"; } catch (Throwable t) { return pkg; }
    }

    static LinkedHashMap<String, String> apksNeeded(Context c) { return apks(c, true); }

    static LinkedHashMap<String, String> apks(Context c, boolean onlyNew) {
        LinkedHashMap<String, String> out = new LinkedHashMap<String, String>();
        try {
            Model m = read(c);
            Map<String, String> all = HealthReceiver.all(c);
            HashMap<String, String> pkgOf = new HashMap<String, String>(), verOf = new HashMap<String, String>();
            for (Map.Entry<String, String> e : all.entrySet()) {
                if (!e.getKey().startsWith("p:")) continue;
                String[] h = e.getValue().split("\n", 2)[0].split("\\|", -1);
                if (h.length < 4) continue;
                pkgOf.put(e.getKey().substring(2), h[0]);
                verOf.put(h[0], "android".equals(h[0]) ? h[3] : h[2] + " (" + h[1] + ")");
            }
            java.util.TreeSet<String> pkgs = new java.util.TreeSet<String>();
            for (Feature f : m.features.values()) {
                if (f.state != S_RED && f.state != S_YELLOW) continue;
                for (Crash x : f.crashes) if (!x.old) pkgs.add(x.pkg);
                for (Issue x : f.issues) if (!x.old && !"handled".equals(x.kind) && pkgOf.get(x.process) != null) pkgs.add(pkgOf.get(x.process));
                for (Miss x : f.misses) if (x.fresh && pkgOf.get(x.process) != null) pkgs.add(pkgOf.get(x.process));
                for (Map.Entry<String, int[]> pp : f.perProcess.entrySet()) if (pp.getValue()[0] == 0 && pp.getValue()[1] > 0 && pkgOf.get(pp.getKey()) != null) pkgs.add(pkgOf.get(pp.getKey()));
            }
            for (String p : pkgs) {
                if (p == null || p.equals(c.getPackageName()) || !p.matches("[A-Za-z0-9._]+")) continue;
                String v = verOf.get(p); if (v == null) v = "?";
                if (onlyNew && v.equals(all.get("apk:" + p))) continue;
                out.put(p, v);
            }
        } catch (Throwable ignored) { }
        return out;
    }

    public static final class ShareDone extends android.content.BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            try {
                java.util.ArrayList<String> done = i.getStringArrayListExtra("apks");
                if (done == null) return;
                SharedPreferences.Editor e = HealthReceiver.prefs(c).edit();
                for (String d : done) { int k = d.indexOf('\t'); if (k > 0 && d.substring(0, k).matches("[A-Za-z0-9._]+")) e.putString("apk:" + d.substring(0, k), d.substring(k + 1)); }
                e.apply();
            } catch (Throwable ignored) { }
        }
    }

    private static void apks(java.util.zip.ZipOutputStream z, LinkedHashMap<String, String> need, StringBuilder note) {
        for (Map.Entry<String, String> e : need.entrySet()) {
            String pkg = e.getKey();
            try { Activity host = stepHost; step("android".equals(pkg) ? t("Extracting the Android system file…") : t("Extracting APK…") + "\n" + (host == null ? pkg : String.valueOf(host.getPackageManager().getApplicationLabel(host.getPackageManager().getApplicationInfo(pkg, 0)))), 0.86f, 0.96f); } catch (Throwable error) { step(t("Extracting APK…") + "\n" + pkg, 0.86f, 0.96f); }
            java.util.ArrayList<String> files = new java.util.ArrayList<String>();
            if ("android".equals(pkg)) files.add("/system/framework/services.jar");
            else {
                java.util.List<String> o = Root.run("pm path " + pkg + " 2>/dev/null");
                if (o != null) for (String l : o) if (l.startsWith("package:") && !l.contains("'")) { String p = l.substring(8).trim(); String n = p.substring(p.lastIndexOf('/') + 1); if (n.endsWith(".apk") && !n.startsWith("split_")) files.add(p); }
            }
            long total = 0;
            for (String p : files) {
                Process pr = null;
                try {
                    z.setLevel(0);
                    z.putNextEntry(new java.util.zip.ZipEntry("apks/" + pkg + "/" + p.substring(p.lastIndexOf('/') + 1)));
                    pr = Runtime.getRuntime().exec(new String[]{"su", "-c", "cat '" + p + "'"});
                    java.io.InputStream in = pr.getInputStream(); byte[] buf = new byte[1 << 16];
                    for (int n; (n = in.read(buf)) > 0; ) { z.write(buf, 0, n); total += n; }
                    z.closeEntry();
                } catch (Throwable t) { try { z.closeEntry(); } catch (Throwable ignored) { } }
                finally { if (pr != null) pr.destroy(); try { z.setLevel(java.util.zip.Deflater.DEFAULT_COMPRESSION); } catch (Throwable ignored) { } }
            }
            note.append(pkg).append("  ").append(e.getValue()).append("  ").append(files.size()).append(" file(s), ").append(total / 1024).append(" KB").append(total == 0 ? "  (COULDN'T READ)" : "").append('\n');
            if (total == 0) e.setValue(null);
        }
    }

    static File build(Activity a, LinkedHashMap<String, String> need) {
        File dir = new File(a.getCacheDir(), "reports"); dir.mkdirs();
        File[] old = dir.listFiles(); if (old != null) for (File x : old) x.delete();
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        File f = new File(dir, "pixel-suite-health-" + stamp + ".zip");
        java.util.zip.ZipOutputStream z = null;
        try {
            z = new java.util.zip.ZipOutputStream(new FileOutputStream(f));
            step(t("Reading the health check…"), 0.02f, 0.12f);
            String sys = system();
            put(z, "report.txt", report(a) + sys);
            if (Root.run("true") != null) {
                step(t("Collecting the system log…"), 0.12f, 0.5f);
                streamNewest(z, "logs/logcat-all.txt", "logcat -b all -d -v threadtime 2>/dev/null", 16L << 20);
                step(t("Collecting LSPosed logs…"), 0.5f, 0.66f);
                java.util.List<String> lsp = Root.run("ls -t /data/adb/lspd/log/ 2>/dev/null");
                if (lsp != null) { int n = 0; for (String name : lsp) { if (name.length() == 0 || name.contains("/") || name.contains("'") || n++ >= 8) continue; stream(z, "logs/lsposed/" + name, "cat '/data/adb/lspd/log/" + name + "'", 6L << 20); } }
                step(t("Collecting crash logs…"), 0.66f, 0.76f);
                stream(z, "logs/crashes.txt", "for t in system_server_crash system_server_native_crash system_server_watchdog system_server_anr system_app_crash system_app_native_crash system_app_anr data_app_crash data_app_native_crash data_app_anr SYSTEM_TOMBSTONE; do echo \"######## $t\"; dumpsys dropbox --print $t 2>/dev/null | tail -c 600000; done", 6L << 20);
                stream(z, "logs/tombstones.txt", "ls -lt /data/tombstones 2>/dev/null; for x in $(ls -t /data/tombstones 2>/dev/null | grep -v '\\.pb$' | head -3); do echo \"######## $x\"; head -c 400000 /data/tombstones/$x; done", 2L << 20);
                stream(z, "logs/anr.txt", "ls -lt /data/anr 2>/dev/null; for x in $(ls -t /data/anr 2>/dev/null | head -2); do echo \"######## $x\"; head -c 600000 /data/anr/$x; done", 2L << 20);
                stream(z, "logs/kernel.txt", "dmesg 2>/dev/null | tail -n 4000", 1L << 20);
                step(t("Collecting system info…"), 0.76f, 0.82f);
                stream(z, "logs/system-info.txt", "echo '## LSPosed safe mode (notification count)'; dumpsys notification --noredact 2>/dev/null | grep -c 'NotificationRecord.*channel=lsposed_safe_mode'; "
                        + "echo '## properties'; getprop 2>/dev/null | grep -E 'ro\\.build\\.|ro\\.product\\.(model|device|name)|ro\\.system\\.build|ro\\.vendor\\.build|lsposed|lspd|zygisk|ksu|magisk|ro\\.boot\\.slot_suffix|persist\\.sys\\.(locale|timezone)|debug\\.pixelsuite'; "
                        + "echo '## root modules'; for d in /data/adb/modules/*; do [ -f \"$d/module.prop\" ] && { cat \"$d/module.prop\"; [ -f \"$d/disable\" ] && echo disabled; echo; }; done; "
                        + "echo '## LSPosed config'; ls -la /data/adb/lspd /data/adb/lspd/config 2>/dev/null; "
                        + "echo '## uptime'; uptime", 1L << 20);
            }
            step(t("Collecting Pixel Suite's log…"), 0.82f, 0.86f);
            put(z, "logs/pixel-suite-inner.txt", innerLog(a));
            StringBuilder note = new StringBuilder("Apps included because a feature isn't working or is incompatible in them (always when this version wasn't shared from this phone before; again each time while \"Share the app APK when needed\" is on):\n");
            if (need != null && !need.isEmpty() && Root.run("true") != null) apks(z, need, note); else note.append(need == null || need.isEmpty() ? "(none needed)\n" : "(no root: couldn't include)\n");
            StringBuilder had = new StringBuilder("\nShared earlier from this phone:\n");
            for (Map.Entry<String, String> e : HealthReceiver.all(a).entrySet()) if (e.getKey().startsWith("apk:")) had.append(e.getKey().substring(4)).append("  ").append(e.getValue()).append('\n');
            put(z, "apks/README.txt", note.toString() + had);
            step(t("Packing the report…"), 0.96f, 0.99f);
        } catch (Throwable t) {
            try { if (z != null) put(z, "error.txt", String.valueOf(t)); } catch (Throwable ignored) { }
        } finally { try { if (z != null) z.close(); } catch (Throwable ignored) { } }
        return f;
    }

    private static void put(java.util.zip.ZipOutputStream z, String name, String text) throws java.io.IOException {
        z.putNextEntry(new java.util.zip.ZipEntry(name)); z.write(text.getBytes("UTF-8")); z.closeEntry();
    }

    private static void streamNewest(java.util.zip.ZipOutputStream z, String name, String cmd, long max) {
        Process p = null;
        try {
            z.putNextEntry(new java.util.zip.ZipEntry(name));
            p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream(), "UTF-8"), 1 << 16);

            java.util.ArrayDeque<String> keep = new java.util.ArrayDeque<String>();
            long n = 0, dropped = 0;
            for (String l; (l = r.readLine()) != null; ) {
                keep.addLast(l); n += l.length() + 1;
                while (n > max && !keep.isEmpty()) { n -= keep.removeFirst().length() + 1; dropped++; }
            }
            if (dropped > 0) z.write(("… (" + dropped + " older lines cut here, too long: this is the newest part)\n").getBytes("UTF-8"));
            byte[] nl = {'\n'};
            for (String l : keep) { z.write(Health.cleanLine(l).getBytes("UTF-8")); z.write(nl); }
            z.closeEntry();
        } catch (Throwable t) {
            try { z.write(("(couldn't read: " + t + ")\n").getBytes("UTF-8")); z.closeEntry(); } catch (Throwable ignored) { }
        } finally { if (p != null) p.destroy(); }
    }

    private static void stream(java.util.zip.ZipOutputStream z, String name, String cmd, long max) {
        Process p = null;
        try {
            z.putNextEntry(new java.util.zip.ZipEntry(name));
            p = Runtime.getRuntime().exec(new String[]{"su", "-c", cmd});
            java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(p.getInputStream(), "UTF-8"), 1 << 16);
            long n = 0; byte[] nl = {'\n'};
            for (String l; (l = r.readLine()) != null; ) {
                byte[] b = Health.cleanLine(l).getBytes("UTF-8");
                if (n + b.length + 1 > max) { z.write("… (cut here, too long)\n".getBytes("UTF-8")); break; }
                z.write(b); z.write(nl); n += b.length + 1;
            }
            z.closeEntry();
        } catch (Throwable t) {
            try { z.write(("(couldn't read: " + t + ")\n").getBytes("UTF-8")); z.closeEntry(); } catch (Throwable ignored) { }
        } finally { if (p != null) p.destroy(); }
    }

    static String system() {
        StringBuilder b = new StringBuilder();
        if (Root.run("true") == null) { b.append("\n######## SYSTEM LOGS ########\nRoot access isn't granted to Pixel Suite, so LSPosed's logs and the system logs aren't included.\n"); return b.toString(); }
        String[][] parts = {
            {"LSPosed", "for d in /data/adb/modules/*lsposed* /data/adb/modules/*LSPosed* /data/adb/modules/zygisk_lsposed; do [ -f \"$d/module.prop\" ] && grep -E '^(id|name|version|versionCode)=' \"$d/module.prop\"; done 2>/dev/null; true", "4000"},
            {"Root modules (id, version, disabled)", "for d in /data/adb/modules/*; do [ -f \"$d/module.prop\" ] || continue; i=$(grep -m1 '^id=' \"$d/module.prop\" | cut -d= -f2); v=$(grep -m1 '^version=' \"$d/module.prop\" | cut -d= -f2); s=''; [ -f \"$d/disable\" ] && s=' (disabled)'; echo \"$i $v$s\"; done 2>/dev/null; true", "8000"},
            {"Root manager", "for p in /data/adb/ksud /data/adb/magisk /data/adb/ap; do [ -e $p ] && echo $p; done; (ksud -V || magisk -c) 2>/dev/null; true", "2000"},
            {"LSPosed module log (newest, last part)", "f=$(ls -t /data/adb/lspd/log/modules* 2>/dev/null | head -1); [ -n \"$f\" ] && echo \"[$f]\" && tail -c 250000 \"$f\"; true", "250000"},
            {"LSPosed verbose log (newest, last part)", "f=$(ls -t /data/adb/lspd/log/verbose* 2>/dev/null | head -1); [ -n \"$f\" ] && echo \"[$f]\" && tail -c 200000 \"$f\"; true", "200000"},
            {"System crash log", "logcat -b crash -d 2>/dev/null | tail -n 400; true", "150000"},
            {"Pixel Suite and LSPosed log lines", "logcat -d -v threadtime -s PixelSuite:V PixelSuite-health:V LSPosed-Bridge:V LSPosed:V 2>/dev/null | tail -n 4000; true", "250000"},
        };
        b.append("\n######## SYSTEM LOGS ########\n");
        for (String[] p : parts) {
            b.append("\n== ").append(p[0]).append(" ==\n");
            java.util.List<String> out = Root.run(p[1]);
            if (out == null) { b.append("(couldn't read)\n"); continue; }
            int max = Integer.parseInt(p[2]), n = 0;
            for (String l : out) { String c = Health.cleanLine(l); n += c.length() + 1; if (n > max) { b.append("…\n"); break; } b.append(c).append('\n'); }
        }
        return b.toString();
    }

    private static void send(Activity a, File f, LinkedHashMap<String, String> need) {
        try {
            android.net.Uri u = ReportProvider.uri(f);
            Intent i = new Intent(Intent.ACTION_SEND).setType("application/zip").putExtra(Intent.EXTRA_STREAM, u)
                    .putExtra(Intent.EXTRA_SUBJECT, t("Pixel Suite health check")).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            i.setClipData(ClipData.newRawUri(f.getName(), u));
            android.content.IntentSender picked = null;
            try {
                java.util.ArrayList<String> done = new java.util.ArrayList<String>();
                if (need != null) for (Map.Entry<String, String> e : need.entrySet()) if (e.getValue() != null) done.add(e.getKey() + "\t" + e.getValue());
                if (!done.isEmpty()) picked = android.app.PendingIntent.getBroadcast(a, (int) (System.currentTimeMillis() & 0xfffffff),
                        new Intent(a, ShareDone.class).putStringArrayListExtra("apks", done), 0x08000000   | 0x02000000  ).getIntentSender();
            } catch (Throwable ignored) { }
            Intent chooser = picked != null ? Intent.createChooser(i, t("Share report"), picked) : Intent.createChooser(i, t("Share report"));
            a.startActivity(chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
        } catch (Throwable t) { android.widget.Toast.makeText(a, String.valueOf(t), android.widget.Toast.LENGTH_LONG).show(); }
    }

    private static String t(String en) { return I18n.cs(en).toString(); }
    private static String join(java.util.Collection<String> s) { StringBuilder b = new StringBuilder(); for (String x : s) b.append(b.length() > 0 ? ", " : "").append(x); return b.toString(); }
    private static String stamp(long t) { return new SimpleDateFormat("d MMM HH:mm", Locale.getDefault()).format(new Date(t)); }

    private static ArrayList<String[]> unsafeApps(Context c) {
        ArrayList<String[]> out = new ArrayList<String[]>(); android.content.pm.PackageManager pm = c.getPackageManager();
        for (String[] s : SafeApps.LIST) try { android.content.pm.PackageInfo i = pm.getPackageInfo(s[0], 0); long code = ((Number) android.content.pm.PackageInfo.class.getMethod("getLongVersionCode").invoke(i)).longValue(); if (SafeApps.instead(s[0], i.versionName, code) != null) out.add(new String[]{s[0], String.valueOf(i.applicationInfo.loadLabel(pm)), i.versionName, s[1]}); } catch (Throwable gone) { }
        return out;
    }
    private static void unsafe(final Activity a, LinearLayout page, int ink) {
        ArrayList<String[]> all = unsafeApps(a); if (all.isEmpty()) return; LinearLayout c = card(a); boolean dark = FrostedSurface.dark(a); int red = dark ? 0xFFFF8A80 : 0xFFC62828, green = dark ? 0xFF81C995 : 0xFF1E8E3E;
        c.addView(line(a, t("Unsafe versions"), 16, red, true)); TextView why = line(a, t("Some features may not work with these versions. Tap the green one to get the version that was tested."), 13, ink, false); why.setAlpha(0.8f); why.setPadding(0, dp(a, 4), 0, dp(a, 4)); c.addView(why);
        for (final String[] s : all) {
            TextView n = line(a, s[1], 14, ink, true); n.setPadding(0, dp(a, 10), 0, 0); c.addView(n); c.addView(line(a, s[2] + " (" + t("Unsafe") + ")", 13, red, false));
            android.text.SpannableString g = new android.text.SpannableString(SafeApps.plain(s[3]) + " (" + t("Safe") + ")"); g.setSpan(new android.text.style.UnderlineSpan(), 0, SafeApps.plain(s[3]).length(), 0); TextView go = line(a, "", 14, green, true); go.setText(g); go.setPadding(0, dp(a, 6), 0, dp(a, 6));
            go.setOnClickListener(v -> { try { a.startActivity(new Intent(Intent.ACTION_VIEW, SafeApps.link(s[0], s[3])).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); } catch (Throwable ignored) { } }); c.addView(go, new LinearLayout.LayoutParams(-2, -2));
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.bottomMargin = dp(a, 12); page.addView(c, lp);
    }
    private static LinearLayout card(Context a) {
        LinearLayout c = new LinearLayout(a); c.setOrientation(LinearLayout.VERTICAL);
        c.setPadding(dp(a, 18), dp(a, 16), dp(a, 18), dp(a, 16)); c.setBackground(AppSurfaces.card(a, 20));
        return c;
    }
    private static LinearLayout dotLine(Context a, int color, String s, int ink, boolean medium) {
        LinearLayout l = new LinearLayout(a); l.setGravity(Gravity.CENTER_VERTICAL); l.setPadding(0, dp(a, 3), 0, dp(a, 3));
        View dot = new View(a); GradientDrawable g = new GradientDrawable(); g.setShape(GradientDrawable.OVAL); g.setColor(color); dot.setBackground(g);
        LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(dp(a, 10), dp(a, 10)); dl.rightMargin = dp(a, 10);
        l.addView(dot, dl); l.addView(line(a, s, 14, ink, medium));
        return l;
    }
    private static TextView button(Context a, String s, int accent, boolean filled) {

        TextView b = line(a, s, 14, filled ? onFill(accent) : accent, true);
        b.setGravity(Gravity.CENTER); b.setPadding(dp(a, 12), dp(a, 12), dp(a, 12), dp(a, 12));
        GradientDrawable g = new GradientDrawable(); g.setCornerRadius(dp(a, 22));
        if (filled) g.setColor(accent); else g.setStroke(dp(a, 1), accent);
        b.setBackground(g);
        return b;
    }
    private static double luminance(int color) {
        double[] v = {((color >> 16) & 255) / 255.0, ((color >> 8) & 255) / 255.0, (color & 255) / 255.0};
        for (int i = 0; i < 3; i++) v[i] = v[i] <= 0.03928 ? v[i] / 12.92 : Math.pow((v[i] + 0.055) / 1.055, 2.4);
        return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2];
    }

    static int onFill(int fill) {
        double l = luminance(fill);
        return (1.05) / (l + 0.05) >= (l + 0.05) / (luminance(0xFF16181D) + 0.05) ? 0xFFFFFFFF : 0xFF16181D;
    }
    private static TextView line(Context c, String s, float sp, int color, boolean medium) {
        TextView t = new TextView(c);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        if (medium) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }
    private static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }
}
