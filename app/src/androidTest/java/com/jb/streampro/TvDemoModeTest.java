package com.jb.streampro;

import android.graphics.Bitmap;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.Switch;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import java.io.FileOutputStream;
import static org.junit.Assert.*;

/** Demo Mode on a phone sized emulator. Uses no portal or account. */
@RunWith(AndroidJUnit4.class)
public class TvDemoModeTest {
    private android.content.Context context(){return ApplicationProvider.getApplicationContext();}
    private void demo(boolean on,boolean full){context().getSharedPreferences(TvDemo.PREFS,0).edit().putBoolean(TvDemo.ENABLED,on).putBoolean(TvDemo.FULL,full).commit();}
    @After public void reset(){demo(false,false);}

    @Test public void originalIsSixteenByNine(){check(false);}
    @Test public void fullScreenFillsTheDisplay(){check(true);}

    private void check(boolean full){
        context().getSharedPreferences("MainActivity",0).edit().putBoolean("tiger_intro",false).commit();
        demo(true,full);
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            pause();
            scenario.onActivity(a->{
                View decor=a.getWindow().getDecorView();
                assertTrue("landscape",decor.getWidth()>decor.getHeight());
                View host=((ViewGroup)a.findViewById(android.R.id.content)).getChildAt(0);
                View canvas=((ViewGroup)host).getChildAt(0);
                if(full){assertEquals(host.getWidth(),canvas.getWidth());assertEquals(host.getHeight(),canvas.getHeight());}
                else assertEquals(16f/9f,canvas.getWidth()/(float)canvas.getHeight(),.01f);
                assertTrue(a.getResources().getConfiguration().screenWidthDp>=960);
                ImageButton tile=find(decor,ImageButton.class,"Live Tv");
                assertNotNull("TV home tile",tile);
                assertTrue(tile.getWidth()>0&&tile.getHeight()>0);
                assertEquals("artwork keeps its proportions",android.widget.ImageView.ScaleType.FIT_CENTER,tile.getScaleType());
            });
            shot(full?"demo-full-home":"demo-original-home");
            tap(scenario,"Live Tv");pause();
            shot(full?"demo-full-live":"demo-original-live");
            scenario.onActivity(a->assertNotNull("touch opened Live TV",find(a.getWindow().getDecorView(),ImageButton.class,"Entertainment")));
            scenario.onActivity(a->find(a.getWindow().getDecorView(),View.class,"Settings").performClick());pause();
            shot(full?"demo-full-settings":"demo-original-settings");
            scenario.onActivity(a->{
                Switch toggle=findText(a.getWindow().getDecorView(),Switch.class,"TV Demo Mode");
                assertNotNull(toggle);assertTrue(toggle.isChecked());toggle.setChecked(false);
            });
            pause();pause();
            scenario.onActivity(a->{
                assertFalse(TvDemo.enabled(a));
                assertEquals(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED,a.getRequestedOrientation());
                View decor=a.getWindow().getDecorView();
                assertTrue("back to portrait",decor.getHeight()>decor.getWidth());
            });
            shot(full?"demo-full-off":"demo-original-off");
        }
    }
    private void tap(ActivityScenario<MainActivity> scenario,String description){
        final int[] at=new int[2];
        scenario.onActivity(a->{View v=find(a.getWindow().getDecorView(),ImageButton.class,description);v.getLocationOnScreen(at);at[0]+=v.getWidth()/2;at[1]+=v.getHeight()/2;});
        long now=android.os.SystemClock.uptimeMillis();
        for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP}){
            MotionEvent event=MotionEvent.obtain(now,android.os.SystemClock.uptimeMillis(),action,at[0],at[1],0);
            event.setSource(android.view.InputDevice.SOURCE_TOUCHSCREEN);
            InstrumentationRegistry.getInstrumentation().sendPointerSync(event);event.recycle();
        }
    }
    private static void pause(){InstrumentationRegistry.getInstrumentation().waitForIdleSync();android.os.SystemClock.sleep(1500);}
    private void shot(String name){
        Bitmap image=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();
        if(image==null)return;
        try(FileOutputStream out=new FileOutputStream(new File(context().getExternalFilesDir(null),name+".png"))){image.compress(Bitmap.CompressFormat.PNG,100,out);}
        catch(Exception e){throw new AssertionError(e);}
    }
    private static <T extends View> T find(View v,Class<T> type,String description){
        if(type.isInstance(v)&&v.getContentDescription()!=null&&description.contentEquals(v.getContentDescription()))return type.cast(v);
        if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){T found=find(((ViewGroup)v).getChildAt(i),type,description);if(found!=null)return found;}
        return null;
    }
    private static <T extends TextView> T findText(View v,Class<T> type,String text){
        if(type.isInstance(v)&&text.contentEquals(((TextView)v).getText()))return type.cast(v);
        if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){T found=findText(((ViewGroup)v).getChildAt(i),type,text);if(found!=null)return found;}
        return null;
    }
}
