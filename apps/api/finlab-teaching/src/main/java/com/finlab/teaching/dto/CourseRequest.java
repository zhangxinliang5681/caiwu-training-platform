package com.finlab.teaching.dto;

/** 新建/修改课程入参。status 缺省 ACTIVE。 */
public record CourseRequest(String code, String name, String term, String teacherName,
                            String studentClass, String description, String status) {}
