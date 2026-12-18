package com.jb.streampro;
import org.junit.Test;
import static org.junit.Assert.*;
public class CuratedRouteTest {
 @Test public void singingInGeneralDirectory(){assertTrue(CuratedRoute.matches("show","singing","TAMIL TV SHOWS","Super Singer Junior 10",""));assertTrue(CuratedRoute.matches("show","singing","TAMIL TV SHOWS","Sun Singer",""));assertTrue(CuratedRoute.matches("show","singing","TAMIL WEB SERIES","Sa Re Ga Ma Pa",""));}
 @Test public void unrelatedSeriesNotSinging(){assertFalse(CuratedRoute.matches("show","singing","NETFLIX | TAMIL SERIES","Action Thriller",""));assertFalse(CuratedRoute.matches("show","singing","TAMIL TV SHOWS","Cooku with Comali",""));}
 @Test public void selectedSerialNetwork(){assertTrue(CuratedRoute.matches("serial","sun","TAMIL SUN TV SERIALS","Kayal",""));assertFalse(CuratedRoute.matches("serial","vijay","TAMIL SUN TV SERIALS","Kayal",""));assertFalse(CuratedRoute.matches("serial","sun","TAMIL TV SHOWS","Super Singer",""));}
 @Test public void genreAndOther(){assertTrue(CuratedRoute.matches("show","dance","TAMIL TV SHOWS","Jodi",""));assertTrue(CuratedRoute.matches("serial","other","TAMIL TV SERIALS","Unlabelled display title",""));assertEquals(0,CuratedRoute.singingPriority("Super Singer"));}
}
