package com.finlab.assistant.spi;

/** 模型请求调用的一个工具：调用 id + 工具名 + 入参 JSON。 */
public record LlmToolCall(String id, String toolName, String argumentsJson) {}
