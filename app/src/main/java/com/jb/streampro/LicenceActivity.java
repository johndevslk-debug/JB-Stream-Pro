package com.jb.streampro;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.widget.*;
import java.text.DateFormat;
import java.util.Date;

/** Launcher. Shows the Device ID until a valid licence exists, then opens the player. */
public class LicenceActivity extends Activity {
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable retry=this::check;
    private TextView status;
    private boolean busy,opened,visible;

    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        if(!Activation.configured(this)){open();return;}
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setGravity(Gravity.CENTER);
        box.setPadding(48,48,48,48);box.setBackgroundColor(0xfff7f4ee);
        add(box,"JB Stream Pro",30);add(box,"Device ID",16);
        TextView id=add(box,Activation.deviceId(this),32);id.setTypeface(Typeface.MONOSPACE,Typeface.BOLD);id.setTextIsSelectable(true);
        status=add(box,"",16);
        Button check=new Button(this);check.setText("Check activation");check.setOnClickListener(v->check());
        box.addView(check,new LinearLayout.LayoutParams(-2,-2));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.addView(box);setContentView(scroll);
        check.requestFocus();
    }
    private TextView add(LinearLayout box,String value,int size){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(0xff202a33);t.setGravity(Gravity.CENTER);t.setPadding(0,12,0,12);
        box.addView(t,new LinearLayout.LayoutParams(-1,-2));return t;
    }
    @Override protected void onResume(){
        super.onResume();visible=true;
        if(status==null)return;
        if(Activation.allowed(this)){open();return;}
        check();
    }
    @Override protected void onPause(){visible=false;handler.removeCallbacks(retry);super.onPause();}
    private void check(){
        handler.removeCallbacks(retry);
        if(busy||opened)return;
        busy=true;status.setText("Checking activation…");
        new Thread(()->{
            String error=null;
            try{Activation.sync(getApplicationContext());}catch(Exception e){error=e.getMessage();}
            final String failed=error;
            handler.post(()->{
                busy=false;
                if(isDestroyed()||!visible)return;
                if(Activation.allowed(this)){open();return;}
                Protocol.Licence l=Activation.licence(this);
                status.setText(failed!=null?"Could not reach the activation server. Retrying…\n"+failed:
                    l!=null&&l.expiry>0?"Subscription expired on "+DateFormat.getDateInstance().format(new Date(l.expiry*1000))+". Send this Device ID to renew.":
                    "Not active. Send this Device ID to your provider.");
                handler.postDelayed(retry,15000);
            });
        }).start();
    }
    private void open(){
        if(opened)return;opened=true;handler.removeCallbacks(retry);
        startActivity(new Intent(this,MainActivity.class));finish();
    }
}
