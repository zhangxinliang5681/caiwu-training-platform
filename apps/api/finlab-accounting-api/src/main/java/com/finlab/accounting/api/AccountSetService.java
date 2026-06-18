package com.finlab.accounting.api;

import com.finlab.accounting.api.dto.AccountSetView;
import com.finlab.accounting.api.dto.AccountView;
import com.finlab.common.DebitCredit;
import com.finlab.common.Money;

import java.util.List;

/** 建账与期初：选行业建账（复制科目模板）→ 录期初余额 → 期初试算平衡 → 激活账套。 */
public interface AccountSetService {

    /** 建账：复制 COMMON + 指定行业 的科目模板到新账套，状态 BUILDING。 */
    Long createAccountSet(Long studentId, Long caseId, String industry, String period);

    /** 账套列表（管理端）。 */
    List<AccountSetView> listAccountSets();

    /** 账套内科目列表（F7 科目参照）。 */
    List<AccountView> listAccounts(Long accountSetId);

    /** 录入/更新某科目的期初余额。 */
    void setOpeningBalance(Long accountSetId, String accountCode, DebitCredit direction, Money amount);

    /** 期初试算平衡：Σ借方期初 == Σ贷方期初。 */
    boolean isOpeningBalanced(Long accountSetId);

    /** 激活账套：期初须平衡，按期初余额初始化科目余额，状态置 ACTIVE。 */
    void activate(Long accountSetId);

    /**
     * 锁定账套（状态置 LOCKED）：考核任务提交判分后由 training 调用冻结该账套，
     * 之后 {@code postVoucher} 一律拒绝（防交卷后看判分结论再改凭证刷分）。幂等：已 LOCKED 直接返回。
     * 防作弊白盒红线（S9b，ADR-020）。
     */
    void lock(Long accountSetId);
}
