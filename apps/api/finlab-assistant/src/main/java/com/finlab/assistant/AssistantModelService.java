package com.finlab.assistant;

import com.finlab.assistant.dto.AssistantModelRequest;
import com.finlab.assistant.dto.AssistantModelView;
import com.finlab.assistant.spi.ResolvedModel;

import java.util.List;

/**
 * 助教模型自助配置（S10d，管理员）。多模型注册 + 选一个 active，运行时按当前租户路由到对应厂商。
 * 红线：密钥加密入库、永不回显明文（视图只给掩码 + 是否已配置）。
 */
public interface AssistantModelService {

    /** 当前租户的模型列表（密钥已掩码）。 */
    List<AssistantModelView> list();

    /** 新建模型（密钥加密入库）；active=true 时其余自动取消激活。 */
    AssistantModelView create(AssistantModelRequest req);

    /** 更新模型；apiKey 留空=保持原密钥不变。 */
    AssistantModelView update(Long id, AssistantModelRequest req);

    /** 软删除模型。 */
    void delete(Long id);

    /** 激活某模型（其余取消激活）。 */
    AssistantModelView activate(Long id);

    /**
     * 解析当前应使用的模型（供 ask 流程）：取租户 active 行并解密密钥；无行则回退启动期 @Value 默认。
     * 返回的明文密钥仅进程内用于调上游，绝不出网/落库/回显。
     */
    ResolvedModel resolveActive(Long tenantId);
}
