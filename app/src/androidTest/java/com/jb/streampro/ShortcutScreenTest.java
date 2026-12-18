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
public class ShortcutScreenTest{
 private boolean contains(View v,String text){
  if(v instanceof TextView&&((TextView)v).getText().toString().contains(text))return true;
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)if(contains(g.getChildAt(i),text))return true;}
  return false;
 }

 @Test public void shortcutsAndOriginalFolders() throws Exception{
   try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
     scenario.onActivity(a->{try{
       Field f=MainActivity.class.getDeclaredField("welcomeIntro");f.setAccessible(true);
       Object intro=f.get(a);if(intro instanceof Dialog)((Dialog)intro).dismiss();
       Method m=MainActivity.class.getDeclaredMethod("showPage",String.class);m.setAccessible(true);
       View root=a.getWindow().getDecorView();
       m.invoke(a,"Home");assertTrue(contains(root,"Shortcuts"));
       m.invoke(a,"ShowsHub");assertTrue(contains(root,"Web series"));assertTrue(contains(root,"More TV"));
       m.invoke(a,"Server folders");assertTrue(contains(root,"Original folders"));
       assertTrue(contains(root,"Portal settings"));
       a.onBackPressed();
       for(String label:new String[]{"Browse server folders","Web series","Automatic shortcuts","More TV","Single videos","Specials"})
           assertTrue(label,contains(root,label));
       Method read=MainActivity.class.getDeclaredMethod("captureAuditView");read.setAccessible(true);
       assertTrue(((CategoryAudit.PlayerView)read.invoke(a)).automatic);
       for(String label:new String[]{"Needs review","Long press","Pinned folders","Pin a folder"})assertFalse(label,contains(root,label));
     }catch(ReflectiveOperationException e){throw new AssertionError(e);}});
     InstrumentationRegistry.getInstrumentation().waitForIdleSync();
     Bitmap snapshot=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
     assertNotNull(snapshot);
     File dir=InstrumentationRegistry.getInstrumentation().getTargetContext().getExternalFilesDir(null);
     try(FileOutputStream out=new FileOutputStream(new File(dir,"shortcuts.png"))){assertTrue(snapshot.compress(Bitmap.CompressFormat.PNG,100,out));}finally{snapshot.recycle();}
   }
 }

 @Test public void automaticRowAppearsOnPhoneWithoutPicker()throws Exception{
   try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
     scenario.onActivity(a->{try{
        Field intro=MainActivity.class.getDeclaredField("welcomeIntro");intro.setAccessible(true);
        if(intro.get(a) instanceof Dialog)((Dialog)intro.get(a)).dismiss();
        PortalClient profile=new PortalClient("https://example.invalid/","02:00:00:00:00:01");
        Field active=MainActivity.class.getDeclaredField("client");active.setAccessible(true);active.set(a,profile);
        java.util.Map<String,String> labels=java.util.Collections.singletonMap("7","Tamil TV Shows");
        AutoCatalogue snapshot=new AutoCatalogue(labels);
        PortalClient.ShowItem item=new PortalClient.ShowItem(new org.json.JSONObject().put("name","Super Singer Junior")
            .put("id","999").put("is_series",1).put("genres_str","Comedy").put("category_id","7"));
        snapshot.accept(snapshot.queue.peek(),new PortalClient.ShowPage(java.util.Collections.singletonList(item),1,1,1,"first"));
        Field index=MainActivity.class.getDeclaredField("readyDirectory");index.setAccessible(true);index.set(a,snapshot);
        Method m=MainActivity.class.getDeclaredMethod("showPage",String.class);m.setAccessible(true);
        m.invoke(a,"ShowsHub");
        Method go=MainActivity.class.getDeclaredMethod("choosePearlVod",String.class,String.class);go.setAccessible(true);
        go.invoke(a,"show","singing");
        View root=a.getWindow().getDecorView();
        assertTrue(contains(root,"Super Singer Junior"));
        assertTrue(contains(root,"Sorted automatically"));
        assertFalse(contains(root,"Load more"));assertFalse(contains(root,"Long press"));
        a.onBackPressed();
        go.invoke(a,"show","comedy");assertFalse(contains(root,"Super Singer Junior"));
        assertTrue(contains(root,"No matching titles"));
        m.invoke(a,"Category audit");assertFalse(contains(root,"Set expected category"));
        m.invoke(a,"Home");active.set(a,null);
     }catch(Exception e){throw new AssertionError(e);}});
   }
 }
}
