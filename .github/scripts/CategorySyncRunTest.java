package com.jb.streampro;
import android.app.Dialog;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.io.*;
import java.util.*;
import java.lang.reflect.*;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class CategorySyncRunTest {
    static class Fixture extends PortalClient {
        int roots;
        Fixture() throws Exception {super("https://fixture.invalid/","02:00:00:00:00:01");}
        @Override Object call(String type,String action,String extra)throws Exception{
            switch(action){
                case "handshake":return new JSONObject().put("token","fixture");
                case "get_profile":return new JSONObject();
                case "get_genres":return new JSONArray("[{id:'1',title:'Tamil'}]");
                case "get_all_channels":return new JSONArray("[{id:'1',name:'SUN TV HD IN',tv_genre_id:'1',cmd:'fixture'},{id:'2925',name:'COLORS TAM HD IN',tv_genre_id:'1',cmd:'fixture'}]");
                case "get_categories":return new JSONArray("[{id:'28',title:'TAMIL TV SHOWS'},{id:'12',title:'Tamil Movies'},{id:'8',title:'English Sports'}]");
                case "get_ordered_list":
                    if(!extra.contains("&movie_id=0&season_id=0&"))throw new IOException();
                    roots++;
                    return new JSONObject().put("total_items",2).put("data",new JSONArray("[{id:'101',name:'Super Singer',is_series:1,category_id:'28'},{id:'102',name:'Bigg Boss Tamil',is_series:1,category_id:'28'}]"));
                default:throw new IOException();
            }
        }
    }
    static Field field(String name)throws Exception{Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f;}
    static void call(MainActivity a,String name,Class<?> type,Object arg)throws Exception{
        Method m=MainActivity.class.getDeclaredMethod(name,type);m.setAccessible(true);m.invoke(a,arg);
    }
    @Test public void runQuickSync()throws Exception{
        File dir=InstrumentationRegistry.getInstrumentation().getTargetContext().getFilesDir();
        File input=new File(dir,"qa-input");
        boolean live=input.isFile();
        try(PrintWriter report=new PrintWriter(new File(dir,"sync-counts.txt"))){
            report.println(live?"source=provider":"source=fixture");report.flush();
            PortalClient client;
            if(live){
                try(BufferedReader r=new BufferedReader(new FileReader(input))){
                    String url=r.readLine(),mac=r.readLine();
                    if(!"http://new.gprod.co/stalker_portal/server/load.php".equals(url))throw new IOException();
                    client=new PortalClient(url,mac,new File(dir,"qa-cache"));
                }finally{input.delete();}
            }else client=new Fixture();
            try{client.connectShowsOnly(stage->{report.println(stage.contains("profile")?"stage=profile":"stage=handshake");report.flush();});}catch(Exception e){report.println("session_failed_http="+client.lastHttpStatus+" type="+e.getClass().getSimpleName());throw new AssertionError();}
            report.println("session=connected");report.flush();
            try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
                scenario.onActivity(a->{try{
                    Object intro=field("welcomeIntro").get(a);if(intro instanceof Dialog)((Dialog)intro).dismiss();
                    field("client").set(a,client);field("favouriteScope").set(a,"qa-local");
                    call(a,"showPage",String.class,"Catalogue Sync");
                    call(a,"syncCatalogue",boolean.class,true);
                }catch(Exception e){throw new AssertionError(e);}});
                boolean[] done={false};
                for(int i=0;i<1200&&!done[0];i++){
                    Thread.sleep(250);
                    scenario.onActivity(a->{try{
                        if(field("syncInFlight").getBoolean(a)||field("directoryPending").getBoolean(a))return;
                        done[0]=true;
                        List<?> channels=(List<?>)field("channels").get(a);
                        Map<?,?> folders=(Map<?,?>)field("organizedVod").get(a);
                        AutoCatalogue index=(AutoCatalogue)field("readyDirectory").get(a);
                        report.println("channels="+channels.size()+" vod_folders="+Math.max(0,folders.size()-1));
                        report.println("partial="+field("directoryPartial").getBoolean(a)+" deep_scan="+(field("deepCatalogue").get(a)!=null));
                        assertFalse(channels.isEmpty());assertTrue(folders.size()>1);
                        assertNotNull(index);assertTrue(index.usable());assertNull(field("deepCatalogue").get(a));
                        report.println("root_pages="+index.pages+" shortcuts="+index.entries.size());
                        int sports=0,other=0,serials=0,shows=0,sportFolders=0,movieFolders=0;
                        for(Object obj:channels){
                            PortalClient.Channel c=(PortalClient.Channel)obj;
                            if(TamilPackages.liveSport(c,client.genres.getOrDefault(c.genre,"")))sports++;
                            if(OtherChannels.moved(OtherChannels.token(c.id,c.name),Collections.emptySet()))other++;
                        }
                        for(AutoCatalogue.Entry entry:index.entries.values()){
                            if(entry.route.startsWith("Serials/"))serials++;
                            if(entry.route.startsWith("Shows/"))shows++;
                        }
                        for(Object obj:folders.values()){
                            String label=String.valueOf(obj);
                            if(SportsIndex.folder(label))sportFolders++;
                            else if(AuditRouting.movieGroupMatches(label,"tamil"))movieFolders++;
                        }
                        report.println("live_sports="+sports+" other_channels="+other+" movie_folders="+movieFolders+" sports_folders="+sportFolders);
                        report.println("shows="+shows+" serials="+serials+" duplicate_listings="+index.duplicates);
                        if(!live){assertEquals(2,channels.size());assertEquals(4,folders.size());assertEquals(2,index.entries.size());assertEquals(1,((Fixture)client).roots);}
                    }catch(Exception e){throw new AssertionError(e);}});
                }
                assertTrue(done[0]);report.println("sync=completed");
            }
        }
    }
}
