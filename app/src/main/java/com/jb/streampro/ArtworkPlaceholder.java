package com.jb.streampro;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Explicit placeholder, never presented as the show's official poster. */
final class ArtworkPlaceholder extends Drawable {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String message;
    ArtworkPlaceholder(String message){this.message=message;}
    @Override public void draw(Canvas c){
        Rect b=getBounds();float w=b.width(),h=b.height();
        if(w<=0||h<=0)return;
        p.setShader(new LinearGradient(b.left,b.top,b.right,b.bottom,new int[]{0xffe9f0fa,0xffcbd9eb},null,Shader.TileMode.CLAMP));
        p.setStyle(Paint.Style.FILL);c.drawRect(b,p);p.setShader(null);
        float cx=b.exactCenterX(),cy=b.exactCenterY(),sz=Math.min(w,h)*.22f;
        p.setColor(0xff6c86aa);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(Math.max(1f,sz*.05f));
        c.drawRoundRect(cx-sz*.65f,cy-sz*.78f,cx+sz*.65f,cy+sz*.32f,sz*.12f,sz*.12f,p);
        Path peak=new Path();peak.moveTo(cx-sz*.48f,cy+sz*.17f);peak.lineTo(cx-sz*.12f,cy-sz*.25f);peak.lineTo(cx+sz*.12f,cy);peak.lineTo(cx+sz*.42f,cy-sz*.42f);c.drawPath(peak,p);
        p.setStyle(Paint.Style.FILL);p.setTextAlign(Paint.Align.CENTER);p.setColor(0xff304e73);p.setTextSize(Math.max(8f,Math.min(w*.075f,h*.075f)));
        if(p.measureText(message)>w*.9f)p.setTextSize(p.getTextSize()*w*.9f/p.measureText(message));
        c.drawText(message,cx,cy+sz*.85f,p);
    }
    @Override public void setAlpha(int alpha){p.setAlpha(alpha);}
    @Override public void setColorFilter(ColorFilter f){p.setColorFilter(f);}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    @Override public int getIntrinsicWidth(){return 240;}
    @Override public int getIntrinsicHeight(){return 360;}
}
