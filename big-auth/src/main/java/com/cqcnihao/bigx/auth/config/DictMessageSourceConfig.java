package com.cqcnihao.bigx.auth.config;

import com.cqcnihao.bigx.auth.service.DictService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.context.support.AbstractMessageSource;

import java.text.MessageFormat;
import java.util.Locale;

@Configuration
@RequiredArgsConstructor
public class DictMessageSourceConfig {

    private final DictService dictService;

    @Bean
    @Primary
    public MessageSource messageSource() {
        return new AbstractMessageSource() {
            @Override
            protected MessageFormat resolveCode(String code, Locale locale) {
                if (code == null || code.isEmpty()) {
                    return null;
                }
                String[] parts = code.split("\\.");
                if (parts.length < 3 || !"dict".equals(parts[0])) {
                    return null;
                }
                String label = dictService.getLabel(parts[1], parts[2], locale);
                if (label == null || label.isEmpty()) {
                    return null;
                }
                return createMessageFormat(label, locale);
            }
        };
    }
}