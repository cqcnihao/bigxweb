# 更新记录：db-scheduler 与 Quartz 并存及 UI 管理台集成

> 日期：2026-12-13　模块：big-quartz / big-web-common / big-gateway / bigxvue　Spring Boot 4.1.2 / Java 21
> 本文档记录在既有 Quartz 调度体系上**并存**引入 db-scheduler 17.0.0（轻量持久化调度器），
> 接入 db-scheduler-ui 5.0.0 管理台（`/db-scheduler`），并最终实现**走网关 + 需登录 + 前端菜单/iframe 接入**的完整过程与 9 个联调故障定位。
> 分两阶段：一/二/三为「服务内集成」，四为「网关与前端接入」。

---

## 一、目标与总体架构

在不改动现有 Quartz 业务的前提下，额外引入 **db-scheduler**（kagkarlsson）作为第二套调度引擎，二者**各自独立表、互不干扰**，并提供一套可视化管理台。

| 维度 | Quartz（既有） | db-scheduler（新增） |
|---|---|---|
| 调度表 | `QRTZ_*` 11 张 + 业务表 `scheduled_tasks` | `db_scheduler_tasks` |
| 执行日志表 | `scheduled_execution_logs` | `db_scheduler_execution_logs`（UI history） |
| 线程标识 | `BigxScheduler_Worker-*` | `db-scheduler-pool-*` |
| 管理入口 | 项目自研 TaskController | `/db-scheduler`（UI 5.0.0） |

关键决策：**默认表名必须改**。db-scheduler 默认 `scheduled_tasks` 与 Quartz 业务表同名，会互相污染 → 统一改为 `db_scheduler_tasks`。

---

## 二、db-scheduler 核心集成

### 依赖

```xml
<dependency>
    <groupId>com.github.kagkarlsson</groupId>
    <artifactId>db-scheduler-spring-boot-4-starter</artifactId>
    <version>17.0.0</version>
</dependency>
```

starter 自动收集容器内 `Task<?>` bean 并注册调度，无需手写 `Scheduler.create`。

### 配置（`big-quartz/application.yml`，**必须顶层前缀**）

```yaml
db-scheduler:
  enabled: ${DB_SCHEDULER_ENABLED:true}
  table-name: db_scheduler_tasks
  polling-interval: 10s
  threads: 5
  heartbeat-interval: 5m
  missed-heartbeats-limit: 6
  long-running-executions-logging-threshold: 8h
  immediate-execution-enabled: false
  scheduler-name: bigx-db-scheduler
  priority-enabled: false
  delay-startup-until-context-ready: false
  polling-strategy: fetch
  polling-strategy-lower-limit-fraction-of-threads: 0.5
  polling-strategy-upper-limit-fraction-of-threads: 3.0
  shutdown-max-wait: 30m
```

⚠️ **前缀层级陷阱**（本模块踩坑）：以上必须写在 **顶层** `db-scheduler:`。若误缩进到 `spring:` 下方（成 `spring.db-scheduler.*`），starter 读不到，退回默认表名 `scheduled_tasks` → 与 Quartz 表冲突，运行时报 `Unknown column 'picked'`。

### MySQL 8 UTC 持久化

MySQL 使用无时区 `TIMESTAMP`，跨时区会偏移。starter 属性未暴露该开关，用 `DbSchedulerOverrides` 注入：

```java
@Bean
public DbSchedulerOverrides dbSchedulerOverrides() {
    return DbSchedulerOverrides.builder()
            .schedulerName(new SchedulerName.Fixed("bigx-db-scheduler"))
            .customizeBuilder(builder -> builder.alwaysPersistTimestampInUTC())
            .build();
}
```

### 建表

`scripts/sql/db_scheduler_tasks.sql`（手动执行，starter 不自动建表）。

---

## 三、db-scheduler-ui 5.0.0 集成

### 依赖

```xml
<dependency>
    <groupId>no.bekk.db-scheduler-ui</groupId>
    <artifactId>db-scheduler-ui-spring-boot-4-starter</artifactId>
    <version>5.0.0</version>
</dependency>
```

### 配置（`db-scheduler-ui.*`）

```yaml
db-scheduler-ui:
  enabled: ${DB_SCHEDULER_UI_ENABLED:true}
  history: true            # UI 展示历史
  log-limit: 1000
  read-only: false
  task-data: true
  log:
    enabled: true          # 5.0.0 内置写入器开关（LogSchedulerListener），默认 false
    table-name: db_scheduler_execution_logs   # 与 Quartz 的 scheduled_execution_logs 隔离
```

### 历史表隔离

db-scheduler-ui 的历史读取列（`id, task_name, task_instance, time_started, time_finished, succeeded, duration_ms, exception_class, exception_message, exception_stacktrace, task_data, picked_by`）与 Quartz 的 `scheduled_execution_logs`（`task_id, job_name, start_time, end_time, status, error_message`）字段完全不同，**必须独立建表**。

`scripts/sql/db_scheduler_execution_logs.sql`（12 字段 + 4 索引，索引内联 CREATE TABLE 便于重复执行）。

### 鉴权放行（下游三处，缺一即 401）

UI 自带前端不携带项目 token，下游只认 `Authorization` 头，故需三处放行（详见第四节 4.4）：

| # | 位置 | 作用 |
|---|---|---|
| 1 | `big-quartz/application.yml` `gateway.validation.exclude-paths` / `login-exclude-paths` | `GatewayValidationFilter` 跳过 |
| 2 | `big-web-common/.../SaTokenWebConfig.LOGIN_EXCLUDES` | 第①个 SaInterceptor 跳过（其他服务无此路径，副作用为零） |
| 3 | `big-web-common/.../external/ExternalResourceAutoConfiguration`（读 `sys_external_resource`） | 第②个 SaInterceptor（`AuthClientAutoConfiguration`）跳过 |

---

## 四、走网关 + 需登录 + 前端接入（第二阶段）

目标：外网统一从网关访问管理台、**必须登录**；并集成到项目前端菜单，体验统一。

### 4.1 核心矛盾与方案

db-scheduler-ui 是**浏览器原生 SPA**，其 `/db-scheduler-api/**` 请求由浏览器直接发出，**不携带** axios 注入的 `Authorization` 头。要让"需登录"对 SPA 透明，唯一方式是 **同域 Cookie 自动携带**：登录时前端写入 `DB_SCHED_TOKEN`，浏览器自动带给网关，网关据此校验。

### 4.2 网关侧

- **独立路由**（`big-gateway/src/main/resources/application.yml`）：

  ```yaml
  - id: big-quartz-db-scheduler
    uri: lb://big-quartz
    predicates:
      - Path=/db-scheduler/**,/db-scheduler-api/**
    filters:
      - StripPrefix=0
      - SignRequest
  ```

- **Cookie 兜底鉴权**（`SaTokenAuthGlobalFilter`）：`Authorization` 头为空时，**仅对 db-scheduler 路径**读取 `DB_SCHED_TOKEN` Cookie 作为 token，复用同一套 `StpUtil.getLoginIdByToken` 校验；未登录仍返回 401（`缺少访问令牌` / `未登录或登录已过期`）。

### 4.3 前端侧（bigxvue）

| 文件 | 改动 |
|---|---|
| `src/stores/auth.js` | 登录 / 刷新恢复 token 时写 `DB_SCHED_TOKEN`（`path=/; SameSite=Lax`），登出 / 清空时删除 |
| `src/router/index.js` | 「调度中心」分组新增「调度器面板」路由，`permission: quartz:log:list`（与「执行日志」共享） |
| `src/views/quartz/DbScheduler.vue` | iframe 内嵌 `/db-scheduler`（无尾斜杠，刷新 / 新窗口按钮） |
| `vite.config.js` | dev 代理追加 `/db-scheduler`、`/db-scheduler-api` |

### 4.4 下游放行（三处，缺一即 401）

下游 `sa-token.is-read-cookie=false`，只认 `Authorization` 头；SPA 不带头 → 下游须整体放行（信任网关为唯一鉴权点）。详见第三节「鉴权放行」与故障 7。

> ⚠️ **安全边界**：鉴权点在**网关**。走网关访问 → 需登录 ✅；**直连 `:8083` → 匿名**（下游三处放行）。生产必须保证 8083 仅内网、不对外暴露；如需直连也鉴权，见第八节遗留项。

---

## 五、九个联调故障定位（按发生顺序）

### 故障 1：`BeanDefinitionOverrideException: bean 'taskController'`
UI starter 的 `UiApiAutoConfiguration.taskController()` 与项目 `com.cqcnihao.bigx.quartz.controller.TaskController` 撞名（Boot 4 禁止覆盖）。
**解**：`TaskController` 改 `@RestController("quartzTaskController")`。未启用 `allow-bean-definition-overriding`，避免项目接口被 UI 覆盖。

### 故障 2：`No qualifying bean of type 'DbSchedulerCustomizer'`（logLogic 参数 2）
UI 4.6.0/5.0.0 的 `logLogic`/`logRepository` 仍注入旧版 `DbSchedulerCustomizer`，而 db-scheduler 17.0.0 starter 已改用 `DbSchedulerOverrides`，不再注册该 bean。
**解**：`DbSchedulerConfig` 补空实现 bean（接口全 default 方法返回 `Optional.empty()`）；UI 自动用注入的 primary DataSource 兜底。经反编译核实 `DbSchedulerConfigurationSupport.resolveOverrides(overrides, customizer)` 在 overrides 存在时会忽略 customizer，仅打一条 warn，不影响主调度器配置。

### 故障 3：历史表始终 0 条
根因：**4.6.0 不含写入器**，`history=true` 只开读取端，历史写入需额外 `io.rocketbase.extension:db-scheduler-log`。
**解**：升级到 **5.0.0**（内置 `LogSchedulerListener`，`AbstractSchedulerListener`，由 db-scheduler starter 自动收集挂载）。

### 故障 4：配置前缀变更
5.0.0 把日志配置前缀从 `db-scheduler-log.*` 改为 `db-scheduler-ui.log.*`（旧前缀废弃，`LegacyLogPropertyEnvironmentPostProcessor` 会告警提示迁移）。
**解**：yml 改用 `db-scheduler-ui.log.enabled` + `db-scheduler-ui.log.table-name`。

### 故障 5：任务 API 返回 401
`/db-scheduler-api/tasks` 返回 `未登录，请重新登录`。两层放行缺一不可；本例因启动时加载的是**重编前的旧 class**（`SaTokenWebConfig.class` 晚于进程启动落盘）导致。
**解**：确认 `SaTokenWebConfig.class` 已含放行路径并重启。

### 故障 6：`ClassNotFoundException: ScheduledTask` 后接续 `Creating db-scheduler ... tasks from context: []`
根因：**IDEA Build 与 Run 时序竞争**——JVM 先启动开始扫描 `target/classes`，IDEA 晚约 1 秒才把 class 落盘，导致启动时加载空/残缺产物（缺 entity、缺 mapper、缺 Task、缺配置类），表现为实体不存在、`No MyBatis mapper was found`、任务列表为空、customizer bean 缺失。
**解**：先 **Build → Build Project** 待编译完成，再 Run。产物完整性核对：22 个源文件 → 23 个 class（含内部类），一一对应。

---

### 故障 7：第二个 SaInterceptor 导致直连 `/db-scheduler` 仍 401

`QuartzApplication` 扫描了 `com.cqcnihao.bigx.common`，激活 `AuthClientAutoConfiguration` 的**第二个 SaInterceptor**（`order(10)`，拦截 `/**` 强制 `StpUtil.checkLogin()`）。`SaTokenWebConfig` 的放行只作用于它自己那个拦截器；两个拦截器串联，第二个仍抛 `NotLoginException` → 401。
**解**：用项目标准扩展点 `SaInterceptorCustomizer` 把 db-scheduler 路径加入**第二个**拦截器的排除项（big-auth / big-flow 同款用法）。初期为服务内硬编码 `DbSchedulerUiAuthConfig`，现已收敛为 `big-web-common` 的 `ExternalResourceAutoConfiguration` + `ExternalResourceRegistry`，路径来源为 `sys_external_resource` 表（一期：下游两层动态化，网关仍静态）。

### 故障 8：入口路径三态——尾斜杠白屏、index.html 触发 `taskName=index.html` 404

iframe `src` 选择曾踩两个坑：
1. `/db-scheduler/`（尾斜杠）：big-quartz 静态处理器**不把目录解析到 index**，抛 `NoResourceFoundException`；`GlobalExceptionHandler` 又把它当"系统异常"返回 **HTTP 200 + 错误 JSON** → 白屏却看似"成功"。
2. `/db-scheduler/index.html`：静态能 200 打开，但该 SPA 路由含 `/:taskName`、`/:taskName/page/:page`，会把 base 之后的路径段当任务名；载在 `index.html` 时 `taskName=index.html`，`/db-scheduler-api/tasks/details` 每轮轮询都报 `404 No tasks found for taskName: index.html`。
- 路径实测：`/db-scheduler/` → 200 `application/json`（系统繁忙）；`/db-scheduler` 与 `/db-scheduler/index.html` → 200 `text/html`。
**解**：iframe 入口用 **`/db-scheduler`**（无尾斜杠、无 index.html）→ 路由为 `/`（首页任务列表）。注：`context-path.js` 仅设置 `window.CONTEXT_PATH` 用于拼 API base，与入口路径无关。
> 顺带发现（既有问题）：`GlobalExceptionHandler` 对 `NoResourceFoundException` 返回 200，会掩盖真实 404，建议改为 404。

### 故障 9：全局 `ResultResponseAdvice` 包装破坏 db-scheduler-ui 契约 → 页面空白

页面白屏，但下游日志显示 JS 已执行、`config` / `tasks/all` 均 200。根因是 `big-web-common` 的 `ResultResponseAdvice`（`@RestControllerAdvice`，无差别把 JSON 返回包装为 `Result.success(data)`）把 db-scheduler-ui 的 REST 响应又套了一层 `{"code":"200","data":{...}}`，而 UI 前端按**原始结构**解析：

- `tasks/all` 期望裸 `{numberOfItems, items}`；列表组件是 infiniteQuery，直接 `pages.map(E => E.items.map(...))`。拿到 `{code,data}` 后 `E.items` 为 `undefined` → `undefined.map` 抛 TypeError → **React 整树崩溃 → 白屏**。
- `config` 同样被包成 `{code,data}`，`"showHistory" in body` 恒为 false（次要，导致历史开关失效）。
- 与加密无关：`SmEncryptResponseBodyAdvice` 按注解 opt-in，UI 控制器未标注 → 不加密、不参与。
- 包装形态实测：`GET /db-scheduler-api/config` → `{"code":"200","data":{"showHistory":true,"readOnly":false},"message":"操作成功","success":true,...}`。
**解**：`ResultResponseAdvice.supports()` 增加**第三方 UI 包豁免**——控制器所在包前缀命中 `no.bekk.dbscheduler` 时返回 `false`，body 原样序列化；其它服务无此包，零影响。

```java
private static final String[] EXCLUDE_PACKAGE_PREFIXES = {"no.bekk.dbscheduler"};
// supports() 中：
Class<?> declaringClass = returnType.getContainingClass();
if (declaringClass != null && declaringClass.getPackageName().startsWith("no.bekk.dbscheduler")) {
    return false; // 原样返回，不包 Result
}
```

> 需**重启 big-quartz** 生效（运行中 JVM 仍加载旧类）。修复后 `config` 应返回裸 `{"showHistory":true,"readOnly":false}`，`tasks/all` 返回裸 `{numberOfItems, items}`。

---

## 六、最终验证结果

| 验证项 | 结果 |
|---|---|
| UI 页面 `/db-scheduler` | ✅ 200 HTML（路由 `/` 首页；渲染见故障 9） |
| UI 渲染 | ✅ 修复故障 9（豁免响应包装）后，任务列表正常显示 `db-scheduler-demo-heartbeat` |
| 任务 API `/db-scheduler-api/tasks` | ✅ 200（401 已消除） |
| 历史表 `db_scheduler_execution_logs` | ✅ 持续新增记录，`succeeded=1` 带耗时 |
| 调度表 `db_scheduler_tasks` | ✅ `last_success` 滚动更新（UTC 存储） |
| Quartz 隔离 | ✅ `scheduled_execution_logs` 历史数据不受影响 |
| 双调度器并存 | ✅ `BigxScheduler_Worker-*` 与 `db-scheduler-pool-*` 各自运行 |
| 网关鉴权（无 Cookie） | ✅ `GET https://127.0.0.1:8443/db-scheduler/` → 401 `缺少访问令牌` |
| 网关转发（带 Cookie） | ✅ 网关日志显示请求被转发至 big-quartz（非 401） |
| UI 静态资源 | ✅ `/db-scheduler`（应用页）、`js/context-path.js`、`assets/*.js`、`*.css`、`favicon.svg` 均 200 |
| API 响应契约 | ✅ `no.bekk.dbscheduler` 控制器豁免 `Result` 包装，`tasks/all` / `config` 返回裸 JSON（重启生效） |
| 外来资源登记表 | ✅ 手动执行脚本，三库均已建表并写入记录：`cqc_db` / `big_business` / `flowable`；`db-scheduler-ui` = `PERM + quartz:log:list` |
| 动态白名单加载 | ✅ 启动日志「生效规则 2 条（PERM + quartz:log:list）」；无凭证直连 401、无该权限 403、有权限 200 |

访问地址：
- 直连：`http://127.0.0.1:8083/db-scheduler`
- 走网关（前端 iframe）：前端「调度中心 → 调度器面板」

> 注：入口用 `/db-scheduler`（不要加尾斜杠、也不要用 `index.html`，见故障 8）。

---

## 七、文件清单

| 文件 | 改动 |
|---|---|
| `big-quartz/pom.xml` | 新增 `db-scheduler-spring-boot-4-starter:17.0.0`、`db-scheduler-ui-spring-boot-4-starter:5.0.0` |
| `big-quartz/.../config/DbSchedulerConfig.java` | `DbSchedulerOverrides`（UTC + 调度器名）+ 空 `DbSchedulerCustomizer` |
| `big-quartz/.../task/DbSchedulerDemoTask.java` | 示例循环任务（每 30s），验证自动收集链路 |
| `big-quartz/.../controller/TaskController.java` | bean 名改 `quartzTaskController` 避撞名 |
| `big-quartz/src/main/resources/application.yml` | 顶层 `db-scheduler.*` + `db-scheduler-ui.*` + 网关放行 |
| `big-web-common/.../config/SaTokenWebConfig.java` | `LOGIN_EXCLUDES` 追加 UI 两路径 |
| `scripts/sql/db_scheduler_tasks.sql` | 调度表 DDL |
| `scripts/sql/db_scheduler_execution_logs.sql` | 历史表 DDL |
| `big-gateway/.../filter/SaTokenAuthGlobalFilter.java` | db-scheduler 路径 Cookie 兜底（`DB_SCHED_TOKEN`）+ 校验后注入 `Authorization` 头供下游识别身份 |
| `big-gateway/src/main/resources/application.yml` | 新增独立路由 `big-quartz-db-scheduler` |
| `big-web-common/.../external/ExternalResourceProperties.java`（新增） | 外部资源白名单配置（开关 / 刷新间隔） |
| `big-web-common/.../external/ExternalResourceRegistry.java`（新增） | 从 `sys_external_resource` 加载快照，定时刷新，失败沿用上次快照（首次失败不放行） |
| `big-web-common/.../external/ExternalResourceAutoConfiguration.java`（新增） | 仅装配注册表 |
| `scripts/sql/sys_external_resource.sql`（新增） | 外来资源登记表 DDL + db-scheduler 记录（`PERM + quartz:log:list`） |
| `scripts/sql/sys_external_resource_permission.sql`（新增） | 一次性迁移（**已执行**）：老库增加 `permission_code` 列并升级 db-scheduler 记录；新建库无需执行 |
| `big-web-common/.../advice/ResultResponseAdvice.java` | `supports()` 豁免 `no.bekk.dbscheduler` 包，避免包装第三方 UI 响应 |
| `bigxvue/src/stores/auth.js` | 同步 / 清理 `DB_SCHED_TOKEN` Cookie |
| `bigxvue/src/router/index.js` | 新增「调度器面板」路由 |
| `bigxvue/src/views/quartz/DbScheduler.vue`（新增） | iframe 内嵌管理台 `/db-scheduler` |
| `bigxvue/vite.config.js` | dev 代理追加 `/db-scheduler`、`/db-scheduler-api` |

---

## 八、遗留与注意

- [ ] `db-scheduler-ui` 升级到 5.0.0 后，若后续再升级 db-scheduler 需同步核对 UI starter 兼容性（二者 API 存在代沟，本次靠空 `DbSchedulerCustomizer` 桥接）
- [ ] `DbSchedulerCustomizer` 空 bean 在 UI 未来版本移除旧 API 依赖后可删除
- [ ] 生产环境需确保 `DB_SCHEDULER_ENABLED` / `DB_SCHEDULER_UI_ENABLED` 按需控制；UI 管理台建议生产只读或加访问控制
- [ ] IDEA 本地运行务必先 Build 完成再 Run，避免产物落盘时序竞争导致类缺失
- [x] ~~**直连 8083 匿名**~~：已改为网关注入 `Authorization` + 下游 `PERM` 校验，直连无凭证 → 401、无权限 → 403（见第九节）
- [x] ~~**共享白名单债务**~~：db-scheduler 两路径已从 `SaTokenWebConfig.LOGIN_EXCLUDES` 移出，改由 `sys_external_resource` 驱动（见第九节）；`LOGIN_EXCLUDES` 现仅保留系统级白名单（登录 / 文档 / 探针）
- [ ] **二期：网关动态化**：网关 `SaTokenAuthGlobalFilter` 对 db-scheduler 的路径判断仍为静态，建议改为从 big-auth 内部 API 或 Nacos 共享配置拉取（与第九节的表同源）
- [ ] **`GlobalExceptionHandler` 返回 200 掩盖 404**：对 `NoResourceFoundException` 应返回 404，建议单独修复
- [ ] **Cookie 安全属性**：`DB_SCHED_TOKEN` 非 `HttpOnly`、无 `Secure`、`path=/`；生产 HTTPS 建议加 `Secure`，并评估 CSRF（当前 `SameSite=Lax` 可挡大部分），`path` 可按需收窄
- [ ] **SPA 深链刷新**：入口固定 `/db-scheduler`；若用户在 SPA 内进入 `/:taskName` 后刷新（如 `/db-scheduler/foo`），静态层会 404，需加 SPA 回退到 `index.html`
- [ ] **响应包装豁免硬编码**：`ResultResponseAdvice` 以 `no.bekk.dbscheduler` 包前缀做豁免；若后续再接入其他第三方 UI，建议改为可配置的排除包/路径列表
- [ ] **表结构变更需手工同步**：`sys_external_resource` 由人工执行脚本建表/迁移（当前 `cqc_db`、`big_business`、`flowable`），程序不自动建表；后续加列需三库同步执行
- [x] ~~**`ANON` 规则变更需重启**~~：`ANON` 已下线（仅 `LOGIN`/`PERM`），第①层改为规则实时匹配、不再有启动期排除清单，改表 ≤30s 对两种模式均生效
- [x] ~~**`http_methods` 列未生效**~~：已从 DDL 与三库删除该列，避免"配了限方法、实际全方法放行"的误判

---

## 九、外来资源白名单入库（一期）

> 演进：原先第三方 UI 的放行路径硬编码在三处（下游两层 + 网关）。一期把**下游**改为由数据库登记表驱动（实际只落第①层，第②层天然一致无需排除）——新增/下线第三方资源只改表，无需改代码发版；网关保持静态（二期再动态化）。

### 9.1 数据模型（`scripts/sql/sys_external_resource.sql`）

```sql
CREATE TABLE sys_external_resource (
    id              BIGINT        NOT NULL AUTO_INCREMENT,
    resource_code   VARCHAR(64)   NOT NULL,                      -- 唯一编码
    resource_name   VARCHAR(128)  NOT NULL,
    target_service  VARCHAR(64)   NOT NULL,                      -- 归属服务(spring.application.name)，* = 全部
    path_patterns   VARCHAR(1024) NOT NULL,                      -- Ant 路径，逗号分隔
    auth_mode       VARCHAR(16)   NOT NULL DEFAULT 'LOGIN',      -- LOGIN / PERM
    permission_code VARCHAR(64)   DEFAULT NULL,                  -- auth_mode=PERM 时必填
    enabled         TINYINT       NOT NULL DEFAULT 1,
    remark          VARCHAR(255)  DEFAULT NULL,
    created_time    DATETIME      DEFAULT CURRENT_TIMESTAMP,
    updated_time    DATETIME      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_resource_code (resource_code),
    KEY idx_service_enabled (target_service, enabled)
);
```

`auth_mode` 两态（外来资源**一律要求登录**）：

| 值 | 含义 | 下游行为 |
|---|---|---|
| `LOGIN` | 仅需登录 | 第①层 `checkLogin` |
| `PERM` | 登录 + 权限 | 第①层 `checkLogin` + `checkPermission(permission_code)` |

> 历史值 `ANON`（匿名放行）已下线：与"只有具备权限的人才能访问"的目标冲突，且第②层拦截器天然要求登录、
> 无法真正匿名；读到 `ANON` 时按 `LOGIN` 处理。

初始记录：

| resource_code | target_service | path_patterns | auth_mode | permission_code | enabled |
|---|---|---|---|---|---|
| `db-scheduler-ui` | `big-quartz` | `/db-scheduler/**,/db-scheduler-api/**` | `PERM` | `quartz:log:list` | 1 |

### 9.2 运行时组件（`big-web-common/.../external/`）

| 类 | 职责 |
|---|---|
| `ExternalResourceProperties` | `enabled / refresh-seconds`（无兜底配置） |
| `ExternalResourceRegistry` | 启动加载 + 定时刷新；`AtomicReference<List<Rule>>` 快照；`AntPathMatcher` 路径匹配 |
| `ExternalResourceAutoConfiguration` | 仅装配注册表（第②拦截器不需要排除清单） |

关键设计：

- **过滤**：`enabled=1` 且 `target_service = 本服务 OR '*'`，按 `auth_mode` 两态处理；`ANON` 历史值按 `LOGIN` 处理；
- **内容校验**：拒绝 `/**`、`/*` 等整站放行模式；`PERM` 缺 `permission_code` 直接忽略并报错；**未知 `auth_mode`（如拼错的 `PERMM`）按 `LOGIN` 处理并 WARN 一次**，避免"权限校验被悄悄跳过"；
- **失败即拒绝（无兜底）**：查询异常 → 优先沿用上次快照；**首次即失败 / 表存在但无本服务记录 → 不放行任何外来资源（fail-closed）**，避免"删行不生效""库一挂就放行"；同一错误只 WARN 一次（堆栈见 DEBUG）；**不提供 `bootstrap-*` 兜底配置**；
- **刷新**：守护线程每 `refresh-seconds` 秒重载，改表 ≤30s 生效。

### 9.3 接入点

| 层 | 位置 | 接入方式 |
|---|---|---|
| 网关 | `SaTokenAuthGlobalFilter` | 校验 token（Header 或 `DB_SCHED_TOKEN` Cookie）后，**注入 `Authorization` 头**并转发 |
| 第①拦截器 | `SaTokenWebConfig.addInterceptors` | 一律 `checkLogin`；命中 `PERM` 规则再 `checkPermission` |
| 第②拦截器 | big-common（order 10） | **无需接入**：外来资源都要求登录，与其默认逻辑一致，不再提供排除清单 |

为什么要网关注入：SPA 只带 Cookie、下游 `sa-token.is-read-cookie=false` 只读 `Authorization` 头；不注入则下游无法识别身份，只能匿名放行。

原服务内硬编码类 `DbSchedulerUiAuthConfig` 已删除，由上述通用机制取代。

### 9.4 配置（`big-quartz/application.yml`）

```yaml
big:
  external-resource:
    enabled: ${BIG_EXTERNAL_RESOURCE_ENABLED:true}
    refresh-seconds: ${BIG_EXTERNAL_RESOURCE_REFRESH_SECONDS:30}
```

> 注册表**默认装配**（`enabled` 缺省视为 `true`），各服务按自身 `spring.application.name` 过滤记录；
> 因此**每个有主库的服务都要有这张表**，否则查不到规则 → 不放行任何外来资源。
> 关闭方式：`big.external-resource.enabled: false`（该服务不再装配注册表）。
> **无兜底配置**：DB 不可用时不放行（fail-closed），不再提供 `bootstrap-patterns/permission`。

### 9.5 运维操作

```sql
-- 新增（仅登录）
INSERT INTO sys_external_resource(resource_code,resource_name,target_service,path_patterns,auth_mode,enabled)
VALUES('xxx-ui','XXX 管理台','big-quartz','/xxx/**,/xxx-api/**','LOGIN',1);

-- 新增（登录 + 权限）
INSERT INTO sys_external_resource(resource_code,resource_name,target_service,path_patterns,auth_mode,permission_code,enabled)
VALUES('yyy-ui','YYY 管理台','big-quartz','/yyy/**,/yyy-api/**','PERM','quartz:log:list',1);

-- 下线
UPDATE sys_external_resource SET enabled=0 WHERE resource_code='xxx-ui';
```

改完等 ≤30s 自动生效；立即生效可重启或调小 `refresh-seconds`。

**多库部署（手动建表，已执行）**：注册表用各服务的**主数据源**查询，表要建在各自主库：

| 服务 | 主库 | 状态 |
|---|---|---|
| big-quartz | `cqc_db` | ✅ |
| big-auth | `cqc_db` | ✅（复用） |
| big-business | `big_business` | ✅ |
| big-flow | `flowable` | ✅ |

```powershell
# 幂等脚本，替换库名即可（示例：big_business）
cmd /c "F:\mysql-8.0.23\bin\mysql.exe -h127.0.0.1 -P3306 -ucqcnihao -pcqcnihao big_business < D:\bigxweb\scripts\sql\sys_external_resource.sql"
```

> 脚本会连带写入 `db-scheduler-ui` 记录（`target_service=big-quartz`），在其它库中**不生效**（按服务名过滤），无需删除。

### 9.6 验证

```powershell
# 1) 数据
mysql -e "SELECT resource_code,auth_mode,permission_code,enabled FROM cqc_db.sys_external_resource"
# 2) 启动日志（重启 big-quartz 后）
# [external-resource] big-quartz 生效规则 2 条: [Rule[pattern=/db-scheduler/**, mode=PERM, permission=quartz:log:list], ...]
# 3) 无凭证直连 → 401（不再匿名）
curl.exe -s -o NUL -w "%{http_code}" http://127.0.0.1:8083/db-scheduler
# 4) 走网关：有 Cookie 且具备 quartz:log:list → 200；无该权限 → 403
```

实测结果（2026-12-13）：

| 场景 | 结果 |
|---|---|
| 三库建表 | ✅ `cqc_db` / `big_business` / `flowable` 均存在 `sys_external_resource`，记录一致（`PERM` / `quartz:log:list` / 启用） |
| big-quartz 生效规则 | ✅ 2 条，`mode=PERM, permission=quartz:log:list` |
| 直连 `:8083/db-scheduler` 无凭证 | ✅ 401 |
| 网关 + Cookie，具备 `quartz:log:list` | ✅ 200 |
| 网关 + Cookie，无该权限 | ✅ 403 |

### 9.7 现状与边界

- 表已建（`cqc_db`、`big_business`、`flowable`），`db-scheduler-ui` = `PERM + quartz:log:list`；其它库中的该记录 `target_service=big-quartz`，对它们不生效——这些服务查不到自己的记录 → 无生效规则，不放行任何外来资源。
- 网关的**路径清单**仍为静态（`WHITE_PREFIX` + db-scheduler 特判），但已注入 `Authorization`；二期再改为轮询 big-auth / Nacos。
- 第①层的 `LOGIN_EXCLUDES` 仅保留系统级白名单（登录 / 文档 / actuator 探针），不属于外来资源。
