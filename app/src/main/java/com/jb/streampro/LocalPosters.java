package com.jb.streampro;

final class LocalPosters {
    static ExternalArtworkRef match(String category,String id,String title,String year,ExternalArtworkRef remote){
        if(!"28".equals(category)||id==null)return remote;
        String asset="";
        switch(id){
            case "127663": if("Bhairavi (Tamil)".equalsIgnoreCase(title)&&"2026".equals(year))asset="artwork/127663.webp"; break;
            case "125059": if("Abirami".equalsIgnoreCase(title)&&"2026".equals(year))asset="artwork/125059.webp"; break;
            case "121047": if("Siragugal".equalsIgnoreCase(title)&&"2026".equals(year))asset="artwork/121047.webp"; break;
            case "88290": if("Poongodi".equalsIgnoreCase(title)&&"2025".equals(year))asset="artwork/88290.webp"; break;
            case "85054": if("Ethir Neechal Thodargirathu".equalsIgnoreCase(title)&&"2024".equals(year))asset="artwork/85054.webp"; break;
            case "73781": if("Moondru Mudichu".equalsIgnoreCase(title)&&"2024".equals(year))asset="artwork/73781.webp"; break;
            case "66961": if("Singappenne".equalsIgnoreCase(title)&&"2023".equals(year))asset="artwork/66961.webp"; break;
            case "17263": if("Bigg Boss Tamil".equalsIgnoreCase(title)&&"2019".equals(year))asset="artwork/17263.webp"; break;
            case "127486": if("Tamil Idol".equalsIgnoreCase(title)&&"2026".equals(year))asset="artwork/127486.webp"; break;
            case "48103": if("Super Singer (Tamil)".equalsIgnoreCase(title)&&"2026".equals(year))asset="artwork/48103.webp"; break;
            case "39644": if("Neeya Naana".equalsIgnoreCase(title)&&"2016".equals(year))asset="artwork/39644.webp"; break;
            case "119127": if("Dance Jodi Dance".equalsIgnoreCase(title)&&"2026".equals(year))asset="artwork/119127.webp"; break;
            case "37063": if("Bigg Boss Ultimate".equalsIgnoreCase(title)&&"2022".equals(year))asset="artwork/37063.jpg"; break;
        }
        if(asset.isEmpty())return remote;
        return new ExternalArtworkRef(remote==null?"pack:"+id:remote.scope,
                remote==null?"":remote.url,remote==null?"":remote.source,asset);
    }
}
