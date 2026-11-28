package com.cqcnihao.bigx.web.common.util;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

/**
 * 容器启动时把 Spring 管理的 ObjectMapper 注入为 {@link JsonUtil} 的共享实例。
 * 通过 META-INF/spring 的 AutoConfiguration.imports 注册，宿主应用无需额外配置。
 *
 * @author bigweb
 */
@Configuration
public class SharedObjectMapperInitializer {

    public SharedObjectMapperInitializer(ObjectProvider<ObjectMapper> objectMapperProvider) {
        ObjectMapper mapper = objectMapperProvider.getIfAvailable();
        if (mapper != null) {
            JsonUtil.setShared(mapper);
        }
    }
}
