package com.cqcnihao.bigx.flow.config;

import com.cqcnihao.bigx.common.auth.SaInterceptorCustomizer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Arrays;

@Slf4j
@Configuration
public class SaTokenConfig {

    @Bean
    public SaInterceptorCustomizer flowSaInterceptorCustomizer() {
        log.info("[Flow] SaInterceptorCustomizer 注册完成");
        return config -> {
            config.setIncludePatterns(new String[]{"/flow/**"});
            config.getExcludePatterns().addAll(Arrays.asList(
                    "/v3/api-docs/**",
                    "/swagger-ui/**",
                    "/doc.html",
                    "/swagger-resources/**",
                    "/webjars/**",
                    "/error"
            ));
        };
    }
}