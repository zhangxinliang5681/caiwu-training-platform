package com.finlab.assistant.dto;

/**
 * 模型注册视图（管理端，S10d）。**绝不含明文密钥**——只给是否已配置 + 掩码。
 * @param keyConfigured 是否已配置密钥
 * @param keyMasked     掩码（如 ••••abcd / 未配置）
 */
public record AssistantModelView(long id, String label, String provider, String modelId, String baseUrl,
                                 boolean active, boolean keyConfigured, String keyMasked, String createdAt) {}
