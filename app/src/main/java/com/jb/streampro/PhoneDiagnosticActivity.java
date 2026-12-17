package com.jb.streampro;
import android.app.Activity;
import android.os.*;
import android.content.Intent;
import android.widget.*;
import android.view.ViewGroup;
import androidx.media3.common.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import java.util.*;
public class PhoneDiagnosticActivity extends Activity {
 private final Handler h=new Handler(Looper.getMainLooper());
 private final StringBuilder report=new StringBuilder();
 private TextView status; private EditText url,mac; private Button start,share; private PlayerView video;
 private ExoPlayer player; private boolean closed; private long began,bufferStart,bufferMs; private int buffers; private boolean ready;
 private void log(String s){report.append(s).append('\n');status.setText(report.toString());}
 @Override public void onCreate(Bundle b){super.onCreate(b);ScrollView scroll=new ScrollView(this);LinearLayout l=new LinearLayout(this);l.setOrientation(1);l.setPadding(24,48,24,32);scroll.addView(l);setContentView(scroll);
 TextView title=new TextView(this);title.setText("JB Stream Pro — Phone diagnostics");title.setTextSize(23);l.addView(title);
 url=new EditText(this);url.setHint("Authorized portal URL");url.setSingleLine();url.setInputType(17);l.addView(url);
 mac=new EditText(this);mac.setHint("Assigned MAC ID");mac.setSingleLine();l.addView(mac);
 start=new Button(this);start.setText("Run 30-second playback test");l.addView(start);
 share=new Button(this);share.setText("Share sanitized report");share.setEnabled(false);l.addView(share);
 video=new PlayerView(this);l.addView(video,new LinearLayout.LayoutParams(-1,360));status=new TextView(this);status.setTextIsSelectable(true);l.addView(status);
 start.setOnClickListener(v->runTest());share.setOnClickListener(v->{Intent i=new Intent(Intent.ACTION_SEND);i.setType("text/plain");i.putExtra(Intent.EXTRA_TEXT,report.toString());startActivity(Intent.createChooser(i,"Share diagnostic report"));});}
 private void runTest(){start.setEnabled(false);share.setEnabled(false);report.setLength(0);ready=false;buffers=0;bufferMs=0;bufferStart=0;began=SystemClock.elapsedRealtime();log("JB phone diagnostic | Android "+Build.VERSION.SDK_INT);String u=url.getText().toString(),m=mac.getText().toString();new Thread(()->{String stage="configuration";try{PortalClient p=new PortalClient(u,m);stage="portal connection";List<PortalClient.Channel> c=p.connect(s->h.post(()->{if(!closed)log(s);}));h.post(()->{if(!closed)log("Channels: "+c.size());});if(c.isEmpty())throw new java.io.IOException("No channels");stage="stream resolution";PortalClient.Channel selected=c.get(0);for(PortalClient.Channel x:c){if(x.language.toLowerCase(Locale.ROOT).contains("tamil")||p.genres.getOrDefault(x.genre,"").toLowerCase(Locale.ROOT).contains("tamil")){selected=x;break;}}String link=p.resolve(selected);h.post(()->{if(!closed)play(link);});}catch(Exception e){String step=stage,kind=category(e);h.post(()->{if(!closed){log("Failed: "+step+" / "+kind);finishTest();}});}}).start();}
 private static String category(Exception e){String m=e.getMessage();if(m!=null){if(m.startsWith("Portal denied"))return "HTTP 401 or 403";if(m.startsWith("HTTP 404"))return "HTTP 404";if(m.startsWith("No authorized session"))return "No session token";if(m.startsWith("Portal returned non-JSON"))return "Non-JSON response";}if(e instanceof java.net.SocketTimeoutException)return "Timeout";if(e instanceof java.net.UnknownHostException)return "DNS failure";return e.getClass().getSimpleName();}
 private void play(String link){try{player=new ExoPlayer.Builder(this).build();video.setPlayer(player);player.addListener(new Player.Listener(){@Override public void onPlaybackStateChanged(int s){long now=SystemClock.elapsedRealtime();if(s==Player.STATE_BUFFERING){buffers++;if(bufferStart==0)bufferStart=now;}else if(bufferStart!=0){bufferMs+=now-bufferStart;bufferStart=0;}if(s==Player.STATE_READY&&!ready){ready=true;log("First ready: "+(now-began)+" ms from test start");}}@Override public void onPlayerError(PlaybackException e){log("Playback error: "+e.errorCode);finishTest();}@Override public void onVideoSizeChanged(VideoSize s){log("Video: "+s.width+" x "+s.height);}});player.setMediaItem(MediaItem.fromUri(link));player.prepare();player.play();h.postDelayed(()->{if(player!=null)finishTest();},30000);}catch(Exception e){log("Player setup failed: "+category(e));finishTest();}}
 private void finishTest(){h.removeCallbacksAndMessages(null);if(player!=null){log("Playback position ms: "+player.getCurrentPosition());Format f=player.getVideoFormat();if(f!=null)log("Video codec: "+f.sampleMimeType);log("Buffer events: "+buffers);log("Buffer ms: "+(bufferMs+(bufferStart==0?0:SystemClock.elapsedRealtime()-bufferStart)));video.setPlayer(null);player.release();player=null;}log("Heap used MB: "+((Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory())/1048576));start.setEnabled(true);share.setEnabled(true);}
 @Override protected void onDestroy(){closed=true;h.removeCallbacksAndMessages(null);if(player!=null){player.release();player=null;}super.onDestroy();}
}