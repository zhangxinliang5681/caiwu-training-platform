package com.finlab.assistant;

import com.finlab.assistant.dto.AssistantModelRequest;
import com.finlab.assistant.dto.AssistantModelView;
import com.finlab.assistant.infra.AssistantModelMapper;
import com.finlab.assistant.infra.AssistantModelPO;
import com.finlab.assistant.spi.ResolvedModel;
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
 * S10d 模型自助配置集成测试（真 MySQL）：密钥加密入库 + 永不回显明文 + 租户级 active 路由 + 留空保持密钥 + 租户隔离。
 */
@SpringBootTest
@Testcontainers
class AssistantModelIT {

    @Container
    @ServiceConnection
    static MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.0");

    @Autowired AssistantModelService modelService;
    @Autowired AssistantModelMapper modelMapper;

    static final String KEY = "sk-deepseek-secret-7890";

    @AfterEach
    void clear() { CurrentContext.clear(); }

    private void asAdmin(long tenant) {
        CurrentContext.set(new CurrentContext.Ctx(1L, tenant, "ADMIN", List.of()));
    }

    @Test
    void 新建模型_密钥加密入库不回显明文_激活后可解密路由() {
        asAdmin(1L);
        AssistantModelView v = modelService.create(new AssistantModelRequest(
                "DeepSeek 生产", "openai", "deepseek-chat", "https://api.deepseek.com", KEY, true));

        assertTrue(v.active());
        assertTrue(v.keyConfigured());
        assertFalse(v.keyMasked().contains(KEY), "视图不得含明文密钥");

        // DB 落的是密文，不是明文
        AssistantModelPO po = modelMapper.selectById(v.id());
        assertNotNull(po.getApiKeyCipher());
        assertNotEquals(KEY, po.getApiKeyCipher());
        assertFalse(po.getApiKeyCipher().contains(KEY), "DB 密文不得含明文");

        // resolveActive 解密回明文，供运行时调上游
        ResolvedModel rm = modelService.resolveActive(1L);
        assertEquals("openai", rm.provider());
        assertEquals("deepseek-chat", rm.modelId());
        assertEquals("https://api.deepseek.com", rm.baseUrl());
        assertEquals(KEY, rm.apiKey());
    }

    @Test
    void 至多一个active_新激活则旧的取消() {
        asAdmin(2L);
        AssistantModelView a = modelService.create(new AssistantModelRequest(
                "A", "openai", "model-a", "https://a", "ka", true));
        AssistantModelView b = modelService.create(new AssistantModelRequest(
                "B", "anthropic", "model-b", null, "kb", true));

        assertEquals("model-b", modelService.resolveActive(2L).modelId());
        assertFalse(modelMapper.selectById(a.id()).getIsActive(), "新激活后旧的应取消");
        assertTrue(modelMapper.selectById(b.id()).getIsActive());
    }

    @Test
    void 更新时密钥留空保持原密钥不变() {
        asAdmin(3L);
        AssistantModelView v = modelService.create(new AssistantModelRequest(
                "X", "openai", "m", "https://x", KEY, true));
        // apiKey 传 null → 不改密钥，只改 base-url
        modelService.update(v.id(), new AssistantModelRequest(null, null, null, "https://x2", null, true));

        ResolvedModel rm = modelService.resolveActive(3L);
        assertEquals("https://x2", rm.baseUrl());
        assertEquals(KEY, rm.apiKey(), "留空应保持原密钥");
    }

    @Test
    void 无配置回退默认mock() {
        // 租户 99 没有任何模型行 → 回退启动期默认（provider=mock）
        assertEquals("mock", modelService.resolveActive(99L).provider());
    }

    @Test
    void 跨租户隔离_改他租户模型报不存在() {
        asAdmin(4L);
        AssistantModelView v = modelService.create(new AssistantModelRequest(
                "T4", "openai", "m", "https://t4", "k", true));
        asAdmin(5L);   // 切到租户 5
        assertThrows(BusinessException.class,
                () -> modelService.update(v.id(), new AssistantModelRequest(null, null, null, "hack", null, true)));
        assertTrue(modelService.list().isEmpty(), "租户 5 看不到租户 4 的模型");
    }
}
