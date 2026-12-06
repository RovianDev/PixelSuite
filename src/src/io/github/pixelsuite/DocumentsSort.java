package io.github.pixelsuite;

import android.content.Context;
import android.util.SparseArray;

final class DocumentsSort {
    static final String GOOGLE = "com.google.android.documentsui";
    static final String AOSP = "com.android.documentsui";
    private static final Feature.Cached sOn = new Feature.Cached(Feature.FILES_SORT);
    private static volatile Context sContext;
    private static int sResourceDateId = -1;
    private static boolean sNoDateField, sNoUserSpecified;

    private DocumentsSort() {}

    static void install(ClassLoader cl) {
        Safe.run(() -> FolderSpeed.installFiles(cl));
        try {
            Class<?> model = Xp.findClass("com.android.documentsui.sorting.SortModel", cl);
            if (model == null) return;
            Xp.hookAllConstructors(model, new Xp.Callback() {
                @Override
                protected void afterHookedMethod(Xp.Param p) {
                    try { if (active()) once(p.thisObject); }
                    catch (Throwable error) { android.util.Log.w("PixelSuite", "files newest first", error); }
                }
            });
        } catch (Throwable error) { Health.caught(error); }
    }

    private static final java.util.Map<Object, Boolean> sDone = java.util.Collections.synchronizedMap(new java.util.WeakHashMap<Object, Boolean>());

    private static void once(Object model) throws Exception {
        if (sDone.containsKey(model)) return;
        SparseArray<?> dims = (SparseArray<?>) Xp.getObjectField(model, "mDimensions");
        if (dims == null || dims.size() == 0) return;
        sDone.put(model, Boolean.TRUE);
        try { if (Boolean.TRUE.equals(Xp.getObjectField(model, "mIsUserSpecified"))) return; } catch (Throwable ignored) { }
        Object date = dateOf(model, dims);
        if (date == null) return;
        int id; try { id = ((Number) Xp.callMethod(date, "getId")).intValue(); } catch (Throwable t) { id = ((Number) Xp.getObjectField(date, "mId")).intValue(); }
        try { Xp.callMethod(model, "sortByUser", id, 2); return; }
        catch (Throwable older) { }
        newestFirst(model);
    }

    private static Object dateOf(Object model, SparseArray<?> dimensions) {
        Context c = context(); if (c == null) return null;
        int dateId = 0;
        if (!sNoDateField) try { dateId = ((Number) Xp.getObjectField(model, "SORT_DIMENSION_ID_DATE")).intValue(); } catch (Throwable older) { if (missingField(older)) sNoDateField = true; }
        if (dateId == 0) {
            if (sResourceDateId < 0) {
                int id = c.getResources().getIdentifier("date", "id", c.getPackageName());
                if (id == 0) id = c.getResources().getIdentifier("date", "id", AOSP);
                sResourceDateId = id;
            }
            dateId = sResourceDateId;
        }
        Object date = dateId == 0 ? null : dimensions.get(dateId);
        for (int i = 0; i < dimensions.size() && date == null; i++) {
            Object d = dimensions.valueAt(i);
            try {
                int label = ((Number) Xp.getObjectField(d, "mLabelId")).intValue();
                String name = c.getResources().getResourceEntryName(label);
                if (name.contains("date") || name.contains("modified")) date = d;
            } catch (Throwable ignored) { }
        }
        return date;
    }

    private static boolean active() {
        Context c = context();
        return c != null && sOn.on(c);
    }

    static void newestFirst(Object model) throws Exception {
        Context c = context(); if (c == null) return;
        int dateId=0;
        if(!sNoDateField)try{dateId=((Number)Xp.getObjectField(model,"SORT_DIMENSION_ID_DATE")).intValue();}catch(Throwable older){if(missingField(older))sNoDateField=true;}
        if(dateId==0){
            if(sResourceDateId<0){
                int id = c.getResources().getIdentifier("date", "id", c.getPackageName());
                if (id == 0) id = c.getResources().getIdentifier("date", "id", AOSP);
                sResourceDateId = id;
            }
            dateId = sResourceDateId;
        }
        SparseArray<?> dimensions = (SparseArray<?>) Xp.getObjectField(model, "mDimensions");
        Object date = dateId == 0 ? null : dimensions.get(dateId);
        if (date == null) {
            for (int i = 0; i < dimensions.size() && date == null; i++) {
                Object d = dimensions.valueAt(i);
                try {
                    int label = ((Number) Xp.getObjectField(d, "mLabelId")).intValue();
                    String name = c.getResources().getResourceEntryName(label);
                    if (name.contains("date") || name.contains("modified")) date = d;
                } catch (Throwable ignored) { }
            }
        }
        if (date == null) {
            return;
        }
        if (!sNoUserSpecified) try { Xp.setObjectField(model, "mIsUserSpecified", true); } catch (Throwable older) { if (missingField(older)) sNoUserSpecified = true; }
        Object current = Xp.getObjectField(model, "mSortedDimension");
        if (current == date && ((Number) Xp.getObjectField(date, "mSortDirection")).intValue() == 2) return;
        for (int i = 0; i < dimensions.size(); i++) {
            Object d = dimensions.valueAt(i);
            if (d != date) Xp.setObjectField(d, "mSortDirection", 0);
        }
        Xp.setObjectField(date, "mSortDirection", 2);
        Xp.setObjectField(model, "mSortedDimension", date);
    }

    private static boolean missingField(Throwable t) {
        return t instanceof NoSuchFieldException || t.getCause() instanceof NoSuchFieldException;
    }

    private static Context context() {
        if (sContext == null) {
            try {
                Object app = Xp.callStaticMethod(Class.forName("android.app.ActivityThread"), "currentApplication");
                if (app instanceof Context) sContext = (Context) app;
            } catch (Throwable ignored) { }
        }
        return sContext;
    }
}
