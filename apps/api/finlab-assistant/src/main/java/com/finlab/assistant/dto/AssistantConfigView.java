package com.finlab.assistant.dto;

/** 租户级助教配额/开关视图（S10c）。 */
public record AssistantConfigView(long tenantId, boolean enabled, int dailyMessageQuota) {}
