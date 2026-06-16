-- S10 BizClaw 智能助教：会话 + 消息（含失败留痕/取数留痕/幂等去重）。
-- 管控见 AssistantPolicy（白盒）：考核全禁、练习/交卷后可用、标准答案交卷后解锁；工具只读本人当前账套。
-- 管理员级配额配置表（assistant_config）留待 S10c 加固里程碑，本迁移不含。

CREATE TABLE assistant_conversation (
  id              BIGINT       NOT NULL AUTO_INCREMENT,
  tenant_id       BIGINT       NOT NULL,
  user_id         BIGINT       NOT NULL COMMENT '提问者',
  role            VARCHAR(16)  NOT NULL COMMENT 'STUDENT/TEACHER/ADMIN',
  account_set_id  BIGINT       NULL COMMENT '账套上下文；纯概念问答为 NULL',
  student_task_id BIGINT       NULL COMMENT '关联作答（判分上下文）',
  mode_at_ask     VARCHAR(16)  NULL COMMENT '提问时任务模式 PRACTICE/EXAM',
  title           VARCHAR(200) NULL COMMENT '会话标题=首问截断',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_conv_tenant_user (tenant_id, user_id),
  KEY idx_conv_account_set (account_set_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='助教会话';

CREATE TABLE assistant_message (
  id                BIGINT      NOT NULL AUTO_INCREMENT,
  tenant_id         BIGINT      NOT NULL,
  conversation_id   BIGINT      NOT NULL,
  sender            VARCHAR(16) NOT NULL COMMENT 'USER/ASSISTANT',
  content           MEDIUMTEXT  NOT NULL,
  model             VARCHAR(64) NULL COMMENT 'ASSISTANT 消息所用模型 id',
  prompt_tokens     INT NULL,
  completion_tokens INT NULL,
  grounding_refs    VARCHAR(500) NULL COMMENT '本条回复调过的工具名（逗号分隔，取数留痕）',
  status            VARCHAR(16) NOT NULL DEFAULT 'OK' COMMENT 'OK/FAILED(旁路失败留痕)/DENIED(被裁决拒绝,防作弊留痕)',
  error_code        VARCHAR(64) NULL,
  idempotency_key   VARCHAR(64) NULL COMMENT '发消息幂等去重（落在 ASSISTANT 行）',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_msg_conv (conversation_id),
  UNIQUE KEY uk_msg_idem (tenant_id, idempotency_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='助教消息（含失败/拒绝/取数留痕）';
