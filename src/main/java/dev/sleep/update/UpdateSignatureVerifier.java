package dev.sleep.update;

import java.security.PublicKey;
import java.security.Signature;

public final class UpdateSignatureVerifier {
    private final PublicKey key;public UpdateSignatureVerifier(PublicKey key){this.key=key;}
    public boolean verify(byte[] data,byte[] signature){try{Signature verifier=Signature.getInstance("Ed25519");verifier.initVerify(key);verifier.update(data);return verifier.verify(signature);}catch(Exception e){throw new IllegalStateException("Unable to verify update signature",e);}}
}
