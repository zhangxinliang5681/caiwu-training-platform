package com.finlab.accounting.core.domain;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 现金流量项目强制标注规则单测（白盒，纯函数）。 */
class CashFlowTaggingTest {

    private static CashFlowTagging.Entry e(String code, boolean tagged) {
        return new CashFlowTagging.Entry(code, tagged);
    }

    @Test
    void 现金类未标注_拒绝() {
        // 借 1002 银行存款（未标注）/ 贷 6001 收入 → 1002 违规
        List<String> bad = CashFlowTagging.untaggedCashAccounts(List.of(e("1002", false), e("6001", false)));
        assertEquals(List.of("1002"), bad);
    }

    @Test
    void 现金类已标注_通过() {
        List<String> bad = CashFlowTagging.untaggedCashAccounts(List.of(e("1002", true), e("6001", false)));
        assertTrue(bad.isEmpty());
    }

    @Test
    void 无现金类分录_通过() {
        // 借 1405 / 贷 2202，纯非现金，无需标注
        assertTrue(CashFlowTagging.untaggedCashAccounts(List.of(e("1405", false), e("2202", false))).isEmpty());
    }

    @Test
    void 现金内部划转全现金_豁免() {
        // 提现：借 1001 库存现金 / 贷 1002 银行存款，均现金类 → 内部划转豁免
        assertTrue(CashFlowTagging.untaggedCashAccounts(List.of(e("1001", false), e("1002", false))).isEmpty());
    }

    @Test
    void 多现金类未标注_全部列出去重() {
        List<String> bad = CashFlowTagging.untaggedCashAccounts(
                List.of(e("1001", false), e("1002", false), e("1001", false), e("6001", false)));
        assertEquals(List.of("1001", "1002"), bad);
    }

    @Test
    void isCashAccount判定() {
        assertTrue(CashFlowTagging.isCashAccount("1001"));
        assertTrue(CashFlowTagging.isCashAccount(" 1002 "));
        assertFalse(CashFlowTagging.isCashAccount("6001"));
        assertFalse(CashFlowTagging.isCashAccount(null));
    }
}
