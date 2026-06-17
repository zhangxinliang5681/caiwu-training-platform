package com.finlab.tax.dto;

import com.finlab.common.Money;

import java.math.BigDecimal;

/** 销项明细 DTO：不含税销售额 × 税率(一般)/征收率(小规模)。 */
public record VatSalesLineDto(String name, Money exclAmount, BigDecimal rate) {}
