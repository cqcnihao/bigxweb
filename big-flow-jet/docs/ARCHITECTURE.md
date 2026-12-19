# big-flow-jet 架构分析

## 一句话概述

基于 Flowable 7.1.0 的审批流程业务封装框架，提供服务端自动装配 starter + 客户端自动装配 starter，业务系统引入依赖、写配置、实现两个 SPI 即拥有完整 OA 审批能力。

## 技术栈

| 项 | 值 |
|---|---|
| Java | 17 |
| Spring Boot | 3.4.2（显式覆盖根 parent 4.1.2 BOM） |
| Flowable | 7.1.0 |
| 数据库 | MySQL 8.0 |
| 消息通道 | HTTP（默认）/ Kafka 3.3.x / Feign（可选） |
| 前端 | Vue 3 + Element Plus + bpmn-js |

## 模块拆分

```
big-flow-jet/
├── flowable-jet-common                公共 DTO / 异常 / SPI 接口，无依赖
├── flowable-jet-core                  核心业务服务，依赖 common，不依赖 Spring Boot
├── flowable-jet-spring-boot3-starter         服务端自动装配 + 42 个 REST 接口
├── flowable-jet-spring-boot3-client-starter  客户端（业务系统）自动装配
├── flowable-jet-test                  服务端示例应用（端口 9040）
└── flowable-jet-test-client           业务端示例应用（端口 9770）
```

依赖关系：common <- core <- server-starter；common <- client-starter，两条链路互不依赖。

## 服务端能力

### 流程模型管理

- BPMN 模型的创建、编辑、版本管理、部署
- 业务类型（bizType）与流程定义版本的绑定（同一业务类型可绑定不同版本）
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
| 认领 claim | 候选人 -> 办理人 |
| 转办 transfer | 办理人 -> 另一人 |
| 通过 / 驳回 | complete(pass=true/false)，驳回时若 BPMN 未画驳回分支则终止实例 |
| 前加签 addPreApprover | 被加签人先办，原任务加 jet.preSignPending 锁，回签前禁止通过/转办/打回 |
| 回签 resolvePreSign | 加签人完成后解锁原任务，流程回到原办理人 |
| 撤回 cancel | 发起人撤回自己发起的流程 |
| 打回 rollbackToNode | 打到历史已办结的 userTask；并行分支、加签未回签时禁止 |
| 催办 urge | 仅发起人本人，频控默认 5 分钟，只留痕不改状态 |
| 抄送 cc | 发起时指定抄送人，支持已读/未读 |
| 流程轨迹 trace | 过滤连线和无名网关，只展示真实节点时间线 |
| 审批详情 | 运行时或历史兜底组装 |

### 分组管理（jet_group / jet_group_user）

- 流程分组（类似角色/部门），BPMN 里写 candidateGroups 即指定某分组全员可办
- 支持父子分组、排序、启用/禁用

### 事件投递（三种通道 + Outbox 模式）

审批状态变化时发出 ApprovalStatusEvent：

| 通道 | 配置 | 说明 |
|---|---|---|
| HTTP（默认） | event-type: default | 进程内事件 -> Outbox 表 -> 定时扫描 -> HTTP POST 到业务端 |
| Kafka | event-type: kafka | 直接发 Kafka Topic，客户端消费 |
| Feign | event-type: feign | 注入 BizFlowFeign Bean，OpenFeign 同步调用 |

Outbox 模式保证业务操作与事件投递同事务，避免"业务成功但事件丢了"。还有死信队列、失败重试（指数退避）、幂等表。

### 安全与权限

| 能力 | 开关 | 说明 |
|---|---|---|
| 身份头透传 | identity-header-enabled | 从 X-User-Id 等请求头解析当前用户 |
| 数据权限 | data-scope-enabled | 流程仅对发起人/办理人/候选人/候选组成员/关系人可见，flow:admin 角色全量放行 |
| 服务间签名 | sign-enabled | 六段式 HMAC（appId/timestamp/nonce/METHOD/path/body），时间窗 +-5min，nonce 防重放 |
| 事件 HMAC | hmac-enabled | 双段式 timestamp.body 签名，防止事件被篡改 |
| 多租户 | tenant-enabled | 6 张业务表带 tenant_id 列，隔离读/写 |
| Supplier<FlowUser> Bean | 优先级最高 | 接入方注册 Bean 提供当前用户，覆盖身份头 |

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

## 数据库（12 张表）

| 表 | 职责 |
|---|---|
| jet_process_model | 流程模型（BPMN XML + 表单 JSON） |
| jet_form | 表单定义（form-create 规则） |
| jet_group | 流程分组（角色/部门） |
| jet_group_user | 分组-用户关系（候选组） |
| jet_business_binding | bizType -> 流程定义版本绑定 |
| jet_model_def | 模型部署快照 |
| jet_process_business | 业务流程单（业务单与流程实例关联） |
| jet_task_relation | 流程关系人留痕（认领/办理/转办/加签/催办） |
| jet_flow_cc | 抄送记录（已读/未读） |
| jet_flow_message_log | 消息发送日志 |
| jet_flow_event_idempotent | 事件幂等 |
| jet_event_outbox | Outbox 本地消息表（PENDING/CLAIMING/FAILED/DEAD/SENT） |

Flowable 引擎表（ACT_* / FLW_*）由引擎首次启动自建，勿手工创建。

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

## 审批语义约定

- 驳回终止流程：complete 传 pass=false 时，若 BPMN 未画驳回结束分支，引擎直接删除实例
- 前加签：同一任务最多加签 3 次；加签前显式写 owner 避免转办过的任务回签给错人
- 催办：仅发起人，频控默认 5 分钟，只留痕不改状态不发事件
- 打回：目标必须是历史已办结的 userTask，伪造未来节点会被拒绝；并行分支/加签未回签禁止打回
- 发起抄送：body 带 ccUserIds（数组或逗号分隔），自动去重、排除发起人
- 网关布尔条件：审批时解析 BPMN 连线条件，把审批结果注入所有条件变量名，网关变量名不必叫 approved 也能正确路由
- 身份优先级：Supplier<FlowUser> Bean > 请求头 > body userId
