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
 * OpenAI 兼容 Chat Completions 适配器（provider=openai 时启用）——覆盖国产模型（DashScope/DeepSeek/Kimi 等
 * 均提供 OpenAI 兼容端点），内网/合规部署只需改 base-url。映射中性 SPI ↔ POST {base-url}{chat-path}：
 * <ul>
 *   <li>header: <code>Authorization: Bearer {key}</code>；body: model/max_tokens/messages/tools。</li>
 *   <li>function-calling：assistant 的 tool_calls[{id,function{name,arguments(JSON 串)}}] + 配对 role=tool 消息。</li>
 *   <li>密钥走环境变量（红线）：<code>finlab.assistant.openai.api-key</code>。模型 id 取 {@link LlmRequest#model()}。</li>
 * </ul>
 * agentic loop 在 {@code AssistantConversationEngine}，本适配器只表达"一回合"（ADR-008）。
 * 流式 chatStream 暂用默认（上游真 SSE 待里程碑 D 真 key 联调；端点/前端打字机已就绪）。
 *
 * <p>S10d 起由 {@link LlmClientFactory} 按租户 active 模型现建；base-url/key/chat-path 由构造入参注入。
 * 构建/解析（{@link #buildBody}/{@link #parseTurn}）为静态纯方法，可不打网络单测。
 */
public class OpenAiCompatLlmClient implements LlmClient {

    private final RestClient http;
    private final String apiKey;
    private final String chatPath;
    private final ObjectMapper json;

    public OpenAiCompatLlmClient(String baseUrl, String apiKey, String chatPath, ObjectMapper json) {
        this.http = RestClient.builder().baseUrl(baseUrl).build();
        this.apiKey = apiKey;
        this.chatPath = chatPath;
        this.json = json;
    }

    @Override
    public LlmTurn chat(LlmRequest req) {
        try {
            String body = json.writeValueAsString(buildBody(req, json));
            JsonNode resp = http.post().uri(chatPath)
                    .header("Authorization", "Bearer " + apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            return parseTurn(resp);
        } catch (Exception e) {
            // 交给上层引擎/服务按旁路处理（落 FAILED + ASSISTANT_UNAVAILABLE）
            throw new BusinessException("ASSISTANT_LLM_ERROR", "OpenAI 兼容模型调用失败：" + e.getMessage());
        }
    }

    /** 构建 chat/completions 请求体。包私有可见以便单测。 */
    static ObjectNode buildBody(LlmRequest req, ObjectMapper json) {
        try {
            ObjectNode body = json.createObjectNode();
            body.put("model", req.model());
            body.put("max_tokens", req.maxTokens());

            ArrayNode msgs = body.putArray("messages");
            if (req.systemPrompt() != null) {
                ObjectNode sys = msgs.addObject();
                sys.put("role", "system");
                sys.put("content", req.systemPrompt());
            }
            for (LlmMessage m : req.messages()) {
                switch (m.role()) {
                    case USER -> {
                        ObjectNode um = msgs.addObject();
                        um.put("role", "user");
                        um.put("content", m.content() == null ? "" : m.content());
                    }
                    case TOOL -> {
                        ObjectNode tm = msgs.addObject();
                        tm.put("role", "tool");
                        tm.put("tool_call_id", m.toolCallId());
                        tm.put("content", m.content() == null ? "" : m.content());
                    }
                    case ASSISTANT -> {
                        ObjectNode am = msgs.addObject();
                        am.put("role", "assistant");
                        // content 可空（仅工具调用回合）；OpenAI 允许 content=null 配 tool_calls
                        if (m.content() != null && !m.content().isBlank()) {
                            am.put("content", m.content());
                        } else {
                            am.putNull("content");
                        }
                        if (m.toolCalls() != null && !m.toolCalls().isEmpty()) {
                            ArrayNode tcs = am.putArray("tool_calls");
                            for (LlmToolCall call : m.toolCalls()) {
                                ObjectNode tc = tcs.addObject();
                                tc.put("id", call.id());
                                tc.put("type", "function");
                                ObjectNode fn = tc.putObject("function");
                                fn.put("name", call.toolName());
                                fn.put("arguments", call.argumentsJson() == null ? "{}" : call.argumentsJson());
                            }
                        }
                    }
                }
            }

            if (req.tools() != null && !req.tools().isEmpty()) {
                ArrayNode tools = body.putArray("tools");
                for (LlmToolSpec spec : req.tools()) {
                    ObjectNode t = tools.addObject();
                    t.put("type", "function");
                    ObjectNode fn = t.putObject("function");
                    fn.put("name", spec.name());
                    fn.put("description", spec.description());
                    fn.set("parameters", spec.jsonSchema() == null || spec.jsonSchema().isBlank()
                            ? json.createObjectNode() : json.readTree(spec.jsonSchema()));
                }
            }
            return body;
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new BusinessException("ASSISTANT_LLM_ERROR", "构建请求体失败：" + e.getMessage());
        }
    }

    /** 解析 chat/completions 响应为一回合。包私有可见以便单测。 */
    static LlmTurn parseTurn(JsonNode resp) {
        JsonNode message = resp.path("choices").path(0).path("message");
        List<LlmToolCall> calls = new ArrayList<>();
        JsonNode toolCalls = message.path("tool_calls");
        if (toolCalls.isArray()) {
            for (JsonNode tc : toolCalls) {
                JsonNode fn = tc.path("function");
                calls.add(new LlmToolCall(tc.path("id").asText(), fn.path("name").asText(),
                        fn.path("arguments").asText("{}")));
            }
        }
        int in = resp.path("usage").path("prompt_tokens").asInt(0);
        int out = resp.path("usage").path("completion_tokens").asInt(0);
        if (!calls.isEmpty()) return LlmTurn.callTools(calls, in, out);
        return LlmTurn.finalText(message.path("content").asText(""), in, out);
    }
}
