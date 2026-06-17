package com.finlab.assistant.infra;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlab.assistant.spi.LlmClient;
import com.finlab.assistant.spi.ResolvedModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 按 {@link ResolvedModel} 构建对应 provider 的 {@link LlmClient}（S10d 运行时路由的核心）。
 * 取代原"启动期 @ConditionalOnProperty 选唯一 bean"——现可按当前租户 active 模型动态切厂商。
 * anthropic-version / openai chat-path 取全局默认（@Value，可被部署覆盖）；密钥/base-url/模型来自 ResolvedModel。
 */
@Component
public class LlmClientFactory {

    private final MockLlmClient mock;
    private final ObjectMapper json;
    private final String anthropicVersion;
    private final String openAiChatPath;

    public LlmClientFactory(MockLlmClient mock, ObjectMapper json,
                            @Value("${finlab.assistant.anthropic.version:2023-06-01}") String anthropicVersion,
                            @Value("${finlab.assistant.openai.chat-path:/v1/chat/completions}") String openAiChatPath) {
        this.mock = mock;
        this.json = json;
        this.anthropicVersion = anthropicVersion;
        this.openAiChatPath = openAiChatPath;
    }

    /** mock→确定性桩；anthropic/openai→按 base-url+key 现建（轻量，不缓存密钥避免串号）。未知 provider 回退 mock。 */
    public LlmClient clientFor(ResolvedModel rm) {
        if (rm == null) return mock;
        return switch (rm.provider() == null ? "mock" : rm.provider()) {
            case "anthropic" -> new AnthropicLlmClient(orDefault(rm.baseUrl(), "https://api.anthropic.com"),
                    rm.apiKey() == null ? "" : rm.apiKey(), anthropicVersion, json);
            case "openai" -> new OpenAiCompatLlmClient(orDefault(rm.baseUrl(), "https://api.openai.com"),
                    rm.apiKey() == null ? "" : rm.apiKey(), openAiChatPath, json);
            default -> mock;
        };
    }

    private static String orDefault(String v, String def) {
        return v == null || v.isBlank() ? def : v;
    }
}
