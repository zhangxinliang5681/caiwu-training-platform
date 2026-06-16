package com.finlab.assistant.web;

import com.finlab.assistant.AssistantService;
import com.finlab.assistant.dto.AskMessageRequest;
import com.finlab.assistant.dto.AssistantReplyView;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * BizClaw 智能助教 REST。当前登录用户取自 JWT（CurrentContext），考核禁用等裁决在 Service 业务层（非路径 RBAC）。
 * /api/assistant/** 由 SecurityConfig 的 anyRequest().authenticated() 覆盖（认证即可，角色无关）。
 * SSE 流式端点随后补（本期非流式版先行）。
 */
@RestController
@RequestMapping("/api/assistant")
public class AssistantController {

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
}
