package com.jb.streampro;

import static org.junit.Assert.*;
import java.security.*;
import java.security.spec.ECGenParameterSpec;
import org.junit.Test;

public class ProtocolTest {
    private static KeyPair pair()throws Exception{KeyPairGenerator g=KeyPairGenerator.getInstance("EC");g.initialize(new ECGenParameterSpec("secp256r1"));return g.generateKeyPair();}
    @Test public void macGetsColons(){
        assertEquals("AA:BB:C",Protocol.formatMac("aabbc"));
        assertEquals("AA:BB:CC:DD:EE:FF",Protocol.formatMac("aa-bb-cc-dd-ee-ff-99"));
    }
    @Test public void derivesPublicKey()throws Exception{
        for(int i=0;i<20;i++){KeyPair k=pair();assertEquals(Protocol.encode(k.getPublic().getEncoded()),Protocol.publicKey(k.getPrivate()));}
    }
    @Test public void verifiesOnlyOwnSignedLicence()throws Exception{
        KeyPair k=pair();String id="0123456789ABCDEF",pub=Protocol.publicKey(k.getPrivate());
        String token=Protocol.assignment(id,2000000000L,"aabbccddeeff",1700000000000L,k.getPrivate());
        assertEquals("AA:BB:CC:DD:EE:FF",Protocol.verify(token,id,pub).mac);
        assertNull(Protocol.verify(token,"FEDCBA9876543210",pub));
        assertNull(Protocol.verify(token.replace("2000000000","2100000000"),id,pub));
        assertNull(Protocol.verify(token,id,Protocol.publicKey(pair().getPrivate())));
    }
}
