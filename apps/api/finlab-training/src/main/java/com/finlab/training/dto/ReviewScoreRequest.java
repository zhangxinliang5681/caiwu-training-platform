package com.finlab.training.dto;

/** 教师复核改分入参（复核人由后端从登录态取，不由客户端传）。 */
public record ReviewScoreRequest(int reviewedScore, String comment) {}
