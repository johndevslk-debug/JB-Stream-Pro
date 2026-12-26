package com.jb.streampro;

import android.content.Context;
import android.content.res.Configuration;
import android.hardware.display.DisplayManager;
import android.util.DisplayMetrics;
import android.view.Display;

/** Shows the Google TV interface on a phone by giving it a television sized canvas. */
final class TvDemo {
    static final String PREFS="tv_demo", ENABLED="enabled", FULL="full_screen";
    /** A 1080p Google TV is 960 x 540 dp. */
    static final int TV_WIDTH_DP=960, TV_HEIGHT_DP=540;

    static boolean enabled(Context c){return c.getSharedPreferences(PREFS,0).getBoolean(ENABLED,false);}
    static boolean fullScreen(Context c){return c.getSharedPreferences(PREFS,0).getBoolean(FULL,false);}
    static boolean television(Context c){
        return (c.getResources().getConfiguration().uiMode&Configuration.UI_MODE_TYPE_MASK)==Configuration.UI_MODE_TYPE_TELEVISION
            ||c.getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK);
    }
    /** Canvas in pixels as {width,height}: the largest 16:9 box, or the whole landscape display. */
    static int[] box(int width,int height,boolean full){
        if(full)return new int[]{width,height};
        int w=Math.min(width,Math.round(height*16f/9f));
        return new int[]{w,Math.min(height,Math.round(w*9f/16f))};
    }
    /** One density for both axes, so nothing is stretched and at least 960 x 540 dp fits. */
    static int density(int width,int height){
        return Math.max(1,(int)Math.floor(Math.min(height*160f/TV_HEIGHT_DP,width*160f/TV_WIDTH_DP)));
    }
    /** Physical display size, long side first. */
    static int[] display(Context c){
        DisplayMetrics m=new DisplayMetrics();
        // An activity's base context cannot look up displays while it is still being attached.
        Context app=c.getApplicationContext()!=null?c.getApplicationContext():c;
        ((DisplayManager)app.getSystemService(Context.DISPLAY_SERVICE)).getDisplay(Display.DEFAULT_DISPLAY).getRealMetrics(m);
        return new int[]{Math.max(m.widthPixels,m.heightPixels),Math.min(m.widthPixels,m.heightPixels)};
    }
    static Context wrap(Context base){
        if(!enabled(base)||television(base))return base;
        int[] screen=display(base),box=box(screen[0],screen[1],fullScreen(base));
        Configuration c=new Configuration(base.getResources().getConfiguration());
        c.densityDpi=density(box[0],box[1]);
        c.screenWidthDp=box[0]*160/c.densityDpi;
        c.screenHeightDp=box[1]*160/c.densityDpi;
        c.smallestScreenWidthDp=c.screenHeightDp;
        c.fontScale=1f;
        return base.createConfigurationContext(c);
    }
}
