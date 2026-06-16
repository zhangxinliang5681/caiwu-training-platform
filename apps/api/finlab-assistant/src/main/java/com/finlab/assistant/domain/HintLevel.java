package com.finlab.assistant.domain;

/** 提示档位：教师发布任务时逐题设，影响练习模式 AI 的提示尺度（不改变工具白名单，仅供 PromptAssembler 控制详略）。 */
public enum HintLevel {
    /** 保守：只点方向、不给做法。 */
    CONSERVATIVE,
    /** 标准：默认档，适度引导。 */
    STANDARD,
    /** 详细：分步引导（仍不直接给本题答案数字）。 */
    DETAILED
}
