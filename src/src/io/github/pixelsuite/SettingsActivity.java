package io.github.pixelsuite;

import android.app.Activity;

import android.app.AlertDialog;

import android.content.DialogInterface;

import android.content.Intent;

import android.content.res.ColorStateList;

import android.content.res.Configuration;

import android.graphics.Color;

import android.graphics.Typeface;

import android.graphics.drawable.ColorDrawable;

import android.graphics.drawable.Drawable;

import android.graphics.drawable.GradientDrawable;

import android.graphics.drawable.RippleDrawable;

import android.os.Bundle;

import android.os.Handler;

import android.os.Looper;

import android.util.TypedValue;

import android.view.Gravity;

import android.view.View;

import android.view.ViewGroup;

import android.view.Window;

import android.view.WindowInsets;

import android.widget.CompoundButton;

import android.widget.FrameLayout;

import android.widget.ImageView;

import android.widget.LinearLayout;

import android.widget.ScrollView;

import android.widget.Switch;

import android.widget.TextView;

import android.widget.Toast;

import java.util.LinkedHashMap;

import java.util.Map;

import java.util.concurrent.ExecutorService;

import java.util.concurrent.LinkedBlockingQueue;

import java.util.concurrent.ThreadPoolExecutor;

import java.util.concurrent.TimeUnit;

public class SettingsActivity extends Activity {
    private boolean mDark;

    private boolean mAppSuperDark;

    private View mAppRoot;
    private AppSearch mSearch;
    private boolean mSearchRootReady;
    private boolean mSearchStatesLoading;
    private long mSearchStatesAt;
    private android.widget.ScrollView mPageScroll;
    private TextView mAdProtectionStatus;
    private boolean mDnaPixelStack;

    private IconPackPage mIconPackPage;
    private BackupRestorePage mBackupPage;
    private PixelSearchPage mSearchPage;
    private TextView mBackupSummary;

    private final Runnable mPatronChanged=new Runnable(){public void run(){if(!isFinishing()&&!isDestroyed()){updateAdProtectionStatus();load();paidSwitches();CarStudio.live(AutoLook.KEY);if(mCallRecordingSettings!=null)mCallRecordingSettings.reload();if(mAppRoot!=null)PatronUi.apply(mAppRoot);}}};

    private final java.util.Set<String> mInitialReads=new java.util.HashSet<String>();

    private final long mOpenedAt=android.os.SystemClock.uptimeMillis();private boolean mSeen;
    private boolean held(){return !mInitialReads.isEmpty()&&android.os.SystemClock.uptimeMillis()-mOpenedAt<450;}
    private void opened(){if(mSeen)return;mSeen=true;long took=android.os.SystemClock.uptimeMillis()-mOpenedAt;if(took>900)Health.problem("SettingsActivity","Page opening","A page took "+took+" ms to open: "+getIntent().getStringExtra("page"));else Health.solved("SettingsActivity","Page opening");}
    private void initialReadDone(String source){mInitialReads.remove(source);if(mAppRoot!=null){mAppRoot.jumpDrawablesToCurrentState();mAppRoot.invalidate();}}

    private android.database.ContentObserver mPaletteObserver,mDnaObserver;

    private float mDp;

    private int mBg, mCard, mText, mTextSecondary, mAccent, mOnAccent;

    static void invalidateDoNotAnnoy(){sSwitchValues.remove(DoNotAnnoy.KEY);}
    private static final Map<String,Boolean> sSwitchValues=new java.util.concurrent.ConcurrentHashMap<String,Boolean>();

    private final Map<String, Switch> mSwitches = new LinkedHashMap<String, Switch>();

    private static final ExecutorService IO = new ThreadPoolExecutor(0, 1, 10L,

            TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>());

    private static final ExecutorService CHECKS = new ThreadPoolExecutor(0, 1, 10L, TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>());

    private static final ExecutorService STORE_IO = new ThreadPoolExecutor(0, 1, 10L,
            TimeUnit.SECONDS, new LinkedBlockingQueue<Runnable>());

    private final Handler mMain = new Handler(Looper.getMainLooper());

    private TextView mBanner;

    private View mMiscChooseApps;

    private CallRecordingSettings mCallRecordingSettings;

    private StoreBlockerPage mStoreBlockerPage;

    private TextView mStoreBlockedCount,mOtaStatus;

    private boolean mUpdating;

    private int mSaves;

    private android.widget.SeekBar mLabelSlider;

    private android.widget.SeekBar mStyleSlider;

    private final LinearLayout[] mStyleStops=new LinearLayout[3];
    private final TextView[] mStyleNames=new TextView[3];
    private final TextView[] mStyleDescriptions=new TextView[3];
    private TextView mStyleSuperDarkNote;

    private SurfacePreview mStylePreview;

    private boolean mStyleSuperDark,mStyleLoaded;

    private int mSavedStyle=SurfaceStyle.FROSTED;

    private static final String[] STYLE_LABELS={"Blur Off","Stock","Frosted Glass"};

    private TextView mLabelPreview;

    private final TextView[] mLabelStops=new TextView[5];

    private RestartPill mRestart;

    private ImageView mDeveloperGear;

    private android.animation.ObjectAnimator mGearRotation;

    private PrivacyPageGate mPrivacyGate;

    private View mPrivacyContent;

    private android.os.CancellationSignal mPrivacyAuthSignal;

    private int mPrivacyFailures;

    private final java.util.List<FeaturePreview> mPreviews=new java.util.ArrayList<FeaturePreview>();

    @Override

    protected void onCreate(Bundle savedInstanceState) {
        try{Health.watchCrashes();}catch(Throwable ignored){}
        I18n.refresh(this);
        IO.execute(new Runnable(){public void run(){Defaults.decide();}});

        final android.content.Context app=getApplicationContext();final boolean front=savedInstanceState==null&&getIntent().getStringExtra("page")==null;final boolean first=!sStartChecks;sStartChecks=true;
        if(front||first)mMain.postDelayed(new Runnable(){public void run(){CHECKS.execute(new Runnable(){public void run(){HoldMenu.keep(app,false);if(first){RootKeep.check(app);SystemReport.check(app);HealthPage.learn(app);}if(front)SuiteApps.freshen(app);}});}},1200);

        mDark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)

                == Configuration.UI_MODE_NIGHT_YES;

        super.onCreate(savedInstanceState);
        PersianFont.watch(this);

        requestWindowFeature(Window.FEATURE_NO_TITLE);

        mDp = getResources().getDisplayMetrics().density;

        resolvePalette();

        styleWindow();

        LinearLayout page = new LinearLayout(this);

        page.setOrientation(LinearLayout.VERTICAL);

        page.setPadding(dp(16), dp(8), dp(16), dp(96));

        String pageId = getIntent().getStringExtra("page");
        if("google_apps".equals(pageId))page.setPadding(dp(16),dp(8),dp(16),dp(16));

        if (pageId != null && !pageId.equals("home")) {
            TextView back = text("\u2039  Back", 17, mAccent, true);

            back.setPadding(dp(8),dp(12),dp(8),dp(8));back.setMinimumHeight(dp(48));

            back.setOnClickListener(new View.OnClickListener(){public void onClick(View v){finish();}});

            page.addView(back);
        }

        LinearLayout heading=page;

        if(pageId==null||"home".equals(pageId)){
            heading=new LinearLayout(this);heading.setOrientation(LinearLayout.VERTICAL);heading.setGravity(Gravity.START);
            page.addView(heading,new LinearLayout.LayoutParams(-1,-2));
        }

        if(pageId==null||"home".equals(pageId)){
            heading.addView(new ProfileHeader(this),new LinearLayout.LayoutParams(-1,-2));
        }else{
        TextView title = text(pageTitle(pageId), 36, mText, false);

        title.setPadding(dp(8), dp(32), dp(8), dp(8));

        if(pageId==null||"home".equals(pageId))title.setGravity(Gravity.CENTER_HORIZONTAL);

        if(pageId==null||"home".equals(pageId))heading.addView(new PatronIdentity(this,mText));

        if(pageId==null||"home".equals(pageId)){
            title.setPadding(0,0,0,0);title.setIncludeFontPadding(false);title.setSingleLine(true);

            LinearLayout titleLine=new LinearLayout(this){
                private final android.graphics.Rect inkBounds=new android.graphics.Rect();
                @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
                    super.onLayout(changed,l,t,r,b);if(getChildCount()!=2)return;
                    TextView label=(TextView)getChildAt(0);View logo=getChildAt(1);String value=label.getText().toString();
                    label.getPaint().getTextBounds(value,0,value.length(),inkBounds);
                    float center=label.getTop()+label.getBaseline()+(inkBounds.top+inkBounds.bottom)/2f;
                    logo.setTranslationY(center-logo.getTop()-logo.getHeight()/2f+dp(2));
                }
            };titleLine.setBaselineAligned(false);titleLine.setGravity(Gravity.CENTER_VERTICAL);titleLine.setPadding(dp(8),dp(12),dp(8),dp(8));

            titleLine.addView(title,new LinearLayout.LayoutParams(-2,-2));

            ImageView suiteLogo=new ImageView(this);suiteLogo.setImageDrawable(HomeLinks.suiteMark());suiteLogo.setContentDescription(I18n.cs("Pixel Suite logo"));

            LinearLayout.LayoutParams logoSize=new LinearLayout.LayoutParams(dp(30),dp(30));logoSize.leftMargin=dp(7);titleLine.addView(suiteLogo,logoSize);

            heading.addView(titleLine);
        }else if(premiumPage(pageId)||"suite_apps".equals(pageId)){
            title.setIncludeFontPadding(false);
            LinearLayout titleLine=new LinearLayout(this){
                private final android.graphics.Rect inkBounds=new android.graphics.Rect();
                @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
                    super.onLayout(changed,l,t,r,b);if(getChildCount()!=2)return;
                    TextView label=(TextView)getChildAt(0);View logo=getChildAt(1);String value=label.getText().toString();
                    label.getPaint().getTextBounds(value,0,value.length(),inkBounds);
                    float center=label.getTop()+label.getBaseline()+(inkBounds.top+inkBounds.bottom)/2f;
                    logo.setTranslationY(center-logo.getTop()-logo.getHeight()/2f);
                }
            };titleLine.setBaselineAligned(false);titleLine.setGravity(Gravity.CENTER_VERTICAL);
            titleLine.addView(title,new LinearLayout.LayoutParams(-2,-2));
            ImageView badge=new DollarBadgeView(this);badge.setTag("patron.header");badge.setContentDescription(I18n.cs("Membership feature"));
            LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(dp(30),dp(38));bp.leftMargin=dp(2);titleLine.addView(badge,bp);
            heading.addView(titleLine,new LinearLayout.LayoutParams(-1,-2));
        }else if("launcher".equals(pageId)){
            LinearLayout titleLine=new LinearLayout(this);titleLine.setGravity(Gravity.BOTTOM);
            titleLine.addView(title,new LinearLayout.LayoutParams(0,-2,1f));
            LinearLayout side=new LinearLayout(this);side.setOrientation(LinearLayout.VERTICAL);side.setGravity(Gravity.CENTER_HORIZONTAL);
            final String key=HomeOptions.SETTINGS_KEY;
            final Switch sw=new Switch(this);
            sw.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{mAccent,mTextSecondary}));
            tintSwitchTrack(key,sw);
            sw.setContentDescription(I18n.cs("Pixel Suite settings"));
            Boolean known=sSwitchValues.get(key);
            if(known!=null){sw.setChecked(known);sw.jumpDrawablesToCurrentState();}else sw.setVisibility(View.INVISIBLE);
            sw.setEnabled(known!=null);
            sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener(){@Override public void onCheckedChanged(CompoundButton b,boolean on){
                if(!mUpdating){sSwitchValues.put(key,on);save(key,on,sw);}
            }});
            side.addView(sw,new LinearLayout.LayoutParams(-2,-2));

            TextView name=text("Pixel Suite settings",13,mText,true);name.setTypeface(android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.BOLD));name.setGravity(Gravity.CENTER_HORIZONTAL);name.setMaxLines(2);name.setMaxWidth(dp(128));name.setPadding(0,dp(3),0,0);
            side.addView(name,new LinearLayout.LayoutParams(-2,-2));
            side.setTag("search.anchor:"+key);side.setClickable(true);side.setFocusable(true);
            side.setContentDescription(I18n.cs("Pixel Suite settings"));
            side.setOnClickListener(new View.OnClickListener(){@Override public void onClick(View v){if(sw.isEnabled())sw.toggle();}});
            LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-2,-2);sp.setMarginEnd(dp(8));sp.bottomMargin=dp(8);
            titleLine.addView(side,sp);
            mSwitches.put(key,sw);
            heading.addView(titleLine,new LinearLayout.LayoutParams(-1,-2));
        }else heading.addView(title);

        TextView subtitle = text(pageSubtitle(pageId), 17, mTextSecondary, false);

        subtitle.setPadding(dp(8), 0, dp(8), dp(12));

        if(pageId==null||"home".equals(pageId)){subtitle.setGravity(Gravity.START);subtitle.setTranslationX(0);subtitle.setPadding(dp(8),0,dp(8),dp(32));}

        if(subtitle.length()>0)heading.addView(subtitle);
        }

        if("changelog".equals(pageId)){
            TextView version = text("  " + versionName() + "  \u00b7  RovianDev  ", 12, mAccent, true);

            GradientDrawable chip = AppSurfaces.card(this,18);

            version.setBackground(chip); version.setPadding(dp(12),dp(8),dp(12),dp(8));

            LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(-2,-2); chipParams.leftMargin=dp(8);chipParams.bottomMargin=dp(20);

            heading.addView(version,chipParams);
        }

        mBanner = banner();

        mBanner.setVisibility(View.GONE);

        page.addView(mBanner);

        buildPage(page);
        consolidateExplanations(page,pageId);
        combineFeaturePreviews(page);
        appendScopeFooter(page,pageId);
        if(premiumPage(pageId))dropRowBadges(page);

        final ScrollView scroll = new SmoothScrollView(this);

        scroll.setFillViewport(true);

        scroll.setClipToPadding(true);

        scroll.addView(page, new FrameLayout.LayoutParams(

                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        scroll.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            @Override

            @SuppressWarnings("deprecation")

            public WindowInsets onApplyWindowInsets(View v, WindowInsets insets) {
                int side=AppColumn.side(SettingsActivity.this,getResources().getDisplayMetrics().widthPixels-insets.getSystemWindowInsetLeft()-insets.getSystemWindowInsetRight());

                v.setPadding(insets.getSystemWindowInsetLeft()+side, insets.getSystemWindowInsetTop(),

                        insets.getSystemWindowInsetRight()+side, insets.getSystemWindowInsetBottom());

                return insets;
            }
        });

        FrameLayout root = new FrameLayout(this);

        root.addView(new SoftScrollEdges(this,scroll,mBg), new FrameLayout.LayoutParams(-1, -1));

        mRestart = new RestartPill(this, root, mAccent, mOnAccent);

        if("privacy".equals(pageId)){
            mPrivacyGate=new PrivacyPageGate();mPrivacyContent=root;

            root.setVisibility(View.INVISIBLE);

            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);
        }

        setContentView(root);Rtl.activity(this);mAppRoot=root;root.setBackgroundColor(mBg);TapFeedback.watch(root);
        scroll.setBackgroundColor(mBg);mPageScroll=scroll;getWindow().setSoftInputMode(0x30);
        int searchClearance=dp(84)+Math.max(0,Math.round((getResources().getConfiguration().fontScale-1)*dp(20)));
        page.setPadding(page.getPaddingLeft(),page.getPaddingTop(),page.getPaddingRight(),searchClearance);
        if(pageId==null||"home".equals(pageId)){
            root.addView(PhoneStatus.corner(this,scroll),new FrameLayout.LayoutParams(dp(44),dp(44),android.view.Gravity.TOP|android.view.Gravity.LEFT));
            mLanguage=new LanguagePill(this,scroll,new LanguagePill.Host(){
                public int background(){return mBg;}public int primary(){return mText;}public int secondary(){return mTextSecondary;}public int accent(){return mAccent;}
                public void picked(String code){languagePicked(code);}
            });
            root.addView(mLanguage,new FrameLayout.LayoutParams(-1,-1));
        }
        if(sLanguageFade){sLanguageFade=false;root.setAlpha(0f);root.animate().alpha(1f).setDuration(320).setInterpolator(new android.view.animation.DecelerateInterpolator(1.6f)).start();}
        mSearch=new AppSearch(this,scroll,new AppSearch.Host(){
            public int background(){return mBg;}public int accent(){return mAccent;}public int onAccent(){return mOnAccent;}public int trackOff(){return switchTrackOff();}public int primary(){return mText;}public int secondary(){return mTextSecondary;}
            public boolean inline(AppSearchIndex.Entry e){return mSearchRootReady&&!searchComplex(e.key)&&!locked(e)&&!StudioSupport.blocked(SettingsActivity.this,e.key);}
            public boolean updating(){return mUpdating;}
            public boolean locked(AppSearchIndex.Entry e){return !mSearchRootReady||(PatronAccess.protectedKey(e.key)&&!PatronAccess.allowed(SettingsActivity.this,e.key));}
            public boolean checked(String key){Boolean v=sSwitchValues.get(key);return v!=null?v:Feature.on(SettingsActivity.this,key);}
            public void toggle(AppSearchIndex.Entry e,boolean on,Switch sw){
                sSwitchValues.put(e.key,on);Switch original=mSwitches.get(e.key);mUpdating=true;if(original!=null)original.setChecked(on);mUpdating=false;save(e.key,on,sw);
            }
            public void navigate(AppSearchIndex.Entry e){
                Intent next=new Intent(SettingsActivity.this,SettingsActivity.class);next.putExtra("page",e.page);next.putExtra("search_anchor",e.anchor);startActivity(next);
            }
            public void searchVisible(boolean open){if(open)loadSearchStates();}
            public void reveal(View target){revealView(target);}
        });
        root.addView(mSearch,new FrameLayout.LayoutParams(-1,-1));mSearch.palette();
        if(savedInstanceState!=null&&savedInstanceState.getBoolean("search_open"))mSearch.restore(savedInstanceState.getString("search_query",""));
        root.post(()->revealSearchAnchor());

        boolean cached=mChoiceLabels.isEmpty();

        for(String key:mSwitches.keySet())if(!sSwitchValues.containsKey(key))cached=false;

        if((!mSwitches.isEmpty()||!mChoiceLabels.isEmpty())&&!showNow()&&!cached)mInitialReads.add("settings");

        if(mCallRecordingSettings!=null&&!mCallRecordingSettings.cached()){mInitialReads.add("recording");mCallRecordingSettings.onInitialLoad(new Runnable(){public void run(){initialReadDone("recording");}});}

        if(mStoreBlockedCount!=null){
            android.content.SharedPreferences last=getSharedPreferences("pixelsuite_ui",MODE_PRIVATE);int held=last.getInt("blocked_count",-1);
            if(held>=0)mStoreBlockedCount.setText(I18n.cs(held+" apps protected from updates"));
            try{mOtaStatus.setText(I18n.cs("1".equals(android.provider.Settings.Secure.getString(getContentResolver(),OtaBlocker.KEY))?"On":"Off"));}catch(Throwable t){Health.caught(t);}
        }

        root.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener(){public boolean onPreDraw(){
            if(held())return false;
            opened();
            root.getViewTreeObserver().removeOnPreDrawListener(this);return true;
        }});

        mPaletteObserver=new android.database.ContentObserver(mMain){@Override public void onChange(boolean self){SurfaceStyle.refresh();refreshAppSurfaces();if(mSearch!=null)mSearch.palette();if(mLanguage!=null)mLanguage.palette();}};

        getContentResolver().registerContentObserver(android.provider.Settings.Secure.getUriFor(SuperDark.KEY),false,mPaletteObserver);
        getContentResolver().registerContentObserver(android.provider.Settings.Secure.getUriFor(SurfaceStyle.KEY),false,mPaletteObserver);
        getContentResolver().registerContentObserver(android.provider.Settings.Global.getUriFor("disable_window_blurs"),false,mPaletteObserver);

        if(mSwitches.containsKey(DoNotAnnoy.KEY)){
            mDnaObserver=new android.database.ContentObserver(mMain){@Override public void onChange(boolean self){if(!isFinishing()&&!isDestroyed())load();}};
            getContentResolver().registerContentObserver(android.provider.Settings.Secure.getUriFor(DoNotAnnoy.KEY),false,mDnaObserver);
        }
        PatronAccess.watch(mPatronChanged);

        scroll.requestApplyInsets();
    }

    private PatronMembershipRefresh mPatronMembershipRefresh;
    @Override
    protected void onResume() {
        super.onResume();mPageResumed=true;sFront=true;mPageNavigation=false;
        if(!mPageShown){mPageShown=true;animatePageIn();}
        refreshAppSurfaces();startDeveloperGear();EsimPurchase.resume(this);freshChoices();
        if(getIntent().hasExtra("esim_code")){final String code=getIntent().getStringExtra("esim_code");getIntent().removeExtra("esim_code");mMain.post(()->EsimPurchase.open(SettingsActivity.this,code));}

        String patronTrouble;
        if(PatronAccess.thanks())mMain.post(()->{if(!isFinishing()&&!isDestroyed())PatronPaper.open(SettingsActivity.this,2,null);});
        else if((patronTrouble=PatronAccess.trouble())!=null){final String error=patronTrouble;mMain.post(()->{if(!isFinishing()&&!isDestroyed())PatronPaper.open(SettingsActivity.this,0,error);});}

        else if(PatronAccess.claimPending(this))claimSignIn(0);

        else if(PatronAccess.prefs(this).getBoolean("join_return",false)&&!PatronAccess.loggedIn(this))PatronAccess.prefs(this).edit().putBoolean("join_return",false).apply();

        if(PatronAccess.payPending(this))PatronAccess.payBack(this,()->{if(mPageResumed&&!isFinishing()&&!isDestroyed())JoinBloom.open(SettingsActivity.this,null,JoinBloom.EMAIL);});
        if(mPatronMembershipRefresh==null)mPatronMembershipRefresh=new PatronMembershipRefresh(this);
        boolean returnedFromJoin=PatronAccess.prefs(this).getBoolean("join_return",false);
        if(returnedFromJoin)PatronAccess.prefs(this).edit().putBoolean("join_return",false).apply();
        mPatronMembershipRefresh.resume(returnedFromJoin);
        if(PatronAccess.prefs(this).getBoolean("upgrade_return",false)){PatronAccess.prefs(this).edit().remove("upgrade_return").apply();if(PatronAccess.loggedIn(this)&&!PatronAccess.offline(this))PatronAccess.refresh(this);}

        if(mPrivacyGate!=null){mPrivacyGate.resume();if(!mPrivacyGate.isOpen()){mPrivacyContent.setVisibility(View.INVISIBLE);authenticatePrivacy();return;}}

        resumeSettingsContent();
        if(!GmsScope.checked){GmsScope.checked=true;GmsScope.onRemoved=new Runnable(){public void run(){mMain.post(new Runnable(){public void run(){showGmsScopeDialog(true);}});}};IO.execute(new Runnable(){public void run(){final boolean reboot=GmsScope.needsReboot(SettingsActivity.this);final boolean scoped=!reboot&&GmsScope.scoped(SettingsActivity.this);if(reboot||scoped)mMain.postDelayed(new Runnable(){public void run(){showGmsScopeDialog(reboot);}},1500);}});}
    }

    private void resumeSettingsContent(){
        if(getIntent().getBooleanExtra("request_dna_permissions",false)){
            getIntent().removeExtra("request_dna_permissions");mMain.post(new Runnable(){public void run(){if(!isFinishing()&&!isDestroyed())DoNotAnnoyPermissions.request(SettingsActivity.this);}});
        }

        if (mRestart != null) mRestart.refresh();

        final boolean firstEntitlement=!PatronAccess.initialized();

        if(firstEntitlement)mInitialReads.add("entitlement");

        PatronAccess.resume(getApplicationContext(),firstEntitlement?new Runnable(){public void run(){mInitialReads.add("settings");mPatronChanged.run();initialReadDone("entitlement");}}:null);
        PatronTiles.watch(this);

        load();if(mIconPackPage!=null)mIconPackPage.refresh();if(mCallRecordingSettings!=null)mCallRecordingSettings.reload();if(mStoreBlockerPage!=null)mStoreBlockerPage.resume();if(mBackupPage!=null)mBackupPage.resume();if(mSearchPage!=null)mSearchPage.refresh();if(mBackupSummary!=null)BackupRestorePage.summarize(this,STORE_IO,mBackupSummary);refreshBlockerSummary();

        ReleaseUpdates.schedule(SettingsActivity.this); ReleaseUpdates.check(SettingsActivity.this,false,null);

        for(FeaturePreview preview:mPreviews)preview.setHostActive(true);

        if(!sPropChecked&&Feature.on(this,SuperDark.KEY)){sPropChecked=true;

            IO.execute(new Runnable(){public void run(){Root.run("[ \"$(getprop "+SuperDark.PROP+")\" = 1 ] || setprop "+SuperDark.PROP+" 1");}});}
    }

    @Override protected void onPause(){PatronAccess.payAway();
        mPageResumed=false;
        if(mPatronMembershipRefresh!=null)mPatronMembershipRefresh.pause();

        stopDeveloperGear();

        if(mStoreBlockerPage!=null)mStoreBlockerPage.pause();

        if(mPrivacyGate!=null){mPrivacyGate.pause();mPrivacyContent.setVisibility(View.INVISIBLE);}

        for(FeaturePreview preview:mPreviews)preview.setHostActive(false);super.onPause();sFront=false;
    }

    @Override protected void onStop(){
        if(mPrivacyGate!=null){mPrivacyGate.stop();if(mPrivacyAuthSignal!=null)mPrivacyAuthSignal.cancel();}

        super.onStop();
    }

    private void authenticatePrivacy(){
        final int attempt=mPrivacyGate.begin();if(attempt==0)return;

        android.app.KeyguardManager lock=(android.app.KeyguardManager)getSystemService(KEYGUARD_SERVICE);

        if(lock==null||!lock.isDeviceSecure()){
            privacyAuthenticated(attempt);mMain.postDelayed(new Runnable(){public void run(){if(mPageResumed&&!isFinishing()&&mPrivacyContent.getVisibility()!=View.VISIBLE)Health.problem("PrivacyLock","Page","Privacy & Security stayed empty without a screen lock");}},1500);return;
        }

        mPrivacyFailures=0;

        try{
            android.hardware.biometrics.BiometricPrompt.Builder b=privacyPrompt();

            b.setAllowedAuthenticators(0x00ff);b.setConfirmationRequired(false);

            b.setNegativeButton("PIN",privacyExecutor(),new DialogInterface.OnClickListener(){public void onClick(DialogInterface dialog,int which){privacyCredentialLater(attempt);}});

            mPrivacyAuthSignal=new android.os.CancellationSignal();

            b.build().authenticate(mPrivacyAuthSignal,privacyExecutor(),new android.hardware.biometrics.BiometricPrompt.AuthenticationCallback(){
                @Override public void onAuthenticationSucceeded(android.hardware.biometrics.BiometricPrompt.AuthenticationResult result){privacyAuthenticated(attempt);}

                @Override public void onAuthenticationFailed(){if(mPrivacyGate.isPending(attempt)&&++mPrivacyFailures>=3)privacyCredentialLater(attempt);}

                @Override public void onAuthenticationError(int code,CharSequence message){
                    if(code==13||code==7||code==9||code==11||code==12||code==1)privacyCredentialLater(attempt);

                    else privacyAuthFailed(attempt);
                }
            });
        }catch(Throwable error){privacyCredentialLater(attempt);}
    }

    private android.hardware.biometrics.BiometricPrompt.Builder privacyPrompt(){
        android.hardware.biometrics.BiometricPrompt.Builder b=new android.hardware.biometrics.BiometricPrompt.Builder(this);

        b.setTitle(I18n.cs("Privacy & Security"));b.setDescription("Confirm it's you to change privacy settings");return b;
    }

    private java.util.concurrent.Executor privacyExecutor(){return new java.util.concurrent.Executor(){public void execute(Runnable r){mMain.post(r);}};}

    private void privacyCredentialLater(int attempt){
        final int next=mPrivacyGate.replace(attempt);

        if(next==0){mPrivacyGate.error(attempt);return;}

        if(mPrivacyAuthSignal!=null)mPrivacyAuthSignal.cancel();

        mMain.postDelayed(new Runnable(){public void run(){
            if(isFinishing()||isDestroyed()||!mPrivacyGate.isPending(next)){mPrivacyGate.error(next);return;}

            try{
                android.hardware.biometrics.BiometricPrompt.Builder b=privacyPrompt();b.setAllowedAuthenticators(0x8000);

                mPrivacyAuthSignal=new android.os.CancellationSignal();

                b.build().authenticate(mPrivacyAuthSignal,privacyExecutor(),new android.hardware.biometrics.BiometricPrompt.AuthenticationCallback(){
                    @Override public void onAuthenticationSucceeded(android.hardware.biometrics.BiometricPrompt.AuthenticationResult result){privacyAuthenticated(next);}

                    @Override public void onAuthenticationError(int code,CharSequence message){privacyAuthFailed(next);}
                });
            }catch(Throwable error){privacyAuthFailed(next);}
        }},250);
    }

    private void privacyAuthenticated(int attempt){
        if(isFinishing()||isDestroyed()||!mPrivacyGate.success(attempt))return;

        mPrivacyContent.setVisibility(View.VISIBLE);resumeSettingsContent();
    }

    private void privacyAuthFailed(int attempt){if(mPrivacyGate.error(attempt)&&!isFinishing())finish();}

    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] grants){
        super.onRequestPermissionsResult(code,permissions,grants);
        if(code==825){
            boolean allowed=grants.length>0&&grants[0]==android.content.pm.PackageManager.PERMISSION_GRANTED;
            Switch sw=mSwitches.get("pixelsuite_dna_watch");
            if(sw!=null){mUpdating=true;sSwitchValues.put("pixelsuite_dna_watch",allowed);sw.setChecked(allowed);mUpdating=false;save("pixelsuite_dna_watch",allowed,sw);}
            if(allowed)WatchCell.schedule(this);
        }
    }
    @Override protected void onDestroy(){GmsScope.onRemoved=null;AutoSetup.leave(mCarShow);if(mSearch!=null)mSearch.dispose();PatronAccess.unwatch(mPatronChanged);if(mIconPackPage!=null)mIconPackPage.dispose();if(mStoreBlockerPage!=null)mStoreBlockerPage.dispose();stopDeveloperGear();if(mPaletteObserver!=null)getContentResolver().unregisterContentObserver(mPaletteObserver);if(mDnaObserver!=null)getContentResolver().unregisterContentObserver(mDnaObserver);if(mPrivacyGate!=null){mPrivacyGate.stop();if(mPrivacyAuthSignal!=null)mPrivacyAuthSignal.cancel();}if(mRestart!=null)mRestart.dispose();for(AlertDialog dialog:new java.util.ArrayList<AlertDialog>(mSettingsDialogs))dialog.dismiss();for(FeaturePreview preview:mPreviews)preview.dispose();super.onDestroy();}

    private static boolean sPropChecked;

    private static final class FeaturePage {
        final String group,key,icon,title,summary;

        FeaturePage(String group,String key,String icon,String title,String summary){this.group=group;this.key=key;this.icon=icon;this.title=title;this.summary=summary;}
    }

    private static final FeaturePage[] PAGES={
        new FeaturePage("buttons",Feature.FLASHLIGHT,"ic_ps_power_double","Double-press power button","Turn the flashlight on or off, open the camera or Google Wallet (stock), or do nothing."),

        new FeaturePage("buttons",Feature.VOLDOWN_CAMERA,"ic_ps_volume_double","Double-press volume down","With the screen off, open the camera or turn the flashlight on or off."),

        new FeaturePage("buttons",PowerHold.KEY,"ic_ps_power_hold","Hold power button","Gemini, Circle to Search, a screenshot or a quiet mode."),

        new FeaturePage("gestures",Feature.THREE_FINGER,"ic_ps_threefinger","Three-finger screenshot","Swipe down with three fingers to take a screenshot."),

        new FeaturePage("gestures",ScreenRecordTidy.KEY,"ic_ps_screen_record","Screen recording sheet","A tidier recording sheet. Needs your phone in English."),

        new FeaturePage("gestures",Feature.SCREENSHOT_FREE_CROP,"ic_ps_crop_free","Free screenshot crop","Crop screenshots to any size, even a single line. Needs Pixel Studio (Pixel 9 and newer)."),

        new FeaturePage("doodles",Feature.SCREENSHOT_DOODLES,"ic_ps_studio_tools","Pixel Studio","Draw shapes and arrows on screenshots. Needs Pixel Studio (Pixel 9 and newer)."),

        new FeaturePage("doodles",Feature.PHOTOS_DOODLES,"ic_ps_photos_doodles","Google Photos","Draw shapes on photos: Edit → Doodles. They stay editable."),

        new FeaturePage("gestures",Feature.DOUBLE_TAP_SLEEP,"ic_ps_sleep","Double tap to sleep","Double-tap an empty spot on the home screen to lock your phone."),

        new FeaturePage("gestures",Feature.TAP_CHECK,"ic_ps_tapwake_toggle","Tap or double tap to wake","Wake your phone with a tap or a double tap, with pocket protection."),

        new FeaturePage("launcher",LauncherFeatures.GRID,"ic_ps_folder_grid","Folder grid","Folders grow as you add apps. Pick a grid from each folder's three-dot menu."),

        new FeaturePage("drawer",LauncherFeatures.DRAWER,"ic_ps_drawer_folder","App drawer folders","Place folders anywhere among your apps, with their own grids and sorting."),

        new FeaturePage("drawer",LauncherFeatures.DRAG_PILL,"ic_ps_home_drop","Drag to home screen","Hold an app in the drawer and drag it onto Add to home screen."),

        new FeaturePage("themes",LauncherFeatures.ICONS,"ic_ps_change_icon","Change icons","Hold an app and choose Change icon to use your own image."),

        new FeaturePage("gestures",FolderDrag.TWO_FINGER,"ic_ps_two_finger","Two-finger drag","While holding an app or folder, swipe with another finger to scroll or turn pages."),

        new FeaturePage("gestures",MultiDrag.KEY,"ic_ps_multi_drag","Move several apps","Start dragging an app, then tap more apps with another finger. Drop them all on the home screen or into a folder."),

        new FeaturePage("launcher",LauncherFeatures.RENAME,"ic_ps_rename","Rename apps","Hold an app and choose Rename."),

        new FeaturePage("launcher",LauncherFeatures.LABEL_SIZE,"ic_ps_label_size","Icon label size","Five text sizes for app names. Icons stay the same size."),

        new FeaturePage("launcher",LauncherFeatures.HIDE_SEARCH,"ic_ps_search_bar","Hide search bar","Removes the search bar from the bottom of the home screen, so the dock moves down and your apps get the space."),

        new FeaturePage("launcher",LauncherHideGlance.KEY,"ic_ps_hide_glance","Hide At a Glance","Removes At a Glance from the top of the home screen, so you can use the row for apps, folders and widgets."),

        new FeaturePage("launcher","hold_menu","ic_ps_hold_menu","Hold menu","Choose what you see when you hold an app, a folder or the home screen."),

        new FeaturePage("recents",Feature.CLEAR_ALL,"ic_ps_clearall","Clear all in recents","Clear all is always there in recents, no scrolling."),

        new FeaturePage("recents",RecentsLock.KEY,"ic_ps_recents_lock","Lock apps in recents","Lock an app's card so Clear all keeps it."),

        new FeaturePage("drawer",LauncherFeatures.NO_SWIPE_HINT,"ic_ps_swipe_hint","Hide swipe-up hint","Stops the hint that shows after a few short swipes that don't open the drawer."),

        new FeaturePage("themes",SuperDark.KEY,"ic_ps_super_dark","Super Dark-Mode","Pure black backgrounds and darker menus in dark theme."),

        new FeaturePage("files",Feature.FILES_SORT,"ic_ps_files","Newest first","Folders first, then your newest files."),
        new FeaturePage("gestures",NavButtons.KEY,"ic_ps_navigation","Navigation buttons","Choose Back, Home or Recent beside the gesture bar. Hold Home for Circle to Search or Gemini.")
    };

    private final Map<String,TextView> mChoiceLabels=new LinkedHashMap<String,TextView>();

    private final Map<String,Integer> mChoiceOffsets=new LinkedHashMap<String,Integer>();

    private final Map<String,ImageView> mChoiceIcons=new LinkedHashMap<String,ImageView>();

    private final Map<String,String[]> mChoiceItems=new LinkedHashMap<String,String[]>();

    private void searchBarPill(String key){
        if(LauncherFeatures.HIDE_SEARCH.equals(key)&&SearchDock.wanted(this))return;
        if(PixelSearch.KEY.equals(key)&&Feature.on(this,LauncherFeatures.HIDE_SEARCH)){RestartPill.changed(LauncherFeatures.HIDE_SEARCH);return;}
        RestartPill.changed(key);
    }
    private FeaturePage feature(String id){for(FeaturePage f:PAGES)if(f.key.equals(id))return f;return null;}

    private static boolean premiumPage(String id){
        return "gboard".equals(id)||"gboard_autocorrect".equals(id)||"chrome".equals(id)||"extensions".equals(id)||"ad_blocker".equals(id)
                ||"vpn".equals(id)||"dark_pages".equals(id)||"google_dialer".equals(id)||"google_app".equals(id)||WidgetPanel.KEY.equals(id)||"google_feed".equals(id)||PixelSearch.PAGE.equals(id)||"app_scan".equals(id)||"app_dialer".equals(id)||AutoApp.owns(id);
    }

    private static void dropRowBadges(View v){
        if(!(v instanceof ViewGroup))return;
        ViewGroup g=(ViewGroup)v;
        for(int i=g.getChildCount()-1;i>=0;i--){View c=g.getChildAt(i);if("patron.badge".equals(c.getTag()))g.removeViewAt(i);else dropRowBadges(c);}
    }

    int pageColor(){return mBg;}
    int inkColor(){return mText;}int mutedColor(){return mTextSecondary;}int accentColor(){return mAccent;}
    private String pageTitle(String id){
        FeaturePage f=feature(id);if(f!=null)return f.title;

        if("buttons".equals(id))return "Buttons";if("gestures".equals(id))return "Gestures";

        if("doodles".equals(id))return "Doodles";
        if("aod".equals(id))return "Always-on display";
        if("statusbar".equals(id))return "Status bar";if("statusbar_icons".equals(id))return "Hide icons";
        if("quick_settings".equals(id))return "Quick settings and notifications";if("lockscreen".equals(id))return "Lock screen";
        if("sound".equals(id))return "Sound";if("system_tweaks".equals(id))return "System";if("motion".equals(id))return "Movements and Touch lock";if("workspace".equals(id))return "Workspace";if("workspace_sets".equals(id))return "Sets";

        if("drawer".equals(id))return "App drawer";if("launcher".equals(id))return "Pixel launcher";if("files".equals(id))return "Files";if("themes".equals(id))return "Themes";

        if("privacy".equals(id))return "Privacy & Security";

        if("do_not_annoy".equals(id))return "Do Not Annoy";
        if("share_menu".equals(id))return "Share menu";

        if("recents".equals(id))return "Recent apps";

        if("blockers".equals(id))return "OTA & Store blocker";

        if("store_blocker".equals(id))return "Play Store blocker";

        if("store_backups".equals(id))return "Backup & Restore";

        if("ota_blocker".equals(id))return "OTA blocker";

        if("root_keep".equals(id))return "Root";

        if(AutoApp.owns(id))return AutoApp.title(id);
        if("google_apps".equals(id))return "Google apps";

        if("vpn".equals(id))return "VPN";

        if("extensions".equals(id))return "Extensions";if("ad_blocker".equals(id))return "Ad Blocker";
        if("dark_pages".equals(id))return "Dark pages";

        if("google_dialer".equals(id))return "Google dialer+";

        if("chrome".equals(id))return "Chrome+";if("google_news".equals(id))return "Google news";
        if("google_app".equals(id))return "Google app";if("gboard".equals(id))return "Gboard+";if("gboard_autocorrect".equals(id))return "Auto-correction";

        if("pixel_watch".equals(id))return "Pixel watch";
        if("camera".equals(id))return "Pixel camera";

        if("pixelsuite_widget_panel".equals(id)||"google_feed".equals(id))return "Feeds";
        if("pixel_search".equals(id))return "Pixel search";
        if("suite_apps".equals(id))return "Pixel Suite apps";if("app_dialer".equals(id))return "Pixel dialer";if("app_scan".equals(id))return "Pixel PDF";
        if("otp".equals(id))return "Autofill OTP";
        if("miscellaneous".equals(id))return "Miscellaneous";

        if("health".equals(id))return "Health check";
        if("changelog".equals(id))return "Changelog";

        if("updates".equals(id))return "Updates";if("about".equals(id))return "About and support";return "Pixel Suite";
    }

    private String pageSubtitle(String id){
        if("google_feed".equals(id))id="pixelsuite_widget_panel";
        if(feature(id)!=null)return "Make it work your way.";

        if("buttons".equals(id))return "Quick actions from your phone's buttons.";

        if("gestures".equals(id))return "Capture, sleep, wake and app dragging.";

        if("doodles".equals(id))return "Draw on screenshots and photos.";
        if("aod".equals(id))return "The clock and info while charging, and after the power button.";
        if("statusbar".equals(id))return "The clock, network speed, icons and touches at the top.";if("statusbar_icons".equals(id))return "Choose what the status bar doesn't show.";
        if("quick_settings".equals(id))return "Your picture at the top, data used, extra buttons and pop-ups.";if("lockscreen".equals(id))return "Charging info, double tap and your fingerprint.";
        if("sound".equals(id))return "Volume keys and headphones.";if("system_tweaks".equals(id))return "Rotation, gesture bar, animations, pop-ups and menus.";if("motion".equals(id))return "Shake, twist, and a screen that ignores touches.";if("workspace".equals(id))return "Your apps side by side, one swipe away.";if("workspace_sets".equals(id))return "A name and apps for each one, and what opens it.";

        if("drawer".equals(id))return "Folders, dragging and the swipe-up hint.";if("launcher".equals(id))return "Folders, names, search bar and recents.";

        if("files".equals(id))return "A better starting view for your files.";if("themes".equals(id))return "System colors, your way.";

        if("privacy".equals(id))return "Protected with your fingerprint or PIN.";

        if("do_not_annoy".equals(id))return "Stay connected. Keep incoming calls quiet.";
        if("share_menu".equals(id))return "Pinned and hidden sharing apps.";

        if("recents".equals(id))return "Keep what matters. Clear the rest.";

        if("blockers".equals(id))return "Play Store updates and system updates";

        if("store_blocker".equals(id))return "Choose which apps stay on their current version.";

        if("store_backups".equals(id))return "Saved versions of your apps, ready to put back.";

        if("ota_blocker".equals(id))return "System update controls.";

        if("root_keep".equals(id))return "Keep root through system updates.";

        if(AutoApp.owns(id))return AutoApp.about(id);
        if("google_apps".equals(id))return "Tools for your Google apps.";

        if("vpn".equals(id))return "Browse from another country.";

        if("extensions".equals(id))return "Add-ons for Chrome+.";if("ad_blocker".equals(id))return "Filtering levels and website exceptions.";
        if("dark_pages".equals(id))return "Dark websites in Chrome.";

        if("google_dialer".equals(id))return "Call recording";

        if("chrome".equals(id))return "Smoother hand-crafted animations, built-in extensions, bottom controls and a custom speed dial.";if("google_news".equals(id))return "Cleaner news browsing.";
        if("google_app".equals(id))return "Hide ads in Google feed";if("gboard".equals(id))return "Toolbar, keys, resize, auto-correction, clipboard";if("gboard_autocorrect".equals(id))return "Choose the languages Gboard corrects.";

        if("pixel_watch".equals(id))return "eSIM setup with a QR code";
        if("camera".equals(id))return "Your manual settings stay as you left them.";

        if("pixelsuite_widget_panel".equals(id))return "A page of your own widgets and the Google feed, one swipe from your home screen and lock screen. Use both, one of them or none.";
        if("pixel_search".equals(id))return "Everything on your phone, one search away.";
        if("suite_apps".equals(id))return "Apps that come with Pixel Suite.";if("app_dialer".equals(id))return "Your phone app, made for Pixel Suite.";if("app_scan".equals(id))return "Scan, convert, edit and sign PDFs.";
        if("otp".equals(id))return "One-time codes, filled in for you.";
        if("miscellaneous".equals(id))return "Small fixes, simple controls.";

        if("health".equals(id))return "Analyzes every feature and finds what needs fixing";
        if("changelog".equals(id))return "What's new";

        if("updates".equals(id))return "";if("about".equals(id))return "Made by RovianDev";return HomeLayout.TAGLINE;
    }

    private boolean mPageResumed,mPageNavigation,mPageClosing,mPageShown;
    private boolean mClaiming;static volatile boolean sFront;
    private void claimSignIn(final int attempt){
        if(mClaiming&&attempt==0)return;mClaiming=true;
        PatronAccess.claim(this,new java.util.function.Consumer<String>(){public void accept(String error){
            mClaiming=false;if(isFinishing()||isDestroyed())return;
            if(error==null&&PatronAccess.unlocked())PatronPaper.open(SettingsActivity.this,2,null);
            else PatronPaper.open(SettingsActivity.this,0,error==null?PatronAccess.membershipMessage(SettingsActivity.this):error);
        }},new Runnable(){public void run(){
            if(isFinishing()||isDestroyed()||!mPageResumed||!PatronAccess.claimPending(SettingsActivity.this)||attempt>=45){mClaiming=false;return;}
            mMain.postDelayed(new Runnable(){public void run(){if(mPageResumed&&PatronAccess.claimPending(SettingsActivity.this))claimSignIn(attempt+1);else mClaiming=false;}},2000);
        }});
    }
    private int pageAnimation(String name){return getResources().getIdentifier(name,"anim",getPackageName());}
    @Override public void startActivity(Intent intent,Bundle options){
        boolean page=intent.getComponent()!=null&&SettingsActivity.class.getName().equals(intent.getComponent().getClassName());
        if(!page){mPageNavigation=false;super.startActivity(intent,options);return;}
        if(mPageClosing)return;
        mPageNavigation=!"privacy".equals(intent.getStringExtra("page"));
        boolean same=AutoApp.owns(getIntent().getStringExtra("page"))&&AutoApp.owns(intent.getStringExtra("page"));if(same)intent.putExtra("same",true);
        int in=pageAnimation(same?"ps_same_in":"ps_bloom_in"),hold=pageAnimation("ps_page_hold");
        if(options==null&&in!=0&&hold!=0&&AppMotion.enabled(this)){super.startActivity(intent,android.app.ActivityOptions.makeCustomAnimation(this,in,hold).toBundle());return;}
        super.startActivity(intent,options);
        overridePendingTransition(0,0);
    }
    private void animatePageIn(){
        if(mPageScroll==null)return;
        mPageScroll.animate().cancel();mPageScroll.setAlpha(1);mPageScroll.setTranslationY(0);
        if(!AppMotion.enabled(this)||mPageScroll.getChildCount()==0||!(mPageScroll.getChildAt(0) instanceof ViewGroup))return;
        final ViewGroup list=(ViewGroup)mPageScroll.getChildAt(0);
        final int count=list.getChildCount();
        final float[] shown=new float[count];
        final float drop=-dp(10);
        final boolean same=getIntent().getBooleanExtra("same",false);
        for(int i=1;i<count;i++){View v=list.getChildAt(i);shown[i]=v.getAlpha();if(same&&v instanceof CarStudio)continue;v.setAlpha(0f);v.setTranslationY(drop);}
        mPageScroll.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener(){
            public boolean onPreDraw(){
                if(held())return true;
                mPageScroll.getViewTreeObserver().removeOnPreDrawListener(this);
                for(int i=1;i<count&&i<list.getChildCount();i++){
                    View v=list.getChildAt(i);if(same&&v instanceof CarStudio)continue;
                    v.animate().alpha(shown[i]).translationY(0).setStartDelay(40+Math.min(i,10)*36L).setDuration(300).setInterpolator(new android.view.animation.DecelerateInterpolator(2f)).start();
                }
                return true;
            }
        });
    }
    private void finishPage(){super.finish();overridePendingTransition(0,0);}
    @Override public void finish(){
        if(mPageClosing)return;
        mPageNavigation=true;mPageClosing=true;
        if(mPageScroll!=null&&AppMotion.enabled(this)&&(mPrivacyGate==null||mPrivacyGate.isOpen())){
            int settle=pageAnimation("ps_page_settle"),out=pageAnimation(getIntent().getBooleanExtra("same",false)?"ps_same_out":"ps_bloom_out");
            String at=getIntent().getStringExtra("page");
            mPageScroll.animate().cancel();
            if(settle!=0&&out!=0&&at!=null&&!"home".equals(at)){super.finish();overridePendingTransition(settle,out);}
            else mPageScroll.animate().alpha(0).translationY(dp(20)).setDuration(160).setInterpolator(new android.view.animation.AccelerateInterpolator()).withEndAction(()->finishPage()).start();
        }else finishPage();
    }
    private static boolean sStartChecks;
    private void openPage(String id){startActivity(new Intent(this,SettingsActivity.class).putExtra("page",id));}

    private void buildPage(LinearLayout page){
        SliderLock.fresh();
        if("google_feed".equals(getIntent().getStringExtra("page")))getIntent().putExtra("page",WidgetPanel.KEY);
        String id=getIntent().getStringExtra("page");FeaturePage f=feature(id);
        if(NavButtons.KEY.equals(id)){buildNavigationButtons(page);return;}
        if("statusbar".equals(id)){
            scenes(page,id);kit(page,id);
            section(page,"Icons");LinearLayout more=group(page);
            navigation(more,"Hide icons","Choose what the status bar doesn't show","ic_ps_x_page_icons",new Runnable(){public void run(){openPage("statusbar_icons");}});
            finishGroup(more);
            section(page,"Seconds");LinearLayout seconds=group(page);
            row(seconds,MiscOptions.CLOCK_SECONDS,"ic_ps_clock_seconds",mAccent,"Seconds in the status bar","Shows seconds on the clock. Uses a little more battery.");
            finishGroup(seconds);
            return;
        }
        if("quick_settings".equals(id)){
            scenes(page,id);kit(page,id);
            section(page,"More buttons");
            explanation(page,"Pull down Quick settings, tap the pencil and add them: Touch lock, Always-on display, Keep screen on, Turn off the screen, Volume slider, Screenshot, Private DNS, Mobile data, Wi-Fi, Pop-ups, Auto-sync, App volume, 5G, Open in a bubble and Workspace.");
            return;
        }
        if("motion".equals(id)){
            scenes(page,id);kit(page,id);
            section(page,"How it works");
            explanation(page,"Shake or twist twice, as fast or as slowly as you like. Keep going and it switches on and off again.");
            explanation(page,"Shake or twist again to close the camera or Wallet. You're back where you were, also on the lock screen.");
            explanation(page,"With the screen off, pick up your phone first.");
            explanation(page,"Touch lock also ends by itself when a call or an alarm rings. With every way turned off, the power button still ends it.");
            return;
        }
        if("statusbar_icons".equals(id)||"lockscreen".equals(id)||"sound".equals(id)||"system_tweaks".equals(id)){scenes(page,id);kit(page,id);return;}
        if("workspace".equals(id)){
            scenes(page,id);LinearLayout top=group(page);mPlaced.add(PixelDesk.KEY);
            navigation(top,"Sets","Different apps for work, home or anything else","ic_ps_x_desk_sets",new Runnable(){public void run(){openPage(DeskStudio.PAGE);}});finishGroup(top);kit(page,id);return;
        }
        if(DeskStudio.PAGE.equals(id)){
            page.addView(new DeskStudio(this,carPage(),new DeskStudio.Turn(){public void turn(String key,int value){PixelKit.Option o=PixelKit.get(key);String v=String.valueOf(value);navSave(key,v,o==null?v:o.label(v));}},mText,mTextSecondary,mAccent,mCard),new LinearLayout.LayoutParams(-1,-2));return;
        }
        if("aod".equals(id)){
            LinearLayout controls=group(page);
            row(controls,AodPlus.KEY_CHARGING,"ic_ps_aod_charging",mAccent,"AOD while charging","Keeps the always-on display on while your phone is plugged in");
            row(controls,AodPlus.KEY_AFTER,"ic_ps_aod_after",mAccent,"AOD after screen off","The power button shows the always-on display for a few seconds");
            finishGroup(controls);
            LinearLayout timing=group(page);
            navChoice(timing,AodPlus.KEY_SECONDS,"Turn off after",new String[]{"3 seconds","5 seconds","10 seconds","15 seconds","30 seconds"},new String[]{"3","5","10","15","30"},"5");
            finishGroup(timing);
            extraPreview(page,"aod_charging","AOD while charging");
            extraPreview(page,"aod_after","AOD after screen off");
            mPreviews.get(mPreviews.size()-1).syncWith(mPreviews.get(mPreviews.size()-2));
            section(page,"How it works");
            explanation(page,"Your own Always-on display setting isn't changed.");
            explanation(page,"With Always-on display off, the power button turns the screen off into the always-on display. It goes off after the time you choose.");
            explanation(page,"Battery saver can still turn it off.");
            return;
        }
        if(Feature.FLASHLIGHT.equals(id)){
            LinearLayout choices=group(page);
            int pressValue=1;try{pressValue=android.provider.Settings.Secure.getInt(getContentResolver(),Feature.FLASHLIGHT,Feature.defaultFor(Feature.FLASHLIGHT));}catch(Throwable ignored){}
            mNavSaved.put(Feature.FLASHLIGHT,pressValue==3?"3":pressValue==2?"2":pressValue==1?"1":"0");

            navChoice(choices,Feature.FLASHLIGHT,"Double-press power button",new String[]{"Off","Flashlight","Camera (stock)","Wallet (stock)"},new String[]{"2","1","0","3"},"0");
            finishGroup(choices);
            section(page,"How it works");
            explanation(page,"Flashlight: double-press power to turn it on or off, also when locked. Camera opens the camera.");
            explanation(page,"Wallet opens Google Wallet.");
            featurePreview(page,f);
            return;
        }
        if(Feature.VOLDOWN_CAMERA.equals(id)){
            LinearLayout choices=group(page);
            mNavSaved.put(VolumeCamera.KEY_ACTION,VolumeCamera.action(this));
            navChoice(choices,VolumeCamera.KEY_ACTION,"Double-press volume down",new String[]{"Off","Camera","Flashlight"},new String[]{"off","camera","flashlight"},"off");
            finishGroup(choices);
            section(page,"How it works");
            explanation(page,"Double-press volume down from the always-on display or with the screen completely off. Not during calls or while media plays.");
            featurePreview(page,f);
            return;
        }
        if(PowerHold.KEY.equals(id)){
            LinearLayout choices=group(page);
            navChoice(choices,PowerHold.KEY,"Hold power button",new String[]{"Off","Gemini (stock)","Circle to Search","Take a screenshot","Silence","Do Not Disturb","Do Not Annoy","No Annoyance"},new String[]{PowerHold.OFF,PowerHold.GEMINI,PowerHold.CIRCLE,PowerHold.SCREENSHOT,PowerHold.SILENCE,PowerHold.DND,PowerHold.DNA,PowerHold.ALL},PowerHold.GEMINI);

            navChoice(choices,PowerHold.KEY_LOCKED,"Hold power button when locked",new String[]{"Gemini (stock)","Silence","Do Not Disturb","Do Not Annoy","No Annoyance"},new String[]{PowerHold.GEMINI,PowerHold.SILENCE,PowerHold.DND,PowerHold.DNA,PowerHold.ALL},PowerHold.lockedChoice(getContentResolver()));
            finishGroup(choices);
            section(page,"How it works");
            explanation(page,"Circle to Search works like holding the navigation handle. Screenshot works like power + volume down.");
            explanation(page,"Silence, Do Not Disturb and Do Not Annoy turn on with a hold and off with the next one. No Annoyance does all three and mutes everything else too, media included. Only your alarms still ring. Hold again: your sound is back as it was, and Do Not Disturb and Do Not Annoy are off.");
            explanation(page,"While your phone is locked, a hold does what you pick in Hold power button when locked. Each choice works on its own.");
            featurePreview(page,f);
            return;
        }

        if(f!=null){
            if(LauncherHideGlance.KEY.equals(f.key)){
                LinearLayout controls=group(page);row(controls,f.key,f.icon,mAccent,f.title,f.summary);finishGroup(controls);
                section(page,"How it works");
                explanation(page,"Hold an app, folder or widget and drop it in the free row.");
                explanation(page,"For Android 16 and older. Newer versions can remove At a Glance from the home screen itself.");
                return;
            }
            if(LauncherFeatures.HIDE_SEARCH.equals(f.key)){
                LinearLayout controls=group(page);row(controls,f.key,f.icon,mAccent,f.title,f.summary);finishGroup(controls);
                section(page,"How it works");
                explanation(page,"You can also hold the search bar and choose Hide widget. It hides right away.");
                explanation(page,"Search stays in the app drawer.");
                featurePreview(page,f);
                return;
            }
            if("hold_menu".equals(f.key)){
                final MenuOrderList orderLists=new MenuOrderList(this,IO,mText,mTextSecondary,new MenuOrderList.Switches(){
                    public Switch make(String key,String title,Runnable changed){return menuSwitch(key,title,changed);}
                    public void style(Switch sw){sw.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{mAccent,mTextSecondary}));tintSwitchTrack("",sw);}});

                switchSection(page,"Pixel Suite shortcuts",MenuSection.KEY,"Grouped in a section you open and close with its arrows. Off: listed in the menu.");
                LinearLayout oursGroup=group(page);
                oursGroup.addView(orderLists.oursView(),new LinearLayout.LayoutParams(-1,-2));
                finishGroup(oursGroup);
                section(page,"Pixel launcher shortcuts");
                LinearLayout stockGroup=group(page);
                stockGroup.addView(orderLists.stockView(),new LinearLayout.LayoutParams(-1,-2));
                finishGroup(stockGroup);
                section(page,"App shortcuts");
                LinearLayout shortcuts=group(page);
                row(shortcuts,LauncherFeatures.HIDE_HOME_SHORTCUTS,"ic_ps_shortcuts",mAccent,"Hide on the home screen","Home screen, dock and folders.");
                row(shortcuts,LauncherFeatures.HIDE_SHORTCUTS,"ic_ps_shortcuts_drawer",mAccent,"Hide in the app drawer","App drawer and its folders.");
                finishGroup(shortcuts);
                section(page,"Folders");
                LinearLayout folders=group(page);
                row(folders,LauncherFeatures.FOLDER_RENAME_MENU,"ic_ps_rename_folder",mAccent,"Rename folders","Hold a folder on the home screen and choose Rename.");
                row(folders,LauncherFeatures.FOLDER_SORT_MENU,"ic_ps_folder_sort",mAccent,"Sort folders","Hold a folder on the home screen and choose Sort.");
                finishGroup(folders);
                section(page,"Home screen");
                LinearLayout home=group(page);
                row(home,HomeOptions.HIDE_APPS_KEY,"ic_ps_apps_list_hide",mAccent,"Hide Apps list","Removes Apps list from the menu you see when you hold the home screen.");
                finishGroup(home);
                section(page,"How it works");
                explanation(page,"Turn on what you want to see when you hold an app, a folder or the home screen. What's off doesn't show.");
                explanation(page,"Hold and drag a shortcut to move it. Turn its switch off to hide it.");
                explanation(page,"Turn off any of Pixel launcher's own shortcuts to hide them. With all of them off, Actions goes away.");
                explanation(page,"Clear badge clears the notifications that can be dismissed, and the dot goes away.");
                explanation(page,"Share APK sends an app to someone. Apps made of several parts go out as one .apks file.");
                extraPreview(page,"menu_order","Reorder and hide shortcuts");
                extraPreview(page,LauncherFeatures.HIDE_HOME_SHORTCUTS,"App shortcuts");
                extraPreview(page,"clear_badge","Clear badge");
                return;
            }

            LinearLayout controls=group(page);row(controls,f.key,Feature.TAP_CHECK.equals(f.key)?"ic_ps_tapwake_toggle":f.icon,mAccent,(Feature.SCREENSHOT_DOODLES.equals(f.key)||Feature.PHOTOS_DOODLES.equals(f.key)?"Use Doodles":LauncherFeatures.HIDE_HOME_SHORTCUTS.equals(f.key)?"Hide on the home screen":LauncherFeatures.ICONS.equals(f.key)?"Use custom app icons":LauncherFeatures.LABEL_SIZE.equals(f.key)?"Customize icon labels":SuperDark.KEY.equals(f.key)?"Use Super Dark-Mode":"Use "+(I18n.on()?f.title:f.title.toLowerCase(java.util.Locale.ROOT))),LauncherFeatures.HIDE_HOME_SHORTCUTS.equals(f.key)?"Home screen, dock and folders.":"Turn this feature on or off.");if(LauncherFeatures.ICONS.equals(f.key))row(controls,DrawerIconColors.KEY,"ic_ps_drawer",mAccent,"Colorful icons in the app drawer (Stock)","With themed icons on, the app drawer keeps each app's own colors.");if(LauncherFeatures.HIDE_HOME_SHORTCUTS.equals(f.key)){row(controls,LauncherFeatures.HIDE_SHORTCUTS,"ic_ps_shortcuts_drawer",mAccent,"Hide in the app drawer","App drawer and its folders.");}finishGroup(controls);

            if(Feature.TAP_CHECK.equals(f.key)){
                LinearLayout options=group(page);
                choice(options,Feature.DOUBLE_TAP_WAKE,"Wake gesture",new String[]{"Single tap","Double tap"});
                choice(options,Feature.LOCK_SHORTCUTS,"Lock-screen behavior",new String[]{"Pixel Suite","Stock"});
                finishGroup(options);

                featurePreview(page,f);

                section(page,"How it works");
                explanation(page,f.summary);
                explanation(page,"If a double tap doesn't register, tap once more within three seconds.");
                explanation(page,"Pixel Suite: double-tapping a lock-screen card turns the screen off without opening it.");
            }

            if(!Feature.TAP_CHECK.equals(f.key))section(page,"How it works");

            if(LauncherFeatures.DRAWER.equals(f.key)){
                explanation(page,"Hold a folder and drag it anywhere among your apps.");
                explanation(page,"Drag a folder onto Move to bottom to scroll; push deeper to go faster.");
                explanation(page,"Hold an app or folder with a dot and choose Clear badge.");
                explanation(page,"Drag an app onto another to make a folder. Use Add apps to pick more.");

                extraPreview(page,"drawer_folder_move","Move folders between apps");
                extraPreview(page,"drawer_move_bottom","Move to bottom and scroll");
                featurePreview(page,f);

                section(page,"Sort from the three-dot menu");

                explanation(page,"Auto sorts A to Z; Custom lets you arrange them.");

                extraPreview(page,"folder_sort","Sorting and custom order");

                explanation(page,"Hold a folder to rename, sort or remove it. Removing it doesn't uninstall its apps.");
            }else if(!Feature.TAP_CHECK.equals(f.key)){
                explanation(page,f.summary);

                if(!LauncherFeatures.LABEL_SIZE.equals(f.key))featurePreview(page,f);
            }

            if(SuperDark.KEY.equals(f.key)){
                section(page,"Dark theme and schedules");

                explanation(page,"Follows your dark theme schedule. In light theme, normal colors and blur come back.");
            }

            if(LauncherFeatures.GRID.equals(f.key))extraPreview(page,"folder_sort","Folder sorting");

            if(LauncherFeatures.LABEL_SIZE.equals(f.key)){
                section(page,"Text size");LinearLayout options=group(page);labelSize(options);finishGroup(options);

                explanation(page,"Applies right away. Open folders and search keep the usual size.");
            }

            if(LauncherFeatures.GRID.equals(f.key))explanation(page,"Pick 3×3, 4×4 or 5×5 from a folder's three-dot menu. Bigger grids appear as the folder fills up.");

            if(LauncherFeatures.RENAME.equals(f.key))explanation(page,"Reset brings back the original name.");

            if(LauncherFeatures.RENAME.equals(f.key))explanation(page,"Shows right away everywhere. Work profile and Private Space apps keep their names.");

            if(Feature.CLEAR_ALL.equals(f.key))explanation(page,"Changing this option restarts Pixel launcher.");

            if(RecentsLock.KEY.equals(f.key))explanation(page,"Locks stay after a restart.");

            if(FolderDrag.TWO_FINGER.equals(f.key))explanation(page,"Drawer folders: hold one on Move to bottom to scroll; push deeper to go faster.");

            if(MultiDrag.KEY.equals(f.key))explanation(page,"Removing apps from the home screen doesn't uninstall them.");

            if(LauncherFeatures.ICONS.equals(f.key))explanation(page,"Shows right away everywhere. Tap the reset arrow for the original icon.");

            return;
        }

        if("do_not_annoy".equals(id)){
            try{getPackageManager().getPackageInfo("com.android.imsstack",0);mDnaPixelStack=true;}catch(android.content.pm.PackageManager.NameNotFoundException absent){mDnaPixelStack=false;}
            LinearLayout controls=group(page);
            row(controls,DoNotAnnoy.KEY,"ic_ps_do_not_annoy",mAccent,"Do Not Annoy","Silences calls and keeps you connected. Add its Quick settings tile.");
            row(controls,"pixelsuite_dna_watch","ic_ps_watch",mAccent,"Pixel Watch with LTE","If your Pixel Watch has its own mobile plan, its network turns off too. Needs the Pixel Suite watch app.");
            row(controls,DoNotAnnoyWhatsApp.KEY,"ic_ps_dna_wa",mAccent,"Block WhatsApp calls","WhatsApp calls don't reach you while Do Not Annoy is on, and callers see Unable to call. Messages and your own calls work as usual.");
            finishGroup(controls);
            explanation(page,mDnaPixelStack?"Callers hear that you're unavailable. You get a notification with a Call button for each missed call. Emergency calls always come through.":"Calls are declined before your phone rings. You get a notification with a Call button for each missed call. Emergency calls always come through.");
            explanation(page,"No LTE Pixel Watch? Leave this off.");
            explanation(page,"Get the Pixel Suite watch app from the developer on Telegram.");
            extraPreview(page,mDnaPixelStack?"209_do_not_annoy":"209_do_not_annoy_decline","Keep calls quiet and stay connected");return;
        }
        if("blockers".equals(id)){
            LinearLayout controls=group(page);

            navigation(controls,"Play Store blocker","Loading…","ic_ps_store_blocker",new Runnable(){public void run(){openPage("store_blocker");}});

            mStoreBlockedCount=navigationSummary(controls);

            navigation(controls,"OTA blocker","Off","ic_ps_ota_blocker",new Runnable(){public void run(){openPage("ota_blocker");}});

            mOtaStatus=navigationSummary(controls);

            navigation(controls,"Root",RootKeep.summary(this),"ic_ps_root",new Runnable(){public void run(){openPage("root_keep");}});
            final TextView rootSummary=navigationSummary(controls);rootSummary.setText(RootKeep.summary(this));finishGroup(controls);return;
        }

        if("root_keep".equals(id)){
            RootKeep.build(this,page,new RootKeep.Host(){
                public LinearLayout group(LinearLayout p){return SettingsActivity.this.group(p);}
                public void finishGroup(LinearLayout g){SettingsActivity.this.finishGroup(g);}
                public void section(LinearLayout p,String label){SettingsActivity.this.section(p,label);}
                public void explanation(LinearLayout p,String text){SettingsActivity.this.explanation(p,text);}
                public TextView text(String s,float sp,int color,boolean medium){return SettingsActivity.this.text(s,sp,color,medium);}
                public View badge(String icon){ImageView image=new ImageView(SettingsActivity.this);Drawable drawable=drawable(icon);if(drawable!=null){drawable=drawable.mutate();drawable.setTint(sectionInk(icon));image.setImageDrawable(drawable);}image.setPadding(dp(9),dp(9),dp(9),dp(9));image.setScaleType(ImageView.ScaleType.FIT_CENTER);GradientDrawable badge=new GradientDrawable();badge.setShape(GradientDrawable.OVAL);badge.setColor(sectionColor(icon));image.setBackground(badge);return image;}
                public void style(Switch s){s.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{mAccent,mTextSecondary}));tintSwitchTrack(RootKeep.KEY,s);}
                public int ink(){return mText;}
                public int muted(){return mTextSecondary;}
                public int accent(){return mAccent;}
                public void io(Runnable r){IO.execute(r);}
            });
            return;
        }

        if("store_blocker".equals(id)){
            LinearLayout controls=group(page);

            row(controls,StoreBlocker.UNLOCK_KEY,"ic_ps_oem_unlock",mAccent,"Unlock OEM apps","Updating these core apps from the Play Store may break Pixel Suite features. Pixel Suite updates them for you with each release.");finishGroup(controls);

            navigation(controls=group(page),"Select apps","Loading…","ic_ps_apps_select",new Runnable(){public void run(){mStoreBlockerPage.show();}});

            TextView selectedCount=navigationSummary(controls);finishGroup(controls);

            LinearLayout backups=group(page);
            navigation(backups,"Backup & Restore","Loading…","ic_ps_store_backup",new Runnable(){public void run(){openPage("store_backups");}});
            mBackupSummary=navigationSummary(backups);finishGroup(backups);
            section(page,"How it works");
            explanation(page,"Apps with a newer version on the Play Store show it in red. Tap ! to update, back up or restore.");
            explanation(page,"Update saves the current version first, then opens its Play Store page. It's held back again once updated.");
            explanation(page,"When you untick apps, Back up saves their current versions first.");
            explanation(page,"The green button puts a saved version back, with its data and sign-ins.");
            explanation(page,"Backup & Restore keeps every saved version, also of uninstalled apps.");
            explanation(page,"Options that work inside an app, like Block WhatsApp calls, keep that app from updating while they're on. Turn on Unlock OEM apps to uncheck it.");

            mStoreBlockerPage=new StoreBlockerPage(this,STORE_IO,mText,mTextSecondary,mAccent,mOnAccent,mSwitches.get(StoreBlocker.UNLOCK_KEY),selectedCount);

            extraPreview(page,"209_store","Hold back app updates");

            return;
        }

        if("ota_blocker".equals(id)){
            LinearLayout controls=group(page);

            row(controls,OtaBlocker.KEY,"ic_ps_ota_block",mAccent,"OTA blocker","Stops system updates and hides Software updates in Settings.");

            row(controls,OtaBlocker.RESET_KEY,"ic_ps_reset_lock",mAccent,"Lock factory reset","Greys out Erase all data in Settings while OTA blocker is on.");finishGroup(controls);

            updateMiscPicker();explanation(page,"Reopen Settings to see the change.");

            extraPreview(page,"209_ota","System updates and factory reset");

            return;
        }

        if("store_backups".equals(id)){
            mBackupPage=new BackupRestorePage(this,page,IO,mText,mTextSecondary,mAccent,mDark);

            section(page,"How it works");
            explanation(page,"App and data saves everything (sign-ins, chats, settings and files) and restores it exactly as it was. App only saves just the app.");
            explanation(page,"Held-back apps are saved automatically before they update.");
            explanation(page,"Restore puts it back right here. A version saved with its data asks whether to restore the data too.");
            explanation(page,"The 3 newest versions of each app are kept.");
            explanation(page,"Apps that lock their sign-in to the phone, like many banking apps, may ask you to sign in again after an uninstall.");
            explanation(page,"Tap an app to see its saved versions.");
            return;
        }
        if("vpn".equals(id)){new VpnPage(this,page,mText,mTextSecondary,mAccent,mOnAccent,mCard,mDark);return;}
        if("gboard_autocorrect".equals(id)){new GboardAutoCorrectPage(this,page,mText,mTextSecondary,mAccent,mOnAccent,switchTrackOff(),sectionColor("ic_ps_google_apps"),sectionInk("ic_ps_google_apps"),mDark);return;}

        if("ad_blocker".equals(id)){
            new AdBlockerPage(this,page,IO,mText,mTextSecondary,mAccent,mDark,new AdBlockerPage.Presenter(){public void show(AlertDialog dialog){showSettingsDialog(dialog);}});return;
        }

        if("extensions".equals(id)){
            LinearLayout list=group(page);

            final String vpnPage="vpn";
            navigation(list,"Ad Blocker","Blocks ads, with its own level for each site","ic_ps_cr_adblock",new Runnable(){public void run(){openPage("ad_blocker");}});
            PatronUi.navigationBadge(this,(LinearLayout)list.getChildAt(list.getChildCount()-1),"Ad Blocker");
            navigation(list,"VPN","Browse from another country, in Chrome or every app","ic_ps_vpn",new Runnable(){public void run(){openPage(vpnPage);}});
            PatronUi.navigationBadge(this,(LinearLayout)list.getChildAt(list.getChildCount()-1),"VPN");
            navigation(list,"Dark pages","Dark websites, always, with dark mode or on a schedule","ic_ps_cr_dark",new Runnable(){public void run(){openPage("dark_pages");}});
            PatronUi.navigationBadge(this,(LinearLayout)list.getChildAt(list.getChildCount()-1),"Dark pages");
            finishGroup(list);
            extraPreview(page,"chrome_extensions","What each extension does");
            explanation(page,"Tap Extensions on Chrome's new tab page to use them. Tap one for its settings, or hold it to pin it to the toolbar.");
            explanation(page,"More to come.");
            return;
        }

        if("dark_pages".equals(id)){
            LinearLayout main=group(page);
            row(main,DarkPages.KEY,"ic_ps_cr_dark",mAccent,"Dark pages","Dark websites in Chrome");
            finishGroup(main);
            LinearLayout look=group(page);
            choice(look,DarkPages.KEY_STYLE,"Style",new String[]{"Dark","Super Dark"});
            choice(look,DarkPages.KEY_WHEN,"Turns on",new String[]{"Always","With the phone's dark mode","On a schedule"});
            finishGroup(look);
            mDarkTimes=group(page);
            navigation(mDarkTimes,"Starts",DarkPages.time(this,darkSetting(DarkPages.KEY_FROM,DarkPages.DEFAULT_FROM)),"ic_ps_cr_schedule",new Runnable(){public void run(){pickDarkTime(DarkPages.KEY_FROM,"Starts");}});
            mDarkFrom=navigationSummary(mDarkTimes);
            navigation(mDarkTimes,"Ends",DarkPages.time(this,darkSetting(DarkPages.KEY_TO,DarkPages.DEFAULT_TO)),"ic_ps_cr_schedule",new Runnable(){public void run(){pickDarkTime(DarkPages.KEY_TO,"Ends");}});
            mDarkTo=navigationSummary(mDarkTimes);
            finishGroup(mDarkTimes);
            mDarkTimes.setVisibility(darkSetting(DarkPages.KEY_WHEN,DarkPages.ALWAYS)==DarkPages.SCHEDULE?View.VISIBLE:View.GONE);
            explanation(page,"Websites open dark, with no white flash. Super Dark uses pure black.");
            explanation(page,"In Chrome, open Extensions and tap Dark pages to turn it off for one website. Pictures and videos keep their colors.");
            return;
        }

        if(CarStudio.PINS.equals(id)){
            carStudio(page,CarStudio.BAR);page.addView(new CarPins(this,setNow(AutoAny.KEY),carPage(),mText,mTextSecondary,mAccent,mCard),new LinearLayout.LayoutParams(-1,-2));return;
        }
        if(CarStudio.PAIRS.equals(id)){
            carStudio(page,CarStudio.SPLIT);page.addView(new CarPairs(this,carPage(),mText,mTextSecondary,mAccent,mCard),new LinearLayout.LayoutParams(-1,-2));
            explanation(page,"Both apps are live and take touches. They open while you're parked, and close when you drive off. Two navigation apps stay open.");return;
        }
        if(CarStudio.CARDS.equals(id)){
            carStudio(page,CarStudio.CARD);page.addView(new CarCards(this,carPage(),mText,mTextSecondary,mAccent,mCard),new LinearLayout.LayoutParams(-1,-2));
            explanation(page,"An app only runs there while you're parked. When you drive off, the card shows what it plays instead.");return;
        }
        if(CarStudio.BOARD_PAGE.equals(id)){
            carStudio(page,CarStudio.BOARD);page.addView(new CarKeys(this,carPage(),mText,mTextSecondary,mAccent,mCard),new LinearLayout.LayoutParams(-1,-2));
            explanation(page,"Only appears on your car screen. Your phone keyboard stays untouched, and your enabled Gboard languages sync automatically.");return;
        }
        if(AutoApp.PAGE.equals(id)){
            PixelScope.watch(this);carStudio(page,CarStudio.USUAL);carMissing(page);carOptions(page,id);
            explanation(page,"The first time, connect your phone to your car and follow the steps on both screens.");
            explanation(page,"The NEW look is there the next time your phone connects to your car.");
            explanation(page,"The Play Store blocker keeps Android Auto from updating, so an update can't break these features.");
            explanation(page,"That's all. No developer mode, no unknown sources, and nothing on your car changes.");
            carNotice(page);return;
        }

        if("google_apps".equals(id)){
            LinearLayout apps=group(page);

            appNavigation(apps,"Google dialer+","Call recording","com.google.android.dialer","ic_ps_call_recording","google_dialer");
            appNavigation(apps,"Chrome+","Smoother hand-crafted animations, built-in extensions, bottom controls, custom speed dial","com.android.chrome","ic_ps_chrome","chrome");
            appNavigation(apps,"Gboard+","Toolbar, keys, resize, auto-correction, clipboard",SuperDarkApps.GBOARD,"ic_ps_google_apps","gboard");
            appNavigation(apps,"Google app","Hide ads in Google feed",GoogleFeedAds.PACKAGE,"ic_ps_google_apps","google_app");
            appNavigation(apps,"Google news","Ad blocking for news browsing","com.google.android.apps.magazines","ic_ps_news","google_news");
            appNavigation(apps,"Pixel watch","eSIM setup with a QR code",WatchEsim.PACKAGE,"ic_ps_google_apps","pixel_watch");

            finishGroup(apps);

            AdBlockCard protection=new AdBlockCard(this,mText,mTextSecondary,mAccent,mOnAccent,switchTrackOff());LinearLayout.LayoutParams protectionLayout=new LinearLayout.LayoutParams(-1,-2);protectionLayout.topMargin=dp(8);protectionLayout.bottomMargin=0;page.addView(protection,protectionLayout);return;
        }

        if("chrome".equals(id)){
            LinearLayout controls=group(page);
            row(controls,ChromeLayout.KEY,"ic_ps_cr_layout",mAccent,"Chrome+","Smoother hand-crafted animations, built-in extensions, bottom controls, custom speed dial");
            navigation(controls,"Extensions","Ad Blocker, VPN, Dark pages and more to come","ic_ps_cr_extensions",new Runnable(){public void run(){openPage("extensions");}});
            finishGroup(controls);
            mAdProtectionStatus=text("",15,mText,true);mAdProtectionStatus.setPadding(dp(18),dp(16),dp(18),dp(16));mAdProtectionStatus.setBackground(AppSurfaces.card(this,20));
            LinearLayout.LayoutParams protectionStatus=new LinearLayout.LayoutParams(-1,-2);protectionStatus.bottomMargin=dp(12);page.addView(mAdProtectionStatus,protectionStatus);updateAdProtectionStatus();
            mAdProtectionStatus.setOnClickListener(new View.OnClickListener(){public void onClick(View v){if(!PatronAccess.unlocked())PatronPaper.open(SettingsActivity.this,0,null);}});updateAdProtectionStatus();
            extraPreview(page,"chrome_plus_transform","From Chrome to Chrome+");
            extraPreview(page,"209_chrome","Browse without empty ad boxes");
            section(page,"How it works");
            LinearLayout guide=group(page);guide.setPadding(dp(18),dp(10),dp(18),dp(18));guide.setBackground(AppSurfaces.card(this,20));
            chromeGuidePart(guide,"Chrome+","Controls move to the bottom, with smooth tab animations. In the tab switcher, the orange + opens an incognito tab.");
            chromeGuidePart(guide,"Ad blocker","Filter ads per site, from basic to complete. Complete also hides cookie banners and pop-ups. You can remove any element too.");
            chromeGuidePart(guide,"Speed dial","Round icons for up to 19 websites and folders. Hold and drag to move one, or drop it on another to make a folder. Edit a website to give it your own picture.");
            chromeGuidePart(guide,"On all your phones","Your speed dial is the same on every phone with Chrome+, with sharp, full icons.");
            chromeGuidePart(guide,"Reset icon","Gave a website your own picture? Hold it, tap Edit, then Reset icon to get the website's icon back.");
            chromeGuidePart(guide,"Folders","Tap to open; hold to rename or remove. Hold a website inside to edit, move or remove it.");
            chromeGuidePart(guide,"Extensions","Tap Extensions on the new tab page to use them. Hold one to pin it to the toolbar.");
            return;
        }
        if("google_news".equals(id)){
            boolean news="google_news".equals(id);
            explanation(page,news?"Blocks ads while you read the news.":"Choose a filtering level per site from the ad blocker button in Chrome.");
            mAdProtectionStatus=text("",15,mText,true);mAdProtectionStatus.setPadding(dp(18),dp(16),dp(18),dp(16));mAdProtectionStatus.setBackground(AppSurfaces.card(this,20));
            LinearLayout.LayoutParams protectionStatus=new LinearLayout.LayoutParams(-1,-2);protectionStatus.bottomMargin=dp(12);page.addView(mAdProtectionStatus,protectionStatus);updateAdProtectionStatus();
            mAdProtectionStatus.setOnClickListener(new View.OnClickListener(){public void onClick(View v){if(!PatronAccess.unlocked())PatronPaper.open(SettingsActivity.this,0,null);}});updateAdProtectionStatus();
            extraPreview(page,news?"209_google_news":"209_chrome",news?"Cleaner news articles":"Browse without empty ad boxes");return;
        }

        if("camera".equals(id)){
            LinearLayout controls=group(page);
            row(controls,PixelCamera.KEY,"ic_ps_procam_keep",mAccent,"Keep manual settings","Your manual settings stay as you set them when you reopen the camera.");
            finishGroup(controls);
            final String camera=PixelCamera.version(this);
            if(camera.isEmpty())explanation(page,"Pixel camera isn't installed.");
            else if(PixelCamera.supported(camera))explanation(page,"Works with your Pixel camera ("+camera+").");
            else{
                explanation(page,"Your Pixel camera version ("+camera+") isn't supported yet.");

                if(!sCameraChecked){sCameraChecked=true;final android.content.Context app=getApplicationContext();IO.execute(new Runnable(){public void run(){Health.trace("PixelCamera","settings page: Pixel camera "+camera+" isn't supported yet. "+PixelCamera.check(app));}});}
            }
            section(page,"Settings it keeps");
            LinearLayout kept=group(page);
            row(kept,PixelCamera.KEEP_KEYS[PixelCamera.SHUTTER],"ic_ps_procam_shutter",mAccent,"Shutter speed","Stays at the speed you set.");
            row(kept,PixelCamera.KEEP_KEYS[PixelCamera.ISO],"ic_ps_procam_iso",mAccent,"ISO","Stays at the ISO you set.");
            row(kept,PixelCamera.KEEP_KEYS[PixelCamera.FOCUS],"ic_ps_procam_focus",mAccent,"Focus","Manual focus stays where you put it.");
            row(kept,PixelCamera.KEEP_KEYS[PixelCamera.WHITE],"ic_ps_procam_wb",mAccent,"White balance","Keeps the warmth you chose.");
            row(kept,PixelCamera.KEEP_KEYS[PixelCamera.EXPOSURE],"ic_ps_procam_exposure",mAccent,"Exposure","Keeps the brightness you chose.");
            row(kept,PixelCamera.KEEP_KEYS[PixelCamera.SHADOWS],"ic_ps_procam_shadows",mAccent,"Shadows","Keeps the shadows you chose.");
            finishGroup(kept);
            section(page,"Shutter speed");
            LinearLayout speed=group(page);
            row(speed,PixelCamera.SHORTCUT_KEY,"ic_ps_procam_speed",mAccent,"Shortcut button","A button beside the shutter speed control sets your favorite speed in one tap.");
            navigation(speed,"Shortcut speed","1/"+cameraShortcut(),"ic_ps_procam_pick",new Runnable(){public void run(){pickCameraShortcut();}});
            mCameraShortcut=navigationSummary(speed);
            row(speed,PixelCamera.STEPS_KEY,"ic_ps_procam_steps",mAccent,"Finer steps","The + and − buttons move through more speeds, like 1/50, 1/60 and 1/100.");
            finishGroup(speed);
            section(page,"How it works");
            explanation(page,"To forget a setting, set it back to Auto in the camera. Resetting them all in the camera forgets them all.");
            explanation(page,"Turning a setting off here forgets it, so the camera uses its own again.");
            explanation(page,"While this is on, the Play Store blocker keeps Pixel camera from updating, so an update can't break it.");
            return;
        }
        if("pixel_watch".equals(id)){
            LinearLayout controls=group(page);

            row(controls,WatchEsim.KEY,"ic_ps_google_apps",mAccent,"eSIM setup with a QR code","Adds Scan QR code to Mobile network when your carrier isn't listed");

            try{FrameLayout badge=(FrameLayout)((LinearLayout)controls.getChildAt(0)).getChildAt(0);((ImageView)badge.getChildAt(0)).setImageDrawable(AppBrandIcons.load(this,WatchEsim.PACKAGE,sectionInk("ic_ps_google_apps")));}catch(Exception missing){}

            finishGroup(controls);extraPreview(page,"209_watch","Set up eSIM with a QR code");return;
        }

        if("gboard".equals(id)){
            LinearLayout mainGroup=group(page);
            row(mainGroup,GboardMain.KEY,"ic_ps_gb_power",mAccent,"Use Gboard+","Turns all of Gboard+ on or off. Your choices are kept");
            finishGroup(mainGroup);
            Lockable options=new Lockable(this);page.addView(options,new LinearLayout.LayoutParams(-1,-2));mGboardOptions=options;

            LinearLayout look=group(options);
            row(look,GboardFrost.KEY,"ic_ps_gb_frost",mAccent,"Frosted Gboard","A see-through keyboard with glowing edges");
            finishGroup(look);

            explanation(options,"In some apps, like Chrome, the keyboard's top corners look white. Those apps end their page where the keyboard starts, so there's nothing behind the corners to show.");
            section(options,"Toolbar");
            LinearLayout controls=group(options);

            navigation(controls,"Edit toolbar shortcuts",gboardBarSummary(),"ic_ps_gb_toolbar",new Runnable(){public void run(){gboardBarEditor();}});
            row(controls,GboardPlus.KEY_HIDE_CHIPS,"ic_ps_gb_chips",mAccent,"Hide suggestion chips","Keeps chips like Screenshot off the toolbar. Codes, autofill and copied text still show.");
            finishGroup(controls);
            section(options,"Keys");
            controls=group(options);
            row(controls,GboardPlus.KEY_KEYS,"ic_ps_gb_keys",mAccent,"Rounded keys","Rounded keys and corners, with smooth key pop-ups");
            row(controls,GboardPlus.KEY_DEL_LETTERS,"ic_ps_gb_backspace",mAccent,"Backspace swipe deletes letters","Swipe left from delete to remove letter by letter");
            row(controls,GboardPlus.KEY_ANGLES,"ic_ps_gb_angles",mAccent,"Switch (,.) with (<>) on ?123","After tapping ?123, the keys beside space type < and >");
            navigation(controls,"Resize",gboardGeoSummary(),"ic_ps_gb_resize",new Runnable(){public void run(){gboardResizer();}});
            finishGroup(controls);
            section(options,"Typing and clipboard");
            controls=group(options);
            navigation(controls,"Auto-correction",gboardAutoSummary(),"ic_ps_gb_autocorrect",new Runnable(){public void run(){openPage("gboard_autocorrect");}});
            row(controls,GboardPlus.KEY_DICTATION,"ic_ps_gb_voice",mAccent,"Voice typing with checkmark","Speak, then tap the checkmark to add your words");
            row(controls,GboardPlus.KEY_CLIP,"ic_ps_gb_clipboard",mAccent,"Clipboard in one column","One clip per row, exactly as you copied it");
            finishGroup(controls);
            section(page,"How it works");
            LinearLayout guide=group(page);guide.setPadding(dp(18),dp(10),dp(18),dp(18));guide.setBackground(AppSurfaces.card(this,20));
            chromeGuidePart(guide,"Use Gboard+","One switch for everything here. While it's off, Gboard works as it comes and your choices are kept.");
            chromeGuidePart(guide,"Frosted Gboard","The keyboard's background turns to frosted glass: what's behind it shows through, blurred, with the rims. The keys stay as they are.");
            chromeGuidePart(guide,"The toolbar","Up to 7 shortcuts, in the same order in every language.");
            chromeGuidePart(guide,"Edit toolbar shortcuts","Hold a shortcut and drag it onto the toolbar, along it to reorder, or off to remove it. Tap one to see what it does. Hide the side buttons to give your shortcuts more room.");
            chromeGuidePart(guide,"Text editing","Undo, Redo, Quick Select, Select all, Cut, Copy and Paste work in every app. Quick Select: tap for a word, tap again to clear, hold to select all.");
            chromeGuidePart(guide,"Keys and backspace","Rounded keys with smooth pop-ups, in light, dark and Super Dark. Swipe left from delete to remove letter by letter.");
            chromeGuidePart(guide,"Resize","Drag the handles to change the size, or the middle to move the keyboard. Reset goes back to Gboard's size.");
            chromeGuidePart(guide,"Auto-correction","Turn auto-correction off for the languages you choose. Suggestions still show.");
            chromeGuidePart(guide,"Voice typing","Off, the words appear as you speak. With Voice typing with checkmark on, speak, then tap the checkmark to add your words or X to cancel. It needs Rambler as the dictation type in Gboard's voice settings.");
            chromeGuidePart(guide,"Clipboard history","Gboard keeps every clip until you delete it. Pinned clips have blue cards, and the X at the top deletes all but the pinned ones. Clipboard in one column shows one clip per row.");
            TextView restart=text("Gboard restarts when you change any of these.",14,mTextSecondary,false);restart.setPadding(0,dp(14),0,0);guide.addView(restart,new LinearLayout.LayoutParams(-1,-2));
            return;
        }
        if("google_app".equals(id)){
            LinearLayout controls=group(page);

            row(controls,GoogleFeedAds.KEY,"ic_ps_google_apps",mAccent,"Hide ads in Google feed","Removes sponsored cards from your feed, with no gaps left");

            try{LinearLayout toggle=(LinearLayout)controls.getChildAt(0);FrameLayout badge=(FrameLayout)toggle.getChildAt(0);((ImageView)badge.getChildAt(0)).setImageDrawable(googleIcon(sectionInk("ic_ps_google_apps")));}catch(Exception unavailable){}

            finishGroup(controls);extraPreview(page,"209_feed","A feed without sponsored gaps");return;
        }

        if("google_dialer".equals(id)){
            LinearLayout controls=group(page);

            row(controls,CallRecording.KEY,"ic_ps_call_recording",mAccent,"Call recording","Record calls in the Phone app, in any country, without the announcement");

            navigation(controls,"Recording mode","Automatic: every call is recorded","ic_ps_recording_mode",new Runnable(){public void run(){if(mCallRecordingSettings!=null)mCallRecordingSettings.chooseMode();}});

            View modeRow=controls.getChildAt(controls.getChildCount()-1);

            TextView modeSummary=(TextView)((LinearLayout)((LinearLayout)modeRow).getChildAt(1)).getChildAt(1);

            navigation(controls,"Recording quality","HD: clearer voice (default)","ic_ps_recording_quality",new Runnable(){public void run(){if(mCallRecordingSettings!=null)mCallRecordingSettings.chooseQuality();}});

            View qualityRow=controls.getChildAt(controls.getChildCount()-1);

            TextView qualitySummary=(TextView)((LinearLayout)((LinearLayout)qualityRow).getChildAt(1)).getChildAt(1);

            navigation(controls,"Recordings folder",CallRecordingSettings.DEFAULT,"ic_ps_files_category",new Runnable(){public void run(){if(mCallRecordingSettings!=null)mCallRecordingSettings.choose();}});

            View folderRow=controls.getChildAt(controls.getChildCount()-1);

            TextView folderSummary=(TextView)((LinearLayout)((LinearLayout)folderRow).getChildAt(1)).getChildAt(1);

            mCallRecordingSettings=new CallRecordingSettings(this,IO,folderRow,folderSummary,new CallRecordingSettings.Presenter(){public void show(AlertDialog dialog){showSettingsDialog(dialog);}});

            mCallRecordingSettings.modeRow(modeRow,modeSummary);mCallRecordingSettings.qualityRow(qualityRow,qualitySummary);mCallRecordingSettings.enabled(Boolean.TRUE.equals(sSwitchValues.get(CallRecording.KEY)));finishGroup(controls);

            explanation(page,"Call recording may be restricted by your country’s laws. Obtain any required consent before recording. You are responsible for lawful use. RovianDev is not responsible for illegal use.");

            extraPreview(page,"209_recording","Record and save calls");

            return;
        }

        if("share_menu".equals(id)){
            LinearLayout controls=group(page);

            row(controls,ShareSheet.KEY,"ic_ps_share_tools",mAccent,"Share sheet tools","Pin, reorder and hide sharing apps");
            kitOnly(moreOptions(controls),"share_hide");finishGroup(controls);

            section(page,"How it works");
            explanation(page,"• Drag an app into the top row to pin it, then drag to reorder.\n\n• Hold an app or contact to pin or hide it.\n\n• Hidden items are under Hidden apps and Hidden contacts. Hold one to unhide it.");

            extraPreview(page,"209_share_combined","Pin, reorder, hide and restore sharing apps and contacts");

            return;
        }

        if("suite_apps".equals(id)){
            LinearLayout apps=group(page);
            navigation(apps,"Pixel dialer","Your phone app, with call recording","ic_ps_app_dialer",new Runnable(){public void run(){openPage("app_dialer");}});
            PatronUi.navigationBadge(this,(LinearLayout)apps.getChildAt(apps.getChildCount()-1),"Pixel dialer");
            navigation(apps,"Pixel search","Find apps, contacts, files and more","ic_ps_pixel_search",new Runnable(){public void run(){openPage("pixel_search");}});
            PatronUi.navigationBadge(this,(LinearLayout)apps.getChildAt(apps.getChildCount()-1),"Pixel search");
            navigation(apps,"Pixel PDF","Scan, convert and edit PDFs","ic_ps_app_scan",new Runnable(){public void run(){openPage("app_scan");}});
            PatronUi.navigationBadge(this,(LinearLayout)apps.getChildAt(apps.getChildCount()-1),"Pixel PDF");
            finishGroup(apps);
            explanation(page,"Turn each app on or off and change its settings.");
            return;
        }
        if("app_dialer".equals(id)){
            final boolean there=SuiteApps.dialerInstalled(this);
            LinearLayout main=group(page);
            appSwitch(main,"ic_ps_app_dialer_switch","Pixel dialer",there?"Calls, contacts, favorites and call recording.":"Turn on to install",there&&SuiteApps.dialerOn(this),true,true,new SuiteApps.Toggle(){public void set(final boolean on){
                if(on&&!there){
                    AppToast.makeText(SettingsActivity.this,I18n.cs("Installing Pixel dialer…"),Toast.LENGTH_SHORT).show();
                    final android.content.Context app=getApplicationContext();
                    IO.execute(new Runnable(){public void run(){final boolean ok=SuiteApps.install(app,SuiteApps.DIALER);mMain.post(new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;if(ok)AppToast.makeText(SettingsActivity.this,I18n.cs("Pixel dialer is installed. Restart your phone once so it can record calls."),Toast.LENGTH_LONG).show();else{showRootBanner(true);AppToast.makeText(SettingsActivity.this,I18n.cs("Couldn't install: root access needed"),Toast.LENGTH_SHORT).show();}recreate();}});}});
                    return;
                }
                IO.execute(new Runnable(){public void run(){final boolean ok=SuiteApps.dialer(on);mMain.post(new Runnable(){public void run(){if(!ok&&!isFinishing()&&!isDestroyed()){showRootBanner(true);AppToast.makeText(SettingsActivity.this,I18n.cs("Couldn't save: root access needed"),Toast.LENGTH_SHORT).show();}}});}});
            }});
            finishGroup(main);
            if(there){
                LinearLayout more=group(page);
                navigation(more,"Open Pixel dialer","Calls, favorites, contacts and recordings","ic_ps_app_open",new Runnable(){public void run(){if(!SuiteApps.openDialer(SettingsActivity.this))AppToast.makeText(SettingsActivity.this,I18n.cs("Turn Pixel dialer on first"),Toast.LENGTH_SHORT).show();}});
                navigation(more,"Dialer settings","Theme, sounds and call recording","ic_ps_app_prefs",new Runnable(){public void run(){IO.execute(new Runnable(){public void run(){final boolean ok=SuiteApps.dialerSettings();mMain.post(new Runnable(){public void run(){if(!ok&&!isFinishing()&&!isDestroyed())showRootBanner(true);}});}});}});
                finishGroup(more);
            }else explanation(page,"Turn it on and Pixel Suite installs it for you. Restart your phone once after that so it can record calls.");
            section(page,"How it works");
            explanation(page,"Records every call, and WhatsApp voice and video calls, with both sides' sound, into the Recordings tab.");
            explanation(page,"Turn it off and the app is hidden, and calls go back to your other phone app. Turn it on again any time.");
            explanation(page,"Recording someone without their knowledge can be against the law where you live. You are responsible for your recordings and how you use them; RovianDev is not.");
            View law=page.getChildAt(page.getChildCount()-1);
            if(law instanceof TextView){TextView t=(TextView)law;t.setText("("+t.getText()+")");t.setTypeface(android.graphics.Typeface.create("serif",android.graphics.Typeface.BOLD_ITALIC));}
            return;
        }
        if("app_scan".equals(id)){
            LinearLayout main=group(page);
            appSwitch(main,"ic_ps_app_scan_switch","Pixel PDF","Shows Pixel PDF with your apps, with its own icon.",SuiteApps.scanShown(this),true,true,new SuiteApps.Toggle(){public void set(final boolean on){
                final android.content.Context app=getApplicationContext();final boolean fresh=on&&!SuiteApps.pdfInstalled(app);
                if(fresh)AppToast.makeText(SettingsActivity.this,I18n.cs("Installing Pixel PDF…"),Toast.LENGTH_SHORT).show();
                IO.execute(new Runnable(){public void run(){SuiteApps.showScan(app,on);final boolean got=fresh&&SuiteApps.pdfInstalled(app);mMain.post(new Runnable(){public void run(){if(got&&!isFinishing()&&!isDestroyed())AppToast.makeText(SettingsActivity.this,I18n.cs("Pixel PDF is installed"),Toast.LENGTH_SHORT).show();}});}});
            }});
            finishGroup(main);
            LinearLayout more=group(page);
            navigation(more,"Open Pixel PDF","All your PDFs and tools","ic_ps_app_camera",new Runnable(){public void run(){
                if(!PatronAccess.unlocked()){PatronPaper.open(SettingsActivity.this,0,null);return;}
                if(SuiteApps.openPdf(SettingsActivity.this,false))return;
                try{startActivity(new Intent(SettingsActivity.this,PdfApp.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}catch(Throwable ignored){}
            }});
            choice(more,SuiteApps.LOOK_KEY,"Look for new pages",SuiteApps.LOOK_NAMES,1);
            choice(more,SuiteApps.QUALITY_KEY,"PDF quality",SuiteApps.QUALITY_NAMES,1);
            finishGroup(more);
            section(page,"How it works");
            explanation(page,"Scan pages and ID cards, turn photos, Word and PowerPoint files into PDFs, and compress, merge, sign, lock or print them.");
            explanation(page,"Your PDFs are kept in Documents/Pixel PDF.");
            explanation(page,"The Scan to PDF button on the search bar is set in Pixel search.");
            return;
        }
        if(PixelSearch.PAGE.equals(id)){
            mSearchPage=new PixelSearchPage(this,new PixelSearchPage.Host(){
                public boolean blocked(String key){return PatronUi.intercept(SettingsActivity.this,key);}
                public void failed(){showRootBanner(true);AppToast.makeText(SettingsActivity.this,I18n.cs("Couldn't save: root access needed"),Toast.LENGTH_SHORT).show();}
            },mText,mTextSecondary,mAccent,mOnAccent,mDark);
            LinearLayout main=group(page);
            row(main,PixelSearch.KEY,"ic_ps_search_dock",mAccent,"Pixel search","A new search bar on your home screen. Find apps, contacts, files, settings and more in one place.");
            finishGroup(main);
            LinearLayout.LayoutParams preview=new LinearLayout.LayoutParams(-1,dp(132));preview.bottomMargin=dp(6);
            page.addView(mSearchPage.preview(),preview);
            LinearLayout tray=group(page);tray.addView(mSearchPage.tray(),new LinearLayout.LayoutParams(-1,-2));finishGroup(tray);
            LinearLayout sizes=group(page);sizes.addView(mSearchPage.sliders(),new LinearLayout.LayoutParams(-1,-2));finishGroup(sizes);
            section(page,"Look");
            LinearLayout look=group(page);
            look.addView(mSearchPage.look(),new LinearLayout.LayoutParams(-1,-2));
            row(look,PixelSearch.GLASS_KEY,"ic_ps_search_glass",mAccent,"Frosted Glass","Blurs what's behind the bar, with glowing edges.");
            row(look,PixelSearch.COLORFUL_KEY,"ic_ps_search_colorful",mAccent,"Colorful icons","App and shortcut buttons keep their own colors.");
            finishGroup(look);
            LinearLayout closing=group(page);closing.addView(mSearchPage.closing(),new LinearLayout.LayoutParams(-1,-2));finishGroup(closing);
            section(page,"Search");
            LinearLayout search=group(page);
            search.addView(mSearchPage.scopes(),new LinearLayout.LayoutParams(-1,-2));
            navigation(search,"Search inside files","Tap to look through your files now.","ic_ps_search_index",new Runnable(){public void run(){if(!PatronUi.intercept(SettingsActivity.this,PixelSearch.KEY))mSearchPage.indexNow();}});
            mSearchPage.indexSummary=navigationSummary(search);
            row(search,SearchIndex.AUTO_KEY,"ic_ps_search_auto",mAccent,"Refresh automatically","Adds new and changed files the moment they appear.");
            finishGroup(search);
            LinearLayout start=group(page);
            row(start,PixelSearch.FEATURED_KEY,"ic_ps_search_featured",mAccent,"Featured apps","Shows the apps you open most from Pixel search before you type.");
            row(start,PixelSearch.RECENTS_KEY,"ic_ps_search_recent",mAccent,"Recent searches","Shows your latest searches before you type. Hold one to remove it.");
            row(start,PixelSearch.ENTER_APP_KEY,"ic_ps_search_enter",mAccent,"Enter opens the first app","Turn off to always search the web when you press Enter.");
            finishGroup(start);
            LinearLayout pins=group(page);pins.addView(mSearchPage.pins(),new LinearLayout.LayoutParams(-1,-2));finishGroup(pins);
            LinearLayout money=group(page);money.addView(mSearchPage.money(),new LinearLayout.LayoutParams(-1,-2));finishGroup(money);
            mSearchPage.indexStatus();
            section(page,"How it works");
            explanation(page,"Tap the search bar and start typing. Hold the bar to edit it right on your home screen.");
            explanation(page,"Find words and numbers inside your PDF, Word, Excel and text files, with the page they're on. Hold a file to preview, share or find it.");
            explanation(page,"Type a sum or a conversion, like 15% of 80 or 5 km in miles, and tap the answer to copy it.");
            explanation(page,"Everything is searched on your phone. Only web searches and currency rates go online.");
            explanation(page,"Pixel search shows when Hide search bar is off.");
            return;
        }
        if(WidgetPanel.KEY.equals(id)){
            for(final boolean onLock:new boolean[]{false,true}){
                section(page,onLock?"Lock screen":"Home screen");
                LinearLayout which=group(page);
                row(which,onLock?WidgetPanel.LOCK_KEY:WidgetPanel.KEY,onLock?"ic_ps_widget_lock":"ic_ps_widget_home",mAccent,"Enable Widgets feed",onLock?"Your widgets, one swipe from the lock screen. Any app, any size, without unlocking your phone.":"Your widgets, the weather and the date, one swipe from your home screen.");
                final String google=onLock?SideFeed.KEY_LOCK:SideFeed.KEY_HOME;
                appSwitch(which,onLock?"ic_ps_x_feed_lock":"ic_ps_x_feed_home","Enable Google feed",onLock?"The same feed, one swipe from your lock screen.":"Always loaded, one swipe from your home screen.",onLock?SideFeed.lock(this):SideFeed.home(this),true,true,new SuiteApps.Toggle(){public void set(boolean on){feedPut(google,on,onLock?null:WidgetPanel.NO_GOOGLE_KEY+" "+(on?0:1));FeedPreview.live(google,on?1:0);if(mFeedSides[onLock?1:0]!=null)mFeedSides[onLock?1:0].run();}});
                which.getChildAt(which.getChildCount()-1).setTag("search.anchor:"+google);finishGroup(which);
                feedPreview(page,onLock?FeedPreview.LOCK:FeedPreview.HOME);
                LinearLayout shine=group(page);widgetPanelOpacity(shine,onLock?WidgetPanel.LOCK_OPACITY_KEY:WidgetPanel.OPACITY_KEY,onLock?"How much of the feed's background shows.":"How much of the feed's background shows. The status bar and home bar follow it.");finishGroup(shine);
                section(page,"Widgets feed");LinearLayout own=group(page);
                feedSides(own,onLock);
                if(onLock){
                    twin(own,PixelSearch.FEED_LOCK_KEY,"ic_ps_search_pull","Pixel search","Pull down at the top of the feed to search. Calculations, unit conversions and calls work right away. Opening an app still asks for your fingerprint.");
                    twin(moreOptions(own),PixelSearch.LOCK_CLIP_KEY,"ic_ps_search_clip","Clipboard on the lock screen","Paste what you copied in lock screen search. Anyone holding your phone could paste it too.");
                }else{
                    row(own,PixelSearch.FEED_PULL_KEY,"ic_ps_search_pull",mAccent,"Pixel search","Pull down at the top of the feed to search. Works even with the search bar off.");
                    LinearLayout searchMore=moreOptions(own);
                    row(searchMore,PixelSearch.FEED_LOCK_KEY,"ic_ps_search_lock",mAccent,"Search on the lock screen","Pull down in the lock screen feed too. Calculations, unit conversions and calls work right away. Opening an app still asks for your fingerprint.");
                    row(searchMore,PixelSearch.LOCK_CLIP_KEY,"ic_ps_search_clip",mAccent,"Clipboard on the lock screen","Paste what you copied in lock screen search. Anyone holding your phone could paste it too.");
                }
                row(own,onLock?WidgetPanel.LOCK_HEADER_KEY:WidgetPanel.HEADER_KEY,onLock?"ic_ps_widget_header_lock":"ic_ps_widget_header",mAccent,"Hide weather and date","Your widgets start at the top of the feed.");finishGroup(own);
                if(!onLock)continue;
                section(page,"Without unlocking");LinearLayout open=group(page);
                row(open,WidgetPanel.LOCK_OPEN_KEY,"ic_ps_open_unlocked",mAccent,"Open apps without unlocking","The apps you choose open right on the lock screen without your fingerprint, so choose carefully. Leave the app and you're back on the lock screen.");
                navigation(open,"Apps that open without unlocking","Choose which apps open from the lock screen","ic_ps_apps_unlocked",new Runnable(){public void run(){
                    MiscAppPicker.showFor(SettingsActivity.this,IO,mText,mTextSecondary,mAccent,WidgetPanel.LOCK_APPS_KEY,"Apps that open without unlocking","Saved.",new MiscAppPicker.Presenter(){public void show(AlertDialog dialog){showSettingsDialog(dialog);}});
                }});
                row(open,SideFeed.LINKS,"ic_ps_x_feed_links",mAccent,"Open stories without unlocking","Stories and apps from the Google feed open right on the lock screen, in your default browser. Your Google account picture still asks you to unlock.");
                finishGroup(open);
            }
            section(page,"How it works");
            explanation(page,"With both feeds on, they sit on opposite sides. Move one and the other changes sides too.");
            explanation(page,"The Google feed stays ready in the background, so it slides in at once with nothing over your wallpaper.");
            explanation(page,"Leaving a story you opened on the lock screen brings you back to the feed.");
            explanation(page,"Tap + to add a widget. Tap a widget to open its app.");
            explanation(page,"Hold a widget to move, resize or remove widgets, then tap the check mark.");
            explanation(page,"Tap the date for your calendar and the weather for the forecast.");
            explanation(page,"To close a feed, swipe it back the way it came, go back or swipe up.");
            explanation(page,"On the lock screen, an app asks you to unlock first unless you chose it under Open apps without unlocking.");
            explanation(page,"Pixel Suite and Settings always ask to unlock.");
            explanation(page,"Each feed keeps its own widgets.");
            return;
        }
        if("otp".equals(id)){
            LinearLayout controls=group(page);
            row(controls,OtpFill.KEY,"ic_ps_otp_fill",mAccent,"Code autofill","One-time codes from messages, apps and email show above your keyboard. Tap the code to fill it in.");
            row(controls,OtpFill.AUTO_KEY,"ic_ps_otp_auto",mAccent,"Fill codes automatically","Types the code for you when an empty box is waiting for one.");
            finishGroup(controls);
            section(page,"How it works");
            explanation(page,"• When a code arrives in a message, app or email, it shows above your keyboard. Tap it to fill it in.\n\n• With Fill codes automatically on, the code is typed for you when a code box is waiting.");
            extraPreview(page,"otp_fill","Autofill OTP");
            return;
        }
        if("miscellaneous".equals(id)){
            LinearLayout controls=group(page);

            row(controls,ScreenshotWarm.KEY,"ic_ps_fast_screenshot",mAccent,"Faster screenshots","Screenshots appear instantly. Uses a little extra memory.");

            row(controls,UsbTop.KEY,"ic_ps_usb_top",mAccent,"USB on top","The USB notification stays pinned at the top and picks File transfer when unlocked. USB debugging sits right under it.");

            LinearLayout usbMore=moreOptions(controls);
            row(usbMore,UsbQuick.KEY,"ic_ps_usb_quick",mAccent,"Quick USB modes","Switch to File transfer, USB tethering and other USB modes without your fingerprint or PIN while your phone is unlocked.");

            row(controls,MiscSystem.SECURE_KEY,"ic_ps_secure_capture",mAccent,"Allow screenshots of secure screens","Screenshots and recordings in apps that block them.\nTurn off other modules that do this first.");

            row(controls,MiscSystem.A11Y_KEY,"ic_ps_accessibility",mAccent,"Hide accessibility from apps","Apps you choose can't see your accessibility services.\nTurn off other modules that do this first.");

            navigation(controls,"Choose apps","Choose which apps can't see your accessibility services","ic_ps_apps_hidden",new Runnable(){public void run(){
                MiscAppPicker.show(SettingsActivity.this,IO,mText,mTextSecondary,mAccent,new MiscAppPicker.Presenter(){public void show(AlertDialog dialog){showSettingsDialog(dialog);}});
            }});

            mMiscChooseApps=controls.getChildAt(controls.getChildCount()-1);mSubRows.add(mMiscChooseApps);updateMiscPicker();

            navigation(controls,"Pixel camera","Keeps your manual settings","ic_ps_procam",new Runnable(){public void run(){openPage("camera");}});

            row(controls,KeyboardBarTweak.KEY,"ic_ps_keyboard",mAccent,"Keyboard bar tweak","Hides the globe under your keyboard and moves the arrow to the right");

            row(controls,MiscSystem.DEV_KEY,"ic_ps_developer",mAccent,"Hide Developer Options","Apps that refuse to open with developer options on, like some banking apps, work normally.\nTap the gear to open Developer options.");

            row(controls,RefreshRate90.KEY,"ic_ps_refresh_rate",mAccent,"Refresh rate slider","Adds a 60 / 120 Hz slider under Smooth display (Settings > Display & touch)");

            row(controls,ShowFps.KEY,"ic_ps_fps",mAccent,"Show FPS","Live frame counter at the top right");

            finishGroup(controls);

            return;
        }

        if("recents".equals(id)){
            LinearLayout controls=group(page);

            row(controls,Feature.CLEAR_ALL,"ic_ps_clearall",mAccent,"Always show Clear all","Keeps Clear all next to Screenshot and Select.");
            row(controls,ClearAll.KEY_ONLY,"ic_ps_clearall_only",mAccent,"Only Clear all","Only Clear all, in the middle");

            row(controls,RecentsLock.KEY,"ic_ps_recents_lock",mAccent,"Lock apps in recents","Choose Lock from an app's recents menu to keep its card when you clear apps.");finishGroup(controls);
            kit(page,id);

            explanation(page,"To protect an app with your fingerprint or PIN, use Privacy & Security.");

            extraPreview(page,RecentsLock.KEY,"Locking recent apps");

            section(page,"Landscape view");

            explanation(page,"Turn your phone sideways in recents for a cleaner view.");

            extraPreview(page,"recents_landscape","Landscape recent apps");
            mPreviews.get(mPreviews.size()-1).turns(new float[]{.9f,1.8f,5.3f,6.2f},new float[]{0f,90f,90f,0f},90f);

            return;
        }

        if("privacy".equals(id)){
            LinearLayout protection=group(page);

            row(protection,PrivacyLock.ENABLED_KEY,"ic_ps_app_folder_lock",mAccent,"Apps & folders lock","Fingerprint or PIN before locked apps and folders open");

            row(protection,PrivacyLock.PROTECT_KEY,"ic_ps_protect_apps",mAccent,"Protect locked apps","Asks before a locked app is uninstalled or paused");

            row(protection,PrivacyLock.GRACE_KEY,"ic_ps_unlock_timer",mAccent,"Keep unlocked for 1 minute","Stays unlocked for a minute after you leave it");finishGroup(protection);

            section(page,"Lock screen");
            LinearLayout lockScreen=group(page);
            row(lockScreen,PinAuto.KEY,"ic_ps_pin_auto",mAccent,"Auto-confirm 4-digit PIN","Unlocks as soon as you type the 4th digit of your PIN, without Enter");
            finishGroup(lockScreen);
            extraPreview(page,"privacy_combined","Open locked apps and folders with your fingerprint or PIN");
            extraPreview(page,"pin_auto","Unlock on the 4th digit");
            section(page,"How it works");
            explanation(page,"Hold an app or folder and choose Lock or Unlock.\n\nLocking a folder doesn't lock the apps inside.");
            explanation(page,"Auto-confirm works with a 4-digit PIN, from your next unlock.");

            return;
        }

        if("updates".equals(id)){buildUpdates(page);return;}

        if("about".equals(id)){
            if(Feature.on(this,HomeOptions.SETTINGS_KEY))explanation(page,"To come back here, long-press the home screen and choose Pixel Suite settings. Needs root and LSPosed.");

            section(page,"Backup");LinearLayout backup=group(page);
            navigation(backup,"Back up","Save your settings, folders and icons to a file","ic_ps_backup",new Runnable(){public void run(){startBackup();}});
            navigation(backup,"Restore","Bring everything back from a backup file","ic_ps_restore",new Runnable(){public void run(){startRestore();}});
            finishGroup(backup);

            section(page,"Community and support");communityActions(page);

            return;
        }

        if("health".equals(id)){
            try{Class.forName("io.github.pixelsuite.HealthPage").getDeclaredMethod("fill",android.app.Activity.class,LinearLayout.class,int.class,int.class).invoke(null,this,page,mAccent,mText);}catch(Throwable ignored){}
            return;
        }

        if("changelog".equals(id)){
            LinearLayout history=group(page);navigation(history,"Full changelog on GitHub","Every feature, fix and release","ic_ps_changelog_full",new Runnable(){public void run(){startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://github.com/RovianDev/PixelSuite/releases")));}});finishGroup(history);

            String[] entries=Changelog.read(this).split("(?m)^## ");int shown=0;

            for(String entry:entries){if(entry.trim().isEmpty())continue;if(shown++>=3)break;int end=entry.indexOf('\n');String heading=end<0?entry.trim():entry.substring(0,end).trim();String body=end<0?"":entry.substring(end+1).trim();int introEnd=body.indexOf("\n\n");int items=changelogItems(body);if(introEnd>=0&&body.substring(0,introEnd).indexOf('\n')<0&&!body.startsWith("✨")&&!body.startsWith("\uD83C\uDF86")&&!body.startsWith("•")&&!body.startsWith("-"))body=body.substring(introEnd+2).trim();if(changelogItems(body)!=items)Health.problem("SettingsActivity","changelog items hidden",heading+": "+(items-changelogItems(body))+" of "+items+" items not shown");changelogEntry(page,heading,body);}

            return;
        }

        boolean category="buttons".equals(id)||"gestures".equals(id)||"doodles".equals(id)||"launcher".equals(id)||"drawer".equals(id)||"files".equals(id)||"themes".equals(id);

        if(category){
            if("themes".equals(id)){
                section(page,"Surfaces and blur");
                LinearLayout style=group(page);
                surfaceStyle(style);
                finishGroup(style);
                surfaceStylePreview(page);
            }

            LinearLayout features=group(page);if("launcher".equals(id)){
                navigation(features,"App drawer","Folders, dragging and the swipe-up hint","ic_ps_drawer",new Runnable(){public void run(){openPage("drawer");}});

                navigation(features,"Recent apps","Clear all, locked cards and landscape view","ic_ps_recent_apps",new Runnable(){public void run(){openPage("recents");}});
            }for(final FeaturePage item:PAGES)if(item.group.equals(id)&&(!"themes".equals(id)||SuperDark.KEY.equals(item.key))&&(!LauncherHideGlance.KEY.equals(item.key)||LauncherHideGlance.supported())){navigation(features,item.title,item.summary,item.icon,new Runnable(){public void run(){openPage(item.key);}});if(Feature.THREE_FINGER.equals(item.key))kitOnly(features,"hold_crop");}
            if("gestures".equals(id))navigation(features,"Movements and Touch lock","Shake or twist for the flashlight, camera or Wallet","ic_ps_x_page_motion",new Runnable(){public void run(){openPage("motion");}});
            if("launcher".equals(id)){navChoice(features,SystemToasts.KEY,"Show toasts",new String[]{"Top","Middle","Bottom (Stock)"},new String[]{"top","middle","bottom"},"top");}
            finishGroup(features);
            if("gestures".equals(id))scenes(page,id);
            if("themes".equals(id))((LinearLayout.LayoutParams)features.getLayoutParams()).bottomMargin=dp(6);

            if("themes".equals(id)){
                LinearLayout iconPacks=group(page);
                for(final FeaturePage item:PAGES)if(LauncherFeatures.ICONS.equals(item.key))navigation(iconPacks,item.title,item.summary,item.icon,new Runnable(){public void run(){openPage(item.key);}});
                navigation(iconPacks,"Choose Icon pack","Loading…","ic_ps_icon_pack",new Runnable(){public void run(){if(mIconPackPage!=null)mIconPackPage.show();}});

                mIconPackPage=new IconPackPage(this,navigationSummary(iconPacks),mText,mTextSecondary,mAccent);finishGroup(iconPacks);
                for(int i=0;i<iconPacks.getChildCount();i++){
                    View joined=iconPacks.getChildAt(i);joined.setBackground(rowBackground(i==0?dp(24):0,i==iconPacks.getChildCount()-1?dp(24):0));
                    ((LinearLayout.LayoutParams)joined.getLayoutParams()).topMargin=0;
                }

                extraPreview(page,LauncherFeatures.ICONS,"Use your own image for an app icon");

                extraPreview(page,"209_icon_pack","Apply matching icons across your apps");

                section(page,"The three styles");

                explanation(page,"Blur Off\nNo blur, solid surfaces.\n\nStock\nThe system's own look.\n\nFrosted Glass (Default)\nBlurs what's behind folders, menus and messages.");
            }

            return;
        }

        LinearLayout categories=homeSection(page,"Shortcuts");

        navigation(categories,"Buttons","Flashlight and camera shortcuts","ic_ps_buttons",new Runnable(){public void run(){openPage("buttons");}});

        navigation(categories,"Gestures","Screenshots, sleep, wake and dragging","ic_ps_gestures",new Runnable(){public void run(){openPage("gestures");}});

        navigation(categories,"Workspace","Your apps side by side, in sets with their own name","ic_ps_x_page_workspace",new Runnable(){public void run(){openPage("workspace");}});

        finishGroup(categories);

        categories=homeSection(page,"Personalize");

        navigation(categories,"Pixel launcher","Folders, drawer, names, search bar and recents","ic_ps_launcher",new Runnable(){public void run(){openPage("launcher");}});

        navigation(categories,"Themes","Icons, Super Dark-Mode and blur","ic_ps_themes",new Runnable(){public void run(){openPage("themes");}});

        navigation(categories,"Doodles","Shapes in Pixel Studio and Google Photos","ic_ps_doodles",new Runnable(){public void run(){openPage("doodles");}});

        navigation(categories,"Always-on display","While charging and after the power button","ic_ps_aod",new Runnable(){public void run(){openPage("aod");}});

        navigation(categories,"Status bar","Clock, network speed, icons and touches","ic_ps_x_page_statusbar",new Runnable(){public void run(){openPage("statusbar");}});

        navigation(categories,"Quick settings and notifications","A picture at the top, data used and pop-ups","ic_ps_x_page_shade",new Runnable(){public void run(){openPage("quick_settings");}});

        navigation(categories,"Lock screen","Charging info, double tap and fingerprint","ic_ps_x_page_lockscreen",new Runnable(){public void run(){openPage("lockscreen");}});

        finishGroup(categories);

        categories=homeSection(page,"Sharing");

        navigation(categories,"Share menu","Reorder pinned apps and hide sharing apps","ic_ps_share_sheet",new Runnable(){public void run(){openPage("share_menu");}});

        navigation(categories,"Files","Newest files first, in Files and the file picker","ic_ps_files_category",new Runnable(){public void run(){openPage("files");}});

        finishGroup(categories);

        categories=homeSection(page,"Patreon");

        navigation(categories,"Android Auto","Your phone on your car's screen","ic_ps_x_android_auto",new Runnable(){public void run(){openPage(AutoApp.PAGE);}});
        PatronUi.navigationBadge(this,(LinearLayout)categories.getChildAt(categories.getChildCount()-1),"Android Auto");

        navigation(categories,"Google apps","Phone, Chrome, Gboard, Google, News and watch","ic_ps_google_apps",new Runnable(){public void run(){openPage("google_apps");}});

        googleNavigationIcon(categories);

        navigation(categories,"Pixel Suite apps","Pixel dialer, Pixel search and Pixel PDF","ic_ps_suite_apps",new Runnable(){public void run(){openPage("suite_apps");}});
        PatronUi.navigationBadge(this,(LinearLayout)categories.getChildAt(categories.getChildCount()-1),"Pixel Suite apps");

        navigation(categories,"Feeds","Your widgets and the Google feed, left and right","ic_ps_widget_panel",new Runnable(){public void run(){openPage("pixelsuite_widget_panel");}});

        navigation(categories,"VPN","Open-source servers worldwide","ic_ps_vpn",new Runnable(){public void run(){openPage("vpn");}});

        PatronUi.navigationBadge(this,(LinearLayout)categories.getChildAt(categories.getChildCount()-1),"VPN");

        finishGroup(categories);

        categories=homeSection(page,"Protection");

        navigation(categories,"Privacy & Security","Lock apps and folders","ic_ps_privacy",new Runnable(){public void run(){openPage("privacy");}});

        navigation(categories,"Do Not Annoy","Keep incoming calls quiet and stay connected","ic_ps_do_not_annoy",new Runnable(){public void run(){openPage("do_not_annoy");}});
        navigation(categories,"OTA & Store blocker","Play Store updates and system updates","ic_ps_update_blocker",new Runnable(){public void run(){openPage("blockers");}});

        finishGroup(categories);

        categories=homeSection(page,"More");
        navigation(categories,"Autofill OTP","Codes from your messages, right above the keyboard","ic_ps_otp",new Runnable(){public void run(){openPage("otp");}});

        navigation(categories,"Sound","Volume keys and headphones","ic_ps_x_page_sound",new Runnable(){public void run(){openPage("sound");}});

        navigation(categories,"System","Rotation, animations, pop-ups and menus","ic_ps_x_page_system",new Runnable(){public void run(){openPage("system_tweaks");}});

        navigation(categories,"Miscellaneous","Screenshots, accessibility, keyboard and developer options","ic_ps_miscellaneous",new Runnable(){public void run(){openPage("miscellaneous");}});

        finishGroup(categories);

        section(page,"Pixel Suite");LinearLayout about=group(page);navigation(about,"Changelog","What's new","ic_ps_changelog",new Runnable(){public void run(){openPage("changelog");}});navigation(about,"Updates","Check for updates","ic_ps_update",new Runnable(){public void run(){openPage("updates");}});navigation(about,"About and support","Setup, community and support","ic_ps_info",new Runnable(){public void run(){openPage("about");}});finishGroup(about);LinearLayout health=group(page);healthRow(health);finishGroup(health);
    }

    private ImageView brandIcon(int index){
        ImageView icon=new ImageView(this);icon.setImageDrawable(drawable(CommunityLinks.ICONS[index]));icon.setScaleType(ImageView.ScaleType.FIT_CENTER);icon.setPadding(dp(10),dp(10),dp(10),dp(10));GradientDrawable bg=new GradientDrawable();bg.setColor(CommunityLinks.BADGES[index]);bg.setCornerRadius(dp(16));icon.setBackground(bg);icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);return icon;
    }

    private void communityActions(LinearLayout page){
        LinearLayout actions=new LinearLayout(this);actions.setOrientation(LinearLayout.VERTICAL);LinearLayout.LayoutParams outer=new LinearLayout.LayoutParams(-1,-2);outer.bottomMargin=dp(12);page.addView(actions,outer);

        int[] order={0,2,1};for(int position=0;position<order.length;position++){
            final int index=order[position];LinearLayout button=new LinearLayout(this);button.setOrientation(LinearLayout.HORIZONTAL);button.setGravity(Gravity.CENTER_VERTICAL);button.setPadding(dp(18),dp(16),dp(18),dp(16));button.setMinimumHeight(dp(80));button.setBackground(rowBackground(dp(24),dp(24)));

            LinearLayout.LayoutParams iconParams=new LinearLayout.LayoutParams(dp(48),dp(48));iconParams.rightMargin=dp(16);button.addView(brandIcon(index),iconParams);

            LinearLayout labels=new LinearLayout(this);labels.setOrientation(1);labels.addView(text(CommunityLinks.NAMES[index],18,mText,false));

            TextView caption=text(CommunityLinks.CAPTIONS[index],14,mTextSecondary,false);caption.setPadding(0,dp(4),0,0);labels.addView(caption);button.addView(labels,new LinearLayout.LayoutParams(0,-2,1));

            button.setClickable(true);button.setFocusable(true);button.setContentDescription(I18n.cs(CommunityLinks.NAMES[index]+". "+CommunityLinks.CAPTIONS[index]+". Opens an external app."));button.setOnClickListener(new View.OnClickListener(){public void onClick(View v){CommunityLinks.open(SettingsActivity.this,index);}});

            LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,-2,0);if(position>0)bp.topMargin=dp(8);actions.addView(button,bp);
        }
    }

    private void updateAdProtectionStatus(){
        if(mAdProtectionStatus!=null){mAdProtectionStatus.setText(I18n.cs(PatronAccess.unlocked()?"Included with your membership":"Unlock ad blocking with a membership"));mAdProtectionStatus.setClickable(!PatronAccess.unlocked());mAdProtectionStatus.setFocusable(!PatronAccess.unlocked());}
    }
    private void appendScopeFooter(LinearLayout page,String id){
        String note="do_not_annoy".equals(id)?FeatureScopes.doNotAnnoy(mDnaPixelStack):FeatureScopes.get(id);if(note==null)return;
        if(ScopePanel.installedEntries(this,ScopePanel.entries(id,pageTitle(id),note)).isEmpty())return;
        String title=Feature.SCREENSHOT_DOODLES.equals(id)||Feature.SCREENSHOT_FREE_CROP.equals(id)?"Pixel Studio setup":Feature.PHOTOS_DOODLES.equals(id)?"Google Photos setup":"LSPosed scope";
        section(page,title);ScopePanel.add(this,page,id,pageTitle(id),note,mText,mTextSecondary,mAccent);
    }
    private static final class PreviewEntry {
        final View heading;final LinearLayout card;final FeaturePreview preview;final String title;
        PreviewEntry(View h,LinearLayout c,FeaturePreview p,String t){heading=h;card=c;preview=p;title=t;}
    }
    private final java.util.List<PreviewEntry> mPreviewEntries=new java.util.ArrayList<PreviewEntry>();
    private void combineFeaturePreviews(LinearLayout page){
        if(mPreviewEntries.size()<2)return;
        PreviewEntry last=mPreviewEntries.get(mPreviewEntries.size()-1);int lastAt=page.indexOfChild(last.card);
        View anchor=lastAt+1<page.getChildCount()?page.getChildAt(lastAt+1):null;
        for(PreviewEntry entry:mPreviewEntries){entry.card.removeView(entry.preview);page.removeView(entry.heading);page.removeView(entry.card);}
        int at=anchor==null?page.getChildCount():page.indexOfChild(anchor);
        TextView heading=text("Features preview",14,mTextSecondary,true);heading.setPadding(dp(8),dp(4),dp(8),dp(8));page.addView(heading,at++);
        LinearLayout card=new LinearLayout(this);card.setOrientation(1);
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.bottomMargin=dp(16);page.addView(card,at,cp);
        for(int i=0;i<mPreviewEntries.size();i+=2){
            LinearLayout phones=new LinearLayout(this);phones.setOrientation(0);phones.setBaselineAligned(false);card.addView(phones,new LinearLayout.LayoutParams(-1,-2));
            for(int j=i;j<Math.min(i+2,mPreviewEntries.size());j++){
                PreviewEntry entry=mPreviewEntries.get(j);LinearLayout column=new LinearLayout(this);column.setOrientation(1);
                LinearLayout.LayoutParams col=new LinearLayout.LayoutParams(0,-2,1);if(j>i)col.leftMargin=dp(8);phones.addView(column,col);
                TextView label=text(entry.title,12,mTextSecondary,false);label.setGravity(Gravity.CENTER);label.setMaxLines(2);label.setMinimumHeight(dp(38));column.addView(label,new LinearLayout.LayoutParams(-1,dp(38)));
                column.addView(entry.preview,new LinearLayout.LayoutParams(-1,dp(280)));
            }
        }
    }
    private void featurePreview(LinearLayout page,FeaturePage feature){
        section(page,"Feature preview");
        View previewHeading=page.getChildAt(page.getChildCount()-1);
        LinearLayout card=new LinearLayout(this);
        card.setOrientation(1);
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);
        params.bottomMargin=dp(16);
        page.addView(card,params);

        String key=feature.key;
        int height="chrome_plus_transform".equals(key)||"chrome_extensions".equals(key)?360:"privacy_combined".equals(key)?400:
                (SuperDark.KEY.equals(key)||LauncherFeatures.DRAWER.equals(key)||LauncherFeatures.GRID.equals(key)
                ||"folder_sort".equals(key)||FolderDrag.TWO_FINGER.equals(key)||MultiDrag.KEY.equals(key))?330:300;
        FeaturePreview preview=new FeaturePreview(this,LauncherFeatures.HIDE_HOME_SHORTCUTS.equals(key)?LauncherFeatures.HIDE_SHORTCUTS:key);
        preview.setContentDescription(I18n.cs(feature.title+". A looping demo. It doesn't change your settings."));
        card.addView(preview,new LinearLayout.LayoutParams(-1,dp(height)));
        mPreviews.add(preview);
        mPreviewEntries.add(new PreviewEntry(previewHeading,card,preview,feature.title));
    }

    private void feedPreview(LinearLayout page,int mode){
        FeedPreview preview=new FeedPreview(this,mode,mText,mTextSecondary,mBg,mDark);
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,dp(318));
        params.bottomMargin=dp(6);
        page.addView(preview,params);
    }

    private LinearLayout feedRow(String icon,String title,String summary){
        LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(18),dp(16),dp(16),dp(16));row.setMinimumHeight(dp(72));
        FrameLayout badge=new FrameLayout(this);
        GradientDrawable circle=new GradientDrawable();circle.setShape(GradientDrawable.OVAL);circle.setColor(sectionColor(icon));badge.setBackground(circle);
        ImageView iv=new ImageView(this);Drawable d=drawable(icon);
        if(d!=null){d=d.mutate();d.setTint(sectionInk(icon));iv.setImageDrawable(d);}
        badge.addView(iv,new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.CENTER));
        LinearLayout.LayoutParams blp=new LinearLayout.LayoutParams(dp(40),dp(40));blp.rightMargin=dp(16);row.addView(badge,blp);
        LinearLayout texts=new LinearLayout(this);texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(text(title,17,mText,false));
        TextView s=text(summary,14,mTextSecondary,false);s.setPadding(0,dp(2),0,0);texts.addView(s);
        row.addView(texts,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1f));
        row.setContentDescription(I18n.cs(title));
        return row;
    }

    private View feedPaid(LinearLayout group,View row,final String gate){
        FrameLayout control=new FrameLayout(this);
        control.setTag("paid.row:"+gate);
        control.addView(row,new FrameLayout.LayoutParams(-1,-2));
        View cover=new View(this);
        cover.setTag("patron.cover");
        cover.setContentDescription(I18n.cs("Unlock this feature with a membership"));
        cover.setFocusable(true);
        cover.setOnClickListener(v->PatronUi.intercept(this,gate));
        control.addView(cover,new FrameLayout.LayoutParams(-1,-1));
        PatronUi.apply(control);
        group.addView(control,new LinearLayout.LayoutParams(-1,-2));
        return control;
    }

    private int secureNow(String key,int fallback){try{return android.provider.Settings.Secure.getInt(getContentResolver(),key,fallback);}catch(Throwable t){return fallback;}}

    private void feedPut(final String key,final boolean on,final String more){
        sSwitchValues.put(key,on);PixelScene.live(key);mSaves++;
        IO.execute(new Runnable(){public void run(){final boolean ok=Root.run("settings put secure "+key+" "+(on?1:0)+(more==null?"":"; settings put secure "+more))!=null;mMain.post(new Runnable(){public void run(){if(ok||isFinishing()||isDestroyed())return;sSwitchValues.remove(key);showRootBanner(true);AppToast.makeText(SettingsActivity.this,I18n.cs("Couldn't save: root access needed"),Toast.LENGTH_SHORT).show();}});}});
    }

    private final Runnable[] mFeedSides=new Runnable[2];
    private void feedSidesNow(String key){int i=WidgetPanel.KEY.equals(key)?0:WidgetPanel.LOCK_KEY.equals(key)?1:-1;if(i>=0&&mFeedSides[i]!=null)mFeedSides[i].run();}
    private void feedSides(LinearLayout group,final boolean lock){
        final String gate=lock?WidgetPanel.LOCK_KEY:WidgetPanel.KEY,widgetsKey=lock?WidgetPanel.LOCK_SIDE_KEY:WidgetPanel.SIDE_KEY,googleKey=lock?SideFeed.SIDE_LOCK:SideFeed.SIDE_HOME,googleOn=lock?SideFeed.KEY_LOCK:SideFeed.KEY_HOME;
        final boolean rtl=FeedPreview.systemRtl(),first=lock?!rtl:rtl;
        LinearLayout row=feedRow(lock?"ic_ps_feed_side_lock":"ic_ps_feed_side","Side","The Google feed takes the other side.");row.setTag("search.anchor:"+widgetsKey);
        final TextView about=(TextView)((LinearLayout)row.getChildAt(1)).getChildAt(1);
        final FeedPreview.Sides sides=new FeedPreview.Sides(this,mAccent,mOnAccent,mText,mDark?0x26ffffff:0x14000000);sides.setContentDescription(I18n.cs("Side"));
        final boolean[] right={false};
        final Runnable now=new Runnable(){public void run(){
            boolean widgets=setNow(gate),google=lock?setNow(googleOn):sSwitchValues.containsKey(googleOn)?sSwitchValues.get(googleOn):SideFeed.home(SettingsActivity.this);
            boolean is=widgets||!google?(secureNow(widgetsKey,0)==1?!first:first):secureNow(googleKey,0)==1;
            right[0]=is;sides.set(is,sides.isLaidOut());about.setText(I18n.cs(widgets&&google?"The Widgets feed comes in from this side, the Google feed from the other.":google?"The Google feed comes in from this side.":"The Widgets feed comes in from this side."));
        }};
        mFeedSides[lock?1:0]=now;now.run();
        sides.listen(new FeedPreview.Sides.Listener(){public void picked(final boolean want){
            if(PatronUi.intercept(SettingsActivity.this,gate))return;
            sides.set(want,true);if(want==right[0])return;right[0]=want;
            boolean widgets=setNow(gate);final int w=want==first?0:1,g=(widgets?!want:want)?1:0;
            FeedPreview.live(widgetsKey,w);FeedPreview.live(googleKey,g);
            IO.execute(new Runnable(){public void run(){final boolean ok=Root.run("settings put secure "+widgetsKey+" "+w+"; settings put secure "+googleKey+" "+g)!=null;mMain.post(new Runnable(){public void run(){
                if(isFinishing()||isDestroyed()||ok)return;
                right[0]=!want;sides.set(!want,true);FeedPreview.live(widgetsKey,1-w);FeedPreview.live(googleKey,1-g);showRootBanner(true);
            }});}});
        }});
        LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);slp.leftMargin=dp(12);row.addView(sides,slp);
        feedPaid(group,row,gate);
    }

    private void twin(LinearLayout group,final String key,String icon,String title,String summary){
        final Switch first=mSwitches.get(key);if(first==null)return;
        LinearLayout row=feedRow(icon,title,summary);final Switch sw=new Switch(this);sw.setClickable(false);sw.setFocusable(false);sw.setContentDescription(I18n.cs(title));
        sw.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{mAccent,mTextSecondary}));tintSwitchTrack(key,sw);sw.setChecked(first.isChecked());sw.jumpDrawablesToCurrentState();
        LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);slp.leftMargin=dp(12);row.addView(sw,slp);
        row.setClickable(true);row.setFocusable(true);row.setOnClickListener(new View.OnClickListener(){public void onClick(View v){if(PatronUi.intercept(SettingsActivity.this,key))return;if(first.isEnabled())first.toggle();}});
        sw.getViewTreeObserver();sw.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            final android.view.ViewTreeObserver.OnPreDrawListener same=new android.view.ViewTreeObserver.OnPreDrawListener(){boolean shown;public boolean onPreDraw(){if(sw.isChecked()!=first.isChecked()){sw.setChecked(first.isChecked());if(!shown)sw.jumpDrawablesToCurrentState();}shown=true;if(sw.isEnabled()!=first.isEnabled())sw.setEnabled(first.isEnabled());return true;}};
            public void onViewAttachedToWindow(View v){v.getViewTreeObserver().addOnPreDrawListener(same);}public void onViewDetachedFromWindow(View v){v.getViewTreeObserver().removeOnPreDrawListener(same);}
        });
        group.addView(row,new LinearLayout.LayoutParams(-1,-2));
    }

    void styleSwitch(Switch sw){
        sw.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{mAccent,mTextSecondary}));
        tintSwitchTrack("",sw);
    }
    private Switch menuSwitch(final String key,String title,final Runnable changed){
        final Switch sw=new Switch(this);
        sw.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{mAccent,mTextSecondary}));
        tintSwitchTrack(key,sw);
        sw.setContentDescription(I18n.cs(title));
        Boolean known=sSwitchValues.get(key);
        if(known!=null){sw.setChecked(known);sw.jumpDrawablesToCurrentState();}else sw.setVisibility(View.INVISIBLE);
        sw.setEnabled(known!=null);
        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener(){@Override public void onCheckedChanged(CompoundButton b,boolean on){
            if(!mUpdating){sSwitchValues.put(key,on);save(key,on,sw);updateMiscPicker();FeedPreview.live(key,on?1:0);feedSidesNow(key);PixelScene.live(key);}
            if(changed!=null)changed.run();
        }});
        mSwitches.put(key,sw);
        if(changed!=null)sw.addOnLayoutChangeListener(new View.OnLayoutChangeListener(){public void onLayoutChange(View v,int l,int t,int r,int b,int ol,int ot,int or,int ob){changed.run();}});
        return sw;
    }

    private void extraPreview(LinearLayout page,String key,String title){featurePreview(page,new FeaturePage("launcher",key,"ic_ps_folder_grid",title,""));}

    private TextView mUpdateStatus;

    private android.widget.ProgressBar mUpdateProgress;

    private void beginUpdateInstall(){
        UpdateInstaller.start(this,new UpdateInstaller.Progress(){public void show(String message,int percent){
            if(isDestroyed()||isFinishing())return;

            if(mUpdateStatus!=null)mUpdateStatus.setText(I18n.cs(message));

            if(mUpdateProgress!=null){mUpdateProgress.setVisibility(View.VISIBLE);mUpdateProgress.setIndeterminate(percent<0&&message.contains("Verifying"));if(percent>=0){mUpdateProgress.setIndeterminate(false);mUpdateProgress.setProgress(percent);}else if(!message.contains("Verifying"))mUpdateProgress.setVisibility(View.GONE);}
        }});
    }

    private void startBackup(){
        try{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE,Backup.fileName());startActivityForResult(i,Backup.SAVE);}
        catch(Exception e){AppToast.makeText(this,I18n.cs("No file picker available"),Toast.LENGTH_LONG).show();}
    }
    private void startRestore(){
        try{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*"+"/"+"*").putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/json","text/plain","application/octet-stream"});startActivityForResult(i,Backup.OPEN);}
        catch(Exception e){AppToast.makeText(this,I18n.cs("No file picker available"),Toast.LENGTH_LONG).show();}
    }
    private void backupResult(final int request,final Intent data){
        final android.net.Uri uri=data==null?null:data.getData();if(uri==null)return;
        if(request==Backup.SAVE){
            AppToast.makeText(this,I18n.cs("Backing up…"),Toast.LENGTH_SHORT).show();
            IO.execute(new Runnable(){public void run(){boolean ok;try{String json=Backup.create(SettingsActivity.this);java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt");if(out==null)throw new java.io.IOException();try{out.write(json.getBytes("UTF-8"));}finally{out.close();}ok=true;}catch(Throwable t){ok=false;}
                final boolean done=ok;mMain.post(new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;if(done)AppToast.makeText(SettingsActivity.this,I18n.cs("Backup saved"),Toast.LENGTH_SHORT).show();else{showRootBanner(true);AppToast.makeText(SettingsActivity.this,I18n.cs("Couldn't back up: root access needed"),Toast.LENGTH_LONG).show();}}});}});
            return;
        }
        IO.execute(new Runnable(){public void run(){org.json.JSONObject read=null;try{java.io.InputStream in=getContentResolver().openInputStream(uri);if(in!=null)try{java.io.ByteArrayOutputStream b=new java.io.ByteArrayOutputStream();byte[] buf=new byte[65536];for(int n;(n=in.read(buf))>0;)b.write(buf,0,n);read=Backup.read(b.toString("UTF-8"));}finally{in.close();}}catch(Throwable ignored){}
            final org.json.JSONObject backup=read;mMain.post(new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;
                if(backup==null){AppToast.makeText(SettingsActivity.this,I18n.cs("That isn't a Pixel Suite backup"),Toast.LENGTH_LONG).show();return;}
                showSettingsDialog(new AlertDialog.Builder(SettingsActivity.this).setTitle(I18n.cs("Restore this backup?")).setMessage(I18n.cs(Backup.summary(backup))).setNegativeButton(I18n.cs("Cancel"),null).setPositiveButton(I18n.cs("Restore"),new DialogInterface.OnClickListener(){public void onClick(DialogInterface d,int w){
                    AppToast.makeText(SettingsActivity.this,I18n.cs("Restoring…"),Toast.LENGTH_SHORT).show();
                    IO.execute(new Runnable(){public void run(){final boolean ok=Backup.restore(SettingsActivity.this,backup);mMain.post(new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;
                        if(ok){AppToast.makeText(SettingsActivity.this,I18n.cs("Backup restored"),Toast.LENGTH_SHORT).show();recreate();}else{showRootBanner(true);AppToast.makeText(SettingsActivity.this,I18n.cs("Couldn't restore: root access needed"),Toast.LENGTH_LONG).show();}}});}});
                }}).create());}});}});
    }

    @Override public void onTrimMemory(int level){super.onTrimMemory(level);if(level>=TRIM_MEMORY_UI_HIDDEN){PixelScene.Stage.forget();CarStudio.forget();Keep.trim(getApplicationContext());}}
    private void headerPicked(final android.net.Uri picture){
        IO.execute(new Runnable(){public void run(){
            final boolean ok=HeaderPicture.save(SettingsActivity.this,picture)&&Root.run("settings put secure "+PixelShade.PICTURE+" 0; sleep 0.3; settings put secure "+PixelShade.PICTURE+" 2")!=null;
            mMain.post(new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;if(ok){mPicNow=2;getSharedPreferences("pixelsuite_ui",MODE_PRIVATE).edit().putInt("qs_picture_last",2).apply();mNavSaved.put(PixelShade.PICTURE,"2");pictureShown();pictureReset(true);PixelScene.live(PixelShade.PICTURE);}AppToast.makeText(SettingsActivity.this,I18n.cs(ok?"Saved. Pull down Quick settings to see it.":"This picture couldn't be opened"),Toast.LENGTH_SHORT).show();}});
        }});
    }
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==HeaderPicture.PICK){if(result==RESULT_OK&&data!=null&&data.getData()!=null)headerPicked(data.getData());return;}if(request==PixelSearchPage.PICK_CONTACT){if(mSearchPage!=null)mSearchPage.picked(result,data);return;}if((request==Backup.SAVE||request==Backup.OPEN)&&result==RESULT_OK){backupResult(request,data);return;}if(request==CallRecordingSettings.PICK_FOLDER&&mCallRecordingSettings!=null){mCallRecordingSettings.result(result,data);return;}if(request==202&&getIntent().getBooleanExtra("resume_update_install",false)){getIntent().removeExtra("resume_update_install");try{if((Boolean)getPackageManager().getClass().getMethod("canRequestPackageInstalls").invoke(getPackageManager()))beginUpdateInstall();else if(mUpdateStatus!=null)mUpdateStatus.setText(I18n.cs("Installation permission was not enabled. Tap Download and install when ready."));}catch(Exception unavailable){}}}

    private void buildUpdates(LinearLayout page){
        explanation(page,"Pixel Suite checks for updates and installs them right here.");

        final android.widget.Switch automatic=new android.widget.Switch(this);automatic.setText(I18n.cs("Check for updates automatically"));android.graphics.drawable.Drawable updateIcon=drawable("ic_ps_update_auto");if(updateIcon!=null){updateIcon=updateIcon.mutate();updateIcon.setTint(mAccent);updateIcon.setBounds(0,0,dp(24),dp(24));automatic.setCompoundDrawables(updateIcon,null,null,null);automatic.setCompoundDrawablePadding(dp(12));}automatic.setTextColor(mText);automatic.setChecked(ReleaseUpdates.enabled(this));automatic.setPadding(dp(18),dp(16),dp(18),dp(16));page.addView(automatic);

        automatic.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener(){public void onCheckedChanged(android.widget.CompoundButton v,boolean checked){ReleaseUpdates.prefs(SettingsActivity.this).edit().putBoolean("enabled",checked).apply();ReleaseUpdates.schedule(SettingsActivity.this);if(checked)ReleaseUpdates.check(SettingsActivity.this,false,null);}});

        final TextView status=text(ReleaseUpdates.status(this),15,mTextSecondary,false);mUpdateStatus=status;status.setPadding(dp(18),dp(12),dp(18),dp(16));page.addView(status);mUpdateProgress=new android.widget.ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);mUpdateProgress.setMax(100);mUpdateProgress.setVisibility(View.GONE);page.addView(mUpdateProgress,new LinearLayout.LayoutParams(-1,dp(8)));

        LinearLayout actions=group(page);

        navigation(actions,"Check now","Check for updates now","ic_ps_update_check",new Runnable(){public void run(){status.setText(I18n.cs("Checking for updates…"));ReleaseUpdates.check(SettingsActivity.this,true,new ReleaseUpdates.Result(){public void done(String message){if(!isDestroyed())status.setText(I18n.cs(message));}});}});

        navigation(actions,"Allow update notifications","Turn on notifications in Android settings","ic_ps_update_bell",new Runnable(){public void run(){if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},201);else{Intent settings=new Intent("android.settings.APP_NOTIFICATION_SETTINGS");settings.putExtra("android.provider.extra.APP_PACKAGE",getPackageName());try{startActivity(settings);}catch(Exception unavailable){AppToast.makeText(SettingsActivity.this,I18n.cs("Open Android app settings to manage notifications."),0).show();}}}});

        navigation(actions,"Download and install","Download and install the update in Pixel Suite","ic_ps_update_install",new Runnable(){public void run(){beginUpdateInstall();}});

        finishGroup(actions);
    }

    private boolean mGmsScopeShown;
    private void showGmsScopeDialog(boolean reboot){
        if(mGmsScopeShown)return;
        if(isFinishing()||isDestroyed()||!mPageResumed){GmsScope.checked=false;return;}
        mGmsScopeShown=true;
        showSettingsDialog(new AlertDialog.Builder(this).setTitle(I18n.cs(reboot?GmsScope.REBOOT_TITLE:GmsScope.TITLE)).setMessage(I18n.cs(reboot?GmsScope.REBOOT_MESSAGE:GmsScope.MESSAGE)).setPositiveButton(I18n.cs("OK"),null).create());
    }

    private final java.util.List<AlertDialog> mSettingsDialogs=new java.util.ArrayList<AlertDialog>();

    void showSettingsDialog(final AlertDialog dialog){
        dialog.setCancelable(true);dialog.setCanceledOnTouchOutside(true);
        if(dialog.getWindow()!=null&&AppMotion.enabled(this)){int bloom=getResources().getIdentifier("PsBloomDialog","style",getPackageName());if(bloom!=0)dialog.getWindow().setWindowAnimations(bloom);}
        dialog.show();Rtl.dialog(dialog);mSettingsDialogs.add(dialog);dialog.setOnDismissListener(new DialogInterface.OnDismissListener(){public void onDismiss(DialogInterface d){mSettingsDialogs.remove(dialog);}});

        Window window=dialog.getWindow();if(window==null)return;TapFeedback.watch(window.getDecorView());

        styleSettingsWindow(window);
        AppPanelBounds.fit(this,window,window.getAttributes().width,-2);

        for(String name:new String[]{"parentPanel","topPanel","contentPanel","buttonPanel"}){
            int id=getResources().getIdentifier(name,"id","android");View panel=window.getDecorView().findViewById(id);if(panel!=null)panel.setBackgroundColor(Color.TRANSPARENT);
        }

        ToastMotion.watchScroll(window.getDecorView());colorSettingsDialog(window.getDecorView());

        final boolean rtlList=Rtl.on()&&dialog.getListView()!=null;
        if(rtlList)for(View p=dialog.getListView();p!=null&&p!=window.getDecorView();p=p.getParent() instanceof View?(View)p.getParent():null)p.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        if(dialog.getListView()!=null)dialog.getListView().setOnHierarchyChangeListener(new ViewGroup.OnHierarchyChangeListener(){public void onChildViewAdded(View parent,View child){colorSettingsDialog(child);if(rtlList)rtlChoice(child);}public void onChildViewRemoved(View parent,View child){}});
        if(rtlList){android.widget.ListView lv=dialog.getListView();for(int i=0;i<lv.getChildCount();i++)rtlChoice(lv.getChildAt(i));}

        for(int which:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL})if(dialog.getButton(which)!=null)dialog.getButton(which).setTextColor(mAccent);
    }

    private static void rtlChoice(View child){
        if(child instanceof android.widget.CheckedTextView){
            child.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            ((TextView)child).setTextDirection(View.TEXT_DIRECTION_RTL);((TextView)child).setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END);((TextView)child).setGravity(android.view.Gravity.RIGHT|android.view.Gravity.CENTER_VERTICAL);
            final android.widget.CheckedTextView c=(android.widget.CheckedTextView)child;
            c.post(new Runnable(){public void run(){try{
                android.graphics.drawable.Drawable[] d=c.getCompoundDrawables();
                if(d[0]==null&&(d[2]!=null||c.getCheckMarkDrawable()!=null))Health.problem("SettingsActivity","dialog choice on the wrong side","right-to-left: a choice dialog's radio or checkbox is on the right instead of the left");
            }catch(Throwable error){Health.caught(error);}}});
            return;
        }
        child.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        if(child instanceof TextView){((TextView)child).setTextDirection(View.TEXT_DIRECTION_RTL);((TextView)child).setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);}
    }

    private void styleSettingsWindow(Window window){
        if(window==null)return;TapFeedback.watch(window.getDecorView());

        try{
            final View panel=window.getDecorView();
            final int want=mDark?0:(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|0x10);
            panel.setSystemUiVisibility((panel.getSystemUiVisibility()&~(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|0x10))|want);
            try{Object controller=View.class.getMethod("getWindowInsetsController").invoke(panel);
                if(controller!=null)controller.getClass().getMethod("setSystemBarsAppearance",int.class,int.class).invoke(controller,mDark?0:(8|16),8|16);}catch(Throwable older){}
            panel.post(new Runnable(){public void run(){try{
                if((panel.getSystemUiVisibility()&View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR)!=(want&View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR))Health.problem("SettingsActivity","panel status bar icons","a panel is open with "+(mDark?"dark":"light")+" status bar icons asked for the wrong theme");
            }catch(Throwable error){Health.caught(error);}}});
        }catch(Throwable error){Health.caught(error);}

        if(AppSurfaces.active(this)){window.setBackgroundDrawable(AppSurfaces.dialog(this,28));AppSurfaces.dim(window,.0f);}

        else if(FrostedDialog.wanted(this)){window.setBackgroundDrawable(new FrostedDialog(this,dp(28)));window.setDimAmount(0f);}

        else{GradientDrawable fill=new GradientDrawable();fill.setColor(mBg);fill.setCornerRadius(dp(28));window.setBackgroundDrawable(fill);window.setDimAmount(0f);}

        try{
            final Window w=window;
            if(w.getAttributes().dimAmount<=0f)w.clearFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);else w.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            w.getDecorView().post(new Runnable(){public void run(){try{
                android.view.WindowManager.LayoutParams lp=w.getAttributes();
                if(!mDark&&(lp.flags&android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND)!=0)Health.problem("SettingsActivity","panel status bar icons","a panel in the light theme still dims the page (dim "+lp.dimAmount+"), so the status bar icons turn white while it is open");
            }catch(Throwable error){Health.caught(error);}}});
        }catch(Throwable error){Health.caught(error);}

        AppSurfaces.invalidateTree(window.getDecorView());
    }

    private void colorSettingsDialog(View view){
        if(view instanceof ColorSheet)return;
        if(view instanceof TextView)((TextView)view).setTextColor(mText);

        if(view instanceof android.widget.CheckedTextView){
            ColorStateList checks=new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{mAccent,mTextSecondary});

            ((android.widget.CheckedTextView)view).setCheckMarkTintList(checks);
        }

        if(view instanceof ViewGroup){ViewGroup group=(ViewGroup)view;for(int i=0;i<group.getChildCount();i++)colorSettingsDialog(group.getChildAt(i));}
    }

    private void consolidateExplanations(LinearLayout page,String id){
        java.util.ArrayList<TextView> notes=new java.util.ArrayList<TextView>();
        java.util.ArrayList<View> headings=new java.util.ArrayList<View>();
        int first=-1;
        for(int i=0;i<page.getChildCount();i++){
            View child=page.getChildAt(i);
            if("ps_explanation".equals(child.getTag()) && child instanceof TextView){
                notes.add((TextView)child);if(first<0)first=i;
                if(i>0){View previous=page.getChildAt(i-1);if("ps_section".equals(previous.getTag())){headings.add(previous);if(first==i)first=i-1;}}
            }
        }
        if(notes.isEmpty())return;
        java.util.LinkedHashSet<String> points=new java.util.LinkedHashSet<String>();
        for(TextView note:notes)for(String paragraph:note.getText().toString().split("\n\\s*\n")){String point=paragraph.trim().replaceFirst("^(?:[•·]\\s*)+", "");if(!point.isEmpty())points.add(point);}
        if(LauncherFeatures.RENAME.equals(id)){
            points.clear();points.add("Hold an app and choose Rename. It shows right away everywhere.");
            points.add("Reset restores the original name. Work-profile and Private Space apps keep their names.");
        }else if("recents".equals(id)){
            points.clear();points.add("Lock a card from its menu to keep it when you clear apps.");
            points.add("For fingerprint or PIN protection, use Privacy & Security.");
            points.add("Turn your phone sideways in recents for a cleaner view.");
        }
        for(TextView note:notes)page.removeView(note);for(View heading:headings)page.removeView(heading);
        StringBuilder body=new StringBuilder();for(String point:points){if(body.length()>0)body.append("\n\n");body.append("• ").append(point);}
        explanation(page,body.toString());View panel=page.getChildAt(page.getChildCount()-1);page.removeView(panel);page.addView(panel,Math.min(first,page.getChildCount()));
        if("do_not_annoy".equals(id)&&panel instanceof TextView){
            TextView note=(TextView)panel;
            boolean black=AppSurfaces.active(this);
            GradientDrawable circle=new GradientDrawable();circle.setShape(GradientDrawable.OVAL);circle.setColor(black?0xff1a1a1a:mDark?0xff2b2b30:android.graphics.Color.WHITE);
            Drawable mark=drawable("brand_telegram_glyph");
            if(mark!=null){
                mark=mark.mutate();mark.setTint(mDark||black?0xffe6e6ea:0xff1f1f1f);
                android.graphics.drawable.LayerDrawable bubble=new android.graphics.drawable.LayerDrawable(new Drawable[]{AppSurfaces.role(this,circle,999,SuperDarkPalette.FIELD,false),mark});
                bubble.setLayerInset(1,dp(4),dp(5),dp(6),dp(5));bubble.setBounds(0,0,dp(24),dp(24));
                android.text.SpannableStringBuilder linked=new android.text.SpannableStringBuilder(note.getText());
                int end=linked.toString().indexOf("Telegram for the APK.");
                if(end>=0)end+="Telegram for the APK.".length();
                else{String tg=I18n.t("Telegram");end=linked.toString().indexOf(tg);if(end>=0)end+=tg.length();}
                if(end>=0){linked.insert(end,"\u00A0\uFFFC");
                    linked.setSpan(new android.text.style.ImageSpan(bubble){
                        @Override public int getSize(android.graphics.Paint paint,CharSequence text,int start,int end,android.graphics.Paint.FontMetricsInt metrics){
                            int size=getDrawable().getBounds().width();
                            if(metrics!=null){android.graphics.Paint.FontMetricsInt font=paint.getFontMetricsInt();int center=(font.ascent+font.descent)/2;metrics.ascent=Math.min(font.ascent,center-size/2);metrics.descent=Math.max(font.descent,center+size/2);metrics.top=Math.min(font.top,metrics.ascent);metrics.bottom=Math.max(font.bottom,metrics.descent);}
                            return size;
                        }
                        @Override public void draw(android.graphics.Canvas canvas,CharSequence text,int start,int end,float x,int top,int y,int bottom,android.graphics.Paint paint){
                            Drawable icon=getDrawable();android.graphics.Paint.FontMetrics metrics=paint.getFontMetrics();int saved=canvas.save();canvas.translate(x,y+(metrics.ascent+metrics.descent-icon.getBounds().height())/2f);icon.draw(canvas);canvas.restoreToCount(saved);
                        }
                    },end+1,end+2,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    linked.setSpan(new android.text.style.ClickableSpan(){public void onClick(View view){CommunityLinks.open(SettingsActivity.this,0);}public void updateDrawState(android.text.TextPaint paint){paint.setUnderlineText(false);}},end+1,end+2,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    note.setText(I18n.cs(linked));note.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());note.setHighlightColor(android.graphics.Color.TRANSPARENT);
                }
            }
        }
    }

    private void healthRow(LinearLayout group){
        try{
            Class<?> k=Class.forName("io.github.pixelsuite.HealthPage");
            java.lang.reflect.Method sm=k.getDeclaredMethod("summary",android.content.Context.class),am=k.getDeclaredMethod("alert",android.content.Context.class);sm.setAccessible(true);am.setAccessible(true);
            navigation(group,"Health check","Analyzes every feature and finds what needs fixing","ic_ps_heartbeat",new Runnable(){public void run(){openPage("health");}});
            heartbeat(group);
            if((Boolean)am.invoke(null,this)){java.util.ArrayList<TextView> found=new java.util.ArrayList<TextView>();healthTexts(group.getChildAt(group.getChildCount()-1),found);if(found.size()>1)found.get(found.size()-1).setTextColor(0xFFE5484D);}
        }catch(Throwable ignored){}
    }

    private void heartbeat(LinearLayout group){
        try{
            final ImageView icon=(ImageView)((LinearLayout)group.getChildAt(group.getChildCount()-1)).getChildAt(0);
            Drawable base=drawable("ic_ps_heartbeat_heart");final HeartbeatDrawable heart=base==null?null:new HeartbeatDrawable(base.mutate());
            if(heart!=null){
                icon.setImageDrawable(heart);icon.setBackground(null);icon.setPadding(0,0,0,0);icon.setElevation(0);icon.setScaleType(ImageView.ScaleType.FIT_XY);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(56),dp(56));lp.leftMargin=-dp(6);lp.rightMargin=dp(10);lp.topMargin=-dp(6);lp.bottomMargin=-dp(6);icon.setLayoutParams(lp);

                for(android.view.ViewParent p=icon.getParent();p instanceof ViewGroup&&p!=group.getParent();p=p.getParent()){((ViewGroup)p).setClipToPadding(false);((ViewGroup)p).setClipChildren(false);}
            }else{Drawable d=drawable("ic_ps_heartbeat");if(d!=null)icon.setImageDrawable(d.mutate());}
            if(!AppMotion.enabled(this))return;
            final android.animation.ValueAnimator beat=android.animation.ValueAnimator.ofFloat(0f,1f);
            beat.setDuration(1100);beat.setRepeatCount(android.animation.ValueAnimator.INFINITE);beat.setInterpolator(new android.view.animation.LinearInterpolator());
            beat.addUpdateListener(new android.animation.ValueAnimator.AnimatorUpdateListener(){public void onAnimationUpdate(android.animation.ValueAnimator a){
                float t=(Float)a.getAnimatedValue();

                float s=t<0.14f?bump(t/0.14f,0.16f):t>=0.2f&&t<0.36f?bump((t-0.2f)/0.16f,0.10f):0f;
                if(heart!=null){heart.pulse(s);heart.phase(t);}
            }});
            icon.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
                public void onViewAttachedToWindow(View v){if(!beat.isStarted())beat.start();}
                public void onViewDetachedFromWindow(View v){beat.cancel();if(heart!=null){heart.pulse(0f);heart.phase(-1f);}}
            });
            if(icon.isAttachedToWindow())beat.start();
        }catch(Throwable ignored){}
    }
    private static float bump(float x,float peak){return (float)(Math.sin(Math.PI*x)*peak);}

    private static void healthTexts(View v,java.util.ArrayList<TextView> out){
        if(v instanceof TextView)out.add((TextView)v);
        else if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)healthTexts(((ViewGroup)v).getChildAt(i),out);
    }

    private static int changelogItems(String body){int n=0;for(String line:body.split("\n"))if(line.trim().startsWith("\u2022"))n++;return n;}

    private void changelogEntry(LinearLayout page,String heading,String body){
        section(page,heading);

        LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(18),dp(16),dp(18),dp(18));card.setBackground(AppSurfaces.card(this,20));
        String[] blocks=body.trim().split("\\n\\s*\\n");
        boolean any=false;
        for(int b=0;b<blocks.length;b++){
            String[] lines=blocks[b].trim().split("\\n");
            if(lines.length==0||lines[0].trim().isEmpty())continue;
            boolean list=lines.length>1;
            if(!list&&b>0&&b==blocks.length-1){
                TextView foot=text(lines[0].trim(),14,mTextSecondary,false);foot.setText(I18n.cs(ChangelogText.format(lines[0].trim())));foot.setLineSpacing(dp(3),1);foot.setTextIsSelectable(true);ChangelogText.tappable(foot);
                LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(-1,-2);fp.topMargin=any?dp(26):0;card.addView(foot,fp);any=true;continue;
            }
            if(!list){
                TextView intro=text(lines[0].trim(),16,mText,false);intro.setText(I18n.cs(ChangelogText.format(lines[0].trim())));intro.setLineSpacing(dp(4),1);intro.setTextIsSelectable(true);ChangelogText.tappable(intro);
                LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(-1,-2);ip.topMargin=any?dp(26):0;card.addView(intro,ip);any=true;
            }else{
                TextView title=text(lines[0].trim(),17,mText,true);
                LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(-1,-2);tp.topMargin=any?dp(32):0;card.addView(title,tp);any=true;
                for(int i=1;i<lines.length;i++){
                    String line=lines[i].trim();if(line.isEmpty())continue;
                    String[] item=ChangelogText.split(line);
                    LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
                    TextView mark=text(item[0],"\u2022".equals(item[0])?16:15,mTextSecondary,false);mark.setGravity(Gravity.CENTER_HORIZONTAL);mark.setIncludeFontPadding(true);
                    TextView words=text(item[1],15,mText,false);words.setText(I18n.cs(ChangelogText.item(item[1])));words.setLineSpacing(dp(3),1);words.setTextIsSelectable(true);ChangelogText.tappable(words);
                    row.addView(mark,new LinearLayout.LayoutParams(dp(30),-2));row.addView(words,new LinearLayout.LayoutParams(0,-2,1));
                    LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.topMargin=dp(i==1?14:24);card.addView(row,rp);
                }
            }
        }
        if(!any)return;
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(12);page.addView(card,lp);
    }

    private void chromeGuidePart(LinearLayout card,String title,String body){
        TextView heading=text(title,15,mText,true);heading.setPadding(0,dp(12),0,dp(4));card.addView(heading,new LinearLayout.LayoutParams(-1,-2));
        TextView detail=text(body,15,mTextSecondary,false);detail.setLineSpacing(dp(3),1);card.addView(detail,new LinearLayout.LayoutParams(-1,-2));
    }

    private void explanation(LinearLayout page,String value){
        TextView t=text(value,15,mTextSecondary,false);t.setTag("ps_explanation");t.setPadding(dp(18),dp(16),dp(18),dp(18));t.setLineSpacing(dp(3),1);

        GradientDrawable bg=AppSurfaces.card(this,20);t.setBackground(bg);

        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(12);page.addView(t,lp);
    }

    private java.util.List<String> gboardBarChoice(){
        java.util.List<String> out=new java.util.ArrayList<String>();
        try{String v=android.provider.Settings.Secure.getString(getContentResolver(),GboardPlus.KEY_BAR);if(v!=null&&v.indexOf(':')>0)for(String id:v.substring(v.indexOf(':')+1).split(","))if(!id.isEmpty()&&!out.contains(id))out.add(id);}catch(Throwable ignored){}
        return out;
    }
    private String gboardBarLabel(String id){return GboardBarEditor.label(id);}
    private String gboardBarSummary(){
        java.util.List<String> c=gboardBarChoice();

        StringBuilder x=new StringBuilder();
        if(gboardSecure(GboardPlus.KEY_ROWS))x.append(gboardSecure(GboardPlus.KEY_ROWS_TOP)?" · Two rows, shortcuts on top":" · Two rows");
        if(gboardSecure(GboardPlus.KEY_HIDE_MENU)&&gboardSecure(GboardPlus.KEY_HIDE_RIGHT))x.append(" · Side buttons hidden");
        else if(gboardSecure(GboardPlus.KEY_HIDE_MENU))x.append(" · Menu button hidden");
        else if(gboardSecure(GboardPlus.KEY_HIDE_RIGHT))x.append(" · Emoji/voice hidden");
        if(c.isEmpty())return "Up to 7 shortcuts, their order, the side buttons and two rows"+x;
        StringBuilder b=new StringBuilder();for(String id:c){if(b.length()>0)b.append(", ");b.append(gboardBarLabel(id));}return b.append(x).toString();
    }
    private boolean gboardSecure(String key){try{return android.provider.Settings.Secure.getInt(getContentResolver(),key,0)==1;}catch(Throwable t){return false;}}

    private float[] gboardGeo(){
        float[] g={1f,0.5f,1f,0f};
        try{String v=android.provider.Settings.Secure.getString(getContentResolver(),GboardPlus.KEY_GEO);
            if(v!=null&&!v.trim().isEmpty()){String[] f=v.split(",");for(int i=0;i<4&&i<f.length;i++)g[i]=Float.parseFloat(f[i].trim());}}catch(Throwable ignored){}
        return g;
    }

    private String gboardAutoSummary(){return "Per language";}
    private String gboardGeoSummary(){
        float[] g=gboardGeo();
        if(Math.abs(g[0]-1f)<0.005f&&Math.abs(g[2]-1f)<0.005f&&Math.round(g[3])==0)return "Move and resize the keyboard";
        int up=Math.round(g[3]);return Math.round(g[0]*100)+"% wide · "+Math.round(g[2]*100)+"% tall · "+(up>=0?up+" dp up":(-up)+" dp down");
    }
    private void gboardResizer(){
        float[] g=gboardGeo();
        final boolean[] saved={false};
        GboardResizer.open(this,g[0],g[1],g[2],Math.round(g[3]),mDark,mBg,mCard,mText,mTextSecondary,mAccent,new GboardResizer.Saver(){public void save(float w,float cx,float h,int up){
            if(!PatronAccess.unlocked()){PatronPaper.open(SettingsActivity.this,0,null);return;}
            final String cmd="settings put secure "+GboardPlus.KEY_GEO+" "+GboardResizer.value(w,cx,h,up)+" && settings put secure "+GboardPlus.KEY_FREE+" 0 && am force-stop "+SuperDarkApps.GBOARD;
            IO.execute(new Runnable(){public void run(){final boolean ok=Root.run(cmd)!=null;mMain.post(new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;if(ok)saved[0]=true;android.widget.Toast.makeText(SettingsActivity.this,I18n.cs(ok?"Saved. Gboard restarts with the new size":"Couldn't save (root)"),android.widget.Toast.LENGTH_SHORT).show();}});}});
        }},new Runnable(){public void run(){if(saved[0]&&!isFinishing()&&!isDestroyed())recreate();}});
    }
    private void gboardBarEditor(){

        IO.execute(new Runnable(){public void run(){java.util.List<String> lines=Root.global("cat /data/data/"+SuperDarkApps.GBOARD+"/cache/pixelsuite_gboard_ids 2>/dev/null");final String list=lines==null?null:android.text.TextUtils.join("\n",lines);mMain.post(new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;GboardBarEditor.gboardList(list);gboardBarEditorOpen();}});}});
    }
    private void gboardBarEditorOpen(){
        GboardBarEditor.open(this,gboardBarChoice(),gboardSecure(GboardPlus.KEY_HIDE_MENU),gboardSecure(GboardPlus.KEY_HIDE_RIGHT),gboardSecure(GboardPlus.KEY_ROWS),gboardSecure(GboardPlus.KEY_ROWS_TOP),mDark,mBg,mCard,mText,mTextSecondary,mAccent,new GboardBarEditor.Saver(){public void save(java.util.List<String> order,boolean hideMenu,boolean hideRight,boolean rows,boolean rowsTop){
            if(!PatronAccess.unlocked()){PatronPaper.open(SettingsActivity.this,0,null);return;}
            StringBuilder v=new StringBuilder(String.valueOf(System.currentTimeMillis())).append(':');for(int i=0;i<order.size();i++){if(i>0)v.append(',');v.append(order.get(i));}
            final String cmd="settings put secure "+GboardPlus.KEY_BAR+" "+v+" && settings put secure "+GboardPlus.KEY_HIDE_MENU+" "+(hideMenu?1:0)+" && settings put secure "+GboardPlus.KEY_HIDE_RIGHT+" "+(hideRight?1:0)+" && settings put secure "+GboardPlus.KEY_ROWS+" "+(rows?1:0)+" && settings put secure "+GboardPlus.KEY_ROWS_TOP+" "+(rowsTop?1:0)+" && am force-stop "+SuperDarkApps.GBOARD;
            IO.execute(new Runnable(){public void run(){final boolean ok=Root.run(cmd)!=null;mMain.post(new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;android.widget.Toast.makeText(SettingsActivity.this,I18n.cs(ok?"Saved. Gboard restarts with your toolbar":"Couldn't save (root)"),android.widget.Toast.LENGTH_SHORT).show();if(ok)recreate();}});}});
        }});
    }
    private void navigation(LinearLayout group,String title,String summary,String icon,final Runnable action){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(18),dp(18),dp(18),dp(18));row.setMinimumHeight(dp(80));

        ImageView image=new ImageView(this);Drawable drawable=drawable(icon);if(drawable!=null){drawable=drawable.mutate();drawable.setTint(sectionInk(icon));image.setImageDrawable(drawable);}

        image.setPadding(dp(9),dp(9),dp(9),dp(9));image.setScaleType(ImageView.ScaleType.FIT_CENTER);GradientDrawable badge=new GradientDrawable();badge.setShape(GradientDrawable.OVAL);badge.setColor(sectionColor(icon));image.setBackground(badge);

        LinearLayout.LayoutParams iconParams=new LinearLayout.LayoutParams(dp(44),dp(44));iconParams.setMarginEnd(dp(16));row.addView(image,iconParams);

        final LinearLayout labels=new LinearLayout(this);labels.setOrientation(1);labels.addView(text(title,18,mText,false));
        final ImageView rowIcon=image;final String rowTitle=title;row.addOnLayoutChangeListener(new View.OnLayoutChangeListener(){public void onLayoutChange(View v,int l,int t,int r,int b,int ol,int ot,int or,int ob){checkRowGap(rowIcon,labels,rowTitle);}});

        final TextView description=text(summary,14,mTextSecondary,false);description.setPadding(0,dp(4),0,0);labels.addView(description);
        description.addOnLayoutChangeListener(new View.OnLayoutChangeListener(){public void onLayoutChange(View v,int l,int t,int r,int b,int ol,int ot,int or,int ob){checkRowText(description,rowTitle);}});

        row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));TextView arrow=text("\u203a",28,mTextSecondary,false);arrow.setPadding(dp(12),0,0,0);row.addView(arrow);

        if("Google apps".equals(title)||("Feeds".equals(title)&&"ic_ps_widget_panel".equals(icon))||"google_apps".equals(getIntent().getStringExtra("page")))PatronUi.navigationBadge(this,row,title);

        row.setClickable(true);row.setFocusable(true);row.setContentDescription(I18n.cs(title));row.setTag("search.anchor:"+title);row.setOnClickListener(new View.OnClickListener(){public void onClick(View v){action.run();}});group.addView(row,new LinearLayout.LayoutParams(-1,-2));
    }

    private static boolean sRowGapSaid;
    private void checkRowGap(View icon,View labels,String title){
        try{
            if(sRowGapSaid||icon.getWidth()<=0||labels.getWidth()<=0)return;
            boolean rtl=icon.getLayoutDirection()==View.LAYOUT_DIRECTION_RTL;
            int gap=rtl?icon.getLeft()-labels.getRight():labels.getLeft()-icon.getRight();
            if(gap>=dp(8))return;
            sRowGapSaid=true;
            Health.problem("SettingsActivity","row text under its icon","\""+title+"\" in "+(I18n.lang()==null?"English":I18n.lang())+(rtl?" (right-to-left)":"")+": "+gap+" px between the icon and the text (needs "+dp(16)+")");
        }catch(Throwable error){Health.caught(error);}
    }

    private static boolean sRowCutSaid;
    private void checkRowText(TextView text,String title){
        try{
            if(sRowCutSaid)return;
            android.text.Layout layout=text.getLayout();if(layout==null||text.getWidth()<=0)return;
            int lines=layout.getLineCount();if(lines<=0)return;
            int max=text.getMaxLines();
            if(layout.getEllipsisCount(lines-1)<=0&&!(max>0&&lines>max))return;
            sRowCutSaid=true;
            Health.problem("SettingsActivity","row text cut","\""+title+"\" in "+(I18n.lang()==null?"English":I18n.lang())+": its description doesn't show whole ("+lines+" lines)");
        }catch(Throwable error){Health.caught(error);}
    }

    private void updateChoiceLabel(String key,int value){
        TextView label=mChoiceLabels.get(key);String[] items=mChoiceItems.get(key);Integer offset=mChoiceOffsets.get(key);

        if(label!=null&&items!=null)label.setText(I18n.cs(items[Math.max(0,Math.min(items.length-1,value-(offset==null?0:offset)))]));

        if(LauncherFeatures.LABEL_LEVEL.equals(key)&&mLabelSlider!=null){mLabelSlider.setEnabled(true);mLabelSlider.setProgress(IconLabelScale.level(value));showLabelSize(value);}

        if(SurfaceStyle.KEY.equals(key)&&mStyleSlider!=null){mSavedStyle=Math.max(0,Math.min(2,value));mStyleLoaded=true;updateStyleControls();}
        if(DarkPages.KEY_WHEN.equals(key)&&mDarkTimes!=null)mDarkTimes.setVisibility(value==DarkPages.SCHEDULE?View.VISIBLE:View.GONE);

        ImageView icon=mChoiceIcons.get(key);

        if(icon!=null){
            String name=folderGridKey(key)?gridIcon(key):Feature.LOCK_SHORTCUTS.equals(key)?"ic_ps_lock_options":DarkPages.KEY_STYLE.equals(key)?"ic_ps_cr_dark":DarkPages.KEY_WHEN.equals(key)?"ic_ps_cr_schedule":SuiteApps.LOOK_KEY.equals(key)?"ic_ps_scan_look":SuiteApps.QUALITY_KEY.equals(key)?"ic_ps_scan_quality":value==1?"ic_ps_double_tap":"ic_ps_single_tap";

            Drawable d=drawable(name);if(d!=null){d=d.mutate();d.setTint(badgedChoice(key)?sectionInk(badgeIcon(key)):mAccent);icon.setImageDrawable(d);}
        }
    }

    private void showLabelSize(int value){
        int level=IconLabelScale.level(value);

        TextView meter=mChoiceLabels.get(LauncherFeatures.LABEL_LEVEL);

        if(meter!=null)meter.setText(I18n.cs("Level "+(level+1)+" · "+IconLabelScale.name(level)+(level==2?" (Default)":"")));

        if(mLabelPreview!=null)mLabelPreview.setTextSize(16*IconLabelScale.factor(level));

        for(int i=0;i<5;i++)if(mLabelStops[i]!=null){mLabelStops[i].setTextColor(i==level?mAccent:mTextSecondary);mLabelStops[i].setTypeface(null,i==level?Typeface.BOLD:Typeface.NORMAL);}
    }

    private void showStyle(int value){
        TextView meter=mChoiceLabels.get(SurfaceStyle.KEY);
        if(meter!=null)meter.setText(I18n.cs(STYLE_LABELS[value]));
        if(mStylePreview!=null)mStylePreview.show(value,true);
        for(int i=0;i<3;i++)if(mStyleStops[i]!=null){
            mStyleNames[i].setTextColor(i==value?mAccent:mText);
            mStyleNames[i].setTypeface((i==value?Typeface.create("sans-serif",Typeface.BOLD):I18n.medium()));
            mStyleDescriptions[i].setTextColor(mTextSecondary);
            mStyleStops[i].setEnabled(mStyleLoaded);mStyleStops[i].setAlpha(mStyleLoaded?1f:.42f);
        }
    }

    private void surfaceStyle(LinearLayout group){
        LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(18),dp(12),dp(18),dp(20));
        TextView meter=text("Loading…",18,mAccent,true);meter.setGravity(Gravity.CENTER);box.addView(meter,new LinearLayout.LayoutParams(-1,-2));
        mChoiceLabels.put(SurfaceStyle.KEY,meter);mChoiceItems.put(SurfaceStyle.KEY,SurfaceStyle.NAMES);mChoiceOffsets.put(SurfaceStyle.KEY,0);
        mStyleSlider=new LabelSizeSlider(this,mAccent,mDark?0xff686970:0xff9d9da5,3);mStyleSlider.setEnabled(false);
        mStyleSlider.setProgressTintList(ColorStateList.valueOf(mAccent));mStyleSlider.setThumbTintList(ColorStateList.valueOf(mAccent));
        mStyleSlider.setContentDescription(I18n.cs("Surface style, three options"));box.addView(mStyleSlider,new LinearLayout.LayoutParams(-1,dp(48)));
        LinearLayout stops=new LinearLayout(this);stops.setOrientation(0);stops.setGravity(Gravity.TOP);stops.setBaselineAligned(false);
        String[] captions={"No blur anywhere","Google's own look","Blurred and tinted"};
        for(int i=0;i<3;i++){
            final int stop=i;LinearLayout column=new LinearLayout(this);column.setOrientation(1);column.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);column.setPadding(dp(4),dp(4),dp(4),dp(8));
            TextView name=text(STYLE_LABELS[i],14,mText,false);name.setTypeface(I18n.medium());name.setSingleLine(true);name.setEllipsize(android.text.TextUtils.TruncateAt.END);name.setGravity(Gravity.CENTER);column.addView(name,new LinearLayout.LayoutParams(-1,-2));
            TextView description=text(captions[i],12,mTextSecondary,false);description.setMaxLines(2);description.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);LinearLayout.LayoutParams descSize=new LinearLayout.LayoutParams(-1,-2);descSize.topMargin=dp(3);column.addView(description,descSize);
            column.setContentDescription(I18n.cs(STYLE_LABELS[i]+", "+captions[i]));column.setEnabled(false);column.setAlpha(.42f);column.setOnClickListener(v->{if(mStyleLoaded&&mStyleSlider.isEnabled()){mStyleSlider.setProgress(stop);saveStyle(stop);}});
            mStyleStops[i]=column;mStyleNames[i]=name;mStyleDescriptions[i]=description;stops.addView(column,new LinearLayout.LayoutParams(0,-2,1));
        }
        box.addView(stops,new LinearLayout.LayoutParams(-1,-2));
        mStylePreview=new SurfacePreview(this,mSavedStyle,mDark,mText);
        mStylePreview.setContentDescription(I18n.cs("Preview of the chosen surface style on a folder over a wallpaper"));
        mStyleSuperDarkNote=text("With Super Dark-Mode, panels stay black.",15,mTextSecondary,false);mStyleSuperDarkNote.setLineSpacing(dp(3),1);mStyleSuperDarkNote.setVisibility(View.GONE);LinearLayout.LayoutParams noteSize=new LinearLayout.LayoutParams(-1,-2);noteSize.topMargin=dp(12);box.addView(mStyleSuperDarkNote,noteSize);
        mStyleSlider.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(android.widget.SeekBar slider){}
            public void onStopTrackingTouch(android.widget.SeekBar slider){}
            public void onProgressChanged(android.widget.SeekBar slider,int value,boolean user){showStyle(value);if(user&&!mUpdating)saveStyle(value);}
        });
        group.addView(box,new LinearLayout.LayoutParams(-1,-2));
    }

    private void surfaceStylePreview(LinearLayout page){
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,dp(330));
        params.topMargin=dp(12);
        params.bottomMargin=dp(16);
        page.addView(mStylePreview,params);
    }

    private void updateStyleControls(){
        if(mStyleSlider==null)return;
        mStyleSlider.setEnabled(mStyleLoaded);mStyleSlider.setAlpha(mStyleLoaded?1f:.42f);mStyleSlider.setContentDescription(I18n.cs("Surface style, three options"));
        if(mStyleSuperDarkNote!=null){boolean dark=(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;mStyleSuperDarkNote.setVisibility(dark&&mStyleSuperDark?View.VISIBLE:View.GONE);}
        if(mStylePreview!=null)mStylePreview.refresh();
        mStyleSlider.setProgress(mSavedStyle);showStyle(mSavedStyle);
    }

    private void saveStyle(final int value){
        if(!mStyleLoaded)return;

        mSavedStyle=value;showStyle(value);mSaves++;

        final boolean blurOff=value==SurfaceStyle.OFF||SuperDark.inEffect(this);

        final String cmd="settings put secure "+SurfaceStyle.KEY+" "+value+"; settings put global disable_window_blurs "+(blurOff?1:0)+"; am force-stop "+PhotosEditor.PACKAGE+" >/dev/null 2>&1; true";

        IO.execute(new Runnable(){public void run(){final boolean ok=Root.run(cmd)!=null;mMain.post(new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;if(ok){SurfaceStyle.refresh();RestartPill.changed(SurfaceStyle.KEY);if(mRestart!=null)mRestart.refresh();}if(!ok){showRootBanner(true);AppToast.makeText(SettingsActivity.this,I18n.cs("Could not save the surface style"),Toast.LENGTH_SHORT).show();load();}}});}});
    }

    private void widgetPanelOpacity(LinearLayout group,final String key,String about){
        LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(18),dp(12),dp(18),dp(16));
        final OpacitySlider slider=new OpacitySlider(this,mAccent,mDark?0x33ffffff:0x22000000);
        slider.show(widgetPanelOpacityNow(key),false);slider.setContentDescription(I18n.cs("Background opacity"));
        LinearLayout head=new LinearLayout(this);head.setGravity(Gravity.CENTER_VERTICAL);head.addView(text("Background",16,mText,false),new LinearLayout.LayoutParams(0,-2,1));final TextView value=text("",15,mAccent,true);value.setText(percent(widgetPanelOpacityNow(key)));head.addView(value);SliderLock.add(head,slider,key,mText,IO);box.addView(head,new LinearLayout.LayoutParams(-1,-2));
        box.addView(slider,new LinearLayout.LayoutParams(-1,dp(48)));
        LinearLayout ends=new LinearLayout(this);ends.setOrientation(0);
        TextView low=text("Invisible",13,mTextSecondary,false);ends.addView(low,new LinearLayout.LayoutParams(0,-2,1));
        TextView high=text("Solid",13,mTextSecondary,false);high.setGravity(Gravity.END);ends.addView(high,new LinearLayout.LayoutParams(0,-2,1));
        box.addView(ends,new LinearLayout.LayoutParams(-1,-2));
        TextView note=text(about,13,mTextSecondary,false);note.setGravity(Gravity.CENTER);note.setPadding(0,dp(12),0,0);box.addView(note,new LinearLayout.LayoutParams(-1,-2));

        final int[] want={-1};final boolean[] busy={false};final long[] wrote={0};
        slider.listen(new OpacitySlider.Listener(){public void changed(int percent){
            if(!PatronAccess.allowed(SettingsActivity.this,key))return;
            FeedPreview.live(key,percent);value.setText(percent(percent));
            synchronized(want){want[0]=percent;if(busy[0])return;busy[0]=true;}
            IO.execute(new Runnable(){public void run(){
                boolean ok=true;
                while(true){int v;synchronized(want){v=want[0];want[0]=-1;if(v<0){busy[0]=false;break;}}
                    wrote[0]=android.os.SystemClock.uptimeMillis();
                    if(!PatronAccess.allowed(SettingsActivity.this,key)){synchronized(want){want[0]=-1;busy[0]=false;}break;}
                    ok=Root.run("settings put secure "+key+" "+v)!=null;if(!ok){synchronized(want){want[0]=-1;busy[0]=false;}break;}}
                if(!ok)mMain.post(new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;showRootBanner(true);}});
            }});
        }});

        final android.database.ContentObserver watch=new android.database.ContentObserver(mMain){public void onChange(boolean self){
            if(slider.held()||android.os.SystemClock.uptimeMillis()-wrote[0]<600)return;
            synchronized(want){if(busy[0])return;}
            slider.show(widgetPanelOpacityNow(key),true);value.setText(percent(widgetPanelOpacityNow(key)));
        }};
        slider.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){try{getContentResolver().registerContentObserver(android.provider.Settings.Secure.getUriFor(key),false,watch);}catch(Throwable ignored){}slider.show(widgetPanelOpacityNow(key),false);value.setText(percent(widgetPanelOpacityNow(key)));}
            public void onViewDetachedFromWindow(View v){try{getContentResolver().unregisterContentObserver(watch);}catch(Throwable ignored){}}
        });
        FrameLayout control=new FrameLayout(this);
        control.setTag("paid.row:"+key);
        control.addView(box,new FrameLayout.LayoutParams(-1,-2));
        View cover=new View(this);
        cover.setTag("patron.cover");
        cover.setContentDescription(I18n.cs("Unlock this feature with a membership"));
        cover.setFocusable(true);
        cover.setOnClickListener(v->PatronUi.intercept(this,key));
        control.addView(cover,new FrameLayout.LayoutParams(-1,-1));
        PatronUi.apply(control);
        group.addView(control,new LinearLayout.LayoutParams(-1,-2));
    }
    private int widgetPanelOpacityNow(String key){try{return Math.max(1,Math.min(100,android.provider.Settings.Secure.getInt(getContentResolver(),key,100)));}catch(Throwable t){return 100;}}
    private void labelSize(LinearLayout group){
        LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setPadding(dp(18),dp(12),dp(18),dp(20));

        TextView meter=text("Loading…",18,mAccent,true);meter.setGravity(Gravity.CENTER);box.addView(meter,new LinearLayout.LayoutParams(-1,-2));

        mChoiceLabels.put(LauncherFeatures.LABEL_LEVEL,meter);

        mChoiceItems.put(LauncherFeatures.LABEL_LEVEL,new String[]{"Smallest","Small","Medium","Large","Largest"});

        mChoiceOffsets.put(LauncherFeatures.LABEL_LEVEL,0);

        mLabelSlider=new LabelSizeSlider(this,mAccent,mDark?0xff686970:0xff9d9da5);mLabelSlider.setEnabled(false);

        mLabelSlider.setProgressTintList(ColorStateList.valueOf(mAccent));mLabelSlider.setThumbTintList(ColorStateList.valueOf(mAccent));

        mLabelSlider.setContentDescription(I18n.cs("Icon label size, five levels"));

        box.addView(mLabelSlider,new LinearLayout.LayoutParams(-1,dp(48)));

        LinearLayout stops=new LinearLayout(this);stops.setOrientation(0);

        for(int i=0;i<5;i++){final int stop=i;TextView label=text((i+1)+"\n"+IconLabelScale.name(i),13,mTextSecondary,false);label.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);label.setPadding(dp(5),dp(4),dp(5),dp(8));label.setContentDescription(I18n.cs("Level "+(i+1)+", "+IconLabelScale.name(i)));label.setOnClickListener(new View.OnClickListener(){public void onClick(View v){if(mLabelSlider.isEnabled()){mLabelSlider.setProgress(stop);saveLabelSize(stop);}}});mLabelStops[i]=label;stops.addView(label,new LinearLayout.LayoutParams(0,dp(56),1));}

        box.addView(stops,new LinearLayout.LayoutParams(-1,-2));

        ImageView icon=new ImageView(this);Drawable image=drawable("ic_ps_label_size");if(image!=null){image=image.mutate();image.setTint(mAccent);icon.setImageDrawable(image);}

        LinearLayout.LayoutParams ip=new LinearLayout.LayoutParams(dp(48),dp(48));ip.gravity=Gravity.CENTER_HORIZONTAL;ip.topMargin=dp(16);box.addView(icon,ip);

        mLabelPreview=text("App name",16*.85f,mText,false);mLabelPreview.setGravity(Gravity.CENTER);mLabelPreview.setPadding(0,dp(8),0,dp(8));box.addView(mLabelPreview,new LinearLayout.LayoutParams(-1,-2));

        TextView note=text("Changes only the text under icons.\nIcon size and shape stay the same.",13,mTextSecondary,false);note.setGravity(Gravity.CENTER);box.addView(note,new LinearLayout.LayoutParams(-1,-2));

        mLabelSlider.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(android.widget.SeekBar s){}public void onStopTrackingTouch(android.widget.SeekBar s){}public void onProgressChanged(android.widget.SeekBar s,int value,boolean user){showLabelSize(value);if(user&&!mUpdating)saveLabelSize(value);}});

        group.addView(box,new LinearLayout.LayoutParams(-1,-2));
    }

    private void saveLabelSize(final int value){
        showLabelSize(value);mSaves++;

        IO.execute(new Runnable(){public void run(){final boolean ok=Root.run("settings put secure "+LauncherFeatures.LABEL_LEVEL+" "+IconLabelScale.level(value))!=null;mMain.post(new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;if(ok){RestartPill.changed(LauncherFeatures.LABEL_LEVEL);if(mRestart!=null)mRestart.refresh();}if(!ok){showRootBanner(true);AppToast.makeText(SettingsActivity.this,I18n.cs("Could not save text size"),Toast.LENGTH_SHORT).show();load();}}});}});
    }

    private LinearLayout mNavBody,mNavHome;
    private final Map<String,TextView> mNavLabels=new LinkedHashMap<String,TextView>();
    private final Map<String,String> mNavSaved=new LinkedHashMap<String,String>();
    private String navValue(String key,String fallback){String saved=mNavSaved.get(key);if(saved!=null)return saved;try{String value=android.provider.Settings.Secure.getString(getContentResolver(),key);return value==null?fallback:value;}catch(Throwable ignored){return fallback;}}
    private void buildNavigationButtons(LinearLayout page){
        LinearLayout toggle=group(page);row(toggle,NavButtons.KEY,"ic_ps_navigation",mAccent,"Navigation buttons","Buttons beside the gesture bar");finishGroup(toggle);
        section(page,"How it works");explanation(page,"Choose Back, Home or Recent for each side. Hold Home for Circle to Search or Gemini.");
        mNavBody=new LinearLayout(this);mNavBody.setOrientation(1);page.addView(mNavBody,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout sides=group(mNavBody);
        String[] labels={"Home","Back","Recent","Hide"},values={"home","back","recent","hide"};
        navChoice(sides,NavButtons.LEFT,"Left button",labels,values,"back");
        navChoice(sides,NavButtons.RIGHT,"Right button",labels,values,"recent");finishGroup(sides);
        mNavHome=group(mNavBody);navChoice(mNavHome,NavButtons.HOLD_HOME,"Hold Home for",new String[]{"Circle to Search","Gemini","Nothing"},new String[]{"circle","gemini","none"},"circle");finishGroup(mNavHome);
        LinearLayout look=group(mNavBody);
        navChoice(look,NavButtons.GAP,"Distance from the gesture bar",new String[]{"Near","Normal","Far"},new String[]{"near","normal","far"},"normal");
        navChoice(look,NavButtons.LINE,"Gesture bar",new String[]{"Shown","Hidden"},new String[]{"show","hide"},"show");finishGroup(look);
        explanation(mNavBody,"Swipe gestures still work, also with the gesture bar hidden.");
        featurePreview(page,feature(NavButtons.KEY));
        updateNavigationButtons();
    }
    private void scenes(LinearLayout page,String id){
        try{
            PixelScene scene=PixelScene.create(this,id,key->setNow(key));if(scene==null)return;
            LinearLayout.LayoutParams at=new LinearLayout.LayoutParams(-1,-2);at.topMargin=dp(4);at.bottomMargin=dp(14);page.addView(scene,at);
        }catch(Throwable t){Health.problem("PixelScene","Create",String.valueOf(t));}
    }
    private final Map<String,Boolean> mSetNow=new java.util.HashMap<String,Boolean>();private long mSetAt;
    private boolean setNow(String key){
        if(key.equals(DeskSets.KEY))return setNow(PixelDesk.KEY);
        Boolean v=sSwitchValues.get(key);if(v!=null)return v;
        long now=android.os.SystemClock.uptimeMillis();if(now-mSetAt>500){mSetAt=now;mSetNow.clear();}
        v=mSetNow.get(key);if(v==null){String is=android.provider.Settings.Secure.getString(getContentResolver(),key);PixelKit.Option o=PixelKit.get(key);if(is==null&&o!=null)is=o.fallback;v=is!=null&&!is.isEmpty()&&!"0".equals(is)&&!"null".equals(is);mSetNow.put(key,v);}
        return v;
    }

    private void carStudio(LinearLayout page,int scene){
        try{CarStudio studio=new CarStudio(this,scene,key->setNow(key)||(AutoLook.KEY.equals(key)||AutoAny.KEY.equals(key))&&!PatronAccess.unlocked(),carPage(),mText,mTextSecondary,mAccent,mBg,mCard,mDark);LinearLayout.LayoutParams at=new LinearLayout.LayoutParams(-1,-2);at.bottomMargin=dp(10);page.addView(studio,at);}
        catch(Throwable t){Health.problem("CarStudio","Create",String.valueOf(t));}
    }

    private Runnable mCarShow;private LinearLayout mCarMissing;
    private void carMissing(LinearLayout page){
        mCarMissing=group(page);navigation(mCarMissing,"Approve it in LSPosed","It asks in a notification. Tap here if you don't see it.","ic_ps_x_auto_setup",new Runnable(){public void run(){if(AutoSetup.sApp)PixelScope.ask(SettingsActivity.this);else AutoApp.page(SettingsActivity.this);}});finishGroup(mCarMissing);mCarMissing.setVisibility(View.GONE);
    }

    private void carOptions(LinearLayout page,String id){
        java.util.HashSet<String> missing=new java.util.HashSet<String>(HealthPage.missing(this));
        section(page,"Look");LinearLayout look=group(page);place(look,AutoLook.KEY,missing);
        LinearLayout in=pocket(look,AutoLook.KEY,"Turn on The NEW Android Auto first.");place(in,AutoCard.KEY,missing);
        navigation(in,"Car widgets","Pick up to 6 widgets for your car's screen","ic_ps_x_auto_widgets",new Runnable(){public void run(){if(PatronAccess.unlocked()){AutoLook.widgets(SettingsActivity.this);return;}if(mPageScroll!=null)mPageScroll.smoothScrollTo(0,0);CarStudio.widgets();}});finishGroup(look);
        section(page,"Apps in your car");LinearLayout apps=group(page);place(apps,AutoAny.KEY,missing);
        in=pocket(apps,AutoAny.KEY,"Turn on Any app in your car first");for(String key:new String[]{AutoAny.MINE,AutoWide.KEY,AutoPairs.KEY,AutoBackKey.KEY,AutoStay.KEY,AutoAny.PHONE})place(in,key,missing);
        for(String key:new String[]{AutoPins.KEY,AutoAny.HIDE})place(apps,key,missing);
        navigation(apps,"Car keyboard","A keyboard made for your car, with your Gboard languages and colors","ic_ps_keyboard",new Runnable(){public void run(){openPage(CarStudio.BOARD_PAGE);}});finishGroup(apps);
        section(page,"More");LinearLayout more=group(page);place(more,AutoDrive.KEY,missing);place(more,AutoHotspot.KEY,missing);place(more,TubeShorts.KEY,missing);
        for(PixelKit.Option o:PixelKit.options().values())if(o.page.equals(id)&&o.under==null&&!o.always&&!mPlaced.contains(o.key))place(more,o.key,missing);
        navigation(more,"Android Auto settings","Your cars, wireless and what shows on the screen","ic_ps_x_auto_settings",new Runnable(){public void run(){AutoApp.settings(SettingsActivity.this);}});
        finishGroup(more);pockets(false);
        String lost=null;for(PixelKit.Option o:PixelKit.options().values())if(o.page.equals(id)&&!o.always&&findSearchAnchor(page,o.key)==null&&!mSwitches.containsKey(o.key))lost=o.title;
        Switch red=mSwitches.get(AutoDrive.KEY);if(red!=null&&red.getTrackDrawable() instanceof OemSwitchTrack)Health.solved("CarStudio","Red switch");else Health.problem("CarStudio","Red switch","Video while driving doesn't show its warning color");
        if(lost==null)Health.solved("CarStudio","Page");else Health.problem("CarStudio","Page","An option isn't on the page: "+lost);
    }
    private void place(LinearLayout group,String key,java.util.Set<String> missing){PixelKit.Option o=PixelKit.get(key);if(o==null)return;mPlaced.add(key);kitRow(group,o,missing);kitUnder(group,key,missing);}

    private final java.util.ArrayList<Pocket> mPockets=new java.util.ArrayList<Pocket>();
    private LinearLayout pocket(LinearLayout group,final String key,final String first){
        View above=group.getChildAt(group.getChildCount()-1);LinearLayout in=moreOptions(group);Pocket p=(Pocket)in.getParent();
        p.needs(key,above,new Runnable(){public void run(){CarStudio.Page now=carPage();if(now.allowed(key))now.say(first);else now.locked();}});mPockets.add(p);return in;
    }
    private void pockets(boolean move){
        for(Pocket p:mPockets){boolean on=setNow(p.key)||PatronAccess.protectedKey(p.key)&&!PatronAccess.allowed(this,p.key);p.rest(!on,move);if(p.resting()==on)Health.problem("CarStudio","Pockets","Options don't follow the one they need");else Health.solved("CarStudio","Pockets");}
    }
    private AutoChecks mCarChecks;private boolean mRiskAgreed;
    private void carNotice(LinearLayout page){
        section(page,"Turned on for you");mCarChecks=new AutoChecks(this,mText,mTextSecondary,mAccent);LinearLayout.LayoutParams at=new LinearLayout.LayoutParams(-1,-2);at.bottomMargin=dp(12);page.addView(mCarChecks,at);
        mCarShow=new Runnable(){public void run(){carState();}};AutoSetup.watch(this,mCarShow);
    }
    private void carState(){
        if(isFinishing()||isDestroyed()||mCarMissing==null)return;boolean lack=!AutoSetup.sApp||AutoSetup.sWaits;
        if(lack){View row=mCarMissing.getChildAt(0);LinearLayout words=(LinearLayout)((LinearLayout)row).getChildAt(1);((TextView)words.getChildAt(0)).setText(I18n.cs(AutoSetup.sApp?"Approve it in LSPosed":"Android Auto isn't on this phone"));((TextView)words.getChildAt(1)).setText(I18n.cs(AutoSetup.sApp?"It asks in a notification. Tap here if you don't see it.":"Tap to get it from the Play Store."));}
        if(lack!=(mCarMissing.getVisibility()==View.VISIBLE)){if(AppMotion.enabled(this)&&mCarMissing.getParent() instanceof ViewGroup){android.transition.AutoTransition t=new android.transition.AutoTransition();t.setDuration(320);t.setOrdering(android.transition.TransitionSet.ORDERING_TOGETHER);t.setInterpolator(new android.view.animation.PathInterpolator(.2f,0,0,1));android.transition.TransitionManager.beginDelayedTransition((ViewGroup)mCarMissing.getParent(),t);}mCarMissing.setVisibility(lack?View.VISIBLE:View.GONE);}
        if(mCarChecks==null)return;boolean right=true;for(int i=0;i<AutoSetup.STATE.length;i++){mCarChecks.show(i,AutoSetup.STATE[i]);right&=mCarChecks.shown(i)==AutoSetup.STATE[i];}
        if(right)Health.solved("CarStudio","Checks");else Health.problem("CarStudio","Checks","The list doesn't show what's turned on");
    }
    private CarStudio.Page carPage(){return new CarStudio.Page(){
        public void ask(String title,String text,java.util.function.Consumer<String> done){
            final android.widget.EditText box=new android.widget.EditText(SettingsActivity.this);box.setSingleLine(true);box.setText(text);box.setHint(I18n.cs("Automatic"));box.setSelectAllOnFocus(true);box.setTextColor(mText);box.setHintTextColor(mTextSecondary);box.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);box.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
            android.widget.FrameLayout room=new android.widget.FrameLayout(SettingsActivity.this);room.setPadding(dp(24),dp(10),dp(24),0);room.addView(box);
            final AlertDialog dialog=new AlertDialog.Builder(SettingsActivity.this).setTitle(I18n.cs(title)).setView(room).setPositiveButton(I18n.cs("Save"),(x,y)->done.accept(box.getText().toString())).setNegativeButton(I18n.cs("Cancel"),null).create();
            box.setOnEditorActionListener((v,action,e)->{done.accept(box.getText().toString());dialog.dismiss();return true;});showSettingsDialog(dialog);box.requestFocus();if(dialog.getWindow()!=null)dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        }
        public void choose(String key){PixelKit.Option o=PixelKit.get(key);MiscAppPicker.showFor(SettingsActivity.this,IO,mText,mTextSecondary,mAccent,key,o.title,o.saved,new MiscAppPicker.Presenter(){public void show(AlertDialog dialog){showSettingsDialog(dialog);}});}
        public void open(String page){openPage(page);}
        public boolean allowed(String key){return !PatronAccess.protectedKey(key)||PatronAccess.allowed(SettingsActivity.this,key);}
        public void locked(){PatronPaper.open(SettingsActivity.this,0,null);}
        public void run(Runnable job){IO.execute(job);}
        public void searching(boolean on){final AppSearch s=mSearch;if(s==null)return;s.animate().cancel();if(on)s.animate().alpha(0f).translationY(dp(24)).setDuration(160).setInterpolator(new android.view.animation.AccelerateInterpolator()).withEndAction(new Runnable(){public void run(){s.setVisibility(View.INVISIBLE);}}).start();else{s.setVisibility(View.VISIBLE);s.animate().alpha(1f).translationY(0).setDuration(380).setInterpolator(new android.view.animation.PathInterpolator(.2f,0f,0f,1f)).withEndAction(null).start();}}
        public void say(String text){AppToast.makeText(SettingsActivity.this,I18n.cs(text),1).show();}
    };}
    private void kit(LinearLayout page,String id){
        java.util.HashSet<String> missing=new java.util.HashSet<String>();
        missing.addAll(HealthPage.missing(this));
        String section=null;LinearLayout group=null;
        for(final PixelKit.Option o:PixelKit.options().values()){
            if(!o.page.equals(id)||o.under!=null||o.always||mPlaced.contains(o.key))continue;
            if(!o.section.equals(section)){if(group!=null)finishGroup(group);section=o.section;section(page,section);group=group(page);}
            if(o.key.equals(PixelShade.PICTURE))pictureRow(group);else kitRow(group,o,missing);
            kitUnder(group,o.key,missing);
        }
        if(group!=null)finishGroup(group);
    }
    private void kitRow(LinearLayout group,final PixelKit.Option o,java.util.Set<String> missing){
        boolean off=missing!=null&&missing.contains(PixelKit.health(o));String summary=off?"Not available on this Android version.":o.summary;
        if(o.kind==PixelKit.SLIDE)kitSlide(group,o);
        else if(o.kind==PixelKit.CHOICE){navChoice(group,o.key,o.title,o.labels,o.values,o.fallback);if(o.note!=null){LinearLayout words=(LinearLayout)((LinearLayout)group.getChildAt(group.getChildCount()-1)).getChildAt(1);TextView note=text(o.note,13,mTextSecondary,false);note.setPadding(0,dp(6),0,0);note.setLineSpacing(dp(2),1);words.addView(note);}}
        else if(AutoPins.KEY.equals(o.key)||AutoPairs.KEY.equals(o.key)||AutoCard.KEY.equals(o.key))navigation(group,o.title,summary,o.icon,new Runnable(){public void run(){openPage(AutoPins.KEY.equals(o.key)?CarStudio.PINS:AutoPairs.KEY.equals(o.key)?CarStudio.PAIRS:CarStudio.CARDS);}});
        else if(o.kind==PixelKit.APPS)navigation(group,o.title,summary,o.icon,new Runnable(){public void run(){PixelScene.live(o.key);MiscAppPicker.showFor(SettingsActivity.this,IO,mText,mTextSecondary,mAccent,o.key,o.title,o.saved,new MiscAppPicker.Presenter(){public void show(AlertDialog dialog){showSettingsDialog(dialog);}});}});
        else row(group,o.key,o.icon,mAccent,o.title,summary);
        View made=group.getChildAt(group.getChildCount()-1);if(!(made.getTag() instanceof String)||!((String)made.getTag()).startsWith("paid.row:"))made.setTag("search.anchor:"+o.key);
    }
    private void kitUnder(LinearLayout group,String key,java.util.Set<String> missing){
        LinearLayout drop=null;
        for(PixelKit.Option o:PixelKit.options().values()){
            if(!key.equals(o.under))continue;
            if(drop==null)drop=key.equals(PixelShade.PICTURE)?pictureChoices(group):moreOptions(group);
            kitRow(drop,o,missing);
            kitUnder(drop,o.key,missing);
        }
    }

    private void kitSlide(LinearLayout group,final PixelKit.Option o){
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(18),dp(16),dp(18),dp(16));
        LinearLayout head=new LinearLayout(this);head.setGravity(Gravity.CENTER_VERTICAL);ImageView icon=new ImageView(this);Drawable d=drawable(o.icon);if(d!=null){d=d.mutate();d.setTint(sectionInk(o.icon));icon.setImageDrawable(d);}icon.setPadding(dp(9),dp(9),dp(9),dp(9));icon.setScaleType(ImageView.ScaleType.FIT_CENTER);GradientDrawable badge=new GradientDrawable();badge.setShape(GradientDrawable.OVAL);badge.setColor(sectionColor(o.icon));icon.setBackground(badge);head.addView(icon,new LinearLayout.LayoutParams(dp(44),dp(44)));
        TextView name=text(o.title,18,mText,false);LinearLayout.LayoutParams at=new LinearLayout.LayoutParams(0,-2,1);at.setMarginStart(dp(16));head.addView(name,at);final TextView value=text("",15,mAccent,true);head.addView(value);box.addView(head,new LinearLayout.LayoutParams(-1,-2));
        final OpacitySlider slider=new OpacitySlider(this,mAccent,mDark?0x33ffffff:0x22000000);slider.plain=true;final int first=Integer.parseInt(o.fallback);slider.mark(o.shown(first));slider.setContentDescription(I18n.cs(o.title));int now=o.shown(slideNow(o.key,first));slider.show(now,false);value.setText(percent(now));SliderLock.add(head,slider,o.key,mText,IO);LinearLayout.LayoutParams sl=new LinearLayout.LayoutParams(-1,dp(44));sl.setMarginStart(dp(36));box.addView(slider,sl);
        LinearLayout ends=new LinearLayout(this);TextView low=text(o.labels[0],13,mTextSecondary,false);ends.addView(low,new LinearLayout.LayoutParams(0,-2,1));TextView high=text(o.labels[1],13,mTextSecondary,false);high.setGravity(Gravity.END);ends.addView(high,new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams en=new LinearLayout.LayoutParams(-1,-2);en.setMarginStart(dp(60));en.setMarginEnd(dp(24));box.addView(ends,en);
        final int[] want={-1};final boolean[] busy={false};final long[] wrote={0};final boolean place=java.util.Arrays.asList(DeskArea.KEYS).contains(o.key);
        slider.listen(new OpacitySlider.Listener(){public void changed(int at){
            final int now=o.shown(at);value.setText(percent(at));if(place)DeskShow.show(SettingsActivity.this,mAccent,o.key,now);PixelScene.live(o.key);
            synchronized(want){want[0]=now;if(busy[0])return;busy[0]=true;}
            IO.execute(new Runnable(){public void run(){
                boolean ok=true;while(true){int v;synchronized(want){v=want[0];want[0]=-1;if(v<0){busy[0]=false;break;}}wrote[0]=android.os.SystemClock.uptimeMillis();ok=Root.run(PixelKit.command(o.key,String.valueOf(v)))!=null;if(!ok){synchronized(want){want[0]=-1;busy[0]=false;}break;}}
                if(!ok)mMain.post(new Runnable(){public void run(){if(!isFinishing()&&!isDestroyed())showRootBanner(true);}});
            }});
        }});
        slider.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){public void onViewAttachedToWindow(View v){if(android.os.SystemClock.uptimeMillis()-wrote[0]>600&&!slider.held()){int is=o.shown(slideNow(o.key,first));slider.show(is,false);value.setText(percent(is));}}public void onViewDetachedFromWindow(View v){}});
        group.addView(box,new LinearLayout.LayoutParams(-1,-2));
    }
    private static String percent(int v){return String.format(java.util.Locale.getDefault(),"%d%%",v);}
    private int slideNow(String key,int first){try{return Math.max(1,Math.min(100,android.provider.Settings.Secure.getInt(getContentResolver(),key,first)));}catch(Throwable t){return first;}}
    private final java.util.HashSet<String> mPlaced=new java.util.HashSet<String>();
    private void kitOnly(LinearLayout group,String name){PixelKit.Option o=PixelKit.get(PixelKit.PREFIX+name);mPlaced.add(o.key);kitRow(group,o,null);kitUnder(group,o.key,null);}

    private Switch mPicOn,mPicWall;private ImageView mPicReset;private int mPicNow;
    private static Switch switchOf(View row){LinearLayout l=(LinearLayout)row;return (Switch)l.getChildAt(l.getChildCount()-1);}
    private int pictureNow(){try{return android.provider.Settings.Secure.getInt(getContentResolver(),PixelShade.PICTURE,0);}catch(Throwable t){return 0;}}
    private void pictureRow(LinearLayout group){
        mPicNow=pictureNow();
        appSwitch(group,"ic_ps_x_qs_picture","Picture at the top","A picture behind the clock and buttons that fades into the panel.",mPicNow!=0,true,false,new SuiteApps.Toggle(){public void set(boolean on){
            int last=getSharedPreferences("pixelsuite_ui",MODE_PRIVATE).getInt("qs_picture_last",1);if(last==2&&!HeaderPicture.file(SettingsActivity.this).exists())last=1;setPicture(on?last:0);
        }});
        View row=group.getChildAt(group.getChildCount()-1);row.setTag("search.anchor:"+PixelShade.PICTURE);mPicOn=switchOf(row);
    }
    private LinearLayout pictureChoices(LinearLayout group){
        LinearLayout drop=moreOptions(group);
        appSwitch(drop,"ic_ps_x_qs_wall","Your wallpaper","The same picture as your home screen.",mPicNow==1,true,false,new SuiteApps.Toggle(){public void set(boolean on){setPicture(on?1:HeaderPicture.file(SettingsActivity.this).exists()?2:0);}});mPicWall=switchOf(drop.getChildAt(0));
        navigation(drop,"Choose a picture","For the top of Quick settings","ic_ps_x_qs_pick",new Runnable(){public void run(){HeaderPicture.pick(SettingsActivity.this);}});
        LinearLayout pick=(LinearLayout)drop.getChildAt(1);
        mPicReset=new ImageView(this);Drawable cross=drawable("ic_ps_x_reset");if(cross!=null){cross=cross.mutate();cross.setTint(mAccent);mPicReset.setImageDrawable(cross);}
        mPicReset.setPadding(dp(9),dp(9),dp(9),dp(9));GradientDrawable round=new GradientDrawable();round.setShape(GradientDrawable.OVAL);round.setColor(mAccent&0xffffff|0x24000000);mPicReset.setBackground(round);mPicReset.setContentDescription(I18n.cs("Remove your picture"));
        mPicReset.setOnClickListener(new View.OnClickListener(){public void onClick(View v){v.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
            HeaderPicture.file(SettingsActivity.this).delete();getSharedPreferences("pixelsuite_ui",MODE_PRIVATE).edit().putInt("qs_picture_last",1).apply();if(mPicNow==2)setPicture(1);pictureReset(true);
        }});
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(38),dp(38));lp.setMarginStart(dp(10));pick.addView(mPicReset,pick.getChildCount()-1,lp);pictureReset(false);
        return drop;
    }
    private void setPicture(final int to){
        final int was=mPicNow;mPicNow=to;if(to!=0)getSharedPreferences("pixelsuite_ui",MODE_PRIVATE).edit().putInt("qs_picture_last",to).apply();pictureShown();
        mSaves++;IO.execute(new Runnable(){public void run(){final boolean ok=Root.run("settings put secure "+PixelShade.PICTURE+" "+to)!=null;mMain.post(new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;
            if(ok){mNavSaved.put(PixelShade.PICTURE,String.valueOf(to));PixelScene.live(PixelShade.PICTURE);}else{mPicNow=was;pictureShown();showRootBanner(true);AppToast.makeText(SettingsActivity.this,I18n.cs("Couldn't save: root access needed"),Toast.LENGTH_SHORT).show();}
        }});}});
    }
    private void pictureShown(){if(mPicOn!=null)mPicOn.setChecked(mPicNow!=0);if(mPicWall!=null)mPicWall.setChecked(mPicNow==1);}
    private void pictureReset(boolean animate){
        final ImageView v=mPicReset;if(v==null)return;final boolean show=HeaderPicture.file(this).exists();v.animate().cancel();v.setEnabled(show);
        if(!animate||!AppMotion.enabled(this)){v.setVisibility(show?View.VISIBLE:View.GONE);v.setAlpha(1f);v.setScaleX(1f);v.setScaleY(1f);v.setRotation(0);return;}
        if(show&&v.getVisibility()==View.VISIBLE)return;
        if(show){v.setVisibility(View.VISIBLE);v.setAlpha(0f);v.setScaleX(.2f);v.setScaleY(.2f);v.setRotation(-90);v.animate().alpha(1f).scaleX(1f).scaleY(1f).rotation(0).setDuration(460).setInterpolator(new android.view.animation.OvershootInterpolator(1.8f)).withEndAction(null).start();}
        else v.animate().alpha(0f).scaleX(.2f).scaleY(.2f).rotation(90).setDuration(260).setInterpolator(new android.view.animation.PathInterpolator(.4f,0f,1f,1f)).withEndAction(new Runnable(){public void run(){v.setVisibility(View.GONE);}}).start();
    }
    static String[] marked(String key,String[] labels,String[] values,String fallback){
        String[] out=labels.clone();PixelKit.Option o=PixelKit.owns(key)?PixelKit.get(key):null;int at=-1;
        for(int i=0;i<out.length;i++){int cut=out[i].toLowerCase(java.util.Locale.ROOT).indexOf(" (stock)");if(cut>0){out[i]=out[i].substring(0,cut);if(at<0)at=i;}}
        if(at<0)at=java.util.Arrays.asList(values).indexOf(o!=null&&o.stock!=null?o.stock:fallback);
        if(at>=0)out[at]=PixelKit.usual(out[at]);return out;
    }

    private void navChoice(LinearLayout group,final String key,final String title,final String[] plain,final String[] values,final String fallback){
        final String[] labels=marked(key,plain,values,fallback);final PixelKit.Option option=PixelKit.owns(key)?PixelKit.get(key):null;final boolean color=option!=null&&option.color;
        String current=navValue(key,fallback);int selected=java.util.Arrays.asList(values).indexOf(current);if(selected<0)selected=java.util.Arrays.asList(values).indexOf(fallback);
        navigation(group,title,color&&current.startsWith("#")?current:labels[Math.max(0,selected)],SystemToasts.KEY.equals(key)?"ic_ps_toast":NavButtons.LEFT.equals(key)?"ic_ps_nav_left":NavButtons.RIGHT.equals(key)?"ic_ps_nav_right":NavButtons.GAP.equals(key)?"ic_ps_nav_gap":NavButtons.LINE.equals(key)?"ic_ps_nav_line":AodPlus.KEY_SECONDS.equals(key)?"ic_ps_aod_timer":Feature.FLASHLIGHT.equals(key)?"ic_ps_power_double":VolumeCamera.KEY_ACTION.equals(key)?"ic_ps_volume_double":PowerHold.KEY.equals(key)?"ic_ps_power_hold":PowerHold.KEY_LOCKED.equals(key)?"ic_ps_lock_options":PixelKit.owns(key)?PixelKit.icon(key):"ic_ps_nav_hold",()->{
            PixelScene.live(key);String now=navValue(key,fallback);
            if(color){
                final AlertDialog[] sheet=new AlertDialog[1];
                sheet[0]=new AlertDialog.Builder(this).setTitle(I18n.cs(title)).setView(new ColorSheet(this,now,I18n.all(labels),values,option.colors,mText,mTextSecondary,mAccent,new ColorSheet.Done(){public void picked(String value){sheet[0].dismiss();int i=java.util.Arrays.asList(values).indexOf(value);navSave(key,value,i<0?value:labels[i]);}})).create();
                showSettingsDialog(sheet[0]);return;
            }
            int choice=java.util.Arrays.asList(values).indexOf(now);if(choice<0)choice=java.util.Arrays.asList(values).indexOf(fallback);
            showSettingsDialog(new AlertDialog.Builder(this).setTitle(I18n.cs(title)).setSingleChoiceItems(I18n.all(labels),Math.max(0,choice),(dialog,which)->{dialog.dismiss();navSave(key,values[which],labels[which]);}).create());
        });TextView label=navigationSummary(group);mNavLabels.put(key,label);if(color)colorDot(label,current);
    }

    private void freshChoices(){
        for(Map.Entry<String,TextView> e:mNavLabels.entrySet()){PixelKit.Option o=PixelKit.owns(e.getKey())?PixelKit.get(e.getKey()):null;if(o==null||o.values==null||o.color)continue;String is=android.provider.Settings.Secure.getString(getContentResolver(),o.key);if(is==null)is=o.fallback;final String was=mNavSaved.get(o.key);if(is.equals(was)||was==null&&I18n.cs(o.label(is)).toString().contentEquals(e.getValue().getText()))continue;
            mNavSaved.put(o.key,is);final TextView shown=e.getValue();final CharSequence now=I18n.cs(o.label(is));if(!AppMotion.enabled(this)||!shown.isLaidOut()){shown.setText(now);continue;}shown.animate().cancel();shown.animate().alpha(0f).setStartDelay(260).setDuration(110).withEndAction(new Runnable(){public void run(){shown.setText(now);shown.animate().alpha(1f).setStartDelay(0).setDuration(260).withEndAction(null).start();}}).start();}
    }
    private void navSave(final String key,final String value,final String label){
        if(PatronUi.intercept(this,key))return;
        mSaves++;IO.execute(()->{final boolean ok=Root.run(navCommand(key,value))!=null;mMain.post(()->{if(isFinishing()||isDestroyed())return;if(ok){mNavSaved.put(key,value);PixelScene.live(key);TextView shown=mNavLabels.get(key);if(shown==null)return;shown.setText(I18n.cs(label));PixelKit.Option o=PixelKit.owns(key)?PixelKit.get(key):null;if(o!=null&&o.color)colorDot(shown,value);updateNavigationButtons();}else{showRootBanner(true);AppToast.makeText(this,I18n.cs("Couldn't save: root access needed"),Toast.LENGTH_SHORT).show();}});});
    }
    private void colorDot(TextView label,String value){
        int c=0;try{c=value.startsWith("#")?ColorNames.parse(value):ColorNames.color(Integer.parseInt(value));PixelKit.Option o=null;for(Map.Entry<String,TextView> e:mNavLabels.entrySet())if(e.getValue()==label)o=PixelKit.get(e.getKey());if(o!=null&&!value.startsWith("#")){int i=java.util.Arrays.asList(o.values).indexOf(value);c=i<0?0:o.colors[i];}}catch(Throwable ignored){}
        GradientDrawable d=null;if(c!=0){d=new GradientDrawable();d.setShape(GradientDrawable.OVAL);d.setColor(c);d.setStroke(dp(1),0x33808080);d.setSize(dp(14),dp(14));d.setBounds(0,0,dp(14),dp(14));}
        label.setCompoundDrawablePadding(dp(8));label.setCompoundDrawablesRelative(d,null,null,null);
    }

    private static String navCommand(String key,String value){
        String put="settings put secure "+key+" "+(value.startsWith("#")?"'"+value+"'":value);

        if(Feature.FLASHLIGHT.equals(key))return put+"; settings put secure "+Flashlight.KEY_TARGET+" "+("3".equals(value)?1:0)+"; settings put secure "+Flashlight.KEY_ENABLED+" "+("2".equals(value)?0:1)+"; settings put secure camera_double_tap_power_gesture_disabled "+("2".equals(value)?1:0);
        if(VolumeCamera.KEY_ACTION.equals(key))return put+"; settings put secure "+Feature.VOLDOWN_CAMERA+" "+("off".equals(value)?0:1);
        return put;
    }
    private void updateNavigationButtons(){
        if(mNavBody==null)return;Switch toggle=mSwitches.get(NavButtons.KEY);boolean on=toggle!=null&&toggle.isChecked();mNavBody.setVisibility(on?View.VISIBLE:View.GONE);
        mNavHome.setVisibility(View.VISIBLE);
    }

    private LinearLayout mDarkTimes;private TextView mDarkFrom,mDarkTo;
    private TextView mCameraShortcut;private static boolean sCameraChecked;
    private int cameraShortcut(){return PixelCamera.normalizeShutterDenominator(secureNow(PixelCamera.PRESET_DENOMINATOR_KEY,PixelCamera.DEFAULT_SHUTTER_DENOMINATOR));}

    private void pickCameraShortcut(){
        final int[] picks={50,60,100,120};
        final String[] labels={"1/50","1/60","1/100","1/120","Custom"};
        int now=cameraShortcut(),selected=4;
        for(int i=0;i<picks.length;i++)if(picks[i]==now)selected=i;
        showSettingsDialog(new AlertDialog.Builder(this).setTitle(I18n.cs("Shortcut speed")).setSingleChoiceItems(I18n.all(labels),selected,(dialog,which)->{
            dialog.dismiss();
            if(which>=picks.length){editCameraShortcut();return;}
            saveCameraShortcut(picks[which],null);
        }).create());
    }
    private void saveCameraShortcut(final int denominator,final AlertDialog dialog){
        mSaves++;
        IO.execute(new Runnable(){public void run(){
            final boolean ok=Root.run("settings put secure "+PixelCamera.PRESET_DENOMINATOR_KEY+" "+denominator+" && am force-stop "+PixelCamera.PACKAGE)!=null;
            mMain.post(new Runnable(){public void run(){
                if(isFinishing()||isDestroyed())return;
                if(ok){if(mCameraShortcut!=null)mCameraShortcut.setText("1/"+denominator);if(dialog!=null)dialog.dismiss();}
                else{showRootBanner(true);AppToast.makeText(SettingsActivity.this,I18n.cs("Couldn't save: root access needed"),Toast.LENGTH_SHORT).show();}
            }});
        }});
    }

    private void editCameraShortcut(){
        final android.widget.EditText input=new android.widget.EditText(this);
        input.setSingleLine(true);input.setSelectAllOnFocus(true);input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP,18);input.setTextColor(mText);input.setTextDirection(View.TEXT_DIRECTION_LTR);
        input.setText(String.valueOf(cameraShortcut()));input.setSelection(input.length());
        LinearLayout field=new LinearLayout(this);field.setOrientation(LinearLayout.VERTICAL);field.setPadding(dp(24),dp(8),dp(24),0);
        field.addView(input,new LinearLayout.LayoutParams(-1,-2));
        final AlertDialog dialog=new AlertDialog.Builder(this).setTitle(I18n.cs("Shutter speed shortcut"))
                .setMessage(I18n.cs("Enter the number after 1/ (1 to 100000). 60 gives 1/60 of a second."))
                .setView(field).setNegativeButton(I18n.cs("Cancel"),null).setPositiveButton(I18n.cs("Save"),null).create();
        showSettingsDialog(dialog);
        final android.widget.Button save=dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        if(save==null)return;
        save.setOnClickListener(new View.OnClickListener(){public void onClick(View view){
            int typed=0;
            try{typed=Integer.parseInt(input.getText().toString().trim());}catch(NumberFormatException invalid){}
            if(typed<1||typed>PixelCamera.MAX_SHUTTER_DENOMINATOR){AppToast.makeText(SettingsActivity.this,I18n.cs("Enter a number from 1 to 100000"),Toast.LENGTH_SHORT).show();return;}
            saveCameraShortcut(typed,dialog);
        }});
    }
    private int darkSetting(String key,int fallback){try{return android.provider.Settings.Secure.getInt(getContentResolver(),key,fallback);}catch(Throwable t){return fallback;}}
    private void updateDarkTimes(){
        if(mDarkFrom!=null)mDarkFrom.setText(I18n.cs(DarkPages.time(this,darkSetting(DarkPages.KEY_FROM,DarkPages.DEFAULT_FROM))));
        if(mDarkTo!=null)mDarkTo.setText(I18n.cs(DarkPages.time(this,darkSetting(DarkPages.KEY_TO,DarkPages.DEFAULT_TO))));
    }

    private void pickDarkTime(final String key,String title){
        final int current=darkSetting(key,DarkPages.KEY_FROM.equals(key)?DarkPages.DEFAULT_FROM:DarkPages.DEFAULT_TO);
        final boolean h24=android.text.format.DateFormat.is24HourFormat(this);
        LinearLayout wheels=new LinearLayout(this);wheels.setOrientation(LinearLayout.HORIZONTAL);wheels.setGravity(Gravity.CENTER);wheels.setPadding(dp(24),dp(8),dp(24),0);
        final android.widget.NumberPicker hours=new android.widget.NumberPicker(this),minutes=new android.widget.NumberPicker(this),half=new android.widget.NumberPicker(this);
        String[] mins=new String[60];for(int i=0;i<60;i++)mins[i]=String.format(java.util.Locale.ROOT,"%02d",i);
        int h=current/60,m=current%60;
        if(h24){String[] hs=new String[24];for(int i=0;i<24;i++)hs[i]=String.format(java.util.Locale.ROOT,"%02d",i);hours.setMinValue(0);hours.setMaxValue(23);hours.setDisplayedValues(hs);hours.setValue(h);}
        else{hours.setMinValue(1);hours.setMaxValue(12);hours.setValue(h%12==0?12:h%12);}
        minutes.setMinValue(0);minutes.setMaxValue(59);minutes.setDisplayedValues(mins);minutes.setValue(m);
        java.text.DateFormatSymbols symbols=new java.text.DateFormatSymbols();half.setMinValue(0);half.setMaxValue(1);half.setDisplayedValues(symbols.getAmPmStrings());half.setValue(h<12?0:1);
        for(android.widget.NumberPicker wheel:new android.widget.NumberPicker[]{hours,minutes,half}){wheel.setWrapSelectorWheel(wheel!=half);wheel.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);if(android.os.Build.VERSION.SDK_INT>=29)try{android.widget.NumberPicker.class.getMethod("setTextColor",int.class).invoke(wheel,mText);}catch(Throwable ignored){}}
        LinearLayout.LayoutParams wheel=new LinearLayout.LayoutParams(-2,-2);wheel.leftMargin=dp(6);wheel.rightMargin=dp(6);
        wheels.addView(hours,wheel);TextView colon=text(":",22,mText,true);wheels.addView(colon);wheels.addView(minutes,wheel);if(!h24)wheels.addView(half,wheel);
        showSettingsDialog(new AlertDialog.Builder(this).setTitle(I18n.cs(title)).setView(wheels).setNegativeButton(I18n.cs("Cancel"),null).setPositiveButton(I18n.cs("Set"),new DialogInterface.OnClickListener(){public void onClick(DialogInterface dialog,int which){
            if(!PatronAccess.unlocked()){PatronPaper.open(SettingsActivity.this,0,null);return;}
            int hour=h24?hours.getValue():(hours.getValue()%12)+(half.getValue()==1?12:0);
            final int value=hour*60+minutes.getValue();mSaves++;
            IO.execute(new Runnable(){public void run(){final boolean ok=Root.run("settings put secure "+key+" "+value)!=null;mMain.post(new Runnable(){public void run(){
                if(isFinishing()||isDestroyed())return;
                if(ok)updateDarkTimes();else{showRootBanner(true);AppToast.makeText(SettingsActivity.this,I18n.cs("Couldn't save: root access needed"),Toast.LENGTH_SHORT).show();}
            }});}});
        }}).create());
    }

    private void choice(LinearLayout group,String key,String title,String[] items){choice(group,key,title,items,0);}

    private static boolean badgedChoice(String key){return Feature.DOUBLE_TAP_WAKE.equals(key)||Feature.LOCK_SHORTCUTS.equals(key)||SuiteApps.LOOK_KEY.equals(key)||SuiteApps.QUALITY_KEY.equals(key);}

    private static String badgeIcon(String key){return Feature.LOCK_SHORTCUTS.equals(key)?"ic_ps_lock_options":SuiteApps.LOOK_KEY.equals(key)?"ic_ps_scan_look":SuiteApps.QUALITY_KEY.equals(key)?"ic_ps_scan_quality":"ic_ps_single_tap";}

    private void choice(LinearLayout group,final String key,final String title,final String[] items,final int offset){
        LinearLayout row=new LinearLayout(this);row.setOrientation(0);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(18),dp(22),dp(18),dp(22));row.setMinimumHeight(dp(96));

        ImageView icon=new ImageView(this);Drawable d=drawable(folderGridKey(key)?gridIcon(key):Feature.LOCK_SHORTCUTS.equals(key)?"ic_ps_lock_options":DarkPages.KEY_STYLE.equals(key)?"ic_ps_cr_dark":DarkPages.KEY_WHEN.equals(key)?"ic_ps_cr_schedule":SuiteApps.LOOK_KEY.equals(key)?"ic_ps_scan_look":SuiteApps.QUALITY_KEY.equals(key)?"ic_ps_scan_quality":"ic_ps_single_tap");if(d!=null){d=d.mutate();d.setTint(mAccent);icon.setImageDrawable(d);}

        if(badgedChoice(key)){
            String name=badgeIcon(key);
            if(d!=null)d.setTint(sectionInk(name));
            FrameLayout badge=new FrameLayout(this);GradientDrawable circle=new GradientDrawable();circle.setShape(GradientDrawable.OVAL);circle.setColor(sectionColor(name));badge.setBackground(circle);
            badge.addView(icon,new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.CENTER));
            LinearLayout.LayoutParams badgeParams=new LinearLayout.LayoutParams(dp(40),dp(40));badgeParams.rightMargin=dp(16);row.addView(badge,badgeParams);
        }else{LinearLayout.LayoutParams iconParams=new LinearLayout.LayoutParams(dp(28),dp(28));iconParams.rightMargin=dp(18);row.addView(icon,iconParams);}
        mChoiceIcons.put(key,icon);

        LinearLayout labels=new LinearLayout(this);labels.setOrientation(1);labels.addView(text(title,15,mTextSecondary,true));

        TextView value=text("Loading\u2026",18,mAccent,true);value.setPadding(0,dp(8),0,0);labels.addView(value);

        row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));TextView arrow=text("\u203a",28,mAccent,true);arrow.setPadding(dp(12),0,0,0);row.addView(arrow);

        mChoiceLabels.put(key,value);mChoiceItems.put(key,items);mChoiceOffsets.put(key,offset);

        if(PatronAccess.protectedKey(key))row.setTag("paid.row:"+key);
        row.setClickable(true);row.setFocusable(true);row.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
            if(PatronUi.intercept(SettingsActivity.this,key))return;
            IO.execute(new Runnable(){public void run(){final int[] current=Root.readSecure(getContentResolver(),new String[]{key});mMain.post(new Runnable(){public void run(){
                if(isFinishing()||isDestroyed())return;if(current==null){showRootBanner(true);return;}

                showSettingsDialog(new AlertDialog.Builder(SettingsActivity.this).setTitle(I18n.cs(title)).setSingleChoiceItems(I18n.all(items),Math.max(0,Math.min(items.length-1,current[0]-offset)),new DialogInterface.OnClickListener(){public void onClick(DialogInterface dialog,final int which){
                    dialog.dismiss();if(PatronUi.intercept(SettingsActivity.this,key))return;mSaves++;IO.execute(new Runnable(){public void run(){
                        String command="settings put secure "+key+" "+(which+offset);

                        if(Feature.DOUBLE_TAP_WAKE.equals(key))command+="; settings put secure doze_tap_gesture 1";

                        final boolean ok=Root.run(command)!=null;mMain.post(new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;if(ok){updateChoiceLabel(key,which+offset);RestartPill.changed(key);if(mRestart!=null)mRestart.refresh();}else{showRootBanner(true);AppToast.makeText(SettingsActivity.this,I18n.cs("Could not save this option"),0).show();}}});
                    }});
                }}).setNegativeButton(I18n.cs("Cancel"),null).create());
            }});}});
        }});group.addView(row,new LinearLayout.LayoutParams(-1,-2));
    }

    private String[] shownKeys(){java.util.LinkedHashSet<String> all=new java.util.LinkedHashSet<String>(mSwitches.keySet());all.addAll(mChoiceLabels.keySet());if(mStyleSlider!=null)all.add(SuperDark.KEY);return all.toArray(new String[0]);}
    private boolean showNow(){try{String[] keys=shownKeys();int[] values=Root.direct(getContentResolver(),keys);if(values==null)return false;adjust(keys,values);showValues(keys,values);return true;}catch(Throwable t){mUpdating=false;Health.caught(t);return false;}}
    private void adjust(String[] keys,int[] values){
                if(values!=null)for(int i=0;i<keys.length;i++)if(PrivacyLock.GRACE_KEY.equals(keys[i])){
                    try{values[i]=PrivacyLock.graceOn(android.provider.Settings.Secure.getString(getContentResolver(),PrivacyLock.GRACE_KEY))?1:0;}catch(Throwable ignored){}
                }else if(GboardMain.KEY.equals(keys[i])){
                    try{values[i]=GboardMain.on(getContentResolver())?1:0;}catch(Throwable ignored){}
                }else if(MiscOptions.defaultOff(keys[i])){
                    try{values[i]="1".equals(android.provider.Settings.Secure.getString(getContentResolver(),keys[i]))?1:0;}catch(Throwable ignored){}
                }else if(PrivacyLock.ENABLED_KEY.equals(keys[i])||PrivacyLock.PROTECT_KEY.equals(keys[i])){
                    try{String raw=android.provider.Settings.Secure.getString(getContentResolver(),keys[i]);values[i]=(PrivacyLock.ENABLED_KEY.equals(keys[i])?PrivacyLock.enabledValue(raw):PrivacyLock.onValue(raw))?1:0;}catch(Throwable ignored){}
                }
    }
    private void showValues(String[] keys,int[] values){
                        mUpdating = true;

                        for(int j=0;j<keys.length;j++)if(SuperDark.KEY.equals(keys[j]))mStyleSuperDark=values[j]==1;

                        for (int i = 0; i < keys.length; i++) {
                            Switch sw = mSwitches.get(keys[i]);

                            if(sw!=null){if(PatronAccess.protectedKey(keys[i])&&!PatronAccess.allowed(SettingsActivity.this,keys[i]))values[i]=0;if(StudioSupport.blocked(SettingsActivity.this,keys[i]))values[i]=0;boolean checked=values[i]==1;sSwitchValues.put(keys[i],checked);if(sw.isChecked()!=checked)sw.setChecked(checked);sw.setVisibility(View.VISIBLE);sw.setEnabled(true);sw.jumpDrawablesToCurrentState();}

                            updateChoiceLabel(keys[i],values[i]);
                        }

                        updateMiscPicker();

                        mUpdating = false;
    }
    private void load() {
        java.util.LinkedHashSet<String> allKeys=new java.util.LinkedHashSet<String>(mSwitches.keySet());

        allKeys.addAll(mChoiceLabels.keySet());if(mStyleSlider!=null)allKeys.add(SuperDark.KEY);

        final String[] keys = allKeys.toArray(new String[0]);

        if(keys.length==0){initialReadDone("settings");return;}

        final int savesBefore = mSaves;

        IO.execute(new Runnable() {
            @Override

            public void run() {
                final int[] values = Root.readSecure(getContentResolver(),keys);
                adjust(keys,values);
                mMain.post(new Runnable() {
                    @Override

                    public void run() {
                        if (isFinishing() || isDestroyed()) return;

                        if (mSaves != savesBefore && values != null) {
                            load();

                            return;
                        }

                        if (values == null) {
                            showRootBanner(true);

                            for (Switch sw : mSwitches.values()) sw.setEnabled(false);

                            updateMiscPicker();

                            if(mLabelSlider!=null)mLabelSlider.setEnabled(false);

                            if(mStyleSlider!=null){mStyleLoaded=false;updateStyleControls();}

                            initialReadDone("settings");return;
                        }

                        showRootBanner(false);

                        showValues(keys,values);if(mAppRoot!=null)PatronUi.apply(mAppRoot);initialReadDone("settings");
                    }
                });
            }
        });
    }

    private boolean mLockSearchAgreed;
    private android.os.CancellationSignal mLockSearchSignal;

    private void agreeLockSearch(final Switch sw,boolean clip){
        try{
            final java.util.concurrent.Executor onMain=new java.util.concurrent.Executor(){public void execute(Runnable r){mMain.post(r);}};
            android.hardware.biometrics.BiometricPrompt.Builder b=new android.hardware.biometrics.BiometricPrompt.Builder(this);
            b.setTitle(I18n.cs(clip?"Use the clipboard on the lock screen?":"Use Pixel search on the lock screen?"));
            b.setDescription(I18n.cs(clip?"Touch the fingerprint sensor to turn it on. Anyone holding your phone could paste what you copied, like passwords or codes.":"Touch the fingerprint sensor to turn it on. Opening apps and other results still asks you to unlock."));
            b.setAllowedAuthenticators(255);
            b.setConfirmationRequired(false);
            b.setNegativeButton(I18n.cs("Not now"),onMain,new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int which){}});
            mLockSearchSignal=new android.os.CancellationSignal();
            b.build().authenticate(mLockSearchSignal,onMain,new android.hardware.biometrics.BiometricPrompt.AuthenticationCallback(){
                @Override public void onAuthenticationSucceeded(android.hardware.biometrics.BiometricPrompt.AuthenticationResult r){
                    if(isFinishing()||isDestroyed())return;
                    mLockSearchAgreed=true;
                    sw.setChecked(true);
                }
            });
        }catch(Throwable t){android.util.Log.w("PixelSuite","lock search: confirm",t);}
    }

    private void save(final String key, final boolean on, final Switch sw) {
        if(mPrivacyGate!=null&&!mPrivacyGate.isOpen())return;

        if(PatronUi.intercept(this,key)){mUpdating=true;sw.setChecked(false);mUpdating=false;return;}
        if((PixelSearch.FEED_LOCK_KEY.equals(key)||PixelSearch.LOCK_CLIP_KEY.equals(key))&&on&&!mLockSearchAgreed){mUpdating=true;sSwitchValues.put(key,false);sw.setChecked(false);mUpdating=false;agreeLockSearch(sw,PixelSearch.LOCK_CLIP_KEY.equals(key));return;}
        mLockSearchAgreed=false;
        if(AutoDrive.KEY.equals(key)&&on&&!mRiskAgreed){mUpdating=true;sSwitchValues.put(key,false);sw.setChecked(false);Switch twin=mSwitches.get(key);if(twin!=null)twin.setChecked(false);mUpdating=false;RiskAsk.show(this,sw,mText,mTextSecondary,mDark,"Turn on Video while driving?","Apps on your car's screen stay on while you drive, videos too. Please drive safely.",()->{if(isFinishing()||isDestroyed())return;mRiskAgreed=true;sw.setChecked(true);mRiskAgreed=false;});return;}

        if("pixelsuite_dna_watch".equals(key)&&on&&android.os.Build.VERSION.SDK_INT>=31&&checkSelfPermission("android.permission.BLUETOOTH_CONNECT")!=android.content.pm.PackageManager.PERMISSION_GRANTED){
            mUpdating=true;sSwitchValues.put(key,false);sw.setChecked(false);mUpdating=false;
            requestPermissions(new String[]{"android.permission.BLUETOOTH_CONNECT"},825);return;
        }

        mSaves++;

        IO.execute(new Runnable() {
            @Override

            public void run() {
                final boolean ok = Root.run(command(key, on)) != null;

                if(ok&&MiscSystem.A11Y_KEY.equals(key)){
                    java.util.List<String> apps=Root.run("settings get secure "+MiscSystem.A11Y_APPS_KEY);

                    if(apps!=null&&!apps.isEmpty())Root.run("true"+MiscOptions.stopCommands(MiscOptions.parse(apps.get(0))));
                }

                mMain.post(new Runnable() {
                    @Override

                    public void run() {
                        if (isFinishing() || isDestroyed()) return;

                        if (ok) {searchSaved(key,on);if(SearchIndex.AUTO_KEY.equals(key)&&PixelSearch.active(SettingsActivity.this)){SearchIndex.watch(SettingsActivity.this,on);if(on)SearchIndex.refreshSoon(SettingsActivity.this,0);}if(PixelSearch.KEY.equals(key)||PixelSearch.FEED_PULL_KEY.equals(key)){if(PixelSearch.active(SettingsActivity.this)){SearchIndex.schedule(SettingsActivity.this);SearchIndex.refreshSoon(SettingsActivity.this,0);}else SearchIndex.cancel(SettingsActivity.this);}if(mSearchPage!=null&&key.startsWith("pixelsuite_search_"))mSearchPage.refresh();if(DoNotAnnoy.KEY.equals(key)){DoNotAnnoyTile.refresh(SettingsActivity.this);if(on)DoNotAnnoyPermissions.request(SettingsActivity.this);}updateMiscPicker();if(MiscSystem.DEV_KEY.equals(key))AppToast.makeText(SettingsActivity.this,I18n.cs("Reopen apps that were already open."),Toast.LENGTH_LONG).show();if(MiscSystem.A11Y_KEY.equals(key))AppToast.makeText(SettingsActivity.this,I18n.cs("Changes apply the next time the chosen apps open."),Toast.LENGTH_LONG).show();searchBarPill(key); if (mRestart != null) mRestart.refresh(); return; }

                        mUpdating = true;

                        sSwitchValues.put(key,!on);sw.setChecked(!on);searchSaved(key,!on);

                        updateMiscPicker();

                        mUpdating = false;

                        showRootBanner(true);

                        AppToast.makeText(SettingsActivity.this, I18n.cs("Couldn't save: root access needed"),

                                Toast.LENGTH_SHORT).show();
                    }
                });
            }
        });
    }

    private static String command(String key, boolean on) {
        if(KeyboardBarTweak.KEY.equals(key))return MiscOptions.keyboardCommand(on);

        String put = "settings put secure " + key + " " + (on ? 1 : 0);

        if(RefreshRate90.KEY.equals(key))return put+" && am force-stop com.android.settings";

        if(ShareSheet.KEY.equals(key))return put+" && am force-stop "+ShareSheet.PACKAGE;

        if(AutoLook.KEY.equals(key))return AutoLook.command(on);
        if(AutoAny.owns(key))return AutoAny.command(key,on);
        if(GoogleFeedAds.KEY.equals(key))return put+" && am force-stop "+GoogleFeedAds.PACKAGE;
        if(GboardMain.KEY.equals(key)||GboardToolbar.KEY.equals(key)||GboardPlus.KEY_SHORTCUTS.equals(key)||GboardPlus.KEY_KEYS.equals(key)||GboardPlus.KEY_CLIP.equals(key)||GboardPlus.KEY_HIDE_CHIPS.equals(key)||GboardPlus.KEY_HIDE_MENU.equals(key)||GboardPlus.KEY_HIDE_RIGHT.equals(key)||GboardPlus.KEY_DICTATION.equals(key)||GboardPlus.KEY_ROWS.equals(key)||GboardPlus.KEY_ROWS_TOP.equals(key)||GboardPlus.KEY_FREE.equals(key)||GboardPlus.KEY_DEL_LETTERS.equals(key)||GboardPlus.KEY_ANGLES.equals(key)||GboardPlus.KEY_AR_NO_AUTOCORRECT.equals(key)||GboardFrost.KEY.equals(key))return put+" && am force-stop "+SuperDarkApps.GBOARD;

        if(WatchEsim.KEY.equals(key))return put+" && am force-stop "+WatchEsim.PACKAGE;

        if(PixelCamera.KEY.equals(key))return put+" && am force-stop "+PixelCamera.PACKAGE;

        if(PixelCamera.SHORTCUT_KEY.equals(key))return put+" && am force-stop "+PixelCamera.PACKAGE;

        if (Feature.FLASHLIGHT.equals(key) && on) {
            return put + "; settings put secure " + Flashlight.KEY_TARGET + " 0"

                    + "; settings put secure " + Flashlight.KEY_ENABLED + " 1";
        }

        if (Feature.FILES_SORT.equals(key)) return put + "; am force-stop " + RestartPill.FILES + "; am force-stop com.google.android.documentsui; am force-stop com.android.documentsui; true";

        if (PixelSearch.KEY.equals(key) || PixelSearch.FEED_PULL_KEY.equals(key)) return put + PixelSearchPage.commands(on);

        if (SuperDark.KEY.equals(key)) return put + "; " + SuperDark.commands(on) + (on ? "" : "; if [ \"$(settings get secure " + SurfaceStyle.KEY + ")\" = 0 ]; then settings put global disable_window_blurs 1; fi; true");

        if (Feature.PHOTOS_DOODLES.equals(key)) return put + "; am force-stop " + PhotosEditor.PACKAGE;

        if (Feature.TAP_CHECK.equals(key) && on) return put + "; settings put secure doze_tap_gesture 1";

        if (Feature.SCREENSHOT_DOODLES.equals(key) || Feature.SCREENSHOT_FREE_CROP.equals(key)) {
            return put + "; am force-stop " + ScreenshotEditor.PACKAGE;
        }

        return put;
    }

    private void row(LinearLayout group, final String key, String icon, int iconColor,

                     String title, String summary) {
        LinearLayout row = new LinearLayout(this);

        row.setOrientation(LinearLayout.HORIZONTAL);

        row.setGravity(Gravity.CENTER_VERTICAL);

        row.setPadding(dp(18), dp(16), dp(16), dp(16));

        row.setMinimumHeight(dp(72));

        FrameLayout badge = new FrameLayout(this);

        GradientDrawable circle = new GradientDrawable();

        circle.setShape(GradientDrawable.OVAL);

        circle.setColor(sectionColor(icon));

        badge.setBackground(circle);

        ImageView iv = new ImageView(this);

        Drawable d = drawable(icon);

        boolean picture = d instanceof android.graphics.drawable.BitmapDrawable;

        if (d != null) { d = d.mutate(); if (!picture) d.setTint(sectionInk(icon)); iv.setImageDrawable(d); }

        if (picture) { circle.setColor(0x00000000); iv.setScaleType(ImageView.ScaleType.FIT_CENTER); badge.addView(iv, new FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER)); }

        else badge.addView(iv, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));

        LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(40), dp(40));

        blp.rightMargin = dp(16);

        if(MiscSystem.DEV_KEY.equals(key)){
            row.setPadding(dp(10),dp(16),dp(16),dp(16));

            FrameLayout target=new FrameLayout(this);target.setMinimumHeight(dp(48));

            target.addView(badge,new FrameLayout.LayoutParams(dp(40),dp(40),Gravity.CENTER));

            LinearLayout.LayoutParams targetParams=new LinearLayout.LayoutParams(dp(56),ViewGroup.LayoutParams.MATCH_PARENT);

            targetParams.rightMargin=dp(8);row.addView(target,targetParams);

            target.setClickable(true);target.setFocusable(true);

            target.setContentDescription(I18n.cs("Open Developer options"));

            iv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);

            badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);

            target.setOnClickListener(new View.OnClickListener(){public void onClick(View v){openDeveloperOptions();}});

            mDeveloperGear=iv;
        }else row.addView(badge, blp);

        LinearLayout texts = new LinearLayout(this);

        texts.setOrientation(LinearLayout.VERTICAL);

        texts.addView(text(title, 17, mText, false));

        final TextView s = text(summary, 14, mTextSecondary, false);
        if(DoNotAnnoy.KEY.equals(key)){
            s.setLines(2);s.setHorizontallyScrolling(true);

            {String all=s.getText().toString();java.util.regex.Matcher end=java.util.regex.Pattern.compile("[.\u0964!?\u061f]\\s+|\u3002").matcher(all);
             if(all.indexOf('\n')<0&&end.find()&&end.end()<all.length())s.setText(all.substring(0,end.start()+1).trim()+"\n"+all.substring(end.end()).trim());}
            s.addOnLayoutChangeListener(new View.OnLayoutChangeListener(){public void onLayoutChange(View v,int l,int t,int r,int b,int oldL,int oldT,int oldR,int oldB){
                int width=s.getWidth()-s.getPaddingLeft()-s.getPaddingRight();if(width<=0)return;
                android.graphics.Paint fit=new android.graphics.Paint(s.getPaint());float size=14*getResources().getDisplayMetrics().scaledDensity;fit.setTextSize(size);
                float needed=0;for(String line:s.getText().toString().split("\n"))needed=Math.max(needed,fit.measureText(line));
                s.setTextSize(TypedValue.COMPLEX_UNIT_PX,needed>width?size*width/needed:size);
            }});
        }

        s.setPadding(0, dp(2), 0, 0);

        texts.addView(s);

        row.addView(texts, new LinearLayout.LayoutParams(0,

                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        final Switch sw = new Switch(this);

        sw.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},

                new int[]{mAccent, mTextSecondary}));

        tintSwitchTrack(key,sw);

        sw.setContentDescription(I18n.cs(title));

        Boolean known=sSwitchValues.get(key);

        if(known!=null){sw.setChecked(known);sw.jumpDrawablesToCurrentState();}

        else sw.setVisibility(View.INVISIBLE);

        sw.setEnabled(known!=null);

        sw.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override

            public void onCheckedChanged(CompoundButton b, boolean on) {
                if (!mUpdating) {sSwitchValues.put(key,on);save(key, on, sw);updateMiscPicker();FeedPreview.live(key,on?1:0);feedSidesNow(key);PixelScene.live(key);}
            }
        });

        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(

                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);

        slp.leftMargin = dp(12);

        row.addView(sw, slp);

        mSwitches.put(key, sw);

        final boolean noStudio=StudioSupport.blocked(this,key);
        if(noStudio){badge.setAlpha(0.4f);texts.setAlpha(0.4f);sw.setAlpha(0.4f);sw.setClickable(false);sw.setFocusable(false);}
        row.setTag("search.anchor:"+key);row.setClickable(true);

        row.setFocusable(true);

        row.setOnClickListener(new View.OnClickListener() {
            @Override

            public void onClick(View v) {
                if(noStudio){AppToast.makeText(SettingsActivity.this,I18n.cs(StudioSupport.NOTE),Toast.LENGTH_SHORT).show();return;}
                if(PatronUi.intercept(SettingsActivity.this,key))return;

                if (sw.isEnabled()) sw.toggle();
            }
        });

        row.setContentDescription(I18n.cs(title));

        PatronUi.decorate(this,row,key);

        group.addView(row, new LinearLayout.LayoutParams(

                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private final java.util.HashMap<Switch,Boolean> mPaidSwitches=new java.util.HashMap<Switch,Boolean>();
    private void paidSwitches(){boolean in=PatronAccess.unlocked();if(mSearchPage!=null)mSearchPage.signed();for(Map.Entry<Switch,Boolean> e:mPaidSwitches.entrySet()){boolean on=in&&e.getValue();if(e.getKey().isChecked()!=on)e.getKey().setChecked(on);if(e.getKey().isChecked()!=on)Health.problem("PatronUi","Signed out","A switch stays on without a membership");else Health.solved("PatronUi","Signed out");}}
    private void appSwitch(LinearLayout group,String icon,String title,String summary,boolean on,final boolean usable,final boolean paid,final SuiteApps.Toggle toggle){
        LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(18),dp(16),dp(16),dp(16));row.setMinimumHeight(dp(72));
        FrameLayout badge=new FrameLayout(this);GradientDrawable circle=new GradientDrawable();circle.setShape(GradientDrawable.OVAL);circle.setColor(sectionColor(icon));badge.setBackground(circle);
        ImageView iv=new ImageView(this);Drawable d=drawable(icon);if(d!=null){d=d.mutate();d.setTint(sectionInk(icon));iv.setImageDrawable(d);}
        badge.addView(iv,new FrameLayout.LayoutParams(dp(22),dp(22),Gravity.CENTER));
        LinearLayout.LayoutParams blp=new LinearLayout.LayoutParams(dp(40),dp(40));blp.rightMargin=dp(16);row.addView(badge,blp);
        LinearLayout texts=new LinearLayout(this);texts.setOrientation(LinearLayout.VERTICAL);texts.addView(text(title,17,mText,false));
        TextView s=text(summary,14,mTextSecondary,false);s.setPadding(0,dp(2),0,0);texts.addView(s);
        row.addView(texts,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1f));
        final Switch sw=new Switch(this);
        sw.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{mAccent,mTextSecondary}));
        sw.setContentDescription(I18n.cs(title));sw.setChecked(on&&(!paid||PatronAccess.unlocked()));sw.jumpDrawablesToCurrentState();sw.setClickable(false);sw.setFocusable(false);if(paid)mPaidSwitches.put(sw,on);
        if(!usable){badge.setAlpha(0.4f);texts.setAlpha(0.4f);sw.setAlpha(0.4f);}
        LinearLayout.LayoutParams slp=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,ViewGroup.LayoutParams.WRAP_CONTENT);slp.leftMargin=dp(12);row.addView(sw,slp);
        row.setClickable(true);row.setFocusable(true);row.setContentDescription(I18n.cs(title));
        row.setOnClickListener(new View.OnClickListener(){public void onClick(View v){
            if(!usable)return;
            if(paid&&!PatronAccess.unlocked()){PatronPaper.open(SettingsActivity.this,0,null);return;}
            sw.toggle();if(paid)mPaidSwitches.put(sw,sw.isChecked());toggle.set(sw.isChecked());
        }});
        group.addView(row,new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,ViewGroup.LayoutParams.WRAP_CONTENT));
    }
    private void startDeveloperGear(){
        if(mDeveloperGear==null||mGearRotation!=null)return;

        float angle=mDeveloperGear.getRotation();

        mGearRotation=android.animation.ObjectAnimator.ofFloat(mDeveloperGear,"rotation",angle,angle+360f);

        mGearRotation.setDuration(14000L);

        mGearRotation.setInterpolator(new android.view.animation.LinearInterpolator());

        mGearRotation.setRepeatCount(android.animation.ValueAnimator.INFINITE);

        mGearRotation.start();
    }

    private void stopDeveloperGear(){
        if(mGearRotation==null)return;

        mGearRotation.cancel();mGearRotation=null;

        if(mDeveloperGear!=null)mDeveloperGear.setRotation(mDeveloperGear.getRotation()%360f);
    }

    private void openDeveloperOptions(){
        try{startActivity(new Intent("android.settings.APPLICATION_DEVELOPMENT_SETTINGS"));}

        catch(android.content.ActivityNotFoundException unavailable){
            AppToast.makeText(this,I18n.cs("Developer options aren't available on this device."),Toast.LENGTH_SHORT).show();
        }
    }

    private TextView navigationSummary(LinearLayout group){return (TextView)((LinearLayout)((LinearLayout)group.getChildAt(group.getChildCount()-1)).getChildAt(1)).getChildAt(1);}

    private void refreshBlockerSummary(){
        if(mStoreBlockedCount==null)return;

        IO.execute(new Runnable(){public void run(){
            final java.util.List<String> values=Root.run("settings get secure "+StoreBlocker.KEY+"; settings get secure "+OtaBlocker.KEY+"; settings get secure "+StoreBlocker.UNLOCK_KEY);
            final java.util.Set<String> rooted=new java.util.HashSet<String>();try{rooted.addAll(RootApps.scan().packages);}catch(Throwable ignored){}

            mMain.post(new Runnable(){public void run(){if(isFinishing()||isDestroyed())return;if(values==null||values.size()<3){mStoreBlockedCount.setText(I18n.cs("Couldn't load apps"));mOtaStatus.setText(I18n.cs("Unavailable"));initialReadDone("blocker_summary");return;}

                java.util.Set<String> blocked="null".equals(values.get(0))?StoreBlocker.core():MiscOptions.parse(values.get(0));

                if(!"1".equals(values.get(2)))blocked.addAll(StoreBlocker.core());
                java.util.Set<String> released=StoreBlocker.released(getContentResolver(),values.get(2));for(String pkg:StoreBlocker.featureApps(getContentResolver()).keySet())if(!released.contains(pkg))blocked.add(pkg);

                int count=0;for(String pkg:blocked)if(rooted.contains(pkg))count++;else try{getPackageManager().getApplicationInfo(pkg,0);count++;}catch(Exception missing){}

                getSharedPreferences("pixelsuite_ui",MODE_PRIVATE).edit().putInt("blocked_count",count).apply();mStoreBlockedCount.setText(I18n.cs(count+" apps protected from updates"));mOtaStatus.setText(I18n.cs("1".equals(values.get(1))?"On":"Off"));initialReadDone("blocker_summary");
            }});
        }});
    }

    private static final class Drop { FrameLayout panel; View parent; float top,bottom; }
    private final java.util.ArrayList<Drop> mDrops=new java.util.ArrayList<Drop>();
    private Drop dropOf(View panel){for(Drop d:mDrops)if(d.panel==panel)return d;return null;}

    private LinearLayout moreOptions(LinearLayout group){
        LinearLayout holder=new LinearLayout(this);holder.setOrientation(LinearLayout.VERTICAL);
        Pocket panel=new Pocket(this);
        panel.addView(holder,new FrameLayout.LayoutParams(-1,-2));group.addView(panel,new LinearLayout.LayoutParams(-1,-2));
        Drop drop=new Drop();drop.panel=panel;mDrops.add(drop);return holder;
    }

    private void updateMiscPicker(){
        if(!mPockets.isEmpty())pockets(true);
        updateNavigationButtons();
        updateGboardMain();

        Switch ota=mSwitches.get(OtaBlocker.KEY),reset=mSwitches.get(OtaBlocker.RESET_KEY);

        if(ota!=null&&reset!=null){boolean enabled=ota.isEnabled()&&ota.isChecked();reset.setEnabled(enabled);View row=(View)reset.getParent();row.setAlpha(enabled?1f:.4f);}

        if(mStoreBlockerPage!=null){Switch unlock=mSwitches.get(StoreBlocker.UNLOCK_KEY);if(unlock!=null)mStoreBlockerPage.unlockChanged(unlock.isChecked());}

        if(mCallRecordingSettings!=null){Switch recording=mSwitches.get(CallRecording.KEY);mCallRecordingSettings.enabled(recording!=null&&recording.isEnabled()&&recording.isChecked());}

        if(mMiscChooseApps==null)return;

        Switch toggle=mSwitches.get(MiscSystem.A11Y_KEY);

        boolean enabled=toggle!=null&&toggle.isEnabled()&&toggle.isChecked();

        mMiscChooseApps.setEnabled(enabled);mMiscChooseApps.setClickable(enabled);
        if(mMiscChooseApps instanceof ViewGroup){ViewGroup parts=(ViewGroup)mMiscChooseApps;for(int k=0;k<parts.getChildCount();k++)parts.getChildAt(k).setAlpha(enabled?1f:.4f);}else mMiscChooseApps.setAlpha(enabled?1f:.4f);
    }

    private TextView banner() {
        TextView b = text("Pixel Suite needs root. Allow it in your root manager, then reopen this screen.", 14, mDark ? 0xFFFFB4AB : 0xFF8C1D18, false);

        GradientDrawable bg = new GradientDrawable();

        bg.setCornerRadius(dp(20));

        bg.setColor(mDark ? 0xFF5C1F1A : 0xFFFCDAD6);

        b.setBackground(bg);

        b.setPadding(dp(18), dp(14), dp(18), dp(14));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(

                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);

        lp.bottomMargin = dp(8);

        b.setLayoutParams(lp);

        return b;
    }

    private static String gridIcon(String key){return LauncherFeatures.DRAWER_GRID_SIZE.equals(key)?"ic_ps_drawer_grid":"ic_ps_home_grid";}

    private static boolean folderGridKey(String key){return LauncherFeatures.GRID_SIZE.equals(key)||LauncherFeatures.DRAWER_GRID_SIZE.equals(key);}

    private void showRootBanner(boolean show) {
        mBanner.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private LinearLayout homeSection(LinearLayout page,String label){
        TextView heading=text(label,14,mTextSecondary,true);

        heading.setPadding(dp(8),dp(4),dp(8),dp(8));page.addView(heading);

        return group(page);
    }

    private Lockable mGboardOptions;

    private void updateGboardMain(){
        if(mGboardOptions==null)return;
        Boolean on=sSwitchValues.get(GboardMain.KEY);
        mGboardOptions.lock(PatronAccess.allowed(this,GboardMain.KEY)&&on!=null&&!on);
    }

    private static final class Lockable extends LinearLayout {
        private boolean locked;
        Lockable(android.content.Context c){super(c);setOrientation(VERTICAL);}
        void lock(boolean on){
            if(locked==on)return;
            locked=on;
            animate().cancel();
            if(isAttachedToWindow()&&isShown())animate().alpha(on?0.38f:1f).setDuration(200).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
            else setAlpha(on?0.38f:1f);
            setDescendantFocusability(on?FOCUS_BLOCK_DESCENDANTS:FOCUS_AFTER_DESCENDANTS);
            setImportantForAccessibility(on?IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS:IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        }
        @Override public boolean onInterceptTouchEvent(android.view.MotionEvent e){return locked||super.onInterceptTouchEvent(e);}
        @Override public boolean onTouchEvent(android.view.MotionEvent e){return locked||super.onTouchEvent(e);}
    }

    private void switchSection(LinearLayout page,String label,String key,String description){
        LinearLayout head=new LinearLayout(this);head.setOrientation(LinearLayout.HORIZONTAL);head.setGravity(Gravity.CENTER_VERTICAL);
        head.setPaddingRelative(dp(8),dp(16),dp(16),0);
        TextView t=text(label,14,mAccent,true);head.addView(t,new LinearLayout.LayoutParams(0,-2,1));
        Switch sw=menuSwitch(key,label,null);head.addView(sw,new LinearLayout.LayoutParams(-2,-2));
        head.setTag("ps_section");page.addView(head);
        TextView d=text(description,14,mTextSecondary,false);d.setPaddingRelative(dp(8),0,dp(72),dp(10));page.addView(d);
    }

    private void section(LinearLayout page, String label) {
        TextView t = text(label, 14, mAccent, true);

        t.setPadding(dp(8), dp(16), dp(8), dp(8));

        t.setTag("ps_section");page.addView(t);
    }

    private LinearLayout group(LinearLayout page) {
        LinearLayout g = new LinearLayout(this);

        g.setOrientation(LinearLayout.VERTICAL);

        LinearLayout.LayoutParams layout=new LinearLayout.LayoutParams(-1,-2);layout.bottomMargin=dp(12);

        page.addView(g,layout);

        return g;
    }

    private void finishGroup(final LinearLayout g) {
        int n = g.getChildCount();

        for (int i = 0; i < n; i++) {
            float big = dp(24), small = dp(6);

            float top = i == 0 ? big : small;

            float bottom = i == n - 1 ? big : small;

            View row = g.getChildAt(i);

            Drop drop = dropOf(row);
            if (drop != null && drop.panel.getChildAt(0) instanceof ViewGroup) {
                ViewGroup in = (ViewGroup) drop.panel.getChildAt(0);
                int m = in.getChildCount();
                for (int j = 0; j < m; j++) { View r = in.getChildAt(j); r.setBackground(subRowBackground(j == 0 ? dp(18) : dp(4), j == m - 1 ? dp(18) : dp(4))); if (j > 0) ((LinearLayout.LayoutParams) r.getLayoutParams()).topMargin = dp(2); }
                in.setPaddingRelative(dp(16), dp(2), dp(12), dp(12));
                row.setBackground(rowBackground(0, bottom));
                drop.parent = i > 0 ? g.getChildAt(i - 1) : null; drop.top = i - 1 == 0 ? big : small; drop.bottom = small;
            } else if (i > 0 && mSubRows.contains(row)) {
                row.setBackground(subRowCard(bottom));
                row.setPaddingRelative(row.getPaddingStart() + dp(16), row.getPaddingTop() + dp(2), row.getPaddingEnd() + dp(12), row.getPaddingBottom() + dp(12));
                g.getChildAt(i - 1).setBackground(rowBackground(i - 1 == 0 ? big : small, 0));
            } else row.setBackground(rowBackground(top, bottom));

            if (i > 0) {
                ((LinearLayout.LayoutParams) row.getLayoutParams()).topMargin = drop != null || mSubRows.contains(row) ? 0 : dp(3);
            }
            if (drop != null || (i > 0 && mSubRows.contains(row))) ((LinearLayout.LayoutParams) row.getLayoutParams()).bottomMargin = i == n - 1 ? 0 : dp(7);
        }
        for (final Drop drop : mDrops) if (drop.panel.getParent() == g) {
            if (drop.parent != null) drop.parent.setBackground(rowBackground(drop.top, 0));
            drop.panel.post(new Runnable() { @Override public void run() {
                if (!drop.panel.isAttachedToWindow() || !g.isShown()) return;
                if (drop.panel.isShown() && drop.panel.getHeight() > 0) Health.solved("SettingsActivity", "more options hidden"); else Health.problem("SettingsActivity", "more options hidden", "the options under a feature don't show: " + drop.panel.getVisibility() + ", " + drop.panel.getHeight() + " px");
            } });
        }
    }

    private final java.util.Set<View> mSubRows = new java.util.HashSet<View>();

    private Drawable subRowCard(float bottom) {
        GradientDrawable outer = AppSurfaces.card(this, 24);
        outer.setColor(mCard);
        outer.setCornerRadii(new float[]{0, 0, 0, 0, bottom, bottom, bottom, bottom});
        android.graphics.drawable.LayerDrawable card = new android.graphics.drawable.LayerDrawable(new Drawable[]{outer, subRowBackground(dp(18), dp(18))});
        card.setLayerInsetRelative(1, dp(16), dp(2), dp(12), dp(12));
        return card;
    }

    private Drawable subRowBackground(float top, float bottom) {
        GradientDrawable shape = new GradientDrawable();
        int r = (Color.red(mCard) * 2 + Color.red(mBg) * 3) / 5, gr = (Color.green(mCard) * 2 + Color.green(mBg) * 3) / 5, b = (Color.blue(mCard) * 2 + Color.blue(mBg) * 3) / 5;
        shape.setColor(Color.rgb(r, gr, b));
        float[] radii = {top, top, top, top, bottom, bottom, bottom, bottom};
        shape.setCornerRadii(radii);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadii(radii);
        return new RippleDrawable(ColorStateList.valueOf(mDark ? 0x33FFFFFF : 0x1F000000), shape, mask);
    }

    private Drawable rowBackground(float top, float bottom) {
        GradientDrawable shape = AppSurfaces.card(this,24);

        shape.setColor(mCard);

        shape.setCornerRadii(new float[]{top, top, top, top, bottom, bottom, bottom, bottom});

        GradientDrawable mask = new GradientDrawable();

        mask.setColor(Color.WHITE);

        mask.setCornerRadii(new float[]{top, top, top, top, bottom, bottom, bottom, bottom});

        int ripple = mDark ? 0x33FFFFFF : 0x1F000000;

        return new RippleDrawable(ColorStateList.valueOf(ripple), shape, mask);
    }

    private TextView text(String s, float sp, int color, boolean medium) {
        TextView t = new TextView(this);

        t.setText(I18n.cs(SettingsText.format(s)));

        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);

        t.setTextColor(color);

        if (medium) t.setTypeface(I18n.medium());

        return t;
    }

    private void resolvePalette() {
        AppSurfaces.refresh(this);mAppSuperDark=AppSurfaces.active(this);

        if (mDark) {
            mBg = sys("system_surface_container_dark", 0xFF211F26);

            mCard = sys("system_surface_container_high_dark", 0xFF2B2930);

            mText = sys("system_on_surface_dark", 0xFFE6E1E5);

            mTextSecondary = sys("system_on_surface_variant_dark", 0xFFCAC4D0);

            mAccent = sys("system_primary_dark", 0xFFD0BCFF);

            mOnAccent = sys("system_on_primary_dark", 0xFF381E72);
        } else {
            mBg = sys("system_surface_container_light", 0xFFF3EDF7);

            mCard = sys("system_surface_bright_light", 0xFFFEF7FF);

            mText = sys("system_on_surface_light", 0xFF1D1B20);

            mTextSecondary = sys("system_on_surface_variant_light", 0xFF49454F);

            mAccent = sys("system_primary_light", 0xFF6750A4);

            mOnAccent = sys("system_on_primary_light", 0xFFFFFFFF);
        }

        if(mAppSuperDark){mBg=0xff000000;mCard=0xff0b0b0b;}
    }

    private int sectionFamily(String icon){
        String page=getIntent().getStringExtra("page");FeaturePage f=feature(page);if(f!=null)page=f.group;

        return SectionColors.family(page,icon);
    }

    private int sectionColor(String icon){return SectionColors.background(sectionFamily(icon),mDark);}

    private int sectionInk(String icon){return SectionColors.ink(sectionFamily(icon));}

    private Drawable googleIcon(int color) throws android.content.pm.PackageManager.NameNotFoundException {
        return AppBrandIcons.load(this,GoogleFeedAds.PACKAGE,color);
    }

    private void googleNavigationIcon(LinearLayout group){
        try{((ImageView)((LinearLayout)group.getChildAt(group.getChildCount()-1)).getChildAt(0)).setImageDrawable(googleIcon(sectionInk("ic_ps_google_apps")));}catch(Exception missing){}
    }

    private void appNavigation(LinearLayout group,String title,String summary,String pkg,String fallback,final String page){
        navigation(group,title,summary,fallback,new Runnable(){public void run(){openPage(page);}});

        try{ImageView icon=(ImageView)((LinearLayout)group.getChildAt(group.getChildCount()-1)).getChildAt(0);

            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);icon.setImageDrawable(AppBrandIcons.load(this,pkg,sectionInk(fallback)));
        }catch(Exception missing){}
    }

    private final class OemSwitchTrack extends Drawable {
        private final Drawable original;

        private final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);

        private final android.graphics.RectF bar=new android.graphics.RectF();

        OemSwitchTrack(Drawable original){this.original=original;}

        @Override public boolean isStateful(){return true;}

        @Override protected boolean onStateChange(int[] state){invalidateSelf();return true;}

        @Override public int getIntrinsicWidth(){return original!=null?original.getIntrinsicWidth():dp(36);}

        @Override public int getIntrinsicHeight(){return original!=null?original.getIntrinsicHeight():dp(32);}

        @Override public boolean getPadding(android.graphics.Rect padding){return original!=null&&original.getPadding(padding);}

        @Override public void draw(android.graphics.Canvas canvas){
            boolean checked=false;for(int state:getState())if(state==android.R.attr.state_checked)checked=true;

            paint.setColor(checked?0xffff0000:mAppSuperDark?0xff1a1a1a:mDark?0xff49454f:0xffcac4d0);

            android.graphics.Rect bounds=getBounds();float half=dp(6);bar.set(bounds.left,bounds.exactCenterY()-half,bounds.right,bounds.exactCenterY()+half);

            canvas.drawRoundRect(bar,half,half,paint);
        }

        @Override public void setAlpha(int alpha){paint.setAlpha(alpha);invalidateSelf();}

        @Override public void setColorFilter(android.graphics.ColorFilter filter){}

        @Override public int getOpacity(){return android.graphics.PixelFormat.TRANSLUCENT;}
    }

    int switchTrackOff(){return mAppSuperDark?0xff1a1a1a:mDark?0xff49454f:0xffcac4d0;}

    private static boolean warns(String key){return StoreBlocker.UNLOCK_KEY.equals(key)||AutoDrive.KEY.equals(key);}
    private void tintSwitchTrack(String key,Switch sw){
        if(!warns(key)){SwitchStyle.apply(sw,mAccent,switchTrackOff(),mOnAccent,mTextSecondary);return;}

        sw.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{mOnAccent,mTextSecondary}));

        if(warns(key)){
            if(!(sw.getTrackDrawable() instanceof OemSwitchTrack)){sw.setTrackTintList(null);sw.setTrackDrawable(new OemSwitchTrack(sw.getTrackDrawable()));}

            sw.getTrackDrawable().setState(sw.getDrawableState());sw.invalidate();return;
        }

        sw.setTrackTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{mAccent,switchTrackOff()}));
    }

    private boolean searchComplex(String key){
        return key==null||key.isEmpty()||key.startsWith("pixelsuite_privacy")||key.equals(PrivacyLock.ENABLED_KEY)||key.equals(PrivacyLock.PROTECT_KEY)||key.equals(PrivacyLock.GRACE_KEY)||key.equals(DoNotAnnoy.KEY)||key.equals("pixelsuite_dna_watch")||key.equals(StoreBlocker.UNLOCK_KEY)||key.equals(OtaBlocker.KEY)||key.equals(OtaBlocker.RESET_KEY)||key.equals(MiscSystem.A11Y_KEY)||key.equals(WatchEsim.KEY)
                ||key.equals(Feature.FLASHLIGHT)||key.equals(Feature.VOLDOWN_CAMERA)||key.equals(VolumeCamera.KEY_ACTION)||key.equals(PowerHold.KEY)||key.equals(PowerHold.KEY_LOCKED);
    }
    private void loadSearchStates(){
        if(mSearchStatesLoading||(mSearchRootReady&&android.os.SystemClock.uptimeMillis()-mSearchStatesAt<2000))return;
        mSearchStatesLoading=true;mSearchStatesAt=android.os.SystemClock.uptimeMillis();
        IO.execute(()->{try{
            AppSearchIndex index=AppSearchIndex.load(getApplicationContext());java.util.Set<String> unique=new java.util.LinkedHashSet<String>();
            for(AppSearchIndex.Entry e:index.entries)if("TOGGLE".equals(e.kind)&&!e.key.isEmpty())unique.add(e.key);
            String[] keys=unique.toArray(new String[0]);java.util.List<String> stored=Root.run("settings list secure");
            final int[] values=stored==null?null:new int[keys.length];
            if(stored!=null){java.util.Map<String,String> selected=new java.util.HashMap<String,String>();for(String line:stored){int split=line.indexOf('=');if(split>0&&unique.contains(line.substring(0,split)))selected.put(line.substring(0,split),line.substring(split+1));}
                for(int i=0;i<keys.length;i++){String raw=selected.get(keys[i]);try{values[i]=Integer.parseInt(raw);}catch(Exception unset){values[i]=Feature.defaultFor(keys[i]);}
                    if(PrivacyLock.ENABLED_KEY.equals(keys[i]))values[i]=PrivacyLock.enabledValue(raw)?1:0;else if(PrivacyLock.PROTECT_KEY.equals(keys[i]))values[i]=PrivacyLock.onValue(raw)?1:0;
                    else if(PrivacyLock.GRACE_KEY.equals(keys[i]))values[i]=PrivacyLock.graceOn(raw)?1:0;
                    else if(MiscOptions.defaultOff(keys[i]))values[i]="1".equals(raw)?1:0;
                    else if(GboardMain.KEY.equals(keys[i]))try{values[i]=GboardMain.on(getContentResolver())?1:0;}catch(Throwable ignored){}
                }selected.clear();stored.clear();}
            mMain.post(()->{mSearchStatesLoading=false;if(isFinishing()||isDestroyed())return;mSearchRootReady=values!=null;
                if(values!=null)for(int i=0;i<keys.length;i++)sSwitchValues.put(keys[i],values[i]==1&&(!PatronAccess.protectedKey(keys[i])||PatronAccess.allowed(SettingsActivity.this,keys[i])));
                if(mSearch!=null)mSearch.palette();});
        }catch(Exception ignored){mMain.post(()->mSearchStatesLoading=false);}});
    }
    private void searchSaved(String key,boolean on){
        mUpdating=true;Switch original=mSwitches.get(key);if(original!=null&&original.isChecked()!=on)original.setChecked(on);mUpdating=false;
        if(mSearch!=null)mSearch.stateChanged(key);
    }

    private boolean mPanelTouch,mPanelEdge;private float mPanelX,mPanelY;
    @Override public boolean dispatchTouchEvent(android.view.MotionEvent e){
        int action=e.getActionMasked();
        if(action==android.view.MotionEvent.ACTION_DOWN){
            mPanelTouch=false;
            boolean card=mRestart!=null&&mRestart.whyOpen()&&!mRestart.whyOwns(e);
            boolean list=!card&&mLanguage!=null&&mLanguage.isOpen()&&!mLanguage.owns(e);
            if(card||list){mPanelTouch=true;mPanelX=e.getRawX();mPanelY=e.getRawY();mPanelEdge=PanelBack.atBackEdge(getWindow().getDecorView(),e);}
        }
        if(mPanelTouch){
            if(action==android.view.MotionEvent.ACTION_MOVE&&!mPanelEdge&&Math.hypot(e.getRawX()-mPanelX,e.getRawY()-mPanelY)>android.view.ViewConfiguration.get(this).getScaledTouchSlop())closePanels();
            else if(action==android.view.MotionEvent.ACTION_UP)closePanels();
            if(action==android.view.MotionEvent.ACTION_UP||action==android.view.MotionEvent.ACTION_CANCEL)mPanelTouch=false;
            return true;
        }
        return super.dispatchTouchEvent(e);
    }
    private void closePanels(){if(mRestart!=null&&mRestart.whyOpen())mRestart.closeWhy();else if(mLanguage!=null&&mLanguage.isOpen())mLanguage.close();}
    @Override public void onBackPressed(){if(PhoneStatus.back())return;if(mRestart!=null&&mRestart.back())return;if(mLanguage!=null&&mLanguage.back())return;if(mSearch!=null&&mSearch.back())return;if(mSearchPage!=null&&mSearchPage.back())return;super.onBackPressed();}

    private LanguagePill mLanguage;private static boolean sLanguageFade;
    private void languagePicked(final String code){
        I18n.pick(this,code);AppSearchIndex.forget();
        final android.content.Context app=getApplicationContext();
        new Thread(()->{final boolean ok=Root.run("settings put secure "+I18n.KEY+" "+code)!=null;if(!ok)mMain.post(()->AppToast.makeText(app,I18n.cs("Couldn't save the language"),0).show());},"pixelsuite-language").start();
        sLanguageFade=true;
        if(mAppRoot!=null)mAppRoot.animate().alpha(0f).setDuration(170).withEndAction(this::recreate).start();else recreate();
    }

    @Override public void onConfigurationChanged(Configuration c){
        super.onConfigurationChanged(c);
        if(PixelStack.arcadeShowing(this)){if(mPageScroll!=null)mPageScroll.requestApplyInsets();return;}
        recreate();
    }
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);if(mSearch!=null){out.putBoolean("search_open",mSearch.isOpen());out.putString("search_query",mSearch.query());}}
    @Override public void onWindowFocusChanged(boolean focus){
        super.onWindowFocusChanged(focus);
        if(mSearch==null)return;
        if(focus){fadeSearch(true);return;}
        mMain.post(()->{
            if(mSearch==null||hasWindowFocus())return;
            boolean authentication=mPrivacyGate!=null&&!mPrivacyGate.isOpen();
            fadeSearch(!authentication&&(mPageNavigation||!mPageResumed));
        });
    }
    private void fadeSearch(final boolean show){
        final View v=mSearch;if(v==null)return;
        v.animate().cancel();
        if(show){
            if(v.getVisibility()!=View.VISIBLE){v.setAlpha(0f);v.setVisibility(View.VISIBLE);}
            v.animate().alpha(1f).setDuration(220).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        }else{
            if(v.getVisibility()!=View.VISIBLE)return;
            v.animate().alpha(0f).setDuration(160).setInterpolator(new android.view.animation.AccelerateInterpolator()).withEndAction(()->{if(v.getAlpha()<0.01f)v.setVisibility(View.INVISIBLE);}).start();
        }
    }
    private void revealSearchAnchor(){
        String anchor=getIntent().getStringExtra("search_anchor");if(anchor==null||mPageScroll==null)return;getIntent().removeExtra("search_anchor");
        if(anchor.equals("@PatronAccount")){PatronAccount.open(this);return;}
        if(anchor.equals("@PatronPaper")){PatronPaper.open(this,0,null);return;}
        if(anchor.startsWith("@Join")){JoinBloom.open(this,null,anchor.length()==6?Math.max(0,Math.min(5,anchor.charAt(5)-48)):0);return;}
        if(anchor.equals("@EsimPurchase")){EsimPurchase.open(this);return;}
        View found=findSearchAnchor(mPageScroll,anchor);if(found==null&&mSwitches.containsKey(anchor))found=(View)mSwitches.get(anchor).getParent();if(found==null)return;
        revealView(found);
    }
    private void revealView(View found){
        if(found==null||mPageScroll==null)return;
        java.util.List<View> chain=new java.util.ArrayList<View>();
        for(View v=found;v!=null&&v!=mPageScroll;v=v.getParent() instanceof View?(View)v.getParent():null)chain.add(v);
        View row=chain.size()>=3?chain.get(chain.size()-3):found;
        final View hit=row;
        mPageScroll.postDelayed(()->{if(!hit.isAttachedToWindow())return;android.graphics.Rect bounds=new android.graphics.Rect();hit.getDrawingRect(bounds);mPageScroll.offsetDescendantRectToMyCoords(hit,bounds);
            mPageScroll.smoothScrollTo(0,Math.max(0,bounds.centerY()-mPageScroll.getHeight()/2));
            final android.graphics.drawable.GradientDrawable bg=new android.graphics.drawable.GradientDrawable();bg.setCornerRadius(dp(20));bg.setColor((mAccent&0xffffff)|0x40000000);bg.setStroke(dp(2),mAccent);
            hit.getOverlay().add(bg);bg.setBounds(0,0,hit.getWidth(),hit.getHeight());bg.setAlpha(0);
            android.animation.ValueAnimator pulse=android.animation.ValueAnimator.ofFloat(0,1,0.45f,1,0.45f,1,0);pulse.setStartDelay(250);pulse.setDuration(1600);pulse.addUpdateListener(v->bg.setAlpha(Math.round(255*(Float)v.getAnimatedValue())));pulse.addListener(new android.animation.AnimatorListenerAdapter(){public void onAnimationEnd(android.animation.Animator a){hit.getOverlay().remove(bg);}});pulse.start();
        },180);
    }
    private View findSearchAnchor(View root,String anchor){
        View found=findSearchAnchor(root,anchor,0);if(found!=null)return found;
        found=findSearchAnchor(root,anchor,1);return found!=null?found:findSearchAnchor(root,anchor,2);
    }
    private View findSearchAnchor(View v,String anchor,int pass){
        if(pass==0&&("search.anchor:"+anchor).equals(v.getTag()))return v;
        if(pass>0&&v instanceof TextView){String text=((TextView)v).getText().toString();String wanted=SettingsText.format(anchor).toString();if(pass==1?text.equals(wanted):!wanted.isEmpty()&&text.startsWith(wanted))return v;}
        if(v instanceof ViewGroup){ViewGroup group=(ViewGroup)v;for(int i=0;i<group.getChildCount();i++){View found=findSearchAnchor(group.getChildAt(i),anchor,pass);if(found!=null)return found;}}
        return null;
    }

    private void refreshAppSurfaces(){
        AppSurfaces.refresh(this);boolean now=AppSurfaces.active(this);if(now==mAppSuperDark)return;

        resolvePalette();styleWindow();if(mAppRoot!=null){mAppRoot.setBackgroundColor(mBg);if(mPageScroll!=null)mPageScroll.setBackgroundColor(mBg);AppSurfaces.invalidateTree(mAppRoot);}

        for(Map.Entry<String,Switch> entry:mSwitches.entrySet())tintSwitchTrack(entry.getKey(),entry.getValue());

        for(AlertDialog dialog:new java.util.ArrayList<AlertDialog>(mSettingsDialogs))if(dialog.isShowing())styleSettingsWindow(dialog.getWindow());

        if(mRestart!=null)mRestart.refreshPalette();if(mSearch!=null)mSearch.palette();
    }

    @SuppressWarnings("deprecation")

    private void styleWindow() {
        Window w = getWindow();

        w.setBackgroundDrawable(new ColorDrawable(mBg));

        w.setStatusBarColor(Color.TRANSPARENT);

        w.setNavigationBarColor(Color.TRANSPARENT);

        View decor = w.getDecorView();

        int flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN

                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;

        if (!mDark) {
            flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;

            flags |= 0x00000010;
        }

        decor.setSystemUiVisibility(flags); AppBars.page(this);
    }

    private int sys(String name, int fallback) {
        try {
            int id = getResources().getIdentifier(name, "color", "android");

            if (id != 0) return getResources().getColor(id, getTheme());
        } catch (Throwable ignored) { }

        return fallback;
    }

    private Drawable drawable(String name) {
        try {
            int id = getResources().getIdentifier(name, "drawable", getPackageName());

            if (id != 0) return getResources().getDrawable(id, getTheme());
        } catch (Throwable ignored) { }

        return null;
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable t) {
            return "";
        }
    }

    private int dp(float v) {
        return Math.round(v * mDp);
    }
}
