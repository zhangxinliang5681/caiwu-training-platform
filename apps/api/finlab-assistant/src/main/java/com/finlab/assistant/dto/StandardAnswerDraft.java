package com.finlab.assistant.dto;

import java.util.List;

/**
 * AI 标准答案草稿。lines=可解析出的建议行（教师可一键填入编辑表单）；note=AI 的说明/无法结构化时的原文。
 * 红线：草稿绝不直接生效，教师逐行确认后调 setStandard 才保存。
 */
public record StandardAnswerDraft(List<StandardLineDraft> lines, String note) {}
