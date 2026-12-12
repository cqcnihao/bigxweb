package com.cqcnihao.bigx.ai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * AI 对话服务启动类。
 *
 * <p>扫描范围对齐 big-auth：本模块 + common + encrypt，<b>不含 web.common</b>。
 * web-common 的网关校验过滤器、响应包装、XssFilter 等基础设施已登记在其
 * AutoConfiguration.imports，由 Spring Boot 自动配置加载，无需组件扫描；
 * 全局异常处理在 common 包（仍被扫描）。若扫描 web.common，会把 FileUploadServiceImpl
 * 等不需要的服务纳入组件扫描，而本模块未扫描其 Mapper，导致启动失败。</p>
 */
@SpringBootApplication(scanBasePackages = {
        "com.cqcnihao.bigx.ai",
        "com.cqcnihao.bigx.common",
        "com.cqcnihao.bigx.encrypt"
})
@EnableDiscoveryClient
public class AiApplication {
    public static void main(String[] args) {
        SpringApplication.run(AiApplication.class, args);
    }
}
