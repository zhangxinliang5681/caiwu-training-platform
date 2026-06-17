package com.finlab.tax.domain;

import com.finlab.common.Money;

import java.math.BigDecimal;

/**
 * S7e 附加税费计税（城市维护建设税 + 教育费附加 + 地方教育附加，白盒，纯 Java）。
 *
 * <p>同一引擎双用：既算教师标准答案、又算判分基准（{@link SurtaxGrading}），零口径漂移。
 * 红线：涉税/计税确定性、可逐行审、AI 不参与；金额一律 {@link Money}(BigDecimal, 2 位 HALF_UP)。
 *
 * <p>计税链：以实际缴纳的增值税额为计税依据（S7e 手工录入，可承 S7a 增值税应纳税额）：
 * <pre>
 *   城市维护建设税 = 增值税额 × 城建税率（市区 7% / 县镇 5% / 其他 1%）
 *   教育费附加     = 增值税额 × 3%
 *   地方教育附加   = 增值税额 × 2%
 *   附加税费合计   = 上述三项之和
 * </pre>
 */
public final class SurtaxCalculation {
    private SurtaxCalculation() {}

    /** 城建税默认税率（市区 7%）。 */
    public static final BigDecimal DEFAULT_URBAN_RATE = new BigDecimal("0.07");
    /** 教育费附加 3%。 */
    public static final BigDecimal DEFAULT_EDUCATION_RATE = new BigDecimal("0.03");
    /** 地方教育附加 2%。 */
    public static final BigDecimal DEFAULT_LOCAL_EDUCATION_RATE = new BigDecimal("0.02");

    /** 计税输入：增值税额（计税依据）+ 三档附加率。 */
    public record SurtaxCase(Money vatPaid, BigDecimal urbanRate, BigDecimal educationRate, BigDecimal localEducationRate) {}

    /** 计税结果：计税依据 + 三档税率 + 城建税 / 教育费附加 / 地方教育附加 / 合计。 */
    public record SurtaxResult(Money vatPaid, BigDecimal urbanRate, BigDecimal educationRate, BigDecimal localEducationRate,
                              Money urbanMaintenanceTax, Money educationSurcharge, Money localEducationSurcharge, Money totalSurtax) {}

    public static SurtaxResult compute(SurtaxCase c) {
        if (c == null) throw new IllegalArgumentException("附加税费计税输入不能为空");
        Money base = c.vatPaid() == null ? Money.ZERO : c.vatPaid();
        if (base.isNegative()) throw new IllegalArgumentException("计税依据（增值税额）不能为负");
        BigDecimal urbanRate = c.urbanRate() == null ? DEFAULT_URBAN_RATE : c.urbanRate();
        BigDecimal eduRate = c.educationRate() == null ? DEFAULT_EDUCATION_RATE : c.educationRate();
        BigDecimal localRate = c.localEducationRate() == null ? DEFAULT_LOCAL_EDUCATION_RATE : c.localEducationRate();
        for (BigDecimal r : new BigDecimal[]{urbanRate, eduRate, localRate})
            if (r.signum() < 0 || r.compareTo(BigDecimal.ONE) > 0)
                throw new IllegalArgumentException("附加税费率应在 0~1 之间");

        Money urban = new Money(base.value().multiply(urbanRate));
        Money edu = new Money(base.value().multiply(eduRate));
        Money local = new Money(base.value().multiply(localRate));
        Money total = urban.add(edu).add(local);
        return new SurtaxResult(base, urbanRate, eduRate, localRate, urban, edu, local, total);
    }
}
