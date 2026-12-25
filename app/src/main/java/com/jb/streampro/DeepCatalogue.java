package com.jb.streampro;

import java.util.*;

/** Paged metadata walk. All paths use the provider's actual folder, parent and season identifiers. */
final class DeepCatalogue {
    static final int MAX_PAGES=20000, MAX_PATHS=100000;
    final ArrayDeque<Cursor> queue=new ArrayDeque<>();
    private final Set<List<String>> paths=new HashSet<>();
    private final Map<String,String> labels;
    int pages, roots, seasons, episodes, issues, retries;
    private int abandoned;
    boolean limited;
    static final class Cursor {
        final String folder,parent,season;
        final int depth;
        final Set<String> signatures=new HashSet<>();
        int page=1,raw;
        Cursor(String f,String p,String s,int d){folder=f;parent=p;season=s;depth=d;}
    }
    DeepCatalogue(Map<String,String> folders){
        labels=new LinkedHashMap<>(folders);
        for(Map.Entry<String,String> entry:folders.entrySet()){
            if(valid(entry.getKey())&&!"*".equals(entry.getKey())&&TamilPackages.permittedVodCategory(entry.getValue()))
                enqueue(entry.getKey(),"0","0",0);
        }
    }
    static boolean valid(String id){return id!=null&&!id.trim().isEmpty()&&!"0".equals(id)&&!"null".equalsIgnoreCase(id);}
    private void enqueue(String f,String p,String s,int d){
        List<String> key=Arrays.asList(f,p,s);
        if(paths.contains(key))return;
        if(paths.size()>=MAX_PATHS){limited=true;return;}
        paths.add(key);queue.addLast(new Cursor(f,p,s,d));
    }
    String folderLabel(Cursor cursor){return labels.getOrDefault(cursor.folder,"");}
    boolean done(){return queue.isEmpty()||limited;}
    boolean complete(){return done()&&!limited&&issues==0&&pages>0;}
    void requestFailed(){
        // Retry the same provider page; never skip a failed request silently.
        if(++retries>=3){
            // Give up on this path only; stop the whole scan after three paths in a row fail.
            queue.pollFirst();issues++;retries=0;
            if(++abandoned>=3)limited=true;
        }
    }
    void accept(Cursor c,PortalClient.ShowPage p){
        if(done()||queue.peek()!=c)throw new IllegalStateException("Unexpected catalogue cursor");
        queue.removeFirst();pages++;retries=0;abandoned=0;
        boolean repeated=p.rawCount>0&&!c.signatures.add(p.key);
        if(repeated){issues++;}
        else if(p.rawCount==0){
            if((p.total>0&&c.raw<p.total)||(p.lastPage>0&&c.page<=p.lastPage))issues++;
        }else{
            c.raw+=p.rawCount;
            if(p.rows.size()!=p.rawCount)issues++;
            for(PortalClient.ShowItem r:p.rows){
                if(c.depth==0){
                    roots++;
                    if(r.series||(AuditRouting.showCategory(labels.getOrDefault(c.folder,""))&&!r.standalone&&r.command.isEmpty()&&r.episodeNumbers.isEmpty())){
                        if(valid(r.id))enqueue(c.folder,r.id,"0",1);else issues++;
                    }else if(!r.episodeNumbers.isEmpty()){episodes+=r.episodeNumbers.size();}
                }else if(c.depth==1){
                    seasons++;
                    // A provider may expose numbered episodes directly on a season row.
                    if(!r.episodeNumbers.isEmpty()&&!r.command.isEmpty())episodes+=r.episodeNumbers.size();
                    else if(valid(r.id))enqueue(c.folder,c.parent,r.id,2);
                    else issues++;
                }else{episodes++;}
            }
            boolean last=p.lastPage>0?c.page>=p.lastPage:p.total>0&&c.raw>=p.total;
            if(last&&p.total>0&&c.raw<p.total)issues++;
            if(!last){c.page++;queue.addLast(c);}
        }
        if(pages>=MAX_PAGES&&!queue.isEmpty())limited=true;
    }
    String summary(){
        String state=complete()?"Selected catalogue metadata scan complete":done()?"Metadata scan incomplete — retry the selected scan":"Scanning selected catalogue";
        if(retries>0&&!done())state="Waiting to retry provider page";
        return state+" • "+pages+" pages • "+roots+" root listings • "+seasons+" season listings • "+episodes+" episode listings"+(issues>0?" • "+issues+" incomplete paths":"");
    }
}
