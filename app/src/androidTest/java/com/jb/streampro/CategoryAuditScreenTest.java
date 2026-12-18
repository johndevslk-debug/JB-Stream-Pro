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
}
