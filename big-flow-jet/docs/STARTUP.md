# flowable-jet 启动与部署

技术栈：**Java 17 / Spring Boot 3.4.2 / Flowable 7.1.0 / MySQL 8.0**，Kafka 可选（3.3.x 客户端）。

> 上游公共演示地址：`http://flow.bitcarton.com`（仅用于看效果，本自建工程的示例工程不部署到该域名）。

## 模块

| 模块 | 端口 | 说明 |
|---|---|---|
| `flowable-jet-common` | - | `JetRt`/`JetPageResult`、`JdbcHelper`、`FlowUser(Context)`、`ProcessStatusChangedEvent`、消息发送 SPI |
| `flowable-jet-core` | - | 模型/任务/配置/分组/业务单/消息表 DAO 与服务；不依赖 Spring Boot |
| `flowable-jet-spring-boot3-starter` | 9040 | 服务端自动装配 + 42 个 `/flow_jet/**` REST 接口 + 重试扫描 + 鉴权过滤器 |
| `flowable-jet-spring-boot3-client-starter` | - | 客户端自动装配：HTTP/Kafka 接收、死信、幂等、回调 SPI |
| `flowable-jet-test` | 9040 | 服务端示例应用（引 starter 即自动装配） |
| `flowable-jet-test-client` | 9770 | 业务端示例应用（实现 `JetApprovalStatusHandler` / `FlowBillService`） |
| `flowable-jet-web` | 5300 | Vue 3 + Element Plus + bpmn-js 前端 |

## 一、准备数据库

**服务端库**：整份执行主脚本 `sql/flowable-jet.sql`。该脚本共 **12 张 `CREATE TABLE IF NOT EXISTS`**，头部自带 `CREATE DATABASE IF NOT EXISTS flowable_jet` + `USE flowable_jet`（:12-15），**只能在服务端库执行**，无需提前建库：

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

**Flowable 引擎表**（`ACT_*` / `FLW_*`）由引擎首次启动自建（示例配置 `flowable.database-schema-update: true`），**不要手工建**。生产环境建议改为 `false` 并用官方引擎脚本预建。

> starter 的 `src/main/resources/flowable-jet-schema.sql` 是主脚本的无 `CREATE DATABASE/USE` 版本（等价的 12 张表），供已选定库的场景使用；两份内容保持一致。

改密码/地址：`flowable-jet-test/src/main/resources/application.yml`、`flowable-jet-test-client/src/main/resources/application.yml`。

## 二、构建

```bash
mvn -f pom.xml clean install -DskipTests
```

前端：

```bash
cd flowable-jet-web
npm install
npm run dev      # http://127.0.0.1:5300
```

## 三、启动三件套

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

## 四、登录与身份

示例工程**默认关闭鉴权**（`identity-header-enabled: false`、`data-scope-enabled: false`、`hmac-enabled: false`），打开浏览器即可用，没有登录页。

联调时如需身份透传，在请求头加：

```
X-User-Id: 1
X-User-Name: admin
X-Real-Name: 管理员
X-Tenant-Id: demo
X-User-Roles: admin
X-User-Permissions: flow:*
```

前端 `src/api/request.js` 已从 `localStorage` 读取 `Authorization` / `X-User-Id`，接入现有登录体系时只需把 token 写进去。三件套（身份头 / 数据权限 / HMAC）可分别通过 `flowable-jet.identity-header-enabled`、`flowable-jet.data-scope-enabled`、`flowable-jet.hmac-enabled` 独立开关。

### 接入方当前用户：Supplier\<FlowUser\> Bean（对齐上游契约）

上游要求接入方注册 `Supplier<FlowUser>` Bean 提供"谁在操作"，本工程已支持。starter 会在每个 REST 请求开始时调用该 Bean 并把结果写入 `FlowUserContext`，使 `core` 层的 `operator()` 与 REST 入口都能取到身份：

```java
@Bean
public Supplier<FlowUser> currentUser() {
    return () -> FlowUser.builder().id(120001L).realName("张三").build();  // 接登录体系时改从 SecurityContext / JWT 取
}
```

优先级规则（与上游一致）：**注册了 Bean 就由 Bean 说了算**，会覆盖请求头身份；想同时保留 Bean 又用请求头透传，把 Bean 写成 `return FlowUserContext::get;`（示例工程就是这么做的，身份头关闭时返回 null，退回 body 的 `userId`）。未注册 Bean 时保持原行为：身份头 → body fallback。

> 边界：该 Bean 只在 REST 请求链路生效；后台定时任务（如消息重投）没有请求上下文，仍取不到当前用户，这类场景需在调用处显式指定操作人。

### 多租户 tenant_id 隔离（默认关闭，opt-in）

`flowable-jet.tenant-enabled: true` 开启后：

- 6 张业务表（`jet_process_model` / `jet_form` / `jet_group` / `jet_business_binding` / `jet_process_business` / `jet_flow_cc`）带 `tenant_id` 列；
- 读：`tenant_id = ? OR tenant_id IS NULL`（存量 NULL 行对所有租户可见，不迁移）；
- 写：取上下文 `FlowUser.tenantId`；
- 登录用户缺 `X-Tenant-Id`（头名可改 `flowable-jet.tenant-id-header`）直接 401，**服务间签名调用除外**。

```yaml
flowable-jet:
  tenant-enabled: true
  tenant-id-header: X-Tenant-Id
```

> 开启多租户需同时开启 `identity-header-enabled` 才会校登录用户的租户头。

### 服务间六段式签名（对齐上游，默认关闭）

与事件投递的双段 `X-Jet-Sign`（`timestamp.body`）是两套独立通道，互不干扰。六段式为：

```
appId \n timestamp \n nonce \n METHOD \n path?query \n body
```

请求头 `X-App-Id / X-Timestamp / X-Nonce / X-Sign`；不带 `X-App-Id` 的请求放行（浏览器身份透传不受影响）。时间窗 `sign-time-window`（默认 ±5 分钟），nonce 在窗口内重复即拒绝（进程内缓存，多实例需换 Redis）。

```yaml
flowable-jet:
  sign-enabled: true
  sign-apps:
    biz-a: 5f1c9d...        # appId → appSecret（也可实现 AppSecretProvider SPI 覆盖）
  sign-time-window: 300000
  sign-nonce-max-size: 100000
```

客户端（业务系统）侧用同步的 `flowable-jet.client.app-key` / `app-secret` 配置，starter 自动注册 Feign 拦截器加签；**未配置 app-key 时不注册拦截器**（修正上游无条件注册导致无 OpenFeign 时启动失败的问题）。

## 五、Kafka 模式（可选）

示例默认走 HTTP outbox；切 Kafka 时：

服务端：

```yaml
flowable-jet:
  event-type: kafka
  topic: flow_jet_msg
  # 需引入 spring-kafka 并提供 KafkaTemplate
```

业务端：

```yaml
flowable-jet:
  client:
    event-type: kafka
    topic: flow_jet_msg
    consumer-group: flowable-jet-client
    event-dead-enabled: true
```

切换后业务端改由 `FlowBillService` 按 `bizType` 回调（示例中的 `DemoFlowBillService` 对应 `demo-leave`）。启动前先建 topic：

```bash
kafka-topics.sh --bootstrap-server 127.0.0.1:9092 --create \
  --topic flow_jet_msg --partitions 3 --replication-factor 1
```

也可用 Feign 替换 JDK HttpClient 投递（需接入方提供 `BizFlowFeign` Bean）：

```yaml
flowable-jet:
  event-type: feign
  client-base-url: http://127.0.0.1:9770
```

## 六、引擎配置（可选）

`flowable-jet.engine.*` 提供 16 项 Flowable 引擎开关（反射注入，仅覆盖显式配置且当前版本存在的方法），例如：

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

## 七、Nginx 配置示例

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

业务端 9770 **不要暴露到公网**，它由服务端 9040 在内网投递事件。

## 八、审批语义（对齐上游 flowable-jet）

以下行为与 Gitee 上游 `bitcarton/flowable-jet` 保持一致，联调时注意：

- **驳回终止流程**：`/task/complete` 传 `pass=false` 时，若 BPMN 未画驳回结束分支，引擎会直接删除流程实例（不会卡在已办节点）。
- **前加签**：加签人点通过/驳回都只做回签（`resolveTask`），流程回到原办理人，不推进也不终止；同一任务最多加签 3 次；加签前显式写 owner，避免转办过的任务回签给错人。
- **催办**：仅发起人本人可催办，流程须进行中，按 `flowable-jet.urge-interval`（默认 5 分钟）频控，只写留痕、不改业务状态、不发事件。
- **打回**：目标节点必须是本流程**历史已办结**的 userTask，伪造当前流程未走过的节点会被拒绝；并行分支/加签未回签时禁止打回。
- **发起抄送**：发起请求体可带 `ccUserIds`（数组或逗号分隔字符串），自动去重、排除发起人；`jet_flow_cc` 有唯一键保证并发不重复。
- **默认事件闭环**：`event-type=default` 时，进程内事件经桥接监听器写入本地 outbox，再由 HTTP 投递业务端；不配 `client-base-url` 则只落库不投递。
- **身份优先级**：注册 `Supplier<FlowUser>` Bean 时由其说了算（覆盖请求头）；未注册时以 `X-User-*` 请求头为准，body 里的 `userId` 仅作兼容回退，避免冒充。
- **网关布尔条件**：审批时解析 BPMN 连线里的布尔条件（如 `${approved == true}`、`${true != passed}`），把审批结果注入所有条件变量名与 `approved`，网关条件变量名不必叫 `approved` 也能正确路由（对齐上游 `getConditionVariableNames`）。

## 九、上线前检查

- [ ] MySQL 8.0 已执行 `sql/flowable-jet.sql`（服务端 `flowable_jet`，12 张表）与客户端脚本（`flowable_jet_client`），账号有 DDL/DML 权限
- [ ] `flowable.database-schema-update` 生产设为 `false`，ACT_* 表已用 Flowable 7.1.0 官方脚本预建
- [ ] HMAC 开启前两端 `hmac-secret` 一致，时钟偏差小于 5 分钟
- [ ] 数据权限开启时，调用方确实传了 `X-User-*`；否则流程对任何人不可见
- [ ] Kafka 模式：topic 已建，`spring-kafka`/`kafka-clients` 版本与应用 BOM 一致
- [ ] 事件补偿：`/flow-jet/events` 可查到待投递/失败事件，死信有告警
- [ ] Nginx 同时放行 `/flow_jet/` 与 `/flow-jet/`，前端 `try_files` 回退到 `index.html`
- [ ] 日志级别 `com.cqcnihao.bigx.flowjet: INFO`，无敏感参数打印
