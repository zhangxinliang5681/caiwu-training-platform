package com.finlab.tax.dto;

import com.finlab.common.Money;

import java.math.BigDecimal;

/**
 * 建企业所得税申报题入参。
 * taxRate 为空默认 25%（{@code CitCalculation.STANDARD_RATE}）；profitTotal 可为负（亏损）。
 * dataSource：{@code MANUAL}（手工录入，默认，用 profitTotal）/ {@code LEDGER}（账上取数，利润总额取自利润表 netProfit，
 * 此时 profitTotal 入参被忽略）。纳税调整增减为账外税会差异，两种数据源都手工录入。
 */
public record CitTaskDto(String period, String title, String mode,
                         Money profitTotal, Money adjustIncrease, Money adjustDecrease, BigDecimal taxRate,
                         String dataSource) {}
