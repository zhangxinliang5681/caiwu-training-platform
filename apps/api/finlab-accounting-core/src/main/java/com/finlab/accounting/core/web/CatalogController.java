package com.finlab.accounting.core.web;

import com.finlab.accounting.api.CatalogService;
import com.finlab.accounting.api.dto.CashFlowItemView;
import com.finlab.accounting.api.dto.CoaTemplateView;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 平台目录/字典 REST（管理端配置查看）。 */
@RestController
@RequestMapping("/api")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    /** 科目模板（industry 可选）。 */
    @GetMapping("/coa-templates")
    public List<CoaTemplateView> coaTemplates(@RequestParam(required = false) String industry) {
        return catalogService.coaTemplate(industry);
    }

    /** 现金流量项目字典。 */
    @GetMapping("/cash-flow-items")
    public List<CashFlowItemView> cashFlowItems() {
        return catalogService.cashFlowItems();
    }
}
