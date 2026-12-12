package com.cqcnihao.bigx.ai.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.cqcnihao.bigx.ai.dto.ChatRequestDTO;
import com.cqcnihao.bigx.ai.enums.ModelType;
import com.cqcnihao.bigx.ai.service.ChatService;
import com.cqcnihao.bigx.ai.vo.ChatVO;
import com.cqcnihao.bigx.common.Result;
import com.cqcnihao.bigx.encrypt.annotation.SmPlain;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

/**
 * AI 对话端点：同步问答 + SSE 流式问答。
 *
 * <p>{@code @SmPlain} 类级豁免原因：流式端点是 {@code Flux<String>} 的 SSE 通道，
 * 响应加密 Advice 不能处理响应式流，强行加密会破坏逐 token 输出；同步端点一并按明文，
 * 与网关 {@code /ai/**} 的 SignRequest 签名链路配合保证传输安全。</p>
 */
@Tag(name = "AI 对话", description = "DeepSeek / GLM / Qwen 大模型同步与流式对话")
@RestController
@RequestMapping("/ai")
@RequiredArgsConstructor
@SaCheckLogin
@SmPlain
public class ChatController {

    private final ChatService chatService;

    @Operation(summary = "同步对话", description = "一次性返回模型完整回复")
    @PostMapping("/chat")
    public Result<ChatVO> chat(@Valid @RequestBody ChatRequestDTO dto) {
        ModelType model = ModelType.fromCode(dto.getModel());
        return Result.success(chatService.chat(dto.getMessage(), model));
    }

    @Operation(summary = "流式对话（SSE）", description = "逐 token 推送模型回复，Content-Type: text/event-stream")
    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<String> chatStream(@Valid @RequestBody ChatRequestDTO dto) {
        ModelType model = ModelType.fromCode(dto.getModel());
        return chatService.chatStream(dto.getMessage(), model);
    }

    @Operation(summary = "可用模型列表")
    @org.springframework.web.bind.annotation.GetMapping("/models")
    public Result<java.util.List<String>> models() {
        return Result.success(java.util.Arrays.stream(ModelType.values())
                .map(ModelType::getCode)
                .toList());
    }
}
