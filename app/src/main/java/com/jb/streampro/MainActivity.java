package com.jb.streampro;

import android.app.Activity;
import android.os.Bundle;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import android.text.*;
import androidx.media3.common.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private LinearLayout root; private EditText portal,mac,search,direct;
    private TextView status; private ListView list; private PlayerView video; private ExoPlayer player;
    private Button connect,play,generateMacButton,copyMacButton; private PortalClient client;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final List<PortalClient.Channel> channels=new ArrayList<>(), filtered=new ArrayList<>();
    private ArrayAdapter<PortalClient.Channel> adapter;
    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private TextView text(String s,int size){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(Color.WHITE);return t;}
    private EditText input(String hint){EditText e=new EditText(this);e.setHint(hint);e.setSingleLine(true);e.setTextSize(16);return e;}
    private Button button(String title){Button b=new Button(this);b.setText(title);b.setAllCaps(false);return b;}
    @Override public void onCreate(Bundle state){super.onCreate(state);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root=new LinearLayout(this);root.setOrientation(1);root.setPadding(dp(16),dp(12),dp(16),dp(12));root.setOnApplyWindowInsetsListener((v,insets)->{v.setPadding(dp(16)+insets.getSystemWindowInsetLeft(),dp(12)+insets.getSystemWindowInsetTop(),dp(16)+insets.getSystemWindowInsetRight(),dp(12)+insets.getSystemWindowInsetBottom());return insets;});root.setBackgroundColor(Color.rgb(16,24,39));setContentView(root);
        TextView title=text("JB STREAM PRO",24);title.setTextColor(Color.rgb(56,189,248));root.addView(title);
        status=text("Use only your authorized provider account. Generated virtual MAC is saved locally.",13);root.addView(status);
        portal=input("Provider portal URL");portal.setInputType(17);portal.setText("http://new.gprod.co/");root.addView(portal);
        mac=input("Provider-assigned MAC address");mac.setInputType(129);mac.setSaveEnabled(false);root.addView(mac);
        String saved=getPreferences(MODE_PRIVATE).getString("generated_virtual_mac","");if(!saved.isEmpty())mac.setText(saved);
        LinearLayout macActions=new LinearLayout(this);macActions.setOrientation(LinearLayout.HORIZONTAL);root.addView(macActions);
        generateMacButton=button("Generate MAC");macActions.addView(generateMacButton,new LinearLayout.LayoutParams(0,-2,1));generateMacButton.setOnClickListener(v->generateVirtualMac());
        copyMacButton=button("Copy MAC");macActions.addView(copyMacButton,new LinearLayout.LayoutParams(0,-2,1));copyMacButton.setOnClickListener(v->copyVirtualMac());
        connect=button("Connect portal");root.addView(connect);connect.setOnClickListener(v->connect());
        direct=input("Authorized HTTPS stream URL (optional)");direct.setInputType(17);root.addView(direct);
        play=button("Play direct stream");root.addView(play);play.setOnClickListener(v->{try{startPlayback(PortalClient.validateStream(direct.getText().toString()),"Direct stream");}catch(Exception e){status.setText("Enter a valid HTTPS stream URL.");}});
        search=input("Search channels");root.addView(search);
        LinearLayout content=new LinearLayout(this);boolean wide=getResources().getConfiguration().screenWidthDp>=600;content.setOrientation(wide?0:1);root.addView(content,new LinearLayout.LayoutParams(-1,0,1));
        list=new ListView(this);adapter=new ArrayAdapter<>(this,android.R.layout.simple_list_item_1,filtered);list.setAdapter(adapter);
        video=new PlayerView(this);video.setUseController(true);
        if(wide){content.addView(list,new LinearLayout.LayoutParams(0,-1,1));content.addView(video,new LinearLayout.LayoutParams(0,-1,2));}
        else{content.addView(video,new LinearLayout.LayoutParams(-1,0,1));content.addView(list,new LinearLayout.LayoutParams(-1,0,1));}
        list.setOnItemClickListener((p,v,pos,id)->resolve(filtered.get(pos)));
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){} public void onTextChanged(CharSequence s,int a,int b,int c){filter();} public void afterTextChanged(Editable e){}});
    }
    private void generateVirtualMac(){String saved=getPreferences(MODE_PRIVATE).getString("generated_virtual_mac","");if(!saved.isEmpty()){mac.setText(saved);status.setText("Existing virtual MAC restored. Ask your provider to register it.");return;}
        new android.app.AlertDialog.Builder(this).setTitle("Create virtual MAC?").setMessage("This creates a new local identifier for provider registration. It cannot activate a subscription by itself. Your current entry will be replaced.").setNegativeButton("Cancel",null).setPositiveButton("Generate",(dialog,which)->{byte[] bytes=new byte[5];new java.security.SecureRandom().nextBytes(bytes);StringBuilder id=new StringBuilder("02");for(byte b:bytes)id.append(String.format(Locale.ROOT,":%02X",b&255));String value=id.toString();getPreferences(MODE_PRIVATE).edit().putString("generated_virtual_mac",value).apply();mac.setText(value);status.setText("Virtual MAC created. Copy it and ask your provider to authorize it.");}).show();}
    private void copyVirtualMac(){String value=mac.getText().toString().trim().toUpperCase(Locale.ROOT);if(!value.matches("(?:[0-9A-F]{2}:){5}[0-9A-F]{2}")){status.setText("Enter or generate a valid MAC first.");return;}android.content.ClipboardManager clipboard=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);if(clipboard!=null){android.content.ClipData clip=android.content.ClipData.newPlainText("Virtual MAC",value);if(android.os.Build.VERSION.SDK_INT>=33){android.os.PersistableBundle extras=new android.os.PersistableBundle();extras.putBoolean("android.content.extra.IS_SENSITIVE",true);clip.getDescription().setExtras(extras);}clipboard.setPrimaryClip(clip);status.setText("MAC copied. Share only with your authorized provider.");}}
    private void filter(){filtered.clear();String q=search.getText().toString().toLowerCase(Locale.ROOT);for(PortalClient.Channel c:channels)if(c.name.toLowerCase(Locale.ROOT).contains(q))filtered.add(c);adapter.notifyDataSetChanged();}
    private void busy(boolean b){connect.setEnabled(!b);list.setEnabled(!b);play.setEnabled(!b);generateMacButton.setEnabled(!b);copyMacButton.setEnabled(!b);mac.setEnabled(!b);portal.setEnabled(!b);}
    private void connect(){String url=portal.getText().toString().trim(),m=mac.getText().toString();if(url.regionMatches(true,0,"http://",0,7)){new android.app.AlertDialog.Builder(this).setTitle("Unencrypted portal").setMessage("HTTP sends your MAC and session credentials without encryption. Use HTTPS if your provider supports it. Continue only on a trusted network with your authorized account.").setNegativeButton("Cancel",null).setPositiveButton("Connect anyway",(dialog,which)->connectPortal(url,m)).show();return;}connectPortal(url,m);}
    private void connectPortal(String url,String m){busy(true);status.setText("Connecting to authorized portal…");client=null;channels.clear();filter();
        worker.execute(()->{try{PortalClient candidate=new PortalClient(url,m);List<PortalClient.Channel> result=candidate.connect();runOnUiThread(()->{if(isDestroyed())return;client=candidate;channels.addAll(result);filter();status.setText(result.size()+" channels received");busy(false);});}catch(Exception e){fail(e);}});
    }
    private void resolve(PortalClient.Channel channel){PortalClient active=client;if(active==null)return;busy(true);status.setText("Opening channel…");worker.execute(()->{try{String url=active.resolve(channel);runOnUiThread(()->{if(isDestroyed())return;busy(false);startPlayback(url,channel.name);});}catch(Exception e){fail(e);}});}
    private void fail(Exception e){String message=e instanceof java.io.IOException?e.getMessage():"Unsupported portal response or invalid configuration.";if(message==null||message.contains("http://")||message.contains("https://"))message="Connection failed. Check the approved endpoint and account.";final String safe=message;runOnUiThread(()->{if(isDestroyed())return;status.setText(safe);busy(false);});}
    private void startPlayback(String url,String name){if(player==null){player=new ExoPlayer.Builder(this).build();video.setPlayer(player);player.addListener(new Player.Listener(){@Override public void onPlayerError(PlaybackException e){status.setText("Playback failed: "+e.getErrorCodeName());}});} player.setMediaItem(MediaItem.fromUri(url));player.prepare();player.play();status.setText("Playing: "+name);video.requestFocus();}
    @Override protected void onStop(){if(player!=null){video.setPlayer(null);player.release();player=null;}super.onStop();}
    @Override protected void onDestroy(){worker.shutdownNow();super.onDestroy();}
}
