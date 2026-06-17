package com.finlab.assistant.infra;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Mapper
public interface AssistantMessageMapper extends BaseMapper<AssistantMessagePO> {

    /** S10c 配额：统计某学生自 {@code since} 起「已应答」(ASSISTANT/OK) 消息数。 */
    @Select("SELECT COUNT(*) FROM assistant_message m JOIN assistant_conversation c ON m.conversation_id = c.id "
            + "WHERE m.tenant_id = #{tenantId} AND c.user_id = #{userId} "
            + "AND m.sender = 'ASSISTANT' AND m.status = 'OK' AND m.created_at >= #{since}")
    long countAnsweredSince(@Param("tenantId") Long tenantId, @Param("userId") Long userId,
                            @Param("since") LocalDateTime since);

    /** S10c 审计：按会话聚合消息数与 token 合计（仅 OK 计入 token）。 */
    @Select("<script>SELECT conversation_id AS conversationId, COUNT(*) AS messageCount, "
            + "COALESCE(SUM(CASE WHEN status='OK' THEN prompt_tokens ELSE 0 END),0) AS promptTokens, "
            + "COALESCE(SUM(CASE WHEN status='OK' THEN completion_tokens ELSE 0 END),0) AS completionTokens "
            + "FROM assistant_message WHERE tenant_id=#{tenantId} AND conversation_id IN "
            + "<foreach collection='convIds' item='cid' open='(' separator=',' close=')'>#{cid}</foreach> "
            + "GROUP BY conversation_id</script>")
    List<Map<String, Object>> aggregateByConversation(@Param("tenantId") Long tenantId,
                                                       @Param("convIds") List<Long> convIds);

    /** S10c 审计：租户级 token/消息总量（仅 OK 计入 token）。 */
    @Select("SELECT COUNT(*) AS messageCount, "
            + "COALESCE(SUM(CASE WHEN status='OK' THEN prompt_tokens ELSE 0 END),0) AS promptTokens, "
            + "COALESCE(SUM(CASE WHEN status='OK' THEN completion_tokens ELSE 0 END),0) AS completionTokens, "
            + "COALESCE(SUM(CASE WHEN status='FAILED' THEN 1 ELSE 0 END),0) AS failedCount, "
            + "COALESCE(SUM(CASE WHEN status='DENIED' THEN 1 ELSE 0 END),0) AS deniedCount "
            + "FROM assistant_message WHERE tenant_id = #{tenantId}")
    Map<String, Object> tenantUsage(@Param("tenantId") Long tenantId);
}
