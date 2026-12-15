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
import org.json.*;
import java.io.*;
import java.net.URI;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

@UnstableApi
public class StreamActivity extends Activity {
    Handler h=new Handler(Looper.getMainLooper());
    EditText direct; Spinner sample; CheckBox clear; TextView status; Button start,seekBack,seekAhead,stop,save;
    PlayerView video; ExoPlayer player;
    JSONObject report=new JSONObject();
    AtomicBoolean cancel=new AtomicBoolean(); boolean busy=false,closed=false;
    long started,readyAt,bufferAt,bufferMs,bytes,drops,seekAt,seekTarget; int stalls; boolean firstFrame;
    final Runnable timeout=()->finishTest("sample time limit reached");
    static void put(JSONObject o,String k,Object v){try{o.put(k,v);}catch(JSONException ignored){}}
    @Override public void onCreate(Bundle state){
        super.onCreate(state);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        ScrollView scroll=new ScrollView(this);LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(24,24,24,24);scroll.addView(root);setContentView(scroll);
        TextView title=new TextView(this);title.setText("JB Stream Intelligence 4.0");title.setTextSize(24);root.addView(title);
        TextView note=new TextView(this);note.setText("Authorized samples only. One stream at a time. 60-second playback window; no video saved. Choose a Tamil sample or enter your own direct media URL. Stop before testing another.");root.addView(note);
        sample=new Spinner(this);sample.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Tamil live channel sample","Tamil movie sample","Tamil episode sample","Direct authorized stream URL"}));root.addView(sample);
        direct=new EditText(this);direct.setHint("Direct stream URL (only for direct mode)");direct.setSingleLine(true);direct.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);direct.setSaveEnabled(false);root.addView(direct);
        clear=new CheckBox(this);clear.setText("Allow HTTP streams (not encrypted)");clear.setChecked(getIntent().getBooleanExtra("http",false));root.addView(clear);
        video=new PlayerView(this);video.setUseController(false);root.addView(video,new LinearLayout.LayoutParams(-1,(int)(200*getResources().getDisplayMetrics().density)));
        start=button(root,"START ONE SAMPLE");seekBack=button(root,"TEST REWIND 10s");seekAhead=button(root,"TEST FORWARD 30s");stop=button(root,"STOP & SAVE SAMPLE");save=button(root,"EXPORT STREAM REPORT JSON");
        status=new TextView(this);root.addView(status);status.setText("Ready. Portal samples use the assigned profile from the previous screen.");
        start.setOnClickListener(v->begin());stop.setOnClickListener(v->finishTest("user stopped"));seekBack.setOnClickListener(v->seek(-10000));seekAhead.setOnClickListener(v->seek(30000));
        save.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"jb_stream_intelligence_v4.json");startActivityForResult(i,77);});
        controls(false);
    }
    Button button(LinearLayout root,String text){Button b=new Button(this);b.setText(text);root.addView(b);return b;}
    void controls(boolean active){start.setEnabled(!active);stop.setEnabled(active);seekBack.setEnabled(active);seekAhead.setEnabled(active);save.setEnabled(!active&&report.has("result"));}
    void begin(){
        if(busy||AuditService.running){status.setText("Stop the catalog scan first.");return;}
        final int kind=sample.getSelectedItemPosition();final String entered=direct.getText().toString().trim();final boolean allow=clear.isChecked();
        final AtomicBoolean job=new AtomicBoolean();cancel=job;busy=true;report=new JSONObject();put(report,"format_version",4);put(report,"timestamp_ms",System.currentTimeMillis());put(report,"sample_type",new String[]{"live","movie","episode","direct"}[kind]);put(report,"engine","Media3 1.5.1");put(report,"android_sdk",android.os.Build.VERSION.SDK_INT);
        readyAt=bufferAt=bufferMs=bytes=drops=seekAt=seekTarget=0;stalls=0;firstFrame=false;
        controls(true);status.setText("Resolving authorized sample…");
        new Thread(()->{
            try{
                String url=kind==3?entered:resolveSample(kind,allow,job);
                URI u=new URI(url);String scheme=u.getScheme();
                if(u.getHost()==null||u.getUserInfo()!=null||!("https".equalsIgnoreCase(scheme)||(allow&&"http".equalsIgnoreCase(scheme))))throw new IOException("Unsupported stream");
                String path=u.getPath()==null?"":u.getPath().toLowerCase(Locale.ROOT);
                if("https".equalsIgnoreCase(scheme)||"http".equalsIgnoreCase(scheme)){
                    final String hint=path.endsWith(".m3u8")?"HLS":path.endsWith(".mpd")?"DASH":path.endsWith(".mp4")?"MP4":path.endsWith(".mkv")?"Matroska":path.endsWith(".ts")?"MPEG-TS":"unknown";
                    h.post(()->{if(!closed&&busy&&cancel==job&&!job.get()){put(report,"transport_scheme",scheme);put(report,"url_extension_hint",hint);play(url);}});
                }
            }catch(Exception ex){h.post(()->{if(!closed&&busy&&cancel==job&&!job.get()){put(report,"resolve_error_type",ex.getClass().getSimpleName());finishTest("sample resolution failed; try a direct authorized URL");}});}
        },"jb-resolve").start();
    }
    String resolveSample(int kind,boolean allow,AtomicBoolean job)throws Exception{
        String endpoint=getIntent().getStringExtra("url"),mac=getIntent().getStringExtra("mac");
        InspectorActivity.Collector c=new InspectorActivity.Collector(endpoint,mac,40,allow,job,s->{});
        c.wifiOnly=getIntent().getBooleanExtra("wifi",true);c.context=this;
        Object hs=c.request("stb","handshake","&token=",false);
        if(!(hs instanceof JSONObject))throw new IOException();
        c.token=((JSONObject)hs).optString("token","");if(c.token.isEmpty()||c.token.indexOf('\n')>=0||c.token.indexOf('\r')>=0)throw new IOException();
        try{
            c.request("stb","get_profile","",false);
            String command="",type=kind==0?"itv":"vod";
            if(kind==0){
                HashSet<String> ids=new HashSet<>();JSONArray g=InspectorActivity.Collector.rows(c.request("itv","get_genres","",false));
                for(int i=0;g!=null&&i<g.length();i++){JSONObject x=g.optJSONObject(i);if(x!=null&&InspectorActivity.Collector.tamil(x))ids.add(InspectorActivity.Collector.id(x,"id"));}
                JSONArray a=InspectorActivity.Collector.rows(c.request("itv","get_all_channels","",false));
                for(int i=0;a!=null&&i<a.length();i++){JSONObject x=a.optJSONObject(i);if(x==null)continue;String gid=InspectorActivity.Collector.id(x,"tv_genre_id","genre_id");if((!gid.isEmpty()&&ids.contains(gid))||InspectorActivity.Collector.tamil(x)||x.optString("language","").matches("(?i)ta|tam|tamil|தமிழ்")){command=cmd(x);if(!command.isEmpty())break;}}
            }else{
                JSONArray cats=InspectorActivity.Collector.rows(c.request("vod","get_categories","",false));
                for(int i=0;cats!=null&&i<cats.length()&&command.isEmpty();i++){
                    JSONObject cat=cats.optJSONObject(i);if(cat==null||!InspectorActivity.Collector.tamil(cat))continue;
                    String cid=InspectorActivity.Collector.id(cat,"id");if(cid.isEmpty()||cid.equals("0"))continue;
                    String label=cat.optString("title",cat.optString("name","")).toLowerCase(Locale.ROOT);
                    boolean show=label.contains("series")||label.contains("show")||label.contains("serial");
                    if((kind==2)!=show)continue;
                    JSONArray rows=InspectorActivity.Collector.rows(c.request("vod","get_ordered_list",params(cid,"0","0","0"),false));
                    for(int j=0;rows!=null&&j<rows.length()&&command.isEmpty();j++){
                        JSONObject row=rows.optJSONObject(j);if(row==null)continue;
                        if(kind==1&&!InspectorActivity.Collector.series(row)){command=cmd(row);continue;}
                        if(kind!=2||!InspectorActivity.Collector.series(row))continue;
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
    static String params(String c,String m,String s,String e){return "&category="+c+"&movie_id="+m+"&season_id="+s+"&episode_id="+e+"&p=1&fav=0&hd=0&not_ended=0&sortby=added";}
    static String cmd(JSONObject o){String s=o.optString("cmd",o.optString("command","")).trim();return s.equals("null")||s.equals("false")||s.equals("0")?"":s;}
    void play(String url){
        started=SystemClock.elapsedRealtime();player=new ExoPlayer.Builder(this).build();video.setPlayer(player);
        player.addListener(new Player.Listener(){
            @Override public void onPlaybackStateChanged(int state){
                long now=SystemClock.elapsedRealtime();
                if(state==Player.STATE_BUFFERING&&readyAt>0&&bufferAt==0){bufferAt=now;stalls++;}
                if(state==Player.STATE_READY){if(readyAt==0){readyAt=now;put(report,"ready_ms",now-started);}if(bufferAt>0){bufferMs+=now-bufferAt;bufferAt=0;}checkSeek();snapshot();status.setText("Playing — use seek buttons, then Stop & Save.");}
                if(state==Player.STATE_ENDED)finishTest("stream ended");
            }
            @Override public void onRenderedFirstFrame(){if(!firstFrame){firstFrame=true;put(report,"first_video_frame_ms",SystemClock.elapsedRealtime()-started);}}
            @Override public void onTracksChanged(Tracks tracks){snapshot();}
            @Override public void onPlayerError(PlaybackException e){put(report,"playback_error_code",e.errorCode);put(report,"playback_error_name",e.getErrorCodeName());finishTest("playback failed");}
            @Override public void onPositionDiscontinuity(Player.PositionInfo oldPos,Player.PositionInfo newPos,int reason){if(seekAt>0)h.postDelayed(()->checkSeek(),1000);}
        });
        player.addAnalyticsListener(new AnalyticsListener(){
            @Override public void onLoadCompleted(EventTime t,LoadEventInfo info,MediaLoadData data){bytes+=info.bytesLoaded;}
            @Override public void onDroppedVideoFrames(EventTime t,int count,long elapsedMs){drops+=count;}
            @Override public void onVideoDecoderInitialized(EventTime t,String name,long initializedTimestampMs,long initializationDurationMs){put(report,"video_decoder",name);}
            @Override public void onAudioDecoderInitialized(EventTime t,String name,long initializedTimestampMs,long initializationDurationMs){put(report,"audio_decoder",name);}
        });
        player.setMediaItem(MediaItem.fromUri(Uri.parse(url)));player.prepare();player.play();h.postDelayed(timeout,60000);
    }
    void snapshot(){
        if(player==null)return;JSONArray tracks=new JSONArray();
        for(Tracks.Group g:player.getCurrentTracks().getGroups())for(int i=0;i<g.length;i++){
            Format f=g.getTrackFormat(i);JSONObject row=new JSONObject();
            put(row,"mime",f.sampleMimeType);put(row,"container_mime",f.containerMimeType);put(row,"codec",f.codecs);put(row,"language",f.language);put(row,"width",f.width);put(row,"height",f.height);put(row,"fps",f.frameRate);put(row,"bitrate",f.bitrate);put(row,"channels",f.channelCount);put(row,"sample_rate",f.sampleRate);put(row,"selected",g.isTrackSelected(i));put(row,"supported",g.isTrackSupported(i));
            if(f.colorInfo!=null){put(row,"color_transfer",f.colorInfo.colorTransfer);put(row,"color_space",f.colorInfo.colorSpace);put(row,"hdr_static_metadata_present",f.colorInfo.hdrStaticInfo!=null);}
            tracks.put(row);
        }
        if(tracks.length()>0)put(report,"tracks",tracks);put(report,"seekable",player.isCurrentMediaItemSeekable());put(report,"live",player.isCurrentMediaItemLive());long duration=player.getDuration();if(duration!=C.TIME_UNSET)put(report,"duration_ms",duration);
    }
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
        if(!busy)return;busy=false;cancel.set(true);h.removeCallbacks(timeout);
        if(player!=null){snapshot();if(seekAt>0){put(report,"seek_pending_at_stop",true);seekAt=0;}if(bufferAt>0)bufferMs+=SystemClock.elapsedRealtime()-bufferAt;put(report,"sample_elapsed_ms",SystemClock.elapsedRealtime()-started);video.setPlayer(null);player.release();player=null;}
        put(report,"buffer_events_after_ready",stalls);put(report,"buffer_ms_after_ready",bufferMs);put(report,"completed_load_bytes",bytes);put(report,"dropped_frames",drops);put(report,"result",reason);
        try(FileOutputStream out=new FileOutputStream(new File(getFilesDir(),"stream-report.json"))){out.write(report.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));}catch(Exception ignored){}
        status.setText(reason+" — export report. Ready: "+report.optLong("ready_ms",-1)+" ms, stalls: "+stalls);controls(false);
    }
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req!=77||result!=RESULT_OK||data==null||data.getData()==null)return;try(OutputStream out=getContentResolver().openOutputStream(data.getData())){out.write(report.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));status.setText("Stream report exported.");}catch(Exception e){status.setText("Export failed.");}}
    @Override protected void onStop(){finishTest("activity left foreground");super.onStop();}
    @Override protected void onDestroy(){closed=true;h.removeCallbacksAndMessages(null);super.onDestroy();}
}
