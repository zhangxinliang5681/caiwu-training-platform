package com.finlab.accounting.api.dto;

import java.util.List;

/**
 * 分步法成本核算题（S6f，逐步结转法）。
 *
 * @param period 会计期间 yyyy-MM
 * @param title 题目标题
 * @param mode 训练模式 PRACTICE/EXAM
 * @param steps 生产步骤（工序/车间），按列表顺序逐步结转半成品；末步完工=产成品
 */
public record StepTaskDto(String period, String title, String mode, List<StepDto> steps) {}
