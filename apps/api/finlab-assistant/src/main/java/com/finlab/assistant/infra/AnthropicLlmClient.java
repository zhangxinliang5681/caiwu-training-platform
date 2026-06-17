package com.finlab.assistant.infra;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.finlab.assistant.spi.LlmClient;
import com.finlab.assistant.spi.LlmMessage;
import com.finlab.assistant.spi.LlmRequest;
import com.finlab.assistant.spi.LlmToolCall;
import com.finlab.assistant.spi.LlmToolSpec;
import com.finlab.assistant.spi.LlmTurn;
import com.finlab.common.BusinessException;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;

/**
 * Anthropic Messages API 适配器（provider=anthropic 时启用）。映射中性 SPI ↔ /v1/messages：
 * <ul>
 *   <li>headers: x-api-key + anthropic-version；body: model/max_tokens/system/messages/tools。</li>
 *   <li>严格 tool-use：ASSISTANT 的 tool_use 块 + 配对的 user tool_result 块（连续 TOOL 合并为一条 user）。</li>
 *   <li>密钥走环境变量（红线）：<code>finlab.assistant.anthropic.api-key</code>。模型 id 取 {@link LlmRequest#model()}（如 claude-sonnet-4-6）。</li>
 * </ul>
 * agentic loop 在 {@code AssistantConversationEngine}，本适配器只表达"一回合"（ADR-008）。
 * 流式 chatStream 暂用默认非流式实现（上游真 token 级 SSE 待里程碑 D）。
 *
 * <p>S10d 起由 {@link LlmClientFactory} 按租户 active 模型现建（不再是 @ConditionalOnProperty 单例 bean），
 * 故 base-url/key/version 由构造入参注入。构建/解析（{@link #buildBody}/{@link #parseTurn}）为静态纯方法，可不打网络单测。
 */
public class AnthropicLlmClient implements LlmClient {

    private final RestClient http;
    private final String apiKey;
    private final String version;
    private final ObjectMapper json;

    public AnthropicLlmClient(String baseUrl, String apiKey, String version, ObjectMapper json) {
        this.http = RestClient.builder().baseUrl(baseUrl).build();
        this.apiKey = apiKey;
        this.version = version;
        this.json = json;
    }

    @Override
    public LlmTurn chat(LlmRequest req) {
        try {
            String body = json.writeValueAsString(buildBody(req, json));
            JsonNode resp = http.post().uri("/v1/messages")
                    .header("x-api-key", apiKey)
                    .header("anthropic-version", version)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            return parseTurn(resp);
        } catch (Exception e) {
            // 交给上层引擎/服务按旁路处理（落 FAILED + ASSISTANT_UNAVAILABLE）
            throw new BusinessException("ASSISTANT_LLM_ERROR", "Anthropic 调用失败：" + e.getMessage());
        }
    }

    /** 构建 /v1/messages 请求体。包私有可见以便单测。 */
    static ObjectNode buildBody(LlmRequest req, ObjectMapper json) {
        try {
            ObjectNode body = json.createObjectNode();
            body.put("model", req.model());
            body.put("max_tokens", req.maxTokens());
            if (req.systemPrompt() != null) body.put("system", req.systemPrompt());

            ArrayNode msgs = body.putArray("messages");
            List<LlmMessage> in = req.messages();
            int i = 0;
            while (i < in.size()) {
                LlmMessage m = in.get(i);
                switch (m.role()) {
                    case TOOL -> {
                        // 连续 TOOL 结果合并为一条 user（每个一个 tool_result 块）
                        ObjectNode um = msgs.addObject();
                        um.put("role", "user");
                        ArrayNode c = um.putArray("content");
                        while (i < in.size() && in.get(i).role() == LlmMessage.Role.TOOL) {
                            LlmMessage tm = in.get(i);
                            ObjectNode tr = c.addObject();
                            tr.put("type", "tool_result");
                            tr.put("tool_use_id", tm.toolCallId());
                            tr.put("content", tm.content() == null ? "" : tm.content());
                            i++;
                        }
                    }
                    case USER -> {
                        ObjectNode um = msgs.addObject();
                        um.put("role", "user");
                        um.putArray("content").addObject().put("type", "text")
                                .put("text", m.content() == null ? "" : m.content());
                        i++;
                    }
                    case ASSISTANT -> {
                        ObjectNode am = msgs.addObject();
                        am.put("role", "assistant");
                        ArrayNode c = am.putArray("content");
                        if (m.content() != null && !m.content().isBlank()) {
                            c.addObject().put("type", "text").put("text", m.content());
                        }
                        for (LlmToolCall call : m.toolCalls()) {
                            ObjectNode tu = c.addObject();
                            tu.put("type", "tool_use");
                            tu.put("id", call.id());
                            tu.put("name", call.toolName());
                            tu.set("input", call.argumentsJson() == null || call.argumentsJson().isBlank()
                                    ? json.createObjectNode() : json.readTree(call.argumentsJson()));
                        }
                        if (c.isEmpty()) c.addObject().put("type", "text").put("text", "");
                        i++;
                    }
                }
            }

            if (req.tools() != null && !req.tools().isEmpty()) {
                ArrayNode tools = body.putArray("tools");
                for (LlmToolSpec spec : req.tools()) {
                    ObjectNode t = tools.addObject();
                    t.put("name", spec.name());
                    t.put("description", spec.description());
                    t.set("input_schema", spec.jsonSchema() == null || spec.jsonSchema().isBlank()
                            ? json.createObjectNode() : json.readTree(spec.jsonSchema()));
                }
            }
            return body;
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new BusinessException("ASSISTANT_LLM_ERROR", "构建请求体失败：" + e.getMessage());
        }
    }

    /** 解析 /v1/messages 响应为一回合。包私有可见以便单测。 */
    static LlmTurn parseTurn(JsonNode resp) {
        List<LlmToolCall> calls = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        JsonNode content = resp.path("content");
        if (content.isArray()) {
            for (JsonNode block : content) {
                String type = block.path("type").asText();
                if ("text".equals(type)) {
                    text.append(block.path("text").asText());
                } else if ("tool_use".equals(type)) {
                    calls.add(new LlmToolCall(block.path("id").asText(), block.path("name").asText(),
                            block.path("input").toString()));
                }
            }
        }
        int in = resp.path("usage").path("input_tokens").asInt(0);
        int out = resp.path("usage").path("output_tokens").asInt(0);
        return calls.isEmpty() ? LlmTurn.finalText(text.toString(), in, out) : LlmTurn.callTools(calls, in, out);
    }
}
