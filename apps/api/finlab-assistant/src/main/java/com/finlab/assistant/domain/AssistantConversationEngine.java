package com.finlab.assistant.domain;

import com.finlab.assistant.spi.LlmClient;
import com.finlab.assistant.spi.LlmMessage;
import com.finlab.assistant.spi.LlmRequest;
import com.finlab.assistant.spi.LlmToolCall;
import com.finlab.assistant.spi.LlmToolSpec;
import com.finlab.assistant.spi.LlmTurn;
import com.finlab.common.BusinessException;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * 助教 agentic loop（纯 Java，白盒，可 Mock LLM 单测）：裁决放行 → 模型↔工具来回 → 最终答。
 *
 * <p>不依赖 Spring/DB；持久化与流式由上层 AssistantService/web 负责。本类只管编排与安全护栏：
 * <ul>
 *   <li>裁决拒绝 → 直接返回 denied，<b>绝不调 LLM</b>。</li>
 *   <li>模型只能调"本回合 tools 白名单"内的工具，越界抛 {@code ASSISTANT_TOOL_FORBIDDEN}（防御模型幻觉工具名）。</li>
 *   <li>工具来回有轮次上限，超限抛 {@code ASSISTANT_TOOL_LOOP_EXCEEDED}（防失控烧 token）。</li>
 * </ul>
 */
public final class AssistantConversationEngine {

    public static final String ERR_TOOL_FORBIDDEN = "ASSISTANT_TOOL_FORBIDDEN";
    public static final String ERR_LOOP_EXCEEDED = "ASSISTANT_TOOL_LOOP_EXCEEDED";

    private final LlmClient llm;
    private final int maxToolRounds;

    public AssistantConversationEngine(LlmClient llm, int maxToolRounds) {
        this.llm = llm;
        this.maxToolRounds = maxToolRounds;
    }

    /**
     * 跑一轮问答。
     * @param decision AssistantPolicy 裁决（拒绝则短路）
     * @param baseReq  基础请求；其 tools 必须由调用方按 decision 白名单构造（本引擎再做一次防御校验）
     * @param executor 工具执行器（注入 CurrentContext，保证本人账套只读）
     */
    public AssistantReply ask(AssistantDecision decision, LlmRequest baseReq, ToolExecutor executor) {
        return ask(decision, baseReq, executor, delta -> { });
    }

    /**
     * 流式版：最终答的文本增量经 {@code onDelta} 逐段推出（工具来回的中间回合不推文本）。
     * 工具编排/护栏/token 累计与非流式完全一致；仅最终回合改用 {@link LlmClient#chatStream}。
     */
    public AssistantReply ask(AssistantDecision decision, LlmRequest baseReq, ToolExecutor executor,
                              Consumer<String> onDelta) {
        if (!decision.allowed()) {
            return AssistantReply.denied(decision.denyReason());
        }
        List<LlmMessage> messages = new ArrayList<>(baseReq.messages());
        Set<String> grounding = new LinkedHashSet<>();
        int promptTokens = 0;
        int completionTokens = 0;

        for (int round = 0; round <= maxToolRounds; round++) {
            LlmTurn turn = llm.chatStream(baseReq.withMessages(messages), onDelta);
            promptTokens += turn.promptTokens();
            completionTokens += turn.completionTokens();

            if (!turn.wantsTools()) {
                return AssistantReply.ok(turn.text(), grounding, promptTokens, completionTokens);
            }
            // 保留"助手请求工具"回合（含 tool_use），再逐个回喂结果（tool_result 配对 toolCallId）——
            // 严格 tool-use 协议（Anthropic 等）要求这对结构存在。
            messages.add(LlmMessage.assistantToolCalls(turn.text(), turn.toolCalls()));
            for (LlmToolCall call : turn.toolCalls()) {
                if (!isWhitelisted(call.toolName(), baseReq.tools())) {
                    throw new BusinessException(ERR_TOOL_FORBIDDEN, "工具不在白名单：" + call.toolName());
                }
                String result = executor.execute(call);
                grounding.add(call.toolName());
                messages.add(LlmMessage.toolResult(call.id(), result));
            }
        }
        throw new BusinessException(ERR_LOOP_EXCEEDED, "工具调用轮次超过上限 " + maxToolRounds);
    }

    private static boolean isWhitelisted(String toolName, List<LlmToolSpec> tools) {
        return tools.stream().anyMatch(t -> t.name().equals(toolName));
    }
}
