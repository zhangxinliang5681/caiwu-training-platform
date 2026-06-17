package com.finlab.analysis.dto;

import com.finlab.common.Money;

/**
 * 建财务分析题入参（手工录入轨）：给定报表数据（资产负债表项 + 利润表项 + 发展能力对比项），引擎据此算标准比率。
 * 任一项为空按 0 处理；发展能力对比项（上期/期初）为空时对应增长率不算（向后兼容 S8a 三大类）。账上取数预填留 S8a-2 第二轨。
 */
public record FinancialAnalysisTaskDto(
        String period, String title, String mode,
        Money currentAssets, Money inventory, Money accountsReceivable, Money totalAssets,
        Money currentLiabilities, Money totalLiabilities, Money ownerEquity,
        Money revenue, Money operatingCost, Money netProfit,
        // 发展能力（S8a-2）：上期营业收入/上期净利润/期初资产总额/期初所有者权益
        Money priorRevenue, Money priorNetProfit, Money priorTotalAssets, Money priorOwnerEquity) {

    /** 向后兼容构造（S8a 三大类、无发展能力对比项）。 */
    public FinancialAnalysisTaskDto(String period, String title, String mode,
                                    Money currentAssets, Money inventory, Money accountsReceivable, Money totalAssets,
                                    Money currentLiabilities, Money totalLiabilities, Money ownerEquity,
                                    Money revenue, Money operatingCost, Money netProfit) {
        this(period, title, mode, currentAssets, inventory, accountsReceivable, totalAssets,
                currentLiabilities, totalLiabilities, ownerEquity, revenue, operatingCost, netProfit,
                null, null, null, null);
    }
}
