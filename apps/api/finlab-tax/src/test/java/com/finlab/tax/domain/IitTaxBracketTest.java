package com.finlab.tax.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/** S7d 个税七级税率表边界单测（超额累进按上限含值定级）。 */
class IitTaxBracketTest {

    @Test
    void boundaryAtUpperGoesToLowerBracket() {
        assertEquals(IitTaxBracket.LEVEL_1, IitTaxBracket.of(new BigDecimal("3000")));   // 含 3000
        assertEquals(IitTaxBracket.LEVEL_2, IitTaxBracket.of(new BigDecimal("3000.01")));
        assertEquals(IitTaxBracket.LEVEL_2, IitTaxBracket.of(new BigDecimal("12000")));
        assertEquals(IitTaxBracket.LEVEL_3, IitTaxBracket.of(new BigDecimal("12000.01")));
        assertEquals(IitTaxBracket.LEVEL_7, IitTaxBracket.of(new BigDecimal("80000.01")));
    }

    @Test
    void rateAndQuickDeduction() {
        assertEquals(0, IitTaxBracket.LEVEL_3.rate().compareTo(new BigDecimal("0.20")));
        assertEquals(0, IitTaxBracket.LEVEL_3.quickDeduction().compareTo(new BigDecimal("1410")));
        assertEquals(0, IitTaxBracket.LEVEL_7.quickDeduction().compareTo(new BigDecimal("15160")));
    }

    @Test
    void zeroGoesToLevel1() {
        assertEquals(IitTaxBracket.LEVEL_1, IitTaxBracket.of(BigDecimal.ZERO));
    }
}
