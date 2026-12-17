package com.jb.inspector;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.Base64;
import android.widget.*;
import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

@androidx.media3.common.util.UnstableApi
final class PhoneDiagBridge {
    private final StreamActivity a;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private final TextView status;
    private final EditText repo,branch,secret;
    private final Button enable,disable,copy;
    private volatile Session session;
    private final Set<String> seen=new HashSet<>();
    private AlertDialog prompt;
    private String testId="",stopId="";
    private boolean polling=false, destroyed=false;
    private final Runnable pollTask=()->poll();

    static final class Session {
        final String repo,branch,token,id=UUID.randomUUID().toString();
        Session(String repo,String branch,String token){this.repo=repo;this.branch=branch;this.token=token;}
    }
    PhoneDiagBridge(StreamActivity a,LinearLayout root){
        this.a=a;
        TextView heading=new TextView(a);heading.setText("JB Phone Diag • ChatGPT test bridge");heading.setTextSize(20);root.addView(heading);
        TextView hint=new TextView(a);hint.setText("Optional: connect a dedicated PRIVATE GitHub repository. ChatGPT can request one authorized local Media3 test at a time; each request needs your approval. No remote access to other apps, account details or files. Keep this screen open. Use a fine-grained token limited to that repository with Contents read/write. Do not share the token in chat.");root.addView(hint);
        repo=new EditText(a);repo.setSingleLine(true);repo.setHint("Private repo: owner/repository");root.addView(repo);
        branch=new EditText(a);branch.setSingleLine(true);branch.setText("main");branch.setHint("Branch");root.addView(branch);
        secret=new EditText(a);secret.setSingleLine(true);secret.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);secret.setSaveEnabled(false);secret.setHint("Fine-grained GitHub token (not saved)");root.addView(secret);
        enable=a.button(root,"ENABLE PRIVATE TEST BRIDGE");
        disable=a.button(root,"DISCONNECT BRIDGE");disable.setEnabled(false);
        copy=a.button(root,"COPY SESSION ID");copy.setEnabled(false);
        status=new TextView(a);status.setText("Bridge off");root.addView(status);
        enable.setOnClickListener(v->connect());
        disable.setOnClickListener(v->disconnect("Bridge disconnected"));
        copy.setOnClickListener(v->{Session s=session;if(s!=null){ClipboardManager cm=(ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);if(cm!=null)cm.setPrimaryClip(ClipData.newPlainText("JB test session ID",s.id));}});
    }
    private void connect(){
        if(destroyed||session!=null||polling)return;
        String r=repo.getText().toString().trim(), b=branch.getText().toString().trim(), t=secret.getText().toString().trim();
        if(!r.matches("[A-Za-z0-9][A-Za-z0-9-]{0,38}/[A-Za-z0-9_.-]{1,100}")||!b.matches("[A-Za-z0-9][A-Za-z0-9_./-]{0,98}")||b.contains("..")||t.length()<16||t.length()>512||t.contains("\n")||t.contains("\r")){status.setText("Enter a valid dedicated private repo, branch and token.");return;}
        new AlertDialog.Builder(a).setTitle("Enable limited remote requests?").setMessage("Commands and only redacted numeric/technical results will be exchanged through the private repo. The token is held in memory until disconnect. A local confirmation is required for every playback test. The bridge turns off when leaving this screen.").setNegativeButton("Cancel",null).setPositiveButton("Enable",(d,w)->{
            if(destroyed||session!=null)return;
            Session s=new Session(r,b,t);session=s;seen.clear();testId="";stopId="";secret.setText("");setConnected(true);status.setText("Checking repository privacy and access…");io.execute(()->{
                try{
                    assertPrivate(s);
                    if(session!=s)return;
                    ui.post(()->{if(session!=s)return;status.setText("Connected • session "+s.id+"\nApprove requests on this phone. Send only the repo name and session ID to ChatGPT.");publish(s,base(s,"","ready"));poll();});
                }catch(Exception ex){ui.post(()->{if(session==s)disconnect("Cannot verify private repo or access. Check token and repo.");});}
            });
        }).show();
    }
    private void setConnected(boolean b){repo.setEnabled(!b);branch.setEnabled(!b);secret.setEnabled(!b);enable.setEnabled(!b);disable.setEnabled(b);copy.setEnabled(b);}
    void disconnect(String message){
        session=null;ui.removeCallbacks(pollTask);if(prompt!=null){prompt.dismiss();prompt=null;}
        testId="";stopId="";seen.clear();setConnected(false);status.setText(message);
    }
    void destroy(){destroyed=true;disconnect("Bridge off");io.shutdownNow();}
    private void poll(){
        Session s=session;if(s==null||destroyed)return;
        if(prompt!=null||polling){ui.postDelayed(pollTask,5000);return;}
        polling=true;io.execute(()->{
            JSONObject cmd=null;boolean error=false;
            try{assertPrivate(s);JSONObject file=read(s,"command.json",true);if(file!=null){byte[] bytes=Base64.decode(file.getString("content"),Base64.DEFAULT);if(bytes.length<=8192)cmd=new JSONObject(new String(bytes,StandardCharsets.UTF_8));}}
            catch(Exception ex){error=true;}
            final JSONObject c=cmd;final boolean fail=error;
            ui.post(()->{polling=false;if(session!=s||destroyed)return;if(fail){disconnect("Bridge connection failed or repo is no longer private. Re-enable to retry.");return;}if(c!=null)handle(s,c);if(session==s)ui.postDelayed(pollTask,10000);});
        });
    }
    private void handle(Session s,JSONObject c){
        if(c.optInt("schema")!=1||!s.id.equals(c.optString("session_id")))return;
        String id=c.optString("command_id"),action=c.optString("action");long now=System.currentTimeMillis(), exp=c.optLong("expires_at_ms",0);
        if(!id.matches("[A-Za-z0-9_-]{8,64}")||seen.contains(id)||exp<now||exp>now+300000||seen.size()>=30)return;
        if(!Arrays.asList("run_sample","stop_test","status").contains(action))return;
        seen.add(id);
        int kind=c.optInt("sample_type",-1),n=c.optInt("sample_index",1),p=c.optInt("vod_page",1),secs=c.optInt("seconds",30);
        if(action.equals("run_sample") && (a.busy||a.suite||AuditService.running||!(kind==0||kind==1||kind==2||kind==4)||n<1||n>10||p<1||p>5||!(secs==30||secs==60||secs==120))){publish(s,base(s,id,"rejected_invalid_or_busy"));return;}
        if(action.equals("stop_test") && (!a.busy||testId.isEmpty())){publish(s,base(s,id,"no_remote_test_running"));return;}
        String detail=action.equals("run_sample")?"Run "+new String[]{"Tamil live","Tamil movie","Tamil episode","unused","Tamil 4K movie"}[kind]+" sample "+n+" for up to "+secs+" seconds on built-in Media3? This uses your assigned authorized portal and may use mobile data.":action.equals("stop_test")?"Stop the remote-requested playback sample?":"Share whether the diagnostic player is idle or testing?";
        prompt=new AlertDialog.Builder(a).setTitle("ChatGPT test request").setMessage(detail).setNegativeButton("Deny",(d,w)->publish(s,base(s,id,"denied"))).setPositiveButton("Approve",(d,w)->{
            if(session!=s||System.currentTimeMillis()>exp){publish(s,base(s,id,"expired"));return;}
            if(action.equals("status")){JSONObject o=base(s,id,a.busy?"testing":"ready");publish(s,o);return;}
            if(action.equals("stop_test")){if(a.busy&&!testId.isEmpty()){stopId=id;a.finishTest("user approved remote stop");}else publish(s,base(s,id,"no_remote_test_running"));return;}
            if(a.busy||a.suite||AuditService.running){publish(s,base(s,id,"rejected_busy"));return;}
            a.mpvMode.setChecked(false);a.sample.setSelection(kind);a.index.setText(Integer.toString(n));a.page.setText(Integer.toString(p));a.keyword.setText("");a.length.setSelection(secs==30?3:secs==60?0:1);
            testId=id;stopId="";publish(s,base(s,id,"running"));a.begin();if(!a.busy){testId="";publish(s,base(s,id,"could_not_start"));}
        }).setOnCancelListener(d->publish(s,base(s,id,"denied"))).setOnDismissListener(d->prompt=null).create();
        prompt.show();
    }
    void completed(JSONObject original,String reason){
        Session s=session;if(s==null||testId.isEmpty())return;
        JSONObject o=base(s,testId,"finished");if(!stopId.isEmpty())put(o,"stop_command_id",stopId);
        put(o,"outcome",reason.equals("sample time limit reached")?"time_limit":reason.equals("stream ended")?"stream_ended":reason.equals("user stopped")||reason.equals("user approved remote stop")?"stopped":reason.equals("playback failed")?"playback_failed":"resolution_or_playback_failed");
        for(String k:new String[]{"android_sdk","test_seconds","sample_index","vod_page","resolve_ms","ready_ms","first_video_frame_ms","fatal_http_status","last_observed_http_status","playback_error_code","sample_elapsed_ms","buffer_events_after_ready_excluding_seek","buffer_ms_after_ready_excluding_seek","seek_buffer_events","seek_buffer_ms","completed_load_bytes","dropped_frames","duration_ms","seekable","live","completed_requested_window"})copyPrimitive(original,o,k);
        JSONArray src=original.optJSONArray("tracks"),dst=new JSONArray();if(src!=null)for(int i=0;i<Math.min(src.length(),32);i++){JSONObject x=src.optJSONObject(i);if(x==null)continue;JSONObject row=new JSONObject();for(String k:new String[]{"width","height","fps","bitrate","channels","sample_rate","selected","track_type","supported","color_transfer","color_space","hdr_static_metadata_present"})copyPrimitive(x,row,k);String mime=x.optString("mime");if(Arrays.asList("video/avc","video/hevc","video/av01","video/x-vnd.on2.vp9","video/mpeg2","audio/mp4a-latm","audio/ac3","audio/eac3","audio/eac3-joc","audio/opus","audio/mpeg","audio/vnd.dts","audio/vnd.dts.hd","audio/true-hd").contains(mime))put(row,"mime",mime);dst.put(row);}put(o,"tracks",dst);
        testId="";stopId="";publish(s,o);
    }
    private static void copyPrimitive(JSONObject from,JSONObject to,String k){Object v=from.opt(k);if(v instanceof Number||v instanceof Boolean)put(to,k,v);}
    private static void put(JSONObject o,String k,Object v){try{o.put(k,v);}catch(JSONException ignored){}}
    private static JSONObject base(Session s,String id,String state){JSONObject o=new JSONObject();put(o,"schema",1);put(o,"session_id",s.id);put(o,"command_id",id);put(o,"state",state);put(o,"timestamp_ms",System.currentTimeMillis());return o;}
    private void publish(Session s,JSONObject o){
        if(session!=s||destroyed)return;io.execute(()->{try{
            if(session!=s)return;assertPrivate(s);JSONObject old=read(s,"report.json",true);
            JSONObject body=new JSONObject();body.put("message","JB Phone Diag: update redacted test result");body.put("branch",s.branch);body.put("content",Base64.encodeToString(o.toString(2).getBytes(StandardCharsets.UTF_8),Base64.NO_WRAP));if(old!=null)body.put("sha",old.getString("sha"));
            if(session!=s)return;request(s,"PUT","/contents/jb-phone-diag/report.json",body,false);
            ui.post(()->{if(session==s)status.setText("Bridge connected • "+s.id+"\nReport posted: "+o.optString("state"));});
        }catch(Exception e){ui.post(()->{if(session==s)status.setText("Could not post report. Local export remains available; disconnect/reconnect to retry a new test.");});}});
    }
    private void assertPrivate(Session s)throws Exception{JSONObject r=request(s,"GET","",null,false);if(r==null||!r.optBoolean("private",false))throw new IOException("Private repository required");}
    private JSONObject read(Session s,String filename,boolean missing)throws Exception{return request(s,"GET","/contents/jb-phone-diag/"+filename+"?ref="+URLEncoder.encode(s.branch,"UTF-8"),null,missing);}
    private JSONObject request(Session s,String method,String suffix,JSONObject data,boolean missing)throws Exception{
        if(session!=s||Thread.currentThread().isInterrupted())throw new IOException("Session ended");
        HttpURLConnection c=(HttpURLConnection)new URL("https://api.github.com/repos/"+s.repo+suffix).openConnection();
        try{c.setInstanceFollowRedirects(false);c.setConnectTimeout(8000);c.setReadTimeout(8000);c.setRequestMethod(method);c.setRequestProperty("Accept","application/vnd.github+json");c.setRequestProperty("Authorization","Bearer "+s.token);c.setRequestProperty("X-GitHub-Api-Version","2022-11-28");c.setRequestProperty("User-Agent","JB-Phone-Diag-6");
            if(data!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");try(OutputStream out=c.getOutputStream()){out.write(data.toString().getBytes(StandardCharsets.UTF_8));}}
            int rc=c.getResponseCode();if(rc==404&&missing)return null;if(rc<200||rc>=300)throw new IOException("GitHub request failed");
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>262144)throw new IOException("Response too large");out.write(b,0,n);}return new JSONObject(out.toString("UTF-8"));}
        }finally{c.disconnect();}
    }
}
