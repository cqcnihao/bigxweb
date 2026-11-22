# 流程中心（big-flow）

## 📋 模块说明

**流程中心**是Bigweb项目的工作流管理模块，提供完整的流程定义、流程实例、流程任务管理功能。

### 核心功能

- ✅ **流程定义管理** - 创建、发布、停用流程定义（含分页、缓存）
- ✅ **流程实例管理** - 启动、查询、终止、挂起、恢复流程实例（含分页）
- ✅ **流程任务管理** - 任务分配、拾取、办理、转办、委派（含分页）
- ✅ **审批流程** - 多级审批、会签、转办、移动端一键审批
- ✅ **BPMN支持** - 标准BPMN 2.0流程定义（含示例文件）
- ✅ **可视化设计** - 流程图展示、节点高亮、流程时间线
- ✅ **监控统计** - 仪表板、分类统计、趋势分析、超时提醒
- ✅ **版本管理** - 发布版本、回滚、版本比较
- ✅ **迁移工具** - 导入导出、跨版本迁移、归档
- ✅ **表单设计器** - JSON Schema 动态表单
- ✅ **移动端审批** - 一键审批、批量审批、待办角标

## 🛠️ 技术栈

| 技术 | 版本 | 说明 | 
|------|------|------|
| **Spring Boot** | 4.1.2 | 基础框架 |
| **Java** | 21 | 开发语言 |
| **Flowable** | 7.0.1 | 工作流引擎 |
| **MyBatis-Plus** | 3.5.17 | ORM框架 |
| **MySQL** | 8.x | 数据库（动态多库） |
| **Druid** | - | 连接池 |
| **Redis** | - | 缓存/分布式锁 |
| **Sa-Token** | 1.42 | 认证授权 |

## 📁 项目结构

```
big-flow/
├── src/
│   ├── main/
│   │   ├── java/com/cqcnihao/bigx/flow/
│   │   │   ├── BigFlowApplication.java         # 启动类
│   │   │   ├── config/                          # 配置类
│   │   │   │   └── MyBatisMetaObjectHandler.java
│   │   │   ├── controller/                      # 控制器
│   │   │   │   ├── FlowDefinitionController.java
│   │   │   │   ├── FlowInstanceController.java
│   │   │   │   ├── FlowTaskController.java
│   │   │   │   ├── FlowCategoryController.java
│   │   │   │   ├── FlowStatisticsController.java
│   │   │   │   ├── FlowVersionController.java
│   │   │   │   ├── FlowMigrationController.java
│   │   │   │   ├── FlowFormDefinitionController.java
│   │   │   │   └── FlowMobileController.java
│   │   │   ├── service/                         # 服务层
│   │   │   │   ├── FlowDefinitionService.java
│   │   │   │   ├── FlowInstanceService.java
│   │   │   │   ├── FlowTaskService.java
│   │   │   │   ├── FlowApprovalService.java
│   │   │   │   ├── FlowCategoryService.java
│   │   │   │   ├── FlowStatisticsService.java
│   │   │   │   ├── FlowVersionService.java
│   │   │   │   ├── FlowMigrationService.java
│   │   │   │   ├── FlowFormDefinitionService.java
│   │   │   │   ├── FlowTimeoutReminderService.java
│   │   │   │   ├── FlowWebhookService.java
│   │   │   │   └── impl/
│   │   │   ├── mapper/                          # 数据访问层（@MapperScan 仅扫描此包）
│   │   │   │   ├── FlowDefinitionMapper.java
│   │   │   │   ├── FlowInstanceMapper.java
│   │   │   │   ├── FlowTaskMapper.java
│   │   │   │   ├── FlowApprovalMapper.java
│   │   │   │   ├── FlowCategoryMapper.java
│   │   │   │   ├── FlowVersionMapper.java
│   │   │   │   └── FlowFormDefinitionMapper.java
│   │   │   ├── entity/                          # 实体类
│   │   │   │   ├── FlowDefinition.java
│   │   │   │   ├── FlowInstance.java
│   │   │   │   ├── FlowTask.java
│   │   │   │   ├── FlowApproval.java
│   │   │   │   ├── FlowCategory.java
│   │   │   │   ├── FlowVersion.java
│   │   │   │   └── FlowFormDefinition.java
│   │   │   ├── dto/                             # 数据传输对象
│   │   │   │   ├── StartProcessRequest.java
│   │   │   │   ├── CompleteTaskRequest.java
│   │   │   │   └── TransferTaskRequest.java
│   │   │   └── vo/                              # 视图对象
│   │   │       ├── FlowStatisticsVO.java
│   │   │       └── ProcessDiagramVO.java
│   │   └── resources/
│   │       ├── application.yml                  # 配置文件（含动态数据源）
│   │       ├── sql/                             # 数据库脚本
│   │       │   └── init.sql
│   │       └── processes/                       # BPMN流程定义文件（通过API上传）
│   └── test/                                    # 测试代码
└── pom.xml                                      # Maven配置
```

## 🚀 快速开始

### 1. 初始化数据库

```bash
# 创建数据库
mysql -u root -p

# 执行初始化脚本
source big-flow/src/main/resources/sql/init.sql
```

### 2. 配置数据库连接

修改 `big-flow/src/main/resources/application.yml`：

```yaml
spring:
  autoconfigure:
    exclude:
      - org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration
  datasource:
    dynamic:
      primary: business
      strict: true
      datasource:
        business:
          type: com.alibaba.druid.pool.DruidDataSource
          driver-class-name: com.mysql.cj.jdbc.Driver
          url: jdbc:mysql://${DB_HOST:127.0.0.1}:${DB_PORT:3306}/${DB_NAME:big_business}?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
          username: ${DB_USER:cqcnihao}
          password: ${DB_PASSWORD:cqcnihao}
        auth:
          type: com.alibaba.druid.pool.DruidDataSource
          driver-class-name: com.mysql.cj.jdbc.Driver
          url: jdbc:mysql://${AUTH_DB_HOST:${DB_HOST:127.0.0.1}}:${DB_PORT:3306}/cqc_db?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
          username: ${AUTH_DB_USER:${DB_USER:cqcnihao}}
          password: ${AUTH_DB_PASSWORD:${DB_PASSWORD:cqcnihao}}
```

> **注意**：`@MapperScan` 只扫描 `com.cqcnihao.bigx.flow.mapper` 包，不要扩大到整个 `com.cqcnihao.bigx`，否则会把 Service 接口误注册成 Mapper Bean，导致 Bean 名称冲突。

### 3. 启动应用

```bash
# 先安装公共模块（如果改过 big-web-common）
mvn -o -pl big-web-common install

# 编译 big-flow
mvn -o -pl big-flow clean compile -DskipTests

# 启动应用（环境变量方式传递数据库账号密码）
$env:DB_USER='cqcnihao'; $env:DB_PASSWORD='cqcnihao'; $env:DB_NAME='big_business'
java -jar big-flow\target\big-flow.jar --spring.profiles.active=dev
```

访问：http://localhost:8094 （具体端口以 `application.yml` 为准）

## 📡 API接口

### 流程定义管理

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/flow/definition/list` | 查询流程定义列表 |
| GET | `/flow/definition/page` | 分页查询流程定义列表 |
| GET | `/flow/definition/{id}` | 查询流程定义详情 |
| POST | `/flow/definition` | 创建流程定义 |
| PUT | `/flow/definition/{id}` | 更新流程定义 |
| DELETE | `/flow/definition/{id}` | 删除流程定义 |
| POST | `/flow/definition/{id}/publish` | 发布流程定义 |
| POST | `/flow/definition/{id}/suspend` | 停用流程定义 |
| POST | `/flow/definition/{id}/resume` | 恢复（重新启用）流程定义 |
| POST | `/flow/definition/upload` | 上传BPMN文件 |

### 流程实例管理

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/flow/instance/start` | 启动流程实例 |
| GET | `/flow/instance/list` | 查询流程实例列表 |
| GET | `/flow/instance/page` | 分页查询流程实例 |
| GET | `/flow/instance/my` | 查询我的流程实例 |
| GET | `/flow/instance/{id}` | 查询流程实例详情 |
| POST | `/flow/instance/{id}/terminate` | 终止流程实例 |
| POST | `/flow/instance/{id}/suspend` | 挂起流程实例 |
| POST | `/flow/instance/{id}/resume` | 恢复流程实例 |
| GET | `/flow/instance/{id}/diagram` | 获取流程图 |
| GET | `/flow/instance/{id}/approvals` | 获取审批记录 |

### 流程任务管理

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/flow/task/pending` | 查询待办任务 |
| GET | `/flow/task/pending/page` | 分页查询待办任务 |
| GET | `/flow/task/claimable` | 查询可拾取任务 |
| GET | `/flow/task/completed` | 查询已办任务 |
| GET | `/flow/task/completed/page` | 分页查询已办任务 |
| GET | `/flow/task/instance/{flowInstanceId}` | 查询实例任务列表 |
| POST | `/flow/task/{taskId}/claim` | 拾取任务 |
| POST | `/flow/task/{taskId}/unclaim` | 归还任务 |
| POST | `/flow/task/complete` | 完成任务（审批） |
| POST | `/flow/task/transfer` | 转办任务 |
| POST | `/flow/task/{taskId}/delegate` | 委派任务 |

### 移动端审批

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/flow/mobile/badge` | 获取待办数量（APP角标） |
| GET | `/flow/mobile/todo` | 移动端待办列表（分页） |
| POST | `/flow/mobile/approve` | 一键同意 |
| POST | `/flow/mobile/reject` | 一键拒绝 |
| POST | `/flow/mobile/batch-approve` | 批量同意 |
| GET | `/flow/mobile/detail/{instanceId}` | 移动端流程详情（时间线） |
| GET | `/flow/mobile/diagram/{instanceId}` | 获取流程图 |

### 流程统计与监控

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/flow/statistics/dashboard` | 仪表板概览 |
| GET | `/flow/statistics/dashboard/full` | 完整仪表板 |
| GET | `/flow/statistics/category` | 分类统计 |
| GET | `/flow/statistics/trends` | 趋势统计 |
| GET | `/flow/statistics/hot-process` | 热门流程排行 |
| GET | `/flow/statistics/workload` | 审批人工作量 |
| GET | `/flow/statistics/timeout/tasks` | 超时任务列表 |
| GET | `/flow/statistics/timeout/upcoming` | 即将超时任务 |
| POST | `/flow/statistics/timeout/scan` | 手动触发超时扫描 |

### 流程版本管理

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/flow/version/list/{flowDefinitionId}` | 版本列表 |
| GET | `/flow/version/active/{flowDefinitionId}` | 查询当前激活版本 |
| GET | `/flow/version/{id}` | 版本详情 |
| POST | `/flow/version/publish/{flowDefinitionId}` | 发布新版本 |
| POST | `/flow/version/{id}/rollback` | 回滚到指定版本 |
| GET | `/flow/version/compare` | 版本比较 |

### 流程分类管理

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/flow/category/list` | 分类列表 |
| GET | `/flow/category/enabled` | 启用的分类 |
| POST | `/flow/category` | 创建分类 |
| PUT | `/flow/category/{id}` | 更新分类 |
| DELETE | `/flow/category/{id}` | 删除分类 |
| PUT | `/flow/category/{id}/status` | 启用/禁用分类 |

### 流程表单设计器

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/flow/form/list` | 表单列表 |
| GET | `/flow/form/{id}` | 表单详情 |
| POST | `/flow/form` | 创建表单 |
| PUT | `/flow/form/{id}` | 更新表单 |
| DELETE | `/flow/form/{id}` | 删除表单 |
| POST | `/flow/form/{id}/publish` | 发布表单 |
| GET | `/flow/form/by-definition/{flowDefinitionId}` | 按流程定义查询表单 |

### 流程迁移工具

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | `/flow/migration/export` | 导出流程定义 |
| POST | `/flow/migration/import` | 导入流程定义 |
| POST | `/flow/migration/migrate` | 跨版本迁移实例 |
| GET | `/flow/migration/compatibility` | 兼容性检查 |
| POST | `/flow/migration/batch-categorize` | 批量分类 |
| POST | `/flow/migration/archive` | 归档已完成实例 |

### 使用示例

#### 创建流程定义

```bash
curl -X POST http://localhost:8094/flow/definition \
  -H "Content-Type: application/json" \
  -d '{
    "flowCode": "leave-approval",
    "flowName": "请假审批流程",
    "category": "oa",
    "description": "员工请假审批流程"
  }'
```

#### 查询流程定义列表

```bash
curl http://localhost:8094/flow/definition/list?category=oa&status=1
```

#### 发布流程定义

```bash
curl -X POST http://localhost:8094/flow/definition/1/publish
```

## 📊 数据库设计

### 核心表结构

#### 1. flow_definition（流程定义表）

| 字段 | 类型 | 说明 |
|------|------|------|
| id | BIGINT | 主键 |
| flow_code | VARCHAR(100) | 流程编码（唯一） |
| flow_name | VARCHAR(200) | 流程名称 |
| category | VARCHAR(100) | 流程分类 |
| status | TINYINT | 状态：0-草稿，1-已发布，2-已停用 |
| bpmn_file_path | VARCHAR(500) | BPMN文件路径 |
| process_definition_id | VARCHAR(100) | Flowable流程定义ID |

#### 2. flow_instance（流程实例表）

| 字段 | 类型 | 说明 |
|------|------|------|
| id | BIGINT | 主键 |
| flow_definition_id | BIGINT | 流程定义ID |
| process_instance_id | VARCHAR(100) | Flowable流程实例ID |
| business_key | VARCHAR(200) | 业务主键 |
| status | TINYINT | 状态：0-已完成，1-进行中 |

#### 3. flow_task（流程任务表）

| 字段 | 类型 | 说明 |
|------|------|------|
| id | BIGINT | 主键 |
| flow_instance_id | BIGINT | 流程实例ID |
| task_id | VARCHAR(100) | Flowable任务ID |
| assignee | VARCHAR(100) | 办理人 |
| status | TINYINT | 状态：0-已完成，1-待办理 |

#### 4. flow_approval（审批记录表）

| 字段 | 类型 | 说明 |
|------|------|------|
| id | BIGINT | 主键 |
| flow_task_id | BIGINT | 流程任务ID |
| action | VARCHAR(50) | 操作：approve/reject/transfer |
| comment | TEXT | 审批意见 |

## 🔧 Flowable配置

### 基础配置

```yaml
spring:
  flowable:
    database-schema-update: true          # 自动更新数据库表结构
    async-executor-activate: true         # 启用异步执行器
    history-level: full                   # 历史记录级别：full/audit/activity/none
    process-definition-location-prefix: classpath*:/processes/  # 流程定义部署路径
    idm:
      enabled: false                      # 关闭IDM引擎（使用自定义认证）
```

### 历史记录级别

| 级别 | 说明 | 存储内容 |
|------|------|----------|
| **none** | 不记录 | - |
| **activity** | 活动级别 | 流程实例、活动 |
| **audit** | 审计级别 | + 任务、表单 |
| **full** | 完整级别 | + 变量、详情 |

## 📝 流程定义示例

### BPMN文件示例

```xml
<?xml version="1.0" encoding="UTF-8"?>
<bpmn2:definitions xmlns:bpmn2="http://www.omg.org/spec/BPMN2"
                   id="leave-approval"
                   targetNamespace="http://bigweb.com/flowable">
  
  <bpmn2:process id="leaveProcess" name="请假审批流程">
    
    <!-- 开始事件 -->
    <bpmn2:startEvent id="startEvent"/>
    
    <!-- 经理审批 -->
    <bpmn2:userTask id="managerApproval" name="经理审批">
      <bpmn2:potentialOwner>
        <bpmn2:resourceAssignmentExpression>
          <bpmn2:formalExpression>manager</bpmn2:formalExpression>
        </bpmn2:resourceAssignmentExpression>
      </bpmn2:potentialOwner>
    </bpmn2:userTask>
    
    <!-- 排他网关 -->
    <bpmn2:exclusiveGateway id="gateway"/>
    
    <!-- 结束事件 -->
    <bpmn2:endEvent id="endEvent"/>
    
    <!-- 连线 -->
    <bpmn2:sequenceFlow id="flow1" sourceRef="startEvent" targetRef="managerApproval"/>
    <bpmn2:sequenceFlow id="flow2" sourceRef="managerApproval" targetRef="gateway"/>
    <bpmn2:sequenceFlow id="flow3" sourceRef="gateway" targetRef="endEvent"/>
    
  </bpmn2:process>
  
</bpmn2:definitions>
```

## 🔐 安全认证

流程中心继承了Bigweb项目的Sa-Token认证框架：

- 所有接口需要认证
- 支持权限控制
- 操作日志记录

### 权限配置

```java
// 示例：流程定义相关权限
@SaCheckPermission("flow:definition:list")
@GetMapping("/list")
public Result<List<FlowDefinition>> list() { ... }

@SaCheckPermission("flow:definition:create")
@PostMapping
public Result<FlowDefinition> create() { ... }
```

## 📈 性能优化

### 1. 数据库优化

- ✅ 合理创建索引
- ✅ 使用乐观锁（version字段）
- ✅ 逻辑删除（deleted字段）
- ✅ 分页查询

### 2. 缓存策略

```java
// 流程定义缓存
@Cacheable(cacheNames = "flowDefinition", key = "#id")
public FlowDefinition getById(Long id) { ... }

// 清除缓存
@CacheEvict(cacheNames = "flowDefinition", key = "#id")
public void update(FlowDefinition definition) { ... }
```

## 🐛 常见问题

### 1. Flowable表不存在

**原因**：Flowable没有自动创建表

**解决方案**：
```yaml
spring:
  flowable:
    database-schema-update: true
```

### 2. 流程定义发布失败

**原因**：BPMN文件格式错误

**解决方案**：
- 检查BPMN文件格式
- 使用Flowable Modeler设计工具
- 查看详细的错误日志

### 3. 任务无法拾取

**原因**：候选用户或候选组配置错误

**解决方案**：
- 检查candidateUsers或candidateGroups配置
- 确认用户组关系

### 4. 启动报错 Property 'sqlSessionFactory' or 'sqlSessionTemplate' are required

**原因**：`big-web-common` 里的 `DynamicDataSourceAutoConfiguration` 没有注册到 Spring Boot 自动配置文件，容器里没有 DataSource Bean → MyBatis-Plus 无法初始化 Mapper。

**解决方案**：确认 `big-web-common/src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 末尾有：
```
com.cqcnihao.bigx.web.common.datasource.DynamicDataSourceAutoConfiguration
```
改完后执行 `mvn -o -pl big-web-common install`，让业务模块拉到新 jar。

### 5. 启动报错 NoUniqueBeanDefinitionException — flowWebhookServiceImpl / flowWebhookService

**原因**：`@MapperScan` 范围写了 `com.cqcnihao.bigx`（整个父包），MyBatis-Plus 默认会把包下**所有接口**都注册成 Mapper Bean——于是 `FlowWebhookService` 接口被注册成一个 Mapper Bean，和 `@Service` 标注的实现类 `FlowWebhookServiceImpl` 同名冲突。

**解决方案**：把 `BigFlowApplication` 上的 `@MapperScan` 精确限定到 Mapper 子包：
```java
// ❌ 原来
@MapperScan("com.cqcnihao.bigx")

// ✅ 修正后
@MapperScan("com.cqcnihao.bigx.flow.mapper")
```

### 6. 启动报错 NoUniqueBeanDefinitionException — DataSource

**原因**：`application.yml` 没有排除 Spring Boot 原生的 `DataSourceAutoConfiguration`，于是 Boot 自动配置了一个 DataSource，和手写的 `DynamicDataSourceAutoConfiguration` 注册的 DataSource Bean 冲突。

**解决方案**：确认 `application.yml` 里有：
```yaml
spring:
  autoconfigure:
    exclude:
      - org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration
```
这是使用动态数据源的模块**必须**加的配置，不是可选优化。

## 📚 扩展功能（已实现）

- [x] 流程图可视化 - `/flow/instance/{id}/diagram` 返回 BPMN XML 及当前/已完成节点高亮数据
- [x] 流程监控仪表板 - `/flow/statistics/dashboard` 提供概览、趋势图、热门排行、工作量等
- [x] 流程超时提醒 - 定时扫描超时任务（每小时），支持手动触发和即将超时预警
- [x] 流程统计分析 - 分类统计、每日趋势、热门流程排行、审批人工作量
- [x] 流程版本管理 - 发布版本、回滚到指定版本、版本比较
- [x] 流程迁移工具 - JSON 导入导出、跨版本迁移实例、兼容性检查、归档已完成实例
- [x] 移动端审批 - 一键同意/拒绝、批量审批、待办角标、流程时间线
- [x] 流程表单设计器 - 表单 CRUD、发布、按流程定义关联、JSON Schema 动态表单

### 性能与安全

- [x] 分页查询 - 流程定义、流程实例、待办/已办任务均支持分页
- [x] 缓存策略 - 流程定义和流程分类使用 `@Cacheable`/`@CacheEvict` 缓存
- [x] BPMN示例文件 - 通过 `/flow/definition/upload` API 上传 BPMN 文件（自动保存到 processes/ 目录）
- [x] BPMN文件上传 - 保存到项目目录，自动处理同名冲突

## 🔗 相关文档

- [Flowable官方文档](https://flowable.com/open-source/docs/)
- [BPMN 2.0规范](https://www.omg.org/spec/BPMN/2.0/)
- [缓存使用指南](../缓存使用指南.md)
- [Bigweb项目全面分析报告](../Bigweb项目全面分析报告.md)

## 📞 技术支持

如有问题，请联系BigWeb团队。

---

**模块版本**：v2.1  
**创建时间**：2026-06-02  
**最后更新**：2026-11-22  
**维护者**：BigWeb团队