package com.finlab.assistant.spi;

import java.util.List;

/**
 * 对话消息（厂商无关）。为正确映射到 Anthropic 等的严格 tool-use 协议，ASSISTANT 回合可携带其请求的工具调用，
 * TOOL 结果回合携带对应的 toolCallId（与 tool_use 配对）。
 *
 * @param role       USER / ASSISTANT / TOOL（TOOL=工具执行结果回喂给模型）
 * @param content    文本（TOOL 时为工具结果文本；ASSISTANT 请求工具时可为 null）
 * @param toolCalls  ASSISTANT 本回合请求的工具调用（仅 ASSISTANT 有意义，否则空）
 * @param toolCallId TOOL 结果对应的工具调用 id（仅 TOOL 有意义）
 */
public record LlmMessage(Role role, String content, List<LlmToolCall> toolCalls, String toolCallId) {

    public enum Role { USER, ASSISTANT, TOOL }

    public static LlmMessage user(String content) {
        return new LlmMessage(Role.USER, content, List.of(), null);
    }

    public static LlmMessage assistant(String content) {
        return new LlmMessage(Role.ASSISTANT, content, List.of(), null);
    }

    /** 模型请求调工具的助手回合（含可选的调用前文本）。 */
    public static LlmMessage assistantToolCalls(String content, List<LlmToolCall> toolCalls) {
        return new LlmMessage(Role.ASSISTANT, content, toolCalls == null ? List.of() : toolCalls, null);
    }

    /** 工具执行结果回喂。 */
    public static LlmMessage toolResult(String toolCallId, String content) {
        return new LlmMessage(Role.TOOL, content, List.of(), toolCallId);
    }
}
