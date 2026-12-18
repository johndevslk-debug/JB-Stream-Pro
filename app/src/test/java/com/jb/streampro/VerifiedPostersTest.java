package com.jb.streampro;
import org.junit.Test;
import static org.junit.Assert.*;

public class VerifiedPostersTest {
    @Test public void allFourteenActualCatalogueTitlesHaveExactNetworkAndYearMatches(){
        assertEquals(14,VerifiedPosters.all().size());
        for(VerifiedPosters.Match row:VerifiedPosters.all()){
            assertEquals(row.title,row.network,TamilSchedules.lookup(row.title,row.year));
            assertSame(row,VerifiedPosters.find(row.title,row.year,row.network));
            assertNull(VerifiedPosters.find(row.title,"1993",row.network));
            assertNull(VerifiedPosters.find(row.title,row.year,"other"));
            assertTrue(ArtworkSources.valid(ArtworkSources.uri(row.url),false));
        }
    }
    @Test public void nameCollisionAndMissingMetadataNeverGuess(){
        assertNull(VerifiedPosters.find("Thalattu","1993","sun"));
        assertNull(VerifiedPosters.find("Priyamana Thozhi","2003","sun"));
        assertNull(VerifiedPosters.find("Sundari","2021","colors"));
        assertNull(VerifiedPosters.find("Meera Tamil","","colors"));
        assertNull(VerifiedPosters.find("Thirumagal","2020",""));
        assertSame(VerifiedPosters.find("Abhiyum Naanum","2020","sun"),VerifiedPosters.find("Abiyum Naanum","2020","sun"));
    }
}
