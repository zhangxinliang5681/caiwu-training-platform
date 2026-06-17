package com.finlab.assistant.spi;

/**
 * 一次请求解析出的"用哪个模型"——provider + 模型 id + 端点 + 明文密钥（仅进程内传递，不出网/不落库）。
 * 由 AssistantModelService 从 DB active 行解密得出，无行时回退启动期默认（保持既有行为）。
 */
public record ResolvedModel(String provider, String modelId, String baseUrl, String apiKey) {}
