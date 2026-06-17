package com.finlab.accounting.core.domain;

import com.finlab.accounting.api.dto.AllocationBasis;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/** S6b 制造费用分配标准映射（纯函数，可单测）。 */
class AllocationBasisTest {

    private static final BigDecimal LH = new BigDecimal("6000"), MH = new BigDecimal("3000"),
            CQ = new BigDecimal("800"), WQ = new BigDecimal("400"),
            DL = new BigDecimal("18000"), DM = new BigDecimal("60000");

    @Test
    void 各标准取对应基数() {
        assertEquals(0, AllocationBasis.LABOR_HOURS.baseOf(LH, MH, CQ, WQ, DL, DM).compareTo(LH));
        assertEquals(0, AllocationBasis.MACHINE_HOURS.baseOf(LH, MH, CQ, WQ, DL, DM).compareTo(MH));
        assertEquals(0, AllocationBasis.OUTPUT.baseOf(LH, MH, CQ, WQ, DL, DM).compareTo(new BigDecimal("1200")), "产量=完工+在产");
        assertEquals(0, AllocationBasis.DIRECT_LABOR_COST.baseOf(LH, MH, CQ, WQ, DL, DM).compareTo(DL));
        assertEquals(0, AllocationBasis.DIRECT_MATERIAL_COST.baseOf(LH, MH, CQ, WQ, DL, DM).compareTo(DM));
    }

    @Test
    void null入参按零处理() {
        assertEquals(0, AllocationBasis.MACHINE_HOURS.baseOf(LH, null, CQ, WQ, DL, DM).compareTo(BigDecimal.ZERO));
    }

    @Test
    void 容错解析_空与非法回退生产工时() {
        assertEquals(AllocationBasis.LABOR_HOURS, AllocationBasis.of(null));
        assertEquals(AllocationBasis.LABOR_HOURS, AllocationBasis.of(""));
        assertEquals(AllocationBasis.LABOR_HOURS, AllocationBasis.of("NONSENSE"));
        assertEquals(AllocationBasis.MACHINE_HOURS, AllocationBasis.of("MACHINE_HOURS"));
    }
}
