-- S8a 财务分析实训：财务分析题（给定报表数据）+ 学生比率作答(+逐比率答值)。
-- 红线：tenant_id + account_set_id 隔离；created/updated_at/by + deleted_at(软删) + version(乐观锁)；金额 DECIMAL；幂等键唯一。
-- 迁移号：V26=tax_surtax 已占；本脚本用 V27。财务分析无过账/缴款（区别于 S7 纳税）。账上取数预填留 S8a-2。

-- 财务分析题（手工录入轨：给定资产负债表项 + 利润表项，引擎据此算标准比率）。mode：PRACTICE/EXAM。
CREATE TABLE analysis_task (
  id                   BIGINT        NOT NULL AUTO_INCREMENT,
  tenant_id            BIGINT        NOT NULL,
  account_set_id       BIGINT        NOT NULL,
  period               CHAR(7)       NOT NULL,
  title                VARCHAR(128)  NOT NULL,
  mode                 VARCHAR(16)   NOT NULL DEFAULT 'PRACTICE' COMMENT 'PRACTICE/EXAM',
  -- 资产负债表项
  current_assets       DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '流动资产',
  inventory            DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '存货',
  accounts_receivable  DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '应收账款',
  total_assets         DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '资产总额',
  current_liabilities  DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '流动负债',
  total_liabilities    DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '负债总额',
  owner_equity         DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '所有者权益',
  -- 利润表项
  revenue              DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '营业收入',
  operating_cost       DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '营业成本',
  net_profit           DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '净利润',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_analysis_task (account_set_id, period, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='财务分析题';

-- 学生比率作答 + 确定性判分结果（按账套×幂等键唯一，防重复判分）。
CREATE TABLE analysis_submission (
  id              BIGINT       NOT NULL AUTO_INCREMENT,
  tenant_id       BIGINT       NOT NULL,
  account_set_id  BIGINT       NOT NULL,
  task_id         BIGINT       NOT NULL,
  student_id      BIGINT       NULL,
  score           DECIMAL(5,2) NOT NULL,
  earned_weight   INT          NOT NULL,
  total_weight    INT          NOT NULL,
  status          VARCHAR(16)  NOT NULL DEFAULT 'GRADED',
  idempotency_key VARCHAR(64)  NULL,
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_analysis_sub (task_id, id),
  UNIQUE KEY uk_analysis_sub_idem (account_set_id, idempotency_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='财务分析作答与判分';

-- 学生逐比率答值（line_key=比率键：CURRENT_RATIO / QUICK_RATIO / ... 见 FinancialRatio）。
CREATE TABLE analysis_submission_answer (
  id            BIGINT        NOT NULL AUTO_INCREMENT,
  submission_id BIGINT        NOT NULL,
  line_key      VARCHAR(64)   NOT NULL,
  line_value    DECIMAL(18,2) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_analysis_ans (submission_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='财务分析作答逐比率答值';
