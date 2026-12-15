package com.jb.inspector;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.content.Intent;
import android.media.MediaCodecList;
import android.net.Uri;
import android.text.InputType;
import android.view.WindowManager;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.analytics.AnalyticsListener;
import androidx.media3.exoplayer.source.LoadEventInfo;
import androidx.media3.exoplayer.source.MediaLoadData;
import androidx.media3.ui.PlayerView;
import androidx.media3.datasource.HttpDataSource;
import org.videolan.libvlc.LibVLC;
import org.videolan.libvlc.Media;
import org.videolan.libvlc.MediaPlayer;
import org.videolan.libvlc.util.VLCVideoLayout;
import org.json.*;
import java.io.*;
import java.net.URI;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

@UnstableApi
public class StreamActivity extends Activity {
    Handler h=new Handler(Looper.getMainLooper());
    EditText direct,keyword,index,page; Spinner sample,length,engine; CheckBox clear; TextView status; Button start,seekBack,seekAhead,stop,save,nextAudio,saveAll,auto;
    PlayerView video; ExoPlayer player; VLCVideoLayout vlcView; LibVLC libVlc; MediaPlayer vlc; int engineChoice=0; boolean compare=false; String compareId="",compareSampleId="";
    JSONObject report=new JSONObject(); JSONArray history=new JSONArray(); int testSeconds=60; boolean stability=false; long resolveStarted;
    AtomicBoolean cancel=new AtomicBoolean(); boolean busy=false,closed=false;
    long started,readyAt,bufferAt,bufferMs,bytes,drops,seekAt,seekTarget; int stalls; boolean firstFrame; long seekBufferMs; int seekStalls; boolean bufferingForSeek;
    boolean suite=false; int suitePos=0; int lastHttpStatus=0; boolean playingWindow=false;
    final int[][] plan={{5,1,2},{5,2,2},{4,1,3},{4,2,3},{4,3,3},{1,2,3},{2,2,3}};
    String suiteId="";
    final Runnable tick=new Runnable(){public void run(){if(!busy||!playingWindow)return;long elapsed=(SystemClock.elapsedRealtime()-started)/1000;status.setText((suite?"Auto "+(suitePos+1)+"/"+plan.length+" · ":"")+"Playback "+elapsed+" / "+testSeconds+" s · non-seek stalls "+stalls);h.postDelayed(this,1000);}};
    final Runnable timeout=()->finishTest("sample time limit reached");
    static void put(JSONObject o,String k,Object v){try{o.put(k,v);}catch(JSONException ignored){}}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        ScrollView scroll=new ScrollView(this);LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(24,24,24,24);scroll.addView(root);setContentView(scroll);
        TextView title=new TextView(this);title.setText("JB Multi-Engine Stream Intelligence 5.0");title.setTextSize(24);root.addView(title);
        TextView note=new TextView(this);note.setText("Select a sample and engine. Compare mode plays the selected sample first in ExoPlayer then VLC, one at a time, with a fresh authorized link. A changed catalog ID or failed first test stops comparison. AUTO TEST retains the ExoPlayer-only suite. Stay on this screen; Wi-Fi recommended.");root.addView(note);
        sample=new Spinner(this);sample.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Tamil live channel sample","Tamil movie sample","Tamil episode sample","Direct authorized stream URL","Tamil 4K movie category","Uninterrupted Tamil live stability","Targeted Tamil movie (keyword)"}));root.addView(sample);
        engine=new Spinner(this);engine.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"ExoPlayer (Media3)","VLC (libVLC)","Compare ExoPlayer then VLC"}));root.addView(engine);
        TextView mag=new TextView(this);mag.setText("MAG profile: automatic detection of model reported for your assigned portal profile; no device identity switching.");root.addView(mag);TextView licenses=new TextView(this);licenses.setText("Open-source components: Media3 (Apache 2.0); LibVLC (LGPL). Source: https://code.videolan.org/videolan/vlc-android and https://code.videolan.org/videolan/vlc. VLC event metrics differ from ExoPlayer.");root.addView(licenses);
        keyword=new EditText(this);keyword.setSingleLine(true);keyword.setHint("Optional channel/title/category keyword; required for targeted movie");root.addView(keyword);
        index=new EditText(this);index.setSingleLine(true);index.setInputType(InputType.TYPE_CLASS_NUMBER);index.setText("1");index.setHint("Matching sample number (1–100)");root.addView(index);
        page=new EditText(this);page.setSingleLine(true);page.setInputType(InputType.TYPE_CLASS_NUMBER);page.setText("1");page.setHint("VOD page (1–100; one page per category)");root.addView(page);
        length=new Spinner(this);length.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"60 seconds","120 seconds","180 seconds","30 seconds"}));root.addView(length);
        direct=new EditText(this);direct.setHint("Direct stream URL (only for direct mode)");direct.setSingleLine(true);direct.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);direct.setSaveEnabled(false);root.addView(direct);
        clear=new CheckBox(this);clear.setText("Allow HTTP streams (not encrypted)");clear.setChecked(getIntent().getBooleanExtra("http",false));root.addView(clear);
        video=new PlayerView(this);video.setUseController(false);root.addView(video,new LinearLayout.LayoutParams(-1,(int)(200*getResources().getDisplayMetrics().density)));vlcView=new VLCVideoLayout(this);root.addView(vlcView,new LinearLayout.LayoutParams(-1,(int)(200*getResources().getDisplayMetrics().density)));vlcView.setVisibility(android.view.View.GONE);
        start=button(root,"START ONE SAMPLE");seekBack=button(root,"TEST REWIND 10s");seekAhead=button(root,"TEST FORWARD 30s");stop=button(root,"STOP & SAVE SAMPLE");save=button(root,"EXPORT STREAM REPORT JSON");
        auto=button(root,"AUTO TEST — 7 SAMPLES");nextAudio=button(root,"TEST NEXT SUPPORTED AUDIO TRACK");saveAll=button(root,"EXPORT ALL STREAM SAMPLES");
        status=new TextView(this);root.addView(status);status.setText("Ready. Portal samples use the assigned profile from the previous screen.");
        start.setOnClickListener(v->begin());stop.setOnClickListener(v->{suite=false;compare=false;h.removeCallbacksAndMessages(null);if(busy)finishTest("user stopped");else{status.setText("Suite stopped. Export saved samples.");controls(false);}});auto.setOnClickListener(v->new android.app.AlertDialog.Builder(this).setTitle("Automatic stream diagnostics").setMessage("Runs about eight and a half minutes of media playback, plus link resolution, one stream at a time. May use substantial data. Stop at any time. Export all samples afterward.").setNegativeButton("Cancel",null).setPositiveButton("Run",(d,w)->{if(busy||suite||AuditService.running)return;compare=false;engine.setSelection(0);suite=true;suitePos=0;suiteId=java.util.UUID.randomUUID().toString();nextSuite();}).show());seekBack.setOnClickListener(v->seek(-10000));seekAhead.setOnClickListener(v->seek(30000));
        save.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"jb_stream_intelligence_v50.json");startActivityForResult(i,77);});
        nextAudio.setOnClickListener(v->switchAudio());saveAll.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"jb_multi_engine_samples_v50.json");startActivityForResult(i,78);});
        try(FileInputStream in=new FileInputStream(new File(getFilesDir(),"stream-history.json"))){ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1)b.write(buf,0,n);history=new JSONArray(b.toString("UTF-8"));}catch(Exception ignored){}
        controls(false);
    }
    Button button(LinearLayout root,String text){Button b=new Button(this);b.setText(text);root.addView(b);return b;}
    void controls(boolean active){start.setEnabled(!active&&!suite&&!compare);auto.setEnabled(!active&&!suite&&!compare);stop.setEnabled(active||suite||compare);seekBack.setEnabled(active&&!stability&&!suite&&!compare&&engineChoice==0);seekAhead.setEnabled(active&&!stability&&!suite&&!compare&&engineChoice==0);nextAudio.setEnabled(active&&!stability&&!suite&&!compare&&engineChoice==0);save.setEnabled(!active&&!suite&&!compare&&report.has("result"));saveAll.setEnabled(!active&&!suite&&!compare&&history.length()>0);engine.setEnabled(!active&&!suite&&!compare);sample.setEnabled(!active&&!suite&&!compare);keyword.setEnabled(!active&&!suite&&!compare);index.setEnabled(!active&&!suite&&!compare);page.setEnabled(!active&&!suite&&!compare);length.setEnabled(!active&&!suite&&!compare);clear.setEnabled(!active&&!suite&&!compare);direct.setEnabled(!active&&!suite&&!compare);}
    void nextSuite(){if(!suite||closed)return;if(suitePos>=plan.length){suite=false;status.setText("Automatic suite complete. Export all stream samples.");controls(false);return;}int[] p=plan[suitePos];sample.setSelection(p[0]);index.setText(String.valueOf(p[1]));page.setText("1");keyword.setText("");length.setSelection(p[2]);begin();}
    void begin(){
        if(busy||AuditService.running){compare=false;suite=false;status.setText("Stop the catalog scan first.");controls(false);return;}
        if(!compare){engineChoice=engine.getSelectedItemPosition();if(engineChoice==2){compare=true;compareId=java.util.UUID.randomUUID().toString();compareSampleId="";engineChoice=0;}}
        final int kind=sample.getSelectedItemPosition();final String entered=direct.getText().toString().trim();final boolean allow=clear.isChecked();final String query=keyword.getText().toString().trim().toLowerCase(Locale.ROOT);final int pick,p;try{pick=Integer.parseInt(index.getText().toString());p=Integer.parseInt(page.getText().toString());if(pick<1||pick>100||p<1||p>100)throw new Exception();}catch(Exception e){compare=false;status.setText("Enter sample number and VOD page between 1 and 100.");controls(false);return;}if(kind==6&&query.isEmpty()){compare=false;status.setText("Enter a title or format keyword, for example HEVC, Atmos, HDR or Dolby.");controls(false);return;}stability=kind==5;testSeconds=new int[]{60,120,180,30}[length.getSelectedItemPosition()];if(stability&&testSeconds<120)testSeconds=120;resolveStarted=SystemClock.elapsedRealtime();
        final AtomicBoolean job=new AtomicBoolean();cancel=job;busy=true;report=new JSONObject();put(report,"format_version",50);if(compare)put(report,"comparison_id",compareId);if(suite){put(report,"suite_id",suiteId);put(report,"suite_sample_number",suitePos+1);put(report,"suite_total",plan.length);}put(report,"timestamp_ms",System.currentTimeMillis());put(report,"sample_type",new String[]{"live","movie","episode","direct","4k_category","live_stability","targeted_movie"}[kind]);put(report,"engine",engineChoice==0?"Media3 1.5.1":"libVLC 3.6.5");put(report,"mag_model_mode","reported_assigned_profile");put(report,"android_sdk",android.os.Build.VERSION.SDK_INT);put(report,"test_seconds",testSeconds);put(report,"sample_index",pick);put(report,"vod_page",p);put(report,"uninterrupted_test",stability);
        lastHttpStatus=0;playingWindow=false;readyAt=bufferAt=bufferMs=bytes=drops=seekAt=seekTarget=0;stalls=0;seekStalls=0;seekBufferMs=0;bufferingForSeek=false;firstFrame=false;
        controls(true);status.setText((suite?"Auto "+(suitePos+1)+"/"+plan.length+" · ":"")+"Resolving authorized sample…");
        new Thread(()->{
            try{
                JSONObject selected=new JSONObject();String url=kind==3?entered:resolveSample(kind,allow,job,query,pick,p,selected);
                URI u=new URI(url);String scheme=u.getScheme();
                if(u.getHost()==null||u.getUserInfo()!=null||!("https".equalsIgnoreCase(scheme)||(allow&&"http".equalsIgnoreCase(scheme))))throw new IOException("Unsupported stream");
                String path=u.getPath()==null?"":u.getPath().toLowerCase(Locale.ROOT);
                if("https".equalsIgnoreCase(scheme)||"http".equalsIgnoreCase(scheme)){
                    final String hint=path.endsWith(".m3u8")?"HLS":path.endsWith(".mpd")?"DASH":path.endsWith(".mp4")?"MP4":path.endsWith(".mkv")?"Matroska":path.endsWith(".ts")?"MPEG-TS":"unknown";
                    h.post(()->{if(!closed&&busy&&cancel==job&&!job.get()){put(report,"resolve_ms",SystemClock.elapsedRealtime()-resolveStarted);put(report,"sample_metadata",selected);if(compare&&kind!=3){String sid=selected.optString("id","");if(engineChoice==0)compareSampleId=sid;else if(sid.isEmpty()||!sid.equals(compareSampleId)){compare=false;finishTest("Catalog changed: comparison sample ID differs");return;}}put(report,"transport_scheme",scheme);put(report,"url_extension_hint",hint);play(url);}});
                }
            }catch(Exception ex){h.post(()->{if(!closed&&busy&&cancel==job&&!job.get()){put(report,"resolve_error_type",ex.getClass().getSimpleName());if(ex instanceof InspectorActivity.Collector.End){String msg=ex.getMessage();if(msg!=null&&(msg.contains("HTTP 401")||msg.contains("HTTP 403")||msg.contains("HTTP 429"))){suite=false;compare=false;}}finishTest(ex instanceof InspectorActivity.Collector.End?ex.getMessage():"No matching authorized sample or resolution failed. Change keyword/sample/page or use direct URL.");}});}
        },"jb-resolve").start();
    }
    String resolveSample(int kind,boolean allow,AtomicBoolean job,String query,int pick,int pageNumber,JSONObject selected)throws Exception{
        String endpoint=getIntent().getStringExtra("url"),mac=getIntent().getStringExtra("mac");
        InspectorActivity.Collector c=new InspectorActivity.Collector(endpoint,mac,40,allow,job,s->{});
        c.wifiOnly=getIntent().getBooleanExtra("wifi",true);c.context=this;
        Object hs=c.request("stb","handshake","&token=",false);
        if(!(hs instanceof JSONObject))throw new IOException();
        c.token=((JSONObject)hs).optString("token","");if(c.token.isEmpty()||c.token.indexOf('\n')>=0||c.token.indexOf('\r')>=0)throw new IOException();
        try{
            Object profile=c.request("stb","get_profile","",false);String model="unknown";if(profile instanceof JSONObject){JSONObject p=(JSONObject)profile;for(String key:new String[]{"stb_type","stb_model","model","device_model"}){String v=p.optString(key,"").trim().toUpperCase(Locale.ROOT);if(v.matches("MAG[0-9]{3,4}[A-Z0-9._-]{0,12}")){model=v;break;}}}put(selected,"reported_mag_model",model);
            String command="",type=(kind==0||kind==5)?"itv":"vod";int matches=0;boolean live=kind==0||kind==5;
            if(live){
                HashSet<String> ids=new HashSet<>();JSONArray g=InspectorActivity.Collector.rows(c.request("itv","get_genres","",false));
                for(int i=0;g!=null&&i<g.length();i++){JSONObject x=g.optJSONObject(i);if(x!=null&&InspectorActivity.Collector.tamil(x))ids.add(InspectorActivity.Collector.id(x,"id"));}
                JSONArray a=InspectorActivity.Collector.rows(c.request("itv","get_all_channels","",false));
                for(int i=0;a!=null&&i<a.length();i++){JSONObject x=a.optJSONObject(i);if(x==null)continue;String gid=InspectorActivity.Collector.id(x,"tv_genre_id","genre_id");if((!gid.isEmpty()&&ids.contains(gid))||InspectorActivity.Collector.tamil(x)||x.optString("language","").matches("(?i)ta|tam|tamil|தமிழ்")){if(!matchesKeyword(x,"",query)||cmd(x).isEmpty())continue;if(++matches==pick){command=cmd(x);describe(selected,x,"");break;}}}
            }else{
                JSONArray cats=InspectorActivity.Collector.rows(c.request("vod","get_categories","",false));
                for(int i=0;cats!=null&&i<cats.length()&&command.isEmpty();i++){
                    JSONObject cat=cats.optJSONObject(i);if(cat==null||!InspectorActivity.Collector.tamil(cat))continue;
                    String cid=InspectorActivity.Collector.id(cat,"id");if(cid.isEmpty()||cid.equals("0"))continue;
                    String label=cat.optString("title",cat.optString("name","")).toLowerCase(Locale.ROOT);
                    boolean show=label.contains("series")||label.contains("show")||label.contains("serial");
                    if((kind==2)!=show)continue;if(kind==4&&!label.contains("4k")&&!label.contains("uhd")&&!label.contains("2160"))continue;
                    JSONArray rows=InspectorActivity.Collector.rows(c.request("vod","get_ordered_list",params(cid,"0","0","0")+"&p="+pageNumber,false));
                    for(int j=0;rows!=null&&j<rows.length()&&command.isEmpty();j++){
                        JSONObject row=rows.optJSONObject(j);if(row==null)continue;
                        if(kind!=2&&!InspectorActivity.Collector.series(row)){if(matchesKeyword(row,label,query)&&!cmd(row).isEmpty()&&++matches==pick){command=cmd(row);describe(selected,row,cid);}continue;}
                        if(kind!=2||!InspectorActivity.Collector.series(row)||!matchesKeyword(row,label,query)||++matches!=pick)continue;describe(selected,row,cid);
                        String mid=InspectorActivity.Collector.id(row,"id","movie_id");if(mid.isEmpty()||mid.equals("0"))continue;
                        JSONArray seasons=InspectorActivity.Collector.rows(c.request("vod","get_ordered_list",params(cid,mid,"0","0"),false));
                        JSONObject season=seasons==null?null:seasons.optJSONObject(0);if(season==null)continue;
                        String sid=InspectorActivity.Collector.id(season,"season_id","id");if(sid.isEmpty()||sid.equals("0"))continue;
                        JSONArray eps=InspectorActivity.Collector.rows(c.request("vod","get_ordered_list",params(cid,mid,sid,"0"),false));
                        JSONObject ep=eps==null?null:eps.optJSONObject(0);if(ep==null)continue;
                        String eid=InspectorActivity.Collector.id(ep,"episode_id","id");if(eid.isEmpty()||eid.equals("0"))continue;
                        Object detail=c.request("vod","get_ordered_list",params(cid,mid,sid,eid),false);
                        JSONArray files=InspectorActivity.Collector.rows(detail);
                        // Only use an unambiguous playable file from the exact episode response.
                        if(files!=null&&files.length()==1&&files.optJSONObject(0)!=null)command=cmd(files.optJSONObject(0));
                        else if(detail instanceof JSONObject&&files==null)command=cmd((JSONObject)detail);
                        if(command.isEmpty())throw new IOException("Exact episode has no unambiguous file");
                    }
                }
            }
            if(command.isEmpty())throw new IOException();
            Object link=c.request(type,"create_link","&cmd="+InspectorActivity.Collector.enc(command),false);
            if(!(link instanceof JSONObject))throw new IOException();String url=cmd((JSONObject)link);
            if(url.startsWith("ffmpeg "))url=url.substring(7).trim();else if(url.startsWith("ffrt "))url=url.substring(5).trim();
            if(url.isEmpty())throw new IOException();return url;
        }finally{c.token=null;}
    }
    static boolean matchesKeyword(JSONObject row,String category,String query){if(query.isEmpty())return true;String text=category+" "+row.optString("name")+" "+row.optString("title")+" "+row.optString("description")+" "+row.optString("audio_language")+" "+row.optString("quality");return text.toLowerCase(Locale.ROOT).contains(query);}
    static void describe(JSONObject selected,JSONObject row,String cid){put(selected,"id",InspectorActivity.Collector.id(row,"id","movie_id"));put(selected,"category_id",cid);put(selected,"title_hint",InspectorActivity.Collector.clean(row.optString("name",row.optString("title",""))));}
    static String params(String c,String m,String s,String e){return "&category="+c+"&movie_id="+m+"&season_id="+s+"&episode_id="+e+"&fav=0&hd=0&not_ended=0&sortby=added"+(!m.equals("0")?"&p=1":"");}
    static String cmd(JSONObject o){String s=o.optString("cmd",o.optString("command","")).trim();return s.equals("null")||s.equals("false")||s.equals("0")?"":s;}
    void play(String url){
        if(engineChoice==1){playVlc(url);return;}vlcView.setVisibility(android.view.View.GONE);video.setVisibility(android.view.View.VISIBLE);
        started=SystemClock.elapsedRealtime();playingWindow=true;player=new ExoPlayer.Builder(this).build();video.setPlayer(player);
        player.addListener(new Player.Listener(){
            @Override public void onPlaybackStateChanged(int state){
                long now=SystemClock.elapsedRealtime();
                if(state==Player.STATE_BUFFERING&&readyAt>0&&bufferAt==0){bufferAt=now;bufferingForSeek=seekAt>0;if(bufferingForSeek)seekStalls++;else stalls++;}
                if(state==Player.STATE_READY){if(readyAt==0){readyAt=now;put(report,"ready_ms",now-started);}if(bufferAt>0){if(bufferingForSeek)seekBufferMs+=now-bufferAt;else bufferMs+=now-bufferAt;bufferAt=0;}checkSeek();snapshot();status.setText(stability?"Uninterrupted stability test running; let it finish.":"Playing — use seek or audio buttons, then Stop & Save.");}
                if(state==Player.STATE_ENDED)finishTest("stream ended");
            }
            @Override public void onRenderedFirstFrame(){if(!firstFrame){firstFrame=true;put(report,"first_video_frame_ms",SystemClock.elapsedRealtime()-started);}}
            @Override public void onTracksChanged(Tracks tracks){snapshot();}
            @Override public void onPlayerError(PlaybackException e){put(report,"playback_error_code",e.errorCode);put(report,"playback_error_name",e.getErrorCodeName());int code=httpCode(e);if(code>0){lastHttpStatus=code;put(report,"fatal_http_status",code);}if(code==401||code==403||code==429){suite=false;compare=false;}finishTest("playback failed");}
            @Override public void onPositionDiscontinuity(Player.PositionInfo oldPos,Player.PositionInfo newPos,int reason){if(seekAt>0)h.postDelayed(()->checkSeek(),1000);}
        });
        player.addAnalyticsListener(new AnalyticsListener(){
            @Override public void onLoadCompleted(EventTime t,LoadEventInfo info,MediaLoadData data){bytes+=info.bytesLoaded;}
            @Override public void onLoadError(EventTime t,LoadEventInfo info,MediaLoadData data,IOException error,boolean wasCanceled){int code=httpCode(error);JSONArray events=report.optJSONArray("load_errors");if(events==null)events=new JSONArray();if(events.length()<50){JSONObject item=new JSONObject();put(item,"http_status",code>0?code:JSONObject.NULL);put(item,"data_type",data.dataType);put(item,"track_type",data.trackType);put(item,"elapsed_ms",SystemClock.elapsedRealtime()-started);put(item,"bytes_loaded",info.bytesLoaded);put(item,"canceled",wasCanceled);events.put(item);put(report,"load_errors",events);}if(code>0)lastHttpStatus=code;if(code==401||code==403||code==429){suite=false;compare=false;}}
            @Override public void onDroppedVideoFrames(EventTime t,int count,long elapsedMs){drops+=count;}
            @Override public void onVideoDecoderInitialized(EventTime t,String name,long initializedTimestampMs,long initializationDurationMs){put(report,"video_decoder",name);}
            @Override public void onAudioDecoderInitialized(EventTime t,String name,long initializedTimestampMs,long initializationDurationMs){put(report,"audio_decoder",name);}
        });
        player.setMediaItem(MediaItem.fromUri(Uri.parse(url)));player.prepare();player.play();h.postDelayed(timeout,testSeconds*1000L);h.postDelayed(tick,1000);
    }
    void playVlc(String url){
        started=SystemClock.elapsedRealtime();playingWindow=true;video.setVisibility(android.view.View.GONE);vlcView.setVisibility(android.view.View.VISIBLE);
        put(report,"metric_note","VLC Playing event and video output attachment are not measured first decoded frame. Unsupported metrics omitted.");
        try{
            libVlc=new LibVLC(this,new ArrayList<String>());vlc=new MediaPlayer(libVlc);final MediaPlayer current=vlc;
            vlc.attachViews(vlcView,null,false,false);
            vlc.setEventListener(e->{final int type=e.type;final float percent=type==MediaPlayer.Event.Buffering?e.getBuffering():0;h.post(()->{
                if(!busy||vlc!=current)return;long now=SystemClock.elapsedRealtime();
                if(type==MediaPlayer.Event.Playing){if(readyAt==0){readyAt=now;put(report,"playing_event_ms",now-started);}if(bufferAt>0){bufferMs+=now-bufferAt;bufferAt=0;}}
                if(type==MediaPlayer.Event.Buffering&&readyAt>0){if(percent<100&&bufferAt==0){bufferAt=now;stalls++;}else if(percent>=100&&bufferAt>0){bufferMs+=now-bufferAt;bufferAt=0;}}
                if(type==MediaPlayer.Event.Vout&&!report.has("video_output_event_ms"))put(report,"video_output_event_ms",now-started);
                if(type==MediaPlayer.Event.EncounteredError){put(report,"playback_error_name","VLC EncounteredError (HTTP status unavailable)");compare=false;finishTest("playback failed");}
                if(type==MediaPlayer.Event.EndReached)finishTest("stream ended");
            });});
            Media m=new Media(libVlc,Uri.parse(url));m.setHWDecoderEnabled(true,false);vlc.setMedia(m);m.release();vlc.play();
            h.postDelayed(timeout,testSeconds*1000L);h.postDelayed(tick,1000);
        }catch(Exception|LinkageError e){put(report,"playback_error_name",e.getClass().getSimpleName());compare=false;finishTest("VLC initialization failed");}
    }
    static int httpCode(Throwable e){for(int i=0;e!=null&&i<12;i++,e=e.getCause())if(e instanceof HttpDataSource.InvalidResponseCodeException)return ((HttpDataSource.InvalidResponseCodeException)e).responseCode;return -1;}
    void snapshot(){
        if(player==null)return;JSONArray tracks=new JSONArray();
        for(Tracks.Group g:player.getCurrentTracks().getGroups())for(int i=0;i<g.length;i++){
            Format f=g.getTrackFormat(i);JSONObject row=new JSONObject();
            put(row,"mime",f.sampleMimeType);put(row,"container_mime",f.containerMimeType);put(row,"codec",f.codecs);put(row,"language",f.language);put(row,"width",f.width);put(row,"height",f.height);put(row,"fps",f.frameRate);put(row,"bitrate",f.bitrate);put(row,"channels",f.channelCount);put(row,"sample_rate",f.sampleRate);put(row,"selected",g.isTrackSelected(i));put(row,"track_type",g.getType());put(row,"supported",g.isTrackSupported(i));
            if(f.colorInfo!=null){put(row,"color_transfer",f.colorInfo.colorTransfer);put(row,"color_space",f.colorInfo.colorSpace);put(row,"hdr_static_metadata_present",f.colorInfo.hdrStaticInfo!=null);}
            tracks.put(row);
        }
        if(tracks.length()>0)put(report,"tracks",tracks);put(report,"seekable",player.isCurrentMediaItemSeekable());put(report,"live",player.isCurrentMediaItemLive());long duration=player.getDuration();if(duration!=C.TIME_UNSET)put(report,"duration_ms",duration);
    }
    void switchAudio(){if(player==null||stability)return;ArrayList<TrackSelectionOverride> overrides=new ArrayList<>();int selected=-1;for(Tracks.Group g:player.getCurrentTracks().getGroups())if(g.getType()==C.TRACK_TYPE_AUDIO)for(int i=0;i<g.length;i++)if(g.isTrackSupported(i)){if(g.isTrackSelected(i))selected=overrides.size();overrides.add(new TrackSelectionOverride(g.getMediaTrackGroup(),i));}if(overrides.size()<2){status.setText("Only one supported audio track.");return;}int target=(selected+1)%overrides.size();player.setTrackSelectionParameters(player.getTrackSelectionParameters().buildUpon().setOverrideForType(overrides.get(target)).build());put(report,"audio_switch_requests",report.optInt("audio_switch_requests",0)+1);status.setText("Requested audio track "+(target+1)+" of "+overrides.size());}
    void seek(long offset){
        if(player==null||player.getPlaybackState()!=Player.STATE_READY||!player.isCurrentMediaItemSeekable()){status.setText("Not currently seekable.");put(report,"seek_attempt_unavailable",true);return;}
        if(seekAt!=0){status.setText("Previous seek still pending.");return;}
        long duration=player.getDuration(),current=player.getCurrentPosition();seekTarget=Math.max(0,current+offset);if(duration!=C.TIME_UNSET)seekTarget=Math.min(Math.max(0,duration-500),seekTarget);
        if(Math.abs(seekTarget-current)<1000){status.setText("Seek target too close to current position.");return;}
        seekAt=SystemClock.elapsedRealtime();player.seekTo(seekTarget);h.postDelayed(()->checkSeek(),1000);h.postDelayed(()->checkSeek(),5000);
    }
    void checkSeek(){
        if(player==null||seekAt==0)return;long elapsed=SystemClock.elapsedRealtime()-seekAt;
        boolean ok=player.getPlaybackState()==Player.STATE_READY&&Math.abs(player.getCurrentPosition()-seekTarget)<2500;
        if(!ok&&elapsed<4500)return;JSONArray list=report.optJSONArray("seek_tests");if(list==null)list=new JSONArray();JSONObject row=new JSONObject();put(row,"target_ms",seekTarget);put(row,"observed_ms",player.getCurrentPosition());put(row,"elapsed_ms",elapsed);put(row,"position_reached",ok);list.put(row);put(report,"seek_tests",list);seekAt=0;status.setText(ok?"Seek position reached (player-reported).":"Seek not confirmed.");
    }
    void finishTest(String reason){
        if(!busy)return;busy=false;cancel.set(true);h.removeCallbacksAndMessages(null);playingWindow=false;put(report,"completed_requested_window",reason.equals("sample time limit reached")&&readyAt>0&&(engineChoice==1||firstFrame));if(lastHttpStatus>0)put(report,"last_observed_http_status",lastHttpStatus);
        if(player!=null){snapshot();if(seekAt>0){put(report,"seek_pending_at_stop",true);seekAt=0;}if(bufferAt>0){if(bufferingForSeek)seekBufferMs+=SystemClock.elapsedRealtime()-bufferAt;else bufferMs+=SystemClock.elapsedRealtime()-bufferAt;}put(report,"sample_elapsed_ms",SystemClock.elapsedRealtime()-started);video.setPlayer(null);player.release();player=null;}
        if(vlc!=null){try{put(report,"seekable",vlc.isSeekable());long d=vlc.getLength();if(d>0)put(report,"duration_ms",d);put(report,"player_time_ms",vlc.getTime());}catch(Exception ignored){}if(bufferAt>0)bufferMs+=SystemClock.elapsedRealtime()-bufferAt;put(report,"sample_elapsed_ms",SystemClock.elapsedRealtime()-started);try{vlc.setEventListener(null);vlc.stop();vlc.detachViews();vlc.release();}catch(Exception ignored){}vlc=null;}if(libVlc!=null){try{libVlc.release();}catch(Exception ignored){}libVlc=null;}
        put(report,"buffer_events_after_ready_excluding_seek",stalls);put(report,"buffer_ms_after_ready_excluding_seek",bufferMs);put(report,"seek_buffer_events",seekStalls);put(report,"seek_buffer_ms",seekBufferMs);if(engineChoice==0){put(report,"completed_load_bytes",bytes);put(report,"dropped_frames",drops);}put(report,"result",reason);
        try(FileOutputStream out=new FileOutputStream(new File(getFilesDir(),"stream-report.json"))){out.write(report.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));}catch(Exception ignored){}
        history.put(report);if(history.length()>30){JSONArray trimmed=new JSONArray();for(int i=history.length()-30;i<history.length();i++)trimmed.put(history.opt(i));history=trimmed;}try(FileOutputStream out=new FileOutputStream(new File(getFilesDir(),"stream-history.json"))){out.write(history.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));}catch(Exception ignored){}
        status.setText(reason+" — export report. Ready: "+report.optLong("ready_ms",-1)+" ms, stalls: "+stalls);controls(false);if(suite){suitePos++;h.postDelayed(()->nextSuite(),1500);}else if(compare){if(engineChoice==0&&reason.equals("sample time limit reached")&&firstFrame){engineChoice=1;h.postDelayed(()->begin(),2000);}else{compare=false;status.setText("Comparison ended. Export all stream samples.");controls(false);}}
    }
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if((req!=77&&req!=78)||result!=RESULT_OK||data==null||data.getData()==null)return;try(OutputStream out=getContentResolver().openOutputStream(data.getData())){out.write((req==78?history.toString(2):report.toString(2)).getBytes(java.nio.charset.StandardCharsets.UTF_8));status.setText("Stream report exported.");}catch(Exception e){status.setText("Export failed.");}}
    @Override protected void onStop(){suite=false;compare=false;h.removeCallbacksAndMessages(null);finishTest("activity left foreground");controls(false);super.onStop();}
    @Override protected void onDestroy(){closed=true;h.removeCallbacksAndMessages(null);super.onDestroy();}
}
