package com.finlab.accounting.core.domain;

import com.finlab.accounting.api.dto.VoucherDto;
import com.finlab.accounting.api.dto.VoucherEntryDto;
import com.finlab.common.BusinessException;
import com.finlab.common.Money;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 账簿（领域内存视图）：以期初余额建立账户，过账平衡凭证后得到各科目期末余额。
 * 记账前强制借贷平衡（红线），账户未知则拒绝。
 */
public final class Ledger {
    private final Map<String, AccountBalance> balances = new LinkedHashMap<>();

    public Ledger(Collection<AccountBalance> openingBalances) {
        for (AccountBalance b : openingBalances) balances.put(b.account().code(), b);
    }

    /** 过账一张凭证。 */
    public void post(VoucherDto voucher) {
        if (!new Voucher(voucher).isBalanced()) {
            throw new BusinessException("VOUCHER_UNBALANCED", "借贷不平衡，拒绝过账");
        }
        for (VoucherEntryDto e : voucher.entries()) {
            AccountBalance b = balances.get(e.accountCode());
            if (b == null) throw new BusinessException("ACCOUNT_NOT_FOUND", "科目不存在：" + e.accountCode());
            if (e.debitAmount() != null && !e.debitAmount().isZero()) b.addDebit(e.debitAmount());
            if (e.creditAmount() != null && !e.creditAmount().isZero()) b.addCredit(e.creditAmount());
        }
    }

    public AccountBalance of(String code) { return balances.get(code); }
    public Collection<AccountBalance> all() { return balances.values(); }

    /** 本期借方发生合计。 */
    public Money totalDebitIncurred() {
        Money s = Money.ZERO;
        for (AccountBalance b : balances.values()) s = s.add(b.debitIncurred());
        return s;
    }
    /** 本期贷方发生合计。 */
    public Money totalCreditIncurred() {
        Money s = Money.ZERO;
        for (AccountBalance b : balances.values()) s = s.add(b.creditIncurred());
        return s;
    }
}
