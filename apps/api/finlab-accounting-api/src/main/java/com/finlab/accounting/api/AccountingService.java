package com.finlab.accounting.api;

import com.finlab.accounting.api.dto.VoucherDto;

/** 核算引擎对外契约：外围域只依赖本接口，不得依赖 accounting-core。 */
public interface AccountingService {
    /** 记账（过账）。实现必须先校验借贷平衡，不平拒绝。 */
    Long postVoucher(VoucherDto voucher);
}
