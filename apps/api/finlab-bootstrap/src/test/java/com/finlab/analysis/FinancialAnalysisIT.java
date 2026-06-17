package com.finlab.analysis;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.AccountSetService;
import com.finlab.analysis.dto.FinancialAnalysisTaskDto;
import com.finlab.analysis.infra.AnalysisSubmissionMapper;
import com.finlab.analysis.infra.AnalysisSubmissionPO;
import com.finlab.common.Money;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * S8a 财务分析集成测试（真 MySQL）：建题（给定报表数据）→ 引擎标准比率（三大类 11 项）
 * → 学生比率作答确定性判分（全对 100 / 隔离连环错 / 漏填 / 幂等）。
 *
 * <p>锚定算例（会计等式 资产 1000000 = 负债 400000 + 权益 600000）：
 * 流动比率 2.00 / 速动比率 1.33 / 资产负债率 40.00 / 产权比率 0.67 /
 * 毛利率 37.50 / 净利率 15.00 / ROE 20.00 / ROA 12.00 / 应收周转 5.33 / 存货周转 2.50 / 总资产周转 0.80。
 */
@SpringBootTest
@Testcontainers
class FinancialAnalysisIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired AccountSetService accountSetService;
    @Autowired FinancialAnalysisService analysisService;
    @Autowired AnalysisSubmissionMapper submissionMapper;

    private static final String P = "2026-06";

    private long buildSet(long student) {
        // 财务分析无过账，账套仅作隔离作用域（无需录期初/激活）
        return accountSetService.createAccountSet(student, 1L, "MANUFACTURING", P);
    }

    private Long createTask(long set) {
        return analysisService.createAnalysisTask(set, new FinancialAnalysisTaskDto(
                P, "财务报表比率分析", "PRACTICE",
                Money.of("600000"), Money.of("200000"), Money.of("150000"), Money.of("1000000"),
                Money.of("300000"), Money.of("400000"), Money.of("600000"),
                Money.of("800000"), Money.of("500000"), Money.of("120000")));
    }

    @Test
    void 标准答案_引擎三大类十一比率算对() {
        long set = buildSet(200L);
        var r = analysisService.standardAnswer(createTask(set));
        var m = r.expectedAnswers();
        assertEquals(11, r.ratios().size());
        assertEquals(0, m.get("CURRENT_RATIO").compareTo(new BigDecimal("2.00")));
        assertEquals(0, m.get("QUICK_RATIO").compareTo(new BigDecimal("1.33")));
        assertEquals(0, m.get("ASSET_LIABILITY_RATIO").compareTo(new BigDecimal("40.00")));
        assertEquals(0, m.get("EQUITY_RATIO").compareTo(new BigDecimal("0.67")));
        assertEquals(0, m.get("GROSS_PROFIT_MARGIN").compareTo(new BigDecimal("37.50")));
        assertEquals(0, m.get("NET_PROFIT_MARGIN").compareTo(new BigDecimal("15.00")));
        assertEquals(0, m.get("RETURN_ON_EQUITY").compareTo(new BigDecimal("20.00")));
        assertEquals(0, m.get("RETURN_ON_ASSETS").compareTo(new BigDecimal("12.00")));
        assertEquals(0, m.get("RECEIVABLE_TURNOVER").compareTo(new BigDecimal("5.33")));
        assertEquals(0, m.get("INVENTORY_TURNOVER").compareTo(new BigDecimal("2.50")));
        assertEquals(0, m.get("TOTAL_ASSET_TURNOVER").compareTo(new BigDecimal("0.80")));
        // 单位透出供前端显示
        assertTrue(r.ratios().stream().anyMatch(x -> x.key().equals("ASSET_LIABILITY_RATIO") && x.unit().equals("PERCENT")));
        assertTrue(r.ratios().stream().anyMatch(x -> x.key().equals("CURRENT_RATIO") && x.unit().equals("MULTIPLE")));
        assertTrue(r.ratios().stream().anyMatch(x -> x.key().equals("INVENTORY_TURNOVER") && x.unit().equals("TIMES")));
    }

    @Test
    void 全对满分_隔离连环错_提交幂等() {
        long set = buildSet(201L);
        Long taskId = createTask(set);
        Map<String, BigDecimal> perfect = analysisService.standardAnswer(taskId).expectedAnswers();

        assertEquals(0, analysisService.submit(taskId, new HashMap<>(perfect), "k-full").score().compareTo(new BigDecimal("100.00")));

        // 流动比率错、其余照标准上游对 → 隔离连环错 = 10/11×100 = 90.91
        Map<String, BigDecimal> wrong = new HashMap<>(perfect);
        wrong.put("CURRENT_RATIO", new BigDecimal("9.99"));
        var partial = analysisService.submit(taskId, wrong, "k-wrong");
        assertEquals(0, partial.score().compareTo(new BigDecimal("90.91")));
        assertTrue(partial.lines().stream().anyMatch(l -> l.key().equals("INVENTORY_TURNOVER") && l.status().equals("CORRECT")));
        assertTrue(partial.lines().stream().anyMatch(l -> l.key().equals("CURRENT_RATIO") && l.status().equals("WRONG")));

        // 幂等：同键重复提交返回原判分、不重复落库
        assertEquals(0, analysisService.submit(taskId, new HashMap<>(perfect), "k-wrong").score().compareTo(new BigDecimal("90.91")));
        long rows = submissionMapper.selectCount(Wrappers.<AnalysisSubmissionPO>lambdaQuery()
                .eq(AnalysisSubmissionPO::getTaskId, taskId).eq(AnalysisSubmissionPO::getIdempotencyKey, "k-wrong"));
        assertEquals(1, rows);
    }

    @Test
    void 发展能力_给上期期初对比项_算四增长率并判分() {
        long set = buildSet(203L);
        // S8a-2：在锚定基础上补上期营收 640000 / 上期净利 100000 / 期初资产 800000 / 期初权益 500000
        Long taskId = analysisService.createAnalysisTask(set, new FinancialAnalysisTaskDto(
                P, "财务报表比率分析（含发展能力）", "PRACTICE",
                Money.of("600000"), Money.of("200000"), Money.of("150000"), Money.of("1000000"),
                Money.of("300000"), Money.of("400000"), Money.of("600000"),
                Money.of("800000"), Money.of("500000"), Money.of("120000"),
                Money.of("640000"), Money.of("100000"), Money.of("800000"), Money.of("500000")));
        var r = analysisService.standardAnswer(taskId);
        assertEquals(15, r.ratios().size()); // 11 + 4 发展能力
        var m = r.expectedAnswers();
        assertEquals(0, m.get("REVENUE_GROWTH_RATE").compareTo(new BigDecimal("25.00")));
        assertEquals(0, m.get("NET_PROFIT_GROWTH_RATE").compareTo(new BigDecimal("20.00")));
        assertEquals(0, m.get("TOTAL_ASSET_GROWTH_RATE").compareTo(new BigDecimal("25.00")));
        assertEquals(0, m.get("CAPITAL_ACCUMULATION_RATE").compareTo(new BigDecimal("20.00")));
        // 全对满分（15 项全填）
        var full = analysisService.submit(taskId, new HashMap<>(m), "k-growth-full");
        assertEquals(0, full.score().compareTo(new BigDecimal("100.00")));
        assertEquals(15, full.totalWeight());
    }

    @Test
    void 漏填记MISSING不得分() {
        long set = buildSet(202L);
        Long taskId = createTask(set);
        Map<String, BigDecimal> ans = new HashMap<>(analysisService.standardAnswer(taskId).expectedAnswers());
        ans.remove("QUICK_RATIO");
        var r = analysisService.submit(taskId, ans, "k-miss");
        assertEquals(10, r.earnedWeight());
        assertEquals(11, r.totalWeight());
        assertTrue(r.lines().stream().anyMatch(l -> l.key().equals("QUICK_RATIO") && l.status().equals("MISSING")));
    }
}
