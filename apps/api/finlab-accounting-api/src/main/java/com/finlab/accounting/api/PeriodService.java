package com.finlab.accounting.api;

/** 期末处理：结转损益、结账、反结账。 */
public interface PeriodService {

    /** 结转损益：生成并过账结转凭证（收入/费用结平，差额入未分配利润），返回结转凭证 id。 */
    Long carryForwardProfit(Long accountSetId, String period);

    /** 结账：账套状态置 CLOSED，禁止再记账。 */
    void closePeriod(Long accountSetId, String period);

    /** 反结账：账套状态恢复 ACTIVE。 */
    void reopenPeriod(Long accountSetId, String period);
}
