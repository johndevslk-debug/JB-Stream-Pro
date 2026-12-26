package com.jb.streampro;

import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Experimental legacy subscriber adapter. Use only a provider-approved endpoint and assigned MAC. */
final class PortalClient {
    private String endpoint;
    final String mac;
    private volatile String token;
    int lastHttpStatus;
    String lastLookupMode="",lastLookupStage="resolve";
    private final Map<String,String> vodScope=new LinkedHashMap<>();
    private File catalogueDir;
    private boolean refreshCatalogue;
    private static final long CATALOGUE_TTL=CatalogueSyncPolicy.HOUR_MS;
    private static final long CATALOGUE_LIMIT=96L*1024*1024;
    final Map<String,String> genres=new LinkedHashMap<>();
    static final class Channel {
        final String name, command, id, genre, language, logo;
        final List<String> logos;
        Channel(String name, String command, String id, String genre) {this(name,command,id,genre,"");}
        Channel(String name, String command, String id, String genre,String language) {
            this(name,command,id,genre,language,"");
        }
        Channel(String name,String command,String id,String genre,String language,String logo){
            this(name,command,id,genre,language,logo==null||logo.trim().isEmpty()?Collections.emptyList():Collections.singletonList(logo));
        }
        Channel(String name,String command,String id,String genre,String language,List<String> logos){
            this.name=name;this.command=command;this.id=id;this.genre=genre;this.language=language;
            this.logos=Collections.unmodifiableList(new ArrayList<>(logos));this.logo=logos.isEmpty()?"":logos.get(0);
        }
        public String toString() { return name; }
    }
    PortalClient(String url, String mac) throws Exception {
        URI uri = new URI(url.trim());
        if (!allowedPortal(uri) || uri.getHost()==null || uri.getUserInfo()!=null || uri.getQuery()!=null || uri.getFragment()!=null)
            throw new IOException("Enter an approved HTTPS portal or http://new.gprod.co.");
        // Preserve the provider-supplied endpoint instead of guessing the API path.
        String path=uri.getPath();
        if(path==null||path.isEmpty()) path="/";
        endpoint=new URI(uri.getScheme().toLowerCase(Locale.ROOT),null,uri.getHost(),uri.getPort(),path,null,null).toString();
        this.mac=mac.trim().toUpperCase(Locale.ROOT);
        if(!this.mac.matches("(?:[0-9A-F]{2}:){5}[0-9A-F]{2}")) throw new IOException("Enter your provider-assigned MAC in XX:XX:XX:XX:XX:XX format.");
    }
    PortalClient(String url,String mac,File storage) throws Exception {
        this(url,mac);
        if(storage!=null)catalogueDir=new File(storage,digest(endpoint+"|"+this.mac));
    }
    private static String digest(String key) throws Exception {
        byte[] hash=java.security.MessageDigest.getInstance("SHA-256").digest(key.getBytes(StandardCharsets.UTF_8));
        StringBuilder result=new StringBuilder();for(byte b:hash)result.append(String.format(Locale.ROOT,"%02x",b&255));return result.toString();
    }
    void setCatalogueRefresh(boolean refresh){refreshCatalogue=refresh;}
    private File vodMarker(){return catalogueDir==null?null:new File(catalogueDir,"vod-revalidate.marker");}
    void markVodForRevalidation(){File marker=vodMarker();if(marker==null)return;try{if(catalogueDir.isDirectory()||catalogueDir.mkdirs()){try(FileOutputStream out=new FileOutputStream(marker)){out.write(1);}marker.setLastModified(System.currentTimeMillis());}}catch(IOException ignored){}}
    private long vodRevalidationTime(){File marker=vodMarker();return marker==null?0:marker.lastModified();}
    private static Object readCatalogue(File file) throws Exception {
        if(!file.isFile()||file.length()>20_000_000)throw new IOException("No saved catalogue page.");
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try(InputStream in=new FileInputStream(file)){byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1){out.write(buffer,0,n);if(out.size()>20_000_000)throw new IOException("Saved page exceeds limit.");}}
        return new JSONObject(out.toString(StandardCharsets.UTF_8.name())).get("data");
    }
    private static boolean sameBytes(File file,byte[] bytes)throws IOException{try(InputStream in=new BufferedInputStream(new FileInputStream(file))){for(byte b:bytes)if(in.read()!=(b&255))return false;return in.read()==-1;}}
    private void trimCatalogue(File keep) {
        File[] files=catalogueDir.listFiles((dir,name)->name.endsWith(".json"));if(files==null)return;
        long total=0;for(File f:files)total+=f.length();
        if(total<=CATALOGUE_LIMIT)return;
        Arrays.sort(files,Comparator.comparingLong(File::lastModified));
        for(File f:files){if(total<=CATALOGUE_LIMIT)break;if(f.equals(keep))continue;long size=f.length();if(f.delete())total-=size;}
    }
    private Object catalogueCall(String type,String action,String extra) throws Exception {return catalogueCall(type,action,extra,genres);}
    private Object catalogueCall(String type,String action,String extra,Map<String,String> filterGenres) throws Exception {
        boolean live="itv".equals(type)&&"get_all_channels".equals(action);
        boolean vodCategories="vod".equals(type)&&"get_categories".equals(action);
        if(catalogueDir==null){Object v=call(type,action,extra);return live?scopedLive(v,filterGenres):vodCategories?scopedVodCategories(v):v;}
        File file=new File(catalogueDir,digest(type+"|"+action+"|"+extra)+".json");
        long watermark="vod".equals(type)&&"get_ordered_list".equals(action)?vodRevalidationTime():0;
        if(!refreshCatalogue&&CatalogueSyncPolicy.fresh(System.currentTimeMillis(),file.lastModified(),watermark)){try{return readCatalogue(file);}catch(Exception ignored){}}
        Object value;
        try{Object raw=call(type,action,extra);value=live?scopedLive(raw,filterGenres):vodCategories?scopedVodCategories(raw):raw;
            if(live||vodCategories||("itv".equals(type)&&"get_genres".equals(action))){
                try{value=retainAbsentDirectoryRows(raw,value,readCatalogue(file));}catch(Exception ignored){}
            }
        }catch(Exception error){
            String msg=error.getMessage();
            if(refreshCatalogue||(msg!=null&&(msg.startsWith("Portal denied")||msg.startsWith("Portal rate limit"))))throw error;
            try{return readCatalogue(file);}catch(Exception ignored){throw error;}
        }
        JSONArray rows=value instanceof JSONArray?(JSONArray)value:value instanceof JSONObject?((JSONObject)value).optJSONArray("data"):null;
        // Preserve an existing nonempty snapshot when a provider unexpectedly returns an empty live list.
        if(rows==null||(("get_all_channels".equals(action)||"get_categories".equals(action))&&rows.length()==0)){
            if(!refreshCatalogue){try{return readCatalogue(file);}catch(Exception ignored){}}
            return value;
        }
        // Sports VOD pages with uncertain per-item language are not persisted as raw catalogue pages.
        if("vod".equals(type)&&"get_ordered_list".equals(action)){String cat=categoryFromExtra(extra);if(TamilPackages.sportLabel(vodScope.getOrDefault(cat,"")))return value;}
        try{
            if(catalogueDir.isDirectory()||catalogueDir.mkdirs()){
                byte[] bytes=new JSONObject().put("data",value).toString().getBytes(StandardCharsets.UTF_8);
                if(bytes.length<=20_000_000){
                    try{if(file.isFile()&&file.length()==bytes.length&&sameBytes(file,bytes)){file.setLastModified(System.currentTimeMillis());return value;}}catch(Exception ignored){}
                    android.util.AtomicFile atomic=new android.util.AtomicFile(file);
                    FileOutputStream stream=null;
                    try{stream=atomic.startWrite();stream.write(bytes);atomic.finishWrite(stream);stream=null;}catch(Exception failure){if(stream!=null)atomic.failWrite(stream);}
                    trimCatalogue(file);
                }
            }
        }catch(Exception ignored){} // Storage failures must not prevent online browsing.
        return value;
    }
    private static String categoryFromExtra(String extra){for(String part:extra.split("&"))if(part.startsWith("category="))try{return java.net.URLDecoder.decode(part.substring(9),"UTF-8");}catch(Exception ignored){}return "";}
    private static JSONArray rows(Object v)throws IOException{JSONArray a=v instanceof JSONArray?(JSONArray)v:v instanceof JSONObject?((JSONObject)v).optJSONArray("data"):null;if(a==null)throw new IOException("Unsupported catalogue response.");return a;}
    private static Object scopedLive(Object value,Map<String,String> labels)throws Exception{JSONArray a=rows(value),out=new JSONArray();Set<String> seen=new HashSet<>();for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o==null)continue;String command=o.optString("cmd",""),name=o.optString("name",""),id=o.optString("id",""),genre=o.optString("tv_genre_id",o.optString("genre_id","")),lang=language(o);if(command.isEmpty()||"null".equals(command))continue;Channel c=new Channel(name,command,id,genre,lang,ArtworkSources.channelCandidates(o));if(TamilPackages.mask(c,labels.getOrDefault(genre,""))!=0&&(id.isEmpty()||seen.add(id)))out.put(new JSONObject().put("name",name).put("id",id).put("cmd",command).put("tv_genre_id",genre).put("language",lang).put("logo",c.logo).put("logos",new JSONArray(c.logos)));}return out;}
    private static Object scopedVodCategories(Object value)throws Exception{JSONArray a=rows(value),out=new JSONArray();for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&TamilPackages.permittedVodCategory(o.optString("title",o.optString("name",""))))out.put(o);}return out;}
    // Directory responses do not prove deletions. Keep previously verified IDs absent from the fresh response.
    // An ID explicitly returned outside the selected scope is not retained.
    static JSONArray retainAbsentDirectoryRows(Object raw,Object selected,Object previous)throws Exception{
        Set<String> present=new HashSet<>(),seen=new HashSet<>();JSONArray out=new JSONArray();
        JSONArray fresh=rows(raw),filtered=rows(selected),old=rows(previous);
        for(int i=0;i<fresh.length();i++){JSONObject o=fresh.optJSONObject(i);if(o!=null&&!o.optString("id","").isEmpty())present.add(o.optString("id"));}
        for(int i=0;i<filtered.length();i++){JSONObject o=filtered.optJSONObject(i);if(o==null)continue;String id=o.optString("id","");if(id.isEmpty()||seen.add(id))out.put(o);}
        for(int i=0;i<old.length();i++){JSONObject o=old.optJSONObject(i);if(o==null)continue;String id=o.optString("id","");if(!id.isEmpty()&&!present.contains(id)&&seen.add(id))out.put(o);}
        return out;
    }
    Object inspectorCategories()throws Exception{requireSession();return call("vod","get_categories","");}
    Object inspectorGenres()throws Exception{requireSession();return call("itv","get_genres","");}
    Object inspectorCached(String type,String action,String extra)throws Exception{
        requireSession();if(catalogueDir==null)return null;
        File file=new File(catalogueDir,digest(type+"|"+action+"|"+extra)+".json");
        return file.isFile()?readCatalogue(file):null;
    }
    Object inspectorCachedVod(String category,String parent,String season,int page)throws Exception{
        return inspectorCached("vod","get_ordered_list","&movie_id="+enc(parent)+"&season_id="+enc(season)+"&episode_id=0&fav=0&hd=0&not_ended=0&max_page_items=200&p="+page+"&category="+enc(category)+"&sortby=added");
    }
    private static boolean allowedPortal(URI u) { return "https".equalsIgnoreCase(u.getScheme()) || ("http".equalsIgnoreCase(u.getScheme()) && "new.gprod.co".equalsIgnoreCase(u.getHost())); }
    private static String enc(String s) throws Exception { return URLEncoder.encode(s,"UTF-8"); }
    private Object call(String type,String action,String extra) throws Exception {
        lastHttpStatus=0;
        long traceStart=android.os.SystemClock.elapsedRealtime();
        URI original=new URI(endpoint+"?type="+enc(type)+"&action="+enc(action)+"&JsHttpRequest=1-xml"+extra);
        URI current=original;
        for(int hop=0;hop<=4;hop++) {
        HttpURLConnection c=(HttpURLConnection)current.toURL().openConnection();
        c.setConnectTimeout(12000); c.setReadTimeout(18000); c.setInstanceFollowRedirects(false);
        c.setRequestProperty("Accept","application/json");
        c.setRequestProperty("User-Agent","JB-Stream-Pro/0.1");
        c.setRequestProperty("Cookie","mac="+enc(mac)+"; stb_lang=en; timezone=America%2FToronto");
        if(token!=null) c.setRequestProperty("Authorization","Bearer "+token);
        try {
            int status=c.getResponseCode();lastHttpStatus=status;IntelligenceLab.http(type,action,status,android.os.SystemClock.elapsedRealtime()-traceStart);
            if(status==401||status==403){token=null;throw new IOException("Portal denied access. Reconnect with your authorized profile or contact your provider.");}
            if(status==429)throw new IOException("Portal rate limit. Wait before retrying.");
            if(status==404) throw new IOException("HTTP 404 during "+action+". Ask provider for its supported subscriber API endpoint.");
            if(status==301||status==302||status==303||status==307||status==308) {
                String location=c.getHeaderField("Location");
                if(location==null||location.isEmpty()) throw new IOException("Portal returned a redirect without a destination.");
                if(hop==4) throw new IOException("Too many portal redirects. Ask your provider for its API endpoint.");
                URI next;
                try { next=current.resolve(location); }
                catch(IllegalArgumentException e) { throw new IOException("Invalid portal redirect."); }
                if(!safeRedirect(current,next)) throw new IOException("Portal redirect changes host, port or reduces transport security. Ask your provider to confirm the final endpoint.");
                current=next;
                continue;
            }
            if(status>=300&&status<400) throw new IOException("Unsupported portal redirect during "+action+".");
            if(status!=200) throw new IOException("Portal returned HTTP "+status+" during "+action+". Verify the approved endpoint.");
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            try(InputStream in=c.getInputStream()) { byte[] b=new byte[8192]; int n; while((n=in.read(b))!=-1){out.write(b,0,n); if(out.size()>20_000_000) throw new IOException("Portal response exceeds limit.");} }
            JSONObject root;
            try { root=new JSONObject(out.toString(StandardCharsets.UTF_8.name())); }
            catch(JSONException e) { throw new IOException("Portal returned non-JSON content during "+action+". Ask provider for the supported subscriber API URL."); }
            if(!root.has("js")||root.isNull("js")) throw new IOException("Unexpected portal response; provider compatibility required.");
            // Pin a successful handshake route only if the redirect preserved the exact request query.
            if("handshake".equals(action)&&Objects.equals(original.getRawQuery(),current.getRawQuery())) {
                endpoint=new URI(current.getScheme(),null,current.getHost(),current.getPort(),current.getPath(),null,null).toString();
            }
            Object payload=root.get("js");IntelligenceLab.response(type,action,payload,out.size(),android.os.SystemClock.elapsedRealtime()-traceStart);return payload;
        } catch(Exception e){if(!"stb".equals(type))IntelligenceLab.failure("api",e);throw e;} finally { c.disconnect(); }
        }
        throw new IOException("Portal redirect limit reached.");
    }
    private static int effectivePort(URI u) { return u.getPort()!=-1?u.getPort():("https".equalsIgnoreCase(u.getScheme())?443:80); }
    private static boolean safeRedirect(URI from,URI to) {
        if(!allowedPortal(to)||to.getHost()==null||!from.getHost().equalsIgnoreCase(to.getHost())||to.getUserInfo()!=null||to.getFragment()!=null) return false;
        if(from.getScheme().equalsIgnoreCase(to.getScheme())) return effectivePort(from)==effectivePort(to);
        return "http".equalsIgnoreCase(from.getScheme())&&"https".equalsIgnoreCase(to.getScheme())&&effectivePort(from)==80&&effectivePort(to)==443;
    }
    interface ConnectProgress {void stage(String message);}
    List<Channel> connect() throws Exception {return connect(message->{});}
    void connectShowsOnly(ConnectProgress progress) throws Exception {
        progress.stage("Connecting: requesting session…");token=null;
        Object response=call("stb","handshake","&token=");
        if(!(response instanceof JSONObject)) throw new IOException("Unsupported handshake response.");
        token=((JSONObject)response).optString("token", "");
        if(token.isEmpty()||token.indexOf('\n')>=0||token.indexOf('\r')>=0){token=null;throw new IOException("No valid authorized session received.");}
        progress.stage("Connecting: checking provider profile…");
        Object profile=call("stb","get_profile", "");
        if(!(profile instanceof JSONObject)) throw new IOException("Provider profile not available.");
    }
    List<Channel> connect(ConnectProgress progress) throws Exception {
        connectShowsOnly(progress);
        progress.stage("Connecting: loading TV categories…");genres.clear();
        try {
            Object genrePayload=catalogueCall("itv","get_genres","");
            JSONArray rows=genrePayload instanceof JSONArray?(JSONArray)genrePayload:
                genrePayload instanceof JSONObject?((JSONObject)genrePayload).optJSONArray("data"):null;
            if(rows!=null) for(int i=0;i<rows.length();i++){
                JSONObject g=rows.optJSONObject(i);if(g==null)continue;
                String id=g.optString("id",""), title=g.optString("title","");
                if(!id.isEmpty()&&!title.isEmpty()&&!"*".equals(id))genres.put(id,title);
            }
        }catch(IOException e){
            if(e.getMessage()!=null&&e.getMessage().startsWith("Portal denied"))throw e;
        }catch(JSONException ignored){}
        progress.stage("Connecting: loading selected live catalogue…");return catalogueChannels();
    }
    Map<String,String> refreshGenreSnapshot() throws Exception {
        requireSession();Object obj=catalogueCall("itv","get_genres","");
        JSONArray rows=obj instanceof JSONArray?(JSONArray)obj:obj instanceof JSONObject?((JSONObject)obj).optJSONArray("data"):null;
        if(rows==null)throw new IOException("Provider did not return TV genres.");
        Map<String,String> result=new LinkedHashMap<>();
        for(int i=0;i<rows.length();i++){JSONObject o=rows.optJSONObject(i);if(o==null)continue;String id=o.optString("id",""),title=o.optString("title","");if(!id.isEmpty()&&!title.isEmpty()&&!"*".equals(id))result.put(id,title);}
        return result;
    }
    Object intelligenceChannels() throws Exception {requireSession();return call("itv","get_all_channels","");}
    Object intelligenceVod(String category,String movieId,String seasonId,String query,int page)throws Exception{
        requireSession();return call("vod","get_ordered_list","&movie_id="+enc(movieId)+"&season_id="+enc(seasonId)+"&episode_id=0&fav=0&hd=0&not_ended=0&max_page_items=200&p="+page+"&category="+enc(category)+"&sortby=added"+(query.isEmpty()?"":"&search="+enc(query)));
    }
    Object intelligenceEpg(String id)throws Exception{requireSession();return call("itv","get_short_epg","&ch_id="+enc(id)+"&size=5");}
    List<Channel> catalogueChannels() throws Exception {return catalogueChannels(genres);}
    List<Channel> catalogueChannels(Map<String,String> labels) throws Exception {
        requireSession();
        Object payload=catalogueCall("itv","get_all_channels","",labels);
        JSONArray rows=payload instanceof JSONArray?(JSONArray)payload:payload instanceof JSONObject?((JSONObject)payload).optJSONArray("data"):null;
        if(rows==null) throw new IOException("Unsupported channel list format.");
        ArrayList<Channel> result=new ArrayList<>();
        for(int i=0;i<rows.length();i++) { JSONObject o=rows.optJSONObject(i); if(o==null)continue; String cmd=o.optString("cmd", ""); if(!cmd.isEmpty()) result.add(new Channel(o.optString("name","Channel "+(i+1)),cmd,o.optString("id",""),o.optString("tv_genre_id",o.optString("genre_id","")),language(o),ArtworkSources.channelCandidates(o))); }
        return result;
    }
    String epg(Channel channel) throws Exception {
        if(channel.id.isEmpty())return "No programme guide available.";
        Object obj=call("itv","get_short_epg","&ch_id="+enc(channel.id)+"&size=5");
        JSONArray rows=obj instanceof JSONArray?(JSONArray)obj:obj instanceof JSONObject?((JSONObject)obj).optJSONArray("data"):null;
        if(rows==null&&obj instanceof JSONObject)rows=((JSONObject)obj).optJSONArray(channel.id);
        if(rows==null||rows.length()==0)return "No programme guide returned by provider.";
        StringBuilder result=new StringBuilder();
        for(int i=0;i<Math.min(rows.length(),5);i++){
            JSONObject item=rows.optJSONObject(i);if(item==null)continue;
            String title=item.optString("name",item.optString("title",""));
            String time=item.optString("time",item.optString("start_timestamp",""));
            if(!title.isEmpty()){if(result.length()>0)result.append("\n\n");if(!time.isEmpty()&&!time.matches("[0-9]{9,}"))result.append(time).append("  ");result.append(title);}
        }
        return result.length()==0?"No programme titles returned by provider.":result.toString();
    }
    static String language(JSONObject o){
        for(String key:new String[]{"language","languages","audio_language","audio_languages","lang","language_name"}){
            String v=o.optString(key,"").trim();if(!v.isEmpty()&&!"null".equalsIgnoreCase(v))return v;
        }return "";
    }
    private static final String[] ADDED_DATE_KEYS={"added","added_at","date_added","created_at"};
    private static final ThreadLocal<java.text.SimpleDateFormat[]> DATE_FORMATS=new ThreadLocal<java.text.SimpleDateFormat[]>(){
        @Override protected java.text.SimpleDateFormat[] initialValue(){
            String[] patterns={"yyyy-MM-dd HH:mm:ss","yyyy-MM-dd'T'HH:mm:ssXXX","yyyy-MM-dd"};
            java.text.SimpleDateFormat[] formats=new java.text.SimpleDateFormat[patterns.length];
            for(int i=0;i<patterns.length;i++){
                formats[i]=new java.text.SimpleDateFormat(patterns[i],Locale.ROOT);
                formats[i].setLenient(false);formats[i].setTimeZone(TimeZone.getTimeZone("UTC"));
            }
            return formats;
        }
    };
    static final class Movie {
        final String id,name,command,year,description,poster,rating,duration,genre,language;
        final long added;
        final List<String> posters;
        final ExternalArtworkRef filmArt;
        Movie(JSONObject o){filmArt=ArtworkSources.film(o);id=o.optString("id","");name=o.optString("name",o.optString("title","Untitled"));command=o.optString("cmd","");year=o.optString("year","");description=field(o,"description","plot");posters=ArtworkSources.candidates(o);poster=posters.isEmpty()?"":posters.get(0);rating=field(o,"rating_imdb","imdb_rating","imdb","rating");duration=field(o,"time","duration","runtime");genre=field(o,"genres_str","genre","genres","genre_name");language=PortalClient.language(o);added=addedTime(o);}
        private static String field(JSONObject o,String... keys){for(String k:keys){String v=o.optString(k,"").trim();if(!v.isEmpty()&&!"null".equalsIgnoreCase(v))return v;}return "";}
        private static long addedTime(JSONObject o){
            for(String key:ADDED_DATE_KEYS){
                String value=o.optString(key,"").trim();if(value.isEmpty())continue;
                try{long epoch=Long.parseLong(value);if(epoch>=1000000000000L&&epoch<10000000000000L)return epoch;if(epoch>=1000000000L&&epoch<10000000000L)return epoch*1000L;}catch(NumberFormatException ignored){}
                for(java.text.SimpleDateFormat f:DATE_FORMATS.get()){
                    try{java.text.ParsePosition pos=new java.text.ParsePosition(0);Date d=f.parse(value,pos);if(d!=null&&pos.getIndex()==value.length()&&d.getTime()>0)return d.getTime();}catch(IllegalArgumentException ignored){}
                }
            }return 0;
        }
    }
    static final class MoviePage {
        final List<Movie> rows; final boolean more,hasAddedDates;
        final int total,rawCount,pageSize,lastPage;final String pageKey;
        MoviePage(List<Movie> rows,boolean more,boolean hasAddedDates,int total,int rawCount,int pageSize,int lastPage,String pageKey){this.rows=rows;this.more=more;this.hasAddedDates=hasAddedDates;this.total=total;this.rawCount=rawCount;this.pageSize=pageSize;this.lastPage=lastPage;this.pageKey=pageKey;}
    }
    private void requireSession() throws IOException {
        if(token==null||token.isEmpty())throw new IOException("Connect your authorized portal first.");
    }
    Map<String,String> movieCategories() throws Exception {
        requireSession();Object obj=catalogueCall("vod","get_categories","");
        JSONArray rows=obj instanceof JSONArray?(JSONArray)obj:obj instanceof JSONObject?((JSONObject)obj).optJSONArray("data"):null;
        if(rows==null)throw new IOException("Provider did not return supported movie categories.");
        Map<String,String> result=new LinkedHashMap<>();result.put("*","All movies");
        for(int i=0;i<rows.length();i++){JSONObject o=rows.optJSONObject(i);if(o==null)continue;
            String id=o.optString("id",""),name=o.optString("title",o.optString("name",""));
            if(!id.isEmpty()&&!name.isEmpty()&&!"*".equals(id))result.put(id,name);}
        vodScope.clear();vodScope.putAll(result);return result;
    }
    List<String> posterUrls(Movie movie){
        LinkedHashSet<String> urls=new LinkedHashSet<>();for(String candidate:movie.posters){String u=artworkUrl(candidate);if(!u.isEmpty())urls.add(u);}
        return new ArrayList<>(urls);
    }
    List<String> channelLogoUrls(Channel channel){
        LinkedHashSet<String> urls=new LinkedHashSet<>();for(String candidate:channel.logos){String url=artworkUrl(candidate);if(!url.isEmpty())urls.add(url);}
        return new ArrayList<>(urls);
    }
    String posterUrl(Movie movie){List<String> urls=posterUrls(movie);return urls.isEmpty()?"":urls.get(0);}
    String artworkUrl(String artwork){URI uri=ArtworkSources.resolve(endpoint,artwork);return uri==null?"":uri.toASCIIString();}
    Map<String,String> artworkHeaders(URI target){
        // Provider authentication remains on its explicitly configured origin; no headers leak to a CDN redirect.
        if(!ArtworkSources.sameOrigin(ArtworkSources.uri(endpoint),target))return Collections.emptyMap();
        Map<String,String> headers=new LinkedHashMap<>();
        try{headers.put("Cookie","mac="+enc(mac)+"; stb_lang=en; timezone=America%2FToronto");}catch(Exception ignored){}
        String session=token;if(session!=null&&!session.isEmpty())headers.put("Authorization","Bearer "+session);
        return headers;
    }
    private static int positiveMetadata(JSONObject o,String... names){if(o!=null)for(String name:names){int n=o.optInt(name,-1);if(n>0)return n;}return -1;}
    MoviePage movies(String category,String search,int page,boolean newestFirst) throws Exception {
        requireSession();String parameters="&movie_id=0&season_id=0&episode_id=0&fav=0&hd=0&not_ended=0&max_page_items=200&p="+page+"&category="+enc(category)+(search.isEmpty()?"":"&search="+enc(search))+(newestFirst?"&sortby=added":"");
        Object obj=catalogueCall("vod","get_ordered_list",parameters);
        JSONObject envelope=obj instanceof JSONObject?(JSONObject)obj:null;
        JSONArray rows=obj instanceof JSONArray?(JSONArray)obj:envelope==null?null:envelope.optJSONArray("data");
        if(rows==null)throw new IOException("Provider did not return a supported movie list.");
        List<Movie> result=new ArrayList<>();
        List<String> rawKeys=new ArrayList<>();
        for(int i=0;i<rows.length();i++){JSONObject o=rows.optJSONObject(i);if(o==null)continue;
            String id=o.optString("id","");rawKeys.add(id.isEmpty()?o.optString("name",o.optString("title",""))+"|"+o.optString("cmd",""):id);
            Movie m=new Movie(o);String label=vodScope.getOrDefault(category,"");
            if(AuditRouting.movieEligible(o,m,label))result.add(m);}
        int total=envelope==null?-1:envelope.optInt("total_items",-1);
        int pageSize=positiveMetadata(envelope,"max_page_items","page_size","items_per_page","limit");
        int lastPage=positiveMetadata(envelope,"last_page","max_page");
        // Some portals return bare arrays or unreliable total/page-size metadata.
        // Probe successive pages until empty or repeated; do not infer an end from a short page.
        boolean more=rows.length()>0;
        Collections.sort(rawKeys);
        String pageKey=rawKeys.toString();
        boolean dates=!result.isEmpty();for(Movie m:result)if(m.added<=0){dates=false;break;}
        if(newestFirst&&dates)result.sort((a,b)->Long.compare(b.added,a.added));
        return new MoviePage(result,more,dates,total,rows.length(),pageSize,lastPage,pageKey);
    }
    static final class ShowItem {
        final String id,name,command,number,episodeId,sourceFolder;final Movie metadata;final long added;final boolean series,standalone;final List<String> episodeNumbers;
        ShowItem(JSONObject o){
            metadata=new Movie(o);
            id=Movie.field(o,"id","movie_id","season_id","episode_id");
            sourceFolder=Movie.field(o,"category_id","categoryId");
            episodeId=Movie.field(o,"episode_id");
            number=Movie.field(o,"episode_number","series_number","number","season_number");
            String title=Movie.field(o,"name","title");name=title.isEmpty()?(number.isEmpty()?"Untitled":number):title;
            command=validEpisodeCommand(Movie.field(o,"cmd","command"));added=Movie.addedTime(o);
            series=o.optInt("is_series",0)==1||"true".equalsIgnoreCase(o.optString("is_series",""));
            standalone=o.optInt("is_series",-1)==0||"false".equalsIgnoreCase(o.optString("is_series",""));
            episodeNumbers=new ArrayList<>();JSONArray a=o.optJSONArray("series");
            if(a!=null)for(int i=0;i<a.length();i++){String n=a.optString(i,"");if(n.matches("[0-9]{1,8}"))episodeNumbers.add(n);}
        }
        ShowItem(ShowItem season,String n){metadata=season.metadata;sourceFolder=season.sourceFolder;id=season.id;episodeId="";name="Episode "+n;command=season.command;number=n;added=0;series=false;standalone=false;episodeNumbers=Collections.emptyList();}
    }
    static final class ShowPage {
        final List<ShowItem> rows;final int total,rawCount,lastPage;final String key;
        ShowPage(List<ShowItem> rows,int total,int rawCount,int lastPage,String key){this.rows=rows;this.total=total;this.rawCount=rawCount;this.lastPage=lastPage;this.key=key;}
    }
    ShowPage shows(String category,String movieId,String seasonId,String search,int page) throws Exception {
        requireSession();
        String extra="&movie_id="+enc(movieId)+"&season_id="+enc(seasonId)+"&episode_id=0&fav=0&hd=0&not_ended=0&max_page_items=200&p="+page+"&category="+enc(category)+"&sortby=added"+(search.isEmpty()?"":"&search="+enc(search));
        Object obj=catalogueCall("vod","get_ordered_list",extra);
        JSONObject env=obj instanceof JSONObject?(JSONObject)obj:null;
        JSONArray rows=obj instanceof JSONArray?(JSONArray)obj:env==null?null:env.optJSONArray("data");
        if(rows==null)throw new IOException("Provider did not return a supported show list.");
        List<ShowItem> items=new ArrayList<>();List<String> keys=new ArrayList<>();
        for(int i=0;i<rows.length();i++){JSONObject o=rows.optJSONObject(i);if(o==null)continue;ShowItem item=new ShowItem(o);items.add(item);keys.add(item.id+"|"+item.name+"|"+item.number);}
        Collections.sort(keys);
        return new ShowPage(items,env==null?-1:env.optInt("total_items",-1),rows.length(),positiveMetadata(env,"last_page","max_page"),keys.toString());
    }
    /** Explicit refresh: do not substitute a stale page when checking catalogue completeness. */
    ShowPage syncShowPage(String category,String parent,String season,int page)throws Exception{
        boolean before=refreshCatalogue;refreshCatalogue=true;
        try{return shows(category,parent,season,"",page);}finally{refreshCatalogue=before;}
    }
    /** Attach only structural evidence, never the command, URL or provider account. */
    static final class EpisodeLookupFailure extends IOException {
        String reason;
        final int candidates, matches, commands;
        final boolean parentId, seasonId, nameMatches;
        int fileRecords,seriesReferences,episodeReferences,conflicts,blocked;
        EpisodeLookupFailure(String show, String season, ShowItem requested,
                             List<ShowItem> rows, int count) {
            super("No matching playable episode was verified.");
            candidates=rows.size(); matches=count;
            int available=0; boolean parent=false, sameSeason=false, sameName=false;
            for(ShowItem row:rows) {
                if(!row.command.isEmpty())available++;
                parent|=!show.isEmpty()&&!"0".equals(show)&&show.equals(row.id);
                sameSeason|=!season.isEmpty()&&!"0".equals(season)&&season.equals(row.id);
                sameName|=!"Untitled".equals(requested.name)&&requested.name.equalsIgnoreCase(row.name);
            }
            commands=available; parentId=parent; seasonId=sameSeason; nameMatches=sameName;
            reason=candidates==0?"NO_EPISODE_ROWS":count==0?"EPISODE_ID_MISMATCH":"MATCH_WITHOUT_COMMAND";
        }
    }
    String resolveShow(String category,String movieId,String seasonId,ShowItem item,String episodeNumber,boolean leaf)throws Exception{
        lastHttpStatus=0;lastLookupMode="";lastLookupStage="resolve";
        requireSession();
        IntelligenceLab.event("playback","episode_request","category="+IntelligenceLab.numberId(category)+";show="+IntelligenceLab.numberId(movieId)+";season="+IntelligenceLab.numberId(seasonId)+";episode="+IntelligenceLab.numberId(item.id)+";number="+IntelligenceLab.numberId(episodeNumber)+";has_command="+!item.command.isEmpty());
        if(!episodeNumber.isEmpty()&&!episodeNumber.matches("[0-9]{1,8}"))throw new IOException("Unsupported episode number.");
        if(!item.command.isEmpty()){
            lastLookupMode=episodeNumber.isEmpty()?"DIRECT":"NUMBERED";
            lastLookupStage="create_link";
            return resolveLink("vod",item.command,episodeNumber);
        }
        if(!leaf)throw new IOException("Provider did not supply a playable episode.");
        String id=EpisodeFiles.episodeKey(item);
        if(id.isEmpty()||"0".equals(id))throw new IOException("Episode has no provider ID or playback command.");
        String extra="&movie_id="+enc(movieId)+"&season_id="+enc(seasonId)+"&episode_id="+enc(id)+"&fav=0&hd=0&not_ended=0&p=1&category="+enc(category);
        Object obj=call("vod","get_ordered_list",extra);
        EpisodeFiles.Choice file;
        try{file=EpisodeFiles.select(movieId,seasonId,item,obj);}
        catch(EpisodeLookupFailure e){
            IntelligenceLab.event("playback","missing_episode_command","candidate_count="+e.candidates+";exact_matches="+e.matches);
            throw e;
        }
        lastLookupMode=file.mode;lastLookupStage="create_link";
        IntelligenceLab.event("playback","exact_episode_command","mode="+file.mode);
        return resolveLink("vod",file.command,episodeNumber);
    }
    private static String validEpisodeCommand(String value){
        if(value==null)return "";String v=value.trim();return v.isEmpty()||"false".equalsIgnoreCase(v)||"null".equalsIgnoreCase(v)||"0".equals(v)?"":v;
    }
    String resolveMovie(Movie movie) throws Exception {
        requireSession();
        if(movie.command.isEmpty()||"null".equals(movie.command))throw new IOException("Provider did not supply a playable movie command.");
        return resolveLink("vod",movie.command);
    }
    String resolve(Channel channel) throws Exception {
        requireSession();IntelligenceLab.event("playback","session_reuse","kind=live");return resolveLink("itv",channel.command);
    }
    private String resolveLink(String type,String command) throws Exception {return resolveLink(type,command,"");}
    private String resolveLink(String type,String command,String episodeNumber) throws Exception {
        Object obj=call(type,"create_link","&cmd="+enc(command)+(episodeNumber.isEmpty()?"":"&series="+enc(episodeNumber)));
        if(!(obj instanceof JSONObject)) throw new IOException("No authorized playback link returned.");
        String value=((JSONObject)obj).optString("cmd", "").trim();
        if(value.startsWith("ffmpeg ")) value=value.substring(7).trim();
        if(value.startsWith("ffrt ")) value=value.substring(5).trim();
        if(value.isEmpty())throw new IOException("Provider returned an empty playback link.");
        URI stream;
        try { stream=new URI(value); }
        catch(URISyntaxException e){throw new IOException("Provider returned a playback command that is not a valid URL. Ask for a supported streaming URL.");}
        String scheme=stream.getScheme()==null?"missing":stream.getScheme().toUpperCase(Locale.ROOT);
        String host=stream.getHost()==null?"missing":stream.getHost();
        if(stream.getUserInfo()!=null)throw new IOException("Provider playback link contains embedded credentials; ask for a supported URL without user info.");
        if(("http".equalsIgnoreCase(stream.getScheme())||"https".equalsIgnoreCase(stream.getScheme()))&&stream.getHost()!=null)return validateStream(value);
        throw new IOException("Unsupported playback URL. Scheme: "+scheme+". Host: "+host+". Ask provider for a compatible stream.");
    }
    static String validateStream(String value) throws Exception {
        URI u=new URI(value.trim());
        if((!"https".equalsIgnoreCase(u.getScheme())&&!"http".equalsIgnoreCase(u.getScheme()))||u.getHost()==null||u.getUserInfo()!=null) throw new IOException("Enter a valid HTTP or HTTPS stream URL without embedded user info.");
        return u.toString();
    }
}

