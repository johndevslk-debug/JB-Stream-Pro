package com.jb.streampro;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.*;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.*;
import android.widget.*;

/** Silent, skippable branded opening screen, preserving the approved artwork's aspect ratio. */
final class WelcomeIntro extends Dialog {
    private final Activity owner;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable finish=()->dismiss();
    WelcomeIntro(Activity owner){
        super(owner,android.R.style.Theme_Material_NoActionBar_Fullscreen);
        this.owner=owner;
        setCancelable(true);
    }
    @Override protected void onCreate(Bundle saved){
        super.onCreate(saved);
        FrameLayout root=new FrameLayout(owner);
        root.setBackgroundColor(0xff08090e);
        int id=owner.getResources().getIdentifier("welcome_screen","drawable",owner.getPackageName());
        Bitmap bitmap=null;
        if(id!=0){
            try{
                BitmapFactory.Options options=new BitmapFactory.Options();options.inJustDecodeBounds=true;
                try(java.io.InputStream input=owner.getResources().openRawResource(id)){BitmapFactory.decodeStream(input,null,options);}
                int width=Math.max(1,owner.getResources().getDisplayMetrics().widthPixels),height=Math.max(1,owner.getResources().getDisplayMetrics().heightPixels);
                int max=Math.min(1920,Math.max(width,height));int sample=1;while(Math.max(options.outWidth,options.outHeight)/sample>max*2)sample*=2;
                options.inJustDecodeBounds=false;options.inSampleSize=sample;options.inPreferredConfig=Bitmap.Config.RGB_565;
                try(java.io.InputStream input=owner.getResources().openRawResource(id)){bitmap=BitmapFactory.decodeStream(input,null,options);}
            }catch(Exception|OutOfMemoryError ignored){}
        }
        if(bitmap!=null){
            ImageView image=new ImageView(owner);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setImageBitmap(bitmap);
            image.setContentDescription("JB Stream Pro. வாழ்க தமிழ். Loading.");
            root.addView(image,new FrameLayout.LayoutParams(-1,-1));
        }else{
            LinearLayout column=new LinearLayout(owner);
            column.setOrientation(LinearLayout.VERTICAL);
            column.setGravity(Gravity.CENTER);
            TextView brand=new TextView(owner);
            brand.setText("JB STREAM PRO");brand.setTextColor(0xffeeeeee);
            brand.setTextSize(32);brand.setTypeface(null,Typeface.BOLD);brand.setGravity(Gravity.CENTER);
            column.addView(brand,new LinearLayout.LayoutParams(-1,-2));
            TextView tamil=new TextView(owner);
            tamil.setText("வாழ்க தமிழ்");tamil.setTextColor(0xffffcf68);
            tamil.setTextSize(30);tamil.setGravity(Gravity.CENTER);tamil.setTypeface(null,Typeface.BOLD);
            column.addView(tamil,new LinearLayout.LayoutParams(-1,-2));
            ProgressBar loading=new ProgressBar(owner);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.topMargin=24;
            column.addView(loading,lp);
            root.addView(column,new FrameLayout.LayoutParams(-1,-1));
        }
        root.setOnClickListener(v->dismiss());root.setFocusable(true);
        root.setContentDescription("Opening screen. Press OK or Back to skip.");
        setContentView(root);root.requestFocus();
    }
    @Override protected void onStart(){
        super.onStart();
        if(getWindow()!=null){
            getWindow().setLayout(-1,-1);
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);
        }
        handler.postDelayed(finish,2600);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        int k=event.getKeyCode();
        if(k==KeyEvent.KEYCODE_BACK||k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER){
            if(event.getAction()==KeyEvent.ACTION_UP)dismiss();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }
    @Override protected void onStop(){handler.removeCallbacksAndMessages(null);super.onStop();}
}
