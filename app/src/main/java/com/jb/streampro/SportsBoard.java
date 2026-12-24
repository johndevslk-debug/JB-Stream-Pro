package com.jb.streampro;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import java.util.function.Consumer;

/** Responsive native sports navigation with scalable marks and a visible remote focus ring. */
final class SportsBoard extends LinearLayout {
    static final int INK=0xff112943, SUB=0xff526980, PAPER=0xfff3f7fc;
    static final String[] KEYS={"cricket","football","tennis","motorsports","combat","basketball","other","sports_vods"};
    static final String[] EN={"Cricket","Football","Tennis","Motorsports","Combat Sports","Basketball","Other Sports","Sports VODs"};
    static final String[] TA={"கிரிக்கெட்","கால்பந்து","டென்னிஸ்","மோட்டார் விளையாட்டு","சண்டை விளையாட்டு","கூடைப்பந்து","மற்ற விளையாட்டுகள்","மறுஒளிபரப்பு"};
    private static final int[] hues={0xff007967,0xff2556c5,0xff6b8111,0xffbc4220,0xffb63762,0xffac5408,0xff6c48bc,0xff166083};
    final View hero;
    private int dp(int value){return Math.round(value*getResources().getDisplayMetrics().density);}
    private TextView label(String s,int size,int tint,boolean bold){
        TextView t=new TextView(getContext());t.setText(s);t.setTextColor(tint);t.setTextSize(size);
        t.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));
        return t;
    }
    private GradientDrawable paintCard(int a,int b,int line,int w,int radius){
        GradientDrawable g=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{a,b});
        g.setCornerRadius(dp(radius));g.setStroke(dp(w),line);return g;
    }
    private void touch(View v,boolean feature){
        int a=feature?0xff10223f:Color.WHITE,b=feature?0xff025e6d:0xfffbfdff;
        StateListDrawable states=new StateListDrawable();
        for(int state:new int[]{android.R.attr.state_pressed,android.R.attr.state_focused})
            states.addState(new int[]{state},paintCard(a,feature?0xff007c81:0xffd5efff,feature?0xff63f5ce:0xff0072d9,3,17));
        states.addState(new int[]{},paintCard(a,b,feature?0xff1e5264:0xffdbe5f0,1,17));
        v.setBackground(states);v.setClipToOutline(true);v.setFocusable(true);v.setClickable(true);
        v.setOnFocusChangeListener((item,on)->item.setElevation(dp(on?4:0)));
    }
    SportsBoard(Context context,boolean wide,int total,Consumer<String> open){
        super(context);setOrientation(VERTICAL);
        setPadding(0,dp(6),0,dp(8));
        FrameLayout feature=new FrameLayout(context);hero=feature;touch(feature,true);
        feature.addView(new Pitch(context),new FrameLayout.LayoutParams(-1,-1));
        LinearLayout intro=new LinearLayout(context);intro.setOrientation(VERTICAL);intro.setGravity(Gravity.CENTER_VERTICAL);
        intro.setPadding(dp(19),dp(14),dp(18),dp(14));
        TextView over=label("நேரலை விளையாட்டு",wide?14:12,0xff8aebdd,true);
        intro.addView(over);
        TextView title=label("Live Sports",wide?31:26,Color.WHITE,true);title.setLetterSpacing(-.03f);intro.addView(title);
        String count=total<0?"Connect to see channels":total+" "+(total==1?"channel":"channels")+"  ·  Tamil & English";
        intro.addView(label(count,wide?15:13,0xffd8f1ff,false));
        feature.addView(intro,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER_VERTICAL));
        feature.setContentDescription("Live Sports, "+count);feature.setOnClickListener(v->open.accept("live_sports"));
        LayoutParams hp=new LayoutParams(-1,Math.round(dp(wide?118:108)*Math.max(1f,getResources().getConfiguration().fontScale)));hp.setMargins(dp(4),dp(4),dp(4),dp(6));addView(feature,hp);
        LinearLayout line=null;int columns=wide&&getResources().getConfiguration().screenWidthDp>=680?4:2;
        for(int i=0;i<KEYS.length;i++){
            if(i%columns==0){line=new LinearLayout(context);line.setBaselineAligned(false);addView(line,new LayoutParams(-1,-2));}
            String key=KEYS[i];
            LinearLayout tile=new LinearLayout(context);tile.setOrientation(VERTICAL);tile.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
            tile.setPadding(dp(12),dp(9),dp(8),dp(9));touch(tile,false);
            LinearLayout top=new LinearLayout(context);top.setGravity(Gravity.CENTER_VERTICAL);
            top.addView(new Mark(context,i),new LayoutParams(dp(32),dp(32)));
            TextView arrow=label("›",22,0xff718499,false);arrow.setGravity(Gravity.END);top.addView(arrow,new LayoutParams(0,-2,1));
            tile.addView(top,new LayoutParams(-1,-2));
            TextView en=label(EN[i],wide?18:16,INK,true);en.setPadding(0,dp(4),0,0);tile.addView(en);
            TextView ta=label(TA[i],wide?13:11,SUB,false);tile.addView(ta);
            if(android.os.Build.VERSION.SDK_INT>=26&&getResources().getConfiguration().fontScale<=1.05f){
                en.setMaxLines(1);ta.setMaxLines(1);
                en.setAutoSizeTextTypeUniformWithConfiguration(12,wide?18:16,1,android.util.TypedValue.COMPLEX_UNIT_SP);
                ta.setAutoSizeTextTypeUniformWithConfiguration(9,wide?13:11,1,android.util.TypedValue.COMPLEX_UNIT_SP);
            }
            tile.setContentDescription(EN[i]+", "+TA[i]);tile.setOnClickListener(v->open.accept(key));
            LayoutParams lp=new LayoutParams(0,-2,1);lp.setMargins(dp(4),dp(4),dp(4),dp(4));line.addView(tile,lp);
        }
    }
    // A stylized pitch built from geometric markings. No external imagery or fonts required.
    private static final class Pitch extends View {
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Pitch(Context c){super(c);}
        protected void onDraw(Canvas c){
            float h=getHeight(),w=getWidth(),x=w*.81f;
            int save=c.save();c.translate(x,h*.5f);c.rotate(-25);c.scale(h/100f,h/100f);
            p.setColor(0x1254ffff);p.setStyle(Paint.Style.FILL);
            for(int i=-2;i<=3;i++)c.drawRect(i*36,-200,i*36+18,200,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.25f);p.setColor(0x726effd4);
            c.drawRect(-55,-85,55,85,p);c.drawLine(-55,0,55,0,p);c.drawCircle(0,0,19,p);
            c.drawRect(-29,-85,29,-55,p);c.drawRect(-29,55,29,85,p);
            c.restoreToCount(save);
            float r=Math.min(h*.21f,w*.068f);
            p.setStyle(Paint.Style.FILL);p.setColor(0xff87f6d0);c.drawCircle(x,h/2,r,p);
            p.setColor(0xff073846);Path tri=new Path();tri.moveTo(x-r*.25f,h/2-r*.42f);tri.lineTo(x+r*.47f,h/2);tri.lineTo(x-r*.25f,h/2+r*.42f);tri.close();c.drawPath(tri,p);
        }
    }
    private static final class Mark extends View {
        final int idx;
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        static final String[] GLYPHS={
            "M6 21L16 11L21 16L11 26L6 21ZM19 13L26 6 M19 23A3 3 0 1 0 25 23A3 3 0 1 0 19 23",
            "M16 5A11 11 0 1 1 15.99 5 M16 11L21 15L19 20H13L11 15Z M16 11V5M21 15L26 13M11 15L6 13M13 20L10 25M19 20L22 25",
            "M16 5A11 11 0 1 1 15.99 5M6 13Q19 14 19 26M13 6Q13 18 26 19",
            "M7 27L10 6Q14 4 18 7T27 7L25 19Q20 21 16 18T8 18 M10 11Q14 10 17 13T26 13M15 6L13 17M21 8L19 19",
            "M10 20L7 14Q5 9 10 7L17 5Q23 4 24 9L25 13Q26 17 21 21L10 20ZM10 20V26H21V21M7 13Q12 10 14 15L15 17",
            "M16 5A11 11 0 1 1 15.99 5M8 8L24 24M8 24L24 8M5 16Q15 17 16 27M16 5Q17 15 27 16",
            "M11 6H21V12Q21 19 16 20Q11 19 11 12ZM11 8H6Q6 16 12 16M21 8H26Q26 16 20 16M16 20V25M11 26H21",
            "M6 15A10 10 0 1 1 8 22M5 9V15H11M14 12L21 16L14 20Z"
        };
        final Path glyph;
        Mark(Context c,int i){super(c);idx=i;glyph=androidx.core.graphics.PathParser.createPathFromPathData(GLYPHS[i]);}
        protected void onDraw(Canvas c){
            c.scale(getWidth()/32f,getHeight()/32f);p.setStyle(Paint.Style.FILL);p.setColor((hues[idx]&0xffffff)|0x19000000);
            c.drawRoundRect(0,0,32,32,10,10,p);p.setColor(hues[idx]);p.setStrokeWidth(1.65f);p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);p.setStyle(Paint.Style.STROKE);c.drawPath(glyph,p);
        }
    }
}
