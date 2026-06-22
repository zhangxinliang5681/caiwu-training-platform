package com.finlab.training.dto;

/**
 * 学生任务视图（含本人作答进度）。studentTaskId 为本人作答记录 id（未开始时为 null），判分结果按它查询。
 * S9b-2：durationMinutes 考核时长（分钟，EXAM 用，null=前端默认），供学生端倒计时读真值。
 */
public record StudentTaskView(Long taskId, Long studentTaskId, String title, String industry, String mode,
                              String period, String status, Long accountSetId, Integer score,
                              Integer durationMinutes, String description) {}
