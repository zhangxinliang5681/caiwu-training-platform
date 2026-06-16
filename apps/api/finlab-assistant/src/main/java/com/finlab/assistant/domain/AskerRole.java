package com.finlab.assistant.domain;

/** 提问者角色。与 iam.Role 解耦以保持 domain 纯净（web 层把当前登录角色字符串映射到此枚举）。 */
public enum AskerRole { STUDENT, TEACHER, ADMIN }
