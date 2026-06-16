package com.finlab.teaching.dto;

/** 案例列表视图。lineCount=标准答案行数。 */
public record CaseView(Long id, String title, String industry, String difficulty,
                       String period, String mode, String businessDesc, int lineCount) {}
