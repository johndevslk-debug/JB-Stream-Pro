package com.jb.streampro;
import java.util.*;

final class SportsIndex {
    static String classify(String value){
        String s=" "+value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\u0B80-\\u0BFF]+"," ")+" ";
        if(any(s,"cricket","ipl","t20","t20i","odi","bbl","willow","ashes","icc","கிரிக்கெட்"))return "cricket";
        if(any(s,"football","soccer","fifa","uefa","premier league","epl","la liga","laliga","bundesliga","champions league","serie a","கால்பந்து"))return "football";
        if(any(s,"tennis","wimbledon","atp","wta","டென்னிஸ்"))return "tennis";
        if(any(s,"motorsport","motorsports","f1","formula 1","formula one","motogp","moto gp","nascar","indycar","grand prix","racing"))return "motorsports";
        if(any(s,"mma","boxing","ufc","wwe","wrestling","combat","bellator","fight night"))return "combat";
        if(any(s,"basketball","nba","wnba","euroleague","கூடைப்பந்து"))return "basketball";
        if(any(s,"hockey","nhl","baseball","mlb","rugby","golf","badminton","volleyball","nfl","kabaddi","swimming","cycling","athletics"))return "other";
        return "";
    }
    private static boolean any(String s,String... words){
        for(String w:words)if(s.contains(" "+w+" "))return true;
        return false;
    }
    static boolean folder(String label){
        return TamilPackages.sportLabel(label)||!classify(label).isEmpty();
    }
    static String liveKind(String name,String group){
        String kind=classify(name);
        return kind.isEmpty()?classify(group):kind;
    }
    static String programme(String key,String guide){
        if(guide!=null)for(String title:guide.split("\n")){
            if(key.equals(classify(title)))return title.trim();
        }
        return "";
    }
    static boolean matches(String key,String name,String group){
        if("sports_vods".equals(key))return true;
        String kind=classify(name);
        if(kind.isEmpty())kind=classify(group);
        // "more" is every sport without its own VOD tile.
        if("more".equals(key))return !"cricket".equals(kind)&&!"football".equals(kind);
        return kind.isEmpty()?"other".equals(key):key.equals(kind);
    }
    static boolean accepts(String key,String folder,PortalClient.ShowItem item){
        String title=item.name+" "+item.metadata.genre;
        if(!folder(folder)){
            // A drama title can contain a league or team name.
            String evidence=" "+title.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\u0B80-\u0BFF]+"," ")+" ";
            if(!folder(item.metadata.genre)&&(classify(title).isEmpty()||
                !any(evidence,"replay","highlights","full match","vs","matchday","innings","qualifier","semi final","final","race replay")))return false;
        }
        return TamilPackages.permittedReplay(title,folder+" Sports",item.metadata.language)&&matches(key,title,folder);
    }
}
