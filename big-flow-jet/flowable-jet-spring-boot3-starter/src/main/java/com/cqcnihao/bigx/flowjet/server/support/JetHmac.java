package com.cqcnihao.bigx.flowjet.server.support;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** HMAC-SHA256 签名工具（服务端投递与客户端验签共用同一算法）。 */
public final class JetHmac {

    private JetHmac() {}

    /** 签名原文 = timestamp + "." + body，防止 body 或时间戳单独被替换。 */
    public static String sign(String secret, String timestamp, String body) {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("hmac secret 为空");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] bytes = mac.doFinal((timestamp + "." + body).getBytes(StandardCharsets.UTF_8));
            return hex(bytes);
        } catch (Exception e) {
            throw new IllegalStateException("HMAC 签名失败", e);
        }
    }

    public static boolean verify(String secret, String timestamp, String body, String signature) {
        // secret 为空（开启 HMAC 却未配置密钥）时按验签失败处理，而不是抛异常变 500
        if (secret == null || secret.isBlank() || signature == null || signature.isBlank()) {
            return false;
        }
        try {
            return MessageDigest.isEqual(
                    sign(secret, timestamp, body).getBytes(StandardCharsets.UTF_8),
                    signature.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            return false;
        }
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(String.format("%02x", b & 0xff));
        }
        return sb.toString();
    }
}
