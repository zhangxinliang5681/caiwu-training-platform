package com.finlab.assistant;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.assistant.dto.AssistantReplyView;
import com.finlab.assistant.infra.AssistantMessageMapper;
import com.finlab.assistant.infra.AssistantMessagePO;
import com.finlab.common.CurrentContext;
import com.finlab.training.TrainingService;
import com.finlab.training.dto.PublishTaskRequest;
import com.finlab.training.dto.StudentTaskView;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * S10 BizClaw 助教集成测试（真 MySQL）：练习可答+取数留痕+落库 / 幂等 / 考核被拒留痕 / 纯概念无工具。
 * 用默认 MockLlmClient（provider 缺省=mock，无需 API Key）。
 */
@SpringBootTest
@Testcontainers
class AssistantServiceIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired AssistantService assistantService;
    @Autowired TrainingService trainingService;
    @Autowired AssistantMessageMapper msgMapper;

    static final long STUDENT = 2023310101L;

    @BeforeEach
    void login() {
        CurrentContext.set(new CurrentContext.Ctx(STUDENT, 1L, "STUDENT", List.of()));
    }

    @AfterEach
    void logout() {
        CurrentContext.clear();
    }

    private Long startTaskAndGetStudentTaskId(String mode) {
        Long taskId = trainingService.publishTask(
                new PublishTaskRequest("助教IT-" + mode, "MANUFACTURING", "★", "2026-03", mode));
        trainingService.startTask(taskId, STUDENT);
        StudentTaskView v = trainingService.listStudentTasks(STUDENT).stream()
                .filter(t -> t.taskId().equals(taskId)).findFirst().orElseThrow();
        return v.studentTaskId();
    }

    @Test
    void 练习模式可答_有取数留痕_并落库() {
        Long stId = startTaskAndGetStudentTaskId("PRACTICE");

        AssistantReplyView r = assistantService.ask(null, stId, "我这道题的现金对吗？", "k-practice-1");

        assertTrue(r.allowed());
        assertEquals("OK", r.status());
        assertNotNull(r.conversationId());
        assertNotNull(r.content());
        assertTrue(r.groundingRefs().contains("TRIAL_BALANCE"), "应有取数留痕：" + r.groundingRefs());

        // 落库：该会话至少 USER + ASSISTANT 两条
        long count = msgMapper.selectCount(Wrappers.<AssistantMessagePO>lambdaQuery()
                .eq(AssistantMessagePO::getConversationId, r.conversationId()));
        assertTrue(count >= 2, "会话消息应已落库");
    }

    @Test
    void 幂等键重试返回同一条不重复调用() {
        Long stId = startTaskAndGetStudentTaskId("PRACTICE");

        AssistantReplyView first = assistantService.ask(null, stId, "增值税进项能抵吗？", "k-idem");
        AssistantReplyView retry = assistantService.ask(first.conversationId(), stId, "增值税进项能抵吗？", "k-idem");

        assertEquals(first.messageId(), retry.messageId(), "同幂等键应返回同一条 ASSISTANT 消息");
    }

    @Test
    void 考核模式被拒_并留DENIED痕() {
        Long stId = startTaskAndGetStudentTaskId("EXAM");

        AssistantReplyView r = assistantService.ask(null, stId, "这题第一笔分录怎么做？", "k-exam");

        assertFalse(r.allowed());
        assertEquals("DENIED", r.status());
        assertEquals("ASSISTANT_DISABLED_IN_EXAM", r.denyReason());

        long denied = msgMapper.selectCount(Wrappers.<AssistantMessagePO>lambdaQuery()
                .eq(AssistantMessagePO::getConversationId, r.conversationId())
                .eq(AssistantMessagePO::getStatus, "DENIED"));
        assertEquals(1, denied, "考核求助尝试应留 DENIED 痕（防作弊审计）");
    }

    @Test
    void 纯概念问答无账套工具() {
        AssistantReplyView r = assistantService.ask(null, null, "什么是结转损益？", null);

        assertTrue(r.allowed());
        assertEquals("OK", r.status());
        assertTrue(r.groundingRefs().isEmpty(), "纯概念不应调账套工具：" + r.groundingRefs());
    }
}
