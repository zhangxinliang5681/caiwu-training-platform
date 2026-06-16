package com.finlab.assistant.domain;

/**
 * 工具执行的服务端可信上下文（绝不来自模型）：账套/期间/作答 id。
 * 由 web 层从当前会话 + CurrentContext 绑定，保证学生只能读本人当前账套。
 * 账套相关工具要求 accountSetId 非空；判分相关工具要求 studentTaskId 非空。
 */
public record AssistantToolContext(Long accountSetId, String period, Long studentTaskId) {}
