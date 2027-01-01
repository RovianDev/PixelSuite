package io.github.pixelsuite;

import android.content.ContentResolver;
import android.content.Context;
import android.database.ContentObserver;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.SparseArray;
import android.util.SparseIntArray;

import java.lang.ref.WeakReference;
import java.util.ArrayList;

import io.github.libxposed.api.XposedInterface;

final class PixelSteps {
    private PixelSteps() {}

    static final String KEY = PixelKit.PREFIX + "volume_steps"; private static final String HEALTH = "kit_volume_steps", WERE = "pixelsuite_volume_steps_were", STOCK = "ro.config.media_vol_steps", AUDIO = "com.android.server.audio.AudioService";
    private static final int MUSIC = 3;

    static void install(PixelKit.Kit k) {
        Class<?> audio = k.cls(AUDIO), one = k.cls(AUDIO + "$VolumeStreamState"), group = k.cls(AUDIO + "$VolumeGroupState");
        k.methods(audio, "getStreamMaxVolume", 1); k.methods(audio, "onReinitVolumes", 1); k.methods(audio, "getVssForStream", 1); k.methods(audio, "getVolumeGroupForStreamType", 1); k.field(AUDIO, "MAX_STREAM_VOLUME"); k.field(AUDIO, "sVolumeGroupStates"); k.field(AUDIO, "mAudioHandler");
        for (String f : new String[]{"mIndexMax", "mIndexMap"}) { k.field(one.getName(), f); k.field(group.getName(), f); }
    }

    static void early(final ClassLoader cl) {
        final ThreadLocal<Integer> want = new ThreadLocal<Integer>();
        try {
            final Class<?> audio = Xp.findClass(AUDIO, cl); for (java.lang.reflect.Constructor<?> c : audio.getDeclaredConstructors()) Xp.deoptimize(c); final ArrayList<Object> hooks = new ArrayList<Object>();
            Xp.hookAllConstructors(audio, new Xp.Callback() {
                @Override protected void beforeHookedMethod(Xp.Param p) {
                    try { for (Object a : p.args) if (a instanceof Context) { ContentResolver r = ((Context) a).getContentResolver(); int n = chosen(r); louder(r, n); if (n != stock()) want.set(n); break; } } catch (Throwable t) { Health.problem(HEALTH, "Start", String.valueOf(t)); }
                }
                @Override protected void afterHookedMethod(Xp.Param p) { want.remove(); for (Object h : hooks) try { if (h instanceof XposedInterface.HookHandle) ((XposedInterface.HookHandle) h).unhook(); } catch (Throwable t) { Health.caught(t); } }
            });
            hooks.addAll(Xp.hookAllMethods(Class.forName("android.os.SystemProperties"), "getInt", new Xp.Callback() {
                @Override protected void afterHookedMethod(Xp.Param p) { Integer n = want.get(); if (n != null && STOCK.equals(p.args[0])) p.setResult(n); }
            }));
        } catch (Throwable t) { Health.problem(HEALTH, "Start", String.valueOf(t)); }
    }

    static void started() { new Handler(Looper.getMainLooper()).postDelayed(NOW, 6000); }

    private static int sStock;
    private static int stock() { if (sStock == 0) try { sStock = Math.max(1, (Integer) Class.forName("android.os.SystemProperties").getMethod("getInt", String.class, int.class).invoke(null, STOCK, 15)); } catch (Throwable t) { sStock = 15; } return sStock; }
    private static int chosen(ContentResolver r) { int n = Settings.Secure.getInt(r, KEY, 0); return n >= 10 && n <= 100 ? n : stock(); }

    static final Runnable NOW = new Guarded() { @Override void go() throws Throwable {
        final Object audio = Class.forName("android.os.ServiceManager").getMethod("getService", String.class).invoke(null, "audio"); final Handler own = (Handler) Xp.getObjectField(audio, "mAudioHandler");
        own.post(new Runnable() { @Override public void run() { try { change(audio, chosen(PixelKit.sContext.getContentResolver())); Health.solved(HEALTH, "Now"); } catch (Throwable t) { Health.problem(HEALTH, "Now", "The new number of steps only counts after a restart: " + t); } } });
    } };
    private static void change(Object audio, int n) throws Throwable {
        ContentResolver r = PixelKit.sContext.getContentResolver(); int[] most = (int[]) PixelBar.field(audio.getClass(), "MAX_STREAM_VOLUME").get(null); int was = most[MUSIC];
        if (was != n) {
            most[MUSIC] = n; Object music = Xp.callMethod(audio, "getVssForStream", MUSIC);
            synchronized (music) { scale((SparseIntArray) Xp.getObjectField(music, "mIndexMap"), was, n, 10); Xp.setObjectField(music, "mIndexMax", n * 10); }
            Object group = ((SparseArray<?>) PixelBar.field(audio.getClass(), "sVolumeGroupStates").get(null)).get((Integer) Xp.callMethod(audio, "getVolumeGroupForStreamType", MUSIC));
            if (group != null) synchronized (group) { scale((SparseIntArray) Xp.getObjectField(group, "mIndexMap"), was, n, 1); Xp.setObjectField(group, "mIndexMax", n); }
            louder(r, n); Xp.callMethod(audio, "onReinitVolumes", "Pixel Suite steps");
            try { Object dose = Xp.getObjectField(audio, "mSoundDoseHelper"); int safe = (Integer) Xp.getObjectField(dose, "mSafeMediaVolumeIndex"); if (safe > 0) Xp.setObjectField(dose, "mSafeMediaVolumeIndex", Math.max(10, Math.round(safe / 10f * n / was) * 10)); Xp.callMethod(dose, "initSafeMediaVolumeIndex"); } catch (Throwable t) { Health.caught(t); }
            for (String cached : new String[]{"getStreamVolume", "getStreamMaxVolume"}) try { Xp.callStaticMethod(android.media.AudioManager.class, "clearVolumeCache", cached); } catch (Throwable t) { Health.caught(t); }
            Settings.Secure.putInt(r, WERE, n); r.notifyChange(Settings.Secure.getUriFor(WERE), null);
        }
        int now = (Integer) Xp.callMethod(audio, "getStreamMaxVolume", MUSIC); if (now != n) Health.problem(HEALTH, "Steps", "Android still uses " + now + " steps instead of " + n); else Health.solved(HEALTH, "Steps");
    }
    private static void scale(SparseIntArray all, int was, int n, int unit) { for (int i = 0; i < all.size(); i++) { int v = all.valueAt(i); if (v <= 0) continue; all.put(all.keyAt(i), Math.max(1, Math.min(n, Math.round(v / (float) unit * n / was))) * unit); } }

    private static void louder(ContentResolver r, int now) {
        try {
            int were = Settings.Secure.getInt(r, WERE, stock()); if (were == now || were < 1) return;
            for (String on : new String[]{"", "_speaker", "_earpiece", "_headset", "_headphone", "_bt_a2dp", "_bt_a2dp_hp", "_bt_a2dp_spk", "_ble_headset", "_ble_speaker", "_ble_broadcast", "_usb_headset", "_usb_device", "_usb_accessory", "_hearing_aid_out", "_hdmi", "_hmdi_arc", "_hdmi_arc", "_hdmi_earc", "_aux_digital", "_aux_line", "_line", "_spdif", "_digital_dock", "_analog_dock", "_remote_submix"}) {
                int v = Settings.System.getInt(r, "volume_music" + on, -1); if (v < 1) continue; Settings.System.putInt(r, "volume_music" + on, Math.max(1, Math.min(now, Math.round(v * now / (float) were))));
            }
            Settings.Secure.putInt(r, WERE, now);
        } catch (Throwable t) { Health.problem(HEALTH, "Loudness", "The volume couldn't be carried over: " + t); }
    }

    private static WeakReference<Object> sDialog = new WeakReference<Object>(null);
    static void ui(ClassLoader cl) throws Throwable {
        Class<?> c = Class.forName("com.android.systemui.volume.VolumeDialogControllerImpl", false, cl);
        if (Xp.hookAllConstructors(c, new Xp.Callback() { @Override protected void afterHookedMethod(Xp.Param p) { sDialog = new WeakReference<Object>(p.thisObject); } }).isEmpty()) throw new IllegalStateException("the volume slider's controller wasn't found");
        PixelKit.sContext.getContentResolver().registerContentObserver(Settings.Secure.getUriFor(WERE), false, new ContentObserver(new Handler(Looper.getMainLooper())) { @Override public void onChange(boolean self) {
            Object d = sDialog.get(); try { if (d == null) throw new IllegalStateException("the volume slider's controller wasn't seen"); Xp.callMethod(d, "getState"); Health.solved(HEALTH, "Slider"); } catch (Throwable t) { Health.problem(HEALTH, "Slider", "The volume slider still counts the old steps until System UI restarts: " + t); }
        } });
    }
}
