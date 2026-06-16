package com.finlab.common;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/** 金额值对象：统一 BigDecimal、2 位小数、HALF_UP。红线：严禁 float/double 参与金额计算。JSON 读写为数字。 */
public final class Money {
    public static final Money ZERO = new Money(BigDecimal.ZERO);
    private final BigDecimal amount;

    @JsonCreator
    public Money(BigDecimal amount) {
        this.amount = Objects.requireNonNull(amount).setScale(2, RoundingMode.HALF_UP);
    }
    public static Money of(String v) { return new Money(new BigDecimal(v)); }
    public static Money of(long v) { return new Money(BigDecimal.valueOf(v)); }

    public Money add(Money o) { return new Money(this.amount.add(o.amount)); }
    public Money subtract(Money o) { return new Money(this.amount.subtract(o.amount)); }
    public Money negate() { return new Money(this.amount.negate()); }

    @JsonValue
    public BigDecimal value() { return amount; }
    public boolean isZero() { return amount.signum() == 0; }
    public boolean isNegative() { return amount.signum() < 0; }
    public int compareTo(Money o) { return this.amount.compareTo(o.amount); }
    public boolean equalsAmount(Money o) { return this.amount.compareTo(o.amount) == 0; }

    @Override public boolean equals(Object o) {
        return o instanceof Money m && amount.compareTo(m.amount) == 0;
    }
    @Override public int hashCode() { return amount.stripTrailingZeros().hashCode(); }
    @Override public String toString() { return amount.toPlainString(); }
}
