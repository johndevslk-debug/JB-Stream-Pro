package com.jb.streampro;
import org.junit.Test;
import static org.junit.Assert.*;

public class CatalogueLogoCoverageTest {
    @Test public void coveredBrandVariantsAndRepresentativeUnmatchedNames() {
        String[][] expected={
        {"TAMIL ONE HD","channel:tamil one"},
        {"TVI HD","channel:tvi"},
        {"TET HD","channel:tet"},
        {"STAR VIJAY HD IN","channel:star vijay"},
        {"STAR VIJAY HD US","channel:star vijay"},
        {"SUN TV HD IN","channel:sun tv"},
        {"SUN TV HD US","channel:sun tv"},
        {"COLORS TAM HD IN","channel:colors tam"},
        {"COLORS TAM HD US","channel:colors tam"},
        {"ZEE TAM HD IN","channel:zee tam"},
        {"ZEE TAM HD US","channel:zee tam"},
        {"ZEE THIRAI HD","channel:zee thirai"},
        {"KTV HD IN","channel:ktv"},
        {"KTV HD US","channel:ktv"},
        {"SUN MUSIC HD IN","channel:sun music"},
        {"SUN MUSIC HD US","channel:sun music"},
        {"SONY VIZHA 4K","channel:sony vizha"},
        {"SONY PIX HD TAM","channel:sony pix"},
        {"STAR MOVIES HD TAM","channel:star movies"},
        {"BBC EARTH HD TAM","channel:bbc earth"},
        {"NAT GEO HD TAM","channel:nat geo"},
        {"NATIONAL GEO WILD HD TAM","channel:national geo wild"},
        {"HISTORY TV 18 HD TAM","channel:history tv 18"},
        {"IBC HD","channel:ibc"},
        {"IBC BAKTHI HD","channel:ibc bakthi"},
        {"STAR VIJAY SUPER INDIA","channel:star vijay super"},
        {"RAJ TV IN","channel:raj tv"},
        {"RAJ TV US","channel:raj tv"},
        {"RAJ DIGITAL PLUS IN","channel:raj digital plus"},
        {"RAJ DIGITAL PLUS US","channel:raj digital plus"},
        {"RAJ MUSIC","channel:raj music"},
        {"RAJ NEWS 24X7","channel:raj news 24x7"},
        {"JAYA TV IN","channel:jaya tv"},
        {"JAYA TV US","channel:jaya tv"},
        {"JAYA TV CA","channel:jaya tv"},
        {"JAYA MAX IN","channel:jaya max"},
        {"JAYA MAX US","channel:jaya max"},
        {"JAYA PLUS IN","channel:jaya plus"},
        {"JAYA PLUS US","channel:jaya plus"},
        {"JAYA MOVIES IN","channel:jaya movies"},
        {"JAYA MOVIES US","channel:jaya movies"},
        {"PUTHIYA THALAIMURAI","channel:puthiya thalaimurai"},
        {"NEWS7 TAMIL","channel:news7 tamil"},
        {"MAKKAL TV","channel:makkal tv"},
        {"THANTHI TV","channel:thanthi tv"},
        {"ADITHYA TV IN","channel:adithya tv"},
        {"SUN NEWS","channel:sun news"},
        {"SEITHIGAL TV","channel:seithigal tv"},
        {"SRI SANKARA TAMIL","channel:sri sankara tamil"},
        {"KALAIGNAR TV","channel:kalaignar tv"},
        {"SIRIPPOLI TV","channel:sirippoli tv"},
        {"ISAI ARUVI","channel:isai aruvi"},
        {"MURASU","channel:murasu"},
        {"CAPTAIN TV","channel:captain tv"},
        {"CAPTAIN NEWS","channel:captain news"},
        {"TUNE 6","channel:tune 6"},
        {"STAR SPORTS 1 TAMIL 4K","channel:star sports 1 tamil"},
        {"IBC 24 4K",null},
        {"BIGG BOSS TAMIL 24HRS 4K",null},
        {"TAMIL CINEMANIA 1 FHD",null},
        {"TAMIL ACTORS VIJAY MOVIES",null},
        {"TAMIL NETFLIX CINEMA",null},
        {"EET TV HD",null},
        {"AATHI TV",null}
        };
        int matched=0;
        for(String[] row:expected){
            ExternalArtworkRef ref=VerifiedChannelLogos.find(row[0],"Tamil","TAMIL");
            if(row[1]==null){assertNull(row[0],ref);continue;}
            assertNotNull(row[0],ref);assertEquals(row[0],row[1],ref.scope);
            assertTrue(row[0],ref.url.startsWith("https://"));matched++;
        }
        assertEquals(64,expected.length);assertEquals(57,matched);
    }
    @Test public void rejectForeignAndCustomAmbiguities(){
        assertNull(VerifiedChannelLogos.find("KTV ETHRA","Arabic","KUWAIT"));
        assertNull(VerifiedChannelLogos.find("TVI HD","Portuguese","Portugal"));
        assertNull(VerifiedChannelLogos.find("TVI FICCAO","","TAMIL"));
        assertNull(VerifiedChannelLogos.find("IBC 24 4K","","TAMIL"));
        assertNull(VerifiedChannelLogos.find("RAJ NEWS MALAYALAM","","TAMIL"));
        assertEquals("channel:star vijay super",VerifiedChannelLogos.find("STAR VIJAY SUPER INDIA","Tamil","TAMIL").scope);
        assertEquals("channel:national geo wild",VerifiedChannelLogos.find("NAT GEO WILD HD TAM","Tamil","TAMIL").scope);
    }
}
