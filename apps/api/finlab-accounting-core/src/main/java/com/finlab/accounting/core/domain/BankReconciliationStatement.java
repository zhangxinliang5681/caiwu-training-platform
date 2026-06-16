package com.finlab.accounting.core.domain;

import com.finlab.accounting.core.domain.OutstandingType.Side;
import com.finlab.common.Money;

import java.util.List;

/**
 * 银行存款余额调节表（S5a 白盒）：两侧据未达账项调节至相等。
 * <pre>
 *   企业方调节后 = 企业日记账余额 + Σ(银行已收企业未收) − Σ(银行已付企业未付)
 *   银行方调节后 = 银行对账单余额 + Σ(企业已收银行未收) − Σ(企业已付银行未付)
 * </pre>
 * 平衡 ⇔ 两侧调节后余额相等；不平则 {@link #difference()} 给出差额（企业方−银行方），禁通过。
 * 调节后余额即可动用的实际银行存款。金额全程 {@link Money}（BigDecimal），严禁浮点。
 */
public final class BankReconciliationStatement {
    private final Money companyAdjusted;
    private final Money bankAdjusted;

    public BankReconciliationStatement(Money companyJournalBalance, Money bankStatementBalance,
                                       List<OutstandingItem> outstanding) {
        Money company = companyJournalBalance;
        Money bank = bankStatementBalance;
        for (OutstandingItem it : outstanding) {
            OutstandingType t = it.type();
            Money delta = t.sign() > 0 ? it.amount() : it.amount().negate();
            if (t.side() == Side.COMPANY) company = company.add(delta);
            else bank = bank.add(delta);
        }
        this.companyAdjusted = company;
        this.bankAdjusted = bank;
    }

    public Money companyAdjusted() { return companyAdjusted; }
    public Money bankAdjusted() { return bankAdjusted; }
    /** 差额 = 企业方调节后 − 银行方调节后；0 即调平。 */
    public Money difference() { return companyAdjusted.subtract(bankAdjusted); }
    public boolean balanced() { return companyAdjusted.equalsAmount(bankAdjusted); }
}
