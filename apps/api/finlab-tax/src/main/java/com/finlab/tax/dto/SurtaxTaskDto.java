package com.finlab.tax.dto;

import com.finlab.common.Money;

import java.math.BigDecimal;

/**
 * 建附加税费申报题入参（手工录入轨）。
 * vatPaid 为计税依据（实际缴纳增值税额）；三档率为空取默认（城建 7% / 教育 3% / 地方教育 2%）。
 */
public record SurtaxTaskDto(String period, String title, String mode, Money vatPaid,
                            BigDecimal urbanRate, BigDecimal educationRate, BigDecimal localEducationRate) {}
