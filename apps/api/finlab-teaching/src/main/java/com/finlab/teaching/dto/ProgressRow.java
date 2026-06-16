package com.finlab.teaching.dto;

/** 进度看板一行：某任务的总人数/已评分/平均分。 */
public record ProgressRow(Long taskId, String title, String industry, String mode,
                          int total, int graded, Integer avgScore) {}
