package com.finlab.grading;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.AccountSetService;
import com.finlab.accounting.api.AccountingService;
import com.finlab.accounting.api.dto.VoucherDto;
import com.finlab.accounting.api.dto.VoucherEntryDto;
import com.finlab.accounting.core.infra.CashFlowItemMapper;
import com.finlab.accounting.core.infra.CashFlowItemPO;
import com.finlab.common.DebitCredit;
import com.finlab.common.Money;
import com.finlab.grading.dto.GradingResultView;
import com.finlab.grading.dto.LineResultView;
import com.finlab.grading.dto.StandardLineDto;
import com.finlab.training.TrainingService;
import com.finlab.training.dto.PublishTaskRequest;
import com.finlab.training.dto.StudentTaskView;
import com.finlab.training.infra.StudentTaskMapper;
import com.finlab.training.infra.StudentTaskPO;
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
 * S2 自动判分闭环集成测试（真 MySQL）：设标准答案→学生建账→记账→提交→自动判分→回写分数。
 * 覆盖 满分 / 部分分+错误定位(漏做、金额错) / 重判幂等。
 */
@SpringBootTest
@Testcontainers
class GradingServiceIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired TrainingService trainingService;
    @Autowired GradingService gradingService;
    @Autowired AccountSetService accountSetService;
    @Autowired AccountingService accountingService;
    @Autowired StudentTaskMapper studentTaskMapper;
    @Autowired CashFlowItemMapper cfMapper;

    private static final String P = "2026-03";

    private static StandardLineDto std(String code, String name, DebitCredit dir, String amt, int w) {
        return new StandardLineDto(code, name, dir, Money.of(amt), w);
    }
    private VoucherEntryDto d(String code, String amt) { return new VoucherEntryDto("业务", code, Money.of(amt), null, null, cashCf(code)); }
    private VoucherEntryDto c(String code, String amt) { return new VoucherEntryDto("业务", code, null, Money.of(amt), null, cashCf(code)); }
    /** 现金类科目(1001/1002)自动挂一个现金流量项目(C01)，满足过账强制标注；非现金返回 null。 */
    private Long cashCf(String code) {
        if (!"1001".equals(code) && !"1002".equals(code)) return null;
        return cfMapper.selectOne(Wrappers.<CashFlowItemPO>lambdaQuery().eq(CashFlowItemPO::getCode, "C01")).getId();
    }

    private void post(long set, int no, VoucherEntryDto... es) {
        accountingService.postVoucher(new VoucherDto(set, "记", no, LocalDate.of(2026, 3, 1), 1, List.of(es)));
    }

    @Test
    void 全对得满分_回写并幂等() {
        long student = 9001L;
        Long taskId = trainingService.publishTask(
                new PublishTaskRequest("工业判分-满分", "MANUFACTURING", "★", P, "PRACTICE"));
        gradingService.setStandard(1L, taskId, List.of(
                std("1001", "库存现金", DebitCredit.DEBIT, "400", 50),
                std("6001", "主营业务收入", DebitCredit.CREDIT, "400", 50)));

        // 标准答案可回显（教师维护页据此回填）
        List<StandardLineDto> echoed = gradingService.getStandard(1L, taskId);
        assertEquals(2, echoed.size());
        assertEquals("1001", echoed.get(0).accountCode());

        Long set = trainingService.startTask(taskId, student);
        accountSetService.activate(set);
        post(set, 1, d("1001", "400"), c("6001", "400"));

        GradingResultView view = trainingService.submitTask(taskId, student);
        assertEquals(100, view.score());
        assertTrue(view.lines().stream().allMatch(l -> "CORRECT".equals(l.status())));

        // 回写学生作答：GRADED + 分数
        StudentTaskView mine = trainingService.listStudentTasks(student).stream()
                .filter(t -> t.taskId().equals(taskId)).findFirst().orElseThrow();
        assertEquals("GRADED", mine.status());
        assertEquals(100, mine.score());

        // 读侧 getResult 与判分一致
        Long stId = studentTaskMapper.selectOne(Wrappers.<StudentTaskPO>lambdaQuery()
                .eq(StudentTaskPO::getTaskId, taskId).eq(StudentTaskPO::getStudentId, student)).getId();
        assertEquals(100, gradingService.getResult(stId).score());

        // 幂等：再次提交重判，不重复落库、分数稳定
        assertEquals(100, trainingService.submitTask(taskId, student).score());
        assertEquals(100, gradingService.getResult(stId).score());
    }

    @Test
    void 漏做与金额错_部分得分且定位错误() {
        long student = 9002L;
        Long taskId = trainingService.publishTask(
                new PublishTaskRequest("工业判分-部分", "MANUFACTURING", "★", P, "PRACTICE"));
        gradingService.setStandard(1L, taskId, List.of(
                std("1001", "库存现金", DebitCredit.DEBIT, "400", 40),
                std("1122", "应收账款", DebitCredit.DEBIT, "600", 40),
                std("6001", "主营业务收入", DebitCredit.CREDIT, "1000", 20)));

        Long set = trainingService.startTask(taskId, student);
        accountSetService.activate(set);
        // 只做了一笔：1001 对、6001 金额错(400≠1000)、1122 漏做
        post(set, 1, d("1001", "400"), c("6001", "400"));

        GradingResultView view = trainingService.submitTask(taskId, student);
        assertEquals(40, view.earnedWeight());
        assertEquals(40, view.score());
        assertEquals("CORRECT", lineOf(view, "1001").status());
        assertEquals("MISSING", lineOf(view, "1122").status());
        assertEquals("WRONG_AMOUNT", lineOf(view, "6001").status());
    }

    @Test
    void 教师复核改分_生效分覆盖自动分并保留自动分() {
        long student = 9003L, teacher = 1001L;
        Long taskId = trainingService.publishTask(
                new PublishTaskRequest("工业判分-复核", "MANUFACTURING", "★", P, "PRACTICE"));
        gradingService.setStandard(1L, taskId, List.of(
                std("1001", "库存现金", DebitCredit.DEBIT, "400", 50),
                std("6001", "主营业务收入", DebitCredit.CREDIT, "400", 50)));

        Long set = trainingService.startTask(taskId, student);
        accountSetService.activate(set);
        post(set, 1, d("1001", "400"), c("6001", "400"));
        assertEquals(100, trainingService.submitTask(taskId, student).score()); // 自动满分

        Long stId = studentTaskMapper.selectOne(Wrappers.<StudentTaskPO>lambdaQuery()
                .eq(StudentTaskPO::getTaskId, taskId).eq(StudentTaskPO::getStudentId, student)).getId();

        // 教师改分 85（扣格式分）
        GradingResultView r = trainingService.reviewScore(stId, 85, teacher, "凭证摘要不规范，扣15分");
        assertEquals(85, r.score(), "生效分=人工分");
        assertEquals(100, r.autoScore(), "自动分保留可追溯");
        assertEquals(85, r.reviewedScore());
        assertEquals("凭证摘要不规范，扣15分", r.reviewComment());

        // 读侧 + 回写学生作答均为生效分
        assertEquals(85, gradingService.getResult(stId).score());
        assertEquals(85, trainingService.listTaskSubmissions(taskId).stream()
                .filter(s -> s.studentId().equals(student)).findFirst().orElseThrow().score());
        assertEquals(85, trainingService.listStudentTasks(student).stream()
                .filter(t -> t.taskId().equals(taskId)).findFirst().orElseThrow().score());

        // 再次改分覆盖（幂等）
        assertEquals(90, trainingService.reviewScore(stId, 90, teacher, "复议").score());
    }

    private static LineResultView lineOf(GradingResultView v, String code) {
        return v.lines().stream().filter(l -> l.accountCode().equals(code)).findFirst().orElseThrow();
    }
}
