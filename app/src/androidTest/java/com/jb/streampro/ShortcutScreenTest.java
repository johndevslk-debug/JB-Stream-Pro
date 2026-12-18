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
       m.invoke(a,"Server folders");assertTrue(contains(root,"Original folders"));
       assertTrue(contains(root,"Portal settings"));
       a.onBackPressed();
       for(String label:new String[]{"Browse server folders","Web series","Needs review","Pinned folders"})
           assertTrue(label,contains(root,label));
       Method read=MainActivity.class.getDeclaredMethod("captureAuditView");read.setAccessible(true);
       assertNotNull(((CategoryAudit.PlayerView)read.invoke(a)).shortcuts);
     }catch(ReflectiveOperationException e){throw new AssertionError(e);}});
     InstrumentationRegistry.getInstrumentation().waitForIdleSync();
     Bitmap snapshot=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
     assertNotNull(snapshot);
     File dir=InstrumentationRegistry.getInstrumentation().getTargetContext().getExternalFilesDir(null);
     try(FileOutputStream out=new FileOutputStream(new File(dir,"shortcuts.png"))){assertTrue(snapshot.compress(Bitmap.CompressFormat.PNG,100,out));}finally{snapshot.recycle();}
   }
 }
}
