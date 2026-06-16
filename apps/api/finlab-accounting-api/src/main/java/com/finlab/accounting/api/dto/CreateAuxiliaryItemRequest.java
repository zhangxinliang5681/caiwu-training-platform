package com.finlab.accounting.api.dto;

/** 新建辅助核算项请求。 */
public record CreateAuxiliaryItemRequest(String auxType, String code, String name) {}
