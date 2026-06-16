package com.finlab.accounting.core.domain;

import com.finlab.accounting.api.dto.VoucherDto;
import com.finlab.accounting.api.dto.VoucherEntryDto;
import com.finlab.common.Money;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/** 期末结转损益：把收入/费用类科目余额结平，差额计入未分配利润（教学简化口径）。 */
public final class ProfitCarryForward {
    private ProfitCarryForward() {}

    /**
     * 生成结转损益凭证：借记收入（冲平）、贷记费用（冲平）、差额计入未分配利润。
     * @param retainedCode 未分配利润科目编码
     */
    public static VoucherDto buildClosingVoucher(Long accountSetId, LocalDate date,
                                                 Collection<AccountBalance> balances, String retainedCode) {
        List<VoucherEntryDto> entries = new ArrayList<>();
        Money revenue = Money.ZERO, expense = Money.ZERO;
        for (AccountBalance b : balances) {
            Money c = b.closing();
            if (c.isZero()) continue;
            switch (b.account().element()) {
                case REVENUE -> { entries.add(new VoucherEntryDto("结转损益", b.account().code(), c, null)); revenue = revenue.add(c); }
                case EXPENSE -> { entries.add(new VoucherEntryDto("结转损益", b.account().code(), null, c)); expense = expense.add(c); }
                default -> { }
            }
        }
        Money netProfit = revenue.subtract(expense);
        if (!netProfit.isZero()) {
            if (netProfit.isNegative()) {
                entries.add(new VoucherEntryDto("结转损益", retainedCode, netProfit.negate(), null)); // 亏损借记
            } else {
                entries.add(new VoucherEntryDto("结转损益", retainedCode, null, netProfit));          // 盈利贷记
            }
        }
        return new VoucherDto(accountSetId, "记", 9999, date, 0, entries);
    }
}
