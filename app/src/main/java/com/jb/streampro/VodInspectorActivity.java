package com.jb.streampro;
import android.app.*;
import android.content.*;
import android.os.*;
import android.widget.*;
import android.view.*;
import java.io.File;

public final class VodInspectorActivity extends Activity {
    EditText url,mac;TextView status;Handler h=new Handler(Looper.getMainLooper());
    final Runnable refresh=new Runnable(){public void run(){status.setText(getSharedPreferences("scan_status",MODE_PRIVATE).getString("message","Ready. Enter your provider-approved portal and assigned MAC."));h.postDelayed(this,1000);}};
    public void onCreate(Bundle b){super.onCreate(b);ScrollView sv=new ScrollView(this);LinearLayout root=new LinearLayout(this);root.setOrientation(1);root.setPadding(32,32,32,32);sv.addView(root);setContentView(sv);
        TextView title=new TextView(this);title.setText("JB Sports VOD Inspector");title.setTextSize(24);root.addView(title);
        TextView note=new TextView(this);note.setText("Scans all returned VOD categories for sports, match replays and highlights. Tamil, English and uncertain-language candidates are retained. No video playback. Start the scan, then lock the phone; do not force-stop. Use the same authorized portal and assigned MAC to resume.");root.addView(note);
        url=new EditText(this);url.setHint("Provider API URL");url.setInputType(17);url.setText("http://new.gprod.co/stalker_portal/server/load.php");root.addView(url);
        mac=new EditText(this);mac.setHint("Provider-assigned MAC (XX:XX:XX:XX:XX:XX)");mac.setSingleLine(true);mac.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);root.addView(mac);
        button(root,"Start / Resume scan",()->start(false));button(root,"Start new scan",()->new AlertDialog.Builder(this).setMessage("Replace the saved scan?").setPositiveButton("Start",(d,w)->start(true)).setNegativeButton("Cancel",null).show());
        button(root,"Pause scan",()->{if(VodScanService.running)VodScanService.stop=true;});button(root,"Share sports VOD JSON",()->share(VodScanService.FILE));
        status=new TextView(this);status.setTextSize(18);root.addView(status);
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},11);
    }
    private void button(LinearLayout root,String name,Runnable r){Button b=new Button(this);b.setText(name);root.addView(b);b.setOnClickListener(v->r.run());}
    private void start(boolean fresh){if(VodScanService.running){toast("Scan already running");return;}String u=url.getText().toString().trim(),m=mac.getText().toString().trim().toUpperCase(java.util.Locale.ROOT);if(u.equalsIgnoreCase("http://new.gprod.co")||u.equalsIgnoreCase("http://new.gprod.co/"))u="http://new.gprod.co/stalker_portal/server/load.php";if(m.matches("[0-9A-F]{12}"))m=m.replaceAll("(.{2})(?!$)","$1:");else m=m.replace('-',':');url.setText(u);mac.setText(m);try{new PortalClient(u,m);}catch(Exception e){toast("Check the full provider API address and 12-digit assigned MAC");return;}
        Intent i=new Intent(this,VodScanService.class).putExtra("url",u).putExtra("mac",m).putExtra("fresh",fresh);if(Build.VERSION.SDK_INT>=26)startForegroundService(i);else startService(i);
    }
    private void share(String filename){File f=new File(new File(getCacheDir(),"catalogue_share"),filename);if(!f.exists()){toast("No export saved yet");return;}android.net.Uri u=androidx.core.content.FileProvider.getUriForFile(this,getPackageName()+".catalogue",f);Intent i=new Intent(Intent.ACTION_SEND).setType("application/json").putExtra(Intent.EXTRA_STREAM,u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(ClipData.newRawUri("VOD catalogue",u));startActivity(Intent.createChooser(i,"Share sports VOD JSON"));}
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    protected void onResume(){super.onResume();h.post(refresh);}protected void onPause(){h.removeCallbacks(refresh);super.onPause();}
}
