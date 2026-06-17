package com.finlab.accounting.api.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 辅助生产费用分配题（S6c）。
 *
 * @param period 会计期间 yyyy-MM
 * @param title 题目标题
 * @param method 分配方法 DIRECT/RECIPROCAL/ALGEBRAIC/PLANNED
 * @param mode 训练模式 PRACTICE/EXAM
 * @param depts 辅助生产车间集合
 * @param basicConsumers 基本受益单位名集合（非辅助：基本生产车间/管理部门/产品…）
 * @param consumption 耗用矩阵：consumption.get(辅助名).get(受益方名)=供给劳务量；受益方可为其它辅助或基本单位
 */
public record AuxTaskDto(String period, String title, String method, String mode,
                         List<AuxDeptDto> depts, List<String> basicConsumers,
                         Map<String, Map<String, BigDecimal>> consumption) {}
