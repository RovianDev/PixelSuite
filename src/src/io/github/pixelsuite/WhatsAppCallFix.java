package io.github.pixelsuite;

import android.app.Activity;
import android.content.ContentProviderClient;
import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.database.CursorWrapper;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteException;
import android.net.Uri;
import android.os.SystemClock;
import android.provider.ContactsContract;

import java.io.File;
import java.nio.file.Files;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

final class WhatsAppCallFix {
    private WhatsAppCallFix() {}

    private static final String FEATURE = "WhatsAppCallFix";
    private static final long GRACE_MS = 5000L;
    private static final Map<Activity, Boolean> sLanding = Collections.synchronizedMap(new WeakHashMap<Activity, Boolean>());
    private static volatile long sLastLandingAt;

    private static final String SQL_CANONICAL =
            "SELECT _id FROM wa_contacts WHERE jid = ? AND is_whatsapp_user = 1 "
                    + "ORDER BY CASE WHEN (raw_contact_id >= 1 OR raw_contact_id IN (-2, -3, -5, -6, -7)) "
                    + "AND ((number IS NOT NULL AND length(number) BETWEEN 5 AND 20) OR raw_contact_id IN (-3, -5, -7)) "
                    + "THEN 0 ELSE 1 END, _id ASC LIMIT 1";
    private static final String SQL_FALLBACK =
            "SELECT _id FROM wa_contacts WHERE jid = ? AND is_whatsapp_user = 1 ORDER BY _id ASC LIMIT 1";

    static void install(ClassLoader cl) {
        int onCreateHooks = Xp.hookAllMethods(Activity.class, "onCreate", new Xp.Callback() {
            @Override protected void beforeHookedMethod(Xp.Param p) {
                try {
                    if (p.thisObject instanceof Activity) {
                        Activity a = (Activity) p.thisObject;
                        if (isLanding(a)) {
                            sLanding.put(a, Boolean.TRUE);
                            sLastLandingAt = SystemClock.uptimeMillis();
                        }
                    }
                } catch (Throwable t) {
                    Health.caught(t);
                }
            }
        }).size();

        int onDestroyHooks = Xp.hookAllMethods(Activity.class, "onDestroy", new Xp.Callback() {
            @Override protected void afterHookedMethod(Xp.Param p) {
                try {
                    if (p.thisObject instanceof Activity) {
                        Activity a = (Activity) p.thisObject;
                        if (isLanding(a)) {
                            sLanding.remove(a);
                            sLastLandingAt = SystemClock.uptimeMillis();
                        }
                    }
                } catch (Throwable t) {
                    Health.caught(t);
                }
            }
        }).size();

        Xp.Callback queryCb = new Xp.Callback() {
            @Override protected void afterHookedMethod(Xp.Param p) {
                try {
                    if (!isActive()) return;
                    Object res = p.getResult();
                    if (!(res instanceof Cursor) || res instanceof Sync2Cursor) return;
                    if (p.args == null || p.args.length == 0 || !(p.args[0] instanceof Uri)) return;
                    Uri uri = (Uri) p.args[0];
                    if (!isRawContactsUri(uri)) return;
                    String[] proj = p.args.length > 1 && p.args[1] instanceof String[] ? (String[]) p.args[1] : null;
                    if (proj != null && !wantsSync2(proj)) return;
                    p.setResult(new Sync2Cursor((Cursor) res));
                } catch (Throwable t) {
                    Health.caught(t);
                }
            }
        };

        int resolverHooks = Xp.hookAllMethods(ContentResolver.class, "query", queryCb).size();
        int clientHooks = Xp.hookAllMethods(ContentProviderClient.class, "query", queryCb).size();

        if (onCreateHooks == 0 || onDestroyHooks == 0) {
            Health.problem(FEATURE, "Activity", "Could not hook WhatsApp call landing activity lifecycle");
        }
        if (resolverHooks == 0 && clientHooks == 0) {
            Health.problem(FEATURE, "Query", "Could not hook Contacts query for WhatsApp dialer calls");
        }
    }

    private static boolean isLanding(Activity a) {
        String name = a.getClass().getName();
        return name.endsWith(".CallContactLandingActivity") || name.endsWith(".ProfileActivity");
    }

    private static boolean isActive() {
        if (!sLanding.isEmpty()) return true;
        long last = sLastLandingAt;
        return last != 0L && (SystemClock.uptimeMillis() - last) < GRACE_MS;
    }

    private static boolean isRawContactsUri(Uri uri) {
        if (!ContactsContract.AUTHORITY.equals(uri.getAuthority())) return false;
        String path = uri.getPath();
        return path != null && (path.equals("/raw_contacts") || path.startsWith("/raw_contacts/"));
    }

    private static boolean wantsSync2(String[] proj) {
        boolean hasSync1 = false;
        boolean hasSync2 = false;
        for (String col : proj) {
            if ("sync1".equals(col)) hasSync1 = true;
            else if ("sync2".equals(col)) hasSync2 = true;
        }
        return hasSync1 && hasSync2;
    }

    private static boolean isWhatsAppAccount(String accountType) {
        if (accountType == null) return false;
        for (String pkg : DoNotAnnoyWhatsApp.APPS) {
            if (pkg.equals(accountType)) return true;
        }
        return false;
    }

    private static Context app() {
        try {
            return (Context) Class.forName("android.app.ActivityThread").getMethod("currentApplication").invoke(null);
        } catch (Throwable t) {
            Health.caught(t);
            return null;
        }
    }

    private static File waDbFile(Context c) {
        File dir = c.getFilesDir().getParentFile();
        if (dir == null) return null;
        try {
            File sw = new File(dir, "app_account_switching/active_account");
            if (sw.exists()) {
                String active = new String(Files.readAllBytes(sw.toPath()), "UTF-8").trim();
                if (!active.isEmpty()) {
                    File alt = new File(dir, "accounts/" + active);
                    if (alt.isDirectory()) dir = alt;
                }
            }
        } catch (Throwable t) {
            Health.caught(t);
        }
        return new File(dir, "databases/wa.db");
    }

    private static long canonicalContactId(String jid) {
        Context c = app();
        if (c == null) return -1L;
        File dbFile = waDbFile(c);
        if (dbFile == null || !dbFile.exists()) {
            Health.problem(FEATURE, "Database", "WhatsApp wa.db was not found");
            return -1L;
        }
        SQLiteDatabase db = null;
        try {
            db = SQLiteDatabase.openDatabase(
                    dbFile.getPath(),
                    null,
                    SQLiteDatabase.OPEN_READONLY | SQLiteDatabase.NO_LOCALIZED_COLLATORS);
            long id = queryOneLong(db, SQL_CANONICAL, jid);
            if (id <= 0L) id = queryOneLong(db, SQL_FALLBACK, jid);
            return id;
        } catch (Throwable t) {
            Health.caught(t);
            return -1L;
        } finally {
            if (db != null) {
                try { db.close(); } catch (Throwable ignored) { }
            }
        }
    }

    private static long queryOneLong(SQLiteDatabase db, String sql, String arg) {
        Cursor q = null;
        try {
            q = db.rawQuery(sql, new String[]{arg});
            if (q != null && q.moveToFirst() && !q.isNull(0)) return q.getLong(0);
            return -1L;
        } catch (SQLiteException e) {
            if (SQL_FALLBACK.equals(sql)) Health.caught(e);
            return -1L;
        } finally {
            if (q != null) {
                try { q.close(); } catch (Throwable ignored) { }
            }
        }
    }

    private static final class Sync2Cursor extends CursorWrapper {
        private final int mSync2Col;
        private final int mSync1Col;
        private final int mAccountTypeCol;
        private final int mDeletedCol;
        private int mCachedPos = Integer.MIN_VALUE;
        private String mCachedSync2;
        private long mCachedSync2Long = -1L;
        private boolean mHasOverride;

        Sync2Cursor(Cursor cursor) {
            super(cursor);
            mSync2Col = cursor.getColumnIndex("sync2");
            mSync1Col = cursor.getColumnIndex("sync1");
            mAccountTypeCol = cursor.getColumnIndex("account_type");
            mDeletedCol = cursor.getColumnIndex("deleted");
        }

        private void resolveIfNeeded() {
            int pos = getPosition();
            if (pos == mCachedPos) return;
            mCachedPos = pos;
            mHasOverride = false;
            mCachedSync2 = null;
            mCachedSync2Long = -1L;
            if (pos < 0 || mSync2Col < 0 || mSync1Col < 0) return;
            try {
                if (mDeletedCol >= 0 && (super.isNull(mDeletedCol) || super.getInt(mDeletedCol) != 0)) return;
                if (mAccountTypeCol >= 0 && !isWhatsAppAccount(super.getString(mAccountTypeCol))) return;
                String jid = super.isNull(mSync1Col) ? null : super.getString(mSync1Col);
                if (jid == null || !jid.endsWith("@s.whatsapp.net")) return;
                String rawSync2 = super.isNull(mSync2Col) ? null : super.getString(mSync2Col);
                long canonical = canonicalContactId(jid);
                if (canonical <= 0L) return;
                String canonicalStr = String.valueOf(canonical);
                if (!canonicalStr.equals(rawSync2)) {
                    mHasOverride = true;
                    mCachedSync2 = canonicalStr;
                    mCachedSync2Long = canonical;
                }
            } catch (Throwable t) {
                Health.caught(t);
            }
        }

        @Override
        public boolean isNull(int columnIndex) {
            if (columnIndex == mSync2Col) {
                resolveIfNeeded();
                if (mHasOverride) return false;
            }
            return super.isNull(columnIndex);
        }

        @Override
        public String getString(int columnIndex) {
            if (columnIndex == mSync2Col) {
                resolveIfNeeded();
                if (mHasOverride) return mCachedSync2;
            }
            return super.getString(columnIndex);
        }

        @Override
        public long getLong(int columnIndex) {
            if (columnIndex == mSync2Col) {
                resolveIfNeeded();
                if (mHasOverride) return mCachedSync2Long;
            }
            return super.getLong(columnIndex);
        }
    }
}
