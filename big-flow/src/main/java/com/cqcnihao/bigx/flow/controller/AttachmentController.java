package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.stp.StpUtil;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.flow.entity.FlowAttachment;
import com.cqcnihao.bigx.flow.entity.FlowInstance;
import com.cqcnihao.bigx.flow.entity.FlowTask;
import com.cqcnihao.bigx.flow.service.FlowAttachmentService;
import com.cqcnihao.bigx.flow.service.FlowInstanceService;
import com.cqcnihao.bigx.flow.service.FlowTaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/**
 * 流程附件控制器
 *
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/attachment")
@Tag(name = "流程附件管理", description = "附件上传/下载/查询/删除")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class AttachmentController extends BaseController {
    private final FlowAttachmentService attachmentService;

    private final FlowInstanceService flowInstanceService;

    private final FlowTaskService flowTaskService;

    /**
     * 校验当前登录用户是否有权访问指定附件所属的流程实例
     * （发起人或当前任务办理人）
     */
    private void assertAttachmentAccess(Long attachmentId) {
        FlowAttachment attachment = attachmentService.getById(attachmentId);
        if (attachment == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "附件不存在");
        }
        Long flowInstanceId = attachment.getFlowInstanceId();
        if (flowInstanceId == null) return; // 无关联实例，放行
        assertInstanceAccess(flowInstanceId);
    }

    /**
     * 校验当前登录用户是否有权访问指定流程实例
     * （发起人或当前任务办理人）
     */
    private void assertInstanceAccess(Long flowInstanceId) {
        if (flowInstanceId == null) return;

        FlowInstance instance = flowInstanceService.getById(flowInstanceId);
        if (instance == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "流程实例不存在");
        }

        String loginId = String.valueOf(StpUtil.getLoginIdDefaultNull());

        // 1. 流程发起人可访问
        if (instance.getStartUserId() != null
                && String.valueOf(instance.getStartUserId()).equals(loginId)) {
            return;
        }

        // 2. 当前任务办理人可访问
        List<FlowTask> tasks = flowTaskService.instanceTasks(flowInstanceId);
        boolean isAssignee = tasks.stream()
                .anyMatch(t -> loginId.equals(String.valueOf(t.getAssignee())));
        if (isAssignee) return;

        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权访问该附件所属的流程实例");
    }

    @PostMapping("/upload")
    @Operation(summary = "上传附件", description = "为流程实例或任务上传附件")
    @SaCheckPermission("flow:attachment:manage")
    @OperationLog(module = "流程附件", operationType= "upload", description = "上传附件")
    public Result<FlowAttachment> upload(
            @Parameter(description = "文件") @RequestParam("file") MultipartFile file,
            @Parameter(description = "流程实例ID") @RequestParam Long flowInstanceId,
            @Parameter(description = "任务ID") @RequestParam(required = false) Long flowTaskId,
            @Parameter(description = "备注") @RequestParam(required = false) String remark) {

        assertInstanceAccess(flowInstanceId);
        FlowAttachment attachment = attachmentService.upload(file, flowInstanceId, flowTaskId, remark);
        return Result.success(attachment);
    }

    @GetMapping("/download/{id}")
    @Operation(summary = "下载附件", description = "根据附件ID下载文件")
    @SaCheckPermission("flow:attachment:manage")
    public ResponseEntity<byte[]> download(
            @Parameter(description = "附件ID") @PathVariable Long id) {

        assertAttachmentAccess(id);

        FlowAttachment attachment = attachmentService.getById(id);
        if (attachment == null) {
            return ResponseEntity.notFound().build();
        }

        byte[] data = attachmentService.download(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"" + attachment.getFileName() + "\"")
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(data);
    }

    @GetMapping("/instance/{flowInstanceId}")
    @Operation(summary = "查询流程实例附件列表", description = "查询指定流程实例的所有附件")
    @SaCheckPermission("flow:attachment:manage")
    public Result<List<FlowAttachment>> listByInstance(
            @Parameter(description = "流程实例ID") @PathVariable Long flowInstanceId) {

        assertInstanceAccess(flowInstanceId);
        return Result.success(attachmentService.listByInstanceId(flowInstanceId));
    }

    @GetMapping("/task/{flowTaskId}")
    @Operation(summary = "查询任务附件列表", description = "查询指定任务的所有附件")
    @SaCheckPermission("flow:attachment:manage")
    public Result<List<FlowAttachment>> listByTask(
            @Parameter(description = "任务ID") @PathVariable Long flowTaskId) {

        // 通过任务找到流程实例，校验访问权限
        FlowTask task = flowTaskService.getById(flowTaskId);
        if (task != null && task.getFlowInstanceId() != null) {
            assertInstanceAccess(task.getFlowInstanceId());
        }
        return Result.success(attachmentService.listByTaskId(flowTaskId));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除附件", description = "删除指定附件")
    @SaCheckPermission("flow:attachment:manage")
    @OperationLog(module = "流程附件", operationType= "delete", description = "删除附件")
    public Result<Void> delete(
            @Parameter(description = "附件ID") @PathVariable Long id) {

        assertAttachmentAccess(id);
        attachmentService.remove(id);
        return Result.success();
    }
}
