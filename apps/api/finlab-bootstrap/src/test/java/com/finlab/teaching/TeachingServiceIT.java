package com.finlab.teaching;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.AccountSetService;
import com.finlab.accounting.api.AccountingService;
import com.finlab.accounting.api.dto.VoucherDto;
import com.finlab.accounting.api.dto.VoucherEntryDto;
import com.finlab.accounting.core.infra.CashFlowItemMapper;
import com.finlab.accounting.core.infra.CashFlowItemPO;
import com.finlab.common.DebitCredit;
import com.finlab.common.Money;
import com.finlab.grading.dto.StandardLineDto;
import com.finlab.teaching.dto.CaseView;
import com.finlab.teaching.dto.CreateCaseRequest;
import com.finlab.teaching.dto.TaskStatsView;
import com.finlab.training.TrainingService;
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

/** S4 教师端集成测试（真 MySQL）：建案例→发布为任务(带标准答案)→学生作答→成绩统计/进度反映。 */
@SpringBootTest
@Testcontainers
class TeachingServiceIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired TeachingService teachingService;
    @Autowired TrainingService trainingService;
    @Autowired AccountSetService accountSetService;
    @Autowired AccountingService accountingService;
    @Autowired CashFlowItemMapper cfMapper;

    private static StandardLineDto std(String code, String name, DebitCredit dir, String amt, int w) {
        return new StandardLineDto(code, name, dir, Money.of(amt), w);
    }
    private VoucherEntryDto d(String code, String amt) { return new VoucherEntryDto("业务", code, Money.of(amt), null, null, cashCf(code)); }
    private VoucherEntryDto c(String code, String amt) { return new VoucherEntryDto("业务", code, null, Money.of(amt), null, cashCf(code)); }
    /** 现金类科目(1001/1002)自动挂现金流量项目(C01)，满足过账强制标注；非现金返回 null。 */
    private Long cashCf(String code) {
        if (!"1001".equals(code) && !"1002".equals(code)) return null;
        return cfMapper.selectOne(Wrappers.<CashFlowItemPO>lambdaQuery().eq(CashFlowItemPO::getCode, "C01")).getId();
    }

    @Test
    void 案例发布为任务_学生作答_统计与进度反映() {
        long student = 9101L;

        // 1. 建案例（含标准答案模板）
        Long caseId = teachingService.createCase(new CreateCaseRequest(
                "工业案例-S4", "MANUFACTURING", "★★", "2026-03", "PRACTICE", "赊销产品一批",
                List.of(std("1001", "库存现金", DebitCredit.DEBIT, "400", 50),
                        std("6001", "主营业务收入", DebitCredit.CREDIT, "400", 50))));
        assertNotNull(caseId);
        CaseView cv = teachingService.listCases().stream().filter(c -> c.id().equals(caseId)).findFirst().orElseThrow();
        assertEquals(2, cv.lineCount());

        // 2. 发布为任务（标准答案随发布复制到该任务）
        Long taskId = teachingService.publishCase(caseId);
        assertNotNull(taskId);
        assertTrue(trainingService.listTasks().stream().anyMatch(t -> t.id().equals(taskId)));

        // 3. 学生作答并提交（标准答案已就位 → 满分证明复制成功）
        Long set = trainingService.startTask(taskId, student);
        accountSetService.activate(set);
        accountingService.postVoucher(new VoucherDto(set, "记", 1, LocalDate.of(2026, 3, 1), 1,
                List.of(d("1001", "400"), c("6001", "400"))));
        assertEquals(100, trainingService.submitTask(taskId, student).score());

        // 4. 成绩统计反映
        TaskStatsView st = teachingService.taskStats(taskId);
        assertEquals(1, st.graded());
        assertEquals(100, st.avgScore());
        assertEquals(100, st.maxScore());
        assertEquals(1, st.distribution().stream().filter(b -> b.label().equals("90-100"))
                .findFirst().orElseThrow().count());

        // 5. 进度看板反映
        assertTrue(teachingService.progress().stream()
                .anyMatch(p -> p.taskId().equals(taskId) && p.graded() == 1 && p.avgScore() == 100));
    }
}
