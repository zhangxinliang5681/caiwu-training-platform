package com.finlab.accounting.core.domain;

import com.finlab.common.Money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * S6c 辅助生产费用分配（白盒，纯 Java）：把辅助生产车间（供电/供水/机修…）归集的费用按四种方法分配给受益单位。
 *
 * <p>红线：涉钱分配确定性、可逐行审，金额 {@link Money}（BigDecimal HALF_UP），代数解联立用 BigDecimal 不碰 double。
 *
 * <p>四法：
 * <ul>
 *   <li><b>DIRECT 直接分配法</b>：不考虑辅助车间相互提供劳务，各辅助费用直接按"对外（非辅助）劳务量"比例分给基本受益单位。</li>
 *   <li><b>RECIPROCAL 交互分配法</b>：先按交互率(费用÷总劳务量)在所有受益方(含辅助)间交互分配，得交互后费用，再按对外劳务量分给基本受益单位。</li>
 *   <li><b>ALGEBRAIC 代数分配法</b>：解联立方程求各辅助劳务单位成本(含相互提供)，再按单位成本×对外劳务量分配。</li>
 *   <li><b>PLANNED 计划成本分配法</b>：按计划单价×实际耗用量分配，辅助车间实际费用与计划分出额之差为差异(转管理费用/基本生产)。</li>
 * </ul>
 */
public final class AuxiliaryAllocation {
    private AuxiliaryAllocation() {}

    private static final int SOLVE_SCALE = 12;  // 代数法解联立中间精度

    public enum Method { DIRECT, RECIPROCAL, ALGEBRAIC, PLANNED }

    /**
     * 辅助生产车间。
     * @param name 车间名（同时作为劳务名）
     * @param directCost 本月归集（待分配）费用
     * @param totalSupply 总供应劳务量（对辅助 + 对基本，全部）
     * @param plannedUnitPrice 计划单价（仅 PLANNED 用，其余可空）
     */
    public record AuxDept(String name, Money directCost, BigDecimal totalSupply, BigDecimal plannedUnitPrice) {}

    /**
     * 一道辅助生产费用分配题。
     * @param auxDepts 辅助生产车间集合（顺序即结果顺序）
     * @param basicConsumers 基本受益单位名集合（非辅助：基本生产车间/管理部门/产品…）
     * @param consumption 耗用矩阵：consumption.get(辅助名).get(受益方名)=该辅助供给该受益方的劳务量；受益方可为其它辅助或基本单位
     */
    public record Input(List<AuxDept> auxDepts, List<String> basicConsumers,
                        Map<String, Map<String, BigDecimal>> consumption) {}

    /** 单辅助车间分配结果：分给各基本受益单位的金额 + 差异（仅 PLANNED 非零）。 */
    public record Allocation(String auxName, Map<String, Money> toBasic, Money variance) {}

    /** 整题结果。totalToBasic=分给基本单位合计（守恒校验用）。 */
    public record Result(Method method, List<Allocation> allocations, Money totalToBasic) {}

    public static Result allocate(Input in, Method method) {
        validate(in, method);
        return switch (method) {
            case DIRECT -> direct(in);
            case RECIPROCAL -> reciprocal(in);
            case ALGEBRAIC -> algebraic(in);
            case PLANNED -> planned(in);
        };
    }

    // —— 直接分配法 ——
    private static Result direct(Input in) {
        List<Allocation> allocs = new ArrayList<>();
        Money grand = Money.ZERO;
        for (AuxDept a : in.auxDepts()) {
            Map<String, BigDecimal> supply = in.consumption().getOrDefault(a.name(), Map.of());
            BigDecimal basicQty = basicQtySum(in, supply);
            Map<String, Money> toBasic = allocateByQty(a.directCost(), supply, in.basicConsumers(), basicQty);
            allocs.add(new Allocation(a.name(), toBasic, Money.ZERO));
            grand = grand.add(sum(toBasic));
        }
        return new Result(Method.DIRECT, allocs, grand);
    }

    // —— 交互分配法 ——
    private static Result reciprocal(Input in) {
        // 交互率 = 费用 / 总供应量；交互后费用 = 原费用 + 分进来(其它辅助按交互率×供我量) − 分出去给其它辅助
        Map<String, BigDecimal> rate = new LinkedHashMap<>();
        for (AuxDept a : in.auxDepts())
            rate.put(a.name(), a.totalSupply().signum() == 0 ? BigDecimal.ZERO
                    : a.directCost().value().divide(a.totalSupply(), SOLVE_SCALE, RoundingMode.HALF_UP));

        Map<String, Money> postCost = new LinkedHashMap<>();
        for (AuxDept a : in.auxDepts()) {
            BigDecimal in0 = BigDecimal.ZERO, out0 = BigDecimal.ZERO;
            for (AuxDept b : in.auxDepts()) {
                if (b.name().equals(a.name())) continue;
                BigDecimal bToA = qty(in, b.name(), a.name());      // b 供给 a
                in0 = in0.add(rate.get(b.name()).multiply(bToA));
                BigDecimal aToB = qty(in, a.name(), b.name());      // a 供给 b
                out0 = out0.add(rate.get(a.name()).multiply(aToB));
            }
            postCost.put(a.name(), new Money(a.directCost().value().add(in0).subtract(out0)));
        }

        List<Allocation> allocs = new ArrayList<>();
        Money grand = Money.ZERO;
        for (AuxDept a : in.auxDepts()) {
            Map<String, BigDecimal> supply = in.consumption().getOrDefault(a.name(), Map.of());
            BigDecimal basicQty = basicQtySum(in, supply);
            Map<String, Money> toBasic = allocateByQty(postCost.get(a.name()), supply, in.basicConsumers(), basicQty);
            allocs.add(new Allocation(a.name(), toBasic, Money.ZERO));
            grand = grand.add(sum(toBasic));
        }
        return new Result(Method.RECIPROCAL, allocs, grand);
    }

    // —— 代数分配法 ——
    private static Result algebraic(Input in) {
        int n = in.auxDepts().size();
        // u_A*total_A − Σ_{B≠A} u_B*qty_{B->A} = directCost_A
        BigDecimal[][] m = new BigDecimal[n][n];
        BigDecimal[] b = new BigDecimal[n];
        for (int i = 0; i < n; i++) {
            AuxDept ai = in.auxDepts().get(i);
            b[i] = ai.directCost().value();
            for (int j = 0; j < n; j++) {
                AuxDept aj = in.auxDepts().get(j);
                if (i == j) m[i][j] = ai.totalSupply();
                else m[i][j] = qty(in, aj.name(), ai.name()).negate();  // aj 供给 ai
            }
        }
        BigDecimal[] u = gaussianSolve(m, b);
        Map<String, BigDecimal> unit = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) unit.put(in.auxDepts().get(i).name(), u[i]);

        List<Allocation> allocs = new ArrayList<>();
        Money grand = Money.ZERO;
        for (AuxDept a : in.auxDepts()) {
            Map<String, Money> toBasic = new LinkedHashMap<>();
            for (String c : in.basicConsumers()) {
                BigDecimal amt = unit.get(a.name()).multiply(qty(in, a.name(), c));
                toBasic.put(c, new Money(amt));
            }
            allocs.add(new Allocation(a.name(), toBasic, Money.ZERO));
            grand = grand.add(sum(toBasic));
        }
        return new Result(Method.ALGEBRAIC, allocs, grand);
    }

    // —— 计划成本分配法 ——
    private static Result planned(Input in) {
        List<Allocation> allocs = new ArrayList<>();
        Money grand = Money.ZERO;
        for (AuxDept a : in.auxDepts()) {
            BigDecimal price = a.plannedUnitPrice() == null ? BigDecimal.ZERO : a.plannedUnitPrice();
            Map<String, Money> toBasic = new LinkedHashMap<>();
            for (String c : in.basicConsumers())
                toBasic.put(c, new Money(price.multiply(qty(in, a.name(), c))));
            // 实际费用 = 归集 + 按计划转入(其它辅助按其计划单价×供我量)；已按计划分出 = 计划单价×总供应量；差异=实际−分出
            BigDecimal transferIn = BigDecimal.ZERO;
            for (AuxDept bd : in.auxDepts()) {
                if (bd.name().equals(a.name())) continue;
                BigDecimal bp = bd.plannedUnitPrice() == null ? BigDecimal.ZERO : bd.plannedUnitPrice();
                transferIn = transferIn.add(bp.multiply(qty(in, bd.name(), a.name())));
            }
            BigDecimal actual = a.directCost().value().add(transferIn);
            BigDecimal allocatedOut = price.multiply(a.totalSupply());
            Money variance = new Money(actual.subtract(allocatedOut));
            allocs.add(new Allocation(a.name(), toBasic, variance));
            grand = grand.add(sum(toBasic));
        }
        return new Result(Method.PLANNED, allocs, grand);
    }

    // —— 公共 ——

    /** 按劳务量比例把费用分给基本受益单位；末位受益单位倒挤尾差，保证 Σ=cost（basicQty=0 时全 0）。 */
    private static Map<String, Money> allocateByQty(Money cost, Map<String, BigDecimal> supply,
                                                    List<String> basics, BigDecimal basicQty) {
        Map<String, Money> out = new LinkedHashMap<>();
        if (basicQty.signum() == 0) { for (String c : basics) out.put(c, Money.ZERO); return out; }
        Money assigned = Money.ZERO;
        for (int i = 0; i < basics.size(); i++) {
            String c = basics.get(i);
            Money share;
            if (i == basics.size() - 1) {
                share = cost.subtract(assigned);
            } else {
                BigDecimal q = supply.getOrDefault(c, BigDecimal.ZERO);
                share = new Money(cost.value().multiply(q).divide(basicQty, 2, RoundingMode.HALF_UP));
                assigned = assigned.add(share);
            }
            out.put(c, share);
        }
        return out;
    }

    private static BigDecimal basicQtySum(Input in, Map<String, BigDecimal> supply) {
        BigDecimal s = BigDecimal.ZERO;
        for (String c : in.basicConsumers()) s = s.add(supply.getOrDefault(c, BigDecimal.ZERO));
        return s;
    }

    private static BigDecimal qty(Input in, String from, String to) {
        return in.consumption().getOrDefault(from, Map.of()).getOrDefault(to, BigDecimal.ZERO);
    }

    private static Money sum(Map<String, Money> m) {
        Money s = Money.ZERO;
        for (Money v : m.values()) s = s.add(v);
        return s;
    }

    /** BigDecimal 高斯消元解 n 元线性方程组 M·x=b（部分主元）。 */
    private static BigDecimal[] gaussianSolve(BigDecimal[][] m, BigDecimal[] b) {
        int n = b.length;
        for (int col = 0; col < n; col++) {
            int piv = col;
            for (int r = col + 1; r < n; r++)
                if (m[r][col].abs().compareTo(m[piv][col].abs()) > 0) piv = r;
            if (m[piv][col].signum() == 0) throw new IllegalArgumentException("辅助生产耗用矩阵奇异，无法代数求解");
            BigDecimal[] tmp = m[col]; m[col] = m[piv]; m[piv] = tmp;
            BigDecimal tb = b[col]; b[col] = b[piv]; b[piv] = tb;
            for (int r = 0; r < n; r++) {
                if (r == col) continue;
                BigDecimal f = m[r][col].divide(m[col][col], SOLVE_SCALE, RoundingMode.HALF_UP);
                for (int c = col; c < n; c++)
                    m[r][c] = m[r][c].subtract(f.multiply(m[col][c]));
                b[r] = b[r].subtract(f.multiply(b[col]));
            }
        }
        BigDecimal[] x = new BigDecimal[n];
        for (int i = 0; i < n; i++) x[i] = b[i].divide(m[i][i], SOLVE_SCALE, RoundingMode.HALF_UP);
        return x;
    }

    private static void validate(Input in, Method method) {
        if (in == null || in.auxDepts() == null || in.auxDepts().isEmpty())
            throw new IllegalArgumentException("至少需要一个辅助生产车间");
        if (in.basicConsumers() == null || in.basicConsumers().isEmpty())
            throw new IllegalArgumentException("至少需要一个基本受益单位");
        for (AuxDept a : in.auxDepts()) {
            if (a.directCost() == null || a.directCost().isNegative())
                throw new IllegalArgumentException("辅助车间归集费用不能为负：" + a.name());
            if (a.totalSupply() == null || a.totalSupply().signum() <= 0)
                throw new IllegalArgumentException("辅助车间总供应量须为正：" + a.name());
            if (method == Method.PLANNED && (a.plannedUnitPrice() == null || a.plannedUnitPrice().signum() < 0))
                throw new IllegalArgumentException("计划成本分配法须给正的计划单价：" + a.name());
        }
    }
}
