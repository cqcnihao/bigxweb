package com.cqcnihao.bigx.ai.config;

import com.openai.models.ChatModel;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.deepseek.DeepSeekChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 多模型 ChatClient 配置。
 *
 * <p>三个模型各持一个独立的 {@link ChatModel} Bean，业务层通过 {@code @Qualifier} 按模型选择：
 * <ul>
 *   <li><b>deepseek</b>：官方 starter 自动配置 {@link DeepSeekChatModel}，原生协议；</li>
 *   <li><b>glm</b>：智谱 GLM，走 OpenAI 兼容接口；</li>
 *   <li><b>qwen</b>：阿里通义千问，同样走 OpenAI 兼容接口。</li>
 * </ul>
 *
 * <p><b>Spring AI 2.x 构造 OpenAI 兼容模型的正确姿势</b>：底层用 official openai-java SDK，
 * {@code OpenAiApi} 类已移除。apiKey/baseUrl 通过 {@link OpenAiChatOptions} 传入，
 * 由 {@code OpenAiChatModel.Builder} 内部调用 {@code OpenAiSetup.setupSyncClient} 创建
 * 带 httpClient 的 client。<b>切勿</b>手动 {@code new OpenAIClientImpl(ClientOptions)} 再
 * {@code .openAiClient(...)}——那样 httpClient 为 null，启动时报
 * {@code `httpClient` is required, but was not set}。</p>
 *
 * <p>自动配置的模型由 {@code spring.ai.model.chat} 决定，本项目固定为 {@code deepseek}，
 * GLM/Qwen 完全手动构建，避免自动配置产生多余 bean 导致注入歧义。</p>
 */
@Configuration(proxyBeanMethods = false)
public class AiModelConfig {

    // ==================== DeepSeek（原生 starter 自动配置） ====================

    @Bean("deepseekChatClient")
    public ChatClient deepseekChatClient(DeepSeekChatModel chatModel) {
        return ChatClient.builder(chatModel).build();
    }

    // ==================== GLM（智谱，OpenAI 兼容接口） ====================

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

    // ==================== Qwen（通义千问，OpenAI 兼容接口） ====================

    @Bean("qwenChatModel")
    public OpenAiChatModel qwenChatModel(
            @Value("${ai.qwen.base-url}") String baseUrl,
            @Value("${ai.qwen.api-key}") String apiKey,
            @Value("${ai.qwen.model}") String model,
            @Value("${ai.temperature:0.7}") Double temperature) {
        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .baseUrl(baseUrl)
                .apiKey(apiKey)
                .model(model)
                .temperature(temperature)
                .build();
        return OpenAiChatModel.builder().options(options).build();
    }

    @Bean("qwenChatClient")
    public ChatClient qwenChatClient(@Qualifier("qwenChatModel") OpenAiChatModel chatModel) {
        return ChatClient.builder(chatModel).build();
    }
}
