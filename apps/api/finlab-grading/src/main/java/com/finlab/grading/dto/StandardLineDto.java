package com.finlab.grading.dto;

import com.finlab.common.DebitCredit;
import com.finlab.common.Money;

/** 标准答案一行（入参）：某科目应有期末余额及考点权重。 */
public record StandardLineDto(String accountCode, String accountName,
                              DebitCredit direction, Money expectedClosing, int weight) {}
