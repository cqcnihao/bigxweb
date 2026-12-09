package com.cqcnihao.bigx.web.common.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;

/**
 * 文件上传配置
 * 统一配置文件上传路径、大小限制等
 *
 * @author bigweb
 */
@Configuration
@ConditionalOnProperty(prefix = "file.upload", name = "enabled", havingValue = "true", matchIfMissing = true)
public class FileUploadConfig implements WebMvcConfigurer {

    /** 与 FileUploadServiceImpl 共用同一配置键，避免静态映射与实际存储目录脱钩导致 accessUrl 404 */
    @Value("${file.upload.path:./uploads/}")
    private String uploadPath;

    /**
     * 配置静态资源映射
     * 将上传目录映射为可访问的URL
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 动态映射：Paths.toUri() 确保以 file:/// 开头且带尾斜杠（Spring 要求目录 location 以 / 结尾）
        String location = Paths.get(uploadPath).toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler("/upload/**")
                .addResourceLocations(location)
                .setCachePeriod(3600);  // 缓存1小时

        // 静态资源目录映射
        registry.addResourceHandler("/static/**")
                .addResourceLocations("classpath:/static/")
                .setCachePeriod(86400);  // 缓存24小时
    }
}
