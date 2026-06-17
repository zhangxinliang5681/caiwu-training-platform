package com.finlab.assistant.infra;

import com.finlab.assistant.spi.LlmMessage;
import com.finlab.assistant.spi.LlmRequest;
import com.finlab.assistant.spi.LlmTurn;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Mock 流式：最终答应分多帧 delta 推出，且拼接等于完整答（SSE 端点/打字机有真实增量）。 */
class MockLlmClientTest {

    private final MockLlmClient client = new MockLlmClient();

    @Test
    void 概念问答_流式分多帧且拼接等于完整文本() {
        var req = new LlmRequest("mock", "sys",
                List.of(LlmMessage.user("什么是借贷记账法？")), List.of(), 512);

        List<String> deltas = new ArrayList<>();
        LlmTurn turn = client.chatStream(req, deltas::add);

        assertFalse(turn.wantsTools());
        assertTrue(deltas.size() > 1, "较长答案应切成多帧：" + deltas.size());
        assertEquals(turn.text(), String.join("", deltas));
    }
}
