package com.finlab.accounting.api.dto;

/** 账套内科目视图（用于 F7 科目参照）。 */
public record AccountView(String code, String name, String element, String direction, String auxType) {}
