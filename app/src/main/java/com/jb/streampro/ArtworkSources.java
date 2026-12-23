package com.jb.streampro;

import java.net.URI;
import java.util.*;
import org.json.*;

/** Keep alternate provider-provided artwork fields without changing content identity. */
final class ArtworkSources {
    private static final String[] FIELDS={"poster","poster_url","screenshot_uri","cover","cover_url","image","image_url","thumbnail","thumbnail_url","logo","artwork","images","screenshots","movie_image","cover_big","stream_icon","poster_hd","backdrop_path"};
    private static final String[] CHANNEL_FIELDS={"logo","logo_url","icon","icon_url","channel_logo","channel_logo_url","logos","channel_logos"};
    private static final int MAX=8;
    static List<String> channelCandidates(JSONObject row){
        LinkedHashSet<String> out=new LinkedHashSet<>();
        for(String field:CHANNEL_FIELDS)add(row.opt(field),out,0);
        return Collections.unmodifiableList(new ArrayList<>(out));
    }
    static List<String> candidates(JSONObject row){
        LinkedHashSet<String> out=new LinkedHashSet<>();
        for(String field:FIELDS)add(row.opt(field),out,0);
        return Collections.unmodifiableList(new ArrayList<>(out));
    }
    private static void add(Object value,LinkedHashSet<String> out,int depth){
        if(value==null||value==JSONObject.NULL||depth>2||out.size()>=MAX)return;
        if(value instanceof String){
            String s=((String)value).trim();
            if(s.isEmpty()||s.length()>8192||"null".equalsIgnoreCase(s)||"false".equalsIgnoreCase(s)||"0".equals(s))return;
            if(s.startsWith("[")||s.startsWith("{")){try{add(s.startsWith("[")?new JSONArray(s):new JSONObject(s),out,depth+1);}catch(JSONException ignored){}return;}
            out.add(s);
        }else if(value instanceof JSONArray){
            JSONArray a=(JSONArray)value;for(int i=0;i<a.length()&&out.size()<MAX;i++)add(a.opt(i),out,depth+1);
        }else if(value instanceof JSONObject){
            JSONObject o=(JSONObject)value;for(String k:new String[]{"poster","poster_url","logo","logo_url","icon","icon_url","large","original","url","src","path","file","image","screenshot_uri","cover","medium","small"})add(o.opt(k),out,depth+1);
        }
    }
    // A CDN path must come from explicit TMDB metadata. Never guess by title.
    static ExternalArtworkRef film(JSONObject row){
        String path=row.optString("tmdb_poster_path","").trim();
        if(path.isEmpty() && row.optString("tmdb_id","").matches("[1-9][0-9]*"))
            path=row.optString("poster_path","").trim();
        if(!path.matches("/[A-Za-z0-9_-]{3,100}[.](jpg|png|webp)"))return null;
        return new ExternalArtworkRef("film:"+path,"https://image.tmdb.org/t/p/w500"+path,"TMDB");
    }
    static URI uri(String raw){
        if(raw==null||raw.trim().isEmpty())return null;
        try{return new URI(raw.trim().replace(" ","%20"));}catch(Exception ignored){return null;}
    }
    static boolean valid(URI u,boolean allowHttp){
        return u!=null&&u.getHost()!=null&&u.getUserInfo()==null&&
            ("https".equalsIgnoreCase(u.getScheme())||(allowHttp&&"http".equalsIgnoreCase(u.getScheme())));
    }
    static URI resolve(String base,String raw){
        URI reference=uri(raw),origin=uri(base);
        if(reference==null||origin==null)return null;
        try{URI u=origin.resolve(reference);return valid(u,true)?u:null;}catch(Exception ignored){return null;}
    }
    static int port(URI u){return u.getPort()>=0?u.getPort():"https".equalsIgnoreCase(u.getScheme())?443:80;}
    static boolean sameOrigin(URI a,URI b){
        return valid(a,true)&&valid(b,true)&&a.getScheme().equalsIgnoreCase(b.getScheme())&&a.getHost().equalsIgnoreCase(b.getHost())&&port(a)==port(b);
    }
    static boolean redirectAllowed(URI from,URI to,boolean allowHttp){
        // Never downgrade HTTPS, send credentials off origin, or follow a non-web URI.
        return valid(from,allowHttp)&&valid(to,allowHttp)&&
            (!"https".equalsIgnoreCase(from.getScheme())||"https".equalsIgnoreCase(to.getScheme()));
    }
}
