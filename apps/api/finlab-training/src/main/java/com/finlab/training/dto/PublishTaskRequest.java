package com.finlab.training.dto;

import java.time.LocalDateTime;

/**
 * 教师发布实训任务请求。
 * S9b-2 加任务时间窗口：openAt 开放时间 / closeAt 截止时间 / durationMinutes 考核时长（均可空=无约束/默认）。
 */
public record PublishTaskRequest(String title, String industry, String difficulty, String period, String mode,
                                 LocalDateTime openAt, LocalDateTime closeAt, Integer durationMinutes,
                                 String description) {

    /** 向后兼容：旧 5 参（无时间窗口/题目说明）。 */
    public PublishTaskRequest(String title, String industry, String difficulty, String period, String mode) {
        this(title, industry, difficulty, period, mode, null, null, null, null);
    }

    /** 向后兼容：8 参（有时间窗口、无题目说明）。 */
    public PublishTaskRequest(String title, String industry, String difficulty, String period, String mode,
                              LocalDateTime openAt, LocalDateTime closeAt, Integer durationMinutes) {
        this(title, industry, difficulty, period, mode, openAt, closeAt, durationMinutes, null);
    }
}
