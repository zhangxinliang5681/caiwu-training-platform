package com.finlab.iam.dto;

import java.util.List;

/** 管理端用户视图：含角色 + 岗位（不相容职务分离的呈现单位）。 */
public record AdminUserView(Long id, String username, String displayName,
                            String role, String status, List<String> posts) {}
