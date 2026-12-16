package com.jb.streampro;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Rect;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.KeyEvent;
import android.widget.ImageButton;
import android.widget.ScrollView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class PearlSmokeTest {
    private final Instrumentation inst=InstrumentationRegistry.getInstrumentation();
    private MainActivity activity;
    private File out;
    private final String tag="JB-AutoQA";
    private void settle(){inst.waitForIdleSync();SystemClock.sleep(350);inst.waitForIdleSync();}
    private void screen(String name)throws Exception{
        Bitmap b=inst.getUiAutomation().takeScreenshot();assertNotNull("Screenshot "+name,b);
        try(FileOutputStream f=new FileOutputStream(new File(out,name+".png"))){assertTrue(b.compress(Bitmap.CompressFormat.PNG,100,f));}finally{b.recycle();}
        Log.i(tag,"Captured "+name);
    }
    private View find(View view,String description){
        if(view.isShown()&&description.contentEquals(view.getContentDescription()==null?"":view.getContentDescription()))return view;
        if(view instanceof ViewGroup){ViewGroup g=(ViewGroup)view;for(int i=0;i<g.getChildCount();i++){View v=find(g.getChildAt(i),description);if(v!=null)return v;}}
        return null;
    }
    private void collect(View v,List<ImageButton> buttons){
        if(!v.isShown())return;
        if(v instanceof ImageButton)buttons.add((ImageButton)v);
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)collect(g.getChildAt(i),buttons);}
    }
    private void assertMenu(String name,int expected)throws Exception{
        settle();inst.runOnMainSync(()->{
            List<ImageButton> images=new ArrayList<>();collect(activity.getWindow().getDecorView(),images);
            assertEquals(name+" artwork tile count",expected,images.size());
            for(ImageButton b:images){assertNotNull(name+" "+b.getContentDescription()+" missing image",b.getDrawable());assertTrue(name+" tile has no size",b.getWidth()>0&&b.getHeight()>0);}
            // Compare sibling tile bounds: these are actual layout bounds, not OCR.
            for(int i=0;i<images.size();i++){ImageButton a=images.get(i);for(int j=i+1;j<images.size();j++){ImageButton b=images.get(j);if(a.getParent()==b.getParent()){Rect ra=new Rect(a.getLeft(),a.getTop(),a.getRight(),a.getBottom());Rect rb=new Rect(b.getLeft(),b.getTop(),b.getRight(),b.getBottom());assertFalse(name+" overlapping sibling tiles",Rect.intersects(ra,rb));}}}
        });screen(name);
    }
    private void click(String label){
        final View[] hit=new View[1];inst.runOnMainSync(()->{hit[0]=find(activity.getWindow().getDecorView(),label);assertNotNull("Missing "+label,hit[0]);assertTrue("Not clickable: "+label,hit[0].performClick());});settle();
    }
    private void back(){inst.runOnMainSync(()->activity.onBackPressed());settle();}
    private Object field(String name)throws Exception{java.lang.reflect.Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(activity);}
    private void call(String method,Class<?>[] types,Object... args){try{Method m=MainActivity.class.getDeclaredMethod(method,types);m.setAccessible(true);m.invoke(activity,args);}catch(Exception e){throw new AssertionError(e);}}
    @SuppressWarnings("unchecked") private void stressChannels()throws Exception{
        final long[] elapsed={0};
        inst.runOnMainSync(()->{try{
            List<PortalClient.Channel> channels=(List<PortalClient.Channel>)field("channels");
            long start=SystemClock.elapsedRealtime();channels.clear();
            for(int i=0;i<20000;i++)channels.add(new PortalClient.Channel("QA Channel "+i,"http://10.0.2.2:8765/test.mp4",String.valueOf(i),"qa"));
            call("showPage",new Class[]{String.class},"TV");
            call("openTvBrowse",new Class[]{String.class},"");
            assertEquals("full large channel list",20000,((List<?>)field("filtered")).size());
            android.widget.EditText search=(android.widget.EditText)field("search");search.setText("QA Channel 19999");
            assertEquals("search result",1,((List<?>)field("filtered")).size());elapsed[0]=SystemClock.elapsedRealtime()-start;
        }catch(Exception e){throw new AssertionError(e);}});
        settle();screen("08-large-catalogue-search");
        try(FileOutputStream f=new FileOutputStream(new File(out,"catalogue-stress.txt"))){f.write(("Synthetic channels: 20000; filter and search elapsed ms: "+elapsed[0]).getBytes(java.nio.charset.StandardCharsets.UTF_8));}
        Log.i(tag,"PASS large synthetic channel catalogue: "+elapsed[0]+" ms");
    }
    private void playFixture()throws Exception{
        inst.runOnMainSync(()->call("playStream",new Class[]{String.class,String.class},"http://10.0.2.2:8765/test.mp4","QA generated video"));
        final long started=SystemClock.elapsedRealtime();final long[] pos={0};final boolean[] ready={false};final String[] error={null};
        while(SystemClock.elapsedRealtime()-started<45000){
            inst.runOnMainSync(()->{try{androidx.media3.exoplayer.ExoPlayer p=(androidx.media3.exoplayer.ExoPlayer)field("player");if(p!=null){ready[0]|=p.getPlaybackState()==androidx.media3.common.Player.STATE_READY;pos[0]=Math.max(pos[0],p.getCurrentPosition());if(p.getPlayerError()!=null)error[0]=p.getPlayerError().getErrorCodeName();}}catch(Exception e){throw new AssertionError(e);}});
            if(error[0]!=null||ready[0]&&pos[0]>1500)break;SystemClock.sleep(250);
        }
        assertNull("Playback failure",error[0]);assertTrue("Player never became ready",ready[0]);assertTrue("Playback did not advance",pos[0]>1500);
        screen("09-controlled-video-playback");
        try(FileOutputStream f=new FileOutputStream(new File(out,"playback.txt"))){f.write(("Controlled HTTP MP4: PASS; position ms: "+pos[0]+"; elapsed ms: "+(SystemClock.elapsedRealtime()-started)).getBytes(java.nio.charset.StandardCharsets.UTF_8));}
        Log.i(tag,"PASS controlled HTTP MP4 playback");
    }
    @Test public void approvedMenusAndStartup()throws Exception{
        Intent launch=new Intent(inst.getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        activity=(MainActivity)inst.startActivitySync(launch);out=new File(activity.getFilesDir(),"autoqa");assertTrue(out.isDirectory()||out.mkdirs());
        // Explicit test-only stage replay; no real provider or account is required.
        final WelcomeIntro[] loading=new WelcomeIntro[1];SystemClock.sleep(2200);settle();
        inst.runOnMainSync(()->{loading[0]=new WelcomeIntro(activity);loading[0].show();loading[0].stage("Connecting: requesting session");});settle();screen("00-loading-portal");
        inst.runOnMainSync(()->loading[0].stage("Organizing"));settle();screen("00-loading-organizing");
        inst.runOnMainSync(()->loading[0].dismiss());settle();
        // Fresh TV normally requires activation; enter Home only from instrumentation.
        Method page=MainActivity.class.getDeclaredMethod("showPage",String.class);page.setAccessible(true);
        inst.runOnMainSync(()->{try{page.invoke(activity,"Home");}catch(Exception e){throw new AssertionError(e);}});
        assertMenu("01-home",4);
        String expected=InstrumentationRegistry.getArguments().getString("device","");
        Configuration config=activity.getResources().getConfiguration();
        if("phone-portrait".equals(expected))assertEquals("portrait orientation",Configuration.ORIENTATION_PORTRAIT,config.orientation);
        if("phone-landscape".equals(expected))assertEquals("landscape orientation",Configuration.ORIENTATION_LANDSCAPE,config.orientation);
        if(expected.startsWith("tv-"))assertTrue("TV device mode", (config.uiMode&Configuration.UI_MODE_TYPE_MASK)==Configuration.UI_MODE_TYPE_TELEVISION||activity.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK));
        if((activity.getResources().getConfiguration().uiMode&Configuration.UI_MODE_TYPE_MASK)==Configuration.UI_MODE_TYPE_TELEVISION){
            inst.sendKeyDownUpSync(KeyEvent.KEYCODE_DPAD_RIGHT);settle();screen("01-home-dpad");
        }
        click("Live Tv");assertMenu("02-live-tv",2);
        click("Entertainment");assertMenu("03-entertainment",12);
        click("Sports");assertMenu("07-sports",9);back();back();back();
        assertMenu("01-home-return",4);
        click("Movies");assertMenu("04-movies",9);back();
        click("Shows");assertMenu("05-shows",8);back();
        click("Serials");assertMenu("06-serials",6);back();
        assertMenu("01-home-final",4);
        stressChannels();
        playFixture();
        android.os.Debug.MemoryInfo mem=new android.os.Debug.MemoryInfo();android.os.Debug.getMemoryInfo(mem);
        String stats="Total PSS KB: "+mem.getTotalPss()+"\\nJava heap bytes used: "+(Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory());
        try(FileOutputStream f=new FileOutputStream(new File(out,"memory-in-app.txt"))){f.write(stats.getBytes(java.nio.charset.StandardCharsets.UTF_8));}
        Log.i(tag,stats);Log.i(tag,"PASS seven artwork menus and startup stage replay; no provider access");
        inst.runOnMainSync(()->activity.finish());
    }
}
