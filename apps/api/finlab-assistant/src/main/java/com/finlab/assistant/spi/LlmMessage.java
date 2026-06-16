package com.finlab.assistant.spi;

/** 对话消息（厂商无关）。TOOL=工具执行结果回喂给模型。 */
public record LlmMessage(Role role, String content) {
    public enum Role { USER, ASSISTANT, TOOL }
}
