package com.jb.narrator;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** Requests to the Sarvam and Azure voice services. */
final class Speech {
    static final int SARVAM_LIMIT=2500, CLONE_LIMIT=1000, AZURE_LIMIT=2500;
    static final class Voice {
        final String id,name;
        Voice(String id,String name){this.id=id;this.name=name;}
        @Override public String toString(){return name;}
    }

    static String sarvamBody(String text,String speaker)throws JSONException{
        return new JSONObject().put("text",text).put("target_language_code","ta-IN").put("model","bulbul:v3").put("speaker",speaker).toString();
    }
    static String sarvamAudio(String response)throws JSONException{
        return new JSONObject(response).getJSONArray("audios").getString(0);
    }
    static String cloneAudio(String response)throws JSONException{
        JSONObject o=new JSONObject(response);
        return o.has("audio_b64")?o.getString("audio_b64"):o.getString("audio");
    }
    static String multipart(String boundary,String... pairs){
        StringBuilder b=new StringBuilder();
        for(int i=0;i<pairs.length;i+=2)b.append("--").append(boundary).append("\r\nContent-Disposition: form-data; name=\"")
            .append(pairs[i]).append("\"\r\n\r\n").append(pairs[i+1]).append("\r\n");
        return b.append("--").append(boundary).append("--\r\n").toString();
    }
    static List<Voice> voices(String response)throws JSONException{
        JSONArray rows=new JSONObject(response).getJSONObject("data").getJSONArray("voices");
        List<Voice> out=new ArrayList<>();
        for(int i=0;i<rows.length();i++){
            JSONObject v=rows.getJSONObject(i);
            out.add(new Voice(v.getString("id"),v.optString("name",v.getString("id"))));
        }
        return out;
    }
    static String ssml(String text,String voice){
        String safe=text.replace("&","&amp;").replace("<","&lt;").replace(">","&gt;");
        return "<speak version='1.0' xml:lang='ta-LK'><voice name='"+voice+"'>"+safe+"</voice></speak>";
    }
    static boolean validRegion(String region){return region.matches("[a-z0-9]{3,30}");}

    /** Returns the response body; headers are name,value pairs. A null body means GET. */
    static byte[] call(String url,String body,String... headers)throws IOException{
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        try{
            c.setConnectTimeout(15000);c.setReadTimeout(90000);
            c.setInstanceFollowRedirects(false); // never forward a key to another host
            for(int i=0;i<headers.length;i+=2)c.setRequestProperty(headers[i],headers[i+1]);
            if(body!=null){c.setDoOutput(true);c.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));}
            int code=c.getResponseCode();
            if(code!=200)throw new IOException(explain(code));
            try(InputStream in=c.getInputStream()){
                ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[8192];
                for(int n;(n=in.read(buffer))!=-1;)out.write(buffer,0,n);
                return out.toByteArray();
            }
        }finally{c.disconnect();}
    }
    static String explain(int code){
        if(code==401||code==403)return "The service refused the key ("+code+"). Check the key and region.";
        if(code==429)return "Too many requests or no credit left (429).";
        return "The voice service returned error "+code+".";
    }
}
