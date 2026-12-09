package com.cqcnihao.bigx.web.common.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cqcnihao.bigx.common.dto.PageDTO;
import com.cqcnihao.bigx.core.exception.BusinessException;
import com.cqcnihao.bigx.web.common.dto.FileInitDTO;
import com.cqcnihao.bigx.web.common.entity.FileUploadChunk;
import com.cqcnihao.bigx.web.common.entity.FileUploadTask;
import com.cqcnihao.bigx.web.common.mapper.FileUploadChunkMapper;
import com.cqcnihao.bigx.web.common.mapper.FileUploadTaskMapper;
import com.cqcnihao.bigx.web.common.service.FileUploadService;
import com.cqcnihao.bigx.web.common.vo.FileUploadVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.DigestUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * 文件分片上传实现。
 *
 * <p>目录布局：{@code uploads/.chunks/{uploadId}/{index}.part}（临时分片） →
 * {@code uploads/yyyy/MM/dd/{uuid}_{safeName}}（最终文件）。</p>
 *
 * <p>uploadId 由服务端生成（UUID），客户端回传时强校验格式防路径穿越；
 * 所有操作均校验 {@code create_by == userId}，杜绝登录用户越权访问他人文件。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FileUploadServiceImpl implements FileUploadService {

    private static final DateTimeFormatter DATE_DIR = DateTimeFormatter.ofPattern("yyyy/MM/dd");

    private final FileUploadTaskMapper taskMapper;
    private final FileUploadChunkMapper chunkMapper;

    @Value("${file.upload.path:./uploads/}")
    private String uploadPath;

    @Override
    public FileUploadVO init(FileInitDTO dto, Long userId, String userName) {
        String safeName = safeFileName(dto.getFileName());
        String md5 = dto.getMd5().toLowerCase(Locale.ROOT);
        int totalChunks = (int) ((dto.getFileSize() + dto.getChunkSize() - 1) / dto.getChunkSize());

        // 秒传：仅复用「本人」已完成的同 MD5 + 同大小文件（防止跨用户拿到他人文件 URL）
        FileUploadTask finished = taskMapper.selectOne(Wrappers.<FileUploadTask>lambdaQuery()
                .eq(FileUploadTask::getCreateBy, userId)
                .eq(FileUploadTask::getFileMd5, md5)
                .eq(FileUploadTask::getFileSize, dto.getFileSize())
                .eq(FileUploadTask::getStatus, 2)
                .orderByDesc(FileUploadTask::getId)
                .last("LIMIT 1"));
        if (finished != null && StringUtils.hasText(finished.getAccessUrl())) {
            return vo(finished, List.of(), true);
        }

        // 断点续传：同样限定本人未完成的同 MD5 + 同大小 + 同名批次
        FileUploadTask pending = taskMapper.selectOne(Wrappers.<FileUploadTask>lambdaQuery()
                .eq(FileUploadTask::getCreateBy, userId)
                .eq(FileUploadTask::getFileMd5, md5)
                .eq(FileUploadTask::getFileSize, dto.getFileSize())
                .eq(FileUploadTask::getFileName, safeName)
                .eq(FileUploadTask::getStatus, 0)
                .orderByDesc(FileUploadTask::getId)
                .last("LIMIT 1"));
        if (pending != null) {
            return vo(pending, uploadedIndexes(pending.getUploadId()), false);
        }

        FileUploadTask task = new FileUploadTask();
        task.setUploadId(UUID.randomUUID().toString());
        task.setFileName(safeName);
        task.setFileSize(dto.getFileSize());
        task.setChunkSize(dto.getChunkSize());
        task.setTotalChunks(totalChunks);
        task.setUploadedChunks(0);
        task.setFileMd5(md5);
        task.setStatus(0);
        task.setCreateBy(userId);
        task.setCreateByName(userName);
        task.setCreateTime(LocalDateTime.now());
        task.setUpdateTime(LocalDateTime.now());
        task.setDeleted(0);
        taskMapper.insert(task);
        return vo(task, List.of(), false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FileUploadVO uploadChunk(Long userId, String uploadId, Integer chunkIndex, MultipartFile file) {
        FileUploadTask task = requireTask(uploadId, userId);
        if (task.getStatus() != 0) {
            throw new BusinessException("400", "上传批次已结束，无法继续上传分片");
        }
        if (chunkIndex < 0 || chunkIndex >= task.getTotalChunks()) {
            throw new BusinessException("400", "分片序号超出范围: " + chunkIndex);
        }
        if (file == null || file.isEmpty()) {
            throw new BusinessException("400", "分片文件不能为空");
        }
        // 最后一片允许小于 chunkSize，其它片必须严格等于（防止错位合并）
        long expected = (chunkIndex == task.getTotalChunks() - 1)
                ? task.getFileSize() - (long) chunkIndex * task.getChunkSize()
                : task.getChunkSize();
        if (file.getSize() != expected) {
            throw new BusinessException("400", "分片大小不符: index=" + chunkIndex
                    + " expected=" + expected + " actual=" + file.getSize());
        }

        try {
            Path chunkDir = chunkDir(uploadId);
            Files.createDirectories(chunkDir);
            Path chunkPath = chunkDir.resolve(chunkIndex + ".part");
            file.transferTo(chunkPath);

            FileUploadChunk existing = chunkMapper.selectOne(Wrappers.<FileUploadChunk>lambdaQuery()
                    .eq(FileUploadChunk::getUploadId, uploadId)
                    .eq(FileUploadChunk::getChunkIndex, chunkIndex)
                    .last("LIMIT 1"));
            if (existing == null) {
                FileUploadChunk chunk = new FileUploadChunk();
                chunk.setUploadId(uploadId);
                chunk.setChunkIndex(chunkIndex);
                chunk.setChunkSize(file.getSize());
                chunk.setChunkMd5(DigestUtils.md5DigestAsHex(file.getBytes()));
                chunk.setChunkPath(chunkPath.toString());
                chunk.setCreateTime(LocalDateTime.now());
                chunk.setDeleted(0);
                chunkMapper.insert(chunk);
            } else {
                existing.setChunkSize(file.getSize());
                existing.setChunkPath(chunkPath.toString());
                existing.setDeleted(0);
                chunkMapper.updateById(existing);
            }

            Long count = chunkMapper.selectCount(Wrappers.<FileUploadChunk>lambdaQuery()
                    .eq(FileUploadChunk::getUploadId, uploadId)
                    .eq(FileUploadChunk::getDeleted, 0));
            task.setUploadedChunks(count.intValue());
            task.setUpdateTime(LocalDateTime.now());
            taskMapper.updateById(task);
        } catch (IOException e) {
            throw new BusinessException("500", "分片写入失败: " + e.getMessage());
        }
        return vo(task, uploadedIndexes(uploadId), false);
    }

    @Override
    public FileUploadVO complete(Long userId, String uploadId) {
        FileUploadTask task = requireTask(uploadId, userId);
        if (task.getStatus() == 2) {
            return vo(task, uploadedIndexes(uploadId), true);
        }
        if (task.getStatus() != 0) {
            throw new BusinessException("400", "上传批次状态异常: " + task.getStatus());
        }
        List<Integer> uploaded = uploadedIndexes(uploadId);
        if (uploaded.size() != task.getTotalChunks()) {
            throw new BusinessException("400", "分片未齐全: " + uploaded.size() + "/" + task.getTotalChunks());
        }

        // 合并前先验磁盘：DB 有记录但 .part 文件被外部清理时，返回明确索引让前端只重传缺失片
        List<Integer> missing = new ArrayList<>();
        Path dir = chunkDir(uploadId);
        for (Integer index : uploaded) {
            if (!Files.exists(dir.resolve(index + ".part"))) {
                missing.add(index);
            }
        }
        if (!missing.isEmpty()) {
            throw new BusinessException("410", "分片文件已丢失，请重传索引: " + missing);
        }

        // 乐观锁抢占（替代 synchronized，兼容多实例部署）：仅一个请求能进入合并
        if (taskMapper.tryStartMerge(uploadId) != 1) {
            throw new BusinessException("409", "合并正在处理中，请稍后重试");
        }
        task.setStatus(1); // 合并中
        Path dateDir = Paths.get(uploadPath, LocalDate.now().format(DATE_DIR)).normalize();
        try {
            Files.createDirectories(dateDir);
            String savedName = task.getUploadId() + "_" + task.getFileName();
            Path target = dateDir.resolve(savedName);
            try (RandomAccessFile out = new RandomAccessFile(target.toFile(), "rw")) {
                out.setLength(0);
                for (int i = 0; i < task.getTotalChunks(); i++) {
                    out.write(Files.readAllBytes(dir.resolve(i + ".part")));
                }
            }
            if (Files.size(target) != task.getFileSize()) {
                Files.deleteIfExists(target);
                throw new IOException("合并后大小不符: " + Files.size(target) + " != " + task.getFileSize());
            }
            task.setStoragePath(target.toString());
            task.setAccessUrl("/upload/" + LocalDate.now().format(DATE_DIR) + "/" + savedName);
            task.setStatus(2);
            task.setUpdateTime(LocalDateTime.now());
            taskMapper.updateById(task);
            deleteRecursively(dir);
            log.info("[FileUpload] 合并完成: uploadId={} file={} size={}", uploadId, task.getFileName(), task.getFileSize());
        } catch (IOException e) {
            task.setStatus(3);
            task.setUpdateTime(LocalDateTime.now());
            taskMapper.updateById(task);
            throw new BusinessException("500", "分片合并失败: " + e.getMessage());
        }
        return vo(task, uploaded, true);
    }

    @Override
    public FileUploadVO status(Long userId, String uploadId) {
        FileUploadTask task = requireTask(uploadId, userId);
        return vo(task, uploadedIndexes(uploadId), task.getStatus() == 2);
    }

    @Override
    public IPage<FileUploadVO> page(Long userId, PageDTO pageDTO) {
        Page<FileUploadTask> page = new Page<>(pageDTO.safeCurrent(), pageDTO.safeSize());
        IPage<FileUploadTask> entities = taskMapper.selectPage(page, Wrappers.<FileUploadTask>lambdaQuery()
                .eq(FileUploadTask::getCreateBy, userId)
                .eq(FileUploadTask::getStatus, 2)
                .like(StringUtils.hasText(pageDTO.getKeyword()), FileUploadTask::getFileName, pageDTO.getKeyword())
                .orderByDesc(FileUploadTask::getId));
        return entities.convert(task -> vo(task, List.of(), true));
    }

    @Override
    public Path resolveStoragePath(Long userId, String uploadId) {
        FileUploadTask task = requireTask(uploadId, userId);
        if (task.getStatus() != 2 || !StringUtils.hasText(task.getStoragePath())) {
            return null;
        }
        return Paths.get(task.getStoragePath()).normalize();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long userId, String uploadId) {
        FileUploadTask task = requireTask(uploadId, userId);
        // @TableLogic 字段不会被 updateById 写入 SET，必须显式 lambdaUpdate().set 才能落 deleted=1
        taskMapper.update(null, Wrappers.<FileUploadTask>lambdaUpdate()
                .eq(FileUploadTask::getId, task.getId())
                .set(FileUploadTask::getDeleted, 1)
                .set(FileUploadTask::getUpdateTime, LocalDateTime.now()));
        chunkMapper.update(new FileUploadChunk(), Wrappers.<FileUploadChunk>lambdaUpdate()
                .eq(FileUploadChunk::getUploadId, uploadId)
                .set(FileUploadChunk::getDeleted, 1));
        // 磁盘清理失败不阻断数据库逻辑删除（文件可后续由运维任务兜底清理）
        if (StringUtils.hasText(task.getStoragePath())) {
            try {
                Files.deleteIfExists(Paths.get(task.getStoragePath()).normalize());
            } catch (IOException e) {
                log.warn("[FileUpload] 删除文件失败: path={} msg={}", task.getStoragePath(), e.getMessage());
            }
        }
        deleteRecursively(chunkDir(uploadId));
    }

    /** uploadId 格式强校验（UUID）+ 归属校验——防路径穿越与越权访问 */
    private FileUploadTask requireTask(String uploadId, Long userId) {
        if (!StringUtils.hasText(uploadId)) {
            throw new BusinessException("400", "uploadId 不能为空");
        }
        try {
            UUID.fromString(uploadId);
        } catch (IllegalArgumentException e) {
            throw new BusinessException("400", "uploadId 格式非法");
        }
        FileUploadTask task = taskMapper.selectOne(Wrappers.<FileUploadTask>lambdaQuery()
                .eq(FileUploadTask::getUploadId, uploadId)
                .last("LIMIT 1"));
        if (task == null) {
            throw new BusinessException("404", "上传任务不存在");
        }
        if (!userId.equals(task.getCreateBy())) {
            throw new BusinessException("403", "无权访问该上传任务");
        }
        return task;
    }

    private List<Integer> uploadedIndexes(String uploadId) {
        return chunkMapper.selectList(Wrappers.<FileUploadChunk>lambdaQuery()
                        .select(FileUploadChunk::getChunkIndex)
                        .eq(FileUploadChunk::getUploadId, uploadId)
                        .eq(FileUploadChunk::getDeleted, 0)
                        .orderByAsc(FileUploadChunk::getChunkIndex))
                .stream().map(FileUploadChunk::getChunkIndex).toList();
    }

    private Path chunkDir(String uploadId) {
        return Paths.get(uploadPath, ".chunks", uploadId).normalize();
    }

    /** 文件名清洗：去路径分隔符和控制字符，防目录穿越与非法文件名 */
    private String safeFileName(String raw) {
        String name = raw.replace('\\', '_').replace('/', '_')
                .replaceAll("[\\x00-\\x1f<>:\"|?*]", "_").trim();
        name = StringUtils.hasText(name) ? name : "unnamed";
        return name.length() > 150 ? name.substring(name.length() - 150) : name;
    }

    private void deleteRecursively(Path dir) {
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
            });
        } catch (IOException ignored) {
        }
    }

    private FileUploadVO vo(FileUploadTask task, List<Integer> uploaded, boolean completed) {
        FileUploadVO vo = new FileUploadVO();
        vo.setUploadId(task.getUploadId());
        vo.setFileName(task.getFileName());
        vo.setFileSize(task.getFileSize());
        vo.setChunkSize(task.getChunkSize());
        vo.setTotalChunks(task.getTotalChunks());
        vo.setUploadedChunks(uploaded);
        vo.setCompleted(completed);
        vo.setAccessUrl(task.getAccessUrl());
        vo.setStatus(task.getStatus());
        vo.setCreateTime(task.getCreateTime());
        return vo;
    }
}
