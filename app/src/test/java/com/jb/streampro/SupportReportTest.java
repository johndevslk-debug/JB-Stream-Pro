package com.jb.streampro;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;

public class SupportReportTest {
    private ChannelHealthCheck.Row row(String name,String stage,String result,int code){
        PortalClient.Channel c=new PortalClient.Channel(name,"never-export-me","73","T","Tamil");
        return new ChannelHealthCheck.Row(c,"T","2026-12-24T10:00:00Z",stage,result,code,0,0,-1,false,"","","","",0,0,"","","","private","private");
    }
    @Test public void separateMissingFromOtherFailures(){
        List<ChannelHealthCheck.Row> rows=Arrays.asList(row("Works","playback","PLAYABLE",-1),row("Slow","playback","PLAYBACK_TIMEOUT",-1),row("Gone","playback","UNAVAILABLE",404));
        String csv=SupportReport.csv(rows,131);
        assertEquals(2,SupportReport.failed(rows).size());assertFalse(csv.contains("Works"));assertTrue(csv.indexOf("Gone")<csv.indexOf("Slow"));
        assertTrue(csv.contains("Partial"));assertTrue(csv.contains("Missing stream target"));assertTrue(csv.contains("Timeout"));
        assertFalse(csv.contains("never-export-me"));assertFalse(csv.contains("private"));
    }
    @Test public void accessAndRedirectAreNotDead(){
        assertFalse(SupportReport.missing(row("Portal","resolve","UNAVAILABLE",404)));
        assertTrue(SupportReport.missing(row("Feed","playback","UNAVAILABLE",410)));
        assertEquals("Redirect",SupportReport.issue(row("Moved","playback","HTTP_ERROR",301)));
        assertEquals("Session or rate limit",SupportReport.issue(row("Stop","playback","ACCESS_DENIED",403)));
        assertEquals("Session or rate limit",SupportReport.issue(row("Slow","playback","RATE_LIMIT",429)));
    }
    @Test public void completedAndPrivate(){
        String s=SupportReport.csv(Collections.singletonList(row("News, \"TV\"","playback","HTTP_ERROR",301)),1);
        assertTrue(s.contains("All selected tested"));assertTrue(s.contains("News, \"\"TV\"\""));
        for(String value:new String[]{"http://example.invalid/channel?data=abc","aa:bb:cc:dd:ee:ff","token=test","PASSWORD=secret","rtsp://invalid"})assertEquals("\"[redacted]\"",SupportReport.quote(value));
        assertTrue(SupportReport.quote(" \t=42").startsWith("\"'="));
        assertEquals("\"தமிழ்\"",SupportReport.quote("தமிழ்"));
    }
    @Test public void allPlayed(){
        assertTrue(SupportReport.failed(Collections.singletonList(row("OK","playback","PLAYABLE",-1))).isEmpty());
    }
}
