package com.jb.streampro;

import java.util.*;

enum SyncMode {
    QUICK("Quick sync",true,true,false),
    LIVE("Live TV",true,false,false),
    MOVIES("Movies",false,false,true),
    SHOWS("Shows & Serials",false,true,true),
    FULL("Full scan",true,true,true);
    final String title;
    final boolean live,index,deep;
    SyncMode(String title,boolean live,boolean index,boolean deep){
        this.title=title;this.live=live;this.index=index;this.deep=deep;
    }
    Map<String,String> selected(Map<String,String> labels){
        Map<String,String> out=new LinkedHashMap<>();
        if(deep)for(Map.Entry<String,String> e:labels.entrySet()){
            String label=e.getValue();
            if(!DeepCatalogue.valid(e.getKey())||"*".equals(e.getKey())||!TamilPackages.permittedVodCategory(label))continue;
            if(this==FULL||(this==MOVIES&&AuditRouting.movieGroupMatches(label,"tamil"))||
                (this==SHOWS&&AuditRouting.showCategory(label)))out.put(e.getKey(),label);
        }
        return out;
    }
}
