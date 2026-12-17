package com.jb.streampro;

import android.app.Activity;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.content.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import androidx.media3.ui.PlayerView;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import com.jb.streampro.ShowReport.Result;

/** Separate, local-only launcher. No remote control, credentials in reports or live TV browsing. */
public final class ShowQaActivity extends Activity {
    private static final int BG=0xff0c1119, CARD=0xff171f2b, LINE=0xff38475c, INK=0xfff3f6fa,
            MUTED=0xffbdc9da, GREEN=0xff73e6bc, GOLD=0xffffd399, SAVE=481;
    private final ExecutorService serial=Executors.newSingleThreadExecutor();
    private TextView stage,now,totals,last,notice;
    private EditText endpoint,account;
    private CheckBox all,consent;
    private LinearLayout setup,progress,export;
    private Button start,resume,stop;
    private PlayerView video;
    private ScrollView scroll;
    private File report;
    private volatile Run run;
    private boolean visible;
    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private GradientDrawable tile(int color,int line){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(14));
        if(line!=0)d.setStroke(dp(1),line);return d;
    }
    private <T extends View> T put(LinearLayout parent,T item,int top){
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);p.topMargin=dp(top);parent.addView(item,p);return item;
    }
    private LinearLayout box(LinearLayout parent){
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16),dp(16),dp(16),dp(16));panel.setBackground(tile(CARD,0));return put(parent,panel,14);
    }
    private TextView label(LinearLayout parent,String str,int size,int color,int gap){
        TextView t=new TextView(this);t.setText(str);t.setTextColor(color);t.setTextSize(size);
        t.setLineSpacing(0,1.1f);if(size>=18)t.setTypeface(Typeface.DEFAULT_BOLD);
        return put(parent,t,gap);
    }
    private EditText field(String hint,boolean hide){
        EditText e=new EditText(this);e.setHint(hint);e.setSingleLine();e.setSaveEnabled(false);
        e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS|
                (hide?InputType.TYPE_TEXT_VARIATION_PASSWORD:InputType.TYPE_TEXT_VARIATION_URI));
        e.setTextColor(INK);e.setHintTextColor(MUTED);e.setTextSize(15);e.setBackground(tile(BG,LINE));
        e.setMinHeight(dp(49));e.setPadding(dp(12),dp(9),dp(12),dp(9));return put(setup,e,7);
    }
    private Button choice(LinearLayout section,String text,boolean primary,Runnable action){
        Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextSize(16);
        b.setTypeface(Typeface.DEFAULT_BOLD);b.setMinHeight(dp(49));b.setOnClickListener(v->action.run());
        Runnable style=()->{b.setTextColor(primary?BG:INK);b.setBackground(tile(primary?GREEN:BG,b.hasFocus()?GOLD:LINE));};
        b.setOnFocusChangeListener((v,f)->style.run());style.run();return put(section,b,12);
    }
    private CheckBox check(String title,boolean checked){
        CheckBox c=new CheckBox(this);c.setText(title);c.setTextColor(INK);c.setTextSize(15);c.setChecked(checked);
        c.setButtonTintList(android.content.res.ColorStateList.valueOf(GREEN));c.setMinHeight(dp(44));return put(setup,c,8);
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        scroll=new ScrollView(this);scroll.setBackgroundColor(BG);scroll.setFillViewport(true);
        scroll.setOnApplyWindowInsetsListener((v,i)->{
            v.setPadding(i.getSystemWindowInsetLeft(),i.getSystemWindowInsetTop(),i.getSystemWindowInsetRight(),i.getSystemWindowInsetBottom());return i;
        });
        LinearLayout page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(18),dp(18),dp(18),dp(32));scroll.addView(page);setContentView(scroll);
        label(page,"JB Shows QA 0.9.3",26,INK,0);
        notice=label(page,"Test Tamil TV shows on this device. Super Singer runs first.",15,MUTED,6);
        progress=box(page);progress.setVisibility(View.GONE);
        stage=label(progress,"",14,GREEN,0);now=label(progress,"",18,INK,6);
        totals=label(progress,"",15,INK,8);
        video=new PlayerView(this);video.setUseController(false);video.setFocusable(false);
        video.setKeepContentOnPlayerReset(false);video.setVisibility(View.GONE);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(156));lp.topMargin=dp(10);progress.addView(video,lp);
        last=label(progress,"",14,GOLD,8);last.setTextIsSelectable(true);
        stop=choice(progress,"Pause and keep results",false,this::pauseRun);
        export=box(page);
        label(export,"Episode report",18,INK,0);
        label(export,"Includes show titles, test times and playback errors. Review before sharing.",13,MUTED,4);
        choice(export,"Share CSV",true,()->exportReport(true));
        choice(export,"Save CSV to device",false,()->exportReport(false));
        String old=getPreferences(MODE_PRIVATE).getString("lastReport","");
        if(old.matches("shows-[0-9a-f]{64}\\.log"))report=new File(getFilesDir(),old);
        export.setVisibility(report!=null&&report.isFile()?View.VISIBLE:View.GONE);
        setup=box(page);
        label(setup,"Provider portal",15,INK,0);
        endpoint=field("Authorized portal address",false);endpoint.setText(MainActivity.DEFAULT_PORTAL);
        label(setup,"Provider-assigned MAC",15,INK,14);account=field("XX:XX:XX:XX:XX:XX",true);
        label(setup,"Use your own authorized account. These fields stay in memory while the app is open.",13,MUTED,8);
        all=check("Include every season and episode",true);
        label(setup,"Starts with the newest episode of each show. Turn this off to stop after that pass. Muted previews use data. A full run can take hours. Keep the app open on Wi-Fi.",14,MUTED,2);
        consent=check("I have permission to test this account and accept the network risk.",false);
        label(setup,"HTTP can expose account details and media links. Use HTTPS if supported.",13,GOLD,2);
        choice(setup,"Test Super Singer S12 E08",true,()->startRun(false,true));
        label(setup,"This checks only S12 E08. It leaves your full catalogue test untouched.",13,MUTED,4);
        resume=choice(setup,"Resume saved test",false,()->startRun(true,false));
        resume.setVisibility(getPreferences(MODE_PRIVATE).contains("fullTest")?View.VISIBLE:View.GONE);
        start=choice(setup,"Start playback test",true,()->startRun(false,false));
        if(resume.getVisibility()==View.VISIBLE)start.setText("Start new test");
    }
    private void startRun(boolean resumeExisting,boolean single){
        if(run!=null||!visible)return;
        if(!consent.isChecked()){message("Review the network notice and tick the authorization box.");return;}
        String url=endpoint.getText().toString().trim();
        PortalClient client;
        try{client=new PortalClient(url,account.getText().toString().trim());}
        catch(Exception e){message("Check the portal address and the assigned MAC.");return;}
        File target=new File(getFilesDir(),"shows-"+ShowReport.hash(url+"|"+client.mac+(single?"|single":""))+".log");
        if(resumeExisting&&!target.exists()){message("No saved test for this profile. Start a new test.");return;}
        if(!single&&!resumeExisting&&target.exists()&&target.length()>0&&!replaceConfirmed){
            replaceConfirmed=true;start.setText("Replace previous results and start");
            message("A new test replaces the saved report for this profile. Save it first or use Resume.");return;
        }
        replaceConfirmed=false;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        android.view.inputmethod.InputMethodManager keyboard=(android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
        if(keyboard!=null)keyboard.hideSoftInputFromWindow(account.getWindowToken(),0);
        notice.setText("Muted playback • Keep this app visible. Leaving pauses the test.");
        setup.setVisibility(View.GONE);export.setVisibility(View.GONE);progress.setVisibility(View.VISIBLE);
        stage.setText("Connecting");now.setText("Checking your profile…");totals.setText("");last.setText("");
        video.setVisibility(View.VISIBLE);stop.setVisibility(View.VISIBLE);stop.setEnabled(true);
        stop.setText("Pause and keep results");stop.requestFocus();scroll.scrollTo(0,0);
        run=new Run(client,target,resumeExisting,all.isChecked(),single);serial.execute(run);
    }
    private boolean replaceConfirmed;
    private void message(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();notice.setText(s);}
    private void pauseRun(){
        Run current=run;
        if(current!=null){stop.setEnabled(false);stop.setText("Pausing…");current.cancel();}
    }
    private void exportReport(boolean share){
        if(run!=null||report==null||!report.isFile())return;
        if(!share){
            Intent save=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("text/csv").addCategory(Intent.CATEGORY_OPENABLE);
            save.putExtra(Intent.EXTRA_TITLE,"JB-Shows-QA.csv");
            try{startActivityForResult(save,SAVE);}catch(Exception e){message("Use Share CSV on this device.");}
            return;
        }
        File source=report;
        serial.execute(()->{
            try{
                File dir=new File(getCacheDir(),"catalogue_share");
                if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException();
                File f=new File(dir,"JB-Shows-QA.csv");
                try(OutputStream dst=new BufferedOutputStream(new FileOutputStream(f))){ShowReport.export(source,dst);}
                runOnUiThread(()->{
                    if(!visible||isDestroyed()||run!=null)return;
                    try{
                        android.net.Uri uri=androidx.core.content.FileProvider.getUriForFile(this,getPackageName()+".catalogue",f);
                        Intent send=new Intent(Intent.ACTION_SEND).setType("text/csv").putExtra(Intent.EXTRA_STREAM,uri);
                        send.setClipData(ClipData.newRawUri("Shows report",uri));send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        startActivity(Intent.createChooser(send,"Share episode report"));
                    }catch(Exception e){message("Use Save CSV instead.");}
                });
            }catch(Exception e){runOnUiThread(()->message("Could not prepare report."));}
        });
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=SAVE||result!=RESULT_OK||data==null||data.getData()==null||report==null)return;
        File source=report;
        serial.execute(()->{
            try(OutputStream dst=getContentResolver().openOutputStream(data.getData(),"wt")){
                if(dst==null)throw new IOException();
                ShowReport.export(source,new BufferedOutputStream(dst));runOnUiThread(()->message("Report saved."));
            }catch(Exception e){runOnUiThread(()->message("Could not save. Try Share CSV."));}
        });
    }
    @Override protected void onStart(){super.onStart();visible=true;}
    @Override protected void onStop(){visible=false;pauseRun();super.onStop();}
    @Override protected void onDestroy(){pauseRun();serial.shutdownNow();super.onDestroy();}
    @Override public void onBackPressed(){if(run!=null)pauseRun();else super.onBackPressed();}


    private final class Run implements Runnable, ShowAudit.Feed, ShowAudit.Listener {
        private final PortalClient portal;
        private final File target;
        private final boolean continueTest,complete,single;
        private volatile boolean stopped;
        private volatile Thread background;
        private volatile ShowProbe active;
        private ShowReport log;
        private long nextRead,nextAttempt;
        private String phaseName="";
        private int skipped=0;
        Run(PortalClient portal,File target,boolean resumeRun,boolean every,boolean single){
            this.portal=portal;this.target=target;continueTest=resumeRun;complete=every;this.single=single;
        }
        private void update(Runnable change){
            runOnUiThread(()->{if(run==this&&!isDestroyed()&&!stopped)change.run();});
        }
        void cancel(){
            stopped=true;Thread t=background;if(t!=null)t.interrupt();
            ShowProbe current=active;if(current!=null)current.cancel();
        }
        @Override public void check()throws InterruptedException{
            if(stopped||Thread.currentThread().isInterrupted())throw new InterruptedException();
        }
        private void waitUntil(long when)throws InterruptedException{
            check();long ms=when-SystemClock.elapsedRealtime();if(ms>0)Thread.sleep(ms);check();
        }
        @Override public Map<String,String> categories()throws Exception{
            check();return portal.movieCategories();
        }
        @Override public PortalClient.ShowPage load(String cat,String parent,String season,int page)throws Exception{
            waitUntil(nextRead);nextRead=SystemClock.elapsedRealtime()+850;
            return portal.shows(cat,parent,season,"",page);
        }
        @Override public void announce(String phase,int index,int total,String title){
            phaseName=phase+(total>0?"   ·   "+index+" / "+total:"");
            String text=phaseName;
            update(()->{stage.setText(text);now.setText(ShowReport.clean(title));});
        }
        private String counts(){
            return log==null?"":log.passed+" played   ·   "+log.failed+" failed   ·   "+log.issues+" issues";
        }
        private void display(String recent){
            String snapshot=counts();update(()->{totals.setText(snapshot);last.setText(recent);});
        }
        @Override public void problem(String title,String season,String reason)throws Exception{
            check();log.add("",title,season,"",new Result("catalogue",reason));
            display(ShowReport.clean(title)+"   ·   "+reason.replace('_',' '));
        }
        @Override public void test(ShowAudit.Pick pick)throws Exception{
            check();
            if(log.has(pick.key())){skipped++;return;}
            String label=ShowReport.clean(pick.show)+"\n"+ShowReport.clean(pick.episode.name);
            update(()->now.setText(label));
            waitUntil(Math.max(nextRead,nextAttempt));
            long began=SystemClock.elapsedRealtime();
            nextAttempt=began+3000;
            Result result;
            String link=null;
            try{
                link=portal.resolveShow(pick.category,pick.showId,pick.seasonId,pick.episode,pick.number,true);
                result=null;
            }catch(Exception e){
                check();
                result=new Result(portal.lastLookupStage,ShowReport.failure(e));
                result.http=portal.lastHttpStatus;
                if(e instanceof PortalClient.EpisodeLookupFailure)result.detail=(PortalClient.EpisodeLookupFailure)e;
            }
            if(link!=null){
                check();
                nextAttempt=began+15000;
                ShowProbe probe=new ShowProbe(video);active=probe;
                try{
                    check();result=probe.play(link);
                }catch(TimeoutException e){result=new Result("playback","PLAYER_TIMEOUT");}
                catch(ExecutionException e){result=new Result("playback","PLAYER_ERROR");}
                finally{active=null;}
            }
            check();
            if(result==null)result=new Result("resolve","NO_PLAYBACK_LINK");
            if("CANCELLED".equals(result.reason))throw new InterruptedException();
            result.mode=portal.lastLookupMode;
            log.add(pick.key(),pick.show,pick.season,pick.episode.name,result);
            String details=result.stage+" • "+result.reason+(result.http>0?" • HTTP "+result.http:"");
            if(!result.mode.isEmpty())details+=" • "+result.mode;
            if(result.detail!=null){
                PortalClient.EpisodeLookupFailure d=result.detail;
                details+="\nFiles "+d.fileRecords+" • Episode references "+(d.seriesReferences+d.episodeReferences)
                        +" • Conflicts "+d.conflicts+" • Commands "+d.commands;
            }
            if(result.passed())details+=" • "+result.advanced+" ms video";
            display(ShowReport.clean(pick.episode.name)+"\n"+details);
            if(ShowReport.terminal(result.reason))throw new Halt(result.reason);
        }
        @Override public void run(){
            String status="Test paused",message="Resume to continue with the remaining episodes.";
            background=Thread.currentThread();
            try{
                check();
                portal.connectShowsOnly(s->update(()->now.setText(s)));
                check();
                log=new ShowReport(target,continueTest);
                SharedPreferences.Editor pref=getPreferences(MODE_PRIVATE).edit().putString("lastReport",target.getName());
                if(!single)pref.putString("fullTest",target.getName());
                pref.apply();
                log.add("","","","",new Result("run",single?"CHECK_S12_E08":(continueTest?"RESUME_":"START_")+(complete?"ALL":"LATEST")));
                display("");
                ShowAudit scanner=new ShowAudit(this,this);
                int found=single?scanner.superSingerCheck():scanner.run(complete);
                check();
                status=found==0?"No eligible shows":log.issues>0?"Finished with coverage gaps":"Test finished";
                message=found+" eligible shows. "+(skipped>0?skipped+" previously tested episodes skipped. ":"")
                        +(log.issues>0?"See catalogue issues in the report.":"Share the report to review the results.");
                if(single){
                    status="Super Singer • S12 E08";
                    message=found==0?"Episode not located.":log.passed>0?"Video started and advanced.":"The episode did not start. See the result below.";
                }
                log.add("","","","",new Result("run",found==0?(single?"NOT_LOCATED":"NO_SHOWS"):log.issues>0?"PARTIAL":"FINISHED"));
            }catch(InterruptedException e){stopped=true;}
            catch(Exception e){
                if(!stopped){
                    String reason=e instanceof Halt?e.getMessage():ShowReport.failure(e);
                    status="Test stopped";
                    message=reason.replace('_',' ')+". "+("ACCESS_DENIED".equals(reason)?"Check your provider access.":
                        "RATE_LIMIT".equals(reason)?"Wait before resuming.":"Check your connection and profile.");
                    try{if(log!=null)log.add("","","","",new Result("run",reason));}catch(IOException ignored){}
                }
            }finally{
                background=null;
                Thread.interrupted();
                if(stopped){
                    status="Test paused";message="Resume to continue with the remaining episodes.";
                    try{if(log!=null)log.add("","","","",new Result("run","PAUSED"));}catch(IOException ignored){}
                }
                final String end=status,summary=message,counters=counts();
                runOnUiThread(()->{
                    if(run!=this||isDestroyed())return;
                    run=null;getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                    video.setVisibility(View.GONE);stop.setVisibility(View.GONE);
                    if(log!=null&&target.isFile())report=target;
                    boolean available=report!=null&&report.isFile();
                    export.setVisibility(available?View.VISIBLE:View.GONE);setup.setVisibility(View.VISIBLE);
                    boolean full=getPreferences(MODE_PRIVATE).contains("fullTest");
                    resume.setVisibility(full?View.VISIBLE:View.GONE);start.setText(full?"Start new test":"Start playback test");
                    notice.setText("Tamil TV shows only. Your results stay on this device.");
                    stage.setText(end);now.setText(summary);totals.setText(counters);scroll.scrollTo(0,0);
                });
            }
        }
    }
    private static final class Halt extends IOException{Halt(String code){super(code);}}
}
