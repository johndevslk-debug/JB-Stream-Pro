package com.jb.streampro;

import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import androidx.media3.common.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy;
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy;
import androidx.media3.ui.PlayerView;
import java.util.concurrent.*;
import com.jb.streampro.ShowReport.Result;

/** One playback attempt. All Media3 and surface operations run on the UI thread. */
final class ShowProbe {
    private final PlayerView view;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final CompletableFuture<Result> outcome=new CompletableFuture<>();
    private final Result result=new Result("playback","START_TIMEOUT");
    private ExoPlayer player;
    private long start,framePosition=-1;
    private boolean closed;
    ShowProbe(PlayerView view){this.view=view;}

    Result play(String url)throws InterruptedException,ExecutionException,TimeoutException{
        if(Looper.myLooper()==Looper.getMainLooper())throw new IllegalStateException();
        main.post(()->begin(url));
        try{return outcome.get(28,TimeUnit.SECONDS);}
        finally{main.post(this::cancel);}
    }
    void cancel(){if(!closed)finish("CANCELLED");}
    private void begin(String url){
        if(closed)return;
        start=SystemClock.elapsedRealtime();
        try{
            DefaultMediaSourceFactory source=new DefaultMediaSourceFactory(view.getContext())
                .setLoadErrorHandlingPolicy(new DefaultLoadErrorHandlingPolicy(){
                    @Override public long getRetryDelayMsFor(LoadErrorHandlingPolicy.LoadErrorInfo info){return C.TIME_UNSET;}
                    @Override public LoadErrorHandlingPolicy.FallbackSelection getFallbackSelectionFor(
                        LoadErrorHandlingPolicy.FallbackOptions options,LoadErrorHandlingPolicy.LoadErrorInfo info){return null;}
                });
            player=new ExoPlayer.Builder(view.getContext()).setMediaSourceFactory(source).build();
            player.setVolume(0f);
            view.setPlayer(player);
            player.addListener(new Player.Listener(){
                @Override public void onVideoSizeChanged(VideoSize size){
                    if(!closed){result.width=size.width;result.height=size.height;}
                }
                @Override public void onRenderedFirstFrame(){
                    if(closed||result.frame)return;
                    result.frame=true;
                    framePosition=player.getCurrentPosition();
                }
                @Override public void onPlaybackStateChanged(int state){
                    if(closed)return;
                    if(state==Player.STATE_READY&&result.ready<0)result.ready=SystemClock.elapsedRealtime()-start;
                    if(state==Player.STATE_ENDED)main.post(()->{if(!closed)finish("ENDED_EARLY");});
                }
                @Override public void onPlayerError(PlaybackException e){
                    if(closed)return;
                    result.playerCode=e.errorCode;
                    Throwable cause=e;
                    for(int i=0;cause!=null&&i<12;i++,cause=cause.getCause()){
                        if(cause instanceof androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException){
                            result.http=((androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException)cause).responseCode;
                            break;
                        }
                    }
                    String reason=result.http>0?ShowReport.httpReason(result.http):e.getErrorCodeName();
                    main.post(()->finish(reason));
                }
            });
            player.setMediaItem(MediaItem.fromUri(url));
            player.prepare();
            player.play();
            main.postDelayed(this::sample,250);
        }catch(RuntimeException e){finish("PLAYER_INIT_ERROR");}
    }
    private void sample(){
        if(closed)return;
        if(result.frame&&framePosition>=0){
            result.advanced=Math.max(0,player.getCurrentPosition()-framePosition);
            if(result.ready>=0&&player.isPlaying()&&result.advanced>=1500){finish("PLAYED");return;}
        }
        if(SystemClock.elapsedRealtime()-start>=20000){
            finish(result.ready<0?"START_TIMEOUT":!result.frame?"NO_VIDEO_FRAME":"STALLED");
        }else main.postDelayed(this::sample,250);
    }
    private void finish(String reason){
        if(closed)return;
        closed=true;main.removeCallbacksAndMessages(null);result.reason=reason;
        if(player!=null){
            try{view.setPlayer(null);}catch(RuntimeException ignored){}
            try{player.release();}catch(RuntimeException ignored){}
            player=null;
        }
        outcome.complete(result);
    }
}
