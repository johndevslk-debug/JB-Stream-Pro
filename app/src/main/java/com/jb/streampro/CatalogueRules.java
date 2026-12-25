package com.jb.streampro;

import java.io.IOException;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import java.util.List;
import java.util.Locale;

/** Android-free catalogue and playback decisions, so they can be unit tested. */
final class CatalogueRules {
    static final class ServerException extends IOException {
        ServerException(String message){super(message);}
    }
    static final class Candidate {
        final String id,episodeId,command;final boolean file;
        Candidate(String id,String episodeId,String command,boolean file){this.id=id;this.episodeId=episodeId;this.command=command;this.file=file;}
    }
    /**
     * Index of the provider record to play for an episode, or -1. An exact ID match wins.
     * Otherwise a file record (which carries its own file ID) is accepted, unless it names another episode.
     * Commands are only ever taken from the provider.
     */
    static int chooseEpisode(String wanted,List<Candidate> rows){
        for(int i=0;i<rows.size();i++){Candidate c=rows.get(i);
            if(!c.command.isEmpty()&&!otherEpisode(wanted,c)&&(wanted.equals(c.id)||wanted.equals(c.episodeId)))return i;}
        for(int i=0;i<rows.size();i++){Candidate c=rows.get(i);
            if(c.file&&!c.command.isEmpty()&&!otherEpisode(wanted,c))return i;}
        return -1;
    }
    private static boolean otherEpisode(String wanted,Candidate c){
        return !c.episodeId.isEmpty()&&!"0".equals(c.episodeId)&&!wanted.equals(c.episodeId);
    }
    /** A total of zero or less is treated as unknown. */
    static boolean isLastPage(int rowsOnPage,boolean repeated,int rowsSoFar,int total,int page,int lastPage,int pageCap){
        return rowsOnPage==0||repeated||(total>0&&rowsSoFar>=total)||(lastPage>0&&page>=lastPage)||page>=pageCap;
    }
    /** Only read-only listing requests are retried, at most twice. */
    static boolean shouldRetry(String action,IOException error,int attempt){
        boolean listing="get_ordered_list".equals(action)||"get_categories".equals(action)||"get_all_channels".equals(action)||"get_genres".equals(action);
        boolean temporary=error instanceof ServerException||error instanceof SocketTimeoutException||error instanceof SocketException;
        return listing&&temporary&&attempt<3;
    }
    static boolean stopExport(Exception error,int consecutiveFailures){
        String m=error.getMessage();
        return consecutiveFailures>=3||(m!=null&&m.startsWith("Portal denied"));
    }
    static boolean isSports(String label){
        String l=label.toLowerCase(Locale.ROOT);
        return l.contains("sport")||l.contains("cricket")||l.contains("விளையாட்டு");
    }
}
