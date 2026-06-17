package com.finlab.assistant.dto;

import java.time.LocalDateTime;

/**
 * 会话审计摘要（管理员视角，S10c）。
 * @param messageCount     消息条数（含 USER/ASSISTANT 全状态）
 * @param promptTokens     提示 token 合计（仅 OK 计）
 * @param completionTokens 生成 token 合计（仅 OK 计）
 */
public record ConversationSummaryView(long conversationId, long userId, String role, String title,
                                      Long studentTaskId, String modeAtAsk,
                                      int messageCount, long promptTokens, long completionTokens,
                                      LocalDateTime createdAt) {}
