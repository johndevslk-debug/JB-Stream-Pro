package com.jb.streampro;

import android.os.*;
import androidx.media3.common.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

/** Provider-authorized subscriber health check; one actual stream at a time, no retry or guessing. */
final class ChannelHealthCheck {
    interface Callback {
        void onProgress(int index,int total,String name);
        void onResult(Row row,int completed,int total);
        void onReview(int token,String name,String declaredLanguage,String audioTags,String duplicateCandidate);
        void onFinish(String message);
    }
    static final class Row {
        final String name,id,genre,declaredLanguage,testTime,stage,result,audioTags,selectedAudio,audioCodec,videoCodec,duplicateCandidate,languageReview,channelReview,observedLanguage,observedChannel;
        final int http,width,height,buffers; final long readyMs,bufferMs; final boolean firstFrame;
        Row(PortalClient.Channel channel,String genre,String time,String stage,String result,int http,int width,int height,long readyMs,boolean firstFrame,String audioTags,String selectedAudio,String audioCodec,String videoCodec,int buffers,long bufferMs,String duplicateCandidate,String languageReview,String channelReview,String observedLanguage,String observedChannel){
            this.name=channel.name;this.id=channel.id;this.genre=genre;this.declaredLanguage=channel.language;this.testTime=time;this.stage=stage;this.result=result;this.http=http;this.width=width;this.height=height;this.readyMs=readyMs;this.firstFrame=firstFrame;this.audioTags=audioTags;this.selectedAudio=selectedAudio;this.audioCodec=audioCodec;this.videoCodec=videoCodec;this.buffers=buffers;this.bufferMs=bufferMs;this.duplicateCandidate=duplicateCandidate;this.languageReview=languageReview;this.channelReview=channelReview;this.observedLanguage=observedLanguage;this.observedChannel=observedChannel;
        }
    }
    private static final long MIN_INTERVAL=15_000,READY_TIMEOUT=12_000,RESOLVE_TIMEOUT=30_000,REVIEW_TIMEOUT=45_000;
    private final android.content.Context context;
    private final PortalClient portal;
    private final List<PortalClient.Channel> channels;
    private final PlayerView preview;
    private final Callback callback;
    private final boolean manualReview;
    private final Map<String,String> linkFingerprints=new HashMap<>();
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private Future<?> resolving;
    private ExoPlayer player;
    private boolean running,firstFrame,ready,attemptFinished,reviewing;
    private int buffers;private long bufferStarted,bufferMs;
    private String testTime,audioTags,selectedAudio,audioCodec,videoCodec,duplicateCandidate,languageReview,channelReview,observedLanguage,observedChannel;
    private int index,attempt,width,height,consecutiveServerErrors;
    private long started,playStarted,readyMs,positionAtReady;
    private String stage="resolve";
    ChannelHealthCheck(android.content.Context context,PortalClient portal,List<PortalClient.Channel> channels,PlayerView view,boolean manualReview,Callback callback){
        this.context=context;this.portal=portal;this.channels=new ArrayList<>(channels);preview=view;this.manualReview=manualReview;this.callback=callback;
    }
    boolean running(){return running;}
    void start(){if(running||channels.isEmpty())return;running=true;next();}
    void stop(){finish("Health check stopped. Partial report retained.");}
    private boolean current(int id){return running&&attempt==id&&!attemptFinished;}
    private void next(){
        if(!running)return;if(index>=channels.size()){finish("Health check completed.");return;}
        PortalClient.Channel c=channels.get(index);final int id=++attempt;attemptFinished=false;started=SystemClock.elapsedRealtime();
        ready=false;readyMs=-1;firstFrame=false;width=0;height=0;stage="resolve";reviewing=false;buffers=0;bufferStarted=0;bufferMs=0;
        java.text.SimpleDateFormat utc=new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'",Locale.ROOT);utc.setTimeZone(TimeZone.getTimeZone("UTC"));testTime=utc.format(new java.util.Date());
        audioTags="";selectedAudio="";audioCodec="";videoCodec="";duplicateCandidate="";languageReview="UNVERIFIED";channelReview="UNVERIFIED";observedLanguage="";observedChannel="";
        callback.onProgress(index+1,channels.size(),c.name);
        resolving=worker.submit(()->{try{String link=portal.resolve(c);ui.post(()->{if(current(id))play(id,link);});}
            catch(Exception e){ui.post(()->{if(current(id))resolvedError(id,e);});}});
        ui.postDelayed(()->{if(current(id)&&"resolve".equals(stage)){
            if(resolving!=null)resolving.cancel(true);record(id,"RESOLVE_TIMEOUT",-1,true);
        }},RESOLVE_TIMEOUT);
    }
    private void resolvedError(int id,Exception e){
        String msg=e.getMessage()==null?"":e.getMessage();
        if(msg.startsWith("Portal denied")){record(id,"ACCESS_DENIED",-1,true);return;}
        if(msg.startsWith("Portal rate limit")){record(id,"RATE_LIMIT",429,true);return;}
        if(e instanceof SocketTimeoutException){record(id,"RESOLVE_TIMEOUT",-1,false);return;}
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("HTTP ([0-9]{3})").matcher(msg);
        if(m.find()){int status=Integer.parseInt(m.group(1));httpError(id,status);return;}
        record(id,"RESOLUTION_ERROR",-1,false);
    }
    private void play(int id,String stream){
        if(!current(id))return;stage="playback";playStarted=SystemClock.elapsedRealtime();
        try{byte[] digest=java.security.MessageDigest.getInstance("SHA-256").digest(stream.getBytes(java.nio.charset.StandardCharsets.UTF_8));String fingerprint=android.util.Base64.encodeToString(digest,android.util.Base64.NO_WRAP);PortalClient.Channel channel=channels.get(index);String label=channel.id.isEmpty()?channel.name:channel.id;String first=linkFingerprints.putIfAbsent(fingerprint,label);if(first!=null)duplicateCandidate=first;}catch(Exception ignored){}
        try{
            player=new ExoPlayer.Builder(context).setMediaSourceFactory(new androidx.media3.exoplayer.source.DefaultMediaSourceFactory(context)
                .setLoadErrorHandlingPolicy(new androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy(){
                @Override public long getRetryDelayMsFor(androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo i){return C.TIME_UNSET;}
                @Override public androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.FallbackSelection getFallbackSelectionFor(androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.FallbackOptions o,androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo i){return null;}
            })).build();
            preview.setPlayer(player);player.setVolume(0);player.addListener(new Player.Listener(){
                @Override public void onTracksChanged(Tracks tracks){if(current(id))trackInfo(tracks);}
                @Override public void onVideoSizeChanged(VideoSize s){if(current(id)){width=s.width;height=s.height;}}
                @Override public void onRenderedFirstFrame(){if(current(id))firstFrame=true;}
                @Override public void onPlayerError(PlaybackException e){
                    if(!current(id))return;int status=httpCode(e);
                    if(status>0)httpError(id,status);else record(id,"PLAYBACK_ERROR",-1,false);
                }
                @Override public void onPlaybackStateChanged(int state){
                    if(!current(id))return;
                    long now=SystemClock.elapsedRealtime();if(state==Player.STATE_BUFFERING){if(bufferStarted==0){buffers++;bufferStarted=now;}}else if(bufferStarted>0){bufferMs+=now-bufferStarted;bufferStarted=0;}
                    if(state!=Player.STATE_READY||ready)return;ready=true;readyMs=SystemClock.elapsedRealtime()-playStarted;positionAtReady=player.getCurrentPosition();
                    ui.postDelayed(()->{if(current(id)&&player!=null){
                        boolean advances=player.isPlaying()&&player.getCurrentPosition()-positionAtReady>250;
                        if(advances&&manualReview){reviewing=true;PortalClient.Channel channel=channels.get(index);callback.onReview(id,channel.name,channel.language,audioTags,duplicateCandidate);ui.postDelayed(()->{if(current(id)&&reviewing)record(id,"PLAYABLE",-1,false);},REVIEW_TIMEOUT);}else record(id,advances?"PLAYABLE":"READY_NO_PROGRESS",-1,false);
                    }},2000);
                }
            });
            player.setMediaItem(MediaItem.fromUri(stream));player.prepare();player.play();
            ui.postDelayed(()->{if(current(id)&&!ready)record(id,"PLAYBACK_TIMEOUT",-1,false);},READY_TIMEOUT);
        }catch(RuntimeException e){if(current(id))record(id,"PLAYBACK_ERROR",-1,false);}
    }
    private void trackInfo(Tracks tracks){
        Set<String> tags=new LinkedHashSet<>();String selected="",ac="",vc="";
        for(Tracks.Group group:tracks.getGroups())for(int n=0;n<group.length;n++){
            Format f=group.getTrackFormat(n);boolean chosen=group.isTrackSelected(n);
            if(group.getType()==C.TRACK_TYPE_AUDIO){String lang=f.language==null||f.language.isEmpty()?"und":f.language;tags.add(lang);if(chosen){selected=lang;ac=f.sampleMimeType==null?"":f.sampleMimeType;}}
            else if(group.getType()==C.TRACK_TYPE_VIDEO&&chosen)vc=f.sampleMimeType==null?"":f.sampleMimeType;
        }
        audioTags=android.text.TextUtils.join("|",tags);selectedAudio=selected;audioCodec=ac;videoCodec=vc;
    }
    void listen(int token,boolean audible){if(current(token)&&reviewing&&player!=null)player.setVolume(audible?1f:0f);}
    void submitReview(int token,String language,String channel,String actualLanguage,String actualChannel){
        if(!current(token)||!reviewing)return;
        languageReview=reviewValue(language);channelReview=reviewValue(channel);observedLanguage=bounded(actualLanguage);observedChannel=bounded(actualChannel);record(token,"PLAYABLE",-1,false);
    }
    private static String reviewValue(String value){return "MATCH".equals(value)||"MISMATCH".equals(value)?value:"UNVERIFIED";}
    private static String bounded(String s){if(s==null)return "";s=s.trim();return s.length()<=120?s:s.substring(0,120);}
    private static int httpCode(Throwable e){for(int i=0;e!=null&&i<12;i++,e=e.getCause())if(e instanceof androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)return ((androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)e).responseCode;return -1;}
    private void httpError(int id,int status){
        if(status==401||status==403){record(id,"ACCESS_DENIED",status,true);return;}
        if(status==429){record(id,"RATE_LIMIT",status,true);return;}
        if(status==404||status==410){record(id,"UNAVAILABLE",status,false);return;}
        if(status>=500){record(id,"SERVER_ERROR",status,consecutiveServerErrors>=1);return;}
        record(id,"HTTP_ERROR",status,false);
    }
    private void record(int id,String result,int status,boolean stopAfter){
        if(!current(id))return;attemptFinished=true;reviewing=false;
        PortalClient.Channel c=channels.get(index);
        if(bufferStarted>0){bufferMs+=SystemClock.elapsedRealtime()-bufferStarted;bufferStarted=0;}
        Row row=new Row(c,portal.genres.getOrDefault(c.genre,""),testTime,stage,result,status,width,height,readyMs,firstFrame,audioTags,selectedAudio,audioCodec,videoCodec,buffers,bufferMs,duplicateCandidate,languageReview,channelReview,observedLanguage,observedChannel);
        if("SERVER_ERROR".equals(result))consecutiveServerErrors++;else consecutiveServerErrors=0;
        releasePlayer();index++;callback.onResult(row,index,channels.size());
        if(stopAfter){finish("Stopped after "+result+". Contact your provider or retry later with authorization.");return;}
        if(index>=channels.size()){finish("Health check completed.");return;}
        ui.postDelayed(()->{if(running)next();},Math.max(3000,MIN_INTERVAL-(SystemClock.elapsedRealtime()-started)));
    }
    private void releasePlayer(){if(player!=null){ExoPlayer old=player;player=null;preview.setPlayer(null);old.release();}}
    private void finish(String message){
        if(!running)return;running=false;attemptFinished=true;
        if(resolving!=null)resolving.cancel(true);worker.shutdownNow();ui.removeCallbacksAndMessages(null);releasePlayer();linkFingerprints.clear();
        callback.onFinish(message);
    }
}
