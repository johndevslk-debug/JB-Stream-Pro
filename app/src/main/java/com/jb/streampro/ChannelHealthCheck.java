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
        void onFinish(String message);
    }
    static final class Row {
        final String name,stage,result; final int http,width,height; final long readyMs; final boolean firstFrame;
        Row(String name,String stage,String result,int http,int width,int height,long readyMs,boolean firstFrame){
            this.name=name;this.stage=stage;this.result=result;this.http=http;this.width=width;this.height=height;this.readyMs=readyMs;this.firstFrame=firstFrame;
        }
    }
    private static final long MIN_INTERVAL=15_000,READY_TIMEOUT=12_000,RESOLVE_TIMEOUT=30_000;
    private final android.content.Context context;
    private final PortalClient portal;
    private final List<PortalClient.Channel> channels;
    private final PlayerView preview;
    private final Callback callback;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private Future<?> resolving;
    private ExoPlayer player;
    private boolean running,firstFrame,ready,attemptFinished;
    private int index,attempt,width,height,consecutiveServerErrors;
    private long started,playStarted,readyMs,positionAtReady;
    private String stage="resolve";
    ChannelHealthCheck(android.content.Context context,PortalClient portal,List<PortalClient.Channel> channels,PlayerView view,Callback callback){
        this.context=context;this.portal=portal;this.channels=new ArrayList<>(channels);preview=view;this.callback=callback;
    }
    boolean running(){return running;}
    void start(){if(running||channels.isEmpty())return;running=true;next();}
    void stop(){finish("Health check stopped. Partial report retained.");}
    private boolean current(int id){return running&&attempt==id&&!attemptFinished;}
    private void next(){
        if(!running)return;if(index>=channels.size()){finish("Health check completed.");return;}
        PortalClient.Channel c=channels.get(index);final int id=++attempt;attemptFinished=false;started=SystemClock.elapsedRealtime();
        ready=false;readyMs=-1;firstFrame=false;width=0;height=0;stage="resolve";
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
        try{
            player=new ExoPlayer.Builder(context).setMediaSourceFactory(new androidx.media3.exoplayer.source.DefaultMediaSourceFactory(context)
                .setLoadErrorHandlingPolicy(new androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy(){
                @Override public long getRetryDelayMsFor(androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo i){return C.TIME_UNSET;}
                @Override public androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.FallbackSelection getFallbackSelectionFor(androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.FallbackOptions o,androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy.LoadErrorInfo i){return null;}
            })).build();
            preview.setPlayer(player);player.setVolume(0);player.addListener(new Player.Listener(){
                @Override public void onVideoSizeChanged(VideoSize s){if(current(id)){width=s.width;height=s.height;}}
                @Override public void onRenderedFirstFrame(){if(current(id))firstFrame=true;}
                @Override public void onPlayerError(PlaybackException e){
                    if(!current(id))return;int status=httpCode(e);
                    if(status>0)httpError(id,status);else record(id,"PLAYBACK_ERROR",-1,false);
                }
                @Override public void onPlaybackStateChanged(int state){
                    if(!current(id)||state!=Player.STATE_READY||ready)return;ready=true;readyMs=SystemClock.elapsedRealtime()-playStarted;positionAtReady=player.getCurrentPosition();
                    ui.postDelayed(()->{if(current(id)&&player!=null){
                        boolean advances=player.isPlaying()&&player.getCurrentPosition()-positionAtReady>250;
                        record(id,advances?"PLAYABLE":"READY_NO_PROGRESS",-1,false);
                    }},2000);
                }
            });
            player.setMediaItem(MediaItem.fromUri(stream));player.prepare();player.play();
            ui.postDelayed(()->{if(current(id)&&!ready)record(id,"PLAYBACK_TIMEOUT",-1,false);},READY_TIMEOUT);
        }catch(RuntimeException e){if(current(id))record(id,"PLAYBACK_ERROR",-1,false);}
    }
    private static int httpCode(Throwable e){for(int i=0;e!=null&&i<12;i++,e=e.getCause())if(e instanceof androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)return ((androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)e).responseCode;return -1;}
    private void httpError(int id,int status){
        if(status==401||status==403){record(id,"ACCESS_DENIED",status,true);return;}
        if(status==429){record(id,"RATE_LIMIT",status,true);return;}
        if(status==404||status==410){record(id,"UNAVAILABLE",status,false);return;}
        if(status>=500){record(id,"SERVER_ERROR",status,consecutiveServerErrors>=1);return;}
        record(id,"HTTP_ERROR",status,false);
    }
    private void record(int id,String result,int status,boolean stopAfter){
        if(!current(id))return;attemptFinished=true;
        PortalClient.Channel c=channels.get(index);
        Row row=new Row(c.name,stage,result,status,width,height,readyMs,firstFrame);
        if("SERVER_ERROR".equals(result))consecutiveServerErrors++;else consecutiveServerErrors=0;
        releasePlayer();index++;callback.onResult(row,index,channels.size());
        if(stopAfter){finish("Stopped after "+result+". Contact your provider or retry later with authorization.");return;}
        if(index>=channels.size()){finish("Health check completed.");return;}
        ui.postDelayed(()->{if(running)next();},Math.max(3000,MIN_INTERVAL-(SystemClock.elapsedRealtime()-started)));
    }
    private void releasePlayer(){if(player!=null){ExoPlayer old=player;player=null;preview.setPlayer(null);old.release();}}
    private void finish(String message){
        if(!running)return;running=false;attemptFinished=true;
        if(resolving!=null)resolving.cancel(true);worker.shutdownNow();ui.removeCallbacksAndMessages(null);releasePlayer();
        callback.onFinish(message);
    }
}
