package com.finlab.training.dto;

/** 实训任务视图（教师端）。 */
public record TrainingTaskView(Long id, String title, String industry, String difficulty,
                               String period, String mode, String source, String status) {}
