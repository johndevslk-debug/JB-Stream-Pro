package com.jb.streampro;

import java.util.*;

/** One incremental pass over the root pages per refresh. No episode or stream requests. */
final class AutoCatalogue {
    static final int MAX_PAGES=512, MAX_ENTRIES=16000;
    final Map<String,String> folders,allFolders;
    final LinkedHashMap<String,Entry> entries=new LinkedHashMap<>();
    final ArrayDeque<Cursor> queue=new ArrayDeque<>();
    int pages,filtered,scanned,duplicates;
    boolean limited,failed;
    static final class Cursor {
        final String id;
        final Set<String> signatures=new HashSet<>();
        int page=1,raw;
        Cursor(String id){this.id=id;}
    }
    static final class Entry {
        final String folder,route;
        final PortalClient.ShowItem item;
        final boolean primary,disputed;
        Entry(String category,PortalClient.ShowItem row,String destination,boolean conflict){
            folder=category;item=row;route=destination;
            primary=category.equals(row.sourceFolder);disputed=conflict;
        }
        static Entry merge(Entry a,Entry b){
            if(a==null)return b;
            if(a.primary!=b.primary)return a.primary?a:b;
            // Equal-strength disagreements remain accessible without choosing a false specific category.
            Entry preferred=a.folder.compareTo(b.folder)<=0?a:b;
            if(!a.disputed&&!b.disputed&&a.route.equals(b.route))return preferred;
            return new Entry(preferred.folder,preferred.item,ShortcutDirectory.GENERAL,true);
        }
    }
    final boolean forceRoots;
    AutoCatalogue(Map<String,String> labels){this(labels,false);}
    AutoCatalogue(Map<String,String> labels,boolean forceRoots){
        this.forceRoots=forceRoots;
        allFolders=Collections.unmodifiableMap(new LinkedHashMap<>(labels));
        LinkedHashMap<String,String> copy=new LinkedHashMap<>();
        for(Map.Entry<String,String> e:labels.entrySet())
            if(!"*".equals(e.getKey())&&!e.getKey().isEmpty()&&AuditRouting.showCategory(e.getValue()))
                copy.put(e.getKey(),e.getValue());
        folders=Collections.unmodifiableMap(copy);
        for(String id:copy.keySet())queue.add(new Cursor(id));
    }
    boolean done(){return queue.isEmpty()||limited||failed;}
    boolean usable(){return done()&&!limited&&!failed&&!folders.isEmpty()&&scanned>0;}
    List<String> prepare(Cursor c,PortalClient.ShowPage page){
        List<String> routes=new ArrayList<>(page.rows.size());
        for(PortalClient.ShowItem row:page.rows)routes.add(AuditRouting.shortcut(folders.get(c.id),row,folders));
        return routes;
    }
    void accept(Cursor c,PortalClient.ShowPage page){accept(c,page,prepare(c,page));}
    void accept(Cursor c,PortalClient.ShowPage page,List<String> routes){
        if(done()||queue.peek()!=c)throw new IllegalStateException("Unexpected page");
        queue.removeFirst();pages++;
        boolean repeat=page.rawCount!=0&&!c.signatures.add(page.key);
        if(repeat||page.rawCount==0){
            if((page.total>0&&c.raw<page.total)||(page.lastPage>0&&c.page<=page.lastPage))limited=true;
        }else{
            scanned+=page.rawCount;c.raw+=page.rawCount;
            if(page.rawCount!=page.rows.size())limited=true;
            int pos=0;
            for(PortalClient.ShowItem row:page.rows){
                String route=routes.get(pos++);
                if(route.isEmpty()){filtered++;continue;}
                String identity=ShortcutDirectory.identify(c.id,row.id,row.name);
                Entry old=entries.get(identity);
                if(old!=null)duplicates++;
                if(old==null&&entries.size()>=MAX_ENTRIES){limited=true;break;}
                entries.put(identity,Entry.merge(old,new Entry(c.id,row,route,false)));
            }
            // An explicit frontier can end a folder. A short page by itself never does.
            boolean last=page.lastPage>0?c.page>=page.lastPage:page.total>0&&c.raw>=page.total;
            if(last&&page.total>0&&c.raw<page.total)limited=true;
            if(!last){c.page++;queue.addLast(c);}
        }
        if(pages>=MAX_PAGES&&!queue.isEmpty())limited=true;
    }
    List<Entry> group(String route){
        ArrayList<Entry> found=new ArrayList<>();
        boolean dates=true;
        for(Entry e:entries.values())if(e.route.equals(route)){
            found.add(e);
            if(e.item.added<=0)dates=false;
        }
        if(dates)found.sort((a,b)->Long.compare(b.item.added,a.item.added));
        if("Shows/singing".equals(route))found.sort(Comparator.comparingInt(x->CuratedRoute.singingPriority(x.item.name)));
        return found;
    }
}

