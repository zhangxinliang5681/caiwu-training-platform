package com.finlab.iam.dto;

import java.util.List;

/** 用户视图（前端会话）：role 决定进哪个 portal，posts 决定能做哪些操作（岗位 RBAC）。 */
public record UserView(Long id, String username, String displayName,
                       String role, List<String> posts, Long tenantId) {}
