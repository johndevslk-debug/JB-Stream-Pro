package com.jb.streampro;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.view.*;
import android.widget.TextView;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.*;
import java.lang.reflect.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class NetworkLayoutTest {
    private TextView label(View view,String target){
        if(view instanceof TextView&&((TextView)view).getText().toString().equals(target))return (TextView)view;
        if(view instanceof ViewGroup){ViewGroup g=(ViewGroup)view;for(int i=0;i<g.getChildCount();i++){TextView found=label(g.getChildAt(i),target);if(found!=null)return found;}}
        return null;
    }
    @Test public void allEightNetworkCardsRemainReadable()throws Exception{
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            scenario.onActivity(a->{try{
                Field field=MainActivity.class.getDeclaredField("welcomeIntro");field.setAccessible(true);Object intro=field.get(a);if(intro instanceof Dialog)((Dialog)intro).dismiss();
                Method show=MainActivity.class.getDeclaredMethod("showPage",String.class);show.setAccessible(true);show.invoke(a,"Networks");
                View root=a.getWindow().getDecorView();
                for(String id:new String[]{"sun","vijay","zee","colors","jaya","raj","kalaignar","ibc"}){
                    TextView t=label(root,TamilPackages.title(id));assertNotNull(id,t);assertEquals(1,t.getMaxLines());
                    assertTrue(id,((View)t.getParent()).isClickable());
                }
                for(String name:new String[]{"Raj TV","Kalaignar TV","IBC Tamil"})assertNotNull(name,label(root,name));
            }catch(Exception failure){throw new AssertionError(failure);}});
            InstrumentationRegistry.getInstrumentation().waitForIdleSync();
            Bitmap screenshot=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();assertNotNull(screenshot);
            File dir=InstrumentationRegistry.getInstrumentation().getTargetContext().getExternalFilesDir(null);
            try(FileOutputStream out=new FileOutputStream(new File(dir,"networks.png"))){assertTrue(screenshot.compress(Bitmap.CompressFormat.PNG,100,out));}finally{screenshot.recycle();}
        }
    }
}
