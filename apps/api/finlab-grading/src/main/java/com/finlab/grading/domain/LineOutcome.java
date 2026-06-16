package com.finlab.grading.domain;

import com.finlab.common.DebitCredit;
import com.finlab.common.Money;

/** 单科目判分明细（错误定位用）：期望 vs 实际、结论、得分。actualClosing 为 null 表示该科目无余额。 */
public record LineOutcome(String accountCode, String accountName,
                          DebitCredit expectedDirection, Money expectedClosing,
                          Money actualClosing, LineStatus status,
                          int earnedPoints, int weight, String message) {}
