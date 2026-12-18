package com.jb.streampro;
import java.util.Locale;

/** Local classification of curated programme tiles, independent from provider folder names. */
final class CuratedRoute {
    static String words(String value){return " "+value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\u0B80-\\u0BFF]+"," ").trim()+" ";}
    static boolean any(String value,String... names){for(String n:names)if(value.contains(" "+n+" "))return true;return false;}
    static int singingPriority(String name){String n=words(name);return any(n,"super singer junior","super singer")?0:any(n,"sa re ga ma pa","saregamapa","sun singer")?1:2;}
    static boolean matches(String type,String key,String category,String title,String genre){
        String c=words(category),t=words(title+" "+genre);
        if("serial".equals(type)){
            String network=network(t);if(network.isEmpty())network=network(c);
            boolean serial=any(c,"serial","serials","tv series","தொடர்கள்","தொடர்")||any(t,"serial","serials","soap","தொடர்");
            if(!serial)return false;
            return "other".equals(key)?network.isEmpty():key.equals(network);
        }
        switch(key){
            case "singing":return any(t,"singer","singing","sa re ga ma pa","saregamapa","super singer","sun singer","voice","பாடல்","பாட்டு")||any(c,"singing","singer");
            case "dance":return any(t,"dance","dancer","jodi","dhee","mannaada mayilaada","maanada mayilaada","நடனம்")||any(c,"dance");
            case "comedy":return any(t,"comedy","kalakka povathu yaaru","kpy","sirippu","காமெடி","நகைச்சுவை")||any(c,"comedy");
            case "reality":return any(t,"reality","bigg boss","survivor","reality show")||any(c,"reality");
            case "cooking":return any(t,"cooking","cook","cooku","masterchef","samayal","சமையல்")||any(c,"cooking");
            case "talk":return any(t,"talk","neeya naana","debate","interview","பேச்சு","பட்டிமன்றம்")||any(c,"talk");
            case "game":return any(t,"game","quiz","start music","connection","kodi","jackpot","விளையாட்டு")||any(c,"game");
            case "kids":return any(t,"kids","children","chutti","சிறுவர்")||any(c,"kids","children");
            default:return false;
        }
    }
    static String network(String n){
        if(any(n,"sun tv","sun network","sun serial","sun serials"))return "sun";
        if(any(n,"vijay","star vijay"))return "vijay";
        if(any(n,"zee tamil","zee serial","zee serials"))return "zee";
        if(any(n,"colors tamil","colours tamil","colors serial","colors serials"))return "colors";
        if(any(n,"jaya tv","jaya serial","jaya serials"))return "jaya";
        return "";
    }
}
