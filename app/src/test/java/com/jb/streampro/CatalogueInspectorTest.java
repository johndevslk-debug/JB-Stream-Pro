package com.jb.streampro;
import org.junit.Test;
import org.json.*;
import static org.junit.Assert.*;
public class CatalogueInspectorTest {
    JSONArray list(String... ids)throws Exception{JSONArray a=new JSONArray();for(String id:ids)a.put(new JSONObject().put("id",id));return a;}
    @Test public void keepsAbsentButNotExplicitExcluded()throws Exception{
        JSONArray result=PortalClient.retainAbsentDirectoryRows(list("1","2","2","4"),list("2","2","4"),list("1","2","3"));
        assertEquals(java.util.Arrays.asList("2","4","3"),new java.util.ArrayList<>(CatalogueInspector.ids(result)));
    }
    @Test public void reportsMissingAndExtra()throws Exception{
        JSONObject r=CatalogueInspector.compare("LIVE","","","",0,list("1","1","2"),list("1","3"));
        assertEquals(1,r.getInt("server_duplicates"));assertEquals("2",r.getJSONArray("missing_ids").getString(0));assertEquals("3",r.getJSONArray("retained_or_extra_ids").getString(0));
    }
    @Test public void uncachedDoesNotMeanMissing()throws Exception{assertTrue(CatalogueInspector.compare("VOD","","","",1,list("1"),null).isNull("missing_ids"));}
    @Test public void rejectsCredentialLikeId()throws Exception{assertEquals("",CatalogueInspector.id(new JSONObject().put("id","00:11:22:33:44:55")));}
}
