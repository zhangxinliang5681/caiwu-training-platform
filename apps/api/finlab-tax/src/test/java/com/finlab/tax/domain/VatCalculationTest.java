package com.finlab.tax.domain;

import com.finlab.common.Money;
import com.finlab.tax.domain.VatCalculation.InputLine;
import com.finlab.tax.domain.VatCalculation.SalesLine;
import com.finlab.tax.domain.VatCalculation.TaxpayerType;
import com.finlab.tax.domain.VatCalculation.VatCase;
import com.finlab.tax.domain.VatCalculation.VatResult;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** S7a 增值税计税白盒单测：一般纳税人销项-进项-留抵主链、留抵分支、小规模简易征收、入参校验。 */
class VatCalculationTest {

    private static SalesLine sale(String excl, String rate) {
        return new SalesLine(Money.of(excl), new BigDecimal(rate));
    }

    @Test
    void general_outputMinusInputMinusPriorCredit() {
        VatResult r = VatCalculation.compute(new VatCase(TaxpayerType.GENERAL,
                List.of(sale("100000", "0.13"), sale("50000", "0.09")),   // 13000 + 4500 = 17500
                List.of(new InputLine(Money.of("8000")), new InputLine(Money.of("2000"))), // 10000
                Money.of("1500")));                                        // 上期留抵
        assertEquals(Money.of("17500"), r.outputVat());
        assertEquals(Money.of("10000"), r.inputVat());
        assertEquals(Money.of("150000"), r.salesTotal());
        // 17500 - 10000 - 1500 = 6000 应纳，无留抵
        assertEquals(Money.of("6000"), r.taxPayable());
        assertEquals(Money.ZERO, r.endingCredit());
    }

    @Test
    void general_inputExceedsOutput_carriesEndingCredit() {
        VatResult r = VatCalculation.compute(new VatCase(TaxpayerType.GENERAL,
                List.of(sale("10000", "0.13")),     // 销项 1300
                List.of(new InputLine(Money.of("5000"))), // 进项 5000
                Money.ZERO));
        // 1300 - 5000 = -3700 → 应纳 0、期末留抵 3700
        assertEquals(Money.of("1300"), r.outputVat());
        assertEquals(Money.ZERO, r.taxPayable());
        assertEquals(Money.of("3700"), r.endingCredit());
    }

    @Test
    void general_perLineRoundingToCent() {
        VatResult r = VatCalculation.compute(new VatCase(TaxpayerType.GENERAL,
                List.of(sale("99999", "0.13")),     // 12999.87
                List.of(), Money.ZERO));
        assertEquals(Money.of("12999.87"), r.outputVat());
        assertEquals(Money.of("12999.87"), r.taxPayable());
    }

    @Test
    void smallScale_leviedNoInputDeduction() {
        VatResult r = VatCalculation.compute(new VatCase(TaxpayerType.SMALL_SCALE,
                List.of(sale("100000", "0.03"), sale("50000", "0.01")),  // 3000 + 500 = 3500
                List.of(new InputLine(Money.of("9999"))),  // 小规模不抵扣，忽略
                Money.of("8888")));                         // 小规模无留抵，忽略
        assertEquals(Money.of("150000"), r.salesTotal());
        assertEquals(Money.of("3500"), r.taxPayable());
        assertEquals(Money.ZERO, r.outputVat());
        assertEquals(Money.ZERO, r.inputVat());
        assertEquals(Money.ZERO, r.endingCredit());
    }

    @Test
    void rejectsNegativeAndNullInputs() {
        assertThrows(IllegalArgumentException.class, () -> VatCalculation.compute(null));
        assertThrows(IllegalArgumentException.class, () -> VatCalculation.compute(new VatCase(
                TaxpayerType.GENERAL, List.of(sale("-1", "0.13")), List.of(), Money.ZERO)));
        assertThrows(IllegalArgumentException.class, () -> VatCalculation.compute(new VatCase(
                TaxpayerType.GENERAL, List.of(),
                List.of(new InputLine(Money.of("-5"))), Money.ZERO)));
    }
}
