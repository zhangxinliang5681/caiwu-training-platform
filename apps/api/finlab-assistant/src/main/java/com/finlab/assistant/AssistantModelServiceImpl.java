package com.finlab.assistant;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.finlab.assistant.dto.AssistantModelRequest;
import com.finlab.assistant.dto.AssistantModelView;
import com.finlab.assistant.infra.AesGcmCipher;
import com.finlab.assistant.infra.AssistantModelMapper;
import com.finlab.assistant.infra.AssistantModelPO;
import com.finlab.assistant.spi.ResolvedModel;
import com.finlab.common.BusinessException;
import com.finlab.common.CurrentContext;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

/** {@link AssistantModelService} 实现：密钥 AES-GCM 加密入库 + 掩码回显 + 租户级 active 路由（S10d）。 */
@Service
public class AssistantModelServiceImpl implements AssistantModelService {

    private static final Set<String> PROVIDERS = Set.of("mock", "anthropic", "openai");

    private final AssistantModelMapper mapper;
    private final AesGcmCipher cipher;
    private final ResolvedModel defaultModel;

    public AssistantModelServiceImpl(
            AssistantModelMapper mapper, AesGcmCipher cipher,
            @Value("${finlab.assistant.provider:mock}") String defProvider,
            @Value("${finlab.assistant.model:mock}") String defModel,
            @Value("${finlab.assistant.anthropic.base-url:https://api.anthropic.com}") String anthropicBaseUrl,
            @Value("${finlab.assistant.anthropic.api-key:}") String anthropicKey,
            @Value("${finlab.assistant.openai.base-url:https://api.openai.com}") String openaiBaseUrl,
            @Value("${finlab.assistant.openai.api-key:}") String openaiKey) {
        this.mapper = mapper;
        this.cipher = cipher;
        this.defaultModel = switch (defProvider) {
            case "anthropic" -> new ResolvedModel("anthropic", defModel, anthropicBaseUrl, emptyToNull(anthropicKey));
            case "openai" -> new ResolvedModel("openai", defModel, openaiBaseUrl, emptyToNull(openaiKey));
            default -> new ResolvedModel("mock", defModel, null, null);
        };
    }

    @Override
    public List<AssistantModelView> list() {
        return mapper.selectList(activeTenantQuery())
                .stream().map(this::toView).toList();
    }

    @Override
    public AssistantModelView create(AssistantModelRequest req) {
        validate(req, true);
        Long tenantId = CurrentContext.tenantId();
        String by = String.valueOf(CurrentContext.requireUserId());
        LocalDateTime now = LocalDateTime.now();
        boolean active = Boolean.TRUE.equals(req.active());
        if (active) deactivateAll(tenantId);

        AssistantModelPO po = new AssistantModelPO();
        po.setTenantId(tenantId);
        po.setLabel(req.label());
        po.setProvider(req.provider());
        po.setModelId(req.modelId());
        po.setBaseUrl(blankToNull(req.baseUrl()));
        po.setApiKeyCipher(cipher.encrypt(blankToNull(req.apiKey())));
        po.setIsActive(active);
        po.setCreatedBy(by);
        po.setCreatedAt(now);
        po.setVersion(0L);
        mapper.insert(po);
        return toView(po);
    }

    @Override
    public AssistantModelView update(Long id, AssistantModelRequest req) {
        validate(req, false);
        AssistantModelPO po = require(id);
        if (req.label() != null) po.setLabel(req.label());
        if (req.provider() != null) po.setProvider(req.provider());
        if (req.modelId() != null) po.setModelId(req.modelId());
        if (req.baseUrl() != null) po.setBaseUrl(blankToNull(req.baseUrl()));
        // apiKey 留空=保持原密钥不变；填了才重新加密覆盖
        if (req.apiKey() != null && !req.apiKey().isBlank()) {
            po.setApiKeyCipher(cipher.encrypt(req.apiKey()));
        }
        boolean activate = Boolean.TRUE.equals(req.active());
        if (activate) deactivateAll(po.getTenantId());
        po.setIsActive(activate);
        po.setUpdatedBy(String.valueOf(CurrentContext.requireUserId()));
        po.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(po);
        return toView(po);
    }

    @Override
    public void delete(Long id) {
        AssistantModelPO po = require(id);
        po.setIsActive(false);
        po.setDeletedAt(LocalDateTime.now());
        po.setUpdatedBy(String.valueOf(CurrentContext.requireUserId()));
        mapper.updateById(po);
    }

    @Override
    public AssistantModelView activate(Long id) {
        AssistantModelPO po = require(id);
        deactivateAll(po.getTenantId());
        po.setIsActive(true);
        po.setUpdatedBy(String.valueOf(CurrentContext.requireUserId()));
        po.setUpdatedAt(LocalDateTime.now());
        mapper.updateById(po);
        return toView(po);
    }

    @Override
    public ResolvedModel resolveActive(Long tenantId) {
        AssistantModelPO po = mapper.selectOne(Wrappers.<AssistantModelPO>lambdaQuery()
                .eq(AssistantModelPO::getTenantId, tenantId)
                .eq(AssistantModelPO::getIsActive, true)
                .isNull(AssistantModelPO::getDeletedAt)
                .last("limit 1"));
        if (po == null) return defaultModel;
        return new ResolvedModel(po.getProvider(), po.getModelId(), po.getBaseUrl(),
                cipher.decrypt(po.getApiKeyCipher()));
    }

    // —— 内部 ——

    private void deactivateAll(Long tenantId) {
        mapper.update(null, Wrappers.<AssistantModelPO>lambdaUpdate()
                .eq(AssistantModelPO::getTenantId, tenantId)
                .eq(AssistantModelPO::getIsActive, true)
                .set(AssistantModelPO::getIsActive, false));
    }

    private AssistantModelPO require(Long id) {
        AssistantModelPO po = mapper.selectById(id);
        if (po == null || po.getDeletedAt() != null
                || !CurrentContext.tenantId().equals(po.getTenantId())) {
            throw new BusinessException("ASSISTANT_MODEL_NOT_FOUND", "模型配置不存在或无权访问：" + id);
        }
        return po;
    }

    private com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<AssistantModelPO> activeTenantQuery() {
        return Wrappers.<AssistantModelPO>lambdaQuery()
                .eq(AssistantModelPO::getTenantId, CurrentContext.tenantId())
                .isNull(AssistantModelPO::getDeletedAt)
                .orderByDesc(AssistantModelPO::getIsActive)
                .orderByDesc(AssistantModelPO::getId);
    }

    private static void validate(AssistantModelRequest req, boolean create) {
        if (create) {
            if (req.provider() == null || !PROVIDERS.contains(req.provider())) {
                throw new BusinessException("ASSISTANT_MODEL_INVALID", "provider 必须为 mock/anthropic/openai");
            }
            if (req.modelId() == null || req.modelId().isBlank()) {
                throw new BusinessException("ASSISTANT_MODEL_INVALID", "模型 id 不能为空");
            }
        } else if (req.provider() != null && !PROVIDERS.contains(req.provider())) {
            throw new BusinessException("ASSISTANT_MODEL_INVALID", "provider 必须为 mock/anthropic/openai");
        }
    }

    private AssistantModelView toView(AssistantModelPO po) {
        boolean keyConfigured = po.getApiKeyCipher() != null && !po.getApiKeyCipher().isEmpty();
        // 掩码不解密真值——尾 4 位用密文尾 4 位占位即可（永不回显明文）
        String masked = keyConfigured ? "••••（已配置）" : "未配置";
        return new AssistantModelView(po.getId(), po.getLabel(), po.getProvider(), po.getModelId(),
                po.getBaseUrl(), Boolean.TRUE.equals(po.getIsActive()), keyConfigured, masked,
                po.getCreatedAt() == null ? null : po.getCreatedAt().toString());
    }

    private static String blankToNull(String s) { return s == null || s.isBlank() ? null : s; }
    private static String emptyToNull(String s) { return s == null || s.isEmpty() ? null : s; }
}
