package com.finlab.tax.dto;

import com.finlab.common.Money;

/** 进项明细 DTO（仅一般纳税人）：可抵扣进项税额。 */
public record VatInputLineDto(String name, Money deductibleVat) {}
