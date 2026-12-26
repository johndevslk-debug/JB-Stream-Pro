package com.jb.streampro;
import org.junit.Test;
import static org.junit.Assert.*;
public class TvDemoTest {
 @Test public void galaxyS24UltraOriginalIsSixteenByNine(){
  assertArrayEquals(new int[]{2560,1440},TvDemo.box(3120,1440,false));
  assertArrayEquals(new int[]{1920,1080},TvDemo.box(2340,1080,false));
  assertEquals(426,TvDemo.density(2560,1440));
  assertEquals(320,TvDemo.density(1920,1080));
 }
 @Test public void fullScreenUsesWholeDisplayWithOneScale(){
  assertArrayEquals(new int[]{3120,1440},TvDemo.box(3120,1440,true));
  assertEquals(426,TvDemo.density(3120,1440));
 }
 @Test public void narrowerDisplaysStillFitTheTvWidth(){
  assertArrayEquals(new int[]{2560,1440},TvDemo.box(2560,1600,false));
  int dpi=TvDemo.density(2560,1600);
  assertTrue(2560*160/dpi>=960);
 }
}
