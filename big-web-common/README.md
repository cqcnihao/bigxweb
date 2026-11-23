# 📦 big-web-common 模块

> **模块名称**：big-web-common  
> **模块版本**：1.3.5-SNAPSHOT  
> **创建时间**：2026-04-27  
> **模块说明**：Web 通用配置和组件模块，接管所有 Web 应用的基础配置

---

## 🎯 模块定位

`big-web-common` 是一个 **Web 通用配置模块**，用于集中管理所有 Web 应用的通用配置和组件，避免在各业务模块中重复配置。

### 模块层级关系

```
big-core (核心异常和常量)
    ↓
big-common (通用响应、异常处理、Result)
    ↓
big-utils (工具类、拦截器、配置)
    ↓
big-web-common (Web 通用配置) ← 新模块
    ↓
业务模块 (web, webTiny, webMyuc, etc.)
```

---

## 📋 功能清单

### ✅ 已实现功能

| 功能 | 说明 | 位置 |
|------|------|------|
| **多数据源动态路由** | 手写动态数据源自动配置，支持 `spring.datasource.dynamic.*` 多库切换 | `datasource/DynamicDataSourceAutoConfiguration.java` |
| **CORS 跨域配置** | 统一处理跨域请求 | `config/CorsConfig.java` |
| **Web MVC 配置** | 注册全局拦截器 | `config/WebMvcConfig.java` |
| **TraceId 拦截器** | 链路追踪 | 继承自 `big-utils` |
| **请求日志拦截器** | 记录请求详情 | `interceptor/RequestLogInterceptor.java` |
| **基础 Controller** | 健康检查、服务信息 | `controller/BaseController.java` |

### 🔄 待迁移功能

以下功能可以从各业务模块迁移到 `big-web-common`：

| 功能 | 当前所在模块 | 说明 |
|------|------------|------|
| 文件上传配置 | webPiyw | 文件上传限制和路径配置 |
| 静态资源配置 | web, webTiny | 静态资源映射 |
| Thymeleaf 配置 | 各模块 | 模板引擎配置 |
| Sa-Token 配置 | big-auth | 认证授权配置 |

---

## 🚀 快速开始

### 1. 在业务模块中引入依赖

在业务模块的 `pom.xml` 中添加：

```xml
<dependencies>
    <!-- 引入 big-web-common -->
    <dependency>
        <groupId>com.cqcnihao</groupId>
        <artifactId>big-web-common</artifactId>
        <version>1.3.5-SNAPSHOT</version>
    </dependency>
</dependencies>
```

### 2. 配置组件扫描

在启动类中添加组件扫描：

```java
@SpringBootApplication(scanBasePackages = {
    "com.cqcnihao.web.common",  // 扫描 big-web-common
    "com.cqcnihao.yourmodule"   // 扫描业务模块
})
public class YourWebApplication {
    public static void main(String[] args) {
        SpringApplication.run(YourWebApplication.class, args);
    }
}
```

### 3. 自动生效的功能

引入后，以下功能**自动生效**，无需额外配置：

✅ CORS 跨域支持  
✅ TraceId 链路追踪  
✅ 请求日志记录  
✅ 健康检查接口 `/api/base/health`  
✅ 服务信息接口 `/api/base/info`  
✅ **分页参数全量统一**（前后端 Controller / Vue 全部使用 `pageNum` / `pageSize`）  
✅ **动态数据源启动守卫**（没排除 `DataSourceAutoConfiguration` 直接 fail-fast）  
✅ **@MapperScan 范围检测**（扫描到非 mapper 包的 Mapper 类型 Bean 自动 warn）  
✅ jar 包级 defaults yml 自动加载（`web-common-defaults.yml` / `mybatis-plus-defaults.yml` / `druid-defaults.yml` / `redis-defaults.yml` / `knife4j-defaults.yml` / `actuator-defaults.yml`）

---

## 🛡️ 工程规范自动守卫

引入 `big-web-common` + `big-utils` 后，以下"容易人肉漏掉"的规范**不再需要手动记忆**：

### 动态数据源启用守卫

只写了 `spring.datasource.dynamic.primary` 才会初始化动态数据源，不配不初始化（避免 NPE）。

### DataSourceAutoConfiguration 排除守卫

业务模块如果忘记排除原生 `DataSourceAutoConfiguration`：

```yaml
spring:
  autoconfigure:
    exclude:
      - org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration
```

**启动后 ApplicationRunner 会检测容器里 DataSource Bean 数量 > 1，直接抛 `IllegalStateException` 并给出修复命令**——不会再出现"莫名其妙的双 DataSource Bean 冲突"。

### @MapperScan 范围提醒

如果业务模块的 `@MapperScan` 范围写宽了（比如 `@MapperScan("com.cqcnihao.bigx")` 而不是精确的 `@MapperScan("com.cqcnihao.bigx.xxx.mapper")`），导致 Service 接口被误注册成 Mapper Bean——**启动时自动扫描所有 Bean，发现非 mapper 包的 Mapper 类型 Bean 会打 `WARN` 日志提醒**。

### 分页参数规范

**全项目统一使用 `pageNum` / `pageSize`**：

- 后端所有业务 Controller 的 `@RequestParam` 必须显式指定：
  ```java
  @RequestParam(value = "pageNum", defaultValue = "1") long pageNum
  @RequestParam(value = "pageSize", defaultValue = "10") long pageSize
  ```
  **注意 Boot 4.x 不再自动从形参名推断 HTTP 参数名**，必须显式写 `value`。

- 前端所有 Vue 页面的 `ref/reactive` 分页对象、`el-pagination` 绑定、API 传参统一使用 `pageNum/pageSize`。

**历史**：第十五/十六次排查时前端用 `current/size`、后端用 `pageNum/pageSize`，一度写了 `PageParamAliasFilter` 做兼容。全量对齐后已删除该 Filter，保持代码干净。

### jar 包 defaults yml 自动加载

之前的 defaults yml（`web-common-defaults.yml`、`mybatis-plus-defaults.yml`、`druid-defaults.yml` 等 6 个）需要业务模块手动 `spring.config.import` 才生效——没人记得 import 就变成死文件。

**改为 jar 包根目录放 `application.yml`，通过 `spring.config.import` 自动 import defaults 文件。** 业务模块不再需要手动 import，直接继承公共默认值。

**简化效果**：big-auth 的 `application.yml` 从 197 行 → 129 行（删掉 68 行重复的 Sa-Token / MyBatis-Plus / Druid 公共参数等），业务模块只写**差异化配置**（端口、dynamic datasource 具体连接串、License 密钥、国密 SM2 公钥私钥等）。

---

## 📖 使用示例

### 1. 健康检查

**请求**：
```bash
GET http://localhost:8080/api/base/health
```

**响应**：
```json
{
  "success": true,
  "code": "200",
  "message": "操作成功",
  "data": {
    "status": "UP",
    "timestamp": "2026-04-27T10:30:00",
    "service": "bigweb"
  },
  "timestamp": 1234567890
}
```

### 2. 服务信息

**请求**：
```bash
GET http://localhost:8080/api/base/info
```

**响应**：
```json
{
  "success": true,
  "code": "200",
  "message": "操作成功",
  "data": {
    "name": "Bigweb Service",
    "version": "1.3.5-SNAPSHOT",
    "javaVersion": "21.0.9",
    "timestamp": "2026-04-27T10:30:00"
  },
  "timestamp": 1234567890
}
```

### 3. 自定义 Controller 继承 BaseController

```java
@RestController
@RequestMapping("/api/user")
public class UserController extends BaseController {
    
    // 自动继承 health() 和 info() 方法
    
    @GetMapping("/{id}")
    public Result<User> getUser(@PathVariable Long id) {
        // 业务逻辑
    }
}
```

---

## 🔧 配置说明

### 1. CORS 跨域配置

**默认配置**（开发环境）：
```java
config.addAllowedOriginPattern("*");  // 允许所有域名
config.setAllowCredentials(true);      // 允许携带认证信息
```

**生产环境建议**：
```java
// 在业务模块中覆盖 CorsConfig
@Configuration
public class CustomCorsConfig {
    @Bean
    public CorsFilter corsFilter() {
        CorsConfiguration config = new CorsConfiguration();
        config.addAllowedOrigin("https://yourdomain.com");  // 指定域名
        // ...
    }
}
```

### 2. 请求日志拦截器

**日志格式**：
```
>>> 请求开始: GET /api/users | IP: 192.168.1.100 | User-Agent: Mozilla/5.0...
<<< 请求完成: GET /api/users | 状态: 200 | 耗时: 45ms
```

**排除路径**：
- `/actuator/**` - 监控端点
- `/druid/**` - Druid 监控
- `/swagger-resources/**` - API 文档
- `/static/**` - 静态资源
- `/favicon.ico` - 网站图标

### 3. TraceId 链路追踪

**请求头**：
```
X-Trace-Id: abc123def456...
```

**日志输出**：
```
2026-04-27 10:30:00 INFO  c.c.web.controller.UserController:25 abc123de 查询用户信息
```

### 4. 动态数据源配置

`big-web-common` 内置了手写的动态数据源自动配置，支持一个应用连接多个数据库，按 Mapper 层的 `@DS` 注解（或默认 primary）路由到不同数据源。

#### 自动配置注册

Spring Boot 3.x 的自动配置类**必须**在 `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` 中显式声明，不能仅靠 `@Configuration` 注解——因为自动配置类位于 jar 包内，不在任何业务模块的 `@SpringBootApplication` 扫描路径下。

当前注册的自动配置类：

```
big-web-common/src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
---
com.cqcnihao.bigx.web.common.config.CorsAutoConfiguration
com.cqcnihao.bigx.web.common.config.WebMvcAutoConfiguration
com.cqcnihao.bigx.web.common.datasource.DynamicDataSourceAutoConfiguration   ← 动态数据源
```

#### 业务模块 yml 配置

每个使用动态数据源的业务模块必须同时做两件事：

**① 排除 Spring Boot 原生 DataSource 自动配置**（否则会和手写配置打架）：

```yaml
spring:
  autoconfigure:
    exclude:
      - org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration
```

**② 声明动态数据源**：

```yaml
spring:
  datasource:
    dynamic:
      primary: business       # 默认路由的数据源名
      strict: true            # 找不到指定数据源时是否报错（true=报错，false=回退 primary）
      datasource:
        business:
          type: com.alibaba.druid.pool.DruidDataSource
          driver-class-name: com.mysql.cj.jdbc.Driver
          url: jdbc:mysql://127.0.0.1:3306/big_business?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
          username: cqcnihao
          password: cqcnihao
        auth:
          type: com.alibaba.druid.pool.DruidDataSource
          driver-class-name: com.mysql.cj.jdbc.Driver
          url: jdbc:mysql://127.0.0.1:3306/cqc_db?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai
          username: cqcnihao
          password: cqcnihao
```

#### Mapper 层使用

不指定 `@DS` 时自动走 `primary` 数据源；需要切换时标注在 Mapper 接口或 Service 方法上：

```java
// 默认走 primary（business）
public interface OrderMapper extends BaseMapper<Order> { }

// 指定走 auth 库
@DS("auth")
public interface UserMapper extends BaseMapper<User> { }
```

> `@DS` 注解可以标注在 Mapper 接口、Mapper 方法、Service 类、Service 方法上，就近原则。

#### 架构原理

```
业务模块 yml                    big-web-common                       Spring 容器
─────────────────               ────────────────                      ──────────
spring.datasource.dynamic.*  →  DynamicDataSourceProperties        →  绑定配置到对象
                                 →  构造 DruidDataSource 实例
                                 →  包装为 DynamicRoutingDataSource → 注册为 DataSource Bean
                                                                    → MyBatis-Plus 自动注入
```

`DynamicRoutingDataSource` 继承 `AbstractRoutingDataSource`，在 `determineCurrentLookupKey()` 中读取当前线程的数据源 key（由 `@DS` 注解 + AOP 拦截器写入 ThreadLocal），实现运行时切换。

#### 新增模块启用清单

新建一个使用动态数据源的业务模块，按以下步骤逐一完成：

| 序号 | 操作 | 说明 |
|------|------|------|
| ① | pom 引入 `big-web-common` + `mybatis-plus-spring-boot3-starter` + `druid-spring-boot-3-starter` | 基础依赖 |
| ② | `application.yml` 加 `spring.autoconfigure.exclude: DataSourceAutoConfiguration` | 必加，否则 Bean 冲突 |
| ③ | `application.yml` 加 `spring.datasource.dynamic.*` 多库配置 | 至少一个 primary |
| ④ | 启动类加 `@MapperScan("com.xxx.xxx.mapper")` | **精确到 mapper 子包**，不要写父包 |
| ⑤ | Mapper 接口按需加 `@DS("库名")` | 不标则走 primary |

---

## 📊 模块依赖

### 依赖的其他模块

```xml
<!-- 基础模块 -->
<dependency>
    <groupId>com.cqcnihao</groupId>
    <artifactId>big-common</artifactId>
    <version>1.3.5-SNAPSHOT</version>
</dependency>

<!-- 工具模块 -->
<dependency>
    <groupId>com.cqcnihao</groupId>
    <artifactId>big-utils</artifactId>
    <version>1.3.5-SNAPSHOT</version>
</dependency>
```

### 提供的依赖（provided scope）

这些依赖由业务模块提供：

| 依赖 | 用途 |
|------|------|
| spring-boot-starter-web | Spring MVC |
| spring-boot-starter-validation | 参数校验 |
| knife4j-openapi3-jakarta-spring-boot-starter | API 文档 |
| spring-boot-starter-cache | 缓存支持 |
| spring-boot-starter-data-redis | Redis 支持 |
| spring-boot-starter-actuator | 监控端点 |

---

## 🎨 扩展开发

### 1. 添加自定义拦截器

```java
@Configuration
public class CustomWebMvcConfig implements WebMvcConfigurer {
    
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 添加自定义拦截器
        registry.addInterceptor(new MyCustomInterceptor())
                .addPathPatterns("/api/**");
    }
}
```

### 2. 添加自定义过滤器

```java
@Component
public class MyCustomFilter implements Filter {
    
    @Override
    public void doFilter(ServletRequest request, ServletResponse response, 
                        FilterChain chain) throws IOException, ServletException {
        // 过滤器逻辑
        chain.doFilter(request, response);
    }
}
```

### 3. 覆盖默认配置

```java
@Configuration
@Primary  // 优先使用此配置
public class CustomCorsConfig {
    
    @Bean
    public CorsFilter corsFilter() {
        // 自定义 CORS 配置
    }
}
```

---

## 📝 最佳实践

### 1. 业务模块依赖顺序

```xml
<dependencies>
    <!-- 1. 基础模块 -->
    <dependency>
        <groupId>com.cqcnihao</groupId>
        <artifactId>big-common</artifactId>
    </dependency>
    
    <!-- 2. 工具模块 -->
    <dependency>
        <groupId>com.cqcnihao</groupId>
        <artifactId>big-utils</artifactId>
    </dependency>
    
    <!-- 3. Web 通用配置（自动包含 big-common 和 big-utils） -->
    <dependency>
        <groupId>com.cqcnihao</groupId>
        <artifactId>big-web-common</artifactId>
    </dependency>
</dependencies>
```

### 2. 组件扫描配置

```java
// ✅ 推荐：明确指定扫描包
@SpringBootApplication(scanBasePackages = {
    "com.cqcnihao.web.common",
    "com.cqcnihao.auth"
})

// ❌ 不推荐：扫描所有包（可能导致冲突）
@SpringBootApplication
```

### 3. 配置文件管理

**业务模块配置文件**：
```yaml
# application.yml
spring:
  config:
    import:
      - classpath:mybatis-plus-defaults.yml
      - classpath:druid-defaults.yml
      - classpath:redis-defaults.yml
      - classpath:knife4j-defaults.yml
```

**不需要重复配置**：
- CORS 配置（big-web-common 已提供）
- 拦截器配置（big-web-common 已提供）
- TraceId 拦截器（big-utils 已提供）

---

## 🔍 故障排查

### Q1: 跨域不生效？

**检查清单**：
1. ✅ 确认引入了 `big-web-common` 依赖
2. ✅ 确认组件扫描包含了 `com.cqcnihao.web.common`
3. ✅ 确认没有其他 CORS 配置冲突

**解决方案**：
```java
// 查看是否有多个 CorsFilter Bean
@Bean
public CorsFilter corsFilter() {
    // 自定义配置
}
```

### Q2: 拦截器未执行？

**检查清单**：
1. ✅ 确认 `WebMvcConfig` 被扫描到
2. ✅ 确认请求路径不在排除列表中
3. ✅ 确认拦截器注册正确

**调试方法**：
```yaml
logging:
  level:
    com.cqcnihao.web.common.interceptor: DEBUG
```

### Q3: BaseController 接口404？

**检查清单**：
1. ✅ 确认启动类扫描了 `com.cqcnihao.web.common.controller`
2. ✅ 确认没有路径冲突
3. ✅ 确认请求路径正确：`/api/base/health`

### Q4: 启动报错 Property 'sqlSessionFactory' or 'sqlSessionTemplate' are required

**症状**：应用启动到 MyBatis-Plus 扫描 Mapper 阶段时报错，容器里没有 DataSource Bean。

**根因**：`DynamicDataSourceAutoConfiguration` 没有被注册到 Spring Boot 自动配置文件。

**检查清单**：
1. ✅ 打开 `big-web-common/src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`，确认最后一行有 `com.cqcnihao.bigx.web.common.datasource.DynamicDataSourceAutoConfiguration`
2. ✅ 修改后记得 `mvn -o -pl big-web-common install`，否则业务模块还是拉的旧 jar
3. ✅ 确认业务模块 `application.yml` 的 `spring.datasource.dynamic.*` 配置了至少一个数据源

### Q5: 启动报错 NoUniqueBeanDefinitionException — DataSource

**症状**：容器里有两个 DataSource Bean，Spring 不知道注入哪个。

**根因**：业务模块没有排除 Spring Boot 原生的 `DataSourceAutoConfiguration`，于是 Boot 尝试用不存在的单库配置创建一个 DataSource，同时 `DynamicDataSourceAutoConfiguration` 又创建了一个动态的——两个 Bean 撞了。

**修复**：

```yaml
spring:
  autoconfigure:
    exclude:
      - org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration
```

### Q6: @MapperScan 范围太宽导致 Bean 冲突

**症状**：`NoUniqueBeanDefinitionException`，冲突的 Bean 是某个 Service 接口名 + `Impl`，比如 `flowWebhookServiceImpl` vs `flowWebhookService`。

**根因**：`@MapperScan` 的 value 写了父包（比如 `com.cqcnihao.bigx`），MyBatis-Plus 默认不指定 `annotationClass` 时会把包下所有接口都注册成 Mapper Bean——于是 Service 接口也被注册了一份，和 `@Service` 的实现类同名打架。

**修复**：把 `@MapperScan` 精确限定到 Mapper 子包：

```java
// ❌ 错误：扫整个父包
@MapperScan("com.cqcnihao.bigx")

// ✅ 正确：只扫 Mapper 包
@MapperScan("com.cqcnihao.bigx.flow.mapper")
```

---

## 📈 后续规划

### 短期（本周）

- [ ] 迁移文件上传配置
- [ ] 迁移静态资源配置
- [ ] 添加统一的错误页面配置

### 中期（本月）

- [ ] 集成 Sa-Token 认证配置
- [ ] 添加统一的权限拦截器
- [ ] 添加接口限流配置

### 长期（季度）

- [ ] 集成网关配置
- [ ] 添加多租户支持
- [ ] 添加国际化支持

---

## 📞 技术支持

**维护人员**：Bigweb Team  
**联系方式**：support@cqcnihao.com  
**文档版本**：v1.2.1  
**最后更新**：2026-11-22（分页参数规范：前后端全量统一 pageNum/pageSize，删除 PageParamAliasFilter 兼容层；新增 Boot 4.x @RequestParam 显式 value 说明）

---

## ✨ 总结

`big-web-common` 模块的创建实现了：

✅ **配置统一** - 所有 Web 通用配置集中管理  
✅ **代码复用** - 避免各模块重复配置  
✅ **易于维护** - 修改一处，全局生效  
✅ **规范开发** - 提供标准化的 Web 基础配置  

**让业务模块更专注于业务逻辑！** 🚀