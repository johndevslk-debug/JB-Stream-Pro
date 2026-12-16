package com.jb.streampro;

import android.util.AtomicFile;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** Private on-device catalogue pages; never cache handshake tokens or create_link responses. */
final class CatalogueDiskCache {
    static final long TTL = 6L * 60 * 60 * 1000;
    private static final long MAX_BYTES = 96L * 1024 * 1024;
    private static final int MAX_FILES = 1200;
    private static final int MAX_PAGE_BYTES = 20_000_000;
    private final File directory;
    CatalogueDiskCache(File root, String profile) {
        directory = new File(new File(root, "catalogue-v1"), hash(profile));
    }
    static String hash(String value) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder s = new StringBuilder();
            for (byte b : bytes) s.append(String.format(Locale.ROOT, "%02x", b & 255));
            return s.toString();
        } catch (java.security.NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }
    private File file(String key) { return new File(directory, hash(key)+".json"); }
    boolean fresh(String key) {
        File f = file(key);
        long age = System.currentTimeMillis() - f.lastModified();
        return f.isFile() && age >= 0 && age < TTL;
    }
    Object read(String key) {
        File f = file(key);
        if (!f.exists() && !new File(f.getPath()+".bak").exists()) return null;
        try (InputStream in = new AtomicFile(f).openRead()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] b = new byte[8192]; int n;
            while ((n = in.read(b)) != -1) {
                if (out.size()+n > MAX_PAGE_BYTES) return null;
                out.write(b,0,n);
            }
            Object payload = new JSONObject(out.toString("UTF-8")).opt("js");
            return rows(payload) != null ? payload : null;
        } catch (IOException | JSONException e) { return null; }
    }
    static JSONArray rows(Object payload) {
        return payload instanceof JSONArray ? (JSONArray)payload :
                payload instanceof JSONObject ? ((JSONObject)payload).optJSONArray("data") : null;
    }
    void write(String key, ByteArrayOutputStream response) {
        if (response.size() > MAX_PAGE_BYTES || (!directory.isDirectory() && !directory.mkdirs())) return;
        File f = file(key);
        AtomicFile atomic = new AtomicFile(f);
        FileOutputStream stream = null;
        try {
            stream = atomic.startWrite();
            response.writeTo(stream);
            atomic.finishWrite(stream);
            stream = null;
            prune();
        } catch (IOException | RuntimeException e) {
            if (stream != null) atomic.failWrite(stream);
        }
    }
    /** Mark stale, not deleted: a failed refresh can still use the last successful snapshot. */
    void invalidate() {
        File[] files = directory.listFiles((d,n)->n.endsWith(".json"));
        if(files != null) for(File f:files) f.setLastModified(1L);
    }
    private void prune() {
        File[] files = directory.listFiles((d,n)->n.endsWith(".json"));
        if (files == null) return;
        Arrays.sort(files, Comparator.comparingLong(File::lastModified));
        long bytes = 0; int count = files.length;
        for (File f : files) bytes += f.length();
        for (File f : files) {
            if (bytes <= MAX_BYTES && count <= MAX_FILES) break;
            long size=f.length();
            if(f.delete()){bytes-=size; count--;}
        }
    }
}
