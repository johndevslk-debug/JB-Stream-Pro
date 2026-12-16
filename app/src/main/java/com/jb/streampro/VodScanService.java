package com.jb.streampro;
import android.app.*;
import android.content.*;
import android.os.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class VodScanService extends Service {
    static final String CHANNEL="vod_scan", FILE="jb_complete_vod_catalogue.json", LIVE_FILE="jb_complete_channel_list.json";
    static volatile boolean running=false, stop=false;
    private volatile Thread worker;
    private PowerManager.WakeLock lock;
    private final String[] ids={"28","29","129","131","133","135"};
    private final String[] labels={"Tamil TV Shows","Tamil Web Series","Netflix Tamil Series","Prime Tamil Series","Hotstar Tamil Series","Aha Tamil Series"};
    public IBinder onBind(Intent i){return null;}
    public void onCreate(){super.onCreate();if(Build.VERSION.SDK_INT>=26)getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL,"VOD catalogue scan",NotificationManager.IMPORTANCE_LOW));}
    private Notification notification(String msg,boolean active){
        Intent open=new Intent(this,VodInspectorActivity.class);
        PendingIntent pi=PendingIntent.getActivity(this,1,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle("JB VOD Inspector").setContentText(msg).setStyle(new Notification.BigTextStyle().bigText(msg)).setContentIntent(pi).setOngoing(active).setOnlyAlertOnce(true);
        if(active){Intent s=new Intent(this,VodScanService.class).setAction("stop");b.addAction(android.R.drawable.ic_menu_close_clear_cancel,"Stop",PendingIntent.getService(this,2,s,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));}
        return b.build();
    }
    private void status(String msg){getSharedPreferences("scan_status",MODE_PRIVATE).edit().putString("message",msg).apply();getSystemService(NotificationManager.class).notify(83,notification(msg,true));}
    public int onStartCommand(Intent i,int flags,int id){
        if(i==null){stopSelf();return START_NOT_STICKY;}
        if("stop".equals(i.getAction())){stop=true;return START_NOT_STICKY;}
        if(running)return START_NOT_STICKY;
        startForeground(83,notification("Starting catalogue scan",true));
        running=true;stop=false;
        String url=i.getStringExtra("url"),mac=i.getStringExtra("mac");boolean fresh=i.getBooleanExtra("fresh",false);
        lock=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"JBInspector:scan");
        lock.acquire(4*60*60*1000L);
        worker=new Thread(()->scan(url,mac,fresh),"vod-catalogue");worker.start();return START_NOT_STICKY;
    }
    private File dir(){File d=new File(getCacheDir(),"catalogue_share");d.mkdirs();return d;}
    private File checkpoint(){return new File(getNoBackupFilesDir(),"vod-inspector-checkpoint.json");}
    private void write(File f,JSONObject data)throws Exception{
        android.util.AtomicFile a=new android.util.AtomicFile(f);FileOutputStream out=a.startWrite();
        try{out.write(data.toString(2).getBytes(StandardCharsets.UTF_8));a.finishWrite(out);}catch(Exception e){a.failWrite(out);throw e;}
    }
    private JSONObject read(File f)throws Exception{try(FileInputStream in=new FileInputStream(f);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return new JSONObject(out.toString("UTF-8"));}}
    private String scope(String url,String mac)throws Exception{byte[] b=java.security.MessageDigest.getInstance("SHA-256").digest((url.trim()+"\n"+mac.trim().toUpperCase(Locale.ROOT)).getBytes(StandardCharsets.UTF_8));return android.util.Base64.encodeToString(b,android.util.Base64.NO_WRAP);}
    private JSONObject clean(JSONObject row,String category)throws Exception{
        JSONObject o=new JSONObject();o.put("requested_category_id",category);
        for(String key:new String[]{"id","movie_id","name","title","category_id","genre_id","genres_str","genre","description","language","audio_language","country","year","added","is_series","hd","time","rating_imdb","season_count","episode_count","seasons_count","episodes_count"}){
            Object v=row.opt(key);if(v instanceof String){String s=(String)v;s=s.replaceAll("(?i)https?://\\S+","[link omitted]");if(s.length()>4000)s=s.substring(0,4000);o.put(key,s);}else if(v instanceof Number||v instanceof Boolean)o.put(key,v);
        }
        o.put("has_poster",!row.optString("screenshot_uri","").isEmpty()||!row.optString("poster","").isEmpty());
        JSONArray a=row.optJSONArray("series");if(a!=null)o.put("reported_series_array_length",a.length());
        return o;
    }
    private String key(JSONObject row){return row.optString("id",row.optString("movie_id",""))+"|"+row.optString("name",row.optString("title",""));}
    private void scan(String url,String mac,boolean fresh){
        String result="Scan interrupted — reopen to resume";
        try{
            PortalClient p=new PortalClient(url,mac);status("Connecting to provider");p.authenticate(this::status);status("Authorized session and profile received");String scope=scope(url,mac);
            JSONObject state=new JSONObject();if(!fresh&&checkpoint().exists())try{JSONObject old=read(checkpoint());if(scope.equals(old.optString("scope")))state=old;}catch(Exception ignored){}
            state.put("scope",scope);JSONObject cats=state.optJSONObject("categories");if(cats==null){cats=new JSONObject();state.put("categories",cats);}
            JSONObject previousLive=state.optJSONObject("live_tv");if(previousLive!=null&&!"tamil_only".equals(previousLive.optString("filter")))state.remove("live_tv");
            write(checkpoint(),state);export(state,false);
            JSONObject live=state.optJSONObject("live_tv");
            if(live==null||!live.optBoolean("complete")||!"tamil_only".equals(live.optString("filter"))){
                live=new JSONObject();state.put("live_tv",live);
                try{if(!stop)scanLive(p,live);}catch(Exception e){live.put("complete",false);live.put("status","error_"+e.getClass().getSimpleName());}
                write(checkpoint(),state);export(state,false);
            }
            status("Connected • loading Tamil VOD categories");
            Map<String,String> available=p.movieCategories();
            for(int c=0;c<ids.length&&!stop;c++){
                String id=ids[c];JSONObject cat=cats.optJSONObject(id);if(cat==null){cat=new JSONObject();cats.put(id,cat);}
                cat.put("label",available.getOrDefault(id,labels[c]));if(cat.optBoolean("complete"))continue;
                JSONArray rows=cat.optJSONArray("rows");if(rows==null){rows=new JSONArray();cat.put("rows",rows);}
                if(!available.containsKey(id)){cat.put("status","category_not_returned");continue;}
                Set<String> seen=new HashSet<>();for(int j=0;j<rows.length();j++)seen.add(key(rows.getJSONObject(j)));
                int page=cat.optInt("next_page",1);int total=cat.optInt("reported_total",-1);
                cat.put("status","scanning");
                while(!stop&&page<=10000){
                    status(labels[c]+" • page "+page+" • "+rows.length()+" / "+(total<0?"?":total));
                    Object raw=null;for(int retry=0;retry<3&&!stop;retry++){try{raw=p.intelligenceVod(id,"0","0","",page);break;}catch(Exception e){if(retry==2)throw e;Thread.sleep(1500L*(retry+1));}}
                    if(stop)break;
                    JSONObject env=raw instanceof JSONObject?(JSONObject)raw:null;
                    JSONArray data=raw instanceof JSONArray?(JSONArray)raw:env==null?null:env.optJSONArray("data");
                    if(data==null)throw new IOException("unsupported catalogue response");
                    if(env!=null&&env.optInt("total_items",-1)>=0)total=env.optInt("total_items");
                    cat.put("reported_total",total);
                    int added=0;
                    for(int j=0;j<data.length();j++){JSONObject row=data.optJSONObject(j);if(row==null)continue;JSONObject clean=clean(row,id);if(seen.add(key(clean))){rows.put(clean);added++;}}
                    cat.put("retrieved",rows.length());
                    if(data.length()==0){boolean ok=total<0||rows.length()>=total;cat.put("complete",ok);cat.put("status",ok?"end_of_catalogue":"shortfall");break;}
                    if(added==0){boolean ok=total>=0&&rows.length()>=total;cat.put("complete",ok);cat.put("status",ok?"reported_total_reached":"repeated_page");break;}
                    page++;cat.put("next_page",page);write(checkpoint(),state);export(state,false);Thread.sleep(250);
                }
                if(!cat.optBoolean("complete")&&page>10000)cat.put("status","page_limit");
                if(stop)cat.put("status","paused");
                write(checkpoint(),state);export(state,false);
            }
            boolean complete=!stop&&live.optBoolean("complete");for(String id:ids){JSONObject c=cats.optJSONObject(id);if(c==null||!c.optBoolean("complete"))complete=false;}
            export(state,complete);result=complete?"Complete catalogue saved — open to share":stop?"Paused — open to resume":"Partial catalogue saved — review category status";
        }catch(Exception e){result=connectionError(e)+" — reopen to resume";}
        finally{running=false;if(lock!=null&&lock.isHeld())lock.release();getSharedPreferences("scan_status",MODE_PRIVATE).edit().putString("message",result).apply();stopForeground(STOP_FOREGROUND_REMOVE);getSystemService(NotificationManager.class).notify(83,notification(result,false));stopSelf();}
    }
    private String connectionError(Exception e){
        if(e instanceof java.net.SocketTimeoutException)return "Connection timed out";
        if(e instanceof java.net.UnknownHostException)return "Portal host could not be found";
        if(e instanceof javax.net.ssl.SSLException)return "Secure connection failed";
        String m=e.getMessage()==null?"":e.getMessage();
        for(String code:new String[]{"401","403","404","429","500","502","503"})if(m.contains("HTTP "+code))return "Provider returned HTTP "+code+(code.equals("401")||code.equals("403")?" (authorization denied)":"");
        if(m.contains("non-JSON"))return "Portal returned a web page instead of API JSON; check full API address";
        if(m.contains("No authorized session"))return "No authorized session received; verify MAC with provider";
        if(m.contains("profile"))return "Provider profile response invalid";
        if(m.contains("redirect"))return "Portal redirected to an unsupported endpoint";
        if(e instanceof java.net.ConnectException)return "Unable to reach portal";
        return "Scan interrupted ("+e.getClass().getSimpleName()+")";
    }
    private void scanLive(PortalClient p,JSONObject live)throws Exception{
        status("Live TV • downloading channel groups");
        Map<String,String> groups=p.refreshGenreSnapshot();
        JSONObject genres=new JSONObject();live.put("filter","tamil_only");
        live.put("groups",genres);
        if(stop){live.put("status","paused");return;}
        status("Live TV • detecting Tamil channels");
        Object raw=p.intelligenceChannels();
        JSONObject env=raw instanceof JSONObject?(JSONObject)raw:null;
        JSONArray data=raw instanceof JSONArray?(JSONArray)raw:env==null?null:env.optJSONArray("data");
        if(data==null)throw new IOException("unsupported channel list");
        int total=env==null?-1:env.optInt("total_items",-1);
        JSONArray rows=new JSONArray();Set<String> seen=new HashSet<>();int duplicates=0,invalid=0,excluded=0;
        for(int j=0;j<data.length();j++){
            if(stop){live.put("status","paused");return;}
            JSONObject row=data.optJSONObject(j);if(row==null){invalid++;continue;}
            JSONObject o=new JSONObject();
            for(String k:new String[]{"id","name","title","number","tv_genre_id","genre_id","genres_str","genre","language","languages","audio_language","audio_languages","lang","language_name","country","hd","added","archive","tv_archive_duration","is_radio"}){
                Object v=row.opt(k);
                if(v instanceof String){String a=((String)v).replaceAll("(?i)https?://\\\\S+","[link omitted]");o.put(k,a.length()>500?a.substring(0,500):a);}else if(v instanceof Number||v instanceof Boolean)o.put(k,v);
            }
            String group=o.optString("tv_genre_id",o.optString("genre_id",""));
            String category=groups.getOrDefault(group,"");
            StringBuilder languages=new StringBuilder();for(String field:new String[]{"language","languages","audio_language","audio_languages","lang","language_name"}){Object value=row.opt(field);if(value!=null&&value!=JSONObject.NULL)languages.append(" ").append(value.toString());}
            String name=o.optString("name",o.optString("title",""));
            PortalClient.Channel candidate=new PortalClient.Channel(name,"",o.optString("id",""),group,languages.toString());
            if(!TamilPackages.matches("tamil",candidate,category)){excluded++;continue;}
            if(!group.isEmpty())genres.put(group,category);
            o.put("provider_category",category);
            o.put("has_logo",!row.optString("logo","").isEmpty()||!row.optString("logo_url","").isEmpty()||!row.optString("tv_logo","").isEmpty());
            String channelId=o.optString("id","");String k=channelId.isEmpty()?key(o)+"|"+group+"|"+o.optString("number",""):channelId;
            if(seen.add(k))rows.put(o);else duplicates++;
        }
        live.put("rows",rows);live.put("raw_count",data.length());live.put("retrieved",rows.length());live.put("duplicate_count",duplicates);live.put("invalid_count",invalid);live.put("reported_total",total);live.put("excluded_non_tamil_or_unclassified_count",excluded);
        boolean ok=invalid==0&&(total<0||data.length()>=total)&&data.length()>0;
        live.put("complete",ok);live.put("status",ok?(total<0?"all_channels_response_no_reported_total":"reported_total_reached"):"shortfall_or_invalid_rows");
        status("Live TV • "+rows.length()+" Tamil channels saved");
    }
    private void export(JSONObject state,boolean complete)throws Exception{
        JSONObject out=new JSONObject();out.put("schema_version",1);out.put("complete",complete);out.put("scope","All available pages in six Tamil TV show and series categories plus Tamil-only live TV");out.put("privacy","No account credentials, playback links or artwork URLs; provider title metadata only");out.put("categories",state.getJSONObject("categories"));JSONObject live=state.optJSONObject("live_tv");if(live!=null){out.put("live_tv",live);JSONObject separate=new JSONObject();separate.put("schema_version",1);separate.put("live_tv",live);write(new File(dir(),LIVE_FILE),separate);}else new File(dir(),LIVE_FILE).delete();out.put("exported_at_ms",System.currentTimeMillis());write(new File(dir(),FILE),out);
    }
    @Override public void onTimeout(int startId,int fgsType){stop=true;if(lock!=null&&lock.isHeld())lock.release();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
    public void onDestroy(){stop=true;super.onDestroy();}
}
