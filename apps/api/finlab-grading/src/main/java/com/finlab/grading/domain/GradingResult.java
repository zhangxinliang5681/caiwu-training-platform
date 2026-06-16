package com.finlab.grading.domain;

import java.util.List;

/** 整卷判分结果：百分制总分 + 权重明细 + 逐科目结论。 */
public record GradingResult(int score, int totalWeight, int earnedWeight, List<LineOutcome> lines) {}
