package com.finlab.accounting;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.AccountSetService;
import com.finlab.accounting.api.CostAccountingService;
import com.finlab.accounting.api.ReportingService;
import com.finlab.accounting.api.dto.CostProductDto;
import com.finlab.accounting.api.dto.CostTaskDto;
import com.finlab.accounting.core.infra.CostSubmissionMapper;
import com.finlab.accounting.core.infra.CostSubmissionPO;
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
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * S6a 成本核算实训集成测试（真 MySQL）：建题 → 引擎标准答案 → 学生提交确定性判分（含幂等）→ 完工成本结转过账（含幂等）。
 *
 * <p>锚定算例（同 CostAccountingTest）：甲乙两产品，制造费用 40000/工时 6000+4000→率 4；
 * 甲含在产品(约当产量法) 完工 73600；乙不计在产品 58000；结转合计 131600。
 */
@SpringBootTest
@Testcontainers
class CostAccountingIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired AccountSetService accountSetService;
    @Autowired CostAccountingService costService;
    @Autowired ReportingService reportingService;
    @Autowired CostSubmissionMapper submissionMapper;

    private static final String P = "2026-06";

    private long buildActiveSet(long student) {
        long set = accountSetService.createAccountSet(student, 1L, "MANUFACTURING", P);
        accountSetService.setOpeningBalance(set, "1002", com.finlab.common.DebitCredit.DEBIT, Money.of("100000"));
        accountSetService.setOpeningBalance(set, "4001", com.finlab.common.DebitCredit.CREDIT, Money.of("100000"));
        accountSetService.activate(set);
        return set;
    }

    private Long createAnchorTask(long set) {
        var jia = new CostProductDto("甲",
                new BigDecimal("800"), new BigDecimal("400"),
                new BigDecimal("1.0"), new BigDecimal("0.5"),
                Money.of("60000"), Money.of("18000"), new BigDecimal("6000"), BigDecimal.ZERO, Money.of(0), Money.of(0));
        var yi = new CostProductDto("乙",
                new BigDecimal("580"), BigDecimal.ZERO,
                new BigDecimal("1.0"), new BigDecimal("0"),
                Money.of("30000"), Money.of("12000"), new BigDecimal("4000"), BigDecimal.ZERO, Money.of(0), Money.of(0));
        return costService.createTask(set, new CostTaskDto(P, "工业品种法成本核算", "VARIETY", "PRACTICE",
                "LABOR_HOURS", "EQUIVALENT_UNITS", Money.of("40000"), List.of(jia, yi)));
    }

    @Test
    void S6b_按机器工时分配_分配率与分得额随分配标准改变() {
        long set = buildActiveSet(63L);
        // 机器工时 甲3000/乙1000 → 率 10/机器工时；甲分得 30000、乙 10000（与按工时口径不同）
        var jia = new CostProductDto("甲", new BigDecimal("1000"), BigDecimal.ZERO,
                new BigDecimal("1.0"), BigDecimal.ZERO,
                Money.of("50000"), Money.of("20000"), new BigDecimal("9999"), new BigDecimal("3000"), Money.of(0), Money.of(0));
        var yi = new CostProductDto("乙", new BigDecimal("1000"), BigDecimal.ZERO,
                new BigDecimal("1.0"), BigDecimal.ZERO,
                Money.of("10000"), Money.of("5000"), new BigDecimal("1"), new BigDecimal("1000"), Money.of(0), Money.of(0));
        Long taskId = costService.createTask(set, new CostTaskDto(P, "按机器工时分配", "VARIETY", "PRACTICE",
                "MACHINE_HOURS", "EQUIVALENT_UNITS", Money.of("40000"), List.of(jia, yi)));

        var r = costService.standardAnswer(taskId);
        assertEquals(0, r.overheadRate().compareTo(new BigDecimal("10")), "率=40000/4000机器工时=10（与生产工时无关）");
        assertEquals(0, r.expectedAnswers().get("OVERHEAD:甲").compareTo(new BigDecimal("30000")));
        assertEquals(0, r.expectedAnswers().get("OVERHEAD:乙").compareTo(new BigDecimal("10000")));
        assertEquals(0, r.expectedAnswers().get("FINISHED:甲").compareTo(new BigDecimal("100000")), "50000+20000+30000");
        assertEquals(0, r.carryForwardAmount().value().compareTo(new BigDecimal("125000")));
    }

    @Test
    void S6d_在产品按固定成本_完工等于合计减固定额() {
        long set = buildActiveSet(64L);
        // 单产品：材料50000+人工20000+制造费用30000=100000；固定在产品成本 25000 → 完工 75000
        var jia = new CostProductDto("甲", new BigDecimal("750"), new BigDecimal("250"),
                new BigDecimal("1.0"), new BigDecimal("0.4"),
                Money.of("50000"), Money.of("20000"), new BigDecimal("1000"), BigDecimal.ZERO, Money.of("25000"), Money.of(0));
        Long taskId = costService.createTask(set, new CostTaskDto(P, "在产品按固定成本", "VARIETY", "PRACTICE",
                "LABOR_HOURS", "FIXED_WIP", Money.of("30000"), List.of(jia)));

        var r = costService.standardAnswer(taskId);
        assertEquals(0, r.expectedAnswers().get("WIP:甲").compareTo(new BigDecimal("25000")), "在产品=给定固定额");
        assertEquals(0, r.expectedAnswers().get("FINISHED:甲").compareTo(new BigDecimal("75000")), "100000-25000");
        assertEquals(0, r.carryForwardAmount().value().compareTo(new BigDecimal("75000")));
    }

    @Test
    void S6e_分批法_完工批次含期初累计_未完工批次留存() {
        long set = buildActiveSet(65L);
        // 批#001 完工(含期初在产 5000)；批#002 未完工(本期+期初全部留存)
        var b1 = new CostProductDto("批#001", new BigDecimal("100"), BigDecimal.ZERO,
                new BigDecimal("1.0"), BigDecimal.ZERO,
                Money.of("30000"), Money.of("10000"), new BigDecimal("6000"), BigDecimal.ZERO, Money.of(0), Money.of("5000"));
        var b2 = new CostProductDto("批#002", BigDecimal.ZERO, new BigDecimal("50"),
                new BigDecimal("1.0"), new BigDecimal("0.5"),
                Money.of("8000"), Money.of("2000"), new BigDecimal("4000"), BigDecimal.ZERO, Money.of(0), Money.of("3000"));
        Long taskId = costService.createTask(set, new CostTaskDto(P, "分批法成本核算", "BATCH", "PRACTICE",
                "LABOR_HOURS", "EQUIVALENT_UNITS", Money.of("10000"), List.of(b1, b2)));

        var r = costService.standardAnswer(taskId);
        assertEquals(0, r.expectedAnswers().get("FINISHED:批#001").compareTo(new BigDecimal("51000")), "46000本期+5000期初");
        assertEquals(0, r.expectedAnswers().get("UNIT:批#001").compareTo(new BigDecimal("510")));
        assertEquals(0, r.expectedAnswers().get("WIP:批#002").compareTo(new BigDecimal("17000")), "14000本期+3000期初留存");
        assertEquals(0, r.carryForwardAmount().value().compareTo(new BigDecimal("51000")), "仅完工批次结转");
    }

    @Test
    void 标准答案_引擎逐环节算对() {
        long set = buildActiveSet(60L);
        Long taskId = createAnchorTask(set);

        var r = costService.standardAnswer(taskId);

        assertEquals(0, r.overheadRate().compareTo(new BigDecimal("4")));
        assertEquals(0, r.carryForwardAmount().value().compareTo(new BigDecimal("131600")));
        assertEquals(0, r.expectedAnswers().get("FINISHED:甲").compareTo(new BigDecimal("73600")));
        assertEquals(0, r.expectedAnswers().get("WIP:甲").compareTo(new BigDecimal("28400")));
        assertEquals(0, r.expectedAnswers().get("UNIT:乙").compareTo(new BigDecimal("100")));
    }

    @Test
    void 全对满分_错答部分分_提交幂等() {
        long set = buildActiveSet(61L);
        Long taskId = createAnchorTask(set);
        Map<String, BigDecimal> perfect = costService.standardAnswer(taskId).expectedAnswers();

        // 全对 → 100
        var full = costService.submit(taskId, new HashMap<>(perfect), "k-full");
        assertEquals(0, full.score().compareTo(new BigDecimal("100.00")));

        // 错分配率（下游照标准上游填对）→ 隔离连环错，仅丢 1 项 = 90
        Map<String, BigDecimal> wrong = new HashMap<>(perfect);
        wrong.put("OVERHEAD_RATE", new BigDecimal("3.5"));
        var partial = costService.submit(taskId, wrong, "k-wrong");
        assertEquals(0, partial.score().compareTo(new BigDecimal("90.00")));
        assertTrue(partial.lines().stream().anyMatch(l -> l.key().equals("OVERHEAD_RATE") && l.status().equals("WRONG")));
        assertTrue(partial.lines().stream().anyMatch(l -> l.key().equals("FINISHED:甲") && l.status().equals("CORRECT")));

        // 幂等：同 key 即便换成全对答案，仍返回首次（90 分），且不新增作答行
        var retry = costService.submit(taskId, new HashMap<>(perfect), "k-wrong");
        assertEquals(0, retry.score().compareTo(new BigDecimal("90.00")), "幂等命中返回首次判分");
        long wrongRows = submissionMapper.selectCount(Wrappers.<CostSubmissionPO>lambdaQuery()
                .eq(CostSubmissionPO::getTaskId, taskId)
                .eq(CostSubmissionPO::getIdempotencyKey, "k-wrong"));
        assertEquals(1, wrongRows, "幂等键只落一条作答");
    }

    @Test
    void 完工成本结转_真过账_幂等不重复() {
        long set = buildActiveSet(62L);
        Long taskId = createAnchorTask(set);

        var c = costService.carryForward(taskId, "carry-1");
        assertNotNull(c.voucherId());
        assertFalse(c.alreadyCarried());
        assertEquals(0, c.amount().value().compareTo(new BigDecimal("131600")));

        // 真落账：1405 库存商品 期末 = 131600
        var tb = reportingService.trialBalance(set, P);
        Money goods = tb.rows().stream().filter(row -> row.accountCode().equals("1405"))
                .map(ReportingService.TrialBalanceRow::closing).findFirst().orElse(Money.ZERO);
        assertEquals(0, goods.value().compareTo(new BigDecimal("131600")), "库存商品期末应反映结转");

        // 幂等：再结转返回原凭证，不重复过账
        var again = costService.carryForward(taskId, "carry-2");
        assertTrue(again.alreadyCarried());
        assertEquals(c.voucherId(), again.voucherId());
    }
}
