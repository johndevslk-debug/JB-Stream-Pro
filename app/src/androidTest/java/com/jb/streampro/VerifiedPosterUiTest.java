package com.jb.streampro;

import android.app.Dialog;
import android.graphics.drawable.BitmapDrawable;
import android.widget.ImageView;
import android.widget.LinearLayout;
import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import java.lang.reflect.*;
import java.util.*;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

/** Real independently hosted artwork, not generated fixture images.
 * The catalogue names/year/network are public show metadata. No account or portal credentials.
 */
@RunWith(AndroidJUnit4.class)
public class VerifiedPosterUiTest {
    @Test public void allScreenshotTitlesRenderRealIndependentArtwork() throws Exception{
        try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){
            List<VerifiedPosters.Match> entries=new ArrayList<>(VerifiedPosters.all());
            ImageView[] views=new ImageView[entries.size()];
            scenario.onActivity(a->{try{
                Field welcome=MainActivity.class.getDeclaredField("welcomeIntro");welcome.setAccessible(true);
                if(welcome.get(a) instanceof Dialog)((Dialog)welcome.get(a)).dismiss();
                Field client=MainActivity.class.getDeclaredField("client");client.setAccessible(true);
                PortalClient portal=new PortalClient("https://example.invalid/","02:00:00:00:00:01");client.set(a,portal);
                a.getPreferences(0).edit().putBoolean("verified_external_artwork",true).apply();
                LinearLayout root=new LinearLayout(a);root.setOrientation(LinearLayout.VERTICAL);a.setContentView(root);
                Method load=MainActivity.class.getDeclaredMethod("loadShowArtwork",PortalClient.class,PortalClient.ShowItem.class,String.class,ImageView.class,int.class,int.class);load.setAccessible(true);
                for(int i=0;i<views.length;i++){
                    VerifiedPosters.Match m=entries.get(i);
                    views[i]=new ImageView(a);views[i].setScaleType(ImageView.ScaleType.FIT_CENTER);root.addView(views[i],new LinearLayout.LayoutParams(120,180));
                    JSONObject row=new JSONObject().put("id",i+1).put("name",m.title).put("year",m.year).put("is_series",1);
                    load.invoke(a,portal,new PortalClient.ShowItem(row),m.network,views[i],120,180);
                }
            }catch(Exception e){throw new AssertionError(e);}});
            final List<String> missing=new ArrayList<>();
            for(int attempts=0;attempts<120;attempts++){
                Thread.sleep(1000);
                scenario.onActivity(a->{missing.clear();for(int i=0;i<views.length;i++)if(!(views[i].getDrawable() instanceof BitmapDrawable))missing.add(entries.get(i).title);});
                if(missing.isEmpty())break;
            }
            assertTrue("Artwork not loaded for: "+missing,missing.isEmpty());
        }
    }
}
