package com.jb.streampro;

import android.util.AtomicFile;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

final class AuditFiles {
    final AtomicFile state;
    final File reports;
    AuditFiles(File data,File cache,String scope)throws Exception{
        if(!scope.matches("fav_[0-9a-f]{64}"))throw new IOException("Profile unavailable");
        File root=new File(data,"audit-history");
        if(!root.isDirectory()&&!root.mkdirs())throw new IOException("No history storage");
        state=new AtomicFile(new File(root,scope+".json"));
        reports=new File(cache,"catalogue_share");
    }
    JSONObject read()throws Exception{
        if(!state.getBaseFile().isFile()&&!new File(state.getBaseFile()+".bak").isFile())return new JSONObject();
        if(state.getBaseFile().length()>6000000)throw new IOException("History too large");
        return new JSONObject(new String(state.readFully(),StandardCharsets.UTF_8));
    }
    private static void write(AtomicFile file,JSONObject object)throws IOException{
        FileOutputStream out=file.startWrite();
        try{out.write(object.toString().getBytes(StandardCharsets.UTF_8));file.finishWrite(out);}
        catch(IOException|RuntimeException e){file.failWrite(out);throw e;}
    }
    File save(CategoryAudit.Result r)throws Exception{
        if(!reports.isDirectory()&&!reports.mkdirs())throw new IOException("No report storage");
        File report=new File(reports,"jb_category_audit_"+System.currentTimeMillis()+".json");
        write(new AtomicFile(report),r.local);write(state,r.state);
        File[] old=reports.listFiles((dir,name)->name.matches("jb_category_audit_[0-9]+\\.json"));
        if(old!=null&&old.length>4){
            java.util.Arrays.sort(old,java.util.Comparator.comparingLong(File::lastModified));
            for(int i=0;i<old.length-4;i++)if(!old[i].equals(report))old[i].delete();
        }
        return report;
    }
    static String review(CategoryAudit.Result result)throws JSONException{
        StringBuilder b=new StringBuilder();JSONArray rows=result.local.getJSONArray("items");
        int n=0;
        for(int i=0;i<rows.length()&&n<6;i++){
            JSONObject row=rows.getJSONObject(i);JSONArray flags=row.getJSONArray("flags");
            if(flags.length()==0)continue;
            String name=row.optString("name","");if(name.isEmpty())name="ID "+row.optString("id","");
            if(n++==0)b.append("Review examples\n");
            b.append("• ").append(name).append("  ·  ").append(flags.getString(0).replace('_',' ')).append('\n');
        }
        JSONArray trend=result.local.getJSONArray("trend");b.append("\nRecent samples   •   Unmatched / checked rows\n");
        for(int i=trend.length()-1;i>=Math.max(0,trend.length()-4);i--){
            JSONObject t=trend.getJSONObject(i);
            b.append(String.format(Locale.ROOT,"#%d     %d / %d     ·     %d changes\n",t.optInt("run"),t.optInt("unmapped"),t.optInt("rows"),t.optInt("changed")));
        }
        return b.toString().trim();
    }
}
