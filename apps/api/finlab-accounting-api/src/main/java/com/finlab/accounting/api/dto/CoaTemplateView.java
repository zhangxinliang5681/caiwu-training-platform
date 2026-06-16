package com.finlab.accounting.api.dto;

/** 科目模板视图。 */
public record CoaTemplateView(String industry, String code, String name, String element,
                              String direction, String auxType) {}
