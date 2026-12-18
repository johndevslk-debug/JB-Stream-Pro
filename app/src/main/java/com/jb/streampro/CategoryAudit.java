package com.jb.streampro;

import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/**
 * Read-only catalogue QA. The feed has no player actions, write operations, media resolver,
 * URL parameters or free-form search. The remote peer cannot choose IDs, pages or the endpoint.
 */
final class CategoryAudit {
    static final int LIMIT=96;
    static final String BUILD="0.9.9";
    interface Feed {
        Object genres()throws Exception;
        Object live()throws Exception;
        Object folders()throws Exception;
        Object savedFolders()throws Exception;
        Object page(String cat,String parent,String season,int page)throws Exception;
        Object saved(String cat,String parent,String season,int page)throws Exception;
        int http();
    }
    static final class Provider implements Feed {
        private final PortalClient client;
        Provider(PortalClient client){this.client=client;}
        public Object genres()throws Exception{return client.inspectorGenres();}
        public Object live()throws Exception{return client.intelligenceChannels();}
        public Object folders()throws Exception{return client.inspectorCategories();}
        public Object savedFolders()throws Exception{return client.inspectorCached("vod","get_categories","");}
        public Object page(String c,String p,String s,int n)throws Exception{return client.intelligenceVod(c,p,s,"",n);}
        public Object saved(String c,String p,String s,int n)throws Exception{return client.inspectorCachedVod(c,p,s,n);}
        public int http(){return client.lastHttpStatus;}
    }
    interface Control {
        boolean running();
        void progress(String text);
    }
    static final class PlayerView {
        final AuditRouting.Tiles tiles=new AuditRouting.Tiles();
        final Map<String,Integer> live=new LinkedHashMap<>();
        final Map<String,String> folders=new LinkedHashMap<>();
        final Map<String,Set<String>> cards=new HashMap<>();
        // Local expectations are keyed by the profile's salted item reference.
        final Map<String,String> expected=new HashMap<>();
        // Regression tests can compare the legacy projection to the installed automatic directory.
        boolean automatic;
        int duplicateLive;
    }
    static final class Task {
        final String cat,parent,season;
        final int depth,page;
        Task(String cat,String parent,String season,int page){
            this.cat=cat;this.parent=parent;this.season=season;this.page=page;
            depth="0".equals(parent)?0:"0".equals(season)?1:2;
        }
        String key(){return cat+"|"+parent+"|"+season;}
        String kind(){return depth==0?"root":depth==1?"seasons":"episodes";}
    }
    static final class Result {
        final JSONObject state,local,remote;
        final String summary;
        Result(JSONObject state,JSONObject local,JSONObject remote,String summary){
            this.state=state;this.local=local;this.remote=remote;this.summary=summary;
        }
    }
    final Feed feed;
    final PlayerView ui;
    final Control control;
    final boolean shareNames;
    final int wait,limit;
    final JSONObject state,baseline,positions;
    final String salt;
    final LinkedHashMap<String,String> labels=new LinkedHashMap<>();
    final Map<String,Set<String>> types=new LinkedHashMap<>(), routes=new HashMap<>(), sourceFolders=new HashMap<>();
    final Map<String,JSONObject> index=new HashMap<>();
    final Set<String> evidence=new HashSet<>();
    final Map<String,String> titleHashes=new HashMap<>(),observed=new HashMap<>();
    final Set<String> checked=new HashSet<>(),usedIds=new HashSet<>(),badIds=new HashSet<>();
    final ArrayDeque<Task> heads=new ArrayDeque<>(),tails=new ArrayDeque<>(),seasons=new ArrayDeque<>(),episodes=new ArrayDeque<>();
    final Map<String,Set<String>> fingerprints=new HashMap<>();
    final Set<String> scheduled=new HashSet<>(),folderIds=new HashSet<>();
    final JSONObject counts=new JSONObject(),tiles=new JSONObject(),flags=new JSONObject(),dirs=new JSONObject();
    final JSONArray rows=new JSONArray(),pages=new JSONArray(),examples=new JSONArray(),localFolders=new JSONArray();
    final Map<String,Integer> samples=new HashMap<>();
    int requests,consecutiveFailures;
    boolean throttled;
    final int run;
    final long started=System.currentTimeMillis();

    CategoryAudit(Feed f,PlayerView u,JSONObject previous,Control c,boolean names,int budget,int pause)throws Exception{
        feed=f;ui=u;control=c;shareNames=names;limit=Math.min(LIMIT,Math.max(1,budget));wait=pause;
        state=previous==null?new JSONObject():new JSONObject(previous.toString());
        salt=state.optString("salt",UUID.randomUUID().toString());state.put("salt",salt);
        baseline=part(state,"history");positions=part(state,"next");
        run=state.optInt("runs",0)+1;
        for(String key:new String[]{"live_selected","live_missing","live_extra","live_mask_changed","selected_folders",
            "root_pages","root_rows","distinct_root_ids","season_pages","season_rows","episode_pages","episode_rows",
            "unmapped","multi_tile","shared_source_ids","cross_type_ids","new_paths","changed_paths","unchanged_paths",
            "cards_compared","uncached_pages","compared_pages","cache_missing","cache_extra","page_errors","repeat_pages",
            "invalid_ids","parent_conflicts","date_unknown_pages","server_order_inversions","suspicious_empty","review_rows","language_filtered","no_tile","genre_only_rows",
            "checked_expectations","matching_expectations","different_expectations","extra_routes","unseen_expectations"})counts.put(key,0);
    }
    static JSONObject part(JSONObject object,String k)throws JSONException{
        JSONObject p=object.optJSONObject(k);if(p==null){p=new JSONObject();object.put(k,p);}return p;
    }
    String ref(String value)throws Exception{
        byte[] h=MessageDigest.getInstance("SHA-256").digest((salt+"|"+value).getBytes(StandardCharsets.UTF_8));
        String hex="0123456789abcdef";StringBuilder b=new StringBuilder();
        for(int i=0;i<10;i++){b.append(hex.charAt((h[i]>>4)&15)).append(hex.charAt(h[i]&15));}return b.toString();
    }
    static String id(JSONObject row,String... keys){
        if(row!=null)for(String key:keys){
            String s=row.optString(key,"").trim();
            if(!s.equalsIgnoreCase("null")&&!s.equals("0")&&s.matches("[A-Za-z0-9_.-]{1,80}"))return s;
        }
        return "";
    }
    static String itemId(JSONObject row,int depth){
        if(depth==2)return id(row,"episode_id","id");
        if(depth==1)return id(row,"id","season_id");
        return id(row,"id","movie_id");
    }
    static String clean(String label){
        if(label==null||label.matches("(?is).*(?:[:/@=?&#\\\\]|\\b(?:token|key|bearer|authorization|password|session|https?|rtsp|ffmpeg|secret|mac)\\b|github_pat|gh[pousr]_|[a-z0-9_-]{26,}|\\d{9,}|[a-z0-9-]+\\.[a-z]{2,8}\\b).*"))return "";
        String v=label.replaceAll("[^\\p{L}\\p{M}\\p{Nd}() +,|.'-]"," ").replaceAll("\\s+"," ").trim();
        return v.substring(0,Math.min(v.length(),90));
    }
    private static String label(JSONObject o){return o==null?"":o.optString("title",o.optString("name","")).trim();}
    static void bump(JSONObject dest,String key,int n)throws JSONException{dest.put(key,dest.optInt(key,0)+n);}
    void inc(String k)throws JSONException{bump(counts,k,1);}
    int value(String k){return counts.optInt(k,0);}
    void check()throws InterruptedException{
        if(Thread.currentThread().isInterrupted()||!control.running())throw new InterruptedException("Stopped");
    }
    void pause()throws InterruptedException{check();if(wait>0)Thread.sleep(wait);check();}
    static JSONArray list(Object a)throws Exception{return CatalogueInspector.rows(a);}
    static Set<String> ids(JSONArray a,int depth){
        Set<String> keys=new LinkedHashSet<>();
        for(int n=0;n<a.length();n++){String k=itemId(a.optJSONObject(n),depth);if(!k.isEmpty())keys.add(k);}
        return keys;
    }
    static final class Findings extends LinkedHashSet<String>{}
    void sample(String reason,String id,String path,String target,String title)throws Exception{
        bump(flags,reason,1);int n=samples.getOrDefault(reason,0);
        if(n>=4||examples.length()>=65)return;
        JSONObject s=new JSONObject().put("reason",reason).put("ref",ref(id)).put("folder_ref",ref(path)).put("route",target.substring(0,Math.min(128,target.length())));
        if(shareNames&&!clean(title).isEmpty())s.put("label",clean(title));
        examples.put(s);samples.put(reason,n+1);
    }
    void history(String path,String signature,Findings f)throws Exception{
        String key=ref("path:"+path),v=ref(signature);
        if(!checked.add(key))return;
        String before=baseline.optString(key,"");
        if(before.isEmpty())inc("new_paths");
        else if(before.equals(v))inc("unchanged_paths");
        else{inc("changed_paths");f.add("path_changed");}
        observed.put(key,v);
    }
    void live()throws Exception{
        control.progress("Checking live channel groups");
        check();JSONArray g=list(feed.genres());Map<String,String> genres=new HashMap<>();
        for(int i=0;i<g.length();i++){JSONObject o=g.optJSONObject(i);if(o!=null)genres.put(id(o,"id"),label(o));}
        pause();JSONArray live=list(feed.live());check();Set<String> seen=new HashSet<>();
        for(int i=0;i<live.length();i++){
            JSONObject o=live.optJSONObject(i);if(o==null)continue;
            String command=o.optString("cmd","");if(command.isEmpty()||"null".equals(command))continue;
            String key=id(o,"id"),genre=o.optString("tv_genre_id",o.optString("genre_id",""));
            PortalClient.Channel ch=new PortalClient.Channel(o.optString("name"),command,key,genre,PortalClient.language(o));
            int mask=TamilPackages.mask(ch,genres.getOrDefault(genre,""));if(mask==0)continue;
            if(key.isEmpty()){inc("invalid_ids");continue;}if(!seen.add(key)){inc("duplicate_live_ids");continue;}
            inc("live_selected");Findings f=new Findings();
            if(!ui.live.containsKey(key)){inc("live_missing");f.add("live_missing");}
            else if(ui.live.get(key)!=mask){inc("live_mask_changed");f.add("live_group_changed");}
            history("live|"+key,ch.name+"|"+mask,f);
            for(String flag:f)sample(flag,"live|"+key,genre,"Live/"+mask,ch.name);
            JSONArray groups=new JSONArray();
            for(String k:TamilPackages.IDS)if(TamilPackages.has(mask,k))groups.put(k);
            rows.put(new JSONObject().put("kind","live").put("id",key).put("name",clean(ch.name)).put("groups",groups)
               .put("player_mask",ui.live.containsKey(key)?ui.live.get(key):JSONObject.NULL).put("flags",new JSONArray(f)));
        }
        for(String key:ui.live.keySet())if(!seen.contains(key))inc("live_extra");
        counts.put("player_duplicate_live",ui.duplicateLive);
        if(seen.isEmpty())inc("live_empty");
    }
    void folders()throws Exception{
        control.progress("Matching folders to the current player menu");
        pause();JSONArray dirsNow=list(feed.folders());check();
        Map<String,String> player=new LinkedHashMap<>(ui.folders);player.remove("*");
        if(player.isEmpty()){
            try{Object cache=feed.savedFolders();if(cache!=null){
                JSONArray a=list(cache);for(int i=0;i<a.length();i++){
                    JSONObject o=a.optJSONObject(i);String k=id(o,"id");if(!k.isEmpty())player.put(k,label(o));
                }
            }}catch(Exception unreadable){inc("unreadable_directory");}
        }
        counts.put("player_folders_available",!player.isEmpty());
        for(int i=0;i<dirsNow.length();i++){
            JSONObject o=dirsNow.optJSONObject(i);String key=id(o,"id"),name=label(o);
            if(!TamilPackages.permittedVodCategory(name)){inc("outside_scope");continue;}
            if(key.isEmpty()){inc("invalid_ids");continue;}
            if(labels.containsKey(key)){inc("duplicate_folder_ids");continue;}
            labels.put(key,name);String group=AuditRouting.group(name);inc("selected_folders");
            Findings f=new Findings();
            if(!player.isEmpty()&&!player.containsKey(key)){inc("missing_folders");f.add("folder_missing");}
            if(player.containsKey(key)&&!name.equals(player.get(key))){inc("renamed_folders");f.add("folder_label_differs");}
            history("folder|"+key,name+"|"+group,f);
            for(String flag:f)sample(flag,key,key,group,name);
            dirs.put(ref(key),new JSONObject().put("group",group).put("root_rows",0).put("review_rows",0));
            localFolders.put(new JSONObject().put("id",key).put("name",clean(name)).put("group",group).put("ref",ref(key)).put("flags",new JSONArray(f)));
        }
        for(String key:player.keySet())if(!labels.containsKey(key))inc("retained_folders");
        if(labels.isEmpty())throw new IOException("No eligible catalogue");
        List<String> order=new ArrayList<>(labels.keySet());Collections.rotate(order,-((run-1)%order.size()));
        order.sort(Comparator.comparingInt(k->AuditRouting.showCategory(labels.get(k))?0:1));
        for(String key:order)heads.add(new Task(key,"0","0",1));
    }

    void enqueue(ArrayDeque<Task> queue,String cat,String parent,String season)throws Exception{
        Task first=new Task(cat,parent,season,1);String key=first.key();
        if(scheduled.add(key))queue.addLast(new Task(cat,parent,season,Math.max(1,positions.optInt(ref(key),1))));
    }
    void row(Task t,JSONObject o,Set<String> pageIds,JSONObject detail)throws Exception{
        String folder=labels.get(t.cat),group=AuditRouting.group(folder),key=itemId(o,t.depth);
        String title=o==null?"":o.optString("name",o.optString("title",""));
        String route=t.kind();
        Findings f=new Findings();
        if(key.isEmpty()){inc("invalid_ids");f.add("missing_id");}
        else if(!pageIds.add(key))f.add("duplicate_on_page");
        JSONObject row=new JSONObject().put("kind",t.kind()).put("folder",t.cat).put("parent",t.parent)
                .put("season",t.season).put("page",t.page).put("id",key).put("name",clean(title));
        String path=t.key()+"|"+key;
        if(t.depth==0&&o!=null){
            inc("root_rows");bump(detail,"root_rows",1);
            SortedSet<String> matches=ui.tiles.project(folder,o);
            boolean directoryMode=ui.automatic&&"series".equals(group);
            if(directoryMode){
                row.put("prior_candidates",new JSONArray(matches));
                if(matches.size()>1)inc("previously_ambiguous");
                String shortcut=AuditRouting.shortcut(folder,new PortalClient.ShowItem(o),labels);
                if(matches.isEmpty()&&!shortcut.isEmpty())inc("previously_unmapped_with_shortcut");
                if(ShortcutDirectory.GENERAL.equals(shortcut))inc("general_tv_rows");
                if(ShortcutDirectory.SINGLE.equals(shortcut))inc("standalone_video_rows");
                if(ShortcutDirectory.SPECIAL.equals(shortcut))inc("special_rows");
                if(shortcut.startsWith("Serials/"))inc("serial_rows");
                if(ShortcutDirectory.WEB.equals(shortcut))inc("web_series_rows");
                matches.clear();
                if(!shortcut.isEmpty())matches.add(shortcut);
            }
            route=join(matches);row.put("routes",new JSONArray(matches));
            PortalClient.ShowItem item=new PortalClient.ShowItem(o);
            if(matches.isEmpty()){
                inc("unmapped");
                if("series".equals(group))f.add(directoryMode||!AuditRouting.tamilShowItem(item)?"language_filter":
                    !AuditRouting.showEligible(item)?"standalone_in_series":"no_show_tile");
                else if(item.series)f.add("series_in_movie_or_sports");
                else if(!AuditRouting.movieEligible(o,item.metadata,folder))f.add("language_filter");
                else f.add("no_tile");
                inc(f.contains("language_filter")?"language_filtered":"no_tile");
            }
            if(!directoryMode&&"series".equals(group)&&!matches.isEmpty()){
                // Check what disappears if noisy generic genre tags are removed.
                Set<String> weak=new TreeSet<>();
                for(String tile:matches){
                    int slash=tile.indexOf('/');
                    if(!CuratedRoute.matches(tile.startsWith("Shows/")?"show":"serial",tile.substring(slash+1),folder,item.name,""))weak.add(tile);
                }
                if(!weak.isEmpty()){
                    inc("genre_only_rows");row.put("genre_only",new JSONArray(weak));
                    f.add(weak.size()==matches.size()?"genre_only_match":"genre_adds_tile");
                }
            }
            if(matches.size()>1){inc("multi_tile");if("series".equals(group))f.add("ambiguous_show_tiles");}
            if(!item.metadata.language.isEmpty()&&TamilPackages.excludedFromTamil(item.name,folder,item.metadata.language)&&
                    !"sports".equals(group)&&!matches.isEmpty()) f.add("language_conflict");
            if(item.metadata.language.isEmpty())inc("unknown_language");
            if(!"series".equals(group)&&!item.episodeNumbers.isEmpty())f.add("episode_numbers_outside_series");
            if(title.trim().isEmpty())f.add("no_title");
            for(String match:matches)bump(tiles,match,1);
            if(!key.isEmpty()){
                usedIds.add(key);
                types.computeIfAbsent(key,k->new HashSet<>()).add(group);
                Set<String> folders=sourceFolders.computeIfAbsent(key,k->new LinkedHashSet<>());
                if(!folders.add(t.cat))f.add("repeat_within_folder");
                if(types.get(key).size()>1){badIds.add(key);f.add("cross_type_id");}
                String signature=ref(title.trim().toLowerCase(Locale.ROOT));
                if(titleHashes.containsKey(key)&&!titleHashes.get(key).equals(signature))f.add("id_multiple_titles");
                titleHashes.put(key,signature);
                Set<String> distinct=routes.computeIfAbsent(key,k->new TreeSet<>());
                for(String m:matches)if(!distinct.add(m)&&folders.size()>1)inc("shared_tile_occurrences");
                row.put("ref",ref(key));
                if(!index.containsKey(key))index.put(key,row);
                if(AuditRouting.hasChildren(folder,o))enqueue(seasons,t.cat,key,"0");
                else if("series".equals(group)&&!item.episodeNumbers.isEmpty())inc("embedded_episode_lists");
            }
        }else if(t.depth>0&&o!=null){
            inc(t.depth==1?"season_rows":"episode_rows");
            String parent=id(o,"movie_id","show_id"),season=id(o,"season_id");
            boolean wrong=(!parent.isEmpty()&&!parent.equals(t.parent))||
                (t.depth==2&&!season.isEmpty()&&!season.equals(t.season));
            if(wrong){f.add("parent_link_conflict");inc("parent_conflicts");}
            if(parent.isEmpty()||(t.depth==2&&season.isEmpty()))inc("unconfirmed_links");
            if(t.depth==1&&!wrong&&!key.isEmpty()){
                if(!id(o,"episode_id").isEmpty()){f.add("episode_in_season_response");}
                else if(!season.isEmpty()&&!key.equals(season)){f.add("conflicting_season_ids");}
                else enqueue(episodes,t.cat,t.parent,key);
            }
            if(t.depth==2&&id(o,"episode_id").isEmpty())inc("generic_episode_ids");
        }
        if(!key.isEmpty())history(path,title.trim()+"|"+route,f);
        if(!f.isEmpty()){
            inc("review_rows");bump(detail,"review_rows",1);
            for(String reason:f)sample(reason,key,t.cat,route,title);
        }
        rows.put(row.put("flags",new JSONArray(f)));
    }
    void compareCache(Task t,Set<String> fresh,JSONObject page)throws Exception{
        Object local;
        try{
            local=feed.saved(t.cat,t.parent,t.season,t.page);
            if(local==null){inc("uncached_pages");page.put("comparison","NOT_CACHED");return;}
            Set<String> saved=ids(list(local),t.depth);
            Set<String> missing=CatalogueInspector.diff(fresh,saved),extra=CatalogueInspector.diff(saved,fresh);
            page.put("comparison","CACHED").put("missing",new JSONArray(missing)).put("retained",new JSONArray(extra));
            inc("compared_pages");bump(counts,"cache_missing",missing.size());bump(counts,"cache_extra",extra.size());
        }catch(Exception e){inc("cache_read_errors");page.put("comparison","UNREADABLE");}
    }
    void fetch(Task t)throws Exception{
        pause();requests++;control.progress("Checking "+t.kind()+"   "+requests+" / "+limit+"   •   "+value("root_rows")+" titles");
        JSONObject page=new JSONObject().put("kind",t.kind()).put("category",t.cat).put("parent",t.parent).put("season",t.season).put("page",t.page);
        pages.put(page);
        Object payload;JSONArray data;
        try{payload=feed.page(t.cat,t.parent,t.season,t.page);data=list(payload);check();consecutiveFailures=0;}
        catch(InterruptedException e){throw e;}
        catch(Exception e){
            check();inc("page_errors");page.put("comparison","FAILED");
            int code=feed.http();if(code==401||code==403||code==429||++consecutiveFailures>=3)throttled=true;
            return;
        }
        if(data.length()>500)throw new IOException("Page beyond budget");
        inc(t.depth==0?"root_pages":t.depth==1?"season_pages":"episode_pages");
        JSONObject detail=dirs.getJSONObject(ref(t.cat));
        if(t.depth==0)folderIds.add(t.cat);
        int total=payload instanceof JSONObject?((JSONObject)payload).optInt("total_items",-1):-1;
        int last=payload instanceof JSONObject?((JSONObject)payload).optInt("last_page",-1):-1;
        int size=payload instanceof JSONObject?((JSONObject)payload).optInt("max_page_items",-1):-1;
        page.put("rows",data.length()).put("total",total);
        String cursor=ref(t.key());
        Set<String> fresh=ids(data,t.depth);
        compareCache(t,fresh,page);
        if(data.length()==0){
            if(t.page==1||total>0&&size>0&&(long)(t.page-1)*size<total){inc("suspicious_empty");page.put("empty_unconfirmed",true);}
            if(t.page>1)positions.put(cursor,1);
            return;
        }
        String fp=ref(new TreeSet<>(fresh).toString());
        if(!fresh.isEmpty()&&(!fingerprints.computeIfAbsent(t.key(),k->new HashSet<>()).add(fp)||
                (t.page>1&&fp.equals(positions.optString("prior"+cursor,""))))){
            inc("repeat_pages");page.put("repeat",true);positions.put(cursor,1);return;
        }
        if(t.page>1)positions.put("prior"+cursor,fp);
        Set<String> inPage=new HashSet<>();long prev=Long.MAX_VALUE;boolean dates=true;
        int shift=(run-1)%data.length();
        for(int i=0;i<data.length();i++){
            if((i&15)==0)check();
            JSONObject actual=data.optJSONObject(i);
            long added=actual==null?0:new PortalClient.Movie(actual).added;
            if(added<=0)dates=false;
            else{if(added>prev)inc("server_order_inversions");prev=added;}
            row(t,data.optJSONObject((i+shift)%data.length()),inPage,detail);
        }
        if(!dates)inc("date_unknown_pages");
        if(fresh.isEmpty()){inc("invalid_id_pages");return;}
        boolean terminal=(last>0&&t.page>=last)||(total>0&&size>0&&size<=data.length()&&(long)t.page*size>=total)
                ||(t.page==1&&total>0&&data.length()>=total);
        if(terminal){positions.put(cursor,1);positions.remove("prior"+cursor);return;}
        int next=t.page+1;
        if(t.depth==0&&t.page==1)next=Math.max(2,positions.optInt(cursor,2));
        positions.put(cursor,next);
        if(t.depth==0)tails.addLast(new Task(t.cat,"0","0",next));
        // Hierarchy requests take one page per object per run, with a separate continuation per path.
    }
    Task pick(int turn){
        if(!heads.isEmpty())return heads.removeFirst();
        if(turn%4==0&&!seasons.isEmpty())return seasons.removeFirst();
        if(turn%4==1&&!episodes.isEmpty())return episodes.removeFirst();
        if(!tails.isEmpty())return tails.removeFirst();
        if(!episodes.isEmpty())return episodes.removeFirst();
        return seasons.pollFirst();
    }
    Result run()throws Exception{
        live();folders();
        int turn=0;
        while(requests<limit&&!throttled){
            Task task=pick(turn++);if(task==null)break;
            fetch(task);
        }
        check();
        for(String id:usedIds){
            if(sourceFolders.get(id).size()>1){
                inc("shared_source_ids");
                if(ui.automatic&&types.get(id).contains("series")&&routes.get(id).size()>1){
                    inc("shortcut_conflicts");
                    JSONObject record=index.get(id);JSONArray warnings=record.getJSONArray("flags");
                    if(warnings.length()==0){
                        inc("review_rows");bump(dirs.getJSONObject(ref(record.getString("folder"))),"review_rows",1);
                    }
                    warnings.put("different_source_shortcuts");
                    record.put("sampled_routes",new JSONArray(routes.get(id)));
                    sample("different_source_shortcuts",id,record.getString("folder"),join(routes.get(id)),record.optString("name"));
                }
            }
            if(ui.cards.containsKey(id)){
                inc("cards_compared");Set<String> projected=routes.get(id);
                for(String r:ui.cards.get(id))if(!projected.contains(r)){
                    inc("card_routes_to_review");sample("card_route_not_in_sample",id,"observed",r,"");
                }
            }
        }
        // A pin is an independent human expectation, never a write to a player's routing.
        for(String key:usedIds){
            String tag=ref(key),expected=ui.expected.get(tag);
            if(expected==null)continue;
            evidence.add(tag);inc("checked_expectations");
            JSONObject row=index.get(key);
            SortedSet<String> actual=new TreeSet<>(routes.get(key));
            String reason="";
            if(!actual.contains(expected)){reason="expected_route_absent";inc("different_expectations");}
            else if(actual.size()>1){reason="expected_plus_other_tiles";inc("extra_routes");}
            else inc("matching_expectations");
            row.put("expected",expected).put("sampled_routes",new JSONArray(actual));
            if(!reason.isEmpty()){
                JSONArray pending=row.getJSONArray("flags");
                if(pending.length()==0){
                    inc("review_rows");bump(dirs.getJSONObject(ref(row.getString("folder"))),"review_rows",1);
                }
                pending.put(reason);
                sample(reason,key,row.getString("folder"),"want "+expected+" got "+join(actual),row.optString("name"));
            }
        }
        counts.put("unseen_expectations",ui.expected.size()-evidence.size());
        counts.put("directory_mode",ui.automatic);
        counts.put("requests",requests).put("folders_sampled",folderIds.size()).put("distinct_root_ids",usedIds.size())
            .put("cross_type_ids",badIds.size()).put("cards_in_memory",ui.cards.size()).put("stopped_on_error",throttled)
            .put("pending_this_batch",heads.size()+tails.size()+seasons.size()+episodes.size());
        // Keep only positive observations. Unseen or missing IDs are never deletions.
        for(Map.Entry<String,String> e:observed.entrySet()){
            if(baseline.length()<40000||baseline.has(e.getKey()))baseline.put(e.getKey(),e.getValue());
            else inc("history_limit");
        }
        if(positions.length()>20000){inc("cursor_limit");trim(positions,18000);}
        state.put("runs",run);
        JSONArray trend=new JSONArray(),prior=state.optJSONArray("trend");
        if(prior!=null)for(int i=Math.max(0,prior.length()-7);i<prior.length();i++)trend.put(prior.get(i));
        trend.put(new JSONObject().put("run",run).put("at",started).put("checked",usedIds.size()).put("rows",value("root_rows"))
          .put("changed",value("changed_paths")).put("unmapped",value("no_tile")).put("weak",value("genre_only_rows"))
          .put("choices_checked",value("checked_expectations")).put("choice_alerts",value("different_expectations")+value("extra_routes")).put("review_rows",value("review_rows"))
          .put("errors",value("page_errors")).put("episode_rows",value("episode_rows")));
        state.put("trend",trend);
        String summary="Scan "+run+"   •   "+usedIds.size()+" unique VOD IDs   •   "+value("live_selected")+" live IDs\n"+
            value("season_rows")+" season rows   •   "+value("episode_rows")+" episode rows\n"+
            value("general_tv_rows")+" in More TV   •   "+value("no_tile")+" without a tile   •   "+value("language_filtered")+" filtered by language\n"+
            value("changed_paths")+" changed paths   •   "+value("review_rows")+" diagnostic flags by row\n"+
            (ui.expected.isEmpty()?"":value("checked_expectations")+" checked choices   •   "+(value("different_expectations")+value("extra_routes"))+" differences   •   "+value("unseen_expectations")+" outside sample\n")+
            value("shared_source_ids")+" shared IDs   •   "+value("shortcut_conflicts")+" shortcut conflicts   •   "+value("cards_compared")+" IDs seen in lists   •   "+value("page_errors")+" page errors\n"+
            (throttled?"Stopped early. ":"")+"Sample only. Missing data cannot confirm a deletion.";
        JSONObject remote=new JSONObject().put("schema","jb.category.audit.1").put("version",BUILD)
          .put("scope","SAMPLE_ONLY").put("run",run).put("at",started).put("counts",counts).put("reasons",flags)
          .put("tile_occurrences",tiles).put("trend",trend).put("examples",examples).put("labels_enabled",shareNames);
        if(dirs.length()<=75)remote.put("folder_totals",dirs);else remote.put("folder_totals_omitted",true);
        if(remote.toString().length()>38000){remote.remove("folder_totals");remote.put("folder_totals_omitted",true);}
        if(remote.toString().length()>38000){remote.remove("examples");remote.put("examples_omitted",true);}
        JSONObject local=new JSONObject(remote.toString()).put("summary",summary).put("directory",localFolders).put("pages",pages).put("items",rows);
        return new Result(state,local,remote,summary);
    }
    static List<String> choices(AuditRouting.Tiles tiles){
        List<String> choices=new ArrayList<>();
        for(String key:tiles.shows)choices.add("Shows/"+key);
        Collections.addAll(choices,ShortcutDirectory.WEB,ShortcutDirectory.GENERAL,ShortcutDirectory.SINGLE,ShortcutDirectory.SPECIAL);
        for(String key:tiles.serials)choices.add("Serials/"+key);
        for(String key:tiles.movies)choices.add("Movies/"+key);
        for(String key:tiles.sports)if(!"live_sports".equals(key))choices.add("Sports/"+key);
        return choices;
    }
    static String join(Collection<String> routes){StringBuilder b=new StringBuilder();for(String r:routes){if(b.length()>0)b.append(',');b.append(r);}return b.toString();}
    static void trim(JSONObject data,int max){
        if(data.length()<=max)return;
        ArrayList<String> keys=new ArrayList<>();Iterator<String> i=data.keys();
        while(i.hasNext()&&keys.size()<data.length()-max)keys.add(i.next());
        for(String key:keys)data.remove(key);
    }
}
