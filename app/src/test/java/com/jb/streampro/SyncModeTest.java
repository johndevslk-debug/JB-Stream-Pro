package com.jb.streampro;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class SyncModeTest {
 private Map<String,String> folders(){
    Map<String,String> f=new LinkedHashMap<>();
    f.put("*","All movies");f.put("1","Tamil Movies");f.put("2","TAMIL TV SHOWS");
    f.put("3","Tamil Web Series");f.put("4","English Sports");f.put("5","Hindi Movies");
    return f;
 }
 @Test public void routineRefreshAvoidsEpisodeWalk(){
    for(SyncMode mode:new SyncMode[]{SyncMode.QUICK,SyncMode.LIVE}){
        assertTrue(mode.live);assertFalse(mode.deep);assertTrue(mode.selected(folders()).isEmpty());
    }
    assertTrue(SyncMode.QUICK.index);assertFalse(SyncMode.LIVE.index);
 }
 @Test public void targetedRefreshIsScoped(){
    assertEquals(Collections.singleton("1"),SyncMode.MOVIES.selected(folders()).keySet());
    assertEquals(Arrays.asList("2","3"),new ArrayList<>(SyncMode.SHOWS.selected(folders()).keySet()));
    assertEquals(Arrays.asList("1","2","3","4"),new ArrayList<>(SyncMode.FULL.selected(folders()).keySet()));
    assertFalse(SyncMode.MOVIES.live);assertFalse(SyncMode.SHOWS.live);
 }
 @Test public void automaticStartupUsesCachedRoots(){
    assertFalse(new AutoCatalogue(folders()).forceRoots);
    assertTrue(new AutoCatalogue(folders(),true).forceRoots);
    assertEquals(2,new DeepCatalogue(SyncMode.SHOWS.selected(folders())).queue.size());
 }
}
