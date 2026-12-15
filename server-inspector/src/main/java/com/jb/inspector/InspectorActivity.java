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
    EditText endpoint, mac, budget; CheckBox deep, details, epg, http; Button start, stop; TextView status;
    AtomicBoolean cancelled = new AtomicBoolean(); volatile boolean running;
    String savedEndpoint, savedMac; int savedBudget; boolean savedDeep,savedDetails,savedEpg,savedHttp;
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView scroll=new ScrollView(this); LinearLayout root=new LinearLayout(this);root.setOrientation(1);
        int pad=(int)(20*getResources().getDisplayMetrics().density);root.setPadding(pad,pad,pad,pad);
        scroll.addView(root);setContentView(scroll);
        TextView title=new TextView(this);title.setText("JB Server Inspector 1.0");title.setTextSize(26);root.addView(title);
        TextView intro=new TextView(this);intro.setText("Authorized read-only catalog audit. No media downloads, account dumps or credential exports. Large scans can take hours; choose a request budget and run on Wi-Fi. Keep the app open. Save the ZIP and review before sharing.");root.addView(intro);
        endpoint=edit(root,"Exact approved portal API URL (HTTPS preferred)",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_URI);
        mac=edit(root,"Assigned MAC (XX:XX:XX:XX:XX:XX)",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
        budget=edit(root,"Maximum requests (10–20000)",InputType.TYPE_CLASS_NUMBER);budget.setText("1500");
        deep=check(root,"Walk show → season → episode lists",true);
        details=check(root,"Request exact episode detail for every discovered episode (many requests)",false);
        epg=check(root,"Collect short EPG for up to 50 live channels",true);
        http=check(root,"Allow unencrypted HTTP on my own server (credentials can be exposed on the network)",false);
        start=new Button(this);start.setText("START AUDIT & SAVE ZIP");root.addView(start);
        stop=new Button(this);stop.setText("STOP AND KEEP PARTIAL REPORT");stop.setEnabled(false);root.addView(stop);
        status=new TextView(this);status.setText("Ready");root.addView(status);
        start.setOnClickListener(v->prepare());stop.setOnClickListener(v->{cancelled.set(true);stop.setEnabled(false);status.setText("Stopping after current request…");});
    }
    EditText edit(LinearLayout r,String hint,int type){EditText e=new EditText(this);e.setSingleLine(true);e.setHint(hint);e.setInputType(type);r.addView(e);return e;}
    CheckBox check(LinearLayout r,String text,boolean checked){CheckBox c=new CheckBox(this);c.setText(text);c.setChecked(checked);r.addView(c);return c;}
    void prepare(){
        if(running)return;
        try{
            savedEndpoint=endpoint.getText().toString().trim();savedMac=mac.getText().toString().trim().toUpperCase(Locale.ROOT);
            savedBudget=Integer.parseInt(budget.getText().toString());savedDeep=deep.isChecked();savedDetails=details.isChecked();savedEpg=epg.isChecked();savedHttp=http.isChecked();
            new Collector(savedEndpoint,savedMac,savedBudget,savedHttp,new AtomicBoolean(),s->{});
            Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/zip");i.putExtra(Intent.EXTRA_TITLE,"jb_server_inspector.zip");startActivityForResult(i,100);
        }catch(Exception e){status.setText("Enter a valid exact API URL, assigned MAC and request budget (10–20000). HTTP requires explicit consent.");}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);if(request!=100||result!=RESULT_OK||data==null||data.getData()==null||running)return;
        cancelled.set(false);running=true;start.setEnabled(false);stop.setEnabled(true);
        android.net.Uri dest=data.getData();
        new Thread(()->{
            String message;
            try(OutputStream out=getContentResolver().openOutputStream(dest,"w")){
                if(out==null)throw new IOException();
                Collector c=new Collector(savedEndpoint,savedMac,savedBudget,savedHttp,cancelled,s->runOnUiThread(()->status.setText(s)));
                message=c.run(out,savedDeep,savedDetails,savedEpg);
            }catch(Exception e){message="Export failed. Check storage and retry. No credentials are displayed.";}
            final String done=message;runOnUiThread(()->{running=false;start.setEnabled(true);stop.setEnabled(false);status.setText(done);});
        },"JB-catalog-audit").start();
    }
    @Override protected void onDestroy(){cancelled.set(true);super.onDestroy();}

    /** Reusable, independent read-only API collector; no media playback or access-control workarounds. */
    static final class Collector {
        interface Progress {void update(String s);}
        static final Set<String> VALUES=new HashSet<>(Arrays.asList("id","movie_id","season_id","episode_id","episode_number","season_number","number","name","title","category","category_id","genre_id","tv_genre_id","genre","genres_str","is_series","year","language","languages","audio_language","audio_languages","lang","language_name","country","hd","archive","tv_archive_duration","added","added_at","date_added","created_at","time","duration","runtime","rating","rating_imdb","start_timestamp","stop_timestamp","total_items","max_page_items","page_size","items_per_page","limit","last_page","max_page","series","description","plot"));
        static final Set<String> STRUCT=new HashSet<>(Arrays.asList("data","items","episodes","seasons","results","result","episode","season","series"));
        final URI uri; final String mac; final int max; final AtomicBoolean stop; final Progress progress;
        String token; int calls,errors; long records; boolean incomplete; ZipOutputStream zip;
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
        void line(JSONObject o)throws IOException{zip.write((o.toString()+"\n").getBytes(StandardCharsets.UTF_8));records++;}
        Object request(String type,String action,String extra,boolean report)throws Exception{
            if(stop.get())throw new End("Cancelled");
            if(calls>=max)throw new End("Request budget reached");
            if(calls>0)Thread.sleep(300);
            if(stop.get())throw new End("Cancelled");
            calls++;long t=android.os.SystemClock.elapsedRealtime();
            progress.update("Requests "+calls+" / "+max+" · Records "+records+" · "+type+"."+action);
            HttpURLConnection c=(HttpURLConnection)new URL(uri.toString()+"?type="+enc(type)+"&action="+enc(action)+"&JsHttpRequest=1-xml"+extra).openConnection();
            c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(18000);
            c.setRequestProperty("Accept","application/json");c.setRequestProperty("User-Agent","JB-Stream-Pro/0.1");
            c.setRequestProperty("Cookie","mac="+enc(mac)+"; stb_lang=en; timezone=America%2FToronto");
            if(token!=null)c.setRequestProperty("Authorization","Bearer "+token);
            try{
                int code=c.getResponseCode();
                if(code!=200){errors++;if(report)line(obj("kind","http_error","type",type,"action",action,"status",code));
                    if(code==401||code==403||code==429||code>=500||(code>=300&&code<400))throw new End("Stopped on HTTP "+code);
                    throw new IOException("HTTP error");}
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                try(InputStream in=c.getInputStream()){byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(stop.get())throw new End("Cancelled");bytes.write(b,0,n);if(bytes.size()>20_000_000)throw new End("Response limit reached");}}
                Object data=new JSONObject(bytes.toString("UTF-8")).get("js");
                if(report)line(obj("kind","response","type",type,"action",action,"status",code,"ms",android.os.SystemClock.elapsedRealtime()-t,"bytes",bytes.size(),"shape",shape(data,0)));
                return data;
            }finally{c.disconnect();}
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
                        else if(!n.movie.equals("0")&&n.season.equals("0"))enqueue(new Node(n.cat,n.movie,rid,"0"));
                        else if(detail&&!n.season.equals("0")){String eid=id(row,"episode_id","id");if(!eid.isEmpty()&&!eid.equals("0"))enqueue(new Node(n.cat,n.movie,n.season,eid));}
                    }
                }
                // Keep going to an empty or repeated page, even when the reported total is unreliable.
            }
            if(!complete)incomplete=true;
            line(obj("kind","list_summary","category",n.cat,"movie",n.movie,"season",n.season,"episode",n.episode,"rows_seen",fetched,"unique_numeric_ids",seenIds.size(),"reported_total",total,"ended_cleanly",complete));
        }
        String run(OutputStream out,boolean descend,boolean detail,boolean withEpg)throws Exception{
            String reason="Selected scan finished";boolean finished=false;
            try(ZipOutputStream z=new ZipOutputStream(out)){
                zip=z;z.putNextEntry(new ZipEntry("catalog.jsonl"));
                try{
                    Object h=request("stb","handshake","&token=",false);
                    if(!(h instanceof JSONObject))throw new End("Handshake unavailable");
                    token=((JSONObject)h).optString("token","");if(token.isEmpty()||token.matches(".*[\\r\\n].*"))throw new End("No authorized session");
                    request("stb","get_profile","",false); // Response deliberately discarded.
                    Object genres=request("itv","get_genres","",true);JSONArray g=rows(genres);
                    if(g!=null)for(int i=0;i<g.length();i++)line(obj("kind","tv_category","row",safe(g.opt(i),0)));
                    Object channels=request("itv","get_all_channels","",true);JSONArray ch=rows(channels);
                    if(ch!=null)for(int i=0;i<ch.length();i++)line(obj("kind","channel","row",safe(ch.opt(i),0)));
                    Object cats=request("vod","get_categories","",true);JSONArray ca=rows(cats);
                    if(ca==null)throw new End("VOD category list unsupported");
                    for(int i=0;i<ca.length();i++){JSONObject c=ca.optJSONObject(i);if(c==null)continue;
                        line(obj("kind","vod_category","row",safe(c,0)));String id=id(c,"id");if(!id.isEmpty()&&!id.equals("0"))enqueue(new Node(id,"0","0","0"));}
                    if(withEpg&&ch!=null)for(int i=0;i<Math.min(ch.length(),50);i++){JSONObject c=ch.optJSONObject(i);if(c==null)continue;String id=id(c,"id");if(id.isEmpty())continue;
                        try{Object guide=request("itv","get_short_epg","&ch_id="+enc(id)+"&size=5",true);line(obj("kind","epg","channel",id,"payload",safe(guide,0)));}
                        catch(End e){throw e;}catch(Exception e){incomplete=true;line(obj("kind","epg_unavailable","channel",id));}}
                    for(int j=0;j<queue.size();j++){Node n=queue.get(j);
                        try{catalog(n,descend,detail);}catch(End e){throw e;}catch(Exception e){incomplete=true;line(obj("kind","list_error","category",n.cat,"movie",n.movie,"season",n.season,"episode",n.episode));}}
                    finished=!incomplete;
                }catch(End e){reason=e.getMessage();}catch(Exception e){reason="Request or response failed; partial report";}
                finally{token=null;}
                z.closeEntry();z.putNextEntry(new ZipEntry("summary.json"));
                z.write(obj("format_version",1,"requests",calls,"http_errors",errors,"records",records,"scheduled_lists",queue.size(),"finished_selected_scope",finished,"status",reason,"show_hierarchy",descend,"exact_episode_details",detail,"epg_sample",withEpg,"note","Subscriber API only; no admin or database access. Numeric IDs only for traversal; unsupported or missing data is not proof of absence. No raw commands, account profile, passwords, MAC, tokens or media URLs.").toString(2).getBytes(StandardCharsets.UTF_8));
                z.closeEntry();
            }
            return (finished?"Selected audit complete. ":"Partial audit saved. ")+reason+" — "+calls+" requests, "+records+" records. Attach the ZIP in ChatGPT after review.";
        }
    }
}
