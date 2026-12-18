package com.jb.streampro;
import java.net.URI;
import java.util.*;
import org.json.*;
import org.junit.Test;
import static org.junit.Assert.*;
public class ArtworkSourcesTest {
    @Test public void multipleFieldsAndNestedUrlsRetained()throws Exception{
        JSONObject row=new JSONObject().put("id","401").put("name","Sample serial").put("cmd","original command")
            .put("screenshot_uri","images/title one.jpg").put("poster","https://cdn.example/poster.webp")
            .put("poster_url","https://cdn.example/poster.webp").put("cover",new JSONObject().put("large","https://cdn.example/cover.png"))
            .put("images",new JSONArray().put("https://cdn.example/alternate.jpg"));
        PortalClient.Movie item=new PortalClient.Movie(row);
        assertEquals(Arrays.asList("https://cdn.example/poster.webp","images/title one.jpg","https://cdn.example/cover.png","https://cdn.example/alternate.jpg"),item.posters);
        assertEquals("401",item.id);assertEquals("original command",item.command);
        PortalClient p=new PortalClient("https://provider.example/portal/load.php","02:00:00:00:00:01");
        assertTrue(p.posterUrls(item).contains("https://provider.example/portal/images/title%20one.jpg"));
    }
    @Test public void redirectsAndIdentityHeadersStaySafe()throws Exception{
        URI from=URI.create("https://provider.example/portal/cover.jpg");
        assertTrue(ArtworkSources.redirectAllowed(from,URI.create("https://cdn.example/cover.webp"),true));
        assertFalse(ArtworkSources.redirectAllowed(from,URI.create("http://cdn.example/cover.webp"),true));
        assertFalse(ArtworkSources.redirectAllowed(from,URI.create("file:///data/private"),true));
        assertFalse(ArtworkSources.redirectAllowed(from,URI.create("https://evil@cdn.example/x"),true));
        PortalClient p=new PortalClient("https://provider.example/portal/load.php","02:00:00:00:00:01");
        assertTrue(p.artworkHeaders(from).containsKey("Cookie"));
        assertTrue(p.artworkHeaders(URI.create("https://cdn.example/cover.jpg")).isEmpty());
        assertTrue(p.artworkHeaders(URI.create("http://provider.example/cover.jpg")).isEmpty());
    }
    @Test public void absentMetadataRemainsAbsent()throws Exception{
        JSONObject row=new JSONObject().put("poster","null").put("screenshot_uri","").put("image",JSONObject.NULL);
        assertTrue(ArtworkSources.candidates(row).isEmpty());
        assertNull(ArtworkSources.resolve("https://provider.example/", "data:image/png;base64,abc"));
    }
}
