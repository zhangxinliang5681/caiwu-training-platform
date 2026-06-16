package com.finlab.assistant.domain;

import com.finlab.assistant.spi.LlmToolCall;

/**
 * 工具执行器：把模型请求的一个工具调用映射到他域只读服务，返回结果文本（喂回模型）。
 * 实现方（AssistantService 注入）必须强制 {@code CurrentContext}（tenantId+userId+accountSetId），
 * 保证学生只能读本人当前账套——账套隔离落地点。
 */
@FunctionalInterface
public interface ToolExecutor {
    String execute(LlmToolCall call);
}
