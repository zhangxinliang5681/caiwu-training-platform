package com.finlab.iam.dto;

import java.util.List;

/** 管理端建用户：账号/姓名/角色/初始口令 + 可选岗位（岗位按不相容职务分离校验）。 */
public record CreateUserRequest(String username, String displayName, String role,
                                String password, List<String> posts) {}
