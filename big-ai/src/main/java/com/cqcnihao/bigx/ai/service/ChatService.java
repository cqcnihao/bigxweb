package com.cqcnihao.bigx.ai.service;

import com.cqcnihao.bigx.ai.enums.ModelType;
import com.cqcnihao.bigx.ai.vo.ChatVO;
import reactor.core.publisher.Flux;

/**
 * AI 对话服务。按模型白名单路由到对应的 ChatClient。
 */
public interface ChatService {

    /** 同步对话：一次性返回完整回复 */
    ChatVO chat(String message, ModelType model);

    /** 流式对话：逐 token 返回回复片段（SSE） */
    Flux<String> chatStream(String message, ModelType model);
}
