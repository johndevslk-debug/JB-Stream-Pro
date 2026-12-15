package com.jb.streampro;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;

/** Bundled, original stylized tiger animation and synthetic cinematic growl. */
final class TigerIntro extends Dialog {
    private final Activity owner;
    private final boolean sound;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private MediaPlayer audio;
    private AudioManager audioManager;
    private boolean hasFocus;
    private final AudioManager.OnAudioFocusChangeListener focus=change->{if(change<0)stopAudio();};
    private final Runnable finish=()->dismiss();
    TigerIntro(Activity owner,boolean sound){
        super(owner,android.R.style.Theme_Material_NoActionBar_Fullscreen);
        this.owner=owner;this.sound=sound;setCancelable(true);
    }
    private int dp(int value){return Math.round(value*owner.getResources().getDisplayMetrics().density);}
    @Override protected void onCreate(Bundle saved){
        super.onCreate(saved);
        LinearLayout root=new LinearLayout(owner);root.setOrientation(LinearLayout.VERTICAL);root.setGravity(Gravity.CENTER);
        root.setPadding(dp(24),dp(12),dp(24),dp(12));
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xff070b13,0xff15141b,0xff070b13}));
        TigerView art=new TigerView(owner);root.addView(art,new LinearLayout.LayoutParams(-1,0,1));
        TextView phrase=new TextView(owner);phrase.setText("வாழ்க தமிழ்");phrase.setGravity(Gravity.CENTER);phrase.setTextColor(0xffffd28c);phrase.setTextSize(36);phrase.setTypeface(null,Typeface.BOLD);root.addView(phrase,new LinearLayout.LayoutParams(-1,-2));
        TextView brand=new TextView(owner);brand.setText("JB STREAM PRO");brand.setTextColor(0xffd2dae7);brand.setGravity(Gravity.CENTER);brand.setLetterSpacing(.18f);brand.setTextSize(13);root.addView(brand,new LinearLayout.LayoutParams(-1,-2));
        TextView skip=new TextView(owner);skip.setText("Skip  ›");skip.setTextColor(0xffaeb9cc);skip.setTextSize(12);skip.setGravity(Gravity.CENTER);skip.setPadding(dp(8),dp(10),dp(8),dp(6));root.addView(skip,new LinearLayout.LayoutParams(-1,-2));
        root.setOnClickListener(v->dismiss());skip.setOnClickListener(v->dismiss());skip.setFocusable(true);setContentView(root);
    }
    @Override protected void onStart(){
        super.onStart();
        if(getWindow()!=null){getWindow().setLayout(-1,-1);getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);}
        handler.postDelayed(finish,2600);
        if(sound)handler.postDelayed(()->{if(isShowing())startAudio();},180);
    }
    private void startAudio(){
        try{
            audioManager=(AudioManager)owner.getSystemService(Activity.AUDIO_SERVICE);
            if(audioManager==null)return;
            hasFocus=audioManager.requestAudioFocus(focus,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
            if(!hasFocus)return;
            audio=MediaPlayer.create(owner,R.raw.tiger_roar);
            if(audio!=null){audio.setVolume(.45f,.45f);audio.setOnCompletionListener(p->stopAudio());audio.start();}
            else stopAudio();
        }catch(RuntimeException ignored){stopAudio();}
    }
    private void stopAudio(){
        if(audio!=null){try{audio.release();}catch(RuntimeException ignored){}audio=null;}
        if(hasFocus&&audioManager!=null){hasFocus=false;audioManager.abandonAudioFocus(focus);}
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        int k=event.getKeyCode();
        if(k==KeyEvent.KEYCODE_BACK||k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER){
            if(event.getAction()==KeyEvent.ACTION_UP)dismiss();return true;
        }
        return super.dispatchKeyEvent(event);
    }
    @Override protected void onStop(){handler.removeCallbacksAndMessages(null);stopAudio();super.onStop();}
    private static final class TigerView extends View {
        private Movie gif;
        private final long start=SystemClock.uptimeMillis();
        TigerView(Activity a){
            super(a);setLayerType(View.LAYER_TYPE_SOFTWARE,null);
            try(java.io.InputStream input=a.getResources().openRawResource(R.raw.tiger_intro)){gif=Movie.decodeStream(input);}catch(Exception ignored){}
        }
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);
            if(gif==null||gif.width()<=0||gif.height()<=0)return;
            int duration=gif.duration()>0?gif.duration():2080;
            long elapsed=SystemClock.uptimeMillis()-start;
            gif.setTime((int)Math.min(elapsed,Math.max(0,duration-1)));
            float scale=Math.min((float)getWidth()/gif.width(),(float)getHeight()/gif.height());
            canvas.save();canvas.translate((getWidth()-gif.width()*scale)/2f,(getHeight()-gif.height()*scale)/2f);canvas.scale(scale,scale);gif.draw(canvas,0,0);canvas.restore();
            if(elapsed<duration)postInvalidateOnAnimation();
        }
    }
}
