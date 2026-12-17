package com.jb.streampro;

import java.util.*;
import java.util.regex.*;
import com.jb.streampro.PortalClient.ShowItem;
import com.jb.streampro.PortalClient.ShowPage;

/** Scan only provider-labelled Tamil TV shows, on one worker, one resolved leaf at a time. */
final class ShowAudit {
    interface Feed {
        Map<String,String> categories() throws Exception;
        ShowPage load(String category,String parent,String season,int page) throws Exception;
    }
    interface Listener {
        void check() throws InterruptedException;
        void announce(String phase,int index,int total,String title);
        void problem(String show,String season,String reason) throws Exception;
        void test(Pick pick) throws Exception;
    }
    static final class Pick {
        final String category,showId,show,seasonId,season,number;
        final ShowItem episode;
        Pick(Programme p,ShowItem s,ShowItem item,String n){
            category=p.category;showId=p.root.id;show=p.root.name;
            seasonId=s==null?"0":s.id;season=s==null?"":s.name;
            number=n;episode=item;
        }
        String key(){
            return category+"\u001f"+showId+"\u001f"+seasonId+"\u001f"+episode.id+"\u001f"
                +episode.episodeId+"\u001f"+episode.name+"\u001f"+number;
        }
    }
    private static final class Programme {
        final String category;
        final ShowItem root;
        Programme(String c,ShowItem r){category=c;root=r;}
    }
    private final Feed feed;
    private final Listener out;
    private final Set<String> reported=new HashSet<>(),visited=new HashSet<>();
    private static final Pattern SEASON=Pattern.compile("(?iu)(?:^|[^a-z])s(?:eason)?[\\s._#:-]*([0-9]{1,7})(?![0-9])");
    private static final Pattern EPISODE=Pattern.compile("(?iu)(?:^|[^a-z])e(?:p(?:isode)?)?[\\s._#:-]*([0-9]{1,7})(?![0-9])");
    private static final Pattern NUMBER=Pattern.compile("^[0-9]{1,8}$");
    ShowAudit(Feed catalogue,Listener sink){feed=catalogue;out=sink;}

    static boolean tvShows(String label){
        String n=label.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\u0B80-\\u0BFF]+"," ").trim();
        return TamilPackages.permittedVodCategory(label)&&!TamilPackages.sportLabel(label)
            &&!n.matches(".*\\b(?:movies?|films?|serials?|web|series|cinema)\\b.*")&&!n.contains("தொடர்")
            &&(n.matches(".*\\bshows?\\b.*")||n.contains("நிகழ்ச்சி"));
    }
    static int priority(String name){
        String n=name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\u0B80-\\u0BFF]+","");
        if(!n.contains("supersinger")&&!n.contains("சூப்பர்சிங்கர்"))return 2;
        return n.contains("junior")||n.contains("jr")||n.contains("ஜூனியர்")?1:0;
    }
    private static boolean present(String id){return !id.isEmpty()&&!"0".equals(id);}
    static int ordinal(ShowItem item,boolean season){
        Matcher m=(season?SEASON:EPISODE).matcher(item.name);
        if(m.find())return Integer.parseInt(m.group(1));
        if(NUMBER.matcher(item.number).matches())return Integer.parseInt(item.number);
        if(NUMBER.matcher(item.name.trim()).matches())return Integer.parseInt(item.name.trim());
        return -1;
    }
    private static int seasonFromName(ShowItem row){
        Matcher m=SEASON.matcher(row.name);
        return m.find()?Integer.parseInt(m.group(1)):-1;
    }
    private static void latest(List<ShowItem> rows,boolean seasons){
        rows.sort((a,b)->{
            int cmp=Integer.compare(ordinal(b,seasons),ordinal(a,seasons));
            return cmp!=0?cmp:Long.compare(b.added,a.added);
        });
    }
    private void issue(String title,String season,String reason)throws Exception{
        if(reported.add(title+"\u001f"+season+"\u001f"+reason))out.problem(title,season,reason);
    }
    private List<ShowItem> pages(String cat,String parent,String season,String label,String group)throws Exception{
        LinkedHashMap<String,ShowItem> rows=new LinkedHashMap<>();
        Set<String> pages=new HashSet<>();
        int count=0,expected=-1;
        for(int n=1;n<=500;n++){
            out.check();
            ShowPage p;
            try { p=feed.load(cat,parent,season,n); }
            catch(InterruptedException e){throw e;}
            catch(Exception e){
                String reason=ShowReport.failure(e);
                if(ShowReport.terminal(reason))throw e;
                issue(label,group,"PAGE_"+n+"_"+reason);break;
            }
            if(p.total>=0)expected=p.total;
            if(p.rawCount==0)break;
            if(!pages.add(p.key)){
                if(expected<0||count<expected)issue(label,group,"REPEATED_PAGE");
                break;
            }
            count+=p.rawCount;
            for(ShowItem item:p.rows){
                String key=item.id+"\u001f"+item.episodeId+"\u001f"+item.number+"\u001f"+item.name;
                rows.putIfAbsent(key,item);
            }
            if((expected>0&&count>=expected)||(p.lastPage>0&&n>=p.lastPage))break;
            if(n==500)issue(label,group,"PAGE_LIMIT");
        }
        if(expected>rows.size())issue(label,group,"INCOMPLETE_LIST");
        return new ArrayList<>(rows.values());
    }
    private void visit(Pick pick)throws Exception{
        out.check();
        if(visited.add(pick.key()))out.test(pick);
    }
    private void numbered(Programme p,ShowItem season,ShowItem base,boolean first)throws Exception{
        List<String> numbers=new ArrayList<>(new LinkedHashSet<>(base.episodeNumbers));
        numbers.sort((a,b)->Integer.compare(Integer.parseInt(b),Integer.parseInt(a)));
        for(String n:numbers){
            visit(new Pick(p,season,new ShowItem(base,n),n));
            if(first)break;
        }
    }
    private void explore(Programme p,boolean first)throws Exception{
        ShowItem show=p.root;
        if(!show.series&&!show.command.isEmpty()){
            if(show.episodeNumbers.isEmpty())visit(new Pick(p,null,show,""));
            else numbered(p,show,show,first);
            return;
        }
        List<ShowItem> seasons=pages(p.category,show.id,"0",show.name,"");
        if(seasons.isEmpty()){
            if(!show.command.isEmpty()&&!show.episodeNumbers.isEmpty())numbered(p,show,show,first);
            else issue(show.name,"","NO_SEASONS");
            return;
        }
        boolean flat=true;
        for(ShowItem s:seasons)if(!EPISODE.matcher(s.name).find()||s.command.isEmpty()||!s.episodeNumbers.isEmpty())flat=false;
        if(flat){
            seasons.sort((a,b)->{
                int cmp=Integer.compare(seasonFromName(b),seasonFromName(a));
                return cmp!=0?cmp:Integer.compare(ordinal(b,false),ordinal(a,false));
            });
            for(ShowItem episode:seasons){
                visit(new Pick(p,null,episode,""));
                if(first)break;
            }
            return;
        }
        latest(seasons,true);
        for(ShowItem s:seasons){
            out.check();
            if(!present(s.id)){issue(show.name,s.name,"MISSING_SEASON_ID");continue;}
            if(!s.command.isEmpty()&&!s.episodeNumbers.isEmpty()){
                numbered(p,s,s,first);
            }else if(!SEASON.matcher(s.name).find()&&EPISODE.matcher(s.name).find()&&!s.command.isEmpty()){
                visit(new Pick(p,null,s,""));
            }else{
                List<ShowItem> episodes=pages(p.category,show.id,s.id,show.name,s.name);
                if(episodes.isEmpty()){issue(show.name,s.name,"NO_EPISODES");continue;}
                latest(episodes,false);
                for(ShowItem ep:episodes){
                    visit(new Pick(p,s,ep,""));
                    if(first)break;
                }
            }
            if(first)return;
        }
    }
    private List<Programme> programmes()throws Exception {
        out.check();
        List<Programme> shows=new ArrayList<>();
        Set<String> ids=new HashSet<>();int categoryCount=0;
        for(Map.Entry<String,String> c:feed.categories().entrySet()){
            String id=c.getKey(),label=c.getValue();
            if("*".equals(id)||!tvShows(label))continue;
            categoryCount++;
            out.announce("Finding shows",0,0,label);
            for(ShowItem root:pages(id,"0","0",label,"")){
                if(!MainActivity.tamilShowItem(root)||TamilPackages.excludedFromTamil(root.name,label,root.metadata.language))continue;
                // Some TV categories also contain feature films. Require episode evidence for standalone entries.
                if(!root.series&&root.episodeNumbers.isEmpty()&&(!root.command.isEmpty()||root.standalone)
                        &&!present(root.episodeId)&&!EPISODE.matcher(root.name).find())continue;
                if(!present(root.id)){issue(root.name,"","MISSING_SHOW_ID");continue;}
                if(ids.add(id+"\u001f"+root.id))shows.add(new Programme(id,root));
            }
        }
        if(shows.isEmpty()){
            issue("TV Shows","",categoryCount==0?"NO_TAMIL_TV_SHOW_CATEGORY":"NO_ELIGIBLE_SHOWS");
        }
        shows.sort(Comparator.comparingInt(p->priority(p.root.name)));
        return shows;
    }
    /** A specific episode check never substitutes a nearby episode or the Junior edition. */
    int superSingerCheck()throws Exception{
        List<Programme> shows=programmes();
        if(shows.isEmpty())return 0;
        boolean foundShow=false,foundSeason=false;
        for(Programme p:shows){
            if(priority(p.root.name)!=0)continue;
            foundShow=true;
            out.announce("Single episode",1,1,p.root.name+" • S12 E08");
            List<ShowItem> seasons=pages(p.category,p.root.id,"0",p.root.name,"");
            for(ShowItem season:seasons){
                out.check();
                if(EPISODE.matcher(season.name).find()&&seasonFromName(season)==12&&!season.command.isEmpty()){
                    foundSeason=true;
                    if(ordinal(season,false)==8){visit(new Pick(p,null,season,""));return 1;}
                    continue;
                }
                if(ordinal(season,true)!=12||!present(season.id))continue;
                foundSeason=true;
                if(!season.command.isEmpty()&&!season.episodeNumbers.isEmpty()){
                    for(String n:season.episodeNumbers)if(Integer.parseInt(n)==8){
                        visit(new Pick(p,season,new ShowItem(season,n),n));return 1;
                    }
                    continue;
                }
                for(ShowItem ep:pages(p.category,p.root.id,season.id,p.root.name,season.name)){
                    int statedSeason=seasonFromName(ep);
                    if(statedSeason>=0&&statedSeason!=12)continue;
                    if(ordinal(ep,false)==8){
                        visit(new Pick(p,season,ep,""));return 1;
                    }
                }
            }
        }
        issue("Super Singer","S12 E08",!foundShow?"SHOW_NOT_LISTED":!foundSeason?"SEASON_NOT_LISTED":"EPISODE_NOT_LISTED");
        return 0;
    }
    int run(boolean allEpisodes)throws Exception {
        List<Programme> shows=programmes();
        for(int pass=0;pass<(allEpisodes?2:1);pass++){
            int index=0;
            for(Programme p:shows){
                out.check();
                out.announce(pass==0?"Latest episodes":"All seasons",++index,shows.size(),p.root.name);
                explore(p,pass==0);
            }
        }
        return shows.size();
    }
}
