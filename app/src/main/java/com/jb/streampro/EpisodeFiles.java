package com.jb.streampro;

import com.jb.streampro.PortalClient.EpisodeLookupFailure;
import com.jb.streampro.PortalClient.ShowItem;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.*;

/** Match files from a scoped episode response. A file ID is not an episode reference. */
final class EpisodeFiles {
    static final class Choice {
        final String command,mode;
        Choice(String command,String mode){this.command=command;this.mode=mode;}
    }
    private static boolean present(String s){return !s.isEmpty()&&!"0".equals(s)&&!"null".equalsIgnoreCase(s);}
    static String episodeKey(ShowItem item){return present(item.episodeId)?item.episodeId:item.id;}
    private static String value(JSONObject row,String k){
        String s=row.optString(k,"").trim();
        return present(s)?s:"";
    }
    private static boolean yes(JSONObject row,String k){
        String s=row.optString(k,"").trim();
        return "1".equals(s)||"true".equalsIgnoreCase(s);
    }
    private static boolean no(JSONObject row,String k){
        String s=row.optString(k,"").trim();
        return "0".equals(s)||"false".equalsIgnoreCase(s);
    }
    private static boolean conflict(String expected,String actual){
        return present(actual)&&!actual.equals(expected);
    }
    private static void collect(Object obj,List<JSONObject> out,int depth){
        if(depth>5||out.size()>=500)return;
        if(obj instanceof JSONArray){
            JSONArray arr=(JSONArray)obj;
            for(int i=0;i<arr.length()&&out.size()<500;i++)collect(arr.opt(i),out,depth+1);
        }else if(obj instanceof JSONObject){
            JSONObject row=(JSONObject)obj;
            if(row.has("id")||row.has("episode_id")||row.has("series_id"))out.add(row);
            for(String key:new String[]{"data","items","episodes","episode","result","files"}){
                Object child=row.opt(key);
                if(child instanceof JSONObject||child instanceof JSONArray)collect(child,out,depth+1);
            }
        }
    }
    static Choice select(String show,String season,ShowItem wanted,Object response)throws EpisodeLookupFailure{
        String target=episodeKey(wanted);
        List<JSONObject> raw=new ArrayList<>();
        collect(response,raw,0);
        List<ShowItem> candidates=new ArrayList<>();
        int matches=0,files=0,seriesRefs=0,episodeRefs=0,conflicts=0,blocked=0,best=-1;
        Choice selected=null;
        for(JSONObject row:raw){
            ShowItem candidate=new ShowItem(row);
            candidates.add(candidate);
            String type=value(row,"file_type"),series=value(row,"series_id"),episode=value(row,"episode_id");
            boolean file=yes(row,"is_file")||present(type)||present(series)||present(value(row,"file_id"));
            if(file)files++;
            if(present(series))seriesRefs++;
            if(present(episode))episodeRefs++;
            // The portal's file list uses series_id for the parent episode and video_id for the show.
            // Never accept a colliding file ID, an unlinked file, a title or a single row as proof.
            if(!present(target)||conflict(show,value(row,"movie_id"))||conflict(show,value(row,"video_id"))
                    ||conflict(season,value(row,"season_id"))||conflict(target,episode)||conflict(target,series)){
                conflicts++;continue;
            }
            if(!type.isEmpty()&&!"video".equalsIgnoreCase(type))continue;
            if(yes(row,"is_season")||(!file&&candidate.series))continue;
            String mode;
            if(target.equals(series))mode="SERIES_ID";
            else if(target.equals(episode))mode="EPISODE_ID";
            else if(!file&&target.equals(value(row,"id")))mode="ROW_ID";
            else continue;
            matches++;
            if(no(row,"open")||no(row,"accessed")||yes(row,"locked")||yes(row,"blocked")){
                blocked++;continue;
            }
            if(candidate.command.isEmpty())continue;
            String language=candidate.metadata.language.toLowerCase(Locale.ROOT);
            boolean tamil=language.matches("(?s).*\\b(?:tamil|tam|ta|tamizh)\\b.*")||language.contains("தமிழ்");
            int rank=(tamil?4:0)+("ROW_ID".equals(mode)?0:1);
            if(rank>best){best=rank;selected=new Choice(candidate.command,mode);}
        }
        if(selected!=null)return selected;
        EpisodeLookupFailure e=new EpisodeLookupFailure(show,season,wanted,candidates,matches);
        e.fileRecords=files;e.seriesReferences=seriesRefs;e.episodeReferences=episodeRefs;e.conflicts=conflicts;e.blocked=blocked;
        if(matches>0&&blocked==matches)e.reason="FILE_RESTRICTED";
        else if(matches==0&&files>0&&seriesRefs==0&&episodeRefs==0)e.reason="FILE_WITHOUT_EPISODE_REFERENCE";
        else if(matches==0&&conflicts>0)e.reason="EPISODE_REFERENCE_CONFLICT";
        throw e;
    }
}
