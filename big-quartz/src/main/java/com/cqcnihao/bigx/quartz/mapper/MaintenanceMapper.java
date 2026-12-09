package com.cqcnihao.bigx.quartz.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 系统运维清理 Mapper（MaintenanceTaskBean 专用）。
 * 说明：yml 中 quartz/auth 双数据源当前指向同一 cqc_db，sys_login_log、
 * scheduled_execution_logs、file_upload_task/chunk 同库，无需跨数据源路由即可清理；
 * 未来分库时再为 login_log / file_upload 清理引入 @DS("auth") 路由。
 */
@Mapper
public interface MaintenanceMapper {

    /** 清理过期登录日志（走 idx_login_time 索引），返回删除行数 */
    @Delete("DELETE FROM sys_login_log WHERE login_time < #{threshold}")
    int deleteLoginLogsBefore(@Param("threshold") LocalDateTime threshold);

    /** 清理过期调度执行日志（表名复数，见 ScheduledExecutionLog @TableName），返回删除行数 */
    @Delete("DELETE FROM scheduled_execution_logs WHERE start_time < #{threshold}")
    int deleteExecutionLogsBefore(@Param("threshold") LocalDateTime threshold);

    /** 查询超期未完成的上传批次号（0-上传中 1-合并中 3-失败），供清理磁盘分片目录 */
    @Select("SELECT upload_id FROM file_upload_task WHERE status IN (0,1,3) AND deleted = 0 AND create_time < #{threshold}")
    List<String> findStaleUploadIds(@Param("threshold") LocalDateTime threshold);

    /** 逻辑删除超期未完成的上传任务 */
    @Update("UPDATE file_upload_task SET deleted = 1, update_time = NOW() " +
            "WHERE status IN (0,1,3) AND deleted = 0 AND create_time < #{threshold}")
    int deleteStaleUploadTasks(@Param("threshold") LocalDateTime threshold);

    /** 同步逻辑删除对应分片记录（upload_id 来源均为服务端 UUID，无注入面） */
    @Update("UPDATE file_upload_chunk SET deleted = 1 " +
            "WHERE upload_id IN (SELECT upload_id FROM file_upload_task " +
            "WHERE status IN (0,1,3) AND deleted = 0 AND create_time < #{threshold})")
    int deleteStaleUploadChunks(@Param("threshold") LocalDateTime threshold);
}
