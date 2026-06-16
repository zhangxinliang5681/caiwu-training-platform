package com.finlab.iam.dto;

import java.util.List;

/** 分配岗位入参（后端按不相容职务分离校验）。 */
public record AssignPostsRequest(List<String> posts) {}
