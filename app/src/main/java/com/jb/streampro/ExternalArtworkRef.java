package com.jb.streampro;
final class ExternalArtworkRef {
    final String scope,url,source,asset;
    ExternalArtworkRef(String scope,String url,String source,String asset){
        this.scope=scope;this.url=url;this.source=source;this.asset=asset;
    }
    ExternalArtworkRef(String scope,String url,String source){this(scope,url,source,"");}
}
