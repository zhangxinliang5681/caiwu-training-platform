package com.finlab.accounting.api;

import com.finlab.common.Money;

import java.time.LocalDate;
import java.util.List;

/** 账簿与报表查询（读侧）：科目余额表/试算平衡、资产负债表、利润表、明细账。数据由已记账凭证实时汇总。 */
public interface ReportingService {

    /** 科目余额表（即试算平衡表）。 */
    TrialBalanceView trialBalance(Long accountSetId, String period);

    /** 资产负债表（简化）。 */
    BalanceSheetView balanceSheet(Long accountSetId, String period);

    /** 利润表（简化）。 */
    IncomeStatementView incomeStatement(Long accountSetId, String period);

    /** 明细账（含逐笔余额）。 */
    SubsidiaryLedgerView subsidiaryLedger(Long accountSetId, String period, String accountCode);

    /** 某科目的辅助核算余额（按辅助项分解）。 */
    AuxiliaryBalanceView auxiliaryBalances(Long accountSetId, String period, String accountCode);

    /** 现金流量表（直接法，按现金流量项目标注汇总，并与货币资金变动勾稽）。 */
    CashFlowStatementView cashFlowStatement(Long accountSetId, String period);

    record TrialBalanceRow(String accountCode, String accountName, String direction,
                           Money opening, Money debitIncurred, Money creditIncurred, Money closing) {}

    record TrialBalanceView(List<TrialBalanceRow> rows, Money totalDebitClosing,
                            Money totalCreditClosing, boolean balanced) {}

    record BalanceSheetView(Money totalAssets, Money totalLiabilities, Money totalEquity, boolean equationHolds) {}

    record IncomeStatementView(Money revenue, Money expense, Money netProfit) {}

    record LedgerRow(LocalDate voucherDate, Integer voucherNo, String summary,
                     Money debit, Money credit, Money balance) {}

    record SubsidiaryLedgerView(String accountCode, String accountName, Money opening, List<LedgerRow> rows) {}

    record AuxiliaryBalanceRow(String auxType, String auxCode, String auxName,
                               Money opening, Money debitIncurred, Money creditIncurred, Money closing) {}

    record AuxiliaryBalanceView(String accountCode, String accountName, List<AuxiliaryBalanceRow> rows) {}

    record CashFlowLine(String itemCode, String itemName, Money inflow, Money outflow) {}

    record CashFlowSection(String activity, List<CashFlowLine> lines, Money netAmount) {}

    /** netIncrease=各活动净额合计；cashNetChangeByBalance=货币资金期末-期初；reconciled=两者勾稽相等。 */
    record CashFlowStatementView(List<CashFlowSection> sections, Money netIncrease,
                                 Money cashNetChangeByBalance, boolean reconciled) {}
}
