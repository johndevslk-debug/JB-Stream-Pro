package com.jb.streampro;
import android.app.*;
import android.content.*;
import android.os.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class VodScanService extends Service {
    static final String CHANNEL="sports_scan", FILE="jb_english_sports_channel_list.json", LIVE_FILE=FILE;
    static volatile boolean running=false, stop=false;
    private volatile Thread worker;
    private PowerManager.WakeLock lock;
    private final String[] ids={"28","29","129","131","133","135"};
    private final String[] labels={"Tamil TV Shows","Tamil Web Series","Netflix Tamil Series","Prime Tamil Series","Hotstar Tamil Series","Aha Tamil Series"};
    public IBinder onBind(Intent i){return null;}
    public void onCreate(){super.onCreate();if(Build.VERSION.SDK_INT>=26)getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL,"English sports catalogue scan",NotificationManager.IMPORTANCE_LOW));}
    private Notification notification(String msg,boolean active){
        Intent open=new Intent(this,VodInspectorActivity.class);
        PendingIntent pi=PendingIntent.getActivity(this,1,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle("JB Sports Inspector").setContentText(msg).setStyle(new Notification.BigTextStyle().bigText(msg)).setContentIntent(pi).setOngoing(active).setOnlyAlertOnce(true);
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
        worker=new Thread(()->scan(url,mac,fresh),"sports-catalogue");worker.start();return START_NOT_STICKY;
    }
    private File dir(){File d=new File(getCacheDir(),"catalogue_share");d.mkdirs();return d;}
    private File checkpoint(){return new File(getNoBackupFilesDir(),"sports-inspector-checkpoint.json");}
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
        String result="Scan interrupted — start again";
        try{
            PortalClient p=new PortalClient(url,mac);
            status("Connecting to provider");p.authenticate(this::status);
            JSONObject live=new JSONObject();
            scanLive(p,live);
            JSONObject out=new JSONObject();out.put("schema_version",1);out.put("live_tv",live);
            out.put("privacy","Channel metadata only; no playback links, session tokens or credentials");
            out.put("exported_at_ms",System.currentTimeMillis());
            write(new File(dir(),LIVE_FILE),out);
            result=live.optBoolean("complete")?"Scan complete — "+live.optInt("retrieved")+" English sports candidates; "+live.optInt("review_count")+" need review": "Partial scan — start again to refresh";
        }catch(Exception e){result=connectionError(e)+" — start again";}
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
    private static boolean has(String s,String pattern){return java.util.regex.Pattern.compile(pattern,java.util.regex.Pattern.CASE_INSENSITIVE|java.util.regex.Pattern.UNICODE_CASE).matcher(s).find();}
    private static String type(String name,String category){
        String t=name+" "+category;
        if(has(t,"\\b(cricket|willow|ipl|bbl|psl|ashes|icc)\\b"))return "Cricket";
        if(has(t,"\\b(football|soccer|fifa|uefa|premier league|la liga|bundesliga|serie a|epl|laliga)\\b"))return "Football";
        return "Other Sports";
    }
    private static int rank(String t){return t.equals("Cricket")?0:t.equals("Football")?1:2;}
    private void scanLive(PortalClient p,JSONObject live)throws Exception{
        status("Live TV • downloading channel groups");
        Map<String,String> groups=p.refreshGenreSnapshot();
        JSONObject genres=new JSONObject();live.put("filter","english_sports");
        live.put("groups",genres);
        status("Live TV • downloading channel names");
        Object raw=p.intelligenceChannels();
        JSONObject env=raw instanceof JSONObject?(JSONObject)raw:null;
        JSONArray data=raw instanceof JSONArray?(JSONArray)raw:env==null?null:env.optJSONArray("data");
        if(data==null)throw new IOException("unsupported channel list");
        int total=env==null?-1:env.optInt("total_items",-1);
        ArrayList<JSONObject> selected=new ArrayList<>(), review=new ArrayList<>();
        Set<String> seen=new HashSet<>();int duplicates=0,invalid=0,excluded=0,processed=0;
        for(int j=0;j<data.length()&&!stop;j++){
            processed++;
            JSONObject row=data.optJSONObject(j);if(row==null){invalid++;continue;}
            String name=row.optString("name",row.optString("title","")).trim();
            String id=row.optString("id","").trim();
            if(name.isEmpty()||id.isEmpty()){invalid++;continue;}
            String group=row.optString("tv_genre_id",row.optString("genre_id",""));
            String category=groups.getOrDefault(group,"");
            StringBuilder languages=new StringBuilder();for(String field:new String[]{"language","languages","audio_language","audio_languages","lang","language_name"}){Object value=row.opt(field);if(value!=null&&value!=JSONObject.NULL)languages.append(" ").append(value.toString());}
            String lang=languages.toString(), text=name+" "+category;
            boolean sport=has(text,"\\b(sports?|cricket|football|soccer|fifa|uefa|espn|eurosport|willow|dazn|tsn|sportsnet|supersport|sky sports|tnt sports|fox sports|golf|tennis|rugby|motorsport|racing|nba|nfl|nhl|mlb|ufc|wwe|f1|formula 1|olympics|bein|t20|ipl|bbl|psl)\\b");
            if(!sport||row.optInt("is_radio",0)==1){excluded++;continue;}
            boolean foreign=has(text+" "+lang,"\\b(tamil|tam|ta|hindi|hin|hi|telugu|tel|te|malayalam|mal|ml|kannada|kan|kn|bengali|ben|bn|urdu|urd|ur|arabic|ara|ar|french|fra|fr|spanish|spa|es|portuguese|por|pt|german|deu|de|italian|ita|it|turkish|tur|tr|russian|rus|ru|punjabi|pan|pa|chinese|zho|zh|polish|pol|pl|sinhalese|sinhala|si|tha|thai)\\b|[\\u0B80-\\u0BFF]");
            boolean english=has(text+" "+lang,"\\b(english|eng|en)\\b");
            boolean knownEnglish=has(name,"\\b(sky sports|tnt sports|willow|tsn|sportsnet|espn|fox sports|star sports|premier sports|golf channel|tennis channel|nbc sports|cbs sports|bt sport)\\b");
            if(foreign&&!english){excluded++;continue;}
            JSONObject o=new JSONObject();
            for(String k:new String[]{"id","name","title","number","tv_genre_id","genre_id","genres_str","genre","language","languages","audio_language","audio_languages","lang","language_name","country","hd","added","archive","tv_archive_duration","is_radio"}){
                Object v=row.opt(k);
                if(v instanceof String||v instanceof JSONArray){String a=v.toString().replaceAll("(?i)https?://\\S+","[link omitted]");o.put(k,a.length()>500?a.substring(0,500):a);}
                else if(v instanceof Number||v instanceof Boolean)o.put(k,v);
            }
            o.put("provider_category",category.replaceAll("(?i)https?://\\S+","[link omitted]"));
            o.put("sport_type",type(name,category));
            o.put("has_logo",!row.optString("logo","").isEmpty()||!row.optString("logo_url","").isEmpty()||!row.optString("tv_logo","").isEmpty());
            o.put("language_evidence",english?"explicit_english_metadata":knownEnglish?"english_brand_inferred":"unknown");
            if(!seen.add(id)){duplicates++;continue;}
            if(!group.isEmpty())genres.put(group,o.optString("provider_category"));
            if(english&&!foreign||knownEnglish&&!foreign)selected.add(o);else review.add(o);
            if(j%250==0)status("Scanning "+(j+1)+" / "+data.length()+" • "+selected.size()+" candidates");
        }
        Comparator<JSONObject> order=Comparator.comparingInt((JSONObject o)->rank(o.optString("sport_type"))).thenComparing(o->o.optString("name",o.optString("title","")),String.CASE_INSENSITIVE_ORDER);
        selected.sort(order);review.sort(order);
        JSONArray rows=new JSONArray(), reviews=new JSONArray();for(JSONObject o:selected)rows.put(o);for(JSONObject o:review)reviews.put(o);
        live.put("rows",rows);live.put("review_rows",reviews);live.put("review_count",reviews.length());
        live.put("raw_count",data.length());live.put("processed",processed);live.put("retrieved",rows.length());live.put("duplicate_count",duplicates);live.put("invalid_count",invalid);live.put("reported_total",total);live.put("excluded_count",excluded);
        boolean ok=!stop&&invalid==0&&data.length()>0&&(total<0||data.length()>=total);
        live.put("complete",ok);live.put("status",stop?"paused":ok?(total<0?"all_channels_response_no_reported_total":"reported_total_reached"):"shortfall_or_invalid_rows");
    }
    @Override public void onTimeout(int startId,int fgsType){stop=true;if(lock!=null&&lock.isHeld())lock.release();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
    public void onDestroy(){stop=true;super.onDestroy();}
}
