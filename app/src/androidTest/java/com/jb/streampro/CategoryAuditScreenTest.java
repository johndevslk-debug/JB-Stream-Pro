package com.jb.streampro;
import android.graphics.Bitmap;
import android.app.Dialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.*;
import static org.junit.Assert.*;
@RunWith(AndroidJUnit4.class)
public class CategoryAuditScreenTest{
 private boolean contains(View v,String text){
  if(v instanceof TextView&&((TextView)v).getText().toString().contains(text))return true;
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)if(contains(g.getChildAt(i),text))return true;}
  return false;
 }
 @Test public void auditScreenAndMenu()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->{try{
    Field f=MainActivity.class.getDeclaredField("welcomeIntro");f.setAccessible(true);Object intro=f.get(a);if(intro instanceof Dialog)((Dialog)intro).dismiss();
    Method m=MainActivity.class.getDeclaredMethod("showPage",String.class);m.setAccessible(true);m.invoke(a,"Category audit");
    Method view=MainActivity.class.getDeclaredMethod("captureAuditView");view.setAccessible(true);
    CategoryAudit.PlayerView model=(CategoryAudit.PlayerView)view.invoke(a);
    assertTrue(model.tiles.shows.contains("singing"));
    assertTrue(model.tiles.movies.contains("latest"));
    assertTrue(model.tiles.serials.contains("sun"));
    assertTrue(model.tiles.sports.contains("sports_vods"));
    View root=a.getWindow().getDecorView();
    for(String text:new String[]{"Category audit","Scan on device","Pair with ChatGPT","Share local report","Connect your portal"})assertTrue("Missing "+text,contains(root,text));
   }catch(ReflectiveOperationException ex){throw new AssertionError(ex);}});
   InstrumentationRegistry.getInstrumentation().waitForIdleSync();
   Bitmap screenshot=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();assertNotNull(screenshot);
   File root=InstrumentationRegistry.getInstrumentation().getTargetContext().getExternalFilesDir(null);assertNotNull(root);
   try(FileOutputStream out=new FileOutputStream(new File(root,"category-audit.png"))){assertTrue(screenshot.compress(Bitmap.CompressFormat.PNG,100,out));}finally{screenshot.recycle();}
  }
 }

 @Test public void offlineAuditOnAndroid()throws Exception{
   final CategoryAudit.PlayerView model=new CategoryAudit.PlayerView();
   model.tiles.shows.add("singing");model.tiles.shows.add("comedy");
   CategoryAudit.Feed feed=new CategoryAudit.Feed(){
    public Object genres(){return new org.json.JSONArray();}
    public Object live(){return new org.json.JSONArray();}
    public Object folders()throws Exception{return new org.json.JSONArray("[{\"id\":\"5\",\"title\":\"TAMIL TV SHOWS\"}]");}
    public Object savedFolders(){return null;}
    public Object page(String c,String parent,String season,int n)throws Exception{
      if(n!=1)return new org.json.JSONArray();
      if("0".equals(parent))return new org.json.JSONArray("[{\"id\":\"10\",\"name\":\"Super Singer Junior\",\"genres_str\":\"Comedy\",\"is_series\":1}]");
      if("0".equals(season))return new org.json.JSONArray("[{\"id\":\"12\",\"movie_id\":\"10\"}]");
      return new org.json.JSONArray("[{\"id\":\"39\",\"season_id\":\"12\",\"movie_id\":\"10\"}]");
    }
    public Object saved(String a,String b,String c,int d){return null;}
    public int http(){return 200;}
   };
   CategoryAudit.Control ctrl=new CategoryAudit.Control(){public boolean running(){return true;}public void progress(String m){}};
   android.content.Context context=InstrumentationRegistry.getInstrumentation().getTargetContext();
   File temp=new File(context.getCacheDir(),"sample-"+System.nanoTime());
   AuditFiles store=new AuditFiles(temp,temp,"fav_"+new String(new char[64]).replace('\0','a'));
   CategoryAudit.Result first=new CategoryAudit(feed,model,store.read(),ctrl,false,12,0).run();
   assertTrue(store.save(first).isFile());assertTrue(AuditFiles.review(first).contains("Super Singer Junior"));
   assertEquals(1,first.remote.getJSONObject("counts").getInt("episode_rows"));
   assertEquals(1,first.remote.getJSONObject("reasons").getInt("genre_adds_tile"));
   assertFalse(first.remote.toString().contains("Super Singer Junior"));
   CategoryAudit.Result second=new CategoryAudit(feed,model,store.read(),ctrl,false,12,0).run();
   assertEquals(2,second.remote.getJSONArray("trend").length());
   assertEquals(0,second.remote.getJSONObject("counts").getInt("changed_paths"));
 }
}
