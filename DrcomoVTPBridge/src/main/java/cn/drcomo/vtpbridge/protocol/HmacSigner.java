package cn.drcomo.vtpbridge.protocol;

import cn.drcomo.corelib.util.DebugUtil;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * HMAC-SHA256 签名器
 * <p>
 * 用于验证请求消息签名和生成响应消息签名。
 */
public class HmacSigner {

    private static final String ALGORITHM = "HmacSHA256";
    private static final int SIGNATURE_LENGTH = 32;

    private final SecretKeySpec secretKey;
    private final DebugUtil logger;

    public HmacSigner(byte[] secret, DebugUtil logger) {
        this.secretKey = new SecretKeySpec(secret, ALGORITHM);
        this.logger = logger;
    }

    /**
     * 计算 HMAC-SHA256 签名
     *
     * @param payload 待签名的数据
     * @return 32 字节签名
     */
    public byte[] sign(byte[] payload) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(secretKey);
            return mac.doFinal(payload);
        } catch (NoSuchAlgorithmException | InvalidKeyException e) {
            logger.error("HMAC 签名失败", e);
            return new byte[SIGNATURE_LENGTH];
        }
    }

    /**
     * 验证签名
     *
     * @param payload   待验证的数据
     * @param signature 收到的签名
     * @return true 验证通过，false 验证失败
     */
    public boolean verify(byte[] payload, byte[] signature) {
        if (signature == null || signature.length != SIGNATURE_LENGTH) {
            logger.warn("签名长度不正确: expected=" + SIGNATURE_LENGTH +
                    ", actual=" + (signature == null ? 0 : signature.length));
            return false;
        }

        byte[] expected = sign(payload);
        boolean valid = MessageDigest.isEqual(expected, signature);

        if (!valid) {
            logger.debug("签名验证失败");
        }

        return valid;
    }
}
