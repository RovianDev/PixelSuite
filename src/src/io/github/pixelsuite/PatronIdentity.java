package io.github.pixelsuite;
import android.app.Activity;
import android.graphics.*;
import android.view.*;
import android.widget.*;
final class PatronIdentity extends LinearLayout {
 private final Activity activity;private final Portrait photo;private final TextView name;
 private final Runnable refresh=new Runnable(){public void run(){render();}};
 PatronIdentity(Activity a,int color){super(a);activity=a;setOrientation(VERTICAL);setGravity(Gravity.CENTER_HORIZONTAL);
  photo=new Portrait(a);addView(photo,new LayoutParams(dp(118),dp(118)));
  name=new TextView(a);name.setTextSize(18);name.setTextColor(color);name.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));name.setIncludeFontPadding(false);name.setSingleLine(true);
  LayoutParams nameSize=new LayoutParams(-2,-2);nameSize.topMargin=dp(9);addView(name,nameSize);
  setDefaultFocusHighlightEnabled(false);setClickable(true);setFocusable(true);setOnClickListener(v->{if(PatronAccess.loggedIn(activity))PatronAccount.open(activity);else JoinBloom.open(activity,photo,JoinBloom.WHERE);});render();
 }
 private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
 private void render(){boolean connected=PatronAccess.loggedIn(activity);String label=connected?PatronAccess.prefs(activity).getString("name","Patreon account"):"Join or sign in";name.setText(connected?label:I18n.cs(label));photo.setContentDescription(I18n.cs(!connected?"Join or sign in":PatronAccess.coffee(activity)?"Buy Me a Coffee":"Patreon profile photo"));photo.load(connected,label);}
 @Override protected void onAttachedToWindow(){super.onAttachedToWindow();PatronAccess.watch(refresh);render();PatronAccess.ensureProfile(activity);}
 @Override protected void onDetachedFromWindow(){PatronAccess.unwatch(refresh);super.onDetachedFromWindow();}
 private static final class Portrait extends View {
  private final Paint paint=new Paint(3);private Bitmap bitmap;private long stamp=-1;private String letter="";private boolean signedIn;private final android.graphics.drawable.Drawable patron,coffee,cup;private boolean fromCoffee;private final Path wave=new Path();private long shown;
  Portrait(Activity a){super(a);JoinBloom.swift(this);patron=a.getResources().getDrawable(a.getResources().getIdentifier("brand_patreon","drawable",a.getPackageName())).mutate();coffee=a.getResources().getDrawable(a.getResources().getIdentifier("brand_coffee","drawable",a.getPackageName())).mutate();cup=a.getResources().getDrawable(a.getResources().getIdentifier("brand_coffee_cup","drawable",a.getPackageName())).mutate();cup.setTint(0xff1d1c22);}
  @Override protected void onAttachedToWindow(){super.onAttachedToWindow();shown=android.os.SystemClock.uptimeMillis();if(!PatronAccess.loggedIn(getContext())||PatronAccess.coffee(getContext()))JoinMarks.prepare();}

  private void steaming(Canvas c,float cx,float cy,float r){
   float d=getResources().getDisplayMetrics().density;boolean moves=PatronPaper.motion(getContext());float t=moves?(android.view.animation.AnimationUtils.currentAnimationTimeMillis()-shown)/1000f+1:1.5f;
   int save=c.save();wave.reset();wave.addCircle(cx,cy,r,Path.Direction.CW);paint.setColor(0xff000000);paint.setShader(new LinearGradient(cx-r,cy-r,cx+r,cy+r,new int[]{0xfffff07a,0xffffdd00,0xffffb800},null,Shader.TileMode.CLAMP));c.drawCircle(cx,cy,r,paint);paint.setShader(new LinearGradient(0,cy-r,0,cy+r*.1f,0x40ffffff,0x00ffffff,Shader.TileMode.CLAMP));c.drawCircle(cx,cy,r,paint);paint.setShader(null);
   c.clipPath(wave);JoinMarks.coffee(c,paint,cup,cx,cy+r*.2f,r*.84f,d,t,0xff1d1c22);c.restoreToCount(save);paint.setAlpha(255);if(moves&&isShown())postInvalidateOnAnimation();
  }

  private void both(Canvas c,float cx,float cy,float r){
   float d=getResources().getDisplayMetrics().density,t=(android.view.animation.AnimationUtils.currentAnimationTimeMillis()-shown)/1000f;boolean moves=PatronPaper.motion(getContext());float calm=moves?(float)Math.exp(-1.3f*t):0,high=r*(.075f+.09f*calm+(moves?.02f*(float)Math.sin(t*.9f):0)),at=moves?t*2.4f+calm*1.5f:0;
   int save=c.save();wave.reset();wave.addCircle(cx,cy,r,Path.Direction.CW);c.clipPath(wave);paint.setShader(new LinearGradient(cx-r,cy-r,cx+r,cy,0xff48484d,0xff151517,Shader.TileMode.CLAMP));c.drawRect(cx-r,cy-r,cx+r,cy+r,paint);
   wave.reset();wave.moveTo(cx-r,cy+r);for(int i=0;i<=24;i++){float x=cx-r+2*r*i/24f;wave.lineTo(x,cy+(float)Math.sin(i/24f*Math.PI*2+at)*high);}wave.lineTo(cx+r,cy+r);wave.close();paint.setShader(new LinearGradient(cx-r,cy,cx+r,cy+r,0xffffe94a,0xffffc400,Shader.TileMode.CLAMP));c.drawPath(wave,paint);paint.setShader(null);
   wave.reset();for(int i=0;i<=24;i++){float x=cx-r+2*r*i/24f,y=cy+(float)Math.sin(i/24f*Math.PI*2+at)*high;if(i==0)wave.moveTo(x,y);else wave.lineTo(x,y);}paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(3*d);paint.setColor(AppSurfaces.active(getContext())?0xff1a1a1a:FrostedSurface.dark(getContext())?0xff2b2b30:Color.WHITE);c.drawPath(wave,paint);paint.setStyle(Paint.Style.FILL);c.restoreToCount(save);
   glyph(c,patron,Color.WHITE,cx,cy-r*.47f,r*.56f,38f/42f);glyph(c,coffee,0xff1d1c22,cx,cy+r*.47f,r*.62f,25f/35f);if(moves&&isShown())postInvalidateOnAnimation();
  }
  @Override public void onVisibilityAggregated(boolean seen){super.onVisibilityAggregated(seen);if(seen)invalidate();}
  private static void glyph(Canvas c,android.graphics.drawable.Drawable g,int color,float x,float y,float h,float shape){g.setTint(color);float w=h*shape;c.save();c.translate(x-w/2,y-h/2);g.setBounds(0,0,Math.round(w),Math.round(h));g.draw(c);c.restore();}
  void load(boolean connected,String label){
   signedIn=connected;fromCoffee=connected&&PatronAccess.coffee(getContext());if(fromCoffee)JoinMarks.prepare();
   java.io.File file=new java.io.File(getContext().getFilesDir(),"patron-photo.png");long next=connected&&file.isFile()?file.lastModified():0;
   if(next!=stamp){stamp=next;bitmap=next==0?null:BitmapFactory.decodeFile(file.getPath());}
   letter=connected&&!label.isEmpty()?label.substring(0,1).toUpperCase(java.util.Locale.ROOT):"?";invalidate();
  }
  @Override protected void onDraw(Canvas c){super.onDraw(c);float cx=getWidth()/2f,cy=getHeight()/2f,r=Math.min(cx,cy),edge=r*.91f;
   boolean dark=FrostedSurface.dark(getContext()),black=AppSurfaces.active(getContext());edge=r-3*getResources().getDisplayMetrics().density;
   paint.setColor(black?0xff1a1a1a:dark?0xff2b2b30:Color.WHITE);c.drawCircle(cx,cy,r,paint);
   paint.setColor(black?SuperDarkPalette.FIELD:dark?0xff303947:0xffd5e6fa);c.drawCircle(cx,cy,edge,paint);
   if(fromCoffee)steaming(c,cx,cy,edge);
   else if(bitmap!=null){BitmapShader shader=new BitmapShader(bitmap,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);Matrix m=new Matrix();float scale=edge*2/Math.min(bitmap.getWidth(),bitmap.getHeight());m.setScale(scale,scale);m.postTranslate(cx-bitmap.getWidth()*scale/2,cy-bitmap.getHeight()*scale/2);shader.setLocalMatrix(m);paint.setShader(shader);c.drawCircle(cx,cy,edge,paint);paint.setShader(null);}
   else if(!signedIn){
    both(c,cx,cy,edge);
   }
   else{paint.setColor(dark?0xffdce8fa:0xff345374);paint.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));paint.setTextSize(r*.7f);paint.setTextAlign(Paint.Align.CENTER);c.drawText(letter,cx,cy-(paint.ascent()+paint.descent())/2,paint);}
  }
 }
}
