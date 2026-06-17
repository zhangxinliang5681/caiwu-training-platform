-- S7d 纳税申报实训（个人所得税·工资薪金）：个税申报题 + 学生申报作答(+逐环节答值)。
-- 红线：tenant_id + account_set_id 隔离；created/updated_at/by + deleted_at(软删) + version(乐观锁)；金额 DECIMAL；幂等键唯一。
-- 迁移号：V22=tax_cit / V23=cost_batch_prior_wip 已占；本脚本用 V24。缴款过账走 S1 凭证引擎（借 2221 / 贷 1002 挂 C06）。

-- 个人所得税申报题（手工录入轨：税前工资 + 各项扣除）。status：PENDING 待申报 → DECLARED 已申报 → PAID 已缴款。
CREATE TABLE iit_task (
  id                          BIGINT        NOT NULL AUTO_INCREMENT,
  tenant_id                   BIGINT        NOT NULL,
  account_set_id              BIGINT        NOT NULL,
  period                      CHAR(7)       NOT NULL,
  title                       VARCHAR(128)  NOT NULL,
  mode                        VARCHAR(16)   NOT NULL DEFAULT 'PRACTICE' COMMENT 'PRACTICE/EXAM',
  gross_salary                DECIMAL(18,2) NOT NULL COMMENT '税前工资',
  threshold                   DECIMAL(18,2) NOT NULL DEFAULT 5000 COMMENT '减除费用(起征点)',
  special_deduction           DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '专项扣除(三险一金)',
  special_additional_deduction DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '专项附加扣除',
  other_deduction             DECIMAL(18,2) NOT NULL DEFAULT 0 COMMENT '其他扣除',
  status                      VARCHAR(16)   NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/DECLARED/PAID',
  payment_voucher_id          BIGINT        NULL COMMENT '缴款凭证 id（缴款后回填，亦作完税凭证载体）',
  payment_idempotency_key     VARCHAR(64)   NULL COMMENT '缴款幂等键',
  created_by VARCHAR(64), created_at DATETIME(3) NOT NULL,
  updated_by VARCHAR(64), updated_at DATETIME(3),
  deleted_at DATETIME(3) NULL, version BIGINT NOT NULL DEFAULT 0,
  PRIMARY KEY (id),
  KEY idx_iit_task (account_set_id, period, id),
  UNIQUE KEY uk_iit_task_pay (account_set_id, payment_idempotency_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='个人所得税申报题';

-- 学生申报作答 + 确定性判分结果（按账套×幂等键唯一，防重复判分）。
CREATE TABLE iit_submission (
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
  KEY idx_iit_sub (task_id, id),
  UNIQUE KEY uk_iit_sub_idem (account_set_id, idempotency_key)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='个人所得税申报作答与判分';

-- 学生逐环节答值（键义见判分引擎：TAXABLE_INCOME 应纳税所得额 / TAX_PAYABLE 应纳税额）。
CREATE TABLE iit_submission_answer (
  id            BIGINT        NOT NULL AUTO_INCREMENT,
  submission_id BIGINT        NOT NULL,
  line_key      VARCHAR(64)   NOT NULL,
  line_value    DECIMAL(18,2) NOT NULL,
  PRIMARY KEY (id),
  KEY idx_iit_ans (submission_id, id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='个人所得税申报作答逐环节答值';
