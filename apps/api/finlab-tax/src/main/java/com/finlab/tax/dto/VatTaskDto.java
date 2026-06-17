package com.finlab.tax.dto;

import com.finlab.common.Money;

import java.util.List;

/**
 * 建增值税申报题入参。
 * taxpayerType=GENERAL 一般纳税人/SMALL_SCALE 小规模；mode=PRACTICE/EXAM。
 * 一般纳税人用 sales + inputs + priorCredit；小规模仅 sales（rate=征收率），inputs/priorCredit 忽略。
 */
public record VatTaskDto(String period, String title, String taxpayerType, String mode,
                         List<VatSalesLineDto> sales, List<VatInputLineDto> inputs, Money priorCredit) {}
