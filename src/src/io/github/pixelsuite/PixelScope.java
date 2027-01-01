package io.github.pixelsuite;

import android.content.Context;
import android.content.SharedPreferences;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Binder;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.Parcel;
import android.provider.Settings;

import java.util.ArrayList;
import java.util.List;

final class PixelScope {
    private PixelScope() {}
    private static final String DESCRIPTOR = "io.github.libxposed.service.IXposedService";
    private static final int GET_API_VERSION = IBinder.FIRST_CALL_TRANSACTION + 1, GET_SCOPE = IBinder.FIRST_CALL_TRANSACTION + 10,
            REQUEST_SCOPE = IBinder.FIRST_CALL_TRANSACTION + 11, APPROVED = IBinder.FIRST_CALL_TRANSACTION + 1, FAILED = IBinder.FIRST_CALL_TRANSACTION + 2;
    private static volatile IBinder sService;
    private static volatile Binder sAnswer;
    private static boolean sWatching;

    static void onService(Context c, IBinder service) { if (service == null) return; sService = service; final Context app = c.getApplicationContext(); new Thread(() -> check(app, null), "PixelScope").start(); }

    static synchronized void watch(Context c) {
        if (sWatching) return;
        sWatching = true;
        final Context app = c.getApplicationContext();
        app.getContentResolver().registerContentObserver(Settings.Secure.CONTENT_URI, true, new ContentObserver(new Handler(Looper.getMainLooper())) {
            @Override public void onChange(boolean self, Uri uri) {
                final String key = uri == null ? null : uri.getLastPathSegment(); if (AutoPairs.KEY.equals(key)) { new Thread(() -> check(app, AutoPairs.tube(app) ? TubeShorts.APP : null), "PixelScope").start(); return; }
                PixelKit.Option o = PixelKit.owns(key) ? PixelKit.get(key) : null;
                if (o != null && java.util.Arrays.asList(PixelKitList.ASKED).contains(o.process)) new Thread(() -> check(app, on(app, o.key) ? o.process : null), "PixelScope").start();
            }
        });
    }

    static List<String> have() { IBinder s = sService; if (s == null) return null; try { return number(s, GET_API_VERSION) < 101 ? null : scope(s); } catch (Throwable t) { Health.caught(t); return null; } }

    static void ask(final Context c) { new Thread(() -> check(c.getApplicationContext(), "again"), "PixelScope").start(); }

    private static boolean on(Context c, String key) {
        String v = Settings.Secure.getString(c.getContentResolver(), key);
        return v != null && !v.isEmpty() && !"0".equals(v);
    }

    private static boolean installed(Context c, String app) { try { return c.getPackageManager().getApplicationInfo(app, 0).enabled; } catch (Throwable absent) { return false; } }

    private static synchronized void check(final Context c, String now) {
        IBinder service = sService;
        if (service == null) return;
        try {
            if (number(service, GET_API_VERSION) < 101) return;
            List<String> have = scope(service);
            ArrayList<String> missing = new ArrayList<String>();
            StoreLock.look(c);
            boolean patched = on(c, TubeShorts.KEY) && !have.contains(TubeShorts.APP) && (TubeShorts.patched() || !installed(c, TubeShorts.APP));
            if (patched) TubeShorts.verify(c);
            for (PixelKit.Option o : PixelKit.options().values())
                if (!(patched && TubeShorts.KEY.equals(o.key)) && java.util.Arrays.asList(PixelKitList.ASKED).contains(o.process) && !have.contains(o.process) && (AutoMaps.KEY.equals(o.key) ? AutoMaps.wanted(c) : on(c, o.key))) {
                    if (!missing.contains(o.process)) missing.add(o.process);
                    Health.problem(PixelKit.health(o), "LSPosed", "Waiting for your approval in LSPosed's notification");
                } else Health.solved(PixelKit.health(o), "LSPosed");
            if (AutoPairs.tube(c) && installed(c, TubeShorts.APP) && !have.contains(TubeShorts.APP)) { if (!missing.contains(TubeShorts.APP)) missing.add(TubeShorts.APP); Health.problem(AutoPairs.HEALTH, "YouTube", "Waiting for your approval in LSPosed's notification"); } else Health.solved(AutoPairs.HEALTH, "YouTube");
            SharedPreferences p = c.getSharedPreferences("kit_scope", Context.MODE_PRIVATE);

            String key = String.join(",", missing) + "@" + Settings.Global.getInt(c.getContentResolver(), "boot_count", 0);
            if (missing.isEmpty() || now == null && key.equals(p.getString("asked", ""))) return;
            p.edit().putString("asked", key).apply();
            sAnswer = new Binder() {
                @Override protected boolean onTransact(int code, Parcel data, Parcel reply, int flags) throws android.os.RemoteException {
                    if (code == APPROVED) { sAnswer = null; new Thread(() -> { restart(missing); check(c, null); AutoSetup.look(); }, "PixelScope").start(); return true; }
                    if (code == FAILED) { sAnswer = null; return true; }
                    return super.onTransact(code, data, reply, flags);
                }
            };
            Parcel data = Parcel.obtain();
            try { data.writeInterfaceToken(DESCRIPTOR); data.writeStringList(missing); data.writeStrongBinder(sAnswer); service.transact(REQUEST_SCOPE, data, null, IBinder.FLAG_ONEWAY); }
            finally { data.recycle(); }
            new Handler(Looper.getMainLooper()).post(() -> AppToast.makeText(c, I18n.cs("Approve it in LSPosed's notification"), 1).show());
        } catch (Throwable t) { Health.caught(t); }
    }

    private static void restart(List<String> apps) {
        StringBuilder s = new StringBuilder("sleep 1; ");
        for (String a : apps) s.append("am force-stop " + a + "; ");
        try { Root.run(s.toString()); } catch (Throwable t) { Health.caught(t); }
    }

    private static int number(IBinder binder, int code) throws Exception {
        Parcel data = Parcel.obtain(), reply = Parcel.obtain();
        try { data.writeInterfaceToken(DESCRIPTOR); binder.transact(code, data, reply, 0); reply.readException(); return reply.readInt(); }
        finally { data.recycle(); reply.recycle(); }
    }
    private static List<String> scope(IBinder binder) throws Exception {
        Parcel data = Parcel.obtain(), reply = Parcel.obtain();
        try { data.writeInterfaceToken(DESCRIPTOR); binder.transact(GET_SCOPE, data, reply, 0); reply.readException(); List<String> l = reply.createStringArrayList(); return l == null ? new ArrayList<String>() : l; }
        finally { data.recycle(); reply.recycle(); }
    }
}
