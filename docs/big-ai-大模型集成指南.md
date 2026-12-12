# big-ai 大模型集成指南

> 日期：2026-12-09　模块：big-ai（新增服务）+ 根 pom + big-gateway + bigxvue
> 本文档记录 Spring AI 2.0 集成 DeepSeek / GLM / Qwen 的完整落地：依赖管理、版本约束、多模型配置、对话接口、网关路由与验证。

---

## 一、版本地基（最关键，先读）

| 组件 | 版本 | 约束 |
|---|---|---|
| Spring Boot | 4.1.2 | 项目父版本 |
| Java | 21 | — |
| **Spring AI** | **2.0.0** | **必须用 2.0.x**——1.x 只支持 Boot 3.x；2.0.x 支持 Boot 4.0/4.1 |
| MyBatis-Plus | 3.5.17 | big-ai 不涉及数据库，仅随公共模块传递 |

**踩坑记录**：网上大量 1.x 教程的 `spring.ai.deepseek.chat.enabled`、`OpenAiApi.builder()` 在 2.x 全部失效：
- 2.x 用顶层 `spring.ai.model.chat` 选择启用的模型；`spring.ai.deepseek.chat.enabled` 已移除
- 2.x 底层改用 official `openai-java` SDK，`org.springframework.ai.openai.OpenAiApi` 类**不存在**
- 手动构造 OpenAI 兼容模型：把 `apiKey/baseUrl` 放进 `OpenAiChatOptions`，由 `OpenAiChatModel.Builder` 内部创建 client（见第四节）。**切勿**手动 `new OpenAIClientImpl(ClientOptions)`——会缺 httpClient 导致启动失败

---

## 二、依赖配置

### 1. 根 `pom.xml`：属性 + BOM + 模块

```xml
<properties>
  <!-- Spring AI 2.0.x 仅支持 Spring Boot 4.0.x/4.1.x；1.x 只支持 Boot 3.x，勿降级 -->
  <spring-ai.version>2.0.0</spring-ai.version>
</properties>

<dependencyManagement>
  <dependencies>
    <!-- Spring AI BOM：所有 spring-ai-* starter 版本由它统一管理，子模块不写 version -->
    <dependency>
      <groupId>org.springframework.ai</groupId>
      <artifactId>spring-ai-bom</artifactId>
      <version>${spring-ai.version}</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>

<modules>
  ...
  <module>big-ai</module>
</modules>
```

### 2. `big-ai/pom.xml`：starter 清单

| 依赖 | 用途 |
|---|---|
| `spring-ai-starter-model-deepseek` | DeepSeek 原生协议，自动配置 `DeepSeekChatModel` |
| `spring-ai-starter-model-openai` | GLM / Qwen 走 OpenAI 兼容接口，手动构建 `OpenAiChatModel` |
| `spring-boot-starter-webflux` | 提供 Reactor `Flux` 与 WebClient 响应式栈（SSE 必需） |
| `spring-boot-starter-web` | 保持 SERVLET 栈（与项目其他模块一致；web+webflux 共存时默认 servlet） |
| `big-common` / `big-web-common` / `big-encrypt` / `big-core` | Result 封装 / 网关校验 / 国密 / 全局异常处理 |
| `sa-token-spring-boot3-starter` | `@SaCheckLogin` 鉴权 |
| `spring-cloud-starter-alibaba-nacos-discovery` | 服务注册（`lb://big-ai` 路由） |

> 所有 `spring-ai-*` 依赖**不写 version**，由 BOM 统一管理。

---

## 三、配置文件 `big-ai/src/main/resources/application.yml`

```yaml
spring:
  ai:
    model:
      chat: deepseek          # 2.x 用顶层属性选择自动配置的模型
    deepseek:
      api-key: ${DEEPSEEK_API_KEY}
      base-url: ${DEEPSEEK_BASE_URL:https://api.deepseek.com}
      chat:
        model: ${DEEPSEEK_MODEL:deepseek-chat}

# GLM / Qwen 走 OpenAI 兼容接口（自定义前缀，非 spring.ai.*）
ai:
  temperature: ${AI_TEMPERATURE:0.7}
  glm:
    base-url: ${GLM_BASE_URL:https://open.bigmodel.cn/api/paas/v4}
    api-key: ${GLM_API_KEY}
    model: ${GLM_MODEL:glm-4-flash}
  qwen:
    base-url: ${QWEN_BASE_URL:https://dashscope.aliyuncs.com/compatible-mode/v1}
    api-key: ${QWEN_API_KEY}
    model: ${QWEN_MODEL:qwen-plus}
```

**API Key 一律走环境变量，禁止硬编码**。base-url 是否带 `/v1` 取决于厂商（GLM 用 `/api/paas/v4`，Qwen 用 `/compatible-mode/v1`）。

---

## 四、多模型配置 `AiModelConfig`（核心代码）

三个 `ChatClient` Bean 各持一个模型，业务层用 `@Qualifier` 路由：

```java
@Configuration(proxyBeanMethods = false)
public class AiModelConfig {

    // DeepSeek：starter 自动配置 DeepSeekChatModel
    @Bean("deepseekChatClient")
    public ChatClient deepseekChatClient(DeepSeekChatModel chatModel) {
        return ChatClient.builder(chatModel).build();
    }

    // GLM：Spring AI 2.x 手动构造链路（无 OpenAiApi 类）
    // apiKey/baseUrl 放进 options，由 Builder 内部 OpenAiSetup.setupSyncClient 创建带 httpClient 的 client
    @Bean("glmChatModel")
    public OpenAiChatModel glmChatModel(
            @Value("${ai.glm.base-url}") String baseUrl,
            @Value("${ai.glm.api-key}") String apiKey,
            @Value("${ai.glm.model}") String model,
            @Value("${ai.temperature:0.7}") Double temperature) {
        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .baseUrl(baseUrl)
                .apiKey(apiKey)
                .model(model)
                .temperature(temperature)
                .build();
        return OpenAiChatModel.builder().options(options).build();
    }

    @Bean("glmChatClient")
    public ChatClient glmChatClient(@Qualifier("glmChatModel") OpenAiChatModel chatModel) {
        return ChatClient.builder(chatModel).build();
    }

    // Qwen：同 GLM，换 base-url / api-key / model
    // ...（见源码）
}
```

**为什么 `spring.ai.model.chat: deepseek`**：只让 DeepSeek 走自动配置，GLM/Qwen 完全手动构建，避免 OpenAI starter 自动配置产生多余 `OpenAiChatModel` bean 导致注入歧义。

---

## 五、对话接口

### 1. 请求 DTO（`ChatRequestDTO`）

```java
@NotBlank @Size(max = 8000) private String message;   // 用户提问
@NotBlank private String model;                        // deepseek / glm / qwen
```

模型白名单用 `ModelType` 枚举（`DEEPSEEK`/`GLM`/`QWEN`），`ModelType.fromCode()` 拒绝非法值，防注入与配置绕过。

### 2. 服务层（`ChatServiceImpl`）

```java
// 同步：一次性返回完整回复
client.prompt().user(message).call().content();

// 流式：逐 token 返回（SSE）
client.prompt().user(message).stream().content()
     .onErrorResume(e -> Flux.just("\n[模型调用失败] " + e.getMessage()));
```

`onErrorResume` 确保模型调用失败时 SSE 不会静默中断，而是发一条可读错误片段。

### 3. Controller（`ChatController`，路径前缀 `/ai`）

| 端点 | 方法 | 返回 | 说明 |
|---|---|---|---|
| `POST /ai/chat` | 同步 | `Result<ChatVO>` | 一次性返回完整回复 |
| `POST /ai/chat/stream` | SSE | `Flux<String>` | `produces=text/event-stream`，逐 token 推送 |
| `GET /ai/models` | — | `Result<List<String>>` | 可用模型列表 |

类级注解：`@SaCheckLogin`（复用现有登录态）、`@SmPlain`（SSE 流不能被响应加密 Advice 处理，明文豁免；网关 HMAC 签名 + HTTPS 保障传输安全）。

---

## 六、路由接入

| 位置 | 配置 |
|---|---|
| `big-gateway/application.yml` | `big-ai` 路由：`Path=/ai/**` → `lb://big-ai`，`StripPrefix=0` + `SignRequest`（与其他服务一致） |
| `bigxvue/vite.config.js` | 代理前缀数组加 `'/ai'` |

前端调用示例（SSE 用 `fetch` 读流，或 `EventSource` 若改 GET）：

```js
// 同步
const { data } = await request.post('/ai/chat', { message, model: 'deepseek' })

// 流式（fetch + ReadableStream）
const resp = await fetch('/ai/chat/stream', {
  method: 'POST',
  headers: { 'Content-Type': 'application/json', Authorization: token },
  body: JSON.stringify({ message, model: 'deepseek' })
})
const reader = resp.body.getReader()
// 循环 reader.read() 逐块追加到界面
```

---

## 七、验证结果

| 检查项 | 结果 |
|---|---|
| Maven 编译 | `mvn -pl big-ai -am compile` → BUILD SUCCESS（9 个 class 生成） |
| 离线编译 | `mvn -o -pl big-ai -am compile` → BUILD SUCCESS（证明本地依赖齐全） |
| 全量重编 | `mvn -o -pl big-ai -am clean compile` → BUILD SUCCESS（6 模块重编、约 139 源文件，恢复被 clean 误删的依赖模块输出，见坑 6） |
| IDE 诊断 | 0 errors / 0 warnings；IDEA 重建 Maven 模型后 big-ai orderEntry 251 → 294，Spring AI 5 个核心库全部解析成功 |
| **运行时启动** | `Started AiApplication in 16.778 seconds`，Tomcat 8084，Nacos 注册 `big-ai 127.0.0.1:8084 register finished` |
| **网关校验** | 直连 `http://127.0.0.1:8084/ai/models`（无签名头）→ 403「请求必须经过网关」，证明 `GatewayValidationFilter` 生效 |
| API 兼容性 | javap 核对 2.0.0：`OpenAiChatOptions` 带 `baseUrl/apiKey`，由 `OpenAiChatModel.Builder` 内部 `OpenAiSetup.setupSyncClient` 创建 client |

**启动前必做**：yml 里三个模型的 apiKey 都带了 `sk-placeholder-*` 占位默认值，**本地无需注入任何环境变量即可启动**（仅通过 `Assert.hasText` 校验，真实调用会失败）。真实对话前必须注入 `DEEPSEEK_API_KEY` / `GLM_API_KEY` / `QWEN_API_KEY`；生产环境还必须注入 `GATEWAY_VALIDATION_SECRET`、`SM2_PRIVATE_KEY`、`SM3_MAC_KEY`（代码库中的 dev 默认值仅限本地，日志会告警）。

---

## 七.五、启动排障实录（Spring AI 2.x + 无库模块）

启动时连续遇到 7 个错误，逐一修复后才跑通。这些是 Spring AI 2.x 与本项目公共模块的典型坑：

| # | 报错 | 根因 | 修复 |
|---|---|---|---|
| 1 | `` `httpClient` is required, but was not set `` | 手动 `new OpenAIClientImpl(ClientOptions)` 再 `.openAiClient(client)`，绕过了 Spring AI 的 httpClient 装配 | **不手动建 client**：把 `apiKey/baseUrl` 放进 `OpenAiChatOptions`，由 `OpenAiChatModel.Builder` 内部 `OpenAiSetup.setupSyncClient` 创建（见第四节） |
| 2 | `No qualifying bean of type 'FileUploadTaskMapper'` | `AiApplication` 扫了 `web.common`，`FileUploadServiceImpl` 被组件扫描注册，但它的 Mapper 没被扫 | 扫描范围去掉 `web.common`（web-common 基础设施靠 AutoConfiguration.imports 加载，不依赖扫描） |
| 3 | `No qualifying bean of type 'OperationLogMapper'` | `OperationLogAutoConfiguration` 通过 imports 加载且 `@MapperScan`，默认开启，但 big-ai 无数据库 | `application.yml` 加 `audit.log.enabled: false` |
| 4 | `At least one credential source must be specified`（OpenAiAudioSpeechModel） | OpenAI starter 为 image/embedding/audio/moderation 等逐个自动建 bean，均未配 `spring.ai.openai.api-key` | `spring.ai.model.image/embedding/audio.transcription/audio.speech/moderation` 全设 `none` |
| 5 | `Failed to determine suitable jdbc url` | big-web-common 传递带入 jdbc + druid，Boot 自动建数据源但无 url | `spring.autoconfigure.exclude` 排除 `DataSourceAutoConfiguration` 等 4 项 |
| 6 | `ClassNotFoundException: com.cqcnihao.bigx.web.common.config.WebCommonDefaultsPostProcessor`（`Unable to instantiate factory class ... for EnvironmentPostProcessor`） | 之前 clean 删掉了 `big-web-common/target/classes` 未重编，类缺失；但 `spring.factories` 旧机制仍按类名反射加载它 → 找不到类。**注意**：`EnvironmentPostProcessor` 在 Boot 3+ 仍必须走 `spring.factories`（`.imports` 只适用于自动配置类），IDEA 用两份注册（spring.factories + EnvironmentPostProcessor.imports）本身没错，错在类不在 classpath | 全量重编依赖模块：`mvn -o -pl big-ai -am clean compile`，恢复 `WebCommonDefaultsPostProcessor.class`（3086 字节）。不要用 IDEA 单模块编译，它可能缺依赖模块输出 |
| 7 | `DeepSeek API key must be set`（`Assert.hasText`，`DeepSeekChatAutoConfiguration.deepSeekApi`） | `application.yml` 里 `spring.ai.deepseek.api-key: ${DEEPSEEK_API_KEY:}` —— 环境变量未设时默认为**空字符串**，触发断言失败。GLM/Qwen 都有 `sk-placeholder-*` 占位默认值，唯独 DeepSeek 是空的 | 给占位默认值：`api-key: ${DEEPSEEK_API_KEY:sk-placeholder-deepseek}`（仅用于本地启动通过 Assert 校验，真实调用仍需注入 `DEEPSEEK_API_KEY`） |

**关键认知**：
- Spring AI 2.x starter 会为**所有模型类型**（chat/image/embedding/audio/moderation）自动建 bean。只用 chat 时，其余必须用 `spring.ai.model.*=none` 显式关闭，否则因缺 apiKey 启动失败。
- 无数据库的模块引入 `big-web-common` 后，必须关闭 `audit.log` 并排除 JDBC 自动配置；网关校验/响应包装仍由 AutoConfiguration.imports 正常加载。
- **"编译通过"≠"能启动"**：前 5 个错误都是运行时 bean 创建失败，只有真正启动才能发现。
- **IDEA 单模块编译的坑**：clean 后若只编译 `big-ai`，依赖模块（`big-web-common` 等）的 `target/classes` 可能残缺，导致 `spring.factories` 里注册的类反射加载失败。用 `-am`（also make）全量重编所有依赖模块，或直接用 Maven 多模块构建。
- **占位 apiKey 要一致**：所有模型的 `${ENV:default}` 默认值都应是合法占位串（如 `sk-placeholder-*`），不能留空，否则 Spring AI 的 `Assert.hasText` 会在启动时直接拒绝。

---

## 八、经验教训

1. **版本地基先确认**：Boot 4.x 必须配 Spring AI 2.x，1.x 教程全部失效——动手前先用 `javap` 核对 jar 里的真实 API，不要照抄博客。
2. **文档与 jar 可能不一致**：web_fetch 拿到的 2.1 文档示例 `OpenAiApi.builder()` 在 2.0/2.1 的 jar 里根本不存在，以实际 jar 的 `javap` 输出为准。
3. **web + webflux 共存安全**：Spring Boot 默认 SERVLET 栈（有 `DispatcherServlet`），SSE 在 MVC 下正常工作，webflux starter 只提供 Reactor/WebClient 依赖。
4. **SSE 与加密 Advice**：`Flux<String>` + `text/event-stream` 走非 Jackson 转换器，天然不被响应加密；再加类级 `@SmPlain` 双保险，GLOBAL 模式也不受影响。
5. **环境变量注入密钥**：所有 API Key 走 `${ENV_VAR:placeholder}`——占位默认值必须是合法串（如 `sk-placeholder-*`），不能留空（否则 Spring AI 2.x 的 `Assert.hasText` 启动即失败）；本地可用占位串跑通启动，真实调用与生产环境必须注入真实密钥，杜绝硬编码泄露。

---

## 九、前端 AI 对话页面

### 新增文件

| 文件 | 说明 |
|---|---|
| `bigxvue/src/api/ai.js` | `chat()` / `listModels()` / `chatStream()`（fetch + ReadableStream SSE） |
| `bigxvue/src/views/AiChat.vue` | 对话页面：模型切换、流式/同步开关、消息气泡、停止生成、Enter 发送 |

### 改动

- `bigxvue/src/router/index.js`：`/` children 加 `ai/chat` 路由，图标 `MagicStick`，分组"业务管理"
  - **未设 `permission`**：后端 `ChatController` 仅 `@SaCheckLogin`（登录即可），设具体权限码会导致普通用户被守卫打回 `/dashboard`

### 关键实现点

1. **`_skipEncrypt: true`**：后端 `@SmPlain` 是明文端点，必须豁免 `request.js` 的 SM2/SM4 自动加密，否则后端按明文解析失败。安全由 HTTPS + 网关签名保障。
2. **流式必须原生 fetch**：`text/event-stream` 是纯文本流，axios 响应拦截器会按 JSON 处理而失败；`chatStream()` 用 `fetch` + `getReader()` 手动解析 SSE 帧（`data:` 行、空行分隔、裸文本兼容），并带 `Authorization` 头。
3. **SSE 帧解析**：Spring MVC 的 `Flux<String>` 会将片段封装为 `data: xxx\n\n`，解析器按 `\n\n` 切帧、提取 `data:` 内容，兼容多 data 行与裸文本。
4. **AbortController**：停止生成时 `abort()`，捕获 `AbortError` 显示"[已停止生成]"，不留半截假回复。
5. **体验细节**：`pre-wrap` 保留换行、逐字追加 + 光标闪烁、自动滚动到底部、Enter 发送 / Shift+Enter 换行。

### 验证

| 检查项 | 结果 |
|---|---|
| ESLint | `src/api/ai.js` / `AiChat.vue` / `router/index.js` → EXIT=0，无警告 |
| Vite 构建 | `npm run build` → `built in 15.52s`，EXIT=0 |
| 产物 | `AiChat-ByfaCvyT.js`（6KB）+ `AiChat-_rP-lY84.css`（2.1KB）正确生成 |

### 联调步骤

1. 注入密钥环境变量，启动 big-ai（8084），重启网关
2. 前端 `npm run dev`，登录后侧边栏"业务管理 → AI 对话"
3. 选模型、输入问题发送：流式模式观察逐字输出，同步模式一次性返回
4. 切换 GLM/Qwen 前确保对应 `*_API_KEY` 已配置，否则模型调用失败（流中显示"[模型调用失败]"错误片段）
