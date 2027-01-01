package io.github.pixelsuite;

import android.app.Activity;
import android.view.View;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class HomeFolderApps {
    private HomeFolderApps() {}

    static void choose(final Object folder) {
        final Activity a = LauncherFeatures.activity.get(); if (a == null) return;
        final Object info = LauncherFeatures.get(folder, "mInfo");
        final List<Object> contents = new ArrayList<Object>((List<?>) LauncherFeatures.get(info, "contents"));
        Set<String> inFolder = new HashSet<String>();
        for (Object item : contents) { String key = appKey(item); if (key != null) inFolder.add(key); }
        final List<Object> apps = LauncherFeatures.apps();
        final Set<String> offered=new HashSet<String>();
        for(Object app:apps){String key=LauncherFeatures.identity(app);if(key!=null)offered.add(key);}
        AppPicker.show(a, "Add apps", apps, inFolder, 2, new AppPicker.Save() {
            public boolean save(List<String> chosen) {
                List<Object> now = new ArrayList<Object>((List<?>) LauncherFeatures.get(info, "contents"));
                int others = 0; Set<String> present = new HashSet<String>();
                for (Object item : now) { String key = appKey(item); if (key == null||!offered.contains(key)) others++; else present.add(key); }
                if (others + chosen.size() < 2) return false;
                try {
                    verifyBindings();
                    List<Object> added = new ArrayList<Object>();
                    for (String key : chosen) if (!present.contains(key)) {
                        Object app = find(apps, key); if (app == null) return false;
                        Object item = LauncherFeatures.workspaceItem(app, a);
                        added.add(item);
                    }
                    for(Object item:added)add(folder,info,item);
                    List<Object> removed=new ArrayList<Object>();
                    for (Object item : now) { String key = appKey(item); if (key != null && offered.contains(key) && !chosen.contains(key)) removed.add(item); }
                    if(!removed.isEmpty())remove(a,folder,removed);
                    Object icon = LauncherFeatures.get(folder, "mFolderIcon");
                    try { LauncherFeatures.call(icon, "updatePreviewItems", false); ((View) icon).invalidate(); } catch (Throwable ignored) { }
                    LauncherFeatures.refresh();
                    ((View) folder).post(new Runnable() { public void run() {
                        try { LauncherFeatures.call(folder, "animateOpen", 0, new ArrayList<Object>((List<?>) LauncherFeatures.get(info, "contents"))); } catch (Throwable ignored) { }
                    }});
                    return true;
                } catch (Throwable error) { return false; }
            }
        });
    }

    static String appKey(Object item) {
        if(LauncherFeatures.privateItem(item))return null;
        try { if (((Number) LauncherFeatures.get(item, "itemType")).intValue() != 0) return null; } catch (Throwable t) { return null; }
        return LauncherFeatures.identity(item);
    }

    static Object find(List<Object> apps, String key) {
        for (Object app : apps) if (key.equals(LauncherFeatures.identity(app))) return app;
        return null;
    }

    static void add(Object folder, Object info, Object item) {
        LauncherFeatures.call(folder,"addFolderContent",item,((List<?>)LauncherFeatures.get(info,"contents")).size(),false);
    }
    static void verifyBindings()throws Exception {
        Class<?> item=LauncherFeatures.type("model.data.ItemInfo"),folder=LauncherFeatures.type("folder.Folder");
        Class<?> array=java.lang.reflect.Array.newInstance(item,0).getClass();
        folder.getMethod("addFolderContent",item,int.class,boolean.class);folder.getMethod("removeFolderContent",boolean.class,array);
        folder.getMethod("updateItemLocationsInDatabaseBatch",boolean.class);
        if(direct()!=null)return;Class<?> callback=callbackType();callback.getMethod("invoke",Object.class);
        try { LauncherFeatures.type("model.TransactionContext").getMethod("deleteItemsFromDatabase",String.class,List.class); }
        catch (Throwable olderLauncher) { }
    }
    static Class<?> callbackType()throws Exception{
        for(java.lang.reflect.Method m:LauncherFeatures.type("model.ModelWriter").getMethods())
            if(m.getName().equals("execute")&&m.getParameterTypes().length==1&&m.getParameterTypes()[0].isInterface())return m.getParameterTypes()[0];
        throw new NoSuchMethodException("ModelWriter.execute(block)");
    }
    static Object unit(){
        try{return Class.forName("kotlin.Unit",false,LauncherFeatures.loader).getField("INSTANCE").get(null);}catch(Throwable renamed){}
        try{Object u=Xp.findClass("oa.i",LauncherFeatures.loader).getField("a").get(null);if(u!=null&&"kotlin.Unit".equals(u.toString()))return u;}catch(Throwable otherBuild){}
        return null;
    }

    private static java.lang.reflect.Method direct()throws Exception{
        for(java.lang.reflect.Method m:LauncherFeatures.type("model.ModelWriter").getMethods())if(m.getName().equals("execute")&&m.getParameterTypes().length==1&&m.getParameterTypes()[0].isInterface())return null;
        for(java.lang.reflect.Method m:LauncherFeatures.type("model.ModelWriter").getMethods()){
            Class<?>[]t=m.getParameterTypes();
            if(m.getName().equals("deleteItemsFromDatabase")&&t.length==2&&(t[0].isAssignableFrom(ArrayList.class)&&t[1]==String.class||t[1].isAssignableFrom(ArrayList.class)&&t[0]==String.class))return m;
        }
        return null;
    }
    static void remove(Activity a,Object folder,final List<Object> items)throws Exception {
        final java.lang.reflect.Method older=direct();
        if(older!=null){
            Object array=java.lang.reflect.Array.newInstance(LauncherFeatures.type("model.data.ItemInfo"),items.size());
            for(int i=0;i<items.size();i++)java.lang.reflect.Array.set(array,i,items.get(i));
            LauncherFeatures.call(folder,"removeFolderContent",false,array);
            ArrayList<Object> gone=new ArrayList<Object>(items);String why="Pixel Suite: removed in Add apps";
            Object writer=LauncherFeatures.call(a,"getModelWriter");
            if(older.getParameterTypes()[0]==String.class)older.invoke(writer,why,gone);else older.invoke(writer,gone,why);
            LauncherFeatures.call(folder,"updateItemLocationsInDatabaseBatch",false);
            return;
        }
        final Object unit=unit();
        Class<?> callback=callbackType();
        Object block=java.lang.reflect.Proxy.newProxyInstance(LauncherFeatures.loader,new Class<?>[]{callback},new java.lang.reflect.InvocationHandler(){
            public Object invoke(Object proxy,java.lang.reflect.Method method,Object[] args){
                if(method.getName().equals("invoke")){LauncherFeatures.call(args[0],"deleteItemsFromDatabase","Pixel Suite: removed in Add apps",items);return unit;}
                if(method.getName().equals("toString"))return "PixelSuiteFolderEdit";
                if(method.getName().equals("hashCode"))return System.identityHashCode(proxy);
                if(method.getName().equals("equals"))return proxy==args[0];return null;
            }
        });
        Object array=java.lang.reflect.Array.newInstance(LauncherFeatures.type("model.data.ItemInfo"),items.size());
        for(int i=0;i<items.size();i++)java.lang.reflect.Array.set(array,i,items.get(i));
        LauncherFeatures.call(folder,"removeFolderContent",false,array);
        LauncherFeatures.call(LauncherFeatures.call(a,"getModelWriter"),"execute",block);
        LauncherFeatures.call(folder,"updateItemLocationsInDatabaseBatch",false);
    }
}
