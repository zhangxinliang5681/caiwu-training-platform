package com.finlab.grading.dto;

import com.finlab.common.Money;

/** 判分明细视图（逐科目）：错误定位呈现给学生/教师。 */
public record LineResultView(String accountCode, String accountName,
                             String expectedDirection, Money expectedClosing, Money actualClosing,
                             String status, int earnedPoints, int weight, String message) {}
