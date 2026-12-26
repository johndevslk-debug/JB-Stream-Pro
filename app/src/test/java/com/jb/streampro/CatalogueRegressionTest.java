package com.jb.streampro;
import java.util.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class CatalogueRegressionTest {
    static PortalClient.Channel channel(String n,String id,String language){return new PortalClient.Channel(n,"provider-command",id,"genre",language);}
    static PortalClient.ShowItem row(String id,String title,boolean series)throws Exception{
        return new PortalClient.ShowItem(new JSONObject().put("id",id).put("name",title).put("is_series",series?1:0).put("cmd",""));
    }
    static PortalClient.ShowPage page(String key,int total,PortalClient.ShowItem... items){return new PortalClient.ShowPage(Arrays.asList(items),total,items.length,-1,key);}
    @Test public void sportsOrderAndFilmExclusions(){
        PortalClient.Channel tamil=channel("Star Sports Tamil","1","Tamil"),cricket=channel("Willow Cricket","2","English"),
            football=channel("Football HD","3","English"),other=channel("Tennis","4","English"),
            movie=channel("HBO MAX Sports Movies","5","English"),netflix=channel("Netflix Sport Movies","6","Tamil");
        assertEquals(0,TamilPackages.sportPriority(tamil,"Sports"));
        assertEquals(1,TamilPackages.sportPriority(cricket,"English Sports"));
        assertEquals(2,TamilPackages.sportPriority(football,"English Sports"));
        assertEquals(3,TamilPackages.sportPriority(other,"English Sports"));
        assertFalse(TamilPackages.matches("sports",movie,"English Sports"));
        assertFalse(TamilPackages.matches("sports",netflix,"Tamil Sports"));
        assertTrue(TamilPackages.permittedSport(movie.name,"English Sports Movies",movie.language));
        PortalClient.Channel alt=channel("Star Sports Tamil","88","Tamil");
        assertTrue(TamilPackages.matches("sports",alt,"Sports"));
        assertNotEquals(tamil.id,alt.id);
    }
    @Test public void walksOriginalHierarchyAndLatePages()throws Exception{
        Map<String,String> folders=new LinkedHashMap<>();folders.put("7","Tamil TV Shows");folders.put("9","Tamil Movies");
        DeepCatalogue scan=new DeepCatalogue(folders);
        List<String> requests=new ArrayList<>();
        while(!scan.done()){
            DeepCatalogue.Cursor c=scan.queue.peek();
            String key=c.folder+"/"+c.parent+"/"+c.season+"/"+c.page;requests.add(key);
            if(key.equals("7/0/0/1"))scan.accept(c,page("root1",2,row("123","Super Singer",true)));
            else if(key.equals("7/0/0/2"))scan.accept(c,page("root2",2,row("987","New Show",false)));
            else if(key.equals("7/123/0/1"))scan.accept(c,page("season",1,row("77","Season 1",true)));
            else if(key.equals("7/123/77/1"))scan.accept(c,page("ep1",2,row("900","Episode 1",false)));
            else if(key.equals("7/123/77/2"))scan.accept(c,page("ep2",2,row("901","Episode 2",false)));
            else if(key.equals("9/0/0/1"))scan.accept(c,page("movies",1,row("5","Movie",false)));
            else fail("Unexpected provider path "+key);
        }
        assertTrue(scan.complete());assertEquals(3,scan.roots);assertEquals(1,scan.seasons);assertEquals(2,scan.episodes);assertEquals(6,requests.size());
    }
    @Test public void failuresAndRepeatedPagesAreNotComplete()throws Exception{
        DeepCatalogue scan=new DeepCatalogue(Collections.singletonMap("7","Tamil TV Shows"));
        DeepCatalogue.Cursor c=scan.queue.peek();PortalClient.ShowPage first=page("same",5,row("1","Title",false));
        scan.accept(c,first);scan.accept(c,first);assertFalse(scan.complete());assertTrue(scan.done());
        DeepCatalogue failure=new DeepCatalogue(Collections.singletonMap("7","Tamil TV Shows"));
        failure.requestFailed();failure.requestFailed();assertFalse(failure.done());failure.requestFailed();assertTrue(failure.done());assertFalse(failure.complete());
        Map<String,String> two=new LinkedHashMap<>();two.put("7","Tamil TV Shows");two.put("8","Tamil Serials");
        DeepCatalogue partial=new DeepCatalogue(two);
        partial.requestFailed();partial.requestFailed();partial.requestFailed();
        assertFalse(partial.done());assertEquals("8",partial.queue.peek().folder);
    }
}
