package com.jb.streampro;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.AtomicFile;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Bounded private disk cache plus validated, paced, multi-source image fetch. */
final class ArtworkStore {
    static final int MAX_BYTES=10*1024*1024,MAX_REDIRECTS=5;
    static final long MAX_DISK_BYTES=160L*1024*1024;
    interface Headers {Map<String,String> forTarget(URI target);}
    static final class Result{
        final Bitmap bitmap;final boolean retry,cached;final String reason;
        Result(Bitmap image,boolean retry,boolean cached,String reason){bitmap=image;this.retry=retry;this.cached=cached;this.reason=reason;}
    }
    static final class Fetch{
        final byte[] data;final boolean retry;final String reason;
        Fetch(byte[] data,boolean retry,String reason){this.data=data;this.retry=retry;this.reason=reason;}
    }
    private final File dir;
    ArtworkStore(File dir){this.dir=dir;}
    static String digest(String value){
        try{byte[] hash=MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));StringBuilder out=new StringBuilder();for(byte b:hash)out.append(String.format(Locale.ROOT,"%02x",b&255));return out.toString();}
        catch(Exception impossible){throw new IllegalStateException(impossible);}
    }
    File file(String scope,String url){return new File(dir,digest(scope+"\n"+url)+".img");}
    // Check persistent cache before network. If the primary was previously unavailable,
    // a verified external picture can appear immediately on later visits.
    private Result cached(String scope,List<String> urls,int width,int height,boolean allowHttp){
        for(String url:urls){
            URI u=ArtworkSources.uri(url);if(!ArtworkSources.valid(u,allowHttp))continue;
            File file=file(scope,url);byte[] bytes=read(file);Bitmap image=decode(bytes,width,height);
            if(image!=null){file.setLastModified(System.currentTimeMillis());return new Result(image,false,true,"Cached");}
            if(bytes!=null)file.delete();
        }
        return null;
    }
    Result loadWithFallback(String scope,List<String> primary,VerifiedPosters.Match independent,int width,int height,boolean allowHttp,Headers headers){
        if(independent==null)return load(scope,primary,width,height,allowHttp,headers);
        String externalScope="independent-v1:"+independent.network+":"+independent.year+":"+independent.title;
        List<String> external=Collections.singletonList(independent.url);
        Result cachedPrimary=cached(scope,primary,width,height,allowHttp);
        if(cachedPrimary!=null)return cachedPrimary;
        Result cachedExternal=cached(externalScope,external,width,height,false);
        if(cachedExternal!=null)return new Result(cachedExternal.bitmap,false,true,"External: "+independent.source);
        Result original=load(scope,primary,width,height,allowHttp,headers);
        if(original.bitmap!=null||Thread.currentThread().isInterrupted())return original;
        // No provider cookies, authorization, referer or playback command is sent to external hosts.
        Result fallback=load(externalScope,external,width,height,false,u->Collections.emptyMap());
        if(fallback.bitmap!=null)return new Result(fallback.bitmap,false,fallback.cached,"External: "+independent.source);
        return new Result(null,original.retry||fallback.retry,false,fallback.reason);
    }
    Result load(String scope,List<String> urls,int width,int height,boolean allowHttp,Headers headers){
        if(urls.isEmpty())return new Result(null,false,false,"No provider artwork");
        boolean retry=false;String reason="Poster unavailable";
        // Check every cached alternate before performing any network work. A stale
        // primary link must not delay a previously successful alternate poster.
        for(String url:urls){
            URI source=ArtworkSources.uri(url);if(!ArtworkSources.valid(source,allowHttp))continue;
            File file=file(scope,url);byte[] bytes=read(file);Bitmap image=decode(bytes,width,height);
            if(image!=null){file.setLastModified(System.currentTimeMillis());return new Result(image,false,true,"Cached");}
            if(bytes!=null)file.delete();
        }
        for(String url:urls){
            if(Thread.currentThread().isInterrupted())return new Result(null,false,false,"Cancelled");
            URI source=ArtworkSources.uri(url);
            if(!ArtworkSources.valid(source,allowHttp))continue;
            File file=file(scope,url);
            Fetch response=fetch(source,allowHttp,headers);
            retry|=response.retry;reason=response.reason;
            Bitmap image=decode(response.data,width,height);
            if(image!=null){save(file,response.data);return new Result(image,false,false,"Loaded");}
            if(response.data!=null)reason="Invalid image";
        }
        return new Result(null,retry,false,reason);
    }
    private byte[] read(File file){
        if(!file.isFile()||file.length()<=0||file.length()>MAX_BYTES)return null;
        try(InputStream in=new AtomicFile(file).openRead()){return limited(in);}catch(Exception ignored){return null;}
    }
    private static byte[] limited(InputStream in)throws IOException{
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[16384];int n;
        while((n=in.read(buf))!=-1){if(out.size()+n>MAX_BYTES)throw new IOException("Image exceeds size limit");out.write(buf,0,n);}
        return out.toByteArray();
    }
    private synchronized void save(File file,byte[] bytes){
        if(bytes==null||!dir.isDirectory()&&!dir.mkdirs())return;
        AtomicFile atomic=new AtomicFile(file);FileOutputStream stream=null;
        try{stream=atomic.startWrite();stream.write(bytes);atomic.finishWrite(stream);stream=null;}
        catch(Exception error){if(stream!=null)atomic.failWrite(stream);}
        File[] entries=dir.listFiles((d,n)->n.endsWith(".img"));if(entries==null)return;
        long total=0;for(File f:entries)total+=f.length();
        Arrays.sort(entries,Comparator.comparingLong(File::lastModified));
        for(File f:entries){if(total<=MAX_DISK_BYTES)break;if(f.equals(file))continue;long n=f.length();if(f.delete())total-=n;}
    }
    static Bitmap decode(byte[] bytes,int width,int height){
        if(bytes==null||bytes.length==0)return null;
        try{
            BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
            if(opts.outWidth<=0||opts.outHeight<=0||opts.outWidth>32768||opts.outHeight>32768)return null;
            double fit=Math.min(1d,Math.min(Math.max(1,width)/(double)opts.outWidth,Math.max(1,height)/(double)opts.outHeight));
            int desiredW=Math.max(1,(int)Math.ceil(opts.outWidth*fit)),desiredH=Math.max(1,(int)Math.ceil(opts.outHeight*fit));
            opts.inSampleSize=1;
            while(opts.inSampleSize<1024&&opts.outWidth/(opts.inSampleSize*2)>=desiredW&&opts.outHeight/(opts.inSampleSize*2)>=desiredH)opts.inSampleSize*=2;
            while(opts.inSampleSize<1024&&((long)(opts.outWidth/opts.inSampleSize)*(opts.outHeight/opts.inSampleSize))>2_500_000L)opts.inSampleSize*=2;
            opts.inJustDecodeBounds=false;return BitmapFactory.decodeByteArray(bytes,0,bytes.length,opts);
        }catch(RuntimeException|OutOfMemoryError error){return null;}
    }
    static Fetch fetch(URI uri,boolean allowHttp,Headers headers){
        Set<URI> visited=new HashSet<>();
        for(int hop=0;hop<=MAX_REDIRECTS;hop++){
            if(!ArtworkSources.valid(uri,allowHttp)||!visited.add(uri))return new Fetch(null,false,"Invalid image route");
            HttpURLConnection connection=null;
            try{
                connection=(HttpURLConnection)uri.toURL().openConnection();
                connection.setConnectTimeout(5000);connection.setReadTimeout(7000);connection.setInstanceFollowRedirects(false);
                connection.setRequestProperty("Accept","image/avif,image/webp,image/png,image/jpeg,image/*;q=0.8,*/*;q=0.1");
                connection.setRequestProperty("User-Agent","JB-Stream-Pro/0.10.1");
                for(Map.Entry<String,String> h:headers.forTarget(uri).entrySet())connection.setRequestProperty(h.getKey(),h.getValue());
                int status=connection.getResponseCode();
                if(Arrays.asList(301,302,303,307,308).contains(status)){
                    String location=connection.getHeaderField("Location");URI next=ArtworkSources.resolve(uri.toString(),location);
                    if(!ArtworkSources.redirectAllowed(uri,next,allowHttp))return new Fetch(null,false,"Unsafe image redirect");
                    uri=next;continue;
                }
                if(status!=200)return new Fetch(null,status==408||status==425||status==429||status>=500,"Image HTTP "+status);
                if(connection.getContentLengthLong()>MAX_BYTES)return new Fetch(null,false,"Image exceeds size limit");
                try(InputStream in=connection.getInputStream()){return new Fetch(limited(in),false,"Loaded");}
            }catch(IOException failure){return new Fetch(null,true,"Image connection failed");}
            catch(RuntimeException failure){return new Fetch(null,false,"Invalid image route");}
            finally{if(connection!=null)connection.disconnect();}
        }
        return new Fetch(null,false,"Image redirect limit reached");
    }
}
