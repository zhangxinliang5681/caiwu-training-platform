package com.finlab.assistant.domain;

import java.util.Set;

/** 助教裁决结果：能否用 + 拒因码 + 可用工具白名单 + 生效提示档位。tools 不可变。 */
public record AssistantDecision(boolean allowed, String denyReason, Set<AssistantTool> tools, HintLevel hintLevel) {
    public boolean toolAllowed(AssistantTool t) { return tools.contains(t); }
}
