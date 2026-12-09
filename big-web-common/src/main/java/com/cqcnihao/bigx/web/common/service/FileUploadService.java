package com.cqcnihao.bigx.web.common.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.cqcnihao.bigx.common.dto.PageDTO;
import com.cqcnihao.bigx.web.common.dto.FileInitDTO;
import com.cqcnihao.bigx.web.common.vo.FileUploadVO;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件分片上传服务（本地磁盘存储 + DB 记录进度）。
 * 流程：init（秒传判定/续传批次复用）→ chunk（逐片上传）→ complete（合并落盘）。
 *
 * <p>所有查询/变更方法均要求 userId——服务端强校验文件归属，防止登录用户越权操作他人文件。</p>
 */
public interface FileUploadService {

    /** 初始化上传：秒传命中直接返回完成；未完成批次复用 uploadId 实现断点续传（均限定本人） */
    FileUploadVO init(FileInitDTO dto, Long userId, String userName);

    /** 上传单个分片（重复传同一片幂等覆盖） */
    FileUploadVO uploadChunk(Long userId, String uploadId, Integer chunkIndex, MultipartFile file);

    /** 合并分片为最终文件；校验分片齐全与文件大小一致 */
    FileUploadVO complete(Long userId, String uploadId);

    /** 查询上传进度（断点续传前端刷新页时用） */
    FileUploadVO status(Long userId, String uploadId);

    /** 分页查询本人已完成的文件 */
    IPage<FileUploadVO> page(Long userId, PageDTO pageDTO);

    /** 解析下载文件的服务端路径（内部使用，不经 VO 暴露磁盘路径给前端） */
    java.nio.file.Path resolveStoragePath(Long userId, String uploadId);

    /** 删除本人上传记录（逻辑删除 + 磁盘文件清理） */
    void delete(Long userId, String uploadId);
}
