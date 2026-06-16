package com.finlab.assistant.domain;

/**
 * 助教裁决输入：谁在问 + 处于哪个任务上下文。
 *
 * <p>{@code trainingMode} / {@code studentTaskStatus} 用 String 对齐 training 存储口径
 * （mode = PRACTICE/EXAM；status = NOT_STARTED/IN_PROGRESS/SUBMITTED/GRADED），避免跨模块枚举耦合。
 * 纯概念问答（不在某道题上下文里）时二者为 {@code null}。
 */
public record AssistantContext(AskerRole role, String trainingMode, String studentTaskStatus, HintLevel hintLevel) {}
