package com.jb.streampro;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.*;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.content.res.ColorStateList;
import android.view.*;
import android.widget.*;

/** Approved static artwork plus real, native loading controls. No GIF or video. */
final class WelcomeIntro extends Dialog {
    private static final int PEARL=0xfff4f7ff,NAVY=0xff10234c,BLUE=0xff008cf1,GREEN=0xff159b49;
    private final Activity owner;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private TextView message,tamil,steps,count;
    private ProgressBar bar,spinner;
    private int stage=0;
    private long openedAt;
    private boolean ended=false;
    private String current="Preparing your entertainment";
    private String currentTamil="உங்கள் பொழுதுபோக்கு தயாராகிறது";
    private final String[] labels={"Portal","Profile","Categories","Channels","Organizing"};

    WelcomeIntro(Activity owner){super(owner,android.R.style.Theme_Material_NoActionBar_Fullscreen);this.owner=owner;setCancelable(true);}
    private int dp(float v){return Math.round(v*owner.getResources().getDisplayMetrics().density);}
    private TextView label(int color,boolean bold){TextView t=new TextView(owner);t.setTextColor(color);t.setGravity(Gravity.CENTER);t.setMaxLines(2);t.setIncludeFontPadding(true);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
    private void size(TextView t,int px){t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,Math.max(10,px));}
    private Bitmap artwork(){
        try{BitmapFactory.Options o=new BitmapFactory.Options();o.inPreferredConfig=Bitmap.Config.RGB_565;o.inJustDecodeBounds=true;
            try(java.io.InputStream in=owner.getAssets().open("JB_Stream_Pro_Loading.webp")){BitmapFactory.decodeStream(in,null,o);}
            int target=Math.min(1920,Math.max(owner.getResources().getDisplayMetrics().widthPixels,owner.getResources().getDisplayMetrics().heightPixels));
            o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>target*2)o.inSampleSize*=2;o.inJustDecodeBounds=false;
            try(java.io.InputStream in=owner.getAssets().open("JB_Stream_Pro_Loading.webp")){return BitmapFactory.decodeStream(in,null,o);}
        }catch(Exception|OutOfMemoryError e){return null;}
    }
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        Bitmap image=artwork();
        FrameLayout root=new FrameLayout(owner){
            @Override protected void onMeasure(int ws,int hs){
                int w=View.MeasureSpec.getSize(ws),h=View.MeasureSpec.getSize(hs);
                if(getChildCount()==2&&w>0&&h>0)arrange(this,w,h,image!=null);
                super.onMeasure(ws,hs);
            }
        };
        root.setBackgroundColor(PEARL);
        View backdrop=new View(owner){
            final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
            @Override protected void onDraw(Canvas c){
                int w=getWidth(),h=getHeight();boolean portrait=h>w;
                if(image!=null){
                    if(portrait){
                        int crop=Math.round(image.getHeight()*.55f);float bh=w*crop/(float)image.getWidth();
                        c.drawBitmap(image,new Rect(0,0,image.getWidth(),crop),new RectF(0,dp(24),w,dp(24)+bh),paint);
                    }else{
                        float scale=Math.min(w/(float)image.getWidth(),h/(float)image.getHeight());float aw=image.getWidth()*scale,ah=image.getHeight()*scale;
                        c.drawBitmap(image,null,new RectF((w-aw)/2,(h-ah)/2,(w+aw)/2,(h+ah)/2),paint);
                        // Hide the baked-in 72% and stage labels, retaining the decorative edges.
                        float left=(w-aw)/2+aw*.226f, top=(h-ah)/2+ah*.548f;
                        float right=(w-aw)/2+aw*.774f,bottom=(h-ah)/2+ah*.858f;
                        paint.setColor(PEARL);c.drawRoundRect(left,top,right,bottom,aw*.012f,aw*.012f,paint);
                    }
                }else{
                    paint.setColor(NAVY);paint.setTypeface(Typeface.create(Typeface.DEFAULT,Typeface.BOLD));paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(Math.min(w*.075f,dp(42)));c.drawText("JB STREAM PRO",w/2f,h*.20f,paint);
                }
                if(portrait||image==null){paint.setColor(NAVY);paint.setTypeface(Typeface.create(Typeface.DEFAULT,Typeface.BOLD));paint.setTextSize(Math.min(w*.065f,dp(32)));paint.setTextAlign(Paint.Align.CENTER);c.drawText("❖  வாழ்க தமிழ்  ❖",w/2f,h*.90f,paint);}
            }
        };
        root.addView(backdrop,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout panel=new LinearLayout(owner);panel.setOrientation(LinearLayout.VERTICAL);panel.setGravity(Gravity.CENTER);
        android.graphics.drawable.GradientDrawable surface=new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xfff8faff,0xffeaf1fc,0xfff8faff});surface.setCornerRadius(dp(12));panel.setBackground(surface);
        root.addView(panel,new FrameLayout.LayoutParams(-1,-2));
        LinearLayout line=new LinearLayout(owner);line.setGravity(Gravity.CENTER_VERTICAL);panel.addView(line,new LinearLayout.LayoutParams(-1,0,3));
        spinner=new ProgressBar(owner);spinner.setIndeterminateTintList(ColorStateList.valueOf(BLUE));line.addView(spinner,new LinearLayout.LayoutParams(dp(28),dp(28)));
        message=label(NAVY,true);line.addView(message,new LinearLayout.LayoutParams(0,-1,1));
        tamil=label(NAVY,false);panel.addView(tamil,new LinearLayout.LayoutParams(-1,0,2));
        LinearLayout progress=new LinearLayout(owner);progress.setGravity(Gravity.CENTER_VERTICAL);panel.addView(progress,new LinearLayout.LayoutParams(-1,0,2));
        bar=new ProgressBar(owner,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(labels.length);bar.setProgressTintList(ColorStateList.valueOf(BLUE));bar.setProgressBackgroundTintList(ColorStateList.valueOf(0xffc5d4e7));progress.addView(bar,new LinearLayout.LayoutParams(0,-1,1));
        count=label(NAVY,true);progress.addView(count,new LinearLayout.LayoutParams(0,-1,.22f));
        steps=label(NAVY,true);panel.addView(steps,new LinearLayout.LayoutParams(-1,0,3));
        setContentView(root);render();
    }
    private void arrange(FrameLayout root,int w,int h,boolean hasArt){
        View panel=root.getChildAt(1);boolean portrait=h>w;int x,y,pw,ph;
        if(portrait){x=Math.round(w*.05f);pw=w-2*x;y=Math.max(dp(100),Math.round(h*.43f));ph=Math.max(dp(110),Math.round(h*.31f));}
        else if(hasArt){int aw=Math.min(w,Math.round(h*16f/9f)),ah=Math.round(aw*9f/16f);x=(w-aw)/2+Math.round(aw*.226f);y=(h-ah)/2+Math.round(ah*.548f);pw=Math.round(aw*.548f);ph=Math.round(ah*.310f);}
        else{x=Math.round(w*.16f);pw=Math.round(w*.68f);y=Math.round(h*.35f);ph=Math.round(h*.40f);}
        FrameLayout.LayoutParams p=new FrameLayout.LayoutParams(pw,ph);p.leftMargin=x;p.topMargin=y;FrameLayout.LayoutParams old=(FrameLayout.LayoutParams)panel.getLayoutParams();old.width=p.width;old.height=p.height;old.leftMargin=p.leftMargin;old.topMargin=p.topMargin;panel.setPadding(Math.max(4,pw/45),Math.max(2,ph/35),Math.max(4,pw/45),Math.max(2,ph/35));
        if(message!=null){size(message,Math.min(pw/24,ph/9));size(tamil,Math.min(pw/29,ph/11));size(count,Math.min(pw/25,ph/10));size(steps,Math.min(pw/(portrait?36:45),ph/12));}
    }
    void stage(String text){
        if(ended)return;
        if(text.contains("requesting session")){stage=0;current="Connecting to portal…";currentTamil="இணைக்கப்படுகிறது…";}
        else if(text.contains("provider profile")){stage=1;current="Checking provider profile…";currentTamil="கணக்கு சரிபார்க்கப்படுகிறது…";}
        else if(text.contains("TV categories")){stage=2;current="Loading saved TV categories…";currentTamil="பிரிவுகள் ஏற்றப்படுகின்றன…";}
        else if(text.contains("live channels")){stage=3;current="Loading channels…";currentTamil="சேனல்கள் ஏற்றப்படுகின்றன…";}
        else if(text.contains("Organizing")){stage=4;current="Organizing content…";currentTamil="உள்ளடக்கம் ஒழுங்குபடுத்தப்படுகிறது…";}
        render();
    }
    private void render(){
        if(message==null)return;message.setText(current);tamil.setText(currentTamil);bar.setProgress(stage);count.setText(stage+"/"+labels.length);
        android.text.SpannableStringBuilder line=new android.text.SpannableStringBuilder();
        for(int i=0;i<labels.length;i++){if(i>0)line.append("   ");int start=line.length();line.append(i<stage?"✓ ":i==stage&&!ended?"● ":"○ ").append(labels[i]);line.setSpan(new android.text.style.ForegroundColorSpan(i<stage?GREEN:i==stage&&!ended?BLUE:NAVY),start,line.length(),0);}
        steps.setText(line);spinner.setVisibility(ended?View.INVISIBLE:View.VISIBLE);
    }
    void complete(){if(ended)return;ended=true;stage=labels.length;current="Ready to watch";currentTamil="பார்க்கத் தயார்";render();finishAfterMinimum(450);}
    void failed(){if(ended)return;ended=true;current="Connection could not be completed";currentTamil="இணைப்பைச் சரிபார்க்கவும்";render();finishAfterMinimum(900);}
    void welcomeOnly(){if(ended)return;ended=true;current="Welcome";currentTamil="வணக்கம்";render();finishAfterMinimum(1500);}
    private void finishAfterMinimum(long delay){handler.removeCallbacksAndMessages(null);handler.postDelayed(()->{if(isShowing())dismiss();},Math.max(delay,1500-(android.os.SystemClock.elapsedRealtime()-openedAt)));}
    @Override protected void onStart(){super.onStart();openedAt=android.os.SystemClock.elapsedRealtime();if(getWindow()!=null){getWindow().setLayout(-1,-1);getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY|View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION);}}
    @Override protected void onStop(){handler.removeCallbacksAndMessages(null);super.onStop();}
}
