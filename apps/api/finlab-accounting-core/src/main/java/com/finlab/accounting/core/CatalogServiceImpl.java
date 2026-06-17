package com.finlab.accounting.core;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.accounting.api.CatalogService;
import com.finlab.accounting.api.dto.CashFlowItemView;
import com.finlab.accounting.api.dto.CoaTemplateView;
import com.finlab.accounting.core.infra.CashFlowItemMapper;
import com.finlab.accounting.core.infra.CashFlowItemPO;
import com.finlab.accounting.core.infra.CoaTemplateAccountMapper;
import com.finlab.accounting.core.infra.CoaTemplateAccountPO;
import org.springframework.stereotype.Service;

import java.util.List;

/** 平台目录/字典查询实现。 */
@Service
public class CatalogServiceImpl implements CatalogService {

    private final CoaTemplateAccountMapper templateMapper;
    private final CashFlowItemMapper cashFlowItemMapper;

    public CatalogServiceImpl(CoaTemplateAccountMapper templateMapper, CashFlowItemMapper cashFlowItemMapper) {
        this.templateMapper = templateMapper;
        this.cashFlowItemMapper = cashFlowItemMapper;
    }

    @Override
    public List<CoaTemplateView> coaTemplate(String industry) {
        LambdaQueryWrapper<CoaTemplateAccountPO> q = Wrappers.<CoaTemplateAccountPO>lambdaQuery()
                .orderByAsc(CoaTemplateAccountPO::getCode);
        if (industry != null && !industry.isBlank()) {
            q.in(CoaTemplateAccountPO::getIndustry, List.of("COMMON", industry));
        }
        return templateMapper.selectList(q).stream()
                .map(t -> new CoaTemplateView(t.getIndustry(), t.getCode(), t.getName(),
                        t.getElement(), t.getDirection(), t.getAuxType()))
                .toList();
    }

    @Override
    public List<CashFlowItemView> cashFlowItems() {
        return cashFlowItemMapper.selectList(Wrappers.<CashFlowItemPO>lambdaQuery()
                        .orderByAsc(CashFlowItemPO::getCode)).stream()
                .map(c -> new CashFlowItemView(c.getId(), c.getCode(), c.getName(), c.getActivity()))
                .toList();
    }
}
