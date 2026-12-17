package com.jb.streampro;

import com.jb.streampro.PortalClient.ShowItem;
import com.jb.streampro.PortalClient.ShowPage;
import org.json.JSONObject;
import org.junit.Test;
import java.util.*;
import java.io.*;
import static org.junit.Assert.*;

public class ShowAuditTest implements ShowAudit.Feed,ShowAudit.Listener {
    final List<String> tried=new ArrayList<>(),gaps=new ArrayList<>();
    boolean repeat=false,cancel=false;
    private static ShowItem item(String id,String name){
        try{return new ShowItem(new JSONObject().put("id",id).put("name",name).put("is_series",1));}
        catch(Exception e){throw new AssertionError(e);}
    }
    private static ShowPage page(int total,ShowItem...r){
        List<String> ids=new ArrayList<>();for(ShowItem s:r)ids.add(s.id);
        return new ShowPage(Arrays.asList(r),total,r.length,-1,ids.toString());
    }
    @Override public Map<String,String> categories(){
        Map<String,String> c=new LinkedHashMap<>();
        c.put("films","Tamil movies");c.put("serials","Tamil serials");c.put("x","Tamil Web Series");
        c.put("sports","Tamil Sports Shows");c.put("yes","TAMIL TV SHOWS");return c;
    }
    @Override public ShowPage load(String cat,String parent,String season,int n){
        assertEquals("yes",cat);
        if("0".equals(parent))return n==1?page(3,item("j","Super Singer Junior"),item("z","Second concert")):page(3,item("k","Super Singer (Tamil)"));
        if("0".equals(season))return "k".equals(parent)?page(2,item("old","S9"),item("new","Season 12")):page(1,item("one","S01"));
        if("new".equals(season))return n==1||repeat?page(3,item("1","S12E01"),item("2","Ep 2")):page(3,item("8","S12E08"));
        return page(1,item("1","Episode 01"));
    }
    public void check()throws InterruptedException{if(cancel)throw new InterruptedException();}
    public void announce(String p,int i,int n,String t){}
    public void problem(String show,String season,String reason){gaps.add(reason);}
    public void test(ShowAudit.Pick item){tried.add(item.showId+"/"+item.seasonId+"/"+item.episode.id);}
    @Test public void exactEpisodeOnly()throws Exception{
        assertEquals(1,new ShowAudit(this,this).superSingerCheck());
        assertEquals(Collections.singletonList("k/new/8"),tried);
        assertTrue(gaps.isEmpty());
    }
    @Test public void missingEpisodeDoesNotSubstitute()throws Exception{
        repeat=true;
        assertEquals(0,new ShowAudit(this,this).superSingerCheck());
        assertTrue(tried.isEmpty());assertTrue(gaps.contains("EPISODE_NOT_LISTED"));
    }
    @Test public void latestAcrossPagesAndShows()throws Exception{
        assertEquals(3,new ShowAudit(this,this).run(false));
        assertEquals(Arrays.asList("k/new/8","j/one/1","z/one/1"),tried);
        assertTrue(gaps.isEmpty());
    }
    @Test public void everyEpisodeOnlyOnce()throws Exception{
        new ShowAudit(this,this).run(true);
        assertEquals(Arrays.asList("k/new/8","j/one/1","z/one/1","k/new/2","k/new/1","k/old/1"),tried);
    }
    @Test public void handlesRepeatingPages()throws Exception{
        repeat=true;new ShowAudit(this,this).run(true);
        assertTrue(gaps.contains("REPEATED_PAGE"));assertTrue(gaps.contains("INCOMPLETE_LIST"));
        assertEquals(5,tried.size());
    }
    @Test(expected=InterruptedException.class) public void stopIsRespected()throws Exception{
        cancel=true;new ShowAudit(this,this).run(true);
    }
    @Test public void singleShowsAndFlatEpisodeLists()throws Exception{
        ShowAudit.Feed feed=new ShowAudit.Feed(){
            public Map<String,String> categories(){return Collections.singletonMap("yes","Tamil TV Shows");}
            public ShowPage load(String cat,String parent,String season,int n)throws Exception{
                if("0".equals(parent))return page(5,item("series","A series"),
                    new ShowItem(new JSONObject().put("id","single").put("name","E01 Holiday special").put("cmd","opaque")),
                    new ShowItem(new JSONObject().put("id","film").put("name","Movie title").put("cmd","opaque")),
                    new ShowItem(new JSONObject().put("id","film2").put("name","Movie two").put("is_series","0")),
                    item("other","Game show Telugu"));
                return page(2,new ShowItem(new JSONObject().put("id","early").put("name","S9E11").put("cmd","opaque")),
                    new ShowItem(new JSONObject().put("id","new").put("name","S10E01").put("cmd","opaque")));
            }
        };
        new ShowAudit(feed,this).run(true);
        assertEquals(Arrays.asList("series/0/new","single/0/single","series/0/early"),tried);
    }
    @Test public void captionWinsOverGenericSeasonNumber()throws Exception{
        ShowItem ep=new ShowItem(new JSONObject().put("season_number","12").put("name","S12 E08"));
        assertEquals(8,ShowAudit.ordinal(ep,false));assertEquals(12,ShowAudit.ordinal(ep,true));
    }
    @Test public void filtersMixedCategories(){
        assertTrue(ShowAudit.tvShows("TAMIL | TV SHOWS"));assertFalse(ShowAudit.tvShows("Movies"));
        assertFalse(ShowAudit.tvShows("Tamil TV Serials"));assertFalse(ShowAudit.tvShows("English TV Shows"));
        assertFalse(ShowAudit.tvShows("Tamil | Sports | Shows"));assertFalse(ShowAudit.tvShows("TAMIL WEB SERIES"));
        assertFalse(ShowAudit.tvShows("Hotstar | Tamil Series"));
    }
    @Test public void mismatchIsNeverAPlaybackPass()throws Exception{
        ShowItem other=new ShowItem(new JSONObject().put("id","file-key").put("cmd","opaque-value").put("name","E5"));
        PortalClient.EpisodeLookupFailure e=new PortalClient.EpisodeLookupFailure("show","season",item("episode-key","E5"),Arrays.asList(other),0);
        assertEquals("EPISODE_ID_MISMATCH",e.reason);assertTrue(e.nameMatches);assertEquals(1,e.commands);
        assertEquals("NO_EPISODE_ROWS",new PortalClient.EpisodeLookupFailure("show","season",item("id","E1"),Collections.emptyList(),0).reason);
        ShowReport.Result r=new ShowReport.Result("playback","PLAYED");
        r.advanced=2000;assertFalse(r.passed());r.frame=true;r.advanced=0;assertFalse(r.passed());r.advanced=1700;assertTrue(r.passed());
    }
    @Test public void persistenceRedactionAndResume()throws Exception{
        File path=File.createTempFile("shows-qa-progress",".log");
        try{
            ShowReport r=new ShowReport(path,false);
            r.add("private_identity","=formula","https://example.invalid/path","00:11:22:33:44:55",new ShowReport.Result("resolve","EPISODE_ID_MISMATCH"));
            r.add("retry","test","season","episode",new ShowReport.Result("resolve","RATE_LIMIT"));
            ShowReport restored=new ShowReport(path,true);
            assertTrue(restored.has("private_identity"));assertFalse(restored.has("retry"));
            assertEquals(1,restored.failed);assertEquals(0,restored.passed);
            ByteArrayOutputStream out=new ByteArrayOutputStream();ShowReport.export(path,out);String csv=out.toString("UTF-8");
            assertTrue(csv.contains("'=formula"));assertFalse(csv.contains("private_identity"));assertFalse(csv.contains("example.invalid"));assertFalse(csv.contains("00:11"));
            assertFalse(csv.contains(ShowReport.hash("private_identity")));
            for(String row:csv.split("\\r\\n"))assertEquals(25,row.split(",",-1).length);
        }finally{path.delete();}
    }
}
