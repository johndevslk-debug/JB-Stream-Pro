package com.jb.streampro;
import java.util.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class ChannelArtworkTest {
    @Test public void eightSunCatalogueEntriesMapToTheCorrectBrand(){
        String[][] pairs={{"SUN TV HD IN","1suntv-logo.jpg"},{"SUN TV HD US","1suntv-logo.jpg"},{"KTV HD IN","3ktv-logo.jpg"},{"KTV HD US","3ktv-logo.jpg"},{"SUN MUSIC HD IN","9sun-music-logo.jpg"},{"SUN MUSIC HD US","9sun-music-logo.jpg"},{"SUN NEWS","10sun-news-logo.jpg"},{"ADITHYA TV IN","13adithya-logo.jpg"}};
        for(String[] pair:pairs){ExternalArtworkRef match=VerifiedChannelLogos.find(pair[0],"Tamil","TAMIL");assertNotNull(pair[0],match);assertTrue(pair[0],match.url.endsWith(pair[1]));}
        assertNull(VerifiedChannelLogos.find("KTV ETHRA","Arabic","KUWAIT"));assertNull(VerifiedChannelLogos.find("KTV HD KW","","Tamil"));
        assertNull(VerifiedChannelLogos.find("SUN TV HD EXTRA","Tamil","Tamil"));assertNull(VerifiedChannelLogos.find("SUN TV HD IN","Telugu","Tamil"));
    }
    @Test public void alternateProviderLogoFieldsSurviveParsingAndResolve()throws Exception{
        JSONObject row=new JSONObject().put("logo","https://cdn.example/old.png")
          .put("logo_url","https://cdn.example/new.png").put("icon",new JSONObject().put("url","icons/third.png"))
          .put("logos",new JSONArray().put("https://cdn.example/new.png").put("https://cdn.example/fourth.png"));
        PortalClient.Channel channel=new PortalClient.Channel("SUN TV HD IN","unchanged","id","genre","Tamil",ArtworkSources.channelCandidates(row));
        assertEquals(4,channel.logos.size());assertEquals("unchanged",channel.command);
        PortalClient portal=new PortalClient("https://provider.example/portal/load.php","02:00:00:00:00:01");
        assertTrue(portal.channelLogoUrls(channel).contains("https://provider.example/portal/icons/third.png"));
        assertEquals(4,portal.channelLogoUrls(channel).size());
    }
}
