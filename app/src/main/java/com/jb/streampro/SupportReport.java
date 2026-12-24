package com.jb.streampro;

import java.util.*;

/** A technician sees provider identities and test evidence only. Never serialize commands or links. */
final class SupportReport {
    private SupportReport(){}
    static String issue(ChannelHealthCheck.Row row){
        if("PLAYABLE".equals(row.result))return "";
        if(row.http==404||row.http==410)return "playback".equals(row.stage)?"Missing stream target":"Missing portal endpoint";
        if("ACCESS_DENIED".equals(row.result)||"RATE_LIMIT".equals(row.result))return "Session or rate limit";
        if(row.http>=300&&row.http<400)return "Redirect";
        if(row.result.endsWith("TIMEOUT"))return "Timeout";
        switch(row.result){
            case "SERVER_ERROR": return "Server error";
            case "READY_NO_PROGRESS": return "Stalled on startup";
            case "PLAYBACK_ERROR": return "Player error";
            case "RESOLUTION_ERROR": return "Link resolution failed";
            default:return "Request failed";
        }
    }
    static boolean missing(ChannelHealthCheck.Row r){return "Missing stream target".equals(issue(r));}
    private static String action(ChannelHealthCheck.Row row){
        switch(issue(row)){
            case "Missing stream target":return "Retest the stream target and check the channel mapping";
            case "Missing portal endpoint":return "Check the portal endpoint before reviewing the feed";
            case "Redirect":return "Check the redirect destination and player compatibility";
            case "Session or rate limit":return "Verify session permissions and request limits before retesting";
            case "Timeout":return "Check request latency and retest startup";
            case "Stalled on startup":return "Verify that playback advances after startup";
            case "Server error":return "Check server logs for the test time";
            default:return "Retest and compare server logs with player diagnostics";
        }
    }
    static String quote(String raw){
        String v=raw==null?"":raw.replaceAll("[\\p{Cntrl}\\p{Cf}\\p{Z}]+"," ").trim();
        if(v.matches("(?i).*(?:[a-z][a-z0-9+.-]*://|(?:[a-f0-9]{2}[:-]){5}[a-f0-9]{2}|(?:user(?:name)?|pass(?:word)?|token|mac|cmd|auth|key|signature)\\s*[=:]|bearer\\s+).*"))v="[redacted]";
        if(!v.isEmpty()&&"=+-@".indexOf(v.charAt(0))>=0)v="'"+v;
        return "\""+v.replace("\"","\"\"")+"\"";
    }
    static List<ChannelHealthCheck.Row> failed(List<ChannelHealthCheck.Row> rows){
        List<ChannelHealthCheck.Row> errors=new ArrayList<>();
        for(ChannelHealthCheck.Row r:rows)if(!issue(r).isEmpty())errors.add(r);
        errors.sort(Comparator.comparingInt(r->missing(r)?0:1));
        return errors;
    }
    static String csv(List<ChannelHealthCheck.Row> rows,int target){
        StringBuilder out=new StringBuilder("\uFEFFprovider_id,channel,test_utc,stage,observation,http_status,result,suggested_action,tested,selected,coverage,retest_status,technician_notes\r\n");
        for(ChannelHealthCheck.Row r:failed(rows)){
            String[] fields={r.id,r.name,r.testTime,r.stage,issue(r),r.http>0?String.valueOf(r.http):"",r.result,action(r),
                String.valueOf(rows.size()),String.valueOf(target),rows.size()==target?"All selected tested":"Partial","Pending",""};
            for(int i=0;i<fields.length;i++){if(i>0)out.append(',');out.append(quote(fields[i]));}
            out.append("\r\n");
        }
        return out.toString();
    }
}
