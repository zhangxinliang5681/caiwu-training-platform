package com.finlab.accounting.core.domain;

import com.finlab.common.Money;

import java.util.Collection;

/** 试算平衡：本期借贷发生平衡 + 期末借贷方余额平衡。 */
public final class TrialBalance {
    private TrialBalance() {}

    /** 发生额平衡：Σ借方发生 = Σ贷方发生。 */
    public static boolean incurredBalanced(Ledger ledger) {
        return ledger.totalDebitIncurred().equalsAmount(ledger.totalCreditIncurred());
    }

    /** 期末余额平衡：借方型科目期末合计 = 贷方型科目期末合计（假定无科目反向）。 */
    public static boolean closingBalanced(Collection<AccountBalance> balances) {
        Money debitSide = Money.ZERO, creditSide = Money.ZERO;
        for (AccountBalance b : balances) {
            if (b.account().element().isDebitNormal()) debitSide = debitSide.add(b.closing());
            else creditSide = creditSide.add(b.closing());
        }
        return debitSide.equalsAmount(creditSide);
    }
}
