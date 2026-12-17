package com.jb.streampro;

import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import androidx.media3.ui.PlayerView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.*;
import java.util.concurrent.atomic.AtomicReference;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ShowProbeTest {
    @Test public void renderedPlaybackAndMissingFile()throws Exception{
        Instrumentation ins=InstrumentationRegistry.getInstrumentation();
        Context context=ins.getTargetContext();
        File clip=new File(context.getCacheDir(),"fixture.mp4");
        try(InputStream in=ins.getContext().getAssets().open("test-show.mp4");
            OutputStream out=new FileOutputStream(clip)){
            byte[] buf=new byte[8192];int n;
            while((n=in.read(buf))!=-1)out.write(buf,0,n);
        }
        Intent launch=new Intent(context,ShowQaActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        ShowQaActivity activity=(ShowQaActivity)ins.startActivitySync(launch);
        try{
            AtomicReference<PlayerView> surface=new AtomicReference<>();
            ins.runOnMainSync(()->{
                PlayerView v=new PlayerView(activity);
                v.setUseController(false);
                activity.setContentView(v);
                surface.set(v);
            });
            ins.waitForIdleSync();
            ShowReport.Result good;
            try(FixturePortal fixture=new FixturePortal(clip)){
                fixture.client.connectShowsOnly(s->{});
                AtomicReference<ShowAudit.Pick> chosen=new AtomicReference<>();
                ShowAudit audit=new ShowAudit(fixture,new ShowAudit.Listener(){
                    public void check(){}
                    public void announce(String phase,int index,int count,String title){}
                    public void problem(String show,String season,String reason){fail(reason);}
                    public void test(ShowAudit.Pick p){assertTrue(chosen.compareAndSet(null,p));}
                });
                assertEquals(1,audit.superSingerCheck());
                ShowAudit.Pick p=chosen.get();
                assertNotNull(p);
                assertEquals("40",p.episode.id);
                String link=fixture.client.resolveShow(p.category,p.showId,p.seasonId,p.episode,p.number,true);
                assertEquals("SERIES_ID",fixture.client.lastLookupMode);
                assertEquals(1,fixture.fileLookups);
                assertEquals(1,fixture.linkRequests);
                good=new ShowProbe(surface.get()).play(link);
                assertTrue(fixture.videoRequests>0);
                assertNull(fixture.failure);
            }
            assertTrue(good.reason,good.passed());
            assertTrue(good.ready>=0&&good.frame&&good.advanced>=1500);
            assertEquals(320,good.width);
            System.out.println("Synthetic playback. Frame="+good.frame+" advanced_ms="+good.advanced);
            assertTrue(clip.delete());
            ShowReport.Result bad=new ShowProbe(surface.get()).play(Uri.fromFile(clip).toString());
            assertFalse(bad.passed());
            assertFalse(bad.frame);
            assertTrue(bad.reason,bad.playerCode>0);
            ins.runOnMainSync(()->assertNull(surface.get().getPlayer()));
        }finally{
            ins.runOnMainSync(activity::finish);
            clip.delete();
        }
    }
}
