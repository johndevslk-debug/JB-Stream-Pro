package com.jb.inspector;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.graphics.Color;
import android.widget.*;
import android.view.View;
import android.text.InputType;
import org.json.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.*;

public class InspectorActivity extends Activity {
    EditText endpoint,mac,budget; CheckBox deep,details,epg,http,wifi; Spinner mode; TextView status; Button start,resume,stop,export;
    final android.os.Handler handler=new android.os.Handler(android.os.Looper.getMainLooper());
    final Runnable refresh=new Runnable(){public void run(){status.setText(AuditService.status);start.setEnabled(!AuditService.running);resume.setEnabled(!AuditService.running&&new File(getFilesDir(),"audit.state").exists());stop.setEnabled(AuditService.running);export.setEnabled(!AuditService.running&&new File(getFilesDir(),"audit.jsonl").exists());handler.postDelayed(this,750);}};
    @Override public void onCreate(Bundle b){
        super.onCreate(b);ScrollView scroll=new ScrollView(this);LinearLayout root=new LinearLayout(this);root.setOrientation(1);int p=(int)(20*getResources().getDisplayMetrics().density);root.setPadding(p,p,p,p);scroll.addView(root);setContentView(scroll);
        TextView t=new TextView(this);t.setText("JB Phone Diag 6.4");t.setTextSize(26);root.addView(t);
        TextView info=new TextView(this);info.setText("Authorized MAG/Stalker client configuration audit. CONFIG ONLY is selected by default: handshake and profile only. Exports allowlisted client settings; no account secrets or stream URLs. Other Tamil catalog modes remain optional.");root.addView(info);
        endpoint=edit(root,"Exact approved portal API URL (HTTPS preferred)",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);mac=edit(root,"Assigned MAC (XX:XX:XX:XX:XX:XX)",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        budget=edit(root,"Requests per session (10–20000)",InputType.TYPE_CLASS_NUMBER);budget.setText("100");
        mode=new Spinner(this);mode.setAdapter(new ArrayAdapter<String>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"TURBO ALL — config + channels + VOD titles","VOD + channels (catalog only)","DEEP — show / season / episode hierarchy","CHANNELS ONLY","CONFIG ONLY","VOD ONLY"}));root.addView(mode);mode.setSelection(4);
        deep=check(root,"Walk hierarchy (DEEP mode only)",true);details=check(root,"Exact episode files (DEEP mode only)",false);epg=check(root,"Short EPG sample (up to 50 channels)",false);wifi=check(root,"Wi-Fi only",true);http=check(root,"Allow unencrypted HTTP (network exposure risk)",false);
        start=new Button(this);start.setText("START NEW SCAN");root.addView(start);resume=new Button(this);resume.setText("RESUME CHECKPOINT");root.addView(resume);stop=new Button(this);stop.setText("STOP & SAVE PROGRESS");root.addView(stop);export=new Button(this);export.setText("EXPORT INTELLIGENCE ZIP");root.addView(export);status=new TextView(this);root.addView(status);
        Button streams=new Button(this);streams.setText("STREAM / CODEC / SEEK TEST");root.addView(streams);streams.setOnClickListener(v->{if(AuditService.running){status.setText("Stop the catalog scan first.");return;}try{new Collector(endpoint.getText().toString().trim(),mac.getText().toString().trim().toUpperCase(Locale.ROOT),40,http.isChecked(),new AtomicBoolean(),z->{});}catch(Exception ex){AuditService.status="Before stream testing, enter the approved portal URL and assigned MAC; HTTP requires explicit opt-in.";status.setText(AuditService.status);return;}Intent test=new Intent(this,StreamActivity.class).putExtra("url",endpoint.getText().toString().trim()).putExtra("mac",mac.getText().toString().trim().toUpperCase(Locale.ROOT)).putExtra("http",http.isChecked()).putExtra("wifi",wifi.isChecked());startActivity(test);});
        start.setOnClickListener(v->new android.app.AlertDialog.Builder(this).setTitle("New scan").setMessage("Replace the previous private scan? Export it first if needed.").setNegativeButton("Cancel",null).setPositiveButton("Start",(d,w)->launch(false)).show());
        resume.setOnClickListener(v->launch(true));stop.setOnClickListener(v->startService(new Intent(this,AuditService.class).setAction("STOP")));
        export.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/zip").addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_TITLE,"jb_mpv_inspector_v51.zip");startActivityForResult(i,100);});
        mode.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(android.widget.AdapterView<?> p,View v,int pos,long id){deep.setEnabled(pos==2);details.setEnabled(pos==2);epg.setEnabled(pos!=4&&pos!=5);if(pos!=2){deep.setChecked(false);details.setChecked(false);}if(pos==4||pos==5)epg.setChecked(false);}public void onNothingSelected(android.widget.AdapterView<?> p){}});
        if(android.os.Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},101);
    }
    EditText edit(LinearLayout r,String hint,int type){EditText e=new EditText(this);e.setSingleLine(true);e.setHint(hint);e.setInputType(type);r.addView(e);return e;}
    CheckBox check(LinearLayout r,String text,boolean checked){CheckBox c=new CheckBox(this);c.setText(text);c.setChecked(checked);r.addView(c);return c;}
    void launch(boolean again){try{
        String url=endpoint.getText().toString().trim(),m=mac.getText().toString().trim().toUpperCase(Locale.ROOT);
        if(url.isEmpty()){AuditService.status="Enter the provider-approved portal API URL.";status.setText(AuditService.status);return;}
        URI parsed;try{parsed=new URI(url);}catch(Exception ex){AuditService.status="Portal URL format is invalid.";status.setText(AuditService.status);return;}
        if(parsed.getHost()==null||parsed.getRawQuery()!=null||parsed.getFragment()!=null||parsed.getUserInfo()!=null){AuditService.status="Use the exact approved API URL with host, no query or embedded login.";status.setText(AuditService.status);return;}
        if("http".equalsIgnoreCase(parsed.getScheme())&&!http.isChecked()){AuditService.status="This URL uses HTTP. Prefer HTTPS; if your provider only supports HTTP, review the risk notice and explicitly enable HTTP.";status.setText(AuditService.status);return;}
        if(!"http".equalsIgnoreCase(parsed.getScheme())&&!"https".equalsIgnoreCase(parsed.getScheme())){AuditService.status="Portal URL must use HTTPS or explicitly allowed HTTP.";status.setText(AuditService.status);return;}
        if(!m.matches("([0-9A-F]{2}:){5}[0-9A-F]{2}")){AuditService.status="Enter the provider-assigned MAC in XX:XX:XX:XX:XX:XX format.";status.setText(AuditService.status);return;}
        int b;try{b=Integer.parseInt(budget.getText().toString());if(b<10||b>20000)throw new Exception();}catch(Exception ex){AuditService.status="Request budget must be 10–20000.";status.setText(AuditService.status);return;}
        new Collector(url,m,b,http.isChecked(),new AtomicBoolean(),s->{});
        Intent i=new Intent(this,AuditService.class).setAction("SCAN").putExtra("url",url).putExtra("mac",m).putExtra("budget",b).putExtra("http",http.isChecked()).putExtra("deep",deep.isChecked()).putExtra("detail",details.isChecked()).putExtra("epg",epg.isChecked()).putExtra("wifi",wifi.isChecked()).putExtra("mode",mode.getSelectedItemPosition()).putExtra("resume",again);
        if(android.os.Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);
    }catch(Exception e){AuditService.status="Unable to start scan. Check the approved portal configuration and device permissions.";status.setText(AuditService.status);}}
    @Override protected void onStart(){super.onStart();handler.post(refresh);}
    @Override protected void onStop(){handler.removeCallbacks(refresh);super.onStop();}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request!=100||result!=RESULT_OK||data==null||data.getData()==null)return;if(AuditService.running)return;try(OutputStream out=getContentResolver().openOutputStream(data.getData(),"w")){if(out==null)throw new IOException();AuditService.export(getFilesDir(),out);AuditService.status="ZIP exported. Review and attach to ChatGPT.";}catch(Exception e){AuditService.status="Export failed. Retry.";}}

    /** Reusable, independent read-only API collector; no media playback or access-control workarounds. */
    static final class Collector {
        interface Progress {void update(String s);}
        interface RequestTiming {void record(String type,String action,int status,long elapsed,long bytes,Object data);}
        RequestTiming timing;
        static final Set<String> VALUES=new HashSet<>(Arrays.asList("id","movie_id","season_id","episode_id","episode_number","season_number","number","name","title","category","category_id","genre_id","tv_genre_id","genre","genres_str","is_series","year","language","languages","audio_language","audio_languages","lang","language_name","country","hd","archive","tv_archive_duration","added","added_at","date_added","created_at","time","duration","runtime","director","directors","actors","cast","release_date","age_rating","rating","rating_imdb","start_timestamp","stop_timestamp","total_items","max_page_items","page_size","items_per_page","limit","last_page","max_page","series","description","plot"));
        static final Set<String> STRUCT=new HashSet<>(Arrays.asList("data","items","episodes","seasons","results","result","episode","season","series"));
        final URI uri; final String mac; final int max; final AtomicBoolean stop; final Progress progress;
        String token; int calls,errors; long records; boolean incomplete; OutputStream journal; java.io.FileOutputStream fileOut; int mode; boolean wifiOnly; android.content.Context context; final Set<String> completed=new HashSet<>(); File stateFile; String identity; boolean initialized; long committedBytes;
        final Set<String> visited=new HashSet<>(); final ArrayList<Node> queue=new ArrayList<>();
        static final class End extends IOException {End(String s){super(s);}}
        static final class Node {final String cat,movie,season,episode;Node(String c,String m,String s,String e){cat=c;movie=m;season=s;episode=e;}}
        Collector(String url,String m,int budget,boolean clear,AtomicBoolean stop,Progress p)throws Exception{
            uri=new URI(url); String scheme=uri.getScheme();
            if(uri.getHost()==null||uri.getRawQuery()!=null||uri.getUserInfo()!=null||uri.getFragment()!=null||!("https".equalsIgnoreCase(scheme)||(clear&&"http".equalsIgnoreCase(scheme))))throw new IOException();
            if(!m.matches("([0-9A-F]{2}:){5}[0-9A-F]{2}")||budget<10||budget>20000)throw new IOException();
            mac=m;max=budget;this.stop=stop;progress=p;
        }
        static String enc(String s)throws Exception{return URLEncoder.encode(s,"UTF-8");}
        static JSONObject obj(Object...kv)throws JSONException{JSONObject o=new JSONObject();for(int i=0;i<kv.length;i+=2)o.put((String)kv[i],kv[i+1]);return o;}
        void line(JSONObject o)throws IOException{journal.write((o.toString()+"\n").getBytes(StandardCharsets.UTF_8));records++;}
        Object request(String type,String action,String extra,boolean report)throws Exception{
            if(stop.get())throw new End("Cancelled");
            if(calls>=max)throw new End("Request budget reached");
            if(wifiOnly&&context!=null){android.net.ConnectivityManager cm=(android.net.ConnectivityManager)context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE);android.net.NetworkCapabilities caps=cm.getNetworkCapabilities(cm.getActiveNetwork());if(caps==null||!caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI))throw new End("Wi-Fi unavailable; resume when connected");}
            if(calls>0)Thread.sleep(150);
            if(stop.get())throw new End("Cancelled");
            calls++;long t=android.os.SystemClock.elapsedRealtime();
            progress.update("Requests "+calls+" / "+max+" · Records "+records+" · "+type+"."+action);
            HttpURLConnection c=(HttpURLConnection)new URL(uri.toString()+"?type="+enc(type)+"&action="+enc(action)+"&JsHttpRequest=1-xml"+extra).openConnection();
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(18000);
            c.setRequestProperty("Accept","application/json");c.setRequestProperty("User-Agent","JB-Stream-Pro/0.1");
            c.setRequestProperty("Cookie","mac="+enc(mac)+"; stb_lang=en; timezone=America%2FToronto");
            if(token!=null)c.setRequestProperty("Authorization","Bearer "+token);
            int observedStatus=0;long observedBytes=0;Object observedData=null;
            try{
                int code=c.getResponseCode();observedStatus=code;
                if(code!=200){errors++;if(report)line(obj("kind","http_error","type",type,"action",action,"status",code));
                    if(code==401||code==403||code==429||code>=500||(code>=300&&code<400))throw new End("HTTP "+code+" during "+type+"."+action+"; "+(code==401||code==403?"verify assigned profile with provider":code==429?"rate limit; stop and retry later":code>=500?"portal server error":"portal redirected; verify the exact approved API URL"));
                    throw new End("HTTP "+code+" during "+type+"."+action+"; verify the approved portal endpoint");}
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                try(InputStream in=c.getInputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(stop.get())throw new End("Cancelled");bytes.write(b,0,n);observedBytes=bytes.size();if(bytes.size()>20_000_000)throw new End("Response limit reached");}}
                Object data;try{data=new JSONObject(bytes.toString("UTF-8")).get("js");}catch(JSONException ex){throw new End("Invalid portal JSON during "+type+"."+action+"; verify API URL");}
                observedData=data;
                if(report)line(obj("kind","response","type",type,"action",action,"status",code,"ms",android.os.SystemClock.elapsedRealtime()-t,"bytes",bytes.size(),"shape",shape(data,0)));
                return data;
            }catch(End e){throw e;}catch(java.net.UnknownHostException e){throw new End("DNS lookup failed during "+type+"."+action);}catch(java.net.SocketTimeoutException e){throw new End("Network timeout during "+type+"."+action);}catch(javax.net.ssl.SSLException e){throw new End("TLS certificate or handshake failed during "+type+"."+action);}catch(java.net.ConnectException e){throw new End("Connection refused or unreachable during "+type+"."+action);}catch(IOException e){throw new End("Network I/O failure during "+type+"."+action+" ("+e.getClass().getSimpleName()+")");}finally{c.disconnect();if(timing!=null)try{timing.record(type,action,observedStatus,android.os.SystemClock.elapsedRealtime()-t,observedBytes,observedData);}catch(RuntimeException ignored){}}
        }
        // Only explicitly approved, non-secret client settings are exported.
        static JSONObject publicCapabilities(Object p)throws JSONException{
            JSONObject out=new JSONObject();if(!(p instanceof JSONObject))return out;JSONObject in=(JSONObject)p;
            for(String k:new String[]{"hd","enable_tv_archive","enable_timeshift","enable_pvr","enable_vod","enable_epg","max_page_items","page_size","hls_fast_start","playback_buffer_size","playback_buffer_bytes","enable_buffering_indication","enable_arrow_keys_setpos","tv_playback_retry_limit","fading_tv_retry_timeout","keep_alive","playback_limit","strict_stb_type_check","ts_enabled","ts_buffer_use","tv_archive_continued","force_ch_link_check"}){
                Object v=in.opt(k);if(v instanceof Boolean||v instanceof Number)out.put(k,v);
                else if(v instanceof String&&((String)v).matches("(?i)([0-9]{1,12}|true|false|yes|no|on|off|enabled|disabled)"))out.put(k,v);
            }
            for(String k:new String[]{"stb_lang","pri_audio_lang","sec_audio_lang","rtsp_type","rtsp_flags"}){
                Object v=in.opt(k);if(v instanceof String&&((String)v).matches("[A-Za-z0-9_, -]{0,24}"))out.put(k,v);else if(v instanceof Number||v instanceof Boolean)out.put(k,v);
            }
            for(String k:new String[]{"version","ver","api_version","stalker_version","middleware_version","image_version"}){
                Object v=in.opt(k);if(v instanceof Number)out.put(k,v);else if(v instanceof String){
                    String x=(String)v;java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?i)^(?:(?:stalker|ministra|version|ver|v)[ :_-]*)?([0-9]{1,4}(?:\\.[0-9]{1,5}){1,4})(?:$|[ ;,\\r\\n])").matcher(x);
                    if(m.find())out.put(k,m.group(1));
                }
            }
            for(String k:new String[]{"allowed_stb_types","allowed_stb_types_for_local_recording"}){
                JSONArray a=in.optJSONArray(k);if(a==null)continue;JSONArray b=new JSONArray();
                for(int i=0;i<Math.min(a.length(),200);i++){Object v=a.opt(i);if(v instanceof String&&((String)v).matches("(?i)(?:MAG|AURA|AUR|WR|IPTV|STB|MINISTRA|ANDROID|SMARTTV|SMART TV|WEBOS|TIZEN|TVIP|FORMULER|BROWSER|PC|IOS|APPLE TV|DUNE|NV)[A-Z0-9 _.-]{0,32}"))b.put(v);}
                out.put(k,b);out.put(k+"_reported_count",a.length());out.put(k+"_exported_count",b.length());
            }
            return out;
        }
        static String clean(String s){
            // Avoid URLs, embedded account-like secrets and email addresses in shareable metadata.
            if(s.matches("(?is).*([a-z][a-z0-9+.-]*://|www\\.|@|bearer\\s|token\\s*=|password\\s*=|(?:[0-9a-f]{2}:){5}[0-9a-f]{2}).*"))return "[redacted]";
            return s.substring(0,Math.min(800,s.length()));
        }
        static String id(JSONObject o,String... keys){for(String k:keys){String s=o.optString(k,"");if(s.matches("[0-9]{1,20}"))return s;}return "";}
        static String fieldName(String key){return key.matches("[A-Za-z_][A-Za-z0-9_]{0,63}")?key:"[dynamic_key]";}
        static Object shape(Object o,int depth)throws JSONException{
            if(o==null||o==JSONObject.NULL)return "null";
            if(depth>=4)return o instanceof JSONObject?"object":o instanceof JSONArray?"array":o.getClass().getSimpleName();
            if(o instanceof JSONObject){JSONObject out=new JSONObject();Iterator<String> it=((JSONObject)o).keys();int n=0;while(it.hasNext()&&n++<250){String k=it.next();out.put(fieldName(k),shape(((JSONObject)o).opt(k),depth+1));}return out;}
            if(o instanceof JSONArray){JSONArray a=(JSONArray)o;JSONObject out=obj("array_length",a.length());if(a.length()>0)out.put("first_item_shape",shape(a.opt(0),depth+1));return out;}
            return o instanceof Number?"number":o instanceof Boolean?"boolean":"string";
        }
        static Object safe(Object o,int depth)throws JSONException{
            if(o==null||o==JSONObject.NULL)return JSONObject.NULL;
            if(depth>5)return "[depth_limit]";
            if(o instanceof JSONObject){JSONObject in=(JSONObject)o,out=new JSONObject(),fields=new JSONObject();Iterator<String> keys=in.keys();int n=0;
                while(keys.hasNext()&&n++<250){String k=keys.next();Object v=in.opt(k);fields.put(fieldName(k),shape(v,3));
                    if(VALUES.contains(k)||STRUCT.contains(k)){if(v instanceof String)out.put(k,clean((String)v));else if(v instanceof JSONObject||v instanceof JSONArray)out.put(k,safe(v,depth+1));else out.put(k,v);}
                    else if(k.equals("cmd")||k.equals("command")||k.equals("logo")||k.equals("poster")||k.equals("screenshot_uri")||k.equals("poster_url"))out.put(k+"_present",v!=null&&v!=JSONObject.NULL&&!Arrays.asList("","0","false","null").contains(String.valueOf(v).trim().toLowerCase(Locale.ROOT)));
                }out.put("_field_shapes",fields);return out;
            }
            if(o instanceof JSONArray){JSONArray a=(JSONArray)o,out=new JSONArray();for(int i=0;i<Math.min(a.length(),500);i++)out.put(safe(a.opt(i),depth+1));return out;}
            if(o instanceof String)return clean((String)o);return o;
        }
        static JSONArray rows(Object o){if(o instanceof JSONArray)return (JSONArray)o;if(o instanceof JSONObject)return ((JSONObject)o).optJSONArray("data");return null;}
        static boolean series(JSONObject o){return o.optInt("is_series",0)==1||"true".equalsIgnoreCase(o.optString("is_series"));}
        void enqueue(Node n)throws Exception{String k=n.cat+"/"+n.movie+"/"+n.season+"/"+n.episode;if(visited.add(k)){if(queue.size()>=100000)throw new End("Hierarchy limit reached");queue.add(n);}}
        void catalog(Node n,boolean descend,boolean detail)throws Exception{
            HashSet<String> seenPages=new HashSet<>(),seenIds=new HashSet<>();
            boolean complete=false;int fetched=0,total=-1;
            for(int page=1;page<=5000;page++){
                String extra="&movie_id="+enc(n.movie)+"&season_id="+enc(n.season)+"&episode_id="+enc(n.episode)+"&fav=0&hd=0&not_ended=0&max_page_items=200&p="+page+"&category="+enc(n.cat)+"&sortby=added";
                Object response=request("vod","get_ordered_list",extra,true);
                JSONArray a=rows(response);JSONObject env=response instanceof JSONObject?(JSONObject)response:null;
                if(env!=null)total=env.optInt("total_items",total);
                line(obj("kind","page","category",n.cat,"movie",n.movie,"season",n.season,"episode",n.episode,"page",page,"rows",a==null?-1:a.length(),"reported_total",total,"reported_page_size",env==null?-1:env.optInt("max_page_items",-1),"envelope_shape",shape(response,0)));
                if(!n.episode.equals("0")){line(obj("kind","episode_detail","category",n.cat,"movie",n.movie,"season",n.season,"episode",n.episode,"payload",safe(response,0)));complete=true;break;}
                if(a==null)break;
                if(a.length()==0){complete=total<0||fetched>=total;break;}
                ArrayList<String> keys=new ArrayList<>();
                for(int i=0;i<a.length();i++){JSONObject row=a.optJSONObject(i);if(row!=null)keys.add(id(row,"id","movie_id","season_id","episode_id")+"|"+row.optString("name",row.optString("title",""))+"|"+row.optString("episode_number")+"|"+row.optString("season_number"));}
                Collections.sort(keys);if(!seenPages.add(keys.toString()))break;
                fetched+=a.length();
                for(int i=0;i<a.length();i++){JSONObject row=a.optJSONObject(i);if(row==null)continue;
                    String rid=id(row,"id","movie_id","season_id","episode_id");if(!rid.isEmpty())seenIds.add(rid);
                    line(obj("kind","vod_row","category",n.cat,"movie",n.movie,"season",n.season,"episode",n.episode,"page",page,"row",safe(row,0)));
                    if(descend&&!rid.isEmpty()&&!rid.equals("0")){
                        if(n.movie.equals("0")&&series(row))enqueue(new Node(n.cat,rid,"0","0"));
                        else if(!n.movie.equals("0")&&n.season.equals("0")){String sid=id(row,"season_id","id");if(!sid.isEmpty()&&!sid.equals("0"))enqueue(new Node(n.cat,n.movie,sid,"0"));}
                        else if(detail&&!n.season.equals("0")){String eid=id(row,"episode_id","id");if(!eid.isEmpty()&&!eid.equals("0"))enqueue(new Node(n.cat,n.movie,n.season,eid));}
                    }
                }
                // Turbo: a reported total is sufficient only when all IDs are distinct and present.
                if(mode!=2&&total>0&&fetched==total&&seenIds.size()==total){complete=true;break;}
                // Otherwise continue until empty or repeated page.
            }
            if(!complete)incomplete=true;
            line(obj("kind","list_summary","category",n.cat,"movie",n.movie,"season",n.season,"episode",n.episode,"rows_seen",fetched,"unique_numeric_ids",seenIds.size(),"reported_total",total,"ended_cleanly",complete));
        }
        static String key(Node n){return n.cat+"/"+n.movie+"/"+n.season+"/"+n.episode;}
        static String hash(String s)throws Exception{byte[] b=java.security.MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));StringBuilder h=new StringBuilder();for(byte x:b)h.append(String.format(Locale.ROOT,"%02x",x&255));return h.toString();}
        void checkpoint()throws Exception{
            journal.flush();fileOut.getFD().sync();
            JSONArray q=new JSONArray();for(Node n:queue)q.put(new JSONArray(Arrays.asList(n.cat,n.movie,n.season,n.episode)));
            JSONObject st=obj("identity",identity,"offset",fileOut.getChannel().position(),"records",records,"initialized",initialized,"queue",q,"completed",new JSONArray(completed),"incomplete",incomplete);
            android.util.AtomicFile atomic=new android.util.AtomicFile(stateFile);FileOutputStream a=atomic.startWrite();try{a.write(st.toString().getBytes(StandardCharsets.UTF_8));atomic.finishWrite(a);}catch(Exception e){atomic.failWrite(a);throw e;}committedBytes=st.getLong("offset");
        }
        void restore(File log)throws Exception{
            android.util.AtomicFile atomic=new android.util.AtomicFile(stateFile);JSONObject s=new JSONObject(new String(atomic.readFully(),StandardCharsets.UTF_8));if(!identity.equals(s.getString("identity")))throw new End("Resume requires same portal, assigned MAC and scan options");
            committedBytes=s.getLong("offset");records=s.getLong("records");initialized=s.getBoolean("initialized");incomplete=s.optBoolean("incomplete");
            if(!log.isFile()||log.length()<committedBytes)throw new End("Checkpoint data missing; export then start new scan");
            try(RandomAccessFile r=new RandomAccessFile(log,"rw")){r.setLength(committedBytes);}
            JSONArray q=s.getJSONArray("queue");for(int i=0;i<q.length();i++){JSONArray a=q.getJSONArray(i);enqueue(new Node(a.getString(0),a.getString(1),a.getString(2),a.getString(3)));}
            JSONArray done=s.getJSONArray("completed");for(int i=0;i<done.length();i++)completed.add(done.getString(i));
        }
        static boolean tamil(JSONObject c){String s=c.optString("title",c.optString("name","")).toLowerCase(Locale.ROOT);return s.contains("tamil")||s.contains("தமிழ்");}
        static int depth(Node n){return !n.episode.equals("0")?3:!n.season.equals("0")?2:!n.movie.equals("0")?1:0;}
        String run(File dir,boolean descend,boolean detail,boolean withEpg,boolean again,int scanMode,boolean wifi,android.content.Context ctx)throws Exception{
            mode=scanMode;wifiOnly=wifi;context=ctx;stateFile=new File(dir,"audit.state");File log=new File(dir,"audit.jsonl");File summary=new File(dir,"audit-summary.json");
            identity=hash("universal-v4|"+uri.toString()+"|"+mac+"|"+mode+"|"+descend+"|"+detail+"|"+withEpg);
            if(again){restore(log);}else{new android.util.AtomicFile(stateFile).delete();if(log.exists()&&!log.delete())throw new IOException();if(summary.exists())summary.delete();}
            String reason="Selected scan finished";boolean finished=false;
            try(FileOutputStream f=new FileOutputStream(log,true)){
                fileOut=f;journal=f;
                try{
                    checkpoint();
                    Object h=request("stb","handshake","&token=",true);
                    if(!(h instanceof JSONObject))throw new End("Handshake unavailable");
                    token=((JSONObject)h).optString("token","");if(token.isEmpty()||token.matches(".*[\\r\\n].*"))throw new End("No authorized session");
                    Object profile=request("stb","get_profile","",true);line(obj("kind","client_config","shape",shape(profile,0),"public_capabilities",publicCapabilities(profile)));
                    if(!initialized){
                        JSONArray ch=new JSONArray();
                        if(mode!=4&&mode!=5){
                        Object genres=request("itv","get_genres","",true);JSONArray g=rows(genres);
                        HashSet<String> tamilGenres=new HashSet<>();if(g!=null)for(int i=0;i<g.length();i++){JSONObject cat=g.optJSONObject(i);if(cat==null||!tamil(cat))continue;String gid=id(cat,"id");if(!gid.isEmpty()){tamilGenres.add(gid);line(obj("kind","tv_category","row",safe(cat,0)));}}
                        Object channels=request("itv","get_all_channels","",true);JSONArray allChannels=rows(channels);if(allChannels==null){incomplete=true;line(obj("kind","channel_list_unavailable"));}if(allChannels!=null)for(int i=0;i<allChannels.length();i++){JSONObject row=allChannels.optJSONObject(i);if(row==null)continue;String gid=id(row,"tv_genre_id","genre_id");if(tamilGenres.contains(gid)||tamil(row)||row.optString("language","").toLowerCase(Locale.ROOT).matches("ta|tam|tamil|தமிழ்"))ch.put(row);}
                        if(ch!=null)for(int i=0;i<ch.length();i++)line(obj("kind","channel","row",safe(ch.opt(i),0)));
                        }
                        if(mode!=3&&mode!=4){
                            Object cats=request("vod","get_categories","",true);JSONArray ca=rows(cats);
                            if(ca==null)throw new End("VOD category list unsupported");
                            ArrayList<JSONObject> categories=new ArrayList<>();
                            for(int i=0;i<ca.length();i++){JSONObject c=ca.optJSONObject(i);if(c!=null&&tamil(c)){line(obj("kind","vod_category","row",safe(c,0)));categories.add(c);}}
                            categories.sort((a,b)->Boolean.compare(tamil(b),tamil(a)));
                            if(mode==2)categories.sort((a,b)->Integer.compare(rank(a),rank(b)));
                            for(JSONObject c:categories){if(!tamil(c))continue;String cid=id(c,"id");if(!cid.isEmpty()&&!cid.equals("0"))enqueue(new Node(cid,"0","0","0"));}
                        }
                        if(withEpg&&ch!=null)for(int i=0;i<Math.min(ch.length(),50);i++){JSONObject c=ch.optJSONObject(i);if(c==null)continue;String cid=id(c,"id");if(cid.isEmpty())continue;
                            try{Object guide=request("itv","get_short_epg","&ch_id="+enc(cid)+"&size=5",true);line(obj("kind","epg","channel",cid,"payload",safe(guide,0)));}
                            catch(End e){throw e;}catch(Exception e){incomplete=true;line(obj("kind","epg_unavailable","channel",cid,"error",e.getClass().getSimpleName()));}}
                        initialized=true;checkpoint();
                    }
                    // Depth-first priority ensures episodes are visited before the next top-level catalog.
                    while(true){
                        Node next=null;
                        for(Node candidate:queue){if(completed.contains(key(candidate)))continue;if(next==null||(mode==2&&depth(candidate)>depth(next)))next=candidate;}
                        if(next==null)break;
                        try{catalog(next,descend&&mode==2,detail&&mode==2);}
                        catch(End e){throw e;}
                        catch(Exception e){incomplete=true;line(obj("kind","list_error","category",next.cat,"movie",next.movie,"season",next.season,"episode",next.episode,"error",e.getClass().getSimpleName()));}
                        completed.add(key(next));checkpoint();
                    }
                    finished=!incomplete;
                }catch(End e){reason=e.getMessage();}catch(Exception e){reason="Request or response failed ("+e.getClass().getSimpleName()+")";}
                finally{token=null;journal.flush();f.getFD().sync();}
            }
            JSONObject report=obj("format_version",4,"scope","Tamil-labeled content only","requests_this_session",calls,"http_errors",errors,"records",records,"committed_bytes",committedBytes,"scheduled_lists",queue.size(),"completed_list_attempts",completed.size(),"finished_selected_scope",finished,"status",reason,"mode",mode,"show_hierarchy",descend&&mode==2,"exact_episode_details",detail&&mode==2,"epg_sample",withEpg,"note","Resume is at completed-list boundaries; partial last list may be scanned again. No admin access, stream URLs or playback testing. Numeric IDs only. Failed list attempts are reported, not retried automatically.");
            try(FileOutputStream s=new FileOutputStream(summary)){s.write(report.toString(2).getBytes(StandardCharsets.UTF_8));}
            return (finished?"Selected audit complete. ":"Partial audit saved. ")+reason+" — "+calls+" requests, "+records+" records.";
        }
        static int rank(JSONObject c){String s=c.optString("title",c.optString("name","")).toLowerCase(Locale.ROOT);return (s.contains("series")||s.contains("show")||s.contains("serial"))?0:1;}
    }
}
