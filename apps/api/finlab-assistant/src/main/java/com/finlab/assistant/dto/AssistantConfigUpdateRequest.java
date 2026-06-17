package com.finlab.assistant.dto;

/** 管理员更新助教配额/开关入参（字段为 null 表示不改）。 */
public record AssistantConfigUpdateRequest(Boolean enabled, Integer dailyMessageQuota) {}
