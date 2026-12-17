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
    private boolean polling=false, destroyed=false, foreground=true;
    private String promptId="";
    private final Runnable graceTimeout=()->disconnect("Bridge off (2-minute switching timeout)");
    private final Runnable pollTask=()->poll();

    static final class Session {
        final String repo,branch,token,id=UUID.randomUUID().toString();
        Session(String repo,String branch,String token){this.repo=repo;this.branch=branch;this.token=token;}
    }
    PhoneDiagBridge(StreamActivity a,LinearLayout root){
        this.a=a;
        TextView heading=new TextView(a);heading.setText("JB Phone Diag • ChatGPT test bridge");heading.setTextSize(20);root.addView(heading);
        TextView hint=new TextView(a);hint.setText("Optional: connect a dedicated PRIVATE GitHub repository. ChatGPT can request an authorized Media3 test, inspect technical state, pause, resume, seek, switch audio or stop; each request needs your approval. No remote access to other apps, account details or files. Keep this screen open for tests. Brief app switching pauses pairing for up to 2 minutes; playback stops. Use a fine-grained token limited to that repository with Contents read/write. Do not share the token in chat.");root.addView(hint);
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
        new AlertDialog.Builder(a).setTitle("Enable limited remote requests?").setMessage("Commands and only redacted numeric/technical results will be exchanged through the private repo. The token is held in memory until disconnect. A local confirmation is required for every playback test. Leaving this screen stops playback and pauses polling; pairing expires after two minutes away.").setNegativeButton("Cancel",null).setPositiveButton("Enable",(d,w)->{
            if(destroyed||session!=null)return;
            Session s=new Session(r,b,t);session=s;seen.clear();testId="";stopId="";secret.setText("");setConnected(true);copy.setEnabled(false);status.setText("Checking private repository, branch and write access…");io.execute(()->{
                try{
                    assertPrivate(s);
                    writeReport(s,base(s,"","ready"));
                    if(session!=s)return;
                    ui.post(()->{if(session!=s)return;copy.setEnabled(true);status.setText("Connected • session "+s.id+"\nPrivate report write verified. Send only the repo name and session ID to ChatGPT.");poll();});
                }catch(Exception ex){final String detail=errorLabel(ex);ui.post(()->{if(session==s)disconnect("Bridge setup failed: "+detail);});}
            });
        }).show();
    }
    private void setConnected(boolean b){repo.setEnabled(!b);branch.setEnabled(!b);secret.setEnabled(!b);enable.setEnabled(!b);disable.setEnabled(b);copy.setEnabled(b);}
    void disconnect(String message){
        boolean stopRemote=!testId.isEmpty()&&a.busy;session=null;ui.removeCallbacks(pollTask);ui.removeCallbacks(graceTimeout);if(prompt!=null){prompt.dismiss();prompt=null;}
        testId="";stopId="";seen.clear();if(stopRemote)a.finishTest("bridge disconnected");setConnected(false);status.setText(message);
    }
    void suspendForeground(){foreground=false;ui.removeCallbacks(pollTask);if(prompt!=null){seen.remove(promptId);prompt.dismiss();prompt=null;promptId="";}if(session!=null){ui.removeCallbacks(graceTimeout);ui.postDelayed(graceTimeout,120000);status.setText("Pairing paused — return within 2 minutes. No background remote tests.");}}
    void resumeForeground(){foreground=true;ui.removeCallbacks(graceTimeout);ui.removeCallbacks(pollTask);if(session!=null&&!destroyed){status.setText("Bridge resumed • "+session.id);poll();}}
    void destroy(){destroyed=true;disconnect("Bridge off");io.shutdownNow();}
    private void poll(){
        Session s=session;if(s==null||destroyed||!foreground)return;
        if(prompt!=null||polling){ui.postDelayed(pollTask,5000);return;}
        polling=true;io.execute(()->{
            JSONObject cmd=null;String error=null;
            try{assertPrivate(s);JSONObject file=read(s,"command.json",true);if(file!=null){byte[] bytes=Base64.decode(file.getString("content"),Base64.DEFAULT);if(bytes.length<=8192)cmd=new JSONObject(new String(bytes,StandardCharsets.UTF_8));}}
            catch(Exception ex){error=errorLabel(ex);}
            final JSONObject c=cmd;final String fail=error;
            ui.post(()->{polling=false;if(session!=s||destroyed||!foreground)return;if(fail!=null){disconnect("Bridge connection failed: "+fail+". Re-enable to retry.");return;}if(c!=null)handle(s,c);if(session==s)ui.postDelayed(pollTask,10000);});
        });
    }
    private void handle(Session s,JSONObject c){
        if(c.optInt("schema")!=1||!s.id.equals(c.optString("session_id")))return;
        String id=c.optString("command_id"),action=c.optString("action");long now=System.currentTimeMillis(), exp=c.optLong("expires_at_ms",0);
        if(!id.matches("[A-Za-z0-9_-]{8,64}")||seen.contains(id)||exp<now||exp>now+300000||seen.size()>=30)return;
        if(!Arrays.asList("run_sample","stop_test","status","pause","resume","seek_forward","seek_back","next_audio","inspect_state").contains(action))return;
        seen.add(id);
        int kind=c.optInt("sample_type",-1),n=c.optInt("sample_index",1),p=c.optInt("vod_page",1),secs=c.optInt("seconds",30);
        if(action.equals("run_sample") && (a.busy||a.suite||AuditService.running||!(kind==0||kind==1||kind==2||kind==4||kind==7||kind==8||kind==9)||n<1||n>10||p<1||p>5||!(secs==30||secs==60||secs==120))){publish(s,base(s,id,"rejected_invalid_or_busy"));return;}
        boolean playerAction=Arrays.asList("pause","resume","seek_forward","seek_back","next_audio","inspect_state").contains(action);
        if(playerAction&&(!a.busy||testId.isEmpty()||a.player==null)){publish(s,base(s,id,"no_remote_player_ready"));return;}
        if(action.equals("stop_test") && (!a.busy||testId.isEmpty())){publish(s,base(s,id,"no_remote_test_running"));return;}
        String detail=action.equals("run_sample")&&kind==9?"Play two distinct authorized Tamil live entries sequentially, 25 seconds each, using one normal portal session? No simultaneous streams; the app stops if the session or link is denied.":action.equals("run_sample")?"Run "+new String[]{"Tamil live","Tamil movie","Tamil episode","unused","Tamil 4K movie","unused","unused","Tamil live sports","English live sports","Tamil channel switch"}[kind]+" sample "+n+" for up to "+secs+" seconds on built-in Media3? This uses your assigned authorized portal and may use mobile data.":action.equals("stop_test")?"Stop the remote-requested playback sample?":playerAction?"Allow this action on the currently approved Media3 test only: "+action.replace('_',' ')+ "?":"Share whether the diagnostic player is idle or testing?";
        promptId=id;
        prompt=new AlertDialog.Builder(a).setTitle("ChatGPT test request").setMessage(detail).setNegativeButton("Deny",(d,w)->publish(s,base(s,id,"denied"))).setPositiveButton("Approve",(d,w)->{
            if(session!=s||!foreground||System.currentTimeMillis()>exp){publish(s,base(s,id,"expired"));return;}
            if(action.equals("status")){JSONObject o=base(s,id,a.busy?"testing":"ready");if(!testId.isEmpty())put(o,"test_command_id",testId);publish(s,o);return;}
            if(playerAction){
                if(!a.busy||testId.isEmpty()||a.player==null){publish(s,base(s,id,"no_remote_player_ready"));return;}
                String operation="requested";
                switch(action){
                    case "pause": a.player.pause();break;
                    case "resume": a.player.play();break;
                    case "seek_forward": a.seek(30000);break;
                    case "seek_back": a.seek(-10000);break;
                    case "next_audio": a.switchAudio();break;
                    case "inspect_state": operation="snapshot";break;
                }
                if(a.player==null||testId.isEmpty())return;
                JSONObject o=base(s,id,operation);put(o,"action",action);put(o,"test_command_id",testId);
                put(o,"is_playing",a.player.isPlaying());put(o,"playback_state",a.player.getPlaybackState());put(o,"position_ms",a.player.getCurrentPosition());put(o,"buffered_position_ms",a.player.getBufferedPosition());put(o,"seekable",a.player.isCurrentMediaItemSeekable());put(o,"live",a.player.isCurrentMediaItemLive());put(o,"test_elapsed_ms",Math.max(0,android.os.SystemClock.elapsedRealtime()-a.started));put(o,"buffer_events",a.stalls);put(o,"buffer_ms",a.bufferMs);put(o,"dropped_frames",a.drops);put(o,"load_bytes",a.bytes);publish(s,o);return;
            }
            if(action.equals("stop_test")){if(a.busy&&!testId.isEmpty()){stopId=id;a.finishTest("user approved remote stop");}else publish(s,base(s,id,"no_remote_test_running"));return;}
            if(a.busy||a.suite||AuditService.running){publish(s,base(s,id,"rejected_busy"));return;}
            a.mpvMode.setChecked(false);a.sample.setSelection(kind);a.index.setText(Integer.toString(n));a.page.setText(Integer.toString(p));a.keyword.setText("");a.length.setSelection(secs==30?3:secs==60?0:1);
            testId=id;stopId="";publish(s,base(s,id,"running"));a.begin();if(!a.busy){testId="";publish(s,base(s,id,"could_not_start"));}
        }).setOnCancelListener(d->publish(s,base(s,id,"denied"))).setOnDismissListener(d->{prompt=null;promptId="";}).create();
        prompt.show();
    }
    void completed(JSONObject original,String reason){
        Session s=session;if(s==null||testId.isEmpty())return;
        JSONObject o=base(s,testId,"finished");if(!stopId.isEmpty())put(o,"stop_command_id",stopId);
        String sample=original.optString("sample_type");if(Arrays.asList("live","movie","episode","4k_category","tamil_sports","english_sports","channel_switch").contains(sample))put(o,"sample_type",sample);
        put(o,"outcome",reason.equals("sample time limit reached")?"time_limit":reason.equals("stream ended")?"stream_ended":reason.equals("user stopped")||reason.equals("user approved remote stop")?"stopped":reason.equals("playback failed")?"playback_failed":"resolution_or_playback_failed");
        for(String k:new String[]{"android_sdk","test_seconds","sample_index","vod_page","resolve_ms","ready_ms","first_video_frame_ms","fatal_http_status","last_observed_http_status","playback_error_code","sample_elapsed_ms","buffer_events_after_ready_excluding_seek","buffer_ms_after_ready_excluding_seek","seek_buffer_events","seek_buffer_ms","completed_load_bytes","dropped_frames","duration_ms","seekable","live","completed_requested_window","completed_load_count","completed_load_duration_ms","max_load_duration_ms","audio_switch_requests","seek_attempt_unavailable","seek_pending_at_stop","channel_window_seconds","first_channel_completed","first_channel_ready_ms","first_channel_frame_ms","first_channel_elapsed_ms","same_session_reuse_attempted","same_session_reuse_accepted","second_resolve_ms","channel_switch_to_frame_ms","second_channel_completed"})copyPrimitive(original,o,k);
        JSONArray src=original.optJSONArray("tracks"),dst=new JSONArray();if(src!=null)for(int i=0;i<Math.min(src.length(),32);i++){JSONObject x=src.optJSONObject(i);if(x==null)continue;JSONObject row=new JSONObject();for(String k:new String[]{"width","height","fps","bitrate","channels","sample_rate","selected","track_type","supported","color_transfer","color_space","hdr_static_metadata_present"})copyPrimitive(x,row,k);String mime=x.optString("mime");if(Arrays.asList("video/avc","video/hevc","video/av01","video/x-vnd.on2.vp9","video/mpeg2","audio/mp4a-latm","audio/ac3","audio/eac3","audio/eac3-joc","audio/opus","audio/mpeg","audio/vnd.dts","audio/vnd.dts.hd","audio/true-hd").contains(mime))put(row,"mime",mime);String lang=x.optString("language","").toLowerCase(Locale.ROOT);if(Arrays.asList("en","eng","ta","tam","und").contains(lang))put(row,"reported_language",lang);dst.put(row);}put(o,"tracks",dst);
        String transport=original.optString("transport_scheme"),hint=original.optString("url_extension_hint");
        if(Arrays.asList("https","http").contains(transport))put(o,"transport_scheme",transport);
        if(Arrays.asList("HLS","DASH","MP4","Matroska","MPEG-TS","unknown").contains(hint))put(o,"url_extension_hint",hint);
        JSONObject caps=original.optJSONObject("portal_capabilities"),safeCaps=new JSONObject();
        if(caps!=null)for(String k:new String[]{"hd","enable_tv_archive","enable_timeshift","enable_vod","enable_epg","max_page_items","page_size","hls_fast_start","playback_buffer_size","playback_buffer_bytes","enable_buffering_indication","tv_playback_retry_limit","fading_tv_retry_timeout","keep_alive","playback_limit","ts_enabled","ts_buffer_use"})copyPrimitive(caps,safeCaps,k);
        put(o,"portal_capabilities",safeCaps);
        JSONArray measurements=original.optJSONArray("request_timings"),safeMeasurements=new JSONArray();
        if(measurements!=null)for(int i=0;i<Math.min(measurements.length(),40);i++){JSONObject x=measurements.optJSONObject(i);if(x==null)continue;JSONObject m=new JSONObject();String phase=x.optString("phase");if(Arrays.asList("stb.handshake","stb.get_profile","itv.get_genres","itv.get_all_channels","vod.get_categories","vod.get_ordered_list","vod.create_link","itv.create_link").contains(phase))put(m,"phase",phase);else put(m,"phase","other");for(String k:new String[]{"http_status","elapsed_ms","response_bytes","parsed","returned_rows","reported_total_items"})copyPrimitive(x,m,k);safeMeasurements.put(m);}
        put(o,"request_timings",safeMeasurements);
        copyRows(original,o,"load_errors",50,new String[]{"http_status","data_type","track_type","elapsed_ms","bytes_loaded","canceled"});
        copyRows(original,o,"seek_tests",30,new String[]{"target_ms","observed_ms","elapsed_ms","position_reached"});
        testId="";stopId="";publish(s,o);
    }
    private static void copyRows(JSONObject from,JSONObject to,String name,int limit,String[] keys){JSONArray src=from.optJSONArray(name),dst=new JSONArray();if(src!=null)for(int i=0;i<Math.min(src.length(),limit);i++){JSONObject x=src.optJSONObject(i);if(x==null)continue;JSONObject row=new JSONObject();for(String k:keys)copyPrimitive(x,row,k);dst.put(row);}put(to,name,dst);}
    private static void copyPrimitive(JSONObject from,JSONObject to,String k){Object v=from.opt(k);if(v instanceof Number||v instanceof Boolean)put(to,k,v);}
    private static void put(JSONObject o,String k,Object v){try{o.put(k,v);}catch(JSONException ignored){}}
    private static JSONObject base(Session s,String id,String state){JSONObject o=new JSONObject();put(o,"schema",1);put(o,"session_id",s.id);put(o,"command_id",id);put(o,"state",state);put(o,"timestamp_ms",System.currentTimeMillis());return o;}
    private void publish(Session s,JSONObject o){
        if(session!=s||destroyed)return;io.execute(()->{try{
            writeReport(s,o);
            ui.post(()->{if(session==s)status.setText("Bridge connected • "+s.id+"\nReport posted: "+o.optString("state"));});
        }catch(Exception e){ui.post(()->{if(session==s)status.setText("Could not post report: "+errorLabel(e)+". Local export remains available; disconnect/reconnect to retry a new test.");});}});
    }
    private void writeReport(Session s,JSONObject o)throws Exception{
        assertPrivate(s);JSONObject old=read(s,"report.json",true);
        JSONObject body=new JSONObject();body.put("message","JB Phone Diag: update redacted test result");body.put("branch",s.branch);body.put("content",Base64.encodeToString(o.toString(2).getBytes(StandardCharsets.UTF_8),Base64.NO_WRAP));if(old!=null)body.put("sha",old.getString("sha"));
        request(s,"PUT","/contents/jb-phone-diag/report.json",body,false);
    }
    private static final class AccessFailure extends IOException {final String detail;AccessFailure(String detail){super();this.detail=detail;}}
    private static String errorLabel(Exception e){
        if(e instanceof AccessFailure)return ((AccessFailure)e).detail;
        if(e instanceof UnknownHostException)return "DNS lookup failed";
        if(e instanceof SocketTimeoutException)return "network timeout";
        if(e instanceof javax.net.ssl.SSLException)return "TLS connection failed";
        if(e instanceof ConnectException)return "network connection unavailable";
        return "network or response error";
    }
    private void assertPrivate(Session s)throws Exception{JSONObject r=request(s,"GET","",null,false);if(r==null||!r.optBoolean("private",false))throw new AccessFailure("private repository required");}
    private JSONObject read(Session s,String filename,boolean missing)throws Exception{return request(s,"GET","/contents/jb-phone-diag/"+filename+"?ref="+URLEncoder.encode(s.branch,"UTF-8"),null,missing);}
    private JSONObject request(Session s,String method,String suffix,JSONObject data,boolean missing)throws Exception{
        if(session!=s||Thread.currentThread().isInterrupted())throw new IOException("Session ended");
        HttpURLConnection c=(HttpURLConnection)new URL("https://api.github.com/repos/"+s.repo+suffix).openConnection();
        try{c.setInstanceFollowRedirects(false);c.setConnectTimeout(8000);c.setReadTimeout(8000);c.setRequestMethod(method);c.setRequestProperty("Accept","application/vnd.github+json");c.setRequestProperty("Authorization","Bearer "+s.token);c.setRequestProperty("X-GitHub-Api-Version","2022-11-28");c.setRequestProperty("User-Agent","JB-Phone-Diag-6.4");
            if(data!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json");try(OutputStream out=c.getOutputStream()){out.write(data.toString().getBytes(StandardCharsets.UTF_8));}}
            int rc=c.getResponseCode();if(rc==404&&missing)return null;if(rc<200||rc>=300)throw new AccessFailure("GitHub HTTP "+rc+(rc==401?" — token invalid or expired":rc==403?" — token permissions or rate limit":rc==404?" — repository or branch not accessible":rc==409||rc==422?" — initialize the branch or check write access":""));
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>262144)throw new IOException("Response too large");out.write(b,0,n);}return new JSONObject(out.toString("UTF-8"));}
        }finally{c.disconnect();}
    }
}
