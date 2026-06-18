package com.finlab.assignment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlab.accounting.api.CostAccountingService;
import com.finlab.accounting.api.ReconciliationService;
import com.finlab.assignment.AssignmentService.BankLineParam;
import com.finlab.assignment.AssignmentService.BankStatementParam;
import com.finlab.assignment.AssignmentService.CashierAssignmentParams;
import com.finlab.assignment.AssignmentService.CashierRpParam;
import com.finlab.assignment.AssignmentService.CostAssignmentParams;
import com.finlab.assignment.AssignmentService.CostProductParam;
import com.finlab.assignment.AssignmentService.GradeRow;
import com.finlab.assignment.AssignmentService.OutstandingParam;
import com.finlab.assignment.AssignmentService.ReconStandardParam;
import com.finlab.assignment.AssignmentService.InputParam;
import com.finlab.assignment.AssignmentService.PublishAssignmentRequest;
import com.finlab.assignment.AssignmentService.SalesParam;
import com.finlab.assignment.AssignmentService.StartView;
import com.finlab.assignment.AssignmentService.StudentAssignmentView;
import com.finlab.assignment.AssignmentService.TaxAssignmentParams;
import com.finlab.tax.TaxService;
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

import static org.junit.jupiter.api.Assertions.*;

/**
 * S11-1 教学组织闭环集成测试（真 MySQL，TAX 域）：教师发布增值税作业→学生指派列表→开始(建账套+建 VAT 任务)
 * →学生增值税申报满分→教师批改看板/学生列表读各域引擎实时得分并轨。
 */
@SpringBootTest
@Testcontainers
class AssignmentIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired AssignmentService assignmentService;
    @Autowired TaxService taxService;
    @Autowired CostAccountingService costService;
    @Autowired ReconciliationService reconciliationService;
    @Autowired ObjectMapper objectMapper;

    private static final String P = "2026-06";
    private static final long STUDENT = 9301L;

    private Long publishVatAssignment() {
        var params = new TaxAssignmentParams("GENERAL", new BigDecimal("1000000"),
                List.of(new SalesParam("销售产品", new BigDecimal("100000"), new BigDecimal("0.13"))),
                List.of(new InputParam("采购材料", new BigDecimal("5000"))), BigDecimal.ZERO);
        return assignmentService.publishAssignment(new PublishAssignmentRequest(
                "TAX", "增值税申报作业（一般纳税人）", "MANUFACTURING", P, "PRACTICE",
                objectMapper.valueToTree(params)));
    }

    @Test
    void 教师发布增值税作业_学生指派_开始_申报满分_成绩并轨() {
        Long aid = publishVatAssignment();
        assertTrue(assignmentService.listAssignments().stream().anyMatch(v -> v.id().equals(aid)), "教师列表应含作业");

        // 学生指派列表:未开始
        StudentAssignmentView before = mine(aid);
        assertEquals("NOT_STARTED", before.status());
        assertNull(before.score());

        // 开始:建账套 + 建 VAT 任务
        StartView sv = assignmentService.startAssignment(aid, STUDENT);
        assertNotNull(sv.accountSetId());
        assertNotNull(sv.domainTaskId());

        // 幂等:再开始返回同账套/任务
        StartView again = assignmentService.startAssignment(aid, STUDENT);
        assertEquals(sv.accountSetId(), again.accountSetId());
        assertEquals(sv.domainTaskId(), again.domainTaskId());

        // 开始后未申报:进行中、无分
        StudentAssignmentView started = mine(aid);
        assertEquals("IN_PROGRESS", started.status());
        assertNull(started.score());

        // 学生在 VAT 任务上申报满分（销项13000/进项5000/应纳8000）
        var perfect = new HashMap<>(taxService.standardAnswer(sv.domainTaskId()).expectedAnswers());
        assertEquals(0, taxService.submit(sv.domainTaskId(), perfect, "asg-vat").score().compareTo(new BigDecimal("100.00")));

        // 教师批改看板:读各域引擎实时得分并轨
        List<GradeRow> board = assignmentService.listSubmissions(aid);
        assertEquals(1, board.size());
        assertEquals(STUDENT, board.get(0).studentId());
        assertEquals("GRADED", board.get(0).status());
        assertEquals(0, board.get(0).score().compareTo(new BigDecimal("100.00")));

        // 学生列表:已评分 100
        StudentAssignmentView graded = mine(aid);
        assertEquals("GRADED", graded.status());
        assertEquals(0, graded.score().compareTo(new BigDecimal("100.00")));
    }

    @Test
    void 教师发布成本作业_学生开始建账建任务_提交满分_成绩并轨() {
        var products = List.of(
                new CostProductParam("甲", new BigDecimal("800"), new BigDecimal("400"), new BigDecimal("1"), new BigDecimal("0.5"),
                        new BigDecimal("60000"), new BigDecimal("18000"), new BigDecimal("6000"), new BigDecimal("3000"), new BigDecimal("28400"), BigDecimal.ZERO),
                new CostProductParam("乙", new BigDecimal("580"), BigDecimal.ZERO, new BigDecimal("1"), BigDecimal.ZERO,
                        new BigDecimal("30000"), new BigDecimal("12000"), new BigDecimal("4000"), new BigDecimal("1000"), BigDecimal.ZERO, BigDecimal.ZERO));
        var params = new CostAssignmentParams("VARIETY", "LABOR_HOURS", "EQUIVALENT_UNITS", new BigDecimal("40000"), products);
        Long aid = assignmentService.publishAssignment(new PublishAssignmentRequest(
                "COST", "成本核算作业（品种法）", "MANUFACTURING", P, "PRACTICE", objectMapper.valueToTree(params)));

        StartView sv = assignmentService.startAssignment(aid, STUDENT);
        assertNotNull(sv.accountSetId());
        assertNotNull(sv.domainTaskId());

        // 学生提交标准答案满分（品种法逐环节）
        var perfect = new HashMap<>(costService.standardAnswer(sv.domainTaskId()).expectedAnswers());
        assertEquals(0, costService.submit(sv.domainTaskId(), perfect, "asg-cost").score().compareTo(new BigDecimal("100.00")));

        // 教师看板并轨读成本引擎得分
        List<GradeRow> board = assignmentService.listSubmissions(aid);
        assertEquals(1, board.size());
        assertEquals("GRADED", board.get(0).status());
        assertEquals(0, board.get(0).score().compareTo(new BigDecimal("100.00")));
    }

    @Test
    void 教师发布出纳作业_开始建账录数据设标准_对账判分满分_并轨() {
        // 简单全调平案例（无未达账项）：期初 1002=100000，收款 50000 → 公司方 150000；对账单收 50000、期末 150000。
        var rps = List.of(new CashierRpParam("BANK", "RECEIPT", "2026-06-10", "收货款", new BigDecimal("50000")));
        var bs = new BankStatementParam(new BigDecimal("150000"),
                List.of(new BankLineParam("2026-06-10", "收货款", "RECEIPT", new BigDecimal("50000"))));
        var std = new ReconStandardParam(true, new BigDecimal("150000"), 100, List.<OutstandingParam>of());
        var params = new CashierAssignmentParams(new BigDecimal("100000"), rps, bs, std);
        Long aid = assignmentService.publishAssignment(new PublishAssignmentRequest(
                "CASHIER", "银行对账作业", "MANUFACTURING", P, "PRACTICE", objectMapper.valueToTree(params)));

        StartView sv = assignmentService.startAssignment(aid, STUDENT);
        assertNotNull(sv.accountSetId());

        // 学生提交对账判分（账套+期间）：调平、无未达 → 满分
        var grade = reconciliationService.gradeReconciliation(sv.accountSetId(), P, "asg-recon");
        assertEquals(0, grade.score().compareTo(new BigDecimal("100.00")), "全调平无未达应满分");

        // 教师看板并轨读对账引擎得分
        List<GradeRow> board = assignmentService.listSubmissions(aid);
        assertEquals(1, board.size());
        assertEquals("GRADED", board.get(0).status());
        assertEquals(0, board.get(0).score().compareTo(new BigDecimal("100.00")));
    }

    @Test
    void 软删作业后列表排除() {
        Long aid = publishVatAssignment();
        assignmentService.deleteAssignment(aid);
        assertFalse(assignmentService.listAssignments().stream().anyMatch(v -> v.id().equals(aid)));
        assertThrows(com.finlab.common.BusinessException.class, () -> assignmentService.startAssignment(aid, STUDENT));
    }

    private StudentAssignmentView mine(Long aid) {
        return assignmentService.listStudentAssignments(STUDENT).stream()
                .filter(v -> v.assignmentId().equals(aid)).findFirst().orElseThrow();
    }
}
