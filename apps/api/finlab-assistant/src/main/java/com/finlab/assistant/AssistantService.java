package com.finlab.assistant;

import com.finlab.assistant.dto.AssistantReplyView;

import java.util.function.Consumer;

/** BizClaw 智能助教：一轮问答（裁决 → 工具取数 → 回复 → 落库），全程旁路不阻塞主流程。 */
public interface AssistantService {

    /**
     * 提问。
     * @param conversationId 续聊的会话 id；null=新建会话
     * @param studentTaskId  作答上下文 id；null=纯概念问答。会按当前登录学生校验归属（越权取不到）
     * @param question       用户问题
     * @param idempotencyKey 幂等键（防双击/重试重复调 LLM 烧 token），落在 ASSISTANT 行
     */
    AssistantReplyView ask(Long conversationId, Long studentTaskId, String question, String idempotencyKey);

    /**
     * 流式提问（SSE）：裁决/工具/落库/幂等与 {@link #ask} 完全一致，仅最终答文本增量经 {@code onDelta} 逐段推出。
     * 返回值为整轮结果视图（供 SSE 收尾的 done 事件带回 conversationId/留痕/token/status）。
     */
    AssistantReplyView askStream(Long conversationId, Long studentTaskId, String question, String idempotencyKey,
                                 Consumer<String> onDelta);
}
