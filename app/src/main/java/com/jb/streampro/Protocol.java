package com.jb.streampro;

import java.math.BigInteger;
import java.security.*;
import java.security.spec.*;
import java.util.Locale;

/** Licence wire format shared with the activation Worker. No Android imports, so it is unit testable. */
public final class Protocol {
    private static final String B64="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";
    private Protocol(){}

    public static byte[] decode(String s){
        java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();
        int buffer=0,bits=0;
        for(char c:s.replace('-','+').replace('_','/').toCharArray()){
            if(c=='='||Character.isWhitespace(c))continue;
            int v=B64.indexOf(c);if(v<0)throw new IllegalArgumentException("base64");
            buffer=(buffer<<6)|v;bits+=6;
            if(bits>=8){bits-=8;out.write((buffer>>bits)&255);}
        }
        return out.toByteArray();
    }
    public static String encode(byte[] data){
        StringBuilder out=new StringBuilder();int buffer=0,bits=0;
        for(byte b:data){buffer=(buffer<<8)|(b&255);bits+=8;while(bits>=6){bits-=6;out.append(B64.charAt((buffer>>bits)&63));}}
        if(bits>0)out.append(B64.charAt((buffer<<(6-bits))&63));
        return out.toString();
    }
    /** Six colon separated pairs, built as the user types. */
    public static String formatMac(String raw){
        String hex=raw==null?"":raw.toUpperCase(Locale.ROOT).replaceAll("[^0-9A-F]","");
        if(hex.length()>12)hex=hex.substring(0,12);
        StringBuilder out=new StringBuilder();
        for(int i=0;i<hex.length();i++){if(i>0&&i%2==0)out.append(':');out.append(hex.charAt(i));}
        return out.toString();
    }

    public static final class Licence {
        public final long expiry,leaseEnd,revision;public final String mac;
        Licence(long expiry,long leaseEnd,String mac,long revision){this.expiry=expiry;this.leaseEnd=leaseEnd;this.mac=mac;this.revision=revision;}
    }
    /** Returns null unless the token is signed by the issuer and belongs to this device. */
    public static Licence verify(String token,String deviceId,String publicKey){
        try{
            String[] p=token.trim().split("\\.");
            boolean v2=p.length==7&&"JB2".equals(p[0]);
            if(!v2&&!(p.length==5&&"JB1".equals(p[0])))return null;
            if(!p[1].equals(deviceId))return null;
            Signature s=Signature.getInstance("SHA256withECDSA");
            s.initVerify(KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(decode(publicKey))));
            s.update(token.trim().substring(0,token.trim().lastIndexOf('.')).getBytes("US-ASCII"));
            if(!s.verify(decode(p[p.length-1])))return null;
            return new Licence(Long.parseLong(p[2]),Long.parseLong(p[3]),v2?formatMac(p[4]):"",v2?Long.parseLong(p[5]):0);
        }catch(Exception e){return null;}
    }

    public static PrivateKey privateKey(String pem)throws GeneralSecurityException{
        String body=pem.replaceAll("-----(BEGIN|END) PRIVATE KEY-----","");
        return KeyFactory.getInstance("EC").generatePrivate(new PKCS8EncodedKeySpec(decode(body)));
    }
    public static String assignment(String deviceId,long expiry,String mac,long revisionMillis,PrivateKey key)throws Exception{
        String id=deviceId.trim().toUpperCase(Locale.ROOT).replaceAll("[^0-9A-F]",""),hex=formatMac(mac).replace(":","");
        if(id.length()!=16)throw new IllegalArgumentException("Device ID must be 16 characters");
        if(hex.length()!=12)throw new IllegalArgumentException("MAC must be 12 hex characters");
        String body="JB2."+id+"."+expiry+"."+expiry+"."+hex+"."+revisionMillis;
        Signature s=Signature.getInstance("SHA256withECDSA");s.initSign(key);s.update(body.getBytes("US-ASCII"));
        return body+"."+encode(s.sign()).replace('+','-').replace('/','_');
    }
    /** Public half (X.509, base64) of a P-256 private key, so the Player can be built with it. */
    public static String publicKey(PrivateKey key){
        java.security.interfaces.ECPrivateKey k=(java.security.interfaces.ECPrivateKey)key;
        ECParameterSpec spec=k.getParams();
        BigInteger p=((ECFieldFp)spec.getCurve().getField()).getP(),a=spec.getCurve().getA();
        ECPoint result=ECPoint.POINT_INFINITY,add=spec.getGenerator();
        for(int i=0;i<k.getS().bitLength();i++){if(k.getS().testBit(i))result=add(result,add,p,a);add=add(add,add,p,a);}
        // Fixed DER header of an uncompressed P-256 SubjectPublicKeyInfo.
        byte[] head=decode("MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE"),out=java.util.Arrays.copyOf(head,91);
        put(out,27,result.getAffineX());put(out,59,result.getAffineY());
        return encode(out);
    }
    private static void put(byte[] out,int at,BigInteger v){byte[] b=v.toByteArray();int n=Math.min(32,b.length);System.arraycopy(b,b.length-n,out,at+32-n,n);}
    private static ECPoint add(ECPoint x,ECPoint y,BigInteger p,BigInteger a){
        if(x.equals(ECPoint.POINT_INFINITY))return y;
        if(y.equals(ECPoint.POINT_INFINITY))return x;
        BigInteger x1=x.getAffineX(),y1=x.getAffineY(),x2=y.getAffineX(),y2=y.getAffineY(),slope;
        if(x1.equals(x2)){
            if(y1.add(y2).mod(p).signum()==0)return ECPoint.POINT_INFINITY;
            slope=x1.pow(2).multiply(BigInteger.valueOf(3)).add(a).multiply(y1.shiftLeft(1).modInverse(p)).mod(p);
        }else slope=y2.subtract(y1).multiply(x2.subtract(x1).mod(p).modInverse(p)).mod(p);
        BigInteger x3=slope.pow(2).subtract(x1).subtract(x2).mod(p);
        return new ECPoint(x3,slope.multiply(x1.subtract(x3)).subtract(y1).mod(p));
    }
}
