package com.jb.streampro;
import android.app.*;
import android.content.*;
import android.os.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class VodScanService extends Service {
    static final String CHANNEL="vod_scan", FILE="jb_sports_vod_catalogue.json";
    static volatile boolean running=false, stop=false;
    private volatile Thread worker;
    private PowerManager.WakeLock lock;
    public IBinder onBind(Intent i){return null;}
    public void onCreate(){super.onCreate();if(Build.VERSION.SDK_INT>=26)getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL,"VOD catalogue scan",NotificationManager.IMPORTANCE_LOW));}
    private Notification notification(String msg,boolean active){
        Intent open=new Intent(this,VodInspectorActivity.class);
        PendingIntent pi=PendingIntent.getActivity(this,1,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);
        b.setSmallIcon(android.R.drawable.stat_sys_download).setContentTitle("JB Sports VOD Inspector").setContentText(msg).setStyle(new Notification.BigTextStyle().bigText(msg)).setContentIntent(pi).setOngoing(active).setOnlyAlertOnce(true);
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
    private File checkpoint(){return new File(getNoBackupFilesDir(),"sports-vod-checkpoint.json");}
    private void write(File f,JSONObject data)throws Exception{
        android.util.AtomicFile a=new android.util.AtomicFile(f);FileOutputStream out=a.startWrite();
        try{out.write(data.toString(2).getBytes(StandardCharsets.UTF_8));a.finishWrite(out);}catch(Exception e){a.failWrite(out);throw e;}
    }
    private JSONObject read(File f)throws Exception{try(FileInputStream in=new FileInputStream(f);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1)out.write(b,0,n);return new JSONObject(out.toString("UTF-8"));}}
    private String scope(String url,String mac)throws Exception{byte[] b=java.security.MessageDigest.getInstance("SHA-256").digest((url.trim()+"\n"+mac.trim().toUpperCase(Locale.ROOT)).getBytes(StandardCharsets.UTF_8));return android.util.Base64.encodeToString(b,android.util.Base64.NO_WRAP);}
    private JSONObject clean(JSONObject row,String category)throws Exception{
        JSONObject o=new JSONObject();o.put("requested_category_id",category);
        for(String key:new String[]{"id","movie_id","name","title","category_id","genre_id","genres_str","genre","description","language","languages","audio_language","audio_languages","country","year","added","is_series","hd","time","rating_imdb","season_count","episode_count","seasons_count","episodes_count"}){
            Object v=row.opt(key);if(v instanceof String){String s=(String)v;s=s.replaceAll("(?i)https?://\\S+","[link omitted]");if(s.length()>4000)s=s.substring(0,4000);o.put(key,s);}else if(v instanceof Number||v instanceof Boolean)o.put(key,v);
        }
        o.put("has_poster",!row.optString("screenshot_uri","").isEmpty()||!row.optString("poster","").isEmpty());
        JSONArray a=row.optJSONArray("series");if(a!=null)o.put("reported_series_array_length",a.length());
        return o;
    }
    private String key(JSONObject row){return row.optString("id",row.optString("movie_id",""))+"|"+row.optString("name",row.optString("title",""));}
    private static final java.util.regex.Pattern SPORT=java.util.regex.Pattern.compile("(?iu)\\b(sports?|cricket|football|soccer|rugby|basketball|baseball|hockey|tennis|golf|motorsport|formula\\s*1|f1|ipl|icc|bcci|bbl|psl|t20|odi|fifa|uefa|epl|nfl|nba|nhl|mlb|mls|wwe|ufc|boxing|wrestling|badminton|olympics?|premier league|la liga|bundesliga|serie a|world cup|champions league|super bowl|grand prix)\\b|கிரிக்கெட்|கால்பந்து|விளையாட்டு");
    private static final java.util.regex.Pattern REPLAY=java.util.regex.Pattern.compile("(?iu)\\b(highlights?|replays?|full match|full game|match recap|match day|matchday|innings|quarter.?final|semi.?final|vs\\.?|versus)\\b|சிறப்பம்சங்கள்");
    private static boolean sport(String x){return SPORT.matcher(x).find();}
    private static String language(JSONObject o,String label){
        String v=(o.optString("language")+" "+o.optString("languages")+" "+o.optString("audio_language")+" "+o.optString("audio_languages")).toLowerCase(Locale.ROOT);
        String title=(o.optString("name",o.optString("title",""))+" "+label).toLowerCase(Locale.ROOT);
        boolean ta=v.matches("(?s).*\\b(tamil|tam|ta)\\b.*")||v.contains("தமிழ்"),en=v.matches("(?s).*\\b(english|eng|en)\\b.*");
        if(ta&&en)return "tamil_and_english_metadata";if(ta)return "tamil_metadata";if(en)return "english_metadata";
        if(title.matches("(?s).*\\btamil\\b.*")||title.contains("தமிழ்"))return "tamil_title_or_category";
        if(title.matches("(?s).*\\benglish\\b.*"))return "english_title_or_category";
        return "unknown_or_other_review";
    }
    private JSONObject candidate(JSONObject o,String label)throws Exception{
        String title=o.optString("name",o.optString("title","")),genre=o.optString("genres_str")+" "+o.optString("genre"),desc=o.optString("description");
        boolean cat=sport(label),name=sport(title),g=sport(genre),d=sport(desc);
        if(!cat&&!name&&!g&&!d)return null;
        boolean replay=REPLAY.matcher(title).find();
        o.put("provider_category",label);o.put("language_evidence",language(o,label));
        o.put("sports_evidence",cat?"category":name?"title":g?"genre":"description_only");
        o.put("content_type",replay?"possible_match_replay_or_highlights":"sports_related_review");
        return o;
    }
    private void scan(String url,String mac,boolean fresh){
        String result="Scan interrupted — reopen to resume";
        try{
            PortalClient p=new PortalClient(url,mac);status("Connecting to provider");p.authenticate(this::status);
            String account=scope(url,mac);
            JSONObject state=new JSONObject();
            if(!fresh&&checkpoint().exists())try{JSONObject old=read(checkpoint());if(account.equals(old.optString("scope")))state=old;}catch(Exception ignored){}
            state.put("scope",account);JSONObject cats=state.optJSONObject("categories");if(cats==null){cats=new JSONObject();state.put("categories",cats);}
            Map<String,String> available=p.movieCategories();available.remove("*");
            List<String> ids=new ArrayList<>(available.keySet());ids.sort((a,b)->Boolean.compare(sport(available.get(b)),sport(available.get(a))));
            state.put("available_category_count",ids.size());state.put("category_inventory",new JSONObject(available));write(checkpoint(),state);export(state,false);
            int index=0;
            for(String id:ids){
                index++;if(stop)break;
                String label=available.get(id);JSONObject cat=cats.optJSONObject(id);if(cat==null){cat=new JSONObject();cats.put(id,cat);}
                cat.put("label",label);if(cat.optBoolean("complete"))continue;
                JSONArray rows=cat.optJSONArray("rows");if(rows==null){rows=new JSONArray();cat.put("rows",rows);}
                JSONArray keys=cat.optJSONArray("seen_keys");if(keys==null){keys=new JSONArray();cat.put("seen_keys",keys);}
                Set<String> seen=new HashSet<>();for(int j=0;j<keys.length();j++)seen.add(keys.getString(j));
                int page=cat.optInt("next_page",1),total=cat.optInt("reported_total",-1);
                cat.put("status","scanning");
                try{
                    while(!stop&&page<=10000){
                        status("Sports VOD • "+index+"/"+ids.size()+" • "+label+" • page "+page+" • "+seen.size()+" scanned / "+rows.length()+" matches");
                        Object raw=null;for(int retry=0;retry<3&&!stop;retry++){try{raw=p.intelligenceVod(id,"0","0","",page);break;}catch(Exception e){if(retry==2)throw e;Thread.sleep(1500L*(retry+1));}}
                        if(stop)break;
                        JSONObject env=raw instanceof JSONObject?(JSONObject)raw:null;
                        JSONArray data=raw instanceof JSONArray?(JSONArray)raw:env==null?null:env.optJSONArray("data");
                        if(data==null)throw new IOException("unsupported catalogue response");
                        if(env!=null&&env.optInt("total_items",-1)>=0)total=env.optInt("total_items");
                        cat.put("reported_total",total);int added=0,invalid=0;
                        for(int j=0;j<data.length();j++){
                            JSONObject row=data.optJSONObject(j);if(row==null){invalid++;continue;}
                            JSONObject o=clean(row,id);String k=key(o);
                            if(k.equals("|")){invalid++;continue;}
                            if(seen.add(k)){keys.put(k);added++;JSONObject match=candidate(o,label);if(match!=null)rows.put(match);}
                        }
                        cat.put("invalid_rows",cat.optInt("invalid_rows",0)+invalid);
                        cat.put("scanned_unique",seen.size());cat.put("retrieved_candidates",rows.length());
                        boolean valid=cat.optInt("invalid_rows",0)==0;
                        if(total>=0&&seen.size()>=total&&valid){cat.put("complete",true);cat.put("status","reported_total_reached");break;}
                        if(data.length()==0||added==0){
                            boolean ok=data.length()==0&&total<0&&valid;
                            cat.put("complete",ok);cat.put("status",ok?"end_of_catalogue":data.length()==0?"shortfall_or_invalid_rows":"repeated_page");break;
                        }
                        page++;cat.put("next_page",page);write(checkpoint(),state);
                        if(page%10==0)export(state,false);Thread.sleep(250);
                    }
                    if(!cat.optBoolean("complete")&&page>10000)cat.put("status","page_limit");
                }catch(Exception e){cat.put("complete",false);cat.put("status","error_"+e.getClass().getSimpleName());}
                if(stop)cat.put("status","paused");
                write(checkpoint(),state);export(state,false);
            }
            boolean complete=!stop&&!ids.isEmpty();for(String id:ids){JSONObject c=cats.optJSONObject(id);if(c==null||!c.optBoolean("complete"))complete=false;}
            export(state,complete);result=complete?"Sports VOD scan complete — open to share":stop?"Paused — open to resume":"Partial scan saved — review category status";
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
    private void export(JSONObject state,boolean complete)throws Exception{
        JSONObject out=new JSONObject();out.put("schema_version",1);out.put("complete",complete);
        out.put("scope","All returned VOD categories; sports metadata candidates only; no live streams or catch-up checks");
        out.put("privacy","No account credentials, playback links or artwork URLs; metadata only");
        out.put("available_category_count",state.optInt("available_category_count"));out.put("category_inventory",state.optJSONObject("category_inventory"));
        JSONObject cats=state.getJSONObject("categories"),filtered=new JSONObject();int scanned=0,matches=0,done=0;
        Iterator<String> it=cats.keys();while(it.hasNext()){String id=it.next();JSONObject c=new JSONObject(cats.getJSONObject(id).toString());c.remove("seen_keys");filtered.put(id,c);scanned+=c.optInt("scanned_unique");matches+=c.optInt("retrieved_candidates");if(c.optBoolean("complete"))done++;}
        out.put("categories",filtered);out.put("completed_categories",done);out.put("scanned_category_records",scanned);out.put("candidate_records",matches);out.put("exported_at_ms",System.currentTimeMillis());write(new File(dir(),FILE),out);
    }
    @Override public void onTimeout(int startId,int fgsType){stop=true;if(lock!=null&&lock.isHeld())lock.release();stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();}
    public void onDestroy(){stop=true;super.onDestroy();}
}
