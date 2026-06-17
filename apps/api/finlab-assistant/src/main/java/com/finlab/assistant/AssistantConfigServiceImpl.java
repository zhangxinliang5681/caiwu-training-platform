package com.finlab.assistant;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.assistant.dto.AssistantConfigUpdateRequest;
import com.finlab.assistant.dto.AssistantConfigView;
import com.finlab.assistant.infra.AssistantConfigMapper;
import com.finlab.assistant.infra.AssistantConfigPO;
import com.finlab.common.BusinessException;
import com.finlab.common.CurrentContext;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/** {@link AssistantConfigService} 实现：一租户一行，无行回退默认；管理员写入 upsert。 */
@Service
public class AssistantConfigServiceImpl implements AssistantConfigService {

    private final AssistantConfigMapper mapper;

    public AssistantConfigServiceImpl(AssistantConfigMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public AssistantConfigView get() {
        return toView(CurrentContext.tenantId(), find(CurrentContext.tenantId()));
    }

    @Override
    public AssistantConfigView update(AssistantConfigUpdateRequest req) {
        Long tenantId = CurrentContext.tenantId();
        String by = String.valueOf(CurrentContext.requireUserId());
        LocalDateTime now = LocalDateTime.now();
        AssistantConfigPO po = find(tenantId);
        if (po == null) {
            po = new AssistantConfigPO();
            po.setTenantId(tenantId);
            po.setEnabled(DEFAULT_ENABLED);
            po.setDailyMessageQuota(DEFAULT_DAILY_QUOTA);
            apply(po, req);
            po.setCreatedBy(by);
            po.setCreatedAt(now);
            po.setVersion(0L);
            mapper.insert(po);
        } else {
            apply(po, req);
            po.setUpdatedBy(by);
            po.setUpdatedAt(now);
            mapper.updateById(po);
        }
        return toView(tenantId, po);
    }

    @Override
    public boolean enabled(Long tenantId) {
        AssistantConfigPO po = find(tenantId);
        return po == null || po.getEnabled() == null ? DEFAULT_ENABLED : po.getEnabled();
    }

    @Override
    public int dailyMessageQuota(Long tenantId) {
        AssistantConfigPO po = find(tenantId);
        return po == null || po.getDailyMessageQuota() == null ? DEFAULT_DAILY_QUOTA : po.getDailyMessageQuota();
    }

    private AssistantConfigPO find(Long tenantId) {
        return mapper.selectOne(Wrappers.<AssistantConfigPO>lambdaQuery()
                .eq(AssistantConfigPO::getTenantId, tenantId));
    }

    private static void apply(AssistantConfigPO po, AssistantConfigUpdateRequest req) {
        if (req == null) return;
        if (req.enabled() != null) po.setEnabled(req.enabled());
        if (req.dailyMessageQuota() != null) {
            if (req.dailyMessageQuota() > 100000) {
                throw new BusinessException("ASSISTANT_CONFIG_INVALID", "每日额度过大");
            }
            po.setDailyMessageQuota(req.dailyMessageQuota());
        }
    }

    private static AssistantConfigView toView(Long tenantId, AssistantConfigPO po) {
        if (po == null) return new AssistantConfigView(tenantId, DEFAULT_ENABLED, DEFAULT_DAILY_QUOTA);
        return new AssistantConfigView(tenantId,
                po.getEnabled() == null ? DEFAULT_ENABLED : po.getEnabled(),
                po.getDailyMessageQuota() == null ? DEFAULT_DAILY_QUOTA : po.getDailyMessageQuota());
    }
}
