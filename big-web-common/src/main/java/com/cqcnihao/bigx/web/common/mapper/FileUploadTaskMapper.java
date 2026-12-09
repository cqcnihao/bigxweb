package com.cqcnihao.bigx.web.common.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.cqcnihao.bigx.web.common.entity.FileUploadTask;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface FileUploadTaskMapper extends BaseMapper<FileUploadTask> {

    /**
     * 合并任务抢占（乐观锁）：仅当任务仍处于「上传中」(status=0) 时置为「合并中」(status=1)。
     * 返回 1 表示抢占成功，0 表示已被其它实例处理或状态变更——调用方须中止合并，避免重复落盘。
     * synchronized 只在单 JVM 有效，此 SQL 保证多实例部署下的互斥。
     */
    @Update("UPDATE file_upload_task SET status = 1, update_time = NOW() " +
            "WHERE upload_id = #{uploadId} AND status = 0 AND deleted = 0")
    int tryStartMerge(@Param("uploadId") String uploadId);
}
