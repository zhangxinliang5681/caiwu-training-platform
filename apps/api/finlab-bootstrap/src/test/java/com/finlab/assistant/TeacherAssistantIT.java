package com.finlab.assistant;

import com.finlab.assistant.dto.StandardAnswerDraft;
import com.finlab.common.BusinessException;
import com.finlab.common.CurrentContext;
import com.finlab.training.TrainingService;
import com.finlab.training.dto.PublishTaskRequest;
import com.finlab.training.dto.TrainingTaskView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** S10b 教师助手集成测试（真 MySQL + Mock LLM）：草稿/学情分析可用 + 教师专属裁决。 */
@SpringBootTest
@Testcontainers
class TeacherAssistantIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired TeacherAssistantService teacherAssistant;
    @Autowired TrainingService trainingService;

    private void asTeacher() { CurrentContext.set(new CurrentContext.Ctx(1001L, 1L, "TEACHER", List.of())); }
    private void asStudent() { CurrentContext.set(new CurrentContext.Ctx(2023310101L, 1L, "STUDENT", List.of())); }

    @AfterEach
    void clear() { CurrentContext.clear(); }

    @Test
    void 教师生成标准答案草稿_返回非空草稿对象() {
        asTeacher();
        StandardAnswerDraft draft = teacherAssistant.draftStandardAnswer(
                "本月销售商品收到货款，确认收入并结转成本。", "COMMERCE");
        assertNotNull(draft);
        // Mock 模型不产结构化 JSON → lines 为空但 note 带原文（真模型才填 lines）
        assertTrue(draft.lines().isEmpty() ? draft.note() != null : !draft.lines().isEmpty());
    }

    @Test
    void 教师学情分析_基于任务统计返回文本() {
        asTeacher();
        Long taskId = trainingService.publishTask(
                new PublishTaskRequest("学情分析IT", "MANUFACTURING", "★", "2026-03", "PRACTICE"));
        List<TrainingTaskView> tasks = trainingService.listTasks();
        assertTrue(tasks.stream().anyMatch(t -> t.id().equals(taskId)));

        String text = teacherAssistant.analyzeClass(taskId);
        assertNotNull(text);
        assertFalse(text.isBlank());
    }

    @Test
    void 非教师调用被拒() {
        asStudent();
        var ex = assertThrows(BusinessException.class,
                () -> teacherAssistant.draftStandardAnswer("x", "COMMERCE"));
        assertEquals(TeacherAssistantServiceImpl.ERR_TEACHER_ONLY, ex.getCode());
    }
}
