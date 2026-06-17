-- S7c 纳税申报实训（企业所得税）：企业所得税申报题 + 学生申报作答(+逐环节答值)。
-- 红线：tenant_id + account_set_id 隔离；created/updated_at/by + deleted_at(软删) + version(乐观锁)；金额 DECIMAL；幂等键唯一。
-- 迁移号：V21=tax_vat 已占；本脚本用 V22。缴款过账走 S1 凭证引擎（借 2221 / 贷 1002 挂 C06），本表仅存缴款凭证 id 与幂等键。

-- 企业所得税申报题（手工录入轨：利润总额 + 纳税调整 + 税率）。status：PENDING 待申报 → DECLARED 已申报 → PAID 已缴款。
CREATE TABLE cit_task (
  id                      BIGINT        NOT NULL AUTO_INCREMENT,
  tenant_id               BIGINT        NOT NULL,
  account_set_id          BIGINT        NOT NULL,
  period                  CHAR(7)       NOT NULL,
  title                   VARCHAR(128)  NOT NULL,
  mode                    VARCHAR(16)   NOT NULL DEFAULT 'PRACTICE' COMMENT 'PRACTICE/EXAM',
  profit_total            DECIMAL(18,2) NOT NULL COMMENT '利润总额（可为负=亏损）',
  adjust_increase         DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '纳税调整增加额',
  adjust_decrease         DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '纳税调整减少额',
  tax_rate                DECIMAL(9,6)  NOT NULL DEFAULT 0.25 COMMENT '税率（默认 25%）',
  status                  VARCHAR(16)   NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/DECLARED/PAID',
  payment_voucher_id      BIGINT        NULL COMMENT '缴款凭证 id（缴款后回填，亦作完税凭证载体）',
  payment_idempotency_key VARCHAR(64)   NULL COMMENT '缴款幂等键',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_cit_task (account_set_id, period, id),
  UNIQUE KEY uk_cit_task_pay (account_set_id, payment_idempotency_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='企业所得税申报题';

-- 学生申报作答 + 确定性判分结果（按账套×幂等键唯一，防重复判分）。
CREATE TABLE cit_submission (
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
  KEY idx_cit_sub (task_id, id),
  UNIQUE KEY uk_cit_sub_idem (account_set_id, idempotency_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='企业所得税申报作答与判分';

-- 学生逐环节答值（键义见判分引擎：TAXABLE_INCOME 应纳税所得额 / TAX_PAYABLE 应纳所得税额）。
CREATE TABLE cit_submission_answer (
  id            BIGINT        NOT NULL AUTO_INCREMENT,
  submission_id BIGINT        NOT NULL,
  line_key      VARCHAR(64)   NOT NULL,
  line_value    DECIMAL(18,2) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_cit_ans (submission_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='企业所得税申报作答逐环节答值';
