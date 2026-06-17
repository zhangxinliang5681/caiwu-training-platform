package com.finlab.assistant.web;

import com.finlab.assistant.AssistantService;
import com.finlab.assistant.dto.AskMessageRequest;
import com.finlab.assistant.dto.AssistantReplyView;
import com.finlab.common.BusinessException;
import com.finlab.common.CurrentContext;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * BizClaw 智能助教 REST。当前登录用户取自 JWT（CurrentContext），考核禁用等裁决在 Service 业务层（非路径 RBAC）。
 * /api/assistant/** 由 SecurityConfig 的 anyRequest().authenticated() 覆盖（认证即可，角色无关）。
 */
@RestController
@RequestMapping("/api/assistant")
public class AssistantController {

    /** SSE 推流用工作线程池（agentic loop 同步阻塞，故不占容器请求线程）。 */
    private static final ExecutorService SSE_POOL = Executors.newCachedThreadPool(r -> {
        Thread t = new Thread(r, "assistant-sse");
        t.setDaemon(true);
        return t;
    });
    private static final long SSE_TIMEOUT_MS = 120_000L;

    private final AssistantService assistantService;

    public AssistantController(AssistantService assistantService) {
        this.assistantService = assistantService;
    }

    /** 提问（非流式）。幂等键经 Idempotency-Key 头传入，防双击重复调 LLM。 */
    @PostMapping("/messages")
    public AssistantReplyView ask(@RequestBody AskMessageRequest req,
                                  @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return assistantService.ask(req.conversationId(), req.studentTaskId(), req.question(), idempotencyKey);
    }

    /**
     * 提问（SSE 流式，打字机）。前端用 fetch+ReadableStream（非 EventSource）POST，故 Bearer 走标准头、
     * 经 JwtAuthFilter 正常鉴权——解决"SSE 如何带 token"。事件：
     * <ul><li>{@code delta}：最终答文本增量</li>
     *     <li>{@code done}：整轮结果视图（conversationId/留痕/token/status）</li>
     *     <li>{@code error}：旁路失败，payload={code,message}</li></ul>
     * CurrentContext 是 ThreadLocal，必须从请求线程捕获后在工作线程重设（否则取不到租户/用户）。
     */
    @PostMapping(value = "/messages/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@RequestBody AskMessageRequest req,
                             @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        CurrentContext.Ctx ctx = CurrentContext.get();   // 在请求线程捕获鉴权上下文
        SSE_POOL.submit(() -> {
            CurrentContext.set(ctx);
            try {
                AssistantReplyView view = assistantService.askStream(
                        req.conversationId(), req.studentTaskId(), req.question(), idempotencyKey,
                        delta -> sendQuietly(emitter, "delta", delta));
                emitter.send(SseEmitter.event().name("done").data(view, MediaType.APPLICATION_JSON));
                emitter.complete();
            } catch (Exception e) {
                String code = e instanceof BusinessException b ? b.getCode() : "ASSISTANT_UNAVAILABLE";
                sendQuietly(emitter, "error", Map.of("code", code,
                        "message", e.getMessage() == null ? "助教暂时不可用" : e.getMessage()));
                emitter.complete();
            } finally {
                CurrentContext.clear();
            }
        });
        return emitter;
    }

    private static void sendQuietly(SseEmitter emitter, String event, Object data) {
        try {
            emitter.send(SseEmitter.event().name(event).data(data));
        } catch (IOException | IllegalStateException ignored) {
            // 客户端已断开/已完成：旁路，不影响主流程
        }
    }
}
