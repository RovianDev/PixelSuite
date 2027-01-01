package io.github.pixelsuite;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.IBinder;

public final class PatronWait extends Service {
    static void begin(final Context c) {
        try { c.startService(new Intent(c, PatronWait.class)); } catch (Throwable t) { Health.trace("PatronAccess", "waits without its service: " + t); }
        new Thread(new Runnable() { public void run() { Root.run("cmd deviceidle tempwhitelist -d 600000 " + c.getPackageName()); } }, "patron-wait").start();
    }
    static void end(Context c) { try { c.stopService(new Intent(c, PatronWait.class)); } catch (Throwable ignored) { } }
    @Override public IBinder onBind(Intent i) { return null; }
    @Override public int onStartCommand(Intent i, int flags, int id) { return START_NOT_STICKY; }
}
