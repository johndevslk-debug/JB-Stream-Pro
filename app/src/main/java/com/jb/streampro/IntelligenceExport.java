package com.jb.streampro;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;
import java.nio.charset.StandardCharsets;

/** Bounded, allowlisted metadata report. Never serializes raw response bodies. */
final class IntelligenceExport {
    interface Progress {void show(String message);}
    private static final String[] FIELDS={"id","movie_id","season_id","episode_id","name","title","language","lang","language_name","audio_language","country","country_code","tv_genre_id","genre_id","genre","genres_str","category_id","category","resolution","quality","hd","is_hd","is_series","type","content_type","year","added","added_at","date_added","created_at","season_number","episode_number","number","rating_imdb","duration","time","start_timestamp","stop_timestamp","tv_archive","archive","archive_duration","has_archive","has_catchup"};
    private static final String[] PRESENCE={"cmd","command","url","stream_url","logo","poster","poster_url","screenshot_uri","cover","description","plot","series"};
    private static final Set<String> ID_FIELDS=new HashSet<>(Arrays.asList("id","movie_id","season_id","episode_id","tv_genre_id","genre_id","category_id"));
    private static final Set<String> KNOWN=new HashSet<>();
    static{Collections.addAll(KNOWN,FIELDS);Collections.addAll(KNOWN,PRESENCE);}
    private static final Pattern SENSITIVE_PATTERN=Pattern.compile("(?is)(?:https?\\s*[:%]|rtsp:|rtmp:|www\\.|://|%3a%2f|bearer\\s|(?:token|password|passwd|secret|api[_ -]?key|authorization|cookie|username)\\s*[:=]|(?:[0-9a-f]{2}[:-]){5}[0-9a-f]{2}|[\\w.+-]+@[\\w.-]+\\.[a-z]{2,}|(?:\\d{1,3}\\.){3}\\d{1,3})");
    private static final Pattern CNTRL_PATTERN=Pattern.compile("[\\p{Cntrl}]");
    private static final Pattern LONG_TOKEN_PATTERN=Pattern.compile("[A-Za-z0-9_+/=-]{40,}");
    private static final Pattern NUM_ID_PATTERN=Pattern.compile("[0-9]{1,12}");
    private static final Pattern EP_NUM_PATTERN=Pattern.compile("[0-9]{1,8}");
    private static final Pattern TAMIL_PATTERN=Pattern.compile("(?s)(?:tamil|tamizh|thamizh|தமிழ்|\\btam\\b)");
    private static final Pattern SHOW_PATTERN=Pattern.compile("(?s)(?:\\bseries\\b|\\bshows?\\b|\\bserials?\\b|நிகழ்ச்சி|தொடர்)");
    private static String clean(String s){
        if(s==null)return "";
        if(SENSITIVE_PATTERN.matcher(s).find())return "[redacted]";
        s=LONG_TOKEN_PATTERN.matcher(CNTRL_PATTERN.matcher(s).replaceAll(" ")).replaceAll("[redacted]");
        return s.length()>180?s.substring(0,180):s;
    }
    private static JSONArray rows(Object data){
        if(data instanceof JSONArray)return (JSONArray)data;
        return data instanceof JSONObject?((JSONObject)data).optJSONArray("data"):null;
    }
    private static String type(Object o){return o==null||o==JSONObject.NULL?"null":o instanceof JSONObject?"object":o instanceof JSONArray?"array":o instanceof Boolean?"boolean":o instanceof Number?"number":"string";}
    private static JSONObject row(JSONObject o)throws Exception{
        JSONObject safe=new JSONObject(),shape=new JSONObject();
        for(String field:FIELDS){Object value=o.opt(field);if(value==null||value==JSONObject.NULL)continue;shape.put(field,type(value));
            if(value instanceof JSONObject||value instanceof JSONArray)continue;
            if(ID_FIELDS.contains(field)){String v=String.valueOf(value);if(NUM_ID_PATTERN.matcher(v).matches())safe.put(field,v);}
            else if(value instanceof Number||value instanceof Boolean)safe.put(field,value);
            else safe.put(field,clean(String.valueOf(value)));
        }
        for(String field:PRESENCE){Object v=o.opt(field);if(v!=null){shape.put(field,type(v));safe.put("has_"+field,v!=JSONObject.NULL&&!String.valueOf(v).trim().isEmpty()&&!"null".equalsIgnoreCase(String.valueOf(v)));}}
        JSONArray a=o.optJSONArray("series");if(a!=null){JSONArray nums=new JSONArray();for(int i=0;i<Math.min(a.length(),300);i++){String n=a.optString(i,"");if(EP_NUM_PATTERN.matcher(n).matches())nums.put(n);}safe.put("series_numbers",nums);safe.put("series_array_length",a.length());}
        int unknown=0;Iterator<String> keys=o.keys();while(keys.hasNext())if(!KNOWN.contains(keys.next()))unknown++;
        safe.put("known_field_types",shape);safe.put("unknown_field_count",unknown);return safe;
    }
    private static JSONObject sample(Object data,long ms,int limit)throws Exception{
        JSONArray list=rows(data),out=new JSONArray();JSONObject result=new JSONObject();result.put("response_type",type(data));result.put("elapsed_ms",ms);
        if(data instanceof JSONObject){JSONObject env=(JSONObject)data;for(String k:new String[]{"total_items","max_page_items","page_size","items_per_page","last_page","max_page"}){int n=env.optInt(k,-1);if(n>=0)result.put(k,n);}}
        if(list!=null){result.put("raw_count",list.length());for(int i=0;i<Math.min(list.length(),limit);i++){JSONObject o=list.optJSONObject(i);if(o!=null)out.put(row(o));}result.put("rows",out);result.put("sampled_count",out.length());}
        else result.put("rows_supported",false);
        return result;
    }
    private static boolean tamil(String s){return TAMIL_PATTERN.matcher(s.toLowerCase(Locale.ROOT)).find();}
    private static boolean show(String s){return SHOW_PATTERN.matcher(s.toLowerCase(Locale.ROOT)).find();}
    private static String id(JSONObject o,String... keys){for(String k:keys){String v=o.optString(k,"");if(NUM_ID_PATTERN.matcher(v).matches()&&!"0".equals(v))return v;}return "";}
    private static boolean stop(AtomicBoolean flag){return flag.get()||Thread.currentThread().isInterrupted();}
    static File pull(PortalClient active,File cache,AtomicBoolean flag,Progress progress)throws Exception{
        JSONObject report=new JSONObject();report.put("schema_version",1);report.put("app_version","0.6.7");
        report.put("scope","Tamil live metadata; first two pages per Tamil VOD category; bounded show hierarchy samples; no playback link requests");
        report.put("privacy","Allowlisted values and field types only. No account/profile responses, credentials, stream commands, URLs, artwork URLs or raw descriptions.");
        JSONArray errors=new JSONArray(),cats=new JSONArray(),samples=new JSONArray(),hierarchy=new JSONArray(),live=new JSONArray(),epgs=new JSONArray();
        report.put("errors",errors);report.put("categories",cats);report.put("vod_samples",samples);report.put("show_hierarchy_samples",hierarchy);report.put("live_channels",live);report.put("epg_samples",epgs);
        Map<String,String> genres=new LinkedHashMap<>(active.genres);Map<String,String> vod=Collections.emptyMap();
        if(!stop(flag))try{long t=System.currentTimeMillis();genres=active.refreshGenreSnapshot();report.put("genre_elapsed_ms",System.currentTimeMillis()-t);}catch(Exception e){errors.put("TV genre refresh failed; previous labels used");}
        if(!stop(flag))try{
            progress.show("Pulling channel metadata…");long t=System.currentTimeMillis();Object raw=active.intelligenceChannels();JSONArray list=rows(raw);report.put("live_elapsed_ms",System.currentTimeMillis()-t);
            if(list==null)throw new IOException();report.put("provider_live_count",list.length());int epgCount=0;List<String> epgIds=new ArrayList<>();
            for(int i=0;i<list.length()&&!stop(flag);i++){JSONObject o=list.optJSONObject(i);if(o==null)continue;String name=o.optString("name",o.optString("title","")),gid=o.optString("tv_genre_id",o.optString("genre_id","")),lang=o.optString("language",o.optString("lang","")),label=genres.getOrDefault(gid,"");
                int mask=TamilPackages.mask(new PortalClient.Channel(name,"",o.optString("id",""),gid,lang),label);
                boolean excluded=TamilPackages.excludedFromTamil(name,label,lang);
                if(mask==0&&!(excluded&&name.toLowerCase(Locale.ROOT).contains("ktv"))&&!tamil(label))continue;
                JSONObject safe=row(o);safe.put("provider_category",clean(label));JSONArray packages=new JSONArray();for(String group:TamilPackages.IDS)if(TamilPackages.has(mask,group))packages.put(group);safe.put("matched_packages",packages);safe.put("excluded_from_tamil",excluded);live.put(safe);
                String channelId=id(o,"id");if(mask!=0&&epgIds.size()<3&&!channelId.isEmpty())epgIds.add(channelId);
            }
            for(String channelId:epgIds){if(stop(flag))break;try{long start=System.currentTimeMillis();JSONObject x=sample(active.intelligenceEpg(channelId),System.currentTimeMillis()-start,5);x.put("channel_id",channelId);epgs.put(x);}catch(Exception e){errors.put("EPG sample failed");}}
        }catch(Exception e){errors.put("Live metadata request failed");}
        if(!stop(flag))try{progress.show("Pulling VOD categories…");long t=System.currentTimeMillis();vod=active.movieCategories();report.put("vod_category_elapsed_ms",System.currentTimeMillis()-t);report.put("provider_vod_category_count",Math.max(0,vod.size()-1));}catch(Exception e){errors.put("VOD categories failed");}
        int categories=0,showProbes=0;
        for(Map.Entry<String,String> entry:vod.entrySet()){
            if(stop(flag))break;String cat=entry.getKey(),label=entry.getValue();if("*".equals(cat)||!tamil(label))continue;
            JSONObject c=new JSONObject();c.put("id",cat.matches("[0-9]{1,12}")?cat:"[non-numeric id]");c.put("label",clean(label));c.put("show_category_guess",show(label));cats.put(c);
            if(categories++>=40){report.put("category_limit_reached",true);continue;}
            progress.show("Sampling "+clean(label)+"…");
            for(int page=1;page<=2&&!stop(flag);page++)try{
                long t=System.currentTimeMillis();Object raw=active.intelligenceVod(cat,"0","0","",page);JSONObject result=sample(raw,System.currentTimeMillis()-t,200);result.put("category",clean(label));result.put("page",page);samples.put(result);
                JSONArray list=rows(raw);if(list==null||list.length()==0)break;
                if(page==1&&show(label)&&showProbes<5){
                    JSONObject selected=null;for(int i=0;i<list.length();i++){JSONObject o=list.optJSONObject(i);if(o==null)continue;if(o.optInt("is_series",0)==1||"true".equalsIgnoreCase(o.optString("is_series",""))){selected=o;break;}}
                    if(selected!=null&&!stop(flag)){String mid=id(selected,"id","movie_id");if(!mid.isEmpty()){showProbes++;try{long st=System.currentTimeMillis();Object seasons=active.intelligenceVod(cat,mid,"0","",1);JSONObject h=sample(seasons,System.currentTimeMillis()-st,50);h.put("show",row(selected));h.put("category",clean(label));JSONArray sr=rows(seasons);if(sr!=null&&sr.length()>0&&!stop(flag)){JSONObject season=sr.optJSONObject(0);if(season!=null){String sid=id(season,"season_id","id");if(!sid.isEmpty()){long et=System.currentTimeMillis();h.put("episode_sample",sample(active.intelligenceVod(cat,mid,sid,"",1),System.currentTimeMillis()-et,50));}}}hierarchy.put(h);}catch(Exception ex){errors.put("Show hierarchy sample failed");}}}
                }
            }catch(Exception e){errors.put("VOD page sample failed: "+clean(label));break;}
        }
        report.put("cancelled",stop(flag));report.put("partial",true);report.put("coverage_note","Intentionally sampled, not a full catalogue. EPG and hierarchy samples depend on provider response. Playback command presence is not proof of playability.");
        File dir=new File(cache,"catalogue_share");if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cannot create report folder");
        File out=new File(dir,"jb_server_intelligence.json");try(Writer w=new BufferedWriter(new OutputStreamWriter(new FileOutputStream(out),StandardCharsets.UTF_8))){w.write(report.toString(2));}return out;
    }
}
