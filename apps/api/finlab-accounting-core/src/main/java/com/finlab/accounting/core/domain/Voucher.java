package com.finlab.accounting.core.domain;

import com.finlab.accounting.api.dto.VoucherDto;
import com.finlab.accounting.api.dto.VoucherEntryDto;
import com.finlab.common.Money;

/** 凭证领域对象：借贷平衡校验等核心规则（纯 Java，可单测，不依赖 Spring/DB）。 */
public final class Voucher {
    private final VoucherDto data;
    public Voucher(VoucherDto data) { this.data = data; }

    public Money totalDebit() {
        Money sum = Money.ZERO;
        for (VoucherEntryDto e : data.entries()) if (e.debitAmount() != null) sum = sum.add(e.debitAmount());
        return sum;
    }
    public Money totalCredit() {
        Money sum = Money.ZERO;
        for (VoucherEntryDto e : data.entries()) if (e.creditAmount() != null) sum = sum.add(e.creditAmount());
        return sum;
    }
    /** 借贷平衡：借方合计 == 贷方合计。 */
    public boolean isBalanced() { return totalDebit().equalsAmount(totalCredit()); }
}
