package com.jb.streampro;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;
public class SportsIndexTest {
 @Test public void generalNetworks(){
   assertEquals("",SportsIndex.liveKind("Star Sports 1 Tamil","Tamil Sports"));
   assertEquals("cricket",SportsIndex.liveKind("Willow","Sports"));
   assertEquals("football",SportsIndex.liveKind("Sports HD","English Soccer"));
 }
 @Test public void guideByProgramme(){
   String guide="IPL\n\nUEFA\n\nWimbledon\nMotoGP\nUFC\nNBA\nGolf";
   for(String k:new String[]{"cricket","football","tennis","motorsports","combat","basketball","other"})
     assertFalse(SportsIndex.programme(k,guide).isEmpty());
   assertEquals("",SportsIndex.programme("football","IPL"));
   assertEquals("",SportsIndex.programme("other","No programme guide available."));
   assertEquals("",SportsIndex.programme("tennis",null));
 }
 @Test public void aliasesAndGroups(){
  String[] names={"IPL","UEFA","Wimbledon","MotoGP","UFC","NBA","Golf"};
  String[] keys={"cricket","football","tennis","motorsports","combat","basketball","other"};
  for(int i=0;i<names.length;i++)for(int j=0;j<keys.length;j++)
    assertEquals(i==j,SportsIndex.matches(keys[j],names[i],"English Sports"));
  assertTrue(SportsIndex.matches("cricket","Star Sports 1 Tamil","Sports | Cricket"));
  assertFalse(SportsIndex.matches("football","General Sports","Sports"));
  assertTrue(SportsIndex.matches("other","General Sports","Sports"));
 }
 @Test public void otherVodTileKeepsRemainingSports(){
  for(String name:new String[]{"Wimbledon","MotoGP","UFC","NBA","Golf","General Sports"})
    assertTrue(name,SportsIndex.matches("more",name,"Sports"));
  assertFalse(SportsIndex.matches("more","IPL","Sports"));
  assertFalse(SportsIndex.matches("more","UEFA","Sports"));
 }
 @Test public void unlabelledCricketAndFootballOnly(){
  assertTrue(TamilPackages.permittedReplay("IPL Highlights","Cricket Sports",""));
  assertTrue(TamilPackages.permittedReplay("UEFA Final","Sports",""));
  assertFalse(TamilPackages.permittedReplay("Wimbledon Final","Tennis Sports",""));
  assertFalse(TamilPackages.permittedReplay("IPL Highlights Hindi","Cricket Sports",""));
  assertFalse(TamilPackages.permittedReplay("IPL Highlights [TEL]","Cricket Sports",""));
  assertFalse(TamilPackages.permittedReplay("IPL Highlights","Cricket Sports","French"));
 }
 @Test public void replaysAndSeries()throws Exception{
  JSONObject row=new JSONObject().put("name","IPL Highlights").put("is_series",1);
  assertTrue(SportsIndex.accepts("cricket","Tamil TV Shows",new PortalClient.ShowItem(row)));
  assertTrue(SportsIndex.accepts("sports_vods","English Sports",new PortalClient.ShowItem(row)));
  assertFalse(SportsIndex.accepts("football","English Sports",new PortalClient.ShowItem(row)));
  assertFalse(SportsIndex.accepts("sports_vods","Tamil Web Series",new PortalClient.ShowItem(row.put("name","Perilloor Premier League"))));
  assertFalse(SportsIndex.accepts("sports_vods","Tamil TV Shows",new PortalClient.ShowItem(row.put("name","Drama"))));
  assertFalse(SportsIndex.accepts("sports_vods","English Sports",new PortalClient.ShowItem(row.put("language","Hindi"))));
 }
}
