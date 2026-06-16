package com.finlab.accounting.api.dto;

/** 建账请求。 */
public record CreateAccountSetRequest(Long studentId, Long caseId, String industry, String period) {}
