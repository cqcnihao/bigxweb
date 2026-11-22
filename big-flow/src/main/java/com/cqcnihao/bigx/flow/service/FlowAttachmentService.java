package com.cqcnihao.bigx.flow.service;

import com.baomidou.mybatisplus.extension.repository.IRepository;
import com.cqcnihao.bigx.flow.entity.FlowAttachment;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * 流程附件服务接口
 *
 * @author bigweb
 */
public interface FlowAttachmentService extends IRepository<FlowAttachment> {

    /**
     * 上传附件
     */
    FlowAttachment upload(MultipartFile file, Long flowInstanceId, Long flowTaskId, String remark);

    /**
     * 下载附件（返回字节数组）
     */
    byte[] download(Long attachmentId);

    /**
     * 查询流程实例的附件列表
     */
    List<FlowAttachment> listByInstanceId(Long flowInstanceId);

    /**
     * 查询任务的附件列表
     */
    List<FlowAttachment> listByTaskId(Long flowTaskId);

    /**
     * 删除附件
     */
    void remove(Long attachmentId);
}
