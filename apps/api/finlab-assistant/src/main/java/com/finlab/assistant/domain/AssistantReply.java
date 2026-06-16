package com.finlab.assistant.domain;

import java.util.Set;

/**
 * 一轮问答的结果。
 * @param allowed       是否放行（false＝被 AssistantPolicy 拒绝，未调 LLM）
 * @param denyReason    拒因码（allowed=false 时有值）
 * @param text          助教最终回复（allowed=true 时有值）
 * @param groundingRefs 本轮实际调用过的工具名（取数留痕）
 */
public record AssistantReply(boolean allowed, String denyReason, String text,
                             Set<String> groundingRefs, int promptTokens, int completionTokens) {

    public static AssistantReply denied(String reason) {
        return new AssistantReply(false, reason, null, Set.of(), 0, 0);
    }

    public static AssistantReply ok(String text, Set<String> grounding, int promptTokens, int completionTokens) {
        return new AssistantReply(true, null, text, Set.copyOf(grounding), promptTokens, completionTokens);
    }
}
