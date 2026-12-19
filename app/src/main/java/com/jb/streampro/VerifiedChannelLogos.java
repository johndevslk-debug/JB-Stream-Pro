package com.jb.streampro;

import java.util.*;
import java.util.regex.*;

/** Exact broadcaster logo references checked on 2026-12-18. The source
 * registry/official pages identify the brand; external image links were
 * reachable during review. Links may expire; app still prefers provider art.
 * Quality/region suffixes share a brand, not a playback channel identity.
 * No external image bytes are bundled. */
final class VerifiedChannelLogos {
    private static final Map<String,ExternalArtworkRef> ALIASES=new LinkedHashMap<>();
    static {
        add("sun tv","https://www.sunnetwork.in/ChannelLogo/1suntv-logo.jpg","Sun TV Network");
        add("ktv","https://www.sunnetwork.in/ChannelLogo/3ktv-logo.jpg","Sun TV Network");
        add("sun music","https://www.sunnetwork.in/ChannelLogo/9sun-music-logo.jpg","Sun TV Network");
        add("sun news","https://www.sunnetwork.in/ChannelLogo/10sun-news-logo.jpg","Sun TV Network");
        add("adithya tv","https://www.sunnetwork.in/ChannelLogo/13adithya-logo.jpg","Sun TV Network");
        add("chutti tv","https://www.sunnetwork.in/ChannelLogo/14chutti-tv.jpg","Sun TV Network");
        add("sun life","https://www.sunnetwork.in/ChannelLogo/49sun-life-logo.jpg","Sun TV Network");
        add("star vijay","https://indiantvinfo.com/media/2017/01/Star-Vijay-HD-Channel-Latest-Logo-1024x519.jpg","Indian TV Info");
        add("colors tam","https://tccl.co.in/img/new_channel_logos/Colors_Tamil_HD.jpg","Thamizhaga Cable TV","colors tamil");
        add("zee tam","https://dtil.tmsimg.com/assets/GNLZZGG0022S29Y.png?lock=720x540","Gracenote","zee tamil","zee tamizh");
        add("zee thirai","https://images.seeklogo.com/logo-png/63/1/zee-thirai-logo-png_seeklogo-630400.png","Seeklogo");
        add("sony vizha","https://d2ljy97uzhlwv2.cloudfront.net/sonypicturesnetworksindia/logo/SONY-VIZHA-HD.png","Sony Pictures Networks India");
        add("sony pix","https://d2ljy97uzhlwv2.cloudfront.net/sonypicturesnetworksindia/logo/34_252.png","Sony Pictures Networks India");
        add("star movies","https://xstreamcp-assets-msp.streamready.in/assets/LIVETV/LIVECHANNEL/LIVETV_LIVETVCHANNEL_STAR_MOVIES_HD/images/LOGO_HD/image.png","Airtel Xstream");
        add("bbc earth","https://d2ljy97uzhlwv2.cloudfront.net/sonypicturesnetworksindia/logo/32_254.png","Sony Pictures Networks India","sony bbc earth");
        add("nat geo","https://dtil.tmsimg.com/assets/s143573_ld_h15_aa.png?lock=720x540","Gracenote","national geographic");
        add("national geo wild","https://dtil.tmsimg.com/assets/s143572_ld_h15_aa.png?lock=720x540","Gracenote","national geographic wild","nat geo wild");
        add("history tv 18","https://xstreamcp-assets-msp.streamready.in/assets/LIVETV/LIVECHANNEL/LIVETV_LIVETVCHANNEL_HISTORY_TV18_HD/images/LOGO_HD/image.png","Airtel Xstream","history tv18");
        add("ibc","https://cdn.brandfetch.io/idhvHpJcBQ/w/400/h/400/theme/dark/icon.jpeg?c=1bxid64Mup7aczewSAYMX&t=1763800723172","Brandfetch","ibc tamil");
        add("ibc bakthi","https://assets.ibcstack.com/web/bravo/img/meta/ib.webp","IBC Bakthi");
        add("star vijay super","https://www.exchange4media.com/news-photo/95120-VijaySuper.jpg","Exchange4media (Vijay Super rebrand)","vijay super");
        add("raj tv","https://xstreamcp-assets-msp.streamready.in/assets/LIVETV/LIVECHANNEL/LIVETV_LIVETVCHANNEL_RAJ_TV/images/LOGO_HD/image.png","Airtel Xstream");
        add("raj digital plus","https://xstreamcp-assets-msp.streamready.in/assets/LIVETV/LIVECHANNEL/LIVETV_LIVETVCHANNEL_RAJ_DIGITAL_PLUS/images/LOGO_HD/image.png","Airtel Xstream");
        add("raj music","https://xstreamcp-assets-msp.streamready.in/assets/LIVETV/LIVECHANNEL/LIVETV_LIVETVCHANNEL_RAJ_MUSIX_TAMIL/images/LOGO_HD/image.png","Airtel Xstream","raj musix","raj musix tamil");
        add("raj news 24x7","https://epg.serbianforum.org/logo_znaci_4/Raj%20News%2024x7%20IN.png","EPG logo archive");
        add("jaya tv","https://xstreamcp-assets-msp.streamready.in/assets/LIVETV/LIVECHANNEL/LIVETV_LIVETVCHANNEL_JAYA_TV/images/LOGO_HD/image.png","Airtel Xstream");
        add("jaya max","https://jiotvimages.cdn.jio.com/dare_images/images/Jaya_Max.png","JioTV");
        add("jaya plus","https://xstreamcp-assets-msp.streamready.in/assets/LIVETV/LIVECHANNEL/LIVETV_LIVETVCHANNEL_JAYA_PLUS/images/LOGO_HD/image.png","Airtel Xstream");
        add("jaya movies","https://mir-s3-cdn-cf.behance.net/project_modules/1400/1fb3e0122781859.620b8cabcbc95.png","Jaya Movie rebrand portfolio","j movie","j movies","jaya movie");
        add("puthiya thalaimurai","https://xstreamcp-assets-msp.streamready.in/assets/LIVETV/LIVECHANNEL/LIVETV_LIVETVCHANNEL_PUTHIYA_THALAIMURAI/images/LOGO_HD/image.png","Airtel Xstream");
        add("news7 tamil","https://jiotvimages.cdn.jio.com/dare_images/images/News7_Tamil.png","JioTV","news 7 tamil");
        add("makkal tv","https://xstreamcp-assets-msp.streamready.in/assets/LIVETV/LIVECHANNEL/LIVETV_LIVETVCHANNEL_MAKKAL_TV/images/LOGO_HD/image.png","Airtel Xstream");
        add("thanthi tv","https://dtil.tmsimg.com/assets/s144000_ld_h15_aa.png?lock=720x540","Gracenote");
        add("seithigal tv","https://xstreamcp-assets-msp.streamready.in/assets/LIVETV/LIVECHANNEL/LIVETV_LIVETVCHANNEL_SEITHIGAL_24X7/images/LOGO_HD/image.png","Airtel Xstream","kalaignar seithigal","seithigal");
        add("sri sankara tamil","https://tccl.co.in/img/new_channel_logos/sankara.jpg","Thamizhaga Cable TV","sri sankara tv","sankara tv");
        add("kalaignar tv","https://jiotvimages.cdn.jio.com/dare_images/images/Kalaignar_TV.png","JioTV");
        add("sirippoli tv","https://dtil.tmsimg.com/assets/s143791_ld_h9_aa.png?lock=720x540","Gracenote","sirippoli");
        add("isai aruvi","https://xstreamcp-assets-msp.streamready.in/assets/LIVETV/LIVECHANNEL/LIVETV_LIVETVCHANNEL_ISAI_ARUVI/images/LOGO_HD/image.png","Airtel Xstream");
        add("murasu","https://d229kpbsb5jevy.cloudfront.net/yupptvnew/content/common/channel/logos/hruwhk.png","YuppTV","murasu tv","kalaignar murasu");
        add("captain tv","https://tccl.co.in/img/new_channel_logos/captaintv.jpg","Thamizhaga Cable TV");
        add("captain news","https://tccl.co.in/img/new_channel_logos/captainnews.jpg","Thamizhaga Cable TV");
        add("star sports 1 tamil","https://img.airtel.tv/unsafe/fit-in/1600x0/filters%3Aformat%28webp%29/https%3A/image.airtel.tv/content/XSTREAMADS/undefined/XSTREAMADS_VIDEO_6585410a0d1ca424540ab5d7/Star_Sports_1_Tamil_HD.png?o=production","Airtel Xstream");
        add("tvi","https://is1-ssl.mzstatic.com/image/thumb/Purple126/v4/35/b3/1d/35b31d99-f312-19ea-cd5b-bd27b9c51970/AppIcon-0-0-1x_U007emarketing-0-0-0-7-0-0-sRGB-0-0-0-GLES2_U002c0-512MB-85-220-0-0.jpeg/1200x630wa.png","Apple App Store (TVI app icon)","tamil vision international");
        add("tet","https://upload.wikimedia.org/wikipedia/en/d/dd/Tamil_Entertainment_Television.png","Wikimedia","tamil entertainment television");
        add("tamil one","https://thumb.wikimedia.org/wikipedia/commons/thumb/3/3a/Tamil_One.svg/960px-Tamil_One.svg.png","Wikimedia");
        add("tune 6","https://kcltv.com/software/images/uploads/Tunes6.jpg","Kozhikode Cable Communicators","tunes 6","tunes 6 music");
    }
    private static void add(String scope,String url,String source,String... alternateNames){
        ExternalArtworkRef ref=new ExternalArtworkRef("channel:"+scope,url,source);
        ALIASES.put(scope,ref);
        for(String alias:alternateNames)ALIASES.put(alias,ref);
    }
    private static final Pattern SUFFIX=Pattern.compile("(?: (?:hd|fhd|uhd|sd|4k|in|india|us|usa|ca|canada|uk|eu|tamil|tam|ta))*");
    static ExternalArtworkRef find(String name,String language,String genre){
        if(name==null||TamilPackages.excludedFromTamil(name,genre,language))return null;
        String n=CuratedRoute.words(name).trim();
        for(Map.Entry<String,ExternalArtworkRef> e:ALIASES.entrySet()){
            String alias=e.getKey();
            if(n.startsWith(alias)&&SUFFIX.matcher(n.substring(alias.length())).matches())
                return e.getValue();
        }
        return null;
    }
}
