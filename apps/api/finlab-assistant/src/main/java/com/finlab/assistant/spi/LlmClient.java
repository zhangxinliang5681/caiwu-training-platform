package com.finlab.assistant.spi;

import java.util.function.Consumer;

/**
 * 大模型客户端 SPI——双轨可切换的唯一接口（见 ADR-008）。
 * agentic loop（模型↔工具来回）由 {@code AssistantConversationEngine} 负责，本接口只表达"一次回合"，
 * 故各 provider 适配器保持极薄；密钥/baseUrl/模型映射在适配器内部，密钥走环境变量。
 */
public interface LlmClient {

    /** 一次模型回合：返回文本最终答 或 工具调用请求。 */
    LlmTurn chat(LlmRequest req);

    /**
     * 流式版（SSE）：最终答的文本增量经 {@code onDelta} 逐段推出；
     * 若该回合模型要调工具，仍在返回的 {@link LlmTurn} 里带回工具请求（此时通常不推文本）。
     * 默认实现退化为非流式（适配器可覆盖为真流式）。
     */
    default LlmTurn chatStream(LlmRequest req, Consumer<String> onDelta) {
        LlmTurn turn = chat(req);
        if (!turn.wantsTools() && turn.text() != null) onDelta.accept(turn.text());
        return turn;
    }
}
