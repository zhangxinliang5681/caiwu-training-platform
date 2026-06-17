package com.finlab.assistant;

import com.finlab.assistant.dto.AssistantConfigUpdateRequest;
import com.finlab.assistant.dto.AssistantConfigView;
import com.finlab.assistant.dto.AssistantMessageView;
import com.finlab.assistant.dto.AssistantReplyView;
import com.finlab.assistant.dto.AssistantUsageView;
import com.finlab.assistant.dto.ConversationSummaryView;
import com.finlab.common.BusinessException;
import com.finlab.common.CurrentContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * S10c 加固集成测试（真 MySQL）：租户级开关/额度裁决 + 会话审计 + token 用量。
 * 各用例用独立学生 id（纯概念问答，无需建任务），用例起始显式设配置以免方法间相互污染。
 */
@SpringBootTest
@Testcontainers
class AssistantHardeningIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired AssistantService assistantService;
    @Autowired AssistantConfigService configService;
    @Autowired AssistantAuditService auditService;

    static final long ADMIN = 1L;
    static final long TENANT = 1L;

    @AfterEach
    void logout() {
        CurrentContext.clear();
    }

    private void asAdmin() {
        CurrentContext.set(new CurrentContext.Ctx(ADMIN, TENANT, "ADMIN", List.of()));
    }

    private void asStudent(long userId) {
        CurrentContext.set(new CurrentContext.Ctx(userId, TENANT, "STUDENT", List.of()));
    }

    /** 管理员显式设当前租户开关/额度（旁敲方法间隔离）。 */
    private void configure(boolean enabled, int quota) {
        asAdmin();
        configService.update(new AssistantConfigUpdateRequest(enabled, quota));
    }

    @Test
    void 配置_默认开启额度50_可改并回读() {
        asAdmin();
        AssistantConfigView def = configService.get();
        assertTrue(def.enabled());
        assertEquals(50, def.dailyMessageQuota());

        AssistantConfigView updated = configService.update(new AssistantConfigUpdateRequest(false, 7));
        assertFalse(updated.enabled());
        assertEquals(7, updated.dailyMessageQuota());
        assertEquals(7, configService.get().dailyMessageQuota(), "回读应持久");

        // 复位避免污染其它用例
        configService.update(new AssistantConfigUpdateRequest(true, 50));
    }

    @Test
    void 额度用尽_再问抛QUOTA_EXCEEDED() {
        configure(true, 1);
        long stu = 2023310150L;

        asStudent(stu);
        AssistantReplyView first = assistantService.ask(null, null, "什么是权责发生制？", "k-q1");
        assertEquals("OK", first.status());

        asStudent(stu);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> assistantService.ask(null, null, "那收付实现制呢？", "k-q2"));
        assertEquals("ASSISTANT_QUOTA_EXCEEDED", ex.getCode());

        configure(true, 50);
    }

    @Test
    void 总开关关闭_抛DISABLED_BY_ADMIN() {
        configure(false, 50);
        asStudent(2023310151L);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> assistantService.ask(null, null, "什么是结转损益？", "k-off"));
        assertEquals("ASSISTANT_DISABLED_BY_ADMIN", ex.getCode());

        configure(true, 50);
    }

    @Test
    void 审计_列会话含token_明细可查_用量汇总() {
        configure(true, 50);
        long stu = 2023310152L;

        asStudent(stu);
        AssistantReplyView r = assistantService.ask(null, null, "什么是试算平衡？", "k-audit");
        assertEquals("OK", r.status());

        asAdmin();
        List<ConversationSummaryView> convs = auditService.listConversations(stu, 100);
        assertEquals(1, convs.size(), "管理员应能查到该学生的 1 个会话");
        ConversationSummaryView c = convs.get(0);
        assertEquals(stu, c.userId());
        assertTrue(c.messageCount() >= 2, "至少 USER + ASSISTANT 两条");
        assertTrue(c.promptTokens() > 0, "OK 消息应有 token 计数：" + c.promptTokens());

        List<AssistantMessageView> msgs = auditService.messages(c.conversationId());
        assertEquals(c.messageCount(), msgs.size());
        assertTrue(msgs.stream().anyMatch(m -> "ASSISTANT".equals(m.sender()) && "OK".equals(m.status())));

        AssistantUsageView usage = auditService.tenantUsage();
        assertTrue(usage.messageCount() >= 2);
        assertTrue(usage.completionTokens() > 0);
    }

    @Test
    void 审计_跨租户隔离_他租户查不到本租户会话() {
        configure(true, 50);
        long stu = 2023310153L;
        asStudent(stu);
        assistantService.ask(null, null, "什么是借贷记账法？", "k-iso");

        // 切到另一租户的管理员，应查不到 tenant 1 的会话
        CurrentContext.set(new CurrentContext.Ctx(999L, 2L, "ADMIN", List.of()));
        assertTrue(auditService.listConversations(stu, 100).isEmpty(), "租户隔离：他租户不可见");
        assertEquals(0, auditService.tenantUsage().messageCount());
    }
}
