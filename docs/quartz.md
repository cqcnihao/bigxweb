# Big-Quartz 模块建设全记录

> 从架构决策到全链路跑通的完整过程，包含所有踩过的坑和最终解决方案。

---

## 一、架构决策

### 1.1 需求背景

项目需要一个**动态可配置的定时任务调度系统**，要求：
- 数据库驱动：`scheduled_tasks`（任务注册表）+ `scheduled_execution_logs`（执行日志）
- 支持 Cron 表达式、并发控制、错失执行策略
- 前端可管理（增删改查、暂停恢复、手动触发）
- 执行日志完整记录，可审计

### 1.2 三种方案对比

| 方案 | 描述 | 优点 | 缺点 |
|---|---|---|---|
| A. 独立模块 `big-quartz` | 新建 Maven 模块，独立部署 | 边界清晰，解耦 | 需新增 Gateway 路由 + Sa-Token 权限数据源 |
| B. 挂 `big-business` | 在业务模块里加 Scheduler | 零路由成本 | 职责混乱，业务迭代影响调度稳定性 |
| C. 挂 `big-auth` | 在认证模块里加 | 已有 Mapper 可复用 | 系统管理域不应该包含调度 |

### 1.3 最终选择：方案 A — 独立 `big-quartz` 模块

理由：微服务架构原则，调度是横切关注点，不归属任何业务域。

---

## 二、技术栈对齐

### 2.1 项目现有技术栈（必须 100% 对齐）

```
Java 21 + Spring Boot 4.1.2
MyBatis-Plus 3.5.17  (extends AbstractRepository + IRepository)
Sa-Token 1.42.0      (@SaCheckLogin / @SaCheckPermission)
Quartz 2.5.2         (spring-boot-starter-quartz 自动装配)
Druid + MySQL 8.0    (JDBC JobStore)
Redis + Lettuce      (Sa-Token session 存储)
Nacos 服务发现        (@EnableDiscoveryClient)
国密 SM2/SM4 加密    (@SmEncrypt)
OpenAPI 3 / Knife4j  (@Tag / @Operation)
Gateway 签名校验      (GatewayValidationFilter)
```

### 2.2 Maven 父 POM 继承

```xml
<parent>
    <groupId>com.cqcnihao</groupId>
    <artifactId>big-web-common</artifactId>  <!-- 对齐 big-auth / big-business -->
</parent>
```

### 2.3 依赖清单

```xml
<!-- 核心框架 -->
spring-boot-starter-quartz    <!-- 关键！Quartz JDBC Store 自动装配 -->
spring-boot-starter-web
spring-boot-starter-validation

<!-- 数据层 -->
mybatis-plus-spring-boot3-starter
druid-spring-boot-3-starter
mysql-connector-j

<!-- Sa-Token -->
sa-token-spring-boot3-starter
sa-token-redis-jackson        <!-- Redis 会话存储 -->

<!-- 项目内部 -->
big-common      (Result, BusinessException, AuthStpInterface)
big-core        (BaseController)
big-encrypt     (@SmEncrypt 国密)
big-web-common  (GatewayValidationFilter, OperationLog)
big-license     (@Sign / @Verify 签名)

<!-- 工具 -->
lombok
knife4j-openapi3
nacos-discovery
```

---

## 三、目录结构

```
big-quartz/
├── pom.xml
├── src/main/java/com/cqcnihao/bigx/quartz/
│   ├── QuartzApplication.java           # 启动类
│   ├── config/
│   │   ├── QuartzConfig.java            # Quartz 空配置类（Spring Boot 自动装配）
│   │   ├── QuartzStartupRunner.java     # 启动时装载运行中任务
│   │   └── QuartzStpInterfaceImpl.java  # ⭐ Sa-Token 权限数据源（关键！）
│   ├── controller/
│   │   ├── TaskController.java           # /quartz/job 端点
│   │   └── ExecutionLogController.java   # /quartz/log 端点
│   ├── demo/
│   │   └── DemoTaskBean.java             # 内置测试 Bean
│   ├── dto/
│   │   ├── TaskDTO.java                  # 请求入参
│   │   ├── TaskVO.java                   # 任务返回
│   │   └── ExecutionLogVO.java           # 日志返回
│   ├── entity/
│   │   ├── ScheduledTask.java            # scheduled_tasks 映射
│   │   └── ScheduledExecutionLog.java    # scheduled_execution_logs 映射
│   ├── job/
│   │   ├── SpringReflectJob.java              # 并发任务
│   │   └── SpringReflectJobDisallowConcurrent.java  # 禁止并发任务
│   ├── mapper/
│   │   ├── ScheduledTaskMapper.java      # BaseMapper 零方法
│   │   ├── ScheduledExecutionLogMapper.java
│   │   └── QuartzAuthMapper.java         # ⭐ 查 sys_* 权限表
│   └── service/
│       ├── ScheduledTaskService.java     # extends IRepository
│       └── impl/
│           └── ScheduledTaskServiceImpl.java  # extends AbstractRepository
└── src/main/resources/
    ├── application.yml                   # 端口 8083
    └── schema.sql                        # (无，QRTZ_* 由 Spring Boot 自动建)
```

---

## 四、关键设计决策

### 4.1 Quartz JDBC JobStore 配置

Quartz 持久化到 `QRTZ_*` 表，Spring Boot 自动建表：

```yaml
spring:
  quartz:
    job-store-type: jdbc
    jdbc:
      initialize-schema: always    # 首次启动自动建 QRTZ_* 表
    properties:
      org.quartz.jobStore.class: org.springframework.scheduling.quartz.LocalDataSourceJobStore
      org.quartz.jobStore.isClustered: true     # 集群模式
      org.quartz.jobStore.clusterCheckinInterval: 10000
```

### 4.2 动态反射任务执行

invoke_target 格式：`beanName#methodName(args)`

```java
// SpringReflectJob 核心逻辑
String[] parts = invokeTarget.split("#", 2);
String beanName = parts[0];          // demoTaskBean
String methodWithArgs = parts[1];     // ping("hello", 42)

// 从 Spring 容器取 Bean
Object bean = applicationContext.getBean(beanName);
// 解析方法名和参数 → 反射调用
Method method = resolveMethod(bean, methodWithArgs);
Object result = method.invoke(bean, parsedArgs);
```

### 4.3 并发控制

```java
// Task.concurrent = 1  → SpringReflectJob（允许并发）
// Task.concurrent = 0  → SpringReflectJobDisallowConcurrent（@DisallowConcurrentExecution）
```

### 4.4 错失执行策略

```java
if ("立即执行一次".equals(misfire)) {
    cronBuilder.withMisfireHandlingInstructionFireAndProceed();
} else if ("放弃执行".equals(misfire)) {
    cronBuilder.withMisfireHandlingInstructionDoNothing();
} else if ("忽略并继续".equals(misfire)) {
    cronBuilder.withMisfireHandlingInstructionIgnoreMisfires();
}
```

### 4.5 启动自动装载

```java
// QuartzStartupRunner implements ApplicationRunner
// 启动时查 scheduled_tasks WHERE status=1，全部 scheduleJob
```

---

## 五、遇到的 Bug 与解决方案

### Bug #1：PowerShell Set-Content 写 Java 文件带 UTF-8 BOM → 编译报错

**现象**：`java: error: unmappable character for encoding UTF8`（或者 GBK 乱码）

**根因**：PowerShell 5.x 的 `Set-Content` 默认带 BOM，或者用系统默认编码（中文 Windows = GBK）

**解决**：统一用 .NET API 写文件：

```powershell
$utf8NoBom = New-Object System.Text.UTF8Encoding($false)
[System.IO.File]::WriteAllText($filePath, $content, $utf8NoBom)
```

### Bug #2：`SchedulerFactoryBeanCustomizer` 类不存在

**现象**：`import org.springframework.scheduling.quartz.SchedulerFactoryBeanCustomizer` 编译找不到

**根因**：Spring Boot 4.x 移除了这个类（Spring Boot 3.x 引入，4.x 又删了）

**解决**：`QuartzConfig.java` 简化为空类，依赖 Spring Boot 自动配置完成 Scheduler 初始化：

```java
@Configuration
public class QuartzConfig {
    // Spring Boot 自动装配完成 Scheduler + JobStore + DataSource 绑定
    // 自定义 JobFactory（让 Job 类能注入 Spring Bean）通过 @Component 实现
}
```

**额外改动**：删除遗留的 `AutowiringSpringBeanJobFactory`，直接用 Spring Boot 内置的 `SpringBeanJobFactory`，Job 类加 `@Component` 注解即可被 Spring 容器管理。

### Bug #3：`CronScheduleBuilder.withTimeZone()` 方法不存在

**现象**：`cronBuilder.withTimeZone(TimeZone.getDefault())` 编译报错

**根因**：Quartz 2.5.2 API 变更，方法改名叫 `inTimeZone()`

**解决**：

```java
// 2.5.2 正确写法
CronScheduleBuilder.cronSchedule(cron).inTimeZone(TimeZone.getDefault())
```

### Bug #4：前端 JobList.vue 中文乱码（GBK → UTF-8）

**现象**：页面显示 `璋冨害涓績涓績` 等 GBK 编码的乱码

**根因**：原文件以 GBK 编码保存，浏览器按 UTF-8 渲染

**解决**：重写文件为 UTF-8 无 BOM（用 Write 工具或 .NET API）

### Bug #5：sys_menu 插入中文乱码（PowerShell 终端）

**现象**：PowerShell 终端执行 INSERT 语句，Navicat 里看存的是乱码

**根因**：PowerShell 控制台编码问题，UTF-8 SQL 被误解析为 GBK

**解决**：写临时 SQL 文件，用 `mysql.exe source` 方式执行：

```powershell
$utf8NoBom = New-Object System.Text.UTF8Encoding($false)
[System.IO.File]::WriteAllText("$env:TEMP\menu_insert.sql", $sql, $utf8NoBom)
& mysql.exe -e "source $env:TEMP\menu_insert.sql"
```

### Bug #6：前端任务列表空（vite 缺代理）

**现象**：Network 里 `/quartz/job/page` 请求返回 index.html（SPA fallback），后端根本没收到请求

**根因**：`vite.config.js` 的 `proxy` 只配了 `/api`、`/auth`、`/crypto`，**漏掉了 `/quartz`**

**解决**：

```javascript
proxy: {
  '/quartz': {
    target: env.VITE_GATEWAY_URL || 'https://localhost:8443',
    changeOrigin: true,
    secure: false
  }
}
```

### Bug #7：@SaCheckPermission("quartz:job:list") → 无权限（致命！）

**现象**：
```
WARN  GlobalExceptionHandler - 无权限: 无此权限：quartz:job:list
```

**根因**：这是架构级问题！项目的 Sa-Token 权限模型基于**条件装配**：

```java
// AuthClientAutoConfiguration (big-common)
@Configuration
public class AuthClientAutoConfiguration {

    @Bean
    @ConditionalOnBean(AuthStpInterface.class)   // ⭐ 关键条件！
    @ConditionalOnMissingBean(StpInterface.class)
    public StpInterface stpInterface(AuthStpInterface authStpInterface) {
        return new DelegatingStpInterface(authStpInterface);
    }
}
```

只有 big-auth 模块有 `AuthStpInterfaceImpl`，big-quartz 没实现 → `@ConditionalOnBean(AuthStpInterface.class)` 条件不满足 → `DelegatingStpInterface` Bean 不注册 → Sa-Token 默认返回空权限列表 → **所有权限校验失败**！

**解决**：在 big-quartz 里写两个类：

1. `QuartzAuthMapper.java` — 直接查 big-auth 的 sys_* 表：
```java
@Mapper
public interface QuartzAuthMapper {
    @Select("SELECT r.role_code FROM sys_role r " +
            "INNER JOIN sys_user_role ur ON r.role_code = ur.role_code " +
            "WHERE ur.user_id = #{userId} AND r.status = 1")
    List<String> selectRoleCodesByUserId(Long userId);

    @Select("SELECT p.perm_code FROM sys_permission p " +
            "INNER JOIN sys_role_permission rp ON p.perm_code = rp.perm_code " +
            "INNER JOIN sys_user_role ur ON rp.role_code = ur.role_code " +
            "WHERE ur.user_id = #{userId} AND p.status = 1")
    List<String> selectPermissionCodesByUserId(Long userId);
}
```

2. `QuartzStpInterfaceImpl.java` — 实现 `AuthStpInterface`：
```java
@Component
@RequiredArgsConstructor
public class QuartzStpInterfaceImpl implements AuthStpInterface {
    private final QuartzAuthMapper authMapper;

    @Override
    public List<String> loadRoles(Long userId) {
        return authMapper.selectRoleCodesByUserId(userId);
    }

    @Override
    public List<String> loadPermissions(Long userId) {
        return authMapper.selectPermissionCodesByUserId(userId);
    }
}
```

**自动装配链**：
```
QuartzStpInterfaceImpl 注册为 @Component (implements AuthStpInterface)
    ↓ Spring Boot 自动装配条件满足
AuthClientAutoConfiguration 创建 DelegatingStpInterface Bean
    ↓ Bean implements Sa-Token StpInterface
@SaCheckPermission("quartz:job:list") 触发时
    ↓
StpInterface.getPermissionList(userId, null)
    ↓ 委托
QuartzStpInterfaceImpl.loadPermissions(userId)
    ↓ 查 sys_permission + sys_role_permission + sys_user_role
返回 7 条 quartz:* 权限 → admin 全部命中 ✅
```

**这个架构模式的好处**：每个微服务只需引入 big-common 依赖 + 写一个 `AuthStpInterface` 实现，就能自动接入统一权限体系。

### Bug #8：update 任务报 "Job already exists with this identification"

**现象**：
```
WARN GlobalExceptionHandler - 业务异常: code=500, msg=注册 Quartz Job 失败: 
Unable to store Job : 'DEFAULT.demoPing', because one already exists with this identification.
```

**根因**：update 方法原逻辑：
```java
boolean wasRunning = exist.getStatus() != null && exist.getStatus() == 1;
if (wasRunning) unscheduleInternal(exist);  // ← 只看 DB 状态
scheduleInternal(exist);
```

问题：暂停任务时改了 `scheduled_tasks.status=0`，但 **Quartz JDBC Store (QRTZ_JOB_DETAILS 表) 里 Job 还在**！DB status 和 Quartz 状态不一致 → scheduleInternal 时 key 冲突。

**解决**：update 时**无条件清理** Quartz 残留：

```java
// 修复前
if (wasRunning) unscheduleInternal(exist);

// 修复后
unscheduleInternal(exist);  // 无条件清理，不管 DB status 是什么
```

### Bug #9：Service 层没继承 AbstractRepository → this.save() 调用失败

**现象**：原来 ServiceImpl 里调 `taskMapper.selectCount()` 而不是 `this.count()`，和项目规范不一致。

**根因**：初始代码直接注入 Mapper，没利用项目的 `AbstractRepository` 模板方法模式。

**解决**：

```java
public class ScheduledTaskServiceImpl
        extends AbstractRepository<ScheduledTaskMapper, ScheduledTask>
        implements ScheduledTaskService {

    private final ScheduledTaskMapper baseMapper;      // 构造器注入
    // ...

    @Override
    public ScheduledTaskMapper getBaseMapper() {      // 必实现
        return baseMapper;
    }

    // 必须覆写 3 个 abstract 批量方法
    @Override public boolean saveBatch(...) { ... }
    @Override public boolean saveOrUpdateBatch(...) { ... }
    @Override public boolean updateBatchById(...) { ... }
}
```

**规则**：
- `this.save()` / `this.getById()` / `this.page()` / `this.updateById()` / `this.removeById()` / `this.count()` → 全部来自 AbstractRepository
- 只在**事务边界外**或**自定义 SQL** 时直接用 `baseMapper.xxx()`

### Bug #10：DTO / VO 没 implements Serializable

**现象**：和 big-business 的 `ProductDTO implements Serializable` 规范不一致

**根因**：初始代码只 Entity 加了 Serializable，DTO/VO 遗漏

**解决**：所有 DTO / VO / Entity 统一加：
```java
@Data
public class TaskDTO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    // ...
}
```

### Bug #11：ExecutionLogController 前后端参数不对齐

**现象**：后端 `logPage(current, size, taskId, status)` 只接 4 个参数，前端 ExecutionLog.vue 要过滤 `jobName` 和 `triggerType`

**根因**：初始后端接口只考虑了 taskId/status 精确过滤，没考虑前端的模糊搜索需求

**解决**：Service 签名扩展为：
```java
IPage<ExecutionLogVO> logPage(long current, long size, 
    Long taskId, Integer status, String jobName, String triggerType);
```

ServiceImpl 加过滤条件：
```java
.like(StringUtils.hasText(jobName), ScheduledExecutionLog::getJobName, jobName)
.eq(StringUtils.hasText(triggerType), ScheduledExecutionLog::getTriggerType, triggerType)
```

### Bug #12：前端菜单不显示（localStorage 权限缓存）

**现象**：权限码和菜单都写进 DB 了，但侧边栏没出现「调度中心」

**根因**：登录时 localStorage 缓存了旧的 permissions 列表（还没绑 quartz 权限）

**解决**：登出 → 重新登录（让 `/auth/login` 返回最新 permissions）

或者浏览器控制台：
```javascript
localStorage.removeItem('token'); localStorage.removeItem('userInfo'); location.reload();
```

### Bug #13：vite dev server 没启动 → file:// 协议请求发不出去

**现象**：直接双击 dist/index.html 打开，Network 面板空的，请求根本没发

**根因**：file:// 协议的浏览器安全限制，而且 vite proxy 不生效

**解决**：必须启动 vite dev server：
```bash
cd D:\bigxweb\bigxvue
npm run dev
```
然后访问 http://localhost:5173（或终端显示的端口）

### Bug #14：Gateway HTTPS 8443 证书问题

**现象**：浏览器访问 Gateway 报 SSL 证书错误

**根因**：Gateway 用自签名证书

**解决**：curl 加 `-k` 跳过证书校验；浏览器手动点"继续访问"

### Bug #15：big-auth 直连返回 403 "请求必须经过网关"

**现象**：直接 curl http://localhost:8081/auth/public-key 返回 403

**根因**：big-auth 的 `GatewayValidationFilter` 拦截了非 Gateway 来源的请求

**解决**：所有请求必须走 Gateway HTTPS 8443（或者 vite proxy 转发到 Gateway）

---

## 六、Gateway 路由配置

```yaml
# big-gateway/src/main/resources/application.yml
spring:
  cloud:
    gateway:
      routes:
        - id: big-quartz
          uri: lb://big-quartz
          predicates:
            - Path=/quartz/**
          filters:
            - SignRequest           # 签名校验
```

---

## 七、数据库表

### 7.1 scheduled_tasks

```sql
CREATE TABLE scheduled_tasks (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    job_name        VARCHAR(128)  NOT NULL COMMENT '任务名称',
    job_group       VARCHAR(64)   DEFAULT 'DEFAULT' COMMENT '任务分组',
    invoke_target   VARCHAR(512)  NOT NULL COMMENT '调用目标 beanName#methodName(args)',
    cron_expression VARCHAR(128)  NOT NULL COMMENT 'Cron 表达式',
    misfire_policy  VARCHAR(32)   DEFAULT '立即执行一次' COMMENT '错失执行策略',
    concurrent      TINYINT       DEFAULT 0 COMMENT '0=禁止并发 1=允许并发',
    status          TINYINT       DEFAULT 1 COMMENT '0=暂停 1=运行中',
    remark          VARCHAR(512)  DEFAULT NULL COMMENT '备注',
    last_run_time   DATETIME      DEFAULT NULL COMMENT '上次执行时间',
    next_run_time   DATETIME      DEFAULT NULL COMMENT '下次执行时间',
    create_by       BIGINT        DEFAULT NULL COMMENT '创建人',
    create_time     DATETIME      DEFAULT CURRENT_TIMESTAMP,
    update_time     DATETIME      DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_status (status),
    INDEX idx_job_name (job_name)
) COMMENT='定时任务注册表';
```

### 7.2 scheduled_execution_logs

```sql
CREATE TABLE scheduled_execution_logs (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    task_id         BIGINT        NOT NULL COMMENT '关联 scheduled_tasks.id',
    job_name        VARCHAR(128)  NOT NULL,
    job_group       VARCHAR(64)   DEFAULT 'DEFAULT',
    invoke_target   VARCHAR(512)  NOT NULL,
    cron_expression VARCHAR(128)  DEFAULT NULL,
    trigger_type    VARCHAR(16)   DEFAULT '定时触发' COMMENT '定时触发/手动触发',
    start_time      DATETIME      DEFAULT NULL,
    end_time        DATETIME      DEFAULT NULL,
    duration_ms     BIGINT        DEFAULT NULL,
    status          TINYINT       COMMENT '1=成功 0=失败',
    error_message   TEXT          DEFAULT NULL,
    create_time     DATETIME      DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_task_id (task_id),
    INDEX idx_start_time (start_time),
    INDEX idx_status (status)
) COMMENT='定时任务执行日志';
```

### 7.3 Quartz 自动建表（QRTZ_*）

Spring Boot 首次启动 big-quartz 时自动在 MySQL 建 11 张 QRTZ_ 开头的表，用于持久化 JobDetail、Trigger、Cron 表达式等。不需要手动 DDL。

---

## 八、权限码

```sql
INSERT INTO sys_permission (perm_code, perm_name, module, status) VALUES
('quartz:job:list',    '定时任务查看', '调度中心', 1),
('quartz:job:create',  '定时任务新增', '调度中心', 1),
('quartz:job:update',  '定时任务编辑', '调度中心', 1),
('quartz:job:delete',  '定时任务删除', '调度中心', 1),
('quartz:job:pause',   '定时任务暂停', '调度中心', 1),
('quartz:job:resume',  '定时任务恢复', '调度中心', 1),
('quartz:job:trigger', '定时任务触发', '调度中心', 1);
```

### 角色绑定

```sql
-- admin 全绑
INSERT INTO sys_role_permission (role_code, perm_code) VALUES
('admin', 'quartz:job:list'), ('admin', 'quartz:job:create'), ...;

-- user 只绑查看
INSERT INTO sys_role_permission (role_code, perm_code) VALUES ('user', 'quartz:job:list');
```

---

## 九、Controller API 清单

### TaskController `/quartz/job`

| Method | Path | 权限码 | 说明 |
|---|---|---|---|
| GET | `/page?current=&size=&jobName=&status=` | quartz:job:list | 分页查询 |
| GET | `/{id}` | quartz:job:list | 单条查询 |
| POST | `/` | quartz:job:create | 新增（status=1 自动 schedule） |
| PUT | `/` | quartz:job:update | 编辑（先 unschedule 再 schedule） |
| DELETE | `/{id}` | quartz:job:delete | 删除（同时清执行日志） |
| POST | `/{id}/pause` | quartz:job:pause | 暂停（unschedule + status=0） |
| POST | `/{id}/resume` | quartz:job:resume | 恢复（schedule + status=1） |
| POST | `/{id}/trigger` | quartz:job:trigger | 立即执行一次 |

### ExecutionLogController `/quartz/log`

| Method | Path | 权限码 | 说明 |
|---|---|---|---|
| GET | `/page?current=&size=&taskId=&status=&jobName=&triggerType=` | quartz:job:list | 分页查询 |
| DELETE | `/batch` Body: `[1,2,3]` | quartz:job:delete | 批量删除 |

---

## 十、前端文件清单

### 10.1 API (`src/api/quartz.js`)

```javascript
// 任务
export function getJobPage(params) { return request.get('/quartz/job/page', { params }) }
export function getJob(id) { return request.get('/quartz/job/' + id) }
export function createJob(data) { return request.post('/quartz/job', data) }
export function updateJob(data) { return request.put('/quartz/job', data) }
export function deleteJob(id) { return request.delete('/quartz/job/' + id) }
export function pauseJob(id) { return request.post('/quartz/job/' + id + '/pause') }
export function resumeJob(id) { return request.post('/quartz/job/' + id + '/resume') }
export function triggerJob(id) { return request.post('/quartz/job/' + id + '/trigger') }

// 日志
export function getLogPage(params) { return request.get('/quartz/log/page', { params }) }
export function deleteLogs(ids) { return request.delete('/quartz/log/batch', { data: ids }) }
```

### 10.2 页面

| 文件 | 路由 | 权限 | 说明 |
|---|---|---|---|
| `views/quartz/JobList.vue` | `/quartz/job` | quartz:job:list | 定时任务管理（CRUD + 暂停/恢复/触发） |
| `views/quartz/ExecutionLog.vue` | `/quartz/log` | quartz:job:list | 执行日志（过滤 + 批量删除） |

### 10.3 vite.config.js proxy

```javascript
proxy: {
  '/quartz': {
    target: 'https://localhost:8443',
    changeOrigin: true,
    secure: false
  }
}
```

---

## 十一、Service 继承链规范（与 big-business 对齐）

```
big-common 层：
  IRepository<T>              ← MyBatis-Plus 扩展接口
  AbstractRepository<M, E>    ← 模板方法模式，提供 save/getById/page/updateById/removeById/count

业务层（所有微服务统一）：
  ScheduledTaskService extends IRepository<ScheduledTask>   ← Service 接口
  ScheduledTaskServiceImpl
      extends AbstractRepository<ScheduledTaskMapper, ScheduledTask>
      implements ScheduledTaskService                        ← Service 实现

必须实现：
  - getBaseMapper() → 返回注入的 Mapper
  - saveBatch() / saveOrUpdateBatch() / updateBatchById() → AbstractRepository 抽象方法

业务方法用 this.xxx() 而不是 mapper.xxx()：
  ✅ this.save(task)          ← AbstractRepository 提供
  ✅ this.getById(id)         ← AbstractRepository 提供
  ✅ this.page(page, wrapper) ← AbstractRepository 提供
  ✅ this.count(wrapper)      ← AbstractRepository 提供
  ❌ taskMapper.selectById(id)   ← 除非自定义 SQL
  ❌ taskMapper.selectCount(...) ← 用 this.count() 代替
```

---

## 十二、Controller 注解全家桶（必须全部对齐）

```java
@Tag(name = "定时任务", description = "Quartz 定时任务管理")     // OpenAPI 分组
@RestController
@RequestMapping("/quartz/job")                                 // 接口前缀
@RequiredArgsConstructor                                      // 构造器注入
@SaCheckLogin                                                  // 类级：要求登录
@SmEncrypt                                                     // 类级：国密报文加解密
public class TaskController extends BaseController {            // 必须继承

    private final ScheduledTaskService taskService;

    @Operation(summary = "分页查询任务", description = "...")  // 每个方法
    @GetMapping("/page")
    @SaCheckPermission("quartz:job:list")                     // 方法级：精确权限码
    @OperationLog(module = "定时任务", operationType = "query", description = "...")
    public Result<IPage<TaskVO>> page(...) { ... }

    @PostMapping
    @SaCheckPermission("quartz:job:create")
    @OperationLog(module = "定时任务", operationType = "create", description = "新增定时任务")
    public Result<TaskVO> create(@Valid @RequestBody TaskDTO dto) { ... }
}
```

### 注解对照表

| 注解 | 位置 | 作用 |
|---|---|---|
| `@SaCheckLogin` | Controller 类 | 要求已登录 |
| `@SaCheckPermission("xxx:xxx:xxx")` | Controller 方法 | 要求权限码 |
| `@SmEncrypt` | Controller 类/方法 | 国密 SM2/SM4 加解密 |
| `@DataScope(type, column)` | Controller 类 | 数据权限自动过滤 |
| `@OperationLog(module, type)` | Controller 方法 | 操作日志落库 |
| `@Transactional` | Service 写方法 | 事务 |
| `@Sign(storePayload=true)` | Service 写方法 | License 签名 |
| `@Valid` | Controller 参数 | 触发 Jakarta Validation |
| `@Serial + serialVersionUID` | DTO/VO/Entity | Serializable 规范 |

---

## 十三、快速启动清单

### 后端

```bash
# 1. 建表（两张业务表 + Quartz 自动建 QRTZ_*）
mysql -e "source scripts/sql/scheduled_tasks.sql"

# 2. 插入权限码 + 角色绑定 + 菜单
mysql -e "source scripts/sql/sys_quartz_permission.sql"

# 3. 启动服务（确保 Gateway + big-auth + Redis + MySQL + Nacos 都在跑）
mvn spring-boot:run -pl big-quartz
```

### 前端

```bash
# 1. 启动 vite dev server
cd D:\bigxweb\bigxvue
npm run dev

# 2. 浏览器访问 http://localhost:5173（或终端显示的端口）
# 3. 登出重新登录（刷新权限缓存）
# 4. 侧边栏出现「调度中心」→「定时任务」「执行日志」
```

### 测试第一条任务

1. 前端新增任务：
   - jobName: `demoHelloWorld`
   - invokeTarget: `demoTaskBean#helloWorld()`
   - cronExpression: `0/10 * * * * ?`（每 10 秒）
   - status: 1

2. 或用 SQL 直接插入：
```sql
INSERT INTO scheduled_tasks (job_name, job_group, invoke_target, cron_expression, status)
VALUES ('demoHelloWorld', 'DEFAULT', 'demoTaskBean#helloWorld()', '0/10 * * * * ?', 1);
```

3. 等几秒查执行日志：
```sql
SELECT * FROM scheduled_execution_logs ORDER BY id DESC LIMIT 5;
```

---

## 十四、替换 DemoTaskBean 为业务 Bean

DemoTaskBean 是 big-quartz 内置的测试 Bean。真正上线时，你需要在 big-business（或其他业务模块）里写业务 Service：

### 架构注意

**big-quartz 不能直接依赖 big-business**（微服务原则）。两种做法：

#### 方案 A：原地执行（推荐用于独立调度模块）

把业务定时任务 Bean 放在谁的 Service 里，就在谁的 JVM 里跑 Scheduler：

```java
// 放在 big-business 的 service 包下
@Component
public class BizDailySyncBean {
    private final BizProductMapper productMapper;

    public BizDailySyncBean(BizProductMapper productMapper) {
        this.productMapper = productMapper;
    }

    // invoke_target 填：bizDailySyncBean#syncDailyProducts()
    public void syncDailyProducts() {
        log.info("[定时任务] 开始每日产品同步");
        // 业务逻辑
    }
}
```

#### 方案 B：远程调用

big-quartz 通过 OpenFeign/HTTP 调 big-business 的接口触发业务执行。

### DemoTaskBean 方法签名参考

```java
@Component
public class DemoTaskBean {

    // 无参方法
    public void helloWorld() {
        System.out.println("Hello from Quartz!");
    }

    // 带参方法：invoke_target = "demoTaskBean#ping(\"hello\", 42)"
    public String ping(String name, int count) {
        return "pong " + name + " x" + count;
    }
}
```

### 参数解析规则

| 写法 | 解析结果 |
|---|---|
| `bean#method()` | 无参 |
| `bean#method("hello")` | 单 String |
| `bean#method(42)` | 单 int |
| `bean#method("hello", 42)` | String + int |
| `bean#method("2024-01-01", true, 3.14)` | LocalDateTime + boolean + double |

支持类型自动转换：String / int / long / double / boolean / LocalDateTime（ISO 格式）

---

## 十五、踩坑速查表

| # | 问题 | 快速修复 |
|---|---|---|
| 1 | PowerShell 写文件带 BOM | `New-Object System.Text.UTF8Encoding($false)` |
| 2 | SchedulerFactoryBeanCustomizer 不存在 | 直接写空 QuartzConfig，依赖 Spring Boot 自动装配 |
| 3 | CronScheduleBuilder.withTimeZone 不存在 | 改叫 `inTimeZone()` |
| 4 | 前端列表空 | 检查 vite.config.js proxy 有没有 `/quartz` |
| 5 | 无权限：quartz:job:xxx | 检查有没有 AuthStpInterface 实现 + DB sys_role_permission |
| 6 | Job already exists | update 时无条件 unscheduleInternal |
| 7 | 菜单不显示 | 登出重新登录（清 localStorage 权限缓存） |
| 8 | 直接双击 dist/index.html 发不出请求 | 必须 `npm run dev` 起 vite dev server |
| 9 | DTO/VO 缺 Serializable | 全部加 `implements Serializable` + `@Serial serialVersionUID` |
| 10 | 直连 8081 报 403 | 必须走 Gateway HTTPS 8443 |
| 11 | AbstractRepository 缺抽象方法 | 必须覆写 saveBatch / saveOrUpdateBatch / updateBatchById |

---

## 十六、最终状态

| 模块 | 文件数 | 说明 |
|---|---|---|
| big-quartz Java | 14 个类 | 启动类 + Controller + Service + Entity + Mapper + Config + Job + Demo |
| 前端 API | 1 个文件 | api/quartz.js（10 个方法） |
| 前端页面 | 2 个 Vue | JobList.vue + ExecutionLog.vue |
| DB | 2 张业务表 + 11 张 Quartz 表 | scheduled_tasks / scheduled_execution_logs + QRTZ_* |
| Gateway | 1 条路由 | Path=/quartz/** → lb://big-quartz |
| 权限码 | 7 条 | quartz:job:list/create/update/delete/pause/resume/trigger |
| 菜单 | 2 个页面 + 7 个按钮级权限 | 调度中心 → 定时任务 / 执行日志 |

全链路已验证：新增任务 → Quartz 调度 → SpringReflectJob 反射执行 → ExecutionLog 落库 → 前端日志页展示，每 10 秒触发一次全部成功。