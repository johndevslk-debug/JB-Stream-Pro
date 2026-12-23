package com.jb.streampro;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class ReleaseArtworkTest {
    @Test public void moviePathsAreRestricted()throws Exception{
        JSONObject o=new JSONObject().put("poster_path","/film.jpg");
        assertNull(ArtworkSources.film(o));
        o.put("tmdb_id","123");
        assertEquals("https://image.tmdb.org/t/p/w500/film.jpg",ArtworkSources.film(o).url);
        for(String path:new String[]{"//evil.example/a.jpg","/../film.jpg","/film.jpg?token=x","https://example.org/a.jpg"})
            assertNull(ArtworkSources.film(o.put("poster_path",path)));
        assertTrue(ArtworkSources.candidates(new JSONObject().put("movie_image","a.jpg")).contains("a.jpg"));
    }
    @Test public void localArtRequiresIdentity(){
        assertEquals("artwork/48103.webp",LocalPosters.match("28","48103","Super Singer (Tamil)","2026",null).asset);
        assertNull(LocalPosters.match("29","48103","Super Singer (Tamil)","2026",null));
        assertNull(LocalPosters.match("28","48103","Super Singer Junior","2026",null));
        assertNull(LocalPosters.match("28","48103","Super Singer (Tamil)","2024",null));
    }
}
