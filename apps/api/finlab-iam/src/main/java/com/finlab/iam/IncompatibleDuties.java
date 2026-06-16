package com.finlab.iam;

import com.finlab.common.BusinessException;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * 不相容职务分离（内部控制核心规则，白盒）。纯 Java，无 Spring/DB 依赖，可单测。
 *
 * <p>会计岗位互斥关系（依《会计基础工作规范》钱账分管、制单审核分离原则）：
 * <ul>
 *   <li>出纳(CASHIER) 管钱，不得兼任 记账(BOOKKEEPER)、审核(AUDITOR)、主管(CHIEF) —— 钱账分管、避免自批。</li>
 *   <li>制单(PREPARER) 与 审核(AUDITOR) 分离 —— 谁制单谁不审核。</li>
 *   <li>记账(BOOKKEEPER) 与 审核(AUDITOR) 分离 —— 登账与复核分离。</li>
 * </ul>
 * 同一用户被授予的岗位集合中不得同时包含任一互斥对，否则拒绝（INCOMPATIBLE_DUTIES）。
 */
public final class IncompatibleDuties {

    private IncompatibleDuties() {}

    /** 互斥岗位对（无序）。 */
    private static final List<Set<Post>> CONFLICTS = List.of(
            EnumSet.of(Post.CASHIER, Post.BOOKKEEPER),
            EnumSet.of(Post.CASHIER, Post.AUDITOR),
            EnumSet.of(Post.CASHIER, Post.CHIEF),
            EnumSet.of(Post.PREPARER, Post.AUDITOR),
            EnumSet.of(Post.BOOKKEEPER, Post.AUDITOR));

    /** 两个岗位是否互斥。 */
    public static boolean conflicts(Post a, Post b) {
        Set<Post> pair = EnumSet.of(a, b);
        return CONFLICTS.stream().anyMatch(c -> c.equals(pair));
    }

    /**
     * 校验一组岗位是否相容；存在互斥对则抛 BusinessException(INCOMPATIBLE_DUTIES)。
     * 空集合 / 单岗位恒相容。
     */
    public static void validate(Set<Post> posts) {
        if (posts == null || posts.size() < 2) return;
        for (Set<Post> conflict : CONFLICTS) {
            if (posts.containsAll(conflict)) {
                var it = conflict.iterator();
                Post a = it.next(), b = it.next();
                throw new BusinessException("INCOMPATIBLE_DUTIES",
                        "不相容职务分离冲突：同一用户不得同时担任「" + zh(a) + "」与「" + zh(b) + "」");
            }
        }
    }

    /** 岗位中文名（用于错误提示）。 */
    public static String zh(Post p) {
        return switch (p) {
            case PREPARER -> "制单";
            case AUDITOR -> "审核";
            case BOOKKEEPER -> "记账";
            case CASHIER -> "出纳";
            case CHIEF -> "会计主管";
        };
    }
}
