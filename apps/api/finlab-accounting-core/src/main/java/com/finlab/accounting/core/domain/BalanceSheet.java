package com.finlab.accounting.core.domain;

import com.finlab.common.Money;

import java.util.Collection;

/**
 * 资产负债表（简化）。所有者权益含未分配利润：
 * 结转损益前，权益 = 权益类科目余额 + 当期净利润（动态计入）；
 * 结转后净利润已并入权益类科目，netProfit 归 0，等式仍成立。
 */
public final class BalanceSheet {
    private final Money totalAssets;
    private final Money totalLiabilities;
    private final Money equityAccounts;
    private final Money netProfit;

    public BalanceSheet(Collection<AccountBalance> balances) {
        Money asset = Money.ZERO, liab = Money.ZERO, equity = Money.ZERO;
        for (AccountBalance b : balances) {
            switch (b.account().element()) {
                case ASSET -> asset = asset.add(b.closing());
                case LIABILITY -> liab = liab.add(b.closing());
                case EQUITY -> equity = equity.add(b.closing());
                default -> { /* 损益类通过 netProfit 体现 */ }
            }
        }
        this.totalAssets = asset;
        this.totalLiabilities = liab;
        this.equityAccounts = equity;
        this.netProfit = new IncomeStatement(balances).netProfit();
    }

    public Money totalAssets() { return totalAssets; }
    public Money totalLiabilities() { return totalLiabilities; }
    /** 所有者权益合计（含当期未分配利润）。 */
    public Money totalEquity() { return equityAccounts.add(netProfit); }

    /** 会计等式：资产 = 负债 + 所有者权益。 */
    public boolean equationHolds() {
        return totalAssets.equalsAmount(totalLiabilities.add(totalEquity()));
    }
}
