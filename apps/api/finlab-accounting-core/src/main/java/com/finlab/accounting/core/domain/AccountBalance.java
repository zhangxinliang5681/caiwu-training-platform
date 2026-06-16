package com.finlab.accounting.core.domain;

import com.finlab.common.Money;

/**
 * 单科目余额：期初（自然方向）+ 本期借方发生 + 本期贷方发生 → 期末。
 * 期末 = 借方型: 期初+借−贷；贷方型: 期初+贷−借。
 */
public final class AccountBalance {
    private final Account account;
    private Money opening;
    private Money debitIncurred = Money.ZERO;
    private Money creditIncurred = Money.ZERO;

    public AccountBalance(Account account, Money opening) {
        this.account = account;
        this.opening = opening;
    }
    public AccountBalance(Account account) { this(account, Money.ZERO); }

    public void addDebit(Money m) { this.debitIncurred = this.debitIncurred.add(m); }
    public void addCredit(Money m) { this.creditIncurred = this.creditIncurred.add(m); }

    public Account account() { return account; }
    public Money opening() { return opening; }
    public Money debitIncurred() { return debitIncurred; }
    public Money creditIncurred() { return creditIncurred; }

    /** 期末余额（自然方向）。 */
    public Money closing() {
        return account.element().isDebitNormal()
                ? opening.add(debitIncurred).subtract(creditIncurred)
                : opening.add(creditIncurred).subtract(debitIncurred);
    }
}
