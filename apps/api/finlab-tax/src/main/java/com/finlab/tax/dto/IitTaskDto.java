package com.finlab.tax.dto;

import com.finlab.common.Money;

/**
 * 建个人所得税申报题入参（工资薪金所得，按月，手工录入轨）。
 * threshold 为空默认 5000（{@code IitCalculation.STANDARD_THRESHOLD}）；各项扣除缺省 0。
 */
public record IitTaskDto(String period, String title, String mode,
                         Money grossSalary, Money threshold, Money specialDeduction,
                         Money specialAdditionalDeduction, Money otherDeduction) {}
