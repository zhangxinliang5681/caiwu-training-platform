package com.finlab.accounting.api.dto;

import com.finlab.common.Money;

import java.time.LocalDate;
import java.util.List;

/**
 * 银行对账单录入/导入请求（按账套×期间一张，幂等覆盖）。
 * source：MANUAL/IMPORT；行 direction：RECEIPT/PAYMENT（银行进账/扣款，折算为对企业账户的增/减）。
 */
public record BankStatementDto(String period, Money endingBalance, String source, List<Line> lines) {

    public record Line(LocalDate date, String summary, String direction, Money amount, String counterparty) {}
}
