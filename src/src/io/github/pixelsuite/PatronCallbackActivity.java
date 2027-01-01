package io.github.pixelsuite;
public final class PatronCallbackActivity extends android.app.Activity {
    @Override public void onCreate(android.os.Bundle state){super.onCreate(state);android.net.Uri uri=getIntent().getData();
        if(uri==null||!"pixelsuite".equals(uri.getScheme())||!"unlock".equals(uri.getHost())){finish();return;}
        if(uri.getQueryParameter("state")==null&&PatronAccess.thanksWaits()){if(isTaskRoot())startActivity(new android.content.Intent(this,SettingsActivity.class));finish();return;}
        final android.net.Uri own=uri.getQueryParameter("state")==null?PatronAccess.kept():null;if(own!=null)uri=own;else if(PatronAccess.justBack()){finish();return;}
        android.widget.TextView waiting=new android.widget.TextView(this);waiting.setText(I18n.cs("Confirming Patreon membership…"));waiting.setTextSize(18);waiting.setGravity(android.view.Gravity.CENTER);setContentView(waiting);
        PatronAccess.accept(this,uri,new java.util.function.Consumer<String>(){public void accept(String error){
            PatronAccess.welcome(error==null&&PatronAccess.unlocked()?null:error==null?PatronAccess.membershipMessage(PatronCallbackActivity.this):error);back();finish();}});
    }

    private void back(){
        android.app.ActivityManager.AppTask open=null;
        try{for(android.app.ActivityManager.AppTask t:((android.app.ActivityManager)getSystemService(ACTIVITY_SERVICE)).getAppTasks()){
            android.app.ActivityManager.RecentTaskInfo i=t.getTaskInfo();if(i==null||i.baseActivity==null||!SettingsActivity.class.getName().equals(i.baseActivity.getClassName()))continue;
            if(i.id==getTaskId())return;open=t;}
            if(open!=null){open.moveToFront();return;}
        }catch(Throwable t){Health.trace("PatronAccess","your page: "+t);}
        startActivity(new android.content.Intent(this,SettingsActivity.class).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK));
    }
}
