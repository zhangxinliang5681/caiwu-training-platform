package com.finlab.accounting.api;

/** 辅助核算项（客户/部门/项目）维护。 */
public interface AuxiliaryService {
    /** 新建辅助核算项，返回 id。auxType：CUSTOMER/DEPARTMENT/PROJECT。 */
    Long createItem(Long accountSetId, String auxType, String code, String name);
}
