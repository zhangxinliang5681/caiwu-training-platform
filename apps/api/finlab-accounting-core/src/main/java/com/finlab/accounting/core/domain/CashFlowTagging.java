package com.finlab.accounting.core.domain;

import java.util.List;

/**
 * 现金流量项目强制标注规则（白盒）。
 *
 * <p>真实电算化口径：凡触及现金类科目（库存现金 1001 / 银行存款 1002）的分录，必须指定现金流量项目，
 * 否则现金流量表（直接法）无法据以归集——升级为记账过账前的硬校验，不平/未标注一律拒绝。
 *
 * <p>豁免：整张凭证全部分录均为现金类（如提现 借1001/贷1002、存现）属现金内部划转，不产生现金流量，
 * 不要求标注。
 *
 * <p>纯函数，不依赖 Spring/DB，可逐行审 + 单测（红线：涉钱/平衡规则确定性可审）。
 * 现金类科目定义与现金流量表（ReportingServiceImpl）保持一致：编码 1001 / 1002。
 */
public final class CashFlowTagging {

    /** 现金类科目编码（与现金流量表归集口径一致）。 */
    public static final List<String> CASH_CODES = List.of("1001", "1002");

    /** 一条分录的现金流量标注视角：科目编码 + 是否已标注现金流量项目。 */
    public record Entry(String accountCode, boolean hasCashFlowItem) {}

    public static boolean isCashAccount(String code) {
        return code != null && CASH_CODES.contains(code.trim());
    }

    /**
     * 返回违规分录的现金类科目编码（需标注却未标注）。空 = 通过。
     * 全现金分录（内部划转）整体豁免。
     */
    public static List<String> untaggedCashAccounts(List<Entry> entries) {
        if (entries == null || entries.isEmpty()) return List.of();
        boolean allCash = entries.stream().allMatch(e -> isCashAccount(e.accountCode()));
        if (allCash) return List.of();   // 现金内部划转豁免
        return entries.stream()
                .filter(e -> isCashAccount(e.accountCode()) && !e.hasCashFlowItem())
                .map(Entry::accountCode)
                .distinct()
                .toList();
    }

    private CashFlowTagging() {}
}
