package com.jb.streampro;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.SecureRandom;

/** Device identity, cached signed licence and server sync. */
final class Activation {
    private Activation(){}
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("jb_activation",Context.MODE_PRIVATE);}
    static boolean configured(Context c){
        return c.getString(R.string.jb_server_url).startsWith("https://")&&!c.getString(R.string.jb_public_key).isEmpty();
    }
    private static String random(int length){
        byte[] b=new byte[length];new SecureRandom().nextBytes(b);
        StringBuilder out=new StringBuilder();for(byte x:b)out.append(String.format(java.util.Locale.ROOT,"%02x",x&255));
        return out.toString();
    }
    static synchronized String deviceId(Context c){
        String id=prefs(c).getString("id","");
        if(id.isEmpty()){id=random(8).toUpperCase(java.util.Locale.ROOT);prefs(c).edit().putString("id",id).putString("proof",random(32)).commit();}
        return id;
    }
    static Protocol.Licence licence(Context c){
        return Protocol.verify(prefs(c).getString("token",""),deviceId(c),c.getString(R.string.jb_public_key));
    }
    /** Offline use lasts until the signed lease ends (at most 7 days, never past expiry). */
    static boolean allowed(Context c){
        if(!configured(c))return true;
        Protocol.Licence l=licence(c);long now=System.currentTimeMillis()/1000;
        // A clock set back by over a day needs a fresh server check.
        return l!=null&&now<l.leaseEnd&&now>prefs(c).getLong("seen",0)-86400;
    }
    /** Blocking. Call off the main thread. */
    static void sync(Context c)throws IOException{
        String id=deviceId(c);
        URL url=new URL(c.getString(R.string.jb_server_url).replaceAll("/+$","")+"/sync/"+id);
        HttpURLConnection h=(HttpURLConnection)url.openConnection();
        try{
            h.setRequestMethod("POST");h.setConnectTimeout(10000);h.setReadTimeout(10000);h.setInstanceFollowRedirects(false);
            h.setRequestProperty("Authorization","Bearer "+prefs(c).getString("proof",""));
            h.setDoOutput(true);h.setFixedLengthStreamingMode(0);h.getOutputStream().close();
            if(h.getResponseCode()!=200)throw new IOException("Server replied "+h.getResponseCode());
            String token;
            try(BufferedReader r=new BufferedReader(new InputStreamReader(h.getInputStream(),"US-ASCII"))){token=r.readLine();}
            Protocol.Licence l=token==null?null:Protocol.verify(token,id,c.getString(R.string.jb_public_key));
            if(l==null)throw new IOException("Licence signature not accepted");
            prefs(c).edit().putString("token",token).putLong("seen",System.currentTimeMillis()/1000).commit();
            applyMac(c,l);
        }finally{h.disconnect();}
    }
    /** Writes a newly assigned MAC into the player's own settings; everything else is left alone. */
    private static void applyMac(Context c,Protocol.Licence l){
        if(l.mac.length()!=17||l.revision<=prefs(c).getLong("mac_revision",0))return;
        if(c.getSharedPreferences("MainActivity",Context.MODE_PRIVATE).edit().putString("portal_mac",l.mac).commit())
            prefs(c).edit().putLong("mac_revision",l.revision).commit();
    }
}
