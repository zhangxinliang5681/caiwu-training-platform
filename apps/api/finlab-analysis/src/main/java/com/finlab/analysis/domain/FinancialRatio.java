package com.finlab.analysis.domain;

import com.finlab.common.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * S8a 财务比率分析（白盒，纯 Java，不依赖 Spring/DB）。
 *
 * <p>同一引擎双用：既算教师标准答案、又算判分基准（{@link FinancialAnalysisGrading}），零口径漂移（承 ADR-012/017）。
 * 红线：判分确定性、可逐行审、AI 不参与；金额一律 {@link Money}(BigDecimal)；比率商保留 2 位 HALF_UP。
 *
 * <p>三大类（S8a；发展能力需多期数据，留 S8a-2）：
 * <ul>
 *   <li><b>偿债能力</b>：流动比率 / 速动比率 / 资产负债率 / 产权比率</li>
 *   <li><b>盈利能力</b>：销售毛利率 / 销售净利率 / 净资产收益率(ROE) / 总资产报酬率</li>
 *   <li><b>营运能力</b>：应收账款周转率 / 存货周转率 / 总资产周转率</li>
 * </ul>
 *
 * <p>口径说明：手工录入轨——报表数据由教师建题给定（账上取数预填留 S8a-2）。营运能力周转率 MVP 用期末余额（非平均余额），
 * 单账套单期限制；总资产报酬率 MVP 用净利润简化（规范应为息税前利润/平均总资产）。分母为 0 的比率不可算 → 跳过（不计入标答、不判分）。
 */
public final class FinancialRatio {
    private FinancialRatio() {}

    private static final BigDecimal HUNDRED = new BigDecimal("100");
    /** 商的中间精度（再 setScale(2) 定稿，避免二次舍入伪差）。 */
    private static final int DIV_SCALE = 8;
    private static final int OUT_SCALE = 2;

    /** 单位：MULTIPLE 倍 / PERCENT 百分比 / TIMES 周转次数。 */
    public enum Unit { MULTIPLE, PERCENT, TIMES }

    /**
     * 报表数据（手工录入轨）。资产负债表项 + 利润表项 + 发展能力对比项（上期/期初）。允许为空（按 0 处理）。
     */
    public record FinancialData(
            Money currentAssets, Money inventory, Money accountsReceivable, Money totalAssets,
            Money currentLiabilities, Money totalLiabilities, Money ownerEquity,
            Money revenue, Money operatingCost, Money netProfit,
            // 发展能力（S8a-2）：上期营业收入/上期净利润/期初资产总额/期初所有者权益。
            // 缺省 null（按 0）→ 对应增长率分母为 0 被跳过，向后兼容 S8a（无发展能力项时仍为 11 比率）。
            Money priorRevenue, Money priorNetProfit, Money priorTotalAssets, Money priorOwnerEquity) {

        /** 向后兼容构造（S8a 三大类、无发展能力对比项）。 */
        public FinancialData(Money currentAssets, Money inventory, Money accountsReceivable, Money totalAssets,
                             Money currentLiabilities, Money totalLiabilities, Money ownerEquity,
                             Money revenue, Money operatingCost, Money netProfit) {
            this(currentAssets, inventory, accountsReceivable, totalAssets, currentLiabilities, totalLiabilities,
                    ownerEquity, revenue, operatingCost, netProfit, null, null, null, null);
        }
    }

    /** 单个比率：键 + 值（2 位）+ 单位。 */
    public record Ratio(String key, BigDecimal value, Unit unit) {}

    /** 分析结果：有序比率清单（仅含可算比率）。 */
    public record AnalysisResult(List<Ratio> ratios) {
        /** 逐比率展开为 键→标准值（判分基准）。 */
        public Map<String, BigDecimal> expectedAnswers() {
            Map<String, BigDecimal> m = new LinkedHashMap<>();
            ratios.forEach(r -> m.put(r.key(), r.value()));
            return m;
        }
    }

    // ---- 比率键（与 docs/ubiquitous-language.md §8 对齐） ----
    public static final String CURRENT_RATIO = "CURRENT_RATIO";                 // 流动比率
    public static final String QUICK_RATIO = "QUICK_RATIO";                     // 速动比率
    public static final String ASSET_LIABILITY_RATIO = "ASSET_LIABILITY_RATIO"; // 资产负债率
    public static final String EQUITY_RATIO = "EQUITY_RATIO";                   // 产权比率
    public static final String GROSS_PROFIT_MARGIN = "GROSS_PROFIT_MARGIN";     // 销售毛利率
    public static final String NET_PROFIT_MARGIN = "NET_PROFIT_MARGIN";         // 销售净利率
    public static final String RETURN_ON_EQUITY = "RETURN_ON_EQUITY";           // 净资产收益率
    public static final String RETURN_ON_ASSETS = "RETURN_ON_ASSETS";           // 总资产报酬率
    public static final String RECEIVABLE_TURNOVER = "RECEIVABLE_TURNOVER";     // 应收账款周转率
    public static final String INVENTORY_TURNOVER = "INVENTORY_TURNOVER";       // 存货周转率
    public static final String TOTAL_ASSET_TURNOVER = "TOTAL_ASSET_TURNOVER";   // 总资产周转率
    // 发展能力（S8a-2，需上期/期初对比项）
    public static final String REVENUE_GROWTH_RATE = "REVENUE_GROWTH_RATE";             // 营业收入增长率
    public static final String NET_PROFIT_GROWTH_RATE = "NET_PROFIT_GROWTH_RATE";       // 净利润增长率
    public static final String TOTAL_ASSET_GROWTH_RATE = "TOTAL_ASSET_GROWTH_RATE";     // 总资产增长率
    public static final String CAPITAL_ACCUMULATION_RATE = "CAPITAL_ACCUMULATION_RATE"; // 资本积累率

    public static AnalysisResult compute(FinancialData d) {
        if (d == null) throw new IllegalArgumentException("财务分析报表数据不能为空");
        BigDecimal currentAssets = v(d.currentAssets());
        BigDecimal inventory = v(d.inventory());
        BigDecimal accountsReceivable = v(d.accountsReceivable());
        BigDecimal totalAssets = v(d.totalAssets());
        BigDecimal currentLiabilities = v(d.currentLiabilities());
        BigDecimal totalLiabilities = v(d.totalLiabilities());
        BigDecimal ownerEquity = v(d.ownerEquity());
        BigDecimal revenue = v(d.revenue());
        BigDecimal operatingCost = v(d.operatingCost());
        BigDecimal netProfit = v(d.netProfit());

        List<Ratio> ratios = new ArrayList<>();
        // 偿债能力
        add(ratios, CURRENT_RATIO, multiple(currentAssets, currentLiabilities), Unit.MULTIPLE);
        add(ratios, QUICK_RATIO, multiple(currentAssets.subtract(inventory), currentLiabilities), Unit.MULTIPLE);
        add(ratios, ASSET_LIABILITY_RATIO, percent(totalLiabilities, totalAssets), Unit.PERCENT);
        add(ratios, EQUITY_RATIO, multiple(totalLiabilities, ownerEquity), Unit.MULTIPLE);
        // 盈利能力
        add(ratios, GROSS_PROFIT_MARGIN, percent(revenue.subtract(operatingCost), revenue), Unit.PERCENT);
        add(ratios, NET_PROFIT_MARGIN, percent(netProfit, revenue), Unit.PERCENT);
        add(ratios, RETURN_ON_EQUITY, percent(netProfit, ownerEquity), Unit.PERCENT);
        add(ratios, RETURN_ON_ASSETS, percent(netProfit, totalAssets), Unit.PERCENT);
        // 营运能力
        add(ratios, RECEIVABLE_TURNOVER, multiple(revenue, accountsReceivable), Unit.TIMES);
        add(ratios, INVENTORY_TURNOVER, multiple(operatingCost, inventory), Unit.TIMES);
        add(ratios, TOTAL_ASSET_TURNOVER, multiple(revenue, totalAssets), Unit.TIMES);
        // 发展能力（增长率/积累率；分母=上期/期初对比项，为 0 则跳过——无对比基期不可算增长）
        BigDecimal priorRevenue = v(d.priorRevenue());
        BigDecimal priorNetProfit = v(d.priorNetProfit());
        BigDecimal priorTotalAssets = v(d.priorTotalAssets());
        BigDecimal priorOwnerEquity = v(d.priorOwnerEquity());
        add(ratios, REVENUE_GROWTH_RATE, percent(revenue.subtract(priorRevenue), priorRevenue), Unit.PERCENT);
        add(ratios, NET_PROFIT_GROWTH_RATE, percent(netProfit.subtract(priorNetProfit), priorNetProfit), Unit.PERCENT);
        add(ratios, TOTAL_ASSET_GROWTH_RATE, percent(totalAssets.subtract(priorTotalAssets), priorTotalAssets), Unit.PERCENT);
        add(ratios, CAPITAL_ACCUMULATION_RATE, percent(ownerEquity.subtract(priorOwnerEquity), priorOwnerEquity), Unit.PERCENT);
        return new AnalysisResult(ratios);
    }

    private static void add(List<Ratio> ratios, String key, BigDecimal value, Unit unit) {
        if (value != null) ratios.add(new Ratio(key, value, unit));
    }

    private static BigDecimal v(Money m) { return m == null ? BigDecimal.ZERO : m.value(); }

    /** 倍数/次数：num/den，2 位 HALF_UP；分母为 0 返回 null（不可算）。 */
    private static BigDecimal multiple(BigDecimal num, BigDecimal den) {
        if (den == null || den.signum() == 0) return null;
        return num.divide(den, DIV_SCALE, RoundingMode.HALF_UP).setScale(OUT_SCALE, RoundingMode.HALF_UP);
    }

    /** 百分比：num/den×100，2 位 HALF_UP；分母为 0 返回 null。 */
    private static BigDecimal percent(BigDecimal num, BigDecimal den) {
        if (den == null || den.signum() == 0) return null;
        return num.divide(den, DIV_SCALE, RoundingMode.HALF_UP).multiply(HUNDRED).setScale(OUT_SCALE, RoundingMode.HALF_UP);
    }
}
