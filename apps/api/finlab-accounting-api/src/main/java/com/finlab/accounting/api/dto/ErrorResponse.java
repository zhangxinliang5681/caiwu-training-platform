package com.finlab.accounting.api.dto;

/** 统一错误响应：{ code, message }。 */
public record ErrorResponse(String code, String message) {}
