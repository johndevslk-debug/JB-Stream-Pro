package com.jb.streampro;

import java.util.*;

/** Exact, reviewed public artwork references, not packaged image copies.
 * Use only with the user's permission to retrieve/display the artwork.
 * These mappings never change a provider ID, playback command or category.
 * Reviewed 2026-12-18, including original network and premiere year.
 */
final class VerifiedPosters {
    static final class Match {
        final String title, year, network, source, page, url;
        Match(String title,String year,String network,String source,String page,String url){
            this.title=title;this.year=year;this.network=network;this.source=source;this.page=page;this.url=url;
        }
        ExternalArtworkRef reference(){return new ExternalArtworkRef("serial:"+network+":"+year+":"+title,url,source);}
    }
    private static final Map<String,Match> entries=new LinkedHashMap<>();
    private static String normalize(String title) {
        if(title==null)return "";
        String key=CuratedRoute.words(title).trim().replaceFirst(" (tamil|tam|தமிழ்)$","").replace(" ","");
        switch(key){
            case "priyamanathozhi":return "priyamaanathozhi";
            case "abiyumnaanum":return "abhiyumnaanum";
            case "idhayathaithirudathe":return "idhayathaithirudathey";
            default:return key;
        }
    }
    private static String key(String title,String year,String network){return normalize(title)+"|"+year+"|"+network;}
    private static void add(String title,String year,String network,String source,String page,String url){
        Match entry=new Match(title,year,network,source,page,url);entries.put(key(title,year,network),entry);
    }
    static {
        add("Thirumagal","2020","sun","Sun NXT","https://www.sunnxt.com/suntv-tamil-serial-thirumagal-episodeno-Oct12-2020/detail/106441/0","https://sund-images.sunnxt.com/106441/500x750_Thirumagal_106441_97c60be8-8446-4ebf-acdc-8debd47df24c.jpg");
        add("Thalattu","2021","sun","Sun NXT","https://www.watcho.com/lang/TAM","https://sund-images.sunnxt.com/116986/1920x1080_Thalattu_116986_b6e8dd28-e14c-4b3d-9f89-6c61d0c59ac1.jpg");
        add("Priyamaana Thozhi","2022","sun","Airtel Xstream / Sun NXT","https://www.airtelxstream.in/tv-shows/priyamana-thozhi/SUNNXT_TVSHOW_140734","https://img.airtel.tv/unsafe/fit-in/500x0/filters%3Aformat%28webp%29/https%3A/xstreamcp-assets-msp.streamready.in/assets/SUNNXT/SERIES/661fb6822653f96ff4c82a86/images/SQUARE/SQUARE_nlSxdPQGu_Priyamana-Thozhi-1080x1080.jpg?o=production");
        add("Kannana Kanne","2020","sun","Sun NXT","https://www.sunnxt.com/suntv-tamil-serial-kannana-kanne-episodeno-Nov02-2020/detail/107225/0","https://sund-images.sunnxt.com/107225/1600x1200_KannanaKanne_107225_7ac42c31-5bad-44d5-842d-4f004d390de1.jpg");
        add("Sundari Tamil","2021","sun","Sun NXT","https://www.sunnxt.com/suntv-tamil-serial-sundari-Feb22-2021/detail/112191/0","https://sund-images.sunnxt.com/112191/832x623_Sundari_112191_c4f57c12-afba-46e8-913c-b72d408390f2.jpg");
        add("Vanathai Pola","2020","sun","Sun NXT","https://www.sunnxt.com/suntv-tamil-serial-vanathai-pola-Jan01-2023/detail/108344/0","https://sund-images.sunnxt.com/108344/960x540_VanathaiPola_108344_8e2a12c8-e038-4c23-9acc-f9087ed078b5.jpg");
        add("Abhiyum Naanum","2020","sun","Sun NXT","https://www.sunnxt.com/suntv-tamil-serial-abiyum-naanum-episodeno5-5Oct30-2020/detail/106861/106945","https://sund-images.sunnxt.com/106861/1600x1200_AbiyumNaanum_106861_9bb63f28-e473-4638-ac7e-2182773486da.jpg");
        add("Magarasi","2019","sun","Sun NXT","https://www.sunnxt.com/suntv-tamil-serial-magarasi-episodeno-Oct21-2019/detail/90950/0","https://sund-images.sunnxt.com/90950/1920x1080_Magarasi_90950_5b57dbae-c547-413c-9c07-c574e9927abd.jpg");
        add("Namma Madurai Sisters","2022","colors","Airtel Xstream / Hotstar","https://www.airtelxstream.in/tv-shows/namma-madurai-sisters/HOTSTAR_DTH_TVSHOW_1971002710","https://img.airtel.tv/unsafe/fit-in/500x0/filters%3Aformat%28webp%29/https%3A/xstreamcp-assets-msp.streamready.in/assets/HOTSTAR_DTH/SERIES/690e073839e068299a66cc7d/images/PORTRAIT/1737719482456-v?o=production");
        add("Kayal","2021","sun","Airtel Xstream / Sun NXT","https://www.airtelxstream.in/tv-shows/kayal/SUNNXT_TVSHOW_126554","https://img.airtel.tv/unsafe/fit-in/1600x0/filters%3Aformat%28webp%29/https%3A/xstreamcp-assets-msp.streamready.in/assets/SUNNXT/SERIES/661fb6c60648030abc15ffa4/images/LANDSCAPE_169/1920x1080_Kayal_126554_c560a9a8-2bc9-4895-943c-1fd35144c5c8.jpg?o=production");
        add("Valli Thirumanam","2022","colors","IMDb / Colors Tamil","https://www.imdb.com/title/tt17292518/","https://m.media-amazon.com/images/M/MV5BMGIxNmNmODktNDk1MC00N2ViLWFmOWEtNzQ5NDRlMjcwMjcyXkEyXkFqcGc%40._V1_FMjpg_UX1000_.jpg");
        add("Meera Tamil","2022","colors","Indian TV Info / Colors Tamil","https://indiantvinfo.com/meera-colors-tamil-serial/","https://indiantvinfo.com/media/2022/03/Meera-Serial-Colors-Tamil.jpg");
        add("Amman","2020","colors","IMDb / Colors Tamil","https://www.imdb.com/title/tt14162842/","https://m.media-amazon.com/images/M/MV5BMjA1MTc2ZGEtZjZjNy00NDZjLTliZGUtOThlYTE2NTgyNTFhXkEyXkFqcGc%40._V1_.jpg");
        add("Idhayathai Thirudathey","2020","colors","Indian TV Info / Colors Tamil","https://indiantvinfo.com/idhayathai-thirudathe-serial/","https://indiantvinfo.com/media/2020/02/colors-tamil-serial-idhayathai-thirudathe.jpg");
    }
    static Match find(String title,String year,String network){
        if(title==null||year==null||!year.matches("20[0-9]{2}")||network==null)return null;
        return entries.get(key(title,year,network));
    }
    static Collection<Match> all(){return Collections.unmodifiableCollection(entries.values());}
}

