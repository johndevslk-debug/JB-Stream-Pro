package com.jb.streampro;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.view.*;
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
public class StudioTest {
    Field field(String k)throws Exception{Field f=MainActivity.class.getDeclaredField(k);f.setAccessible(true);return f;}
    Object call(MainActivity a,String name,String value)throws Exception{
        Method m=MainActivity.class.getDeclaredMethod(name,String.class);m.setAccessible(true);return m.invoke(a,value);
    }
    void shot(String name)throws Exception{
        android.app.Instrumentation inst=InstrumentationRegistry.getInstrumentation();
        inst.waitForIdleSync();Thread.sleep(450);
        Bitmap b=inst.getUiAutomation().takeScreenshot();assertNotNull(b);
        File out=inst.getTargetContext().getExternalFilesDir(null);
        try(FileOutputStream f=new FileOutputStream(new File(out,name+".png"))){assertTrue(b.compress(Bitmap.CompressFormat.PNG,100,f));}finally{b.recycle();}
    }
    TextView find(View v,String s){
        if(v instanceof TextView&&s.contentEquals(((TextView)v).getText()))return (TextView)v;
        if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){
            TextView hit=find(g.getChildAt(i),s);if(hit!=null)return hit;
        }}
        return null;
    }
    @Test public void reportAndRecheck()throws Exception{
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            scenario.onActivity(a->{try{
                Object intro=field("welcomeIntro").get(a);if(intro instanceof Dialog)((Dialog)intro).dismiss();
                PortalClient active=new PortalClient("https://provider.example/","02:00:00:00:00:01");
                field("client").set(a,active);field("favouriteScope").set(a,"support-fixture");
                active.genres.put("T","Tamil");
                PortalClient.Channel failed=new PortalClient.Channel("Tamil Demo","private-command","22","T","Tamil","");
                List<PortalClient.Channel> channels=(List<PortalClient.Channel>)field("channels").get(a);channels.add(failed);
                List<ChannelHealthCheck.Row> rows=(List<ChannelHealthCheck.Row>)field("healthRows").get(a);
                field("healthTarget").set(a,3);
                rows.add(new ChannelHealthCheck.Row(failed,"T","2026-12-24T10:00:00Z","playback","UNAVAILABLE",404,0,0,-1,false,"","","","",0,0,"","","","",""));
                for(String op:new String[]{"persistHealthReport","updateFlags"}){
                    Method m=MainActivity.class.getDeclaredMethod(op);m.setAccessible(true);m.invoke(a);
                }
                call(a,"showPage","Channel Health");View root=a.getWindow().getDecorView();
                assertTrue(find(root,"Retest flagged (1)").isEnabled());
                assertTrue(find(root,"Save CSV").isEnabled());
                Method get=MainActivity.class.getDeclaredMethod("repairFile");get.setAccessible(true);
                File report=(File)get.invoke(a);
                String csv=new String(java.nio.file.Files.readAllBytes(report.toPath()),"UTF-8");
                assertTrue(csv.contains("Partial"));assertTrue(csv.contains("404"));assertFalse(csv.contains("private-command"));
                field("favouriteScope").set(a,"other-fixture");call(a,"showPage","Channel Health");
                assertFalse(find(root,"Save CSV").isEnabled());
            }catch(Exception ex){throw new AssertionError(ex);}});
        }
    }
    @Test public void fixtureScreens()throws Exception{
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            scenario.onActivity(a->{try{
                Object intro=field("welcomeIntro").get(a);if(intro instanceof Dialog)((Dialog)intro).dismiss();
                PortalClient active=new PortalClient("https://provider.example/","02:00:00:00:00:01");
                field("client").set(a,active);field("favouriteScope").set(a,"studio-ui-demo");
                a.getPreferences(0).edit().putBoolean("verified_external_artwork",false).apply();
                active.genres.put("T","Tamil Sports");active.genres.put("E","English Sports");
                List<PortalClient.Channel> rows=(List<PortalClient.Channel>)field("channels").get(a);rows.clear();
                Map<PortalClient.Channel,Integer> index=new IdentityHashMap<>();
                for(int i=0;i<131;i++){
                    String title=i==0?"Cricket Tamil":i==1?"Sports Network":i==2?"Cricket HD":i<7?"Football "+i:"Tamil TV "+i;
                    PortalClient.Channel c=new PortalClient.Channel(title,"sample","demo"+i,i==0?"T":i<7?"E":"X",i==0||i>=7?"Tamil":"English","");
                    rows.add(c);index.put(c,TamilPackages.mask(c,active.genres.getOrDefault(c.genre,"Tamil")));
                }
                field("packageIndex").set(a,index);
                call(a,"showPage","SportsHub");
                for(String name:SportsBoard.EN)assertNotNull(name,find(a.getWindow().getDecorView(),name));
            }catch(Exception e){throw new AssertionError(e);}});
            shot("sports");
            scenario.onActivity(a->{
                View root=a.getWindow().getDecorView();
                assertEquals("orientation", "1".equals(InstrumentationRegistry.getArguments().getString("wide")),root.getWidth()>root.getHeight());
                for(String name:SportsBoard.EN){
                    TextView label=find(root,name);
                    View item=(View)label.getParent();
                    assertTrue(name+" must be tappable",item.getHeight()>=a.getResources().getDisplayMetrics().density*44&&item.getWidth()>0&&item.isClickable());
                    assertTrue(name+" can be read",label.getHeight()>0&&label.getLayout().getEllipsisCount(0)==0);
                }
            });
            scenario.onActivity(a->{try{
                call(a,"showPage","Channel Health");View root=a.getWindow().getDecorView();
                assertTrue(find(root,"Check all selected").isEnabled());assertFalse(find(root,"Share repair list").isEnabled());
                assertNotNull(find(root,"Save CSV"));
            }catch(Exception e){throw new AssertionError(e);}});
            shot("health");
            scenario.onActivity(a->{
                for(String name:new String[]{"Sample 7","Check all selected","Share repair list","Save CSV","Share full audit CSV"}){
                    TextView v=find(a.getWindow().getDecorView(),name);
                    assertTrue(name+" size",v.getWidth()>0&&v.getHeight()>=a.getResources().getDisplayMetrics().density*44);
                }
            });
            scenario.onActivity(a->{try{
                call(a,"showPage","SportsHub");call(a,"sportsSelection","cricket");
                assertNotNull(find(a.getWindow().getDecorView(),"Cricket Tamil"));
                assertNull(find(a.getWindow().getDecorView(),"Football 3"));
                assertNotNull(find(a.getWindow().getDecorView(),"Sports Network"));
            }catch(Exception e){throw new AssertionError(e);}});
            shot("cricket");
        }
    }
}
