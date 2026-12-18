package com.jb.streampro;
import org.junit.Test;
import java.util.*;
import org.json.*;
import static org.junit.Assert.*;

public class ShortcutDirectoryTest {
    static final String TV="Tamil TV Shows",WEB="Tamil Web Series";
    static PortalClient.ShowItem row(String id,String title,String genre,String folder,String year)throws Exception{
        return new PortalClient.ShowItem(new JSONObject().put("name",title).put("id",id).put("genres_str",genre)
            .put("category_id",folder).put("year",year).put("is_series","1"));
    }
    static String route(String label,String title)throws Exception{
        return AuditRouting.shortcut(label,row("42",title,"","1",""),Collections.emptyMap());
    }
    static PortalClient.ShowPage page(String tag,int total,PortalClient.ShowItem... rows){
        return new PortalClient.ShowPage(Arrays.asList(rows),total,rows.length,-1,tag);
    }
    @Test public void singingOverridesWrongGenreWithoutProviderEdits()throws Exception{
        PortalClient.ShowItem item=row("736","Super Singer Junior (Tamil)","Comedy","5","2021");
        assertEquals("Shows/singing",AuditRouting.shortcut(TV,item,Collections.emptyMap()));
        assertEquals("736",item.id);assertEquals("Comedy",item.metadata.genre);
        assertEquals("Shows/singing",route(TV,"Sun Singer"));
        assertEquals("Shows/singing",route(TV,"Sa Re Ga Ma Pa 2026"));
        assertEquals("Shows/singing",route(TV,"சூப்பர் சிங்கர்"));
    }
    @Test public void conservativeAutomaticFormats()throws Exception{
        assertEquals(ShortcutDirectory.WEB,route("Hotstar | Tamil Series","Game of Thrones"));
        assertEquals(ShortcutDirectory.GENERAL,route(TV,"The Game"));
        assertEquals(ShortcutDirectory.GENERAL,route(TV,"Diary of a Serial Killer"));
        assertEquals("Shows/game",route(TV,"Start Music"));
        assertEquals("Shows/dance",route(TV,"Bigg Boss Jodigal"));
        assertEquals("Shows/reality",route(TV,"Bigg Boss Tamil"));
        assertEquals("Shows/cooking",route(TV,"Cooku With Comali"));
        assertEquals("Shows/specials",route(TV,"Pongal Specials"));
    }
    @Test public void categoryHintsRequireApplicableScopeAndYear()throws Exception{
        assertEquals("Serials/vijay",AuditRouting.shortcut(TV,row("7","Siragadikka Aasai","","4","2023"),Collections.emptyMap()));
        assertEquals("Serials/sun",AuditRouting.shortcut(TV,row("7","Lakshmi","","4","2024"),Collections.emptyMap()));
        assertEquals(ShortcutDirectory.GENERAL,AuditRouting.shortcut(TV,row("7","Lakshmi","","4","1994"),Collections.emptyMap()));
        assertEquals(ShortcutDirectory.WEB,AuditRouting.shortcut(WEB,row("7","Lakshmi","","4","2024"),Collections.emptyMap()));
        assertEquals("Serials/zee",route("Zee Tamil Serials","Emerging story"));
        assertEquals("Serials/other",route("Tamil Serials","Unspecified"));
        assertEquals("Serials/sun",route("Tamil Sun TV Serials","Example"));
    }
    @Test public void newShowsCanUseDescriptionWithoutAnyDictionary()throws Exception{
        JSONObject o=new JSONObject().put("id","990").put("name","New studio competition").put("is_series",1)
            .put("description","A new dance competition with six teams");
        assertEquals("Shows/dance",AuditRouting.shortcut(TV,new PortalClient.ShowItem(o),Collections.emptyMap()));
        o.put("description","").put("genres_str","Comedy");
        assertEquals(ShortcutDirectory.GENERAL,AuditRouting.shortcut(TV,new PortalClient.ShowItem(o),Collections.emptyMap()));
        o.put("is_series",0);
        assertEquals(ShortcutDirectory.SINGLE,AuditRouting.shortcut(TV,new PortalClient.ShowItem(o),Collections.emptyMap()));
    }
    @Test public void languageAndScopeBeforeNamedShow()throws Exception{
        assertEquals("",route(TV,"Super Singer Telugu"));
        assertEquals("",route(TV,"Super Singer - TEL"));
        assertEquals("",route("Tamil Movies","Super Singer"));
        assertEquals("",route("Hindi TV Shows","Super Singer"));
        assertEquals("",route("Tamil Sports","Super Singer"));
    }
    @Test public void noCrossTitleMerges(){
        assertEquals(ShortcutDirectory.identify("1","42","Title"),ShortcutDirectory.identify("2","42","Title"));
        assertNotEquals(ShortcutDirectory.identify("1","42","Title"),ShortcutDirectory.identify("2","42","New title"));
        assertNotEquals(ShortcutDirectory.identify("1","","Title"),ShortcutDirectory.identify("2","","Title"));
        assertNotEquals(ShortcutDirectory.identify("1","8","Title"),ShortcutDirectory.identify("1","42","Title"));
    }
    @Test public void folderOrderCannotMoveTitleOrChangePlaybackPath()throws Exception{
        for(boolean first:Arrays.asList(true,false)){
            LinkedHashMap<String,String> labels=new LinkedHashMap<>();
            if(first)labels.put("7",TV);labels.put("9",WEB);labels.put("7",TV);
            Map<String,String> original=new LinkedHashMap<>(labels);
            AutoCatalogue index=new AutoCatalogue(labels);
            PortalClient.ShowItem primary=row("18","Original","","7",""),copy=row("18","Original","","7","");
            while(!index.done()){
                AutoCatalogue.Cursor c=index.queue.peek();
                index.accept(c,page("one",1,c.id.equals("7")?primary:copy));
            }
            assertEquals(original,labels);assertEquals(1,index.entries.size());assertEquals(1,index.duplicates);
            assertTrue(index.group(ShortcutDirectory.WEB).isEmpty());
            AutoCatalogue.Entry found=index.group(ShortcutDirectory.GENERAL).get(0);
            assertSame(primary,found.item);assertEquals("7",found.folder);assertFalse(found.disputed);
        }
    }
    @Test public void unprovenFolderDisputeUsesOneGeneralLink()throws Exception{
        Map<String,String> labels=new LinkedHashMap<>();labels.put("1","Tamil Sun TV Serials");labels.put("2",WEB);
        AutoCatalogue index=new AutoCatalogue(labels);
        while(!index.done())index.accept(index.queue.peek(),page("1",1,row("8","Mixed","","","")));
        assertEquals(1,index.entries.size());assertTrue(index.group(ShortcutDirectory.GENERAL).get(0).disputed);
    }
    @Test public void allPagesIncludingLateArrivalsAndShortPages()throws Exception{
        AutoCatalogue index=new AutoCatalogue(Collections.singletonMap("10",TV));
        for(int i=0;i<42;i++){
            assertFalse(index.done());
            index.accept(index.queue.peek(),page("p"+i,42,row("k"+i,i==41?"Sun Singer":"Example "+i,"","10","")));
        }
        assertTrue(index.usable());assertEquals(42,index.entries.size());assertEquals("k41",index.group("Shows/singing").get(0).item.id);
    }
    @Test public void repeatOrPrematureEmptyPageDoesNotReplaceGoodData()throws Exception{
        for(boolean repeat:Arrays.asList(true,false)){
            AutoCatalogue index=new AutoCatalogue(Collections.singletonMap("7",TV));
            PortalClient.ShowPage first=page("p",7,row("20","Unknown","","7",""));
            index.accept(index.queue.peek(),first);
            index.accept(index.queue.peek(),repeat?first:page("end",7));
            assertTrue(index.done());assertFalse(index.usable());assertEquals(1,index.entries.size());
        }
    }
    @Test public void repeatedRefreshHandlesNewArrivalsAndRelabelling()throws Exception{
        Map<String,String> src=new LinkedHashMap<>();src.put("1",TV);src.put("2","Tamil Movies");
        AutoCatalogue old=new AutoCatalogue(src);
        old.accept(old.queue.peek(),page("old",1,row("1","New programme","","1","")));
        assertEquals(1,old.group(ShortcutDirectory.GENERAL).size());
        AutoCatalogue now=new AutoCatalogue(src);
        now.accept(now.queue.peek(),page("new",2,row("1","New programme","Talk show","1",""),row("2","Sa Re Ga Ma Pa","","1","")));
        assertEquals(1,now.group("Shows/talk").size());assertEquals(1,now.group("Shows/singing").size());
        assertEquals(1,old.entries.size());assertTrue(now.group(ShortcutDirectory.GENERAL).isEmpty());
        assertEquals(1,now.folders.size());
    }
    @Test public void auditUsesThePrimaryFolderWithoutTitleOverrides()throws Exception{
        CategoryAuditTest fixture=new CategoryAuditTest();fixture.view.automatic=true;
        fixture.feed.cats=CategoryAuditTest.set(CategoryAuditTest.item("a",TV),CategoryAuditTest.item("b",WEB));
        fixture.feed.answers.put("a.0.0.1",CategoryAuditTest.page1(CategoryAuditTest.item("25","Super Singer Junior").put("is_series",1).put("genres_str","Comedy"),
            CategoryAuditTest.item("42","Example").put("is_series",1).put("category_id","a")));
        fixture.feed.answers.put("b.0.0.1",CategoryAuditTest.page1(CategoryAuditTest.item("42","Example").put("is_series",1).put("category_id","a")));
        CategoryAudit.Result r=fixture.run(null,false);
        assertEquals(1,r.remote.getJSONObject("tile_occurrences").getInt("Shows/singing"));
        assertFalse(r.remote.getJSONObject("tile_occurrences").has("Shows/comedy"));
        assertEquals(0,r.remote.getJSONObject("counts").optInt("shortcut_conflicts"));
        assertEquals(2,r.remote.getJSONObject("counts").getInt("general_tv_rows"));
        assertFalse(r.remote.toString().contains("Super Singer Junior"));
    }
}
