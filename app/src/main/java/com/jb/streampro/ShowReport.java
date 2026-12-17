package com.jb.streampro;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.*;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Private, append-only progress. No raw exceptions, credentials, playback links or commands. */
final class ShowReport {
    static final String HEADER="utc,show,season,episode,stage,result,http,player_code,first_frame,advanced_ms,startup_ms,width,height,candidates,matching_ids,nonempty_commands,returned_show_id,returned_season_id,same_title,link_match,file_rows,series_refs,episode_refs,conflicting_refs,restricted_rows";
    static final class Result {
        String stage,reason,mode="";
        int http,playerCode,width,height;
        boolean frame;
        long advanced,ready=-1;
        PortalClient.EpisodeLookupFailure detail;
        Result(String stage,String reason){this.stage=stage;this.reason=reason;}
        boolean passed(){return "PLAYED".equals(reason)&&frame&&advanced>=1500;}
    }
    static String failure(Exception e){
        if(e instanceof PortalClient.EpisodeLookupFailure)return ((PortalClient.EpisodeLookupFailure)e).reason;
        if(e instanceof SocketTimeoutException)return "NETWORK_TIMEOUT";
        if(e instanceof UnknownHostException||e instanceof ConnectException)return "CONNECTION_ERROR";
        if(e instanceof javax.net.ssl.SSLException)return "TLS_ERROR";
        String m=String.valueOf(e.getMessage());
        if(m.startsWith("Portal denied"))return "ACCESS_DENIED";
        if(m.startsWith("Portal rate limit"))return "RATE_LIMIT";
        if(m.startsWith("Connect your authorized"))return "SESSION_ENDED";
        if(m.startsWith("Episode has no"))return "MISSING_EPISODE_ID";
        if(m.contains("empty playback")||m.contains("No authorized playback"))return "NO_PLAYBACK_LINK";
        if(m.contains("Unsupported playback")||m.contains("valid URL")||m.contains("embedded credentials"))return "UNSUPPORTED_LINK";
        if(m.contains("non-JSON")||m.contains("Unexpected portal")||m.contains("supported show list"))return "BAD_RESPONSE";
        if(m.contains("redirect"))return "REDIRECT_ERROR";
        Matcher code=Pattern.compile("HTTP ([1-5][0-9][0-9])").matcher(m);
        if(code.find())return httpReason(Integer.parseInt(code.group(1)));
        return "REQUEST_ERROR";
    }
    static String httpReason(int status){
        if(status==401||status==403)return "ACCESS_DENIED";
        if(status==429)return "RATE_LIMIT";
        return "HTTP_"+status;
    }
    static boolean terminal(String reason){
        return Arrays.asList("ACCESS_DENIED","RATE_LIMIT","SESSION_ENDED","CONNECTION_ERROR","TLS_ERROR","NETWORK_TIMEOUT",
                "HTTP_503","HTTP_502","HTTP_500","HTTP_504").contains(reason);
    }
    static String hash(String key){
        try{
            byte[] bytes=MessageDigest.getInstance("SHA-256").digest(key.getBytes(UTF_8));
            StringBuilder out=new StringBuilder();
            for(byte b:bytes)out.append(Integer.toHexString(256+(b&255)).substring(1));
            return out.toString();
        }catch(Exception e){throw new IllegalStateException();}
    }
    static String clean(String value){
        String s=value==null?"":value;
        s=s.replaceAll("[\\p{Cntrl}\\p{Cf}]"," ").trim();
        if(s.matches("(?iu).*(?:[a-z]+://|www\\.|(?:[a-f0-9]{2}[:-]){5}[a-f0-9]{2}|\\b(?:token|password|authorization|mac|cmd)\\s*[=:]|\\bBearer\\s+|[a-z0-9_/-]{36,}).*"))return "[redacted]";
        return s.length()>160?s.substring(0,160):s;
    }
    private static String cell(String v){
        String s=clean(v);
        if(!s.isEmpty()&&"=+-@".indexOf(s.charAt(0))>=0)s="'"+s;
        return "\""+s.replace("\"","\"\"")+"\"";
    }
    private final File file;
    private final Set<String> done=new HashSet<>();
    private final java.text.SimpleDateFormat utc=new java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'",Locale.ROOT);
    int passed,failed,issues;
    ShowReport(File file,boolean resume)throws IOException{
        this.file=file;
        utc.setTimeZone(TimeZone.getTimeZone("UTC"));
        if(!resume||!file.exists()){
            try(FileOutputStream out=new FileOutputStream(file)){out.write(new byte[0]);}
        }else{
            try(BufferedReader in=new BufferedReader(new InputStreamReader(new FileInputStream(file),UTF_8))){
                String line;
                while((line=in.readLine())!=null){
                    int end=line.indexOf('|');
                    if(end==65&&line.endsWith("#")&&done.add(line.substring(1,65))){
                        if(line.startsWith("P"))passed++;else failed++;
                    }
                }
            }
        }
    }
    boolean has(String key){return done.contains(hash(key));}
    void add(String key,String show,String season,String episode,Result r)throws IOException{
        String mark="X";String fingerprint="";
        if(!key.isEmpty()&&!terminal(r.reason)){
            fingerprint=hash(key);mark=r.passed()?"P":"F";
        }
        StringBuilder row=new StringBuilder(mark+fingerprint+"|");
        row.append(utc.format(new Date())).append(',').append(cell(show)).append(',').append(cell(season))
            .append(',').append(cell(episode)).append(',').append(cell(r.stage)).append(',').append(cell(r.reason))
            .append(',').append(r.http==0?"":r.http).append(',').append(r.playerCode==0?"":r.playerCode)
            .append(',').append(r.frame).append(',').append(r.advanced).append(',').append(r.ready<0?"":r.ready)
            .append(',').append(r.width).append(',').append(r.height);
        PortalClient.EpisodeLookupFailure d=r.detail;
        if(d==null)row.append(",,,,,,");
        else row.append(',').append(d.candidates).append(',').append(d.matches).append(',').append(d.commands)
            .append(',').append(d.parentId).append(',').append(d.seasonId).append(',').append(d.nameMatches);
        row.append(',').append(cell(r.mode));
        if(d==null)row.append(",,,,,");
        else row.append(',').append(d.fileRecords).append(',').append(d.seriesReferences)
                .append(',').append(d.episodeReferences).append(',').append(d.conflicts).append(',').append(d.blocked);
        try(FileOutputStream out=new FileOutputStream(file,true)){out.write(row.append("#\n").toString().getBytes(UTF_8));}
        if(!fingerprint.isEmpty()&&done.add(fingerprint)){
            if(r.passed())passed++;else failed++;
        }else if(!"run".equals(r.stage))issues++;
    }
    static void export(File source,OutputStream target)throws IOException{
        try(BufferedReader in=new BufferedReader(new InputStreamReader(new FileInputStream(source),UTF_8))){
            target.write(("\ufeff"+HEADER+"\r\n").getBytes(UTF_8));
            String line;
            while((line=in.readLine())!=null){
                int start=line.indexOf('|');
                if((start==1||start==65)&&line.endsWith("#"))
                    target.write((line.substring(start+1,line.length()-1)+"\r\n").getBytes(UTF_8));
            }
            target.flush();
        }
    }
}
