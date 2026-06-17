package com.finlab.tax;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.AccountSetService;
import com.finlab.accounting.api.ReportingService;
import com.finlab.common.DebitCredit;
import com.finlab.common.Money;
import com.finlab.tax.dto.IitTaskDto;
import com.finlab.tax.infra.IitSubmissionMapper;
import com.finlab.tax.infra.IitSubmissionPO;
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
 * S7d 个人所得税申报集成测试（真 MySQL）：建题 → 引擎标准答案 → 学生申报确定性判分（含隔离连环错/幂等）
 * → 缴款过账（借 2221 / 贷 1002 挂 C06，真落账 + 幂等）→ 起征点以下无缴款分支。
 *
 * <p>锚定算例：税前 30000 − (5000+4500+2000)=11500 = 18500 应纳税所得额；LEVEL_3 ×20%−1410 = 2290。
 */
@SpringBootTest
@Testcontainers
class IitFilingIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired AccountSetService accountSetService;
    @Autowired IitService iitService;
    @Autowired ReportingService reportingService;
    @Autowired IitSubmissionMapper submissionMapper;

    private static final String P = "2026-06";

    private long buildActiveSet(long student) {
        long set = accountSetService.createAccountSet(student, 1L, "COMMERCE", P);
        accountSetService.setOpeningBalance(set, "1002", DebitCredit.DEBIT, Money.of("100000"));
        accountSetService.setOpeningBalance(set, "4001", DebitCredit.CREDIT, Money.of("100000"));
        accountSetService.activate(set);
        return set;
    }

    private Long createTask(long set) {
        return iitService.createIitTask(set, new IitTaskDto(P, "工资薪金个税代扣", "PRACTICE",
                Money.of("30000"), null, Money.of("4500"), Money.of("2000"), Money.ZERO));
    }

    private Money closing(long set, String code) {
        return reportingService.trialBalance(set, P).rows().stream()
                .filter(r -> r.accountCode().equals(code))
                .map(ReportingService.TrialBalanceRow::closing).findFirst().orElse(Money.ZERO);
    }

    @Test
    void 标准答案_引擎逐环节算对() {
        long set = buildActiveSet(90L);
        var r = iitService.standardAnswer(createTask(set));
        assertEquals(0, r.taxableIncome().compareTo(new BigDecimal("18500")));
        assertEquals(0, r.taxRate().compareTo(new BigDecimal("0.20")));
        assertEquals(0, r.taxPayable().compareTo(new BigDecimal("2290")));
    }

    @Test
    void 全对满分_隔离连环错_提交幂等() {
        long set = buildActiveSet(91L);
        Long taskId = createTask(set);
        Map<String, BigDecimal> perfect = iitService.standardAnswer(taskId).expectedAnswers();

        assertEquals(0, iitService.submit(taskId, new HashMap<>(perfect), "k-full").score().compareTo(new BigDecimal("100.00")));

        Map<String, BigDecimal> wrong = new HashMap<>(perfect);
        wrong.put("TAXABLE_INCOME", new BigDecimal("18000"));
        var partial = iitService.submit(taskId, wrong, "k-wrong");
        assertEquals(0, partial.score().compareTo(new BigDecimal("50.00")));
        assertTrue(partial.lines().stream().anyMatch(l -> l.key().equals("TAX_PAYABLE") && l.status().equals("CORRECT")));

        assertEquals(0, iitService.submit(taskId, new HashMap<>(perfect), "k-wrong").score().compareTo(new BigDecimal("50.00")));
        long rows = submissionMapper.selectCount(Wrappers.<IitSubmissionPO>lambdaQuery()
                .eq(IitSubmissionPO::getTaskId, taskId).eq(IitSubmissionPO::getIdempotencyKey, "k-wrong"));
        assertEquals(1, rows);
    }

    @Test
    void 缴款_真过账_挂现金流量项目_幂等不重复() {
        long set = buildActiveSet(92L);
        Long taskId = createTask(set);

        var pay = iitService.payTax(taskId, "pay-1");
        assertNotNull(pay.voucherId());
        assertEquals("PAID", pay.filingStatus());
        assertEquals(0, pay.amount().compareTo(new BigDecimal("2290")));
        // 1002 银行存款 期末 = 100000 - 2290 = 97710
        assertEquals(0, closing(set, "1002").value().compareTo(new BigDecimal("97710")));

        var again = iitService.payTax(taskId, "pay-2");
        assertTrue(again.alreadyPaid());
        assertEquals(pay.voucherId(), again.voucherId());
    }

    @Test
    void 起征点以下无应纳税额_不缴款() {
        long set = buildActiveSet(93L);
        // 税前 4000 < 5000 起征点 → 应纳税额 0
        Long taskId = iitService.createIitTask(set, new IitTaskDto(P, "低收入免税", "PRACTICE",
                Money.of("4000"), null, Money.ZERO, Money.ZERO, Money.ZERO));
        var r = iitService.standardAnswer(taskId);
        assertEquals(0, r.taxPayable().compareTo(BigDecimal.ZERO));
        var noPay = iitService.payTax(taskId, "low-pay");
        assertTrue(noPay.noTaxDue());
        assertNull(noPay.voucherId());
        assertEquals("DECLARED", noPay.filingStatus());
    }
}
