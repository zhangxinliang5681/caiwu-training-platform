package com.finlab.tax;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.AccountSetService;
import com.finlab.accounting.api.ReportingService;
import com.finlab.common.DebitCredit;
import com.finlab.common.Money;
import com.finlab.tax.dto.CitTaskDto;
import com.finlab.tax.infra.CitSubmissionMapper;
import com.finlab.tax.infra.CitSubmissionPO;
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
 * S7c 企业所得税申报集成测试（真 MySQL）：建题 → 引擎标准答案 → 学生申报确定性判分（含隔离连环错/幂等）
 * → 缴款过账（借 2221 / 贷 1002 挂 C06，真落账 + 幂等）→ 亏损无缴款分支。
 *
 * <p>锚定算例：利润总额 800000 + 调增 50000 − 调减 30000 = 820000 应纳税所得额；×25% = 205000。
 */
@SpringBootTest
@Testcontainers
class CitFilingIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired AccountSetService accountSetService;
    @Autowired CitService citService;
    @Autowired ReportingService reportingService;
    @Autowired com.finlab.accounting.api.AccountingService accountingService;
    @Autowired CitSubmissionMapper submissionMapper;

    private static final String P = "2026-06";

    private long buildActiveSet(long student) {
        long set = accountSetService.createAccountSet(student, 1L, "COMMERCE", P);
        accountSetService.setOpeningBalance(set, "1002", DebitCredit.DEBIT, Money.of("1000000"));
        accountSetService.setOpeningBalance(set, "4001", DebitCredit.CREDIT, Money.of("1000000"));
        accountSetService.activate(set);
        return set;
    }

    private Long createTask(long set) {
        return citService.createCitTask(set, new CitTaskDto(P, "企业所得税年度申报", "PRACTICE",
                Money.of("800000"), Money.of("50000"), Money.of("30000"), null, "MANUAL"));
    }

    private Money closing(long set, String code) {
        return reportingService.trialBalance(set, P).rows().stream()
                .filter(r -> r.accountCode().equals(code))
                .map(ReportingService.TrialBalanceRow::closing).findFirst().orElse(Money.ZERO);
    }

    @Test
    void 标准答案_引擎逐环节算对() {
        long set = buildActiveSet(80L);
        var r = citService.standardAnswer(createTask(set));
        assertEquals(0, r.taxableIncome().compareTo(new BigDecimal("820000")));
        assertEquals(0, r.taxRate().compareTo(new BigDecimal("0.25")));
        assertEquals(0, r.taxPayable().compareTo(new BigDecimal("205000")));
    }

    @Test
    void 全对满分_隔离连环错_提交幂等() {
        long set = buildActiveSet(81L);
        Long taskId = createTask(set);
        Map<String, BigDecimal> perfect = citService.standardAnswer(taskId).expectedAnswers();

        assertEquals(0, citService.submit(taskId, new HashMap<>(perfect), "k-full").score().compareTo(new BigDecimal("100.00")));

        // 应纳税所得额错(800000)、应纳税额照标准上游对 → 隔离连环错 = 50
        Map<String, BigDecimal> wrong = new HashMap<>(perfect);
        wrong.put("TAXABLE_INCOME", new BigDecimal("800000"));
        var partial = citService.submit(taskId, wrong, "k-wrong");
        assertEquals(0, partial.score().compareTo(new BigDecimal("50.00")));
        assertTrue(partial.lines().stream().anyMatch(l -> l.key().equals("TAX_PAYABLE") && l.status().equals("CORRECT")));

        // 幂等
        assertEquals(0, citService.submit(taskId, new HashMap<>(perfect), "k-wrong").score().compareTo(new BigDecimal("50.00")));
        long rows = submissionMapper.selectCount(Wrappers.<CitSubmissionPO>lambdaQuery()
                .eq(CitSubmissionPO::getTaskId, taskId).eq(CitSubmissionPO::getIdempotencyKey, "k-wrong"));
        assertEquals(1, rows);
    }

    @Test
    void 缴款_真过账_挂现金流量项目_幂等不重复() {
        long set = buildActiveSet(82L);
        Long taskId = createTask(set);

        var pay = citService.payTax(taskId, "pay-1");
        assertNotNull(pay.voucherId());
        assertEquals("PAID", pay.filingStatus());
        assertEquals(0, pay.amount().compareTo(new BigDecimal("205000")));
        // 1002 银行存款 期末 = 1000000 - 205000 = 795000
        assertEquals(0, closing(set, "1002").value().compareTo(new BigDecimal("795000")));

        var again = citService.payTax(taskId, "pay-2");
        assertTrue(again.alreadyPaid());
        assertEquals(pay.voucherId(), again.voucherId());
    }

    @Test
    void 亏损无应纳税额_不缴款() {
        long set = buildActiveSet(83L);
        // 利润 -100000 + 调增 20000 = -80000 → 应纳税所得额按 0、应纳税额 0
        Long taskId = citService.createCitTask(set, new CitTaskDto(P, "亏损年度", "PRACTICE",
                Money.of("-100000"), Money.of("20000"), Money.ZERO, null, "MANUAL"));
        var r = citService.standardAnswer(taskId);
        assertEquals(0, r.taxableIncome().compareTo(BigDecimal.ZERO));
        assertEquals(0, r.taxPayable().compareTo(BigDecimal.ZERO));
        var noPay = citService.payTax(taskId, "loss-pay");
        assertTrue(noPay.noTaxDue());
        assertNull(noPay.voucherId());
        assertEquals("DECLARED", noPay.filingStatus());
    }

    @Test
    void 账上取数_利润总额取自利润表() {
        long set = buildActiveSet(84L);
        // 先做账：确认收入 100000（借 1122 应收账款 / 贷 6001 主营业务收入）+ 结转成本 40000（借 6401 / 贷 1405）
        accountingService.postVoucher(new com.finlab.accounting.api.dto.VoucherDto(
                set, "记", 1, java.time.LocalDate.parse("2026-06-30"), 0, java.util.List.of(
                new com.finlab.accounting.api.dto.VoucherEntryDto("确认收入", "1122", Money.of("100000"), null),
                new com.finlab.accounting.api.dto.VoucherEntryDto("确认收入", "6001", null, Money.of("100000")))));
        accountingService.postVoucher(new com.finlab.accounting.api.dto.VoucherDto(
                set, "记", 2, java.time.LocalDate.parse("2026-06-30"), 0, java.util.List.of(
                new com.finlab.accounting.api.dto.VoucherEntryDto("结转成本", "6401", Money.of("40000"), null),
                new com.finlab.accounting.api.dto.VoucherEntryDto("结转成本", "1405", null, Money.of("40000")))));
        // 利润表 netProfit = 100000 - 40000 = 60000
        assertEquals(0, reportingService.incomeStatement(set, P).netProfit().value().compareTo(new BigDecimal("60000")));

        // 账上取数建题：profitTotal 入参故意填错(999)应被忽略，取利润表 60000；调增 0 调减 0 → 应纳税所得额 60000、税 15000
        Long taskId = citService.createCitTask(set, new CitTaskDto(P, "企业所得税(账上取数)", "PRACTICE",
                Money.of("999"), Money.ZERO, Money.ZERO, null, "LEDGER"));
        var r = citService.standardAnswer(taskId);
        assertEquals(0, r.profitTotal().compareTo(new BigDecimal("60000")), "利润总额取自利润表，忽略入参");
        assertEquals(0, r.taxableIncome().compareTo(new BigDecimal("60000")));
        assertEquals(0, r.taxPayable().compareTo(new BigDecimal("15000")));
    }
}
