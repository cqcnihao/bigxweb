package com.cqcnihao.bigx.flow.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.repository.AbstractRepository;
import com.cqcnihao.bigx.core.exception.BusinessException;
import com.cqcnihao.bigx.flow.entity.FlowAttachment;
import com.cqcnihao.bigx.flow.mapper.FlowAttachmentMapper;
import com.cqcnihao.bigx.flow.service.FlowAttachmentService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.UUID;

/**
 * 流程附件服务实现
 *
 * @author bigweb
 */
@Slf4j
@Service
public class FlowAttachmentServiceImpl extends AbstractRepository<FlowAttachmentMapper, FlowAttachment>
        implements FlowAttachmentService {
    private final FlowAttachmentMapper baseMapper;

    public FlowAttachmentServiceImpl(FlowAttachmentMapper baseMapper) {
        this.baseMapper = baseMapper;
    }

    @Override
    public FlowAttachmentMapper getBaseMapper() {
        return baseMapper;
    }

    @Override
    public boolean saveBatch(java.util.Collection<FlowAttachment> entityList, int batchSize) {
        entityList.forEach(this::save);
        return true;
    }

    @Override
    public boolean saveOrUpdateBatch(java.util.Collection<FlowAttachment> entityList, int batchSize) {
        entityList.forEach(this::saveOrUpdate);
        return true;
    }

    @Override
    public boolean updateBatchById(java.util.Collection<FlowAttachment> entityList, int batchSize) {
        entityList.forEach(this::updateById);
        return true;
    }

    @Value("${flow.storage.attachment-path:./data/flow/attachments}")
    private String uploadDir;

    @Override
    public FlowAttachment upload(MultipartFile file, Long flowInstanceId, Long flowTaskId, String remark) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("400", "上传文件不能为空");
        }

        try {
            // 生成唯一文件名
            String originalName = file.getOriginalFilename();
            String extension = "";
            if (originalName != null && originalName.contains(".")) {
                extension = originalName.substring(originalName.lastIndexOf("."));
            }
            String storedName = UUID.randomUUID() + extension;

            // 按日期分目录
            Path dirPath = Paths.get(uploadDir, String.valueOf(flowInstanceId));
            Files.createDirectories(dirPath);
            Path targetPath = dirPath.resolve(storedName);

            // 保存文件
            file.transferTo(targetPath.toFile());

            // 获取当前登录用户信息
            String uploaderId = null;
            String uploaderName = null;
            try {
                Object loginId = StpUtil.getLoginIdDefaultNull();
                if (loginId != null) {
                    uploaderId = String.valueOf(loginId);
                    uploaderName = (String) StpUtil.getSession().get("userName");
                }
            } catch (Exception ex) {
                log.warn("获取上传者信息失败", ex);
            }

            // 保存记录
            FlowAttachment attachment = new FlowAttachment()
                    .setFlowInstanceId(flowInstanceId)
                    .setFlowTaskId(flowTaskId)
                    .setFileName(originalName)
                    .setFileType(file.getContentType())
                    .setFileSize(file.getSize())
                    .setFilePath(targetPath.toString())
                    .setUploaderId(uploaderId)
                    .setUploaderName(uploaderName)
                    .setRemark(remark)
                    .setDownloadCount(0)
                    .setDeleted(0);

            save(attachment);
            log.info("附件上传成功: id={}, fileName={}, flowInstanceId={}",
                    attachment.getId(), originalName, flowInstanceId);
            return attachment;

        } catch (IOException e) {
            log.error("附件上传失败", e);
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new BusinessException("500", "附件上传失败，请稍后重试");
        }
    }

    @Override
    public byte[] download(Long attachmentId) {
        FlowAttachment attachment = getById(attachmentId);
        if (attachment == null) {
            throw new BusinessException("404", "附件不存在");
        }

        try {
            Path filePath = Paths.get(attachment.getFilePath());
            if (!Files.exists(filePath)) {
                throw new BusinessException("400", "附件文件已丢失");
            }

            // 更新下载次数
            attachment.setDownloadCount(attachment.getDownloadCount() + 1);
            updateById(attachment);

            return Files.readAllBytes(filePath);
        } catch (IOException e) {
            log.error("附件下载失败: attachmentId={}", attachmentId, e);
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new BusinessException("500", "附件下载失败，请稍后重试");
        }
    }

    @Override
    public List<FlowAttachment> listByInstanceId(Long flowInstanceId) {
        return list(new LambdaQueryWrapper<FlowAttachment>()
                .eq(FlowAttachment::getFlowInstanceId, flowInstanceId)
                .orderByDesc(FlowAttachment::getCreateTime));
    }

    @Override
    public List<FlowAttachment> listByTaskId(Long flowTaskId) {
        return list(new LambdaQueryWrapper<FlowAttachment>()
                .eq(FlowAttachment::getFlowTaskId, flowTaskId)
                .orderByDesc(FlowAttachment::getCreateTime));
    }

    @Override
    public void remove(Long attachmentId) {
        FlowAttachment attachment = getById(attachmentId);
        if (attachment == null) {
            throw new BusinessException("404", "附件不存在");
        }

        // 删除物理文件
        try {
            Path filePath = Paths.get(attachment.getFilePath());
            Files.deleteIfExists(filePath);
        } catch (IOException e) {
            log.warn("删除附件物理文件失败: {}", attachment.getFilePath(), e);
        }

        // 逻辑删除记录
        removeById(attachmentId);
        log.info("附件删除成功: id={}, fileName={}", attachmentId, attachment.getFileName());
    }
}