package com.finlab.accounting.core;

import com.finlab.accounting.api.AuxiliaryService;
import com.finlab.accounting.core.infra.AuxiliaryItemMapper;
import com.finlab.accounting.core.infra.AuxiliaryItemPO;
import com.finlab.common.CurrentContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** 辅助核算项维护实现。 */
@Service
public class AuxiliaryServiceImpl implements AuxiliaryService {

    private final AuxiliaryItemMapper itemMapper;

    public AuxiliaryServiceImpl(AuxiliaryItemMapper itemMapper) {
        this.itemMapper = itemMapper;
    }

    @Override
    @Transactional
    public Long createItem(Long accountSetId, String auxType, String code, String name) {
        AuxiliaryItemPO po = new AuxiliaryItemPO();
        po.setTenantId(CurrentContext.tenantId());
        po.setAccountSetId(accountSetId);
        po.setAuxType(auxType);
        po.setCode(code);
        po.setName(name);
        po.setCreatedAt(LocalDateTime.now());
        itemMapper.insert(po);
        return po.getId();
    }
}
