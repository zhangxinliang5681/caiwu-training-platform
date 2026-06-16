package com.finlab.iam;

import java.util.List;

/** 当前认证用户（JWT 解析后置入 SecurityContext 的 principal）。纯数据，无框架依赖。 */
public record AuthenticatedUser(Long userId, Long tenantId, String username,
                                String displayName, Role role, List<Post> posts) {}
