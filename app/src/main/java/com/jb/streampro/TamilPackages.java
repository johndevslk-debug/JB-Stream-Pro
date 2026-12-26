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
        if(!tamilLabel(l)&&(foreignLanguage(l)||englishLabel(l)))return true;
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
    static final String[] IDS={"sun","vijay","zee","colors","jaya","raj","kalaignar","ibc","music","news","cinema","comedy","canada","devotional","sports","tamil"};
    static boolean sportLabel(String value){String v=normalized(value);return any(v,"sport","sports","cricket","football","soccer","tennis","basketball","rugby","hockey","boxing","wrestling","ufc","mma","motorsport","motorsports","formula 1","f1","nba","nfl","highlights","விளையாட்டு");}
    static boolean englishLabel(String v){return any(normalized(v),"english","eng","en");}
    static boolean permittedSport(String name,String category,String language){if(!sportLabel(name)&&!sportLabel(category))return false;String l=normalized(language);if(tamilLabel(l)||englishLabel(language))return true;if(foreignLanguage(l))return false;return tamilLabel(normalized(name))||tamilLabel(normalized(category))||englishLabel(name)||englishLabel(category);}
    /** On-demand sport: cricket and football are also allowed when nothing states a language. */
    static boolean permittedReplay(String name,String category,String language){
        if(permittedSport(name,category,language))return true;
        String kind=SportsIndex.classify(name);if(kind.isEmpty())kind=SportsIndex.classify(category);
        if(!"cricket".equals(kind)&&!"football".equals(kind))return false;
        if(!normalized(language).trim().isEmpty())return false;
        String text=normalized(name+" "+category);
        return !foreignLanguage(text)&&!any(text,"hin","tel","mal","kan");
    }
    // Applies only to the live list; sports VOD remains available separately.
    static boolean liveSport(PortalClient.Channel c,String category){
        String n=normalized(c.name),g=normalized(category);
        if(any(n,"movie","movies","film","films","cinema","vod")||any(g,"movie","movies","film","films","cinema","vod"))return false;
        return permittedSport(c.name,category,c.language);
    }
    static int sportPriority(PortalClient.Channel c,String category){
        String n=normalized(c.name),g=normalized(category),l=normalized(c.language);
        if(tamilLabel(l)||(!englishLabel(c.language)&&(tamilLabel(n)||tamilLabel(g))))return 0;
        if(any(n,"cricket","willow","ipl")||any(g,"cricket","ipl"))return 1;
        if(any(n,"football","soccer","fifa","premier league","la liga","uefa")||any(g,"football","soccer","fifa"))return 2;
        return 3;
    }
    static boolean permittedVodCategory(String title){String n=normalized(title);return tamilLabel(n)||(SportsIndex.folder(title)&&(!foreignLanguage(n)||englishLabel(title)));}
    static int mask(PortalClient.Channel c,String category){String n=normalized(c.name),g=normalized(category),l=normalized(c.language);boolean isTamil=tamil(n,g,l),sport=liveSport(c,category);if(!isTamil&&!sport)return 0;boolean continuous=nonstop(n,g);int result=0;for(int i=0;i<IDS.length;i++)if((isTamil&&!"sports".equals(IDS[i])&&matchesNormalized(IDS[i],n,continuous))||("sports".equals(IDS[i])&&sport))result|=1<<i;return result;}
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
            case "music":return any(n,"music","isai aruvi","jaya max","murasu","tune 6");
            case "news":return any(n,"news","news7","seithigal","thanthi tv","puthiya thalaimurai","polimer news");
            case "cinema":return continuous||any(n,"ktv","zee thirai","vijay super","jaya movies","raj digital plus","sony pix","star movies");
            case "comedy":return any(n,"adithya","sirippoli","comedy");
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
    static String title(String id){switch(id){case "other_channels":return "Other Channels";
        case "sun":return "SUN NETWORK";case "vijay":return "VIJAY PACKAGE";case "zee":return "ZEE PACKAGE";case "colors":return "COLORS TAMIL";case "jaya":return "JAYA PACKAGE";case "raj":return "RAJ PACKAGE";case "kalaignar":return "KALAIGNAR";case "ibc":return "IBC PACKAGE";
        case "music":return "தமிழ் இசை";case "news":return "செய்திகள்";case "cinema":return "24/7 சினிமா";case "comedy":return "நகைச்சுவை";case "canada":return "கனடிய தமிழ்";case "devotional":return "ஆன்மீகம்";case "sports":return "விளையாட்டு";default:return "அனைத்து தமிழ்";
    }}
    static String subtitle(String id){switch(id){
        case "sun":return "Sun TV · KTV";case "vijay":return "Star Vijay · Super";case "zee":return "Zee Tamil · Thirai";case "colors":return "Entertainment";case "jaya":return "Jaya TV · Max";case "raj":return "Raj TV · Music";case "kalaignar":return "Kalaignar network";case "ibc":return "IBC · Bakthi";
        case "music":return "Tamil Music";case "news":return "Tamil News";case "cinema":return "Live movie channels";case "comedy":return "Tamil Comedy";case "canada":return "Canadian Tamil";case "devotional":return "Devotional";case "sports":return "Tamil & English Sports";default:return "All Tamil TV";
    }}
}

