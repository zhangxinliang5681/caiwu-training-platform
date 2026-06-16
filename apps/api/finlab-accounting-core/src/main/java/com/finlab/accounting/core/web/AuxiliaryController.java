package com.finlab.accounting.core.web;

import com.finlab.accounting.api.AuxiliaryService;
import com.finlab.accounting.api.dto.CreateAuxiliaryItemRequest;
import com.finlab.accounting.api.dto.IdResponse;
import org.springframework.web.bind.annotation.*;

/** 辅助核算项 REST 接口。 */
@RestController
@RequestMapping("/api/account-sets/{setId}/auxiliary-items")
public class AuxiliaryController {

    private final AuxiliaryService auxiliaryService;

    public AuxiliaryController(AuxiliaryService auxiliaryService) {
        this.auxiliaryService = auxiliaryService;
    }

    /** 新建辅助核算项（客户/部门/项目）。 */
    @PostMapping
    public IdResponse create(@PathVariable Long setId, @RequestBody CreateAuxiliaryItemRequest req) {
        return new IdResponse(auxiliaryService.createItem(setId, req.auxType(), req.code(), req.name()));
    }
}
