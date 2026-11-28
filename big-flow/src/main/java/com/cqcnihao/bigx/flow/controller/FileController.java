package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cqcnihao.bigx.flow.entity.FlowDefinition;
import com.cqcnihao.bigx.flow.service.FlowDefinitionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import org.springframework.web.bind.annotation.RestController;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 文件下载控制器
 * <p>
 * BPMN 文件下载、流程图图片下载
 *
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/file")
@Tag(name = "文件下载", description = "BPMN文件和流程图下载")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class FileController extends BaseController {
    private final FlowDefinitionService flowDefinitionService;

    /** 新版配置化 BPMN 存储路径 */
    @Value("${flow.storage.bpmn-path:./data/flow/bpmn}")
    private String bpmnStoragePath;

    /** 兼容旧版 classpath 资源目录 */
    private static final String LEGACY_BPMN_PATH = "src/main/resources/processes";

    /**
     * 下载 BPMN 文件
     */
    @GetMapping("/bpmn/{fileName}")
    @Operation(summary = "下载BPMN文件", description = "根据文件名下载BPMN流程定义文件")
    @SaCheckPermission("flow:definition:list")
    public ResponseEntity<Resource> downloadBpmn(
            @Parameter(description = "BPMN文件名") @PathVariable String fileName) {

        // 安全校验：防止路径穿越
        if (fileName.contains("..") || fileName.contains("/") || fileName.contains("\\")) {
            return ResponseEntity.badRequest().build();
        }

        File file = resolveBpmnFile(fileName);

        if (file == null || !file.exists()) {
            log.warn("BPMN文件不存在: {}", fileName);
            return ResponseEntity.notFound().build();
        }

        Resource resource = new FileSystemResource(file);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + file.getName() + "\"")
                .contentType(MediaType.APPLICATION_XML)
                .contentLength(file.length())
                .body(resource);
    }

    /**
     * 按流程定义ID下载 BPMN 文件（从数据库记录的存储路径获取）
     */
    @GetMapping("/bpmn/definition/{id}")
    @Operation(summary = "按定义ID下载BPMN文件", description = "根据流程定义ID下载其关联的BPMN文件")
    @SaCheckPermission("flow:definition:list")
    public ResponseEntity<Resource> downloadByDefinitionId(
            @Parameter(description = "流程定义ID") @PathVariable Long id) {

        FlowDefinition definition = flowDefinitionService.getById(id);
        if (definition == null || definition.getBpmnFilePath() == null) {
            return ResponseEntity.notFound().build();
        }

        Path bpmnPath = Paths.get(definition.getBpmnFilePath()).toAbsolutePath().normalize();

        // 路径安全校验：确保在合法存储目录内，防止路径穿越。
        // allowedDir 必须与 bpmnPath 同为绝对路径（相对路径的 startsWith 组件比较永远失败）
        Path allowedDir = Paths.get(bpmnStoragePath).toAbsolutePath().normalize();
        Path legacyDir = Paths.get(LEGACY_BPMN_PATH).toAbsolutePath().normalize();
        if (!bpmnPath.startsWith(allowedDir) && !bpmnPath.startsWith(legacyDir)) {
            log.warn("BPMN文件路径越权访问拒绝: {}", bpmnPath);
            return ResponseEntity.badRequest().build();
        }

        if (!Files.exists(bpmnPath)) {
            log.warn("BPMN文件路径不存在: {}", bpmnPath);
            return ResponseEntity.notFound().build();
        }

        File file = bpmnPath.toFile();
        Resource resource = new FileSystemResource(file);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + file.getName() + "\"")
                .contentType(MediaType.APPLICATION_XML)
                .contentLength(file.length())
                .body(resource);
    }

    /**
     * 下载流程定义 XML（从 Flowable 引擎获取已部署版本）
     */
    @GetMapping("/deployed/{definitionId}")
    @Operation(summary = "下载已部署的流程XML", description = "从Flowable引擎获取已部署的流程定义XML")
    @SaCheckPermission("flow:definition:list")
    public ResponseEntity<byte[]> downloadDeployed(
            @Parameter(description = "流程定义ID") @PathVariable Long definitionId) {

        byte[] xmlBytes = flowDefinitionService.getDeployedBpmnXml(definitionId);
        if (xmlBytes == null || xmlBytes.length == 0) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"process-" + definitionId + ".bpmn20.xml\"")
                .contentType(MediaType.APPLICATION_XML)
                .body(xmlBytes);
    }

    /**
     * 解析 BPMN 文件：优先从配置化存储目录查找，回退到旧版 classpath 目录
     */
    private File resolveBpmnFile(String fileName) {
        // 1. 配置化存储目录（与上传侧一致，统一按绝对路径解析）
        Path newPath = Paths.get(bpmnStoragePath).toAbsolutePath().normalize();
        File file = tryResolve(newPath, fileName);
        if (file != null) return file;

        // 2. 兼容旧版 classpath 目录
        Path legacyPath = Paths.get(LEGACY_BPMN_PATH).toAbsolutePath().normalize();
        return tryResolve(legacyPath, fileName);
    }

    private File tryResolve(Path dir, String fileName) {
        // 先尝试 .bpmn20.xml 后缀
        Path candidate = dir.resolve(fileName + ".bpmn20.xml");
        if (Files.exists(candidate)) return candidate.toFile();
        // 再尝试原始文件名
        candidate = dir.resolve(fileName);
        if (Files.exists(candidate)) return candidate.toFile();
        return null;
    }
}
