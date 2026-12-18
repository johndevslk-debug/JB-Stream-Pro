package com.jb.streampro;

import android.app.Dialog;
import android.graphics.drawable.BitmapDrawable;
import android.widget.ImageView;
import android.widget.LinearLayout;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.lang.reflect.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ArtworkUiTest {
    @Test public void realActivityBindsRedirectedPosterAndExplicitMissingState()throws Exception{
        try(ArtworkStoreTest.TestServer fixture=new ArtworkStoreTest.TestServer();
            ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            ImageView[] views=new ImageView[13];
            scenario.onActivity(a->{try{
                Field welcome=MainActivity.class.getDeclaredField("welcomeIntro");welcome.setAccessible(true);
                if(welcome.get(a) instanceof Dialog)((Dialog)welcome.get(a)).dismiss();
                Field client=MainActivity.class.getDeclaredField("client");client.setAccessible(true);
                PortalClient portal=new PortalClient("https://example.invalid/","02:00:00:00:00:01");client.set(a,portal);
                Field accepted=MainActivity.class.getDeclaredField("httpPlaybackAccepted");accepted.setAccessible(true);accepted.set(a,true);
                LinearLayout root=new LinearLayout(a);root.setOrientation(LinearLayout.VERTICAL);a.setContentView(root);
                Method load=MainActivity.class.getDeclaredMethod("loadArtwork",PortalClient.class,PortalClient.Movie.class,ImageView.class,int.class,int.class);load.setAccessible(true);
                for(int i=0;i<views.length;i++){
                    views[i]=new ImageView(a);root.addView(views[i],new LinearLayout.LayoutParams(120,180));
                    JSONObject row=new JSONObject().put("id",i+1).put("name","Fixture title "+i);
                    if(i<12)row.put("poster",fixture.url("/redirect")+"#"+i);
                    load.invoke(a,portal,new PortalClient.Movie(row),views[i],120,180);
                }
                assertTrue(views[12].getDrawable() instanceof ArtworkPlaceholder);
            }catch(Exception failure){throw new AssertionError(failure);}});
            AtomicBoolean ready=new AtomicBoolean();
            for(int attempt=0;attempt<40&&!ready.get();attempt++){
                Thread.sleep(200);
                scenario.onActivity(a->{boolean all=true;for(int i=0;i<12;i++)if(!(views[i].getDrawable() instanceof BitmapDrawable))all=false;ready.set(all);});
            }
            assertTrue("Every supplied poster should load into the actual UI",ready.get());
            scenario.onActivity(a->{try{
                Field client=MainActivity.class.getDeclaredField("client");client.setAccessible(true);client.set(a,null);
            }catch(Exception failure){throw new AssertionError(failure);}});
        }
    }
}
