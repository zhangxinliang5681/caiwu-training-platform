package com.finlab.grading.domain;

import com.finlab.common.DebitCredit;
import com.finlab.common.Money;

/**
 * 标准答案一行：某科目应有的期末余额（方向 + 金额）及该考点权重。
 * direction 为该科目余额的应在方向（与科目正常方向一致），expectedClosing 为正常方向上的余额。
 */
public record StandardLine(String accountCode, String accountName,
                           DebitCredit direction, Money expectedClosing, int weight) {}
