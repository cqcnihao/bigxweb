package com.cqcnihao.bigx.ai.service.impl;

import com.cqcnihao.bigx.ai.enums.ModelType;
import com.cqcnihao.bigx.ai.service.ChatService;
import com.cqcnihao.bigx.ai.vo.ChatVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Flux;

/**
 * AI 对话服务实现：按模型白名单把请求路由到对应的 {@link ChatClient}。
 */
@Slf4j
@Service
public class ChatServiceImpl implements ChatService {

    private final ChatClient deepseekChatClient;
    private final ChatClient glmChatClient;
    private final ChatClient qwenChatClient;

    public ChatServiceImpl(
            @Qualifier("deepseekChatClient") ChatClient deepseekChatClient,
            @Qualifier("glmChatClient") ChatClient glmChatClient,
            @Qualifier("qwenChatClient") ChatClient qwenChatClient) {
        this.deepseekChatClient = deepseekChatClient;
        this.glmChatClient = glmChatClient;
        this.qwenChatClient = qwenChatClient;
    }

    @Override
    public ChatVO chat(String message, ModelType model) {
        long start = System.currentTimeMillis();
        try {
            String content = clientOf(model).prompt().user(message).call().content();
            log.info("[AI] 同步对话完成 model={} elapsed={}ms", model.getCode(), System.currentTimeMillis() - start);
            ChatVO vo = new ChatVO();
            vo.setContent(content);
            vo.setModel(model.getCode());
            return vo;
        } catch (WebClientResponseException e) {
            log.error("[AI] 同步对话 HTTP 错误 model={} status={} body={}", model.getCode(),
                    e.getStatusCode().value(), e.getResponseBodyAsString());
            throw new RuntimeException("[AI] 模型调用失败: " + e.getStatusCode() + " - " + readableHttpError(e));
        } catch (Exception e) {
            log.error("[AI] 同步对话异常 model={}", model.getCode(), e);
            throw new RuntimeException("[AI] 模型调用失败: " + e.getMessage());
        }
    }

    @Override
    public Flux<String> chatStream(String message, ModelType model) {
        log.info("[AI] 流式对话开始 model={}", model.getCode());
        return clientOf(model).prompt().user(message).stream().content()
                .onErrorResume(e -> {
                    if (e instanceof WebClientResponseException httpErr) {
                        log.error("[AI] 流式对话 HTTP 错误 model={} status={} body={}", model.getCode(),
                                httpErr.getStatusCode().value(), httpErr.getResponseBodyAsString());
                    } else {
                        log.error("[AI] 流式对话失败 model={}", model.getCode(), e);
                    }
                    return Flux.just("\n[模型调用失败] " + readableError(model, e));
                });
    }

    private static String readableError(ModelType model, Throwable e) {
        if (e instanceof WebClientResponseException http) {
            return readableHttpError(http);
        }
        return e.getMessage();
    }

    private static String readableHttpError(WebClientResponseException e) {
        int status = e.getStatusCode().value();
        return switch (status) {
            case 401 -> "API Key 无效或未配置（HTTP 401 Unauthorized）";
            case 403 -> "API Key 无权限访问此资源（HTTP 403 Forbidden）";
            case 429 -> "请求频率超限，请稍后再试（HTTP 429 Too Many Requests）";
            case 400 -> "请求参数错误（HTTP 400 Bad Request）";
            case 500, 502, 503, 504 -> "模型服务暂时不可用（HTTP " + status + "）";
            default -> "HTTP " + status;
        };
    }

    /** 按模型选择 ChatClient（构造器注入三个 @Qualifier Bean，此处仅做路由） */
    private ChatClient clientOf(ModelType model) {
        return switch (model) {
            case DEEPSEEK -> deepseekChatClient;
            case GLM -> glmChatClient;
            case QWEN -> qwenChatClient;
        };
    }
}