package com.finlab.tax;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.AccountSetService;
import com.finlab.accounting.api.ReportingService;
import com.finlab.common.DebitCredit;
import com.finlab.common.Money;
import com.finlab.tax.dto.VatInputLineDto;
import com.finlab.tax.dto.VatSalesLineDto;
import com.finlab.tax.dto.VatTaskDto;
import com.finlab.tax.infra.VatSubmissionMapper;
import com.finlab.tax.infra.VatSubmissionPO;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * S7a 纳税申报实训（增值税）集成测试（真 MySQL）：建题 → 引擎标准答案 → 学生申报确定性判分（含隔离连环错/幂等）
 * → 缴款过账（借 2221 / 贷 1002 挂 C06 现金流量项目，真落账 + 幂等）→ 小规模/留抵无缴款分支。
 *
 * <p>锚定算例（一般纳税人）：销项 100000×13%=13000；进项 5000；上期留抵 0 → 应纳税额 8000。
 */
@SpringBootTest
@Testcontainers
class TaxFilingIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired AccountSetService accountSetService;
    @Autowired TaxService taxService;
    @Autowired ReportingService reportingService;
    @Autowired VatSubmissionMapper submissionMapper;

    private static final String P = "2026-06";

    private long buildActiveSet(long student) {
        long set = accountSetService.createAccountSet(student, 1L, "MANUFACTURING", P);
        accountSetService.setOpeningBalance(set, "1002", DebitCredit.DEBIT, Money.of("100000"));
        accountSetService.setOpeningBalance(set, "4001", DebitCredit.CREDIT, Money.of("100000"));
        accountSetService.activate(set);
        return set;
    }

    private Long createGeneralTask(long set) {
        return taxService.createVatTask(set, new VatTaskDto(P, "一般纳税人增值税申报", "GENERAL", "PRACTICE",
                List.of(new VatSalesLineDto("销售产品", Money.of("100000"), new BigDecimal("0.13"))),
                List.of(new VatInputLineDto("采购材料", Money.of("5000"))),
                Money.ZERO));
    }

    private Money closing(long set, String code) {
        return reportingService.trialBalance(set, P).rows().stream()
                .filter(r -> r.accountCode().equals(code))
                .map(ReportingService.TrialBalanceRow::closing).findFirst().orElse(Money.ZERO);
    }

    @Test
    void 标准答案_引擎逐环节算对() {
        long set = buildActiveSet(70L);
        Long taskId = createGeneralTask(set);

        var r = taxService.standardAnswer(taskId);
        assertEquals("GENERAL", r.taxpayerType());
        assertEquals(0, r.outputVat().compareTo(new BigDecimal("13000")));
        assertEquals(0, r.inputVat().compareTo(new BigDecimal("5000")));
        assertEquals(0, r.taxPayable().compareTo(new BigDecimal("8000")));
        assertEquals(0, r.endingCredit().compareTo(BigDecimal.ZERO));
    }

    @Test
    void 全对满分_隔离连环错_提交幂等() {
        long set = buildActiveSet(71L);
        Long taskId = createGeneralTask(set);
        Map<String, BigDecimal> perfect = taxService.standardAnswer(taskId).expectedAnswers();

        var full = taxService.submit(taskId, new HashMap<>(perfect), "k-full");
        assertEquals(0, full.score().compareTo(new BigDecimal("100.00")));

        // 错销项(下游照标准上游填对)→ 隔离连环错，仅丢 1 项 = 75（4 环节）
        Map<String, BigDecimal> wrong = new HashMap<>(perfect);
        wrong.put("OUTPUT_VAT", new BigDecimal("12000"));
        var partial = taxService.submit(taskId, wrong, "k-wrong");
        assertEquals(0, partial.score().compareTo(new BigDecimal("75.00")));
        assertTrue(partial.lines().stream().anyMatch(l -> l.key().equals("OUTPUT_VAT") && l.status().equals("WRONG")));
        assertTrue(partial.lines().stream().anyMatch(l -> l.key().equals("INPUT_VAT") && l.status().equals("CORRECT")));

        // 幂等：同 key 换全对答案仍返回首次(75)，且不新增作答行
        var retry = taxService.submit(taskId, new HashMap<>(perfect), "k-wrong");
        assertEquals(0, retry.score().compareTo(new BigDecimal("75.00")), "幂等命中返回首次判分");
        long rows = submissionMapper.selectCount(Wrappers.<VatSubmissionPO>lambdaQuery()
                .eq(VatSubmissionPO::getTaskId, taskId).eq(VatSubmissionPO::getIdempotencyKey, "k-wrong"));
        assertEquals(1, rows, "幂等键只落一条作答");
    }

    @Test
    void 缴款_真过账_挂现金流量项目_幂等不重复() {
        long set = buildActiveSet(72L);
        Long taskId = createGeneralTask(set);

        var pay = taxService.payTax(taskId, "pay-1");
        assertNotNull(pay.voucherId());
        assertFalse(pay.alreadyPaid());
        assertFalse(pay.noTaxDue());
        assertEquals("PAID", pay.filingStatus());
        assertEquals(0, pay.amount().compareTo(new BigDecimal("8000")));

        // 真落账：1002 银行存款 期末 = 100000 - 8000 = 92000
        assertEquals(0, closing(set, "1002").value().compareTo(new BigDecimal("92000")), "银行存款应反映缴款");

        // 幂等：再缴款返回原凭证，不重复过账
        var again = taxService.payTax(taskId, "pay-2");
        assertTrue(again.alreadyPaid());
        assertEquals(pay.voucherId(), again.voucherId());
    }

    @Test
    void 小规模简易征收_与_一般纳税人留抵无缴款() {
        long set = buildActiveSet(73L);
        // 小规模：100000×3% = 3000 应纳；逐环节 SALES_TOTAL/TAX_PAYABLE
        Long small = taxService.createVatTask(set, new VatTaskDto(P, "小规模增值税申报", "SMALL_SCALE", "PRACTICE",
                List.of(new VatSalesLineDto("销售", Money.of("100000"), new BigDecimal("0.03"))),
                null, null));
        var sr = taxService.standardAnswer(small);
        assertEquals("SMALL_SCALE", sr.taxpayerType());
        assertEquals(0, sr.taxPayable().compareTo(new BigDecimal("3000")));
        assertTrue(sr.expectedAnswers().containsKey("SALES_TOTAL"));
        assertFalse(sr.expectedAnswers().containsKey("INPUT_VAT"), "小规模无进项环节");
        var smallPay = taxService.payTax(small, "small-pay");
        assertEquals(0, smallPay.amount().compareTo(new BigDecimal("3000")));
        assertEquals("PAID", smallPay.filingStatus());

        // 一般纳税人留抵：销项 1300 < 进项 5000 → 应纳 0、期末留抵 3700，缴款 noTaxDue 不过账
        Long credit = taxService.createVatTask(set, new VatTaskDto(P, "进项大于销项留抵", "GENERAL", "PRACTICE",
                List.of(new VatSalesLineDto("零星销售", Money.of("10000"), new BigDecimal("0.13"))),
                List.of(new VatInputLineDto("大额采购", Money.of("5000"))), Money.ZERO));
        var cr = taxService.standardAnswer(credit);
        assertEquals(0, cr.taxPayable().compareTo(BigDecimal.ZERO));
        assertEquals(0, cr.endingCredit().compareTo(new BigDecimal("3700")));
        var noPay = taxService.payTax(credit, "credit-pay");
        assertTrue(noPay.noTaxDue());
        assertNull(noPay.voucherId());
        assertEquals("DECLARED", noPay.filingStatus());
    }
}
