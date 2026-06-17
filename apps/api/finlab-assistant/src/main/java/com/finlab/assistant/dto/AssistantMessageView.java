package com.finlab.assistant.dto;

import java.time.LocalDateTime;

/** 会话消息明细（管理员审计视角，S10c）。含失败/拒绝/取数留痕，便于追溯。 */
public record AssistantMessageView(long id, String sender, String content, String model,
                                   int promptTokens, int completionTokens, String groundingRefs,
                                   String status, String errorCode, LocalDateTime createdAt) {}
