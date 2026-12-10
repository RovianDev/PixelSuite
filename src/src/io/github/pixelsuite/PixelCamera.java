package io.github.pixelsuite;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import java.lang.ref.WeakReference;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.WeakHashMap;

final class PixelCamera {
    static final String PACKAGE = "com.google.android.GoogleCamera";
    static final String KEY = "pixelsuite_camera_shutter_lock";
    static final String PRESET_DENOMINATOR_KEY = "pixelsuite_camera_shutter_preset_denominator";
    static final int DEFAULT_SHUTTER_DENOMINATOR = 60;
    static final int MAX_SHUTTER_DENOMINATOR = 100_000;

    static final String[] SUPPORTED = {"10.4.117.936816638.14", PixelCamera113.VERSION};

    static final String F = "PixelCamera";
    static final String PREFS = "pixelsuite_camera_shutter";
    static final String SHUTTER_NS = "shutter_time_ns";
    static final String ISO_VALUE = "iso_value";
    static final String FOCUS_VALUE = "focus_value";
    static final String WHITE_BALANCE = "white_balance_value";
    static final String EXPOSURE_VALUE = "exposure_value";
    static final String SHADOWS_VALUE = "shadows_value";
    static final String SHADOWS_BASE_VALUE = "shadows_base_value";

    static final String FOCUS_POSITION = "focus_position", WHITE_POSITION = "white_balance_position",
            EXPOSURE_POSITION = "exposure_position", SHADOWS_POSITION = "shadows_position";

    static final String[] KEEP_KEYS = {"pixelsuite_camera_keep_shutter", "pixelsuite_camera_keep_iso", "pixelsuite_camera_keep_focus",
            "pixelsuite_camera_keep_white_balance", "pixelsuite_camera_keep_exposure", "pixelsuite_camera_keep_shadows"};
    static final String SHORTCUT_KEY = "pixelsuite_camera_shutter_shortcut", STEPS_KEY = "pixelsuite_camera_fine_steps";
    private static final long MAX_SHUTTER_NS = 60_000_000_000L;
    private static final Long UNKNOWN_SHUTTER_VALUE = Long.valueOf(Long.MIN_VALUE);
    private static final long NANOS_PER_SECOND = 1_000_000_000L;
    static final long[] RESTORE_RETRY_DELAYS_MS = {120L, 420L, 1_100L};
    private static final Object SLIDER_LOCK = new Object();
    private static final WeakHashMap<Object, WeakReference<Object>> SLIDER_CONTROLLERS = new WeakHashMap<>();
    private static final WeakHashMap<Object, WeakReference<Object>> SHUTTER_RESET_ACTIONS = new WeakHashMap<>();
    private static final WeakHashMap<Object, WeakReference<Object>> VISIBLE_SHUTTER_RESET_ACTIONS = new WeakHashMap<>();
    private static final WeakHashMap<Object, ShutterPresetAction> SHUTTER_PRESET_ACTIONS = new WeakHashMap<>();
    private static final ThreadLocal<ArrayDeque<Object>> SHUTTER_BUILD_STACK = new ThreadLocal<>();
    private static final Feature.Cached ENABLED = new Feature.Cached(KEY);
    private static volatile WeakReference<Object> sCurrentController = new WeakReference<>(null);
    private static volatile WeakReference<Object> sCurrentIsoController = new WeakReference<>(null);
    private static volatile WeakReference<Object> sCurrentFocusController = new WeakReference<>(null);
    private static volatile WeakReference<Object> sCurrentWhiteBalanceController = new WeakReference<>(null);
    private static volatile WeakReference<Object> sCurrentExposureController = new WeakReference<>(null);
    private static volatile WeakReference<Object> sCurrentShadowsController = new WeakReference<>(null);
    private static volatile Handler sRestoreHandler;
    static volatile String sCameraVersion = "";
    private static volatile boolean sStarted;
    private static volatile Context sApp;

    private PixelCamera() {}

    static boolean supported(String version) {
        if (version != null) for (String known : SUPPORTED) if (known.equals(version)) return true;
        return false;
    }

    static String version(Context context) {
        try {
            String version = context.getPackageManager().getPackageInfo(PACKAGE, 0).versionName;
            return version == null ? "" : version;
        } catch (Throwable ignored) { return ""; }
    }

    static void install(ClassLoader cl, Context context) {
        if (sStarted || context == null || !mainProcess()) return;
        sStarted = true;
        if (!Feature.on(context, KEY)) return;
        sCameraVersion = version(context);
        if (PixelCamera113.VERSION.equals(sCameraVersion)) {
            PixelCamera113.install(cl);
            return;
        }
        if (!supported(sCameraVersion)) {
            String parts = parts(cl, PixelCamera113.PARTS);
            Health.unsupported("Pixel camera " + (sCameraVersion.isEmpty() ? "(version not readable)" : sCameraVersion)
                    + " isn't supported yet (made for " + String.join(" and ", SUPPORTED) + "; " + sPartsThere + " of "
                    + PixelCamera113.PARTS.length + " names it needs are in this version)");
            said("nothing placed: Pixel camera " + sCameraVersion + " isn't a version this build knows. " + parts);
            return;
        }
        try {
            final Class<?> controller = Xp.findClass("mot", cl);
            final Class<?> state = Xp.findClass("kfk", cl);
            installOtherProControls(cl, state);
            Class<?> optional = Xp.findClass("j$.util.Optional", cl);
            Field shutter = state.getDeclaredField("g");
            Field stateFlow = controller.getDeclaredField("e");
            Method build = controller.getDeclaredMethod("h");
            Method deactivate = controller.getDeclaredMethod("e");
            Method setShutter = controller.getDeclaredMethod("n", long.class);
            Class<?> resetAllCallback = Xp.findClass("jse", cl);
            Class<?> allSettings = Xp.findClass("kgu", cl);
            Method resetAllAction = resetAllCallback.getDeclaredMethod("onClick", View.class);
            Field resetAllTarget = resetAllCallback.getDeclaredField("a");
            Field resetAllKind = resetAllCallback.getDeclaredField("b");
            Class<?> shutterButtons = Xp.findClass("oui", cl);
            Method shutterButtonAction = shutterButtons.getDeclaredMethod("a");
            Field shutterButtonSlider = shutterButtons.getDeclaredField("d");
            Field shutterButtonIncrease = shutterButtons.getDeclaredField("a");
            Field shutterButtonSource = shutterButtons.getDeclaredField("c");

            Field sliderController = Xp.findClass("otz", cl).getDeclaredField("a");
            Field shutterValue = state.getDeclaredField("g");
            Method composeShutterControls = findShutterControlsCompose(cl);
            Constructor<?> controlsConstructor = findShutterControlsConstructor(cl);
            if (!optional.isAssignableFrom(shutter.getType())) {
                Health.miss(state, "g (the shutter speed, no longer an Optional)");
                return;
            }
            stateFlow.getType().getMethod("cJ");
            stateFlow.getType().getMethod("a", Object.class);
            stateFlow.setAccessible(true);
            shutter.setAccessible(true);
            shutterValue.setAccessible(true);
            build.setAccessible(true);
            deactivate.setAccessible(true);
            setShutter.setAccessible(true);
            resetAllAction.setAccessible(true);
            resetAllTarget.setAccessible(true);
            resetAllKind.setAccessible(true);
            shutterButtonAction.setAccessible(true);
            shutterButtonSlider.setAccessible(true);
            shutterButtonIncrease.setAccessible(true);
            shutterButtonSource.setAccessible(true);
            sliderController.setAccessible(true);

            Class<?> callback = Xp.findClass("kqn", cl);
            Method resetAction = callback.getDeclaredMethod("a");
            Field resetTarget = callback.getDeclaredField("a");
            Field resetKind = callback.getDeclaredField("b");
            resetAction.setAccessible(true);
            resetTarget.setAccessible(true);
            resetKind.setAccessible(true);

            Object controlsConstructorHook = installShutterControlsConstructorHook(controlsConstructor);

            Xp.deoptimize(composeShutterControls);
            Object composeHook = installShutterControlsComposeHook(composeShutterControls,
                    controller, state, shutterValue, cl);
            Object buildHook = Xp.hookMethod(build, new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) {
                    pushShutterBuildController(p.thisObject);
                    restoreShutterBeforeBuild(p.thisObject, state, shutterValue);
                }

                @Override protected void afterHookedMethod(Xp.Param p) {
                    try {
                        registerSlider(p.thisObject, p.getResult(), sliderController);
                        restore(p.thisObject, state);
                        scheduleRestore(p.thisObject, state);
                    } finally {
                        popShutterBuildController();
                    }
                }
            });
            Method activate = controller.getDeclaredMethod("g");
            activate.setAccessible(true);
            Object activateHook = Xp.hookMethod(activate, new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    registerSlider(p.thisObject, Xp.getObjectField(p.thisObject, "i"), sliderController);
                    restore(p.thisObject, state);
                    scheduleRestore(p.thisObject, state);
                }
            });
            Object deactivateHook = Xp.hookMethod(deactivate, new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    restore(p.thisObject, state);
                    scheduleRestore(p.thisObject, state);
                }
            });
            Object shutterHook = Xp.hookMethod(setShutter, new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    if (p.args.length == 1 && p.args[0] instanceof Long) {
                        remember(((Long) p.args[0]).longValue());
                    }
                }
            });
            Object resetHook = installResetHook(resetAction, resetTarget, resetKind, controller);
            Object resetAllHook = installResetAllHook(resetAllAction, resetAllTarget,
                    resetAllKind, allSettings);
            Object shutterButtonsHook = installShutterButtonsHook(shutterButtonAction,
                    shutterButtonSlider, shutterButtonIncrease, shutterButtonSource, shutterValue);
            if (controlsConstructorHook == null || composeHook == null || buildHook == null
                    || activateHook == null || deactivateHook == null
                    || shutterHook == null || resetHook == null || resetAllHook == null
                    || shutterButtonsHook == null) {
                said("shutter speed: not every hook was placed");
                return;
            }
            said("placed for Pixel camera " + sCameraVersion);
        } catch (Throwable error) {
            Health.fail(error);
        }
    }

    private static Object installResetHook(Method action, final Field target, final Field kind,
            final Class<?> controller) {
        return installButtonResetHook(action, target, kind, controller, 4, SHUTTER_NS);
    }

    private static Object installResetAllHook(Method action, final Field target, final Field kind,
            final Class<?> settingsOwner) {
        return Xp.hookMethod(action, new Xp.Callback() {
            private boolean isResetAll(Xp.Param p) {
                try {
                    Object owner = target.get(p.thisObject);
                    return kind.getInt(p.thisObject) == 10 && owner != null
                            && settingsOwner.isAssignableFrom(owner.getClass());
                } catch (Throwable ignored) { return false; }
            }

            @Override protected void beforeHookedMethod(Xp.Param p) {
                if (isResetAll(p)) { clearAll(); said("every value forgotten (Reset all in the camera)"); }
            }

            @Override protected void afterHookedMethod(Xp.Param p) {
                if (isResetAll(p)) {
                    clearAll();
                    resetProControllersToAuto();
                    clearAll();
                }
            }
        });
    }

    private static Object installButtonResetHook(Method action, final Field target,
            final Field kind, final Class<?> controller, final int resetKind,
            final String... preferenceKeys) {
        return Xp.hookMethod(action, new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) {
                try {
                    Object owner = target.get(p.thisObject);
                    if (kind.getInt(p.thisObject) == resetKind && owner != null
                            && controller.isAssignableFrom(owner.getClass())) {
                        for (String preferenceKey : preferenceKeys) clear(preferenceKey);
                    }
                } catch (Throwable ignored) { }
            }
        });
    }

    private static void installOtherProControls(ClassLoader cl, final Class<?> state) {
        installIsoHooks(cl, state);
        installFocusHooks(cl, state);
        installWhiteBalanceHooks(cl, state);
        installExposureHooks(cl, state);
        installShadowsHooks(cl, state);
    }

    private static void installExposureHooks(ClassLoader cl, final Class<?> state) {
        try {
            final Class<?> controller = Xp.findClass("kge", cl);
            Class<?> callback = Xp.findClass("kfy", cl);

            Class<?> source = Xp.findClass("ouy", cl);
            Method changed = callback.getDeclaredMethod("a", float.class, boolean.class, source);
            Field callbackTarget = callback.getDeclaredField("a");
            Field callbackKind = callback.getDeclaredField("b");
            Class<?> resetCallback = Xp.findClass("hkp", cl);
            Method resetAction = resetCallback.getDeclaredMethod("a");
            Field resetTarget = resetCallback.getDeclaredField("a");
            Field resetKind = resetCallback.getDeclaredField("b");
            changed.setAccessible(true);
            callbackTarget.setAccessible(true);
            callbackKind.setAccessible(true);
            resetAction.setAccessible(true);
            resetTarget.setAccessible(true);
            resetKind.setAccessible(true);

            Object changedHook = Xp.hookMethod(changed, new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    if (p.args.length > 1 && Boolean.TRUE.equals(p.args[1])) {
                        try {
                            Object owner = callbackTarget.get(p.thisObject);
                            if (owner != null && controller.isAssignableFrom(owner.getClass())
                                    && callbackKind.getInt(p.thisObject) == 4) {
                                rememberExposureFromState(owner, state);
                            }
                        } catch (Throwable error) { Health.caught(error); }
                    }
                }
            });

            Object resetHook = installButtonResetHook(resetAction, resetTarget, resetKind,
                    controller, 18, EXPOSURE_VALUE);
            if (changedHook == null || resetHook == null
                    || !installControllerLifecycle(controller, state)) {
                said("exposure: not every hook was placed");
            }
        } catch (Throwable error) {
            Health.fail(error);
        }
    }

    private static void installShadowsHooks(ClassLoader cl, final Class<?> state) {
        try {
            final Class<?> controller = Xp.findClass("kgg", cl);
            Class<?> callback = Xp.findClass("kfy", cl);
            Class<?> source = Xp.findClass("ouy", cl);
            Method changed = callback.getDeclaredMethod("a", float.class, boolean.class, source);
            Field callbackTarget = callback.getDeclaredField("a");
            Field callbackKind = callback.getDeclaredField("b");
            Class<?> resetCallback = Xp.findClass("hkp", cl);
            Method resetAction = resetCallback.getDeclaredMethod("a");
            Field resetTarget = resetCallback.getDeclaredField("a");
            Field resetKind = resetCallback.getDeclaredField("b");
            changed.setAccessible(true);
            callbackTarget.setAccessible(true);
            callbackKind.setAccessible(true);
            resetAction.setAccessible(true);
            resetTarget.setAccessible(true);
            resetKind.setAccessible(true);

            Object changedHook = Xp.hookMethod(changed, new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    if (p.args.length > 1 && Boolean.TRUE.equals(p.args[1])) {
                        try {
                            Object owner = callbackTarget.get(p.thisObject);
                            if (owner != null && controller.isAssignableFrom(owner.getClass())
                                    && callbackKind.getInt(p.thisObject) == 5) {
                                rememberShadowsFromState(owner, state);
                            }
                        } catch (Throwable error) { Health.caught(error); }
                    }
                }
            });

            Object resetHook = installButtonResetHook(resetAction, resetTarget, resetKind,
                    controller, 19, SHADOWS_VALUE, SHADOWS_BASE_VALUE);
            if (changedHook == null || resetHook == null
                    || !installControllerLifecycle(controller, state)) {
                said("shadows: not every hook was placed");
            }
        } catch (Throwable error) {
            Health.fail(error);
        }
    }

    private static void installIsoHooks(ClassLoader cl, final Class<?> state) {
        try {
            final Class<?> controller = Xp.findClass("mnq", cl);
            Method setIso = controller.getDeclaredMethod("n", int.class);
            Class<?> resetCallback = Xp.findClass("kqn", cl);
            Method resetAction = resetCallback.getDeclaredMethod("a");
            Field resetTarget = resetCallback.getDeclaredField("a");
            Field resetKind = resetCallback.getDeclaredField("b");
            setIso.setAccessible(true);
            resetAction.setAccessible(true);
            resetTarget.setAccessible(true);
            resetKind.setAccessible(true);

            Object setHook = Xp.hookMethod(setIso, new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    if (p.args.length == 1 && p.args[0] instanceof Number) {
                        rememberIso(((Number) p.args[0]).intValue());
                    }
                }
            });
            Object resetHook = installButtonResetHook(resetAction, resetTarget, resetKind,
                    controller, 3, ISO_VALUE);
            if (setHook == null || resetHook == null
                    || !installControllerLifecycle(controller, state)) {
                said("ISO: not every hook was placed");
            }
        } catch (Throwable error) {
            Health.fail(error);
        }
    }

    private static void installFocusHooks(ClassLoader cl, final Class<?> state) {
        try {
            final Class<?> controller = Xp.findClass("mna", cl);
            Class<?> callback = Xp.findClass("mmy", cl);
            Class<?> source = Xp.findClass("ouy", cl);
            Method changed = callback.getDeclaredMethod("a", float.class, boolean.class, source);
            Field callbackTarget = callback.getDeclaredField("a");
            Class<?> resetCallback = Xp.findClass("hmz", cl);
            Method resetAction = resetCallback.getDeclaredMethod("a");
            Field resetTarget = resetCallback.getDeclaredField("a");
            Field resetKind = resetCallback.getDeclaredField("b");
            changed.setAccessible(true);
            callbackTarget.setAccessible(true);
            resetAction.setAccessible(true);
            resetTarget.setAccessible(true);
            resetKind.setAccessible(true);

            Object changedHook = Xp.hookMethod(changed, new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    if (p.args.length > 1 && Boolean.TRUE.equals(p.args[1])) {
                        try {
                            Object owner = callbackTarget.get(p.thisObject);
                            if (owner != null && controller.isAssignableFrom(owner.getClass())) {
                                rememberFocusFromState(owner, state);
                            }
                        } catch (Throwable error) { Health.caught(error); }
                    }
                }
            });
            Object resetHook = installButtonResetHook(resetAction, resetTarget, resetKind,
                    controller, 2, FOCUS_VALUE);
            if (changedHook == null || resetHook == null
                    || !installControllerLifecycle(controller, state)) {
                said("focus: not every hook was placed");
            }
        } catch (Throwable error) {
            Health.fail(error);
        }
    }

    private static void installWhiteBalanceHooks(ClassLoader cl, final Class<?> state) {
        try {
            final Class<?> controller = Xp.findClass("kgi", cl);
            Class<?> callback = Xp.findClass("kfy", cl);
            Class<?> source = Xp.findClass("ouy", cl);
            Method changed = callback.getDeclaredMethod("a", float.class, boolean.class, source);
            Field callbackTarget = callback.getDeclaredField("a");
            Field callbackKind = callback.getDeclaredField("b");
            Class<?> resetCallback = Xp.findClass("hkp", cl);
            Method resetAction = resetCallback.getDeclaredMethod("a");
            Field resetTarget = resetCallback.getDeclaredField("a");
            Field resetKind = resetCallback.getDeclaredField("b");
            changed.setAccessible(true);
            callbackTarget.setAccessible(true);
            callbackKind.setAccessible(true);
            resetAction.setAccessible(true);
            resetTarget.setAccessible(true);
            resetKind.setAccessible(true);

            Object changedHook = Xp.hookMethod(changed, new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    if (p.args.length > 1 && Boolean.TRUE.equals(p.args[1])) {
                        try {
                            Object owner = callbackTarget.get(p.thisObject);
                            if (owner != null && controller.isAssignableFrom(owner.getClass())
                                    && callbackKind.getInt(p.thisObject) == 6) {
                                rememberWhiteBalanceFromState(owner, state);
                            }
                        } catch (Throwable error) { Health.caught(error); }
                    }
                }
            });
            Object resetHook = installButtonResetHook(resetAction, resetTarget, resetKind,
                    controller, 20, WHITE_BALANCE);
            if (changedHook == null || resetHook == null
                    || !installControllerLifecycle(controller, state)) {
                said("white balance: not every hook was placed");
            }
        } catch (Throwable error) {
            Health.fail(error);
        }
    }

    private static boolean installControllerLifecycle(Class<?> controller, final Class<?> state) {
        try {
            Method build = controller.getDeclaredMethod("h");
            Method activate = controller.getDeclaredMethod("g");
            Method reset = controller.getDeclaredMethod("e");
            build.setAccessible(true);
            activate.setAccessible(true);
            reset.setAccessible(true);
            Object buildHook = Xp.hookMethod(build, new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    restoreControllerAndSchedule(p.thisObject, state);
                }
            });
            Object activateHook = Xp.hookMethod(activate, new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    restoreControllerAndSchedule(p.thisObject, state);
                }
            });
            Object resetHook = Xp.hookMethod(reset, new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) {
                    restoreControllerAndSchedule(p.thisObject, state);
                }
            });
            return buildHook != null && activateHook != null && resetHook != null;
        } catch (Throwable error) {
            Health.caught(error);
            return false;
        }
    }

    private static void restoreControllerAndSchedule(Object controller, Class<?> state) {
        rememberController(controller);
        restoreController(controller, state);
        scheduleRestore(controller, state);
    }

    private static void rememberController(Object controller) {
        if (controller == null) return;
        String name = controller.getClass().getName();
        if ("mot".equals(name)) sCurrentController = new WeakReference<>(controller);
        else if ("mnq".equals(name)) sCurrentIsoController = new WeakReference<>(controller);
        else if ("mna".equals(name)) sCurrentFocusController = new WeakReference<>(controller);
        else if ("kgi".equals(name)) sCurrentWhiteBalanceController = new WeakReference<>(controller);
        else if ("kge".equals(name)) sCurrentExposureController = new WeakReference<>(controller);
        else if ("kgg".equals(name)) sCurrentShadowsController = new WeakReference<>(controller);
    }

    private static void restoreController(Object controller, Class<?> state) {
        if (controller == null || !enabled()) return;
        String name = controller.getClass().getName();
        if ("mot".equals(name)) restore(controller, state);
        else if ("mnq".equals(name)) restoreIso(controller, state);
        else if ("mna".equals(name)) restoreFocus(controller, state);
        else if ("kgi".equals(name)) restoreWhiteBalance(controller, state);
        else if ("kge".equals(name)) restoreExposure(controller, state);
        else if ("kgg".equals(name)) restoreShadows(controller, state);
    }

    private static void scheduleRestore(final Object controller, final Class<?> state) {
        if (controller == null) return;
        Handler handler = restoreHandler();
        if (handler == null) return;
        final WeakReference<Object> reference = new WeakReference<>(controller);
        for (long delay : RESTORE_RETRY_DELAYS_MS) {
            handler.postDelayed(new Runnable() {
                @Override public void run() {
                    Object current = reference.get();
                    if (current != null) restoreController(current, state);
                }
            }, delay);
        }
    }

    static Handler restoreHandler() {
        Handler handler = sRestoreHandler;
        if (handler != null) return handler;
        try {
            synchronized (PixelCamera.class) {
                handler = sRestoreHandler;
                if (handler == null) {
                    handler = new Handler(Looper.getMainLooper());
                    sRestoreHandler = handler;
                }
            }
            return handler;
        } catch (Throwable error) {
            Health.caught(error);
            return null;
        }
    }

    private static Object installShutterButtonsHook(Method action, final Field sliderField,
            final Field increaseField, final Field sourceField, final Field shutterField) {
        final Object noOpResult;
        try {
            Class<?> resultClass = action.getDeclaringClass().getClassLoader().loadClass("xfc");
            Field result = resultClass.getDeclaredField("a");
            result.setAccessible(true);
            noOpResult = result.get(null);
        } catch (Throwable error) {
            Health.caught(error);
            return null;
        }

        return Xp.hookMethod(action, new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) {
                if (!enabled() || !stepsOn()) return;
                try {
                    Object slider = sliderField.get(p.thisObject);
                    Object controller = controllerForSlider(slider);
                    if (controller == null) return;
                    boolean increaseExposure = increaseField.getBoolean(p.thisObject);
                    Object source = sourceField.get(p.thisObject);
                    if (stepShutter(controller, slider, increaseExposure, source, shutterField)) {
                        p.setResult(noOpResult);
                    }
                } catch (Throwable error) {
                    failed("shutter step not applied", error);
                }
            }
        });
    }

    private static void registerSlider(Object controller, Object slider, Field sliderController) {
        if (controller == null || slider == null) return;
        try {
            Object state = sliderController.get(slider);
            if (state == null) return;
            synchronized (SLIDER_LOCK) {
                SLIDER_CONTROLLERS.put(state, new WeakReference<>(controller));
            }
            sCurrentController = new WeakReference<>(controller);
        } catch (Throwable ignored) { }
    }

    private static void resetProControllersToAuto() {
        resetControllerToAuto(sCurrentFocusController, "mna", "focus");
        resetControllerToAuto(sCurrentIsoController, "mnq", "ISO");
        resetControllerToAuto(sCurrentController, "mot", "shutter");
        resetControllerToAuto(sCurrentWhiteBalanceController, "kgi", "white balance");
        resetControllerToAuto(sCurrentExposureController, "kge", "exposure");
        resetControllerToAuto(sCurrentShadowsController, "kgg", "Shadows");
    }

    private static void resetControllerToAuto(WeakReference<Object> reference, String type,
            String label) {
        Object controller = reference == null ? null : reference.get();
        if (controller == null || !type.equals(controller.getClass().getName())) return;
        try { Xp.callMethod(controller, "e"); }
        catch (Throwable error) {
            failed(label + " not set back to Auto", error);
        }
    }

    private static Object controllerForSlider(Object slider) {
        if (slider == null) return null;
        synchronized (SLIDER_LOCK) {
            WeakReference<Object> reference = SLIDER_CONTROLLERS.get(slider);
            return reference == null ? null : reference.get();
        }
    }

    private static Method findShutterControlsCompose(ClassLoader cameraLoader) throws Exception {
        Class<?> compose = Xp.findClass("pop", cameraLoader);
        Method method = compose.getDeclaredMethod("aj", Xp.findClass("otx", cameraLoader),
                Xp.findClass("ois", cameraLoader), Xp.findClass("ois", cameraLoader),
                String.class, int.class, Xp.findClass("sut", cameraLoader),
                Xp.findClass("otv", cameraLoader), Xp.findClass("otv", cameraLoader),
                boolean.class, Xp.findClass("bck", cameraLoader), int.class);
        method.setAccessible(true);
        return method;
    }

    private static Constructor<?> findShutterControlsConstructor(ClassLoader cameraLoader)
            throws Exception {
        Constructor<?> constructor = Xp.findClass("otz", cameraLoader).getDeclaredConstructor(
                Xp.findClass("androidx.compose.ui.platform.ComposeView", cameraLoader),
                Xp.findClass("otx", cameraLoader), Xp.findClass("otv", cameraLoader),
                Xp.findClass("ois", cameraLoader));
        constructor.setAccessible(true);
        return constructor;
    }

    private static Object installShutterControlsConstructorHook(Constructor<?> constructor) {
        return Xp.hookMethod(constructor, new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) {
                Object controller = currentShutterBuildController();
                if (controller == null || p.args.length < 3 || p.args[2] == null) return;
                synchronized (SLIDER_LOCK) {
                    SHUTTER_RESET_ACTIONS.put(controller, new WeakReference<>(p.args[2]));
                }
            }
        });
    }

    private static Object installShutterControlsComposeHook(Method composeMethod,
            final Class<?> controllerType, final Class<?> stateType, final Field shutterField,
            final ClassLoader cameraLoader) {
        return Xp.hookMethod(composeMethod, new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) {
                if (!enabled()) return;
                Object slider = p.args.length > 5 ? p.args[5] : null;
                Object mappedController = controllerForSlider(slider);
                Object buildingController = currentShutterBuildController();
                Object controller = mappedController == null ? buildingController : mappedController;
                if (controller == null || p.args.length < 8 || p.args[5] == null) return;
                try {
                    if (controller == null || !controllerType.isInstance(controller)) return;
                    Context context = cameraContext();
                    if (context == null || !supported(sCameraVersion)) return;

                    Object preset = shortcutOn() ? shutterPresetAction(controller, context, cameraLoader) : null;
                    if (preset != null) p.args[6] = preset;

                    Long shutterNs = currentShutterValue(controller, stateType, shutterField);
                    if (shouldShowResetButton(shutterNs)) {
                        Object resetAction = shutterResetAction(controller, p.args[7], cameraLoader);
                        if (resetAction != null) p.args[7] = resetAction;
                    } else if (shutterNs == null) {
                        p.args[7] = null;
                    }
                } catch (Throwable error) {
                    failed("shutter shortcut not shown", error);
                }
            }
        });
    }

    private static Object shutterPresetAction(final Object controller, Context context,
            final ClassLoader cameraLoader) throws Exception {
        final int denominator = shutterPresetDenominator(context);
        synchronized (SLIDER_LOCK) {
            ShutterPresetAction cached = SHUTTER_PRESET_ACTIONS.get(controller);
            if (cached != null && cached.denominator == denominator) return cached.action;

            Class<?> callbackType = Xp.findClass("xid", cameraLoader);
            Field noOpField = Xp.findClass("xfc", cameraLoader).getDeclaredField("a");
            noOpField.setAccessible(true);
            final Object noOpResult = noOpField.get(null);
            final WeakReference<Object> controllerRef = new WeakReference<>(controller);
            Object callback = java.lang.reflect.Proxy.newProxyInstance(cameraLoader,
                    new Class<?>[] {callbackType}, new java.lang.reflect.InvocationHandler() {
                @Override public Object invoke(Object proxy, Method method, Object[] args) {
                    if ("a".equals(method.getName()) && method.getParameterTypes().length == 0) {
                        try {
                            Object activeController = controllerRef.get();
                            Object controls = activeController == null ? null
                                    : Xp.getObjectField(activeController, "i");
                            Object slider = controls == null ? null : Xp.getObjectField(controls, "a");
                            if (activeController == null || slider == null
                                    || !applyShutterPreset(activeController, slider, denominator, cameraLoader)) {
                                Health.problem(F, "shutter shortcut not applied", "1/" + denominator + ": the camera didn't take it");
                            }
                        } catch (Throwable error) {
                            failed("shutter shortcut not applied", error);
                        }
                        return noOpResult;
                    }
                    if ("toString".equals(method.getName())) return "PixelSuite shutter preset";
                    if ("hashCode".equals(method.getName())) return System.identityHashCode(proxy);
                    if ("equals".equals(method.getName())) return proxy == (args == null ? null : args[0]);
                    return noOpResult;
                }
            });

            Class<?> actionType = Xp.findClass("otv", cameraLoader);
            Object visibleState = visibleShutterActionState(cameraLoader);
            Constructor<?> actionConstructor = actionType.getDeclaredConstructor(
                    int.class, String.class, callbackType, visibleState.getClass());
            actionConstructor.setAccessible(true);
            Object action = actionConstructor.newInstance(0x7f0802fe, "1/" + denominator,
                    callback, visibleState);
            SHUTTER_PRESET_ACTIONS.put(controller, new ShutterPresetAction(denominator, action));
            return action;
        }
    }

    private static Object shutterResetAction(Object controller, Object currentAction,
            ClassLoader cameraLoader) throws Exception {
        Object cached = null;
        synchronized (SLIDER_LOCK) {
            WeakReference<Object> reference = VISIBLE_SHUTTER_RESET_ACTIONS.get(controller);
            cached = reference == null ? null : reference.get();
        }
        if (cached != null) return cached;

        Object sourceAction = currentAction;
        synchronized (SLIDER_LOCK) {
            WeakReference<Object> reference = SHUTTER_RESET_ACTIONS.get(controller);
            Object cachedNativeAction = reference == null ? null : reference.get();
            if (cachedNativeAction != null) sourceAction = cachedNativeAction;
        }

        Class<?> actionType = Xp.findClass("otv", cameraLoader);
        Class<?> callbackType = Xp.findClass("xid", cameraLoader);
        Object callback;
        int icon;
        String label;
        if (sourceAction != null && actionType.isInstance(sourceAction)) {
            Field iconField = actionType.getDeclaredField("a");
            Field labelField = actionType.getDeclaredField("b");
            Field callbackField = actionType.getDeclaredField("c");
            iconField.setAccessible(true);
            labelField.setAccessible(true);
            callbackField.setAccessible(true);
            icon = iconField.getInt(sourceAction);
            label = (String) labelField.get(sourceAction);
            callback = callbackField.get(sourceAction);
        } else {
            Object compose = Xp.getObjectField(controller, "x");
            if (!(compose instanceof View)) return null;
            label = ((View) compose).getResources().getString(0x7f1300b4);
            icon = 0x7f0803e2;
            Constructor<?> callbackConstructor = Xp.findClass("kqn", cameraLoader)
                    .getDeclaredConstructor(Object.class, int.class);
            callbackConstructor.setAccessible(true);
            callback = callbackConstructor.newInstance(controller, Integer.valueOf(4));
        }
        Object visibleState = visibleShutterActionState(cameraLoader);
        Constructor<?> actionConstructor = actionType.getDeclaredConstructor(
                int.class, String.class, callbackType, visibleState.getClass());
        actionConstructor.setAccessible(true);
        Object action = actionConstructor.newInstance(icon, label, callback, visibleState);
        synchronized (SLIDER_LOCK) {
            VISIBLE_SHUTTER_RESET_ACTIONS.put(controller, new WeakReference<>(action));
        }
        return action;
    }

    private static Object visibleShutterActionState(ClassLoader cameraLoader) throws Exception {
        Class<?> stateType = Xp.findClass("dew", cameraLoader);
        Constructor<?> constructor = stateType.getDeclaredConstructor();
        constructor.setAccessible(true);
        Object state = constructor.newInstance();
        Method setValue = stateType.getDeclaredMethod("h", Object.class);
        setValue.setAccessible(true);
        setValue.invoke(state, Boolean.TRUE);
        return state;
    }

    private static Long currentShutterValue(Object controller, Class<?> stateType,
            Field shutterField) {
        try {
            Object flow = Xp.getObjectField(controller, "e");
            Object state = Xp.callMethod(flow, "cJ");
            if (state == null || !stateType.isInstance(state)) return UNKNOWN_SHUTTER_VALUE;
            Object optional = shutterField.get(state);
            if (optional == null) return UNKNOWN_SHUTTER_VALUE;
            if (!Boolean.TRUE.equals(Xp.callMethod(optional, "isPresent"))) return null;
            Object value = Xp.callMethod(optional, "get");
            if (!(value instanceof Number)) return UNKNOWN_SHUTTER_VALUE;
            long shutterNs = ((Number) value).longValue();
            return valid(shutterNs) ? Long.valueOf(shutterNs) : UNKNOWN_SHUTTER_VALUE;
        } catch (Throwable ignored) { return UNKNOWN_SHUTTER_VALUE; }
    }

    static boolean shouldShowResetButton(Long shutterNs) {
        return shutterNs != null && valid(shutterNs.longValue());
    }

    private static void pushShutterBuildController(Object controller) {
        ArrayDeque<Object> stack = SHUTTER_BUILD_STACK.get();
        if (stack == null) {
            stack = new ArrayDeque<>();
            SHUTTER_BUILD_STACK.set(stack);
        }

        if (stack.size() >= 8) stack.clear();
        stack.push(controller);
    }

    private static Object currentShutterBuildController() {
        ArrayDeque<Object> stack = SHUTTER_BUILD_STACK.get();
        return stack == null || stack.isEmpty() ? null : stack.peek();
    }

    private static void popShutterBuildController() {
        ArrayDeque<Object> stack = SHUTTER_BUILD_STACK.get();
        if (stack == null || stack.isEmpty()) return;
        stack.pop();
        if (stack.isEmpty()) SHUTTER_BUILD_STACK.remove();
    }

    private static void restoreShutterBeforeBuild(Object controller, Class<?> stateType,
            Field shutterField) {
        if (controller == null || !enabled()) return;
        try {
            Context context = cameraContext();
            if (context == null) return;
            long saved = prefs(context).getLong(SHUTTER_NS, 0L);
            if (!valid(saved)) return;

            Object flow = Xp.getObjectField(controller, "e");
            Object state = Xp.callMethod(flow, "cJ");
            if (state == null || !stateType.isInstance(state)) return;
            Long current = currentShutterValue(controller, stateType, shutterField);

            Object rangeFlow = Xp.callMethod(Xp.getObjectField(controller, "d"), "a");
            Object range = Xp.getObjectField(rangeFlow, "c");
            long lower = ((Number) Xp.callMethod(range, "getLower")).longValue();
            long upper = ((Number) Xp.callMethod(range, "getUpper")).longValue();
            long supported = clampShutterValue(saved, lower, upper);
            if (!valid(supported) || (current != null && current.longValue() == supported)) return;
            if (!mayApply(SHUTTER, speed(supported))) return;
            Xp.callMethod(controller, "n", Long.valueOf(supported));
            if (supported != saved) prefs(context).edit().putLong(SHUTTER_NS, supported).apply();
        } catch (Throwable error) {
            failed("shutter speed not restored", error);
        }
    }

    private static final class ShutterPresetAction {
        final int denominator;
        final Object action;
        ShutterPresetAction(int denominator, Object action) {
            this.denominator = denominator;
            this.action = action;
        }
    }

    private static boolean applyShutterPreset(Object controller, Object slider, int denominator,
            ClassLoader cameraLoader) {
        try {
            Field sourceField = Xp.findClass("ouy", cameraLoader).getDeclaredField("e");
            sourceField.setAccessible(true);
            Object source = sourceField.get(null);
            return setShutterValue(controller, slider, shutterPresetNs(denominator), source);
        } catch (Throwable error) {
            Health.caught(error);
            return false;
        }
    }

    static int shutterPresetDenominator(Context context) {
        try {
            int saved = android.provider.Settings.Secure.getInt(context.getContentResolver(),
                    PRESET_DENOMINATOR_KEY, DEFAULT_SHUTTER_DENOMINATOR);
            return normalizeShutterDenominator(saved);
        } catch (Throwable ignored) {
            return DEFAULT_SHUTTER_DENOMINATOR;
        }
    }

    static int normalizeShutterDenominator(int denominator) {
        return denominator >= 1 && denominator <= MAX_SHUTTER_DENOMINATOR
                ? denominator : DEFAULT_SHUTTER_DENOMINATOR;
    }

    static long shutterPresetNs(int denominator) {
        int normalized = normalizeShutterDenominator(denominator);
        return Math.max(1L, Math.round((double) NANOS_PER_SECOND / (double) normalized));
    }

    private static boolean stepShutter(Object controller, Object slider, boolean increaseExposure,
            Object source, Field shutterField) {
        try {
            Object flow = Xp.getObjectField(controller, "e");
            Object state = Xp.callMethod(flow, "cJ");
            if (state == null) return false;
            Object optional = shutterField.get(state);
            if (optional == null || !Boolean.TRUE.equals(Xp.callMethod(optional, "isPresent"))) {
                return false;
            }
            Object value = Xp.callMethod(optional, "get");
            if (!(value instanceof Number)) return false;
            long currentNs = ((Number) value).longValue();
            if (!valid(currentNs)) return false;

            long targetNs = nextShutterValue(currentNs, increaseExposure);
            return setShutterValue(controller, slider, targetNs, source);
        } catch (Throwable error) {
            Health.caught(error);
            return false;
        }
    }

    private static boolean setShutterValue(Object controller, Object slider, long targetNs,
            Object source) {
        try {
            Object rangeProvider = Xp.getObjectField(controller, "d");
            Object rangeFlow = Xp.callMethod(rangeProvider, "a");
            Object range = Xp.getObjectField(rangeFlow, "c");
            long lower = ((Number) Xp.callMethod(range, "getLower")).longValue();
            long upper = ((Number) Xp.callMethod(range, "getUpper")).longValue();
            long clampedNs = clampShutterValue(targetNs, lower, upper);
            if (!valid(clampedNs)) return false;

            float progress = ((Number) Xp.callMethod(controller, "j", Long.valueOf(clampedNs))).floatValue();
            Xp.callMethod(slider, "k", Float.valueOf(progress), Boolean.FALSE, source);
            Xp.callMethod(controller, "n", Long.valueOf(clampedNs));
            return true;
        } catch (Throwable error) {
            Health.caught(error);
            return false;
        }
    }

    static long nextShutterValue(long currentNs, boolean increaseExposure) {
        if (!valid(currentNs)) return 0L;
        double denominator = (double) NANOS_PER_SECOND / (double) currentNs;
        if (Double.isNaN(denominator) || Double.isInfinite(denominator) || denominator <= 0d) return 0L;

        int step = increaseExposure
                ? (denominator <= 100d ? 5 : 10)
                : (denominator < 100d ? 5 : 10);
        double nextDenominator = increaseExposure ? denominator - step : denominator + step;
        if (nextDenominator <= 0d) return MAX_SHUTTER_NS;
        long result = Math.round((double) NANOS_PER_SECOND / nextDenominator);
        if (result <= 0L) return 0L;
        return Math.min(result, MAX_SHUTTER_NS);
    }

    static long clampShutterValue(long targetNs, long lower, long upper) {
        if (lower <= 0L || lower > upper) return 0L;
        return Math.max(lower, Math.min(upper, targetNs));
    }

    private static void restore(Object controller, Class<?> stateClass) {
        if (controller == null || !enabled()) return;
        try {
            Context context = cameraContext();
            if (context == null) return;
            long saved = prefs(context).getLong(SHUTTER_NS, 0L);
            if (!valid(saved)) return;

            Object flow = Xp.getObjectField(controller, "e");
            Object current = Xp.callMethod(flow, "cJ");
            if (current == null || !stateClass.isInstance(current)) return;
            Field shutter = stateClass.getDeclaredField("g");
            shutter.setAccessible(true);
            long supported = clampToCurrentRange(controller, saved);
            Object existing = shutter.get(current);
            if (existing != null && Boolean.TRUE.equals(Xp.callMethod(existing, "isPresent"))) {
                Object existingValue = Xp.callMethod(existing, "get");
                if (existingValue instanceof Number && ((Number) existingValue).longValue() == supported) return;
            }

            if (!mayApply(SHUTTER, speed(supported))) return;
            Xp.callMethod(controller, "n", Long.valueOf(supported));
            if (supported != saved) prefs(context).edit().putLong(SHUTTER_NS, supported).apply();
        } catch (Throwable error) {
            failed("shutter speed not restored", error);
        }
    }

    private static void restoreIso(Object controller, Class<?> stateClass) {
        if (controller == null || !enabled()) return;
        try {
            Context context = cameraContext();
            if (context == null) return;
            SharedPreferences preferences = prefs(context);
            if (!preferences.contains(ISO_VALUE)) return;
            int saved = preferences.getInt(ISO_VALUE, 0);
            if (saved <= 0) return;

            Object flow = Xp.getObjectField(controller, "e");
            Object current = Xp.callMethod(flow, "cJ");
            if (current == null || !stateClass.isInstance(current)) return;
            Field iso = stateClass.getDeclaredField("f");
            iso.setAccessible(true);
            Object existing = iso.get(current);
            if (optionalNumberEquals(existing, saved)) return;

            Object normalized = Xp.callMethod(controller, "j", Integer.valueOf(saved));
            Object clamped = Xp.callMethod(controller, "l", normalized);
            if (!(clamped instanceof Number)) return;
            int supported = ((Number) clamped).intValue();
            if (supported <= 0) return;
            if (!mayApply(ISO, String.valueOf(supported))) return;
            Xp.callMethod(controller, "n", Integer.valueOf(supported));
            if (supported != saved) preferences.edit().putInt(ISO_VALUE, supported).apply();
        } catch (Throwable error) {
            failed("ISO not restored", error);
        }
    }

    private static void restoreFocus(Object controller, Class<?> stateClass) {
        if (controller == null || !enabled()) return;
        try {
            Context context = cameraContext();
            if (context == null) return;
            SharedPreferences preferences = prefs(context);
            if (!preferences.contains(FOCUS_VALUE)) return;
            float saved = preferences.getFloat(FOCUS_VALUE, Float.NaN);
            if (Float.isNaN(saved) || Float.isInfinite(saved)) return;

            Object flow = Xp.getObjectField(controller, "h");
            Object current = Xp.callMethod(flow, "cJ");
            if (current == null || !stateClass.isInstance(current)) return;
            Field focus = stateClass.getDeclaredField("a");
            focus.setAccessible(true);
            Object existing = focus.get(current);
            if (optionalNumberEquals(existing, saved)) return;

            Object rangeFlow = Xp.getObjectField(controller, "k");
            Object range = Xp.callMethod(rangeFlow, "cJ");
            float lower = ((Number) Xp.callMethod(range, "getLower")).floatValue();
            float upper = ((Number) Xp.callMethod(range, "getUpper")).floatValue();
            float supported = Math.max(lower, Math.min(upper, saved));

            Object focusController = Xp.getObjectField(controller, "x");
            if (!mayApply(FOCUS, String.valueOf(supported))) return;
            Xp.callMethod(focusController, "a", Boolean.FALSE);
            Xp.callMethod(focusController, "b", Float.valueOf(supported));
            focus.set(current, optionalOf(controller.getClass().getClassLoader(), Float.valueOf(supported)));
            Xp.callMethod(flow, "a", current);
            if (supported != saved) preferences.edit().putFloat(FOCUS_VALUE, supported).apply();
        } catch (Throwable error) {
            failed("focus not restored", error);
        }
    }

    private static void restoreWhiteBalance(Object controller, Class<?> stateClass) {
        if (controller == null || !enabled()) return;
        try {
            Context context = cameraContext();
            if (context == null) return;
            SharedPreferences preferences = prefs(context);
            if (!preferences.contains(WHITE_BALANCE)) return;
            float saved = preferences.getFloat(WHITE_BALANCE, Float.NaN);
            if (Float.isNaN(saved) || Float.isInfinite(saved)) return;
            float supported = Math.max(-1f, Math.min(1f, saved));

            Object flow = Xp.getObjectField(controller, "d");
            Object current = Xp.callMethod(flow, "cJ");
            if (current == null || !stateClass.isInstance(current)) return;
            Field whiteBalance = stateClass.getDeclaredField("h");
            whiteBalance.setAccessible(true);
            Object existing = whiteBalance.get(current);
            if (optionalNumberEquals(existing, supported)) return;

            Object service = Xp.getObjectField(controller, "s");
            if (!mayApply(WHITE, String.valueOf(supported))) return;
            Xp.callMethod(service, "m", Integer.valueOf(1));
            Xp.callMethod(service, "n", Float.valueOf(supported));
            whiteBalance.set(current,
                    optionalOf(controller.getClass().getClassLoader(), Float.valueOf(supported)));
            Xp.callMethod(flow, "a", current);
            Xp.callMethod(controller, "k", Boolean.TRUE);
            Xp.setObjectField(controller, "q", Float.valueOf(supported));
            Xp.setBooleanField(controller, "o", true);
            if (supported != saved) preferences.edit().putFloat(WHITE_BALANCE, supported).apply();
        } catch (Throwable error) {
            failed("white balance not restored", error);
        }
    }

    private static void restoreExposure(Object controller, Class<?> stateClass) {
        if (controller == null || !enabled()) return;
        try {
            Context context = cameraContext();
            if (context == null) return;
            SharedPreferences preferences = prefs(context);
            if (!preferences.contains(EXPOSURE_VALUE)) return;
            int saved = preferences.getInt(EXPOSURE_VALUE, Integer.MIN_VALUE);
            if (saved == Integer.MIN_VALUE) return;

            Object rangeFlow = Xp.getObjectField(controller, "h");
            Object range = Xp.callMethod(rangeFlow, "cJ");
            Field lowerField = range.getClass().getDeclaredField("b");
            Field upperField = range.getClass().getDeclaredField("c");
            lowerField.setAccessible(true);
            upperField.setAccessible(true);
            int lower = lowerField.getInt(range);
            int upper = upperField.getInt(range);
            int width = upper - lower;
            if (width <= 0) return;
            int supported = Math.max(lower, Math.min(upper, saved));

            Object flow = Xp.getObjectField(controller, "i");
            Object current = Xp.callMethod(flow, "cJ");
            if (current == null || !stateClass.isInstance(current)) return;
            Field exposure = stateClass.getDeclaredField("i");
            exposure.setAccessible(true);
            if (optionalNumberEquals(exposure.get(current), supported)) return;

            float progress = ((float) (supported - lower)) / (float) width;
            if (!mayApply(EXPOSURE, String.valueOf(supported))) return;
            applyProSliderValue(controller, 4, progress);
            if (supported != saved) preferences.edit().putInt(EXPOSURE_VALUE, supported).apply();
        } catch (Throwable error) {
            failed("exposure not restored", error);
        }
    }

    private static void restoreShadows(Object controller, Class<?> stateClass) {
        if (controller == null || !enabled()) return;
        try {
            Context context = cameraContext();
            if (context == null) return;
            SharedPreferences preferences = prefs(context);
            if (!preferences.contains(SHADOWS_VALUE) || !preferences.contains(SHADOWS_BASE_VALUE)) return;
            float saved = preferences.getFloat(SHADOWS_VALUE, Float.NaN);
            float savedBase = preferences.getFloat(SHADOWS_BASE_VALUE, Float.NaN);
            if (!finite(saved) || !finite(savedBase)) return;

            Object flow = Xp.getObjectField(controller, "h");
            Object current = Xp.callMethod(flow, "cJ");
            if (current == null || !stateClass.isInstance(current)) return;
            Field shadows = stateClass.getDeclaredField("e");
            Field base = stateClass.getDeclaredField("b");
            shadows.setAccessible(true);
            base.setAccessible(true);
            Object currentShadows = shadows.get(current);
            Object currentBase = base.get(current);
            if (optionalNumberEquals(currentShadows, saved)
                    && optionalNumberEquals(currentBase, savedBase)) return;

            if (!mayApply(SHADOWS, saved + " (base " + savedBase + ")")) return;
            Xp.callMethod(Xp.getObjectField(controller, "j"), "a", Float.valueOf(savedBase));
            applyProSliderValue(controller, 5, saved);
        } catch (Throwable error) {
            failed("shadows not restored", error);
        }
    }

    private static void applyProSliderValue(Object controller, int kind, float value) throws Exception {
        ClassLoader loader = controller.getClass().getClassLoader();
        Class<?> callbackClass = Xp.findClass("kfy", loader);
        Object callback = Xp.newInstance(callbackClass, controller, Integer.valueOf(kind));
        Class<?> sourceClass = Xp.findClass("ouy", loader);
        Field source = sourceClass.getDeclaredField("a");
        source.setAccessible(true);
        Xp.callMethod(callback, "a", Float.valueOf(value), Boolean.TRUE, source.get(null));
    }

    private static boolean optionalNumberEquals(Object optional, Number expected) {
        try {
            if (optional == null || !Boolean.TRUE.equals(Xp.callMethod(optional, "isPresent"))) return false;
            Object value = Xp.callMethod(optional, "get");
            return value instanceof Number
                    && Double.compare(((Number) value).doubleValue(), expected.doubleValue()) == 0;
        } catch (Throwable ignored) { return false; }
    }

    private static Object optionalOf(ClassLoader loader, Object value) throws Exception {
        Class<?> optional = Xp.findClass("j$.util.Optional", loader);
        return Xp.callStaticMethod(optional, "of", value);
    }

    private static void rememberIso(int iso) {
        if (!enabled() || iso <= 0) return;
        Context context = cameraContext();
        if (context == null) return;
        try { prefs(context).edit().putInt(ISO_VALUE, iso).apply(); saved(ISO, String.valueOf(iso)); }
        catch (Throwable error) { Health.caught(error); }
    }

    private static void rememberFocusFromState(Object controller, Class<?> stateClass) {
        Object value = readOptionalStateValue(controller, "h", stateClass, "a");
        if (value instanceof Number) rememberFloat(FOCUS_VALUE, ((Number) value).floatValue());
    }

    private static void rememberWhiteBalanceFromState(Object controller, Class<?> stateClass) {
        Object value = readOptionalStateValue(controller, "d", stateClass, "h");
        if (value instanceof Number) rememberFloat(WHITE_BALANCE, ((Number) value).floatValue());
    }

    private static void rememberExposureFromState(Object controller, Class<?> stateClass) {
        Object value = readOptionalStateValue(controller, "i", stateClass, "i");
        if (value instanceof Number) rememberInt(EXPOSURE_VALUE, ((Number) value).intValue());
    }

    private static void rememberShadowsFromState(Object controller, Class<?> stateClass) {
        Object base = readOptionalStateValue(controller, "h", stateClass, "b");
        Object shadows = readOptionalStateValue(controller, "h", stateClass, "e");
        if (!(base instanceof Number) || !(shadows instanceof Number)) return;
        float baseValue = ((Number) base).floatValue();
        float shadowsValue = ((Number) shadows).floatValue();
        if (!finite(baseValue) || !finite(shadowsValue)) return;
        Context context = cameraContext();
        if (context == null || !enabled()) return;
        try {
            prefs(context).edit().putFloat(SHADOWS_BASE_VALUE, baseValue)
                    .putFloat(SHADOWS_VALUE, shadowsValue).apply();
            saved(SHADOWS, shadowsValue + " (base " + baseValue + ")");
        } catch (Throwable error) { Health.caught(error); }
    }

    private static Object readOptionalStateValue(Object controller, String flowField,
            Class<?> stateClass, String valueField) {
        try {
            Object flow = Xp.getObjectField(controller, flowField);
            Object state = Xp.callMethod(flow, "cJ");
            if (state == null || !stateClass.isInstance(state)) return null;
            Field field = stateClass.getDeclaredField(valueField);
            field.setAccessible(true);
            Object optional = field.get(state);
            if (optional == null || !Boolean.TRUE.equals(Xp.callMethod(optional, "isPresent"))) return null;
            return Xp.callMethod(optional, "get");
        } catch (Throwable error) {
            Health.caught(error);
            return null;
        }
    }

    private static void rememberFloat(String key, float value) {
        if (!enabled() || !finite(value)) return;
        Context context = cameraContext();
        if (context == null) return;
        try { prefs(context).edit().putFloat(key, value).apply(); saved(FOCUS_VALUE.equals(key) ? FOCUS : WHITE, String.valueOf(value)); }
        catch (Throwable error) { Health.caught(error); }
    }

    private static void rememberInt(String key, int value) {
        if (!enabled()) return;
        Context context = cameraContext();
        if (context == null) return;
        try { prefs(context).edit().putInt(key, value).apply(); saved(EXPOSURE, String.valueOf(value)); }
        catch (Throwable error) { Health.caught(error); }
    }

    private static boolean finite(float value) {
        return !Float.isNaN(value) && !Float.isInfinite(value);
    }

    private static long clampToCurrentRange(Object controller, long saved) {
        try {
            Object normalized = Xp.callMethod(controller, "j", Long.valueOf(saved));
            Object clamped = Xp.callMethod(controller, "l", normalized);
            if (clamped instanceof Number) {
                long value = ((Number) clamped).longValue();
                if (valid(value)) return value;
            }
        } catch (Throwable ignored) { }
        return saved;
    }

    private static void remember(long shutterNs) {
        if (!enabled() || !valid(shutterNs)) return;
        Context context = cameraContext();
        if (context == null) return;
        try { prefs(context).edit().putLong(SHUTTER_NS, shutterNs).apply(); saved(SHUTTER, speed(shutterNs)); }
        catch (Throwable error) { Health.caught(error); }
    }

    static void clear(String key) {
        Context context = cameraContext();
        if (context == null) return;
        try {
            SharedPreferences preferences = prefs(context);
            if (!preferences.contains(key)) return;
            preferences.edit().remove(key).apply();
            int control = SHUTTER_NS.equals(key) ? SHUTTER : ISO_VALUE.equals(key) ? ISO : FOCUS_VALUE.equals(key) || FOCUS_POSITION.equals(key) ? FOCUS
                    : WHITE_BALANCE.equals(key) || WHITE_POSITION.equals(key) ? WHITE : EXPOSURE_VALUE.equals(key) || EXPOSURE_POSITION.equals(key) ? EXPOSURE
                    : SHADOWS_VALUE.equals(key) || SHADOWS_POSITION.equals(key) ? SHADOWS : -1;
            if (control >= 0) {
                synchronized (sApplied) { sSaved[control] = null; }
                said(NAMES[control] + " forgotten (set back to Auto in the camera)");
            }
        } catch (Throwable error) { Health.caught(error); }
    }

    private static long sSwitchesAt = -100000L;
    private static final boolean[] sKeep = {true, true, true, true, true, true};
    private static boolean sShortcut = true, sSteps = true;

    private static void readSwitches() {
        long now = android.os.SystemClock.uptimeMillis();
        if (now - sSwitchesAt < 2000L) return;
        sSwitchesAt = now;
        Context context = cameraContext();
        if (context == null) return;
        android.content.ContentResolver resolver = context.getContentResolver();
        for (int i = 0; i < KEEP_KEYS.length; i++) sKeep[i] = secure(resolver, KEEP_KEYS[i]);
        sShortcut = secure(resolver, SHORTCUT_KEY);
        sSteps = secure(resolver, STEPS_KEY);
    }

    private static boolean secure(android.content.ContentResolver resolver, String key) {
        try { return android.provider.Settings.Secure.getInt(resolver, key, 1) != 0; } catch (Throwable t) { return true; }
    }

    static boolean keep(int control) { readSwitches(); return control < 0 || control >= sKeep.length || sKeep[control]; }
    static boolean shortcutOn() { readSwitches(); return sShortcut; }
    static boolean stepsOn() { readSwitches(); return sSteps; }

    static void forget(int control) {
        Context context = cameraContext();
        if (context == null) return;
        try {
            SharedPreferences preferences = prefs(context);
            SharedPreferences.Editor edit = preferences.edit();
            boolean any = false;
            for (String key : keysOf(control)) if (preferences.contains(key)) { edit.remove(key); any = true; }
            if (any) { edit.apply(); said(NAMES[control] + " not kept (turned off in Pixel Suite)"); }
        } catch (Throwable error) { Health.caught(error); }
    }

    static String[] keysOf(int control) {
        switch (control) {
            case SHUTTER: return new String[]{SHUTTER_NS};
            case ISO: return new String[]{ISO_VALUE};
            case FOCUS: return new String[]{FOCUS_VALUE, FOCUS_POSITION};
            case WHITE: return new String[]{WHITE_BALANCE, WHITE_POSITION};
            case EXPOSURE: return new String[]{EXPOSURE_VALUE, EXPOSURE_POSITION};
            default: return new String[]{SHADOWS_VALUE, SHADOWS_BASE_VALUE, SHADOWS_POSITION};
        }
    }

    static void clearAll() {
        Context context = cameraContext();
        if (context == null) return;
        try {
            prefs(context).edit().remove(SHUTTER_NS).remove(ISO_VALUE)
                    .remove(FOCUS_VALUE).remove(WHITE_BALANCE).remove(EXPOSURE_VALUE)
                    .remove(SHADOWS_VALUE).remove(SHADOWS_BASE_VALUE)
                    .remove(FOCUS_POSITION).remove(WHITE_POSITION).remove(EXPOSURE_POSITION).remove(SHADOWS_POSITION).apply();
            synchronized (sApplied) { java.util.Arrays.fill(sSaved, null); }
        } catch (Throwable error) { Health.caught(error); }
    }

    static boolean enabled() {
        Context context = cameraContext();
        return context != null && supported(sCameraVersion) && ENABLED.on(context);
    }

    static boolean valid(long value) { return value > 0 && value <= MAX_SHUTTER_NS; }

    static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    static Context cameraContext() {
        Context app = sApp;
        if (app != null) return app;
        try {
            Class<?> thread = Class.forName("android.app.ActivityThread");
            Context context = (Context) thread.getMethod("currentApplication").invoke(null);
            app = context == null ? null : context.getApplicationContext();
            if (app != null) sApp = app;
            return app;
        } catch (Throwable ignored) { return null; }
    }

    private static final String[] PARTS = {
            "mot", "kfk", "jse", "kgu", "oui", "otz", "kqn", "pop", "otx", "ois", "sut", "otv", "bck", "dew", "xid", "xfc", "ouy",
            "kge", "kfy", "hkp", "kgg", "mnq", "mna", "mmy", "hmz", "kgi", "j$.util.Optional", "androidx.compose.ui.platform.ComposeView",
            "kfk#a", "kfk#b", "kfk#e", "kfk#f", "kfk#g", "kfk#h", "kfk#i",
            "mot#e", "mot~d", "mot~i", "mot~x", "mot#h()", "mot#e()", "mot#g()", "mot#n(long)", "mot~j(*)", "mot~l(*)",
            "jse#onClick(android.view.View)", "jse#a", "jse#b",
            "oui#a()", "oui#a", "oui#c", "oui#d",
            "otz#a", "otz#<init>(androidx.compose.ui.platform.ComposeView,otx,otv,ois)",
            "kqn#a()", "kqn#a", "kqn#b", "kqn#<init>(java.lang.Object,int)",
            "pop#aj(otx,ois,ois,java.lang.String,int,sut,otv,otv,boolean,bck,int)",
            "otv#a", "otv#b", "otv#c", "otv#<init>(int,java.lang.String,xid,dew)",
            "dew#<init>()", "dew#h(java.lang.Object)", "xfc#a", "ouy#a", "ouy#e", "sut~k(*)",
            "kge#h()", "kge#g()", "kge#e()", "kge~h", "kge~i", "kfy#a(float,boolean,ouy)", "kfy#a", "kfy#b", "hkp#a()", "hkp#a", "hkp#b",
            "kgg#h()", "kgg#g()", "kgg#e()", "kgg~h", "kgg~j",
            "mnq#n(int)", "mnq#h()", "mnq#g()", "mnq#e()", "mnq~e", "mnq~j(*)", "mnq~l(*)",
            "mna#h()", "mna#g()", "mna#e()", "mna~h", "mna~k", "mna~x", "mmy#a(float,boolean,ouy)", "mmy#a", "hmz#a()", "hmz#a", "hmz#b",
            "kgi#h()", "kgi#g()", "kgi#e()", "kgi~k(*)", "kgi~d", "kgi~s", "kgi~q", "kgi~o",
    };
    private static volatile int sPartsThere;

    static String parts(ClassLoader cl, String[] list) {
        int there = 0, missing = 0;
        StringBuilder names = new StringBuilder();
        for (String part : list) {
            boolean ok = false;
            try { ok = has(cl, part); } catch (Throwable ignored) { }
            if (ok) { there++; continue; }
            if (++missing <= 14) names.append(names.length() > 0 ? ", " : "").append(part);
        }
        sPartsThere = there;
        return there + " of " + list.length + " names it needs are in this version"
                + (missing == 0 ? "" : "; not there: " + names + (missing > 14 ? " and " + (missing - 14) + " more" : ""));
    }

    static String check(Context context) {
        try {
            Context camera = context.createPackageContext(PACKAGE, Context.CONTEXT_INCLUDE_CODE | Context.CONTEXT_IGNORE_SECURITY);
            return parts(camera.getClassLoader(), PixelCamera113.PARTS);
        } catch (Throwable error) {
            return "its names couldn't be read: " + Health.clean(String.valueOf(error));
        }
    }

    static boolean has(ClassLoader cl, String part) throws Throwable {
        int mark = Math.max(part.indexOf('#'), part.indexOf('~'));
        Class<?> owner = type(cl, mark < 0 ? part : part.substring(0, mark));
        if (owner == null) return false;
        if (mark < 0) return true;
        boolean above = part.charAt(mark) == '~';
        String member = part.substring(mark + 1);
        int open = member.indexOf('(');
        String name = open < 0 ? member : member.substring(0, open);
        String list = open < 0 ? null : member.substring(open + 1, member.length() - 1);
        Class<?>[] types = null;
        if (list != null && !list.equals("*")) {
            String[] each = list.isEmpty() ? new String[0] : list.split(",");
            types = new Class<?>[each.length];
            for (int i = 0; i < each.length; i++) if ((types[i] = type(cl, each[i])) == null) return false;
        }
        for (Class<?> c = owner; c != null && c != Object.class; c = above ? c.getSuperclass() : null) {
            try {
                if (list == null) { c.getDeclaredField(name); return true; }
                if (name.equals("<init>")) { c.getDeclaredConstructor(types); return true; }
                if (types != null) { c.getDeclaredMethod(name, types); return true; }
                for (Method m : c.getDeclaredMethods()) if (m.getName().equals(name)) return true;
            } catch (NoSuchFieldException | NoSuchMethodException notHere) { }
        }
        return false;
    }

    private static Class<?> type(ClassLoader cl, String name) {
        if (name.equals("int")) return int.class;
        if (name.equals("long")) return long.class;
        if (name.equals("float")) return float.class;
        if (name.equals("boolean")) return boolean.class;
        try { return Class.forName(name, false, cl); } catch (Throwable notThere) { return null; }
    }

    private static boolean mainProcess() {
        try {
            String name = (String) android.app.Application.class.getMethod("getProcessName").invoke(null);
            return name == null || PACKAGE.equals(name);
        } catch (Throwable ignored) { return true; }
    }

    static final int SHUTTER = 0, ISO = 1, FOCUS = 2, WHITE = 3, EXPOSURE = 4, SHADOWS = 5;
    static final String[] NAMES = {"shutter speed", "ISO", "focus", "white balance", "exposure", "shadows"};
    private static final int[] sApplied = new int[NAMES.length];
    private static final long[] sAppliedAt = new long[NAMES.length];
    private static final boolean[] sLeftAlone = new boolean[NAMES.length];
    private static final String[] sSaved = new String[NAMES.length];
    private static final Runnable[] sSaidSoon = new Runnable[NAMES.length];
    private static int sSaid, sSaidSaves;

    static void said(String text) {
        synchronized (sApplied) { if (++sSaid > 60) return; }
        Health.trace(F, text);
    }

    static void saved(final int control, String value) {
        if (!keep(control)) { forget(control); return; }
        Handler handler = restoreHandler();
        if (handler == null) return;
        synchronized (sApplied) {
            sSaved[control] = value;
            if (sSaidSoon[control] == null) sSaidSoon[control] = new Runnable() {
                @Override public void run() {
                    String now;
                    synchronized (sApplied) { now = sSaved[control]; sSaved[control] = null; if (now == null || ++sSaidSaves > 30) return; }
                    Health.trace(F, NAMES[control] + " saved: " + now);
                }
            };
            handler.removeCallbacks(sSaidSoon[control]);
            handler.postDelayed(sSaidSoon[control], 1500L);
        }
    }

    static void failed(String what, Throwable error) {
        Health.caught(error);
        Health.problem(F, what, Health.clean(String.valueOf(error)));
    }

    static boolean mayApply(int control, String value) {
        if (!keep(control)) { forget(control); return false; }
        synchronized (sApplied) {
            if (sLeftAlone[control]) return false;
            long now = android.os.SystemClock.uptimeMillis();
            if (now - sAppliedAt[control] > 2000L) { sAppliedAt[control] = now; sApplied[control] = 0; }
            if (++sApplied[control] > 16) sLeftAlone[control] = true;
        }
        if (sLeftAlone[control]) {
            Health.problem(F, "value kept being taken back", NAMES[control] + " " + value
                    + ": put back 16 times in 2 s and taken back each time, left alone until the camera is reopened");
            return false;
        }
        said(NAMES[control] + " put back: " + value);
        return true;
    }

    static String speed(long shutterNs) {
        if (shutterNs <= 0) return "?";
        double denominator = (double) NANOS_PER_SECOND / (double) shutterNs;
        if (denominator >= 1.5d) return "1/" + Math.round(denominator) + " s";
        return (Math.round(shutterNs / 100_000_000d) / 10d) + " s";
    }
}
