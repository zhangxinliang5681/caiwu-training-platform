-- S11-3/S5b 出纳银行对账判分接线：ADR-009 规划的 ReconciliationGrading 此前写好却从未接线、无得分落库。
-- 本迁移补：标准答案（期望调平+调节后余额+未达账项）+ 学生判分结果落库，供域作业成绩册并轨（latestReconScore）。
-- 迁移号：V31=domain_assignment 已占；本脚本用 V32。

-- 银行对账标准答案（账套×期间唯一）。
CREATE TABLE recon_standard (
  id                BIGINT       NOT NULL AUTO_INCREMENT,
  tenant_id         BIGINT       NOT NULL,
  account_set_id    BIGINT       NOT NULL,
  period            CHAR(7)      NOT NULL,
  expect_balanced   TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '是否期望调平',
  expected_adjusted DECIMAL(18,2) NULL COMMENT '期望企业方调节后余额',
  balance_weight    INT          NOT NULL DEFAULT 0 COMMENT '调平+调节后余额 权重',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  PRIMARY KEY (id),
  UNIQUE KEY uk_recon_standard (account_set_id, period)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='银行对账标准答案';

-- 标准未达账项（标准答案子表）。type=OutstandingType 名（四类未达账项）。
CREATE TABLE recon_standard_outstanding (
  id           BIGINT        NOT NULL AUTO_INCREMENT,
  standard_id  BIGINT        NOT NULL,
  type         VARCHAR(40)   NOT NULL COMMENT 'COMPANY_RECEIVED_BANK_NOT 等四类',
  amount       DECIMAL(18,2) NOT NULL,
  weight       INT           NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_recon_std_out (standard_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='银行对账标准未达账项';

-- 学生对账判分结果（账套×期间最新一条即生效分，成绩册并轨读取）。
CREATE TABLE recon_submission (
  id              BIGINT       NOT NULL AUTO_INCREMENT,
  tenant_id       BIGINT       NOT NULL,
  account_set_id  BIGINT       NOT NULL,
  period          CHAR(7)      NOT NULL,
  score           DECIMAL(7,2) NOT NULL,
  earned_weight   INT          NOT NULL,
  total_weight    INT          NOT NULL,
  status          VARCHAR(16)  NOT NULL DEFAULT 'GRADED',
  idempotency_key VARCHAR(64)  NULL,
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_recon_sub (account_set_id, period, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='银行对账判分结果';
