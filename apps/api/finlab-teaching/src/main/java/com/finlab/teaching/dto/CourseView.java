package com.finlab.teaching.dto;

import java.time.LocalDateTime;

/** 课程读视图。 */
public record CourseView(Long id, String code, String name, String term, String teacherName,
                         String studentClass, String description, String status, LocalDateTime createdAt) {}
