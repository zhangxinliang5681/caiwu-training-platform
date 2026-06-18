package com.finlab.training;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.AccountingService;
import com.finlab.accounting.api.dto.VoucherDto;
import com.finlab.common.BusinessException;
import com.finlab.common.DebitCredit;
import com.finlab.common.Money;
import com.finlab.grading.GradingService;
import com.finlab.grading.dto.StandardLineDto;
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
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** S2 实训任务集成测试（真 MySQL）：发布→学生可见→开始作答按任务建账；S9b 防作弊提交锁定。 */
@SpringBootTest
@Testcontainers
class TrainingServiceIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired TrainingService trainingService;
    @Autowired AccountingService accountingService;
    @Autowired GradingService gradingService;
    @Autowired StudentTaskMapper studentTaskMapper;  // S9b-3：回拨 startedAt 模拟超时

    /** 设一条最简标准答案，使 submitTask 的自动判分可执行（判分细节非本测试重点）。 */
    private void setMinimalStandard(Long taskId) {
        gradingService.setStandard(1L, taskId, List.of(
                new StandardLineDto("1001", "库存现金", DebitCredit.DEBIT, Money.of("0"), 1)));
    }

    @Test
    void 发布_学生可见_开始即建账() {
        long student = 2023310101L;
        Long taskId = trainingService.publishTask(
                new PublishTaskRequest("工业综合实训", "MANUFACTURING", "★★", "2026-03", "PRACTICE"));
        assertNotNull(taskId);

        List<StudentTaskView> before = trainingService.listStudentTasks(student);
        StudentTaskView t0 = before.stream().filter(t -> t.taskId().equals(taskId)).findFirst().orElseThrow();
        assertEquals("NOT_STARTED", t0.status());
        assertNull(t0.accountSetId());

        Long setId = trainingService.startTask(taskId, student);
        assertNotNull(setId, "开始作答应按任务建账返回账套");

        // 续做幂等：再开始返回同一账套
        assertEquals(setId, trainingService.startTask(taskId, student));

        StudentTaskView t1 = trainingService.listStudentTasks(student).stream()
                .filter(t -> t.taskId().equals(taskId)).findFirst().orElseThrow();
        assertEquals("IN_PROGRESS", t1.status());
        assertEquals(setId, t1.accountSetId());
    }

    /** S9b 防作弊红线：考核提交后账套锁定——禁止再记账、禁止重复提交。 */
    @Test
    void 考核提交后账套锁定_禁重记账_禁重复提交() {
        long student = 2023310101L;
        Long taskId = trainingService.publishTask(
                new PublishTaskRequest("考核锁定测试", "MANUFACTURING", "★★", "2026-03", "EXAM"));
        Long setId = trainingService.startTask(taskId, student);
        setMinimalStandard(taskId);

        // 考核提交：自动判分并锁定账套
        trainingService.submitTask(taskId, student);
        StudentTaskView graded = trainingService.listStudentTasks(student).stream()
                .filter(t -> t.taskId().equals(taskId)).findFirst().orElseThrow();
        assertEquals("GRADED", graded.status());

        // 锁定后再记账被拒（LOCKED 守卫先于借贷平衡校验，空凭证也命中）
        BusinessException post = assertThrows(BusinessException.class, () ->
                accountingService.postVoucher(new VoucherDto(setId, "记", 1,
                        LocalDate.of(2026, 3, 31), 0, List.of())));
        assertEquals("EXAM_TASK_LOCKED", post.getCode());

        // 锁定后重复提交被拒（防交卷后看判分结论再改凭证刷分）
        BusinessException resubmit = assertThrows(BusinessException.class, () ->
                trainingService.submitTask(taskId, student));
        assertEquals("EXAM_TASK_LOCKED", resubmit.getCode());
    }

    /** 练习模式提交后不锁定，允许订正重交。 */
    @Test
    void 练习模式提交后不锁定_允许订正重交() {
        long student = 2023310101L;
        Long taskId = trainingService.publishTask(
                new PublishTaskRequest("练习重交测试", "MANUFACTURING", "★★", "2026-03", "PRACTICE"));
        trainingService.startTask(taskId, student);
        setMinimalStandard(taskId);
        trainingService.submitTask(taskId, student);
        // 练习模式可订正重做：再次提交不抛异常
        assertDoesNotThrow(() -> trainingService.submitTask(taskId, student));
    }

    /** S9b-2 任务时间窗口：开放前 / 截止后均不可开始作答；窗口内可开始。 */
    @Test
    void 任务时间窗口_开放前与截止后均不可开始() {
        long student = 2023310101L;
        LocalDateTime now = LocalDateTime.now();

        // 截止时间在过去 → 已截止
        Long closed = trainingService.publishTask(new PublishTaskRequest(
                "已截止任务", "MANUFACTURING", "★", "2026-03", "PRACTICE", null, now.minusHours(1), null));
        BusinessException e1 = assertThrows(BusinessException.class, () -> trainingService.startTask(closed, student));
        assertEquals("TASK_CLOSED", e1.getCode());

        // 开放时间在未来 → 尚未开放
        Long notOpen = trainingService.publishTask(new PublishTaskRequest(
                "未开放任务", "MANUFACTURING", "★", "2026-03", "PRACTICE", now.plusHours(1), null, null));
        BusinessException e2 = assertThrows(BusinessException.class, () -> trainingService.startTask(notOpen, student));
        assertEquals("TASK_NOT_OPEN", e2.getCode());

        // 窗口内（开放在过去、截止在未来）→ 可开始，时长透出
        Long open = trainingService.publishTask(new PublishTaskRequest(
                "窗口内任务", "MANUFACTURING", "★", "2026-03", "PRACTICE", now.minusHours(1), now.plusHours(1), 60));
        assertNotNull(trainingService.startTask(open, student));
        StudentTaskView v = trainingService.listStudentTasks(student).stream()
                .filter(t -> t.taskId().equals(open)).findFirst().orElseThrow();
        assertEquals(60, v.durationMinutes());
    }

    /** S9b-3 防作弊硬截止：超时仍 IN_PROGRESS 的考核被扫描命中→自动交卷判分并锁定（绕过前端倒计时也无效）。 */
    @Test
    void 考核超时_扫描命中并自动交卷锁定() {
        long student = 2023310101L;
        Long taskId = trainingService.publishTask(new PublishTaskRequest(
                "超时考核", "MANUFACTURING", "★", "2026-03", "EXAM", null, null, 30));
        setMinimalStandard(taskId);
        trainingService.startTask(taskId, student);

        // 刚开始未超时：不在超时清单
        assertTrue(trainingService.findExpiredExamAnswers().stream().noneMatch(e -> e.taskId().equals(taskId)));

        // 回拨开始时间到 31 分钟前 → 超过 30 分钟时长
        StudentTaskPO st = studentTaskMapper.selectOne(Wrappers.<StudentTaskPO>lambdaQuery()
                .eq(StudentTaskPO::getTaskId, taskId).eq(StudentTaskPO::getStudentId, student));
        st.setStartedAt(LocalDateTime.now().minusMinutes(31));
        studentTaskMapper.updateById(st);

        // 命中超时清单
        assertTrue(trainingService.findExpiredExamAnswers().stream().anyMatch(e -> e.taskId().equals(taskId)),
                "超时考核应进入超时清单");

        // 调度器代为自动交卷判分（此处直接调 submitTask 模拟其动作）
        trainingService.submitTask(taskId, student);
        StudentTaskView graded = trainingService.listStudentTasks(student).stream()
                .filter(t -> t.taskId().equals(taskId)).findFirst().orElseThrow();
        assertEquals("GRADED", graded.status());

        // 已判分且锁定：不再进超时清单 + 重复提交被锁拒
        assertTrue(trainingService.findExpiredExamAnswers().stream().noneMatch(e -> e.taskId().equals(taskId)));
        assertThrows(BusinessException.class, () -> trainingService.submitTask(taskId, student));
    }
}
