package com.jb.streampro;

import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.*;
import java.lang.reflect.*;
import java.util.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ChannelBrowseLayoutTest {
    private Object get(MainActivity a,String key)throws Exception{Field f=MainActivity.class.getDeclaredField(key);f.setAccessible(true);return f.get(a);}
    private void set(MainActivity a,String key,Object value)throws Exception{Field f=MainActivity.class.getDeclaredField(key);f.setAccessible(true);f.set(a,value);}
    private void call(MainActivity a,String key,String arg)throws Exception{Method m=MainActivity.class.getDeclaredMethod(key,String.class);m.setAccessible(true);m.invoke(a,arg);}
    private ImageView logo(View v){if(v instanceof ImageView)return (ImageView)v;if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){ImageView x=logo(g.getChildAt(i));if(x!=null)return x;}}return null;}

    @Test public void liveSearchHiddenAndGlobalCategoryFilterRetained()throws Exception{
        try(ArtworkStoreTest.TestServer http=new ArtworkStoreTest.TestServer();ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            String[] names={"SUN TV HD IN","SUN TV HD US","KTV HD IN","KTV HD US","SUN MUSIC HD IN","SUN MUSIC HD US","SUN NEWS","ADITHYA TV IN"};
            scenario.onActivity(a->{try{
                Object intro=get(a,"welcomeIntro");if(intro instanceof Dialog)((Dialog)intro).dismiss();
                PortalClient active=new PortalClient("https://provider.example/","02:00:00:00:00:01");active.genres.put("T","Tamil");set(a,"client",active);set(a,"httpPlaybackAccepted",true);set(a,"favouriteScope","test-channel-ui");
                List<PortalClient.Channel> channels=(List<PortalClient.Channel>)get(a,"channels");channels.clear();
                Map<PortalClient.Channel,Integer> index=new IdentityHashMap<>();
                for(int i=0;i<names.length;i++){PortalClient.Channel c=new PortalClient.Channel(names[i],"provider-command",String.valueOf(i),"T","Tamil",http.url("/image"));channels.add(c);index.put(c,TamilPackages.mask(c,"Tamil"));}
                set(a,"packageIndex",index);call(a,"showPage","TV");call(a,"openTvBrowse","@pkg:sun");
                assertEquals(View.GONE,((View)get(a,"search")).getVisibility());assertEquals(View.GONE,((View)get(a,"categories")).getVisibility());
                assertEquals(View.GONE,((View)get(a,"tvBrowseTools")).getVisibility());
                ListView list=(ListView)get(a,"list");assertEquals(8,list.getCount());assertEquals(View.VISIBLE,((View)get(a,"addAllButton")).getVisibility());
            }catch(Exception e){throw new AssertionError(e);}});
            final boolean[] ready={false};
            for(int attempt=0;attempt<50&&!ready[0];attempt++){
                Thread.sleep(200);scenario.onActivity(a->{try{
                    ListView list=(ListView)get(a,"list");boolean all=list.getChildCount()>0;
                    for(int i=0;i<list.getChildCount();i++){ImageView v=logo(list.getChildAt(i));all&=v!=null&&v.getDrawable() instanceof BitmapDrawable;}
                    ready[0]=all;
                }catch(Exception e){throw new AssertionError(e);}});
            }
            assertTrue("Every visible channel logo should render",ready[0]);
            Bitmap shot=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();assertNotNull(shot);
            File dir=InstrumentationRegistry.getInstrumentation().getTargetContext().getExternalFilesDir(null);
            try(FileOutputStream out=new FileOutputStream(new File(dir,"channel-list.png"))){assertTrue(shot.compress(Bitmap.CompressFormat.PNG,100,out));}finally{shot.recycle();}
            scenario.onActivity(a->{try{call(a,"openTvBrowse","");assertEquals(View.GONE,((View)get(a,"search")).getVisibility());assertEquals(View.VISIBLE,((View)get(a,"categories")).getVisibility());set(a,"client",null);}catch(Exception e){throw new AssertionError(e);}});
        }
    }

    private boolean containsLabel(View v,String text){
        if(v instanceof TextView && text.contentEquals(((TextView)v).getText()))return true;
        if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++)if(containsLabel(g.getChildAt(i),text))return true;
        }
        return false;
    }
    @Test public void sportsTilesShowLiveMatchesAndSeparateReplayArea(){
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            scenario.onActivity(a->{try{
                PortalClient active=new PortalClient("https://provider.example/","02:00:00:00:00:01");
                set(a,"client",active);
                String[] names={"IPL","UEFA","Wimbledon","MotoGP","UFC","NBA","Golf"};
                String[] keys={"cricket","football","tennis","motorsports","combat","basketball","other"};
                List<PortalClient.Channel> channels=(List<PortalClient.Channel>)get(a,"channels");channels.clear();
                Map<PortalClient.Channel,Integer> index=new IdentityHashMap<>();
                active.genres.put("S","English Sports");
                for(String name:names){
                    PortalClient.Channel c=new PortalClient.Channel(name,"test",name,"S","English","");
                    channels.add(c);index.put(c,TamilPackages.mask(c,"English Sports"));
                }
                set(a,"packageIndex",index);
                for(int i=0;i<keys.length;i++){
                    call(a,"showPage","SportsHub");call(a,"sportsSelection",keys[i]);
                    View view=(View)get(a,"pageOther");
                    assertTrue(keys[i],containsLabel(view,names[i]));
                    assertFalse(containsLabel(view,names[(i+1)%keys.length]));
                    assertTrue(containsLabel(view,"Replays and highlights"));
                }
                call(a,"sportsSelection","sports_vods");
                assertTrue(containsLabel((View)get(a,"pageOther"),"Replays and highlights"));
                set(a,"client",null);
            }catch(Exception e){throw new AssertionError(e);}});
        }
    }

    @Test public void reviewGroupPreservesOriginalChannel(){
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            scenario.onActivity(a->{try{
                PortalClient active=new PortalClient("https://provider.example/","02:00:00:00:00:01");
                active.genres.put("T","Tamil");set(a,"client",active);
                List<PortalClient.Channel> items=(List<PortalClient.Channel>)get(a,"channels");items.clear();
                PortalClient.Channel flagged=new PortalClient.Channel("COLORS TAM HD IN","fixture","2925","T","Tamil");
                PortalClient.Channel good=new PortalClient.Channel("COLORS TAM HD US","fixture","2926","T","Tamil");
                items.add(flagged);items.add(good);
                Map<PortalClient.Channel,Integer> idx=new IdentityHashMap<>();
                for(PortalClient.Channel c:items)idx.put(c,TamilPackages.mask(c,"Tamil"));
                set(a,"packageIndex",idx);call(a,"showPage","TV");
                call(a,"openTvBrowse","@pkg:tamil");
                List<?> visible=(List<?>)get(a,"filtered");
                assertEquals(Collections.singletonList(good),visible);
                call(a,"openTvBrowse","@pkg:other_channels");
                assertEquals(Collections.singletonList(flagged),visible);
                assertSame(flagged,visible.get(0));
                assertEquals(2,items.size());
                set(a,"restoredChannels",Collections.singleton(OtherChannels.token(flagged.id,flagged.name)));
                call(a,"openTvBrowse","@pkg:tamil");assertEquals(2,visible.size());
                set(a,"client",null);
            }catch(Exception e){throw new AssertionError(e);}});
        }
    }
}
