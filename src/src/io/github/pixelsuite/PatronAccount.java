package io.github.pixelsuite;
import android.app.Activity;
import android.app.Dialog;
import android.graphics.Typeface;
import android.view.*;
import android.widget.*;
final class PatronAccount {
 private final Activity activity;private final Dialog dialog;private final LinearLayout content;private final int ink,muted;private boolean busy,joining,asked;
 private final Runnable changed=()->render();
 private PatronAccount(Activity a){activity=a;boolean dark=FrostedSurface.dark(a);ink=dark?0xfff2f0f5:0xff25242a;muted=dark?0xffb8b7bf:0xff62616a;
  dialog=new Dialog(a);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);content=new LinearLayout(a);content.setOrientation(1);content.setPadding(dp(22),dp(18),dp(22),dp(24));content.setBackground(AppSurfaces.sheet(a,28));
  ScrollView scroll=new SpringScroll(a);ToastMotion.watchScroll(scroll);scroll.addView(content);dialog.setContentView(scroll);dialog.setOnDismissListener(d->PatronAccess.unwatch(changed));PatronAccess.watch(changed);render();dialog.show();
  Window w=dialog.getWindow();if(w!=null){w.setBackgroundDrawableResource(android.R.color.transparent);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);AppSurfaces.dim(w,.5f);w.setGravity(Gravity.BOTTOM);AppPanelBounds.fit(a,w,-2);}
 }
 static void open(Activity a){if(!a.isFinishing()&&!a.isDestroyed())new PatronAccount(a);}
 private static final class InfinityMark extends android.text.style.ReplacementSpan {
  final android.graphics.Paint stroke=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);final android.graphics.Path loops=new android.graphics.Path();
  @Override public int getSize(android.graphics.Paint paint,CharSequence text,int start,int end,android.graphics.Paint.FontMetricsInt metrics){if(metrics!=null)paint.getFontMetricsInt(metrics);return Math.round(paint.getTextSize()*24f/14f);}
  @Override public void draw(android.graphics.Canvas canvas,CharSequence text,int start,int end,float x,int top,int baseline,int bottom,android.graphics.Paint paint){
   float width=paint.getTextSize()*24f/14f,height=paint.getTextSize()*11f/14f;android.graphics.Paint.FontMetricsInt fm=paint.getFontMetricsInt();float cy=baseline+(fm.ascent+fm.descent)/2f;
   stroke.setColor(paint.getColor());stroke.setAlpha(paint.getAlpha());stroke.setStyle(android.graphics.Paint.Style.STROKE);stroke.setStrokeWidth(paint.getTextSize()*1.6f/14f);stroke.setStrokeCap(android.graphics.Paint.Cap.ROUND);stroke.setStrokeJoin(android.graphics.Paint.Join.ROUND);
   loops.reset();loops.moveTo(width*.5f,height*.5f);loops.cubicTo(width*.32f,height*.08f,width*.06f,-height*.02f,width*.06f,height*.5f);loops.cubicTo(width*.06f,height*1.02f,width*.32f,height*.92f,width*.5f,height*.5f);loops.cubicTo(width*.68f,height*.08f,width*.94f,-height*.02f,width*.94f,height*.5f);loops.cubicTo(width*.94f,height*1.02f,width*.68f,height*.92f,width*.5f,height*.5f);
   int save=canvas.save();canvas.translate(x,cy-height/2f);canvas.drawPath(loops,stroke);canvas.restoreToCount(save);
  }
 }
 private static String date(long t){return java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(new java.util.Date(t*1000));}
 private boolean hasDates(){try{org.json.JSONObject pass=PatronAccess.verify(activity,PatronAccess.prefs(activity).getString("pass",""),false);return "creator".equals(pass.optString("membership"))||pass.optLong("since")>0||pass.optLong("until")>0;}catch(Exception e){return false;}}
 private int dp(float n){return Math.round(n*activity.getResources().getDisplayMetrics().density);}
 private TextView text(String value,int size,int color,boolean bold){TextView t=new TextView(activity);t.setText(I18n.cs(value));t.setTextSize(size);t.setTextColor(color);t.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));t.setPadding(0,dp(6),0,dp(6));return t;}
 private void button(String name,Runnable action){TextView t=text(name,16,ink,true);t.setGravity(Gravity.CENTER);t.setMinimumHeight(dp(48));t.setBackground(AppSurfaces.accountButton(activity,24));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(10);content.addView(t,lp);t.setEnabled(!busy);t.setAlpha(busy?.55f:1);t.setOnClickListener(v->action.run());}
 private void render(){if(activity.isFinishing()||activity.isDestroyed())return;content.removeAllViews();LinearLayout heading=new LinearLayout(activity);heading.setGravity(Gravity.CENTER_VERTICAL);
  heading.addView(text(PatronAccess.loggedIn(activity)&&PatronAccess.unlocked()&&!PatronAccess.coffee(activity)?"Patreon account":"Account",22,ink,true),new LinearLayout.LayoutParams(0,-2,1));TextView close=text("×",27,muted,false);close.setGravity(Gravity.CENTER);AppCloseButton.style(close);close.setContentDescription(I18n.cs("Close account"));heading.addView(close,new LinearLayout.LayoutParams(dp(48),dp(48)));close.setOnClickListener(v->dialog.dismiss());content.addView(heading);
  if(!PatronAccess.loggedIn(activity)){content.addView(text("Sign in the same way, and everything unlocks.",16,muted,false));button("Sign in with Patreon",()->{dialog.dismiss();PatronPaper.login(activity);});button("Sign in with Buy Me a Coffee",()->{dialog.dismiss();JoinBloom.open(activity,null,JoinBloom.member(activity));});return;}
  content.addView(text(PatronAccess.prefs(activity).getString("name","Patreon member"),18,ink,true));
  if(PatronAccess.unlocked()){
   boolean creator=false,offer=false,yearly=false,dated=false,renews=false,extra=false;long since=0,until=0;try{org.json.JSONObject pass=PatronAccess.verify(activity,PatronAccess.prefs(activity).getString("pass",""),false);String kind=pass.optString("membership");creator="creator".equals(kind);yearly=("paid".equals(kind)||"coffee".equals(kind))&&pass.optInt("plan")==12;since=pass.optLong("since");until=pass.optLong("until");renews=pass.optInt("renews")==1;extra=pass.optInt("extra")==1;dated=since>0||until>0;offer="paid".equals(kind)&&pass.optInt("plan")==1&&pass.optInt("offer")==1;}catch(Exception ignored){}
   content.addView(text(yearly?"Yearly member ✓":"Member ✓",18,ink,true));
   if(creator){TextView expiration=text("Pass expires:  ∞",14,muted,false);android.text.SpannableString label=new android.text.SpannableString(I18n.t("Pass expires:  ∞"));label.setSpan(new InfinityMark(),label.length()-1,label.length(),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);expiration.setText(I18n.cs(label));content.addView(expiration);}else{
    if(since>0)content.addView(text("Member since "+date(since),14,muted,false));
    if(until>System.currentTimeMillis()/1000)content.addView(text((renews?"Renews on ":"Paid until ")+date(until),14,muted,false));
    if(extra)content.addView(text("If you stop, you get 1 more month for free.",14,muted,false));
    if(!dated&&!asked){asked=true;PatronAccess.refresh(activity,()->{render();if(PatronAccess.unlocked()&&PatronAccess.prefs(activity).getString("refresh_error",null)==null&&!hasDates())Health.problem("PatronAccess","Dates","The membership has no dates: the account can't say when it renews");else Health.solved("PatronAccess","Dates");});}
   }
   if(offer&&JoinBloom.offer(activity,JoinBloom.PATREON).year){int free=JoinBloom.upgrade(activity).free();UpgradePill up=new UpgradePill(activity,I18n.t(free==1?"1 month free":"{0} months free").replace("{0}",""+free));LinearLayout.LayoutParams ul=new LinearLayout.LayoutParams(-1,-2);ul.topMargin=dp(12);content.addView(up,ul);up.setOnClickListener(v->{if(!busy){dialog.dismiss();JoinBloom.open(activity,null,JoinBloom.UPGRADE);}});}
   button(joining?"Opening Telegram…":"Join the members' Telegram",()->{if(joining)return;joining=true;render();PatronAccess.telegram(activity,(url,error)->{joining=false;if(activity.isFinishing()||activity.isDestroyed())return;render();
    if(url!=null)try{activity.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse(url)));}catch(Throwable none){AppToast.makeText(activity,I18n.cs("Install Telegram first."),Toast.LENGTH_LONG).show();}else AppToast.makeText(activity,I18n.cs(error),Toast.LENGTH_LONG).show();});});
   button(busy?"Refreshing…":"Refresh",()->{busy=true;render();PatronAccess.refresh(activity,()->{busy=false;render();String error=PatronAccess.prefs(activity).getString("refresh_error",null);if(error!=null)AppToast.makeText(activity,I18n.cs(error),Toast.LENGTH_LONG).show();else AppToast.makeText(activity,I18n.cs(PatronAccess.unlocked()?"Membership refreshed":PatronAccess.membershipMessage(activity)),Toast.LENGTH_LONG).show();});});
  }else{
   content.addView(text("A Quest for the Kind-Hearted",21,ink,true));content.addView(text(PatronAccess.membershipMessage(activity),16,muted,false));
   content.addView(text("Unlock the NEW Android Auto with any app in your car, Widgets feed, Pixel search, Chrome+, Gboard+, the Ad Blocker, VPN, call recording and an ad-free Google feed.",15,muted,false));
   button("Read the quest",()->{dialog.dismiss();PatronPaper.open(activity,0,null);});
   button("See the plans",()->{dialog.dismiss();JoinBloom.open(activity,null,JoinBloom.WHERE);});
   button("Unlock",()->{dialog.dismiss();JoinBloom.open(activity,null,JoinBloom.UNLOCK);});
  }
  button("Sign out",()->{busy=true;PatronAccess.logout(activity);dialog.dismiss();});
 }
}
