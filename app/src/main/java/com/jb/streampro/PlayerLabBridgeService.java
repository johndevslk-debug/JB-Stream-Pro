package com.jb.streampro;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;
import org.json.JSONObject;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.*;

/** User-started, one-request QA bridge. Only approved player controls; no remote UI or shell. */
public final class PlayerLabBridgeService extends Service {
    private static final String REPO="johndevslk-debug/JB-Stream-Pro-Diagnostics";
    private static final String API="https://api.github.com/repos/"+REPO;
    private static final String CHANNEL="jb_player_lab";
    private static final String STOP="com.jb.streampro.PLAYER_LAB_STOP";
    private static final long WAIT_MS=300_000;
    private static volatile Slot current;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private Slot owned;
    private boolean uploading;
    static final Set<String> COMMANDS=Collections.unmodifiableSet(new HashSet<>(Arrays.asList("SNAPSHOT","PAUSE","RESUME","SEEK_FORWARD_30","SEEK_BACK_10","NEXT_CHANNEL")));
    static final class Slot {
        final String key;final int issue;final long expiry;
        volatile String secret,phase="CHECKING",detail="Checking private mailbox…",command="",result="";
        volatile long reportAt;
        Slot(String secret,int issue){byte[] bytes=new byte[12];new SecureRandom().nextBytes(bytes);StringBuilder b=new StringBuilder();
            for(byte x:bytes)b.append(String.format(Locale.ROOT,"%02x",x&255));key=b.toString();this.secret=secret;this.issue=issue;expiry=SystemClock.elapsedRealtime()+WAIT_MS;}
    }
    static Slot peek(){return current;}
    static boolean finished(Slot s){return s==null||"DONE".equals(s.phase)||"FAILED".equals(s.phase);}
    static synchronized Slot launch(Context c,int issue,String secret){
        if(!finished(current))throw new IllegalStateException("Player QA already active");
        Slot s=new Slot(secret,issue);current=s;IntelligenceLab.start();IntelligenceLab.memory();
        try{Intent i=new Intent(c,PlayerLabBridgeService.class);if(Build.VERSION.SDK_INT>=26)c.startForegroundService(i);else c.startService(i);return s;}
        catch(RuntimeException e){s.secret=null;s.phase="FAILED";s.detail="Cannot start pairing";IntelligenceLab.stop();throw e;}
    }
    static synchronized boolean approve(Slot s){
        if(current!=s||!"REQUESTED".equals(s.phase)||SystemClock.elapsedRealtime()>=s.expiry)return false;
        s.phase="EXECUTING";return true;
    }
    static synchronized void complete(Slot s,String result,long delay){
        if(current!=s||!"EXECUTING".equals(s.phase))return;
        s.result=result;s.reportAt=SystemClock.elapsedRealtime()+Math.min(12_000,Math.max(0,delay));s.phase="REPORT";
    }
    static synchronized void decline(Slot s){
        if(current==s&&"REQUESTED".equals(s.phase)){s.result="declined";s.reportAt=SystemClock.elapsedRealtime();s.phase="REPORT";}
    }
    static synchronized void cancel(Context c){
        Slot s=current;if(!finished(s))finish(s,false,"Player QA stopped locally.");
        c.stopService(new Intent(c,PlayerLabBridgeService.class));
    }
    private static synchronized void finish(Slot s,boolean ok,String detail){
        if(current!=s||finished(s))return;s.secret=null;
        s.detail=detail;s.phase=ok?"DONE":"FAILED";if(IntelligenceLab.active())IntelligenceLab.stop();
    }
    @Override public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(intent!=null&&STOP.equals(intent.getAction())){cancel(this);stopForeground(true);stopSelf();return START_NOT_STICKY;}
        Slot s=current;if(finished(s)){stopSelf();return START_NOT_STICKY;}
        NotificationManager manager=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
        if(Build.VERSION.SDK_INT>=26)manager.createNotificationChannel(new NotificationChannel(CHANNEL,"JB Player QA capture",NotificationManager.IMPORTANCE_LOW));
        Intent open=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent openApp=PendingIntent.getActivity(this,8721,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop=PendingIntent.getService(this,8722,new Intent(this,PlayerLabBridgeService.class).setAction(STOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);
        Notification n=b.setSmallIcon(android.R.drawable.stat_sys_upload).setContentTitle("JB Stream Pro Player QA")
            .setContentText("One sanitized report or approved playback action • Stop anytime").setContentIntent(openApp)
            .setOngoing(true).addAction(android.R.drawable.ic_menu_close_clear_cancel,"Stop QA",stop).build();
        if(Build.VERSION.SDK_INT>=29)startForeground(8721,n,ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);else startForeground(8721,n);
        if(owned!=s){owned=s;uploading=false;worker.submit(()->poll(s));main.post(watchdog);}
        return START_NOT_STICKY;
    }
    private final Runnable watchdog=new Runnable(){@Override public void run(){
        Slot s=owned;if(s==null)return;
        if(current!=s||finished(s)){stopForeground(true);stopSelf();return;}
        long now=SystemClock.elapsedRealtime();
        if(now>=s.expiry+(uploading?15_000:0)){finish(s,false,"QA session expired. Start a new one.");stopForeground(true);stopSelf();return;}
        if("REPORT".equals(s.phase)&&!uploading&&now>=s.reportAt){uploading=true;worker.submit(()->upload(s));}
        main.postDelayed(this,400);
    }};
    private void poll(Slot s){
        try{
            verifyPrivate(s);JSONObject initial=api(s,"/issues/"+s.issue,null);
            if(initial.has("pull_request")||!"open".equals(initial.optString("state")))throw new IOException("issue");
            synchronized(PlayerLabBridgeService.class){if(current!=s||finished(s))return;s.phase="WAITING";s.detail="Capture active. Use the player, then share the session code.";}
            int retries=0;
            while(current==s&&"WAITING".equals(s.phase)&&SystemClock.elapsedRealtime()<s.expiry&&!Thread.currentThread().isInterrupted()){
                try{
                    verifyPrivate(s);JSONObject item=api(s,"/issues/"+s.issue,null);JSONObject author=item.optJSONObject("user");String body=item.optString("body").trim();
                    String prefix="JB_PLAYER_LAB_REQUEST "+s.key+" ";
                    if(!item.has("pull_request")&&"open".equals(item.optString("state"))&&author!=null&&"johndevslk-debug".equalsIgnoreCase(author.optString("login"))&&body.startsWith(prefix)){
                        String command=body.substring(prefix.length());
                        if(COMMANDS.contains(command)){
                            synchronized(PlayerLabBridgeService.class){if(current!=s||!"WAITING".equals(s.phase)||SystemClock.elapsedRealtime()>=s.expiry)return;
                                s.command=command;
                                if("SNAPSHOT".equals(command)){s.result="snapshot";s.reportAt=SystemClock.elapsedRealtime();s.phase="REPORT";}
                                else{s.detail="Playback request received. Return to the player to approve.";s.phase="REQUESTED";}
                            }return;
                        }
                    }
                    retries=0;
                }catch(SocketTimeoutException|UnknownHostException e){if(++retries>=3)throw e;}
                Thread.sleep(5000);
            }
            if(current==s&&"WAITING".equals(s.phase))finish(s,false,"No request received before expiry.");
        }catch(InterruptedException e){Thread.currentThread().interrupt();}
        catch(Exception e){finish(s,false,"Private mailbox unavailable. Check connection and token permissions.");}
    }
    private void upload(Slot s){
        try{
            if(current!=s||finished(s)||Thread.currentThread().isInterrupted())return;
            verifyPrivate(s);
            String report="JB_PLAYER_LAB_REPORT "+s.key+"\nCommand: "+s.command+"\nResult: "+s.result+"\n"+IntelligenceLab.remoteSnapshot();
            if(current!=s||finished(s)||Thread.currentThread().isInterrupted())return;
            api(s,"/issues/"+s.issue+"/comments",new JSONObject().put("body",report));
            finish(s,true,"Sanitized player QA report uploaded. Session ended.");
        }catch(Exception e){finish(s,false,"Player QA report upload failed. Use JB Intelligence Lab to export locally.");}
    }
    private static void verifyPrivate(Slot s)throws Exception{JSONObject repo=api(s,"",null);if(!repo.optBoolean("private")||!REPO.equalsIgnoreCase(repo.optString("full_name")))throw new IOException("private repository required");}
    private static JSONObject api(Slot s,String path,JSONObject body)throws Exception{
        String secret=s.secret;if(secret==null)throw new IOException("session ended");
        HttpURLConnection c=(HttpURLConnection)new URL(API+path).openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(8000);c.setReadTimeout(8000);
        c.setRequestProperty("Authorization","Bearer "+secret);c.setRequestProperty("Accept","application/vnd.github+json");c.setRequestProperty("X-GitHub-Api-Version","2022-11-28");
        try{if(body!=null){c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");try(OutputStream out=c.getOutputStream()){out.write(body.toString().getBytes(StandardCharsets.UTF_8));}}
            int code=c.getResponseCode();if(code!=200&&code!=201)throw new IOException("mailbox HTTP status");
            ByteArrayOutputStream bytes=new ByteArrayOutputStream();try(InputStream in=c.getInputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){bytes.write(b,0,n);if(bytes.size()>1_000_000)throw new IOException("response too large");}}
            return new JSONObject(bytes.toString("UTF-8"));
        }finally{c.disconnect();}
    }
    @Override public void onDestroy(){main.removeCallbacksAndMessages(null);worker.shutdownNow();if(owned!=null&&current==owned&&!finished(owned))finish(owned,false,"QA stopped by Android. Start a new session.");super.onDestroy();}
}
