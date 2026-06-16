package com.finlab.training.dto;

/** 学生任务视图（含本人作答进度）。studentTaskId 为本人作答记录 id（未开始时为 null），判分结果按它查询。 */
public record StudentTaskView(Long taskId, Long studentTaskId, String title, String industry, String mode,
                              String period, String status, Long accountSetId, Integer score) {}
