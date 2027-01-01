package io.github.pixelsuite;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Region;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Map;
import java.util.WeakHashMap;

final class BackdropSurface extends GradientDrawable {
    final Context context;
    boolean failed;
    boolean allowed;
    int night,radiusPx;
    WeakReference<View> host=new WeakReference<View>(null);
    Object node;
    Drawable region;Object regionRoot;
    final RectF lastFrame=new RectF(),requestedFrame=new RectF();float lastAlpha=-1f,requestedAlpha=-1f;
    ViewTreeObserver.OnPreDrawListener preDraw;
    java.util.List<RectF> cardRects;Path cardPath;float cardRadius;
    final java.util.List<Drawable> cardRegions=new ArrayList<Drawable>();Object cardRegionsRoot;

    void cards(java.util.List<RectF> rects,float radius){
        if(rects!=null&&cardRects!=null&&radius==cardRadius&&rects.equals(cardRects))return;
        cardRadius=radius;
        if(rects==null){cardRects=null;cardPath=null;invalidateSelf();return;}
        if(rects.isEmpty()){cardRects=new ArrayList<RectF>();cardPath=new Path();invalidateSelf();return;}
        cardRects=new ArrayList<RectF>(rects);
        Path p=new Path();
        for(RectF r:cardRects){float rr=Math.max(0f,Math.min(radius,Math.min(r.width(),r.height())/2f));p.addRoundRect(r,rr,rr,Path.Direction.CW);}
        cardPath=p;invalidateSelf();
    }

    float bridge;private float shownFor=-1f;private java.util.List<RectF> shownFrom,shownRects;private Path shownPath;private float[][] shownRadii;private boolean allBridged;
    void bridge(float b){b=Math.max(0f,Math.min(1f,b));if(b==bridge)return;bridge=b;invalidateSelf();}
    java.util.List<RectF> shownRects(){shown();return shownRects;}
    Path shownPath(){shown();return shownPath;}
    private void shown(){
        if(cardRects==null||bridge<=0f){shownRects=cardRects;shownPath=cardPath;shownRadii=null;allBridged=false;shownFor=-1f;shownFrom=null;return;}
        if(shownFor==bridge&&shownFrom==cardRects&&shownPath!=null)return;
        int n=cardRects.size();
        java.util.List<RectF> out=new ArrayList<RectF>(n);float[][] radii=new float[n][];
        for(int i=0;i<n;i++){RectF r=cardRects.get(i);out.add(new RectF(r));float rr=Math.max(0f,Math.min(cardRadius,Math.min(r.width(),r.height())/2f));radii[i]=new float[]{rr,rr,rr,rr,rr,rr,rr,rr};}
        Integer[] order=new Integer[n];for(int i=0;i<n;i++)order[i]=i;
        final java.util.List<RectF> src=cardRects;
        java.util.Arrays.sort(order,new java.util.Comparator<Integer>(){public int compare(Integer a,Integer b){return Float.compare(src.get(a).top,src.get(b).top);}});
        float maxGap=24f*context.getResources().getDisplayMetrics().density;boolean all=n>1;
        for(int k=0;k+1<n;k++){
            int a=order[k],b=order[k+1];RectF ra=src.get(a),rb=src.get(b);
            float gap=rb.top-ra.bottom;
            if(ra.left>=rb.right||rb.left>=ra.right||gap>maxGap){all=false;continue;}
            float half=Math.max(0f,gap)*bridge/2f+(bridge>=1f?0.5f:0f);
            out.get(a).bottom=ra.bottom+half;out.get(b).top=rb.top-half;
            float keep=1f-bridge;
            radii[a][4]*=keep;radii[a][5]*=keep;radii[a][6]*=keep;radii[a][7]*=keep;
            radii[b][0]*=keep;radii[b][1]*=keep;radii[b][2]*=keep;radii[b][3]*=keep;
        }
        Path p=new Path();for(int i=0;i<n;i++)p.addRoundRect(out.get(i),radii[i],Path.Direction.CW);
        shownRects=out;shownPath=p;shownRadii=radii;allBridged=all;shownFor=bridge;shownFrom=cardRects;
    }

    @Override public void getOutline(Outline outline){
        super.getOutline(outline);
        if(cardPath!=null){
            if(!sNoShadeTraced&&outline.getAlpha()>0f){sNoShadeTraced=true;Health.trace("ComposeMenu","menu: the menu with separate cards casts no shade of its own (its outline would have cast one at "+outline.getAlpha()+")");}
            outline.setAlpha(0f);
        }
    }
    private static boolean sNoShadeTraced;
    private android.view.ViewOutlineProvider seenProvider;

    static final class NoShade extends android.view.ViewOutlineProvider{
        final android.view.ViewOutlineProvider inner;NoShade(android.view.ViewOutlineProvider inner){this.inner=inner;}
        @Override public void getOutline(View v,Outline o){
            inner.getOutline(v,o);
            Drawable bg=v.getBackground();
            if(bg instanceof BackdropSurface&&((BackdropSurface)bg).cardPath!=null)o.setAlpha(0f);
        }
    }
    private static int sShade;

    private void noShade(View view){
        try{
            android.view.ViewOutlineProvider p=view.getOutlineProvider();
            if(p==seenProvider)return;
            if(p!=null&&p!=android.view.ViewOutlineProvider.BACKGROUND&&!(p instanceof NoShade)){
                Outline o=new Outline();p.getOutline(view,o);
                if(o.getAlpha()>0f){p=new NoShade(p);view.setOutlineProvider(p);Health.trace("ComposeMenu","menu: the menu's own outline would cast a shade through the gaps between its cards; it casts none now");}
            }
            seenProvider=p;
            view.invalidateOutline();
            if(p!=null&&view.getZ()>0f){
                Outline o=new Outline();p.getOutline(view,o);
                if(o.getAlpha()>0f){sShade++;Health.problem("ComposeMenu","menu shade in the gaps","the hold menu still casts a shade through the gaps between its cards (outline "+o.getAlpha()+", raised "+view.getZ()+" px), "+sShade+" time(s)");}
            }
        }catch(Throwable error){Health.caught(error);}
    }

    private Drawable cardRegion(View view,int i){
        try{
            Object root=LauncherFeatures.call(view,"getViewRootImpl");
            if(root==null)return null;
            if(cardRegionsRoot!=root){cardRegions.clear();cardRegionsRoot=root;}
            while(cardRegions.size()<=i){
                Drawable created=(Drawable)LauncherFeatures.call(root,"createBackgroundBlurDrawable");
                try{call(created,"setColor",Color.TRANSPARENT);}catch(Throwable ignored){}
                cardRegions.add(created);
            }
            return cardRegions.get(i);
        }catch(Throwable unavailable){return null;}
    }

    BackdropSurface(Context c,float radius){context=c;night=mode();allowed=FrostedSurface.blurEnabled(c)&&c.getPackageName().equals(LAUNCHER);radiusPx=FrostedSurface.depthBlurRadius(c);colors();setOrientation(Orientation.TOP_BOTTOM);setColors(FrostedSurface.colors(c));setCornerRadius(FrostedSurface.dp(c,radius));}
    static final String LAUNCHER="com.google.android.apps.nexuslauncher";
    int mode(){return context.getResources().getConfiguration().uiMode&android.content.res.Configuration.UI_MODE_NIGHT_MASK;}
    private int own;
    void like(int color){own=color;allowed=true;setColor(color);}
    void refresh(){if(own!=0){night=mode();if(failed)super.setColor(own|0xff000000);invalidateSelf();return;}night=mode();allowed=FrostedSurface.blurEnabled(context)&&context.getPackageName().equals(LAUNCHER);radiusPx=FrostedSurface.depthBlurRadius(context);colors();if(failed||!allowed){int color=FrostedSurface.tone(context)|0xff000000;setColors(new int[]{color,color});}else setColors(FrostedSurface.colors(context));invalidateSelf();}
    int solid;boolean solidSet;
    int openColor,closedColor;
    @Override public void setColor(int color){solid=color;solidSet=true;super.setColor(failed?color|0xff000000:color);}
    @Override public void setColors(int[] colors){solidSet=false;super.setColors(colors);}

    float morph(View view){
        if(!solidSet||view==null||!isFolder(view))return -1f;

        if(DrawerFolders.drawerFolderView(view)){float r=reveal(view);if(r>=0f)return r;try{Object state=LauncherFeatures.get(view,"mState");if(state instanceof Integer&&(Integer)state==2)return 1f;}catch(Throwable error){Health.caught(error);}return r;}
        try{if(LauncherFeatures.get(view,"mClipPath")!=null){float r=reveal(view);if(r>=0f)return r;}}catch(Throwable ignored){}
        try{Object state=LauncherFeatures.get(view,"mState");if(state instanceof Integer&&(Integer)state==2)return 1f;}catch(Throwable ignored){}
        return -1f;
    }
    String look(){return "launcher "+LookCheck.hex(solid)+(solidSet?"":" not set")+", open "+LookCheck.hex(openColor)+", closed "+LookCheck.hex(closedColor)+", drawn "+(morphApplied?LookCheck.hex(morphColor):"the launcher's");}
    float reveal(View view){
        try{
            Object clip=LauncherFeatures.get(view,"mClipPath");
            Path reveal=clip instanceof Path?(Path)clip:clip!=null?(Path)LauncherFeatures.get(clip,"path"):null;
            float full=view.getWidth();
            if(full<=0)return -1f;
            if(reveal==null||reveal.isEmpty())return clip==null?1f:-1f;
            RectF b=new RectF();reveal.computeBounds(b,true);
            float disc=0f;
            try{Object bg=LauncherFeatures.get(LauncherFeatures.get(view,"mFolderIcon"),"mBackground");disc=((Number)LauncherFeatures.get(bg,"previewSize")).floatValue();}catch(Throwable ignored){}
            if(disc<=0f||disc>=full)disc=full*.25f;
            float p=(b.width()-disc)/Math.max(1f,full-disc);
            p=Math.max(0f,Math.min(1f,p/.4f));
            return p*p*(3f-2f*p);
        }catch(Throwable error){return -1f;}
    }
    private int morphColor;private boolean morphApplied;
    private static int mix(int from,int to,float t){
        int out=0;
        for(int shift=0;shift<32;shift+=8){int a=(from>>>shift)&0xff,b=(to>>>shift)&0xff;out|=(Math.round(a+(b-a)*t)&0xff)<<shift;}
        return out;
    }

    float strength(View view){
        float m=morph(view);if(m>=0f)return m;
        if(!solidSet||!isFolder(view))return 1f;
        float dot=0f,len=0f;
        for(int shift=0;shift<32;shift+=8){
            float o=(openColor>>>shift)&0xff,c=(closedColor>>>shift)&0xff,n=(solid>>>shift)&0xff;
            dot+=(n-c)*(o-c);len+=(o-c)*(o-c);
        }
        if(len<1f)return 1f;
        return Math.max(0f,Math.min(1f,dot/len));
    }
    float rimStrength(View view){
        if(view!=null&&isFolder(view)&&!DrawerFolders.drawerFolderView(view)){
            try{if(LauncherFeatures.get(view,"mClipPath")!=null){float r=reveal(view);if(r>=0f)return r;}}catch(Throwable ignored){}
            try{Object state=LauncherFeatures.get(view,"mState");if(state instanceof Integer&&(Integer)state==2)return 1f;}catch(Throwable ignored){}
        }
        return strength(view);
    }
    private int launchers;
    private void colors(){openColor=launchers!=0&&SurfaceStyle.get(context)==SurfaceStyle.STOCK&&!SuperDark.inEffect(context)?launchers:FrostedSurface.colors(context)[0]|(allowed&&!failed?0:0xff000000);closedColor=FrostedSurface.closedFolderColor(context);}
    boolean keepsLaunchers(){return SurfaceStyle.get(context)==SurfaceStyle.STOCK&&!SuperDark.inEffect(context);}
    int chosen(int own){launchers=own;colors();return openColor;}

    private boolean alone;
    void alone(View view){alone=true;}

    void bind(final View view){
        if(!allowed)setColor(FrostedSurface.tone(context)|0xff000000);
        if(host.get()==view)return;
        unwatch();
        host=new WeakReference<View>(view);
        synchronized(hosts){hosts.put(view,new WeakReference<BackdropSurface>(this));}version++;
        if(view.isAttachedToWindow())watch(view);
        view.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){if(host.get()==v)watch(v);}
            public void onViewDetachedFromWindow(View v){if(host.get()==v)unwatch();}
        });
    }

    @Override public void draw(Canvas canvas){
        if(night!=mode())refresh();
        View view=host.get();
        float shape=morph(view);
        if(shape>=0f){
            int color=mix(closedColor,openColor,shape);if((failed||!allowed)&&!keepsLaunchers())color|=0xff000000;
            if(!morphApplied||color!=morphColor){morphColor=color;morphApplied=true;super.setColor(color);}
        }else morphApplied=false;
        boolean frost=false;
        if(view!=null&&allowed&&!failed&&canvas.isHardwareAccelerated()){
            try{frost=drawFrost(canvas,view);}
            catch(Throwable unsupported){
                failed=true;refresh();
            }
        }
        java.util.List<RectF> split=cardPath==null?null:shownRects();
        if(split!=null&&view!=null)noShade(view);
        if(split!=null){
            int keep=canvas.save();try{canvas.clipPath(shownPath());super.draw(canvas);}finally{canvas.restoreToCount(keep);}
        }
        else super.draw(canvas);
        if(GlassRim.wanted(context)&&context.getPackageName().equals(LAUNCHER)){
            try{
                int m=GlassRim.mode(context);
                if(rim==null||rimMode!=m){rim=GlassRim.of(context,radius());rimMode=m;}
                float s=view==null?1f:Math.max(0f,Math.min(1f,rimStrength(view)));
                android.graphics.Rect b=getBounds();
                rim.sliced=false;
                if(split!=null&&s>0.01f){
                    float own=allBridged?1f-bridge:1f;
                    if(own>0.01f)for(RectF c:split){int slot=0;for(RectF o:split)if(o!=c&&(o.top<c.top||(o.top==c.top&&o.left<c.left)))slot++;rim.draw(canvas,c.left,c.top,c.right,c.bottom,Math.min(cardRadius,Math.min(c.width(),c.height())/2f),Math.round(255*s*own),slot);}
                    if(allBridged&&bridge>0.01f&&!split.isEmpty()){RectF u=new RectF(split.get(0));for(RectF c:split)u.union(c);rim.draw(canvas,u.left,u.top,u.right,u.bottom,Math.min(cardRadius,Math.min(u.width(),u.height())/2f),Math.round(255*s*bridge),7);}
                }
                else if(s>0.01f&&!b.isEmpty())rim.draw(canvas,b.left,b.top,b.right,b.bottom,Math.min(radius(),Math.min(b.width(),b.height())/2f),Math.round(255*s));

                if(rim.sliced&&view!=null)view.postInvalidateOnAnimation();
            }catch(Throwable ignored){}
        }
    }
    private GlassRim rim;private int rimMode;

    private boolean drawFrost(Canvas canvas,View view)throws Exception{
        ViewGroup layer=dragLayerOf(view);
        if(layer==null)return false;
        Path frame=frame(view,this);
        if(frame==null)return false;
        RectF bounds=new RectF();frame.computeBounds(bounds,true);
        if(bounds.isEmpty())return false;
        Matrix toLayer=new Matrix();
        View top=mapToLayer(view,layer,toLayer);
        if(top==null)return false;
        float alpha=effectiveAlpha(view,layer);
        int blur=Math.round(radiusPx*strength(view));
        int save=canvas.save();
        try{
            canvas.clipPath(frame);
            java.util.List<RectF> split=cardPath==null?null:shownRects();
            if(split!=null){
                for(int i=0;i<split.size();i++){
                    Drawable w=cardRegion(view,i);if(w==null)break;
                    RectF c=split.get(i);Rect r=new Rect();c.roundOut(r);
                    w.setBounds(r);
                    call(w,"setBlurRadius",blur);

                    call(w,"setCornerRadius",Math.max(0f,Math.min(cardRadius,Math.min(c.width(),c.height())/2f)));
                    w.setAlpha(Math.round(255*alpha));
                    w.draw(canvas);
                }
            }
            Drawable wallpaper=split!=null?null:region(view);
            if(wallpaper!=null){
                Rect r=new Rect();bounds.roundOut(r);
                wallpaper.setBounds(r);
                call(wallpaper,"setBlurRadius",blur);
                call(wallpaper,"setCornerRadius",cornerRadius(view,bounds));
                wallpaper.setAlpha(Math.round(255*alpha));
                wallpaper.draw(canvas);
            }
            Matrix toLocal=new Matrix();
            if(toLayer.invert(toLocal)){
                RectF area=new RectF(bounds);toLayer.mapRect(area);
                int under=recordUnder(layer,top,area,blur);
                if(under>0){canvas.concat(toLocal);canvas.translate(recordedArea.left,recordedArea.top);if(recordedScale>1)canvas.scale(recordedScale,recordedScale);DRAW_NODE.invoke(canvas,node);}
            }
        }finally{canvas.restoreToCount(save);}
        lastFrame.set(frameInLayer(view,this,layer,null));lastAlpha=alpha;
        return true;
    }

    private int recordUnder(ViewGroup layer,View top,RectF area,int blur)throws Exception{
        init();
        if(node==null){
            node=NODE.getConstructor(String.class).newInstance("PixelSuite local frost");
        }
        int pad=radiusPx*2;
        Rect r=new Rect();area.roundOut(r);r.inset(-pad,-pad);

        r.set(Math.floorDiv(r.left,GRID)*GRID,Math.floorDiv(r.top,GRID)*GRID,-Math.floorDiv(-r.right,GRID)*GRID,-Math.floorDiv(-r.bottom,GRID)*GRID);
        if(!r.intersect(0,0,layer.getWidth(),layer.getHeight()))return 0;
        java.util.Set<View> panels=activeTops(layer);
        java.util.ArrayList<View> drawn=new java.util.ArrayList<View>();
        for(int i=0;i<layer.getChildCount();i++){
            View child=layer.getChildAt(i);
            if(!drawnUnder(layer,child,top)||child.getVisibility()!=View.VISIBLE||child.getAlpha()<=0f)continue;
            drawn.add(child);
        }

        int scale=blur>=48?4:blur>=20?2:1;

        StringBuilder underKey=new StringBuilder();
        for(Object[] panel:panels(layer)){View t=(View)panel[1];if(!drawn.contains(t))continue;Path p=(Path)panel[3];if(p==null)continue;RectF b=new RectF();p.computeBounds(b,true);if(!RectF.intersects(b,new RectF(r)))continue;underKey.append(Math.round(b.left)).append(',').append(Math.round(b.top)).append(',').append(Math.round(b.right)).append(',').append(Math.round(b.bottom)).append(';');}
        String under=underKey.toString();boolean panelUnder=!under.equals(recordedUnder);
        if(!panelUnder&&recordedCount>0&&r.equals(recordedArea)&&blur==effectRadius&&scale==recordedScale&&layer.getScrollX()==recordedScrollX&&layer.getScrollY()==recordedScrollY&&drawn.equals(recordedViews)&&recorded())return recordedCount;
        int w=(r.width()+scale-1)/scale,h=(r.height()+scale-1)/scale;
        POSITION.invoke(node,0,0,w,h);
        if(blur!=effectRadius||scale!=effectScale){
            effect=blur>0?CREATE_BLUR.invoke(null,(float)blur/scale,(float)blur/scale,Shader.TileMode.CLAMP):null;effectRadius=blur;effectScale=scale;
        }
        SET_EFFECT.invoke(node,effect);
        Canvas recording=(Canvas)BEGIN.invoke(node,w,h);
        int count=0;
        try{
            if(scale>1)recording.scale(1f/scale,1f/scale);
            recording.translate(-r.left-layer.getScrollX(),-r.top-layer.getScrollY());
            for(int i=0;i<layer.getChildCount();i++){
                View child=layer.getChildAt(i);
                if(!drawnUnder(layer,child,top)||child.getVisibility()!=View.VISIBLE||child.getAlpha()<=0f)continue;
                if(panels.contains(child)){if(!alone)count+=recordPanel(recording,child);continue;}
                Object childNode=RENDER_NODE.get(child);
                if(childNode==null)continue;
                DRAW_NODE.invoke(recording,childNode);count++;
            }
        }finally{END.invoke(node);}
        recordedArea.set(r);recordedScale=scale;recordedUnder=under;recordedScrollX=layer.getScrollX();recordedScrollY=layer.getScrollY();recordedViews=drawn;recordedCount=count;
        return count;
    }
    private static final int GRID=96;
    private static Method HAS_LIST;
    private boolean recorded(){try{if(HAS_LIST==null)HAS_LIST=node.getClass().getMethod("hasDisplayList");return Boolean.TRUE.equals(HAS_LIST.invoke(node));}catch(Throwable unknown){return false;}}
    private final Rect recordedArea=new Rect();private int recordedScrollX,recordedScrollY,recordedCount,recordedScale=1;private java.util.List<View> recordedViews=new java.util.ArrayList<View>();private String recordedUnder="";

    private static int recordPanel(Canvas recording,View panel)throws Exception{
        if(!(panel instanceof ViewGroup)||panel.getVisibility()!=View.VISIBLE||panel.getAlpha()<.99f)return 0;
        ViewGroup group=(ViewGroup)panel;
        int save=recording.save();
        try{
            recording.translate(panel.getLeft(),panel.getTop());
            recording.concat(panel.getMatrix());
            Drawable bg=panel.getBackground();
            if(bg!=null&&bg.getConstantState()!=null){
                Drawable tint=bg.getConstantState().newDrawable();
                if(!(tint instanceof BackdropSurface)){tint.setBounds(bg.getBounds());tint.draw(recording);}
            }
            recording.translate(-panel.getScrollX(),-panel.getScrollY());
            for(int i=0;i<group.getChildCount();i++){
                View c=group.getChildAt(i);
                if(c.getVisibility()!=View.VISIBLE||c.getAlpha()<=0f)continue;
                Object n=RENDER_NODE.get(c);if(n!=null)DRAW_NODE.invoke(recording,n);
            }
            return 1;
        }finally{recording.restoreToCount(save);}
    }

    private Drawable region(View view){
        if(regionRoot==Boolean.FALSE)return null;
        try{
            Object root=LauncherFeatures.call(view,"getViewRootImpl");
            if(root==null)return null;
            if(region==null||regionRoot!=root){
                Drawable created=(Drawable)LauncherFeatures.call(root,"createBackgroundBlurDrawable");
                try{call(created,"setColor",Color.TRANSPARENT);}catch(Throwable ignored){}
                region=created;regionRoot=root;
            }
            return region;
        }catch(Throwable unavailable){
            if(regionRoot!=Boolean.FALSE){regionRoot=Boolean.FALSE;}
            return null;
        }
    }

    static Path frame(View view,BackdropSurface surface){
        Path path=new Path();
        if(isFolder(view)){
            try{
                Object clip=LauncherFeatures.get(view,"mClipPath");
                Path reveal=clip instanceof Path?(Path)clip:clip!=null?(Path)LauncherFeatures.get(clip,"path"):null;
                if(reveal!=null&&!reveal.isEmpty()){path.set(reveal);return path;}
                if(clip!=null&&surface.strength(view)<.5f)return null;
            }catch(Throwable ignored){}
        }
        if(surface.cardPath!=null)return new Path(surface.cardPath);
        Rect bounds=surface.getBounds();
        if(bounds.isEmpty())return null;
        RectF rect=new RectF(bounds);float radius=surface.radius();
        try{
            if(view.getClipToOutline()&&view.getOutlineProvider()!=null){
                Outline outline=new Outline();view.getOutlineProvider().getOutline(view,outline);
                Rect r=new Rect();
                if(Boolean.TRUE.equals(call(outline,"getRect",r))&&!r.isEmpty()){
                    rect.set(r);radius=((Number)call(outline,"getRadius")).floatValue();
                    rect.intersect(new RectF(bounds));
                }
            }
        }catch(Throwable ignored){}
        radius=Math.max(0f,Math.min(radius,Math.min(rect.width(),rect.height())/2f));
        path.addRoundRect(rect,radius,radius,Path.Direction.CW);
        return path;
    }

    boolean owns(View view){
        if(isFolder(view)){try{return LauncherFeatures.get(view,"mBackground")==this;}catch(Throwable t){return false;}}
        return view.getBackground()==this;
    }

    float radius(){try{return ((Number)call(this,"getCornerRadius")).floatValue();}catch(Throwable t){return 0f;}}

    private float cornerRadius(View view,RectF bounds){
        float r=radius();
        return Math.max(0f,Math.min(r,Math.min(bounds.width(),bounds.height())/2f));
    }

    static RectF frameInLayer(View view,BackdropSurface surface,ViewGroup layer,Path out){
        RectF bounds=new RectF();
        Path frame=frame(view,surface);
        Matrix toLayer=new Matrix();
        if(frame==null||mapToLayer(view,layer,toLayer)==null)return bounds;
        frame.transform(toLayer);
        if(out!=null)out.set(frame);
        frame.computeBounds(bounds,true);
        return bounds;
    }

    static View mapToLayer(View view,ViewGroup layer,Matrix out){
        out.reset();
        View current=view;
        while(true){
            Matrix own=new Matrix(current.getMatrix());
            ViewParent parent=current.getParent();
            if(!(parent instanceof ViewGroup))return null;
            ViewGroup group=(ViewGroup)parent;
            own.postTranslate(current.getLeft()-group.getScrollX(),current.getTop()-group.getScrollY());
            out.postConcat(own);
            if(group==layer)return current;
            current=group;
        }
    }

    static float effectiveAlpha(View view,ViewGroup layer){
        float alpha=1f;
        for(View v=view;v!=null&&v!=layer;v=v.getParent() instanceof View?(View)v.getParent():null)alpha*=v.getAlpha();
        return Math.max(0f,Math.min(1f,alpha));
    }

    static boolean drawnUnder(ViewGroup layer,View child,View top){
        if(child==top)return false;
        if(isDragView(child))return false;
        if(isDragView(top))return true;
        float a=child.getZ(),b=top.getZ();
        if(a!=b)return a<b;
        return layer.indexOfChild(child)<layer.indexOfChild(top);
    }

    private static Class<?> dragViewType;private static boolean dragViewMissing;
    static boolean isDragView(View v){
        if(dragViewType==null&&!dragViewMissing){try{dragViewType=LauncherFeatures.type("dragndrop.DragView");}catch(Throwable t){dragViewMissing=true;}}
        if(dragViewType!=null)return dragViewType.isInstance(v);
        for(Class<?> c=v.getClass();c!=null;c=c.getSuperclass())if(c.getName().endsWith("DragView"))return true;
        return false;
    }
    static ViewGroup dragLayerOf(View view){
        Class<?> type=dragLayerType();
        if(type==null)return null;
        for(ViewParent p=view.getParent();p!=null;p=p.getParent())if(type.isInstance(p))return (ViewGroup)p;
        return null;
    }

    static final Map<View,WeakReference<BackdropSurface>> hosts=new WeakHashMap<View,WeakReference<BackdropSurface>>();
    private static final ArrayDeque<Integer> saves=new ArrayDeque<Integer>();

    static Map<View,View> active(ViewGroup layer){
        Map<View,View> out=new java.util.HashMap<View,View>();
        ArrayList<Map.Entry<View,WeakReference<BackdropSurface>>> list;
        synchronized(hosts){list=new ArrayList<Map.Entry<View,WeakReference<BackdropSurface>>>(hosts.entrySet());}
        for(Map.Entry<View,WeakReference<BackdropSurface>> entry:list){
            View view=entry.getKey();BackdropSurface surface=entry.getValue()==null?null:entry.getValue().get();
            if(view==null||surface==null||surface.host.get()!=view||!surface.allowed||surface.failed)continue;
            if(!view.isAttachedToWindow()||!view.isShown()||dragLayerOf(view)!=layer||!surface.owns(view))continue;
            Matrix toLayer=new Matrix();View top=mapToLayer(view,layer,toLayer);
            if(top!=null)out.put(view,top);
        }
        return out;
    }
    static java.util.Set<View> activeTops(ViewGroup layer){
        java.util.Set<View> out=new java.util.HashSet<View>();
        for(Object[] panel:panels(layer))out.add((View)panel[1]);
        return out;
    }

    private static WeakReference<ViewGroup> frameLayer=new WeakReference<ViewGroup>(null);private static long frameTime=Long.MIN_VALUE;private static int frameVersion=-1;
    private static final ArrayList<Object[]> framePanels=new ArrayList<Object[]>();
    static volatile int version;
    static ArrayList<Object[]> panels(ViewGroup layer){
        long time=layer.getDrawingTime();
        if(layer==frameLayer.get()&&time==frameTime&&version==frameVersion)return framePanels;
        framePanels.clear();frameLayer=new WeakReference<ViewGroup>(layer);frameTime=time;frameVersion=version;
        for(Map.Entry<View,View> entry:active(layer).entrySet()){
            View view=entry.getKey(),top=entry.getValue();
            BackdropSurface surface;synchronized(hosts){WeakReference<BackdropSurface> r=hosts.get(view);surface=r==null?null:r.get();}
            if(surface==null)continue;
            Path path=new Path();RectF bounds=frameInLayer(view,surface,layer,path);
            framePanels.add(new Object[]{view,top,surface,bounds.isEmpty()?null:path,effectiveAlpha(view,layer)});
        }
        return framePanels;
    }

    static void beforeDrawChild(ViewGroup layer,Canvas canvas,View child){
        int save=-1;
        try{
            ArrayList<Object[]> panels=canvas.isHardwareAccelerated()?panels(layer):null;
            if(panels!=null&&!panels.isEmpty()){
                for(Object[] panel:panels){
                    View top=(View)panel[1];Path path=(Path)panel[3];
                    if(top==child||path==null)continue;
                    if(!drawnUnder(layer,child,top))continue;
                    if((Float)panel[4]<.99f)continue;
                    if(save<0)save=canvas.save();
                    canvas.clipPath(path,Region.Op.DIFFERENCE);
                }
            }
        }catch(Throwable ignored){
        }
        saves.push(save);
    }

    static void afterDrawChild(Canvas canvas){
        Integer save=saves.poll();
        if(save!=null&&save>=0)canvas.restoreToCount(save);
    }

    private void watch(final View view){
        if(preDraw!=null)return;
        preDraw=new ViewTreeObserver.OnPreDrawListener(){
            public boolean onPreDraw(){
                try{
                    if(!allowed||failed)return true;
                    ViewGroup layer=dragLayerOf(view);if(layer==null)return true;
                    RectF now=frameInLayer(view,BackdropSurface.this,layer,null);
                    float alpha=effectiveAlpha(view,layer);
                    if((!now.equals(lastFrame)||alpha!=lastAlpha)&&(!now.equals(requestedFrame)||alpha!=requestedAlpha)){
                        requestedFrame.set(now);requestedAlpha=alpha;
                        view.invalidate();layer.invalidate();
                    }
                }catch(Throwable ignored){}
                return true;
            }
        };
        view.getViewTreeObserver().addOnPreDrawListener(preDraw);
    }

    private void unwatch(){
        View view=host.get();
        if(view!=null&&preDraw!=null&&view.getViewTreeObserver().isAlive())view.getViewTreeObserver().removeOnPreDrawListener(preDraw);
        version++;preDraw=null;lastFrame.setEmpty();lastAlpha=-1f;requestedFrame.setEmpty();requestedAlpha=-1f;
    }

    private static Class<?> folderType;private static boolean folderMissing;
    static boolean isFolder(View view){
        if(folderType==null&&!folderMissing){try{folderType=LauncherFeatures.type("folder.Folder");}catch(Throwable t){folderMissing=true;}}
        return folderType!=null&&folderType.isInstance(view);
    }
    static Class<?> NODE;static Method BEGIN,END,POSITION,SET_EFFECT,CREATE_BLUR,DRAW_NODE;static Field RENDER_NODE;
    Object effect;int effectRadius=-1,effectScale=1;
    private static Class<?> dragLayer;private static boolean dragLayerMissing;
    static void init()throws Exception{
        if(NODE!=null)return;
        Class<?> nt=Class.forName("android.graphics.RenderNode"),et=Class.forName("android.graphics.RenderEffect");
        BEGIN=nt.getMethod("beginRecording",int.class,int.class);END=nt.getMethod("endRecording");
        POSITION=nt.getMethod("setPosition",int.class,int.class,int.class,int.class);
        SET_EFFECT=nt.getMethod("setRenderEffect",et);
        CREATE_BLUR=et.getMethod("createBlurEffect",float.class,float.class,Shader.TileMode.class);
        DRAW_NODE=Canvas.class.getMethod("drawRenderNode",nt);
        Field f=View.class.getDeclaredField("mRenderNode");f.setAccessible(true);RENDER_NODE=f;
        NODE=nt;
    }
    static Class<?> dragLayerType(){
        if(dragLayer==null&&!dragLayerMissing){
            try{dragLayer=LauncherFeatures.type("dragndrop.DragLayer");}catch(Throwable t){dragLayerMissing=true;}
        }
        return dragLayer;
    }
    static Object call(Object o,String name,Object...args){return LauncherFeatures.call(o,name,args);}
}
