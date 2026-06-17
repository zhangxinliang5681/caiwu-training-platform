package com.finlab.assistant;

import com.finlab.assistant.dto.AssistantMessageView;
import com.finlab.assistant.dto.AssistantUsageView;
import com.finlab.assistant.dto.ConversationSummaryView;

import java.util.List;

/**
 * 助教会话审计（管理员只读，S10c）。租户隔离：仅查当前租户。
 * grill-me 锁定：会话持久留存，学生可看不可删、教师/管理员可查任意学生。本服务服务管理员查任意学生。
 */
public interface AssistantAuditService {

    /** 列会话摘要（含 token 合计）；userId 为 null 则全租户，倒序，最多 limit 条。 */
    List<ConversationSummaryView> listConversations(Long userId, int limit);

    /** 某会话消息明细（含失败/拒绝/取数留痕），按时间正序。 */
    List<AssistantMessageView> messages(Long conversationId);

    /** 当前租户用量汇总。 */
    AssistantUsageView tenantUsage();
}
