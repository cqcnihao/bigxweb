package com.cqcnihao.bigx.web.common.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.common.dto.PageDTO;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.web.common.dto.FileCompleteDTO;
import com.cqcnihao.bigx.web.common.dto.FileInitDTO;
import com.cqcnihao.bigx.web.common.service.FileUploadService;
import com.cqcnihao.bigx.web.common.vo.FileUploadVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 文件分片上传（断点续传）端点<b>基类</b>。
 *
 * <p>本类不直接暴露为 Controller（无 {@code @RestController}/{@code @RequestMapping}），
 * 由宿主服务按需继承并指定路径前缀，例如 big-auth 的 {@code AuthFileUploadController}
 * 映射到 {@code /auth/file}。这样路径策略由宿主服务决定，公共模块保持中立。</p>
 *
 * <p>类级 {@code @SaCheckLogin}/{@code @SmEncrypt} 与方法级注解由 {@code AnnotatedElementUtils}
 * 沿类层级查找，子类继承后自动生效；服务层强校验文件归属（create_by == 当前用户）。</p>
 *
 * <p>加密：仅 @RequestBody 端点（init/complete）需密文信封；其余端点请求无 body 不受
 * RequestBodyAdvice 影响，响应由前端按 encrypt 标志自动解密，文件下载是非 Jackson 的
 * Resource 流、Advice 直接放行——故无需方法级豁免。</p>
 */
@Tag(name = "文件上传", description = "分片上传、断点续传、秒传、文件管理与下载")
@RequiredArgsConstructor
@SaCheckLogin
@SmEncrypt
public abstract class FileUploadController {

    private final FileUploadService fileUploadService;

    @Operation(summary = "初始化上传", description = "秒传命中直接返回完成；未完成批次复用 uploadId 实现断点续传")
    @OperationLog(module = "文件上传", operationType = "create", description = "初始化分片上传（秒传/断点续传判定）")
    @SaCheckPermission("file:upload:create")
    @PostMapping("/upload/init")
    public Result<FileUploadVO> init(@Valid @RequestBody FileInitDTO dto) {
        return Result.success(fileUploadService.init(dto, StpUtil.getLoginIdAsLong(), String.valueOf(StpUtil.getLoginId())));
    }

    @Operation(summary = "上传分片", description = "同一分片重复上传幂等覆盖")
    @OperationLog(module = "文件上传", operationType = "create", description = "上传分片（二进制分片由切面自动跳过记录）")
    @SaCheckPermission("file:upload:create")
    @PostMapping("/upload/chunk")
    public Result<FileUploadVO> uploadChunk(@RequestParam String uploadId,
                                            @RequestParam Integer chunkIndex,
                                            @RequestParam("file") MultipartFile file) {
        return Result.success(fileUploadService.uploadChunk(
                StpUtil.getLoginIdAsLong(), uploadId, chunkIndex, file));
    }

    @Operation(summary = "合并分片", description = "校验分片齐全后合并落盘，返回访问 URL")
    @OperationLog(module = "文件上传", operationType = "create", description = "合并分片完成上传")
    @SaCheckPermission("file:upload:create")
    @PostMapping("/upload/complete")
    public Result<FileUploadVO> complete(@Valid @RequestBody FileCompleteDTO dto) {
        return Result.success(fileUploadService.complete(StpUtil.getLoginIdAsLong(), dto.getUploadId()));
    }

    @Operation(summary = "查询上传进度", description = "返回已上传分片索引列表，供前端续传")
    @OperationLog(module = "文件上传", operationType = "query", description = "查询分片上传进度")
    @SaCheckPermission("file:upload:list")
    @GetMapping("/upload/status")
    public Result<FileUploadVO> status(@RequestParam String uploadId) {
        return Result.success(fileUploadService.status(StpUtil.getLoginIdAsLong(), uploadId));
    }

    @Operation(summary = "我的文件列表", description = "分页查询本人已完成的文件")
    @OperationLog(module = "文件上传", operationType = "query", description = "查询我的文件列表")
    @SaCheckPermission("file:upload:list")
    @GetMapping("/list")
    public Result<IPage<FileUploadVO>> list(PageDTO page) {
        return Result.success(fileUploadService.page(StpUtil.getLoginIdAsLong(), page));
    }

    @Operation(summary = "删除文件", description = "逻辑删除本人上传记录并清理磁盘文件")
    @OperationLog(module = "文件上传", operationType = "delete", description = "删除我的文件")
    @SaCheckPermission("file:upload:create")
    @DeleteMapping("/{uploadId}")
    public Result<Void> delete(@PathVariable String uploadId) {
        fileUploadService.delete(StpUtil.getLoginIdAsLong(), uploadId);
        return Result.success();
    }

    @Operation(summary = "下载文件", description = "按 uploadId 流式下载已完成的上传文件")
    @OperationLog(module = "文件上传", operationType = "query", description = "下载已上传文件",
            saveResponseData = false)
    @SaCheckPermission("file:upload:list")
    @GetMapping("/download")
    public ResponseEntity<Resource> download(@RequestParam String uploadId) throws IOException {
        Path file = fileUploadService.resolveStoragePath(StpUtil.getLoginIdAsLong(), uploadId);
        if (file == null || !Files.exists(file)) {
            return ResponseEntity.notFound().build();
        }
        FileUploadVO vo = fileUploadService.status(StpUtil.getLoginIdAsLong(), uploadId);
        if (!Boolean.TRUE.equals(vo.getCompleted())) {
            return ResponseEntity.notFound().build();
        }
        Resource resource = new InputStreamResource(Files.newInputStream(file));
        String asciiName = vo.getFileName().replaceAll("[^\\x20-\\x7E]", "_").replace("\"", "");
        String encodedName = URLEncoder.encode(vo.getFileName(), StandardCharsets.UTF_8).replace("+", "%20");
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .contentLength(Files.size(file))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + asciiName + "\"; filename*=UTF-8''" + encodedName)
                .body(resource);
    }
}
