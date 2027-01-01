package io.github.pixelsuite;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import org.json.JSONObject;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.KeyFactory;
import java.security.Signature;
import java.security.SecureRandom;
import java.security.spec.X509EncodedKeySpec;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class PatronAccess {
    static final String KEY="pixelsuite_patron";
    private static final long DAY=86400L;
    private static final ExecutorService NET=Executors.newSingleThreadExecutor();
    private static final ExecutorService BLOCKER=Executors.newSingleThreadExecutor();
    private static final Object APPLY=new Object();
    private static final ExecutorService RECONCILE=Executors.newSingleThreadExecutor();
    private static final java.util.concurrent.atomic.AtomicBoolean reconcilePending=new java.util.concurrent.atomic.AtomicBoolean();
    private static volatile boolean initialized;
    static boolean initialized(){return initialized;}
    static void resume(final Context context,final Runnable ready){
        final Context c=context.getApplicationContext();
        if(!reconcilePending.compareAndSet(false,true)){
            if(ready!=null)RECONCILE.execute(new Runnable(){public void run(){MAIN.post(ready);}});return;
        }
        RECONCILE.execute(new Runnable(){public void run(){try{reconcile(c);}finally{reconcilePending.set(false);if(ready!=null)MAIN.post(ready);}}});
    }
    private static final java.util.concurrent.atomic.AtomicBoolean blockerRunning=new java.util.concurrent.atomic.AtomicBoolean();
    private static final CopyOnWriteArrayList<Runnable> listeners=new CopyOnWriteArrayList<Runnable>();
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static volatile boolean unlocked;
    private static boolean refreshing;
    private static final java.util.ArrayList<Runnable> refreshWaiters=new java.util.ArrayList<Runnable>();
    private PatronAccess(){}
    static boolean unlocked(){return unlocked;}
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("pixelsuite_patron",0);}
    static boolean configured(){return PatronConfig.SERVER.startsWith("https://")&&!PatronConfig.CAMPAIGN.isEmpty();}
    static boolean protectedKey(String key){return key != null && (AutoLook.KEY.equals(key) || SideFeed.LINKS.equals(key) || SideFeed.KEY_HOME.equals(key) || SideFeed.KEY_LOCK.equals(key) || AutoAny.owns(key) || CallRecording.KEY.equals(key) || CallRecording.QUALITY_KEY.equals(key) || GoogleFeedAds.KEY.equals(key) || WatchEsim.KEY.equals(key) || ChromeLayout.KEY.equals(key) || AdBlock.KEY.equals(key) || ChromeShield.KEY_ON.equals(key) || DarkPages.KEY.equals(key) || DarkPages.KEY_STYLE.equals(key) || DarkPages.KEY_WHEN.equals(key) || DarkPages.KEY_FROM.equals(key) || DarkPages.KEY_TO.equals(key) || WidgetPanel.KEY.equals(key) || WidgetPanel.HEADER_KEY.equals(key) || WidgetPanel.OPACITY_KEY.equals(key) || WidgetPanel.LOCK_KEY.equals(key) || WidgetPanel.LOCK_HEADER_KEY.equals(key) || WidgetPanel.LOCK_OPACITY_KEY.equals(key) || WidgetPanel.LOCK_OPEN_KEY.equals(key) || WidgetPanel.LOCK_APPS_KEY.equals(key) || key.startsWith("pixelsuite_gboard_") || key.startsWith("pixelsuite_search_"));}
    static boolean allowed(Context c,String key){return WatchEsim.KEY.equals(key)?EsimPurchase.unlocked(c):unlocked();}
    static boolean protectedPage(String page){return "google_dialer".equals(page)||"google_app".equals(page)||WidgetPanel.KEY.equals(page)||PixelSearch.PAGE.equals(page)||AutoApp.owns(page);}
    static String random(){byte[] bytes=new byte[32];new SecureRandom().nextBytes(bytes);return Base64.encodeToString(bytes,Base64.URL_SAFE|Base64.NO_WRAP|Base64.NO_PADDING);}
    static synchronized String device(Context c){String id=prefs(c).getString("device",null);if(id==null){id=random();prefs(c).edit().putString("device",id).commit();}return id;}
    static void watch(Runnable action){listeners.addIfAbsent(action);}
    static void unwatch(Runnable action){listeners.remove(action);}
    static void changed(){MAIN.post(new Runnable(){public void run(){for(Runnable r:listeners)r.run();}});}
    static boolean offline(Context c){try{android.net.NetworkInfo n=((ConnectivityManager)c.getSystemService(Context.CONNECTIVITY_SERVICE)).getActiveNetworkInfo();return n==null||!n.isConnected();}catch(Exception e){return false;}}
    static byte[] decode(String value){return Base64.decode(value,Base64.URL_SAFE|Base64.NO_WRAP|Base64.NO_PADDING);}
    static byte[] der(byte[] raw)throws Exception{
        if(raw.length!=64)throw new Exception("signature");java.io.ByteArrayOutputStream body=new java.io.ByteArrayOutputStream();
        for(int off:new int[]{0,32}){int start=off;while(start<off+31&&raw[start]==0)start++;boolean pad=(raw[start]&128)!=0;body.write(2);body.write(off+32-start+(pad?1:0));if(pad)body.write(0);body.write(raw,start,off+32-start);}
        byte[] data=body.toByteArray();java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();out.write(48);out.write(data.length);out.write(data);return out.toByteArray();
    }
    static JSONObject verify(Context c,String pass,boolean login)throws Exception{return verify(c,pass,login,false);}
    private static JSONObject verify(Context c,String pass,boolean login,boolean forRefresh)throws Exception{
        if(!configured()||pass==null||pass.length()>4096||!pass.matches("[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+\\.[A-Za-z0-9_-]+"))throw new Exception("pass");
        String[] parts=pass.split("\\.");JSONObject header=new JSONObject(new String(decode(parts[0]),"UTF-8"));
        if(!"ES256".equals(header.optString("alg"))||!"JWT".equals(header.optString("typ")))throw new Exception("algorithm");
        Signature signature=Signature.getInstance("SHA256withECDSA");signature.initVerify(KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(Base64.decode(PatronConfig.PUBLIC_KEY,Base64.DEFAULT))));
        signature.update((parts[0]+"."+parts[1]).getBytes("UTF-8"));if(!signature.verify(der(decode(parts[2]))))throw new Exception("signature");
        JSONObject p=new JSONObject(new String(decode(parts[1]),"UTF-8"));long now=Math.max(System.currentTimeMillis()/1000,prefs(c).getLong("clock",0));
        if(!(p.get("entitled") instanceof Boolean))throw new Exception("entitlement");
        long issued=p.getLong("iat"),expiry=p.getLong("exp"),grace=p.getLong("offline_until");
        if(p.optInt("v")!=1||!"pixelsuite-patreon".equals(p.optString("iss"))||!"io.github.roviandev.pixelsuite".equals(p.optString("aud"))||!PatronConfig.CAMPAIGN.equals(p.optString("campaign"))||!device(c).equals(p.optString("did"))||!p.optString("sub").matches("[0-9]+")||!p.optString("sid").matches("[A-Za-z0-9_-]{43}")||issued>now+300||expiry-issued!=35*DAY||grace-expiry!=7*DAY||now>grace||(!forRefresh&&now>issued+PatronGate.WEEK)||(!forRefresh&&now>expiry&&(login||!offline(c))))throw new Exception("claims");
        prefs(c).edit().putLong("clock",now).apply();return p;
    }
    private static void publishDevice(Context c){try{String id=device(c);if(!id.equals(android.provider.Settings.Secure.getString(c.getContentResolver(),PatronGate.DEVICE_PASS_KEY)))Root.run("settings put secure "+PatronGate.DEVICE_PASS_KEY+" '"+id+"'");}catch(Throwable ignored){}}
    static void reconcile(Context c){synchronized(APPLY){reconcileLocked(c);initialized=true;}}
    private static void reconcileLocked(Context c){
        publishDevice(c);PatronGate.stamp(c);PatronKeep.check();
        List<String> lines=Root.run("settings get secure "+KEY);String token=lines!=null&&!lines.isEmpty()?lines.get(0).trim():prefs(c).getString("pass","");
        if(lines!=null&&prefs(c).getBoolean("unsaved",false)&&!prefs(c).getBoolean("signed_out",false))try{
            String kept=prefs(c).getString("pass","");if(verify(c,kept,false).optBoolean("entitled",false)&&Root.run("settings put secure "+PatronGate.DEVICE_PASS_KEY+" '"+device(c)+"'; settings put secure "+KEY+" '"+kept+"'")!=null){token=kept;prefs(c).edit().remove("unsaved").apply();Health.solved("PatronAccess","Save");}
        }catch(Exception old){prefs(c).edit().remove("unsaved").apply();}
        if(prefs(c).getBoolean("signed_out",false)){if(!"null".equals(token)&&token.length()>0)Root.run("settings delete secure "+KEY);token="";}
        boolean allowed=false;JSONObject claims=null;try{claims=verify(c,token,false);allowed=claims.optBoolean("entitled",false);}catch(Exception ignored){}
        boolean before=unlocked;unlocked=allowed;
        if(!allowed){
            PatronKeep.aside(c);
            if(claims!=null&&!claims.optBoolean("entitled",false))Root.run("settings delete secure "+KEY);
            if(prefs(c).getBoolean("entitled_seen",false)&&!prefs(c).getBoolean("lapse_saved",false)){
                List<String> st=Root.run("settings get secure "+CallRecording.KEY+"; settings get secure "+GoogleFeedAds.KEY);
                if(st!=null&&st.size()>=2)prefs(c).edit().putBoolean("lapse_saved",true).putString("lapse_call",st.get(0).trim()).putString("lapse_feed",st.get(1).trim()).apply();
            }
            Root.run("settings put secure "+CallRecording.KEY+" 0; settings put secure "+GoogleFeedAds.KEY+" 0");
            if(AdBlock.isOn())AdBlock.setEnabled(c,false);
            prefs(c).edit().putBoolean("defaults_applied",false).apply();
            if(configured()&&!offline(c))try{verify(c,token,false,true);prefs(c).edit().putString("pass",token).apply();if(System.currentTimeMillis()-prefs(c).getLong("checked",0)>DAY*1000)refresh(c);}catch(Exception ignored){}
        }else{
            prefs(c).edit().putString("pass",token).apply();
            PatronKeep.back(c);
            if(prefs(c).getBoolean("lapse_saved",false)){
                String cmd=keep(CallRecording.KEY,prefs(c).getString("lapse_call","null"))+keep(GoogleFeedAds.KEY,prefs(c).getString("lapse_feed","null"));
                if(Root.run(cmd)!=null){prefs(c).edit().remove("lapse_saved").remove("lapse_call").remove("lapse_feed").putBoolean("defaults_applied",true).apply();updateBlocker(c,true);}
            }else if(!prefs(c).getBoolean("defaults_applied",false)){
                if(!Defaults.legacy()){prefs(c).edit().putBoolean("defaults_applied",true).apply();updateBlocker(c,true);}
                else if(Root.run("settings put secure "+GoogleFeedAds.KEY+" 1")!=null){
                    prefs(c).edit().putBoolean("defaults_applied",true).apply();updateBlocker(c,true);
                }
            }else updateBlocker(c,false);
            schedule(c);
            long quiet=System.currentTimeMillis()/1000-claims.optLong("iat");if(quiet>3*DAY&&!offline(c))Health.problem("PatronAccess","Asked in time","Your membership couldn't be confirmed for "+quiet/DAY+" days. After 7 days its features turn off until your phone reaches the server again");else Health.solved("PatronAccess","Asked in time");
            long age=System.currentTimeMillis()-prefs(c).getLong("checked",0);
            if(age>DAY*1000||claims.optLong("exp")-System.currentTimeMillis()/1000<7*DAY)refresh(c);
        }
        boolean seen=prefs(c).contains("entitled_seen"),was=prefs(c).getBoolean("entitled_seen",false);
        if(!seen||was!=allowed)prefs(c).edit().putBoolean("entitled_seen",allowed).apply();
        if(seen&&was!=allowed){if(!allowed)try{PixelVpnService.stop(c);}catch(Throwable ignored){}refreshPremiumApps(c);}
        SuiteApps.membership(c,allowed);
        if(before!=allowed)changed();
    }
    private static String keep(String key,String value){return value!=null&&value.matches("[0-9]+")?"settings put secure "+key+" "+value+";":"settings delete secure "+key+";";}
    private static void updateBlocker(Context context,final boolean activate){
        if(!blockerRunning.compareAndSet(false,true))return;final Context c=context.getApplicationContext();
        BLOCKER.execute(new Runnable(){public void run(){try{if(!valid(c))return;if(activate||!AdBlock.isOn())AdBlock.setEnabled(c,true);else AdBlock.ensure(c);if(prefs(c).getBoolean("refresh_after_blocker",false)){prefs(c).edit().remove("refresh_after_blocker").apply();refreshPremiumApps(c);}}finally{if(!valid(c)&&AdBlock.isOn())AdBlock.setEnabled(c,false);blockerRunning.set(false);}}});
    }

    static boolean creator(Context c){return prefs(c).getBoolean("creator",false);}
    static void refresh(final Context context){refresh(context,null);}
    static boolean hasSession(Context c){try{verify(c,prefs(c).getString("pass",""),false,true);return loggedIn(c);}catch(Exception invalid){return false;}}
    static long passExpiry(Context c){try{return verify(c,prefs(c).getString("pass",""),false,true).getLong("exp");}catch(Exception invalid){return 0;}}
    static String membershipMessage(Context c){return "free".equals(prefs(c).getString("membership",""))?"You’re a free member. Choose the paid tier to unlock":"No paid membership found. Choose the paid tier to unlock.";}
    static final String[] PREMIUM_APPS={ChromeCosmetic.PACKAGE,"com.google.android.apps.magazines",CallRecording.PACKAGE,AliasProvider.GOOGLE,SuperDarkApps.GBOARD,AutoAny.CAR};
    static void refreshPremiumApps(Context c){
        boolean call=false;
        try{android.media.AudioManager audio=(android.media.AudioManager)c.getSystemService(Context.AUDIO_SERVICE);int mode=audio==null?0:audio.getMode();call=mode==android.media.AudioManager.MODE_IN_CALL||mode==android.media.AudioManager.MODE_IN_COMMUNICATION||mode==android.media.AudioManager.MODE_RINGTONE;}catch(Throwable ignored){}
        StringBuilder cmd=new StringBuilder();
        for(String pkg:PREMIUM_APPS){if(call&&CallRecording.PACKAGE.equals(pkg))continue;cmd.append("am force-stop ").append(pkg).append(';');}
        if(cmd.length()>0)Root.run(cmd.toString());
    }
    private static void savePass(Context c,String fresh,JSONObject claims)throws Exception{savePass(c,fresh,claims,false);}
    private static void savePass(Context c,String fresh,JSONObject claims,boolean login)throws Exception{
        boolean paid=claims.optBoolean("entitled",false);
        String command=paid?"settings put secure "+PatronGate.DEVICE_PASS_KEY+" '"+device(c)+"'; settings put secure "+KEY+" '"+fresh+"'":"settings delete secure "+KEY;
        if(Root.run(command)==null){

            if(login&&paid){prefs(c).edit().putString("pass",fresh).putBoolean("unsaved",true).putLong("checked",System.currentTimeMillis()).putBoolean("logged_in",true).remove("signed_out").putString("membership",claims.optString("membership","paid")).apply();Health.problem("PatronAccess","Save","A Patreon sign-in was confirmed but couldn't be saved: Pixel Suite has no root access");}
            throw new Exception("Root access is needed to save membership changes.");
        }
        Health.solved("PatronAccess","Save");
        prefs(c).edit().remove("unsaved").putString("pass",fresh).putLong("checked",System.currentTimeMillis()).putBoolean("logged_in",true).remove("signed_out").putString("membership",claims.optString("membership",paid?"paid":"none")).putBoolean("creator","creator".equals(claims.optString("membership"))).remove("refresh_error").apply();
        if(!paid&&claims.optString("sub").startsWith("88000000000"))forget(c,null);
        if(login&&paid){if(Defaults.legacy()&&!prefs(c).getBoolean("lapse_saved",false))Root.run("settings put secure "+CallRecording.KEY+" 1; settings put secure "+GoogleFeedAds.KEY+" 1");prefs(c).edit().putBoolean("defaults_applied",false).putBoolean("refresh_after_blocker",true).apply();}
        reconcile(c);changed();
        if(login)refreshPremiumApps(c);
    }
    static void refresh(final Context context,final Runnable completion){
        synchronized(PatronAccess.class){
            if(completion!=null)refreshWaiters.add(completion);
            if(refreshing)return;
            if(!configured()){for(Runnable r:refreshWaiters)MAIN.post(r);refreshWaiters.clear();return;}
            refreshing=true;
        }
        final Context c=context.getApplicationContext();NET.execute(new Runnable(){public void run(){
            HttpURLConnection connection=null;try{
                String pass=prefs(c).getString("pass","");verify(c,pass,false,true);
                connection=(HttpURLConnection)new URL(PatronConfig.SERVER+"/refresh").openConnection();connection.setRequestMethod("POST");connection.setConnectTimeout(15000);connection.setReadTimeout(20000);connection.setRequestProperty("Authorization","Bearer "+pass);connection.setInstanceFollowRedirects(false);
                int code=connection.getResponseCode();
                if(code==401||code==403){Root.run("settings delete secure "+KEY);prefs(c).edit().remove("pass").remove("logged_in").remove("membership").putString("refresh_error","Sign-in expired. Please sign in again.").apply();reconcile(c);changed();}
                else if(code==200){JSONObject answer=new JSONObject(read(connection.getInputStream()));String fresh=answer.getString("pass");if(answer.has("code"))keepCode(c,answer);savePass(c,fresh,verify(c,fresh,true));}
                else throw new Exception("Couldn’t check membership. Try again shortly.");
            }catch(Exception failure){prefs(c).edit().putString("refresh_error",failure.getMessage()==null?"Couldn’t check membership. Try again shortly.":failure.getMessage()).apply();}
            finally{if(connection!=null)connection.disconnect();synchronized(PatronAccess.class){refreshing=false;for(Runnable r:refreshWaiters)MAIN.post(r);refreshWaiters.clear();}}
        }});
    }
    static String read(java.io.InputStream in)throws Exception{try{java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();byte[] b=new byte[1024];int n;while((n=in.read(b))!=-1){if(out.size()+n>16384)throw new Exception("response");out.write(b,0,n);}return out.toString("UTF-8");}finally{in.close();}}
    static void accept(final Context context,final android.net.Uri uri,final java.util.function.Consumer<String> done){
        final Context c=context.getApplicationContext();NET.execute(new Runnable(){public void run(){String error=null;try{
            String state=uri.getQueryParameter("state"),expected=prefs(c).getString("nonce","");long started=prefs(c).getLong("login_at",0);
            if(expected.isEmpty()&&state!=null&&state.equals(prefs(c).getString("claimed_nonce",""))){MAIN.post(new Runnable(){public void run(){done.accept(null);}});return;}
            if(expected.isEmpty()||!expected.equals(state)||System.currentTimeMillis()-started>10*60*1000)throw new Exception("Sign-in expired. Tap Unlock to try again.");
            prefs(c).edit().remove("nonce").remove("join_return").putString("claimed_nonce",expected).apply();String code=uri.getQueryParameter("error");
            if(code!=null)throw new Exception("not_active".equals(code)?"No active membership found. Join, then tap Unlock again.":"Sign-in wasn't completed. You can try again.");
            String token=uri.getQueryParameter("pass");try{verify(c,token,true);}catch(Exception invalid){throw new Exception("Couldn't verify this sign-in. Tap Unlock to try again.");}
            savePass(c,token,verify(c,token,true),true);ensureProfile(c);
        }catch(Exception e){error=e.getMessage()==null?"Couldn't confirm membership. Try again.":e.getMessage();}final String message=error;MAIN.post(new Runnable(){public void run(){done.accept(message);}});}});
    }

    static final class Refused extends Exception{final String why;Refused(String why,String message){super(message);this.why=why;}}

    private static boolean dead(Context c,Exception e,String code){if(!(e instanceof Refused)||!("code".equals(((Refused)e).why)||"ended".equals(((Refused)e).why)))return false;forget(c,code);return true;}
    private static void forget(Context c,String code){String mine=ownCode(c);if(mine==null||code!=null&&!mine.equalsIgnoreCase(code.trim()))return;prefs(c).edit().remove("own_code").commit();if(ownCode(c)==null)Health.solved("JoinBloom","Old code");else Health.problem("JoinBloom","Old code","The code of a membership that ended is still offered");}

    static void alive(Context context,final Runnable over){final Context c=context.getApplicationContext();final String mine=ownCode(c);if(mine==null||!configured())return;NET.execute(new Runnable(){public void run(){try{post("/member/alive",new JSONObject().put("did",device(c)).put("code",mine));}catch(Exception e){if(dead(c,e,mine))MAIN.post(over);}}});}
    static JSONObject post(String path,JSONObject body)throws Exception{
        HttpURLConnection connection=(HttpURLConnection)new URL(PatronConfig.SERVER+path).openConnection();try{
            connection.setRequestMethod("POST");connection.setConnectTimeout(15000);connection.setReadTimeout(20000);connection.setInstanceFollowRedirects(false);connection.setDoOutput(true);connection.setRequestProperty("Content-Type","application/json");connection.getOutputStream().write(body.toString().getBytes("UTF-8"));
            int status=connection.getResponseCode();java.io.InputStream in=status==200?connection.getInputStream():connection.getErrorStream();JSONObject answer=in==null?new JSONObject():new JSONObject(read(in));
            if(status!=200)throw new Refused(answer.optString("error"),answer.optString("message","Couldn’t connect. Check your internet connection and try again."));return answer;
        }catch(java.io.IOException e){throw new Exception("Couldn’t connect. Check your internet connection and try again.");}finally{connection.disconnect();}
    }

    static void telegram(Context context,final java.util.function.BiConsumer<String,String> done){
        final Context c=context.getApplicationContext();NET.execute(new Runnable(){public void run(){String error=null,url=null;HttpURLConnection connection=null;try{
            connection=(HttpURLConnection)new URL(PatronConfig.SERVER+"/telegram/join").openConnection();connection.setRequestMethod("POST");connection.setInstanceFollowRedirects(false);connection.setConnectTimeout(15000);connection.setReadTimeout(25000);connection.setRequestProperty("Authorization","Bearer "+prefs(c).getString("pass",""));
            int status=connection.getResponseCode();java.io.InputStream in=status==200?connection.getInputStream():connection.getErrorStream();JSONObject answer=in==null?new JSONObject():new JSONObject(read(in));
            if(status==200){String link=answer.optString("url");if(link.startsWith("https://t.me/")){url=link;Health.solved("PatronAccess","Members' Telegram");}else{Health.problem("PatronAccess","Members' Telegram","The way into the members' Telegram came back wrong");error="Couldn’t connect. Check your internet connection and try again.";}}
            else{String code=answer.optString("error");error=answer.optString("message","Couldn’t connect. Check your internet connection and try again.");if("members_only".equals(code)&&unlocked()||"not_found".equals(code)||"temporarily_unavailable".equals(code))Health.problem("PatronAccess","Members' Telegram","You're a member, but the members' Telegram doesn't let you in: "+code);}
        }catch(Exception e){error="Couldn’t connect. Check your internet connection and try again.";}finally{if(connection!=null)connection.disconnect();}
            final String e=error,u=url;MAIN.post(new Runnable(){public void run(){done.accept(u,e);}});}});
    }
    static void coffeeCode(Context context,final String mail,final java.util.function.BiConsumer<String,Integer> done){
        NET.execute(new Runnable(){public void run(){String error=null;int wait=60;try{wait=post("/member/start",new JSONObject().put("email",mail)).optInt("retry_after",60);}catch(Exception e){error=e.getMessage();}final String e=error;final int w=wait;MAIN.post(new Runnable(){public void run(){done.accept(e,w);}});}});
    }
    static void coffee(Context context,final String mail,final String code,final java.util.function.Consumer<String> done){coffee(context,"/member/verify",mail,code,done);}

    static void coffeeOwn(Context context,final String code,final java.util.function.Consumer<String> done){coffee(context,"/member/code",null,code,done);}
    static boolean isOwnCode(String s){return s!=null&&s.trim().toUpperCase(java.util.Locale.ROOT).matches("PXS-[A-Z2-9]{4}-[A-Z2-9]{4}-[A-Z2-9]{4}");}
    static String ownCode(Context c){String s=prefs(c).getString("own_code",null);return isOwnCode(s)?s:null;}
    private static void keepCode(Context c,JSONObject answer){String s=answer.optString("code");if(isOwnCode(s)){prefs(c).edit().putString("own_code",s).apply();Health.solved("JoinBloom","Own code");}else Health.problem("JoinBloom","Own code","The server sent no exclusive code: signing in again needs the email");}
    private static void coffee(Context context,final String path,final String mail,final String code,final java.util.function.Consumer<String> done){
        final Context c=context.getApplicationContext();NET.execute(new Runnable(){public void run(){String error=null;try{
            JSONObject ask=new JSONObject().put("did",device(c));if(mail==null)ask.put("code",code);else ask.put("email",mail).put("otp",code);JSONObject answer=post(path,ask);String token=answer.getString("pass");keepCode(c,answer);
            JSONObject claims;try{claims=verify(c,token,true);}catch(Exception invalid){Health.problem("JoinBloom","Coffee","A Buy Me a Coffee membership was confirmed, but its pass doesn't fit this phone: "+invalid.getMessage());throw new Exception("Couldn't confirm membership. Try again.");}
            prefs(c).edit().remove("join_return").remove("nonce").apply();savePass(c,token,claims,true);Health.solved("JoinBloom","Coffee");profileAttempt=0;ensureProfile(c);
        }catch(Exception e){if(mail==null)dead(c,e,code);error=e.getMessage()==null?"Couldn't confirm membership. Try again.":e.getMessage();}final String e=error;MAIN.post(new Runnable(){public void run(){done.accept(e);}});}});
    }

    static boolean coffee(Context c){return "coffee".equals(prefs(c).getString("membership",""));}
    static boolean claimPending(Context c){long started=prefs(c).getLong("login_at",0);return !prefs(c).getString("nonce","").isEmpty()&&started>0&&System.currentTimeMillis()-started<10*60*1000;}
    private static android.net.Uri ask(Context c){
    HttpURLConnection connection=null;android.net.Uri result=null;
    try{
        if(!configured()||!claimPending(c))return null;
        String nonce=prefs(c).getString("nonce","");
        JSONObject body=new JSONObject().put("state",nonce).put("device",device(c));
        connection=(HttpURLConnection)new URL(PatronConfig.SERVER+"/claim").openConnection();connection.setRequestMethod("POST");connection.setInstanceFollowRedirects(false);connection.setConnectTimeout(10000);connection.setReadTimeout(10000);connection.setDoOutput(true);connection.setRequestProperty("Content-Type","application/json");
        byte[] bytes=body.toString().getBytes("UTF-8");connection.getOutputStream().write(bytes);
        if(connection.getResponseCode()==200){
            JSONObject answer=new JSONObject(read(connection.getInputStream()));
            android.net.Uri.Builder uri=android.net.Uri.parse("pixelsuite://unlock").buildUpon().appendQueryParameter("state",nonce);
            if(answer.has("pass"))uri.appendQueryParameter("pass",answer.getString("pass"));else uri.appendQueryParameter("error",answer.optString("error","sign_in_failed"));
            result=uri.build();
        }
    }catch(Exception ignored){}
    finally{if(connection!=null)connection.disconnect();}
    return result;
    }
    static void claim(final Context context,final java.util.function.Consumer<String> done,final Runnable pending){
        final Context c=context.getApplicationContext();NET.execute(new Runnable(){public void run(){
            android.net.Uri result=ask(c);
            if(result!=null&&claimPending(c))accept(c,result,done);else if(pending!=null)MAIN.post(pending);
        }});
    }

    private static volatile int waiting;private static volatile long cameBack;private static android.net.Uri kept;
    static boolean justBack(){return cameBack!=0&&android.os.SystemClock.elapsedRealtime()-cameBack<20000;}
    static synchronized android.net.Uri kept(){android.net.Uri u=kept;kept=null;return u;}
    static boolean waits(int turn,Context c){return turn==waiting&&claimPending(c);}
    static void await(final Context context){
        final Context c=context.getApplicationContext();final int turn=++waiting;cameBack=0;
        PatronWait.begin(c);
        MAIN.postDelayed(new Runnable(){public void run(){
            final Runnable again=this;if(!waits(turn,c)){PatronWait.end(c);return;}
            android.app.ActivityManager.RunningAppProcessInfo me=new android.app.ActivityManager.RunningAppProcessInfo();android.app.ActivityManager.getMyMemoryState(me);
            if(SettingsActivity.sFront){MAIN.postDelayed(again,1000);return;}
            NET.execute(new Runnable(){public void run(){
                android.net.Uri answer=ask(c);if(!waits(turn,c)){PatronWait.end(c);return;}if(answer==null){MAIN.postDelayed(again,System.currentTimeMillis()-prefs(c).getLong("login_at",0)<90000?1000:4000);return;}
                synchronized(PatronAccess.class){kept=answer;}cameBack=android.os.SystemClock.elapsedRealtime();Health.trace("PatronAccess","confirmed, coming back by itself");
                String page=c.getPackageName()+"/"+PatronCallbackActivity.class.getName();
                if(Root.run("am start -n "+page+" -f 0x10000000 -a android.intent.action.VIEW -d pixelsuite://unlock")==null)try{c.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse("pixelsuite://unlock")).setClassName(c,PatronCallbackActivity.class.getName()).addFlags(0x10000000));}catch(Throwable t){Health.trace("PatronAccess","couldn't start: "+t);}
                MAIN.postDelayed(new Runnable(){public void run(){PatronWait.end(c);boolean there;synchronized(PatronAccess.class){there=kept==null;}
                    if(there){Health.solved("PatronAccess","Back");return;}
                    Health.problem("PatronAccess","Back","Pixel Suite couldn't come back by itself after the Patreon sign-in");final android.net.Uri left=kept();if(left!=null)accept(c,left,new java.util.function.Consumer<String>(){public void accept(String error){}});
                }},4000);
            }});
        }},2500);
    }

    private static volatile boolean thanks;static boolean thanks(){boolean t=thanks;thanks=false;return t;}static boolean thanksWaits(){return thanks;}

    private static volatile String trouble;private static volatile long welcomed;static String trouble(){String t=trouble;trouble=null;return t;}
    static void welcome(String error){
        long now=android.os.SystemClock.elapsedRealtime();if(error==null&&welcomed!=0&&now-welcomed<20000)return;
        if(error==null){welcomed=now;thanks=true;trouble=null;}else{trouble=error;thanks=false;}
        MAIN.postDelayed(new Runnable(){public void run(){if(!thanks&&trouble==null)Health.solved("PatronAccess","After signing in");else Health.problem("PatronAccess","After signing in","Your page didn't come back after the Patreon sign-in, so the scroll wasn't shown");}},5000);
    }
    private static final long PAY=30*60*1000L;private static volatile int paying;private static volatile boolean asking;private static volatile Runnable other;
    static boolean payPending(Context c){long at=prefs(c).getLong("pay_at",0),now=System.currentTimeMillis();return at>0&&now>=at&&now-at<PAY&&!loggedIn(c);}
    static void paying(Context context){prefs(context).edit().putLong("pay_at",System.currentTimeMillis()).remove("pay_other").apply();awaitPay(context);}
    static void payAway(){other=null;}
    static void payBack(Context context,Runnable code){other=code;if(prefs(context).getBoolean("pay_other",false))MAIN.post(new Runnable(){public void run(){otherAddress(context);}});else if(!asking)awaitPay(context);}
    private static void otherAddress(Context c){Runnable code=other;if(code==null||!payPending(c))return;other=null;paying++;prefs(c).edit().remove("pay_at").remove("pay_other").apply();code.run();}

    private static org.json.JSONArray accounts()throws Exception{
        java.util.LinkedHashSet<String> found=new java.util.LinkedHashSet<String>();List<String> lines=Root.run("dumpsys account | grep -oE 'Account .name=[^,]+, type=com.google.'");
        if(lines!=null)for(String line:lines){java.util.regex.Matcher m=java.util.regex.Pattern.compile("name=([^,\\s]+@[^,\\s]+), type=com\\.google\\W").matcher(line);if(m.find()&&found.size()<10)found.add(Base64.encodeToString(java.security.MessageDigest.getInstance("SHA-256").digest(m.group(1).trim().toLowerCase(java.util.Locale.ROOT).getBytes("UTF-8")),Base64.URL_SAFE|Base64.NO_WRAP|Base64.NO_PADDING));}
        return new org.json.JSONArray(found);
    }
    private static void awaitPay(final Context context){
        final Context c=context.getApplicationContext();final int turn=++paying;final long began=android.os.SystemClock.elapsedRealtime();asking=true;PatronWait.begin(c);
        MAIN.postDelayed(new Runnable(){int failed;org.json.JSONArray mine;public void run(){
            final Runnable again=this;if(turn!=paying||!payPending(c)||android.os.SystemClock.elapsedRealtime()-began>10*60*1000){if(turn==paying){asking=false;PatronWait.end(c);}return;}
            NET.execute(new Runnable(){public void run(){
                try{
                    if(mine==null)mine=accounts();JSONObject answer=post("/member/claim",new JSONObject().put("did",device(c)).put("mail",mine).put("since",prefs(c).getLong("pay_at",0)/1000));failed=0;
                    if(answer.has("pass")){
                        String token=answer.getString("pass");keepCode(c,answer);JSONObject claims;try{claims=verify(c,token,true);}catch(Exception invalid){Health.problem("JoinBloom","By itself","A payment was confirmed, but its pass doesn't fit this phone: "+invalid.getMessage());throw invalid;}
                        prefs(c).edit().remove("join_return").remove("nonce").remove("pay_at").remove("pay_other").apply();try{savePass(c,token,claims,true);}finally{asking=false;PatronWait.end(c);}
                        loadProfile(c);changed();profileAttempt=android.os.SystemClock.elapsedRealtime();
                        thanks=true;String page=c.getPackageName()+"/"+PatronCallbackActivity.class.getName();
                        if(Root.run("am start -n "+page+" -f 0x10000000 -a android.intent.action.VIEW -d pixelsuite://unlock")==null)MAIN.post(new Runnable(){public void run(){try{c.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse("pixelsuite://unlock")).setClassName(c,PatronCallbackActivity.class.getName()).addFlags(0x10000000));}catch(Throwable t){Health.problem("JoinBloom","By itself","Unlocked after a payment, but Pixel Suite couldn't come back: "+t);}}});
                        MAIN.postDelayed(new Runnable(){public void run(){if(thanks())Health.problem("JoinBloom","By itself","Unlocked after a payment, but Pixel Suite didn't come to the front");else{Health.solved("JoinBloom","By itself");Health.solved("JoinBloom","Coffee");}}},5000);
                        return;
                    }
                    if(answer.optBoolean("paid")){prefs(c).edit().putBoolean("pay_other",true).apply();MAIN.post(new Runnable(){public void run(){otherAddress(c);}});}
                }catch(Exception e){if(++failed==20&&!offline(c))Health.problem("JoinBloom","By itself","The server doesn't say whether a payment came in: "+e.getMessage());}
                MAIN.postDelayed(again,3000);
            }});
        }},4000);
    }
    private static void schedule(Context c){final long every=coffee(c)?3600000L:DAY*1000; try{android.app.job.JobScheduler scheduler=(android.app.job.JobScheduler)c.getSystemService(Context.JOB_SCHEDULER_SERVICE);if(scheduler==null)return;for(android.app.job.JobInfo job:scheduler.getAllPendingJobs())if(job.getId()==0x5AD1&&job.getIntervalMillis()==every)return;scheduler.schedule(new android.app.job.JobInfo.Builder(0x5AD1,new android.content.ComponentName(c,PatronRefreshJob.class)).setRequiredNetworkType(android.app.job.JobInfo.NETWORK_TYPE_ANY).setPersisted(true).setPeriodic(every).build());}catch(Exception ignored){}}
    static boolean loggedIn(Context c){return prefs(c).getBoolean("logged_in",false);}
    static boolean valid(Context c){try{List<String> data=Root.run("settings get secure "+KEY);return data!=null&&!data.isEmpty()&&verify(c,data.get(0),false).optBoolean("entitled",false);}catch(Exception e){return false;}}
    private static final java.util.concurrent.atomic.AtomicBoolean profileRunning=new java.util.concurrent.atomic.AtomicBoolean();
    private static volatile long profileAttempt;
    static void ensureProfile(final Context context){
        final Context c=context.getApplicationContext();
        if(!loggedIn(c)||!profileRunning.compareAndSet(false,true))return;
        long now=android.os.SystemClock.elapsedRealtime();
        boolean photo=coffee(c)||new java.io.File(c.getFilesDir(),"patron-photo.png").isFile();
        if(profileAttempt!=0&&now-profileAttempt<(photo?15*60*1000:30*1000)){profileRunning.set(false);return;}
        profileAttempt=now;
        NET.execute(new Runnable(){public void run(){try{loadProfile(c);}finally{profileRunning.set(false);changed();}}});
    }

    private static String owner(){try{List<String> rows=Root.run("content query --uri content://com.android.contacts/profile --projection display_name");if(rows!=null)for(String row:rows){int at=row.indexOf("display_name=");if(at<0)continue;String name=row.substring(at+13).trim();if(!name.isEmpty()&&!"NULL".equals(name)&&name.length()<=60)return name;}}catch(Throwable t){Health.caught(t);}return null;}
    private static boolean photoHost(URL url){String h=url.getHost().toLowerCase(java.util.Locale.ROOT);return "https".equals(url.getProtocol())&&(h.endsWith(".patreonusercontent.com")||h.equals("patreon.com")||h.endsWith(".patreon.com"));}
    private static void loadProfile(Context c){
        HttpURLConnection connection=null;try{
            connection=(HttpURLConnection)new URL(PatronConfig.SERVER+"/profile").openConnection();connection.setRequestMethod("POST");connection.setInstanceFollowRedirects(false);connection.setConnectTimeout(15000);connection.setReadTimeout(15000);connection.setRequestProperty("Authorization","Bearer "+prefs(c).getString("pass",""));if(connection.getResponseCode()!=200)return;
            JSONObject profile=new JSONObject(read(connection.getInputStream()));String name=profile.optString("name","Patreon account");if(profile.optBoolean("guess")){String own=owner();if(own!=null)name=own;}prefs(c).edit().putString("name",name).apply();
            String full=profile.optString("photo"),small=profile.optString("thumbnail");
            if(!downloadPhoto(c,full)&&!small.equals(full))downloadPhoto(c,small);
        }catch(Exception ignored){}finally{if(connection!=null)connection.disconnect();}
    }
    private static boolean downloadPhoto(Context c,String url){
        HttpURLConnection picture=null;try{
            if(url.isEmpty())return false;URL image=new URL(url);
            for(int hop=0;hop<4;hop++){
                if(!photoHost(image))return false;
                picture=(HttpURLConnection)image.openConnection();picture.setInstanceFollowRedirects(false);picture.setConnectTimeout(10000);picture.setReadTimeout(10000);picture.setRequestProperty("Accept","image/*");
                int status=picture.getResponseCode();
                if(status==200)break;
                String location=picture.getHeaderField("Location");picture.disconnect();picture=null;
                if(status<300||status>399||location==null)return false;image=new URL(image,location);
            }
            if(picture==null||picture.getResponseCode()!=200)return false;
            java.io.InputStream in=picture.getInputStream();java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
            try{byte[] chunk=new byte[4096];int n;while((n=in.read(chunk))!=-1){if(bytes.size()+n>1024*1024)throw new Exception("photo");bytes.write(chunk,0,n);}}finally{in.close();}
            byte[] raw=bytes.toByteArray();android.graphics.BitmapFactory.Options options=new android.graphics.BitmapFactory.Options();options.inJustDecodeBounds=true;android.graphics.BitmapFactory.decodeByteArray(raw,0,raw.length,options);
            if(options.outWidth<1||options.outHeight<1||options.outWidth>8192||options.outHeight>8192)return false;
            options.inSampleSize=Math.max(1,Math.max(options.outWidth,options.outHeight)/256);options.inJustDecodeBounds=false;
            android.graphics.Bitmap bitmap=android.graphics.BitmapFactory.decodeByteArray(raw,0,raw.length,options);if(bitmap==null)return false;
            android.util.AtomicFile photo=new android.util.AtomicFile(new java.io.File(c.getFilesDir(),"patron-photo.png"));java.io.FileOutputStream out=null;
            try{out=photo.startWrite();if(!bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out))throw new Exception("photo");photo.finishWrite(out);out=null;return true;}finally{if(out!=null)photo.failWrite(out);bitmap.recycle();}
        }catch(Exception ignored){return false;}finally{if(picture!=null)picture.disconnect();}
    }
    static void logout(final Context context){final Context c=context.getApplicationContext();final String pass=prefs(c).getString("pass","");
        prefs(c).edit().remove("pass").remove("name").remove("logged_in").remove("nonce").remove("membership").remove("refresh_error").putBoolean("signed_out",true).commit();
        NET.execute(new Runnable(){public void run(){
        try{if(prefs(c).getBoolean("entitled_seen",false)&&!prefs(c).getBoolean("lapse_saved",false)){
            List<String> st=Root.run("settings get secure "+CallRecording.KEY+"; settings get secure "+GoogleFeedAds.KEY);
            if(st!=null&&st.size()>=2)prefs(c).edit().putBoolean("lapse_saved",true).putString("lapse_call",st.get(0).trim()).putString("lapse_feed",st.get(1).trim()).commit();
        }}catch(Throwable ignored){}
        Root.run("settings delete secure "+KEY+"; settings put secure "+CallRecording.KEY+" 0; settings put secure "+GoogleFeedAds.KEY+" 0");
        c.deleteFile("patron-photo.png");profileAttempt=0;
        try{AdBlock.setEnabled(c,false);}catch(Throwable ignored){}
        reconcile(c);changed();
        refreshPremiumApps(c);
        HttpURLConnection connection=null;try{connection=(HttpURLConnection)new URL(PatronConfig.SERVER+"/logout").openConnection();connection.setRequestMethod("POST");connection.setInstanceFollowRedirects(false);connection.setConnectTimeout(10000);connection.setReadTimeout(10000);connection.setRequestProperty("Authorization","Bearer "+pass);connection.getResponseCode();}catch(Exception ignored){}finally{if(connection!=null)connection.disconnect();}
    }});}
}
