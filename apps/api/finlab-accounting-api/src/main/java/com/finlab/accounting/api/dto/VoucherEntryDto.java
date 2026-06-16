package com.finlab.accounting.api.dto;

import com.finlab.common.Money;

/** 凭证分录 DTO。同一分录借贷二选一；auxItemId（辅助核算项）、cashFlowItemId（现金流量项目）均可选。 */
public record VoucherEntryDto(String summary, String accountCode, Money debitAmount, Money creditAmount,
                             Long auxItemId, Long cashFlowItemId) {
    /** 无辅助、无现金流量项目的便捷构造。 */
    public VoucherEntryDto(String summary, String accountCode, Money debitAmount, Money creditAmount) {
        this(summary, accountCode, debitAmount, creditAmount, null, null);
    }
    /** 仅带辅助核算的便捷构造。 */
    public VoucherEntryDto(String summary, String accountCode, Money debitAmount, Money creditAmount, Long auxItemId) {
        this(summary, accountCode, debitAmount, creditAmount, auxItemId, null);
    }
}
