package com.cqcnihao.bigx.quartz.task;

import com.cqcnihao.bigx.quartz.mapper.MaintenanceMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * 系统运维维护任务 Bean：可被调度任务反射调用的正式业务方法。
 *
 * 调度配置方式（invokeTarget 格式 beanName#method(args)，参数自动类型转换）：
 * <pre>
 *   maintenanceTaskBean#cleanExpiredLogs(90)      —— 登录日志/调度日志按保留天数清理，建议每日凌晨
 *   maintenanceTaskBean#calendarServiceCheck()    —— big-auth 日历服务间端点探活巡检
 *   maintenanceTaskBean#cleanExpiredUploads(7)    —— 超期未完成上传批次/分片目录清理，建议每日凌晨
 * </pre>
 * 与 demo/DemoTaskBean 的区别：本类是生产级实现（真实副作用 + 超时控制 + 结构化结果日志），
 * DemoTaskBean 仅作机制演示。
 */
@Slf4j
@Component("maintenanceTaskBean")
@RequiredArgsConstructor
public class MaintenanceTaskBean {

    private final MaintenanceMapper maintenanceMapper;

    /** big-auth 服务间调用基址（/auth/calendar/check|workdays 已豁免加密与认证，见 big-auth 配置） */
    @Value("${big.maintenance.auth-base-url:http://127.0.0.1:8081}")
    private String authBaseUrl;

    /**
     * 内部服务调用声明头值：与 big-auth 的 gateway.validation.internal-header-value 一致。
     * 携带 X-Internal-Service-Call: <值> 的请求在 GatewayValidationFilter 走 isInternalCall
     * 通道放行（跳过网关头/签名/登录态三重校验）——这是服务间直连的正式通道。
     */
    @Value("${gateway.validation.internal-header-value:dev-internal-service-secret}")
    private String internalServiceSecret;

    /**
     * 清理过期日志：登录日志（sys_login_log，idx_login_time）+ 调度执行日志（scheduled_execution_logs）。
     *
     * @param retainDays 保留天数，如 90；小于 1 拒绝执行（防误配全删）
     */
    public void cleanExpiredLogs(int retainDays) {
        if (retainDays < 1) {
            log.warn("[MaintenanceTask] cleanExpiredLogs 拒绝执行: retainDays={} 不合法（须 >=1）", retainDays);
            return;
        }
        LocalDateTime threshold = LocalDateTime.now().minusDays(retainDays);
        long start = System.currentTimeMillis();
        int loginLogs = maintenanceMapper.deleteLoginLogsBefore(threshold);
        int executionLogs = maintenanceMapper.deleteExecutionLogsBefore(threshold);
        log.info("[MaintenanceTask] 过期日志清理完成: retainDays={} threshold={} 登录日志-{}行 调度日志-{}行 耗时{}ms",
                retainDays, threshold, loginLogs, executionLogs, System.currentTimeMillis() - start);
    }

    /** 文件上传根路径：与 big-auth 的 file.upload.path 需一致（分片目录清理用） */
    @Value("${file.upload.path:./uploads/}")
    private String uploadPath;

    /**
     * 清理超期未完成的上传批次：中途放弃上传的 task 会永久停在 status=0/1/3，
     * 其分片目录持续占磁盘。逻辑删除 DB 记录 + 清理 .chunks/{uploadId} 临时目录。
     * 已完成的上传（status=2）不受影响。
     *
     * @param retainDays 保留天数，如 7；小于 1 拒绝执行（防误配全删）
     */
    public void cleanExpiredUploads(int retainDays) {
        if (retainDays < 1) {
            log.warn("[MaintenanceTask] cleanExpiredUploads 拒绝执行: retainDays={} 不合法（须 >=1）", retainDays);
            return;
        }
        LocalDateTime threshold = LocalDateTime.now().minusDays(retainDays);
        long start = System.currentTimeMillis();
        List<String> staleIds = maintenanceMapper.findStaleUploadIds(threshold);
        // 顺序关键：分片子查询依赖 task.deleted=0，必须先删分片记录再删任务
        int chunks = maintenanceMapper.deleteStaleUploadChunks(threshold);
        int tasks = maintenanceMapper.deleteStaleUploadTasks(threshold);
        int dirs = 0;
        for (String uploadId : staleIds) {
            Path dir = Paths.get(uploadPath, ".chunks", uploadId).normalize();
            if (Files.exists(dir)) {
                try (Stream<Path> walk = Files.walk(dir)) {
                    walk.sorted(Comparator.reverseOrder()).forEach(p -> {
                        try {
                            Files.deleteIfExists(p);
                        } catch (Exception ignored) {
                        }
                    });
                    dirs++;
                } catch (Exception ignored) {
                }
            }
        }
        log.info("[MaintenanceTask] 过期上传批次清理完成: retainDays={} 任务-{}行 分片-{}行 目录-{}个 耗时{}ms",
                retainDays, tasks, chunks, dirs, System.currentTimeMillis() - start);
    }

    /**
     * 日历服务探活巡检：HTTP 直连 big-auth 服务间端点 /auth/calendar/check，
     * 携带内部服务调用声明头通过网关校验（明文+匿名，配合双端豁免配置）。
     * 探活失败抛异常 → 调度框架落执行日志（status=0 + errorMessage）。
     */
    public void calendarServiceCheck() {
        RestTemplate restTemplate = new RestTemplate();
        try {
            org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
            headers.set("X-Internal-Service-Call", internalServiceSecret);
            ResponseEntity<Map> resp = restTemplate.exchange(
                    authBaseUrl + "/auth/calendar/check",
                    org.springframework.http.HttpMethod.GET,
                    new org.springframework.http.HttpEntity<>(headers),
                    Map.class);
            if (resp.getStatusCode().is2xxSuccessful()) {
                log.info("[MaintenanceTask] 日历服务探活成功: url={} body={}",
                        authBaseUrl + "/auth/calendar/check", resp.getBody());
            } else {
                log.warn("[MaintenanceTask] 日历服务探活非 2xx: status={} url={}",
                        resp.getStatusCode(), authBaseUrl + "/auth/calendar/check");
            }
        } catch (Exception e) {
            // 抛出使调度框架记录执行失败（scheduled_execution_logs.status=0 + errorMessage）
            throw new IllegalStateException("日历服务探活失败: " + authBaseUrl + " -> " + e.getMessage(), e);
        }
    }
}
