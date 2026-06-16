package com.finlab.assistant.dto;

/**
 * 提问请求体。
 * @param conversationId 续聊会话 id；null=新建
 * @param studentTaskId  作答上下文 id；null=纯概念问答
 * @param question       用户问题
 */
public record AskMessageRequest(Long conversationId, Long studentTaskId, String question) {}
