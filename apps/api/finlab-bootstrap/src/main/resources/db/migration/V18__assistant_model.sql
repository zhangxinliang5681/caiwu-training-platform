-- S10d 模型自助配置：每租户可注册多个模型（mock/anthropic/openai 兼容），选一个 active，运行时按租户路由。
-- 红线落地：api_key 不以明文落库——存 AES-GCM 密文（api_key_cipher），主密钥走环境变量 finlab.assistant.crypto-key；
-- 服务层永不回显明文（列表/编辑只给掩码 + 是否已配置）。无 active 行时回退启动期 @Value 默认（保持既有行为）。
CREATE TABLE assistant_model (
  id             BIGINT       NOT NULL AUTO_INCREMENT,
  tenant_id      BIGINT       NOT NULL,
  label          VARCHAR(64)  NULL COMMENT '展示名（如"DeepSeek 生产"）',
  provider       VARCHAR(24)  NOT NULL COMMENT 'mock/anthropic/openai',
  model_id       VARCHAR(64)  NOT NULL COMMENT '模型 id（如 claude-sonnet-4-6 / deepseek-chat）',
  base_url       VARCHAR(200) NULL COMMENT '厂商端点（openai 兼容内网/合规改这里）',
  api_key_cipher TEXT         NULL COMMENT 'AES-GCM 加密后的 api-key（Base64(iv+密文)）；mock 留空',
  is_active      TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '每租户至多一个 active（服务层保证）',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_model_tenant (tenant_id, is_active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='助教模型注册（密钥加密入库，S10d）';
