# big-flow-jet 架构与启动手册

## 一句话概述

基于 Flowable 7.1.0 的审批流程业务封装框架，提供服务端自动装配 starter + 客户端自动装配 starter，业务系统引入依赖、写配置、实现两个 SPI 即拥有完整 OA 审批能力。

## 技术栈

| 项 | 值 |
|---|---|
| Java | 21 |
| Spring Boot | 4.1.2 |
| Flowable | 7.1.0 |
| 数据库 | MySQL 8.0 |
| 消息通道 | HTTP（默认）/ Kafka（由 Boot 4.1.2 BOM 管理）/ Feign（可选） |
| 前端 | Vue 3 + Element Plus + bpmn-js |

## 整体架构

```
+-----------------+     +--------------------------+     +-----------------+
|   前端 Vue 3     |---->|  服务端 flowable-jet       |---->|  数据库 MySQL     |
|  (bpmn-js 设计器) |     |  starter (9040)           |     |  jet_* 12 张表    |
+-----------------+     |  + Flowable 7 引擎          |     |  ACT_* 引擎表     |
                        |  42 个 REST 接口             |     +-----------------+
                        |  审批/模型/分组/配置          |
                        +----------+-------------------+
                                   | 事件投递
                          +--------+--------+
                          |        |        |
                       HTTP      Kafka     Feign
                          |        |        |
                          v        v        v
                 +-----------------------------------------+
                 |  业务系统 client-starter (9770)          |
                 |  JetApprovalStatusHandler 回调            |
                 |  幂等表 + 死信队列                        |
                 +-----------------------------------------+
```

## 模块拆分

依赖关系：common ← core ← server-starter；common ← client-starter，两条链路互不依赖。

| 模块 | 端口 | 说明 |
|---|---|---|
| `flowable-jet-common` | - | `JetRt`/`JetPageResult`、`JdbcHelper`、`FlowUser(Context)`、`ProcessStatusChangedEvent`、消息发送 SPI |
| `flowable-jet-core` | - | 模型/任务/配置/分组/业务单/消息表 DAO 与服务；不依赖 Spring Boot |
| `flowable-jet-spring-boot3-starter` | 9040 | 服务端自动装配 + 42 个 `/flow_jet/**` REST 接口 + 重试扫描 + 鉴权过滤器 |
| `flowable-jet-spring-boot3-client-starter` | - | 客户端自动装配：HTTP/Kafka 接收、死信、幂等、回调 SPI |
| `flowable-jet-test` | 9040 | 服务端示例应用（引 starter 即自动装配） |
| `flowable-jet-test-client` | 9770 | 业务端示例应用（实现 `JetApprovalStatusHandler` / `FlowBillService`） |
| `flowable-jet-web` | 5300 | Vue 3 + Element Plus + bpmn-js 前端 |

## 代码层面深入分析

### 体量

81 个生产 Java 文件，5504 行，一个人维护无压力。

| 模块 | 文件 | 代码行 | 定位 |
|---|---|---|---|
| `flowable-jet-common` | 12 | 283 | DTO / 异常 / 工具 / SPI 接口 |
| `flowable-jet-core` | 13 | 1595 | 核心业务服务（Dao + 5 Service + 5 SPI） |
| `flowable-jet-server-starter` | 37 | 3045 | 自动装配 + 42 REST 接口 + 安全过滤器 + Outbox |
| `flowable-jet-client-starter` | 13 | 467 | 事件接收 + 幂等 + 死信 |
| 示例应用 × 2 | 6 | 114 | 空壳 Demo |

### 分层架构

```
┌────────────────────────────────────────────────────────────┐
│                 Flowable Jet Server Starter                 │
│  FlowJetAutoConfiguration (唯一装配入口)                      │
│                                                             │
│  ┌─ Controller 层 (REST API, 8 个, 42 路由) ──────────┐    │
│  │ JetTaskController     JetProcessController            │    │
│  │ JetModelController    JetEventAdminController         │    │
│  │ JetDefApiController   JetTaskApiController            │    │
│  │ JetConfigApiController JetGroupApiController          │    │
│  └──────────────────────────────────────────────────────┘    │
│                         │ 调用                               │
│  ┌─ Server Service 层（业务编排） ──────────────────────┐    │
│  │ JetApprovalService ← 审批核心（通过/驳回/转办/加签/打回） │
│  │ JetProcessService   ← 发起/撤回/轨迹                    │    │
│  │ JetModelService     ← 模型/绑定/表单                    │    │
│  └──────────────────────────────────────────────────────┘    │
│                         │ 依赖                               │
│  ┌─ Core 层（不依赖 Spring Boot） ──────────────────────┐    │
│  │ JetFlowTaskService   JetFlowModelService              │    │
│  │ JetFlowConfigService JetWorkGroupService              │    │
│  │ JetBizDao  (原生 JdbcTemplate 封装)                    │    │
│  └──────────────────────────────────────────────────────┘    │
│                                                             │
│  ┌─ 事件系统 ───────────────────────────────────────────┐    │
│  │ JetOutboxStore          本地消息表（119 行）           │    │
│  │ JetEventDispatcher      定时投递 + 指数退避（117 行）  │    │
│  │ 3 种 FlowMessageSender:                               │    │
│  │   default → JetApplicationEventMessageSender           │    │
│  │   kafka   → JetKafkaEventMessageSender                │    │
│  │   feign   → JetFeignEventMessageSender                │    │
│  │ JetOutboxBridgeListener   进程内事件 → outbox 桥接     │    │
│  └──────────────────────────────────────────────────────┘    │
│                                                             │
│  ┌─ 安全过滤器链（按 Order 执行） ───────────────────────┐   │
│  │ Order 4  JetSignFilter        六段式 HMAC 签名校验      │   │
│  │ Order 5  JetHmacFilter        双段式 HMAC 签名校验      │   │
│  │ Order 10 JetIdentityFilter    从 X-User-* 头解析用户    │   │
│  │ Order 11 JetSupplierUserFilter 从 Supplier<FlowUser>   │   │
│  └──────────────────────────────────────────────────────┘   │
│                  全部匹配 /flow-jet/* 和 /flow_jet/*          │
└────────────────────────────────────────────────────────────┘
                         │ 事件投递
                         ▼
┌────────────────────────────────────────────────────────────┐
│              Flowable Jet Client Starter                    │
│  FlowJetClientAutoConfiguration（17 行，唯一入口）            │
│                                                             │
│  JetEventReceiverController   ← HTTP 接收入口                │
│  JetReceivedEventStore        ← 幂等表（防重复消费）          │
│  JetApprovalStatusHandler     ← 业务方实现（SPI）            │
│  JetKafkaProcessEventReceiver + JetDeadLetterStore           │
│  JetSignInterceptor           ← Feign 拦截器（自动签名）     │
└────────────────────────────────────────────────────────────┘
```

### 核心设计亮点

#### 审批动作的边界防守（JetApprovalService）

每个审批方法开头都有 2-3 个 assert，把非法请求挡在服务层：

| 方法 | 关键防守 |
|---|---|
| `approve` / `reject` | `assertCanHandle`（当前用户是否有权）+ `assertNoPendingPreSign`（加签未回签禁止操作）+ 网关布尔变量注入（`${approved == true}` 条件也能正确路由） |
| `reject` | 智能判断 BPMN 有无驳回分支：有分支时 `complete` 后引擎已结束实例，不再盲目 `deleteProcessInstance` |
| `transfer` | 目标人不能等于原办理人 + 重查 Task 让事件带新 assignee |
| `addPreApprover` | 未认领任务先要求认领（无 assignee 则无 owner，回签会丢办理人）；先 `setOwner` 再 `delegateTask`（防转办后回签给错人）；打 `jet.preSignPending=true` 锁 |
| `rollbackToNode` | 三层校验：① 目标节点必须是 BPMN 中的 `UserTask`；② 不能是当前活动节点；③ 必须是历史已办结节点（防跳到未来节点）；并行分支直接拒绝 |

#### Outbox 模式保证最终一致性

```
业务事务内:  INSERT IGNORE INTO jet_event_outbox ... （与业务同一事务提交）
                  │
                  ▼ 定时器每 1s 扫描
         JetEventDispatcher.dispatch()
                  │
                  ├─ poll(): 原子 UPDATE status='CLAIMING' WHERE status IN ('PENDING','FAILED')
                  │          （防多实例重复投递；进程崩溃 60s 超时自动回收）
                  ├─ deliver(): HTTP POST + HMAC 签名
                  │     ├─ 2xx → store.success() → SENT
                  │     └─ 失败 → store.failed() → 指数退避 1s→2s→4s→...→60s
                  └─ attempts >= maxAttempts → store.dead() → DEAD（人工补偿 retry）
```

- **防重复投递**：`INSERT IGNORE` + `event_id` 唯一索引
- **防多实例抢同一条**：`poll()` 用条件 UPDATE 原子领取，`affected > 0` 才纳入
- **全程可补偿**：`JetOutboxStore.retry(id)` 把 FAILED/DEAD 重置为 PENDING，attempts 归零

#### 三种事件通道的条件装配

```java
// kafka 通道
@ConditionalOnProperty(prefix = "flowable-jet", name = "event-type", havingValue = "kafka")
public FlowMessageSender kafkaMessageSender(...)

// feign 通道（需 classpath 有 BizFlowFeign）
@ConditionalOnClass(name = "...BizFlowFeign")
@ConditionalOnProperty(prefix = "flowable-jet", name = "event-type", havingValue = "feign")
public FlowMessageSender feignEventMessageSender(...)

// default 通道（进程内 ApplicationEvent → OutboxBridgeListener → outbox → HTTP 定时投递）
@ConditionalOnExpression("'${flowable-jet.event-type:default}' != 'kafka' and ...")
public FlowMessageSender applicationEventMessageSender(...)
```

未知 `event-type` 值在 `JetProperties.setEventType()` 里退化为 `default`，防止三个条件 Bean 全部不匹配导致启动失败。

#### SPI 扩展点（全部 optional）

| SPI | 所在层 | 用途 |
|---|---|---|
| `UserFindProvider` | core | 根据 userId 查用户详情（分组服务依赖） |
| `AppSecretProvider` | core | 六段式签名的 appId → secret 查询 |
| `FlowIdGenerator` | core | ID 生成策略（默认 `UUID.randomUUID()`） |
| `FlowBillService` | core | 查业务单（事件路由到具体业务） |
| `ApprovalStatusNotify` | core | 审批状态变化回调 |
| `Supplier<FlowUser>` | server Filter | 当前用户提供者（优先级最高，覆盖 IdentityFilter） |

### 安全过滤器执行链

```
请求进入 /flow-jet/*
    │
    ▼
Order 4   JetSignFilter        六段式 HMAC (appId + timestamp + nonce + METHOD + path + body)
                                sign-enabled=false 时跳过；非签名头请求跳过（给登录态留通道）
    │
    ▼
Order 5   JetHmacFilter        双段式 HMAC (timestamp + body)
                                hmac-enabled=false 时跳过
    │
    ▼
Order 10  JetIdentityFilter    从 X-User-Id / X-User-Name / X-User-Roles 头解析
                                identity-header-enabled=false 时跳过
                                → 存入 FlowUserContext
    │
    ▼
Order 11  JetSupplierUserFilter 业务方注册了 Supplier<FlowUser> Bean 则覆盖上面结果
```

### 潜在改进

| # | 类型 | 说明 |
|---|---|---|
| 1 | 命名不统一 | core 层 `JetFlowTaskService`，server 层 `JetApprovalService` / `JetProcessService` / `JetModelService`，前缀 `JetFlowXxx` vs `JetXxx` 易混淆 |
| 2 | 无测试 | 81 个生产文件，0 个单元测试 |
| 3 | Dispatcher HTTP 客户端 | `JetEventDispatcher` 用 Java 11 `HttpClient`，可考虑切 RestClient（Java 21）获得更好的超时/重试语义 |
| 4 | deprecation | 编译时 `JetSignFilter` 有过时 API 警告 |
| 5 | `tmp/` 未 gitignore | `QueryRollback` / `CleanupDb` / `InspectDb` 等临时工具文件未纳入 |
| 6 | client-starter 极简 | 467 行够用但简单，未来若需更多消费策略（批量、顺序、重试分类）需要扩展 |

### 代码风格

直白、务实、零花活。没有 Lombok 泛滥（`@Slf4j` 够用）、没有过度抽象、Service 全构造器注入、DAO 用原生 JdbcTemplate 封装、条件装配全显式注解、错误处理就是 `throw new JetException(code, msg)`。对维护者友好，**边界防守统一收敛在 Service 层开头**。

## 数据库

### 表清单（12 张）

| 表 | 职责 |
|---|---|
| `jet_process_model` | 流程模型（BPMN XML + 表单 JSON） |
| `jet_form` | 表单定义（form-create 规则） |
| `jet_group` | 流程分组（角色/部门） |
| `jet_group_user` | 分组-用户关系（候选组） |
| `jet_business_binding` | bizType → 流程定义版本绑定 |
| `jet_model_def` | 模型部署快照 |
| `jet_process_business` | 业务流程单（业务单与流程实例关联） |
| `jet_task_relation` | 流程关系人留痕（认领/办理/转办/加签/催办） |
| `jet_flow_cc` | 抄送记录（已读/未读） |
| `jet_flow_message_log` | 消息发送日志 |
| `jet_flow_event_idempotent` | 事件幂等 |
| `jet_event_outbox` | Outbox 本地消息表（PENDING/CLAIMING/FAILED/DEAD/SENT） |

Flowable 引擎表（ACT_* / FLW_*）由引擎首次启动自建（`flowable.database-schema-update: true`），**不要手工建**。生产环境建议改为 `false` 并用官方引擎脚本预建。

### 初始化脚本

**服务端库**：执行主脚本 `sql/flowable-jet.sql`。该脚本头部自带 `CREATE DATABASE IF NOT EXISTS flowable_jet` + `USE flowable_jet`，只能在服务端库执行：

```bash
mysql -h127.0.0.1 -uroot -p < sql/flowable-jet.sql
```

**客户端库**：**不要整份跑主脚本**（它的 `USE flowable_jet` 会切到服务端库）。客户端只执行客户端脚本：

```bash
mysql -h127.0.0.1 -uroot -p -e "CREATE DATABASE IF NOT EXISTS flowable_jet_client DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;"
mysql -h127.0.0.1 -uroot -p flowable_jet_client < \
  flowable-jet-spring-boot3-client-starter/src/main/resources/flowable-jet-client-schema.sql
```

两张表 `jet_event_received`（HTTP 幂等）与 `jet_flow_event_idempotent`（Kafka/Feign 幂等）在客户端库也需要，客户端脚本已包含。

> starter 的 `src/main/resources/flowable-jet-schema.sql` 是主脚本的无 `CREATE DATABASE/USE` 版本（等价的 12 张表），供已选定库的场景使用；两份内容保持一致。

改密码/地址：`flowable-jet-test/src/main/resources/application.yml`、`flowable-jet-test-client/src/main/resources/application.yml`。

## 服务端能力

### 流程模型管理

- BPMN 模型的创建、编辑、版本管理、部署
- 业务类型（`bizType`）与流程定义版本的绑定（同一业务类型可绑定不同版本）
- 表单定义（form-create 规则 JSON），可绑定到模型

### 流程发起（JetProcessService）

```java
start(businessType, businessKey, variables)   // 按 bizType 自动定位绑定的流程定义版本
myInstances()                                // 我可见的所有流程（发起人/办理人/候选/候选组）
detail(processInstanceId)                    // 流程详情（运行变量 + 当前任务）
withdraw(processInstanceId)                  // 发起人撤回
```

### 审批任务（JetFlowTaskService + JetApprovalService，约 19 个能力）

| 能力 | 说明 |
|---|---|
| 待办列表 / 待办数 | 认领任务 + 候选人 + 候选组三通道合并 |
| 已办列表 / 已办数 | 历史办结任务 |
| 我发起的 | 进行中 + 已结束（历史表兜底） |
| 认领 claim | 候选人 → 办理人 |
| 转办 transfer | 办理人 → 另一人 |
| 通过 / 驳回 | `complete(pass=true/false)`，驳回时若 BPMN 未画驳回分支则终止实例 |
| 前加签 addPreApprover | 被加签人先办，原任务加 `jet.preSignPending` 锁，回签前禁止通过/转办/打回 |
| 回签 resolvePreSign | 加签人完成后解锁原任务，流程回到原办理人 |
| 撤回 cancel | 发起人撤回自己发起的流程 |
| 打回 rollbackToNode | 打到历史已办结的 userTask；并行分支、加签未回签时禁止 |
| 催办 urge | 仅发起人本人，频控默认 5 分钟，只留痕不改状态 |
| 抄送 cc | 发起时指定抄送人，支持已读/未读 |
| 流程轨迹 trace | 过滤连线和无名网关，只展示真实节点时间线 |
| 审批详情 | 运行时或历史兜底组装 |

### 分组管理（jet_group / jet_group_user）

- 流程分组（类似角色/部门），BPMN 里写 `candidateGroups` 即指定某分组全员可办
- 支持父子分组、排序、启用/禁用

### 事件投递（三种通道 + Outbox 模式）

审批状态变化时发出 `ApprovalStatusEvent`：

| 通道 | 配置 | 说明 |
|---|---|---|
| HTTP（默认） | `event-type: default` | 进程内事件 → Outbox 表 → 定时扫描 → HTTP POST 到业务端 |
| Kafka | `event-type: kafka` | 直接发 Kafka Topic，客户端消费 |
| Feign | `event-type: feign` | 注入 `BizFlowFeign` Bean，OpenFeign 同步调用 |

Outbox 模式保证业务操作与事件投递同事务，避免"业务成功但事件丢了"。还有死信队列、失败重试（指数退避）、幂等表。

**HTTP 模式 YAML：**

不配 `client-base-url` 则只落库不投递。

```yaml
flowable-jet:
  event-type: default
  client-base-url: http://127.0.0.1:9770
```

**Kafka 模式 YAML：**

```yaml
flowable-jet:
  event-type: kafka
  topic: flow_jet_msg
```

启动前先建 topic：

```bash
kafka-topics.sh --bootstrap-server 127.0.0.1:9092 --create \
  --topic flow_jet_msg --partitions 3 --replication-factor 1
```

**Feign 模式 YAML（需接入方提供 `BizFlowFeign` Bean）：**

```yaml
flowable-jet:
  event-type: feign
  client-base-url: http://127.0.0.1:9770
```

### 引擎配置（可选）

`flowable-jet.engine.*` 提供 16 项 Flowable 引擎开关（反射注入，仅覆盖显式配置且当前版本存在的方法）：

```yaml
flowable-jet:
  engine:
    database-schema-update: false
    async-executor-activate: true
    history-level: audit
    process-definition-cache-limit: 100
    activity-font-name: SimSun
    label-font-name: SimSun
    annotation-font-name: SimSun
    custom:
      jdbcBatchSize: 20
```

不配置时沿用 Flowable Boot starter 默认；与 `flowable.*` 原生属性可并存，本配置优先。

## 安全与权限

### 开关速查

| 能力 | 开关 | 说明 |
|---|---|---|
| 身份头透传 | `identity-header-enabled` | 从 `X-User-Id` 等请求头解析当前用户 |
| 数据权限 | `data-scope-enabled` | 流程仅对发起人/办理人/候选人/候选组成员/关系人可见，`flow:admin` 角色全量放行 |
| 服务间签名 | `sign-enabled` | 六段式 HMAC（appId/timestamp/nonce/METHOD/path/body），时间窗 ±5min，nonce 防重放 |
| 事件 HMAC | `hmac-enabled` | 双段式 `timestamp.body` 签名，防止事件被篡改 |
| 多租户 | `tenant-enabled` | 6 张业务表带 `tenant_id` 列，隔离读/写 |
| `Supplier<FlowUser>` Bean | 优先级最高 | 接入方注册 Bean 提供当前用户，覆盖身份头 |

示例工程默认关闭全部鉴权开关，打开浏览器即可用，没有登录页。

### Supplier\<FlowUser\> Bean（对齐上游契约）

starter 会在每个 REST 请求开始时调用该 Bean 并把结果写入 `FlowUserContext`，使 core 层的 `operator()` 与 REST 入口都能取到身份：

```java
@Bean
public Supplier<FlowUser> currentUser() {
    return () -> FlowUser.builder().id(120001L).realName("张三").build();
}
```

优先级：**注册了 Bean 就由 Bean 说了算**（覆盖请求头）；想同时保留 Bean 又用请求头透传，把 Bean 写成 `return FlowUserContext::get;`。未注册 Bean 时保持原行为：身份头 → body fallback。

> 边界：该 Bean 只在 REST 请求链路生效；后台定时任务没有请求上下文，仍取不到当前用户，这类场景需在调用处显式指定操作人。

### 联调身份头

联调时如需身份透传，在请求头加：

```
X-User-Id: 1
X-User-Name: admin
X-Real-Name: 管理员
X-Tenant-Id: demo
X-User-Roles: admin
X-User-Permissions: flow:*
```

### 多租户 tenant_id 隔离（默认关闭，opt-in）

开启后：
- 6 张业务表带 `tenant_id` 列；
- 读：`tenant_id = ? OR tenant_id IS NULL`（存量 NULL 行对所有租户可见，不迁移）；
- 写：取上下文 `FlowUser.tenantId`；
- 登录用户缺租户头直接 401，**服务间签名调用除外**。

```yaml
flowable-jet:
  tenant-enabled: true
  tenant-id-header: X-Tenant-Id
```

> 开启多租户需同时开启 `identity-header-enabled` 才会校登录用户的租户头。

### 服务间六段式签名（默认关闭）

与事件投递的双段 `X-Jet-Sign`（`timestamp.body`）是两套独立通道。六段式为：

```
appId \n timestamp \n nonce \n METHOD \n path?query \n body
```

请求头 `X-App-Id / X-Timestamp / X-Nonce / X-Sign`；不带 `X-App-Id` 的请求放行。时间窗 `sign-time-window`（默认 ±5 分钟），nonce 在窗口内重复即拒绝（进程内缓存，多实例需换 Redis）。

```yaml
flowable-jet:
  sign-enabled: true
  sign-apps:
    biz-a: 5f1c9d...        # appId → appSecret（也可实现 AppSecretProvider SPI 覆盖）
  sign-time-window: 300000
  sign-nonce-max-size: 100000
```

客户端侧用 `flowable-jet.client.app-key` / `app-secret` 配置，starter 自动注册 Feign 拦截器加签；**未配置 app-key 时不注册拦截器**。

## 客户端能力（client-starter）

业务系统引入 starter 后需实现两个 SPI：

```java
// 审批状态变化回调（必实现）
@Component
public class DemoApprovalHandler implements JetApprovalStatusHandler {
    @Override
    public void onApprovalStatusChanged(ApprovalStatusEvent event) {
        // event 类型：TASK_CREATED / TASK_COMPLETED / PROCESS_FINISHED / PROCESS_CANCELLED
    }
}

// 业务单查询（可选，用于事件路由到具体业务）
@Component
public class DemoFlowBillService implements FlowBillService {
    @Override
    public Object queryBusiness(String bizType, String bizId) {
        // 根据 bizType + bizId 查业务单
    }
}
```

客户端自动提供：
- HTTP 接收控制器（接收服务端事件投递）
- Kafka 消费者（可选）
- 幂等表（防重复消费）
- 死信队列（消费失败多次后转入）
- Feign 拦截器（自动给请求加 HMAC 签名）

**Kafka 模式 YAML：**

```yaml
flowable-jet:
  client:
    event-type: kafka
    topic: flow_jet_msg
    consumer-group: flowable-jet-client
    event-dead-enabled: true
```

切换后业务端改由 `FlowBillService` 按 `bizType` 回调。

## 审批语义约定（对齐上游 flowable-jet）

以下行为与上游 `bitcarton/flowable-jet` 保持一致：

- **驳回终止流程**：`/task/complete` 传 `pass=false` 时，若 BPMN 未画驳回结束分支，引擎会直接删除流程实例（不会卡在已办节点）。
- **前加签**：加签人点通过/驳回都只做回签（`resolveTask`），流程回到原办理人，不推进也不终止；同一任务最多加签 3 次；加签前显式写 owner，避免转办过的任务回签给错人。
- **催办**：仅发起人本人可催办，流程须进行中，按 `flowable-jet.urge-interval`（默认 5 分钟）频控，只写留痕、不改业务状态、不发事件。
- **打回**：目标节点必须是本流程**历史已办结**的 userTask，伪造当前流程未走过的节点会被拒绝；并行分支/加签未回签时禁止打回。
- **发起抄送**：发起请求体可带 `ccUserIds`（数组或逗号分隔字符串），自动去重、排除发起人；`jet_flow_cc` 有唯一键保证并发不重复。
- **默认事件闭环**：`event-type=default` 时，进程内事件经桥接监听器写入本地 outbox，再由 HTTP 投递业务端；不配 `client-base-url` 则只落库不投递。
- **身份优先级**：注册 `Supplier<FlowUser>` Bean 时由其说了算（覆盖请求头）；未注册时以 `X-User-*` 请求头为准，body 里的 `userId` 仅作兼容回退，避免冒充。
- **网关布尔条件**：审批时解析 BPMN 连线里的布尔条件（如 `${approved == true}`、`${true != passed}`），把审批结果注入所有条件变量名与 `approved`，网关条件变量名不必叫 `approved` 也能正确路由。

## 构建与启动

### 构建

```bash
mvn -f pom.xml clean install -DskipTests
```

前端：

```bash
cd flowable-jet-web
npm install
npm run dev      # http://127.0.0.1:5300
```

### 启动三件套

按顺序启动（业务端先起，服务端才能投递事件）：

```bash
# 1) 业务端 9770
java -jar flowable-jet-test-client/target/flowable-jet-test-client-1.4.8-SNAPSHOT.jar

# 2) 服务端 9040
java -jar flowable-jet-test/target/flowable-jet-test-1.4.8-SNAPSHOT.jar

# 3) 前端 5300（开发模式）
cd flowable-jet-web && npm run dev
```

启动后：

- 前端：`http://127.0.0.1:5300`
- 服务端接口文档入口：`http://127.0.0.1:9040/flow_jet/def/oa_list`（POST，空 body）
- 事件投递状态：`POST http://127.0.0.1:9040/flow-jet/events`

IDE 中可直接跑 `FlowJetServerDemoApplication` 与 `FlowJetClientDemoApplication`。

## Nginx 配置示例

业务端 9770 **不要暴露到公网**，它由服务端 9040 在内网投递事件。

```nginx
server {
    listen 80;
    server_name flow.example.com;

    # 42 个 REST 接口（两种前缀都放行）
    location /flow_jet/ {
        proxy_pass http://127.0.0.1:9040;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-User-Id $http_x_user_id;
        proxy_set_header X-User-Name $http_x_user_name;
        proxy_set_header X-User-Roles $http_x_user_roles;
        proxy_set_header X-User-Permissions $http_x_user_permissions;
        proxy_set_header X-Real-Name $http_x_real_name;
        proxy_set_header X-Tenant-Id $http_x_tenant_id;
    }
    location /flow-jet/ {
        proxy_pass http://127.0.0.1:9040;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-User-Id $http_x_user_id;
        proxy_set_header X-User-Name $http_x_user_name;
        proxy_set_header X-User-Roles $http_x_user_roles;
        proxy_set_header X-User-Permissions $http_x_user_permissions;
        proxy_set_header X-Real-Name $http_x_real_name;
        proxy_set_header X-Tenant-Id $http_x_tenant_id;
    }

    # 前端静态资源（npm run build 产物）
    root /opt/flowable-jet-web/dist;
    location / {
        try_files $uri $uri/ /index.html;
    }
}
```

## 上线前检查

- [ ] MySQL 8.0 已执行 `sql/flowable-jet.sql`（服务端 `flowable_jet`，12 张表）与客户端脚本（`flowable_jet_client`），账号有 DDL/DML 权限
- [ ] `flowable.database-schema-update` 生产设为 `false`，ACT_* 表已用 Flowable 7.1.0 官方脚本预建
- [ ] HMAC 开启前两端 `hmac-secret` 一致，时钟偏差小于 5 分钟
- [ ] 数据权限开启时，调用方确实传了 `X-User-*`；否则流程对任何人不可见
- [ ] Kafka 模式：topic 已建，版本与 Boot 4.1.2 BOM 一致
- [ ] 事件补偿：`/flow-jet/events` 可查到待投递/失败事件，死信有告警
- [ ] Nginx 同时放行 `/flow_jet/` 与 `/flow-jet/`，前端 `try_files` 回退到 `index.html`
- [ ] 日志级别 `com.cqcnihao.bigx.flowjet: INFO`，无敏感参数打印