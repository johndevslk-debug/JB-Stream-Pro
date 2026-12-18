package com.jb.streampro;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/**
 * A shortcut is a view over a current provider row. Never fabricate an ID, clone
 * a provider object or persist playback commands. User choices are profile-scoped.
 */
final class ShortcutDirectory {
    static final String WEB="Shows/web_series", REVIEW="Shows/needs_review";
    static final List<String> DESTINATIONS=Collections.unmodifiableList(Arrays.asList(
        "Shows/singing","Shows/dance","Shows/comedy","Shows/reality","Shows/cooking","Shows/talk",
        "Shows/game","Shows/kids",WEB,"Serials/sun","Serials/vijay","Serials/zee","Serials/colors",
        "Serials/jaya","Serials/other",REVIEW));
    static String destination(String type,String key){
        if(!"show".equals(type)&&!"serial".equals(type))return "";
        return ("show".equals(type)?"Shows/":"Serials/")+key;
    }
    static String guard(String id,String title){
        if(id==null||id.trim().isEmpty()||"0".equals(id)||"null".equalsIgnoreCase(id))return "";
        if(title==null||title.trim().isEmpty()||"Untitled".equalsIgnoreCase(title))return "";
        try{
            String s=id.length()+":"+id+"|"+title.trim().toLowerCase(Locale.ROOT);
            byte[] raw=MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            String digits="0123456789abcdef";
            StringBuilder result=new StringBuilder(32);
            for(int i=0;i<16;i++)result.append(digits.charAt((raw[i]>>>4)&15)).append(digits.charAt(raw[i]&15));
            return result.toString();
        }catch(Exception unavailable){return "";}
    }
    static String folderKey(String id,String label){
        String key=guard(id,label);return key.isEmpty()?"":"folder_"+key;
    }
    static String itemKey(String id,String title){
        String key=guard(id,title);return key.isEmpty()?"":"title_"+key;
    }
    static String identify(String cat,String id,String title) {
        String key=itemKey(id,title);
        return key.isEmpty()?cat+"\n"+id+"\n"+title:key;
    }
    static String route(String folder,String id,String title,Map<String,String> choices){
        String key=itemKey(id,title);
        if(key.isEmpty())return REVIEW;
        String choice=choices.get(key);
        if(DESTINATIONS.contains(choice))return choice;
        String f=CuratedRoute.words(folder),t=CuratedRoute.words(title);
        // Distinct programme names trump loose provider tags such as Comedy.
        if(CuratedRoute.any(t,"super singer","sun singer","sa re ga ma pa","saregamapa","சூப்பர் சிங்கர்","சன் சிங்கர்"))return "Shows/singing";
        if(CuratedRoute.any(t,"dance jodi dance","jodi are you ready","bigg boss jodigal","maanada mayilaada","mannaada mayilaada","ஜோடி ஆர் யூ ரெடி"))return "Shows/dance";
        if(CuratedRoute.any(t,"cooku with comali","cook with comali","masterchef","master chef","samayal express","top cooku","குக் வித் கோமாளி"))return "Shows/cooking";
        if(CuratedRoute.any(t,"neeya naana","நீயா நானா","pattimandram","பட்டிமன்றம்"))return "Shows/talk";
        if(CuratedRoute.any(t,"kalakka povathu yaaru","kpy champions","கலக்கப் போவது யாரு"))return "Shows/comedy";
        if(CuratedRoute.any(t,"start music","நீங்களும் வெல்லலாம் ஒரு கோடி"))return "Shows/game";
        if(CuratedRoute.any(t,"bigg boss","பிக் பாஸ்"))return "Shows/reality";
        boolean serial=CuratedRoute.any(f,"serial","serials","தொடர்கள்","தொடர்")||
            CuratedRoute.any(t,"tamil serial","tv serial","serials","தொடர்");
        if(serial){
            String network=CuratedRoute.network(f);
            if(network.isEmpty())network=CuratedRoute.network(t);
            return "Serials/"+(network.isEmpty()?"other":network);
        }
        if(CuratedRoute.any(f,"web series","வலை தொடர்")||
            (CuratedRoute.any(f,"series")&&CuratedRoute.any(f,"netflix","prime","hotstar","aha","ott","zee5","sony liv","sunnxt")))return WEB;
        // Dedicated source folders can indicate format. A loose word in the title cannot.
        Set<String> matches=new LinkedHashSet<>();
        for(String k:new String[]{"singing","dance","comedy","reality","cooking","talk","game","kids"})
            if(CuratedRoute.matches("show",k,folder,"",""))matches.add("Shows/"+k);
        return matches.size()==1?matches.iterator().next():REVIEW;
    }
    static LinkedHashMap<String,String> pinned(Map<String,String> directory,Map<String,String> choices){
        LinkedHashMap<String,String> result=new LinkedHashMap<>();
        for(Map.Entry<String,String> e:directory.entrySet()){
            if("*".equals(e.getKey()))continue;
            String key=folderKey(e.getKey(),e.getValue());
            if(!key.isEmpty()&&"pinned".equals(choices.get(key)))result.put(e.getKey(),e.getValue());
        }
        return result;
    }
}
