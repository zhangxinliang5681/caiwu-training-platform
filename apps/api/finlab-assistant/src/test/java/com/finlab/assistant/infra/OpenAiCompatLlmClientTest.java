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

/** OpenAI 兼容映射纯单测（不打网络）：请求体构建（system/tools/function tool_calls↔tool 配对）+ 响应解析。 */
class OpenAiCompatLlmClientTest {

    private final ObjectMapper json = new ObjectMapper();

    @Test
    void 构建请求体_含模型系统消息与function工具() {
        var req = new LlmRequest("deepseek-chat", "你是助教",
                List.of(LlmMessage.user("我这题对吗？")),
                List.of(new LlmToolSpec("TRIAL_BALANCE", "科目余额表",
                        "{\"type\":\"object\",\"properties\":{}}")),
                1024);

        ObjectNode body = OpenAiCompatLlmClient.buildBody(req, json);

        assertEquals("deepseek-chat", body.path("model").asText());
        assertEquals(1024, body.path("max_tokens").asInt());
        // messages[0]=system, [1]=user
        assertEquals("system", body.path("messages").get(0).path("role").asText());
        assertEquals("你是助教", body.path("messages").get(0).path("content").asText());
        assertEquals("user", body.path("messages").get(1).path("role").asText());
        assertEquals("我这题对吗？", body.path("messages").get(1).path("content").asText());
        // tools 是 {type:function, function:{name,description,parameters}}
        assertEquals("function", body.path("tools").get(0).path("type").asText());
        assertEquals("TRIAL_BALANCE", body.path("tools").get(0).path("function").path("name").asText());
        assertEquals("object", body.path("tools").get(0).path("function").path("parameters").path("type").asText());
    }

    @Test
    void 工具回合_assistant带toolCalls与role为tool的结果配对() {
        var req = new LlmRequest("kimi", null,
                List.of(
                        LlmMessage.user("问题"),
                        LlmMessage.assistantToolCalls(null,
                                List.of(new LlmToolCall("call_1", "TRIAL_BALANCE", "{\"accountCode\":\"1001\"}"))),
                        LlmMessage.toolResult("call_1", "1001 库存现金 期末400")),
                List.of(), 1024);

        ObjectNode body = OpenAiCompatLlmClient.buildBody(req, json);
        var msgs = body.path("messages");

        // 无 system → [0]=user, [1]=assistant(tool_calls), [2]=tool(result)
        assertEquals("assistant", msgs.get(1).path("role").asText());
        assertTrue(msgs.get(1).path("content").isNull(), "仅工具回合 content 应为 null");
        assertEquals("call_1", msgs.get(1).path("tool_calls").get(0).path("id").asText());
        assertEquals("function", msgs.get(1).path("tool_calls").get(0).path("type").asText());
        assertEquals("TRIAL_BALANCE", msgs.get(1).path("tool_calls").get(0).path("function").path("name").asText());
        assertEquals("{\"accountCode\":\"1001\"}",
                msgs.get(1).path("tool_calls").get(0).path("function").path("arguments").asText());
        assertEquals("tool", msgs.get(2).path("role").asText());
        assertEquals("call_1", msgs.get(2).path("tool_call_id").asText());
        assertEquals("1001 库存现金 期末400", msgs.get(2).path("content").asText());
    }

    @Test
    void 解析文本响应() throws Exception {
        JsonNode resp = json.readTree("""
                {"choices":[{"message":{"role":"assistant","content":"结转损益就是…"}}],
                 "usage":{"prompt_tokens":12,"completion_tokens":20}}""");

        LlmTurn turn = OpenAiCompatLlmClient.parseTurn(resp);

        assertFalse(turn.wantsTools());
        assertEquals("结转损益就是…", turn.text());
        assertEquals(12, turn.promptTokens());
        assertEquals(20, turn.completionTokens());
    }

    @Test
    void 解析工具调用响应() throws Exception {
        JsonNode resp = json.readTree("""
                {"choices":[{"message":{"role":"assistant","content":null,
                   "tool_calls":[{"id":"call_9","type":"function",
                     "function":{"name":"TRIAL_BALANCE","arguments":"{}"}}]}}],
                 "usage":{"prompt_tokens":5,"completion_tokens":3}}""");

        LlmTurn turn = OpenAiCompatLlmClient.parseTurn(resp);

        assertTrue(turn.wantsTools());
        assertEquals(1, turn.toolCalls().size());
        assertEquals("call_9", turn.toolCalls().get(0).id());
        assertEquals("TRIAL_BALANCE", turn.toolCalls().get(0).toolName());
        assertEquals("{}", turn.toolCalls().get(0).argumentsJson());
    }
}
