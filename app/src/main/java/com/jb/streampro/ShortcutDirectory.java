package com.jb.streampro;

import java.util.*;

/** Derive exactly one display group from a provider row without editing the row. */
final class ShortcutDirectory {
    static final String WEB="Shows/web_series", GENERAL="Shows/more_tv",
            SPECIAL="Shows/specials", SINGLE="Shows/single_videos";
    static String destination(String type,String key){
        return ("serial".equals(type)?"Serials/":"Shows/")+key;
    }
    static boolean valid(String id,String title) {
        return id!=null&&!id.trim().isEmpty()&&!"0".equals(id)&&!"null".equalsIgnoreCase(id)&&
          title!=null&&!title.trim().isEmpty()&&!"Untitled".equalsIgnoreCase(title);
    }
    static String identify(String cat,String id,String title) {
        String prefix=valid(id,title)?"id:":"folder:"+cat.length()+":"+cat+":";
        return prefix+id.length()+":"+id+":"+title.trim().toLowerCase(Locale.ROOT);
    }
    static String sourceLabel(String folder,PortalClient.ShowItem item,Map<String,String> labels){
        // Use a category hint only for routing, and only within eligible show folders.
        // Playback always retains the actual requested category and original item.
        String main=labels.get(item.sourceFolder);
        return main!=null&&AuditRouting.showCategory(main)?main:folder;
    }
    private static String named(String t){
        if(CuratedRoute.any(t,"super singer","sun singer","sa re ga ma pa","saregamapa","tamil idol","சூப்பர் சிங்கர்","சன் சிங்கர்"))return "Shows/singing";
        if(CuratedRoute.any(t,"dance jodi dance","jodi are you ready","bigg boss jodigal","bb jodigal","aada readiya","maanada mayilaada","mannaada mayilaada","ஜோடி ஆர் யூ ரெடி"))return "Shows/dance";
        if(CuratedRoute.any(t,"cooku with comali","cook with comali","masterchef","master chef","samayal express","top cooku","kitchen galatta","குக் வித் கோமாளி"))return "Shows/cooking";
        if(CuratedRoute.any(t,"neeya naana","நீயா நானா","pattimandram","பட்டிமன்றம்","tamizha tamizha","kelvi kalam","tamil pechu engal moochu"))return "Shows/talk";
        if(CuratedRoute.any(t,"kalakka povathu yaaru","kalakka povadhu yaaru","kpy champions","கலக்கப் போவது யாரு"))return "Shows/comedy";
        if(CuratedRoute.any(t,"start music","நீங்களும் வெல்லலாம் ஒரு கோடி","anda ka kasam","andakakasam","adhu idhu yedhu","ready steady po"))return "Shows/game";
        if(CuratedRoute.any(t,"bigg boss","பிக் பாஸ்","mr mrs chinnathirai","super moms season","startup singam"))return "Shows/reality";
        return "";
    }
    private static String format(String s){
        Set<String> tags=new LinkedHashSet<>();
        if(CuratedRoute.any(s,"singing competition","singing show","singing contest","பாடல் போட்டி"))tags.add("Shows/singing");
        if(CuratedRoute.any(s,"dance competition","dance show","dance contest","நடனப் போட்டி"))tags.add("Shows/dance");
        if(CuratedRoute.any(s,"cooking competition","cooking show","food cooking","சமையல் நிகழ்ச்சி"))tags.add("Shows/cooking");
        if(CuratedRoute.any(s,"comedy show","stand up comedy","sketch comedy","காமெடி நிகழ்ச்சி"))tags.add("Shows/comedy");
        if(CuratedRoute.any(s,"talk show","debate show","interview show","பட்டிமன்றம்"))tags.add("Shows/talk");
        if(CuratedRoute.any(s,"quiz show","game show","வினாடி வினா"))tags.add("Shows/game");
        if(CuratedRoute.any(s,"kids show","kids chat show","children s show","குழந்தைகள் நிகழ்ச்சி"))return "Shows/kids";
        return tags.size()>1?GENERAL:tags.isEmpty()?"":tags.iterator().next();
    }
    static String route(String folder,PortalClient.ShowItem item){
        if(!valid(item.id,item.name))return GENERAL;
        if((item.standalone&&item.episodeNumbers.isEmpty())||!AuditRouting.showEligible(item))return SINGLE;
        String f=CuratedRoute.words(folder),t=CuratedRoute.words(item.name);
        if(CuratedRoute.any(t,"audio launch","awards","specials","star nite","சிறப்பு நிகழ்ச்சி"))return SPECIAL;
        String family=named(t);
        if(!family.isEmpty())return family;
        if(CuratedRoute.any(f,"web series","வலை தொடர்","வலைத் தொடர்")||
                (CuratedRoute.any(f,"series")&&CuratedRoute.any(f,"netflix","prime","hotstar","aha","ott","zee5","sony liv","sunnxt")))return WEB;
        String genre=CuratedRoute.words(item.metadata.genre);
        boolean serial=CuratedRoute.any(f,"serial","serials","தொடர்கள்","தொடர்")||
                CuratedRoute.any(t,"tamil serial","tv serial","serials","தொடர்")||
                CuratedRoute.any(genre,"soap opera","daily soap","tv serial");
        String network=CuratedRoute.network(f);
        if(serial){
            if(network.isEmpty()&&CuratedRoute.any(t,"sun tv","star vijay","vijay tv","zee tamil","jaya tv","colors tamil"))network=CuratedRoute.network(t);
            if(network.isEmpty()&&item.series)network=TamilSchedules.lookup(item.name,item.metadata.year);
            return "Serials/"+(network.isEmpty()?"other":network);
        }
        Set<String> matches=new LinkedHashSet<>();
        for(String k:new String[]{"singing","dance","comedy","reality","cooking","talk","game","kids"})
            if(CuratedRoute.matches("show",k,folder,"",""))matches.add("Shows/"+k);
        if(matches.size()==1)return matches.iterator().next();
        String description=item.metadata.description;
        if(description.length()>500)description=description.substring(0,500);
        String prose=CuratedRoute.words(description);
        String format=format(genre+" / "+t+" / "+prose);
        if(!format.isEmpty())return format;
        if(CuratedRoute.any(genre,"reality","reality tv")||CuratedRoute.any(prose,"reality show","reality competition"))return "Shows/reality";
        if(item.series){
            String hint=TamilSchedules.lookup(item.name,item.metadata.year);
            if(!hint.isEmpty()&&(network.isEmpty()||network.equals(hint)))return "Serials/"+hint;
            if(CuratedRoute.any(prose,"daily soap","soap opera","daily serial"))return "Serials/"+(network.isEmpty()?"other":network);
        }
        // Sparse or contradictory metadata belongs in a normal, playable collection.
        return GENERAL;
    }
}
