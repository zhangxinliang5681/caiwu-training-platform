package com.finlab.assistant.domain;

import com.finlab.assistant.spi.LlmClient;
import com.finlab.assistant.spi.LlmRequest;
import com.finlab.assistant.spi.LlmTurn;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/** 脚本化测试替身：按预设序列逐回合返回 LlmTurn，并记录每回合收到的消息数（验证工具结果有回喂）。 */
final class ScriptedLlmClient implements LlmClient {

    private final Deque<LlmTurn> script;
    int callCount = 0;
    int lastMessageCount = 0;

    ScriptedLlmClient(LlmTurn... turns) {
        this.script = new ArrayDeque<>(List.of(turns));
    }

    @Override
    public LlmTurn chat(LlmRequest req) {
        callCount++;
        lastMessageCount = req.messages().size();
        if (script.isEmpty()) {
            throw new IllegalStateException("脚本已耗尽但引擎仍在请求第 " + callCount + " 回合");
        }
        return script.poll();
    }
}
