package com.jb.streampro;
import android.net.Uri;
import android.os.SystemClock;
import android.view.*;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.lang.reflect.*;
import java.util.*;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public class DirectCategoryProofTest {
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
                JSONArray a=new JSONArray().put(new JSONObject().put("id","201").put("title","Tamil Movies")).put(new JSONObject().put("id","202").put("title","Tamil TV Shows").put("id","202"));
                a.put(new JSONObject().put("id","203").put("title","Netflix | Tamil Series"));
                return a;
            }
            if("get_ordered_list".equals(action)){
                JSONArray a=new JSONArray();
                if("201".equals(category)){
                    if("1".equals(page)){a.put(movie("301","Tamil Movie A"));if(revision>=2)a.put(movie("302","Tamil Movie B"));}
                    if("2".equals(page)&&revision>=2)a.put(movie("303","Tamil Movie C"));
                }else if("202".equals(category)){
                    if("0".equals(show)&&"1".equals(page)){a.put(series("401","Super Singer Junior"));a.put(series("402","Cooku with Comali"));}
                    else if("401".equals(show)&&"0".equals(season)){a.put(series("501","Season 1"));if(revision>=2)a.put(series("502","Season 2"));}
                    else if("401".equals(show)&&"501".equals(season)){a.put(episode("601","S1 E1"));if(revision>=2)a.put(episode("602","S1 E2"));}
                    else if("401".equals(show)&&"502".equals(season)&&revision>=2)a.put(episode("603","S2 E1"));
                }else if("203".equals(category)&&"1".equals(page)){a.put(series("403","Action Thriller"));a.put(series("404","Sun Singer"));}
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

 boolean contains(View v,String title){if(v instanceof TextView&&((TextView)v).getText().toString().contains(title))return true;
 if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)if(contains(g.getChildAt(i),title))return true;}return false;}
 @Test public void singingOpensCombinedFilteredCardsWithoutPicker()throws Exception{
 File files=InstrumentationRegistry.getInstrumentation().getTargetContext().getExternalFilesDir(null);
 try(Server s=new Server();ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
  PortalClient c=s.client(new File(files,"route-fixture-"+SystemClock.elapsedRealtime()),"02:00:00:00:00:09");c.connect();c.movieCategories();
  scenario.onActivity(a->{try{
   Field f=MainActivity.class.getDeclaredField("client");f.setAccessible(true);f.set(a,c);
   Method p=MainActivity.class.getDeclaredMethod("showPage",String.class);p.setAccessible(true);p.invoke(a,"ShowsHub");
   Method m=MainActivity.class.getDeclaredMethod("choosePearlVod",String.class,String.class);m.setAccessible(true);m.invoke(a,"show","singing");
  }catch(Exception ex){throw new AssertionError(ex);}});
  boolean[] ready={false};for(int i=0;i<50;i++){scenario.onActivity(a->{View v=a.getWindow().getDecorView();ready[0]=contains(v,"Super Singer Junior")&&contains(v,"Sun Singer");});if(ready[0])break;SystemClock.sleep(200);}
  assertTrue("Both sources must open directly",ready[0]);
  scenario.onActivity(a->{View v=a.getWindow().getDecorView();assertFalse(contains(v,"Cooku with Comali"));assertFalse(contains(v,"Action Thriller"));assertFalse(contains(v,"provider categories"));});
  android.graphics.Bitmap shot=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();assertNotNull(shot);
  try(FileOutputStream out=new FileOutputStream(new File(files,"singing-direct-layout.png"))){assertTrue(shot.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out));}finally{shot.recycle();}
 }
}
}
