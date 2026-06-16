package com.finlab.iam;

import com.finlab.common.BusinessException;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** 不相容职务分离规则单测（白盒）。 */
class IncompatibleDutiesTest {

    @Test
    void 单岗位或空集恒相容() {
        assertDoesNotThrow(() -> IncompatibleDuties.validate(Set.of()));
        assertDoesNotThrow(() -> IncompatibleDuties.validate(EnumSet.of(Post.PREPARER)));
    }

    @Test
    void 出纳兼记账被拒() {
        var ex = assertThrows(BusinessException.class,
                () -> IncompatibleDuties.validate(EnumSet.of(Post.CASHIER, Post.BOOKKEEPER)));
        assertEquals("INCOMPATIBLE_DUTIES", ex.getCode());
    }

    @Test
    void 制单兼审核被拒() {
        assertThrows(BusinessException.class,
                () -> IncompatibleDuties.validate(EnumSet.of(Post.PREPARER, Post.AUDITOR)));
        assertTrue(IncompatibleDuties.conflicts(Post.PREPARER, Post.AUDITOR));
    }

    @Test
    void 相容岗位组合通过() {
        // 制单 + 记账 不互斥（同为执行类，未触红线对）
        assertDoesNotThrow(() -> IncompatibleDuties.validate(EnumSet.of(Post.PREPARER, Post.BOOKKEEPER)));
        assertFalse(IncompatibleDuties.conflicts(Post.PREPARER, Post.BOOKKEEPER));
    }

    @Test
    void 含多岗位时检出任一互斥对() {
        assertThrows(BusinessException.class,
                () -> IncompatibleDuties.validate(EnumSet.of(Post.PREPARER, Post.BOOKKEEPER, Post.CASHIER)));
    }
}
