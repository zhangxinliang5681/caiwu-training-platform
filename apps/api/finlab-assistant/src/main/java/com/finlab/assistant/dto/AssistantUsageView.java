package com.finlab.assistant.dto;

/** 租户级用量汇总（管理员仪表，S10c）。token 仅 OK 计；失败/拒绝单列计数。 */
public record AssistantUsageView(long messageCount, long promptTokens, long completionTokens,
                                 long failedCount, long deniedCount) {}
