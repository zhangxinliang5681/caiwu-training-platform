package com.finlab.assistant;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.assistant.dto.AssistantMessageView;
import com.finlab.assistant.dto.AssistantUsageView;
import com.finlab.assistant.dto.ConversationSummaryView;
import com.finlab.assistant.infra.AssistantConversationMapper;
import com.finlab.assistant.infra.AssistantConversationPO;
import com.finlab.assistant.infra.AssistantMessageMapper;
import com.finlab.assistant.infra.AssistantMessagePO;
import com.finlab.common.BusinessException;
import com.finlab.common.CurrentContext;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** {@link AssistantAuditService} 实现：租户隔离的只读查询 + 按会话 token 聚合。 */
@Service
public class AssistantAuditServiceImpl implements AssistantAuditService {

    private static final int MAX_LIMIT = 500;

    private final AssistantConversationMapper convMapper;
    private final AssistantMessageMapper msgMapper;

    public AssistantAuditServiceImpl(AssistantConversationMapper convMapper, AssistantMessageMapper msgMapper) {
        this.convMapper = convMapper;
        this.msgMapper = msgMapper;
    }

    @Override
    public List<ConversationSummaryView> listConversations(Long userId, int limit) {
        Long tenantId = CurrentContext.tenantId();
        int capped = Math.max(1, Math.min(limit, MAX_LIMIT));
        List<AssistantConversationPO> convs = convMapper.selectList(Wrappers.<AssistantConversationPO>lambdaQuery()
                .eq(AssistantConversationPO::getTenantId, tenantId)
                .eq(userId != null, AssistantConversationPO::getUserId, userId)
                .orderByDesc(AssistantConversationPO::getId)
                .last("limit " + capped));
        if (convs.isEmpty()) return List.of();

        List<Long> ids = convs.stream().map(AssistantConversationPO::getId).toList();
        Map<Long, long[]> agg = new java.util.HashMap<>();   // convId -> [count, prompt, completion]
        for (Map<String, Object> row : msgMapper.aggregateByConversation(tenantId, ids)) {
            long cid = asLong(row.get("conversationId"));
            agg.put(cid, new long[]{asLong(row.get("messageCount")),
                    asLong(row.get("promptTokens")), asLong(row.get("completionTokens"))});
        }

        List<ConversationSummaryView> out = new ArrayList<>(convs.size());
        for (AssistantConversationPO c : convs) {
            long[] a = agg.getOrDefault(c.getId(), new long[]{0, 0, 0});
            out.add(new ConversationSummaryView(c.getId(), c.getUserId(), c.getRole(), c.getTitle(),
                    c.getStudentTaskId(), c.getModeAtAsk(), (int) a[0], a[1], a[2], c.getCreatedAt()));
        }
        return out;
    }

    @Override
    public List<AssistantMessageView> messages(Long conversationId) {
        Long tenantId = CurrentContext.tenantId();
        AssistantConversationPO conv = convMapper.selectById(conversationId);
        if (conv == null || !tenantId.equals(conv.getTenantId())) {
            throw new BusinessException("ASSISTANT_CONVERSATION_NOT_FOUND", "会话不存在或无权访问：" + conversationId);
        }
        return msgMapper.selectList(Wrappers.<AssistantMessagePO>lambdaQuery()
                        .eq(AssistantMessagePO::getConversationId, conversationId)
                        .orderByAsc(AssistantMessagePO::getId)).stream()
                .map(m -> new AssistantMessageView(m.getId(), m.getSender(), m.getContent(), m.getModel(),
                        nz(m.getPromptTokens()), nz(m.getCompletionTokens()), m.getGroundingRefs(),
                        m.getStatus(), m.getErrorCode(), m.getCreatedAt()))
                .toList();
    }

    @Override
    public AssistantUsageView tenantUsage() {
        Map<String, Object> r = msgMapper.tenantUsage(CurrentContext.tenantId());
        if (r == null) return new AssistantUsageView(0, 0, 0, 0, 0);
        return new AssistantUsageView(asLong(r.get("messageCount")), asLong(r.get("promptTokens")),
                asLong(r.get("completionTokens")), asLong(r.get("failedCount")), asLong(r.get("deniedCount")));
    }

    private static long asLong(Object v) {
        return v instanceof Number n ? n.longValue() : 0L;
    }

    private static int nz(Integer v) {
        return v == null ? 0 : v;
    }
}
