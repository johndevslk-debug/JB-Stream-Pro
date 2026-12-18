package com.jb.streampro;
final class CatalogueSyncPolicy {
    static final long HOUR_MS=60L*60*1000;
    static boolean fresh(long now,long written,long revalidateAfter){
        return written>0&&written>=revalidateAfter&&now>=written&&now-written<HOUR_MS;
    }
    static boolean due(long now,long lastSuccess){
        return lastSuccess<=0||now<lastSuccess||now-lastSuccess>=HOUR_MS;
    }
    static boolean eligible(boolean enabled,boolean foreground,boolean connected,boolean busy,boolean syncing,boolean playing,long now,long lastSuccess){
        return enabled&&foreground&&connected&&!busy&&!syncing&&!playing&&due(now,lastSuccess);
    }
}
