package com.finlab.analysis.domain;

import com.finlab.accounting.api.ReportingService.BalanceSheetView;
import com.finlab.accounting.api.ReportingService.IncomeStatementView;
import com.finlab.accounting.api.ReportingService.TrialBalanceView;

import java.math.BigDecimal;
import java.util.List;

/**
 * S8a-2 账上取数：把本账套的报表（科目余额表 + 资产负债表 + 利润表）按标准会计科目编码归集为财务分析报表项（白盒，纯 Java）。
 *
 * <p>双轨第二轨——区别于手工录入：报表数据从已记账账簿自动带出（教师/学生一键预填，仍可手工校对覆盖）。
 * 只读账、不改账（承 grading/teaching 复用 accounting-api 公开接口范式）。**发展能力对比项需多期，不在账上取数范围**（留手工填）。
 *
 * <p>归集口径（标准 COA 编码；为预填默认值，教师可校对）：
 * <ul>
 *   <li>流动资产 = 货币资金(1001/1002/1012)+交易性金融资产(1101)+应收票据(1121)+应收账款(1122)+预付账款(1123)+其他应收款(1221)+存货(14xx) 的期末余额合计</li>
 *   <li>存货 = 14xx 合计；应收账款 = 1122</li>
 *   <li>流动负债 = 短期借款(2001)+应付票据(2201)+应付账款(2202)+预收账款(2203)+应付职工薪酬(2211)+应交税费(2221)+应付利息(2231)+其他应付款(2241)</li>
 *   <li>营业成本 = 主营业务成本(6401)+其他业务成本(6402)（未结转损益时科目余额表可取）</li>
 *   <li>资产总额/负债总额/所有者权益 取自资产负债表；营业收入/净利润 取自利润表（核算引擎已算，直接透传）</li>
 * </ul>
 */
public final class FinancialDataFromBooks {
    private FinancialDataFromBooks() {}

    static final List<String> CURRENT_ASSET_PREFIXES =
            List.of("1001", "1002", "1012", "1101", "1121", "1122", "1123", "1221", "14");
    static final String INVENTORY_PREFIX = "14";
    static final String ACCOUNTS_RECEIVABLE_CODE = "1122";
    static final List<String> CURRENT_LIABILITY_PREFIXES =
            List.of("2001", "2201", "2202", "2203", "2211", "2221", "2231", "2241");
    static final List<String> OPERATING_COST_CODES = List.of("6401", "6402");

    /** 账上取数归集出的报表项（10 项，2 位）。 */
    public record BookFigures(BigDecimal currentAssets, BigDecimal inventory, BigDecimal accountsReceivable,
                              BigDecimal totalAssets, BigDecimal currentLiabilities, BigDecimal totalLiabilities,
                              BigDecimal ownerEquity, BigDecimal revenue, BigDecimal operatingCost,
                              BigDecimal netProfit) {}

    public static BookFigures map(TrialBalanceView tb, BalanceSheetView bs, IncomeStatementView is) {
        if (tb == null || bs == null || is == null)
            throw new IllegalArgumentException("账上取数需要科目余额表/资产负债表/利润表");
        return new BookFigures(
                sumByPrefixes(tb, CURRENT_ASSET_PREFIXES),
                sumByPrefixes(tb, List.of(INVENTORY_PREFIX)),
                sumByPrefixes(tb, List.of(ACCOUNTS_RECEIVABLE_CODE)),
                bs.totalAssets().value(),
                sumByPrefixes(tb, CURRENT_LIABILITY_PREFIXES),
                bs.totalLiabilities().value(),
                bs.totalEquity().value(),
                is.revenue().value(),
                sumByPrefixes(tb, OPERATING_COST_CODES),
                is.netProfit().value());
    }

    /** 汇总科目余额表中编码以任一前缀开头的科目期末余额。 */
    private static BigDecimal sumByPrefixes(TrialBalanceView tb, List<String> prefixes) {
        BigDecimal sum = BigDecimal.ZERO;
        for (var row : tb.rows()) {
            String code = row.accountCode();
            if (code == null) continue;
            for (String p : prefixes) {
                if (code.startsWith(p)) {
                    sum = sum.add(row.closing() == null ? BigDecimal.ZERO : row.closing().value());
                    break; // 命中一个前缀即计入，避免重复累加（前缀互斥）
                }
            }
        }
        return sum;
    }
}
