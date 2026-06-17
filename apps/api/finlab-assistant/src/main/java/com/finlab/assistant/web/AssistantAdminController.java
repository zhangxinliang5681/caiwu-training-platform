package com.finlab.assistant.web;

import com.finlab.assistant.AssistantAuditService;
import com.finlab.assistant.AssistantConfigService;
import com.finlab.assistant.AssistantModelService;
import com.finlab.assistant.dto.AssistantConfigUpdateRequest;
import com.finlab.assistant.dto.AssistantConfigView;
import com.finlab.assistant.dto.AssistantMessageView;
import com.finlab.assistant.dto.AssistantModelRequest;
import com.finlab.assistant.dto.AssistantModelView;
import com.finlab.assistant.dto.AssistantUsageView;
import com.finlab.assistant.dto.ConversationSummaryView;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * S10c 管理端：助教配额/开关配置 + 会话审计查看 + token 用量。
 * 整段 ROLE_ADMIN —— 见 SecurityConfig 既有规则 {@code /api/admin/** → ROLE_ADMIN}（无需改安全配置）。
 */
@RestController
@RequestMapping("/api/admin/assistant")
public class AssistantAdminController {

    private final AssistantConfigService configService;
    private final AssistantAuditService auditService;
    private final AssistantModelService modelService;

    public AssistantAdminController(AssistantConfigService configService, AssistantAuditService auditService,
                                    AssistantModelService modelService) {
        this.configService = configService;
        this.auditService = auditService;
        this.modelService = modelService;
    }

    // —— 模型自助配置（S10d，密钥加密入库、永不回显明文）——

    @GetMapping("/models")
    public List<AssistantModelView> listModels() {
        return modelService.list();
    }

    @PostMapping("/models")
    public AssistantModelView createModel(@RequestBody AssistantModelRequest req) {
        return modelService.create(req);
    }

    @PutMapping("/models/{id}")
    public AssistantModelView updateModel(@PathVariable Long id, @RequestBody AssistantModelRequest req) {
        return modelService.update(id, req);
    }

    @PostMapping("/models/{id}/activate")
    public AssistantModelView activateModel(@PathVariable Long id) {
        return modelService.activate(id);
    }

    @DeleteMapping("/models/{id}")
    public void deleteModel(@PathVariable Long id) {
        modelService.delete(id);
    }

    @GetMapping("/config")
    public AssistantConfigView getConfig() {
        return configService.get();
    }

    @PutMapping("/config")
    public AssistantConfigView updateConfig(@RequestBody AssistantConfigUpdateRequest req) {
        return configService.update(req);
    }

    @GetMapping("/usage")
    public AssistantUsageView usage() {
        return auditService.tenantUsage();
    }

    @GetMapping("/conversations")
    public List<ConversationSummaryView> conversations(
            @RequestParam(required = false) Long userId,
            @RequestParam(defaultValue = "100") int limit) {
        return auditService.listConversations(userId, limit);
    }

    @GetMapping("/conversations/{id}/messages")
    public List<AssistantMessageView> messages(@PathVariable Long id) {
        return auditService.messages(id);
    }
}
