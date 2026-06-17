package com.finlab.accounting;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.AccountSetService;
import com.finlab.accounting.api.CostAccountingService;
import com.finlab.accounting.api.dto.AuxDeptDto;
import com.finlab.accounting.api.dto.AuxTaskDto;
import com.finlab.accounting.core.infra.AuxAllocSubmissionMapper;
import com.finlab.accounting.core.infra.AuxAllocSubmissionPO;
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
 * S6c 辅助生产费用分配集成测试（真 MySQL）：建题 → 引擎标准答案 → 提交确定性判分（含幂等）。
 * 算例（直接分配法）：供电 4000/总10000(供水2000/基本7000/管理1000)、供水 1080/总100(供电20/基本72/管理8)。
 * 直接法：供电→基本3500/管理500；供水→基本972/管理108。
 */
@SpringBootTest
@Testcontainers
class AuxAllocationIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired AccountSetService accountSetService;
    @Autowired CostAccountingService costService;
    @Autowired AuxAllocSubmissionMapper subMapper;

    private static final String P = "2026-06";

    private long set() { return accountSetService.createAccountSet(70L, 1L, "MANUFACTURING", P); }

    private Long createDirectTask(long set) {
        var depts = List.of(
                new AuxDeptDto("供电", Money.of("4000"), new BigDecimal("10000"), null),
                new AuxDeptDto("供水", Money.of("1080"), new BigDecimal("100"), null));
        Map<String, Map<String, BigDecimal>> cons = Map.of(
                "供电", Map.of("供水", new BigDecimal("2000"), "基本车间", new BigDecimal("7000"), "管理", new BigDecimal("1000")),
                "供水", Map.of("供电", new BigDecimal("20"), "基本车间", new BigDecimal("72"), "管理", new BigDecimal("8")));
        return costService.createAuxTask(set, new AuxTaskDto(P, "辅助生产-直接分配法", "DIRECT", "PRACTICE",
                depts, List.of("基本车间", "管理"), cons));
    }

    @Test
    void 直接分配法_标准答案精确() {
        long s = set();
        Long taskId = createDirectTask(s);
        var r = costService.auxStandardAnswer(taskId);

        assertEquals(0, r.expectedAnswers().get("ALLOC:供电:基本车间").compareTo(new BigDecimal("3500")));
        assertEquals(0, r.expectedAnswers().get("ALLOC:供电:管理").compareTo(new BigDecimal("500")));
        assertEquals(0, r.expectedAnswers().get("ALLOC:供水:基本车间").compareTo(new BigDecimal("972")));
        assertEquals(0, r.totalToBasic().value().compareTo(new BigDecimal("5080")), "全部费用落到基本受益单位");
    }

    @Test
    void 全对满分_错答部分分_提交幂等() {
        long s = set();
        Long taskId = createDirectTask(s);
        Map<String, BigDecimal> perfect = costService.auxStandardAnswer(taskId).expectedAnswers();

        var full = costService.submitAux(taskId, new HashMap<>(perfect), "aux-full");
        assertEquals(0, full.score().compareTo(new BigDecimal("100.00")));

        Map<String, BigDecimal> wrong = new HashMap<>(perfect);
        wrong.put("ALLOC:供水:基本车间", new BigDecimal("999")); // 4 项错 1 → 75
        var partial = costService.submitAux(taskId, wrong, "aux-wrong");
        assertEquals(0, partial.score().compareTo(new BigDecimal("75.00")));

        // 幂等：同 key 换全对答案仍返回首次（75），不新增作答行
        var retry = costService.submitAux(taskId, new HashMap<>(perfect), "aux-wrong");
        assertEquals(0, retry.score().compareTo(new BigDecimal("75.00")), "幂等命中返回首次判分");
        long rows = subMapper.selectCount(Wrappers.<AuxAllocSubmissionPO>lambdaQuery()
                .eq(AuxAllocSubmissionPO::getTaskId, taskId)
                .eq(AuxAllocSubmissionPO::getIdempotencyKey, "aux-wrong"));
        assertEquals(1, rows, "幂等键只落一条作答");
    }

    @Test
    void 计划成本分配法_差异随标答给出() {
        long s = set();
        var depts = List.of(
                new AuxDeptDto("供电", Money.of("4000"), new BigDecimal("10000"), new BigDecimal("0.45")),
                new AuxDeptDto("供水", Money.of("1080"), new BigDecimal("100"), new BigDecimal("12")));
        Map<String, Map<String, BigDecimal>> cons = Map.of(
                "供电", Map.of("供水", new BigDecimal("2000"), "基本车间", new BigDecimal("7000"), "管理", new BigDecimal("1000")),
                "供水", Map.of("供电", new BigDecimal("20"), "基本车间", new BigDecimal("72"), "管理", new BigDecimal("8")));
        Long taskId = costService.createAuxTask(s, new AuxTaskDto(P, "辅助生产-计划成本法", "PLANNED", "PRACTICE",
                depts, List.of("基本车间", "管理"), cons));

        var r = costService.auxStandardAnswer(taskId);
        assertEquals(0, r.expectedAnswers().get("ALLOC:供电:基本车间").compareTo(new BigDecimal("3150")), "0.45×7000");
        assertEquals(0, r.expectedAnswers().get("VARIANCE:供水").compareTo(new BigDecimal("780")), "供水差异");
    }
}
