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
import androidx.media3.exoplayer.DefaultLoadControl;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy;
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy;
import androidx.media3.datasource.HttpDataSource;
import java.util.*;
import java.util.concurrent.*;

@androidx.media3.common.util.UnstableApi
public class MainActivity extends Activity {
    private String playbackDetails="No active playback measurements.";
    private long actionStarted;
    private String engineMode(){return getPreferences(MODE_PRIVATE).getString("playback_engine","exo");}
    private void chooseEngine(){String[] labels={"ExoPlayer — default","MPV — external, ask before opening"};new android.app.AlertDialog.Builder(this).setTitle("Playback engine").setSingleChoiceItems(labels,"mpv".equals(engineMode())?1:0,(d,n)->{getPreferences(MODE_PRIVATE).edit().putString("playback_engine",n==1?"mpv":"exo").apply();d.dismiss();status.setText("Playback engine: "+labels[n]);}).setNegativeButton("Cancel",null).show();}
    private static int streamHttpStatus(Throwable e){for(int i=0;e!=null&&i<12;i++,e=e.getCause())if(e instanceof HttpDataSource.InvalidResponseCodeException)return ((HttpDataSource.InvalidResponseCodeException)e).responseCode;return -1;}
    private LinearLayout root; private EditText portal,mac,search,direct;
    private TextView status; private ListView list; private GridView channelGrid; private ImageView channelHero; private final Set<String> missingLocalArtwork=new HashSet<>(); private BaseAdapter channelPosters; private LinearLayout classicChannelTools, modernChannelTools; private Button backToTv;  private PlayerView video; private ExoPlayer player;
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
    private LinearLayout tvLanding, tvBrowse, tvRail, tvPreviewPanel, tvContent;private FrameLayout tvPreviewFrame,screenLayers;private ImageView tvBackdrop;private TextView tvPreviewPlaceholder;private TextView tvPreviewName,tvPreviewInfo;private Button tvPreviewFull,tvPreviewGuide;private boolean previewLayout(){return television&&modernStyle;}
    private Button fullscreenButton;
    private boolean tvBrowsing=false, television=false;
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
    private String tvGroup="", requestedMovieGroup=null;private String requestedMovieCategory;private PortalClient.Movie requestedMovieItem;
    private final Map<String,Button> tabs=new LinkedHashMap<>();
    private volatile String screen="TV";
    private boolean favouritesOnly=false, compact=false, requestBusy=false;
    private boolean httpPlaybackAccepted=false;
    private int movieRequest=0;
    private MovieBrowse movieBrowse;
    private final ThreadPoolExecutor artworkWorker=new ThreadPoolExecutor(1,1,10L,TimeUnit.SECONDS,new LinkedBlockingDeque<Runnable>(12));
    private final Map<String,List<java.lang.ref.WeakReference<ImageView>>> artworkPending=new HashMap<>();private final Map<String,Long> artworkFailures=new LinkedHashMap<String,Long>(128,.75f,true){@Override protected boolean removeEldestEntry(Map.Entry<String,Long> e){return size()>256;}};
    private final android.util.LruCache<String,android.graphics.Bitmap> artworkCache=new android.util.LruCache<String,android.graphics.Bitmap>(Math.max(2*1024*1024,Math.min(5*1024*1024,(int)(Runtime.getRuntime().maxMemory()/32)))){@Override protected int sizeOf(String k,android.graphics.Bitmap b){return b.getByteCount();}};
    private Runnable movieBack;
    private Runnable showBack;
    private volatile int showRequest=0;private String requestedShowKind;private PortalClient.ShowItem requestedShowItem;
    private String showResumeKey="";
    private android.app.Dialog movieDialog;
    private static final String HTTP_ACCEPTED="network_notice_accepted";
    private static final String SAVED_MAC="portal_mac";
    private static final String DEFAULT_PORTAL="http://new.gprod.co/stalker_portal/server/load.php";
    private Button activationRetry;
    private boolean tvLaunchAttempted=false;
    private final Set<String> hiddenGenres=new HashSet<>();
    private static final int BG=0xff000000,SURFACE=0xff111111,ALT=0xff1b1b1b,BORDER=0xff2a2a2a,ACCENT=0xffe50914,FG=0xfff3f6fb,MUTED=0xff91a1bd;
    private static final int TV_GOLD=0xfff4f4f4,TV_RED=0xffe50914;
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
        s.addState(new int[]{android.R.attr.state_focused},tvGradient(0xff431619,0xff171717,TV_RED,8,true));
        s.addState(new int[]{android.R.attr.state_pressed},tvGradient(0xff431619,0xff171717,TV_RED,8,true));
        s.addState(new int[]{},tvGradient(0xff242424,0xff141414,0xff333333,8,false));return s;
    }
    private ImageView approvedBrand; private Button settingsGear,macSelector,styleSwitch; private boolean modernStyle=true,serialSection=false; private LinearLayout landingBody; private int tvLandingLevel=0;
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
        StateListDrawable s=new StateListDrawable();s.addState(new int[]{android.R.attr.state_focused},shape(television?0xff3b1518:ALT,ACCENT,radius));s.addState(new int[]{android.R.attr.state_pressed},shape(0xff303030,ACCENT,radius));s.addState(new int[]{},shape(color,BORDER,radius));return s;
    }
    private TextView text(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(FG);return t;}
    private TextView heading(String s,int size){TextView t=text(s,size);t.setTypeface(null,Typeface.BOLD);return t;}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(1);return l;}
    private LinearLayout card(LinearLayout parent){
        LinearLayout l=column();l.setPadding(dp(14),dp(12),dp(14),dp(12));l.setBackground(shape(SURFACE,BORDER,20));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,0,0,dp(12));parent.addView(l,lp);return l;
    }
    private EditText input(String hint){EditText e=new EditText(this);e.setHint(hint);e.setSingleLine(true);e.setTextSize(television?17:15);e.setTextColor(FG);e.setHintTextColor(MUTED);e.setPadding(dp(12),dp(9),dp(12),dp(9));e.setBackground(focusShape(SURFACE,12));e.setMinHeight(dp(48));return e;}
    private Button button(String title){Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextColor(FG);b.setTextSize(television?16:13);b.setFocusable(true);b.setMinHeight(dp(television?40:44));b.setMinimumHeight(dp(44));b.setPadding(dp(10),dp(6),dp(10),dp(6));b.setBackground(focusShape(SURFACE,12));return b;}
    private void primary(Button b){b.setTextColor(FG);b.setBackgroundTintList(ColorStateList.valueOf(ACCENT));}
    private void add(LinearLayout parent,View child){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.setMargins(0,dp(4),0,dp(4));parent.addView(child,lp);}
    private void action(LinearLayout p,String label,Runnable run){Button b=button(label);add(p,b);b.setOnClickListener(v->run.run());}
    private ScrollView scroller(LinearLayout parent,LinearLayout contents){ScrollView s=new ScrollView(this);s.setFillViewport(true);parent.addView(s,new LinearLayout.LayoutParams(-1,-1));s.addView(contents,new ScrollView.LayoutParams(-1,-2));return s;}
    @Override public void onCreate(Bundle state){super.onCreate(state);
        television=(getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_TYPE_MASK)==android.content.res.Configuration.UI_MODE_TYPE_TELEVISION||getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK);
        if(television)setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
        httpPlaybackAccepted=getPreferences(MODE_PRIVATE).getBoolean(HTTP_ACCEPTED,false);
        compact=getPreferences(MODE_PRIVATE).getBoolean("compact",false);modernStyle=getPreferences(MODE_PRIVATE).getBoolean("modern_style",true);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        root=column();final int horizontal=television?20:14, vertical=television?24:8;root.setPadding(dp(horizontal),dp(vertical),dp(horizontal),dp(vertical));root.setOnApplyWindowInsetsListener((v,insets)->{v.setPadding(dp(horizontal)+insets.getSystemWindowInsetLeft(),dp(vertical)+insets.getSystemWindowInsetTop(),dp(horizontal)+insets.getSystemWindowInsetRight(),dp(vertical)+insets.getSystemWindowInsetBottom());return insets;});if(television)root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff141414,0xff090909,0xff000000}));else root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff141414,0xff090909,0xff000000}));screenLayers=new FrameLayout(this);screenLayers.setBackgroundColor(PEARL);tvBackdrop=new ImageView(this);tvBackdrop.setScaleType(ImageView.ScaleType.CENTER_CROP);tvBackdrop.setAlpha(.40f);tvBackdrop.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);tvBackdrop.setVisibility(View.GONE);screenLayers.addView(tvBackdrop,new FrameLayout.LayoutParams(-1,-1));screenLayers.addView(root,new FrameLayout.LayoutParams(-1,-1));setContentView(screenLayers);
        toolbar=new LinearLayout(this);toolbar.setGravity(Gravity.CENTER_VERTICAL);root.addView(toolbar);
        pageTitle=heading("JB STREAM PRO",television?23:22);pageTitle.setTextColor(0xfff5f5f5);pageTitle.setMaxLines(1);pageTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);toolbar.addView(pageTitle,new LinearLayout.LayoutParams(0,-2,1));android.graphics.Bitmap brand=approvedArtwork("brand");if(brand!=null){approvedBrand=artworkView(brand);toolbar.addView(approvedBrand,0,new LinearLayout.LayoutParams(0,dp(50),1));}
        if(television){TextView edition=text("தமிழ்  •  நம் பொழுதுபோக்கு",13);edition.setTextColor(0xffcccccc);edition.setPadding(dp(10),0,dp(18),0);toolbar.addView(edition);}
        macSelector=button("MAC ID ▾");macSelector.setSingleLine(true);macSelector.setTextSize(television?14:11);macSelector.setContentDescription("Select saved MAC ID");macSelector.setBackground(cinematicShape(0xff222222,0xff151515,TV_RED));toolbar.addView(macSelector,new LinearLayout.LayoutParams(dp(television?235:76),dp(46)));macSelector.setOnClickListener(v->showMacProfiles());
        Button gear=button("⚙");settingsGear=gear;if(!television){gear.setTextSize(22);gear.setBackground(cinematicShape(0xff312538,0xff181522,TV_GOLD));}gear.setContentDescription("Settings");if(television){gear.setTextSize(24);gear.setSingleLine(true);gear.setBackground(cinemaDashboardShape(0xff292333,0xff171217));}LinearLayout styleControls=column();styleControls.setGravity(Gravity.CENTER);toolbar.addView(styleControls,new LinearLayout.LayoutParams(dp(television?92:78),-2));styleSwitch=button(modernStyle?"Modern":"Classic");styleSwitch.setTextSize(13);styleSwitch.setMinHeight(0);styleSwitch.setMinimumHeight(0);styleSwitch.setPadding(0,0,0,0);styleControls.addView(styleSwitch,new LinearLayout.LayoutParams(-1,dp(34)));styleControls.addView(gear,new LinearLayout.LayoutParams(-1,dp(39)));styleSwitch.setOnClickListener(v->{modernStyle=!modernStyle;getPreferences(MODE_PRIVATE).edit().putBoolean("modern_style",modernStyle).apply();styleSwitch.setText(modernStyle?"Modern":"Classic");showPage("Home");});gear.setOnClickListener(v->showPage("Settings"));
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
        landingBody=column();scroller(tvLanding,landingBody);
        if(television){
            TextView welcome=heading("நேரலை / Live Tamil TV",21);welcome.setTextColor(FG);add(landingBody,welcome);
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
            addPackageRow(landingBody,new String[]{"canada","devotional","sports","tamil"},new int[]{0,0,0,0});
            addPackageRow(landingBody,new String[]{"documentary","moviechannels","realitylive"},new int[]{0,0,0});
            add(landingBody,heading("24/7 சினிமா / Cinema collections",18));
            addPackageRow(landingBody,new String[]{"premieres","cinemania","actors","decades"},new int[]{0,0,0,0});
            addPackageRow(landingBody,new String[]{"genres","dubbed","cinema"},new int[]{0,0,0});
        }else{
            add(landingBody,heading("நேரலை / Live TV",18));
            addTvTiles(landingBody,new String[]{"தமிழ்\nTamil TV"},new String[]{"Tamil"},false);
        }
        organizeButton=button("✦ Smart Organize / தானாக ஒழுங்குபடுத்து");organizeButton.setContentDescription("Smart Organize: refresh and classify provider catalogue");organizeButton.setBackground(cinematicShape(0xff24584e,0xff112b29,TV_GOLD));add(landingBody,organizeButton);organizeButton.setOnClickListener(v->smartOrganize());
        Button showsShortcut=movieTile("தமிழ் நிகழ்ச்சிகள் / TV Shows","Super Singer • Reality • Series");add(landingBody,showsShortcut);showsShortcut.setOnClickListener(v->showPage("Shows"));
        add(landingBody,heading("திரைப்படங்கள் / Movies",television?19:18));
        addTvTiles(landingBody,new String[]{"தமிழ் Movies"},new String[]{"tamil"},true);

        tvBrowse=column();pageTv.addView(tvBrowse,new LinearLayout.LayoutParams(-1,0,1));
        channelHero=new ImageView(this);channelHero.setScaleType(ImageView.ScaleType.CENTER_CROP);channelHero.setClipToOutline(true);channelHero.setBackground(shape(0xff071426,0,10));channelHero.setVisibility(View.GONE);tvBrowse.addView(channelHero,new LinearLayout.LayoutParams(-1,dp(television?138:100)));
        backToTv=button("‹ Back to TV categories");add(tvBrowse,backToTv);backToTv.setOnClickListener(v->returnToTvCategories());
        modernChannelTools=new LinearLayout(this);modernChannelTools.setGravity(Gravity.CENTER_VERTICAL);add(tvBrowse,modernChannelTools);Button backCompact=button("‹");backCompact.setContentDescription("Back to TV categories");modernChannelTools.addView(backCompact,new LinearLayout.LayoutParams(dp(48),dp(44)));backCompact.setOnClickListener(v->returnToTvCategories());TextView browseTitle=text("Live TV",14);browseTitle.setTextColor(FG);modernChannelTools.addView(browseTitle,new LinearLayout.LayoutParams(0,-2,1));Button findChannel=button("⌕ Search");modernChannelTools.addView(findChannel,new LinearLayout.LayoutParams(-2,dp(44)));findChannel.setOnClickListener(v->{EditText query=input("Search channels");query.setText(search.getText());new android.app.AlertDialog.Builder(this).setTitle("Search channels").setView(query).setPositiveButton("Search",(d,w)->search.setText(query.getText())).setNeutralButton("Clear",(d,w)->search.setText("")).setNegativeButton("Cancel",null).show();});modernChannelTools.setVisibility(View.GONE);
        LinearLayout tools=new LinearLayout(this);classicChannelTools=tools;tools.setGravity(Gravity.CENTER_VERTICAL);tvBrowse.addView(tools);
        categories=new Spinner(this);categories.setBackground(focusShape(SURFACE,12));tools.addView(categories,new LinearLayout.LayoutParams(0,dp(48),1));
        guideButton=button("EPG");guideButton.setEnabled(false);tools.addView(guideButton,new LinearLayout.LayoutParams(dp(72),dp(48)));guideButton.setOnClickListener(v->showGuide());
        fullscreenButton=button("⛶");fullscreenButton.setContentDescription("Fullscreen player");tools.addView(fullscreenButton,new LinearLayout.LayoutParams(dp(50),dp(48)));fullscreenButton.setOnClickListener(v->fullScreen());
        guideButton.setVisibility(View.GONE);fullscreenButton.setVisibility(View.GONE);
        search=input("Search channels");add(tvBrowse,search);
        LinearLayout searchActions=new LinearLayout(this);searchActions.setGravity(Gravity.CENTER_VERTICAL);tvBrowse.addView(searchActions);
        channelCount=text("Channels",13);channelCount.setTextColor(MUTED);searchActions.addView(channelCount,new LinearLayout.LayoutParams(0,-2,1));
        addAllButton=button("★ Add all");searchActions.addView(addAllButton,new LinearLayout.LayoutParams(-2,dp(44)));addAllButton.setVisibility(View.GONE);addAllButton.setOnClickListener(v->addSearchFavourites());
        if(television){remoteFavourite=button("★ Favourite selected");searchActions.addView(remoteFavourite,new LinearLayout.LayoutParams(-2,dp(44)));remoteFavourite.setOnClickListener(v->{int pos=modernStyle&&!previewLayout()&&channelGrid!=null?channelGrid.getSelectedItemPosition():list.getSelectedItemPosition();if(pos>=0&&pos<filtered.size())toggleFavourite(filtered.get(pos));else if(selected!=null)toggleFavourite(selected);else status.setText("Highlight a channel first.");});}
        LinearLayout content=new LinearLayout(this);tvContent=content;boolean wide=television||getResources().getConfiguration().screenWidthDp>=600;content.setOrientation(wide?0:1);tvBrowse.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        list=new ListView(this);list.setFocusable(true);if(television){list.setDrawSelectorOnTop(true);list.setSelector(shape(0x2255a7ff,ACCENT,8));list.setItemsCanFocus(false);list.setVerticalScrollBarEnabled(true);}list.setDivider(new android.graphics.drawable.ColorDrawable(BORDER));list.setDividerHeight(dp(1));
        adapter=new ArrayAdapter<PortalClient.Channel>(this,android.R.layout.simple_list_item_1,filtered){
            @Override public View getView(int position,View convertView,android.view.ViewGroup parent){
                PortalClient.Channel c=getItem(position);if(previewLayout())return compactTvRow(c,position,convertView);
                LinearLayout row=column();row.setPadding(dp(12),dp(compact?5:10),dp(12),dp(compact?5:10));row.setBackground(focusShape(SURFACE,10));TextView name=heading((favourites.contains(key(c))?"★  ":"▸  ")+c.name,compact?14:16);name.setMaxLines(2);row.addView(name);
                if(!compact){TextView sub=text(client==null?"Live TV":client.genres.getOrDefault(c.genre,"Live TV"),11);sub.setTextColor(MUTED);row.addView(sub);}return row;
            }
        };list.setAdapter(adapter);
        video=new PlayerView(this);video.setUseController(true);video.setVisibility(View.GONE);
        if(television){
            tvRail=column();tvRail.setPadding(0,0,dp(6),0);ScrollView railScroll=new ScrollView(this);railScroll.setFillViewport(false);railScroll.addView(tvRail,new ScrollView.LayoutParams(-1,-2));content.addView(railScroll,new LinearLayout.LayoutParams(0,-1,18));
            content.addView(list,new LinearLayout.LayoutParams(0,-1,35));
            tvPreviewPanel=column();tvPreviewPanel.setPadding(dp(9),0,0,0);content.addView(tvPreviewPanel,new LinearLayout.LayoutParams(0,-1,47));
            tvPreviewFrame=new FrameLayout(this);tvPreviewFrame.setBackground(shape(0xff102033,0xffc5ceda,12));tvPreviewFrame.setClipToOutline(true);tvPreviewPanel.addView(tvPreviewFrame,new LinearLayout.LayoutParams(-1,0,6));
            tvPreviewPlaceholder=text("▶  Live TV preview",16);tvPreviewPlaceholder.setGravity(Gravity.CENTER);tvPreviewPlaceholder.setTextColor(0xffdce4ee);tvPreviewFrame.addView(tvPreviewPlaceholder,new FrameLayout.LayoutParams(-1,-1));tvPreviewFrame.addView(video,new FrameLayout.LayoutParams(-1,-1));
            tvPreviewName=heading("Select a channel",19);tvPreviewName.setTextColor(INK);tvPreviewName.setPadding(dp(10),dp(8),dp(8),dp(2));tvPreviewPanel.addView(tvPreviewName);
            tvPreviewInfo=text("Press OK to preview. Press OK again for fullscreen.",13);tvPreviewInfo.setTextColor(0xff53647a);tvPreviewInfo.setMaxLines(4);tvPreviewInfo.setPadding(dp(10),dp(4),dp(10),dp(4));tvPreviewPanel.addView(tvPreviewInfo,new LinearLayout.LayoutParams(-1,0,3));
            LinearLayout previewActions=new LinearLayout(this);tvPreviewPanel.addView(previewActions,new LinearLayout.LayoutParams(-1,dp(40)));tvPreviewFull=button("⛶ Fullscreen");tvPreviewGuide=button("EPG");previewActions.addView(tvPreviewFull,new LinearLayout.LayoutParams(0,-1,1));previewActions.addView(tvPreviewGuide,new LinearLayout.LayoutParams(dp(65),-1));tvPreviewFull.setOnClickListener(v->{if(selected!=null&&player!=null&&video.getVisibility()==View.VISIBLE)openTvFullscreen();});tvPreviewGuide.setOnClickListener(v->{if(selected!=null&&!requestBusy)showGuide();});
            railScroll.setVisibility(View.GONE);tvPreviewPanel.setVisibility(View.GONE);
        }else if(wide){content.addView(list,new LinearLayout.LayoutParams(0,-1,1));content.addView(video,new LinearLayout.LayoutParams(0,-1,2));}
        else{content.addView(video,new LinearLayout.LayoutParams(-1,dp(200)));content.addView(list,new LinearLayout.LayoutParams(-1,0,1));}
        channelGrid=new GridView(this);channelGrid.setNumColumns(television?6:wide?4:2);channelGrid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);channelGrid.setHorizontalSpacing(dp(9));channelGrid.setVerticalSpacing(dp(9));channelGrid.setPadding(dp(4),dp(4),dp(4),dp(8));channelGrid.setClipToPadding(false);channelGrid.setFocusable(true);channelGrid.setDrawSelectorOnTop(true);channelGrid.setSelector(tvGradient(0x1028aaff,0x1028aaff,0xff32a9ff,10,true));channelGrid.setVisibility(View.GONE);content.addView(channelGrid,wide?new LinearLayout.LayoutParams(0,-1,3):new LinearLayout.LayoutParams(-1,0,1));
        channelPosters=new BaseAdapter(){public int getCount(){return filtered.size();}public Object getItem(int p){return filtered.get(p);}public long getItemId(int p){return p;}public View getView(int p,View convert,android.view.ViewGroup parent){return channelPoster(filtered.get(p),convert);}};channelGrid.setAdapter(channelPosters);channelGrid.setOnItemClickListener((p,v,pos,id)->resolve(filtered.get(pos)));channelGrid.setOnItemLongClickListener((p,v,pos,id)->{toggleFavourite(filtered.get(pos));return true;});channelGrid.setOnKeyListener((v,key,event)->{if(event.getAction()==KeyEvent.ACTION_UP&&(key==KeyEvent.KEYCODE_MENU||key==KeyEvent.KEYCODE_BOOKMARK)){int pos=channelGrid.getSelectedItemPosition();if(pos>=0&&pos<filtered.size()){toggleFavourite(filtered.get(pos));return true;}}return false;});
        list.setOnItemClickListener((p,v,pos,id)->{if(pos<0||pos>=filtered.size())return;PortalClient.Channel c=filtered.get(pos);if(previewLayout()&&selected!=null&&key(selected).equals(key(c))&&player!=null&&video.getVisibility()==View.VISIBLE&&player.getPlaybackState()!=Player.STATE_IDLE&&player.getPlaybackState()!=Player.STATE_ENDED)openTvFullscreen();else resolve(c);});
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
        portal=input("Provider portal URL");portal.setInputType(17);String storedPortal=getPreferences(MODE_PRIVATE).getString("portal_url",DEFAULT_PORTAL);if("http://new.gprod.co/".equals(storedPortal)||"http://new.gprod.co".equals(storedPortal))storedPortal="http://new.gprod.co/stalker_portal/server/load.php";portal.setText(storedPortal);add(settings,portal);
        endpointButton=button("Choose provider-approved API path");add(settings,endpointButton);endpointButton.setOnClickListener(v->chooseEndpoint());
        mac=input("Provider-assigned MAC address");mac.setInputType(129);mac.setSaveEnabled(false);add(settings,mac);
        String saved=getPreferences(MODE_PRIVATE).getString(SAVED_MAC,getPreferences(MODE_PRIVATE).getString("generated_virtual_mac",""));if(!saved.isEmpty())mac.setText(saved);
        LinearLayout macActions=new LinearLayout(this);settings.addView(macActions);
        generateMacButton=button("Assigned MAC");macActions.addView(generateMacButton,new LinearLayout.LayoutParams(0,-2,1));generateMacButton.setOnClickListener(v->new android.app.AlertDialog.Builder(this).setTitle("Provider-assigned MAC").setMessage("Use only the device identifier assigned by your provider. Add or select it using the front menu.").setPositiveButton("OK",null).show());
        copyMacButton=button("Copy MAC");macActions.addView(copyMacButton,new LinearLayout.LayoutParams(0,-2,1));copyMacButton.setOnClickListener(v->copyVirtualMac());
        savePortalButton=button("Save configuration");add(settings,savePortalButton);savePortalButton.setOnClickListener(v->saveConfiguration(false));
        connect=button("Save & connect");primary(connect);add(settings,connect);connect.setOnClickListener(v->connect());
        direct=input("Authorized HTTP / HTTPS stream URL");direct.setInputType(17);direct.setSaveEnabled(false);add(settings,direct);
        play=button("Play direct stream");add(settings,play);play.setOnClickListener(v->{try{String url=PortalClient.validateStream(direct.getText().toString());showPage("TV");openTvBrowse("");startPlayback(url,"Direct stream");}catch(Exception e){status.setText("Enter a valid HTTP or HTTPS stream URL.");}});
        nav=new LinearLayout(this);nav.setGravity(Gravity.CENTER);nav.setPadding(0,dp(4),0,0);root.addView(nav,new LinearLayout.LayoutParams(-1,dp(64)));
        String[] labels=television?new String[]{"Home","TV","Movies","Shows","Serials","Favorite"}:new String[]{"Home","TV","Movies","Shows","Serials","Favorite"};
        String[] symbols={"⌂","▣","▶","♪","▤","☆"};
        for(int i=0;i<labels.length;i++){final String label=labels[i];Button b=button(symbols[i]+"\n"+("Favorite".equals(label)?"Favourite":label));b.setTextSize(television?16:14);b.setPadding(0,0,0,0);if(television){b.setText(symbols[i]+"  "+("TV".equals(label)?"Live TV":"Favorite".equals(label)?"Favourites":label));b.setBackground(cinemaDashboardShape(0xff26191d,0xff151217));b.setSingleLine(true);if(android.os.Build.VERSION.SDK_INT>=26)b.setAutoSizeTextTypeUniformWithConfiguration(11,16,1,android.util.TypedValue.COMPLEX_UNIT_SP);}else{b.setTextSize(13);b.setMaxLines(2);b.setBackground(cinematicShape(0xff242337,0xff13131e,TV_GOLD));}b.setContentDescription(label);nav.addView(b,new LinearLayout.LayoutParams(0,-1,1));tabs.put(label,b);b.setOnClickListener(v->{showPage(label);});}
        if(television){root.removeView(nav);root.addView(nav,1,new LinearLayout.LayoutParams(-1,dp(48)));}
        rebuildCategories();
        if(television){
            prepareTvIdentity();
            refreshMacSelector();
            showPage(httpPlaybackAccepted&&validMac(getPreferences(MODE_PRIVATE).getString(SAVED_MAC,""))?"Home":"Activation");
        }else{refreshMacSelector();showPage("Home");}
        introPending=false; // Recovery build bypasses the optional intro without changing saved preferences.
        if(!television&&!getPreferences(MODE_PRIVATE).contains(SAVED_MAC))status.setText("First setup: open Settings → Portal Configuration.");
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
        macSelector.setText(validMac(id)?(television?"MAC "+id+" ▾":"MAC ▾"):"MAC ID ▾");
        macSelector.setContentDescription(validMac(id)?"Select MAC ID. Active "+id:"Add or select authorized MAC ID");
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
        EditText entry=input("XX:XX:XX:XX:XX:XX");entry.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this).setTitle("Add authorized MAC ID").setMessage("Enter an identifier assigned to you by your provider. It is saved only on this device.").setView(entry).setNegativeButton("Cancel",null).setPositiveButton("Save & connect",null).create();
        dialog.setOnShowListener(d->dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{String id=entry.getText().toString().trim().toUpperCase(Locale.ROOT);if(!validMac(id)){entry.setError("Use six pairs of hexadecimal digits separated by colons");return;}dialog.dismiss();selectMacProfile(url,id);}));
        dialog.show();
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
        if(url.isEmpty()||"http://new.gprod.co".equals(url)||"http://new.gprod.co/".equals(url))url=DEFAULT_PORTAL;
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
        states.addState(new int[]{android.R.attr.state_focused},tvGradient(0xff611014,0xff301012,TV_RED,8,true));
        states.addState(new int[]{android.R.attr.state_pressed},tvGradient(0xff611014,0xff301012,TV_RED,8,true));
        states.addState(new int[]{android.R.attr.state_selected},tvGradient(0xffb00913,0xff83080d,TV_RED,8,false));
        states.addState(new int[]{},tvGradient(0xff202020,0xff151515,0xff303030,8,false));
        return states;
    }
    private final Map<String,TextView> packageCounts=new LinkedHashMap<>();
    private Map<PortalClient.Channel,Integer> packageIndex=Collections.emptyMap();
    private Button organizeButton;
    private Map<String,String> organizedVod=Collections.emptyMap();
    private PortalClient organizedClient;
    private long organizedAt;
    private void addPackageRow(LinearLayout parent,String[] ids,int[] colors){
        LinearLayout row=new LinearLayout(this);row.setClipChildren(false);row.setClipToPadding(false);parent.addView(row,new LinearLayout.LayoutParams(-1,-2));
        for(int i=0;i<ids.length;i++){
            final String id=ids[i];int color=colors[i];
            LinearLayout panel=column();panel.setGravity(Gravity.CENTER_VERTICAL);panel.setPadding(dp(12),dp(6),dp(12),dp(6));
            StateListDrawable bg=new StateListDrawable();
            bg.addState(new int[]{android.R.attr.state_focused},tvGradient(0xff431619,0xff171717,TV_RED,8,true));
            bg.addState(new int[]{android.R.attr.state_pressed},tvGradient(0xff431619,0xff171717,TV_RED,8,true));
            bg.addState(new int[]{},tvGradient(0xff262626,0xff151515,0xff333333,8,false));panel.setBackground(bg);
            TextView title=heading(TamilPackages.title(id),17);title.setGravity(Gravity.CENTER_VERTICAL);title.setSingleLine(true);
            if(android.os.Build.VERSION.SDK_INT>=26)title.setAutoSizeTextTypeUniformWithConfiguration(11,17,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            panel.addView(title,new LinearLayout.LayoutParams(-1,dp(29)));
            TextView subtitle=text(TamilPackages.subtitle(id),12);subtitle.setTextColor(0xfff3e2cc);subtitle.setSingleLine(true);
            if(android.os.Build.VERSION.SDK_INT>=26)subtitle.setAutoSizeTextTypeUniformWithConfiguration(9,12,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            panel.addView(subtitle,new LinearLayout.LayoutParams(-1,dp(20)));
            TextView count=text("—",11);count.setTextColor(0xffded4e4);panel.addView(count,new LinearLayout.LayoutParams(-1,dp(17)));if(!"Home".equals(screen))packageCounts.put(id,count);else{int n=0;for(PortalClient.Channel c:channels)if(!hiddenGenres.contains(c.genre)&&packageMatch(c,id))n++;count.setText(n+" channels");}
            panel.setContentDescription(TamilPackages.title(id)+" / "+TamilPackages.subtitle(id));tvFocus(panel);
            panel.setOnClickListener(v->{if(!"TV".equals(screen))showPage("TV");openTvBrowse("@pkg:"+id);});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(76),1);lp.setMargins(dp(5),dp(4),dp(5),dp(4));row.addView(panel,lp);
            if("sun".equals(id)&&!"Home".equals(screen))firstTvTile=panel;
        }
    }
    private boolean packageMatch(PortalClient.Channel c,String id){
        return TamilPackages.has(packageIndex.getOrDefault(c,0),id);
    }
    private void refreshPackageCounts(){
        if(!television||packageCounts.isEmpty())return;
        for(Map.Entry<String,TextView> entry:packageCounts.entrySet()){
            int n=0;if(client!=null)for(PortalClient.Channel c:channels)if(!hiddenGenres.contains(c.genre)&&packageMatch(c,entry.getKey()))n++;
            entry.getValue().setText(client==null?"Connect to load":n+" channels");
        }
    }
    private void addTvTiles(LinearLayout parent,String[] labels,String[] values,boolean movies){
        int columns=television?labels.length:2;LinearLayout row=null;
        for(int i=0;i<labels.length;i++){
            if(i%columns==0){row=new LinearLayout(this);row.setClipChildren(false);row.setClipToPadding(false);parent.addView(row,new LinearLayout.LayoutParams(-1,-2));}
            final String value=values[i];
            View tile;
            if(television){
                String[] icons=movies?new String[]{"தமிழ்","EN","▤"}:new String[]{"தமிழ்","EN","⚽","▣"};
                String[] names=movies?new String[]{"தமிழ் திரைப்படங்கள்","English Movies","அனைத்துப் படங்கள்"}:new String[]{"தமிழ் TV","English TV","விளையாட்டு","அனைத்து சேனல்கள்"};
                String[] details=movies?new String[]{"Tamil Movies","ஆங்கிலத் திரைப்படங்கள்","All Movies"}:new String[]{"Tamil TV","ஆங்கிலச் சேனல்கள்","Sports","All TV"};
                int[] starts=movies?new int[]{0xff671e29,0xff342128,0xff413026}:new int[]{0xff65212b,0xff372129,0xff483027,0xff30232a};
                int[] ends=movies?new int[]{0xff251018,0xff171217,0xff1d1714}:new int[]{0xff251014,0xff181216,0xff211714,0xff151217};
                int[] accents=movies?new int[]{TV_GOLD,0xfff5d5cf,TV_GOLD}:new int[]{TV_GOLD,0xfff5d5cf,TV_GOLD,0xfff5d5cf};
                LinearLayout panel=column();panel.setGravity(Gravity.CENTER_VERTICAL);panel.setPadding(dp(13),dp(7),dp(13),dp(7));panel.setBackground(cinemaDashboardShape(starts[i],ends[i]));
                TextView symbol=heading(icons[i],18);symbol.setTextColor(accents[i]);symbol.setSingleLine(true);symbol.setIncludeFontPadding(false);panel.addView(symbol,new LinearLayout.LayoutParams(-1,dp(25)));
                TextView name=heading(names[i],16);name.setSingleLine(true);name.setGravity(Gravity.CENTER_VERTICAL);if(android.os.Build.VERSION.SDK_INT>=26)name.setAutoSizeTextTypeUniformWithConfiguration(11,16,1,android.util.TypedValue.COMPLEX_UNIT_SP);panel.addView(name,new LinearLayout.LayoutParams(-1,dp(31)));
                TextView subtitle=text(details[i],12);subtitle.setTextColor(0xffdfd1d4);subtitle.setSingleLine(true);subtitle.setGravity(Gravity.CENTER_VERTICAL);if(android.os.Build.VERSION.SDK_INT>=26)subtitle.setAutoSizeTextTypeUniformWithConfiguration(9,12,1,android.util.TypedValue.COMPLEX_UNIT_SP);panel.addView(subtitle,new LinearLayout.LayoutParams(-1,dp(22)));
                panel.setContentDescription(names[i]+" / "+details[i]);tvFocus(panel);tile=panel;
            }else{
                String[] symbols=movies?new String[]{"தமிழ்","EN","▤"}:new String[]{"தமிழ்","EN","⚽","▣"};
                String[] names=movies?new String[]{"தமிழ் திரைப்படங்கள்","English Movies","அனைத்துப் படங்கள்"}:new String[]{"தமிழ் TV","English TV","விளையாட்டு","அனைத்து சேனல்கள்"};
                String[] sub=movies?new String[]{"Tamil Movies","ஆங்கிலம்","All Movies"}:new String[]{"Tamil TV","ஆங்கிலம்","Sports","All TV"};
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
    private void hideTvPlayer(){
        tvRequest++;selected=null;releasePlayback();
        video.setVisibility(View.GONE);if(tvPreviewPlaceholder!=null)tvPreviewPlaceholder.setVisibility(View.VISIBLE);guideButton.setVisibility(View.GONE);fullscreenButton.setVisibility(View.GONE);guideButton.setEnabled(false);
    }
    private void returnToTvCategories(){if("Favorite".equals(screen)){showPage("Home");return;}int level=tvLandingLevel;showPage("TV");if(modernStyle&&level>0)renderApprovedTvLanding(level);}
    private void updateChannelBrowserStyle(){
        if(channelGrid==null)return;
        list.setVisibility(modernStyle&&!previewLayout()?View.GONE:View.VISIBLE);channelGrid.setVisibility(modernStyle&&!previewLayout()?View.VISIBLE:View.GONE);
        backToTv.setVisibility(modernStyle?View.GONE:View.VISIBLE);classicChannelTools.setVisibility(modernStyle?View.GONE:View.VISIBLE);search.setVisibility(modernStyle?View.GONE:View.VISIBLE);modernChannelTools.setVisibility(modernStyle?View.VISIBLE:View.GONE);
        if(previewLayout()&&tvBrowsing){
            screenLayers.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xfffdfdff,0xffe2e7ef,0xfff9fafc}));root.setBackgroundColor(android.graphics.Color.TRANSPARENT);toolbar.setBackgroundColor(0x00ffffff);pageTitle.setTextColor(INK);status.setTextColor(INK);channelCount.setTextColor(INK);list.setDividerHeight(dp(3));list.setDivider(new android.graphics.drawable.ColorDrawable(0x00ffffff));list.setSelector(tvGradient(0x18ee1828,0x18ee1828,0xffc91d2e,8,true));list.setPadding(0,0,dp(5),0);
            if(tvRail!=null){((View)tvRail.getParent()).setVisibility(View.VISIBLE);tvPreviewPanel.setVisibility(View.VISIBLE);populateTvRail();String group=tvGroup.startsWith("@pkg:")?tvGroup.substring(5):"Sports".equalsIgnoreCase(tvGroup)?"sports":"entertainment";android.graphics.Bitmap art=localCinematic("hero_"+group);if(art==null)art=boundedLocalArtwork("ent_"+group,800,480);if(art==null)art=boundedLocalArtwork("network_"+group,800,480);if(art==null)art=localCinematic("hero_entertainment");tvBackdrop.setImageBitmap(art);tvBackdrop.setVisibility(art==null?View.GONE:View.VISIBLE);tvPreviewArtworkClear();tvPreviewName.setText("Select a channel");tvPreviewInfo.setText("Press OK to preview • OK again for fullscreen");}
        }else{clearTvBackdrop();if(tvRail!=null){((View)tvRail.getParent()).setVisibility(View.GONE);tvPreviewPanel.setVisibility(tvBrowsing&&!modernStyle?View.VISIBLE:View.GONE);}list.setDividerHeight(dp(1));list.setSelector(shape(0x2255a7ff,ACCENT,8));if(modernStyle&&tvBrowsing){root.setBackgroundColor(0xff071426);toolbar.setBackgroundColor(0xff071426);pageTitle.setTextColor(FG);status.setTextColor(MUTED);channelCount.setTextColor(MUTED);}}
        if(channelHero!=null){String category=tvGroup.startsWith("@pkg:")?tvGroup.substring(5):"entertainment";android.graphics.Bitmap hero=modernStyle&&tvBrowsing&&!previewLayout()?localCinematic("hero_"+category):null;channelHero.setImageBitmap(hero);channelHero.setVisibility(hero!=null?View.VISIBLE:View.GONE);}
        if(modernChannelTools!=null&&modernChannelTools.getChildCount()>1){TextView title=(TextView)modernChannelTools.getChildAt(1);title.setText(favouritesOnly?"Favourites":tvGroup.startsWith("@pkg:")?TamilPackages.title(tvGroup.substring(5)):"All channels");title.setTextColor(previewLayout()?INK:FG);}
        if(television&&modernStyle)channelGrid.setNumColumns("@pkg:sports".equals(tvGroup)?8:6);
    }
    private void tvPreviewArtworkClear(){if(tvPreviewPlaceholder!=null)tvPreviewPlaceholder.setVisibility(video.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);}
    private void clearTvBackdrop(){if(tvBackdrop!=null){tvBackdrop.setVisibility(View.GONE);tvBackdrop.setImageDrawable(null);}}
    private void populateTvRail(){
        tvRail.removeAllViews();String[] ids={"tamil","entertainment","cinema","music","comedy","sports","news","devotional","kids","documentary","canada","realitylive"};String[] titles={"All Tamil","Entertainment","24/7 Cinema","Music","Comedy","Sports","News","Devotional","Kids","Documentaries","Canadian Tamil","Live Reality"};
        for(int i=0;i<ids.length;i++){final String id=ids[i];int count=0;for(PortalClient.Channel c:channels)if(packageMatch(c,id)&&!hiddenGenres.contains(c.genre))count++;if(count==0&&client!=null)continue;boolean active=("@pkg:"+id).equals(tvGroup)||("tamil".equals(id)&&tvGroup.isEmpty()&&!favouritesOnly);Button item=button(titles[i]+" ("+count+")");item.setTextSize(12);item.setSingleLine(true);item.setEllipsize(android.text.TextUtils.TruncateAt.END);item.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);item.setTextColor(active?0xffffffff:INK);StateListDrawable bg=new StateListDrawable();bg.addState(new int[]{android.R.attr.state_focused},tvGradient(0xffffe7e8,0xfff5c9cc,0xffd51a31,8,true));bg.addState(new int[]{},active?tvGradient(0xffb81220,0xffe3363e,0xffb81220,8,false):tvGradient(0xbafcfdff,0xb3e7ebf1,0x90ccd5df,8,false));item.setBackground(bg);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(34));lp.bottomMargin=dp(3);tvRail.addView(item,lp);item.setOnClickListener(v->{if("Favorite".equals(screen))showPage("TV");openTvBrowse("@pkg:"+id);});}
    }
    private View compactTvRow(PortalClient.Channel c,int pos,View recycled){
        LinearLayout row;TextView number,name,quality;ImageView icon;
        if(recycled instanceof LinearLayout&&((LinearLayout)recycled).getChildCount()==4){row=(LinearLayout)recycled;number=(TextView)row.getChildAt(0);icon=(ImageView)row.getChildAt(1);name=(TextView)row.getChildAt(2);quality=(TextView)row.getChildAt(3);}else{row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(5),dp(2),dp(5),dp(2));row.setLayoutParams(new AbsListView.LayoutParams(-1,dp(38)));row.setBackground(tvGradient(0xc4fcfdff,0xb8e9edf3,0x90cbd3de,7,false));number=text("",11);number.setTextColor(INK);row.addView(number,new LinearLayout.LayoutParams(dp(28),-2));icon=new ImageView(this);icon.setScaleType(ImageView.ScaleType.FIT_CENTER);row.addView(icon,new LinearLayout.LayoutParams(dp(40),dp(29)));name=heading("",13);name.setTextColor(INK);name.setSingleLine(true);name.setEllipsize(android.text.TextUtils.TruncateAt.END);name.setPadding(dp(5),0,dp(3),0);row.addView(name,new LinearLayout.LayoutParams(0,-2,1));quality=text("",10);quality.setTextColor(INK);quality.setGravity(Gravity.CENTER);quality.setBackground(shape(0xffe1e7ef,0xffa9b7c9,5));row.addView(quality,new LinearLayout.LayoutParams(dp(27),dp(20)));}
        number.setText(String.format(Locale.ROOT,"%03d",pos+1));name.setText((favourites.contains(key(c))?"★ ":"")+c.name);String n=c.name.toUpperCase(Locale.ROOT);quality.setText(n.contains("4K")?"4K":n.contains("HD")?"HD":"TV");String exact="channel_"+c.name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+","_").replaceAll("^_+|_+$","");android.graphics.Bitmap art=boundedLocalArtwork(exact,72,72);icon.setTag(null);icon.setImageBitmap(art);if(art==null&&client!=null&&!c.artwork.isEmpty())loadArtworkUrl(client.channelArtworkUrl(c),icon,true,96,96);row.setContentDescription(c.name+" "+quality.getText());return row;
    }
    private android.graphics.Bitmap localCinematic(String id){
        return boundedLocalArtwork(id,id.startsWith("hero_")?800:240,id.startsWith("hero_")?300:360);
    }
    private android.graphics.Bitmap boundedLocalArtwork(String id,int maxW,int maxH){
        String key="local:"+id+":"+maxW+":"+maxH;android.graphics.Bitmap cached=artworkCache.get(key);if(cached!=null)return cached;if(missingLocalArtwork.contains(id))return null;
        try{android.graphics.BitmapFactory.Options opts=new android.graphics.BitmapFactory.Options();opts.inJustDecodeBounds=true;try(java.io.InputStream in=getAssets().open("design/"+id+".webp")){android.graphics.BitmapFactory.decodeStream(in,null,opts);}if(opts.outWidth<=0||opts.outHeight<=0)return null;opts.inSampleSize=1;while(opts.outWidth/opts.inSampleSize>maxW||opts.outHeight/opts.inSampleSize>maxH)opts.inSampleSize*=2;opts.inJustDecodeBounds=false;opts.inPreferredConfig=android.graphics.Bitmap.Config.RGB_565;try(java.io.InputStream in=getAssets().open("design/"+id+".webp")){android.graphics.Bitmap bmp=android.graphics.BitmapFactory.decodeStream(in,null,opts);if(bmp!=null)artworkCache.put(key,bmp);return bmp;}}catch(java.io.IOException e){missingLocalArtwork.add(id);return null;}catch(OutOfMemoryError e){artworkCache.evictAll();return null;}
    }
    private String channelTheme(PortalClient.Channel c){
        if(tvGroup.startsWith("@pkg:")){String p=tvGroup.substring(5);switch(p){case "sports":return "ent_sports";case "music":return "ent_music";case "comedy":return "ent_comedy";case "news":return "ent_news";case "cinema":return "ent_cinema";case "devotional":return "ent_devotional";case "kids":return "ent_kids";case "documentary":return "ent_documentary";case "canada":return "ent_canada";case "realitylive":return "ent_realitylive";}}
        for(String p:new String[]{"sports","music","comedy","news","cinema","devotional","kids","documentary","canada","realitylive"})if(packageMatch(c,p)){switch(p){case "documentary":return "ent_documentary";case "canada":return "ent_canada";default:return "ent_"+p;}}
        return "ent_entertainment";
    }
    private android.graphics.Bitmap namedChannelArtwork(PortalClient.Channel c,String theme){
        String key="generated:"+theme+":"+c.name;android.graphics.Bitmap old=artworkCache.get(key);if(old!=null)return old;
        int w=400,h=600;android.graphics.Bitmap bmp=android.graphics.Bitmap.createBitmap(240,360,android.graphics.Bitmap.Config.RGB_565);android.graphics.Canvas canvas=new android.graphics.Canvas(bmp);canvas.scale(.6f,.6f);android.graphics.Paint paint=new android.graphics.Paint(3);
        int[] accents={0xff1676cd,0xff7541b8,0xffb33d4b,0xff148d82,0xffbc8225,0xff3654b1};int accent=accents[Math.floorMod(c.name.hashCode(),accents.length)];
        paint.setShader(new android.graphics.LinearGradient(0,0,w,h,new int[]{accent,0xff10243b,0xff020914},null,android.graphics.Shader.TileMode.CLAMP));canvas.drawRect(0,0,w,h,paint);paint.setShader(null);
        String heroId="hero_"+theme.replace("ent_","");android.graphics.Bitmap art=localCinematic(heroId);
        if(art!=null){int sw=art.getWidth(),sh=art.getHeight();int cw=Math.min(sw,Math.round(sh*w/340f));int start=Math.max(0,Math.min(sw-cw,(sw-cw)*(2+Math.floorMod(c.name.hashCode(),4))/5));paint.setAlpha(180);canvas.drawBitmap(art,new android.graphics.Rect(start,0,start+cw,sh),new android.graphics.Rect(0,250,w,590),paint);paint.setAlpha(255);}
        paint.setShader(new android.graphics.LinearGradient(0,0,0,h,new int[]{0xff091526,0xf0132136,0x00102030,0xff030915},new float[]{0f,.34f,.63f,1f},android.graphics.Shader.TileMode.CLAMP));canvas.drawRect(0,0,w,h,paint);paint.setShader(null);
        paint.setColor(accent);canvas.drawRoundRect(20,24,380,32,4,4,paint);
        paint.setColor(0xfff5f8ff);paint.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));paint.setTextAlign(android.graphics.Paint.Align.CENTER);
        String name=c.name.trim();if(name.length()>90)name=name.substring(0,90);String[] words=name.split("\\s+");java.util.ArrayList<String> lines=new java.util.ArrayList<>();String line="";
        paint.setTextSize(39);for(String word:words){String next=line.isEmpty()?word:line+" "+word;if(!line.isEmpty()&&paint.measureText(next)>350){lines.add(line);line=word;}else line=next;}if(!line.isEmpty())lines.add(line);
        float size=lines.size()>4?29:39;paint.setTextSize(size);float y=100;for(String part:lines){if(y>285)break;float fit=Math.min(size,350*size/Math.max(1,paint.measureText(part)));paint.setTextSize(fit);canvas.drawText(part,200,y,paint);paint.setTextSize(size);y+=size+7;}
        paint.setTextSize(23);paint.setColor(0xffc6dafa);canvas.drawText("LIVE TV",200,559,paint);artworkCache.put(key,bmp);return bmp;
    }
    private View channelPoster(PortalClient.Channel c,View recycled){
        LinearLayout tile;ImageView art;TextView label,sub;
        if(recycled instanceof LinearLayout&&((LinearLayout)recycled).getChildCount()==3){tile=(LinearLayout)recycled;art=(ImageView)tile.getChildAt(0);label=(TextView)tile.getChildAt(1);sub=(TextView)tile.getChildAt(2);}
        else{tile=column();tile.setPadding(dp(7),dp(7),dp(7),dp(7));GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff1b3759,0xff081321});bg.setCornerRadius(dp(12));bg.setStroke(dp(1),0xff48627e);tile.setBackground(bg);
        art=new ImageView(this);art.setScaleType(ImageView.ScaleType.FIT_CENTER);tile.addView(art,new LinearLayout.LayoutParams(-1,dp(television?112:136)));
        label=heading("",television?14:13);label.setGravity(Gravity.CENTER);label.setMaxLines(2);label.setEllipsize(android.text.TextUtils.TruncateAt.END);tile.addView(label,new LinearLayout.LayoutParams(-1,dp(40)));
        sub=text("",11);sub.setTextColor(0xffa9c8e8);sub.setGravity(Gravity.CENTER);sub.setSingleLine(true);tile.addView(sub,new LinearLayout.LayoutParams(-1,dp(19)));}
        label.setText((favourites.contains(key(c))?"★ ":"")+c.name);String lang=c.language==null?"":c.language;String quality=c.name.toUpperCase(Locale.ROOT).contains("4K")?"4K":c.name.toUpperCase(Locale.ROOT).contains("HD")?"HD":"LIVE";
        sub.setText((lang.isEmpty()?"LIVE TV":lang)+"  •  "+quality);
        tile.setContentDescription(c.name+" "+sub.getText());String theme=channelTheme(c);String exact="channel_"+c.name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+","_").replaceAll("^_+|_+$","");android.graphics.Bitmap individual=localCinematic(exact);
        int width=channelGrid.getColumnWidth();if(width>dp(30)){int h=Math.round((width-dp(14))*1.5f);if(art.getLayoutParams().height!=h){art.getLayoutParams().height=h;art.requestLayout();}}
        art.setTag(null);art.setImageBitmap(individual!=null?individual:namedChannelArtwork(c,theme));
        if(client!=null&&individual==null)loadArtworkUrl(client.channelArtworkUrl(c),art,true);return tile;
    }
    private void openTvBrowse(String group){
        if(!"TV".equals(screen))return;
        startupPending=false;tvBrowsing=true;tvGroup=group;
        tvLanding.setVisibility(View.GONE);tvBrowse.setVisibility(View.VISIBLE);root.setBackgroundColor(BG);toolbar.setBackgroundColor(BG);pageTitle.setTextColor(FG);status.setTextColor(MUTED);
        pageTitle.setText(group.startsWith("@pkg:")?TamilPackages.title(group.substring(5)):group.isEmpty()?"All TV":"Tamil".equals(group)?"தமிழ் TV":"Sports".equals(group)?"Sports":"English TV");
        hideTvPlayer();updateChannelBrowserStyle();categories.setSelection(0);search.setText(group.startsWith("@pkg:")?"":group);filter();
        if(client!=null)status.setText("");else if(!requestBusy)status.setText("Connect your portal in Settings.");
        if(television){if(!filtered.isEmpty()){if(modernStyle&&!previewLayout()){channelGrid.setSelection(0);focusContent(channelGrid);}else{list.setSelection(0);focusContent(list);}}else focusContent(modernStyle?modernChannelTools.getChildAt(2):categories);}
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
        if(television&&player!=null&&video!=null&&video.isShown()&&handleChannelKey(event))return true;
        return super.dispatchKeyEvent(event);
    }
    private void openStartupFullscreen(){
        if(player==null||!foreground||isFinishing())return;
        PlayerView full=new PlayerView(this);full.setUseController(true);full.setControllerShowTimeoutMs(3500);full.setFocusable(true);
        final android.app.Dialog d=livePlayerDialog(full);startupDialog=d;
        FrameLayout content=new FrameLayout(this);content.setBackgroundColor(BG);content.addView(full,new FrameLayout.LayoutParams(-1,-1));
        Button back=button("‹ Menu");back.setContentDescription("Back to main menu");FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp(96),dp(44),Gravity.TOP|Gravity.LEFT);lp.setMargins(dp(12),dp(12),0,0);content.addView(back,lp);
        video.setPlayer(null);full.setPlayer(player);d.setContentView(content);
        back.setOnClickListener(v->d.dismiss());d.setOnDismissListener(v->{tvRequest++;startupDialog=null;full.setPlayer(null);if(player!=null)video.setPlayer(player);if(!isFinishing()&&!isDestroyed())showPage("TV");});d.show();
        if(d.getWindow()!=null){d.getWindow().setLayout(-1,-1);d.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_LAYOUT_STABLE|View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN|View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);}
    }
    private void openTvFullscreen(){
        if(player==null||!foreground||isFinishing()||liveFullscreenDialog!=null)return;
        PlayerView full=new PlayerView(this);full.setUseController(true);full.setControllerShowTimeoutMs(3500);full.setFocusable(true);
        final android.app.Dialog d=livePlayerDialog(full);liveFullscreenDialog=d;
        video.setPlayer(null);full.setPlayer(player);d.setContentView(full);
        d.setOnDismissListener(v->{tvRequest++;liveFullscreenDialog=null;full.setPlayer(null);if(player!=null){video.setPlayer(player);if(!previewLayout())player.stop();}video.setVisibility(previewLayout()&&player!=null?View.VISIBLE:View.GONE);guideButton.setVisibility(View.GONE);fullscreenButton.setVisibility(View.GONE);if(tvBrowsing&&foreground){if(modernStyle&&!previewLayout())channelGrid.requestFocus();else list.requestFocus();}});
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
    private void refreshHome(){
        String configured=getPreferences(MODE_PRIVATE).getString("portal_url","");
        boolean saved=getPreferences(MODE_PRIVATE).contains(SAVED_MAC);
        homeInfo.setText(client==null?(saved?"Saved portal • not connected":"Not configured • open Settings"):"Connected • "+channels.size()+" channels"+(configured.isEmpty()?"":"\nPortal: "+configured));
    }
    private void showPage(String target){
        serialSection="Serials".equals(target)||("Shows".equals(target)&&"Shows".equals(screen)&&serialSection);if("Serials".equals(target))target="Shows";
        startupPending=false;
        if("Shows".equals(screen)){showRequest++;showBack=null;if(movieDialog!=null)movieDialog.dismiss();}
        boolean wasMovie="Movies".equals(screen);
        if(wasMovie&&!"Movies".equals(target)){movieBrowse=null;movieRequest++;movieBack=null;if(movieDialog!=null)movieDialog.dismiss();}
        if("TV".equals(screen)||"Favorite".equals(screen)){hideTvPlayer();}else if(!"TV".equals(target)&&!"Favorite".equals(target)&&player!=null){releasePlayback();}
        screen=target;applyStyleChrome();tvCatalogueChrome(false);favouritesOnly="Favorite".equals(target);if(!"Activation".equals(target))activationRetry=null;nav.setVisibility("Activation".equals(target)||modernStyle?View.GONE:View.VISIBLE);
        pageTitle.setText("Home".equals(target)||"TV".equals(target)||"Activation".equals(target)?"JB STREAM PRO":"Favorite".equals(target)?"Favourite":target);
        pageHome.setVisibility("Home".equals(target)?View.VISIBLE:View.GONE);
        boolean live="TV".equals(target)||favouritesOnly;pageTv.setVisibility(live?View.VISIBLE:View.GONE);
        pageOther.setVisibility(!live&&!"Home".equals(target)?View.VISIBLE:View.GONE);
        for(Map.Entry<String,Button> e:tabs.entrySet()){e.getValue().setTextColor(target.equals(e.getKey())?TV_GOLD:(television?0xffd1c6ca:MUTED));e.getValue().setSelected(target.equals(e.getKey()));}
        if("Home".equals(target)){renderApprovedHome();return;}
        if(live){renderApprovedTvLanding(0);tvBrowsing=favouritesOnly;tvGroup="";tvLanding.setVisibility(favouritesOnly?View.GONE:View.VISIBLE);tvBrowse.setVisibility(favouritesOnly?View.VISIBLE:View.GONE);search.setText("");categories.setSelection(0);updateChannelBrowserStyle();filter();if(client!=null&&!requestBusy)status.setText("");if(television)focusContent(favouritesOnly?(filtered.isEmpty()?(modernStyle?modernChannelTools.getChildAt(2):categories):(modernStyle&&!previewLayout()?channelGrid:list)):firstTvTile);if(!modernStyle&&!favouritesOnly)openTvBrowse("");return;}
        parkMenuFocus();pageOther.removeAllViews();LinearLayout body=column();scroller(pageOther,body);
        if("Activation".equals(target)){
            renderActivation(body);
        }else if("Movies".equals(target)){
            renderMovies(body);
        }else if("Shows".equals(target)){
            renderShows(body);
        }else if("Portals".equals(target)){
            LinearLayout c=card(body);c.addView(heading("Portal Configuration",20));TextView hint=text("Save your authorized Stalker portal URL and MAC on this device. Use Save & connect to load channels.",13);hint.setTextColor(MUTED);c.addView(hint);
            if(settings.getParent()!=null)((android.view.ViewGroup)settings.getParent()).removeView(settings);c.addView(settings);settings.setVisibility(View.VISIBLE);
            action(c,"Back to Settings",()->showPage("Settings"));
        }else if("Settings".equals(target)){
            LinearLayout c=card(body);action(c,"Application Info",()->showPage("Application Info"));action(c,"Application Status Info",()->showPage("Application Status Info"));action(c,"Portal Configuration",()->showPage("Portals"));action(c,"Reload saved portal",()->reloadSavedPortal());action(c,"Smart Organize / தானாக ஒழுங்குபடுத்து",()->smartOrganize());
            Switch auto=new Switch(this);auto.setText("Auto-play Tamil TV in fullscreen");auto.setTextColor(FG);auto.setChecked(getPreferences(MODE_PRIVATE).getBoolean(AUTO_TAMIL,false));add(c,auto);
            TextView explain=text("On launch, play the last opened Tamil channel, or the first matching Tamil channel. Back returns to the main menu.",13);explain.setTextColor(MUTED);add(c,explain);
            Switch autoMovies=new Switch(this);autoMovies.setText("Open தமிழ் Movies on startup");autoMovies.setTextColor(FG);autoMovies.setChecked(getPreferences(MODE_PRIVATE).getBoolean(AUTO_MOVIES,false));add(c,autoMovies);
            TextView movieExplain=text("Open Tamil movie categories automatically. Back returns to the movie menu, then the main dashboard.",13);movieExplain.setTextColor(MUTED);add(c,movieExplain);
            auto.setOnCheckedChangeListener((v,on)->{if(on)autoMovies.setChecked(false);getPreferences(MODE_PRIVATE).edit().putBoolean(AUTO_TAMIL,on).apply();startupPending=false;});
            autoMovies.setOnCheckedChangeListener((v,on)->{if(on)auto.setChecked(false);getPreferences(MODE_PRIVATE).edit().putBoolean(AUTO_MOVIES,on).apply();startupPending=false;});
            Switch intro=new Switch(this);intro.setText("Opening screen / தொடக்க வரவேற்பு");intro.setTextColor(FG);intro.setChecked(getPreferences(MODE_PRIVATE).getBoolean("tiger_intro",true));add(c,intro);intro.setOnCheckedChangeListener((v,on)->getPreferences(MODE_PRIVATE).edit().putBoolean("tiger_intro",on).apply());
            action(c,"Playback engine — "+("mpv".equals(engineMode())?"MPV external":"ExoPlayer"),()->chooseEngine());action(c,"Playback details",()->new android.app.AlertDialog.Builder(this).setTitle("Actual stream details").setMessage(playbackDetails).setPositiveButton("OK",null).show());action(c,"Appearance",()->showPage("Appearance"));action(c,"Update MAC",()->showPage("Portals"));action(c,"Manage Categories",()->showPage("Manage Categories"));action(c,"Clear Cache",()->clearCache());
            
        }else if("Application Info".equals(target)||"Application Status Info".equals(target)){
            LinearLayout c=card(body);c.addView(heading("JB Stream Pro 0.9.0",20));c.addView(text(client==null?"Portal not connected":"Portal connected • "+channels.size()+" live channels",14));c.addView(text("Independent player • provider authorization required",13));c.addView(text("MAG model reported by portal: "+(client==null?"Not connected":client.reportedMagModel),14));action(c,"Settings",()->showPage("Settings"));
        }else if("Appearance".equals(target)){
            LinearLayout c=card(body);c.addView(text("Theme: Cinema • Black and red",15));Switch s=new Switch(this);s.setText("Compact channel rows");s.setTextColor(FG);s.setChecked(compact);add(c,s);s.setOnCheckedChangeListener((b,checked)->{compact=checked;getPreferences(MODE_PRIVATE).edit().putBoolean("compact",checked).apply();adapter.notifyDataSetChanged();});action(c,"Settings",()->showPage("Settings"));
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
        org.json.JSONObject saved=readCatalogue(active,"vod");Map<String,String> prior=saved==null?Collections.emptyMap():readMap(saved.optJSONObject("categories"));if(!prior.isEmpty()&&!active.catalogueRefreshRequested(saved.optLong("savedAt")))return prior;
        try{Map<String,String> fresh=active.movieCategories();if(!fresh.isEmpty()){saveVodCatalogue(active,fresh);return fresh;}if(!prior.isEmpty())return prior;return fresh;}catch(Exception e){if(!prior.isEmpty())return prior;if(organizedClient==active&&!organizedVod.isEmpty())return new LinkedHashMap<>(organizedVod);throw e;}
    }
    private void smartOrganize(){classifiedAt=0;
        if(requestBusy||catalogueCancel!=null){status.setText("Finish the current portal request first.");return;}
        final PortalClient active=client;
        if(active==null){status.setText("Connect your saved portal first, then use Smart Organize.");return;}
        final String originalScreen=screen;final Map<String,String> oldGenres=new LinkedHashMap<>(active.genres);
        startupPending=false;busy(true);status.setText("Smart Organize: refreshing provider catalogue…");
        worker.execute(()->{try{
            Map<String,String> genres=oldGenres;boolean freshGenres=true;
            try{genres=active.refreshGenreSnapshot();}catch(Exception e){freshGenres=false;}
            List<PortalClient.Channel> fresh=active.catalogueChannels();
            active.refreshCataloguePages();Map<String,String> vod=active.movieCategories();
            if(fresh.isEmpty()&&!channels.isEmpty())throw new java.io.IOException("Provider returned an empty live list; current catalogue kept.");
            Map<PortalClient.Channel,Integer> index=new IdentityHashMap<>();
            int tamil=0;for(PortalClient.Channel item:fresh){if(Thread.currentThread().isInterrupted())return;int mask=TamilPackages.mask(item,genres.getOrDefault(item.genre,""));if(mask!=0){index.put(item,mask);if(TamilPackages.has(mask,"tamil"))tamil++;}}
            int movies=0,shows=0;for(Map.Entry<String,String> entry:vod.entrySet()){if("*".equals(entry.getKey()))continue;if(showCategory(entry.getValue()))shows++;else if(movieGroupMatches(entry.getValue(),"tamil"))movies++;}
            saveLiveCatalogue(active,fresh,index,genres);saveVodCatalogue(active,vod);final int tc=tamil,mc=movies,sc=shows;final boolean genreOK=freshGenres;final Map<String,String> snapshot=genres;
            runOnUiThread(()->{
                if(isDestroyed()||client!=active)return;
                try{
                    if(player!=null)player.stop();tvRequest++;movieRequest++;showRequest++;movieBrowse=null;selected=null;
                    active.genres.clear();active.genres.putAll(snapshot);channels.clear();channels.addAll(fresh);packageIndex=index;
                    organizedClient=active;organizedVod=new LinkedHashMap<>(vod);organizedAt=System.currentTimeMillis();
                    rebuildCategories();filter();busy(false);
                    if("Movies".equals(screen))showPage("Movies");else if("Shows".equals(screen))showPage("Shows");else if("TV".equals(screen))showPage("TV");
                    status.setText("Organized: "+tc+" Tamil channels • "+mc+" movie categories • "+sc+" show categories"+(genreOK?"":" • Used previous TV genres"));
                    if(foreground&&originalScreen.equals(screen))new android.app.AlertDialog.Builder(this).setTitle("Smart Organize complete").setMessage(tc+" Tamil channels organized into network and theme packages.\n"+mc+" Tamil movie categories.\n"+sc+" Tamil show and series categories.\n\nFavourites and saved MAC retained. Provider content unchanged."+(genreOK?"":"\nTV genre refresh failed; previous labels retained.")).setPositiveButton("OK",null).show();
                }catch(RuntimeException e){busy(false);status.setText("Smart Organize: dashboard update failed. Reload saved portal.");}
            });
        }catch(Exception e){runOnUiThread(()->{if(!isDestroyed()&&client==active){busy(false);status.setText("Smart Organize could not refresh; previous catalogue kept. Check your connection.");}});}});
    }
    private void showLab(){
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
    private boolean seriesCategory(String label){
        String l=label.toLowerCase(Locale.ROOT);
        if(l.contains("நிகழ்ச்சி")||l.contains("தொடர்"))return true;
        boolean explicit=l.matches(".*\\b(?:shows?|serials?)\\b.*")||l.contains("web series")||l.contains("tv series");
        if(explicit)return true;
        if(l.matches(".*\\b(?:movies?|films?|cinema)\\b.*"))return false;
        return l.matches(".*\\bseries\\b.*");
    }
    private boolean showCategory(String label){return isTamil(label)&&seriesCategory(label);}
    private String requestedShowCategory=null;
    private volatile int cinemaHomeRequest;
    private final String[] homeKinds={"singing","dance","comedy","movies","reality","cooking","serial","talk","game","kids","devotional"};
    private static final int PEARL=0xfff3f5f8,INK=0xff172d4c,BLUE=0xff2879cf;
    private void applyStyleChrome(){
        clearTvBackdrop();
        boolean light=modernStyle&&("Home".equals(screen)||"TV".equals(screen)||"Movies".equals(screen)||"Shows".equals(screen)||"Favorite".equals(screen));
        root.setBackgroundColor(light?PEARL:BG);toolbar.setBackgroundColor(light?PEARL:BG);if(approvedBrand!=null){boolean showBrand=light&&"Home".equals(screen);approvedBrand.setVisibility(showBrand?View.VISIBLE:View.GONE);pageTitle.setVisibility(showBrand?View.GONE:View.VISIBLE);}pageTitle.setTextColor(light?INK:FG);status.setTextColor(light?0xff53647a:MUTED);
        if(styleSwitch!=null)styleSwitch.setText(modernStyle?"Modern":"Classic");
    }
    private TextView pearlText(String label,int size,int color){TextView t=new TextView(this);t.setText(label);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.CENTER);t.setMaxLines(2);return t;}
    private StateListDrawable pearlCard(int color,int border){
        StateListDrawable d=new StateListDrawable();d.addState(new int[]{android.R.attr.state_focused},tvGradient(color,color,BLUE,12,true));d.addState(new int[]{android.R.attr.state_pressed},tvGradient(color,color,BLUE,12,true));d.addState(new int[]{},tvGradient(color,color,border,12,false));return d;
    }
    private android.graphics.Bitmap approvedArtwork(String id){
        if(id==null||id.isEmpty())return null;return boundedLocalArtwork(id,id.startsWith("home_")?960:720,id.startsWith("home_")?540:480);
    }
    private String artworkId(String title,boolean hero){
        String n=title.toLowerCase(Locale.ROOT);
        if(hero){if(n.equals("live tv"))return "home_live";if(n.equals("movies"))return "home_movies";if(n.equals("shows"))return "home_shows";if(n.equals("serials"))return "home_serials";}
        switch(n){case "popular tv networks":return "live_networks";case "entertainment categories":return "live_entertainment";
        case "music":return "ent_music";case "comedy":return "ent_comedy";case "entertainment":return "ent_entertainment";case "sports":return "ent_sports";case "news":return "ent_news";case "cinema 24/7":return "ent_cinema";case "devotional":return "ent_devotional";case "kids":return "ent_kids";case "documentaries":return "ent_documentary";case "canadian tamil":return "ent_canada";case "live reality":return "ent_realitylive";case "all channels":return "ent_tamil";case "sun tv":return "network_sun";case "vijay tv":return "network_vijay";case "zee tamil":return "network_zee";case "colors tamil":return "network_colors";case "jaya tv":return "network_jaya";case "raj tv":return "network_raj";case "kalaignar tv":return "network_kalaignar";case "ibc tamil":return "network_ibc";}
        if(n.contains("4k"))return "movie_4k";if(n.contains("latest"))return "movie_latest";if(n.contains("cam"))return "movie_cam";if(n.contains("collection"))return "movie_collection";if(n.contains("dub"))return "movie_dub";if(n.contains("netflix"))return "movie_netflix";if(n.contains("prime"))return "movie_prime";if(n.contains("hotstar"))return "movie_hotstar";if(n.contains("aha"))return "movie_aha";return null;
    }
    private ImageView artworkView(android.graphics.Bitmap image){ImageView v=new ImageView(this);v.setImageBitmap(image);v.setScaleType(ImageView.ScaleType.FIT_CENTER);return v;}
    private LinearLayout approvedTile(String title,String tamil,String mark,int color,boolean hero,Runnable click){
        LinearLayout v=column();v.setGravity(Gravity.CENTER);v.setPadding(dp(8),dp(7),dp(8),dp(7));v.setBackground(pearlCard(color,0xffd9e0e9));v.setFocusable(true);v.setClickable(true);v.setContentDescription(title+" / "+tamil);v.setId(View.generateViewId());v.setOnClickListener(x->click.run());
        v.setOnFocusChangeListener((x,on)->x.setElevation(dp(on?4:0)));
        int fg=hero?0xffffffff:INK;android.graphics.Bitmap bmp=approvedArtwork(artworkId(title,hero));
        if(bmp!=null&&hero){LinearLayout content=new LinearLayout(this);content.setGravity(Gravity.CENTER_VERTICAL);v.addView(content,new LinearLayout.LayoutParams(-1,0,1));ImageView img=artworkView(bmp);content.addView(img,new LinearLayout.LayoutParams(0,-1,53));LinearLayout labels=column();labels.setGravity(Gravity.CENTER);content.addView(labels,new LinearLayout.LayoutParams(0,-1,47));TextView en=pearlText(title,television?28:18,fg);en.setTypeface(Typeface.create("serif",Typeface.BOLD_ITALIC));labels.addView(en,new LinearLayout.LayoutParams(-1,-2));TextView ta=pearlText(tamil,television?23:15,0xfff7e8bd);ta.setTypeface(null,Typeface.BOLD);labels.addView(ta,new LinearLayout.LayoutParams(-1,-2));return v;}
        if(bmp!=null){v.addView(artworkView(bmp),new LinearLayout.LayoutParams(-1,0,1));}else {TextView art=pearlText(mark,hero?34:22,fg);art.setTypeface(null,Typeface.BOLD);v.addView(art,new LinearLayout.LayoutParams(-1,0,1));}
        TextView t=pearlText(title,hero?23:16,fg);t.setTypeface(null,Typeface.BOLD);if(android.os.Build.VERSION.SDK_INT>=26)t.setAutoSizeTextTypeUniformWithConfiguration(10,hero?23:16,1,android.util.TypedValue.COMPLEX_UNIT_SP);v.addView(t,new LinearLayout.LayoutParams(-1,dp(hero?36:27)));
        TextView ta=pearlText(tamil,hero?17:13,hero?0xfff2e4ce:0xff52647c);if(android.os.Build.VERSION.SDK_INT>=26)ta.setAutoSizeTextTypeUniformWithConfiguration(9,hero?17:13,1,android.util.TypedValue.COMPLEX_UNIT_SP);v.addView(ta,new LinearLayout.LayoutParams(-1,dp(hero?29:25)));return v;
    }
    private void approvedCell(LinearLayout row,View tile,int height){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,height,1);lp.setMargins(dp(5),dp(5),dp(5),dp(5));row.addView(tile,lp);}
    private void renderApprovedHome(){
        ++cinemaHomeRequest;pageHome.removeAllViews();status.setText("");applyStyleChrome();
        if(!modernStyle){
            LinearLayout split=new LinearLayout(this);pageHome.addView(split,new LinearLayout.LayoutParams(-1,0,1));LinearLayout menu=column();menu.setBackgroundColor(0xff1b2531);split.addView(menu,new LinearLayout.LayoutParams(dp(television?190:115),-1));
            action(menu,"Live TV",()->showPage("TV"));action(menu,"Movies",()->showPage("Movies"));action(menu,"Shows",()->showPage("Shows"));action(menu,"Serials",()->showPage("Serials"));action(menu,"Favourites",()->showPage("Favorite"));action(menu,"Refresh",()->reloadSavedPortal());action(menu,"Settings",()->showPage("Settings"));
            LinearLayout content=column();split.addView(content,new LinearLayout.LayoutParams(0,-1,1));add(content,heading("Continue Watching TV",20));String last=getPreferences(MODE_PRIVATE).getString("last_tamil_"+favouriteScope,"");for(PortalClient.Channel c:channels)if(key(c).equals(last)){action(content,c.name,()->{showPage("TV");resolve(c,television);});break;}add(content,heading("Video",20));action(content,"Movies",()->showPage("Movies"));action(content,"Shows",()->showPage("Shows"));action(content,"Serials",()->showPage("Serials"));focusFirstContent(menu);return;
        }
        String[] en={"Live TV","Movies","Shows","Serials"},ta={"நேரலை","திரைப்படங்கள்","நிகழ்ச்சிகள்","நாடகம்"},marks={"▣","▶","♪","▤"},targets={"TV","Movies","Shows","Serials"};int[] colors={0xff245b8d,0xff344765,0xff654281,0xff25664f};
        for(int i=0;i<2;i++){LinearLayout row=new LinearLayout(this);pageHome.addView(row,new LinearLayout.LayoutParams(-1,0,1));for(int j=0;j<2;j++){final int k=i*2+j;approvedCell(row,approvedTile(en[k],ta[k],marks[k],colors[k],true,()->showPage(targets[k])),-1);}}
        android.graphics.Bitmap footerBmp=approvedArtwork("footer");if(footerBmp!=null)pageHome.addView(artworkView(footerBmp),new LinearLayout.LayoutParams(-1,dp(36)));else {TextView footer=pearlText("வாழ்க தமிழ்",15,INK);pageHome.addView(footer,new LinearLayout.LayoutParams(-1,dp(28)));}focusFirstContent(pageHome);
    }
    private void renderApprovedTvLanding(int level){
        tvLandingLevel=level;landingBody.removeAllViews();packageCounts.clear();firstTvTile=null;
        if(!modernStyle){return;}
        TextView title=pearlText(level==0?"Live TV / நேரலை":level==1?"Popular TV Networks / பிரபல தொலைக்காட்சிகள்":"Entertainment Categories / பொழுதுபோக்கு பிரிவுகள்",21,INK);add(landingBody,title);
        if(level==0){
            LinearLayout row=new LinearLayout(this);landingBody.addView(row);int h=television?190:160;
            View first=approvedTile("Popular TV Networks","பிரபல தொலைக்காட்சிகள்","▣",0xffe3edf9,false,()->renderApprovedTvLanding(1));approvedCell(row,first,dp(h));approvedCell(row,approvedTile("Entertainment Categories","பொழுதுபோக்கு பிரிவுகள்","♪  ◇",0xffe7edf5,false,()->renderApprovedTvLanding(2)),dp(h));firstTvTile=first;
            Button fav=button("♥ Favourites / பிடித்த சேனல்கள்");add(landingBody,fav);fav.setOnClickListener(v->showPage("Favorite"));focusContent(first);return;
        }
        Button back=button("‹ Live TV / நேரலை");add(landingBody,back);back.setOnClickListener(v->renderApprovedTvLanding(0));
        String[] ids=level==1?new String[]{"sun","vijay","zee","colors","jaya","raj","kalaignar","ibc"}:new String[]{"music","comedy","entertainment","sports","news","cinema","devotional","kids","documentary","canada","realitylive","tamil"};
        String[] names=level==1?new String[]{"Sun TV","Vijay TV","Zee Tamil","Colors Tamil","Jaya TV","Raj TV","Kalaignar TV","IBC Tamil"}:new String[]{"Music","Comedy","Entertainment","Sports","News","Cinema 24/7","Devotional","Kids","Documentaries","Canadian Tamil","Live Reality","All Channels"};
        String[] tamil=level==1?new String[]{"சன்","விஜய்","சீ தமிழ்","கலர்ஸ் தமிழ்","ஜெயா","ராஜ்","கலைஞர்","IBC தமிழ்"}:new String[]{"இசை","நகைச்சுவை","பொழுதுபோக்கு","விளையாட்டு","செய்திகள்","திரைப்படங்கள்","ஆன்மீகம்","சிறுவர்","ஆவணப்படங்கள்","கனடிய தமிழ்","நேரலை நிகழ்ச்சிகள்","அனைத்து சேனல்கள்"};
        String[] icons=level==1?new String[]{"SUN","VIJAY","ZEE","COLORS","JAYA","RAJ","KALAIGNAR","IBC"}:new String[]{"♫","☺","▣","⚽","▤","▶","✦","☆","◎","CA","●","▦"};
        int cols=television?4:2;LinearLayout row=null;int[] colors={0xffe4edf9,0xfff9e9d8,0xffeee5f5,0xffe1f1e9};
        int shown=0;for(int i=0;i<ids.length;i++){final String id=ids[i];if(client!=null&&!"tamil".equals(id)){boolean found=false;for(PortalClient.Channel c:channels)if(!hiddenGenres.contains(c.genre)&&packageMatch(c,id)){found=true;break;}if(!found)continue;}if(shown%cols==0){row=new LinearLayout(this);landingBody.addView(row);}View tile=approvedTile(names[i],tamil[i],icons[i],colors[i%4],false,()->openTvBrowse("@pkg:"+id));approvedCell(row,tile,dp(television?108:115));if(shown==0)firstTvTile=tile;shown++;}
        if(row!=null)for(int i=shown%cols;i>0&&i<cols;i++)row.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));focusContent(firstTvTile==null?back:firstTvTile);
    }
    private void renderCinemaHome(){
        final int request=++cinemaHomeRequest;final PortalClient active=client;
        status.setText("");pageHome.removeAllViews();LinearLayout body=column();scroller(pageHome,body);
        if(active==null){Button connect=button("Connect your authorized provider");add(body,connect);connect.setOnClickListener(v->showPage("Portals"));focusContent(connect);return;}
        LinearLayout liveRow=homeShelf(body,"Live TV",()->showPage("TV"));
        List<PortalClient.Channel> top=new ArrayList<>();Set<String> used=new HashSet<>();
        String[] preferred={"suntv","vijaytv","zeetamil","ktv","kalaignar"};
        for(String name:preferred){
            PortalClient.Channel best=null;int bestScore=Integer.MAX_VALUE;
            for(PortalClient.Channel c:channels){
                if(hiddenGenres.contains(c.genre)||!packageIndex.containsKey(c)||used.contains(key(c)))continue;
                String n=compactShowName(c.name);if(!n.contains(name))continue;
                if(name.equals("ktv")&&(n.contains("ethra")||n.contains("kwktv")))continue;
                int score=n.length()+(n.contains("backup")?100:0)+(n.contains("hd")?-2:0);
                if(score<bestScore){best=c;bestScore=score;}
            }
            if(best!=null){top.add(best);used.add(key(best));}
        }
        for(PortalClient.Channel c:channels){if(top.size()>=5)break;if(!hiddenGenres.contains(c.genre)&&packageIndex.containsKey(c)&&used.add(key(c)))top.add(c);}
        for(PortalClient.Channel c:top)homeChannel(liveRow,c,()->{showPage("TV");openTvBrowse("");resolve(c,television);});
        finishHomeShelf(liveRow);focusFirstContent(liveRow);
        Map<String,LinearLayout> slots=new LinkedHashMap<>();for(String kind:homeKinds){LinearLayout slot=column();slot.setVisibility(View.GONE);body.addView(slot);slots.put(kind,slot);}
        LinearLayout fav=column();body.addView(fav);List<PortalClient.Channel> favorites=new ArrayList<>();for(PortalClient.Channel c:channels)if(favourites.contains(key(c))&&!hiddenGenres.contains(c.genre))favorites.add(c);
        if(!favorites.isEmpty()){LinearLayout row=homeShelf(fav,"Favourites",()->showPage("Favorite"));for(int i=0;i<Math.min(5,favorites.size());i++){PortalClient.Channel c=favorites.get(i);homeChannel(row,c,()->{showPage("TV");openTvBrowse("");resolve(c,television);});}finishHomeShelf(row);}
        worker.execute(()->{try{
            Map<String,String> cats=browseVodCategories(active);String main="",latest="";
            for(Map.Entry<String,String> e:cats.entrySet()){if(main.isEmpty()&&isMainShowCategory(e.getValue()))main=e.getKey();if(movieGroupMatches(e.getValue(),"tamil")&&e.getValue().toLowerCase(Locale.ROOT).contains("latest"))latest=e.getKey();}
            if(latest.isEmpty())for(Map.Entry<String,String> e:cats.entrySet())if(movieGroupMatches(e.getValue(),"tamil")&&!showCategory(e.getValue())){latest=e.getKey();break;}
            final String category=main,movieCategory=latest;
            if(!category.isEmpty()){
                List<PortalClient.ShowItem> items=new ArrayList<>();Set<String> seen=new HashSet<>(),pages=new HashSet<>();
                for(String q:new String[]{"Super Singer","Sa Re Ga Ma Pa"}){if(cinemaHomeRequest!=request||!"Home".equals(screen))return;try{PortalClient.ShowPage p=active.shows(category,"0","0",q,1);for(PortalClient.ShowItem item:p.rows)if(tamilShowItem(item)&&seen.add(showGridKey(item)))items.add(item);}catch(Exception ignored){}}
                for(int p=1;p<=15;p++){if(cinemaHomeRequest!=request||!"Home".equals(screen))return;try{PortalClient.ShowPage data=active.shows(category,"0","0","",p);if(data.rawCount==0||!pages.add(data.key))break;for(PortalClient.ShowItem item:data.rows)if(tamilShowItem(item)&&seen.add(showGridKey(item)))items.add(item);if(data.lastPage>0&&p>=data.lastPage)break;}catch(Exception ignored){break;}}
                runOnUiThread(()->{if(!validCinemaHome(active,request))return;List<PortalClient.ShowItem> source=classifiedClient==active&&category.equals(classifiedCategory)&&classifiedComplete?classifiedShows:items;
                    for(String kind:homeKinds){if("movies".equals(kind))continue;List<PortalClient.ShowItem> group=new ArrayList<>();for(PortalClient.ShowItem item:source)if(kind.equals(classifyShow(item)))group.add(item);
                        if(group.isEmpty())continue;group.sort(Comparator.comparingInt((PortalClient.ShowItem item)->"singing".equals(kind)?showPriority(item.name):0).thenComparing((x,y)->Long.compare(y.added,x.added)));
                        LinearLayout slot=slots.get(kind);slot.setVisibility(View.VISIBLE);LinearLayout row=homeShelf(slot,showKindLabel(kind),()->{requestedShowCategory=null;requestedShowItem=null;requestedShowKind=kind;showPage("Shows");});
                        for(int i=0;i<Math.min(5,group.size());i++){PortalClient.ShowItem item=group.get(i);homePoster(row,active,item.metadata,item.name,()->openHomeShow(category,item));}finishHomeShelf(row);
                    }
                });
            }
            if(!movieCategory.isEmpty()&&cinemaHomeRequest==request&&"Home".equals(screen)){
                PortalClient.MoviePage page=active.movies(movieCategory,"",1,true);List<PortalClient.Movie> movies=new ArrayList<>(page.rows);
                runOnUiThread(()->{if(!validCinemaHome(active,request))return;LinearLayout slot=slots.get("movies");List<PortalClient.Movie> list=new ArrayList<>();for(PortalClient.Movie m:movies)if(showPriority(m.name)>=2)list.add(m);if(list.isEmpty())return;list.sort((a,b)->Long.compare(b.added,a.added));slot.setVisibility(View.VISIBLE);LinearLayout row=homeShelf(slot,"Tamil Movies / திரைப்படங்கள்",()->{requestedMovieGroup="tamil";showPage("Movies");});for(int i=0;i<Math.min(5,list.size());i++){PortalClient.Movie m=list.get(i);homePoster(row,active,m,m.name,()->{requestedMovieCategory=movieCategory;requestedMovieItem=m;showPage("Movies");});}finishHomeShelf(row);});
            }
        }catch(Exception ignored){}});
    }
    private boolean validCinemaHome(PortalClient active,int request){return !isDestroyed()&&client==active&&"Home".equals(screen)&&cinemaHomeRequest==request;}
    private void openHomeShow(String category,PortalClient.ShowItem item){requestedShowCategory=category;requestedShowKind=null;requestedShowItem=item;showPage("Shows");}
    private LinearLayout homeShelf(LinearLayout parent,String title,Runnable explore){
        add(parent,heading(title,television?19:17));
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setClipChildren(false);row.setClipToPadding(false);parent.addView(row,new LinearLayout.LayoutParams(-1,-2));
        Button arrow=button("›");arrow.setTextSize(30);arrow.setContentDescription("Explore "+title);arrow.setBackground(cinemaDashboardShape(0xff262626,0xff111111));arrow.setOnClickListener(v->explore.run());row.addView(arrow,new LinearLayout.LayoutParams(dp(television?44:34),dp(56)));return row;
    }
    private void addHomeTile(LinearLayout row,View tile){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(4),dp(3),dp(4),dp(7));row.addView(tile,row.getChildCount()-1,lp);tile.setId(View.generateViewId());
    }
    private void finishHomeShelf(LinearLayout row){
        while(row.getChildCount()<6){View space=new View(this);addHomeTile(row,space);}
        List<View> focusable=new ArrayList<>();for(int i=0;i<row.getChildCount();i++){View v=row.getChildAt(i);if(v.isFocusable()){if(v.getId()==View.NO_ID)v.setId(View.generateViewId());focusable.add(v);}}
        for(int i=0;i<focusable.size();i++){View v=focusable.get(i);v.setNextFocusLeftId(focusable.get(Math.max(0,i-1)).getId());v.setNextFocusRightId(focusable.get(Math.min(focusable.size()-1,i+1)).getId());}
    }
    private void homeChannel(LinearLayout row,PortalClient.Channel channel,Runnable click){
        Button tile=button(channel.name);tile.setTextSize(television?17:11);tile.setMaxLines(2);tile.setEllipsize(android.text.TextUtils.TruncateAt.END);tile.setMinHeight(dp(television?82:64));tile.setBackground(cinemaDashboardShape(0xff332124,0xff151518));tvFocus(tile);tile.setContentDescription(channel.name);tile.setOnClickListener(v->click.run());addHomeTile(row,tile);
    }
    private void homePoster(LinearLayout row,PortalClient active,PortalClient.Movie movie,String name,Runnable click){
        LinearLayout tile=column();tile.setPadding(dp(4),dp(4),dp(4),dp(3));tile.setBackground(cinemaDashboardShape(0xff262626,0xff111111));tvFocus(tile);
        ImageView image=new ImageView(this){
            @Override protected void onMeasure(int widthSpec,int heightSpec){
                int width=View.MeasureSpec.getSize(widthSpec);
                if(width<=0){super.onMeasure(widthSpec,heightSpec);return;}
                // Portrait poster frame follows its actual card width at every TV resolution.
                setMeasuredDimension(width,Math.round(width*1.5f));
            }
        };
        image.setScaleType(ImageView.ScaleType.FIT_CENTER);
        image.setBackgroundColor(0xff151518);image.setClipToOutline(true);image.setBackground(shape(0xff151518,0,5));
        tile.addView(image,new LinearLayout.LayoutParams(-1,-2));loadArtwork(active,movie,image);
        TextView caption=text(name,television?13:10);caption.setMaxLines(2);caption.setGravity(Gravity.CENTER_VERTICAL);caption.setEllipsize(android.text.TextUtils.TruncateAt.END);caption.setPadding(dp(2),0,dp(2),0);tile.addView(caption,new LinearLayout.LayoutParams(-1,dp(television?38:32)));
        tile.setContentDescription(name);tile.setOnClickListener(v->click.run());addHomeTile(row,tile);
    }

    private void renderShows(LinearLayout body){
        status.setText("");tvCatalogueChrome(false);showBack=null;body.removeAllViews();pageTitle.setText("Shows");
        final String initialCategory=requestedShowCategory;requestedShowCategory=null;final PortalClient.ShowItem requestedItem=requestedShowItem;requestedShowItem=null;
        final PortalClient active=client;final int request=++showRequest;
        if(active==null){add(body,text("Connect your authorized portal first.",15));action(body,"Reload saved portal",()->reloadSavedPortal());return;}
        if(requestBusy){add(body,text("Another request is running.",15));action(body,"Retry",()->renderShows(body));return;}
        TextView message=text("Loading Tamil show categories…",15);add(body,message);
        worker.execute(()->{try{Map<String,String> cats=browseVodCategories(active);runOnUiThread(()->{
            if(!activeShow(active,request))return;
            LinkedHashMap<String,String> shows=new LinkedHashMap<>();for(Map.Entry<String,String> entry:cats.entrySet())if(showCategory(entry.getValue()))shows.put(entry.getKey(),entry.getValue());
            if(shows.isEmpty()){message.setText("No Tamil TV show or series category returned by provider.");action(body,"Refresh",()->renderShows(body));return;}
            if(requestedItem!=null&&initialCategory!=null&&shows.containsKey(initialCategory)){selectShow(body,active,shows,initialCategory,"0","0",requestedItem,()->showHome(body,active,shows),0);return;}
            if(initialCategory!=null&&shows.containsKey(initialCategory)&&requestedShowKind==null){showList(body,active,shows,initialCategory,"0","0","",shows.get(initialCategory),()->showHome(body,active,shows),0);}else showHome(body,active,shows);
        });}catch(Exception e){runOnUiThread(()->{if(activeShow(active,request)){message.setText(movieError(e));action(body,"Retry",()->renderShows(body));}});}});
    }
    private PortalClient classifiedClient;
    private String classifiedCategory="";
    private List<PortalClient.ShowItem> classifiedShows=Collections.emptyList();
    private long classifiedAt;
    private boolean classifiedComplete;
    private static boolean isMainShowCategory(String label){String n=label.toLowerCase(Locale.ROOT);return (n.contains("tamil")||n.contains("தமிழ்"))&&(n.contains("tv show")||n.contains("television show"))&&!n.contains("web");}
    private static String compactShowName(String name){return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\u0B80-\\u0BFF]","");}
    private static int showPriority(String name){String n=compactShowName(name);if(n.contains("supersinger")||n.contains("சூப்பர்சிங்கர்"))return n.contains("junior")||n.contains("ஜூனியர்")?1:0;if(n.contains("juniorsinger"))return 1;return 2;}
    private String classifyShow(PortalClient.ShowItem item){
        String n=compactShowName(item.name),genre=item.metadata.genre.toLowerCase(Locale.ROOT);
        if(verifiedSerialNetwork(item)>=0)return "serial";
        if(showPriority(item.name)<2||n.contains("saregamapa")||n.contains("singing")||n.contains("voiceoftamil")||n.contains("startsinger"))return "singing";
        if(n.contains("dancejodidance")||n.contains("jodiareuready")||n.contains("jodiareyouready")||n.contains("dancingsuperstar")||n.contains("jodino1")||n.contains("jodinumberone")||n.contains("bbjodi")||n.contains("dancevsdance")||n.contains("danceplus")||n.contains("dancechampion")||genre.contains("dance"))return "dance";
        if(n.contains("cookuwithcomali")||n.contains("cookwithcomali")||n.contains("masterchef")||genre.contains("cooking")||genre.contains("culinary"))return "cooking";
        if(n.contains("kalakkapovathu")||n.contains("comedy")||genre.contains("comedy"))return "comedy";
        if(n.contains("startmusic")||genre.contains("game show")||n.contains("game show")||n.contains("gamesshow"))return "game";
        if(genre.contains("kids")||genre.contains("children")||genre.contains("animation"))return "kids";
        if(genre.contains("devotional")||genre.contains("religious")||n.contains("bhakti"))return "devotional";
        if(n.contains("biggboss")||genre.contains("reality")||genre.contains("competition"))return "reality";
        if(n.contains("neeyanaana")||genre.contains("talk show")||genre.contains("interview"))return "talk";
        if(genre.contains("drama")||genre.contains("soap")||genre.contains("serial")||n.contains("serial")||n.contains("karthigaideepam")||n.contains("samanthi")||n.contains("madampolice")||n.contains("thirumangalyam")||n.contains("paarijatham")||n.contains("ayali"))return "serial";
        return "other";
    }
    // Broadcaster title index checked against Sun Network and current TV listings, 2026-12-15.
    private static final String[][] SERIAL_NETWORK_TITLES={
        {"Thulasi","Bhairavi","Kurinji","Kurinji Highlights","Abirami","Siragugal","Iru Malargal","Poongodi","Ethir Neechal Thodargirathu","Ethirneechal Thodargiradhu","Annam","Moondru Mudichu","Marumagal","Malli Tamil","Malli","Lakshmi","Singappenne","Singapenne","Kayal","Pudhu Vasantham","Vinodhini"},
        {"Kadhal Kadhal Kadhal","Kanmani Anbudan","Thendrale Mella Pesu","Suttum Vizhi Sudare","Azhagae Azhagu","Thaai Maaman","Chinna Marumagal","Onna Irukka Kaththukanum","Onna Irukka Kaththukkanum","Ayyanar Thunai","Siragadikka Aasai","Pandian Stores 2","Pandian Stores S2","Pandian Stores","Pandian Stores Thanthai Sol Mikka Mandhiram Illai","Chinna Marumagal Panirendaam Vaguppu"},
        {"Karthigai Deepam","Karthigai Deepam Part 1","Karthigai Deepam Part 2","Samanthi","Thirumangalyam","Paarijatham","Parijatham","Chinnan Siru Kiliye","Chinnanchiru Kiliye","Ayali","Vaagai Sooda Vaa","Sandhya Raagam","Vasudha","Varisu","Enna Solla Pogirai","Annamalai Kudumbam","Salangai Oli","Idhayam"},
        {},{}
    };
    private static final Map<String,Integer> SERIAL_NETWORK_INDEX=buildSerialNetworkIndex();
    private static Map<String,Integer> buildSerialNetworkIndex(){Map<String,Integer> map=new HashMap<>();for(int i=0;i<SERIAL_NETWORK_TITLES.length;i++)for(String title:SERIAL_NETWORK_TITLES[i])map.put(compactShowName(title),i);return Collections.unmodifiableMap(map);}
    private int verifiedSerialNetwork(PortalClient.ShowItem item){
        String name=compactShowName(item.name.replaceAll("(?i)\\s*\\(Tamil\\)\\s*$","").trim());
        return SERIAL_NETWORK_INDEX.getOrDefault(name,-1);
    }
    private int serialNetwork(PortalClient.ShowItem item){
        int mapped=verifiedSerialNetwork(item);if(mapped>=0)return mapped;
        String n=(item.name+" "+item.metadata.description).toLowerCase(Locale.ROOT);int result=-1,count=0;
        String[][] hints={{"sun tv","sun network"},{"star vijay","vijay tv"},{"zee tamil","சீ தமிழ்"},{"colors tamil","colours tamil"},{"jaya tv"}};
        for(int i=0;i<hints.length;i++){boolean found=false;for(String hint:hints[i])if(n.contains(hint)){found=true;break;}if(found){result=i;count++;}}
        return count==1?result:5;
    }
    private String showKindLabel(String kind){switch(kind){case "singing":return "Singing Program / இசை நிகழ்ச்சி";case "dance":return "Dance Program / நடன நிகழ்ச்சி";case "comedy":return "Comedy Shows / நகைச்சுவை";case "reality":return "Reality Shows";case "cooking":return "Cooking Shows / சமையல் நிகழ்ச்சி";case "serial":return "Serials / நாடகம்";case "talk":return "Talk Shows / கலந்துரையாடல்";case "game":return "Game Shows / விளையாட்டு நிகழ்ச்சி";case "kids":return "Kids Entertainment";case "devotional":return "Devotional / ஆன்மீகம்";default:return "Other / Unclassified";}}
    private void showHome(LinearLayout body,PortalClient active,Map<String,String> cats){
        if(client!=active||!"Shows".equals(screen))return;
        tvCatalogueChrome(false);parkMenuFocus();int request=++showRequest;showBack=null;body.removeAllViews();pageTitle.setText(serialSection?"Serials / நாடகம்":"Shows / நிகழ்ச்சிகள்");status.setText("");
        String main="";for(Map.Entry<String,String> e:cats.entrySet())if(isMainShowCategory(e.getValue())){main=e.getKey();break;}final String category=main;
        final String wanted=requestedShowKind;requestedShowKind=null;
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);add(body,header);
        TextView title=heading(serialSection?"TV Networks / தொலைக்காட்சி வாரியாக":"Shows / நிகழ்ச்சிகள்",20);if(modernStyle)title.setTextColor(INK);title.setSingleLine(true);header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        Button find=button("Search");header.addView(find,new LinearLayout.LayoutParams(-2,dp(44)));
        find.setOnClickListener(v->{EditText field=input("Show title");new android.app.AlertDialog.Builder(this).setTitle("Search Tamil shows").setView(field).setPositiveButton("Search",(d,w)->{String q=field.getText().toString().trim();if(!q.isEmpty())findShow(body,active,cats,q);}).setNegativeButton("Cancel",null).show();});
        Button refresh=button("↻");header.addView(refresh,new LinearLayout.LayoutParams(dp(48),dp(44)));refresh.setContentDescription("Refresh show catalogue");refresh.setOnClickListener(v->{classifiedAt=0;active.refreshCataloguePages();renderShows(body);});
        LinearLayout curated=column();body.addView(curated);TextView scan=text(category.isEmpty()?"Provider TV show category not found.":"Organizing Tamil TV shows…",12);scan.setTextColor(MUTED);add(curated,scan);
        if(!modernStyle){add(body,heading("Provider categories / அனைத்துப் பிரிவுகள்",17));}LinearLayout row=null;int count=0,cols=television?3:2;
        for(Map.Entry<String,String> e:cats.entrySet()){
            if(modernStyle)break;
            if(count%cols==0){row=new LinearLayout(this);body.addView(row);}
            final String id=e.getKey(),label=e.getValue();Button tile=button(label);tile.setTextSize(15);tile.setMaxLines(2);tile.setBackground(cinemaDashboardShape(0xff242424,0xff141414));tvFocus(tile);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(64),1);lp.setMargins(dp(4),dp(4),dp(4),dp(4));row.addView(tile,lp);
            tile.setOnClickListener(v->showList(body,active,cats,id,"0","0","",label,()->showHome(body,active,cats),0));count++;
        }
        focusContent(find);
        if(category.isEmpty())return;
        java.util.function.Consumer<List<PortalClient.ShowItem>> populate=items->{
            if(!activeShow(active,request))return;curated.removeAllViews();
            if(modernStyle){
                if(!classifiedComplete){TextView warning=pearlText("Partial catalogue — refresh to retry",12,INK);add(curated,warning);}
                if(serialSection){add(curated,text("Preparing serial networks…",12));worker.execute(()->{List<List<PortalClient.ShowItem>> groups=new ArrayList<>();for(int i=0;i<6;i++)groups.add(new ArrayList<>());for(PortalClient.ShowItem item:items){if(showRequest!=request||Thread.currentThread().isInterrupted())return;if("serial".equals(classifyShow(item)))groups.get(serialNetwork(item)).add(item);}for(List<PortalClient.ShowItem> group:groups)group.sort((x,y)->Long.compare(y.added,x.added));runOnUiThread(()->{if(!activeShow(active,request))return;curated.removeAllViews();if(!classifiedComplete)add(curated,pearlText("Partial catalogue — refresh to retry",12,INK));String[] nets={"Sun TV","Vijay TV","Zee Tamil","Colors Tamil","Jaya TV","Other Tamil Networks"};String[] tamil={"சன்","விஜய்","சீ தமிழ்","கலர்ஸ் தமிழ்","ஜெயா","பிற தமிழ் சேனல்கள்"};LinearLayout row2=null;int cols2=television?3:2;for(int i=0;i<nets.length;i++){if(i%cols2==0){row2=new LinearLayout(this);curated.addView(row2);}List<PortalClient.ShowItem> group=groups.get(i);View tile=approvedTile(nets[i],tamil[i]+" · "+group.size(),nets[i],0xffe5edf7,false,()->openClassifiedShows(body,active,cats,category,"serial",group));approvedCell(row2,tile,dp(112));}focusFirstContent(curated);});});return;}
                String[] kinds={"singing","dance","comedy","reality","cooking","talk","game","kids"};String[] names={"Singing Shows","Dance Shows","Comedy Shows","Reality Shows","Cooking Shows","Talk Shows","Game Shows","Kids Shows"};String[] tamil={"இசை நிகழ்ச்சிகள்","நடன நிகழ்ச்சிகள்","நகைச்சுவை","ரியாலிட்டி","சமையல்","கலந்துரையாடல்","விளையாட்டு","சிறுவர் நிகழ்ச்சிகள்"};String[] marks={"♪","♫","☺","◉","♨","◌","★","☆"};LinearLayout row2=null;int cols2=television?4:2;int[] colors={0xffefe4f7,0xffe3edf9,0xfff8eddf,0xffe4f2e9};
                for(int i=0;i<kinds.length;i++){if(i%cols2==0){row2=new LinearLayout(this);curated.addView(row2);}final String kind=kinds[i];List<PortalClient.ShowItem> group=new ArrayList<>();for(PortalClient.ShowItem item:items)if(kind.equals(classifyShow(item)))group.add(item);group.sort(Comparator.comparingInt((PortalClient.ShowItem item)->showPriority(item.name)).thenComparing((a,b)->Long.compare(b.added,a.added)));LinearLayout tile=approvedTile(names[i],tamil[i],marks[i],colors[i%4],false,()->openClassifiedShows(body,active,cats,category,kind,group));if(!group.isEmpty()){ImageView poster=new ImageView(this);poster.setScaleType(ImageView.ScaleType.FIT_CENTER);tile.removeViewAt(0);tile.addView(poster,0,new LinearLayout.LayoutParams(-1,0,1));loadArtwork(active,group.get(0).metadata,poster);}approvedCell(row2,tile,dp(television?145:140));}focusFirstContent(curated);return;
            }
            if(!classifiedComplete)add(curated,text("Partial catalogue · use provider categories for all returned titles",12));
            for(String kind:new String[]{"singing","dance","comedy","reality","cooking","serial","talk","game","kids","devotional","other"}){
                List<PortalClient.ShowItem> group=new ArrayList<>();for(PortalClient.ShowItem item:items)if(kind.equals(classifyShow(item)))group.add(item);
                if(group.isEmpty())continue;group.sort(Comparator.comparingInt((PortalClient.ShowItem item)->showPriority(item.name)).thenComparing((x,y)->Long.compare(y.added,x.added)));
                if(kind.equals(wanted)){openClassifiedShows(body,active,cats,category,kind,group);return;}
                LinearLayout shelf=homeShelf(curated,showKindLabel(kind)+"  ·  "+group.size(),()->openClassifiedShows(body,active,cats,category,kind,group));
                for(int i=0;i<Math.min(5,group.size());i++){
                    PortalClient.ShowItem item=group.get(i);
                    homePoster(shelf,active,item.metadata,item.name,()->selectShow(body,active,cats,category,"0","0",item,()->showHome(body,active,cats),0));
                }
                finishHomeShelf(shelf);
            }
            if(items.isEmpty())add(curated,text("No matching programmes found in the available pages.",13));
            if(wanted!=null)add(curated,text("No confirmed "+showKindLabel(wanted)+" in this scan. Browse the provider categories below.",13));
        };
        if(classifiedClient==active&&category.equals(classifiedCategory)&&classifiedAt>0&&classifiedComplete){populate.accept(classifiedShows);return;}
        worker.execute(()->{
            PortalClient.OrganizedShows saved=active.readOrganizedShows(category);if(saved!=null){runOnUiThread(()->{if(!activeShow(active,request))return;classifiedClient=active;classifiedCategory=category;classifiedShows=saved.rows;classifiedComplete=saved.complete;classifiedAt=System.currentTimeMillis();populate.accept(saved.rows);});return;}
            List<PortalClient.ShowItem> rows=new ArrayList<>();Set<String> seen=new HashSet<>(),pages=new HashSet<>();boolean complete=false;int raw=0;
            try{for(int p=1;p<=1500;p++){if(showRequest!=request||!"Shows".equals(screen)||Thread.currentThread().isInterrupted())return;PortalClient.ShowPage data=active.shows(category,"0","0","",p);if(data.rawCount==0){complete=true;break;}if(!pages.add(data.key)){complete=data.total>=0&&raw>=data.total;break;}raw+=data.rawCount;for(PortalClient.ShowItem item:data.rows)if(seen.add(showGridKey(item))&&tamilShowItem(item))rows.add(item);if((data.total>0&&raw>=data.total)||(data.lastPage>0&&p>=data.lastPage)){complete=true;break;}if(p%10==0){final int done=rows.size();runOnUiThread(()->{if(activeShow(active,request))scan.setText("Organizing "+done+" titles…");});}}}catch(Exception ignored){}
            active.saveOrganizedShows(category,rows,complete);final boolean finished=complete;runOnUiThread(()->{if(!activeShow(active,request))return;classifiedClient=active;classifiedCategory=category;classifiedShows=rows;classifiedComplete=finished;classifiedAt=System.currentTimeMillis();populate.accept(rows);});
        });
    }
    private void openClassifiedShows(LinearLayout body,PortalClient active,Map<String,String> cats,String category,String kind,List<PortalClient.ShowItem> rows){
        Runnable back=()->showHome(body,active,cats);
        if(television){renderTvShowGrid(body,active,cats,category,"0","0","",showKindLabel(kind),back,0,rows);return;}
        ++showRequest;showBack=back;body.removeAllViews();action(body,"‹ Shows",back);add(body,heading(showKindLabel(kind),20));
        LinearLayout results=column();body.addView(results);for(PortalClient.ShowItem item:rows)appendShowCard(results,active,item,0,()->selectShow(body,active,cats,category,"0","0",item,()->openClassifiedShows(body,active,cats,category,kind,rows),0));
    }
    private boolean tamilShowItem(PortalClient.ShowItem item){
        String language=item.metadata.language.toLowerCase(Locale.ROOT),name=item.name.toLowerCase(Locale.ROOT);
        String foreign="(?s).*\\b(?:telugu|malayalam|kannada|hindi|bengali|marathi|punjabi|sinhala|arabic|urdu|gujarati|odia)\\b.*";
        boolean tamilLanguage=language.matches("(?s).*\\b(?:tamil|tam|ta|tamizh)\\b.*")||language.contains("தமிழ்");
        boolean tamilName=name.matches("(?s).*\\b(?:tamil|tam|tamizh)\\b.*")||name.contains("தமிழ்");
        if(!tamilLanguage&&language.matches(foreign))return false;
        if(!tamilName&&!tamilLanguage&&name.matches(foreign))return false;
        return true;
    }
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
                        if(Thread.currentThread().isInterrupted()||showRequest!=request||!"Shows".equals(screen))return;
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
        if(television){renderTvShowGrid(body,active,cats,category,movieId,seasonId,query,title,back,depth);return;}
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
                    boolean dates=!items.isEmpty();for(PortalClient.ShowItem item:items)if(item.added<=0)dates=false;if(dates)items.sort((a,b)->Long.compare(b.added,a.added));
                    for(PortalClient.ShowItem item:items){String key=item.id+"|"+item.name+"|"+item.number;if(!seen.add(key))continue;
                        if(depth==0&&(!tamilShowItem(item)||(!item.series&&!item.command.isEmpty()&&item.episodeNumbers.isEmpty())))continue;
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
    // TV catalogue: single compact command bar, recycled cards, no permanently visible keyboard field.
    private void renderTvShowGrid(LinearLayout body,PortalClient active,Map<String,String> cats,String category,String movieId,String seasonId,String query,String title,Runnable back,int depth){renderTvShowGrid(body,active,cats,category,movieId,seasonId,query,title,back,depth,null);}
    private void renderTvShowGrid(LinearLayout body,PortalClient active,Map<String,String> cats,String category,String movieId,String seasonId,String query,String title,Runnable back,int depth,List<PortalClient.ShowItem> fixedRows){
        tvCatalogueChrome(true);status.setText("");final int request=++showRequest;showBack=back;body.removeAllViews();pageTitle.setText(title);
        final String sortKey="tv_shows_newest_"+category;
        final boolean newest=getPreferences(MODE_PRIVATE).getBoolean(sortKey,true);
        LinearLayout split=new LinearLayout(this);split.setOrientation(LinearLayout.HORIZONTAL);body.addView(split,new LinearLayout.LayoutParams(-1,dp(360)));
        LinearLayout left=column();left.setPadding(dp(6),dp(4),dp(6),dp(4));left.setBackground(shape(0xff101010,0xff333333,14));split.addView(left,new LinearLayout.LayoutParams(0,-1,7));
        LinearLayout details=column();details.setPadding(dp(12),dp(10),dp(12),dp(10));details.setBackground(shape(0xff101010,0xff333333,14));LinearLayout.LayoutParams detailLp=new LinearLayout.LayoutParams(0,-1,3);detailLp.leftMargin=dp(10);split.addView(details,detailLp);
        ImageView hero=new ImageView(this);hero.setScaleType(ImageView.ScaleType.FIT_CENTER);hero.setBackground(shape(0xff151f2d,0,8));details.addView(hero,new LinearLayout.LayoutParams(-1,0,52));
        TextView selectedTitle=heading("Select a show",20);selectedTitle.setMaxLines(2);selectedTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);add(details,selectedTitle);
        TextView metadata=text("",13);metadata.setTextColor(TV_GOLD);metadata.setMaxLines(2);add(details,metadata);
        TextView synopsis=text("",14);synopsis.setEllipsize(android.text.TextUtils.TruncateAt.END);synopsis.setGravity(Gravity.TOP);details.addView(synopsis,new LinearLayout.LayoutParams(-1,0,32));
        Button open=button(depth==0?"Open show ›":depth==1?"Open season ›":"▶ Play episode");open.setEnabled(false);details.addView(open,new LinearLayout.LayoutParams(-1,dp(40)));
        LinearLayout bar=new LinearLayout(this);bar.setGravity(Gravity.CENTER_VERTICAL);left.addView(bar,new LinearLayout.LayoutParams(-1,dp(44)));
        Button backButton=button("‹ Back");bar.addView(backButton,new LinearLayout.LayoutParams(-2,dp(44)));backButton.setOnClickListener(v->back.run());
        TextView label=heading(title,18);label.setPadding(dp(12),0,dp(8),0);label.setSingleLine(true);label.setEllipsize(android.text.TextUtils.TruncateAt.END);bar.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        TextView counter=text("Loading…",12);counter.setTextColor(MUTED);counter.setPadding(dp(6),0,dp(6),0);bar.addView(counter);
        Button sort=button(newest?"Sort ↓":"Sort");sort.setContentDescription("Sort by date added or provider order");bar.addView(sort,new LinearLayout.LayoutParams(-2,dp(40)));sort.setOnClickListener(v->new android.app.AlertDialog.Builder(this).setTitle("Sort shows").setSingleChoiceItems(new String[]{"Recently added first","Provider order"},newest?0:1,(d,i)->{d.dismiss();getPreferences(MODE_PRIVATE).edit().putBoolean(sortKey,i==0).apply();renderTvShowGrid(body,active,cats,category,movieId,seasonId,query,title,back,depth,fixedRows);}).setNegativeButton("Cancel",null).show());
        Button searchButton=button("Search");if(depth==0){bar.addView(searchButton,new LinearLayout.LayoutParams(-2,dp(44)));searchButton.setOnClickListener(v->{EditText field=input("Search this category");field.setText(query);new android.app.AlertDialog.Builder(this).setTitle("Search "+title).setView(field).setPositiveButton("Search",(d,w)->renderTvShowGrid(body,active,cats,category,movieId,seasonId,field.getText().toString().trim(),title,back,depth,fixedRows)).setNeutralButton("Clear",(d,w)->renderTvShowGrid(body,active,cats,category,movieId,seasonId,"",title,back,depth,fixedRows)).setNegativeButton("Cancel",null).show();});}
        Button retry=button("↻");retry.setContentDescription("Retry loading or refresh catalogue");bar.addView(retry,new LinearLayout.LayoutParams(dp(48),dp(44)));
        GridView grid=new GridView(this);grid.setNumColumns(depth==0?5:6);grid.setHorizontalSpacing(dp(8));grid.setVerticalSpacing(dp(7));grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);grid.setSelector(shape(0x30e50914,TV_RED,6));grid.setDrawSelectorOnTop(true);grid.setFocusable(true);grid.setFocusableInTouchMode(true);grid.setPadding(dp(4),dp(6),dp(4),dp(4));left.addView(grid,new LinearLayout.LayoutParams(-1,0,1));
        List<PortalClient.ShowItem> shown=new ArrayList<>();Set<String> seen=new HashSet<>(),pageKeys=new HashSet<>();Map<String,Long> stable=new HashMap<>();
        final int[] page={1},raw={0},total={-1};final boolean[] loading={false},ended={false},failed={false};final PortalClient.ShowItem[] selected={null};
        BaseAdapter showAdapter=new BaseAdapter(){
            public int getCount(){return shown.size();}
            public Object getItem(int position){return shown.get(position);}
            public long getItemId(int position){return stable.getOrDefault(showGridKey(shown.get(position)),(long)position);}
            public boolean hasStableIds(){return true;}
            public View getView(int position,View old,ViewGroup parent){
                LinearLayout tile;ImageView art;TextView name,meta;
                if(old instanceof LinearLayout){tile=(LinearLayout)old;art=(ImageView)tile.getChildAt(0);name=(TextView)tile.getChildAt(1);meta=(TextView)tile.getChildAt(2);}else{
                    tile=column();tile.setPadding(dp(3),dp(3),dp(3),dp(3));tile.setBackground(shape(0xff1c1c1c,0xff333333,8));
                    art=new ImageView(MainActivity.this);art.setScaleType(ImageView.ScaleType.CENTER_CROP);art.setBackground(shape(0xff252525,0,6));tile.addView(art,new LinearLayout.LayoutParams(-1,dp(102)));
                    name=text("",14);name.setSingleLine(true);name.setEllipsize(android.text.TextUtils.TruncateAt.END);tile.addView(name,new LinearLayout.LayoutParams(-1,dp(24)));
                    meta=text("",11);meta.setTextColor(MUTED);tile.addView(meta,new LinearLayout.LayoutParams(-1,dp(16)));
                }
                PortalClient.ShowItem item=shown.get(position);name.setText(item.name);meta.setText(depth==0?item.metadata.year:depth==1?"Season":"▶ Episode");tile.setContentDescription(item.name);
                art.setVisibility(depth==0?View.VISIBLE:View.GONE);meta.setVisibility(depth==0?View.GONE:View.VISIBLE);if(depth==0){int h=grid.getHeight();int target=h>dp(200)?Math.max(dp(58),(h-dp(26))/3-dp(31)):dp(102);if(art.getLayoutParams().height!=target){art.getLayoutParams().height=target;art.requestLayout();}loadArtwork(active,item.metadata,art);}
                return tile;
            }
        };
        grid.setAdapter(showAdapter);
        java.util.function.Consumer<PortalClient.ShowItem> preview=item->{if(item==null)return;selected[0]=item;selectedTitle.setText(item.name);List<String> fields=new ArrayList<>();if(!item.metadata.year.isEmpty())fields.add(item.metadata.year);if(!item.metadata.rating.isEmpty()&&!"0".equals(item.metadata.rating))fields.add("IMDb "+item.metadata.rating);if(!item.metadata.genre.isEmpty())fields.add(item.metadata.genre);metadata.setText(android.text.TextUtils.join("  •  ",fields));synopsis.setText(item.metadata.description.isEmpty()?"No description supplied by provider.":item.metadata.description);loadArtwork(active,item.metadata,hero);open.setEnabled(true);};
        grid.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){if(pos>=0&&pos<shown.size()&&activeShow(active,request))preview.accept(shown.get(pos));}public void onNothingSelected(AdapterView<?> p){}});
        open.setOnClickListener(v->{if(activeShow(active,request)&&selected[0]!=null)selectShow(body,active,cats,category,movieId,seasonId,selected[0],()->renderTvShowGrid(body,active,cats,category,movieId,seasonId,query,title,back,depth,fixedRows),depth);});
        final Runnable[] load={null};
        load[0]=()->{
            if(!activeShow(active,request)||!foreground||requestBusy||movieDialog!=null||loading[0]||ended[0]||failed[0])return;
            loading[0]=true;final int current=page[0];counter.setText(shown.size()+" loaded · loading…");
            worker.execute(()->{try{PortalClient.ShowPage data=active.shows(category,movieId,seasonId,query,current,newest);runOnUiThread(()->{
                if(!activeShow(active,request))return;loading[0]=false;if(data.total>=0)total[0]=data.total;
                boolean repeated=data.rawCount>0&&!pageKeys.add(data.key);
                if(!repeated&&data.rawCount>0){
                    raw[0]+=data.rawCount;page[0]++;
                    List<PortalClient.ShowItem> rows=new ArrayList<>(data.rows);
                    boolean dates=!rows.isEmpty();for(PortalClient.ShowItem item:rows)if(item.added<=0)dates=false;if(newest&&dates)rows.sort((a,b)->Long.compare(b.added,a.added));
                    for(PortalClient.ShowItem item:rows){String key=showGridKey(item);if(!seen.add(key))continue;
                        if(depth==0&&!tamilShowItem(item))continue;
                        stable.put(key,(long)stable.size()+1);shown.add(item);
                    }
                    PortalClient.ShowItem keep=selected[0];if(newest&&dates){boolean allDates=true;for(PortalClient.ShowItem item:shown)if(item.added<=0)allDates=false;if(allDates)shown.sort((a,b)->Long.compare(b.added,a.added));}if(depth==0&&isMainShowCategory(cats.getOrDefault(category,"")))shown.sort(Comparator.comparingInt(item->showPriority(item.name)));showAdapter.notifyDataSetChanged();if(current==1&&!shown.isEmpty()){focusContent(grid);grid.setSelection(0);preview.accept(shown.get(0));}else if(keep!=null&&shown.contains(keep))grid.setSelection(shown.indexOf(keep));
                }
                ended[0]=data.rawCount==0||repeated||(total[0]>=0&&seen.size()>=total[0])||(data.lastPage>0&&current>=data.lastPage&&(total[0]<0||seen.size()>=total[0]))||current>=1500;
                counter.setText(shown.size()+(total[0]>=0?"/"+total[0]:"")+" shows"+(repeated?" · repeated":current>=1500?" · limit":""));
                if(shown.isEmpty()&&ended[0])counter.setText("No matching entries");
                // Additional pages are requested only near the end of the grid.
            });}catch(Exception e){runOnUiThread(()->{if(activeShow(active,request)){loading[0]=false;failed[0]=true;counter.setText(shown.size()+" loaded · retry ↻");Toast.makeText(MainActivity.this,movieError(e),Toast.LENGTH_LONG).show();}});}});
        };
        retry.setOnClickListener(v->{if(loading[0])return;if(failed[0]){failed[0]=false;load[0].run();}else renderTvShowGrid(body,active,cats,category,movieId,seasonId,query,title,back,depth,fixedRows);});
        grid.setOnItemClickListener((parent,view,pos,id)->{if(activeShow(active,request)&&pos>=0&&pos<shown.size()){PortalClient.ShowItem item=shown.get(pos);selectShow(body,active,cats,category,movieId,seasonId,item,()->renderTvShowGrid(body,active,cats,category,movieId,seasonId,query,title,back,depth,fixedRows),depth);}});
        grid.setOnScrollListener(new AbsListView.OnScrollListener(){public void onScrollStateChanged(AbsListView v,int state){}public void onScroll(AbsListView v,int first,int visible,int count){if(count>0&&first+visible>=count-5&&load[0]!=null)load[0].run();}});
        Runnable fit=()->{if(!activeShow(active,request)||!split.isShown())return;int available=pageOther.getHeight()-dp(4);if(available>dp(160)&&split.getLayoutParams().height!=available){split.getLayoutParams().height=available;split.requestLayout();}};
        body.post(fit);split.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->fit.run());grid.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(b-t!=ob-ot)showAdapter.notifyDataSetChanged();});focusContent(backButton);if(fixedRows!=null){ended[0]=true;String needle=compactShowName(query);for(PortalClient.ShowItem item:fixedRows)if(needle.isEmpty()||compactShowName(item.name).contains(needle)){stable.put(showGridKey(item),(long)stable.size()+1);shown.add(item);}if(newest)shown.sort(Comparator.comparingInt((PortalClient.ShowItem item)->showPriority(item.name)).thenComparing((x,y)->Long.compare(y.added,x.added)));else shown.sort(Comparator.comparingInt(item->showPriority(item.name)));counter.setText(shown.size()+" shows");showAdapter.notifyDataSetChanged();if(!shown.isEmpty()){focusContent(grid);grid.setSelection(0);preview.accept(shown.get(0));}}else load[0].run();
    }
    private static String showGridKey(PortalClient.ShowItem item){return item.id+"|"+item.name+"|"+item.number;}
    private void appendShowCard(LinearLayout results,PortalClient active,PortalClient.ShowItem item,int depth,Runnable click){
        final int columns=television?(depth==2?4:3):2;
        LinearLayout row=null;int count=results.getChildCount();
        if(count>0&&results.getChildAt(count-1) instanceof LinearLayout){row=(LinearLayout)results.getChildAt(count-1);if(row.getChildCount()>=columns)row=null;}
        if(row==null){row=new LinearLayout(this);row.setClipChildren(false);results.addView(row,new LinearLayout.LayoutParams(-1,-2));}
        // A fixed fraction of the available screen width keeps the final row compact.
        LinearLayout tile=column();tile.setPadding(dp(8),dp(8),dp(8),dp(8));tile.setGravity(Gravity.CENTER_VERTICAL);tile.setBackground(cinematicShape(0xff263d58,0xff142133,TV_GOLD));tvFocus(tile);
        if(depth==0&&!item.metadata.poster.isEmpty()){
            ImageView poster=new ImageView(this);poster.setScaleType(ImageView.ScaleType.FIT_CENTER);tile.addView(poster,new LinearLayout.LayoutParams(-1,dp(92)));loadArtwork(active,item.metadata,poster);
        }
        TextView label=heading(item.name,depth==2?13:15);label.setMaxLines(3);label.setEllipsize(android.text.TextUtils.TruncateAt.END);tile.addView(label,new LinearLayout.LayoutParams(-1,-2));
        TextView meta=text(depth==2?"▶ Episode":depth==1?"Season":item.metadata.year,12);meta.setTextColor(MUTED);tile.addView(meta);
        int screenWidth=getResources().getDisplayMetrics().widthPixels;int width=Math.max(dp(88),(screenWidth-dp(television?100:40))/columns-dp(10));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(width,dp(depth==0?158:86));lp.setMargins(dp(4),dp(4),dp(4),dp(4));row.addView(tile,lp);tile.setContentDescription(item.name);tile.setOnClickListener(v->click.run());
    }
    private int episodeOrdinal(String title){
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?i)\\bE(?:P(?:ISODE)?)?\\s*0*([0-9]{1,7})\\b").matcher(title);
        if(m.find())try{return Integer.parseInt(m.group(1));}catch(NumberFormatException ignored){}return -1;
    }
    private void renderShowDetail(LinearLayout body,PortalClient active,Map<String,String> cats,String category,PortalClient.ShowItem parent,Runnable back){
        if(client!=active||!"Shows".equals(screen))return;
        status.setText("");tvCatalogueChrome(television);parkMenuFocus();final int request=++showRequest;showBack=back;body.removeAllViews();pageTitle.setText(parent.name);
        if(television){LinearLayout compactBar=new LinearLayout(this);compactBar.setGravity(Gravity.CENTER_VERTICAL);body.addView(compactBar,new LinearLayout.LayoutParams(-1,dp(46)));Button goBack=button("‹ Shows");compactBar.addView(goBack,new LinearLayout.LayoutParams(-2,dp(42)));goBack.setOnClickListener(v->back.run());TextView title=heading(parent.name,18);title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);title.setPadding(dp(12),0,0,0);compactBar.addView(title,new LinearLayout.LayoutParams(0,-2,1));}else action(body,"‹ Back to shows",back);
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);add(body,header);
        ImageView poster=new ImageView(this);poster.setScaleType(ImageView.ScaleType.FIT_CENTER);header.addView(poster,new LinearLayout.LayoutParams(dp(102),dp(136)));loadArtwork(active,parent.metadata,poster);
        LinearLayout details=column();details.setPadding(dp(14),0,dp(6),0);header.addView(details,new LinearLayout.LayoutParams(0,-2,1));add(details,heading(parent.name,24));
        add(details,text(parent.metadata.year+(parent.metadata.genre.isEmpty()?"":" • "+parent.metadata.genre),14));TextView desc=text(parent.metadata.description,13);desc.setMaxLines(3);desc.setEllipsize(android.text.TextUtils.TruncateAt.END);add(details,desc);
        add(body,heading("பருவங்கள் / Seasons",17));HorizontalScrollView horizontal=new HorizontalScrollView(this);horizontal.setHorizontalScrollBarEnabled(false);add(body,horizontal);LinearLayout seasons=new LinearLayout(this);horizontal.addView(seasons);
        TextView info=text("Loading seasons…",13);add(body,info);LinearLayout results=column();body.addView(results);Button more=button("Load more episodes");add(body,more);more.setVisibility(View.GONE);
        final int[] generation={0};
        worker.execute(()->{try{
            List<PortalClient.ShowItem> seasonRows=new ArrayList<>();Set<String> pageKeys=new HashSet<>(),ids=new HashSet<>();int raw=0;
            for(int page=1;page<=30;page++){if(showRequest!=request||Thread.currentThread().isInterrupted()||!"Shows".equals(screen))return;PortalClient.ShowPage data=active.shows(category,parent.id,"0","",page);if(data.rawCount==0||!pageKeys.add(data.key))break;raw+=data.rawCount;for(PortalClient.ShowItem item:data.rows)if(!item.id.isEmpty()&&ids.add(item.id))seasonRows.add(item);if(data.total>=0&&raw>=data.total)break;}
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
        final List<PortalClient.ShowItem> episodes=new ArrayList<>();
        GridView grid=new GridView(this);grid.setNumColumns(television?4:2);grid.setHorizontalSpacing(dp(6));grid.setVerticalSpacing(dp(6));grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);grid.setFocusable(true);grid.setSelector(shape(0x30e50914,TV_RED,6));grid.setDrawSelectorOnTop(true);
        results.addView(grid,new LinearLayout.LayoutParams(-1,dp(television?240:300)));
        BaseAdapter adapter=new BaseAdapter(){
            public int getCount(){return episodes.size();}
            public Object getItem(int position){return episodes.get(position);}
            public long getItemId(int position){return position;}
            public View getView(int position,View recycled,ViewGroup container){
                TextView label=recycled instanceof TextView?(TextView)recycled:heading("",14);
                label.setGravity(Gravity.CENTER);label.setPadding(dp(5),dp(5),dp(5),dp(5));label.setMaxLines(3);label.setEllipsize(android.text.TextUtils.TruncateAt.END);label.setBackground(shape(0xff24364f,0xff405571,8));label.setLayoutParams(new AbsListView.LayoutParams(-1,dp(68)));
                label.setText(episodes.get(position).name);label.setContentDescription("Play "+episodes.get(position).name);return label;
            }
        };
        grid.setAdapter(adapter);
        grid.setOnItemClickListener((p,v,pos,id)->{if(activeShow(active,request)&&generation==currentGeneration[0]&&pos>=0&&pos<episodes.size())playShow(active,category,parent.id,season.id,episodes.get(pos),"",true);});
        final Runnable[] load={null};load[0]=()->{
            if(!activeShow(active,request)||generation!=currentGeneration[0]||requestBusy||!more.isEnabled()||movieDialog!=null)return;
            more.setEnabled(false);final int next=page[0];
            worker.execute(()->{try{
                if(showRequest!=request||Thread.currentThread().isInterrupted())return;
                PortalClient.ShowPage data=active.shows(category,parent.id,season.id,"",next);
                List<PortalClient.ShowItem> items=new ArrayList<>(data.rows);
                boolean numbered=!items.isEmpty();for(PortalClient.ShowItem item:items)if(episodeOrdinal(item.name)<0)numbered=false;
                if(numbered)items.sort((a,b)->Integer.compare(episodeOrdinal(b.name),episodeOrdinal(a.name)));
                runOnUiThread(()->{
                    if(!activeShow(active,request)||generation!=currentGeneration[0])return;
                    boolean repeated=data.rawCount>0&&!pageKeys.add(data.key);
                    if(!repeated){raw[0]+=data.rawCount;for(PortalClient.ShowItem episode:items){if(seen.add(showGridKey(episode)))episodes.add(episode);}page[0]++;adapter.notifyDataSetChanged();}
                    info.setText(season.name+" • "+episodes.size()+(data.total>=0?" / "+data.total:"")+" episodes"+(repeated?" • repeated page":""));
                    boolean end=data.rawCount==0||repeated||(data.total>0&&raw[0]>=data.total)||(data.lastPage>0&&next>=data.lastPage)||next>=500;
                    more.setVisibility(end?View.GONE:View.VISIBLE);more.setEnabled(!end);
                    if(next==1&&!episodes.isEmpty()&&television){focusContent(grid);grid.setSelection(0);}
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
        final int request=showRequest;busy(true);status.setText("Opening episode…");
        final String resume="show_progress_"+favouriteScope+"_"+category+"_"+movieId+"_"+seasonId+"_"+item.id+"_"+number+"_"+item.name.hashCode();
        worker.execute(()->{try{String url=active.resolveShow(category,movieId,seasonId,item,number,leaf);runOnUiThread(()->{
            if(isDestroyed())return;busy(false);if(!activeShow(active,request)||!foreground)return;
            startPlayback(url,item.name,()->{if(player!=null){showResumeKey=resume;long position=getPreferences(MODE_PRIVATE).getLong(resume,0);if(position>0)player.seekTo(position);openMoviePlayer(item.name);}});
        });}catch(Exception e){runOnUiThread(()->{if(!isDestroyed()){busy(false);if(activeShow(active,request))status.setText(movieError(e));}});}});
    }
    private void saveShowProgress(){
        if(showResumeKey.isEmpty())return;
        if(player!=null){long pos=Math.max(0,player.getCurrentPosition());long duration=player.getDuration();if(duration>0&&duration-pos<30000)pos=0;getPreferences(MODE_PRIVATE).edit().putLong(showResumeKey,pos).apply();}
        showResumeKey="";
    }
    private void renderMovies(LinearLayout body){
        movieBrowse=null;movieBack=null;
        final String initialGroup=requestedMovieGroup;requestedMovieGroup=null;final String homeCategory=requestedMovieCategory;requestedMovieCategory=null;final PortalClient.Movie homeMovie=requestedMovieItem;requestedMovieItem=null;
        final int request=++movieRequest;
        final PortalClient active=client;
        if(active==null){LinearLayout c=card(body);c.addView(heading("Movies",20));c.addView(text("Connect your saved portal to browse its movie library.",14));action(c,"Reload saved portal",()->reloadSavedPortal());return;}
        if(!connect.isEnabled()){LinearLayout c=card(body);c.addView(text("Another portal request is running.",14));action(c,"Retry",()->showPage("Movies"));return;}
        LinearLayout c=card(body);c.addView(heading("Movie categories",20));
        TextView message=text("Loading categories from your portal…",13);message.setTextColor(MUTED);add(c,message);
        worker.execute(()->{try{Map<String,String> cats=browseVodCategories(active);runOnUiThread(()->{
            if(!validMovieRequest(active,request))return;
            if(homeCategory!=null&&homeMovie!=null&&cats.containsKey(homeCategory)&&movieGroupMatches(cats.get(homeCategory),"tamil")){renderMovieCatalogue(body,active,cats,"tamil",homeCategory,cats.get(homeCategory));openMovie(active,homeMovie);}else renderMovieCategories(body,active,cats,"tamil");
        });}catch(Exception e){runOnUiThread(()->{if(!validMovieRequest(active,request))return;
            message.setText(movieError(e));action(c,"Retry",()->showPage("Movies"));});}});
    }
    private boolean validMovieRequest(PortalClient active,int request){
        return !isDestroyed()&&client==active&&"Movies".equals(screen)&&movieRequest==request;
    }
    private boolean movieGroupMatches(String label,String group){
        return !seriesCategory(label)&&("all".equals(group)||("tamil".equals(group)?isTamil(label):label.toLowerCase(Locale.ROOT).contains("english")));
    }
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
        if(l.contains("4k"))return 0;if(l.contains("latest"))return 1;if(l.contains("cam"))return 2;if(l.contains("collection"))return 3;if(l.contains("dub"))return 4;
        if(l.contains("netflix"))return 5;if(l.contains("prime"))return 6;if(l.contains("hotstar"))return 7;if(l.contains("aha"))return 8;return 20;
    }
    private List<Map.Entry<String,String>> sortedMovieCategories(Map<String,String> cats,String group){
        List<Map.Entry<String,String>> entries=new ArrayList<>(cats.entrySet());if("tamil".equals(group))entries.sort(Comparator.comparingInt(a->movieCategoryRank(a.getValue())));return entries;
    }
    private void renderMovieCategories(LinearLayout body,PortalClient active,Map<String,String> cats,String group){
        if(client!=active||!"Movies".equals(screen))return;
        tvCatalogueChrome(false);status.setText("");parkMenuFocus();movieBrowse=null;movieRequest++;movieBack=null;body.removeAllViews();pageTitle.setText(movieGroupTitle(group));
        LinearLayout controls=new LinearLayout(this);controls.setGravity(Gravity.CENTER_VERTICAL);body.addView(controls,new LinearLayout.LayoutParams(-1,dp(46)));
        Button globalSearch=button("⌕ Search all Tamil movies");globalSearch.setContentDescription("Search movies across all categories");controls.addView(globalSearch,new LinearLayout.LayoutParams(0,-1,1));globalSearch.setOnClickListener(v->{EditText q=input("Enter movie title");new android.app.AlertDialog.Builder(this).setTitle("Search all Tamil movies").setView(q).setPositiveButton("Search",(d,w)->{String term=q.getText().toString().trim();if(term.isEmpty())return;List<String> targets=new ArrayList<>();for(Map.Entry<String,String> e:sortedMovieCategories(cats,"tamil"))if(!"*".equals(e.getKey())&&movieGroupMatches(e.getValue(),"tamil"))targets.add(e.getKey());if(targets.isEmpty())return;movieBrowse=null;movieRequest++;movieBack=()->renderMovieCategories(body,active,cats,group);body.removeAllViews();renderModernMovieCatalogue(body,active,"","Search all movies",targets,term);}).setNegativeButton("Cancel",null).show();});Button refresh=button("↻");refresh.setContentDescription("Refresh movie categories");controls.addView(refresh,new LinearLayout.LayoutParams(dp(48),-1));refresh.setOnClickListener(v->{active.refreshCataloguePages();requestedMovieGroup=group;showPage("Movies");});
        TextView count=text("",13);count.setTextColor(MUTED);add(body,count);
        LinearLayout grid=column();body.addView(grid);
        Runnable populate=()->{
            grid.removeAllViews();
            LinearLayout row=null;int n=0;int columns=television?3:2;
            for(Map.Entry<String,String> entry:sortedMovieCategories(cats,group)){
                final String id=entry.getKey(),label=entry.getValue();
                if("*".equals(id)&&!"all".equals(group))continue;
                if(!movieGroupMatches(label,group))continue;
                if(n%columns==0){row=new LinearLayout(this);grid.addView(row,new LinearLayout.LayoutParams(-1,-2));}
                if(modernStyle){String mark=label.toLowerCase(Locale.ROOT).contains("4k")?"4K UHD":label.toLowerCase(Locale.ROOT).contains("netflix")?"NETFLIX":label.toLowerCase(Locale.ROOT).contains("prime")?"prime video":label.toLowerCase(Locale.ROOT).contains("hotstar")?"hotstar":label.toLowerCase(Locale.ROOT).contains("aha")?"aha":"▶";View tile=approvedTile(label,"தமிழ் திரைப்படங்கள்",mark,0xffe5edf7,false,()->renderMovieCatalogue(body,active,cats,group,id,label));approvedCell(row,tile,dp(television?105:115));n++;continue;}
                Button tile=movieTile(label,television?"திரைப்படங்கள்":"Browse movies");if(television){tile.setMinHeight(dp(76));tile.setTextSize(15);tile.setPadding(dp(8),dp(5),dp(8),dp(5));}
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),dp(3),dp(3),dp(3));row.addView(tile,lp);
                tile.setOnClickListener(v->renderMovieCatalogue(body,active,cats,group,id,label));n++;
            }
            if(row!=null)for(int i=n%columns;i>0&&i<columns;i++)row.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));
            count.setText(n+" categories");if(modernStyle)count.setTextColor(INK);
            if(n==0)add(grid,text("No matching categories returned by your provider.",14));
        };
        populate.run();if(firstContentControl(grid)!=null)focusFirstContent(grid);else focusFirstContent(body);
    }
    private void renderMovieCatalogue(LinearLayout body,PortalClient active,Map<String,String> cats,String group,String category,String label){
        if(client!=active||!"Movies".equals(screen))return;
        if(seriesCategory(label)){if(showCategory(label)){requestedShowCategory=category;showPage("Shows");}else status.setText("This is a series category, not a movie category.");return;}
        movieBrowse=null;movieRequest++;movieBack=()->renderMovieCategories(body,active,cats,group);body.removeAllViews();pageTitle.setText(movieGroupTitle(group));
        if(modernStyle||television){renderModernMovieCatalogue(body,active,category,label);return;}
        action(body,"‹ Back to categories",movieBack);
        LinearLayout controls=card(body);add(controls,heading(label,20));
        final boolean[] newestFirst={true};
        Button sort=button("Sort: Recently added first  ▾");add(controls,sort);
        TextView sortHint=text("Scroll to load more movies",12);sortHint.setTextColor(MUTED);add(controls,sortHint);
        EditText query=input("Search movies in this category");add(controls,query);
        Button find=button("Search");primary(find);add(controls,find);
        TextView message=text("",13);message.setTextColor(MUTED);add(controls,message);
        LinearLayout results=column();body.addView(results);
        Button more=button("Load more movies");add(body,more);
        ScrollView scroll=body.getParent() instanceof ScrollView?(ScrollView)body.getParent():null;
        Runnable searchAction=()->{
            movieBrowse=new MovieBrowse(active,category,query.getText().toString().trim(),results,message,more,newestFirst[0]);
            results.removeAllViews();MovieBrowse current=movieBrowse;
            more.setOnClickListener(v->loadMoreMovies(current));
            if(scroll!=null){
                scroll.setOnScrollChangeListener((v,x,y,oldX,oldY)->{
                    if(y>oldY&&body.getHeight()-scroll.getHeight()-y<dp(320)&&!current.failed)loadMoreMovies(current);
                });scroll.scrollTo(0,0);
            }
            loadMoreMovies(current);
        };
        sort.setOnClickListener(v->new android.app.AlertDialog.Builder(this).setTitle("Sort movies").setSingleChoiceItems(new String[]{"Recently added first","Provider order"},newestFirst[0]?0:1,(dialog,which)->{dialog.dismiss();boolean chosen=which==0;if(newestFirst[0]==chosen)return;newestFirst[0]=chosen;sort.setText(chosen?"Sort: Recently added first  ▾":"Sort: Provider order  ▾");searchAction.run();}).setNegativeButton("Cancel",null).show());
        find.setOnClickListener(v->searchAction.run());searchAction.run();
    }
    private void loadArtwork(PortalClient active,PortalClient.Movie movie,ImageView image){loadArtworkUrl(active.posterUrl(movie),image,false);}
    private java.io.File artworkDiskFile(String key){
        try{byte[] digest=java.security.MessageDigest.getInstance("SHA-256").digest(key.getBytes(java.nio.charset.StandardCharsets.UTF_8));StringBuilder id=new StringBuilder();for(byte x:digest)id.append(String.format(Locale.ROOT,"%02x",x&255));java.io.File dir=new java.io.File(getCacheDir(),"poster-thumbs-v1");if(!dir.isDirectory()&&!dir.mkdirs())return null;return new java.io.File(dir,id+".webp");}catch(Exception e){return null;}
    }
    private synchronized void saveArtworkThumb(java.io.File path,android.graphics.Bitmap bitmap){
        if(path==null||bitmap==null)return;android.util.AtomicFile file=new android.util.AtomicFile(path);java.io.FileOutputStream out=null;try{out=file.startWrite();if(!bitmap.compress(android.graphics.Bitmap.CompressFormat.WEBP,65,out))throw new java.io.IOException("Could not save poster");file.finishWrite(out);}catch(Exception e){if(out!=null)file.failWrite(out);return;}
        java.io.File[] all=path.getParentFile().listFiles((dir,name)->name.endsWith(".webp"));if(all==null)return;long size=0;for(java.io.File item:all)size+=item.length();if(size>24L*1024*1024||all.length>1000){java.util.Arrays.sort(all,java.util.Comparator.comparingLong(java.io.File::lastModified));int count=all.length;for(java.io.File item:all){if(size<=24L*1024*1024&&count<=1000)break;if(item.equals(path))continue;long bytes=item.length();if(item.delete()){size-=bytes;count--;}}}
    }
    private void loadArtworkUrl(String url,ImageView image,boolean keepFallback){loadArtworkUrl(url,image,keepFallback,240,360);}
    private void loadArtworkUrl(String url,ImageView image,boolean keepFallback,int maxW,int maxH){
        if(url==null||url.isEmpty()||(!httpPlaybackAccepted&&url.startsWith("http:"))){image.setTag(null);if(!keepFallback)image.setImageDrawable(null);return;}
        final String key=maxW+"x"+maxH+":"+url;
        image.setTag(key);if(!keepFallback)image.setImageDrawable(null);
        android.graphics.Bitmap cached=artworkCache.get(key);if(cached!=null){image.setImageBitmap(cached);return;}
        Long failedAt=artworkFailures.get(key);if(failedAt!=null&&android.os.SystemClock.elapsedRealtime()-failedAt<60000)return;
        List<java.lang.ref.WeakReference<ImageView>> pending=artworkPending.get(key);
        if(pending!=null){for(Iterator<java.lang.ref.WeakReference<ImageView>> it=pending.iterator();it.hasNext();){ImageView old=it.next().get();if(old==image)return;if(old==null||!key.equals(old.getTag()))it.remove();}pending.add(new java.lang.ref.WeakReference<>(image));return;}
        if(artworkPending.size()>=14)return;
        pending=new ArrayList<>();pending.add(new java.lang.ref.WeakReference<>(image));artworkPending.put(key,pending);
        try{artworkWorker.execute(()->{
            java.net.HttpURLConnection conn=null;android.graphics.Bitmap result=null;java.io.File disk=artworkDiskFile(key);
            try{
                if(disk!=null&&disk.isFile()&&disk.length()<1024*1024){android.graphics.BitmapFactory.Options options=new android.graphics.BitmapFactory.Options();options.inPreferredConfig=android.graphics.Bitmap.Config.RGB_565;result=android.graphics.BitmapFactory.decodeFile(disk.getAbsolutePath(),options);if(result!=null)disk.setLastModified(System.currentTimeMillis());}
                if(result==null){conn=(java.net.HttpURLConnection)new java.net.URL(url).openConnection();conn.setConnectTimeout(3500);conn.setReadTimeout(5000);conn.setInstanceFollowRedirects(false);
                if(conn.getResponseCode()==200){
                    java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
                    try(java.io.InputStream in=conn.getInputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(Thread.currentThread().isInterrupted())return;if(out.size()+n>2*1024*1024)throw new java.io.IOException("Artwork too large");out.write(buf,0,n);}}
                    byte[] bytes=out.toByteArray();android.graphics.BitmapFactory.Options opts=new android.graphics.BitmapFactory.Options();opts.inJustDecodeBounds=true;android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
                    if(opts.outWidth>0&&opts.outHeight>0&&opts.outWidth<=16384&&opts.outHeight<=16384){opts.inSampleSize=1;while(opts.outWidth/opts.inSampleSize>maxW||opts.outHeight/opts.inSampleSize>maxH)opts.inSampleSize*=2;opts.inJustDecodeBounds=false;opts.inPreferredConfig=android.graphics.Bitmap.Config.RGB_565;result=android.graphics.BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);}
                }
                if(result!=null)saveArtworkThumb(disk,result);}
            }catch(Exception ignored){}catch(OutOfMemoryError ignored){}finally{if(conn!=null)conn.disconnect();}
            final android.graphics.Bitmap bmp=result;
            runOnUiThread(()->{List<java.lang.ref.WeakReference<ImageView>> targets=artworkPending.remove(key);if(isDestroyed()||targets==null)return;if(bmp==null){artworkFailures.put(key,android.os.SystemClock.elapsedRealtime());return;}artworkCache.put(key,bmp);for(java.lang.ref.WeakReference<ImageView> ref:targets){ImageView view=ref.get();if(view!=null&&key.equals(view.getTag())&&view.isAttachedToWindow())view.setImageBitmap(bmp);}});
        });}catch(RejectedExecutionException ignored){artworkPending.remove(key);}
    }
    private void tvCatalogueChrome(boolean catalogue){
        if(!television)return;if(catalogue){root.setBackgroundColor(BG);}else applyStyleChrome();toolbar.setVisibility(catalogue?View.GONE:View.VISIBLE);nav.setVisibility(modernStyle||catalogue||"Activation".equals(screen)?View.GONE:View.VISIBLE);
    }
    private void renderModernMovieCatalogue(LinearLayout body,PortalClient active,String category,String label){renderModernMovieCatalogue(body,active,category,label,Collections.emptyList(),"");}
    private void renderModernMovieCatalogue(LinearLayout body,PortalClient active,String category,String label,List<String> searchCategories,String initialQuery){
        pageTitle.setText(label);status.setText("");root.setBackgroundColor(0xff071426);toolbar.setBackgroundColor(0xff071426);pageTitle.setTextColor(FG);status.setTextColor(MUTED);if(television)tvCatalogueChrome(true);
        String artId=artworkId(label,false);final android.graphics.Bitmap categoryArt=artId==null?null:approvedArtwork(artId);
        LinearLayout header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);body.addView(header,new LinearLayout.LayoutParams(-1,dp(television?38:44)));
        Button back=button("‹");back.setContentDescription("Back to movie categories");header.addView(back,new LinearLayout.LayoutParams(dp(44),-1));back.setOnClickListener(v->{if(movieBack!=null)movieBack.run();});
        if(categoryArt!=null&&television){ImageView icon=artworkView(categoryArt);header.addView(icon,new LinearLayout.LayoutParams(dp(58),-1));}
        TextView title=heading(label,television?17:13);title.setSingleLine(true);title.setEllipsize(android.text.TextUtils.TruncateAt.END);if(television)header.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        Button sort=button("Newest ↓");sort.setContentDescription("Sort by date added");header.addView(sort,new LinearLayout.LayoutParams(television?dp(108):0,-1,television?0:1));
        Button find=button("⌕ Search");find.setContentDescription("Search movies");header.addView(find,new LinearLayout.LayoutParams(television?dp(94):0,-1,television?0:1));
        Button refresh=button("↻");refresh.setContentDescription("Refresh movies");header.addView(refresh,new LinearLayout.LayoutParams(dp(44),-1));
        TextView counter=text("0 movies",11);counter.setTextColor(0xffacc8e8);counter.setSingleLine(true);counter.setPadding(dp(5),0,dp(5),0);if(television)header.addView(counter,new LinearLayout.LayoutParams(-2,-2));else add(body,counter);
        TextView message=text("",11);message.setTextColor(MUTED);message.setMaxLines(1);message.setEllipsize(android.text.TextUtils.TruncateAt.END);message.setVisibility(View.GONE);add(body,message);
        message.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){String t=s.toString().toLowerCase(Locale.ROOT);message.setVisibility(t.contains("error")||t.contains("failed")||t.contains("timeout")||t.contains("no matching movies")?View.VISIBLE:View.GONE);}public void afterTextChanged(Editable e){}});
        GridView grid=new GridView(this);int columns=television?8:getResources().getConfiguration().screenWidthDp>=600?4:2;grid.setNumColumns(columns);grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);grid.setHorizontalSpacing(dp(8));grid.setVerticalSpacing(dp(10));grid.setPadding(dp(4),dp(4),dp(4),dp(4));grid.setClipToPadding(false);grid.setDrawSelectorOnTop(true);grid.setSelector(tvGradient(0x0832a9ff,0x0832a9ff,0xff32a9ff,9,true));grid.setFocusable(true);grid.setLayoutParams(new LinearLayout.LayoutParams(-1,dp(television?280:420)));body.addView(grid);
        Button more=button("Load more movies");more.setVisibility(View.GONE);
        final boolean[] newest={true};final String[] query={initialQuery};
        Runnable reload=()->{
            MovieBrowse b=new MovieBrowse(active,category,query[0],null,message,more,newest[0]);movieBrowse=b;b.grid=grid;b.counter=counter;b.searchCategories.addAll(searchCategories);for(String id:searchCategories)b.searchPages.put(id,1);
            b.adapter=new BaseAdapter(){
                public int getCount(){return b.shown.size();}public Object getItem(int i){return b.shown.get(i);}public long getItemId(int i){return b.stableIds.getOrDefault(movieKey(b.shown.get(i)),(long)i);}public boolean hasStableIds(){return true;}
                public View getView(int i,View old,android.view.ViewGroup parent){
                    LinearLayout tile;ImageView art;TextView name,meta;
                    if(old instanceof LinearLayout&&((LinearLayout)old).getChildCount()==3){tile=(LinearLayout)old;art=(ImageView)tile.getChildAt(0);name=(TextView)tile.getChildAt(1);meta=(TextView)tile.getChildAt(2);}
                    else{tile=column();tile.setPadding(dp(2),dp(2),dp(2),dp(2));tile.setBackground(tvGradient(0xff142c48,0xff081422,0xff293b50,8,false));art=new ImageView(MainActivity.this);art.setScaleType(ImageView.ScaleType.FIT_CENTER);art.setBackground(shape(0xff081422,0,6));tile.addView(art,new LinearLayout.LayoutParams(-1,dp(150)));name=heading("",television?13:14);name.setGravity(Gravity.CENTER);name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);tile.addView(name,new LinearLayout.LayoutParams(-1,dp(television?32:40)));meta=text("",11);meta.setGravity(Gravity.CENTER);meta.setTextColor(0xffa9c8e8);meta.setSingleLine(true);tile.addView(meta,new LinearLayout.LayoutParams(-1,dp(television?16:20)));}
                    PortalClient.Movie m=b.shown.get(i);int width=grid.getColumnWidth();if(width>dp(20)){int height=Math.round((width-dp(4))*1.5f);if(art.getLayoutParams().height!=height){art.getLayoutParams().height=height;art.requestLayout();}}
                    name.setText(m.name);meta.setText(m.year+(m.name.toUpperCase(Locale.ROOT).contains("4K")?"  •  4K":""));tile.setContentDescription(m.name+" "+m.year);art.setTag(null);art.setImageBitmap(categoryArt);loadArtworkUrl(active.posterUrl(m),art,true);return tile;
                }
            };
            grid.setAdapter(b.adapter);grid.setOnItemClickListener((parent,view,pos,id)->{if(activeBrowse(b)&&pos>=0&&pos<b.shown.size()){b.selectedIndex=pos;movieDetails(active,b.shown.get(pos));}});
            grid.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> p,View v,int pos,long id){if(activeBrowse(b)&&pos>=0&&pos<b.shown.size()){b.selectedIndex=pos;updateMovieCounter(b);}}public void onNothingSelected(AdapterView<?> p){}});
            grid.setOnScrollListener(new AbsListView.OnScrollListener(){public void onScrollStateChanged(AbsListView v,int state){}public void onScroll(AbsListView v,int first,int visible,int total){if(total>0&&visible>0&&first+visible>=total-5&&!b.failed)loadMoreMovies(b);}});
            more.setOnClickListener(v->loadMoreMovies(b));message.setOnClickListener(v->{if(b.failed)loadMoreMovies(b);});loadMoreMovies(b);
        };
        sort.setOnClickListener(v->new android.app.AlertDialog.Builder(this).setTitle("Sort movies").setSingleChoiceItems(new String[]{"Recently added first","Provider order"},newest[0]?0:1,(d,i)->{d.dismiss();newest[0]=i==0;sort.setText(newest[0]?"Newest ↓":"Provider order");reload.run();}).setNegativeButton("Cancel",null).show());
        find.setOnClickListener(v->{EditText q=input("Search movies");q.setText(query[0]);new android.app.AlertDialog.Builder(this).setTitle("Search movies").setView(q).setPositiveButton("Search",(d,w)->{query[0]=q.getText().toString().trim();if(query[0].isEmpty()&&!searchCategories.isEmpty()){if(movieBack!=null)movieBack.run();}else reload.run();}).setNeutralButton("Clear",(d,w)->{if(!searchCategories.isEmpty()){if(movieBack!=null)movieBack.run();}else{query[0]="";reload.run();}}).setNegativeButton("Cancel",null).show();});refresh.setOnClickListener(v->{active.refreshCataloguePages();reload.run();});
        Runnable fit=()->{if(!"Movies".equals(screen)||grid.getParent()!=body||!grid.isShown())return;int h=pageOther.getHeight()-header.getHeight()-(television?0:counter.getHeight())-(message.getVisibility()==View.VISIBLE?message.getHeight():0)-dp(4);if(h>dp(100)&&grid.getLayoutParams().height!=h){grid.getLayoutParams().height=h;grid.requestLayout();}};
        body.post(fit);body.addOnLayoutChangeListener((v,l,t,r,bt,ol,ot,or,ob)->fit.run());reload.run();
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
        LinearLayout left=column();left.setPadding(dp(5),dp(5),dp(5),dp(5));left.setBackground(shape(0xff101010,0xff333333,12));split.addView(left,new LinearLayout.LayoutParams(0,-1,7));
        GridView grid=new GridView(this);grid.setNumColumns(5);grid.setHorizontalSpacing(dp(6));grid.setVerticalSpacing(dp(6));grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);grid.setSelector(shape(0x30e50914,TV_RED,6));grid.setDrawSelectorOnTop(true);grid.setFocusable(true);grid.setFocusableInTouchMode(true);grid.setClipToPadding(false);grid.setPadding(dp(4),dp(4),dp(4),dp(4));left.addView(grid,new LinearLayout.LayoutParams(-1,0,1));
        Button more=button("Load more movies");left.addView(more,new LinearLayout.LayoutParams(-1,dp(42)));
        LinearLayout detail=column();detail.setPadding(dp(12),dp(12),dp(12),dp(12));detail.setBackground(shape(0xff101010,0xff333333,12));LinearLayout.LayoutParams detailLp=new LinearLayout.LayoutParams(0,-1,3);detailLp.setMargins(dp(10),0,0,0);split.addView(detail,detailLp);
        ImageView hero=new ImageView(this);hero.setScaleType(ImageView.ScaleType.FIT_CENTER);hero.setBackground(shape(0xff202c3d,0,8));detail.addView(hero,new LinearLayout.LayoutParams(-1,0,5));
        TextView name=heading("திரைப்படத்தைத் தேர்வு செய்யவும்",18);name.setMaxLines(2);add(detail,name);
        TextView meta=text("",12);meta.setTextColor(MUTED);add(detail,meta);
        TextView description=text("",13);description.setMaxLines(6);description.setEllipsize(android.text.TextUtils.TruncateAt.END);add(detail,description);
        Button playMovie=button("▶ பார்க்க / Play");primary(playMovie);add(detail,playMovie);playMovie.setEnabled(false);
        final boolean[] newest={true};final String[] query={""};final PortalClient.Movie[] selectedMovie={null};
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
                        art=new ImageView(MainActivity.this);art.setScaleType(ImageView.ScaleType.CENTER_CROP);art.setBackground(shape(0xff252525,0,8));tile.addView(art,new LinearLayout.LayoutParams(-1,dp(112)));
                        caption=text("",12);caption.setSingleLine(true);caption.setEllipsize(android.text.TextUtils.TruncateAt.END);tile.addView(caption,new LinearLayout.LayoutParams(-1,dp(24)));
                    }
                    PortalClient.Movie m=b.shown.get(position);caption.setText(m.name);tile.setContentDescription(m.name);int width=grid.getColumnWidth();if(width>dp(30)){int height=Math.round((width-dp(6))*1.42f);if(art.getLayoutParams().height!=height){art.getLayoutParams().height=height;art.requestLayout();}}loadArtwork(active,m,art);return tile;
                }
            };
            grid.setAdapter(b.adapter);grid.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){
                public void onItemSelected(AdapterView<?> parent,View view,int pos,long id){
                    if(!activeBrowse(b)||pos<0||pos>=b.shown.size())return;b.selectedIndex=pos;
                    PortalClient.Movie m=b.shown.get(pos);selectedMovie[0]=m;name.setText(m.name);List<String> fields=new ArrayList<>();
                    if(!m.year.isEmpty())fields.add(m.year);if(!m.rating.isEmpty())fields.add("★ "+m.rating);if(!m.duration.isEmpty())fields.add(m.duration);if(!m.genre.isEmpty())fields.add(m.genre);
                    meta.setText(android.text.TextUtils.join(" | ",fields));description.setText(m.description.isEmpty()?"No description available for this title.":m.description);loadArtwork(active,m,hero);playMovie.setEnabled(true);updateMovieCounter(b);
                    if(pos>=b.shown.size()-10&&!b.failed)loadMoreMovies(b);
                }
                public void onNothingSelected(AdapterView<?> parent){}
            });
            grid.setOnItemClickListener((parent,view,pos,id)->{if(activeBrowse(b)&&pos>=0&&pos<b.shown.size())openMovie(active,b.shown.get(pos));});
            grid.setOnScrollListener(new AbsListView.OnScrollListener(){public void onScrollStateChanged(AbsListView v,int state){}public void onScroll(AbsListView v,int first,int visible,int total){if(total>0&&first+visible>=total-5&&!b.failed)loadMoreMovies(b);}});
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
    private final class MovieBrowse{
        final PortalClient active;final String category,query;final LinearLayout results;final TextView message;final Button more;
        final Set<String> seen=new HashSet<>(),pages=new HashSet<>();
        final List<String> searchCategories=new ArrayList<>();final Map<String,Integer> searchPages=new LinkedHashMap<>();final Set<String> searchDone=new HashSet<>(),searchErrors=new HashSet<>();int searchCursor=0;
        final List<PortalClient.Movie> shown=new ArrayList<>();
        final Map<String,Long> stableIds=new HashMap<>();
        final boolean newestFirst;
        GridView grid;BaseAdapter adapter;TextView counter;int selectedIndex;
        boolean allDates=true;
        int next=1,loaded=0,total=-1,raw=0,lastRaw=0,pageSize=-1,lastPage=-1;boolean loading=false,ended=false,failed=false;
        MovieBrowse(PortalClient active,String category,String query,LinearLayout results,TextView message,Button more,boolean newestFirst){
            this.active=active;this.category=category;this.query=query;this.results=results;this.message=message;this.more=more;this.newestFirst=newestFirst;
        }
    }
    private String movieKey(PortalClient.Movie m){return m.id.isEmpty()?m.name+"|"+m.command:m.id;}
    private boolean activeBrowse(MovieBrowse b){return !isDestroyed()&&movieBrowse==b&&client==b.active&&"Movies".equals(screen);}
    private String movieCount(MovieBrowse b){
        return b.loaded+" movies loaded"+(b.total>=0?" / "+b.total+" server entries":"")+" • Page "+(b.next-1)+(b.lastPage>0?"/"+b.lastPage:"")+" • Last response: "+b.lastRaw+(b.pageSize>0?" • Page size: "+b.pageSize:"");
    }
    private void loadMoreMovies(MovieBrowse b){
        if(!activeBrowse(b)||!foreground||b.loading||b.ended||requestBusy||movieDialog!=null)return;
        if(!b.searchCategories.isEmpty()){loadGlobalMovieSearch(b);return;}
        b.loading=true;b.failed=false;b.more.setEnabled(false);b.more.setText("Loading more…");b.message.setText(movieCount(b)+" • Loading…");
        final int page=b.next;
        worker.execute(()->{try{PortalClient.MoviePage data=b.active.movies(b.category,b.query,page,b.newestFirst);runOnUiThread(()->{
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
                if(TamilPackages.excludedFromTamil(m.name,"Tamil",m.language)&&!isTamil(m.name))continue;
                if(m.name.toLowerCase(Locale.ROOT).matches(".*\\bsuper singer\\b.*"))continue;
                String key=movieKey(m);
                if(!b.seen.add(key))continue;b.stableIds.put(key,(long)b.stableIds.size()+1);
                int index=b.shown.size();if(b.newestFirst&&b.allDates){while(index>0&&b.shown.get(index-1).added<m.added)index--;}
                if(b.results!=null){LinearLayout tile=card(b.results);tile.addView(heading(m.name,17));if(!m.year.isEmpty())tile.addView(text(m.year,12));
                    action(tile,"Details / Play",()->movieDetails(b.active,m));if(index<b.shown.size()){b.results.removeView(tile);b.results.addView(tile,index);}}
                b.shown.add(index,m);b.loaded++;
            }
            if(b.adapter!=null){boolean first=previous==null;int keep=previous==null?0:b.shown.indexOf(previous);b.adapter.notifyDataSetChanged();if(b.loaded>0){if(first)focusContent(b.grid);if(keep>=0&&keep!=b.selectedIndex||first){b.selectedIndex=Math.max(0,keep);b.grid.setSelection(b.selectedIndex);}}}updateMovieCounter(b);
            b.message.setText(movieCount(b)+(b.newestFirst&&!b.allDates?" • Added dates unavailable; using server order for new pages":""));b.more.setText("Load more movies");b.more.setEnabled(true);
            // Continue authorized catalogue requests while the category remains open, yielding between pages.
            // Stop once explicit last-page metadata is reached and the reported total is satisfied.
            if((b.total>0&&b.raw>=b.total)||(b.lastPage>0&&page>=b.lastPage&&(b.total<0||b.raw>=b.total))||page>=1500){b.ended=true;b.more.setEnabled(false);b.more.setText(page>=1500?"Safety page limit reached":"End of catalogue");return;}
            if((page<2||(b.grid!=null&&b.grid.getLastVisiblePosition()>=b.shown.size()-8))&&foreground&&!requestBusy&&movieDialog==null){View scheduler=b.grid!=null?b.grid:b.more;scheduler.postDelayed(()->{if(activeBrowse(b)&&!b.failed)loadMoreMovies(b);},500);}
        });}catch(Exception e){runOnUiThread(()->{if(!activeBrowse(b))return;b.loading=false;b.failed=true;b.more.setEnabled(true);b.more.setText("Retry loading more");b.message.setText("Loading failed • "+movieError(e)+" • Tap to retry");});}});
    }
    private void loadGlobalMovieSearch(MovieBrowse b){
        if(b.query.trim().isEmpty()||b.searchCategories.isEmpty())return;
        String nextCategory=null;for(int i=0;i<b.searchCategories.size();i++){String id=b.searchCategories.get(b.searchCursor++%b.searchCategories.size());if(!b.searchDone.contains(id)){nextCategory=id;break;}}
        if(nextCategory==null){b.ended=true;b.message.setText(b.searchErrors.isEmpty()?(b.shown.isEmpty()?"No matching movies found":""):"Search incomplete • "+b.searchErrors.size()+" categories failed. Use refresh.");return;}
        final String id=nextCategory;final int page=b.searchPages.getOrDefault(id,1);b.loading=true;b.message.setText("Searching movies…");if(b.counter!=null)b.counter.setText(b.loaded+" found · searching");
        worker.execute(()->{try{PortalClient.MoviePage data=b.active.movies(id,b.query,page,b.newestFirst);runOnUiThread(()->{
            if(!activeBrowse(b))return;PortalClient.Movie prev=b.selectedIndex>=0&&b.selectedIndex<b.shown.size()?b.shown.get(b.selectedIndex):null;
            boolean repeated=data.rawCount>0&&!b.pages.add(id+":"+data.pageKey);b.searchPages.put(id,page+1);
            if(data.rawCount==0||repeated||page>=1500||(data.lastPage>0&&page>=data.lastPage)||(data.total>0&&data.pageSize>0&&(long)page*data.pageSize>=data.total))b.searchDone.add(id);
            if(!repeated)for(PortalClient.Movie m:data.rows){if(TamilPackages.excludedFromTamil(m.name,"Tamil",m.language)&&!isTamil(m.name))continue;if(m.name.toLowerCase(Locale.ROOT).contains("super singer"))continue;String key=movieKey(m);if(!b.seen.add(key))continue;b.stableIds.put(key,(long)b.stableIds.size()+1);if(m.added<=0)b.allDates=false;b.shown.add(m);}
            if(b.newestFirst&&b.allDates)b.shown.sort((x,y)->Long.compare(y.added,x.added));b.loaded=b.shown.size();if(b.adapter!=null){b.adapter.notifyDataSetChanged();if(prev!=null){int keep=b.shown.indexOf(prev);if(keep>=0){b.selectedIndex=keep;b.grid.setSelection(keep);}}else if(b.loaded>0){focusContent(b.grid);b.grid.setSelection(0);}}
            b.loading=false;finishGlobalSearchPage(b);
        });}catch(Exception e){runOnUiThread(()->{if(!activeBrowse(b))return;b.searchErrors.add(id);b.searchDone.add(id);b.loading=false;finishGlobalSearchPage(b);});}});
    }
    private void finishGlobalSearchPage(MovieBrowse b){
        boolean complete=b.searchDone.size()>=b.searchCategories.size();b.ended=complete;
        if(b.counter!=null)b.counter.setText(b.loaded+" found"+(complete?"":" · searching"));
        if(complete){b.message.setText(!b.searchErrors.isEmpty()?"Search incomplete • "+b.searchErrors.size()+" categories failed. Use refresh.":b.loaded==0?"No matching movies found":"");return;}
        boolean firstRound=false;for(String id:b.searchCategories)if(!b.searchDone.contains(id)&&b.searchPages.getOrDefault(id,1)==1)firstRound=true;
        if(firstRound||b.loaded==0||b.grid.getLastVisiblePosition()>=b.loaded-8)b.grid.postDelayed(()->{if(activeBrowse(b))loadMoreMovies(b);},300);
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
            startPlayback(url,movie.name,()->{if(player!=null){showResumeKey="movie_progress_"+favouriteScope+"_"+movieKey(movie).hashCode();long pos=getPreferences(MODE_PRIVATE).getLong(showResumeKey,0);if(pos>0)player.seekTo(pos);openMoviePlayer(movie.name);}});
        });}catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;busy(false);if(client==active&&"Movies".equals(screen)&&request==movieRequest)status.setText(movieError(e));});}});
    }
    private void openMoviePlayer(String name){
        if(television){
            final android.app.Dialog d=new android.app.Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen);movieDialog=d;
            FrameLayout layout=new FrameLayout(this);layout.setBackgroundColor(BG);PlayerView full=new PlayerView(this);full.setUseController(true);full.setControllerShowTimeoutMs(3500);layout.addView(full,new FrameLayout.LayoutParams(-1,-1));
            video.setPlayer(null);full.setPlayer(player);d.setContentView(layout);
            d.setOnDismissListener(v->{saveShowProgress();movieDialog=null;full.setPlayer(null);if(player!=null){player.stop();video.setPlayer(player);}status.setText("");MovieBrowse b=movieBrowse;if(b!=null&&activeBrowse(b)&&b.grid!=null){b.grid.requestFocus();b.grid.setSelection(b.selectedIndex);if(!b.failed)loadMoreMovies(b);}});
            d.show();if(d.getWindow()!=null){d.getWindow().setLayout(-1,-1);d.getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);}full.requestFocus();return;
        }
        final android.app.Dialog d=new android.app.Dialog(this,android.R.style.Theme_Material_NoActionBar_Fullscreen);movieDialog=d;
        LinearLayout layout=column();layout.setBackgroundColor(BG);TextView title=heading(name,20);add(layout,title);
        Button close=button("Shows".equals(screen)?"Back to Shows":"Back to Movies");add(layout,close);PlayerView full=new PlayerView(this);layout.addView(full,new LinearLayout.LayoutParams(-1,0,1));video.setPlayer(null);full.setPlayer(player);
        d.setContentView(layout);close.setOnClickListener(v->d.dismiss());d.setOnDismissListener(v->{saveShowProgress();movieDialog=null;full.setPlayer(null);if(player!=null){player.stop();video.setPlayer(player);}status.setText("Playback closed.");if(movieBrowse!=null&&movieBrowse.grid!=null&&!movieBrowse.failed)loadMoreMovies(movieBrowse);});d.show();
    }
    private void clearCache(){new android.app.AlertDialog.Builder(this).setTitle("Clear loaded channels?").setMessage("This clears saved catalogues and the current session. Your saved MAC and favourites remain.").setNegativeButton("Cancel",null).setPositiveButton("Clear",(d,w)->{if(!connect.isEnabled()){status.setText("Finish the active request first.");return;}if(player!=null)player.stop();try{PortalClient cacheOwner=new PortalClient(getPreferences(MODE_PRIVATE).getString("portal_url",""),getPreferences(MODE_PRIVATE).getString(SAVED_MAC,""));for(String type:new String[]{"live","vod"})new android.util.AtomicFile(catalogueFile(cacheOwner,type)).delete();cacheOwner.enableCatalogueCache(this);cacheOwner.clearCataloguePages();}catch(Exception ignored){}client=null;organizedClient=null;organizedVod=Collections.emptyMap();organizedAt=0;packageIndex=Collections.emptyMap();selected=null;channels.clear();favourites.clear();hiddenGenres.clear();favouriteScope="";rebuildCategories();filter();busy(false);status.setText("Session cleared.");showPage("TV");}).show();}
    @Override public void onBackPressed(){if("Activation".equals(screen)){super.onBackPressed();return;}if("TV".equals(screen)&&tvBrowsing){if(!modernStyle){showPage("Home");return;}int level=tvLandingLevel;showPage("TV");if(level>0)renderApprovedTvLanding(level);return;}if("TV".equals(screen)&&tvLandingLevel>0){renderApprovedTvLanding(0);return;}if("Movies".equals(screen)&&movieBack!=null){movieBack.run();return;}if("Shows".equals(screen)&&showBack!=null){showBack.run();return;}if("Portals".equals(screen)){showPage("Settings");}else if(!"Home".equals(screen)){showPage("Home");}else super.onBackPressed();}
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
        if(client!=null){Set<String> tamilGenres=new HashSet<>();for(PortalClient.Channel c:channels)if(packageMatch(c,"tamil"))tamilGenres.add(c.genre);for(Map.Entry<String,String> entry:client.genres.entrySet()){if(hiddenGenres.contains(entry.getKey())||!tamilGenres.contains(entry.getKey()))continue;categoryIds.add(entry.getKey());labels.add(entry.getValue());}
            Set<String> known=new HashSet<>(categoryIds);for(PortalClient.Channel c:channels)if(packageMatch(c,"tamil")&&!c.genre.isEmpty()&&!hiddenGenres.contains(c.genre)&&known.add(c.genre)){categoryIds.add(c.genre);labels.add("Category "+c.genre);}}
        ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_item,labels);
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);categories.setAdapter(a);categories.setSelection(0);rebuildingCategories=false;refreshPackageCounts();
    }
    private static boolean isTamil(String value){String s=value.toLowerCase(Locale.ROOT);return s.contains("tamil")||s.contains("தமிழ்");}
    private boolean matchesSearch(PortalClient.Channel c,String q){if("tamil".equals(q)||"தமிழ்".equals(q))return packageMatch(c,"tamil");String name=c.name.toLowerCase(Locale.ROOT),genre=client==null?"":client.genres.getOrDefault(c.genre,"").toLowerCase(Locale.ROOT);return name.contains(q)||genre.contains(q)||((q.equals("tamil")||q.equals("தமிழ்"))&&(isTamil(name)||isTamil(genre)));}
    private void filter(){filtered.clear();String q=search.getText().toString().trim().toLowerCase(Locale.ROOT);
        int pos=categories.getSelectedItemPosition();String category=pos>=0&&pos<categoryIds.size()?categoryIds.get(pos):"";
        for(PortalClient.Channel c:channels)if((packageMatch(c,"tamil")||((" @pkg:sports".trim().equals(tvGroup)||favouritesOnly)&&packageMatch(c,"sports")))&&!hiddenGenres.contains(c.genre)&&(!favouritesOnly||favourites.contains(key(c)))&&(!tvGroup.startsWith("@pkg:")||packageMatch(c,tvGroup.substring(5)))&&matchesSearch(c,q)&&
            (category.isEmpty()||("@fav".equals(category)?favourites.contains(key(c)):category.equals(c.genre))))filtered.add(c);
        if("@pkg:sports".equals(tvGroup))filtered.sort(Comparator.comparingInt((PortalClient.Channel c)->{String n=c.name.toLowerCase(Locale.ROOT);return packageMatch(c,"tamil")?0:n.contains("cricket")||n.contains("willow")?1:n.contains("football")||n.contains("soccer")||n.contains("premier league")||n.contains("laliga")?2:3;}).thenComparingInt(c->{String n=c.name.toUpperCase(Locale.ROOT);return n.contains("4K")?0:n.contains("HD")?1:2;}));else if(tvGroup.startsWith("@pkg:"))filtered.sort((a,b)->Integer.compare(TamilPackages.priority(tvGroup.substring(5),a.name),TamilPackages.priority(tvGroup.substring(5),b.name)));
        adapter.notifyDataSetChanged();if(channelPosters!=null)channelPosters.notifyDataSetChanged();channelCount.setText(filtered.size()+(filtered.size()==1?" channel":" channels"));updateBulkButton();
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
    private void busy(boolean b){requestBusy=b;if(macSelector!=null)macSelector.setEnabled(!b);if(organizeButton!=null)organizeButton.setEnabled(!b);if(activationRetry!=null)activationRetry.setEnabled(!b);savePortalButton.setEnabled(!b);connect.setEnabled(!b);list.setEnabled(!b);if(channelGrid!=null)channelGrid.setEnabled(!b);play.setEnabled(!b);generateMacButton.setEnabled(!b);copyMacButton.setEnabled(!b);mac.setEnabled(!b);portal.setEnabled(!b);endpointButton.setEnabled(!b);categories.setEnabled(!b);guideButton.setEnabled(!b&&selected!=null&&client!=null);updateBulkButton();}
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
            client=null;organizedClient=null;organizedVod=Collections.emptyMap();organizedAt=0;packageIndex=Collections.emptyMap();selected=null;channels.clear();favourites.clear();hiddenGenres.clear();favouriteScope="";
            rebuildCategories();filter();busy(false);refreshHome();
            if(connectAfter){showPage("Home");openCachedStartup();}else status.setText("Portal configuration saved.");
        });
    }
    private static final long TV_CACHE_TTL=86400000L,VOD_CACHE_TTL=21600000L;
    private java.io.File catalogueFile(PortalClient active,String type)throws Exception{
        byte[] digest=java.security.MessageDigest.getInstance("SHA-256").digest(active.cacheIdentity().getBytes(java.nio.charset.StandardCharsets.UTF_8));StringBuilder id=new StringBuilder();for(byte v:digest)id.append(String.format(Locale.ROOT,"%02x",v&255));
        java.io.File dir=new java.io.File(getNoBackupFilesDir(),"catalogues-v1");if(!dir.isDirectory()&&!dir.mkdirs())throw new java.io.IOException("Cannot create catalogue directory");return new java.io.File(dir,id+"-"+type+".json");
    }
    private org.json.JSONObject readCatalogue(PortalClient active,String type){
        try{android.util.AtomicFile file=new android.util.AtomicFile(catalogueFile(active,type));try(java.io.FileInputStream in=file.openRead();java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>8*1024*1024)return null;out.write(buf,0,n);}org.json.JSONObject data=new org.json.JSONObject(out.toString("UTF-8"));return data.optInt("schema")==1?data:null;}}catch(Exception e){return null;}
    }
    private void writeCatalogue(PortalClient active,String type,org.json.JSONObject data){
        try{data.put("schema",1);data.put("savedAt",System.currentTimeMillis());byte[] bytes=data.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);if(bytes.length>8*1024*1024)return;android.util.AtomicFile file=new android.util.AtomicFile(catalogueFile(active,type));java.io.FileOutputStream out=null;try{out=file.startWrite();out.write(bytes);file.finishWrite(out);}catch(Exception e){if(out!=null)file.failWrite(out);}}catch(Exception e){android.util.Log.w("JBStreamPro","Catalogue cache write failed");}
    }
    private org.json.JSONObject cacheMap(Map<String,String> map)throws Exception{org.json.JSONObject obj=new org.json.JSONObject();for(Map.Entry<String,String> e:map.entrySet())obj.put(e.getKey(),e.getValue());return obj;}
    private Map<String,String> readMap(org.json.JSONObject obj){Map<String,String> map=new LinkedHashMap<>();if(obj!=null){Iterator<String> keys=obj.keys();while(keys.hasNext()){String k=keys.next();map.put(k,obj.optString(k,""));}}return map;}
    private void saveLiveCatalogue(PortalClient active,List<PortalClient.Channel> rows,Map<PortalClient.Channel,Integer> index,Map<String,String> genres){
        try{org.json.JSONArray array=new org.json.JSONArray();for(PortalClient.Channel c:rows){int mask=index.getOrDefault(c,0);org.json.JSONObject row=new org.json.JSONObject();row.put("id",c.id);row.put("name",c.name);row.put("genre",c.genre);row.put("language",c.language);row.put("mask",mask);array.put(row);}if(array.length()==0)return;org.json.JSONObject data=new org.json.JSONObject();data.put("rows",array);data.put("allChannels",true);data.put("genres",cacheMap(genres));writeCatalogue(active,"live",data);active.saveChannelReferences(rows,index);}catch(Exception ignored){}
    }
    private void saveVodCatalogue(PortalClient active,Map<String,String> rows){if(rows.isEmpty())return;try{org.json.JSONObject data=new org.json.JSONObject();data.put("categories",cacheMap(rows));writeCatalogue(active,"vod",data);}catch(Exception ignored){}}
    private void openCachedStartup(){
        String url=getPreferences(MODE_PRIVATE).getString("portal_url",""),id=getPreferences(MODE_PRIVATE).getString(SAVED_MAC,"");
        if(url.isEmpty()||!validMac(id)){reloadSavedPortal();return;}
        busy(true);status.setText("Opening saved catalogue…");
        worker.execute(()->{try{PortalClient active=new PortalClient(url,id);active.enableCatalogueCache(this);org.json.JSONObject data=readCatalogue(active,"live");if(data==null)throw new java.io.IOException("No saved catalogue");
            org.json.JSONArray array=data.optJSONArray("rows");if(array==null||array.length()==0)throw new java.io.IOException("Empty catalogue");
            List<PortalClient.Channel> rows=new ArrayList<>();Map<PortalClient.Channel,Integer> index=new IdentityHashMap<>();Map<String,PortalClient.Channel> savedRefs=active.readChannelReferences();active.genres.putAll(readMap(data.optJSONObject("genres")));for(int i=0;i<array.length();i++){org.json.JSONObject row=array.optJSONObject(i);if(row==null)continue;PortalClient.Channel c=new PortalClient.Channel(row.optString("name"),"",row.optString("id"),row.optString("genre"),row.optString("language"),"");PortalClient.Channel ref=savedRefs.get(key(c));if(ref!=null)c=ref;int mask=row.optInt("mask",0);if(mask==0)mask=TamilPackages.mask(c,active.genres.getOrDefault(c.genre,""));rows.add(c);if(mask!=0)index.put(c,mask);}if(rows.isEmpty())throw new java.io.IOException("No saved channels");
            String fav=scope(url,active.mac);org.json.JSONObject vod=readCatalogue(active,"vod");Map<String,String> vodRows=vod==null?Collections.emptyMap():readMap(vod.optJSONObject("categories"));
            runOnUiThread(()->{if(isDestroyed())return;client=active;channels.clear();channels.addAll(rows);packageIndex=index;favouriteScope=fav;favourites.clear();favourites.addAll(getPreferences(MODE_PRIVATE).getStringSet(fav,Collections.emptySet()));organizedClient=active;organizedVod=vodRows;organizedAt=vod==null?0:vod.optLong("savedAt");rebuildCategories();filter();busy(false);if("Activation".equals(screen)||"Home".equals(screen))showPage("Home");else if("TV".equals(screen)&&!tvBrowsing)renderApprovedTvLanding(tvLandingLevel);
                // Saved lists are reused until explicit Smart Organize/Refresh. No startup catalogue download.
                if(!data.optBoolean("allChannels",false))status.setText("Saved catalogue ready. Use Smart Organize once to include all channels.");
            });
        }catch(Exception e){runOnUiThread(()->{if(!isDestroyed()){busy(false);reloadSavedPortal();}});}});
    }
    private void refreshCachedLive(PortalClient cached){
        final String url=getPreferences(MODE_PRIVATE).getString("portal_url",""),mac=getPreferences(MODE_PRIVATE).getString(SAVED_MAC,"");
        worker.execute(()->{try{PortalClient fresh=new PortalClient(url,mac);fresh.enableCatalogueCache(this);if(!fresh.cacheIdentity().equals(cached.cacheIdentity()))return;List<PortalClient.Channel> rows=fresh.connect();Map<PortalClient.Channel,Integer> index=new IdentityHashMap<>();for(PortalClient.Channel c:rows){int mask=TamilPackages.mask(c,fresh.genres.getOrDefault(c.genre,""));if(mask!=0)index.put(c,mask);}if(index.isEmpty())return;saveLiveCatalogue(fresh,rows,index,fresh.genres);
            runOnUiThread(()->{if(isDestroyed()||client!=cached||requestBusy||selected!=null||movieBrowse!=null||"Shows".equals(screen)||"Movies".equals(screen))return;cached.genres.clear();cached.genres.putAll(fresh.genres);channels.clear();channels.addAll(rows);packageIndex=index;rebuildCategories();filter();if("TV".equals(screen)&&!tvBrowsing)renderApprovedTvLanding(tvLandingLevel);});
        }catch(Exception ignored){}});
    }
    private void reloadSavedPortal(){
        if(!connect.isEnabled())return;
        String url=getPreferences(MODE_PRIVATE).getString("portal_url","");
        String m=getPreferences(MODE_PRIVATE).getString(SAVED_MAC,"");
        if(url.isEmpty()||!validMac(m)){status.setText("Select or add your assigned MAC ID using the front menu.");return;}
        final String savedUrl=url,savedMac=m;
        acceptNetworkNotice(()->{portal.setText(savedUrl);mac.setText(savedMac);connectPortal(savedUrl,savedMac);});
    }
    private void connectPortal(String url,String m){if(player!=null)player.stop();busy(true);status.setText("Connecting to authorized portal…");client=null;organizedClient=null;organizedVod=Collections.emptyMap();organizedAt=0;packageIndex=Collections.emptyMap();selected=null;guideButton.setEnabled(false);channels.clear();favourites.clear();hiddenGenres.clear();favouriteScope="";rebuildCategories();filter();
        worker.execute(()->{try{PortalClient candidate=new PortalClient(url,m);candidate.enableCatalogueCache(this);List<PortalClient.Channel> result=candidate.connect(stage->runOnUiThread(()->{if(!isDestroyed()&&requestBusy&&client==null)status.setText(stage);}));String scope=scope(url,candidate.mac);runOnUiThread(()->{if(!isDestroyed()&&requestBusy&&client==null)status.setText("Organizing channel packages…");});Map<PortalClient.Channel,Integer> index=new IdentityHashMap<>();for(PortalClient.Channel item:result){if(Thread.currentThread().isInterrupted())return;int mask=TamilPackages.mask(item,candidate.genres.getOrDefault(item.genre,""));if(mask!=0)index.put(item,mask);}if(index.isEmpty())throw new java.io.IOException("Provider returned no matching channels");saveLiveCatalogue(candidate,result,index,candidate.genres);runOnUiThread(()->{if(isDestroyed())return;try{client=candidate;packageIndex=index;channels.addAll(result);
            favouriteScope=scope;favourites.addAll(getPreferences(MODE_PRIVATE).getStringSet(scope,Collections.emptySet()));
            getPreferences(MODE_PRIVATE).edit().putString("portal_url",url).apply();rebuildCategories();filter();
            boolean auto=startupPending&&foreground&&("TV".equals(screen)||"Activation".equals(screen))&&!tvBrowsing;startupPending=false;
            status.setText("");busy(false);if(auto){if(getPreferences(MODE_PRIVATE).getBoolean(AUTO_MOVIES,false)){requestedMovieGroup="tamil";showPage("Movies");}else{if("Activation".equals(screen)||"Home".equals(screen))showPage("Home");autoStartTamil();}}else if("TV".equals(screen)&&tvBrowsing){filter();}else if("Movies".equals(screen)){showPage("Movies");}else if("Shows".equals(screen)){showPage("Shows");}else if("Favorite".equals(screen)){showPage("Favorite");}else if("Home".equals(screen)||"Activation".equals(screen))showPage("Home");else showPage("TV");}catch(RuntimeException e){android.util.Log.e("JBStreamPro","Connection UI error: "+e.getClass().getSimpleName());startupPending=false;busy(false);status.setText("Dashboard setup failed ("+e.getClass().getSimpleName()+"). Open Settings and reload the saved portal.");}});}catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;startupPending=false;busy(false);if(television&&("TV".equals(screen)||"Home".equals(screen)||"Activation".equals(screen))){showPage("Activation");}fail(e);});}});
    }
    private void autoStartTamil(){
        PortalClient.Channel first=null,last=null;String remembered=getPreferences(MODE_PRIVATE).getString("last_tamil_"+favouriteScope,"");
        for(PortalClient.Channel c:channels){if(hiddenGenres.contains(c.genre)||!matchesSearch(c,"tamil"))continue;if(first==null)first=c;if(key(c).equals(remembered)){last=c;break;}}
        PortalClient.Channel chosen=last!=null?last:first;
        if(chosen==null){showPage("TV");status.setText("No Tamil TV channel found. Choose a category to watch.");return;}
        showPage("TV");openTvBrowse("Tamil");resolve(chosen,true);
    }
    private void resolve(PortalClient.Channel channel){resolve(channel,false);}
    private void resolve(PortalClient.Channel channel,boolean autoFullscreen){PortalClient active=client;if(active==null||requestBusy||!tvBrowsing)return;final int request=++tvRequest;busy(true);status.setText("Opening channel…");worker.execute(()->{try{String url=active.resolve(channel);runOnUiThread(()->{if(isDestroyed())return;busy(false);if(client!=active||request!=tvRequest||!tvBrowsing||(!"TV".equals(screen)&&!"Favorite".equals(screen)))return;selected=channel;guideButton.setEnabled(true);if(!foreground)return;if(matchesSearch(channel,"tamil")&&!favouriteScope.isEmpty())getPreferences(MODE_PRIVATE).edit().putString("last_tamil_"+favouriteScope,key(channel)).apply();startPlayback(url,channel.name,()->{int playingIndex=filtered.indexOf(channel);if(playingIndex>=0){list.setSelection(playingIndex);if(channelGrid!=null)channelGrid.setSelection(playingIndex);}if(player!=null&&httpPlaybackAccepted&&!liveDialogOpen()){if(autoFullscreen)openStartupFullscreen();else if(television&&!previewLayout())openTvFullscreen();}});});}catch(Exception e){runOnUiThread(()->{if(isDestroyed())return;busy(false);if(request==tvRequest&&tvBrowsing)fail(e);});}});}
    private void fail(Exception e){String message=e instanceof java.io.IOException?e.getMessage():"Unsupported portal response or invalid configuration.";if(message==null||message.contains("http://")||message.contains("https://"))message="Connection failed. Check the approved endpoint and account.";final String safe=message;runOnUiThread(()->{if(isDestroyed())return;status.setText(safe);busy(false);});}
    private void startPlayback(String url,String name){startPlayback(url,name,()->{});}
    private void startPlayback(String url,String name,Runnable after){
        Runnable local=()->{if(!foreground||isDestroyed())return;playStream(url,name);after.run();};
        Runnable choose=()->{
            if(!"mpv".equals(engineMode())||previewLayout()&&tvBrowsing&&("TV".equals(screen)||"Favorite".equals(screen))){local.run();return;}
            new android.app.AlertDialog.Builder(this).setTitle("Open in MPV?").setMessage("External MPV must be installed. The temporary stream link is shared directly with MPV; its own history may retain it. Continue only when your provider permits external playback.").setNegativeButton("Cancel",null).setNeutralButton("Use ExoPlayer",(d,w)->local.run()).setPositiveButton("Open MPV",(d,w)->{
                if(!foreground||isDestroyed())return;
                try{android.content.Intent i=new android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(android.net.Uri.parse(url),"video/any").setPackage("is.xyz.mpv");if(player!=null)player.stop();if(liveFullscreenDialog!=null)liveFullscreenDialog.dismiss();startActivity(i);status.setText("External MPV opened.");}
                catch(android.content.ActivityNotFoundException e){status.setText("Install official mpv-android or choose ExoPlayer in Settings.");}
            }).show();
        };
        if(url.regionMatches(true,0,"http://",0,7)&&!httpPlaybackAccepted){acceptNetworkNotice(choose);return;}
        choose.run();
    }
    private void playStream(String url,String name){try{preparePlayback(url,name);}catch(RuntimeException e){releasePlayback();status.setText("Playback could not start. Select another channel or retry.");}catch(OutOfMemoryError e){artworkCache.evictAll();releasePlayback();status.setText("Device memory low. Please retry playback.");}}
    private void preparePlayback(String url,String name){playbackDetails="Engine: Media3 ExoPlayer\nPreparing…";labPlaybackStart=android.os.SystemClock.elapsedRealtime();labBufferStart=0;labReady=false;IntelligenceLab.event("playback","prepare","");IntelligenceLab.memory();if(("TV".equals(screen)||"Favorite".equals(screen))&&tvBrowsing){video.setVisibility(View.VISIBLE);if(tvPreviewName!=null){tvPreviewName.setText(name);tvPreviewInfo.setText("Live channel • OK for fullscreen • EPG for programme guide");tvPreviewPlaceholder.setVisibility(View.GONE);}video.setUseController(!previewLayout());fullscreenButton.setVisibility(View.VISIBLE);guideButton.setVisibility(selected!=null?View.VISIBLE:View.GONE);}if(player==null){player=new ExoPlayer.Builder(this).setLoadControl(new DefaultLoadControl.Builder().setBufferDurationsMs(8000,22000,1000,2000).setTargetBufferBytes(24*1024*1024).setPrioritizeTimeOverSizeThresholds(false).build()).setMediaSourceFactory(new DefaultMediaSourceFactory(this).setLoadErrorHandlingPolicy(new DefaultLoadErrorHandlingPolicy(3){@Override public long getRetryDelayMsFor(LoadErrorHandlingPolicy.LoadErrorInfo info){int code=streamHttpStatus(info.exception);if(code==401||code==403||code==429||info.errorCount>3)return C.TIME_UNSET;return super.getRetryDelayMsFor(info);}})).build();player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setPreferredAudioLanguages("ta","tam").build());video.setPlayer(player);player.addListener(new Player.Listener(){
            @Override public void onPlayerError(PlaybackException e){IntelligenceLab.event("playback","player_error","code="+e.errorCode+";name="+IntelligenceLab.codec(e.getErrorCodeName()));int code=streamHttpStatus(e);String message=code==401||code==403?"Provider denied stream access (HTTP "+code+"). Choose another authorized channel or contact provider.":code==429?"Provider rate limit. Stop and retry later.":code>0?"Playback HTTP "+code:"Playback failed: "+e.getErrorCodeName();playbackDetails=message;status.setText(message);if(movieDialog!=null||liveDialogOpen())Toast.makeText(MainActivity.this,message,Toast.LENGTH_LONG).show();}
            @Override public void onPlaybackStateChanged(int state){
                long now=android.os.SystemClock.elapsedRealtime();
                IntelligenceLab.event("playback","state","value="+state);
                if(state==Player.STATE_BUFFERING&&labBufferStart==0)labBufferStart=now;
                else if(state==Player.STATE_READY){if(!labReady){labReady=true;IntelligenceLab.event("playback","ready","startup_ms="+Math.max(0,now-labPlaybackStart));}if(labBufferStart>0){IntelligenceLab.event("playback","buffer_end","duration_ms="+(now-labBufferStart));labBufferStart=0;}}
            }
            @Override public void onRenderedFirstFrame(){long first=android.os.SystemClock.elapsedRealtime()-labPlaybackStart;IntelligenceLab.event("playback","first_frame","ms="+first);playbackDetails+="\nFirst video frame: "+first+" ms after prepare";}
            @Override public void onTracksChanged(androidx.media3.common.Tracks tracks){
                StringBuilder detail=new StringBuilder("Engine: Media3 ExoPlayer\n");for(Tracks.Group group:tracks.getGroups())for(int i=0;i<group.length;i++)if(group.isTrackSelected(i)){Format f=group.getTrackFormat(i);if(group.getType()==C.TRACK_TYPE_VIDEO)detail.append("Video: ").append(f.sampleMimeType).append(" • ").append(f.width>0?f.width+" × "+f.height:"unknown resolution").append(f.frameRate>0?" • "+f.frameRate+" fps":"").append("\n");if(group.getType()==C.TRACK_TYPE_AUDIO)detail.append("Audio: ").append(f.sampleMimeType).append(" • ").append(f.language==null?"language unknown":f.language).append(f.channelCount>0?" • "+f.channelCount+" channels":"").append("\n");}playbackDetails=detail.toString();
                if(!IntelligenceLab.active())return;
                for(androidx.media3.common.Tracks.Group group:tracks.getGroups())for(int i=0;i<group.length;i++)if(group.isTrackSelected(i)){androidx.media3.common.Format f=group.getTrackFormat(i);IntelligenceLab.event("playback","selected_track","mime="+IntelligenceLab.codec(f.sampleMimeType)+";codecs="+IntelligenceLab.codec(f.codecs)+";width="+f.width+";height="+f.height+";bitrate="+f.bitrate+";channels="+f.channelCount+";sample_rate="+f.sampleRate);}
            }
        });} player.setMediaItem(MediaItem.fromUri(url));player.prepare();player.play();status.setText("Playing: "+name);if(!liveDialogOpen()){if(previewLayout()&&tvBrowsing)list.requestFocus();else video.requestFocus();}}
    private void releasePlayback(){if(player!=null){ExoPlayer old=player;player=null;try{video.setPlayer(null);old.release();}catch(RuntimeException ignored){}}}
    @Override public void onTrimMemory(int level){super.onTrimMemory(level);if(level>=android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW){artworkCache.evictAll();}else{artworkCache.trimToSize(artworkCache.maxSize()/2);}}
    private void resumeSavedStartup(){
        if(!foreground||introPending||welcomeIntro!=null||isFinishing()||isDestroyed())return;
        if(movieBrowse!=null&&movieBrowse.loaded==0&&!movieBrowse.failed)loadMoreMovies(movieBrowse);
        if(client==null&&!requestBusy&&httpPlaybackAccepted&&getPreferences(MODE_PRIVATE).contains(SAVED_MAC)&&
           (television?!tvLaunchAttempted:!phoneLaunchAttempted)){
            if(television)tvLaunchAttempted=true;else phoneLaunchAttempted=true;
            startupPending=false;openCachedStartup();
        }
    }
    @Override protected void onStart(){
        super.onStart();foreground=true;
        if(introPending){
            introPending=false;
            welcomeIntro=new WelcomeIntro(this);
            welcomeIntro.setOnDismissListener(d->{welcomeIntro=null;resumeSavedStartup();});
            try{welcomeIntro.show();}catch(RuntimeException e){welcomeIntro=null;resumeSavedStartup();}
        }else resumeSavedStartup();
    }
    @Override protected void onStop(){foreground=false;startupPending=false;if(welcomeIntro!=null)welcomeIntro.dismiss();if(startupDialog!=null)startupDialog.dismiss();if(liveFullscreenDialog!=null)liveFullscreenDialog.dismiss();if(movieDialog!=null)movieDialog.dismiss();releasePlayback();artworkCache.trimToSize(artworkCache.maxSize()/2);video.setVisibility(View.GONE);guideButton.setVisibility(View.GONE);fullscreenButton.setVisibility(View.GONE);super.onStop();}
    @Override protected void onDestroy(){if(catalogueCancel!=null)catalogueCancel.set(true);if(catalogueProgress!=null)catalogueProgress.dismiss();releasePlayback();worker.shutdownNow();artworkWorker.shutdownNow();artworkPending.clear();artworkFailures.clear();artworkCache.evictAll();super.onDestroy();}
}
