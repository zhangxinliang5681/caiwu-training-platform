package com.finlab.capstone;

import com.finlab.accounting.api.AccountSetService;
import com.finlab.accounting.api.AccountingService;
import com.finlab.accounting.api.CatalogService;
import com.finlab.accounting.api.dto.CashFlowItemView;
import com.finlab.accounting.api.dto.VoucherDto;
import com.finlab.accounting.api.dto.VoucherEntryDto;
import com.finlab.capstone.CapstoneService.BusinessEventDto;
import com.finlab.capstone.CapstoneService.CompositeScoreView;
import com.finlab.capstone.CapstoneService.CreateComprehensiveCaseRequest;
import com.finlab.analysis.FinancialAnalysisService;
import com.finlab.analysis.dto.FinancialAnalysisTaskDto;
import com.finlab.common.DebitCredit;
import com.finlab.common.Money;
import com.finlab.grading.dto.GradingResultView;
import com.finlab.grading.dto.StandardLineDto;
import com.finlab.tax.TaxService;
import com.finlab.tax.dto.VatInputLineDto;
import com.finlab.tax.dto.VatSalesLineDto;
import com.finlab.tax.dto.VatTaskDto;
import com.finlab.training.TrainingService;
import com.finlab.training.dto.SubmissionView;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * S8b-1 分行业综合案例集成测试（真 MySQL）：建综合案例(工业整月品种法)→发布会计环节→学生建账+按 8 笔业务做账
 * →提交 S2 期末余额判分满分 100→综合成绩(S8b-1 仅会计环节)。
 */
@SpringBootTest
@Testcontainers
class CapstoneIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired CapstoneService capstoneService;
    @Autowired TrainingService trainingService;
    @Autowired AccountSetService accountSetService;
    @Autowired AccountingService accountingService;
    @Autowired CatalogService catalogService;
    @Autowired TaxService taxService;
    @Autowired FinancialAnalysisService analysisService;

    private static final String P = "2026-06";
    private static final long STUDENT = 9201L;

    private Long anyCashFlowItemId() {
        List<CashFlowItemView> items = catalogService.cashFlowItems();
        assertFalse(items.isEmpty(), "需有现金流量项目目录");
        return items.get(0).id();
    }

    private Long createIndustryCase() {
        List<StandardLineDto> std = List.of(
                new StandardLineDto("1002", "银行存款", DebitCredit.DEBIT, Money.of("696000"), 20),
                new StandardLineDto("1403", "原材料", DebitCredit.DEBIT, Money.of("50000"), 10),
                new StandardLineDto("2221", "应交税费", DebitCredit.CREDIT, Money.of("26000"), 15),
                new StandardLineDto("2211", "应付职工薪酬", DebitCredit.CREDIT, Money.of("80000"), 10),
                new StandardLineDto("6001", "主营业务收入", DebitCredit.CREDIT, Money.of("400000"), 20),
                new StandardLineDto("6401", "主营业务成本", DebitCredit.DEBIT, Money.of("360000"), 15),
                new StandardLineDto("4001", "实收资本", DebitCredit.CREDIT, Money.of("600000"), 10));
        List<BusinessEventDto> events = List.of(
                new BusinessEventDto(1, "2026-06-03", "采购入库单", "采购原材料价款200000+进项26000，银行付款", new java.math.BigDecimal("226000"), null),
                new BusinessEventDto(2, "2026-06-08", "领料单", "生产领用原材料250000", new java.math.BigDecimal("250000"), null));
        return capstoneService.createComprehensiveCase(new CreateComprehensiveCaseRequest(
                "工业企业整月综合实训（品种法）", "MANUFACTURING", "★★★", P, "PRACTICE",
                "期初：银行存款500000、原材料100000、实收资本600000。", 50, 25, 25, std, events, null));
    }

    private void postAll(long set) {
        Long cf = anyCashFlowItemId();
        // E1 采购：借原材料200000 借应交税费(进项)26000 / 贷银行存款226000
        accountingService.postVoucher(new VoucherDto(set, "记", 1, LocalDate.of(2026, 6, 3), 1, List.of(
                new VoucherEntryDto("采购原材料", "1403", Money.of("200000"), null),
                new VoucherEntryDto("进项税额", "2221", Money.of("26000"), null),
                new VoucherEntryDto("银行付款", "1002", null, Money.of("226000"), null, cf))));
        // E2 领料：借生产成本250000 / 贷原材料250000
        accountingService.postVoucher(new VoucherDto(set, "记", 2, LocalDate.of(2026, 6, 8), 1, List.of(
                new VoucherEntryDto("生产领料", "5001", Money.of("250000"), null),
                new VoucherEntryDto("生产领料", "1403", null, Money.of("250000")))));
        // E3 工资：借生产成本80000 / 贷应付职工薪酬80000
        accountingService.postVoucher(new VoucherDto(set, "记", 3, LocalDate.of(2026, 6, 20), 1, List.of(
                new VoucherEntryDto("分配工资", "5001", Money.of("80000"), null),
                new VoucherEntryDto("分配工资", "2211", null, Money.of("80000")))));
        // E4 制造费用：借制造费用30000 / 贷银行存款30000
        accountingService.postVoucher(new VoucherDto(set, "记", 4, LocalDate.of(2026, 6, 25), 1, List.of(
                new VoucherEntryDto("支付制造费用", "5101", Money.of("30000"), null),
                new VoucherEntryDto("支付制造费用", "1002", null, Money.of("30000"), null, cf))));
        // E5 结转制造费用：借生产成本30000 / 贷制造费用30000
        accountingService.postVoucher(new VoucherDto(set, "记", 5, LocalDate.of(2026, 6, 30), 1, List.of(
                new VoucherEntryDto("结转制造费用", "5001", Money.of("30000"), null),
                new VoucherEntryDto("结转制造费用", "5101", null, Money.of("30000")))));
        // E6 完工入库：借库存商品360000 / 贷生产成本360000
        accountingService.postVoucher(new VoucherDto(set, "记", 6, LocalDate.of(2026, 6, 30), 1, List.of(
                new VoucherEntryDto("完工入库", "1405", Money.of("360000"), null),
                new VoucherEntryDto("完工入库", "5001", null, Money.of("360000")))));
        // E7 销售：借银行存款452000 / 贷主营业务收入400000 贷应交税费(销项)52000
        accountingService.postVoucher(new VoucherDto(set, "记", 7, LocalDate.of(2026, 6, 28), 1, List.of(
                new VoucherEntryDto("销售收款", "1002", Money.of("452000"), null, null, cf),
                new VoucherEntryDto("确认收入", "6001", null, Money.of("400000")),
                new VoucherEntryDto("销项税额", "2221", null, Money.of("52000")))));
        // E8 结转成本：借主营业务成本360000 / 贷库存商品360000
        accountingService.postVoucher(new VoucherDto(set, "记", 8, LocalDate.of(2026, 6, 30), 1, List.of(
                new VoucherEntryDto("结转成本", "6401", Money.of("360000"), null),
                new VoucherEntryDto("结转成本", "1405", null, Money.of("360000")))));
    }

    @Test
    void 综合案例_发布会计环节_学生整月做账_判分100_综合成绩() {
        Long caseId = createIndustryCase();

        // 列表 + 详情（业务事件清单）
        assertTrue(capstoneService.listCases().stream().anyMatch(c -> c.id().equals(caseId)));
        var detail = capstoneService.caseDetail(caseId);
        assertEquals(2, detail.events().size());
        assertEquals("MANUFACTURING", detail.caseInfo().industry());

        // 发布会计环节 → 任务
        Long taskId = capstoneService.publish(caseId).accountingTaskId();
        assertNotNull(taskId);

        // 学生建账（startTask 建账套）+ 录期初 + 激活 + 按 8 笔业务做账
        long set = trainingService.startTask(taskId, STUDENT);
        accountSetService.setOpeningBalance(set, "1002", DebitCredit.DEBIT, Money.of("500000"));
        accountSetService.setOpeningBalance(set, "1403", DebitCredit.DEBIT, Money.of("100000"));
        accountSetService.setOpeningBalance(set, "4001", DebitCredit.CREDIT, Money.of("600000"));
        accountSetService.activate(set);
        postAll(set);

        // 提交 → S2 期末余额判分满分
        GradingResultView r = trainingService.submitTask(taskId, STUDENT);
        assertEquals(100, r.score());

        // 综合成绩（S8b-1 态：仅会计环节，税/分析尚未做 → null，按已完成环节权重归一=会计分 100）
        Long studentTaskId = trainingService.listTaskSubmissions(taskId).stream()
                .filter(s -> s.studentId().equals(STUDENT)).map(SubmissionView::studentTaskId).findFirst().orElseThrow();
        CompositeScoreView only1 = capstoneService.compositeScore(caseId, studentTaskId, set);
        assertEquals(100, only1.accountingScore());
        assertNull(only1.taxScore());
        assertNull(only1.analysisScore());
        assertEquals(0, only1.compositeScore().compareTo(new java.math.BigDecimal("100")));

        // ---- S8b-2 联动：在同一账套+期间做 增值税申报 + 财务分析 两环节 ----
        // 税环节：建增值税申报题（销项100000×13%，进项5000）→ 提交满分答案 → 100
        Long vatTaskId = taxService.createVatTask(set, new VatTaskDto(P, "综合实训-增值税申报", "GENERAL", "PRACTICE",
                List.of(new VatSalesLineDto("销售产品", Money.of("100000"), new java.math.BigDecimal("0.13"))),
                List.of(new VatInputLineDto("采购材料", Money.of("5000"))), Money.ZERO));
        var vatPerfect = new java.util.HashMap<>(taxService.standardAnswer(vatTaskId).expectedAnswers());
        assertEquals(0, taxService.submit(vatTaskId, vatPerfect, "cap-vat").score().compareTo(new java.math.BigDecimal("100.00")));

        // 分析环节：建财务分析题 → 提交 满分答案缺一项（漏填 → MISSING）得部分分，验证加权非平凡
        Long anaTaskId = analysisService.createAnalysisTask(set, new FinancialAnalysisTaskDto(
                P, "综合实训-财务分析", "PRACTICE",
                Money.of("600000"), Money.of("200000"), Money.of("150000"), Money.of("1000000"),
                Money.of("300000"), Money.of("400000"), Money.of("600000"),
                Money.of("800000"), Money.of("500000"), Money.of("120000")));
        var anaAns = new java.util.HashMap<>(analysisService.standardAnswer(anaTaskId).expectedAnswers());
        anaAns.remove(anaAns.keySet().iterator().next()); // 漏填一个比率 → 分析分 <100
        java.math.BigDecimal anaScore = analysisService.submit(anaTaskId, anaAns, "cap-ana").score();
        assertTrue(anaScore.compareTo(new java.math.BigDecimal("100")) < 0, "分析漏填一项应 <100");

        // 综合成绩（三域联动）：会计100×50 + 税100×25 + 分析×25，÷100（权重和）
        CompositeScoreView s = capstoneService.compositeScore(caseId, studentTaskId, set);
        assertEquals(100, s.accountingScore());
        assertEquals(0, s.taxScore().compareTo(new java.math.BigDecimal("100.00")));
        assertEquals(0, s.analysisScore().compareTo(anaScore), "综合成绩读出的分析分=最新提交分");
        java.math.BigDecimal expected = new java.math.BigDecimal("100").multiply(new java.math.BigDecimal("50"))
                .add(new java.math.BigDecimal("100").multiply(new java.math.BigDecimal("25")))
                .add(anaScore.multiply(new java.math.BigDecimal("25")))
                .divide(new java.math.BigDecimal("100"), 2, java.math.RoundingMode.HALF_UP);
        assertEquals(0, s.compositeScore().compareTo(expected), "三域加权归一应等于手算值");
        assertTrue(s.compositeScore().compareTo(new java.math.BigDecimal("100")) < 0, "分析未满分→综合<100");
    }

    @Test
    void 教师出题_新建商业案例_列表_软删_标答不平衡拒绝() {
        // 建一道商业案例（标答试算平衡：借 100000 = 贷 100000）
        Long id = capstoneService.createComprehensiveCase(new CreateComprehensiveCaseRequest(
                "商业企业综合实训（测试）", "COMMERCE", "★★", P, "PRACTICE", "期初：银行存款 100000、实收资本 100000。",
                50, 25, 25,
                List.of(new StandardLineDto("1002", "银行存款", DebitCredit.DEBIT, Money.of("100000"), 50),
                        new StandardLineDto("4001", "实收资本", DebitCredit.CREDIT, Money.of("100000"), 50)),
                List.of(new BusinessEventDto(1, "2026-06-05", "采购入库单", "采购商品 50000", new java.math.BigDecimal("50000"), null)),
                null));
        assertTrue(capstoneService.listCases().stream().anyMatch(c -> c.id().equals(id)), "列表应含新建案例");
        assertEquals("COMMERCE", capstoneService.caseDetail(id).caseInfo().industry());

        // 标答试算不平衡（借 100000 ≠ 贷 90000）→ 拒绝建题
        var ex = assertThrows(com.finlab.common.BusinessException.class, () ->
                capstoneService.createComprehensiveCase(new CreateComprehensiveCaseRequest(
                        "不平衡案例", "COMMERCE", "★", P, "PRACTICE", "x", 50, 25, 25,
                        List.of(new StandardLineDto("1002", "银行存款", DebitCredit.DEBIT, Money.of("100000"), 50),
                                new StandardLineDto("4001", "实收资本", DebitCredit.CREDIT, Money.of("90000"), 50)),
                        List.of(), null)));
        assertEquals("CAPSTONE_STANDARD_UNBALANCED", ex.getCode());

        // 软删 → 列表排除、详情 404
        capstoneService.deleteCase(id);
        assertFalse(capstoneService.listCases().stream().anyMatch(c -> c.id().equals(id)), "软删后列表应排除");
        assertThrows(com.finlab.common.BusinessException.class, () -> capstoneService.caseDetail(id));
    }
}
