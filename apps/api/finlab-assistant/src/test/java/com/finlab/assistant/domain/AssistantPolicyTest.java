package com.finlab.assistant.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 助教防作弊裁决纯领域单测（白盒）。覆盖 grill-me 锁定的全部边界：
 * 考核全禁 / 练习不泄答案 / 交卷后解锁 / 纯概念 / 教师全权。
 */
class AssistantPolicyTest {

    private final AssistantPolicy policy = new AssistantPolicy();

    private static AssistantContext student(String mode, String status) {
        return new AssistantContext(AskerRole.STUDENT, mode, status, HintLevel.STANDARD);
    }

    @Test
    void 考核进行中学生全禁() {
        var d = policy.decide(student("EXAM", "IN_PROGRESS"));
        assertFalse(d.allowed());
        assertEquals(AssistantPolicy.DENY_EXAM_IN_PROGRESS, d.denyReason());
        assertTrue(d.tools().isEmpty());
    }

    @Test
    void 考核未开始也全禁() {
        assertFalse(policy.decide(student("EXAM", "NOT_STARTED")).allowed());
    }

    @Test
    void 练习中可用但不含标准答案() {
        var d = policy.decide(student("PRACTICE", "IN_PROGRESS"));
        assertTrue(d.allowed());
        assertTrue(d.toolAllowed(AssistantTool.TRIAL_BALANCE));
        assertTrue(d.toolAllowed(AssistantTool.GRADING_FINDINGS));
        assertFalse(d.toolAllowed(AssistantTool.STANDARD_ANSWER));
    }

    @Test
    void 学生练习交卷后解锁标准答案() {
        var d = policy.decide(student("PRACTICE", "SUBMITTED"));
        assertTrue(d.allowed());
        assertTrue(d.toolAllowed(AssistantTool.STANDARD_ANSWER));
    }

    @Test
    void 考核交卷后可用且解锁标准答案() {
        var d = policy.decide(student("EXAM", "GRADED"));
        assertTrue(d.allowed());
        assertTrue(d.toolAllowed(AssistantTool.STANDARD_ANSWER));
    }

    @Test
    void 纯概念无任务上下文学生可用但无账套工具() {
        var d = policy.decide(student(null, null));
        assertTrue(d.allowed());
        assertTrue(d.tools().isEmpty());
    }

    @Test
    void 教师恒有全部工具含标准答案且null档位默认标准() {
        var d = policy.decide(new AssistantContext(AskerRole.TEACHER, null, null, null));
        assertTrue(d.allowed());
        assertTrue(d.toolAllowed(AssistantTool.STANDARD_ANSWER));
        assertEquals(HintLevel.STANDARD, d.hintLevel());
    }

    @Test
    void 管理员仅概念无账套工具() {
        var d = policy.decide(new AssistantContext(AskerRole.ADMIN, null, null, HintLevel.STANDARD));
        assertTrue(d.allowed());
        assertTrue(d.tools().isEmpty());
    }
}
