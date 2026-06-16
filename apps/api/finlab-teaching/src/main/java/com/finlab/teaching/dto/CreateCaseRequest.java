package com.finlab.teaching.dto;

import com.finlab.grading.dto.StandardLineDto;

import java.util.List;

/** 新建案例：基本信息 + 标准答案模板（复用 grading 的 StandardLineDto）。 */
public record CreateCaseRequest(String title, String industry, String difficulty, String period,
                                String mode, String businessDesc, List<StandardLineDto> lines) {}
