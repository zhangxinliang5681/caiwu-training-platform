package com.finlab.assistant.infra;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.finlab.assistant.spi.LlmMessage;
import com.finlab.assistant.spi.LlmRequest;
import com.finlab.assistant.spi.LlmToolCall;
import com.finlab.assistant.spi.LlmToolSpec;
import com.finlab.assistant.spi.LlmTurn;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Anthropic 映射纯单测（不打网络）：请求体构建（含 tool_use/tool_result 配对）+ 响应解析。 */
class AnthropicLlmClientTest {

    private final ObjectMapper json = new ObjectMapper();

    @Test
    void 构建请求体_含模型系统消息与工具() {
        var req = new LlmRequest("claude-sonnet-4-6", "你是助教",
                List.of(LlmMessage.user("我这题对吗？")),
                List.of(new LlmToolSpec("TRIAL_BALANCE", "科目余额表",
                        "{\"type\":\"object\",\"properties\":{}}")),
                1024);

        ObjectNode body = AnthropicLlmClient.buildBody(req, json);

        assertEquals("claude-sonnet-4-6", body.path("model").asText());
        assertEquals(1024, body.path("max_tokens").asInt());
        assertEquals("你是助教", body.path("system").asText());
        assertEquals("user", body.path("messages").get(0).path("role").asText());
        assertEquals("text", body.path("messages").get(0).path("content").get(0).path("type").asText());
        assertEquals("TRIAL_BALANCE", body.path("tools").get(0).path("name").asText());
        assertEquals("object", body.path("tools").get(0).path("input_schema").path("type").asText());
    }

    @Test
    void 工具回合_配对toolUse与toolResult() {
        var req = new LlmRequest("claude-sonnet-4-6", "sys",
                List.of(
                        LlmMessage.user("问题"),
                        LlmMessage.assistantToolCalls(null,
                                List.of(new LlmToolCall("tu_1", "TRIAL_BALANCE", "{}"))),
                        LlmMessage.toolResult("tu_1", "1001 库存现金 期末400")),
                List.of(), 1024);

        ObjectNode body = AnthropicLlmClient.buildBody(req, json);
        var msgs = body.path("messages");

        // [0]=user 问题, [1]=assistant tool_use, [2]=user tool_result
        assertEquals("assistant", msgs.get(1).path("role").asText());
        assertEquals("tool_use", msgs.get(1).path("content").get(0).path("type").asText());
        assertEquals("tu_1", msgs.get(1).path("content").get(0).path("id").asText());
        assertEquals("user", msgs.get(2).path("role").asText());
        assertEquals("tool_result", msgs.get(2).path("content").get(0).path("type").asText());
        assertEquals("tu_1", msgs.get(2).path("content").get(0).path("tool_use_id").asText());
    }

    @Test
    void 解析文本响应() throws Exception {
        JsonNode resp = json.readTree("""
                {"content":[{"type":"text","text":"结转损益就是…"}],
                 "stop_reason":"end_turn","usage":{"input_tokens":12,"output_tokens":20}}""");

        LlmTurn turn = AnthropicLlmClient.parseTurn(resp);

        assertFalse(turn.wantsTools());
        assertEquals("结转损益就是…", turn.text());
        assertEquals(12, turn.promptTokens());
        assertEquals(20, turn.completionTokens());
    }

    @Test
    void 解析工具调用响应() throws Exception {
        JsonNode resp = json.readTree("""
                {"content":[{"type":"tool_use","id":"tu_9","name":"TRIAL_BALANCE","input":{}}],
                 "stop_reason":"tool_use","usage":{"input_tokens":5,"output_tokens":3}}""");

        LlmTurn turn = AnthropicLlmClient.parseTurn(resp);

        assertTrue(turn.wantsTools());
        assertEquals(1, turn.toolCalls().size());
        assertEquals("tu_9", turn.toolCalls().get(0).id());
        assertEquals("TRIAL_BALANCE", turn.toolCalls().get(0).toolName());
    }
}
