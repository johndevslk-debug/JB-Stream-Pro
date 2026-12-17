package com.jb.streampro;

import android.net.Uri;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.Map;
import com.jb.streampro.PortalClient.ShowPage;

/** Instrumentation only. All data and video are generated locally, on the emulator's loopback. */
final class FixturePortal implements AutoCloseable,ShowAudit.Feed {
    private final ServerSocket socket;
    private final Thread server;
    private final byte[] clip;
    private final String address;
    final PortalClient client;
    volatile int fileLookups,linkRequests,videoRequests;
    private volatile boolean closed;
    volatile String failure;
    FixturePortal(File sample)throws Exception{
        try(FileInputStream in=new FileInputStream(sample);ByteArrayOutputStream buf=new ByteArrayOutputStream()){
            byte[] block=new byte[8192];int n;
            while((n=in.read(block))!=-1)buf.write(block,0,n);
            clip=buf.toByteArray();
        }
        socket=new ServerSocket(0,8,InetAddress.getByName("127.0.0.1"));
        address="http://127.0.0.1:"+socket.getLocalPort();
        client=new PortalClient("https://example.invalid/portal",String.join(":",Collections.nCopies(6,"00")));
        // Substitute only this test instance's transport destination without relaxing the app's portal rules.
        Field addressField=PortalClient.class.getDeclaredField("endpoint");
        addressField.setAccessible(true);
        addressField.set(client,address+"/portal");
        server=new Thread(this::serve,"fixture-vod");
        server.start();
    }
    @Override public Map<String,String> categories()throws Exception{return client.movieCategories();}
    @Override public ShowPage load(String c,String p,String s,int page)throws Exception{return client.shows(c,p,s,"",page);}
    private String rows(String json){return "{\"js\":{\"total_items\":\"1\",\"data\":["+json+"]}}";}
    private String respond(Uri request){
        String action=request.getQueryParameter("action");
        if("handshake".equals(action))return "{\"js\":{\"token\":\"fixture\"}}";
        if("get_profile".equals(action))return "{\"js\":{}}";
        if("get_categories".equals(action))return "{\"js\":[{\"id\":\"10\",\"title\":\"TAMIL TV SHOWS\"}]}";
        if("get_ordered_list".equals(action)&&"10".equals(request.getQueryParameter("category"))){
            String show=request.getQueryParameter("movie_id");
            String season=request.getQueryParameter("season_id");
            String ep=request.getQueryParameter("episode_id");
            if("0".equals(show))return rows("{\"id\":\"20\",\"name\":\"Super Singer (Tamil)\",\"is_series\":\"1\"}");
            if("20".equals(show)&&"0".equals(season))return rows("{\"id\":\"30\",\"season_number\":12,\"name\":\"Season 12\"}");
            if("20".equals(show)&&"30".equals(season)){
                if("0".equals(ep))return rows("{\"id\":\"40\",\"is_episode\":true,\"series_number\":8,\"name\":\"S12 E08 | Sample\"}");
                if("40".equals(ep)){
                    fileLookups++;
                    return rows("{\"id\":\"50\",\"name\":\"Tamil / HD\",\"is_file\":true,\"video_id\":\"20\",\"series_id\":\"40\",\"file_type\":\"video\",\"accessed\":1,\"cmd\":\"synthetic-command\"}");
                }
            }
        }
        if("create_link".equals(action)&&"synthetic-command".equals(request.getQueryParameter("cmd"))){
            linkRequests++;
            return "{\"js\":{\"cmd\":\"ffmpeg "+address+"/fixture.mp4\"}}";
        }
        failure="Unexpected fixture request";
        return "{\"js\":null}";
    }
    private void serve(){
        while(!closed){
            try(Socket peer=socket.accept()){
                peer.setSoTimeout(5000);
                BufferedReader in=new BufferedReader(new InputStreamReader(peer.getInputStream(),StandardCharsets.US_ASCII));
                String line=in.readLine();if(line==null)continue;
                String[] parts=line.split(" ");
                String header;while((header=in.readLine())!=null&&!header.isEmpty()){}
                Uri request=Uri.parse(address+parts[1]);
                boolean video="/fixture.mp4".equals(request.getPath());
                byte[] data=video?clip:respond(request).getBytes(StandardCharsets.UTF_8);
                if(video)videoRequests++;
                String type=video?"video/mp4":"application/json";
                OutputStream out=peer.getOutputStream();
                out.write(("HTTP/1.1 200 OK\r\nContent-Type: "+type+"\r\nContent-Length: "+data.length+"\r\nConnection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
                out.write(data);out.flush();
            }catch(Exception e){if(!closed)failure=e.getClass().getSimpleName();}
        }
    }
    public void close()throws Exception{closed=true;socket.close();server.join(1000);}
}
