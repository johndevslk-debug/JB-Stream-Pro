package com.jb.streampro;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.*;

/** Temporary read-only directory/ID comparison. Never writes catalogue state or resolves media. */
final class CatalogueInspector {
    interface Progress { void update(String message); }
    static final class Result {
        final File json,csv; final String summary;
        Result(File j,File c,String s){json=j;csv=c;summary=s;}
    }
    static JSONArray rows(Object value)throws IOException{
        JSONArray a=value instanceof JSONArray?(JSONArray)value:value instanceof JSONObject?((JSONObject)value).optJSONArray("data"):null;
        if(a==null)throw new IOException("Unsupported directory");return a;
    }
    static String safe(String value){
        if(value==null)return "";
        return value.replaceAll("(?i)(?:https?|rtsp|rtmp|ftp)://[^\\s]+","[redacted]").replaceAll("(?i)(?:[0-9a-f]{2}:){5}[0-9a-f]{2}","[redacted]").replaceAll("[\\p{Cntrl}]"," ").trim();
    }
    static String id(JSONObject o){
        if(o==null)return "";
        for(String k:new String[]{"episode_id","id","movie_id","season_id"}){
            String s=o.optString(k,"").trim();
            if(!s.equals("0")&&!s.equalsIgnoreCase("null")&&s.matches("[A-Za-z0-9_.:-]{1,100}")&&!s.matches("(?i)(?:[0-9a-f]{2}:){5}[0-9a-f]{2}"))return s;
        }return "";
    }
    static LinkedHashSet<String> ids(JSONArray a){LinkedHashSet<String> out=new LinkedHashSet<>();for(int i=0;i<a.length();i++){String id=id(a.optJSONObject(i));if(!id.isEmpty())out.add(id);}return out;}
    static LinkedHashSet<String> diff(Set<String> a,Set<String> b){LinkedHashSet<String> out=new LinkedHashSet<>(a);out.removeAll(b);return out;}
    static int invalid(JSONArray rows){int n=0;for(int i=0;i<rows.length();i++)if(id(rows.optJSONObject(i)).isEmpty())n++;return n;}
    static JSONObject compare(String kind,String cat,String parent,String season,int page,JSONArray server,JSONArray saved)throws JSONException{
        Set<String> s=ids(server),p=saved==null?Collections.emptySet():ids(saved);
        return new JSONObject().put("kind",kind).put("category_id",cat).put("parent_id",parent).put("season_id",season).put("page",page)
            .put("server_rows",server.length()).put("server_ids",new JSONArray(s)).put("server_duplicates",server.length()-s.size()-invalid(server)).put("invalid_ids",invalid(server))
            .put("comparison",saved==null?"NOT_CACHED":"COMPARED").put("player_ids",new JSONArray(p))
            .put("missing_ids",saved==null?JSONObject.NULL:new JSONArray(diff(s,p))).put("retained_or_extra_ids",saved==null?JSONObject.NULL:new JSONArray(diff(p,s)));
    }
    static final class Work {
        final String cat,parent,season;final int depth,page;final Set<String> prior;
        Work(String c,String p,String s,int d,int n,Set<String> seen){cat=c;parent=p;season=s;depth=d;page=n;prior=seen;}
    }
    static Result run(PortalClient client,List<PortalClient.Channel> live,Map<String,String> organized,File folder,AtomicBoolean stop,Progress progress)throws Exception{
        JSONObject report=new JSONObject().put("version","0.9.7").put("scope","Read-only: live in-memory IDs, provider categories, cached VOD pages (not rendered cards).").put("scan_limit",40);
        JSONArray comparisons=new JSONArray(),directory=new JSONArray();report.put("comparisons",comparisons).put("category_directory",directory);
        JSONArray genres=rows(client.inspectorGenres());Map<String,String> labels=new LinkedHashMap<>();
        for(int i=0;i<genres.length();i++){JSONObject o=genres.optJSONObject(i);if(o!=null)labels.put(id(o),o.optString("title",o.optString("name","")));}
        JSONArray rawLive=rows(client.intelligenceChannels()),uiLive=new JSONArray(),expectedLive=new JSONArray();
        for(PortalClient.Channel c:live)uiLive.put(new JSONObject().put("id",c.id));
        for(int i=0;i<rawLive.length();i++){JSONObject o=rawLive.optJSONObject(i);if(o==null)continue;String gid=o.optString("tv_genre_id",o.optString("genre_id",""));
            PortalClient.Channel c=new PortalClient.Channel(o.optString("name"),o.optString("cmd"),id(o),gid,o.optString("language",o.optString("lang","")));
            if(!c.command.isEmpty()&&TamilPackages.mask(c,labels.getOrDefault(gid,""))!=0)expectedLive.put(o);
        }
        comparisons.put(compare("LIVE_SELECTED_SCOPE","","","",0,expectedLive,uiLive));
        report.put("raw_live_rows",rawLive.length()).put("raw_live_ids",new JSONArray(ids(rawLive))).put("outside_live_scope_ids",new JSONArray(diff(ids(rawLive),ids(expectedLive))));
        JSONArray rawCats=rows(client.inspectorCategories()),cachedCats=null;
        Object cv=client.inspectorCached("vod","get_categories","");if(cv!=null)cachedCats=rows(cv);
        JSONArray actualCats=null;
        if(!organized.isEmpty()){actualCats=new JSONArray();for(String key:organized.keySet())if(!"*".equals(key))actualCats.put(new JSONObject().put("id",key));}
        else actualCats=cachedCats;
        JSONArray selectedCats=new JSONArray();ArrayDeque<Work> queue=new ArrayDeque<>();Set<String> queued=new HashSet<>();
        Map<String,String> labelsByCat=new HashMap<>();
        Set<String> playerCats=actualCats==null?Collections.emptySet():ids(actualCats);
        for(int i=0;i<rawCats.length();i++){JSONObject o=rawCats.optJSONObject(i);if(o==null)continue;String key=id(o),name=o.optString("title",o.optString("name",""));
            labelsByCat.put(key,name); boolean selected=TamilPackages.permittedVodCategory(name);
            String destination=!selected?"REVIEW_OUTSIDE_SELECTED_SCOPE":TamilPackages.sportLabel(name)?"Sports":MainActivity.serialCategory(name)?"Serials":MainActivity.showCategory(name)?"Shows":"Movies";
            directory.put(new JSONObject().put("id",key).put("name",safe(name)).put("destination",destination).put("in_player",actualCats==null?JSONObject.NULL:playerCats.contains(key)));
            if(selected&&!key.isEmpty()&&queued.add(key)){selectedCats.put(o);queue.add(new Work(key,"0","0",0,1,new HashSet<>()));}
        }
        comparisons.put(compare("VOD_CATEGORIES_SELECTED_SCOPE","","","",0,selectedCats,actualCats));
        int requests=0,errors=0,repeats=0,uncached=0;
        while(!queue.isEmpty()&&requests<40&&!stop.get()){
            Work w=queue.removeFirst();requests++;progress.update("Checking VOD page "+requests+" / 40");
            try{
                Object payload=client.intelligenceVod(w.cat,w.parent,w.season,"",w.page);JSONArray fresh=rows(payload);
                JSONArray saved=null;Object cache=client.inspectorCachedVod(w.cat,w.parent,w.season,w.page);if(cache!=null)saved=rows(cache);else uncached++;
                JSONObject comparison=compare(w.depth==0?"VOD_ROOT":w.depth==1?"SEASONS":"EPISODES",w.cat,w.parent,w.season,w.page,fresh,saved);
                comparisons.put(comparison);
                boolean allDates=fresh.length()>0;int inversions=0;long previous=Long.MAX_VALUE;
                for(int i=0;i<fresh.length();i++){JSONObject o=fresh.optJSONObject(i);if(o==null){allDates=false;continue;}PortalClient.Movie m=new PortalClient.Movie(o);if(m.added<=0)allDates=false;else if(m.added>previous)inversions++;if(m.added>0)previous=m.added;}
                comparison.put("server_added_order",allDates?(inversions==0?"NEWEST_FIRST":"NOT_NEWEST_FIRST"):"UNVERIFIABLE");
                Set<String> current=ids(fresh);
                if(!current.isEmpty()&&w.prior.containsAll(current)){repeats++;comparison.put("pagination","REPEATED_IDS_UNCONFIRMED_END");continue;}
                w.prior.addAll(current);
                if(fresh.length()>0){
                    queue.addLast(new Work(w.cat,w.parent,w.season,w.depth,w.page+1,w.prior));
                    if(w.depth<2)for(int i=0;i<fresh.length();i++){JSONObject o=fresh.optJSONObject(i);String key=id(o);if(o==null||key.isEmpty())continue;
                        boolean series=AuditRouting.hasChildren(labelsByCat.getOrDefault(w.cat,""),o);
                        if(w.depth==0&&!series)continue;
                        String parent=w.depth==0?key:w.parent,season=w.depth==1?key:"0";String q=w.cat+"|"+parent+"|"+season;
                        if(queued.add(q))queue.addLast(new Work(w.cat,parent,season,w.depth+1,1,new HashSet<>()));
                    }
                }
                Thread.sleep(150);
            }catch(Exception e){errors++;comparisons.put(new JSONObject().put("kind","REQUEST_FAILED").put("category_id",w.cat).put("parent_id",w.parent).put("season_id",w.season).put("page",w.page));if(client.lastHttpStatus==401||client.lastHttpStatus==403||client.lastHttpStatus==429)break;}
        }
        report.put("vod_requests",requests).put("not_cached_pages",uncached).put("errors",errors).put("repeated_pages",repeats).put("pending_scopes",queue.size()).put("status",stop.get()?"CANCELLED_PARTIAL":"BOUNDED_AUDIT_NOT_PROOF_OF_FULL_CATALOGUE");
        if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException("Report storage unavailable");
        File json=new File(folder,"jb_catalogue_id_audit.json"),csv=new File(folder,"jb_catalogue_id_audit.csv");
        try(Writer out=new OutputStreamWriter(new FileOutputStream(json),StandardCharsets.UTF_8)){out.write(report.toString(2));}
        try(Writer out=new OutputStreamWriter(new FileOutputStream(csv),StandardCharsets.UTF_8)){
            out.write("kind,category_id,parent_id,season_id,page,server_rows,server_ids,player_ids,missing_ids,retained_or_extra_ids,comparison,destination,name\n");
            String[] keys={"kind","category_id","parent_id","season_id","page","server_rows","server_ids","player_ids","missing_ids","retained_or_extra_ids","comparison","destination","name"};
            for(int i=0;i<comparisons.length();i++)writeCsv(out,comparisons.getJSONObject(i),keys);
            for(int i=0;i<directory.length();i++){JSONObject row=directory.getJSONObject(i);row.put("kind","CATEGORY_DIRECTORY").put("category_id",row.optString("id")).put("comparison",row.optString("in_player"));writeCsv(out,row,keys);}
        }
        return new Result(json,csv,"ID audit: "+rawLive.length()+" raw live rows, "+rawCats.length()+" categories, "+requests+" VOD requests. "+uncached+" uncached, "+errors+" errors, "+queue.size()+" pending. Partial / compare reports before deciding.");
    }
    static void writeCsv(Writer out,JSONObject row,String[] keys)throws IOException{
        for(int i=0;i<keys.length;i++){if(i>0)out.write(",");String s=row.optString(keys[i],"");if(s.matches("^[=+@-].*"))s="'"+s;out.write("\""+s.replace("\"","\"\"")+"\"");}out.write("\n");
    }
}
