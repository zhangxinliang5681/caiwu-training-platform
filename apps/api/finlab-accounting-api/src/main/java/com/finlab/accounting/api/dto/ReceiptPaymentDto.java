package com.finlab.accounting.api.dto;

import com.finlab.common.Money;

import java.time.LocalDate;

/**
 * 出纳收付单录入请求。
 * kind：CASH/BANK；direction：RECEIPT/PAYMENT（对货币资金的增/减）。
 */
public record ReceiptPaymentDto(String kind, String direction, LocalDate date, String summary,
                                Money amount, String counterparty, String settleMethod, String billNo) {}
