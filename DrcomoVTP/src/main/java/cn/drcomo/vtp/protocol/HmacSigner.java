package cn.drcomo.vtp.protocol;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * HMAC-SHA256 signer for message authentication
 */
public class HmacSigner {

    private static final String ALGORITHM = "HmacSHA256";
    public static final int SIGNATURE_SIZE = 32;

    private final SecretKeySpec secretKey;

    public HmacSigner(byte[] secret) {
        if (secret == null || secret.length != 32) {
            throw new IllegalArgumentException("Secret must be exactly 32 bytes");
        }
        this.secretKey = new SecretKeySpec(secret, ALGORITHM);
    }

    /**
     * Compute HMAC-SHA256 signature for the given data
     * @param data the data to sign
     * @return 32-byte signature
     */
    public byte[] sign(byte[] data) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(secretKey);
            return mac.doFinal(data);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            throw new RuntimeException("Failed to compute HMAC", e);
        }
    }

    /**
     * Verify a signature
     * @param data the original data
     * @param signature the signature to verify
     * @return true if signature is valid
     */
    public boolean verify(byte[] data, byte[] signature) {
        if (signature == null || signature.length != SIGNATURE_SIZE) {
            return false;
        }
        byte[] computed = sign(data);
        return MessageDigest.isEqual(computed, signature);
    }
}
