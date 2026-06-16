package com.finlab.grading.dto;

/** 判分请求：定位一次作答（学生作答 + 其账套 + 期间）与所属任务（取标准答案）。 */
public record GradeRequest(Long tenantId, Long studentTaskId, Long taskId,
                           Long studentId, Long accountSetId, String period) {}
