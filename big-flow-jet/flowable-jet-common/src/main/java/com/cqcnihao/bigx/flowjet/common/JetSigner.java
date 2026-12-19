package com.cqcnihao.bigx.flowjet.common;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;

/**
 * 服务间六段式签名（对齐上游 FlowJetSignFilter）：
 * <pre>
 * appId \n timestamp \n nonce \n METHOD \n path?query \n body
 * </pre>
 * 双端必须逐字节一致，共 5 个 \n 分隔、body 之后无换行。
 * 与事件投递的双段式 X-Jet-Sign（timestamp.body）互不干扰，各自独立使用。
 */
public final class JetSigner {

    public static final String HEADER_APP_ID = "X-App-Id";
    public static final String HEADER_TIMESTAMP = "X-Timestamp";
    public static final String HEADER_NONCE = "X-Nonce";
    public static final String HEADER_SIGN = "X-Sign";

    private JetSigner() {}

    public static String buildString(String appId, long timestamp, String nonce,
                                     String method, String pathAndQuery, String body) {
        return appId + "\n" + timestamp + "\n" + nonce + "\n"
                + method + "\n"
                + (pathAndQuery == null ? "" : pathAndQuery) + "\n"
                + (body == null ? "" : body);
    }

    public static String sign(String secret, String appId, long timestamp, String nonce,
                              String method, String pathAndQuery, String body) {
        return hmacSha256Hex(secret, buildString(appId, timestamp, nonce, method, pathAndQuery, body));
    }

    /** HmacSHA256，输出小写 hex（64 字符）。 */
    public static String hmacSha256Hex(String secret, String data) {
        if (secret == null || secret.isEmpty()) {
            throw new IllegalArgumentException("sign secret 为空");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] bytes = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                sb.append(Character.forDigit((b >> 4) & 0xF, 16))
                        .append(Character.forDigit(b & 0xF, 16));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("签名计算失败", e);
        }
    }
}
