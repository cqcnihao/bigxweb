package com.cqcnihao.bigx.flow.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmEncrypt;
import com.cqcnihao.bigx.web.common.controller.BaseController;
import com.cqcnihao.bigx.web.common.annotation.OperationLog;
import com.cqcnihao.bigx.flow.service.FlowConsistencyCheckService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * 数据一致性检查控制器
 * <p>
 * 提供 Flowable 引擎与本地表的数据一致性巡检结果查看和手动触发接口。
 *
 * @author bigweb
 */
@Slf4j
@RestController
@RequestMapping("/flow/consistency")
@Tag(name = "数据一致性检查", description = "Flowable 引擎与本地表数据一致性巡检")
@SmEncrypt
@RequiredArgsConstructor
@SaCheckLogin
public class FlowConsistencyController extends BaseController {
    private final FlowConsistencyCheckService consistencyCheckService;

    @PostMapping("/check")
    @Operation(summary = "手动触发一致性检查", description = "立即执行全量数据一致性巡检，返回检查结果")
    @SaCheckPermission("flow:consistency:check")
    @OperationLog(module = "一致性检查", operationType= "check", description = "手动触发数据一致性检查")
    public Result<Map<String, Object>> check() {
        log.info("手动触发数据一致性检查");
        Map<String, Object> result = consistencyCheckService.checkAll();
        return Result.success(result);
    }

    @PostMapping("/repair")
    @Operation(summary = "执行一致性修复", description = "自动修复 Flowable 与本地表之间的数据不一致（幽灵/僵尸实例和任务）")
    @SaCheckPermission("flow:consistency:check")
    @OperationLog(module = "一致性检查", operationType= "repair", description = "执行数据一致性修复")
    public Result<Map<String, Object>> repair() {
        log.info("执行数据一致性修复");
        Map<String, Object> result = consistencyCheckService.repairAll();
        return Result.success(result);
    }
}
