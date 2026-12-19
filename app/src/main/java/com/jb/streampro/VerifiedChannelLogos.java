package com.jb.streampro;

import java.util.*;
import java.util.regex.*;
/** Direct, visually reviewed broadcaster logo references from the official channel schedule
 * https://www.sunnetwork.in/Schedules.aspx (reviewed 2026-12-18).
 * Region/quality suffixes can share a brand logo, but unrelated channels never match.
 */
final class VerifiedChannelLogos {
    private static final String ROOT="https://www.sunnetwork.in/ChannelLogo/";
    private static final Map<String,String> FILES=new LinkedHashMap<>();
    static {
        FILES.put("sun tv","1suntv-logo.jpg");FILES.put("ktv","3ktv-logo.jpg");
        FILES.put("sun music","9sun-music-logo.jpg");FILES.put("sun news","10sun-news-logo.jpg");
        FILES.put("adithya tv","13adithya-logo.jpg");FILES.put("chutti tv","14chutti-tv.jpg");FILES.put("sun life","49sun-life-logo.jpg");
    }
    private static final Pattern SUFFIX=Pattern.compile("(?: (?:hd|fhd|uhd|sd|4k|in|india|us|usa|ca|canada|uk|eu|tamil|tam|ta))*");
    static ExternalArtworkRef find(String name,String language,String genre){
        if(name==null||TamilPackages.excludedFromTamil(name,genre,language))return null;
        String n=CuratedRoute.words(name).trim();
        for(Map.Entry<String,String> e:FILES.entrySet()){
            String brand=e.getKey();
            if(n.startsWith(brand)&&SUFFIX.matcher(n.substring(brand.length())).matches())
                return new ExternalArtworkRef("channel:"+brand,ROOT+e.getValue(),"Sun TV Network");
        }
        return null;
    }
}
