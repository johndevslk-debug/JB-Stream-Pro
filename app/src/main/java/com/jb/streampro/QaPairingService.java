package com.jb.streampro;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.*;
import org.json.JSONObject;
import java.util.concurrent.*;

/** A user-started, bounded mailbox sync. No playback or device control in this service. */
public final class QaPairingService extends Service {
    private static final String CHANNEL="jb_qa_pairing";
    private static final String STOP="com.jb.streampro.QA_STOP";
    private static final int NOTIFICATION_ID=18450;
    private static volatile Slot current;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private Slot owned;
    static final class Slot {
        final String key; final int issue; final long expiry;
        volatile PhoneDiagnosticActivity.Session session;
        volatile String phase="CHECKING", detail="Checking private mailbox…", mode="";
        volatile long claimedAt;
        Slot(PhoneDiagnosticActivity.Session s){session=s;key=s.key;issue=s.issue;expiry=s.expiry;}
    }
    static Slot peek(){return current;}
    static synchronized Slot launch(Context c,PhoneDiagnosticActivity.Session s){
        if(current!=null&&!"FAILED".equals(current.phase))throw new IllegalStateException("A test is already active");
        Slot slot=new Slot(s);current=slot;
        try{
            Intent i=new Intent(c,QaPairingService.class);
            if(Build.VERSION.SDK_INT>=26)c.startForegroundService(i);else c.startService(i);
            return slot;
        }catch(RuntimeException e){slot.session=null;current=null;throw e;}
    }
    static synchronized PhoneDiagnosticActivity.Session claim(Slot slot){
        if(current!=slot||!"READY".equals(slot.phase)||SystemClock.elapsedRealtime()>=slot.expiry)return null;
        PhoneDiagnosticActivity.Session s=slot.session;
        if(s==null)return null;
        slot.claimedAt=SystemClock.elapsedRealtime();slot.phase="CLAIMED";
        // Only the visible Activity owns the test credentials once claimed.
        slot.session=null;return s;
    }
    static synchronized void dismiss(Context c,Slot slot){
        if(current!=slot)return;
        current=null;slot.session=null;c.stopService(new Intent(c,QaPairingService.class));
    }
    private static synchronized void fail(Slot slot,String message){
        if(current!=slot)return;
        slot.session=null;slot.detail=message;slot.phase="FAILED";
    }
    @Override public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(intent!=null&&STOP.equals(intent.getAction())){
            Slot slot=current;if(slot!=null)fail(slot,"QA session stopped from notification.");
            stopForeground(true);stopSelf();return START_NOT_STICKY;
        }
        Slot slot=current;if(slot==null){stopSelf();return START_NOT_STICKY;}
        NotificationManager manager=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
        if(Build.VERSION.SDK_INT>=26)manager.createNotificationChannel(new NotificationChannel(CHANNEL,"JB remote QA pairing",NotificationManager.IMPORTANCE_LOW));
        Intent open=new Intent(this,PhoneDiagnosticActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent openApp=PendingIntent.getActivity(this,1845,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop=PendingIntent.getService(this,1846,new Intent(this,QaPairingService.class).setAction(STOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);
        Notification notification=b.setSmallIcon(android.R.drawable.stat_sys_upload).setContentTitle("JB Stream Pro: QA active")
            .setContentText("One authorized test. Return to Device QA to run it.").setContentIntent(openApp)
            .setOngoing(true).addAction(android.R.drawable.ic_menu_close_clear_cancel,"Stop QA",stop).build();
        if(Build.VERSION.SDK_INT>=29)startForeground(NOTIFICATION_ID,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);else startForeground(NOTIFICATION_ID,notification);
        if(owned!=slot){owned=slot;worker.submit(()->poll(slot));main.post(watchdog);}
        return START_NOT_STICKY;
    }
    private final Runnable watchdog=new Runnable(){@Override public void run(){
        Slot slot=owned;if(slot==null)return;
        if(current!=slot||"FAILED".equals(slot.phase)){stopForeground(true);stopSelf();return;}
        long now=SystemClock.elapsedRealtime();
        if(("CLAIMED".equals(slot.phase)&&now-slot.claimedAt>150_000)||(!"CLAIMED".equals(slot.phase)&&now>=slot.expiry)){
            fail(slot,"QA session expired. Start a new session.");stopForeground(true);stopSelf();return;
        }
        main.postDelayed(this,500);
    }};
    private void poll(Slot slot){
        PhoneDiagnosticActivity.Session s=slot.session;
        if(s==null)return;
        try{
            PhoneDiagnosticActivity.verifyPrivate(s);
            JSONObject initial=PhoneDiagnosticActivity.api(s,"/issues/"+s.issue,null);
            if(initial.has("pull_request")||!"open".equals(initial.optString("state")))throw new java.io.IOException("issue");
            if(current!=slot||"FAILED".equals(slot.phase))return;
            slot.phase="WAITING";
            int consecutiveErrors=0;
            while(current==slot&&"WAITING".equals(slot.phase)&&SystemClock.elapsedRealtime()<slot.expiry&&!Thread.currentThread().isInterrupted()){
                try{
                    PhoneDiagnosticActivity.verifyPrivate(s);
                    JSONObject item=PhoneDiagnosticActivity.api(s,"/issues/"+s.issue,null);
                    JSONObject author=item.optJSONObject("user");
                    String body=item.optString("body").trim();
                    if(!item.has("pull_request")&&"open".equals(item.optString("state"))&&author!=null&&
                        "johndevslk-debug".equalsIgnoreCase(author.optString("login"))&&
                        body.matches("JB_DIAGNOSTIC_REQUEST "+s.key+"( LIVE| CATALOGUE| VOD)?")){
                        synchronized(QaPairingService.class){if(current==slot&&"WAITING".equals(slot.phase)&&SystemClock.elapsedRealtime()<slot.expiry){
                            slot.mode=body.endsWith(" CATALOGUE")?"CATALOGUE":body.endsWith(" VOD")?"VOD":"LIVE";slot.phase="READY";}}
                        return;
                    }
                    consecutiveErrors=0;
                }catch(java.net.SocketTimeoutException | java.net.UnknownHostException e){
                    if(++consecutiveErrors>=3)throw e;
                }
                Thread.sleep(5000);
            }
            if(current==slot&&"WAITING".equals(slot.phase))fail(slot,"No request arrived before expiry.");
        }catch(InterruptedException e){Thread.currentThread().interrupt();}
        catch(Exception e){if(current==slot)fail(slot,"Private mailbox unavailable. Check connection and token permissions.");}
    }
    @Override public void onDestroy(){
        main.removeCallbacksAndMessages(null);worker.shutdownNow();
        if(owned!=null&&current==owned&&!"FAILED".equals(owned.phase))fail(owned,"QA connection stopped by Android. Start a new session.");
        super.onDestroy();
    }
}
