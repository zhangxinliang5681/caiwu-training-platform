package com.finlab.accounting.core.domain;

import com.finlab.common.Money;

/** 一笔待勾对的记录：企业银行日记账 或 银行对账单 的一行。金额恒为正，方向区分收/付。 */
public record ReconciliationEntry(String ref, ReceiptPayment direction, Money amount) {
    public ReconciliationEntry {
        if (ref == null || ref.isBlank()) throw new IllegalArgumentException("对账记录须有引用号");
        if (direction == null) throw new IllegalArgumentException("对账记录须有收付方向：" + ref);
        if (amount == null || amount.isZero() || amount.isNegative())
            throw new IllegalArgumentException("对账金额须为正：" + ref);
    }
}
