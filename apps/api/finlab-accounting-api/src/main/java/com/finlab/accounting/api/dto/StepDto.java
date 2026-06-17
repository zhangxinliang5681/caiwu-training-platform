package com.finlab.accounting.api.dto;

import com.finlab.common.Money;

import java.math.BigDecimal;

/**
 * 分步法（逐步结转法）——单个生产步骤（工序/车间）（S6f）。按列表顺序逐步结转半成品。
 *
 * @param name 步骤名（工序/车间）
 * @param directMaterial 本步直接材料（一次投入，与上一步转入半成品同视为完工度 1 的成本层）
 * @param directLabor 本步直接人工
 * @param manufacturingOverhead 本步制造费用（已分配到本步的金额）
 * @param completedQuantity 本步完工（转出半成品/末步产成品）数量
 * @param wipQuantity 本步月末在产品数量
 * @param wipCompletionRate 在产品加工完工程度 0..1（加工层按此计；转入+材料层按 1 计）
 */
public record StepDto(String name, Money directMaterial, Money directLabor, Money manufacturingOverhead,
                      BigDecimal completedQuantity, BigDecimal wipQuantity, BigDecimal wipCompletionRate) {}
