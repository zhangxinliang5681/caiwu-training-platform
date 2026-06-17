package com.finlab.tax;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.AccountSetService;
import com.finlab.accounting.api.ReportingService;
import com.finlab.common.DebitCredit;
import com.finlab.common.Money;
import com.finlab.tax.dto.SurtaxTaskDto;
import com.finlab.tax.infra.SurtaxSubmissionMapper;
import com.finlab.tax.infra.SurtaxSubmissionPO;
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
 * S7e 附加税费申报集成测试（真 MySQL）：建题 → 引擎标准答案 → 学生申报确定性判分（含隔离连环错/幂等）
 * → 计提过账（借 6403 / 贷 2221）→ 缴款过账（借 2221 / 贷 1002 挂 C06，真落账 + 幂等）。
 *
 * <p>锚定算例：增值税 8000 → 城建 7%=560、教育 3%=240、地方教育 2%=160、合计 960。
 */
@SpringBootTest
@Testcontainers
class SurtaxFilingIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired AccountSetService accountSetService;
    @Autowired SurtaxService surtaxService;
    @Autowired ReportingService reportingService;
    @Autowired SurtaxSubmissionMapper submissionMapper;

    private static final String P = "2026-06";

    private long buildActiveSet(long student) {
        long set = accountSetService.createAccountSet(student, 1L, "COMMERCE", P);
        accountSetService.setOpeningBalance(set, "1002", DebitCredit.DEBIT, Money.of("100000"));
        accountSetService.setOpeningBalance(set, "4001", DebitCredit.CREDIT, Money.of("100000"));
        accountSetService.activate(set);
        return set;
    }

    private Long createTask(long set) {
        return surtaxService.createSurtaxTask(set, new SurtaxTaskDto(P, "城建税及教育费附加", "PRACTICE",
                Money.of("8000"), null, null, null));
    }

    private Money closing(long set, String code) {
        return reportingService.trialBalance(set, P).rows().stream()
                .filter(r -> r.accountCode().equals(code))
                .map(ReportingService.TrialBalanceRow::closing).findFirst().orElse(Money.ZERO);
    }

    @Test
    void 标准答案_引擎逐环节算对() {
        long set = buildActiveSet(100L);
        var r = surtaxService.standardAnswer(createTask(set));
        assertEquals(0, r.urbanMaintenanceTax().compareTo(new BigDecimal("560")));
        assertEquals(0, r.educationSurcharge().compareTo(new BigDecimal("240")));
        assertEquals(0, r.localEducationSurcharge().compareTo(new BigDecimal("160")));
        assertEquals(0, r.totalSurtax().compareTo(new BigDecimal("960")));
    }

    @Test
    void 全对满分_隔离连环错_提交幂等() {
        long set = buildActiveSet(101L);
        Long taskId = createTask(set);
        Map<String, BigDecimal> perfect = surtaxService.standardAnswer(taskId).expectedAnswers();

        assertEquals(0, surtaxService.submit(taskId, new HashMap<>(perfect), "k-full").score().compareTo(new BigDecimal("100.00")));

        // 城建税错(500)、合计错(900)，教育/地方教育对 → 4 环节得 2 = 50
        Map<String, BigDecimal> wrong = new HashMap<>(perfect);
        wrong.put("URBAN_MAINTENANCE_TAX", new BigDecimal("500"));
        wrong.put("TOTAL_SURTAX", new BigDecimal("900"));
        var partial = surtaxService.submit(taskId, wrong, "k-wrong");
        assertEquals(0, partial.score().compareTo(new BigDecimal("50.00")));
        assertTrue(partial.lines().stream().anyMatch(l -> l.key().equals("EDUCATION_SURCHARGE") && l.status().equals("CORRECT")));

        assertEquals(0, surtaxService.submit(taskId, new HashMap<>(perfect), "k-wrong").score().compareTo(new BigDecimal("50.00")));
        long rows = submissionMapper.selectCount(Wrappers.<SurtaxSubmissionPO>lambdaQuery()
                .eq(SurtaxSubmissionPO::getTaskId, taskId).eq(SurtaxSubmissionPO::getIdempotencyKey, "k-wrong"));
        assertEquals(1, rows);
    }

    @Test
    void 计提与缴款_真过账_幂等不重复() {
        long set = buildActiveSet(102L);
        Long taskId = createTask(set);

        // 计提：借 6403 / 贷 2221，合计 960
        var accrual = surtaxService.accrue(taskId, "acc-1");
        assertNotNull(accrual.voucherId());
        assertEquals(0, accrual.amount().compareTo(new BigDecimal("960")));
        assertEquals(0, closing(set, "6403").value().compareTo(new BigDecimal("960")), "税金及附加借方反映计提");
        // 计提幂等
        var accrualAgain = surtaxService.accrue(taskId, "acc-2");
        assertTrue(accrualAgain.already());
        assertEquals(accrual.voucherId(), accrualAgain.voucherId());

        // 缴款：借 2221 / 贷 1002，1002 期末 = 100000 - 960 = 99040
        var pay = surtaxService.payTax(taskId, "pay-1");
        assertNotNull(pay.voucherId());
        assertEquals("PAID", pay.filingStatus());
        assertEquals(0, closing(set, "1002").value().compareTo(new BigDecimal("99040")));
        // 缴款幂等
        var payAgain = surtaxService.payTax(taskId, "pay-2");
        assertTrue(payAgain.already());
        assertEquals(pay.voucherId(), payAgain.voucherId());
    }
}
