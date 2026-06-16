package com.finlab.iam.dto;

/** 登录响应：JWT + 用户信息。 */
public record LoginResponse(String token, UserView user) {}
