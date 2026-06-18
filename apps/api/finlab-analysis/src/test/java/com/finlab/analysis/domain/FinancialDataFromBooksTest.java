package com.finlab.analysis.domain;

import com.finlab.accounting.api.ReportingService.BalanceSheetView;
import com.finlab.accounting.api.ReportingService.IncomeStatementView;
import com.finlab.accounting.api.ReportingService.TrialBalanceRow;
import com.finlab.accounting.api.ReportingService.TrialBalanceView;
import com.finlab.analysis.domain.FinancialDataFromBooks.BookFigures;
import com.finlab.common.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** S8a-2 账上取数归集白盒单测：按标准 COA 编码把科目余额表/三表归集为报表项。 */
class FinancialDataFromBooksTest {

    private static TrialBalanceRow row(String code, String balance) {
        return new TrialBalanceRow(code, code, "DEBIT", Money.ZERO, Money.ZERO, Money.ZERO, Money.of(balance));
    }

    @Test
    void 按编码归集流动资产_存货_应收_流动负债_营业成本() {
        TrialBalanceView tb = new TrialBalanceView(List.of(
                row("1002", "650000"),  // 银行存款 → 流动资产
                row("1122", "263000"),  // 应收账款 → 流动资产 + 应收
                row("1405", "140000"),  // 库存商品 → 流动资产 + 存货
                row("1601", "300000"),  // 固定资产 → 非流动，不计流动资产
                row("2221", "13000"),   // 应交税费 → 流动负债
                row("2501", "500000"),  // 长期借款 → 非流动负债，不计流动负债
                row("6401", "60000")),  // 主营业务成本 → 营业成本
                Money.ZERO, Money.ZERO, true);
        BalanceSheetView bs = new BalanceSheetView(Money.of("1353000"), Money.of("513000"), Money.of("840000"), true);
        IncomeStatementView is = new IncomeStatementView(Money.of("100000"), Money.of("60000"), Money.of("40000"));

        BookFigures f = FinancialDataFromBooks.map(tb, bs, is);
        assertEquals(0, f.currentAssets().compareTo(new BigDecimal("1053000")));   // 650000+263000+140000（不含 1601 固定资产）
        assertEquals(0, f.inventory().compareTo(new BigDecimal("140000")));        // 1405
        assertEquals(0, f.accountsReceivable().compareTo(new BigDecimal("263000")));// 1122
        assertEquals(0, f.currentLiabilities().compareTo(new BigDecimal("13000"))); // 2221（不含 2501 长期借款）
        assertEquals(0, f.operatingCost().compareTo(new BigDecimal("60000")));      // 6401
        // 三表项透传
        assertEquals(0, f.totalAssets().compareTo(new BigDecimal("1353000")));
        assertEquals(0, f.totalLiabilities().compareTo(new BigDecimal("513000")));
        assertEquals(0, f.ownerEquity().compareTo(new BigDecimal("840000")));
        assertEquals(0, f.revenue().compareTo(new BigDecimal("100000")));
        assertEquals(0, f.netProfit().compareTo(new BigDecimal("40000")));
    }

    @Test
    void 编码前缀互斥不重复累加_存货只计一次() {
        // 1405 同时匹配 "14" 前缀（流动资产里也含 "14"）——流动资产里 1405 只计一次
        TrialBalanceView tb = new TrialBalanceView(List.of(row("1405", "200000")), Money.ZERO, Money.ZERO, true);
        BalanceSheetView bs = new BalanceSheetView(Money.of("200000"), Money.ZERO, Money.of("200000"), true);
        IncomeStatementView is = new IncomeStatementView(Money.ZERO, Money.ZERO, Money.ZERO);
        BookFigures f = FinancialDataFromBooks.map(tb, bs, is);
        assertEquals(0, f.currentAssets().compareTo(new BigDecimal("200000"))); // 不因 1122/14 双前缀重复累加
        assertEquals(0, f.inventory().compareTo(new BigDecimal("200000")));
    }

    @Test
    void 空报表抛异常() {
        assertThrows(IllegalArgumentException.class, () -> FinancialDataFromBooks.map(null, null, null));
    }
}
