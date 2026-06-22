package com.finlab.accounting.api.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 分步法成本核算题（S6f 逐步结转法 + S6h 平行结转法）。
 *
 * @param period 会计期间 yyyy-MM
 * @param title 题目标题
 * @param mode 训练模式 PRACTICE/EXAM
 * @param steps 生产步骤（工序/车间）
 * @param method 结转法 {@code SEQUENTIAL}（逐步结转，缺省）/ {@code PARALLEL}（平行结转，各步不转半成品、平行汇总产成品份额）
 * @param finishedGoodsQuantity 本月最终完工产成品产量（仅平行结转法 PARALLEL 用，全步骤共用；逐步结转法忽略）
 */
public record StepTaskDto(String period, String title, String mode, List<StepDto> steps,
                          String method, BigDecimal finishedGoodsQuantity) {

    /** 向后兼容构造（S6f 逐步结转法旧调用）：结转法默认 SEQUENTIAL、产成品产量空。 */
    public StepTaskDto(String period, String title, String mode, List<StepDto> steps) {
        this(period, title, mode, steps, "SEQUENTIAL", null);
    }
}
