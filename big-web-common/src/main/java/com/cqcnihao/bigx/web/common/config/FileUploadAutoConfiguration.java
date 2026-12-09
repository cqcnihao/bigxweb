package com.cqcnihao.bigx.web.common.config;

import com.cqcnihao.bigx.web.common.service.impl.FileUploadServiceImpl;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Import;

/**
 * 文件分片上传服务自动配置。
 *
 * <p>依赖 big-web-common 的服务默认不装配上传服务，需显式配置：</p>
 * <pre>
 * file:
 *   upload:
 *     server-enabled: true
 * </pre>
 * <p><b>Controller 不在本配置注册</b>：{@code FileUploadController} 已退化为纯端点基类，
 * 由宿主服务继承并自行指定路径前缀（如 big-auth 的 {@code AuthFileUploadController}
 * 暴露 {@code /auth/file/**}），避免公共模块耦合具体路径、也避免重复暴露端点。</p>
 * <p>Mapper 由 OperationLogAutoConfiguration 的 {@code @MapperScan("com.cqcnihao.bigx.web.common.mapper")}
 * 统一扫描；建表脚本见 {@code sql/file_upload.sql}。</p>
 */
@AutoConfiguration
@ConditionalOnProperty(prefix = "file.upload", name = "server-enabled", havingValue = "true")
@Import(FileUploadServiceImpl.class)
public class FileUploadAutoConfiguration {
}
