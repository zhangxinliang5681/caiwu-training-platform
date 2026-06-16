package com.finlab.grading.dto;

import java.util.List;

/**
 * 整卷判分结果视图。
 * score=生效分（reviewedScore 有则取之，否则=autoScore 自动分）；reviewedScore/reviewComment 为教师人工复核信息（未复核为 null）。
 */
public record GradingResultView(int score, int autoScore, Integer reviewedScore, String reviewComment,
                                int totalWeight, int earnedWeight, List<LineResultView> lines) {}
