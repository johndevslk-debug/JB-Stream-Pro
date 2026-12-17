package com.jb.streampro;

import android.app.Instrumentation;
import android.content.Intent;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.lang.reflect.*;
import java.util.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class AuthorizedLiveTest {
    private final Instrumentation inst=InstrumentationRegistry.getInstrumentation();
    private String stage="input";
    private String protocolStep="not_started";
    private final StringBuilder report=new StringBuilder("Authorized IPTV smoke test\n");
    private void record(String key,Object value){report.append(key).append(": ").append(value).append('\n');}
    private void invoke(MainActivity a,String method,Class<?>[] types,Object... args){
        try{Method m=MainActivity.class.getDeclaredMethod(method,types);m.setAccessible(true);m.invoke(a,args);}
        catch(Exception e){throw new AssertionError("UI invocation failed");}
    }
    private static String safeFailure(Throwable t){
        for(Throwable e=t;e!=null;e=e.getCause()){
            if(e instanceof java.net.UnknownHostException)return "DNS_LOOKUP_FAILED";
            if(e instanceof java.net.SocketTimeoutException)return "NETWORK_TIMEOUT";
            if(e instanceof java.net.ConnectException)return "TCP_CONNECTION_FAILED";
            if(e instanceof javax.net.ssl.SSLException)return "TLS_FAILED";
            if(e instanceof java.net.SocketException)return "SOCKET_FAILURE";
            String m=e.getMessage();if(m==null)continue;
            if(m.startsWith("Portal denied access"))return "HTTP_401_OR_403";
            if(m.startsWith("HTTP 404"))return "HTTP_404";
            if(m.startsWith("Portal returned HTTP ")){java.util.regex.Matcher code=java.util.regex.Pattern.compile("^Portal returned HTTP ([0-9]{3})").matcher(m);if(code.find())return "HTTP_"+code.group(1);}
            if(m.startsWith("Portal returned non-JSON"))return "NON_JSON_RESPONSE";
            if(m.startsWith("No authorized session"))return "NO_SESSION_TOKEN";
            if(m.startsWith("Unsupported handshake"))return "UNSUPPORTED_HANDSHAKE";
            if(m.startsWith("Provider profile not available"))return "PROFILE_UNAVAILABLE";
            if(m.startsWith("Unexpected portal response"))return "UNEXPECTED_RESPONSE_STRUCTURE";
            if(m.startsWith("Portal redirect")||m.startsWith("Too many portal redirects")||m.startsWith("Invalid portal redirect"))return "REDIRECT_REJECTED";
            if(m.startsWith("Enter an approved HTTPS portal"))return "INVALID_ENDPOINT";
            if(m.startsWith("Enter your provider-assigned MAC"))return "INVALID_MAC_FORMAT";
            if(m.startsWith("Unsupported channel list"))return "UNSUPPORTED_CHANNEL_LIST";
            if(m.startsWith("No authorized channels"))return "EMPTY_CHANNEL_LIST";
            if(m.startsWith("No authorized playback link"))return "NO_PLAYBACK_LINK";
            if(m.startsWith("Player error"))return "PLAYER_ERROR";
            if(m.startsWith("No confirmed video progress"))return "PLAYBACK_NOT_CONFIRMED";
        }
        return "UNCLASSIFIED_"+t.getClass().getSimpleName().replaceAll("[^A-Za-z0-9_]","");
    }
    @Test public void authorizedLivePlayback()throws Exception{
        File dir=inst.getTargetContext().getFilesDir(),input=new File(dir,"live-qa-input");
        File output=new File(dir,"live-qa-report.txt");
        MainActivity activity=null;
        boolean passed=false;
        try{
            String url,mac;
            try(BufferedReader reader=new BufferedReader(new InputStreamReader(new FileInputStream(input),StandardCharsets.UTF_8))){
                url=reader.readLine();mac=reader.readLine();
            }finally{input.delete();}
            if(url==null||mac==null||url.isEmpty()||mac.isEmpty())throw new IOException("Missing test configuration");
            stage="portal_connection";
            PortalClient portal=new PortalClient(url,mac);
            long start=SystemClock.elapsedRealtime();
            List<PortalClient.Channel> channels=portal.connect(message->{
                if(message.contains("requesting session"))protocolStep="handshake";
                else if(message.contains("provider profile"))protocolStep="get_profile";
                else if(message.contains("TV categories"))protocolStep="get_genres";
                else if(message.contains("live channels"))protocolStep="get_all_channels";
                record("protocol_step",protocolStep);
            });
            record("portal_and_live_catalogue_ms",SystemClock.elapsedRealtime()-start);
            record("channel_count",channels.size());
            if(channels.isEmpty())throw new IOException("No authorized channels");
            stage="vod_categories";
            try{start=SystemClock.elapsedRealtime();record("vod_category_count",Math.max(0,portal.movieCategories().size()-1));record("vod_categories_ms",SystemClock.elapsedRealtime()-start);}
            catch(Exception e){record("vod_categories","unavailable");}
            stage="resolve_live";
            PortalClient.Channel selected=channels.get(0);
            for(PortalClient.Channel c:channels){if(c.language.toLowerCase(Locale.ROOT).contains("tamil")||portal.genres.getOrDefault(c.genre,"").toLowerCase(Locale.ROOT).contains("tamil")){selected=c;break;}}
            start=SystemClock.elapsedRealtime();
            final String stream=portal.resolve(selected);
            record("resolve_ms",SystemClock.elapsedRealtime()-start);
            stage="player";
            activity=(MainActivity)inst.startActivitySync(new Intent(inst.getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            SystemClock.sleep(2200);
            final MainActivity a=activity;
            final Field field=MainActivity.class.getDeclaredField("player");field.setAccessible(true);
            inst.runOnMainSync(()->{invoke(a,"showPage",new Class[]{String.class},"TV");invoke(a,"openTvBrowse",new Class[]{String.class},"");invoke(a,"playStream",new Class[]{String.class,String.class},stream,"Authorized test");});
            long began=SystemClock.elapsedRealtime(),readyMs=-1,bufferStart=-1,bufferMs=0;
            final int[] state={Player.STATE_IDLE},width={0},height={0},error={0};final long[] position={0};
            boolean advanced=false;
            while(SystemClock.elapsedRealtime()-began<45000){
                inst.runOnMainSync(()->{try{ExoPlayer p=(ExoPlayer)field.get(a);if(p!=null){state[0]=p.getPlaybackState();position[0]=p.getCurrentPosition();width[0]=p.getVideoSize().width;height[0]=p.getVideoSize().height;if(p.getPlayerError()!=null)error[0]=p.getPlayerError().errorCode;}}catch(Exception e){throw new AssertionError("Player query failed");}});
                long now=SystemClock.elapsedRealtime();
                if(error[0]!=0){record("player_error_code",error[0]);throw new IOException("Player error");}
                if(state[0]==Player.STATE_READY&&readyMs<0){readyMs=now-began;record("player_ready_ms",readyMs);}
                if(readyMs>=0&&state[0]==Player.STATE_BUFFERING&&bufferStart<0)bufferStart=now;
                if(bufferStart>=0&&state[0]!=Player.STATE_BUFFERING){bufferMs+=now-bufferStart;bufferStart=-1;}
                if(readyMs>=0&&position[0]>2000&&width[0]>0){advanced=true;break;}
                SystemClock.sleep(200);
            }
            record("video_width",width[0]);record("video_height",height[0]);record("position_ms",position[0]);record("observed_rebuffer_ms",bufferMs);
            if(!advanced)throw new IOException("No confirmed video progress");
            passed=true;record("result","PASS");
        }catch(Throwable failure){record("failed_stage",stage);record("last_protocol_step",protocolStep);record("failure_category",safeFailure(failure));record("result","FAIL");}
        finally{
            if(activity!=null){final MainActivity a=activity;try{inst.runOnMainSync(()->a.finish());}catch(Throwable ignored){}}
            try(FileOutputStream f=new FileOutputStream(output)){f.write(report.toString().getBytes(StandardCharsets.UTF_8));}
            input.delete();
        }
        assertTrue("Authorized test failed; consult sanitized report",passed);
    }
}
