package com.jb.streampro;
import org.junit.Test;
import static org.junit.Assert.*;
public class CatalogueSyncPolicyTest {
 @Test public void expiryAndRevalidation(){
  long h=CatalogueSyncPolicy.HOUR_MS,now=h*10;
  assertTrue(CatalogueSyncPolicy.fresh(now,now-1,0));
  assertFalse(CatalogueSyncPolicy.fresh(now,now-h,0));
  assertFalse(CatalogueSyncPolicy.fresh(now,now-10,now-5));
  assertFalse(CatalogueSyncPolicy.fresh(now,now+1,0));
  assertFalse(CatalogueSyncPolicy.fresh(now,0,0));
 }
 @Test public void autoSyncWaitsForIdle(){
  long n=CatalogueSyncPolicy.HOUR_MS*2;
  assertTrue(CatalogueSyncPolicy.eligible(true,true,true,false,false,false,n,0));
  assertFalse(CatalogueSyncPolicy.eligible(true,true,true,false,false,true,n,0));
  assertFalse(CatalogueSyncPolicy.eligible(true,false,true,false,false,false,n,0));
  assertFalse(CatalogueSyncPolicy.eligible(false,true,true,false,false,false,n,0));
  assertFalse(CatalogueSyncPolicy.eligible(true,true,true,true,false,false,n,0));
  assertFalse(CatalogueSyncPolicy.eligible(true,true,true,false,true,false,n,0));
  assertFalse(CatalogueSyncPolicy.eligible(true,true,true,false,false,false,n,n-1));
 }
}
