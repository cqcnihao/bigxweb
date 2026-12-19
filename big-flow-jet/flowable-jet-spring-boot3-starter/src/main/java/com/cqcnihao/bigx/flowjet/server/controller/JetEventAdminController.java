package com.cqcnihao.bigx.flowjet.server.controller;

import com.cqcnihao.bigx.flowjet.server.event.JetOutboxStore;
import com.cqcnihao.bigx.flowjet.server.support.JetResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 事件可查询、可补偿：列表 / 死信 / 重投。 */
@RestController
@RequestMapping("/flow-jet/events")
@ConditionalOnMissingBean(JetEventAdminController.class)
public class JetEventAdminController {

    private final JetOutboxStore store;

    public JetEventAdminController(JetOutboxStore store) { this.store = store; }

    @GetMapping
    public JetResponse<Object> list(@RequestParam(required = false) String status,
                                    @RequestParam(defaultValue = "100") int limit) {
        return JetResponse.ok(store.list(status, clamp(limit)));
    }

    @GetMapping("/dead-letters")
    public JetResponse<Object> deadLetters(@RequestParam(defaultValue = "100") int limit) {
        return JetResponse.ok(store.deadLetters(clamp(limit)));
    }

    /** LIMIT 必须是正整数：负值/0 直接拼进 SQL 会语法错误。 */
    private static int clamp(int limit) {
        return Math.max(1, Math.min(limit, 500));
    }

    @PostMapping("/{id}/retry")
    public JetResponse<Object> retry(@PathVariable long id) {
        int affected = store.retry(id);
        if (affected == 0) {
            return JetResponse.fail("409", "仅失败或死信事件可重投，或事件已被其他实例处理");
        }
        return JetResponse.ok(Map.of("affected", affected));
    }
}
