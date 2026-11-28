package com.cqcnihao.bigx.flow.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.repository.AbstractRepository;
import com.cqcnihao.bigx.flow.entity.FlowOperationLog;
import com.cqcnihao.bigx.flow.mapper.FlowOperationLogMapper;
import com.cqcnihao.bigx.flow.service.FlowOperationLogService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 流程操作日志服务实现
 *
 * @author bigweb
 */
@Slf4j
@Service
public class FlowOperationLogServiceImpl
        extends AbstractRepository<FlowOperationLogMapper, FlowOperationLog>
        implements FlowOperationLogService {
    private final FlowOperationLogMapper baseMapper;

    public FlowOperationLogServiceImpl(FlowOperationLogMapper baseMapper) {
        this.baseMapper = baseMapper;
    }

    @Override
    public FlowOperationLogMapper getBaseMapper() {
        return baseMapper;
    }

    @Override
    public boolean saveBatch(java.util.Collection<FlowOperationLog> entityList, int batchSize) {
        entityList.forEach(this::save);
        return true;
    }

    @Override
    public boolean saveOrUpdateBatch(java.util.Collection<FlowOperationLog> entityList, int batchSize) {
        entityList.forEach(this::saveOrUpdate);
        return true;
    }

    @Override
    public boolean updateBatchById(java.util.Collection<FlowOperationLog> entityList, int batchSize) {
        entityList.forEach(this::updateById);
        return true;
    }

    /** 日志保留天数，默认 90 天 */
    @Value("${flow.operation-log.retain-days:90}")
    private int retainDays;

    private static final int MAX_PAGE_SIZE = 200;
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter FILE_DT_FMT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

    @Override
    public IPage<FlowOperationLog> pageLogs(int current, int size, String module, String type, String status) {
        size = Math.min(size, MAX_PAGE_SIZE);
        LambdaQueryWrapper<FlowOperationLog> wrapper = new LambdaQueryWrapper<>();
        if (module != null && !module.isBlank()) {
            wrapper.eq(FlowOperationLog::getModule, module);
        }
        if (type != null && !type.isBlank()) {
            wrapper.eq(FlowOperationLog::getType, type);
        }
        if (status != null && !status.isBlank()) {
            wrapper.eq(FlowOperationLog::getStatus, status);
        }
        wrapper.orderByDesc(FlowOperationLog::getOperateTime);
        return page(new Page<>(current, size), wrapper);
    }

    /**
     * 每天凌晨 3 点自动清理过期操作日志
     */
    @Scheduled(cron = "0 0 3 * * ?")
    public void scheduledClean() {
        log.info("开始定时清理操作日志（保留 {} 天）...", retainDays);
        int count = cleanOldLogs(retainDays);
        log.info("定时清理操作日志完成，删除 {} 条", count);
    }

    @Override
    public int cleanOldLogs(int beforeDays) {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(beforeDays);
        LambdaQueryWrapper<FlowOperationLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.lt(FlowOperationLog::getCreateTime, cutoff);
        int count = baseMapper.delete(wrapper);
        log.info("清理操作日志: beforeDays={}, cutoff={}, deleted={}", beforeDays, cutoff, count);
        return count;
    }

    @Override
    public java.util.Map<String, Object> getStats(String startDate, String endDate) {
        java.util.Map<String, Object> stats = new java.util.LinkedHashMap<>();
        
        // 按模块统计
        LambdaQueryWrapper<FlowOperationLog> moduleWrapper = new LambdaQueryWrapper<>();
        if (startDate != null && !startDate.isEmpty()) {
            moduleWrapper.ge(FlowOperationLog::getOperateTime, startDate);
        }
        if (endDate != null && !endDate.isEmpty()) {
            moduleWrapper.le(FlowOperationLog::getOperateTime, endDate);
        }
        
        long totalCount = count(moduleWrapper);
        stats.put("totalCount", totalCount);
        
        // 按状态统计
        LambdaQueryWrapper<FlowOperationLog> successWrapper = new LambdaQueryWrapper<>();
        successWrapper.eq(FlowOperationLog::getStatus, "success");
        if (startDate != null) successWrapper.ge(FlowOperationLog::getOperateTime, startDate);
        if (endDate != null) successWrapper.le(FlowOperationLog::getOperateTime, endDate);
        long successCount = count(successWrapper);
        
        stats.put("successCount", successCount);
        stats.put("failCount", totalCount - successCount);
        stats.put("successRate", totalCount > 0 ? String.format("%.2f%%", (double)successCount/totalCount*100) : "0%");
        
        log.info("查询操作日志统计: total={}, success={}", totalCount, successCount);
        return stats;
    }

    /** 附件/导出存储根目录 */
    @Value("${flow.storage.attachment-path:./data/flow/attachments}")
    private String attachmentPath;

    @Override
    public String exportLogs(String format, String module, String startDate, String endDate) {
        LocalDateTime start = parseStart(startDate);
        LocalDateTime end = parseEnd(endDate);

        LambdaQueryWrapper<FlowOperationLog> wrapper = new LambdaQueryWrapper<>();
        if (module != null && !module.isBlank()) {
            wrapper.eq(FlowOperationLog::getModule, module);
        }
        if (start != null) wrapper.ge(FlowOperationLog::getOperateTime, start);
        if (end != null) wrapper.le(FlowOperationLog::getOperateTime, end);
        // 增加 id 作为兜底排序键，避免 operateTime 相同时分页游标出现重复/漏行
        wrapper.orderByDesc(FlowOperationLog::getOperateTime, FlowOperationLog::getId);

        String timestamp = LocalDateTime.now().format(FILE_DT_FMT);
        String fileName = "operation_log_" + timestamp + ".csv";

        try {
            Path exportDir = Paths.get(attachmentPath, "exports");
            Files.createDirectories(exportDir);
            Path filePath = exportDir.resolve(fileName);

            long exported = 0;
            try (BufferedWriter writer = Files.newBufferedWriter(filePath, StandardCharsets.UTF_8)) {
                // BOM for Excel 兼容
                writer.write('\uFEFF');
                writer.write("操作人ID,操作人名称,模块,操作类型,描述,请求URI,状态,耗时(毫秒),操作时间");
                writer.newLine();

                // P1-5：分页游标分批导出，替代原 last("LIMIT 10000") 一次性拉取到内存
                final int batchSize = 1000;
                long pageNo = 1;
                while (true) {
                    Page<FlowOperationLog> page = page(new Page<>(pageNo, batchSize, false), wrapper);
                    List<FlowOperationLog> batch = page.getRecords();
                    if (batch.isEmpty()) {
                        break;
                    }
                    for (FlowOperationLog logEntry : batch) {
                        writer.write(String.format("\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",\"%s\",%d,%s",
                                esc(logEntry.getOperatorId()),
                                esc(logEntry.getOperatorName()),
                                esc(logEntry.getModule()),
                                esc(logEntry.getType()),
                                esc(logEntry.getDescription()),
                                esc(logEntry.getRequestUri()),
                                esc(logEntry.getStatus()),
                                logEntry.getDuration() != null ? logEntry.getDuration() : 0L,
                                logEntry.getOperateTime() != null ? logEntry.getOperateTime().toString() : ""));
                        writer.newLine();
                    }
                    exported += batch.size();
                    if (batch.size() < batchSize) {
                        break;
                    }
                    pageNo++;
                }
            }
            log.info("导出操作日志成功: format={}, module={}, records={}, file={}",
                    format, module, exported, filePath.toAbsolutePath());
            return filePath.toAbsolutePath().toString();
        } catch (IOException e) {
            log.error("导出操作日志失败", e);
            // S11：内部异常细节只进日志，客户端返回固定业务文案
            throw new RuntimeException("导出操作日志失败，请稍后重试", e);
        }
    }

    private static String esc(String s) {
        return s != null ? s.replace("\"", "\"\"") : "";
    }

    @Override
    public Map<String, Object> getChartData(String type, String startDate, String endDate) {
        Map<String, Object> chartData = new LinkedHashMap<>();
        LocalDateTime start = parseStart(startDate);
        LocalDateTime end = parseEnd(endDate);

        switch (type.toLowerCase()) {
            case "daily": {
                // 按天统计（最近 7 天真实操作日志数）
                if (start == null) start = LocalDateTime.now().minusDays(6).withHour(0).withMinute(0).withSecond(0).withNano(0);
                if (end == null) end = LocalDateTime.now();

                LambdaQueryWrapper<FlowOperationLog> wrapper = new LambdaQueryWrapper<>();
                wrapper.ge(FlowOperationLog::getOperateTime, start)
                       .le(FlowOperationLog::getOperateTime, end)
                       .orderByAsc(FlowOperationLog::getOperateTime);
                List<FlowOperationLog> logs = list(wrapper);

                Map<LocalDate, Long> grouped = logs.stream()
                        .filter(l -> l.getOperateTime() != null)
                        .collect(Collectors.groupingBy(
                                l -> l.getOperateTime().toLocalDate(),
                                LinkedHashMap::new, Collectors.counting()));

                LocalDate from = start.toLocalDate();
                LocalDate to = end.toLocalDate();
                List<String> labels = new ArrayList<>();
                List<Long> data = new ArrayList<>();
                for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
                    labels.add(d.format(DATE_FMT));
                    data.add(grouped.getOrDefault(d, 0L));
                }
                chartData.put("labels", labels.toArray(new String[0]));
                chartData.put("data", data.toArray(new Long[0]));
                break;
            }
            case "bymodule": {
                LambdaQueryWrapper<FlowOperationLog> wrapper = new LambdaQueryWrapper<>();
                if (start != null) wrapper.ge(FlowOperationLog::getOperateTime, start);
                if (end != null) wrapper.le(FlowOperationLog::getOperateTime, end);
                wrapper.isNotNull(FlowOperationLog::getModule);
                List<FlowOperationLog> logs = list(wrapper);

                Map<String, Long> grouped = logs.stream()
                        .filter(l -> l.getModule() != null)
                        .collect(Collectors.groupingBy(FlowOperationLog::getModule, LinkedHashMap::new, Collectors.counting()));

                chartData.put("labels", new ArrayList<>(grouped.keySet()).toArray(new String[0]));
                chartData.put("data", new ArrayList<>(grouped.values()).toArray(new Long[0]));
                break;
            }
            case "byuser": {
                LambdaQueryWrapper<FlowOperationLog> wrapper = new LambdaQueryWrapper<>();
                if (start != null) wrapper.ge(FlowOperationLog::getOperateTime, start);
                if (end != null) wrapper.le(FlowOperationLog::getOperateTime, end);
                wrapper.isNotNull(FlowOperationLog::getOperatorName);
                List<FlowOperationLog> logs = list(wrapper);

                Map<String, Long> grouped = logs.stream()
                        .filter(l -> l.getOperatorName() != null)
                        .collect(Collectors.groupingBy(FlowOperationLog::getOperatorName, LinkedHashMap::new, Collectors.counting()));

                // 按操作量降序取 Top 20
                Map<String, Long> sorted = grouped.entrySet().stream()
                        .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
                        .limit(20)
                        .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue,
                                (a, b) -> a, LinkedHashMap::new));

                chartData.put("labels", new ArrayList<>(sorted.keySet()).toArray(new String[0]));
                chartData.put("data", new ArrayList<>(sorted.values()).toArray(new Long[0]));
                break;
            }
            default:
                chartData.put("labels", new String[]{});
                chartData.put("data", new Long[]{});
        }

        log.info("查询日志可视化数据: type={}", type);
        return chartData;
    }

    /** 解析开始日期字符串，为空时返回 null */
    private LocalDateTime parseStart(String startDate) {
        if (startDate == null || startDate.isBlank()) return null;
        try {
            return LocalDate.parse(startDate, DATE_FMT).atStartOfDay();
        } catch (Exception e) {
            log.warn("解析 startDate 失败: {}", startDate);
            return null;
        }
    }

    /** 解析结束日期字符串，为空时返回当天 23:59:59 */
    private LocalDateTime parseEnd(String endDate) {
        if (endDate == null || endDate.isBlank()) return null;
        try {
            return LocalDate.parse(endDate, DATE_FMT).atTime(23, 59, 59);
        } catch (Exception e) {
            log.warn("解析 endDate 失败: {}", endDate);
            return null;
        }
    }
}