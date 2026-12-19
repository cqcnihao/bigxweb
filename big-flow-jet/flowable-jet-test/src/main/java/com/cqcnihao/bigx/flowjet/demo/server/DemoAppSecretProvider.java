package com.cqcnihao.bigx.flowjet.demo.server;

import com.cqcnihao.bigx.flowjet.core.spi.AppSecretProvider;
import org.springframework.stereotype.Component;

/** 示例 HMAC 密钥源；开启 hmac-enabled 后按 X-App-Id 取密钥。 */
@Component
public class DemoAppSecretProvider implements AppSecretProvider {

    @Override
    public String secret(String appId) {
        return "demo-secret".equals(appId) ? "flow-jet-demo-secret" : null;
    }
}
