package com.finlab.assistant.domain;

/**
 * 助教只读工具白名单项：AI 经这些工具自取系统数据（Tool-calling），由 {@link AssistantPolicy} 按角色/模式/作答状态裁决。
 * 所有工具仅"本人当前账套只读"——账套隔离由 web/服务层注入 CurrentContext(tenantId+userId+accountSetId) 落地。
 */
public enum AssistantTool {
    /** 科目余额表 / 试算平衡（期初/发生/期末）。 */
    TRIAL_BALANCE,
    /** 某科目明细账（逐笔）。入参 accountCode 由模型给（账套内非敏感）；账套/期间取服务端上下文。 */
    SUBSIDIARY_LEDGER,
    /** 科目表（F7 同源）。 */
    CHART_OF_ACCOUNTS,
    /** 判分逐科目结论（findings：对/金额错/方向反/漏做）。 */
    GRADING_FINDINGS,
    /** 标准答案（受控：教师恒有；学生须已交卷才解锁，练习全程不读）。 */
    STANDARD_ANSWER
}
