package com.finlab.accounting.api.dto;

/** 账套列表视图。 */
public record AccountSetView(Long id, Long studentId, Long caseId, String industry, String period, String status) {}
