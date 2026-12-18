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

/** User-started autonomous QA session, limited to the player's allowlisted operations. */
public final class PlayerLabBridgeService extends Service {
    private static final String REPO="johndevslk-debug/JB-Stream-Pro-Diagnostics";
    private static final String API="https://api.github.com/repos/"+REPO;
    private static final String CHANNEL="jb_player_lab";
    private static final String STOP="com.jb.streampro.PLAYER_LAB_STOP";
    private static final long WAIT_MS=900_000,AUDIT_MS=3_300_000,AUDIT_START_MS=300_000;
    private static final int MAX_COMMANDS=30;
    private static volatile Slot current;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private Slot owned;
    private volatile boolean uploading;
    static final Set<String> COMMANDS=Collections.unmodifiableSet(new HashSet<>(Arrays.asList("SNAPSHOT","HOME","CONNECT","OPEN_TAMIL_LIVE","OPEN_SPORTS_LIVE","NEXT_CHANNEL","PREVIOUS_CHANNEL","OPEN_TAMIL_MOVIES","OPEN_TAMIL_4K","OPEN_SPORTS_VOD","OPEN_TAMIL_SHOWS","OPEN_TAMIL_SERIALS","NEXT_MOVIE_PAGE","PLAY_FIRST_MOVIE","PAUSE","RESUME","SEEK_FORWARD_30","SEEK_BACK_10","STOP_PLAYBACK","UI_AUDIT","END_SESSION")));
    static final class Slot {
        final String key;final int issue;final long expiry,startBy;final boolean auditOnly,categoryOnly,includeTitles;
        volatile String secret,phase="CHECKING",detail="Checking private mailbox…",command="",requestId="",result="",auditCsv="";
        final Set<String> seen=new HashSet<>(); volatile int completed; volatile long reportAt,claimedAt;
        Slot(String secret,int issue,boolean auditOnly){this(secret,issue,auditOnly,false,false);}
        Slot(String secret,int issue,boolean auditOnly,boolean categoryOnly,boolean includeTitles){
            this(secret,issue,auditOnly,categoryOnly,includeTitles,SystemClock.elapsedRealtime());
        }
        Slot(String secret,int issue,boolean auditOnly,boolean categoryOnly,boolean includeTitles,long now){
            this.categoryOnly=categoryOnly;this.includeTitles=categoryOnly&&includeTitles;
            byte[] bytes=new byte[12];new SecureRandom().nextBytes(bytes);StringBuilder b=new StringBuilder();
            for(byte x:bytes)b.append(String.format(Locale.ROOT,"%02x",x&255));key=b.toString();this.secret=secret;this.issue=issue;this.auditOnly=auditOnly;expiry=now+(auditOnly&&!categoryOnly?AUDIT_MS:WAIT_MS);startBy=now+(auditOnly?AUDIT_START_MS:WAIT_MS);}
    }
    static Slot peek(){return current;}
    static boolean finished(Slot s){return s==null||"DONE".equals(s.phase)||"FAILED".equals(s.phase);}
    static synchronized Slot launch(Context c,int issue,String secret){return launch(c,issue,secret,false);}
    static synchronized Slot launch(Context c,int issue,String secret,boolean auditOnly){
        return launchMode(c,issue,secret,auditOnly,false,false);
    }
    static synchronized Slot launchCategory(Context c,int issue,String secret,boolean includeTitles){
        return launchMode(c,issue,secret,true,true,includeTitles);
    }
    private static Slot launchMode(Context c,int issue,String secret,boolean auditOnly,boolean categoryOnly,boolean includeTitles){
        if(!finished(current))throw new IllegalStateException("Player QA already active");
        Slot s=new Slot(secret,issue,auditOnly,categoryOnly,includeTitles);current=s;if(!auditOnly){IntelligenceLab.start();IntelligenceLab.memory();}
        try{Intent i=new Intent(c,PlayerLabBridgeService.class);if(Build.VERSION.SDK_INT>=26)c.startForegroundService(i);else c.startService(i);return s;}
        catch(RuntimeException e){s.secret=null;s.phase="FAILED";s.detail="Cannot start pairing";IntelligenceLab.stop();throw e;}
    }
    static boolean allowed(Slot s,String cmd) {
        if("END_SESSION".equals(cmd))return true;
        if(s.categoryOnly)return "START_CATEGORY_AUDIT".equals(cmd);
        if(s.auditOnly)return "START_CHANNEL_AUDIT".equals(cmd)||"START_AUDIT_SAMPLE".equals(cmd);
        return COMMANDS.contains(cmd);
    }
    static synchronized void finishCategory(Slot s,String status,org.json.JSONObject report){
        if(!s.categoryOnly||!executing(s))return;
        String data=report==null?"":report.toString();
        if(data.length()>40000){status="report_too_large";data="";}
        completeAudit(s,status,data);
    }
    static synchronized boolean approve(Slot s){
        if(current!=s||!allowed(s,s.command)||!"REQUESTED".equals(s.phase)||SystemClock.elapsedRealtime()>=s.expiry||(s.auditOnly&&SystemClock.elapsedRealtime()>=s.startBy))return false;
        s.claimedAt=SystemClock.elapsedRealtime();s.phase="EXECUTING";return true;
    }
    static synchronized void complete(Slot s,String result,long delay){
        if(current!=s||!"EXECUTING".equals(s.phase))return;
        s.result=result;s.reportAt=SystemClock.elapsedRealtime()+Math.min(18_000,Math.max(0,delay));s.phase="REPORT";
    }
    static synchronized void completeAudit(Slot s,String result,String csv){
        if(current!=s||!s.auditOnly||!"EXECUTING".equals(s.phase))return;
        // Send only the bounded, locally sanitized technical report; no playback data or credentials.
        if(csv==null||csv.length()>450_000){s.auditCsv="";s.result="report_too_large; export local CSV";}
        else{s.auditCsv=csv;s.result=result;}
        s.reportAt=SystemClock.elapsedRealtime();s.phase="REPORT";
    }
    static boolean auditTimeRemaining(Slot s){return executing(s)&&SystemClock.elapsedRealtime()<s.expiry-60_000;}
    static synchronized void decline(Slot s){
        if(current==s&&"REQUESTED".equals(s.phase)){s.result="declined";s.reportAt=SystemClock.elapsedRealtime();s.phase="REPORT";}
    }
    static boolean executing(Slot s){return current==s&&"EXECUTING".equals(s.phase)&&SystemClock.elapsedRealtime()<s.expiry;}
    static synchronized void cancel(Context c){
        Slot s=current;if(!finished(s))finish(s,false,"Player QA stopped locally.");
        c.stopService(new Intent(c,PlayerLabBridgeService.class));
    }
    private static synchronized void finish(Slot s,boolean ok,String detail){
        if(current!=s||finished(s))return;s.secret=null;
        s.detail=detail;s.auditCsv="";s.phase=ok?"DONE":"FAILED";if(IntelligenceLab.active())IntelligenceLab.stop();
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
            .setContentText(s.categoryOnly?"One category audit • 15 min maximum • Stop anytime":s.auditOnly?"Authorized channel audit • 55 min maximum • Stop anytime":"Authorized player QA session • 15 min maximum • Stop anytime").setContentIntent(openApp)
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
        if(s.auditOnly&&("CHECKING".equals(s.phase)||"WAITING".equals(s.phase)||"REQUESTED".equals(s.phase))&&now>=s.startBy){finish(s,false,"Audit request window expired. Start a new session.");stopForeground(true);stopSelf();return;}
        if(!s.auditOnly&&"EXECUTING".equals(s.phase)&&now-s.claimedAt>30_000){complete(s,"timeout",0);}
        if("REPORT".equals(s.phase)&&!uploading&&now>=s.reportAt){uploading=true;worker.submit(()->upload(s));}
        main.postDelayed(this,400);
    }};
    private void poll(Slot s){
        try{
            verifyPrivate(s);JSONObject initial=api(s,"/issues/"+s.issue,null);
            if(initial.has("pull_request")||!"open".equals(initial.optString("state")))throw new IOException("issue");
            synchronized(PlayerLabBridgeService.class){if(current!=s||finished(s))return;s.phase="WAITING";s.detail=s.categoryOnly?"Ready for one category check. Keep this page visible.":s.auditOnly?"Channel audit QA ready. Keep player visible; waiting for one audit request.":"Autonomous QA active. Keep the player visible for controls.";}
            int retries=0;
            while(current==s&&"WAITING".equals(s.phase)&&SystemClock.elapsedRealtime()<s.expiry&&!Thread.currentThread().isInterrupted()){
                try{
                    verifyPrivate(s);JSONObject item=api(s,"/issues/"+s.issue,null);JSONObject author=item.optJSONObject("user");String body=item.optString("body").trim();
                    String prefix="JB_PLAYER_LAB_REQUEST "+s.key+" ";
                    if(!item.has("pull_request")&&"open".equals(item.optString("state"))&&author!=null&&"johndevslk-debug".equalsIgnoreCase(author.optString("login"))&&body.startsWith(prefix)){
                        String[] parts=body.substring(prefix.length()).split(" ");
                        if(parts.length==2&&parts[0].matches("[A-Za-z0-9_-]{1,24}")&&allowed(s,parts[1])){
                            synchronized(PlayerLabBridgeService.class){
                                if(current!=s||!"WAITING".equals(s.phase)||SystemClock.elapsedRealtime()>=s.expiry)return;
                                if(s.seen.add(parts[0])){
                                    s.requestId=parts[0];s.command=parts[1];s.result="";
                                    if("SNAPSHOT".equals(s.command)||"END_SESSION".equals(s.command)){
                                        s.result="SNAPSHOT".equals(s.command)?"snapshot":"session_ended";s.reportAt=SystemClock.elapsedRealtime();s.phase="REPORT";
                                    }else{s.detail="Running authorized player test: "+s.command;s.phase="REQUESTED";}
                                    return;
                                }
                            }
                        }
                    }
                    retries=0;
                }catch(SocketTimeoutException|UnknownHostException e){if(++retries>=3)throw e;}
                Thread.sleep(3000);
            }
            if(current==s&&"WAITING".equals(s.phase))finish(s,false,"QA session expired.");
        }catch(InterruptedException e){Thread.currentThread().interrupt();}
        catch(Exception e){finish(s,false,"Private mailbox unavailable. Check connection and token permissions.");}
    }
    private void upload(Slot s){
        boolean more=false;
        try{
            if(current!=s||finished(s)||Thread.currentThread().isInterrupted())return;
            verifyPrivate(s);
            String report=(s.categoryOnly?"JB_CATEGORY_REPORT v1":"JB_PLAYER_LAB_REPORT "+s.key)+"\nRequest: "+s.requestId+"\nCommand: "+s.command+"\nResult: "+s.result+"\n"+(s.categoryOnly?"Category sample only. No playback.":s.auditOnly?"Channel audit technical report. Spoken language and broadcast identity require review.":IntelligenceLab.remoteSnapshot());
            if(current!=s||finished(s)||Thread.currentThread().isInterrupted())return;
            if(s.categoryOnly){
                if(!s.auditCsv.isEmpty())report+="\n```json\n"+s.auditCsv+"\n```";
                if(current!=s||finished(s)||SystemClock.elapsedRealtime()>=s.expiry)return;
                api(s,"/issues/"+s.issue+"/comments",new JSONObject().put("body",report));
            }else if(s.auditOnly&&!s.auditCsv.isEmpty()){
                // Chunk only on row boundaries when practical. The concatenated parts reproduce the CSV.
                ArrayList<String> parts=new ArrayList<>();StringBuilder part=new StringBuilder();
                for(String line:s.auditCsv.split("\n",-1)){if(part.length()>0&&part.length()+line.length()>12_000){parts.add(part.toString());part.setLength(0);}part.append(line).append('\n');}
                if(part.length()>0)parts.add(part.toString());
                for(int n=0;n<parts.size();n++){
                    if(current!=s||finished(s)||Thread.currentThread().isInterrupted())return;
                    verifyPrivate(s);api(s,"/issues/"+s.issue+"/comments",new JSONObject().put("body",report+"\nCSV_PART "+(n+1)+"/"+parts.size()+"\n"+parts.get(n)));
                }
            }else api(s,"/issues/"+s.issue+"/comments",new JSONObject().put("body",report));
            synchronized(PlayerLabBridgeService.class){
                if(current!=s||finished(s))return;s.completed++;
                if(s.auditOnly||"END_SESSION".equals(s.command)||s.completed>=MAX_COMMANDS||SystemClock.elapsedRealtime()>=s.expiry)finish(s,true,s.categoryOnly?"Private category session closed ("+s.result+").":s.auditOnly?"Channel audit report uploaded to private issue.":"QA session completed; "+s.completed+" report(s).");
                else{s.detail="Report uploaded. Waiting for next test ("+s.completed+"/"+MAX_COMMANDS+").";s.phase="WAITING";more=true;}
            }
        }catch(Exception e){finish(s,false,s.categoryOnly?"Upload failed. Use Share local report.":"Player QA report upload failed. Export the local Intelligence Lab report.");}
        finally{uploading=false;if(more&&current==s&&!finished(s))worker.submit(()->poll(s));}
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
