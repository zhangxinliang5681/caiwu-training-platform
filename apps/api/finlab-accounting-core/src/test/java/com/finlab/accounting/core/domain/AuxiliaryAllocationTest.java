package com.finlab.accounting.core.domain;

import com.finlab.common.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * S6c 辅助生产费用分配白盒：四法（直接/交互/代数/计划成本）。
 *
 * <p>算例：供电 P 归集 4000、总供 10000 度（供水 2000 / 基本车间 7000 / 管理 1000）；
 * 供水 W 归集 1080、总供 100 吨（供电 20 / 基本车间 72 / 管理 8）。基本受益单位=基本车间、管理。
 * 待分配合计 5080，最终应全部落到基本受益单位（计划成本法则为 分配额 + 差异 = 5080）。
 */
class AuxiliaryAllocationTest {

    private static final String P = "供电", W = "供水", BASIC = "基本车间", ADMIN = "管理";

    private AuxiliaryAllocation.Input input(BigDecimal pPrice, BigDecimal wPrice) {
        var depts = List.of(
                new AuxiliaryAllocation.AuxDept(P, Money.of("4000"), new BigDecimal("10000"), pPrice),
                new AuxiliaryAllocation.AuxDept(W, Money.of("1080"), new BigDecimal("100"), wPrice));
        Map<String, Map<String, BigDecimal>> cons = Map.of(
                P, Map.of(W, new BigDecimal("2000"), BASIC, new BigDecimal("7000"), ADMIN, new BigDecimal("1000")),
                W, Map.of(P, new BigDecimal("20"), BASIC, new BigDecimal("72"), ADMIN, new BigDecimal("8")));
        return new AuxiliaryAllocation.Input(depts, List.of(BASIC, ADMIN), cons);
    }

    private Money toBasic(AuxiliaryAllocation.Result r, String aux, String consumer) {
        return r.allocations().stream().filter(a -> a.auxName().equals(aux)).findFirst()
                .orElseThrow().toBasic().get(consumer);
    }

    @Test
    void 直接分配法_按对外劳务量_精确值与守恒() {
        var r = AuxiliaryAllocation.allocate(input(null, null), AuxiliaryAllocation.Method.DIRECT);
        // P：率 4000/8000=0.5 → 基本车间 3500、管理 500；W：率 1080/80=13.5 → 基本车间 972、管理 108
        assertEquals(0, toBasic(r, P, BASIC).value().compareTo(new BigDecimal("3500")));
        assertEquals(0, toBasic(r, W, BASIC).value().compareTo(new BigDecimal("972")));
        assertEquals(0, r.totalToBasic().value().compareTo(new BigDecimal("5080")), "全部费用落到基本受益单位");
    }

    @Test
    void 交互分配法_守恒于5080() {
        var r = AuxiliaryAllocation.allocate(input(null, null), AuxiliaryAllocation.Method.RECIPROCAL);
        assertEquals(0, r.totalToBasic().value().compareTo(new BigDecimal("5080")), "交互后费用全部对外分出");
    }

    @Test
    void 代数分配法_解联立后守恒() {
        var r = AuxiliaryAllocation.allocate(input(null, null), AuxiliaryAllocation.Method.ALGEBRAIC);
        assertTrue(r.totalToBasic().value().subtract(new BigDecimal("5080")).abs().compareTo(BigDecimal.ONE) < 0,
                "代数法对外分配合计应约等于 5080（容分位舍入）");
    }

    @Test
    void 计划成本分配法_按计划单价分配_差异勾稽() {
        // 计划单价 P=0.45/度、W=12/吨
        var r = AuxiliaryAllocation.allocate(input(new BigDecimal("0.45"), new BigDecimal("12")),
                AuxiliaryAllocation.Method.PLANNED);
        assertEquals(0, toBasic(r, P, BASIC).value().compareTo(new BigDecimal("3150")), "0.45×7000");
        assertEquals(0, r.totalToBasic().value().compareTo(new BigDecimal("4560")), "0.45×8000 + 12×80");
        Money variance = r.allocations().stream().map(AuxiliaryAllocation.Allocation::variance)
                .reduce(Money.ZERO, Money::add);
        assertEquals(0, variance.value().compareTo(new BigDecimal("520")), "P −260 + W 780");
        assertEquals(0, r.totalToBasic().add(variance).value().compareTo(new BigDecimal("5080")), "分配额+差异=归集合计");
    }

    @Test
    void 校验_总供应量非正拒绝() {
        var depts = List.of(new AuxiliaryAllocation.AuxDept(P, Money.of("4000"), BigDecimal.ZERO, null));
        var in = new AuxiliaryAllocation.Input(depts, List.of(BASIC), Map.of(P, Map.of(BASIC, BigDecimal.ONE)));
        assertThrows(IllegalArgumentException.class,
                () -> AuxiliaryAllocation.allocate(in, AuxiliaryAllocation.Method.DIRECT));
    }
}
