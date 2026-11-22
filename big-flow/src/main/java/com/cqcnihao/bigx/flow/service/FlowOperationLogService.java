package com.cqcnihao.bigx.flow.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.repository.IRepository;
import com.cqcnihao.bigx.flow.entity.FlowOperationLog;

/**
 * 流程操作日志服务接口
 *
 * @author bigweb
 */
public interface FlowOperationLogService extends IRepository<FlowOperationLog> {

    /**
     * 分页查询操作日志
     *
     * @param pageNum    页码
     * @param pageSize   每页大小
     * @param module     模块（可选）
     * @param type       操作类型（可选）
     * @param status     状态（可选）
     * @return 分页结果
     */
    IPage<FlowOperationLog> pageLogs(int pageNum, int pageSize, String module, String type, String status);

    /**
     * 清理指定天数之前的操作日志
     *
     * @param beforeDays 清理多少天之前的日志
     * @return 删除的记录数
     */
    int cleanOldLogs(int beforeDays);

    /**
     * 获取操作日志统计
     *
     * @param startDate 开始日期
     * @param endDate 结束日期
     * @return 统计数据
     */
    java.util.Map<String, Object> getStats(String startDate, String endDate);

    /**
     * 导出操作日志
     *
     * @param format 导出格式（excel/csv）
     * @param module 模块
     * @param startDate 开始日期
     * @param endDate 结束日期
     * @return 文件路径
     */
    String exportLogs(String format, String module, String startDate, String endDate);

    /**
     * 获取图表数据
     *
     * @param type 图表类型（daily/weekly/monthly/byModule/byUser）
     * @param startDate 开始日期
     * @param endDate 结束日期
     * @return 图表数据
     */
    java.util.Map<String, Object> getChartData(String type, String startDate, String endDate);
}
