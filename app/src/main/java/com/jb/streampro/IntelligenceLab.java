package com.jb.streampro;

import android.os.Debug;
import android.os.SystemClock;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

/** Opt-in, in-memory diagnostics; never records raw requests, URLs, account IDs or exception messages. */
final class IntelligenceLab {
    private static final int CAP=1200;
    private static final ArrayDeque<String[]> events=new ArrayDeque<>();
    private static boolean enabled=false;
    private static long started, cpuStart;
    private static int dropped;
    private static final Set<String> FIELDS=new HashSet<>(Arrays.asList("id","movie_id","season_id","episode_id","name","title","data","items","episodes","episode","result","total_items","max_page_items","last_page","series","season_number","episode_number","is_series","cmd","command","logo","poster","screenshot_uri","description","time","start_timestamp","stop_timestamp","archive","hd","language","country"));
    static synchronized boolean active(){return enabled;}
    static synchronized void start(){events.clear();dropped=0;started=SystemClock.elapsedRealtime();cpuStart=android.os.Process.getElapsedCpuTime();enabled=true;event("session","started","");}
    static synchronized void stop(){event("session","stopped","");enabled=false;}
    static synchronized void clear(){enabled=false;events.clear();dropped=0;started=0;}
    static synchronized int count(){return events.size();}
    private static String atom(String value){return value!=null&&value.matches("[A-Za-z0-9_ .:/+\\-]{1,160}")?value:"unknown";}
    static String numberId(String v){return v!=null&&v.matches("[0-9]{1,12}")?v:"unknown";}
    // Event details are assembled solely from validated IDs, numbers and fixed strings by callers.
    static synchronized void event(String group,String label,String details){
        if(!enabled)return;
        if(events.size()>=CAP){events.removeFirst();dropped++;}
        events.addLast(new String[]{Long.toString(SystemClock.elapsedRealtime()-started),atom(group),atom(label),details==null?"":details});
    }
    private static String type(Object o){return o==null||o==JSONObject.NULL?"null":o instanceof JSONObject?"object":o instanceof JSONArray?"array":o instanceof Number?"number":o instanceof Boolean?"boolean":"string";}
    private static void shape(Object data,Map<String,Integer> types,int depth){
        if(depth>4||data==null)return;
        if(data instanceof JSONObject){JSONObject o=(JSONObject)data;int unknown=0;Iterator<String> it=o.keys();while(it.hasNext()){String key=it.next();if(!FIELDS.contains(key)){unknown++;continue;}Object val=o.opt(key);String field=key+":"+type(val);types.put(field,types.getOrDefault(field,0)+1);if(Arrays.asList("data","items","episodes","episode","result").contains(key))shape(val,types,depth+1);}
            if(unknown>0)types.put("unknown_fields",types.getOrDefault("unknown_fields",0)+unknown);
        }else if(data instanceof JSONArray){JSONArray arr=(JSONArray)data;for(int i=0;i<Math.min(arr.length(),20);i++)shape(arr.opt(i),types,depth+1);}
    }
    static void response(String api,String action,Object data,int bytes,long elapsed){
        if(!active())return;
        if(!Arrays.asList("itv","vod").contains(api)||!Arrays.asList("get_genres","get_all_channels","get_ordered_list","get_categories","get_short_epg","create_link").contains(action))return;
        Map<String,Integer> fields=new TreeMap<>();shape(data,fields,0);
        JSONObject env=data instanceof JSONObject?(JSONObject)data:null;
        JSONArray rows=data instanceof JSONArray?(JSONArray)data:env==null?null:env.optJSONArray("data");
        String detail="ms="+elapsed+";bytes="+bytes+";type="+type(data)+";rows="+(rows==null?-1:rows.length());
        if(env!=null)for(String k:new String[]{"total_items","max_page_items","last_page"}){int n=env.optInt(k,-1);if(n>=0)detail+=";"+k+"="+n;}
        event("api",api+"."+action,detail+";field_types="+fields);
    }
    static void http(String api,String action,int code,long elapsed){
        if(Arrays.asList("itv","vod").contains(api)&&Arrays.asList("get_genres","get_all_channels","get_ordered_list","get_categories","get_short_epg","create_link").contains(action))event("api",api+"."+action,"http="+code+";ms="+elapsed);
    }
    static void failure(String group,Throwable error){event(group,"error","class="+atom(error.getClass().getSimpleName()));}
    static String codec(String v){return v!=null&&v.matches("[A-Za-z0-9.,_ /+\\-]{1,100}")?v:"unknown";}
    static void memory(){Runtime rt=Runtime.getRuntime();event("performance","memory","java_used_bytes="+(rt.totalMemory()-rt.freeMemory())+";java_max_bytes="+rt.maxMemory()+";native_allocated_bytes="+Debug.getNativeHeapAllocatedSize()+";process_cpu_ms="+Math.max(0,android.os.Process.getElapsedCpuTime()-cpuStart));}
    private static String csv(String v){return "\""+v.replace("\"","\"\"").replace("\r"," ").replace("\n"," ")+"\"";}
    private static void entry(ZipOutputStream zip,String name,String body)throws IOException{zip.putNextEntry(new ZipEntry(name));zip.write(body.getBytes(StandardCharsets.UTF_8));zip.closeEntry();}
    static synchronized File export(File cache)throws IOException{
        if(started==0)throw new IOException("No capture");
        if(enabled)memory();
        File dir=new File(cache,"catalogue_share");if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("No folder");
        File out=new File(dir,"jb_diagnostics.zip");
        try(ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(out)))){
            entry(zip,"README.txt","JB Stream Pro 0.7.0 diagnostic capture\nEvents: "+events.size()+"\nDropped oldest events: "+dropped+"\nCapture running: "+enabled+"\nOnly app-observed metadata and numeric IDs. No account responses, URLs, MACs, raw HTTP payloads, headers, passwords, or token values.\nNo system-wide logcat, packet capture or raw manifests. Missing events mean not observed, not necessarily unsupported.\n");
            for(String group:new String[]{"api","playback","performance","remote","session","artwork","epg","app"}){
                StringBuilder b=new StringBuilder("elapsed_ms,event,details\n");
                for(String[] e:events)if(group.equals(e[1]))b.append(csv(e[0])).append(',').append(csv(e[2])).append(',').append(csv(e[3])).append('\n');
                entry(zip,group+".csv",b.toString());
            }
        }return out;
    }
}
