package com.jb.inspector;

import android.app.*;
import android.content.*;
import android.os.*;
import java.io.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.*;

public class AuditService extends Service {
    static volatile boolean running=false;
    static volatile String status="Ready — choose a scan mode";
    static final int ID=210;
    final AtomicBoolean stop=new AtomicBoolean();
    volatile PowerManager.WakeLock wake;
    @Override public IBinder onBind(Intent i){return null;}
    @Override public void onCreate(){super.onCreate();if(Build.VERSION.SDK_INT>=26){NotificationChannel ch=new NotificationChannel("audit","Server audit progress",NotificationManager.IMPORTANCE_LOW);getSystemService(NotificationManager.class).createNotificationChannel(ch);}}
    Notification notification(String message,boolean active){
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,InspectorActivity.class),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"audit"):new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle("JB Universal Stream Inspector 4.3").setContentText(message).setContentIntent(open).setOnlyAlertOnce(true).setOngoing(active).setStyle(new Notification.BigTextStyle().bigText(message));
        if(active){PendingIntent halt=PendingIntent.getService(this,1,new Intent(this,AuditService.class).setAction("STOP"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);b.addAction(android.R.drawable.ic_menu_close_clear_cancel,"Stop & save",halt);}
        return b.build();
    }
    long lastNotice;
    void update(String s){status=s;long now=SystemClock.elapsedRealtime();if(now-lastNotice>=1500){lastNotice=now;getSystemService(NotificationManager.class).notify(ID,notification(s,true));}}
    @Override public int onStartCommand(Intent i,int flags,int startId){
        if(i==null){stopSelf();return START_NOT_STICKY;}
        if("STOP".equals(i.getAction())){stop.set(true);status="Stopping after current request";if(!running)stopSelf();return START_NOT_STICKY;}
        if(running)return START_NOT_STICKY;
        if(!"SCAN".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
        running=true;stop.set(false);status="Preparing background scan";
        startForeground(ID,notification(status,true));
        PowerManager pm=(PowerManager)getSystemService(POWER_SERVICE);wake=pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"jb:server-audit");wake.acquire(5*60*60*1000L+45*60*1000L);
        final String url=i.getStringExtra("url"),mac=i.getStringExtra("mac");final int budget=i.getIntExtra("budget",1500),mode=i.getIntExtra("mode",0);
        final boolean clear=i.getBooleanExtra("http",false),deep=i.getBooleanExtra("deep",true),detail=i.getBooleanExtra("detail",false),epg=i.getBooleanExtra("epg",false),again=i.getBooleanExtra("resume",false),wifi=i.getBooleanExtra("wifi",true);
        new Thread(()->{
            String result;
            try{InspectorActivity.Collector c=new InspectorActivity.Collector(url,mac,budget,clear,stop,this::update);result=c.run(getFilesDir(),deep,detail,epg,again,mode,wifi,this);}
            catch(InspectorActivity.Collector.End e){result=e.getMessage();}
            catch(Exception e){result="Audit could not continue ("+e.getClass().getSimpleName()+"). Export saved data or retry.";}
            final String done=result;new Handler(Looper.getMainLooper()).post(()->{release();running=false;status=done;stopForeground(STOP_FOREGROUND_REMOVE);try{getSystemService(NotificationManager.class).notify(ID,notification(done,false));}catch(Exception ignored){}stopSelf();});
        },"jb-audit").start();
        // Finish before the normal Android 15 data-sync service time limit.
        new Handler(Looper.getMainLooper()).postDelayed(()->{if(running)stop.set(true);},5*60*60*1000L+40*60*1000L);
        return START_NOT_STICKY;
    }
    void release(){PowerManager.WakeLock w=wake;if(w!=null&&w.isHeld())w.release();}
    @Override public void onTimeout(int startId,int fgsType){stop.set(true);status="Android background time limit; resume checkpoint manually";release();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
    @Override public void onDestroy(){stop.set(true);release();super.onDestroy();}
    static void export(File dir,OutputStream out)throws IOException{
        try(ZipOutputStream z=new ZipOutputStream(out)){
            for(String[] pair:new String[][]{{"audit.jsonl","catalog.jsonl"},{"audit-summary.json","summary.json"},{"stream-report.json","latest-stream-report.json"},{"stream-history.json","stream-history.json"}}){
                File f=new File(dir,pair[0]);if(!f.isFile())continue;z.putNextEntry(new ZipEntry(pair[1]));try(InputStream in=new FileInputStream(f)){byte[] b=new byte[16384];int n;while((n=in.read(b))!=-1)z.write(b,0,n);}z.closeEntry();
            }
        }
    }
}
