package com.finlab.accounting.core.domain;

import com.finlab.common.Money;

import java.util.Collection;

/** 利润表（简化）：净利润 = 收入 − 费用。 */
public final class IncomeStatement {
    private final Money revenue;
    private final Money expense;

    public IncomeStatement(Collection<AccountBalance> balances) {
        Money rev = Money.ZERO, exp = Money.ZERO;
        for (AccountBalance b : balances) {
            switch (b.account().element()) {
                case REVENUE -> rev = rev.add(b.closing());
                case EXPENSE -> exp = exp.add(b.closing());
                default -> { /* 非损益类不参与 */ }
            }
        }
        this.revenue = rev;
        this.expense = exp;
    }

    public Money revenue() { return revenue; }
    public Money expense() { return expense; }
    public Money netProfit() { return revenue.subtract(expense); }
}
