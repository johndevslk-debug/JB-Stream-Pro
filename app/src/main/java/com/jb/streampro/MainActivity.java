package com.jb.streampro;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.content.res.ColorStateList;
import android.view.*;
import android.widget.*;
import android.text.*;
import androidx.media3.common.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private LinearLayout root; private EditText portal,mac,search,direct;
    private ChannelHealthCheck healthScan;
    private PlayerLabBridgeService.Slot remoteHealthSlot;
    private final ArrayList<ChannelHealthCheck.Row> healthRows=new ArrayList<>();
    private final android.os.Handler playerQaUi=new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable playerQaTick=new Runnable(){@Override public void run(){observePlayerQa();}};

    private TextView status; private ListView list; private PlayerView video; private ExoPlayer player;
    private Button connect,savePortalButton,play,generateMacButton,copyMacButton,endpointButton,guideButton,addAllButton;
    private PortalClient client;
    private Spinner categories;
    private final List<String> categoryIds=new ArrayList<>();
    private final Set<String> favourites=new HashSet<>();
    private String favouriteScope="";
    private PortalClient.Channel selected;
    private boolean rebuildingCategories;
    private LinearLayout settings, pageHome, pageTv, pageOther, nav, toolbar;
    private TextView pageTitle, homeInfo, otherText, channelCount;
    private LinearLayout tvLanding, tvBrowse, tvBrowseTools;
    private Button backToTv;
    private Button fullscreenButton;
    private boolean tvBrowsing=false, television=false;
    private boolean tvDemo,introDeferred;
    private View firstTvTile;
    private Button remoteFavourite;
    private android.app.Dialog liveFullscreenDialog;
    private boolean startupPending=false, foreground=false;
    private boolean introPending=false,phoneLaunchAttempted=false;
    private WelcomeIntro welcomeIntro;
    private java.util.concurrent.atomic.AtomicBoolean catalogueCancel;
    private android.app.AlertDialog catalogueProgress;
    private java.io.File lastCatalogue,lastIntelligence;
    private static final int SAVE_INTELLIGENCE=813,SAVE_LAB=814;
    private java.io.File lastLab;
    private long labPlaybackStart,labBufferStart;private boolean labReady;
    private static final int SAVE_CATALOGUE=812;
    private android.app.Dialog startupDialog;
    private static final String AUTO_TAMIL="auto_tamil_fullscreen";
    private static final String AUTO_MOVIES="auto_tamil_movies";
    private int tvRequest=0;
    private String tvGroup="", requestedMovieGroup=null;
    private final Map<String,Button> tabs=new LinkedHashMap<>();
    private String screen="TV";
    private boolean favouritesOnly=false, compact=false, requestBusy=false;
    private boolean httpPlaybackAccepted=false;
    private int movieRequest=0;
    private MovieBrowse movieBrowse;
    private final ThreadPoolExecutor artworkWorker=new ThreadPoolExecutor(3,3,0L,TimeUnit.MILLISECONDS,new LinkedBlockingDeque<Runnable>(96));
    private final Map<String,List<java.lang.ref.WeakReference<ImageView>>> artworkPending=new HashMap<>();
    private final android.os.Handler artworkHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    private ArtworkStore artworkStore;
    private int artworkLoaded,artworkDiskHits,artworkFailures,artworkExternalHits;
    private final android.util.LruCache<String,android.graphics.Bitmap> artworkCache=new android.util.LruCache<String,android.graphics.Bitmap>((int)Math.min(32*1024*1024L,Math.max(12*1024*1024L,Runtime.getRuntime().maxMemory()/8))){@Override protected int sizeOf(String k,android.graphics.Bitmap b){return b.getByteCount();}};
    private Runnable movieBack;
    private Runnable showBack;
    private int showRequest=0;
    private String showResumeKey="";
    private android.app.Dialog movieDialog;
    private static final String HTTP_ACCEPTED="network_notice_accepted";
    private static final String SAVED_MAC="portal_mac";
    private static final String DEFAULT_PORTAL="";
    private Button activationRetry;
    private boolean tvLaunchAttempted=false;
    private final Set<String> hiddenGenres=new HashSet<>();
    private static final int BG=0xff000000,SURFACE=0xff111111,ALT=0xff1b1b1b,BORDER=0xff2a2a2a,ACCENT=0xff55a7ff,FG=0xfff3f6fb,MUTED=0xff91a1bd;
    private static final int TV_GOLD=0xffffce76,TV_RED=0xffe83b39;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final List<PortalClient.Channel> channels=new ArrayList<>(), filtered=new ArrayList<>();
    private ArrayAdapter<PortalClient.Channel> adapter;
    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int color,int stroke,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));if(stroke!=0)d.setStroke(dp(television&&stroke==ACCENT?3:1),stroke);return d;
    }
    private GradientDrawable tvGradient(int a,int b,int border,int radius,boolean focused){
        GradientDrawable d=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b});
        d.setCornerRadius(dp(radius));d.setStroke(dp(focused?3:1),border);return d;
    }
    private StateListDrawable cinematicShape(int start,int end,int accent){
        StateListDrawable s=new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused},tvGradient(start,end,accent,20,true));
        s.addState(new int[]{android.R.attr.state_pressed},tvGradient(start,end,accent,20,true));
        s.addState(new int[]{},tvGradient(start,end,0xff354253,20,false));return s;
    }
    private Button settingsGear,macSelector;
    private int focusGeneration;
    // Focus content explicitly, never the first focusable toolbar child by default.
    private void focusContent(View target){
        if(!television||target==null)return;
        final int generation=++focusGeneration;
        if(target.getId()==View.NO_ID)target.setId(View.generateViewId());
        if(settingsGear!=null)settingsGear.setNextFocusDownId(target.getId());
        if(macSelector!=null)macSelector.setNextFocusDownId(target.getId());
        target.requestFocus();
        target.post(()->{
            if(generation!=focusGeneration||!target.isShown()||!target.isEnabled())return;
            View current=getCurrentFocus();
            if(current==null||current==settingsGear||current==macSelector||!current.isShown())target.requestFocus();
        });
    }
    private View firstContentControl(View view){
        if(view==null||view.getVisibility()!=View.VISIBLE||!view.isEnabled())return null;
        if(view instanceof Button||view instanceof android.widget.AbsListView||view.isClickable()&&view.isFocusable()&&!(view instanceof EditText))return view;
        if(view instanceof android.view.ViewGroup){android.view.ViewGroup group=(android.view.ViewGroup)view;for(int i=0;i<group.getChildCount();i++){View found=firstContentControl(group.getChildAt(i));if(found!=null)return found;}}
        return null;
    }
    private void focusFirstContent(View container){if(television)focusContent(firstContentControl(container));}
    private void parkMenuFocus(){
        if(!television)return;View tab=tabs.get(screen);if(tab!=null&&tab.isShown())focusContent(tab);
    }
    private void tvFocus(View view){
        view.setFocusable(true);view.setClickable(true);
        view.setOnFocusChangeListener((v,focused)->{
            v.animate().cancel();v.animate().scaleX(focused?1.035f:1f).scaleY(focused?1.035f:1f).setDuration(130).start();
            v.setElevation(dp(focused?8:0));
        });
    }
    private StateListDrawable focusShape(int color,int radius){
        StateListDrawable s=new StateListDrawable();s.addState(new int[]{android.R.attr.state_focused},shape(television?0xff28496b:ALT,ACCENT,radius));s.addState(new int[]{android.R.attr.state_pressed},shape(0xff303030,ACCENT,radius));s.addState(new int[]{},shape(color,BORDER,radius));return s;
    }
    private TextView text(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(FG);return t;}
    private TextView heading(String s,int size){TextView t=text(s,size);t.setTypeface(null,Typeface.BOLD);return t;}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
    private LinearLayout card(LinearLayout parent){
        LinearLayout l=column();l.setPadding(dp(14),dp(12),dp(14),dp(12));l.setBackground(shape(SURFACE,BORDER,20));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,0,0,dp(12));parent.addView(l,lp);return l;
    }
    private EditText input(String hint){EditText e=new EditText(this);e.setHint(hint);e.setSingleLine(true);e.setTextSize(television?17:15);e.setTextColor(FG);e.setHintTextColor(MUTED);e.setPadding(dp(12),dp(9),dp(12),dp(9));e.setBackground(focusShape(SURFACE,12));e.setMinHeight(dp(48));return e;}
    private Button button(String title){Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextColor(FG);b.setTextSize(television?16:13);b.setFocusable(true);b.setMinHeight(dp(television?48:44));b.setMinimumHeight(dp(44));b.setPadding(dp(10),dp(6),dp(10),dp(6));b.setBackground(focusShape(SURFACE,12));return b;}
    private void primary(Button b){b.setTextColor(BG);b.setBackgroundTintList(ColorStateList.valueOf(ACCENT));}
    private void add(LinearLayout parent,View child){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(4),0,dp(4));parent.addView(child,lp);}
    private void action(LinearLayout p,String label,Runnable run){Button b=button(label);add(p,b);b.setOnClickListener(v->run.run());}
    private ScrollView scroller(LinearLayout parent,LinearLayout contents){ScrollView s=new ScrollView(this);s.setFillViewport(true);parent.addView(s,new LinearLayout.LayoutParams(-1,-1));s.addView(contents,new ScrollView.LayoutParams(-1,-2));return s;}
    @Override protected void attachBaseContext(android.content.Context base){super.attachBaseContext(TvDemo.wrap(base));}
    @Override public void onCreate(Bundle state){super.onCreate(state);
        boolean realTv=TvDemo.television(this);
        tvDemo=!realTv&&TvDemo.enabled(this);
        television=realTv||tvDemo;
        if(realTv)setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        else if(tvDemo)setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        if(tvDemo&&android.os.Build.VERSION.SDK_INT>=28){WindowManager.LayoutParams window=getWindow().getAttributes();window.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;getWindow().setAttributes(window);}
        httpPlaybackAccepted=getPreferences(MODE_PRIVATE).getBoolean(HTTP_ACCEPTED,false);
        compact=getPreferences(MODE_PRIVATE).getBoolean("compact",false);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        root=column();final int horizontal=television?32:14, vertical=television?16:8;root.setPadding(dp(horizontal),dp(vertical),dp(horizontal),dp(vertical));root.setOnApplyWindowInsetsListener((v,insets)->{int[] margin=demoMargin();v.setPadding(dp(horizontal)+Math.max(0,insets.getSystemWindowInsetLeft()-margin[0]),dp(vertical)+Math.max(0,insets.getSystemWindowInsetTop()-margin[1]),dp(horizontal)+Math.max(0,insets.getSystemWindowInsetRight()-margin[0]),dp(vertical)+Math.max(0,insets.getSystemWindowInsetBottom()-margin[1]));return insets;});if(television)root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff281014,0xff101014,0xff050507}));else root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff161322,0xff0b0d14,0xff06070b}));if(tvDemo){setContentView(demoHost(root));immersive();}else setContentView(root);
        toolbar=new LinearLayout(this);toolbar.setGravity(Gravity.CENTER_VERTICAL);root.addView(toolbar);
        pageTitle=heading("JB Stream Pro",television?28:24);pageTitle.setTextColor(0xfff5f5f5);if(!television){pageTitle.setMaxLines(2);pageTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);if(android.os.Build.VERSION.SDK_INT>=26)pageTitle.setAutoSizeTextTypeUniformWithConfiguration(16,24,1,android.util.TypedValue.COMPLEX_UNIT_SP);}toolbar.addView(pageTitle,new LinearLayout.LayoutParams(0,-2,1));
        if(television){TextView edition=text("தமிழ்  •  நம் பொழுதுபோக்கு",13);edition.setTextColor(0xffffd28c);edition.setPadding(dp(10),0,dp(18),0);toolbar.addView(edition);}
        macSelector=button("MAC ID ▾");macSelector.setSingleLine(true);macSelector.setTextSize(television?14:11);macSelector.setContentDescription("Select saved MAC ID");macSelector.setBackground(cinematicShape(0xff283a45,0xff162029,TV_GOLD));toolbar.addView(macSelector,new LinearLayout.LayoutParams(dp(television?235:76),dp(46)));macSelector.setOnClickListener(v->showMacProfiles());
        Button gear=button("⚙");settingsGear=gear;if(!television){gear.setTextSize(22);gear.setBackground(cinematicShape(0xff312538,0xff181522,TV_GOLD));}gear.setContentDescription("Settings");if(television){gear.setTextSize(24);gear.setSingleLine(true);gear.setBackground(cinemaDashboardShape(0xff292333,0xff171217));}toolbar.addView(gear,new LinearLayout.LayoutParams(dp(television?56:50),dp(46)));gear.setOnClickListener(v->showPage("Settings"));
        status=text("Connect your authorized portal to start watching.",12);status.setTextColor(MUTED);add(root,status);
        status.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){status.setVisibility(s.length()==0?View.GONE:View.VISIBLE);}public void afterTextChanged(Editable e){}});
        FrameLayout pages=new FrameLayout(this);root.addView(pages,new LinearLayout.LayoutParams(-1,0,1));
        pageHome=column();pageTv=column();pageOther=column();
        for(LinearLayout pg:new LinearLayout[]{pageHome,pageTv,pageOther})pages.addView(pg,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout home=column();scroller(pageHome,home);
        LinearLayout account=card(home);account.addView(heading("Application status",20));homeInfo=text("Not connected",14);homeInfo.setTextColor(MUTED);add(account,homeInfo);
        action(account,"Reload saved portal",()->reloadSavedPortal());
        LinearLayout shortcuts=card(home);shortcuts.addView(heading("Browse",20));
        action(shortcuts,"Live TV",()->showPage("TV"));action(shortcuts,"Movies & Series",()->showPage("Movies"));action(shortcuts,"Favorite",()->showPage("Favorite"));
        LinearLayout recent=card(home);recent.addView(heading("Recent TV",19));action(recent,"Open last selected channel",()->{if(selected!=null){showPage("TV");resolve(selected);}else showPage("TV");});
        LinearLayout movie=card(home);movie.addView(heading("Recent Movies",19));TextView empty=text("Movie history is not available in this build.",13);empty.setTextColor(MUTED);movie.addView(empty);
        tvLanding=column();pageTv.addView(tvLanding,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout landingBody=column();scroller(tvLanding,landingBody);
        if(television){
            TextView welcome=heading("வணக்கம்!  நம் தமிழ் உலகம்",21);welcome.setTextColor(0xffffd28c);add(landingBody,welcome);
            TextView eyebrow=text("எங்கிருந்தாலும், தமிழ் நம்முடன்  •  Tamil, wherever you are",12);eyebrow.setTextColor(0xffc6d3e6);add(landingBody,eyebrow);
        }else{
            TextView welcome=heading("வணக்கம்! நம் தமிழ் உலகம்",20);welcome.setTextColor(TV_GOLD);add(landingBody,welcome);
            TextView eyebrow=text("எங்கிருந்தாலும், தமிழ் நம்முடன்",13);eyebrow.setTextColor(0xffd8cbd8);add(landingBody,eyebrow);
        }
        if(television){
            add(landingBody,heading("பிரபல தொலைக்காட்சிகள் / TV packages",18));
            addPackageRow(landingBody,new String[]{"sun","vijay","zee","colors"},new int[]{0xff9b421e,0xff8e2938,0xff60318f,0xff83345d});
            addPackageRow(landingBody,new String[]{"jaya","raj","kalaignar","ibc"},new int[]{0xff18614b,0xff254d87,0xff76521e,0xff176674});
            add(landingBody,heading("தமிழ் உலகம் / Quick access",18));
            addPackageRow(landingBody,new String[]{"music","news","cinema","comedy"},new int[]{0xff176c71,0xff284b83,0xff75501d,0xff81344a});
            addPackageRow(landingBody,new String[]{"canada","devotional","sports","tamil"},new int[]{0xff873545,0xff756020,0xff23634c,0xff4b377c});
        }else{
            add(landingBody,heading("நேரலை / Live TV",18));
            addTvTiles(landingBody,new String[]{"தமிழ்\nTamil TV","⚽\nSports"},new String[]{"Tamil","Sports"},false);
        }
        organizeButton=button("Automatic shortcuts");add(landingBody,organizeButton);organizeButton.setOnClickListener(v->showPage(SHORTCUTS));
        Button showsShortcut=movieTile("தமிழ் நிகழ்ச்சிகள் / TV Shows","Super Singer • Reality • Series");add(landingBody,showsShortcut);showsShortcut.setOnClickListener(v->showPage("Shows"));
        add(landingBody,heading("திரைப்படங்கள் / Movies",television?19:18));
        addTvTiles(landingBody,new String[]{"தமிழ் Movies"},new String[]{"tamil"},true);
        if(television){LinearLayout extra=new LinearLayout(this);landingBody.addView(extra,new LinearLayout.LayoutParams(-1,-2));for(String label:new String[]{"All selected channels","All Sports"}){Button item=button(label);LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,dp(48),1);p.setMargins(dp(4),dp(4),dp(4),dp(4));extra.addView(item,p);item.setOnClickListener(v->openTvBrowse("English TV".equals(label)?"English":"All Sports".equals(label)?"Sports":""));}}else{Button pullCatalogue=button("Pull Tamil channels & movies  /  பட்டியல்");add(landingBody,pullCatalogue);pullCatalogue.setOnClickListener(v->startCatalogueExport());Button intelligence=button("Pull Server Intelligence (JSON)");add(landingBody,intelligence);intelligence.setOnClickListener(v->startIntelligence());Button lab=button("JB Intelligence Lab");add(landingBody,lab);lab.setOnClickListener(v->showLab());}
        tvBrowse=column();pageTv.addView(tvBrowse,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout searchActions=new LinearLayout(this);searchActions.setGravity(Gravity.CENTER_VERTICAL);tvBrowse.addView(searchActions,new LinearLayout.LayoutParams(-1,-2));
        backToTv=button("‹ Categories");backToTv.setContentDescription("Back to TV categories");searchActions.addView(backToTv,new LinearLayout.LayoutParams(-2,dp(44)));backToTv.setOnClickListener(v->showPage(pearlLiveOrigin));
        channelCount=text("Channels",13);channelCount.setTextColor(MUTED);channelCount.setGravity(Gravity.CENTER_VERTICAL);channelCount.setPadding(dp(9),0,dp(5),0);searchActions.addView(channelCount,new LinearLayout.LayoutParams(0,-1,1));
        addAllButton=button("★ Add all");searchActions.addView(addAllButton,new LinearLayout.LayoutParams(-2,dp(44)));addAllButton.setVisibility(View.GONE);addAllButton.setOnClickListener(v->addSearchFavourites());
        if(television){remoteFavourite=button("★ Favourite selected");searchActions.addView(remoteFavourite,new LinearLayout.LayoutParams(-2,dp(44)));remoteFavourite.setOnClickListener(v->{int pos=list.getSelectedItemPosition();if(pos>=0&&pos<filtered.size())toggleFavourite(filtered.get(pos));else if(selected!=null)toggleFavourite(selected);else status.setText("Highlight a channel first.");});}
        tvBrowseTools=new LinearLayout(this);tvBrowseTools.setGravity(Gravity.CENTER_VERTICAL);tvBrowse.addView(tvBrowseTools);
        categories=new Spinner(this);categories.setBackground(focusShape(SURFACE,12));tvBrowseTools.addView(categories,new LinearLayout.LayoutParams(0,dp(44),1));
        guideButton=button("EPG");guideButton.setEnabled(false);tvBrowseTools.addView(guideButton,new LinearLayout.LayoutParams(dp(72),dp(44)));guideButton.setOnClickListener(v->showGuide());
        fullscreenButton=button("⛶");fullscreenButton.setContentDescription("Fullscreen player");tvBrowseTools.addView(fullscreenButton,new LinearLayout.LayoutParams(dp(50),dp(44)));fullscreenButton.setOnClickListener(v->fullScreen());
        guideButton.setVisibility(View.GONE);fullscreenButton.setVisibility(View.GONE);
        search=input("Search channels");search.setVisibility(View.GONE);add(tvBrowse,search);
        LinearLayout content=new LinearLayout(this);boolean wide=television||getResources().getConfiguration().screenWidthDp>=600;content.setOrientation(wide?0:1);tvBrowse.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        list=new ListView(this);list.setFocusable(true);if(television){list.setDrawSelectorOnTop(true);list.setSelector(shape(0x2255a7ff,ACCENT,8));list.setItemsCanFocus(false);list.setVerticalScrollBarEnabled(true);}list.setDivider(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));list.setDividerHeight(dp(6));
        adapter=new ArrayAdapter<PortalClient.Channel>(this,android.R.layout.simple_list_item_1,filtered){
            @Override public View getView(int position,View convertView,android.view.ViewGroup parent){
                ChannelRow row=convertView instanceof ChannelRow?(ChannelRow)convertView:new ChannelRow();
                PortalClient.Channel c=getItem(position);row.bind(c);return row;
            }
        };list.setAdapter(adapter);
        video=new PlayerView(this);video.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);video.setUseController(true);video.setVisibility(View.GONE);
        if(television){content.addView(list,new LinearLayout.LayoutParams(0,-1,3));LinearLayout preview=column();preview.setPadding(dp(12),dp(4),0,0);content.addView(preview,new LinearLayout.LayoutParams(0,-1,2));FrameLayout frame=new FrameLayout(this){@Override protected void onMeasure(int w,int h){int width=View.MeasureSpec.getSize(w);super.onMeasure(w,View.MeasureSpec.makeMeasureSpec(Math.round(width*9f/16f),View.MeasureSpec.EXACTLY));}};frame.setBackgroundColor(0xff101a2b);preview.addView(frame,new LinearLayout.LayoutParams(-1,-2));TextView hint=heading("OK: preview  •  OK again: full screen",15);hint.setGravity(Gravity.CENTER);frame.addView(hint,new FrameLayout.LayoutParams(-1,-1));frame.addView(video,new FrameLayout.LayoutParams(-1,-1));}else if(wide){content.addView(list,new LinearLayout.LayoutParams(0,-1,1));content.addView(video,new LinearLayout.LayoutParams(0,-1,2));}
        else{content.addView(video,new LinearLayout.LayoutParams(-1,dp(200)));content.addView(list,new LinearLayout.LayoutParams(-1,0,1));}
        list.setOnItemClickListener((p,v,pos,id)->{
            if(requestBusy||pos<0||pos>=filtered.size())return;
            PortalClient.Channel choice=filtered.get(pos);
            if(television && selected!=null && key(selected).equals(key(choice)) &&
                video.isShown() && player!=null && player.getPlaybackState()!=Player.STATE_IDLE &&
                player.getPlaybackState()!=Player.STATE_ENDED){
                openTvFullscreen();
            }else resolve(choice,false,television);
        });
        list.setOnItemLongClickListener((p,v,pos,id)->{toggleFavourite(filtered.get(pos));return true;});
        if(television)list.setOnKeyListener((v,key,event)->{if(event.getAction()==KeyEvent.ACTION_UP&&(key==KeyEvent.KEYCODE_MENU||key==KeyEvent.KEYCODE_BOOKMARK)){
            int pos=list.getSelectedItemPosition();if(pos>=0&&pos<filtered.size()){toggleFavourite(filtered.get(pos));return true;}}return false;});
        categories.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onItemSelected(android.widget.AdapterView<?> p,View v,int pos,long id){if(!rebuildingCategories)filter();}
            public void onNothingSelected(android.widget.AdapterView<?> p){}
        });
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){} public void onTextChanged(CharSequence s,int a,int b,int c){filter();} public void afterTextChanged(Editable e){}});
        // Persistent portal form is reattached to the Portals page when opened.
        settings=column();settings.setPadding(dp(4),dp(4),dp(4),dp(4));
        portal=input("Provider portal URL");portal.setInputType(17);String storedPortal=getPreferences(MODE_PRIVATE).getString("portal_url",DEFAULT_PORTAL);portal.setText(storedPortal);add(settings,portal);
        endpointButton=button("Choose provider-approved API path");add(settings,endpointButton);endpointButton.setOnClickListener(v->chooseEndpoint());
        mac=input("Provider-assigned MAC address");mac.setInputType(129);mac.setSaveEnabled(false);add(settings,mac);autoColons(mac);
        String saved=getPreferences(MODE_PRIVATE).getString(SAVED_MAC,getPreferences(MODE_PRIVATE).getString("generated_virtual_mac",""));if(!saved.isEmpty())mac.setText(saved);
        LinearLayout macActions=new LinearLayout(this);settings.addView(macActions);
        generateMacButton=button("Generate MAC");macActions.addView(generateMacButton,new LinearLayout.LayoutParams(0,-2,1));generateMacButton.setOnClickListener(v->generateVirtualMac());
        copyMacButton=button("Copy MAC");macActions.addView(copyMacButton,new LinearLayout.LayoutParams(0,-2,1));copyMacButton.setOnClickListener(v->copyVirtualMac());
        savePortalButton=button("Save configuration");add(settings,savePortalButton);savePortalButton.setOnClickListener(v->saveConfiguration(false));
        connect=button("Save & connect");primary(connect);add(settings,connect);connect.setOnClickListener(v->connect());
        direct=input("Authorized HTTP / HTTPS stream URL");direct.setInputType(17);direct.setSaveEnabled(false);add(settings,direct);
        play=button("Play direct stream");add(settings,play);play.setOnClickListener(v->{try{String url=PortalClient.validateStream(direct.getText().toString());showPage("TV");openTvBrowse("");startPlayback(url,"Direct stream");}catch(Exception e){status.setText("Enter a valid HTTP or HTTPS stream URL.");}});
        nav=new LinearLayout(this);nav.setGravity(Gravity.CENTER);nav.setPadding(0,dp(4),0,0);root.addView(nav,new LinearLayout.LayoutParams(-1,dp(64)));
        String[] labels={"Home","TV","Movies","Shows","Favorite"};
        String[] symbols={"⌂","▣","▶","♪","☆"};
        for(int i=0;i<labels.length;i++){final String label=labels[i];Button b=button(symbols[i]+"\n"+("Favorite".equals(label)?"Favourite":label));b.setTextSize(television?16:14);b.setPadding(0,0,0,0);if(television){b.setText(new String[]{"முகப்பு\nHome","நேரலை\nLive TV","திரைப்படங்கள்\nMovies","நிகழ்ச்சிகள்\nShows","விருப்பங்கள்\nFavourites"}[i]);b.setGravity(Gravity.CENTER);b.setSingleLine(false);b.setMaxLines(2);b.setHorizontallyScrolling(false);b.setTextSize(13);b.setBackground(cinemaDashboardShape(0xff26191d,0xff151217));if(android.os.Build.VERSION.SDK_INT>=26)b.setAutoSizeTextTypeUniformWithConfiguration(10,14,1,android.util.TypedValue.COMPLEX_UNIT_SP);}else{b.setTextSize(13);b.setMaxLines(2);b.setBackground(cinematicShape(0xff242337,0xff13131e,TV_GOLD));}b.setContentDescription(label);nav.addView(b,new LinearLayout.LayoutParams(0,-1,1));tabs.put(label,b);b.setOnClickListener(v->showPage("Movies".equals(label)?"MovieHub":"Shows".equals(label)?"ShowsHub":label));}
        rebuildCategories();
        if(television){
            if(!tvDemo)prepareTvIdentity();
            refreshMacSelector();
            showPage(tvDemo||httpPlaybackAccepted&&validMac(getPreferences(MODE_PRIVATE).getString(SAVED_MAC,""))?"Home":(portal.getText().toString().trim().isEmpty()?"Portals":"Activation"));
        }else{refreshMacSelector();showPage("Home");}
        introPending=(state==null||state.getBoolean("intro_due"))&&getPreferences(MODE_PRIVATE).getBoolean("tiger_intro",true);
        // Demo Mode started in portrait is recreated in landscape; keep the intro for that screen.
        if(waitingForLandscape()){introDeferred=introPending;introPending=false;}
        if(!television&&!getPreferences(MODE_PRIVATE).contains(SAVED_MAC))status.setText("First setup: open Settings → Portal Configuration.");
    }
    @Override protected void onSaveInstanceState(Bundle out){super.onSaveInstanceState(out);if(introDeferred)out.putBoolean("intro_due",true);}
    private boolean waitingForLandscape(){return tvDemo&&getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_PORTRAIT&&!isInMultiWindowMode();}
    /** Black surround with the television canvas centred inside it. */
    private View demoHost(View content){
        final boolean full=TvDemo.fullScreen(this);
        FrameLayout host=new FrameLayout(this){@Override protected void onMeasure(int w,int h){
            int width=View.MeasureSpec.getSize(w),height=View.MeasureSpec.getSize(h);int[] box=TvDemo.box(width,height,full);
            View child=getChildAt(0);FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)child.getLayoutParams();lp.width=box[0];lp.height=box[1];
            super.onMeasure(w,h);
        }};
        host.setBackgroundColor(Color.BLACK);host.addView(content,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));return host;
    }
    private int[] demoMargin(){
        if(!tvDemo)return new int[]{0,0};
        int[] screen=TvDemo.display(this),box=TvDemo.box(screen[0],screen[1],TvDemo.fullScreen(this));
        return new int[]{(screen[0]-box[0])/2,(screen[1]-box[1])/2};
    }
    private int uiWidthPx(){
        int width=getResources().getDisplayMetrics().widthPixels;
        if(!tvDemo)return width;
        int[] screen=TvDemo.display(this);return Math.min(width,TvDemo.box(screen[0],screen[1],TvDemo.fullScreen(this))[0]);
    }
    private void immersive(){
        View decor=getWindow().getDecorView();
        if(android.os.Build.VERSION.SDK_INT>=30){
            getWindow().setDecorFitsSystemWindows(false);
            android.view.WindowInsetsController bars=decor.getWindowInsetsController();
            if(bars!=null){bars.hide(android.view.WindowInsets.Type.systemBars());bars.setSystemBarsBehavior(android.view.WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);}
        }else decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
    }
    @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);if(focused&&tvDemo)immersive();}
    /** A phone has no remote: give TV players a Back button that shows with the controls. */
    private View demoPlayer(PlayerView full,android.app.Dialog dialog,boolean live){
        if(!tvDemo)return full;
        FrameLayout frame=new FrameLayout(this);frame.addView(full,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout bar=new LinearLayout(this);
        Button close=button("‹ Back");studioButton(close,false);close.setOnClickListener(v->dialog.dismiss());bar.addView(close,new LinearLayout.LayoutParams(-2,dp(48)));
        if(live)for(int step:new int[]{-1,1}){
            Button channel=button(step<0?"Previous channel":"Next channel");studioButton(channel,false);channel.setOnClickListener(v->switchChannel(step));
            LinearLayout.LayoutParams next=new LinearLayout.LayoutParams(-2,dp(48));next.setMargins(dp(10),0,0,0);bar.addView(channel,next);
        }
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START);lp.setMargins(dp(32),dp(20),0,0);frame.addView(bar,lp);
        full.setControllerVisibilityListener((PlayerView.ControllerVisibilityListener)visibility->bar.setVisibility(visibility));
        return frame;
    }
    /** Rebuild the screen in the other interface; the saved portal reconnects on start. */
    private void applyDemo(String key,boolean on){
        getSharedPreferences(TvDemo.PREFS,0).edit().putBoolean(key,on).commit();
        if(TvDemo.ENABLED.equals(key)&&!on)setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        recreate();
    }
    private void demoSettings(LinearLayout c){
        if(TvDemo.television(this))return;
        Switch demo=new Switch(this);demo.setText("TV Demo Mode");demo.setTextColor(FG);demo.setChecked(TvDemo.enabled(this));add(c,demo);
        demo.setOnCheckedChangeListener((v,on)->applyDemo(TvDemo.ENABLED,on));
        RadioGroup display=new RadioGroup(this);display.setOrientation(RadioGroup.HORIZONTAL);
        boolean full=TvDemo.fullScreen(this);
        for(String label:new String[]{"TV Original (16:9)","Full Screen"}){
            android.widget.RadioButton option=new android.widget.RadioButton(this);option.setId(View.generateViewId());option.setText(label);option.setTextColor(FG);
            display.addView(option,new RadioGroup.LayoutParams(0,-2,1));option.setChecked("Full Screen".equals(label)==full);
            option.setOnClickListener(v->{boolean choice="Full Screen".equals(label);if(choice==TvDemo.fullScreen(this))return;if(TvDemo.enabled(this))applyDemo(TvDemo.FULL,choice);else getSharedPreferences(TvDemo.PREFS,0).edit().putBoolean(TvDemo.FULL,choice).apply();});
        }
        add(c,display);
        TextView note=text("Shows the Google TV screens in landscape on this phone. Turn off to return to the phone screens. Screen recording works on menus; protected video is not changed.",13);note.setTextColor(MUTED);add(c,note);
    }
    private String newLocalMac(){
        byte[] bytes=new byte[5];new java.security.SecureRandom().nextBytes(bytes);
        StringBuilder id=new StringBuilder("02");for(byte b:bytes)id.append(String.format(Locale.ROOT,":%02X",b&255));return id.toString();
    }
    private boolean validMac(String id){return id!=null&&id.matches("(?:[0-9A-F]{2}:){5}[0-9A-F]{2}");}
    private String profileKey(String url){try{return "mac_profiles_"+scope(url,"");}catch(Exception e){return "mac_profiles_"+url;}}
    private java.util.Set<String> savedProfiles(String url){
        Set<String> ids=new java.util.TreeSet<>();for(String id:getPreferences(MODE_PRIVATE).getStringSet(profileKey(url),Collections.emptySet()))if(validMac(id))ids.add(id);
        return ids;
    }
    private boolean persistProfile(String url,String id){
        android.content.SharedPreferences prefs=getPreferences(MODE_PRIVATE);
        String oldUrl=prefs.getString("portal_url",DEFAULT_PORTAL),oldId=prefs.getString(SAVED_MAC,"");
        Set<String> ids=savedProfiles(url);
        android.content.SharedPreferences.Editor edit=prefs.edit();
        if(validMac(oldId)){if(oldUrl.equals(url))ids.add(oldId);else{Set<String> old=savedProfiles(oldUrl);old.add(oldId);edit.putStringSet(profileKey(oldUrl),old);}}
        ids.add(id);
        return edit.putString("portal_url",url).putString(SAVED_MAC,id).putStringSet(profileKey(url),ids).commit();
    }
    private void refreshMacSelector(){
        if(macSelector==null)return;
        String id=getPreferences(MODE_PRIVATE).getString(SAVED_MAC,"");
        macSelector.setText(validMac(id)?(television&&!tvDemo?"MAC "+id+" ▾":"MAC ▾"):"MAC ID ▾");
        macSelector.setContentDescription(validMac(id)?(tvDemo?"Select MAC ID":"Select MAC ID. Active "+id):"Add or select authorized MAC ID");
    }
    private void showMacProfiles(){
        if(requestBusy||catalogueCancel!=null)return;
        String url=getPreferences(MODE_PRIVATE).getString("portal_url",DEFAULT_PORTAL);
        String current=getPreferences(MODE_PRIVATE).getString(SAVED_MAC,"");
        Set<String> saved=savedProfiles(url);if(validMac(current))saved.add(current);
        List<String> ids=new ArrayList<>(saved);if(ids.remove(current))ids.add(0,current);
        List<String> labels=new ArrayList<>();for(String id:ids)labels.add(id+(id.equals(current)?"   • Active":""));
        labels.add("+ Add provider-assigned MAC");
        new android.app.AlertDialog.Builder(this).setTitle("Select MAC ID")
            .setItems(labels.toArray(new String[0]),(d,which)->{if(which==ids.size())addMacProfile(url);else selectMacProfile(url,ids.get(which));})
            .setNegativeButton("Cancel",null).show();
    }
    private void addMacProfile(String url){
        EditText entry=input("XX:XX:XX:XX:XX:XX");autoColons(entry);entry.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this).setTitle("Add authorized MAC ID").setMessage("Enter an identifier assigned to you by your provider. It is saved only on this device.").setView(entry).setNegativeButton("Cancel",null).setPositiveButton("Save & connect",null).create();
        dialog.setOnShowListener(d->dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{String id=entry.getText().toString().trim().toUpperCase(Locale.ROOT);if(!validMac(id)){entry.setError("Use six pairs of hexadecimal digits separated by colons");return;}dialog.dismiss();selectMacProfile(url,id);}));
        dialog.show();
    }
    /** Picks up renewals, suspensions and MAC changes without interrupting playback on network errors. */
    private void refreshLicence(){
        if(tvDemo||!Activation.configured(this))return;
        final android.content.Context app=getApplicationContext();
        new Thread(()->{
            try{Activation.sync(app);}catch(Exception ignored){}
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing())return;
                if(!Activation.allowed(app)){startActivity(new android.content.Intent(this,LicenceActivity.class));finish();}
                else refreshMacSelector();
            });
        }).start();
    }
    private void autoColons(EditText field){
        field.addTextChangedListener(new android.text.TextWatcher(){
            private boolean editing;
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void onTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(android.text.Editable s){
                if(editing)return;
                String next=Protocol.formatMac(s.toString());
                if(next.equals(s.toString()))return;
                editing=true;s.replace(0,s.length(),next);editing=false;
            }
        });
    }
    private void selectMacProfile(String url,String id){
        if(requestBusy||catalogueCancel!=null||!validMac(id))return;
        if(client!=null&&id.equals(getPreferences(MODE_PRIVATE).getString(SAVED_MAC,""))){status.setText("Selected MAC already active.");return;}
        startupPending=false;portal.setText(url);mac.setText(id);saveConfiguration(true);
    }
    private void prepareTvIdentity(){
        android.content.SharedPreferences prefs=getPreferences(MODE_PRIVATE);
        String saved=prefs.getString(SAVED_MAC,"").trim().toUpperCase(Locale.ROOT);
        String url=prefs.getString("portal_url",DEFAULT_PORTAL);
        
        if(validMac(saved)){if(!persistProfile(url,saved)){status.setText("Could not save device identity. Please check storage.");return;}}
        else if(!prefs.edit().putString("portal_url",url).remove(SAVED_MAC).commit()){status.setText("Could not save portal configuration.");return;}
        portal.setText(url);mac.setText(validMac(saved)?saved:"");
    }
    private void renderActivation(LinearLayout body){
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);body.addView(row,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout left=column();left.setPadding(dp(12),dp(12),dp(18),dp(12));row.addView(left,new LinearLayout.LayoutParams(0,-2,1));
        TextView tag=text("JB STREAM PRO  /  GOOGLE TV",12);tag.setTextColor(ACCENT);add(left,tag);
        add(left,heading("வணக்கம்!  Welcome",28));
        TextView greeting=text("எங்கிருந்தாலும், தமிழ் நம்முடன்",16);greeting.setTextColor(0xffffd28c);add(left,greeting);
        add(left,text("உங்கள் கணக்கைச் செயல்படுத்துங்கள்",18));add(left,text("Activate your TV with your provider",13));
        TextView steps=text("1. Open MAC ID at the top and enter your provider-assigned MAC.\n2. Ask your provider to activate it if necessary.\n3. Select Check connection.",15);steps.setTextColor(MUTED);add(left,steps);
        activationRetry=button(httpPlaybackAccepted?"Check connection":"Accept & check connection");primary(activationRetry);add(left,activationRetry);
        activationRetry.setEnabled(!requestBusy);activationRetry.setOnClickListener(v->{if(requestBusy)return;startupPending=getPreferences(MODE_PRIVATE).getBoolean(AUTO_TAMIL,false)||getPreferences(MODE_PRIVATE).getBoolean(AUTO_MOVIES,false);reloadSavedPortal();});
        action(left,"Select or add MAC ID",()->showMacProfiles());
        action(left,"Advanced portal settings",()->showPage("Portals"));
        LinearLayout right=column();right.setPadding(dp(20),dp(22),dp(20),dp(22));right.setBackground(cinematicShape(0xff164a59,0xff112735,0xffffd28c));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(10),dp(10),dp(4),dp(10));row.addView(right,lp);
        TextView label=text("YOUR DEVICE MAC",13);label.setTextColor(0xffffd28c);add(right,label);
        TextView id=heading(getPreferences(MODE_PRIVATE).getString(SAVED_MAC,"Not saved"),28);id.setTypeface(Typeface.MONOSPACE,Typeface.BOLD);id.setTextColor(FG);add(right,id);
        add(right,text("This identifier stays the same between launches. Provider activation is required.",13));
        activationRetry.post(()->{if("Activation".equals(screen)&&activationRetry.isEnabled())activationRetry.requestFocus();});
    }
    private StateListDrawable cinemaDashboardShape(int start,int end){
        StateListDrawable states=new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_focused},tvGradient(0xff702326,0xff33161d,TV_GOLD,16,true));
        states.addState(new int[]{android.R.attr.state_pressed},tvGradient(0xff7d2525,0xff35181d,TV_GOLD,16,true));
        states.addState(new int[]{android.R.attr.state_selected},tvGradient(0xff411d22,0xff231318,TV_RED,16,false));
        states.addState(new int[]{},tvGradient(start,end,0xff594047,16,false));
        return states;
    }
    private final Map<String,TextView> packageCounts=new LinkedHashMap<>();
    private Map<PortalClient.Channel,Integer> packageIndex=Collections.emptyMap();
    private Button organizeButton;
    private Map<String,String> organizedVod=Collections.emptyMap();
    private static final String AUTO_SYNC="catalogue_hourly_sync";
    private final android.os.Handler syncHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean syncInFlight; private long syncAttempt; private TextView syncInfo;
    private final Runnable syncTick=new Runnable(){public void run(){if(!foreground||isDestroyed())return;long now=System.currentTimeMillis();if((syncAttempt==0||now-syncAttempt>=300000||now<syncAttempt)&&CatalogueSyncPolicy.eligible(getPreferences(MODE_PRIVATE).getBoolean(AUTO_SYNC,true),foreground,client!=null,requestBusy||catalogueCancel!=null||routeCancel!=null||directoryPending||(deepCatalogue!=null&&!deepCatalogue.done()),syncInFlight,playbackActive(),now,lastCatalogueSync()))syncCatalogue(false);syncHandler.postDelayed(this,60000);}};
    private PortalClient organizedClient;
    private long organizedAt;
    private void addPackageRow(LinearLayout parent,String[] ids,int[] colors){
        LinearLayout row=new LinearLayout(this);row.setClipChildren(false);row.setClipToPadding(false);parent.addView(row,new LinearLayout.LayoutParams(-1,-2));
        for(int i=0;i<ids.length;i++){
            final String id=ids[i];int color=colors[i];
            LinearLayout panel=column();panel.setGravity(Gravity.CENTER_VERTICAL);panel.setPadding(dp(12),dp(6),dp(12),dp(6));
            StateListDrawable bg=new StateListDrawable();
            bg.addState(new int[]{android.R.attr.state_focused},tvGradient(color,0xff18151f,TV_GOLD,14,true));
            bg.addState(new int[]{android.R.attr.state_pressed},tvGradient(color,0xff18151f,TV_GOLD,14,true));
            bg.addState(new int[]{},tvGradient(color,0xff16131b,0xff564855,14,false));panel.setBackground(bg);
            TextView title=heading(TamilPackages.title(id),17);title.setGravity(Gravity.CENTER_VERTICAL);title.setSingleLine(true);
            if(android.os.Build.VERSION.SDK_INT>=26)title.setAutoSizeTextTypeUniformWithConfiguration(11,17,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            panel.addView(title,new LinearLayout.LayoutParams(-1,dp(29)));
            TextView subtitle=text(TamilPackages.subtitle(id),12);subtitle.setTextColor(0xfff3e2cc);subtitle.setSingleLine(true);
            if(android.os.Build.VERSION.SDK_INT>=26)subtitle.setAutoSizeTextTypeUniformWithConfiguration(9,12,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            panel.addView(subtitle,new LinearLayout.LayoutParams(-1,dp(20)));
            TextView count=text("—",11);count.setTextColor(0xffded4e4);panel.addView(count,new LinearLayout.LayoutParams(-1,dp(17)));packageCounts.put(id,count);
            panel.setContentDescription(TamilPackages.title(id)+" / "+TamilPackages.subtitle(id));tvFocus(panel);
            panel.setOnClickListener(v->openTvBrowse("@pkg:"+id));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(84),1);lp.setMargins(dp(5),dp(4),dp(5),dp(4));row.addView(panel,lp);
            if("sun".equals(id))firstTvTile=panel;
        }
    }
    private Set<String> restoredChannels=new HashSet<>();
    private final Map<PortalClient.Channel,String> reviewTokens=new java.util.WeakHashMap<>();
    private boolean movedToOther(PortalClient.Channel c){
        String token=reviewTokens.get(c);
        if(token==null){token=OtherChannels.token(c.id,c.name);reviewTokens.put(c,token);}
        return OtherChannels.moved(token,restoredChannels);
    }
    private void restoreTestedChannel(ChannelHealthCheck.Row row){
        if(favouriteScope.isEmpty()||!"PLAYABLE".equals(row.result)||!row.firstFrame||
           "MISMATCH".equals(row.channelReview)||"MISMATCH".equals(row.languageReview))return;
        String token=OtherChannels.token(row.id,row.name);
        if(!OtherChannels.moved(token,restoredChannels))return;
        restoredChannels.add(token);
        getPreferences(MODE_PRIVATE).edit().putStringSet("repaired_"+favouriteScope,new HashSet<>(restoredChannels)).apply();
        rebuildCategories();
    }
    private boolean packageMatch(PortalClient.Channel c,String id){
        if("other_channels".equals(id))return movedToOther(c);
        if(movedToOther(c))return false;
        return TamilPackages.has(packageIndex.getOrDefault(c,0),id);
    }
    private void refreshPackageCounts(){
        if(!television||packageCounts.isEmpty())return;
        if(client==null){for(TextView view:packageCounts.values())view.setText("Connect to load");return;}
        // One pass over the channels instead of one per package tile.
        Map<String,Integer> counts=new HashMap<>();
        for(PortalClient.Channel c:channels)if(!hiddenGenres.contains(c.genre))
            for(String id:packageCounts.keySet())if(packageMatch(c,id))counts.merge(id,1,Integer::sum);
        for(Map.Entry<String,TextView> entry:packageCounts.entrySet())entry.getValue().setText(counts.getOrDefault(entry.getKey(),0)+" channels");
    }
    private void addTvTiles(LinearLayout parent,String[] labels,String[] values,boolean movies){
        int columns=television?labels.length:2;LinearLayout row=null;
        for(int i=0;i<labels.length;i++){
            if(i%columns==0){row=new LinearLayout(this);row.setClipChildren(false);row.setClipToPadding(false);parent.addView(row,new LinearLayout.LayoutParams(-1,-2));}
            final String value=values[i];
            View tile;
            if(television){
                String[] icons=movies?new String[]{"தமிழ்","EN","▤"}:new String[]{"தமிழ்","⚽","⚽","▣"};
                String[] names=movies?new String[]{"தமிழ் திரைப்படங்கள்","English Movies","அனைத்துப் படங்கள்"}:new String[]{"தமிழ் TV","விளையாட்டு","விளையாட்டு","அனைத்து சேனல்கள்"};
                String[] details=movies?new String[]{"Tamil Movies","ஆங்கிலத் திரைப்படங்கள்","All Movies"}:new String[]{"Tamil TV","Tamil & English Sports","Sports","All TV"};
                int[] starts=movies?new int[]{0xff671e29,0xff342128,0xff413026}:new int[]{0xff65212b,0xff372129,0xff483027,0xff30232a};
                int[] ends=movies?new int[]{0xff251018,0xff171217,0xff1d1714}:new int[]{0xff251014,0xff181216,0xff211714,0xff151217};
                int[] accents=movies?new int[]{TV_GOLD,0xfff5d5cf,TV_GOLD}:new int[]{TV_GOLD,0xfff5d5cf,TV_GOLD,0xfff5d5cf};
                LinearLayout panel=column();panel.setGravity(Gravity.CENTER_VERTICAL);panel.setPadding(dp(13),dp(7),dp(13),dp(7));panel.setBackground(cinemaDashboardShape(starts[i],ends[i]));
                TextView symbol=heading(icons[i],18);symbol.setTextColor(accents[i]);symbol.setSingleLine(true);symbol.setIncludeFontPadding(false);panel.addView(symbol,new LinearLayout.LayoutParams(-1,dp(25)));
                TextView name=heading(names[i],16);name.setSingleLine(true);name.setGravity(Gravity.CENTER_VERTICAL);if(android.os.Build.VERSION.SDK_INT>=26)name.setAutoSizeTextTypeUniformWithConfiguration(11,16,1,android.util.TypedValue.COMPLEX_UNIT_SP);panel.addView(name,new LinearLayout.LayoutParams(-1,dp(31)));
                TextView subtitle=text(details[i],12);subtitle.setTextColor(0xffdfd1d4);subtitle.setSingleLine(true);subtitle.setGravity(Gravity.CENTER_VERTICAL);if(android.os.Build.VERSION.SDK_INT>=26)subtitle.setAutoSizeTextTypeUniformWithConfiguration(9,12,1,android.util.TypedValue.COMPLEX_UNIT_SP);panel.addView(subtitle,new LinearLayout.LayoutParams(-1,dp(22)));
                panel.setContentDescription(names[i]+" / "+details[i]);tvFocus(panel);tile=panel;
            }else{
                String[] symbols=movies?new String[]{"தமிழ்","EN","▤"}:new String[]{"தமிழ்","⚽","⚽","▣"};
                String[] names=movies?new String[]{"தமிழ் திரைப்படங்கள்","English Movies","அனைத்துப் படங்கள்"}:new String[]{"தமிழ் TV","விளையாட்டு","விளையாட்டு","அனைத்து சேனல்கள்"};
                String[] sub=movies?new String[]{"Tamil Movies","ஆங்கிலம்","All Movies"}:new String[]{"Tamil TV","Tamil & English Sports","Sports","All TV"};
                int[] starts=movies?new int[]{0xff805018,0xff354d83,0xff126576}:new int[]{0xff94243e,0xff234f91,0xff126b59,0xff54418f};
                int[] ends=movies?new int[]{0xff35210e,0xff1a2547,0xff10323c}:new int[]{0xff3f1421,0xff142a50,0xff10382e,0xff272042};
                LinearLayout panel=column();panel.setGravity(Gravity.CENTER_VERTICAL);panel.setPadding(dp(12),dp(12),dp(12),dp(12));panel.setMinimumHeight(dp(116));
                panel.setBackground(cinematicShape(starts[i],ends[i],TV_GOLD));panel.setClickable(true);panel.setFocusable(true);
                TextView symbol=heading(symbols[i],19);symbol.setTextColor(TV_GOLD);panel.addView(symbol);
                TextView name=heading(names[i],15);panel.addView(name,new LinearLayout.LayoutParams(-1,-2));
                TextView subtitle=text(sub[i],12);subtitle.setTextColor(0xfff1e9ef);panel.addView(subtitle,new LinearLayout.LayoutParams(-1,-2));
                panel.setContentDescription(names[i]+" / "+sub[i]);tile=panel;
            }
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,television?dp(108):-2,1);lp.setMargins(dp(television?7:4),dp(5),dp(television?7:4),dp(5));row.addView(tile,lp);if(!movies&&i==0)firstTvTile=tile;
            tile.setOnClickListener(v->{if(movies){requestedMovieGroup=value;showPage("Movies");}else openTvBrowse(value);});
        }
        if(row!=null)for(int i=labels.length%columns;i>0&&i<columns;i++)row.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
    }
    // A reusable, flat channel row: official logo, channel identity, optional favourite mark.
    private final class ChannelRow extends LinearLayout {
        final ImageView logoImage;final TextView nameLabel,metaLabel,favMark;
        ChannelRow(){
            super(MainActivity.this);setOrientation(HORIZONTAL);setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(10),dp(8),dp(10),dp(8));
            StateListDrawable bg=new StateListDrawable();
            bg.addState(new int[]{android.R.attr.state_pressed},shape(0xff204461,0xff4de4ce,14));bg.addState(new int[]{},tvGradient(0xff192c42,0xff122237,0xff243d55,14,false));setBackground(bg);
            logoImage=new ImageView(MainActivity.this);logoImage.setScaleType(ImageView.ScaleType.FIT_CENTER);logoImage.setPadding(dp(4),dp(4),dp(4),dp(4));
            logoImage.setBackground(shape(0xfffafafa,0,7));logoImage.setClipToOutline(true);
            logoImage.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams imageLp=new LinearLayout.LayoutParams(dp(television?78:64),dp(television?48:44));imageLp.setMargins(0,0,dp(10),0);addView(logoImage,imageLp);
            LinearLayout detail=column();detail.setGravity(Gravity.CENTER_VERTICAL);addView(detail,new LinearLayout.LayoutParams(0,-2,1));
            nameLabel=heading("",television?17:15);nameLabel.setMaxLines(2);nameLabel.setEllipsize(android.text.TextUtils.TruncateAt.END);detail.addView(nameLabel);
            metaLabel=text("",11);metaLabel.setTextColor(MUTED);metaLabel.setSingleLine(true);detail.addView(metaLabel);
            favMark=text("★",18);favMark.setTextColor(TV_GOLD);favMark.setGravity(Gravity.CENTER);addView(favMark,new LinearLayout.LayoutParams(dp(24),-2));
        }
        void bind(PortalClient.Channel c){
            nameLabel.setText(c.name);nameLabel.setTextSize(compact?14:television?17:15);
            String genre=client==null?"":client.genres.getOrDefault(c.genre,"");
            String meta=c.language.isEmpty()?genre:c.language;
            boolean network=tvGroup.startsWith("@pkg:")&&Arrays.asList("sun","vijay","zee","colors","jaya","raj","kalaignar","ibc").contains(tvGroup.substring(5));
            metaLabel.setText(meta);metaLabel.setVisibility(compact||network||meta.isEmpty()?View.GONE:View.VISIBLE);
            favMark.setVisibility(favourites.contains(key(c))?View.VISIBLE:View.GONE);
            setContentDescription(c.name+(favourites.contains(key(c))?", Favourite":""));
            final PortalClient active=client;
            if(active==null){logoImage.setTag(null);logoImage.setImageDrawable(new ArtworkPlaceholder("Logo unavailable"));return;}
            ExternalArtworkRef fallback=getPreferences(MODE_PRIVATE).getBoolean("verified_external_artwork",true)?VerifiedChannelLogos.find(c.name,c.language,genre):null;
            bindArtwork(active,active.channelLogoUrls(c),fallback,logoImage,dp(television?78:64),dp(television?48:44),true,true);
        }
    }
    private void refreshTvBrowseChrome(){
        if(tvBrowseTools==null||categories==null||search==null)return;
        boolean packageView=tvGroup.startsWith("@pkg:");
        categories.setVisibility(packageView?View.GONE:View.VISIBLE);
        search.setVisibility(View.GONE);
        boolean hasPlayerAction=guideButton.getVisibility()==View.VISIBLE||fullscreenButton.getVisibility()==View.VISIBLE;
        tvBrowseTools.setVisibility(!packageView||hasPlayerAction?View.VISIBLE:View.GONE);
    }
    private void hideTvPlayer(){
        tvRequest++;selected=null;if(player!=null)player.stop();
        video.setVisibility(View.GONE);guideButton.setVisibility(View.GONE);fullscreenButton.setVisibility(View.GONE);guideButton.setEnabled(false);refreshTvBrowseChrome();
    }
    private void openTvBrowse(String group){
        if(!"TV".equals(screen))return;
        root.setBackgroundColor(BG);pageTitle.setTextColor(FG);status.setTextColor(MUTED);nav.setVisibility(View.VISIBLE);if(!television)for(Button tab:tabs.values()){tab.setBackground(cinematicShape(0xff242337,0xff13131e,TV_GOLD));tab.setTextColor(FG);}
        studioSurface();studioButton(backToTv,false);studioButton(addAllButton,false);channelCount.setTextColor(0xff9ee7df);
        if("Sports".equals(group)||"English".equals(group))group="@pkg:sports";
        startupPending=false;tvBrowsing=true;tvGroup=group;
        tvLanding.setVisibility(View.GONE);tvBrowse.setVisibility(View.VISIBLE);
        pageTitle.setText(group.startsWith("@pkg:")?TamilPackages.title(group.substring(5)):group.isEmpty()?"All TV":"Tamil".equals(group)?"தமிழ் TV":"Sports".equals(group)?"Sports":"English TV");
        hideTvPlayer();categories.setSelection(0);search.setText(group.startsWith("@pkg:")?"":group);filter();
        if(client!=null)status.setText("@pkg:other_channels".equals(group)?
            (filtered.isEmpty()?"No channels awaiting review.":"Retest in Settings → Channel Health Check to restore working channels."):"");
        else if(!requestBusy)status.setText("Connect your portal in Settings.");
        if(television){if(!filtered.isEmpty()){list.setSelection(0);focusContent(list);}else focusContent(categories.getVisibility()==View.VISIBLE?categories:backToTv);}
    }
    private boolean liveDialogOpen(){
        return (startupDialog!=null&&startupDialog.isShowing())||(liveFullscreenDialog!=null&&liveFullscreenDialog.isShowing());
    }
    private int channelDirection(int code){
        switch(code){
            case KeyEvent.KEYCODE_CHANNEL_UP:case KeyEvent.KEYCODE_MEDIA_NEXT:return 1;
            case KeyEvent.KEYCODE_CHANNEL_DOWN:case KeyEvent.KEYCODE_MEDIA_PREVIOUS:return -1;
            default:return 0;
        }
    }
    private boolean handleChannelKey(KeyEvent event){
        int direction=channelDirection(event.getKeyCode());
        if(direction==0||!tvBrowsing||selected==null||(!"TV".equals(screen)&&!"Favorite".equals(screen)))return false;
        if(event.getAction()==KeyEvent.ACTION_DOWN&&event.getRepeatCount()==0)switchChannel(direction);
        return true;
    }
    private void switchChannel(int direction){
        if(client==null||requestBusy||selected==null||filtered.size()<2)return;
        int index=-1;for(int i=0;i<filtered.size();i++)if(key(filtered.get(i)).equals(key(selected))){index=i;break;}
        if(index<0)return;
        int next=(index+direction+filtered.size())%filtered.size();
        PortalClient.Channel target=filtered.get(next);
        if(liveDialogOpen())Toast.makeText(this,"CH "+(next+1)+"  •  "+target.name,Toast.LENGTH_SHORT).show();
        resolve(target,false);
    }
    private android.app.Dialog livePlayerDialog(PlayerView full){
        return new android.app.Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen){
            @Override public boolean dispatchKeyEvent(KeyEvent event){
                if(handleChannelKey(event))return true;
                int code=event.getKeyCode();
                if(television&&!full.isControllerFullyVisible()&&(code==KeyEvent.KEYCODE_DPAD_UP||code==KeyEvent.KEYCODE_DPAD_DOWN)&&selected!=null){
                    if(event.getAction()==KeyEvent.ACTION_DOWN&&event.getRepeatCount()==0)switchChannel(code==KeyEvent.KEYCODE_DPAD_UP?1:-1);
                    return true;
                }
                return super.dispatchKeyEvent(event);
            }
        };
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        if(IntelligenceLab.active()&&event.getAction()==KeyEvent.ACTION_DOWN){int key=event.getKeyCode();if(key==KeyEvent.KEYCODE_DPAD_UP||key==KeyEvent.KEYCODE_DPAD_DOWN||key==KeyEvent.KEYCODE_DPAD_LEFT||key==KeyEvent.KEYCODE_DPAD_RIGHT||key==KeyEvent.KEYCODE_DPAD_CENTER||key==KeyEvent.KEYCODE_BACK||key==KeyEvent.KEYCODE_CHANNEL_UP||key==KeyEvent.KEYCODE_CHANNEL_DOWN)IntelligenceLab.event("remote","navigation","key_code="+key);}
        if(television&&player!=null&&video!=null&&video.isShown()&&!list.hasFocus()&&handleChannelKey(event))return true;
        return super.dispatchKeyEvent(event);
    }
    private void openStartupFullscreen(){
        if(player==null||!foreground||isFinishing())return;
        PlayerView full=new PlayerView(this);full.setUseController(true);full.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);full.setControllerShowTimeoutMs(3500);full.setFocusable(true);
        final android.app.Dialog d=livePlayerDialog(full);startupDialog=d;
        FrameLayout content=new FrameLayout(this);content.setBackgroundColor(BG);content.addView(full,new FrameLayout.LayoutParams(-1,-1));
        Button back=button("‹ Menu");back.setContentDescription("Back to main menu");FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp(96),dp(44),Gravity.TOP|Gravity.LEFT);lp.setMargins(dp(12),dp(12),0,0);content.addView(back,lp);
        video.setPlayer(null);full.setPlayer(player);d.setContentView(content);
        back.setOnClickListener(v->d.dismiss());d.setOnDismissListener(v->{tvRequest++;startupDialog=null;full.setPlayer(null);if(player!=null)video.setPlayer(player);if(!isFinishing()&&!isDestroyed())showPage("TV");});d.show();
        if(d.getWindow()!=null){d.getWindow().setLayout(-1,-1);d.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);}
    }
    private void openTvFullscreen(){
        if(player==null||!foreground||isFinishing()||liveFullscreenDialog!=null)return;
        PlayerView full=new PlayerView(this);full.setUseController(true);full.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);full.setControllerShowTimeoutMs(3500);full.setFocusable(true);
        final android.app.Dialog d=livePlayerDialog(full);liveFullscreenDialog=d;
        video.setPlayer(null);full.setPlayer(player);d.setContentView(demoPlayer(full,d,true));
        d.setOnDismissListener(v->{tvRequest++;liveFullscreenDialog=null;if(status.getText().toString().startsWith("Playing: "))status.setText("");full.setPlayer(null);if(player!=null){video.setPlayer(player);player.stop();}video.setVisibility(View.GONE);guideButton.setVisibility(View.GONE);fullscreenButton.setVisibility(View.GONE);refreshTvBrowseChrome();if(tvBrowsing&&foreground)list.requestFocus();});
        d.show();if(d.getWindow()!=null){d.getWindow().setLayout(-1,-1);d.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);}full.requestFocus();
    }
    private void fullScreen(){
        if(player==null){status.setText("Select a channel first.");return;}
        if(television){openTvFullscreen();return;}
        final android.app.Dialog d=new android.app.Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen);
        LinearLayout layout=column();layout.setBackgroundColor(BG);
        Button close=button("Exit fullscreen");layout.addView(close);
        PlayerView full=new PlayerView(this);layout.addView(full,new LinearLayout.LayoutParams(-1,0,1));
        video.setPlayer(null);full.setPlayer(player);d.setContentView(layout);
        close.setOnClickListener(v->d.dismiss());d.setOnDismissListener(v->{full.setPlayer(null);if(player!=null)video.setPlayer(player);});d.show();
    }
    private View pearlTile(String path,String label,Runnable click){
        android.widget.ImageButton b=new android.widget.ImageButton(this);
        b.setContentDescription(label);b.setFocusable(true);b.setClickable(true);
        b.setPadding(dp(4),dp(4),dp(4),dp(4));b.setScaleType(ImageView.ScaleType.FIT_CENTER);
        StateListDrawable bg=new StateListDrawable();bg.addState(new int[]{android.R.attr.state_focused},shape(0xffd9efff,0xff009cff,12));bg.addState(new int[]{},shape(0xfff6f9ff,0xffd1dceb,12));b.setBackground(bg);
        try(java.io.InputStream in=getAssets().open("category_tile_crops/"+path+".webp")){b.setImageDrawable(android.graphics.drawable.Drawable.createFromStream(in,null));}catch(Exception e){Button fallback=button(label);fallback.setOnClickListener(v->click.run());return fallback;}
        b.setOnFocusChangeListener((v,focused)->{if(focused){android.graphics.drawable.GradientDrawable outline=shape(0x00000000,0xff008cff,12);outline.setStroke(dp(3),0xff008cff);b.setForeground(outline);}else b.setForeground(null);});b.setOnClickListener(v->click.run());return b;
    }
    private static final int PEARL=0xfff4f8ff,NAVY=0xff112c50;
    private org.json.JSONObject pearlManifest;
    private String requestedShowSearch=null,requestedSportQuery="";
    private boolean pearlHub(String page){return Arrays.asList("Home","TV","Entertainment","Networks","MovieHub","ShowsHub","Serials","SportsHub").contains(page);}
    private org.json.JSONObject pearlScreen(String name)throws Exception{
        if(pearlManifest==null){try(java.io.InputStream in=getAssets().open("layout_manifest.json")){java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();byte[] buf=new byte[4096];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);pearlManifest=new org.json.JSONObject(out.toString("UTF-8"));}}
        return pearlManifest.getJSONObject("screens").getJSONObject(name);
    }
    // All children are real native focusable controls. Fit a single 16:9 canvas inside available safe area.
    private final class PearlCanvas extends android.view.ViewGroup{
        final java.util.List<float[]> bounds=new ArrayList<>();int cw,ch,ox,oy;
        PearlCanvas(){super(MainActivity.this);setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xfffdfdff,0xffe4eefb,0xfff9fbff}));setClipChildren(true);}
        void place(View v,float x,float y,float r,float b){bounds.add(new float[]{x,y,r,b});addView(v,new android.view.ViewGroup.LayoutParams(0,0));}
        protected void onMeasure(int ws,int hs){int w=View.MeasureSpec.getSize(ws),h=View.MeasureSpec.getSize(hs);setMeasuredDimension(w,h);cw=Math.min(w,Math.round(h*16f/9f));ch=Math.round(cw*9f/16f);ox=(w-cw)/2;oy=(h-ch)/2;for(int i=0;i<getChildCount();i++){float[] a=bounds.get(i);getChildAt(i).measure(View.MeasureSpec.makeMeasureSpec(Math.max(0,Math.round(a[2]*cw)-Math.round(a[0]*cw)),View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(Math.max(0,Math.round(a[3]*ch)-Math.round(a[1]*ch)),View.MeasureSpec.EXACTLY));}}
        protected void onLayout(boolean c,int l,int t,int r,int b){for(int i=0;i<getChildCount();i++){float[] a=bounds.get(i);getChildAt(i).layout(ox+Math.round(a[0]*cw),oy+Math.round(a[1]*ch),ox+Math.round(a[2]*cw),oy+Math.round(a[3]*ch));}}
    }
    private TextView pearlTitle(String value,int size){TextView t=heading(value,size);t.setTextColor(NAVY);t.setGravity(Gravity.CENTER);t.setMaxLines(2);if(android.os.Build.VERSION.SDK_INT>=26)t.setAutoSizeTextTypeUniformWithConfiguration(10,size,1,android.util.TypedValue.COMPLEX_UNIT_SP);return t;}
    private String niceKey(String key){String[] words=key.split("_");StringBuilder b=new StringBuilder();for(String word:words){if(word.isEmpty())continue;if(b.length()>0)b.append(' ');b.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));}return b.toString();}
    private boolean widePearl(){return television||getResources().getConfiguration().orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE;}
    private void pearlMenu(LinearLayout parent,String art,String title,java.util.function.Consumer<String> select){
        if(!widePearl()){pearlPortrait(parent,art,title,select);return;}
        parent.removeAllViews();PearlCanvas canvas=new PearlCanvas();parent.addView(canvas,new LinearLayout.LayoutParams(-1,0,1));
        try{
            org.json.JSONArray tiles=pearlScreen(art).getJSONArray("tiles");float top=1,bottom=0;View first=null;
            for(int i=0;i<tiles.length();i++){org.json.JSONObject entry=tiles.getJSONObject(i);String key=entry.getString("name");org.json.JSONArray a=entry.getJSONArray("bounds_normalized");float x=(float)a.getDouble(0),y=(float)a.getDouble(1),r=(float)a.getDouble(2),b=(float)a.getDouble(3);top=Math.min(top,y);bottom=Math.max(bottom,b);
                View tile=pearlTile(art+"/"+key,niceKey(key),()->select.accept(key));tile.setId(View.generateViewId());canvas.place(tile,x,y,r,b);if(first==null)first=tile;
            }
            canvas.place(pearlTitle(title,32),.025f,.015f,.975f,Math.max(.04f,top-.014f));
            if(bottom<.89f)canvas.place(pearlTitle("01_Home".equals(art)?"❖  வாழ்க தமிழ்  ❖":"JB STREAM PRO",22),.03f,bottom+.012f,.97f,.99f);
            if("05_Shows".equals(art))moreShowGroups(parent);
            final View initial=first;if(initial!=null)initial.post(()->{if(initial.isShown())initial.requestFocus();});
        }catch(Exception error){canvas.place(pearlTitle("Artwork unavailable — return to Home",20),.03f,.05f,.97f,.2f);Button fallback=button("Back to Home");fallback.setOnClickListener(v->showPage("Home"));canvas.place(fallback,.1f,.3f,.9f,.5f);}
    }
    private void pearlPortrait(LinearLayout parent,String art,String title,java.util.function.Consumer<String> select){
        parent.removeAllViews();LinearLayout body=column();scroller(parent,body);body.setPadding(dp(2),dp(8),dp(2),dp(8));add(body,pearlTitle(title,26));
        try{org.json.JSONArray tiles=pearlScreen(art).getJSONArray("tiles");int columns=("01_Home".equals(art)||"02_Live_TV".equals(art))?1:2;LinearLayout row=null;int count=0;int available=getResources().getDisplayMetrics().widthPixels-dp(40);
            for(int i=0;i<tiles.length();i++){org.json.JSONObject entry=tiles.getJSONObject(i);String key=entry.getString("name");org.json.JSONArray pixels=entry.getJSONArray("pixel_size");float aspect=(float)pixels.getDouble(1)/(float)pixels.getDouble(0);boolean wideTile="aha".equals(key)||"live_sports".equals(key)||"sports_vods".equals(key);int rowColumns=wideTile?1:columns;
                if(row==null||count>=columns||wideTile){row=new LinearLayout(this);body.addView(row,new LinearLayout.LayoutParams(-1,-2));count=0;}
                View tile=pearlTile(art+"/"+key,niceKey(key),()->select.accept(key));int width=Math.max(dp(90),(available-dp(8)*rowColumns)/rowColumns);int height=Math.max(dp(72),Math.round(width*aspect));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,height,1);lp.setMargins(dp(4),dp(4),dp(4),dp(4));row.addView(tile,lp);count++;if(wideTile){row=null;count=0;}
            }
            if(row!=null&&count==1&&columns==2)row.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
            if("01_Home".equals(art)){
                action(body,"Shortcuts  /  குறுக்குவழிகள்",()->showPage(SHORTCUTS));
                add(body,pearlTitle("❖  வாழ்க தமிழ்  ❖",24));
            }
            if("05_Shows".equals(art))moreShowGroups(body);
            if("02_Live_TV".equals(art))otherShortcut(body);
            if("02_Live_TV".equals(art))action(body,"Favourites / பிடித்த சேனல்கள்",()->showPage("Favorite"));
        }catch(Exception e){add(body,pearlTitle("Artwork unavailable. Check app installation.",18));action(body,"Home",()->showPage("Home"));}
    }

    private int directoryRequest;
    private static final String SHORTCUTS="Shortcuts", ORIGINALS="Server folders";
    // UI thread owns the session and cursor queue. Post one root request per turn
    // so playback, audit and folder requests can go first on the shared worker.
    private int autoEpoch;
    private AutoCatalogue readyDirectory,buildingDirectory;
    private DeepCatalogue deepCatalogue;
    private boolean deepWorking;
    private final Runnable deepStep=()->advanceDeepCatalogue();
    private Runnable directoryObserver;
    private boolean directoryPending,directoryPartial,directoryWorking;
    private final Runnable autoStep=()->advanceDirectory();
    private final Runnable autoRetry=()->startAutomatic(null);
    private boolean playbackActive(){
        return player!=null&&player.getPlayWhenReady()&&player.getPlaybackState()!=Player.STATE_IDLE&&player.getPlaybackState()!=Player.STATE_ENDED;
    }
    private void dropAutomatic(){
        autoEpoch++;directoryWorking=false;deepWorking=false;deepCatalogue=null;syncHandler.removeCallbacks(deepStep);syncHandler.removeCallbacks(autoStep);syncHandler.removeCallbacks(autoRetry);
        directoryObserver=null;readyDirectory=null;buildingDirectory=null;directoryPending=false;directoryPartial=false;
    }
    private AutoCatalogue visibleDirectory(){return readyDirectory!=null?readyDirectory:buildingDirectory;}
    private SyncMode syncMode=SyncMode.QUICK;
    private TextView categoryStats;
    private void syncProgress(){
        if(!"Catalogue Sync".equals(screen))return;
        if(deepInfo!=null)deepInfo.setText(deepStatus());
        if(categoryStats!=null){
            int other=0;
            for(PortalClient.Channel channel:channels)if(movedToOther(channel))other++;
            categoryStats.setText("Live TV: "+(channels.size()-other)+"   •   Other Channels: "+other+"\n"+directoryStatus());
        }
    }
    private void notifyDirectory(){syncProgress();if(directoryObserver!=null)directoryObserver.run();}
    private String directoryStatus(){
        AutoCatalogue d=visibleDirectory();
        if(client==null)return "Connect once to build your shortcuts.";
        if(directoryPending){
            if(readyDirectory!=null)return "Updating automatically  ·  "+readyDirectory.entries.size()+" titles available";
            return d==null?"Reading server folders…":"Organizing automatically  ·  "+d.entries.size()+" titles so far";
        }
        int count=d==null?0:d.entries.size();
        if(directoryPartial)return "Partial refresh  ·  "+count+" available  ·  Original folders are still accessible";
        return count+" show and series shortcuts  ·  "+(d==null?0:d.duplicates)+" repeated listings combined";
    }
    private boolean directoryBusy(){
        return !foreground||requestBusy||syncInFlight||catalogueCancel!=null||routeCancel!=null||
               (healthScan!=null&&healthScan.running())||playbackActive();
    }
    private void startAutomatic(Map<String,String> updated){startAutomatic(updated,SyncMode.QUICK);}
    private void startAutomatic(Map<String,String> updated,SyncMode mode){
        syncMode=mode;
        syncHandler.removeCallbacks(autoStep);syncHandler.removeCallbacks(autoRetry);
        if(client==null||isDestroyed())return;
        autoEpoch++;directoryWorking=false;deepWorking=false;deepCatalogue=null;syncHandler.removeCallbacks(deepStep);directoryPending=true;directoryPartial=false;
        if(readyDirectory==null&&buildingDirectory!=null&&!buildingDirectory.entries.isEmpty())readyDirectory=buildingDirectory;
        buildingDirectory=updated==null?null:new AutoCatalogue(updated,true);
        notifyDirectory();syncHandler.post(autoStep);
    }
    private void finishAutomatic(boolean failed){
        AutoCatalogue next=buildingDirectory;
        directoryPartial=failed||next==null||!next.usable();
        if(syncMode==SyncMode.QUICK)recordQuick(next,directoryPartial);
        if(next!=null&&(!directoryPartial||readyDirectory==null)){
            // Absence in a listing is not an explicit provider deletion.
            if(readyDirectory!=null&&readyDirectory!=next)for(Map.Entry<String,AutoCatalogue.Entry> old:readyDirectory.entries.entrySet())if(next.folders.containsKey(old.getValue().folder))next.entries.putIfAbsent(old.getKey(),old.getValue());
            readyDirectory=next;
        }
        directoryPending=false;directoryWorking=false;buildingDirectory=null;
        if(!directoryPartial){
            auditCards.routes.clear();
            if(syncMode.deep)startSelectedScan(next.allFolders);
        }
        notifyDirectory();
        if(directoryPartial&&foreground)syncHandler.postDelayed(autoRetry,300000);
    }
    private void advanceDirectory(){
        if(!foreground||isDestroyed()||client==null||!directoryPending||directoryWorking)return;
        if(directoryBusy()){syncHandler.postDelayed(autoStep,1500);return;}
        final PortalClient active=client;
        final int ticket=autoEpoch;
        final AutoCatalogue index=buildingDirectory;
        if(index!=null&&index.done()){finishAutomatic(index.failed);return;}
        directoryWorking=true;
        final AutoCatalogue.Cursor cursor=index==null?null:index.queue.peek();
        worker.execute(()->{
            try{
                if(index==null){
                    final Map<String,String> labels=browseVodCategories(active);
                    runOnUiThread(()->{
                        if(isDestroyed()||client!=active||ticket!=autoEpoch)return;
                        directoryWorking=false;
                        buildingDirectory=new AutoCatalogue(labels);notifyDirectory();syncHandler.post(autoStep);
                    });
                }else{
                    final PortalClient.ShowPage page=index.forceRoots?active.syncShowPage(cursor.id,"0","0",cursor.page):active.shows(cursor.id,"0","0","",cursor.page);
                    final List<String> routes=index.prepare(cursor,page);
                    runOnUiThread(()->{
                        if(isDestroyed()||client!=active||ticket!=autoEpoch)return;
                        directoryWorking=false;
                        index.accept(cursor,page,routes);
                        if(index.done()){finishAutomatic(false);return;}
                        if(readyDirectory==null)notifyDirectory();else syncProgress();
                        syncHandler.postDelayed(autoStep,65);
                    });
                }
            }catch(Exception error){
                runOnUiThread(()->{if(!isDestroyed()&&active==client&&ticket==autoEpoch)finishAutomatic(true);});
            }
        });
    }
    private void startSelectedScan(Map<String,String> labels){
        deepCatalogue=new DeepCatalogue(syncMode.selected(labels));
        deepWorking=false;syncHandler.removeCallbacks(deepStep);
        if(!deepCatalogue.done())syncHandler.post(deepStep);
        syncProgress();
    }
    private String deepStatus(){
        if(directoryPending)return syncMode.title+" • "+(buildingDirectory==null?"Reading categories…":buildingDirectory.pages+" pages read • "+buildingDirectory.queue.size()+" folders pending");
        if(directoryPartial&&deepCatalogue==null)return "Refresh incomplete. Check your connection and retry.";
        if(deepCatalogue!=null&&deepCatalogue.done()&&deepCatalogue.pages==0&&deepCatalogue.issues==0)return "No matching folders returned.";
        if(deepCatalogue==null)return "Episodes load when you open a title. Use Full scan to refresh all selected pages.";
        return syncMode.title+" • "+deepCatalogue.summary()+" • "+deepCatalogue.queue.size()+" folders pending";
    }
    private TextView deepInfo;
    private void advanceDeepCatalogue(){
        if(!foreground||isDestroyed()||client==null||deepWorking||deepCatalogue==null||deepCatalogue.done())return;
        if(directoryBusy()||directoryPending){syncHandler.postDelayed(deepStep,1500);return;}
        final PortalClient active=client;final DeepCatalogue current=deepCatalogue;
        final DeepCatalogue.Cursor cursor=current.queue.peek();final int epoch=autoEpoch;deepWorking=true;
        worker.execute(()->{
            try{
                // Root pages already fetched by the shortcut pass have identical cache keys.
                final PortalClient.ShowPage page=cursor.depth==0&&AuditRouting.showCategory(current.folderLabel(cursor))?
                    active.shows(cursor.folder,cursor.parent,cursor.season,"",cursor.page):
                    active.syncShowPage(cursor.folder,cursor.parent,cursor.season,cursor.page);
                runOnUiThread(()->{
                    if(isDestroyed()||client!=active||epoch!=autoEpoch||deepCatalogue!=current)return;
                    deepWorking=false;current.accept(cursor,page);
                    if(deepInfo!=null&&"Catalogue Sync".equals(screen))deepInfo.setText(deepStatus());
                    if(!current.done())syncHandler.postDelayed(deepStep,250);
                });
            }catch(Exception failure){runOnUiThread(()->{
                if(isDestroyed()||client!=active||epoch!=autoEpoch||deepCatalogue!=current)return;
                deepWorking=false;current.requestFailed();
                if(deepInfo!=null&&"Catalogue Sync".equals(screen))deepInfo.setText(deepStatus());
                if(!current.done())syncHandler.postDelayed(deepStep,30000);
            });}
        });
    }
    private void moreShowGroups(LinearLayout parent){
        LinearLayout row=new LinearLayout(this);parent.addView(row,new LinearLayout.LayoutParams(-1,-2));
        directoryButton(row,"Web series",()->choosePearlVod("show","web_series"));
        directoryButton(row,"Specials",()->choosePearlVod("show","specials"));
        if(!widePearl()){row=new LinearLayout(this);parent.addView(row,new LinearLayout.LayoutParams(-1,-2));}
        directoryButton(row,"Single videos",()->choosePearlVod("show","single_videos"));
        directoryButton(row,"More TV",()->choosePearlVod("show","more_tv"));
    }
    private void directoryButton(LinearLayout row,String label,Runnable open){
        Button b=button(label);b.setOnClickListener(v->open.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
        lp.setMargins(dp(3),dp(4),dp(3),dp(4));row.addView(b,lp);
    }
    private void renderDirectory(LinearLayout body,boolean source){
        int ticket=++directoryRequest;
        PortalClient active=client;
        LinearLayout top=card(body);
        if(!source){
            add(top,heading("Automatic shortcuts  /  குறுக்குவழிகள்",20));
            TextView progress=text(directoryStatus(),15);progress.setTextColor(ACCENT);add(top,progress);
            directoryObserver=()->{if(ticket==directoryRequest)progress.setText(directoryStatus());};
            add(top,text("New titles are sorted as the catalogue refreshes. Open any shortcut to use its original server entry.",14));
            LinearLayout sections=new LinearLayout(this);top.addView(sections);
            directoryButton(sections,"Shows",()->showPage("ShowsHub"));
            directoryButton(sections,"Serials",()->showPage("Serials"));
            directoryButton(sections,"Movies",()->showPage("MovieHub"));
            LinearLayout live=new LinearLayout(this);top.addView(live);
            directoryButton(live,"Live TV",()->showPage("TV"));
            directoryButton(live,"Sports",()->showPage("SportsHub"));
            add(top,heading("More collections",18));
            LinearLayout other=new LinearLayout(this);top.addView(other);
            directoryButton(other,"Web series",()->choosePearlVod("show","web_series"));
            directoryButton(other,"Specials",()->choosePearlVod("show","specials"));
            LinearLayout extra=new LinearLayout(this);top.addView(extra);
            directoryButton(extra,"Single videos",()->choosePearlVod("show","single_videos"));
            directoryButton(extra,"More TV",()->choosePearlVod("show","more_tv"));
            LinearLayout tools=card(body);
            if(active==null){Button setup=button("Portal settings");primary(setup);add(tools,setup);setup.setOnClickListener(v->showPage("Portals"));}
            action(tools,"Browse server folders",()->showPage(ORIGINALS));
            action(tools,"Category audit",()->showPage("Category audit"));
            return;
        }
        add(top,heading("Original folders  /  அசல் பட்டியல்",20));
        add(top,text("The original names and IDs in your selected catalogue.",14));
        action(top,"‹ Automatic shortcuts",()->showPage(SHORTCUTS));
        action(top,"Live TV  ·  Browse original groups",()->pearlLiveBrowse(""));
        LinearLayout content=card(body);
        add(content,heading("On-demand folders",18));
        TextView info=text(active==null?"Connect your portal to load your folders.":"Reading the catalogue…",14);add(content,info);
        if(active==null){action(content,"Portal settings",()->showPage("Portals"));return;}
        LinearLayout results=column();content.addView(results);
        worker.execute(()->{
            try{
                final Map<String,String> all=browseVodCategories(active);
                runOnUiThread(()->{
                    if(isDestroyed()||client!=active||ticket!=directoryRequest||!ORIGINALS.equals(screen))return;
                    int n=0;
                    for(Map.Entry<String,String> f:all.entrySet()){
                        String id=f.getKey(),label=f.getValue();
                        if(id.isEmpty()||"*".equals(id))continue;
                        n++;
                        Button b=button(label);b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);add(results,b);
                        b.setOnClickListener(v->{
                            if(active!=client||requestBusy)return;
                            if(showCategory(label)){
                                requestedShowSearch="";requestedShowCategory=id;pearlShowOrigin=ORIGINALS;showPage("Shows");
                            }else openPearlMovies(active,all,id,label,ORIGINALS,sportsLabel(label));
                        });
                    }
                    info.setText(n==0?"No folders returned.":n+" server folders  ·  Tamil and selected sports");
                });
            }catch(Exception e){runOnUiThread(()->{
                if(!isDestroyed()&&ticket==directoryRequest&&client==active&&ORIGINALS.equals(screen)){
                    info.setText("Folders unavailable.");action(content,"Retry",()->showPage(ORIGINALS));
                }
            });}
        });
    }

    private void pearlHome(){pearlMenu(pageHome,"01_Home","JB STREAM PRO",key->{switch(key){case "live_tv":showPage("TV");break;case "movies":showPage("MovieHub");break;case "shows":showPage("ShowsHub");break;case "serials":showPage("Serials");break;}});if(widePearl())action(pageHome,"Shortcuts  /  குறுக்குவழிகள்",()->showPage(SHORTCUTS));}
    private void otherShortcut(LinearLayout body){
        LinearLayout line=new LinearLayout(this);
        Button other=button("Other Channels");Button check=button("Channel Health");
        for(Button b:new Button[]{other,check}){
            studioButton(b,b==check);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),0,dp(3),0);line.addView(b,lp);
        }
        other.setOnClickListener(v->pearlLiveBrowse("@pkg:other_channels"));check.setOnClickListener(v->showPage("Channel Health"));add(body,line);
    }
    private void pearlLive(){pearlMenu(tvLanding,"02_Live_TV","Live TV / நேரலை",key->showPage("popular_networks".equals(key)?"Networks":"Entertainment"));if(widePearl())otherShortcut(tvLanding);}
    private void pearlNetworks(){
        pageOther.removeAllViews();LinearLayout body=column();scroller(pageOther,body);body.setBackgroundColor(PEARL);
        add(body,pearlTitle("Popular TV networks / தொலைக்காட்சிகள்",25));
        String[] names={"sun","vijay","zee","colors","jaya","raj","kalaignar","ibc"};
        int columns=widePearl()?4:2;
        for(int i=0;i<names.length;i+=columns){
            LinearLayout line=new LinearLayout(this);body.addView(line,new LinearLayout.LayoutParams(-1,-2));
            for(int j=i;j<Math.min(i+columns,names.length);j++){
                String id=names[j];LinearLayout tile=column();tile.setGravity(Gravity.CENTER);
                tile.setPadding(dp(8),dp(6),dp(8),dp(6));StateListDrawable networkBg=new StateListDrawable();networkBg.addState(new int[]{android.R.attr.state_focused},shape(0xffd9efff,0xff009cff,12));networkBg.addState(new int[]{},shape(0xffffffff,0xffd1dceb,12));tile.setBackground(networkBg);tvFocus(tile);
                final PortalClient active=client;PortalClient.Channel logoChannel=null;
                if(active!=null)for(PortalClient.Channel c:channels)if(!c.logo.isEmpty()&&packageMatch(c,id)&&(logoChannel==null||TamilPackages.priority(id,c.name)<TamilPackages.priority(id,logoChannel.name)))logoChannel=c;
                ImageView banner=new ImageView(this);banner.setScaleType(ImageView.ScaleType.FIT_CENTER);
                if(j<5){try(java.io.InputStream in=getAssets().open("category_tile_crops/06_Serials/"+id+".webp")){banner.setImageDrawable(android.graphics.drawable.Drawable.createFromStream(in,null));}catch(Exception ignored){}}
                if(logoChannel!=null||banner.getDrawable()!=null){
                    tile.addView(banner,new LinearLayout.LayoutParams(-1,dp(widePearl()?74:68)));
                    if(logoChannel!=null&&banner.getDrawable()==null)bindArtwork(active,active.channelLogoUrls(logoChannel),null,banner,dp(widePearl()?260:170),dp(74),false,true);
                }else{
                    // Custom text banner, not a fabricated official logo.
                    LinearLayout artwork=column();artwork.setGravity(Gravity.CENTER);
                    int color="raj".equals(id)?0xfff7c7c3:"kalaignar".equals(id)?0xffeac6d8:0xffc3e3e8;
                    android.graphics.drawable.GradientDrawable gradient=new android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable.Orientation.TL_BR,new int[]{0xffffffff,0xfff3f7fb,color});
                    gradient.setCornerRadius(dp(9));artwork.setBackground(gradient);
                    String network="raj".equals(id)?"Raj TV":"kalaignar".equals(id)?"Kalaignar TV":"IBC Tamil";
                    String tamilNetwork="raj".equals(id)?"ராஜ் டிவி":"kalaignar".equals(id)?"கலைஞர் தொலைக்காட்சி":"ஐபிசி தமிழ்";
                    TextView name=text(network,widePearl()?18:19);name.setTextColor(NAVY);name.setTypeface(null,Typeface.BOLD);name.setGravity(Gravity.CENTER);name.setSingleLine(true);
                    artwork.addView(name,new LinearLayout.LayoutParams(-1,-2));
                    TextView tamilName=text(tamilNetwork,13);tamilName.setTextColor(NAVY);tamilName.setGravity(Gravity.CENTER);tamilName.setSingleLine(true);
                    if(android.os.Build.VERSION.SDK_INT>=26)tamilName.setAutoSizeTextTypeUniformWithConfiguration(9,13,1,android.util.TypedValue.COMPLEX_UNIT_SP);
                    artwork.addView(tamilName,new LinearLayout.LayoutParams(-1,dp(24)));
                    tile.addView(artwork,new LinearLayout.LayoutParams(-1,dp(widePearl()?74:68)));
                }
                TextView title=text(TamilPackages.title(id),16);title.setTextColor(NAVY);title.setTypeface(null,android.graphics.Typeface.BOLD);title.setGravity(Gravity.CENTER);title.setSingleLine(true);
                if(android.os.Build.VERSION.SDK_INT>=26)title.setAutoSizeTextTypeUniformWithConfiguration(10,16,1,android.util.TypedValue.COMPLEX_UNIT_SP);
                tile.addView(title,new LinearLayout.LayoutParams(-1,dp(30)));tile.setContentDescription(TamilPackages.title(id));tile.setOnClickListener(v->pearlLiveBrowse("@pkg:"+id));
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(widePearl()?112:104),1);lp.setMargins(dp(4),dp(4),dp(4),dp(4));line.addView(tile,lp);
            }
        }
        for(String label:new String[]{"Tamil & English Sports","All selected channels"}){
            Button shortcut=button(label);shortcut.setTextColor(NAVY);
            StateListDrawable bg=new StateListDrawable();bg.addState(new int[]{android.R.attr.state_focused},shape(0xffd9efff,0xff009cff,12));bg.addState(new int[]{},shape(0xffffffff,0xffd1dceb,12));shortcut.setBackground(bg);
            shortcut.setOnClickListener(v->pearlLiveBrowse(label.startsWith("Tamil")?"@pkg:sports":""));add(body,shortcut);
        }
        focusFirstContent(body);
    }
    private String pearlLiveOrigin="TV";
    private void pearlLiveBrowse(String group){pearlLiveOrigin=screen;showPage("TV");openTvBrowse(group);if(television){studioSurface();pageTitle.setTextColor(FG);nav.setVisibility(View.VISIBLE);}}
    private void pearlEntertainment(){pearlMenu(pageOther,"03_Entertainment","Entertainment / பொழுதுபோக்கு",key->{switch(key){case "sports":showPage("SportsHub");break;case "canadian_tamil":pearlLiveBrowse("@pkg:canada");break;case "all_channels":pearlLiveBrowse("");break;case "entertainment":pearlLiveBrowse("@pkg:tamil");break;case "music":case "comedy":case "news":case "cinema":case "devotional":pearlLiveBrowse("@pkg:"+key);break;case "live_reality":pearlLiveBrowse("reality");break;default:pearlLiveBrowse(key);}});}
    private void premiumSports(){
        int available=0;
        if(client!=null)for(PortalClient.Channel c:channels)if(!hiddenGenres.contains(c.genre)&&packageMatch(c,"sports"))available++;
        pageTitle.setText("Sports");
        if(client!=null&&!requestBusy)status.setText("");
        SportsBoard board=new SportsBoard(this,widePearl(),client==null?-1:available,key->{
            if("live_sports".equals(key))pearlLiveBrowse("@pkg:sports");else sportsSelection(key);
        });
        scroller(pageOther,board);focusContent(board.hero);
    }
    private void studioSurface(){
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff101e30,0xff081221,0xff06101a}));
        pageTitle.setTextColor(FG);status.setTextColor(0xffbfd1e5);
    }
    private StateListDrawable studioShape(boolean strong){
        StateListDrawable bg=new StateListDrawable();
        for(int state:new int[]{android.R.attr.state_focused,android.R.attr.state_pressed})
            bg.addState(new int[]{state},tvGradient(strong?0xff8ffbdd:0xff1d465c,strong?0xff67ebda:0xff183852,strong?0xfff4ffff:0xff6df3dc,14,true));
        bg.addState(new int[]{},tvGradient(strong?0xff7cefd0:0xff192d43,strong?0xff60dad6:0xff122237,strong?0xff90ffe4:0xff2a4159,14,false));
        return bg;
    }
    private void studioButton(Button v,boolean strong){
        v.setBackgroundTintList(null);v.setStateListAnimator(null);v.setBackground(studioShape(strong));v.setMinHeight(dp(48));
        v.setTextColor(strong?0xff062c36:0xffe6efff);v.setTypeface(null,Typeface.BOLD);v.setTextSize(television?16:14);
    }
    private TextView caption(String value,int color){
        TextView v=heading(value,12);v.setTextColor(color);v.setLetterSpacing(.09f);return v;
    }
    private void sportsSelection(String key){
        final PortalClient active=client;
        if(active==null){status.setText("Connect your portal in Settings first.");return;}
        pearlShowOrigin="SportsHub";automaticLanding=true;
        try{showPage("Shows");}finally{automaticLanding=false;}
        pageOther.removeAllViews();LinearLayout body=column();scroller(pageOther,body);
        int request=++showRequest;
        showBack=()->showPage("SportsHub");
        pageTitle.setText("sports_vods".equals(key)?"Sports VODs":"more".equals(key)?"Other Sports VOD":niceKey(key)+" VOD");
        studioSurface();if(!requestBusy)status.setText("");
        LinearLayout shortcuts=new LinearLayout(this);shortcuts.setGravity(Gravity.CENTER_VERTICAL);
        Button back=button("‹  Sports");studioButton(back,false);back.setOnClickListener(v->showBack.run());
        shortcuts.addView(back,new LinearLayout.LayoutParams(0,-2,1));shortcuts.addView(new Space(this),new LinearLayout.LayoutParams(dp(8),1));
        Button showAll=button("Live Sports");studioButton(showAll,false);showAll.setOnClickListener(v->{showPage("SportsHub");pearlLiveBrowse("@pkg:sports");});
        shortcuts.addView(showAll,new LinearLayout.LayoutParams(0,-2,1));add(body,shortcuts);

        add(body,heading("Replays and highlights",18));
        TextView info=text("Checking provider folders…",14);info.setTextColor(0xffb2c6de);add(body,info);
        LinearLayout results=column();add(body,results);
        Button more=button("Load more");add(body,more);more.setVisibility(View.GONE);
        focusFirstContent(body);
        class Browse {
            Map<String,String> cats;
            ArrayDeque<String> folders=new ArrayDeque<>();
            Set<String> seen=new HashSet<>(),pages=new HashSet<>();
            int page=1,raw=0,count=0,failed=0;
            void next(){
                if(!activeShow(active,request))return;
                more.setVisibility(View.GONE);
                if(cats!=null&&folders.isEmpty()){
                    info.setText((count==0?"No matching Tamil or English replays found in the selected folders.":count+" on-demand listings.")+
                        (failed>0?" "+failed+" folders incomplete. Retry to check them again.":""));
                    if(failed>0)retry();
                    return;
                }
                info.setText("Checking on-demand listings… "+count+" found");
                final String id=folders.peek();final int number=page;
                worker.execute(()->{
                    try{
                        if(id==null){
                            Map<String,String> data=browseVodCategories(active);
                            runOnUiThread(()->{
                                if(!activeShow(active,request))return;
                                cats=data;
                                for(Map.Entry<String,String> e:data.entrySet())if(!"*".equals(e.getKey())&&SportsIndex.folder(e.getValue()))folders.add(e.getKey());
                                for(Map.Entry<String,String> e:data.entrySet())if(!"*".equals(e.getKey())&&!SportsIndex.folder(e.getValue())&&AuditRouting.showCategory(e.getValue()))folders.add(e.getKey());
                                next();
                            });return;
                        }
                        PortalClient.ShowPage data=active.shows(id,"0","0","",number);
                        runOnUiThread(()->{
                            if(!activeShow(active,request))return;
                            boolean repeat=data.rawCount>0&&!pages.add(data.key);
                            if(!repeat){
                                raw+=data.rawCount;
                                for(PortalClient.ShowItem item:data.rows){
                                    if(!SportsIndex.accepts(key,cats.get(id),item)||!seen.add(id+"|"+item.id+"|"+item.name))continue;
                                    count++;
                                    Button replay=button(item.name);studioButton(replay,false);replay.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);add(results,replay);
                                    replay.setOnClickListener(v->selectShow(body,active,cats,id,"0","0",item,()->sportsSelection(key),0));
                                }
                            }
                            boolean end=data.rawCount==0||repeat||(data.total>0&&raw>=data.total)||(data.lastPage>0&&number>=data.lastPage);
                            if(repeat||(!end&&number>=500)||(data.rawCount==0&&data.total>raw))failed++;
                            if(end||number>=500)advance();else page++;
                            if(folders.isEmpty())next();
                            else body.postDelayed(this::next,250);
                        });
                    }catch(Exception error){runOnUiThread(()->{
                        if(!activeShow(active,request))return;
                        if(id==null){info.setText("Could not load the sports directory.");retry();}
                        else{failed++;advance();body.postDelayed(this::next,400);}
                    });}
                });
            }
            void advance(){folders.remove();page=1;raw=0;pages.clear();}
            void retry(){more.setText("Retry");more.setVisibility(View.VISIBLE);more.setOnClickListener(v->sportsSelection(key));}
        }
        new Browse().next();
    }
    private void choosePearlVod(String type,String key){
        final PortalClient active=client;if(active==null){status.setText("Connect your authorized portal first.");return;}
        final String origin=screen;
        if("show".equals(type)||"serial".equals(type)){
            pearlShowOrigin=origin;automaticLanding=true;
            try{showPage("Shows");}finally{automaticLanding=false;}
            pageOther.removeAllViews();LinearLayout body=column();scroller(pageOther,body);
            renderCuratedShows(body,active,type,key,origin,0);return;
        }
        status.setText("Reading saved catalogue…");
        worker.execute(()->{try{Map<String,String> cats=browseVodCategories(active);runOnUiThread(()->{
            if(isDestroyed()||client!=active||!origin.equals(screen))return;status.setText("");
            LinkedHashMap<String,String> sources=new LinkedHashMap<>();
            for(Map.Entry<String,String> e:cats.entrySet()){String label=e.getValue(),l=label.toLowerCase(Locale.ROOT);if("*".equals(e.getKey()))continue;
                if("movie".equals(type)&&movieGroupMatches(label,"tamil")&&key.equals(pearlMovieKey(label)))sources.put(e.getKey(),"");
                if("sport".equals(type)&&!seriesCategory(label)&&sportsLabel(l)&&("sports_vods".equals(key)||"other".equals(key)||sportKeyMatches(key,l)))sources.put(e.getKey(),"");
            }
            if(sources.isEmpty()&&"sport".equals(type))for(Map.Entry<String,String> e:cats.entrySet())if(!"*".equals(e.getKey())&&!seriesCategory(e.getValue())&&sportsLabel(e.getValue()))sources.put(e.getKey(),sportQuery(key));
            if(sources.isEmpty()){status.setText("No matching content found for "+niceKey(key));return;}
            if(sources.size()==1){Map.Entry<String,String> e=sources.entrySet().iterator().next();requestedSportQuery=e.getValue();openPearlMovies(active,cats,e.getKey(),niceKey(key),origin,"sport".equals(type));}
            else openMergedPearlMovies(active,cats,sources,niceKey(key),origin,"sport".equals(type));
            auditMovieRoute=("sport".equals(type)?"Sports/":"Movies/")+key;
        });}catch(Exception e){runOnUiThread(()->{if(origin.equals(screen))status.setText(movieError(e));});}});
    }
    private boolean automaticLanding;
    private void renderCuratedShows(LinearLayout body,PortalClient active,String type,String key,String origin,int initial){
        if(client!=active||!"Shows".equals(screen))return;
        parkMenuFocus();final int request=++showRequest;showBack=()->showPage(origin);body.removeAllViews();
        final String destination=ShortcutDirectory.destination(type,key);
        final String title="more_tv".equals(key)?"More TV":niceKey(key);
        pageTitle.setText(title);
        action(body,"‹ Back",showBack);add(body,heading(title,22));
        if("more_tv".equals(key))add(body,text("TV programmes without a clear format or network. These update automatically.",14));
        TextView info=text(directoryStatus(),14);add(body,info);
        LinearLayout results=column();body.addView(results);
        final int[] start={initial};
        final int perPage=36;
        final Button previous=button("Previous entries"),next=button("Next entries");
        LinearLayout paging=new LinearLayout(this);body.addView(paging);
        for(Button step:new Button[]{previous,next}){
            step.setVisibility(View.GONE);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
            lp.setMargins(dp(4),dp(4),dp(4),dp(4));paging.addView(step,lp);
        }
        final List<AutoCatalogue.Entry> found=new ArrayList<>();
        Runnable paint=()->{
            if(!activeShow(active,request))return;
            AutoCatalogue catalogue=visibleDirectory();
            if(catalogue==null)return;
            found.clear();found.addAll(catalogue.group(destination));
            if(start[0]>=found.size())start[0]=Math.max(0,(found.size()-1)/perPage*perPage);
            results.removeAllViews();
            int end=Math.min(found.size(),start[0]+perPage);
            for(int i=start[0];i<end;i++){
                AutoCatalogue.Entry e=found.get(i);
                appendShowCard(results,active,e.item,0,"serial".equals(type)?key:"",()->{
                    if(!activeShow(active,request))return;
                    directoryObserver=null;
                    selectShow(body,active,catalogue.folders,e.folder,"0","0",e.item,
                      ()->renderCuratedShows(body,active,type,key,origin,start[0]),0);
                });
                auditCards.seen(e.item.id,destination);
            }
            previous.setVisibility(start[0]>0?View.VISIBLE:View.GONE);
            next.setVisibility(end<found.size()?View.VISIBLE:View.GONE);
            if(found.isEmpty())info.setText(directoryPending||directoryPartial?directoryStatus():"No matching titles in the current catalogue.");
            else info.setText((start[0]+1)+"–"+end+" of "+found.size()+(directoryPending||directoryPartial?"  ·  "+directoryStatus():"  ·  Sorted automatically"));
            if(end>start[0]){focusFirstContent(results);results.post(()->{
                if(activeShow(active,request)&&body.getParent() instanceof ScrollView)((ScrollView)body.getParent()).scrollTo(0,0);
            });}
        };
        previous.setOnClickListener(v->{start[0]=Math.max(0,start[0]-perPage);paint.run();});
        next.setOnClickListener(v->{if(start[0]+perPage<found.size()){start[0]+=perPage;paint.run();}});
        directoryObserver=()->{
            if(!activeShow(active,request))return;
            if(!directoryPending||found.isEmpty())paint.run();
            else info.setText(directoryStatus());
        };
        if(!directoryPending&&readyDirectory==null)startAutomatic(null);
        paint.run();
    }
        private boolean sportsLabel(String s){return AuditRouting.sportsLabel(s);}
    private String sportQuery(String key){return "combat".equals(key)?"boxing":"motorsports".equals(key)?"racing":key;}
    private boolean sportKeyMatches(String key,String label){return AuditRouting.sportKeyMatches(key,label);}
    private String pearlShowOrigin="ShowsHub",pearlMovieOrigin="MovieHub";
    private boolean sportPosters=false;
    private static final String MERGED_MOVIES="@jb_merged";
    private Map<String,String> mergedMovieSources=Collections.emptyMap();
    private void openMergedPearlMovies(PortalClient active,Map<String,String> cats,Map<String,String> sources,String label,String origin,boolean sports){
        mergedMovieSources=new LinkedHashMap<>(sources);openPearlMovies(active,cats,MERGED_MOVIES,label,origin,sports);
    }
    private void openPearlMovies(PortalClient active,Map<String,String> cats,String id,String label,String origin,boolean sports){
        showPage("Movies");movieRequest++;pageOther.removeAllViews();LinearLayout body=column();scroller(pageOther,body);pearlMovieOrigin=origin;sportPosters=sports;renderMovieCatalogue(body,active,cats,sports?"sports":"tamil",id,label);movieBack=()->{sportPosters=false;showPage(origin);};
    }
    private String pearlMovieKey(String label){return AuditRouting.pearlMovieKey(label);}
    private void refreshHome(){
        String configured=getPreferences(MODE_PRIVATE).getString("portal_url","");
        boolean saved=getPreferences(MODE_PRIVATE).contains(SAVED_MAC);
        homeInfo.setText(client==null?(saved?"Saved portal • not connected":"Not configured • open Settings"):"Connected • "+channels.size()+" channels");
    }
    private void showPage(String target){
        directoryRequest++;directoryObserver=null;
        if("Category audit".equals(screen)&&!"Category audit".equals(target)&&(routeCancel!=null||!PlayerLabBridgeService.finished(pairedCategory)))stopCategoryAudit();
        if("Movies".equals(target))auditMovieRoute="";
        if(healthScan!=null&&healthScan.running()&&!"Channel Health".equals(target))healthScan.stop();
        // Let the user share normal player/menu screenshots, but protect account setup.
        if("Activation".equals(target)||"Portals".equals(target))getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        if(!"Activation".equals(target)&&!"Portals".equals(target)){IntelligenceLab.event("app","screen","screen="+target);if(IntelligenceLab.active()&&root!=null)root.postDelayed(()->{if(target.equals(screen)&&foreground&&IntelligenceLab.active())auditPlayerUi();},650); }
        startupPending=false;
        if("Shows".equals(screen)){showRequest++;showBack=null;if(movieDialog!=null)movieDialog.dismiss();}
        boolean wasMovie="Movies".equals(screen);
        if(wasMovie&&!"Movies".equals(target)){movieBrowse=null;movieRequest++;movieBack=null;if(movieDialog!=null)movieDialog.dismiss();}
        if("TV".equals(screen)||"Favorite".equals(screen)){hideTvPlayer();}else if(!"TV".equals(target)&&!"Favorite".equals(target)&&player!=null){player.stop();}
        if(!"Movies".equals(target))sportPosters=false;screen=target;tvCatalogueChrome(false);favouritesOnly="Favorite".equals(target);if(!"Activation".equals(target))activationRetry=null;nav.setVisibility("Activation".equals(target)?View.GONE:View.VISIBLE);
        pageTitle.setText("TV".equals(target)||"Activation".equals(target)?"JB Stream Pro":"Favorite".equals(target)?"Favourite":"MovieHub".equals(target)?"Movies":"ShowsHub".equals(target)?"Shows":"SportsHub".equals(target)?"Sports":target);
        pageHome.setVisibility("Home".equals(target)?View.VISIBLE:View.GONE);
        boolean live="TV".equals(target)||favouritesOnly;pageTv.setVisibility(live?View.VISIBLE:View.GONE);
        pageOther.setVisibility(!live&&!"Home".equals(target)?View.VISIBLE:View.GONE);
        for(Map.Entry<String,Button> e:tabs.entrySet()){e.getValue().setTextColor(target.equals(e.getKey())?TV_GOLD:(television?0xffd1c6ca:MUTED));e.getValue().setSelected(target.equals(e.getKey()));}
        {boolean light=pearlHub(target);root.setBackgroundColor(light?PEARL:BG);pageTitle.setTextColor(light?NAVY:FG);status.setTextColor(light?NAVY:MUTED);if(light&&widePearl())nav.setVisibility(View.GONE);for(Button tab:tabs.values()){if(!television){tab.setBackground(light?focusShape(0xffe7eefb,12):cinematicShape(0xff242337,0xff13131e,TV_GOLD));tab.setTextColor(light?NAVY:FG);}}}
        if("Home".equals(target)){refreshHome();pearlHome();return;}
        if(Arrays.asList("Entertainment","Networks","MovieHub","ShowsHub","Serials","SportsHub").contains(target)){pageOther.removeAllViews();if("Networks".equals(target))pearlNetworks();else if("Entertainment".equals(target))pearlEntertainment();else if("MovieHub".equals(target))pearlMenu(pageOther,"04_Movies","Movies / திரைப்படங்கள்",key->choosePearlVod("movie",key));else if("ShowsHub".equals(target))pearlMenu(pageOther,"05_Shows","Shows / நிகழ்ச்சிகள்",key->choosePearlVod("show",key));else if("Serials".equals(target))pearlMenu(pageOther,"06_Serials","Serials / தொடர்கள்",key->choosePearlVod("serial",key));else premiumSports();return;}
        if(live){tvBrowsing=favouritesOnly;tvGroup="";tvLanding.setVisibility(favouritesOnly?View.GONE:View.VISIBLE);tvBrowse.setVisibility(favouritesOnly?View.VISIBLE:View.GONE);refreshTvBrowseChrome();search.setText("");categories.setSelection(0);filter();if(client!=null&&!requestBusy)status.setText("");if(favouritesOnly){if(television)focusContent(filtered.isEmpty()?categories:list);}else pearlLive();return;}
        parkMenuFocus();pageOther.removeAllViews();LinearLayout body=column();scroller(pageOther,body);
        if("Activation".equals(target)){
            renderActivation(body);
        }else if("Movies".equals(target)){
            renderMovies(body);
        }else if("Shows".equals(target)){
            if(!automaticLanding)renderShows(body);
        }else if("Portals".equals(target)){
            LinearLayout c=card(body);c.addView(heading("Portal Configuration",20));TextView hint=text("Save your authorized Stalker portal URL and MAC on this device. Use Save & connect to load channels.",13);hint.setTextColor(MUTED);c.addView(hint);
            if(settings.getParent()!=null)((android.view.ViewGroup)settings.getParent()).removeView(settings);c.addView(settings);settings.setVisibility(View.VISIBLE);
            action(c,"Back to Settings",()->showPage("Settings"));
        }else if("Channel Health".equals(target)){
            renderChannelHealth(body);
        }else if("Catalogue Sync".equals(target)){
            renderCatalogueSync(body);
        }else if(SHORTCUTS.equals(target)||ORIGINALS.equals(target)){
            renderDirectory(body,ORIGINALS.equals(target));
        }else if("Category audit".equals(target)){
            renderCategoryAudit(body);
        }else if("Catalogue Inspector".equals(target)){
            renderCatalogueInspector(body);
        }else if("Settings".equals(target)){
            if(Activation.configured(this)){
                Protocol.Licence l=Activation.licence(this);
                add(body,text("Subscription: "+(Activation.allowed(this)?"Active":"Inactive")+(l!=null&&l.expiry>0?" · expires "+java.text.DateFormat.getDateInstance().format(new java.util.Date(l.expiry*1000)):"")+"\nDevice ID: "+Activation.deviceId(this),15));
            }
            LinearLayout c=card(body);demoSettings(c);action(c,"Shortcuts  /  குறுக்குவழிகள்",()->showPage(SHORTCUTS));action(c,"Server folders",()->showPage(ORIGINALS));action(c,"Category audit / வகை ஆய்வு",()->showPage("Category audit"));action(c,"Application Info",()->showPage("Application Info"));action(c,"Application Status Info",()->showPage("Application Status Info"));action(c,"Portal Configuration",()->showPage("Portals"));action(c,"Reload saved portal",()->reloadSavedPortal());action(c,"Catalogue Sync / பட்டியல் ஒத்திசைவு",()->showPage("Catalogue Sync"));action(c,"Channel Health Check",()->showPage("Channel Health"));action(c,"Pull Tamil channels & movies",()->startCatalogueExport());action(c,"Share last catalogue",()->showCatalogueShare(lastCatalogue));action(c,"Pull Server Intelligence (JSON)",()->startIntelligence());action(c,"Share last intelligence JSON",()->shareIntelligence());action(c,"JB Intelligence Lab",()->showLab());action(c,"Player QA / ChatGPT",()->showPlayerQa());
            Switch auto=new Switch(this);auto.setText("Auto-play Tamil TV in fullscreen");auto.setTextColor(FG);auto.setChecked(getPreferences(MODE_PRIVATE).getBoolean(AUTO_TAMIL,false));add(c,auto);
            TextView explain=text("On launch, play the last opened Tamil channel, or the first matching Tamil channel. Back returns to the main menu.",13);explain.setTextColor(MUTED);add(c,explain);
            Switch autoMovies=new Switch(this);autoMovies.setText("Open தமிழ் Movies on startup");autoMovies.setTextColor(FG);autoMovies.setChecked(getPreferences(MODE_PRIVATE).getBoolean(AUTO_MOVIES,false));add(c,autoMovies);
            TextView movieExplain=text("Open Tamil movie categories automatically. Back returns to the movie menu, then the main dashboard.",13);movieExplain.setTextColor(MUTED);add(c,movieExplain);
            auto.setOnCheckedChangeListener((v,on)->{if(on)autoMovies.setChecked(false);getPreferences(MODE_PRIVATE).edit().putBoolean(AUTO_TAMIL,on).apply();startupPending=false;});
            autoMovies.setOnCheckedChangeListener((v,on)->{if(on)auto.setChecked(false);getPreferences(MODE_PRIVATE).edit().putBoolean(AUTO_MOVIES,on).apply();startupPending=false;});
            Switch intro=new Switch(this);intro.setText("Opening screen / தொடக்க வரவேற்பு");intro.setTextColor(FG);intro.setChecked(getPreferences(MODE_PRIVATE).getBoolean("tiger_intro",true));add(c,intro);intro.setOnCheckedChangeListener((v,on)->getPreferences(MODE_PRIVATE).edit().putBoolean("tiger_intro",on).apply());
            Switch externalArtwork=new Switch(this);externalArtwork.setText("Verified external artwork");externalArtwork.setTextColor(FG);
            externalArtwork.setChecked(getPreferences(MODE_PRIVATE).getBoolean("verified_external_artwork",true));add(c,externalArtwork);
            TextView externalNote=text("Try matching show and channel artwork or TMDB movie posters if provider images fail. Image hosts receive your IP and image request. Portal credentials stay with the provider.",12);externalNote.setTextColor(MUTED);add(c,externalNote);
            externalArtwork.setOnCheckedChangeListener((v,on)->{getPreferences(MODE_PRIVATE).edit().putBoolean("verified_external_artwork",on).apply();});
            action(c,"Appearance",()->showPage("Appearance"));action(c,"Update MAC",()->showPage("Portals"));action(c,"Manage Categories",()->showPage("Manage Categories"));action(c,"Clear Cache",()->clearCache());
            TextView note=text("Share Profile • Import Profile: not implemented",12);note.setTextColor(MUTED);add(c,note);
        }else if("Application Info".equals(target)||"Application Status Info".equals(target)){
            LinearLayout c=card(body);c.addView(heading("JB Stream Pro Auto 0.9.9",20));c.addView(text(client==null?"Portal not connected":"Portal connected • "+channels.size()+" live channels",14));c.addView(text("Independent player • provider authorization required",13));action(c,"Settings",()->showPage("Settings"));
        }else if("Appearance".equals(target)){
            LinearLayout c=card(body);c.addView(text("Theme: dark • Blue accent",15));Switch s=new Switch(this);s.setText("Compact channel rows");s.setTextColor(FG);s.setChecked(compact);add(c,s);s.setOnCheckedChangeListener((b,checked)->{compact=checked;getPreferences(MODE_PRIVATE).edit().putBoolean("compact",checked).apply();adapter.notifyDataSetChanged();});action(c,"Settings",()->showPage("Settings"));
        }else if("Manage Categories".equals(target)){
            LinearLayout c=card(body);
            c.addView(heading("TV categories",18));if(client==null)c.addView(text("Connect a portal to manage categories.",13));
            else for(Map.Entry<String,String> e:client.genres.entrySet()){Switch toggle=new Switch(this);toggle.setText(e.getValue());toggle.setTextColor(FG);toggle.setChecked(!hiddenGenres.contains(e.getKey()));add(c,toggle);toggle.setOnCheckedChangeListener((b,on)->{if(on)hiddenGenres.remove(e.getKey());else hiddenGenres.add(e.getKey());rebuildCategories();filter();});}
            action(c,"Settings",()->showPage("Settings"));
        }else{
            LinearLayout c=card(body);c.addView(heading("Offline".equals(target)?"Downloads":target,22));otherText=text("This section is not implemented in the current build. Live TV and Favorite are available.",14);otherText.setTextColor(MUTED);add(c,otherText);action(c,"Browse Live TV",()->showPage("TV"));
        }
        if(!"Activation".equals(target))focusFirstContent(body);
    }
    private Map<String,String> browseVodCategories(PortalClient active)throws Exception{
        try{return active.movieCategories();}catch(Exception e){
            if(organizedClient==active&&!organizedVod.isEmpty())return new LinkedHashMap<>(organizedVod);
            throw e;
        }
    }
    private long lastCatalogueSync(){return favouriteScope.isEmpty()?0:getPreferences(MODE_PRIVATE).getLong("catalogue_sync_"+favouriteScope,0);}
    private void updateSyncInfo(String message){if(syncInfo!=null&&"Catalogue Sync".equals(screen))syncInfo.setText(message);}
    private long quickStart;
    private String quickReport="", savingQuick="";
    private java.util.Set<String> previousLive;
    private PortalClient quickOwner;
    private void recordQuick(AutoCatalogue index,boolean partial){
        if(quickStart==0||quickOwner!=client)return;
        long ms=android.os.SystemClock.elapsedRealtime()-quickStart;
        quickStart=0;
        java.util.Set<String> ids=new java.util.HashSet<>(),used=new java.util.HashSet<>();
        int repeated=0,sports=0,added=0,absent=0,empty=0;
        for(PortalClient.Channel ch:channels){
            if(ch.id!=null&&!ch.id.isEmpty()&&!ids.add(ch.id))repeated++;
            used.add(ch.genre);
            if(TamilPackages.liveSport(ch,client.genres.getOrDefault(ch.genre,"")))sports++;
        }
        for(String g:client.genres.keySet())if(!used.contains(g))empty++;
        for(String id:ids)if(!previousLive.contains(id))added++;
        for(String id:previousLive)if(!ids.contains(id))absent++;
        quickReport="JB Stream Pro RC6 | Quick sync | "+(partial?"Partial":"Complete")+
            "\nElapsed ms = "+ms+"\nLive channels = "+channels.size()+"\nRepeated channel IDs = "+repeated+
            "\nLive sports = "+sports+"\nLive genre IDs without a direct match = "+empty+
            "\nVOD folders = "+Math.max(0,organizedVod.size()-1)+
            (previousLive.isEmpty()?"\nNo previous live baseline":"\nNew live IDs = "+added+"\nPreviously seen IDs absent = "+absent)+
            "\nSeason and episode scan skipped\n";
        if(index!=null){
            int shows=0,serials=0;
            for(AutoCatalogue.Entry e:index.entries.values()){
                if(e.route.startsWith("Shows/"))shows++;
                if(e.route.startsWith("Serials/"))serials++;
            }
            quickReport+="Root pages = "+index.pages+"\nShow shortcuts = "+shows+"\nSerial shortcuts = "+serials+
                "\nDuplicate listings = "+index.duplicates+"\n";
        }
        updateSyncInfo("Quick sync "+(partial?"partial":"complete")+" in "+ms+" ms");
    }
    private void saveQuick(){
        if(quickOwner!=client||quickReport.isEmpty()){updateSyncInfo("Run Quick categories and wait for completion first.");return;}
        savingQuick=quickReport;
        try{startActivityForResult(new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(android.content.Intent.CATEGORY_OPENABLE).setType("text/plain")
            .putExtra(android.content.Intent.EXTRA_TITLE,"JB-Quick-Sync.txt"),5932);}
        catch(Exception e){updateSyncInfo("File saver unavailable.");}
    }
    private void renderCatalogueSync(LinearLayout body){
        LinearLayout c=card(body);add(c,heading("Catalogue Sync / பட்டியல் ஒத்திசைவு",22));
        Switch hourly=new Switch(this);hourly.setTextColor(FG);hourly.setText("Automatic hourly sync (while app is open)");hourly.setChecked(getPreferences(MODE_PRIVATE).getBoolean(AUTO_SYNC,true));add(c,hourly);
        hourly.setOnCheckedChangeListener((v,on)->{getPreferences(MODE_PRIVATE).edit().putBoolean(AUTO_SYNC,on).apply();syncHandler.removeCallbacks(syncTick);if(foreground)syncHandler.post(syncTick);});
        long last=lastCatalogueSync();syncInfo=text(syncInFlight?"Refreshing…":last==0?"No successful sync yet":"Last combined directory refresh: "+java.text.DateFormat.getDateTimeInstance().format(new java.util.Date(last)),15);add(c,syncInfo);
        action(c,"Sync Now · Quick categories",()->syncCatalogue(true));
        add(c,text("Quick sync updates Live TV, on-demand folders and show shortcuts. It skips season and episode scans.",14));
        action(c,"Save quick sync report",this::saveQuick);
        categoryStats=text("",14);add(c,categoryStats);
        deepInfo=text("",14);add(c,deepInfo);syncProgress();
        for(SyncMode mode:new SyncMode[]{SyncMode.LIVE,SyncMode.MOVIES,SyncMode.SHOWS,SyncMode.FULL})
            action(c,mode.title,()->syncCatalogue(true,mode));
        action(c,"Stop page scan",()->{
            if(syncInFlight){updateSyncInfo("Wait for the directory request to finish.");return;}
            if(!directoryPending&&(deepCatalogue==null||deepCatalogue.done()))return;
            autoEpoch++;syncHandler.removeCallbacks(autoStep);syncHandler.removeCallbacks(autoRetry);syncHandler.removeCallbacks(deepStep);
            directoryWorking=false;deepWorking=false;directoryPending=false;directoryPartial=false;deepCatalogue=null;
            if(readyDirectory!=null)buildingDirectory=null;
            notifyDirectory();updateSyncInfo("Page scan stopped. Saved pages retained.");
        });
        action(c,"Category audit / வகை ஆய்வு",()->showPage("Category audit"));
        action(c,"Catalogue Inspector (temporary)",()->showPage("Catalogue Inspector"));
        add(c,heading("Authorized provider directory",18));add(c,text("↓  Original provider identifiers",14));
        add(c,heading("Private persistent catalogue cache",18));add(c,text("Saved pages remain available during refresh. Full scan checks movies, shows, seasons and episodes.",14));
        LinearLayout row=new LinearLayout(this);c.addView(row);
        for(String name:new String[]{"Live TV","Movies","Shows","Serials"}){TextView tile=text(name,14);tile.setGravity(Gravity.CENTER);tile.setPadding(dp(4),dp(12),dp(4),dp(12));tile.setBackground(shape(SURFACE,BORDER,8));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(2),0,dp(2),0);row.addView(tile,lp);}
        add(c,text("Poster requests: "+artworkLoaded+" loaded ("+artworkDiskHits+" from disk, "+artworkExternalHits+" from external matches) • "+artworkFailures+" unresolved",13));
        add(c,text("Verified fallback reference sources: Sun TV Network, Sun NXT, Airtel Xstream, IMDb, Indian TV Info. Artwork belongs to the respective rights holders; external loading is optional.",12));
        add(c,text("Metadata scan pauses during playback and when the app is closed. No media is downloaded or played.",13));
        action(c,"‹ Settings",()->showPage("Settings"));
    }
    private java.io.File inspectorJson,inspectorCsv;
    private void renderCatalogueInspector(LinearLayout body){
        LinearLayout c=card(body);add(c,heading("Catalogue Inspector / பட்டியல் ஆய்வு",22));
        add(c,text("Compare original server IDs to the live player and saved VOD pages. No playback, downloads of media, or account credentials in reports. Maximum 40 VOD page requests per scan; unchecked pages are marked.",15));
        TextView info=text("Run while connected to your authorized portal.",15);add(c,info);
        action(c,"Run ID audit",()->{
            final PortalClient active=client;
            if(active==null||requestBusy||syncInFlight||catalogueCancel!=null){info.setText("Connect first and finish the current request.");return;}
            final java.util.concurrent.atomic.AtomicBoolean stop=new java.util.concurrent.atomic.AtomicBoolean(false);catalogueCancel=stop;
            final List<PortalClient.Channel> live=new ArrayList<>(channels);
            final Map<String,String> cats=organizedClient==active?new LinkedHashMap<>(organizedVod):Collections.emptyMap();
            inspectorJson=null;inspectorCsv=null;info.setText("Reading server directories…");
            worker.execute(()->{try{
                CatalogueInspector.Result result=CatalogueInspector.run(active,live,cats,new java.io.File(getCacheDir(),"catalogue_share"),stop,message->runOnUiThread(()->{if(!isDestroyed()&&client==active&&"Catalogue Inspector".equals(screen))info.setText(message);}));
                runOnUiThread(()->{if(catalogueCancel==stop)catalogueCancel=null;if(isDestroyed()||client!=active)return;inspectorJson=result.json;inspectorCsv=result.csv;info.setText(result.summary);});
            }catch(Exception e){runOnUiThread(()->{if(catalogueCancel==stop)catalogueCancel=null;if(!isDestroyed())info.setText("Audit incomplete. Reconnect or try again later.");});}});
        });
        action(c,"Cancel audit",()->{if(catalogueCancel!=null){catalogueCancel.set(true);info.setText("Stopping after current request…");}});
        action(c,"Share JSON ID report",()->shareInspector(inspectorJson,"application/json"));
        action(c,"Share CSV ID report",()->shareInspector(inspectorCsv,"text/csv"));
        action(c,"‹ Catalogue Sync",()->showPage("Catalogue Sync"));
    }
    private void shareInspector(java.io.File file,String mime){
        if(file==null||!file.isFile()){status.setText("Run the inspector first.");return;}
        try{android.net.Uri uri=androidx.core.content.FileProvider.getUriForFile(this,getPackageName()+".catalogue",file);
            android.content.Intent intent=new android.content.Intent(android.content.Intent.ACTION_SEND);intent.setType(mime);intent.putExtra(android.content.Intent.EXTRA_STREAM,uri);intent.setClipData(android.content.ClipData.newRawUri("Catalogue audit",uri));intent.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(android.content.Intent.createChooser(intent,"Share catalogue audit"));
        }catch(Exception e){status.setText("No sharing app available.");}
    }
    private void syncCatalogue(boolean manual){syncCatalogue(manual,SyncMode.QUICK);}
    private void syncCatalogue(boolean manual,SyncMode mode){
        if(directoryPending||deepWorking||(deepCatalogue!=null&&!deepCatalogue.done())||routeCancel!=null||(healthScan!=null&&healthScan.running())){
            if(manual)updateSyncInfo("A scan is already running. Let it finish or stop it first.");
            return;
        }
        if(requestBusy||catalogueCancel!=null||syncInFlight){if(manual){status.setText("Finish the current catalogue request first.");updateSyncInfo("Another request is running.");}return;}
        final PortalClient active=client;if(active==null){if(manual){status.setText("Connect your authorized portal first.");updateSyncInfo("Not connected.");}return;}
        if(playbackActive()){if(manual){status.setText("Pause playback before syncing.");updateSyncInfo("Pause playback before syncing to avoid interruption.");}return;}
        final String scopeAtStart=favouriteScope;final int previousCount=channels.size();
        quickStart=0;
        if(mode==SyncMode.QUICK){
            quickOwner=active;quickReport="";previousLive=new java.util.HashSet<>();
            for(PortalClient.Channel ch:channels)if(ch.id!=null&&!ch.id.isEmpty())previousLive.add(ch.id);
            quickStart=android.os.SystemClock.elapsedRealtime();
        }
        syncAttempt=System.currentTimeMillis();syncInFlight=true;updateSyncInfo("Refreshing provider directory…");if(manual)status.setText("Refreshing catalogue…");
        worker.execute(()->{try{
            Map<String,String> genres;List<PortalClient.Channel> fresh;Map<String,String> vod;
            active.setCatalogueRefresh(true);
            try{
                genres=mode.live?active.refreshGenreSnapshot():Collections.emptyMap();
                fresh=mode.live?active.catalogueChannels(genres):Collections.emptyList();
                vod=mode==SyncMode.LIVE?Collections.emptyMap():active.movieCategories();
            }
            finally{active.setCatalogueRefresh(false);}
            if((mode.live&&fresh.isEmpty()&&previousCount>0)||(mode!=SyncMode.LIVE&&vod.size()<=1))throw new java.io.IOException("Incomplete directory refresh.");
            if(mode==SyncMode.FULL)active.markVodForRevalidation();
            final Map<PortalClient.Channel,Integer> index=new IdentityHashMap<>();
            for(PortalClient.Channel item:fresh){int mask=TamilPackages.mask(item,genres.getOrDefault(item.genre,""));if(mask!=0)index.put(item,mask);}
            final Map<String,String> snapshot=genres;final List<PortalClient.Channel> incoming=fresh;final Map<String,String> vodSnapshot=vod;
            runOnUiThread(()->{
                syncInFlight=false;if(isDestroyed()||client!=active||!scopeAtStart.equals(favouriteScope))return;
                syncMode=mode;deepCatalogue=null;syncHandler.removeCallbacks(autoRetry);
                if(mode.live){
                    String focusId=selected==null?"":key(selected);
                    active.genres.clear();active.genres.putAll(snapshot);channels.clear();channels.addAll(incoming);packageIndex=index;
                    int pos=categories.getSelectedItemPosition();String genre=pos>=0&&pos<categoryIds.size()?categoryIds.get(pos):"";
                    rebuildCategories();int newPos=categoryIds.indexOf(genre);if(newPos>0)categories.setSelection(newPos);filter();
                    if(!focusId.isEmpty())for(int i=0;i<filtered.size();i++)if(focusId.equals(key(filtered.get(i)))){list.setSelection(i);break;}
                }
                if(mode!=SyncMode.LIVE){
                    organizedClient=active;organizedVod=new LinkedHashMap<>(vodSnapshot);organizedAt=System.currentTimeMillis();
                    if(mode.index)startAutomatic(vodSnapshot,mode);else startSelectedScan(vodSnapshot);
                    if(mode.live)getPreferences(MODE_PRIVATE).edit().putLong("catalogue_sync_"+scopeAtStart,organizedAt).apply();
                }
                syncProgress();
                String result=mode.title+" • "+(mode.live?incoming.size()+" channels refreshed. ":"")+
                    (mode==SyncMode.LIVE?"":(vodSnapshot.size()-1)+" VOD folders refreshed.");
                updateSyncInfo(result);if(manual)status.setText(result);
            });
        }catch(Exception e){runOnUiThread(()->{syncInFlight=false;if(!isDestroyed()&&client==active){if(mode==SyncMode.QUICK){quickReport="Quick sync failed during directory request. Elapsed ms = "+(android.os.SystemClock.elapsedRealtime()-quickStart);quickStart=0;}String message="Sync failed; previous catalogue view retained. Retry when connected.";updateSyncInfo(message);if(manual)status.setText(message);}});}});
    }
    private java.io.File healthFolder(){
        return new java.io.File(new java.io.File(getCacheDir(),"catalogue_share"),ArtworkStore.digest("health-"+favouriteScope));
    }
    private java.io.File healthReportFile(){return new java.io.File(healthFolder(),"jb_channel_health.csv");}
    private java.io.File repairFile(){return new java.io.File(healthFolder(),"JB-Live-TV-Repair.csv");}
    private int healthTarget;
    private String pendingRepairScope;
    private void saveRepair(){
        if(!repairFile().isFile()){status.setText("No failed channels to export.");return;}
        try{
            pendingRepairScope=favouriteScope;
            startActivityForResult(new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT)
                .addCategory(android.content.Intent.CATEGORY_OPENABLE).setType("text/csv")
                .putExtra(android.content.Intent.EXTRA_TITLE,repairFile().getName()),5933);
        }catch(Exception e){status.setText("No file picker available. Use Share instead.");}
    }
    private List<PortalClient.Channel> flaggedChannels(List<PortalClient.Channel> all){
        Set<String> flags=getPreferences(MODE_PRIVATE).getStringSet("recheck_"+favouriteScope,Collections.emptySet());
        List<PortalClient.Channel> flagged=new ArrayList<>();
        for(PortalClient.Channel c:all)if(movedToOther(c)||flags.contains(OtherChannels.token(c.id,c.name)))flagged.add(c);
        return flagged;
    }
    private void updateFlags(){
        String pref="recheck_"+favouriteScope;
        Set<String> flags=new HashSet<>(getPreferences(MODE_PRIVATE).getStringSet(pref,Collections.emptySet()));
        for(ChannelHealthCheck.Row r:healthRows){
            String token=OtherChannels.token(r.id,r.name);if(token.isEmpty())continue;
            if("PLAYABLE".equals(r.result))flags.remove(token);
            else if(!"ACCESS_DENIED".equals(r.result)&&!"RATE_LIMIT".equals(r.result))flags.add(token);
        }
        getPreferences(MODE_PRIVATE).edit().putStringSet(pref,flags).apply();
    }

    private static String healthCsv(String text){
        String safe=text==null?"":text.replace("\r"," ").replace("\n"," ").replaceAll("(?i)https?://\\S+","[redacted URL]").replaceAll("(?i)(?:[0-9a-f]{2}:){5}[0-9a-f]{2}","[redacted MAC]");
        if(!safe.isEmpty()&&"=+-@\t".indexOf(safe.charAt(0))>=0)safe="'"+safe;return "\""+safe.replace("\"","\"\"")+"\"";
    }
    private String healthReportCsv(){StringBuilder csv=new StringBuilder("provider_channel_id,listed_channel,provider_genre,provider_language,test_utc,stage,playback_result,http_status,width,height,ready_ms,first_frame,audio_language_tags,selected_audio_tag,audio_codec,video_codec,buffer_events_including_startup,buffer_ms_including_startup,possible_duplicate_of_id_or_name,manual_language_review,manual_channel_review,observed_language,observed_channel\n");
            for(ChannelHealthCheck.Row row:healthRows){
                String[] values={row.id,row.name,row.genre,row.declaredLanguage,row.testTime,row.stage,row.result,row.http<0?"":Integer.toString(row.http),Integer.toString(row.width),Integer.toString(row.height),row.readyMs<0?"":Long.toString(row.readyMs),Boolean.toString(row.firstFrame),row.audioTags,row.selectedAudio,row.audioCodec,row.videoCodec,Integer.toString(row.buffers),Long.toString(row.bufferMs),row.duplicateCandidate,row.languageReview,row.channelReview,row.observedLanguage,row.observedChannel};
                for(int i=0;i<values.length;i++){if(i>0)csv.append(',');csv.append(healthCsv(values[i]));}csv.append('\n');
            }
        return csv.toString();
    }
    private boolean writeHealth(java.io.File file,String csv){
        java.io.File dir=file.getParentFile();if(dir==null||(!dir.isDirectory()&&!dir.mkdirs()))return false;
        android.util.AtomicFile atomic=new android.util.AtomicFile(file);java.io.FileOutputStream out=null;
        try{out=atomic.startWrite();out.write(csv.getBytes(java.nio.charset.StandardCharsets.UTF_8));atomic.finishWrite(out);return true;}
        catch(Exception e){if(out!=null)atomic.failWrite(out);atomic.delete();return false;}
    }
    private void persistHealthReport(){
        if(healthRows.isEmpty()){
            new android.util.AtomicFile(healthReportFile()).delete();
            new android.util.AtomicFile(repairFile()).delete();
            return;
        }
        if(!writeHealth(healthReportFile(),healthReportCsv()))status.setText("Could not save the full report.");
        if(SupportReport.failed(healthRows).isEmpty())new android.util.AtomicFile(repairFile()).delete();
        else if(!writeHealth(repairFile(),SupportReport.csv(healthRows,healthTarget)))status.setText("Could not save the repair list.");
    }
    private void shareChannelHealth(boolean failuresOnly){
        java.io.File file=failuresOnly?repairFile():healthReportFile();
        if(!file.isFile()){status.setText("Run Channel Health first.");return;}
        try{android.net.Uri uri=androidx.core.content.FileProvider.getUriForFile(this,getPackageName()+".catalogue",file);
            android.content.Intent send=new android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/csv");
            send.putExtra(android.content.Intent.EXTRA_STREAM,uri);send.setClipData(android.content.ClipData.newRawUri("Live TV report",uri));
            send.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(android.content.Intent.createChooser(send,failuresOnly?"Share repair list":"Share full audit"));
        }catch(Exception e){status.setText("Could not share the report.");}
    }
    private TextView metric(LinearLayout band,String name,int color){
        LinearLayout cell=column();cell.setGravity(Gravity.CENTER);
        TextView n=heading("0",television?27:23);n.setTextColor(color);cell.addView(n);
        TextView t=text(name,12);t.setTextColor(0xffc6d7e9);t.setGravity(Gravity.CENTER);cell.addView(t);
        band.addView(cell,new LinearLayout.LayoutParams(0,-2,1));return n;
    }
    private Button checkButton(String title,boolean accent){
        Button b=button(title);studioButton(b,accent);b.setOnFocusChangeListener((v,focus)->{if(focus)v.requestRectangleOnScreen(new android.graphics.Rect(0,0,v.getWidth(),v.getHeight()));});
        return b;
    }
    private void pairButtons(LinearLayout parent,Button first,Button second){
        LinearLayout row=new LinearLayout(this);row.setBaselineAligned(false);
        row.addView(first,new LinearLayout.LayoutParams(0,-2,1));row.addView(new Space(this),new LinearLayout.LayoutParams(dp(8),1));
        row.addView(second,new LinearLayout.LayoutParams(0,-2,1));add(parent,row);
    }
    private List<PortalClient.Channel> healthSelected(){
        ArrayList<PortalClient.Channel> out=new ArrayList<>();Set<String> unique=new HashSet<>();
        if(client==null)return out;
        for(PortalClient.Channel c:channels){
            if(hiddenGenres.contains(c.genre)||TamilPackages.mask(c,client.genres.getOrDefault(c.genre,""))==0)continue;
            String k=key(c);if(unique.add(k))out.add(c);
        }return out;
    }
    private RadioGroup healthReviewChoice(LinearLayout parent,String label){
        add(parent,text(label,14));RadioGroup group=new RadioGroup(this);group.setOrientation(RadioGroup.HORIZONTAL);
        for(String name:new String[]{"Unknown","Match","Wrong"}){RadioButton choice=new RadioButton(this);choice.setId(View.generateViewId());choice.setText(name);choice.setTextColor(FG);choice.setButtonTintList(ColorStateList.valueOf(0xffb6d9f4));group.addView(choice,new RadioGroup.LayoutParams(0,-2,1));}
        group.check(group.getChildAt(0).getId());parent.addView(group);return group;
    }
    private static String healthReviewValue(RadioGroup group){
        if(group.getCheckedRadioButtonId()==group.getChildAt(1).getId())return "MATCH";
        if(group.getCheckedRadioButtonId()==group.getChildAt(2).getId())return "MISMATCH";
        return "UNVERIFIED";
    }
    private void renderChannelHealth(LinearLayout body){
        pageTitle.setText("Channel Health");studioSurface();
        if(client!=null&&!requestBusy)status.setText("");
        List<PortalClient.Channel> all=healthSelected();
        LinearLayout deck=column();deck.setPadding(dp(16),dp(13),dp(16),dp(14));deck.setBackground(tvGradient(0xff17334b,0xff0e263a,0xff29546b,20,false));add(body,deck);
        add(deck,caption("LIVE TV   /   PLAYBACK CHECK",0xff86f0d7));
        String estimate=all.isEmpty()?"Connect your portal to load channels.":all.size()+" channels  ·  About "+(int)Math.ceil(all.size()/4.0)+" min";
        TextView progress=heading(estimate,television?20:17);add(deck,progress);
        ProgressBar meter=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        meter.setProgressTintList(ColorStateList.valueOf(0xff7ff1cd));meter.setProgressBackgroundTintList(ColorStateList.valueOf(0xff385a70));
        meter.setMax(Math.max(1,all.size()));meter.setProgress(0);add(deck,meter);
        LinearLayout band=new LinearLayout(this);band.setBaselineAligned(false);add(deck,band);
        TextView checked=metric(band,"Tested",Color.WHITE),passed=metric(band,"Played",0xff83efd0),unavailable=metric(band,"404 / 410",0xffffab92),other=metric(band,"Review",0xffffd291);
        TextView totals=text("Keep this screen open. Channels play one at a time with sound off.",14);totals.setTextColor(0xffc1d6e6);add(deck,totals);
        CheckBox manual=new CheckBox(this);manual.setText("Also review language and channel identity");manual.setTextSize(13);manual.setTextColor(FG);manual.setButtonTintList(ColorStateList.valueOf(0xff80dbc8));add(body,manual);
        PlayerView preview=new PlayerView(this);preview.setUseController(false);preview.setVisibility(View.GONE);body.addView(preview,new LinearLayout.LayoutParams(-1,dp(200)));
        LinearLayout review=column();review.setPadding(dp(8),dp(8),dp(8),dp(8));review.setBackground(shape(SURFACE,BORDER,10));review.setVisibility(View.GONE);body.addView(review);
        TextView evidence=text("",14);add(review,evidence);Button listen=button("Listen (unmute)");add(review,listen);
        RadioGroup lang=healthReviewChoice(review,"Spoken language matches listing?");
        RadioGroup identity=healthReviewChoice(review,"Broadcast matches channel name?");
        EditText actualLanguage=input("Observed language (optional)");add(review,actualLanguage);EditText actualChannel=input("Observed channel name (optional)");add(review,actualChannel);
        final int[] reviewToken={-1};final boolean[] audible={false};
        Button next=button("Save review & continue");add(review,next);
        listen.setOnClickListener(v->{if(healthScan!=null&&reviewToken[0]>=0){audible[0]=!audible[0];healthScan.listen(reviewToken[0],audible[0]);listen.setText(audible[0]?"Mute audio":"Listen (unmute)");}});
        next.setOnClickListener(v->{if(healthScan!=null&&reviewToken[0]>=0)healthScan.submitReview(reviewToken[0],healthReviewValue(lang),healthReviewValue(identity),actualLanguage.getText().toString(),actualChannel.getText().toString());});
        Button sample=checkButton("Sample 7",false),full=checkButton("Check all selected",true),stop=checkButton("Stop and keep results",false);
        Button retest=checkButton("Retest flagged",false);
        add(body,full);pairButtons(body,sample,retest);add(body,stop);stop.setVisibility(View.GONE);
        LinearLayout exports=column();exports.setPadding(dp(14),dp(12),dp(14),dp(12));exports.setBackground(shape(0xff112236,0xff273e58,16));add(body,exports);
        add(exports,caption("TECH SUPPORT",0xff84e8d3));
        TextView summary=text("",14);summary.setTextColor(0xffc5d3e4);add(exports,summary);
        Button send=checkButton("Share repair list",true),save=checkButton("Save CSV",false),share=checkButton("Share full audit CSV",false);
        pairButtons(exports,send,save);add(exports,share);share.setOnClickListener(v->shareChannelHealth(false));send.setOnClickListener(v->shareChannelHealth(true));save.setOnClickListener(v->saveRepair());
        LinearLayout recent=column();body.addView(recent);Button backSettings=checkButton("Back to Settings",false);backSettings.setOnClickListener(v->showPage("Settings"));add(body,backSettings);
        Runnable refresh=()->{
            int flagged=flaggedChannels(all).size();retest.setText("Retest flagged ("+flagged+")");
            retest.setEnabled(flagged>0);retest.setAlpha(flagged>0?1f:.45f);
            boolean repair=repairFile().isFile(),report=healthReportFile().isFile();
            send.setEnabled(repair);save.setEnabled(repair);share.setEnabled(report);
            for(Button b:new Button[]{send,save,share})b.setAlpha(b.isEnabled()?1f:.62f);
            String latest=report?getPreferences(MODE_PRIVATE).getString("last_audit_"+favouriteScope,"Latest local check"):"";
            summary.setText((latest.isEmpty()?"":latest+"\n")+(repair?"Repair CSV includes failed checks only. Retest before changing links.":"Check channels to create a repair list."));
        };
        refresh.run();focusContent(full);
        java.util.function.Consumer<String> start=mode->{
            final PlayerLabBridgeService.Slot requested=remoteHealthSlot;
            final boolean remote=requested!=null&&requested.auditOnly&&PlayerLabBridgeService.auditTimeRemaining(requested);
            if(client==null||all.isEmpty()||requestBusy||!httpPlaybackAccepted){status.setText("Connect your authorized portal with network consent and wait for active requests.");if(remote){PlayerLabBridgeService.completeAudit(requested,"portal_not_ready","");remoteHealthSlot=null;}return;}
            if(!remote&&!PlayerLabBridgeService.finished(PlayerLabBridgeService.peek())){status.setText("Stop autonomous Player QA before a local health scan.");return;}
            List<PortalClient.Channel> selected=new ArrayList<>();
            if("flagged".equals(mode))selected.addAll(flaggedChannels(all));else if("sample".equals(mode)&&all.size()>7){for(int i=0;i<7;i++)selected.add(all.get((int)Math.round(i*(all.size()-1)/6d)));}else selected.addAll(all);
            if(selected.isEmpty()||(healthScan!=null&&healthScan.running()))return;
            final boolean reviewEnabled=!remote&&manual.isChecked();
            Runnable launchAudit=()->{
                 if(!"Channel Health".equals(screen)||client==null||!foreground||(remote&&!PlayerLabBridgeService.auditTimeRemaining(requested))){if(remote){PlayerLabBridgeService.completeAudit(requested,"not_started","");remoteHealthSlot=null;}return;}
                 healthTarget=selected.size();healthRows.clear();persistHealthReport();
                 getPreferences(MODE_PRIVATE).edit().remove("last_audit_"+favouriteScope).apply();
                 recent.removeAllViews();sample.setEnabled(false);full.setEnabled(false);retest.setEnabled(false);manual.setEnabled(false);
                 stop.setVisibility(View.VISIBLE);focusContent(stop);exports.setVisibility(View.GONE);
                 meter.setMax(healthTarget);meter.setProgress(0);for(TextView t:new TextView[]{checked,passed,unavailable,other})t.setText("0");
                 totals.setText("Keep the app open. The repair list will be available when the check ends.");
                 preview.setVisibility(View.VISIBLE);status.setText("");
                 healthScan=new ChannelHealthCheck(this,client,selected,preview,reviewEnabled,new ChannelHealthCheck.Callback(){
                     @Override public void onReview(int token,String name,String declaredLanguage,String audioTags,String duplicateCandidate){
                         reviewToken[0]=token;audible[0]=false;listen.setText("Listen (unmute)");lang.check(lang.getChildAt(0).getId());identity.check(identity.getChildAt(0).getId());actualLanguage.setText("");actualChannel.setText("");
                         evidence.setText("Review "+name+" • up to 45 seconds\nProvider language: "+(declaredLanguage.isEmpty()?"not provided":declaredLanguage)+"\nAudio tags: "+(audioTags.isEmpty()?"not reported":audioTags)+(duplicateCandidate.isEmpty()?"":"\nPossible same resolved link as "+duplicateCandidate));
                         review.setVisibility(View.VISIBLE);
                     }
                     @Override public void onProgress(int index,int total,String name){progress.setText("Checking "+index+" / "+total+" • "+name);}
                     @Override public void onResult(ChannelHealthCheck.Row row,int completed,int total){
                         reviewToken[0]=-1;review.setVisibility(View.GONE);healthRows.add(row);restoreTestedChannel(row);persistHealthReport();
                         int good=0,missing=0,wrong=0,dupes=0;
                         for(ChannelHealthCheck.Row r:healthRows){
                             if("PLAYABLE".equals(r.result))good++;else if(SupportReport.missing(r))missing++;
                             if("MISMATCH".equals(r.languageReview)||"MISMATCH".equals(r.channelReview))wrong++;
                             if(!r.duplicateCandidate.isEmpty())dupes++;
                         }
                         meter.setProgress(completed);checked.setText(""+completed);passed.setText(""+good);unavailable.setText(""+missing);other.setText(""+(completed-good-missing));
                         totals.setText((completed-good)+" failed checks  ·  "+wrong+" mismatches  ·  "+dupes+" possible duplicates");
                         boolean ok="PLAYABLE".equals(row.result);
                         TextView result=text(row.name+"  ·  "+(ok?"Played":SupportReport.issue(row))+(row.http>0?" (HTTP "+row.http+")":"")+(row.readyMs>=0?"  ·  "+row.readyMs+" ms":""),13);
                         result.setTextColor(ok?0xff88e4c3:0xffffc98b);add(recent,result);if(recent.getChildCount()>8)recent.removeViewAt(0);
                     }
                     @Override public void onFinish(String message){
                         progress.setText(message);reviewToken[0]=-1;review.setVisibility(View.GONE);preview.setVisibility(View.GONE);
                         sample.setEnabled(true);full.setEnabled(true);manual.setEnabled(true);stop.setVisibility(View.GONE);
                         updateFlags();
                         if(!healthRows.isEmpty()){
                             String note=healthRows.get(0).testTime.replace("T"," ").replace("Z"," UTC")+"\n"+
                               healthRows.size()+" of "+selected.size()+" tested  ·  "+SupportReport.failed(healthRows).size()+" failed";
                             getPreferences(MODE_PRIVATE).edit().putString("last_audit_"+favouriteScope,note).apply();
                         }
                         exports.setVisibility(View.VISIBLE);refresh.run();focusContent(send.isEnabled()?send:full);
                         if(remote&&remoteHealthSlot==requested){remoteHealthSlot=null;String summary="tested="+healthRows.size()+"/"+selected.size()+"; "+(healthRows.size()==selected.size()?"all_selected_tested":"partial")+"; "+message;PlayerLabBridgeService.completeAudit(requested,summary,healthReportCsv());}
                     }
                 });healthScan.start();
            };
            if(remote){progress.setText("Authorized remote channel audit starting…");launchAudit.run();}
            else new android.app.AlertDialog.Builder(this).setTitle("Authorize channel audit?")
              .setMessage("Check "+selected.size()+" channels on this device? Start only if your provider permits these checks. The app tries each channel once and stops on access denial or rate limiting. Keep this page open. This replaces the last local report.")
              .setNegativeButton("Cancel",null).setPositiveButton("Start authorized check",(d,w)->launchAudit.run()).show();
        };
        sample.setOnClickListener(v->start.accept("sample"));full.setOnClickListener(v->start.accept("full"));retest.setOnClickListener(v->start.accept("flagged"));stop.setOnClickListener(v->{if(healthScan!=null)healthScan.stop();});
        if(remoteHealthSlot!=null&&PlayerLabBridgeService.auditTimeRemaining(remoteHealthSlot))start.accept("START_AUDIT_SAMPLE".equals(remoteHealthSlot.command)?"sample":"full");
    }

    // Observations stay in this audit install and are cleared when the portal changes.
    private final AuditRouting.Cards auditCards=new AuditRouting.Cards();
    private String auditMovieRoute="";
    private TextView auditProgress,auditSession,auditSummary,auditProblems;
    private ProgressBar auditMeter;
    private java.util.concurrent.atomic.AtomicBoolean routeCancel;
    private PlayerLabBridgeService.Slot pairedCategory;
    private Button auditShare,auditStop,auditLocal,auditPair;
    private String auditLastMessage="",auditReviewText="";
    private java.io.File auditLastFile;
    private void renderCategoryAudit(LinearLayout body){
        LinearLayout panel=card(body);
        add(panel,heading("Category audit  /  வகை ஆய்வு",21));
        add(panel,text("Read only   •   One scan at a time",15));
        TextView guidance=text("Browse a few lists first to compare real entries. Each scan checks live groups and up to 96 on-demand pages. Later scans revisit new arrivals and continue older pages.",14);
        guidance.setTextColor(MUTED);add(panel,guidance);
        auditProgress=text(client==null?"Connect your portal before scanning.":"Ready to check your categories",15);
        auditProgress.setTextColor(ACCENT);add(panel,auditProgress);
        auditMeter=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        auditMeter.setMax(CategoryAudit.LIMIT);auditMeter.setVisibility(View.GONE);add(panel,auditMeter);
        LinearLayout choices=new LinearLayout(this);add(panel,choices);
        auditLocal=button("Scan on device");auditPair=button("Pair with ChatGPT");
        primary(auditLocal);
        for(Button b:new Button[]{auditLocal,auditPair}){
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
            lp.setMargins(dp(3),0,dp(3),0);choices.addView(b,lp);
        }
        auditLocal.setOnClickListener(v->startCategoryAudit(null));
        auditPair.setOnClickListener(v->offerCategoryPair());
        auditSession=text("",14);auditSession.setVisibility(View.GONE);add(panel,auditSession);
        auditStop=button("Stop audit and close session");auditStop.setVisibility(View.GONE);add(panel,auditStop);
        auditStop.setOnClickListener(v->stopCategoryAudit());
        LinearLayout report=card(body);add(report,heading("Latest sample",18));
        auditSummary=text(auditLastMessage.isEmpty()?"No completed sample in this session. Your local comparison history continues across restarts.":auditLastMessage,14);
        auditSummary.setLineSpacing(dp(2),1);add(report,auditSummary);
        auditProblems=text(auditReviewText,14);auditProblems.setTextColor(MUTED);add(report,auditProblems);
        add(report,text("The player assigns shortcuts automatically. This scan compares the catalogue with the current rules.",14));
        auditShare=button("Share local report (JSON)");add(report,auditShare);
        auditShare.setOnClickListener(v->{
            if(auditLastFile==null||!auditLastFile.isFile()){auditProgress.setText("Run a scan before sharing.");return;}
            new android.app.AlertDialog.Builder(this).setTitle("Share this report?")
              .setMessage("The local report includes cleaned programme names, original category and content IDs, matches and warnings. It excludes credentials and playback commands. Only share with a trusted recipient.")
              .setNegativeButton("Cancel",null).setPositiveButton("Share",(d,w)->shareInspector(auditLastFile,"application/json")).show();
        });
        add(report,text("A shared ID can be valid. The audit leaves the original server catalogue and playback unchanged.",14));
        action(report,"Back to Settings",()->showPage("Settings"));
        refreshCategoryUi();focusFirstContent(panel);
    }
    private void refreshCategoryUi(){
        if(!"Category audit".equals(screen)||auditSession==null)return;
        PlayerLabBridgeService.Slot s=pairedCategory;
        boolean pairing=s!=null&&!PlayerLabBridgeService.finished(s);
        boolean active=routeCancel!=null||pairing;
        auditStop.setVisibility(active?View.VISIBLE:View.GONE);
        auditShare.setEnabled(!active&&auditLastFile!=null&&auditLastFile.isFile());
        auditShare.setAlpha(auditShare.isEnabled()?1f:.5f);
        auditLocal.setEnabled(!active);auditPair.setEnabled(routeCancel==null);
        auditPair.setText(pairing?"Show pairing code":"Pair with ChatGPT");
        auditSession.setVisibility(s==null?View.GONE:View.VISIBLE);
        auditSession.setText(s==null?"":s.detail);
        auditMeter.setVisibility(routeCancel==null?View.GONE:View.VISIBLE);
        if(pairing&&s.phase.equals("WAITING"))auditProgress.setText("Waiting for one category request");
        else if(!pairing&&s!=null&&routeCancel==null&&"FAILED".equals(s.phase))auditProgress.setText("Session closed. See the message below.");
    }
    private boolean readyForCategory(){
        if(!foreground||client==null||favouriteScope.isEmpty()||syncInFlight||requestBusy||catalogueCancel!=null||
             (healthScan!=null&&healthScan.running())||!"Category audit".equals(screen)){
            if(auditProgress!=null)auditProgress.setText("Connect first and wait for any current check to finish.");
            return false;
        }
        return true;
    }
    private void offerCategoryPair(){
        if(!PlayerLabBridgeService.finished(pairedCategory)){categoryCode(pairedCategory);return;}
        if(!readyForCategory())return;
        if(!PlayerLabBridgeService.finished(PlayerLabBridgeService.peek())){auditProgress.setText("Stop the other QA session first.");return;}
        LinearLayout form=column();form.setPadding(dp(20),dp(8),dp(20),dp(8));
        TextView details=new TextView(this);
        details.setText("One catalogue scan only. Pair within 5 minutes. Access ends after the report or 15 minutes. Keep this page open while scanning.\n\nThe private JB-Stream-Pro-Diagnostics issue receives counts, warnings, coded IDs and the last eight scan summaries. No stream links, account details or playback controls.\n\nUse a fine-grained GitHub token limited to this private repository with Issues read and write. It stays in memory for this session. Never paste it into chat.");
        form.addView(details);
        EditText issue=new EditText(this);issue.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);issue.setText("1");
        issue.setHint("Private issue number");issue.setSingleLine(true);issue.setSaveEnabled(false);form.addView(issue);
        EditText secret=new EditText(this);secret.setHint("GitHub token • on device only");
        secret.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        secret.setSingleLine(true);secret.setSaveEnabled(false);if(android.os.Build.VERSION.SDK_INT>=26)secret.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);form.addView(secret);
        CheckBox names=new CheckBox(this);names.setText("Include cleaned names of flagged items for review (optional)");form.addView(names);
        ScrollView scroll=new ScrollView(this);scroll.addView(form);
        android.app.AlertDialog d=new android.app.AlertDialog.Builder(this).setTitle("Allow one remote category scan?").setView(scroll)
            .setNegativeButton("Cancel",null).setPositiveButton("Authorize once",(dialog,which)->{
                String credential=secret.getText().toString().trim();secret.setText("");
                try{
                    int n=Integer.parseInt(issue.getText().toString());
                    if(n<1||!credential.matches("github_pat_[A-Za-z0-9_]{10,480}"))throw new IllegalArgumentException();
                    if(!readyForCategory())return;
                    pairedCategory=PlayerLabBridgeService.launchCategory(this,n,credential,names.isChecked());
                    playerQaUi.removeCallbacks(playerQaTick);playerQaUi.post(playerQaTick);refreshCategoryUi();categoryCode(pairedCategory);
                }catch(IllegalArgumentException e){auditProgress.setText("Check the issue number and token format.");}
                catch(RuntimeException e){auditProgress.setText("Could not open a session. Stop other checks first.");}
            }).create();
        if(d.getWindow()!=null)d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        d.show();d.setOnDismissListener(x->secret.setText(""));
    }
    private void categoryCode(PlayerLabBridgeService.Slot s){
        android.app.AlertDialog d=new android.app.AlertDialog.Builder(this).setTitle("One category audit")
            .setMessage("Send only this temporary code to ChatGPT. Return to this screen and keep the player visible.\n\n"+s.key+"\n\nPrivate issue #"+s.issue+"   •   "+s.detail)
            .setPositiveButton("Copy code",(dialog,which)->{
                android.content.ClipData clip=android.content.ClipData.newPlainText("One category audit",s.key);
                if(android.os.Build.VERSION.SDK_INT>=33){
                    android.os.PersistableBundle meta=new android.os.PersistableBundle();
                    meta.putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE,true);clip.getDescription().setExtras(meta);
                }
                ((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(clip);
            }).setNegativeButton("Close",null).setNeutralButton("Stop",(dialog,which)->stopCategoryAudit()).create();
        if(d.getWindow()!=null)d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);d.show();
    }
    private void stopCategoryAudit(){
        if(routeCancel!=null)routeCancel.set(true);
        if(pairedCategory!=null&&!PlayerLabBridgeService.finished(pairedCategory)&&pairedCategory==PlayerLabBridgeService.peek())PlayerLabBridgeService.cancel(this);
        if(auditProgress!=null)auditProgress.setText("Stopped. Earlier scans are kept.");
        refreshCategoryUi();
    }
    private CategoryAudit.PlayerView captureAuditView()throws Exception{
        CategoryAudit.PlayerView view=new CategoryAudit.PlayerView();
        view.tiles.load(view.tiles.movies,pearlScreen("04_Movies"));
        view.tiles.load(view.tiles.shows,pearlScreen("05_Shows"));
        view.tiles.load(view.tiles.serials,pearlScreen("06_Serials"));
        view.tiles.load(view.tiles.sports,pearlScreen("07_Sports"));
        for(PortalClient.Channel ch:channels)if(view.live.put(ch.id,packageIndex.getOrDefault(ch,0))!=null)view.duplicateLive++;
        if(organizedClient==client)view.folders.putAll(organizedVod);
        view.automatic=true;
        view.cards.putAll(auditCards.snapshot());return view;
    }

    private void startCategoryAudit(PlayerLabBridgeService.Slot session){
        if(session==null&&!PlayerLabBridgeService.finished(PlayerLabBridgeService.peek())){
            auditProgress.setText("Close the other QA session before starting.");return;
        }
        if(!readyForCategory()||
             (session!=null&&(session!=pairedCategory||!PlayerLabBridgeService.auditTimeRemaining(session)))){
            if(session!=null)PlayerLabBridgeService.finishCategory(session,"not_ready",null);
            return;
        }
        CategoryAudit.PlayerView view;
        try{view=captureAuditView();}
        catch(Exception e){auditProgress.setText("Unable to read the installed menu.");
            if(session!=null)PlayerLabBridgeService.finishCategory(session,"menu_error",null);return;}
        final PortalClient active=client;
        final String profile=favouriteScope;
        final java.util.concurrent.atomic.AtomicBoolean stop=new java.util.concurrent.atomic.AtomicBoolean(false);
        routeCancel=catalogueCancel=stop;ledgerProgress=0;
        if(session==null)pairedCategory=null;
        auditProgress.setText("Preparing read-only audit…");auditMeter.setProgress(0);refreshCategoryUi();
        final long until=android.os.SystemClock.elapsedRealtime()+540000;
        final CategoryAudit.Control control=new CategoryAudit.Control(){
            public boolean running(){return !stop.get()&&android.os.SystemClock.elapsedRealtime()<until&&
                 (session==null||PlayerLabBridgeService.auditTimeRemaining(session));}
            public void progress(String value){runOnUiThread(()->{
                if(routeCancel==stop&&!stop.get()&&!isDestroyed()&&"Category audit".equals(screen)){
                    auditProgress.setText(value);if(value.contains(" / "))auditMeter.setProgress(++ledgerProgress);
                }
            });}
        };
        worker.execute(()->{
            try{
                AuditFiles files=new AuditFiles(getFilesDir(),getCacheDir(),profile);
                CategoryAudit.Result result=new CategoryAudit(new CategoryAudit.Provider(active),view,files.read(),control,
                    session!=null&&session.includeTitles,CategoryAudit.LIMIT,500).run();
                if(!control.running())throw new InterruptedException();
                java.io.File report=files.save(result);
                String review=AuditFiles.review(result);
                runOnUiThread(()->{
                    releaseCategoryScan(stop);
                    if(isDestroyed()||client!=active||!profile.equals(favouriteScope)||!control.running()||!"Category audit".equals(screen)){
                        if(session!=null)PlayerLabBridgeService.finishCategory(session,"stopped",null);return;
                    }
                    auditLastFile=report;auditLastMessage=result.summary;auditReviewText=review;
                    auditSummary.setText(result.summary);auditProblems.setText(review);
                    auditProgress.setText("Sample saved   •   See results below");
                    if(session!=null)PlayerLabBridgeService.finishCategory(session,"sample_saved",result.remote);
                    refreshCategoryUi();
                });
            }catch(Exception failed){runOnUiThread(()->{
                releaseCategoryScan(stop);
                if(!isDestroyed()&&"Category audit".equals(screen))auditProgress.setText(stop.get()?"Stopped. Earlier scans are kept.":"Scan incomplete. Check your connection or local storage. No automatic retries.");
                if(session!=null)PlayerLabBridgeService.finishCategory(session,stop.get()?"stopped":"incomplete",null);
                refreshCategoryUi();
            });}
        });
    }
    private int ledgerProgress;
    private void releaseCategoryScan(java.util.concurrent.atomic.AtomicBoolean stop){
        if(routeCancel==stop)routeCancel=null;
        if(catalogueCancel==stop)catalogueCancel=null;
        if(!isDestroyed())refreshCategoryUi();
    }
    private void resetAuditView(){
        if(routeCancel!=null||!PlayerLabBridgeService.finished(pairedCategory))stopCategoryAudit();
        auditCards.routes.clear();auditLastFile=null;auditLastMessage="";auditReviewText="";pairedCategory=null;
    }

    private void showPlayerQa(){
        PlayerLabBridgeService.Slot active=PlayerLabBridgeService.peek();
        if(!PlayerLabBridgeService.finished(active)){showPlayerQaCode(active);return;}
        LinearLayout body=column();body.setPadding(dp(20),dp(12),dp(20),dp(12));
        TextView info=text("Authorize one autonomous player QA session for up to 15 minutes or 30 tests. ChatGPT can navigate the player, browse authorized Tamil and sports catalogues, start playback, switch channels, pause, seek, and inspect sanitized UI and playback metrics without asking again. Only JB Stream Pro, while visible. Stop anytime in Settings or the QA notification. No credentials, other apps, downloads, account changes or server-private data.",14);info.setTextColor(FG);add(body,info);
        if(active!=null){TextView previous=text(active.detail,13);previous.setTextColor(MUTED);add(body,previous);}
        EditText issueNumber=new EditText(this);issueNumber.setHint("Private issue number");issueNumber.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);issueNumber.setText("1");issueNumber.setSingleLine(true);issueNumber.setSaveEnabled(false);add(body,issueNumber);
        EditText secret=new EditText(this);secret.setHint("Fine-grained GitHub token (not saved)");secret.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);secret.setSingleLine(true);secret.setSaveEnabled(false);add(body,secret);
        CheckBox audit=new CheckBox(this);audit.setText("Authorize one remote channel audit instead (up to 55 minutes). I have provider permission for paced checks of my selected Tamil and sports streams. Send sanitized channel IDs and technical outcomes to the private QA issue. No audio/video recordings.");audit.setTextColor(FG);audit.setButtonTintList(ColorStateList.valueOf(0xffb6d9f4));add(body,audit);
        ScrollView scroll=new ScrollView(this);scroll.addView(body);
        android.app.AlertDialog d=new android.app.AlertDialog.Builder(this).setTitle("Player QA / ChatGPT").setView(scroll).setNegativeButton("Cancel",null).setPositiveButton("Authorize session",(dialog,which)->{
            String token=secret.getText().toString().trim();secret.setText("");
            try{int number=Integer.parseInt(issueNumber.getText().toString().trim());if(number<1||!token.startsWith("github_pat_")||token.length()>512)throw new IllegalArgumentException();
                PlayerLabBridgeService.Slot slot=PlayerLabBridgeService.launch(this,number,token,audit.isChecked());
                playerQaUi.removeCallbacks(playerQaTick);playerQaUi.post(playerQaTick);showPlayerQaCode(slot);
            }catch(IllegalArgumentException e){Toast.makeText(this,"Enter a private issue number and fine-grained token.",Toast.LENGTH_LONG).show();}
            catch(RuntimeException e){Toast.makeText(this,"Could not start player QA.",Toast.LENGTH_LONG).show();}
        }).create();
        if(d.getWindow()!=null)d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        d.show();if(d.getWindow()!=null)d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }
    private void showPlayerQaCode(PlayerLabBridgeService.Slot slot){
        if(slot.categoryOnly){categoryCode(slot);return;}
        String message="Session code: "+slot.key+"\nPrivate issue #"+slot.issue+"\n"+slot.detail+"\n\n"+(slot.auditOnly?"Share this code within five minutes. One authorized technical scan; up to 55 minutes. Keep the player visible until the private issue receives the report. Stop anytime.":"Copy the code and share it with ChatGPT. Keep JB Stream Pro visible (ChatGPT pop-up works). Authorized controls run automatically within the player. Stop QA at any time.");
        new android.app.AlertDialog.Builder(this).setTitle("Player QA connection").setMessage(message)
            .setPositiveButton("Copy code",(d,w)->{((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("Player QA session",slot.key));Toast.makeText(this,"QA code copied. Use the player normally.",Toast.LENGTH_LONG).show();})
            .setNeutralButton("Stop QA",(d,w)->{PlayerLabBridgeService.cancel(this);status.setText("Player QA stopped.");}).setNegativeButton("Close",null).show();
    }

    private void observePlayerQa(){
        PlayerLabBridgeService.Slot slot=PlayerLabBridgeService.peek();
        if(pairedCategory!=null&&pairedCategory==slot)refreshCategoryUi();
        if(remoteHealthSlot!=null&&!PlayerLabBridgeService.auditTimeRemaining(remoteHealthSlot)){if(healthScan!=null&&healthScan.running())healthScan.stop();else remoteHealthSlot=null;}
        if(!foreground||isFinishing()||isDestroyed()||PlayerLabBridgeService.finished(slot))return;
        if(slot.categoryOnly&&slot!=pairedCategory){PlayerLabBridgeService.cancel(this);return;}
        if("REQUESTED".equals(slot.phase)&&!"Activation".equals(screen)&&!"Portals".equals(screen))runPlayerQaAction(slot);
        playerQaUi.postDelayed(playerQaTick,600);
    }
    private void finishPlayerQa(PlayerLabBridgeService.Slot slot,String result,long delay){
        IntelligenceLab.event("app","approved_action","command="+slot.command+";result="+result);
        PlayerLabBridgeService.complete(slot,result,delay);
    }
    private void runPlayerQaAction(PlayerLabBridgeService.Slot slot){
        if(!foreground||!PlayerLabBridgeService.approve(slot))return;
        String command=slot.command,result="not_available";long delay=1000;
        try{
            if(slot.categoryOnly){
                if("START_CATEGORY_AUDIT".equals(command)&&pairedCategory==slot&&"Category audit".equals(screen))startCategoryAudit(slot);
                else PlayerLabBridgeService.finishCategory(slot,"not_ready",null);
                return;
            }
            if(slot.auditOnly&&("START_CHANNEL_AUDIT".equals(command)||"START_AUDIT_SAMPLE".equals(command))){
                if(client==null||requestBusy||!httpPlaybackAccepted||healthSelected().isEmpty()||(healthScan!=null&&healthScan.running())){PlayerLabBridgeService.completeAudit(slot,"portal_not_ready_or_busy","");return;}
                remoteHealthSlot=slot;showPage("Channel Health");return;
            }else if("UI_AUDIT".equals(command)){auditPlayerUi();result="accepted";}
            else if("HOME".equals(command)){showPage("Home");result="accepted";delay=1800;}
            else if("CONNECT".equals(command)){
                if(requestBusy)result="busy";
                else if(validMac(getPreferences(MODE_PRIVATE).getString(SAVED_MAC,""))&&httpPlaybackAccepted){reloadSavedPortal();result="accepted";delay=12000;}
            }else if("OPEN_TAMIL_LIVE".equals(command)||"OPEN_SPORTS_LIVE".equals(command)){
                if(requestBusy)result="busy";else if(client!=null){showPage("TV");openTvBrowse("OPEN_TAMIL_LIVE".equals(command)?"@pkg:tamil":"@pkg:sports");
                    if(!filtered.isEmpty()){
                        PortalClient.Channel c=filtered.get(0);if("OPEN_SPORTS_LIVE".equals(command)){for(PortalClient.Channel x:filtered)if(packageMatch(x,"tamil")){c=x;break;}}
                        resolve(c,false);result="accepted";delay=10000;
                    }}
            }else if(Arrays.asList("OPEN_TAMIL_MOVIES","OPEN_TAMIL_4K","OPEN_SPORTS_VOD","OPEN_TAMIL_SHOWS","OPEN_TAMIL_SERIALS").contains(command)){
                if(requestBusy){finishPlayerQa(slot,"busy",0);return;}
                if(client==null){finishPlayerQa(slot,"not_available",0);return;}
                openQaCategory(slot);return;
            }else if("NEXT_MOVIE_PAGE".equals(command)){
                MovieBrowse b=movieBrowse;if(b!=null&&activeBrowse(b)&&!b.ended&&movieDialog==null){if(b.loading||requestBusy)result="busy";else{loadMoreMovies(b);result="accepted";delay=8000;}}
            }else if("PLAY_FIRST_MOVIE".equals(command)){
                MovieBrowse b=movieBrowse;if(requestBusy||(b!=null&&b.loading))result="busy";else if(b!=null&&activeBrowse(b)&&movieDialog==null){for(PortalClient.Movie movie:b.shown){if(movie.command==null||movie.command.isEmpty()||"null".equals(movie.command))continue;openMovie(b.active,movie);result="accepted";delay=10000;break;}}
            }else if(player!=null&&player.getMediaItemCount()>0&&client!=null){
                if("PAUSE".equals(command)){player.pause();result="accepted";}
                else if("RESUME".equals(command)){player.play();result="accepted";}
                else if("STOP_PLAYBACK".equals(command)){player.stop();player.clearMediaItems();result="accepted";}
                else if("SEEK_FORWARD_30".equals(command)||"SEEK_BACK_10".equals(command)){
                    if(player.isCurrentMediaItemSeekable()&&!player.isCurrentMediaItemLive()){
                        long before=player.getCurrentPosition(),target=Math.max(0,before+("SEEK_FORWARD_30".equals(command)?30_000:-10_000));long duration=player.getDuration();if(duration>0)target=Math.min(target,Math.max(0,duration-1));
                        player.seekTo(target);IntelligenceLab.event("playback","position_discontinuity","before_ms="+before+";seek_target_ms="+target);result="accepted";delay=5000;
                    }else result="not_seekable";
                }else if("NEXT_CHANNEL".equals(command)||"PREVIOUS_CHANNEL".equals(command)){
                    if(requestBusy)result="busy";
                    else if(tvBrowsing&&selected!=null&&filtered.size()>1&&("TV".equals(screen)||"Favorite".equals(screen))){switchChannel("NEXT_CHANNEL".equals(command)?1:-1);result="accepted";delay=10000;}
                }
            }
        }catch(RuntimeException e){result="failed";if(slot.auditOnly){remoteHealthSlot=null;PlayerLabBridgeService.completeAudit(slot,"start_failed","");return;}}
        finishPlayerQa(slot,result,delay);
    }
    private void openQaCategory(PlayerLabBridgeService.Slot slot){
        final PortalClient active=client;final String command=slot.command;final boolean shows="OPEN_TAMIL_SHOWS".equals(command)||"OPEN_TAMIL_SERIALS".equals(command);
        final boolean sports="OPEN_SPORTS_VOD".equals(command);
        final String origin=shows?("OPEN_TAMIL_SERIALS".equals(command)?"Serials":"ShowsHub"):sports?"SportsHub":"MovieHub";
        showPage(origin);
        worker.execute(()->{try{
            Map<String,String> cats=browseVodCategories(active);
            List<Map.Entry<String,String>> matches=new ArrayList<>();
            for(Map.Entry<String,String> e:cats.entrySet()){
                if("*".equals(e.getKey()))continue;
                String label=e.getValue(),l=label.toLowerCase(Locale.ROOT);
                if(sports){if(!seriesCategory(label)&&sportsLabel(label)&&TamilPackages.permittedVodCategory(label))matches.add(e);}
                else if(shows){boolean serial=serialCategory(label);if(showCategory(label)&&("OPEN_TAMIL_SERIALS".equals(command)==serial))matches.add(e);}
                else if(movieGroupMatches(label,"tamil")&&(!"OPEN_TAMIL_4K".equals(command)||"4k_tamil".equals(pearlMovieKey(label))))matches.add(e);
            }
            if(shows&&matches.isEmpty()&&"OPEN_TAMIL_SERIALS".equals(command)){for(Map.Entry<String,String> e:cats.entrySet())if(!"*".equals(e.getKey())&&showCategory(e.getValue())&&seriesCategory(e.getValue())&&!e.getValue().toLowerCase(Locale.ROOT).contains("show"))matches.add(e);}
            if(!shows&&!sports)matches.sort(Comparator.comparingInt(e->movieCategoryRank(e.getValue())));
            runOnUiThread(()->{
                if(isDestroyed()||!PlayerLabBridgeService.executing(slot))return;
                if(!foreground||client!=active||!origin.equals(screen)||matches.isEmpty()){finishPlayerQa(slot,"not_available",0);return;}
                Map.Entry<String,String> e=matches.get(0);
                if(shows){requestedShowCategory=e.getKey();pearlShowOrigin=origin;showPage("Shows");}
                else openPearlMovies(active,cats,e.getKey(),e.getValue(),origin,sports);
                finishPlayerQa(slot,"accepted",8000);
            });
        }catch(Exception e){runOnUiThread(()->{if(!isDestroyed()&&PlayerLabBridgeService.executing(slot))finishPlayerQa(slot,"failed",0);});}});
    }
    /** Audits geometry only. Never captures pixels, text strings, media IDs or account screens. */
    private void auditPlayerUi(){
        if(!foreground||!IntelligenceLab.active()||"Activation".equals(screen)||"Portals".equals(screen)||root==null)return;
        View base=root;
        android.app.Dialog dialog=movieDialog!=null&&movieDialog.isShowing()?movieDialog:liveFullscreenDialog!=null&&liveFullscreenDialog.isShowing()?liveFullscreenDialog:startupDialog!=null&&startupDialog.isShowing()?startupDialog:null;
        if(dialog!=null&&dialog.getWindow()!=null)base=dialog.getWindow().getDecorView();
        final int[] c=new int[8];final int[] issues={0};
        java.util.ArrayDeque<View> queue=new java.util.ArrayDeque<>();queue.add(base);
        while(!queue.isEmpty()&&c[0]<350){
            View v=queue.removeFirst();if(!v.isShown()||v.getWidth()<=0||v.getHeight()<=0)continue;
            android.graphics.Rect rect=new android.graphics.Rect();if(!v.getGlobalVisibleRect(rect))continue;c[0]++;
            if(v instanceof TextView){TextView t=(TextView)v;if(t.getText()!=null&&t.getText().length()>0){c[1]++;if(t instanceof Button)c[2]++;android.text.Layout layout=t.getLayout();boolean ellipsis=false;if(layout!=null)for(int i=0;i<layout.getLineCount();i++)if(layout.getEllipsisCount(i)>0){ellipsis=true;break;}if(ellipsis){c[5]++;auditUiProblem("ellipsized",rect,issues);}}}
            if(v instanceof ImageView){ImageView image=(ImageView)v;c[3]++;android.graphics.drawable.Drawable art=image.getDrawable();
                if(art==null||art instanceof ArtworkPlaceholder){c[4]++;auditUiProblem("empty_artwork",rect,issues);}
                else if(art instanceof android.graphics.drawable.BitmapDrawable){android.graphics.Bitmap bitmap=((android.graphics.drawable.BitmapDrawable)art).getBitmap();if(bitmap!=null&&bitmap.getWidth()>0&&bitmap.getHeight()>0&&v.getWidth()>bitmap.getWidth()*2L&&v.getHeight()>bitmap.getHeight()*2L){c[6]++;auditUiProblem("undersized_artwork",rect,issues);}}
            }
            if(v instanceof android.view.ViewGroup){android.view.ViewGroup group=(android.view.ViewGroup)v;
                if(v instanceof LinearLayout){ArrayList<android.graphics.Rect> children=new ArrayList<>();for(int i=0;i<Math.min(64,group.getChildCount());i++){View child=group.getChildAt(i);android.graphics.Rect r=new android.graphics.Rect();if(!child.isShown()||!child.getGlobalVisibleRect(r)||r.width()<dp(8)||r.height()<dp(8))continue;
                    for(android.graphics.Rect prior:children){android.graphics.Rect overlap=new android.graphics.Rect(r);if(overlap.intersect(prior)){long area=(long)overlap.width()*overlap.height();long smaller=Math.min((long)r.width()*r.height(),(long)prior.width()*prior.height());if(area>smaller/4){c[7]++;auditUiProblem("linear_overlap",overlap,issues);}}}children.add(r);}}
                for(int i=0;i<Math.min(350,group.getChildCount())&&queue.size()<350;i++)queue.add(group.getChildAt(i));
            }
        }
        IntelligenceLab.event("app","ui_audit","screen="+screen+";viewport_w="+base.getWidth()+";viewport_h="+base.getHeight()+";density_dpi="+getResources().getDisplayMetrics().densityDpi+";view_count="+c[0]+";text_count="+c[1]+";button_count="+c[2]+";image_count="+c[3]+";empty_images="+c[4]+";ellipsis_count="+c[5]+";small_images="+c[6]+";linear_overlaps="+c[7]);
    }
    private void auditUiProblem(String kind,android.graphics.Rect r,int[] issues){
        if(issues[0]++>=12)return;
        IntelligenceLab.event("app","ui_problem","screen="+screen+";kind="+kind+";x="+r.left+";y="+r.top+";w="+r.width()+";h="+r.height());
    }
    private void showLab(){
        if(!PlayerLabBridgeService.finished(PlayerLabBridgeService.peek())){showPlayerQa();return;}
        String message="Capture is "+(IntelligenceLab.active()?"ON":"OFF")+" • "+IntelligenceLab.count()+" events.\n\nStart capture, reproduce the playback problem, then return here to export a ZIP. API status and field types, exact episode IDs, player states, track formats, buffering, memory and remote navigation are recorded. No raw URLs or account details. Capture is in memory and ends on process exit.";
        String[] choices={IntelligenceLab.active()?"Stop capture":"Start new capture","Export diagnostic ZIP","Clear capture"};
        new android.app.AlertDialog.Builder(this).setTitle("JB Intelligence Lab").setMessage(message).setPositiveButton(choices[0],(d,w)->{if(IntelligenceLab.active()){IntelligenceLab.memory();IntelligenceLab.stop();status.setText("Capture stopped. Export diagnostic ZIP.");}else{IntelligenceLab.start();IntelligenceLab.memory();status.setText("Capture started. Reproduce playback problem.");}}).setNeutralButton(choices[1],(d,w)->exportLab()).setNegativeButton("Close",null).show();
    }
    private void exportLab(){
        if(IntelligenceLab.count()==0){status.setText("Start capture and reproduce the issue first.");return;}
        try{lastLab=IntelligenceLab.export(getCacheDir());}catch(Exception e){status.setText("Diagnostic export failed.");return;}
        final java.io.File file=lastLab;
        new android.app.AlertDialog.Builder(this).setTitle("Diagnostic ZIP ready").setMessage("Review before sharing. Only observed diagnostics; no raw manifests or credentials.").setNegativeButton("Close",null).setNeutralButton("Save ZIP",(d,w)->{android.content.Intent save=new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT);save.addCategory(android.content.Intent.CATEGORY_OPENABLE);save.setType("application/zip");save.putExtra(android.content.Intent.EXTRA_TITLE,"jb_diagnostics.zip");try{startActivityForResult(save,SAVE_LAB);}catch(Exception e){status.setText("File saver unavailable.");}}).setPositiveButton("Share",(d,w)->{try{android.net.Uri uri=androidx.core.content.FileProvider.getUriForFile(this,getPackageName()+".catalogue",file);android.content.Intent send=new android.content.Intent(android.content.Intent.ACTION_SEND);send.setType("application/zip");send.putExtra(android.content.Intent.EXTRA_STREAM,uri);send.setClipData(android.content.ClipData.newRawUri("JB diagnostics",uri));send.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(android.content.Intent.createChooser(send,"Share diagnostics to ChatGPT"));}catch(Exception e){status.setText("Share unavailable. Save ZIP instead.");}}).show();
    }
    private void startIntelligence(){
        if(client==null){status.setText("Connect your authorized portal first.");return;}
        if(requestBusy||catalogueCancel!=null){status.setText("Finish current request first.");return;}
        new android.app.AlertDialog.Builder(this).setTitle("Pull Server Intelligence").setMessage("Export Tamil channel metadata, VOD category and page samples, episode structure and EPG diagnostics. No credentials or playback URLs. This is a bounded sample, not the full catalogue.").setNegativeButton("Cancel",null).setPositiveButton("Pull JSON",(d,w)->runIntelligence()).show();
    }
    private void runIntelligence(){
        if(client==null||requestBusy||catalogueCancel!=null)return;
        final PortalClient active=client;final java.util.concurrent.atomic.AtomicBoolean stop=new java.util.concurrent.atomic.AtomicBoolean(false);catalogueCancel=stop;busy(true);
        TextView progress=text("Preparing server intelligence…",16);progress.setPadding(dp(24),dp(18),dp(24),dp(18));
        catalogueProgress=new android.app.AlertDialog.Builder(this).setTitle("Pull Server Intelligence").setView(progress).setCancelable(false).setNegativeButton("Stop",null).create();catalogueProgress.show();catalogueProgress.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v->{stop.set(true);progress.setText("Finishing current request…");v.setEnabled(false);});
        worker.execute(()->{java.io.File result=null;try{result=IntelligenceExport.pull(active,getCacheDir(),stop,message->runOnUiThread(()->{if(!isDestroyed()&&catalogueCancel==stop&&!stop.get())progress.setText(message);}));}catch(Exception ignored){}final java.io.File done=result;
            runOnUiThread(()->{if(isDestroyed()||catalogueCancel!=stop)return;catalogueCancel=null;busy(false);if(catalogueProgress!=null){catalogueProgress.dismiss();catalogueProgress=null;}if(done==null){status.setText("Intelligence export failed.");return;}lastIntelligence=done;status.setText("Intelligence JSON ready.");if(foreground)shareIntelligence();});});
    }
    private void shareIntelligence(){
        java.io.File file=new java.io.File(getCacheDir(),"catalogue_share/jb_server_intelligence.json");if(!file.isFile()){status.setText("Pull Server Intelligence first.");return;}lastIntelligence=file;
        new android.app.AlertDialog.Builder(this).setTitle("Server intelligence ready").setMessage("Review the JSON before sharing. It contains sampled metadata and sanitized field structures, not a complete catalogue or verified playback results.").setNegativeButton("Close",null).setNeutralButton("Save JSON",(d,w)->{android.content.Intent save=new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT);save.addCategory(android.content.Intent.CATEGORY_OPENABLE);save.setType("application/json");save.putExtra(android.content.Intent.EXTRA_TITLE,"jb_server_intelligence.json");try{startActivityForResult(save,SAVE_INTELLIGENCE);}catch(Exception e){status.setText("File saver unavailable; use Share.");}}).setPositiveButton("Share",(d,w)->{try{android.net.Uri uri=androidx.core.content.FileProvider.getUriForFile(this,getPackageName()+".catalogue",file);android.content.Intent send=new android.content.Intent(android.content.Intent.ACTION_SEND);send.setType("application/json");send.putExtra(android.content.Intent.EXTRA_STREAM,uri);send.setClipData(android.content.ClipData.newRawUri("JB intelligence",uri));send.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(android.content.Intent.createChooser(send,"Share JSON to ChatGPT"));}catch(Exception e){status.setText("Share unavailable; use Save JSON.");}}).show();
    }
    private void startCatalogueExport(){
        if(client==null){new android.app.AlertDialog.Builder(this).setTitle("Connect portal first").setMessage("Connect your authorized service before exporting its catalogue.").setPositiveButton("OK",null).show();return;}
        if(requestBusy||catalogueCancel!=null){status.setText("Finish the current portal request first.");return;}
        new android.app.AlertDialog.Builder(this).setTitle("Pull Tamil channels & movies")
            .setMessage("Retrieve Tamil-related channel names and movies from Tamil-labelled categories only. Other languages are excluded where identifiable. The live channel API returns the full list before local filtering. Titles in unlabelled movie categories may be missed. No MAC addresses, tokens or stream URLs are exported.")
            .setNegativeButton("Cancel",null).setPositiveButton("Pull list",(d,w)->runCatalogueExport()).show();
    }
    private void runCatalogueExport(){
        if(client==null||requestBusy||catalogueCancel!=null)return;
        final PortalClient active=client;
        final java.util.concurrent.atomic.AtomicBoolean stop=new java.util.concurrent.atomic.AtomicBoolean(false);
        catalogueCancel=stop;busy(true);
        final TextView progress=text("Filtering Tamil live channels…",16);progress.setPadding(dp(24),dp(18),dp(24),dp(18));
        catalogueProgress=new android.app.AlertDialog.Builder(this).setTitle("Pull Tamil catalogue").setView(progress).setCancelable(false).setNegativeButton("Stop",null).create();
        catalogueProgress.show();catalogueProgress.getButton(android.app.AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v->{stop.set(true);progress.setText("Stopping after the current request…");v.setEnabled(false);});
        worker.execute(()->{
            CatalogueExport.Result result=null;
            try{result=CatalogueExport.pull(active,getCacheDir(),stop,message->runOnUiThread(()->{if(!isDestroyed()&&catalogueCancel==stop&&!stop.get())progress.setText(message);}));}catch(Exception ignored){}
            final CatalogueExport.Result done=result;
            runOnUiThread(()->{
                if(isDestroyed()||catalogueCancel!=stop)return;
                catalogueCancel=null;busy(false);
                if(catalogueProgress!=null){catalogueProgress.dismiss();catalogueProgress=null;}
                if(done==null){status.setText("Catalogue export failed. Try again.");return;}
                lastCatalogue=done.file;status.setText(done.channels+" channels • "+done.movies+" movie entries exported");
                if(foreground)showCatalogueShare(lastCatalogue);
            });
        });
    }
    private void showCatalogueShare(java.io.File file){
        if(file==null||!file.isFile()){java.io.File cached=new java.io.File(getCacheDir(),"catalogue_share/jb_tamil_catalogue.csv");if(cached.isFile())file=cached;else{status.setText("Pull the catalogue first.");return;}}
        final java.io.File selectedFile=file;
        new android.app.AlertDialog.Builder(this).setTitle("Catalogue ready")
            .setMessage("The Tamil-only CSV includes matching channel and movie names, category labels, available dates and export status. Share it to ChatGPT to design a Tamil-first menu. Review the file before sharing. Partial exports are clearly marked in the CSV.")
            .setNegativeButton("Close",null).setNeutralButton("Save CSV",(d,w)->{
                lastCatalogue=selectedFile;
                android.content.Intent save=new android.content.Intent(android.content.Intent.ACTION_CREATE_DOCUMENT);
                save.addCategory(android.content.Intent.CATEGORY_OPENABLE);save.setType("text/csv");save.putExtra(android.content.Intent.EXTRA_TITLE,"jb_tamil_catalogue.csv");
                try{startActivityForResult(save,SAVE_CATALOGUE);}catch(android.content.ActivityNotFoundException e){status.setText("No file saver available. Use Share instead.");}
            }).setPositiveButton("Share",(d,w)->{
                try{
                    android.net.Uri uri=androidx.core.content.FileProvider.getUriForFile(this,getPackageName()+".catalogue",selectedFile);
                    android.content.Intent send=new android.content.Intent(android.content.Intent.ACTION_SEND);
                    send.setType("text/csv");send.putExtra(android.content.Intent.EXTRA_STREAM,uri);send.setClipData(android.content.ClipData.newRawUri("JB catalogue",uri));send.addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(android.content.Intent.createChooser(send,"Share catalogue to ChatGPT"));
                }catch(Exception e){status.setText("Sharing unavailable. Use Save CSV and upload manually.");}
            }).show();
    }
    @Override protected void onActivityResult(int request,int result,android.content.Intent data){
        super.onActivityResult(request,result,data);
        if(request==5933){
            if(result!=RESULT_OK||data==null||data.getData()==null)return;
            if(!favouriteScope.equals(pendingRepairScope)){status.setText("Open Channel Health again to export this profile.");return;}
            try(java.io.InputStream in=new java.io.FileInputStream(repairFile());java.io.OutputStream out=getContentResolver().openOutputStream(data.getData())){
                if(out==null)throw new java.io.IOException();
                byte[] bytes=new byte[8192];int n;
                while((n=in.read(bytes))!=-1)out.write(bytes,0,n);
                status.setText("Repair list saved.");
            }catch(Exception e){status.setText("Could not save the repair list.");}
            return;
        }
        if(request==5932){
            if(result!=RESULT_OK||data==null||data.getData()==null)return;
            try(java.io.OutputStream out=getContentResolver().openOutputStream(data.getData())){
                if(out==null)throw new java.io.IOException();
                out.write(savingQuick.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                updateSyncInfo("Quick sync report saved.");
            }catch(Exception e){updateSyncInfo("Could not save report.");}
            return;
        }
        if((request!=SAVE_CATALOGUE&&request!=SAVE_INTELLIGENCE&&request!=SAVE_LAB)||result!=RESULT_OK||data==null||data.getData()==null)return;
        java.io.File file=request==SAVE_LAB?lastLab:request==SAVE_INTELLIGENCE?lastIntelligence:lastCatalogue;
        if(file==null||!file.isFile()){status.setText("Catalogue no longer available.");return;}
        try(java.io.InputStream in=new java.io.FileInputStream(file);java.io.OutputStream out=getContentResolver().openOutputStream(data.getData())){
            if(out==null)throw new java.io.IOException("No destination");
            byte[] buf=new byte[16384];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);
            status.setText(request==SAVE_LAB?"ZIP saved. Attach in ChatGPT.":request==SAVE_INTELLIGENCE?"JSON saved. Attach in ChatGPT.":"Catalogue saved. Attach the CSV in ChatGPT.");
        }catch(Exception e){status.setText("Could not save catalogue.");}
    }
    private boolean activeShow(PortalClient active,int request){return !isDestroyed()&&client==active&&"Shows".equals(screen)&&showRequest==request;}
    static boolean seriesCategory(String label){return AuditRouting.seriesCategory(label);}
    static boolean showCategory(String label){return AuditRouting.showCategory(label);}
    static boolean serialCategory(String label){return AuditRouting.serialCategory(label);}
    private String requestedShowCategory=null;
    private void renderShows(LinearLayout body){
        showBack=null;body.removeAllViews();pageTitle.setText(television?"தமிழ் நிகழ்ச்சிகள்":"நிகழ்ச்சிகள்");
        final String initialCategory=requestedShowCategory;requestedShowCategory=null;
        final PortalClient active=client;final int request=++showRequest;
        if(active==null){add(body,text("Connect your authorized portal first.",15));action(body,"Reload saved portal",()->reloadSavedPortal());return;}
        if(requestBusy){add(body,text("Another request is running.",15));action(body,"Retry",()->renderShows(body));return;}
        TextView message=text("Loading Tamil show categories…",15);add(body,message);
        worker.execute(()->{try{Map<String,String> cats=browseVodCategories(active);runOnUiThread(()->{
            if(!activeShow(active,request))return;
            LinkedHashMap<String,String> shows=new LinkedHashMap<>();for(Map.Entry<String,String> entry:cats.entrySet())if(showCategory(entry.getValue()))shows.put(entry.getKey(),entry.getValue());
            if(shows.isEmpty()){message.setText("No Tamil TV show or series category returned by provider.");action(body,"Refresh",()->renderShows(body));return;}
            if(initialCategory!=null&&shows.containsKey(initialCategory)){String initialQuery=requestedShowSearch==null?"":requestedShowSearch;requestedShowSearch=null;showList(body,active,shows,initialCategory,"0","0",initialQuery,shows.get(initialCategory),()->showPage(pearlShowOrigin),0);}else showHome(body,active,shows);
        });}catch(Exception e){runOnUiThread(()->{if(activeShow(active,request)){message.setText(movieError(e));action(body,"Retry",()->renderShows(body));}});}});
    }
    private void showHome(LinearLayout body,PortalClient active,Map<String,String> cats){
        if(client!=active||!"Shows".equals(screen))return;
        parkMenuFocus();showRequest++;showBack=null;body.removeAllViews();pageTitle.setText(television?"தமிழ் நிகழ்ச்சிகள்":"நிகழ்ச்சிகள்");
        add(body,heading("பிரபல நிகழ்ச்சிகள் / Popular shows",20));
        String[] popular={"Super Singer","Cooku with Comali","Bigg Boss Tamil","Sa Re Ga Ma Pa","Neeya Naana","Start Music"};
        LinearLayout row=null;int columns=television?3:2;
        for(int i=0;i<popular.length;i++){
            if(i%columns==0){row=new LinearLayout(this);body.addView(row);}
            final String name=popular[i];Button b=movieTile(name,"Find in provider catalogue");
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(4),dp(4),dp(4),dp(4));row.addView(b,lp);b.setOnClickListener(v->findShow(body,active,cats,name));
        }
        add(body,heading("அனைத்து நிகழ்ச்சிகள் / Browse categories",18));
        for(Map.Entry<String,String> e:cats.entrySet()){final String id=e.getKey(),label=e.getValue();action(body,label,()->showList(body,active,cats,id,"0","0","",label,()->showHome(body,active,cats),0));}
        action(body,"Refresh categories",()->renderShows(body));focusFirstContent(body);
    }
    private boolean tamilShowItem(PortalClient.ShowItem item){return AuditRouting.tamilShowItem(item);}
    private void findShow(LinearLayout body,PortalClient active,Map<String,String> cats,String name){
        status.setText("");parkMenuFocus();showRequest++;showBack=()->showHome(body,active,cats);body.removeAllViews();action(body,"‹ Shows",showBack);focusFirstContent(body);add(body,heading(name,20));
        TextView info=text("Searching provider categories…",14);add(body,info);final int request=showRequest;
        worker.execute(()->{
            List<PortalClient.ShowItem> found=new ArrayList<>();List<String> keys=new ArrayList<>();Set<String> seen=new HashSet<>();boolean incomplete=false;
            try{
                String wanted=showName(name);
                for(String cat:cats.keySet()){
                    Set<String> pages=new HashSet<>();boolean ended=false;int raw=0;
                    for(int page=1;page<=50;page++){
                        if(Thread.currentThread().isInterrupted())return;
                        PortalClient.ShowPage data=active.shows(cat,"0","0",name,page);
                        if(data.rawCount==0){ended=true;break;}
                        if(!pages.add(data.key)){ended=data.total>=0&&raw>=data.total;break;}raw+=data.rawCount;
                        for(PortalClient.ShowItem item:data.rows)if(tamilShowItem(item)&&showName(item.name).contains(wanted)&&seen.add(cat+"|"+item.id+"|"+item.name)){found.add(item);keys.add(cat);}
                        if((data.total>0&&raw>=data.total)||(data.lastPage>0&&page>=data.lastPage)){ended=true;break;}
                    }
                    if(!ended)incomplete=true;
                }
            }catch(Exception e){incomplete=true;}
            final boolean partial=incomplete;
            runOnUiThread(()->{if(!activeShow(active,request))return;
                info.setText(found.isEmpty()?"No matching show returned. Try browsing categories."+(partial?" Search incomplete.":""):found.size()+" matching entries"+(partial?" • Search incomplete":""));
                LinearLayout cards=column();body.addView(cards);for(int i=0;i<found.size();i++){final PortalClient.ShowItem item=found.get(i);final String cat=keys.get(i);appendShowCard(cards,active,item,0,()->selectShow(body,active,cats,cat,"0","0",item,()->findShow(body,active,cats,name),0));}if(!found.isEmpty())focusFirstContent(cards);
            });
        });
    }
    private String showName(String name){return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\u0B80-\\u0BFF]","");}
    private void showList(LinearLayout body,PortalClient active,Map<String,String> cats,String category,String movieId,String seasonId,String query,String title,Runnable back,int depth){
        if(client!=active||!"Shows".equals(screen))return;
        parkMenuFocus();int request=++showRequest;showBack=back;body.removeAllViews();action(body,"‹ Back",back);focusFirstContent(body);add(body,heading(title,20));
        if(depth==0){EditText searchShows=input("Search this category");add(body,searchShows);searchShows.setText(query);action(body,"Search",()->showList(body,active,cats,category,movieId,seasonId,searchShows.getText().toString().trim(),title,back,depth));}
        TextView info=text("Loading…",14);add(body,info);LinearLayout results=column();body.addView(results);
        Button more=button("Load more");add(body,more);
        final int[] page={1},raw={0};Set<String> seen=new HashSet<>(),pageKeys=new HashSet<>();
        Runnable load=()->{
            if(!activeShow(active,request)||!more.isEnabled()||requestBusy)return;more.setEnabled(false);int current=page[0];
            worker.execute(()->{try{PortalClient.ShowPage data=active.shows(category,movieId,seasonId,query,current);runOnUiThread(()->{
                if(!activeShow(active,request))return;boolean repeated=data.rawCount>0&&!pageKeys.add(data.key);
                if(!repeated){raw[0]+=data.rawCount;List<PortalClient.ShowItem> items=new ArrayList<>(data.rows);
                    boolean dates=!items.isEmpty();for(PortalClient.ShowItem item:items)if(item.added<=0)dates=false;if(dates&&!(depth==0&&(ORIGINALS.equals(pearlShowOrigin)||SHORTCUTS.equals(pearlShowOrigin))))items.sort((a,b)->Long.compare(b.added,a.added));
                    for(PortalClient.ShowItem item:items){String key=item.id+"|"+item.name+"|"+item.number;if(!seen.add(key))continue;
                        if(depth==0&&!AuditRouting.showEligible(item)&&!ORIGINALS.equals(pearlShowOrigin)&&!SHORTCUTS.equals(pearlShowOrigin))continue;
                        appendShowCard(results,active,item,depth,()->selectShow(body,active,cats,category,movieId,seasonId,item,()->showList(body,active,cats,category,movieId,seasonId,query,title,back,depth),depth));
                    }page[0]++;
                }
                boolean end=data.rawCount==0||repeated||(data.total>0&&raw[0]>=data.total)||(data.lastPage>0&&current>=data.lastPage)||current>=500;
                info.setText(seen.size()+" entries"+(repeated?" • Provider repeated a page":current>=500?" • Page limit reached":""));
                if(seen.isEmpty())info.setText("No entries returned for this selection.");
                more.setVisibility(end?View.GONE:View.VISIBLE);more.setEnabled(!end);if(current==1&&results.getChildCount()>0)focusFirstContent(results);
            });}catch(Exception e){runOnUiThread(()->{if(activeShow(active,request)){info.setText(movieError(e));more.setEnabled(true);}});}});
        };
        more.setOnClickListener(v->load.run());load.run();
    }
    private View appendShowCard(LinearLayout results,PortalClient active,PortalClient.ShowItem item,int depth,Runnable click){
        return appendShowCard(results,active,item,depth,"",click);
    }
    private View appendShowCard(LinearLayout results,PortalClient active,PortalClient.ShowItem item,int depth,String network,Runnable click){
        final int columns=television?(depth==0?6:4):2;
        LinearLayout row=null;int count=results.getChildCount();
        if(count>0&&results.getChildAt(count-1) instanceof LinearLayout){row=(LinearLayout)results.getChildAt(count-1);if(row.getChildCount()>=columns)row=null;}
        if(row==null){row=new LinearLayout(this);row.setClipChildren(false);results.addView(row,new LinearLayout.LayoutParams(-1,-2));}
        // A fixed fraction of the available screen width keeps the final row compact.
        LinearLayout tile=column();tile.setPadding(dp(8),dp(8),dp(8),dp(8));tile.setGravity(Gravity.CENTER_VERTICAL);tile.setBackground(cinematicShape(0xff263d58,0xff142133,TV_GOLD));tvFocus(tile);
        int screenWidth=uiWidthPx();int width=Math.max(dp(88),(screenWidth-dp(television?100:40))/columns-dp(10));int posterHeight=Math.round(Math.max(dp(40),width-dp(16))*1.5f);
        if(depth==0){ImageView poster=new ImageView(this);poster.setScaleType(ImageView.ScaleType.FIT_CENTER);poster.setBackgroundColor(0xff172539);tile.addView(poster,new LinearLayout.LayoutParams(-1,posterHeight));loadShowArtwork(active,item,network,poster,Math.max(dp(40),width-dp(16)),posterHeight);}
        TextView label=heading(item.name,depth==2?13:15);label.setMaxLines(3);label.setEllipsize(android.text.TextUtils.TruncateAt.END);tile.addView(label,new LinearLayout.LayoutParams(-1,-2));
        TextView meta=text(depth==2?"▶ Episode":depth==1?"Season":item.metadata.year,12);meta.setTextColor(MUTED);tile.addView(meta);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(width,depth==0?posterHeight+dp(88):dp(86));lp.setMargins(dp(4),dp(4),dp(4),dp(4));row.addView(tile,lp);tile.setContentDescription(item.name);tile.setOnClickListener(v->click.run());return tile;
    }
    private static final java.util.regex.Pattern EPISODE_ORDINAL=java.util.regex.Pattern.compile("(?i)\\bE(?:P(?:ISODE)?)?\\s*0*([0-9]{1,7})\\b");
    private int episodeOrdinal(String title){
        java.util.regex.Matcher m=EPISODE_ORDINAL.matcher(title);
        if(m.find())try{return Integer.parseInt(m.group(1));}catch(NumberFormatException ignored){}return -1;
    }
    private void renderShowDetail(LinearLayout body,PortalClient active,Map<String,String> cats,String category,PortalClient.ShowItem parent,Runnable back){
        if(client!=active||!"Shows".equals(screen))return;
        status.setText("");parkMenuFocus();final int request=++showRequest;showBack=back;body.removeAllViews();pageTitle.setText(television?parent.name:"நிகழ்ச்சிகள்");
        action(body,"‹ Back to titles",back);
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);add(body,header);
        ImageView poster=new ImageView(this);poster.setScaleType(ImageView.ScaleType.FIT_CENTER);header.addView(poster,new LinearLayout.LayoutParams(dp(102),dp(153)));loadShowArtwork(active,parent,"",poster,dp(102),dp(153));
        LinearLayout details=column();details.setPadding(dp(14),0,dp(6),0);header.addView(details,new LinearLayout.LayoutParams(0,-2,1));add(details,heading(parent.name,24));
        add(details,text(parent.metadata.year+(parent.metadata.genre.isEmpty()?"":" • "+parent.metadata.genre),14));TextView desc=text(parent.metadata.description,13);desc.setMaxLines(3);desc.setEllipsize(android.text.TextUtils.TruncateAt.END);add(details,desc);
        add(body,heading("பருவங்கள் / Seasons",17));HorizontalScrollView horizontal=new HorizontalScrollView(this);horizontal.setHorizontalScrollBarEnabled(false);add(body,horizontal);LinearLayout seasons=new LinearLayout(this);horizontal.addView(seasons);
        TextView info=text("Loading seasons…",13);add(body,info);LinearLayout results=column();body.addView(results);Button more=button("Load more episodes");add(body,more);more.setVisibility(View.GONE);
        final int[] generation={0};
        worker.execute(()->{try{
            List<PortalClient.ShowItem> seasonRows=new ArrayList<>();Set<String> pageKeys=new HashSet<>(),ids=new HashSet<>();int raw=0;
            for(int page=1;page<=30;page++){PortalClient.ShowPage data=active.shows(category,parent.id,"0","",page);if(data.rawCount==0||!pageKeys.add(data.key))break;raw+=data.rawCount;for(PortalClient.ShowItem item:data.rows)if(!item.id.isEmpty()&&ids.add(item.id))seasonRows.add(item);if(data.total>=0&&raw>=data.total)break;}
            runOnUiThread(()->{
                if(!activeShow(active,request))return;
                if(seasonRows.isEmpty()){info.setText("No seasons returned by provider.");return;}
                for(PortalClient.ShowItem season:seasonRows){
                    Button button=button(season.number.isEmpty()?season.name:"S"+season.number);button.setSingleLine(true);button.setBackground(cinematicShape(0xff30435c,0xff192738,TV_GOLD));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(48));lp.setMargins(dp(4),0,dp(4),0);seasons.addView(button,lp);
                    button.setOnClickListener(v->{
                        for(int i=0;i<seasons.getChildCount();i++)((Button)seasons.getChildAt(i)).setTextColor(seasons.getChildAt(i)==button?TV_GOLD:FG);
                        loadShowSeason(active,request,++generation[0],generation,category,parent,season,info,results,more);
                    });
                }
                View first=seasons.getChildAt(0);focusContent(first);first.performClick();
            });
        }catch(Exception e){runOnUiThread(()->{if(activeShow(active,request))info.setText("Season request failed. Use Back and retry.");});}});
    }
    private void loadShowSeason(PortalClient active,int request,int generation,int[] currentGeneration,String category,PortalClient.ShowItem parent,PortalClient.ShowItem season,TextView info,LinearLayout results,Button more){
        results.removeAllViews();info.setText("Loading "+season.name+"…");more.setVisibility(View.VISIBLE);more.setEnabled(true);more.setText("Load more episodes");
        final int[] page={1},raw={0};final Set<String> seen=new HashSet<>(),pageKeys=new HashSet<>();
        final Runnable[] load={null};load[0]=()->{
            if(!activeShow(active,request)||generation!=currentGeneration[0]||requestBusy||!more.isEnabled()||movieDialog!=null)return;
            more.setEnabled(false);final int next=page[0];
            worker.execute(()->{try{
                PortalClient.ShowPage data=active.shows(category,parent.id,season.id,"",next);
                runOnUiThread(()->{
                    if(!activeShow(active,request)||generation!=currentGeneration[0])return;
                    boolean repeated=data.rawCount>0&&!pageKeys.add(data.key);
                    if(!repeated){raw[0]+=data.rawCount;List<PortalClient.ShowItem> items=new ArrayList<>(data.rows);
                        boolean numbered=!items.isEmpty();for(PortalClient.ShowItem item:items)if(episodeOrdinal(item.name)<0)numbered=false;
                        if(numbered)items.sort((a,b)->Integer.compare(episodeOrdinal(b.name),episodeOrdinal(a.name)));
                        for(PortalClient.ShowItem episode:items){if(!seen.add(episode.id+"|"+episode.name))continue;appendShowCard(results,active,episode,2,()->playShow(active,category,parent.id,season.id,episode,"",true));}
                        page[0]++;
                    }
                    info.setText(season.name+" • "+seen.size()+(data.total>=0?" / "+data.total:"")+" episodes"+(repeated?" • repeated page":""));
                    boolean end=data.rawCount==0||repeated||(data.total>0&&raw[0]>=data.total)||(data.lastPage>0&&next>=data.lastPage)||next>=500;
                    more.setVisibility(end?View.GONE:View.VISIBLE);more.setEnabled(!end);
                    // Load additional episodes only on request.
                });
            }catch(Exception e){runOnUiThread(()->{if(activeShow(active,request)&&generation==currentGeneration[0]){info.setText("Episode request failed. Retry loading.");more.setEnabled(true);}});}});
        };
        more.setOnClickListener(v->load[0].run());load[0].run();
    }
    private void selectShow(LinearLayout body,PortalClient active,Map<String,String> cats,String category,String movieId,String seasonId,PortalClient.ShowItem item,Runnable back,int depth){
        if(depth==0&&item.series&&!item.id.isEmpty()&&!"0".equals(item.id)){renderShowDetail(body,active,cats,category,item,back);return;}
        // A provider may label even individual episode rows as is_series=1.
        if(depth>=2){playShow(active,category,movieId,seasonId,item,"",true);return;}
        if(!item.episodeNumbers.isEmpty()&&!item.command.isEmpty()){
            parkMenuFocus();showRequest++;showBack=back;body.removeAllViews();action(body,"‹ Back",back);add(body,heading(item.name,20));
            List<String> numbers=new ArrayList<>(item.episodeNumbers);numbers.sort((a,b)->Integer.compare(Integer.parseInt(b),Integer.parseInt(a)));
            for(String n:numbers){PortalClient.ShowItem episode=new PortalClient.ShowItem(item,n);action(body,episode.name,()->playShow(active,category,depth==0?item.id:movieId,item.id,episode,n,true));}if(body.getChildCount()>2)focusContent(body.getChildAt(2));else focusFirstContent(body);return;
        }
        if(depth<2&&(item.series||item.command.isEmpty()||depth==1)&&!item.id.isEmpty()&&!item.id.equals("0")){
            showList(body,active,cats,category,depth==0?item.id:movieId,depth==0?"0":item.id,"",item.name,back,depth+1);return;
        }
        if(!item.command.isEmpty()&&!item.series){playShow(active,category,movieId,seasonId,item,"",false);return;}
        status.setText("Provider did not return playable episode details.");
    }
    private void playShow(PortalClient active,String category,String movieId,String seasonId,PortalClient.ShowItem item,String number,boolean leaf){
        if(client!=active||!"Shows".equals(screen)||requestBusy)return;
        final android.view.View episodeFocus=getCurrentFocus();final int request=showRequest;busy(true);status.setText("Opening episode…");
        final String resume="show_progress_"+favouriteScope+"_"+category+"_"+movieId+"_"+seasonId+"_"+item.id+"_"+number+"_"+item.name.hashCode();
        worker.execute(()->{try{String url=active.resolveShow(category,movieId,seasonId,item,number,leaf);runOnUiThread(()->{
            if(isDestroyed())return;busy(false);if(!activeShow(active,request)||!foreground)return;
            playStream(url,item.name);if(player!=null){showResumeKey=resume;long position=getPreferences(MODE_PRIVATE).getLong(resume,0);if(position>0)player.seekTo(position);openMoviePlayer(item.name,episodeFocus);}
        });}catch(Exception e){runOnUiThread(()->{if(!isDestroyed()){busy(false);if(activeShow(active,request))status.setText(movieError(e));}});}});
    }
    private void saveShowProgress(){
        if(showResumeKey.isEmpty())return;
        if(player!=null){long pos=Math.max(0,player.getCurrentPosition());long duration=player.getDuration();if(duration>0&&duration-pos<30000)pos=0;getPreferences(MODE_PRIVATE).edit().putLong(showResumeKey,pos).apply();}
        showResumeKey="";
    }
    private void renderMovies(LinearLayout body){
        movieBrowse=null;movieBack=null;
        final String initialGroup=requestedMovieGroup;requestedMovieGroup=null;
        final int request=++movieRequest;
        final PortalClient active=client;
        if(active==null){LinearLayout c=card(body);c.addView(heading("Movies",20));c.addView(text("Connect your saved portal to browse its movie library.",14));action(c,"Reload saved portal",()->reloadSavedPortal());return;}
        if(!connect.isEnabled()){LinearLayout c=card(body);c.addView(text("Another portal request is running.",14));action(c,"Retry",()->showPage("Movies"));return;}
        LinearLayout c=card(body);c.addView(heading("Movie categories",20));
        TextView message=text("Loading categories from your portal…",13);message.setTextColor(MUTED);add(c,message);
        worker.execute(()->{try{Map<String,String> cats=browseVodCategories(active);runOnUiThread(()->{
            if(!validMovieRequest(active,request))return;
            if(initialGroup!=null)renderMovieCategories(body,active,cats,initialGroup);else renderMovieGroups(body,active,cats);
        });}catch(Exception e){runOnUiThread(()->{if(!validMovieRequest(active,request))return;
            message.setText(movieError(e));action(c,"Retry",()->showPage("Movies"));});}});
    }
    private boolean validMovieRequest(PortalClient active,int request){
        return !isDestroyed()&&client==active&&"Movies".equals(screen)&&movieRequest==request;
    }
    private boolean movieGroupMatches(String label,String group){return AuditRouting.movieGroupMatches(label,group);}
    private String movieGroupTitle(String group){
        return "tamil".equals(group)?"தமிழ் Movies":"english".equals(group)?"English Movies":"All Movies";
    }
    private Button movieTile(String label,String subtitle){
        Button tile=button(label+"\n"+subtitle);tile.setTextSize(television?18:16);tile.setAllCaps(false);tile.setMaxLines(4);tile.setPadding(dp(12),dp(12),dp(12),dp(12));tile.setMinHeight(dp(90));if(television){tile.setBackground(cinematicShape(0xff263d58,0xff142133,ACCENT));tvFocus(tile);}else{tile.setBackground(cinematicShape(0xff35466b,0xff1c243b,TV_GOLD));tile.setMinHeight(dp(96));}return tile;
    }
    private void renderMovieGroups(LinearLayout body,PortalClient active,Map<String,String> cats){
        if(client!=active||!"Movies".equals(screen))return;
        parkMenuFocus();tvCatalogueChrome(false);movieBrowse=null;movieRequest++;movieBack=null;body.removeAllViews();pageTitle.setText("Movies");
        TextView h=heading(television?"மொழியைத் தேர்ந்தெடுக்கவும் / Browse by language":"Browse by language",21);add(body,h);
        String[] groups={"tamil"};
        LinearLayout movieRow=null;if(television){movieRow=new LinearLayout(this);movieRow.setClipChildren(false);body.addView(movieRow);}
        for(String group:groups){
            int count=0;for(Map.Entry<String,String> entry:cats.entrySet())if(!"*".equals(entry.getKey())&&movieGroupMatches(entry.getValue(),group))count++;
            Button tile=movieTile(movieGroupTitle(group),count+" provider categories");
            if(television){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(136),1);lp.setMargins(dp(7),dp(6),dp(7),dp(6));movieRow.addView(tile,lp);}else add(body,tile);tile.setOnClickListener(v->renderMovieCategories(body,active,cats,group));if(television&&"tamil".equals(group))focusContent(tile);
        }
    }
    private int movieCategoryRank(String label){
        String l=label.toLowerCase(Locale.ROOT);
        if(l.contains("cam"))return 90;if(l.contains("latest"))return 0;if(l.contains("4k"))return 1;if(l.contains("collection"))return 2;if(l.contains("dub"))return 3;
        if(l.contains("netflix"))return 4;if(l.contains("prime"))return 5;if(l.contains("hotstar"))return 6;if(l.contains("aha"))return 7;return 20;
    }
    private List<Map.Entry<String,String>> sortedMovieCategories(Map<String,String> cats,String group){
        List<Map.Entry<String,String>> entries=new ArrayList<>(cats.entrySet());if("tamil".equals(group))entries.sort(Comparator.comparingInt(a->movieCategoryRank(a.getValue())));return entries;
    }
    private void renderMovieCategories(LinearLayout body,PortalClient active,Map<String,String> cats,String group){
        if(client!=active||!"Movies".equals(screen))return;
        tvCatalogueChrome(false);parkMenuFocus();movieBrowse=null;movieRequest++;movieBack=()->renderMovieGroups(body,active,cats);body.removeAllViews();pageTitle.setText(movieGroupTitle(group));
        action(body,"‹ All movie sections",movieBack);
        add(body,heading(television?"பிரிவைத் தேர்ந்தெடுக்கவும் / Select a category":"Select a category",20));
        action(body,"↻ Refresh movie categories",()->{requestedMovieGroup=group;showPage("Movies");});
        EditText categorySearch=input("Search categories");add(body,categorySearch);
        TextView count=text("",13);count.setTextColor(MUTED);add(body,count);
        LinearLayout grid=column();body.addView(grid);
        Runnable populate=()->{
            grid.removeAllViews();String q=categorySearch.getText().toString().trim().toLowerCase(Locale.ROOT);
            LinearLayout row=null;int n=0;int columns=television?4:2;
            for(Map.Entry<String,String> entry:sortedMovieCategories(cats,group)){
                final String id=entry.getKey(),label=entry.getValue();
                if("*".equals(id)&&!"all".equals(group))continue;
                if(!movieGroupMatches(label,group)||!label.toLowerCase(Locale.ROOT).contains(q))continue;
                if(n%columns==0){row=new LinearLayout(this);grid.addView(row,new LinearLayout.LayoutParams(-1,-2));}
                String artKey=pearlMovieKey(label);View tile;if(television&&!artKey.isEmpty()){tile=pearlTile("04_Movies/"+artKey,label,()->renderMovieCatalogue(body,active,cats,group,id,label));}else tile=movieTile(label,television?"திரைப்படங்கள்":"Browse movies");
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,television?dp(112):-2,1);lp.setMargins(dp(3),dp(3),dp(3),dp(3));row.addView(tile,lp);
                tile.setOnClickListener(v->renderMovieCatalogue(body,active,cats,group,id,label));n++;
            }
            if(row!=null)for(int i=n%columns;i>0&&i<columns;i++)row.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
            count.setText(n+" categories");
            if(n==0)add(grid,text("No matching categories returned by your provider.",14));
        };
        categorySearch.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){populate.run();}public void afterTextChanged(Editable e){}});
        populate.run();if(firstContentControl(grid)!=null)focusFirstContent(grid);else focusFirstContent(body);
    }
    private void renderMovieCatalogue(LinearLayout body,PortalClient active,Map<String,String> cats,String group,String category,String label){
        if(client!=active||!"Movies".equals(screen))return;
        if(seriesCategory(label)){if(showCategory(label)){requestedShowCategory=category;showPage("Shows");}else status.setText("This is a series category, not a movie category.");return;}
        movieBrowse=null;movieRequest++;movieBack=()->renderMovieCategories(body,active,cats,group);body.removeAllViews();pageTitle.setText(movieGroupTitle(group));
        if(widePearl()){renderTvMovieCatalogue(body,active,category,label);return;}

        renderMobileMovieGrid(body,active,cats,group,category,label);
    }
    private void restoreCatalogueScroll(LinearLayout body){if(body.getParent()==pageOther){pageOther.removeView(body);scroller(pageOther,body);}}
    private void renderMobileMovieGrid(LinearLayout body,PortalClient active,Map<String,String> cats,String group,String category,String label){
        if(body.getParent() instanceof ScrollView){ScrollView original=(ScrollView)body.getParent();original.removeView(body);if(original.getParent()==pageOther){pageOther.removeView(original);pageOther.addView(body,new LinearLayout.LayoutParams(-1,-1));}else original.addView(body);}
        root.setBackgroundColor(PEARL);body.setBackgroundColor(PEARL);pageTitle.setTextColor(NAVY);status.setTextColor(NAVY);
        movieBack=()->{restoreCatalogueScroll(body);renderMovieCategories(body,active,cats,group);};
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);body.addView(header,new LinearLayout.LayoutParams(-1,-2));
        Button back=button("‹");back.setTextColor(NAVY);back.setBackground(focusShape(0xffe6edf7,12));back.setContentDescription("Back to categories");header.addView(back,new LinearLayout.LayoutParams(dp(48),dp(48)));back.setOnClickListener(v->{if(movieBack!=null)movieBack.run();});
        TextView title=heading(label,18);title.setTextColor(NAVY);title.setMaxLines(2);title.setPadding(dp(8),0,dp(6),0);if(android.os.Build.VERSION.SDK_INT>=26)title.setAutoSizeTextTypeUniformWithConfiguration(14,18,1,android.util.TypedValue.COMPLEX_UNIT_SP);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        final boolean[] newestFirst={true};Button sort=button("Recent ↓");sort.setContentDescription("Sort movies, recently added first");sort.setTextColor(NAVY);sort.setBackground(focusShape(0xffe6edf7,12));header.addView(sort,new LinearLayout.LayoutParams(dp(90),dp(48)));
        LinearLayout searchRow=new LinearLayout(this);searchRow.setGravity(Gravity.CENTER_VERTICAL);body.addView(searchRow,new LinearLayout.LayoutParams(-1,-2));
        EditText query=input("Search this category");query.setTextColor(NAVY);query.setHintTextColor(0xff687a91);query.setBackground(focusShape(0xffffffff,12));query.setText(requestedSportQuery);requestedSportQuery="";searchRow.addView(query,new LinearLayout.LayoutParams(0,dp(46),1));
        Button find=button("Search");find.setTextColor(NAVY);find.setBackground(focusShape(0xffe6edf7,12));searchRow.addView(find,new LinearLayout.LayoutParams(dp(74),dp(46)));
        TextView message=text("",12);message.setTextColor(NAVY);add(body,message);
        GridView grid=new GridView(this);grid.setNumColumns(2);grid.setVerticalSpacing(dp(9));grid.setHorizontalSpacing(dp(9));grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);grid.setClipToPadding(false);grid.setPadding(dp(3),dp(4),dp(3),dp(6));grid.setSelector(shape(0x204876a5,0xff8aa9d0,10));grid.setDrawSelectorOnTop(false);
        body.addView(grid,new LinearLayout.LayoutParams(-1,0,1));
        Button more=button("Load more");more.setTextColor(NAVY);more.setBackground(focusShape(0xffe6edf7,12));body.addView(more,new LinearLayout.LayoutParams(-1,dp(46)));
        Runnable searchAction=()->{
            MovieBrowse b=new MovieBrowse(active,category,query.getText().toString().trim(),null,message,more,newestFirst[0]);movieBrowse=b;b.grid=grid;
            b.adapter=new BaseAdapter(){
                @Override public int getCount(){return b.shown.size();}
                @Override public Object getItem(int position){return b.shown.get(position);}
                @Override public long getItemId(int position){return b.stableIds.getOrDefault(movieKey(b.shown.get(position)),(long)position);}
                @Override public boolean hasStableIds(){return true;}
                @Override public View getView(int position,View convert,ViewGroup parent){
                    LinearLayout tile;ImageView poster;TextView caption,year;
                    if(convert instanceof LinearLayout&&((LinearLayout)convert).getChildCount()==3){tile=(LinearLayout)convert;poster=(ImageView)tile.getChildAt(0);caption=(TextView)tile.getChildAt(1);year=(TextView)tile.getChildAt(2);}
                    else{tile=column();tile.setPadding(dp(6),dp(6),dp(6),dp(6));tile.setBackground(shape(0xffffffff,0xffd5e0ef,12));tile.setLayoutParams(new AbsListView.LayoutParams(-1,-2));
                        poster=new ImageView(MainActivity.this);poster.setScaleType(ImageView.ScaleType.FIT_CENTER);poster.setBackground(shape(0xffe2e9f2,0xffd6e1ef,8));tile.addView(poster,new LinearLayout.LayoutParams(-1,dp(200)));
                        caption=heading("",14);caption.setTextColor(NAVY);caption.setMaxLines(2);caption.setEllipsize(android.text.TextUtils.TruncateAt.END);caption.setPadding(dp(3),dp(5),dp(3),0);tile.addView(caption,new LinearLayout.LayoutParams(-1,dp(43)));
                        year=text("",12);year.setTextColor(0xff64758a);year.setPadding(dp(3),0,dp(3),0);tile.addView(year,new LinearLayout.LayoutParams(-1,dp(19)));}
                    PortalClient.Movie movie=b.shown.get(position);caption.setText(movie.name);year.setText(movie.year);tile.setContentDescription(movie.name);
                    int w=grid.getColumnWidth();if(w<dp(60))w=Math.max(dp(100),(uiWidthPx()-dp(45))/2);w=Math.max(dp(65),w-dp(12));
                    int h=Math.round(w*(sportPosters?9f/16f:1.5f));if(poster.getLayoutParams().height!=h){poster.getLayoutParams().height=h;poster.requestLayout();}
                    loadArtwork(active,movie,poster,w,h);return tile;
                }
            };
            grid.setAdapter(b.adapter);grid.setOnItemClickListener((parent,v,pos,id)->{if(activeBrowse(b)&&pos<b.shown.size()){b.selectedIndex=pos;movieDetails(b.active,b.shown.get(pos));}});
            grid.setOnScrollListener(new AbsListView.OnScrollListener(){public void onScrollStateChanged(AbsListView v,int state){}public void onScroll(AbsListView v,int first,int visible,int total){if(total>0&&first>0&&first+visible>=total-2&&!b.failed)loadMoreMovies(b);}});
            more.setOnClickListener(v->loadMoreMovies(b));loadMoreMovies(b);
        };
        sort.setOnClickListener(v->new android.app.AlertDialog.Builder(this).setTitle("Sort movies").setSingleChoiceItems(new String[]{"Recently added first","Provider order"},newestFirst[0]?0:1,(d,which)->{d.dismiss();if(newestFirst[0]==(which==0))return;newestFirst[0]=which==0;sort.setText(newestFirst[0]?"Recent ↓":"Provider ↓");searchAction.run();}).setNegativeButton("Cancel",null).show());
        find.setOnClickListener(v->searchAction.run());searchAction.run();
    }

    private int artworkBucket(int pixels,int limit){return Math.max(128,Math.min(limit,((Math.max(128,pixels)+127)/128)*128));}
    private void loadArtwork(PortalClient active,PortalClient.Movie movie,ImageView image){
        int w=image.getWidth(),h=image.getHeight();ViewGroup.LayoutParams lp=image.getLayoutParams();
        if(h<=0&&lp!=null&&lp.height>0)h=lp.height;if(w<=0&&lp!=null&&lp.width>0)w=lp.width;
        if(w<=0&&h>0)w=Math.round(h*2f/3f);if(h<=0&&w>0)h=Math.round(w*1.5f);
        if(w<=0||h<=0){w=Math.max(dp(100),uiWidthPx()/(television?5:2));h=Math.round(w*1.5f);}
        loadArtwork(active,movie,image,w,h);
    }
    private void loadArtwork(PortalClient active,PortalClient.Movie movie,ImageView image,int width,int height){
        bindArtwork(active,active.posterUrls(movie),getPreferences(MODE_PRIVATE).getBoolean("verified_external_artwork",true)?movie.filmArt:null,image,width,height,true,false);
    }
    private void loadShowArtwork(PortalClient active,PortalClient.ShowItem item,String claimedNetwork,ImageView image,int width,int height){
        VerifiedPosters.Match match=null;
        if(item.series&&getPreferences(MODE_PRIVATE).getBoolean("verified_external_artwork",true)){
            match=VerifiedPosters.findForCatalogue(item.name,item.metadata.year,claimedNetwork);
        }
        bindArtwork(active,active.posterUrls(item.metadata),LocalPosters.match(item.sourceFolder,item.id,item.name,item.metadata.year,match==null?null:match.reference()),image,width,height,true,false);
    }
    private void loadArtworkUrl(PortalClient active,String url,ImageView image,int width,int height){
        bindArtwork(active,url.isEmpty()?Collections.emptyList():Collections.singletonList(url),null,image,width,height,false,true);
    }
    private void bindArtwork(PortalClient active,List<String> urls,ExternalArtworkRef fallback,ImageView image,int width,int height,boolean placeholder,boolean logo){
        int w=artworkBucket(width,1280),h=artworkBucket(height,1920);
        String scope=favouriteScope;
        String key=ArtworkStore.digest(scope+"|"+urls.toString()+"|"+(fallback==null?"":fallback.url+"|"+fallback.asset)+"|"+w+"x"+h+"|"+logo);
        if(key.equals(image.getTag())&&image.getDrawable() instanceof android.graphics.drawable.BitmapDrawable)return;
        if(!key.equals(image.getTag())){
            image.setTag(key);
            image.setImageDrawable(placeholder?new ArtworkPlaceholder(urls.isEmpty()&&fallback==null?(logo?"Logo unavailable":"Poster unavailable"):(logo?"Loading logo…":"Loading poster…")):null);
            if(placeholder&&urls.isEmpty()&&fallback==null)artworkFailures++;
        }
        if(urls.isEmpty()&&fallback==null)return;
        if(artworkStore==null)artworkStore=new ArtworkStore(new java.io.File(getFilesDir(),"poster-cache-v2"),getAssets());
        enqueueArtwork(active,scope,urls,fallback,image,w,h,key,placeholder,logo,0,0);
    }
    private void enqueueArtwork(PortalClient active,String scope,List<String> urls,ExternalArtworkRef fallback,ImageView image,int width,int height,String key,boolean placeholder,boolean logo,int retry,int queueRetry){
        if(isDestroyed()||active!=client||!key.equals(image.getTag()))return;
        android.graphics.Bitmap cached=artworkCache.get(key);if(cached!=null){image.setImageBitmap(cached);return;}
        List<java.lang.ref.WeakReference<ImageView>> pending=artworkPending.get(key);
        if(pending!=null){for(java.lang.ref.WeakReference<ImageView> ref:pending)if(ref.get()==image)return;pending.add(new java.lang.ref.WeakReference<>(image));return;}
        pending=new ArrayList<>();pending.add(new java.lang.ref.WeakReference<>(image));artworkPending.put(key,pending);
        final ArtworkStore store=artworkStore;final boolean allowHttp=httpPlaybackAccepted;
        try{
            artworkWorker.execute(()->{
                final ArtworkStore.Result result=store.loadWithFallback(scope,urls,fallback,width,height,allowHttp,active::artworkHeaders);
                runOnUiThread(()->{
                    List<java.lang.ref.WeakReference<ImageView>> targets=artworkPending.remove(key);
                    if(isDestroyed()||active!=client||targets==null)return;
                    if(result.bitmap!=null){
                        artworkCache.put(key,result.bitmap);artworkLoaded++;if(result.cached)artworkDiskHits++;if(result.reason.startsWith("External: "))artworkExternalHits++;
                        for(java.lang.ref.WeakReference<ImageView> ref:targets){ImageView view=ref.get();if(view!=null&&key.equals(view.getTag()))view.setImageBitmap(result.bitmap);}
                        return;
                    }
                    if(retry==0&&result.retry){
                        for(java.lang.ref.WeakReference<ImageView> ref:targets){
                            ImageView view=ref.get();if(view==null||!key.equals(view.getTag()))continue;
                            if(placeholder)view.setImageDrawable(new ArtworkPlaceholder(logo?"Retrying logo…":"Retrying poster…"));
                            artworkHandler.postDelayed(()->{ImageView target=ref.get();if(target!=null&&target.isAttachedToWindow())enqueueArtwork(active,scope,urls,fallback,target,width,height,key,placeholder,logo,retry+1,0);},
                                "Image HTTP 429".equals(result.reason)?30000:2500);
                        }
                    }else{
                        artworkFailures++;
                        for(java.lang.ref.WeakReference<ImageView> ref:targets){ImageView view=ref.get();if(placeholder&&view!=null&&key.equals(view.getTag()))view.setImageDrawable(new ArtworkPlaceholder(logo?"Logo unavailable":"Poster unavailable"));}
                    }
                });
            });
        }catch(RejectedExecutionException busy){
            artworkPending.remove(key);
            // Never permanently drop a visible card merely because the worker queue was full.
            java.lang.ref.WeakReference<ImageView> ref=new java.lang.ref.WeakReference<>(image);
            if(queueRetry<20)artworkHandler.postDelayed(()->{ImageView target=ref.get();if(target!=null&&target.isAttachedToWindow())enqueueArtwork(active,scope,urls,fallback,target,width,height,key,placeholder,logo,retry,queueRetry+1);},1500);
            else if(placeholder)image.setImageDrawable(new ArtworkPlaceholder(logo?"Logo unavailable":"Poster unavailable"));
        }
    }
    private void tvCatalogueChrome(boolean catalogue){
        if(!widePearl())return;toolbar.setVisibility(catalogue?View.GONE:View.VISIBLE);nav.setVisibility(catalogue||"Activation".equals(screen)?View.GONE:View.VISIBLE);
    }
    private void renderTvMovieCatalogue(LinearLayout body,PortalClient active,String category,String label){
        tvCatalogueChrome(true);pageTitle.setText(label);
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);body.addView(header,new LinearLayout.LayoutParams(-1,dp(48)));
        Button back=button("‹ பிரிவுகள்");header.addView(back);back.setContentDescription("Categories / பிரிவுகள்");back.setOnClickListener(v->movieBack.run());focusContent(back);
        TextView title=heading(label,20);title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        Button sort=button("வரிசை ↓");sort.setContentDescription("Sort: Date added, newest first");header.addView(sort);
        Button searchButton=button("தேடல்");searchButton.setContentDescription("Search movies / தேடல்");header.addView(searchButton);
        TextView counter=heading("0 movies",14);counter.setPadding(dp(8),0,dp(8),0);header.addView(counter);
        Button refresh=button("↻");refresh.setContentDescription("Refresh category");header.addView(refresh,new LinearLayout.LayoutParams(dp(48),dp(44)));
        TextView message=text("",12);message.setTextColor(MUTED);message.setSingleLine(true);message.setEllipsize(android.text.TextUtils.TruncateAt.END);add(body,message);
        LinearLayout split=new LinearLayout(this);split.setPadding(0,dp(4),0,dp(4));body.addView(split,new LinearLayout.LayoutParams(-1,dp(360)));
        LinearLayout left=column();left.setPadding(dp(5),dp(5),dp(5),dp(5));left.setBackground(shape(0xff101925,0xff354253,12));split.addView(left,new LinearLayout.LayoutParams(0,-1,8));
        GridView grid=new GridView(this);grid.setNumColumns(sportPosters?4:6);grid.setHorizontalSpacing(dp(6));grid.setVerticalSpacing(dp(6));grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);grid.setSelector(shape(0x1855a7ff,ACCENT,8));grid.setDrawSelectorOnTop(true);grid.setFocusable(true);grid.setFocusableInTouchMode(true);grid.setClipToPadding(false);grid.setPadding(dp(4),dp(4),dp(4),dp(4));left.addView(grid,new LinearLayout.LayoutParams(-1,0,1));
        Button more=button("Load more movies");left.addView(more,new LinearLayout.LayoutParams(-1,dp(42)));
        LinearLayout detail=column();detail.setPadding(dp(12),dp(12),dp(12),dp(12));detail.setBackground(shape(0xff101925,0xff354253,12));LinearLayout.LayoutParams detailLp=new LinearLayout.LayoutParams(0,-1,3);detailLp.setMargins(dp(10),0,0,0);split.addView(detail,detailLp);
        ImageView hero=new ImageView(this);hero.setScaleType(ImageView.ScaleType.FIT_CENTER);hero.setBackground(shape(0xff202c3d,0,8));detail.addView(hero,new LinearLayout.LayoutParams(-1,0,5));
        TextView name=heading("திரைப்படத்தைத் தேர்வு செய்யவும்",18);name.setMaxLines(2);add(detail,name);
        TextView meta=text("",12);meta.setTextColor(MUTED);add(detail,meta);
        TextView description=text("",13);description.setMaxLines(6);description.setEllipsize(android.text.TextUtils.TruncateAt.END);add(detail,description);
        Button playMovie=button("▶ பார்க்க / Play");primary(playMovie);add(detail,playMovie);playMovie.setEnabled(false);
        final boolean[] newest={true};final String[] query={requestedSportQuery};requestedSportQuery="";final PortalClient.Movie[] selectedMovie={null};
        Runnable searchAction=()->{
            MovieBrowse b=new MovieBrowse(active,category,query[0],null,message,more,newest[0]);movieBrowse=b;b.grid=grid;b.counter=counter;b.selectedIndex=0;
            selectedMovie[0]=null;playMovie.setEnabled(false);name.setText("திரைப்படத்தைத் தேர்வு செய்யவும்");meta.setText("");description.setText("");hero.setTag("");hero.setImageDrawable(null);
            b.adapter=new BaseAdapter(){
                public int getCount(){return b.shown.size();}
                public Object getItem(int position){return b.shown.get(position);}
                public long getItemId(int position){return b.stableIds.getOrDefault(movieKey(b.shown.get(position)),(long)position);}
                public boolean hasStableIds(){return true;}
                public View getView(int position,View old,android.view.ViewGroup parent){
                    LinearLayout tile;ImageView art;TextView caption;
                    if(old instanceof LinearLayout){tile=(LinearLayout)old;art=(ImageView)tile.getChildAt(0);caption=(TextView)tile.getChildAt(1);}else{
                        tile=column();tile.setPadding(dp(3),dp(3),dp(3),dp(4));
                        art=new ImageView(MainActivity.this);art.setScaleType(ImageView.ScaleType.FIT_CENTER);art.setBackground(shape(0xff26364b,0,8));tile.addView(art,new LinearLayout.LayoutParams(-1,dp(112)));
                        caption=text("",12);caption.setSingleLine(true);caption.setEllipsize(android.text.TextUtils.TruncateAt.END);tile.addView(caption,new LinearLayout.LayoutParams(-1,dp(24)));
                    }
                    PortalClient.Movie m=b.shown.get(position);caption.setText(m.name);tile.setContentDescription(m.name);int width=grid.getColumnWidth();if(width>dp(30)){int height=Math.round((width-dp(6))*(sportPosters?9f/16f:1.5f));if(art.getLayoutParams().height!=height){art.getLayoutParams().height=height;art.requestLayout();}}loadArtwork(active,m,art);return tile;
                }
            };
            grid.setAdapter(b.adapter);grid.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
                public void onItemSelected(AdapterView<?> parent,View view,int pos,long id){
                    if(!activeBrowse(b)||pos<0||pos>=b.shown.size())return;b.selectedIndex=pos;
                    PortalClient.Movie m=b.shown.get(pos);selectedMovie[0]=m;name.setText(m.name);List<String> fields=new ArrayList<>();
                    if(!m.year.isEmpty())fields.add(m.year);if(!m.rating.isEmpty())fields.add("★ "+m.rating);if(!m.duration.isEmpty())fields.add(m.duration);if(!m.genre.isEmpty())fields.add(m.genre);
                    meta.setText(android.text.TextUtils.join(" | ",fields));description.setText(m.description.isEmpty()?"No description available for this title.":m.description);loadArtwork(active,m,hero);playMovie.setEnabled(true);updateMovieCounter(b);
                    if(pos>=b.shown.size()-3&&!b.failed&&pos>0)loadMoreMovies(b);
                }
                public void onNothingSelected(AdapterView<?> parent){}
            });
            grid.setOnItemClickListener((parent,view,pos,id)->{if(activeBrowse(b)&&pos>=0&&pos<b.shown.size())openMovie(active,b.shown.get(pos));});
            grid.setOnScrollListener(new AbsListView.OnScrollListener(){public void onScrollStateChanged(AbsListView v,int state){}public void onScroll(AbsListView v,int first,int visible,int total){if(total>0&&first>0&&first+visible>=total-2&&!b.failed)loadMoreMovies(b);}});
            more.setOnClickListener(v->loadMoreMovies(b));loadMoreMovies(b);
        };
        sort.setOnClickListener(v->new android.app.AlertDialog.Builder(this).setTitle("வரிசைப்படுத்து / Sort movies").setSingleChoiceItems(new String[]{"புதிதாகச் சேர்த்தவை முதலில் / Date added — newest first","Provider order"},newest[0]?0:1,(dialog,which)->{dialog.dismiss();boolean choice=which==0;if(choice!=newest[0]){newest[0]=choice;sort.setText(choice?"வரிசை ↓":"வரிசை");sort.setContentDescription(choice?"Sort: Date added, newest first":"Sort: Provider order");searchAction.run();}}).setNegativeButton("Cancel",null).show());
        searchButton.setOnClickListener(v->{EditText q=input("Search movies");q.setText(query[0]);new android.app.AlertDialog.Builder(this).setTitle("திரைப்படத் தேடல் / Search movies").setView(q).setPositiveButton("Search",(d,w)->{query[0]=q.getText().toString().trim();searchAction.run();}).setNegativeButton("Cancel",null).show();});
        refresh.setOnClickListener(v->searchAction.run());
        playMovie.setOnClickListener(v->{if(selectedMovie[0]!=null)openMovie(active,selectedMovie[0]);});
        Runnable fit=()->{if(!"Movies".equals(screen)||split.getParent()!=body||!split.isShown())return;int available=pageOther.getHeight()-header.getHeight()-message.getHeight()-dp(12);if(available>dp(180)&&split.getLayoutParams().height!=available){split.getLayoutParams().height=available;split.requestLayout();}};
        body.post(fit);split.addOnLayoutChangeListener((v,l,t,r,bt,ol,ot,or,ob)->fit.run());
        searchAction.run();
    }
    private void updateMovieCounter(MovieBrowse b){
        if(b.counter!=null)b.counter.setText((b.loaded==0?0:b.selectedIndex+1)+"/"+b.loaded+" movies");
    }
    private static final class MovieCursor{
        final String category,initialQuery;int page=1,raw;boolean end;final Set<String> pages=new HashSet<>();
        MovieCursor(String c,String q){category=c;initialQuery=q;}
    }
    private PortalClient.MoviePage moviePage(MovieBrowse b,int page)throws Exception{
        if(b.sources.isEmpty())return b.active.movies(b.category,b.query,page,b.newestFirst);
        List<MovieCursor> selected=new ArrayList<>();List<PortalClient.MoviePage> pages=new ArrayList<>();
        for(MovieCursor c:b.sources)if(!c.end){
            selected.add(c);pages.add(b.active.movies(c.category,b.query.isEmpty()?c.initialQuery:b.query,c.page,b.newestFirst));
        }
        List<PortalClient.Movie> matches=new ArrayList<>();int raw=0;boolean dates=true;StringBuilder key=new StringBuilder();
        for(int i=0;i<selected.size();i++){MovieCursor c=selected.get(i);PortalClient.MoviePage p=pages.get(i);
            if(p.rawCount==0||!c.pages.add(p.pageKey)){c.end=true;continue;}
            key.append(c.category).append(':').append(c.page).append(';');c.page++;c.raw+=p.rawCount;raw+=p.rawCount;matches.addAll(p.rows);dates&=p.hasAddedDates;
            if((p.total>0&&c.raw>=p.total)||(p.lastPage>0&&c.page>p.lastPage&&(p.total<0||c.raw>=p.total)))c.end=true;
        }
        boolean more=b.sources.stream().anyMatch(c->!c.end);
        return new PortalClient.MoviePage(matches,more,dates,-1,raw,-1,more?-1:page,key.toString());
    }
    private final class MovieBrowse{
        final PortalClient active;final String category,query;final LinearLayout results;final TextView message;final Button more;
        final Set<String> seen=new HashSet<>(),pages=new HashSet<>();
        final List<PortalClient.Movie> shown=new ArrayList<>();
        final Map<String,Long> stableIds=new HashMap<>();
        final boolean newestFirst;
        final List<MovieCursor> sources=new ArrayList<>();
        GridView grid;BaseAdapter adapter;TextView counter;int selectedIndex;
        boolean allDates=true;
        int next=1,loaded=0,total=-1,raw=0,lastRaw=0,pageSize=-1,lastPage=-1;boolean loading=false,ended=false,failed=false;
        MovieBrowse(PortalClient active,String category,String query,LinearLayout results,TextView message,Button more,boolean newestFirst){
            this.active=active;this.category=category;this.query=query;this.results=results;this.message=message;this.more=more;this.newestFirst=newestFirst;
            if(MERGED_MOVIES.equals(category))for(Map.Entry<String,String> e:mergedMovieSources.entrySet())sources.add(new MovieCursor(e.getKey(),e.getValue()));
        }
    }
    private String movieKey(PortalClient.Movie m){return m.id.isEmpty()?m.name+"|"+m.command:m.id;}
    private boolean activeBrowse(MovieBrowse b){return !isDestroyed()&&movieBrowse==b&&client==b.active&&"Movies".equals(screen);}
    private String movieCount(MovieBrowse b){
        return b.loaded+" movies loaded"+(b.total>=0?" / "+b.total+" server entries":"")+" • Page "+(b.next-1)+(b.lastPage>0?"/"+b.lastPage:"")+" • Last response: "+b.lastRaw+(b.pageSize>0?" • Page size: "+b.pageSize:"");
    }
    private void loadMoreMovies(MovieBrowse b){
        if(!activeBrowse(b)||!foreground||b.loading||b.ended||requestBusy||movieDialog!=null)return;
        b.loading=true;b.failed=false;b.more.setEnabled(false);b.more.setText("Loading more…");b.message.setText(movieCount(b)+" • Loading…");
        final int page=b.next;
        worker.execute(()->{try{PortalClient.MoviePage data=moviePage(b,page);runOnUiThread(()->{
            if(!activeBrowse(b))return;
            b.loading=false;if(data.total>=0)b.total=data.total;b.lastRaw=data.rawCount;if(data.pageSize>0)b.pageSize=data.pageSize;if(data.lastPage>0)b.lastPage=data.lastPage;
            boolean repeated=data.rawCount>0&&!b.pages.add(data.pageKey);
            if(data.rawCount==0||repeated){
                b.ended=true;b.more.setEnabled(false);b.more.setText(repeated?"Provider repeated a page":"End of catalogue");
                b.message.setText(movieCount(b)+(repeated?" • Server repeated page "+page:" • Empty response at page "+page));
                if(b.loaded==0&&b.results!=null)add(b.results,text("No movies returned.",14));updateMovieCounter(b);return;
            }
            PortalClient.Movie previous=b.selectedIndex>=0&&b.selectedIndex<b.shown.size()?b.shown.get(b.selectedIndex):null;
            b.raw+=data.rawCount;b.next=page+1;
            for(PortalClient.Movie m:data.rows)if(m.added<=0)b.allDates=false;
            for(PortalClient.Movie m:data.rows){
                String key=movieKey(m);
                if(!b.seen.add(key))continue;b.stableIds.put(key,(long)b.stableIds.size()+1);
                int index=b.shown.size();if(b.newestFirst&&b.allDates){while(index>0&&b.shown.get(index-1).added<m.added)index--;}
                if(b.results!=null){LinearLayout tile=card(b.results);tile.addView(heading(m.name,17));if(!m.year.isEmpty())tile.addView(text(m.year,12));
                    action(tile,"Details / Play",()->movieDetails(b.active,m));if(index<b.shown.size()){b.results.removeView(tile);b.results.addView(tile,index);}}
                b.shown.add(index,m);b.loaded++;if(b.query.isEmpty())auditCards.seen(m.id,auditMovieRoute);
            }
            if(b.adapter!=null){boolean first=previous==null;int keep=previous==null?0:b.shown.indexOf(previous);b.adapter.notifyDataSetChanged();if(b.loaded>0){if(first)focusContent(b.grid);if(keep>=0&&keep!=b.selectedIndex||first){b.selectedIndex=Math.max(0,keep);b.grid.setSelection(b.selectedIndex);}}}updateMovieCounter(b);
            b.message.setText(movieCount(b)+(b.newestFirst&&!b.allDates?" • Added dates unavailable; using server order for new pages":""));b.more.setText("Load more movies");b.more.setEnabled(true);
            // Continue authorized catalogue requests while the category remains open, yielding between pages.
            // Stop once explicit last-page metadata is reached and the reported total is satisfied.
            if((b.total>0&&b.raw>=b.total)||(b.lastPage>0&&page>=b.lastPage&&(b.total<0||b.raw>=b.total))){b.ended=true;b.more.setEnabled(false);b.more.setText("End of catalogue");return;}
            // Demand-driven paging only.
        });}catch(Exception e){runOnUiThread(()->{if(!activeBrowse(b))return;b.loading=false;b.failed=true;b.more.setEnabled(true);b.more.setText("Retry loading more");b.message.setText(movieCount(b)+" • "+movieError(e));});}});
    }
    private String movieError(Exception e){
        String m=e instanceof java.io.IOException?e.getMessage():null;
        if(m==null||m.contains("http://")||m.contains("https://"))return "Movie request failed. Check provider VOD compatibility.";
        return m;
    }
    private void movieDetails(PortalClient active,PortalClient.Movie m){
        String description=m.description.trim();if(description.length()>3500)description=description.substring(0,3500)+"…";
        new android.app.AlertDialog.Builder(this).setTitle(m.name).setMessage(description.isEmpty()?"No description supplied by provider.":description)
            .setNegativeButton("Close",null).setPositiveButton("Play",(d,w)->openMovie(active,m)).show();
    }
    private void openMovie(PortalClient active,PortalClient.Movie movie){
        if(client!=active||!"Movies".equals(screen)||!connect.isEnabled())return;
        final int request=++movieRequest;status.setText("Opening movie…");busy(true);
        worker.execute(()->{try{String url=active.resolveMovie(movie);runOnUiThread(()->{
            if(isDestroyed())return;busy(false);if(client!=active||!"Movies".equals(screen)||request!=movieRequest)return;
            startPlayback(url,movie.name);if(player!=null){player.seekTo(0);openMoviePlayer(movie.name);}
        });}catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;busy(false);if(client==active&&"Movies".equals(screen)&&request==movieRequest)status.setText(movieError(e));});}});
    }
    private void openMoviePlayer(String name){openMoviePlayer(name,null);}
    private void openMoviePlayer(String name,android.view.View episodeFocus){
        if(television){
            final android.app.Dialog d=new android.app.Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen);movieDialog=d;
            FrameLayout layout=new FrameLayout(this);layout.setBackgroundColor(BG);PlayerView full=new PlayerView(this);full.setUseController(true);full.setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING);full.setControllerShowTimeoutMs(3500);layout.addView(full,new FrameLayout.LayoutParams(-1,-1));
            video.setPlayer(null);full.setPlayer(player);d.setContentView(layout);
            if(tvDemo){layout.removeView(full);layout.addView(demoPlayer(full,d,false),new FrameLayout.LayoutParams(-1,-1));}
            d.setOnDismissListener(v->{saveShowProgress();movieDialog=null;full.setPlayer(null);if(player!=null){player.stop();video.setPlayer(player);}status.setText("");if(episodeFocus!=null&&"Shows".equals(screen)){episodeFocus.post(()->{if(!isDestroyed()&&"Shows".equals(screen)&&movieDialog==null&&episodeFocus.isShown()&&episodeFocus.isEnabled())episodeFocus.requestFocus();});return;}MovieBrowse b=movieBrowse;if(b!=null&&activeBrowse(b)&&b.grid!=null){b.grid.requestFocus();b.grid.setSelection(b.selectedIndex);}});
            d.show();if(d.getWindow()!=null){d.getWindow().setLayout(-1,-1);d.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);}full.requestFocus();return;
        }
        final android.app.Dialog d=new android.app.Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen);movieDialog=d;
        LinearLayout layout=column();layout.setBackgroundColor(BG);TextView title=heading(name,20);add(layout,title);
        Button close=button("Shows".equals(screen)?"Back to Shows":"Back to Movies");add(layout,close);PlayerView full=new PlayerView(this);layout.addView(full,new LinearLayout.LayoutParams(-1,0,1));video.setPlayer(null);full.setPlayer(player);
        d.setContentView(layout);close.setOnClickListener(v->d.dismiss());d.setOnDismissListener(v->{saveShowProgress();movieDialog=null;full.setPlayer(null);if(player!=null){player.stop();video.setPlayer(player);}status.setText("Playback closed.");});d.show();
    }
    private void clearCache(){new android.app.AlertDialog.Builder(this).setTitle("Clear loaded channels?").setMessage("This clears the current in-memory session and channel list. Your saved MAC and favourites remain.").setNegativeButton("Cancel",null).setPositiveButton("Clear",(d,w)->{if(!connect.isEnabled()){status.setText("Finish the active request first.");return;}if(player!=null)player.stop();dropAutomatic();client=null;organizedClient=null;organizedVod=Collections.emptyMap();organizedAt=0;packageIndex=Collections.emptyMap();selected=null;channels.clear();favourites.clear();hiddenGenres.clear();favouriteScope="";rebuildCategories();filter();busy(false);status.setText("Session cleared.");showPage("TV");}).show();}
    @Override public void onBackPressed(){if("Channel Health".equals(screen)){showPage("Settings");return;}if(ORIGINALS.equals(screen)){showPage(SHORTCUTS);return;}if(SHORTCUTS.equals(screen)){showPage("Home");return;}if("Category audit".equals(screen)){showPage("Settings");return;}if("Activation".equals(screen)){super.onBackPressed();return;}if("TV".equals(screen)&&tvBrowsing){showPage(pearlLiveOrigin);return;}if("Movies".equals(screen)&&movieBack!=null){movieBack.run();return;}if("Shows".equals(screen)&&showBack!=null){showBack.run();return;}if("Portals".equals(screen)){showPage("Settings");}else if(!"Home".equals(screen)){if(Arrays.asList("Networks","Entertainment").contains(screen))showPage("TV");else if("SportsHub".equals(screen))showPage("Entertainment");else showPage("Home");}else if(!"TV".equals(screen)&&!television){showPage("TV");}else super.onBackPressed();}
    private void generateVirtualMac(){String saved=getPreferences(MODE_PRIVATE).getString("generated_virtual_mac","");if(!saved.isEmpty()){mac.setText(saved);status.setText("Existing virtual MAC restored. Ask your provider to register it.");return;}
        new android.app.AlertDialog.Builder(this).setTitle("Create virtual MAC?").setMessage("This creates a new local identifier for provider registration. It cannot activate a subscription by itself. Your current entry will be replaced.").setNegativeButton("Cancel",null).setPositiveButton("Generate",(dialog,which)->{byte[] bytes=new byte[5];new java.security.SecureRandom().nextBytes(bytes);StringBuilder id=new StringBuilder("02");for(byte b:bytes)id.append(String.format(Locale.ROOT,":%02X",b&255));String value=id.toString();getPreferences(MODE_PRIVATE).edit().putString("generated_virtual_mac",value).apply();mac.setText(value);status.setText("Virtual MAC created. Copy it and ask your provider to authorize it.");}).show();}
    private void copyVirtualMac(){String value=mac.getText().toString().trim().toUpperCase(Locale.ROOT);if(!value.matches("(?:[0-9A-F]{2}:){5}[0-9A-F]{2}")){status.setText("Enter or generate a valid MAC first.");return;}android.content.ClipboardManager clipboard=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);if(clipboard!=null){android.content.ClipData clip=android.content.ClipData.newPlainText("Virtual MAC",value);if(android.os.Build.VERSION.SDK_INT>=33){android.os.PersistableBundle extras=new android.os.PersistableBundle();extras.putBoolean("android.content.extra.IS_SENSITIVE",true);clip.getDescription().setExtras(extras);}clipboard.setPrimaryClip(clip);status.setText("MAC copied. Share only with your authorized provider.");}}
    private void chooseEndpoint(){
        final String[] paths={"/","/portal.php","/server/load.php","/stalker_portal/server/load.php"};
        new android.app.AlertDialog.Builder(this).setTitle("Use the API path confirmed by your provider")
            .setItems(paths,(d,which)->{try{
                java.net.URI u=new java.net.URI(portal.getText().toString().trim());
                if(u.getHost()==null||u.getUserInfo()!=null||u.getQuery()!=null||u.getFragment()!=null)throw new Exception();
                portal.setText(new java.net.URI(u.getScheme(),null,u.getHost(),u.getPort(),paths[which],null,null).toString());
            }catch(Exception e){status.setText("Enter a valid portal URL first.");}}).show();
    }
    private String key(PortalClient.Channel c){return c.id.isEmpty()?"name:"+c.name:"id:"+c.id;}
    private String scope(String url,String mac)throws Exception{
        byte[] digest=java.security.MessageDigest.getInstance("SHA-256").digest((url+"\n"+mac.toUpperCase(Locale.ROOT)).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        StringBuilder b=new StringBuilder("fav_");for(byte n:digest)b.append(String.format(Locale.ROOT,"%02x",n&255));return b.toString();
    }
    private void rebuildCategories(){
        rebuildingCategories=true;categoryIds.clear();
        ArrayList<String> labels=new ArrayList<>();categoryIds.add("");labels.add("All channels");categoryIds.add("@fav");labels.add("★ Favourites");
        if(client!=null){Set<String> usedGenres=new HashSet<>();for(PortalClient.Channel c:channels)if(!movedToOther(c))usedGenres.add(c.genre);for(Map.Entry<String,String> entry:client.genres.entrySet()){if(hiddenGenres.contains(entry.getKey())||!usedGenres.contains(entry.getKey()))continue;categoryIds.add(entry.getKey());labels.add(entry.getValue());}
            Set<String> known=new HashSet<>(categoryIds);for(PortalClient.Channel c:channels)if(!movedToOther(c)&&!c.genre.isEmpty()&&!hiddenGenres.contains(c.genre)&&known.add(c.genre)){categoryIds.add(c.genre);labels.add("Category "+c.genre);}}
        ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,labels);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);categories.setAdapter(a);categories.setSelection(0);rebuildingCategories=false;refreshPackageCounts();
    }
    private static boolean isTamil(String value){String s=value.toLowerCase(Locale.ROOT);return s.contains("tamil")||s.contains("தமிழ்");}
    private boolean matchesSearch(PortalClient.Channel c,String q){if("tamil".equals(q)||"தமிழ்".equals(q))return packageMatch(c,"tamil");String name=c.name.toLowerCase(Locale.ROOT),genre=client==null?"":client.genres.getOrDefault(c.genre,"").toLowerCase(Locale.ROOT);return name.contains(q)||genre.contains(q)||((q.equals("tamil")||q.equals("தமிழ்"))&&(isTamil(name)||isTamil(genre)));}
    private void filter(){filtered.clear();String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);
        int pos=categories.getSelectedItemPosition();String category=pos>=0&&pos<categoryIds.size()?categoryIds.get(pos):"";
        for(PortalClient.Channel c:channels)if(!hiddenGenres.contains(c.genre)&&(!favouritesOnly||favourites.contains(key(c)))&&(tvGroup.startsWith("@pkg:")?packageMatch(c,tvGroup.substring(5)):(favouritesOnly||"@fav".equals(category)||!movedToOther(c)))&&matchesSearch(c,q)&&
            (category.isEmpty()||("@fav".equals(category)?favourites.contains(key(c)):category.equals(c.genre))))filtered.add(c);
        if("@pkg:sports".equals(tvGroup)&&client!=null)filtered.sort(Comparator.comparingInt(c->TamilPackages.sportPriority(c,client.genres.getOrDefault(c.genre,""))));
        else if(tvGroup.startsWith("@pkg:")&&!"@pkg:other_channels".equals(tvGroup))filtered.sort((a,b)->Integer.compare(TamilPackages.priority(tvGroup.substring(5),a.name),TamilPackages.priority(tvGroup.substring(5),b.name)));
        adapter.notifyDataSetChanged();channelCount.setText(filtered.size()+" channels");updateBulkButton();
    }
    private void updateBulkButton(){
        int count=0;Set<String> pending=new HashSet<>();for(PortalClient.Channel c:filtered)if(!favourites.contains(key(c)))pending.add(key(c));count=pending.size();
        boolean visible="TV".equals(screen)&&(!search.getText().toString().trim().isEmpty()||tvGroup.startsWith("@pkg:"))&&client!=null&&!favouriteScope.isEmpty()&&!filtered.isEmpty();
        addAllButton.setVisibility(visible?View.VISIBLE:View.GONE);addAllButton.setText(count==0?"✓ All added":"★ Add all ("+count+")");addAllButton.setEnabled(visible&&count>0&&!requestBusy);
    }
    private void toggleFavourite(PortalClient.Channel c){
        if(favouriteScope.isEmpty())return;
        Set<String> next=new HashSet<>(favourites);boolean added=next.add(key(c));if(!added)next.remove(key(c));
        if(!getPreferences(MODE_PRIVATE).edit().putStringSet(favouriteScope,next).commit()){status.setText("Could not save favourite.");return;}
        favourites.clear();favourites.addAll(next);filter();status.setText(added?"Added to Favourite":"Removed from Favourite");
    }
    private void addSearchFavourites(){
        if(requestBusy||client==null||favouriteScope.isEmpty()||!"TV".equals(screen)||(search.getText().toString().trim().isEmpty()&&!tvGroup.startsWith("@pkg:")))return;
        Set<String> next=new HashSet<>(favourites);for(PortalClient.Channel c:filtered)next.add(key(c));int added=next.size()-favourites.size();if(added==0)return;
        if(!getPreferences(MODE_PRIVATE).edit().putStringSet(favouriteScope,next).commit()){status.setText("Could not save favourites. Try again.");return;}
        favourites.clear();favourites.addAll(next);filter();status.setText(added+" channels added to Favourite");Toast.makeText(this,added+" channels added to Favourite",Toast.LENGTH_SHORT).show();
    }
    private void showGuide(){
        final PortalClient active=client;final PortalClient.Channel channel=selected;if(active==null||channel==null)return;
        busy(true);status.setText("Loading programme guide…");
        worker.execute(()->{try{String guide=active.epg(channel);runOnUiThread(()->{if(isDestroyed())return;busy(false);status.setText(channel.name);
            new android.app.AlertDialog.Builder(this).setTitle(channel.name+" • TV guide").setMessage(guide).setPositiveButton("Close",null).show();});}catch(Exception e){fail(e);}});
    }
    private void busy(boolean b){requestBusy=b;if(macSelector!=null)macSelector.setEnabled(!b);if(organizeButton!=null)organizeButton.setEnabled(!b);if(activationRetry!=null)activationRetry.setEnabled(!b);savePortalButton.setEnabled(!b);connect.setEnabled(!b);list.setEnabled(!b);play.setEnabled(!b);generateMacButton.setEnabled(!b);copyMacButton.setEnabled(!b);mac.setEnabled(!b);portal.setEnabled(!b);endpointButton.setEnabled(!b);categories.setEnabled(!b);guideButton.setEnabled(!b&&selected!=null&&client!=null);updateBulkButton();}
    private void acceptNetworkNotice(Runnable next){
        if(httpPlaybackAccepted){next.run();return;}
        new android.app.AlertDialog.Builder(this).setTitle("First-time network setup")
            .setMessage("Some IPTV portals and streams use HTTP, which does not encrypt URLs, MAC addresses or session credentials. Prefer HTTPS when available. Continue only with your authorized service on a trusted network. Your choice is saved on this device.")
            .setNegativeButton("Cancel",null)
            .setPositiveButton("Accept & continue",(d,w)->{
                if(!getPreferences(MODE_PRIVATE).edit().putBoolean(HTTP_ACCEPTED,true).commit()){
                    status.setText("Could not save your network preference. Please try again.");return;
                }
                httpPlaybackAccepted=true;next.run();
            }).show();
    }
    private void connect(){saveConfiguration(true);}
    private void saveConfiguration(boolean connectAfter){
        if(!connect.isEnabled())return;
        final String url=portal.getText().toString().trim(),m=mac.getText().toString().trim().toUpperCase(Locale.ROOT);
        try{new PortalClient(url,m);}catch(Exception e){
            status.setText("Enter a valid supported portal URL and provider-assigned MAC.");return;
        }
        acceptNetworkNotice(()->{
            boolean saved=persistProfile(url,m);
            if(!saved){status.setText("Could not save portal configuration. Please try again.");return;}refreshMacSelector();
            if(player!=null)player.stop();
            resetAuditView();dropAutomatic();client=null;organizedClient=null;organizedVod=Collections.emptyMap();organizedAt=0;packageIndex=Collections.emptyMap();selected=null;channels.clear();favourites.clear();hiddenGenres.clear();favouriteScope="";
            rebuildCategories();filter();busy(false);refreshHome();
            if(connectAfter)connectPortal(url,m);else status.setText("Portal configuration saved.");
        });
    }
    private void reloadSavedPortal(){
        if(!connect.isEnabled())return;
        String url=getPreferences(MODE_PRIVATE).getString("portal_url","");
        String m=getPreferences(MODE_PRIVATE).getString(SAVED_MAC,"");
        if(url.isEmpty()||!validMac(m)){status.setText("Select or add your assigned MAC ID using the front menu.");return;}
        final String savedUrl=url,savedMac=m;
        acceptNetworkNotice(()->{portal.setText(savedUrl);mac.setText(savedMac);connectPortal(savedUrl,savedMac);});
    }
    private void connectPortal(String url,String m){resetAuditView();if(player!=null)player.stop();busy(true);status.setText("Connecting to authorized portal…");dropAutomatic();client=null;organizedClient=null;organizedVod=Collections.emptyMap();organizedAt=0;packageIndex=Collections.emptyMap();selected=null;guideButton.setEnabled(false);channels.clear();favourites.clear();hiddenGenres.clear();favouriteScope="";rebuildCategories();filter();
        worker.execute(()->{try{PortalClient candidate=new PortalClient(url,m,new java.io.File(getFilesDir(),"catalogue-v2-scoped"));List<PortalClient.Channel> result=candidate.connect(stage->runOnUiThread(()->{if(!isDestroyed()&&requestBusy&&client==null){status.setText(stage);if(welcomeIntro!=null)welcomeIntro.stage(stage);}}));String scope=scope(url,candidate.mac);runOnUiThread(()->{if(!isDestroyed()&&requestBusy&&client==null){status.setText("Organizing channel packages…");if(welcomeIntro!=null)welcomeIntro.stage("Organizing");}});Map<PortalClient.Channel,Integer> index=new IdentityHashMap<>();for(PortalClient.Channel item:result){if(Thread.currentThread().isInterrupted())return;int mask=TamilPackages.mask(item,candidate.genres.getOrDefault(item.genre,""));if(mask!=0)index.put(item,mask);}runOnUiThread(()->{if(isDestroyed())return;try{client=candidate;packageIndex=index;channels.addAll(result);
            favouriteScope=scope;restoredChannels=new HashSet<>(getPreferences(MODE_PRIVATE).getStringSet("repaired_"+scope,Collections.emptySet()));syncAttempt=System.currentTimeMillis();startAutomatic(null);favourites.addAll(getPreferences(MODE_PRIVATE).getStringSet(scope,Collections.emptySet()));
            getPreferences(MODE_PRIVATE).edit().putString("portal_url",url).apply();rebuildCategories();filter();
            boolean auto=startupPending&&foreground&&("TV".equals(screen)||"Activation".equals(screen))&&!tvBrowsing;startupPending=false;
            status.setText("");busy(false);if(welcomeIntro!=null)welcomeIntro.complete();if(auto){if(getPreferences(MODE_PRIVATE).getBoolean(AUTO_MOVIES,false)){requestedMovieGroup="tamil";showPage("Movies");}else{if("Activation".equals(screen))showPage("TV");autoStartTamil();}}else if("TV".equals(screen)&&tvBrowsing){filter();}else if("Movies".equals(screen)){showPage("Movies");}else if("Shows".equals(screen)){showPage("Shows");}else if("Favorite".equals(screen)){showPage("Favorite");}else if(pearlHub(screen))showPage(screen);else showPage("Home");}catch(RuntimeException e){android.util.Log.e("JBStreamPro","Connection UI error: "+e.getClass().getSimpleName());startupPending=false;busy(false);if(welcomeIntro!=null)welcomeIntro.failed();status.setText("Dashboard setup failed ("+e.getClass().getSimpleName()+"). Open Settings and reload the saved portal.");}});}catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;startupPending=false;busy(false);if(welcomeIntro!=null)welcomeIntro.failed();if(television&&("TV".equals(screen)||"Activation".equals(screen))){showPage("Activation");}fail(e);});}});
    }
    private void autoStartTamil(){
        PortalClient.Channel first=null,last=null;String remembered=getPreferences(MODE_PRIVATE).getString("last_tamil_"+favouriteScope,"");
        for(PortalClient.Channel c:channels){if(hiddenGenres.contains(c.genre)||!matchesSearch(c,"tamil"))continue;if(first==null)first=c;if(key(c).equals(remembered)){last=c;break;}}
        PortalClient.Channel chosen=last!=null?last:first;
        if(chosen==null){showPage("TV");status.setText("No Tamil TV channel found. Choose a category to watch.");return;}
        openTvBrowse("Tamil");resolve(chosen,true);
    }
    private void resolve(PortalClient.Channel channel){resolve(channel,false);}
    private void resolve(PortalClient.Channel channel,boolean autoFullscreen){resolve(channel,autoFullscreen,false);}
    private void resolve(PortalClient.Channel channel,boolean autoFullscreen,boolean previewOnly){PortalClient active=client;if(active==null||requestBusy||!tvBrowsing)return;final int request=++tvRequest;if(player!=null){player.stop();player.clearMediaItems();}busy(true);status.setText("Opening channel…");worker.execute(()->{try{String url=active.resolve(channel);runOnUiThread(()->{if(isDestroyed())return;busy(false);if(client!=active||request!=tvRequest||!tvBrowsing||(!"TV".equals(screen)&&!"Favorite".equals(screen)))return;selected=channel;guideButton.setEnabled(true);if(!foreground)return;if(matchesSearch(channel,"tamil")&&!favouriteScope.isEmpty())getPreferences(MODE_PRIVATE).edit().putString("last_tamil_"+favouriteScope,key(channel)).apply();startPlayback(url,channel.name);int playingIndex=filtered.indexOf(channel);if(playingIndex>=0)list.setSelection(playingIndex);if(player!=null&&httpPlaybackAccepted&&!liveDialogOpen()){if(autoFullscreen)openStartupFullscreen();else if(television&&!previewOnly)openTvFullscreen();else if(previewOnly)list.requestFocus();}});}catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;busy(false);if(request==tvRequest&&tvBrowsing)fail(e);});}});}
    private void fail(Exception e){String message=e instanceof java.io.IOException?e.getMessage():"Unsupported portal response or invalid configuration.";if(message==null||message.contains("http://")||message.contains("https://"))message="Connection failed. Check the approved endpoint and account.";final String safe=message;runOnUiThread(()->{if(isDestroyed())return;status.setText(safe);busy(false);});}
    private void startPlayback(String url,String name){
        if(url.regionMatches(true,0,"http://",0,7)&&!httpPlaybackAccepted){acceptNetworkNotice(()->playStream(url,name));return;}
        playStream(url,name);
    }
    private String activePlaybackName="";
    private static int streamHttpStatus(Throwable e){for(int i=0;e!=null&&i<12;i++,e=e.getCause())if(e instanceof androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)return ((androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)e).responseCode;return -1;}
    private static boolean terminalHttp(int code){return code==401||code==403||code==404||code==429;}
    private void playStream(String url,String name){activePlaybackName=name;labPlaybackStart=android.os.SystemClock.elapsedRealtime();labBufferStart=0;labReady=false;IntelligenceLab.event("playback","prepare","");IntelligenceLab.memory();if(("TV".equals(screen)||"Favorite".equals(screen))&&tvBrowsing){video.setVisibility(View.VISIBLE);fullscreenButton.setVisibility(View.VISIBLE);guideButton.setVisibility(selected!=null?View.VISIBLE:View.GONE);refreshTvBrowseChrome();}if(player==null){player=new ExoPlayer.Builder(this).setMediaSourceFactory(new androidx.media3.exoplayer.source.DefaultMediaSourceFactory(this).setLoadErrorHandlingPolicy(new androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy(){@Override public long getRetryDelayMsFor(androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo info){return terminalHttp(streamHttpStatus(info.exception))?androidx.media3.common.C.TIME_UNSET:super.getRetryDelayMsFor(info);}@Override public androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.FallbackSelection getFallbackSelectionFor(androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.FallbackOptions options,androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo info){return terminalHttp(streamHttpStatus(info.exception))?null:super.getFallbackSelectionFor(options,info);}})).build();video.setPlayer(player);player.addListener(new Player.Listener(){
            @Override public void onPositionDiscontinuity(Player.PositionInfo oldPosition,Player.PositionInfo newPosition,int reason){IntelligenceLab.event("playback","position_discontinuity","before_ms="+oldPosition.positionMs+";after_ms="+newPosition.positionMs+";code="+reason);}
            @Override public void onPlayWhenReadyChanged(boolean ready,int reason){IntelligenceLab.event("playback","play_when_ready","value="+(ready?1:0)+";code="+reason);}
            @Override public void onPlayerError(PlaybackException e){IntelligenceLab.event("playback","player_error","code="+e.errorCode+";name="+IntelligenceLab.codec(e.getErrorCodeName()));int http=streamHttpStatus(e);status.setText(http==401||http==403?"Stream access denied ("+http+"). Choose another authorized channel or ask your provider.":http==404?"Stream temporarily unavailable (404). Choose another channel.":http==429?"Provider rate limit. Wait before retrying.":"Playback failed: "+e.getErrorCodeName());}
            @Override public void onPlaybackStateChanged(int state){
                long now=android.os.SystemClock.elapsedRealtime();
                IntelligenceLab.event("playback","state","value="+state);
                if(state==Player.STATE_BUFFERING&&labBufferStart==0)labBufferStart=now;
                else if(state==Player.STATE_READY){if(!labReady){labReady=true;status.setText("Playing: "+activePlaybackName);IntelligenceLab.event("playback","ready","startup_ms="+Math.max(0,now-labPlaybackStart));}if(labBufferStart>0){IntelligenceLab.event("playback","buffer_end","duration_ms="+(now-labBufferStart));labBufferStart=0;}}
            }
            @Override public void onTracksChanged(androidx.media3.common.Tracks tracks){
                if(!IntelligenceLab.active())return;
                for(androidx.media3.common.Tracks.Group group:tracks.getGroups())for(int i=0;i<group.length;i++)if(group.isTrackSelected(i)){androidx.media3.common.Format f=group.getTrackFormat(i);IntelligenceLab.event("playback","selected_track","mime="+IntelligenceLab.codec(f.sampleMimeType)+";codecs="+IntelligenceLab.codec(f.codecs)+";width="+f.width+";height="+f.height+";bitrate="+f.bitrate+";channels="+f.channelCount+";sample_rate="+f.sampleRate);}
            }
        });} player.setMediaItem(MediaItem.fromUri(url));player.prepare();player.play();status.setText("Opening: "+name);if(!liveDialogOpen())video.requestFocus();}
    private void resumeSavedStartup(){
        if(!foreground||introPending||isFinishing()||isDestroyed()||waitingForLandscape())return;
        // Do not fetch a page merely when returning to the app.
        if(client==null&&!requestBusy&&httpPlaybackAccepted&&getPreferences(MODE_PRIVATE).contains(SAVED_MAC)&&
           (television?!tvLaunchAttempted:!phoneLaunchAttempted)){
            if(television)tvLaunchAttempted=true;else phoneLaunchAttempted=true;
            startupPending=getPreferences(MODE_PRIVATE).getBoolean(AUTO_TAMIL,false)||getPreferences(MODE_PRIVATE).getBoolean(AUTO_MOVIES,false);reloadSavedPortal();
        }
    }
    @Override protected void onStart(){
        super.onStart();foreground=true;
        refreshLicence();
        if(deepCatalogue!=null&&!deepCatalogue.done()){syncHandler.removeCallbacks(deepStep);syncHandler.post(deepStep);}
        if(directoryPending&&!directoryWorking){syncHandler.removeCallbacks(autoStep);syncHandler.post(autoStep);}
        else if(directoryPartial&&client!=null&&!directoryPending){syncHandler.removeCallbacks(autoRetry);syncHandler.postDelayed(autoRetry,300000);}
        syncHandler.removeCallbacks(syncTick);syncHandler.postDelayed(syncTick,60000);if(!PlayerLabBridgeService.finished(PlayerLabBridgeService.peek())){playerQaUi.removeCallbacks(playerQaTick);playerQaUi.post(playerQaTick);}
        if(introPending){
            introPending=false;
            welcomeIntro=new WelcomeIntro(this);
            welcomeIntro.setOnDismissListener(d->{welcomeIntro=null;resumeSavedStartup();});
            try{welcomeIntro.show();}catch(RuntimeException e){welcomeIntro=null;}
            resumeSavedStartup();if(welcomeIntro!=null&&!requestBusy)welcomeIntro.welcomeOnly();
        }else resumeSavedStartup();
    }
    @Override protected void onStop(){if(routeCancel!=null)stopCategoryAudit();if(healthScan!=null&&healthScan.running())healthScan.stop();foreground=false;syncHandler.removeCallbacks(deepStep);syncHandler.removeCallbacks(autoStep);syncHandler.removeCallbacks(autoRetry);syncHandler.removeCallbacks(syncTick);playerQaUi.removeCallbacks(playerQaTick);startupPending=false;if(welcomeIntro!=null)welcomeIntro.dismiss();if(startupDialog!=null)startupDialog.dismiss();if(liveFullscreenDialog!=null)liveFullscreenDialog.dismiss();if(movieDialog!=null)movieDialog.dismiss();if(player!=null){video.setPlayer(null);player.release();player=null;}video.setVisibility(View.GONE);guideButton.setVisibility(View.GONE);fullscreenButton.setVisibility(View.GONE);refreshTvBrowseChrome();super.onStop();}
    @Override public void onTrimMemory(int level){
        super.onTrimMemory(level);
        if(level>=TRIM_MEMORY_UI_HIDDEN)artworkCache.evictAll();
        else if(level>=TRIM_MEMORY_RUNNING_LOW)artworkCache.trimToSize(artworkCache.maxSize()/2);
    }
    @Override protected void onDestroy(){dropAutomatic();if(routeCancel!=null||!PlayerLabBridgeService.finished(pairedCategory))stopCategoryAudit();syncHandler.removeCallbacksAndMessages(null);if(healthScan!=null&&healthScan.running())healthScan.stop();playerQaUi.removeCallbacksAndMessages(null);if(catalogueCancel!=null)catalogueCancel.set(true);if(catalogueProgress!=null)catalogueProgress.dismiss();worker.shutdownNow();artworkHandler.removeCallbacksAndMessages(null);artworkWorker.shutdownNow();artworkPending.clear();artworkCache.evictAll();super.onDestroy();}
}

