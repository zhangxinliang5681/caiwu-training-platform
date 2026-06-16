package com.finlab.assistant.dto;

import java.util.List;

/**
 * 一轮问答结果视图。
 * @param allowed       是否放行（false=被裁决拒绝，如考核模式）
 * @param denyReason    拒因码（allowed=false）
 * @param content       助教回复 或 拒绝提示文案
 * @param groundingRefs 本轮调用过的工具名（取数留痕，前端可显示"引用了哪些系统数据"）
 * @param status        OK/DENIED/FAILED
 */
public record AssistantReplyView(Long conversationId, Long messageId, boolean allowed, String denyReason,
                                 String content, List<String> groundingRefs,
                                 int promptTokens, int completionTokens, String status) {}
