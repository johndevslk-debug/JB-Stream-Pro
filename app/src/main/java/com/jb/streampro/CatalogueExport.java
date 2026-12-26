package com.jb.streampro;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Pattern;

/** Metadata-only catalogue export. No playback commands, URLs, tokens, MACs or artwork. */
final class CatalogueExport {
    interface Progress { void show(String message); }
    static final class Result {
        final File file; final int channels,movies;
        Result(File f,int c,int m){file=f;channels=c;movies=m;}
    }
    private static final Pattern TAMIL_CODE_PATTERN=Pattern.compile("(?s)(?<![a-z0-9])(?:tam|ta)(?![a-z0-9])");
    private static final Pattern TAMIL_SCRIPT_PATTERN=Pattern.compile("[\\u0B80-\\u0BFF]");
    private static final Pattern OTHER_LANG_PATTERN=Pattern.compile("(?s)(?<![a-z])(?:english|hindi|telugu|malayalam|kannada|bengali|punjabi|marathi|urdu|sinhala|odia|gujarati|arabic|french|spanish)(?![a-z])");
    private static final Pattern KNOWN_TAMIL_PATTERN=Pattern.compile("(?s)(?<![a-z])(?:sun tv|ktv|sun music|sun news|vijay tv|star vijay|vijay super|zee tamil|jaya tv|jaya max|jaya plus|kalaignar tv|polimer tv|polimer news|puthiya thalaimurai|thanthi tv|captain tv|makkal tv|vasanth tv|chithiram|chutti tv|adithya tv)(?![a-z])");
    private static final Pattern LINK_PATTERN=Pattern.compile("(?i)\\b(?:https?://|rtsp://|rtmp://|www\\.)\\S+");
    private static final Pattern MAC_PATTERN=Pattern.compile("(?i)\\b(?:[0-9a-f]{2}[:-]){5}[0-9a-f]{2}\\b");
    private static final Pattern WS_PATTERN=Pattern.compile("[\\r\\n\\t]");
    private static final ThreadLocal<SimpleDateFormat> ISO_UTC=new ThreadLocal<SimpleDateFormat>(){
        @Override protected SimpleDateFormat initialValue(){
            SimpleDateFormat f=new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'",Locale.ROOT);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));return f;
        }
    };
    private static boolean tamil(String value){
        if(value==null)return false;
        String v=value.toLowerCase(Locale.ROOT);
        return v.contains("tamil")||v.contains("தமிழ்")||v.contains("tamizh")||v.contains("thamizh")||TAMIL_CODE_PATTERN.matcher(v).find();
    }
    private static boolean tamilScript(String value){
        return value!=null&&TAMIL_SCRIPT_PATTERN.matcher(value).find();
    }
    private static boolean otherLanguage(String value){
        return value!=null&&OTHER_LANG_PATTERN.matcher(value.toLowerCase(Locale.ROOT)).find();
    }
    private static boolean explicitTamilLanguage(String language){
        return tamil(language)||tamilScript(language);
    }
    private static boolean tamilCategory(String category){
        return tamil(category)||tamilScript(category);
    }
    private static boolean knownTamilChannel(String title){
        return KNOWN_TAMIL_PATTERN.matcher(title.toLowerCase(Locale.ROOT)).find();
    }
    private static boolean tamilItem(String category,String title,String language,boolean channel){
        if(channel&&TamilPackages.excludedFromTamil(title,category,language))return false;
        if(explicitTamilLanguage(language))return true;
        if(otherLanguage(language))return false;
        if(tamil(title)||tamilScript(title))return true;
        if(channel&&knownTamilChannel(title)&&!otherLanguage(title))return true;
        return tamilCategory(category)&&!otherLanguage(category)&&!otherLanguage(title);
    }
    private static String clean(String value){
        if(value==null)return "";
        String s=LINK_PATTERN.matcher(value).replaceAll("[link removed]");
        s=MAC_PATTERN.matcher(s).replaceAll("[identifier removed]");
        s=WS_PATTERN.matcher(s).replaceAll(" ").trim();
        if(!s.isEmpty()&&"=+-@".indexOf(s.charAt(0))>=0)s="'"+s;
        return s;
    }
    private static void row(Writer w,String... values)throws IOException{
        for(int i=0;i<values.length;i++){if(i>0)w.write(',');w.write('"');w.write(clean(values[i]).replace("\"","\"\""));w.write('"');}w.write("\r\n");
    }
    private static String date(long time){
        return time<=0?"":ISO_UTC.get().format(new Date(time));
    }
    static Result pull(PortalClient active,File cache,AtomicBoolean stop,Progress progress)throws Exception{
        File folder=new File(cache,"catalogue_share");if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException("Cannot create export folder.");
        File temp=File.createTempFile("catalogue_",".tmp",folder), target=new File(folder,"jb_tamil_catalogue.csv");
        int channelCount=0,movieCount=0,pages=0;
        boolean partial=false,blocked=false;
        try{
            try(Writer w=new BufferedWriter(new OutputStreamWriter(new FileOutputStream(temp),StandardCharsets.UTF_8))){
                row(w,"record_type","category","title","release_year","date_added_utc","genre","notes");
                row(w,"export_info","","","","","","Tamil-only metadata. Live list filtered locally using category, name and language; movie requests limited to Tamil-labelled categories. Unlabelled or mislabelled Tamil titles may be missed. Mixed-language categories require item-level Tamil evidence. Date added blank means unknown. No series export.");
                Map<String,String> genres=new LinkedHashMap<>(active.genres);
                if(!stop.get()){
                    try{
                        List<PortalClient.Channel> channels=active.catalogueChannels();
                        for(Map.Entry<String,String> g:genres.entrySet())if(tamilCategory(g.getValue())&&!otherLanguage(g.getValue()))row(w,"tv_category",g.getValue(),"","","","","");
                        Set<String> seen=new HashSet<>();
                        for(PortalClient.Channel c:channels){
                            String category=genres.getOrDefault(c.genre,"Unknown category");
                            if(!tamilItem(category,c.name,c.language,true))continue;
                            String key=c.genre+"|"+(c.id.isEmpty()?c.name:c.id);
                            if(seen.add(key)){row(w,"channel",tamilCategory(category)?category:"Tamil match (other category)",c.name,"","","","");channelCount++;}
                        }
                        row(w,"tv_status","","","","","",channelCount+" Tamil channel entries matched; "+channels.size()+" accessible live entries inspected");
                    }catch(Exception e){partial=true;blocked=true;row(w,"tv_status","","","","","","Channel request failed; reconnect or retry.");}
                }
                if(!stop.get()&&!blocked){
                    Map<String,String> cats=null;
                    try{cats=active.movieCategories();}catch(Exception e){partial=true;row(w,"movie_status","","","","","","Movie category request failed.");}
                    if(cats!=null){
                        Map<String,String> actual=new LinkedHashMap<>();
                        for(Map.Entry<String,String> candidate:cats.entrySet())if(!"*".equals(candidate.getKey())&&tamilCategory(candidate.getValue()))actual.put(candidate.getKey(),candidate.getValue());
                        if(actual.isEmpty()){partial=true;row(w,"movie_status","","","","","","No Tamil-labelled movie category returned. Other categories were not requested.");}
                        for(String name:actual.values())row(w,"movie_category",name,"","","","","");
                        int index=0,failures=0;
                        for(Map.Entry<String,String> cat:actual.entrySet()){
                            if(stop.get()||blocked||pages>=5000){partial=true;break;}
                            index++;
                            Set<String> seen=new HashSet<>(),pageKeys=new HashSet<>();
                            int raw=0,reported=-1,count=0;String reason="Page safety limit reached";boolean complete=false;
                            for(int p=1;p<=500;p++){
                                if(stop.get()||Thread.currentThread().isInterrupted()){reason="Cancelled";break;}
                                if(pages>=5000){reason="Overall page safety limit reached";break;}
                                progress.show("Movies: category "+index+"/"+actual.size()+"\n"+clean(cat.getValue())+" • Page "+p+"\n"+movieCount+" movie entries so far");
                                PortalClient.MoviePage page;
                                try{pages++;page=active.movies(cat.getKey(),"",p,true);}
                                catch(Exception e){
                                    String m=e.getMessage();
                                    blocked=++failures>=3||(m!=null&&(m.startsWith("Portal denied")||m.startsWith("Portal rate limit")));
                                    reason=blocked?"Provider request failed; remaining categories not requested":"Provider request failed";break;
                                }
                                failures=0;
                                if(page.total>=0)reported=page.total;
                                if(page.rawCount==0){complete=reported<0||raw>=reported;reason=complete?"Provider returned an empty page":"Empty page before reported total";break;}
                                if(!pageKeys.add(page.pageKey)){complete=reported>=0&&raw>=reported;reason="Provider repeated a page";break;}
                                raw+=page.rawCount;
                                for(PortalClient.Movie m:page.rows){
                                    if(!tamilItem(cat.getValue(),m.name,m.language,false))continue;
                                    String key=m.id.isEmpty()?m.name+"|"+m.year:m.id;
                                    if(seen.add(key)){row(w,"movie",cat.getValue(),m.name,m.year,date(m.added),m.genre,"");count++;movieCount++;}
                                }
                                if(reported>0&&raw>=reported){complete=true;reason="Reached provider-reported total";break;}
                                if(page.lastPage>0&&p>=page.lastPage&&reported<0){complete=true;reason="Reached provider-reported final page";break;}
                                try{Thread.sleep(200);}catch(InterruptedException e){Thread.currentThread().interrupt();stop.set(true);reason="Cancelled";break;}
                            }
                            if(!complete)partial=true;
                            row(w,"category_status",cat.getValue(),"","","","",(complete?"COMPLETE":"PARTIAL")+"; "+count+" movie entries; "+raw+" raw rows; reported total "+(reported<0?"unknown":String.valueOf(reported))+"; "+reason);
                        }
                        if(index<actual.size()){partial=true;row(w,"movie_status","","","","","","Only "+index+" of "+actual.size()+" categories attempted.");}
                    }
                }
                if(stop.get()||blocked)partial=true;
                row(w,"export_status","","","","","",(partial?"PARTIAL":"TAMIL CATEGORY SCAN COMPLETE AS REPORTED BY PROVIDER")+"; "+channelCount+" channel entries; "+movieCount+" movie entries; "+pages+" movie pages requested. Review category status rows before assuming completeness.");
            }
            if(!temp.renameTo(target))throw new IOException("Cannot finalize export.");
            return new Result(target,channelCount,movieCount);
        }finally{if(temp.exists())temp.delete();}
    }
}
