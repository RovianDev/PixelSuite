package io.github.pixelsuite;

import io.github.libxposed.api.XposedModule;

public class Module extends XposedModule {
    private static final String SETTINGS = "com.android.settings";
    private static final String SYSTEMUI = "com.android.systemui";
    private static final String LAUNCHER = "com.google.android.apps.nexuslauncher";
    private static final String FILES = "com.google.android.apps.nbu.files";
    private static final String GMS = "com.google.android.gms";

    public Module() {
        super();
    }

    @Override
    public void onModuleLoaded(ModuleLoadedParam param) {
        Xp.attach(this);
    }

    @Override
    public void onSystemServerStarting(SystemServerStartingParam param) {
        ClassLoader cl = param.getClassLoader();
        Safe.run(() -> Defaults.installSystem(cl));
        Safe.run(() -> LockClipboard.installSystem(cl));
        Safe.run(() -> Flashlight.installSystem(cl));
        Safe.run(() -> VolumeCamera.installSystem(cl));
        Safe.run(() -> ThreeFinger.installSystem(cl));
        Safe.run(() -> DoubleTapSleep.installSystem(cl));
        Safe.run(() -> DoubleTapWake.installSystem(cl));
        Safe.run(() -> PrivacyLock.installSystem(cl));
        Safe.run(() -> ForceStop.installSystem(cl));
        Safe.run(() -> SuperDark.installSystem(cl));
        Safe.run(() -> ScreenshotWarm.installSystem(cl));
        Safe.run(() -> MiscSystem.installSystem(cl));
        Safe.run(() -> OtaBlocker.installSystem(cl));
        Safe.run(() -> RootKeepSystem.installSystem(cl));
        Safe.run(() -> ShowFps.installSystem(cl));
        Safe.run(() -> CallRecording.installSystem(cl));
        Safe.run(() -> NavStrip.installSystem(cl));
        Safe.run(() -> AodPlus.installSystem(cl));
        Safe.run(() -> PowerHold.installSystem(cl));
        Safe.run(() -> PinAuto.installSystem(cl));
        Safe.run(() -> Downgrade.installSystem(cl));
        Safe.run(() -> StoreLock.installSystem(cl));
        Safe.run(() -> ChromeTextSearch.installSystem(cl));
        Safe.run(() -> TextMenuStyle.install());
        Safe.run(() -> UsbTop.installSystem(cl));
        Safe.run(() -> FolderSpeed.installSystem(cl));
        Safe.run(() -> OtpFill.installSystem(cl));
        Safe.run(() -> LockOpen.install(cl));
        Safe.run(() -> SideFeed.installSystem(cl));
        Safe.run(() -> RootPanel.installSystem(cl));
        Safe.run(() -> ArcadeSwipes.installSystem(cl));
        Safe.run(() -> PixelKit.installSystem(cl));
        Safe.run(() -> SystemRev.installSystem(cl));
    }

    @Override
    public void onPackageReady(PackageReadyParam param) {
        if (!param.isFirstPackage()) return;

        android.util.Log.w("PixelSuite", "Module: " + BuildStamp.NAME + " loaded in " + param.getPackageName());
        Safe.run(() -> Health.watchCrashes());
        ClassLoader cl = param.getClassLoader();
        String pkg = param.getPackageName();
        if (GMS.equals(pkg)) return;
        if (DoNotAnnoyWhatsApp.owns(pkg)) { Safe.run(() -> DoNotAnnoyWhatsApp.install(cl)); Safe.run(() -> WhatsAppCallFix.install(cl)); return; }

        if (PixelCamera.PACKAGE.equals(pkg)) {
            Safe.run(() -> Xp.findAndHookMethod(android.app.Application.class, "attach", android.content.Context.class, new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) { PixelCamera.install(cl, (android.content.Context) p.args[0]); }
            }));
            return;
        }
        Safe.run(() -> SettingsScrollEdges.install(cl, pkg));
        Safe.run(() -> TextMenuStyle.install());
        if (SYSTEMUI.equals(pkg) && screenshotProcess()) {
            Safe.run(() -> SuperDark.installSystemUi(cl));
            Safe.run(() -> SystemToasts.install(cl));
            Safe.run(() -> ScreenshotWarm.installScreenshotProcess(cl));
            Safe.run(() -> PixelKit.installApp(PixelKitList.SHOT, cl));
        } else if (SYSTEMUI.equals(pkg)) {
            Safe.run(() -> VolumeCamera.installSystemUi(cl));
            Safe.run(() -> ScreenRecordTidy.install(cl));
            Safe.run(() -> WidgetPanel.installLock(cl));
            Safe.run(() -> { SideFeed.installSystemUi(cl); SideFeed.returning(cl); SideFeed.keyguard(cl); FeedBar.install(cl); });
            Safe.run(() -> RootPanel.install(cl));
            Safe.run(() -> NoteText.install(cl));
            Safe.run(() -> LockPinGuard.install(cl));
            Safe.run(() -> UnlockRippleGuard.install(cl));
            Safe.run(() -> SuperDark.installSystemUi(cl));
            Safe.run(() -> StatusBarFade.installSystemUi(cl));
            Safe.run(() -> StatusBarRegions.install(cl));
            Safe.run(() -> LockChipTap.installSystemUi(cl));
            Safe.run(() -> LockTapHistory.install(cl));
            Safe.run(() -> SystemToasts.install(cl));
            Safe.run(() -> PromptStyle.install(cl));
            Safe.run(() -> AodPlus.installSystemUi(cl));
            Safe.run(() -> PinAuto.installSystemUi(cl));
            Safe.run(() -> UsbTop.installSystemUi(cl));
            Safe.run(() -> FeedBackGesture.install(cl));
            Safe.run(() -> CarGone.install(cl));
            Safe.run(() -> AutoStart.install(cl));
            Safe.run(() -> PixelKit.installApp(pkg, cl));
        } else if (LAUNCHER.equals(pkg)) {
            Safe.run(() -> PixelKit.installApp(pkg, cl));
            Safe.run(() -> ClearAll.installLauncher(cl));
            Safe.run(() -> PowerHold.installLauncher(cl));
            Safe.run(() -> RecentsLock.install(cl));
            Safe.run(() -> RecentsLandscape.install(cl));
            Safe.run(() -> PrivacyRecents.install(cl));
            Safe.run(() -> PrivacyFolders.install(cl));
            Safe.run(() -> PrivacyBadges.install(cl));
            Safe.run(() -> PrivacyGuard.install(cl));
            Safe.run(() -> FeedBackdrop.install(cl));
            Safe.run(() -> OneAppFolders.install(cl));
            Safe.run(() -> LauncherFeatures.install(cl));
            Safe.run(() -> DrawerScrollEdges.install());
            Safe.run(() -> DrawerSectionLabel.install());
            Safe.run(() -> FolderRules.install());
            Safe.run(() -> SuperDarkApps.installLauncher(cl));
            Safe.run(() -> SuperDarkApps.installLauncherSettings(cl));
        } else if (ShareSheet.PACKAGE.equals(pkg)) {
            Safe.run(() -> ShareSheet.install(cl));
        } else if (FILES.equals(pkg)) {
            Safe.run(() -> FilesSort.install(cl));
        } else if (PhotosEditor.PACKAGE.equals(pkg)) {
            Safe.run(() -> PhotosEditor.install(cl));
            Safe.run(() -> PhotosDarkPanel.install());
            Safe.run(() -> PhotosToasts.install(cl));
            Safe.run(() -> PhotosShareColors.install(cl));
            Safe.run(() -> ComposeFrost.install("Google Photos editors", null, true, "VideoEditorActivity|PhotoEditorNextActivity"));
        } else if (ScreenshotEditor.PACKAGE.equals(pkg)) {
            Safe.run(() -> ScreenshotEditor.install(cl, param.getApplicationInfo()));
        } else if (StoreBlocker.PLAY.equals(pkg)) {
            Safe.run(() -> StoreBlocker.install(cl));
        } else if (WatchEsim.PACKAGE.equals(pkg)) {
            Safe.run(() -> WatchEsim.install(cl, param.getApplicationInfo()));
        } else if (DoNotAnnoy.PACKAGE.equals(pkg)) {
            Safe.run(() -> DoNotAnnoy.install(cl));
        } else if (DoNotAnnoy.PHONE.equals(pkg)) {
            Safe.run(() -> DoNotAnnoy.installDecline(cl));
        } else if (ChromeCosmetic.PACKAGE.equals(pkg)) {
            Safe.run(() -> ChromeCosmetic.install(cl));
            Safe.run(() -> ChromeFeedAds.install(cl));
            Safe.run(() -> ChromeSuperDark.natives(cl));
            Safe.run(() -> ChromeSuperDark.install());
            Safe.run(() -> KeyboardBarTweak.install(pkg));
            Safe.run(() -> DevOptionsHide.install(pkg));
        } else if (CallRecording.PACKAGE.equals(pkg)) {
            Safe.run(() -> CallRecording.install(cl, param.getApplicationInfo()));
        } else if (FolderSpeed.PKG.equals(pkg)) {
            Safe.run(() -> FolderSpeed.install(cl));
        } else if (DocumentsSort.GOOGLE.equals(pkg) || DocumentsSort.AOSP.equals(pkg)) {
            Safe.run(() -> DocumentsSort.install(cl));
        } else if (AliasProvider.GOOGLE.equals(pkg)) {
            Safe.run(() -> GoogleAliases.install());
            Safe.run(() -> SuperDarkApps.install(cl, pkg));
            if (SETTINGS.equals(pkg)) Safe.run(() -> SettingsSearchTone.install());
            Safe.run(() -> GoogleFeedAds.install(cl));
            Safe.run(() -> FeedLinks.install(cl));
            Safe.run(() -> FeedAccount.install(cl));
            Safe.run(() -> GoogleFeedTap.install(cl));
            Safe.run(() -> GoogleFeedReturn.install());
            Safe.run(() -> GoogleFeedFirstFrame.install());
            Safe.run(() -> CtsWatch.install());
        } else if (SuperDarkApps.GBOARD.equals(pkg) || SETTINGS.equals(pkg) || SuperDarkApps.SETTINGS_SEARCH.equals(pkg)
                || "com.google.android.packageinstaller".equals(pkg) || "com.android.packageinstaller".equals(pkg)) {
            Safe.run(() -> SuperDarkApps.install(cl, pkg));
            if (SETTINGS.equals(pkg)) Safe.run(() -> SettingsSearchTone.install());
            if (!SuperDarkApps.GBOARD.equals(pkg)) Safe.run(() -> SuperDarkDialogs.install());
            if (SETTINGS.equals(pkg)) Safe.run(() -> OtaBlocker.installSettings(cl));
            if (SETTINGS.equals(pkg)) Safe.run(() -> RefreshRate90.installSettings(cl));
            if (SETTINGS.equals(pkg)) Safe.run(() -> UsbQuick.installSettings(cl));
            if (SETTINGS.equals(pkg)) Safe.run(() -> PixelKit.installApp(pkg, cl));
            if (SuperDarkApps.GBOARD.equals(pkg)) Safe.run(() -> KeyboardBarTweak.install(pkg));
            if (SuperDarkApps.GBOARD.equals(pkg)) Safe.run(() -> GboardFreshStart.install());
            if (SuperDarkApps.GBOARD.equals(pkg)) Safe.run(() -> GboardToolbar.install());
            if (SuperDarkApps.GBOARD.equals(pkg)) Safe.run(() -> GboardPlus.install(cl));
            if (SuperDarkApps.GBOARD.equals(pkg)) Safe.run(() -> OtpFill.installKeyboard());
            if (SuperDarkApps.GBOARD.equals(pkg)) Safe.run(() -> AutoKeys.gboard(cl));
        } else if (AutoAny.CAR.equals(pkg) || TubeShorts.APP.equals(pkg) || AutoMaps.APP.equals(pkg)) {
            Safe.run(() -> PixelKit.installApp(pkg, cl));
        } else {
            Safe.run(() -> KeyboardBarTweak.install(pkg));
            Safe.run(() -> DevOptionsHide.install(pkg));
            Safe.run(() -> OtpFill.installKeyboard());
        }
    }

    private static boolean screenshotProcess() {
        try { String name = (String) android.app.Application.class.getMethod("getProcessName").invoke(null); return name != null && name.endsWith(":screenshot"); }
        catch (Throwable t) { return false; }
    }

}
