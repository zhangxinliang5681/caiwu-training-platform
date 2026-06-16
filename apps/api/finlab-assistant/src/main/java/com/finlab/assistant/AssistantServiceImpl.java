package com.finlab.assistant;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finlab.accounting.api.AccountSetService;
import com.finlab.accounting.api.ReportingService;
import com.finlab.assistant.domain.AskerRole;
import com.finlab.assistant.domain.AssistantContext;
import com.finlab.assistant.domain.AssistantConversationEngine;
import com.finlab.assistant.domain.AssistantDecision;
import com.finlab.assistant.domain.AssistantPolicy;
import com.finlab.assistant.domain.AssistantReply;
import com.finlab.assistant.domain.AssistantToolContext;
import com.finlab.assistant.domain.HintLevel;
import com.finlab.assistant.domain.PromptAssembler;
import com.finlab.assistant.domain.ToolExecutor;
import com.finlab.assistant.dto.AssistantReplyView;
import com.finlab.assistant.infra.AssistantConversationMapper;
import com.finlab.assistant.infra.AssistantConversationPO;
import com.finlab.assistant.infra.AssistantMessageMapper;
import com.finlab.assistant.infra.AssistantMessagePO;
import com.finlab.assistant.spi.LlmClient;
import com.finlab.assistant.spi.LlmMessage;
import com.finlab.assistant.spi.LlmRequest;
import com.finlab.assistant.spi.LlmToolSpec;
import com.finlab.assistant.tools.AssistantToolCatalog;
import com.finlab.assistant.tools.AssistantToolGateway;
import com.finlab.common.BusinessException;
import com.finlab.common.CurrentContext;
import com.finlab.grading.GradingService;
import com.finlab.training.TrainingService;
import com.finlab.training.dto.StudentTaskView;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * 助教编排：裁决 → 工具取数 → 回复 → 落库。设计要点：
 * <ul>
 *   <li><b>上下文服务端可信派生</b>：模式/状态/账套/期间由 {@link TrainingService} 按当前登录学生的作答派生，
 *       绝不信前端传入的 mode（杜绝伪造 PRACTICE 绕过考核禁用）；作答不属本人则 {@code ASSISTANT_TASK_NOT_FOUND}。</li>
 *   <li><b>旁路非阻塞</b>：不加 @Transactional，各消息独立落库；LLM 失败仍留 FAILED 记录后抛 ASSISTANT_UNAVAILABLE。</li>
 *   <li><b>防作弊留痕</b>：被裁决拒绝（如考核）也落 DENIED 消息（记下求助尝试）。</li>
 *   <li><b>幂等</b>：idempotencyKey 落在 ASSISTANT 行（仅 OK/DENIED），重试直接返回旧结果，不重复调 LLM。</li>
 * </ul>
 */
@Service
public class AssistantServiceImpl implements AssistantService {

    private final AssistantConversationMapper convMapper;
    private final AssistantMessageMapper msgMapper;
    private final TrainingService trainingService;
    private final AssistantPolicy policy = new AssistantPolicy();
    private final PromptAssembler prompts = new PromptAssembler();
    private final AssistantConversationEngine engine;
    private final AssistantToolGateway toolGateway;
    private final String model;
    private final int maxTokens;

    public AssistantServiceImpl(AssistantConversationMapper convMapper, AssistantMessageMapper msgMapper,
                                LlmClient llmClient, ReportingService reportingService,
                                AccountSetService accountSetService, GradingService gradingService,
                                TrainingService trainingService, ObjectMapper objectMapper,
                                @Value("${finlab.assistant.max-tool-rounds:4}") int maxToolRounds,
                                @Value("${finlab.assistant.max-tokens:1024}") int maxTokens,
                                @Value("${finlab.assistant.model:mock}") String model) {
        this.convMapper = convMapper;
        this.msgMapper = msgMapper;
        this.trainingService = trainingService;
        this.engine = new AssistantConversationEngine(llmClient, maxToolRounds);
        this.toolGateway = new AssistantToolGateway(reportingService, accountSetService, gradingService, objectMapper);
        this.model = model;
        this.maxTokens = maxTokens;
    }

    @Override
    public AssistantReplyView ask(Long conversationId, Long studentTaskId, String question, String idempotencyKey) {
        Long tenantId = CurrentContext.tenantId();
        Long userId = CurrentContext.requireUserId();
        AskerRole role = mapRole(CurrentContext.get() == null ? null : CurrentContext.get().role());

        // 幂等：命中已产出（OK/DENIED）直接返回，不再调 LLM、不再插消息
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            AssistantMessagePO dup = msgMapper.selectOne(Wrappers.<AssistantMessagePO>lambdaQuery()
                    .eq(AssistantMessagePO::getTenantId, tenantId)
                    .eq(AssistantMessagePO::getIdempotencyKey, idempotencyKey));
            if (dup != null) return toView(dup.getConversationId(), dup);
        }

        // 服务端可信派生作答上下文（仅学生且带 studentTaskId 时）
        String mode = null, status = null, period = null;
        Long accountSetId = null;
        if (role == AskerRole.STUDENT && studentTaskId != null) {
            StudentTaskView stv = trainingService.listStudentTasks(userId).stream()
                    .filter(s -> studentTaskId.equals(s.studentTaskId())).findFirst()
                    .orElseThrow(() -> new BusinessException("ASSISTANT_TASK_NOT_FOUND",
                            "无此作答或无权访问：" + studentTaskId));
            mode = stv.mode();
            status = stv.status();
            accountSetId = stv.accountSetId();
            period = stv.period();
        }

        AssistantDecision decision = policy.decide(new AssistantContext(role, mode, status, HintLevel.STANDARD));
        LocalDateTime now = LocalDateTime.now();
        AssistantConversationPO conv = resolveConversation(conversationId, tenantId, userId, role,
                accountSetId, studentTaskId, mode, question, now);

        // 先把历史读出来（不含本次问题），再落本次 USER 消息
        List<LlmMessage> history = loadHistory(conversationId, conv.getId());
        insertMessage(conv.getId(), tenantId, "USER", question, null, null, null, null, "OK", null, now);

        if (!decision.allowed()) {
            AssistantMessagePO denied = insertMessage(conv.getId(), tenantId, "ASSISTANT",
                    "考核进行中，智能助教暂不可用。", null, null, null, null,
                    "DENIED", decision.denyReason(), now);
            denied.setIdempotencyKey(idempotencyKey);
            if (idempotencyKey != null && !idempotencyKey.isBlank()) msgMapper.updateById(denied);
            return toView(conv.getId(), denied);
        }

        history.add(new LlmMessage(LlmMessage.Role.USER, question));
        List<LlmToolSpec> tools = AssistantToolCatalog.specsFor(decision.tools());
        LlmRequest req = new LlmRequest(model, prompts.system(role, decision.hintLevel()), history, tools, maxTokens);
        ToolExecutor executor = toolGateway.boundTo(
                new AssistantToolContext(accountSetId, period, studentTaskId), decision.tools());

        try {
            AssistantReply reply = engine.ask(decision, req, executor);
            AssistantMessagePO am = insertMessage(conv.getId(), tenantId, "ASSISTANT", reply.text(),
                    model, reply.promptTokens(), reply.completionTokens(),
                    String.join(",", reply.groundingRefs()), "OK", null, LocalDateTime.now());
            am.setIdempotencyKey(idempotencyKey);
            if (idempotencyKey != null && !idempotencyKey.isBlank()) msgMapper.updateById(am);
            return toView(conv.getId(), am);
        } catch (Exception e) {
            String code = e instanceof BusinessException b ? b.getCode() : "ASSISTANT_UNAVAILABLE";
            // 失败留痕（不带幂等键，使重试可再来）；旁路不阻塞主流程
            insertMessage(conv.getId(), tenantId, "ASSISTANT", "助教暂时不可用，请稍后再试。",
                    null, null, null, null, "FAILED", code, LocalDateTime.now());
            if (e instanceof BusinessException b) throw b;
            throw new BusinessException("ASSISTANT_UNAVAILABLE", "助教暂时不可用，请稍后再试");
        }
    }

    private AssistantConversationPO resolveConversation(Long conversationId, Long tenantId, Long userId, AskerRole role,
                                                        Long accountSetId, Long studentTaskId, String mode,
                                                        String question, LocalDateTime now) {
        if (conversationId == null) {
            AssistantConversationPO conv = new AssistantConversationPO();
            conv.setTenantId(tenantId);
            conv.setUserId(userId);
            conv.setRole(role.name());
            conv.setAccountSetId(accountSetId);
            conv.setStudentTaskId(studentTaskId);
            conv.setModeAtAsk(mode);
            conv.setTitle(truncate(question));
            conv.setCreatedAt(now);
            conv.setVersion(0L);
            convMapper.insert(conv);
            return conv;
        }
        AssistantConversationPO conv = convMapper.selectById(conversationId);
        if (conv == null || !tenantId.equals(conv.getTenantId()) || !userId.equals(conv.getUserId())) {
            throw new BusinessException("ASSISTANT_CONVERSATION_NOT_FOUND", "会话不存在或无权访问：" + conversationId);
        }
        return conv;
    }

    private List<LlmMessage> loadHistory(Long conversationId, Long convId) {
        List<LlmMessage> history = new ArrayList<>();
        if (conversationId == null) return history;
        for (AssistantMessagePO m : msgMapper.selectList(Wrappers.<AssistantMessagePO>lambdaQuery()
                .eq(AssistantMessagePO::getConversationId, convId)
                .eq(AssistantMessagePO::getStatus, "OK")
                .orderByAsc(AssistantMessagePO::getId))) {
            history.add(new LlmMessage("USER".equals(m.getSender())
                    ? LlmMessage.Role.USER : LlmMessage.Role.ASSISTANT, m.getContent()));
        }
        return history;
    }

    private AssistantMessagePO insertMessage(Long convId, Long tenantId, String sender, String content,
                                             String model, Integer promptTokens, Integer completionTokens,
                                             String groundingRefs, String status, String errorCode, LocalDateTime now) {
        AssistantMessagePO m = new AssistantMessagePO();
        m.setTenantId(tenantId);
        m.setConversationId(convId);
        m.setSender(sender);
        m.setContent(content);
        m.setModel(model);
        m.setPromptTokens(promptTokens);
        m.setCompletionTokens(completionTokens);
        m.setGroundingRefs(groundingRefs);
        m.setStatus(status);
        m.setErrorCode(errorCode);
        m.setCreatedAt(now);
        m.setVersion(0L);
        msgMapper.insert(m);
        return m;
    }

    private AssistantReplyView toView(Long convId, AssistantMessagePO m) {
        boolean ok = "OK".equals(m.getStatus());
        List<String> refs = (m.getGroundingRefs() == null || m.getGroundingRefs().isBlank())
                ? List.of() : List.of(m.getGroundingRefs().split(","));
        return new AssistantReplyView(convId, m.getId(), ok,
                ok ? null : m.getErrorCode(), m.getContent(), refs,
                nz(m.getPromptTokens()), nz(m.getCompletionTokens()), m.getStatus());
    }

    private static AskerRole mapRole(String role) {
        if ("TEACHER".equals(role)) return AskerRole.TEACHER;
        if ("ADMIN".equals(role)) return AskerRole.ADMIN;
        return AskerRole.STUDENT;
    }

    private static int nz(Integer v) { return v == null ? 0 : v; }

    private static String truncate(String s) {
        if (s == null) return null;
        return s.length() <= 20 ? s : s.substring(0, 20);
    }
}
