-- S10c 加固：租户级智能助教配额/开关（管理员可配）。
-- 一租户一行；无行时服务层回退内置默认（enabled=1, daily_message_quota=50）。
-- enabled：租户级总开关（关闭后 ask 直接 ASSISTANT_DISABLED_BY_ADMIN，旁路不阻塞主流程）。
-- daily_message_quota：每学生每日「已应答」消息上限（防滥用/控成本）；<=0 视为不限。
-- 注：跨会话「并发」限流需分布式计数（Redis），待 Redis 落地再加，本表先做额度+开关两项可强制执行的维度。

CREATE TABLE assistant_config (
  id                  BIGINT      NOT NULL AUTO_INCREMENT,
  tenant_id           BIGINT      NOT NULL,
  enabled             TINYINT(1)  NOT NULL DEFAULT 1 COMMENT '租户级总开关',
  daily_message_quota INT         NOT NULL DEFAULT 50 COMMENT '每学生每日已应答消息上限（<=0 不限）',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  UNIQUE KEY uk_config_tenant (tenant_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='助教租户级配额/开关（S10c）';
