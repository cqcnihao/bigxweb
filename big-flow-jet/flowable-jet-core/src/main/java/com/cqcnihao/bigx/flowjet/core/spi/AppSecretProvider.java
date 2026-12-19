package com.cqcnihao.bigx.flowjet.core.spi;

/** 按 appId 返回 HMAC 密钥；未注册时签名开关应关闭。 */
public interface AppSecretProvider {
    String secret(String appId);
}
