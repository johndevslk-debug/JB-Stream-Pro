package com.jb.streampro;

import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Experimental legacy subscriber adapter. Use only a provider-approved endpoint and assigned MAC. */
final class PortalClient {
    final String endpoint, mac;
    private String token;
    static final class Channel {
        final String name, command;
        Channel(String name, String command) { this.name=name; this.command=command; }
        public String toString() { return name; }
    }
    PortalClient(String url, String mac) throws Exception {
        URI uri = new URI(url.trim());
        if (!allowedPortal(uri) || uri.getHost()==null || uri.getUserInfo()!=null || uri.getQuery()!=null || uri.getFragment()!=null)
            throw new IOException("Enter an approved HTTPS portal or http://new.gprod.co.");
        // Preserve the provider-supplied endpoint instead of guessing the API path.
        String path=uri.getPath();
        if(path==null||path.isEmpty()) path="/";
        endpoint=new URI(uri.getScheme().toLowerCase(Locale.ROOT),null,uri.getHost(),uri.getPort(),path,null,null).toString();
        this.mac=mac.trim().toUpperCase(Locale.ROOT);
        if(!this.mac.matches("(?:[0-9A-F]{2}:){5}[0-9A-F]{2}")) throw new IOException("Enter your provider-assigned MAC in XX:XX:XX:XX:XX:XX format.");
    }
    private static boolean allowedPortal(URI u) { return "https".equalsIgnoreCase(u.getScheme()) || ("http".equalsIgnoreCase(u.getScheme()) && "new.gprod.co".equalsIgnoreCase(u.getHost())); }
    private static String enc(String s) throws Exception { return URLEncoder.encode(s,"UTF-8"); }
    private Object call(String type,String action,String extra) throws Exception {
        URL url=new URL(endpoint+"?type="+enc(type)+"&action="+enc(action)+"&JsHttpRequest=1-xml"+extra);
        HttpURLConnection c=(HttpURLConnection)url.openConnection();
        c.setConnectTimeout(12000); c.setReadTimeout(18000); c.setInstanceFollowRedirects(false);
        c.setRequestProperty("Accept","application/json");
        c.setRequestProperty("User-Agent","JB-Stream-Pro/0.1");
        c.setRequestProperty("Cookie","mac="+enc(mac)+"; stb_lang=en; timezone=America%2FToronto");
        if(token!=null) c.setRequestProperty("Authorization","Bearer "+token);
        try {
            int status=c.getResponseCode();
            if(status==401||status==403) throw new IOException("Portal denied access. Ask your provider to authorize this player.");
            if(status==404) throw new IOException("HTTP 404 during "+action+". Ask provider for its supported subscriber API endpoint.");
            if(status>=300&&status<400) throw new IOException("Portal redirected during "+action+". Enter the final provider-approved endpoint.");
            if(status!=200) throw new IOException("Portal returned HTTP "+status+" during "+action+". Verify the approved endpoint.");
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            try(InputStream in=c.getInputStream()) { byte[] b=new byte[8192]; int n; while((n=in.read(b))!=-1){out.write(b,0,n); if(out.size()>20_000_000) throw new IOException("Portal response exceeds limit.");} }
            JSONObject root;
            try { root=new JSONObject(out.toString(StandardCharsets.UTF_8.name())); }
            catch(JSONException e) { throw new IOException("Portal returned non-JSON content during "+action+". Ask provider for the supported subscriber API URL."); }
            if(!root.has("js")||root.isNull("js")) throw new IOException("Unexpected portal response; provider compatibility required.");
            return root.get("js");
        } finally { c.disconnect(); }
    }
    List<Channel> connect() throws Exception {
        token=null;
        Object response=call("stb","handshake","&token=");
        if(!(response instanceof JSONObject)) throw new IOException("Unsupported handshake response.");
        token=((JSONObject)response).optString("token", "");
        if(token.isEmpty()) throw new IOException("No authorized session received.");
        Object profile=call("stb","get_profile", "");
        if(!(profile instanceof JSONObject)) throw new IOException("Provider profile not available.");
        Object payload=call("itv","get_all_channels", "");
        JSONArray rows=payload instanceof JSONArray?(JSONArray)payload:payload instanceof JSONObject?((JSONObject)payload).optJSONArray("data"):null;
        if(rows==null) throw new IOException("Unsupported channel list format.");
        ArrayList<Channel> result=new ArrayList<>();
        for(int i=0;i<rows.length();i++) { JSONObject o=rows.optJSONObject(i); if(o==null)continue; String cmd=o.optString("cmd", ""); if(!cmd.isEmpty()) result.add(new Channel(o.optString("name","Channel "+(i+1)),cmd)); }
        return result;
    }
    String resolve(Channel channel) throws Exception {
        Object obj=call("itv","create_link","&cmd="+enc(channel.command));
        if(!(obj instanceof JSONObject)) throw new IOException("No authorized playback link returned.");
        String value=((JSONObject)obj).optString("cmd", "").trim();
        if(value.startsWith("ffmpeg ")) value=value.substring(7).trim();
        if(value.startsWith("ffrt ")) value=value.substring(5).trim();
        URI stream=new URI(value);
        if ("http".equalsIgnoreCase(new URI(endpoint).getScheme()) && "http".equalsIgnoreCase(stream.getScheme()) && "new.gprod.co".equalsIgnoreCase(stream.getHost()) && stream.getUserInfo()==null) return stream.toString();
        return validateStream(value);
    }
    static String validateStream(String value) throws Exception {
        URI u=new URI(value.trim());
        if(!"https".equalsIgnoreCase(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null) throw new IOException("Playback requires HTTPS or an approved same-host HTTP portal stream.");
        return u.toString();
    }
}
