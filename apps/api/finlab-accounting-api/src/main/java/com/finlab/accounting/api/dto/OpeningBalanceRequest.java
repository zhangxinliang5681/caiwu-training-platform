package com.finlab.accounting.api.dto;

import com.finlab.common.DebitCredit;
import com.finlab.common.Money;

/** 录入期初余额请求。 */
public record OpeningBalanceRequest(String accountCode, DebitCredit direction, Money amount) {}
