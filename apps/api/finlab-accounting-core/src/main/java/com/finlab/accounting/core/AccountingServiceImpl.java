package com.finlab.accounting.core;

import com.finlab.accounting.api.AccountingService;
import com.finlab.accounting.api.dto.VoucherDto;
import com.finlab.accounting.core.domain.Voucher;
import com.finlab.common.BusinessException;
import org.springframework.stereotype.Service;

/** 核算引擎实现。记账前强制借贷平衡（红线）。 */
@Service
public class AccountingServiceImpl implements AccountingService {
    @Override
    public Long postVoucher(VoucherDto voucher) {
        Voucher v = new Voucher(voucher);
        if (!v.isBalanced()) {
            throw new BusinessException("VOUCHER_UNBALANCED", "借贷不平衡，拒绝过账");
        }
        // TODO S1: 持久化凭证 + 更新账簿余额（事务），发布 VoucherPostedEvent
        return 0L;
    }
}
