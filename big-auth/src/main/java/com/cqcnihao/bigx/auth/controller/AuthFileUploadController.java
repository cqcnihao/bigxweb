package com.cqcnihao.bigx.auth.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.cqcnihao.bigx.web.common.controller.FileUploadController;
import com.cqcnihao.bigx.web.common.service.FileUploadService;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 文件分片上传端点（big-auth 宿主）。
 *
 * <p>继承 {@link FileUploadController} 的全部端点实现，仅在此声明路径前缀 {@code /auth/file}
 * 与 {@code @RestController}，使端点经网关 {@code /auth/**} 路由转发（无需新增 /file 路由）。</p>
 *
 * <p>显式标注 {@code @SaCheckLogin}：SaToken 查注解用 JDK 原生 {@code getAnnotation}
 * （不沿类层级），且 {@code @SaCheckLogin} 无 {@code @Inherited}；当前虽靠父类方法的
 * {@code declaringClass} 恰好命中父类类级注解，但一旦子类 override 端点方法即会失效——
 * 故在此显式声明，彻底消除该隐患。{@code @SmEncrypt} 由 {@code AnnotatedElementUtils}
 * 沿层级查找，子类自动继承，无需重复标注。</p>
 *
 * <p>仅在 {@code file.upload.server-enabled=true} 时注册（与公共模块原自动配置语义一致）。</p>
 */
@Tag(name = "文件上传", description = "分片上传、断点续传、秒传、文件管理与下载")
@RestController
@RequestMapping("/auth/file")
@SaCheckLogin
@ConditionalOnProperty(prefix = "file.upload", name = "server-enabled", havingValue = "true")
@SuppressWarnings("SpringJavaInjectionPointsAutowiringInspection")
public class AuthFileUploadController extends FileUploadController {

    /**
     * FileUploadServiceImpl 带 @Service 但位于 web.common 包，不在 big-auth 组件扫描范围内；
     * 运行时由 FileUploadAutoConfiguration 的 @Import + @ConditionalOnProperty 注册。
     * 静态分析看不到这条装配链路，故抑制注入误报（编译与运行均已验证注入成功）。
     */
    public AuthFileUploadController(FileUploadService fileUploadService) {
        super(fileUploadService);
    }
}
