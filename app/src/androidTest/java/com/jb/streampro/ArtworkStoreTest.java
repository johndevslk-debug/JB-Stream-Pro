package com.jb.streampro;

import android.graphics.Bitmap;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class ArtworkStoreTest {
    /** Small test-only server: no real portal/account and no external network. */
    static final class TestServer implements Closeable{
        final ServerSocket listener;
        final AtomicBoolean running=new AtomicBoolean(true);
        final AtomicInteger transientCalls=new AtomicInteger(),downloaded=new AtomicInteger();
        final byte[] png;
        final Thread server;
        TestServer()throws Exception{
            listener=new ServerSocket(0,10,InetAddress.getByName("127.0.0.1"));
            Bitmap bitmap=Bitmap.createBitmap(120,180,Bitmap.Config.ARGB_8888);
            bitmap.eraseColor(0xff2266aa);ByteArrayOutputStream bytes=new ByteArrayOutputStream();bitmap.compress(Bitmap.CompressFormat.PNG,100,bytes);bitmap.recycle();png=bytes.toByteArray();
            server=new Thread(()->{
                while(running.get())try(Socket s=listener.accept()){
                    s.setSoTimeout(4000);BufferedReader in=new BufferedReader(new InputStreamReader(s.getInputStream()));
                    String request=in.readLine(),line;while((line=in.readLine())!=null&&!line.isEmpty()){}
                    if(request==null)continue;
                    String path=request.split(" ")[1];OutputStream out=s.getOutputStream();
                    if(path.equals("/redirect"))respond(out,"302 Found","Location: /image\r\n",new byte[0]);
                    else if(path.equals("/image")){downloaded.incrementAndGet();respond(out,"200 OK","Content-Type: image/png\r\n",png);}
                    else if(path.equals("/retry")&&transientCalls.incrementAndGet()>1){downloaded.incrementAndGet();respond(out,"200 OK","Content-Type: image/png\r\n",png);}
                    else if(path.equals("/retry"))respond(out,"503 Service Unavailable","",new byte[0]);
                    else respond(out,"200 OK","Content-Type: text/html\r\n","<html>Not an image</html>".getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }catch(Exception ignored){}
            },"artwork-test-http");server.start();
        }
        private void respond(OutputStream out,String status,String headers,byte[] payload)throws IOException{
            out.write(("HTTP/1.1 "+status+"\r\n"+headers+"Content-Length: "+payload.length+"\r\nConnection: close\r\n\r\n").getBytes(java.nio.charset.StandardCharsets.UTF_8));out.write(payload);out.flush();
        }
        String url(String path){return "http://127.0.0.1:"+listener.getLocalPort()+path;}
        @Override public void close()throws IOException{running.set(false);listener.close();}
    }
    @Test public void redirectsAlternateFieldsAndDiskCacheSurviveRestart()throws Exception{
        File cache=new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir(),"poster-test-"+System.nanoTime());
        List<String> urls;
        try(TestServer http=new TestServer()){
            urls=Arrays.asList(http.url("/html"),http.url("/redirect"));
            ArtworkStore.Result first=new ArtworkStore(cache).load("profile",urls,120,180,true,u->Collections.emptyMap());
            assertNotNull(first.bitmap);assertFalse(first.cached);assertEquals(1,http.downloaded.get());assertEquals(120,first.bitmap.getWidth());
            first.bitmap.recycle();
        }
        ArtworkStore.Result restored=new ArtworkStore(cache).load("profile",urls,120,180,true,u->Collections.emptyMap());
        assertNotNull(restored.bitmap);assertTrue(restored.cached);restored.bitmap.recycle();
    }
    @Test public void transientFailureCanRetryAndMissingIsExplicit()throws Exception{
        File cache=new File(InstrumentationRegistry.getInstrumentation().getTargetContext().getCacheDir(),"poster-test-"+System.nanoTime());
        try(TestServer http=new TestServer()){
            ArtworkStore store=new ArtworkStore(cache);List<String> urls=Collections.singletonList(http.url("/retry"));
            ArtworkStore.Result failed=store.load("profile",urls,120,180,true,u->Collections.emptyMap());
            assertNull(failed.bitmap);assertTrue(failed.retry);
            ArtworkStore.Result second=store.load("profile",urls,120,180,true,u->Collections.emptyMap());assertNotNull(second.bitmap);second.bitmap.recycle();
            ArtworkStore.Result missing=store.load("profile",Collections.emptyList(),120,180,true,u->Collections.emptyMap());assertNull(missing.bitmap);assertFalse(missing.retry);
        }
    }
}
