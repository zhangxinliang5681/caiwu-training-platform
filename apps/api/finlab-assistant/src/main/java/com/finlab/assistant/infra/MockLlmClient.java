package com.finlab.assistant.infra;

import com.finlab.assistant.spi.LlmClient;
import com.finlab.assistant.spi.LlmMessage;
import com.finlab.assistant.spi.LlmRequest;
import com.finlab.assistant.spi.LlmToolSpec;
import com.finlab.assistant.spi.LlmTurn;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Consumer;

/**
 * 确定性 Mock LLM（无需 API Key 即可启动/联调/集成测试）。
 * 行为：本轮历史里已有工具结果(TOOL) → 给最终答；否则若有可用工具 → 调首个工具；无工具 → 直接概念回答。
 * S10d 起作为 {@link LlmClientFactory} 的 provider=mock 分支（始终是 bean）；真 provider 由工厂按租户 active 模型现建。
 */
@Component
public class MockLlmClient implements LlmClient {

    @Override
    public LlmTurn chat(LlmRequest req) {
        boolean hasToolResult = req.messages().stream().anyMatch(m -> m.role() == LlmMessage.Role.TOOL);
        List<LlmToolSpec> tools = req.tools();
        if (!hasToolResult && tools != null && !tools.isEmpty()) {
            var first = tools.get(0);
            // 首个工具若需参数（如 SUBSIDIARY_LEDGER），Mock 给个占位编码；TRIAL_BALANCE 等无参工具用 {}
            String args = first.jsonSchema() != null && first.jsonSchema().contains("accountCode")
                    ? "{\"accountCode\":\"1001\"}" : "{}";
            return LlmTurn.callTools(
                    List.of(new com.finlab.assistant.spi.LlmToolCall("mock-1", first.name(), args)), 5, 0);
        }
        String answer = hasToolResult
                ? "（助教模拟回复）已结合你的账目数据分析，如有疑问可继续追问。"
                : "（助教模拟回复）这是一个概念问题：" + lastUser(req);
        return LlmTurn.finalText(answer, 8, 12);
    }

    /**
     * 流式：最终答按定长切片逐段推出（让 SSE 端点真有多帧 delta、前端打字机有料）；
     * 需调工具的回合不推文本，退化为 {@link #chat}。真 provider 适配器以上游 SSE 覆盖（里程碑 D）。
     */
    @Override
    public LlmTurn chatStream(LlmRequest req, Consumer<String> onDelta) {
        LlmTurn turn = chat(req);
        if (!turn.wantsTools() && turn.text() != null) {
            String t = turn.text();
            for (int i = 0; i < t.length(); i += 8) {
                onDelta.accept(t.substring(i, Math.min(i + 8, t.length())));
            }
        }
        return turn;
    }

    private static String lastUser(LlmRequest req) {
        for (int i = req.messages().size() - 1; i >= 0; i--) {
            if (req.messages().get(i).role() == LlmMessage.Role.USER) return req.messages().get(i).content();
        }
        return "";
    }
}
