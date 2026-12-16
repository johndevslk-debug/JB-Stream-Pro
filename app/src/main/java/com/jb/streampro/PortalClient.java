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
    private String token;
    private final Map<String,Channel> playbackChannels=new HashMap<>();
    String cacheIdentity(){return endpoint+"\n"+mac;}
    // Only subscriber catalogue metadata/commands are cached; never session tokens or create_link responses.
    private java.io.File pageCacheDir;private long refreshPagesAfter;private android.content.SharedPreferences cataloguePrefs;private String refreshKey;
    void enableCatalogueCache(android.content.Context context){try{java.io.File root=new java.io.File(context.getNoBackupFilesDir(),"vod-pages-v1");String scope=cacheHash(cacheIdentity());pageCacheDir=new java.io.File(root,scope);if(!pageCacheDir.isDirectory()&&!pageCacheDir.mkdirs())pageCacheDir=null;cataloguePrefs=context.getSharedPreferences("catalogue-refresh-v1",android.content.Context.MODE_PRIVATE);refreshKey=scope;refreshPagesAfter=cataloguePrefs.getLong(refreshKey,0L);}catch(Exception ignored){}}
    void refreshCataloguePages(){refreshPagesAfter=System.currentTimeMillis();if(cataloguePrefs!=null&&refreshKey!=null)cataloguePrefs.edit().putLong(refreshKey,refreshPagesAfter).apply();invalidateVodCategories();}
    boolean catalogueRefreshRequested(long savedAt){return savedAt<refreshPagesAfter;}
    private static String cacheHash(String value)throws Exception{byte[] digest=java.security.MessageDigest.getInstance("SHA-256").digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));StringBuilder out=new StringBuilder();for(byte x:digest)out.append(String.format(Locale.ROOT,"%02x",x&255));return out.toString();}
    private javax.crypto.SecretKey catalogueKey()throws Exception{
        java.security.KeyStore ks=java.security.KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        String alias="jb_catalogue_v1";java.security.Key key=ks.getKey(alias,null);if(key instanceof javax.crypto.SecretKey)return (javax.crypto.SecretKey)key;
        javax.crypto.KeyGenerator generator=javax.crypto.KeyGenerator.getInstance("AES","AndroidKeyStore");
        generator.init(new android.security.keystore.KeyGenParameterSpec.Builder(alias,android.security.keystore.KeyProperties.PURPOSE_ENCRYPT|android.security.keystore.KeyProperties.PURPOSE_DECRYPT).setBlockModes(android.security.keystore.KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(android.security.keystore.KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return generator.generateKey();
    }
    private java.io.File pageFile(String key)throws Exception{return pageCacheDir==null?null:new java.io.File(pageCacheDir,cacheHash(key)+".bin");}
    private JSONObject readPage(String key,boolean allowOld){
        try{java.io.File path=pageFile(key);if(path==null||(!allowOld&&path.lastModified()<refreshPagesAfter))return null;
            android.util.AtomicFile file=new android.util.AtomicFile(path);try(java.io.FileInputStream in=file.openRead();java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){if(out.size()+n>4*1024*1024)return null;out.write(buf,0,n);}byte[] data=out.toByteArray();if(data.length<29||data[0]!=1)return null;javax.crypto.Cipher cipher=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");cipher.init(javax.crypto.Cipher.DECRYPT_MODE,catalogueKey(),new javax.crypto.spec.GCMParameterSpec(128,data,1,12));byte[] plain=cipher.doFinal(data,13,data.length-13);JSONObject result=new JSONObject(new String(plain,java.nio.charset.StandardCharsets.UTF_8));return result.optInt("schema")==1?result:null;}
        }catch(Exception ignored){return null;}
    }
    private void writePage(String key,JSONObject data){
        try{java.io.File path=pageFile(key);if(path==null)return;data.put("schema",1);byte[] plain=data.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);if(plain.length>3*1024*1024)return;
            javax.crypto.Cipher cipher=javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");cipher.init(javax.crypto.Cipher.ENCRYPT_MODE,catalogueKey());byte[] iv=cipher.getIV();if(iv.length!=12)return;byte[] encrypted=cipher.doFinal(plain);
            android.util.AtomicFile file=new android.util.AtomicFile(path);java.io.FileOutputStream out=null;try{out=file.startWrite();out.write(1);out.write(iv);out.write(encrypted);file.finishWrite(out);}catch(Exception e){if(out!=null)file.failWrite(out);return;}
            java.io.File[] all=pageCacheDir.listFiles((dir,name)->name.endsWith(".bin"));if(all==null)return;long bytes=0;for(java.io.File item:all)bytes+=item.length();if(bytes>48L*1024*1024||all.length>1200){java.util.Arrays.sort(all,java.util.Comparator.comparingLong(java.io.File::lastModified));int count=all.length;for(java.io.File item:all){if(bytes<=48L*1024*1024&&count<=1200)break;if(item.equals(path))continue;long size=item.length();if(item.delete()){bytes-=size;count--;}}}
        }catch(Exception ignored){}
    }
    void saveChannelReferences(List<Channel> channels,Map<Channel,Integer> index){
        try{JSONObject data=new JSONObject();JSONArray array=new JSONArray();for(Channel c:channels){if(c.command.isEmpty())continue;JSONObject row=new JSONObject();row.put("id",c.id);row.put("name",c.name);row.put("cmd",c.command);row.put("genre",c.genre);row.put("language",c.language);row.put("artwork",c.artwork);array.put(row);}if(array.length()>0){data.put("data",array);writePage("live-references",data);}}catch(Exception ignored){}
    }
    Map<String,Channel> readChannelReferences(){Map<String,Channel> out=new HashMap<>();JSONObject data=readPage("live-references",true);if(data==null)return out;JSONArray array=data.optJSONArray("data");if(array==null)return out;for(int i=0;i<array.length();i++){JSONObject o=array.optJSONObject(i);if(o==null)continue;Channel c=new Channel(o.optString("name"),o.optString("cmd"),o.optString("id"),o.optString("genre"),o.optString("language"),o.optString("artwork"));out.put(c.id.isEmpty()?"name:"+c.name:"id:"+c.id,c);}return out;}
    void clearCataloguePages(){if(pageCacheDir==null)return;java.io.File[] files=pageCacheDir.listFiles();if(files!=null)for(java.io.File f:files)if(f.isFile())f.delete();}
    private JSONObject movieMetadata(Movie m)throws Exception{JSONObject o=new JSONObject();o.put("id",m.id);o.put("name",m.name);o.put("cmd",m.command);o.put("year",m.year);o.put("description",m.description.length()>2500?m.description.substring(0,2500):m.description);o.put("poster",m.poster);o.put("rating",m.rating);o.put("duration",m.duration);o.put("genre",m.genre);o.put("language",m.language);o.put("added",m.added);return o;}
    private JSONObject showMetadata(ShowItem item)throws Exception{JSONObject o=movieMetadata(item.metadata);o.put("id",item.id);o.put("name",item.name);o.put("cmd",item.command);o.put("episode_id",item.episodeId);o.put("number",item.number);o.put("is_series",item.series?1:0);o.put("series",new JSONArray(item.episodeNumbers));o.put("added",item.added);return o;}
    private JSONObject catalogueEnvelope(Object obj,boolean shows)throws Exception{
        JSONObject env=obj instanceof JSONObject?(JSONObject)obj:null;JSONArray rows=obj instanceof JSONArray?(JSONArray)obj:env==null?null:env.optJSONArray("data");if(rows==null)return null;
        JSONObject data=new JSONObject();if(env!=null)for(String field:new String[]{"total_items","max_page_items","page_size","items_per_page","limit","last_page","max_page"})if(env.has(field))data.put(field,env.opt(field));
        JSONArray list=new JSONArray();for(int i=0;i<rows.length();i++){JSONObject row=rows.optJSONObject(i);if(row==null){list.put(JSONObject.NULL);continue;}JSONObject item=shows?showMetadata(new ShowItem(row)):movieMetadata(new Movie(row));if(!shows)item.put("is_series",row.optInt("is_series",0)==1||"true".equalsIgnoreCase(row.optString("is_series",""))?1:0);list.put(item);}data.put("data",list);return data;
    }
    private Object cachedVodPage(String extra,boolean shows)throws Exception{
        String key=(shows?"show:":"movie:")+extra;JSONObject saved=readPage(key,false);if(saved!=null)return saved;
        try{requireSession();Object obj=call("vod","get_ordered_list",extra);try{JSONObject data=catalogueEnvelope(obj,shows);if(data!=null)writePage(key,data);}catch(Exception ignored){}return obj;}catch(Exception e){JSONObject old=readPage(key,true);if(old!=null)return old;throw e;}
    }
    static final class OrganizedShows{final List<ShowItem> rows;final boolean complete;OrganizedShows(List<ShowItem> rows,boolean complete){this.rows=rows;this.complete=complete;}}
    OrganizedShows readOrganizedShows(String category){JSONObject saved=readPage("organized:"+category,false);if(saved==null)return null;JSONArray array=saved.optJSONArray("data");if(array==null)return null;List<ShowItem> rows=new ArrayList<>();for(int i=0;i<array.length();i++){JSONObject item=array.optJSONObject(i);if(item!=null)rows.add(new ShowItem(item));}return new OrganizedShows(rows,saved.optBoolean("complete"));}
    void saveOrganizedShows(String category,List<ShowItem> items,boolean complete){if(items.isEmpty()||!complete)return;try{JSONObject data=new JSONObject();JSONArray array=new JSONArray();for(ShowItem item:items)array.put(showMetadata(item));data.put("data",array);data.put("complete",true);writePage("organized:"+category,data);}catch(Exception ignored){}}

    String reportedMagModel="unknown";
    private Map<String,String> vodCategoriesCache; private long vodCategoriesAt;
    void invalidateVodCategories(){vodCategoriesCache=null;vodCategoriesAt=0;}
    final Map<String,String> genres=new LinkedHashMap<>();
    static final class Channel {
        final String name, command, id, genre, language, artwork;
        Channel(String name, String command, String id, String genre) {this(name,command,id,genre,"");}
        Channel(String name, String command, String id, String genre,String language) {
            this(name,command,id,genre,language,"");
        }
        Channel(String name,String command,String id,String genre,String language,String artwork){
            this.name=name; this.command=command; this.id=id; this.genre=genre; this.language=language; this.artwork=artwork;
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
    private static boolean allowedPortal(URI u) { return "https".equalsIgnoreCase(u.getScheme()) || ("http".equalsIgnoreCase(u.getScheme()) && "new.gprod.co".equalsIgnoreCase(u.getHost())); }
    private static String enc(String s) throws Exception { return URLEncoder.encode(s,"UTF-8"); }
    private Object call(String type,String action,String extra) throws Exception {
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
            int status=c.getResponseCode();IntelligenceLab.http(type,action,status,android.os.SystemClock.elapsedRealtime()-traceStart);
            if(status==401||status==403){token=null;throw new IOException("Portal denied access (HTTP "+status+"). Ask your provider to authorize this player.");}
            if(status==429)throw new IOException("Portal rate limit (HTTP 429). Stop and retry later according to provider guidance.");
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
    private void authenticate(ConnectProgress progress) throws Exception {
        progress.stage("Connecting: requesting session…");token=null;playbackChannels.clear();
        Object response=call("stb","handshake","&token=");
        if(!(response instanceof JSONObject)) throw new IOException("Unsupported handshake response.");
        token=((JSONObject)response).optString("token", "");
        if(token.isEmpty()) throw new IOException("No authorized session received.");
        progress.stage("Connecting: checking provider profile…");
        Object profile=call("stb","get_profile", "");
        if(!(profile instanceof JSONObject)) throw new IOException("Provider profile not available.");
        JSONObject p=(JSONObject)profile;for(String key:new String[]{"stb_type","stb_model","model","device_model"}){String v=p.optString(key,"").trim().toUpperCase(Locale.ROOT);if(v.matches("MAG[0-9]{3,4}[A-Z0-9._-]{0,12}")){reportedMagModel=v;break;}}
    }
    List<Channel> connect(ConnectProgress progress) throws Exception {
        authenticate(progress);
        progress.stage("Connecting: loading TV categories…");genres.clear();
        try {
            Object genrePayload=call("itv","get_genres","");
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
        progress.stage("Connecting: downloading live channels…");return catalogueChannels();
    }
    Map<String,String> refreshGenreSnapshot() throws Exception {
        requireSession();Object obj=call("itv","get_genres","");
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
    List<Channel> catalogueChannels() throws Exception {
        requireSession();
        Object payload=call("itv","get_all_channels", "");
        JSONArray rows=payload instanceof JSONArray?(JSONArray)payload:payload instanceof JSONObject?((JSONObject)payload).optJSONArray("data"):null;
        if(rows==null) throw new IOException("Unsupported channel list format.");
        ArrayList<Channel> result=new ArrayList<>();
        for(int i=0;i<rows.length();i++) { JSONObject o=rows.optJSONObject(i); if(o==null)continue; String cmd=validEpisodeCommand(Movie.field(o,"cmd","command")); if(!cmd.isEmpty()) result.add(new Channel(o.optString("name","Channel "+(i+1)),cmd,o.optString("id",""),o.optString("tv_genre_id",o.optString("genre_id","")),language(o),Movie.field(o,"logo","logo_url","tv_logo","icon","poster","poster_url","screenshot_uri","image"))); }
        return result;
    }
    String epg(Channel channel) throws Exception {
        requireSession();if(channel.id.isEmpty())return "No programme guide available.";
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
    private static String language(JSONObject o){
        for(String key:new String[]{"language","languages","audio_language","audio_languages","lang","language_name"}){
            String v=o.optString(key,"").trim();if(!v.isEmpty()&&!"null".equalsIgnoreCase(v))return v;
        }return "";
    }
    static final class Movie {
        final String id,name,command,year,description,poster,rating,duration,genre,language;
        final long added;
        Movie(JSONObject o){id=o.optString("id","");name=o.optString("name",o.optString("title","Untitled"));command=validEpisodeCommand(field(o,"cmd","command"));year=o.optString("year","");description=field(o,"description","plot");poster=field(o,"screenshot_uri","poster","poster_url","cover","cover_url","image","logo");rating=field(o,"rating_imdb","imdb_rating","imdb","rating");duration=field(o,"time","duration","runtime");genre=field(o,"genres_str","genre","genres","genre_name");language=PortalClient.language(o);added=addedTime(o);}
        private static String field(JSONObject o,String... keys){for(String k:keys){String v=o.optString(k,"").trim();if(!v.isEmpty()&&!"null".equalsIgnoreCase(v))return v;}return "";}
        private static long addedTime(JSONObject o){
            for(String key:new String[]{"added","added_at","date_added","created_at"}){
                String value=o.optString(key,"").trim();if(value.isEmpty())continue;
                try{long epoch=Long.parseLong(value);if(epoch>=1000000000000L&&epoch<10000000000000L)return epoch;if(epoch>=1000000000L&&epoch<10000000000L)return epoch*1000L;}catch(NumberFormatException ignored){}
                for(String pattern:new String[]{"yyyy-MM-dd HH:mm:ss","yyyy-MM-dd'T'HH:mm:ssXXX","yyyy-MM-dd"}){
                    try{java.text.SimpleDateFormat f=new java.text.SimpleDateFormat(pattern,Locale.ROOT);f.setLenient(false);f.setTimeZone(TimeZone.getTimeZone("UTC"));java.text.ParsePosition pos=new java.text.ParsePosition(0);Date d=f.parse(value,pos);if(d!=null&&pos.getIndex()==value.length()&&d.getTime()>0)return d.getTime();}catch(IllegalArgumentException ignored){}
                }
            }return 0;
        }
    }
    static final class MoviePage {
        final List<Movie> rows; final boolean more,hasAddedDates;
        final int total,rawCount,pageSize,lastPage;final String pageKey;
        MoviePage(List<Movie> rows,boolean more,boolean hasAddedDates,int total,int rawCount,int pageSize,int lastPage,String pageKey){this.rows=rows;this.more=more;this.hasAddedDates=hasAddedDates;this.total=total;this.rawCount=rawCount;this.pageSize=pageSize;this.lastPage=lastPage;this.pageKey=pageKey;}
    }
    private void requireSession() throws Exception {
        if(token==null||token.isEmpty())authenticate(message->{});
    }
    Map<String,String> movieCategories() throws Exception {
        requireSession();if(vodCategoriesCache!=null&&android.os.SystemClock.elapsedRealtime()-vodCategoriesAt<300000)return new LinkedHashMap<>(vodCategoriesCache);Object obj=call("vod","get_categories","");
        JSONArray rows=obj instanceof JSONArray?(JSONArray)obj:obj instanceof JSONObject?((JSONObject)obj).optJSONArray("data"):null;
        if(rows==null)throw new IOException("Provider did not return supported movie categories.");
        Map<String,String> result=new LinkedHashMap<>();result.put("*","All movies");
        for(int i=0;i<rows.length();i++){JSONObject o=rows.optJSONObject(i);if(o==null)continue;
            String id=o.optString("id",""),name=o.optString("title",o.optString("name",""));
            if(!id.isEmpty()&&!name.isEmpty()&&!"*".equals(id))result.put(id,name);}
        vodCategoriesCache=new LinkedHashMap<>(result);vodCategoriesAt=android.os.SystemClock.elapsedRealtime();return result;
    }
    String channelArtworkUrl(Channel channel){return resolveArtwork(channel.artwork);}
    String posterUrl(Movie movie){return resolveArtwork(movie.poster);}
    private String resolveArtwork(String artwork){
        if(artwork.isEmpty())return "";
        try{URI u=new URI(endpoint).resolve(artwork);if(u.getHost()==null||u.getUserInfo()!=null||(!"https".equalsIgnoreCase(u.getScheme())&&!"http".equalsIgnoreCase(u.getScheme())))return "";return u.toString();}catch(Exception e){return "";}
    }
    private static int positiveMetadata(JSONObject o,String... names){if(o!=null)for(String name:names){int n=o.optInt(name,-1);if(n>0)return n;}return -1;}
    MoviePage movies(String category,String search,int page,boolean newestFirst) throws Exception {
        String parameters="&movie_id=0&season_id=0&episode_id=0&fav=0&hd=0&not_ended=0&max_page_items=200&p="+page+"&category="+enc(category)+(search.isEmpty()?"":"&search="+enc(search))+(newestFirst?"&sortby=added":"");
        Object obj=cachedVodPage(parameters,false);
        JSONObject envelope=obj instanceof JSONObject?(JSONObject)obj:null;
        JSONArray rows=obj instanceof JSONArray?(JSONArray)obj:envelope==null?null:envelope.optJSONArray("data");
        if(rows==null)throw new IOException("Provider did not return a supported movie list.");
        List<Movie> result=new ArrayList<>();
        List<String> rawKeys=new ArrayList<>();
        for(int i=0;i<rows.length();i++){JSONObject o=rows.optJSONObject(i);if(o==null)continue;
            String id=o.optString("id","");rawKeys.add(id.isEmpty()?o.optString("name",o.optString("title",""))+"|"+o.optString("cmd",""):id);
            if(o.optInt("is_series",0)==1||"true".equalsIgnoreCase(o.optString("is_series","")))continue;
            result.add(new Movie(o));}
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
        final String id,name,command,number,episodeId;final Movie metadata;final long added;final boolean series;final List<String> episodeNumbers;
        ShowItem(JSONObject o){
            metadata=new Movie(o);
            id=Movie.field(o,"id","movie_id","season_id","episode_id");
            episodeId=Movie.field(o,"episode_id");
            number=Movie.field(o,"episode_number","season_number","number");
            String title=Movie.field(o,"name","title");name=title.isEmpty()?(number.isEmpty()?"Untitled":number):title;
            command=validEpisodeCommand(Movie.field(o,"cmd","command"));added=Movie.addedTime(o);
            series=o.optInt("is_series",0)==1||"true".equalsIgnoreCase(o.optString("is_series",""));
            episodeNumbers=new ArrayList<>();JSONArray a=o.optJSONArray("series");
            if(a!=null)for(int i=0;i<a.length();i++){String n=a.optString(i,"");if(n.matches("[0-9]{1,8}"))episodeNumbers.add(n);}
        }
        ShowItem(ShowItem season,String n){metadata=season.metadata;id=season.id;episodeId="";name="Episode "+n;command=season.command;number=n;added=0;series=false;episodeNumbers=Collections.emptyList();}
    }
    static final class ShowPage {
        final List<ShowItem> rows;final int total,rawCount,lastPage;final String key;
        ShowPage(List<ShowItem> rows,int total,int rawCount,int lastPage,String key){this.rows=rows;this.total=total;this.rawCount=rawCount;this.lastPage=lastPage;this.key=key;}
    }
    ShowPage shows(String category,String movieId,String seasonId,String search,int page) throws Exception {return shows(category,movieId,seasonId,search,page,true);}
    ShowPage shows(String category,String movieId,String seasonId,String search,int page,boolean newestFirst) throws Exception {
        String extra="&movie_id="+enc(movieId)+"&season_id="+enc(seasonId)+"&episode_id=0&fav=0&hd=0&not_ended=0&max_page_items=200&p="+page+"&category="+enc(category)+(newestFirst?"&sortby=added":"")+(search.isEmpty()?"":"&search="+enc(search));
        Object obj=cachedVodPage(extra,true);
        JSONObject env=obj instanceof JSONObject?(JSONObject)obj:null;
        JSONArray rows=obj instanceof JSONArray?(JSONArray)obj:env==null?null:env.optJSONArray("data");
        if(rows==null)throw new IOException("Provider did not return a supported show list.");
        List<ShowItem> items=new ArrayList<>();List<String> keys=new ArrayList<>();
        for(int i=0;i<rows.length();i++){JSONObject o=rows.optJSONObject(i);if(o==null)continue;ShowItem item=new ShowItem(o);items.add(item);keys.add(item.id+"|"+item.name+"|"+item.number);}
        Collections.sort(keys);
        return new ShowPage(items,env==null?-1:env.optInt("total_items",-1),rows.length(),positiveMetadata(env,"last_page","max_page"),keys.toString());
    }
    String resolveShow(String category,String movieId,String seasonId,ShowItem item,String episodeNumber,boolean leaf)throws Exception{
        requireSession();
        IntelligenceLab.event("playback","episode_request","category="+IntelligenceLab.numberId(category)+";show="+IntelligenceLab.numberId(movieId)+";season="+IntelligenceLab.numberId(seasonId)+";episode="+IntelligenceLab.numberId(item.id)+";number="+IntelligenceLab.numberId(episodeNumber)+";has_command="+!item.command.isEmpty());
        if(!episodeNumber.isEmpty()&&!episodeNumber.matches("[0-9]{1,8}"))throw new IOException("Unsupported episode number.");
        if(!episodeNumber.isEmpty()&&!item.command.isEmpty())return resolveLink("vod",item.command,episodeNumber);
        if(!leaf){if(!item.command.isEmpty())return resolveLink("vod",item.command);throw new IOException("Provider did not supply a playable episode.");}
        String id=!item.episodeId.isEmpty()&&!"0".equals(item.episodeId)?item.episodeId:item.id;
        if(id.isEmpty()||"0".equals(id)){if(!item.command.isEmpty())return resolveLink("vod",item.command,episodeNumber);throw new IOException("Episode has no provider ID or playback command.");}
        String extra="&movie_id="+enc(movieId)+"&season_id="+enc(seasonId)+"&episode_id="+enc(id)+"&fav=0&hd=0&not_ended=0&p=1&category="+enc(category);
        Object obj=call("vod","get_ordered_list",extra);
        List<ShowItem> candidates=new ArrayList<>();collectEpisodeCandidates(obj,candidates,0);
        // Exact episode query may legitimately return a different playback-file ID.
        // Prefer an explicit episode match; otherwise use only a single unambiguous command
        // from the exact response, never a different episode or an arbitrary first file.
        Set<String> matched=new LinkedHashSet<>(), scoped=new LinkedHashSet<>();
        for(ShowItem candidate:candidates){
            if(candidate.command.isEmpty())continue;
            if(!candidate.episodeId.isEmpty()&&!"0".equals(candidate.episodeId)&&!id.equals(candidate.episodeId))continue;
            scoped.add(candidate.command);
            if(id.equals(candidate.id)||id.equals(candidate.episodeId))matched.add(candidate.command);
        }
        Set<String> choice=matched.isEmpty()?scoped:matched;
        if(choice.size()==1){
            IntelligenceLab.event("playback","exact_episode_file","explicit_match="+!matched.isEmpty()+";candidate_count="+candidates.size());
            return resolveLink("vod",choice.iterator().next());
        }
        if(choice.isEmpty()&&!item.command.isEmpty()&&candidates.isEmpty())return resolveLink("vod",item.command);
        IntelligenceLab.event("playback","missing_episode_command","candidate_count="+candidates.size()+";playable_choices="+choice.size());
        throw new IOException("Provider episode file is missing or ambiguous; select a supported episode.");
    }
    private static String validEpisodeCommand(String value){
        if(value==null)return "";String v=value.trim();return v.isEmpty()||"false".equalsIgnoreCase(v)||"null".equalsIgnoreCase(v)||"0".equals(v)?"":v;
    }
    private static void collectEpisodeCandidates(Object obj,List<ShowItem> out,int depth){
        if(depth>5||out.size()>=500)return;
        if(obj instanceof JSONArray){JSONArray arr=(JSONArray)obj;for(int i=0;i<arr.length()&&out.size()<500;i++)collectEpisodeCandidates(arr.opt(i),out,depth+1);}
        else if(obj instanceof JSONObject){JSONObject o=(JSONObject)obj;
            if(o.has("id")||o.has("episode_id")||o.has("cmd")||o.has("command"))out.add(new ShowItem(o));
            for(String key:new String[]{"data","items","episodes","episode","result","files","file"}){Object nested=o.opt(key);if(nested instanceof JSONObject||nested instanceof JSONArray)collectEpisodeCandidates(nested,out,depth+1);}
        }
    }
    String resolveMovie(Movie movie) throws Exception {
        requireSession();
        if(movie.command.isEmpty()||"null".equals(movie.command))throw new IOException("Provider did not supply a playable movie command.");
        return resolveLink("vod",movie.command);
    }
    String resolve(Channel channel) throws Exception {
        requireSession();Channel playable=channel;
        if(channel.command.isEmpty()){String key=channel.id.isEmpty()?"name:"+channel.name:"id:"+channel.id;playable=playbackChannels.get(key);if(playable==null){List<Channel> fresh=catalogueChannels();Map<Channel,Integer> index=new IdentityHashMap<>();for(Channel item:fresh){playbackChannels.put(item.id.isEmpty()?"name:"+item.name:"id:"+item.id,item);int mask=TamilPackages.mask(item,genres.getOrDefault(item.genre,""));if(mask!=0)index.put(item,mask);}saveChannelReferences(fresh,index);playable=playbackChannels.get(key);}if(playable==null||playable.command.isEmpty())throw new IOException("Channel is no longer available. Refresh your catalogue.");}
        return resolveLink("itv",playable.command);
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
