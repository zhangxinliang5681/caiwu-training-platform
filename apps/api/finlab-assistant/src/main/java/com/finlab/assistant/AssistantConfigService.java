package com.finlab.assistant;

import com.finlab.assistant.dto.AssistantConfigUpdateRequest;
import com.finlab.assistant.dto.AssistantConfigView;

/**
 * 助教租户级配额/开关（S10c 加固）。无配置行时回退内置默认。
 * 由 {@link AssistantService} 在 ask 前调用做总开关 + 每日额度裁决（旁路，不阻塞主流程）。
 */
public interface AssistantConfigService {

    /** 内置默认：开启。 */
    boolean DEFAULT_ENABLED = true;
    /** 内置默认：每生每日 50 条已应答消息。 */
    int DEFAULT_DAILY_QUOTA = 50;

    /** 当前租户配置（无行返默认）。 */
    AssistantConfigView get();

    /** 管理员更新当前租户配置（null 字段不改）；返回更新后视图。 */
    AssistantConfigView update(AssistantConfigUpdateRequest req);

    /** 总开关（ask 用）。 */
    boolean enabled(Long tenantId);

    /** 每生每日已应答消息上限；<=0 表示不限（ask 用）。 */
    int dailyMessageQuota(Long tenantId);
}
