package com.finlab.accounting.api.dto;

import com.finlab.common.Money;

/** 凭证分录 DTO。同一分录借贷二选一。 */
public record VoucherEntryDto(String summary, String accountCode, Money debitAmount, Money creditAmount) {}
