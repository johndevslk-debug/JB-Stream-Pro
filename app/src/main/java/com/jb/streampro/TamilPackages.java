package com.jb.streampro;
import java.util.Locale;

/** Virtual packages derived from current provider metadata, never from fixed channel IDs. */
final class TamilPackages {
    private static final java.util.regex.Pattern NORMALIZE=java.util.regex.Pattern.compile("[^a-z0-9\\u0B80-\\u0BFF]+");
    private static String normalized(String value){return " "+(value==null?"":NORMALIZE.matcher(value.toLowerCase(Locale.ROOT)).replaceAll(" ").trim())+" ";}
    private static boolean any(String n,String... terms){for(String t:terms)if(n.contains(" "+t+" "))return true;return false;}
    private static boolean sun(String n){return any(n,"sun tv","sun music","sun news","ktv","adithya","chutti tv");}
    private static boolean vijay(String n){return any(n,"star vijay","vijay tv","vijay super","vijay music");}
    private static boolean zee(String n){return any(n,"zee tam","zee tamil","zee thirai");}
    private static boolean colors(String n){return any(n,"colors tam","colors tamil","colours tamil");}
    private static boolean jaya(String n){return any(n,"jaya tv","jaya max","jaya plus","jaya movies");}
    private static boolean raj(String n){return any(n,"raj tv","raj digital plus","raj music","raj news");}
    private static boolean kalaignar(String n){return any(n,"kalaignar","sirippoli","isai aruvi","murasu","seithigal");}
    private static boolean ibc(String n){return any(n,"ibc","ibc bakthi");}
    private static boolean nonstop(String n,String category){return any(category,"24x7","24 7","24hrs","24 hours")||any(n,"cinemania","tamil actors","tamil cinema","tamil new release cinema","tamil now in cinema");}
    private static boolean foreignKtv(String n){return any(n,"ktv")&&any(n,"kw","kuwait","kuwaiti","ethra","ethraa","ithra","ithraa");}
    private static boolean foreignLanguage(String v){return any(v,"arabic","ara","ar","telugu","malayalam","kannada","hindi","bengali","punjabi","urdu","sinhala","portuguese","portugal","spanish","french","marathi","gujarati","odia","english");}
    private static boolean tamilLabel(String v){return any(v,"tamil","tam","ta","தமிழ்","tamizh","thamizh");}
    private static boolean excluded(String n,String g,String l){
        if(foreignKtv(n)||(any(n,"ktv")&&any(g,"kuwait","kuwaiti","arabic","arab")))return true;
        if(any(n,"tvi ficcao","tvi reality","tvi africa","tvi fic o")||any(n,"raj news mal","raj news kannada","raj news telugu"))return true;
        if(!tamilLabel(l)&&foreignLanguage(l))return true;
        if(!tamilLabel(l)&&!tamilLabel(n)&&!tamilLabel(g)&&foreignLanguage(g))return true;
        return false;
    }
    static boolean excludedFromTamil(String name,String category,String language){return excluded(normalized(name),normalized(category),normalized(language));}
    private static boolean tamil(String n,String category,String language){
        if(excluded(n,category,language))return false;
        if(tamilLabel(language))return true;
        if(any(language,"english","hindi","telugu","malayalam","kannada","bengali","sinhala"))return false;
        if(tamilLabel(category)||tamilLabel(n))return true;
        return sun(n)||vijay(n)||zee(n)||colors(n)||jaya(n)||raj(n)||kalaignar(n)||ibc(n)||any(n,"tamil one","tvi","tet","eet tv","tune 6","puthiya thalaimurai","thanthi tv","makkal tv","captain tv","captain news","aathi tv","polimer news");
    }
    static final String[] IDS={"sun","vijay","zee","colors","jaya","raj","kalaignar","ibc","music","news","cinema","comedy","canada","devotional","sports","tamil","documentary","moviechannels","cinemania","actors","decades","genres","dubbed","premieres","realitylive","entertainment","kids"};
    static int mask(PortalClient.Channel c,String category){String n=normalized(c.name),g=normalized(category),l=normalized(c.language);boolean isTamil=tamil(n,g,l);boolean sports=any(n,"sports","sport","cricket","football","soccer","tennis","motogp","formula 1","f1","nba","nfl","nhl","ufc","kabaddi","badminton","super sport","supersport","sky sports","tsn","espn","willow","tnt sports","bein sports")||any(g,"sports","sport","cricket","football");boolean english=any(l,"english","eng","en")||(l.trim().isEmpty()&&(any(g,"english","uk","usa","us","canada","international")||any(n,"english","eng","uk","usa","espn","tsn","willow","sky sports","tnt sports")));boolean foreign=foreignLanguage(l)&&!any(l,"english");if(!isTamil&&(!sports||!english||foreign||foreignKtv(n)||any(g,"hindi","telugu","malayalam","kannada","arabic","french","spanish")))return 0;boolean continuous=nonstop(n,g);int result=0;for(int i=0;i<IDS.length;i++)if(("sports".equals(IDS[i])&&sports)||(isTamil&&matchesNormalized(IDS[i],n,continuous)))result|=1<<i;return result;}
    static boolean has(int mask,String id){for(int i=0;i<IDS.length;i++)if(IDS[i].equals(id))return (mask&(1<<i))!=0;return false;}
    static boolean matches(String id,PortalClient.Channel c,String category){return has(mask(c,category),id);}
    private static boolean matchesNormalized(String id,String n,boolean continuous){
        switch(id){
            case "sun":return !continuous&&sun(n);
            case "vijay":return !continuous&&vijay(n);
            case "zee":return !continuous&&zee(n);
            case "colors":return !continuous&&colors(n);
            case "jaya":return !continuous&&jaya(n);
            case "raj":return !continuous&&raj(n);
            case "kalaignar":return !continuous&&kalaignar(n);
            case "ibc":return !continuous&&ibc(n);
            case "kids":return !continuous&&any(n,"kids","chutti tv","cartoon","children");
            case "entertainment":return !continuous&&(sun(n)||vijay(n)||zee(n)||colors(n)||jaya(n)||raj(n)||kalaignar(n)||ibc(n)||any(n,"entertainment","polimer","makkal tv"))&&!any(n,"news","music","sports","bakthi","bhakti");
            case "music":return any(n,"music","isai aruvi","jaya max","murasu","tune 6");
            case "news":return any(n,"news","news7","seithigal","thanthi tv","puthiya thalaimurai","polimer news");
            case "cinema":return continuous&&!any(n,"bigg boss");
            case "moviechannels":return !continuous&&any(n,"ktv","zee thirai","vijay super","jaya movies","raj digital plus","sony pix","star movies");
            case "documentary":return any(n,"bbc earth","nat geo","national geo","history tv");
            case "cinemania":return continuous&&any(n,"cinemania");
            case "actors":return continuous&&any(n,"tamil actors");
            case "decades":return continuous&&any(n,"2020 2024","2000s","90s","80s","70s","60s","2010s","2020s");
            case "genres":return continuous&&any(n,"action","adventure","comedy","crime","drama","family","fantasy","history","horror","mystery","romance","thriller");
            case "dubbed":return continuous&&any(n,"dubbed");
            case "premieres":return continuous&&any(n,"new release","now in cinema");
            case "realitylive":return any(n,"bigg boss");
            case "comedy":return !continuous&&any(n,"adithya","sirippoli","comedy");
            case "canada":return any(n,"ca","canada","canadian","tamil one","tvi","tet","eet tv");
            case "devotional":return any(n,"bakthi","bhakti","devotional","sri sankara","spiritual");
            case "sports":return any(n,"sports","sport","cricket");
            case "tamil":return true;
            default:return false;
        }
    }
    static int priority(String id,String n){
        n=normalized(n);
        if("sun".equals(id)){if(any(n,"sun tv"))return 0;if(any(n,"ktv"))return 1;if(any(n,"sun music"))return 2;if(any(n,"sun news"))return 3;}
        if("vijay".equals(id)&&any(n,"star vijay")&&!any(n,"super","music"))return 0;
        if("zee".equals(id)&&any(n,"zee tamil","zee tam"))return 0;
        if("music".equals(id)){if(any(n,"sun music"))return 0;if(any(n,"isai aruvi"))return 1;if(any(n,"jaya max"))return 2;if(any(n,"raj music"))return 3;if(any(n,"murasu"))return 4;}
        if("cinema".equals(id)&&any(n,"new release","now in cinema"))return 0;
        if("tamil".equals(id)){if(any(n,"sun tv"))return 0;if(any(n,"star vijay")&&!any(n,"super"))return 1;if(any(n,"zee tamil","zee tam"))return 2;}
        return 10;
    }
    static String title(String id){switch(id){
        case "sun":return "SUN NETWORK";case "vijay":return "VIJAY PACKAGE";case "zee":return "ZEE PACKAGE";case "colors":return "COLORS TAMIL";case "jaya":return "JAYA PACKAGE";case "raj":return "RAJ PACKAGE";case "kalaignar":return "KALAIGNAR";case "ibc":return "IBC PACKAGE";
        case "entertainment":return "Entertainment";case "kids":return "Kids";case "music":return "தமிழ் இசை";case "news":return "செய்திகள்";case "cinema":return "24/7 சினிமா";case "comedy":return "நகைச்சுவை";case "canada":return "கனடிய தமிழ்";case "devotional":return "ஆன்மீகம்";case "sports":return "விளையாட்டு";case "documentary":return "Documentaries";case "moviechannels":return "Movie Channels";case "cinemania":return "Cinemania";case "actors":return "Actor Collections";case "decades":return "Decade Collections";case "genres":return "Genre Channels";case "dubbed":return "Dubbed Cinema";case "premieres":return "New Release Cinema";case "realitylive":return "Live Reality";default:return "அனைத்து தமிழ்";
    }}
    static String subtitle(String id){switch(id){
        case "sun":return "Sun TV · KTV";case "vijay":return "Star Vijay · Super";case "zee":return "Zee Tamil · Thirai";case "colors":return "Entertainment";case "jaya":return "Jaya TV · Max";case "raj":return "Raj TV · Music";case "kalaignar":return "Kalaignar network";case "ibc":return "IBC · Bakthi";
        case "entertainment":return "பொழுதுபோக்கு";case "kids":return "சிறுவர்";case "music":return "Tamil Music";case "news":return "Tamil News";case "cinema":return "Live movie channels";case "comedy":return "Tamil Comedy";case "canada":return "Canadian Tamil";case "devotional":return "Devotional";case "sports":return "Tamil & English";case "documentary":return "Nature & History";case "moviechannels":return "KTV · Zee Thirai";case "cinemania":return "Continuous movies";case "actors":return "Star collections";case "decades":return "60s to 2020s";case "genres":return "Action · Comedy · Drama";case "dubbed":return "Tamil dubbed";case "premieres":return "New releases";case "realitylive":return "Reality broadcasts";default:return "All Tamil TV";
    }}
}
