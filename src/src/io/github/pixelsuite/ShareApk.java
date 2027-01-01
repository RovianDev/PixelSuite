package io.github.pixelsuite;

import android.app.Activity;
import android.content.ClipData;
import android.content.ComponentName;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.os.Process;
import android.os.SystemClock;
import android.os.UserHandle;
import android.provider.OpenableColumns;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class ShareApk extends Activity {
    static final String KEY = "pixelsuite_share_apk_menu";
    static final String TAG = "pixelsuite_share_apk";
    private static final String AUTHORITY = Health.APP + ".shareapk";
    private static boolean sPlaced;

    static String target(Object info) {
        try {
            if (info == null || DrawerFolders.isFolder(info)) return null;
            boolean app = LauncherFeatures.type("model.data.AppInfo").isInstance(info);
            if (!app) { Object kind = LauncherFeatures.get(info, "itemType"); if (!(kind instanceof Number) || ((Number) kind).intValue() != 0) return null; }
            Object user = LauncherFeatures.get(info, "user");
            if (user instanceof UserHandle && !Process.myUserHandle().equals(user)) return null;
            ComponentName c = (ComponentName) LauncherFeatures.call(info, "getTargetComponent");
            if (c == null) return null;
            Activity a = LauncherFeatures.activity.get();
            if (a == null) return null;
            ApplicationInfo ai = a.getPackageManager().getApplicationInfo(c.getPackageName(), 0);
            if (ai.sourceDir == null || !new File(ai.sourceDir).canRead()) return null;
            if (!sPlaced) { sPlaced = true; Health.placed(); }
            return c.getPackageName();
        } catch (Throwable t) { return null; }
    }

    static void request(Object info) {
        try {
            Activity a = LauncherFeatures.activity.get();
            String pkg = target(info);
            if (a == null || pkg == null) return;
            a.startActivity(new Intent().setClassName(Health.APP, ShareApk.class.getName()).putExtra("pkg", pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable t) { Health.problem("ShareApk", "open", "Share APK didn't open from the hold menu: " + t); }
    }

    private final Handler main = new Handler(Looper.getMainLooper());
    private BloomCard card;
    private long lastShown;

    private boolean allowed() {
        if (!Feature.on(this, KEY)) return false;
        String from;
        try { from = (String) Activity.class.getMethod("getLaunchedFromPackage").invoke(this); }
        catch (Throwable old) { return true; }
        if (from == null || PrivacyLock.LAUNCHER.equals(from) || getPackageName().equals(from)) return true;
        Health.trace("ShareApk", "refused: asked by " + from + ", not by the Pixel launcher");
        return false;
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        final String pkg = getIntent() == null ? null : getIntent().getStringExtra("pkg");
        if (pkg == null || !allowed()) { BloomCard.finishQuietly(this); return; }
        final PackageManager pm = getPackageManager();
        final ApplicationInfo ai;
        final PackageInfo pi;
        try { ai = pm.getApplicationInfo(pkg, 0); pi = pm.getPackageInfo(pkg, 0); }
        catch (Throwable t) { AppToast.makeText(this, I18n.cs("This app isn't installed"), Toast.LENGTH_SHORT).show(); BloomCard.finishQuietly(this); return; }
        final String label = String.valueOf(pm.getApplicationLabel(ai));
        Drawable icon = null;
        try { icon = pm.getApplicationIcon(ai); } catch (Throwable ignored) { }
        card = BloomCard.show(this, icon, label, I18n.cs("Getting the APK ready…"));
        final Context app = getApplicationContext();
        new Thread(() -> {
            try {
                File dir = new File(app.getCacheDir(), "share");
                clear(dir);
                dir.mkdirs();
                List<File> parts = new ArrayList<File>();
                parts.add(new File(ai.sourceDir));
                if (ai.splitSourceDirs != null) for (String s : ai.splitSourceDirs) parts.add(new File(s));
                String base = safe(label + " " + (pi.versionName == null ? "" : pi.versionName)).trim();
                if (base.isEmpty()) base = pkg;
                long total = 0, done = 0;
                for (File f : parts) total += f.length();
                File out;
                byte[] buf = new byte[1 << 16];
                if (parts.size() == 1) {
                    out = new File(dir, base + ".apk");
                    try (InputStream in = new FileInputStream(parts.get(0)); OutputStream o = new FileOutputStream(out)) {
                        for (int n; (n = in.read(buf)) > 0; ) { o.write(buf, 0, n); done += n; progress(done, total); }
                    }
                } else {
                    out = new File(dir, base + ".apks");
                    try (ZipOutputStream z = new ZipOutputStream(new FileOutputStream(out))) {
                        z.setLevel(0);
                        for (File f : parts) {
                            z.putNextEntry(new ZipEntry(f.getName()));
                            try (InputStream in = new FileInputStream(f)) {
                                for (int n; (n = in.read(buf)) > 0; ) { z.write(buf, 0, n); done += n; progress(done, total); }
                            }
                            z.closeEntry();
                        }
                    }
                }
                final File shared = out;
                final int count = parts.size();
                main.post(() -> { card.setProgress(1000); card.dismiss(() -> {
                    try {
                        Uri uri = Provider.uri(shared);
                        Intent send = new Intent(Intent.ACTION_SEND)
                                .setType(shared.getName().endsWith(".apk") ? "application/vnd.android.package-archive" : "application/octet-stream")
                                .putExtra(Intent.EXTRA_STREAM, uri)
                                .putExtra(Intent.EXTRA_TITLE, shared.getName())
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        send.setClipData(ClipData.newRawUri(shared.getName(), uri));
                        startActivity(Intent.createChooser(send, I18n.cs("Share APK")).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                    } catch (Throwable t) { Health.problem("ShareApk", "share", "The share sheet didn't open: " + t); }
                    BloomCard.finishQuietly(ShareApk.this);
                }); });
            } catch (Throwable t) {
                Health.problem("ShareApk", "pack", "Couldn't get an APK ready: " + t);
                main.post(() -> {
                    AppToast.makeText(app, I18n.cs("Couldn't share this APK"), Toast.LENGTH_LONG).show();
                    card.dismiss(() -> BloomCard.finishQuietly(ShareApk.this));
                });
            }
        }, "PixelSuiteShareApk").start();
    }

    private void progress(long done, long total) {
        long now = SystemClock.uptimeMillis();
        if (total <= 0 || now - lastShown < 50) return;
        lastShown = now;
        final int v = (int) (1000 * done / total);
        main.post(() -> { if (card != null) card.setProgress(v); });
    }

    private static void clear(File dir) {
        File[] old = dir.listFiles();
        if (old != null) for (File f : old) f.delete();
    }

    private static String safe(String s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            b.append(Character.isLetterOrDigit(c) || c == ' ' || c == '.' || c == '_' || c == '-' ? c : ' ');
        }
        return b.toString().replaceAll(" +", " ");
    }

    public static final class Provider extends ContentProvider {
        static Uri uri(File f) {
            return new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath(f.getName()).build();
        }
        private File file(Uri uri) throws FileNotFoundException {
            String name = uri.getLastPathSegment();
            File dir = new File(getContext().getCacheDir(), "share");
            File f = name == null ? null : new File(dir, name);
            if (f == null || name.contains("/") || name.contains("..") || !f.isFile()) throw new FileNotFoundException();
            return f;
        }
        @Override public boolean onCreate() { return true; }
        @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
            if (mode != null && !mode.equals("r")) throw new FileNotFoundException();
            return ParcelFileDescriptor.open(file(uri), ParcelFileDescriptor.MODE_READ_ONLY);
        }
        @Override public String getType(Uri uri) {
            String n = uri.getLastPathSegment();
            return n != null && n.endsWith(".apk") ? "application/vnd.android.package-archive" : "application/octet-stream";
        }
        @Override public Cursor query(Uri uri, String[] projection, String selection, String[] args, String sort) {
            MatrixCursor out = new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
            try { File f = file(uri); out.addRow(new Object[]{f.getName(), f.length()}); } catch (Throwable ignored) { }
            return out;
        }
        @Override public Uri insert(Uri uri, ContentValues values) { return null; }
        @Override public int delete(Uri uri, String selection, String[] args) { return 0; }
        @Override public int update(Uri uri, ContentValues values, String selection, String[] args) { return 0; }
    }
}
