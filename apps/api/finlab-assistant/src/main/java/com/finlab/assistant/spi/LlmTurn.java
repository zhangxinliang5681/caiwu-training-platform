package com.finlab.assistant.spi;

import java.util.List;

/**
 * 模型一回合的产出：文本 +（可选）工具调用请求 + token 计数。
 * toolCalls 非空＝模型要先调工具再继续；为空＝这就是最终答。
 */
public record LlmTurn(String text, List<LlmToolCall> toolCalls, int promptTokens, int completionTokens) {

    public boolean wantsTools() { return toolCalls != null && !toolCalls.isEmpty(); }

    /** 便捷构造：最终文本答（无工具）。 */
    public static LlmTurn finalText(String text, int promptTokens, int completionTokens) {
        return new LlmTurn(text, List.of(), promptTokens, completionTokens);
    }

    /** 便捷构造：请求调工具。 */
    public static LlmTurn callTools(List<LlmToolCall> calls, int promptTokens, int completionTokens) {
        return new LlmTurn(null, calls, promptTokens, completionTokens);
    }
}
