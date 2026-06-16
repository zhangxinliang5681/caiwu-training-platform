package com.finlab.accounting.core.domain;

/** 会计科目（领域视图，S1a 假定为末级科目）。 */
public record Account(String code, String name, AccountElement element) {}
