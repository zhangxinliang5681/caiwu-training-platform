package com.finlab.assistant.spi;

import java.util.List;

/**
 * 一次模型回合的请求（厂商无关）。
 * @param model        具体模型 id（适配器内部映射到自家命名）
 * @param systemPrompt 人格 + 准则约束（PromptAssembler 产出）
 * @param messages     对话历史（含已执行的工具结果，TOOL 角色）
 * @param tools        本回合允许的工具规格（来自 AssistantPolicy 白名单）
 * @param maxTokens    单回合生成上限
 */
public record LlmRequest(String model, String systemPrompt, List<LlmMessage> messages,
                         List<LlmToolSpec> tools, int maxTokens) {

    /** 复制本请求，仅替换消息历史（引擎在 agentic loop 里逐轮追加工具结果用）。 */
    public LlmRequest withMessages(List<LlmMessage> newMessages) {
        return new LlmRequest(model, systemPrompt, newMessages, tools, maxTokens);
    }
}
