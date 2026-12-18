package com.jb.streampro;

import android.net.Uri;
import android.os.SystemClock;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.lang.reflect.Field;
import java.util.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class CatalogueAccuracyTest {
    static final class Server implements AutoCloseable {
        final ServerSocket socket;
        final Thread thread;
        volatile int revision=1;
        volatile boolean unavailable=false;
        volatile boolean duplicate=false;
        volatile boolean omitExisting=false;
        volatile boolean closed=false;
        volatile int catalogueRequests=0;
        final String address;
        Server()throws Exception {
            socket=new ServerSocket(0,8,InetAddress.getByName("127.0.0.1"));
            address="http://127.0.0.1:"+socket.getLocalPort();
            thread=new Thread(this::serve,"catalogue-fixture");thread.start();
        }
        JSONObject rec(String id,String title)throws Exception{return new JSONObject().put("id",id).put("name",title).put("language","Tamil");}
        JSONObject channel(String id,String title)throws Exception{return rec(id,title).put("cmd","fixture-"+id).put("tv_genre_id","1");}
        JSONObject movie(String id,String title)throws Exception{return rec(id,title).put("cmd","fixture-"+id).put("is_series",0);}
        JSONObject series(String id,String title)throws Exception{return rec(id,title).put("is_series",1);}
        JSONObject episode(String id,String title)throws Exception{return rec(id,title).put("episode_id",id).put("is_episode",true);}
        Object response(Uri u)throws Exception{
            String action=u.getQueryParameter("action"),category=u.getQueryParameter("category"),show=u.getQueryParameter("movie_id"),season=u.getQueryParameter("season_id"),page=u.getQueryParameter("p");
            if("handshake".equals(action))return new JSONObject().put("token","test-token");
            if("get_profile".equals(action))return new JSONObject();
            catalogueRequests++;
            if("get_genres".equals(action))return new JSONArray().put(new JSONObject().put("id","1").put("title","Tamil TV"));
            if("get_all_channels".equals(action)){
                JSONArray a=new JSONArray();if(!omitExisting)a.put(channel("101","Sun TV"));if(revision>=2)a.put(channel("102","Vijay TV"));if(duplicate)a.put(channel("102","Vijay TV"));return a;
            }
            if("get_categories".equals(action)){
                JSONArray a=new JSONArray().put(new JSONObject().put("id","201").put("title","Tamil Movies")).put(new JSONObject().put("id","202").put("title","Tamil Shows"));
                if(revision>=2)a.put(new JSONObject().put("id","203").put("title","Tamil Serials")).put(new JSONObject().put("id","204").put("title","New Arrivals"));
                return a;
            }
            if("get_ordered_list".equals(action)){
                JSONArray a=new JSONArray();
                if("201".equals(category)){
                    if("1".equals(page)){a.put(movie("301","Tamil Movie A"));if(revision>=2)a.put(movie("302","Tamil Movie B"));}
                    if("2".equals(page)&&revision>=2)a.put(movie("303","Tamil Movie C"));
                }else if("202".equals(category)){
                    if("0".equals(show)){a.put(series("401","Tamil Show A"));if(revision>=2)a.put(series("402","Tamil Show B"));}
                    else if("401".equals(show)&&"0".equals(season)){a.put(series("501","Season 1"));if(revision>=2)a.put(series("502","Season 2"));}
                    else if("401".equals(show)&&"501".equals(season)){a.put(episode("601","S1 E1"));if(revision>=2)a.put(episode("602","S1 E2"));}
                    else if("401".equals(show)&&"502".equals(season)&&revision>=2)a.put(episode("603","S2 E1"));
                }
                return new JSONObject().put("data",a).put("total_items",a.length());
            }
            throw new IOException("unexpected fixture request");
        }
        void serve(){
            while(!closed)try(Socket p=socket.accept()){
                p.setSoTimeout(4000);BufferedReader rd=new BufferedReader(new InputStreamReader(p.getInputStream(),StandardCharsets.US_ASCII));
                String start=rd.readLine(),line;while((line=rd.readLine())!=null&&!line.isEmpty()){}
                Uri uri=Uri.parse(address+start.split(" ")[1]);String action=uri.getQueryParameter("action");
                boolean fail=unavailable&&!"handshake".equals(action)&&!"get_profile".equals(action);
                byte[] body=(fail?"{}":new JSONObject().put("js",response(uri)).toString()).getBytes(StandardCharsets.UTF_8);
                OutputStream out=p.getOutputStream();out.write(("HTTP/1.1 "+(fail?"503 Service Unavailable":"200 OK")+"\r\nContent-Type: application/json\r\nContent-Length: "+body.length+"\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));out.write(body);out.flush();
            }catch(Exception ignored){}
        }
        PortalClient client(File root,String mac)throws Exception{
            PortalClient c=new PortalClient("https://example.invalid/portal",mac,root);Field f=PortalClient.class.getDeclaredField("endpoint");f.setAccessible(true);f.set(c,address+"/portal");return c;
        }
        public void close()throws Exception{closed=true;socket.close();thread.join(1000);}
    }
    private static Set<String> channels(List<PortalClient.Channel> rows){Set<String> ids=new TreeSet<>();for(PortalClient.Channel row:rows)ids.add(row.id);return ids;}
    private static Set<String> series(PortalClient.ShowPage page){Set<String> ids=new TreeSet<>();for(PortalClient.ShowItem row:page.rows)ids.add(row.id);return ids;}
    private static Set<String> movies(PortalClient.MoviePage page){Set<String> ids=new TreeSet<>();for(PortalClient.Movie row:page.rows)ids.add(row.id);return ids;}
    private static Set<String> ids(String... v){return new TreeSet<>(Arrays.asList(v));}
    private final StringBuilder report=new StringBuilder("JB Catalogue Sync 0.9.4 — controlled catalogue accuracy test\nSynthetic local data only; no live subscription accessed.\n");
    private int checks=0,passed=0;
    private void check(String label,boolean ok){checks++;if(ok)passed++;report.append(ok?"PASS ":"FAIL ").append(label).append('\n');}
    private void gap(String label,boolean present){report.append(present?"LIMITATION CONFIRMED ":"LIMITATION NOT OBSERVED ").append(label).append('\n');}
    @Test public void compareExactIdsAcrossCatalogueRevisions()throws Exception{
        File files=InstrumentationRegistry.getInstrumentation().getTargetContext().getExternalFilesDir(null);
        File root=new File(files,"accuracy-cache-"+SystemClock.elapsedRealtime());
        try(Server s=new Server()){
            PortalClient c=s.client(root,"02:00:00:00:00:01");
            check("initial live IDs",channels(c.connect()).equals(ids("101")));
            check("initial VOD category IDs",c.movieCategories().keySet().equals(ids("*","201","202")));
            check("initial movie IDs",movies(c.movies("201","",1,true)).equals(ids("301")));
            check("initial show IDs",series(c.shows("202","0","0","",1)).equals(ids("401")));
            check("initial season IDs",series(c.shows("202","401","0","",1)).equals(ids("501")));
            check("initial episode IDs",series(c.shows("202","401","501","",1)).equals(ids("601")));
            int before=s.catalogueRequests;s.revision=2;
            check("warm cache keeps same data before sync",movies(c.movies("201","",1,true)).equals(ids("301")));
            check("warm page causes zero repeat catalogue requests",before==s.catalogueRequests);
            SystemClock.sleep(30);
            c.setCatalogueRefresh(true);
            try{
                c.refreshGenreSnapshot();check("sync detects new channel IDs",channels(c.catalogueChannels()).equals(ids("101","102")));
                Map<String,String> cats=c.movieCategories();check("sync detects new serial category ID",cats.keySet().equals(ids("*","201","202","203")));
                gap("unclassified provider category 204 remains excluded by scope rule",!cats.containsKey("204"));
            }finally{c.setCatalogueRefresh(false);}
            c.markVodForRevalidation();
            check("revalidation detects new movie with original identity",movies(c.movies("201","",1,true)).equals(ids("301","302")));
            check("pagination reaches newly added page-two movie",movies(c.movies("201","",2,true)).equals(ids("303")));
            check("new show discovered",series(c.shows("202","0","0","",1)).equals(ids("401","402")));
            check("new season discovered",series(c.shows("202","401","0","",1)).equals(ids("501","502")));
            check("new episode discovered in existing season",series(c.shows("202","401","501","",1)).equals(ids("601","602")));
            check("new season episode uses original episode ID",series(c.shows("202","401","502","",1)).equals(ids("603")));
            before=s.catalogueRequests;PortalClient restarted=s.client(root,"02:00:00:00:00:01");
            check("restart reads updated persistent live catalogue",channels(restarted.connect()).equals(ids("101","102")));
            check("restart reuses disk live and genre cache",before==s.catalogueRequests);
            check("restart reads updated VOD page",movies(restarted.movies("201","",1,true)).equals(ids("301","302")));
            check("restart reuses disk VOD page",before==s.catalogueRequests);
            PortalClient isolated=s.client(root,"02:00:00:00:00:02");before=s.catalogueRequests;isolated.connect();
            check("different profile has isolated cache",s.catalogueRequests>before);
            s.unavailable=true;SystemClock.sleep(30);c.markVodForRevalidation();
            check("temporary provider failure falls back to prior VOD page",movies(c.movies("201","",1,true)).equals(ids("301","302")));
            c.setCatalogueRefresh(true);try{c.catalogueChannels();check("explicit sync signals provider outage",false);}catch(IOException expected){check("explicit sync signals provider outage",true);}finally{c.setCatalogueRefresh(false);}
            s.unavailable=false;s.duplicate=true;c.setCatalogueRefresh(true);
            try{List<PortalClient.Channel> rows=c.catalogueChannels();gap("duplicate live IDs are not removed at provider-cache layer",rows.size()>channels(rows).size());}finally{c.setCatalogueRefresh(false);}
            s.duplicate=false;s.omitExisting=true;c.setCatalogueRefresh(true);
            try{gap("missing live item is removed after single nonempty response (deletion confirmation not implemented)",!channels(c.catalogueChannels()).contains("101"));}finally{c.setCatalogueRefresh(false);}
        }finally{
            report.append("Expected behavior checks: ").append(passed).append('/').append(checks).append("\n");
            File out=new File(files,"catalogue-accuracy.txt");try(FileOutputStream f=new FileOutputStream(out)){f.write(report.toString().getBytes(StandardCharsets.UTF_8));}
            android.util.Log.i("JB-Catalogue-QA",report.toString());
        }
        assertEquals("One or more expected behaviors failed; see report",checks,passed);
    }
}
