package com.finlab.assistant.dto;

import java.math.BigDecimal;

/** AI 标准答案草稿的一行（建议值，教师校对后才保存生效）。direction=DEBIT/CREDIT。 */
public record StandardLineDraft(String accountCode, String accountName, String direction,
                                BigDecimal expectedClosing, int weight, String reason) {}
