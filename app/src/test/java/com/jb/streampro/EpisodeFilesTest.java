package com.jb.streampro;

import com.jb.streampro.PortalClient.ShowItem;
import com.jb.streampro.PortalClient.EpisodeLookupFailure;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import static org.junit.Assert.*;

public class EpisodeFilesTest {
    private static ShowItem episode()throws Exception{
        return new ShowItem(new JSONObject().put("id","400").put("series_number",8).put("is_episode",true)
                .put("name","S12 E08 | An episode"));
    }
    private static JSONObject file()throws Exception{
        return new JSONObject().put("id","550").put("file_type","video").put("video_id","50")
                .put("series_id",400).put("is_file",true).put("name","Tamil / HD")
                .put("accessed",1).put("cmd","provider-command");
    }
    private static EpisodeFiles.Choice pick(JSONObject... files)throws Exception{
        JSONArray rows=new JSONArray();
        for(JSONObject f:files)rows.put(f);
        return EpisodeFiles.select("50","60",episode(),new JSONObject().put("data",rows).put("total_items",files.length()));
    }
    private static EpisodeLookupFailure rejected(JSONObject... files)throws Exception{
        try{pick(files);throw new AssertionError("accepted invalid episode");}
        catch(EpisodeLookupFailure ex){return ex;}
    }
    @Test public void acceptsLinkedFileWithDifferentIdAndTitle()throws Exception{
        EpisodeFiles.Choice hit=pick(file());
        assertEquals("SERIES_ID",hit.mode);assertEquals("provider-command",hit.command);
    }
    @Test public void acceptsExactLegacyEpisodeRows()throws Exception{
        assertEquals("ROW_ID",pick(new JSONObject().put("id","400").put("cmd","legacy")).mode);
        assertEquals("EPISODE_ID",pick(new JSONObject().put("id","550").put("episode_id","400").put("cmd","direct")).mode);
    }
    @Test public void refusesUnlinkedRowsAndFileIdCollision()throws Exception{
        JSONObject f=file();f.remove("series_id");f.put("id","400");
        assertEquals("FILE_WITHOUT_EPISODE_REFERENCE",rejected(f).reason);
        assertEquals("EPISODE_ID_MISMATCH",rejected(new JSONObject().put("id","999")
            .put("name",episode().name).put("cmd","wrong")).reason);
    }
    @Test public void rejectsExplicitConflictsEvenOnIdCollision()throws Exception{
        for(String key:new String[]{"series_id","episode_id","season_id","video_id","movie_id"}){
            EpisodeLookupFailure mismatch=rejected(file().put("id","400").put(key,"200"));
            assertEquals("EPISODE_REFERENCE_CONFLICT",mismatch.reason);
            assertEquals(1,mismatch.conflicts);assertEquals(0,mismatch.matches);
        }
    }
    @Test public void ignoresSubtitlesAndRestrictedRows()throws Exception{
        assertEquals(0,rejected(file().put("file_type","sub")).matches);
        assertEquals("FILE_RESTRICTED",rejected(file().put("open",0)).reason);
        assertEquals("FILE_RESTRICTED",rejected(file().put("accessed",false)).reason);
        assertEquals("MATCH_WITHOUT_COMMAND",rejected(file().put("cmd","0")).reason);
    }
    @Test public void skipsWrongFileAndSelectsLinkedTamilVariant()throws Exception{
        JSONObject other=file().put("series_id",300).put("cmd","other-episode");
        JSONObject second=file().put("languages","English").put("cmd","english");
        JSONObject last=file().put("languages","Tamil").put("cmd","tamil");
        assertEquals("tamil",pick(other,second,last).command);
    }
    @Test public void explicitEpisodeReferenceOverridesListingRowId()throws Exception{
        ShowItem wanted=new ShowItem(new JSONObject().put("id","20").put("episode_id",400));
        assertEquals("400",EpisodeFiles.episodeKey(wanted));
        assertEquals("SERIES_ID",EpisodeFiles.select("50","60",wanted,new JSONArray().put(file())).mode);
    }
}
