package com.jb.streampro;
import org.junit.Test;
import static org.junit.Assert.*;

public class VerifiedPostersTest {
    @Test public void allReviewedCatalogueTitlesHaveExactYearAndNetworkMatches(){
        assertEquals(244,VerifiedPosters.all().size());
        for(VerifiedPosters.Match row:VerifiedPosters.all()){
            String hint=TamilSchedules.lookup(row.title,row.year);
            if(!hint.isEmpty())assertEquals(row.title,row.network,hint);
            assertSame(row,VerifiedPosters.findForCatalogue(row.title,row.year,""));
            assertSame(row,VerifiedPosters.find(row.title,row.year,row.network));
            assertNull(VerifiedPosters.find(row.title,"1993",row.network));
            assertNull(VerifiedPosters.find(row.title,row.year,"other"));
            assertTrue(ArtworkSources.valid(ArtworkSources.uri(row.url),false));
        }
    }
    @Test public void seasonsAndMissingArtworkRemainSeparate(){
        VerifiedPosters.Match senior2022=VerifiedPosters.findForCatalogue("SaReGaMaPa Seniors","2022","");
        VerifiedPosters.Match senior2024=VerifiedPosters.findForCatalogue("SAREGAMAPA Seniors (TAMil)","2024","");
        assertNotNull(senior2022);assertNotNull(senior2024);
        assertNotEquals(senior2022.url,senior2024.url);
        assertNotNull(VerifiedPosters.findForCatalogue("Siragugal","2026","sun"));
        assertNull(VerifiedPosters.findForCatalogue("Siragugal","2019","sun"));
        assertNotNull(VerifiedPosters.findForCatalogue("Kurinji - Highlights","2026","sun"));
        assertNull(VerifiedPosters.findForCatalogue("Thirumagal","2020","colors"));
        assertNotNull(VerifiedPosters.findForCatalogue("Kireedam (Tamil)","2026",""));
        assertNull(VerifiedPosters.findForCatalogue("Kireedam (Tamil)","2007",""));
        assertNotNull(VerifiedPosters.findForCatalogue("Siren Trailer and Audio Launch","2024",""));
        assertNotNull(VerifiedPosters.findForCatalogue("Company","2024",""));
        assertNotNull(VerifiedPosters.findForCatalogue("Crime Patrol - Tamil","2026",""));
        assertNotNull(VerifiedPosters.findForCatalogue("Crime Patrol - Kuttrangal Tharum Echarikkai","2026",""));
        assertNotEquals(VerifiedPosters.findForCatalogue("Crime Patrol - Tamil","2026","").url, VerifiedPosters.findForCatalogue("Crime Patrol - Kuttrangal Tharum Echarikkai","2026","").url);
        assertNotNull(VerifiedPosters.findForCatalogue("Sa Re Ga Ma Pa 500","2026",""));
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
