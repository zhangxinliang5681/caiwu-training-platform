package com.finlab.assistant.dto;

/** 生成标准答案草稿的请求：业务描述 + 行业。 */
public record DraftRequest(String businessDescription, String industry) {}
