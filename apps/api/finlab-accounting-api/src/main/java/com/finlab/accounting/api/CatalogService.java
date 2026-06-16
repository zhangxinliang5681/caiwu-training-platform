package com.finlab.accounting.api;

import com.finlab.accounting.api.dto.CashFlowItemView;
import com.finlab.accounting.api.dto.CoaTemplateView;

import java.util.List;

/** 平台目录/字典查询（管理端配置查看）。 */
public interface CatalogService {
    /** 科目模板：industry 为空返回全部，否则返回 COMMON + 指定行业。 */
    List<CoaTemplateView> coaTemplate(String industry);

    /** 现金流量项目字典。 */
    List<CashFlowItemView> cashFlowItems();
}
