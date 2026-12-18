package com.jb.streampro;

import java.util.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class CategoryAuditTest {
    static JSONObject item(String key,String title)throws Exception{
        return new JSONObject().put("id",key).put("name",title).put("language","Tamil");
    }
    static JSONArray set(JSONObject... rows){JSONArray a=new JSONArray();for(JSONObject row:rows)a.put(row);return a;}
    static JSONObject page1(JSONObject... rows)throws Exception{
        return new JSONObject().put("data",set(rows)).put("total_items",rows.length).put("last_page",1);
    }
    static class TestFeed implements CategoryAudit.Feed{
        Map<String,Object> answers=new HashMap<>();
        List<String> requested=new ArrayList<>();
        JSONArray cats=new JSONArray();
        Object cache;int status;
        public Object genres()throws Exception{return set(item("9","Tamil"));}
        public Object live()throws Exception{return set(item("900","Sun TV").put("cmd","PRIVATE_LIVE_COMMAND").put("tv_genre_id","9"));}
        public Object folders(){return cats;}
        public Object savedFolders(){return null;}
        public Object page(String cat,String parent,String season,int page)throws Exception{
            String k=cat+"."+parent+"."+season+"."+page;
            requested.add(k);if(status>0)throw new java.io.IOException();
            return answers.getOrDefault(k,page1());
        }
        public Object saved(String c,String p,String s,int n){return cache;}
        public int http(){return status;}
    }
    CategoryAudit.PlayerView view=new CategoryAudit.PlayerView();
    TestFeed feed=new TestFeed();
    CategoryAudit.Control control=new CategoryAudit.Control(){
        public boolean running(){return true;}
        public void progress(String v){}
    };
    public CategoryAuditTest(){
        view.tiles.movies.add("latest");view.tiles.shows.add("singing");
        view.tiles.shows.add("dance");view.tiles.serials.add("sun");
        view.tiles.sports.add("sports_vods");view.live.put("900",1);
    }
    CategoryAudit.Result run(JSONObject prev,boolean labels)throws Exception{
        return new CategoryAudit(feed,view,prev,control,labels,96,0).run();
    }
    @Test public void movieArrayDoesNotProduceSeasons()throws Exception{
        feed.cats=set(item("10","Tamil movies | Latest"),item("11","Tamil TV Shows"));
        feed.answers.put("10.0.0.1",page1(item("24","Solo").put("series",new JSONArray()).put("is_series","0")));
        feed.answers.put("11.0.0.1",page1(item("56","Super Singer Junior").put("is_series","1")));
        feed.answers.put("11.56.0.1",page1(item("52","Season 2").put("movie_id","56")));
        feed.answers.put("11.56.52.1",page1(item("51","Episode 3").put("season_id","52").put("movie_id","56")));
        CategoryAudit.Result res=run(null,false);
        assertEquals(Arrays.asList("11.0.0.1","10.0.0.1","11.56.0.1","11.56.52.1"),feed.requested);
        assertEquals(1,res.remote.getJSONObject("counts").getInt("episode_rows"));
        assertEquals(1,res.remote.getJSONObject("tile_occurrences").getInt("Shows/singing"));
        assertEquals(1,res.remote.getJSONObject("tile_occurrences").getInt("Movies/latest"));
        assertEquals(4,res.remote.getJSONObject("counts").getInt("uncached_pages"));
        assertEquals(0,res.remote.getJSONObject("counts").getInt("cache_missing"));
    }
    @Test public void ambiguousShowAndEmptyTileAreReviewable()throws Exception{
        feed.cats=set(item("a","Tamil TV Shows"));
        feed.answers.put("a.0.0.1",page1(item("99","Singing Dance").put("is_series",0),
            item("100","Unlabelled mystery").put("is_series",0)));
        CategoryAudit.Result res=run(null,true);
        assertEquals(1,res.remote.getJSONObject("reasons").getInt("ambiguous_show_tiles"));
        assertEquals(1,res.remote.getJSONObject("counts").getInt("unmapped"));
        assertTrue(res.remote.toString().contains("Unlabelled mystery"));
    }
    @Test public void sharedIdsAreDifferentFromConflicts()throws Exception{
        feed.cats=set(item("4","Tamil web series"),item("5","Prime Tamil series"),item("6","Tamil Movies Latest"));
        for(String c:new String[]{"4","5"})feed.answers.put(c+".0.0.1",page1(item("77","One").put("is_series",0),item("78","Two").put("is_series",0)));
        feed.answers.put("6.0.0.1",page1(item("78","Two")));
        JSONObject counts=run(null,false).remote.getJSONObject("counts");
        assertEquals(2,counts.getInt("distinct_root_ids"));assertEquals(2,counts.getInt("shared_source_ids"));
        assertEquals(1,counts.getInt("cross_type_ids"));
    }
    @Test public void noPrivateFieldsOrRawIds()throws Exception{
        feed.cats=set(item("45","Tamil TV Shows"));
        feed.answers.put("45.0.0.1",page1(item("ID_UNIQUE","Mystery film").put("cmd","PRIVATE_STREAM").put("logo","PRIVATE_POSTER"),
            item("hide","https://private.invalid/link?secret=KEEP_OUT").put("is_series",0)));
        CategoryAudit.Result res=run(null,false);
        assertFalse(res.remote.toString().contains("ID_UNIQUE"));assertFalse(res.remote.toString().contains("Mystery film"));
        for(String value:new String[]{"PRIVATE_STREAM","PRIVATE_LIVE_COMMAND","PRIVATE_POSTER","KEEP_OUT"}){
            assertFalse(res.local.toString().contains(value));assertFalse(res.remote.toString().contains(value));
        }
        assertEquals("",CategoryAudit.clean("MAC 00:11:22:33:44:55"));
        assertEquals("",CategoryAudit.clean("Bearer credential"));
        assertEquals("",CategoryAudit.clean("x@example.com"));
    }
    @Test public void actualCardAndParentEvidence()throws Exception{
        feed.cats=set(item("6","Tamil TV Shows"));
        feed.answers.put("6.0.0.1",page1(item("10","Sun Singer").put("is_series",1)));
        feed.answers.put("6.10.0.1",page1(item("8","Season 1").put("movie_id","999")));
        view.cards.put("10",Collections.singleton("Shows/dance"));
        JSONObject c=run(null,false).remote.getJSONObject("counts");
        assertEquals(1,c.getInt("card_routes_to_review"));assertEquals(1,c.getInt("parent_conflicts"));
        assertEquals(2,feed.requested.size());
    }
    @Test public void changesTrackedWithoutDeletingMissingRows()throws Exception{
        feed.cats=set(item("10","Tamil Movies Latest"));
        feed.answers.put("10.0.0.1",page1(item("778","Original")));
        CategoryAudit.Result first=run(null,false);
        feed.answers.clear();
        CategoryAudit.Result empty=run(first.state,false);
        assertEquals(first.state.getJSONObject("history").length(),empty.state.getJSONObject("history").length());
        feed.answers.put("10.0.0.1",page1(item("778","Changed")));
        CategoryAudit.Result changed=run(empty.state,false);
        assertEquals(1,changed.remote.getJSONObject("counts").getInt("changed_paths"));
        assertEquals(3,changed.remote.getJSONArray("trend").length());
        assertEquals(1,first.state.getInt("runs"));
    }
    @Test public void headRefreshAndResume()throws Exception{
        feed.cats=set(item("10","Tamil Movies Latest"));
        for(int i=1;i<5;i++)feed.answers.put("10.0.0."+i,set(item(""+i,"Title "+i)));
        CategoryAudit.Result first=new CategoryAudit(feed,view,null,control,false,2,0).run();
        feed.requested.clear();
        new CategoryAudit(feed,view,first.state,control,false,2,0).run();
        assertEquals(Arrays.asList("10.0.0.1","10.0.0.3"),feed.requested);
    }
    @Test public void repeatedPageIsNotCompleteness()throws Exception{
        feed.cats=set(item("10","Tamil Movies Latest"));
        feed.answers.put("10.0.0.1",set(item("99","Title")));
        feed.answers.put("10.0.0.2",set(item("99","Title")));
        CategoryAudit.Result r=run(null,false);
        assertEquals(1,r.remote.getJSONObject("counts").getInt("repeat_pages"));
        assertEquals("SAMPLE_ONLY",r.remote.getString("scope"));
    }
    @Test public void cachedMismatchSeparateFromNotCached()throws Exception{
        feed.cats=set(item("10","Tamil Movies Latest"));feed.answers.put("10.0.0.1",page1(item("42","A")));
        feed.cache=page1(item("43","B"));
        JSONObject c=run(null,false).remote.getJSONObject("counts");
        assertEquals(1,c.getInt("cache_missing"));assertEquals(1,c.getInt("cache_extra"));assertEquals(0,c.getInt("uncached_pages"));
    }
    @Test public void throttlingStopsFurtherRequests()throws Exception{
        feed.cats=set(item("10","Tamil Movies Latest"),item("11","Tamil TV Shows"));feed.status=429;
        assertTrue(run(null,false).remote.getJSONObject("counts").getBoolean("stopped_on_error"));
        assertEquals(1,feed.requested.size());
    }
    @Test(expected=InterruptedException.class) public void cancelledBeforeContact()throws Exception{
        control=new CategoryAudit.Control(){public boolean running(){return false;}public void progress(String v){}};
        run(null,false);
    }
    @Test public void onlyOneNarrowSessionMode(){
        PlayerLabBridgeService.Slot s=new PlayerLabBridgeService.Slot("test",1,true,true,false,0L);
        assertTrue(PlayerLabBridgeService.allowed(s,"START_CATEGORY_AUDIT"));
        assertTrue(PlayerLabBridgeService.allowed(s,"END_SESSION"));
        for(String cmd:PlayerLabBridgeService.COMMANDS)if(!cmd.equals("END_SESSION"))assertFalse(PlayerLabBridgeService.allowed(s,cmd));
        assertFalse(PlayerLabBridgeService.allowed(s,"START_CHANNEL_AUDIT"));
        assertFalse(PlayerLabBridgeService.allowed(s,"START_CATEGORY_AUDIT https://example.invalid"));
        assertFalse(PlayerLabBridgeService.allowed(new PlayerLabBridgeService.Slot("test",1,false,false,false,0L),"START_CATEGORY_AUDIT"));
    }

    @Test public void knownTitleAndWeakGenreAreRecordedSeparately()throws Exception{
        view.tiles.shows.add("comedy");
        feed.cats=set(item("5","Tamil TV Shows"));
        feed.answers.put("5.0.0.1",page1(item("123","Super Singer Junior (Tamil)").put("genres_str","Comedy").put("is_series","1")));
        CategoryAudit.Result first=run(null,false);
        assertEquals(1,first.remote.getJSONObject("reasons").getInt("genre_adds_tile"));
        JSONObject row=first.local.getJSONArray("items").getJSONObject(1);
        assertEquals("Shows/comedy",row.getJSONArray("genre_only").getString(0));
        view.expected.put(row.getString("ref"),"Shows/singing");
        CategoryAudit.Result second=run(first.state,false);
        assertEquals(1,second.remote.getJSONObject("counts").getInt("extra_routes"));
        assertEquals(0,second.remote.getJSONObject("counts").getInt("different_expectations"));
        assertFalse(second.remote.toString().contains("Singer Junior"));
        feed.answers.put("5.0.0.1",page1(item("123","Super Singer Junior (Tamil)").put("is_series","1")));
        CategoryAudit.Result third=run(second.state,false);
        assertEquals(1,third.remote.getJSONObject("counts").getInt("matching_expectations"));
        feed.answers.clear();
        JSONObject n=run(third.state,false).remote.getJSONObject("counts");
        assertEquals(1,n.getInt("unseen_expectations"));assertEquals(0,n.getInt("different_expectations"));
    }
    @Test public void languageFilterIsNotReportedAsAnUnclassifiedTamilProgramme()throws Exception{
        feed.cats=set(item("9","Tamil TV Shows"));
        feed.answers.put("9.0.0.1",page1(item("87","Super Singer Telugu").put("language","Telugu").put("is_series",1)));
        JSONObject counts=run(null,false).remote.getJSONObject("counts");
        assertEquals(1,counts.getInt("language_filtered"));assertEquals(0,counts.getInt("no_tile"));
    }
    @Test public void expectedDestinationIsComparedButNeverApplied()throws Exception{
        feed.cats=set(item("45","Tamil TV Shows"));feed.answers.put("45.0.0.1",page1(item("42","Jodi").put("is_series",1)));
        CategoryAudit.Result first=run(null,false);
        view.expected.put(first.local.getJSONArray("items").getJSONObject(1).getString("ref"),"Shows/singing");
        CategoryAudit.Result second=run(first.state,false);
        assertEquals(1,second.remote.getJSONObject("counts").getInt("different_expectations"));
        assertEquals(1,second.remote.getJSONObject("tile_occurrences").getInt("Shows/dance"));
        assertFalse(second.remote.getJSONObject("tile_occurrences").has("Shows/singing"));
    }
}
