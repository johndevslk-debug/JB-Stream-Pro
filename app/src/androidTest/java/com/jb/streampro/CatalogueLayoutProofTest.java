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
public class CatalogueLayoutProofTest{
 private boolean contains(View v,String text){
  if(v instanceof TextView&&((TextView)v).getText().toString().contains(text))return true;
  if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)if(contains(g.getChildAt(i),text))return true;}
  return false;
 }
 @Test public void catalogueScreenShowsFlow()throws Exception{
  try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
   scenario.onActivity(a->{try{
    Field f=MainActivity.class.getDeclaredField("welcomeIntro");f.setAccessible(true);Object intro=f.get(a);if(intro instanceof Dialog)((Dialog)intro).dismiss();
    Method m=MainActivity.class.getDeclaredMethod("showPage",String.class);m.setAccessible(true);m.invoke(a,"Catalogue Sync");
    View root=a.getWindow().getDecorView();
    for(String text:new String[]{"Automatic hourly sync","Sync Now","Full scan","Stop page scan","Other Channels","Shows & Serials","Authorized provider directory","Private persistent catalogue cache","Live TV","Movies","Shows","Serials"})assertTrue("Missing "+text,contains(root,text));
   }catch(ReflectiveOperationException ex){throw new AssertionError(ex);}});
   InstrumentationRegistry.getInstrumentation().waitForIdleSync();
   Bitmap screenshot=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();assertNotNull(screenshot);
   File root=InstrumentationRegistry.getInstrumentation().getTargetContext().getExternalFilesDir(null);assertNotNull(root);
   try(FileOutputStream out=new FileOutputStream(new File(root,"catalogue-layout.png"))){assertTrue(screenshot.compress(Bitmap.CompressFormat.PNG,100,out));}finally{screenshot.recycle();}
  }
 }
}
