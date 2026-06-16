package com.finlab.grading.domain;

import com.finlab.common.Money;

/**
 * 学生账套某科目的实际期末余额（取自科目余额表，正常方向上的金额；
 * 若学生做反方向，closing 为负，由判分引擎据正负识别"方向反"）。
 */
public record ActualBalance(String accountCode, Money closing) {}
