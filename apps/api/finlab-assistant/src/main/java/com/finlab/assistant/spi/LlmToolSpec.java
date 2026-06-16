package com.finlab.assistant.spi;

/** 工具声明（厂商无关）：名称 + 说明 + 参数 JSON Schema。由 AssistantPolicy 白名单映射而来。 */
public record LlmToolSpec(String name, String description, String jsonSchema) {}
