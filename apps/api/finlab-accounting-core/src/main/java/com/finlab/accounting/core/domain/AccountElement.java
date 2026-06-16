package com.finlab.accounting.core.domain;

import com.finlab.common.DebitCredit;

/** 会计要素及其"自然余额方向"。借方增加：资产/费用；贷方增加：负债/权益/收入。 */
public enum AccountElement {
    ASSET(DebitCredit.DEBIT),
    EXPENSE(DebitCredit.DEBIT),
    LIABILITY(DebitCredit.CREDIT),
    EQUITY(DebitCredit.CREDIT),
    REVENUE(DebitCredit.CREDIT);

    private final DebitCredit normalSide;
    AccountElement(DebitCredit normalSide) { this.normalSide = normalSide; }

    public DebitCredit normalSide() { return normalSide; }
    public boolean isDebitNormal() { return normalSide == DebitCredit.DEBIT; }
}
