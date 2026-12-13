# Hera 日志平台集成指南

> 目标：让日志从分散的本地文件，变成可按「服务 / 环境 / 业务字段 / 链路 ID」检索的结构化数据，
> 排障从「找罪证」变成「查答案」。

## 一、先明确一件事：Hera 客户端 SDK 需自行确认

Hera 是企业内部自建日志平台，**不是 Maven 中央仓库的公开组件**。文章中出现的：

```xml
<dependency>
    <groupId>com.hera</groupId>
    <artifactId>hera-log-spring-boot-starter</artifactId>
    <version>2.5.3</version>
</dependency>
```

这类坐标在本地仓库 `F:\maven\repository\com\hera`（已确认不存在）和中央仓库都没有。
**不要直接把示例坐标加进 pom**，否则编译会因依赖缺失而失败。

接入前需向中间件 / 运维团队确认：
1. 真实的私服坐标（`groupId:artifactId:version`）
2. Hera Agent 地址与端口
3. 接入方式：Agent 无侵入采集 / logback Appender / SDK starter（不同版本不同）
4. traceId 透传 Header 名称（文章示例为 `X-Hera-Trace-Id`）

## 二、本项目已完成的「日志规范层」（与 SDK 无关，是所有日志平台的前提）

无论最终用 Hera / ELK / Loki，日志要「可查」都必须先有结构化的上下文字段。本项目已具备并修正了这一层：

### 2.1 MDC 结构化字段

`TraceIdInterceptor`（`big-utils`）在每个请求开始写入 4 个 MDC 字段，结束清理：

| MDC key | 来源 | 用途 |
|---|---|---|
| `traceId` | 请求头 `X-Trace-Id`，无则生成 32 位 UUID | 跨服务链路串联（Hera 输入一个 traceId 看全链路） |
| `businessType` | `spring.application.name` | 按服务维度检索 |
| `env` | `spring.profiles.active` | 按环境维度检索（dev/test/prod） |
| `userId` | 请求头 `X-User-Id`（网关 `SaTokenAuthGlobalFilter` 从 token 解析后注入），无则 `unknown` | 按用户维度检索（Hera 自定义字段 userId 从此 MDC key 取值） |

> **为什么从 `X-User-Id` 头取，而不是 ThreadLocal / `UserContextHolder`**：
> 项目里没有 `UserContextHolder` 这类线程局部变量；登录用户 ID 在网关鉴权时由 `StpUtil.getLoginIdByToken(token)` 解析并写入 `X-User-Id` 头透传给下游（见 `SaTokenAuthGlobalFilter`）。
> 拦截器在请求入口即可从 header 拿到，比 ThreadLocal 更可靠（不受线程复用、异步、初始化顺序影响）。
> 登录请求本身是白名单、无 `X-User-Id`，故 userId 为 `unknown`（符合预期）。

关键修正（两个坑）：
1. MDC key 大小写：历史上写作大写 `TraceId`，而 pattern 用小写 `%X{traceId}`，导致该字段**一直输出为空**。现已统一为小写 `traceId`，`OperationLogAspect` 的 `MDC.get("TraceId")` 同步改为 `MDC.get("traceId")`。
2. **拦截器非 Spring Bean**：`TraceIdInterceptor` 在各模块 `WebMvcConfig` 里用 `new TraceIdInterceptor()` 创建（不是 Spring Bean），因此类上的 `@Value("${spring.application.name}")` **不会注入**，`businessType`/`env` 输出为空 `[]`。修复：改为构造器传参——`WebMvcConfig`（Spring Bean）用 `@Value` 拿到配置后 `new TraceIdInterceptor(applicationName, profile)`；`TraceIdInterceptor` 保留无参构造兜底（默认值 `unknown`/`dev`）。

### 2.2 日志 pattern 输出结构化字段

- 公共配置 `big-web-common/src/main/resources/web-common-defaults.yml`：

```yaml
logging:
  pattern:
    # %X{key:-default}：请求线程有 MDC 用 MDC；启动/定时等无 MDC 线程回退到 Spring 属性占位符。
    # ${...} 由 Spring Boot 在初始化日志系统时解析（已实测生效），使启动日志也带服务名/环境。
    # userId 无 MDC（启动/白名单/定时任务）时回退 unknown。
    console: "%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level [%X{businessType:-${spring.application.name:unknown}}] [%X{env:-${spring.profiles.active:dev}}] [%X{traceId}] [%X{userId:-unknown}] %logger{36} - %msg%n"
```

- 独立配置 `big-flow/src/main/resources/logback-spring.xml`：同样加入 `%X{businessType} %X{env} %X{traceId}`，并用 `<springProperty>` + 默认值回退（已实测生效）：
```xml
<springProperty scope="context" name="APP_NAME" source="spring.application.name" defaultValue="unknown"/>
<springProperty scope="context" name="APP_ENV" source="spring.profiles.active" defaultValue="dev"/>
<property name="LOG_PATTERN" value="... [%X{businessType:-${APP_NAME}}] [%X{env:-${APP_ENV}}] [%X{traceId}] [%X{userId:-unknown}] ..."/>
```

> **env 回退值必须统一为 `dev`**：big-flow 的 `application.yml` 未设 `spring.profiles.active`，但公共 `WebMvcConfig` 用 `@Value("${spring.profiles.active:dev}")` 把 `dev` 写进 MDC（请求日志为 `[dev]`）。若 logback 的 `APP_ENV` 回退写成 `default`，启动/无 MDC 日志就会变成 `[default]`，导致同一模块 env 分裂（实测踩过）。现已把 `defaultValue` 改为 `dev`，与公共 pattern 和 WebMvcConfig 完全一致。

- 独立配置 `big-gateway/src/main/resources/logback-spring.xml`：结构与 big-flow 相同（`<springProperty>` + `%X{key:-default}`）。网关原本用 Spring Boot 默认格式、且**不依赖 `big-web-common`**，故必须自带 logback 配置；env 回退同为 `dev`（与其它模块一致）：

```xml
<include resource="org/springframework/boot/logging/logback/defaults.xml"/>
<property name="LOG_PATH" value="logs/big-gateway"/>

<springProperty scope="context" name="APP_NAME" source="spring.application.name" defaultValue="unknown"/>
<springProperty scope="context" name="APP_ENV"  source="spring.profiles.active"  defaultValue="dev"/>

<property name="LOG_PATTERN"
          value="%d{yyyy-MM-dd HH:mm:ss.SSS} [%thread] %-5level [%X{businessType:-${APP_NAME}}] [%X{env:-${APP_ENV}}] [%X{traceId}] [%X{userId:-unknown}] %logger{50} - %msg%n"/>

<!-- CONSOLE + INFO_FILE/WARN_FILE/ERROR_FILE 三个按级别滚动的文件 appender，pattern 均引用 ${LOG_PATTERN} -->
```

效果示例：

```
# 登录后的请求线程（userId 来自网关注入的 X-User-Id）
2026-12-13 10:57:25.557 [http-nio-8081-exec-8] INFO [big-auth] [dev] [big-gateway-5c2f...] [1] RequestLogInterceptor - >>> 请求开始
# 登录请求本身（白名单，无 X-User-Id → userId 回退 unknown）
2026-12-13 10:57:24.475 [http-nio-8081-exec-7] INFO [big-auth] [dev] [big-gateway-3083...] [unknown] RequestLogInterceptor - <<< 请求完成
# 启动/定时任务线程（无 MDC，businessType/env 回退到 Spring 配置，traceId 为空、userId 为 unknown）
2026-12-12 10:00:00.123 [main] INFO [big-business] [dev] [] [unknown] BusinessApplication - Starting...
```

**验证注意**：此 yml 在 `big-web-common` 模块，改动后必须 `mvn -o -pl big-web-common -am install -DskipTests` 安装到本地仓库才会对 `spring-boot:run` 生效（后者读本地仓库 jar，不是源码 target/classes）；IDEA 启动读各模块 `target/classes`，需 `copy` yml 到 `big-web-common/target/classes` 或触发 Maven resource 刷新。曾用未 install 的旧 jar 验证，误判为 pattern 被破坏，实际是旧配置没生效。

Hera 采集后即可按 `businessType=big-ai`、`env=dev`、`traceId=a1b2...`、`userId=1` 检索。

### 2.3 traceId 跨服务透传

- 网关 `TraceIdGlobalFilter`（`order=-200`，早于鉴权 `-100`）是链路**起点**：优先复用上游传入的 `X-Trace-Id`，缺失时生成 `big-gateway-<UUID>`，回写请求头透传给下游；同时把 traceId 写入 MDC（`doOnEach` 逐信号重绑、`doFinally` 清理，适配 WebFlux 跨线程），使网关自身请求日志也带 traceId
- 网关 `SignRequestGatewayFilterFactory` 通过 exchange 属性 `TraceIdGlobalFilter.TRACE_ID_ATTR` **复用同一 traceId**（不再自行生成，避免网关日志与下游收到的不一致），并随签名头一起下发
- 网关 `SaTokenAuthGlobalFilter`（`order=-100`）从 token 解析 userId 并注入 `X-User-Id` 头；下游 `TraceIdInterceptor` 读该头写入 MDC `userId`，按用户维度贯穿全链路
- 下游 `TraceIdInterceptor` 优先读 `X-Trace-Id` Header，贯穿全链路
- `GatewayValidationFilter` 要求 `X-Trace-Id` 必带，链路不会断

> 注意：WebFlux 是响应式跨线程执行，MDC 不会自动跟随线程，故 `TraceIdGlobalFilter` 用 `Mono.defer` 订阅时写入、`doOnEach` 每个信号重绑、`doFinally` 清理；不能像 servlet 侧那样只靠拦截器一次性 `MDC.put`。

> 注意：接入 Hera 时若它要求 `X-Hera-Trace-Id`，需在网关层增加该 Header 的透传/映射，
> 保持全链路 Header 名一致（文章强调这是最常见的链路断裂原因）。

### 2.4 各模块日志方案对比

| 模块 | 类型 | pattern 来源 | traceId 生成 | 实测输出（服务/环境/traceId/userId） |
|---|---|---|---|---|
| big-business | Servlet | `web-common-defaults.yml`（公共） | `TraceIdInterceptor` | `[big-business] [dev] [big-gateway-xxx] [1]` |
| big-auth | Servlet | `web-common-defaults.yml`（公共） | `TraceIdInterceptor` | `[big-auth] [dev] [big-gateway-xxx] [1]`（登录请求 `[unknown]`） |
| big-ai | Servlet | `web-common-defaults.yml`（公共） | `TraceIdInterceptor` | `[big-ai] [dev] [big-gateway-xxx] [1]` |
| big-quartz | Servlet + 调度 | `web-common-defaults.yml`（公共） | `TraceIdInterceptor`（HTTP）/ 调度线程无 MDC | 启动 `[big-quartz] [dev] [] [unknown]` |
| big-flow | Servlet（Flowable） | 独立 `logback-spring.xml` | `TraceIdInterceptor` | `[big-flow] [dev] [big-gateway-xxx] [1]` |
| big-gateway | **WebFlux** | 独立 `logback-spring.xml` | `TraceIdGlobalFilter`（链路起点） | `[big-gateway] [dev] [big-gateway-xxx] [unknown]`（网关侧不承载 userId） |

要点：
- **Servlet 类模块**共用 `big-web-common` 的公共 pattern，改一处即全生效（需 `install` 到本地仓库）。
- **big-flow / big-gateway** 因特殊原因（Flowable / WebFlux、不依赖 big-web-common）各自维护 `logback-spring.xml`，但 pattern 与公共版一致，字段语义统一。
- **定时任务线程**（`BigxScheduler_Worker-*`）没有请求上下文，traceId 为空、服务名/环境靠 `<springProperty>` 回退，这是预期行为；如需为 Job 追踪，可在 Job 执行器里生成短期 traceId 并放入 MDC。

## 三、接入真实 Hera SDK 的步骤（拿到准确坐标后）

1. 在根 `pom.xml` 的 `dependencyManagement` 加入 Hera BOM / 版本管理（按私服文档）。
2. 在需要采集的模块（或 `big-web-common` 统一传递）加入真实 starter 依赖。
3. 在 `application.yml` 增加配置（字段名以实际 SDK 为准，以下按文章示例）：

```yaml
hera:
  log:
    agent-address: ${HERA_AGENT_ADDR:}       # 必填，多地址逗号分隔
    level: INFO
    custom-fields:
      - key: businessType
        value: ${spring.application.name}
      - key: env
        value: ${spring.profiles.active:dev}
  trace:
    enabled: true
    sampling-rate: 1.0
    trace-id-header: X-Hera-Trace-Id          # 需与网关透传 Header 一致
```

4. 若 SDK 提供 `HeraCustomFieldProvider` 扩展点，**从 MDC 取值**（本项目已把 4 个结构化字段写入 MDC），
   不要另建 ThreadLocal / `UserContextHolder`（项目里没有该类，且线程绑定在异步/初始化场景下不可靠）。
   待拿到真实 SDK 坐标后，userId 自定义字段实现模板：

```java
@Component
public class HeraUserIdProvider implements HeraCustomFieldProvider {
    @Override
    public String getValue() {
        // MDC 由 TraceIdInterceptor 在每个请求入口写入，结束清理；
        // 无请求上下文（启动/定时任务/登录白名单）时回退 unknown
        String userId = MDC.get(TraceIdInterceptor.USER_ID_KEY);
        return (userId == null || userId.isEmpty()) ? "unknown" : userId;
    }
}
```

   Hera 配置里加上自定义字段：

```yaml
hera:
  log:
    custom-fields:
      - key: userId
        provider: heraUserIdProvider   # 字段名/bean 名以实际 SDK 为准
```

5. 网关层保证 trace Header 透传；验证：一个请求经过网关 + 2 个服务，
   在 Hera 控制台输入同一 traceId 能看到完整链路。

## 四、验证清单

| 检查项 | 方法 | 预期 |
|---|---|---|
| MDC 字段输出 | 启动任一 Web 模块，发一个登录后的请求 | `[big-auth] [dev] [a1b2...] [1]` 四个字段非空 |
| 启动日志字段 | 看 `Starting XxxApplication` 那行 | `[big-auth] [dev] [] [unknown]`——前两个回退到 Spring 配置，traceId 空、userId unknown（无请求） |
| 登录请求 userId | 看 `/auth/login` 的日志 | `[unknown]`——登录白名单无 `X-User-Id`（预期） |
| 网关请求日志 | 访问网关，看 `TraceIdGlobalFilter` 的请求开始/完成日志 | `[big-gateway] [dev] [big-gateway-<UUID>] [unknown] ... >>> 请求开始` |
| 上游 traceId 复用 | 带 `X-Trace-Id: xxx` 请求网关 | 网关日志与下游均使用 `xxx`，不被覆盖 |
| traceId 透传 | 经网关调用下游，比对请求头与日志 traceId | 全链路一致 |
| userId 透传 | 登录后访问下游接口，看日志 userId | 与 `X-User-Id` 头一致（如 `[1]`），登录请求为 `[unknown]` |
| 跨服务检索 | Hera 控制台输入 traceId | 展示所有相关服务日志时间线 |
| 业务字段检索 | 按 `businessType` / `env` / `userId` 过滤 | 精确命中对应服务/环境/用户日志 |

### 4.1 已完成的实测记录

| 链路 | 网关 traceId | 下游 traceId | 结论 |
|---|---|---|---|
| gateway → big-auth `/auth/me` | `big-gateway-90b71c35-...` | `big-gateway-90b71c35-...` | 一致 ✓ |
| gateway → big-auth `/auth/dict/all` | `big-gateway-abc282cb-...` | `big-gateway-abc282cb-...` | 一致 ✓ |
| gateway → big-business `/api/order/page` | `big-gateway-29a56170-...` | `big-gateway-29a56170-...` | 一致 ✓ |

三个核心服务的请求日志、DB SQL（MyBatis）、数据权限（`DataScopeInterceptor`）、权限查询（`AuthScopeJdbc`）均带同一条 traceId，证明 `X-Trace-Id` 透传与 MDC 绑定全链路有效。

userId 字段实测（2026-12-13，big-auth）：

| 场景 | 日志 userId | 说明 |
|---|---|---|
| `POST /auth/login` | `[unknown]` | 登录是白名单，网关不注入 `X-User-Id`，符合预期 |
| 登录后 `GET /auth/dict/all` | `[1]` | 网关注入 `X-User-Id: 1`，`TraceIdInterceptor` 写入 MDC，SQL/日志全程带 `[1]` |

## 五、排障要点（来自文章）

| 现象 | 原因 | 解决 |
|---|---|---|
| 日志缺字段 | Provider 未注册 Bean / MDC key 大小写不一致 | 确认拦截器已注册、pattern 与 MDC key 大小写一致（本项目已统一小写 `traceId`） |
| `businessType`/`env` 输出空 `[]` | 拦截器用 `new` 创建、非 Spring Bean，类上 `@Value` 不注入 | 改为 `WebMvcConfig` 用 `@Value` 取值后经构造器传入（本项目已修复） |
| 链路断裂 | Header 未透传或各服务 Header 名不一致 | 统一 Header 名，网关保证透传 |
| 异步线程日志丢 traceId | 线程池不继承 MDC | 用 TransmittableThreadLocal 或在提交任务前把 traceId 带入任务 |
| 采集影响性能 | DEBUG 日志过多 / 队列过小 | 生产提高日志级别、调大 async-queue-size |
| **WebFlux 网关 traceId 为空** | WebFlux 跨线程，MDC 不随线程传播 | 用 `TraceIdGlobalFilter` 的 `Mono.defer` + `doOnEach` 逐信号重绑 + `doFinally` 清理（本项目已实现） |
| 网关与下游 traceId 不一致 | 网关两个 filter 各自生成 traceId | `SignRequestGatewayFilterFactory` 复用 `TraceIdGlobalFilter.TRACE_ID_ATTR`，全网关只生成一次（本项目已修复） |
| 改动公共 yml 后不生效 | `spring-boot:run` 读本地仓库旧 jar | `mvn -o -pl big-web-common -am install -DskipTests`；IDEA 需刷新 `target/classes` |
| 日志"重复打印" | 多数为复制粘贴重复 | 毫秒时间戳完全相同即同一行被复制；核对日志文件实际行数 |
| `userId` 恒为 `[unknown]` | 请求头无 `X-User-Id` 或拦截器未更新 | 确认网关 `SaTokenAuthGlobalFilter` 已注入该头、`big-utils` 的 `TraceIdInterceptor` 已加 userId 写入且各模块 classpath 已刷新；登录白名单请求为 unknown 属正常 |
| 同一模块 env 出现 `default` / `dev` 两种 | 独立 logback 的 `APP_ENV` 回退值与 `WebMvcConfig` 的 `@Value(...:dev)` 不一致 | big-flow / big-gateway 的 `springProperty APP_ENV` 回退统一为 `dev`（本项目已修复）；同步到 `target/classes` |

## 六、当前状态

- **已完成并实测**：日志规范层（MDC 4 字段 `traceId`/`businessType`/`env`/`userId` + pattern + traceId 统一 + 跨服务透传）、六个模块的结构化日志、网关 WebFlux 的 `TraceIdGlobalFilter` 链路起点、userId 按用户维度检索（登录后 `[1]`、登录请求 `[unknown]`）。
- **待确认**：Hera 私服坐标、Agent 地址、接入方式（需用户提供或查内部文档）。
- **未做**：直接添加 `com.hera:*` 依赖（坐标不存在，强行添加会编译失败）。
- **建议（非阻塞）**：生产环境关闭 SpringDoc（`springdoc.api-docs.enabled=false` / `springdoc.swagger-ui.enabled=false`）；把 MyBatis Mapper 包日志级别从 DEBUG 调高（当前全量打印 SQL，日志量大）；`GatewayValidationFilter` 密钥、`big.encrypt` SM3/SM2 密钥、`SysUserPost` 缺 `@TableId` 需按需处理。

## 附录：本次涉及的文件清单

| 文件 | 变更 | 说明 |
|---|---|---|
| `big-web-common/src/main/resources/web-common-defaults.yml` | 修改 | 公共 console pattern，加 `[businessType] [env] [traceId] [userId]` |
| `big-flow/src/main/resources/logback-spring.xml` | 修改 | `<springProperty>` + 结构化 pattern（含 userId） |
| `big-gateway/src/main/resources/logback-spring.xml` | 新增 | 网关独立 logback（不依赖 big-web-common，含 userId 占位） |
| `big-gateway/.../gateway/filter/TraceIdGlobalFilter.java` | 新增 | WebFlux 链路起点：生成/复用 traceId、写 MDC、请求日志 |
| `big-gateway/.../gateway/filter/SignRequestGatewayFilterFactory.java` | 修改 | 复用 `TRACE_ID_ATTR`，不再自造 traceId |
| `big-utils/.../TraceIdInterceptor.java` | 修改 | MDC key 统一小写、构造器传参修复 `@Value` 不注入、新增 `userId` 写入/清理（取 `X-User-Id` 头） |
| 各模块 `WebMvcConfig.java` | 修改 | `@Value` 取值后构造器传入 `TraceIdInterceptor` |
| `OperationLogAspect` | 修改 | `MDC.get("TraceId")` → `MDC.get("traceId")` |
