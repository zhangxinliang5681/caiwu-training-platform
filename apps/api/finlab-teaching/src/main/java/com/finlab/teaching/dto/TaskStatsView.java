package com.finlab.teaching.dto;

import java.util.List;

/** 单任务成绩统计。distribution=分数段分布（已评分学生）。 */
public record TaskStatsView(Long taskId, String title, int total,
                            int notStarted, int inProgress, int submitted, int graded,
                            Integer avgScore, Integer maxScore, Integer minScore,
                            List<Bucket> distribution) {

    /** 分数段（如 "90-100"）及人数。 */
    public record Bucket(String label, int count) {}
}
