package com.jb.streampro;
import org.junit.Test;
import java.util.*;
import org.json.*;
import static org.junit.Assert.*;

public class ShortcutDirectoryTest {
    private String route(String label,String title){
        return ShortcutDirectory.route(label,"42",title,Collections.emptyMap());
    }
    private PortalClient.ShowItem row(String title,String genre)throws Exception {
        return new PortalClient.ShowItem(new JSONObject().put("name",title).put("id","736").put("genres_str",genre).put("is_series","1"));
    }
    @Test public void correctSingingShortcutDespiteMetadata()throws Exception {
        PortalClient.ShowItem item=row("Super Singer Junior (Tamil)","Comedy");
        assertEquals("Shows/singing",AuditRouting.shortcut("TAMIL TV SHOWS",item,Collections.emptyMap()));
        assertEquals("736",item.id);
        assertEquals("Comedy",item.metadata.genre);
        assertEquals("Shows/singing",route("Tamil TV Shows","Sun Singer"));
        assertEquals("Shows/singing",route("Tamil TV Shows","Sa Re Ga Ma Pa 2026"));
    }
    @Test public void avoidGenericGenreAndGameTitleFalsePositives()throws Exception{
        assertEquals(ShortcutDirectory.WEB,route("Tamil web series","Game of Thrones"));
        assertEquals(ShortcutDirectory.WEB,route("Hotstar | Tamil Series","Game of Thrones"));
        assertEquals(ShortcutDirectory.REVIEW,route("Tamil TV Shows","The Game"));
        assertEquals(ShortcutDirectory.REVIEW,route("Tamil TV Shows","Diary of a Serial Killer"));
        assertEquals("Shows/game",route("Tamil TV Shows","Start Music"));
        assertEquals("Shows/cooking",AuditRouting.shortcut("Tamil TV Shows",row("Cooku With Comali","Comedy"),Collections.emptyMap()));
    }
    @Test public void stableShortcutDoesNotDependOnPositionOrEpisode() {
        String id="42",title="Series A";
        Map<String,String> local=new HashMap<>();local.put(ShortcutDirectory.itemKey(id,title),"Serials/vijay");
        for(String label:Arrays.asList("Tamil TV Shows","Prime Tamil Series","Tamil Web Series")){
            assertEquals("Serials/vijay",ShortcutDirectory.route(label,id,title,local));
        }
        assertEquals(ShortcutDirectory.REVIEW,ShortcutDirectory.route("Tamil TV Shows","42","Different title",local));
        assertEquals(ShortcutDirectory.REVIEW,ShortcutDirectory.route("Tamil TV Shows","98",title,local));
        assertEquals(ShortcutDirectory.REVIEW,ShortcutDirectory.route("Tamil TV Shows","",title,local));
        assertEquals(ShortcutDirectory.REVIEW,ShortcutDirectory.route("Tamil TV Shows","42",title,Collections.emptyMap()));
    }
    @Test public void pinRemovalNeverEditsOriginalMap(){
        Map<String,String> server=new LinkedHashMap<>();
        server.put("28","Tamil TV Shows");server.put("29","Tamil Web Series");
        Map<String,String> copy=new LinkedHashMap<>(server),links=new HashMap<>();
        links.put(ShortcutDirectory.folderKey("29",server.get("29")),"pinned");
        assertEquals(Collections.singleton("29"),ShortcutDirectory.pinned(server,links).keySet());
        assertTrue(ShortcutDirectory.pinned(Collections.emptyMap(),links).isEmpty());
        assertEquals(1,links.size());
        assertTrue(ShortcutDirectory.pinned(Collections.singletonMap("29","New source"),links).isEmpty());
        links.clear();assertTrue(ShortcutDirectory.pinned(server,links).isEmpty());
        assertEquals(copy,server);
    }
    @Test public void avoidCrossLanguageAndWrongNetwork()throws Exception {
        assertEquals("",AuditRouting.shortcut("Tamil TV Shows",row("Super Singer Telugu","Reality"),Collections.emptyMap()));
        assertEquals("Serials/sun",route("Tamil Sun TV Serials","Example"));
        assertEquals("Serials/other",route("Tamil Serials","Example"));
        assertEquals("Shows/dance",route("Tamil TV Shows","Bigg Boss Jodigal"));
        assertEquals(ShortcutDirectory.REVIEW,route("Tamil TV Shows","Unknown Show"));
    }
    @Test public void onlyCoalesceSameSourceIdentity(){
        assertEquals(ShortcutDirectory.identify("28","42","Title"),ShortcutDirectory.identify("29","42","Title"));
        assertNotEquals(ShortcutDirectory.identify("28","42","Title"),ShortcutDirectory.identify("29","42","New title"));
        assertNotEquals(ShortcutDirectory.identify("28","","Title"),ShortcutDirectory.identify("29","","Title"));
    }
    @Test public void realShortcutProjectionIsAuditable()throws Exception {
        CategoryAuditTest fixture=new CategoryAuditTest();
        fixture.view.shortcuts=new HashMap<>();
        fixture.feed.cats=CategoryAuditTest.set(CategoryAuditTest.item("a","Tamil TV Shows"),CategoryAuditTest.item("b","Tamil web series"));
        fixture.feed.answers.put("a.0.0.1",CategoryAuditTest.page1(CategoryAuditTest.item("25","Super Singer Junior").put("is_series",1).put("genres_str","Comedy"),
            CategoryAuditTest.item("42","Example").put("is_series",1)));
        fixture.feed.answers.put("b.0.0.1",CategoryAuditTest.page1(CategoryAuditTest.item("42","Example").put("is_series",1)));
        CategoryAudit.Result r=fixture.run(null,false);
        assertEquals(1,r.remote.getJSONObject("tile_occurrences").getInt("Shows/singing"));
        assertFalse(r.remote.getJSONObject("tile_occurrences").has("Shows/comedy"));
        assertEquals(1,r.remote.getJSONObject("counts").getInt("shortcut_conflicts"));
        assertEquals(1,r.remote.getJSONObject("counts").getInt("needs_review"));
        fixture.view.shortcuts.put(ShortcutDirectory.itemKey("42","Example"),"Shows/web_series");
        assertEquals(0,fixture.run(r.state,false).remote.getJSONObject("counts").optInt("shortcut_conflicts"));
    }
}
