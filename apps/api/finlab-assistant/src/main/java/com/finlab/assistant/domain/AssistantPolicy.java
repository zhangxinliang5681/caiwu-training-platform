package com.finlab.assistant.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * 助教防作弊裁决（白盒，纯 Java，服务端强制——绝不信前端）。
 * grill-me 锁定口径见 docs/PRD/S10-bizclaw-assistant/spec.md §二：
 * <ul>
 *   <li>考核(EXAM)进行中（未交卷）：助教全禁。</li>
 *   <li>助教仅在 练习(PRACTICE)模式 与 考核交卷后(SUBMITTED/GRADED) 可用。</li>
 *   <li>标准答案工具：教师恒有；学生须已交卷才解锁（练习全程不读，交卷后精讲）。</li>
 *   <li>无任务上下文＝纯概念问答：可用但无任何账套工具。</li>
 * </ul>
 * 账套隔离（只读本人当前账套）不在本类——由 web/服务层给工具调用注入 CurrentContext 落地；本类只裁决"给不给工具"。
 */
public final class AssistantPolicy {

    /** 拒因码：考核进行中助教不可用（对齐项目错误码风格，前端据此提示）。 */
    public static final String DENY_EXAM_IN_PROGRESS = "ASSISTANT_DISABLED_IN_EXAM";

    /** 学生可用的"本人账套只读"基础工具（不含标准答案）。 */
    private static final Set<AssistantTool> STUDENT_BASE_TOOLS = EnumSet.of(
            AssistantTool.TRIAL_BALANCE,
            AssistantTool.SUBSIDIARY_LEDGER,
            AssistantTool.CHART_OF_ACCOUNTS,
            AssistantTool.GRADING_FINDINGS);

    public AssistantDecision decide(AssistantContext ctx) {
        HintLevel hint = ctx.hintLevel() == null ? HintLevel.STANDARD : ctx.hintLevel();
        return switch (ctx.role()) {
            case TEACHER -> allow(EnumSet.allOf(AssistantTool.class), hint);
            case ADMIN   -> allow(EnumSet.noneOf(AssistantTool.class), hint); // 仅概念问答，无账套工具
            case STUDENT -> decideStudent(ctx, hint);
        };
    }

    private AssistantDecision decideStudent(AssistantContext ctx, HintLevel hint) {
        boolean submitted = isSubmitted(ctx.studentTaskStatus());
        // 考核进行中（未交卷）：全禁
        if (isExam(ctx.trainingMode()) && !submitted) {
            return deny(DENY_EXAM_IN_PROGRESS, hint);
        }
        // 无任务上下文：纯概念问答，不给账套工具
        if (ctx.trainingMode() == null) {
            return allow(EnumSet.noneOf(AssistantTool.class), hint);
        }
        Set<AssistantTool> tools = EnumSet.copyOf(STUDENT_BASE_TOOLS);
        // 标准答案工具：学生须已交卷才解锁
        if (submitted) {
            tools.add(AssistantTool.STANDARD_ANSWER);
        }
        return allow(tools, hint);
    }

    private static boolean isExam(String mode) { return "EXAM".equals(mode); }

    private static boolean isSubmitted(String status) {
        return "SUBMITTED".equals(status) || "GRADED".equals(status);
    }

    private static AssistantDecision allow(Set<AssistantTool> tools, HintLevel hint) {
        return new AssistantDecision(true, null, Set.copyOf(tools), hint);
    }

    private static AssistantDecision deny(String reason, HintLevel hint) {
        return new AssistantDecision(false, reason, Set.of(), hint);
    }
}
