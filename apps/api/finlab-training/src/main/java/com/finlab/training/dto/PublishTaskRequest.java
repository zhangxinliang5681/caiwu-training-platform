package com.finlab.training.dto;

/** 教师发布实训任务请求。 */
public record PublishTaskRequest(String title, String industry, String difficulty, String period, String mode) {}
