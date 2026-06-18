package com.finlab.accounting.core.domain;

import com.finlab.accounting.api.dto.WipValuationMethod;
import com.finlab.common.Money;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * S6a 成本核算实训白盒：品种法成本计算引擎（费用归集→制造费用分配→约当产量法完工在产品划分→产品成本计算单→结转）。
 *
 * <p>锚定算例（基本生产车间，甲乙两产品，分配标准=生产工时）：
 * <ul>
 *   <li>制造费用总额 40000；甲工时 6000、乙工时 4000 → 分配率 4 元/工时；甲分得 24000、乙分得 16000。</li>
 *   <li>甲：材料 60000 / 人工 18000 / 制造费用 24000 = 102000；完工 800、在产品 400（材料完工度 100%、加工完工度 50%）。
 *       材料约当 1200→单 50→完工 40000、在产品 20000；加工约当 1000→人工完工 14400/在产 3600、制费完工 19200/在产 4800。
 *       完工合计 73600、在产品合计 28400、单位成本 92。</li>
 *   <li>乙：材料 30000 / 人工 12000 / 制造费用 16000 = 58000；完工 580、不计在产品 → 完工 58000、单位成本 100。</li>
 *   <li>结转完工产品成本合计 73600+58000 = 131600（借 库存商品 / 贷 生产成本）。</li>
 * </ul>
 */
class CostAccountingTest {

    private CostAccounting.CostCase anchorCase() {
        var jia = new CostAccounting.CostProduct("甲",
                new BigDecimal("800"), new BigDecimal("400"),
                new BigDecimal("1.0"), new BigDecimal("0.5"),
                Money.of("60000"), Money.of("18000"), new BigDecimal("6000"));
        var yi = new CostAccounting.CostProduct("乙",
                new BigDecimal("580"), BigDecimal.ZERO,
                new BigDecimal("1.0"), new BigDecimal("0"),
                Money.of("30000"), Money.of("12000"), new BigDecimal("4000"));
        return new CostAccounting.CostCase(List.of(jia, yi), Money.of("40000"));
    }

    @Test
    void 品种法_制造费用分配_约当产量_完工在产品划分_结转() {
        CostAccounting.CostResult r = CostAccounting.compute(anchorCase());

        assertEquals(0, r.overheadRate().compareTo(new BigDecimal("4")), "制造费用分配率 4 元/工时");

        var jia = r.products().get(0);
        assertEquals(0, jia.allocatedOverhead().value().compareTo(new BigDecimal("24000")), "甲分得制造费用");
        assertEquals(0, jia.finishedTotal().value().compareTo(new BigDecimal("73600")), "甲完工产品成本");
        assertEquals(0, jia.wipTotal().value().compareTo(new BigDecimal("28400")), "甲月末在产品成本");
        assertEquals(0, jia.unitCost().value().compareTo(new BigDecimal("92")), "甲单位成本");

        var yi = r.products().get(1);
        assertEquals(0, yi.allocatedOverhead().value().compareTo(new BigDecimal("16000")), "乙分得制造费用");
        assertEquals(0, yi.finishedTotal().value().compareTo(new BigDecimal("58000")), "乙完工产品成本(不计在产品)");
        assertTrue(yi.wipTotal().isZero(), "乙无在产品");
        assertEquals(0, yi.unitCost().value().compareTo(new BigDecimal("100")), "乙单位成本");

        assertEquals(0, r.carryForwardAmount().value().compareTo(new BigDecimal("131600")), "完工产品成本结转合计");

        // 守恒：每产品 完工+在产品 = 生产费用合计；分配额合计 = 待分配制造费用
        assertEquals(0, jia.finishedTotal().add(jia.wipTotal()).value().compareTo(new BigDecimal("102000")));
        assertEquals(0, jia.allocatedOverhead().add(yi.allocatedOverhead()).value()
                .compareTo(new BigDecimal("40000")), "分配额合计=待分配额");
    }

    @Test
    void 制造费用分配_尾差倒挤_合计恒等于待分配额() {
        // 三产品工时 1/1/1，制造费用 100 → 33.33/33.33/33.34（末位倒挤），合计仍 100
        var p = new java.util.ArrayList<CostAccounting.CostProduct>();
        for (String n : List.of("A", "B", "C"))
            p.add(new CostAccounting.CostProduct(n, new BigDecimal("1"), BigDecimal.ZERO,
                    BigDecimal.ONE, BigDecimal.ZERO, Money.of("0"), Money.of("0"), new BigDecimal("1")));
        var r = CostAccounting.compute(new CostAccounting.CostCase(p, Money.of("100")));

        Money sum = r.products().stream().map(CostAccounting.ProductCostResult::allocatedOverhead)
                .reduce(Money.ZERO, Money::add);
        assertEquals(0, sum.value().compareTo(new BigDecimal("100")), "分配额合计严格等于 100（尾差倒挤）");
    }

    @Test
    void 校验_总工时为零但有制造费用_拒绝() {
        var bad = new CostAccounting.CostProduct("X", new BigDecimal("10"), BigDecimal.ZERO,
                BigDecimal.ONE, BigDecimal.ZERO, Money.of("100"), Money.of("0"), BigDecimal.ZERO);
        var c = new CostAccounting.CostCase(List.of(bad), Money.of("500"));
        assertThrows(IllegalArgumentException.class, () -> CostAccounting.compute(c));
    }

    // —— S6d 完工/在产品多方法（单产品 甲：材料60000/人工18000/制造费用24000=102000）——
    private CostAccounting.CostProduct jiaOnly() {
        return new CostAccounting.CostProduct("甲",
                new BigDecimal("800"), new BigDecimal("400"),
                new BigDecimal("1.0"), new BigDecimal("0.5"),
                Money.of("60000"), Money.of("18000"), new BigDecimal("1000"));
    }

    @Test
    void S6d_不计在产品_全计完工() {
        var c = new CostAccounting.CostCase(List.of(jiaOnly()), Money.of("24000"), WipValuationMethod.NOT_COUNT);
        var jia = CostAccounting.compute(c).products().get(0);
        assertEquals(0, jia.finishedTotal().value().compareTo(new BigDecimal("102000")));
        assertTrue(jia.wipTotal().isZero());
    }

    @Test
    void S6d_在产品按所耗原材料_仅材料分摊在产品() {
        var c = new CostAccounting.CostCase(List.of(jiaOnly()), Money.of("24000"), WipValuationMethod.MATERIAL_ONLY);
        var jia = CostAccounting.compute(c).products().get(0);
        // 材料按数量 800/1200：完工40000/在产20000；人工18000、制费24000 全计完工
        assertEquals(0, jia.wipTotal().value().compareTo(new BigDecimal("20000")), "在产品只含材料 20000");
        assertEquals(0, jia.finishedTotal().value().compareTo(new BigDecimal("82000")), "40000+18000+24000");
    }

    @Test
    void S6d_在产品按固定成本_完工等于合计减固定额() {
        var jia = new CostAccounting.CostProduct("甲",
                new BigDecimal("800"), new BigDecimal("400"),
                new BigDecimal("1.0"), new BigDecimal("0.5"),
                Money.of("60000"), Money.of("18000"), new BigDecimal("1000"), Money.of("30000"));
        var c = new CostAccounting.CostCase(List.of(jia), Money.of("24000"), WipValuationMethod.FIXED_WIP);
        var r = CostAccounting.compute(c).products().get(0);
        assertEquals(0, r.wipTotal().value().compareTo(new BigDecimal("30000")), "固定在产品成本");
        assertEquals(0, r.finishedTotal().value().compareTo(new BigDecimal("72000")), "102000-30000");
        // 守恒：各项 完工+在产 = 项目合计
        assertEquals(0, r.finishedTotal().add(r.wipTotal()).value().compareTo(new BigDecimal("102000")));
    }

    @Test
    void S6e_分批法_完工批次含期初累计_未完工批次全部留存转下期() {
        // 批次为成本对象：甲#001 完工(含期初在产 5000)、乙#002 未完工(本期+期初全部留存)
        var jia = new CostAccounting.CostProduct("批#001",
                new BigDecimal("100"), BigDecimal.ZERO, BigDecimal.ONE, BigDecimal.ZERO,
                Money.of("30000"), Money.of("10000"), new BigDecimal("6000"), Money.of(0), Money.of("5000"));
        var yi = new CostAccounting.CostProduct("批#002",
                BigDecimal.ZERO, new BigDecimal("50"), BigDecimal.ONE, new BigDecimal("0.5"),
                Money.of("8000"), Money.of("2000"), new BigDecimal("4000"), Money.of(0), Money.of("3000"));
        var r = CostAccounting.compute(new CostAccounting.CostCase(List.of(jia, yi), Money.of("10000")));

        var b1 = r.products().get(0);
        assertEquals(0, b1.finishedTotal().value().compareTo(new BigDecimal("51000")), "46000本期+5000期初");
        assertEquals(0, b1.unitCost().value().compareTo(new BigDecimal("510")));
        var b2 = r.products().get(1);
        assertTrue(b2.finishedTotal().isZero(), "未完工批次完工成本 0");
        assertEquals(0, b2.wipTotal().value().compareTo(new BigDecimal("17000")), "14000本期+3000期初全部留存");
        assertEquals(0, r.carryForwardAmount().value().compareTo(new BigDecimal("51000")), "仅完工批次结转");
    }

    // —— S6h 定额比例法（材料按定额材料、人工/制造费用按定额工时；定额比例 ≠ 约当产量，证明确为定额驱动）——
    @Test
    void S6h_定额比例法_材料按定额材料_加工按定额工时_守恒() {
        // 甲：材料60000/人工18000/制造费用24000=102000；完工800件
        // 定额材料 完工600/在产200(合计800)→材料 完工 60000×600/800=45000、在产15000
        // 定额工时 完工900/在产100(合计1000)→人工 18000×900/1000=16200/在产1800；制费 24000×900/1000=21600/在产2400
        var jia = CostAccounting.CostProduct.quota("甲",
                new BigDecimal("800"), new BigDecimal("200"),
                Money.of("60000"), Money.of("18000"), new BigDecimal("1"),
                new BigDecimal("600"), new BigDecimal("200"),
                new BigDecimal("900"), new BigDecimal("100"));
        var c = new CostAccounting.CostCase(List.of(jia), Money.of("24000"), WipValuationMethod.QUOTA_PROPORTION);
        var r = CostAccounting.compute(c).products().get(0);

        assertEquals(0, r.allocatedOverhead().value().compareTo(new BigDecimal("24000")), "甲分得制造费用");
        assertEquals(0, r.finishedTotal().value().compareTo(new BigDecimal("82800")), "完工 45000+16200+21600");
        assertEquals(0, r.wipTotal().value().compareTo(new BigDecimal("19200")), "在产 15000+1800+2400");
        assertEquals(0, r.unitCost().value().compareTo(new BigDecimal("103.5")), "82800/800");
        // 守恒：完工+在产=生产费用合计
        assertEquals(0, r.finishedTotal().add(r.wipTotal()).value().compareTo(new BigDecimal("102000")));
    }

    @Test
    void S6h_定额比例法_定额合计为零_全计完工() {
        var p = CostAccounting.CostProduct.quota("空定额",
                new BigDecimal("100"), BigDecimal.ZERO,
                Money.of("5000"), Money.of("3000"), new BigDecimal("1"),
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        var c = new CostAccounting.CostCase(List.of(p), Money.of("2000"), WipValuationMethod.QUOTA_PROPORTION);
        var r = CostAccounting.compute(c).products().get(0);
        assertEquals(0, r.finishedTotal().value().compareTo(new BigDecimal("10000")), "5000+3000+2000 全计完工");
        assertTrue(r.wipTotal().isZero(), "定额合计为零无在产品");
    }

    @Test
    void S6h_定额比例法_负定额拒绝() {
        var bad = CostAccounting.CostProduct.quota("X",
                new BigDecimal("10"), new BigDecimal("5"),
                Money.of("100"), Money.of("0"), new BigDecimal("1"),
                new BigDecimal("-1"), new BigDecimal("5"), new BigDecimal("8"), new BigDecimal("2"));
        var c = new CostAccounting.CostCase(List.of(bad), Money.of("0"), WipValuationMethod.QUOTA_PROPORTION);
        assertThrows(IllegalArgumentException.class, () -> CostAccounting.compute(c));
    }

    @Test
    void 校验_负金额拒绝() {
        var bad = new CostAccounting.CostProduct("X", new BigDecimal("10"), BigDecimal.ZERO,
                BigDecimal.ONE, BigDecimal.ZERO, new Money(new BigDecimal("-1")), Money.of("0"), new BigDecimal("5"));
        var c = new CostAccounting.CostCase(List.of(bad), Money.of("0"));
        assertThrows(IllegalArgumentException.class, () -> CostAccounting.compute(c));
    }
}
