package com.jb.streampro;

import java.util.*;
import org.json.*;

/** Predicates used by both the real player and the observational pass. */
final class AuditRouting {
        static boolean sportsLabel(String s){String l=s.toLowerCase(Locale.ROOT);return l.matches("(?s).*(sport|cricket|football|soccer|tennis|motorsport|formula 1|f1|boxing|wrestling|ufc|mma|basketball|nba|nfl|rugby|hockey|highlights).*");}
    static boolean sportKeyMatches(String key,String label){if("football".equals(key))return label.contains("football")||label.contains("soccer")||label.contains("fifa");if("combat".equals(key))return label.matches(".*(boxing|wrestling|ufc|mma|combat).*");if("motorsports".equals(key))return label.matches(".*(motorsport|formula|f1|racing).*");if("basketball".equals(key))return label.contains("basketball")||label.contains("nba");return label.contains(key);}
    static String pearlMovieKey(String label){String l=label.toLowerCase(Locale.ROOT);if(l.contains("4k"))return "4k_tamil";if(l.contains("cam"))return "cam";if(l.contains("latest"))return "latest";if(l.contains("collection"))return "collection";if(l.contains("dub"))return "dubbed";if(l.contains("netflix"))return "netflix";if(l.contains("prime"))return "prime";if(l.contains("hotstar"))return "hotstar";if(l.contains("aha"))return "aha";return "";}
    static boolean seriesCategory(String label){
        String l=label.toLowerCase(Locale.ROOT);
        if(l.contains("நிகழ்ச்சி")||l.contains("தொடர்"))return true;
        boolean explicit=l.matches(".*\\b(?:shows?|serials?)\\b.*")||l.contains("web series")||l.contains("tv series");
        if(explicit)return true;
        if(l.matches(".*\\b(?:movies?|films?|cinema)\\b.*"))return false;
        return l.matches(".*\\bseries\\b.*");
    }
    static boolean showCategory(String label){return TamilPackages.permittedVodCategory(label)&&!TamilPackages.sportLabel(label)&&seriesCategory(label);}
    static boolean serialCategory(String label){String l=label.toLowerCase(Locale.ROOT);return showCategory(label)&&(l.contains("serial")||l.contains("தொடர்")||((l.contains("tv series")||l.matches(".*\\bseries\\b.*"))&&!l.contains("web series")&&!l.contains("show")));}
    static boolean tamilShowItem(PortalClient.ShowItem item){
        String language=item.metadata.language.toLowerCase(Locale.ROOT),name=item.name.toLowerCase(Locale.ROOT);
        String foreign="(?s).*\\b(?:telugu|malayalam|kannada|hindi|bengali|marathi|punjabi|sinhala|arabic|urdu|gujarati|odia)\\b.*";
        boolean tamilLanguage=language.matches("(?s).*\\b(?:tamil|tam|ta|tamizh)\\b.*")||language.contains("தமிழ்");
        boolean tamilName=name.matches("(?s).*\\b(?:tamil|tam|tamizh)\\b.*")||name.contains("தமிழ்");
        if(!tamilLanguage&&language.matches(foreign))return false;
        if(!tamilName&&!tamilLanguage&&name.matches(foreign))return false;
        return true;
    }
    static boolean movieGroupMatches(String label,String group){
        return !seriesCategory(label)&&"tamil".equals(group)&&TamilPackages.permittedVodCategory(label)&&!sportsLabel(label);
    }

    static boolean showEligible(PortalClient.ShowItem item) {
        return tamilShowItem(item) && (item.series || item.command.isEmpty() || !item.episodeNumbers.isEmpty());
    }
    static boolean showMatch(String type,String key,String folder,PortalClient.ShowItem item) {
        return showEligible(item) && CuratedRoute.matches(type,key,folder,item.name,item.metadata.genre);
    }
    static String shortcut(String folder,PortalClient.ShowItem it,Map<String,String> labels){
        if(!showCategory(folder)||!tamilShowItem(it)||TamilPackages.excludedFromTamil(it.name,folder,it.metadata.language))return "";
        if(!CuratedRoute.any(CuratedRoute.words(it.metadata.language),"tamil","tam","ta","தமிழ்")&&
           it.name.toLowerCase(Locale.ROOT).matches(".*(?:\\(|\\[|[-|])\\s*(?:tel|mal|hin|kan)\\s*[)\\]]?\\s*$"))return "";
        return ShortcutDirectory.route(ShortcutDirectory.sourceLabel(folder,it,labels),it);
    }
    static boolean movieEligible(JSONObject row,PortalClient.Movie m,String label) {
        if (row.optInt("is_series",0)==1 || "true".equalsIgnoreCase(row.optString("is_series",""))) return false;
        return TamilPackages.sportLabel(label) ? TamilPackages.permittedReplay(m.name,label,m.language) :
                !TamilPackages.excludedFromTamil(m.name,label,m.language);
    }
    static boolean hasChildren(String label, JSONObject row) {
        if(!showCategory(label)) return false;
        PortalClient.ShowItem it=new PortalClient.ShowItem(row);
        // An empty 'series' array occurs on ordinary movies. Never use it as positive evidence.
        return it.series || (!it.standalone && it.command.isEmpty() && it.episodeNumbers.isEmpty());
    }
    static String group(String label) {
        if(!TamilPackages.permittedVodCategory(label)) return "outside";
        if(showCategory(label)) return "series";
        if(!seriesCategory(label)&&sportsLabel(label)) return "sports";
        return movieGroupMatches(label,"tamil")?"movies":"unknown";
    }
    static final class Tiles {
        final Set<String> movies=new LinkedHashSet<>(), shows=new LinkedHashSet<>(),
                serials=new LinkedHashSet<>(), sports=new LinkedHashSet<>();
        void load(Set<String> target, JSONObject screen) throws JSONException {
            JSONArray entries=screen.getJSONArray("tiles");
            for(int i=0;i<entries.length();i++){
                String key=entries.getJSONObject(i).getString("name");
                if (key.matches("[a-z0-9_]{1,40}")) target.add(key);
            }
            if(target.isEmpty())throw new JSONException("Missing menu tiles");
        }
        SortedSet<String> project(String label, JSONObject o) {
            TreeSet<String> routes=new TreeSet<>();
            String group=group(label);
            if("series".equals(group)) {
                PortalClient.ShowItem it=new PortalClient.ShowItem(o);
                if(!showEligible(it)) return routes;
                for(String key:shows) if(showMatch("show",key,label,it))routes.add("Shows/"+key);
                for(String key:serials) if(showMatch("serial",key,label,it))routes.add("Serials/"+key);
            }else if(movieEligible(o,new PortalClient.Movie(o),label)){
                if("movies".equals(group)){
                    String key=pearlMovieKey(label);
                    if(movies.contains(key))routes.add("Movies/"+key);
                }else if("sports".equals(group)){
                    for(String key:sports) if(!"live_sports".equals(key)&&("sports_vods".equals(key)||
                            "other".equals(key)||sportKeyMatches(key,label.toLowerCase(Locale.ROOT))))routes.add("Sports/"+key);
                }
            }
            return routes;
        }
    }
    // In-memory only. Track generated list entries, not what a viewer selected or played.
    static final class Cards {
        final LinkedHashMap<String,Set<String>> routes=new LinkedHashMap<>();
        void seen(String id,String route){
            if(id.isEmpty()||"0".equals(id)||!route.matches("(Shows|Serials|Movies|Sports)/[a-z0-9_]{1,40}"))return;
            if(routes.size()>=4000 && !routes.containsKey(id))routes.remove(routes.keySet().iterator().next());
            routes.computeIfAbsent(id,k->new TreeSet<>()).add(route);
        }
        Map<String,Set<String>> snapshot(){
            Map<String,Set<String>> copy=new HashMap<>();
            for(Map.Entry<String,Set<String>> e:routes.entrySet())copy.put(e.getKey(),new TreeSet<>(e.getValue()));
            return copy;
        }
    }
}
