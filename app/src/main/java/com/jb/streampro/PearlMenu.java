package com.jb.streampro;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import org.json.*;

/** Real native focusable menu tiles laid out against the approved normalized design canvas. */
final class PearlMenu extends ViewGroup {
    interface Action { void select(String key); }
    private final Action action;
    private final String page;
    private final ArrayList<float[]> bounds=new ArrayList<>();
    private final ArrayList<TextView> labels=new ArrayList<>();
    private final ArrayList<Float> fontSizes=new ArrayList<>();
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private float scale=1,offsetX,offsetY;
    private View first;
    private static final float W=1648,H=928;
    PearlMenu(Context c,String page,Action action) {
        super(c);this.page=page;this.action=action;setFocusable(false);
        setClipChildren(false);setClipToPadding(false);setWillNotDraw(false);
        setDescendantFocusability(FOCUS_AFTER_DESCENDANTS);
        String title="";
        switch(page){
            case "02_Live_TV":title="Live TV / நேரலை";break;
            case "03_Entertainment":title="Entertainment / பொழுதுபோக்கு பிரிவுகள்";break;
            case "04_Movies":title="Movies / திரைப்படங்கள்";break;
            case "05_Shows":title="Shows / நிகழ்ச்சிகள்";break;
            case "06_Serials":title="Serials / நாடகம்";break;
            case "07_Sports":title="Sports VODs / விளையாட்டு வீடியோக்கள்";break;
            case "Networks":title="Popular TV Networks / தொலைக்காட்சிகள்";break;
        }
        if("01_Home".equals(page)){
            label("JB STREAM PRO",.23f,.018f,.77f,.15f,76,0xff091a40);
            control("⌕","search",.85f,.035f,.91f,.125f,42);
            control("⚙","settings",.92f,.035f,.98f,.125f,42);
            label("❖   வாழ்க தமிழ்   ❖",.18f,.85f,.82f,.98f,66,0xff091a40);
        }else{
            control("⌂ Home","home",.025f,.025f,.145f,.10f,31);
            label("JB STREAM PRO",.26f,.01f,.74f,.105f,57,0xff091a40);
            control("⌕","search",.82f,.025f,.87f,.10f,37);
            control("♥","favourites",.875f,.025f,.925f,.10f,35);
            control("⚙","settings",.93f,.025f,.98f,.10f,35);
            label(title,.09f,.115f,.91f,.245f,page.equals("03_Entertainment")?45:60,0xff091a40);
            if(page.equals("02_Live_TV"))control("♡  Favourites / பிடித்த சேனல்கள்","favourites",.28f,.86f,.72f,.96f,32);
            if(page.equals("05_Shows")||page.equals("06_Serials")){
                control("▶  Continue Watching","continue",.24f,.245f,.49f,.30f,26);
                control("♡  Favourites","favourites",.51f,.245f,.76f,.30f,26);
                if(page.equals("06_Serials"))label("TV Network / தொலைக்காட்சி வாரியாக",.025f,.34f,.97f,.435f,38,0xff091a40);
            }
            if(page.equals("07_Sports")){
                label("Browse Sports by Category / விளையாட்டு பிரிவுகள்",.03f,.49f,.97f,.55f,29,0xff091a40);
                control("Recently Added / சமீபத்தில் சேர்க்கப்பட்டது   ›","sports_vods",.03f,.77f,.97f,.90f,36);
            }
        }
        if(page.equals("Networks")){
            String[] ids={"sun","vijay","zee","colors","jaya","raj","kalaignar","ibc"};
            for(int i=0;i<ids.length;i++){
                float x=.035f+(i%4)*.235f,y=.31f+(i/4)*.28f;
                View v=control(TamilPackages.title(ids[i]),ids[i],x,y,x+.22f,y+.23f,32);
                if(first==null)first=v;
            }
        }else{
            try(InputStream in=c.getAssets().open("pearl/layout_manifest.json")){
                ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] buffer=new byte[4096];int n;while((n=in.read(buffer))!=-1)bytes.write(buffer,0,n);
                JSONArray tiles=new JSONObject(bytes.toString("UTF-8")).getJSONObject("screens").getJSONObject(page).getJSONArray("tiles");
                for(int i=0;i<tiles.length();i++){
                    JSONObject tile=tiles.getJSONObject(i);JSONArray r=tile.getJSONArray("bounds_normalized");
                    String key=tile.getString("name");float[] b=new float[4];for(int j=0;j<4;j++)b[j]=(float)r.getDouble(j);
                    ImageView image=new ImageView(c);image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    try(InputStream art=c.getAssets().open("pearl/"+tile.getString("asset"))){
                        BitmapFactory.Options opts=new BitmapFactory.Options();opts.inPreferredConfig=Bitmap.Config.RGB_565;
                        image.setImageBitmap(BitmapFactory.decodeStream(art,null,opts));
                    }
                    image.setContentDescription(key.replace('_',' '));image.setFocusable(true);image.setClickable(true);
                    image.setForeground(focusBorder());image.setOnClickListener(v->action.select(key));
                    place(image,b);if(first==null)first=image;
                }
            }catch(Exception e){
                if(first==null)first=control("Artwork unavailable · Home","home",.15f,.35f,.85f,.65f,38);
            }
        }
        if(first!=null)post(()->first.requestFocus());
    }
    private GradientDrawable rounded(int fill,int stroke,int px){
        GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(12*getResources().getDisplayMetrics().density);if(stroke!=0)g.setStroke(px,stroke);return g;
    }
    private StateListDrawable focusBorder(){
        int px=Math.max(3,Math.round(3*getResources().getDisplayMetrics().density));
        StateListDrawable d=new StateListDrawable();
        d.addState(new int[]{android.R.attr.state_focused},rounded(0x1100a8ff,0xff009fff,px));
        d.addState(new int[]{android.R.attr.state_pressed},rounded(0x2200a8ff,0xff00b8ff,px));
        d.addState(new int[]{},rounded(Color.TRANSPARENT,0,px));return d;
    }
    private void place(View v,float[] b){v.setId(View.generateViewId());bounds.add(b);addView(v);}
    private TextView label(String text,float x,float y,float r,float b,float size,int color){
        TextView v=new TextView(getContext());v.setText(text);v.setGravity(Gravity.CENTER);v.setTextColor(color);v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);v.setIncludeFontPadding(false);v.setMaxLines(2);
        labels.add(v);fontSizes.add(size);place(v,new float[]{x,y,r,b});return v;
    }
    private View control(String text,String key,float x,float y,float r,float b,float size){
        TextView v=label(text,x,y,r,b,size,0xff0a1e43);
        v.setBackground(rounded(0xfff9fbff,0xffcbd9ec,1));v.setForeground(focusBorder());v.setClickable(true);v.setFocusable(true);v.setContentDescription(text);v.setOnClickListener(w->action.select(key));return v;
    }
    @Override protected void onMeasure(int ws,int hs){
        int w=MeasureSpec.getSize(ws),h=MeasureSpec.getSize(hs);setMeasuredDimension(w,h);
        scale=Math.min(w/W,h/H);offsetX=(w-W*scale)/2;offsetY=(h-H*scale)/2;
        for(int i=0;i<labels.size();i++)labels.get(i).setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,Math.max(12,fontSizes.get(i)*scale));
        for(int i=0;i<getChildCount();i++){float[] b=bounds.get(i);getChildAt(i).measure(MeasureSpec.makeMeasureSpec(Math.round((b[2]-b[0])*W*scale),MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(Math.round((b[3]-b[1])*H*scale),MeasureSpec.EXACTLY));}
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        for(int i=0;i<getChildCount();i++){float[] q=bounds.get(i);int x=Math.round(offsetX+q[0]*W*scale),y=Math.round(offsetY+q[1]*H*scale);View v=getChildAt(i);v.layout(x,y,x+v.getMeasuredWidth(),y+v.getMeasuredHeight());}
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);float w=getWidth(),h=getHeight();
        paint.setShader(new LinearGradient(0,0,w,h,new int[]{0xfff9fcff,0xffe5eefb,0xfffcfdff},null,Shader.TileMode.CLAMP));c.drawRect(0,0,w,h,paint);paint.setShader(null);
        paint.setColor(0xffd5e6fa);Path p=new Path();p.moveTo(0,0);p.cubicTo(w*.22f,h*.17f,w*.43f,0,w*.65f,0);p.close();c.drawPath(p,paint);
        paint.setColor(0xffc5def8);p.reset();p.moveTo(0,h);p.cubicTo(w*.23f,h*.83f,w*.52f,h*1.04f,w,h*.88f);p.lineTo(w,h);p.close();c.drawPath(p,paint);
    }
}
