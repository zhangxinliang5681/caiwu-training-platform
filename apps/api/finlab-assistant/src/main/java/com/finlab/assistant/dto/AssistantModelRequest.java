package com.finlab.assistant.dto;

/**
 * 新建/更新模型注册入参（S10d）。
 * @param apiKey 明文密钥；**留空=保持原密钥不变**（编辑时不必重填），后端加密后入库、永不回显。
 */
public record AssistantModelRequest(String label, String provider, String modelId, String baseUrl,
                                    String apiKey, Boolean active) {}
