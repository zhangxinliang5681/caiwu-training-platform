package com.finlab.analysis.domain;

import com.finlab.analysis.domain.FinancialRatio.AnalysisResult;
import com.finlab.analysis.domain.FinancialRatio.FinancialData;
import com.finlab.common.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * S8a 财务比率引擎白盒单测。锚定算例（核对会计等式 资产 1000000 = 负债 400000 + 权益 600000）：
 * 流动资产 600000 / 存货 200000 / 应收账款 150000 / 资产总额 1000000 / 流动负债 300000 /
 * 负债总额 400000 / 所有者权益 600000 / 营业收入 800000 / 营业成本 500000 / 净利润 120000。
 */
class FinancialRatioTest {

    private static FinancialData anchor() {
        return new FinancialData(
                Money.of("600000"), Money.of("200000"), Money.of("150000"), Money.of("1000000"),
                Money.of("300000"), Money.of("400000"), Money.of("600000"),
                Money.of("800000"), Money.of("500000"), Money.of("120000"));
    }

    private static BigDecimal val(AnalysisResult r, String key) {
        return r.expectedAnswers().get(key);
    }

    @Test
    void 偿债能力_四比率精确() {
        AnalysisResult r = FinancialRatio.compute(anchor());
        assertEquals(0, val(r, FinancialRatio.CURRENT_RATIO).compareTo(new BigDecimal("2.00")));        // 600000/300000
        assertEquals(0, val(r, FinancialRatio.QUICK_RATIO).compareTo(new BigDecimal("1.33")));          // 400000/300000
        assertEquals(0, val(r, FinancialRatio.ASSET_LIABILITY_RATIO).compareTo(new BigDecimal("40.00")));// 400000/1000000×100
        assertEquals(0, val(r, FinancialRatio.EQUITY_RATIO).compareTo(new BigDecimal("0.67")));         // 400000/600000
    }

    @Test
    void 盈利能力_四比率精确() {
        AnalysisResult r = FinancialRatio.compute(anchor());
        assertEquals(0, val(r, FinancialRatio.GROSS_PROFIT_MARGIN).compareTo(new BigDecimal("37.50"))); // 300000/800000×100
        assertEquals(0, val(r, FinancialRatio.NET_PROFIT_MARGIN).compareTo(new BigDecimal("15.00")));   // 120000/800000×100
        assertEquals(0, val(r, FinancialRatio.RETURN_ON_EQUITY).compareTo(new BigDecimal("20.00")));    // 120000/600000×100
        assertEquals(0, val(r, FinancialRatio.RETURN_ON_ASSETS).compareTo(new BigDecimal("12.00")));    // 120000/1000000×100
    }

    @Test
    void 营运能力_三比率精确() {
        AnalysisResult r = FinancialRatio.compute(anchor());
        assertEquals(0, val(r, FinancialRatio.RECEIVABLE_TURNOVER).compareTo(new BigDecimal("5.33")));  // 800000/150000
        assertEquals(0, val(r, FinancialRatio.INVENTORY_TURNOVER).compareTo(new BigDecimal("2.50")));   // 500000/200000
        assertEquals(0, val(r, FinancialRatio.TOTAL_ASSET_TURNOVER).compareTo(new BigDecimal("0.80"))); // 800000/1000000
        assertEquals(11, r.ratios().size());
    }

    @Test
    void 分母为零的比率被跳过_不计入标答() {
        // 流动负债 0、应收账款 0、存货 0 → 流动比率/速动比率/产权比率(权益0)/应收周转/存货周转 不可算
        FinancialData d = new FinancialData(
                Money.of("600000"), Money.ZERO, Money.ZERO, Money.of("1000000"),
                Money.ZERO, Money.of("400000"), Money.ZERO,
                Money.of("800000"), Money.of("500000"), Money.of("120000"));
        AnalysisResult r = FinancialRatio.compute(d);
        Map<String, BigDecimal> m = r.expectedAnswers();
        assertFalse(m.containsKey(FinancialRatio.CURRENT_RATIO));      // 分母 流动负债=0
        assertFalse(m.containsKey(FinancialRatio.QUICK_RATIO));        // 分母 流动负债=0
        assertFalse(m.containsKey(FinancialRatio.EQUITY_RATIO));       // 分母 所有者权益=0
        assertFalse(m.containsKey(FinancialRatio.RECEIVABLE_TURNOVER));// 分母 应收账款=0
        assertFalse(m.containsKey(FinancialRatio.INVENTORY_TURNOVER)); // 分母 存货=0
        // 资产负债率/毛利率/净利率/ROA/总资产周转 仍可算（分母非 0）
        assertTrue(m.containsKey(FinancialRatio.ASSET_LIABILITY_RATIO));
        assertEquals(0, m.get(FinancialRatio.RETURN_ON_ASSETS).compareTo(new BigDecimal("12.00")));
    }

    @Test
    void 发展能力_四增长率_给上期期初对比项() {
        // 在锚定基础上补：上期营收 640000 / 上期净利 100000 / 期初资产 800000 / 期初权益 500000
        FinancialData d = new FinancialData(
                Money.of("600000"), Money.of("200000"), Money.of("150000"), Money.of("1000000"),
                Money.of("300000"), Money.of("400000"), Money.of("600000"),
                Money.of("800000"), Money.of("500000"), Money.of("120000"),
                Money.of("640000"), Money.of("100000"), Money.of("800000"), Money.of("500000"));
        AnalysisResult r = FinancialRatio.compute(d);
        assertEquals(15, r.ratios().size()); // 11 + 4 发展能力
        var m = r.expectedAnswers();
        assertEquals(0, m.get(FinancialRatio.REVENUE_GROWTH_RATE).compareTo(new BigDecimal("25.00")));      // (800000-640000)/640000×100
        assertEquals(0, m.get(FinancialRatio.NET_PROFIT_GROWTH_RATE).compareTo(new BigDecimal("20.00")));   // (120000-100000)/100000×100
        assertEquals(0, m.get(FinancialRatio.TOTAL_ASSET_GROWTH_RATE).compareTo(new BigDecimal("25.00")));  // (1000000-800000)/800000×100
        assertEquals(0, m.get(FinancialRatio.CAPITAL_ACCUMULATION_RATE).compareTo(new BigDecimal("20.00")));// (600000-500000)/500000×100
    }

    @Test
    void 无对比基期_发展能力跳过_退化为11比率() {
        // S8a 向后兼容构造（无 priors）→ 增长率分母为 0 跳过
        AnalysisResult r = FinancialRatio.compute(anchor());
        assertEquals(11, r.ratios().size());
        assertFalse(r.expectedAnswers().containsKey(FinancialRatio.REVENUE_GROWTH_RATE));
    }

    @Test
    void 空输入抛异常() {
        assertThrows(IllegalArgumentException.class, () -> FinancialRatio.compute(null));
    }
}
