package com.jb.streampro;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.InputType;
import android.view.WindowManager;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.*;

/** Foreground, user-started QA session. No shell, remote installation or arbitrary remote input. */
public final class PhoneDiagnosticActivity extends Activity {
    private static final String REPO = "johndevslk-debug/JB-Stream-Pro-Diagnostics";
    private static final String API = "https://api.github.com/repos/" + REPO;
    private static final long SESSION_MS = 5 * 60_000L;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private Future<?> task;
    private volatile int generation;
    private TextView status;
    private EditText url, mac, issue, token;
    private Button local, remote, stop, share;
    private PlayerView video;
    private ExoPlayer player;
    private StringBuilder report = new StringBuilder();
    private long began, bufferStart, bufferMs;
    private int buffers;
    private boolean ready, active, testing;
    private Session session;
    private QaPairingService.Slot pairing;
    private boolean foreground,uploading,codeCopied;
    private final Runnable pairingTick=new Runnable(){@Override public void run(){observePairing();}};
    private String mode="LIVE";
    private Spinner testMode;

    static final class Session {
        final String key, secret, portal, mac;
        final int issue;
        final long expiry;
        Session(String key,String secret,String portal,String mac,int issue) {
            this.key=key; this.secret=secret; this.portal=portal; this.mac=mac;
            this.issue=issue; this.expiry=SystemClock.elapsedRealtime()+SESSION_MS;
        }
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        ScrollView scroll=new ScrollView(this);
        LinearLayout root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setBackgroundColor(0xff101820); scroll.setFillViewport(true);
        int pad=(int)(20*getResources().getDisplayMetrics().density);
        root.setPadding(pad,pad*2,pad,pad); scroll.addView(root); setContentView(scroll);
        TextView title=new TextView(this); title.setText("JB Stream Pro • Device QA"); title.setTextSize(26); title.setTextColor(0xffffffff); root.addView(title);
        TextView info=new TextView(this); info.setText("Test your authorized subscription. Remote QA waits for one LIVE, CATALOGUE or VOD request for five minutes, even when you switch apps. Return here to run the received test. Stop the session here or from the Android notification."); info.setTextColor(0xffe4edf5); info.setTextSize(17); root.addView(info);
        SharedPreferences prefs=getSharedPreferences("MainActivity",MODE_PRIVATE);
        url=field(root,"Authorized portal URL",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        url.setText(prefs.getString("portal_url",""));
        mac=field(root,"Provider-assigned MAC",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        mac.setText(prefs.getString("portal_mac",""));
        testMode=new Spinner(this); testMode.setBackgroundColor(0xfff5f8fb); testMode.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"LIVE","CATALOGUE","VOD"}){
            @Override public android.view.View getView(int position,android.view.View convert,android.view.ViewGroup parent){android.view.View v=super.getView(position,convert,parent);if(v instanceof TextView)((TextView)v).setTextColor(0xff101820);return v;}
            @Override public android.view.View getDropDownView(int position,android.view.View convert,android.view.ViewGroup parent){android.view.View v=super.getDropDownView(position,convert,parent);v.setBackgroundColor(0xfff5f8fb);if(v instanceof TextView)((TextView)v).setTextColor(0xff101820);return v;}
        }); root.addView(testMode);
        local=button(root,"Run selected local test");
        TextView pairInfo=new TextView(this);pairInfo.setText("Private QA mailbox: "+REPO+"\nEnter the issue number and a fine-grained token restricted to that repository (Issues read/write only). Token stays in memory for this session.");pairInfo.setTextColor(0xffe4edf5); pairInfo.setTextSize(17); root.addView(pairInfo);
        issue=field(root,"Private issue number",InputType.TYPE_CLASS_NUMBER);
        issue.setText("1"); token=field(root,"GitHub fine-grained token",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        remote=button(root,"Start remote QA session"); stop=button(root,"Stop session");share=button(root,"Share sanitized report");
        stop.setEnabled(false);share.setEnabled(false);
        video=new PlayerView(this); root.addView(video,new LinearLayout.LayoutParams(-1,(int)(210*getResources().getDisplayMetrics().density)));
        status=new TextView(this);status.setTextIsSelectable(true); status.setTextColor(0xffffffff); status.setTextSize(19); status.setPadding(12,16,12,16); status.setBackgroundColor(0xff263849);status.setText("Not connected.");root.addView(status,root.indexOfChild(video));
        local.setOnClickListener(v->confirm(false));remote.setOnClickListener(v->confirm(true));stop.setOnClickListener(v->cancel("Session stopped."));
        share.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,report.toString());startActivity(Intent.createChooser(i,"Share diagnostic report"));});
        QaPairingService.Slot existing=QaPairingService.peek();
        if(existing!=null&&"FAILED".equals(existing.phase)){status.setText(existing.detail);QaPairingService.dismiss(this,existing);}
        else if(existing!=null&&!"CLAIMED".equals(existing.phase))attachPairing(existing);
    }
    private EditText field(LinearLayout root,String hint,int kind){EditText e=new EditText(this);TextView label=new TextView(this); label.setText(hint); label.setTextColor(0xffffffff); label.setTextSize(17); root.addView(label); e.setHint(hint); e.setTextColor(0xff101820); e.setHintTextColor(0xff52606d); e.setBackgroundColor(0xfff5f8fb); e.setTextSize(18); e.setPadding(16,12,16,12); e.setMinHeight((int)(56*getResources().getDisplayMetrics().density));e.setInputType(kind);e.setSingleLine(true);e.setSaveEnabled(false);root.addView(e);return e;}
    private Button button(LinearLayout root,String title){Button b=new Button(this);b.setText(title); b.setTextColor(0xff101820); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xffb9e5ff)); b.setTextSize(16); b.setMinHeight((int)(56*getResources().getDisplayMetrics().density));root.addView(b);return b;}
    private void confirm(boolean useRemote) {
        if(active)return;
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        url.setVisibility(android.view.View.VISIBLE);mac.setVisibility(android.view.View.VISIBLE);token.setVisibility(android.view.View.VISIBLE);
        String u=url.getText().toString().trim(),m=mac.getText().toString().trim();
        if(u.isEmpty()||!m.matches("(?i)([0-9a-f]{2}:){5}[0-9a-f]{2}")){status.setText("Configure an authorized portal and assigned MAC first."); Toast.makeText(this,"Enter portal URL and assigned MAC first",Toast.LENGTH_LONG).show();return;}
        new AlertDialog.Builder(this).setTitle(useRemote?"Authorize one remote diagnostic test?":"Run local test?")
          .setMessage("Only test an account you are authorized to use. The app connects using your local profile. The report contains only timing, playback, error categories and memory metrics. No portal address, MAC, token, channel name or stream URL is shared. "+(useRemote?"Remote QA ends after one test or five minutes waiting. While switched away, only the approved mailbox sync stays active; the test starts when you return. You can stop from the notification or this screen.":""))
          .setNegativeButton("Cancel",null).setPositiveButton("Authorize",(d,w)->{if(useRemote)pair(u,m);else{mode=testMode.getSelectedItem().toString();begin();startTest(generation,u,m);}}).show();
    }
    private void begin(){generation++;active=true;testing=false;uploading=false;report=new StringBuilder();local.setEnabled(false);remote.setEnabled(false);stop.setEnabled(true);share.setEnabled(false);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}
    private void pair(String u,String m){
        final int number;
        try{number=Integer.parseInt(issue.getText().toString());if(number<=0)throw new NumberFormatException();}catch(Exception e){status.setText("Enter the private issue number."); Toast.makeText(this,"Enter issue number",Toast.LENGTH_LONG).show();return;}
        String secret=token.getText().toString().trim();
        if(!secret.startsWith("github_pat_")||secret.length()>512){status.setText("Enter a fine-grained GitHub token, not a classic token."); Toast.makeText(this,"Paste your fine-grained token",Toast.LENGTH_LONG).show();return;}
        token.setText("");
        url.setVisibility(android.view.View.GONE); mac.setVisibility(android.view.View.GONE); token.setVisibility(android.view.View.GONE);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        byte[] bytes=new byte[12];new SecureRandom().nextBytes(bytes);
        StringBuilder nonce=new StringBuilder();for(byte b:bytes)nonce.append(String.format(Locale.ROOT,"%02x",b&255));
        try{QaPairingService.Slot slot=QaPairingService.launch(this,new Session(nonce.toString(),secret,u,m,number));attachPairing(slot);}
        catch(RuntimeException e){status.setText("Could not start QA connection. Return to Device QA and try again.");end();}
    }
    private void attachPairing(QaPairingService.Slot slot){
        pairing=slot;codeCopied=false;begin();
        url.setVisibility(android.view.View.GONE);mac.setVisibility(android.view.View.GONE);token.setVisibility(android.view.View.GONE);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        status.setText("Checking private mailbox…");
        ui.removeCallbacks(pairingTick);ui.post(pairingTick);
    }
    private void observePairing(){
        QaPairingService.Slot slot=pairing;
        if(slot==null||!active)return;
        if(QaPairingService.peek()!=slot||"FAILED".equals(slot.phase)){cancel(slot.detail);return;}
        if(!testing&&!uploading){
            if("CHECKING".equals(slot.phase))status.setText("Checking private mailbox…");
            else if("WAITING".equals(slot.phase)||"READY".equals(slot.phase)){
                status.setText(("READY".equals(slot.phase)?"Request received. Return to this screen to run the authorized test.":"Waiting for one test request. You may switch apps.")+"\nPrivate issue #"+slot.issue+"\nSession code: "+slot.key+"\nTell ChatGPT this code (never the token).");
                if(foreground&&!codeCopied){codeCopied=true;((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(android.content.ClipData.newPlainText("QA session code",slot.key));}
                if(foreground&&"READY".equals(slot.phase)){
                    Session accepted=QaPairingService.claim(slot);
                    if(accepted!=null){session=accepted;mode=slot.mode;startTest(generation,session.portal,session.mac);}
                }
            }
        }
        ui.postDelayed(pairingTick,500);
    }
    static void verifyPrivate(Session s)throws Exception{
        JSONObject repo=api(s,"",null);
        if(!repo.optBoolean("private",false)||!REPO.equalsIgnoreCase(repo.optString("full_name")))throw new IOException("private repo required");
    }
    static JSONObject api(Session s,String path,JSONObject body)throws Exception{
        HttpURLConnection c=(HttpURLConnection)new URL(API+path).openConnection();
        c.setInstanceFollowRedirects(false);c.setConnectTimeout(8000);c.setReadTimeout(8000);
        c.setRequestProperty("Authorization","Bearer "+s.secret);
        c.setRequestProperty("Accept","application/vnd.github+json");
        c.setRequestProperty("X-GitHub-Api-Version","2022-11-28");
        try{
            if(body!=null){c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");try(OutputStream out=c.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}}
            int code=c.getResponseCode();
            if(code!=200&&code!=201)throw new IOException("Mailbox HTTP status");
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();
            try(InputStream in=c.getInputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){bytes.write(b,0,n);if(bytes.size()>1_000_000)throw new IOException("Mailbox response too large");}}
            return new JSONObject(bytes.toString("UTF-8"));
        }finally{c.disconnect();}
    }
    private void append(String text){report.append(text).append('\n');status.setText(report.toString());}
    private void startTest(int g,String u,String m){
        if(g!=generation||!active||testing)return;
        testing=true;ready=false;buffers=0;bufferMs=0;bufferStart=0;began=SystemClock.elapsedRealtime();
        append("JB Device QA | Android API "+Build.VERSION.SDK_INT);
        if(session!=null)append("Session: "+session.key);
        final String selectedMode=mode; append("Test: "+selectedMode);
        task=worker.submit(()->{String stage="configuration";try{
            PortalClient p=new PortalClient(u,m);
            stage="portal connection";List<PortalClient.Channel> channels=p.connect(msg->{if(g!=generation||Thread.currentThread().isInterrupted())throw new CancellationException();});
            if(g!=generation)return;
            ui.post(()->{if(g==generation&&active&&testing){append("Channels: "+channels.size());append("TV genres: "+p.genres.size());append("Connect ms: "+(SystemClock.elapsedRealtime()-began));}});
            if(!"LIVE".equals(selectedMode)){
                stage="VOD categories"; Map<String,String> categories=p.movieCategories();
                ui.post(()->{if(g==generation&&active&&testing)append("VOD categories including All: "+categories.size());});
                stage="Selected Tamil VOD first page";
                String category=null;
                for(Map.Entry<String,String> entry:categories.entrySet()){
                    String label=entry.getValue().toLowerCase(Locale.ROOT);
                    if("*".equals(entry.getKey())||TamilPackages.sportLabel(label)||(!label.contains("tamil")&&!label.contains("தமிழ்"))||label.contains("serial")||label.contains("series")||label.contains("show"))continue;
                    if(category==null||label.contains("4k"))category=entry.getKey();if(label.contains("4k"))break;
                }
                if(category==null)throw new IOException("No selected Tamil movie category");
                PortalClient.MoviePage page=p.movies(category,"",1,true);
                ui.post(()->{if(g==generation&&active&&testing){append("VOD raw first page: "+page.rawCount);append("Movie rows: "+page.rows.size());append("Reported total: "+page.total);append("Added dates available: "+page.hasAddedDates);}});
                if("CATALOGUE".equals(selectedMode)){ui.post(()->{if(g==generation&&active&&testing)finish(g);});return;}
                stage="VOD stream resolution"; PortalClient.Movie movie=null;
                for(PortalClient.Movie x:page.rows)if(!x.command.isEmpty()&&!"null".equals(x.command)){movie=x;break;}
                if(movie==null)throw new IOException("No playable movie on first page");
                String vodLink=p.resolveMovie(movie);ui.post(()->{if(g==generation&&active&&testing)play(g,vodLink);});return;
            }
            if(channels.isEmpty())throw new IOException("No channels");
            stage="stream resolution";PortalClient.Channel selected=channels.get(0);
            for(PortalClient.Channel x:channels)if(x.language.toLowerCase(Locale.ROOT).contains("tamil")||p.genres.getOrDefault(x.genre,"").toLowerCase(Locale.ROOT).contains("tamil")){selected=x;break;}
            if(g!=generation)return;
            String link=p.resolve(selected);
            ui.post(()->{if(g==generation&&active&&testing)play(g,link);});
        }catch(Exception e){String step=stage,kind=category(e);ui.post(()->{if(g==generation&&active&&testing){append("Failed: "+step+" / "+kind);finish(g);}});}});
        ui.postDelayed(()->{if(g==generation&&active&&testing){append("Test timed out.");finish(g);}},120_000);
    }
    private static String category(Exception e){
        String m=e.getMessage();
        if(m!=null){if(m.startsWith("No selected Tamil movie category"))return "No matching Tamil VOD category";if(m.startsWith("Portal denied"))return "HTTP 401 or 403";if(m.startsWith("HTTP 404"))return "HTTP 404";if(m.startsWith("No authorized session"))return "No authorized session";if(m.startsWith("Portal returned non-JSON"))return "Non-JSON response";}
        if(e instanceof java.net.SocketTimeoutException)return "Timeout";
        if(e instanceof java.net.UnknownHostException)return "DNS failure";
        if(e instanceof CancellationException)return "Cancelled";
        return e instanceof IOException?"I/O error":"Unexpected error";
    }
    private void play(int g,String link){
        if(!foreground){append("Playback test requires the Device QA screen. Start another test when ready.");finish(g);return;}
        try{
            player=new ExoPlayer.Builder(this).build();video.setPlayer(player);
            player.addListener(new Player.Listener(){
                @Override public void onPlaybackStateChanged(int s){if(g!=generation||!active||!testing)return;long now=SystemClock.elapsedRealtime();if(s==Player.STATE_BUFFERING){buffers++;if(bufferStart==0)bufferStart=now;}else if(bufferStart!=0){bufferMs+=now-bufferStart;bufferStart=0;}if(s==Player.STATE_READY&&!ready){ready=true;append("First ready: "+(now-began)+" ms");}}
                @Override public void onPlayerError(PlaybackException e){if(g==generation&&active&&testing){append("Playback error code: "+e.errorCode);finish(g);}}
                @Override public void onVideoSizeChanged(VideoSize s){if(g==generation&&active&&testing)append("Video: "+s.width+" x "+s.height);}
            });
            player.setMediaItem(MediaItem.fromUri(link));player.prepare();player.play();
            ui.postDelayed(()->{if(g==generation&&active&&testing)finish(g);},30_000);
        }catch(Exception e){append("Player setup failed: "+category(e));finish(g);}
    }
    private void releasePlayer(){if(player!=null){ExoPlayer old=player;player=null;video.setPlayer(null);old.release();}}
    private void finish(int g){
        if(g!=generation||!active||!testing)return;
        testing=false;
        if(task!=null)task.cancel(true);
        if(player!=null){append("Playback position ms: "+player.getCurrentPosition());append("Buffer events: "+buffers);append("Buffer ms: "+(bufferMs+(bufferStart==0?0:SystemClock.elapsedRealtime()-bufferStart)));releasePlayer();}
        if(!"CATALOGUE".equals(mode))append("Reached ready: "+ready);
        append("Heap used MB: "+((Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory())/1048576));
        final Session s=session;session=null;
        if(s==null){end();return;}uploading=true;
        final String result=report.toString();
        status.setText(result+"\nUploading to private issue…");
        task=worker.submit(()->{
            boolean sent=false;
            try{if(g==generation&&!Thread.currentThread().isInterrupted()){verifyPrivate(s);if(g==generation&&!Thread.currentThread().isInterrupted()){api(s,"/issues/"+s.issue+"/comments",new JSONObject().put("body",result));sent=true;}}}catch(Exception ignored){}
            final boolean ok=sent;
            ui.post(()->{if(g==generation&&active){status.setText(result+(ok?"\nReport uploaded to private issue.":"\nUpload failed; share report manually."));end();}});
        });
    }
    private void end(){uploading=false;ui.removeCallbacks(pairingTick);if(pairing!=null){QaPairingService.dismiss(this,pairing);pairing=null;}getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE); url.setVisibility(android.view.View.VISIBLE); mac.setVisibility(android.view.View.VISIBLE); token.setVisibility(android.view.View.VISIBLE); generation++;active=false;testing=false;session=null;getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);local.setEnabled(true);remote.setEnabled(true);stop.setEnabled(false);share.setEnabled(report.length()>0); if(report.length()>0){url.setVisibility(android.view.View.GONE);mac.setVisibility(android.view.View.GONE);token.setVisibility(android.view.View.GONE);getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);}}
    private void cancel(String reason){generation++;active=false;testing=false;session=null;if(task!=null)task.cancel(true);releasePlayer();status.setText(reason);end();}
    @Override protected void onResume(){super.onResume();foreground=true;if(pairing!=null){ui.removeCallbacks(pairingTick);ui.post(pairingTick);}}
    @Override protected void onPause(){foreground=false;super.onPause();}
    @Override protected void onStop(){if(active&&testing&&player!=null){append("Playback test stopped when Device QA left the screen.");finish(generation);}else if(active&&pairing==null&&!testing&&!uploading)cancel("Local session ended.");super.onStop();}
    @Override protected void onDestroy(){
        // A waiting or received-but-unclaimed request survives Activity recreation.
        if(active&&(pairing==null||testing||uploading||"CLAIMED".equals(pairing.phase)))cancel("Session ended.");
        ui.removeCallbacksAndMessages(null);worker.shutdownNow();super.onDestroy();
    }
}
