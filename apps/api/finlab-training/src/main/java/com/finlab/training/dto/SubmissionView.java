package com.finlab.training.dto;

/** 教师视角的一条学生作答（用于全班批改看板）。score 为生效分（含人工复核）。 */
public record SubmissionView(Long studentTaskId, Long studentId, String status,
                             Integer score, Long accountSetId) {}
