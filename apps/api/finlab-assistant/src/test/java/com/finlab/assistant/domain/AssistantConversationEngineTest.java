package com.finlab.assistant.domain;

import com.finlab.assistant.spi.LlmMessage;
import com.finlab.assistant.spi.LlmRequest;
import com.finlab.assistant.spi.LlmToolCall;
import com.finlab.assistant.spi.LlmToolSpec;
import com.finlab.assistant.spi.LlmTurn;
import com.finlab.common.BusinessException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** agentic loop 白盒单测：拒绝短路 / 直接答 / 工具来回回喂 / 越界工具拒绝 / 轮次上限。 */
class AssistantConversationEngineTest {

    private static final AssistantDecision ALLOW_WITH_TB =
            new AssistantDecision(true, null, java.util.Set.of(AssistantTool.TRIAL_BALANCE), HintLevel.STANDARD);

    private static LlmRequest reqWithTool() {
        return new LlmRequest("mock", "sys",
                List.of(LlmMessage.user("我这题对吗？")),
                List.of(new LlmToolSpec("TRIAL_BALANCE", "科目余额表", "{}")),
                512);
    }

    @Test
    void 裁决拒绝则短路不调LLM() {
        var llm = new ScriptedLlmClient(); // 空脚本：一旦被调用就抛异常
        var engine = new AssistantConversationEngine(llm, 3);
        var denied = new AssistantDecision(false, AssistantPolicy.DENY_EXAM_IN_PROGRESS,
                java.util.Set.of(), HintLevel.STANDARD);

        AssistantReply r = engine.ask(denied, reqWithTool(), call -> "不该被调用");

        assertFalse(r.allowed());
        assertEquals(AssistantPolicy.DENY_EXAM_IN_PROGRESS, r.denyReason());
        assertEquals(0, llm.callCount);
    }

    @Test
    void 无工具直接给最终答() {
        var llm = new ScriptedLlmClient(LlmTurn.finalText("结转损益就是把损益类科目转入本年利润。", 10, 20));
        var engine = new AssistantConversationEngine(llm, 3);

        AssistantReply r = engine.ask(ALLOW_WITH_TB, reqWithTool(), call -> fail("不应调工具"));

        assertTrue(r.allowed());
        assertEquals("结转损益就是把损益类科目转入本年利润。", r.text());
        assertTrue(r.groundingRefs().isEmpty());
        assertEquals(10, r.promptTokens());
        assertEquals(20, r.completionTokens());
        assertEquals(1, llm.callCount);
    }

    @Test
    void 工具来回_结果回喂后给最终答_并累计token与留痕() {
        var llm = new ScriptedLlmClient(
                LlmTurn.callTools(List.of(new LlmToolCall("c1", "TRIAL_BALANCE", "{}")), 5, 5),
                LlmTurn.finalText("你 1001 库存现金期末 400，方向对。", 8, 12));
        var engine = new AssistantConversationEngine(llm, 3);

        AssistantReply r = engine.ask(ALLOW_WITH_TB, reqWithTool(), call -> "{\"1001\":\"400 借\"}");

        assertTrue(r.allowed());
        assertEquals("你 1001 库存现金期末 400，方向对。", r.text());
        assertTrue(r.groundingRefs().contains("TRIAL_BALANCE"));   // 取数留痕
        assertEquals(13, r.promptTokens());                        // 5+8 累计
        assertEquals(17, r.completionTokens());                    // 5+12 累计
        assertEquals(2, llm.callCount);
        assertEquals(3, llm.lastMessageCount);                     // USER + 助手 tool_use 回合 + 回喂的 TOOL 结果
    }

    @Test
    void 流式_最终答文本增量经onDelta推出_且结果一致() {
        var llm = new ScriptedLlmClient(LlmTurn.finalText("借贷必相等，有借必有贷。", 4, 9));
        var engine = new AssistantConversationEngine(llm, 3);
        StringBuilder streamed = new StringBuilder();

        AssistantReply r = engine.ask(ALLOW_WITH_TB, reqWithTool(), call -> fail("不应调工具"),
                streamed::append);

        assertEquals("借贷必相等，有借必有贷。", r.text());
        assertEquals(r.text(), streamed.toString(), "流式增量拼接应等于最终答");
        assertEquals(9, r.completionTokens());
    }

    @Test
    void 模型调白名单外工具被拒() {
        var llm = new ScriptedLlmClient(
                LlmTurn.callTools(List.of(new LlmToolCall("c1", "STANDARD_ANSWER", "{}")), 5, 5));
        var engine = new AssistantConversationEngine(llm, 3);

        var ex = assertThrows(BusinessException.class,
                () -> engine.ask(ALLOW_WITH_TB, reqWithTool(), call -> "标准答案泄露"));
        assertEquals(AssistantConversationEngine.ERR_TOOL_FORBIDDEN, ex.getCode());
    }

    @Test
    void 工具轮次超上限抛错() {
        // maxRounds=1 → 允许 round0、round1 共两回合，若都要调工具则超限
        var llm = new ScriptedLlmClient(
                LlmTurn.callTools(List.of(new LlmToolCall("c1", "TRIAL_BALANCE", "{}")), 1, 1),
                LlmTurn.callTools(List.of(new LlmToolCall("c2", "TRIAL_BALANCE", "{}")), 1, 1));
        var engine = new AssistantConversationEngine(llm, 1);

        var ex = assertThrows(BusinessException.class,
                () -> engine.ask(ALLOW_WITH_TB, reqWithTool(), call -> "{}"));
        assertEquals(AssistantConversationEngine.ERR_LOOP_EXCEEDED, ex.getCode());
    }
}
