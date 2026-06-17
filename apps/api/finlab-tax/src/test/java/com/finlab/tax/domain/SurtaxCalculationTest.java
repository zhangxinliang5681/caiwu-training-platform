package com.finlab.tax.domain;

import com.finlab.common.Money;
import com.finlab.tax.domain.SurtaxCalculation.SurtaxCase;
import com.finlab.tax.domain.SurtaxCalculation.SurtaxResult;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/** S7e 附加税费计税白盒单测：市区默认率、县镇率、入参校验。 */
class SurtaxCalculationTest {

    @Test
    void defaultUrbanRate_cityArea() {
        // 增值税 8000：城建 7%=560、教育 3%=240、地方教育 2%=160、合计 960
        SurtaxResult r = SurtaxCalculation.compute(new SurtaxCase(Money.of("8000"), null, null, null));
        assertEquals(Money.of("560"), r.urbanMaintenanceTax());
        assertEquals(Money.of("240"), r.educationSurcharge());
        assertEquals(Money.of("160"), r.localEducationSurcharge());
        assertEquals(Money.of("960"), r.totalSurtax());
    }

    @Test
    void countyRate5Percent() {
        // 县镇城建税率 5%
        SurtaxResult r = SurtaxCalculation.compute(new SurtaxCase(
                Money.of("10000"), new BigDecimal("0.05"), null, null));
        assertEquals(Money.of("500"), r.urbanMaintenanceTax());
        assertEquals(Money.of("300"), r.educationSurcharge());
        assertEquals(Money.of("200"), r.localEducationSurcharge());
        assertEquals(Money.of("1000"), r.totalSurtax());
    }

    @Test
    void zeroBase_zeroSurtax() {
        SurtaxResult r = SurtaxCalculation.compute(new SurtaxCase(Money.ZERO, null, null, null));
        assertEquals(Money.ZERO, r.totalSurtax());
    }

    @Test
    void rejectsInvalid() {
        assertThrows(IllegalArgumentException.class, () -> SurtaxCalculation.compute(null));
        assertThrows(IllegalArgumentException.class, () -> SurtaxCalculation.compute(new SurtaxCase(
                Money.of("-1"), null, null, null)));
        assertThrows(IllegalArgumentException.class, () -> SurtaxCalculation.compute(new SurtaxCase(
                Money.of("8000"), new BigDecimal("1.5"), null, null)));
    }
}
