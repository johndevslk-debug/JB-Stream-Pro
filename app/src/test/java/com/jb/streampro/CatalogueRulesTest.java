package com.jb.streampro;

import static org.junit.Assert.*;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.util.Arrays;
import org.junit.Test;

public class CatalogueRulesTest {
    private static CatalogueRules.Candidate c(String id,String episode,String cmd,boolean file){return new CatalogueRules.Candidate(id,episode,cmd,file);}
    @Test public void exactMatchWins(){
        assertEquals(1,CatalogueRules.chooseEpisode("7",Arrays.asList(c("99","","a",true),c("7","","b",false))));
    }
    @Test public void fileRecordWithItsOwnIdIsPlayable(){
        assertEquals(0,CatalogueRules.chooseEpisode("7",Arrays.asList(c("501","","cmd",true))));
    }
    @Test public void unrelatedOrEmptyRecordsAreRejected(){
        assertEquals(-1,CatalogueRules.chooseEpisode("7",Arrays.asList(c("8","","x",false),c("501","9","y",true),c("7","","",true))));
    }
    @Test public void zeroTotalDoesNotEndPaging(){
        assertFalse(CatalogueRules.isLastPage(14,false,14,0,1,-1,500));
        assertTrue(CatalogueRules.isLastPage(14,false,28,28,2,-1,500));
        assertTrue(CatalogueRules.isLastPage(0,false,28,-1,3,-1,500));
    }
    @Test public void onlyListingsRetry(){
        assertTrue(CatalogueRules.shouldRetry("get_ordered_list",new SocketTimeoutException(),1));
        assertFalse(CatalogueRules.shouldRetry("get_ordered_list",new SocketTimeoutException(),3));
        assertFalse(CatalogueRules.shouldRetry("create_link",new SocketTimeoutException(),1));
        assertFalse(CatalogueRules.shouldRetry("get_ordered_list",new IOException("Portal denied access."),1));
    }
    @Test public void exportSurvivesOneFailure(){
        assertFalse(CatalogueRules.stopExport(new IOException("timeout"),1));
        assertTrue(CatalogueRules.stopExport(new IOException("timeout"),3));
        assertTrue(CatalogueRules.stopExport(new IOException("Portal denied access."),1));
    }
    @Test public void sportsLabels(){
        assertTrue(CatalogueRules.isSports("Cricket Series"));
        assertFalse(CatalogueRules.isSports("Tamil Movies"));
    }
}
