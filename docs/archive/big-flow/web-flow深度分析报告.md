# web-flow 流程中心模块深度分析报告

> 分析范围：全部 50 个源文件（~5500 行代码）+ 173 行 SQL  
> 分析时间：2026-06-05  
> 模块版本：v2.0 | 端口：8094 | PID：62104

---

## 一、架构概览

### 1.1 模块定位

web-flow 是 Bigweb 项目的工作流管理模块，基于 **Flowable 7.0.1** 工作流引擎构建，提供完整的流程定义、流程实例、流程任务、审批管理能力。作为独立可部署的微服务模块，它同时依赖 `big-common`、`big-core`、`big-utils`、`big-web-common` 四个基础模块。

### 1.2 技术栈

| 技术 | 版本 | 用途 |
|------|------|------|
| **Java** | 21 | 开发语言 |
| **Spring Boot** | 3.5.2 | 基础框架 |
| **Flowable** | 7.0.1 | 工作流引擎（BPMN 2.0） |
| **MyBatis-Plus** | 3.5.16 | ORM + 分页 + 自动填充 |
| **MySQL** | 8.x | 持久化存储 |
| **Druid** | 1.2.20 | 数据库连接池 |
| **Sa-Token** | 1.42.0 | 认证授权（继承自 big-common） |
| **Spring Cache** | - | 缓存抽象层 |
| **p6spy** | - | SQL 监控日志 |

### 1.3 分层架构

```
┌─────────────────────────────────────────────────────────┐
│                    Controller 层 (9个)                    │
│  Definition │ Instance │ Task │ Category │ Statistics    │
│  Version │ Migration │ Form │ Mobile                     │
├─────────────────────────────────────────────────────────┤
│                  Service 接口层 (10个)                    │
│  +Approval  +TimeoutReminder                             │
├─────────────────────────────────────────────────────────┤
│                Service Impl 层 (10个)                    │
│  缓存策略 │ 事务管理 │ Flowable 引擎交互                  │
├─────────────────────────────────────────────────────────┤
│                   Mapper 层 (7个)                        │
│  全部继承 BaseMapper，无自定义 SQL                        │
├─────────────────────────────────────────────────────────┤
│              Entity (7) │ DTO (3) │ VO (2)               │
├─────────────────────────────────────────────────────────┤
│         MySQL flowable 库 │ Flowable Engine              │
└─────────────────────────────────────────────────────────┘
```

### 1.4 文件清单

| 类型 | 数量 | 文件 |
|------|------|------|
| Controller | 9 | FlowDefinitionController, FlowInstanceController, FlowTaskController, FlowCategoryController, FlowStatisticsController, FlowVersionController, FlowMigrationController, FlowFormDefinitionController, FlowMobileController |
| Service | 10 | FlowDefinitionService, FlowInstanceService, FlowTaskService, FlowApprovalService, FlowCategoryService, FlowStatisticsService, FlowVersionService, FlowMigrationService, FlowFormDefinitionService, FlowTimeoutReminderService |
| ServiceImpl | 10 | 对应上述 10 个 Service |
| Mapper | 7 | FlowDefinitionMapper, FlowInstanceMapper, FlowTaskMapper, FlowApprovalMapper, FlowCategoryMapper, FlowVersionMapper, FlowFormDefinitionMapper |
| Entity | 7 | FlowDefinition, FlowInstance, FlowTask, FlowApproval, FlowCategory, FlowVersion, FlowFormDefinition |
| DTO | 3 | StartProcessRequest, CompleteTaskRequest, TransferTaskRequest |
| VO | 2 | FlowStatisticsVO, ProcessDiagramVO |
| Config | 1 | MyBatisMetaObjectHandler |
| Application | 1 | WebFlowApplication（@EnableCaching + @EnableScheduling + @MapperScan） |

---

## 二、功能全景图

### 2.1 核心功能模块

```
流程中心 (web-flow)
├── 流程定义管理 ──── CRUD + 发布/停用/恢复 + BPMN上传 + 分页
├── 流程实例管理 ──── 启动/终止/挂起/恢复 + 分页 + 流程图可视化
├── 流程任务管理 ──── 待办/已办/可拾取 + 拾取/归还/完成/转办/委派 + 分页
├── 审批流程 ──────── 多级审批 + 会签 + 审批记录时间线
├── 流程分类管理 ──── CRUD + 启用/禁用 + 缓存
├── 流程统计监控 ──── 仪表板概览 + 分类统计 + 趋势分析 + 热门排行 + 工作量
├── 流程超时提醒 ──── 定时扫描(每小时) + 手动触发 + 即将超时预警
├── 流程版本管理 ──── 发布版本 + 回滚 + 版本比较
├── 流程迁移工具 ──── JSON导入导出 + 跨版本迁移 + 兼容性检查 + 批量分类 + 归档
├── 流程表单设计器 ── CRUD + 发布 + JSON Schema 动态表单
└── 移动端审批 ────── 一键同意/拒绝 + 批量同意 + 待办角标 + 流程详情时间线
```

### 2.2 API 端点统计

| 模块 | 端点数 | 关键端点 |
|------|--------|---------|
| 流程定义 | 10 | `/flow/definition/{id}/publish`, `/suspend`, `/resume`, `/upload` |
| 流程实例 | 10 | `/flow/instance/start`, `/{id}/terminate`, `/{id}/diagram` |
| 流程任务 | 11 | `/flow/task/{taskId}/claim`, `/complete`, `/transfer`, `/delegate` |
| 移动端 | 7 | `/flow/mobile/badge`, `/approve`, `/batch-approve` |
| 统计监控 | 9 | `/flow/statistics/dashboard`, `/timeout/scan` |
| 版本管理 | 6 | `/flow/version/publish/{id}`, `/{id}/rollback`, `/compare` |
| 迁移工具 | 6 | `/flow/migration/export`, `/import`, `/migrate` |
| 分类管理 | 6 | `/flow/category/{id}/status` |
| 表单设计器 | 7 | `/flow/form/{id}/publish`, `/by-definition/{id}` |
| **合计** | **72** | |

### 2.3 流程定义状态机

```
                    ┌─── 发布 ───┐
                    │             ↓
 [草稿 0] ──上传BPMN──→ [草稿 0] ──→ [已发布 1] ──停用──→ [已停用 2]
                                          ↑                    │
                                          └────── 恢复 ───────┘
```

### 2.4 任务审批流程

```
startProcess → syncTasks → [待办理 1] → claimTask → [已拾取 2] → completeTask → [已完成 0]
                                              │
                                              ├── transferTask → [已转办 3] → 新建 [已拾取 2]
                                              └── delegateTask → 委派记录
```

---

## 三、数据模型分析

### 3.1 表关系 ER 图

```
flow_category (1) ──category_code──→ (N) flow_definition (1) ──→ (N) flow_instance
                                          │                            │
                                          ├──→ (N) flow_version        ├──→ (N) flow_task
                                          │                            │         │
                                          └──→ (0..1) flow_form_def    │         └──→ (N) flow_approval
                                                                       │
                                                                       └──→ (归档/逻辑删除)
```

### 3.2 表结构与索引评估

#### flow_definition（流程定义表）

| 字段 | 类型 | 说明 |
|------|------|------|
| id | BIGINT PK | 主键自增 |
| flow_code | VARCHAR(100) UK | 流程编码（唯一） |
| flow_name | VARCHAR(200) | 流程名称 |
| category | VARCHAR(100) IDX | 流程分类 |
| status | TINYINT IDX | 0-草稿，1-已发布，2-已停用 |
| bpmn_file_path | VARCHAR(500) | BPMN文件路径 |
| process_definition_id | VARCHAR(100) | Flowable 流程定义ID |
| version | INT | 版本号（@Version 乐观锁） |
| deleted | TINYINT | 逻辑删除 |

**索引**：`uk_flow_code`, `idx_category`, `idx_status`, `idx_create_time` — **完备**

#### flow_instance（流程实例表）

| 字段 | 类型 | 说明 |
|------|------|------|
| id | BIGINT PK | 主键自增 |
| flow_definition_id | BIGINT IDX | 关联流程定义 |
| process_instance_id | VARCHAR(100) UK | Flowable 实例ID（唯一） |
| business_key | VARCHAR(200) IDX | 业务主键 |
| title | VARCHAR(200) | 流程标题 |
| start_user_id | BIGINT IDX | 发起人 |
| status | TINYINT IDX | 0-完成，1-进行中，2-挂起，3-终止 |
| duration | BIGINT | 耗时（毫秒） |

**索引**：`uk_process_instance_id`, `idx_flow_definition_id`, `idx_business_key`, `idx_start_user_id`, `idx_status`, `idx_create_time` — **完备**

#### flow_task（流程任务表）

| 字段 | 类型 | 说明 |
|------|------|------|
| id | BIGINT PK | 主键自增 |
| flow_instance_id | BIGINT IDX | 关联流程实例 |
| task_id | VARCHAR(100) UK | Flowable 任务ID |
| assignee | VARCHAR(100) IDX | 办理人 |
| candidate_users | TEXT | 候选用户（逗号分隔） |
| candidate_groups | TEXT | 候选组（逗号分隔） |
| status | TINYINT IDX | 0-完成，1-待办，2-已拾取，3-已转办 |

**索引**：`uk_task_id`, `idx_flow_instance_id`, `idx_assignee`, `idx_status`, `idx_create_time`

⚠️ **风险**：`uk_task_id` 唯一约束与转办逻辑冲突 — 转办时对同一 Flowable taskId 创建新记录会违反唯一约束。

#### flow_approval（审批记录表）

| 字段 | 类型 | 说明 |
|------|------|------|
| id | BIGINT PK | 主键自增 |
| flow_task_id | BIGINT IDX | 关联任务 |
| flow_instance_id | BIGINT IDX | 关联实例 |
| action | VARCHAR(50) | approve/reject/transfer/delegate |
| comment | TEXT | 审批意见 |
| attachment | TEXT | 附件路径 |
| approval_time | DATETIME IDX | 审批时间 |
| duration | BIGINT | 审批耗时 |

**索引**：`idx_flow_task_id`, `idx_flow_instance_id`, `idx_assignee`, `idx_approval_time` — **完备**

#### flow_category / flow_version / flow_form_definition

- `flow_category`：`uk_category_code` — **完备**
- `flow_version`：`idx_flow_definition_id`, `idx_version_no`, `idx_active` — ⚠️ 建议加 `uk_def_version(flow_definition_id, version_no)` 联合唯一索引
- `flow_form_definition`：`uk_form_code`, `idx_flow_definition_id`, `idx_status` — **完备**

### 3.3 Entity 注解规范

| 注解 | 应用 | 评价 |
|------|------|------|
| `@Data` + `@Accessors(chain=true)` | 全部 7 个 Entity | 链式调用，代码简洁 |
| `@TableId(type=IdType.AUTO)` | 全部 | MySQL 自增主键 |
| `@TableLogic` | 6 个 Entity（FlowApproval 除外） | 逻辑删除 |
| `@Version` | FlowDefinition, FlowFormDefinition | 乐观锁 |
| `@TableField(fill=FieldFill.INSERT)` | createTime, createBy | 自动填充 |
| `@TableField(fill=FieldFill.INSERT_UPDATE)` | updateTime, updateBy | 自动填充 |

---

## 四、代码质量深度分析

### 4.1 设计模式应用

| 模式 | 应用位置 | 评价 |
|------|---------|------|
| **Service 接口/实现分离** | 全部 10 个 Service | 标准 Spring 分层，可测试性好 |
| **模板方法** | ServiceImpl 继承 MyBatis-Plus ServiceImpl | 复用 CRUD 基础操作 |
| **策略模式** | FlowMobileController 简化审批 | 为移动端定制简化接口 |
| **调度器模式** | `@Scheduled` 超时扫描 | 定时+手动双入口 |
| **Builder 链式** | `@Accessors(chain=true)` | 全部 Entity 支持链式 set |

### 4.2 事务管理

```java
// 所有写操作均正确标注事务
@Transactional(rollbackFor = Exception.class)
public FlowDefinition create(FlowDefinition definition) { ... }

@Transactional(rollbackFor = Exception.class)
@CacheEvict(cacheNames = "flowDefinition", key = "#id")
public void publish(Long id) { ... }
```

**评价**：事务标注规范，`rollbackFor = Exception.class` 确保所有异常回滚。

### 4.3 缓存策略

| 服务 | 缓存名 | 读缓存 | 写失效 | 评价 |
|------|--------|--------|--------|------|
| FlowDefinitionService | `flowDefinition` | `getById` @Cacheable | update/delete/publish/suspend/resume @CacheEvict | **完备** |
| FlowCategoryService | `flowCategory:listEnabled` | `listEnabled` @Cacheable | create/update/delete/updateStatus @CacheEvict | **完备** |
| FlowInstanceService | — | 无缓存 | — | 实例频繁变更，不缓存合理 |
| FlowTaskService | — | 无缓存 | — | 任务频繁变更，不缓存合理 |

### 4.4 异常处理链

```
Controller → Service（throw BusinessException）→ GlobalExceptionHandler → Result.error()
                                                                              │
                                                                              ↓
                                                              { "code": "xxx", "msg": "..." }
```

GlobalExceptionHandler 覆盖：
- `BusinessException` → 业务错误码
- `MethodArgumentNotValidException` → 参数校验失败
- `ConstraintViolationException` → 约束校验失败
- `SQLException` → 数据库异常
- `RuntimeException` / `Exception` → 兜底处理
- Sa-Token 认证异常 → 401/403

### 4.5 编码规范评分

| 维度 | 评分 | 说明 |
|------|------|------|
| 命名一致性 | 9/10 | 包/类/方法/字段命名统一规范 |
| 注释完整性 | 8/10 | Javadoc 覆盖全部接口，部分实现缺行内注释 |
| 异常处理 | 8/10 | BusinessException 统一，GlobalExceptionHandler 兜底 |
| 事务管理 | 9/10 | 所有写操作 @Transactional(rollbackFor = Exception.class) |
| 日志规范 | 8/10 | 关键操作 info 日志，异常 error 日志 |

---

## 五、安全分析

### 5.1 认证与权限 ⚠️ 最大风险

| 维度 | 现状 | 风险等级 |
|------|------|---------|
| **接口认证** | 无 `@SaCheckLogin` 注解 | 🔴 **P0** — 72 个端点全部开放 |
| **权限控制** | 无 `@SaCheckPermission` 注解 | 🔴 **P0** — 任何人可发布/停用/删除流程 |
| **数据权限** | 无数据级隔离 | 🟡 **P1** — 用户可查看/操作所有人的流程 |

**修复建议**：

```java
// Controller 层添加认证 + 权限
@SaCheckLogin  // 需要登录
@SaCheckPermission("flow:definition:list")  // 需要权限
@GetMapping("/list")
public Result<List<FlowDefinition>> list(...) { ... }
```

### 5.2 输入校验

| 类型 | 覆盖情况 | 评价 |
|------|---------|------|
| DTO `@NotNull`/`@NotBlank` | StartProcessRequest, CompleteTaskRequest, TransferTaskRequest | 完备 |
| Controller `@Validated` | POST `@RequestBody` 参数 | 完备 |
| 分页参数上限 | 无 `@Max` 约束 | ⚠️ 可传 pageSize=999999 |
| 路径参数范围 | 无 `@Min(1)` 约束 | ⚠️ Long 类型传负数不拦截 |
| 文件上传 | 后缀过滤 `.bpmn`/`.bpmn20.xml` | 基本安全 |

### 5.3 其他安全项

| 项目 | 现状 | 评价 |
|------|------|------|
| SQL 注入 | MyBatis-Plus LambdaQueryWrapper 参数化 | ✅ 安全 |
| XSS | 无 HTML 输入场景 | ✅ 低风险 |
| CSRF | 纯 REST JSON API | ✅ 无风险 |
| 文件上传 | 后缀白名单 | ✅ 基本安全 |

---

## 六、性能分析

### 6.1 N+1 查询问题 🔴

| 位置 | 问题代码 | 影响 |
|------|---------|------|
| `FlowMobileController.todoList()` | 循环内 `getById(task.getFlowInstanceId())` | 每页 N 条 = N+1 次 SQL |
| `FlowStatisticsServiceImpl.getHotProcessRanking()` | 循环内 `getById(entry.getKey())` | 排行 top N = N+1 次 |
| `FlowMigrationServiceImpl.exportDefinitions()` | 循环内 `listVersions(id)` | 导出 M 个定义 = M+1 次 |

**修复建议**：使用 `listByIds()` 批量查询或 Mapper 层 JOIN 查询。

### 6.2 内存风险 🟡

| 方法 | 问题 | 数据量影响 |
|------|------|-----------|
| `getHotProcessRanking()` | `flowInstanceService.list()` **全表加载**到内存再 `groupingBy` | 10万+ 实例时 OOM |
| `getAssigneeWorkload()` | 两次 `list()` 全表加载（已完成 + 待办） | 10万+ 任务时 OOM |
| `getDailyTrends(30)` | 30天循环 × 2 次 count = **60 次 SQL** | 数据库压力 |
| `archiveCompletedInstances()` | `list()` 后逐条 `updateById` | 大量已完成实例时极慢 |

**修复建议**：Mapper 层使用 SQL 聚合（`GROUP BY`、`COUNT`、`AVG`）替代内存计算。

### 6.3 Flowable 引擎配置

| 配置 | 值 | 影响 |
|------|-----|------|
| `history-level` | `full` | 存储所有变量和详情，长期运行后 ACT_HI_* 表极大 |
| `async-executor-activate` | `true` | 异步作业执行器，适合生产但增加数据库轮询 |
| `process-definition-location-prefix` | `classpath*:/processes/` | 自动部署扫描路径 |
| `idm.enabled` | `false` | 关闭 IDM 引擎，使用自定义认证 |

---

## 七、可靠性分析

### 7.1 双写一致性风险 🟡

Flowable 引擎操作与本地数据库操作不在同一事务中：

```java
// 当前流程：Flowable 成功后本地失败 → 数据不一致
@Transactional  // 仅保护本地数据库
public FlowInstance startProcess(StartProcessRequest request) {
    ProcessInstance pi = runtimeService.startProcessInstanceById(...);  // Flowable 已提交
    save(instance);           // 本地 save
    syncTasks(...);           // 本地同步 — 如果这里失败，Flowable 已有实例但本地无
}
```

**影响范围**：`startProcess`, `terminate`, `suspend`, `resume`, `completeTask`, `transferTask`, `delegateTask`, `publishVersion`

**缓解方案**：
- 方案A：引入补偿事务（Saga 模式）
- 方案B：定期同步 Flowable 状态到本地
- 方案C：使用 Flowable 事件监听器自动同步

### 7.2 并发安全

| 场景 | 保护机制 | 风险 |
|------|---------|------|
| 流程编码重复 | 业务层 `count()` 检查 + DB `uk_flow_code` | ✅ DB 唯一索引兜底 |
| 表单编码重复 | 业务层 `count()` 检查 + DB `uk_form_code` | ✅ DB 唯一索引兜底 |
| 版本号递增 | `listVersions().get(0).getVersionNo() + 1` | ⚠️ 并发发布可能重复 |
| 缓存一致 | `@CacheEvict` on write | ✅ 基本可靠 |
| `FlowDefinition.version` | `@Version` 乐观锁 | ⚠️ 与业务"流程版本"含义冲突 |

### 7.3 转办数据冲突 🔴

```java
// FlowTaskServiceImpl.transferTask()
flowTask.setStatus(3);           // 旧记录标记为已转办
updateById(flowTask);             // 更新旧记录（task_id = "xxx"）

FlowTask newTask = new FlowTask()
    .setTaskId(flowTask.getTaskId())  // 相同 task_id!
    ...
save(newTask);                    // ⚠️ uk_task_id 唯一约束冲突!
```

**修复建议**：转办时更新原记录而非新建，或去掉 `uk_task_id` 唯一约束。

---

## 八、问题清单与优先级

| # | 类别 | 问题 | 优先级 | 影响 | 建议修复方式 |
|---|------|------|--------|------|------------|
| 1 | 🔴 安全 | 72 个 API 端点无认证/权限控制 | **P0** | 任何人可操作所有接口 | 添加 `@SaCheckLogin` + `@SaCheckPermission` |
| 2 | 🔴 数据 | `flow_task.uk_task_id` 转办时唯一约束冲突 | **P1** | 转办操作直接报错 | 改为更新原记录或去掉唯一约束 |
| 3 | 🟡 性能 | 统计服务 3 处全表加载 + N+1 查询 | **P1** | 数据量增大后 OOM/超时 | Mapper 层 SQL 聚合 + `listByIds` 批量查询 |
| 4 | 🟡 可靠 | Flowable+本地双写不在同一事务 | **P2** | 异常时数据不一致 | Saga 补偿 / 事件监听器同步 |
| 5 | 🟡 安全 | 分页参数无上限（可传 pageSize=999999） | **P2** | 大量数据加载 | `@Max(200)` 或 Service 层截断 |
| 6 | 🟡 数据 | `flow_version` 缺 `(def_id, version_no)` 唯一约束 | **P2** | 并发发布重复版本号 | `ALTER TABLE ADD UNIQUE KEY` |
| 7 | 🟢 数据 | `FlowDefinition.version` 的 `@Version` 与业务版本冲突 | **P3** | 乐观锁自增可能混淆 | 重命名为 `lockVersion` 或去掉乐观锁 |
| 8 | 🟢 功能 | 超时提醒仅日志记录（TODO 未集成通知渠道） | **P3** | 提醒无法触达用户 | 集成邮件/消息队列 |
| 9 | 🟢 性能 | 归档逐条 `updateById` | **P3** | 大量归档时慢 | 改为 `updateBatchById` 或 SQL 批量 |
| 10 | 🟢 测试 | 无单元测试（test/ 目录为空） | **P3** | 回归风险 | 优先补充 Service 层测试 |

---

## 九、代码量统计

| 层次 | 文件数 | 总行数 | 平均行数/文件 |
|------|--------|--------|-------------|
| Controller | 9 | 1,237 | 137 |
| Service 接口 | 10 | 637 | 64 |
| Service 实现 | 10 | 2,296 | 230 |
| Mapper | 7 | ~105 | 15 |
| Entity | 7 | 498 | 71 |
| DTO | 3 | 92 | 31 |
| VO | 2 | 174 | 87 |
| Config | 1 | 38 | 38 |
| Application | 1 | 30 | 30 |
| **合计** | **50** | **~5,107** | **102** |
| SQL (init.sql) | 1 | 173 | 173 |

---

## 十、综合评分

| 维度 | 评分 | 说明 |
|------|------|------|
| **功能完整性** | ⭐⭐⭐⭐⭐ 9.5/10 | 9 大模块 72 个端点，企业级工作流全覆盖 |
| **架构设计** | ⭐⭐⭐⭐ 8.5/10 | 分层清晰，接口/实现分离，缓存策略合理 |
| **代码质量** | ⭐⭐⭐⭐ 8.5/10 | 命名规范，注释完备，异常处理统一 |
| **数据模型** | ⭐⭐⭐⭐ 8.0/10 | 索引完善，字段设计合理，个别约束需调整 |
| **安全性** | ⭐⭐ 4.0/10 | **最大短板** — 零认证零权限，72 个端点全开放 |
| **性能** | ⭐⭐⭐ 6.5/10 | 分页/缓存到位，统计服务有性能隐患 |
| **可靠性** | ⭐⭐⭐ 7.0/10 | 事务标注正确，双写一致性是架构风险 |
| **可维护性** | ⭐⭐⭐⭐ 8.5/10 | 代码结构清晰，README 文档详尽 |
| **综合** | **7.8/10** | 功能丰富、架构合理，安全与性能是主要改进方向 |

---

## 十一、改进路线图

### Phase 1 — 安全加固（P0，1-2天）

- [ ] 全部 Controller 添加 `@SaCheckLogin`
- [ ] 按角色配置 `@SaCheckPermission`（管理员/普通用户/审批人）
- [ ] 数据权限隔离（用户只能操作自己的流程实例）
- [ ] 分页参数增加 `@Max(200)` 上限

### Phase 2 — 数据修复（P1，1天）

- [ ] 修复 `flow_task` 转办唯一约束冲突
- [ ] `flow_version` 添加联合唯一索引
- [ ] 修复 `FlowDefinition.version` 乐观锁命名冲突

### Phase 3 — 性能优化（P1，2-3天）

- [ ] 统计服务改用 SQL 聚合（Mapper 层 GROUP BY）
- [ ] 修复 3 处 N+1 查询（`listByIds` 批量查询）
- [ ] 归档改为批量 SQL 更新
- [ ] 考虑 Flowable 历史数据定期清理

### Phase 4 — 可靠性增强（P2，3-5天）

- [ ] 引入 Flowable 事件监听器自动同步本地数据
- [ ] 或实现 Saga 补偿事务
- [ ] 超时提醒集成邮件/消息队列通知

### Phase 5 — 质量保障（P3，持续）

- [ ] Service 层单元测试
- [ ] Controller 层集成测试
- [ ] Flowable 流程端到端测试

---

**报告生成时间**：2026-06-05  
**分析工具**：全量源码审阅 + 架构分析  
**报告版本**：v1.0
